package vn.graphplatform.query.cypher.run;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.query.cypher.check.AggregateCalls;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.Aggregation;
import vn.graphplatform.query.cypher.operator.DistinctRows;
import vn.graphplatform.query.cypher.operator.EachRow;
import vn.graphplatform.query.cypher.operator.ResultSender;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.operator.SkipLimit;
import vn.graphplatform.query.cypher.operator.Sorting;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Clause.Column;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Dựng WITH và RETURN. Mỗi dòng đi qua: gộp hoặc tính cột → DISTINCT → ORDER BY → SKIP, LIMIT → WHERE → mệnh đề sau.
 *
 * <p>Đường đi khi đọc code: {@link #build} kiểm tra mệnh đề rồi gom mọi thứ cần biết vào {@link Projection};
 * {@link #addSteps} ghi các bước để người dùng xem; {@link #connect} nối các nơi nhận.
 */
final class ProjectionBuilder {
    /**
     * Kết quả của việc dựng một mệnh đề.
     *
     * @param entry nơi nhận những dòng đi vào mệnh đề
     * @param tail nơi nhận những dòng đã tính xong các cột, hoặc chính {@link Aggregation} nếu mệnh đề có hàm gộp
     * @param columns tên và kiểu của các cột đưa ra
     */
    record Stage(RowConsumer entry, RowConsumer tail, Map<String, VariableKind> columns) {}

    /**
     * SKIP và LIMIT của mệnh đề. Không viết LIMIT thì {@code limit} là số lớn nhất.
     *
     * @param written mệnh đề có viết ít nhất một trong hai
     */
    private record Window(boolean written, long skip, long limit) {
        /** Số dòng phải có để đủ cho cả phần bỏ đi và phần lấy, khi bên sau chỉ dùng tới {@code most} dòng. */
        long needed(long most) {
            long taken = Math.min(limit, most);
            return taken > Long.MAX_VALUE - skip ? Long.MAX_VALUE : skip + taken;
        }

        String text() {
            return Stream.of(skip == 0 ? null : "SKIP " + skip, limit == Long.MAX_VALUE ? null : "LIMIT " + limit)
                    .filter(part -> part != null)
                    .collect(Collectors.joining(" "));
        }
    }

    /** Các bước để người dùng xem. Bước nào mệnh đề không có thì null. */
    private record Steps(
            PlanOperation shape,
            PlanOperation distinct,
            PlanOperation sort,
            PlanOperation window,
            PlanOperation filter) {}

    private final QueryContext context;
    private final OperationRecorder operations;
    private final SemanticChecker checker;
    private final ResultSender resultSender;
    /** RETURN có nhiều dòng hơn thế này thì phần thừa chắc chắn bị bỏ. */
    private final long mostResults;

    ProjectionBuilder(QueryContext context, OperationRecorder operations, ResultSender resultSender, long mostResults) {
        this.context = context;
        this.operations = operations;
        this.checker = context.checker();
        this.resultSender = resultSender;
        this.mostResults = mostResults;
    }

    Stage build(Clause.Project project, Map<String, VariableKind> scope, NextClause next) {
        List<Column> columns = columnsOf(project, scope);
        Map<String, VariableKind> after = kindsOf(columns, scope);
        if (project.where() != null) {
            checker.verify(project.where(), after);
        }
        Window window = new Window(
                project.skip() != null || project.limit() != null,
                project.skip() == null ? 0 : constant("SKIP", project.skip()),
                project.limit() == null ? Long.MAX_VALUE : constant("LIMIT", project.limit()));
        Projection projection = describe(project, columns, window, scope, after);
        context.projections().putIfAbsent(project, projection);
        Steps steps = addSteps(project, projection, window);
        List<String> names = projection.names();
        RowConsumer last = project.returning() ? row -> resultSender.send(names, row) : next.after(after);
        return connect(projection, window, steps, last, after);
    }

    // ---- Kiểm tra và gom lại ----

    /** Các cột được viết ra, cộng thêm mọi biến đang có nếu viết dấu *. */
    private List<Column> columnsOf(Clause.Project project, Map<String, VariableKind> scope) {
        List<Column> columns = new ArrayList<>();
        if (project.everything()) {
            scope.keySet().stream()
                    .filter(Pattern::named)
                    .forEach(name -> columns.add(new Column(name, new Expr.Variable(name))));
            check(!columns.isEmpty(), "Chưa có biến nào để lấy bằng dấu *");
        }
        columns.addAll(project.columns());
        columns.forEach(column -> checker.verify(column.value(), scope, true));
        return List.copyOf(columns);
    }

    private static Map<String, VariableKind> kindsOf(List<Column> columns, Map<String, VariableKind> scope) {
        Map<String, VariableKind> kinds = new LinkedHashMap<>();
        for (Column column : columns) {
            VariableKind kind =
                    column.value() instanceof Expr.Variable(String name) ? scope.get(name) : VariableKind.VALUE;
            check(
                    kinds.put(column.name(), kind) == null,
                    "Có hai cột cùng tên '%s', hãy đặt tên khác bằng AS",
                    column.name());
        }
        return kinds;
    }

    private long constant(String word, Expr expr) {
        check(ExprVariables.of(expr).isEmpty(), "%s phải là một số cố định", word);
        checker.verify(expr, Map.of());
        if (context.evaluator().value(expr, Row.EMPTY) instanceof Long number && number >= 0) {
            return number;
        }
        throw bad("%s phải là số nguyên không âm", word);
    }

    private Projection describe(
            Clause.Project project,
            List<Column> columns,
            Window window,
            Map<String, VariableKind> scope,
            Map<String, VariableKind> after) {
        List<Column> sortColumns = sortColumnsOf(project, columns, scope);
        boolean grouped = Projection.hasAggregate(columns) || !sortColumns.isEmpty();
        // Khi mỗi dòng ra ứng với đúng một dòng vào thì ORDER BY dùng được cả những biến không có trong cột nào.
        boolean wide = !project.order().isEmpty() && !grouped && !project.distinct();
        Map<String, VariableKind> sortable = new LinkedHashMap<>(wide ? scope : Map.of());
        sortable.putAll(after);
        sortColumns.forEach(column -> sortable.put(column.name(), VariableKind.VALUE));
        Map<Expr, String> names = namesForOrder(join(columns, sortColumns));
        List<Clause.Order> order = project.order().stream()
                .map(by -> new Clause.Order(orderValue(by.value().withNames(names), scope, sortable), by.descending()))
                .toList();
        return new Projection(
                columns,
                sortColumns,
                grouped,
                project.distinct(),
                wide,
                order,
                window.needed(project.returning() ? mostResults : Long.MAX_VALUE),
                project.where());
    }

    /**
     * ORDER BY dùng được cả hàm gộp không có trong cột nào (chuẩn openCypher bắt đưa ra thành cột), nên tính thêm nó
     * thành cột ẩn, xếp xong thì bỏ. Riêng DISTINCT trên một cột gộp thì không: nhiều nhóm nhập làm một, không biết xếp
     * theo nhóm nào.
     */
    private List<Column> sortColumnsOf(Clause.Project project, List<Column> columns, Map<String, VariableKind> scope) {
        if (project.distinct() && Projection.hasAggregate(columns)) {
            return List.of();
        }
        List<Column> hidden = new ArrayList<>();
        project.order().stream()
                .flatMap(order -> AggregateCalls.of(order.value()).stream())
                .distinct()
                .filter(call ->
                        columns.stream().noneMatch(column -> column.value().equals(call)))
                .forEach(call -> {
                    checker.verify(call, scope, true);
                    hidden.add(new Column(Pattern.hidden("xếp " + (columns.size() + hidden.size())), call));
                });
        return List.copyOf(hidden);
    }

    /** Biểu thức nào của ORDER BY trùng với một cột thì xếp theo cột đó, khỏi tính lại. */
    private static Map<Expr, String> namesForOrder(List<Column> columns) {
        Map<Expr, String> names = new LinkedHashMap<>();
        columns.stream()
                .filter(column -> keepsMeaning(column, columns))
                .forEach(column -> names.putIfAbsent(column.value(), column.name()));
        return names;
    }

    /**
     * Biểu thức của cột này viết lại ở ORDER BY thì có còn nói về cùng một thứ không.
     * {@code RETURN a AS b, b AS a ORDER BY a} là xếp theo cột {@code a} mới, tức là {@code b} cũ.
     */
    private static boolean keepsMeaning(Column column, List<Column> columns) {
        if (AggregateCalls.isIn(column.value())) {
            return true;
        }
        Set<String> variables = ExprVariables.of(column.value());
        return columns.stream()
                .allMatch(other -> other == column
                        || !variables.contains(other.name())
                        || other.value().equals(new Expr.Variable(other.name())));
    }

    /** @param sortable những tên mà ORDER BY được dùng */
    private Expr orderValue(Expr value, Map<String, VariableKind> scope, Map<String, VariableKind> sortable) {
        for (String name : ExprVariables.of(value)) {
            check(
                    sortable.containsKey(name) || !scope.containsKey(name),
                    "Khi có DISTINCT hoặc hàm gộp, ORDER BY chỉ dùng được các cột đã đưa ra, không dùng được '%s'",
                    name);
        }
        checker.verify(value, sortable);
        return value;
    }

    // ---- Các bước để người dùng xem ----

    private Steps addSteps(Clause.Project project, Projection projection, Window window) {
        return new Steps(
                addShapeStep(project, projection),
                projection.distinct() ? operations.add(Kind.DISTINCT, null, operations.expected()) : null,
                project.order().isEmpty() ? null : addSortStep(project),
                window.written()
                        ? operations.add(Kind.LIMIT, window.text(), operations.expectedAtMost(window.limit()))
                        : null,
                project.where() == null
                        ? null
                        : operations.add(Kind.FILTER, ExprText.of(project.where()), operations.expectedAfterFilter()));
    }

    private PlanOperation addShapeStep(Clause.Project project, Projection projection) {
        String detail = ExprText.of(projection.columns());
        if (projection.grouped()) {
            boolean oneRow = projection.columns().stream().allMatch(column -> AggregateCalls.isIn(column.value()));
            return operations.add(Kind.GROUP, detail, oneRow ? Double.valueOf(1) : operations.expected());
        }
        return operations.add(project.returning() ? Kind.RETURN : Kind.PROJECT, detail, operations.expected());
    }

    private PlanOperation addSortStep(Clause.Project project) {
        String detail = project.order().stream()
                .map(order -> ExprText.of(order.value()) + (order.descending() ? " DESC" : ""))
                .collect(Collectors.joining(", "));
        return operations.add(project.limit() == null ? Kind.SORT : Kind.TOP, detail, operations.expected());
    }

    // ---- Nối các nơi nhận ----

    /** Nối ngược từ cuối về đầu: nơi nhận nào cũng phải biết nơi đứng sau nó. */
    private Stage connect(
            Projection projection, Window window, Steps steps, RowConsumer last, Map<String, VariableKind> columns) {
        RowConsumer consumer = last;
        if (projection.where() != null) {
            consumer = operations.connect(steps.filter(), consumer, to -> filter(projection.where(), to));
        }
        if (window.written()) {
            consumer = operations.connect(
                    steps.window(), consumer, to -> new SkipLimit(window.skip(), window.limit(), to));
        }
        if (!projection.order().isEmpty()) {
            if (projection.wide() || !projection.sortColumns().isEmpty()) {
                List<String> names = projection.names();
                consumer = new EachRow(context.memory(), (row, out) -> out.row(row.only(names)), consumer);
            }
            consumer = operations.connect(steps.sort(), consumer, to -> sort(projection, to));
        }
        if (projection.distinct()) {
            consumer = operations.connect(
                    steps.distinct(), consumer, to -> new DistinctRows(context.memory(), projection.names(), to));
        }
        RowConsumer entry = operations.connect(steps.shape(), consumer, to -> shape(projection, to));
        return new Stage(entry, projection.grouped() ? entry : consumer, columns);
    }

    /**
     * Phần của mệnh đề này mà mỗi luồng giúp việc tự làm được với các dòng của mình, còn lại để luồng chính làm khi
     * ghép.
     *
     * @param last nhận các dòng đã làm xong, khi mệnh đề không có hàm gộp
     */
    RowConsumer connectForHelper(Projection projection, RowConsumer last) {
        if (projection.grouped()) {
            return shape(projection, last);
        }
        RowConsumer consumer =
                projection.needed() == Long.MAX_VALUE ? last : new SkipLimit(0, projection.needed(), last);
        if (!projection.order().isEmpty()) {
            consumer = sort(projection, consumer);
        }
        if (projection.distinct()) {
            consumer = new DistinctRows(context.memory(), projection.names(), consumer);
        }
        return shape(projection, consumer);
    }

    private RowConsumer shape(Projection projection, RowConsumer to) {
        if (projection.grouped()) {
            List<Column> all = join(projection.columns(), projection.sortColumns());
            return new Aggregation(context.evaluator(), context.memory(), all, to);
        }
        return new EachRow(context.memory(), (row, out) -> out.row(projection.shape(context.evaluator(), row)), to);
    }

    private RowConsumer sort(Projection projection, RowConsumer to) {
        return new Sorting(context.evaluator(), context.memory(), projection.order(), projection.needed(), to);
    }

    private RowConsumer filter(Expr where, RowConsumer to) {
        return new EachRow(context.memory(), (row, out) -> !context.evaluator().test(where, row) || out.row(row), to);
    }

    private static List<Column> join(List<Column> first, List<Column> second) {
        return Stream.concat(first.stream(), second.stream()).toList();
    }
}

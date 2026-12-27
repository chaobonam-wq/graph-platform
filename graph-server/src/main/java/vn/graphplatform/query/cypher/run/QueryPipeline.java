package vn.graphplatform.query.cypher.run;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.session.ParallelExecutor;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.Aggregation;
import vn.graphplatform.query.cypher.operator.AllRows;
import vn.graphplatform.query.cypher.operator.ResultSender;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Nối các mệnh đề của một câu thành chuỗi nơi nhận. Mỗi mệnh đề nhận từng dòng, xử lý rồi đẩy ngay cho mệnh đề sau, nên
 * câu đọc không giữ kết quả giữa chừng trong bộ nhớ. Câu có ghi thì ngược lại: mỗi mệnh đề chạy xong hết rồi mới tới
 * mệnh đề sau, để lệnh tìm không nhìn thấy những gì mà lệnh ghi đứng sau nó đang ghi dở.
 */
final class QueryPipeline {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ResultSender resultSender;
    private final long mostResults;
    /** Có chia việc cho nhiều luồng không. */
    private final boolean parallel;

    private final ReadClauseBuilder readClauses;
    private final WriteClauseBuilder writeClauses;
    private final ProjectionBuilder projections;

    /** Các cột mà mỗi phần của câu trả về. */
    private final List<Map<String, VariableKind>> returned = new ArrayList<>();
    /** Chỗ vào của từng mệnh đề ngoài cùng. */
    private final Map<Clause, RowConsumer> entries = new IdentityHashMap<>();
    /** Phần còn lại của WITH, RETURN sau khi đã tính các cột. */
    private final Map<Clause, RowConsumer> tails = new IdentityHashMap<>();
    /** Tổ luồng đang giúp câu này, null là không có. */
    private ParallelExecutor<?, ?> parallelExecutor;

    /** @param mostResults câu trả về nhiều dòng hơn thế này thì phần thừa chắc chắn bị bỏ */
    private QueryPipeline(
            QueryContext context,
            OperationRecorder operations,
            ResultSender resultSender,
            long mostResults,
            boolean parallel) {
        this.context = context;
        this.operations = operations;
        this.resultSender = resultSender;
        this.mostResults = mostResults;
        this.parallel = parallel;
        ClausePlanner planner = new ClausePlanner(context, operations);
        this.readClauses = new ReadClauseBuilder(context, operations, planner);
        this.writeClauses = new WriteClauseBuilder(context, operations, planner);
        this.projections = new ProjectionBuilder(context, operations, resultSender, mostResults);
    }

    /**
     * Cho cả câu.
     *
     * @param results nơi nhận các dòng mà câu trả về
     */
    static QueryPipeline of(
            QueryContext context, OperationRecorder operations, Clause.Statement statement, Predicate<Row> results) {
        LimitedGraphSession data = context.data();
        return new QueryPipeline(
                context,
                operations,
                new ResultSender(results, statement.distinct(), context.memory()),
                statement.distinct() ? Long.MAX_VALUE : data.results() + 1L,
                data.helped() && !context.writing() && statement.mode() == Clause.Mode.RUN);
    }

    /** Cho câu nằm trong {@code CALL { … }}: dùng chung mọi thứ với câu bên ngoài, chỉ khác nơi nhận kết quả. */
    static QueryPipeline nested(
            QueryContext context, OperationRecorder operations, Clause.Statement statement, Predicate<Row> results) {
        ResultSender sender = new ResultSender(results, statement.distinct(), context.memory());
        return new QueryPipeline(context, operations, sender, Long.MAX_VALUE, false);
    }

    /**
     * Cho một luồng giúp việc làm một đoạn của câu. Mệnh đề cuối của đoạn chỉ được làm phần mà mỗi luồng tự làm được,
     * còn lại để luồng chính làm khi ghép.
     *
     * @param last nhận các dòng của mệnh đề cuối, khi nó không có hàm gộp
     */
    QueryPipeline forHelper(
            LimitedGraphSession view,
            QueryMemory memory,
            List<Clause> segment,
            Map<String, VariableKind> scope,
            RowConsumer last) {
        QueryPipeline helper = new QueryPipeline(
                context.forHelper(view, memory),
                OperationRecorder.off(),
                new ResultSender(row -> false, false, memory),
                mostResults,
                false);
        Clause end = segment.getLast();
        helper.entries.put(end, helper.projections.connectForHelper(projection(end), last));
        helper.buildFrom(segment, 0, scope);
        return helper;
    }

    // ---- Dựng ----

    /**
     * Dựng từng phần của câu, các phần được nối bằng UNION.
     *
     * @param scopes mỗi phần thấy những biến nào
     */
    List<RowConsumer> build(Clause.Statement statement, List<Map<String, VariableKind>> scopes) {
        List<RowConsumer> parts = new ArrayList<>();
        for (int i = 0; i < scopes.size(); i++) {
            List<Clause> part = statement.parts().get(i);
            Map<String, VariableKind> scope = scopes.get(i);
            PlanOperation union = scopes.size() > 1 ? operations.add(Kind.UNION, null, null) : null;
            parts.add(operations.within(union, () -> buildFrom(part, 0, scope)));
        }
        check(
                parts.size() == 1 || partsReturnSameColumns(parts.size()),
                "Các phần nối bằng UNION phải RETURN cùng tên cột và cùng thứ tự");
        return parts;
    }

    private boolean partsReturnSameColumns(int parts) {
        return returned.size() == parts
                && returned.stream()
                                .map(columns -> List.copyOf(columns.keySet()))
                                .distinct()
                                .count()
                        == 1;
    }

    /** Dựng chuỗi nơi nhận cho các mệnh đề từ vị trí {@code at}. {@code scope} là những biến đang có ở đó. */
    private RowConsumer buildFrom(List<Clause> clauses, int at, Map<String, VariableKind> scope) {
        if (at == clauses.size()) {
            return row -> true;
        }
        Clause clause = clauses.get(at);
        // Chỉ có sẵn khi dựng cho luồng giúp việc: mệnh đề cuối của đoạn.
        RowConsumer ready = entries.get(clause);
        if (ready != null) {
            return ready;
        }
        RowConsumer entry = buildClause(clause, scope, after -> buildFrom(clauses, at + 1, after));
        if (context.writing()) {
            return entry instanceof AllRows ? entry : new AllRows(context.memory(), rows -> {}, entry);
        }
        entries.put(clause, entry);
        List<Clause> segment = parallel ? ParallelSegment.startingAt(clauses, at) : List.of();
        return segment.isEmpty() ? entry : new ParallelSegment(this, segment, scope, at == 0);
    }

    private RowConsumer buildClause(Clause clause, Map<String, VariableKind> scope, NextClause next) {
        return switch (clause) {
            case Clause.Match match -> readClauses.buildMatch(match, scope, next);
            case Clause.Unwind unwind -> readClauses.buildUnwind(unwind, scope, next);
            case Clause.Listing listing -> readClauses.buildListing(listing, scope, next);
            case Clause.Create create -> writeClauses.buildCreate(create, scope, next);
            case Clause.Merge merge -> writeClauses.buildMerge(merge, scope, next);
            case Clause.Set set -> writeClauses.buildSet(set, scope, next);
            case Clause.Delete delete -> writeClauses.buildDelete(delete, scope, next);
            case Clause.Project project -> buildProjection(project, scope, next);
            case Clause.Nested nested -> buildNested(nested, scope, next);
        };
    }

    private RowConsumer buildProjection(Clause.Project project, Map<String, VariableKind> scope, NextClause next) {
        ProjectionBuilder.Stage stage = projections.build(project, scope, next);
        tails.put(project, stage.tail());
        if (project.returning()) {
            returned.add(stage.columns());
        }
        return stage.entry();
    }

    private RowConsumer buildNested(Clause.Nested nested, Map<String, VariableKind> scope, NextClause next) {
        PlanOperation operation = operations.add(Kind.CALL, null, operations.expected());
        NestedQuery query = new NestedQuery(nested, scope, context, operations.inside(operation));
        return operations.connect(operation, next.after(query.after()), query::connectTo);
    }

    // ---- Những gì đã dựng ----

    QueryContext context() {
        return context;
    }

    List<Map<String, VariableKind>> returned() {
        return returned;
    }

    MatchPlan plan(Clause clause) {
        return context.plans().get(clause);
    }

    Projection projection(Clause clause) {
        return context.projections().get(clause);
    }

    /** Chỗ nhận những dòng đi vào mệnh đề này. */
    RowConsumer entry(Clause clause) {
        return entries.get(clause);
    }

    /** Chỗ nhận những dòng đã tính xong các cột của mệnh đề này, hoặc chính {@link Aggregation} nếu nó có hàm gộp. */
    RowConsumer tail(Clause clause) {
        return tails.get(clause);
    }

    /** Để chạy lại câu nằm trong {@code CALL { … }} cho dòng sau. */
    void forgetSentRows() {
        resultSender.clear();
    }

    // ---- Tổ luồng giúp việc ----

    /** Mỗi lúc chỉ có một tổ. Trả về null nếu đang có tổ khác làm. */
    <T, R> ParallelExecutor<T, R> hire(
            Function<LimitedGraphSession, ParallelExecutor.Worker<T, R>> worker, ParallelExecutor.Lead<T, R> lead) {
        if (parallelExecutor != null) {
            return null;
        }
        ParallelExecutor<T, R> hired = context.data().crew(worker, lead);
        parallelExecutor = hired;
        return hired;
    }

    void dismiss() {
        if (parallelExecutor != null) {
            parallelExecutor.close();
        }
        parallelExecutor = null;
    }
}

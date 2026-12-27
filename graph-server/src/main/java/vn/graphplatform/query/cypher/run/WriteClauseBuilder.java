package vn.graphplatform.query.cypher.run;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.AllRows;
import vn.graphplatform.query.cypher.operator.EachRow;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.shared.error.DomainException;

/** Dựng những mệnh đề ghi: CREATE, MERGE, SET, DELETE. Việc ghi thật nằm ở {@link WriteClauses}. */
final class WriteClauseBuilder {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ClausePlanner planner;
    private final SemanticChecker checker;
    private final WriteClauses writeClauses;

    WriteClauseBuilder(QueryContext context, OperationRecorder operations, ClausePlanner planner) {
        this.context = context;
        this.operations = operations;
        this.planner = planner;
        this.checker = context.checker();
        this.writeClauses = context.writeClauses();
    }

    RowConsumer buildCreate(Clause.Create create, Map<String, VariableKind> scope, NextClause next) {
        Map<String, VariableKind> after = checker.create(create.patterns(), scope, false);
        PlanOperation operation = operations.add(Kind.CREATE, textOf(create.patterns()), operations.expected());
        return operations.connect(
                operation,
                next.after(after),
                to -> new EachRow(context.memory(), (row, out) -> out.row(createAll(create.patterns(), row)), to));
    }

    private Row createAll(List<Pattern> patterns, Row row) {
        Row now = row;
        for (Pattern pattern : patterns) {
            now = writeClauses.create(pattern, now);
        }
        return now;
    }

    RowConsumer buildSet(Clause.Set set, Map<String, VariableKind> scope, NextClause next) {
        verify(set.items(), scope);
        String detail = set.items().stream().map(WriteClauseBuilder::targetOf).collect(Collectors.joining(", "));
        return operations.connect(
                operations.add(Kind.SET, detail, operations.expected()),
                next.after(scope),
                to -> new EachRow(
                        context.memory(),
                        (row, out) -> {
                            writeClauses.assign(set.items(), row);
                            return out.row(row);
                        },
                        to));
    }

    private static String targetOf(Clause.Assignment item) {
        String target = ExprText.of(item.target());
        return item.key() == null ? target : target + "." + item.key();
    }

    /** Phải đủ mọi dòng mới xóa: xóa sớm một đỉnh thì những dòng sau không còn đọc được nó. */
    RowConsumer buildDelete(Clause.Delete delete, Map<String, VariableKind> scope, NextClause next) {
        delete.elements().forEach(element -> checker.verify(element, scope));
        String detail = delete.elements().stream().map(ExprText::of).collect(Collectors.joining(", "));
        return operations.connect(
                operations.add(Kind.DELETE, detail, operations.expected()),
                next.after(scope),
                to -> new AllRows(context.memory(), rows -> writeClauses.delete(delete, rows), to));
    }

    RowConsumer buildMerge(Clause.Merge merge, Map<String, VariableKind> scope, NextClause next) {
        List<Pattern> patterns = List.of(merge.pattern());
        Map<String, VariableKind> after = checker.create(patterns, scope, true);
        verify(merge.onCreate(), after);
        verify(merge.onMatch(), after);
        Double before = operations.expected();
        MatchPlan plan = planner.plan(merge, patterns, null, scope);
        boolean single = after.size() - scope.size() == 1;
        return operations.connect(
                operations.add(Kind.MERGE, textOf(patterns), before),
                next.after(after),
                to -> new EachRow(context.memory(), (row, out) -> merge(merge, plan, single, row, out), to));
    }

    /**
     * Tìm trước, không thấy mới thêm.
     *
     * @param single mẫu chỉ thêm đúng một đỉnh hoặc một cạnh
     */
    private boolean merge(Clause.Merge merge, MatchPlan plan, boolean single, Row row, RowConsumer out) {
        List<Row> found = find(plan, row);
        List<Clause.Assignment> changes = merge.onMatch();
        if (found.isEmpty()) {
            try {
                found.add(writeClauses.create(merge.pattern(), row));
                changes = merge.onCreate();
            } catch (DomainException e) {
                // Giao dịch khác có thể vừa thêm đúng thứ này, nên tìm lại. Chỉ làm được khi lần thêm hỏng chưa để lại
                // gì.
                found = single ? find(plan, row) : List.of();
                if (found.isEmpty()) {
                    throw e;
                }
            }
        }
        for (Row result : found) {
            writeClauses.assign(changes, result);
            out.row(result);
        }
        return true;
    }

    private List<Row> find(MatchPlan plan, Row row) {
        List<Row> found = new ArrayList<>();
        context.matcher().match(plan, row, found::add);
        return found;
    }

    private void verify(List<Clause.Assignment> items, Map<String, VariableKind> scope) {
        for (Clause.Assignment item : items) {
            checker.verify(item.target(), scope);
            if (item.key() != null) {
                checker.property(item.key());
            }
            checker.verify(item.value(), scope);
        }
    }

    private static String textOf(List<Pattern> patterns) {
        return patterns.stream().map(ExprText::of).collect(Collectors.joining(", "));
    }
}

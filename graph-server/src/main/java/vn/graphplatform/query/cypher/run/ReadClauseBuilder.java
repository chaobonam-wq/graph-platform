package vn.graphplatform.query.cypher.run;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.EachRow;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Row;

/** Dựng những mệnh đề chỉ đọc: MATCH, UNWIND và các lệnh {@code CALL db.…} liệt kê tên. */
final class ReadClauseBuilder {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ClausePlanner planner;
    private final SemanticChecker checker;

    ReadClauseBuilder(QueryContext context, OperationRecorder operations, ClausePlanner planner) {
        this.context = context;
        this.operations = operations;
        this.planner = planner;
        this.checker = context.checker();
    }

    RowConsumer buildMatch(Clause.Match match, Map<String, VariableKind> scope, NextClause next) {
        Map<String, VariableKind> after = checker.bind(match.patterns(), scope);
        if (match.where() != null) {
            checker.verify(match.where(), after);
        }
        MatchPlan plan = planner.plan(match, match.patterns(), match.where(), scope);
        if (!match.optional()) {
            return new EachRow(
                    context.memory(), (row, out) -> context.matcher().match(plan, row, out::row), next.after(after));
        }
        List<String> added =
                after.keySet().stream().filter(name -> !scope.containsKey(name)).toList();
        return new EachRow(context.memory(), (row, out) -> matchOptional(plan, added, row, out), next.after(after));
    }

    /** Không tìm thấy gì thì vẫn đưa ra một dòng, với mọi biến mới là null. */
    private boolean matchOptional(MatchPlan plan, List<String> added, Row row, RowConsumer out) {
        boolean[] found = {false};
        boolean more = context.matcher().match(plan, row, result -> {
            found[0] = true;
            return out.row(result);
        });
        if (found[0]) {
            return more;
        }
        Row empty = row;
        for (String name : added) {
            empty = empty.with(name, null);
        }
        return out.row(empty);
    }

    RowConsumer buildUnwind(Clause.Unwind unwind, Map<String, VariableKind> scope, NextClause next) {
        checker.verify(unwind.list(), scope);
        Map<String, VariableKind> after = withNewVariable(scope, unwind.variable());
        PlanOperation operation =
                operations.add(Kind.UNWIND, ExprText.of(unwind.list()) + " AS " + unwind.variable(), null);
        return operations.connect(
                operation,
                next.after(after),
                to -> new EachRow(context.memory(), (row, out) -> unwind(unwind, row, out), to));
    }

    private boolean unwind(Clause.Unwind unwind, Row row, RowConsumer out) {
        for (Object item : CypherValues.list(context.evaluator().value(unwind.list(), row))) {
            context.data().budget().step();
            if (!out.row(row.with(unwind.variable(), item))) {
                return false;
            }
        }
        return true;
    }

    RowConsumer buildListing(Clause.Listing listing, Map<String, VariableKind> scope, NextClause next) {
        Map<String, VariableKind> after = withNewVariable(scope, listing.variable());
        if (listing.where() != null) {
            checker.verify(listing.where(), after);
        }
        return operations.connect(
                operations.add(Kind.PROCEDURE, listing.variable(), null),
                next.after(after),
                to -> new EachRow(context.memory(), (row, out) -> listNames(listing, row, out), to));
    }

    private boolean listNames(Clause.Listing listing, Row row, RowConsumer out) {
        Expr where = listing.where();
        for (String name : listing.procedure().names(context.data().schema())) {
            Row found = row.with(listing.variable(), name);
            if ((where == null || context.evaluator().test(where, found)) && !out.row(found)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, VariableKind> withNewVariable(Map<String, VariableKind> scope, String variable) {
        check(!scope.containsKey(variable), "Đã có biến '%s'", variable);
        Map<String, VariableKind> after = new LinkedHashMap<>(scope);
        after.put(variable, VariableKind.VALUE);
        return after;
    }
}

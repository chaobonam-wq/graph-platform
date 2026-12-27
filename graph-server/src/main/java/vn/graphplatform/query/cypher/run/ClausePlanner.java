package vn.graphplatform.query.cypher.run;

import java.util.List;
import java.util.Map;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.plan.Planner;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;

/** Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần. */
final class ClausePlanner {
    private final QueryContext context;
    private final OperationRecorder operations;

    ClausePlanner(QueryContext context, OperationRecorder operations) {
        this.context = context;
        this.operations = operations;
    }

    /** @param where null là không có điều kiện */
    MatchPlan plan(Clause clause, List<Pattern> patterns, Expr where, Map<String, VariableKind> scope) {
        // Luồng giúp việc theo đúng kế hoạch của luồng chính.
        MatchPlan known = context.plans().get(clause);
        if (known != null) {
            return known;
        }
        MatchPlan plan = choose(patterns, where, scope);
        context.plans().put(clause, plan);
        return plan;
    }

    private MatchPlan choose(List<Pattern> patterns, Expr where, Map<String, VariableKind> scope) {
        Planner planner = context.matcher().planner();
        if (!operations.isOn()) {
            return planner.plan(patterns, where, scope::containsKey);
        }
        MatchPlan plan = planner.explain(patterns, where, scope::containsKey, operations.expected());
        operations.addAll(plan.operations());
        return plan;
    }
}

package vn.graphplatform.query.cypher.run;

import java.util.IdentityHashMap;
import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.eval.Evaluator;
import vn.graphplatform.query.cypher.match.PatternMatcher;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.profile.ProfileMeter;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.value.QueryMemory;

/**
 * Đồ nghề chung của một câu đang chạy. Câu nằm trong {@code CALL { … }} dùng chung bộ này với câu bên ngoài. Mỗi luồng
 * giúp việc có bộ riêng, nhưng theo đúng những gì luồng chính đã chọn.
 *
 * @param plans cách tìm đã chọn cho từng mệnh đề
 * @param projections những WITH và RETURN đã dựng
 */
record QueryContext(
        LimitedGraphSession data,
        Evaluator evaluator,
        SemanticChecker checker,
        WriteClauses writeClauses,
        boolean writing,
        Map<Clause, MatchPlan> plans,
        Map<Clause, Projection> projections) {

    /** @param profileMeter đo từng bước, null là không cần */
    static QueryContext of(LimitedGraphSession data, boolean writing, ProfileMeter profileMeter) {
        Evaluator evaluator = new Evaluator(data, profileMeter);
        return new QueryContext(
                data,
                evaluator,
                new SemanticChecker(data.schema()),
                new WriteClauses(data, evaluator),
                writing,
                new IdentityHashMap<>(),
                new IdentityHashMap<>());
    }

    /** Cho một luồng giúp việc. */
    QueryContext forHelper(LimitedGraphSession view, QueryMemory memory) {
        Evaluator own = new Evaluator(evaluator, view, memory);
        return new QueryContext(view, own, checker, writeClauses, false, plans, projections);
    }

    PatternMatcher matcher() {
        return evaluator.matcher();
    }

    QueryMemory memory() {
        return evaluator.memory();
    }
}

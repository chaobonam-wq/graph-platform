package vn.graphplatform.query.cypher.plan;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.model.QueryPlan.Advice;
import vn.graphplatform.schema.model.Schema;

/**
 * Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer). Có nhiều chỗ bắt đầu được thì mỗi chỗ được đi thử hết
 * mẫu trên giấy, với số dòng ước lượng từ kích cỡ thật của dữ liệu, rồi lấy cách phải đọc ít nhất. Chỉ có một cách đi
 * thì không hỏi kho gì cả.
 *
 * <p>Đường đi khi đọc code: {@link PlanDraft#complete} chọn từng bước, hỏi giá ở {@link CostEstimator}, còn lời khuyên
 * cho người viết câu thì {@link PlanAdvisor} gom.
 */
public final class Planner {
    private final Tools tools;

    /** Những thứ dùng chung cho mọi bản nháp của một câu. */
    record Tools(Schema schema, CostEstimator estimator, PlanAdvisor advisor) {}

    /** @param constants tính một biểu thức không dùng biến nào, null là chưa tính được */
    public Planner(LimitedGraphSession data, Function<Expr, Object> constants) {
        AccessPathEstimator accessPaths = new AccessPathEstimator(data, constants);
        CostEstimator estimator = new CostEstimator(data.schema(), new LabelSizes(data), accessPaths);
        this.tools = new Tools(data.schema(), estimator, new PlanAdvisor(data.schema()));
    }

    /** @param bound biến nào đã có giá trị từ trước */
    public MatchPlan plan(List<Pattern> patterns, Expr where, Predicate<String> bound) {
        return new PlanDraft(tools, patterns, where, bound, null).complete();
    }

    /**
     * Như {@link #plan}, nhưng kèm mô tả từng bước, và ghi thêm vào {@link #advice()}.
     *
     * @param rows trước mẫu này đang có khoảng bao nhiêu dòng
     */
    public MatchPlan explain(List<Pattern> patterns, Expr where, Predicate<String> bound, double rows) {
        return new PlanDraft(tools, patterns, where, bound, rows).complete();
    }

    /** Lời khuyên gom được từ những lần chọn có giải thích. */
    public List<Advice> advice() {
        return tools.advisor().advice();
    }
}

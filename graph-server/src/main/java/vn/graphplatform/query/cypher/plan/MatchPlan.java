package vn.graphplatform.query.cypher.plan;

import java.util.List;
import java.util.Optional;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.Schema;

/**
 * Thứ tự các bước để tìm một mẫu, do {@link Planner} chọn. Điều kiện nào kiểm tra được thì kiểm tra ngay, để không đi
 * tiếp từ những chỗ chắc chắn không khớp.
 *
 * @param operations mô tả của từng bước để giải thích cho người dùng, null nếu không ai cần
 */
public record MatchPlan(List<Step> steps, List<PlanOperation> operations) {
    /** Tên dùng cho điều kiện về ID, vì ID không phải một thuộc tính. */
    public static final String ID = "~id";

    /** Một bước của kế hoạch. Các bước được chạy lần lượt, bước sau dùng những gì bước trước tìm được. */
    public sealed interface Step {}

    /** Tìm trong cả đồ thị, theo loại và theo những điều kiện mà chỉ mục có thể giúp. */
    public record FindNode(Pattern.Node node, List<Hint> hints) implements Step {}

    /** Như trên với cạnh, tìm được cạnh thì biết luôn hai đầu. {@code others} là các cạnh không được trùng với nó. */
    public record FindEdge(
            Pattern.Edge edge,
            List<String> labels,
            Pattern.Node left,
            Pattern.Node right,
            boolean known,
            List<Hint> hints,
            List<String> others)
            implements Step {}

    /**
     * Đi theo cạnh từ một đỉnh đã biết.
     *
     * @param backward đang đi ngược từ phải sang trái so với mẫu
     * @param known đỉnh ở đầu kia cũng đã biết, chỉ cần kiểm tra
     */
    public record Expand(
            Pattern.Edge edge,
            List<String> labels,
            Pattern.Node from,
            Pattern.Node to,
            boolean backward,
            boolean known,
            List<String> others)
            implements Step {}

    /**
     * Tìm đường ngắn nhất giữa hai đỉnh đã biết, trong những đường đạt mọi điều kiện của câu.
     *
     * @param links điều kiện của từng cạnh, {@code nodes} là của từng đỉnh kể cả hai đầu; được kiểm tra ngay trong lúc
     *     tìm
     * @param whole điều kiện chỉ kiểm tra được khi đã có cả đường
     */
    public record Shortest(
            Pattern pattern,
            List<String> labels,
            List<Each> links,
            List<Each> nodes,
            List<Expr> whole,
            List<String> others)
            implements Step {
        public Pattern.Edge edge() {
            return pattern.edges().getFirst();
        }
    }

    /** Điều kiện mà mỗi cạnh hoặc mỗi đỉnh của đường đi phải đạt, khi nó mang tên {@code variable}. */
    public record Each(String variable, Expr condition) {}

    /** Bỏ những dòng không đạt điều kiện này. */
    public record Filter(Expr condition) implements Step {}

    /** Đặt tên cho cả đường đi, sau khi mọi đỉnh và cạnh của nó đã được tìm thấy. */
    public record NamePath(Pattern pattern) implements Step {}

    /**
     * Điều kiện dạng {@code biến.key operator value}, tính được giá trị trước khi tìm biến đó.
     *
     * @param source cả điều kiện, như trong câu
     */
    public record Hint(String key, Operator operator, Expr value, Expr source) {
        /** Điều kiện để tìm trong kho, khi đã biết giá trị. Rỗng là không giúp được gì cho việc tìm. */
        public Optional<Condition> condition(Schema schema, Object value) {
            if (operator != Operator.SEARCH) {
                return LimitedGraphSession.condition(schema.property(key), operator, value);
            }
            return value instanceof String ? Optional.of(new Condition(key, operator, value)) : Optional.empty();
        }
    }
}

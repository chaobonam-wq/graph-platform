package vn.graphplatform.query.cypher.plan;

import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/** Ước lượng số dòng và chi phí của từng bước, từ kích cỡ thật của dữ liệu. */
final class CostEstimator {
    /** Chi phí để đi theo một cạnh. Đo bằng SpeedCheck rồi làm tròn. */
    private static final double WALK_COST = 1.5;

    /** Số bước nhiều nhất được tính khi mẫu không giới hạn, vì sau đó con số đã quá lớn để so sánh. */
    private static final int COUNTED_STEPS = 8;

    /** Chặn trên, để nhân mãi không ra vô cực. */
    static final double MOST = 1e15;

    private final Schema schema;
    private final LabelSizes labelSizes;
    private final AccessPathEstimator accessPaths;

    CostEstimator(Schema schema, LabelSizes labelSizes, AccessPathEstimator accessPaths) {
        this.schema = schema;
        this.labelSizes = labelSizes;
        this.accessPaths = accessPaths;
    }

    AccessPath accessPath(SearchStart start) {
        List<? extends Label> labels = start.isNode() ? vertexLabels(start.labels()) : edgeLabels(start.labels());
        return accessPaths.estimate(labels, start.hints());
    }

    private List<? extends Label> vertexLabels(List<String> names) {
        return names.isEmpty()
                ? schema.vertexLabels()
                : names.stream().distinct().map(schema::vertexLabel).toList();
    }

    List<EdgeLabel> edgeLabels(List<String> names) {
        return names.isEmpty()
                ? schema.edgeLabels()
                : names.stream().map(schema::edgeLabel).toList();
    }

    /**
     * Việc đi theo một cạnh của mẫu, tính cho một dòng.
     *
     * @param ends mỗi dòng thành khoảng bao nhiêu dòng
     */
    record Walk(double cost, double ends) {}

    /**
     * Mỗi đỉnh có trung bình bao nhiêu cạnh kiểu này thì số dòng tăng lên bấy nhiêu lần.
     *
     * @param backward đi từ phải sang trái so với mẫu
     * @param into đỉnh ở đầu kia cũng đã biết, nên chỉ giữ những cạnh tới đúng nó
     * @param types biến → những loại đỉnh nó có thể thuộc về, thiếu là không biết
     */
    Walk walk(Hop hop, boolean backward, boolean into, Map<String, List<String>> types) {
        Pattern.Edge edge = hop.edge();
        Pattern.Node to = backward ? hop.left() : hop.right();
        double degree = degree(hop, backward, types);
        double reads = 0;
        double ends = edge.many() && edge.least() == 0 ? 1 : 0;
        double level = 1;
        for (long step = 1; step <= Math.min(edge.many() ? edge.most() : 1, COUNTED_STEPS); step++) {
            level = Math.min(MOST, level * degree);
            reads += level;
            if (!edge.many() || step >= edge.least()) {
                ends += level;
            }
        }
        if (into) {
            ends /= Math.max(1, labelSizes.vertices(types.getOrDefault(to.variable(), List.of())));
        }
        return new Walk(AccessPathEstimator.POINT_COST + reads * WALK_COST, ends);
    }

    private double degree(Hop hop, boolean backward, Map<String, List<String>> types) {
        Pattern.Edge edge = hop.edge();
        Pattern.Node from = backward ? hop.right() : hop.left();
        Pattern.Node to = backward ? hop.left() : hop.right();
        List<String> near = types.getOrDefault(from.variable(), List.of());
        List<String> far = edge.many() ? List.of() : types.getOrDefault(to.variable(), List.of());
        boolean out = edge.direction() != (backward ? Direction.OUT : Direction.IN);
        boolean in = edge.direction() != (backward ? Direction.IN : Direction.OUT);
        double degree = 0;
        for (EdgeLabel label : edgeLabels(hop.labels())) {
            if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
                continue;
            }
            if (out) {
                degree += degree(label, label.sourceLabel(), label.targetLabel(), near, far);
            }
            if (in) {
                degree += degree(label, label.targetLabel(), label.sourceLabel(), near, far);
            }
        }
        return degree;
    }

    private double degree(EdgeLabel label, String start, String end, List<String> near, List<String> far) {
        boolean wrongStart = !near.isEmpty() && !near.contains(start);
        boolean wrongEnd = !far.isEmpty() && !far.contains(end);
        if (wrongStart || wrongEnd) {
            return 0;
        }
        double starts = labelSizes.vertices(near.isEmpty() ? List.of(start) : near);
        return labelSizes.edges(label.name()) / Math.max(1, starts);
    }

    /**
     * Điều kiện này giữ lại bao nhiêu phần. Có chỉ mục thì hỏi được số thật, còn không thì đoán theo kiểu so sánh.
     *
     * @param counted những điều kiện đã được tính vào số dòng từ trước
     */
    double selectivity(Expr condition, Map<String, List<String>> types, Set<Expr> counted) {
        if (counted.contains(condition)) {
            return 1;
        }
        return switch (condition) {
            // Loại đã được tính khi tìm đỉnh và khi đi theo cạnh.
            case Expr.HasLabel _ -> 1;
            case Expr.UnaryOf(Expr.Unary operator, Expr operand) ->
                switch (operator) {
                    case NOT -> Math.max(0.05, 1 - selectivity(operand, types, counted));
                    case IS_NULL -> 0.1;
                    default -> operand instanceof Expr.Variable ? 1 : 0.9;
                };
            case Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right) ->
                switch (operator) {
                    case AND -> selectivity(left, types, counted) * selectivity(right, types, counted);
                    case OR -> Math.min(1, selectivity(left, types, counted) + selectivity(right, types, counted));
                    case NEQ -> 0.9;
                    case LT, LTE, GT, GTE, IN, EQ -> measuredShare(condition, types);
                    default -> 0.1;
                };
            case Expr.Call call when call.function().equals("search") -> measuredShare(condition, types);
            default -> 0.5;
        };
    }

    private double measuredShare(Expr condition, Map<String, List<String>> types) {
        for (Map.Entry<String, List<String>> type : types.entrySet()) {
            Hint hint = IndexHints.of(schema, condition, type.getKey());
            if (hint == null) {
                continue;
            }
            double all = Math.max(1, labelSizes.vertices(type.getValue()));
            if (hint.key().equals(MatchPlan.ID)) {
                return Math.min(1, 1 / all);
            }
            AccessPath path = accessPaths.estimate(vertexLabels(type.getValue()), List.of(hint));
            return Math.min(1, path.rows() / all);
        }
        return 0.1;
    }
}

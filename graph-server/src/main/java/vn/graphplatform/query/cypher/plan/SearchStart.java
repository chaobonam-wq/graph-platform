package vn.graphplatform.query.cypher.plan;

import java.util.List;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.Pattern;

/**
 * Một chỗ bắt đầu tìm được: một đỉnh hoặc một cạnh của mẫu.
 *
 * @param hop bắt đầu từ cạnh này, null là bắt đầu từ {@code node}
 * @param hints những điều kiện giúp tìm ra nó
 * @param known cạnh này đã có từ trước, chỉ cần lấy hai đầu
 */
record SearchStart(Pattern.Node node, Hop hop, List<Hint> hints, boolean known) {
    static SearchStart atNode(Pattern.Node node, List<Hint> hints) {
        return new SearchStart(node, null, hints, false);
    }

    static SearchStart atEdge(Hop hop, List<Hint> hints, boolean known) {
        return new SearchStart(null, hop, hints, known);
    }

    boolean isNode() {
        return node != null;
    }

    boolean byId() {
        return hints.stream().anyMatch(hint -> hint.key().equals(MatchPlan.ID));
    }

    String variable() {
        return isNode() ? node.variable() : hop.edge().variable();
    }

    List<String> labels() {
        return isNode() ? node.labels() : hop.labels();
    }

    /** Viết lại như trong câu. */
    String text() {
        return isNode() ? ExprText.of(node) : ExprText.of(hop.edge());
    }

    /** @param path cách tìm đã ước lượng, null nếu không ai cần ước lượng */
    Kind kind(AccessPath path) {
        if (known) {
            return Kind.ENDS;
        }
        if (path != null && path.direct()) {
            return isNode() ? Kind.NODE_BY_ID : Kind.EDGE_BY_ID;
        }
        if (path != null && path.index() != null) {
            return isNode() ? Kind.NODE_BY_INDEX : Kind.EDGE_BY_INDEX;
        }
        if (path != null && labels().isEmpty()) {
            return isNode() ? Kind.ALL_NODES : Kind.ALL_EDGES;
        }
        return isNode() ? Kind.NODE_BY_LABEL : Kind.EDGE_BY_LABEL;
    }
}

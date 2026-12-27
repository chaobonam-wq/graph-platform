package vn.graphplatform.query.cypher.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import vn.graphplatform.query.cypher.plan.MatchPlan.Each;
import vn.graphplatform.query.cypher.plan.MatchPlan.Shortest;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.ExprVariables;

/**
 * Soạn bước tìm đường ngắn nhất. Điều kiện về chính đường đi phải xét trong lúc tìm: chọn xong một đường ngắn nhất rồi
 * mới xét thì bỏ sót đường khác đạt điều kiện.
 */
final class ShortestPlanner {
    private ShortestPlanner() {}

    /** Những biến chỉ có giá trị khi đã tìm ra đường. */
    static Set<String> ownVariables(Hop hop) {
        String path = hop.pattern().variable();
        String edges = hop.edge().variable();
        return path == null ? Set.of(edges) : Set.of(edges, path);
    }

    /**
     * @param conditions những điều kiện có nhắc tới đường đi
     * @param others các cạnh đã dùng, không được đi lại
     */
    static Shortest plan(Hop hop, List<Expr> conditions, List<String> others) {
        List<Each> edges = new ArrayList<>();
        List<Each> nodes = new ArrayList<>();
        List<Expr> whole = new ArrayList<>();
        for (Expr condition : conditions) {
            Each each = conditionOfEach(condition, ownVariables(hop));
            if (each == null) {
                whole.add(condition);
            } else if (aboutNodes((Expr.Quantified) condition)) {
                nodes.add(each);
            } else {
                edges.add(each);
            }
        }
        return new Shortest(hop.pattern(), hop.labels(), edges, nodes, whole, others);
    }

    static String describe(Hop hop, List<Expr> conditions) {
        if (conditions.isEmpty()) {
            return hop.text();
        }
        return hop.text() + " WHERE " + conditions.stream().map(ExprText::of).collect(Collectors.joining(" AND "));
    }

    private static boolean aboutNodes(Expr.Quantified condition) {
        return condition.list() instanceof Expr.Call call && call.function().equals("nodes");
    }

    /**
     * {@code all(r IN relationships(p) WHERE …)} và {@code none(…)} thì xét được từng cạnh, từng đỉnh một. Điều kiện
     * khác thì trả về null.
     */
    private static Each conditionOfEach(Expr condition, Set<String> own) {
        if (!(condition
                instanceof Expr.Quantified(Expr.Quantifier quantifier, String variable, Expr list, Expr where))) {
            return null;
        }
        if (!partsOfPath(list) || !Collections.disjoint(ExprVariables.of(where), own)) {
            return null;
        }
        return switch (quantifier) {
            case ALL -> new Each(variable, where);
            case NONE -> new Each(variable, new Expr.UnaryOf(Expr.Unary.NOT, where));
            default -> null;
        };
    }

    /** Danh sách này là các cạnh hoặc các đỉnh của một đường đi. */
    private static boolean partsOfPath(Expr list) {
        if (list instanceof Expr.Variable) {
            return true;
        }
        return list instanceof Expr.Call call
                && Set.of("nodes", "relationships").contains(call.function())
                && call.arguments().getFirst() instanceof Expr.Variable;
    }
}

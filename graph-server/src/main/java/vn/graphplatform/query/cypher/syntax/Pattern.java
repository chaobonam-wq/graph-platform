package vn.graphplatform.query.cypher.syntax;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import vn.graphplatform.graphdata.model.Direction;

/**
 * Một mẫu đường đi: {@code nodes[0] edges[0] nodes[1] edges[1] nodes[2]…}
 *
 * @param variable tên của cả đường đi, hoặc null
 */
public record Pattern(String variable, List<Node> nodes, List<Edge> edges, Choice choice) {
    /** Lấy những đường nào trong các đường khớp mẫu. */
    public enum Choice {
        EVERY,
        SHORTEST,
        ALL_SHORTEST
    }

    /** Đỉnh và cạnh không được đặt tên thì mang một tên ẩn bắt đầu bằng ký tự này, để mọi chỗ khác xử lý như nhau. */
    private static final String HIDDEN = "\0";

    /** Một đỉnh trong mẫu, ví dụ {@code (p:người {tên: 'An'})}. */
    public record Node(String variable, List<String> labels, Map<String, Expr> properties) {}

    /**
     * @param direction chiều nhìn từ trái sang phải
     * @param least cùng với {@code most} là số bước của mẫu nhiều bước như {@code *1..3}; cạnh thường thì {@code many}
     *     là false
     * @param start cùng với {@code end} là chỗ của cạnh trong câu, kể cả hai đầu mũi tên
     */
    public record Edge(
            String variable,
            List<String> labels,
            Map<String, Expr> properties,
            Direction direction,
            boolean many,
            long least,
            long most,
            int start,
            int end) {}

    public static String hidden(Object name) {
        return HIDDEN + name;
    }

    public static boolean named(String variable) {
        return !variable.startsWith(HIDDEN);
    }

    Pattern map(UnaryOperator<Expr> change) {
        return new Pattern(
                variable,
                nodes.stream()
                        .map(n -> new Node(n.variable, n.labels, Expr.map(n.properties, change)))
                        .toList(),
                edges.stream()
                        .map(e -> new Edge(
                                e.variable,
                                e.labels,
                                Expr.map(e.properties, change),
                                e.direction,
                                e.many,
                                e.least,
                                e.most,
                                e.start,
                                e.end))
                        .toList(),
                choice);
    }
}

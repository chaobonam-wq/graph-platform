package vn.graphplatform.execution.session;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;

/** Một phần đồ thị đủ nhỏ để vẽ được. Cạnh vào hình thì hai đầu của nó cũng vào. */
public final class DrawableGraph {
    static final int VERTICES = 1000;
    public static final int EDGES = 500;
    /** Khi nối các đỉnh sẵn có, mỗi đỉnh chỉ xem từng này cạnh, để một đỉnh có cả triệu cạnh không làm chậm cả hình. */
    private static final int LOOK_AT = 200;

    private final GraphReadSession view;
    private final int limit;
    private final Map<Object, Vertex> vertices = new LinkedHashMap<>();
    private final Map<EdgeId, Edge> edges = new LinkedHashMap<>();
    private boolean truncated;

    /** @param limit số đỉnh tối đa */
    public DrawableGraph(GraphReadSession view, int limit) {
        this.view = view;
        this.limit = limit;
    }

    /** Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu. */
    public boolean add(Vertex vertex) {
        if (vertices.containsKey(vertex.id())) {
            return true;
        }
        if (vertices.size() == limit) {
            return full();
        }
        vertices.put(vertex.id(), vertex);
        return true;
    }

    /** Thêm đỉnh có ID này, nếu còn. */
    public boolean addVertex(Object id) {
        Vertex vertex = vertices.containsKey(id) ? null : view.vertex(id);
        return vertex == null || add(vertex);
    }

    public boolean add(Edge edge) {
        if (edges.containsKey(edge.id())) {
            return true;
        }
        if (edges.size() == EDGES) {
            return full();
        }
        Vertex source = view.vertex(edge.source());
        Vertex target = view.vertex(edge.target());
        // Câu có ghi thì cạnh trong kết quả có thể vừa bị chính câu đó xóa mất một đầu.
        if (source == null || target == null) {
            return true;
        }
        if (!add(source) || !add(target)) {
            return full();
        }
        edges.put(edge.id(), edge);
        return true;
    }

    /**
     * Đỉnh nào trong hình chưa có cạnh thì thêm những cạnh nối nó với các đỉnh khác trong hình, để hình không phải là
     * các chấm rời rạc. Đỉnh đã có cạnh thì để nguyên, vì hình phải nói đúng điều câu truy vấn hỏi.
     */
    public void connect() {
        Set<Object> alone = new LinkedHashSet<>(vertices.keySet());
        edges.values().forEach(edge -> {
            alone.remove(edge.source());
            alone.remove(edge.target());
        });
        // Hai đỉnh cùng lẻ loi thì cạnh giữa chúng đã thấy từ chiều đi, không cần đọc lại từ chiều về.
        boolean both = alone.size() < vertices.size();
        for (Object vertex : alone) {
            boolean room =
                    near(vertex, Direction.OUT).allMatch(edge -> !vertices.containsKey(edge.target()) || add(edge))
                            && (!both
                                    || near(vertex, Direction.IN)
                                            .allMatch(edge -> !vertices.containsKey(edge.source()) || add(edge)));
            if (!room) {
                return;
            }
        }
    }

    private Stream<Edge> near(Object vertex, Direction direction) {
        return view.edges(vertex, direction, List.of()).limit(LOOK_AT);
    }

    /** Dạng giao diện đọc được. */
    public Map<String, Object> show() {
        return Map.of(
                "graph_view",
                GraphJson.of(vertices.values(), edges.values()),
                "graph_truncated",
                truncated,
                "graph_node_limit",
                limit,
                "graph_edge_limit",
                EDGES);
    }

    /** Ghi nhớ là hình còn thiếu. Luôn trả về false, để dừng ngay việc đang duyệt. */
    public boolean full() {
        truncated = true;
        return false;
    }
}

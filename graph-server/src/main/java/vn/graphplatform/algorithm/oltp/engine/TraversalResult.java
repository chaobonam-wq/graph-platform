package vn.graphplatform.algorithm.oltp.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.schema.model.Values;

/** Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm. */
public final class TraversalResult {
    /** Thứ tự của ID: số trước, số bé đứng trước số lớn, rồi mới tới chữ. */
    private static final Comparator<Object> BY_ID = Comparator.<Object>comparingInt(id -> id instanceof Number ? 0 : 1)
            .thenComparingLong(id -> id instanceof Number number ? number.longValue() : 0)
            .thenComparing(TraversalResult::text);

    private final Set<Object> vertices = new LinkedHashSet<>();
    private final Map<EdgeId, Edge> edges = new LinkedHashMap<>();
    private final List<TraversedPath> paths = new ArrayList<>();
    private final Map<String, Object> values = new LinkedHashMap<>();

    public TraversalResult vertex(Object id) {
        vertices.add(id);
        return this;
    }

    public TraversalResult vertices(Collection<?> ids) {
        vertices.addAll(ids);
        return this;
    }

    public TraversalResult edge(Edge edge) {
        edges.put(edge.id(), edge);
        return this;
    }

    public TraversalResult edges(Collection<Edge> some) {
        some.forEach(this::edge);
        return this;
    }

    public TraversalResult path(TraversedPath path) {
        paths.add(path);
        return vertex(path.start()).edges(path.edges());
    }

    /** Thêm một giá trị vào câu trả lời. Trong đó có thể có ID đỉnh, nằm trong List hay Map cũng được. */
    public TraversalResult with(String name, Object value) {
        values.put(name, value);
        return this;
    }

    public Set<Object> vertices() {
        return vertices;
    }

    public List<TraversedPath> paths() {
        return paths;
    }

    public Collection<Edge> edges() {
        return edges.values();
    }

    public Object value(String name) {
        return values.get(name);
    }

    /** Dạng giao diện đọc được. */
    public Map<String, Object> show(LimitedGraphSession graph) {
        DrawableGraph drawableGraph = graph.picture();
        // Cạnh kéo theo hai đầu của nó. Đã không đủ chỗ cho cạnh thì không thêm các đỉnh đứng rời nữa.
        if (edges.values().stream().allMatch(drawableGraph::add)) {
            vertices.stream().allMatch(drawableGraph::addVertex);
        }
        drawableGraph.connect();
        Map<String, Object> view = new LinkedHashMap<>(drawableGraph.show());
        if (!paths.isEmpty()) {
            view.put("paths", show(paths.stream().map(TraversedPath::vertices).toList()));
        }
        values.forEach((name, value) -> view.put(name, show(value)));
        return view;
    }

    /** Những đỉnh có điểm cao nhất, cao đứng trước. Bằng điểm thì xếp theo ID để lần nào chạy cũng như nhau. */
    public static Map<Object, Double> top(Map<Object, Double> scores, long limit) {
        Map<Object, Double> top = new LinkedHashMap<>();
        scores.entrySet().stream()
                .sorted(Map.Entry.<Object, Double>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry::getKey, BY_ID))
                .limit(limit)
                .forEach(entry -> top.put(entry.getKey(), entry.getValue()));
        return top;
    }

    static String text(Object id) {
        return Values.show(id).toString();
    }

    private static Object show(Object value) {
        return switch (value) {
            case Map<?, ?> map -> {
                Map<String, Object> shown = new LinkedHashMap<>();
                map.forEach((key, item) -> shown.put(text(key), show(item)));
                yield shown;
            }
            case Collection<?> items ->
                items.stream().map(TraversalResult::show).toList();
            case null, default -> Values.show(value);
        };
    }
}

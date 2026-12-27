package vn.graphplatform.algorithm.olap.engine;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;

/**
 * Nạp đồ thị từ kho vào {@link InMemoryGraph}: đánh số các đỉnh trước, rồi ghi mỗi cạnh thành hai số. Bỏ những đỉnh và
 * cạnh không thỏa {@code filter.vertex_expr}, {@code filter.edge_expr}.
 */
final class GraphLoader {
    private final AlgorithmRun algorithmRun;
    private final LimitedGraphSession view;
    private final CypherFilter cypherFilter;
    /** Số đỉnh và số cạnh trong kho, chưa trừ những cái bị bỏ. */
    private final int vertices;

    private final int edges;

    /** Số thứ tự → ID của đỉnh, và ngược lại. */
    private final Object[] ids;

    private final Map<Object, Integer> numbers;
    private final int[] from;
    private final int[] to;
    /** Null là không cần trọng số. */
    private double[] weights;

    private int edgesLoaded;

    GraphLoader(
            AlgorithmRun algorithmRun, LimitedGraphSession view, CypherFilter cypherFilter, int vertices, int edges) {
        this.algorithmRun = algorithmRun;
        this.view = view;
        this.cypherFilter = cypherFilter;
        this.vertices = vertices;
        this.edges = edges;
        this.ids = new Object[vertices];
        this.numbers = HashMap.newHashMap(vertices);
        this.from = new int[edges];
        this.to = new int[edges];
    }

    /**
     * @param weight thuộc tính số của cạnh cần nạp cùng, null nếu không cần
     * @param conditions những điều kiện mà đỉnh nào thỏa thì được đánh dấu
     */
    InMemoryGraph load(String weight, String... conditions) {
        loadVertices();
        loadEdges(weight);
        List<BitSet> marked = Arrays.stream(conditions).map(this::mark).toList();
        int size = numbers.size();
        return new InMemoryGraph(
                size == vertices ? ids : Arrays.copyOf(ids, size),
                numbers,
                AdjacencyArray.of(size, edgesLoaded, from, to, weights),
                AdjacencyArray.of(size, edgesLoaded, to, from, weights),
                marked);
    }

    private void loadVertices() {
        String condition = algorithmRun.algorithmParameters.text("filter.vertex_expr");
        if (condition != null) {
            cypherFilter.vertices(view, condition, this::addVertex);
        } else {
            forEach(view.vertices(Search.all()), this::addVertex);
        }
    }

    private void addVertex(Vertex vertex) {
        int number = numbers.size();
        if (numbers.putIfAbsent(vertex.id(), number) == null) {
            ids[number] = vertex.id();
            reportLoaded(number);
        }
    }

    private void loadEdges(String weight) {
        weights = weight == null ? null : new double[edges];
        Consumer<Edge> add = edge -> addEdge(edge, weight);
        String condition = algorithmRun.algorithmParameters.text("filter.edge_expr");
        if (condition != null) {
            cypherFilter.edges(view, condition, add);
        } else {
            forEach(view.edges(Search.all()), add);
        }
    }

    /** Cạnh có một đầu đã bị bỏ thì cũng bỏ. */
    private void addEdge(Edge edge, String weight) {
        Integer source = numbers.get(edge.source());
        Integer target = numbers.get(edge.target());
        if (source == null || target == null) {
            return;
        }
        int number = edgesLoaded++;
        from[number] = source;
        to[number] = target;
        if (weights != null) {
            weights[number] = weightOf(edge.properties().get(weight));
        }
        reportLoaded(vertices + (long) number);
    }

    /** Thời điểm thì tính bằng số mili giây. */
    private static double weightOf(Object value) {
        return switch (value) {
            case Number number -> number.doubleValue();
            case LocalDateTime time -> time.toInstant(ZoneOffset.UTC).toEpochMilli();
            case null, default -> Double.NaN;
        };
    }

    private BitSet mark(String condition) {
        BitSet marks = new BitSet(vertices);
        cypherFilter.vertices(view, condition, vertex -> {
            Integer number = numbers.get(vertex.id());
            if (number != null) {
                marks.set(number);
            }
        });
        return marks;
    }

    private void reportLoaded(long done) {
        algorithmRun.loaded(done, (long) vertices + edges);
    }

    private static <T> void forEach(Stream<T> all, Consumer<T> work) {
        try (all) {
            all.forEach(work);
        }
    }
}

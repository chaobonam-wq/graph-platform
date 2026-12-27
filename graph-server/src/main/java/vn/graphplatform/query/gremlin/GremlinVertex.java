package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.tinkerpop.gremlin.structure.Direction;
import org.apache.tinkerpop.gremlin.structure.Edge;
import org.apache.tinkerpop.gremlin.structure.Graph;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.structure.VertexProperty;
import org.apache.tinkerpop.gremlin.structure.util.ElementHelper;

/**
 * Đỉnh theo cách nhìn của TinkerPop. Đi qua cạnh thì mới biết ID và loại; thuộc tính chỉ được đọc khi có bước cần tới.
 */
final class GremlinVertex implements Vertex {
    private final GremlinGraph graph;
    private final Object id;
    private final String label;
    private vn.graphplatform.graphdata.model.Vertex loaded;

    GremlinVertex(GremlinGraph graph, vn.graphplatform.graphdata.model.Vertex vertex) {
        this(graph, vertex.id(), vertex.label());
        this.loaded = vertex;
    }

    GremlinVertex(GremlinGraph graph, Object id, String label) {
        this.graph = graph;
        this.id = id;
        this.label = label;
    }

    vn.graphplatform.graphdata.model.Vertex data() {
        if (loaded == null) {
            vn.graphplatform.graphdata.model.Vertex found = graph.data.vertex(id);
            loaded = found != null ? found : new vn.graphplatform.graphdata.model.Vertex(id, label, Map.of());
        }
        return loaded = graph.data.current(loaded);
    }

    @Override
    public Iterator<Edge> edges(Direction direction, String... labels) {
        return GremlinGraph.iterate(neighbours(direction, labels).map(edge -> new GremlinEdge(graph, edge)));
    }

    @Override
    public Iterator<Vertex> vertices(Direction direction, String... labels) {
        return GremlinGraph.iterate(neighbours(direction, labels).map(edge -> {
            boolean out = direction == Direction.OUT
                    || direction == Direction.BOTH && edge.source().equals(id);
            return out
                    ? new GremlinVertex(graph, edge.target(), edge.targetLabel())
                    : new GremlinVertex(graph, edge.source(), edge.sourceLabel());
        }));
    }

    private Stream<vn.graphplatform.graphdata.model.Edge> neighbours(Direction direction, String... labels) {
        // Gremlin coi out(null) là không đi theo loại nào, còn danh sách trống là đi theo mọi loại.
        List<String> wanted =
                Arrays.stream(labels).filter(label -> label != null).distinct().toList();
        if (labels.length > 0 && wanted.isEmpty()) {
            return Stream.empty();
        }
        Stream<vn.graphplatform.graphdata.model.Edge> edges =
                graph.data.edges(id, vn.graphplatform.graphdata.model.Direction.valueOf(direction.name()), wanted);
        // Câu có ghi thì lấy hết ra trước, để không vấp phải cạnh do chính nó thêm vào.
        return graph.data.writing() ? edges.toList().stream() : edges;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <V> Iterator<VertexProperty<V>> properties(String... keys) {
        List<VertexProperty<V>> found = new ArrayList<>();
        data().properties().forEach((key, value) -> {
            if (!GremlinProperties.wanted(key, keys)) {
                return;
            }
            // Mỗi giá trị của một danh sách là một thuộc tính riêng, nên has('thẻ', 'vip') khớp khi có một thẻ là vip.
            Collection<?> values = value instanceof List<?> items ? items : Collections.singletonList(value);
            int index = 0;
            for (Object item : values) {
                found.add(new GremlinProperties.OfVertex<>(this, key, (V) GremlinGraph.shown(item), index++));
            }
        });
        return found.iterator();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <V> VertexProperty<V> property(VertexProperty.Cardinality cardinality, String key, V value, Object... meta) {
        if (meta.length > 0) {
            throw VertexProperty.Exceptions.metaPropertiesNotSupported();
        }
        VertexProperty.Cardinality declared = graph.cardinality(key);
        if (cardinality != VertexProperty.Cardinality.single && declared == VertexProperty.Cardinality.single) {
            throw bad("Thuộc tính '%s' chỉ có một giá trị, không dùng được %s", key, cardinality);
        }
        Object before = data().properties().get(key);
        Object now = GremlinGraph.stored(value);
        boolean append = cardinality != VertexProperty.Cardinality.single && before != null && now != null;
        loaded = graph.data
                .editor()
                .updateVertex(id, Collections.singletonMap(key, append ? GremlinGraph.joined(before, now) : now));
        return value == null ? VertexProperty.empty() : new GremlinProperties.OfVertex<>(this, key, value, 0);
    }

    @Override
    public Edge addEdge(String label, Vertex target, Object... keyValues) {
        return graph.addEdge(label, id, target.id(), keyValues);
    }

    @Override
    public void remove() {
        graph.data.removeVertex(id);
    }

    @Override
    public Object id() {
        return id;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public Graph graph() {
        return graph;
    }

    @Override
    public boolean equals(Object other) {
        return ElementHelper.areEqual(this, other);
    }

    @Override
    public int hashCode() {
        return ElementHelper.hashCode(this);
    }

    @Override
    public String toString() {
        return "v[" + id + "]";
    }
}

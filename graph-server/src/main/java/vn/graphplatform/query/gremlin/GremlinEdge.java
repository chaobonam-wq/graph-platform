package vn.graphplatform.query.gremlin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.apache.tinkerpop.gremlin.structure.Direction;
import org.apache.tinkerpop.gremlin.structure.Edge;
import org.apache.tinkerpop.gremlin.structure.Graph;
import org.apache.tinkerpop.gremlin.structure.Property;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.structure.util.ElementHelper;

/** Cạnh theo cách nhìn của TinkerPop. */
final class GremlinEdge implements Edge {
    private final GremlinGraph graph;
    private vn.graphplatform.graphdata.model.Edge loaded;

    GremlinEdge(GremlinGraph graph, vn.graphplatform.graphdata.model.Edge edge) {
        this.graph = graph;
        this.loaded = edge;
    }

    vn.graphplatform.graphdata.model.Edge data() {
        return loaded = graph.data.current(loaded);
    }

    @Override
    public Iterator<Vertex> vertices(Direction direction) {
        Vertex source = new GremlinVertex(graph, loaded.source(), loaded.sourceLabel());
        Vertex target = new GremlinVertex(graph, loaded.target(), loaded.targetLabel());
        return switch (direction) {
            case OUT -> List.of(source).iterator();
            case IN -> List.of(target).iterator();
            case BOTH -> List.of(source, target).iterator();
        };
    }

    @Override
    @SuppressWarnings("unchecked")
    public <V> Iterator<Property<V>> properties(String... keys) {
        List<Property<V>> found = new ArrayList<>();
        data().properties().forEach((key, value) -> {
            if (GremlinProperties.wanted(key, keys)) {
                found.add(new GremlinProperties.OfEdge<>(this, key, (V) GremlinGraph.shown(value)));
            }
        });
        return found.iterator();
    }

    @Override
    public <V> Property<V> property(String key, V value) {
        loaded = graph.data.editor().updateEdge(loaded.id(), Collections.singletonMap(key, GremlinGraph.stored(value)));
        return value == null ? Property.empty() : new GremlinProperties.OfEdge<>(this, key, value);
    }

    @Override
    public void remove() {
        graph.data.editor().removeEdge(loaded.id());
    }

    @Override
    public Object id() {
        return loaded.id().toString();
    }

    @Override
    public String label() {
        return loaded.label();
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
        return "e[" + loaded.id() + "]";
    }
}

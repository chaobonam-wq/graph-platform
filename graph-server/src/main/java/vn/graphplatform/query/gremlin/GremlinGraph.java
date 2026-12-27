package vn.graphplatform.query.gremlin;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.apache.commons.configuration2.BaseConfiguration;
import org.apache.commons.configuration2.Configuration;
import org.apache.tinkerpop.gremlin.process.computer.GraphComputer;
import org.apache.tinkerpop.gremlin.process.traversal.TraversalStrategies;
import org.apache.tinkerpop.gremlin.structure.Edge;
import org.apache.tinkerpop.gremlin.structure.Graph;
import org.apache.tinkerpop.gremlin.structure.Transaction;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.structure.VertexProperty.Cardinality;
import org.apache.tinkerpop.gremlin.structure.service.ServiceRegistry;
import org.apache.tinkerpop.gremlin.structure.util.CloseableIterator;
import org.apache.tinkerpop.gremlin.structure.util.ElementHelper;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Search;

/**
 * Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface {@link Graph} của nó (mẫu thiết kế Adapter). TinkerPop lo
 * phần đọc câu và chạy từng bước, còn mọi lần đọc và ghi đều đi qua {@link LimitedGraphSession}. Mỗi lần chạy câu tạo
 * một đối tượng mới.
 */
public final class GremlinGraph implements Graph {
    static {
        TraversalStrategies strategies = TraversalStrategies.GlobalCache.getStrategies(Graph.class)
                .clone()
                .addStrategies(SearchStrategy.INSTANCE);
        // Không cho câu truy vấn gọi tên strategy này, nếu không withoutStrategies() sẽ tắt được phần kiểm tra trong
        // đó.
        TraversalStrategies.GlobalCache.denyStrategy(SearchStrategy.class);
        TraversalStrategies.GlobalCache.registerStrategies(GremlinGraph.class, strategies);
    }

    final LimitedGraphSession data;
    /** Những đỉnh và cạnh câu này vừa thêm, kèm thứ tự thêm. */
    private final Map<Object, Integer> added = new LinkedHashMap<>();

    GremlinGraph(LimitedGraphSession data) {
        this.data = data;
    }

    @Override
    public ServiceRegistry getServiceRegistry() {
        ServiceRegistry services = new ServiceRegistry();
        services.registerService(new SearchService(this));
        return services;
    }

    /** Tìm đỉnh, đọc tới đâu lấy tới đó. */
    Iterator<Vertex> searchVertices(Search search, Predicate<? super Vertex> matches) {
        return iterate(steady(data.vertices(search))
                .<Vertex>map(vertex -> new GremlinVertex(this, vertex))
                .filter(matches));
    }

    Iterator<Edge> searchEdges(Search search, Predicate<? super Edge> matches) {
        return iterate(steady(data.edges(search))
                .<Edge>map(edge -> new GremlinEdge(this, edge))
                .filter(matches));
    }

    @Override
    public Iterator<Vertex> vertices(Object... ids) {
        if (ids.length == 0) {
            return searchVertices(Search.all(), any -> true);
        }
        return Arrays.stream(ids)
                .map(id -> id instanceof Vertex vertex ? vertex.id() : id)
                .flatMap(id -> data.find(id).stream())
                .<Vertex>map(vertex -> new GremlinVertex(this, vertex))
                .toList()
                .iterator();
    }

    @Override
    public Iterator<Edge> edges(Object... ids) {
        if (ids.length == 0) {
            return searchEdges(Search.all(), any -> true);
        }
        return Arrays.stream(ids)
                .map(id -> id instanceof Edge edge ? edge.id() : id)
                .map(id -> data.edge(EdgeId.parse(id.toString(), data.schema())))
                .filter(Objects::nonNull)
                .<Edge>map(edge -> new GremlinEdge(this, edge))
                .toList()
                .iterator();
    }

    @Override
    public Vertex addVertex(Object... keyValues) {
        ElementHelper.legalPropertyKeyValueArray(keyValues);
        String label = ElementHelper.getLabelValue(keyValues)
                .orElseThrow(() -> new IllegalArgumentException("Thêm đỉnh phải nói rõ loại, ví dụ addV('người')"));
        Object id = ElementHelper.getIdValue(keyValues).orElse(null);
        vn.graphplatform.graphdata.model.Vertex vertex =
                data.editor().addVertex(label, id, properties(keyValues), IfExists.FAIL);
        added.put(vertex.id(), added.size());
        return new GremlinVertex(this, vertex);
    }

    Edge addEdge(String label, Object source, Object target, Object... keyValues) {
        ElementHelper.legalPropertyKeyValueArray(keyValues);
        vn.graphplatform.graphdata.model.Edge edge =
                data.editor().addEdge(label, source, target, properties(keyValues), IfExists.FAIL);
        added.put(edge.id(), added.size());
        return new GremlinEdge(this, edge);
    }

    /** Thuộc tính nhiều giá trị có thể được viết thành nhiều lần property() cùng tên. */
    private Map<String, Object> properties(Object[] keyValues) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (!(keyValues[i] instanceof String key)) {
                continue;
            }
            Object value = stored(keyValues[i + 1]);
            boolean more = properties.containsKey(key) && cardinality(key) != Cardinality.single;
            properties.put(key, more ? joined(properties.get(key), value) : value);
        }
        return properties;
    }

    static List<Object> joined(Object first, Object second) {
        List<Object> all = new ArrayList<>(first instanceof Collection<?> items ? items : List.of(first));
        if (second instanceof Collection<?> items) {
            all.addAll(items);
        } else {
            all.add(second);
        }
        return all;
    }

    Cardinality cardinality(String key) {
        return switch (data.schema().property(key).cardinality()) {
            case SINGLE -> Cardinality.single;
            case LIST -> Cardinality.list;
            case SET -> Cardinality.set;
        };
    }

    /** TinkerPop tính toán ngày giờ bằng OffsetDateTime. */
    static Object shown(Object value) {
        return value instanceof LocalDateTime time
                ? time.atZone(ZoneId.systemDefault()).toOffsetDateTime()
                : value;
    }

    static Object stored(Object value) {
        return switch (value) {
            case OffsetDateTime time ->
                time.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            case Collection<?> items -> items.stream().map(GremlinGraph::stored).toList();
            case null, default -> value;
        };
    }

    /**
     * Khi câu vừa quét vừa ghi thì chính những gì nó ghi có thể lọt vào chỗ sắp quét tới, và câu chạy mãi không hết. Vì
     * vậy mỗi lần quét bỏ qua thứ được thêm sau khi nó bắt đầu, và không trả một thứ hai lần.
     */
    private <E extends Element> Stream<E> steady(Stream<E> found) {
        if (!data.writing()) {
            return found;
        }
        int start = added.size();
        Set<Object> seen = new HashSet<>();
        return found.filter(element -> added.getOrDefault(element.id(), -1) < start && seen.add(element.id()));
    }

    static <E> CloseableIterator<E> iterate(Stream<E> stream) {
        Iterator<E> items = stream.iterator();
        return new CloseableIterator<>() {
            @Override
            public boolean hasNext() {
                return items.hasNext();
            }

            @Override
            public E next() {
                return items.next();
            }

            @Override
            public void close() {
                stream.close();
            }
        };
    }

    @Override
    public Features features() {
        return new GremlinFeatures(this);
    }

    @Override
    public <C extends GraphComputer> C compute(Class<C> type) {
        throw Exceptions.graphComputerNotSupported();
    }

    @Override
    public GraphComputer compute() {
        throw Exceptions.graphComputerNotSupported();
    }

    @Override
    public Transaction tx() {
        throw Exceptions.transactionsNotSupported();
    }

    @Override
    public Variables variables() {
        throw Exceptions.variablesNotSupported();
    }

    @Override
    public Configuration configuration() {
        return new BaseConfiguration();
    }

    @Override
    public void close() {}

    @Override
    public String toString() {
        return "graph";
    }
}

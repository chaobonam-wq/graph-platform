package vn.graphplatform.graphdata.session;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.SearchEstimate;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.read.AdjacencyReader;
import vn.graphplatform.graphdata.read.EdgeReader;
import vn.graphplatform.graphdata.read.LabelReader;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.read.VertexReader;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/**
 * Một lần đọc đồ thị. Chỉ dùng được bên trong {@link GraphDataService#read} hoặc {@link GraphDataService#write}; các
 * {@link Stream} trả ra cũng vậy. Lớp này chỉ là mặt tiền (mẫu <i>Facade</i>): việc đọc nằm ở các lớp trong thư mục
 * {@code read}.
 */
public class ReadSession implements GraphReadSession {
    protected final ReadContext context;
    private final LabelReader labels;
    private final VertexReader vertices;
    private final EdgeReader edges;
    private final AdjacencyReader adjacency;

    ReadSession(ReadContext context) {
        this.context = context;
        this.labels = new LabelReader(context);
        this.vertices = new VertexReader(context, labels);
        this.edges = new EdgeReader(context, labels);
        this.adjacency = new AdjacencyReader(context);
    }

    @Override
    public Schema schema() {
        return context.schema();
    }

    @Override
    public Vertex vertex(Object id) {
        return vertices.find(id);
    }

    @Override
    public Edge edge(EdgeId id) {
        return edges.find(id);
    }

    @Override
    public Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
        return adjacency.edges(vertex, direction, edgeLabels(labels));
    }

    @Override
    public List<ResultPart<Edge>> edgeParts(
            Object vertex, Direction direction, List<String> labels, EdgeId after, int most) {
        return adjacency.parts(vertex, direction == Direction.IN, edgeLabels(labels), after, most);
    }

    @Override
    public Stream<Vertex> vertices(Search search) {
        return vertices(search, () -> {});
    }

    @Override
    public Stream<Vertex> vertices(Search search, Runnable each) {
        return vertices.search(search, each);
    }

    @Override
    public Stream<Edge> edges(Search search) {
        return edges(search, () -> {});
    }

    @Override
    public Stream<Edge> edges(Search search, Runnable each) {
        return edges.search(search, each);
    }

    @Override
    public List<ResultPart<Vertex>> vertexParts(Search search, int most) {
        return vertices.parts(search, most);
    }

    @Override
    public List<ResultPart<Edge>> edgeParts(Search search, int most) {
        return edges.parts(search, most);
    }

    @Override
    public ResultSlice<Vertex> vertices(Search search, String after, long limit, Runnable each) {
        return vertices.search(search, after, limit, each);
    }

    @Override
    public Object vertexId(String label, Object id) {
        return Ids.parse(schema().vertexLabel(label), id);
    }

    @Override
    public Object vertexId(String label, List<?> keys) {
        return VertexReader.id(schema().vertexLabel(label), keys);
    }

    @Override
    public List<Element> slice(Label label, String after, String last, int limit) {
        return labels.slice(label, after, last, limit);
    }

    @Override
    public String note(String name) {
        byte[] content = context.rows().get(Table.NOTE, name.getBytes(StandardCharsets.UTF_8));
        return content == null ? null : new String(content, StandardCharsets.UTF_8);
    }

    @Override
    public boolean matches(Element element, List<Condition> conditions) {
        return context.matcher().matches(element, conditions);
    }

    @Override
    public List<ToLongFunction<Runnable>> countParts(Label label, int most) {
        return labels.countParts(label, most);
    }

    @Override
    public SearchEstimate estimate(Label label, List<Condition> conditions) {
        return labels.estimate(label, conditions);
    }

    /** Đếm đỉnh hoặc cạnh của một loại, dừng lại khi đủ {@code limit}. */
    public long count(Label label, long limit) {
        return labels.count(label, limit);
    }

    @Override
    public boolean whole() {
        return context.access().whole(Action.READ);
    }

    /** Các dòng của kho, cho những phần trong miền đọc loại dòng riêng của mình. */
    public StoreReader rows() {
        return context.rows();
    }

    private List<EdgeLabel> edgeLabels(List<String> names) {
        return names.stream().map(schema()::edgeLabel).toList();
    }
}

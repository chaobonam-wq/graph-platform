package vn.graphplatform.query.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.query.domain.Surroundings;
import vn.graphplatform.query.domain.VertexExpansion;
import vn.graphplatform.schema.model.EdgeLabel;

/** Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. */
@Service
public class ExploreService {
    /** Nhiều hơn thì hình rối, không còn nhìn ra gì. */
    public static final int DRAWN_VERTICES = 300;

    /**
     * Mở rộng một đỉnh có điều kiện thì chỉ xét chừng này cạnh, để một đỉnh có hàng triệu cạnh không giữ máy chủ quá
     * lâu.
     */
    private static final int EXAMINED_EDGES = 200_000;

    private final GraphDataService data;
    private final ExecutionService runner;
    private final VertexSearch vertexSearch;

    ExploreService(GraphDataService data, ExecutionService runner, VertexSearch vertexSearch) {
        this.data = data;
        this.runner = runner;
        this.vertexSearch = vertexSearch;
    }

    /**
     * @param next chỗ để xem tiếp, null là hết
     * @param complete false nếu đồ thị quá lớn nên có thể còn đỉnh khớp mà chưa dò tới
     */
    public record VertexPage(List<Vertex> vertices, String next, boolean complete) {}

    /**
     * Tìm đỉnh bằng chữ. Chưa gõ gì thì lật từng trang.
     *
     * @param label chỉ tìm trong loại đỉnh này, null là mọi loại
     * @param after {@code next} của trang trước, chỉ dùng khi chưa gõ gì
     */
    public VertexPage searchVertices(Graph graph, String text, String label, String after, int size) {
        return runner.readNow(graph, "Tìm: " + text, view -> {
            if (text.isBlank()) {
                return browseVertices(view, label, after, size);
            }
            return findVertices(view, text, label, size);
        });
    }

    private static VertexPage browseVertices(LimitedGraphSession view, String label, String after, int size) {
        Search search = label == null ? Search.all() : Search.label(label);
        ResultSlice<Vertex> page = view.vertices(search, after, size);
        return new VertexPage(page.items(), page.next(), true);
    }

    private VertexPage findVertices(LimitedGraphSession view, String text, String label, int size) {
        VertexSearch.Found found = vertexSearch.typed(view, text, label, size);
        return new VertexPage(found.vertices(), null, found.complete());
    }

    /** Hình ban đầu khi mở một đồ thị: ưu tiên những đỉnh có cạnh, còn chỗ thì thêm đỉnh đứng riêng. */
    public Map<String, Object> previewGraph(Graph graph) {
        return data.read(graph, ExploreService::previewGraph);
    }

    private static Map<String, Object> previewGraph(GraphReadSession view) {
        DrawableGraph picture = new DrawableGraph(view, DRAWN_VERTICES);
        view.edges(Search.all()).allMatch(picture::add);
        view.vertices(Search.all()).allMatch(picture::add);
        return picture.show();
    }

    /**
     * Mọi điều đồ thị biết về một đỉnh, để đọc chứ không để vẽ.
     *
     * @param edgeLabel chỉ xem loại quan hệ này, null là mọi loại
     * @param size mỗi loại quan hệ lấy tối đa ngần này cạnh
     */
    public Surroundings describeSurroundings(
            Graph graph, String vertexLabel, Object vertexId, String edgeLabel, int size) {
        return data.read(graph, view -> {
            Vertex start = requireVertex(view, vertexLabel, vertexId);
            List<EdgeLabel> labels = edgeLabel == null
                    ? Surroundings.labels(view, start)
                    : List.of(view.schema().edgeLabel(edgeLabel));
            return Surroundings.of(view, start, labels, size);
        });
    }

    /** Các cạnh gắn với một đỉnh và những đỉnh ở đầu kia, ở dạng để vẽ. */
    public Map<String, Object> expandVertex(Graph graph, VertexExpansion expansion) {
        return data.read(graph, view -> expandVertex(view, expansion));
    }

    private static Map<String, Object> expandVertex(GraphReadSession view, VertexExpansion expansion) {
        Vertex start = requireVertex(view, expansion.vertexLabel(), expansion.vertexId());
        DrawableGraph picture = new DrawableGraph(view, DRAWN_VERTICES);
        picture.add(start);
        if (expansion.everyLabel()) {
            addShareOfEachLabel(view, picture, start, expansion);
        }
        addRemainingEdges(view, picture, start, expansion);
        return picture.show();
    }

    /** Loại quan hệ nào cũng có phần trước đã, để một loại quá nhiều cạnh không chiếm hết hình. */
    private static void addShareOfEachLabel(
            GraphReadSession view, DrawableGraph picture, Vertex start, VertexExpansion expansion) {
        List<EdgeLabel> labels = Surroundings.labels(view, start);
        for (EdgeLabel label : labels) {
            edgesOfLabel(view, start, label, expansion.direction())
                    .limit(EXAMINED_EDGES / labels.size())
                    .filter(edge -> view.matches(edge, expansion.conditions()))
                    .limit(DRAWN_VERTICES / labels.size())
                    .allMatch(picture::add);
        }
    }

    private static Stream<Edge> edgesOfLabel(
            GraphReadSession view, Vertex start, EdgeLabel label, Direction direction) {
        if (direction == Direction.BOTH) {
            return Surroundings.of(view, start, label);
        }
        return view.edges(start.id(), direction, List.of(label.name()));
    }

    /** Còn chỗ thì lấy thêm, tới khi hình đầy hoặc đã xét đủ số cạnh. */
    private static void addRemainingEdges(
            GraphReadSession view, DrawableGraph picture, Vertex start, VertexExpansion expansion) {
        AtomicInteger examined = new AtomicInteger();
        view.edges(start.id(), expansion.direction(), expansion.edgeLabels()).allMatch(edge -> {
            if (examined.incrementAndGet() > EXAMINED_EDGES) {
                return picture.full();
            }
            return !view.matches(edge, expansion.conditions()) || picture.add(edge);
        });
    }

    private static Vertex requireVertex(GraphReadSession view, String label, Object id) {
        Vertex vertex = view.vertex(view.vertexId(label, id));
        if (vertex == null) {
            throw missing("Không có đỉnh '%s'", id);
        }
        return vertex;
    }
}

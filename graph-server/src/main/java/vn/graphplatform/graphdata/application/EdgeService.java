package vn.graphplatform.graphdata.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Vertex;

/** Xem, thêm, sửa, xóa từng cạnh. Mỗi hàm ghi là trọn một giao dịch: được hết hoặc không được gì. */
@Service
public class EdgeService {
    private final GraphDataService data;

    EdgeService(GraphDataService data) {
        this.data = data;
    }

    /**
     * Cạnh vừa thêm, kèm hai đầu để giao diện vẽ được cạnh nối tới một đỉnh chưa có trên hình.
     *
     * @param ends chỉ có một đỉnh nếu cạnh nối đỉnh với chính nó
     */
    public record AddedEdge(Edge edge, List<Vertex> ends) {}

    public Edge findEdge(Graph graph, String id) {
        Edge edge = data.read(graph, view -> view.edge(EdgeId.parse(id, view.schema())));
        if (edge == null) {
            throw missing("Không có cạnh '%s'", id);
        }
        return edge;
    }

    public AddedEdge addEdge(Graph graph, String label, Object source, Object target, Map<String, Object> properties) {
        return data.write(graph, session -> addEdge(session, label, source, target, properties));
    }

    private static AddedEdge addEdge(
            GraphWriteSession session, String label, Object source, Object target, Map<String, Object> properties) {
        Edge added = session.addEdge(label, source, target, properties);
        return new AddedEdge(added, endsOf(session, added));
    }

    private static List<Vertex> endsOf(GraphReadSession view, Edge edge) {
        return Stream.of(edge.source(), edge.target())
                .distinct()
                .map(view::vertex)
                .filter(Objects::nonNull)
                .toList();
    }

    /** Sửa những thuộc tính có trong {@code properties}, thuộc tính khác giữ nguyên. */
    public Edge updateEdge(Graph graph, String id, Map<String, Object> properties) {
        check(properties != null, "Chưa có thuộc tính nào để sửa");
        return data.write(graph, session -> session.updateEdge(EdgeId.parse(id, session.schema()), properties));
    }

    public void removeEdge(Graph graph, String id) {
        boolean removed = data.write(graph, session -> session.removeEdge(EdgeId.parse(id, session.schema())));
        if (!removed) {
            throw missing("Không có cạnh '%s'", id);
        }
    }
}

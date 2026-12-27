package vn.graphplatform.graphdata.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.VertexLabel;

/** Xem, thêm, sửa, xóa từng đỉnh. Mỗi hàm ghi là trọn một giao dịch: được hết hoặc không được gì. */
@Service
public class VertexService {
    private final SchemaCatalog schemas;
    private final GraphDataService data;

    VertexService(SchemaCatalog schemas, GraphDataService data) {
        this.schemas = schemas;
        this.data = data;
    }

    /** Kết quả một chương trình ở ngoài tính được cho một đỉnh, để ghi vào các thuộc tính OLAP của đỉnh đó. */
    public record ComputedValues(String label, Object id, Map<String, Object> values) {}

    public Vertex findVertex(Graph graph, String label, Object id) {
        Vertex vertex = data.read(graph, view -> view.vertex(view.vertexId(label, id)));
        return requireFound(vertex, id);
    }

    /** @param id chỉ cần với loại đỉnh do người dùng tự đặt ID */
    public Vertex addVertex(Graph graph, String label, Object id, Map<String, Object> properties) {
        return data.write(graph, session -> session.addVertex(label, id, properties));
    }

    /** Sửa những thuộc tính có trong {@code properties}, thuộc tính khác giữ nguyên. */
    public Vertex updateVertex(Graph graph, String label, Object id, Map<String, Object> properties) {
        check(properties != null, "Chưa có thuộc tính nào để sửa");
        // Giao diện gửi lại mọi thứ nó đang hiện, gồm cả kết quả thuật toán, mà kết quả thì không sửa được.
        Map<String, Object> changes = new HashMap<>(properties);
        changes.keySet().removeIf(AlgorithmResults::isResult);
        Vertex changed = data.write(graph, session -> session.updateVertex(session.vertexId(label, id), changes));

        // Đọc lại để có cả kết quả thuật toán đang hiện trên đỉnh.
        Vertex shown = data.read(graph, view -> view.vertex(changed.id()));
        return shown == null ? changed : shown;
    }

    /** Ghi kết quả tính toán lên những đỉnh có sẵn, tất cả trong một giao dịch. */
    public void writeComputedValues(Graph graph, List<ComputedValues> rows) {
        data.write(graph, session -> writeComputedValues(session, rows));
    }

    private static int writeComputedValues(GraphWriteSession session, List<ComputedValues> rows) {
        for (ComputedValues row : rows) {
            check(row.values() != null, "Đỉnh '%s' chưa có thuộc tính nào để ghi", row.id());
            session.writeOlap(session.vertexId(row.label(), row.id()), row.values());
        }
        return rows.size();
    }

    /** Xóa đỉnh cùng mọi cạnh của nó. */
    public void removeVertex(Graph graph, String label, Object id) {
        VertexLabel vertexLabel = schemas.seen(graph).vertexLabel(label);
        boolean removed = data.removeVertex(graph, Ids.parse(vertexLabel, id));
        if (!removed) {
            throw missing("Không có đỉnh '%s'", id);
        }
    }

    private static Vertex requireFound(Vertex vertex, Object id) {
        if (vertex == null) {
            throw missing("Không có đỉnh '%s'", id);
        }
        return vertex;
    }
}

package vn.graphplatform.graphdata.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;

/** Ghi lại một hình đã xuất ra file. Cả file là một giao dịch: một chỗ sai thì không ghi gì. */
@Service
public class GraphFileImport {
    /** Nhiều hơn thì dùng việc nhập dữ liệu, chỗ đó chạy nền và chia theo lô. */
    private static final int MOST = 20_000;

    /** Nội dung file, đúng dạng mà giao diện xuất ra. */
    public record GraphFile(List<VertexLine> vertices, List<EdgeLine> edges) {
        /** Một đỉnh trong file. */
        public record VertexLine(Object id, String label, Map<String, Object> properties) {}

        /** Một cạnh trong file. Hai đầu được ghi bằng ID của đỉnh. */
        public record EdgeLine(String label, Object source, Object target, Map<String, Object> properties) {}
    }

    private final GraphDataService data;

    GraphFileImport(GraphDataService data) {
        this.data = data;
    }

    /** @return những gì vừa ghi, theo dạng gửi cho giao diện */
    public Map<String, Object> write(Graph graph, GraphFile file) {
        List<GraphFile.VertexLine> vertices = file.vertices() == null ? List.of() : file.vertices();
        List<GraphFile.EdgeLine> edges = file.edges() == null ? List.of() : file.edges();
        check(
                !vertices.isEmpty() || !edges.isEmpty(),
                "File không có đỉnh hay cạnh nào. Hãy chọn file JSON đã xuất ra từ khung vẽ");
        check(
                vertices.size() + edges.size() <= MOST,
                "File có %d đỉnh và cạnh, ở đây nhận tối đa %d. Nhiều hơn thì dùng màn Nhập dữ liệu",
                vertices.size() + edges.size(),
                MOST);
        return data.write(graph, session -> {
            // Sang đồ thị khác thì cùng một đỉnh có thể mang ID khác, nên cạnh phải theo ID mới.
            Map<String, Object> moved = new HashMap<>();
            Map<Object, Vertex> written = new LinkedHashMap<>();
            for (int i = 0; i < vertices.size(); i++) {
                GraphFile.VertexLine line = vertices.get(i);
                Vertex vertex = at("Đỉnh", i, () -> add(session, line));
                moved.put(String.valueOf(line.id()), vertex.id());
                written.put(vertex.id(), vertex);
            }
            Map<Object, Edge> linked = new LinkedHashMap<>();
            for (int i = 0; i < edges.size(); i++) {
                GraphFile.EdgeLine line = edges.get(i);
                Edge edge = at(
                        "Cạnh",
                        i,
                        () -> session.addEdge(
                                line.label(),
                                moved.getOrDefault(String.valueOf(line.source()), line.source()),
                                moved.getOrDefault(String.valueOf(line.target()), line.target()),
                                own(line.properties())));
                linked.put(edge.id(), edge);
            }
            return GraphJson.of(written.values(), linked.values());
        });
    }

    private static Vertex add(GraphWriteSession session, GraphFile.VertexLine line) {
        Map<String, Object> properties = own(line.properties());
        IdStrategy strategy = session.schema().vertexLabel(line.label()).idStrategy();
        if (strategy == IdStrategy.AUTOMATIC && line.id() != null) {
            // Loại tự sinh ID mà nhập lại vào chính đồ thị cũ thì sửa đỉnh đang có, không tạo thêm một đỉnh giống hệt.
            Vertex known = session.vertex(session.vertexId(line.label(), line.id()));
            if (known != null && known.label().equals(line.label())) {
                return session.updateVertex(known.id(), properties);
            }
        }
        return session.addVertex(
                line.label(),
                strategy == IdStrategy.PRIMARY_KEY || strategy == IdStrategy.AUTOMATIC ? null : line.id(),
                properties);
    }

    /** File xuất ra có cả kết quả thuật toán đang hiện trên đỉnh, thứ đó không phải dữ liệu của người dùng. */
    private static Map<String, Object> own(Map<String, Object> properties) {
        Map<String, Object> own = new HashMap<>(properties == null ? Map.of() : properties);
        own.keySet().removeIf(AlgorithmResults::isResult);
        return own;
    }

    private interface Work<T> {
        T run();
    }

    /** Nói rõ sai ở chỗ nào trong file. Lỗi không phải do nội dung file, như thiếu quyền, thì giữ nguyên. */
    private static <T> T at(String kind, int index, Work<T> work) {
        try {
            return work.run();
        } catch (DomainException e) {
            if (e.code() != ErrorCode.INVALID_ARGUMENT && e.code() != ErrorCode.NOT_FOUND) {
                throw e;
            }
            throw bad("%s thứ %d trong file: %s", kind, index + 1, e.getMessage());
        }
    }
}

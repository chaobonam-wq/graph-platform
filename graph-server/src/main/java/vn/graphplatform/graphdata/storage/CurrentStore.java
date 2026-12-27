package vn.graphplatform.graphdata.storage;

import static vn.graphplatform.shared.error.DomainException.missing;

import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.store.engine.GraphStore;

/**
 * Kho mà một đồ thị đang dùng ngay lúc này. Xóa hết dữ liệu hay khôi phục bản sao đều đổi đồ thị sang kho khác, nên
 * phải hỏi lại mỗi lần.
 */
@Component
public class CurrentStore {
    private final GraphCatalog graphs;
    private final GraphStoreAccess storage;
    private final SchemaCatalog schemas;

    CurrentStore(GraphCatalog graphs, GraphStoreAccess storage, SchemaCatalog schemas) {
        this.graphs = graphs;
        this.storage = storage;
        this.schemas = schemas;
    }

    /** Bản mới nhất trong danh mục của đồ thị này. */
    public Graph graph(Graph graph) {
        return graphs.find(graph.id()).orElseThrow(() -> missing("Đồ thị '%s' vừa bị xóa", graph.name()));
    }

    public GraphStore of(Graph graph) {
        return storage.store(graph(graph));
    }

    /** Từ lúc hàm này trả về, mọi lần ghi đều theo schema mới nhất. */
    public void useLatestSchema(Graph graph) {
        Graph now = graph(graph);
        storage.store(now).useSchema(schemas.of(now).version());
    }
}

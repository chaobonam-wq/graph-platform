package vn.graphplatform.schema.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.persistence.SchemaStorage;

/** Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó. */
@Component
class SchemaReader {
    private final SchemaStorage storage;
    private final GraphCatalog graphs;
    /** Bản đã đọc của từng đồ thị. Mỗi bản biết phiên bản của mình nên không cần báo cho nhau khi schema đổi. */
    private final Map<Long, Schema> cache = new ConcurrentHashMap<>();

    SchemaReader(SchemaStorage storage, GraphCatalog graphs) {
        this.storage = storage;
        this.graphs = graphs;
    }

    /** Toàn bộ schema ở phiên bản của {@code graph}, hoặc mới hơn nếu vừa có người đổi. */
    Schema read(Graph graph) {
        Schema known = cache.get(graph.id());
        if (known != null && known.version() >= graph.version()) {
            return known;
        }
        Schema schema = readFromSql(graph);
        // Đang trong giao dịch thì có thể đang thấy những thay đổi chưa chắc được lưu, nên không nhớ lại.
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            cache.put(graph.id(), schema);
        }
        return schema;
    }

    /** Có người đổi đúng lúc đang đọc thì đọc lại, để phiên bản và nội dung luôn đi cùng nhau. */
    private Schema readFromSql(Graph graph) {
        while (true) {
            long version = currentVersion(graph);
            Schema schema = storage.loadSchema(graph.id(), version);
            if (currentVersion(graph) == version) {
                return schema;
            }
        }
    }

    private long currentVersion(Graph graph) {
        return graphs.find(graph.id())
                .orElseThrow(() -> missing("Đồ thị '%s' vừa bị xóa", graph.name()))
                .version();
    }

    void forget(long graphId) {
        cache.remove(graphId);
    }
}

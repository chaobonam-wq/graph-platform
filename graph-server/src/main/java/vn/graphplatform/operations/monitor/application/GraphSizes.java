package vn.graphplatform.operations.monitor.application;

import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.model.Table;

/** Đồ thị to chừng nào, hỏi thẳng từ kho. Nơi khác không cần biết đỉnh và cạnh nằm ở bảng nào. */
@Component
class GraphSizes {
    private final GraphStoreAccess storage;

    GraphSizes(GraphStoreAccess storage) {
        this.storage = storage;
    }

    /**
     * @param bytes dung lượng đĩa đang chiếm
     * @param vertices ước lượng, có thể tính cả phần vừa xóa chưa dọn
     * @param edges ước lượng như trên
     */
    record Size(long bytes, long vertices, long edges) {}

    Size of(Graph graph) {
        GraphStore store = storage.store(graph);
        return new Size(store.bytes(), store.estimate(Table.VERTEX), store.estimate(Table.OUT));
    }
}

package vn.graphplatform.catalog.storage;

import java.nio.file.Path;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.engine.GraphStores;

/** Từ đồ thị tới kho chứa đỉnh và cạnh của nó. */
public interface GraphStoreAccess {
    GraphStore store(Graph graph);

    /**
     * Thay toàn bộ đỉnh và cạnh bằng dữ liệu đã chuẩn bị sẵn trong một thư mục tạm của {@link GraphStores#temporary}.
     * Người đang đọc kho cũ được đọc nốt. Bên gọi phải thay schema trong cùng giao dịch.
     */
    Graph replace(Graph graph, Path prepared);
}

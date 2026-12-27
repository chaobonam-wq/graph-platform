package vn.graphplatform.catalog.api;

import java.util.List;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;

/** Những lựa chọn đi kèm một đồ thị. Đổi chúng không đụng tới dữ liệu. */
public interface GraphSettings {
    /** Hiện hoặc ẩn kết quả thuật toán trên đỉnh. */
    Graph showResults(Graph graph, boolean show);

    /** Đổi việc ghi lại thay đổi để gửi đi. Ghi lại thế nào là việc của miền {@code graphdata}. */
    Graph sendChanges(Graph graph, Changes changes);

    /** Những đồ thị đang gửi thay đổi ra ngoài. */
    List<Graph> sending();

    void makeDefault(Graph graph);
}

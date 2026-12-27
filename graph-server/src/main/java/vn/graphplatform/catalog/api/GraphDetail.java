package vn.graphplatform.catalog.api;

import java.util.Map;
import vn.graphplatform.catalog.model.Graph;

/** Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách. */
public interface GraphDetail {
    void describe(Graph graph, Map<String, Object> detail);
}

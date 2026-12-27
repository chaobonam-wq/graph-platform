package vn.graphplatform.schema.api;

import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/** Schema của từng đồ thị. */
public interface SchemaCatalog {
    /** Phần schema người hiện tại được biết. Trả gì cho người dùng xem thì phải lấy ở đây. */
    Schema seen(Graph graph);

    /** Toàn bộ schema ở phiên bản của {@code graph}, hoặc mới hơn nếu vừa có người đổi. Không xét quyền. */
    Schema of(Graph graph);

    /** Chạy câu lệnh schema. Một lệnh sai thì không lệnh nào được lưu. */
    void run(Graph graph, String script);

    /** Chạy thử câu lệnh schema mà không lưu gì. Báo lỗi đúng như khi chạy thật. */
    void check(Graph graph, String script);

    /** Báo chỉ mục đã dựng xong, hoặc dựng lỗi. */
    void indexBuilt(long graphId, long indexId, boolean success);

    /** Báo đã dọn xong mọi dòng của một chỉ mục bị bỏ. */
    void indexCleaned(long graphId, long indexId);

    /** Báo đã dọn xong mọi đỉnh hoặc cạnh của một loại bị xóa. */
    void labelCleaned(long graphId, Label label);
}

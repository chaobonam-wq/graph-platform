package vn.graphplatform.catalog.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import vn.graphplatform.catalog.model.Graph;

/**
 * Tra cứu đồ thị. Hầu hết các miền chỉ cần chừng này. Muốn đổi đồ thị thì dùng {@link GraphLifecycle} và
 * {@link GraphSettings}.
 */
public interface GraphCatalog {
    Graph get(String space, String name);

    /** Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa. */
    Optional<Graph> find(long id);

    /** Những đồ thị trong không gian mà người hiện tại được xem, dù chỉ một phần. */
    List<Graph> list(String space);

    List<Graph> all();

    /** Số đồ thị trong không gian, kể cả những đồ thị người hiện tại không được xem. */
    int count(String space);

    /** Tên kỹ thuật của từng không gian → tên hiển thị. */
    Map<String, String> spaceNames();

    /** Báo lỗi nếu không có không gian này. */
    void checkSpace(String space);
}

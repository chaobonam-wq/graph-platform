package vn.graphplatform.catalog.api;

import java.util.Map;
import vn.graphplatform.catalog.model.Graph;

/** Các biến của đồ thị: tên và giá trị do người dùng đặt. */
public interface GraphVariables {
    Map<String, Object> all(Graph graph);

    Object get(Graph graph, String name);

    /** Đặt giá trị, có rồi thì thay. */
    void put(Graph graph, String name, Object value);

    void delete(Graph graph, String name);

    /** Bỏ hết biến đang có, thay bằng những biến này. */
    void replace(Graph graph, Map<String, Object> values);
}

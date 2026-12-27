package vn.graphplatform.graphdata.model;

import java.util.Map;

/** Đỉnh hoặc cạnh. */
public sealed interface Element permits Vertex, Edge {
    Object id();

    /** Tên loại. */
    String label();

    /** Thuộc tính đang có giá trị, theo thứ tự khai báo. */
    Map<String, Object> properties();
}

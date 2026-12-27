package vn.graphplatform.query.model;

import java.util.Locale;

/** Cách người dùng hỏi đồ thị: hai ngôn ngữ truy vấn, và các thuật toán chọn sẵn trên màn hình. */
public enum Language {
    GREMLIN,
    CYPHER,
    ALGORITHM;

    /** Tên loại tác vụ khi câu chạy ở nền. Giao diện dựa vào tên này để cho xem kết quả. */
    public String task() {
        return name().toLowerCase(Locale.ROOT);
    }
}

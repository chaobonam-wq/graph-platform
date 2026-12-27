package vn.graphplatform.schema.api;

import vn.graphplatform.catalog.model.Graph;

/** Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục. */
public interface SchemaCopies {
    /**
     * Chép schema thành chữ. Phải gọi trong giao dịch đang giữ đồ thị, để đi cùng dữ liệu của đúng lúc này. Báo trùng
     * (409) nếu có chỉ mục hay loại nào đang dựng, đang dọn dở.
     */
    String export(Graph graph);

    /** Thay toàn bộ schema bằng một bản do {@link #export} viết ra. Kho dữ liệu phải được thay trong cùng giao dịch. */
    void restore(Graph graph, String exported);
}

package vn.graphplatform.ai.gateway.domain;

/**
 * Những việc cần tới mô hình. Việc nào cũng chọn mô hình riêng được, vì mô hình rẻ đủ để trò chuyện chưa chắc viết đúng
 * câu truy vấn.
 */
public enum ModelPurpose {
    /** Trả lời câu hỏi. QUERY và EXTRACT chưa chọn mô hình riêng thì dùng chung mô hình này. */
    CHAT("trả lời câu hỏi"),
    /** Viết câu truy vấn. */
    QUERY("viết câu truy vấn"),
    /** Tìm đỉnh và cạnh trong văn bản, gợi ý schema. */
    EXTRACT("dựng đồ thị từ văn bản"),
    /** Đổi chữ thành vector. Đây là loại mô hình khác hẳn nên không dùng chung được. */
    EMBEDDING("tìm theo nghĩa");

    private final String title;

    ModelPurpose(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}

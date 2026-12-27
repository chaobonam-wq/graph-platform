package vn.graphplatform.ai.gateway.domain;

/**
 * Lời dặn cho mô hình ở từng việc. Quản trị viên sửa được; schema và dữ liệu thì luôn do chương trình ghép thêm vào
 * sau.
 */
public enum Prompt {
    QUERY("Viết câu truy vấn"),
    PLAN("Đọc hiểu câu hỏi"),
    ANSWER("Trả lời câu hỏi"),
    EXTRACT("Tìm đỉnh và cạnh trong văn bản"),
    SCHEMA("Gợi ý cấu trúc từ văn bản");

    private final String title;

    Prompt(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}

package vn.graphplatform.query.cypher.check;

/** Một biến của câu mang thứ gì, biết được trước khi chạy. */
public enum VariableKind {
    NODE("đỉnh"),
    EDGE("cạnh"),
    EDGES("danh sách cạnh"),
    PATH("đường đi"),
    /** Chỉ biết là gì khi chạy. */
    VALUE("giá trị");

    private final String text;

    VariableKind(String text) {
        this.text = text;
    }

    String text() {
        return text;
    }

    /** Biến này chắc chắn là một đỉnh hoặc một cạnh. */
    boolean isElement() {
        return this == NODE || this == EDGE;
    }
}

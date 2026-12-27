package vn.graphplatform.ai.ask.domain;

import java.util.List;
import vn.graphplatform.query.api.VertexSearch.Named;

/**
 * Câu hỏi sau khi đã nhận ra những cái tên có thật trong đồ thị.
 *
 * @param names theo thứ tự trong câu
 * @param rest câu hỏi mà mỗi tên đã được thay bằng {@link #GAP}
 */
public record LinkedQuestion(List<LinkedName> names, String rest) {
    /** Đứng thay cho mỗi cái tên trong {@link #rest}. */
    public static final String GAP = "\uFFFC";

    /** Một cái tên viết trong câu hỏi, và những đỉnh mang tên đó. */
    public record LinkedName(String text, List<Named> vertices) {}
}

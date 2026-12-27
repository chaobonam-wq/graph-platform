package vn.graphplatform.ai.answer.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Một nguồn để trả lời câu hỏi.
 *
 * @param title nguồn này là gì
 * @param text nội dung viết cho mô hình đọc
 * @param brief cũng nội dung ấy nhưng viết gọn, để dùng khi thiếu chỗ. Không gọn hơn được thì giống {@code text}
 * @param view nội dung gửi cho giao diện
 */
public record AnswerSource(Kind kind, String title, String text, String brief, Map<String, ?> view) {
    /** Câu trả lời dựa vào đâu: kết quả một câu truy vấn, một phần đồ thị, hay một đoạn tài liệu. */
    public enum Kind {
        QUERY,
        GRAPH,
        DOCUMENT
    }

    /**
     * Thu các nguồn lại cho vừa {@code room} ký tự. Viết gọn trước, nguồn dài nhất làm trước; vẫn không vừa thì mới
     * phải cắt bớt.
     */
    public static List<AnswerSource> fit(List<AnswerSource> sources, int room) {
        List<AnswerSource> fitted = new ArrayList<>(sources);
        while (fitted.stream()
                        .mapToInt(answerSource -> answerSource.text.length())
                        .sum()
                > room) {
            // Không so độ dài hai bản: cả hai có thể đã bị cắt ở cùng một mức, mà bản gọn vẫn chứa được nhiều điều hơn.
            Optional<AnswerSource> longest = fitted.stream()
                    .filter(answerSource -> !answerSource.brief.equals(answerSource.text))
                    .max(Comparator.comparingInt(answerSource -> answerSource.text.length()));
            if (longest.isEmpty()) {
                return cut(fitted, room);
            }
            fitted.replaceAll(answerSource ->
                    answerSource == longest.get() ? answerSource.with(answerSource.brief) : answerSource);
        }
        return fitted;
    }

    private AnswerSource with(String shorter) {
        return new AnswerSource(kind, title, shorter, shorter, view);
    }

    /** Nguồn ngắn được giữ nguyên, chỗ còn lại chia đều cho những nguồn dài. */
    private static List<AnswerSource> cut(List<AnswerSource> sources, int room) {
        List<Integer> lengths = sources.stream()
                .map(answerSource -> answerSource.text.length())
                .sorted()
                .toList();
        int left = room;
        for (int i = 0; i < lengths.size(); i++) {
            int share = left / (lengths.size() - i);
            if (lengths.get(i) > share) {
                return sources.stream()
                        .map(answerSource -> answerSource.text.length() <= share
                                ? answerSource
                                : answerSource.with(GraphText.cut(answerSource.text, share)))
                        .toList();
            }
            left -= lengths.get(i);
        }
        return sources;
    }

    /** @param number số để câu trả lời nhắc tới nguồn này */
    public Map<String, Object> show(int number) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("number", number);
        shown.put("kind", kind);
        shown.put("title", title);
        shown.putAll(view);
        return shown;
    }

    /** Bọc trong thẻ, để mô hình phân biệt được đâu là dữ liệu, đâu là câu hỏi. */
    public String write(int number) {
        return "<nguồn số=\"" + number + "\" tên=\"" + title.replaceAll("[\"<>\\s]+", " ") + "\">\n"
                + text.replace("</nguồn", "< /nguồn") + "\n</nguồn>";
    }
}

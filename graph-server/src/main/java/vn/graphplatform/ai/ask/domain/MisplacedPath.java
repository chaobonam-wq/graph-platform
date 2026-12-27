package vn.graphplatform.ai.ask.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sửa ba kiểu viết sai chỗ mà mô hình nhỏ hay mắc. Một là đặt điều kiện vào giữa đường đi, như
 * {@code MATCH (a) WHERE a.tên = 'An'-[:quen]->(b)}: đúng ra điều kiện phải đứng sau cả đường. Hai là đợi tới RETURN
 * mới viết đường đi, như {@code MATCH (a) RETURN a, (a)-[r:quen]->(b), b}: đúng ra đường phải nằm trong MATCH. Ba là
 * lấy danh sách theo đường đi mà viết như lấy từ một danh sách có sẵn, {@code [r IN (a)-[r]->() | r]}: đúng ra là
 * {@code [(a)-[r]->() | r]}.
 *
 * <p>Bảo mô hình viết lại thì mất thêm một lần gọi, mà nó thường viết sai y như cũ. Chỉ dùng cho câu đã biết là hỏng:
 * câu đúng vẫn có thể viết {@code WHERE (a)-[:quen]->(b)}.
 *
 * <p>Đọc câu một lượt, gặp phần nào nhớ phần đó. Một biểu thức chính quy cho cả câu thì ngắn hơn, nhưng mô hình viết ra
 * một câu lạ là máy chủ có thể tính mãi không xong.
 */
public final class MisplacedPath {
    private static final Pattern TEXT =
            Pattern.compile("'(?:[^'\\\\]|\\\\.)*+(?:'|\\z)|\"(?:[^\"\\\\]|\\\\.)*+(?:\"|\\z)", Pattern.DOTALL);
    private static final String VERTEX = "\\([^()]*+\\)";
    /** Chỉ nhận đường mà cạnh có tên, vì phải có tên mới biết trả về gì ở chỗ đó. */
    private static final Pattern IN_RETURN = Pattern.compile("(?i)\\b(?<return>RETURN)\\b|(?<path>" + VERTEX
            + "\\s*+<?-\\[\\s*+(?<edge>[\\p{L}_][\\p{L}\\p{N}_]*+)[^\\[\\]]*+\\]->?\\s*+" + VERTEX + ")|[()\\[\\]]");

    private static final Pattern IN_WHERE = Pattern.compile(
            "(?i)\\b(?:(?<match>MATCH)|(?<where>WHERE))\\b|(?<steps>(?:<?-(?:\\[[^\\[\\]]*+\\])?+->?\\s*+" + VERTEX
                    + "\\s*+)++)|[\\[\\]]");
    private static final Pattern IN_LIST =
            Pattern.compile("(?i)\\[\\s*+(?<name>[\\p{L}_][\\p{L}\\p{N}_]*+\\s++IN\\s++)" + VERTEX + "\\s*+<?-");

    private MisplacedPath() {}

    public static String fix(String query) {
        // Chữ trong nháy có thể chứa ngoặc và từ khóa, nên che đi. Độ dài giữ nguyên để vị trí vẫn đúng với câu gốc.
        String shape = TEXT.matcher(query)
                .replaceAll(text -> Matcher.quoteReplacement(
                        text.group().substring(0, 1).repeat(text.group().length())));
        Matcher list = IN_LIST.matcher(shape);
        if (list.find()) {
            return query.substring(0, list.start("name")) + query.substring(list.end("name"));
        }
        String back = backToMatch(query, shape);
        return back.equals(query) ? conditionLast(query, shape) : back;
    }

    private static String backToMatch(String query, String shape) {
        Matcher part = IN_RETURN.matcher(shape);
        int start = -1;
        int items = -1;
        while (part.find()) {
            if (part.group("return") != null) {
                start = part.start();
                items = part.end();
            } else if (start >= 0 && part.group("path") != null && startsAnItem(shape.substring(items, part.start()))) {
                return query.substring(0, start) + "MATCH " + query.substring(part.start(), part.end()) + " RETURN "
                        + query.substring(items, part.start()).stripLeading() + part.group("edge")
                        + query.substring(part.end());
            } else {
                start = -1;
            }
        }
        return query;
    }

    private static boolean startsAnItem(String before) {
        return before.isBlank() || before.stripTrailing().endsWith(",");
    }

    private static String conditionLast(String query, String shape) {
        StringBuilder fixed = new StringBuilder();
        int copied = 0;
        int match = -1;
        int where = -1;
        Matcher part = IN_WHERE.matcher(shape);
        while (part.find()) {
            if (part.group("match") != null) {
                match = part.start();
                where = -1;
            } else if (part.group("where") != null) {
                if (match >= 0 && where < 0) {
                    where = part.start();
                }
            } else if (where >= 0) {
                String condition =
                        query.substring(where + "WHERE".length(), part.start()).strip();
                if (part.group("steps") != null && !condition.isEmpty()) {
                    fixed.append(query.substring(copied, where).stripTrailing())
                            .append(query.substring(part.start(), part.end()).strip())
                            .append(" WHERE ")
                            .append(condition)
                            .append(' ');
                    copied = part.end();
                }
                match = -1;
                where = -1;
            }
        }
        return copied == 0
                ? query
                : fixed.append(query.substring(copied)).toString().strip();
    }
}

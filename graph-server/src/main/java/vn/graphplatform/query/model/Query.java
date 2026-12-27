package vn.graphplatform.query.model;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Một câu cần chạy.
 *
 * @param parameters giá trị của các tham số trong câu: {@code $tên} trong Cypher, {@code tên} trong Gremlin
 */
public record Query(Language language, String text, Map<String, Object> parameters) {
    private static final int LONGEST = 20_000;
    private static final Pattern MEASURED = Pattern.compile("^\\s*+(?i:explain|profile)\\s++");

    public static void checkText(String text) {
        check(text != null && !text.isBlank(), "Chưa có câu truy vấn");
        check(text.length() <= LONGEST, "Câu truy vấn dài tối đa %d ký tự", LONGEST);
    }

    public Query {
        if (parameters == null) {
            parameters = Map.of();
        }
    }

    /** Cũng câu Cypher này, nhưng chỉ hỏi nó sẽ được chạy thế nào. */
    public Query explained() {
        return new Query(language, "EXPLAIN " + MEASURED.matcher(text).replaceFirst(""), parameters);
    }
}

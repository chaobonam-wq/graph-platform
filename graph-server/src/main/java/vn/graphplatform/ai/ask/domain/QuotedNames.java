package vn.graphplatform.ai.ask.domain;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;

/**
 * Bọc dấu ` cho những tên trong câu Cypher có khoảng trắng, gạch ngang hay ký tự lạ, như {@code nhân vật}.
 *
 * <p>Dặn mô hình thì nó vẫn hay quên, mà tên nào cần bọc thì máy chủ đã biết từ schema.
 */
public final class QuotedNames {
    /** Chuỗi, tên đã bọc và ghi chú thì giữ nguyên. */
    private static final String UNTOUCHED =
            "'(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\"|`[^`]*`|//[^\\n]*|/\\*(?s:.*?)\\*/";

    private static final String GAP = "\\s{0,9}";

    private QuotedNames() {}

    public static String fix(String query, Schema schema) {
        List<String> names = Stream.concat(
                        schema.everyLabel().stream().map(Label::name),
                        schema.properties().stream().map(PropertyKey::name))
                .distinct()
                .filter(name -> !plain(name) && !name.contains("`"))
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        if (names.isEmpty()) {
            return query;
        }
        String any = "(?:" + names.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")";
        // Tên loại đứng sau dấu : hoặc |, tên thuộc tính đứng sau dấu chấm, hoặc trong {…} và trước dấu hai chấm.
        Pattern places = Pattern.compile(UNTOUCHED + "|(?<name>(?<=[:|.]" + GAP + ")" + any
                + "(?![\\p{L}\\p{M}\\p{N}_])|(?<=[{,]" + GAP + ")" + any + "(?=\\s*:))");
        return places.matcher(query)
                .replaceAll(found -> Matcher.quoteReplacement(
                        found.group("name") == null ? found.group() : "`" + found.group() + "`"));
    }

    /** Tên loại hay tên thuộc tính, viết được vào câu Cypher. */
    static String quote(String name) {
        return plain(name) ? name : "`" + name.replace("`", "``") + "`";
    }

    /** Một giá trị chữ, viết được vào câu Cypher. */
    static String text(String value) {
        return "'" + escape(value) + "'";
    }

    static String escape(String value) {
        return value.replace("\\", "\\\\").replace("'", "\\'");
    }

    private static boolean plain(String name) {
        return !name.isEmpty()
                && (Character.isUnicodeIdentifierStart(name.codePointAt(0)) || name.charAt(0) == '_')
                && name.codePoints().allMatch(Character::isUnicodeIdentifierPart);
    }
}

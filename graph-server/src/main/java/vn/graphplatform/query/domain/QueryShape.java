package vn.graphplatform.query.domain;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.graphplatform.query.model.Language;

/**
 * Dạng chung của một câu: câu đó sau khi thay các giá trị cụ thể bằng dấu hỏi. Nhờ vậy "tìm người có mã 1" và "tìm
 * người có mã 2" được đếm chung một dòng khi thống kê.
 */
public final class QueryShape {
    /** Vừa với cột trong cơ sở dữ liệu. Hai câu dài giống nhau tới chừng này thì coi như một. */
    private static final int LONGEST = 1000;
    /**
     * Chuỗi không đóng thì kéo tới hết câu; nếu bỏ qua nó thì mỗi dấu nháy lại phải dò tới cuối một lần. Theo thứ tự:
     * chuỗi, số, tên, dấu mở ngoặc, dấu đóng ngoặc, dấu phẩy. Số bước đi trong {@code *1..3} thì để nguyên vì đó là câu
     * khác.
     */
    private static final Pattern TOKEN = Pattern.compile(
            "(?<text>'(?:[^'\\\\]|\\\\.)*+(?:'|\\\\?+\\z)|\"(?:[^\"\\\\]|\\\\.)*+(?:\"|\\\\?+\\z))"
                    + "|(?<number>(?<![.*$])\\b\\d++(?:\\.\\d++)?+\\b(?!\\.\\.))"
                    + "|(?<word>[\\p{L}_$][\\p{L}\\p{N}_$]*+)"
                    + "|(?<open>\\()|(?<close>\\))|(?<comma>,)",
            Pattern.DOTALL | Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern MANY = Pattern.compile("\\?(?:\\s*+,\\s*+\\?)++");
    private static final Pattern BLANK = Pattern.compile("\\s++");
    private static final Pattern PROFILE = Pattern.compile("^(?i:profile)\\s++");
    private static final Pattern EXPLAIN = Pattern.compile("^(?i:explain)\\s++");
    /** Trong Gremlin, nhãn và tên thuộc tính cũng viết như chuỗi. Chỉ chuỗi nằm trong những bước này mới là giá trị. */
    private static final Set<String> VALUES = Set.of(
            "V",
            "E",
            "hasId",
            "is",
            "eq",
            "neq",
            "gt",
            "gte",
            "lt",
            "lte",
            "within",
            "without",
            "between",
            "inside",
            "outside",
            "startingWith",
            "endingWith",
            "containing",
            "notStartingWith",
            "notEndingWith",
            "notContaining",
            "regex",
            "constant",
            "inject");
    /** Ở những bước này thì chữ đầu tiên là tên, các chữ sau là giá trị. */
    private static final Set<String> NAME_THEN_VALUE = Set.of("has", "property");

    private QueryShape() {}

    /** Rỗng nếu câu chỉ hỏi cách chạy: nó không chạy thật nên không được tính vào thống kê. */
    public static String of(Language language, String content) {
        String shape = language == Language.ALGORITHM ? algorithm(content) : question(language, content);
        return shape.length() <= LONGEST ? shape : shape.substring(0, LONGEST);
    }

    /** Thuật toán được ghi dưới dạng JSON, tên đứng trước tham số. */
    private static String algorithm(String content) {
        int params = content.indexOf(",\"params\"");
        return params < 0 ? content : content.substring(0, params) + "}";
    }

    private static String question(Language language, String content) {
        String shape = BLANK.matcher(MANY.matcher(bare(language, content)).replaceAll("?…"))
                .replaceAll(" ")
                .strip();
        return EXPLAIN.matcher(shape).lookingAt() ? "" : PROFILE.matcher(shape).replaceFirst("");
    }

    private static String bare(Language language, String content) {
        StringBuilder shape = new StringBuilder();
        Deque<Step> inside = new ArrayDeque<>();
        String word = "";
        Matcher token = TOKEN.matcher(content);
        while (token.find()) {
            Step step = inside.peek();
            boolean value = token.group("number") != null
                    || token.group("text") != null
                            && (language == Language.CYPHER || step == null || step.takesValue());
            token.appendReplacement(shape, value ? "?" : Matcher.quoteReplacement(token.group()));
            if (token.group("open") != null) {
                inside.push(new Step(word));
            } else if (token.group("close") != null) {
                inside.poll();
            } else if (token.group("comma") != null && step != null) {
                step.later = true;
            }
            word = token.group("word") == null ? "" : token.group("word");
        }
        return token.appendTail(shape).toString();
    }

    private static final class Step {
        private final String name;
        /** Đã qua dấu phẩy đầu tiên trong ngoặc. */
        private boolean later;

        private Step(String name) {
            this.name = name;
        }

        private boolean takesValue() {
            return VALUES.contains(name) || later && NAME_THEN_VALUE.contains(name);
        }
    }
}

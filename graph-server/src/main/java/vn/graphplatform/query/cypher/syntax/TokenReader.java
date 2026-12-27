package vn.graphplatform.query.cypher.syntax;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import vn.graphplatform.query.cypher.syntax.Token.Kind;

/** Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc. */
final class TokenReader {
    private static final Set<String> RESERVED = Set.of(
            "match",
            "optional",
            "where",
            "with",
            "return",
            "unwind",
            "union",
            "order",
            "skip",
            "limit",
            "create",
            "merge",
            "set",
            "remove",
            "delete",
            "detach",
            "and",
            "or",
            "xor",
            "not",
            "in",
            "is",
            "as",
            "case",
            "when",
            "then",
            "else",
            "end",
            "distinct",
            "on",
            "starts",
            "ends",
            "contains",
            "null",
            "true",
            "false");

    private final List<Token> tokens;
    private int at;

    TokenReader(String text) {
        this.tokens = Token.split(text);
    }

    // ---- Đọc từng từ ----

    Token peek() {
        return next(0);
    }

    Token next(int ahead) {
        return tokens.get(Math.min(at + ahead, tokens.size() - 1));
    }

    Token previous() {
        return tokens.get(at - 1);
    }

    /** Bỏ qua từ đang đứng. */
    void skip() {
        at++;
    }

    /** Chỗ đang đọc, để đọc thử không được thì {@link #backTo quay lại}. */
    int position() {
        return at;
    }

    void backTo(int position) {
        at = position;
    }

    /** Đúng từ này thì bước qua nó. */
    boolean accept(String expected) {
        if (!peek().is(expected)) {
            return false;
        }
        at++;
        return true;
    }

    /** Phải là từ này, không thì câu sai. */
    void expect(String expected) {
        if (!accept(expected)) {
            throw peek().wrong("cần '%s' nhưng lại gặp %s", expected, peek());
        }
    }

    /** @param what đang chờ cái gì, để viết vào câu báo lỗi */
    String name(String what) {
        if (!peek().name()) {
            throw peek().wrong("cần %s nhưng lại gặp %s", what, peek());
        }
        return tokens.get(at++).text();
    }

    /** Tên có thể có dấu chấm, ví dụ {@code db.labels}. */
    String dotted(String what) {
        StringBuilder full = new StringBuilder(name(what));
        while (accept(".")) {
            full.append('.').append(name(what));
        }
        return full.toString();
    }

    String variable() {
        Token token = peek();
        if (token.kind() == Kind.WORD && RESERVED.contains(token.text().toLowerCase(Locale.ROOT))) {
            throw token.wrong("%s là từ khóa nên không dùng làm tên biến được ở đây", token);
        }
        return name("một giá trị hoặc tên biến");
    }

    long integer() {
        Token token = tokens.get(at++);
        String digits = token.text();
        if (!digits.startsWith("0x") && !digits.startsWith("0X")) {
            // Long.decode coi số bắt đầu bằng 0 là số hệ tám, còn Cypher thì không.
            digits = digits.replaceFirst("^0+(?=\\d)", "");
        }
        try {
            return Long.decode(digits);
        } catch (NumberFormatException e) {
            throw token.wrong("số %s quá lớn", token.text());
        }
    }
}

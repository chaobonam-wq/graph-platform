package vn.graphplatform.schema.script;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc câu lệnh schema thành từng lệnh, mỗi lệnh là một chuỗi lời gọi nối nhau. Chỉ xem chữ viết có đúng cách không,
 * chưa cần biết từng lời gọi nghĩa là gì.
 */
final class SchemaScriptParser {
    private static final int LONGEST = 1_000_000;
    private static final Pattern TOKEN = Pattern.compile("""
            (?<skip>\\s++|//[^\\n]*+|/\\*.*?\\*/)\
            |'(?<single>[^'\\\\]*+(?:\\\\.[^'\\\\]*+)*+)'\
            |"(?<double>[^"\\\\]*+(?:\\\\.[^"\\\\]*+)*+)"\
            |(?<number>-?\\d{1,18})[lL]?\
            |(?<word>[A-Za-z_]\\w*+)\
            |(?<symbol>[().,;])""", Pattern.DOTALL);

    /** {@code value} là String có dấu nháy, Long, hoặc null khi là từ hay ký hiệu. */
    private record Token(String text, Object value, int line) {}

    private final List<Token> tokens;
    private int next;

    private SchemaScriptParser(List<Token> tokens) {
        this.tokens = tokens;
    }

    static List<List<ScriptCall>> parse(String script) {
        check(script != null && !script.isBlank(), "Chưa có câu lệnh khai báo cấu trúc nào");
        check(script.length() <= LONGEST, "Câu lệnh khai báo cấu trúc dài quá một triệu ký tự");
        SchemaScriptParser parser = new SchemaScriptParser(split(script));
        List<List<ScriptCall>> statements = new ArrayList<>();
        while (parser.next < parser.tokens.size()) {
            List<ScriptCall> calls = parser.statement();
            if (!calls.isEmpty()) {
                statements.add(calls);
            }
        }
        return statements;
    }

    // ---- Cắt chữ thành từng mẩu ----

    private static List<Token> split(String script) {
        List<Token> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(script);
        int at = 0;
        int line = 1;
        while (at < script.length()) {
            matcher.region(at, script.length());
            if (!matcher.lookingAt()) {
                String strange = script.substring(at, Math.min(at + 20, script.length()));
                throw bad("Dòng %d: không hiểu từ chỗ %s", line, strange.strip());
            }
            if (matcher.group("skip") == null) {
                tokens.add(token(matcher, line));
            }
            line += (int) matcher.group().chars().filter(c -> c == '\n').count();
            at = matcher.end();
        }
        return tokens;
    }

    private static Token token(Matcher matcher, int line) {
        String text = matcher.group();
        if (matcher.group("number") != null) {
            return new Token(text, Long.valueOf(matcher.group("number")), line);
        }
        if (matcher.group("single") != null || matcher.group("double") != null) {
            return new Token(text, unquoted(text, line), line);
        }
        return new Token(text, null, line);
    }

    private static String unquoted(String text, int line) {
        String inside = text.substring(1, text.length() - 1);
        try {
            return inside.replace("\\$", "$").translateEscapes();
        } catch (IllegalArgumentException e) {
            throw bad("Dòng %d: chuỗi %s có ký tự sau dấu \\ không hợp lệ", line, text);
        }
    }

    // ---- Ghép các mẩu thành lệnh ----

    /** {@code [graph.]schema[()].gọi(…).gọi(…)…[;]} */
    private List<ScriptCall> statement() {
        if (accept(";")) {
            return List.of();
        }
        if (accept("graph")) {
            expect(".");
        }
        expect("schema");
        if (accept("(")) {
            expect(")");
        }
        List<ScriptCall> calls = new ArrayList<>();
        while (accept(".")) {
            Token name = take();
            calls.add(new ScriptCall(name.text(), arguments(), name.line()));
        }
        accept(";");
        return calls;
    }

    private List<Object> arguments() {
        List<Object> args = new ArrayList<>();
        expect("(");
        while (!accept(")")) {
            if (!args.isEmpty()) {
                expect(",");
            }
            args.add(argument(take()));
        }
        return args;
    }

    private static Object argument(Token token) {
        if (token.value() != null) {
            return token.value();
        }
        return switch (token.text()) {
            case "true" -> true;
            case "false" -> false;
            default -> throw bad("Dòng %d: không hiểu '%s'", token.line(), token.text());
        };
    }

    private Token take() {
        check(next < tokens.size(), "Câu lệnh khai báo cấu trúc bị thiếu phần cuối");
        return tokens.get(next++);
    }

    private static boolean isSymbol(Token token, String text) {
        return token.value() == null && token.text().equals(text);
    }

    private boolean accept(String text) {
        if (next < tokens.size() && isSymbol(tokens.get(next), text)) {
            next++;
            return true;
        }
        return false;
    }

    private void expect(String text) {
        Token token = take();
        check(isSymbol(token, text), "Dòng %d: cần '%s' nhưng gặp %s", token.line(), text, token.text());
    }
}

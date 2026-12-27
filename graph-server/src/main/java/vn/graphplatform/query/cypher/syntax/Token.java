package vn.graphplatform.query.cypher.syntax;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.shared.error.DomainException;

/** Một từ hoặc một dấu trong câu, kèm vị trí để báo lỗi. */
public record Token(Kind kind, String text, int start, int end, int line, int column) {
    enum Kind {
        WORD,
        /** Tên viết trong dấu `…`, không bao giờ là từ khóa. */
        QUOTED,
        STRING,
        INTEGER,
        REAL,
        SYMBOL,
        END
    }

    private static final List<String> PAIRS = List.of("<=", ">=", "<>", "..", "=~", "+=");
    private static final String SINGLES = "()[]{}<>=+-*/%^,.:;|$!&";

    /** Có phải từ khóa hoặc dấu này không. Từ khóa viết hoa hay thường đều được. */
    boolean is(String expected) {
        return kind == Kind.WORD && text.equalsIgnoreCase(expected) || kind == Kind.SYMBOL && text.equals(expected);
    }

    boolean name() {
        return kind == Kind.WORD || kind == Kind.QUOTED;
    }

    public DomainException wrong(String message, Object... args) {
        return bad("Câu Cypher sai ở dòng %d, ký tự %d: %s", line, column, message.formatted(args));
    }

    @Override
    public String toString() {
        return kind == Kind.END ? "hết câu" : "'" + text + "'";
    }

    static List<Token> split(String text) {
        return new Reader(text).all();
    }

    private static final class Reader {
        private final String text;
        private final List<Token> tokens = new ArrayList<>();
        private int at;
        private int line = 1;
        private int lineStart;

        Reader(String text) {
            this.text = text;
        }

        List<Token> all() {
            while (true) {
                skipBlank();
                int start = at;
                int column = start - lineStart + 1;
                int startLine = line;
                if (at == text.length()) {
                    tokens.add(new Token(Kind.END, "", start, start, startLine, column));
                    return tokens;
                }
                Token here = new Token(Kind.SYMBOL, text.substring(at, at + 1), start, start, startLine, column);
                char first = text.charAt(at);
                Kind kind;
                String value;
                if (first == '\'' || first == '"') {
                    kind = Kind.STRING;
                    value = string(here, first);
                } else if (first == '`') {
                    kind = Kind.QUOTED;
                    value = quoted(here);
                } else if (digit(at) || first == '.' && digit(at + 1)) {
                    kind = number();
                    value = text.substring(start, at);
                } else if (Character.isUnicodeIdentifierStart(text.codePointAt(at)) || first == '_') {
                    kind = Kind.WORD;
                    while (at < text.length() && Character.isUnicodeIdentifierPart(text.codePointAt(at))) {
                        at += Character.charCount(text.codePointAt(at));
                    }
                    value = text.substring(start, at);
                } else {
                    kind = Kind.SYMBOL;
                    value = PAIRS.stream()
                            .filter(pair -> text.startsWith(pair, start))
                            .findFirst()
                            .orElse(here.text());
                    if (value.length() == 1 && SINGLES.indexOf(first) < 0) {
                        throw here.wrong("không hiểu ký tự '%s'", first);
                    }
                    at += value.length();
                }
                tokens.add(new Token(kind, value, start, at, startLine, column));
            }
        }

        private void skipBlank() {
            while (at < text.length()) {
                if (text.startsWith("//", at)) {
                    while (at < text.length() && text.charAt(at) != '\n') {
                        at++;
                    }
                } else if (text.startsWith("/*", at)) {
                    int end = text.indexOf("*/", at + 2);
                    int stop = end < 0 ? text.length() : end + 2;
                    while (at < stop) {
                        next();
                    }
                } else if (Character.isWhitespace(text.charAt(at)) || text.charAt(at) == '\u00a0') {
                    next();
                } else {
                    return;
                }
            }
        }

        private void next() {
            if (text.charAt(at++) == '\n') {
                line++;
                lineStart = at;
            }
        }

        private String string(Token here, char quote) {
            StringBuilder value = new StringBuilder();
            at++;
            while (true) {
                if (at == text.length()) {
                    throw here.wrong("chuỗi mở ở đây chưa được đóng");
                }
                char c = text.charAt(at);
                if (c == '\\' && at + 1 < text.length()) {
                    at++;
                    value.append(escaped(here));
                } else if (c == quote) {
                    at++;
                    return value.toString();
                } else {
                    value.append(c);
                    next();
                }
            }
        }

        private char escaped(Token here) {
            char c = text.charAt(at++);
            return switch (c) {
                case 'n' -> '\n';
                case 't' -> '\t';
                case 'r' -> '\r';
                case 'b' -> '\b';
                case 'f' -> '\f';
                case '\\', '\'', '"', '`' -> c;
                case 'u' -> {
                    if (!text.substring(at, Math.min(at + 4, text.length())).matches("[0-9a-fA-F]{4}")) {
                        throw here.wrong("sau \\u phải là bốn chữ số thập lục phân");
                    }
                    at += 4;
                    yield (char) Integer.parseInt(text.substring(at - 4, at), 16);
                }
                default -> throw here.wrong("không hiểu '\\%s' trong chuỗi, muốn viết dấu \\ thì viết hai lần", c);
            };
        }

        private String quoted(Token here) {
            StringBuilder value = new StringBuilder();
            at++;
            while (at < text.length()) {
                char c = text.charAt(at);
                next();
                if (c != '`') {
                    value.append(c);
                } else if (at < text.length() && text.charAt(at) == '`') {
                    value.append('`');
                    at++;
                } else {
                    return value.toString();
                }
            }
            throw here.wrong("tên mở bằng dấu ` ở đây chưa được đóng");
        }

        private Kind number() {
            if (text.startsWith("0x", at) || text.startsWith("0X", at)) {
                at += 2;
                while (at < text.length() && Character.digit(text.charAt(at), 16) >= 0) {
                    at++;
                }
                return Kind.INTEGER;
            }
            Kind kind = Kind.INTEGER;
            while (digit(at)) {
                at++;
            }
            // 1..3 là khoảng từ 1 tới 3, không phải số thực.
            if (at < text.length() && text.charAt(at) == '.' && digit(at + 1)) {
                kind = Kind.REAL;
                at++;
                while (digit(at)) {
                    at++;
                }
            }
            if (at < text.length() && Character.toLowerCase(text.charAt(at)) == 'e') {
                int sign = at + 1 < text.length() && "+-".indexOf(text.charAt(at + 1)) >= 0 ? 1 : 0;
                if (digit(at + 1 + sign)) {
                    kind = Kind.REAL;
                    at += 1 + sign;
                    while (digit(at)) {
                        at++;
                    }
                }
            }
            return kind;
        }

        private boolean digit(int index) {
            return index < text.length() && text.charAt(index) >= '0' && text.charAt(index) <= '9';
        }
    }
}

package vn.graphplatform.query.cypher.syntax;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.query.cypher.syntax.Expr.Binary;
import vn.graphplatform.query.cypher.syntax.Expr.BinaryOf;
import vn.graphplatform.query.cypher.syntax.Expr.Literal;
import vn.graphplatform.query.cypher.syntax.Expr.PropertyOf;
import vn.graphplatform.query.cypher.syntax.Expr.Unary;
import vn.graphplatform.query.cypher.syntax.Expr.UnaryOf;
import vn.graphplatform.query.cypher.syntax.Expr.Variable;

/**
 * Đọc biểu thức. Mỗi hàm đọc một bậc phép tính, từ yếu nhất ({@code OR}) tới mạnh nhất ({@code .}, {@code []}), và gọi
 * hàm của bậc mạnh hơn cho từng vế. Các giá trị đứng riêng do {@link ValueParser} đọc.
 */
final class ExpressionParser {
    private final TokenReader tokens;
    private final PatternParser patterns;
    private final ValueParser values;

    ExpressionParser(TokenReader tokens, Map<String, Object> parameters, CypherParser.FunctionCheck functions) {
        this.tokens = tokens;
        this.patterns = new PatternParser(tokens, this);
        this.values = new ValueParser(tokens, this, patterns, parameters, functions);
    }

    /** Mẫu và biểu thức lồng vào nhau được, nên hai bên dùng chung một bộ đọc. */
    PatternParser patterns() {
        return patterns;
    }

    // ---- Biểu thức, từ phép tính yếu nhất tới mạnh nhất ----

    List<Expr> expressions() {
        List<Expr> items = new ArrayList<>();
        do {
            items.add(expression());
        } while (tokens.accept(","));
        return items;
    }

    /** @return null nếu không có WHERE */
    Expr where() {
        return tokens.accept("WHERE") ? expression() : null;
    }

    Expr expression() {
        Expr left = exclusive();
        while (tokens.accept("OR")) {
            left = new BinaryOf(Binary.OR, left, exclusive());
        }
        return left;
    }

    private Expr exclusive() {
        Expr left = conjunction();
        while (tokens.accept("XOR")) {
            left = new BinaryOf(Binary.XOR, left, conjunction());
        }
        return left;
    }

    private Expr conjunction() {
        Expr left = negation();
        while (tokens.accept("AND")) {
            left = new BinaryOf(Binary.AND, left, negation());
        }
        return left;
    }

    private Expr negation() {
        return tokens.accept("NOT") ? new UnaryOf(Unary.NOT, negation()) : comparison();
    }

    /** So sánh viết liền nhau như {@code 1 < x < 5} nghĩa là cả hai cùng đúng. */
    private Expr comparison() {
        Expr left = test();
        Expr all = null;
        for (Binary operator = comparator(); operator != null; operator = comparator()) {
            Expr right = test();
            Expr one = new BinaryOf(operator, left, right);
            all = all == null ? one : new BinaryOf(Binary.AND, all, one);
            left = right;
        }
        return all == null ? left : all;
    }

    private Binary comparator() {
        if (tokens.accept("=")) {
            return Binary.EQ;
        }
        if (tokens.accept("<>")) {
            return Binary.NEQ;
        }
        if (tokens.accept("<=")) {
            return Binary.LTE;
        }
        if (tokens.accept(">=")) {
            return Binary.GTE;
        }
        if (tokens.accept("<")) {
            return Binary.LT;
        }
        if (tokens.accept(">")) {
            return Binary.GT;
        }
        if (tokens.peek().is("!")) {
            throw tokens.peek().wrong("trong Cypher, khác nhau viết là <>");
        }
        return null;
    }

    private Expr test() {
        Expr left = sum();
        while (true) {
            if (tokens.accept("IN")) {
                left = new BinaryOf(Binary.IN, left, sum());
            } else if (tokens.accept("=~")) {
                left = new BinaryOf(Binary.REGEX, left, sum());
            } else if (tokens.accept("CONTAINS")) {
                left = new BinaryOf(Binary.CONTAINS, left, sum());
            } else if (tokens.accept("STARTS")) {
                tokens.expect("WITH");
                left = new BinaryOf(Binary.STARTS_WITH, left, sum());
            } else if (tokens.accept("ENDS")) {
                tokens.expect("WITH");
                left = new BinaryOf(Binary.ENDS_WITH, left, sum());
            } else if (tokens.accept("IS")) {
                Unary operator = tokens.accept("NOT") ? Unary.IS_NOT_NULL : Unary.IS_NULL;
                tokens.expect("NULL");
                left = new UnaryOf(operator, left);
            } else {
                return left;
            }
        }
    }

    private Expr sum() {
        Expr left = product();
        while (true) {
            if (tokens.accept("+")) {
                left = new BinaryOf(Binary.ADD, left, product());
            } else if (tokens.accept("-")) {
                left = new BinaryOf(Binary.SUBTRACT, left, product());
            } else {
                return left;
            }
        }
    }

    private Expr product() {
        Expr left = power();
        while (true) {
            if (tokens.accept("*")) {
                left = new BinaryOf(Binary.MULTIPLY, left, power());
            } else if (tokens.accept("/")) {
                left = new BinaryOf(Binary.DIVIDE, left, power());
            } else if (tokens.accept("%")) {
                left = new BinaryOf(Binary.MODULO, left, power());
            } else {
                return left;
            }
        }
    }

    private Expr power() {
        Expr left = signed();
        while (tokens.accept("^")) {
            left = new BinaryOf(Binary.POWER, left, signed());
        }
        return left;
    }

    private Expr signed() {
        if (tokens.accept("+")) {
            return signed();
        }
        if (!tokens.accept("-")) {
            return postfix();
        }
        // Số nguyên nhỏ nhất không viết được bằng cách đổi dấu một số dương.
        if (tokens.peek().text().equals("9223372036854775808")) {
            tokens.skip();
            return new Literal(Long.MIN_VALUE);
        }
        return new UnaryOf(Unary.NEGATE, signed());
    }

    private Expr postfix() {
        Expr value = values.value();
        while (true) {
            if (tokens.accept(".")) {
                value = new PropertyOf(value, tokens.name("tên thuộc tính"));
            } else if (tokens.accept("[")) {
                Expr from = tokens.peek().is("..") ? null : expression();
                if (tokens.accept("..")) {
                    value = new Expr.Slice(value, from, tokens.peek().is("]") ? null : expression());
                } else {
                    value = new Expr.Item(value, from);
                }
                tokens.expect("]");
            } else if (tokens.peek().is(":") && value instanceof Variable) {
                value = new Expr.HasLabel(value, patterns.labels());
            } else if (tokens.peek().is("{") && value instanceof Variable) {
                value = projection(value);
            } else {
                return value;
            }
        }
    }

    private Expr projection(Expr owner) {
        tokens.expect("{");
        boolean all = false;
        List<String> keys = new ArrayList<>();
        Map<String, Expr> entries = new LinkedHashMap<>();
        if (!tokens.peek().is("}")) {
            do {
                if (tokens.accept(".")) {
                    if (tokens.accept("*")) {
                        all = true;
                    } else {
                        keys.add(tokens.name("tên thuộc tính"));
                    }
                } else {
                    String key = tokens.name("tên");
                    entries.put(key, tokens.accept(":") ? expression() : new Variable(key));
                }
            } while (tokens.accept(","));
        }
        tokens.expect("}");
        return new Expr.Projection(owner, all, keys, entries);
    }

    /** Thứ đứng bên trái dấu = trong SET, hoặc đứng sau REMOVE. */
    Expr target() {
        Expr target = values.value();
        while (tokens.accept(".")) {
            target = new PropertyOf(target, tokens.name("tên thuộc tính"));
        }
        if (tokens.peek().is(":")) {
            throw tokens.peek().wrong("không đổi được loại của đỉnh hay cạnh đã có");
        }
        return target;
    }

    /** Các cặp tên và giá trị trong ngoặc nhọn. */
    Map<String, Expr> entries() {
        Map<String, Expr> entries = new LinkedHashMap<>();
        tokens.expect("{");
        if (!tokens.peek().is("}")) {
            do {
                Token key = tokens.peek();
                String name = tokens.name("tên thuộc tính");
                tokens.expect(":");
                if (entries.put(name, expression()) != null) {
                    throw key.wrong("'%s' được viết hai lần", name);
                }
            } while (tokens.accept(","));
        }
        tokens.expect("}");
        return entries;
    }
}

package vn.graphplatform.query.cypher.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import vn.graphplatform.query.cypher.syntax.Expr.Ask;
import vn.graphplatform.query.cypher.syntax.Expr.Literal;
import vn.graphplatform.query.cypher.syntax.Expr.Unary;
import vn.graphplatform.query.cypher.syntax.Expr.UnaryOf;
import vn.graphplatform.query.cypher.syntax.Expr.Variable;
import vn.graphplatform.query.cypher.syntax.Pattern.Choice;
import vn.graphplatform.query.cypher.syntax.Token.Kind;
import vn.graphplatform.query.cypher.value.CypherValues;

/** Đọc một giá trị đứng riêng: hằng số, biến, tham số, danh sách, CASE, lời gọi hàm, câu hỏi con. */
final class ValueParser {
    private final TokenReader tokens;
    private final ExpressionParser expressions;
    private final PatternParser patterns;
    private final Map<String, Object> parameters;
    private final CypherParser.FunctionCheck functions;

    ValueParser(
            TokenReader tokens,
            ExpressionParser expressions,
            PatternParser patterns,
            Map<String, Object> parameters,
            CypherParser.FunctionCheck functions) {
        this.tokens = tokens;
        this.expressions = expressions;
        this.patterns = patterns;
        this.parameters = parameters;
        this.functions = functions;
    }

    Expr value() {
        Token token = tokens.peek();
        if (token.is("(")) {
            return parenthesis();
        }
        if (token.is("[")) {
            return list();
        }
        if (token.is("{")) {
            return new Expr.MapOf(expressions.entries());
        }
        if (tokens.accept("$")) {
            return parameter(token);
        }
        if (tokens.accept("CASE")) {
            return cases();
        }
        Expr literal = literal(token);
        return literal == null ? namedValue(token) : literal;
    }

    /** @return null nếu đây không phải hằng số */
    private Expr literal(Token token) {
        if (token.kind() == Kind.END) {
            throw token.wrong("câu chưa viết xong, còn thiếu một giá trị");
        }
        if (token.kind() == Kind.INTEGER) {
            return new Literal(tokens.integer());
        }
        if (token.kind() == Kind.REAL) {
            tokens.skip();
            return new Literal(Double.valueOf(token.text()));
        }
        if (token.kind() == Kind.STRING) {
            tokens.skip();
            return new Literal(token.text());
        }
        if (tokens.accept("NULL")) {
            return new Literal(null);
        }
        if (tokens.accept("TRUE")) {
            return new Literal(true);
        }
        return tokens.accept("FALSE") ? new Literal(false) : null;
    }

    /** Thứ bắt đầu bằng một cái tên: câu hỏi con, lời gọi hàm, hoặc một biến. */
    private Expr namedValue(Token token) {
        Token after = tokens.next(1);
        if (after.is("(") && (token.is("shortestPath") || token.is("allShortestPaths"))) {
            return paths();
        }
        if (after.is("{") && token.is("EXISTS")) {
            return subquery(Ask.EXISTS);
        }
        if (after.is("{") && token.is("COUNT")) {
            return subquery(Ask.COUNT);
        }
        if (token.name() && (after.is("(") || after.is(".") && startsCall())) {
            return call();
        }
        return new Variable(tokens.variable());
    }

    private Expr parameter(Token start) {
        String name = tokens.peek().kind() == Kind.INTEGER ? digits() : tokens.name("tên tham số");
        if (!parameters.containsKey(name)) {
            throw start.wrong("chưa có giá trị cho tham số $%s", name);
        }
        return new Literal(CypherValues.of(parameters.get(name)));
    }

    /** Tham số được đặt tên bằng số, ví dụ {@code $1}. */
    private String digits() {
        Token token = tokens.peek();
        tokens.skip();
        return token.text();
    }

    /** Đường đi ngắn nhất viết như một giá trị: một đường (hoặc null), hay danh sách mọi đường. */
    private Expr paths() {
        Pattern pattern = patterns.pattern();
        String name = patterns.hiddenName();
        Pattern named = new Pattern(name, pattern.nodes(), pattern.edges(), pattern.choice());
        Expr all = new Expr.Subquery(Ask.PATHS, List.of(named), null, new Variable(name));
        return pattern.choice() == Choice.ALL_SHORTEST ? all : new Expr.Call("head", false, List.of(all));
    }

    /** Tên hàm có thể có dấu chấm, ví dụ {@code date.truncate(…)}; còn {@code n.tên} thì không có ngoặc đi sau. */
    private boolean startsCall() {
        int ahead = 1;
        while (tokens.next(ahead).is(".") && tokens.next(ahead + 1).name()) {
            ahead += 2;
        }
        return tokens.next(ahead).is("(");
    }

    private Expr parenthesis() {
        Pattern pattern = patterns.tryPattern();
        if (pattern != null) {
            return new Expr.Subquery(Ask.PREDICATE, List.of(pattern), null, null);
        }
        tokens.expect("(");
        Expr value = expressions.expression();
        tokens.expect(")");
        return value;
    }

    private Expr list() {
        tokens.expect("[");
        if (tokens.accept("]")) {
            return new Expr.ListOf(List.of());
        }
        if (tokens.peek().name() && tokens.next(1).is("IN")) {
            return comprehension();
        }
        boolean maybePattern =
                tokens.peek().is("(") || tokens.peek().name() && tokens.next(1).is("=");
        Pattern pattern = maybePattern ? patterns.tryPattern() : null;
        if (pattern != null) {
            return patternList(pattern);
        }
        List<Expr> items = expressions.expressions();
        tokens.expect("]");
        return new Expr.ListOf(items);
    }

    /** {@code [x IN list WHERE … | value]}, đã đọc dấu mở ngoặc. */
    private Expr comprehension() {
        String variable = tokens.variable();
        tokens.expect("IN");
        Expr list = expressions.expression();
        Expr where = expressions.where();
        Expr result = tokens.accept("|") ? expressions.expression() : null;
        tokens.expect("]");
        return new Expr.Comprehension(variable, list, where, result);
    }

    /** {@code [(a)-->(b) WHERE … | value]}, đã đọc xong mẫu. */
    private Expr patternList(Pattern pattern) {
        if (!tokens.peek().is("WHERE") && !tokens.peek().is("|")) {
            throw tokens.peek().wrong("sau mẫu phải là dấu | và giá trị cần lấy, ví dụ [(a)-->(b) | b.tên]");
        }
        Expr where = expressions.where();
        tokens.expect("|");
        Expr result = expressions.expression();
        tokens.expect("]");
        return new Expr.Subquery(Ask.LIST, List.of(pattern), where, result);
    }

    private Expr cases() {
        Expr subject = tokens.peek().is("WHEN") ? null : expressions.expression();
        List<Expr.When> branches = new ArrayList<>();
        while (tokens.accept("WHEN")) {
            Expr condition = expressions.expression();
            tokens.expect("THEN");
            branches.add(new Expr.When(condition, expressions.expression()));
        }
        if (branches.isEmpty()) {
            throw tokens.peek().wrong("CASE phải có ít nhất một WHEN");
        }
        Expr otherwise = tokens.accept("ELSE") ? expressions.expression() : null;
        tokens.expect("END");
        return new Expr.Case(subject, branches, otherwise);
    }

    private Expr subquery(Ask ask) {
        tokens.skip();
        tokens.expect("{");
        tokens.accept("MATCH");
        List<Pattern> matched = patterns.patterns();
        Expr where = expressions.where();
        tokens.expect("}");
        return new Expr.Subquery(ask, matched, where, null);
    }

    private Expr call() {
        Token start = tokens.peek();
        String function = tokens.dotted("tên hàm").toLowerCase(Locale.ROOT);
        tokens.expect("(");
        for (Expr.Quantifier quantifier : Expr.Quantifier.values()) {
            if (start.is(quantifier.name())) {
                return quantified(quantifier);
            }
        }
        if (function.equals("reduce")) {
            return reduce();
        }
        if (function.equals("exists")) {
            return exists();
        }
        if (function.equals("count") && tokens.accept("*")) {
            tokens.expect(")");
            return new Expr.Call("count", false, List.of());
        }
        boolean distinct = tokens.accept("DISTINCT");
        List<Expr> arguments = tokens.peek().is(")") ? List.of() : expressions.expressions();
        tokens.expect(")");
        functions.verify(start, function, distinct, arguments);
        return new Expr.Call(function, distinct, arguments);
    }

    private Expr exists() {
        Pattern pattern = patterns.tryPattern();
        Expr asked = pattern != null
                ? new Expr.Subquery(Ask.PREDICATE, List.of(pattern), null, null)
                : new UnaryOf(Unary.IS_NOT_NULL, expressions.expression());
        tokens.expect(")");
        return asked;
    }

    private Expr quantified(Expr.Quantifier quantifier) {
        String variable = tokens.variable();
        tokens.expect("IN");
        Expr list = expressions.expression();
        tokens.expect("WHERE");
        Expr where = expressions.expression();
        tokens.expect(")");
        return new Expr.Quantified(quantifier, variable, list, where);
    }

    private Expr reduce() {
        String total = tokens.variable();
        tokens.expect("=");
        Expr start = expressions.expression();
        tokens.expect(",");
        String variable = tokens.variable();
        tokens.expect("IN");
        Expr list = expressions.expression();
        tokens.expect("|");
        Expr step = expressions.expression();
        tokens.expect(")");
        return new Expr.Reduce(total, start, variable, list, step);
    }
}

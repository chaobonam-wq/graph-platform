package vn.graphplatform.query.cypher.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import vn.graphplatform.query.cypher.syntax.Clause.Assignment;
import vn.graphplatform.query.cypher.syntax.Clause.Column;
import vn.graphplatform.query.cypher.syntax.Clause.Order;
import vn.graphplatform.query.cypher.syntax.Clause.Statement;
import vn.graphplatform.query.cypher.syntax.Expr.Literal;
import vn.graphplatform.query.cypher.syntax.Expr.PropertyOf;
import vn.graphplatform.query.cypher.syntax.Expr.Variable;
import vn.graphplatform.query.cypher.syntax.Token.Kind;

/**
 * Đọc câu Cypher thành cây cú pháp. Mỗi hàm đọc một quy tắc của văn phạm (Recursive Descent): lớp này đọc các mệnh đề,
 * {@link PatternParser} đọc mẫu đường đi, {@link ExpressionParser} đọc biểu thức.
 */
public final class CypherParser {
    private static final List<String> UNSUPPORTED = List.of("LOAD", "USE", "DROP", "SHOW", "FINISH");

    /** Biết có những hàm nào và mỗi hàm cần mấy giá trị. Báo lỗi ở chỗ {@code at} của câu. */
    @FunctionalInterface
    public interface FunctionCheck {
        void verify(Token at, String function, boolean distinct, List<Expr> arguments);
    }

    private final String text;
    private final TokenReader tokens;
    private final ExpressionParser expressions;
    private final PatternParser patterns;

    /** Đang ở trong bao nhiêu lớp CALL { … }. */
    private int nested;

    private CypherParser(String text, Map<String, Object> parameters, FunctionCheck functions) {
        this.text = text;
        this.tokens = new TokenReader(text);
        this.expressions = new ExpressionParser(tokens, parameters, functions);
        this.patterns = expressions.patterns();
    }

    public static Statement parse(String text, Map<String, Object> parameters, FunctionCheck functions) {
        CypherParser parser = new CypherParser(text, parameters, functions);
        Statement statement = parser.statement(parser.mode());
        parser.checkEnd();
        return statement;
    }

    private Clause.Mode mode() {
        if (tokens.accept("EXPLAIN")) {
            return Clause.Mode.EXPLAIN;
        }
        return tokens.accept("PROFILE") ? Clause.Mode.PROFILE : Clause.Mode.RUN;
    }

    private void checkEnd() {
        while (tokens.accept(";")) {
            Token after = tokens.peek();
            if (after.kind() != Kind.END && !after.is(";")) {
                throw after.wrong("mỗi lần chỉ chạy được một câu Cypher");
            }
        }
        Token last = tokens.peek();
        if (last.kind() != Kind.END) {
            throw last.wrong("không hiểu %s ở chỗ này", last);
        }
    }

    private Statement statement(Clause.Mode mode) {
        List<List<Clause>> parts = new ArrayList<>();
        Boolean all = null;
        parts.add(part());
        while (tokens.accept("UNION")) {
            boolean keep = tokens.accept("ALL");
            if (all != null && all != keep) {
                throw tokens.previous().wrong("không trộn UNION với UNION ALL trong một câu");
            }
            all = keep;
            parts.add(part());
        }
        return new Statement(parts, all != null && !all, mode);
    }

    // ---- Mệnh đề ----

    private List<Clause> part() {
        List<Clause> clauses = new ArrayList<>();
        Token start = tokens.peek();
        for (Clause clause = clause(); clause != null; clause = clause()) {
            clauses.add(clause);
            if (clause instanceof Clause.Project project && project.returning()) {
                return clauses;
            }
        }
        if (clauses.isEmpty()) {
            throw start.wrong("câu phải bắt đầu bằng một lệnh như MATCH, CREATE hay RETURN, không phải %s", start);
        }
        if (clauses.getLast().writes()) {
            return clauses;
        }
        // CALL db.labels() đứng một mình thì đưa ra luôn kết quả.
        if (clauses.size() == 1 && clauses.getFirst() instanceof Clause.Listing && nested == 0) {
            clauses.add(new Clause.Project(true, false, true, List.of(), List.of(), null, null, null));
            return clauses;
        }
        // Thường là gõ sai tên lệnh, ví dụ RETUN.
        if (tokens.peek().kind() == Kind.WORD && !tokens.peek().is("UNION")) {
            throw tokens.peek().wrong("không hiểu %s ở chỗ này", tokens.peek());
        }
        throw tokens.peek().wrong("câu phải kết thúc bằng RETURN hoặc một lệnh ghi");
    }

    /** @return null nếu chỗ này không bắt đầu một mệnh đề nào */
    private Clause clause() {
        Token start = tokens.peek();
        Clause reading = readingClause();
        if (reading != null) {
            return reading;
        }
        Clause writing = writingClause();
        if (writing != null) {
            return writing;
        }
        for (String other : UNSUPPORTED) {
            if (start.is(other)) {
                throw start.wrong("chưa hỗ trợ %s", other);
            }
        }
        return null;
    }

    private Clause readingClause() {
        if (tokens.accept("OPTIONAL")) {
            tokens.expect("MATCH");
            return match(true);
        }
        if (tokens.accept("MATCH")) {
            return match(false);
        }
        if (tokens.accept("UNWIND")) {
            Expr list = expressions.expression();
            tokens.expect("AS");
            return new Clause.Unwind(list, tokens.variable());
        }
        if (tokens.accept("WITH")) {
            return project(false);
        }
        if (tokens.accept("RETURN")) {
            return project(true);
        }
        if (tokens.accept("CALL")) {
            return tokens.peek().is("(") || tokens.peek().is("{") ? nested() : listing();
        }
        return null;
    }

    private Clause writingClause() {
        if (tokens.accept("CREATE")) {
            return create();
        }
        if (tokens.accept("MERGE")) {
            return merge();
        }
        if (tokens.accept("SET")) {
            return new Clause.Set(assignments());
        }
        if (tokens.accept("REMOVE")) {
            return new Clause.Set(removals());
        }
        if (tokens.accept("DETACH")) {
            tokens.expect("DELETE");
            return new Clause.Delete(true, expressions.expressions());
        }
        if (tokens.accept("DELETE")) {
            return new Clause.Delete(false, expressions.expressions());
        }
        return tokens.accept("FOREACH") ? forEach() : null;
    }

    private Clause create() {
        if (!tokens.peek().is("(") && !tokens.next(1).is("=")) {
            throw tokens.peek()
                    .wrong("CREATE chỉ thêm đỉnh và cạnh; loại, thuộc tính và chỉ mục được khai báo ở trang Schema");
        }
        return new Clause.Create(patterns.patterns());
    }

    private Clause nested() {
        List<String> imports = tokens.peek().is("(") ? imports() : null;
        tokens.expect("{");
        nested++;
        Statement statement = statement(Clause.Mode.RUN);
        nested--;
        tokens.expect("}");
        return new Clause.Nested(statement, imports);
    }

    /** Những biến bên ngoài mà câu bên trong được dùng, ví dụ {@code CALL (a, b) { … }}. */
    private List<String> imports() {
        List<String> imports = new ArrayList<>();
        tokens.expect("(");
        if (tokens.accept("*")) {
            imports.add("*");
        } else if (!tokens.peek().is(")")) {
            do {
                imports.add(tokens.variable());
            } while (tokens.accept(","));
        }
        tokens.expect(")");
        return imports;
    }

    private Clause listing() {
        Token start = tokens.peek();
        String title = tokens.dotted("tên thủ tục");
        Procedure procedure = Procedure.find(title)
                .orElseThrow(() -> start.wrong("không có thủ tục %s, chỉ có %s", title, Procedure.titles()));
        if (tokens.accept("(")) {
            tokens.expect(")");
        }
        if (!tokens.accept("YIELD") || tokens.accept("*")) {
            return new Clause.Listing(procedure, procedure.column(), null);
        }
        if (!tokens.peek().is(procedure.column())) {
            throw tokens.peek().wrong("thủ tục %s chỉ có cột %s", title, procedure.column());
        }
        tokens.skip();
        String variable = tokens.accept("AS") ? tokens.variable() : procedure.column();
        return new Clause.Listing(procedure, variable, expressions.where());
    }

    /** {@code FOREACH (x IN list | …)} chính là {@code CALL (*) { UNWIND list AS x … }}. */
    private Clause forEach() {
        tokens.expect("(");
        String variable = tokens.variable();
        tokens.expect("IN");
        List<Clause> clauses = new ArrayList<>(List.of(new Clause.Unwind(expressions.expression(), variable)));
        tokens.expect("|");
        while (!tokens.peek().is(")")) {
            Token start = tokens.peek();
            Clause clause = clause();
            if (clause == null || !clause.writes()) {
                throw start.wrong("trong FOREACH chỉ dùng được các lệnh ghi như CREATE, MERGE, SET, DELETE");
            }
            clauses.add(clause);
        }
        if (clauses.size() == 1) {
            throw tokens.peek().wrong("FOREACH chưa có lệnh nào để làm");
        }
        tokens.expect(")");
        return new Clause.Nested(new Statement(List.of(clauses), false, Clause.Mode.RUN), List.of("*"));
    }

    private Clause match(boolean optional) {
        List<Pattern> matched = patterns.patterns();
        return new Clause.Match(optional, matched, expressions.where());
    }

    private Clause project(boolean returning) {
        boolean distinct = tokens.accept("DISTINCT");
        List<Column> columns = new ArrayList<>();
        boolean everything = tokens.accept("*");
        if (!everything || tokens.accept(",")) {
            do {
                columns.add(column(returning));
            } while (tokens.accept(","));
        }
        List<Order> order = tokens.accept("ORDER") ? order() : List.of();
        Expr skip = tokens.accept("SKIP") || tokens.accept("OFFSET") ? expressions.expression() : null;
        Expr limit = tokens.accept("LIMIT") ? expressions.expression() : null;
        return new Clause.Project(
                returning, distinct, everything, columns, order, skip, limit, returning ? null : expressions.where());
    }

    private List<Order> order() {
        List<Order> order = new ArrayList<>();
        tokens.expect("BY");
        do {
            Expr value = expressions.expression();
            boolean descending = tokens.accept("DESC") || tokens.accept("DESCENDING");
            if (!descending && !tokens.accept("ASC")) {
                tokens.accept("ASCENDING");
            }
            order.add(new Order(value, descending));
        } while (tokens.accept(","));
        return order;
    }

    private Column column(boolean returning) {
        Token start = tokens.peek();
        Expr value = expressions.expression();
        if (tokens.accept("AS")) {
            return new Column(tokens.variable(), value);
        }
        if (value instanceof Variable variable) {
            return new Column(variable.name(), value);
        }
        if (!returning || nested > 0) {
            throw start.wrong("trong WITH và trong CALL { … }, mỗi biểu thức phải có tên, hãy thêm AS và một tên");
        }
        return new Column(text.substring(start.start(), tokens.previous().end()), value);
    }

    private Clause merge() {
        Pattern pattern = patterns.pattern();
        List<Assignment> onCreate = new ArrayList<>();
        List<Assignment> onMatch = new ArrayList<>();
        while (tokens.accept("ON")) {
            boolean create = tokens.accept("CREATE");
            if (!create) {
                tokens.expect("MATCH");
            }
            tokens.expect("SET");
            (create ? onCreate : onMatch).addAll(assignments());
        }
        return new Clause.Merge(pattern, onCreate, onMatch);
    }

    private List<Assignment> assignments() {
        List<Assignment> items = new ArrayList<>();
        do {
            Expr target = expressions.target();
            Token sign = tokens.peek();
            if (tokens.accept("+=")) {
                items.add(new Assignment(target, null, expressions.expression(), false));
            } else {
                tokens.expect("=");
                Expr value = expressions.expression();
                if (target instanceof PropertyOf property) {
                    items.add(new Assignment(property.owner(), property.key(), value, false));
                } else if (target instanceof Variable) {
                    items.add(new Assignment(target, null, value, true));
                } else {
                    throw sign.wrong("bên trái dấu = phải là một thuộc tính, ví dụ n.tên");
                }
            }
        } while (tokens.accept(","));
        return items;
    }

    private List<Assignment> removals() {
        List<Assignment> items = new ArrayList<>();
        do {
            Token start = tokens.peek();
            if (!(expressions.target() instanceof PropertyOf property)) {
                throw start.wrong("REMOVE cần một thuộc tính, ví dụ REMOVE n.tuổi");
            }
            items.add(new Assignment(property.owner(), property.key(), new Literal(null), false));
        } while (tokens.accept(","));
        return items;
    }
}

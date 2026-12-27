package vn.graphplatform.query.cypher.syntax;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.cypher.syntax.Pattern.Choice;
import vn.graphplatform.query.cypher.syntax.Token.Kind;
import vn.graphplatform.shared.error.DomainException;

/** Đọc các mẫu đường đi, ví dụ {@code (a:người)-[:quen*1..3]->(b)}. */
final class PatternParser {
    private final TokenReader tokens;
    private final ExpressionParser expressions;

    /**
     * Những chỗ đã đọc thử và không phải mẫu. Không nhớ thì mỗi lớp ngoặc lồng nhau lại bắt đọc gấp đôi: 40 lớp là chạy
     * hàng giờ.
     */
    private final BitSet notPatterns = new BitSet();

    /** Đã đặt bao nhiêu tên ẩn. */
    private int hidden;

    PatternParser(TokenReader tokens, ExpressionParser expressions) {
        this.tokens = tokens;
        this.expressions = expressions;
    }

    /** Tên cho đỉnh, cạnh, đường đi mà người viết không đặt tên. */
    String hiddenName() {
        return Pattern.hidden(hidden++);
    }

    // ---- Mẫu ----

    List<Pattern> patterns() {
        List<Pattern> patterns = new ArrayList<>();
        do {
            patterns.add(pattern());
        } while (tokens.accept(","));
        return patterns;
    }

    Pattern pattern() {
        String name = null;
        if (tokens.peek().name() && tokens.next(1).is("=")) {
            name = tokens.variable();
            tokens.expect("=");
        }
        Token start = tokens.peek();
        Choice choice = choice();
        if (choice != Choice.EVERY) {
            tokens.expect("(");
        }
        List<Pattern.Node> nodes = new ArrayList<>();
        List<Pattern.Edge> edges = new ArrayList<>();
        nodes.add(node());
        while (tokens.peek().is("<") || tokens.peek().is("-")) {
            edges.add(edge());
            nodes.add(node());
        }
        if (choice != Choice.EVERY) {
            tokens.expect(")");
            checkTwoEnds(start, edges);
        }
        return new Pattern(name, nodes, edges, choice);
    }

    private Choice choice() {
        if (tokens.accept("shortestPath")) {
            return Choice.SHORTEST;
        }
        return tokens.accept("allShortestPaths") ? Choice.ALL_SHORTEST : Choice.EVERY;
    }

    private static void checkTwoEnds(Token start, List<Pattern.Edge> edges) {
        boolean oneWalk =
                edges.size() == 1 && edges.getFirst().many() && edges.getFirst().least() <= 1;
        if (!oneWalk) {
            throw start.wrong(
                    "%s cần đúng hai đỉnh và một mẫu nhiều bước, ví dụ %s((a)-[*..5]-(b))", start.text(), start.text());
        }
    }

    private Pattern.Node node() {
        tokens.expect("(");
        String variable = tokens.peek().name() ? tokens.variable() : hiddenName();
        Pattern.Node node =
                new Pattern.Node(variable, labels(), tokens.peek().is("{") ? expressions.entries() : Map.of());
        if (tokens.peek().is("WHERE")) {
            throw tokens.peek().wrong("hãy viết WHERE ở sau cả mẫu, không viết trong ngoặc");
        }
        tokens.expect(")");
        return node;
    }

    List<String> labels() {
        List<String> labels = new ArrayList<>();
        if (!tokens.accept(":")) {
            return labels;
        }
        do {
            tokens.accept(":");
            labels.add(tokens.name("tên loại"));
        } while (tokens.accept("|"));
        if (tokens.peek().is(":") || tokens.peek().is("&")) {
            throw tokens.peek().wrong("mỗi đỉnh, mỗi cạnh chỉ có một loại; muốn tìm nhiều loại thì viết :A|B");
        }
        return labels;
    }

    private Pattern.Edge edge() {
        int start = tokens.peek().start();
        boolean in = tokens.accept("<");
        tokens.expect("-");
        String variable = hiddenName();
        List<String> labels = List.of();
        Steps steps = Steps.ONE;
        Map<String, Expr> properties = Map.of();
        if (tokens.accept("[")) {
            if (tokens.peek().name()) {
                variable = tokens.variable();
            }
            labels = labels();
            steps = steps();
            if (tokens.peek().is("{")) {
                properties = expressions.entries();
            }
            tokens.expect("]");
        }
        tokens.expect("-");
        boolean out = tokens.accept(">");
        int end = tokens.previous().end();
        return new Pattern.Edge(
                variable, labels, properties, direction(in, out), steps.many, steps.least, steps.most, start, end);
    }

    /** Không vẽ mũi tên, hoặc vẽ cả hai đầu, nghĩa là chiều nào cũng được. */
    private static Direction direction(boolean in, boolean out) {
        if (in == out) {
            return Direction.BOTH;
        }
        return in ? Direction.IN : Direction.OUT;
    }

    /** Số bước của một cạnh, ví dụ {@code *}, {@code *3}, {@code *..5}, {@code *1..3}. */
    private record Steps(boolean many, long least, long most) {
        static final Steps ONE = new Steps(false, 1, 1);
    }

    private Steps steps() {
        if (!tokens.accept("*")) {
            return Steps.ONE;
        }
        Token first = tokens.peek();
        long least = 1;
        long most = Long.MAX_VALUE;
        if (first.kind() == Kind.INTEGER) {
            least = tokens.integer();
            most = least;
        }
        if (tokens.accept("..")) {
            most = tokens.peek().kind() == Kind.INTEGER ? tokens.integer() : Long.MAX_VALUE;
        }
        if (least > most) {
            throw first.wrong("số bước tối thiểu lớn hơn số bước tối đa");
        }
        return new Steps(true, least, most);
    }

    /** Đọc thử một mẫu có ít nhất một cạnh. Không phải mẫu thì quay lại chỗ cũ và trả về null. */
    Pattern tryPattern() {
        int start = tokens.position();
        if (notPatterns.get(start)) {
            return null;
        }
        try {
            Pattern pattern = pattern();
            if (!pattern.edges().isEmpty()) {
                return pattern;
            }
        } catch (DomainException e) {
            // Không phải mẫu. Đọc lại theo cách khác, sai thật thì lần đọc đó sẽ báo lỗi.
        }
        tokens.backTo(start);
        notPatterns.set(start);
        return null;
    }
}

package vn.graphplatform.query.cypher.syntax;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.cypher.value.CypherValues;

/** Viết cây cú pháp trở lại thành chữ, để người xem biết mỗi bước ứng với phần nào của câu. */
public final class ExprText {
    private static final Map<Expr.Binary, String> SIGNS = Map.ofEntries(
            Map.entry(Expr.Binary.EQ, "="),
            Map.entry(Expr.Binary.NEQ, "<>"),
            Map.entry(Expr.Binary.LT, "<"),
            Map.entry(Expr.Binary.LTE, "<="),
            Map.entry(Expr.Binary.GT, ">"),
            Map.entry(Expr.Binary.GTE, ">="),
            Map.entry(Expr.Binary.REGEX, "=~"),
            Map.entry(Expr.Binary.ADD, "+"),
            Map.entry(Expr.Binary.SUBTRACT, "-"),
            Map.entry(Expr.Binary.MULTIPLY, "*"),
            Map.entry(Expr.Binary.DIVIDE, "/"),
            Map.entry(Expr.Binary.MODULO, "%"),
            Map.entry(Expr.Binary.POWER, "^"));

    private ExprText() {}

    public static String of(Expr expr) {
        return switch (expr) {
            case Expr.Literal(Object value) -> value == null ? "null" : CypherValues.describe(value);
            case Expr.Variable(String name) -> Pattern.named(name) ? name : "";
            case Expr.PropertyOf(Expr owner, String key) -> of(owner) + "." + key;
            case Expr.Item(Expr list, Expr index) -> of(list) + "[" + of(index) + "]";
            case Expr.Slice slice ->
                of(slice.list()) + "[" + optional(slice.from()) + ".." + optional(slice.to()) + "]";
            case Expr.HasLabel(Expr element, List<String> labels) -> of(element) + ":" + String.join("|", labels);
            case Expr.ListOf(List<Expr> items) -> "[" + all(items) + "]";
            case Expr.MapOf(Map<String, Expr> entries) -> entries(entries);
            case Expr.Projection projection -> of(projection.owner()) + " {…}";
            case Expr.UnaryOf(Expr.Unary operator, Expr operand) ->
                switch (operator) {
                    case NOT -> "NOT " + inside(operand);
                    case NEGATE -> "-" + inside(operand);
                    case IS_NULL -> inside(operand) + " IS NULL";
                    case IS_NOT_NULL -> inside(operand) + " IS NOT NULL";
                };
            case Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right) ->
                inside(left) + " "
                        + SIGNS.getOrDefault(operator, operator.name().replace('_', ' ')) + " " + inside(right);
            case Expr.Call call ->
                call.function() + "(" + (call.distinct() ? "DISTINCT " : "")
                        + (call.function().equals("count") && call.arguments().isEmpty() ? "*" : all(call.arguments()))
                        + ")";
            case Expr.Case _ -> "CASE … END";
            case Expr.Comprehension each -> "[" + each.variable() + " IN " + of(each.list()) + " …]";
            case Expr.Quantified each ->
                each.quantifier().name().toLowerCase(Locale.ROOT) + "(" + each.variable() + " IN " + of(each.list())
                        + " …)";
            case Expr.Reduce _ -> "reduce(…)";
            case Expr.Subquery subquery ->
                subquery.ask() + " { "
                        + subquery.patterns().stream().map(ExprText::of).collect(Collectors.joining(", ")) + " }";
        };
    }

    private static String inside(Expr expr) {
        return expr instanceof Expr.BinaryOf ? "(" + of(expr) + ")" : of(expr);
    }

    private static String optional(Expr expr) {
        return expr == null ? "" : of(expr);
    }

    private static String all(List<Expr> items) {
        return items.stream().map(ExprText::of).collect(Collectors.joining(", "));
    }

    private static String entries(Map<String, Expr> entries) {
        return entries.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + of(entry.getValue()))
                .collect(Collectors.joining(", ", "{", "}"));
    }

    public static String of(List<Clause.Column> columns) {
        return columns.stream().map(Clause.Column::name).collect(Collectors.joining(", "));
    }

    public static String of(Pattern pattern) {
        StringBuilder text = new StringBuilder(of(pattern.nodes().getFirst()));
        for (int i = 0; i < pattern.edges().size(); i++) {
            text.append(of(pattern.edges().get(i))).append(of(pattern.nodes().get(i + 1)));
        }
        return text.toString();
    }

    public static String of(Pattern.Node node) {
        return "(" + name(node.variable()) + labels(node.labels()) + ")";
    }

    public static String of(Pattern.Edge edge) {
        String inside = name(edge.variable()) + labels(edge.labels()) + steps(edge);
        return (edge.direction() == Direction.IN ? "<-" : "-")
                + (inside.isEmpty() ? "" : "[" + inside + "]")
                + (edge.direction() == Direction.OUT ? "->" : "-");
    }

    private static String steps(Pattern.Edge edge) {
        if (!edge.many()) {
            return "";
        }
        String most = edge.most() == Long.MAX_VALUE ? "" : String.valueOf(edge.most());
        return "*" + edge.least() + ".." + most;
    }

    private static String labels(List<String> labels) {
        return labels.isEmpty() ? "" : ":" + String.join("|", labels);
    }

    public static String name(String variable) {
        return Pattern.named(variable) ? variable : "";
    }
}

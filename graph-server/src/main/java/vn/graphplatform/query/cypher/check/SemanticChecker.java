package vn.graphplatform.query.cypher.check;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.Schema;

/**
 * Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ. Nhờ vậy câu viết
 * sai luôn được báo lỗi, kể cả khi đồ thị trống nên chẳng có dòng nào để chạy.
 */
public final class SemanticChecker {
    private final Schema schema;

    public SemanticChecker(Schema schema) {
        this.schema = schema;
    }

    /** Kiểm tra một biểu thức không được chứa hàm gộp. */
    public void verify(Expr expr, Map<String, VariableKind> scope) {
        verify(expr, scope, false);
    }

    /** @param aggregates được dùng hàm gộp không */
    public void verify(Expr expr, Map<String, VariableKind> scope, boolean aggregates) {
        switch (expr) {
            case Expr.Variable(String name) -> check(scope.containsKey(name), "Chưa có biến '%s'", name);
            case Expr.PropertyOf(Expr.Variable(String name), String key)
            when isElement(scope.get(name)) -> property(key);
            case Expr.HasLabel test -> verifyLabels(test, scope, aggregates);
            case Expr.Call call
            when AggregateCalls.isAggregate(call.function()) -> {
                check(
                        aggregates,
                        "Hàm gộp %s() chỉ dùng được trong WITH và RETURN, và không lồng vào nhau",
                        call.function());
                call.arguments().forEach(argument -> verify(argument, scope));
            }
            case Expr.Comprehension each -> {
                verify(each.list(), scope, aggregates);
                Map<String, VariableKind> inner = with(scope, each.variable());
                verifyIfPresent(each.where(), inner);
                verifyIfPresent(each.result(), inner);
            }
            case Expr.Quantified each -> {
                verify(each.list(), scope, aggregates);
                verify(each.where(), with(scope, each.variable()));
            }
            case Expr.Reduce reduce -> {
                verify(reduce.start(), scope, aggregates);
                verify(reduce.list(), scope, aggregates);
                verify(reduce.step(), with(with(scope, reduce.total()), reduce.variable()));
            }
            case Expr.Subquery subquery -> verifySubquery(subquery, scope);
            default ->
                expr.map(child -> {
                    verify(child, scope, aggregates);
                    return child;
                });
        }
    }

    private void verifyIfPresent(Expr expr, Map<String, VariableKind> scope) {
        if (expr != null) {
            verify(expr, scope);
        }
    }

    private void verifyLabels(Expr.HasLabel test, Map<String, VariableKind> scope, boolean aggregates) {
        verify(test.element(), scope, aggregates);
        VariableKind kind = test.element() instanceof Expr.Variable(String name) ? scope.get(name) : VariableKind.VALUE;
        test.labels().forEach(label -> label(label, kind));
    }

    private void verifySubquery(Expr.Subquery subquery, Map<String, VariableKind> scope) {
        Map<String, VariableKind> inner = bind(subquery.patterns(), scope);
        if (subquery.ask() == Expr.Ask.PREDICATE || subquery.ask() == Expr.Ask.PATHS) {
            for (String name : inner.keySet()) {
                check(
                        scope.containsKey(name) || !Pattern.named(name),
                        "Chưa có biến '%s'. Mẫu viết trong biểu thức chỉ dùng biến đã có; đỉnh nào cũng được thì để "
                                + "trống (). Muốn lấy ra danh sách thì viết [(a)-[r]->(b) | r]",
                        name);
            }
        }
        verifyIfPresent(subquery.where(), inner);
        verifyIfPresent(subquery.result(), inner);
    }

    /** Kiểm tra các mẫu cần tìm, và trả về mọi biến có được sau khi tìm thấy. */
    public Map<String, VariableKind> bind(List<Pattern> patterns, Map<String, VariableKind> scope) {
        Map<String, VariableKind> after = new LinkedHashMap<>(scope);
        Set<String> edges = new HashSet<>();
        for (Pattern pattern : patterns) {
            for (Pattern.Node node : pattern.nodes()) {
                node.labels().forEach(schema::vertexLabel);
                put(after, node.variable(), VariableKind.NODE);
            }
            for (Pattern.Edge edge : pattern.edges()) {
                edge.labels().forEach(schema::edgeLabel);
                check(
                        edges.add(edge.variable()),
                        "Cạnh '%s' được dùng hai lần trong cùng một lệnh tìm",
                        edge.variable());
                check(
                        !edge.many() || !scope.containsKey(edge.variable()),
                        "Đã có biến '%s', hãy đặt tên khác cho mẫu nhiều bước",
                        edge.variable());
                put(after, edge.variable(), edge.many() ? VariableKind.EDGES : VariableKind.EDGE);
            }
            if (pattern.variable() != null) {
                check(
                        !after.containsKey(pattern.variable()),
                        "Đã có biến '%s', hãy đặt tên khác cho đường đi",
                        pattern.variable());
                after.put(pattern.variable(), VariableKind.PATH);
            }
        }
        for (Pattern pattern : patterns) {
            pattern.nodes().forEach(node -> properties(node.properties(), after));
            pattern.edges().forEach(edge -> properties(edge.properties(), after));
        }
        return after;
    }

    /** Như {@link #bind}, với các mẫu trong CREATE và MERGE: phải đủ thông tin để thêm được đỉnh và cạnh. */
    public Map<String, VariableKind> create(List<Pattern> patterns, Map<String, VariableKind> scope, boolean merge) {
        Map<String, VariableKind> after = bind(patterns, scope);
        Set<String> known = new HashSet<>(scope.keySet());
        for (Pattern pattern : patterns) {
            String first = pattern.nodes().getFirst().variable();
            check(!pattern.edges().isEmpty() || !known.contains(first), "Đã có biến '%s'", first);
            for (Pattern.Node node : pattern.nodes()) {
                if (known.add(node.variable())) {
                    check(node.labels().size() == 1, "Thêm đỉnh phải nói rõ một loại, ví dụ (n:`người`)");
                } else {
                    check(
                            node.labels().isEmpty() && node.properties().isEmpty(),
                            "Biến '%s' đã có, không viết lại loại hay thuộc tính cho nó ở đây",
                            node.variable());
                }
            }
            for (Pattern.Edge edge : pattern.edges()) {
                check(known.add(edge.variable()), "Đã có biến '%s'", edge.variable());
                check(
                        edge.labels().size() == 1 && !edge.many(),
                        "Thêm cạnh phải nói rõ một loại và chỉ đi một bước, ví dụ -[:`quen`]->");
                check(merge || edge.direction() != Direction.BOTH, "Thêm cạnh phải nói rõ chiều: --> hoặc <--");
            }
        }
        return after;
    }

    public void property(String key) {
        if (!isId(schema, key) && !AlgorithmResults.isResult(key)) {
            schema.property(key);
        }
    }

    /**
     * Tên này chỉ ID chứ không phải một thuộc tính: {@code ~id} thì luôn vậy, còn {@code id} thì khi schema không có
     * thuộc tính tên id.
     */
    public static boolean isId(Schema schema, String key) {
        return key.equals("~id")
                || key.equals("id")
                        && schema.properties().stream()
                                .noneMatch(property -> property.name().equals("id"));
    }

    private static boolean isElement(VariableKind kind) {
        return kind != null && kind.isElement();
    }

    private static Map<String, VariableKind> with(Map<String, VariableKind> scope, String name) {
        Map<String, VariableKind> more = new HashMap<>(scope);
        more.put(name, VariableKind.VALUE);
        return more;
    }

    private static void put(Map<String, VariableKind> scope, String name, VariableKind kind) {
        VariableKind old = scope.put(name, kind);
        if (old != null && old != kind && old != VariableKind.VALUE) {
            throw bad("Biến '%s' đang là %s, không dùng làm %s được", name, old.text(), kind.text());
        }
    }

    private void properties(Map<String, Expr> properties, Map<String, VariableKind> scope) {
        properties.forEach((key, value) -> {
            property(key);
            verify(value, scope);
        });
    }

    private void label(String label, VariableKind kind) {
        if (kind == VariableKind.NODE) {
            schema.vertexLabel(label);
        } else if (kind == VariableKind.EDGE) {
            schema.edgeLabel(label);
        } else if (schema.vertexLabels().stream()
                .noneMatch(known -> known.name().equals(label))) {
            schema.edgeLabel(label);
        }
    }
}

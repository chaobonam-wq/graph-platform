package vn.graphplatform.query.cypher.syntax;

import java.util.HashSet;
import java.util.Set;

/** Tìm xem một biểu thức cần những biến nào, để biết lúc nào thì tính được nó. */
public final class ExprVariables {
    private ExprVariables() {}

    /**
     * Mọi tên biến mà biểu thức này lấy từ bên ngoài. Mẫu nằm trong biểu thức thì kể cả những biến chỉ có trong mẫu đó.
     */
    public static Set<String> of(Expr expr) {
        Set<String> found = new HashSet<>();
        collect(expr, Set.of(), found);
        return found;
    }

    private static void collect(Expr expr, Set<String> inner, Set<String> found) {
        switch (expr) {
            case null -> {}
            case Expr.Variable(String name) -> {
                if (!inner.contains(name)) {
                    found.add(name);
                }
            }
            case Expr.Comprehension each -> {
                collect(each.list(), inner, found);
                collect(each.where(), with(inner, each.variable()), found);
                collect(each.result(), with(inner, each.variable()), found);
            }
            case Expr.Quantified each -> {
                collect(each.list(), inner, found);
                collect(each.where(), with(inner, each.variable()), found);
            }
            case Expr.Reduce reduce -> {
                collect(reduce.start(), inner, found);
                collect(reduce.list(), inner, found);
                collect(reduce.step(), with(with(inner, reduce.total()), reduce.variable()), found);
            }
            default -> {
                if (expr instanceof Expr.Subquery subquery) {
                    subquery.patterns().forEach(pattern -> {
                        pattern.nodes().forEach(node -> collect(new Expr.Variable(node.variable()), inner, found));
                        pattern.edges().forEach(edge -> collect(new Expr.Variable(edge.variable()), inner, found));
                    });
                }
                expr.map(child -> {
                    collect(child, inner, found);
                    return child;
                });
            }
        }
    }

    private static Set<String> with(Set<String> names, String name) {
        Set<String> more = new HashSet<>(names);
        more.add(name);
        return more;
    }
}

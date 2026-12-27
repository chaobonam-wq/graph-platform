package vn.graphplatform.query.cypher.check;

import java.util.LinkedHashSet;
import java.util.Set;
import vn.graphplatform.query.cypher.syntax.Expr;

/** Nhận ra những chỗ gọi hàm gộp, tức là hàm lấy nhiều dòng để ra một giá trị, trong một biểu thức. */
public final class AggregateCalls {
    private static final Set<String> FUNCTIONS = Set.of("count", "sum", "avg", "min", "max", "collect");

    private AggregateCalls() {}

    public static boolean isAggregate(String function) {
        return FUNCTIONS.contains(function);
    }

    public static boolean isIn(Expr expr) {
        return !of(expr).isEmpty();
    }

    /** Mọi lần gọi hàm gộp trong một biểu thức. */
    public static Set<Expr> of(Expr expr) {
        if (expr instanceof Expr.Call call && isAggregate(call.function())) {
            return Set.of(call);
        }
        Set<Expr> found = new LinkedHashSet<>();
        expr.map(child -> {
            found.addAll(of(child));
            return child;
        });
        return found;
    }
}

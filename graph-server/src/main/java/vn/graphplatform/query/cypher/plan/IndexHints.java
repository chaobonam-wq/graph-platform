package vn.graphplatform.query.cypher.plan;

import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Expr.Binary;
import vn.graphplatform.query.cypher.syntax.Expr.BinaryOf;
import vn.graphplatform.query.cypher.syntax.Expr.PropertyOf;
import vn.graphplatform.query.cypher.syntax.Expr.Variable;
import vn.graphplatform.schema.model.Schema;

/** Nhận ra những điều kiện mà chỉ mục có thể giúp tìm nhanh hơn. */
final class IndexHints {
    private IndexHints() {}

    /** Null nếu điều kiện này không nói về một thuộc tính của biến, hoặc chỉ mục không giúp được. */
    static Hint of(Schema schema, Expr condition, String variable) {
        if (condition instanceof Expr.Call call && call.function().equals("search")) {
            String key = key(schema, call.arguments().getFirst(), variable);
            return key == null
                    ? null
                    : new Hint(key, Operator.SEARCH, call.arguments().getLast(), condition);
        }
        if (!(condition instanceof BinaryOf(Binary operator, Expr left, Expr right))) {
            return null;
        }
        Hint hint = hint(key(schema, left, variable), forward(operator), right, condition);
        return hint != null ? hint : hint(key(schema, right, variable), backward(operator), left, condition);
    }

    private static Hint hint(String key, Operator operator, Expr value, Expr source) {
        if (operator == null || key == null) {
            return null;
        }
        boolean usable = !key.equals(MatchPlan.ID) || operator == Operator.EQ || operator == Operator.IN;
        return usable ? new Hint(key, operator, value, source) : null;
    }

    /** Tên thuộc tính của biến mà biểu thức này lấy, null nếu là thứ khác. */
    static String key(Schema schema, Expr expr, String variable) {
        Expr self = new Variable(variable);
        return switch (expr) {
            // Kết quả thuật toán không có chỉ mục nên không giúp tìm nhanh hơn.
            case PropertyOf(Expr owner, String key)
            when owner.equals(self) && !AlgorithmResults.isResult(key) ->
                SemanticChecker.isId(schema, key) ? MatchPlan.ID : key;
            case Expr.Call call
            when (call.function().equals("id") || call.function().equals("elementid"))
                    && call.arguments().getFirst().equals(self) -> MatchPlan.ID;
            default -> null;
        };
    }

    private static Operator forward(Binary operator) {
        return switch (operator) {
            case EQ -> Operator.EQ;
            case LT -> Operator.LT;
            case LTE -> Operator.LTE;
            case GT -> Operator.GT;
            case GTE -> Operator.GTE;
            case IN -> Operator.IN;
            default -> null;
        };
    }

    /** Khi thuộc tính nằm ở vế phải: {@code 5 < n.tuổi} là {@code n.tuổi > 5}. */
    private static Operator backward(Binary operator) {
        return switch (operator) {
            case EQ -> Operator.EQ;
            case LT -> Operator.GT;
            case LTE -> Operator.GTE;
            case GT -> Operator.LT;
            case GTE -> Operator.LTE;
            case IN -> Operator.CONTAINS;
            default -> null;
        };
    }
}

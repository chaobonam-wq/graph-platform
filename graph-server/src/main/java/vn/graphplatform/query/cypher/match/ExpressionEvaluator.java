package vn.graphplatform.query.cypher.match;

import java.util.Map;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.value.Row;

/** Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu. */
public interface ExpressionEvaluator {
    Object value(Expr expr, Row row);

    Map<String, Object> values(Map<String, Expr> entries, Row row);

    /** Điều kiện có đúng không. Null, tức là không biết, thì coi như không. */
    boolean test(Expr condition, Row row);

    /** @param owner một đỉnh, một cạnh hoặc một Map */
    Object property(Object owner, String key);
}

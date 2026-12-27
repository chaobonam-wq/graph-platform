package vn.graphplatform.query.cypher.run;

import java.util.Map;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.RowConsumer;

/** Dựng phần còn lại của câu, khi đã biết mệnh đề đang dựng để lại những biến nào. */
@FunctionalInterface
interface NextClause {
    /** @param scope tên và kiểu của những biến mà mệnh đề sau nhìn thấy */
    RowConsumer after(Map<String, VariableKind> scope);
}

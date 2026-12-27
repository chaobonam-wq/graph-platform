package vn.graphplatform.query.cypher.run;

import java.util.List;
import vn.graphplatform.query.cypher.check.AggregateCalls;
import vn.graphplatform.query.cypher.match.ExpressionEvaluator;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Clause.Column;
import vn.graphplatform.query.cypher.syntax.Clause.Order;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Một mệnh đề WITH hoặc RETURN đã kiểm tra xong, sẵn sàng để chạy.
 *
 * @param columns các cột mà mệnh đề này đưa ra
 * @param sortColumns những cột ẩn chỉ để xếp thứ tự, xếp xong thì bỏ
 * @param grouped có hàm gộp
 * @param wide ORDER BY dùng được cả những biến không có trong cột nào
 * @param order các biểu thức để xếp, viết theo tên cột
 * @param needed chỉ những dòng đứng trong chừng này mới có thể được dùng
 * @param where null là không có
 */
record Projection(
        List<Column> columns,
        List<Column> sortColumns,
        boolean grouped,
        boolean distinct,
        boolean wide,
        List<Order> order,
        long needed,
        Expr where) {
    /** Làm tới mệnh đề này thì phải gom các dòng lại một chỗ: nó gộp, xếp, bỏ trùng, đếm dòng, hoặc trả kết quả. */
    static boolean gathersRows(Clause clause) {
        return clause instanceof Clause.Project project
                && (project.returning()
                        || project.distinct()
                        || !project.order().isEmpty()
                        || project.skip() != null
                        || project.limit() != null
                        || hasAggregate(project.columns()));
    }

    static boolean hasAggregate(List<Column> columns) {
        return columns.stream().anyMatch(column -> AggregateCalls.isIn(column.value()));
    }

    List<String> names() {
        return columns.stream().map(Column::name).toList();
    }

    /** Phải xem hết mọi dòng mới biết kết quả, hoặc nhiều dòng vào chỉ ra ít dòng. */
    boolean needsEveryRow() {
        return grouped || distinct || !order.isEmpty();
    }

    /** Tính các cột từ một dòng, khi không có hàm gộp. */
    Row shape(ExpressionEvaluator evaluator, Row row) {
        Row result = wide ? row : Row.EMPTY;
        for (Column column : columns) {
            result = result.with(column.name(), evaluator.value(column.value(), row));
        }
        return result;
    }
}

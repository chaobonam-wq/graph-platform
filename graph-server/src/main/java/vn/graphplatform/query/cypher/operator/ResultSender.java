package vn.graphplatform.query.cypher.operator;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/** Đưa các dòng của RETURN cho bên hỏi. UNION không có ALL thì dòng nào đã đưa rồi sẽ không đưa lại. */
public final class ResultSender {
    private final Predicate<Row> results;
    /** Các dòng đã đưa, null là được đưa trùng. */
    private final Set<Object> sent;

    private final RetainedMemory retainedMemory;

    public ResultSender(Predicate<Row> results, boolean distinct, QueryMemory queryMemory) {
        this.results = results;
        this.sent = distinct ? new HashSet<>() : null;
        this.retainedMemory = new RetainedMemory(queryMemory);
    }

    /**
     * @param columns những cột mà câu trả về
     * @return false khi bên hỏi không cần thêm dòng nào nữa
     */
    public boolean send(List<String> columns, Row row) {
        if (sent == null) {
            return results.test(row);
        }
        if (!sent.add(row.key(columns))) {
            return true;
        }
        retainedMemory.row(row);
        return results.test(row);
    }

    /** Quên những dòng đã đưa, để chạy lại từ đầu. */
    public void clear() {
        if (sent != null) {
            retainedMemory.clear();
            sent.clear();
        }
    }
}

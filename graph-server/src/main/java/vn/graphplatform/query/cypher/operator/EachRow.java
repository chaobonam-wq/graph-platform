package vn.graphplatform.query.cypher.operator;

import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.Row;

/** Xử lý từng dòng một, mỗi dòng cho ra không, một hoặc nhiều dòng. */
public final class EachRow implements RowConsumer {
    /** Việc phải làm với một dòng. */
    @FunctionalInterface
    public interface Work {
        /**
         * @param next nơi nhận những dòng mà việc này đưa ra
         * @return false khi không cần thêm dòng nào nữa
         */
        boolean process(Row row, RowConsumer next);
    }

    private final QueryMemory queryMemory;
    private final Work work;
    private final RowConsumer next;

    public EachRow(QueryMemory queryMemory, Work work, RowConsumer next) {
        this.queryMemory = queryMemory;
        this.work = work;
        this.next = next;
    }

    /** Đi hết chuỗi nơi nhận rồi mới quay lại đây, nên những gì tạo ra cho dòng này đã dùng xong. */
    @Override
    public boolean row(Row row) {
        long mark = queryMemory.mark();
        boolean more = work.process(row, next);
        queryMemory.back(mark);
        return more;
    }

    @Override
    public void end() {
        next.end();
    }
}

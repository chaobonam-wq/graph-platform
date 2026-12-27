package vn.graphplatform.query.cypher.operator;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/** Giữ lại cho tới khi đủ mọi dòng, làm một việc với tất cả, rồi mới đưa đi tiếp. */
public final class AllRows implements RowConsumer {
    private final Consumer<List<Row>> work;
    private final RowConsumer next;
    private final List<Row> rows = new ArrayList<>();
    private final RetainedMemory retainedMemory;

    public AllRows(QueryMemory queryMemory, Consumer<List<Row>> work, RowConsumer next) {
        this.retainedMemory = new RetainedMemory(queryMemory);
        this.work = work;
        this.next = next;
    }

    @Override
    public boolean row(Row row) {
        retainedMemory.row(row);
        return rows.add(row);
    }

    @Override
    public void end() {
        work.accept(rows);
        for (Row row : rows) {
            if (!next.row(row)) {
                break;
            }
        }
        retainedMemory.clear();
        rows.clear();
        next.end();
    }
}

package vn.graphplatform.query.cypher.operator;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/** DISTINCT: dòng nào giống một dòng đã gặp ở mọi cột thì bỏ. */
public final class DistinctRows implements RowConsumer {
    private final List<String> columns;
    private final RowConsumer next;
    private final Set<Object> seen = new HashSet<>();
    private final RetainedMemory retainedMemory;

    public DistinctRows(QueryMemory queryMemory, List<String> columns, RowConsumer next) {
        this.retainedMemory = new RetainedMemory(queryMemory);
        this.columns = columns;
        this.next = next;
    }

    @Override
    public boolean row(Row row) {
        if (!seen.add(row.key(columns))) {
            return true;
        }
        retainedMemory.row(row);
        return next.row(row);
    }

    @Override
    public void end() {
        clear();
        next.end();
    }

    /** Quên những dòng đã gặp. */
    public void clear() {
        retainedMemory.clear();
        seen.clear();
    }
}

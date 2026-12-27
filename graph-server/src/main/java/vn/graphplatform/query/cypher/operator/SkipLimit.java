package vn.graphplatform.query.cypher.operator;

import vn.graphplatform.query.cypher.value.Row;

/** SKIP và LIMIT: bỏ những dòng đầu, rồi chỉ đưa đi tiếp đủ số dòng cần. */
public final class SkipLimit implements RowConsumer {
    private final long skip;
    private final long limit;
    private final RowConsumer next;
    private long skipped;
    private long sent;

    public SkipLimit(long skip, long limit, RowConsumer next) {
        this.skip = skip;
        this.limit = limit;
        this.next = next;
    }

    @Override
    public boolean row(Row row) {
        if (sent == limit) {
            return false;
        }
        if (skipped < skip) {
            skipped++;
            return true;
        }
        sent++;
        return next.row(row) && sent < limit;
    }

    @Override
    public void end() {
        skipped = 0;
        sent = 0;
        next.end();
    }
}

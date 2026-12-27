package vn.graphplatform.query.cypher.operator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import vn.graphplatform.query.cypher.match.ExpressionEvaluator;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/** ORDER BY. Khi chỉ cần {@code most} dòng đầu thì bỏ dần những dòng chắc chắn không được chọn. */
public final class Sorting implements RowConsumer {
    private static final int SPARE = 1000;

    private record Entry(Row row, List<Object> keys, long size) {}

    private final ExpressionEvaluator evaluator;
    private final QueryMemory queryMemory;
    private final RetainedMemory retainedMemory;
    private final List<Clause.Order> order;
    private final long most;
    private final RowConsumer next;
    private final Comparator<Entry> comparator;
    private final List<Entry> entries = new ArrayList<>();

    /** @param most chỉ cần chừng này dòng đứng đầu */
    public Sorting(
            ExpressionEvaluator evaluator,
            QueryMemory queryMemory,
            List<Clause.Order> order,
            long most,
            RowConsumer next) {
        this.evaluator = evaluator;
        this.queryMemory = queryMemory;
        this.retainedMemory = new RetainedMemory(queryMemory);
        this.order = order;
        this.most = most;
        this.next = next;
        this.comparator = this::compare;
    }

    private int compare(Entry a, Entry b) {
        for (int i = 0; i < order.size(); i++) {
            boolean descending = order.get(i).descending();
            Object first = (descending ? b : a).keys.get(i);
            Object second = (descending ? a : b).keys.get(i);
            int sign = CypherValues.ORDER.compare(first, second);
            if (sign != 0) {
                return sign;
            }
        }
        return 0;
    }

    @Override
    public boolean row(Row row) {
        long mark = queryMemory.mark();
        List<Object> keys = new ArrayList<>();
        for (Clause.Order by : order) {
            keys.add(evaluator.value(by.value(), row));
        }
        entries.add(new Entry(row, keys, retainedMemory.row(row)));
        queryMemory.back(mark);
        if (most < Integer.MAX_VALUE / 4 && entries.size() > 2 * most + SPARE) {
            trim();
        }
        return true;
    }

    @Override
    public void end() {
        trim();
        for (Entry entry : entries) {
            if (!next.row(entry.row)) {
                break;
            }
        }
        retainedMemory.clear();
        entries.clear();
        next.end();
    }

    private void trim() {
        entries.sort(comparator);
        if (entries.size() <= most) {
            return;
        }
        List<Entry> extra = entries.subList((int) most, entries.size());
        extra.forEach(entry -> retainedMemory.drop(entry.size));
        extra.clear();
    }
}

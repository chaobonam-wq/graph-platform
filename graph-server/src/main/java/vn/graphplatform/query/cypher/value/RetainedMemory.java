package vn.graphplatform.query.cypher.value;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại. Cùng một danh sách dài nằm ở nhiều dòng thì chỉ tính
 * một lần.
 */
public final class RetainedMemory {
    private static final int LONG = 64;
    private static final int COLUMNS = 4;

    private final QueryMemory queryMemory;
    private final Set<Object> counted = Collections.newSetFromMap(new IdentityHashMap<>());
    private long total;

    public RetainedMemory(QueryMemory queryMemory) {
        this.queryMemory = queryMemory;
    }

    /** Giữ thêm một dòng. Trả về độ nặng của nó, để {@link #drop} khi bỏ riêng dòng đó. */
    public long row(Row row) {
        long size = 1;
        int columns = 0;
        for (Row at = row; at.before() != null; at = at.before()) {
            columns++;
            size += size(at.value());
        }
        return keep(size + columns / COLUMNS);
    }

    /** Giữ thêm một giá trị. */
    public long value(Object value) {
        return keep(1 + size(value));
    }

    public long keep(long size) {
        queryMemory.keep(size);
        total += size;
        return size;
    }

    public void drop(long size) {
        keep(-size);
    }

    /** Không giữ gì nữa. */
    public void clear() {
        queryMemory.drop(total);
        handOver();
    }

    /** Những thứ đang giữ đã giao cho bên khác, họ tự tính tiếp. */
    public void handOver() {
        total = 0;
        counted.clear();
    }

    private long size(Object value) {
        return value instanceof List<?> items && items.size() >= LONG && !counted.add(value)
                ? 0
                : QueryMemory.size(value);
    }
}

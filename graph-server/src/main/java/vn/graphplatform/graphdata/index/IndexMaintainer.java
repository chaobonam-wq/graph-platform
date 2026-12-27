package vn.graphplatform.graphdata.index;

import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/** Giữ bảng INDEX đi cùng với bảng chính. Cần có những dòng nào thì {@link ElementRows} đã nói, ở đây chỉ ghi và bỏ. */
public final class IndexMaintainer {
    private final StoreTransaction tx;
    private final UniqueConstraintChecker unique;

    public IndexMaintainer(StoreTransaction tx, UniqueConstraintChecker unique) {
        this.tx = tx;
        this.unique = unique;
    }

    /** @param owner khóa của chủ nếu là chỉ mục UNIQUE, trống với các loại khác */
    public void put(byte[] key, byte[] owner) {
        if (owner.length > 0) {
            unique.check(key, owner);
        }
        tx.put(Table.INDEX, key, owner);
    }

    public void delete(byte[] key, byte[] owner) {
        // Dòng UNIQUE có thể đang thuộc về đỉnh khác, khi chỉ mục đang dựng trên dữ liệu bị trùng.
        if (owner.length > 0 && !unique.owns(key, owner)) {
            return;
        }
        tx.delete(Table.INDEX, key);
    }

    /** Đưa một đỉnh hoặc cạnh có sẵn vào một chỉ mục đang dựng. */
    public void add(Index index, StoredElement stored) {
        ElementRows.of(index, stored).forEach((row, owner) -> put(row.key(), owner));
    }
}

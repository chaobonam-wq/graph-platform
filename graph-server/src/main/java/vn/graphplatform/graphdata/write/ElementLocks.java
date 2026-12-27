package vn.graphplatform.graphdata.write;

import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/**
 * Giữ một đỉnh hoặc cạnh tới hết giao dịch rồi đọc nó, nên nội dung đọc được là mới nhất và không ai khác sửa được.
 * Null là chưa có.
 */
public final class ElementLocks {
    private final StoreTransaction tx;
    private final Schema full;

    ElementLocks(StoreTransaction tx, Schema full) {
        this.tx = tx;
        this.full = full;
    }

    public StoredElement vertex(Object id) {
        return vertexAt(ElementCodec.vertexKey(id));
    }

    public StoredElement edge(EdgeId id) {
        return edgeAt(ElementCodec.outKey(id));
    }

    StoredElement at(boolean edge, byte[] key) {
        return edge ? edgeAt(key) : vertexAt(key);
    }

    StoredElement vertexAt(byte[] key) {
        byte[] content = tx.lock(Table.VERTEX, key);
        return content == null ? null : ElementCodec.vertex(full, key, content);
    }

    /** @param outKey khóa ở bảng OUT */
    StoredElement edgeAt(byte[] outKey) {
        byte[] content = tx.lock(Table.OUT, outKey);
        return content == null ? null : ElementCodec.edge(full, outKey, content, false);
    }
}

package vn.graphplatform.graphdata.write;

import java.util.Arrays;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.index.IndexMaintainer;
import vn.graphplatform.graphdata.index.UniqueConstraintChecker;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.olap.OlapProperties;
import vn.graphplatform.graphdata.outbox.ChangeRecorder;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.graphdata.storage.ElementRows.Row;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;
import vn.graphplatform.store.session.StoreTransaction;

/**
 * Ghi xuống kho: đổi các dòng của bản cũ thành các dòng của bản mới, ở mọi bảng cùng lúc. Mọi thay đổi của đỉnh và cạnh
 * đều đi qua đây, nên các bảng phụ, chỉ mục và danh sách thay đổi cần báo ra ngoài không thể lệch với dữ liệu chính.
 */
public final class ElementRowWriter {
    private final StoreTransaction tx;
    private final ReadContext read;
    private final ElementLocks locks;
    private final WritePermissions permissions;
    private final PropertyValidator properties;
    private final EndpointValidator ends;
    private final IndexMaintainer indexes;
    /** Null là không ai cần biết đồ thị này đổi gì. */
    private final ChangeRecorder recorder;

    ElementRowWriter(
            StoreTransaction tx,
            ReadContext read,
            ElementLocks locks,
            WritePermissions permissions,
            PropertyValidator properties,
            EndpointValidator ends,
            ChangeRecorder recorder) {
        this.tx = tx;
        this.read = read;
        this.locks = locks;
        this.permissions = permissions;
        this.properties = properties;
        this.ends = ends;
        this.indexes = new IndexMaintainer(tx, new UniqueConstraintChecker(tx, read.schema(), this::removeDead));
        this.recorder = recorder;
    }

    /** Đổi các dòng của {@code old} thành các dòng của {@code now}. Bên nào null là không có. */
    void replace(StoredElement old, StoredElement now) {
        if (old != null && !old.edge()) {
            ends.forget(old.element().id());
        }
        SortedMap<Row, byte[]> before = old == null ? new TreeMap<>() : ElementRows.of(read.full(), old);
        SortedMap<Row, byte[]> after = now == null ? new TreeMap<>() : ElementRows.of(read.full(), now);
        before.forEach((row, value) -> {
            if (!after.containsKey(row)) {
                delete(row, value);
            }
        });
        after.forEach((row, value) -> {
            if (!Arrays.equals(before.get(row), value)) {
                put(row, value);
            }
        });
        properties.changed(old, now);
        // Nhập lại đúng dữ liệu đang có thì không có gì để báo.
        if (recorder != null && (old == null || now == null || !same(before, after))) {
            recorder.add(old, now);
        }
    }

    private static boolean same(SortedMap<Row, byte[]> before, SortedMap<Row, byte[]> after) {
        return before.size() == after.size()
                && before.entrySet().stream().allMatch(row -> Arrays.equals(row.getValue(), after.get(row.getKey())));
    }

    private void put(Row row, byte[] value) {
        if (row.table() == Table.INDEX) {
            indexes.put(row.key(), value);
        } else {
            tx.put(row.table(), row.key(), value);
        }
    }

    private void delete(Row row, byte[] value) {
        if (row.table() == Table.INDEX) {
            indexes.delete(row.key(), value);
        } else {
            tx.delete(row.table(), row.key());
        }
    }

    /** Xóa đỉnh cùng mọi cạnh và mọi giá trị OLAP của nó. Bên gọi đang giữ đỉnh này. */
    void removeVertex(StoredElement vertex) {
        removeEdges(vertex.element().id(), Integer.MAX_VALUE);
        read.full().olap().forEach(key -> OlapProperties.write(tx, vertex, key, null));
        replace(vertex, null);
    }

    /** Xóa tối đa {@code limit} cạnh của một đỉnh, trả về số cạnh đã xóa. */
    int removeEdges(Object vertex, int limit) {
        byte[] prefix = ElementCodec.edgesOf(vertex, read.full(), null);
        List<byte[]> found = Stream.of(Table.OUT, Table.IN)
                .flatMap(table -> RowScanner.scan(tx, table, prefix, StoreReader.after(prefix))
                        .map(entry -> table == Table.OUT ? entry.key() : outKey(entry)))
                .limit(limit)
                .toList();
        found.forEach(this::removeEdge);
        return found.size();
    }

    /** Xóa cạnh ở khóa này của bảng OUT, kể cả khi loại của nó đang bị dọn. */
    public void removeEdge(byte[] outKey) {
        StoredElement old = locks.edgeAt(outKey);
        if (old == null) {
            return;
        }
        permissions.remove(old);
        replace(old, null);
    }

    private byte[] outKey(RowScanner.Entry incoming) {
        return ElementCodec.outKey(((Edge) ElementCodec.edge(read.full(), incoming.key(), incoming.value(), true)
                        .element())
                .id());
    }

    /** Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng. */
    public void addToIndex(Index index, boolean edge, byte[] key) {
        // Giữ lock trước rồi mới đọc, nên nội dung đọc được là mới nhất và không ai sửa được cho tới khi xong.
        StoredElement stored = locks.at(edge, key);
        if (stored != null) {
            indexes.add(index, stored);
        }
    }

    private boolean removeDead(boolean edge, byte[] key) {
        StoredElement owner = locks.at(edge, key);
        if (owner == null || read.visibility().alive(owner)) {
            return false;
        }
        if (edge) {
            replace(owner, null);
        } else {
            removeVertex(owner);
        }
        return true;
    }
}

package vn.graphplatform.graphdata.read;

import java.util.stream.Stream;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreReader;

/** Đọc đỉnh, cạnh theo khóa ở bảng chính. Thứ không còn hoặc không được xem thì là null. */
public final class ElementLoader {
    private final StoreReader rows;
    private final Schema full;
    private final ElementVisibility visibility;

    ElementLoader(StoreReader rows, Schema full, ElementVisibility visibility) {
        this.rows = rows;
        this.full = full;
        this.visibility = visibility;
    }

    StoredElement at(boolean edge, byte[] key) {
        return edge ? edge(key) : vertex(key);
    }

    StoredElement vertex(byte[] key) {
        return vertex(key, rows.get(Table.VERTEX, key));
    }

    StoredElement edge(byte[] key) {
        return edge(key, rows.get(Table.OUT, key));
    }

    /**
     * Đọc nội dung của các khóa lấy từ bảng LABEL. Bảng này xếp cùng thứ tự với bảng chính, nên cho hai con trỏ đi song
     * song thì nhanh hơn là tìm từng khóa. Đang ở trong giao dịch ghi thì không làm vậy được, vì RocksDB không cho sửa
     * đúng dòng mà con trỏ đang đứng.
     */
    Stream<StoredElement> inOrder(boolean edge, Stream<byte[]> keys) {
        if (!rows.frozen()) {
            return keys.map(key -> at(edge, key));
        }
        KeyRangeScan main = rows.scan(edge ? Table.OUT : Table.VERTEX, new byte[0], null);
        return keys.map(key -> edge ? edge(key, main.find(key)) : vertex(key, main.find(key)))
                .onClose(main::close);
    }

    private StoredElement vertex(byte[] key, byte[] content) {
        StoredElement stored = content == null ? null : ElementCodec.vertex(full, key, content);
        return visibility.visible(stored) ? stored : null;
    }

    private StoredElement edge(byte[] key, byte[] content) {
        StoredElement stored = content == null ? null : ElementCodec.edge(full, key, content, false);
        return visibility.visible(stored) ? stored : null;
    }
}

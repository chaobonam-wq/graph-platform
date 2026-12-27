package vn.graphplatform.graphdata.index;

import java.util.List;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/**
 * Cách tìm các đỉnh hoặc cạnh của một loại: đọc những đoạn khóa nào. Kết quả đọc được có thể thừa nên phải kiểm lại,
 * nhưng không bao giờ thiếu.
 *
 * @param index chỉ mục được dùng, null nếu phải đọc hết cả loại
 */
public record IndexPlan(Index index, List<Range> ranges) {
    /** Các khóa từ {@code from} đến ngay trước {@code to}. */
    public record Range(byte[] from, byte[] to) {
        static Range prefix(byte[] prefix) {
            return new Range(prefix, StoreReader.after(prefix));
        }
    }

    public Table table() {
        return index == null ? Table.LABEL : Table.INDEX;
    }

    /** Khóa ở bảng chính, từ một dòng đọc được. */
    public byte[] owner(byte[] key, byte[] value) {
        if (index == null) {
            return ElementCodec.keyInLabel(key);
        }
        return index.type() == Index.Type.UNIQUE
                ? value
                : ElementCodec.keyInIndex(key, index.fields().size());
    }
}

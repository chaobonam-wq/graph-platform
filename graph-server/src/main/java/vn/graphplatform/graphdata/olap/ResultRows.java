package vn.graphplatform.graphdata.olap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.AlgorithmResults.Head;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreReader;

/**
 * Cách xếp kết quả thuật toán thành dòng trong bảng OLAP.
 *
 * <pre>
 * HEAD, số hiệu          → tên, có hiện trên đỉnh không, số dòng (-1 là chưa ghi xong), có tính từ cả đồ thị không
 * ROW, số hiệu, thứ tự   → ID đỉnh, giá trị
 * VALUE, số hiệu, ID đỉnh → giá trị
 * </pre>
 */
public final class ResultRows {
    public static final byte HEAD = 0;
    public static final byte ROW = 1;
    public static final byte VALUE = 2;

    private ResultRows() {}

    /** Mọi kết quả đang có, cũ đứng trước. */
    public static List<Head> heads(StoreReader reader) {
        List<Head> all = new ArrayList<>();
        try (KeyRangeScan keyRangeScan = reader.scan(Table.OLAP, new byte[] {HEAD}, new byte[] {ROW})) {
            while (keyRangeScan.next()) {
                long id = new ByteReader(keyRangeScan.key(), 1).whole();
                all.add(decode(id, keyRangeScan.value()));
            }
        }
        return all;
    }

    private static Head decode(long id, byte[] raw) {
        ByteReader in = new ByteReader(raw);
        // Kết quả ghi từ trước khi có phân quyền thì không có phần cuối, và đều tính từ cả đồ thị.
        return new Head(
                id, (String) in.value(), (boolean) in.value(), (long) in.value(), !in.more() || (boolean) in.value());
    }

    /** Phải kiểm tra trên cùng ảnh chụp với các dòng sắp đọc để không thấy kết quả đang ghi hoặc xóa dở. */
    public static Head completed(StoreReader reader, long id) {
        byte[] raw = reader.get(Table.OLAP, start(HEAD, id).bytes());
        if (raw == null) {
            return null;
        }
        Head head = decode(id, raw);
        return head.rows() < 0 ? null : head;
    }

    /** Số hiệu của kết quả mới nhất của mỗi thuật toán, để hiện trên đỉnh. */
    public static Map<String, Long> latest(StoreReader reader) {
        Map<String, Long> latest = new LinkedHashMap<>();
        heads(reader).stream()
                .filter(head -> head.onVertices() && head.whole() && head.rows() >= 0)
                .forEach(head -> latest.put(AlgorithmResults.MARK + head.name(), head.id()));
        return latest;
    }

    public static byte[] valueKey(long id, Object vertex) {
        return start(VALUE, id).value(vertex).bytes();
    }

    public static ByteWriter start(byte kind, long id) {
        return new ByteWriter().raw(kind).whole(id);
    }
}

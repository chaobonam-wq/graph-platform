package vn.graphplatform.graphdata.storage;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.shared.text.WordTokenizer;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.model.Table;

/**
 * Liệt kê mọi dòng mà một đỉnh hoặc cạnh chiếm trong RocksDB. Thêm, sửa, xóa và dựng chỉ mục đều hỏi lớp này, nên các
 * bảng phụ không thể lệch với dữ liệu chính.
 */
public final class ElementRows {
    static final byte[] EMPTY = {};
    /** Chữ dài hơn thì chỉ phần đầu nằm trong chỉ mục. Kết quả tìm được luôn được kiểm lại nên vẫn đúng. */
    public static final int LONGEST_INDEXED = 512;

    /** Một dòng cần ghi vào kho: thuộc bảng nào và khóa là gì. */
    public record Row(Table table, byte[] key) implements Comparable<Row> {
        @Override
        public int compareTo(Row other) {
            int tables = table.compareTo(other.table);
            return tables != 0 ? tables : Arrays.compareUnsigned(key, other.key);
        }
    }

    private ElementRows() {}

    public static SortedMap<Row, byte[]> of(Schema schema, StoredElement stored) {
        SortedMap<Row, byte[]> rows = new TreeMap<>();
        byte[] content = ElementCodec.content(schema, stored);
        switch (stored.element()) {
            case Vertex vertex -> rows.put(new Row(Table.VERTEX, ElementCodec.vertexKey(vertex.id())), content);
            case Edge edge -> {
                rows.put(new Row(Table.OUT, ElementCodec.outKey(edge.id())), content);
                rows.put(new Row(Table.IN, ElementCodec.inKey(edge.id())), content);
            }
        }
        rows.put(new Row(Table.LABEL, ElementCodec.labelKey(stored)), EMPTY);
        if (stored.expiry() != 0) {
            rows.put(new Row(Table.EXPIRY, ElementCodec.expiryKey(stored)), EMPTY);
        }
        for (Index index : stored.label().propertyIndexes()) {
            if (index.status() == Status.CREATING || index.status() == Status.CREATED) {
                rows.putAll(of(index, stored));
            }
        }
        return rows;
    }

    /** Các dòng trong một chỉ mục. Riêng UNIQUE thì khóa chỉ có giá trị, còn chủ của nó nằm ở phần giá trị. */
    public static SortedMap<Row, byte[]> of(Index index, StoredElement stored) {
        SortedMap<Row, byte[]> rows = new TreeMap<>();
        byte[] owner = ElementCodec.key(stored.element());
        List<Object> values = stored.values(index.fields());
        switch (index.type()) {
            case UNIQUE -> {
                if (!values.contains(null)) {
                    rows.put(new Row(Table.INDEX, ElementCodec.indexPrefix(index.id(), values)), owner);
                }
            }
            case SECONDARY, RANGE, SHARD -> {
                if (values.getFirst() == null) {
                    return rows;
                }
                if (values.getFirst() instanceof Collection<?> items) {
                    items.forEach(item -> add(rows, index, List.of(indexed(item)), owner));
                } else {
                    add(rows, index, values.stream().map(ElementRows::indexed).toList(), owner);
                }
            }
            case SEARCH -> {
                if (values.getFirst() != null) {
                    WordTokenizer.of(values.getFirst()).forEach(word -> add(rows, index, List.of(word), owner));
                }
            }
        }
        return rows;
    }

    public static Object indexed(Object value) {
        return value instanceof String text && text.length() > LONGEST_INDEXED
                ? text.substring(0, LONGEST_INDEXED)
                : value;
    }

    private static void add(SortedMap<Row, byte[]> rows, Index index, List<Object> values, byte[] owner) {
        rows.put(
                new Row(
                        Table.INDEX,
                        new ByteWriter()
                                .raw(ElementCodec.indexPrefix(index.id(), values))
                                .raw(owner)
                                .bytes()),
                EMPTY);
    }
}

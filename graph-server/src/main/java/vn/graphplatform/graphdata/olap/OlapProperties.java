package vn.graphplatform.graphdata.olap;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.index.IndexPlan;
import vn.graphplatform.graphdata.index.IndexPlanner;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/**
 * Thuộc tính OLAP: do một chương trình tính ở ngoài ghi vào cho đỉnh có sẵn, không thuộc loại đỉnh nào. Giá trị nằm ở
 * bảng OLAP, còn việc tìm thì dùng chung bảng INDEX với chỉ mục thường. Chỉ mục của thuộc tính OLAP mang số âm nên
 * không trùng số với chỉ mục nào.
 *
 * <pre>
 * OLAP:  3, số hiệu thuộc tính, ID đỉnh → giá trị
 * INDEX: -(số hiệu thuộc tính), giá trị, ID đỉnh
 * </pre>
 */
public final class OlapProperties {
    /** Đứng sau các loại dòng của {@link ResultRows}. */
    private static final byte VALUE = 3;

    private OlapProperties() {}

    public static byte[] prefix(long property) {
        return new ByteWriter().raw(VALUE).whole(property).bytes();
    }

    public static byte[] indexPrefix(long property) {
        return ElementCodec.indexPrefix(-property, List.of());
    }

    public static byte[] valueKey(PropertyKey key, Object vertex) {
        return new ByteWriter().raw(prefix(key.id())).value(vertex).bytes();
    }

    /** Null nếu khai báo là chỉ để đọc, không để tìm. */
    private static Index index(PropertyKey key) {
        Index.Type type = switch (key.writeType()) {
            case OLAP_SECONDARY -> Index.Type.SECONDARY;
            case OLAP_RANGE -> Index.Type.RANGE;
            case OLTP, OLAP_COMMON -> null;
        };
        return type == null
                ? null
                : new Index(-key.id(), key.name(), type, List.of(key.name()), Status.CREATED, null, null);
    }

    /** Ghi một giá trị, null là bỏ. Bên gọi phải đang giữ đỉnh này. */
    public static void write(StoreTransaction tx, StoredElement vertex, PropertyKey key, Object raw) {
        Object id = vertex.element().id();
        Object value = Values.parse(property(key), raw);
        byte[] at = valueKey(key, id);
        byte[] old = tx.get(Table.OLAP, at);
        Index index = index(key);
        if (old != null && index != null) {
            rows(index, id, vertex.label(), new ByteReader(old).value()).forEach(row -> tx.delete(Table.INDEX, row));
        }
        if (value == null) {
            if (old != null) {
                tx.delete(Table.OLAP, at);
            }
            return;
        }
        tx.put(Table.OLAP, at, new ByteWriter().value(value).bytes());
        if (index != null) {
            rows(index, id, vertex.label(), value).forEach(row -> tx.put(Table.INDEX, row, new byte[0]));
        }
    }

    private static Stream<byte[]> rows(Index index, Object id, Label label, Object value) {
        Vertex only = new Vertex(id, label.name(), Map.of(index.name(), value));
        return ElementRows.of(index, new StoredElement(only, label, 0)).keySet().stream()
                .map(ElementRows.Row::key);
    }

    public static Property property(PropertyKey key) {
        return new Property(key.name(), true, key.dataType(), key.cardinality());
    }

    /**
     * Cách tìm các đỉnh khớp điều kiện khi có điều kiện nhắc tới thuộc tính OLAP. Null là không có điều kiện nào như
     * vậy.
     */
    public static IndexPlan plan(Schema schema, List<Condition> conditions, boolean shown) {
        List<PropertyKey> asked = schema.olap().stream()
                .filter(key -> conditions.stream().anyMatch(c -> c.property().equals(key.name())))
                .toList();
        if (asked.isEmpty()) {
            return null;
        }
        String name = asked.getFirst().name();
        check(
                shown,
                "Thuộc tính '%s' là kết quả tính toán. Muốn tìm theo nó thì đồ thị "
                        + "phải đang bật hiện kết quả tính toán, "
                        + "và bạn phải xem được cả đồ thị",
                name);
        List<Index> indexes = asked.stream()
                .map(OlapProperties::index)
                .filter(Objects::nonNull)
                .toList();
        check(
                !indexes.isEmpty(),
                "Thuộc tính '%s' khai báo kiểu OLAP_COMMON nên chỉ đọc được, không tìm theo nó được",
                name);
        List<Condition> typed = conditions.stream()
                .flatMap(condition -> asked.stream()
                        .filter(key -> key.name().equals(condition.property()))
                        .map(key -> condition.typed(property(key))))
                .toList();
        return IndexPlanner.plan(indexes, typed).orElseGet(() -> IndexPlanner.whole(indexes.getFirst()));
    }
}

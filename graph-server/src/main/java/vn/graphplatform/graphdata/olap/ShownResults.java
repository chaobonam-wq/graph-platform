package vn.graphplatform.graphdata.olap;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/**
 * Kết quả tính toán cần hiện trên đỉnh như thuộc tính: của thuật toán chạy trong máy chủ, và của chương trình bên ngoài
 * ghi vào.
 */
public final class ShownResults {
    private static final ShownResults NONE = new ShownResults(null, Map.of());

    private final StoreReader rows;
    /** Tên thuộc tính → chỗ để giá trị của một đỉnh trong bảng OLAP. */
    private final Map<String, Function<Object, byte[]>> places;

    private ShownResults(StoreReader rows, Map<String, Function<Object, byte[]>> places) {
        this.rows = rows;
        this.places = places;
    }

    /** @param shown false là không hiện gì */
    public static ShownResults of(StoreReader rows, Schema schema, boolean shown) {
        if (!shown) {
            return NONE;
        }
        Map<String, Function<Object, byte[]>> places = new LinkedHashMap<>();
        ResultRows.latest(rows).forEach((name, id) -> places.put(name, vertex -> ResultRows.valueKey(id, vertex)));
        schema.olap().forEach(key -> places.put(key.name(), vertex -> OlapProperties.valueKey(key, vertex)));
        return new ShownResults(rows, places);
    }

    public boolean any() {
        return !places.isEmpty();
    }

    /** Đỉnh này kèm các kết quả của nó. */
    public Vertex on(Vertex vertex) {
        if (places.isEmpty()) {
            return vertex;
        }
        Map<String, Object> properties = new LinkedHashMap<>(vertex.properties());
        places.forEach((name, place) -> {
            byte[] value = rows.get(Table.OLAP, place.apply(vertex.id()));
            if (value != null) {
                properties.put(name, new ByteReader(value).value());
            }
        });
        return new Vertex(vertex.id(), vertex.label(), properties);
    }
}

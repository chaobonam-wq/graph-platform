package vn.graphplatform.graphdata.storage;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.bytes.ByteReader;

/**
 * Thuộc tính của một đỉnh hoặc cạnh, chỉ được giải mã khi có người xem tới. Đi trên đồ thị thì phần lớn chỉ cần biết
 * cạnh nối với ai. Không sửa được.
 */
final class LazyProperties extends AbstractMap<String, Object> {
    private final Schema schema;
    private final ByteReader content;
    private final Map<String, Object> defaults;
    private Map<String, Object> read;

    /** @param content đang đứng ở thuộc tính đầu tiên */
    LazyProperties(Schema schema, Label label, ByteReader content) {
        this.schema = schema;
        this.content = content;
        this.defaults = schema.defaults(label);
    }

    private synchronized Map<String, Object> read() {
        if (read != null) {
            return read;
        }
        Map<String, Object> properties = new LinkedHashMap<>();
        while (content.more()) {
            PropertyKey key = schema.property(content.number());
            Object value = content.value();
            if (key != null) {
                properties.put(key.name(), value);
            }
        }
        defaults.forEach(properties::putIfAbsent);
        return read = Collections.unmodifiableMap(properties);
    }

    @Override
    public Object get(Object key) {
        return read().get(key);
    }

    @Override
    public boolean containsKey(Object key) {
        return read().containsKey(key);
    }

    @Override
    public int size() {
        return read().size();
    }

    @Override
    public Set<Entry<String, Object>> entrySet() {
        return read().entrySet();
    }
}

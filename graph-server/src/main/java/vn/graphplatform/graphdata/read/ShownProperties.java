package vn.graphplatform.graphdata.read;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Thuộc tính của một đỉnh hoặc cạnh, trừ những thuộc tính bị giấu. Chỉ đọc tới bản gốc khi có người xem, vì bản gốc
 * cũng được giải mã muộn.
 */
final class ShownProperties extends AbstractMap<String, Object> {
    private final Map<String, Object> all;
    private final Set<String> hidden;
    private volatile Map<String, Object> shown;

    ShownProperties(Map<String, Object> all, Set<String> hidden) {
        this.all = all;
        this.hidden = hidden;
    }

    private Map<String, Object> shown() {
        Map<String, Object> ready = shown;
        if (ready != null) {
            return ready;
        }
        Map<String, Object> left = new LinkedHashMap<>(all);
        left.keySet().removeAll(hidden);
        return shown = Collections.unmodifiableMap(left);
    }

    @Override
    public Object get(Object name) {
        return hidden.contains(name) ? null : all.get(name);
    }

    @Override
    public boolean containsKey(Object name) {
        return !hidden.contains(name) && all.containsKey(name);
    }

    @Override
    public int size() {
        return shown().size();
    }

    @Override
    public Set<Entry<String, Object>> entrySet() {
        return shown().entrySet();
    }
}

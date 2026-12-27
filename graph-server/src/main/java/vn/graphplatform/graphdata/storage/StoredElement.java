package vn.graphplatform.graphdata.storage;

import java.util.List;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;

/**
 * Một đỉnh hoặc cạnh kèm những gì cần để ghi xuống.
 *
 * @param expiry thời điểm hết hạn, tính bằng mili giây từ 1970; 0 là không hết hạn
 */
public record StoredElement(Element element, Label label, long expiry) {
    public boolean edge() {
        return label instanceof EdgeLabel;
    }

    public boolean expired(long now) {
        return expiry != 0 && expiry <= now;
    }

    public Object value(String property) {
        return element.properties().get(property);
    }

    List<Object> values(List<String> names) {
        return names.stream().map(this::value).toList();
    }
}

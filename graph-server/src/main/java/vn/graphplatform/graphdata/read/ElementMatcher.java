package vn.graphplatform.graphdata.read;

import java.util.List;
import java.util.Optional;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.olap.OlapProperties;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;

/** Đỉnh hoặc cạnh có khớp điều kiện tìm không. */
public final class ElementMatcher {
    private final Schema full;
    private final Schema schema;

    ElementMatcher(Schema full, Schema schema) {
        this.full = full;
        this.schema = schema;
    }

    /** Thuộc tính được hỏi có thể là của loại, hoặc là thuộc tính OLAP. */
    public boolean matches(Element element, List<Condition> conditions) {
        Label label = element instanceof Edge ? schema.edgeLabel(element.label()) : schema.vertexLabel(element.label());
        return conditions.stream()
                .allMatch(condition -> label.property(condition.property())
                        .or(() -> olap(condition.property()))
                        .map(property -> condition.typed(property).matches(element))
                        .orElse(false));
    }

    private Optional<Property> olap(String name) {
        return full.olap().stream()
                .filter(key -> key.name().equals(name))
                .findFirst()
                .map(OlapProperties::property);
    }

    /**
     * Điều kiện với giá trị đúng kiểu của loại này. Rỗng là loại này không có thuộc tính được hỏi, nên chắc chắn không
     * có kết quả.
     */
    static Optional<List<Condition>> typed(Label label, List<Condition> conditions) {
        if (conditions.stream()
                .anyMatch(condition -> label.property(condition.property()).isEmpty())) {
            return Optional.empty();
        }
        return Optional.of(conditions.stream()
                .map(condition ->
                        condition.typed(label.property(condition.property()).orElseThrow()))
                .toList());
    }

    /** Chỉ mục có thể dẫn tới thứ đã đổi hoặc chỉ giống phần đầu, nên thứ tìm được luôn phải kiểm lại. */
    static boolean matches(StoredElement found, Label label, List<Condition> typed) {
        return found != null
                && found.label().id() == label.id()
                && typed.stream().allMatch(condition -> condition.matches(found.element()));
    }
}

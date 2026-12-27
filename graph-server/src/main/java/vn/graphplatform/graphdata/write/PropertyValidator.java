package vn.graphplatform.graphdata.write;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;

/** Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không. */
public final class PropertyValidator {
    private final Schema full;
    /** Những đỉnh, cạnh đang thiếu thuộc tính bắt buộc: ID → câu báo lỗi. Xem {@link #completeLater}. */
    private final Map<Object, String> incomplete = new LinkedHashMap<>();

    private boolean completeLater;

    PropertyValidator(Schema full) {
        this.full = full;
    }

    /** Từ đây chỉ kiểm tra thuộc tính bắt buộc ở cuối giao dịch. */
    public void completeLater() {
        completeLater = true;
    }

    /** Gọi ở cuối giao dịch: còn thứ nào thiếu thì báo lỗi. */
    public void requireComplete() {
        incomplete.values().stream().findFirst().ifPresent(message -> {
            throw bad(message);
        });
    }

    /**
     * Nhớ rằng {@code old} vừa đổi thành {@code now}, để cuối giao dịch biết thứ nào còn thiếu. Bên nào null là không
     * có.
     */
    void changed(StoredElement old, StoredElement now) {
        if (!completeLater) {
            return;
        }
        if (old != null) {
            incomplete.remove(old.element().id());
        }
        if (now == null) {
            return;
        }
        now.label().properties().stream()
                .filter(property ->
                        !property.nullable() && !now.element().properties().containsKey(property.name()))
                .findFirst()
                .ifPresent(property -> incomplete.put(now.element().id(), lacking(property, now.label())));
    }

    /** Thuộc tính của {@code old} sau khi sửa. Thuộc tính tạo nên ID thì không sửa được. */
    Map<String, Object> change(StoredElement old, Map<String, ?> changes) {
        for (String key : old.label().keys()) {
            if (!changes.containsKey(key)) {
                continue;
            }
            Object wanted = Values.parse(old.label().property(key).orElseThrow(), changes.get(key));
            check(old.value(key).equals(wanted), "Không sửa được '%s' vì nó tạo nên ID", key);
        }
        return combine(old.label(), old.element().properties(), changes);
    }

    /** Ghép {@code changes} vào {@code base}, kiểm tra kiểu và những thuộc tính bắt buộc. */
    Map<String, Object> combine(Label label, Map<String, Object> base, Map<String, ?> changes) {
        Map<String, Object> merged = new HashMap<>(base);
        if (changes != null) {
            changes.forEach((name, raw) -> {
                check(!AlgorithmResults.isResult(name), "'%s' là kết quả của thuật toán nên không sửa được", name);
                Property property = label.property(name)
                        .orElseThrow(() -> bad("Loại '%s' không có thuộc tính '%s'", label.name(), name));
                Object value = Values.parse(property, raw);
                if (value == null) {
                    merged.remove(name);
                } else {
                    merged.put(name, value);
                }
            });
        }
        Map<String, Object> defaults = full.defaults(label);
        Map<String, Object> ordered = new LinkedHashMap<>();
        for (Property property : label.properties()) {
            Object value = merged.getOrDefault(property.name(), defaults.get(property.name()));
            if (value == null && !property.nullable() && !completeLater) {
                throw bad(lacking(property, label));
            }
            if (value != null) {
                ordered.put(property.name(), value);
            }
        }
        for (Index index : label.propertyIndexes()) {
            check(
                    index.type() != Index.Type.UNIQUE
                            || index.fields().stream()
                                    .map(ordered::get)
                                    .noneMatch(value -> value instanceof String text
                                            && text.length() > ElementRows.LONGEST_INDEXED),
                    "Giá trị trong chỉ mục duy nhất '%s' dài tối đa %d ký tự",
                    index.name(),
                    ElementRows.LONGEST_INDEXED);
        }
        return Collections.unmodifiableMap(ordered);
    }

    private static String lacking(Property property, Label label) {
        return "Thiếu thuộc tính '" + property.name() + "' của loại '" + label.name() + "'";
    }
}

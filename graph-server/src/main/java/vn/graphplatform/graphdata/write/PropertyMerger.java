package vn.graphplatform.graphdata.write;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;

/**
 * Gộp giá trị mới với giá trị đang có: theo khai báo của thuộc tính (cộng dồn, lấy lớn nhất…), hoặc theo cách người gọi
 * yêu cầu.
 */
public final class PropertyMerger {
    private final Schema full;
    private final Schema schema;
    private final PropertyValidator properties;

    PropertyMerger(Schema full, Schema schema, PropertyValidator properties) {
        this.full = full;
        this.schema = schema;
        this.properties = properties;
    }

    /**
     * Ghi đè lên {@code old}: thay mọi thuộc tính, trừ những thuộc tính khai báo là phải gộp và những thuộc tính người
     * ghi không được xem.
     */
    Map<String, Object> onto(StoredElement old, Map<String, Object> written) {
        Set<String> aggregates = full.aggregates(old.label()).keySet();
        Set<String> hidden = schema.hidden(old.label());
        if (aggregates.isEmpty() && hidden.isEmpty()) {
            return written;
        }
        Map<String, Object> kept = new HashMap<>(old.element().properties());
        kept.keySet().removeIf(name -> !aggregates.contains(name) && !hidden.contains(name));
        return properties.combine(old.label(), kept, aggregate(old, written));
    }

    /** Thuộc tính nào khai báo là phải gộp thì gộp giá trị mới với giá trị đang có. */
    Map<String, Object> aggregate(StoredElement old, Map<String, ?> values) {
        Map<String, Object> all = new HashMap<>(values);
        full.aggregates(old.label()).forEach((name, type) -> {
            Object before = old.value(name);
            Object after = Values.parse(old.label().property(name).orElseThrow(), values.get(name));
            if (before != null && after != null) {
                all.put(name, aggregate(type, before, after));
            }
        });
        return all;
    }

    private static Object aggregate(AggregateType type, Object before, Object after) {
        return switch (type) {
            case NONE -> after;
            case OLD -> before;
            case MAX -> Merge.BIGGER.apply(before, after);
            case MIN -> Merge.SMALLER.apply(before, after);
            case SUM -> Merge.SUM.apply(before, after);
            case SET -> Merge.UNION.apply(before, after);
            case LIST -> Merge.APPEND.apply(before, after);
        };
    }

    /** Như {@link #aggregate}, rồi gộp thêm theo {@code rules} của người gọi. */
    Map<String, Object> merge(StoredElement old, Map<String, ?> values, Map<String, Merge> rules) {
        Map<String, Object> changes = aggregate(old, values);
        for (Map.Entry<String, Merge> rule : rules.entrySet()) {
            String name = rule.getKey();
            Property property = old.label().property(name).orElse(null);
            Object before = property == null ? null : old.value(name);
            Object after = property == null ? null : Values.parse(property, values.get(name));
            if (before != null && after != null) {
                changes.put(name, rule.getValue().apply(before, after));
            }
        }
        return changes;
    }
}

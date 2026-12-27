package vn.graphplatform.schema.model;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Một loại đỉnh, ví dụ "người" hoặc "công ty": đỉnh loại này có những thuộc tính nào và ID được lấy từ đâu. */
public record VertexLabel(
        long id,
        String name,
        IdStrategy idStrategy,
        List<Property> properties,
        List<String> primaryKeys,
        List<Index> propertyIndexes,
        boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData,
        Status status,
        LocalDateTime createTime)
        implements Label {
    public VertexLabel {
        properties = Values.fixed(properties);
        primaryKeys = Values.fixed(primaryKeys);
        propertyIndexes = Values.fixed(propertyIndexes);
        style = Values.fixed(style);
        userData = Values.fixed(userData);
    }

    /** ID của đỉnh lấy từ đâu. */
    public enum IdStrategy {
        PRIMARY_KEY,
        AUTOMATIC,
        CUSTOMIZE_STRING,
        CUSTOMIZE_NUMBER,
        CUSTOMIZE_UUID
    }

    @Override
    public List<String> keys() {
        return primaryKeys;
    }

    /** Các thuộc tính được chọn để hiện tên. Rỗng nếu đỉnh hiện bằng ID. */
    public List<String> displayFields() {
        return style.get("display_fields") instanceof Collection<?> fields
                ? fields.stream()
                        .map(String::valueOf)
                        .filter(field -> property(field).isPresent())
                        .toList()
                : List.of();
    }

    /**
     * Thuộc tính giữ tên gọi, khi loại đỉnh này phân biệt bằng mã chứ không phải bằng tên: nhân viên có mã NV05 tên là
     * Bảo.
     */
    public Optional<String> nameField() {
        if (idStrategy != IdStrategy.PRIMARY_KEY) {
            return Optional.empty();
        }
        return displayFields().stream()
                .filter(field -> !primaryKeys.contains(field)
                        && property(field)
                                .filter(key -> key.single() && key.dataType() == DataType.TEXT)
                                .isPresent())
                .findFirst();
    }

    /** Tên của một đỉnh, viết như trên hình vẽ. Rỗng nếu loại này không có thuộc tính nào làm tên. */
    public String nameOf(Map<String, Object> values) {
        List<String> fields = displayFields().isEmpty() ? primaryKeys : displayFields();
        return fields.stream()
                .map(values::get)
                .filter(Objects::nonNull)
                .map(value -> String.valueOf(Values.show(value)))
                .collect(Collectors.joining(" - "));
    }

    @Override
    public VertexLabel with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status) {
        return new VertexLabel(
                id,
                name,
                idStrategy,
                properties,
                primaryKeys,
                indexes,
                openLabelIndex,
                ttl,
                ttlStartTime,
                style,
                userData,
                status,
                createTime);
    }

    @Override
    public VertexLabel with(long ttl, String ttlStartTime, Map<String, Object> userData) {
        return new VertexLabel(
                id,
                name,
                idStrategy,
                properties,
                primaryKeys,
                propertyIndexes,
                openLabelIndex,
                ttl,
                ttlStartTime,
                style,
                userData,
                status,
                createTime);
    }
}

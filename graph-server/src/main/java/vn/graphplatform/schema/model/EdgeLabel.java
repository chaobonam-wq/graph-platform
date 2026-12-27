package vn.graphplatform.schema.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * @param parentLabel tên loại cha, chỉ có ở loại con
 * @param linkMultiTimes hai đỉnh nối với nhau được nhiều lần, phân biệt bằng khóa sắp xếp
 */
public record EdgeLabel(
        long id,
        String name,
        Type edgelabelType,
        String parentLabel,
        String sourceLabel,
        String targetLabel,
        boolean linkMultiTimes,
        List<Property> properties,
        List<String> sortKeys,
        List<Index> propertyIndexes,
        boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData,
        Status status,
        LocalDateTime createTime)
        implements Label {
    public EdgeLabel {
        properties = Values.fixed(properties);
        sortKeys = Values.fixed(sortKeys);
        propertyIndexes = Values.fixed(propertyIndexes);
        style = Values.fixed(style);
        userData = Values.fixed(userData);
    }

    /** Loại cạnh đứng một mình, làm nhóm cho các loại khác, hay thuộc về một nhóm. */
    public enum Type {
        NORMAL,
        PARENT,
        SUB
    }

    @Override
    public List<String> keys() {
        return sortKeys;
    }

    @Override
    public EdgeLabel with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status) {
        return new EdgeLabel(
                id,
                name,
                edgelabelType,
                parentLabel,
                sourceLabel,
                targetLabel,
                linkMultiTimes,
                properties,
                sortKeys,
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
    public EdgeLabel with(long ttl, String ttlStartTime, Map<String, Object> userData) {
        return new EdgeLabel(
                id,
                name,
                edgelabelType,
                parentLabel,
                sourceLabel,
                targetLabel,
                linkMultiTimes,
                properties,
                sortKeys,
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

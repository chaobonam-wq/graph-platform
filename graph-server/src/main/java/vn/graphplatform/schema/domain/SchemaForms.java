package vn.graphplatform.schema.domain;

import java.util.List;
import java.util.Map;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.VertexLabel;

/** Những gì người dùng gửi lên để khai báo. Câu lệnh schema cũng được đổi thành các mẫu này rồi mới kiểm tra. */
public final class SchemaForms {
    private SchemaForms() {}

    /** Khai báo một thuộc tính. Bỏ trống phần nào thì dùng mặc định của phần đó. */
    public record PropertyForm(
            String name,
            PropertyKey.DataType dataType,
            PropertyKey.Cardinality cardinality,
            PropertyKey.AggregateType aggregateType,
            PropertyKey.WriteType writeType,
            Map<String, Object> userData) {
        public PropertyForm {
            dataType = dataType == null ? PropertyKey.DataType.TEXT : dataType;
            cardinality = cardinality == null ? PropertyKey.Cardinality.SINGLE : cardinality;
            writeType = writeType == null ? PropertyKey.WriteType.OLTP : writeType;
        }
    }

    /** Dùng một thuộc tính đã khai báo trong một loại. */
    public record UseForm(String name, boolean nullable) {}

    /**
     * @param rebuild có đưa ngay dữ liệu đang có vào chỉ mục không. Nếu không thì chỉ mục chưa dùng được, đợi tới khi
     * có người bấm dựng lại
     */
    public record IndexForm(
            String name, Index.Type type, List<String> fields, Map<String, Object> userData, Boolean rebuild) {
        public IndexForm {
            fields = orEmpty(fields);
            rebuild = rebuild == null || rebuild;
        }
    }

    /** Khai báo một loại đỉnh. */
    public record VertexForm(
            String name,
            VertexLabel.IdStrategy idStrategy,
            List<UseForm> properties,
            List<String> primaryKeys,
            List<IndexForm> propertyIndexes,
            Boolean openLabelIndex,
            long ttl,
            String ttlStartTime,
            Map<String, Object> style,
            Map<String, Object> userData) {
        public VertexForm {
            properties = orEmpty(properties);
            primaryKeys = orEmpty(primaryKeys);
            propertyIndexes = orEmpty(propertyIndexes);
            openLabelIndex = openLabelIndex == null || openLabelIndex;
        }
    }

    /** Khai báo một loại cạnh. */
    public record EdgeForm(
            String name,
            EdgeLabel.Type edgelabelType,
            String parentLabel,
            String sourceLabel,
            String targetLabel,
            boolean linkMultiTimes,
            List<UseForm> properties,
            List<String> sortKeys,
            List<IndexForm> propertyIndexes,
            Boolean openLabelIndex,
            long ttl,
            String ttlStartTime,
            Map<String, Object> style,
            Map<String, Object> userData) {
        public EdgeForm {
            edgelabelType = edgelabelType == null ? EdgeLabel.Type.NORMAL : edgelabelType;
            properties = orEmpty(properties);
            sortKeys = orEmpty(sortKeys);
            propertyIndexes = orEmpty(propertyIndexes);
            openLabelIndex = openLabelIndex == null || openLabelIndex;
        }
    }

    /**
     * Phần nào null là giữ nguyên.
     *
     * @param nullableProperties những thuộc tính đang bắt buộc, từ nay được để trống
     * @param ttl thời hạn mới, chỉ áp dụng cho những gì ghi từ lúc này
     * @param ttlStartTime mốc mới để tính thời hạn
     * @param userData thêm vào hoặc thay từng mục trong thông tin tự đặt
     * @param removeUserData tên những mục bỏ đi
     */
    public record ChangeForm(
            Map<String, Object> style,
            List<UseForm> appendProperties,
            List<IndexForm> appendPropertyIndexes,
            List<String> removePropertyIndexes,
            List<String> nullableProperties,
            Long ttl,
            String ttlStartTime,
            Map<String, Object> userData,
            List<String> removeUserData) {
        public ChangeForm {
            appendProperties = orEmpty(appendProperties);
            appendPropertyIndexes = orEmpty(appendPropertyIndexes);
            removePropertyIndexes = orEmpty(removePropertyIndexes);
            nullableProperties = orEmpty(nullableProperties);
            removeUserData = orEmpty(removeUserData);
        }
    }

    /**
     * Sửa thông tin tự đặt của một thuộc tính, trong đó có giá trị mặc định ở mục {@code ~default_value}.
     *
     * @param userData thêm vào hoặc thay từng mục
     * @param removeUserData tên những mục bỏ đi
     */
    public record ChangePropertyForm(Map<String, Object> userData, List<String> removeUserData) {
        public ChangePropertyForm {
            removeUserData = orEmpty(removeUserData);
        }
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}

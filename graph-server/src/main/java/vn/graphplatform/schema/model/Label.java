package vn.graphplatform.schema.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Loại đỉnh hoặc loại cạnh. */
public sealed interface Label permits VertexLabel, EdgeLabel {
    /** Số hiệu ghi xuống RocksDB. Loại đỉnh và loại cạnh đánh số riêng nên có thể trùng nhau. */
    long id();

    String name();

    List<Property> properties();

    List<Index> propertyIndexes();

    /** Thời hạn sống tính bằng mili giây, 0 là không hết hạn. */
    long ttl();

    /** Thuộc tính ngày giờ dùng làm mốc tính thời hạn. Null thì tính từ lúc ghi. */
    String ttlStartTime();

    Map<String, Object> style();

    /** Thông tin tự đặt, máy chủ chỉ giữ hộ. */
    Map<String, Object> userData();

    Status status();

    LocalDateTime createTime();

    /** Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh. */
    List<String> keys();

    /** Bản sao với những phần sửa được đã thay. */
    Label with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status);

    Label with(long ttl, String ttlStartTime, Map<String, Object> userData);

    default Label with(List<Index> indexes) {
        return with(properties(), indexes, style(), status());
    }

    default Optional<Property> property(String name) {
        // Được gọi cho từng thuộc tính của từng đỉnh, cạnh, nên dùng vòng lặp thường cho nhanh.
        for (Property property : properties()) {
            if (property.name().equals(name)) {
                return Optional.of(property);
            }
        }
        return Optional.empty();
    }

    default Optional<Index> index(long id) {
        return propertyIndexes().stream().filter(index -> index.id() == id).findFirst();
    }
}

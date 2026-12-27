package vn.graphplatform.schema.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Chỉ mục của một loại đỉnh hoặc loại cạnh. {@code id} là số hiệu ghi xuống RocksDB, {@code userData} là thông tin tự
 * đặt.
 *
 * @param createTime null nếu chỉ mục có từ trước khi lúc tạo được ghi lại
 */
public record Index(
        long id,
        String name,
        Type type,
        List<String> fields,
        Status status,
        Map<String, Object> userData,
        LocalDateTime createTime) {
    public Index {
        fields = Values.fixed(fields);
        userData = Values.fixed(userData);
    }

    /** Chỉ mục tìm được theo kiểu nào. */
    public enum Type {
        SECONDARY,
        RANGE,
        SEARCH,
        SHARD,
        UNIQUE
    }

    public Index with(Status status) {
        return new Index(id, name, type, fields, status, userData, createTime);
    }

    public Index with(Map<String, Object> userData) {
        return new Index(id, name, type, fields, status, userData, createTime);
    }
}

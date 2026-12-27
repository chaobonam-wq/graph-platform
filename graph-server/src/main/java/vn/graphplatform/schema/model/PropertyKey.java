package vn.graphplatform.schema.model;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Khai báo một thuộc tính. {@code id} là số hiệu ghi xuống RocksDB.
 *
 * @param aggregateType ghi thêm một lần nữa vào cùng đỉnh, cùng cạnh thì gộp với giá trị đang có thế nào
 * @param writeType dữ liệu thường, hay kết quả do một chương trình tính ở ngoài ghi vào
 * @param userData thông tin tự đặt, máy chủ chỉ hiểu {@link #DEFAULT}
 */
public record PropertyKey(
        long id,
        String name,
        DataType dataType,
        Cardinality cardinality,
        AggregateType aggregateType,
        WriteType writeType,
        Map<String, Object> userData,
        LocalDateTime createTime) {
    /**
     * Tên của giá trị mặc định trong {@link #userData}: đỉnh, cạnh không có thuộc tính này thì coi như có giá trị đó.
     */
    public static final String DEFAULT = "~default_value";

    /** Khai báo lưu từ bản trước không có ba phần này. */
    public PropertyKey {
        aggregateType = aggregateType == null ? AggregateType.NONE : aggregateType;
        writeType = writeType == null ? WriteType.OLTP : writeType;
        userData = Values.fixed(userData);
    }

    public PropertyKey with(Map<String, Object> userData) {
        return new PropertyKey(id, name, dataType, cardinality, aggregateType, writeType, userData, createTime);
    }

    /** Giá trị mặc định, đã đúng kiểu. Null nếu không có. */
    public Object defaultValue() {
        return Values.parse(new Property(name, true, dataType, cardinality), userData.get(DEFAULT));
    }

    /** Giá trị này do ai ghi: người dùng, hay kết quả thuật toán. */
    public enum WriteType {
        /** Dữ liệu thường, nằm trong đỉnh hoặc cạnh của những loại có dùng tới thuộc tính này. */
        OLTP,
        /** Kết quả tính toán, gắn được vào đỉnh của mọi loại. Chỉ để đọc. */
        OLAP_COMMON,
        /** Như trên, tìm được theo giá trị bằng nhau. */
        OLAP_SECONDARY,
        /** Như trên, tìm được cả theo khoảng. */
        OLAP_RANGE
    }

    /** Ghi thêm vào một thuộc tính đã có giá trị thì được gì: thay mới, lấy lớn nhất, cộng dồn… */
    public enum AggregateType {
        /** Giá trị mới thay giá trị cũ. */
        NONE,
        MAX,
        MIN,
        SUM,
        /** Giữ giá trị được ghi đầu tiên. */
        OLD,
        /** Gộp hai tập hợp. */
        SET,
        /** Nối hai danh sách. */
        LIST
    }

    /** Kiểu của giá trị. */
    public enum DataType {
        TEXT,
        BOOLEAN,
        BYTE,
        INT,
        LONG,
        FLOAT,
        DOUBLE,
        DATE,
        UUID,
        BLOB;

        public boolean number() {
            return ordered() && this != DATE;
        }

        /** Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng". */
        public boolean ordered() {
            return switch (this) {
                case BYTE, INT, LONG, FLOAT, DOUBLE, DATE -> true;
                case TEXT, BOOLEAN, UUID, BLOB -> false;
            };
        }
    }

    /** Mỗi đỉnh hoặc cạnh có một giá trị hay nhiều giá trị ở thuộc tính này. */
    public enum Cardinality {
        SINGLE,
        LIST,
        SET
    }
}

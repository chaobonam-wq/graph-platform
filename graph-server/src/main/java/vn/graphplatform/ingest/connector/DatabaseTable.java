package vn.graphplatform.ingest.connector;

import java.util.List;
import java.util.Set;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/**
 * Một bảng của cơ sở dữ liệu quan hệ, hoặc một file nhìn như một bảng, đủ để biết nó giữ những gì và nối tới đâu.
 *
 * @param primaryKey các cột khóa chính theo đúng thứ tự, rỗng là bảng không có khóa
 */
public record DatabaseTable(Name name, List<Column> columns, List<String> primaryKey, List<ForeignKey> foreignKeys) {
    public DatabaseTable {
        columns = List.copyOf(columns);
        primaryKey = List.copyOf(primaryKey);
        foreignKeys = List.copyOf(foreignKeys);
    }

    /** @param schema trống nếu loại cơ sở dữ liệu này không chia schema */
    public record Name(String schema, String table) {
        public Name {
            schema = schema == null ? "" : schema;
        }

        @Override
        public String toString() {
            return schema.isEmpty() ? table : schema + "." + table;
        }
    }

    /**
     * @param type kiểu gần nhất trong đồ thị; null nếu đồ thị không cất được, như cột kiểu mảng
     * @param optional cột được phép trống; với file thì là cột có trống thật
     * @param distinct dòng nào cũng có giá trị và không giá trị nào lặp lại; chỉ biết với file, vì file được đọc thử
     * @param nearly những kiểu khác mà ít nhất nửa số giá trị viết đúng, chỉ có ở file vì file không khai báo kiểu
     */
    public record Column(String name, DataType type, boolean optional, boolean distinct, Set<DataType> nearly) {
        public Column {
            nearly = Set.copyOf(nearly);
        }

        /** Cột của cơ sở dữ liệu: kiểu đã được khai báo sẵn. */
        public Column(String name, DataType type, boolean optional) {
            this(name, type, optional, false, Set.of());
        }
    }

    /**
     * Một mối nối sang bảng khác.
     *
     * @param targetColumns cột thứ i của {@code columns} trỏ tới cột thứ i ở đây
     * @param evidence null nếu nguồn có khai báo khóa ngoại; khác null nghĩa là không ai khai báo, máy chỉ thấy các giá
     *     trị trùng nhau
     */
    public record ForeignKey(List<String> columns, Name target, List<String> targetColumns, Evidence evidence) {
        public ForeignKey {
            columns = List.copyOf(columns);
            targetColumns = List.copyOf(targetColumns);
        }

        public ForeignKey(List<String> columns, Name target, List<String> targetColumns) {
            this(columns, target, targetColumns, null);
        }

        public boolean declared() {
            return evidence == null;
        }
    }

    /**
     * Căn cứ của một mối nối mà máy thấy trong dữ liệu.
     *
     * @param matched bao nhiêu giá trị có trong khóa của bảng kia
     * @param checked đã đem so bao nhiêu giá trị khác nhau
     * @param partial bảng kia dài quá nên mới xem phần đầu, vì vậy có giá trị chưa tìm thấy
     */
    public record Evidence(long matched, long checked, boolean partial) {}
}

package vn.graphplatform.ingest.relational.domain;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import vn.graphplatform.ingest.connector.DatabaseTable.Evidence;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/**
 * Mỗi bảng của cơ sở dữ liệu, hoặc mỗi file của một bộ file, trở thành gì trong đồ thị. Máy đề xuất, người dùng sửa,
 * rồi gửi lại đúng dạng này.
 *
 * <p>Nhận từ ngoài vào nên không tin được: {@link PlanWriter} kiểm lại từng tên với cấu trúc thật của cơ sở dữ liệu.
 */
public record DatabasePlan(List<TablePlan> tables) {
    public DatabasePlan {
        tables = tables == null ? List.of() : List.copyOf(tables);
    }

    /** Bảng này trở thành gì trong đồ thị. */
    public enum Use {
        /** Mỗi dòng là một đỉnh. */
        VERTEX,
        /** Mỗi dòng là một cạnh nối hai bảng khác, như bảng "sinh viên học lớp nào". */
        EDGE,
        /**
         * Mỗi dòng là thông tin thêm cho một đỉnh của bảng khác, như bảng "hồ sơ sức khỏe" có khóa chính cũng là mã
         * người.
         */
        EXTEND,
        SKIP
    }

    /** Điều người dùng nên biết về một bảng. Câu chữ do giao diện viết. */
    public enum Remark {
        /** Không có khóa chính nên không phân biệt được các dòng, bảng bị bỏ qua. */
        NO_KEY,
        /** Không có khóa chính, nên hai dòng cùng nối một cặp sẽ gộp thành một cạnh. */
        ROWS_MERGED,
        /** Khóa ngoại trỏ tới cột không phải khóa chính, nên được giữ làm thuộc tính thường. */
        NOT_ON_KEY,
        /** Khóa ngoại trỏ tới bảng không nằm trong những bảng đã chọn. */
        OUTSIDE,
        /** Cột kiểu tệp hoặc kiểu mảng, mặc định không nhập. */
        NOT_IMPORTED,
        /**
         * Mỗi dòng nối hai dòng của cùng một bảng, như cuộc gọi giữa hai số điện thoại. Muốn vẽ nó thành đường nối thì
         * đổi được.
         */
        COULD_BE_EDGE
    }

    /**
     * @param columns những cột mà điều này nói tới
     * @param table bảng ở đầu kia của khóa ngoại, null nếu không nói về khóa ngoại
     */
    public record Note(Remark remark, List<String> columns, String table) {}

    /**
     * @param key là một phần của khóa chính, luôn được nhập
     * @param distinct không giá trị nào lặp lại, nên làm khóa được; chỉ biết với file
     */
    public record Field(String column, DataType type, boolean key, boolean distinct, boolean use) {}

    /**
     * Một mối nối sang bảng khác, được chọn thì trở thành quan hệ.
     *
     * @param columns các cột của khóa, xếp theo thứ tự khóa chính của bảng đích
     * @param label tên quan hệ, ban đầu là tên cột
     * @param inward quan hệ đi từ bảng đích về dòng này. Máy luôn đề xuất chiều đi ra, đúng chiều mà cột trỏ tới
     * @param use người dùng đã đồng ý. Mối nối do nguồn khai báo thì đồng ý sẵn, còn mối nối máy thấy thì chờ người
     *     dùng chọn
     * @param evidence vì sao máy gợi ý mối nối này, null nếu nguồn có khai báo hoặc người dùng tự thêm
     */
    public record Link(
            List<String> columns,
            String schema,
            String table,
            String label,
            boolean inward,
            boolean use,
            Evidence evidence) {
        public Link {
            columns = columns == null ? List.of() : List.copyOf(columns);
        }

        public Link(List<String> columns, String schema, String table, String label, boolean inward, boolean use) {
            this(columns, schema, table, label, inward, use, null);
        }

        Name target() {
            return new Name(schema, table);
        }
    }

    /**
     * @param label tên loại đỉnh, hoặc tên loại cạnh
     * @param display cột làm tên hiện trên hình, null là hiện bằng khóa
     * @param fields cột khóa đứng trước, đúng thứ tự của khóa
     * @param links khi mỗi dòng là một cạnh thì cạnh đi từ mối nối thứ nhất tới mối nối thứ hai
     */
    public record TablePlan(
            String schema,
            String table,
            Use use,
            String label,
            String display,
            List<Field> fields,
            List<Link> links,
            List<Note> notes) {
        public TablePlan {
            use = use == null ? Use.SKIP : use;
            fields = fields == null ? List.of() : List.copyOf(fields);
            links = links == null ? List.of() : List.copyOf(links);
            notes = notes == null ? List.of() : List.copyOf(notes);
        }

        Name name() {
            return new Name(schema, table);
        }

        public Stream<Link> used() {
            return links.stream().filter(Link::use);
        }
    }

    /** Những bảng sẽ được nhập. */
    public List<Name> used() {
        return tables.stream()
                .filter(table -> table.use() != Use.SKIP)
                .map(TablePlan::name)
                .toList();
    }

    public Optional<TablePlan> of(Name name) {
        return tables.stream().filter(table -> table.name().equals(name)).findFirst();
    }
}

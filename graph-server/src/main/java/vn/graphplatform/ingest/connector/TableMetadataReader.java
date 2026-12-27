package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import vn.graphplatform.ingest.connector.DatabaseTable.Column;
import vn.graphplatform.ingest.connector.DatabaseTable.ForeignKey;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Hỏi cơ sở dữ liệu xem một bảng có những cột nào, khóa nào. Chỉ đọc phần khai báo, không đọc dòng nào. */
final class TableMetadataReader {
    /** Số có nhiều chữ số hơn thế thì không vừa kiểu LONG. */
    private static final int LONGEST_WHOLE = 18;

    /** Một khóa ngoại đang đọc dở: mỗi dòng trả về chỉ nói về một cột. */
    private record Half(Name target, TreeMap<Integer, String> columns, TreeMap<Integer, String> targetColumns) {
        ForeignKey done() {
            return new ForeignKey(List.copyOf(columns.values()), target, List.copyOf(targetColumns.values()));
        }
    }

    private final String catalog;
    private final DatabaseMetaData about;

    TableMetadataReader(Connection connection) throws SQLException {
        this.catalog = connection.getCatalog();
        this.about = connection.getMetaData();
    }

    DatabaseTable read(Name name) throws SQLException {
        List<Column> columns = columns(name);
        if (columns.isEmpty()) {
            throw missing("Không có bảng '%s', hoặc tài khoản này không được xem nó", name);
        }
        // Trình điều khiển xếp khóa ngoại theo tên bảng ở đầu kia. Xếp lại theo cột, vì cột đứng trước thường là đầu đi
        // của quan hệ.
        List<String> order = columns.stream().map(Column::name).toList();
        List<ForeignKey> links = foreignKeys(name).stream()
                .sorted(Comparator.comparingInt(
                        key -> order.indexOf(key.columns().getFirst())))
                .toList();
        return new DatabaseTable(name, columns, primaryKey(name), links);
    }

    private List<Column> columns(Name name) throws SQLException {
        Map<Integer, Column> found = new TreeMap<>();
        try (ResultSet rows = about.getColumns(catalog, schemaPattern(name), pattern(name.table()), "%")) {
            while (rows.next()) {
                // Trình điều khiển nào không hiểu dấu thoát thì có thể trả về cả bảng có tên na ná.
                if (!name.table().equals(rows.getString("TABLE_NAME"))) {
                    continue;
                }
                String column = rows.getString("COLUMN_NAME");
                found.put(
                        rows.getInt("ORDINAL_POSITION"),
                        new Column(
                                column,
                                type(
                                        rows.getInt("DATA_TYPE"),
                                        rows.getString("TYPE_NAME"),
                                        rows.getInt("COLUMN_SIZE"),
                                        rows.getInt("DECIMAL_DIGITS")),
                                rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls));
            }
        }
        return List.copyOf(found.values());
    }

    private List<String> primaryKey(Name name) throws SQLException {
        Map<Integer, String> found = new TreeMap<>();
        try (ResultSet rows = about.getPrimaryKeys(catalog, schema(name), name.table())) {
            while (rows.next()) {
                found.put(rows.getInt("KEY_SEQ"), rows.getString("COLUMN_NAME"));
            }
        }
        return List.copyOf(found.values());
    }

    private List<ForeignKey> foreignKeys(Name name) throws SQLException {
        Map<String, Half> found = new LinkedHashMap<>();
        int unnamed = 0;
        try (ResultSet rows = about.getImportedKeys(catalog, schema(name), name.table())) {
            while (rows.next()) {
                int at = rows.getInt("KEY_SEQ");
                Name target = new Name(rows.getString("PKTABLE_SCHEM"), rows.getString("PKTABLE_NAME"));
                String key = rows.getString("FK_NAME");
                // Khóa ngoại được phép không có tên, khi đó cột đầu tiên của nó mở ra một khóa mới.
                if (key == null) {
                    key = "#" + (at == 1 ? ++unnamed : unnamed);
                }
                Half half = found.computeIfAbsent(key, _ -> new Half(target, new TreeMap<>(), new TreeMap<>()));
                half.columns().put(at, rows.getString("FKCOLUMN_NAME"));
                half.targetColumns().put(at, rows.getString("PKCOLUMN_NAME"));
            }
        }
        List<ForeignKey> all = new ArrayList<>();
        found.values().forEach(half -> all.add(half.done()));
        return all;
    }

    private static String schema(Name name) {
        return name.schema().isEmpty() ? null : name.schema();
    }

    private String schemaPattern(Name name) throws SQLException {
        return name.schema().isEmpty() ? null : pattern(name.schema());
    }

    /** {@code getColumns} coi gạch dưới và phần trăm là ký tự thay thế, nên tên bảng phải được thoát trước. */
    private String pattern(String name) throws SQLException {
        String escape = about.getSearchStringEscape();
        if (escape == null || escape.isEmpty()) {
            return name;
        }
        return name.replace(escape, escape + escape).replace("_", escape + "_").replace("%", escape + "%");
    }

    static DataType type(int jdbc, String name, int size, int digits) {
        // Mỗi hãng báo kiểu này một cách: OTHER, BINARY, CHAR.
        if ("uuid".equalsIgnoreCase(name)) {
            return DataType.UUID;
        }
        return switch (jdbc) {
            case Types.BOOLEAN -> DataType.BOOLEAN;
            case Types.BIT -> size <= 1 ? DataType.BOOLEAN : DataType.TEXT;
            case Types.TINYINT, Types.SMALLINT, Types.INTEGER, Types.BIGINT -> DataType.LONG;
            // Oracle khai báo NUMBER trống thì không có số chữ số; coi là số lẻ cho chắc.
            case Types.NUMERIC, Types.DECIMAL ->
                digits == 0 && size > 0 && size <= LONGEST_WHOLE ? DataType.LONG : DataType.DOUBLE;
            case Types.REAL, Types.FLOAT, Types.DOUBLE -> DataType.DOUBLE;
            case Types.DATE, Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> DataType.DATE;
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> DataType.BLOB;
            case Types.ARRAY, Types.STRUCT, Types.REF, Types.REF_CURSOR -> null;
            default -> DataType.TEXT;
        };
    }
}

package vn.graphplatform.ingest.connector;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;

/** Đọc cấu trúc các bảng của một H2 trong bộ nhớ, bằng đúng lớp dùng cho cơ sở dữ liệu thật. */
public final class H2Tables {
    private H2Tables() {}

    public static List<DatabaseTable> read(Connection connection, String... names) throws SQLException {
        TableMetadataReader reader = new TableMetadataReader(connection);
        List<DatabaseTable> tables = new ArrayList<>();
        for (String name : names) {
            tables.add(reader.read(new Name("PUBLIC", name)));
        }
        return tables;
    }
}

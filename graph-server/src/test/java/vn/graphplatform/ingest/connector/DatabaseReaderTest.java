package vn.graphplatform.ingest.connector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;
import vn.graphplatform.ingest.connector.DatabaseSource.Config;
import vn.graphplatform.ingest.connector.DatabaseSource.Kind;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.shared.error.DomainException;

class DatabaseReaderTest {
    private final String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";

    @Test
    @DisplayName("ING-1: bản phát hành không kèm trình điều khiển của hãng khác, thiếu thì báo cách thêm")
    void missingDriver() {
        assumeFalse(ClassUtils.isPresent("oracle.jdbc.OracleDriver", null), "Đang dựng với -Pdrivers");
        Config oracle = new Config(Kind.ORACLE, "localhost", 1521, false, "d", null, null, "t", null, List.of());
        assertThatThrownBy(() -> new DatabaseSource(new AllowedHosts(Set.of("localhost"))).validate("DEFAULT", oracle))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("chưa có trình điều khiển ORACLE");
    }

    @Test
    @DisplayName("ING-1: nối không được thì nói rõ sai mật khẩu, sai tên cơ sở dữ liệu, hay không tới được máy kia")
    void refusals() {
        Config config =
                new Config(Kind.POSTGRESQL, "10.0.0.5", 5432, false, "ban_hang", "a", null, "t", null, List.of());
        assertThat(DatabaseSource.refusal(config, new SQLException("FATAL: password authentication failed", "28P01")))
                .hasMessage("Tên đăng nhập hoặc mật khẩu không đúng");
        assertThat(DatabaseSource.refusal(config, new SQLException("ORA-01017", "72000", 1017)))
                .hasMessage("Tên đăng nhập hoặc mật khẩu không đúng");
        assertThat(DatabaseSource.refusal(config, new SQLException("FATAL: database does not exist", "3D000")))
                .hasMessage("Máy chủ 10.0.0.5 không có cơ sở dữ liệu nào tên 'ban_hang'");
        assertThat(DatabaseSource.refusal(config, new SQLException("Unknown database", "42000", 1049)))
                .hasMessageContaining("không có cơ sở dữ liệu nào tên");
        assertThat(DatabaseSource.refusal(config, new SQLException("Connection refused", "08001")))
                .hasMessageStartingWith("Không nối được tới 10.0.0.5:5432. ")
                .hasMessageEndingWith("Chi tiết: Connection refused");
    }

    private void run(String... commands) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url);
                Statement statement = connection.createStatement()) {
            for (String command : commands) {
                statement.execute(command);
            }
        }
    }

    private static Config table(String name, String... orderBy) {
        return new Config(Kind.POSTGRESQL, "h", 1, false, "d", null, null, name, null, List.of(orderBy));
    }

    private static Config query(String sql, String... orderBy) {
        return new Config(Kind.POSTGRESQL, "h", 1, false, "d", null, null, null, sql, List.of(orderBy));
    }

    private DatabaseReader open(Config config, String from, String to) throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        connection.setAutoCommit(false);
        return new DatabaseReader(connection, config, new Part(from, to, false, "thử"));
    }

    /** Đọc từng đoạn năm dòng, mỗi đoạn mở lại nguồn từ đầu. */
    private List<SourceRow> readInParts(Config config) throws SQLException {
        List<SourceRow> all = new ArrayList<>();
        String position = null;
        while (true) {
            try (DatabaseReader reader = open(config, position, null)) {
                for (int i = 0; i < 5; i++) {
                    SourceRow sourceRow = reader.next();
                    if (sourceRow == null) {
                        return all;
                    }
                    all.add(sourceRow);
                }
                position = reader.position();
            }
        }
    }

    @Test
    @DisplayName("ING-4: đọc bảng theo khóa chính, dừng ở đâu cũng đọc tiếp được, khóa một cột hay nhiều cột")
    void readsOnFromAnyPlace() throws SQLException {
        run(
                "create table \"Đơn\" (\"Mã\" int, \"dòng\" varchar(9), \"tiền\" decimal(12, "
                        + "2), primary key (\"Mã\", \"dòng\"))",
                "insert into \"Đơn\" select x / 4, 'd' || mod(x, 4), x * 1.5 from system_range(0, 22)",
                "create table mot (id uuid primary key, x int)",
                "insert into mot select random_uuid(), x from system_range(1, 23)");
        List<SourceRow> rows = readInParts(table("Đơn"));
        assertThat(rows).hasSize(23).doesNotHaveDuplicates();
        assertThat(rows.get(5).place()).isEqualTo("Mã=1, dòng=d1");
        assertThat(readInParts(table("MOT"))).hasSize(23).doesNotHaveDuplicates();
        assertThat(readInParts(query("select \"Mã\" * 10 + 1 as so, \"dòng\" as d from \"Đơn\"", "so", "d")))
                .hasSize(23)
                .doesNotHaveDuplicates();

        try (DatabaseReader reader = open(table("Đơn"), "[\"long:1\",\"text:d2\"]", "[\"long:3\",\"text:d0\"]")) {
            assertThat(reader.columns()).containsExactly("Mã", "dòng", "tiền");
            List<String> places = new ArrayList<>();
            for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
                places.add(sourceRow.place());
            }
            assertThat(places)
                    .containsExactly(
                            "Mã=1, dòng=d3",
                            "Mã=2, dòng=d0",
                            "Mã=2, dòng=d1",
                            "Mã=2, dòng=d2",
                            "Mã=2, dòng=d3",
                            "Mã=3, dòng=d0");
        }
    }

    @Test
    @DisplayName("ING-4: không có khóa thì không đánh dấu được chỗ đọc; khóa trùng hoặc trống thì báo lỗi")
    void withoutKeys() throws SQLException {
        run("create table t (a int, b int)", "insert into t values (1, 1), (1, 2), (null, 3)");
        try (DatabaseReader reader = open(table("T"), null, null)) {
            assertThat(reader.next()).isNotNull();
            assertThat(reader.position()).isNull();
        }
        try (DatabaseReader reader = open(query("select * from t where a is not null", "a"), null, null)) {
            reader.next();
            assertThatThrownBy(reader::next)
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("Có hai dòng cùng A=1");
        }
        try (DatabaseReader reader = open(query("select * from t where a is null", "a"), null, null)) {
            assertThatThrownBy(reader::next).isInstanceOf(DomainException.class).hasMessageContaining("giá trị trống");
        }
        assertThatThrownBy(() -> open(table("T", "lạ"), null, null)).hasMessageContaining("Không có cột 'lạ'");
    }

    @Test
    @DisplayName("ING-2: đổi các kiểu của SQL về kiểu của Java")
    void types() throws SQLException {
        run(
                "create table t (id int primary key, luc timestamp, ngay date, gio time, dung boolean, chu "
                        + "clob, mang varchar array, so numeric(20, 5), vung timestamp with time zone)",
                "insert into t values (1, '2026-01-02 03:04:05.678', '2026-01-02', '03:04:05', true, "
                        + "'dài', array['a', 'b'], 12345678901234.56789, null)");
        try (DatabaseReader reader = open(table("T"), null, null)) {
            assertThat(reader.next().values().values())
                    .containsExactly(
                            1,
                            LocalDateTime.parse("2026-01-02T03:04:05.678"),
                            LocalDate.parse("2026-01-02"),
                            "03:04:05",
                            true,
                            "dài",
                            List.of("a", "b"),
                            new java.math.BigDecimal("12345678901234.56789"),
                            null);
        }
    }
}

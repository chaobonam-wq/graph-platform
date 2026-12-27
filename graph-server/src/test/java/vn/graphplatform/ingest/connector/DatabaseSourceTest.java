package vn.graphplatform.ingest.connector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import vn.graphplatform.ingest.connector.DatabaseSource.Config;
import vn.graphplatform.ingest.connector.DatabaseSource.Kind;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.shared.error.DomainException;

/** Đọc từ một PostgreSQL thật. Chỉ chạy khi có biến GRAPH_TEST_POSTGRES dạng máy:cổng/cơ sở dữ liệu/người dùng. */
@EnabledIfEnvironmentVariable(named = "GRAPH_TEST_POSTGRES", matches = ".+")
class DatabaseSourceTest {
    private static final String PASSWORD = System.getenv().getOrDefault("GRAPH_TEST_POSTGRES_PASSWORD", "");
    private final String[] server =
            System.getenv().getOrDefault("GRAPH_TEST_POSTGRES", "h:1/d/u").split("[:/]");
    private final String schema = "nguồn " + UUID.randomUUID().toString().substring(0, 8);
    private final DatabaseSource source = new DatabaseSource(new AllowedHosts(Set.of(server[0])));

    private void run(String... commands) throws SQLException {
        String url = "jdbc:postgresql://%s:%s/%s".formatted((Object[]) server);
        try (Connection connection = DriverManager.getConnection(url, server[3], PASSWORD);
                Statement statement = connection.createStatement()) {
            for (String command : commands) {
                statement.execute(command);
            }
        }
    }

    @BeforeEach
    void create() throws SQLException {
        run("create schema \"%s\"".formatted(schema));
    }

    @AfterEach
    void drop() throws SQLException {
        run("drop schema \"%s\" cascade".formatted(schema));
    }

    private Config config(String table, String query, String... orderBy) {
        return new Config(
                Kind.POSTGRESQL,
                server[0],
                Integer.parseInt(server[1]),
                false,
                server[2],
                server[3],
                schema,
                table,
                query,
                List.of(orderBy));
    }

    private List<SourceRow> read(Config config, String from, String to, int most) {
        List<SourceRow> rows = new ArrayList<>();
        try (RowReader reader = source.open("DEFAULT", config, PASSWORD, new Part(from, to, false, "thử"))) {
            for (SourceRow sourceRow; rows.size() < most && (sourceRow = reader.next()) != null; ) {
                rows.add(sourceRow);
            }
            last = reader.position();
        }
        return rows;
    }

    private String last;

    @Test
    @DisplayName("ING-2: đọc PostgreSQL thật: mọi kiểu cột, tên tiếng Việt, tự tìm khóa chính")
    void readsEveryType() throws SQLException {
        run(
                "create type \"%s\".hạng as enum ('vàng', 'bạc')".formatted(schema),
                """
                create table "%s"."Khách hàng" (mã bigint primary key, tên text, nợ numeric(12, 2), điểm double precision, tốt boolean, lúc timestamp,
                 ngày date, khóa uuid, thêm jsonb, thẻ text[], ảnh bytea, hạng "%s".hạng, trống int)""".formatted(schema, schema),
                """
                insert into "%s"."Khách hàng" values (5000000000, 'Nguyễn "Đạt"', 1234567.89, 0.5, true, '2026-01-31 08:30:15', '2026-02-01',
                 '0190163d-8694-739b-aea5-966c26f8ad91', '{"a": [1, 2]}', '{x,y}', '\\x0102', 'vàng', null)""".formatted(schema));
        assertThat(source.tables(config("", null), PASSWORD)).contains(Map.of("schema", schema, "table", "Khách hàng"));
        SourceRow sourceRow = read(config("Khách hàng", null), null, null, 10).getFirst();
        assertThat(sourceRow.place()).isEqualTo("mã=5000000000");
        assertThat(sourceRow.values())
                .containsEntry("mã", 5_000_000_000L)
                .containsEntry("tên", "Nguyễn \"Đạt\"")
                .containsEntry("nợ", new BigDecimal("1234567.89"))
                .containsEntry("điểm", 0.5)
                .containsEntry("tốt", true)
                .containsEntry("lúc", LocalDateTime.of(2026, 1, 31, 8, 30, 15))
                .containsEntry("ngày", LocalDate.of(2026, 2, 1))
                .containsEntry("khóa", UUID.fromString("0190163d-8694-739b-aea5-966c26f8ad91"))
                .containsEntry("thêm", "{\"a\": [1, 2]}")
                .containsEntry("thẻ", List.of("x", "y"))
                .containsEntry("ảnh", new byte[] {1, 2})
                .containsEntry("hạng", "vàng")
                .containsEntry("trống", null);
    }

    @Test
    @DisplayName("ING-4: đọc PostgreSQL từng đoạn rồi đọc tiếp, kể cả khóa nhiều cột, không thiếu và không lặp")
    void continuesWhereItStopped() throws SQLException {
        run(
                "create table \"%s\".việc (nhóm text, lúc timestamp, số int, primary key (nhóm, lúc, số))"
                        .formatted(schema),
                ("insert into \"%s\".việc select 'n' || g %% 3, timestamp '2026-01-01' + g %% 50 * interval "
                                + "'1 second 7 microseconds', g from generate_series(1, 5000) g")
                        .formatted(schema));
        Config config = config("việc", null);
        List<SourceRow> whole = read(config, null, null, Integer.MAX_VALUE);
        List<SourceRow> parts = new ArrayList<>();
        String at = null;
        for (List<SourceRow> part; !(part = read(config, at, null, 700)).isEmpty(); at = last) {
            parts.addAll(part);
        }
        assertThat(parts).hasSize(5000).isEqualTo(whole);

        // Lượt sau dừng đúng ở chỗ lượt đầu đã đọc tới, dù bảng có thêm dòng.
        read(config, null, null, 1234);
        String to = last;
        run("insert into \"%s\".việc values ('n9', now()::timestamp, 1)".formatted(schema));
        assertThat(read(config, null, to, Integer.MAX_VALUE)).isEqualTo(whole.subList(0, 1234));
    }

    @Test
    @DisplayName("ING-6: nguồn chỉ đọc được, không sửa được dữ liệu của nơi khác; nối không được thì nói rõ")
    void onlyReads() throws SQLException {
        run(
                "create table \"%s\".t (a int primary key)".formatted(schema),
                "insert into \"%s\".t values (1)".formatted(schema),
                "create sequence \"%s\".đếm".formatted(schema));
        assertThatThrownBy(() -> read(
                        config(null, "with x as (delete from \"%s\".t returning a) select * from x".formatted(schema)),
                        null,
                        null,
                        1))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("must be at the top level");
        assertThatThrownBy(
                        () -> read(config(null, "select nextval('\"%s\".đếm') as a".formatted(schema)), null, null, 1))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("read-only");
        assertThat(read(config(null, "select a as b from \"%s\".t".formatted(schema), "b"), null, null, 9))
                .extracting(SourceRow::values)
                .containsExactly(Map.of("b", 1));

        Config closed = new Config(Kind.POSTGRESQL, server[0], 1, false, server[2], server[3], null, "t", null, null);
        assertThatThrownBy(() -> read(closed, null, null, 1))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Không nối được tới " + server[0] + ":1");
        Config secured = new Config(
                Kind.POSTGRESQL,
                server[0],
                Integer.parseInt(server[1]),
                true,
                server[2],
                server[3],
                null,
                "t",
                null,
                null);
        assertThatThrownBy(() -> read(secured, null, null, 1))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("SSL");
    }
}

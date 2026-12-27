package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.shared.error.DomainException;

/**
 * Một bảng hoặc một câu SELECT ở cơ sở dữ liệu khác. Địa chỉ JDBC do máy chủ ghép lấy, vì địa chỉ JDBC viết tự do có
 * thể bật những chức năng nguy hiểm của trình điều khiển, như đọc file hay nạp lớp Java.
 */
@Component
public class DatabaseSource implements Source<DatabaseSource.Config> {
    private static final int MOST_TABLES = 2000;

    enum Kind {
        POSTGRESQL(
                "org.postgresql.Driver",
                "jdbc:postgresql://%s:%d/%s",
                Map.of("connectTimeout", "10", "tcpKeepAlive", "true"),
                Map.of("sslmode", "verify-full", "sslfactory", "org.postgresql.ssl.DefaultJavaSSLFactory"),
                Map.of("sslmode", "prefer")),
        MYSQL(
                "com.mysql.cj.jdbc.Driver",
                "jdbc:mysql://%s:%d/%s",
                Map.of(
                        "connectTimeout",
                        "10000",
                        "useCursorFetch",
                        "true",
                        "allowLoadLocalInfile",
                        "false",
                        "zeroDateTimeBehavior",
                        "CONVERT_TO_NULL"),
                Map.of("sslMode", "VERIFY_IDENTITY"),
                Map.of("sslMode", "PREFERRED", "allowPublicKeyRetrieval", "true")),
        SQLSERVER(
                "com.microsoft.sqlserver.jdbc.SQLServerDriver",
                "jdbc:sqlserver://%s:%d;databaseName=%s",
                Map.of("loginTimeout", "10"),
                Map.of("encrypt", "true"),
                Map.of("encrypt", "false")),
        ORACLE(
                "oracle.jdbc.OracleDriver",
                "jdbc:oracle:thin:@%s:%d/%s",
                Map.of("oracle.net.CONNECT_TIMEOUT", "10000"),
                Map.of("oracle.net.ssl_server_dn_match", "true"),
                Map.of());

        private final String driver;
        private final String url;
        private final Map<String, String> always;
        private final Map<String, String> secured;
        private final Map<String, String> plain;

        Kind(
                String driver,
                String url,
                Map<String, String> always,
                Map<String, String> secured,
                Map<String, String> plain) {
            this.driver = driver;
            this.url = url;
            this.always = always;
            this.secured = secured;
            this.plain = plain;
        }
    }

    /** Mã lỗi riêng của SQL Server và Oracle khi sai tên hay mật khẩu. PostgreSQL và MySQL dùng mã chung 28xxx. */
    private static final Set<Integer> WRONG_LOGIN = Set.of(18456, 1017);
    /** Mã lỗi riêng của MySQL, SQL Server và Oracle khi không có cơ sở dữ liệu ấy. PostgreSQL dùng mã chung 3D000. */
    private static final Set<Integer> NO_DATABASE = Set.of(1049, 4060, 12514);

    /**
     * @param database tên cơ sở dữ liệu; với Oracle là tên dịch vụ
     * @param tls bắt buộc mã hóa, và chứng thư của máy chủ phải hợp lệ
     * @param schema để trống là schema mặc định
     * @param table đọc cả bảng này, hoặc
     * @param query đọc kết quả của câu SELECT này
     * @param orderBy những cột đánh dấu chỗ đã đọc, gộp lại không được trùng; để trống là khóa chính của bảng
     */
    public record Config(
            Kind kind,
            String host,
            int port,
            boolean tls,
            String database,
            String username,
            String schema,
            String table,
            String query,
            List<String> orderBy) {
        public Config {
            orderBy = orderBy == null ? List.of() : List.copyOf(orderBy);
        }

        /** Cùng nơi này nhưng đọc cả bảng {@code name}, xếp theo khóa chính của nó. */
        public Config of(DatabaseTable.Name name) {
            return new Config(
                    kind,
                    host,
                    port,
                    tls,
                    database,
                    username,
                    name.schema().isEmpty() ? null : name.schema(),
                    name.table(),
                    null,
                    null);
        }

        boolean hasQuery() {
            return query != null && !query.isBlank();
        }
    }

    private final AllowedHosts hosts;

    DatabaseSource(AllowedHosts hosts) {
        this.hosts = hosts;
    }

    @Override
    public Type type() {
        return Type.DATABASE;
    }

    @Override
    public Class<Config> config() {
        return Config.class;
    }

    @Override
    public void validate(String space, Config config) {
        checkConnection(config);
        boolean table = config.table() != null && !config.table().isBlank();
        check(table != config.hasQuery(), "Hãy chọn một bảng, hoặc viết một câu SELECT");
        if (!config.hasQuery()) {
            return;
        }
        check(config.query().strip().matches("(?is)(select|with)\\b.*"), "Câu lệnh phải bắt đầu bằng SELECT hoặc WITH");
        check(!config.query().contains(";"), "Chỉ viết một câu SELECT, không có dấu chấm phẩy");
    }

    @Override
    public String target(Config config) {
        return "%s %s:%d %s %s".formatted(config.kind(), config.host(), config.port(), config.tls(), config.username());
    }

    @Override
    public RowReader open(String space, Config config, String password, Part part) {
        Connection connection = connect(config, password);
        try {
            return new DatabaseReader(connection, config, part);
        } catch (SQLException e) {
            close(connection);
            throw bad("Không đọc được dữ liệu: %s", reason(e));
        } catch (RuntimeException e) {
            close(connection);
            throw e;
        }
    }

    /** Tên các bảng và view, để người dùng chọn. */
    public List<Map<String, String>> tables(Config config, String password) {
        checkConnection(config);
        List<Map<String, String>> found = new ArrayList<>();
        Connection connection = connect(config, password);
        try (ResultSet rows = connection
                .getMetaData()
                .getTables(connection.getCatalog(), null, "%", new String[] {"TABLE", "VIEW", "PARTITIONED TABLE"})) {
            while (rows.next() && found.size() < MOST_TABLES) {
                String schema = rows.getString("TABLE_SCHEM");
                if (schema != null && schema.matches("(?i)information_schema|pg_catalog|sys|system")) {
                    continue;
                }
                found.add(Map.of("schema", schema == null ? "" : schema, "table", rows.getString("TABLE_NAME")));
            }
            return found;
        } catch (SQLException e) {
            throw bad("Không lấy được danh sách bảng: %s", reason(e));
        } finally {
            close(connection);
        }
    }

    /** Các cột, khóa chính và khóa ngoại của từng bảng. */
    public List<DatabaseTable> describe(Config config, String password, List<DatabaseTable.Name> names) {
        checkConnection(config);
        Connection connection = connect(config, password);
        try {
            TableMetadataReader reader = new TableMetadataReader(connection);
            List<DatabaseTable> tables = new ArrayList<>();
            for (DatabaseTable.Name name : names) {
                tables.add(reader.read(name));
            }
            return tables;
        } catch (SQLException e) {
            throw bad("Không đọc được cấu trúc của bảng: %s", reason(e));
        } finally {
            close(connection);
        }
    }

    private void checkConnection(Config config) {
        check(config.kind() != null, "Chưa chọn loại cơ sở dữ liệu");
        check(
                ClassUtils.isPresent(config.kind().driver, null),
                "Máy chủ chưa có trình điều khiển %s. Người cài đặt xem mục 'Nhập dữ liệu' trong README để thêm",
                config.kind());
        hosts.require(config.host(), config.port());
        check(
                config.database() != null && config.database().matches("[\\p{L}\\p{N}_.$-]{1,128}"),
                "Tên cơ sở dữ liệu không hợp lệ");
    }

    private static Connection connect(Config config, String password) {
        Properties options = new Properties();
        options.putAll(config.kind().always);
        options.putAll(config.tls() ? config.kind().secured : config.kind().plain);
        if (config.username() != null) {
            options.put("user", config.username());
        }
        if (password != null) {
            options.put("password", password);
        }
        String url = config.kind().url.formatted(config.host(), config.port(), config.database());
        if (config.kind() == Kind.ORACLE && config.tls()) {
            url = url.replace("@", "@tcps://");
        }
        try {
            Driver driver =
                    (Driver) BeanUtils.instantiateClass(ClassUtils.resolveClassName(config.kind().driver, null));
            Connection connection = driver.connect(url, options);
            // Đọc trong một giao dịch chỉ đọc. Vài trình điều khiển cũng chỉ trả kết quả theo từng đoạn khi làm vậy.
            connection.setAutoCommit(false);
            connection.setReadOnly(true);
            return connection;
        } catch (SQLException e) {
            throw refusal(config, e);
        }
    }

    /**
     * Hai chỗ hay điền nhầm nhất thì nói thẳng ra. Còn lại thì kèm câu của trình điều khiển, thường bằng tiếng Anh, vì
     * người quản trị cần đọc nó.
     */
    static DomainException refusal(Config config, SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        if (state.startsWith("28") || WRONG_LOGIN.contains(e.getErrorCode())) {
            return bad("Tên đăng nhập hoặc mật khẩu không đúng");
        }
        if (state.equals("3D000") || NO_DATABASE.contains(e.getErrorCode())) {
            return bad("Máy chủ %s không có cơ sở dữ liệu nào tên '%s'", config.host(), config.database());
        }
        return unreachable(
                "Không nối được tới %s:%d. Hãy xem lại địa chỉ, cổng, và máy đó có đang chạy không. Chi tiết: %s",
                config.host(), config.port(), reason(e));
    }

    static String reason(SQLException e) {
        String message = e.getMessage() == null
                ? e.getClass().getSimpleName()
                : e.getMessage().strip();
        return message.length() <= 500 ? message : message.substring(0, 500) + "…";
    }

    static void close(Connection connection) {
        try {
            connection.rollback();
            connection.close();
        } catch (SQLException e) {
            // Kết nối đã hỏng thì cũng coi như đã đóng.
        }
    }
}

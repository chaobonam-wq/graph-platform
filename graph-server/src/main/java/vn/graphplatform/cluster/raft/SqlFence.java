package vn.graphplatform.cluster.raft;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.config.ClusterSettings;

/**
 * Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi,
 * kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay. Bảng {@code cluster_leader} cho biết tới lượt ai
 * (<i>Fencing Token</i>). Kết nối nào mở ra cũng xem bảng này trước, không phải lượt mình thì chỉ được đọc; câu lệnh đó
 * nằm trong {@code application-cluster.properties}. Kết nối đã mở từ trước thì bị cắt.
 */
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class SqlFence {
    /** Tên mà mọi kết nối của ứng dụng này mang, đặt trong {@code application-cluster.properties}. */
    private static final String APPLICATION = "graph-platform";
    /** Kết nối mở sau khi đã giành lượt thì tự biết là không được ghi, nên chỉ cần cắt những cái mở từ trước. */
    private static final String OLDER = """
            from pg_stat_activity
            where application_name = ?
              and datname = current_database()
              and usename = current_user
              and backend_start < ?""";

    private static final long CUT_WITHIN = TimeUnit.SECONDS.toNanos(5);
    private static final long LOOK_MS = 10;

    private final String id;
    private final String url;
    private final Properties login = new Properties();
    private final DataSource pool;

    SqlFence(ClusterSettings settings, DataSourceProperties sql, DataSource pool) {
        this.id = settings.id();
        this.pool = pool;
        this.url = sql.determineUrl();
        if (url == null || !url.startsWith("jdbc:postgresql:")) {
            throw new IllegalStateException(
                    "Chạy nhiều máy chủ thì phải dùng PostgreSQL chung cho cả cụm, hiện đang là " + url);
        }
        login.setProperty("user", Objects.requireNonNull(sql.determineUsername(), "Chưa có tên đăng nhập PostgreSQL"));
        String password = sql.determinePassword();
        if (password != null) {
            login.setProperty("password", password);
        }
        login.setProperty("ApplicationName", APPLICATION + "-fence");
    }

    /** @param confirm báo lỗi nếu máy này không còn là máy chính */
    void takeOver(Runnable confirm) {
        try (Connection sql = DriverManager.getConnection(url, login)) {
            long turn;
            do {
                turn = turn(sql);
                // Hỏi sau khi đọc lượt: máy chính mới hơn mà đã giành lượt thì lượt đã tăng, và câu lệnh bên dưới không
                // sửa được dòng nào.
                confirm.run();
            } while (!claim(sql, turn));
            cutOthers(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("Chưa giành được quyền ghi vào cơ sở dữ liệu SQL", e);
        }
        dropOwnConnections();
    }

    private static long turn(Connection sql) throws SQLException {
        try (Statement ask = sql.createStatement();
                ResultSet row = ask.executeQuery("select turn from cluster_leader")) {
            if (!row.next()) {
                throw new SQLException("Bảng cluster_leader phải có đúng một dòng");
            }
            return row.getLong(1);
        }
    }

    private boolean claim(Connection sql, long turn) throws SQLException {
        try (PreparedStatement claim =
                sql.prepareStatement("update cluster_leader set server = ?, turn = turn + 1 where turn = ?")) {
            claim.setString(1, id);
            claim.setLong(2, turn);
            return claim.executeUpdate() == 1;
        }
    }

    /** Cắt tất cả rồi mới chờ. Chờ từng cái một thì PostgreSQL mất ít nhất 0,1 giây cho mỗi kết nối. */
    private static void cutOthers(Connection sql) throws SQLException {
        OffsetDateTime now;
        try (Statement ask = sql.createStatement();
                ResultSet row = ask.executeQuery("select clock_timestamp()")) {
            row.next();
            now = row.getObject(1, OffsetDateTime.class);
        }
        count(sql, "select count(pg_terminate_backend(pid)) " + OLDER, now);
        long end = System.nanoTime() + CUT_WITHIN;
        while (count(sql, "select count(*) " + OLDER, now) > 0) {
            if (System.nanoTime() > end) {
                throw new SQLException("Còn kết nối của máy chính cũ chưa cắt được");
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(LOOK_MS));
        }
    }

    private static long count(Connection sql, String query, OffsetDateTime before) throws SQLException {
        try (PreparedStatement count = sql.prepareStatement(query)) {
            count.setString(1, APPLICATION);
            count.setObject(2, before);
            try (ResultSet row = count.executeQuery()) {
                row.next();
                return row.getLong(1);
            }
        }
    }

    /** Kết nối của chính máy này mở lúc chưa tới lượt nên chỉ đọc được, phải mở lại. */
    private void dropOwnConnections() {
        try {
            HikariPoolMXBean connections = pool.unwrap(HikariDataSource.class).getHikariPoolMXBean();
            if (connections != null) {
                connections.softEvictConnections();
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}

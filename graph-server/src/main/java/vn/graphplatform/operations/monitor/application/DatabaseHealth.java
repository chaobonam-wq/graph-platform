package vn.graphplatform.operations.monitor.application;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.springframework.stereotype.Component;

/** Cơ sở dữ liệu SQL có trả lời không, và nhanh hay chậm. */
@Component
class DatabaseHealth {
    private static final int PATIENCE_SECONDS = 2;

    private final DataSource database;

    DatabaseHealth(DataSource database) {
        this.database = database;
    }

    /** @param product tên và phiên bản, rỗng nếu không nối được */
    record Health(String product, boolean alive, long milliseconds) {}

    Health check() {
        long start = System.nanoTime();
        try (Connection connection = database.getConnection()) {
            boolean alive = connection.isValid(PATIENCE_SECONDS);
            DatabaseMetaData about = connection.getMetaData();
            return new Health(
                    about.getDatabaseProductName() + " " + about.getDatabaseProductVersion(), alive, since(start));
        } catch (SQLException e) {
            return new Health("", false, since(start));
        }
    }

    private static long since(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}

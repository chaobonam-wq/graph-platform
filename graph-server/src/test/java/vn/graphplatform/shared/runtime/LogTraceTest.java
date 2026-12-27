package vn.graphplatform.shared.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class LogTraceTest {
    @AfterEach
    void clean() {
        MDC.clear();
    }

    @Test
    @DisplayName("Xong một việc thì dấu trở về như trước, kể cả khi việc lồng trong việc")
    void restoresOuterMark() {
        try (LogTrace.Scope _ = LogTrace.start("task-1")) {
            try (LogTrace.Scope _ = LogTrace.start("import-2")) {
                assertThat(LogTrace.current()).isEqualTo("import-2");
            }
            assertThat(LogTrace.current()).isEqualTo("task-1");
        }
        assertThat(LogTrace.current()).isNull();
    }

    @Test
    @DisplayName("Sang luồng khác thì mang dấu theo, xong việc thì luồng đó không còn dấu")
    void followsWorkToAnotherThread() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Callable<String> work;
            try (LogTrace.Scope _ = LogTrace.start("yeu-cau-1")) {
                work = LogTrace.carry(LogTrace::current);
            }
            assertThat(pool.submit(work).get()).isEqualTo("yeu-cau-1");
            assertThat(pool.submit(LogTrace::current).get()).isNull();
        }
    }

    @Test
    @DisplayName("CHU-19: câu báo lỗi cho người dùng có mã để tìm trong nhật ký")
    void failureMessageNamesTheTrace() {
        assertThat(LogTrace.failureMessage()).isEqualTo("Máy chủ gặp lỗi, xem chi tiết trong nhật ký");
        try (LogTrace.Scope _ = LogTrace.start("a1b2c3d4")) {
            assertThat(LogTrace.failureMessage()).endsWith("với mã a1b2c3d4");
        }
    }
}

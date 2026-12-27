package vn.graphplatform.shared.runtime;

import java.util.Map;
import java.util.concurrent.Callable;
import org.slf4j.MDC;

/**
 * Dấu gắn vào mọi dòng nhật ký, để từ một dòng lần ra được cả chuỗi việc: nó thuộc yêu cầu HTTP nào hay tác vụ nào, và
 * của ai. Dấu đi theo luồng đang chạy (MDC của SLF4J), nên việc chuyển sang luồng khác phải mang nó theo bằng
 * {@link #carry}.
 */
public final class LogTrace {
    private static final String TRACE = "trace";
    private static final String USER = "user";

    /** Đóng lại thì dấu trở về như trước lúc mở. */
    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    private LogTrace() {}

    /** @param trace mã của yêu cầu, hoặc tên của việc chạy nền như {@code task-12} */
    public static Scope start(String trace) {
        return with(TRACE, trace);
    }

    /** Việc trong khoảng này là của người khác với bên ngoài. */
    public static Scope as(String username) {
        return with(USER, username);
    }

    private static Scope with(String key, String value) {
        Map<String, String> before = MDC.getCopyOfContextMap();
        MDC.put(key, value);
        return () -> restore(before);
    }

    private static void restore(Map<String, String> marks) {
        if (marks == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(marks);
        }
    }

    /** Mã của việc đang chạy, null nếu không thuộc việc nào. */
    public static String current() {
        return MDC.get(TRACE);
    }

    /** Câu báo cho người dùng khi gặp lỗi không lường trước. Chi tiết chỉ nằm trong nhật ký, tìm được bằng mã này. */
    public static String failureMessage() {
        String trace = current();
        return "Máy chủ gặp lỗi, xem chi tiết trong nhật ký" + (trace == null ? "" : " với mã " + trace);
    }

    private static Scope install(Map<String, String> marks) {
        Map<String, String> before = MDC.getCopyOfContextMap();
        restore(marks);
        return () -> restore(before);
    }

    /** Dùng cho luồng giúp việc không trả giá trị và không cần mang theo quyền đăng nhập. */
    public static Runnable carry(Runnable work) {
        Map<String, String> marks = MDC.getCopyOfContextMap();
        return () -> {
            try (Scope _ = install(marks)) {
                work.run();
            }
        };
    }

    /** Việc này chạy trên luồng khác nhưng nhật ký của nó vẫn mang dấu của luồng hiện tại. */
    public static <T> Callable<T> carry(Callable<T> work) {
        Map<String, String> marks = MDC.getCopyOfContextMap();
        return () -> {
            try (Scope _ = install(marks)) {
                return work.call();
            }
        };
    }
}

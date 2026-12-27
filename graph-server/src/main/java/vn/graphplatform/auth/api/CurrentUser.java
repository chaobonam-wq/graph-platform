package vn.graphplatform.auth.api;

import java.util.List;
import java.util.concurrent.Callable;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.concurrent.DelegatingSecurityContextCallable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.graphplatform.shared.runtime.LogTrace;

/**
 * Việc đang làm là của ai. Danh tính gắn với luồng đang chạy, nên việc chuyển sang luồng khác phải mang nó theo. Quên
 * thì báo lỗi, chứ không bao giờ thành có hết quyền.
 */
public final class CurrentUser {
    /** Tên ghi cho việc máy chủ tự làm. Không ai đặt được tên đăng nhập này. */
    public static final String SYSTEM = "system";

    /** Người được nhận ra bằng cách khác với đăng nhập: chủ của tác vụ, chủ của API token, hoặc chính máy chủ. */
    static final class Known extends AbstractAuthenticationToken {
        private final String name;
        private final boolean system;

        private Known(String name, boolean system) {
            super(List.of());
            this.name = name;
            this.system = system;
            setAuthenticated(true);
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public Object getPrincipal() {
            return name;
        }

        @Override
        public Object getCredentials() {
            return null;
        }
    }

    /** @param <E> lỗi phải khai báo mà việc này có thể ném ra, không có thì trình biên dịch tự hiểu */
    @FunctionalInterface
    public interface Work<T, E extends Exception> {
        T run() throws E;
    }

    private CurrentUser() {}

    public static String name() {
        return authentication().getName();
    }

    /** Việc này do máy chủ tự làm, không phải của người nào. */
    public static boolean isSystem() {
        return authentication() instanceof Known known && known.system;
    }

    /** Việc này đến từ người đã đăng nhập bằng mật khẩu, không phải từ API token. */
    public static boolean signedIn() {
        return !(authentication() instanceof Known);
    }

    public static Authentication known(String username) {
        return new Known(username, false);
    }

    /** Làm việc của chính máy chủ, với đủ mọi quyền. */
    public static <T, E extends Exception> T asSystem(Work<T, E> work) throws E {
        return with(new Known(SYSTEM, true), work);
    }

    /** Làm thay một người, với đúng quyền người đó đang có. */
    public static <T, E extends Exception> T as(String username, Work<T, E> work) throws E {
        return with(username.equals(SYSTEM) ? new Known(SYSTEM, true) : known(username), work);
    }

    /** Việc này chạy trên luồng khác nhưng vẫn là của người hiện tại. */
    public static <T> Callable<T> carry(Callable<T> work) {
        return LogTrace.carry(new DelegatingSecurityContextCallable<>(work, SecurityContextHolder.getContext()));
    }

    private static Authentication authentication() {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null) {
            throw new IllegalStateException("Không rõ việc này là của ai");
        }
        return user;
    }

    private static <T, E extends Exception> T with(Authentication who, Work<T, E> work) throws E {
        SecurityContext before = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(who);
        SecurityContextHolder.setContext(context);
        try (LogTrace.Scope _ = LogTrace.as(who.getName())) {
            return work.run();
        } finally {
            if (before.getAuthentication() == null) {
                SecurityContextHolder.clearContext();
            } else {
                SecurityContextHolder.setContext(before);
            }
        }
    }
}

package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.check;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.domain.Account;

/** Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết. */
@Component
public class SessionService {
    /** Tên ô nhớ trong phiên đăng nhập, giữ {@link Account#stamp} lúc đăng nhập. */
    public static final String STAMP = "stamp";

    public static final Duration SHORTEST = Duration.ofMinutes(15);
    public static final Duration LONGEST = Duration.ofHours(24);

    private final SecurityContextRepository contexts;

    SessionService(SecurityContextRepository contexts) {
        this.contexts = contexts;
    }

    public void open(Account account, HttpServletRequest request, HttpServletResponse response) {
        request.getSession().setAttribute(STAMP, account.stamp());
        // Đổi mã phiên, để mã phiên có từ trước khi đăng nhập không dùng được nữa.
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(account.username(), null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    public void close(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    /**
     * Mật khẩu vừa đổi: phiên này dùng tiếp được, còn những phiên khác của người đó hết hiệu lực vì vẫn mang dấu cũ.
     */
    public void keep(HttpSession session, Account account) {
        session.setAttribute(STAMP, account.stamp());
    }

    public void changeIdleTime(HttpSession session, int seconds) {
        check(
                seconds >= SHORTEST.toSeconds() && seconds <= LONGEST.toSeconds(),
                "Thời gian hết phiên phải từ 15 phút đến 24 giờ");
        session.setMaxInactiveInterval(seconds);
    }
}

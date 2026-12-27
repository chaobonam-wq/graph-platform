package vn.graphplatform.auth.security;

import static vn.graphplatform.shared.error.DomainException.unauthorized;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.AddressService;
import vn.graphplatform.auth.application.SessionService;
import vn.graphplatform.auth.application.TokenService;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.web.api.ErrorStatus;
import vn.graphplatform.web.api.RequestCache;

/**
 * Đứng trước mọi địa chỉ: chặn mạng lạ, nhận API token hoặc JWT gửi kèm yêu cầu, và bỏ phiên của tài khoản đã bị khóa,
 * bị xóa hoặc đổi mật khẩu.
 */
class AccessFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";

    interface Refusal {
        void answer(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
                throws IOException;
    }

    private final AddressService addresses;
    private final TokenService tokens;
    private final AccountService accounts;
    /** null nếu không dùng máy chủ danh tính bên ngoài */
    private final ExternalLogin outside;

    private final Refusal refusal;

    AccessFilter(
            AddressService addresses,
            TokenService tokens,
            AccountService accounts,
            ExternalLogin outside,
            Refusal refusal) {
        this.addresses = addresses;
        this.tokens = tokens;
        this.accounts = accounts;
        this.outside = outside;
        this.refusal = refusal;
    }

    /** Câu trả lời gửi dần thì khi xong, yêu cầu đi qua đây lần nữa. Lúc đó API token vẫn phải được nhận ra. */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        if (!addresses.allows(request.getRemoteAddr())) {
            refusal.answer(request, response, HttpStatus.FORBIDDEN, "Địa chỉ mạng của bạn không được phép truy cập");
            return;
        }
        RequestCache.start(request);
        try {
            String owner = owner(request.getHeader(HttpHeaders.AUTHORIZATION));
            if (owner == null) {
                dropOldSession(request);
            } else {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(CurrentUser.known(owner));
                SecurityContextHolder.setContext(context);
            }
        } catch (DomainException e) {
            refusal.answer(request, response, ErrorStatus.of(e.code()), e.getMessage());
            return;
        }
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        try (LogTrace.Scope _ = LogTrace.as(user == null ? "?" : user.getName())) {
            next.doFilter(request, response);
        }
    }

    /** Người mà yêu cầu này nói là của họ, null nếu không gửi kèm gì. */
    private String owner(String header) {
        if (header == null) {
            return null;
        }
        if (!header.startsWith(BEARER)) {
            return null;
        }
        String token = header.substring(BEARER.length()).strip();
        if (outside != null && !TokenService.isOurs(token)) {
            return outside.owner(token);
        }
        return tokens.owner(token).orElseThrow(() -> unauthorized("API token không đúng hoặc đã hết hạn"));
    }

    private void dropOldSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null || accounts.stillValid(user.getName(), session.getAttribute(SessionService.STAMP))) {
            return;
        }
        session.invalidate();
        SecurityContextHolder.clearContext();
    }
}

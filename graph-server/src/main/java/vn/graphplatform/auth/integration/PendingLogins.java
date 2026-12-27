package vn.graphplatform.auth.integration;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Những lần đăng nhập đang dở: trình duyệt đã sang máy chủ danh tính và chưa quay về. Không cất trong phiên được, vì
 * cookie phiên là SameSite=Strict nên trình duyệt không gửi kèm khi quay về từ trang khác. Vì vậy dùng một cookie
 * riêng, chỉ để biết người quay về đúng là người đã đi.
 */
@Component
class PendingLogins implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    private static final String COOKIE = "GRAPH_OIDC";
    private static final String LINK = PendingLogins.class.getName();
    private static final Duration PATIENCE = Duration.ofMinutes(10);
    private static final int MOST = 10_000;

    private record Pending(OAuth2AuthorizationRequest request, String browser, String link, long since) {}

    /** Khóa là mã {@code state}, một chuỗi ngẫu nhiên mà máy chủ danh tính gửi trả nguyên vẹn. */
    private final Map<String, Pending> pending = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Pending> eldest) {
            return size() > MOST;
        }
    };

    @Override
    public synchronized OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        Pending found = pending.get(String.valueOf(request.getParameter("state")));
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        boolean same = found != null && cookie != null && found.browser.equals(cookie.getValue());
        return same && System.nanoTime() - found.since < PATIENCE.toNanos() ? found.request : null;
    }

    @Override
    public void saveAuthorizationRequest(
            OAuth2AuthorizationRequest wanted, HttpServletRequest request, HttpServletResponse response) {
        // Mở hai thẻ cùng lúc thì dùng chung một cookie, để thẻ nào về trước cũng được.
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        String browser = cookie == null || cookie.getValue().length() != 36
                ? UUID.randomUUID().toString()
                : cookie.getValue();
        String link = Boolean.parseBoolean(request.getParameter("link")) ? signedIn() : null;
        synchronized (this) {
            pending.put(wanted.getState(), new Pending(wanted, browser, link, System.nanoTime()));
        }
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                ResponseCookie.from(COOKIE, browser)
                        .path(CompanyLogin.ROOT)
                        .httpOnly(true)
                        .sameSite("Lax")
                        .secure(request.isSecure())
                        .maxAge(PATIENCE)
                        .build()
                        .toString());
    }

    /** Người đang có phiên đăng nhập, để nối tài khoản công ty vào đúng tài khoản của họ. */
    private static String signedIn() {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        return user instanceof UsernamePasswordAuthenticationToken ? user.getName() : "";
    }

    @Override
    public synchronized OAuth2AuthorizationRequest removeAuthorizationRequest(
            HttpServletRequest request, HttpServletResponse response) {
        OAuth2AuthorizationRequest found = loadAuthorizationRequest(request);
        if (found != null) {
            request.setAttribute(LINK, pending.remove(found.getState()).link);
        }
        return found;
    }

    /** Lần này là để nối vào tài khoản nào: null là đăng nhập bình thường, rỗng là muốn nối mà phiên đã hết. */
    static String link(HttpServletRequest request) {
        return (String) request.getAttribute(LINK);
    }
}

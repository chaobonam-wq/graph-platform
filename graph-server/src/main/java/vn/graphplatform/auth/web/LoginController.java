package vn.graphplatform.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.LoginService;
import vn.graphplatform.auth.application.SessionService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Vào, ra, và phiên đăng nhập đang dùng. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth")
class LoginController {
    private final LoginService logins;
    private final SessionService sessions;
    private final AccountService accounts;

    LoginController(LoginService logins, SessionService sessions, AccountService accounts) {
        this.logins = logins;
        this.sessions = sessions;
        this.accounts = accounts;
    }

    record Login(
            @NotBlank(message = "Chưa nhập tên đăng nhập") String userName,
            @NotBlank(message = "Chưa nhập mật khẩu") String userPassword) {}

    @Audit("Đăng nhập")
    @Allow.Anyone
    @PostMapping("/login")
    Object login(@Valid @RequestBody Login login, HttpServletRequest request, HttpServletResponse response) {
        // Nhật ký cần biết ai đang thử, kể cả khi không vào được.
        request.setAttribute(Audit.WHO, login.userName());
        return AccountViews.own(logins.login(login.userName(), login.userPassword(), request, response));
    }

    @Allow.Anyone
    @GetMapping("/logout")
    void logout(HttpServletRequest request) {
        sessions.close(request);
    }

    @Allow.Anyone
    @GetMapping("/status")
    Object status(Authentication user) {
        return user == null
                ? Map.of("logged_in", false)
                : Map.of("logged_in", true, "level", LoginService.role(accounts.find(user.getName())));
    }

    /** Giao diện dựa vào đây để biết hiện những màn hình nào. */
    @Allow.User
    @GetMapping("/context")
    LoginService.Context context() {
        return logins.context(CurrentUser.name());
    }

    /** @param activityScope mã nhận ra phiên này mà không lộ mã phiên thật */
    record SessionView(int idleTimeoutSeconds, long minIdleSeconds, long maxIdleSeconds, String activityScope) {
        static SessionView of(HttpSession session) {
            return new SessionView(
                    session.getMaxInactiveInterval(),
                    SessionService.SHORTEST.toSeconds(),
                    SessionService.LONGEST.toSeconds(),
                    Integer.toHexString((session.getId() + session.getCreationTime()).hashCode()));
        }
    }

    @Allow.SignedIn
    @GetMapping("/session")
    SessionView session(HttpSession session) {
        return SessionView.of(session);
    }

    record SessionChange(int idleTimeoutSeconds) {}

    @Audit("Đổi thời gian hết phiên")
    @Allow.SignedIn
    @PutMapping("/session")
    SessionView changeSession(@RequestBody SessionChange change, HttpSession session) {
        sessions.changeIdleTime(session, change.idleTimeoutSeconds());
        return SessionView.of(session);
    }
}

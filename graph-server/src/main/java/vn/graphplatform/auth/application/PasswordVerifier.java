package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.unauthorized;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.domain.Account;

/** Kiểm tra tên và mật khẩu người dùng nhập ở màn hình đăng nhập. */
@Component
public class PasswordVerifier {
    private final AuthenticationManager authentication;
    private final AccountService accounts;
    private final LoginGuard guard;

    PasswordVerifier(AuthenticationManager authentication, AccountService accounts, LoginGuard guard) {
        this.authentication = authentication;
        this.accounts = accounts;
        this.guard = guard;
    }

    public Account check(String username, String password) {
        guard.enter(username);
        String known;
        try {
            known = authentication
                    .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password))
                    .getName();
        } catch (AuthenticationException e) {
            // Sai tên hay sai mật khẩu đều báo như nhau, để người ngoài không dò được tên nào có thật.
            throw unauthorized("Tên đăng nhập hoặc mật khẩu không đúng");
        }
        guard.succeeded(username);
        Account account = accounts.find(known);
        if (account.disabled()) {
            throw forbidden("Tài khoản này đang bị khóa, hãy hỏi quản trị hệ thống");
        }
        return account;
    }
}

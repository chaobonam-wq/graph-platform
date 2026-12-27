package vn.graphplatform.auth.application;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import vn.graphplatform.auth.domain.Account;

/** Đăng nhập bằng tên và mật khẩu, và cho biết người đã đăng nhập được dùng những gì. */
@Service
public class LoginService {
    /**
     * Những gì giao diện cần để quyết định hiện màn hình nào.
     *
     * @param capabilities các màn hình được mở
     * @param actions được làm gì với từng loại đối tượng
     */
    public record Context(
            String userName,
            String role,
            String mode,
            List<String> capabilities,
            Map<String, List<String>> actions,
            Scopes scopes) {}

    /**
     * @param adminGraphspaces những không gian người này quản trị
     * @param writeGraphspaces những không gian người này ghi được vào ít nhất một đồ thị
     */
    public record Scopes(boolean allGraphspaces, Set<String> adminGraphspaces, Set<String> writeGraphspaces) {}

    private final PasswordVerifier passwords;
    private final SessionService sessions;
    private final AccountService accounts;
    private final PermissionEvaluator permissions;

    LoginService(
            PasswordVerifier passwords,
            SessionService sessions,
            AccountService accounts,
            PermissionEvaluator permissions) {
        this.passwords = passwords;
        this.sessions = sessions;
        this.accounts = accounts;
        this.permissions = permissions;
    }

    public Account login(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        Account account = passwords.check(username, password);
        sessions.open(account, request, response);
        return account;
    }

    public static String role(Account account) {
        return account.superAdmin() ? "SUPERADMIN" : "USER";
    }

    public Context context(String username) {
        Account account = accounts.find(username);
        boolean all = account.superAdmin();
        Set<String> adminSpaces = permissions.adminSpaces();
        Set<String> writable = permissions.writableSpaces();
        List<String> screens = new ArrayList<>(List.of("graphspaces_read"));
        if (all || !writable.isEmpty()) {
            screens.add("data_import");
        }
        if (all) {
            screens.addAll(List.of("accounts_manage", "operations_read", "model_settings_manage"));
        }
        if (all || !adminSpaces.isEmpty()) {
            screens.addAll(List.of("graphspace_members_manage", "backups_manage"));
        }
        return new Context(
                account.username(),
                role(account),
                "AUTH",
                screens,
                Map.of(
                        "account",
                        List.of("update", "change_password"),
                        "graphspaces",
                        all ? List.of("create", "update", "delete") : List.of()),
                new Scopes(all, adminSpaces, writable));
    }
}

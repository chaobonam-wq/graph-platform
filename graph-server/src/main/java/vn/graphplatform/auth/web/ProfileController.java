package vn.graphplatform.auth.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.SessionService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/**
 * Mỗi người xem và sửa hồ sơ của chính mình. Nằm ở đây chứ không ở {@code account} vì đổi mật khẩu thì phải lo cả phiên
 * đang mở.
 */
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/users")
class ProfileController {
    private final AccountService accounts;
    private final SessionService sessions;

    ProfileController(AccountService accounts, SessionService sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @Allow.User
    @GetMapping("/getpersonal")
    Object mine() {
        return AccountViews.own(accounts.find(CurrentUser.name()));
    }

    record ProfileForm(String nickname, String description) {}

    @Audit("Sửa hồ sơ của mình")
    @Allow.SignedIn
    @PutMapping("/personal")
    Object change(@RequestBody ProfileForm form) {
        return AccountViews.own(accounts.updateProfile(CurrentUser.name(), form.nickname(), form.description()));
    }

    record PasswordChange(String oldpwd, String newpwd) {}

    @Audit("Đổi mật khẩu của mình")
    @Allow.SignedIn
    @PostMapping("/updatepwd")
    void changePassword(@RequestBody PasswordChange change, HttpSession session) {
        sessions.keep(session, accounts.changePassword(CurrentUser.name(), change.oldpwd(), change.newpwd()));
    }
}

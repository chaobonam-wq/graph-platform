package vn.graphplatform.auth.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.TokenService;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.ApiToken;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** API token của chính người đang đăng nhập. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/tokens")
class TokenController {
    private final TokenService tokens;
    private final AccountService accounts;

    TokenController(TokenService tokens, AccountService accounts) {
        this.tokens = tokens;
        this.accounts = accounts;
    }

    record TokenForm(String name, Integer days) {}

    @Allow.SignedIn
    @GetMapping
    Object list() {
        return tokens.list(me()).stream().map(TokenController::view).toList();
    }

    @Audit("Tạo API token")
    @Allow.SignedIn
    @PostMapping
    Object create(@RequestBody TokenForm form) {
        about(form.name());
        TokenService.Created created = tokens.create(me(), form.name(), form.days());
        Map<String, Object> view = view(created.token());
        view.put("secret", created.secret());
        return view;
    }

    @Audit("Xóa API token")
    @Allow.SignedIn
    @DeleteMapping("/{id}")
    void delete(@PathVariable long id) {
        about(tokens.find(me(), id).name());
        tokens.delete(me(), id);
    }

    private Account me() {
        return accounts.find(CurrentUser.name());
    }

    private static Map<String, Object> view(ApiToken token) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", token.id());
        view.put("name", token.name());
        view.put("created_at", token.createdAt());
        view.put("expires_at", token.expiresAt());
        view.put("last_used", token.lastUsed());
        return view;
    }
}

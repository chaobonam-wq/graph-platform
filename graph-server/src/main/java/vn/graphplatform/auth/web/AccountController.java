package vn.graphplatform.auth.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.SpaceRoleService;
import vn.graphplatform.auth.api.SpaceRoleService.Place;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Quản trị hệ thống quản lý các tài khoản. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth")
class AccountController {
    private final AccountService accounts;
    private final SpaceRoleService spaces;

    AccountController(AccountService accounts, SpaceRoleService spaces) {
        this.accounts = accounts;
        this.spaces = spaces;
    }

    @Allow.SuperAdmin
    @GetMapping("/users")
    Object page(@RequestParam(required = false) String query, Paging paging) {
        Page<Account> page = Page.cut(accounts.list(query), paging);
        Map<Long, List<Place>> places =
                spaces.of(page.records().stream().map(Account::id).toList());
        return page.map(account -> AccountViews.managed(account, places.getOrDefault(account.id(), List.of())));
    }

    @Audit("Tạo tài khoản")
    @Allow.SuperAdmin
    @PostMapping("/users")
    Object create(@RequestBody AccountService.Form form) {
        about(form.username());
        return view(accounts.create(List.of(form)).getFirst());
    }

    @Audit("Tạo nhiều tài khoản")
    @Allow.SuperAdmin
    @PostMapping("/users/batch")
    Object createMany(@RequestBody List<AccountService.Form> forms) {
        return Map.of("created", accounts.create(forms).size());
    }

    @Audit("Sửa tài khoản")
    @Allow.SuperAdmin
    @PutMapping("/users/{username}")
    Object update(@PathVariable String username, @RequestBody AccountService.Form form) {
        return view(accounts.update(username, form));
    }

    @Audit("Xóa tài khoản")
    @Allow.SuperAdmin
    @DeleteMapping("/users/{username}")
    void delete(@PathVariable String username) {
        accounts.delete(username);
    }

    private Object view(Account account) {
        return AccountViews.managed(account, spaces.of(List.of(account.id())).getOrDefault(account.id(), List.of()));
    }
}

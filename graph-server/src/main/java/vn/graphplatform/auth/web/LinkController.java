package vn.graphplatform.auth.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.application.IdentityLinker;
import vn.graphplatform.auth.application.OidcSettings;
import vn.graphplatform.auth.domain.Identity;
import vn.graphplatform.auth.integration.CompanyLogin;
import vn.graphplatform.web.api.Audit;

/**
 * Tài khoản của mình đã nối với tài khoản công ty nào chưa. Nối thì mở địa chỉ {@code start/company?link=true} trên
 * trình duyệt.
 */
@RestController
@RequestMapping(CompanyLogin.ROOT + "/link")
class LinkController {
    private final IdentityLinker identityLinker;
    private final OidcSettings settings;

    LinkController(IdentityLinker identityLinker, OidcSettings settings) {
        this.identityLinker = identityLinker;
        this.settings = settings;
    }

    @Allow.SignedIn
    @GetMapping
    Object link() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("available", settings.enabled());
        view.put(
                "linked_at",
                identityLinker.of(CurrentUser.name()).map(Identity::createdAt).orElse(null));
        return view;
    }

    @Audit("Bỏ nối tài khoản công ty")
    @Allow.SignedIn
    @DeleteMapping
    void unlink() {
        identityLinker.unlink(CurrentUser.name());
    }
}

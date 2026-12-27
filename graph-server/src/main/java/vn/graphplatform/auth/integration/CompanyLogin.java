package vn.graphplatform.auth.integration;

import static vn.graphplatform.shared.error.DomainException.unauthorized;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.SupplierClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.application.IdentityLinker;
import vn.graphplatform.auth.application.OidcSettings;
import vn.graphplatform.auth.application.SessionService;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.auth.domain.ExternalUser;
import vn.graphplatform.auth.domain.LoginRefusedException;
import vn.graphplatform.auth.event.ExternalSignIn;
import vn.graphplatform.auth.security.ExternalLogin;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.ErrorStatus;

/**
 * Đăng nhập nhờ máy chủ danh tính của công ty, theo luồng Authorization Code có PKCE của OpenID Connect. Spring
 * Security lo phần giao thức; ở đây chỉ đổi người đã được xác nhận thành một tài khoản, rồi mở phiên y như khi đăng
 * nhập bằng mật khẩu. Vì vậy quyền, khóa tài khoản và nhật ký chỉ có một kiểu. Mã truy cập mà máy chủ danh tính cấp thì
 * không giữ lại.
 */
@Component
@ConditionalOnBooleanProperty("graph.oidc.enabled")
public class CompanyLogin implements ExternalLogin {
    public static final String ROOT = ApiPaths.ROOT + "/auth/oidc";
    private static final Logger LOG = LoggerFactory.getLogger(CompanyLogin.class);
    private static final String ID = "company";

    private final OidcSettings settings;
    private final IdentityLinker identityLinker;
    private final PendingLogins pending;
    private final SessionService sessions;
    private final ApplicationEventPublisher events;
    /**
     * Địa chỉ và khóa của máy chủ danh tính chỉ được đọc khi cần tới, nên nó đang tắt thì máy chủ này vẫn khởi động
     * được.
     */
    private final JwtDecoder tokens = new SupplierJwtDecoder(this::decoder);

    CompanyLogin(
            OidcSettings settings,
            IdentityLinker identityLinker,
            PendingLogins pending,
            SessionService sessions,
            ApplicationEventPublisher events) {
        this.settings = settings;
        this.identityLinker = identityLinker;
        this.pending = pending;
        this.sessions = sessions;
        this.events = events;
    }

    @Override
    public void addTo(HttpSecurity http) throws Exception {
        http.oauth2Login(login -> login.loginPage("/login")
                .clientRegistrationRepository(new SupplierClientRegistrationRepository(
                        () -> new InMemoryClientRegistrationRepository(registration())))
                .authorizedClientRepository(new KeepNothing())
                .authorizationEndpoint(
                        leaving -> leaving.baseUri(ROOT + "/start").authorizationRequestRepository(pending))
                .redirectionEndpoint(coming -> coming.baseUri(ROOT + "/callback/*"))
                .successHandler(this::succeeded)
                .failureHandler(this::failed)
                .withObjectPostProcessor(new ObjectPostProcessor<OAuth2LoginAuthenticationFilter>() {
                    @Override
                    public <F extends OAuth2LoginAuthenticationFilter> F postProcess(F filter) {
                        // Bộ lọc này chỉ xác nhận người. Để nó tự mở phiên thì phiên đang có của người muốn nối tài
                        // khoản bị thay mất.
                        filter.setSecurityContextRepository(new NullSecurityContextRepository());
                        return filter;
                    }
                })
                .withObjectPostProcessor(new ObjectPostProcessor<OAuth2AuthorizationRequestRedirectFilter>() {
                    @Override
                    public <F extends OAuth2AuthorizationRequestRedirectFilter> F postProcess(F filter) {
                        filter.setAuthenticationFailureHandler(CompanyLogin.this::failed);
                        return filter;
                    }
                }));
    }

    private ClientRegistration registration() {
        String home = settings.publicUrl().isBlank()
                ? "{baseUrl}"
                : settings.publicUrl().replaceAll("/+$", "");
        return ClientRegistrations.fromOidcIssuerLocation(settings.issuer())
                .registrationId(ID)
                .clientId(settings.clientId())
                .clientSecret(settings.clientSecret())
                .scope("openid", "profile", "email")
                .redirectUri(home + ROOT + "/callback/" + ID)
                .clientSettings(ClientRegistration.ClientSettings.builder()
                        .requireProofKey(true)
                        .build())
                .build();
    }

    private void succeeded(HttpServletRequest request, HttpServletResponse response, Authentication user)
            throws IOException {
        OidcUser person = (OidcUser) user.getPrincipal();
        ExternalUser who = new ExternalUser(settings.issuer(), person.getSubject(), person.getClaims());
        String link = PendingLogins.link(request);
        try {
            if (link == null) {
                Account account = identityLinker.account(who);
                sessions.open(account, request, response);
                done(account.username(), "Đăng nhập bằng tài khoản công ty", request, HttpStatus.OK);
                response.sendRedirect("/login?company=ok");
            } else if (link.isEmpty()) {
                response.sendRedirect("/login?company=session_expired");
            } else {
                identityLinker.link(link, who);
                done(link, "Nối tài khoản công ty", request, HttpStatus.OK);
                response.sendRedirect("/profile?company=linked");
            }
        } catch (LoginRefusedException e) {
            String name = link == null || link.isEmpty() ? who.text(settings.usernameClaim()) : link;
            done(
                    name,
                    link == null ? "Đăng nhập bằng tài khoản công ty" : "Nối tài khoản công ty",
                    request,
                    ErrorStatus.of(e.code()));
            response.sendRedirect((link == null ? "/login" : "/profile") + "?company="
                    + e.reason.name().toLowerCase(Locale.ROOT));
        }
    }

    private void failed(HttpServletRequest request, HttpServletResponse response, AuthenticationException error)
            throws IOException {
        LOG.warn("Đăng nhập bằng tài khoản công ty không thành: {}", error.getMessage(), error.getCause());
        done("", "Đăng nhập bằng tài khoản công ty", request, HttpStatus.UNAUTHORIZED);
        response.sendRedirect("/login?company=failed");
    }

    private void done(String username, String what, HttpServletRequest request, HttpStatus status) {
        events.publishEvent(new ExternalSignIn(username, request.getRemoteAddr(), what, status.value()));
    }

    @Override
    public String owner(String jwt) {
        Jwt token;
        try {
            token = tokens.decode(jwt);
        } catch (BadJwtException e) {
            throw unauthorized("JWT không đúng, đã hết hạn hoặc không phải cấp cho máy chủ này");
        } catch (JwtException | JwtDecoderInitializationException e) {
            LOG.warn("Không hỏi được khóa của máy chủ danh tính {}", settings.issuer(), e);
            throw unreachable("Máy chủ danh tính không trả lời nên chưa kiểm tra được JWT, hãy thử lại sau");
        }
        return identityLinker
                .account(new ExternalUser(settings.issuer(), token.getSubject(), token.getClaims()))
                .username();
    }

    private JwtDecoder decoder() {
        NimbusJwtDecoder decoder = JwtDecoders.fromOidcIssuerLocation(settings.issuer());
        JwtTypeValidator type = new JwtTypeValidator("JWT", "at+jwt");
        type.setAllowEmpty(true);
        // Cùng một máy chủ danh tính cấp JWT cho nhiều ứng dụng, nên phải xem JWT này có phải cấp cho mình không.
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(
                new JwtIssuerValidator(settings.issuer()),
                type,
                new JwtClaimValidator<List<String>>(
                        "aud", names -> names != null && names.contains(settings.audience())),
                new JwtClaimValidator<String>("sub", subject -> subject != null && !subject.isBlank()))));
        return decoder;
    }

    /** Chỉ cần biết người này là ai, không gọi gì thay họ, nên mã truy cập nhận được thì bỏ đi. */
    private static final class KeepNothing implements OAuth2AuthorizedClientRepository {
        @Override
        public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
                String registration, Authentication user, HttpServletRequest request) {
            return null;
        }

        @Override
        public void saveAuthorizedClient(
                OAuth2AuthorizedClient client,
                Authentication user,
                HttpServletRequest request,
                HttpServletResponse response) {}

        @Override
        public void removeAuthorizedClient(
                String registration, Authentication user, HttpServletRequest request, HttpServletResponse response) {}
    }
}

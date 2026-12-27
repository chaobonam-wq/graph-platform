package vn.graphplatform.auth.application;

import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google…
 *
 * @param issuer địa chỉ của máy chủ danh tính. Các địa chỉ và khóa khác được tự đọc từ đó
 * @param publicUrl địa chỉ mà trình duyệt dùng để vào máy chủ này. Để trống thì lấy theo yêu cầu gửi tới
 * @param audience JWT phải ghi là cấp cho tên này. Để trống là {@code clientId}
 * @param usernameClaim trường chứa tên đăng nhập
 * @param createAccounts người chưa có tài khoản ở đây thì tự mở cho họ một tài khoản, chưa có quyền gì
 * @param emailDomains chỉ tự mở cho người có email đã xác minh thuộc các tên miền này. Để trống là mọi người
 */
@ConfigurationProperties("graph.oidc")
public record OidcSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("") String issuer,
        @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret,
        @DefaultValue("") String publicUrl,
        @DefaultValue("") String audience,
        @DefaultValue("preferred_username") String usernameClaim,
        @DefaultValue("false") boolean createAccounts,
        @DefaultValue List<String> emailDomains) {
    /** Những nơi ai cũng tự mở tài khoản được, nên không coi được là người của công ty. */
    private static final List<String> PUBLIC =
            List.of("accounts.google.com", "login.live.com", "appleid.apple.com", "gitlab.com");

    public OidcSettings {
        if (audience.isBlank()) {
            audience = clientId;
        }
        if (enabled) {
            if (issuer.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
                throw new IllegalArgumentException(
                        "Bật graph.oidc.enabled thì phải có đủ graph.oidc.issuer, graph.oidc.client-id "
                                + "và graph.oidc.client-secret");
            }
            if (createAccounts
                    && emailDomains.isEmpty()
                    && PUBLIC.contains(URI.create(issuer).getHost())) {
                throw new IllegalArgumentException("Ai cũng có tài khoản ở " + issuer
                        + ", nên phải đặt graph.oidc.email-domains trước khi cho tự mở tài khoản");
            }
        }
    }
}

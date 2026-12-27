package vn.graphplatform.auth.domain;

import java.util.Map;

/** Một người mà máy chủ danh tính đã xác nhận, cùng những gì nó nói về họ. */
public record ExternalUser(String issuer, String subject, Map<String, Object> claims) {
    public String text(String claim) {
        return claims.get(claim) instanceof String text ? text.strip() : "";
    }

    /** Tên miền của email, rỗng nếu email chưa được xác minh. */
    public String domain() {
        boolean verified = "true".equals(String.valueOf(claims.get("email_verified")));
        String email = text("email");
        return verified ? email.substring(email.lastIndexOf('@') + 1) : "";
    }
}

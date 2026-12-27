package vn.graphplatform.auth.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;

/** Cách đăng nhập nhờ một máy chủ danh tính bên ngoài. Không cấu hình thì không có. */
public interface ExternalLogin {
    /** Thêm đường đi sang máy chủ danh tính và đường quay về. */
    void addTo(HttpSecurity http) throws Exception;

    /** Tên tài khoản của người giữ JWT này. Báo lỗi nếu JWT không dùng được. */
    String owner(String jwt);
}

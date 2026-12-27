package vn.graphplatform.auth.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param password bản băm, không bao giờ là mật khẩu thật
 * @param disabled đang bị khóa: không đăng nhập được, phiên và token đang có cũng ngừng tác dụng
 * @param stamp đổi mỗi lần đổi mật khẩu, để phiên đăng nhập bằng mật khẩu cũ không dùng được nữa
 */
@Table
public record Account(
        @Id Long id,
        String username,
        String password,
        String nickname,
        String description,
        boolean superAdmin,
        boolean disabled,
        String stamp,
        LocalDateTime createdAt) {
    public Account withPassword(String hash) {
        return new Account(
                id,
                username,
                hash,
                nickname,
                description,
                superAdmin,
                disabled,
                UUID.randomUUID().toString(),
                createdAt);
    }

    public Account with(String nickname, String description, boolean superAdmin, boolean disabled) {
        return new Account(id, username, password, nickname, description, superAdmin, disabled, stamp, createdAt);
    }
}

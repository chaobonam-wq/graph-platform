package vn.graphplatform.auth.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Chìa khóa để chương trình khác gọi API thay một người, với đúng quyền của người đó.
 *
 * @param hash bản băm; chuỗi thật chỉ hiện một lần lúc tạo
 * @param expiresAt null là không hết hạn
 */
@Table
public record ApiToken(
        @Id Long id,
        long accountId,
        String name,
        String hash,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        LocalDateTime lastUsed) {}

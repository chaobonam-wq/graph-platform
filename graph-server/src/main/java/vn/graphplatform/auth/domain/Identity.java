package vn.graphplatform.auth.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Tài khoản này là của người nào ở máy chủ danh tính. Nhận ra bằng số hiệu, vì tên và email của họ đổi được. */
@Table("account_identity")
public record Identity(@Id Long id, long accountId, String issuer, String subject, LocalDateTime createdAt) {}

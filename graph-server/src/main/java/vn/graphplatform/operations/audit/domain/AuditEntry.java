package vn.graphplatform.operations.audit.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một dòng nhật ký: ai, lúc nào, làm gì, được hay không. Không có nội dung dữ liệu.
 *
 * @param target tên thứ bị đụng tới nếu có, ví dụ tên tài khoản hay tên loại đỉnh
 * @param status mã trả lời, từ 400 trở lên là không được
 * @param duration mili giây
 */
@Table("audit_log")
public record AuditEntry(
        @Id Long id,
        LocalDateTime createdAt,
        String username,
        String address,
        String action,
        String space,
        String graph,
        String target,
        int status,
        long duration) {}

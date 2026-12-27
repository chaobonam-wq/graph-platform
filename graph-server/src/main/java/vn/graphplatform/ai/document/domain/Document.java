package vn.graphplatform.ai.document.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một tài liệu của đồ thị. Chỉ giữ chữ, không giữ file gốc.
 *
 * @param chunks số đoạn
 * @param version tăng mỗi khi các đoạn thay đổi
 * @param problem vì sao chưa tính được vector, null nếu không có gì
 */
@Table
public record Document(
        @Id Long id,
        long graphId,
        String name,
        long size,
        int chunks,
        long version,
        String problem,
        String creator,
        LocalDateTime createdAt) {}

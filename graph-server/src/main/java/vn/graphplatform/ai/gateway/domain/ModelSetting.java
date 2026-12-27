package vn.graphplatform.ai.gateway.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Mô hình dùng cho một việc.
 *
 * @param secret khóa dịch vụ đã mã hóa, null là dịch vụ không cần khóa
 * @param enabled chưa bật thì không có gì được gửi ra ngoài
 * @param shareData cho gửi cả nội dung của tài liệu, của đỉnh và cạnh; không thì chỉ gửi câu hỏi và schema
 */
@Table
public record ModelSetting(
        @Id Long id,
        ModelPurpose purpose,
        Provider provider,
        String baseUrl,
        String model,
        String secret,
        boolean enabled,
        boolean shareData,
        String updatedBy,
        LocalDateTime updatedAt) {}

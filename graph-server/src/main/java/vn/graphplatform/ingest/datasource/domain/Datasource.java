package vn.graphplatform.ingest.datasource.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import vn.graphplatform.ingest.connector.Source;

/**
 * Một nguồn dữ liệu đã khai báo, dùng chung trong một không gian.
 *
 * @param config cấu hình dạng JSON, không có mật khẩu
 * @param secret mật khẩu đã mã hóa, hoặc null
 */
@Table
public record Datasource(
        @Id Long id,
        String space,
        String name,
        Source.Type type,
        String config,
        String secret,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}

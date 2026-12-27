package vn.graphplatform.operations.backup.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Lịch sao lưu của một đồ thị.
 *
 * @param keep giữ lại bao nhiêu bản mới nhất do lịch tạo
 */
@Table
public record BackupPlan(@Id Long id, long graphId, String cron, int keep, LocalDateTime nextAt) {}

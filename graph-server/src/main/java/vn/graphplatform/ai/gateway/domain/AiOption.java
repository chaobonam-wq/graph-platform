package vn.graphplatform.ai.gateway.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Một lựa chọn quản trị viên đã đổi so với mặc định. */
@Table
public record AiOption(@Id Long id, String name, String content, String updatedBy, LocalDateTime updatedAt) {}

package vn.graphplatform.auth.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param address một địa chỉ IP, hoặc cả một mạng, ví dụ 10.1.0.0/16 */
@Table
public record AllowedAddress(@Id Long id, String address, String note, LocalDateTime createdAt) {}

package vn.graphplatform.query.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import vn.graphplatform.query.model.Language;

/** Câu hay dùng mà một người lưu lại cho một đồ thị. */
@Table
public record SavedQuery(
        @Id Long id,
        @JsonIgnore long graphId,
        @JsonIgnore String username,
        @JsonProperty("type") Language language,
        String name,
        String content,
        @JsonProperty("create_time") LocalDateTime createdAt) {}

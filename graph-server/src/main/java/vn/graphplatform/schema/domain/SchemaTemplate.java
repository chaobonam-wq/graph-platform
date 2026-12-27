package vn.graphplatform.schema.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Câu lệnh schema được lưu lại để dùng cho nhiều đồ thị trong cùng không gian. */
@Table
public record SchemaTemplate(
        @Id @JsonIgnore Long id,
        String space,
        String name,
        @JsonProperty("schema") String script,
        String creator,
        @JsonProperty("create_time") LocalDateTime createdAt,
        @JsonProperty("update_time") LocalDateTime updatedAt) {}

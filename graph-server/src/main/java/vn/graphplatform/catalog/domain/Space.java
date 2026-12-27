package vn.graphplatform.catalog.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Nhóm nhiều đồ thị. */
@Table
public record Space(
        @Id Long id, String name, String nickname, String description, int maxGraphs, LocalDateTime createdAt) {
    public static final String DEFAULT = "DEFAULT";
}

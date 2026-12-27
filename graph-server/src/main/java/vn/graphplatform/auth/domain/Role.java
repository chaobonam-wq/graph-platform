package vn.graphplatform.auth.domain;

import java.util.Set;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;
import vn.graphplatform.auth.model.Grant;

/**
 * Vai trò trong một không gian: một nhóm quyền đặt tên sẵn để giao cho nhiều người.
 */
@Table
public record Role(
        @Id Long id,
        String space,
        String name,
        String description,
        @MappedCollection(idColumn = "role_id") Set<Grant> grants) {}

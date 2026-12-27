package vn.graphplatform.catalog.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param content giá trị, dạng JSON */
@Table
public record GraphVariable(@Id Long id, long graphId, String name, String content) {}

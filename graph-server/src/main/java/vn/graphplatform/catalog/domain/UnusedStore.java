package vn.graphplatform.catalog.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Kho không còn đồ thị nào dùng, chờ xóa thư mục. */
@Table
public record UnusedStore(@Id Long id, String store) {}

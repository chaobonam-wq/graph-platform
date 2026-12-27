package vn.graphplatform.schema.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một khai báo như nó nằm trong SQL.
 *
 * @param code số hiệu ghi xuống RocksDB
 * @param definition cả khai báo, dạng JSON
 */
@Table("schema_element")
public record SchemaRow(@Id Long id, long graphId, Kind kind, long code, String name, String definition) {
    /** Cùng khai báo này, cho đồ thị khác. */
    public SchemaRow of(long graph) {
        return new SchemaRow(null, graph, kind, code, name, definition);
    }

    /** Cùng khai báo này, ghi đè lên dòng SQL đang có. */
    public SchemaRow withId(Long rowId) {
        return new SchemaRow(rowId, graphId, kind, code, name, definition);
    }

    /** Dòng này khai báo cái gì. */
    public enum Kind {
        PROPERTY,
        VERTEX,
        EDGE
    }
}

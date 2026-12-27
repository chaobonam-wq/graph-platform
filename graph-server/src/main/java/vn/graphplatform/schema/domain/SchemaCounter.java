package vn.graphplatform.schema.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Số hiệu đã cấp tới đâu trong một đồ thị. */
@Table
public record SchemaCounter(@Id Long graphId, long property, long vertexLabel, long edgeLabel, long indexLabel) {
    public SchemaCounter of(long graph) {
        return new SchemaCounter(graph, property, vertexLabel, edgeLabel, indexLabel);
    }

    public SchemaCounter usedProperty(long id) {
        return new SchemaCounter(graphId, Math.max(property, id), vertexLabel, edgeLabel, indexLabel);
    }

    public SchemaCounter usedVertexLabel(long id) {
        return new SchemaCounter(graphId, property, Math.max(vertexLabel, id), edgeLabel, indexLabel);
    }

    public SchemaCounter usedEdgeLabel(long id) {
        return new SchemaCounter(graphId, property, vertexLabel, Math.max(edgeLabel, id), indexLabel);
    }

    public SchemaCounter usedIndexLabel(long id) {
        return new SchemaCounter(graphId, property, vertexLabel, edgeLabel, Math.max(indexLabel, id));
    }
}

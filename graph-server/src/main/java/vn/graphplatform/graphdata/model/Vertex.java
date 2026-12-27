package vn.graphplatform.graphdata.model;

import java.util.Map;

/** @param id String, Long hoặc UUID, tùy cách đặt ID của loại đỉnh */
public record Vertex(Object id, String label, Map<String, Object> properties) implements Element {}

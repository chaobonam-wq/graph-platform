package vn.graphplatform.graphdata.model;

import java.util.Map;

/** Cạnh đi từ {@code id.source()} tới {@code id.target()}. */
public record Edge(EdgeId id, String label, String sourceLabel, String targetLabel, Map<String, Object> properties)
        implements Element {
    public Object source() {
        return id.source();
    }

    public Object target() {
        return id.target();
    }

    /** Đỉnh ở đầu bên kia. Cạnh nối một đỉnh với chính nó thì đầu bên kia cũng là đỉnh đó. */
    public Object other(Object vertex) {
        return id.source().equals(vertex) ? id.target() : id.source();
    }
}

package vn.graphplatform.algorithm.oltp.engine;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.graphdata.model.Edge;

/** Một đường đi: đỉnh xuất phát và các cạnh theo thứ tự đi qua. */
public record TraversedPath(Object start, List<Edge> edges) {
    /** Mọi đỉnh trên đường, theo thứ tự đi qua. */
    public List<Object> vertices() {
        List<Object> vertices = new ArrayList<>(edges.size() + 1);
        vertices.add(start);
        for (Edge edge : edges) {
            vertices.add(edge.other(vertices.getLast()));
        }
        return vertices;
    }

    public Object end() {
        return vertices().getLast();
    }
}

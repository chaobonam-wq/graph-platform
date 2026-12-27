package vn.graphplatform.graphdata.model;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import vn.graphplatform.schema.model.Values;

/** Dạng JSON của đỉnh và cạnh mà giao diện vẽ được. */
public final class GraphJson {
    private GraphJson() {}

    public static Map<String, Object> of(Collection<Vertex> vertices, Collection<Edge> edges) {
        return Map.of(
                "vertices",
                vertices.stream().map(GraphJson::of).toList(),
                "edges",
                edges.stream().map(GraphJson::of).toList());
    }

    public static Map<String, Object> of(Vertex vertex) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", Values.show(vertex.id()));
        view.put("label", vertex.label());
        view.put("properties", properties(vertex));
        return view;
    }

    public static Map<String, Object> of(Edge edge) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", edge.id().toString());
        view.put("label", edge.label());
        view.put("source", Values.show(edge.source()));
        view.put("target", Values.show(edge.target()));
        view.put("source_label", edge.sourceLabel());
        view.put("target_label", edge.targetLabel());
        view.put("properties", properties(edge));
        return view;
    }

    private static Map<String, Object> properties(Element element) {
        Map<String, Object> shown = new LinkedHashMap<>();
        element.properties().forEach((name, value) -> shown.put(name, Values.show(value)));
        return shown;
    }
}

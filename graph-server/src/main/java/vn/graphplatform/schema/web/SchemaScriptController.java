package vn.graphplatform.schema.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphDetail;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.application.SchemaService;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Schema dưới dạng câu lệnh và dưới dạng hình. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema")
class SchemaScriptController implements GraphDetail {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    SchemaScriptController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    @Allow.GraphReader
    @GetMapping("/groovy")
    Object script(@PathVariable String space, @PathVariable String graph) {
        return Map.of("schema", schemas.script(graphs.get(space, graph)));
    }

    @Allow.GraphReader
    @GetMapping(value = "/groovy/export", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    String export(@PathVariable String space, @PathVariable String graph) {
        return schemas.script(graphs.get(space, graph));
    }

    @Audit("Chạy câu lệnh schema")
    @Allow.GraphKeeper
    @PostMapping("/groovy")
    void run(@PathVariable String space, @PathVariable String graph, @RequestBody Map<String, String> form) {
        schemas.run(graphs.get(space, graph), form.get("schema-groovy"));
    }

    @Allow.GraphReader
    @GetMapping("/graphview")
    Object picture(@PathVariable String space, @PathVariable String graph) {
        return picture(schemas.seen(graphs.get(space, graph)));
    }

    @Override
    public void describe(Graph graph, Map<String, Object> detail) {
        detail.put("schemaview", picture(schemas.seen(graph)));
    }

    private static Map<String, Object> picture(Schema schema) {
        return Map.of(
                "vertices",
                schema.vertexLabels().stream()
                        .map(SchemaScriptController::picture)
                        .toList(),
                "edges",
                schema.edgeLabels().stream()
                        .filter(label -> label.sourceLabel() != null)
                        .map(SchemaScriptController::picture)
                        .toList());
    }

    private static Map<String, Object> picture(Label label) {
        Map<String, Object> picture = new LinkedHashMap<>();
        switch (label) {
            case VertexLabel vertex -> {
                picture.put("id", vertex.name());
                picture.put("primary_keys", vertex.primaryKeys());
            }
            case EdgeLabel edge -> {
                picture.put("id", String.join("-", List.of(edge.sourceLabel(), edge.name(), edge.targetLabel())));
                picture.put("source", edge.sourceLabel());
                picture.put("target", edge.targetLabel());
                picture.put("sort_keys", edge.sortKeys());
            }
        }
        picture.put("label", label.name());
        picture.put(
                "properties",
                label.properties().stream()
                        .collect(
                                Collectors.toMap(Property::name, Property::dataType, (a, b) -> a, LinkedHashMap::new)));
        picture.put("~style", label.style());
        return picture;
    }
}

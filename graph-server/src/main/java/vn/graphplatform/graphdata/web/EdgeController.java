package vn.graphplatform.graphdata.web;

import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.graphdata.application.EdgeService;
import vn.graphplatform.graphdata.application.EdgeService.AddedEdge;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Xem, thêm, sửa, xóa từng cạnh. ID luôn nằm ngoài đường dẫn, vì nó chứa được cả dấu gạch chéo. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class EdgeController {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final EdgeService edges;

    EdgeController(GraphCatalog graphs, SchemaCatalog schemas, EdgeService edges) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.edges = edges;
    }

    @Allow.GraphReader
    @GetMapping("/edge")
    Object edge(@PathVariable String space, @PathVariable String graph, @RequestParam String id) {
        return GraphJson.of(edges.findEdge(graphs.get(space, graph), id));
    }

    @Audit("Thêm cạnh")
    @Allow.GraphReader
    @PostMapping("/edge")
    Object add(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeRequest form) {
        AddedEdge added =
                edges.addEdge(graphs.get(space, graph), form.label(), form.source(), form.target(), form.properties());
        return GraphJson.of(added.ends(), List.of(added.edge()));
    }

    @Audit("Sửa cạnh")
    @Allow.GraphReader
    @PutMapping("/edge")
    Object update(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeRequest form) {
        Edge changed = edges.updateEdge(graphs.get(space, graph), form.id(), form.properties());
        return GraphJson.of(List.of(), List.of(changed));
    }

    @Audit("Xóa cạnh")
    @Allow.GraphReader
    @DeleteMapping("/edge")
    void remove(@PathVariable String space, @PathVariable String graph, @RequestParam String id) {
        edges.removeEdge(graphs.get(space, graph), id);
    }

    @Allow.GraphReader
    @GetMapping("/edgelabel/{label}")
    LabelFieldsResponse fields(@PathVariable String space, @PathVariable String graph, @PathVariable String label) {
        return LabelFieldsResponse.of(schemas.seen(graphs.get(space, graph)).edgeLabel(label));
    }
}

package vn.graphplatform.graphdata.web;

import static vn.graphplatform.shared.error.DomainException.check;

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
import vn.graphplatform.graphdata.application.VertexService;
import vn.graphplatform.graphdata.application.VertexService.ComputedValues;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Xem, thêm, sửa, xóa từng đỉnh. ID luôn nằm ngoài đường dẫn, vì nó chứa được cả dấu gạch chéo. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class VertexController {
    private static final int AT_ONCE = 1000;

    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final VertexService vertices;

    VertexController(GraphCatalog graphs, SchemaCatalog schemas, VertexService vertices) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.vertices = vertices;
    }

    @Allow.GraphReader
    @GetMapping("/vertex")
    Object vertex(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String label,
            @RequestParam String id) {
        return GraphJson.of(vertices.findVertex(graphs.get(space, graph), label, id));
    }

    @Audit("Thêm đỉnh")
    @Allow.GraphReader
    @PostMapping("/vertex")
    Object add(@PathVariable String space, @PathVariable String graph, @RequestBody VertexRequest form) {
        Vertex added = vertices.addVertex(graphs.get(space, graph), form.label(), form.id(), form.properties());
        return GraphJson.of(List.of(added), List.of());
    }

    @Audit("Sửa đỉnh")
    @Allow.GraphReader
    @PutMapping("/vertex")
    Object update(@PathVariable String space, @PathVariable String graph, @RequestBody VertexRequest form) {
        Vertex changed = vertices.updateVertex(graphs.get(space, graph), form.label(), form.id(), form.properties());
        return GraphJson.of(List.of(changed), List.of());
    }

    /**
     * Để chương trình tính toán ở ngoài ghi kết quả lên những đỉnh có sẵn, vào các thuộc tính OLAP. Một lần gửi được
     * hết hoặc không được gì.
     */
    @Audit("Ghi kết quả tính toán")
    @Allow.GraphReader
    @PutMapping("/vertices/olap")
    void writeOlap(@PathVariable String space, @PathVariable String graph, @RequestBody List<VertexRequest> rows) {
        check(!rows.isEmpty() && rows.size() <= AT_ONCE, "Mỗi lần ghi từ 1 tới %d đỉnh", AT_ONCE);
        List<ComputedValues> values = rows.stream()
                .map(row -> new ComputedValues(row.label(), row.id(), row.properties()))
                .toList();
        vertices.writeComputedValues(graphs.get(space, graph), values);
    }

    @Audit("Xóa đỉnh")
    @Allow.GraphReader
    @DeleteMapping("/vertex")
    void remove(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String label,
            @RequestParam String id) {
        vertices.removeVertex(graphs.get(space, graph), label, id);
    }

    @Allow.GraphReader
    @GetMapping("/vertexlabel/{label}")
    LabelFieldsResponse fields(@PathVariable String space, @PathVariable String graph, @PathVariable String label) {
        return LabelFieldsResponse.of(schemas.seen(graphs.get(space, graph)).vertexLabel(label));
    }
}

package vn.graphplatform.schema.web;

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
import vn.graphplatform.schema.application.SchemaService;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Khai báo loại cạnh của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/edgelabels")
class EdgeLabelController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    EdgeLabelController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    /** @param type chỉ lấy loại thường, loại cha hoặc loại con; để trống là lấy hết */
    @Allow.GraphReader
    @GetMapping
    Object edgeLabels(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String query,
            @RequestParam(name = "edgelabel_type", required = false) EdgeLabel.Type type,
            Paging paging) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        List<EdgeLabel> found = schema.edgeLabels().stream()
                .filter(label -> type == null || label.edgelabelType() == type)
                .toList();
        return Page.cut(Names.search(found, query, EdgeLabel::name), paging)
                .map(label -> SchemaViews.edgeLabel(schema, label));
    }

    @Allow.GraphReader
    @GetMapping("/{name}")
    Object edgeLabel(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        return SchemaViews.edgeLabel(schema, schema.edgeLabel(name));
    }

    @Audit("Thêm loại cạnh")
    @Allow.GraphKeeper
    @PostMapping
    void addEdgeLabel(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeForm form) {
        schemas.addEdgeLabel(graphs.get(space, graph).id(), form);
    }

    @Audit("Sửa loại cạnh")
    @Allow.GraphKeeper
    @PutMapping("/{name}")
    void changeEdgeLabel(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String name,
            @RequestBody ChangeForm form) {
        schemas.changeEdgeLabel(graphs.get(space, graph).id(), name, form);
    }

    @Audit("Xóa loại cạnh")
    @Allow.GraphKeeper
    @DeleteMapping
    void removeEdgeLabels(@PathVariable String space, @PathVariable String graph, @RequestParam List<String> names) {
        schemas.removeEdgeLabels(graphs.get(space, graph).id(), names);
    }
}

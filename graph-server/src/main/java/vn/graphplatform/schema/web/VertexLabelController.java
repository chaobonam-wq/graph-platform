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
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Khai báo loại đỉnh của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/vertexlabels")
class VertexLabelController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    VertexLabelController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    @Allow.GraphReader
    @GetMapping
    Object vertexLabels(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String query,
            Paging paging) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        return Page.cut(Names.search(schema.vertexLabels(), query, VertexLabel::name), paging)
                .map(SchemaViews::withoutDeletedIndexes);
    }

    @Allow.GraphReader
    @GetMapping("/{name}")
    Object vertexLabel(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        return SchemaViews.withoutDeletedIndexes(schema.vertexLabel(name));
    }

    /** Tên các loại cạnh nối được vào loại đỉnh này. */
    @Allow.GraphReader
    @GetMapping("/{name}/link")
    Object linkedEdgeLabels(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        return schema.edgeLabels().stream()
                .filter(edge -> name.equals(edge.sourceLabel()) || name.equals(edge.targetLabel()))
                .map(EdgeLabel::name)
                .toList();
    }

    @Audit("Thêm loại đỉnh")
    @Allow.GraphKeeper
    @PostMapping
    void addVertexLabel(@PathVariable String space, @PathVariable String graph, @RequestBody VertexForm form) {
        schemas.addVertexLabel(graphs.get(space, graph).id(), form);
    }

    @Audit("Sửa loại đỉnh")
    @Allow.GraphKeeper
    @PutMapping("/{name}")
    void changeVertexLabel(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String name,
            @RequestBody ChangeForm form) {
        schemas.changeVertexLabel(graphs.get(space, graph).id(), name, form);
    }

    @Audit("")
    @Allow.GraphKeeper
    @PostMapping("/check_using")
    Object checkVertexLabels(@PathVariable String space, @PathVariable String graph, @RequestBody NamesRequest form) {
        return schemas.usedVertexLabels(graphs.get(space, graph), form.names());
    }

    @Audit("Xóa loại đỉnh")
    @Allow.GraphKeeper
    @DeleteMapping
    void removeVertexLabels(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam List<String> names,
            @RequestParam(name = "skip_using", defaultValue = "false") boolean skipUsed) {
        schemas.removeVertexLabels(graphs.get(space, graph).id(), names, skipUsed);
    }
}

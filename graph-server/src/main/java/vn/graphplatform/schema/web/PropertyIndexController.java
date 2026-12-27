package vn.graphplatform.schema.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.schema.application.SchemaService;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.web.SchemaViews.IndexView;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Xem và dựng lại chỉ mục. Thêm, bỏ chỉ mục thì làm lúc sửa loại đỉnh, loại cạnh. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/propertyindexes")
class PropertyIndexController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    PropertyIndexController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    @Allow.GraphReader
    @GetMapping
    Object indexes(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(name = "is_vertex_label") boolean ofVertices,
            @RequestParam(required = false) String query,
            Paging paging) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        List<IndexView> found = SchemaViews.indexes(schema, ofVertices);
        return Page.cut(Names.search(found, query, IndexView::searchedText), paging);
    }

    @Audit("Dựng lại chỉ mục")
    @Allow.GraphKeeper
    @PostMapping("/{name}/rebuild")
    void rebuildIndex(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        schemas.rebuildIndex(graphs.get(space, graph).id(), name);
    }
}

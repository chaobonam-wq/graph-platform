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
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Khai báo thuộc tính của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/propertykeys")
class PropertyKeyController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    PropertyKeyController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    @Allow.GraphReader
    @GetMapping
    Object propertyKeys(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String query,
            Paging paging) {
        Schema schema = schemas.seen(graphs.get(space, graph));
        return Page.cut(Names.search(schema.properties(), query, PropertyKey::name), paging);
    }

    @Audit("Thêm thuộc tính")
    @Allow.GraphKeeper
    @PostMapping
    void addPropertyKey(@PathVariable String space, @PathVariable String graph, @RequestBody PropertyForm form) {
        schemas.addPropertyKey(graphs.get(space, graph).id(), form);
    }

    @Audit("Sửa thuộc tính")
    @Allow.GraphKeeper
    @PutMapping("/{name}")
    void changePropertyKey(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String name,
            @RequestBody ChangePropertyForm form) {
        schemas.changePropertyKey(graphs.get(space, graph).id(), name, form);
    }

    @Audit("Xóa trắng thuộc tính")
    @Allow.GraphKeeper
    @DeleteMapping("/{name}/values")
    void clearPropertyKey(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        schemas.clearPropertyKey(graphs.get(space, graph).id(), name);
    }

    @Audit("")
    @Allow.GraphKeeper
    @PostMapping("/check_using")
    Object checkPropertyKeys(@PathVariable String space, @PathVariable String graph, @RequestBody NamesRequest form) {
        return schemas.usedPropertyKeys(graphs.get(space, graph), form.names());
    }

    @Audit("Xóa thuộc tính")
    @Allow.GraphKeeper
    @DeleteMapping
    void removePropertyKeys(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam List<String> names,
            @RequestParam(name = "skip_using", defaultValue = "false") boolean skipUsed) {
        schemas.removePropertyKeys(graphs.get(space, graph).id(), names, skipUsed);
    }
}

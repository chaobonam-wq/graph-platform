package vn.graphplatform.catalog.web;

import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.application.GraphService;
import vn.graphplatform.catalog.application.GraphVariableService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
@RequestMapping(ApiPaths.GRAPH + "/variables")
class GraphVariableController {
    private final GraphService graphs;
    private final GraphVariableService variables;

    GraphVariableController(GraphService graphs, GraphVariableService variables) {
        this.graphs = graphs;
        this.variables = variables;
    }

    /** @param data chữ, số, đúng/sai, danh sách hoặc đối tượng JSON */
    record VariableForm(Object data) {}

    @Allow.GraphReader
    @GetMapping
    Object all(@PathVariable String space, @PathVariable String graph) {
        return variables.all(graphs.get(space, graph));
    }

    @Allow.GraphReader
    @GetMapping("/{name}")
    Object get(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        return Map.of(name, variables.get(graphs.get(space, graph), name));
    }

    @Audit("Đặt biến của đồ thị")
    @Allow.GraphKeeper
    @PutMapping("/{name}")
    Object put(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String name,
            @RequestBody VariableForm form) {
        variables.put(graphs.get(space, graph), name, form.data());
        return get(space, graph, name);
    }

    @Audit("Xóa biến của đồ thị")
    @Allow.GraphKeeper
    @DeleteMapping("/{name}")
    void delete(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
        variables.delete(graphs.get(space, graph), name);
    }
}

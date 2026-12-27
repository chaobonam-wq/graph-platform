package vn.graphplatform.query.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.Comparator;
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
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.application.SavedQueryService;
import vn.graphplatform.query.domain.SavedQuery;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Các câu hay dùng. Mỗi người chỉ thấy câu của mình. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/gremlin-collections")
class SavedQueryController {
    private final GraphCatalog graphs;
    private final SavedQueryService saved;

    SavedQueryController(GraphCatalog graphs, SavedQueryService saved) {
        this.graphs = graphs;
        this.saved = saved;
    }

    record SavedForm(String name, String content, Language type) {}

    /** Mới nhất đứng trước, trừ khi yêu cầu xếp khác. */
    @Allow.GraphReader
    @GetMapping
    Object page(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam Language type,
            @RequestParam(required = false) String content,
            @RequestParam(name = "time_order", required = false) String byTime,
            @RequestParam(name = "name_order", required = false) String byName,
            Paging paging) {
        List<SavedQuery> found = Names.search(
                saved.mine(graphs.get(space, graph), type), content, query -> query.name() + "\n" + query.content());
        if (byName != null) {
            found = sorted(found, Comparator.comparing(SavedQuery::name, String.CASE_INSENSITIVE_ORDER), byName);
        } else if (byTime != null) {
            found = sorted(found, Comparator.comparing(SavedQuery::id), byTime);
        }
        return Page.cut(found, paging);
    }

    @Audit("Lưu câu hay dùng")
    @Allow.GraphReader
    @PostMapping
    Object create(@PathVariable String space, @PathVariable String graph, @RequestBody SavedForm form) {
        about(form.name());
        return saved.create(graphs.get(space, graph), form.name(), form.content(), form.type());
    }

    @Audit("Sửa câu đã lưu")
    @Allow.GraphReader
    @PutMapping("/{id}")
    Object update(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable long id,
            @RequestBody SavedForm form) {
        about(form.name());
        return saved.update(graphs.get(space, graph), id, form.name(), form.content());
    }

    @Audit("Xóa câu đã lưu")
    @Allow.GraphReader
    @DeleteMapping("/{id}")
    void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph found = graphs.get(space, graph);
        about(saved.get(found, id).name());
        saved.delete(found, id);
    }

    private static List<SavedQuery> sorted(List<SavedQuery> queries, Comparator<SavedQuery> order, String direction) {
        return queries.stream()
                .sorted(direction.equals("asc") ? order : order.reversed())
                .toList();
    }
}

package vn.graphplatform.query.web;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.application.QueryService;
import vn.graphplatform.query.application.QueryService.Entry;
import vn.graphplatform.query.domain.QueryHistory;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Chạy câu Gremlin và Cypher, xem lại những câu đã chạy. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class QueryController {
    private final GraphCatalog graphs;
    private final QueryService queries;

    QueryController(GraphCatalog graphs, QueryService queries) {
        this.graphs = graphs;
        this.queries = queries;
    }

    /**
     * @param parameters giá trị của các tham số trong câu, có thể không gửi
     * @param readOnly câu do AI viết: có ghi thì bị từ chối
     */
    record QueryForm(String content, Map<String, Object> parameters, boolean readOnly) {
        Query query(Language language) {
            return new Query(language, content, parameters);
        }
    }

    @Audit(value = "Chạy Gremlin", often = true)
    @Allow.GraphRunner
    @PostMapping("/gremlin-query")
    Object gremlin(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
        return run(graphs.get(space, graph), form, Language.GREMLIN);
    }

    @Audit(value = "Chạy Cypher", often = true)
    @Allow.GraphRunner
    @PostMapping("/cypher")
    Object cypher(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
        return run(graphs.get(space, graph), form, Language.CYPHER);
    }

    /** Câu này sẽ được chạy qua những bước nào. Chỉ ước lượng, không chạy câu và không ghi vào lịch sử. */
    @Audit(value = "Xem cách chạy câu Cypher", often = true)
    @Allow.GraphRunner
    @PostMapping("/cypher/explain")
    Object explain(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
        return queries.explain(graphs.get(space, graph), form.query(Language.CYPHER));
    }

    private Object run(Graph graph, QueryForm form, Language language) {
        return form.readOnly() ? queries.read(graph, form.query(language)) : queries.run(graph, form.query(language));
    }

    @Audit("Chạy Gremlin ở nền")
    @Allow.GraphRunner
    @PostMapping("/gremlin-query/async-task")
    Object gremlinTask(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
        return Map.of(
                "task_id",
                queries.submit(graphs.get(space, graph), form.query(Language.GREMLIN))
                        .id());
    }

    @Audit("Chạy Cypher ở nền")
    @Allow.GraphRunner
    @PostMapping("/cypher/async-task")
    Object cypherTask(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
        return Map.of(
                "task_id",
                queries.submit(graphs.get(space, graph), form.query(Language.CYPHER))
                        .id());
    }

    /** @param type 1 là thuật toán, 6 là Gremlin, 7 là Cypher: số hiệu mà giao diện quy định sẵn */
    @Allow.GraphReader
    @GetMapping("/execute-histories")
    Object history(@PathVariable String space, @PathVariable String graph, @RequestParam int type, Paging paging) {
        Language language = switch (type) {
            case 1 -> Language.ALGORITHM;
            case 6 -> Language.GREMLIN;
            case 7 -> Language.CYPHER;
            default -> throw bad("Không có loại lịch sử %d", type);
        };
        return queries.history(graphs.get(space, graph), language, paging).map(QueryController::view);
    }

    private static Map<String, Object> view(Entry entry) {
        QueryHistory history = entry.history();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", history.id());
        view.put("type", history.language() + (history.taskId() == null ? "" : "_ASYNC"));
        view.put("content", history.content());
        view.put("status", entry.status());
        view.put("duration", entry.unfinished() ? null : history.duration());
        view.put("failure_reason", history.error());
        view.put("task_id", history.taskId());
        view.put("create_time", history.createdAt());
        return view;
    }
}

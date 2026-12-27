package vn.graphplatform.query.web;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.query.application.ExploreService;
import vn.graphplatform.query.application.ExploreService.VertexPage;
import vn.graphplatform.query.domain.Surroundings;
import vn.graphplatform.query.domain.VertexExpansion;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ExploreController {
    private static final int MAX_PAGE = 100;
    private static final int MAX_EDGES_PER_LABEL = 1000;

    private final GraphCatalog graphs;
    private final ExploreService explorer;

    ExploreController(GraphCatalog graphs, ExploreService explorer) {
        this.graphs = graphs;
        this.explorer = explorer;
    }

    /**
     * @param next chỗ để xem tiếp, null là hết
     * @param complete false nếu đồ thị quá lớn nên có thể còn đỉnh khớp mà chưa dò tới
     */
    record SearchResponse(List<Map<String, Object>> vertices, String next, boolean complete) {
        static SearchResponse of(VertexPage page) {
            List<Map<String, Object>> shown =
                    page.vertices().stream().map(GraphJson::of).toList();
            return new SearchResponse(shown, page.next(), page.complete());
        }
    }

    record EdgeCondition(String key, String operator, Object value) {
        Condition toCondition() {
            check(key != null && operator != null, "Điều kiện chưa đủ thuộc tính và cách so sánh");
            try {
                return new Condition(key, Operator.valueOf(operator.toUpperCase(Locale.ROOT)), value);
            } catch (IllegalArgumentException e) {
                throw bad("Không có cách so sánh '%s'", operator);
            }
        }
    }

    /**
     * @param edgeLabel loại cạnh muốn đi theo, bỏ trống là mọi loại
     * @param direction bỏ trống là cả hai chiều
     * @param conditions điều kiện về thuộc tính của cạnh
     */
    record ExpandRequest(
            Object vertexId,
            String vertexLabel,
            String edgeLabel,
            Direction direction,
            List<EdgeCondition> conditions) {
        VertexExpansion toExpansion() {
            List<String> labels = edgeLabel == null ? List.of() : List.of(edgeLabel);
            Direction chosen = direction == null ? Direction.BOTH : direction;
            return new VertexExpansion(vertexLabel, vertexId, labels, chosen, toConditions());
        }

        private List<Condition> toConditions() {
            if (conditions == null) {
                return List.of();
            }
            return conditions.stream().map(EdgeCondition::toCondition).toList();
        }
    }

    /**
     * Ô tìm kiếm cho người không biết ngôn ngữ truy vấn. Chưa gõ gì thì lật từng trang đỉnh.
     *
     * @param text tên hoặc bất kỳ chữ nào trong thuộc tính, không cần dấu, từ cuối có thể gõ dở
     * @param after {@code next} của trang trước, chỉ dùng khi chưa gõ gì
     */
    @Allow.GraphReader
    @GetMapping("/search")
    SearchResponse search(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(defaultValue = "") String text,
            @RequestParam(required = false) String label,
            @RequestParam(required = false) String after,
            @RequestParam(defaultValue = "30") int size) {
        check(size >= 1 && size <= MAX_PAGE, "Mỗi lần xem được từ 1 đến %d đỉnh", MAX_PAGE);
        return SearchResponse.of(explorer.searchVertices(graphs.get(space, graph), text, label, after, size));
    }

    /** Hình ban đầu khi mở một đồ thị. */
    @Allow.GraphReader
    @GetMapping("/preview")
    Object preview(@PathVariable String space, @PathVariable String graph) {
        return explorer.previewGraph(graphs.get(space, graph));
    }

    /**
     * Mọi điều đồ thị biết về một đỉnh, để đọc chứ không để vẽ.
     *
     * @param edgeLabel chỉ xem loại quan hệ này, để xem hết một loại có nhiều cạnh
     * @param size mỗi loại quan hệ lấy tối đa ngần này cạnh
     */
    @Allow.GraphReader
    @GetMapping("/surroundings")
    Surroundings surroundings(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String id,
            @RequestParam String label,
            @RequestParam(name = "edge_label", required = false) String edgeLabel,
            @RequestParam(defaultValue = "30") int size) {
        check(
                size >= 1 && size <= MAX_EDGES_PER_LABEL,
                "Mỗi loại quan hệ xem được từ 1 đến %d cạnh",
                MAX_EDGES_PER_LABEL);
        return explorer.describeSurroundings(graphs.get(space, graph), label, id, edgeLabel, size);
    }

    /** Các cạnh gắn với một đỉnh và những đỉnh ở đầu kia. Tên đường dẫn là do giao diện đang gọi như vậy. */
    @Audit("")
    @Allow.GraphReader
    @PutMapping("/gremlin-query")
    Object expand(@PathVariable String space, @PathVariable String graph, @RequestBody ExpandRequest form) {
        return explorer.expandVertex(graphs.get(space, graph), form.toExpansion());
    }
}

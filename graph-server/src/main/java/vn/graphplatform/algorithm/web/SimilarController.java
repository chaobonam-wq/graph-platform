package vn.graphplatform.algorithm.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.algorithm.application.SimilarService;
import vn.graphplatform.algorithm.similar.SimilarResult;
import vn.graphplatform.algorithm.similar.SimilarityAspect;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.web.api.ApiPaths;

@RestController
@RequestMapping(ApiPaths.GRAPH + "/algorithms/similar")
class SimilarController {
    private final GraphCatalog graphs;
    private final SimilarService similar;

    SimilarController(GraphCatalog graphs, SimilarService similar) {
        this.graphs = graphs;
        this.similar = similar;
    }

    /**
     * Những đỉnh giống một đỉnh cho trước. Phải chạy thuật toán {@code fastrp} trước, một lần cho cả đồ thị.
     *
     * @param by các mặt cần so: RELATIONS, ACTIVITY, TRAITS. Bỏ trống là hai mặt đầu
     */
    @Allow.GraphReader
    @GetMapping
    SimilarResult find(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String vertex,
            @RequestParam(defaultValue = "") List<SimilarityAspect> by,
            @RequestParam(defaultValue = "10") int limit) {
        return similar.find(graphs.get(space, graph), vertex, by, limit);
    }
}

package vn.graphplatform.graphdata.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.application.GraphStatistics;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Số đỉnh, số cạnh và dung lượng của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class StatisticsController {
    private final GraphCatalog graphs;
    private final GraphStatistics statistics;

    StatisticsController(GraphCatalog graphs, GraphStatistics statistics) {
        this.graphs = graphs;
        this.statistics = statistics;
    }

    @Allow.GraphReader
    @GetMapping("/gremlin-query")
    TotalsResponse totals(@PathVariable String space, @PathVariable String graph) {
        return TotalsResponse.of(statistics.count(graphs.get(space, graph)));
    }

    @Allow.GraphReader
    @GetMapping("/statistics")
    StatisticsResponse statistics(@PathVariable String space, @PathVariable String graph) {
        Graph current = graphs.get(space, graph);
        return StatisticsResponse.of(statistics.count(current), statistics.storage(current));
    }

    /** Số luôn được đếm lúc hỏi nên làm mới cũng chỉ là hỏi lại. */
    @Audit("")
    @Allow.GraphReader
    @PostMapping("/statistics")
    StatisticsResponse refresh(@PathVariable String space, @PathVariable String graph) {
        return statistics(space, graph);
    }
}

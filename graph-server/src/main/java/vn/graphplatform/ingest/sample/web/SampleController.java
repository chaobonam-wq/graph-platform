package vn.graphplatform.ingest.sample.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.ingest.sample.application.SampleService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
class SampleController {
    private final SampleService samples;
    private final GraphCatalog graphs;

    SampleController(SampleService samples, GraphCatalog graphs) {
        this.samples = samples;
        this.graphs = graphs;
    }

    @Audit("Nạp dữ liệu mẫu")
    @Allow.GraphKeeper
    @PostMapping(ApiPaths.GRAPH + "/sample")
    Object load(@PathVariable String space, @PathVariable String graph, @RequestParam String dataset) {
        return samples.load(graphs.get(space, graph), dataset);
    }
}

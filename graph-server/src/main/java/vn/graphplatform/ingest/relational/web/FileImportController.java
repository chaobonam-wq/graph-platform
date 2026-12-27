package vn.graphplatform.ingest.relational.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.job.application.ImportRunService;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.relational.application.FileImportService;
import vn.graphplatform.ingest.relational.application.FileImportService.Form;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Dựng đồ thị từ một bộ file đã tải lên. Dạng của phương án và câu trả lời giống {@link DatabaseImportController}. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/imports/files")
class FileImportController {
    private final FileImportService builder;
    private final ImportRunService runs;
    private final GraphCatalog graphs;

    FileImportController(FileImportService builder, ImportRunService runs, GraphCatalog graphs) {
        this.builder = builder;
        this.runs = runs;
        this.graphs = graphs;
    }

    /** Đề xuất, chưa đụng gì tới đồ thị. */
    @Audit("")
    @Allow.GraphKeeper
    @PostMapping("/plan")
    Object propose(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        return builder.propose(graphs.get(space, graph), form);
    }

    @Audit("Dựng đồ thị từ bộ file")
    @Allow.GraphKeeper
    @PostMapping
    Object build(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        Graph found = graphs.get(space, graph);
        about(form.name());
        List<ImportJob> jobs = builder.build(found, form);
        runs.startAll(found, jobs);
        return StartedImports.of(jobs);
    }
}

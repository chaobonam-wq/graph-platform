package vn.graphplatform.ingest.job.web;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.web.api.AuditTarget.about;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.job.application.ImportRunService;
import vn.graphplatform.ingest.job.application.ImportService;
import vn.graphplatform.ingest.job.application.ImportService.Form;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.load.ErrorFile;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.web.CsvDownload;
import vn.graphplatform.ingest.web.SourceRowView;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Các việc nhập của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ImportController {
    private static final int ERRORS_SHOWN = 100;

    private final ImportService imports;
    private final ImportRunService runs;
    private final DatasourceService datasources;
    private final GraphCatalog graphs;

    ImportController(ImportService imports, ImportRunService runs, DatasourceService datasources, GraphCatalog graphs) {
        this.imports = imports;
        this.runs = runs;
        this.datasources = datasources;
        this.graphs = graphs;
    }

    record RunForm(boolean resume) {}

    @Allow.GraphWriter
    @GetMapping("/imports")
    Object page(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String query,
            Paging paging) {
        Graph found = graphs.get(space, graph);
        Map<Long, ImportRun> latest = runs.latest(found);
        Map<Long, Datasource> sources =
                datasources.list(space).stream().collect(Collectors.toMap(Datasource::id, Function.identity()));
        return Page.cut(Names.search(imports.list(found), query, ImportJob::name), paging)
                .map(job -> view(found, job, sources.get(job.datasourceId()), latest.get(job.id())));
    }

    @Allow.GraphWriter
    @GetMapping("/imports/{id}")
    Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph found = graphs.get(space, graph);
        return full(found, imports.get(found, id));
    }

    @Audit("Tạo việc nhập dữ liệu")
    @Allow.GraphWriter
    @PostMapping("/imports")
    Object create(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        Graph found = graphs.get(space, graph);
        about(form.name());
        return full(found, imports.save(found, null, form));
    }

    @Audit("Sửa việc nhập dữ liệu")
    @Allow.GraphWriter
    @PutMapping("/imports/{id}")
    Object update(
            @PathVariable String space, @PathVariable String graph, @PathVariable long id, @RequestBody Form form) {
        Graph found = graphs.get(space, graph);
        about(form.name());
        return full(found, imports.save(found, id, form));
    }

    @Audit("Xóa việc nhập dữ liệu")
    @Allow.GraphWriter
    @DeleteMapping("/imports/{id}")
    void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        imports.delete(named(space, graph, id), id);
    }

    @Audit("Chạy việc nhập dữ liệu")
    @Allow.GraphWriter
    @PostMapping("/imports/{id}/run")
    Object run(
            @PathVariable String space, @PathVariable String graph, @PathVariable long id, @RequestBody RunForm form) {
        return view(runs.start(named(space, graph, id), id, form.resume()));
    }

    @Audit("Dừng việc nhập dữ liệu")
    @Allow.GraphWriter
    @PostMapping("/imports/{id}/stop")
    void stop(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        runs.stop(named(space, graph, id), id);
    }

    /** Đồ thị chứa việc nhập này. Tên việc nhập được đưa vào nhật ký. */
    private Graph named(String space, String graph, long id) {
        Graph found = graphs.get(space, graph);
        about(imports.get(found, id).name());
        return found;
    }

    @Allow.GraphWriter
    @GetMapping("/imports/{id}/runs")
    Object runs(@PathVariable String space, @PathVariable String graph, @PathVariable long id, Paging paging) {
        return Page.cut(runs.list(imports.get(graphs.get(space, graph), id)), paging)
                .map(ImportController::view);
    }

    /** Vài dòng hỏng đầu tiên của một lần chạy. */
    @Allow.GraphWriter
    @GetMapping("/imports/{id}/runs/{run}/errors")
    Object errors(
            @PathVariable String space, @PathVariable String graph, @PathVariable long id, @PathVariable long run) {
        Path file = runs.errors(runs.get(imports.get(graphs.get(space, graph), id), run));
        return ErrorFile.read(file, ERRORS_SHOWN).stream()
                .map(SourceRowView::of)
                .toList();
    }

    @Allow.GraphWriter
    @GetMapping("/imports/{id}/runs/{run}/errors/file")
    ResponseEntity<StreamingResponseBody> errorFile(
            @PathVariable String space, @PathVariable String graph, @PathVariable long id, @PathVariable long run) {
        ImportJob job = imports.get(graphs.get(space, graph), id);
        Path file = runs.errors(runs.get(job, run));
        check(Files.exists(file), "Lần chạy này không có dòng nào hỏng");
        return CsvDownload.of("Dòng hỏng - " + job.name() + ".csv", out -> Files.copy(file, out));
    }

    private Map<String, Object> full(Graph graph, ImportJob job) {
        return view(
                graph,
                job,
                datasources.get(graph.space(), job.datasourceId()),
                runs.list(job).stream().findFirst().orElse(null));
    }

    private Map<String, Object> view(Graph graph, ImportJob job, Datasource source, ImportRun last) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", job.id());
        view.put("name", job.name());
        view.put("datasource_id", job.datasourceId());
        view.put("datasource_name", source.name());
        view.put("datasource_type", source.type());
        view.put("mapping", datasources.read(job.mapping(), Mapping.class));
        view.put("only_new", job.onlyNew());
        view.put("schedule", job.schedule());
        view.put("cron", job.cron());
        view.put("enabled", job.enabled());
        view.put("next_at", job.nextAt());
        view.put("editable", imports.mayEdit(graph, job));
        view.put("creator", job.creator());
        view.put("created_at", job.createdAt());
        view.put("updated_at", job.updatedAt());
        view.put("last_run", last == null ? null : view(last));
        return view;
    }

    private static Map<String, Object> view(ImportRun run) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", run.id());
        view.put("status", run.status());
        view.put("task_id", run.taskId());
        view.put("rows_read", run.rowsRead());
        view.put("rows_failed", run.rowsFailed());
        view.put("vertices", run.vertices());
        view.put("edges", run.edges());
        view.put("progress", run.progress());
        view.put("message", run.message());
        view.put("creator", run.creator());
        view.put("started_at", run.startedAt());
        view.put("updated_at", run.updatedAt());
        return view;
    }
}

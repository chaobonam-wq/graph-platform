package vn.graphplatform.ingest.job.application;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.ingest.connector.FileSource;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.connector.UploadStorage;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportRunRepository;
import vn.graphplatform.ingest.load.ErrorFiles;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.schema.api.SchemaCatalog;

/** Đồ dùng chung cho kiểm thử nhập dữ liệu. */
@Component
public class Sheets {
    static final String SCHEMA = """
            schema.propertyKey('mã').asText().create();
            schema.propertyKey('tuổi').asInt().create();
            schema.propertyKey('tiền').asLong().create();
            schema.propertyKey('ngày').asDate().create();
            schema.propertyKey('thẻ').asText().valueSet().create();
            schema.vertexLabel('người').properties('mã', 'tuổi', 'tiền', 'ngày', 'thẻ').primaryKeys('mã').nullableKeys('tuổi', 'tiền', 'ngày', 'thẻ').create();
            schema.vertexLabel('ngân hàng').useCustomizeStringId().create();
            schema.edgeLabel('chuyển').link('người', 'người').properties('tiền').nullableKeys('tiền').create();
            schema.edgeLabel('gửi ở').link('người', 'ngân hàng').create();
            """;

    public final GraphCatalog graphs;
    public final GraphLifecycle lifecycle;
    public final SchemaCatalog schemas;
    public final GraphDataService data;
    final DatasourceService datasources;
    public final ImportService imports;
    public final ImportRunService running;
    final ImportRunRepository runs;
    final UploadStorage uploadStorage;
    final ErrorFiles errors;
    final JsonMapper json;

    Sheets(
            GraphCatalog graphs,
            GraphLifecycle lifecycle,
            SchemaCatalog schemas,
            GraphDataService data,
            DatasourceService datasources,
            ImportService imports,
            ImportRunService running,
            ImportRunRepository runs,
            UploadStorage uploadStorage,
            ErrorFiles errors,
            JsonMapper json) {
        this.graphs = graphs;
        this.lifecycle = lifecycle;
        this.schemas = schemas;
        this.data = data;
        this.datasources = datasources;
        this.imports = imports;
        this.running = running;
        this.runs = runs;
        this.uploadStorage = uploadStorage;
        this.errors = errors;
        this.json = json;
    }

    public static String name() {
        return "n" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    Graph graph() {
        Graph graph = lifecycle.create("DEFAULT", name(), null, null);
        schemas.run(graph, SCHEMA);
        return graph;
    }

    Datasource source(Source.Type type, Object config, String password) {
        return datasources.create(
                "DEFAULT", new DatasourceService.Form(name(), type, json.valueToTree(config), password));
    }

    /** Một nguồn là file CSV có dòng tên cột. */
    public Datasource csv(String content) {
        try {
            String file = uploadStorage.receive(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
            return source(
                    Source.Type.FILE,
                    new FileSource.Config(file, "thử.csv", new Format(Format.Kind.CSV, null, null, true, true, null)),
                    null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Mapping mapping(String text) {
        return json.readValue(text, Mapping.class);
    }

    ImportJob job(Graph graph, Datasource source, String mapping, boolean onlyNew, Schedule schedule) {
        return imports.save(
                graph,
                null,
                new ImportService.Form(name(), source.id(), mapping(mapping), onlyNew, schedule, "0 0 2 * * *", true));
    }

    ImportJob job(Graph graph, Datasource source, String mapping) {
        return job(graph, source, mapping, false, Schedule.MANUAL);
    }

    /** Chạy rồi chờ tới khi kết thúc. */
    ImportRun run(Graph graph, ImportJob job, boolean resume) {
        return await(running.start(graph, job.id(), resume).id());
    }

    public ImportRun await(long run) {
        for (int i = 0; i < 3000; i++) {
            ImportRun now = runs.findById(run).orElseThrow();
            if (now.status().finished()) {
                return now;
            }
            sleep(20);
        }
        throw new AssertionError("Nhập quá lâu: " + runs.findById(run));
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    public ImportRun succeed(Graph graph, ImportJob job) {
        ImportRun run = run(graph, job, false);
        if (run.status() != Status.SUCCESS) {
            throw new AssertionError(run);
        }
        return run;
    }

    /** Vài dòng hỏng đầu tiên kèm lý do, để bài kiểm thử không qua thì biết ngay vì sao. */
    public String broken(ImportRun run) {
        if (run.rowsFailed() == 0) {
            return "";
        }
        try (Stream<String> lines = Files.lines(errors.of(run.id()))) {
            return lines.limit(3).collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Mã của từng người → một thuộc tính. */
    Map<Object, Object> people(Graph graph, String property) {
        return data.read(
                graph,
                view -> view.vertices(Search.label("người"))
                        .collect(Collectors.toMap(
                                vertex -> vertex.properties().get("mã"),
                                vertex -> vertex.properties().getOrDefault(property, ""))));
    }

    /** Mỗi cạnh viết thành {@code nguồn>đích}, kèm tiền nếu có. */
    List<String> edges(Graph graph, String label) {
        return data.read(
                graph,
                view -> view.edges(Search.label(label))
                        .map(edge -> edge.source() + ">" + edge.target()
                                + (edge.properties().containsKey("tiền")
                                        ? "=" + edge.properties().get("tiền")
                                        : ""))
                        .sorted()
                        .toList());
    }

    /** Xóa sạch đồ thị rồi khai báo lại schema như cũ. */
    void clear(Graph graph) {
        lifecycle.clear(graph);
        schemas.run(graphs.find(graph.id()).orElseThrow(), SCHEMA);
    }
}

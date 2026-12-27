package vn.graphplatform.ingest.relational.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.job.application.ImportService;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.relational.domain.DatabasePlan;
import vn.graphplatform.ingest.relational.domain.GraphPlanner;
import vn.graphplatform.ingest.relational.domain.PlanWriter;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.text.Names;

/** Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập. */
@Component
class GraphBuilder {
    /** Tên hiển thị dài tối đa 48 ký tự, phải chừa chỗ cho tên bảng. */
    private static final int LONGEST_NAME = 20;

    private static final int LONGEST_FULL_NAME = 48;
    private static final String SEPARATOR = ": ";
    private static final String CUT = "…";

    /**
     * @param name tên gọi chung, đứng đầu tên các nguồn và việc nhập
     * @param tables cấu trúc thật của các bảng, để đối chiếu với phương án
     * @param source nguồn để đọc một bảng, nhận tên của nguồn và tên bảng
     * @param reading chỉnh cách đọc số và ngày của một bảng, sau khi đã biết mỗi cột thành gì
     */
    record Order(
            String name,
            DatabasePlan plan,
            List<DatabaseTable> tables,
            BiFunction<String, Name, DatasourceService.Form> source,
            BiFunction<Name, Mapping, Mapping> reading) {}

    private final DatasourceService datasources;
    private final ImportService imports;
    private final SchemaCatalog schemas;
    private final GraphCatalog graphs;

    GraphBuilder(DatasourceService datasources, ImportService imports, SchemaCatalog schemas, GraphCatalog graphs) {
        this.datasources = datasources;
        this.imports = imports;
        this.schemas = schemas;
        this.graphs = graphs;
    }

    /**
     * Đề xuất cho người dùng xem, dựa vào khóa của các bảng và những gì họ đã chọn ở lần nhập trước. Chưa đụng gì tới
     * đồ thị.
     */
    DatabasePlan propose(Graph graph, List<DatabaseTable> tables, boolean acceptSuggestions) {
        return GraphPlanner.propose(tables, schemas.of(graph), lastMappings(graph, tables), acceptSuggestions);
    }

    /** Bảng → ánh xạ của lần nhập gần nhất vào đồ thị này. */
    private Map<Name, Mapping> lastMappings(Graph graph, List<DatabaseTable> tables) {
        List<ImportJob> newestFirst = imports.list(graph);
        Map<Name, Mapping> found = new HashMap<>();
        for (DatabaseTable table : tables) {
            newestFirst.stream()
                    .filter(job -> isAbout(job.name(), table.name().table()))
                    .findFirst()
                    .ifPresent(job -> found.put(table.name(), datasources.read(job.mapping(), Mapping.class)));
        }
        return found;
    }

    /**
     * Được hết hoặc không được gì. Dựng lại với cùng tên gọi thì sửa những nguồn và việc cũ.
     *
     * @return các việc nhập, bảng thành đỉnh đứng trước
     */
    @Transactional
    public List<ImportJob> build(Graph graph, Order order) {
        String name = Names.display(order.name(), "");
        check(
                !name.isEmpty() && name.length() <= LONGEST_NAME,
                "Hãy đặt một tên gọi cho phần dữ liệu này, tối đa %d ký tự",
                LONGEST_NAME);
        PlanWriter.Result written = PlanWriter.write(order.plan(), order.tables(), schemas.of(graph));
        if (!written.script().isEmpty()) {
            schemas.run(graph, written.script());
        }
        // Schema vừa đổi nên phải lấy lại đồ thị ở phiên bản mới.
        Graph now = graphs.get(graph.space(), graph.name());

        Map<String, ImportJob> jobs =
                imports.list(now).stream().collect(Collectors.toMap(ImportJob::name, Function.identity()));
        List<ImportJob> built = new ArrayList<>();
        written.mappings().forEach((table, mapping) -> {
            String fullName = fullName(name, table.table());
            ImportJob old = jobs.get(fullName);
            Datasource source = datasources.saveForJob(
                    graph.space(),
                    old == null ? null : old.datasourceId(),
                    order.source().apply(fullName, table));
            Mapping reading = order.reading().apply(table, mapping);
            built.add(imports.save(
                    now,
                    old == null ? null : old.id(),
                    new ImportService.Form(fullName, source.id(), reading, false, Schedule.MANUAL, null, false)));
        });
        return built;
    }

    /** Tên của nguồn và của việc nhập cho một bảng: {@code Bộ mẫu: người}. */
    private static String fullName(String name, String table) {
        String full = name + SEPARATOR + table;
        return full.length() <= LONGEST_FULL_NAME ? full : full.substring(0, LONGEST_FULL_NAME - CUT.length()) + CUT;
    }

    /** Việc nhập này được lập cho bảng ấy, dưới bất kỳ tên gọi chung nào, xem {@link #fullName}. */
    private static boolean isAbout(String jobName, String table) {
        if (jobName.endsWith(SEPARATOR + table)) {
            return true;
        }
        int start = jobName.indexOf(SEPARATOR);
        return start >= 0
                && jobName.endsWith(CUT)
                && table.startsWith(jobName.substring(start + SEPARATOR.length(), jobName.length() - CUT.length()));
    }
}

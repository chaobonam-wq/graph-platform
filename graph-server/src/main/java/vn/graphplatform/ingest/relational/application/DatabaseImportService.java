package vn.graphplatform.ingest.relational.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.connector.Source.Type;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.relational.domain.DatabasePlan;

/** Dựng đồ thị từ một cơ sở dữ liệu quan hệ: đọc cấu trúc các bảng rồi đề xuất, {@link GraphBuilder} lo phần dựng. */
@Service
public class DatabaseImportService {
    private static final int MOST_TABLES = 100;

    /**
     * @param name tên gọi của cơ sở dữ liệu, đứng đầu tên các nguồn và việc nhập
     * @param tables những bảng cần xem, chỉ dùng khi xin đề xuất
     * @param plan phương án đã duyệt, chỉ dùng khi dựng
     */
    public record Form(String name, JsonNode config, String password, List<Name> tables, DatabasePlan plan) {
        private DatasourceService.Form source() {
            return new DatasourceService.Form("x", Type.DATABASE, config, password);
        }
    }

    private final DatasourceService datasources;
    private final GraphBuilder builder;

    DatabaseImportService(DatasourceService datasources, GraphBuilder builder) {
        this.datasources = datasources;
        this.builder = builder;
    }

    public DatabasePlan propose(Graph graph, Form form) {
        return builder.propose(graph, read(graph, form, form.tables()), false);
    }

    /** Hỏi máy chủ kia có thể lâu, nên đọc xong hết rồi {@link GraphBuilder} mới mở giao dịch. */
    public List<ImportJob> build(Graph graph, Form form) {
        check(form.plan() != null, "Chưa có phương án nào để dựng");
        List<DatabaseTable> tables = read(graph, form, form.plan().used());
        return builder.build(
                graph,
                new GraphBuilder.Order(
                        form.name(),
                        form.plan(),
                        tables,
                        (name, table) -> datasources.of(form.source(), name, table),
                        (_, mapping) -> mapping));
    }

    private List<DatabaseTable> read(Graph graph, Form form, List<Name> names) {
        check(names != null && !names.isEmpty(), "Chưa chọn bảng nào");
        check(names.size() <= MOST_TABLES, "Mỗi lần dựng được tối đa %d bảng", MOST_TABLES);
        check(new HashSet<>(names).size() == names.size(), "Có bảng được chọn hai lần");
        return datasources.describe(graph.space(), form.source(), names);
    }
}

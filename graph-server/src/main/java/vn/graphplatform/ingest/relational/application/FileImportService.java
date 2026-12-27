package vn.graphplatform.ingest.relational.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.FileSource;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.connector.Source.Type;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.relational.domain.DatabasePlan;
import vn.graphplatform.ingest.relational.domain.FileProfile.Input;
import vn.graphplatform.ingest.relational.domain.FileTables;
import vn.graphplatform.ingest.relational.domain.FileTables.InspectedFile;
import vn.graphplatform.ingest.relational.domain.GraphNaming;
import vn.graphplatform.shared.error.DomainException;

/** Dựng đồ thị từ một bộ file nói về cùng một chủ đề, như thể mỗi file là một bảng của một cơ sở dữ liệu. */
@Service
public class FileImportService {
    private static final int MOST_FILES = 50;

    /**
     * @param name tên gọi của bộ file, đứng đầu tên các nguồn và việc nhập
     * @param files các file đã tải lên. Tên file, bỏ phần đuôi, là tên bảng
     * @param keys tên bảng → cột phân biệt các dòng mà người dùng chọn lại. Bảng nào không có ở đây thì theo cột không
     *     lặp mà máy thấy
     * @param acceptSuggestions dùng luôn mọi mối nối máy thấy giữa các file, null là không. Chỉ dùng khi xin đề xuất
     * @param plan phương án đã duyệt, chỉ dùng khi dựng
     */
    public record Form(
            String name,
            List<FileSource.Config> files,
            Map<String, List<String>> keys,
            Boolean acceptSuggestions,
            DatabasePlan plan) {}

    private final FileSource source;
    private final GraphBuilder builder;
    private final JsonMapper json;

    FileImportService(FileSource source, GraphBuilder builder, JsonMapper json) {
        this.source = source;
        this.builder = builder;
        this.json = json;
    }

    public DatabasePlan propose(Graph graph, Form form) {
        List<DatabaseTable> tables =
                inspect(graph, form).stream().map(InspectedFile::table).toList();
        return builder.propose(graph, tables, Boolean.TRUE.equals(form.acceptSuggestions()));
    }

    public List<ImportJob> build(Graph graph, Form form) {
        check(form.plan() != null, "Chưa có phương án nào để dựng");
        Map<String, FileSource.Config> files = files(form);
        // Phương án nhận từ ngoài vào, nên phải xem lại file để biết cột nào có thật và là kiểu gì.
        Map<String, InspectedFile> inspected = inspect(graph, form).stream()
                .collect(Collectors.toMap(file -> file.table().name().table(), Function.identity()));
        return builder.build(
                graph,
                new GraphBuilder.Order(
                        form.name(),
                        form.plan(),
                        inspected.values().stream().map(InspectedFile::table).toList(),
                        (name, table) -> new DatasourceService.Form(
                                name, Type.FILE, json.valueToTree(files.get(table.table())), null),
                        (table, mapping) -> {
                            InspectedFile file = inspected.get(table.table());
                            return mapping.reading(file.dateFormat(), file.decimalComma());
                        }));
    }

    private List<InspectedFile> inspect(Graph graph, Form form) {
        List<Input> inputs = files(form).entrySet().stream()
                .map(file -> new Input(file.getKey(), () -> open(graph, file.getValue())))
                .toList();
        return FileTables.inspect(inputs, form.keys() == null ? Map.of() : form.keys());
    }

    private RowReader open(Graph graph, FileSource.Config file) {
        try {
            source.validate(graph.space(), file);
            return source.open(graph.space(), file, null, Part.all("inspect"));
        } catch (DomainException e) {
            throw bad("File '%s': %s", file.fileName(), e.getMessage());
        }
    }

    private static Map<String, FileSource.Config> files(Form form) {
        check(form.files() != null && !form.files().isEmpty(), "Chưa có file nào");
        check(form.files().size() <= MOST_FILES, "Mỗi lần dựng được tối đa %d file", MOST_FILES);
        Map<String, FileSource.Config> files = new LinkedHashMap<>();
        for (FileSource.Config file : form.files()) {
            String table = table(file.fileName());
            check(!table.isEmpty(), "Có file chưa có tên");
            if (files.put(table, file) != null) {
                throw bad("Có hai file cùng tên '%s', hãy đổi tên một file", table);
            }
        }
        return files;
    }

    /** {@code Cuộc gọi.csv} là bảng {@code cuộc_gọi}. */
    public static String table(String fileName) {
        String bare = fileName == null
                ? ""
                : fileName.replaceAll("(?i)(\\.(csv|txt|tsv|json|jsonl|ndjson|xlsx|xlsm))?(\\.gz)?$", "")
                        .replaceAll("[-.]+", " ");
        return GraphNaming.clean(bare).toLowerCase(Locale.ROOT);
    }
}

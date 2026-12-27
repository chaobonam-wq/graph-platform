package vn.graphplatform.ingest.job.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.ingest.connector.GraphSource;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.load.ErrorFile;
import vn.graphplatform.ingest.load.Importer;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

@AppTest
class ImporterTest {
    private static final String TRANSFERS = """
            {"vertices": [{"label": "người", "fields": {"mã": "từ", "tuổi": "tuổi"}}, {"label": "ngân hàng", "id": "nh"}],
             "edges": [{"label": "chuyển", "source": ["từ"], "target": ["tới"], "fields": {"tiền": "tiền"}},
                       {"label": "gửi ở", "source": ["từ"], "target": ["nh"]}]}""";

    @Autowired
    Sheets sheets;

    @Autowired
    Importer importer;

    @Test
    @DisplayName("ING-3: mỗi dòng thành nhiều đỉnh và cạnh; cạnh trỏ tới đỉnh nằm ở dòng sau vẫn nối được; dòng "
            + "hỏng ra file riêng kèm lý do")
    void mapsRows() {
        Graph graph = sheets.graph();
        Datasource source = sheets.csv("""
                từ,tuổi,tới,tiền,nh
                An,30,Bình,100,VCB
                Bình,già,Chi,200,VCB
                Chi,,An,300,
                ,,,,
                Dũng,41,Lạ,5,ACB
                Em,20
                """);
        ImportJob job = sheets.job(graph, source, TRANSFERS);
        ImportRun run = sheets.succeed(graph, job);

        // Bình hỏng tuổi nên cả dòng bị bỏ, vì vậy cạnh An → Bình cũng không có chỗ nối.
        assertThat(sheets.people(graph, "tuổi")).isEqualTo(Map.of("An", 30, "Chi", "", "Dũng", 41));
        assertThat(sheets.edges(graph, "chuyển")).containsExactly("1:Chi>1:An=300");
        assertThat(sheets.edges(graph, "gửi ở")).isEmpty();
        assertThat(List.of(run.rowsRead(), run.rowsFailed(), run.vertices(), run.edges()))
                .containsExactly(6L, 5L, 5L, 1L);
        assertThat(run.progress()).isEqualTo(100);

        List<SourceRow> errors = ErrorFile.read(sheets.errors.of(run.id()), 100);
        assertThat(errors)
                .extracting(sourceRow -> sourceRow.values().get(ErrorFile.PLACE))
                .containsExactly("3", "5", "7", "2", "6");
        assertThat(errors.get(0).values())
                .containsEntry(
                        ErrorFile.PROBLEM, "'tuổi' phải là số nguyên không quá 2,1 tỷ (INT), nhưng nhận được 'già'")
                .containsEntry("tới", "Chi");
        assertThat((String) errors.get(1).values().get(ErrorFile.PROBLEM)).contains("để trống khóa");
        assertThat((String) errors.get(2).values().get(ErrorFile.PROBLEM)).contains("Dòng có 2 ô, cần 5 ô");
        assertThat((String) errors.get(3).values().get(ErrorFile.PROBLEM)).contains("Không có đỉnh đích");
    }

    @Test
    @DisplayName("ING-3: đổi giá trị trước khi ghi: chữ coi là trống, ngày kiểu Việt Nam, số dấu phẩy, danh "
            + "sách, thay chữ; gộp với giá trị đang có")
    void convertsValues() {
        Graph graph = sheets.graph();
        Datasource source = sheets.csv("""
                mã,tuổi,tiền,ngày,thẻ
                An,1,"1.234.567",31/01/2026,a|b
                An,2,"3,0",1/2/2026,b| c
                Bình,NULL,-,5/5/2025,
                """);
        String mapping = """
                {"vertices": [{"label": "người", "fields": {"mã": "mã", "tuổi": "tuổi", "tiền": "tiền", "ngày": "ngày", "thẻ": "thẻ"},
                               "merges": {"tuổi": "BIGGER", "tiền": "SUM", "ngày": "SMALLER", "thẻ": "UNION"}}],
                 "null_values": ["NULL", "-"], "date_format": "d/M/yyyy", "decimal_comma": true, "list_separator": "|", "values": {"mã": {"An": "An A"}}}""";
        sheets.succeed(graph, sheets.job(graph, source, mapping));
        sheets.data.read(graph, view -> {
            Vertex an = view.vertex("1:An A");
            assertThat(an.properties())
                    .containsEntry("tuổi", 2)
                    .containsEntry("tiền", 1_234_570L)
                    .containsEntry("thẻ", List.of("a", "b", "c"))
                    .containsEntry("ngày", LocalDateTime.parse("2026-01-31T00:00"));
            assertThat(view.vertex("1:Bình").properties()).containsOnlyKeys("mã", "ngày");
            return null;
        });
    }

    @Test
    @DisplayName("ING-3: quá số dòng hỏng cho phép thì dừng; sửa ánh xạ rồi chạy tiếp thì đi tiếp từ đợt đang dở")
    void stopsWhenTooManyRowsFail() {
        Graph graph = sheets.graph();
        StringBuilder text = new StringBuilder("mã,tuổi\n");
        for (int i = 0; i < 5000; i++) {
            text.append("p")
                    .append(i)
                    .append(',')
                    .append(i < 2500 ? "" + i % 90 : "chưa rõ")
                    .append('\n');
        }
        Datasource source = sheets.csv(text.toString());
        String strict = "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\", \"tuổi\": "
                + "\"tuổi\"}}], \"max_errors\": 10}";
        ImportJob job = sheets.job(graph, source, strict);
        ImportRun failed = sheets.run(graph, job, false);
        assertThat(failed.status()).isEqualTo(Status.FAILED);
        assertThat(failed.message()).contains("Dừng lại vì đã có 500 dòng hỏng");
        assertThat(failed.rowsRead()).isEqualTo(3000);

        String fixed = strict.replace("\"max_errors\"", "\"null_values\": [\"chưa rõ\"], \"max_errors\"");
        sheets.imports.save(
                graph,
                job.id(),
                new ImportService.Form(
                        job.name(), source.id(), sheets.mapping(fixed), false, Schedule.MANUAL, null, false));
        ImportRun resumed = sheets.run(graph, sheets.imports.get(graph, job.id()), true);
        assertThat(resumed.id()).isEqualTo(failed.id());
        assertThat(resumed.status()).isEqualTo(Status.SUCCESS);
        assertThat(List.of(resumed.rowsRead(), resumed.rowsFailed(), resumed.vertices()))
                .containsExactly(5000L, 500L, 4500L);
        assertThat(ErrorFile.read(sheets.errors.of(resumed.id()), Long.MAX_VALUE))
                .extracting(sourceRow -> sourceRow.values().get(ErrorFile.PLACE))
                .doesNotHaveDuplicates()
                .hasSize(500);
        assertThatThrownBy(() -> sheets.running.start(graph, job.id(), true))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("đã xong");
    }

    /** Dừng ở một chỗ bất kỳ. */
    private static final class Crash extends RuntimeException {}

    @RepeatedTest(5)
    @DisplayName("ING-4: bị ngắt nhiều lần ở chỗ bất kỳ rồi chạy tiếp thì mỗi dòng "
            + "được tính đúng một lần, kể cả khi cộng dồn")
    void resumesExactly() throws Exception {
        long seed = System.nanoTime();
        Random random = new Random(seed);
        Graph graph = sheets.graph();
        StringBuilder text = new StringBuilder("mã,tiền,tới\n");
        Map<Object, Object> expected = new TreeMap<>();
        Map<String, Long> transfers = new HashMap<>();
        int wrong = 0;
        for (int i = 0; i < 40_000; i++) {
            String code = "p" + random.nextInt(300);
            String target = "p" + random.nextInt(300);
            boolean broken = random.nextInt(100) == 0;
            long money = random.nextInt(1000);
            text.append(code)
                    .append(',')
                    .append(broken ? "hỏng" : "" + money)
                    .append(',')
                    .append(target)
                    .append('\n');
            if (broken) {
                wrong++;
                continue;
            }
            expected.merge(code, money, (a, b) -> (Long) a + (Long) b);
            transfers.merge("1:" + code + ">1:" + target, money, Long::sum);
        }
        String mapping = """
                {"vertices": [{"label": "người", "fields": {"mã": "mã", "tiền": "tiền"}, "merges": {"tiền": "SUM"}}],
                 "edges": [{"label": "chuyển", "source": ["mã"], "target": ["tới"], "fields": {"tiền": "tiền"}, "merges": {"tiền": "SUM"}}]}""";
        Datasource source = sheets.csv(text.toString());
        ImportJob job = sheets.job(graph, source, mapping);
        long run = sheets.runs
                .save(new ImportRun(
                        null,
                        job.id(),
                        Status.RUNNING,
                        null,
                        0,
                        0,
                        0,
                        0,
                        0,
                        null,
                        "x",
                        LocalDateTime.now(),
                        LocalDateTime.now()))
                .id();
        int crashes = 0;
        Importer.State[] last = new Importer.State[1];
        while (true) {
            int batches = random.nextInt(6);
            int[] seen = new int[1];
            try {
                importer.run(ImportRunner.work(job, graph, source), run, (state, percent) -> {
                    last[0] = state;
                    if (seen[0]++ == batches) {
                        throw new Crash();
                    }
                });
                break;
            } catch (Crash e) {
                crashes++;
                // Mất điện giữa lúc viết file dòng hỏng thì cuối file có thể thừa một đoạn.
                if (random.nextBoolean() && Files.exists(sheets.errors.of(run))) {
                    Files.writeString(sheets.errors.of(run), "999,\"dở", StandardOpenOption.APPEND);
                }
            }
        }
        assertThat(crashes).as("seed %d", seed).isGreaterThan(2);
        assertThat(new TreeMap<>(sheets.people(graph, "tiền")))
                .as("seed %d", seed)
                .isEqualTo(expected);
        assertThat(sheets.edges(graph, "chuyển"))
                .as("seed %d", seed)
                .isEqualTo(transfers.entrySet().stream()
                        .map(e -> e.getKey() + "=" + e.getValue())
                        .sorted()
                        .toList());
        assertThat(last[0].read()).isEqualTo(40_000);
        assertThat(last[0].failed()).isEqualTo(wrong);
        assertThat(ErrorFile.read(sheets.errors.of(run), Long.MAX_VALUE)).hasSize(wrong);
    }

    @Test
    @DisplayName("ING-4: chỉ lấy phần mới từ lần trước; đổi nguồn hoặc xóa dữ liệu đồ thị thì đọc lại từ đầu")
    void onlyNewRows() {
        Graph from = sheets.graph();
        sheets.succeed(
                from,
                sheets.job(
                        from,
                        sheets.csv("mã,tiền\na,1\nb,2\nc,3\n"),
                        "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\", \"tiền\": \"tiền\"}}]}"));
        Graph to = sheets.graph();
        Datasource source = sheets.source(Source.Type.GRAPH, new GraphSource.Config(from.name(), false, "người"), null);
        assertThat(sheets.datasources.preview(source).columns())
                .containsExactly("~id", "mã", "tuổi", "tiền", "ngày", "thẻ");
        ImportJob job = sheets.job(
                to,
                source,
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\", \"tiền\": \"tiền\"}, "
                        + "\"merges\": {\"tiền\": \"SUM\"}}]}",
                true,
                Schedule.MANUAL);
        assertThat(sheets.succeed(to, job).rowsRead()).isEqualTo(3);
        assertThat(sheets.succeed(to, job).rowsRead()).isZero();
        sheets.data.write(from, editor -> editor.addVertex("người", null, Map.of("mã", "d", "tiền", 4)));
        assertThat(sheets.succeed(to, job).rowsRead()).isEqualTo(1);
        assertThat(sheets.people(to, "tiền")).isEqualTo(Map.of("a", 1L, "b", 2L, "c", 3L, "d", 4L));

        sheets.clear(to);
        assertThat(sheets.succeed(to, job).rowsRead()).isEqualTo(4);
        assertThat(sheets.people(to, "tiền")).isEqualTo(Map.of("a", 1L, "b", 2L, "c", 3L, "d", 4L));
    }

    @Test
    @DisplayName("ING-4: xóa dữ liệu đồ thị trong lúc nhập thì việc nhập dừng, không ghi tiếp vào giữa chừng")
    void stopsWhenTheGraphIsCleared() {
        Graph graph = sheets.graph();
        StringBuilder text = new StringBuilder("mã\n");
        for (int i = 0; i < 5000; i++) {
            text.append("p").append(i).append('\n');
        }
        Datasource source = sheets.csv(text.toString());
        ImportJob job =
                sheets.job(graph, source, "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\"}}]}");
        int[] batches = new int[1];
        assertThatThrownBy(() -> importer.run(ImportRunner.work(job, graph, source), 1, (state, percent) -> {
                    if (batches[0]++ == 2) {
                        sheets.clear(graph);
                    }
                }))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("vừa bị xóa");
        assertThat(sheets.people(graph, "tuổi")).isEmpty();

        // Lần chạy cũ còn sót lại không được ghi chen vào lần chạy mới.
        batches[0] = 0;
        assertThatThrownBy(() -> importer.run(ImportRunner.work(job, graph, source), 2, (state, percent) -> {
                    if (batches[0]++ == 1) {
                        importer.run(ImportRunner.work(job, graph, source), 2, (inner, done) -> {});
                    }
                }))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("chạy lại ở nơi khác");
        assertThat(sheets.people(graph, "tuổi")).hasSize(5000);
    }

    @Test
    @DisplayName("ING-3: ánh xạ sai với schema hoặc thiếu cột thì báo ngay, chưa ghi gì")
    void checksMappings() {
        Graph graph = sheets.graph();
        Datasource source = sheets.csv("mã,tuổi\na,1\n");
        Map<String, String> wrong = Map.of(
                "{}",
                "Chưa khai báo",
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"tuổi\": \"tuổi\"}}]}",
                "bắt buộc có thuộc tính 'mã'",
                "{\"vertices\": [{\"label\": \"người\", \"id\": \"mã\", \"fields\": {\"mã\": \"mã\"}}]}",
                "tự đặt ID",
                "{\"vertices\": [{\"label\": \"ngân hàng\"}]}",
                "cần một cột làm ID",
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\", \"cao\": \"x\"}}]}",
                "không có thuộc tính 'cao'",
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\"}, "
                        + "\"merges\": {\"mã\": \"BIGGER\"}}]}",
                "là khóa",
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\", \"tuổi\": \"tuổi\"}, "
                        + "\"merges\": {\"tuổi\": \"UNION\"}}]}",
                "không gộp",
                "{\"edges\": [{\"label\": \"chuyển\", \"source\": [\"mã\"], \"target\": []}]}",
                "cần 1 cột để tìm đỉnh đích: mã",
                "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"mã\"}}], \"date_format\": \"bậy\"}",
                "ngày giờ",
                "{\"vertices\": [{\"label\": \"lạ\"}]}",
                "lạ");
        wrong.forEach((mapping, message) -> assertThatThrownBy(() -> sheets.job(graph, source, mapping))
                .as(mapping)
                .hasMessageContaining(message));
        ImportRun run = sheets.run(
                graph,
                sheets.job(graph, source, "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"tên\"}}]}"),
                false);
        assertThat(run.status()).isEqualTo(Status.FAILED);
        assertThat(run.message()).isEqualTo("Nguồn không có cột 'tên'. Các cột đang có: mã, tuổi");
    }
}

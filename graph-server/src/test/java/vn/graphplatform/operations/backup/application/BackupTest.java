package vn.graphplatform.operations.backup.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.api.GraphVariables;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphChangeReader;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.operations.backup.domain.Backup;
import vn.graphplatform.operations.backup.domain.BackupPlan;
import vn.graphplatform.operations.backup.persistence.BackupPlanRepository;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;
import vn.graphplatform.support.Trouble;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

@AppTest
class BackupTest {
    @Autowired
    BackupService backups;

    @Autowired
    BackupPlans plans;

    @Autowired
    BackupPlanRepository planRows;

    @Autowired
    GraphCatalog graphs;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    GraphVariables variables;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    BackgroundTasks tasks;

    @Autowired
    People people;

    @Autowired
    GraphStores stores;

    @Autowired
    GraphChangeReader outbox;

    @Autowired
    Trouble trouble;

    private Graph graph(int people) {
        Graph graph =
                lifecycle.create("DEFAULT", "s" + UUID.randomUUID().toString().substring(0, 8), "Đồ thị thử", null);
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tuổi').asInt().create();
                schema.vertexLabel('người').properties('tên', 'tuổi').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create();
                """);
        add(graph, 0, people);
        return graph;
    }

    private void add(Graph graph, int from, int to) {
        data.write(graph, editor -> {
            for (int i = from; i < to; i++) {
                editor.addVertex("người", null, Map.of("tên", "p" + i, "tuổi", i));
            }
            return null;
        });
    }

    private long count(Graph graph) {
        return data.read(graph, view -> view.vertices(Search.label("người")).count());
    }

    private long olderThan(Graph graph, int age) {
        return data.read(
                graph,
                view -> view.vertices(Search.label("người", new Condition("tuổi", Operator.GTE, age)))
                        .count());
    }

    private Task finish(Task task) throws InterruptedException {
        Graph graph = graphs.find(task.graphId()).orElseThrow();
        for (int i = 0; i < 5000; i++) {
            Task now = tasks.get(graph, task.id());
            if (now.status().finished()) {
                return now;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Tác vụ chạy quá lâu");
    }

    private Backup backup(Graph graph) throws InterruptedException {
        Task done = finish(backups.start(graph, false));
        assertThat(done.status()).as(done.result()).isEqualTo(Task.Status.SUCCESS);
        return backups.page("DEFAULT", graph.name(), new Paging(1, 1)).records().getFirst();
    }

    private Graph restore(Backup backup, String name, boolean replace) throws InterruptedException {
        Task done = finish(backups.startRestore(backup, name, null, replace));
        assertThat(done.status()).as(done.result()).isEqualTo(Task.Status.SUCCESS);
        return graphs.find(done.graphId()).orElseThrow();
    }

    /** Không để lại gì trong thư mục dữ liệu và thư mục sao lưu ngoài những thứ đang dùng. */
    private void assertClean(Backup backup) throws IOException {
        try (var files = Files.list(backups.file(backup).getParent());
                var folders = Files.list(stores.folder(""))) {
            assertThat(files.map(file -> file.getFileName().toString())).allMatch(name -> name.endsWith(".zip"));
            assertThat(folders.map(file -> file.getFileName().toString())).noneMatch(name -> name.startsWith("tmp-"));
        }
    }

    @Test
    @DisplayName("OPS-1: đang ghi liên tục mà sao lưu thì bản sao lưu vẫn là dữ liệu của đúng một thời điểm")
    void oneMoment() throws Exception {
        Graph graph = graph(0);
        AtomicBoolean stop = new AtomicBoolean();
        AtomicInteger written = new AtomicInteger();
        List<Backup> made = new ArrayList<>();
        try (ExecutorService threads = Executors.newFixedThreadPool(3)) {
            List<Future<Object>> writers = new ArrayList<>();
            for (int w = 0; w < 3; w++) {
                String who = "w" + w + "-";
                // Mỗi giao dịch thêm hai người và một cạnh, nên lúc nào số người cũng gấp đôi số cạnh.
                writers.add(threads.submit(CurrentUser.carry(() -> {
                    for (int i = 0; !stop.get(); i++) {
                        String pair = who + i;
                        data.write(graph, editor -> {
                            editor.addVertex("người", null, Map.of("tên", pair + "a", "tuổi", 1));
                            editor.addVertex("người", null, Map.of("tên", pair + "b", "tuổi", 2));
                            return editor.addEdge("quen", "1:" + pair + "a", "1:" + pair + "b", null);
                        });
                        written.incrementAndGet();
                        Thread.sleep(1);
                    }
                    return null;
                })));
            }
            for (int i = 0; i < 3; i++) {
                int before = written.get();
                while (written.get() < before + 50) {
                    Thread.sleep(5);
                }
                made.add(backup(graph));
            }
            stop.set(true);
            for (Future<Object> writer : writers) {
                writer.get();
            }
        }
        long last = 0;
        for (Backup backup : made) {
            Graph copy = restore(backup, graph.name() + "_" + backup.id(), false);
            long people = count(copy);
            long edges =
                    data.read(copy, view -> view.edges(Search.label("quen")).count());
            assertThat(people).isEqualTo(edges * 2).isGreaterThan(last);
            assertThat(olderThan(copy, 2)).isEqualTo(edges);
            last = people;
        }
        assertClean(made.getFirst());
    }

    @Test
    @DisplayName("OPS-1: đang dựng chỉ mục thì sao lưu chờ dựng xong, nên chỉ mục trong bản sao lưu luôn dùng được")
    void waitsForIndex() throws Exception {
        Graph graph = graph(3000);
        schemas.run(graph, "schema.indexLabel('tìm_tên').onV('người').by('tên').search().create();");
        Graph copy = restore(backup(graph), graph.name() + "_x", false);
        assertThat(schemas.of(copy).everyLabel())
                .allSatisfy(label -> assertThat(label.propertyIndexes())
                        .allSatisfy(index -> assertThat(index.status().name()).isEqualTo("CREATED")));
    }

    @Test
    @DisplayName("OPS-2: khôi phục trả lại đúng dữ liệu, schema và biến của lúc sao lưu, rồi ghi tiếp bình thường")
    void replaces() throws Exception {
        Graph graph = graph(100);
        variables.replace(graph, Map.of("người phụ trách", "An", "phiên bản", 3));
        Backup backup = backup(graph);
        schemas.run(graph, """
                schema.propertyKey('ghi chú').asText().create();
                schema.vertexLabel('phòng').useCustomizeStringId().properties('ghi chú').create();
                """);
        add(graph, 100, 150);
        data.write(graph, editor -> editor.addVertex("phòng", "p1", Map.of("ghi chú", "mới")));
        variables.replace(graph, Map.of("khác", true));

        assertThatThrownBy(() -> backups.startRestore(backup, null, null, false))
                .isInstanceOfSatisfying(
                        DomainException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.CONFLICT));
        Graph restored = restore(backup, null, true);
        assertThat(restored.id()).isEqualTo(graph.id());
        assertThat(count(restored)).isEqualTo(100);
        assertThat(olderThan(restored, 90)).isEqualTo(10);
        assertThat(schemas.of(restored).vertexLabels()).extracting("name").containsExactly("người");
        assertThat(variables.all(restored)).isEqualTo(Map.of("người phụ trách", "An", "phiên bản", 3));

        schemas.run(restored, "schema.vertexLabel('nhà').useCustomizeStringId().create();");
        add(restored, 200, 210);
        data.write(restored, editor -> editor.addVertex("nhà", "n1", Map.of()));
        assertThat(olderThan(restored, 90)).isEqualTo(20);
        assertClean(backup);
    }

    @Test
    @DisplayName("ING-10: khôi phục thì báo một tin RESTORED, bỏ những thay đổi chưa gửi của cả dữ liệu cũ lẫn "
            + "bản sao lưu, rồi báo tiếp bình thường")
    void announcesRestore() throws Exception {
        Graph graph = graph(0);
        outbox.change(graph, Graph.Changes.IDS);
        graph = graphs.get(graph.space(), graph.name());
        add(graph, 0, 3);
        Backup backup = backup(graph);
        add(graph, 3, 5);
        assertThat(outbox.waiting(graph)).isEqualTo(5);

        Graph restored = restore(backup, null, true);
        add(restored, 7, 8);
        assertThat(outbox.first(restored, 100))
                .flatExtracting(GraphChangeReader.Row::changes)
                .extracting(change -> change.action() + " " + change.id())
                .containsExactly("RESTORED " + graph.name(), "CREATED 1:p7");
        assertThat(count(restored)).isEqualTo(4);
    }

    @Test
    @DisplayName("OPS-2: file sao lưu hỏng thì khôi phục báo lỗi và dữ liệu đang có còn nguyên")
    void damaged() throws Exception {
        Graph graph = graph(2000);
        Backup backup = backup(graph);
        add(graph, 2000, 2010);
        Path file = backups.file(backup);
        byte[] bytes = Files.readAllBytes(file);
        // Phần đầu là manifest và schema, phần cuối là mục lục; đổi vài byte ở giữa là trúng dữ liệu.
        byte[] broken = bytes.clone();
        for (int i = bytes.length / 3; i < bytes.length / 3 + 2000 && i < bytes.length * 2 / 3; i++) {
            broken[i] ^= 0x55;
        }
        Files.write(file, broken);
        Task task = finish(backups.startRestore(backup, null, null, true));
        assertThat(task.status()).isEqualTo(Task.Status.FAILED);
        assertThat(task.result()).contains("bị hỏng");
        assertThat(count(graphs.find(graph.id()).orElseThrow())).isEqualTo(2010);
        assertThat(olderThan(graph, 2005)).isEqualTo(5);

        Files.write(file, java.util.Arrays.copyOf(bytes, bytes.length / 2));
        assertThatThrownBy(() -> backups.startRestore(backup, null, null, true)).hasMessageContaining("bị hỏng");
        Files.delete(file);
        assertThatThrownBy(() -> backups.startRestore(backup, null, null, true))
                .hasMessageContaining("không còn trên máy chủ");
        assertClean(backup);
    }

    @Test
    @DisplayName("OPS-2: file tải lên không phải bản sao lưu thì bị từ chối, và không ghi được ra ngoài thư mục")
    void uploads() throws Exception {
        assertThatThrownBy(() -> backups.upload("DEFAULT", new ByteArrayInputStream("không phải zip".getBytes())))
                .hasMessageContaining("bị hỏng");
        assertThatThrownBy(() -> backups.upload("DEFAULT", zip("x.txt", "a"))).hasMessageContaining("bị hỏng");
        String manifest = "{\"format\": %s, \"space\": \"DEFAULT\", \"graph\": \"%s\", \"nickname\": \"x\", "
                + "\"createdAt\": \"2026-01-01T00:00:00\", \"variables\": {}}";
        assertThatThrownBy(() -> backups.upload("DEFAULT", zip("manifest.json", manifest.formatted(99, "a"))))
                .hasMessageContaining("phiên bản mới hơn");
        assertThatThrownBy(() -> backups.upload("DEFAULT", zip("manifest.json", manifest.formatted(1, "../a"))))
                .hasMessageContaining("không hợp lệ");
        String name = "u" + UUID.randomUUID().toString().substring(0, 8);
        Backup sly = backups.upload(
                "DEFAULT",
                zip("manifest.json", manifest.formatted(1, name), "schema.json", "{}", "data/../../thoát.txt", "x"));
        Task task = finish(backups.startRestore(sly, null, null, false));
        assertThat(task.status()).isEqualTo(Task.Status.FAILED);
        assertThat(task.result()).contains("phần lạ");
        assertThat(stores.folder("../thoát.txt")).doesNotExist();
        assertThat(stores.folder("thoát.txt")).doesNotExist();
        assertClean(sly);
    }

    private static ByteArrayInputStream zip(String... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < parts.length; i += 2) {
                zip.putNextEntry(new ZipEntry(parts[i]));
                zip.write(parts[i + 1].getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        return new ByteArrayInputStream(out.toByteArray());
    }

    @Test
    @DisplayName("OPS-7: Bản sao lưu còn lại sau khi đồ thị bị xóa, và lấy lại được đồ thị cùng tên")
    void outlivesGraph() throws Exception {
        Graph graph = graph(30);
        Backup backup = backup(graph);
        lifecycle.delete(graph);
        Graph again = restore(backup, null, false);
        assertThat(again.name()).isEqualTo(graph.name());
        assertThat(again.nickname()).isEqualTo("Đồ thị thử");
        assertThat(count(again)).isEqualTo(30);
        backups.delete(backup);
        assertThat(backups.file(backup)).doesNotExist();
        assertThatThrownBy(() -> backups.get("DEFAULT", backup.id())).hasMessageContaining("Không có bản sao lưu");
    }

    @Test
    @DisplayName("Tới lúc chạy mà người gửi đã mất quyền quản trị thì việc sao lưu bị từ chối")
    void permissionIsCheckedAgain() throws Exception {
        people.add("sao.luu", "DEFAULT", "Người sửa");
        Graph graph = graph(1);
        Task task = CurrentUser.as("sao.luu", () -> backups.start(graph, false));
        Task done = finish(task);
        assertThat(done.status()).isEqualTo(Task.Status.FAILED);
        assertThat(done.result()).contains("không còn quyền");
    }

    @Test
    @DisplayName("OPS-6: Lịch: tới giờ thì sao lưu một lần, chỉ giữ số bản đã đặt, và không đụng tới bản tạo bằng tay")
    void plan() throws Exception {
        Graph graph = graph(5);
        Backup manual = backup(graph);
        LocalDateTime now = LocalDateTime.now();
        assertThatThrownBy(() -> plans.save(graph, "hai giờ sáng", 3)).hasMessageContaining("viết sai");
        assertThatThrownBy(() -> plans.save(graph, "0 * * * * *", 3)).hasMessageContaining("quá dày");
        assertThatThrownBy(() -> plans.save(graph, "0 0 0 31 2 *", 3)).hasMessageContaining("không bao giờ chạy");
        assertThatThrownBy(() -> plans.save(graph, "0 0 2 * * *", 0)).hasMessageContaining("Số bản giữ lại");
        plans.save(graph, "0 0 3 * * *", 9);
        BackupPlan plan = plans.save(graph, "0 0 2 * * *", 2);
        assertThat(plan.nextAt()).isAfter(now).isBefore(now.plusDays(1).plusMinutes(1));

        plans.run(now);
        assertThat(tasks.last(graph, BackupService.BACKUP).orElseThrow().name()).startsWith("Sao lưu '");
        // Mỗi lần mở máy sau ba ngày tắt thì chỉ bù một lần.
        for (int i = 1; i <= 4; i++) {
            LocalDateTime later = now.plusDays(3L * i);
            plans.run(later);
            Task task = finish(tasks.last(graph, BackupService.BACKUP).orElseThrow());
            assertThat(task.name()).startsWith("Sao lưu theo lịch");
            assertThat(task.status()).as(task.result()).isEqualTo(Task.Status.SUCCESS);
            assertThat(planRows.findByGraphId(graph.id()).orElseThrow().nextAt())
                    .isAfter(later);
        }
        List<Backup> left =
                backups.page("DEFAULT", graph.name(), new Paging(1, -1)).records();
        assertThat(left).hasSize(3).contains(manual);
        assertThat(left)
                .filteredOn(Backup::automatic)
                .allSatisfy(backup -> assertThat(backups.file(backup)).exists());
        lifecycle.delete(graph);
        assertThat(planRows.findByGraphId(graph.id())).isEmpty();
    }

    @Test
    @DisplayName("CHU-15, OPS-6: Lịch: máy chủ sập giữa lúc hẹn lần sau và tạo tác vụ thì không mất lần sao lưu đó")
    void planSurvivesCrash() throws Exception {
        Graph graph = graph(5);
        BackupPlan plan = plans.save(graph, "0 0 2 * * *", 2);
        LocalDateTime later = LocalDateTime.now().plusDays(3);
        trouble.crashNextTask();
        plans.run(later);
        assertThat(tasks.last(graph, BackupService.BACKUP)).isEmpty();
        assertThat(planRows.findByGraphId(graph.id()).orElseThrow().nextAt()).isEqualTo(plan.nextAt());
        plans.run(later);
        assertThat(finish(tasks.last(graph, BackupService.BACKUP).orElseThrow()).status())
                .isEqualTo(Task.Status.SUCCESS);
        lifecycle.delete(graph);
    }
}

package vn.graphplatform.operations.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.operations.audit.application.AuditLog;
import vn.graphplatform.operations.audit.domain.AuditEntry;
import vn.graphplatform.operations.audit.persistence.AuditRepository;
import vn.graphplatform.operations.monitor.application.MemoryGuard;
import vn.graphplatform.operations.monitor.application.MetricsRecorder;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Sao lưu, nhật ký và giám sát, đi từ ngoài vào. */
@AppTest
class OperationsApiTest {
    private static final String API = "/api/v1.3";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    MemoryGuard memory;

    @Autowired
    MetricsRecorder metricsRecorder;

    @Autowired
    AuditLog audit;

    @Autowired
    AuditRepository entries;

    private Graph graph;
    private String space;
    private String g;

    @BeforeEach
    void create() {
        people.add("quan.tri", "DEFAULT", null);
        people.add("nguoi.sua", "DEFAULT", "Người sửa");
        people.add("nguoi.xem", "DEFAULT", "Người xem");
        graph = lifecycle.create("DEFAULT", "v" + UUID.randomUUID().toString().substring(0, 8), null, null);
        space = API + "/graphspaces/DEFAULT";
        g = space + "/graphs/" + graph.name();
        schemas.run(graph, "schema.vertexLabel('người').useCustomizeStringId().create();");
        data.write(graph, editor -> editor.addVertex("người", "an", Map.of()));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String name) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(name)));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private void finish(ResultActions started, String name) throws Exception {
        started.andExpect(status().isOk());
        finish(read(started, "$.data.graph"), read(started, "$.data.task_id"), name);
    }

    private void finish(String graph, int id, String name) throws Exception {
        for (int i = 0; i < 1000; i++) {
            ResultActions task = send(get(space + "/graphs/" + graph + "/async-tasks/" + id), null, name)
                    .andExpect(status().isOk());
            String now = read(task, "$.data.task_status");
            if (now.equals("success")) {
                return;
            }
            assertThat(now).isNotIn("failed", "cancelled");
            Thread.sleep(20);
        }
        throw new AssertionError("Tác vụ chạy quá lâu");
    }

    @Test
    @DisplayName("OPS-5: chạy một máy thì danh sách máy chủ trống, và thêm bớt máy "
            + "bị từ chối; chỉ quản trị hệ thống được xem")
    void singleServer() throws Exception {
        String servers = API + "/operations/servers";
        send(get(servers), null, "quan.tri").andExpect(status().isForbidden());
        send(get(servers), null, "admin")
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.servers").isEmpty());
        send(post(servers), "{\"address\":\"b=10.0.0.2\"}", "admin")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("một mình")));
        send(post(servers), "{}", "admin").andExpect(status().isBadRequest());
        send(post(servers + "/b/lead"), null, "admin").andExpect(status().isBadRequest());
        send(delete(servers + "/b"), null, "admin").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("OPS-8: sao lưu, tải về, xóa, tải lên lại rồi khôi phục thành đồ thị mới")
    void backup() throws Exception {
        for (String name : new String[] {"nguoi.sua", "nguoi.xem"}) {
            send(post(g + "/backups"), null, name).andExpect(status().isForbidden());
            send(get(space + "/backups"), null, name).andExpect(status().isForbidden());
        }
        finish(send(post(g + "/backups"), null, "quan.tri"), "quan.tri");
        ResultActions list = send(get(space + "/backups?graph=" + graph.name()), null, "quan.tri")
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].creator").value("quan.tri"))
                .andExpect(jsonPath("$.data.records[0].graph_exists").value(true));
        String one = space + "/backups/" + read(list, "$.data.records[0].id");
        send(get(one + "/file"), null, "nguoi.sua").andExpect(status().isForbidden());
        byte[] file = send(get(one + "/file"), null, "quan.tri")
                .andExpect(request().asyncStarted())
                .andDo(result -> result.getAsyncResult(20_000))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(file).startsWith('P', 'K');

        send(delete(one), null, "quan.tri").andExpect(status().isOk());
        send(get(one + "/file"), null, "quan.tri").andExpect(status().isNotFound());
        web.perform(post(space + "/backups")
                        .contentType("application/octet-stream")
                        .content(file)
                        .with(people.as("quan.tri")))
                .andExpect(status().isForbidden());
        ResultActions sent = web.perform(post(space + "/backups")
                        .contentType("application/octet-stream")
                        .content(file)
                        .with(people.as("admin")))
                .andExpect(status().isOk());
        String again = space + "/backups/" + read(sent, "$.data.id");
        send(post(again + "/restore"), "{}", "quan.tri")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("thay hết dữ liệu")));
        String copy = graph.name() + "_moi";
        finish(
                send(post(again + "/restore"), "{\"graph\": \"" + copy + "\", \"nickname\": \"Bản mới\"}", "quan.tri"),
                "quan.tri");
        send(get(space + "/graphs/" + copy + "/get"), null, "quan.tri")
                .andExpect(jsonPath("$.data.nickname").value("Bản mới"))
                .andExpect(jsonPath("$.data.statistic.vertex").value(1));
        finish(send(post(g + "/compact"), null, "quan.tri"), "quan.tri");
    }

    @Test
    @DisplayName("Đặt, xem và bỏ lịch sao lưu")
    void plan() throws Exception {
        String plan = g + "/backup-plan";
        send(get(plan), null, "quan.tri")
                .andExpect(jsonPath("$.data.cron").value(""))
                .andExpect(jsonPath("$.data.keep").value(7));
        send(put(plan), "{\"cron\": \"0 30 1 * * *\", \"keep\": 5}", "nguoi.sua")
                .andExpect(status().isForbidden());
        send(put(plan), "{\"cron\": \"sai\", \"keep\": 5}", "quan.tri").andExpect(status().isBadRequest());
        send(put(plan), "{\"cron\": \"0 30 1 * * *\", \"keep\": 5}", "quan.tri")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.next_at", containsString("01:30:00")));
        send(delete(plan), null, "quan.tri").andExpect(status().isOk());
        send(get(plan), null, "quan.tri").andExpect(jsonPath("$.data.cron").value(""));
    }

    @Test
    @DisplayName("Biến của đồ thị: người xem đọc được, người sửa đặt được, nhân bản thì có theo, xóa đồ thị thì hết")
    void variables() throws Exception {
        String one = g + "/variables/";
        send(put(one + "nguồn"), "{\"data\": \"kế toán\"}", "nguoi.xem").andExpect(status().isForbidden());
        send(put(one + "nguồn"), "{\"data\": \"kế toán\"}", "nguoi.sua")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data['nguồn']").value("kế toán"));
        send(put(one + "nguồn"), "{\"data\": {\"năm\": [2025, 2026]}}", "nguoi.sua")
                .andExpect(status().isOk());
        send(put(one + "đủ"), "{\"data\": true}", "nguoi.sua").andExpect(status().isOk());
        send(put(one + "trống"), "{}", "nguoi.sua").andExpect(status().isBadRequest());
        send(post(g + "/clone"), "{\"name\": \"" + graph.name() + "_b\", \"load_data\": 0}", "quan.tri")
                .andExpect(status().isOk());
        for (String name : new String[] {graph.name(), graph.name() + "_b"}) {
            send(get(space + "/graphs/" + name + "/variables"), null, "nguoi.xem")
                    .andExpect(jsonPath("$.data['nguồn']['năm'][1]").value(2026))
                    .andExpect(jsonPath("$.data['đủ']").value(true));
        }
        send(delete(one + "đủ"), null, "nguoi.sua").andExpect(status().isOk());
        send(get(one + "đủ"), null, "nguoi.xem").andExpect(status().isNotFound());
    }

    private ResultActions log(String query) throws Exception {
        return send(get(API + "/operations/audit?page_size=50&" + query), null, "admin")
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName(
            "OPS-3: đối tượng trong nhật ký là tên người dùng đặt, kể cả khi địa chỉ chỉ có mã số và thứ đó đã bị xóa")
    void auditNames() throws Exception {
        String saved = g + "/gremlin-collections";
        ResultActions made = send(
                        post(saved),
                        "{\"name\": \"Ai quen An\", \"content\": \"g.V('an')\", \"type\": \"GREMLIN\"}",
                        "nguoi.sua")
                .andExpect(status().isOk());
        send(
                        delete(saved + "/"
                                + JsonPath.read(
                                        made.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8),
                                        "$.data.id")),
                        null,
                        "nguoi.sua")
                .andExpect(status().isOk());
        for (String action : List.of("Lưu câu hay dùng", "Xóa câu đã lưu")) {
            log("graph=" + graph.name() + "&action=" + action)
                    .andExpect(jsonPath("$.data.records[0].target").value("Ai quen An"));
        }
        send(delete(saved + "/999999"), null, "nguoi.sua").andExpect(status().isNotFound());
        log("graph=" + graph.name() + "&failed=true&action=Xóa câu đã lưu")
                .andExpect(jsonPath("$.data.records[0].target").value("999999"));
    }

    @Test
    @DisplayName("OPS-3: nhật ký ghi ai làm gì ở đâu, được hay không; không ghi nội dung, không ghi việc chỉ xem")
    void audit() throws Exception {
        send(post(g + "/cypher"), "{\"content\": \"CREATE (:`người` {id: 'bí-mật'})\"}", "nguoi.sua");
        send(post(g + "/clear"), null, "nguoi.sua").andExpect(status().isForbidden());
        send(put(g), "{\"nickname\": \"Tên mới\"}", "quan.tri").andExpect(status().isOk());
        send(get(g + "/get"), null, "quan.tri").andExpect(status().isOk());

        ResultActions all = log("graph=" + graph.name());
        assertThat(JsonPath.<List<String>>read(
                        all.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8),
                        "$.data.records[*].action"))
                .contains("Đổi tên đồ thị", "Xóa trắng đồ thị")
                .allSatisfy(name -> assertThat(name).isNotBlank());
        assertThat(all.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("bí-mật");
        log("graph=" + graph.name() + "&failed=true")
                .andExpect(jsonPath("$.data.records[0].username").value("nguoi.sua"))
                .andExpect(jsonPath("$.data.records[0].action").value("Xóa trắng đồ thị"))
                .andExpect(jsonPath("$.data.records[0].status").value(403))
                .andExpect(jsonPath("$.data.records[0].space").value("DEFAULT"));
        log("graph=" + graph.name() + "&action=Đổi tên đồ thị&username=quan.tri")
                .andExpect(jsonPath("$.data.total").value(1));
        log("graph=" + graph.name() + "&to=" + LocalDate.now().minusDays(1))
                .andExpect(jsonPath("$.data.total").value(0));
        log("graph=" + graph.name() + "&from=" + LocalDate.now()).andExpect(jsonPath("$.data.total", greaterThan(1)));

        // Người dùng chỉ biết tên hiển thị, và thường chỉ gõ một phần.
        log("graph=" + graph.name() + "&username=TRI&failed=false&action=Đổi tên đồ thị")
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].place").value("Mặc định / Tên mới"));
        log("graph=ten moi&username=quan.tri")
                .andExpect(jsonPath("$.data.records[0].graph").value(graph.name()));
        log("space=mac dinh&graph=" + graph.name() + "&username=quan.tri")
                .andExpect(jsonPath("$.data.total").value(1));
        log("space=khong-co&graph=" + graph.name())
                .andExpect(jsonPath("$.data.total").value(0));
        lifecycle.delete(graph);
        log("graph=" + graph.name() + "&username=quan.tri")
                .andExpect(jsonPath("$.data.records[0].place").value("Mặc định / " + graph.name()));

        send(get(API + "/operations/audit/actions"), null, "admin")
                .andExpect(jsonPath("$.data", hasItem("Đổi tên đồ thị")))
                .andExpect(jsonPath("$.data", not(hasItem(""))));

        web.perform(post(API + "/auth/login")
                        .contentType("application/json")
                        .content("{\"user_name\": \"ke.la\", \"user_password\": \"sai-hoàn-toàn\"}"))
                .andExpect(status().is4xxClientError());
        ResultActions login = log("username=ke.la")
                .andExpect(jsonPath("$.data.records[0].action").value("Đăng nhập"));
        assertThat(login.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("sai-hoàn-toàn");
        send(get(API + "/operations/audit"), null, "quan.tri").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("OPS-3: dòng nhật ký quá hạn thì được xóa")
    void auditExpires() {
        AuditEntry old = entries.save(new AuditEntry(
                null, LocalDateTime.now().minusDays(91), "an", "::1", "Việc cũ", null, null, null, 200, 1));
        AuditEntry recent = entries.save(new AuditEntry(
                null, LocalDateTime.now().minusDays(89), "an", "::1", "Việc mới", null, null, null, 200, 1));
        audit.deleteOld();
        assertThat(entries.existsById(old.id())).isFalse();
        assertThat(entries.existsById(recent.id())).isTrue();
    }

    @Test
    @DisplayName("OPS-4: sắp hết bộ nhớ thì dọn rác, vẫn đầy thì yêu cầu mới bị từ "
            + "chối bằng mã 429, quản trị vẫn vào xem được")
    void memory() throws Exception {
        try {
            memory.collected(0.95);
            send(post(g + "/cypher"), "{\"content\": \"RETURN 1\"}", "nguoi.sua")
                    .andExpect(status().isOk());
            // Vừa dọn kỹ xong mà vẫn đầy thì mới từ chối. Lần dọn đó báo số thật hơi trễ, có thể đè lên số giả, nên thử
            // lại vài lần.
            ResultActions refused = null;
            for (int i = 0;
                    i < 100
                            && (refused == null
                                    || refused.andReturn().getResponse().getStatus() == 200);
                    i++) {
                memory.collected(0.95);
                refused = send(post(g + "/cypher"), "{\"content\": \"RETURN 1\"}", "nguoi.sua");
            }
            refused.andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.message", containsString("sắp hết bộ nhớ")));
            memory.collected(0.95);
            send(get(API + "/operations/overview"), null, "admin").andExpect(status().isOk());
            web.perform(get(API + "/config")).andExpect(status().isOk());
        } finally {
            memory.collected(0.5);
        }
        send(post(g + "/cypher"), "{\"content\": \"RETURN 1\"}", "nguoi.sua").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Quản trị thấy câu đang chạy và dừng được nó")
    void running() throws Exception {
        String text = "UNWIND range(1, 100000) AS a UNWIND range(1, 100000) AS b RETURN count(b)";
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            long start = System.nanoTime();
            Future<ResultActions> query =
                    thread.submit(() -> send(post(g + "/cypher"), "{\"content\": \"" + text + "\"}", "nguoi.sua"));
            List<Map<String, Object>> found = List.of();
            for (int i = 0; i < 500 && found.isEmpty(); i++) {
                Thread.sleep(10);
                found = read(
                        send(get(API + "/operations/running"), null, "admin"),
                        "$.data[?(@.graph == '" + graph.name() + "')]");
            }
            assertThat(found).hasSize(1);
            assertThat(found.getFirst())
                    .containsEntry("username", "nguoi.sua")
                    .containsEntry("content", text)
                    .containsEntry("background", false);
            String one = API + "/operations/running/" + found.getFirst().get("id");
            send(delete(one), null, "quan.tri").andExpect(status().isForbidden());
            send(delete(one), null, "admin").andExpect(status().isOk());
            query.get()
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message", containsString("đã dừng câu này")));
            assertThat(System.nanoTime() - start).isLessThan(15_000_000_000L);
            send(delete(one), null, "admin").andExpect(status().isNotFound());
        }
    }

    @Test
    @DisplayName("OPS-9: câu tốn thời gian được gộp theo dạng, có số lần chạy, số lần "
            + "hỏng, số đã đọc và nguyên văn lần lâu nhất")
    void costlyQueries() throws Exception {
        for (String id : new String[] {"an", "binh"}) {
            send(post(g + "/cypher"), "{\"content\": \"MATCH (n) WHERE id(n) = '" + id + "' RETURN n\"}", "nguoi.sua")
                    .andExpect(status().isOk());
        }
        send(post(g + "/cypher"), "{\"content\": \"MATCH (n) WHERE id(n) = 'an' RETURN 1 / 0\"}", "nguoi.sua")
                .andExpect(status().isBadRequest());
        ResultActions task = send(
                post(g + "/cypher/async-task"),
                "{\"content\": \"MATCH (n) WHERE id(n) = 'an' RETURN n\"}",
                "nguoi.xem");
        finish(graph.name(), read(task, "$.data.task_id"), "nguoi.xem");

        String costly = API + "/operations/queries/costly";
        List<Map<String, Object>> found = read(
                send(get(costly), null, "admin").andExpect(status().isOk()),
                "$.data[?(@.graph == '" + graph.name() + "')]");
        assertThat(found).hasSize(2);
        Map<String, Object> read = found.stream()
                .filter(one -> one.get("shape").equals("MATCH (n) WHERE id(n) = ? RETURN n"))
                .findFirst()
                .orElseThrow();
        assertThat(read)
                .containsEntry("times", 3)
                .containsEntry("failed", 0)
                .containsEntry("reads", 1)
                .containsEntry("language", "CYPHER")
                .containsEntry("place", "Mặc định / " + graph.name());
        assertThat((String) read.get("sample")).startsWith("MATCH (n) WHERE id(n) = '");
        assertThat((int) read.get("longest")).isGreaterThanOrEqualTo((int) read.get("average"));
        assertThat((int) read.get("total")).isGreaterThanOrEqualTo((int) read.get("longest"));
        Map<String, Object> broken =
                found.stream().filter(one -> one != read).findFirst().orElseThrow();
        assertThat(broken).containsEntry("times", 1).containsEntry("failed", 1);

        send(get(costly + "?hours=0"), null, "admin").andExpect(status().isBadRequest());
        lifecycle.delete(graph);
        assertThat((List<?>) read(send(get(costly), null, "admin"), "$.data[?(@.graph == '" + graph.name() + "')]"))
                .isEmpty();
    }

    @Test
    @DisplayName(
            "Màn hình giám sát: số liệu máy chủ, dung lượng từng đồ thị, tác vụ của mọi đồ thị, số liệu cho Prometheus")
    void overview() throws Exception {
        metricsRecorder.record();
        send(get(API + "/operations/overview"), null, "admin")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.heap", greaterThan(1000)))
                .andExpect(jsonPath("$.data.disk.free").isNumber())
                .andExpect(jsonPath("$.data.database.alive").value(true))
                .andExpect(jsonPath("$.data.samples[0].requests").isNumber())
                .andExpect(jsonPath("$.data.tasks.SUCCESS").isNumber());
        send(get(API + "/operations/graphs?query=" + graph.name()), null, "admin")
                .andExpect(jsonPath("$.data.records[0].vertices").value(1))
                .andExpect(jsonPath("$.data.records[0].bytes", greaterThan(0)));
        send(get(API + "/operations/tasks"), null, "admin").andExpect(status().isOk());
        send(post(g + "/cypher/async-task"), "{\"content\": \"RETURN 1 / 0\"}", "nguoi.sua")
                .andExpect(status().isOk());
        String mine = "$.data[?(@.graph == '" + graph.name() + "')]";
        List<Map<String, Object>> failed = List.of();
        for (int i = 0; i < 500 && failed.isEmpty(); i++) {
            Thread.sleep(20);
            failed = read(
                    send(get(API + "/operations/tasks/failed"), null, "admin").andExpect(status().isOk()), mine);
        }
        assertThat(failed).hasSize(1);
        assertThat(failed.getFirst())
                .containsEntry("creator", "nguoi.sua")
                .containsEntry("place", "Mặc định / " + graph.name());
        assertThat((String) failed.getFirst().get("problem")).isNotBlank();
        for (String path : new String[] {"overview", "graphs", "tasks", "tasks/failed", "running", "queries/costly"}) {
            send(get(API + "/operations/" + path), null, "quan.tri").andExpect(status().isForbidden());
        }
        send(get("/actuator/prometheus"), null, "quan.tri").andExpect(status().isForbidden());
        String numbers = send(get("/actuator/prometheus"), null, "admin")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(numbers).contains("jvm_memory_used_bytes", "http_server_requests_seconds_count");
        web.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        web.perform(get("/actuator/env")).andExpect(status().is4xxClientError());
    }
}

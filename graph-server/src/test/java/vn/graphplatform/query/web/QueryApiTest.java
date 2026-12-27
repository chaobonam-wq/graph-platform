package vn.graphplatform.query.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.RunningWork;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Trang phân tích gửi gì thì ở đây gửi đúng như vậy. */
@AppTest
class QueryApiTest {
    @Autowired
    MockMvc web;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    JdbcClient sql;

    @Autowired
    RunningWork running;

    private Graph graph;
    private String g;

    @Autowired
    People people;

    @BeforeEach
    void create() {
        people.add("khac", "DEFAULT", "Người xem");
        graph = lifecycle.create("DEFAULT", "q" + UUID.randomUUID().toString().substring(0, 8), null, null);
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.vertexLabel('người').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                """);
        g = "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String name) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(name)));
    }

    private ResultActions ok(MockHttpServletRequestBuilder request, String body) throws Exception {
        return send(request, body, "admin")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));
    }

    private static String content(String text) {
        return "{\"content\": \"" + text + "\"}";
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private ResultActions history(int type, String name) throws Exception {
        return send(
                get(g + "/execute-histories")
                        .param("type", "" + type)
                        .param("page_no", "1")
                        .param("page_size", "10"),
                null,
                name);
    }

    @Test
    @DisplayName("Chạy Gremlin và Cypher ngay: ba dạng kết quả, câu sai trả 400 kèm lý do, và lần nào cũng vào lịch sử")
    void runNow() throws Exception {
        ok(post(g + "/cypher"), content("CREATE (:người {tên: 'An'})-[:quen]->(:người {tên: 'Bình'})"))
                .andExpect(jsonPath("$.data.table_view.header[0]").value("Đỉnh thêm"))
                .andExpect(jsonPath("$.data.json_view.data[0]['Đỉnh thêm']").value(2));
        ok(post(g + "/gremlin-query"), content("g.V().out('quen')"))
                .andExpect(jsonPath("$.data.json_view.data[0].id").value("1:Bình"))
                .andExpect(jsonPath("$.data.graph_view.vertices").value(hasSize(1)))
                .andExpect(jsonPath("$.data.table_view.header").value(contains("id", "label", "tên")))
                .andExpect(jsonPath("$.data.result_truncated").value(false))
                .andExpect(jsonPath("$.data.graph_edge_limit").value(500));
        ok(post(g + "/cypher"), content("MATCH p = (a)-[:quen]->(b) RETURN p, a.tên AS tên"))
                .andExpect(jsonPath("$.data.graph_view.edges").value(hasSize(1)))
                .andExpect(jsonPath("$.data.graph_view.vertices").value(hasSize(2)))
                .andExpect(jsonPath("$.data.table_view.rows[0]['tên']").value("An"));
        send(post(g + "/cypher"), content("MATCH (n) RETUR n"), "admin")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("dòng 1, ký tự 11")));
        send(post(g + "/gremlin-query"), content("g.V().foo()"), "admin").andExpect(status().isBadRequest());
        for (String empty : new String[] {"{}", content("  "), content("x".repeat(20_001))}) {
            send(post(g + "/gremlin-query"), empty, "admin").andExpect(status().isBadRequest());
        }

        history(7, "admin")
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.records[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.records[0].failure_reason").value(containsString("ký tự 11")))
                .andExpect(jsonPath("$.data.records[1].status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.records[1].type").value("CYPHER"))
                .andExpect(jsonPath("$.data.records[1].duration").isNumber());
        history(6, "admin")
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[1].content").value("g.V().out('quen')"));
        history(6, "khac")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        history(5, "admin").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("QRY-11: xem trước cách chạy thì không chạy câu và không vào lịch sử; đo từng bước thì chạy thật")
    void plan() throws Exception {
        String create = "CREATE (:người {tên: 'An'})";
        ok(post(g + "/cypher/explain"), content(create))
                .andExpect(jsonPath("$.data.plan_view.measured").value(false))
                .andExpect(jsonPath("$.data.plan_view.steps[0].operator").isNotEmpty());
        ok(post(g + "/cypher/explain"), content(" profile " + create))
                .andExpect(jsonPath("$.data.plan_view.measured").value(false));
        history(7, "admin").andExpect(jsonPath("$.data.total").value(0));
        ok(post(g + "/cypher"), content("PROFILE " + create))
                .andExpect(jsonPath("$.data.plan_view.measured").value(true))
                .andExpect(jsonPath("$.data.plan_view.steps[0].micros").isNumber());
        ok(post(g + "/cypher"), content("MATCH (n) RETURN count(n) AS n"))
                .andExpect(jsonPath("$.data.table_view.rows[0].n").value(1))
                .andExpect(jsonPath("$.data.plan_view").doesNotExist());
        history(7, "admin").andExpect(jsonPath("$.data.total").value(2));
        send(post(g + "/cypher/explain"), content("MATCH (n) RETUR n"), "admin").andExpect(status().isBadRequest());
        send(post(g + "/cypher/explain"), content(create), "khac").andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("QRY-6: chạy ở nền: có tác vụ, xem được kết quả, lịch sử theo kịp trạng thái, hủy được")
    void runLater() throws Exception {
        int task = read(ok(post(g + "/gremlin-query/async-task"), content("g.inject(1, 2)")), "$.data.task_id");
        int wrong = read(ok(post(g + "/cypher/async-task"), content("MATCH (n) RETURN m")), "$.data.task_id");
        int endless = read(
                ok(post(g + "/gremlin-query/async-task"), content("g.inject(1).repeat(__.identity()).until(__.is(2))")),
                "$.data.task_id");
        await(task);
        await(wrong);
        ok(get(g + "/async-tasks/" + task), null)
                .andExpect(jsonPath("$.data.task_status").value("success"))
                .andExpect(jsonPath("$.data.task_type").value("gremlin"))
                .andExpect(jsonPath("$.data.task_result").value(containsString("[1,2]")));
        ok(get(g + "/async-tasks/" + wrong), null)
                .andExpect(jsonPath("$.data.task_status").value("failed"));
        ok(get(g + "/async-tasks").param("content", "#" + task), null)
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(task));
        ok(get(g + "/async-tasks").param("content", "(N) return m"), null)
                .andExpect(jsonPath("$.data.total").value(1));
        ok(get(g + "/async-tasks").param("content", "_"), null)
                .andExpect(jsonPath("$.data.total").value(1));
        history(7, "admin")
                .andExpect(jsonPath("$.data.records[0].status").value("ASYNC_TASK_FAILED"))
                .andExpect(jsonPath("$.data.records[0].type").value("CYPHER_ASYNC"))
                .andExpect(jsonPath("$.data.records[0].failure_reason").value(containsString("Chưa có biến 'm'")));
        history(6, "admin")
                .andExpect(jsonPath("$.data.records[0].status").value("ASYNC_TASK_RUNNING"))
                .andExpect(jsonPath("$.data.records[1].status").value("ASYNC_TASK_SUCCESS"))
                .andExpect(jsonPath("$.data.records[1].task_id").value(task));

        ok(post(g + "/async-tasks/cancel/" + endless), null);
        history(6, "admin").andExpect(jsonPath("$.data.records[0].status").value("ASYNC_TASK_CANCELLED"));
        // Vòng lặp này nằm trong TinkerPop và không đọc gì, nên phải có ai ngắt thì mới dừng.
        long start = System.nanoTime();
        while (running.list().stream().anyMatch(work -> work.graph().equals(graph.name()))) {
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(10));
            Thread.sleep(50);
        }
    }

    private void await(int task) throws Exception {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!((String) read(ok(get(g + "/async-tasks/" + task), null), "$.data.task_status"))
                .matches("success|failed")) {
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    @Test
    @DisplayName("QRY-8: lịch sử chỉ giữ 500 lần gần nhất của mỗi người, và mất cùng với đồ thị")
    void trimmed() throws Exception {
        sql.sql("insert into query_history (graph_id, username, language, content, status, duration, created_at) "
                        + "select ?, 'admin', 'GREMLIN', 'g.V()', 'SUCCESS', 1, current_timestamp "
                        + "from (values (1)) a(x), "
                        + "(select row_number() over () n from information_schema.columns limit 510) b")
                .param(graph.id())
                .update();
        ok(post(g + "/gremlin-query"), content("g.V().count()"));
        history(6, "admin")
                .andExpect(jsonPath("$.data.total").value(500))
                .andExpect(jsonPath("$.data.records[0].content").value("g.V().count()"));
        ok(post(g + "/gremlin-collections"), "{\"name\": \"a\", \"content\": \"g.V()\", \"type\": \"GREMLIN\"}");
        lifecycle.delete(graph);
        for (String table : new String[] {"query_history", "saved_query"}) {
            assertThat(sql.sql("select count(*) from " + table + " where graph_id = ?")
                            .param(graph.id())
                            .query(Long.class)
                            .single())
                    .isZero();
        }
    }

    @Test
    @DisplayName("QRY-8: câu hay dùng: lưu, tìm, sắp xếp, sửa, xóa; tên không trùng; người khác không thấy")
    void saved() throws Exception {
        String saved = g + "/gremlin-collections";
        int first = read(
                ok(post(saved), "{\"name\": \"Đếm\", \"content\": \"g.V().count()\", \"type\": \"GREMLIN\"}"),
                "$.data.id");
        ok(post(saved), "{\"name\": \"bạn bè\", \"content\": \"g.V().out('quen')\", \"type\": \"GREMLIN\"}");
        ok(post(saved), "{\"name\": \"Đếm\", \"content\": \"MATCH (n) RETURN count(n)\", \"type\": \"CYPHER\"}");
        for (String wrong : new String[] {
            "{\"name\": \"Đếm\", \"content\": \"x\", \"type\": \"GREMLIN\"}",
            "{\"name\": \" \", \"content\": \"x\", \"type\": \"GREMLIN\"}",
            "{\"name\": \"y\", \"content\": \"\", \"type\": \"GREMLIN\"}",
            "{\"name\": \"y\", \"content\": \"x\"}",
            "{\"name\": \"" + "y".repeat(49) + "\", \"content\": \"x\", \"type\": \"GREMLIN\"}"
        }) {
            send(post(saved), wrong, "admin").andExpect(status().isBadRequest());
        }
        ok(get(saved).param("type", "GREMLIN").param("time_order", "desc"), null)
                .andExpect(jsonPath("$.data.records[*].name").value(contains("bạn bè", "Đếm")));
        ok(get(saved).param("type", "GREMLIN").param("time_order", "asc"), null)
                .andExpect(jsonPath("$.data.records[0].name").value("Đếm"));
        ok(get(saved).param("type", "GREMLIN").param("name_order", "asc"), null)
                .andExpect(jsonPath("$.data.records[0].name").value("bạn bè"));
        ok(get(saved).param("type", "GREMLIN").param("content", "quen"), null)
                .andExpect(jsonPath("$.data.records[*].name").value(contains("bạn bè")));
        ok(put(saved + "/" + first), "{\"name\": \"Đếm hết\", \"content\": \"g.E().count()\", \"type\": \"GREMLIN\"}")
                .andExpect(jsonPath("$.data.content").value("g.E().count()"));
        send(put(saved + "/" + first), "{\"name\": \"x\", \"content\": \"x\", \"type\": \"GREMLIN\"}", "khac")
                .andExpect(status().isNotFound());
        send(delete(saved + "/" + first), null, "khac").andExpect(status().isNotFound());
        ok(delete(saved + "/" + first), null);
        ok(get(saved).param("type", "GREMLIN"), null)
                .andExpect(jsonPath("$.data.total").value(1));
    }
}

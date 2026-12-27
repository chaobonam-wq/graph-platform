package vn.graphplatform.algorithm.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Trang thuật toán gửi gì thì ở đây gửi đúng như vậy. */
@AppTest
class AlgorithmApiTest {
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
    AlgorithmResults results;

    private Graph graph;
    private String g;

    /** An → Bình → Chi → An, Dung → An, và Em đứng một mình. */
    @BeforeEach
    void create() {
        graph = lifecycle.create("DEFAULT", "a" + UUID.randomUUID().toString().substring(0, 8), null, null);
        schemas.run(graph, """
                schema.propertyKey('tuổi').asInt().create();
                schema.vertexLabel('người').useCustomizeStringId().properties('tuổi').nullableKeys('tuổi').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                """);
        data.write(graph, editor -> {
            for (String name : List.of("An", "Bình", "Chi", "Dung", "Em")) {
                editor.addVertex("người", name, Map.of("tuổi", 20));
            }
            for (String pair : List.of("An-Bình", "Bình-Chi", "Chi-An", "Dung-An")) {
                editor.addEdge("quen", pair.split("-")[0], pair.split("-")[1], Map.of());
            }
            return null;
        });
        g = "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as("admin")));
    }

    private ResultActions ok(MockHttpServletRequestBuilder request, String body) throws Exception {
        return send(request, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private int start(String algorithm, String params) throws Exception {
        int id = read(ok(post(g + "/algorithms/olap/" + algorithm), params), "$.data.task_id");
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!((String) read(ok(get(g + "/algorithms/olap/" + id), null), "$.data.status"))
                .matches("SUCCESS|FAILED")) {
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(20);
        }
        return id;
    }

    @Test
    @DisplayName("Gõ tên thay cho ID thì vẫn chạy, còn hai đỉnh trùng tên thì phải chọn")
    void understandsNames() throws Exception {
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.vertexLabel('công ty').properties('tên').primaryKeys('tên').create();
                schema.vertexLabel('chi nhánh').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('ở').link('người', 'công ty').create();
                """);
        data.write(graph, editor -> {
            Object company =
                    editor.addVertex("công ty", null, Map.of("tên", "Sao Mai")).id();
            editor.addVertex("công ty", null, Map.of("tên", "Núi Đỏ"));
            editor.addVertex("chi nhánh", null, Map.of("tên", "Núi Đỏ"));
            return editor.addEdge("ở", "An", company, Map.of());
        });
        ok(
                        post(g + "/algorithms/oltp/shortestPath"),
                        "{\"source\": \"Bình\", \"target\": \"sao mai\", \"max_depth\": 5}")
                .andExpect(jsonPath("$.data.paths[0].length()").value(3));
        ok(
                        post(g + "/algorithms/oltp/egonet"),
                        "{\"sources\": [\"Sao Mai\", \"Em\"], \"max_depth\": 1, \"steps\": {\"direction\": \"both\"}}")
                .andExpect(jsonPath("$.data.graph_view.vertices").value(hasSize(3)));
        int id = start("sssp", "{\"sssp.source\": \"Sao Mai\"}");
        ok(get(g + "/algorithms/olap/" + id), null)
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.params['sssp.source']").value(containsString(":Sao Mai")));
        int ranks = start("pagerank", "{}");
        // Bảng xếp hạng lọc theo loại đỉnh: thứ tự giữ nguyên, trang sau nối tiếp trang trước.
        ok(get(g + "/algorithms/olap/" + ranks + "/rows").param("label", "công ty"), null)
                .andExpect(jsonPath("$.data.page.total").value(2))
                .andExpect(jsonPath("$.data.page.records[*].vertex")
                        .value(contains(containsString(":Sao Mai"), containsString(":Núi Đỏ"))));
        ok(
                        get(g + "/algorithms/olap/" + ranks + "/rows")
                                .param("label", "công ty")
                                .param("page_size", "1"),
                        null)
                .andExpect(jsonPath("$.data.page.total").value(2))
                .andExpect(jsonPath("$.data.page.records").value(hasSize(1)));
        ok(
                        get(g + "/algorithms/olap/" + ranks + "/rows")
                                .param("label", "công ty")
                                .param("page_size", "1")
                                .param("page_no", "2"),
                        null)
                .andExpect(jsonPath("$.data.page.records[0].vertex").value(containsString(":Núi Đỏ")));
        send(get(g + "/algorithms/olap/" + ranks + "/rows").param("label", "lạ"), null)
                .andExpect(status().isNotFound());
        send(post(g + "/algorithms/oltp/shortestPath"), "{\"source\": \"Núi Đỏ\", \"target\": \"An\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Có 2 đỉnh tên 'Núi Đỏ'")));
        send(post(g + "/algorithms/oltp/shortestPath"), "{\"source\": \"Sao\", \"target\": \"An\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Thuật toán đi từ vài đỉnh: có kết quả, có hình, có trong lịch sử")
    void local() throws Exception {
        ok(
                        post(g + "/algorithms/oltp/shortestPath"),
                        "{\"source\": \"Dung\", \"target\": \"Chi\", \"direction\": \"OUT\", \"max_depth\": 5}")
                .andExpect(jsonPath("$.data.paths[0]").value(contains("Dung", "An", "Bình", "Chi")))
                .andExpect(jsonPath("$.data.graph_view.edges").value(hasSize(3)));
        send(post(g + "/algorithms/oltp/shortestPath"), "{\"source\": \"Dung\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chưa nhập 'target'"));
        send(post(g + "/algorithms/oltp/nope"), "{}").andExpect(status().isNotFound());
        ok(get(g + "/execute-histories").param("type", "1"), null)
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.records[1].type").value("ALGORITHM"))
                .andExpect(
                        jsonPath("$.data.records[1].content").value(containsString("\"algorithm\":\"shortestPath\"")));
    }

    @Test
    @DisplayName("ALG-2: thuật toán toàn đồ thị chạy nền, xem được tóm tắt, từng trang kèm hình, và tải về")
    void global() throws Exception {
        int id = start("pagerank", "{\"compute.max_step\": \"50\"}");
        ok(get(g + "/algorithms/olap/" + id), null)
                .andExpect(jsonPath("$.data.algorithm").value("pagerank"))
                .andExpect(jsonPath("$.data.params['compute.max_step']").value("50"))
                .andExpect(jsonPath("$.data.rows").value(5))
                .andExpect(jsonPath("$.data.on_vertices").value(true))
                .andExpect(jsonPath("$.data.progress").value(100))
                .andExpect(jsonPath("$.data.summary.converged").exists());
        ok(get(g + "/algorithms/olap/" + id + "/rows").param("page_no", "1").param("page_size", "2"), null)
                .andExpect(jsonPath("$.data.page.total").value(5))
                .andExpect(jsonPath("$.data.page.records").value(hasSize(2)))
                .andExpect(jsonPath("$.data.page.records[0].vertex").value("An"))
                .andExpect(jsonPath("$.data.page.records[0].value").isNumber())
                .andExpect(jsonPath("$.data.graph_view.vertices").value(hasSize(2)))
                .andExpect(jsonPath("$.data.graph_view.edges").value(hasSize(1)));
        send(get(g + "/algorithms/olap/" + id + "/rows").param("page_size", "-1"), null)
                .andExpect(status().isBadRequest());

        int cycles = start("cycle_detection", "{}");
        send(get(g + "/algorithms/olap/" + cycles + "/rows").param("label", "người"), null)
                .andExpect(status().isBadRequest());
        ok(get(g + "/algorithms/olap/" + cycles + "/rows"), null)
                .andExpect(jsonPath("$.data.page.records[0].value").value(contains("An", "Bình", "Chi")))
                .andExpect(jsonPath("$.data.graph_view.edges").value(hasSize(3)));
        MvcResult download =
                send(get(g + "/algorithms/olap/" + cycles + "/csv"), null).andReturn();
        assertThat(web.perform(asyncDispatch(download))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("\uFEFF\"Các đỉnh\"\r\n\"An\",\"Bình\",\"Chi\"\r\n");
        download = send(get(g + "/algorithms/olap/" + id + "/csv"), null).andReturn();
        assertThat(web.perform(asyncDispatch(download))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8))
                .startsWith("\uFEFF\"ID\",\"Tên\",\"Loại\",\"Kết quả\"\r\n\"An\",\"An\",\"người\",\"0.");

        int wrong = start("sssp", "{\"sssp.source\": \"Ai\"}");
        ok(get(g + "/algorithms/olap/" + wrong), null)
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.message").value("Không có đỉnh 'Ai' ở 'sssp.source'"));
        send(post(g + "/algorithms/olap/nope"), "{}").andExpect(status().isNotFound());
        ok(get(g + "/algorithms/olap"), null)
                .andExpect(
                        jsonPath("$.data.records[*].algorithm").value(contains("sssp", "cycle_detection", "pagerank")));
        ok(get(g + "/execute-histories").param("type", "1"), null)
                .andExpect(jsonPath("$.data.records[0].status").value("ASYNC_TASK_FAILED"))
                .andExpect(jsonPath("$.data.records[1].status").value("ASYNC_TASK_SUCCESS"));

        ok(delete(g + "/async-tasks").param("ids", id + "," + cycles), null);
        send(get(g + "/algorithms/olap/" + id + "/rows"), null).andExpect(status().isNotFound());
        CurrentUser.asSystem(() -> {
            assertThat(results.find(graph, id)).isNull();
            assertThat(results.rows(graph, cycles, 0, 10)).isEmpty();
            return null;
        });
    }

    @Test
    @DisplayName("ALG-6: bật hiện kết quả thì đỉnh có thêm thuộc tính ~tên thuật toán, dùng được trong câu hỏi, "
            + "và không bị lưu lẫn vào đỉnh")
    void onVertices() throws Exception {
        start("degree", "{\"degree.direction\": \"in\"}");
        String cypher = "{\"content\": \"MATCH (n) WHERE n.`~degree` >= 1 RETURN n.`~degree` "
                + "AS d, id(n) AS id ORDER BY d DESC, id\"}";
        ok(get(g + "/graph_read_mode"), null)
                .andExpect(jsonPath("$.data.status").value("1"));
        ok(post(g + "/cypher"), cypher)
                .andExpect(jsonPath("$.data.table_view.rows").value(hasSize(0)));

        ok(put(g + "/graph_read_mode"), "0");
        ok(get(g + "/graph_read_mode"), null)
                .andExpect(jsonPath("$.data.status").value("0"));
        ok(post(g + "/cypher"), cypher)
                .andExpect(jsonPath("$.data.table_view.rows[*].id").value(contains("An", "Bình", "Chi")))
                .andExpect(jsonPath("$.data.table_view.rows[0].d").value(2));
        ok(post(g + "/gremlin-query"), "{\"content\": \"g.V().has('~degree', 2).values('~degree')\"}")
                .andExpect(jsonPath("$.data.json_view.data").value(contains(2)));
        ok(get(g + "/vertex").param("label", "người").param("id", "An"), null)
                .andExpect(jsonPath("$.data.properties['~degree']").value(2));

        ok(put(g + "/vertex"), "{\"id\": \"An\", \"label\": \"người\", \"properties\": {\"tuổi\": 30, \"~degree\": 9}}")
                .andExpect(jsonPath("$.data.vertices[0].properties['tuổi']").value(30))
                .andExpect(jsonPath("$.data.vertices[0].properties['~degree']").value(2));
        ok(post(g + "/cypher"), "{\"content\": \"MATCH (n) WHERE id(n) = 'Bình' SET n.tuổi = 31 RETURN n\"}");
        ok(
                        post(g + "/cypher"),
                        "{\"content\": \"MATCH (n) WHERE id(n) = 'Bình' SET n = {tuổi: 31} RETURN n.tuổi AS t\"}")
                .andExpect(jsonPath("$.data.table_view.rows[0].t").value(31));
        ok(
                        post(g + "/cypher"),
                        "{\"content\": \"MATCH (n), (m) WHERE id(n) = 'Bình' AND id(m) "
                                + "= 'Bình' SET n += m RETURN n.tuổi AS t\"}")
                .andExpect(jsonPath("$.data.table_view.rows[0].t").value(31));

        send(post(g + "/cypher"), "{\"content\": \"MATCH (n) SET n.`~degree` = 1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("là kết quả của thuật toán")));

        start("degree", "{\"degree.direction\": \"out\"}");
        ok(get(g + "/vertex").param("label", "người").param("id", "Em"), null)
                .andExpect(jsonPath("$.data.properties['~degree']").value(0));
        ok(put(g + "/graph_read_mode"), "1");
        for (String name : List.of("An", "Bình")) {
            ok(get(g + "/vertex").param("label", "người").param("id", name), null)
                    .andExpect(jsonPath("$.data.properties['~degree']").doesNotExist())
                    .andExpect(jsonPath("$.data.properties['tuổi']").isNumber());
        }
    }

    @Test
    @DisplayName("ALG-5: chưa công bố kết quả thì không đọc được cả dòng lẫn vị trí vector")
    void inProgressRowsArePrivate() {
        long id = 91;
        var row = new AlgorithmResults.Row("An", new byte[] {1, 2});
        results.save(graph, id, AlgorithmResults.VECTORS, false, List.of(row).iterator(), count -> {
            assertThat(results.find(graph, id)).isNull();
            assertThat(results.rows(graph, id, 0, 1)).isEmpty();
            assertThat(results.position(graph, id, "An")).isEqualTo(-1);
        });
        assertThat(results.rows(graph, id, 0, 1)).hasSize(1);
        assertThat(results.position(graph, id, "An")).isZero();
        results.delete(graph, id);
        assertThat(results.position(graph, id, "An")).isEqualTo(-1);
    }

    @Test
    @DisplayName("ALG-5: mỗi đồ thị chỉ giữ 20 kết quả mới nhất")
    void keepsNewest() throws Exception {
        int first = start("wcc", "{}");
        for (int i = 0; i < AlgorithmResults.KEEP; i++) {
            start("wcc", "{}");
        }
        ok(get(g + "/algorithms/olap/" + first), null)
                .andExpect(jsonPath("$.data.rows").doesNotExist())
                .andExpect(jsonPath("$.data.summary.groups").value(2));
        send(get(g + "/algorithms/olap/" + first + "/rows"), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("chỉ giữ 20 kết quả")));
        ok(get(g + "/algorithms/olap/" + (first + 1) + "/rows"), null)
                .andExpect(jsonPath("$.data.page.total").value(5));
    }
}

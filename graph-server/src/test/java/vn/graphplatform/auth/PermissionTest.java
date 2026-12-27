package vn.graphplatform.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Ai được làm gì, đi từ ngoài vào. */
@AppTest
class PermissionTest {
    private static final String API = "/api/v1.3";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    GraphSettings settings;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    private Graph graph;
    private String g;

    /** Nhân viên và phòng ban thì xem được, bảng lương thì không. */
    @BeforeEach
    void create() {
        graph = lifecycle.create("DEFAULT", "q" + UUID.randomUUID().toString().substring(0, 8), null, null);
        g = API + "/graphspaces/DEFAULT/graphs/" + graph.name();
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('số tiền').asInt().create();
                schema.vertexLabel('nhân viên').properties('tên').primaryKeys('tên').create();
                schema.vertexLabel('phòng').useCustomizeStringId().properties('tên').nullableKeys('tên').create();
                schema.vertexLabel('lương').useCustomizeStringId().properties('số tiền').create();
                schema.edgeLabel('thuộc').link('nhân viên', 'phòng').create();
                schema.edgeLabel('nhận').link('nhân viên', 'lương').properties('số tiền').create();
                schema.edgeLabel('quản lý').link('nhân viên', 'nhân viên').create();
                schema.indexLabel('theo_tiền').onV('lương').by('số tiền').range().create();
                """);
        data.write(graph, editor -> {
            editor.addVertex("nhân viên", null, Map.of("tên", "An"));
            editor.addVertex("nhân viên", null, Map.of("tên", "Bình"));
            editor.addVertex("phòng", "kt", Map.of("tên", "Kế toán"));
            editor.addVertex("lương", "l1", Map.of("số tiền", 5000));
            editor.addEdge("thuộc", "1:An", "kt", null);
            editor.addEdge("nhận", "1:An", "l1", Map.of("số tiền", 5000));
            return editor.addEdge("quản lý", "1:Bình", "1:An", null);
        });
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String name) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(name)));
    }

    private ResultActions run(String language, String text, String name) throws Exception {
        return send(post(g + "/" + language), "{\"content\": \"" + text + "\"}", name);
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private void expect(int code, String name, MockHttpServletRequestBuilder request, String body) throws Exception {
        String shown = name + " " + request.buildRequest(null).getMethod() + " "
                + request.buildRequest(null).getRequestURI();
        assertThat(send(request, body, name).andReturn().getResponse().getStatus())
                .as(shown)
                .isEqualTo(code);
    }

    @Test
    @DisplayName("AUT-18: thuộc tính bị giấu không lộ ra ở màn hình nào, người khác sửa thì nó còn nguyên, và "
            + "không ai ghi mò vào nó được")
    void hiddenProperty() throws Exception {
        schemas.run(graph, """
                schema.propertyKey('điện thoại').asText().create();
                schema.propertyKey('ghi chú').asText().create();
                schema.vertexLabel('khách').useCustomizeStringId().properties('tên', 'điện thoại', 'ghi chú').nullableKeys('ghi chú').create();
                schema.edgeLabel('gọi').link('khách', 'khách').properties('ghi chú', 'điện thoại').nullableKeys('ghi chú', 'điện thoại').create();
                schema.indexLabel('theo_số').onV('khách').by('điện thoại').secondary().create();
                """);
        data.write(graph, editor -> {
            editor.addVertex("khách", "k1", Map.of("tên", "Lan", "điện thoại", "0900000001"));
            editor.addVertex("khách", "k2", Map.of("tên", "Mai", "điện thoại", "0900000002"));
            return editor.addEdge("gọi", "k1", "k2", Map.of("điện thoại", "0900000002"));
        });
        people.limit("tong.dai", "DEFAULT", graph.name(), "wdx", null, null);
        people.hide("tong.dai", "DEFAULT", graph.name(), "[\"điện thoại\", \"tên\"]");

        // Không chỗ nào nhắc tới số điện thoại. Tên của nhân viên vẫn hiện vì nó nằm trong ID.
        for (String path : new String[] {
            "/preview",
            "/vertex?label=khách&id=k1",
            "/search?text=0900000001",
            "/search?text=Lan",
            "/schema/vertexlabels",
            "/schema/propertykeys",
            "/schema/groovy",
            "/statistics",
            "/export?label=khách",
            "/export?label=gọi&edges=true"
        }) {
            String seen = send(get(g + path), null, "tong.dai")
                    .andReturn()
                    .getResponse()
                    .getContentAsString(StandardCharsets.UTF_8);
            assertThat(seen).as(path).doesNotContain("điện thoại", "09000000", "theo_số", "Lan");
        }
        send(get(g + "/schema/vertexlabels/khách"), null, "tong.dai")
                .andExpect(jsonPath("$.data.properties[*].name").value(contains("ghi chú")));
        run("cypher", "MATCH (n:`nhân viên`) RETURN n.tên AS t ORDER BY t", "tong.dai")
                .andExpect(jsonPath("$.data.table_view.rows[*].t").value(contains("An", "Bình")));
        run("cypher", "MATCH (n:khách) WHERE n.`điện thoại` = '0900000001' RETURN n", "tong.dai")
                .andExpect(status().is4xxClientError());

        // Sửa phần mình thấy thì phần không thấy còn nguyên, kể cả khi ghi đè cả đỉnh hoặc cạnh.
        run("cypher", "MATCH (n:khách) WHERE id(n) = 'k1' SET n = {`ghi chú`: 'gọi lại'} RETURN n", "tong.dai")
                .andExpect(status().isOk());
        CurrentUser.as(
                "tong.dai",
                () -> data.write(graph, editor -> {
                    assertThat(editor.addVertex("khách", "k2", Map.of("ghi chú", "bận"))
                                    .properties())
                            .containsOnlyKeys("ghi chú");
                    assertThat(editor.addEdge("gọi", "k1", "k2", Map.of("ghi chú", "nhỡ"))
                                    .properties())
                            .containsOnlyKeys("ghi chú");
                    return null;
                }));
        CurrentUser.asSystem(() -> data.read(graph, view -> {
            assertThat(view.vertex("k1").properties())
                    .isEqualTo(Map.of("tên", "Lan", "điện thoại", "0900000001", "ghi chú", "gọi lại"));
            assertThat(view.vertex("k2").properties())
                    .isEqualTo(Map.of("tên", "Mai", "điện thoại", "0900000002", "ghi chú", "bận"));
            assertThat(view.edges("k1", Direction.OUT, List.of()).toList())
                    .singleElement()
                    .satisfies(edge -> assertThat(edge.properties())
                            .isEqualTo(Map.of("điện thoại", "0900000002", "ghi chú", "nhỡ")));
            // Chỉ mục cũng không bị hỏng theo.
            assertThat(view.vertices(Search.label("khách", new Condition("điện thoại", Operator.EQ, "0900000002")))
                            .map(Vertex::id))
                    .containsExactly("k2");
            return null;
        }));

        // Trong câu truy vấn, thuộc tính bị giấu giống hệt thuộc tính không có: câu báo lỗi cũng không xác nhận là nó
        // tồn tại.
        String wrong = "Chưa khai báo thuộc tính 'điện thoại'";
        run("cypher", "MATCH (n:khách) SET n.`điện thoại` = '1'", "tong.dai")
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.message").value(containsString(wrong)));
        run("cypher", "MATCH ()-[r:gọi]->() SET r.`điện thoại` = null", "tong.dai")
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.message").value(containsString(wrong)));
        // Gõ gần đúng cũng không được gợi ý ra tên đang bị giấu.
        run("cypher", "MATCH (n:khách) RETURN n.`dien thoai`", "tong.dai")
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.message").value(not(containsString("điện thoại"))));
        run("cypher", "MATCH (n:khách) RETURN n.`ghi chu`", "tong.dai")
                .andExpect(jsonPath("$.message").value(containsString("Tên gần giống: 'ghi chú'")));
        run("gremlin-query", "g.V('k1').property('điện thoại', '1')", "tong.dai")
                .andExpect(status().is4xxClientError());
        run("cypher", "CREATE (:khách {id: 'k3'})", "tong.dai").andExpect(status().is4xxClientError());
        send(post(g + "/vertex"), "{\"label\": \"khách\", \"id\": \"k3\", \"properties\": {}}", "tong.dai")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("thuộc tính bắt buộc mà bạn không được xem")));
        // Không thấy hết thì cũng không được đổi cấu trúc. Thêm một vai trò cho xem hết thì thấy lại ngay.
        send(post(g + "/schema/propertykeys"), "{\"name\": \"x\", \"data_type\": \"TEXT\"}", "tong.dai")
                .andExpect(status().isForbidden());
        people.also("tong.dai", "DEFAULT", "Người xem");
        send(get(g + "/vertex?label=khách&id=k1"), null, "tong.dai")
                .andExpect(jsonPath("$.data.properties['điện thoại']").value("0900000001"));
    }

    @Test
    @DisplayName("AUT-7, AUT-8: người ngoài, người xem, người sửa, quản trị không gian và quản trị hệ thống mỗi "
            + "người làm được đúng phần của mình")
    void levels() throws Exception {
        people.account("ngoai");
        people.add("xem", "DEFAULT", "Người xem");
        people.add("sua", "DEFAULT", "Người sửa");
        people.add("truong", "DEFAULT", null);
        String space = API + "/graphspaces/DEFAULT";
        String vertex = "{\"label\": \"phòng\", \"id\": \"p-%s\", \"properties\": {}}";

        // Giao diện chỉ hiện mục nhập dữ liệu cho người ghi được vào đâu đó.
        for (String who : new String[] {"ngoai", "xem"}) {
            send(get(API + "/auth/context"), null, who)
                    .andExpect(jsonPath("$.data.capabilities").value(not(hasItem("data_import"))));
        }
        for (String who : new String[] {"sua", "truong"}) {
            send(get(API + "/auth/context"), null, who)
                    .andExpect(jsonPath("$.data.capabilities").value(hasItem("data_import")));
        }

        for (String path : new String[] {
            space,
            space + "/graphs",
            g + "/get",
            g + "/schema/vertexlabels",
            g + "/preview",
            g + "/statistics",
            g + "/async-tasks",
            space + "/auth/members",
            space + "/schematemplates"
        }) {
            expect(403, "ngoai", get(path), null);
            expect(path.endsWith("members") ? 403 : 200, "xem", get(path), null);
            expect(200, "truong", get(path), null);
            expect(200, "admin", get(path), null);
        }
        send(get(API + "/graphspaces"), null, "ngoai")
                .andExpect(jsonPath("$.data.records").value(empty()));
        send(get(API + "/graphspaces"), null, "xem")
                .andExpect(jsonPath("$.data.records[*].name").value(contains("DEFAULT")))
                .andExpect(jsonPath("$.data.records[0].admin").value(false));
        send(get(API + "/graphspaces"), null, "truong")
                .andExpect(jsonPath("$.data.records[0].admin").value(true));

        for (String language : new String[] {"gremlin-query", "cypher"}) {
            String count = language.equals("cypher") ? "MATCH (n) RETURN count(n)" : "g.V().count()";
            run(language, count, "ngoai").andExpect(status().isForbidden());
            run(language, count, "xem").andExpect(status().isOk());
        }
        expect(403, "xem", post(g + "/vertex"), vertex.formatted("1"));
        expect(200, "sua", post(g + "/vertex"), vertex.formatted("1"));
        run("cypher", "MATCH (p:phòng) SET p.tên = 'x'", "xem").andExpect(status().isForbidden());
        run("cypher", "MERGE (p:`nhân viên` {tên: 'Lạ'})", "xem").andExpect(status().isForbidden());
        run("gremlin-query", "g.V('kt').drop()", "xem").andExpect(status().isForbidden());
        run("cypher", "MERGE (p:`nhân viên` {tên: 'Lạ'})", "sua").andExpect(status().isOk());

        expect(403, "xem", post(g + "/schema/propertykeys"), "{\"name\": \"x\", \"data_type\": \"TEXT\"}");
        expect(200, "sua", post(g + "/schema/propertykeys"), "{\"name\": \"x\", \"data_type\": \"TEXT\"}");
        expect(403, "sua", post(space + "/graphs/moi_" + graph.name()), "{}");
        expect(200, "truong", post(space + "/graphs/moi_" + graph.name()), "{}");
        expect(403, "sua", delete(space + "/graphs/moi_" + graph.name()), null);
        expect(403, "truong", post(API + "/graphspaces"), "{\"name\": \"khong_gian_la\"}");
        expect(403, "truong", get(API + "/auth/users"), null);
        expect(200, "admin", post(API + "/graphspaces"), "{\"name\": \"khong_gian_la\"}");
        // Quản trị không gian này không có quyền gì ở không gian kia.
        expect(403, "truong", get(API + "/graphspaces/khong_gian_la/graphs"), null);
        expect(
                403,
                "truong",
                post(g + "/clone"),
                "{\"graphspace\": \"khong_gian_la\", \"name\": \"trom\", \"load_data\": 1}");
        // Đổi số đồ thị tối đa là việc của quản trị hệ thống.
        send(put(space), "{\"max_graph_number\": 3}", "truong")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.max_graph_number").value(1000));
    }

    @Test
    @DisplayName("AUT-9: loại không được xem thì không lộ ở đâu cả: truy vấn, số đếm, đường "
            + "đi, schema, thống kê, thuật toán, tác vụ")
    void hidden() throws Exception {
        people.limit("ke", "DEFAULT", graph.name(), "x", "[\"nhân viên\", \"phòng\"]", null);
        String[] first = {"$.data.json_view.data[0]"};
        run("gremlin-query", "g.V().count()", "ke").andExpect(jsonPath(first[0]).value(3));
        run("gremlin-query", "g.V().hasLabel(neq('phòng')).count()", "ke")
                .andExpect(jsonPath(first[0]).value(2));
        run("gremlin-query", "g.V('l1')", "ke")
                .andExpect(jsonPath("$.data.json_view.data").value(empty()));
        run("gremlin-query", "g.V('1:An').out().id()", "ke")
                .andExpect(jsonPath("$.data.json_view.data").value(contains("kt")));
        run("gremlin-query", "g.V('1:An').bothE().count()", "ke")
                .andExpect(jsonPath(first[0]).value(2));
        run("cypher", "MATCH (n) RETURN count(n) AS số", "ke")
                .andExpect(jsonPath("$.data.json_view.data[0]['số']").value(3));
        run("cypher", "MATCH ()-[r]->() RETURN count(r) AS số", "ke")
                .andExpect(jsonPath("$.data.json_view.data[0]['số']").value(2));
        run("cypher", "MATCH p = (:phòng)-[*1..4]-() RETURN count(p) AS số", "ke")
                .andExpect(jsonPath("$.data.json_view.data[0]['số']").value(2));
        run("cypher", "CALL db.labels() YIELD label RETURN collect(label) AS tên", "ke")
                .andExpect(jsonPath("$.data.json_view.data[0]['tên']").value(not(hasItem("lương"))));
        for (String text : new String[] {
            "g.V().hasLabel('lương')", "g.V().out('nhận')", "g.V().has('số tiền', 5000)", "g.V().values('số tiền')"
        }) {
            run("gremlin-query", text, "ke")
                    .andExpect(status().is4xxClientError())
                    .andExpect(jsonPath("$.message").value(containsString("Chưa khai báo")));
        }
        run("cypher", "MATCH (n:lương) RETURN n", "ke").andExpect(status().is4xxClientError());

        send(get(g + "/schema/vertexlabels"), null, "ke")
                .andExpect(jsonPath("$.data.total").value(2));
        send(get(g + "/schema/edgelabels"), null, "ke")
                .andExpect(jsonPath("$.data.records[*].name").value(not(hasItem("nhận"))));
        send(get(g + "/schema/propertykeys"), null, "ke")
                .andExpect(jsonPath("$.data.records[*].name").value(contains("tên")));
        send(get(g + "/schema/propertyindexes").param("is_vertex_label", "true"), null, "ke")
                .andExpect(jsonPath("$.data.total").value(0));
        assertThat(read(send(get(g + "/schema/groovy"), null, "ke"), "$.data.schema")
                        .toString())
                .contains("phòng")
                .doesNotContain("lương", "số tiền");
        send(get(g + "/statistics"), null, "ke")
                .andExpect(jsonPath("$.data.vertex_count").value(3))
                .andExpect(jsonPath("$.data.vertices['lương']").doesNotExist());
        send(get(g + "/get"), null, "ke")
                .andExpect(jsonPath("$.data.statistic.vertex").value(3))
                .andExpect(jsonPath("$.data.access.write").value(false))
                .andExpect(jsonPath("$.data.access.execute").value(true));
        send(get(g + "/preview"), null, "ke")
                .andExpect(jsonPath("$.data.graph_view.vertices.length()").value(3));
        send(get(g + "/vertex").param("label", "lương").param("id", "l1"), null, "ke")
                .andExpect(status().isNotFound());
        send(get(g + "/vertexlabel/lương"), null, "ke").andExpect(status().isNotFound());
        send(
                post(g + "/algorithms/oltp/kout_post"),
                "{\"source\": \"1:An\", \"max_depth\": 1, \"steps\": {\"direction\": \"BOTH\"}}",
                "ke");

        // Tác vụ của người khác có thể chứa dữ liệu, nên không thấy.
        int task = read(
                send(post(g + "/cypher/async-task"), "{\"content\": \"MATCH (n:lương) RETURN n\"}", "admin"),
                "$.data.task_id");
        send(get(g + "/async-tasks/" + task), null, "ke").andExpect(status().isNotFound());
        send(get(g + "/async-tasks"), null, "ke")
                .andExpect(jsonPath("$.data.total").value(0));
        int own = read(
                send(post(g + "/cypher/async-task"), "{\"content\": \"MATCH (n) RETURN count(n) AS số\"}", "ke"),
                "$.data.task_id");
        assertThat(await(own, "ke")).contains("[{\"số\":3}]");
        send(get(g + "/async-tasks"), null, "ke")
                .andExpect(jsonPath("$.data.total").value(1));

        // Điểm tính từ phần họ thấy, và không đem hiện cho người khác.
        int rank = read(
                send(post(g + "/algorithms/olap/degree"), "{}", "ke").andExpect(status().isOk()), "$.data.task_id");
        await(rank, "ke");
        send(get(g + "/algorithms/olap/" + rank + "/rows"), null, "ke")
                .andExpect(jsonPath("$.data.page.total").value(3));
        ResultActions csv = send(get(g + "/algorithms/olap/" + rank + "/csv"), null, "ke");
        csv.andReturn().getAsyncResult();
        assertThat(csv.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("1:An")
                .doesNotContain("l1");
        CurrentUser.asSystem(() -> settings.showResults(graph, true));
        run("gremlin-query", "g.V('1:An').values('~degree').count()", "admin")
                .andExpect(jsonPath(first[0]).value(0));
    }

    private String await(int task, String name) throws Exception {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (true) {
            ResultActions answer =
                    send(get(g + "/async-tasks/" + task), null, name).andExpect(status().isOk());
            String status = read(answer, "$.data.task_status");
            if (status.equals("success")) {
                return read(answer, "$.data.task_result");
            }
            assertThat(status).as((String) read(answer, "$.data.task_result")).isIn("new", "running");
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    @Test
    @DisplayName("AUT-8: quyền ghi và xóa theo loại; dữ liệu đang bị che thì không ghi đè, không xóa theo được")
    void writeByLabel() throws Exception {
        people.limit("nhap", "DEFAULT", graph.name(), "wx", "[\"phòng\", \"nhân viên\"]", "[\"thuộc\"]");
        expect(
                200,
                "nhap",
                post(g + "/vertex"),
                "{\"label\": \"phòng\", \"id\": \"ns\", \"properties\": {\"tên\": \"Nhân sự\"}}");
        expect(
                200,
                "nhap",
                put(g + "/vertex"),
                "{\"label\": \"phòng\", \"id\": \"ns\", \"properties\": {\"tên\": \"Nhân sự 2\"}}");
        expect(200, "nhap", post(g + "/edge"), "{\"label\": \"thuộc\", \"source\": \"1:Bình\", \"target\": \"ns\"}");
        expect(
                404,
                "nhap",
                post(g + "/edge"),
                "{\"label\": \"quản lý\", \"source\": \"1:Bình\", \"target\": \"1:An\"}");
        expect(
                404,
                "nhap",
                post(g + "/vertex"),
                "{\"label\": \"lương\", \"id\": \"l2\", \"properties\": {\"số tiền\": 1}}");
        expect(403, "nhap", delete(g + "/vertex").param("label", "phòng").param("id", "ns"), null);
        // l1 là ID của một bảng lương mà người này không thấy.
        ResultActions taken = send(
                        post(g + "/vertex"), "{\"label\": \"phòng\", \"id\": \"l1\", \"properties\": {}}", "nhap")
                .andExpect(status().isConflict());
        assertThat((String) read(taken, "$.message")).contains("đã được dùng").doesNotContain("lương");

        people.limit("don", "DEFAULT", graph.name(), "wdx", "[\"phòng\", \"nhân viên\"]", "[\"thuộc\", \"quản lý\"]");
        expect(200, "don", delete(g + "/vertex").param("label", "phòng").param("id", "ns"), null);
        ResultActions blocked = send(
                        delete(g + "/vertex").param("label", "nhân viên").param("id", "1:An"), null, "don")
                .andExpect(status().isForbidden());
        assertThat((String) read(blocked, "$.message")).doesNotContain("nhận", "lương");
        run("gremlin-query", "g.V('1:An').drop()", "don").andExpect(status().isForbidden());
        run("cypher", "MATCH (n) DETACH DELETE n", "don").andExpect(status().isForbidden());
        run("gremlin-query", "g.V().count()", "admin")
                .andExpect(jsonPath("$.data.json_view.data[0]").value(4));
        expect(200, "don", delete(g + "/vertex").param("label", "nhân viên").param("id", "1:Bình"), null);
        // Không ghi được mọi loại thì không đổi được schema.
        expect(403, "don", delete(g + "/schema/vertexlabels").param("names", "phòng"), null);
        expect(403, "don", post(g + "/sample").param("dataset", "kieu"), null);
    }

    @Test
    @DisplayName("AUT-8: một vai trò có nhiều dòng trên cùng một đồ thị thì quyền là tổng của các dòng, không "
            + "dòng nào mở rộng dòng nào")
    void severalLinesForOneGraph() throws Exception {
        String roles = API + "/graphspaces/DEFAULT/auth/roles";
        String line = "{\"graph\": \"" + graph.name()
                + "\", \"write\": %s, \"delete\": false, \"execute\": true, \"vertex_labels\": "
                + "%s, \"edge_labels\": null}";
        String all = line.formatted(false, null);
        String some = line.formatted(true, "[\"phòng\"]");
        String role = "{\"name\": \"xem hết ghi phòng\", \"description\": \"%s\", \"grants\": ["
                + String.join(", ", all, some, some) + "]}";
        ResultActions saved = send(post(roles), role.formatted(""), "admin")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grants.length()").value(2));
        int id = read(saved, "$.data.id");
        people.add("hai.dong", "DEFAULT", "xem hết ghi phòng");
        for (int time = 0; time < 2; time++) {
            expect(200, "hai.dong", get(g + "/vertex").param("label", "lương").param("id", "l1"), null);
            expect(
                    200,
                    "hai.dong",
                    put(g + "/vertex"),
                    "{\"label\": \"phòng\", \"id\": \"kt\", \"properties\": {\"tên\": \"Kế toán\"}}");
            expect(
                    403,
                    "hai.dong",
                    put(g + "/vertex"),
                    "{\"label\": \"lương\", \"id\": \"l1\", \"properties\": {\"số tiền\": 1}}");
            // Sửa mỗi phần mô tả rồi thử lại: quyền phải y như cũ.
            send(put(roles + "/" + id), role.formatted("Đã sửa"), "admin")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.grants.length()").value(2))
                    .andExpect(jsonPath("$.data.description").value("Đã sửa"));
        }
    }

    @Test
    @DisplayName("AUT-12, TSK-8: Đổi quyền có tác dụng ngay với phiên đang mở; tác vụ chạy với quyền lúc chạy; "
            + "người bị bỏ khỏi không gian thì không còn thấy gì")
    void changesApplyAtOnce() throws Exception {
        String roles = API + "/graphspaces/DEFAULT/auth/roles";
        String members = API + "/graphspaces/DEFAULT/auth/members";
        people.account("doi");
        String name = "Vai " + graph.name();
        int role = read(
                send(
                                post(roles),
                                "{\"name\": \"" + name + "\", \"grants\": [{\"graph\": \"" + graph.name()
                                        + "\", \"execute\": true, \"vertex_labels\": [\"phòng\"]}]}",
                                "admin")
                        .andExpect(status().isOk()),
                "$.data.id");
        send(put(members + "/doi"), "{\"roles\": [" + role + "]}", "admin").andExpect(status().isOk());
        run("gremlin-query", "g.V().count()", "doi")
                .andExpect(jsonPath("$.data.json_view.data[0]").value(1));
        send(
                        put(roles + "/" + role),
                        "{\"name\": \"" + name
                                + "\", \"grants\": [{\"graph\": \"*\", \"execute\": true, \"write\": true}]}",
                        "admin")
                .andExpect(status().isOk());
        run("gremlin-query", "g.V().count()", "doi")
                .andExpect(jsonPath("$.data.json_view.data[0]").value(4));
        send(get(roles), null, "admin").andExpect(jsonPath("$.data[*].name").value(hasItem(name)));
        send(get(members), null, "admin")
                .andExpect(jsonPath("$.data[*].username").value(hasItem("doi")));
        send(get(API + "/graphspaces/DEFAULT/auth/candidates").param("query", "doi"), null, "admin")
                .andExpect(jsonPath("$.data[0].username").value("doi"));

        for (String wrong : new String[] {
            "{\"name\": \"\", \"grants\": [{\"graph\": \"*\"}]}",
            "{\"name\": \"x\"}",
            "{\"name\": \"x\", \"grants\": [{}]}"
        }) {
            send(post(roles), wrong, "admin").andExpect(status().isBadRequest());
        }
        send(post(roles), "{\"name\": \"" + name + "\", \"grants\": [{\"graph\": \"*\"}]}", "admin")
                .andExpect(status().isConflict());
        send(put(members + "/doi"), "{\"roles\": [987654]}", "admin").andExpect(status().isBadRequest());
        send(put(members + "/doi"), "{\"roles\": []}", "admin").andExpect(status().isBadRequest());
        send(put(members + "/khong-co-ai"), "{\"admin\": true}", "admin").andExpect(status().isNotFound());

        send(delete(roles + "/" + role), null, "admin").andExpect(status().isOk());
        run("gremlin-query", "g.V().count()", "doi").andExpect(status().isForbidden());
        send(delete(members + "/doi"), null, "admin").andExpect(status().isOk());
        send(get(API + "/graphspaces/DEFAULT/graphs"), null, "doi").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName(
            "AUT-10: xóa đồ thị thì quyền cấp riêng cho nó mất theo, đồ thị mới trùng tên không ai được thừa hưởng")
    void graphDeleted() throws Exception {
        people.limit("cu", "DEFAULT", graph.name(), "x", null, null);
        expect(200, "cu", get(g + "/get"), null);
        expect(200, "admin", delete(g), null);
        expect(200, "admin", post(g), "{}");
        expect(403, "cu", get(g + "/get"), null);
    }

    @Test
    @DisplayName("Xóa tài khoản rồi tạo lại cùng tên: người mới không thấy lịch sử, câu lưu và tác vụ của người cũ")
    void recreatedAccount() throws Exception {
        people.limit("ten", "DEFAULT", graph.name(), "x", "[\"phòng\"]", null);
        run("gremlin-query", "g.V().count()", "ten").andExpect(status().isOk());
        send(
                        post(g + "/gremlin-collections"),
                        "{\"name\": \"a\", \"content\": \"g.V()\", \"type\": \"GREMLIN\"}",
                        "ten")
                .andExpect(status().isOk());
        send(post(g + "/gremlin-query/async-task"), "{\"content\": \"g.V()\"}", "ten")
                .andExpect(status().isOk());
        send(delete(API + "/auth/users/ten"), null, "admin").andExpect(status().isOk());
        run("gremlin-query", "g.V().count()", "ten").andExpect(status().isUnauthorized());
        people.limit("ten", "DEFAULT", graph.name(), "x", "[\"phòng\"]", null);
        send(get(g + "/execute-histories").param("type", "6"), null, "ten")
                .andExpect(jsonPath("$.data.total").value(0));
        send(get(g + "/gremlin-collections").param("type", "GREMLIN"), null, "ten")
                .andExpect(jsonPath("$.data.total").value(0));
        send(get(g + "/async-tasks"), null, "ten")
                .andExpect(jsonPath("$.data.total").value(0));
    }
}

package vn.graphplatform.ai.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ai.Company;
import vn.graphplatform.ai.FakeModel;
import vn.graphplatform.ai.FakeModel.Reply;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Entity;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Relation;
import vn.graphplatform.ai.extract.domain.ExtractionResult.Value;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.application.SchemaService;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

@AppTest
class ExtractTest {
    @Autowired
    Company company;

    @Autowired
    ModelSettings settings;

    @Autowired
    GraphDataService data;

    @Autowired
    GraphCatalog graphs;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaService schemas;

    @Autowired
    JdbcClient sql;

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    JsonMapper json;

    private FakeModel fake;
    private Graph graph;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeModel();
        sql.sql("delete from model_setting").update();
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, true));
        graph = company.create();
    }

    @AfterEach
    void stop() {
        fake.close();
        sql.sql("delete from model_setting").update();
    }

    private static Entity entity(String label, String name, String... values) {
        return new Entity(label, name, values(values), "Câu có " + name);
    }

    private static Relation relation(String label, String from, String to, String... values) {
        return new Relation(label, from, to, values(values), null);
    }

    private static List<Value> values(String... values) {
        return IntStream.range(0, values.length / 2)
                .mapToObj(i -> new Value(values[2 * i], values[2 * i + 1]))
                .toList();
    }

    private String url(String path) {
        return "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + "/proposals" + path;
    }

    private ResultActions call(String who, MockHttpServletRequestBuilder request, Object body) throws Exception {
        return web.perform(
                request.with(people.as(who)).contentType("application/json").content(json.writeValueAsString(body)));
    }

    private JsonNode data(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .path("data");
    }

    /** Gửi văn bản, chờ mô hình giả đọc xong, trả về đề xuất kèm các mục. */
    private JsonNode read(String text) throws Exception {
        long id = data(call("admin", post(url("")), Map.of("name", "Thử", "text", text)))
                .path("id")
                .asLong();
        return waitFor(id);
    }

    private JsonNode waitFor(long id) throws Exception {
        long end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < end) {
            JsonNode proposal = data(web.perform(get(url("/" + id)).with(people.as("admin"))));
            if (!proposal.path("status").asString().equals("READING")) {
                return proposal;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Chờ quá lâu");
    }

    private static JsonNode item(JsonNode proposal, String name) {
        return StreamSupport.stream(proposal.path("items").spliterator(), false)
                .filter(item -> item.path("name").asString().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private JsonNode decide(JsonNode proposal, String decision, Long... items) throws Exception {
        return data(call(
                "admin",
                post(url("/" + proposal.path("id").asLong() + "/decisions")),
                items.length == 0 ? Map.of("decision", decision) : Map.of("decision", decision, "items", items)));
    }

    private static String chunks(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> "Phần " + i + ". " + "Chữ này chỉ để cho đủ dài. ".repeat(42))
                .collect(Collectors.joining("\n\n"));
    }

    @Test
    @DisplayName("AI-3: không tìm thấy gì vẫn là đọc xong, và trả lại văn bản để người dùng sửa rồi đọc lại")
    void returnsTheTextWhenNothingIsFound() throws Exception {
        fake.answers(json.writeValueAsString(new ExtractionResult(List.of(), null)));
        JsonNode proposal = read("Hôm nay trời mưa");
        assertThat(proposal.path("status").asString()).isEqualTo("READY");
        assertThat(proposal.path("items")).isEmpty();
        assertThat(proposal.path("text").asString()).isEqualTo("Hôm nay trời mưa");
    }

    @Test
    @DisplayName("AI-3: đọc xong thì đồ thị vẫn như cũ; người duyệt nhận rồi mới ghi; "
            + "đỉnh đã có chỉ được bổ sung phần còn thiếu")
    void writesOnlyWhatIsAccepted() throws Exception {
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("người", "Phạm Dung", "tuổi", "28"),
                                entity("nguoi", "Lê Cường", "tuổi", "99", "giới thiệu", "Giám đốc"),
                        entity("công_ty", "Biển Xanh"), entity("phòng ban", "Kế toán")),
                List.of(
                        relation("làm_ở", "Phạm Dung", "Biển Xanh", "vai_trò", "kế toán"),
                        relation("quen", "Phạm Dung", "Lê Cường"),
                        // Viết ngược chiều, và nhắc tới một người không kê ra ở trên.
                        relation("làm ở", "Biển Xanh", "Lê Cường", "vai_trò", "giám đốc"),
                        relation("quen", "Hồ Nam", "Phạm Dung"),
                        relation("yêu", "a", "b")))));
        String before = company.content(graph);
        JsonNode proposal = read("Phạm Dung, 28 tuổi, kế toán của Biển Xanh…");
        assertThat(company.content(graph)).isEqualTo(before);
        assertThat(proposal.path("status").asString()).isEqualTo("READY");
        assertThat(proposal.path("pending").asInt()).isEqualTo(8);
        assertThat(proposal.path("message").asString()).contains("loại đỉnh 'phòng ban'", "loại cạnh 'yêu'");
        assertThat(fake.last().text()).contains("<văn_bản>\nPhạm Dung, 28 tuổi", "- làm_ở: người -> công_ty");
        JsonNode cuong = item(proposal, "Lê Cường");
        assertThat(cuong.path("exists").asBoolean()).isTrue();
        assertThat(cuong.path("quote").asString()).isEqualTo("Câu có Lê Cường");
        assertThat(item(proposal, "Phạm Dung").path("exists").asBoolean()).isFalse();

        assertThat(decide(proposal, "ACCEPT").path("changed").asInt()).isEqualTo(8);
        String after = company.content(graph);
        assertThat(after)
                .contains("Phạm Dung", "Hồ Nam", "tuổi=41", "giới_thiệu=Giám đốc")
                .doesNotContain("tuổi=99");
        // Cạnh Lê Cường làm ở Biển Xanh đã có sẵn, không bị nối thêm lần nữa.
        long jobs = CurrentUser.asSystem(
                () -> data.read(graph, view -> view.edges(Search.label("làm_ở")).count()));
        assertThat(jobs).isEqualTo(4);
        JsonNode done = waitFor(proposal.path("id").asLong());
        assertThat(done.path("accepted").asInt()).isEqualTo(8);
        assertThat(item(done, "Phạm Dung").path("reviewer").asString()).isEqualTo("admin");
        assertThat(decide(proposal, "ACCEPT").path("changed").asInt()).isZero();
    }

    @Test
    @DisplayName("Đồ thị phân biệt bằng mã còn văn bản chỉ gọi tên: nhận ra người đã có, không tạo thêm người "
            + "trùng tên; trùng tên thì hỏi mã")
    void recognizesKnownPeople() throws Exception {
        addStaff();
        data.write(graph, editor -> {
            editor.addVertex("nhân_viên", null, Map.of("mã", "NV01", "tên", "Trần Văn Hùng"));
            editor.addVertex("nhân_viên", null, Map.of("mã", "NV02", "tên", "Lê Bình"));
            editor.addVertex("nhân_viên", null, Map.of("mã", "NV03", "tên", "Lê Bình"));
            return editor.addVertex("nhân_viên", null, Map.of("mã", "NV04", "tên", "Trần Văn Hưng"));
        });
        // Mô hình nhỏ hay chép luôn tên vào ô mã.
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("nhân_viên", "trần văn hùng", "mã", "Trần Văn Hùng", "tuổi", "40"),
                        entity("nhân_viên", "Lê Bình", "mã", "Lê Bình"),
                        entity("nhân_viên", "Đỗ Mới", "mã", "NV09")),
                List.of(relation("giúp", "Đỗ Mới", "trần văn hùng"), relation("giúp", "NV04", "Đỗ Mới")))));
        JsonNode proposal = read("…");
        assertThat(proposal.path("items")).hasSize(6);
        assertThat(item(proposal, "Trần Văn Hùng").path("exists").asBoolean()).isTrue();
        assertThat(item(proposal, "Trần Văn Hùng").path("properties").path("mã").asString())
                .isEqualTo("NV01");
        assertThat(item(proposal, "Trần Văn Hưng").path("exists").asBoolean()).isTrue();
        assertThat(item(proposal, "Lê Bình").path("properties").has("mã")).isFalse();
        assertThat(item(proposal, "Lê Bình").path("problem").asString()).contains("nhiều hơn một", "mã");
        assertThat(item(proposal, "Đỗ Mới").path("problem").isNull()).isTrue();
        assertThat(decide(proposal, "ACCEPT").path("changed").asInt()).isEqualTo(5);
        String people = CurrentUser.asSystem(() -> data.read(
                graph, view -> view.vertices(Search.label("nhân_viên")).toList().toString()));
        assertThat(people).contains("tuổi=40", "Đỗ Mới").containsOnlyOnce("Trần Văn Hùng");
        long count = CurrentUser.asSystem(() -> data.read(
                graph, view -> view.vertices(Search.label("nhân_viên")).count()));
        assertThat(count).isEqualTo(5);
    }

    private void addStaff() {
        schemas.run(graph, """
                schema.propertyKey('mã').asText().create();
                schema.vertexLabel('nhân_viên').usePrimaryKeyId().properties('mã', 'tên', 'tuổi').primaryKeys('mã').nullableKeys('tên', 'tuổi').create();
                schema.edgeLabel('giúp').link('nhân_viên', 'nhân_viên').create();
                """);
        schemas.changeVertexLabel(
                graph.id(),
                "nhân_viên",
                new ChangeForm(
                        Map.of("display_fields", List.of("tên")), null, null, null, null, null, null, null, null));
    }

    @Test
    @DisplayName("Người mới mà văn bản không nói mã thì được đặt mã trống kế tiếp và báo lại; văn bản nói mã "
            + "thật ở đoạn sau thì dùng mã thật")
    void numbersNewPeople() throws Exception {
        addStaff();
        // Mã NV03 đã có người dùng dù mới có hai nhân viên.
        data.write(
                graph,
                editor -> List.of(
                        editor.addVertex("nhân_viên", null, Map.of("mã", "NV01", "tên", "Trần Hùng")),
                        editor.addVertex("nhân_viên", null, Map.of("mã", "NV03", "tên", "Lê Bình"))));
        fake.answers(request -> Reply.text(json.writeValueAsString(
                request.text().contains("Phần 0.")
                        ? new ExtractionResult(
                                List.of(
                                        entity("nhân_viên", "Đỗ Mới"),
                                        entity("nhân_viên", "Mai Hoa"),
                                        entity("nhân_viên", "Cao Sơn")),
                                List.of(relation("giúp", "Đỗ Mới", "Mai Hoa")))
                        : request.text().contains("Phần 5.")
                                ? new ExtractionResult(
                                        List.of(
                                                entity("nhân_viên", "Mai Hoa", "mã", "NV77"),
                                                entity("nhân_viên", "Đỗ Mới", "tuổi", "30")),
                                        List.of())
                                : new ExtractionResult(List.of(), List.of()))));
        JsonNode proposal = read(chunks(6));
        assertThat(proposal.path("items")).hasSize(4);
        assertThat(item(proposal, "Đỗ Mới").path("properties").toString()).contains("\"mã\":\"NV04\"", "\"tuổi\":30");
        assertThat(item(proposal, "Mai Hoa").path("properties").path("mã").asString())
                .isEqualTo("NV77");
        assertThat(item(proposal, "Cao Sơn").path("properties").path("mã").asString())
                .isEqualTo("NV06");
        assertThat(proposal.path("message").asString())
                .contains("máy đặt mã mới", "Đỗ Mới (NV04), Cao Sơn (NV06)")
                .doesNotContain("Mai Hoa");
        assertThat(decide(proposal, "ACCEPT").path("changed").asInt()).isEqualTo(4);
    }

    @Test
    @DisplayName("Mã đã là của người khác thì không ghi, để không trộn hai người làm một; tên viết thiếu một "
            + "phần thì vẫn là một người")
    void neverMixesTwoPeople() throws Exception {
        addStaff();
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("nhân_viên", "Đỗ Mới", "mã", "NV01", "tuổi", "30"),
                        entity("nhân_viên", "Hùng", "mã", "NV02", "tuổi", "40")),
                List.of())));
        JsonNode proposal = read("…");
        CurrentUser.asSystem(() -> data.write(
                graph,
                editor -> List.of(
                        editor.addVertex("nhân_viên", null, Map.of("mã", "NV01", "tên", "Cao Sơn")),
                        editor.addVertex("nhân_viên", null, Map.of("mã", "NV02", "tên", "Trần Hùng")))));
        proposal = waitFor(proposal.path("id").asLong());
        assertThat(item(proposal, "Đỗ Mới").path("problem").asString())
                .contains("là của 'Cao Sơn', không phải 'Đỗ Mới'");
        assertThat(item(proposal, "Hùng").path("exists").asBoolean()).isTrue();
        assertThat(decide(proposal, "ACCEPT").path("changed").asInt()).isEqualTo(1);
        String people = CurrentUser.asSystem(() -> data.read(
                graph, view -> view.vertices(Search.label("nhân_viên")).toList().toString()));
        assertThat(people).contains("Cao Sơn", "Trần Hùng", "tuổi=40").doesNotContain("tuổi=30");
    }

    @Test
    @DisplayName("Mô hình ghi tên loại thay cho tên đỉnh: câu làm căn cứ nói rõ là ai thì hiểu ra, không rõ thì "
            + "bỏ cạnh chứ không tạo đỉnh lạ")
    void understandsLabelsUsedAsNames() throws Exception {
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("người", "Phạm Dung"),
                        entity("người", "Hồ Nam"),
                        entity("công_ty", "Gió Mới"),
                        entity("công_ty", "công ty")),
                List.of(
                        new Relation("làm_ở", "Người", "công_ty", List.of(), "Phạm Dung làm kế toán ở Gió Mới"),
                        new Relation("quen", "người", "người", List.of(), "Dung và Nam quen nhau"),
                        new Relation("làm_ở", "công_ty", "Hồ Nam", List.of(), "Hồ Nam cũng vào Gió Mới")))));
        JsonNode proposal = read("…");
        assertThat(StreamSupport.stream(proposal.path("items").spliterator(), false)
                        .filter(item -> item.path("kind").asString().equals("VERTEX"))
                        .map(item -> item.path("name").asString()))
                .containsExactlyInAnyOrder("Phạm Dung", "Hồ Nam", "Gió Mới");
        assertThat(proposal.path("items")).hasSize(5);
        assertThat(proposal.path("message").asString())
                .contains("không rõ nối ai với ai: quen («Dung và Nam quen nhau»)");
        decide(proposal, "ACCEPT");
        long workers = CurrentUser.asSystem(() -> data.read(
                graph,
                view -> view.edges(
                                Ids.primary(view.schema().vertexLabel("công_ty"), Map.of("tên", "Gió Mới")),
                                Direction.IN,
                                List.of("làm_ở"))
                        .count()));
        assertThat(workers).isEqualTo(2);
    }

    @Test
    @DisplayName("Cùng một đỉnh nhắc ở nhiều đoạn thì gộp lại; các đoạn sau được nhắc tên đã tìm thấy")
    void merges() throws Exception {
        fake.answers(request -> Reply.text(json.writeValueAsString(
                request.text().contains("Phần 0.")
                        ? new ExtractionResult(List.of(entity("người", "Phạm  Dung", "tuổi", "28")), List.of())
                        : request.text().contains("Phần 5.")
                                ? new ExtractionResult(
                                        List.of(entity("người", "PHẠM DUNG", "tuổi", "30", "giới_thiệu", "Kế toán")),
                                        List.of())
                                : new ExtractionResult(List.of(), List.of()))));
        JsonNode proposal = read(chunks(6));
        assertThat(proposal.path("total").asInt()).isGreaterThan(4);
        assertThat(proposal.path("done").asInt())
                .isEqualTo(proposal.path("total").asInt());
        assertThat(proposal.path("items").size()).isEqualTo(1);
        assertThat(proposal.path("items").get(0).path("properties").toString())
                .isEqualTo("{\"tuổi\":28,\"tên\":\"Phạm Dung\",\"giới_thiệu\":\"Kế toán\"}");
        assertThat(fake.received).anyMatch(request -> request.text().contains("dùng đúng tên này: Phạm Dung (người)"));
    }

    @Test
    @DisplayName("Văn bản chỉ nói tháng và năm thì để trống ngày và báo lại, không chặn cả mục")
    void leavesVagueDatesEmpty() throws Exception {
        schemas.run(graph, """
                schema.propertyKey('ngày_xong').asDate().create();
                schema.vertexLabel('dự_án').properties('tên', 'ngày_xong').primaryKeys('tên').nullableKeys('ngày_xong').create();
                """);
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("dự_án", "Bình Minh", "ngày_xong", "2027-06"),
                        entity("dự_án", "Hải Đăng", "ngày_xong", "2027-06-30")),
                List.of())));
        JsonNode proposal = read("…");
        assertThat(proposal.path("message").asString())
                .contains("ngày_xong của Bình Minh (2027-06)")
                .doesNotContain("Hải Đăng");
        assertThat(item(proposal, "Bình Minh").path("problem").isNull()).isTrue();
        assertThat(item(proposal, "Hải Đăng")
                        .path("properties")
                        .path("ngày_xong")
                        .asString())
                .startsWith("2027-06-30");
    }

    @Test
    @DisplayName(
            "Mục còn sai thì nói rõ sai gì và không ghi được, sửa xong thì ghi được; mục sai không làm hỏng mục khác")
    void fixesProblems() throws Exception {
        schemas.run(graph, """
                schema.propertyKey('mã').asText().create();
                schema.vertexLabel('kho').useCustomizeNumberId().properties('mã').create();
                schema.indexLabel('kho_mã').onV('kho').by('mã').unique().create();
                """);
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(
                        entity("người", "Phạm Dung", "tuổi", "hai mươi tám"),
                        entity("kho", "Kho lạnh"),
                        entity("kho", "7", "mã", "K7"),
                        entity("kho", "8", "mã", "K7"),
                        entity("ghi_chú", "Ghi chú 1", "giới_thiệu", "Họp thứ hai"),
                        entity("hợp_đồng", "HD-01", "ngành", "xây dựng")),
                List.of())));
        JsonNode proposal = read("…");
        assertThat(item(proposal, "Phạm Dung").path("problem").asString())
                .contains("phải là số nguyên không quá 2,1 tỷ (INT)", "hai mươi tám");
        assertThat(item(proposal, "Kho lạnh").path("problem").asString()).contains("ID");
        JsonNode result = decide(proposal, "ACCEPT");
        assertThat(result.path("changed").asInt()).isEqualTo(3);
        assertThat(result.path("failed").size()).isEqualTo(1);
        assertThat(result.path("failed").get(0).path("name").asString()).isEqualTo("8");
        assertThat(company.content(graph))
                .contains("id=7", "Họp thứ hai", "id=HD-01")
                .doesNotContain("Phạm Dung");

        long dung = item(proposal, "Phạm Dung").path("id").asLong();
        JsonNode refused = decide(proposal, "ACCEPT", dung);
        assertThat(refused.path("failed").get(0).path("problem").asString())
                .contains("phải là số nguyên không quá 2,1 tỷ (INT)");
        String item = url("/" + proposal.path("id").asLong() + "/items/" + dung);
        call("admin", put(item), Map.of("properties", Map.of("tên", "Phạm Thị Dung", "tuổi", "28")))
                .andExpect(status().isOk());
        assertThat(decide(proposal, "ACCEPT", dung).path("changed").asInt()).isEqualTo(1);
        assertThat(company.content(graph)).contains("Phạm Thị Dung");
        call("admin", put(item), Map.of("properties", Map.of("tên", "Khác"))).andExpect(status().isBadRequest());
        long eight = item(proposal, "8").path("id").asLong();
        assertThat(item(waitFor(proposal.path("id").asLong()), "8")
                        .path("problem")
                        .asString())
                .isNotEmpty();
        call(
                        "admin",
                        put(url("/" + proposal.path("id").asLong() + "/items/" + eight)),
                        Map.of("name", "8", "properties", Map.of("mã", "K8")))
                .andExpect(status().isOk());
        assertThat(decide(proposal, "ACCEPT", eight).path("changed").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Loại một đỉnh thì loại luôn cạnh của nó, đưa lại được; nhận một cạnh thì nhận luôn hai đỉnh")
    void keepsEdgesWithTheirEnds() throws Exception {
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(entity("người", "Dung"), entity("người", "Nam"), entity("ghi_chú", "x")),
                List.of(relation("quen", "Dung", "Nam")))));
        JsonNode proposal = read("…");
        long dung = item(proposal, "Dung").path("id").asLong();
        assertThat(decide(proposal, "REJECT", dung).path("changed").asInt()).isEqualTo(2);
        JsonNode now = waitFor(proposal.path("id").asLong());
        long edge = item(now, "").path("id").asLong();
        assertThat(item(now, "").path("status").asString()).isEqualTo("REJECTED");
        decide(proposal, "RESTORE", edge);
        assertThat(item(waitFor(proposal.path("id").asLong()), "")
                        .path("problem")
                        .asString())
                .contains("'Dung' ở đầu cạnh đã bị loại");
        decide(proposal, "RESTORE", dung);
        assertThat(decide(proposal, "ACCEPT", edge).path("changed").asInt()).isEqualTo(3);
        assertThat(waitFor(proposal.path("id").asLong()).path("pending").asInt())
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Cạnh còn thiếu thông tin thì chưa ghi, và cũng chưa ghi hai đỉnh của nó; ngày sửa tay được "
            + "viết lại cùng kiểu với ngày AI đọc được")
    void waitsForIncompleteEdges() throws Exception {
        schemas.run(graph, """
                schema.propertyKey('từ_ngày').asDate().create();
                schema.edgeLabel('thuê').link('người', 'công_ty').properties('từ_ngày').create();
                """);
        fake.answers(json.writeValueAsString(new ExtractionResult(
                List.of(entity("người", "Dung"), entity("công_ty", "Gió Mới")),
                List.of(relation("thuê", "Dung", "Gió Mới")))));
        String before = company.content(graph);
        JsonNode proposal = read("…");
        long edge = item(proposal, "").path("id").asLong();
        JsonNode decided = decide(proposal, "ACCEPT", edge);
        assertThat(decided.path("changed").asInt()).isZero();
        assertThat(decided.path("failed").get(0).path("problem").asString()).isEqualTo("Còn thiếu: từ_ngày");
        assertThat(company.content(graph)).isEqualTo(before);
        call(
                        "admin",
                        put(url("/" + proposal.path("id").asLong() + "/items/" + edge)),
                        Map.of("properties", Map.of("từ_ngày", "2025-2-1")))
                .andExpect(status().isOk());
        assertThat(item(waitFor(proposal.path("id").asLong()), "")
                        .path("properties")
                        .path("từ_ngày")
                        .asString())
                .isEqualTo("2025-02-01 00:00:00.000");
        assertThat(decide(proposal, "ACCEPT", edge).path("changed").asInt()).isEqualTo(3);
    }

    @Test
    @DisplayName("Dịch vụ hỏng giữa chừng thì giữ những gì đã đọc, làm tiếp chỉ đọc phần "
            + "còn lại; xóa đề xuất đang đọc thì tác vụ dừng")
    void continues() throws Exception {
        fake.answers(request -> request.text().contains("Phần 5.")
                ? Reply.error(400, "hết tiền")
                : Reply.text(json.writeValueAsString(new ExtractionResult(
                        request.text().contains("Phần 0.") ? List.of(entity("người", "Dung")) : List.of(),
                        List.of()))));
        JsonNode proposal = read(chunks(8));
        long id = proposal.path("id").asLong();
        assertThat(proposal.path("status").asString()).isEqualTo("STOPPED");
        assertThat(proposal.path("message").asString()).contains("hết tiền");
        assertThat(proposal.path("items").size()).isEqualTo(1);
        int left = proposal.path("total").asInt() - proposal.path("done").asInt();
        assertThat(left).isPositive();
        fake.answers(json.writeValueAsString(
                new ExtractionResult(List.of(entity("người", "Dung", "tuổi", "28")), List.of())));
        call("admin", post(url("/" + id + "/resume")), Map.of()).andExpect(status().isOk());
        JsonNode done = waitFor(id);
        assertThat(done.path("status").asString()).isEqualTo("READY");
        assertThat(done.path("items").get(0).path("properties").path("tuổi").asInt())
                .isEqualTo(28);
        assertThat(fake.received).hasSize(left);
        call("admin", post(url("/" + id + "/resume")), Map.of()).andExpect(status().isBadRequest());
        web.perform(delete(url("/" + id)).with(people.as("admin"))).andExpect(status().isOk());
        assertThat(sql.sql("select count(*) from proposal_item where proposal_id = ?")
                        .param(id)
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    @DisplayName("AI-1: mô hình chỉ thấy phần schema người gửi được xem; người khác không thấy đề xuất; ghi "
            + "bằng đúng quyền người duyệt")
    void permissions() throws Exception {
        people.limit("ghi_nguoi", "DEFAULT", graph.name(), "rwx", "[\"người\"]", "[]");
        people.limit("ghi_nguoi_khac", "DEFAULT", graph.name(), "rwx", "[\"người\"]", "[]");
        people.limit("chi_doc_het", "DEFAULT", graph.name(), "rx", null, null);
        fake.answers(json.writeValueAsString(
                new ExtractionResult(List.of(entity("người", "Dung"), entity("công_ty", "Mới")), List.of())));
        long id = data(call("ghi_nguoi", post(url("")), Map.of("name", "Của tôi", "text", "Dung làm ở Mới")))
                .path("id")
                .asLong();
        JsonNode proposal = waitFor(id);
        assertThat(proposal.path("items").size()).isEqualTo(1);
        assertThat(fake.last().text()).contains("- người (").doesNotContain("công_ty (");
        web.perform(get(url("/" + id)).with(people.as("ghi_nguoi_khac"))).andExpect(status().isNotFound());
        web.perform(get(url("")).with(people.as("ghi_nguoi_khac")))
                .andExpect(jsonPath("$.data.total").value(0));
        web.perform(get(url("")).with(people.as("ghi_nguoi")))
                .andExpect(jsonPath("$.data.records[0].pending").value(1));
        web.perform(get(url("/" + id)).with(people.as("chi_doc_het")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].problem").value(containsString("không có quyền ghi")));
        call("chi_doc_het", post(url("/" + id + "/decisions")), Map.of("decision", "ACCEPT"))
                .andExpect(status().isForbidden());
        call("ghi_nguoi", post(url("/" + id + "/decisions")), Map.of("decision", "ACCEPT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.changed").value(1));
        call("ghi_nguoi", post(url("/schema")), Map.of("text", "x")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Gợi ý schema: câu lệnh chạy được ngay, tên lạ được dọn, loại đã có không khai báo lại, và "
            + "chưa đổi gì cho tới khi người dùng chạy")
    void suggestsSchema() throws Exception {
        fake.answers("""
                {"vertices": [
                    {"name": "dự án", "key": "mã 'số'", "fields": [{"name": "mã 'số'", "type": "TEXT"}, {"name": "ngày_bắt_đầu", "type": "date"}, {"name": "kinh_phí", "type": "tiền"}]},
                    {"name": "người", "key": "tên", "fields": []},
                    {"name": "sự_cố", "key": "", "fields": [{"name": "kinh_phí", "type": "INT"}]}],
                 "edges": [{"name": "phụ trách", "from": "người", "to": "dự án", "fields": [{"name": "từ_ngày", "type": "DATE"}]}]}""");
        JsonNode suggestion = data(call(
                "admin",
                post(url("/schema")),
                Map.of("text", "An phụ trách dự án Bình Minh.", "note", "Chỉ cần dự án")));
        assertThat(suggestion.path("problem").isNull()).isTrue();
        assertThat(suggestion.path("vertices").path(0).path("name").asString()).isEqualTo("dự_án");
        assertThat(suggestion.path("vertices").path(0).path("properties")).hasSize(3);
        String script = suggestion.path("script").asString();
        assertThat(script)
                .contains(
                        "schema.vertexLabel('dự_án').properties('mã_số', 'ngày_bắt_đầu', "
                                + "'kinh_phí').primaryKeys('mã_số')",
                        "schema.propertyKey('kinh_phí').asText()",
                        "schema.propertyKey('ngày_bắt_đầu').asDate()",
                        ".useAutomaticId()",
                        "schema.edgeLabel('phụ_trách').link('người', 'dự_án')")
                .doesNotContain("vertexLabel('người')");
        assertThat(fake.last().text())
                .contains("Chỉ cần dự án", "đừng ghi lại", "người (tên")
                .containsSubsequence("\"vertices\"", "\"key\"", "\"edges\"");
        assertThat(schemas.of(graph).vertexLabels())
                .noneMatch(label -> label.name().equals("dự_án"));
        CurrentUser.asSystem(() -> {
            schemas.run(graph, script);
            return null;
        });
        assertThat(schemas.of(graphs.find(graph.id()).orElseThrow())
                        .vertexLabel("dự_án")
                        .primaryKeys())
                .containsExactly("mã_số");

        fake.answers("{\"vertices\": [], \"edges\": [{\"name\": \"thuộc\", \"from\": \"người\", \"to\": "
                + "\"phòng\", \"fields\": []}]}");
        assertThat(data(call("admin", post(url("/schema")), Map.of("text", "x")))
                        .path("problem")
                        .asString())
                .contains("phòng");
    }

    @Test
    @DisplayName("Không đặt tên thì đề xuất mang mấy chữ đầu của văn bản, không cắt giữa một từ")
    void namesFromText() throws Exception {
        fake.answers("{\"entities\": [], \"relations\": []}");
        String text = "\n  Họp dự án Bình Minh ngày 12 tháng 3 tại phòng họp lớn tầng hai của tòa nhà mới\nDòng sau";
        JsonNode proposal = data(call("admin", post(url("")), Map.of("name", " ", "text", text)));
        assertThat(proposal.path("name").asString())
                .isEqualTo("Họp dự án Bình Minh ngày 12 tháng 3 tại phòng họp lớn tầng…");
        waitFor(proposal.path("id").asLong());
    }

    @Test
    @DisplayName("AI-5: chưa cho gửi nội dung thì không gửi văn bản đi; đồ thị chưa có schema thì nhắc khai báo trước")
    void refuses() throws Exception {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        call("admin", post(url("")), Map.of("name", "x", "text", "x")).andExpect(status().isConflict());
        call("admin", post(url("/schema")), Map.of("text", "x")).andExpect(status().isConflict());
        assertThat(fake.received).isEmpty();
        CurrentUser.asSystem(() -> settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, true)));
        call("admin", post(url("")), Map.of("name", "x", "text", " ")).andExpect(status().isBadRequest());
        graph = CurrentUser.asSystem(() -> lifecycle.create("DEFAULT", graph.name() + "2", null, null));
        call("admin", post(url("")), Map.of("name", "x", "text", "x"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("cấu trúc")));
    }
}

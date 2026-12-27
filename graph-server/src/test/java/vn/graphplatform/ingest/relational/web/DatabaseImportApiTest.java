package vn.graphplatform.ingest.relational.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.ingest.job.application.Sheets;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Dựng đồ thị từ cơ sở dữ liệu, đi từ ngoài vào. */
@AppTest
class DatabaseImportApiTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PASSWORD = System.getenv().getOrDefault("GRAPH_TEST_POSTGRES_PASSWORD", "");

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    Sheets sheets;

    private final String[] server = System.getenv()
            .getOrDefault("GRAPH_TEST_POSTGRES", "localhost:1/d/u")
            .split("[:/]");
    private Graph graph;

    @BeforeEach
    void create() {
        people.add("quan.tri", "DEFAULT", null);
        people.add("nguoi.sua", "DEFAULT", "Người sửa");
        graph = sheets.lifecycle.create("DEFAULT", Sheets.name(), null, null);
    }

    private String form(String host, String more) {
        return ("{\"name\": \"Công ty\", \"config\": {\"kind\": \"POSTGRESQL\", \"host\": \"%s\", \"port\": %s, "
                        + "\"database\": \"%s\", \"username\": \"%s\"}, \"password\": %s, %s}")
                .formatted(host, server[1], server[2], server[3], JSON.writeValueAsString(PASSWORD), more);
    }

    private ResultActions send(String path, String body, String name) throws Exception {
        return web.perform(post("/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + "/imports/database" + path)
                .contentType("application/json")
                .content(body)
                .with(people.as(name)));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    @Test
    @DisplayName("ING-6, ING-7, ING-13: chỉ quản trị không gian dựng được, và chỉ nối tới máy chủ được phép")
    void whoMayBuild() throws Exception {
        String tables = "\"tables\": [{\"schema\": \"public\", \"table\": \"t\"}]";
        send("/plan", form("localhost", tables), "nguoi.sua").andExpect(status().isForbidden());
        send("/plan", form("may.la", tables), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("GRAPH_INGEST_HOSTS")));
        send("/plan", form("localhost", "\"tables\": []"), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chưa chọn bảng nào"));
        send("", form("localhost", "\"tables\": []"), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Chưa có phương án")));
        send("/plan", "{}", "quan.tri").andExpect(status().isBadRequest());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GRAPH_TEST_POSTGRES", matches = ".+")
    @DisplayName("ING-13: đọc một PostgreSQL thật, xin đề xuất, dựng, rồi dựng lại khi bảng có thêm dòng và thêm cột")
    void buildsFromPostgres() throws Exception {
        String schema = "c_" + UUID.randomUUID().toString().substring(0, 8);
        String url = "jdbc:postgresql://%s:%s/%s?currentSchema=%s".formatted(server[0], server[1], server[2], schema);
        try (Connection connection = DriverManager.getConnection(url, server[3], PASSWORD);
                Statement sql = connection.createStatement()) {
            sql.execute("""
                    create schema %s;
                    create table "phòng" ("mã" serial primary key, "tên" text);
                    create table "phongX" (a int);
                    create table "nhân viên" ("mã" bigint primary key, "tên" text not null, "mã phòng" int references "phòng", "quản lý" bigint references "nhân viên", "lương" numeric(12, 2));
                    create table "dự_án" (id uuid primary key default gen_random_uuid(), "tên" text);
                    create table "tham_gia" ("nhân viên" bigint references "nhân viên", "dự án" uuid references "dự_án", "vai trò" text, primary key ("nhân viên", "dự án"));
                    insert into "phòng" ("tên") values ('Kỹ thuật'), ('Kế toán');
                    insert into "nhân viên" values (1, 'An', 1, null, 100.5), (2, 'Bình', 1, 1, 70), (3, 'Chi', 2, 1, null);
                    insert into "dự_án" ("tên") values ('Cầu');
                    insert into "tham_gia" select n."mã", d.id, 'thợ' from "nhân viên" n, "dự_án" d where n."mã" > 1;
                    """.formatted(schema));
            String tables = "\"tables\": [%s]"
                    .formatted(String.join(
                            ", ",
                            List.of("phòng", "nhân viên", "dự_án", "tham_gia").stream()
                                    .map(name -> "{\"schema\": \"%s\", \"table\": \"%s\"}".formatted(schema, name))
                                    .toList()));
            ResultActions proposed = send("/plan", form(server[0], tables), "quan.tri")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.tables[1].label").value("nhân_viên"))
                    .andExpect(jsonPath("$.data.tables[3].use").value("EDGE"));
            String plan = JSON.writeValueAsString(read(proposed, "$.data"));
            List<Integer> first = build(plan);
            assertThat(people()).containsExactlyInAnyOrder("An 100.5", "Bình 70.0", "Chi null");
            assertThat(edges("mã_phòng")).isEqualTo(3);
            assertThat(edges("quản_lý")).isEqualTo(2);
            assertThat(edges("tham_gia")).isEqualTo(2);

            sql.execute("alter table \"nhân viên\" add \"tuổi\" int; insert into \"nhân "
                    + "viên\" values (4, 'Dũng', 2, 3, 5, 30)");
            String again = JSON.writeValueAsString(read(send("/plan", form(server[0], tables), "quan.tri"), "$.data"));
            assertThat(build(again))
                    .as("sửa đúng những việc nhập của lần trước")
                    .isEqualTo(first);
            assertThat(people()).hasSize(4).contains("Dũng 5.0");
            assertThat(edges("quản_lý")).isEqualTo(3);
            assertThat(sheets.schemas
                            .of(sheets.graphs.find(graph.id()).orElseThrow())
                            .vertexLabel("nhân_viên")
                            .property("tuổi"))
                    .isPresent();

            sql.execute("drop schema %s cascade".formatted(schema));
            send("", form(server[0], "\"plan\": " + plan), "quan.tri")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value(containsString("Không có bảng")));
        }
    }

    /** Dựng rồi chờ nhập xong. Trả về số hiệu các việc nhập. */
    private List<Integer> build(String plan) throws Exception {
        List<Integer> jobs = read(
                send("", form(server[0], "\"plan\": " + plan), "quan.tri").andExpect(status().isOk()),
                "$.data.jobs[*].id");
        for (int job : jobs) {
            Graph now = sheets.graphs.find(graph.id()).orElseThrow();
            assertThat(sheets.await(sheets.running
                                    .list(sheets.imports.get(now, job))
                                    .getFirst()
                                    .id())
                            .message())
                    .isNull();
        }
        return jobs;
    }

    private List<String> people() {
        return CurrentUser.asSystem(() -> sheets.data.read(
                graph,
                view -> view.vertices(Search.label("nhân_viên"))
                        .map(one -> one.properties().get("tên") + " "
                                + one.properties().get("lương"))
                        .toList()));
    }

    private long edges(String label) {
        return CurrentUser.asSystem(() ->
                sheets.data.read(graph, view -> view.edges(Search.label(label)).count()));
    }
}

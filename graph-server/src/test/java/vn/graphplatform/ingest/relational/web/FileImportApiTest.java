package vn.graphplatform.ingest.relational.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.ingest.job.application.Sheets;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Dựng đồ thị từ một bộ file, đi từ ngoài vào: tải lên, xin đề xuất, dựng, rồi dựng lại bằng file mới. */
@AppTest
class FileImportApiTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SPACE = "/api/v1.3/graphspaces/DEFAULT";
    private static final String PEOPLE = "mã người;họ tên;ngày sinh;lương;mã quản lý;mã nơi "
            + "ở\nNG01;An;31/1/1990;12,5;;01\nNG02;Bình;1/2/1992;8;NG01;02\n";
    private static final String CALLS =
            "{\"mã cuộc gọi\": \"C1\", \"mã người gọi\": \"NG01\", \"mã người nghe\": \"NG02\", \"giây\": 30}\n"
                    + "{\"mã cuộc gọi\": \"C2\", \"mã người gọi\": \"NG01\", \"mã "
                    + "người nghe\": \"NG02\", \"giây\": 5}\n";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    Sheets sheets;

    private Graph graph;

    @BeforeEach
    void create() {
        people.add("quan.tri", "DEFAULT", null);
        people.add("nguoi.xem", "DEFAULT", "Người xem");
        graph = sheets.lifecycle.create("DEFAULT", Sheets.name(), null, null);
    }

    private Map<String, Object> upload(String name, String content) throws Exception {
        return read(
                web.perform(post(SPACE + "/datasources/files/tables")
                                .param("name", name)
                                .contentType("application/octet-stream")
                                .content(content.getBytes(StandardCharsets.UTF_8))
                                .with(people.as("quan.tri")))
                        .andExpect(status().isOk()),
                "$.data[0]");
    }

    private List<Map<String, Object>> files(String people) throws Exception {
        List<Map<String, Object>> files = new ArrayList<>();
        files.add(upload("Người.csv", people));
        files.add(upload("Nơi ở.csv", "mã,tên\n01,Hà Nội\n02,Huế\n"));
        files.add(upload("Gọi cho.jsonl", CALLS));
        files.add(upload("Sức khỏe.csv", "mã người,nhóm máu\nNG01,O\nNG02,AB\n"));
        return files;
    }

    private ResultActions send(String path, Object body, String name) throws Exception {
        return web.perform(post(SPACE + "/graphs/" + graph.name() + "/imports/files" + path)
                .contentType("application/json")
                .content(JSON.writeValueAsString(body))
                .with(people.as(name)));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private List<Integer> build(List<Map<String, Object>> files) throws Exception {
        Object plan = read(
                send("/plan", Map.of("files", files, "accept_suggestions", true), "quan.tri")
                        .andExpect(status().isOk()),
                "$.data");
        List<Integer> jobs = read(
                send("", Map.of("name", "Bộ mẫu", "files", files, "plan", plan), "quan.tri")
                        .andExpect(status().isOk()),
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
                view -> view.vertices(Search.label("người"))
                        .map(one -> "%s %s %s %s"
                                .formatted(
                                        one.properties().get("họ_tên"),
                                        one.properties().get("lương"),
                                        one.properties().get("nhóm_máu"),
                                        one.properties().get("ngày_sinh")))
                        .toList()));
    }

    private long edges(String label) {
        return CurrentUser.asSystem(() ->
                sheets.data.read(graph, view -> view.edges(Search.label(label)).count()));
    }

    @Test
    @DisplayName("ING-14: người dùng đồng ý với các gợi ý thì bộ file nối nhau thành một đồ thị; thông tin thêm "
            + "gộp vào người; dựng lại thì sửa đúng việc cũ")
    void buildsFromFiles() throws Exception {
        List<Map<String, Object>> files = files(PEOPLE);
        send("/plan", Map.of("files", files), "quan.tri")
                .andExpect(jsonPath("$.data.tables[*].use").value(everyItem(is("VERTEX"))))
                .andExpect(jsonPath("$.data.tables[0].links[*].label").value(contains("mã_quản_lý", "mã_nơi_ở")))
                .andExpect(jsonPath("$.data.tables[0].links[*].use").value(everyItem(is(false))))
                .andExpect(
                        jsonPath("$.data.tables[0].links[1].evidence.matched").value(2));
        List<Integer> first = build(files);
        assertThat(people()).containsExactlyInAnyOrder("An 12.5 O 1990-01-31T00:00", "Bình 8.0 AB 1992-02-01T00:00");
        assertThat(edges("mã_người_gọi"))
                .as("mỗi cuộc gọi là một đỉnh, nối tới người gọi")
                .isEqualTo(2);
        assertThat(edges("mã_nơi_ở")).isEqualTo(2);
        assertThat(edges("mã_quản_lý")).isEqualTo(1);
        send("/plan", Map.of("files", files), "quan.tri")
                .andExpect(jsonPath("$.data.tables[*].use").value(contains("VERTEX", "VERTEX", "VERTEX", "EXTEND")))
                .andExpect(jsonPath("$.data.tables[*].links[*].use").value(everyItem(is(true))));

        assertThat(build(files(PEOPLE + "NG03;Chi;5/5/2000;7;NG02;01\n")))
                .as("sửa đúng những việc nhập của lần trước")
                .isEqualTo(first);
        assertThat(people()).hasSize(3).contains("Chi 7.0 null 2000-05-05T00:00");
    }

    @Test
    @DisplayName(
            "ING-14: đồ thị khác nhập bộ trùng tên thì có nguồn riêng, nguồn của đồ thị trước giữ nguyên file của nó")
    void doesNotTouchSourcesOfOtherGraphs() throws Exception {
        build(files(PEOPLE));
        Map<String, String> before = sources();
        graph = CurrentUser.asSystem(() -> sheets.lifecycle.create("DEFAULT", Sheets.name(), null, null));
        List<Integer> second = build(files(PEOPLE));
        assertThat(sources()).containsAllEntriesOf(before).hasSize(before.size() + 4);
        assertThat(build(files(PEOPLE)))
                .as("nhập lại thì dùng đúng việc và nguồn của đồ thị này")
                .isEqualTo(second);
        assertThat(sources()).containsAllEntriesOf(before).hasSize(before.size() + 4);
    }

    /** Tên nguồn của các bộ file trong bài này → file mà nó đang trỏ tới. */
    private Map<String, String> sources() throws Exception {
        List<Map<String, Object>> all = read(
                web.perform(get(SPACE + "/datasources").param("page_size", "-1").with(people.as("quan.tri"))),
                "$.data.records");
        return all.stream()
                .filter(source -> source.get("name").toString().startsWith("Bộ mẫu"))
                .collect(Collectors.toMap(
                        source -> source.get("name").toString(),
                        source -> ((Map<?, ?>) source.get("config")).get("file").toString()));
    }

    private List<String> properties() {
        return CurrentUser.asSystem(() -> sheets.data.read(
                graph,
                view -> view.schema().properties().stream()
                        .map(PropertyKey::name)
                        .toList()));
    }

    @Test
    @DisplayName("ING-14: lần sau có cột toàn số tròn hay vài ô viết sai thì vẫn dùng thuộc tính cũ; ô sai "
            + "thành dòng hỏng, không sinh thêm thuộc tính")
    void keepsKnownTypes() throws Exception {
        build(files(PEOPLE));
        List<String> before = properties();
        String next = PEOPLE.lines().findFirst().orElseThrow()
                + "\nNG01;An;31/1/1990;13;;01\nNG02;Bình;chưa rõ;9;NG01;02\nNG04;Dũng;6/6/2001;6;NG01;01\n";
        List<Integer> jobs = build(files(next));
        assertThat(properties()).containsExactlyInAnyOrderElementsOf(before);
        assertThat(people())
                .containsExactlyInAnyOrder(
                        "An 13.0 O 1990-01-31T00:00", "Bình 8.0 AB 1992-02-01T00:00", "Dũng 6.0 null 2001-06-06T00:00");
        Graph now = sheets.graphs.find(graph.id()).orElseThrow();
        assertThat(jobs.stream()
                        .mapToLong(job -> sheets.running
                                .list(sheets.imports.get(now, job))
                                .getFirst()
                                .rowsFailed())
                        .sum())
                .isEqualTo(1);
    }

    @Test
    @DisplayName("ING-14: người chỉ được xem thì không dựng được; thiếu file, thiếu phương án, file đã mất hay "
            + "chọn khóa lạ đều được báo rõ")
    void refuses() throws Exception {
        List<Map<String, Object>> files = files(PEOPLE);
        send("/plan", Map.of("files", files), "nguoi.xem").andExpect(status().isForbidden());
        send("/plan", Map.of(), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chưa có file nào"));
        send("", Map.of("name", "x", "files", files), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Chưa có phương án")));
        send("/plan", Map.of("files", files, "keys", Map.of("người", List.of("lạ"))), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("không có cột đã chọn")));
        send("/plan", Map.of("files", files, "keys", Map.of("nơi_ở", List.of("tên"))), "quan.tri")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tables[1].fields[?(@.key == true)].column")
                        .value(contains("tên")));
        send("/plan", Map.of("files", List.of(files.getFirst(), files.getFirst())), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Có hai file cùng tên 'người'")));
        Map<String, Object> lost = Map.of(
                "file",
                "00000000-0000-0000-0000-000000000000",
                "file_name",
                "mất.csv",
                "format",
                files.getFirst().get("format"));
        send("/plan", Map.of("files", List.of(lost)), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("File 'mất.csv'")));
    }
}

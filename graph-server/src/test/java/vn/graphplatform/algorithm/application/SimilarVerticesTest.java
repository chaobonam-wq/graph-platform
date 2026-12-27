package vn.graphplatform.algorithm.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/**
 * Sáu mươi người, mỗi người một số điện thoại và một tài khoản. Người gọi nhau qua số, chuyển tiền qua tài khoản. Trong
 * đó có cài sẵn: An và Bình cùng hay gọi cho ba người; Chi và Dung chuyển tiền nhiều và đều như nhau, nhưng cho những
 * người khác nhau; Em và Gấm cùng tuổi, cùng nghề.
 */
@AppTest
class SimilarVerticesTest {
    private static final int OTHERS = 54;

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

    @BeforeEach
    void create() {
        graph = lifecycle.create("DEFAULT", "g" + UUID.randomUUID().toString().substring(0, 8), null, null);
        g = "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name();
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tuổi').asInt().create();
                schema.propertyKey('nghề').asText().create();
                schema.propertyKey('lúc').asInt().create();
                schema.propertyKey('số tiền').asLong().create();
                schema.propertyKey('từ năm').asInt().create();
                schema.vertexLabel('tỉnh').useCustomizeStringId().create();
                schema.vertexLabel('người').useCustomizeStringId().properties('tên', 'tuổi', 'nghề').nullableKeys('tuổi', 'nghề').displayFields('tên').create();
                schema.vertexLabel('số').useCustomizeStringId().create();
                schema.vertexLabel('tài khoản').useCustomizeStringId().create();
                schema.edgeLabel('ở').link('người', 'tỉnh').properties('từ năm').create();
                schema.edgeLabel('của').link('số', 'người').create();
                schema.edgeLabel('có').link('người', 'tài khoản').create();
                schema.edgeLabel('gọi').link('số', 'số').multiTimes().properties('lúc').sortKeys('lúc').create();
                schema.edgeLabel('chuyển').link('tài khoản', 'tài khoản').multiTimes().properties('lúc', 'số tiền').sortKeys('lúc').create();
                """);
        data.write(graph, editor -> {
            Random random = new Random(5);
            for (String city : List.of("Hà Nội", "Huế")) {
                editor.addVertex("tỉnh", city, Map.of());
            }
            for (String name : List.of("An", "Bình", "Chi", "Dung")) {
                add(editor, name, 20 + random.nextInt(50), "nghề " + random.nextInt(5));
            }
            for (String name : List.of("Em", "Gấm")) {
                add(editor, name, 88, "phi công");
            }
            for (int i = 0; i < OTHERS; i++) {
                add(editor, "p" + i, 20 + random.nextInt(50), "nghề " + random.nextInt(5));
            }
            for (int i = 0; i < 100; i++) {
                call(editor, "p" + random.nextInt(OTHERS), "p" + random.nextInt(OTHERS), i);
            }
            for (String name : List.of("An", "Bình")) {
                for (int i = 0; i < 3; i++) {
                    for (int time = 0; time < 4; time++) {
                        call(editor, name, "p" + i, 200 + time);
                    }
                }
            }
            for (int i = 0; i < 20; i++) {
                pay(editor, "Chi", "p" + (10 + i % 4), i, 50_000_000);
                pay(editor, "Dung", "p" + (20 + i % 4), i, 51_000_000);
                pay(editor, "p" + (30 + i), "p" + (31 + i), i, 100_000 * (1 + random.nextInt(9)));
            }
            return null;
        });
    }

    private static void add(GraphWriteSession editor, String name, int age, String job) {
        editor.addVertex("người", name, Map.of("tên", "Tên " + name, "tuổi", age, "nghề", job));
        editor.addVertex("số", "số " + name, Map.of());
        editor.addVertex("tài khoản", "tk " + name, Map.of());
        editor.addEdge("ở", name, name.length() % 2 == 0 ? "Hà Nội" : "Huế", Map.of("từ năm", 1990 + age % 30));
        editor.addEdge("của", "số " + name, name, Map.of());
        editor.addEdge("có", name, "tk " + name, Map.of());
    }

    private static void call(GraphWriteSession editor, String from, String to, int time) {
        editor.addEdge("gọi", "số " + from, "số " + to, Map.of("lúc", time));
    }

    private static void pay(GraphWriteSession editor, String from, String to, int time, long money) {
        editor.addEdge("chuyển", "tk " + from, "tk " + to, Map.of("lúc", time, "số tiền", money));
    }

    private ResultActions find(String who, String vertex, String... by) throws Exception {
        return web.perform(get(g + "/algorithms/similar")
                .param("vertex", vertex)
                .param("by", String.join(",", by))
                .with(people.as(who)));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    /** Một con số của đỉnh giống nhất. */
    private static double number(ResultActions answer, String path) throws Exception {
        return SimilarVerticesTest.<Number>read(answer, "$.data.similar[0]." + path)
                .doubleValue();
    }

    private int compute() throws Exception {
        return compute("fastrp");
    }

    private int compute(String algorithm) throws Exception {
        int id = read(
                web.perform(post(g + "/algorithms/olap/" + algorithm)
                        .contentType("application/json")
                        .content("{}")
                        .with(people.as("admin"))),
                "$.data.task_id");
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!((String) read(task(id), "$.data.status")).matches("SUCCESS|FAILED")) {
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(20);
        }
        return id;
    }

    private ResultActions task(int id) throws Exception {
        return web.perform(get(g + "/algorithms/olap/" + id).with(people.as("admin")));
    }

    @Test
    @DisplayName("ALG-7: hai người gọi cho cùng những người thì giống nhau về quan hệ, dù chỉ các số điện thoại "
            + "của họ nối với nhau, và nói được vì sao")
    void sameCircle() throws Exception {
        find("admin", "An")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.computed_at").isEmpty())
                .andExpect(jsonPath("$.data.preparing").isEmpty());
        int id = compute();
        task(id).andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.summary.owned").value("số, tài khoản"));

        ResultActions found = find("admin", "An", "RELATIONS").andExpect(status().isOk());
        found.andExpect(jsonPath("$.data.known").value(true))
                .andExpect(jsonPath("$.data.computed_at").isNotEmpty())
                .andExpect(jsonPath("$.data.similar[0].vertex.id").value("Bình"))
                .andExpect(jsonPath("$.data.similar[0].vertex.name").value("Tên Bình"))
                .andExpect(jsonPath("$.data.similar[0].direct").isEmpty())
                .andExpect(jsonPath("$.data.similar[0].shared[0].label").value("người"))
                .andExpect(jsonPath("$.data.similar[0].alike[0].way.relation").value("gọi"))
                .andExpect(jsonPath("$.data.similar[0].alike[0].way.outgoing").value(true))
                .andExpect(jsonPath("$.data.similar[0].alike[0].count").value(12))
                .andExpect(jsonPath("$.data.similar[0].alike[0].other").value(12));
        assertThat(SimilarVerticesTest.<List<String>>read(found, "$.data.similar[0].shared[*].id"))
                .contains("p0", "p1", "p2");
        assertThat(SimilarVerticesTest.<List<Number>>read(found, "$.data.similar[*].score").stream()
                        .map(Number::doubleValue)
                        .toList())
                .isSortedAccordingTo(Comparator.reverseOrder())
                .allMatch(score -> score > 0 && score <= 1);
        // Người được gọi thì nối thẳng với người gọi.
        find("admin", "p0", "RELATIONS")
                .andExpect(jsonPath("$.data.similar[?(@.vertex.id == 'An')].direct[0].relation")
                        .value("gọi"));
        // Số điện thoại cũng tìm được số giống nó.
        find("admin", "số An", "RELATIONS")
                .andExpect(jsonPath("$.data.similar[0].vertex.id").value("số Bình"));
    }

    @Test
    @DisplayName("ALG-7: giống về hoạt động thì không cần chung ai, giống về đặc điểm thì chỉ xét thuộc tính; "
            + "bỏ trống thì xét quan hệ và hoạt động")
    void otherAspects() throws Exception {
        compute();
        find("admin", "Chi", "ACTIVITY")
                .andExpect(jsonPath("$.data.similar[0].vertex.id").value("Dung"))
                .andExpect(jsonPath("$.data.similar[0].alike[0].count").value(20))
                .andExpect(jsonPath("$.data.similar[0].alike[0].amounts[?(@.property == 'số tiền')].mean")
                        .value(5.0E7))
                .andExpect(jsonPath("$.data.similar[0].alike[0].amounts[?(@.property == 'số tiền')].other")
                        .value(5.1E7));
        find("admin", "Em", "TRAITS")
                .andExpect(jsonPath("$.data.similar[0].vertex.id").value("Gấm"))
                .andExpect(jsonPath("$.data.similar[0].score").value(1.0));
        ResultActions both = find("admin", "Chi");
        assertThat(number(both, "score"))
                .isCloseTo((number(both, "scores.RELATIONS") + number(both, "scores.ACTIVITY")) / 2, within(0.0015));
        // Tỉnh không có thuộc tính nào để so.
        find("admin", "Huế", "TRAITS")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Hãy chọn thêm mặt khác")));
        find("admin", "không có ai").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("ALG-8: mỗi đồ thị giữ một bộ vector mới nhất, không bị kết quả khác đẩy đi; đỉnh thêm sau đó "
            + "thì báo là chưa có, đỉnh đã xóa thì không hiện")
    void keepsNewestVectors() throws Exception {
        int old = compute();
        int id = compute();
        assertThat(CurrentUser.asSystem(() -> results.find(graph, old))).isNull();
        for (int i = 0; i <= AlgorithmResults.KEEP; i++) {
            compute("degree");
        }
        assertThat(CurrentUser.asSystem(() -> results.vectors(graph).id())).isEqualTo(id);
        web.perform(get(g + "/algorithms/olap/" + id + "/rows").with(people.as("admin")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Tìm đỉnh giống")));

        CurrentUser.asSystem(() -> data.write(graph, editor -> editor.addVertex("người", "Mới", Map.of("tên", "Mới"))));
        find("admin", "Mới")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.known").value(false))
                .andExpect(jsonPath("$.data.similar").isEmpty());
        CurrentUser.asSystem(() -> data.write(graph, editor -> {
            editor.removeVertex("Bình");
            return null;
        }));
        assertThat(SimilarVerticesTest.<List<String>>read(
                        find("admin", "An", "RELATIONS"), "$.data.similar[*].vertex.id"))
                .isNotEmpty()
                .doesNotContain("Bình");
    }

    @Test
    @DisplayName("ALG-9: chỉ người xem được cả đồ thị mới tính và tìm được, vì điểm "
            + "số nói lên cả phần dữ liệu họ không thấy")
    void needsWholeGraph() throws Exception {
        people.limit("ha.phong", "DEFAULT", graph.name(), "wdx", "[\"người\", \"tỉnh\"]", "[\"ở\"]");
        compute();
        find("ha.phong", "An")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("xem cả đồ thị")));
        int id = read(
                web.perform(post(g + "/algorithms/olap/fastrp")
                        .contentType("application/json")
                        .content("{}")
                        .with(people.as("ha.phong"))),
                "$.data.task_id");
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!"FAILED".equals(read(task(id), "$.data.status"))) {
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(20);
        }
        find("admin", "An")
                .andExpect(jsonPath("$.data.failure").value(containsString("cả đồ thị")))
                .andExpect(jsonPath("$.data.similar[0].vertex.id").value("Bình"));
    }
}

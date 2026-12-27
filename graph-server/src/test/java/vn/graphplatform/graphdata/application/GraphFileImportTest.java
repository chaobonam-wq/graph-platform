package vn.graphplatform.graphdata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.Fixture;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

@AppTest
class GraphFileImportTest {
    @Autowired
    Fixture app;

    @Autowired
    People people;

    @Autowired
    MockMvc web;

    @Autowired
    JsonMapper json;

    private ResultActions send(String who, Graph graph, String content) throws Exception {
        // MockMvc xóa người đang đăng nhập sau mỗi lần gọi, còn phần sau của bài thử vẫn cần đọc đồ thị.
        SecurityContext before = SecurityContextHolder.getContext();
        ResultActions answer =
                web.perform(multipart("/api/v1.3/graphspaces/" + graph.space() + "/graphs/" + graph.name() + "/import")
                        .file(new MockMultipartFile(
                                "file", "hinh.json", "application/json", content.getBytes(StandardCharsets.UTF_8)))
                        .with(people.as(who)));
        SecurityContextHolder.setContext(before);
        return answer;
    }

    /** Đúng thứ mà nút xuất JSON của khung vẽ ghi ra. */
    private String export(Graph graph, List<Object> ids) {
        return json.writeValueAsString(app.data.<Map<String, Object>>read(
                graph,
                view -> GraphJson.of(
                        ids.stream().map(view::vertex).toList(),
                        ids.stream()
                                .flatMap(id -> view.edges(id, Direction.OUT, List.of()))
                                .toList())));
    }

    @Test
    @DisplayName("ELE-16: file xuất ra nhập lại được, vào chính đồ thị đó hay đồ thị khác có cùng cấu trúc")
    void bringsBackWhatWasExported() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of("tuổi", 30));
        app.person(graph, "Bình", Map.of());
        Vertex note = app.data.write(graph, editor -> editor.addVertex("ghi chú", null, Map.of("tên", "x")));
        app.data.write(graph, editor -> editor.addEdge("quen", "1:An", "1:Bình", Map.of()));
        String file = export(graph, List.of("1:An", "1:Bình", note.id()));

        app.data.write(graph, editor -> editor.removeVertex("1:An"));
        send("admin", graph, file)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vertices.length()").value(3))
                .andExpect(jsonPath("$.data.edges.length()").value(1));
        assertThat(app.names(graph)).containsExactlyInAnyOrder("An", "Bình");
        assertThat(app.data.<Vertex>read(graph, view -> view.vertex("1:An")).properties())
                .containsEntry("tuổi", 30);
        assertThat(export(graph, List.of("1:An", "1:Bình", note.id())))
                .as("đỉnh tự sinh ID không bị nhân đôi")
                .isEqualTo(file);

        Graph other = app.graph(Fixture.SCHEMA);
        send("admin", other, file)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edges.length()").value(1));
        assertThat(app.names(other)).containsExactlyInAnyOrder("An", "Bình");
        app.assertConsistent(other);
    }

    @Test
    @DisplayName("ELE-16: một chỗ sai thì không ghi gì, và nói rõ sai ở đâu; người không được ghi thì không nhập được")
    void writesAllOrNothing() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        String good = "{\"label\": \"người\", \"properties\": {\"tên\": \"An\", \"~điểm\": 5}}";
        send(
                        "admin",
                        graph,
                        "{\"vertices\": [" + good
                                + ", {\"label\": \"người\", \"properties\": {\"tên\": \"Bình\", \"tuổi\": \"già\"}}]}")
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.message").value(containsString("Đỉnh thứ 2 trong file: 'tuổi' phải là số nguyên")));
        send(
                        "admin",
                        graph,
                        "{\"vertices\": [" + good
                                + "], \"edges\": [{\"label\": \"quen\", \"source\": \"1:An\", \"target\": \"1:Ma\"}]}")
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.message").value(containsString("Cạnh thứ 1 trong file")));
        assertThat(app.names(graph)).isEmpty();
        for (String wrong : List.of("không phải json", "[1, 2]", "{}", "null", "{\"vertices\": 5}")) {
            send("admin", graph, wrong).andExpect(status().isBadRequest());
        }
        send("admin", graph, "{\"vertices\": [" + good + "]}").andExpect(status().isOk());
        assertThat(app.names(graph)).containsExactly("An");
        people.limit("chi_doc_file", graph.space(), graph.name(), "", "[\"người\"]", "[]");
        send("chi_doc_file", graph, "{\"vertices\": [" + good + "]}").andExpect(status().isForbidden());
    }
}

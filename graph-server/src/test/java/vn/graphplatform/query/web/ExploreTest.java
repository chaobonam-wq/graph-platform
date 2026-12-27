package vn.graphplatform.query.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.application.ExploreService;
import vn.graphplatform.query.domain.Surroundings;
import vn.graphplatform.query.domain.Surroundings.Relation;
import vn.graphplatform.query.web.ExploreController.EdgeCondition;
import vn.graphplatform.query.web.ExploreController.ExpandRequest;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

@AppTest
class ExploreTest {
    @Autowired
    ExploreController explore;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    GraphSettings settings;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    /** An quen Bình từ 2020, Chi quen An từ 2024, An ghét Bình, và Dũng đứng một mình. */
    private Graph people() {
        Graph graph =
                lifecycle.create("DEFAULT", "g" + UUID.randomUUID().toString().substring(0, 8), null, null);
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('năm').asInt().create();
                schema.vertexLabel('người').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').properties('năm').nullableKeys('năm').create();
                schema.edgeLabel('ghét').link('người', 'người').create();
                """);
        data.write(graph, editor -> {
            for (String name : List.of("An", "Bình", "Chi", "Dũng")) {
                editor.addVertex("người", null, Map.of("tên", name));
            }
            editor.addEdge("quen", "1:An", "1:Bình", Map.of("năm", 2020));
            editor.addEdge("quen", "1:Chi", "1:An", Map.of("năm", 2024));
            return editor.addEdge("ghét", "1:An", "1:Bình", Map.of());
        });
        return graph;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> ids(Object answer, String kind) {
        Map<String, List<Map<String, Object>>> picture =
                (Map<String, List<Map<String, Object>>>) ((Map<String, Object>) answer).get("graph_view");
        return picture.get(kind).stream().map(element -> element.get("id")).toList();
    }

    private static boolean truncated(Object answer) {
        return (boolean) ((Map<?, ?>) answer).get("graph_truncated");
    }

    @Test
    @DisplayName("Xem trước đồ thị nhỏ thì thấy hết, kể cả đỉnh không có cạnh; đồ thị trống cũng trả về hình trống")
    void small() {
        Object all = explore.preview("DEFAULT", people().name());
        assertThat(ids(all, "vertices")).containsExactlyInAnyOrder("1:An", "1:Bình", "1:Chi", "1:Dũng");
        assertThat(ids(all, "edges")).hasSize(3);
        assertThat(truncated(all)).isFalse();

        Graph empty =
                lifecycle.create("DEFAULT", "g" + UUID.randomUUID().toString().substring(0, 8), null, null);
        Object nothing = explore.preview("DEFAULT", empty.name());
        assertThat(ids(nothing, "vertices")).isEmpty();
        assertThat(truncated(nothing)).isFalse();
    }

    @Test
    @DisplayName("QRY-2: đồ thị lớn thì hình bị cắt ở giới hạn, có báo là bị cắt, và cạnh nào cũng đủ hai đầu")
    void large() {
        Graph graph = people();
        data.write(graph, editor -> {
            for (int i = 0; i < 700; i++) {
                editor.addVertex("người", null, Map.of("tên", "người " + i));
                editor.addEdge("quen", "1:An", "1:người " + i, Map.of());
            }
            return null;
        });
        for (Object answer : List.of(
                explore.preview("DEFAULT", graph.name()),
                explore.expand("DEFAULT", graph.name(), new ExpandRequest("1:An", "người", null, null, null)))) {
            assertThat(truncated(answer)).isTrue();
            assertThat(ids(answer, "vertices"))
                    .hasSize(ExploreService.DRAWN_VERTICES)
                    .doesNotHaveDuplicates();
            assertThat(ids(answer, "edges")).hasSizeBetween(ExploreService.DRAWN_VERTICES - 1, DrawableGraph.EDGES);
            assertThat(ids(answer, "edges")).allSatisfy(id -> {
                String[] ends = id.toString().split(">");
                assertThat(ids(answer, "vertices")).contains(ends[0].substring(1), ends[ends.length - 1].substring(1));
            });
        }
    }

    @Test
    @DisplayName("Mở rộng một đỉnh: theo mọi loại, theo một loại, theo chiều, theo điều kiện của cạnh")
    void expand() {
        String graph = people().name();
        assertThat(ids(explore.expand("DEFAULT", graph, new ExpandRequest("1:An", "người", null, null, null)), "edges"))
                .hasSize(3);
        assertThat(ids(
                        explore.expand(
                                "DEFAULT", graph, new ExpandRequest("1:An", "người", "quen", Direction.OUT, null)),
                        "vertices"))
                .containsExactly("1:An", "1:Bình");
        assertThat(ids(
                        explore.expand(
                                "DEFAULT", graph, new ExpandRequest("1:An", "người", "quen", Direction.IN, List.of())),
                        "vertices"))
                .containsExactly("1:An", "1:Chi");
        assertThat(ids(
                        explore.expand("DEFAULT", graph, new ExpandRequest("1:An", "người", null, Direction.IN, null)),
                        "vertices"))
                .as("bỏ trống loại cạnh thì vẫn phải đúng chiều")
                .containsExactly("1:An", "1:Chi");
        ExpandRequest recent = new ExpandRequest(
                "1:An", "người", "quen", Direction.BOTH, List.of(new EdgeCondition("năm", "gte", "2021")));
        assertThat(ids(explore.expand("DEFAULT", graph, recent), "vertices")).containsExactly("1:An", "1:Chi");
        assertThat(ids(
                        explore.expand("DEFAULT", graph, new ExpandRequest("1:Dũng", "người", null, null, null)),
                        "vertices"))
                .containsExactly("1:Dũng");
    }

    @Test
    @DisplayName(
            "QRY-13: xem một đỉnh thì loại quan hệ nào cũng có mặt và được đếm đúng, dù một loại có hàng trăm cạnh")
    void surroundings() {
        Graph graph = people();
        data.write(graph, editor -> {
            for (int i = 0; i < 400; i++) {
                editor.addVertex("người", null, Map.of("tên", "người " + i));
                editor.addEdge("quen", "1:An", "1:người " + i, Map.of());
            }
            return editor.addEdge("ghét", "1:An", "1:An", Map.of());
        });
        Surroundings all = explore.surroundings("DEFAULT", graph.name(), "1:An", "người", null, 5);
        assertThat(all.relations()).containsExactly(new Relation("quen", 402, true), new Relation("ghét", 2, true));
        assertThat((List<?>) all.graphView().get("edges")).hasSize(7);
        Surroundings one = explore.surroundings("DEFAULT", graph.name(), "1:An", "người", "quen", 1000);
        assertThat((List<?>) one.graphView().get("edges")).hasSize(402);
        assertThat(explore.surroundings("DEFAULT", graph.name(), "1:Dũng", "người", null, 5)
                        .relations())
                .isEmpty();
        assertThatThrownBy(() -> explore.surroundings("DEFAULT", graph.name(), "1:Không", "người", null, 5))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> explore.surroundings("DEFAULT", graph.name(), "1:An", "người", "lạ", 5))
                .isInstanceOf(DomainException.class);
        // Hình mở rộng trên khung vẽ cũng vậy: "quen" không chiếm hết chỗ của "ghét".
        Object picture = explore.expand("DEFAULT", graph.name(), new ExpandRequest("1:An", "người", null, null, null));
        assertThat(ids(picture, "edges"))
                .anyMatch(id -> id.toString()
                        .equals(ids(
                                        explore.expand(
                                                "DEFAULT",
                                                graph.name(),
                                                new ExpandRequest("1:An", "người", "ghét", null, null)),
                                        "edges")
                                .getFirst()
                                .toString()));
    }

    @Test
    @DisplayName("Mở rộng sai đỉnh, sai loại hoặc sai điều kiện thì báo lỗi")
    void wrong() {
        String graph = people().name();
        List<ExpandRequest> wrong = List.of(
                new ExpandRequest("1:Không", "người", null, null, null),
                new ExpandRequest("1:An", "lạ", null, null, null),
                new ExpandRequest("1:An", "người", "lạ", null, null),
                new ExpandRequest(null, "người", null, null, null),
                new ExpandRequest("1:An", "người", null, null, List.of(new EdgeCondition("năm", "gần bằng", 1))),
                new ExpandRequest("1:An", "người", "quen", null, List.of(new EdgeCondition("năm", "eq", "chữ"))));
        for (ExpandRequest form : wrong) {
            assertThatThrownBy(() -> explore.expand("DEFAULT", graph, form))
                    .as(form.toString())
                    .isInstanceOf(DomainException.class);
        }
    }

    private static List<Object> found(ExploreController.SearchResponse answer) {
        return answer.vertices().stream().map(vertex -> vertex.get("id")).toList();
    }

    @Test
    @DisplayName("Tìm tên một người thì không ra những người mà thuật toán xếp cùng nhóm với người đó")
    void ignoresComputed() {
        Graph graph = settings.showResults(people(), true);
        schemas.run(graph, "schema.propertyKey('nhóm').asText().writeType('OLAP_COMMON').create();");
        data.write(graph, editor -> editor.writeOlap("1:Chi", Map.of("nhóm", "1:An")));
        assertThat(found(explore.search("DEFAULT", graph.name(), "an", null, null, 30)))
                .containsExactly("1:An");
    }

    @Test
    @DisplayName("Tìm đỉnh bằng chữ: không cần dấu, gõ dở cũng ra, khớp trọn từ đứng trước, và tìm được cả theo số")
    void searches() {
        Graph graph = people();
        schemas.run(
                graph,
                "schema.propertyKey('mã').asInt().create(); schema.vertexLabel('nhà').properties('tên', "
                        + "'mã').primaryKeys('tên').create();");
        data.write(graph, editor -> {
            editor.addVertex("nhà", null, Map.of("tên", "Bình Minh", "mã", 48213));
            return editor.addVertex("nhà", null, Map.of("tên", "Anh Đào", "mã", 77));
        });
        String name = graph.name();
        assertThat(found(explore.search("DEFAULT", name, "binh", null, null, 30)))
                .containsExactly("1:Bình", "2:Bình Minh");
        assertThat(found(explore.search("DEFAULT", name, "binh", "nhà", null, 30)))
                .containsExactly("2:Bình Minh");
        assertThat(found(explore.search("DEFAULT", name, "binh mi", null, null, 30)))
                .containsExactly("2:Bình Minh");
        assertThat(found(explore.search("DEFAULT", name, "an", null, null, 30))).containsExactly("1:An", "2:Anh Đào");
        assertThat(found(explore.search("DEFAULT", name, "482", null, null, 30)))
                .containsExactly("2:Bình Minh");
        assertThat(found(explore.search("DEFAULT", name, "1:Dũng", null, null, 30)))
                .containsExactly("1:Dũng");
        assertThat(found(explore.search("DEFAULT", name, "1:Dũng", "nhà", null, 30)))
                .isEmpty();
        assertThat(found(explore.search("DEFAULT", name, "không có ai", null, null, 30)))
                .isEmpty();
        assertThat(found(explore.search("DEFAULT", name, "binh", null, null, 1)))
                .containsExactly("1:Bình");
        assertThat(found(explore.search("DEFAULT", name, " ?! ", null, null, 30)))
                .isEmpty();
        assertThatThrownBy(() -> explore.search("DEFAULT", name, "an", "xe", null, 30))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> explore.search("DEFAULT", name, "an", null, null, 101))
                .isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("Chưa gõ gì thì lật từng trang tới hết, không sót và không lặp")
    void browses() {
        String name = people().name();
        ExploreController.SearchResponse first = explore.search("DEFAULT", name, "", "người", null, 3);
        assertThat(found(first)).hasSize(3);
        ExploreController.SearchResponse second = explore.search("DEFAULT", name, "", "người", first.next(), 3);
        assertThat(second.next()).isNull();
        assertThat(Stream.concat(found(first).stream(), found(second).stream()))
                .containsExactlyInAnyOrder("1:An", "1:Bình", "1:Chi", "1:Dũng");
        assertThat(found(explore.search("DEFAULT", name, "", null, null, 30))).hasSize(4);
    }
}

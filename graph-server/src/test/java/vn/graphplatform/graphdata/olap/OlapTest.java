package vn.graphplatform.graphdata.olap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.Fixture;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.script.SchemaScriptWriter;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Thuộc tính OLAP: kết quả một chương trình tính ở ngoài ghi vào đỉnh có sẵn. */
@AppTest
class OlapTest {
    @Autowired
    Fixture app;

    @Autowired
    People people;

    private Graph graph;

    /** Người thứ i có điểm i/10, nhóm là phần dư khi chia 7; công ty c cũng có điểm. */
    @BeforeEach
    void create() {
        graph = app.graph(Fixture.SCHEMA + """
                schema.propertyKey('điểm').asDouble().writeType('OLAP_RANGE').create();
                schema.propertyKey('nhóm').asText().writeType('OLAP_SECONDARY').create();
                schema.propertyKey('lời').asText().valueList().writeType('OLAP_COMMON').create();
                """);
        app.data.write(graph, editor -> {
            for (int i = 0; i < 100; i++) {
                editor.addVertex("người", null, Map.of("tên", "p" + i, "tuổi", i));
            }
            editor.addVertex("công ty", "c", null);
            for (int i = 0; i < 100; i++) {
                editor.writeOlap("1:p" + i, Map.of("điểm", i / 10.0, "nhóm", "n" + i % 7, "lời", List.of("a", "b")));
            }
            return editor.writeOlap("c", Map.of("điểm", 9.95));
        });
        app.settings.showResults(graph, true);
    }

    private List<Object> ids(Search search) {
        return app.data.reading(
                graph, view -> view.vertices(search).map(Vertex::id).toList());
    }

    private static Search where(String label, String property, Operator operator, Object value) {
        return new Search(
                label == null ? List.of() : List.of(label), List.of(new Condition(property, operator, value)));
    }

    @Test
    @DisplayName("ELE-15: hiện trên đỉnh khi đồ thị bật hiện kết quả tính toán, và chỉ với người xem được cả đồ thị")
    void shown() {
        assertThat(app.data.reading(graph, view -> view.vertex("1:p15")).properties())
                .containsEntry("điểm", 1.5)
                .containsEntry("nhóm", "n1")
                .containsEntry("lời", List.of("a", "b"))
                .containsEntry("tuổi", 15);
        people.limit("olap_hep", "DEFAULT", graph.name(), "", "[\"người\"]", null);
        Vertex narrow = CurrentUser.as("olap_hep", () -> app.data.reading(graph, view -> view.vertex("1:p15")));
        assertThat(narrow.properties()).containsKey("tuổi").doesNotContainKeys("điểm", "nhóm", "lời");
        app.settings.showResults(graph, false);
        assertThat(app.data.reading(graph, view -> view.vertex("1:p15")).properties())
                .doesNotContainKeys("điểm", "nhóm", "lời");
        assertThatThrownBy(() -> ids(where(null, "điểm", Operator.GT, 5)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("hiện kết quả");
    }

    @Test
    @DisplayName("ELE-15: tìm theo khoảng, theo giá trị, kèm loại đỉnh và thuộc tính "
            + "thường; kiểu OLAP_COMMON thì không tìm được")
    void found() {
        assertThat(ids(where(null, "điểm", Operator.GTE, 9.8))).containsExactlyInAnyOrder("1:p98", "1:p99", "c");
        assertThat(ids(where("người", "điểm", Operator.GTE, 9.8))).containsExactlyInAnyOrder("1:p98", "1:p99");
        assertThat(ids(where(null, "điểm", Operator.NEQ, 0.5))).hasSize(100);
        assertThat(ids(where(null, "nhóm", Operator.IN, List.of("n0", "n1")))).hasSize(30);
        assertThat(ids(new Search(
                        List.of(),
                        List.of(new Condition("nhóm", Operator.EQ, "n0"), new Condition("tuổi", Operator.LT, 10)))))
                .containsExactlyInAnyOrder("1:p0", "1:p7");
        assertThat(ids(new Search(
                        List.of(),
                        List.of(new Condition("nhóm", Operator.EQ, "n0"), new Condition("điểm", Operator.LT, 1.0)))))
                .containsExactlyInAnyOrder("1:p0", "1:p7");
        assertThatThrownBy(() -> ids(where(null, "lời", Operator.CONTAINS, "a")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("OLAP_COMMON");
    }

    @Test
    @DisplayName("ELE-15: đọc từng phần thì mỗi đỉnh gặp đúng một lần")
    void slices() {
        List<Object> all = new ArrayList<>();
        String next = null;
        do {
            String from = next;
            ResultSlice<Vertex> resultSlice = app.data.reading(
                    graph, view -> view.vertices(where(null, "điểm", Operator.GTE, 2), from, 13, () -> {}));
            resultSlice.items().forEach(vertex -> all.add(vertex.id()));
            next = resultSlice.next();
        } while (next != null);
        assertThat(all).hasSize(81).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("ELE-15: ghi lại thì thay giá trị cũ, sửa đỉnh thì giữ nguyên, xóa đỉnh rồi tạo lại thì không còn")
    void rewritten() {
        app.data.write(graph, editor -> editor.writeOlap("1:p1", Map.of("điểm", 50)));
        app.data.write(graph, editor -> editor.addVertex("người", null, Map.of("tên", "p1", "tuổi", 33)));
        assertThat(ids(where(null, "điểm", Operator.GT, 20))).containsExactly("1:p1");
        assertThat(ids(where(null, "điểm", Operator.EQ, 0.1))).isEmpty();
        app.data.removeVertex(graph, "1:p1");
        app.data.write(graph, editor -> editor.addVertex("người", null, Map.of("tên", "p1")));
        assertThat(app.data.reading(graph, view -> view.vertex("1:p1")).properties())
                .doesNotContainKeys("điểm", "nhóm", "lời");
        assertThat(ids(where(null, "điểm", Operator.GT, 20))).isEmpty();
    }

    @Test
    @DisplayName("SCH-18: xóa trắng thì còn khai báo, xóa khai báo thì không còn dòng nào trong kho")
    void cleared() {
        app.schemas.clearPropertyKey(graph.id(), "điểm");
        app.awaitTasks(graph);
        assertThat(ids(where(null, "điểm", Operator.GTE, 0))).isEmpty();
        assertThat(ids(where(null, "nhóm", Operator.EQ, "n0"))).hasSize(15);
        app.data.write(graph, editor -> editor.writeOlap("c", Map.of("điểm", 1)));
        assertThat(ids(where(null, "điểm", Operator.GTE, 0))).containsExactly("c");
        app.schemas.removePropertyKeys(graph.id(), List.of("điểm", "nhóm", "lời"), false);
        app.awaitTasks(graph);
        app.data.reading(graph, view -> {
            assertThat(Fixture.rows(view, Table.OLAP)).isEmpty();
            return null;
        });
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("SCH-18: thuộc tính OLAP không khai báo trong loại, không gộp giá trị, tìm theo khoảng thì "
            + "phải có thứ tự; viết ra câu lệnh và đọc lại được")
    void declared() {
        for (String wrong : List.of(
                "schema.vertexLabel('x').useAutomaticId().properties('điểm').create();",
                "schema.propertyKey('a').asText().writeType('OLAP_RANGE').create();",
                "schema.propertyKey('a').asInt().calcSum().writeType('OLAP_RANGE').create();",
                "schema.propertyKey('a').asText().valueSet().writeType('OLAP_SECONDARY').create();",
                "schema.propertyKey('a').asText().writeType('KHAC').create();")) {
            assertThatThrownBy(() -> app.schemas.run(graph, wrong)).as(wrong).isInstanceOf(DomainException.class);
        }
        assertThatThrownBy(() -> app.schemas.clearPropertyKey(graph.id(), "tuổi"))
                .isInstanceOf(DomainException.class);
        Graph copy = app.graph(SchemaScriptWriter.write(app.schema(graph)));
        assertThat(app.schema(copy).olap())
                .extracting(key -> key.name() + " " + key.writeType())
                .containsExactly("điểm OLAP_RANGE", "nhóm OLAP_SECONDARY", "lời OLAP_COMMON");
        assertThatThrownBy(() -> app.data.write(graph, editor -> editor.writeOlap("1:p1", Map.of("tuổi", 5))))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> app.data.write(graph, editor -> editor.writeOlap("1:khong", Map.of("điểm", 5))))
                .isInstanceOf(DomainException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    @DisplayName("ELE-15: ghi, sửa, bỏ, xóa ngẫu nhiên rồi so với cách tìm bằng tay")
    void random(int seed) {
        Random random = new Random(seed);
        for (int round = 0; round < 300; round++) {
            String id = "1:p" + random.nextInt(100);
            int what = random.nextInt(10);
            app.data.write(graph, editor -> {
                if (editor.vertex(id) == null) {
                    return editor.addVertex("người", null, Map.of("tên", id.substring(2)));
                }
                if (what == 0) {
                    return editor.removeVertex(id);
                }
                Map<String, Object> values = new HashMap<>();
                values.put("điểm", what < 3 ? null : random.nextInt(-50, 50) / 7.0);
                return editor.writeOlap(id, values);
            });
        }
        List<Vertex> all =
                app.data.reading(graph, view -> view.vertices(Search.all()).toList());
        for (Operator operator : List.of(Operator.GT, Operator.LTE, Operator.EQ, Operator.NEQ)) {
            for (double value : IntStream.range(-3, 4).asDoubleStream().toArray()) {
                Condition condition = new Condition("điểm", operator, value);
                assertThat(ids(new Search(List.of(), List.of(condition))))
                        .as("%s %s", operator, value)
                        .containsExactlyInAnyOrderElementsOf(all.stream()
                                .filter(condition::matches)
                                .map(Vertex::id)
                                .toList());
            }
        }
    }
}

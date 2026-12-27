package vn.graphplatform.graphdata.write;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.Fixture;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

@AppTest
class MergeTest {
    private static final String SCHEMA = """
            schema.propertyKey('tên').asText().create();
            schema.propertyKey('số').asInt().create();
            schema.propertyKey('điểm').asDouble().create();
            schema.propertyKey('ngày').asDate().create();
            schema.propertyKey('thẻ').asText().valueSet().create();
            schema.propertyKey('lịch sử').asText().valueList().create();
            schema.vertexLabel('người').properties('tên', 'số', 'điểm', 'ngày', 'thẻ', 'lịch sử').primaryKeys('tên')
                  .nullableKeys('số', 'điểm', 'ngày', 'thẻ', 'lịch sử').create();
            schema.vertexLabel('máy').useCustomizeNumberId().properties('tên', 'số').nullableKeys('tên', 'số').create();
            schema.vertexLabel('ghi chú').useAutomaticId().properties('tên').create();
            schema.edgeLabel('gọi').link('người', 'người').multiTimes().properties('ngày', 'số').sortKeys('ngày').nullableKeys('số').create();
            """;

    @Autowired
    Fixture app;

    private Map<String, Object> merged(Graph graph, Map<String, ?> values, Map<String, Merge> rules) {
        return app.data
                .write(graph, editor -> editor.mergeVertex("người", null, values, rules))
                .properties();
    }

    @Test
    @DisplayName("ELE-12: gộp vào đỉnh đã có thì chỉ đụng tới thuộc tính được đưa vào, theo cách gộp đã chọn")
    void mergeVertices() {
        Graph graph = app.graph(SCHEMA);
        merged(
                graph,
                Map.of("tên", "An", "số", 5, "điểm", 1.5, "ngày", "2026-01-02", "thẻ", "a,b", "lịch sử", "x"),
                Map.of());
        assertThat(merged(graph, Map.of("tên", "An", "số", "7"), Map.of()))
                .containsEntry("số", 7)
                .containsEntry("điểm", 1.5);

        assertThat(merged(
                        graph, Map.of("tên", "An", "số", 3, "điểm", 0.25), Map.of("số", Merge.SUM, "điểm", Merge.SUM)))
                .containsEntry("số", 10)
                .containsEntry("điểm", 1.75);
        assertThat(merged(
                        graph,
                        Map.of("tên", "An", "số", 3, "điểm", 0.25),
                        Map.of("số", Merge.BIGGER, "điểm", Merge.SMALLER)))
                .containsEntry("số", 10)
                .containsEntry("điểm", 0.25);
        assertThat(Values.show(merged(graph, Map.of("tên", "An", "ngày", "2026-05-01"), Map.of("ngày", Merge.SMALLER))
                        .get("ngày")))
                .isEqualTo("2026-01-02 00:00:00.000");
        assertThat(merged(
                        graph,
                        Map.of("tên", "An", "thẻ", "b,c", "lịch sử", "x,y"),
                        Map.of("thẻ", Merge.UNION, "lịch sử", Merge.APPEND)))
                .containsEntry("thẻ", List.of("a", "b", "c"))
                .containsEntry("lịch sử", List.of("x", "x", "y"));
        assertThat(merged(
                        graph,
                        Map.of("tên", "An", "thẻ", "c,a", "lịch sử", "x"),
                        Map.of("thẻ", Merge.INTERSECTION, "lịch sử", Merge.ELIMINATE)))
                .containsEntry("thẻ", List.of("a", "c"))
                .containsEntry("lịch sử", List.of("y"));
        // Bỏ hết phần tử thì thuộc tính thành trống.
        assertThat(merged(graph, Map.of("tên", "An", "thẻ", "a,c"), Map.of("thẻ", Merge.ELIMINATE)))
                .doesNotContainKey("thẻ");
        assertThatThrownBy(() -> merged(graph, Map.of("tên", "An", "số", Integer.MAX_VALUE), Map.of("số", Merge.SUM)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nằm ngoài khoảng");
        assertThatThrownBy(() -> merged(graph, Map.of("số", 1), Map.of()))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Thiếu");
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-13: thiếu thuộc tính có giá trị mặc định thì coi như có giá trị đó, cả khi đọc, khi tìm "
            + "và với dữ liệu ghi từ trước")
    void defaults() {
        Graph graph = app.graph(SCHEMA + """
                schema.propertyKey('hạng').asInt().userdata('~default_value', 3).create();
                schema.vertexLabel('xe').useCustomizeStringId().properties('hạng', 'số').nullableKeys('số').create();
                schema.indexLabel('theo_hạng').onV('xe').by('hạng').range().create();
                schema.indexLabel('theo_số').onV('xe').by('số').secondary().create();
                """);
        app.data.write(graph, editor -> {
            editor.addVertex("xe", "a", Map.of());
            return editor.addVertex("xe", "b", Map.of("hạng", 1, "số", 7));
        });
        assertThat(cars(graph, new Condition("hạng", Operator.GTE, 3))).containsExactly("a {hạng=3}");
        app.assertConsistent(graph);

        // Đặt giá trị mặc định cho thuộc tính đã có dữ liệu: đỉnh cũ cũng theo, và chỉ mục được dựng lại.
        app.schemas.changePropertyKey(graph.id(), "số", new ChangePropertyForm(Map.of("~default_value", 9), List.of()));
        app.awaitTasks(graph);
        assertThat(cars(graph, new Condition("số", Operator.EQ, 9))).containsExactly("a {hạng=3, số=9}");
        app.data.write(graph, editor -> editor.updateVertex("a", Map.of("số", 7)));
        assertThat(cars(graph, new Condition("số", Operator.EQ, 9))).isEmpty();
        assertThat(cars(graph, new Condition("số", Operator.EQ, 7)))
                .containsExactly("a {hạng=3, số=7}", "b {hạng=1, số=7}");
        app.assertConsistent(graph);
    }

    private List<String> cars(Graph graph, Condition condition) {
        return app.data.read(
                graph,
                view -> view.vertices(Search.label("xe", condition))
                        .map(car -> car.id() + " " + new TreeMap<>(car.properties()))
                        .sorted()
                        .toList());
    }

    @Test
    @DisplayName("ELE-14: thuộc tính khai báo cách gộp thì mỗi lần ghi thêm được gộp vào giá trị đang có")
    void aggregates() {
        Graph graph = app.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tổng').asInt().calcSum().create();
                schema.propertyKey('cao nhất').asDouble().calcMax().create();
                schema.propertyKey('lần đầu').asDate().calcOld().create();
                schema.propertyKey('thẻ').asText().valueSet().calcSet().create();
                schema.vertexLabel('khách').useCustomizeStringId().properties('tên', 'tổng', 'cao nhất', 'lần đầu', 'thẻ')
                      .nullableKeys('tên', 'tổng', 'cao nhất', 'lần đầu', 'thẻ').create();
                schema.edgeLabel('mua').link('khách', 'khách').properties('tổng').nullableKeys('tổng').create();
                schema.indexLabel('theo_tổng').onV('khách').by('tổng').range().create();
                """);
        app.data.write(
                graph,
                editor -> editor.addVertex(
                        "khách",
                        "a",
                        Map.of("tên", "An", "tổng", 5, "cao nhất", 1.5, "lần đầu", "2026-01-02", "thẻ", "x")));
        // Ghi đè cả đỉnh: thuộc tính thường mất đi, thuộc tính gộp thì được gộp.
        Vertex again = app.data.write(
                graph,
                editor -> editor.addVertex("khách", "a", Map.of("tổng", 2, "cao nhất", 0.5, "lần đầu", "2026-05-05")));
        assertThat(again.properties())
                .doesNotContainKey("tên")
                .containsEntry("tổng", 7)
                .containsEntry("cao nhất", 1.5)
                .containsEntry("thẻ", List.of("x"));
        assertThat(Values.show(again.properties().get("lần đầu"))).isEqualTo("2026-01-02 00:00:00.000");
        assertThat(app.data
                        .write(graph, editor -> editor.updateVertex("a", Map.of("tổng", "3", "thẻ", "y,x")))
                        .properties())
                .containsEntry("tổng", 10)
                .containsEntry("thẻ", List.of("x", "y"));
        // Nói rõ cách gộp khác thì theo cách đó.
        assertThat(app.data
                        .write(
                                graph,
                                editor -> editor.mergeVertex(
                                        "khách", "a", Map.of("tổng", 1), Map.of("tổng", Merge.OVERRIDE)))
                        .properties())
                .containsEntry("tổng", 1);
        assertThatThrownBy(() ->
                        app.data.write(graph, editor -> editor.updateVertex("a", Map.of("tổng", Integer.MAX_VALUE))))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nằm ngoài khoảng");
        app.data.write(graph, editor -> editor.addEdge("mua", "a", "a", Map.of("tổng", 4)));
        assertThat(app.data
                        .write(graph, editor -> editor.addEdge("mua", "a", "a", Map.of("tổng", 4)))
                        .properties())
                .containsEntry("tổng", 8);
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-12: gộp cạnh theo khóa phân biệt; đỉnh tự đặt ID luôn là đỉnh mới")
    void mergeEdges() {
        Graph graph = app.graph(SCHEMA);
        app.data.write(graph, editor -> {
            editor.mergeVertex("người", null, Map.of("tên", "An"), Map.of());
            editor.mergeVertex("người", null, Map.of("tên", "Bình"), Map.of());
            for (String day : List.of("2026-01-01", "2026-01-01", "2026-01-02")) {
                editor.mergeEdge("gọi", "1:An", "1:Bình", Map.of("ngày", day, "số", 2), Map.of("số", Merge.SUM));
            }
            editor.mergeVertex("máy", "7", Map.of("số", 1), Map.of());
            editor.mergeVertex("máy", 7, Map.of("tên", "x"), Map.of());
            editor.mergeVertex("ghi chú", null, Map.of("tên", "x"), Map.of());
            editor.mergeVertex("ghi chú", null, Map.of("tên", "x"), Map.of());
            return null;
        });
        app.data.read(graph, view -> {
            assertThat(view.edges(Search.all()))
                    .extracting(edge -> edge.properties().get("số"))
                    .containsExactly(4, 2);
            assertThat(view.vertices(Search.label("máy")))
                    .extracting(Vertex::properties)
                    .containsExactly(Map.of("số", 1, "tên", "x"));
            assertThat(view.vertices(Search.label("ghi chú"))).hasSize(2);
            assertThat(view.vertexId("người", List.of("An"))).isEqualTo("1:An");
            assertThat(view.vertexId("máy", List.of("7"))).isEqualTo(7L);
            return null;
        });
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ING-3: một dòng hỏng chỉ mất phần của dòng đó, ghi chú đi cùng dữ liệu")
    void attempts() {
        Graph graph = app.graph(SCHEMA);
        List<String> problems = app.data.write(graph, editor -> {
            List<String> found = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                int number = i;
                found.add(editor.attempt(() -> {
                    editor.addVertex("người", null, Map.of("tên", "n" + number));
                    editor.addVertex("máy", number, Map.of("số", number % 2 == 0 ? "1" : "sai"));
                }));
            }
            editor.note("nhập", "tới dòng 4");
            return found;
        });
        assertThat(problems).hasSize(4);
        assertThat(problems.get(0)).isNull();
        assertThat(problems.get(1)).contains("phải là số nguyên không quá 2,1 tỷ (INT)");
        assertThat(app.names(graph)).containsExactly("n0", "n2");
        assertThat(app.data.<String>read(graph, view -> view.note("nhập"))).isEqualTo("tới dòng 4");
        assertThat(app.data.<String>read(graph, view -> view.note("khác"))).isNull();

        assertThatThrownBy(() -> app.data.write(graph, editor -> {
                    editor.note("nhập", "tới dòng 9");
                    throw DomainException.bad("hỏng");
                }))
                .isInstanceOf(DomainException.class);
        assertThat(app.data.<String>read(graph, view -> view.note("nhập"))).isEqualTo("tới dòng 4");
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ING-2: đọc hết một loại theo từng đoạn, không thiếu và không lặp")
    void slices() {
        Graph graph = app.graph(SCHEMA);
        app.data.write(graph, editor -> {
            for (int i = 0; i < 25; i++) {
                editor.addVertex("người", null, Map.of("tên", "n" + i));
            }
            for (int i = 0; i < 24; i++) {
                editor.addEdge("gọi", "1:n" + i, "1:n" + (i + 1), Map.of("ngày", "2026-01-01"));
            }
            return null;
        });
        for (Label label : List.of(
                app.schema(graph).vertexLabel("người"), app.schema(graph).edgeLabel("gọi"))) {
            List<Element> all = new ArrayList<>();
            for (List<Element> part = null; part == null || !part.isEmpty(); all.addAll(part)) {
                String after = all.isEmpty() ? null : all.getLast().id().toString();
                part = app.data.read(graph, view -> view.slice(label, after, null, 10));
            }
            assertThat(all).hasSize(label.name().equals("người") ? 25 : 24).doesNotHaveDuplicates();
            List<Element> middle = app.data.read(
                    graph,
                    view -> view.slice(
                            label, all.get(3).id().toString(), all.get(7).id().toString(), 100));
            assertThat(middle).isEqualTo(all.subList(4, 8));
        }
    }
}

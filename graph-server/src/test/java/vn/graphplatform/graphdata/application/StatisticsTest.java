package vn.graphplatform.graphdata.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.application.GraphStatistics.Counts;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

@AppTest
class StatisticsTest {
    @Autowired
    GraphStatistics statistics;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    People people;

    private Graph graph;

    @BeforeEach
    void create() {
        graph = lifecycle.create("DEFAULT", "g" + UUID.randomUUID().toString().substring(0, 8), null, null);
        schemas.run(graph, """
                schema.vertexLabel('người').useCustomizeStringId().create();
                schema.vertexLabel('xe').useCustomizeStringId().create();
                schema.edgeLabel('có').link('người', 'xe').create();
                """);
        data.write(graph, editor -> {
            editor.addVertex("người", "an", Map.of());
            editor.addVertex("xe", "x1", Map.of());
            return editor.addEdge("có", "an", "x1", Map.of());
        });
    }

    @Test
    @DisplayName("ELE-17: số đỉnh và cạnh được nhớ lại, nhưng vừa ghi thêm hay xóa bớt là đếm lại ngay")
    void remembered() {
        Counts first = statistics.count(graph);
        assertThat(first.vertices()).isEqualTo(Map.of("người", 1L, "xe", 1L));
        assertThat(first.edges()).isEqualTo(Map.of("có", 1L));
        assertThat(statistics.count(graph))
                .as("dữ liệu chưa đổi thì dùng lại kết quả cũ")
                .isSameAs(first);

        data.write(graph, editor -> editor.addVertex("người", "bình", Map.of()));
        assertThat(statistics.count(graph).vertexCount()).isEqualTo(3);
        data.write(graph, editor -> {
            editor.removeVertex("an");
            return null;
        });
        Counts last = statistics.count(graph);
        assertThat(last.vertices()).isEqualTo(Map.of("người", 1L, "xe", 1L));
        assertThat(last.edgeCount()).isZero();
        lifecycle.clear(graph);
        assertThat(statistics.count(graph).vertexCount())
                .as("xóa trắng là sang kho khác")
                .isZero();
    }

    @Test
    @DisplayName("ELE-17: người chỉ được xem vài loại thì số của họ không lẫn với số của người xem được hết")
    void limited() {
        String name = "h" + UUID.randomUUID().toString().substring(0, 8);
        people.limit(name, "DEFAULT", graph.name(), "", "[\"xe\"]", "[]");
        Counts all = statistics.count(graph);
        CurrentUser.as(name, () -> {
            assertThat(statistics.count(graph).vertices()).isEqualTo(Map.of("xe", 1L));
            Map<String, Object> detail = new HashMap<>();
            statistics.describe(graph, detail);
            assertThat(detail.get("statistic")).isEqualTo(Map.of("vertex", 1L, "edge", 0L, "approximate", false));
            return null;
        });
        assertThat(statistics.count(graph)).isEqualTo(all);
    }
}

package vn.graphplatform.graphdata.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.graphdata.Fixture;
import vn.graphplatform.graphdata.api.GraphChangeReader.Action;
import vn.graphplatform.graphdata.api.GraphChangeReader.Change;
import vn.graphplatform.graphdata.api.GraphChangeReader.Row;
import vn.graphplatform.graphdata.maintenance.ExpirationSweeper;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

@AppTest
class OutboxTest {
    private static final int ALL = 1_000_000;

    @Autowired
    Fixture app;

    @Autowired
    OutboxService outbox;

    @Autowired
    ExpirationSweeper sweeper;

    private Graph graph(Changes changes) {
        Graph graph = app.graph(Fixture.SCHEMA);
        outbox.change(graph, changes);
        return app.graphs.get(graph.space(), graph.name());
    }

    private List<Change> changes(Graph graph) {
        return outbox.first(graph, ALL).stream()
                .flatMap(row -> row.changes().stream())
                .toList();
    }

    /** Lấy ra rồi coi như đã gửi. */
    private List<String> take(Graph graph) {
        List<Row> rows = outbox.first(graph, ALL);
        outbox.sent(graph, rows);
        return rows.stream()
                .flatMap(row -> row.changes().stream())
                .map(change -> change.action() + " " + change.id())
                .toList();
    }

    @Test
    @DisplayName("ING-10: mỗi giao dịch báo đúng những gì đã đổi so với trước nó; giao dịch hỏng thì không báo gì")
    void perTransaction() {
        Graph graph = graph(Changes.FULL);
        app.data.write(graph, editor -> {
            editor.addVertex("người", null, Map.of("tên", "An"));
            editor.updateVertex("1:An", Map.of("tuổi", 30));
            editor.addVertex("người", null, Map.of("tên", "Bình"));
            editor.addVertex("người", null, Map.of("tên", "Tạm"));
            editor.removeVertex("1:Tạm");
            return editor.addEdge("quen", "1:An", "1:Bình", null);
        });
        List<Change> first = changes(graph);
        assertThat(first).extracting(Change::action).containsExactly(Action.CREATED, Action.CREATED, Action.CREATED);
        assertThat(first).extracting(Change::kind).containsExactly("vertex", "vertex", "edge");
        assertThat(first.getFirst().data())
                .isEqualTo(Map.of("id", "1:An", "label", "người", "properties", Map.of("tên", "An", "tuổi", 30)));
        assertThat(first.getLast().data())
                .containsEntry("source", "1:An")
                .containsEntry("target", "1:Bình")
                .containsEntry("label", "quen");
        assertThat(outbox.waiting(graph)).isEqualTo(3);
        String edge = first.getLast().id();
        take(graph);
        assertThat(outbox.waiting(graph)).isZero();

        // Ghi lại đúng dữ liệu đang có thì không phải là đổi.
        app.data.write(graph, editor -> editor.addVertex("người", null, Map.of("tên", "Bình")));
        assertThatThrownBy(() -> app.data.write(graph, editor -> {
                    editor.addVertex("người", null, Map.of("tên", "Hỏng"));
                    throw new IllegalStateException("hỏng");
                }))
                .hasMessage("hỏng");
        assertThat(take(graph)).isEmpty();

        // Phần bị bỏ trong một giao dịch vẫn được chốt cũng không được báo.
        app.data.write(graph, editor -> {
            assertThat(editor.attempt(() -> {
                        editor.addVertex("người", null, Map.of("tên", "Bỏ"));
                        throw DomainException.bad("dòng hỏng");
                    }))
                    .isEqualTo("dòng hỏng");
            return editor.updateVertex("1:Bình", Map.of("tuổi", 5));
        });
        assertThat(take(graph)).containsExactly("UPDATED 1:Bình");

        // Xóa đỉnh thì cạnh của nó cũng được báo là đã xóa, và không gửi kèm dữ liệu cũ.
        app.data.write(graph, editor -> editor.removeVertex("1:An"));
        List<Change> removed = changes(graph);
        assertThat(removed).noneMatch(change -> change.data().containsKey("properties"));
        assertThat(take(graph)).containsExactlyInAnyOrder("DELETED " + edge, "DELETED 1:An");
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ING-10: chỉ báo ID thì không kèm thuộc tính; mặc định không báo gì; tắt đi thì bỏ phần chưa gửi")
    void modes() {
        Graph graph = app.graph(Fixture.SCHEMA);
        assertThat(graph.changes()).isEqualTo(Changes.OFF);
        app.person(graph, "An", Map.of());
        assertThat(outbox.waiting(graph)).isZero();

        outbox.change(graph, Changes.IDS);
        app.person(graph, "Bình", Map.of("tuổi", 9));
        assertThat(changes(graph).getFirst().data()).isEqualTo(Map.of("id", "1:Bình", "label", "người"));
        outbox.change(app.graphs.get(graph.space(), graph.name()), Changes.FULL);
        app.person(graph, "Cúc", Map.of("tuổi", 9));
        assertThat(outbox.waiting(graph)).isEqualTo(2);
        assertThat(changes(graph).getLast().data()).containsKey("properties");

        outbox.change(app.graphs.get(graph.space(), graph.name()), Changes.OFF);
        assertThat(outbox.waiting(graph)).isZero();
        app.person(graph, "Dung", Map.of());
        assertThat(outbox.waiting(graph)).isZero();
    }

    @Test
    @DisplayName("ING-10: xóa trắng thì chỉ còn báo là đã xóa trắng; bản chép ra thì không tự gửi")
    void startsOver() {
        Graph graph = graph(Changes.IDS);
        app.person(graph, "An", Map.of());
        Graph copy = app.lifecycle.copy(graph, graph.space(), graph.name() + "b", null, true);
        assertThat(copy.changes()).isEqualTo(Changes.OFF);
        app.lifecycle.clear(graph);
        app.schemas.run(app.graphs.get(graph.space(), graph.name()), Fixture.SCHEMA);
        app.person(graph, "Bình", Map.of());
        assertThat(changes(graph)).extracting(Change::action).containsExactly(Action.CLEARED, Action.CREATED);
        // Bản chép mang theo dòng chưa gửi của bản gốc. Bật lên thì không được gửi những dòng đó.
        outbox.change(copy, Changes.IDS);
        assertThat(outbox.waiting(copy)).isZero();
    }

    @Test
    @DisplayName("ING-10: dữ liệu hết hạn bị dọn thì cũng được báo là đã xóa")
    void expires() throws Exception {
        Graph graph = app.graph("schema.vertexLabel('mã').useCustomizeStringId().ttl(1).create();");
        outbox.change(graph, Changes.IDS);
        app.data.write(graph, editor -> editor.addVertex("mã", "x", Map.of()));
        Thread.sleep(20);
        sweeper.sweep(graph);
        assertThat(take(graph)).containsExactly("CREATED x", "DELETED x");
    }

    @Test
    @DisplayName("ING-11: nhiều người cùng ghi, ai làm lại từ đầu theo đúng thứ tự các tin thì có đúng đồ thị đó")
    void replays() throws Exception {
        Graph graph = graph(Changes.FULL);
        try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
            List<Future<?>> writers = new ArrayList<>();
            for (int w = 0; w < 8; w++) {
                Random random = new Random(w);
                writers.add(threads.submit(CurrentUser.carry(() -> {
                    for (int i = 0; i < 400; i++) {
                        step(graph, random);
                    }
                    return null;
                })));
            }
            for (Future<?> writer : writers) {
                writer.get();
            }
        }
        SortedMap<String, Object> replayed = new TreeMap<>();
        for (Row row : outbox.first(graph, ALL)) {
            for (Change change : row.changes()) {
                String key = change.kind() + change.id();
                boolean known = change.action() == Action.DELETED
                        ? replayed.remove(key) != null
                        : replayed.put(key, change.data()) != null;
                assertThat(known).as("%s %s", change.action(), key).isEqualTo(change.action() != Action.CREATED);
            }
        }
        SortedMap<String, Object> actual = new TreeMap<>();
        app.data.read(graph, view -> {
            view.vertices(Search.all()).forEach(vertex -> actual.put("vertex" + vertex.id(), GraphJson.of(vertex)));
            view.edges(Search.all()).forEach(edge -> actual.put("edge" + edge.id(), GraphJson.of(edge)));
            return null;
        });
        assertThat(replayed).hasSizeGreaterThan(20).isEqualTo(actual);
        app.assertConsistent(graph);
    }

    /** Ít đỉnh, nhiều người ghi, nên đụng nhau suốt. */
    private void step(Graph graph, Random random) {
        String a = "n" + random.nextInt(20);
        String b = "n" + random.nextInt(20);
        app.data.write(graph, editor -> {
            switch (random.nextInt(5)) {
                case 0 -> editor.removeVertex("1:" + a);
                case 1, 2 -> editor.addVertex("người", null, Map.of("tên", a, "tuổi", random.nextInt(100)));
                default -> {
                    editor.mergeVertex("người", null, Map.of("tên", a), Map.of());
                    editor.mergeVertex("người", null, Map.of("tên", b), Map.of());
                    editor.addEdge("quen", "1:" + a, "1:" + b, null);
                }
            }
            return null;
        });
    }
}

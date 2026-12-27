package vn.graphplatform.graphdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.index.IndexPlan;
import vn.graphplatform.graphdata.index.IndexPlanner;
import vn.graphplatform.graphdata.maintenance.ExpirationSweeper;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.support.AppTest;

@AppTest
class ElementTest {
    @Autowired
    Fixture app;

    @Autowired
    ExpirationSweeper sweeper;

    private static boolean waited(CountDownLatch latch) {
        try {
            return latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void refused(ErrorCode code, String message, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(DomainException.class, error -> {
            assertThat(error.getMessage()).contains(message);
            assertThat(error.code()).isEqualTo(code);
        });
    }

    @Test
    @DisplayName("ELE-1, ELE-2: thêm đỉnh theo từng cách đặt ID")
    void addVertices() {
        Graph graph = app.graph(Fixture.SCHEMA);
        Vertex an = app.person(graph, "An", Map.of("tuổi", "30", "thẻ", List.of("a", "b", "a")));
        assertThat(an.id()).isEqualTo("1:An");
        assertThat(an.properties())
                .containsExactly(Map.entry("tên", "An"), Map.entry("tuổi", 30), Map.entry("thẻ", List.of("a", "b")));
        assertThat(app.data.<Vertex>read(graph, view -> view.vertex("1:An"))).isEqualTo(an);

        Vertex again = app.person(graph, "An", Map.of("thành phố", "Huế"));
        assertThat(again.properties()).containsOnlyKeys("tên", "thành phố");
        assertThat(app.names(graph)).containsExactly("An");

        app.data.write(graph, editor -> editor.addVertex("công ty", "Sao Mai", null));
        Vertex note = app.data.write(graph, editor -> editor.addVertex("ghi chú", null, Map.of("tên", "x")));
        assertThat(note.id()).isInstanceOf(Long.class);
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "Chưa có ID",
                () -> app.data.write(graph, editor -> editor.addVertex("công ty", null, null)));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "không nhận ID",
                () -> app.data.write(graph, editor -> editor.addVertex("ghi chú", 5, null)));
        refused(
                ErrorCode.CONFLICT,
                "thuộc loại 'người'",
                () -> app.data.write(graph, editor -> editor.addVertex("công ty", "1:An", null)));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "Thiếu thuộc tính 'tên'",
                () -> app.data.write(graph, editor -> editor.addVertex("người", null, Map.of())));
        refused(ErrorCode.INVALID_ARGUMENT, "không có thuộc tính 'lạ'", () -> app.person(graph, "B", Map.of("lạ", 1)));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "phải là số nguyên không quá 2,1 tỷ (INT)",
                () -> app.person(graph, "B", Map.of("tuổi", "già")));
        refused(
                ErrorCode.NOT_FOUND,
                "loại đỉnh 'máy'",
                () -> app.data.write(graph, editor -> editor.addVertex("máy", null, null)));
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-3: cạnh cần đủ hai đầu đúng loại; loại cha thì không nối được")
    void addEdges() {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of());
        app.person(graph, "Bình", Map.of());
        app.data.write(graph, editor -> editor.addVertex("công ty", "Sao>Mai", null));
        Edge knows =
                app.data.write(graph, editor -> editor.addEdge("quen", "1:An", "1:Bình", Map.of("ngày", "2020-01-01")));
        assertThat(knows.id().toString()).isEqualTo("S1:An>1>1>>S1:Bình");
        app.data.write(graph, editor -> editor.addEdge("quen", "1:An", "1:Bình", Map.of()));
        for (String day : List.of("2026-01-01", "2026-01-02")) {
            app.data.write(
                    graph, editor -> editor.addEdge("chuyển tiền", "1:An", "1:Bình", Map.of("ngày", day, "tiền", 5)));
        }
        app.data.write(graph, editor -> editor.addEdge("làm ở", "1:An", "Sao>Mai", Map.of()));
        app.data.write(graph, editor -> editor.addEdge("nghỉ ở", "1:An", "Sao>Mai", Map.of()));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "Không có đỉnh đích",
                () -> app.data.write(graph, editor -> editor.addEdge("quen", "1:An", "1:Lạ", null)));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "phải thuộc loại",
                () -> app.data.write(graph, editor -> editor.addEdge("quen", "1:An", "Sao>Mai", null)));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "là loại cha",
                () -> app.data.write(graph, editor -> editor.addEdge("gắn với", "1:An", "Sao>Mai", null)));

        app.data.reading(graph, view -> {
            assertThat(view.edges("1:An", Direction.OUT, List.of())).hasSize(5);
            assertThat(view.edges("1:An", Direction.OUT, List.of("quen"))).hasSize(1);
            assertThat(view.edges("1:An", Direction.OUT, List.of("gắn với")))
                    .extracting(Edge::label)
                    .containsExactly("làm ở", "nghỉ ở");
            assertThat(view.edges("1:Bình", Direction.IN, List.of("chuyển tiền")))
                    .hasSize(2)
                    .allMatch(edge -> edge.other("1:Bình").equals("1:An"));
            assertThat(view.edges("1:Bình", Direction.OUT, List.of())).isEmpty();
            // ID viết thành chữ rồi đọc lại phải ra đúng cạnh đó, kể cả khi ID đỉnh chứa dấu ngăn.
            assertThat(view.edges("1:An", Direction.BOTH, List.of()))
                    .allMatch(
                            edge -> edge.equals(view.edge(EdgeId.parse(edge.id().toString(), view.schema()))));
            assertThat(view.edges(new Search(List.of("gắn với"), List.of()))).hasSize(2);
            assertThat(view.edges(Search.all())).hasSize(5);
            return null;
        });
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "không đúng dạng",
                () -> app.data.reading(graph, view -> EdgeId.parse("linh tinh", view.schema())));
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-5: xóa đỉnh thì mất mọi cạnh, kể cả đỉnh có hơn 1000 cạnh và cạnh nối vào chính nó")
    void removeVertices() {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "Tâm", Map.of());
        app.data.write(graph, editor -> {
            editor.addEdge("quen", "1:Tâm", "1:Tâm", null);
            for (int i = 0; i < 1300; i++) {
                editor.addVertex("người", null, Map.of("tên", "n" + i));
                editor.addEdge("quen", i % 2 == 0 ? "1:Tâm" : "1:n" + i, i % 2 == 0 ? "1:n" + i : "1:Tâm", null);
            }
            return null;
        });
        assertThat(app.data.removeVertex(graph, "1:Tâm")).isTrue();
        assertThat(app.data.removeVertex(graph, "1:Tâm")).isFalse();
        assertThat(app.data.<Long>reading(
                        graph, view -> view.edges(Search.all()).count()))
                .isZero();
        assertThat(app.names(graph)).hasSize(1300);
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-6: sửa thuộc tính thường được, thuộc tính tạo nên ID thì không")
    void update() {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of("tuổi", 30, "thành phố", "Huế"));
        app.person(graph, "Bình", Map.of());
        Map<String, Object> changes = new HashMap<>(Map.of("tuổi", 31, "tên", "An"));
        changes.put("thành phố", null);
        assertThat(app.data
                        .write(graph, editor -> editor.updateVertex("1:An", changes))
                        .properties())
                .containsExactly(Map.entry("tên", "An"), Map.entry("tuổi", 31));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "tạo nên ID",
                () -> app.data.write(graph, editor -> editor.updateVertex("1:An", Map.of("tên", "Bé"))));
        refused(
                ErrorCode.NOT_FOUND,
                "Không có đỉnh",
                () -> app.data.write(graph, editor -> editor.updateVertex("1:Lạ", Map.of())));
        Edge sent = app.data.write(
                graph,
                editor -> editor.addEdge("chuyển tiền", "1:An", "1:Bình", Map.of("ngày", "2026-01-01", "tiền", 5)));
        assertThat(app.data
                        .write(graph, editor -> editor.updateEdge(sent.id(), Map.of("tiền", 9)))
                        .properties()
                        .get("tiền"))
                .isEqualTo(9L);
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "tạo nên ID",
                () -> app.data.write(graph, editor -> editor.updateEdge(sent.id(), Map.of("ngày", "2026-01-02"))));
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "Thiếu thuộc tính",
                () -> app.data.write(graph, editor -> {
                    Map<String, Object> none = new HashMap<>();
                    none.put("tiền", null);
                    return editor.updateEdge(sent.id(), none);
                }));
        assertThat(app.data.<Boolean>write(graph, editor -> editor.removeEdge(sent.id())))
                .isTrue();
        assertThat(app.data.<Boolean>write(graph, editor -> editor.removeEdge(sent.id())))
                .isFalse();
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-7: hai người cùng thêm một số điện thoại thì chỉ một người được")
    void unique() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "Không số", Map.of());
        app.person(graph, "Cũng không", Map.of());
        for (int round = 0; round < 20; round++) {
            String phone = "09" + round;
            int current = round;
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService threads = Executors.newFixedThreadPool(4)) {
                List<Future<Boolean>> results = IntStream.range(0, 4)
                        .mapToObj(i -> threads.submit(CurrentUser.carry(() -> {
                            start.await();
                            try {
                                app.person(graph, "p" + current + "_" + i, Map.of("điện thoại", phone));
                                return true;
                            } catch (DomainException e) {
                                assertThat(e.code()).isEqualTo(ErrorCode.CONFLICT);
                                return false;
                            }
                        })))
                        .toList();
                start.countDown();
                int won = 0;
                for (Future<Boolean> result : results) {
                    won += result.get() ? 1 : 0;
                }
                assertThat(won).isEqualTo(1);
            }
        }
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "dài tối đa",
                () -> app.person(graph, "Dài", Map.of("điện thoại", "0".repeat(600))));
        app.data.write(
                graph,
                editor -> editor.updateVertex(
                        app.data.<Object>read(
                                graph,
                                view -> view.vertices(
                                                Search.label("người", new Condition("điện thoại", Operator.EQ, "090")))
                                        .findFirst()
                                        .orElseThrow()
                                        .id()),
                        Map.of("điện thoại", "080")));
        app.person(graph, "Nhận lại", Map.of("điện thoại", "090"));
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-8: hết hạn thì không thấy ngay, dọn sau; đỉnh mới cùng ID không thừa hưởng gì")
    void expiry() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA + """
                schema.vertexLabel('phiên').useCustomizeStringId().ttl(300).properties('điện thoại').nullableKeys('điện thoại').create();
                schema.edgeLabel('mở').link('người', 'phiên').create();
                schema.vertexLabel('vé').useCustomizeStringId().properties('ngày').ttl(1000).ttlStartTime('ngày').create();
                schema.indexLabel('một_phiên').onV('phiên').by('điện thoại').unique().create();
                """);
        app.person(graph, "An", Map.of());
        app.data.write(graph, editor -> {
            editor.addVertex("phiên", "s1", Map.of("điện thoại", "1"));
            editor.addVertex("vé", "cũ", Map.of("ngày", "2020-01-01"));
            editor.addVertex("vé", "mới", Map.of("ngày", LocalDateTime.now().plusDays(1)));
            return editor.addEdge("mở", "1:An", "s1", null);
        });
        app.data.reading(graph, view -> {
            assertThat(view.vertex("s1")).isNotNull();
            assertThat(view.vertex("cũ")).isNull();
            assertThat(view.vertex("mới")).isNotNull();
            assertThat(view.edges("1:An", Direction.OUT, List.of())).hasSize(1);
            return null;
        });
        Thread.sleep(350);
        app.data.reading(graph, view -> {
            assertThat(view.vertex("s1")).isNull();
            assertThat(view.edges("1:An", Direction.OUT, List.of())).isEmpty();
            assertThat(view.vertices(Search.label("phiên"))).isEmpty();
            return null;
        });
        app.data.write(graph, editor -> editor.addVertex("phiên", "s1", Map.of("điện thoại", "1")));
        assertThat(app.data.<Long>reading(
                        graph, view -> Fixture.rows(view, Table.OUT).count()))
                .isZero();
        Thread.sleep(350);
        app.data.write(graph, editor -> editor.addVertex("phiên", "s2", Map.of("điện thoại", "1")));
        sweeper.sweep(graph);
        app.data.reading(graph, view -> {
            assertThat(Fixture.rows(view, Table.VERTEX)).hasSize(3);
            return null;
        });
        app.assertConsistent(graph);
    }

    @Test
    @DisplayName("ELE-11: schema không đổi thì một lần ghi kéo dài không bắt người khác phải chờ")
    void aLongWriteDoesNotBlockOthers() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "An", Map.of());
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> slow = pool.submit(CurrentUser.carry(() -> app.data.write(graph, editor -> {
                inside.countDown();
                assertThat(waited(release)).isTrue();
                return editor.addVertex("người", null, Map.of("tên", "Bình"));
            })));
            assertThat(waited(inside)).isTrue();
            try {
                assertThat(pool.submit(CurrentUser.carry(() -> app.person(graph, "Chi", Map.of())))
                                .get(5, TimeUnit.SECONDS)
                                .label())
                        .isEqualTo("người");
            } finally {
                release.countDown();
            }
            slow.get(30, TimeUnit.SECONDS);
        }
        assertThat(app.names(graph)).containsExactly("An", "Bình", "Chi");
    }

    @Test
    @DisplayName("ELE-9: mọi kiểu điều kiện cho kết quả đúng và dùng đúng chỉ mục")
    void search() {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(
                graph,
                "Nguyễn An",
                Map.of("tuổi", 30, "thành phố", "Huế", "thẻ", List.of("vip", "mới"), "điện thoại", "1"));
        app.person(graph, "Nguyễn Bình", Map.of("tuổi", 27, "thành phố", "Huế", "thẻ", List.of("mới")));
        app.person(graph, "Trần Chi", Map.of("tuổi", -5, "thành phố", "Hà Nội"));
        app.person(graph, "Trần Dũng", Map.of("thành phố", "Hà Nội " + "x".repeat(600)));

        check(graph, "theo_tuổi", List.of("Nguyễn An", "Nguyễn Bình"), new Condition("tuổi", Operator.GTE, 27));
        check(graph, "theo_tuổi", List.of("Nguyễn An"), new Condition("tuổi", Operator.GT, 27));
        check(graph, "theo_tuổi", List.of("Trần Chi"), new Condition("tuổi", Operator.LT, "0"));
        check(
                graph,
                "theo_tuổi",
                List.of("Nguyễn Bình"),
                new Condition("tuổi", Operator.GT, 0),
                new Condition("tuổi", Operator.LTE, 27));
        check(graph, "theo_tuổi", List.of("Nguyễn An"), new Condition("tuổi", Operator.EQ, 30));
        check(
                graph,
                "theo_thành_phố_tuổi",
                List.of("Nguyễn An"),
                new Condition("thành phố", Operator.EQ, "Huế"),
                new Condition("tuổi", Operator.GT, 28));
        check(
                graph,
                "theo_thành_phố_tuổi",
                List.of("Nguyễn An", "Nguyễn Bình", "Trần Chi"),
                new Condition("thành phố", Operator.IN, List.of("Huế", "Hà Nội")));
        check(graph, null, List.of("Trần Dũng"), new Condition("thành phố", Operator.EQ, "Hà Nội " + "x".repeat(600)));
        check(graph, null, List.of(), new Condition("thành phố", Operator.EQ, "Hà Nội " + "x".repeat(601)));
        check(graph, "theo_thẻ", List.of("Nguyễn An", "Nguyễn Bình"), new Condition("thẻ", Operator.CONTAINS, "mới"));
        check(graph, "tìm_tên", List.of("Nguyễn An", "Nguyễn Bình"), new Condition("tên", Operator.SEARCH, "NGUYEN"));
        check(graph, "tìm_tên", List.of("Nguyễn Bình"), new Condition("tên", Operator.SEARCH, "binh nguyễn"));
        check(graph, "một_số_điện_thoại", List.of("Nguyễn An"), new Condition("điện thoại", Operator.EQ, "1"));
        check(
                graph,
                "LABEL",
                List.of("Nguyễn An", "Nguyễn Bình", "Trần Dũng"),
                new Condition("tên", Operator.NEQ, "Trần Chi"));
        check(graph, "LABEL", List.of("Trần Chi"), new Condition("tên", Operator.EQ, "Trần Chi"));
        assertThat(app.data.<Long>reading(
                        graph,
                        view -> view.vertices(new Search(List.of(), List.of(new Condition("tuổi", Operator.GT, 0))))
                                .count()))
                .isEqualTo(2);
        refused(
                ErrorCode.INVALID_ARGUMENT,
                "nhiều giá trị",
                () -> app.names(graph, new Condition("thẻ", Operator.EQ, "mới")));
    }

    private void check(Graph graph, String index, List<String> names, Condition... conditions) {
        assertThat(app.names(graph, conditions)).containsExactlyInAnyOrderElementsOf(names);
        if (index == null) {
            return;
        }
        VertexLabel label = app.schema(graph).vertexLabel("người");
        List<Condition> typed = List.of(conditions).stream()
                .map(c -> c.typed(label.property(c.property()).orElseThrow()))
                .toList();
        IndexPlan plan = IndexPlanner.plan(label, typed);
        assertThat(plan.index() == null ? "LABEL" : plan.index().name()).isEqualTo(index);
    }

    @Test
    @DisplayName("Đỉnh bị xóa trong lúc người khác nối cạnh vào: hoặc cạnh bị xóa theo, hoặc người nối được báo lỗi")
    void linkWhileRemoving() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        app.person(graph, "Tâm", Map.of());
        for (int round = 0; round < 60; round++) {
            app.person(graph, "An", Map.of());
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
                Future<?> remove = threads.submit(CurrentUser.carry(() -> {
                    start.await();
                    return app.data.removeVertex(graph, "1:An");
                }));
                Future<?> link = threads.submit(CurrentUser.carry(() -> {
                    start.await();
                    try {
                        return app.data.write(graph, editor -> editor.addEdge("quen", "1:Tâm", "1:An", null));
                    } catch (DomainException e) {
                        return null;
                    }
                }));
                start.countDown();
                remove.get();
                link.get();
            }
            assertThat(app.data.<Long>reading(
                            graph, view -> Fixture.rows(view, Table.OUT).count()))
                    .isZero();
        }
        app.assertConsistent(graph);
    }
}

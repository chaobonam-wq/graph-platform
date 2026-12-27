package vn.graphplatform.graphdata;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.store.error.ConflictException;
import vn.graphplatform.support.AppTest;

/** ELE-4, ELE-10: nhiều luồng cùng thêm, sửa, xóa trong lúc schema cũng đang đổi. */
@AppTest
class RandomOperationsTest {
    private static final int THREADS = 6;
    private static final int PEOPLE = 40;

    @Autowired
    Fixture app;

    private final AtomicInteger done = new AtomicInteger();
    private final AtomicInteger refused = new AtomicInteger();

    @Test
    @DisplayName("Sau hàng nghìn thao tác ngẫu nhiên, bảy bảng vẫn khớp nhau từng dòng")
    void random() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        run(graph, 700, () -> {});
        app.assertConsistent(graph);
        assertThat(done.get()).isGreaterThan(1000);
    }

    @Test
    @DisplayName("ELE-11: thêm, bỏ chỉ mục và thuộc tính trong lúc đang ghi thì không sót và không thừa dòng nào")
    void schemaChangesWhileWriting() throws Exception {
        Graph graph = app.graph(Fixture.SCHEMA);
        run(graph, 700, () -> {
            app.schemas.run(graph, """
                    schema.indexLabel('hai').onV('người').by('tên', 'tuổi').secondary().create();
                    schema.indexLabel('ba').onV('người').by('điện thoại', 'tuổi').shard().create();
                    """);
            app.schemas.run(graph, "schema.indexLabel('theo_tuổi').remove()");
            for (int i = 0; i < 12; i++) {
                if (i > 0) {
                    app.schemas.run(graph, """
                            schema.indexLabel('dựng_%d').remove();
                            schema.indexLabel('dựng_cạnh_%d').remove();
                            """.formatted(i - 1, i - 1));
                }
                app.schemas.run(graph, ("""
                        schema.indexLabel('dựng_%d').onV('người').by('tuổi').range().create();
                        schema.indexLabel('dựng_cạnh_%d').onE('quen').by('ngày').secondary().create();
                        """).formatted(i, i));
            }
        });
        app.awaitTasks(graph);
        List<Index> built = app.schema(graph).vertexLabel("người").propertyIndexes();
        assertThat(built).hasSize(7).allMatch(index -> index.status() == Status.CREATED);
        app.assertConsistent(graph);
        // Chỉ mục dựng sau phải cho cùng kết quả với chỉ mục có từ đầu.
        long people = app.data.<Long>read(
                graph,
                view -> view.vertices(Search.label("người"))
                        .filter(v -> v.properties().get("tuổi") != null)
                        .count());
        assertThat(app.names(graph, new Condition("tuổi", Operator.GTE, 0))).hasSize((int) people);
    }

    private void run(Graph graph, int operations, Runnable meanwhile) throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(THREADS)) {
            List<Future<?>> all = IntStream.range(0, THREADS)
                    .<Future<?>>mapToObj(seed -> threads.submit(CurrentUser.carry(() -> {
                        Random random = new Random(seed);
                        for (int i = 0; i < operations; i++) {
                            try {
                                one(graph, random);
                                done.incrementAndGet();
                            } catch (DomainException e) {
                                // Người khác vừa xóa mất đỉnh, hoặc trùng số điện thoại.
                                assertThat(e.code())
                                        .isIn(ErrorCode.INVALID_ARGUMENT, ErrorCode.NOT_FOUND, ErrorCode.CONFLICT);
                                refused.incrementAndGet();
                            } catch (ConflictException e) {
                                refused.incrementAndGet();
                            }
                        }
                        return null;
                    })))
                    .toList();
            meanwhile.run();
            for (Future<?> one : all) {
                one.get();
            }
        }
        System.out.printf("Đã làm %d thao tác, %d bị từ chối%n", done.get(), refused.get());
    }

    private void one(Graph graph, Random random) {
        String a = "1:p" + random.nextInt(PEOPLE);
        String b = "1:p" + random.nextInt(PEOPLE);
        Map<String, Object> properties = new HashMap<>();
        if (random.nextBoolean()) {
            properties.put("tuổi", random.nextInt(100));
        }
        if (random.nextBoolean()) {
            properties.put("thành phố", "tp" + random.nextInt(4));
        }
        if (random.nextInt(4) == 0) {
            properties.put("điện thoại", "" + random.nextInt(60));
        }
        if (random.nextBoolean()) {
            properties.put("thẻ", List.of("t" + random.nextInt(3), "t" + random.nextInt(3)));
        }
        Map<String, Object> day = Map.of("ngày", "2026-01-0" + (1 + random.nextInt(5)));
        switch (random.nextInt(10)) {
            case 0, 1, 2 -> {
                properties.put("tên", a.substring(2));
                app.data.write(graph, editor -> editor.addVertex("người", null, properties));
            }
            case 3 -> {
                properties.putIfAbsent("tuổi", null);
                app.data.write(graph, editor -> editor.updateVertex(a, properties));
            }
            case 4, 5 ->
                app.data.write(graph, editor -> editor.addEdge("quen", a, b, random.nextBoolean() ? day : null));
            case 6, 7 -> {
                Map<String, Object> money = new HashMap<>(day);
                money.put("tiền", random.nextInt(1000));
                app.data.write(graph, editor -> editor.addEdge("chuyển tiền", a, b, money));
            }
            case 8 -> app.data.removeVertex(graph, a);
            default -> {
                List<Edge> edges = app.data.read(
                        graph,
                        view -> view.edges(a, Direction.BOTH, List.of())
                                .limit(5)
                                .toList());
                for (Edge edge : edges) {
                    app.data.write(graph, editor -> editor.removeEdge(edge.id()));
                }
            }
        }
    }
}

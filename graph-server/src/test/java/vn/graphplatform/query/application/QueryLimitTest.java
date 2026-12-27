package vn.graphplatform.query.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.runtime.ExecutionEngine;
import vn.graphplatform.execution.runtime.QueryLimits;
import vn.graphplatform.execution.runtime.QueryLimits.Limit;
import vn.graphplatform.execution.runtime.RunningWorkRegistry;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/**
 * Chạy câu với những giới hạn rất nhỏ. Chỉ test thời gian mới dùng {@code hurried}: câu đầu tiên còn phải nạp thư viện
 * nên có thể chậm.
 */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class QueryLimitTest {
    @Autowired
    Lab lab;

    @Autowired
    QueryEngines engines;

    @Autowired
    JdbcClient sql;

    private ExecutionEngine runner;
    private ExecutionEngine hurried;
    private Graph graph;

    @BeforeAll
    void start() {
        runner = runner(Duration.ofSeconds(30));
        hurried = runner(Duration.ofMillis(400));
        graph = lab.modern();
        lab.data.write(graph, editor -> {
            for (int i = 0; i < 100; i++) {
                editor.addVertex("person", 100 + i, Map.of("name", "n" + i, "age", 100 + i));
            }
            return null;
        });
    }

    private ExecutionEngine runner(Duration time) {
        return new ExecutionEngine(
                lab.data,
                new QueryLimits(4, 4, new Limit(time, 50, 5), new Limit(time, 5000, 10)),
                new RunningWorkRegistry());
    }

    private QueryAnswer now(Query query) {
        return runner.runNow(graph, query.text(), view -> engines.run(view, query));
    }

    private QueryAnswer inTask(ExecutionEngine runner, Query query) {
        return runner.runInTask(graph, query.text(), view -> engines.run(view, query), ExecutionEngine.Watcher.NONE);
    }

    @AfterAll
    void stop() {
        runner.destroy();
        hurried.destroy();
    }

    @Test
    @DisplayName("QRY-1: đọc quá nhiều đỉnh và cạnh thì câu bị dừng, kể cả những đỉnh đọc lên mới thấy không khớp")
    void reads() {
        for (Map.Entry<Language, String> query : Map.of(
                        Language.GREMLIN, "g.V().has('lang', 'x')", Language.CYPHER, "MATCH (n {lang: 'x'}) RETURN n")
                .entrySet()) {
            assertThatThrownBy(() -> now(new Query(query.getKey(), query.getValue(), null)))
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("phải đọc hơn 50");
            assertThat(rows(inTask(runner, new Query(query.getKey(), query.getValue(), null))))
                    .isEmpty();
        }
        assertThatThrownBy(() -> now(new Query(Language.CYPHER, "MATCH (n:person) SET n.lang = 'vi'", null)))
                .hasMessageContaining("phải đọc hơn 50");
        assertThat(lab.run(graph, Language.CYPHER, "MATCH (n:person {lang: 'vi'}) RETURN n")
                        .rows())
                .as("câu ghi bị dừng thì không ghi gì")
                .isEmpty();
    }

    @Test
    @DisplayName("QRY-1: chạy quá lâu thì bị dừng, kể cả vòng lặp không đọc dữ liệu; sau đó mọi thứ vẫn dùng được")
    void time() {
        String regex = "a".repeat(40) + "!";
        Map<String, Language> endless = new LinkedHashMap<>();
        endless.put(
                "RETURN reduce(s = 0, x IN range(1, 1000000) | s + size([y IN range(1, 1000) WHERE y > x]))",
                Language.CYPHER);
        endless.put(
                "UNWIND range(1, 10000) AS a UNWIND range(1, 10000) AS b UNWIND range(1, "
                        + "10000) AS c WITH a WHERE a < 0 RETURN a",
                Language.CYPHER);
        endless.put("RETURN '" + regex + "' =~ '(a|aa)+\\\\1b'", Language.CYPHER);
        endless.put(
                "MATCH (a {id: 1})-[r*]-(b) MATCH (c {id: 1})-[s*]-(d) UNWIND range(1, "
                        + "100000) AS x WITH a WHERE false RETURN a",
                Language.CYPHER);
        endless.put("g.inject(1).repeat(__.identity()).until(__.is(2))", Language.GREMLIN);
        endless.put("g.inject('" + regex + "').filter(__.is(regex('^(a|aa)+\\\\1b$')))", Language.GREMLIN);
        endless.put("g.inject(1).repeat(__.math('_ + 1')).until(__.is(0)).count()", Language.GREMLIN);
        endless.forEach((text, language) -> {
            long start = System.nanoTime();
            assertThatThrownBy(() -> inTask(hurried, new Query(language, text, null)))
                    .as(text)
                    .isInstanceOf(DomainException.class)
                    .hasMessageMatching("(?s).*(chạy quá|phải đọc hơn).*");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).as(text).isLessThan(Duration.ofSeconds(5));
        });
        assertThat(Thread.interrupted()).as("không để lại dấu ngắt trên luồng").isFalse();
        assertThat(sql.sql("select count(*) from graph").query(Long.class).single())
                .isPositive();
        assertThat(rows(now(new Query(Language.GREMLIN, "g.V(1).values('name')", null))))
                .hasSize(1);
    }

    @Test
    @DisplayName("QRY-2: quá số kết quả thì cắt và báo là đã cắt, vừa đủ thì không báo")
    void results() {
        for (Map.Entry<Language, String> query : Map.of(
                        Language.GREMLIN, "g.V().limit(%d)", Language.CYPHER, "MATCH (n) RETURN n LIMIT %d")
                .entrySet()) {
            Map<String, Object> many = now(new Query(
                            query.getKey(), query.getValue().formatted(9), null))
                    .view();
            assertThat(many).containsEntry("result_truncated", true).containsEntry("result_limit", 5);
            assertThat((List<?>) ((Map<?, ?>) many.get("json_view")).get("data"))
                    .hasSize(5);
            assertThat(now(new Query(query.getKey(), query.getValue().formatted(5), null))
                            .view())
                    .containsEntry("result_truncated", false);
        }
    }

    @Test
    @DisplayName("Ba dạng kết quả: hình có đủ hai đầu mỗi cạnh, bảng có cột theo nội dung, JSON giữ nguyên cấu trúc")
    void shapes() {
        Map<String, Object> path = now(new Query(Language.GREMLIN, "g.V(1).out('knows').path()", null))
                .view();
        assertThat(picture(path, "vertices")).hasSize(3);
        assertThat(picture(path, "edges"))
                .as("chỉ có đỉnh thì tự nối các cạnh giữa chúng")
                .hasSize(2);
        assertThat(((Map<?, ?>) path.get("table_view")).get("header"))
                .asString()
                .isEqualTo("[Kết quả]");

        Map<String, Object> edges =
                now(new Query(Language.GREMLIN, "g.V(1).outE('created')", null)).view();
        assertThat(picture(edges, "vertices")).hasSize(2);
        assertThat(((Map<?, ?>) edges.get("table_view")).get("header"))
                .asString()
                .isEqualTo("[id, label, source, target, weight]");

        Map<String, Object> values = now(new Query(
                        Language.CYPHER, "MATCH (a {id: 1})-[r:created]->(b) RETURN a, r.weight AS w, b.name", null))
                .view();
        assertThat(((Map<?, ?>) values.get("table_view")).get("header"))
                .asString()
                .isEqualTo("[a, w, b.name]");
        assertThat(((Map<?, ?>) values.get("json_view")).get("data"))
                .asString()
                .isEqualTo("[{a={id=1, label=person, properties={name=marko, age=29}}, w=0.4, b.name=lop}]");
        assertThat(picture(values, "vertices")).hasSize(1);

        // marko -created→ lop có trong câu hỏi; josh thì lẻ loi nên được nối với marko và lop, còn marko, lop giữ
        // nguyên một cạnh.
        Map<String, Object> mixed = now(new Query(
                        Language.CYPHER,
                        "MATCH (a {id: 1})-[r:created]->(b), (c {name: 'josh'}) RETURN a, r, b, c",
                        null))
                .view();
        assertThat(picture(mixed, "edges").stream()
                        .map(edge -> ((Map<?, ?>) edge).get("label").toString())
                        .sorted())
                .containsExactly("created", "created", "knows");
        assertThat(picture(mixed, "vertices")).hasSize(3);

        Map<String, Object> nothing = now(new Query(Language.CYPHER, "MATCH (n {id: 999}) RETURN n.name AS x", null))
                .view();
        assertThat(((Map<?, ?>) nothing.get("table_view")).get("header"))
                .asString()
                .isEqualTo("[x]");
        assertThat(picture(nothing, "vertices")).isEmpty();
    }

    @Test
    @DisplayName("QRY-4: một câu ghi là một giao dịch: sai ở bước cuối thì những bước trước cũng không được ghi")
    void oneTransaction() {
        Map<Language, String> wrong = Map.of(
                Language.GREMLIN,
                "g.addV('person').property(T.id, 900); g.addV('person').property(T.id, " + "901).property('age', 'x')",
                Language.CYPHER,
                "CREATE (:person {id: 900}) CREATE (:person {id: 901, age: 'x'})");
        wrong.forEach((language, text) ->
                assertThatThrownBy(() -> now(new Query(language, text, null))).isInstanceOf(DomainException.class));
        assertThat(lab.run(graph, Language.GREMLIN, "g.V(900, 901)").rows()).isEmpty();
    }

    @Test
    @DisplayName("QRY-9: nhiều người cùng MERGE và cùng cộng vào một số thì không mất lần nào")
    void concurrentWrites() throws Exception {
        Graph counters = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('lần').asInt().create();
                schema.vertexLabel('đếm').properties('tên', 'lần').primaryKeys('tên').nullableKeys('lần').create();
                schema.edgeLabel('nối').link('đếm', 'đếm').properties('lần').nullableKeys('lần').create();
                """);
        lab.run(counters, Language.CYPHER, "CREATE (:đếm {tên: 'a'}), (:đếm {tên: 'b'})");
        List<String> texts = List.of(
                "MERGE (c:đếm {tên: 'x'}) ON CREATE SET c.lần = 1 ON MATCH SET c.lần = c.lần + 1",
                "MATCH (a:đếm {tên: 'a'}), (b:đếm {tên: 'b'}) MERGE (a)-[c:nối]->(b) ON CREATE SET c.lần = "
                        + "1 ON MATCH SET c.lần = c.lần + 1");
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Future<?>> all = new ArrayList<>();
            for (int i = 0; i < 160; i++) {
                String text = texts.get(i % 2);
                all.add(pool.submit(CurrentUser.carry(() -> runner.runNow(
                        counters, text, view -> engines.run(view, new Query(Language.CYPHER, text, null))))));
            }
            for (Future<?> one : all) {
                one.get();
            }
        }
        assertThat(lab.run(counters, Language.CYPHER, "MATCH (c:đếm {tên: 'x'}) RETURN c.lần")
                        .rows())
                .containsExactly(List.of(80L));
        assertThat(lab.run(counters, Language.CYPHER, "MATCH ()-[c:nối]->() RETURN c.lần")
                        .rows())
                .containsExactly(List.of(80L));
    }

    private static List<?> rows(QueryAnswer queryAnswer) {
        return (List<?>) ((Map<?, ?>) queryAnswer.view().get("json_view")).get("data");
    }

    private static List<?> picture(Map<String, Object> view, String kind) {
        return (List<?>) ((Map<?, ?>) view.get("graph_view")).get(kind);
    }
}

package vn.graphplatform.query.cypher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.session.ExecutionBudget;
import vn.graphplatform.execution.session.HelperThreads;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/**
 * Mỗi câu chạy hai lần, một luồng rồi nhiều luồng, và hai lần phải giống hệt nhau: từng giá trị, cả thứ tự, cả số lần
 * đọc.
 */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class ParallelQueryTest {
    private static final int PEOPLE = 6000;
    private static final int CITIES = 40;
    private static final int HUB = PEOPLE + 1;

    @Autowired
    Lab lab;

    private Graph graph;

    private HelperThreads helpers(int most) {
        return lab.helpers(most);
    }

    private Lab.Result alone(String text, int limit) {
        return lab.run(graph, cypher(text), limit, 1_000_000, HelperThreads.NONE);
    }

    @BeforeAll
    void start() {
        graph = lab.graph("""
                schema.propertyKey('name').asText().create();
                schema.propertyKey('age').asInt().create();
                schema.propertyKey('money').asDouble().create();
                schema.propertyKey('when').asInt().create();
                schema.vertexLabel('city').useCustomizeNumberId().properties('name').create();
                schema.vertexLabel('person').useCustomizeNumberId().properties('name', 'age', 'money').nullableKeys('money').create();
                schema.edgeLabel('lives').link('person', 'city').create();
                schema.edgeLabel('calls').link('person', 'person').multiTimes().properties('when').sortKeys('when').create();
                schema.edgeLabel('texts').link('person', 'person').multiTimes().properties('when').sortKeys('when').create();
                schema.indexLabel('person_age').onV('person').by('age').range().create();
                """);
        Random random = new Random(7);
        lab.data.write(graph, editor -> {
            for (int i = 0; i < CITIES; i++) {
                editor.addVertex("city", 100_000 + i, Map.of("name", "city" + i));
            }
            editor.addVertex("person", HUB, Map.of("name", "hub", "age", 100));
            editor.addEdge("texts", (long) HUB, (long) HUB, Map.of("when", 0));
            return null;
        });
        for (int from = 0; from < PEOPLE; from += 500) {
            int start = from;
            lab.data.write(graph, editor -> {
                for (int i = start; i < start + 500; i++) {
                    Map<String, Object> properties = random.nextInt(10) == 0
                            ? Map.of("name", "p" + i % 700, "age", random.nextInt(90))
                            : Map.of(
                                    "name",
                                    "p" + i % 700,
                                    "age",
                                    random.nextInt(90),
                                    "money",
                                    random.nextGaussian() * 1e9);
                    editor.addVertex("person", i, properties);
                    editor.addEdge("lives", (long) i, 100_000L + random.nextInt(CITIES), Map.of());
                    // Đỉnh này nhiều cạnh tới mức phải cắt riêng phần cạnh của nó, theo cả hai chiều, và nó có cả cạnh
                    // nối với chính nó.
                    editor.addEdge("texts", (long) i, (long) HUB, Map.of("when", i));
                    editor.addEdge("texts", (long) HUB, (long) i, Map.of("when", i + 1));
                    // Vài người được gọi rất nhiều, như ngoài đời.
                    for (int call = 0; call < 3 && i > 0; call++) {
                        long to = random.nextInt(4) == 0 ? random.nextInt(Math.min(i, 5)) : random.nextInt(i);
                        editor.addEdge("calls", (long) i, to, Map.of("when", i * 10 + call));
                    }
                }
                return null;
            });
        }
    }

    private static Query cypher(String text) {
        return new Query(Language.CYPHER, text, null);
    }

    private Lab.Result same(String text, int limit) {
        Lab.Result one = alone(text, limit);
        Lab.Result many = lab.run(graph, cypher(text), limit, 1_000_000, helpers(4));
        assertThat(many.columns()).as(text).isEqualTo(one.columns());
        assertThat(Lab.plain(many.rows())).as(text).isEqualTo(Lab.plain(one.rows()));
        return many;
    }

    private static final List<String> WHOLE = List.of(
            "MATCH (p:person) RETURN count(*)",
            "MATCH (p:person) WHERE p.age > 30 RETURN count(p.money), sum(p.money), avg(p.money), "
                    + "min(p.money), max(p.money)",
            "MATCH (p:person) RETURN p.age AS age, count(*) AS people, sum(p.age) "
                    + "AS total, avg(p.money) AS money ORDER BY age",
            "MATCH (p:person) RETURN p.age, collect(p.name), collect(DISTINCT p.name), count(DISTINCT p.name)",
            "MATCH (p:person) RETURN p.name, sum(DISTINCT p.age), avg(DISTINCT "
                    + "p.age) ORDER BY p.name DESC SKIP 5 LIMIT 20",
            "MATCH (p:person) RETURN p.name, p.age ORDER BY p.age DESC, p.name",
            "MATCH (p:person) RETURN p ORDER BY p.age LIMIT 50",
            "MATCH (p:person) RETURN DISTINCT p.age",
            "MATCH (p:person) RETURN DISTINCT p.name AS name ORDER BY name SKIP 3 LIMIT 10",
            "MATCH (p:person) WHERE p.name = 'p77' RETURN p",
            "MATCH (p:person) WHERE p.age IN [1, 5, 80] RETURN p.name, p.age",
            "MATCH (p:person) WHERE p.age >= 20 AND p.age < 60 RETURN p.age, count(*) "
                    + "AS n ORDER BY n DESC, p.age LIMIT 5",
            "MATCH (n) RETURN labels(n), count(*)",
            "MATCH ()-[c:calls]->() RETURN count(c.when), max(c.when)",
            "MATCH (a)-[c]->(b) RETURN type(c), count(*), count(DISTINCT b)",
            "MATCH (p:person)-[:lives]->(c:city) RETURN c.name, count(p) AS people, "
                    + "avg(p.age) ORDER BY people DESC, c.name",
            "MATCH (p:person)-[:calls]->(q)-[:lives]->(c) WHERE p.age > 80 RETURN c, count(DISTINCT q) AS "
                    + "n ORDER BY n DESC, c.name LIMIT 7",
            "MATCH (p:person) WHERE EXISTS { (p)-[:calls]->(:person {age: 7}) } RETURN count(p)",
            "MATCH (p:person) WITH p.age AS age, p WHERE age < 10 MATCH (p)-[c:calls]->(q) RETURN age, "
                    + "count(c), keys(p), properties(p).name",
            "MATCH (p:person) WITH p.age AS age, count(*) AS n WHERE n > 60 MATCH (q:person {age: "
                    + "age})-[:lives]->(c) RETURN age, n, count(DISTINCT c)",
            "MATCH (p:person) WITH p ORDER BY p.age, p.name LIMIT 3 MATCH (p)<-[:calls*1..3]-(q) "
                    + "RETURN p.name, count(q)",
            "MATCH (p:person) OPTIONAL MATCH (p)-[c:calls]->(q:person {age: 3}) RETURN p.age, count(q) ORDER BY p.age",
            "MATCH (p:person {age: 5}) CALL { WITH p MATCH (p)-[:calls]->(q) RETURN "
                    + "count(q) AS n } RETURN n, count(*) ORDER BY n",
            "MATCH (p:person) UNWIND [p.age, p.age + 1] AS x RETURN x, count(*) ORDER BY x",
            "MATCH (p:person {age: 5}) RETURN p.name UNION MATCH (p:person {age: 6}) RETURN p.name",
            "MATCH (p:person) RETURN count(*) AS n UNION ALL MATCH (c:city) RETURN count(*) AS n");

    private static final List<String> SPREAD = List.of(
            "MATCH (p {id: 1})<-[:calls]-(q) RETURN count(q), sum(q.money)",
            "MATCH (p {id: 1})<-[:calls]-(q)<-[:calls]-(r) RETURN count(r), count(DISTINCT r)",
            "MATCH (p {id: 5000})-[:calls*1..4]->(q) RETURN count(q), count(DISTINCT q)",
            "MATCH (p {id: 5000})-[c:calls*0..3]->(q) RETURN q.name, size(c) AS n ORDER BY n, q.name",
            "MATCH (p {id: 5000})-[:calls*]->(q {id: 0}) RETURN count(*)",
            "MATCH path = (p {id: 3000})-[:calls*2..3]-(q:person {age: 9}) RETURN path ORDER BY "
                    + "length(path), q.name LIMIT 30",
            "MATCH (q:person)<-[:calls*1..2]-(p {id: 4000}) RETURN DISTINCT q",
            "MATCH (p {id: 100}) MATCH (p)-[:calls]->(q) MATCH (q)-[:lives]->(c)<-[:lives]-(r) WITH r, "
                    + "count(*) AS n RETURN r.age, sum(n) ORDER BY r.age",
            "UNWIND [1, 2, 3, 4000] AS id MATCH (p {id: id})<-[:calls]-(q)-[:lives]->(c) RETURN id, "
                    + "c.name, count(q) ORDER BY id, c.name",
            "MATCH (p {id: 1})<-[c:calls]-(q) RETURN collect(c.when)",
            "MATCH (h {id: 6001})<-[c:texts]-(q) RETURN count(c), sum(c.when), collect(q.age)",
            "MATCH (h {id: 6001})-[c:texts]-(q) RETURN q.age, count(*), sum(c.when)",
            "MATCH (h {id: 6001})-[c]->(q)-[:lives]->(x) RETURN x.name, count(c)",
            "MATCH (h {id: 6001})-[c:texts*1..2]->(q) RETURN size(c), count(*), count(DISTINCT q)",
            "MATCH (h {id: 6001})-[c:texts*0..1]-(q) RETURN size(c), count(*), min(q.name)",
            "MATCH (h {id: 6001})-[c:texts]-(q {age: 7})-[d:lives]->(x) RETURN "
                    + "q, c.when, x.name ORDER BY c.when LIMIT 100",
            "MATCH (x:city)<-[:lives]-(q)<-[c:texts]-(h {id: 6001}) RETURN x.name, sum(c.when)",
            "MATCH (h {id: 6001})-[:texts]->(q) MATCH (q)-[c:texts]->(h) RETURN count(c), sum(c.when)",
            "MATCH (p {id: 999999})-[:calls]->(q) RETURN count(q)");

    @Test
    @DisplayName("QRY-14: nhiều luồng cùng làm một câu thì kết quả giống hệt chạy một luồng, đúng cả thứ tự")
    void same() {
        AtomicInteger helped = new AtomicInteger();
        for (String text : WHOLE) {
            Lab.Result result = same(text, Integer.MAX_VALUE);
            if (result.threads() > 1) {
                helped.incrementAndGet();
            }
            same(text, 10);
        }
        assertThat(helped.get()).as("số câu thật sự được nhiều luồng làm").isGreaterThan(WHOLE.size() * 2 / 3);
        helped.set(0);
        for (String text : SPREAD) {
            if (same(text, Integer.MAX_VALUE).threads() > 1) {
                helped.incrementAndGet();
            }
        }
        assertThat(helped.get())
                .as("số câu đi từ một đỉnh thật sự được nhiều luồng làm")
                .isGreaterThan(SPREAD.size() / 2);
    }

    @Test
    @DisplayName("QRY-14: số lần đọc của câu nhiều luồng bằng câu một luồng")
    void reads() {
        for (String text : List.of(
                "MATCH (p:person) RETURN sum(p.age)",
                "MATCH (p:person)-[:lives]->(c) RETURN c.name, count(*)",
                "MATCH (p {id: 5000})-[:calls*1..4]->(q) RETURN count(q)",
                "MATCH (p {id: 1})<-[:calls]-(q)<-[:calls]-(r) RETURN count(DISTINCT r)")) {
            Lab.Result many = same(text, Integer.MAX_VALUE);
            assertThat(many.reads())
                    .as(text)
                    .isEqualTo(alone(text, Integer.MAX_VALUE).reads());
        }
    }

    @Test
    @DisplayName("QRY-14: câu ngẫu nhiên cũng vậy, với số luồng nào cũng vậy")
    void random() {
        long seed = System.nanoTime();
        Random random = new Random(seed);
        List<String> starts = List.of("(a:person)", "(a:person {age: %d})", "(a {id: %d})", "(a:city)", "(a)");
        List<String> hops = List.of(
                "-[r:calls]->",
                "<-[r:calls]-",
                "-[r:calls]-",
                "-[r:lives]->",
                "<-[r:lives]-",
                "-[r:calls*1..2]->",
                "-[r:calls*0..3]->",
                "-[r]-");
        List<String> ends = List.of(
                "count(*)",
                "a.name, count(*)",
                "b.age, count(DISTINCT a), min(b.name)",
                "DISTINCT b.age",
                "b.age, sum(b.money), collect(DISTINCT b.age % 7)");
        for (int i = 0; i < 60; i++) {
            String start = starts.get(random.nextInt(starts.size())).formatted(random.nextInt(90));
            String hop = hops.get(random.nextInt(hops.size()));
            // Đi hai chiều từ mọi người qua mấy đỉnh có hàng nghìn cạnh thì quá lâu cho một bài kiểm tra.
            String limited = "MATCH " + start + " WITH a LIMIT " + (1 + random.nextInt(40)) + " MATCH (a)" + hop
                    + "(b) RETURN " + ends.get(random.nextInt(ends.size()));
            String text = "seed " + seed + ": " + limited;
            Lab.Result one = alone(limited, Integer.MAX_VALUE);
            for (int most : new int[] {2, 7}) {
                Lab.Result many = lab.run(graph, cypher(limited), Integer.MAX_VALUE, 1_000_000, helpers(most));
                assertThat(Lab.plain(many.rows())).as(text).isEqualTo(Lab.plain(one.rows()));
            }
        }
    }

    @Test
    @DisplayName("QRY-14: lỗi của câu và giới hạn số lần đọc hiện ra y như khi chạy một luồng")
    void errors() {
        for (String text : List.of(
                "MATCH (p:person) RETURN sum(p.name)",
                "MATCH (p:person) RETURN max(1 / (p.age - 44))",
                "MATCH (p {id: 1})<-[:calls]-(q) RETURN collect(q.name + 1 - 1)")) {
            String[] messages = new String[2];
            for (int i = 0; i < 2; i++) {
                HelperThreads used = i == 0 ? HelperThreads.NONE : helpers(4);
                try {
                    lab.run(graph, cypher(text), 100, 1_000_000, used);
                } catch (DomainException e) {
                    messages[i] = e.getMessage();
                }
            }
            assertThat(messages[1]).as(text).isNotNull().isEqualTo(messages[0]);
        }
        String text = "MATCH (p:person) RETURN sum(p.age)";
        assertThatThrownBy(() -> lab.run(graph, cypher(text), 100, PEOPLE, helpers(4)))
                .hasMessageContaining("phải đọc hơn " + PEOPLE);
        assertThat(lab.run(graph, cypher(text), 100, PEOPLE + 1, helpers(4)).reads())
                .isEqualTo(PEOPLE + 1);
        assertThat(lab.run(
                                graph,
                                cypher("MATCH (p:person) WHERE 1000 / (p.age - 200) < 0 RETURN p.name LIMIT 3"),
                                100,
                                1_000_000,
                                helpers(4))
                        .rows())
                .hasSize(3);
    }

    @Test
    @DisplayName("QRY-14: dừng một câu đang chạy trên nhiều luồng thì nó dừng ngay, và không luồng nào còn làm nữa")
    void stopping() throws Exception {
        AtomicInteger working = new AtomicInteger();
        HelperThreads counted = new HelperThreads() {
            private final HelperThreads all = helpers(4);

            @Override
            public Duration patience() {
                return Duration.ZERO;
            }

            @Override
            public int most() {
                return 4;
            }

            @Override
            public boolean run(Runnable work) {
                working.incrementAndGet();
                return all.run(() -> {
                    work.run();
                    working.decrementAndGet();
                });
            }
        };
        // Không có cách nào làm xong câu này trong vài giây.
        Query endless = cypher("MATCH (a:person)-[:texts*1..6]-(b) RETURN count(DISTINCT b)");
        ExecutionBudget executionBudget = new ExecutionBudget(Duration.ofSeconds(20), Long.MAX_VALUE, () -> {});
        Thread stopper = Thread.ofVirtual().start(() -> {
            while (executionBudget.reads() < 1000) {
                Thread.onSpinWait();
            }
            executionBudget.stop();
        });
        assertThatThrownBy(() -> lab.run(graph, endless, 100, () -> executionBudget, counted))
                .hasMessage("Quản trị hệ thống đã dừng câu này");
        stopper.join();
        ExecutionBudget quick = new ExecutionBudget(Duration.ofMillis(300), Long.MAX_VALUE, () -> {});
        assertThatThrownBy(() -> lab.run(graph, endless, 100, () -> quick, counted))
                .hasMessageContaining("chạy quá 0 giây");
        // Luồng rời câu xong mới giảm số đếm, nên có thể chậm hơn một chút.
        for (int i = 0; i < 1000 && working.get() > 0; i++) {
            Thread.sleep(1);
        }
        assertThat(working).as("số luồng còn đang giúp").hasValue(0);
    }

    @Test
    @DisplayName("QRY-14: câu ghi, PROFILE và khi không mượn được luồng nào thì chạy trên một luồng")
    void alone() {
        assertThat(lab.run(graph, cypher("PROFILE MATCH (p:person) RETURN sum(p.age)"), 100, 1_000_000, helpers(4))
                        .threads())
                .isEqualTo(1);
        assertThat(lab.run(
                                graph,
                                cypher("MATCH (c:city {id: 100000}) SET c.name = 'city0' RETURN c.name"),
                                100,
                                1_000_000,
                                helpers(4))
                        .threads())
                .isEqualTo(1);
        List<Runnable> refused = new ArrayList<>();
        HelperThreads busy = new HelperThreads() {
            @Override
            public Duration patience() {
                return Duration.ZERO;
            }

            @Override
            public int most() {
                return 4;
            }

            @Override
            public boolean run(Runnable work) {
                refused.add(work);
                return false;
            }
        };
        Lab.Result result = lab.run(graph, cypher("MATCH (p:person) RETURN p.age, count(*)"), 100, 1_000_000, busy);
        assertThat(refused).isNotEmpty();
        assertThat(result.threads()).isEqualTo(1);
        assertThat(result.rows())
                .isEqualTo(alone("MATCH (p:person) RETURN p.age, count(*)", 100).rows());
    }
}

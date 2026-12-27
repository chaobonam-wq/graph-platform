package vn.graphplatform.query.cypher;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.Lab.Result;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.QueryPlan;
import vn.graphplatform.support.AppTest;

/** Câu Cypher được chạy theo đường nào, và người viết xem được những gì về đường đó. */
@AppTest
class PlanTest {
    private static final int PEOPLE = 3000;

    @Autowired
    Lab lab;

    private Graph graph;

    @BeforeEach
    void create() {
        graph = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tuổi').asInt().create();
                schema.vertexLabel('người').useCustomizeNumberId().properties('tên', 'tuổi').create();
                schema.vertexLabel('tỉnh').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('ở').link('người', 'tỉnh').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                """);
        lab.data.write(graph, editor -> {
            for (String name : List.of("Huế", "Vinh")) {
                editor.addVertex("tỉnh", null, Map.of("tên", name));
            }
            for (int i = 0; i < PEOPLE; i++) {
                editor.addVertex("người", i, Map.of("tên", "Người " + i, "tuổi", i % 100));
            }
            Object hue = editor.vertexId("tỉnh", List.of("Huế"));
            Object vinh = editor.vertexId("tỉnh", List.of("Vinh"));
            for (long i = 0; i < PEOPLE; i++) {
                editor.addEdge("ở", i, i < 5 ? hue : vinh, Map.of());
                editor.addEdge("quen", i, (i + 1) % PEOPLE, Map.of());
            }
            return null;
        });
    }

    private Result run(String text) {
        return lab.run(graph, Language.CYPHER, text);
    }

    private static List<String> operators(Result result) {
        return result.plan().steps().stream().map(QueryPlan.Step::operator).toList();
    }

    private static Stream<QueryPlan.Step> all(QueryPlan.Step step) {
        return Stream.concat(Stream.of(step), step.inner().stream().flatMap(PlanTest::all));
    }

    @Test
    @DisplayName("QRY-10: bắt đầu từ chỗ ít dữ liệu hơn, dù câu viết ngược lại và không loại nào có chỉ mục")
    void startsFromTheSmallSide() {
        Result result = run("PROFILE MATCH (n:người)-[:ở]->(t:tỉnh) WHERE t.tên STARTS WITH 'Hu' RETURN n.tên");
        assertThat(result.rows()).hasSize(5);
        assertThat(result.plan().steps().getFirst().detail()).contains("tỉnh");
        // Hai tỉnh, 5 cạnh, 5 người. Đi từ phía người thì phải đọc 3.000 người và 3.000 cạnh.
        assertThat(result.reads()).isLessThan(20);
    }

    @Test
    @DisplayName("QRY-10: hỏi mọi cạnh của một loại thì đọc thẳng các cạnh, không đọc đỉnh trước")
    void scansEdgesDirectly() {
        Result result = run("PROFILE MATCH (a:người)-[r:quen]->(b:người) RETURN count(r), max(b.tuổi)");
        assertThat(result.first()).containsExactly((long) PEOPLE);
        assertThat(operators(result)).startsWith("RelationshipTypeScan");
        assertThat(result.reads()).isEqualTo(PEOPLE * 2);
    }

    @Test
    @DisplayName("QRY-10: chỉ hỏi có bao nhiêu thì đếm khóa, không đọc nội dung nên không tính vào giới hạn đọc")
    void countsWithoutReading() {
        Map.of(
                        "MATCH (n) RETURN count(*)",
                        PEOPLE + 2L,
                        "MATCH (n:người) RETURN count(n) AS số",
                        (long) PEOPLE,
                        "MATCH (a:người)-->(b) RETURN count(b)",
                        PEOPLE * 2L,
                        "MATCH (t:tỉnh)<-[r]-() RETURN count(r)",
                        (long) PEOPLE,
                        "MATCH ()-[:quen]->(:người) RETURN count(*)",
                        (long) PEOPLE)
                .forEach((text, count) -> {
                    Result result = run(text);
                    assertThat(result.first()).as(text).containsExactly(count);
                    assertThat(result.reads()).as(text).isZero();
                });
        assertThat(run("MATCH (n:người) RETURN count(n) AS số").columns()).containsExactly("số");
        assertThat(operators(run("PROFILE MATCH (n:tỉnh) RETURN count(*)"))).containsExactly("NodeCountFromCountStore");
        // Không có loại cạnh nào nối như vậy.
        assertThat(run("MATCH (:tỉnh)-[r]->() RETURN count(r)").first()).containsExactly(0L);
        assertThat(run("MATCH (a)-[r:quen]->(a) RETURN count(r)").first()).containsExactly(0L);
        assertThat(run("MATCH (a:người)-[r:quen]-(b) RETURN count(r)").first()).containsExactly(PEOPLE * 2L);
    }

    @Test
    @DisplayName("QRY-10: nhiều chỉ mục dùng được thì chọn cái ra ít kết quả hơn")
    void picksTheSelectiveIndex() throws InterruptedException {
        lab.change(graph, """
                schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create();
                schema.indexLabel('theo_tên').onV('người').by('tên').secondary().create();
                """);
        Result result = run("PROFILE MATCH (a:người)-[:quen]->(b:người) WHERE a.tuổi > 10 AND "
                + "b.tên = 'Người 7' RETURN a.tuổi, b.tên");
        assertThat(result.rows()).isEmpty();
        assertThat(result.plan().steps().getFirst().detail()).contains("theo_tên");
        assertThat(result.reads()).isLessThan(5);
    }

    @Test
    @DisplayName("QRY-11: EXPLAIN chỉ cho xem kế hoạch: không đọc, không ghi")
    void explain() {
        Result result = run("EXPLAIN MATCH (n:người) WHERE n.tuổi = 7 SET n.tên = 'x' RETURN n");
        assertThat(result.reads()).isZero();
        assertThat(result.columns()).containsExactly("Bước", "Việc", "Chi tiết", "Ước lượng số dòng");
        assertThat(operators(result)).containsExactly("NodeByLabelScan", "Filter", "SetProperty", "ProduceResults");
        assertThat(result.plan().measured()).isFalse();
        assertThat(result.plan().steps()).allSatisfy(step -> {
            assertThat(step.expectedRows()).isNotNull();
            assertThat(step.rows()).isNull();
        });
        // Khoảng một phần mười số người. RocksDB chỉ ước lượng số khóa, lúc chưa ghi hết xuống đĩa thì lệch vài chục
        // phần trăm.
        assertThat(result.plan().steps().getFirst().expectedRows()).isBetween(PEOPLE / 20L, PEOPLE / 5L);
        assertThat(run("MATCH (n:người {tên: 'x'}) RETURN count(n)").first()).containsExactly(0L);
    }

    @Test
    @DisplayName("QRY-11: PROFILE vừa trả kết quả vừa cho biết từng bước đọc bao nhiêu, cộng lại đúng bằng cả câu")
    void profile() {
        String text = """
                MATCH (n:người) WHERE n.tuổi < 10 AND EXISTS { (n)-[:ở]->(:tỉnh {tên: 'Vinh'}) }
                WITH n.tuổi AS tuổi, count(*) AS số
                CALL { WITH tuổi MATCH (m:người {id: 1}) RETURN m.tên AS tên }
                RETURN DISTINCT tuổi, số, tên ORDER BY tuổi DESC SKIP 1 LIMIT 3 UNION ALL RETURN 1 AS tuổi, 2 AS số, 'a' AS tên""";
        Result plain = run(text);
        Result result = run("profile " + text);
        assertThat(result.rows()).isEqualTo(plain.rows()).hasSize(4);
        assertThat(plain.plan()).isNull();
        assertThat(result.plan().measured()).isTrue();
        List<QueryPlan.Step> steps =
                result.plan().steps().stream().flatMap(PlanTest::all).toList();
        assertThat(steps.stream().map(QueryPlan.Step::operator))
                .contains(
                        "Union",
                        "NodeByLabelScan",
                        "Filter",
                        "Expand(All)",
                        "EagerAggregation",
                        "Apply",
                        "NodeByIdSeek",
                        "Distinct",
                        "Top",
                        "Limit",
                        "ProduceResults");
        assertThat(steps.stream().mapToLong(QueryPlan.Step::reads).sum()).isEqualTo(result.reads());
        // Điều kiện tuổi được lọc ngay trong lúc đọc, nên đọc 3.000 mà chỉ đưa ra 300.
        assertThat(steps.get(1).reads()).isEqualTo(PEOPLE);
        assertThat(steps.get(1).rows()).isEqualTo(PEOPLE / 10);
    }

    @Test
    @DisplayName("QRY-11: câu ghi chạy bằng PROFILE thì ghi thật")
    void profileWrites() {
        Result result = run(
                "PROFILE MATCH (n:người {id: 1}) MERGE (t:tỉnh {tên: 'Lào Cai'}) CREATE (n)-[:ở]->(t) SET n.tuổi = 5");
        assertThat(result.rows().getFirst()).startsWith(1L, 1L, 1L);
        assertThat(operators(result)).contains("Merge", "Create", "SetProperty");
        assertThat(run("MATCH (n:người {id: 1})-[:ở]->(t) RETURN count(t)").first())
                .containsExactly(2L);
    }

    @Test
    @DisplayName("QRY-12: câu chậm vì thiếu chỉ mục thì được khuyên, làm theo lời khuyên là câu nhanh lên")
    void advice() throws InterruptedException {
        String slow = "MATCH (n:người) WHERE n.tuổi = 7 RETURN n";
        QueryPlan plan = run("EXPLAIN " + slow).plan();
        assertThat(plan.advice())
                .singleElement()
                .satisfies(
                        advice -> assertThat(advice.text()).contains("'tuổi'").contains("RANGE"));
        lab.change(graph, plan.advice().getFirst().script());
        Result fast = run("PROFILE " + slow);
        assertThat(fast.rows()).hasSize(PEOPLE / 100);
        assertThat(fast.reads()).isEqualTo(PEOPLE / 100);
        assertThat(fast.plan().advice()).isEmpty();

        assertThat(run("EXPLAIN MATCH (n:người) WHERE n.tên CONTAINS 'uyễn' RETURN n")
                        .plan()
                        .advice())
                .singleElement()
                .satisfies(advice -> assertThat(advice.script()).contains(".search()"));
        assertThat(run("EXPLAIN MATCH (n) WHERE n.tên = 'x' RETURN n").plan().advice())
                .singleElement()
                .satisfies(advice -> assertThat(advice.text()).contains("Chưa nói rõ loại"));
        assertThat(run("EXPLAIN MATCH (a:tỉnh), (b:tỉnh) RETURN a, b").plan().advice())
                .singleElement()
                .satisfies(advice -> assertThat(advice.text()).contains("không nối với nhau"));
        assertThat(run("EXPLAIN MATCH (a:người {id: 1})-[:quen*]->(b) RETURN b")
                        .plan()
                        .advice())
                .singleElement()
                .satisfies(advice -> assertThat(advice.text()).contains("số bước tối đa"));
        assertThat(run("EXPLAIN MATCH (a:người {id: 1})-[:quen]->(b) RETURN b")
                        .plan()
                        .advice())
                .isEmpty();
    }
}

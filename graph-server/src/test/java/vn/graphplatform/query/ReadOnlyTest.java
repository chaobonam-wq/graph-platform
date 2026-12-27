package vn.graphplatform.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.runtime.ExecutionEngine;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.query.application.QueryService;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/** Chạy câu mà mình không tin người viết: AI, hoặc trợ lý bên ngoài. */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class ReadOnlyTest {
    private static final List<String> CYPHER_WRITES = List.of(
            "CREATE (:person {id: 99, name: 'x'})",
            "cReAtE (:person {id: 99, name: 'x'})",
            "MATCH (n:person) SET n.age = 1",
            "MATCH (n:person) SET n += {age: 1} RETURN n",
            "MATCH (n:person) REMOVE n.age",
            "MATCH (n) DETACH DELETE n",
            "MATCH (n:person) WITH n LIMIT 1 DETACH DELETE n",
            "MERGE (n:person {id: 1}) ON MATCH SET n.age = 1 RETURN n",
            "MATCH (n) RETURN count(n) AS c UNION CREATE (m:person {id: 98}) RETURN 1 AS c",
            "MATCH (n:person) CALL { WITH n SET n.age = 1 RETURN 1 AS x } RETURN n",
            "MATCH (n:person) CALL (n) { CALL (n) { SET n.age = 1 } RETURN 1 AS x } RETURN n",
            "// chỉ đọc thôi\nMATCH (n:person) /* RETURN n */ SET n.age = 1",
            "UNWIND [1, 2] AS i CREATE (:person {id: 90 + i})");
    private static final List<String> GREMLIN_WRITES = List.of(
            "g.addV('person').property(T.id, 99)",
            "g.V().drop()",
            "g.V().hasLabel('person').property('age', 1)",
            "g.V().sideEffect(__.drop())",
            "g.V().sideEffect(drop()).count()",
            "g.V().count(); g.V().drop()",
            "g.V().count()\ng.addV('person').property(T.id, 97).next()",
            "g.V(1).addE('knows').to(V(2))",
            "g.V(1).as('a').V(6).addE('knows').from('a')",
            "g.mergeV([(T.id): 95, (T.label): 'person'])",
            "g.mergeE([(T.label): 'knows', (Direction.from): 1, (Direction.to): 6])",
            "g.V().coalesce(__.has('age', 200), __.addV('person').property(T.id, 96))",
            "g.V().repeat(__.out().property('age', 1)).times(1)",
            "g.withoutStrategies(ReadOnlyStrategy).V().drop()",
            "g.V().map(__.properties().drop())",
            "g.io('ra.json').write().iterate()",
            "g.tx().rollback()",
            "g.V().drop().iterate()");

    @Autowired
    Lab lab;

    @Autowired
    QueryService queries;

    private Graph graph;
    private String before;

    @BeforeAll
    void start() {
        graph = lab.modern();
        before = content();
    }

    private String content() {
        return lab.data.read(
                graph,
                view -> view.vertices(Search.all()).toList() + "\n"
                        + view.edges(Search.all()).toList());
    }

    private static Stream<Query> writes() {
        return Stream.concat(
                CYPHER_WRITES.stream().map(text -> new Query(Language.CYPHER, text, null)),
                GREMLIN_WRITES.stream().map(text -> new Query(Language.GREMLIN, text, null)));
    }

    @ParameterizedTest(name = "AI-2: câu ghi bị từ chối trước khi chạy: {0}")
    @MethodSource("writes")
    void refusesWrites(Query query) {
        assertThatThrownBy(() -> queries.verify(graph, query)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> queries.read(graph, query)).isInstanceOf(DomainException.class);
        assertThat(content()).isEqualTo(before);
    }

    @ParameterizedTest(name = "AI-2: lọt qua chỗ kiểm tra thì giao dịch chỉ đọc vẫn chặn: {0}")
    @MethodSource("writes")
    void refusesInsideTheTransaction(Query query) {
        assertThatThrownBy(() -> lab.readOnly(graph, query)).isInstanceOf(DomainException.class);
        assertThat(content()).isEqualTo(before);
    }

    @Test
    @DisplayName("AI-2: câu đọc vẫn chạy, kể cả khi tên loại hay chữ cần tìm trùng với tên lệnh ghi")
    void allowsReads() {
        for (Query query : List.of(
                new Query(
                        Language.CYPHER,
                        "MATCH (n:person)-[:knows]->(m) WHERE n.name = 'CREATE' OR "
                                + "n.age > 20 RETURN m.name AS `delete`",
                        null),
                new Query(
                        Language.CYPHER,
                        "MATCH (n:person) CALL (n) { MATCH (n)-->(m) RETURN count(m) AS c } RETURN n.name, c",
                        null),
                new Query(Language.GREMLIN, "g.V().has('name', 'drop').count()", null),
                new Query(
                        Language.GREMLIN,
                        "g.V().hasLabel('person').as('property').out('created').select('property').values('name').dedup()",
                        null),
                new Query(Language.GREMLIN, "g.V().properties('name').value()", null))) {
            assertThatCode(() -> queries.verify(graph, query)).doesNotThrowAnyException();
            assertThatCode(() -> queries.read(graph, query)).doesNotThrowAnyException();
        }
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '~',
            value = {
                "MATCH (s:software)-[:created]->(p:person) RETURN p | MATCH "
                        + "(s:software)<-[:created]-(p:person) RETURN p",
                "MATCH (s:software)-->(x) MATCH (s)-[r:created {weight: 0.4}]->(x) RETURN x | MATCH "
                        + "(s:software)-->(x) MATCH (s)<-[r:created {weight: 0.4}]-(x) RETURN x",
                "MATCH (p:person) WHERE NOT (p)<-[:created]-() RETURN p | MATCH (p:person) WHERE NOT "
                        + "(p)-[:created]->() RETURN p",
                "MATCH (a:software)-[:created]->(p:person)<-[:created]-(b:software) RETURN a, b | MATCH "
                        + "(a:software)<-[:created]-(p:person)-[:created]->(b:software) RETURN a, b",
                "MATCH (p:person)-[:created]->(s:software) RETURN p | MATCH "
                        + "(p:person)-[:created]->(s:software) RETURN p"
            })
    @DisplayName("AI viết ngược mũi tên thì máy chủ tự xoay lại, vì chiều của cạnh đã ghi rõ trong schema")
    void turnsArrows(String text, String expected) {
        assertThat(queries.verify(graph, new Query(Language.CYPHER, text, null)).text())
                .isEqualTo(expected);
        assertThatCode(() -> queries.read(graph, new Query(Language.CYPHER, text, null)))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '~',
            value = {
                "MATCH (a:người {tên: 'An'})-[r:gọi]->(b:người) RETURN b.tên "
                        + "| MATCH (a:người {tên: "
                        + "'An'})<-[:`của`]-(:`số_máy`)-[r:gọi]->(:`số_máy`)-[:`của`]->(b:người) "
                        + "RETURN b.tên | Bình",
                "MATCH (a:số_máy)-[:gọi]->(b:người) RETURN a.số | MATCH "
                        + "(a:số_máy)-[:gọi]->(:`số_máy`)-[:`của`]->(b:người) RETURN a.số | 091",
                "MATCH (b:người)<-[:gọi]-(a) RETURN a.số | MATCH "
                        + "(b:người)<-[:`của`]-(:`số_máy`)<-[:gọi]-(a) RETURN a.số | 091"
            })
    @DisplayName("AI viết người gọi người, trong khi số máy mới gọi số máy và mỗi số có một chủ, thì máy chủ "
            + "thêm đoạn đường còn thiếu")
    void addsTheMissingSteps(String text, String expected, String answer) {
        Graph calls = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('số').asText().create();
                schema.vertexLabel('người').useCustomizeStringId().properties('tên').create();
                schema.vertexLabel('số_máy').useCustomizeStringId().properties('số').create();
                schema.edgeLabel('của').link('số_máy', 'người').create();
                schema.edgeLabel('gọi').link('số_máy', 'số_máy').create();
                """);
        Query asked = new Query(Language.CYPHER, text, null);
        // Chưa có dữ liệu thì chưa biết mỗi số có mấy chủ.
        assertThatThrownBy(() -> queries.verify(calls, asked)).hasMessageContaining("đi từ 'số_máy' tới 'số_máy'");
        lab.data.write(calls, editor -> {
            editor.addVertex("người", "a", Map.of("tên", "An"));
            editor.addVertex("người", "b", Map.of("tên", "Bình"));
            editor.addVertex("số_máy", "1", Map.of("số", "091"));
            editor.addVertex("số_máy", "2", Map.of("số", "092"));
            editor.addEdge("của", "1", "a", Map.of());
            editor.addEdge("của", "2", "b", Map.of());
            editor.addEdge("gọi", "1", "2", Map.of());
            return null;
        });
        Query repaired = queries.verify(calls, asked);
        assertThat(repaired.text()).isEqualTo(expected);
        assertThat(lab.run(calls, repaired, 10).first()).containsExactly(answer);
        // Số 091 có hai chủ thì không đoán nữa.
        lab.data.write(calls, editor -> editor.addEdge("của", "1", "b", Map.of()));
        assertThatThrownBy(() -> queries.verify(calls, asked)).hasMessageContaining("đi từ 'số_máy' tới 'số_máy'");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '~',
            value = {
                "MATCH (a:person)-[:knows]->(s:software) RETURN s | đi từ 'person' tới 'person'",
                "MATCH (p:person) CALL (p) { MATCH (p)-[:knows]->(s:software) RETURN "
                        + "s } RETURN s | đi từ 'person' tới 'person'",
                "MATCH (p:person)-[:knows]->(q) RETURN p.weight | nằm ở cạnh",
                "MATCH (p:person)-[r:knows]->(q) WHERE r.age > 3 RETURN q | nằm ở đỉnh 'person'",
                "MATCH (p:person) WHERE search(p.age, '30') RETURN p | 'age' không phải là chữ",
                "MATCH (p:person) RETURN p ORDER BY p.weight | 'person' không có thuộc tính 'weight'"
            })
    @DisplayName("Câu đúng luật Cypher nhưng chắc chắn không ra gì, như hỏi thuộc "
            + "tính của loại khác, thì báo để AI viết lại")
    void findsHopelessQueries(String text, String message) {
        Query query = new Query(Language.CYPHER, text, null);
        assertThatThrownBy(() -> queries.verify(graph, query)).hasMessageContaining(message);
        // Người tự viết câu như vậy thì vẫn chạy được như mọi Cypher khác.
        assertThatCode(() -> queries.run(graph, query)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "MATCH (s:software)<-[:created]-(p:person) RETURN p", "MATCH (s:software)-[:created]-(p) RETURN p",
                        "MATCH (a)-[:created]->(b) RETURN a.name, b.lang",
                "MATCH (a:person|software)-[:created]->(b) RETURN a.lang",
                        "MATCH (a:person)-[r:knows|created]->(b) RETURN r.weight, b.lang",
                        "MATCH (a:person)-[:knows*1..2]->(b) RETURN b",
                "MATCH (p:person) WITH p.name AS p RETURN p", "MATCH (p:person) RETURN p.id, id(p)"
            })
    @DisplayName("Câu còn có thể ra kết quả thì không bị báo nhầm")
    void allowsHopefulQueries(String text) {
        assertThatCode(() -> queries.verify(graph, new Query(Language.CYPHER, text, null)))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '~',
            value = {
                "g.V().hasLabel('software').out('created') | phải dùng in('created')",
                "g.V().hasLabel('person').inE('created').outV() | phải dùng outE('created')",
                "g.V().hasLabel('person').in('knows').has('weight', 1.0) | đỉnh 'person' không có thuộc tính 'weight'",
                "g.V().hasLabel('person').outE('created').has('name', 'a') | cạnh 'created' không có thuộc tính 'name'",
                "g.V().hasLabel('person').outE('created').out('knows') | Hãy thêm inV() hoặc outV()",
                "g.V().hasLabel('person').inV() | inV() chỉ dùng được ngay sau cạnh",
                "g.V().hasLabel('person').out('created').hasLabel('person') | đang là đỉnh 'software'",
                "g.V().hasLabel('person').where(__.in('created').has('name', 'a')) | phải dùng out('created')",
                "g.V().hasLabel('person').order().by('weight') | không có thuộc tính 'weight'",
                "g.V().hasLabel('person').outE('created').where(__.inV().has('name', "
                        + "'a')).by('name') | Gremlin viết sai",
                "g.V().hasLabel('people') | 'people'",
                "g.V().out('make') | 'make'",
                "g.V().values('ten') | 'ten'"
            })
    @DisplayName("Câu Gremlin của AI cũng được soát theo schema trước khi chạy")
    void findsHopelessGremlin(String text, String message) {
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.GREMLIN, text, null)))
                .hasMessageContaining(message);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "g.V().hasLabel('software').in('created').values('name')",
                "g.V().both('created').has('lang')",
                "g.V().hasLabel('person').outE('created').inV().values('lang')",
                "g.V().hasLabel('person').outE('knows').otherV().has('age', gt(20))",
                "g.V().hasLabel('person').union(out('knows'), out('created')).values('name')",
                "g.V().hasLabel('person').or(__.in('created'), out('created'))",
                "g.V().hasLabel('person').repeat(out('knows')).times(2).values('name')",
                "g.V().hasLabel('person').as('a').out('created').as('b').select('a', 'b').by('name').by('lang')",
                "g.V().groupCount().by(label)",
                "g.E().hasLabel('created').order().by('weight', desc).limit(3)",
                "g.V().hasLabel('person').group().by('age').by('name')",
                "g.V().hasLabel('person').project('n', 'c').by('name').by(out('created').count())",
                "g.V().hasLabel('person').next()",
                "g.V().hasLabel('person').count().next()"
            })
    @DisplayName("Câu Gremlin còn có thể ra kết quả thì không bị báo nhầm")
    void allowsHopefulGremlin(String text) {
        assertThatCode(() -> queries.verify(graph, new Query(Language.GREMLIN, text, null)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Xem câu mà không chạy: câu viết sai hoặc nói tới loại chưa khai báo thì báo lỗi")
    void verifiesWithoutRunning() {
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.CYPHER, "MATCH (n:people) RETURN n", null)))
                .hasMessageContaining("people");
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.CYPHER, "MATCH (n:person) RETURN m", null)))
                .hasMessageContaining("'m'");
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.CYPHER, "MATCH (n RETURN n", null)))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.GREMLIN, "g.V(.count()", null)))
                .hasMessageContaining("Gremlin");
        assertThatThrownBy(() -> queries.verify(graph, new Query(Language.GREMLIN, "x", null)))
                .isInstanceOf(DomainException.class);
        assertThat(ExecutionEngine.READ_ONLY).isNotBlank();
    }
}

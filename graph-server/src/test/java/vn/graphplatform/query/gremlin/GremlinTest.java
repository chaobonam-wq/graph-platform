package vn.graphplatform.query.gremlin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinAntlrToJava;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinQueryParser;
import org.apache.tinkerpop.gremlin.process.traversal.Traversal;
import org.apache.tinkerpop.gremlin.structure.Direction;
import org.apache.tinkerpop.gremlin.structure.Edge;
import org.apache.tinkerpop.gremlin.structure.Property;
import org.apache.tinkerpop.gremlin.structure.T;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.tinkergraph.structure.TinkerFactory;
import org.apache.tinkerpop.gremlin.tinkergraph.structure.TinkerGraph;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.model.QueryPlan;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/** Phần lớn kiểm thử ở đây chạy cùng một câu trên TinkerGraph, bản mẫu của TinkerPop, rồi đòi hai bên giống nhau. */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class GremlinTest {
    @Autowired
    Lab lab;

    private Graph shared;

    private Graph shared() {
        if (shared == null) {
            shared = lab.modern();
        }
        return shared;
    }

    static List<String> readings() {
        return """
                g.V()
                g.E()
                g.V(1)
                g.V(1, 4, 99)
                g.V().count()
                g.E().count()
                g.V().hasLabel('person').count()
                g.V().hasLabel('person', 'software').count()
                g.E().hasLabel('created').count()
                g.V().hasLabel('person').hasLabel('software').count()
                g.V().count().is(gt(3))
                g.V().hasLabel('software').values('name')
                g.V().has('name', 'marko')
                g.V().has('person', 'name', 'marko').out('knows').values('name')
                g.V().has('age')
                g.V().hasNot('age').values('name')
                g.V().has('age', gt(29)).values('name')
                g.V().has('age', between(27, 32)).values('name')
                g.V().has('age', inside(27, 35)).values('name')
                g.V().has('age', outside(28, 33)).values('name')
                g.V().has('age', within(27, 35, 99)).values('name')
                g.V().has('age', without(27, 35)).values('name')
                g.V().has('age', neq(29)).values('name')
                g.V().has('age', lt(30).or(gt(34))).values('name')
                g.V().has('age', gt(27).and(lt(35))).values('name')
                g.V().has('age', 29.0)
                g.V().has('age', gt(28.5)).values('name')
                g.V().has('age', 'marko')
                g.V().has('name', gt('m')).values('name')
                g.V().has('name', startingWith('m')).values('name')
                g.V().has('name', containing('o')).values('name')
                g.V().has('name', regex('^[mj]')).values('name')
                g.V().has('name', notEndingWith('s')).values('name')
                g.V().hasId(1, 3).values('name')
                g.V(1, 2, 3).hasId(2)
                g.V().hasId(gt(4)).values('name')
                g.V().hasId(within([]))
                g.V().hasLabel(neq('person')).values('name')
                g.V().has(T.label, within('software')).values('name')
                g.V(1).out()
                g.V(1).out().values('name')
                g.V(4).both().values('name')
                g.V(4).bothE()
                g.V(4).bothE('created', 'knows').otherV().values('name')
                g.V(3).in('created').values('name')
                g.V(1).outE('created').inV().values('name')
                g.V(1).outE().has('weight', gte(0.5)).inV().values('name')
                g.E().has('weight', 0.4)
                g.E().has('weight', lt(0.5)).outV().values('name')
                g.E().bothV().dedup().values('name')
                g.V(1).out().out().values('name')
                g.V(1).out().out().path()
                g.V(1).outE().inV().path().by('name').by('weight')
                g.V().out().simplePath().path().by('name')
                g.V(1).both().both().cyclicPath().count()
                g.V(1).repeat(out()).times(2).values('name')
                g.V(1).repeat(out()).emit().values('name')
                g.V(1).emit().repeat(both().simplePath()).times(3).path().by('name')
                g.V().repeat(out()).until(outE().count().is(0)).values('name')
                g.V(1).repeat(out()).until(has('name', 'ripple')).path().by('name')
                g.V().group().by(label).by('name')
                g.V().group().by('age')
                g.V().groupCount().by(label)
                g.V().groupCount().by(outE().count())
                g.V().hasLabel('person').group().by('name').by(out('created').count())
                g.V().out().groupCount().by('name').order(local).by(values, desc)
                g.V().hasLabel('person').order().by('age', desc).values('name')
                g.V().order().by('name').values('name')
                g.V().order().by(outE().count(), desc).by('name').values('name')
                g.V().order().by('name').range(1, 3).values('name')
                g.V().order().by('name').limit(2).values('name')
                g.V().order().by('name').tail(2).values('name')
                g.V().order().by('name').skip(4).values('name')
                g.V().both().dedup().values('name')
                g.V().both().values('lang').dedup()
                g.V().out('created').values('name').dedup().count()
                g.V().values('age').sum()
                g.V().values('age').mean()
                g.V().values('age').min()
                g.V().values('age').max()
                g.V().values('name').fold().count(local)
                g.V().order().by('name').values('name').fold()
                g.V().order().by('name').values('name').fold().unfold().limit(2)
                g.V().values('age').fold(0, sum)
                g.V(1).properties()
                g.V(1).properties('name')
                g.V(1).properties().key()
                g.V(1).properties().hasKey('age').value()
                g.V(1).properties().hasValue(29).key()
                g.V(1).valueMap()
                g.V(1).valueMap('name')
                g.V(1).valueMap().with(WithOptions.tokens)
                g.V().valueMap().by(unfold())
                g.V(1).elementMap()
                g.V(1).elementMap('name')
                g.V(1).outE('created').elementMap()
                g.V(1).propertyMap()
                g.V(1).propertyMap(null)
                g.V(1).valueMap('name', null)
                g.V(1).elementMap(null)
                g.V().values(null)
                g.V().hasNot(null).values('name')
                g.E().hasNot(null).count()
                g.E().valueMap()
                g.V().id()
                g.V().label()
                g.E().label().dedup()
                g.V().hasLabel('person').project('ten', 'so').by('name').by(out().count())
                g.V().as('a').out('created').as('b').select('a', 'b').by('name')
                g.V().as('a').out('created').in('created').as('b').where('a', neq('b')).select('a', 'b').by('name')
                g.V().as('a').out('created').in('created').as('b').where('a', gt('b')).by('age').select('a', 'b').by('name')
                g.V().match(__.as('a').out('created').as('b'), __.as('b').has('name', 'lop'), __.as('b').in('created').as('c'), __.as('c').has('age', 29)).select('a', 'c').by('name')
                g.V().where(out('created')).values('name')
                g.V().where(__.not(out('created'))).values('name')
                g.V().not(hasLabel('person')).values('name')
                g.V().or(has('age', gt(33)), has('lang', 'java')).values('name')
                g.V().and(has('age', gt(28)), out('created')).values('name')
                g.V().filter(outE().count().is(gte(2))).values('name')
                g.V(1).union(out('knows'), out('created')).values('name')
                g.union(V().hasLabel('person').count(), V().hasLabel('software').count())
                g.V().coalesce(values('age'), values('lang'))
                g.V().choose(hasLabel('person'), values('name'), constant('x'))
                g.V().hasLabel('person').choose(values('age')).option(27, values('name')).option(32, constant('josh!')).option(none, constant('?'))
                g.V().optional(out('knows')).values('name')
                g.V().local(outE().limit(1).count())
                g.V().hasLabel('person').local(out('created').values('name').order().fold())
                g.V().hasLabel('software').aggregate('x').in('created').out('created').where(without('x')).values('name')
                g.V().aggregate('x').by('name').cap('x').unfold().order()
                g.V(1).as('a').V().hasLabel('software').as('b').select('a', 'b').by('name')
                g.V().hasLabel('person').values('age').math('_ * 2')
                g.V().as('a').out('knows').as('b').math('b - a').by('age')
                g.withSack(1.0d).V(1).outE().sack(mult).by('weight').inV().sack()
                g.withSideEffect('n', 5).V(1).select('n')
                g.inject(1, 2, 3).sum()
                g.inject([1, 2, 3]).unfold().map(__.is(2))
                g.inject('a', 'b').concat('!')
                g.V().hasLabel('person').values('name').toUpper()
                g.V(1).values('name').length()
                g.inject('a-b-c').split('-')
                g.V().values('name').order().index().unfold()
                g.V(1).out().out().tree().by('name')
                g.V().hasLabel('person').values('age').asString()
                g.V().hasLabel('person').has('name', within('josh', 'peter')).out('created').has('lang', 'java').values('name')
                g.V().hasLabel('person').barrier().has('age', gt(30)).values('name')
                g.V().as('p').has('name', 'josh').as('q').out().select('p', 'q').by('name')
                g.V(1).out('knows').toList()
                g.V().hasLabel('software').hasNext()
                g.V().order().by('name').next()
                g.V().order().by('name').values('name').next(2)
                g.V(1).out('knows').iterate()
                g.V(99).tryNext()
                g.V().hasLabel('person').out('created').group().by('name').by(__.in('created').values('age').mean())
                """.lines().toList();
    }

    @ParameterizedTest
    @MethodSource("readings")
    @DisplayName("Câu đọc cho kết quả giống TinkerGraph")
    void reads(String text) {
        List<String> ours = new ArrayList<>(lab.run(shared(), Language.GREMLIN, text).first().stream()
                .map(GremlinTest::shown)
                .toList());
        List<String> theirs = new ArrayList<>(reference(TinkerFactory.createModern(), text));
        if (!text.contains("order()")) {
            ours.sort(null);
            theirs.sort(null);
        }
        assertThat(ours).isEqualTo(theirs);
    }

    static List<String> writings() {
        return List.of(
                "g.addV('person').property(T.id, 7).property('name', 'an').property('age', 20)",
                "g.addV('person').property(T.id, 7).property('name', "
                        + "'an').as('a').V(1).addE('knows').to('a').property('weight', 0.7)",
                "g.V(1).as('a').V(6).addE('knows').from('a')",
                "g.V(1).property('age', 30)",
                "g.V().hasLabel('person').property('lang', 'vi')",
                "g.V().has('age', gt(20)).property('age', 90)",
                "g.V(1).properties('age').drop()",
                "g.V(1).property('age', null)",
                "g.E().hasLabel('knows').property('weight', 2.0)",
                "g.E().has('weight', 0.4).properties('weight').drop()",
                "g.V(1).drop()",
                "g.V().drop()",
                "g.E().drop()",
                "g.V(1).outE('knows').drop()",
                "g.V().out().drop()",
                "g.V().has('name', 'nobody').fold().coalesce(unfold(), addV('person').property(T.id, "
                        + "8).property('name', 'nobody'))",
                "g.V().has('name', 'marko').fold().coalesce(unfold(), addV('person').property(T.id, "
                        + "8).property('name', 'marko'))",
                "g.mergeV([(T.id): 1, (T.label): 'person']).option(onMatch, [age: 50])",
                "g.mergeV([(T.id): 9, (T.label): 'person']).option(onCreate, [name: 'moi']).option(onMatch, [age: 50])",
                "g.mergeV([(T.label): 'person', name: 'josh']).option(onMatch, [age: 50])",
                "g.mergeE([(T.label): 'knows', (Direction.from): 1, (Direction.to): "
                        + "6]).option(onCreate, [weight: 0.1])",
                "g.mergeE([(T.label): 'knows', (Direction.from): 1, (Direction.to): 2]).option(onMatch, [weight: 0.1])",
                "g.V().hasLabel('person').sideEffect(outE('knows').drop()).values('name')",
                "g.addV('person').property(T.id, 7).iterate(); g.V(7).property('name', "
                        + "'x').iterate(); g.V(7).values('name')",
                "g.V(1).property('age', 1); g.V(2).property('age', 2)",
                "g.addV('person').property(T.id, 7); g.V().count()",
                "g.addV('person').property(T.id, 7); g.V(1).drop(); g.V().hasLabel('person').count()");
    }

    @ParameterizedTest
    @MethodSource("writings")
    @DisplayName("Câu ghi để lại đồ thị giống TinkerGraph")
    void writes(String text) {
        Graph graph = lab.modern();
        List<String> ours = lab.run(graph, Language.GREMLIN, text).first().stream()
                .map(GremlinTest::shown)
                .sorted()
                .toList();
        TinkerGraph tinker = TinkerFactory.createModern();
        List<String> theirs = List.of();
        for (String one : text.split(";")) {
            theirs = reference(tinker, one);
        }
        if (!text.contains("drop()")) {
            assertThat(ours).isEqualTo(theirs.stream().sorted().toList());
        }

        for (String all : List.of("g.V().elementMap()", "g.E().elementMap()")) {
            assertThat(lab.run(graph, Language.GREMLIN, all).first().stream()
                            .map(GremlinTest::shown)
                            .sorted()
                            .toList())
                    .isEqualTo(reference(tinker, all).stream().sorted().toList());
        }
    }

    private static List<String> reference(TinkerGraph graph, String text) {
        Object result = GremlinQueryParser.parse(text, new GremlinAntlrToJava(graph.traversal()));
        List<Object> rows = new ArrayList<>();
        switch (result) {
            case Traversal<?, ?> traversal -> traversal.forEachRemaining(rows::add);
            case Collection<?> items -> rows.addAll(items);
            case java.util.Optional<?> item -> item.ifPresent(rows::add);
            default -> rows.add(result);
        }
        return rows.stream().map(GremlinTest::shown).toList();
    }

    /** Chữ mô tả một kết quả, giống nhau cho cả hai bên. ID của cạnh bị bỏ đi vì hai bên đặt khác nhau. */
    private static String shown(Object value) {
        return switch (value) {
            case null -> "null";
            case Vertex vertex -> "v" + vertex.id();
            case Edge edge ->
                edge.outVertex().id() + "-" + edge.label() + "-"
                        + edge.inVertex().id();
            case vn.graphplatform.graphdata.model.Vertex vertex -> "v" + vertex.id();
            case vn.graphplatform.graphdata.model.Edge edge -> edge.source() + "-" + edge.label() + "-" + edge.target();
            case Property<?> property -> shown(Map.of("key", property.key(), "value", property.value()));
            case org.apache.tinkerpop.gremlin.process.traversal.Path path -> "path" + shown(path.objects());
            case Path path -> "path" + shown(path.steps());
            case Map.Entry<?, ?> entry -> shown(Map.of(entry.getKey(), entry.getValue()));
            case Map<?, ?> map -> {
                boolean edge = map.containsKey(Direction.IN) || map.containsKey("IN");
                Map<String, String> sorted = new TreeMap<>();
                new LinkedHashMap<Object, Object>(map).forEach((key, item) -> {
                    String name = key instanceof T token
                            ? token.name()
                            : key instanceof Vertex vertex ? vertex.id().toString() : String.valueOf(key);
                    if (!edge || !name.equals("id")) {
                        sorted.put(name, shown(item));
                    }
                });
                yield sorted.toString();
            }
            case Collection<?> items -> {
                List<String> all = new ArrayList<>();
                for (Object item : items) {
                    all.add(shown(item));
                }
                yield all.toString();
            }
            default -> value.toString();
        };
    }

    @Test
    @DisplayName("QRY-3: không đọc được file, không gọi được mã Java, và không tắt được phần kiểm tra")
    void safe() {
        for (String text : List.of(
                "g.io('/etc/passwd').read()",
                "g.io('x.json').write().iterate()",
                "g.withoutStrategies(SearchStrategy).io('x.json').read()",
                "System.exit(0)",
                "g.V().map{it.get()}",
                "java.lang.Runtime.getRuntime().exec('x')",
                "g.withComputer().V().count()",
                "g.tx().commit()",
                "g.withStrategies(new SearchStrategy()).V()")) {
            assertThatThrownBy(() -> lab.run(shared(), Language.GREMLIN, text))
                    .as(text)
                    .isInstanceOf(DomainException.class);
        }
    }

    @Test
    @DisplayName("QRY-5: điều kiện có chỉ mục thì chỉ đọc những đỉnh khớp, đếm theo loại thì không đọc đỉnh nào")
    void indexed() {
        Graph graph = lab.modern();
        lab.data.write(graph, editor -> {
            for (int i = 0; i < 500; i++) {
                editor.addVertex("person", 100 + i, Map.of("name", "n" + i, "age", 1000 + i));
            }
            return null;
        });
        Map<String, Integer> most = new LinkedHashMap<>();
        most.put("g.V().has('person', 'name', 'n7')", 1);
        most.put("g.V().hasLabel('person').has('name', 'n7').values('age')", 1);
        most.put("g.V().hasLabel('person').has('age', between(1010, 1015))", 5);
        most.put("g.V().hasLabel('person').has('name', within('n1', 'n2', 'n3'))", 3);
        most.put("g.V().hasId(105)", 1);
        most.put("g.V().hasLabel('person').limit(3)", 4);
        most.put("g.V().limit(3)", 4);
        most.put("g.V().count()", 0);
        most.put("g.V().hasLabel('person').count()", 0);
        most.forEach((text, reads) -> assertThat(
                        lab.run(graph, Language.GREMLIN, text).reads())
                .as(text)
                .isLessThanOrEqualTo(reads));
        // Không có chỉ mục thì phải đọc cả loại, và những đỉnh không khớp cũng phải được tính.
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().hasLabel('person').has('lang', 'x')")
                        .reads())
                .isGreaterThanOrEqualTo(504);
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().has('name', startingWith('zzz'))")
                        .reads())
                .isGreaterThanOrEqualTo(506);
    }

    @Test
    @DisplayName("call('search', …) tìm theo từ bằng chỉ mục SEARCH, không cần gõ dấu, rồi đi tiếp như mọi bước khác")
    void searches() {
        Graph graph = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.vertexLabel('người').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                schema.indexLabel('tìm_tên').onV('người').by('tên').search().create();
                """);
        lab.data.write(graph, editor -> {
            for (String name : List.of("Nguyễn Văn An", "Nguyễn Thị Bình", "Trần An")) {
                editor.addVertex("người", null, Map.of("tên", name));
            }
            return editor.addEdge("quen", "1:Trần An", "1:Nguyễn Thị Bình", Map.of());
        });
        String search = "g.call('search', ['label': 'người', 'key': 'tên', 'text': '%s'])";
        assertThat(lab.run(graph, Language.GREMLIN, search.formatted("nguyen an") + ".values('tên')")
                        .first())
                .containsExactly("Nguyễn Văn An");
        assertThat(lab.run(graph, Language.GREMLIN, search.formatted("tran") + ".out('quen').values('tên')")
                        .first())
                .containsExactly("Nguyễn Thị Bình");
        assertThatThrownBy(() -> lab.run(graph, Language.GREMLIN, "g.call('search')"))
                .hasMessageContaining("cần 'key'");
        assertThatThrownBy(() -> lab.run(graph, Language.GREMLIN, "g.call('khác')"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName(
            "QRY-11: profile() cho biết từng bước đưa ra bao nhiêu và mất bao lâu, cùng dạng với PROFILE của Cypher")
    void profile() {
        Lab.Result result = lab.run(
                lab.modern(),
                Language.GREMLIN,
                "g.V().hasLabel('person').repeat(out('knows')).times(1).order().by('name').values('name').profile()");
        assertThat(result.rows()).isEmpty();
        assertThat(result.plan().measured()).isTrue();
        List<QueryPlan.Step> steps = result.plan().steps();
        assertThat(steps)
                .extracting(QueryPlan.Step::name)
                .startsWith("Tìm đỉnh hoặc cạnh để bắt đầu")
                .contains("Sắp xếp", "Lấy thuộc tính");
        assertThat(steps.getFirst().rows()).isEqualTo(4);
        assertThat(steps.getLast().rows()).isEqualTo(2);
        assertThat(steps).allSatisfy(step -> assertThat(step.micros()).isNotNegative());
    }

    @Test
    @DisplayName("Tham số trong câu Gremlin")
    void parameters() {
        Query query = new Query(
                Language.GREMLIN, "g.V().has('person', 'age', P.gt(tuoi)).values('name')", Map.of("tuoi", 31));
        assertThat(lab.run(shared(), query, 10).first()).containsExactlyInAnyOrder("josh", "peter");
        assertThatThrownBy(() -> lab.run(shared(), Language.GREMLIN, "g.V(x)"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("x");
    }

    @Test
    @DisplayName("QRY-7: câu sai thì báo lỗi đọc hiểu được, có vị trí")
    void wrong() {
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("g.V().hass('name', 'x')", "Câu Gremlin sai ở dòng 1, ký tự 7: không hiểu chỗ 'hass'");
        wrong.put("g.V()\n  .out(", "Câu Gremlin sai ở dòng 2, ký tự 8: câu viết chưa xong ở đây");
        wrong.put("g", "Câu mới chỉ có g");
        wrong.put("g.V().has('namee', 'x')", "Chưa khai báo thuộc tính 'namee'");
        wrong.put("g.V().values('namee')", "Chưa khai báo thuộc tính 'namee'");
        wrong.put("g.V().hasLabel('nguoi')", "Chưa khai báo loại đỉnh hay loại cạnh 'nguoi'");
        wrong.put("g.V().out('biet')", "Chưa khai báo loại cạnh 'biet'");
        wrong.put("g.addV()", "Chưa khai báo loại đỉnh 'vertex'");
        wrong.put("g.addV('person').property(T.id, 1)", "Đã có đỉnh '1'");
        wrong.put("g.addV('person').property(T.id, 50).property('age', 'x')", "age");
        wrong.put("g.V().values('name').sum()", "Câu Gremlin không chạy được");
        wrong.put("g.V(99).next()", "không có kết quả nào");
        wrong.put("g.V().element()", "có bước cần Property nhưng nhận được Vertex");
        wrong.put("g.V().fold().choose(T.id)", "support of ArrayList does not");
        wrong.put("g.V().fold().match()", "có bước thiếu tham số");
        wrong.put("g.V().fail('thiếu dữ liệu')", "tự dừng: thiếu dữ liệu");
        wrong.put("g.V().pageRank()", "không chạy được các bước tính trên cả đồ thị");
        wrong.put("g.V(1).outE().subgraph('x').cap('x')", "Không dùng được subgraph()");
        wrong.put("g.V(1).addE('created').to(V(2))", "phải thuộc loại 'software'");
        wrong.forEach((text, message) -> assertThatThrownBy(() -> lab.run(shared(), Language.GREMLIN, text))
                .as(text)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(message));
        assertThat(lab.run(shared(), Language.GREMLIN, "g.V().count()").first()).containsExactly(6L);
    }

    @Test
    @DisplayName("Câu vừa quét vừa ghi thì không quét lại thứ nó vừa ghi, và ghi đủ dù kết quả bị cắt")
    void writeWhileReading() {
        Graph graph = lab.graph("""
                schema.propertyKey('số').asInt().create();
                schema.vertexLabel('nút').useAutomaticId().properties('số').nullableKeys('số').create();
                schema.edgeLabel('nối').link('nút', 'nút').create();
                schema.indexLabel('theo_số').onV('nút').by('số').range().create();
                """);
        lab.data.write(graph, editor -> {
            for (int i = 0; i < 50; i++) {
                editor.addVertex("nút", null, Map.of("số", i));
            }
            return null;
        });
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().addV('nút').property('số', 1000)", 5)
                        .rows())
                .hasSize(5);
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().count()").first()).containsExactly(100L);
        lab.run(
                graph,
                Language.GREMLIN,
                "g.V().hasLabel('nút').has('số', gte(0)).as('n').property('số', __.values('số').math('_ + "
                        + "5000').asNumber(GType.INT))");
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().values('số').max()").first())
                .containsExactly(6000);
        assertThat(lab.run(graph, Language.GREMLIN, "g.V().has('số', lt(5000)).count()")
                        .first())
                .containsExactly(0L);
        lab.run(graph, Language.GREMLIN, "g.V().as('n').addE('nối').to('n')");
        assertThat(lab.run(graph, Language.GREMLIN, "g.E().count()").first()).containsExactly(100L);
    }

    @Test
    @DisplayName("Ngày giờ, UUID, số thực và thuộc tính nhiều giá trị so sánh đúng kiểu")
    void types() {
        Graph graph = lab.graph("""
                schema.propertyKey('ngày').asDate().create();
                schema.propertyKey('mã').asUUID().create();
                schema.propertyKey('điểm').asFloat().create();
                schema.propertyKey('thẻ').asText().valueSet().create();
                schema.vertexLabel('việc').useCustomizeStringId().properties('ngày', 'mã', 'điểm', 'thẻ')
                      .nullableKeys('ngày', 'mã', 'điểm', 'thẻ').create();
                schema.edgeLabel('gốc').asBase().create();
                schema.edgeLabel('trước').withBase('gốc').link('việc', 'việc').create();
                schema.edgeLabel('sau').withBase('gốc').link('việc', 'việc').create();
                schema.indexLabel('theo_ngày').onV('việc').by('ngày').range().create();
                """);
        lab.run(graph, Language.GREMLIN, """
                g.addV('việc').property(T.id, 'a').property('ngày', '2026-01-02 03:04:05').property('điểm', 1.1)
                 .property('mã', '8a2e8f5e-3b0c-4f0e-9d59-0c1f0a3f2b11').property(set, 'thẻ', 'gấp').property(set, 'thẻ', 'khó');
                g.addV('việc').property(T.id, 'b').property('ngày', datetime('2026-03-04T00:00:00Z'));
                g.V('a').addE('trước').to(V('b'));
                g.V('b').addE('sau').to(V('a'))
                """);
        Map<String, List<Object>> expected = new LinkedHashMap<>();
        expected.put("g.V().has('ngày', '2026-01-02 03:04:05').id()", List.of("a"));
        expected.put("g.V().has('ngày', gt('2026-02-01')).id()", List.of("b"));
        expected.put("g.V().has('ngày', datetime('2026-03-04T07:00:00+07:00')).id()", List.of("b"));
        expected.put("g.V().has('mã', '8a2e8f5e-3b0c-4f0e-9d59-0c1f0a3f2b11').id()", List.of("a"));
        expected.put("g.V().has('điểm', 1.1).id()", List.of("a"));
        expected.put("g.V().has('thẻ', 'khó').id()", List.of("a"));
        expected.put("g.V().values('thẻ').order()", List.of("gấp", "khó"));
        expected.put("g.E().hasLabel('gốc').count()", List.of(2L));
        expected.put("g.V('a').outE('gốc').label()", List.of("trước"));
        expected.put("g.E().hasLabel('gốc').label().order()", List.of("sau", "trước"));
        expected.forEach((text, rows) -> assertThat(
                        lab.run(graph, Language.GREMLIN, text).first())
                .as(text)
                .isEqualTo(rows));

        lab.run(graph, Language.GREMLIN, "g.V('a').properties('thẻ').hasValue('gấp').drop()");
        assertThat(lab.run(graph, Language.GREMLIN, "g.V('a').values('thẻ')").first())
                .containsExactly("khó");
    }
}

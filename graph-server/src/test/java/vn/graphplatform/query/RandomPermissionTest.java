package vn.graphplatform.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/**
 * Người chỉ được xem vài loại, hỏi trên đồ thị đầy đủ, phải nhận đúng câu trả lời như khi hỏi trên một đồ thị khác chỉ
 * có những loại đó.
 */
@AppTest
class RandomPermissionTest {
    private static final List<String> VERTICES = List.of("a", "b", "c");
    /** Tên loại cạnh, hai đầu, và loại cha nếu có. */
    private static final List<String[]> EDGES = List.of(
            new String[] {"ab", "a", "b", null},
            new String[] {"bc", "b", "c", null},
            new String[] {"aa", "a", "a", "cha"},
            new String[] {"ac", "a", "c", "cha"},
            new String[] {"bb", "b", "b", null});

    private static final List<String> GREMLIN = """
            g.V().id()
            g.V().count()
            g.E().count()
            g.E().label()
            g.V().groupCount().by(label)
            g.E().groupCount().by(label)
            g.V().out().id()
            g.V().both().both().id()
            g.V().bothE().count()
            g.V().has('n', gt(3)).id()
            g.V().has('n', 5).out().values('n')
            g.V().hasLabel(neq('zz')).values('n')
            g.V().where(out()).id()
            g.V().not(both()).id()
            g.V().repeat(both().simplePath()).times(3).path().by(id)
            g.V().local(outE().count())
            g.V().order().by('n').by(id).limit(5).id()
            g.V().valueMap()
            g.E().valueMap()
            g.V(1, 2, 3, 4, 5, 6, 7, 8, 9).both().dedup().id()
            """.lines().toList();
    private static final List<String> CYPHER = """
            MATCH (n) RETURN id(n), labels(n)
            MATCH (n) RETURN count(*)
            MATCH ()-[r]->() RETURN type(r), count(*)
            MATCH (n)--(m) RETURN id(n), id(m)
            MATCH (n) WHERE n.n >= 4 RETURN id(n)
            MATCH (n) WHERE NOT (n)--() RETURN id(n)
            MATCH (n) OPTIONAL MATCH (n)-[r]->(m) RETURN id(n), type(r), id(m)
            MATCH p = (n)-[*2..3]-(m) RETURN length(p), id(n), id(m)
            MATCH (n) RETURN id(n), size([(n)--(m) | id(m)])
            MATCH (n), (m) WHERE id(n) = 1 AND id(m) = 2 MATCH p = shortestPath((n)-[*..5]-(m)) RETURN length(p)
            CALL db.labels() YIELD label RETURN label
            CALL db.relationshipTypes() YIELD relationshipType RETURN relationshipType
            CALL db.propertyKeys() YIELD propertyKey RETURN propertyKey
            MATCH (n) RETURN keys(n)
            """.lines().toList();

    @Autowired
    Lab lab;

    @Autowired
    People people;

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    @DisplayName("AUT-9: hỏi trên đồ thị đầy đủ với quyền hẹp giống hệt hỏi trên đồ thị chỉ có phần được xem")
    void sameAsPart(long seed) {
        Random random = new Random(seed);
        TreeSet<String> vertices =
                VERTICES.stream().filter(label -> random.nextInt(3) > 0).collect(Collectors.toCollection(TreeSet::new));
        if (vertices.isEmpty()) {
            vertices.add("a");
        }
        TreeSet<String> granted = EDGES.stream()
                .map(edge -> edge[0])
                .filter(label -> random.nextInt(3) > 0)
                .collect(Collectors.toCollection(TreeSet::new));
        if (seed % 2 == 0) {
            granted.add("cha");
        }
        List<String[]> edges = EDGES.stream()
                .filter(edge -> (granted.contains(edge[0]) || edge[3] != null && granted.contains(edge[3]))
                        && vertices.contains(edge[1])
                        && vertices.contains(edge[2]))
                .toList();

        Graph whole = lab.graph(schema(VERTICES, EDGES));
        Graph part = lab.graph(schema(vertices, edges));
        List<Object[]> elements = new ArrayList<>();
        for (int i = 1; i <= 24; i++) {
            elements.add(new Object[] {VERTICES.get(random.nextInt(3)), (long) i, random.nextInt(9)});
        }
        for (int i = 0; i < 40; i++) {
            String[] edge = EDGES.get(random.nextInt(EDGES.size()));
            List<Object[]> from = elements.stream()
                    .filter(e -> e.length == 3 && e[0].equals(edge[1]))
                    .toList();
            List<Object[]> to = elements.stream()
                    .filter(e -> e.length == 3 && e[0].equals(edge[2]))
                    .toList();
            if (from.isEmpty() || to.isEmpty()) {
                continue;
            }
            elements.add(new Object[] {
                edge[0],
                from.get(random.nextInt(from.size()))[1],
                to.get(random.nextInt(to.size()))[1],
                random.nextInt(9)
            });
        }
        List<String> seen = edges.stream().map(edge -> edge[0]).toList();
        lab.data.write(whole, editor -> fill(editor, elements));
        lab.data.write(
                part,
                editor -> fill(
                        editor,
                        elements.stream()
                                .filter(e ->
                                        e.length == 3 ? vertices.contains((String) e[0]) : seen.contains((String) e[0]))
                                .toList()));

        people.limit("hep", "DEFAULT", whole.name(), "x", json(vertices), json(granted));
        for (String text : GREMLIN) {
            compare(whole, part, Language.GREMLIN, text);
        }
        for (String text : CYPHER) {
            compare(whole, part, Language.CYPHER, text);
        }
        for (String label : VERTICES) {
            compare(whole, part, Language.GREMLIN, "g.V().hasLabel('" + label + "').id()");
            compare(whole, part, Language.CYPHER, "MATCH (n:" + label + ")--(m) RETURN id(n), id(m)");
        }
        for (String label : List.of("cha", "aa", "ab")) {
            compare(whole, part, Language.GREMLIN, "g.V().out('" + label + "').id()");
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6})
    @DisplayName("AUT-18: thuộc tính bị giấu thì câu trả lời giống hệt khi hỏi trên đồ thị không hề có thuộc "
            + "tính đó, tìm qua chỉ mục cũng vậy")
    void sameAsWithout(long seed) {
        Random random = new Random(seed);
        // Loại a, b và mọi loại cạnh có thêm thuộc tính bị giấu; loại c thì không.
        String secret = schema(VERTICES, EDGES)
                .replace("properties('n')", "properties('n', 'mật').nullableKeys('mật')")
                .replace("properties('w')", "properties('w', 'mật').nullableKeys('mật')")
                .replace(
                        "vertexLabel('c').useCustomizeNumberId().properties('n', 'mật').nullableKeys('mật')",
                        "vertexLabel('c').useCustomizeNumberId().properties('n')");
        Graph whole = lab.graph("schema.propertyKey('mật').asInt().create();" + secret
                + "schema.indexLabel('mật_a').onV('a').by('mật').range().create();"
                + "schema.indexLabel('mật_ab').onE('ab').by('n', 'mật').secondary().create();");
        Graph part = lab.graph(schema(VERTICES, EDGES));
        List<Object[]> elements = new ArrayList<>();
        for (int i = 1; i <= 24; i++) {
            elements.add(new Object[] {VERTICES.get(random.nextInt(3)), (long) i, random.nextInt(9)});
        }
        List<Object[]> vertices = List.copyOf(elements);
        for (int i = 0; i < 40; i++) {
            String[] edge = EDGES.get(random.nextInt(EDGES.size()));
            List<Object[]> from =
                    vertices.stream().filter(e -> e[0].equals(edge[1])).toList();
            List<Object[]> to =
                    vertices.stream().filter(e -> e[0].equals(edge[2])).toList();
            if (!from.isEmpty() && !to.isEmpty()) {
                elements.add(new Object[] {
                    edge[0],
                    from.get(random.nextInt(from.size()))[1],
                    to.get(random.nextInt(to.size()))[1],
                    random.nextInt(9)
                });
            }
        }
        lab.data.write(whole, editor -> fill(editor, elements));
        lab.data.write(part, editor -> fill(editor, elements));
        lab.run(whole, Language.CYPHER, "MATCH (n) WHERE n:a OR n:b SET n.mật = id(n) % 5");
        lab.run(whole, Language.CYPHER, "MATCH ()-[r:ab|bb]->() SET r.mật = 3");

        people.limit("kin", "DEFAULT", whole.name(), "x", null, null);
        people.hide("kin", "DEFAULT", whole.name(), "[\"mật\"]");
        List<String> asked = new ArrayList<>(List.of(
                "g.V().has('mật', 3).id()",
                "g.V().hasLabel('a').has('mật', gt(1)).id()",
                "g.V().has('mật').count()",
                "g.V().values('mật')",
                "g.E().has('mật', 3).count()",
                "g.E().hasLabel('ab').has('n', 3).has('mật', 3).count()",
                "g.V().properties().key()",
                "g.V().outE().values('mật')",
                "g.V().order().by('mật').id()"));
        asked.addAll(GREMLIN);
        for (String text : asked) {
            compare("kin", whole, part, Language.GREMLIN, text);
        }
        asked = new ArrayList<>(List.of(
                "MATCH (n) WHERE n.mật = 3 RETURN id(n)",
                "MATCH (n:a) WHERE n.mật > 1 RETURN id(n), n.mật",
                "MATCH (n:a {mật: 3}) RETURN n",
                "MATCH (n) WHERE n.mật IS NOT NULL RETURN count(n)",
                "MATCH (n)-[r:ab]->() WHERE r.mật = 3 AND r.n = 3 RETURN n, r",
                "MATCH ()-[r]->() RETURN properties(r)",
                "MATCH (n) RETURN n ORDER BY n.mật, id(n) LIMIT 5",
                "MATCH (n) RETURN sum(n.mật)",
                "MATCH p = (:a)-->(:b) RETURN p"));
        asked.addAll(CYPHER);
        for (String text : asked) {
            compare("kin", whole, part, Language.CYPHER, text);
        }
    }

    private void compare(Graph whole, Graph part, Language language, String text) {
        compare("hep", whole, part, language, text);
    }

    private void compare(String username, Graph whole, Graph part, Language language, String text) {
        List<String> expected = answer(part, language, text);
        assertThat(CurrentUser.as(username, () -> answer(whole, language, text)))
                .as(text)
                .isEqualTo(expected);
    }

    private List<String> answer(Graph graph, Language language, String text) {
        try {
            return lab.run(graph, language, text).rows().stream()
                    .map(RandomPermissionTest::show)
                    .sorted()
                    .toList();
        } catch (DomainException e) {
            return List.of("lỗi: " + e.getMessage());
        }
    }

    /** Bỏ thứ tự không ai hứa, và bỏ ID cạnh vì nó chứa số hiệu của loại. */
    private static String show(Object value) {
        return switch (value) {
            case null -> "null";
            case Vertex vertex -> vertex.id() + show(vertex.properties());
            case Edge edge -> edge.label() + show(edge.properties());
            case Map<?, ?> map ->
                map.entrySet().stream()
                        .map(entry -> show(entry.getKey()) + "=" + show(entry.getValue()))
                        .sorted()
                        .toList()
                        .toString();
            case Collection<?> items ->
                items.stream().map(RandomPermissionTest::show).toList().toString();
            default -> value.toString();
        };
    }

    private static Void fill(GraphWriteSession editor, List<Object[]> elements) {
        for (Object[] e : elements) {
            if (e.length == 3) {
                editor.addVertex((String) e[0], e[1], Map.of("n", e[2]));
            } else {
                editor.addEdge((String) e[0], e[1], e[2], Map.of(e[0].equals("bb") ? "w" : "n", e[3]));
            }
        }
        return null;
    }

    private static String schema(Collection<String> vertices, List<String[]> edges) {
        StringBuilder script = new StringBuilder("schema.propertyKey('n').asInt().create();");
        if (edges.stream().anyMatch(edge -> edge[0].equals("bb"))) {
            script.append("schema.propertyKey('w').asInt().create();");
        }
        for (String label : vertices) {
            script.append("schema.vertexLabel('%s').useCustomizeNumberId().properties('n').create();".formatted(label));
            script.append("schema.indexLabel('i_%s').onV('%s').by('n').range().create();".formatted(label, label));
        }
        if (edges.stream().anyMatch(edge -> edge[3] != null)) {
            script.append("schema.edgeLabel('cha').asBase().create();");
        }
        for (String[] edge : edges) {
            script.append("schema.edgeLabel('%s')%s.link('%s', '%s').properties('%s').create();"
                    .formatted(
                            edge[0],
                            edge[3] == null ? "" : ".withBase('cha')",
                            edge[1],
                            edge[2],
                            edge[0].equals("bb") ? "w" : "n"));
        }
        return script.toString();
    }

    private static String json(Collection<String> names) {
        return names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
    }
}

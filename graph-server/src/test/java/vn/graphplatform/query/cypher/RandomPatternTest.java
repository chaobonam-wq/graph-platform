package vn.graphplatform.query.cypher;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.QueryPlan;
import vn.graphplatform.support.AppTest;

/** Tìm những mẫu ngẫu nhiên, rồi so với cách chậm mà chắc: thử mọi cách gán đỉnh và cạnh vào mẫu. */
@AppTest
class RandomPatternTest {
    private static final int VERTICES = 6;
    private static final int EDGES = 11;
    private static final int QUERIES = 1500;

    @Autowired
    Lab lab;

    private record V(int id, String label, int n) {}

    private record E(int id, String label, int source, int target, int n) {}

    /** {@code node} và {@code to} là vị trí của biến, nên một biến có thể xuất hiện nhiều lần. */
    private record Hop(int from, int to, String label, String arrow, Integer n) {}

    @Test
    @DisplayName("Mẫu ngẫu nhiên: thứ tự tìm nào cũng cho đúng tập kết quả")
    void randomPatterns() {
        long seed = System.nanoTime();
        Random random = new Random(seed);
        Graph graph = lab.graph("""
                schema.propertyKey('n').asInt().create();
                schema.propertyKey('k').asInt().create();
                schema.vertexLabel('A').useCustomizeNumberId().properties('n').create();
                schema.vertexLabel('B').useCustomizeNumberId().properties('n').create();
                """
                + "AB"
                        .chars()
                        .mapToObj(s -> "AB"
                                .chars()
                                .mapToObj(t -> List.of("x", "y").stream()
                                        .map(name -> ("schema.edgeLabel('%s%c%c').link('%c', "
                                                        + "'%c').multiTimes().properties('n', "
                                                        + "'k').sortKeys('k').create();\n")
                                                .formatted(name, (char) s, (char) t, (char) s, (char) t))
                                        .reduce("", String::concat))
                                .reduce("", String::concat))
                        .reduce("", String::concat)
                + """
                schema.indexLabel('A_n').onV('A').by('n').range().create();
                schema.indexLabel('xAB_n').onE('xAB').by('n').secondary().create();
                """);
        List<V> vertices = new ArrayList<>();
        List<E> edges = new ArrayList<>();
        lab.data.write(graph, editor -> {
            for (int i = 0; i < VERTICES; i++) {
                V vertex = new V(i, random.nextBoolean() ? "A" : "B", random.nextInt(3));
                vertices.add(vertex);
                editor.addVertex(vertex.label, i, Map.of("n", vertex.n));
            }
            for (int i = 0; i < EDGES; i++) {
                V source = vertices.get(random.nextInt(VERTICES));
                V target = vertices.get(random.nextInt(VERTICES));
                E edge = new E(
                        i,
                        (random.nextBoolean() ? "x" : "y") + source.label + target.label,
                        source.id,
                        target.id,
                        random.nextInt(3));
                edges.add(edge);
                editor.addEdge(edge.label, (long) source.id, (long) target.id, Map.of("n", edge.n, "k", i));
            }
            return null;
        });

        for (int query = 0; query < QUERIES; query++) {
            int names = 1 + random.nextInt(4);
            List<Hop> hops = new ArrayList<>();
            StringBuilder text = new StringBuilder("MATCH ");
            Map<Integer, String> labels = new HashMap<>();
            Map<Integer, Integer> wanted = new HashMap<>();
            Set<Integer> used = new TreeSet<>();
            int count = random.nextInt(4);
            int at = random.nextInt(names);
            text.append(node(at, labels, wanted, used, random));
            for (int i = 0; i < count; i++) {
                if (random.nextInt(4) == 0) {
                    at = random.nextInt(names);
                    text.append(", ").append(node(at, labels, wanted, used, random));
                }
                int to = random.nextInt(names);
                String label = random.nextInt(3) == 0 ? edges.get(random.nextInt(EDGES)).label : null;
                Integer n = random.nextInt(4) == 0 ? random.nextInt(3) : null;
                String arrow = List.of("->", "<-", "--").get(random.nextInt(3));
                String inside =
                        "[r" + i + (label == null ? "" : ":" + label) + (n == null ? "" : " {n: " + n + "}") + "]";
                text.append(
                        arrow.equals("<-")
                                ? "<-" + inside + "-"
                                : arrow.equals("->") ? "-" + inside + "->" : "-" + inside + "-");
                text.append(node(to, labels, wanted, used, random));
                hops.add(new Hop(at, to, label, arrow, n));
                at = to;
            }
            // Điều kiện so hai đỉnh với nhau, chỉ kiểm được khi đã biết cả hai.
            List<Integer> list = List.copyOf(used);
            int left = list.get(random.nextInt(list.size()));
            int right = list.get(random.nextInt(list.size()));
            boolean compared = random.nextInt(3) == 0;
            if (compared) {
                text.append(" WHERE v")
                        .append(left)
                        .append(".n <= v")
                        .append(right)
                        .append(".n");
            }
            text.append(" RETURN ")
                    .append(String.join(
                            ", ", list.stream().map(v -> "id(v" + v + ")").toList()));
            for (int i = 0; i < count; i++) {
                text.append(", r").append(i).append(".k");
            }

            List<String> slow = new ArrayList<>();
            assign(
                    vertices,
                    edges,
                    hops,
                    list,
                    labels,
                    wanted,
                    new HashMap<>(),
                    0,
                    new ArrayList<>(),
                    slow,
                    compared ? left : -1,
                    right);
            List<String> fast = lab.run(graph, Language.CYPHER, text.toString()).rows().stream()
                    .map(List::toString)
                    .sorted()
                    .toList();
            slow.sort(null);
            assertThat(fast).as("hạt giống %d, câu %s", seed, text).isEqualTo(slow);
            if (query % 10 != 0) {
                continue;
            }
            Lab.Result measured = lab.run(graph, Language.CYPHER, "PROFILE " + text);
            assertThat(measured.rows().stream().map(List::toString).sorted().toList())
                    .as("đo câu %s", text)
                    .isEqualTo(slow);
            assertThat(measured.plan().steps().stream()
                            .mapToLong(QueryPlan.Step::reads)
                            .sum())
                    .as("đo câu %s", text)
                    .isEqualTo(measured.reads());
        }

        for (int query = 0; query < QUERIES / 4; query++) {
            int from = random.nextInt(VERTICES);
            int to = random.nextInt(VERTICES);
            if (from == to) {
                continue;
            }
            String steps = List.of("-[*..4]->", "<-[*..4]-", "-[*..4]-", "-[*..4 {n: 1}]-")
                    .get(random.nextInt(4));
            String ends = "(a {id: " + from + "})" + steps + "(b {id: " + to + "})";
            // Đường ngắn nhất là ngắn nhất trong những đường đạt điều kiện, không phải ngắn nhất rồi mới xét điều kiện.
            String where = List.of(
                            "",
                            "",
                            " WHERE all(r IN relationships(p) WHERE r.n > 0)",
                            " WHERE none(x IN nodes(p) WHERE x.n = 1)",
                            " WHERE length(p) > 1",
                            " WHERE any(r IN relationships(p) WHERE r.n = 2)",
                            " WHERE length(p) >= 2 AND all(x IN nodes(p) WHERE x.n < 2) AND a.n <= b.n")
                    .get(random.nextInt(7));
            List<String> every = lab
                    .run(
                            graph,
                            Language.CYPHER,
                            "MATCH p = " + ends + where + " WITH collect(p) AS all RETURN "
                                    + "[p IN all WHERE none(q IN all WHERE length(q) < length(p)) | [r IN "
                                    + "relationships(p) | r.k]] AS best")
                    .rows()
                    .stream()
                    .flatMap(row -> ((List<?>) row.getFirst()).stream())
                    .map(Object::toString)
                    .sorted()
                    .toList();
            List<String> all = lab
                    .run(
                            graph,
                            Language.CYPHER,
                            "MATCH p = allShortestPaths(" + ends + ")" + where
                                    + " RETURN [r IN relationships(p) | r.k]")
                    .rows()
                    .stream()
                    .map(row -> row.getFirst().toString())
                    .sorted()
                    .toList();
            List<String> one = lab
                    .run(
                            graph,
                            Language.CYPHER,
                            "MATCH p = shortestPath(" + ends + ")" + where + " RETURN [r IN relationships(p) | r.k]")
                    .rows()
                    .stream()
                    .map(row -> row.getFirst().toString())
                    .toList();
            assertThat(all).as("hạt giống %d, mẫu %s%s", seed, ends, where).isEqualTo(every);
            assertThat(one).as("hạt giống %d, mẫu %s%s", seed, ends, where).hasSize(every.isEmpty() ? 0 : 1);
            assertThat(every).containsAll(one);
        }
    }

    private static String node(
            int name, Map<Integer, String> labels, Map<Integer, Integer> wanted, Set<Integer> used, Random random) {
        String text = "(v" + name;
        used.add(name);
        if (!labels.containsKey(name) && random.nextInt(3) == 0) {
            labels.put(name, random.nextBoolean() ? "A" : "B");
            text += ":" + labels.get(name);
        }
        if (!wanted.containsKey(name) && random.nextInt(4) == 0) {
            wanted.put(name, random.nextInt(3));
            text += " {n: " + wanted.get(name) + "}";
        }
        return text + ")";
    }

    private static void assign(
            List<V> vertices,
            List<E> edges,
            List<Hop> hops,
            List<Integer> names,
            Map<Integer, String> labels,
            Map<Integer, Integer> wanted,
            Map<Integer, V> chosen,
            int at,
            List<E> path,
            List<String> found,
            int left,
            int right) {
        if (chosen.size() < names.size()) {
            int name = names.get(chosen.size());
            for (V vertex : vertices) {
                if (labels.containsKey(name) && !labels.get(name).equals(vertex.label)) {
                    continue;
                }
                if (wanted.containsKey(name) && wanted.get(name) != vertex.n) {
                    continue;
                }
                chosen.put(name, vertex);
                assign(vertices, edges, hops, names, labels, wanted, chosen, at, path, found, left, right);
                chosen.remove(name);
            }
            return;
        }
        if (at == hops.size()) {
            if (left >= 0 && chosen.get(left).n > chosen.get(right).n) {
                return;
            }
            List<Object> row = new ArrayList<>(
                    names.stream().map(name -> chosen.get(name).id).toList());
            path.forEach(edge -> row.add(edge.id));
            found.add(row.toString());
            return;
        }
        Hop hop = hops.get(at);
        int from = chosen.get(hop.from).id;
        int to = chosen.get(hop.to).id;
        for (E edge : new HashSet<>(edges)) {
            if (path.contains(edge)
                    || hop.label != null && !hop.label.equals(edge.label)
                    || hop.n != null && hop.n != edge.n) {
                continue;
            }
            boolean forward = edge.source == from && edge.target == to;
            boolean backward = edge.source == to && edge.target == from;
            if (!(hop.arrow.equals("->") ? forward : hop.arrow.equals("<-") ? backward : forward || backward)) {
                continue;
            }
            path.add(edge);
            assign(vertices, edges, hops, names, labels, wanted, chosen, at + 1, path, found, left, right);
            path.removeLast();
        }
    }
}

package vn.graphplatform.algorithm.oltp;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithms;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversedPath;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;

/**
 * So từng thuật toán với cách chậm mà chắc: liệt kê hết mọi đường. Trong kho là {@link #GRAPHS} đồ thị nhỏ ngẫu nhiên
 * rời nhau, mỗi đồ thị một dải ID.
 */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class LocalAlgorithmsTest {
    private static final int GRAPHS = 300;
    private static final int VERTICES = 7;
    private static final int EDGES = 11;
    private static final int MANY = 1000;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    ExecutionService runner;

    @Autowired
    LocalAlgorithms algorithms;

    private record V(long id, String label, int n) {}

    private record E(int k, String label, long source, long target, int n, double w) {
        long other(long at) {
            return source == at ? target : source;
        }
    }

    /** Một đồ thị nhỏ. */
    private record Small(List<V> vertices, List<E> edges) {
        /** Các cạnh đi tiếp được từ một đỉnh. */
        List<E> from(long at, Go go) {
            List<E> found = edges.stream().filter(e -> go.fits(e, at)).toList();
            return go.skip > 0 && found.size() >= go.skip ? List.of() : found;
        }

        Set<Long> neighbors(long at, Go go) {
            Set<Long> found = from(at, go).stream().map(e -> e.other(at)).collect(toSet());
            found.remove(at);
            return found;
        }

        V vertex(long id) {
            return vertices.stream().filter(v -> v.id == id).findFirst().orElseThrow();
        }

        /** Mọi đường đi đúng từng bước trong {@code steps}. */
        void walk(long at, List<Go> steps, boolean again, List<E> path, Consumer<List<E>> found) {
            if (steps.isEmpty()) {
                found.accept(List.copyOf(path));
                return;
            }
            for (E e : from(at, steps.getFirst())) {
                if (!again && path.contains(e)) {
                    continue;
                }
                path.add(e);
                walk(e.other(at), steps.subList(1, steps.size()), again, path, found);
                path.removeLast();
            }
        }

        /** Những đường không lặp cạnh. */
        List<List<E>> trails(long from, List<Go> steps) {
            List<List<E>> all = new ArrayList<>();
            walk(from, steps, false, new ArrayList<>(), all::add);
            return all;
        }

        /** Mọi đường, kể cả đi đi lại lại một cạnh. */
        List<List<E>> walks(long from, List<Go> steps) {
            List<List<E>> all = new ArrayList<>();
            walk(from, steps, true, new ArrayList<>(), all::add);
            return all;
        }

        /** Mọi đường không lặp đỉnh có từ 1 đến {@code most} cạnh. */
        List<List<E>> paths(long from, Go go, int most) {
            return IntStream.rangeClosed(1, most)
                    .boxed()
                    .flatMap(length -> trails(from, Collections.nCopies(length, go)).stream())
                    .filter(path -> simple(from, path))
                    .toList();
        }
    }

    /** Cách đi một bước, viết riêng cho kiểm thử. */
    private record Go(String direction, Set<String> labels, Integer n, int skip) {
        boolean fits(E e, long at) {
            return (labels.isEmpty() || labels.contains(e.label))
                    && (n == null || n == e.n)
                    && (e.source == at && !direction.equals("IN") || e.target == at && !direction.equals("OUT"));
        }

        Go opposite() {
            return new Go(direction.equals("OUT") ? "IN" : direction.equals("IN") ? "OUT" : "BOTH", labels, n, skip);
        }

        Map<String, Object> json(String labelName) {
            Map<String, Object> json =
                    new HashMap<>(Map.of("direction", direction, "skip_degree", skip, "max_degree", "10000"));
            if (!labels.isEmpty()) {
                json.put(labelName, String.join(",", labels));
            }
            if (n != null) {
                json.put("properties", Map.of("n", n));
            }
            return json;
        }
    }

    private static List<Long> vertices(long from, List<E> path) {
        List<Long> vertices = new ArrayList<>(List.of(from));
        path.forEach(e -> vertices.add(e.other(vertices.getLast())));
        return vertices;
    }

    private static boolean simple(long from, List<E> path) {
        List<Long> vertices = vertices(from, path);
        return new HashSet<>(vertices).size() == vertices.size();
    }

    private static long end(long from, List<E> path) {
        return vertices(from, path).getLast();
    }

    private static List<Integer> keys(List<E> path) {
        return path.stream().map(E::k).toList();
    }

    private static Set<List<Integer>> keys(Stream<List<E>> paths) {
        return paths.map(LocalAlgorithmsTest::keys).collect(toSet());
    }

    private static List<Integer> keysOf(TraversedPath traversedPath) {
        return traversedPath.edges().stream().map(LocalAlgorithmsTest::key).toList();
    }

    /** Các đường gom theo dãy đỉnh; mỗi dãy có thể đi bằng nhiều cách chọn cạnh. */
    private static Map<List<Long>, Set<List<Integer>>> byVertices(long from, Stream<List<E>> paths) {
        return paths.collect(groupingBy(path -> vertices(from, path), mapping(LocalAlgorithmsTest::keys, toSet())));
    }

    /** Dãy đỉnh nào đúng thì ra một lần, và các cạnh làm đại diện phải ghép được thành một đường đúng. */
    private static void same(String what, TraversalResult result, Map<List<Long>, Set<List<Integer>>> wanted) {
        List<List<Object>> found =
                result.paths().stream().map(TraversedPath::vertices).toList();
        assertThat(found).as(what + ": không có đường nào ra hai lần").doesNotHaveDuplicates();
        assertThat(new HashSet<>(found)).as(what).isEqualTo(wanted.keySet());
        result.paths()
                .forEach(path -> assertThat(wanted.get(path.vertices()))
                        .as(what + ": các cạnh")
                        .contains(keysOf(path)));
    }

    private static int key(Edge edge) {
        return (int) edge.properties().get("k");
    }

    private static Set<List<Integer>> found(TraversalResult result) {
        assertThat(result.paths()).as("không có đường nào ra hai lần").doesNotHaveDuplicates();
        return result.paths().stream().map(LocalAlgorithmsTest::keysOf).collect(toSet());
    }

    private final long seed = System.nanoTime();
    private final Random random = new Random(seed);
    private final List<Small> small = new ArrayList<>();
    private Graph graph;

    @BeforeAll
    void fill() {
        graph = lifecycle.create(
                "DEFAULT", "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        StringBuilder schema = new StringBuilder("""
                schema.propertyKey('n').asInt().create();
                schema.propertyKey('k').asInt().create();
                schema.propertyKey('w').asDouble().create();
                schema.vertexLabel('A').useCustomizeNumberId().properties('n').create();
                schema.vertexLabel('B').useCustomizeNumberId().properties('n').create();
                """);
        for (String ends : List.of("AA", "AB", "BA", "BB")) {
            for (String name : List.of("x", "y")) {
                schema.append(("schema.edgeLabel('%s%s').link('%s', '%s').multiTimes().properties('n', 'k', "
                                + "'w').sortKeys('k').nullableKeys('w').create();%n")
                        .formatted(name, ends, ends.charAt(0), ends.charAt(1)));
            }
        }
        schemas.run(graph, schema.toString());
        for (int g = 0; g < GRAPHS; g++) {
            Small one = new Small(new ArrayList<>(), new ArrayList<>());
            for (int i = 0; i < VERTICES; i++) {
                one.vertices.add(new V(g * 100L + i, random.nextBoolean() ? "A" : "B", random.nextInt(3)));
            }
            for (int i = 0; i < EDGES; i++) {
                V source = one.vertices.get(random.nextInt(VERTICES));
                V target = one.vertices.get(random.nextInt(VERTICES));
                one.edges.add(new E(
                        g * 100 + i,
                        (random.nextBoolean() ? "x" : "y") + source.label + target.label,
                        source.id,
                        target.id,
                        random.nextInt(2),
                        random.nextInt(5) == 0 ? -1 : random.nextInt(8)));
            }
            small.add(one);
            data.write(graph, editor -> {
                one.vertices.forEach(v -> editor.addVertex(v.label, v.id, Map.of("n", v.n)));
                one.edges.forEach(e -> editor.addEdge(
                        e.label,
                        e.source,
                        e.target,
                        e.w < 0 ? Map.of("n", e.n, "k", e.k) : Map.of("n", e.n, "k", e.k, "w", e.w)));
                return null;
            });
        }
    }

    private TraversalResult run(String name, Map<String, Object> params) {
        return runner.runNow(graph, name, view -> algorithms.find(view, name, params));
    }

    @SuppressWarnings("unchecked")
    private List<Object> list(String name, String value, Map<String, Object> params) {
        return (List<Object>) run(name, params).value(value);
    }

    private Go go(int skip) {
        Set<String> labels = new TreeSet<>();
        if (random.nextInt(3) == 0) {
            for (String label : List.of("xAA", "yAA", "xAB", "yAB", "xBA", "yBA", "xBB", "yBB")) {
                if (random.nextInt(3) > 0) {
                    labels.add(label);
                }
            }
        }
        return new Go(
                List.of("OUT", "IN", "BOTH", "BOTH").get(random.nextInt(4)),
                labels,
                random.nextInt(4) == 0 ? random.nextInt(2) : null,
                skip);
    }

    private Go go() {
        return go(random.nextInt(4) == 0 ? 2 + random.nextInt(4) : 0);
    }

    private static Map<String, Object> params(Map<String, Object> step, Object... more) {
        Map<String, Object> params = new HashMap<>(step);
        for (int i = 0; i < more.length; i += 2) {
            params.put((String) more[i], more[i + 1]);
        }
        return params;
    }

    private interface Check {
        void on(Small one, long a, long b, int depth, Go go);
    }

    /** Thử trên mọi đồ thị nhỏ, mỗi đồ thị một cặp đỉnh khác nhau và một cách đi ngẫu nhiên. */
    private void everywhere(Check check) {
        for (Small one : small) {
            List<V> two = new ArrayList<>(one.vertices);
            Collections.shuffle(two, random);
            long a = two.getFirst().id;
            long b = two.getLast().id;
            int depth = 1 + random.nextInt(4);
            Go go = go();
            try {
                check.on(one, a, b, depth, go);
            } catch (Throwable e) {
                throw new AssertionError(
                        "seed %d, từ %d tới %d, %d bước, %s, %s".formatted(seed, a, b, depth, go, one), e);
            }
        }
    }

    @Test
    @DisplayName("Đếm số cách đi, không đưa ra danh sách")
    void count() {
        everywhere((one, a, b, depth, go) -> {
            List<Go> steps = IntStream.range(0, depth).mapToObj(i -> go()).toList();
            Map<String, Object> params = params(
                    Map.of(),
                    "source",
                    a,
                    "steps",
                    steps.stream().map(step -> step.json("labels")).toList(),
                    "dedup_size",
                    0);
            assertThat(run("count", params).value("count"))
                    .as("nhớ 0 đỉnh là đếm mọi cách đi")
                    .isEqualTo((long) one.walks(a, steps).size());
            params.put("contains_traversed", true);
            assertThat(run("count", params).value("count"))
                    .as("kể cả đỉnh xuất phát và các bước trước")
                    .isEqualTo(IntStream.rangeClosed(0, depth)
                            .mapToLong(length ->
                                    one.walks(a, steps.subList(0, length)).size())
                            .sum());

            // Có nhớ thì mỗi đỉnh chỉ đi tiếp một lần. Đi hai bước thì biết trước được kết quả.
            List<Go> two = List.of(go, go());
            long wanted = reach(one, Set.of(a), go).stream()
                    .filter(v -> v != a)
                    .mapToLong(v -> one.walks(v, two.subList(1, 2)).size())
                    .sum();
            params = params(
                    Map.of(),
                    "source",
                    a,
                    "steps",
                    two.stream().map(step -> step.json("labels")).toList());
            assertThat(run("count", params).value("count")).isEqualTo(wanted);
        });
    }

    @Test
    @DisplayName("Loang từng lớp: đúng k bước, không quá k bước, và cả vùng quanh một nhóm đỉnh")
    void neighborhood() {
        everywhere((one, a, b, depth, go) -> {
            List<Set<Long>> layers = new ArrayList<>(List.of(Set.of(a)));
            List<Set<Long>> walks = new ArrayList<>(List.of(Set.of(a)));
            Set<Long> seen = new HashSet<>(Set.of(a));
            for (int i = 0; i < depth; i++) {
                layers.add(reach(one, layers.getLast(), go).stream()
                        .filter(seen::add)
                        .collect(toSet()));
                Set<Long> next = reach(one, walks.getLast(), go);
                next.remove(a);
                walks.add(next);
            }
            Map<String, Object> params =
                    params(go.json("label"), "source", a, "max_depth", "" + depth, "limit", 10000000);
            assertThat(list("kout", "found", params))
                    .as("kout")
                    .hasSameElementsAs(layers.get(depth))
                    .doesNotHaveDuplicates();
            params.put("nearest", false);
            assertThat(list("kout", "found", params))
                    .as("kout, đi vòng")
                    .hasSameElementsAs(walks.get(depth))
                    .doesNotHaveDuplicates();
            Set<Long> around = new HashSet<>(seen);
            around.remove(a);
            assertThat(list("kneighbor", "found", params))
                    .as("kneighbor")
                    .hasSameElementsAs(around)
                    .doesNotHaveDuplicates();
            params.put("limit", 2);
            assertThat(list("kneighbor", "found", params))
                    .as("kneighbor có giới hạn")
                    .hasSize(Math.min(2, around.size()));

            // Cùng bước đi đó nhưng viết theo kiểu nâng cao, và chỉ nhận những đỉnh có n khác 0.
            int n = 1 + random.nextInt(2);
            Map<String, Object> steps = new HashMap<>(Map.of(
                    "direction",
                    go.direction,
                    "skip_degree",
                    go.skip,
                    "edge_steps",
                    (go.labels.isEmpty() ? Set.of("") : go.labels)
                            .stream()
                                    .map(label -> go.n == null
                                            ? Map.of("label", label)
                                            : Map.of("label", label, "properties", Map.of("n", go.n)))
                                    .toList()));
            assertThat(list("kneighbor_post", "found", Map.of("source", a, "max_depth", depth, "steps", steps)))
                    .as("kneighbor_post")
                    .hasSameElementsAs(around);
            assertThat(list("kout_post", "found", Map.of("source", a, "max_depth", depth, "steps", steps)))
                    .as("kout_post")
                    .hasSameElementsAs(layers.get(depth));
            if (go.skip == 0) {
                steps.put(
                        "vertex_steps",
                        List.of(Map.of("label", "A", "properties", Map.of("n", n)), Map.of("label", "B")));
                Set<Long> allowed = new HashSet<>(Set.of(a));
                Set<Long> front = Set.of(a);
                for (int i = 0; i < depth; i++) {
                    front = reach(one, front, go).stream()
                            .filter(v -> one.vertex(v).label.equals("B") || one.vertex(v).n == n)
                            .filter(allowed::add)
                            .collect(toSet());
                }
                allowed.remove(a);
                assertThat(list("kneighbor_post", "found", Map.of("source", a, "max_depth", depth, "steps", steps)))
                        .as("kneighbor_post có điều kiện về đỉnh")
                        .hasSameElementsAs(allowed);
            }

            Set<Long> ego = new HashSet<>(Set.of(a, b));
            for (int i = 0; i < depth; i++) {
                ego.addAll(reach(one, ego, go));
            }
            TraversalResult net =
                    run("egonet", Map.of("sources", List.of(a, "" + b), "max_depth", depth, "steps", go.json("label")));
            assertThat((Set<?>) net.value("found")).as("egonet").isEqualTo(ego);
            assertThat(net.edges()).hasSize((int) one.edges.stream()
                    .filter(e -> ego.contains(e.source) && ego.contains(e.target))
                    .filter(e -> one.from(e.source, go).contains(e)
                            || one.from(e.target, go).contains(e))
                    .count());
        });
    }

    private static Set<Long> reach(Small one, Set<Long> from, Go go) {
        return from.stream()
                .flatMap(at -> one.from(at, go).stream().map(e -> e.other(at)))
                .collect(toSet());
    }

    @Test
    @DisplayName("Hàng xóm chung: danh sách, Jaccard, Adamic-Adar, Resource Allocation và đỉnh giống nhất")
    void commonNeighbors() {
        everywhere((one, a, b, depth, any) -> {
            Go go = new Go(any.direction, any.labels, any.n, 0);
            Set<Long> common = new HashSet<>(one.neighbors(a, go));
            common.retainAll(one.neighbors(b, go));
            Map<String, Object> params = params(go.json("label"), "vertex", a, "other", "" + b);
            assertThat(list("sameNeighbors", "found", params))
                    .as("sameNeighbors")
                    .hasSameElementsAs(common);
            assertThat(run(
                                    "sameneighborsbatch",
                                    params(go.json("label"), "vertex_list", List.of(List.of(a, b), List.of(b, a))))
                            .value("found"))
                    .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                    .hasSize(2)
                    .allSatisfy(
                            found -> assertThat(new HashSet<>((List<?>) found)).isEqualTo(common));
            assertThat((double) run("jaccardSimilarity", params).value("jaccardsimilarity"))
                    .as("jaccard")
                    .isEqualTo(jaccard(one, a, b, go));
            assertThat((double) run("adamicadar", params).value("adamic_adar"))
                    .as("adamic")
                    .isEqualTo(
                            common.stream()
                                    .mapToDouble(v -> 1
                                            / Math.log(one.neighbors(v, go.opposite())
                                                    .size()))
                                    .sum(),
                            within(1e-9));
            assertThat((double) run("resourceallocation", params).value("resource_allocation"))
                    .as("resource")
                    .isEqualTo(
                            common.stream()
                                    .mapToDouble(v -> 1.0
                                            / one.neighbors(v, go.opposite()).size())
                                    .sum(),
                            within(1e-9));

            Map<Object, Double> similar = new HashMap<>();
            for (V v : one.vertices) {
                if (v.id != a && jaccard(one, a, v.id, go) > 0) {
                    similar.put(v.id, jaccard(one, a, v.id, go));
                }
            }
            Map<?, ?> all =
                    (Map<?, ?>) run("jaccardSimilarity_post", Map.of("vertex", a, "step", go.json("label"), "top", 100))
                            .value("jaccardsimilarity");
            assertThat(all).as("giống nhất").isEqualTo(similar);
            assertThat(new ArrayList<>(all.values()))
                    .isEqualTo(similar.values().stream()
                            .sorted(Collections.reverseOrder())
                            .toList());
            // Lấy thêm những đỉnh cách một hai bước dù không có hàng xóm chung. Bằng điểm thì ID bé đứng trước.
            one.neighbors(a, go).forEach(v -> {
                similar.putIfAbsent(v, 0.0);
                one.neighbors(v, go).stream().filter(w -> w != a).forEach(w -> similar.putIfAbsent(w, 0.0));
            });
            Map<?, ?> wide = (Map<?, ?>)
                    run("jaccardSimilarity_post", Map.of("vertex", a, "step", go.json("label"), "nearby", true))
                            .value("jaccardsimilarity");
            assertThat(wide).as("giống nhất, kể cả đỉnh 0 điểm").isEqualTo(similar);
            assertThat(new ArrayList<Object>(wide.keySet()))
                    .isEqualTo(similar.keySet().stream()
                            .sorted(java.util.Comparator.<Object, Double>comparing(similar::get)
                                    .reversed()
                                    .thenComparing(v -> (Long) v))
                            .toList());
        });
    }

    private static double jaccard(Small one, long a, long b, Go go) {
        Set<Long> all = new HashSet<>(one.neighbors(a, go));
        all.addAll(one.neighbors(b, go));
        long common = one.neighbors(a, go).stream()
                .filter(one.neighbors(b, go)::contains)
                .count();
        return all.isEmpty() ? 0 : (double) common / all.size();
    }

    @Test
    @DisplayName("Fusiform Similarity: đủ số hàng xóm, đủ tỉ lệ trùng, đủ số đỉnh giống và đủ số nhóm")
    void fusiform() {
        everywhere((one, a, b, depth, any) -> {
            Go go = new Go(any.direction, any.labels, any.n, 0);
            int minNeighbors = 1 + random.nextInt(2);
            double alpha = List.of(0.3, 0.5, 1.0).get(random.nextInt(3));
            int minSimilars = 1 + random.nextInt(2);
            int minGroups = random.nextInt(3);
            Map<Long, Map<Long, Double>> expected = new HashMap<>();
            for (long source : List.of(a, b)) {
                Set<Long> mine = one.neighbors(source, go);
                Map<Long, Double> similars = new HashMap<>();
                for (V v : one.vertices) {
                    double score = mine.isEmpty()
                            ? 0
                            : (double) mine.stream()
                                            .filter(one.neighbors(v.id, go)::contains)
                                            .count()
                                    / mine.size();
                    if (v.id != source && score >= alpha) {
                        similars.put(v.id, score);
                    }
                }
                long groups = Stream.concat(Stream.of(source), similars.keySet().stream())
                        .map(v -> one.vertex(v).n)
                        .distinct()
                        .count();
                if (mine.size() >= minNeighbors && similars.size() >= minSimilars && groups >= minGroups) {
                    expected.put(source, similars);
                }
            }
            Map<String, Object> params = params(
                    go.json("label"),
                    "sources",
                    Map.of("ids", List.of(a, b)),
                    "min_neighbors",
                    minNeighbors,
                    "alpha",
                    alpha,
                    "min_similars",
                    minSimilars,
                    "top",
                    0,
                    "group_property",
                    "n",
                    "min_groups",
                    minGroups,
                    "with_intermediary",
                    true);
            Map<Object, Map<Object, Object>> actual = new HashMap<>();
            ((Map<?, ?>) run("fusiformsimilarity", params).value("similars")).forEach((source, rows) -> {
                Map<Object, Object> scores = new HashMap<>();
                for (Object row : (List<?>) rows) {
                    Map<?, ?> cells = (Map<?, ?>) row;
                    scores.put(cells.get("id"), cells.get("score"));
                    Set<Long> between = new HashSet<>(one.neighbors((long) source, go));
                    between.retainAll(one.neighbors((long) cells.get("id"), go));
                    assertThat(new HashSet<>((List<?>) cells.get("intermediaries")))
                            .isEqualTo(between);
                }
                actual.put(source, scores);
            });
            assertThat(actual).isEqualTo(expected);
        });
    }

    @Test
    @DisplayName("Đường đi: ngắn nhất, mọi đường ngắn nhất, mọi đường, giữa hai nhóm đỉnh, giữa từng cặp")
    void paths() {
        everywhere((one, a, b, depth, go) -> {
            List<List<E>> all = one.paths(a, go, depth).stream()
                    .filter(path -> end(a, path) == b)
                    .toList();
            int least = all.stream().mapToInt(List::size).min().orElse(0);
            Map<List<Long>, Set<List<Integer>>> nearest =
                    byVertices(a, all.stream().filter(path -> path.size() == least));
            Map<String, Object> params =
                    params(go.json("label"), "source", a, "target", b, "max_depth", depth, "limit", MANY);
            assertThat(found(run("allshortestpaths", params)))
                    .as("mọi đường ngắn nhất")
                    .isEqualTo(keys(all.stream().filter(path -> path.size() == least)));
            run("shortestPath", params)
                    .paths()
                    .forEach(path -> assertThat(nearest.get(path.vertices())).contains(keysOf(path)));
            assertThat(run("shortestPath", params).paths())
                    .as("một đường ngắn nhất")
                    .hasSize(nearest.isEmpty() ? 0 : 1);
            TraversalResult paths = run("paths", params);
            same("mọi đường", paths, byVertices(a, all.stream()));
            assertThat(paths.paths().stream().map(path -> path.edges().size()).toList())
                    .as("ngắn ra trước")
                    .isSorted();

            long c = one.vertices.get(random.nextInt(VERTICES)).id;
            Map<List<Long>, Set<List<Integer>>> many = new HashMap<>();
            Map<List<Long>, Set<List<Integer>>> manyNearest = new HashMap<>();
            for (long source : new TreeSet<>(List.of(a, c))) {
                for (long target : new TreeSet<>(List.of(b, c))) {
                    List<List<E>> some = one.paths(source, go, depth).stream()
                            .filter(path -> end(source, path) == target)
                            .toList();
                    int shortest = some.stream().mapToInt(List::size).min().orElse(0);
                    many.putAll(byVertices(source, some.stream()));
                    manyNearest.putAll(byVertices(source, some.stream().filter(path -> path.size() == shortest)));
                }
            }
            Map<String, Object> groups = new HashMap<>(Map.of(
                    "sources",
                    Map.of("ids", List.of(a, c)),
                    "targets",
                    Map.of("ids", List.of(b, c)),
                    "step",
                    go.json("label"),
                    "max_depth",
                    depth,
                    "limit",
                    -1,
                    "nearest",
                    false));
            same("giữa hai nhóm", run("advancedPaths", groups), many);
            groups.put("nearest", true);
            same("giữa hai nhóm, ngắn nhất", run("advancedPaths", groups), manyNearest);

            TraversalResult pairs = run(
                    "multinodeshortestpath",
                    Map.of(
                            "vertices",
                            Map.of("ids", new TreeSet<>(List.of(a, b, c))),
                            "step",
                            go.json("label"),
                            "max_depth",
                            depth));
            List<Long> three = new ArrayList<>(new TreeSet<>(List.of(a, b, c)));
            List<Integer> lengths = new ArrayList<>();
            for (int i = 0; i < three.size(); i++) {
                for (int j = i + 1; j < three.size(); j++) {
                    long source = three.get(i);
                    long target = three.get(j);
                    one.paths(source, go, depth).stream()
                            .filter(path -> end(source, path) == target)
                            .mapToInt(List::size)
                            .min()
                            .ifPresent(lengths::add);
                }
            }
            assertThat(pairs.paths().stream().map(path -> path.edges().size()).toList())
                    .as("giữa từng cặp")
                    .isEqualTo(lengths);
        });
    }

    @Test
    @DisplayName("Đường có tổng trọng số nhỏ nhất, tới một đỉnh và tới mọi đỉnh")
    void weightedPaths() {
        everywhere((one, a, b, depth, go) -> {
            Map<Long, Double> best = new HashMap<>();
            for (List<E> path : one.paths(a, go, VERTICES - 1)) {
                best.merge(
                        end(a, path),
                        path.stream().mapToDouble(e -> e.w < 0 ? 1 : e.w).sum(),
                        Math::min);
            }
            Map<String, Object> params =
                    params(go.json("label"), "source", a, "target", b, "weight", "w", "limit", MANY);
            TraversalResult toOne = run("weightedshortestpath", params);
            assertThat(toOne.value("weight")).as("tới một đỉnh").isEqualTo(best.get(b));
            assertThat(toOne.paths()).hasSize(best.containsKey(b) ? 1 : 0);
            TraversalResult toAll = run("singlesourceshortestpath", params);
            assertThat(toAll.value("distances")).as("tới mọi đỉnh").isEqualTo(best);
            assertThat(new ArrayList<>(((Map<?, ?>) toAll.value("distances")).values()))
                    .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(Double.class))
                    .as("gần đứng trước")
                    .isSorted();
            Map<Integer, E> byKey = new HashMap<>();
            one.edges.forEach(e -> byKey.put(e.k, e));
            Stream.concat(toAll.paths().stream(), toOne.paths().stream())
                    .forEach(path -> assertThat(keysOf(path).stream()
                                    .map(byKey::get)
                                    .mapToDouble(e -> e.w < 0 ? 1 : e.w)
                                    .sum())
                            .as("đường vẽ ra đúng bằng số đã báo")
                            .isEqualTo(best.get((long) path.end())));
        });
    }

    @Test
    @DisplayName("Đường theo mẫu: từng bước một, mỗi bước lặp được nhiều lần, và những đỉnh mọi nơi cùng tới được")
    void patternPaths() {
        everywhere((one, a, b, depth, any) -> {
            List<Go> steps = IntStream.range(0, 1 + random.nextInt(3))
                    .mapToObj(i -> go())
                    .toList();
            List<Map<String, Object>> json =
                    steps.stream().map(step -> step.json("labels")).toList();
            Set<List<Integer>> exact = new HashSet<>();
            List<List<Integer>> both = new ArrayList<>();
            for (long source : List.of(a, b)) {
                one.trails(source, steps).stream()
                        .filter(path -> simple(source, path))
                        .map(LocalAlgorithmsTest::keys)
                        .forEach(both::add);
            }
            exact.addAll(both);
            Map<String, Object> params =
                    new HashMap<>(Map.of("sources", Map.of("ids", List.of(a, b)), "steps", json, "limit", MANY));
            assertThat(found(run("customizedpaths", params)))
                    .as("từng bước một")
                    .isEqualTo(exact);

            json.forEach(step -> step.putAll(Map.of("weight_by", "w", "default_weight", 3)));
            Map<Integer, E> byKey = new HashMap<>();
            one.edges.forEach(e -> byKey.put(e.k, e));
            for (String sort : List.of("INCR", "DECR")) {
                params.putAll(Map.of("sort_by", sort, "limit", 4));
                List<Double> weights = both.stream()
                        .map(path -> path.stream()
                                .map(byKey::get)
                                .mapToDouble(e -> e.w < 0 ? 3 : e.w)
                                .sum())
                        .sorted(sort.equals("INCR") ? Comparator() : Collections.reverseOrder())
                        .limit(4)
                        .toList();
                TraversalResult sorted = run("customizedpaths", params);
                assertThat(((List<?>) sorted.value("weights"))
                                .stream()
                                        .map(row -> ((List<?>) row)
                                                .stream()
                                                        .mapToDouble(w -> (double) w)
                                                        .sum())
                                        .toList())
                        .as("xếp " + sort)
                        .isEqualTo(weights);
                assertThat(sorted.paths().stream()
                                .map(path -> keysOf(path).stream()
                                        .map(byKey::get)
                                        .mapToDouble(e -> e.w < 0 ? 3 : e.w)
                                        .sum())
                                .toList())
                        .isEqualTo(weights);
            }

            List<Integer> times =
                    steps.stream().map(step -> 1 + random.nextInt(2)).toList();
            for (int i = 0; i < json.size(); i++) {
                json.get(i).put("max_times", times.get(i));
            }
            List<List<Go>> plans = new ArrayList<>(List.of(List.of()));
            for (int i = 0; i < steps.size(); i++) {
                List<List<Go>> longer = new ArrayList<>();
                for (List<Go> plan : plans) {
                    for (int t = 1; t <= times.get(i); t++) {
                        List<Go> next = new ArrayList<>(plan);
                        next.addAll(Collections.nCopies(t, steps.get(i)));
                        longer.add(next);
                    }
                }
                plans = longer;
            }
            List<List<List<Go>>> every = List.of(plans);
            Map<List<Long>, Set<List<Integer>>> loose = byVertices(
                    a,
                    every.getFirst().stream()
                            .flatMap(plan -> one.walks(a, plan).stream())
                            .filter(path -> end(a, path) == b));
            Map<List<Long>, Set<List<Integer>>> strict = byVertices(
                    a,
                    every.getFirst().stream()
                            .flatMap(plan -> one.trails(a, plan).stream())
                            .filter(path -> simple(a, path) && end(a, path) == b));
            Map<String, Object> template = new HashMap<>(Map.of(
                    "sources",
                    Map.of("ids", List.of(a)),
                    "targets",
                    Map.of("ids", List.of(b)),
                    "steps",
                    json,
                    "limit",
                    MANY));
            same("mỗi bước lặp được", run("templatepaths", template), strict);
            template.put("with_ring", true);
            if (loose.size() < MANY) {
                same("cho đi vòng", run("templatepaths", template), loose);
            }

            List<Go> second = List.of(go(), go());
            Set<Long> meeting = null;
            for (long source : List.of(a, b)) {
                Set<Long> ends = Stream.of(steps, second)
                        .flatMap(plan -> one.trails(source, plan).stream())
                        .filter(path -> simple(source, path))
                        .map(path -> end(source, path))
                        .collect(toSet());
                if (meeting == null) {
                    meeting = ends;
                } else {
                    meeting.retainAll(ends);
                }
            }
            assertThat(list(
                            "customizedcrosspoints",
                            "crosspoints",
                            Map.of(
                                    "sources",
                                    Map.of("ids", List.of(a, b)),
                                    "path_patterns",
                                    List.of(
                                            Map.of("steps", json),
                                            Map.of(
                                                    "steps",
                                                    second.stream()
                                                            .map(step -> step.json("labels"))
                                                            .toList())))))
                    .as("chỗ gặp nhau")
                    .hasSameElementsAs(meeting);
        });
    }

    private static java.util.Comparator<Double> Comparator() {
        return java.util.Comparator.naturalOrder();
    }

    @Test
    @DisplayName("Vòng khép kín, đường tỏa ra, chỗ hai đỉnh gặp nhau")
    void shapes() {
        everywhere((one, a, b, most, go) -> {
            int depth = most + 1;
            Map<String, Object> params = params(
                    go.json("label"),
                    "source",
                    a,
                    "target",
                    b,
                    "max_depth",
                    depth,
                    "limit",
                    MANY,
                    "source_in_ring",
                    true);
            rings("vòng qua đỉnh xuất phát", run("rings", params), go, one, a, depth, true);
            params.put("source_in_ring", false);
            rings("đi tới một vòng", run("rings", params), go, one, a, depth, false);

            TraversalResult rays = run("rays", params);
            same(
                    "đường tỏa ra",
                    rays,
                    byVertices(
                            a,
                            one.paths(a, go, depth).stream()
                                    .filter(path -> path.size() == depth
                                            || one.from(end(a, path), go).stream()
                                                    .allMatch(e ->
                                                            vertices(a, path).contains(e.other(end(a, path)))))));
            assertThat(rays.paths().stream().map(path -> path.edges().size()).toList())
                    .as("ngắn ra trước")
                    .isSorted();

            Set<List<Integer>> crossing = new HashSet<>();
            Set<Long> points = new HashSet<>();
            for (int first = 1; first < depth; first++) {
                for (int second = 1; first + second <= depth; second++) {
                    List<Go> plan = new ArrayList<>(Collections.nCopies(first, go));
                    plan.addAll(Collections.nCopies(second, go.opposite()));
                    for (List<E> path : one.trails(a, plan)) {
                        if (!simple(a, path) || end(a, path) != b) {
                            continue;
                        }
                        crossing.add(keys(path));
                        points.add(vertices(a, path).get(first));
                    }
                }
            }
            TraversalResult cross = run("crosspoints", params);
            assertThat(found(cross)).as("đường gặp nhau").isEqualTo(crossing);
            assertThat((Set<?>) cross.value("crosspoints")).as("chỗ gặp nhau").isEqualTo(points);
        });
    }

    /** So với mọi đường không lặp đỉnh nào, trừ đỉnh cuối gặp lại một đỉnh đã qua. */
    private static void rings(
            String what, TraversalResult result, Go go, Small one, long from, int most, boolean home) {
        // Đi được cả hai chiều thì một vòng và chính nó đi ngược lại là một.
        UnaryOperator<List<Long>> canonical = ring -> go.direction.equals("BOTH")
                        && ring.toString().compareTo(ring.reversed().toString()) > 0
                ? List.copyOf(ring.reversed())
                : List.copyOf(ring);
        Set<List<Long>> wanted = IntStream.rangeClosed(1, most)
                .boxed()
                .flatMap(length -> one.trails(from, Collections.nCopies(length, go)).stream())
                .map(path -> vertices(from, path))
                .filter(path -> {
                    List<Long> before = path.subList(0, path.size() - 1);
                    return new HashSet<>(before).size() == before.size()
                            && before.contains(path.getLast())
                            && (!home || path.getLast() == from);
                })
                .map(canonical)
                .collect(toSet());
        List<List<Long>> found = result.paths().stream()
                .map(path -> canonical.apply(
                        path.vertices().stream().map(v -> (Long) v).toList()))
                .toList();
        assertThat(found).as(what + ": mỗi vòng chỉ ra một lần").doesNotHaveDuplicates();
        assertThat(new HashSet<>(found)).as(what).isEqualTo(wanted);
        result.paths()
                .forEach(path -> assertThat(keysOf(path))
                        .as(what + ": không đi lại cạnh nào")
                        .doesNotHaveDuplicates());
        assertThat(result.paths().stream().map(path -> path.edges().size()).toList())
                .as("ngắn ra trước")
                .isSorted();
    }

    @Test
    @DisplayName("Chấm điểm gợi ý: PersonalRank và NeighborRank khớp với công thức tính trên ma trận")
    void ranks() {
        everywhere((one, a, b, depth, any) -> {
            Go go = new Go("BOTH", Set.of("xAB"), null, 0);
            Map<Long, Double> rank = Map.of(a, 1.0);
            for (int i = 0; i < 6; i++) {
                Map<Long, Double> next = new HashMap<>(Map.of(a, 0.2));
                for (V v : one.vertices) {
                    for (V u : one.vertices) {
                        if (one.neighbors(u.id, go).contains(v.id)) {
                            next.merge(
                                    v.id,
                                    0.8
                                            * rank.getOrDefault(u.id, 0.0)
                                            / one.neighbors(u.id, go).size(),
                                    Double::sum);
                        }
                    }
                }
                rank = next;
            }
            Map<Long, Double> last = rank;
            String home = one.vertex(a).label;
            for (String keep : List.of("SAME_LABEL", "OTHER_LABEL", "BOTH_LABEL")) {
                Map<?, ?> found = (Map<?, ?>) run(
                                "personalrank",
                                Map.of(
                                        "source",
                                        a,
                                        "label",
                                        "xAB",
                                        "alpha",
                                        "0.8",
                                        "max_depth",
                                        6,
                                        "max_diff",
                                        1e-300,
                                        "with_label",
                                        keep))
                        .value("ranks");
                Map<Long, Double> wanted = new HashMap<>();
                for (V v : one.vertices) {
                    boolean kept = keep.equals("BOTH_LABEL") || keep.equals("SAME_LABEL") == v.label.equals(home);
                    if (kept
                            && v.id != a
                            && last.getOrDefault(v.id, 0.0) > 0
                            && !one.neighbors(a, go).contains(v.id)) {
                        wanted.put(v.id, last.get(v.id));
                    }
                }
                same(found, wanted);
            }

            List<Go> steps = IntStream.range(0, 1 + random.nextInt(3))
                    .mapToObj(i -> go(0))
                    .toList();
            List<Map<Long, Double>> layers = new ArrayList<>(List.of(new HashMap<>(Map.of(a, 1.0))));
            for (Go step : steps) {
                Map<Long, Double> before = layers.getLast();
                Map<Long, Double> now = new HashMap<>(before);
                Map<Long, Set<Long>> to = new HashMap<>();
                before.keySet().forEach(v -> {
                    Set<Long> neighbors = one.neighbors(v, step);
                    neighbors.remove(a);
                    to.put(v, neighbors);
                });
                before.forEach((v, value) -> to.get(v).forEach(w -> {
                    double part = value * 0.85 / to.get(v).size();
                    layers.subList(0, layers.size() - 1).stream()
                            .filter(layer -> layer.containsKey(w))
                            .forEach(layer -> layer.merge(w, part, Double::sum));
                    if (before.containsKey(w)) {
                        now.merge(w, part, Double::sum);
                    }
                }));
                before.putAll(now);
                Map<Long, Double> next = new HashMap<>();
                now.forEach((v, value) -> to.get(v).stream()
                        .filter(w -> layers.stream().noneMatch(layer -> layer.containsKey(w)))
                        .forEach(w -> next.merge(w, value * 0.85 / to.get(v).size(), Double::sum)));
                layers.add(next);
            }
            List<?> found = (List<?>) run(
                            "neighborrank",
                            Map.of(
                                    "source",
                                    a,
                                    "alpha",
                                    0.85,
                                    "steps",
                                    steps.stream()
                                            .map(step -> step.json("labels"))
                                            .toList()))
                    .value("rankslist");
            assertThat(found).hasSameSizeAs(layers);
            for (int i = 0; i < layers.size(); i++) {
                same((Map<?, ?>) found.get(i), layers.get(i));
            }
        });
    }

    private static void same(Map<?, ?> found, Map<Long, Double> wanted) {
        assertThat(found.keySet()).hasSameSizeAs(wanted.keySet());
        wanted.forEach((vertex, score) ->
                assertThat((Double) found.get(vertex)).as("điểm của " + vertex).isEqualTo(score, within(1e-9)));
    }

    @Test
    @DisplayName("ALG-1: tham số sai hoặc vượt giới hạn thì báo lỗi đọc hiểu được")
    void wrong() {
        Map<String, Map<String, Object>> cases = new LinkedHashMap<>();
        cases.put("Chưa nhập 'source'", Map.of());
        cases.put("Không có đỉnh '999999' ở 'source'", Map.of("source", 999999));
        cases.put("'max_depth' phải là số nguyên từ 1 đến 5000", Map.of("source", 1, "max_depth", "abc"));
        cases.put("'direction' không nhận giá trị 'LÊN'", Map.of("source", 1, "direction", "LÊN"));
        cases.put("Chưa khai báo loại cạnh 'zz'", Map.of("source", 1, "label", "zz"));
        cases.put("Chưa khai báo thuộc tính 'zz'", Map.of("source", 1, "properties", Map.of("zz", 1)));
        cases.put("'max_degree' phải lớn hơn 0, hoặc là -1 nếu không giới hạn", Map.of("source", 1, "max_degree", 0));
        cases.forEach((message, params) ->
                assertThatThrownBy(() -> run("kout", params)).as(message).hasMessage(message));
        Small busy = small.stream()
                .filter(one -> one.vertices.stream()
                        .anyMatch(v -> one.neighbors(v.id, new Go("BOTH", Set.of(), null, 0))
                                        .size()
                                > 3))
                .findFirst()
                .orElseThrow();
        long center = busy.vertices.stream()
                .filter(v ->
                        busy.neighbors(v.id, new Go("BOTH", Set.of(), null, 0)).size() > 3)
                .findFirst()
                .orElseThrow()
                .id;
        assertThatThrownBy(() -> run("kneighbor", Map.of("source", center, "max_depth", 3, "capacity", 2)))
                .hasMessageContaining("giới hạn capacity");
        assertThat(list("kneighbor", "found", Map.of("source", center, "max_depth", 3, "capacity", VERTICES)))
                .as("cả đồ thị không có nhiều đỉnh hơn")
                .isNotEmpty();
        assertThat(list("kout", "found", Map.of("source", center, "max_degree", 1)))
                .hasSizeLessThan(2);
        assertThatThrownBy(() -> run("weightedshortestpath", Map.of("source", 0, "target", 0)))
                .hasMessageContaining("hai đỉnh khác nhau");
        assertThatThrownBy(() ->
                        run("advancedPaths", Map.of("sources", Map.of(), "targets", Map.of("ids", List.of(1)))))
                .hasMessageContaining("để chọn đỉnh ở 'sources'");
        assertThatThrownBy(() -> run("personalrank", Map.of("source", 0, "label", "xAA")))
                .hasMessageContaining("phải nối hai loại đỉnh khác nhau");
    }
}

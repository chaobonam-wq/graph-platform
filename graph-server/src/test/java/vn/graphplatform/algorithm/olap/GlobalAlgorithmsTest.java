package vn.graphplatform.algorithm.olap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.algorithm.olap.community.LabelPropagation;
import vn.graphplatform.algorithm.olap.engine.AlgorithmMemory;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.CypherFilter;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithms;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;

/**
 * So từng thuật toán với cách tính thẳng theo định nghĩa. Trong kho là {@link #GRAPHS} đồ thị nhỏ ngẫu nhiên rời nhau
 * và một đồ thị lớn hơn; mỗi lần chạy lọc lấy đúng một đồ thị bằng thuộc tính {@code g}.
 */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class GlobalAlgorithmsTest {
    private static final int GRAPHS = 200;
    private static final int BIG = GRAPHS;
    private static final int FAR = 1000;

    @Autowired
    List<GlobalAlgorithm.Group> groups;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    ExecutionService runner;

    @Autowired
    CypherFilter cypherFilter;

    @Autowired
    GlobalAlgorithms algorithms;

    /** Cạnh, đỉnh tính từ 0. Trọng số âm nghĩa là không ghi. */
    private record E(int from, int to, double weight, int time) {}

    private record Small(int number, int size, List<E> edges) {
        long id(int vertex) {
            return number * 100_000L + vertex;
        }

        int vertex(Object id) {
            return (int) ((long) id - id(0));
        }

        boolean edge(int from, int to) {
            return edges.stream().anyMatch(e -> e.from == from && e.to == to);
        }

        boolean near(int a, int b) {
            return a != b && (edge(a, b) || edge(b, a));
        }

        List<Integer> neighbors(int vertex) {
            return IntStream.range(0, size)
                    .filter(other -> near(vertex, other))
                    .boxed()
                    .toList();
        }

        /** Khoảng cách giữa mọi cặp đỉnh (Floyd–Warshall). */
        int[][] distances(boolean directed) {
            int[][] d = new int[size][size];
            for (int a = 0; a < size; a++) {
                for (int b = 0; b < size; b++) {
                    d[a][b] = a == b ? 0 : (directed ? edge(a, b) : near(a, b)) ? 1 : FAR;
                }
            }
            for (int m = 0; m < size; m++) {
                for (int a = 0; a < size; a++) {
                    for (int b = 0; b < size; b++) {
                        d[a][b] = Math.min(d[a][b], d[a][m] + d[m][b]);
                    }
                }
            }
            return d;
        }

        /** Số đường ngắn nhất giữa mọi cặp đỉnh. */
        double[][] ways(int[][] d) {
            double[][] ways = new double[size][size];
            for (int a = 0; a < size; a++) {
                ways[a][a] = 1;
            }
            for (int length = 1; length < size; length++) {
                for (int a = 0; a < size; a++) {
                    for (int b = 0; b < size; b++) {
                        if (d[a][b] != length) {
                            continue;
                        }
                        for (int m = 0; m < size; m++) {
                            if (d[a][m] == length - 1 && edge(m, b)) {
                                ways[a][b] += ways[a][m];
                            }
                        }
                    }
                }
            }
            return ways;
        }

        /** Mọi đường không lặp đỉnh, không xét chiều nếu {@code directed} là false. */
        void paths(boolean directed, List<Integer> path, Consumer<List<Integer>> found) {
            found.accept(List.copyOf(path));
            for (int next = 0; next < size; next++) {
                if (path.contains(next) || !(directed ? edge(path.getLast(), next) : near(path.getLast(), next))) {
                    continue;
                }
                path.add(next);
                paths(directed, path, found);
                path.removeLast();
            }
        }

        List<List<Integer>> paths(boolean directed) {
            List<List<Integer>> all = new ArrayList<>();
            for (int v = 0; v < size; v++) {
                paths(directed, new ArrayList<>(List.of(v)), all::add);
            }
            return all;
        }
    }

    private final long seed = System.nanoTime();
    private final Random random = new Random(seed);
    private final List<Small> small = new ArrayList<>();
    private Graph graph;

    @BeforeAll
    void fill() {
        graph = lifecycle.create(
                "DEFAULT", "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        schemas.run(graph, """
                schema.propertyKey('g').asInt().create();
                schema.propertyKey('n').asInt().create();
                schema.propertyKey('k').asInt().create();
                schema.propertyKey('w').asDouble().create();
                schema.propertyKey('t').asInt().create();
                schema.propertyKey('at').asDate().create();
                schema.propertyKey('note').asText().create();
                schema.vertexLabel('v').useCustomizeNumberId().properties('g', 'n').create();
                schema.edgeLabel('e').link('v', 'v').multiTimes().properties('g', 'k', 'w', 't', 'at', 'note').sortKeys('k')
                      .nullableKeys('w', 'at', 'note').create();
                schema.indexLabel('vg').onV('v').by('g').secondary().create();
                schema.indexLabel('eg').onE('e').by('g').secondary().create();
                """);
        for (int g = 0; g < GRAPHS; g++) {
            small.add(random(g, 1 + random.nextInt(7), random.nextInt(15)));
        }
        small.add(random(BIG, 1500, 6000));
        small.forEach(this::save);
    }

    private Small random(int number, int size, int count) {
        List<E> edges = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            edges.add(new E(
                    random.nextInt(size),
                    random.nextInt(size),
                    random.nextInt(4) == 0 ? -1 : random.nextInt(5),
                    random.nextInt(6)));
        }
        return new Small(number, size, edges);
    }

    private void save(Small one) {
        data.write(graph, editor -> {
            for (int v = 0; v < one.size; v++) {
                editor.addVertex("v", one.id(v), Map.of("g", one.number, "n", v));
            }
            for (int k = 0; k < one.edges.size(); k++) {
                E e = one.edges.get(k);
                Map<String, Object> properties = new HashMap<>(Map.of(
                        "g", one.number, "k", k, "t", e.time, "at", "2026-01-0%d 00:00:00".formatted(e.time + 1)));
                if (e.weight >= 0) {
                    properties.put("w", e.weight);
                }
                editor.addEdge("e", one.id(e.from), one.id(e.to), properties);
            }
            return null;
        });
    }

    private static Map<String, Object> params(Small one, Object... more) {
        Map<String, Object> params = new HashMap<>(
                Map.of("filter.vertex_expr", "n.g = " + one.number, "filter.edge_expr", "r.g = " + one.number));
        for (int i = 0; i < more.length; i += 2) {
            params.put((String) more[i], more[i + 1]);
        }
        return params;
    }

    /** Các dòng theo đúng thứ tự, và phần tóm tắt. */
    private record Answer(List<Row> rows, Map<String, Object> summary) {
        Map<Integer, Object> byVertex(Small one) {
            Map<Integer, Object> values = new TreeMap<>();
            rows.forEach(row -> assertThat(values.put(one.vertex(row.vertex()), row.value()))
                    .as("mỗi đỉnh một dòng")
                    .isNull());
            return values;
        }

        /** Giá trị phải là danh sách ID. */
        List<List<Integer>> lists(Small one) {
            return rows.stream()
                    .map(row ->
                            ((List<?>) row.value()).stream().map(one::vertex).toList())
                    .toList();
        }
    }

    private Answer run(String name, Small one, Object... params) {
        return algorithms.run(graph, name, params(one, params), percent -> {}, algorithmOutcome -> {
            List<Row> rows = new ArrayList<>();
            algorithmOutcome.rows().forEachRemaining(rows::add);
            return new Answer(rows, algorithmOutcome.summary());
        });
    }

    private void each(Consumer<Small> check) {
        for (Small one : small.subList(0, GRAPHS)) {
            try {
                check.accept(one);
            } catch (AssertionError | RuntimeException e) {
                throw new AssertionError("seed %d, đồ thị %s".formatted(seed, one), e);
            }
        }
    }

    private static Map<Integer, Object> map(Small one, ToDoubleFunction<Integer> value, boolean whole) {
        Map<Integer, Object> map = new TreeMap<>();
        for (int v = 0; v < one.size; v++) {
            double number = value.applyAsDouble(v);
            if (!Double.isNaN(number)) {
                map.put(v, whole ? (Object) (long) number : (Object) number);
            }
        }
        return map;
    }

    private static void near(Map<Integer, Object> real, Map<Integer, Object> expected) {
        assertThat(real.keySet()).isEqualTo(expected.keySet());
        real.forEach((v, value) ->
                assertThat((double) value).as("đỉnh %d", v).isCloseTo((double) expected.get(v), within(1e-7)));
    }

    private static void ordered(Answer answer, boolean largeFirst) {
        List<Double> values = answer.rows.stream()
                .map(row -> ((Number) row.value()).doubleValue())
                .toList();
        assertThat(values)
                .isSortedAccordingTo(
                        largeFirst ? Comparator.<Double>reverseOrder() : Comparator.<Double>naturalOrder());
    }

    @Test
    @DisplayName("PageRank và PageRank cá nhân bằng nghiệm của hệ phương trình")
    void pageRank() {
        each(one -> {
            for (int source : new int[] {-1, random.nextInt(one.size)}) {
                double damping = 0.5 + random.nextInt(5) / 10.0;
                String name = source < 0 ? "pagerank" : "ppr";
                Answer answer = run(
                        name,
                        one,
                        name + ".damping",
                        damping,
                        name + ".diff_threshold",
                        1e-12,
                        "compute.max_step",
                        1000,
                        "ppr.source",
                        one.id(Math.max(0, source)));
                double[] home = new double[one.size];
                if (source < 0) {
                    Arrays.fill(home, 1.0 / one.size);
                } else {
                    home[source] = 1;
                }
                // (I - M) r = (1 - damping) home, trong đó M là bước đi theo cạnh hoặc nhảy khi hết đường.
                double[][] rows = new double[one.size][one.size + 1];
                for (int v = 0; v < one.size; v++) {
                    rows[v][v] = 1;
                    rows[v][one.size] = (1 - damping) * home[v];
                    for (int u = 0; u < one.size; u++) {
                        int from = u;
                        int to = v;
                        long degree =
                                one.edges.stream().filter(e -> e.from == from).count();
                        long there = one.edges.stream()
                                .filter(e -> e.from == from && e.to == to)
                                .count();
                        rows[v][u] -= damping * (degree == 0 ? home[v] : (double) there / degree);
                    }
                }
                double[] solution = solve(rows);
                near(answer.byVertex(one), map(one, v -> solution[v], false));
                ordered(answer, true);
                assertThat(answer.summary).containsEntry("converged", true);
            }
        });
    }

    private static double[] solve(double[][] rows) {
        int n = rows.length;
        for (int i = 0; i < n; i++) {
            int pivot = i;
            for (int j = i; j < n; j++) {
                if (Math.abs(rows[j][i]) > Math.abs(rows[pivot][i])) {
                    pivot = j;
                }
            }
            double[] kept = rows[i];
            rows[i] = rows[pivot];
            rows[pivot] = kept;
            for (int j = 0; j < n; j++) {
                if (j == i) {
                    continue;
                }
                double factor = rows[j][i] / rows[i][i];
                for (int k = i; k <= n; k++) {
                    rows[j][k] -= factor * rows[i][k];
                }
            }
        }
        return IntStream.range(0, n).mapToDouble(i -> rows[i][n] / rows[i][i]).toArray();
    }

    @Test
    @DisplayName("Khoảng cách từ một đỉnh, theo mọi chiều, và tầng của từng đỉnh")
    void distances() {
        each(one -> {
            int source = random.nextInt(one.size);
            int[][] out = one.distances(true);
            int[][] both = one.distances(false);
            Answer answer = run("sssp", one, "sssp.source", one.id(source));
            assertThat(answer.byVertex(one))
                    .isEqualTo(map(one, v -> out[source][v] >= FAR ? Double.NaN : out[source][v], true));
            ordered(answer, false);
            int most = 1 + random.nextInt(3);
            for (String direction : List.of("out", "in", "both")) {
                assertThat(run(
                                        "kout",
                                        one,
                                        "kout.source",
                                        one.id(source),
                                        "kout.direction",
                                        direction,
                                        "compute.max_step",
                                        most)
                                .byVertex(one))
                        .isEqualTo(map(
                                one,
                                v -> {
                                    int distance = direction.equals("out")
                                            ? out[source][v]
                                            : direction.equals("in") ? out[v][source] : both[source][v];
                                    return distance > most ? Double.NaN : distance;
                                },
                                true));
            }
            assertThat(run("depth", one).byVertex(one))
                    .isEqualTo(map(
                            one,
                            v -> {
                                int first = IntStream.range(0, one.size)
                                        .filter(u -> both[v][u] < FAR)
                                        .min()
                                        .orElseThrow();
                                int edge = IntStream.range(0, one.size)
                                        .filter(u -> both[first][u] < FAR)
                                        .boxed()
                                        .max(Comparator.<Integer>comparingInt(u -> both[first][u])
                                                .thenComparing(Comparator.reverseOrder()))
                                        .orElseThrow();
                                return 1 + both[edge][v];
                            },
                            true));
        });
    }

    @Test
    @DisplayName("Năm cách đo đỉnh trung tâm")
    void centrality() {
        each(one -> {
            for (String direction : List.of("out", "in", "both")) {
                assertThat(run("degree", one, "degree.direction", direction).byVertex(one))
                        .isEqualTo(map(
                                one,
                                v -> one.edges.stream()
                                        .mapToInt(e -> (e.from == v && !direction.equals("in") ? 1 : 0)
                                                + (e.to == v && !direction.equals("out") ? 1 : 0))
                                        .sum(),
                                true));
            }
            int[][] d = one.distances(true);
            for (boolean improved : new boolean[] {true, false}) {
                Answer answer = run("closeness_centrality", one, "closeness_centrality.wf_improved", improved);
                near(
                        answer.byVertex(one),
                        map(
                                one,
                                v -> {
                                    int[] near = IntStream.range(0, one.size)
                                            .filter(u -> u != v && d[u][v] < FAR)
                                            .map(u -> d[u][v])
                                            .toArray();
                                    if (near.length == 0) {
                                        return 0;
                                    }
                                    return (double) near.length
                                            / IntStream.of(near).sum()
                                            * (improved ? (double) near.length / (one.size - 1) : 1);
                                },
                                false));
                ordered(answer, true);
            }
            double[][] ways = one.ways(d);
            for (boolean endpoints : new boolean[] {false, true}) {
                double pairs = endpoints ? one.size * (one.size - 1) : (one.size - 1) * (one.size - 2);
                near(
                        run("betweenness_centrality", one, "betweenness_centrality.use_endpoint", endpoints)
                                .byVertex(one),
                        map(
                                one,
                                v -> {
                                    double sum = 0;
                                    for (int a = 0; a < one.size; a++) {
                                        for (int b = 0; b < one.size; b++) {
                                            if (a == b || d[a][b] >= FAR || !endpoints && (v == a || v == b)) {
                                                continue;
                                            }
                                            if (d[a][v] + d[v][b] == d[a][b]) {
                                                sum += ways[a][v] * ways[v][b] / ways[a][b];
                                            }
                                        }
                                    }
                                    return pairs <= 0 ? 0 : sum / pairs;
                                },
                                false));
            }
            near(
                    run("stress_centrality", one).byVertex(one),
                    map(
                            one,
                            v -> {
                                double sum = 0;
                                for (int a = 0; a < one.size; a++) {
                                    for (int b = 0; b < one.size; b++) {
                                        if (a != b
                                                && v != a
                                                && v != b
                                                && d[a][b] < FAR
                                                && d[a][v] + d[v][b] == d[a][b]) {
                                            sum += ways[a][v] * ways[v][b];
                                        }
                                    }
                                }
                                return sum;
                            },
                            false));
            for (String direction : List.of("out", "in", "both")) {
                double[] score = IntStream.range(0, one.size)
                        .mapToDouble(v -> 1 / Math.sqrt(one.size))
                        .toArray();
                for (int step = 0; step < 7; step++) {
                    double[] now = score;
                    double[] next = IntStream.range(0, one.size)
                            .mapToDouble(v -> now[v]
                                    + one.edges.stream()
                                            .mapToDouble(e -> (e.from == v && !direction.equals("in") ? now[e.to] : 0)
                                                    + (e.to == v && !direction.equals("out") ? now[e.from] : 0))
                                            .sum())
                            .toArray();
                    double length =
                            Math.sqrt(Arrays.stream(next).map(x -> x * x).sum());
                    score = Arrays.stream(next).map(x -> x / length).toArray();
                }
                double[] wanted = score;
                near(
                        run(
                                        "eigenvector_centrality",
                                        one,
                                        "eigenvector_centrality.direction",
                                        direction,
                                        "compute.max_step",
                                        7,
                                        "eigenvector_centrality.diff_threshold",
                                        1e-300)
                                .byVertex(one),
                        map(one, v -> wanted[v], false));
            }
        });
    }

    @Test
    @DisplayName("Eigenvector hội tụ về đúng vector riêng của ma trận kề")
    void eigenvector() {
        each(one -> {
            Map<Integer, Object> score = run(
                            "eigenvector_centrality",
                            one,
                            "eigenvector_centrality.direction",
                            "both",
                            "compute.max_step",
                            10_000,
                            "eigenvector_centrality.diff_threshold",
                            1e-14)
                    .byVertex(one);
            double[] x =
                    score.values().stream().mapToDouble(value -> (double) value).toArray();
            double[] ax = IntStream.range(0, one.size)
                    .mapToDouble(v -> one.edges.stream()
                            .mapToDouble(e -> (e.from == v ? x[e.to] : 0) + (e.to == v ? x[e.from] : 0))
                            .sum())
                    .toArray();
            double value =
                    IntStream.range(0, one.size).mapToDouble(v -> x[v] * ax[v]).sum();
            for (int v = 0; v < one.size; v++) {
                assertThat(ax[v]).as("A·x = λ·x ở đỉnh %d", v).isCloseTo(value * x[v], within(1e-4));
            }
        });
    }

    /** Nhóm phải mang tên đỉnh đầu tiên của nó, nhóm đông đứng trước. */
    private static void groups(Small one, Answer answer, ToDoubleFunction<Integer> leader) {
        Map<Integer, Object> expected = new TreeMap<>();
        Map<String, Integer> sizes = new HashMap<>();
        for (int v = 0; v < one.size; v++) {
            String name = Long.toString(one.id((int) leader.applyAsDouble(v)));
            expected.put(v, name);
            sizes.merge(name, 1, Integer::sum);
        }
        assertThat(answer.byVertex(one)).isEqualTo(expected);
        assertThat(answer.rows.stream()
                        .map(row -> sizes.get((String) row.value()))
                        .toList())
                .isSortedAccordingTo(Comparator.reverseOrder());
        assertThat(answer.summary)
                .containsEntry("groups", sizes.size())
                .containsEntry("largest", Collections.max(sizes.values()));
    }

    @Test
    @DisplayName("Các phần liền nhau, có và không xét chiều cạnh")
    void components() {
        each(one -> {
            int[][] out = one.distances(true);
            int[][] both = one.distances(false);
            groups(
                    one,
                    run("wcc", one),
                    v -> IntStream.range(0, one.size)
                            .filter(u -> both[u][v] < FAR)
                            .min()
                            .orElseThrow());
            groups(
                    one,
                    run("scc", one),
                    v -> IntStream.range(0, one.size)
                            .filter(u -> out[u][v] < FAR && out[v][u] < FAR)
                            .min()
                            .orElseThrow());
        });
    }

    private static List<Integer> touching(Small one, int v) {
        List<Integer> others = new ArrayList<>();
        for (E e : one.edges) {
            if (e.from == v && e.to != v) {
                others.add(e.to);
            }
            if (e.to == v && e.from != v) {
                others.add(e.from);
            }
        }
        return others;
    }

    private static List<Integer> popular(int vertex, List<Integer> labels) {
        Map<Integer, Long> votes = new TreeMap<>();
        labels.forEach(label -> votes.merge(label, 1L, Long::sum));
        return votes.keySet().stream()
                .sorted(Comparator.<Integer>comparingLong(label -> -votes.get(label))
                        .thenComparingLong(label -> LabelPropagation.lot(label, vertex)))
                .toList();
    }

    @Test
    @DisplayName("Lan nhãn: dừng khi đỉnh nào cũng đang giữ một nhãn phổ biến nhất quanh nó")
    void labels() {
        each(one -> {
            Answer answer = run("lpa", one, "compute.max_step", 100);
            Map<Integer, Object> label = answer.byVertex(one);
            assertThat(answer.summary).containsEntry("converged", true);
            for (int v = 0; v < one.size; v++) {
                List<Object> around = touching(one, v).stream().map(label::get).toList();
                long own = Collections.frequency(around, label.get(v));
                assertThat(around).allMatch(other -> Collections.frequency(around, other) <= own);
            }

            int steps = 1 + random.nextInt(8);
            int most = 1 + random.nextInt(3);
            List<List<Integer>> memory = new ArrayList<>();
            for (int v = 0; v < one.size; v++) {
                memory.add(new ArrayList<>(List.of(v)));
            }
            for (int step = 0; step < steps; step++) {
                List<Integer> said = IntStream.range(0, one.size)
                        .mapToObj(v -> popular(v, memory.get(v)).getFirst())
                        .toList();
                for (int v = 0; v < one.size; v++) {
                    List<Integer> heard =
                            touching(one, v).stream().map(said::get).toList();
                    memory.get(v).add(heard.isEmpty() ? v : popular(v, heard).getFirst());
                }
            }
            Map<Integer, Object> expected = new TreeMap<>();
            for (int v = 0; v < one.size; v++) {
                expected.put(
                        v,
                        popular(v, memory.get(v)).stream()
                                .limit(most)
                                .map(one::id)
                                .toList());
            }
            assertThat(run("slpa", one, "compute.max_step", steps, "slpa.k", most)
                            .byVertex(one))
                    .isEqualTo(expected);
        });
    }

    /** Modularity tính thẳng từ định nghĩa: xét từng cặp đỉnh cùng nhóm. */
    private static double modularity(Small one, boolean weighted, double resolution, int[] group) {
        double[][] weight = new double[one.size][one.size];
        for (E e : one.edges) {
            double w = weighted && e.weight >= 0 ? e.weight : 1;
            weight[e.from][e.to] += w;
            weight[e.to][e.from] += w;
        }
        double[] strength = Arrays.stream(weight)
                .mapToDouble(row -> Arrays.stream(row).sum())
                .toArray();
        double total = Arrays.stream(strength).sum();
        double sum = 0;
        for (int a = 0; a < one.size; a++) {
            for (int b = 0; b < one.size; b++) {
                if (total > 0 && group[a] == group[b]) {
                    sum += weight[a][b] / total - resolution * strength[a] * strength[b] / total / total;
                }
            }
        }
        return sum;
    }

    private static double best(Small one, boolean weighted, double resolution, int[] group, int at, int used) {
        if (at == one.size) {
            return modularity(one, weighted, resolution, group);
        }
        double best = Double.NEGATIVE_INFINITY;
        for (int g = 0; g <= used; g++) {
            group[at] = g;
            best = Math.max(best, best(one, weighted, resolution, group, at + 1, Math.max(used, g + 1)));
        }
        return best;
    }

    @Test
    @DisplayName("Louvain: không tệ hơn để riêng từng đỉnh, không vượt cách chia tốt "
            + "nhất, và gần như luôn sát cách tốt nhất")
    void louvain() {
        double[] lost = {0};
        each(one -> {
            boolean weighted = random.nextBoolean();
            double resolution = random.nextBoolean() ? 1 : 0.5 + random.nextInt(3);
            Answer answer = weighted
                    ? run("louvain", one, "louvain.resolution", resolution, "louvain.edge_weight_property", "w")
                    : run("louvain", one, "louvain.resolution", resolution);
            Map<Integer, Object> names = answer.byVertex(one);
            int[] group = IntStream.range(0, one.size)
                    .map(v -> Integer.parseInt(names.get(v).toString()) % 100_000)
                    .toArray();
            double real = modularity(one, weighted, resolution, group);
            assertThat((double) answer.summary.get("modularity")).isCloseTo(real, within(1e-9));
            assertThat(real)
                    .isGreaterThanOrEqualTo(modularity(
                                    one,
                                    weighted,
                                    resolution,
                                    IntStream.range(0, one.size).toArray())
                            - 1e-9);
            double best = best(one, weighted, resolution, new int[one.size], 0, 0);
            assertThat(real).isLessThanOrEqualTo(best + 1e-9);
            lost[0] += best - real;
        });
        assertThat(lost[0] / GRAPHS)
                .as("trung bình kém cách tốt nhất bao nhiêu, seed %d", seed)
                .isLessThan(0.02);
    }

    @Test
    @DisplayName("Leiden: như Louvain, mà nhóm nào cũng liền một mảng")
    void leiden() {
        double[] lost = {0};
        each(one -> {
            boolean weighted = random.nextBoolean();
            double resolution = random.nextBoolean() ? 1 : 0.5 + random.nextInt(3);
            Answer answer = run(
                    "leiden",
                    one,
                    "leiden.resolution",
                    resolution,
                    weighted ? "leiden.edge_weight_property" : "không dùng",
                    "w",
                    "compute.max_step",
                    random.nextBoolean() ? 1 : 10);
            int[] group = groupsOf(one, answer);
            double real = modularity(one, weighted, resolution, group);
            assertThat((double) answer.summary.get("modularity")).isCloseTo(real, within(1e-9));
            assertThat(real)
                    .isGreaterThanOrEqualTo(modularity(
                                    one,
                                    weighted,
                                    resolution,
                                    IntStream.range(0, one.size).toArray())
                            - 1e-9);
            connected(one, group);
            lost[0] += best(one, weighted, resolution, new int[one.size], 0, 0) - real;
        });
        assertThat(lost[0] / GRAPHS)
                .as("trung bình kém cách tốt nhất bao nhiêu, seed %d", seed)
                .isBetween(-1e-9, 0.02);

        Small big = small.get(BIG);
        Answer leiden = run("leiden", big);
        connected(big, groupsOf(big, leiden));
        assertThat((double) leiden.summary.get("modularity"))
                .isGreaterThan((double) run("louvain", big).summary.get("modularity") - 0.02);
    }

    private static int[] groupsOf(Small one, Answer answer) {
        Map<Integer, Object> names = answer.byVertex(one);
        return IntStream.range(0, one.size)
                .map(v -> one.vertex(Long.parseLong(names.get(v).toString())))
                .toArray();
    }

    private static void connected(Small one, int[] group) {
        Map<Integer, List<Integer>> near = new HashMap<>();
        for (E e : one.edges) {
            if (group[e.from] != group[e.to]) {
                continue;
            }
            near.computeIfAbsent(e.from, v -> new ArrayList<>()).add(e.to);
            near.computeIfAbsent(e.to, v -> new ArrayList<>()).add(e.from);
        }
        Set<Integer> met = new HashSet<>();
        for (int v = 0; v < one.size; v++) {
            // Nhóm mang tên đỉnh đứng đầu, nên đi từ đỉnh đó phải gặp cả nhóm.
            if (group[v] != v) {
                continue;
            }
            List<Integer> queue = new ArrayList<>(List.of(v));
            met.add(v);
            for (int at = 0; at < queue.size(); at++) {
                for (int next : near.getOrDefault(queue.get(at), List.of())) {
                    if (met.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        assertThat(met).as("mọi đỉnh đều tới được từ đỉnh đứng đầu nhóm").hasSize(one.size);
    }

    @Test
    @DisplayName("HITS hội tụ về vector riêng của AᵀA và AAᵀ")
    void hits() {
        each(one -> {
            double[][] scores = new double[2][];
            for (int kind = 0; kind < 2; kind++) {
                Answer answer = run(
                        "hits",
                        one,
                        "hits.score",
                        kind == 0 ? "authority" : "hub",
                        "compute.max_step",
                        10_000,
                        "hits.diff_threshold",
                        1e-13);
                ordered(answer, true);
                scores[kind] = answer.byVertex(one).values().stream()
                        .mapToDouble(value -> (double) value)
                        .toArray();
            }
            double[] pulled = IntStream.range(0, one.size)
                    .mapToDouble(v -> one.edges.stream()
                            .filter(e -> e.to == v)
                            .mapToDouble(e -> scores[1][e.from])
                            .sum())
                    .toArray();
            double[] pushed = IntStream.range(0, one.size)
                    .mapToDouble(v -> one.edges.stream()
                            .filter(e -> e.from == v)
                            .mapToDouble(e -> scores[0][e.to])
                            .sum())
                    .toArray();
            // Hai điểm sinh ra nhau, chỉ khác nhau một hệ số chung.
            double scale = Math.sqrt(Arrays.stream(pulled).map(x -> x * x).sum());
            assertThat(Math.sqrt(Arrays.stream(pushed).map(x -> x * x).sum())).isCloseTo(scale, within(1e-4));
            for (int v = 0; v < one.size; v++) {
                assertThat(pulled[v]).as("nguồn tin, đỉnh %d", v).isCloseTo(scale * scores[0][v], within(1e-4));
                assertThat(pushed[v]).as("trang chỉ dẫn, đỉnh %d", v).isCloseTo(scale * scores[1][v], within(1e-4));
            }
        });
    }

    /** Số mảng của đồ thị sau khi bỏ một đỉnh hoặc một cạnh. */
    private static long pieces(Small one, int withoutVertex, int withoutEdge) {
        List<E> edges = new ArrayList<>();
        for (int k = 0; k < one.edges.size(); k++) {
            E e = one.edges.get(k);
            if (k != withoutEdge && e.from != withoutVertex && e.to != withoutVertex) {
                edges.add(e);
            }
        }
        int[][] d = new Small(one.number, one.size, edges).distances(false);
        return IntStream.range(0, one.size)
                .filter(v ->
                        v != withoutVertex && IntStream.range(0, v).noneMatch(u -> u != withoutVertex && d[u][v] < FAR))
                .count();
    }

    @Test
    @DisplayName("Đỉnh và cạnh mà bỏ đi thì đồ thị đứt")
    void cuts() {
        each(one -> {
            long whole = pieces(one, -1, -1);
            Answer vertices = run("articulation_points", one);
            assertThat(vertices.byVertex(one))
                    .isEqualTo(map(
                            one,
                            v -> {
                                long parts = pieces(one, v, -1) - whole + 1;
                                return parts < 2 ? Double.NaN : parts;
                            },
                            true));
            Set<Set<Integer>> expected = new HashSet<>();
            for (int k = 0; k < one.edges.size(); k++) {
                if (pieces(one, -1, k) > whole) {
                    expected.add(Set.of(one.edges.get(k).from, one.edges.get(k).to));
                }
            }
            Answer edges = run("bridges", one);
            assertThat(edges.lists(one).stream().map(HashSet::new))
                    .containsExactlyInAnyOrderElementsOf(
                            expected.stream().map(HashSet::new).toList());
            assertThat(edges.summary).containsEntry("found", expected.size());
        });
    }

    @Test
    @DisplayName("Bộ khung nhẹ nhất: đủ nối mọi đỉnh vốn nối được, và không bộ khung nào nhẹ hơn")
    void spanningTree() {
        each(one -> {
            boolean largest = random.nextBoolean();
            Answer answer = run(
                    "minimum_spanning_tree",
                    one,
                    "spanning_tree.weight_property",
                    "w",
                    "spanning_tree.largest",
                    largest);
            List<E> usable = one.edges.stream().filter(e -> e.weight >= 0).toList();
            // Prim: từ một đỉnh, mỗi lần lấy cạnh nhẹ nhất nối ra ngoài.
            Set<Integer> inside = new HashSet<>();
            double total = 0;
            int count = 0;
            for (int start = 0; start < one.size; start++) {
                if (!inside.add(start)) {
                    continue;
                }
                Set<Integer> tree = new HashSet<>(Set.of(start));
                while (true) {
                    E next = usable.stream()
                            .filter(e -> tree.contains(e.from) != tree.contains(e.to))
                            .min(Comparator.comparingDouble(e -> largest ? -e.weight : e.weight))
                            .orElse(null);
                    if (next == null) {
                        break;
                    }
                    tree.add(next.from);
                    tree.add(next.to);
                    total += next.weight;
                    count++;
                }
                inside.addAll(tree);
            }
            assertThat((double) answer.summary.get("weight")).isCloseTo(total, within(1e-9));
            assertThat(answer.summary)
                    .containsEntry("edges", count)
                    .containsEntry("skipped", one.edges.size() - usable.size());
            List<E> kept = answer.lists(one).stream()
                    .map(ends -> new E(ends.getFirst(), ends.getLast(), 1, 0))
                    .toList();
            assertThat(kept).hasSize(count).allMatch(e -> one.edge(e.from, e.to));
            assertThat(pieces(new Small(one.number, one.size, kept), -1, -1))
                    .isEqualTo(pieces(new Small(one.number, one.size, usable), -1, -1));
        });
    }

    @Test
    @DisplayName("Những đỉnh có hàng xóm giống nhau nhất")
    void similarities() {
        each(one -> {
            boolean jaccard = random.nextBoolean();
            String name = jaccard ? "node_similarity" : "fusiform_similarity";
            String direction = List.of("out", "in", "both").get(random.nextInt(3));
            int least = 1 + random.nextInt(3);
            int busy = 2 + random.nextInt(5);
            int top = 1 + random.nextInt(4);
            double enough = List.of(0.2, 0.5, 1.0).get(random.nextInt(3));
            List<Set<Integer>> near = IntStream.range(0, one.size)
                    .<Set<Integer>>mapToObj(v -> new HashSet<>(IntStream.range(0, one.size)
                            .filter(u -> u != v
                                    && linked(one, direction, v, u)
                                    && IntStream.range(0, one.size)
                                                    .filter(x -> x != u && linked(one, direction, x, u))
                                                    .count()
                                            <= busy)
                            .boxed()
                            .toList()))
                    .toList();
            Map<Integer, List<Integer>> expected = new HashMap<>();
            for (int v = 0; v < one.size; v++) {
                Map<Integer, Double> scores = new TreeMap<>();
                for (int u = 0; u < one.size; u++) {
                    Set<Integer> common = new HashSet<>(near.get(v));
                    common.retainAll(near.get(u));
                    if (u == v
                            || common.isEmpty()
                            || near.get(v).size() < least
                            || near.get(u).size() < least) {
                        continue;
                    }
                    double score = (double) common.size()
                            / (jaccard
                                    ? near.get(v).size() + near.get(u).size() - common.size()
                                    : near.get(v).size());
                    if (score >= enough) {
                        scores.put(u, score);
                    }
                }
                if (!scores.isEmpty()) {
                    expected.put(
                            v,
                            scores.keySet().stream()
                                    .sorted(Comparator.<Integer>comparingDouble(u -> -scores.get(u))
                                            .thenComparingInt(u -> u))
                                    .limit(top)
                                    .toList());
                }
            }
            Answer answer = run(
                    name,
                    one,
                    name + ".direction",
                    direction,
                    name + ".min_neighbors",
                    least,
                    name + ".alpha",
                    enough,
                    name + ".top",
                    top,
                    name + ".skip_degree",
                    busy);
            Map<Integer, List<Integer>> real = new HashMap<>();
            answer.rows.forEach(row -> real.put(
                    one.vertex(row.vertex()),
                    ((List<?>) row.value()).stream().map(one::vertex).toList()));
            assertThat(real).isEqualTo(expected);
        });
    }

    private static boolean linked(Small one, String direction, int from, int to) {
        return !direction.equals("in") && one.edge(from, to) || !direction.equals("out") && one.edge(to, from);
    }

    @Test
    @DisplayName(
            "Đường đi ngẫu nhiên chỉ đi theo cạnh, dừng khi hết đường, và cạnh nặng được chọn nhiều hơn đúng tỷ lệ")
    void walks() {
        each(one -> {
            Answer answer = run(
                    "random_walk",
                    one,
                    "random_walk.per_vertex",
                    3,
                    "random_walk.length",
                    5,
                    "random_walk.weight_property",
                    "w",
                    "random_walk.return_factor",
                    0.5,
                    "random_walk.inout_factor",
                    2);
            assertThat(answer.rows).hasSize(3 * one.size);
            for (List<Integer> path : answer.lists(one)) {
                for (int i = 1; i < path.size(); i++) {
                    int from = path.get(i - 1);
                    int to = path.get(i);
                    assertThat(one.edges).anyMatch(e -> e.from == from && e.to == to && e.weight != 0);
                }
                if (path.size() < 6) {
                    assertThat(one.edges).noneMatch(e -> e.from == path.getLast() && e.weight != 0);
                }
            }
        });
        // Từ đỉnh 0: 3 phần sang 1, 1 phần sang 2. Tới 1 rồi thì quay về 0 (chia cho 4), sang 2 là hàng xóm của 0, hoặc
        // sang 3 ở xa (chia cho 0,5).
        Small one = new Small(
                BIG + 2,
                4,
                List.of(new E(0, 1, 3, 0), new E(0, 2, 1, 0), new E(1, 0, 1, 0), new E(1, 2, 1, 0), new E(1, 3, 1, 0)));
        save(one);
        List<List<Integer>> paths = run(
                        "random_walk",
                        one,
                        "random_walk.per_vertex",
                        1000,
                        "random_walk.length",
                        2,
                        "random_walk.weight_property",
                        "w",
                        "random_walk.return_factor",
                        4,
                        "random_walk.inout_factor",
                        0.5)
                .lists(one)
                .subList(0, 1000);
        List<List<Integer>> through =
                paths.stream().filter(path -> path.get(1) == 1).toList();
        assertThat((double) through.size() / 1000).isCloseTo(0.75, within(0.06));
        for (Map.Entry<Integer, Double> chance : Map.of(0, 0.25, 2, 1.0, 3, 2.0).entrySet()) {
            assertThat((double) through.stream()
                                    .filter(path -> path.get(2).equals(chance.getKey()))
                                    .count()
                            / through.size())
                    .isCloseTo(chance.getValue() / 3.25, within(0.07));
        }
    }

    @Test
    @DisplayName("Đường đi ngẫu nhiên từ hai đỉnh khác nhau không cùng rẽ một phía")
    void walksDiffer() {
        // 40 đỉnh, đỉnh nào cũng có đúng hai lối đi bằng nhau. Mỗi đỉnh đi một lượt thì khoảng một nửa rẽ mỗi bên.
        List<E> edges = new ArrayList<>();
        for (int v = 0; v < 40; v++) {
            edges.add(new E(v, 40, 1, 0));
            edges.add(new E(v, 41, 1, 0));
        }
        Small one = new Small(BIG + 3, 42, edges);
        save(one);
        List<List<Integer>> paths = run("random_walk", one, "random_walk.per_vertex", 1, "random_walk.length", 1)
                .lists(one);
        assertThat(paths.stream()
                        .filter(path -> path.size() == 2 && path.get(1) == 40)
                        .count())
                .isBetween(8L, 32L);
    }

    @Test
    @DisplayName("Các con số chung về cả đồ thị")
    void overview() {
        each(one -> {
            Answer answer = run("subgraph_stat", one);
            assertThat(answer.byVertex(one))
                    .isEqualTo(map(one, v -> one.neighbors(v).size(), true));
            double degrees = IntStream.range(0, one.size)
                    .map(v -> one.neighbors(v).size())
                    .sum();
            double corners = IntStream.range(0, one.size)
                    .mapToDouble(
                            v -> one.neighbors(v).size() * (one.neighbors(v).size() - 1) / 2.0)
                    .sum();
            long triangles = (long) run("triangle_count", one).summary.get("triangles");
            assertThat(answer.summary)
                    .containsEntry("vertices", one.size)
                    .containsEntry("edges", one.edges.size())
                    .containsEntry("triangles", triangles)
                    .containsEntry("groups", pieces(one, -1, -1))
                    .containsEntry("largest", run("wcc", one).summary.get("largest"))
                    .containsEntry(
                            "isolated",
                            IntStream.range(0, one.size)
                                    .filter(v -> one.neighbors(v).isEmpty())
                                    .count());
            assertThat((double) answer.summary.get("average_degree")).isCloseTo(degrees / one.size, within(1e-9));
            assertThat((double) answer.summary.get("transitivity"))
                    .isCloseTo(corners == 0 ? 0 : 3 * triangles / corners, within(1e-9));
        });
    }

    @Test
    @DisplayName("Đếm từng loại đỉnh, loại cạnh")
    void counts() {
        long vertices = small.stream().mapToLong(one -> one.size).sum();
        assertThat((long) algorithms
                        .run(graph, "vertex_count", Map.of(), percent -> {}, AlgorithmOutcome::summary)
                        .get("v"))
                .isGreaterThanOrEqualTo(vertices);
        Map<String, Object> edges =
                algorithms.run(graph, "edge_count", Map.of(), percent -> {}, AlgorithmOutcome::summary);
        assertThat(edges.get("*")).isEqualTo(edges.get("e"));
    }

    @Test
    @DisplayName("Tam giác, hệ số cụm, phần lõi và độ giống nhau")
    void triangles() {
        each(one -> {
            ToDoubleFunction<Integer> count = v -> {
                List<Integer> near = one.neighbors(v);
                return near.stream()
                        .mapToLong(a -> near.stream()
                                .filter(b -> a < b && one.near(a, b))
                                .count())
                        .sum();
            };
            Answer answer = run("triangle_count", one);
            assertThat(answer.byVertex(one)).isEqualTo(map(one, count, true));
            assertThat((long) answer.summary.get("triangles") * 3).isEqualTo((long) IntStream.range(0, one.size)
                    .mapToDouble(count::applyAsDouble)
                    .sum());
            near(
                    run("clustering_coefficient", one).byVertex(one),
                    map(
                            one,
                            v -> {
                                int degree = one.neighbors(v).size();
                                return degree < 2 ? 0 : count.applyAsDouble(v) / (degree * (degree - 1) / 2.0);
                            },
                            false));

            int least = 1 + random.nextInt(3);
            Set<Integer> kept =
                    new HashSet<>(IntStream.range(0, one.size).boxed().toList());
            ToDoubleFunction<Integer> inside =
                    v -> one.neighbors(v).stream().filter(kept::contains).count();
            while (kept.removeIf(v -> inside.applyAsDouble(v) < least)) {
                // Bỏ dần cho tới khi không còn gì để bỏ.
            }
            assertThat(run("kcore", one, "kcore.degree_k", least).byVertex(one))
                    .isEqualTo(map(one, v -> kept.contains(v) ? inside.applyAsDouble(v) : Double.NaN, true));

            int source = random.nextInt(one.size);
            near(
                    run("jaccard", one, "jaccard.source", one.id(source)).byVertex(one),
                    map(
                            one,
                            v -> {
                                Set<Integer> common = new HashSet<>(one.neighbors(source));
                                Set<Integer> all = new HashSet<>(one.neighbors(source));
                                common.retainAll(one.neighbors(v));
                                all.addAll(one.neighbors(v));
                                return v == source || common.isEmpty()
                                        ? Double.NaN
                                        : (double) common.size() / all.size();
                            },
                            false));
        });
    }

    @Test
    @DisplayName("Mọi vòng, mỗi vòng đúng một lần")
    void cycles() {
        each(one -> {
            boolean directed = random.nextBoolean();
            int least = 2 + random.nextInt(2);
            int most = least + random.nextInt(4);
            Set<List<Integer>> expected = new HashSet<>();
            for (List<Integer> path : one.paths(directed)) {
                int length = path.size();
                boolean closed = directed
                        ? one.edge(path.getLast(), path.getFirst())
                        : length > 2 && one.near(path.getLast(), path.getFirst());
                if (!closed || length < least || length > most || length < 2) {
                    continue;
                }
                if (!path.getFirst().equals(Collections.min(path)) || !directed && path.get(1) > path.getLast()) {
                    continue;
                }
                expected.add(path);
            }
            Answer answer = run(
                    "cycle_detection",
                    one,
                    "cycle.directed",
                    directed,
                    "cycle.min_length",
                    least,
                    "cycle.max_length",
                    most);
            assertThat(answer.lists(one)).doesNotHaveDuplicates();
            Set<List<Integer>> real = new HashSet<>();
            for (List<Integer> cycle : answer.lists(one)) {
                List<Integer> other = new ArrayList<>(cycle);
                if (!directed && cycle.get(1) > cycle.getLast()) {
                    Collections.reverse(other.subList(1, other.size()));
                }
                real.add(other);
            }
            assertThat(real).isEqualTo(expected).hasSameSizeAs(answer.rows);
            assertThat(answer.summary).containsEntry("limit_reached", false);
            if (expected.size() < 2) {
                return;
            }
            Answer few = run(
                    "cycle_detection",
                    one,
                    "cycle.directed",
                    directed,
                    "cycle.min_length",
                    least,
                    "cycle.max_length",
                    most,
                    "cycle.max_cycles",
                    1);
            assertThat(few.rows).hasSize(1);
            assertThat(few.summary).containsEntry("limit_reached", true);
        });
    }

    @Test
    @DisplayName("Các đường nối hai nhóm đỉnh, với thuộc tính của cạnh tăng dần hoặc giảm dần")
    void links() {
        each(one -> {
            int from = random.nextInt(one.size);
            int to = random.nextInt(one.size);
            int most = 1 + random.nextInt(4);
            String compare = List.of("none", "increase", "decrease").get(random.nextInt(3));
            Set<List<Integer>> expected = new HashSet<>();
            for (List<Integer> path : one.paths(true)) {
                if (path.size() < 2 || path.size() > most + 1 || path.getFirst() > from || path.getLast() < to) {
                    continue;
                }
                if (follows(one, path, 0, compare, null)) {
                    expected.add(path);
                }
            }
            Answer answer = run(
                    "links",
                    one,
                    "links.start",
                    "n.n <= " + from,
                    "links.end",
                    "n.n >= " + to,
                    "links.max_length",
                    most,
                    "links.compare",
                    compare,
                    "links.compare_property",
                    random.nextBoolean() ? "t" : "at",
                    "links.max_results",
                    100_000);
            assertThat(answer.lists(one)).doesNotHaveDuplicates();
            assertThat(new HashSet<>(answer.lists(one))).isEqualTo(expected);
        });
    }

    private static boolean follows(Small one, List<Integer> path, int at, String compare, Integer last) {
        if (at == path.size() - 1) {
            return true;
        }
        return one.edges.stream()
                .filter(e -> e.from == path.get(at) && e.to == path.get(at + 1))
                .filter(e -> last == null
                        || compare.equals("none")
                        || (compare.equals("increase") ? e.time > last : e.time < last))
                .anyMatch(e -> follows(one, path, at + 1, compare, e.time));
    }

    @Test
    @DisplayName("Mọi chỗ khớp với một mẫu nhỏ")
    void subgraphs() {
        each(one -> {
            Set<List<Integer>> expected = new HashSet<>();
            for (int a = 0; a < one.size; a++) {
                for (int b = 0; b < one.size; b++) {
                    for (int c = 0; c < one.size; c++) {
                        if (a != b && b != c && a != c && one.edge(a, b) && one.edge(b, c)) {
                            expected.add(List.of(a, b, c));
                        }
                    }
                }
            }
            Answer answer = run(
                    "subgraph_match",
                    one,
                    "subgraph.pattern",
                    "(a {g: %d})-->(b)-->(c)".formatted(one.number),
                    "subgraph.max_results",
                    100_000);
            assertThat(new HashSet<>(answer.lists(one))).isEqualTo(expected);
            assertThat(answer.summary).containsEntry("columns", List.of("a", "b", "c"));
            // Đặt tên cả cho cạnh thì kết quả vẫn chỉ ghi đỉnh, nên cột cũng chỉ là tên của đỉnh.
            Answer named = run(
                    "subgraph_match",
                    one,
                    "subgraph.pattern",
                    "(a {g: %d})-[r]->(b)".formatted(one.number),
                    "subgraph.max_results",
                    100_000);
            if (!named.rows.isEmpty()) {
                assertThat(named.summary).containsEntry("columns", List.of("a", "b"));
            }
        });
    }

    @Test
    @DisplayName("ALG-4: dùng bao nhiêu luồng cũng ra đúng một kết quả, và lần sau giống lần trước")
    void sameForAnyThreads() {
        Small big = small.get(BIG);
        Map<String, Object[]> all = new LinkedHashMap<>();
        all.put("pagerank", new Object[0]);
        all.put("ppr", new Object[] {"ppr.source", big.id(3)});
        all.put("closeness_centrality", new Object[] {"closeness_centrality.sample_rate", 0.3});
        all.put("betweenness_centrality", new Object[] {"betweenness_centrality.sample_rate", 0.3});
        all.put("stress_centrality", new Object[] {"stress_centrality.sample_rate", 0.3});
        all.put("eigenvector_centrality", new Object[0]);
        all.put("slpa", new Object[] {"slpa.select_method", "random"});
        all.put("lpa", new Object[0]);
        all.put("louvain", new Object[] {"louvain.edge_weight_property", "w"});
        all.put("leiden", new Object[] {"leiden.edge_weight_property", "w"});
        all.put("hits", new Object[0]);
        all.put("node_similarity", new Object[] {"node_similarity.alpha", 0.1});
        all.put("random_walk", new Object[] {"random_walk.inout_factor", 2});
        all.put("minimum_spanning_tree", new Object[] {"spanning_tree.weight_property", "w"});
        all.put("bridges", new Object[0]);
        all.put("triangle_count", new Object[0]);
        all.put("wcc", new Object[0]);
        all.put("scc", new Object[0]);
        all.forEach((name, params) -> {
            Object[] more = Arrays.copyOf(params, params.length + 2);
            more[params.length] = "compute.parallel";
            Set<Answer> answers = new HashSet<>();
            for (int threads : new int[] {1, 2, 7, 7}) {
                more[params.length + 1] = threads;
                answers.add(run(name, big, more));
            }
            assertThat(answers).as(name).hasSize(1);
        });
    }

    @Test
    @DisplayName("Các nhóm rõ ràng thì tìm ra đúng")
    void clearGroups() {
        Small cliques = new Small(BIG + 1, 20, new ArrayList<>());
        for (int c = 0; c < 4; c++) {
            for (int a = 0; a < 5; a++) {
                for (int b = a + 1; b < 5; b++) {
                    cliques.edges.add(new E(c * 5 + a, c * 5 + b, -1, 0));
                }
            }
            cliques.edges.add(new E(c * 5 + 4, (c * 5 + 5) % 20, -1, 0));
        }
        save(cliques);
        for (String name : List.of("louvain", "leiden", "lpa")) {
            groups(cliques, run(name, cliques), v -> v / 5 * 5);
        }
    }

    @Test
    @DisplayName("ALG-3: không đủ bộ nhớ thì từ chối ngay, và trả lại đủ phần đã giữ sau mỗi lần chạy")
    void memory() {
        Small one = small.getFirst();
        AlgorithmMemory little = new AlgorithmMemory(DataSize.ofBytes(100));
        GlobalAlgorithms poor = new GlobalAlgorithms(groups, runner, cypherFilter, little);
        assertThatThrownBy(() -> poor.run(graph, "wcc", params(one), percent -> {}, AlgorithmOutcome::summary))
                .hasMessageContaining("MB bộ nhớ nhưng chỉ còn 1 MB");
        little.take(100);
        little.giveBack(100);

        AlgorithmMemory enough = new AlgorithmMemory(DataSize.ofMegabytes(4));
        GlobalAlgorithms again = new GlobalAlgorithms(groups, runner, cypherFilter, enough);
        for (int i = 0; i < 10; i++) {
            again.run(graph, "wcc", params(one), percent -> {}, AlgorithmOutcome::summary);
        }
        // Đang cất kết quả thì các dòng còn lấy từ bộ nhớ của thuật toán, nên phần đã xin chưa được coi là trống.
        again.run(
                graph,
                "wcc",
                params(one),
                percent -> {},
                algorithmOutcome ->
                        assertThatThrownBy(() -> enough.take(4 << 20)).hasMessageContaining("chỉ còn"));
        enough.take(4 << 20);
    }

    @Test
    @DisplayName("Tiến độ chỉ tăng, và dừng được giữa chừng")
    void progress() {
        Small big = small.get(BIG);
        List<Integer> seen = new ArrayList<>();
        algorithms.run(
                graph,
                "betweenness_centrality",
                params(big, "compute.parallel", 4),
                seen::add,
                AlgorithmOutcome::summary);
        assertThat(seen).isSorted().allMatch(percent -> percent >= 0 && percent <= 90);
        assertThat(new TreeSet<>(seen).last()).isGreaterThan(60);
        assertThatThrownBy(() -> algorithms.run(
                        graph,
                        "betweenness_centrality",
                        params(big, "compute.parallel", 4),
                        percent -> {
                            if (percent > 30) {
                                throw new CancellationException("dừng");
                            }
                        },
                        AlgorithmOutcome::summary))
                .isInstanceOf(CancellationException.class)
                .hasMessage("dừng");
    }

    @Test
    @DisplayName("Tham số sai thì báo rõ sai ở đâu")
    void wrong() {
        Small one = small.getFirst();
        Map<String, Object[]> wrong = new LinkedHashMap<>();
        wrong.put("Không có thuật toán 'x'", new Object[] {"x"});
        wrong.put("Chưa nhập 'sssp.source'", new Object[] {"sssp"});
        wrong.put("Không có đỉnh '77' ở 'sssp.source'", new Object[] {"sssp", "sssp.source", "77"});
        wrong.put("'pagerank.damping' phải lớn hơn 0 và không quá 1", new Object[] {"pagerank", "pagerank.damping", 2});
        wrong.put("'degree.direction' không nhận giá trị 'up'", new Object[] {"degree", "degree.direction", "up"});
        wrong.put("Chưa khai báo thuộc tính 'zz'", new Object[] {"louvain", "louvain.edge_weight_property", "zz"});
        wrong.put(
                "Thuộc tính 'note' phải là số hoặc thời điểm",
                new Object[] {"louvain", "louvain.edge_weight_property", "note"});
        wrong.put("Hãy nhập điều kiện cho đỉnh bắt đầu", new Object[] {"links"});
        wrong.put("Hãy nhập mẫu cần tìm", new Object[] {"subgraph_match"});
        wrong.put("Hãy chọn thuộc tính làm trọng số", new Object[] {"minimum_spanning_tree"});
        wrong.put(
                "'node_similarity.alpha' phải lớn hơn 0", new Object[] {"node_similarity", "node_similarity.alpha", 0});
        wrong.put("Hãy đặt tên cho các đỉnh", new Object[] {"subgraph_match", "subgraph.pattern", "()-[r]->()"});
        wrong.put(
                "Chỉ được viết điều kiện",
                new Object[] {"wcc", "filter.vertex_expr", "true RETURN 1 AS n UNION MATCH (n)"});
        wrong.put("Ở đây chỉ được đọc", new Object[] {"subgraph_match", "subgraph.pattern", "(a) SET a.n = 5"});
        wrong.put("'cycle.min_length' không được lớn hơn", new Object[] {"cycle_detection", "cycle.min_length", 7});
        wrong.forEach((message, call) -> assertThatThrownBy(
                        () -> run((String) call[0], one, Arrays.copyOfRange(call, 1, call.length)))
                .as(message)
                .hasMessageContaining(message));
    }
}

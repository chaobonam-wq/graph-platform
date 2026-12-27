package vn.graphplatform.performance;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongFunction;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.util.FileSystemUtils;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.GraphPlatformApplication;
import vn.graphplatform.algorithm.application.SimilarService;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithms;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithms;
import vn.graphplatform.algorithm.similar.SimilarityAspect;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.ingest.connector.FileSource;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.connector.UploadStorage;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.load.Importer;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.web.api.ApiPaths;

/**
 * Đo tốc độ trên một mạng chuyển tiền giả, bằng đúng cấu hình mặc định. Không nằm trong bộ kiểm thử, muốn đo thì chạy
 * hàm {@code main}. Đổi kích thước bằng {@code -Dpeople=…} và {@code -Dtransfers=…}; chỉ đo vài mục bằng
 * {@code -Donly=3,5}, theo số in ở đầu dòng; đo thêm câu của mình bằng {@code -Dqueries=file}.
 */
public final class SpeedCheck {
    private static final int PEOPLE = Integer.getInteger("people", 100_000);
    private static final int TRANSFERS = Integer.getInteger("transfers", 1_000_000);
    private static final int THREADS = 8;
    private static final long WARM = 1_500_000_000L;
    private static final long MEASURED = 2_500_000_000L;
    private static final Set<String> ONLY = StringUtils.commaDelimitedListToSet(System.getProperty("only"));
    private static final String SCHEMA = """
            schema.propertyKey('mã').asText().create();
            schema.propertyKey('tên').asText().create();
            schema.propertyKey('tuổi').asInt().create();
            schema.propertyKey('tỉnh').asText().create();
            schema.propertyKey('số').asInt().create();
            schema.propertyKey('tiền').asLong().create();
            schema.propertyKey('ngày').asDate().create();
            schema.vertexLabel('người').properties('mã', 'tên', 'tuổi', 'tỉnh').primaryKeys('mã').nullableKeys('tên', 'tuổi', 'tỉnh').create();
            schema.edgeLabel('chuyển').link('người', 'người').multiTimes().properties('số', 'tiền', 'ngày').sortKeys('số').create();
            schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create();
            schema.indexLabel('theo_tỉnh').onV('người').by('tỉnh').secondary().create();
            """;

    private final GraphLifecycle lifecycle;
    private final GraphDataService data;
    private final Importer importer;
    private final UploadStorage uploadStorage;
    private final DatasourceService datasources;
    private final JsonMapper json;
    private final LocalAlgorithms local;
    private final GlobalAlgorithms global;
    private final ExecutionService runner;
    private final AlgorithmResults results;
    private final SimilarService similar;
    private final List<QueryEngine> engines;
    private final Path folder;
    private final Graph graph;
    private final int port;
    private int number;

    private SpeedCheck(ConfigurableApplicationContext app, Path folder) {
        this.lifecycle = app.getBean(GraphLifecycle.class);
        this.data = app.getBean(GraphDataService.class);
        this.importer = app.getBean(Importer.class);
        this.uploadStorage = app.getBean(UploadStorage.class);
        this.datasources = app.getBean(DatasourceService.class);
        this.json = app.getBean(JsonMapper.class);
        this.local = app.getBean(LocalAlgorithms.class);
        this.global = app.getBean(GlobalAlgorithms.class);
        this.runner = app.getBean(ExecutionService.class);
        this.results = app.getBean(AlgorithmResults.class);
        this.similar = app.getBean(SimilarService.class);
        this.engines = List.copyOf(app.getBeansOfType(QueryEngine.class).values());
        this.folder = folder;
        this.port = ((WebServerApplicationContext) app).getWebServer().getPort();
        this.graph = lifecycle.create("DEFAULT", "do_toc_do", null, null);
        app.getBean(SchemaCatalog.class).run(graph, SCHEMA);
    }

    public static void main(String[] args) throws Exception {
        Path folder = Files.createTempDirectory("do-toc-do");
        String[] settings = {
            "--server.port=0",
            "--spring.main.banner-mode=off",
            "--logging.level.root=error",
            "--graph.admin-password=mat-khau-thu",
            "--graph.ui.directory=" + folder,
            "--graph.store.directory=" + folder.resolve("graphs"),
            "--graph.backup.directory=" + folder.resolve("backups"),
            "--graph.ingest.directory=" + folder.resolve("ingest"),
            "--graph.secret-key-file=" + folder.resolve("key"),
            "--spring.datasource.url=jdbc:h2:file:" + folder.resolve("sql")
                    + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE"
        };
        try (ConfigurableApplicationContext app =
                new SpringApplicationBuilder(GraphPlatformApplication.class).run(settings)) {
            CurrentUser.asSystem(() -> {
                new SpeedCheck(app, folder).run();
                return null;
            });
        } finally {
            FileSystemUtils.deleteRecursively(folder);
        }
    }

    private void run() throws Exception {
        System.out.printf(
                "%,d người, %,d lần chuyển tiền, %d nhân, bộ nhớ Java %,d MB%n%n",
                PEOPLE,
                TRANSFERS,
                Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() >> 20);
        load();
        reads();
        writes();
        wholeGraph();
        joins();
        http();
        own();
        similar();
    }

    private void load() throws IOException {
        Random random = new Random(1);
        Path people = folder.resolve("people.csv");
        try (BufferedWriter out = Files.newBufferedWriter(people)) {
            out.write("ma,ten,tuoi,tinh\n");
            for (int i = 0; i < PEOPLE; i++) {
                out.write("p" + i + ",Nguyễn Văn " + i + "," + (18 + random.nextInt(60)) + ",Tỉnh " + random.nextInt(63)
                        + "\n");
            }
        }
        Path transfers = folder.resolve("transfers.csv");
        try (BufferedWriter out = Files.newBufferedWriter(transfers)) {
            out.write("tu,toi,so,tien,ngay\n");
            for (int i = 0; i < TRANSFERS; i++) {
                out.write("p" + someone(random) + ",p" + someone(random) + "," + i + ","
                        + (1 + random.nextInt(1_000_000))
                        + "000,2026-%02d-%02d".formatted(1 + random.nextInt(12), 1 + random.nextInt(28)) + "\n");
            }
        }
        load(1, "Nhập đỉnh từ CSV, 2 chỉ mục", PEOPLE, people, """
                {"vertices": [{"label": "người", "fields": {"mã": "ma", "tên": "ten", "tuổi": "tuoi", "tỉnh": "tinh"}}], "max_errors": 0}""");
        load(2, "Nhập cạnh từ CSV", TRANSFERS, transfers, """
                {"edges": [{"label": "chuyển", "source": ["tu"], "target": ["toi"], "fields": {"số": "so", "tiền": "tien", "ngày": "ngay"}}], "max_errors": 0}""");
    }

    /** Vài người có rất nhiều giao dịch, đa số có ít, như trong thực tế. */
    private static int someone(Random random) {
        return (int) (PEOPLE * Math.pow(random.nextDouble(), 2));
    }

    private void load(long id, String name, int rows, Path csv, String mapping) throws IOException {
        String file;
        try (InputStream in = Files.newInputStream(csv)) {
            file = uploadStorage.receive(in);
        }
        Datasource source = datasources.create(
                "DEFAULT",
                new DatasourceService.Form(
                        "nguồn " + id,
                        Source.Type.FILE,
                        json.valueToTree(new FileSource.Config(
                                file, "x.csv", new Format(Format.Kind.CSV, null, null, true, true, null))),
                        null));
        long start = System.nanoTime();
        importer.run(new Importer.Work(id, graph, source, mapping, false, false), id, (state, percent) -> {});
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("    %-46s %,12.0f dòng/giây   (%.1f giây)%n", name, rows / seconds, seconds);
    }

    private void reads() throws Exception {
        List<Object> ids = data.read(graph, view -> {
            Random random = new Random(2);
            List<Object> some = new ArrayList<>();
            for (int i = 0; i < 20_000; i++) {
                some.add(view.vertexId("người", List.of("p" + random.nextInt(PEOPLE))));
            }
            return some;
        });
        LongFunction<Object> any = i -> ids.get((int) (i % ids.size()));
        measure("Đọc 1 đỉnh", 1, i -> data.read(graph, view -> view.vertex(any.apply(i))));
        measure("Đọc 1 đỉnh", THREADS, i -> data.read(graph, view -> view.vertex(any.apply(i))));
        measure(
                "Đọc các cạnh của 1 đỉnh",
                1,
                i -> data.read(
                        graph,
                        view -> view.edges(any.apply(i), Direction.BOTH, List.of())
                                .count()));
        for (int depth = 1; depth <= 3; depth++) {
            Map<String, Object> params =
                    Map.of("direction", "OUT", "max_depth", depth, "limit", "-1", "capacity", "-1");
            measure(
                    "Lân cận " + depth + " bước (kneighbor)",
                    1,
                    i -> algorithm("kneighbor", params, any.apply(i), null));
        }
        measure(
                "Đường ngắn nhất giữa 2 người, tối đa 6 bước",
                1,
                i -> algorithm(
                        "shortestPath",
                        Map.of("direction", "OUT", "max_depth", 6, "capacity", "-1"),
                        any.apply(i),
                        any.apply(i * 7 + 1)));
        measure(
                "Tìm theo tỉnh, lấy 100",
                1,
                i -> data.read(
                        graph,
                        view -> view.vertices(
                                        Search.label("người", new Condition("tỉnh", Operator.EQ, "Tỉnh " + i % 63)))
                                .limit(100)
                                .count()));
        measure(
                "Tìm theo khoảng tuổi, lấy 100",
                1,
                i -> data.read(
                        graph,
                        view -> view.vertices(
                                        Search.label("người", new Condition("tuổi", Operator.GTE, 20 + (int) (i % 50))))
                                .limit(100)
                                .count()));
        measure("Gremlin: 1 đỉnh theo ID", 1, i -> query(Language.GREMLIN, "g.V('" + any.apply(i) + "')"));
        measure(
                "Gremlin: đếm người ở cách 2 bước",
                1,
                i -> query(
                        Language.GREMLIN, "g.V('" + any.apply(i) + "').out('chuyển').out('chuyển').dedup().count()"));
        measure(
                "Cypher: đếm người ở cách 2 bước",
                1,
                i -> query(
                        Language.CYPHER,
                        "MATCH (a:người {mã: 'p" + (i * 31) % PEOPLE
                                + "'})-[:chuyển]->()-[:chuyển]->(c) RETURN count(DISTINCT c)"));
        measure(
                "Cypher: quét và gộp cả loại đỉnh",
                1,
                i -> query(Language.CYPHER, "MATCH (a:người) RETURN a.tỉnh, count(*), avg(a.tuổi)"));
    }

    /** Những câu Cypher của riêng người đo, mỗi dòng một câu, trong file {@code -Dqueries=…}. */
    private void own() throws Exception {
        String file = System.getProperty("queries");
        if (file == null) {
            return;
        }
        for (String text : Files.readAllLines(Path.of(file))) {
            measure(text, 1, i -> query(Language.CYPHER, text));
        }
    }

    /** Những câu mà bắt đầu từ đâu quyết định phải đọc nhiều hay ít. */
    private void joins() throws Exception {
        measure(
                "Cypher: nối hai điều kiện, một rộng một hẹp",
                1,
                i -> query(
                        Language.CYPHER,
                        "MATCH (a:người)-[c:chuyển]->(b:người) WHERE a.tuổi >= 18 AND b.tuổi >= 77 RETURN count(*)"));
        measure(
                "Cypher: đếm mọi cặp có chuyển tiền",
                1,
                i -> query(Language.CYPHER, "MATCH (a:người)-[c:chuyển]->(b:người) RETURN count(*)"));
        measure(
                "Cypher: tổng tiền đi theo từng tỉnh",
                1,
                i -> query(
                        Language.CYPHER,
                        "MATCH (a:người)-[c:chuyển]->(b:người) RETURN a.tỉnh, sum(c.tiền) AS tiền ORDER BY tiền DESC"));
        measure(
                "Cypher: mọi đường tiền đi 1 tới 4 bước từ 1 người",
                1,
                i -> query(
                        Language.CYPHER,
                        "MATCH (a:người {mã: 'p" + (50_000 + i % 100)
                                + "'})-[:chuyển*1..4]->(b) RETURN count(*), count(DISTINCT b)"));
        measure(
                "Cypher: xếp mọi người theo tuổi, lấy 20",
                1,
                i -> query(Language.CYPHER, "MATCH (a:người) RETURN a.mã, a.tuổi ORDER BY a.tuổi DESC, a.mã LIMIT 20"));
    }

    /** Tính vector cho mọi đỉnh, rồi tìm người giống một người. Đánh số riêng, để số của các mục trên không đổi. */
    private void similar() throws Exception {
        if (!ONLY.isEmpty() && !ONLY.contains("100")) {
            return;
        }
        long start = System.nanoTime();
        double computed = global.run(graph, AlgorithmResults.VECTORS, Map.of(), percent -> {}, algorithmOutcome -> {
            double seconds = (System.nanoTime() - start) / 1e9;
            results.save(graph, 1, AlgorithmResults.VECTORS, false, algorithmOutcome.rows(), rows -> {});
            return seconds;
        });
        System.out.printf(
                "100 %-46s %12.1f giây        cộng %.1f giây ghi xuống%n",
                "Cả đồ thị: vector của mọi đỉnh", computed, (System.nanoTime() - start) / 1e9 - computed);
        number = 100;
        for (Set<SimilarityAspect> by : List.of(Set.<SimilarityAspect>of(), Set.of(SimilarityAspect.RELATIONS))) {
            measure(
                    "Tìm 10 người giống một người" + (by.isEmpty() ? "" : ", chỉ quan hệ"),
                    1,
                    i -> similar.find(
                            graph,
                            data.read(graph, view -> view.vertexId("người", List.of("p" + (i * 31) % PEOPLE)))
                                    .toString(),
                            by,
                            10));
        }
    }

    private Object algorithm(String name, Map<String, Object> params, Object source, Object target) {
        Map<String, Object> all = new java.util.HashMap<>(params);
        all.put("source", source);
        if (target != null) {
            all.put("target", target);
        }
        return runner.readAll(graph, view -> local.find(view, name, all), () -> {});
    }

    private Object query(Language language, String text) {
        QueryEngine engine = engines.stream()
                .filter(one -> one.language() == language)
                .findFirst()
                .orElseThrow();
        List<List<Object>> rows = new ArrayList<>();
        return runner.readAll(
                graph,
                view -> {
                    engine.run(view, new Query(language, text, null), new QueryEngine.Output() {
                        @Override
                        public void columns(List<String> names) {}

                        @Override
                        public boolean row(List<Object> values) {
                            return rows.add(values);
                        }
                    });
                    return rows;
                },
                () -> {});
    }

    private void writes() throws Exception {
        AtomicLong next = new AtomicLong();
        for (int threads : List.of(1, THREADS, 32)) {
            measure(
                    "Thêm 1 đỉnh, chờ ổ đĩa",
                    threads,
                    i -> data.write(
                            graph,
                            editor -> editor.addVertex(
                                    "người",
                                    null,
                                    Map.of("mã", "m" + next.incrementAndGet(), "tuổi", 30, "tỉnh", "Tỉnh 1"),
                                    IfExists.FAIL)));
        }
        Random random = new Random(3);
        measure(
                "Thêm 1 cạnh, chờ ổ đĩa",
                THREADS,
                i -> data.write(
                        graph,
                        editor -> editor.addEdge(
                                "chuyển",
                                editor.vertexId("người", List.of("p" + random.nextInt(PEOPLE))),
                                editor.vertexId("người", List.of("p" + random.nextInt(PEOPLE))),
                                Map.of(
                                        "số",
                                        (int) (TRANSFERS + next.incrementAndGet()),
                                        "tiền",
                                        5,
                                        "ngày",
                                        "2026-05-05"),
                                IfExists.FAIL)));
    }

    /** Như một chương trình khác gọi vào: qua mạng, kiểm token, kiểm quyền, ghi lịch sử và nhật ký. */
    private void http() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            String cookie = client.send(
                            post("/auth/login", Map.of("user_name", "admin", "user_password", "mat-khau-thu"))
                                    .build(),
                            BodyHandlers.ofString())
                    .headers()
                    .firstValue("Set-Cookie")
                    .orElseThrow();
            String token = json.readTree(client.send(
                                    post("/auth/tokens", Map.of("name", "đo", "days", 1))
                                            .header("Cookie", cookie)
                                            .build(),
                                    BodyHandlers.ofString())
                            .body())
                    .path("data")
                    .path("secret")
                    .asString();
            String here = "/graphspaces/DEFAULT/graphs/do_toc_do";
            Object id = data.read(graph, view -> view.vertexId("người", List.of("p77")));
            String person = "label=" + URLEncoder.encode("người", StandardCharsets.UTF_8) + "&id="
                    + URLEncoder.encode(id.toString(), StandardCharsets.UTF_8);
            for (int threads : List.of(1, 32)) {
                measure("HTTP: hỏi cấu hình, không cần đăng nhập", threads, i -> answer(client, get("/config"), token));
                measure("HTTP: đọc 1 đỉnh", threads, i -> answer(client, get(here + "/vertex?" + person), token));
                measure(
                        "HTTP: Cypher đếm người ở cách 2 bước",
                        threads,
                        i -> answer(
                                client,
                                post(
                                        here + "/cypher",
                                        Map.of(
                                                "content",
                                                "MATCH (a:người {mã: 'p" + (i * 31) % PEOPLE
                                                        + "'})-[:chuyển]->()-[:chuyển]->(c) RETURN count(DISTINCT c)")),
                                token));
            }
        }
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + ApiPaths.ROOT + path))
                .header("Content-Type", "application/json");
    }

    private HttpRequest.Builder post(String path, Map<String, Object> body) {
        return get(path).POST(BodyPublishers.ofString(json.writeValueAsString(body)));
    }

    private static Object answer(HttpClient client, HttpRequest.Builder request, String token) {
        try {
            HttpResponse<String> answer = client.send(
                    request.header("Authorization", "Bearer " + token).build(), BodyHandlers.ofString());
            if (answer.statusCode() != 200) {
                throw new IllegalStateException(answer.statusCode() + " " + answer.body());
            }
            return answer.body();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private void wholeGraph() {
        for (String name : List.of(
                "degree",
                "wcc",
                "pagerank",
                "lpa",
                "louvain",
                "triangle_count",
                "kcore",
                "leiden",
                "hits",
                "articulation_points",
                "bridges",
                "node_similarity",
                "random_walk",
                "subgraph_stat")) {
            if (skipped()) {
                continue;
            }
            long start = System.nanoTime();
            Map<String, Object> summary = global.run(graph, name, Map.of(), percent -> {}, AlgorithmOutcome::summary);
            System.out.printf(
                    "%2d  %-46s %12.1f giây        %s%n",
                    number, "Cả đồ thị: " + name, (System.nanoTime() - start) / 1e9, summary);
        }
    }

    private boolean skipped() {
        number++;
        return !ONLY.isEmpty() && !ONLY.contains("" + number);
    }

    /** Chạy cho nóng máy trước rồi mới đo. */
    private void measure(String name, int threads, LongFunction<?> work) throws Exception {
        if (skipped()) {
            return;
        }
        repeat(threads, WARM, work);
        long start = System.nanoTime();
        long[] times = repeat(threads, MEASURED, work);
        double seconds = (System.nanoTime() - start) / 1e9;
        Arrays.sort(times);
        System.out.printf(
                "%2d  %-46s %,12.0f lần/giây   giữa %s, 99%% dưới %s%n",
                number,
                name + (threads > 1 ? ", " + threads + " luồng" : ""),
                times.length / seconds,
                time(times[times.length / 2]),
                time(times[(int) (times.length * 0.99)]));
    }

    private static String time(long nanos) {
        return nanos < 1_000_000 ? "%.0f µs".formatted(nanos / 1e3) : "%.1f ms".formatted(nanos / 1e6);
    }

    private static long[] repeat(int threads, long duration, LongFunction<?> work) throws Exception {
        AtomicLong counter = new AtomicLong();
        long end = System.nanoTime() + duration;
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<List<Long>>> running = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                running.add(pool.submit(CurrentUser.carry(() -> {
                    List<Long> times = new ArrayList<>();
                    do {
                        long start = System.nanoTime();
                        work.apply(counter.getAndIncrement());
                        times.add(System.nanoTime() - start);
                    } while (System.nanoTime() < end);
                    return times;
                })));
            }
            List<Long> all = new ArrayList<>();
            for (Future<List<Long>> one : running) {
                all.addAll(one.get());
            }
            return all.stream().mapToLong(Long::longValue).toArray();
        }
    }
}

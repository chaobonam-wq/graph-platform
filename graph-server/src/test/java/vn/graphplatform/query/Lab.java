package vn.graphplatform.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.runtime.ExecutionEngine;
import vn.graphplatform.execution.session.ExecutionBudget;
import vn.graphplatform.execution.session.HelperThreads;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.session.WriteNeeded;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.model.QueryPlan;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.task.api.BackgroundTasks;

/** Đồ dùng chung cho kiểm thử hai ngôn ngữ truy vấn: chạy thẳng bộ máy và lấy kết quả thô. */
@Component
public class Lab {
    /** Đồ thị mẫu "modern" của TinkerPop. */
    private static final String MODERN = """
            schema.propertyKey('name').asText().create();
            schema.propertyKey('age').asInt().create();
            schema.propertyKey('lang').asText().create();
            schema.propertyKey('weight').asDouble().create();
            schema.vertexLabel('person').useCustomizeNumberId().properties('name', 'age', 'lang').nullableKeys('name', 'age', 'lang').create();
            schema.vertexLabel('software').useCustomizeNumberId().properties('name', 'lang', 'age').nullableKeys('name', 'lang', 'age').create();
            schema.edgeLabel('knows').link('person', 'person').properties('weight').nullableKeys('weight').create();
            schema.edgeLabel('created').link('person', 'software').properties('weight').nullableKeys('weight').create();
            schema.indexLabel('person_name').onV('person').by('name').secondary().create();
            schema.indexLabel('person_age').onV('person').by('age').range().create();
            """;

    /**
     * @param reads số lần đọc đã tính cho câu
     * @param plan null nếu câu không hỏi bằng EXPLAIN hay PROFILE
     * @param threads số luồng đã thật sự làm việc
     * @param written câu phải chạy trong một giao dịch ghi
     */
    public record Result(
            List<String> columns, List<List<Object>> rows, long reads, QueryPlan plan, int threads, boolean written) {
        public List<Object> first() {
            return rows.stream().map(List::getFirst).toList();
        }
    }

    /** Hai lần chạy những câu này vốn đã khác nhau. */
    private static final Pattern CHANGING = Pattern.compile("(?i)rand|timestamp|date|time");

    private final ExecutorService threads =
            Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory());
    public final GraphCatalog graphs;
    public final GraphLifecycle lifecycle;
    public final SchemaCatalog schemas;
    public final GraphDataService data;
    private final ExecutionEngine runner;
    private final BackgroundTasks tasks;
    private final Map<Language, QueryEngine> engines;

    public Lab(
            GraphCatalog graphs,
            GraphLifecycle lifecycle,
            SchemaCatalog schemas,
            GraphDataService data,
            ExecutionEngine runner,
            BackgroundTasks tasks,
            List<QueryEngine> engines) {
        this.graphs = graphs;
        this.lifecycle = lifecycle;
        this.schemas = schemas;
        this.data = data;
        this.runner = runner;
        this.tasks = tasks;
        this.engines = engines.stream().collect(Collectors.toMap(QueryEngine::language, Function.identity()));
    }

    public Graph graph(String script) {
        Graph graph = lifecycle.create(
                "DEFAULT", "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        schemas.run(graph, script);
        return graph;
    }

    /** Đổi schema rồi chờ dựng xong chỉ mục. */
    public void change(Graph graph, String script) throws InterruptedException {
        schemas.run(graph, script);
        while (tasks.busy(graph)) {
            Thread.sleep(20);
        }
    }

    public Graph modern() {
        Graph graph = graph(MODERN);
        data.write(graph, editor -> {
            editor.addVertex("person", 1, Map.of("name", "marko", "age", 29));
            editor.addVertex("person", 2, Map.of("name", "vadas", "age", 27));
            editor.addVertex("software", 3, Map.of("name", "lop", "lang", "java"));
            editor.addVertex("person", 4, Map.of("name", "josh", "age", 32));
            editor.addVertex("software", 5, Map.of("name", "ripple", "lang", "java"));
            editor.addVertex("person", 6, Map.of("name", "peter", "age", 35));
            editor.addEdge("knows", 1L, 2L, Map.of("weight", 0.5));
            editor.addEdge("knows", 1L, 4L, Map.of("weight", 1.0));
            editor.addEdge("created", 1L, 3L, Map.of("weight", 0.4));
            editor.addEdge("created", 4L, 5L, Map.of("weight", 1.0));
            editor.addEdge("created", 4L, 3L, Map.of("weight", 0.4));
            return editor.addEdge("created", 6L, 3L, Map.of("weight", 0.2));
        });
        return graph;
    }

    public Result run(Graph graph, Language language, String text) {
        return run(graph, language, text, Integer.MAX_VALUE);
    }

    public Result run(Graph graph, Language language, String text, int limit) {
        return run(graph, new Query(language, text, null), limit);
    }

    /** Chạy thẳng trong chế độ chỉ đọc, bỏ qua bước xem trước câu. */
    public void readOnly(Graph graph, Query query) {
        runner.readNow(graph, query.text(), view -> {
            engines.get(query.language()).run(view, query, new QueryEngine.Output() {
                @Override
                public void columns(List<String> names) {}

                @Override
                public boolean row(List<Object> values) {
                    return true;
                }
            });
            return null;
        });
    }

    /** Câu Cypher chỉ đọc thì được chạy thêm lần nữa trên nhiều luồng, và phải ra y như vậy, kể cả khi hỏng. */
    public Result run(Graph graph, Query query, int limit) {
        Result one;
        try {
            one = run(graph, query, limit, 1_000_000, HelperThreads.NONE);
        } catch (DomainException e) {
            if (query.language() == Language.CYPHER) {
                assertThatThrownBy(() -> run(graph, query, limit, 1_000_000, helpers(4)))
                        .as(query.text())
                        .hasMessage(e.getMessage());
            }
            throw e;
        }
        if (query.language() == Language.CYPHER
                && !one.written
                && one.plan == null
                && !CHANGING.matcher(query.text()).find()) {
            Result many = run(graph, query, limit, 1_000_000, helpers(4));
            assertThat(many.columns).as(query.text()).isEqualTo(one.columns);
            assertThat(plain(many.rows)).as(query.text()).isEqualTo(plain(one.rows));
        }
        return one;
    }

    /** Có người giúp ngay từ đầu, để câu nhỏ cũng được chia. */
    public HelperThreads helpers(int most) {
        return new HelperThreads() {
            @Override
            public Duration patience() {
                return Duration.ZERO;
            }

            @Override
            public int most() {
                return most;
            }

            @Override
            public boolean run(Runnable work) {
                threads.execute(work);
                return true;
            }
        };
    }

    /** Đỉnh và cạnh so theo ID và nội dung. */
    public static Object plain(Object value) {
        return switch (value) {
            case Vertex vertex -> List.of("v", vertex.id(), vertex.label(), vertex.properties());
            case Edge edge -> List.of("e", edge.id().toString(), edge.properties());
            case Path path -> path.steps().stream().map(Lab::plain).toList();
            case List<?> items -> items.stream().map(Lab::plain).toList();
            case Map<?, ?> map ->
                map.entrySet().stream()
                        .map(entry -> List.of(entry.getKey(), plain(entry.getValue())))
                        .toList();
            case null -> "null";
            default -> value;
        };
    }

    /** @param helperThreads những luồng giúp câu này */
    public Result run(Graph graph, Query query, int limit, long reads, HelperThreads helperThreads) {
        return run(
                graph, query, limit, () -> new ExecutionBudget(Duration.ofSeconds(20), reads, () -> {}), helperThreads);
    }

    public Result run(
            Graph graph, Query query, int limit, Supplier<ExecutionBudget> budgets, HelperThreads helperThreads) {
        Function<GraphReadSession, Result> work = view -> {
            ExecutionBudget executionBudget = budgets.get();
            List<List<Object>> rows = new ArrayList<>();
            List<String> columns = new ArrayList<>();
            QueryPlan[] plan = {null};
            engines.get(query.language())
                    .run(
                            new LimitedGraphSession(view, executionBudget, limit, helperThreads),
                            query,
                            new QueryEngine.Output() {
                                @Override
                                public void columns(List<String> names) {
                                    columns.addAll(names);
                                }

                                @Override
                                public boolean row(List<Object> values) {
                                    return rows.size() < limit && rows.add(values);
                                }

                                @Override
                                public void plan(QueryPlan shown) {
                                    plan[0] = shown;
                                }
                            });
            return new Result(
                    columns,
                    rows,
                    executionBudget.reads(),
                    plan[0],
                    executionBudget.threads(),
                    view instanceof GraphWriteSession);
        };
        try {
            return data.read(graph, work);
        } catch (WriteNeeded e) {
            return data.write(graph, work::apply);
        }
    }
}

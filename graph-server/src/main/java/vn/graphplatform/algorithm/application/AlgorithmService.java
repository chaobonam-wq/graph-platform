package vn.graphplatform.algorithm.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithms;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithms;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.AlgorithmResults.Head;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.QueryJournal;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.event.TasksDeleted;
import vn.graphplatform.task.model.Task;

/** Chạy thuật toán và xem kết quả. Thuật toán trên toàn đồ thị là tác vụ nền, xem {@link AlgorithmTask}. */
@Service
public class AlgorithmService {
    /** Vẽ kèm mỗi đỉnh tối đa ngần này đỉnh trong danh sách của nó. */
    private static final int MOST_BESIDE = 10;

    private static final int LARGEST_PAGE = 100;
    private static final int CHUNK = 5000;
    /**
     * Lọc theo loại thì chỉ xét chừng này dòng đầu, để một loại hiếm trong đồ thị cả triệu đỉnh không bắt người xem chờ
     * lâu.
     */
    private static final long LOOK_THROUGH = 200_000;

    /** @param total số dòng đã biết chắc là có. Chưa xem hết thì nhiều hơn trang này một dòng, đủ để mở trang sau */
    private record Rows(List<Row> records, long total) {}

    private final LocalAlgorithms local;
    private final GlobalAlgorithms global;
    private final ExecutionService runner;
    private final QueryJournal log;
    private final BackgroundTasks tasks;
    private final AlgorithmResults results;
    private final StartVertices starts;
    private final JsonMapper json;

    AlgorithmService(
            LocalAlgorithms local,
            GlobalAlgorithms global,
            ExecutionService runner,
            QueryJournal log,
            BackgroundTasks tasks,
            AlgorithmResults results,
            StartVertices starts,
            JsonMapper json) {
        this.local = local;
        this.global = global;
        this.runner = runner;
        this.log = log;
        this.tasks = tasks;
        this.results = results;
        this.starts = starts;
        this.json = json;
    }

    public Map<String, Object> run(Graph graph, String algorithm, Map<String, Object> params) {
        local.check(algorithm);
        String content = content(algorithm, params);
        return log.record(
                graph,
                Language.ALGORITHM,
                content,
                cost -> runner.runNow(graph, content, view -> {
                    cost.of(view);
                    return local.run(view, algorithm, starts.resolve(view, params));
                }));
    }

    public Task submit(Graph graph, String algorithm, Map<String, Object> params) {
        global.check(algorithm);
        Map<String, Object> known = StartVertices.in(params)
                ? runner.runNow(graph, "Tìm đỉnh bắt đầu", view -> starts.resolve(view, params))
                : params;
        return log.submit(
                graph,
                Language.ALGORITHM,
                content(algorithm, known),
                AlgorithmTask.TYPE,
                algorithm,
                history -> new AlgorithmTask.Input(history, algorithm, known));
    }

    private String content(String algorithm, Map<String, Object> params) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("algorithm", algorithm);
        content.put("params", params);
        return json.writeValueAsString(content);
    }

    /** Các lần chạy thuật toán trên toàn đồ thị, mới đứng trước. */
    public Page<Map<String, Object>> runs(Graph graph, Paging paging) {
        return tasks.page(graph, AlgorithmTask.TYPE, null, null, paging).map(AlgorithmService::view);
    }

    /** Một lần chạy: tham số, tiến độ, và khi xong thì có tóm tắt cùng số dòng kết quả. */
    public Map<String, Object> run(Graph graph, long id) {
        Task task = find(graph, id);
        Map<String, Object> view = view(task);
        view.put(
                "params",
                json.readValue(task.input(), AlgorithmTask.Input.class).params());
        if (task.status() == Task.Status.FAILED) {
            view.put("message", task.result());
        }
        if (task.status() != Task.Status.SUCCESS) {
            return view;
        }
        view.put("summary", json.readValue(task.result(), Map.class));
        Head head = results.find(graph, id);
        view.put("rows", head == null ? null : head.rows());
        view.put("on_vertices", head != null && head.onVertices());
        return view;
    }

    private Task find(Graph graph, long id) {
        Task task = tasks.get(graph, id);
        check(task.type().equals(AlgorithmTask.TYPE), "Tác vụ %d không phải là thuật toán", id);
        return task;
    }

    private static Map<String, Object> view(Task task) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", task.id());
        view.put("algorithm", task.name());
        view.put("status", task.status());
        view.put("progress", task.progress());
        view.put("creator", task.creator());
        view.put("create_time", task.createdAt());
        view.put(
                "duration", Duration.between(task.createdAt(), task.updatedAt()).toMillis());
        return view;
    }

    /**
     * Một trang kết quả, kèm hình của các đỉnh có trong trang đó.
     *
     * @param label chỉ lấy các đỉnh loại này, null thì lấy hết
     */
    public Map<String, Object> rows(Graph graph, long id, String label, Paging paging) {
        check(!paging.all() && paging.size() <= LARGEST_PAGE, "Mỗi trang có tối đa %d dòng", LARGEST_PAGE);
        Head head = result(graph, id);
        boolean every = label == null || label.isBlank();
        check(
                every || head.onVertices(),
                "Kết quả này không phải mỗi dòng một đỉnh, nên không lọc theo loại đỉnh được");
        return runner.runNow(graph, "Xem kết quả thuật toán", now -> {
            Rows rows = every
                    ? new Rows(results.rows(graph, id, paging.offset(), paging.size()), head.rows())
                    : ofLabel(
                            now,
                            graph,
                            id,
                            head,
                            now.schema().vertexLabel(label).name(),
                            paging);
            DrawableGraph drawableGraph = now.picture();
            for (Row row : rows.records) {
                if (head.onVertices()) {
                    drawableGraph.addVertex(row.vertex());
                }
                // Đường đi thì vẽ đủ. Danh sách kèm theo một đỉnh, như các đỉnh giống nó, có thể rất dài nên chỉ vẽ vài
                // đỉnh đầu.
                if (row.value() instanceof List<?> others) {
                    others.stream()
                            .limit(head.onVertices() ? MOST_BESIDE : others.size())
                            .forEach(drawableGraph::addVertex);
                }
            }
            drawableGraph.connect();
            Map<String, Object> view = new LinkedHashMap<>(drawableGraph.show());
            view.put("page", Page.of(rows.records, rows.total, paging).map(AlgorithmService::show));
            return view;
        });
    }

    private static Map<String, Object> show(Row row) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("vertex", Values.show(row.vertex()));
        shown.put("value", Values.show(row.value()));
        return shown;
    }

    /** Đọc lần lượt từ dòng đầu, bỏ qua đỉnh loại khác, dừng ngay khi đủ trang. */
    private Rows ofLabel(LimitedGraphSession view, Graph graph, long id, Head head, String label, Paging paging) {
        List<Row> found = new ArrayList<>();
        long seen = 0;
        for (long from = 0; from < Math.min(head.rows(), LOOK_THROUGH); from += CHUNK) {
            for (Row row : results.rows(graph, id, from, CHUNK)) {
                if (view.find(row.vertex())
                                .filter(vertex -> vertex.label().equals(label))
                                .isEmpty()
                        || seen++ < paging.offset()) {
                    continue;
                }
                if (found.size() == paging.size()) {
                    return new Rows(found, seen);
                }
                found.add(row);
            }
        }
        return new Rows(found, seen);
    }

    private Head result(Graph graph, long id) {
        find(graph, id);
        Head head = results.find(graph, id);
        if (head == null) {
            throw missing(
                    "Kết quả này không còn. Mỗi đồ thị chỉ giữ %d kết quả mới nhất, hãy chạy lại",
                    AlgorithmResults.KEEP);
        }
        check(
                !head.name().equals(AlgorithmResults.VECTORS),
                "Kết quả này là các vector để máy so sánh, không đọc được. Hãy mở một đỉnh rồi chọn Tìm đỉnh giống");
        return head;
    }

    /** Đưa hết kết quả ra để ghi thành bảng, từng dòng một, dòng đầu là tên cột. Danh sách được tách thành nhiều ô. */
    public void export(Graph graph, long id, Consumer<List<String>> line) {
        Head head = result(graph, id);
        line.accept(head.onVertices() ? List.of("ID", "Tên", "Loại", "Kết quả") : columns(graph, id));
        for (long from = 0; from < head.rows(); from += CHUNK) {
            List<Row> rows = results.rows(graph, id, from, CHUNK);
            runner.runNow(
                            graph,
                            "Tải kết quả thuật toán",
                            view -> rows.stream()
                                    .map(row -> cells(view, head, row))
                                    .toList())
                    .forEach(line);
        }
    }

    /** Có thuật toán đặt tên cho từng đỉnh trong một dòng, như tìm hình giống mẫu. */
    private List<String> columns(Graph graph, long id) {
        return json.readValue(find(graph, id).result(), Map.class).get("columns") instanceof List<?> names
                ? names.stream().map(String::valueOf).toList()
                : List.of("Các đỉnh");
    }

    private static List<String> cells(LimitedGraphSession view, Head head, Row row) {
        List<String> cells = new ArrayList<>();
        if (head.onVertices()) {
            cells.add(String.valueOf(Values.show(row.vertex())));
            cells.add(name(view, row.vertex()));
            cells.add(view.find(row.vertex()).map(Vertex::label).orElse(""));
        }
        switch (row.value()) {
            case List<?> path -> path.forEach(vertex -> cells.add(name(view, vertex)));
            // Tên nhóm là ID, viết thành chữ, của đỉnh đại diện.
            case String leader ->
                cells.add(LimitedGraphSession.meanings(leader)
                        .filter(vertex -> view.find(vertex).isPresent())
                        .findFirst()
                        .map(vertex -> name(view, vertex))
                        .orElse(leader));
            // Còn lại là một con số. Có đỉnh nào mang ID đúng bằng số đó thì cũng không phải là nó.
            case null, default -> cells.add(String.valueOf(row.value()));
        }
        return cells;
    }

    private static String name(LimitedGraphSession view, Object vertex) {
        return view.find(vertex)
                .map(found -> view.schema().vertexLabel(found.label()).nameOf(found.properties()))
                .filter(name -> !name.isEmpty())
                .orElseGet(() -> String.valueOf(Values.show(vertex)));
    }

    @TransactionalEventListener(fallbackExecution = true)
    void afterTasksDeleted(TasksDeleted event) {
        event.ids().forEach(id -> results.delete(event.graph(), id));
    }
}

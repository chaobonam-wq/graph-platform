package vn.graphplatform.query.application;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.query.api.GraphQueries;
import vn.graphplatform.query.domain.QueryHistory;
import vn.graphplatform.query.domain.QueryHistory.Status;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.persistence.SavedQueryRepository;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/** Chạy câu truy vấn, ngay hoặc ở nền, và nhớ lại những câu đã chạy. */
@Service
public class QueryService implements GraphQueries {

    /** Dữ liệu vào của tác vụ. */
    record Input(long history, String content, Map<String, Object> parameters) {}

    /** Một dòng lịch sử, kèm trạng thái theo cách gọi của giao diện. */
    public record Entry(QueryHistory history, String status) {
        /** Chưa chạy xong hoặc bị hủy giữa chừng, nên không biết đã chạy bao lâu. */
        public boolean unfinished() {
            return history.status() != Status.SUCCESS && history.status() != Status.FAILED;
        }
    }

    private final ExecutionService runner;
    private final QueryEngines engines;
    private final QueryLog log;
    private final SavedQueryRepository saved;
    private final BackgroundTasks tasks;

    QueryService(
            ExecutionService runner,
            QueryEngines engines,
            QueryLog log,
            SavedQueryRepository saved,
            BackgroundTasks tasks) {
        this.runner = runner;
        this.engines = engines;
        this.log = log;
        this.saved = saved;
        this.tasks = tasks;
    }

    public Map<String, Object> run(Graph graph, Query query) {
        Query.checkText(query.text());
        return log.record(
                graph,
                query.language(),
                query.text(),
                cost -> runner.runNow(graph, query.text(), view -> {
                            cost.of(view);
                            return engines.run(view, query);
                        })
                        .view());
    }

    /** Chỉ tính các bước, không chạy câu, nên không có gì để ghi vào lịch sử. */
    public Map<String, Object> explain(Graph graph, Query query) {
        Query.checkText(query.text());
        Query explained = query.explained();
        return runner.readNow(graph, explained.text(), view -> engines.run(view, explained))
                .view();
    }

    @Override
    public Map<String, Object> read(Graph graph, Query query) {
        Query.checkText(query.text());
        return log.record(
                graph,
                query.language(),
                query.text(),
                cost -> runner.readNow(graph, query.text(), view -> {
                            cost.of(view);
                            Query fitted = engines.verify(view, query);
                            return engines.run(view, fitted);
                        })
                        .view());
    }

    @Override
    public Query verify(Graph graph, Query query) {
        Query.checkText(query.text());
        return runner.readNow(graph, query.text(), view -> engines.verify(view, query));
    }

    @Override
    public List<Example> examples(Graph graph, Language language) {
        return saved.findByGraphIdAndUsernameAndLanguageOrderByIdDesc(graph.id(), CurrentUser.name(), language).stream()
                .map(query -> new Example(query.name(), query.content()))
                .toList();
    }

    @Override
    public Task submit(Graph graph, Query query) {
        Query.checkText(query.text());
        return log.submit(
                graph,
                query.language(),
                query.text(),
                query.language().task(),
                query.text().strip().replaceAll("\\s+", " "),
                id -> new Input(id, query.text(), query.parameters()));
    }

    public Page<Entry> history(Graph graph, Language language, Paging paging) {
        Page<QueryHistory> page = log.page(graph, language, paging);
        Map<Long, Task> running = tasks
                .some(
                        graph,
                        page.records().stream()
                                .filter(entry -> entry.taskId() != null)
                                .map(QueryHistory::taskId)
                                .toList())
                .stream()
                .collect(Collectors.toMap(Task::id, Function.identity()));
        return page.map(entry -> new Entry(entry, status(entry, running.get(entry.taskId()))));
    }

    /** Tác vụ bị hủy thì không ai quay lại sửa dòng lịch sử, nên phải xem trạng thái của chính tác vụ. */
    private static String status(QueryHistory entry, Task task) {
        boolean finished = entry.status() == Status.SUCCESS || entry.status() == Status.FAILED;
        if (entry.taskId() == null) {
            return entry.status().name();
        }
        if (finished) {
            return "ASYNC_TASK_" + entry.status();
        }
        return task == null || task.status().finished() ? "ASYNC_TASK_CANCELLED" : "ASYNC_TASK_RUNNING";
    }

    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        log.deleteOf(event.username());
        saved.deleteByUsername(event.username());
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        log.deleteOf(event.graph());
        saved.deleteByGraph(event.graph().id());
    }
}

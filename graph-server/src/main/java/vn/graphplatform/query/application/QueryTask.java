package vn.graphplatform.query.application;

import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.query.application.QueryService.Input;
import vn.graphplatform.query.domain.QueryHistory;
import vn.graphplatform.query.domain.QueryHistory.Status;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.persistence.QueryHistoryRepository;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Chạy một câu truy vấn ở nền. */
class QueryTask implements TaskHandler {
    @Configuration
    static class Handlers {
        @Bean
        TaskHandler gremlinTask(
                ExecutionService runner,
                QueryEngines engines,
                QueryLog log,
                QueryHistoryRepository history,
                GraphCatalog graphs) {
            return new QueryTask(Language.GREMLIN, runner, engines, log, history, graphs);
        }

        @Bean
        TaskHandler cypherTask(
                ExecutionService runner,
                QueryEngines engines,
                QueryLog log,
                QueryHistoryRepository history,
                GraphCatalog graphs) {
            return new QueryTask(Language.CYPHER, runner, engines, log, history, graphs);
        }
    }

    private final Language language;
    private final ExecutionService runner;
    private final QueryEngines engines;
    private final QueryLog log;
    private final QueryHistoryRepository history;
    private final GraphCatalog graphs;

    QueryTask(
            Language language,
            ExecutionService runner,
            QueryEngines engines,
            QueryLog log,
            QueryHistoryRepository history,
            GraphCatalog graphs) {
        this.language = language;
        this.runner = runner;
        this.engines = engines;
        this.log = log;
        this.history = history;
        this.graphs = graphs;
    }

    @Override
    public String type() {
        return language.task();
    }

    @Override
    public Object run(TaskRun run) {
        Input input = run.input(Input.class);
        QueryHistory entry =
                history.findById(input.history()).orElseThrow(() -> missing("Không còn dòng lịch sử của câu này"));
        if (entry.status() == Status.SUCCESS) {
            return Map.of("message", "Câu đã chạy xong ngay trước khi máy chủ khởi động lại");
        }
        // Chạy lại một câu ghi có thể ghi hai lần, ví dụ thêm hai đỉnh thay vì một.
        if (entry.status() == Status.WRITING) {
            throw conflict("Máy chủ đã dừng đúng lúc câu này đang ghi nên không tự chạy lại. Hãy xem dữ liệu đã "
                    + "được ghi chưa rồi mới chạy tiếp");
        }
        Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
        Query query = new Query(language, input.content(), input.parameters());
        ExecutionService.Watcher watcher = new ExecutionService.Watcher() {
            @Override
            public void alive() {
                run.progress(0);
            }

            @Override
            public boolean stopping() {
                return run.stopping();
            }

            @Override
            public void writing() {
                history.mark(entry.id(), Status.WRITING);
            }

            @Override
            public void undone() {
                history.mark(entry.id(), Status.RUNNING);
            }
        };
        return log.finish(
                entry.id(),
                cost -> runner.runInTask(
                                graph,
                                query.text(),
                                view -> {
                                    cost.of(view);
                                    return engines.run(view, query);
                                },
                                watcher)
                        .summary());
    }

    @Override
    public void failed(TaskRun run) {
        log.failed(run.input(Input.class).history());
    }
}

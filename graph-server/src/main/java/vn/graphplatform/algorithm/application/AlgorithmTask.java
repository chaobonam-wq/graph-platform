package vn.graphplatform.algorithm.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import java.util.function.LongConsumer;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithms;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.query.api.QueryJournal;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Chạy một thuật toán trên toàn đồ thị rồi lưu kết quả dưới số hiệu của tác vụ. */
@Component
class AlgorithmTask implements TaskHandler {
    static final String TYPE = Language.ALGORITHM.task();
    /** Tính xong thì tiến độ là chừng này, phần còn lại dành cho việc lưu. */
    private static final int COMPUTED = 90;

    private static final int SAVED_PER_PERCENT = 20_000;

    /** @param history dòng lịch sử cần báo kết quả */
    record Input(long history, String algorithm, Map<String, Object> params) {}

    private final GlobalAlgorithms algorithms;
    private final AlgorithmResults results;
    private final QueryJournal log;
    private final GraphCatalog graphs;

    AlgorithmTask(GlobalAlgorithms algorithms, AlgorithmResults results, QueryJournal log, GraphCatalog graphs) {
        this.algorithms = algorithms;
        this.results = results;
        this.log = log;
        this.graphs = graphs;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public Object run(TaskRun run) {
        Input input = run.input(Input.class);
        Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
        return log.finish(input.history, cost -> compute(run, graph, input));
    }

    /** Tính rồi lưu ngay trong lúc còn giữ đồ thị đã nạp, vì kết quả đọc thẳng từ đó ra. */
    private Object compute(TaskRun run, Graph graph, Input input) {
        return algorithms.run(graph, input.algorithm, input.params, run::progress, outcome -> {
            save(run, graph, input, outcome);
            return outcome.summary();
        });
    }

    private void save(TaskRun run, Graph graph, Input input, AlgorithmOutcome outcome) {
        LongConsumer progress = saved -> run.progress((int) Math.min(99, COMPUTED + saved / SAVED_PER_PERCENT));
        results.save(graph, run.id(), input.algorithm, outcome.onVertices(), outcome.rows(), progress);
    }

    @Override
    public void failed(TaskRun run) {
        log.failed(run.input(Input.class).history);
    }
}

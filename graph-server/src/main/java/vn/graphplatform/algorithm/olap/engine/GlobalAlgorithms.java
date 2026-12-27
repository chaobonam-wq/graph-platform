package vn.graphplatform.algorithm.olap.engine;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntConsumer;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;

/** Mọi thuật toán tính trên toàn đồ thị. */
@Component
public class GlobalAlgorithms {
    private final Map<String, GlobalAlgorithm> algorithms = new HashMap<>();
    private final ExecutionService runner;
    private final CypherFilter cypherFilter;
    private final AlgorithmMemory algorithmMemory;

    public GlobalAlgorithms(
            List<GlobalAlgorithm.Group> groups,
            ExecutionService runner,
            CypherFilter cypherFilter,
            AlgorithmMemory algorithmMemory) {
        groups.forEach(group -> algorithms.putAll(group.algorithms()));
        this.runner = runner;
        this.cypherFilter = cypherFilter;
        this.algorithmMemory = algorithmMemory;
    }

    /** Báo lỗi nếu không có thuật toán này. */
    public void check(String name) {
        if (!algorithms.containsKey(name)) {
            throw missing("Không có thuật toán '%s'", name);
        }
    }

    /**
     * @param progress nhận số phần trăm đã làm; ném lỗi ra thì việc dừng
     * @param use dùng kết quả. Trong lúc dùng, thuật toán vẫn giữ phần bộ nhớ đã xin, vì các dòng kết quả còn lấy từ đó
     *     ra
     */
    public <T> T run(
            Graph graph,
            String name,
            Map<String, Object> params,
            IntConsumer progress,
            Function<AlgorithmOutcome, T> use) {
        check(name);
        try (AlgorithmRun algorithmRun = new AlgorithmRun(
                graph, new AlgorithmParameters(null, params), runner, cypherFilter, algorithmMemory, progress)) {
            return use.apply(algorithms.get(name).run(algorithmRun));
        }
    }
}

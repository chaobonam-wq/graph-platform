package vn.graphplatform.algorithm.oltp.engine;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.execution.session.LimitedGraphSession;

/** Mọi thuật toán đi từ vài đỉnh. */
@Component
public class LocalAlgorithms {
    private final Map<String, LocalAlgorithm> algorithms = new HashMap<>();

    LocalAlgorithms(List<LocalAlgorithm.Group> groups) {
        groups.forEach(group -> algorithms.putAll(group.algorithms()));
    }

    public void check(String name) {
        if (!algorithms.containsKey(name)) {
            throw missing("Không có thuật toán '%s'", name);
        }
    }

    /** Kết quả ở dạng giao diện đọc được. */
    public Map<String, Object> run(LimitedGraphSession graph, String name, Map<String, Object> values) {
        return find(graph, name, values).show(graph);
    }

    public TraversalResult find(LimitedGraphSession graph, String name, Map<String, Object> values) {
        check(name);
        AlgorithmParameters algorithmParameters = new AlgorithmParameters(graph, values);
        return algorithms
                .get(name)
                .run(new GraphWalker(graph, algorithmParameters.limit("capacity")), algorithmParameters);
    }
}

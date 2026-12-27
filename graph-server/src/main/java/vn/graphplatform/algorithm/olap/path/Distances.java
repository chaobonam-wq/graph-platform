package vn.graphplatform.algorithm.olap.path;

import java.util.Arrays;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.model.Direction;

/** Khoảng cách tính bằng số cạnh, tìm theo chiều rộng. */
@Component
class Distances implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("sssp", Distances::shortest, "kout", Distances::around, "depth", Distances::depth);
    }

    /** Từ một đỉnh đi theo chiều cạnh, mỗi đỉnh cách nó mấy bước. */
    private static AlgorithmOutcome shortest(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        return from(
                algorithmRun,
                inMemoryGraph,
                inMemoryGraph.out,
                algorithmRun.vertex(inMemoryGraph, "sssp.source"),
                Integer.MAX_VALUE);
    }

    /** Các đỉnh cách một đỉnh không quá số bước cho trước. */
    private static AlgorithmOutcome around(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray =
                inMemoryGraph.links(algorithmRun.algorithmParameters.choice("kout.direction", Direction.BOTH));
        return from(
                algorithmRun,
                inMemoryGraph,
                adjacencyArray,
                algorithmRun.vertex(inMemoryGraph, "kout.source"),
                algorithmRun.maxStep());
    }

    private static AlgorithmOutcome from(
            AlgorithmRun algorithmRun,
            InMemoryGraph inMemoryGraph,
            AdjacencyArray adjacencyArray,
            int source,
            int most) {
        int[] distance = BreadthFirstSearch.unvisited(inMemoryGraph.size());
        int reached = BreadthFirstSearch.walk(
                algorithmRun, adjacencyArray, source, most, distance, new int[inMemoryGraph.size()]);
        return AlgorithmOutcome.distances(inMemoryGraph, distance).with("reached", reached);
    }

    /**
     * Trong mỗi phần liền nhau, lấy một đỉnh ở rìa làm tầng 1 rồi đếm tầng của các đỉnh còn lại, không xét chiều cạnh.
     * Rìa là đỉnh xa nhất tính từ đỉnh đầu tiên của phần đó.
     */
    private static AlgorithmOutcome depth(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray = inMemoryGraph.both();
        int[] first = BreadthFirstSearch.unvisited(inMemoryGraph.size());
        int[] depth = BreadthFirstSearch.unvisited(inMemoryGraph.size());
        int[] queue = new int[inMemoryGraph.size()];
        int done = 0;
        for (int v = 0; v < inMemoryGraph.size(); v++) {
            if (first[v] >= 0) {
                continue;
            }
            int reached = BreadthFirstSearch.walk(algorithmRun, adjacencyArray, v, Integer.MAX_VALUE, first, queue);
            int edge = queue[0];
            for (int i = 1; i < reached; i++) {
                int other = queue[i];
                if (first[other] > first[edge] || first[other] == first[edge] && other < edge) {
                    edge = other;
                }
            }
            BreadthFirstSearch.walk(algorithmRun, adjacencyArray, edge, Integer.MAX_VALUE, depth, queue);
            done += reached;
            algorithmRun.progress(done, inMemoryGraph.size());
        }
        for (int v = 0; v < depth.length; v++) {
            depth[v]++;
        }
        return AlgorithmOutcome.distances(inMemoryGraph, depth)
                .with("deepest", Arrays.stream(depth).max().orElse(0));
    }
}

package vn.graphplatform.algorithm.olap.community;

import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.algorithm.olap.engine.UnionFind;

/** Chia đồ thị thành các phần rời nhau. */
@Component
class Components implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("wcc", Components::weak, "scc", Components::strong);
    }

    /** Hai đỉnh cùng phần nếu có đường nối, không xét chiều cạnh. */
    private static AlgorithmOutcome weak(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        return AlgorithmOutcome.groups(inMemoryGraph, UnionFind.connected(algorithmRun, inMemoryGraph.out, null));
    }

    /**
     * Hai đỉnh cùng phần nếu đi theo chiều cạnh thì tới được nhau. Dùng thuật toán Tarjan, viết bằng vòng lặp vì đường
     * đi dài sẽ làm tràn ngăn xếp nếu gọi đệ quy.
     */
    private static AlgorithmOutcome strong(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray out = inMemoryGraph.out;
        int size = inMemoryGraph.size();
        int[] order = BreadthFirstSearch.unvisited(size);
        int[] low = new int[size];
        int[] group = BreadthFirstSearch.unvisited(size);
        int[] open = new int[size];
        int[] path = new int[size];
        int[] next = new int[size];
        int seen = 0;
        int opened = 0;
        for (int start = 0; start < size; start++) {
            if (order[start] >= 0) {
                continue;
            }
            int deep = 0;
            path[0] = start;
            while (deep >= 0) {
                int v = path[deep];
                if (order[v] < 0) {
                    if (seen % 4096 == 0) {
                        algorithmRun.progress(seen, size);
                    }
                    order[v] = low[v] = seen++;
                    next[v] = out.start()[v];
                    open[opened++] = v;
                }
                if (next[v] < out.start()[v + 1]) {
                    int to = out.to()[next[v]++];
                    if (order[to] < 0) {
                        path[++deep] = to;
                    } else if (group[to] < 0) {
                        low[v] = Math.min(low[v], order[to]);
                    }
                    continue;
                }
                if (low[v] == order[v]) {
                    do {
                        group[open[--opened]] = v;
                    } while (open[opened] != v);
                }
                if (--deep >= 0) {
                    low[path[deep]] = Math.min(low[path[deep]], low[v]);
                }
            }
        }
        return AlgorithmOutcome.groups(inMemoryGraph, group);
    }
}

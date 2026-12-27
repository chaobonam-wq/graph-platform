package vn.graphplatform.algorithm.olap.community;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/**
 * Những chỗ mà mất đi thì đồ thị đứt rời. Không xét chiều cạnh. Đi sâu dần từ một đỉnh (Hopcroft–Tarjan): phần nằm dưới
 * một đỉnh mà không có cạnh nào vòng lên trên nó thì chỉ dính với phần còn lại qua đỉnh ấy. Viết bằng vòng lặp vì đường
 * dài sẽ làm tràn ngăn xếp nếu gọi đệ quy.
 */
@Component
class CutPoints implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("articulation_points", CutPoints::vertices, "bridges", CutPoints::edges);
    }

    /** Những đỉnh mà bỏ đi thì phần chứa nó đứt thành nhiều mảnh. Giá trị là số mảnh. */
    private static AlgorithmOutcome vertices(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        Search search = new Search(algorithmRun, inMemoryGraph.simple());
        long[] pieces = new long[inMemoryGraph.size()];
        int count = 0;
        for (int v = 0; v < pieces.length; v++) {
            // Đỉnh xuất phát không có phần nào ở trên nó.
            pieces[v] = search.cut[v] + (search.parent[v] < 0 ? 0 : 1);
            if (pieces[v] < 2) {
                pieces[v] = -1;
            } else {
                count++;
            }
        }
        return AlgorithmOutcome.counts(inMemoryGraph, pieces).with("found", count);
    }

    /**
     * Những cạnh mà bỏ đi thì hai đầu không còn đường tới nhau. Cạnh tách ra hai phần càng đều nhau càng đứng trước.
     */
    private static AlgorithmOutcome edges(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray = inMemoryGraph.simple();
        Search search = new Search(algorithmRun, adjacencyArray);
        List<Integer> below = new ArrayList<>();
        for (int v = 0; v < inMemoryGraph.size(); v++) {
            if (search.parent[v] >= 0
                    && search.low[v] == search.order[v]
                    && single(inMemoryGraph.both(), v, search.parent[v])) {
                below.add(v);
            }
        }
        below.sort(Comparator.<Integer>comparingInt(
                        v -> -Math.min(search.under[v], search.under[search.root[v]] - search.under[v]))
                .thenComparingInt(v -> v));
        return AlgorithmOutcome.rows(
                        false,
                        below.stream()
                                .map(v -> new Row(
                                        inMemoryGraph.id(search.parent[v]),
                                        List.of(inMemoryGraph.id(search.parent[v]), inMemoryGraph.id(v))))
                                .toList())
                .with("found", below.size());
    }

    /** Hai đỉnh chỉ nối nhau bằng đúng một cạnh. */
    private static boolean single(AdjacencyArray both, int from, int to) {
        int count = 0;
        for (int i = both.start()[from]; i < both.start()[from + 1]; i++) {
            if (both.to()[i] == to) {
                count++;
            }
        }
        return count == 1;
    }

    private static final class Search {
        /** Thứ tự gặp từng đỉnh. */
        private final int[] order;
        /** Đỉnh gặp sớm nhất mà phần nằm dưới đỉnh này vòng lên được. */
        private final int[] low;

        private final int[] parent;
        private final int[] root;
        /** Số đỉnh nằm dưới, kể cả chính nó. */
        private final int[] under;
        /** Số phần nằm dưới chỉ dính với phần còn lại qua đỉnh này. */
        private final int[] cut;

        Search(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray) {
            int size = adjacencyArray.size();
            algorithmRun.reserve(8L * Integer.BYTES * size);
            order = BreadthFirstSearch.unvisited(size);
            low = new int[size];
            parent = BreadthFirstSearch.unvisited(size);
            root = new int[size];
            under = new int[size];
            cut = new int[size];
            int[] next = adjacencyArray.start().clone();
            int seen = 0;
            for (int start = 0; start < size; start++) {
                if (order[start] >= 0) {
                    continue;
                }
                int v = start;
                while (v >= 0) {
                    if (order[v] < 0) {
                        if (seen % 4096 == 0) {
                            algorithmRun.progress(seen, size);
                        }
                        order[v] = low[v] = seen++;
                        under[v] = 1;
                        root[v] = start;
                    }
                    if (next[v] < adjacencyArray.start()[v + 1]) {
                        int to = adjacencyArray.to()[next[v]++];
                        if (order[to] < 0) {
                            parent[to] = v;
                            v = to;
                        } else if (to != parent[v]) {
                            low[v] = Math.min(low[v], order[to]);
                        }
                        continue;
                    }
                    int up = parent[v];
                    if (up >= 0) {
                        low[up] = Math.min(low[up], low[v]);
                        under[up] += under[v];
                        if (low[v] >= order[up]) {
                            cut[up]++;
                        }
                    }
                    v = up;
                }
            }
        }
    }
}

package vn.graphplatform.algorithm.olap.structure;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.algorithm.olap.engine.UnionFind;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/**
 * Bộ khung của đồ thị: giữ ít cạnh nhất mà những đỉnh vốn nối được với nhau vẫn nối được, và tổng trọng số nhỏ nhất
 * (Kruskal). Dùng khi đi dây, làm đường, hoặc muốn nhìn một mạng dày cho gọn. Không xét chiều cạnh.
 */
@Component
class SpanningTree implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("minimum_spanning_tree", SpanningTree::run);
    }

    private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
        String property = algorithmRun.algorithmParameters.text("spanning_tree.weight_property");
        boolean largest = algorithmRun.algorithmParameters.flag("spanning_tree.largest", false);
        check(property != null, "Hãy chọn thuộc tính làm trọng số");
        InMemoryGraph inMemoryGraph = algorithmRun.load(property);
        AdjacencyArray adjacencyArray = inMemoryGraph.out;
        int count = adjacencyArray.to().length;
        algorithmRun.reserve(2L * Long.BYTES * count);
        int[] from = new int[count];
        for (int v = 0; v < adjacencyArray.size(); v++) {
            Arrays.fill(from, adjacencyArray.start()[v], adjacencyArray.start()[v + 1], v);
        }
        // Cạnh không ghi trọng số thì không biết là đắt hay rẻ, nên không dùng.
        Integer[] order = IntStream.range(0, count)
                .filter(i -> !Double.isNaN(adjacencyArray.weight()[i]))
                .boxed()
                .toArray(Integer[]::new);
        Comparator<Integer> light =
                Comparator.comparingDouble(i -> adjacencyArray.weight()[i]);
        Arrays.parallelSort(order, (largest ? light.reversed() : light).thenComparingInt(i -> i));
        int[] parent = IntStream.range(0, inMemoryGraph.size()).toArray();
        List<Row> rows = new ArrayList<>();
        double total = 0;
        for (int at = 0; at < order.length; at++) {
            if (at % 4096 == 0) {
                algorithmRun.progress(at, order.length);
            }
            int edge = order[at];
            int a = UnionFind.root(parent, from[edge]);
            int b = UnionFind.root(parent, adjacencyArray.to()[edge]);
            if (a == b) {
                continue;
            }
            parent[Math.max(a, b)] = Math.min(a, b);
            total += adjacencyArray.weight()[edge];
            rows.add(new Row(
                    inMemoryGraph.id(from[edge]),
                    List.of(
                            inMemoryGraph.id(from[edge]),
                            inMemoryGraph.id(adjacencyArray.to()[edge]))));
        }
        return AlgorithmOutcome.rows(false, rows)
                .with("edges", rows.size())
                .with("weight", total)
                .with("groups", inMemoryGraph.size() - rows.size())
                .with("skipped", count - order.length);
    }
}

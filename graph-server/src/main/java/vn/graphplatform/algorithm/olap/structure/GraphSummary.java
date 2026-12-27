package vn.graphplatform.algorithm.olap.structure;

import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.community.Triangles;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.algorithm.olap.engine.UnionFind;

/** Những con số nói lên hình dáng của cả đồ thị, hoặc của phần được lọc ra. Nên xem trước khi chọn thuật toán khác. */
@Component
class GraphSummary implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("subgraph_stat", GraphSummary::run);
    }

    /** Kèm theo số hàng xóm của từng đỉnh, vì đỉnh nhiều hàng xóm nhất là thứ người ta hỏi tiếp ngay sau đó. */
    private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray = inMemoryGraph.simple();
        int size = inMemoryGraph.size();
        long[] degree =
                IntStream.range(0, size).mapToLong(adjacencyArray::degree).toArray();
        long pairs = adjacencyArray.to().length / 2;
        long triangles =
                LongStream.of(Triangles.triangles(algorithmRun, adjacencyArray)).sum() / 3;
        // Mỗi đỉnh có d hàng xóm là chỗ gặp nhau của d(d-1)/2 cặp; cặp nào cũng quen nhau thì thành tam giác.
        double corners =
                LongStream.of(degree).mapToDouble(d -> d * (d - 1.0) / 2).sum();
        int[] parts = UnionFind.connected(algorithmRun, inMemoryGraph.out, null);
        int[] sizes = new int[size];
        for (int part : parts) {
            sizes[part]++;
        }
        return AlgorithmOutcome.counts(inMemoryGraph, degree)
                .with("vertices", size)
                .with("edges", inMemoryGraph.out.to().length)
                .with("average_degree", size == 0 ? 0 : 2.0 * pairs / size)
                .with("density", size < 2 ? 0 : 2.0 * pairs / size / (size - 1))
                .with("isolated", LongStream.of(degree).filter(d -> d == 0).count())
                .with("groups", IntStream.of(sizes).filter(count -> count > 0).count())
                .with("largest", IntStream.of(sizes).max().orElse(0))
                .with("triangles", triangles)
                .with("transitivity", corners == 0 ? 0 : 3 * triangles / corners);
    }
}

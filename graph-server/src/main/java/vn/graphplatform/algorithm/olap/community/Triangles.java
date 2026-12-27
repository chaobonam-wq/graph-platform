package vn.graphplatform.algorithm.olap.community;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;

/** Các đỉnh gắn với nhau chặt tới đâu. Không xét chiều cạnh; hai đỉnh nối nhau bằng nhiều cạnh chỉ tính là một. */
@Component
public class Triangles implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of(
                "triangle_count",
                Triangles::count,
                "clustering_coefficient",
                Triangles::clustering,
                "kcore",
                Triangles::core,
                "jaccard",
                Triangles::similar);
    }

    /** Mỗi đỉnh nằm trong bao nhiêu tam giác. */
    private static AlgorithmOutcome count(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        long[] triangles = triangles(algorithmRun, inMemoryGraph.simple());
        return AlgorithmOutcome.counts(inMemoryGraph, triangles)
                .with("triangles", LongStream.of(triangles).sum() / 3);
    }

    /** Trong các cặp hàng xóm của đỉnh, bao nhiêu phần cũng nối với nhau. */
    private static AlgorithmOutcome clustering(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        long[] triangles = triangles(algorithmRun, inMemoryGraph.simple());
        double[] scores = IntStream.range(0, inMemoryGraph.size())
                .mapToDouble(v -> {
                    double degree = inMemoryGraph.simple().degree(v);
                    return degree < 2 ? 0 : 2 * triangles[v] / (degree * (degree - 1));
                })
                .toArray();
        return AlgorithmOutcome.scores(inMemoryGraph, scores)
                .with("average", Arrays.stream(scores).average().orElse(0));
    }

    /**
     * Mỗi cạnh chỉ xét theo hướng từ đỉnh ít hàng xóm sang đỉnh nhiều hàng xóm hơn, nên mỗi tam giác gặp đúng một lần,
     * và đỉnh có rất nhiều hàng xóm không làm chậm việc này.
     */
    public static long[] triangles(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray) {
        int size = adjacencyArray.size();
        int[] start = new int[size + 1];
        int[] to = new int[adjacencyArray.to().length / 2];
        int at = 0;
        for (int v = 0; v < size; v++) {
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                int other = adjacencyArray.to()[i];
                if (adjacencyArray.degree(v) < adjacencyArray.degree(other)
                        || adjacencyArray.degree(v) == adjacencyArray.degree(other) && v < other) {
                    to[at++] = other;
                }
            }
            start[v + 1] = at;
        }
        AtomicLongArray triangles = new AtomicLongArray(size);
        AtomicInteger done = new AtomicInteger();
        algorithmRun.each(size, v -> {
            for (int i = start[v]; i < start[v + 1]; i++) {
                int other = to[i];
                int a = start[v];
                int b = start[other];
                while (a < start[v + 1] && b < start[other + 1]) {
                    if (to[a] == to[b]) {
                        triangles.incrementAndGet(v);
                        triangles.incrementAndGet(other);
                        triangles.incrementAndGet(to[a]);
                        a++;
                        b++;
                    } else if (to[a] < to[b]) {
                        a++;
                    } else {
                        b++;
                    }
                }
            }
            int count = done.incrementAndGet();
            if (count % 1024 == 0) {
                algorithmRun.progress(count, size);
            }
        });
        return IntStream.range(0, size).mapToLong(triangles::get).toArray();
    }

    /** Phần còn lại sau khi bỏ dần những đỉnh có ít hơn k hàng xóm. Giá trị là số hàng xóm của đỉnh trong phần đó. */
    private static AlgorithmOutcome core(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int least = (int) algorithmRun.algorithmParameters.whole("kcore.degree_k", 3, 1, Integer.MAX_VALUE);
        AdjacencyArray adjacencyArray = inMemoryGraph.simple();
        int size = inMemoryGraph.size();
        long[] degree =
                IntStream.range(0, size).mapToLong(adjacencyArray::degree).toArray();
        int[] removed = new int[size];
        int count = 0;
        for (int v = 0; v < size; v++) {
            if (degree[v] < least) {
                removed[count++] = v;
            }
        }
        for (int at = 0; at < count; at++) {
            if (at % 4096 == 0) {
                algorithmRun.alive();
            }
            int v = removed[at];
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                if (degree[adjacencyArray.to()[i]]-- == least) {
                    removed[count++] = adjacencyArray.to()[i];
                }
            }
        }
        for (int at = 0; at < count; at++) {
            degree[removed[at]] = -1;
        }
        return AlgorithmOutcome.counts(inMemoryGraph, degree).with("vertices", size - count);
    }

    /** Hàng xóm của từng đỉnh giống hàng xóm của một đỉnh cho trước tới đâu: phần chung chia cho phần gộp lại. */
    private static AlgorithmOutcome similar(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int source = algorithmRun.vertex(inMemoryGraph, "jaccard.source");
        AdjacencyArray adjacencyArray = inMemoryGraph.simple();
        int[] common = new int[inMemoryGraph.size()];
        for (int i = adjacencyArray.start()[source]; i < adjacencyArray.start()[source + 1]; i++) {
            int middle = adjacencyArray.to()[i];
            for (int j = adjacencyArray.start()[middle]; j < adjacencyArray.start()[middle + 1]; j++) {
                common[adjacencyArray.to()[j]]++;
            }
        }
        return AlgorithmOutcome.scores(
                inMemoryGraph,
                IntStream.range(0, common.length)
                        .mapToDouble(v -> v == source || common[v] == 0
                                ? Double.NaN
                                : (double) common[v]
                                        / (adjacencyArray.degree(source) + adjacencyArray.degree(v) - common[v]))
                        .toArray());
    }
}

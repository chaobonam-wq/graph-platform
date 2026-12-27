package vn.graphplatform.algorithm.olap.centrality;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.model.Direction;

/** Đỉnh nằm ở trung tâm tới đâu, theo năm cách hiểu. */
@Component
class Centrality implements GlobalAlgorithm.Group {
    /** Chia các đỉnh xuất phát thành số phần cố định, để dùng bao nhiêu luồng thì kết quả cũng như nhau. */
    private static final int PARTS = 16;

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of(
                "degree",
                Centrality::degree,
                "closeness_centrality",
                Centrality::closeness,
                "betweenness_centrality",
                Centrality::betweenness,
                "stress_centrality",
                Centrality::stress,
                "eigenvector_centrality",
                Centrality::eigenvector);
    }

    /** Có bao nhiêu cạnh. */
    private static AlgorithmOutcome degree(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        Direction direction = algorithmRun.algorithmParameters.choice("degree.direction", Direction.OUT);
        return AlgorithmOutcome.counts(
                inMemoryGraph,
                IntStream.range(0, inMemoryGraph.size())
                        .mapToLong(v -> switch (direction) {
                            case OUT -> inMemoryGraph.out.degree(v);
                            case IN -> inMemoryGraph.in.degree(v);
                            case BOTH -> inMemoryGraph.out.degree(v) + inMemoryGraph.in.degree(v);
                        })
                        .toArray());
    }

    /**
     * Các đỉnh khác đi tới nó gần hay xa: số đỉnh tới được chia cho tổng khoảng cách. Đỉnh ở một cụm nhỏ tách rời dễ có
     * điểm cao, nên công thức của Wasserman và Faust nhân thêm tỷ lệ đỉnh tới được.
     */
    private static AlgorithmOutcome closeness(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        boolean improved = algorithmRun.algorithmParameters.flag("closeness_centrality.wf_improved", true);
        int size = inMemoryGraph.size();
        int[] sources = algorithmRun.sample(
                size, algorithmRun.algorithmParameters.real("closeness_centrality.sample_rate", 1, 1));
        boolean[] chosen = new boolean[size];
        for (int source : sources) {
            chosen[source] = true;
        }
        AtomicLongArray total = new AtomicLongArray(size);
        AtomicLongArray reached = new AtomicLongArray(size);
        fromEach(algorithmRun, sources, part -> new DistanceSums(algorithmRun, inMemoryGraph, total, reached)::addFrom);
        double[] scores = new double[size];
        for (int v = 0; v < size; v++) {
            double near = reached.get(v);
            if (near == 0) {
                continue;
            }
            double others = sources.length - (chosen[v] ? 1 : 0);
            double share = improved ? near / others : 1;
            scores[v] = near / total.get(v) * share;
        }
        return AlgorithmOutcome.scores(inMemoryGraph, scores).with("sources", sources.length);
    }

    /**
     * Có bao nhiêu phần đường ngắn nhất giữa các cặp đỉnh khác đi qua nó, theo thuật toán Brandes. Hai đỉnh nối nhau
     * bằng nhiều cạnh thì chỉ tính là một đường.
     */
    private static AlgorithmOutcome betweenness(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        boolean endpoints = algorithmRun.algorithmParameters.flag("betweenness_centrality.use_endpoint", false);
        int size = inMemoryGraph.size();
        int[] sources = algorithmRun.sample(
                size, algorithmRun.algorithmParameters.real("betweenness_centrality.sample_rate", 1, 1));
        double[] scores = through(algorithmRun, inMemoryGraph, sources, true, endpoints);
        double pairs = endpoints ? (double) size * (size - 1) : (size - 1.0) * (size - 2.0);
        double scale = pairs <= 0 ? 0 : (double) size / sources.length / pairs;
        return AlgorithmOutcome.scores(
                        inMemoryGraph,
                        Arrays.stream(scores).map(score -> score * scale).toArray())
                .with("sources", sources.length);
    }

    /**
     * Có bao nhiêu đường ngắn nhất giữa các đỉnh khác đi qua nó. Như Betweenness, nhưng đếm số đường chứ không tính
     * phần.
     */
    private static AlgorithmOutcome stress(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int size = inMemoryGraph.size();
        int[] sources =
                algorithmRun.sample(size, algorithmRun.algorithmParameters.real("stress_centrality.sample_rate", 1, 1));
        double[] scores = through(algorithmRun, inMemoryGraph, sources, false, false);
        double scale = (double) size / Math.max(1, sources.length);
        return AlgorithmOutcome.scores(
                        inMemoryGraph,
                        Arrays.stream(scores).map(score -> score * scale).toArray())
                .with("sources", sources.length);
    }

    /**
     * Đỉnh quan trọng khi hàng xóm của nó quan trọng (Power Iteration). Mỗi vòng, một đỉnh nhận điểm của các hàng xóm
     * và giữ lại điểm cũ; giữ lại để điểm không nhảy qua nhảy lại mãi giữa hai nhóm đỉnh. Bình phương các điểm cộng lại
     * bằng 1.
     */
    private static AlgorithmOutcome eigenvector(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray from = inMemoryGraph.links(
                algorithmRun.algorithmParameters.choice("eigenvector_centrality.direction", Direction.IN));
        double enough = algorithmRun.algorithmParameters.real("eigenvector_centrality.diff_threshold", 0.000001, 1);
        int size = inMemoryGraph.size();
        double[] score = new double[size];
        Arrays.fill(score, 1 / Math.sqrt(size));
        double[] next = new double[size];
        double change = Double.MAX_VALUE;
        int step = 0;
        while (step < algorithmRun.maxStep() && change > enough) {
            double[] now = score;
            double[] then = next;
            algorithmRun.each(size, v -> {
                double sum = now[v];
                for (int i = from.start()[v]; i < from.start()[v + 1]; i++) {
                    sum += now[from.to()[i]];
                }
                then[v] = sum;
            });
            double length = Math.sqrt(algorithmRun.sum(size, v -> then[v] * then[v]));
            algorithmRun.each(size, v -> then[v] /= length);
            change = algorithmRun.sum(size, v -> Math.abs(then[v] - now[v]));
            score = then;
            next = now;
            algorithmRun.progress(++step, algorithmRun.maxStep());
        }
        return AlgorithmOutcome.scores(inMemoryGraph, score).with("steps", step).with("converged", change <= enough);
    }

    /**
     * Đi từ từng đỉnh trong {@code sources}, rồi lần ngược lại để cộng cho mỗi đỉnh những đường ngắn nhất đi qua nó.
     *
     * @param shares giữa hai đỉnh có k đường ngắn nhất thì mỗi đường chỉ tính một phần k; false là tính mỗi đường một
     * @param endpoints tính cả hai đầu của đường
     */
    private static double[] through(
            AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, int[] sources, boolean shares, boolean endpoints) {
        int size = inMemoryGraph.size();
        AdjacencyArray links = inMemoryGraph.out.distinct();
        double[][] parts = new double[PARTS][];
        fromEach(algorithmRun, sources, part -> {
            ShortestPathCounter counter = new ShortestPathCounter(algorithmRun, links, shares, endpoints);
            parts[part] = counter.sum;
            return counter::addPathsFrom;
        });
        double[] all = new double[size];
        for (double[] part : parts) {
            for (int v = 0; part != null && v < size; v++) {
                all[v] += part[v];
            }
        }
        return all;
    }

    /** @param worker tạo việc phải làm với từng đỉnh xuất phát; mỗi phần chỉ tạo một lần để dùng lại các mảng */
    private static void fromEach(AlgorithmRun algorithmRun, int[] sources, IntFunction<IntConsumer> worker) {
        AtomicInteger done = new AtomicInteger();
        algorithmRun.share(Math.min(PARTS, sources.length), part -> {
            IntConsumer work = worker.apply(part);
            for (int i = part; i < sources.length; i += PARTS) {
                work.accept(sources[i]);
                algorithmRun.progress(done.incrementAndGet(), sources.length);
            }
        });
    }

    /** Cộng khoảng cách từ mỗi đỉnh xuất phát tới mọi đỉnh nó đi tới. Mỗi luồng giữ một cái để dùng lại các mảng. */
    private static final class DistanceSums {
        private final AlgorithmRun algorithmRun;
        private final InMemoryGraph graph;
        private final AtomicLongArray total;
        private final AtomicLongArray reached;
        private final int[] distance;
        private final int[] queue;

        DistanceSums(AlgorithmRun algorithmRun, InMemoryGraph graph, AtomicLongArray total, AtomicLongArray reached) {
            this.algorithmRun = algorithmRun;
            this.graph = graph;
            this.total = total;
            this.reached = reached;
            this.distance = new int[graph.size()];
            this.queue = new int[graph.size()];
        }

        void addFrom(int source) {
            Arrays.fill(distance, -1);
            int count = BreadthFirstSearch.walk(algorithmRun, graph.out, source, Integer.MAX_VALUE, distance, queue);
            for (int i = 1; i < count; i++) {
                total.addAndGet(queue[i], distance[queue[i]]);
                reached.incrementAndGet(queue[i]);
            }
        }
    }
}

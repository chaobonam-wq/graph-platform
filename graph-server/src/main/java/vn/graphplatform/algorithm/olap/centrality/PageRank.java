package vn.graphplatform.algorithm.olap.centrality;

import java.util.Arrays;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;

/** Đỉnh quan trọng là đỉnh được nhiều đỉnh quan trọng trỏ tới. */
@Component
class PageRank implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("pagerank", PageRank::global, "ppr", PageRank::personal, "hits", PageRank::hits);
    }

    private enum Score {
        AUTHORITY,
        HUB
    }

    /** Điểm của cả đồ thị cộng lại bằng 1. */
    private static AlgorithmOutcome global(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        double[] home = new double[inMemoryGraph.size()];
        Arrays.fill(home, 1.0 / inMemoryGraph.size());
        return spread(algorithmRun, inMemoryGraph, home, "pagerank");
    }

    /** Như PageRank, nhưng luôn quay về một đỉnh, nên điểm nói lên các đỉnh khác gần đỉnh đó tới đâu. */
    private static AlgorithmOutcome personal(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        double[] home = new double[inMemoryGraph.size()];
        home[algorithmRun.vertex(inMemoryGraph, "ppr.source")] = 1;
        return spread(algorithmRun, inMemoryGraph, home, "ppr");
    }

    /**
     * Mỗi đỉnh có hai điểm (Kleinberg): nguồn tin tốt khi được nhiều trang chỉ dẫn tốt trỏ tới, trang chỉ dẫn tốt khi
     * trỏ tới nhiều nguồn tin tốt. Bình phương các điểm mỗi loại cộng lại bằng 1.
     */
    private static AlgorithmOutcome hits(AlgorithmRun algorithmRun) {
        Score wanted = algorithmRun.algorithmParameters.choice("hits.score", Score.AUTHORITY);
        double enough = algorithmRun.algorithmParameters.real("hits.diff_threshold", 0.000001, 1);
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int size = inMemoryGraph.size();
        double[] authority = new double[size];
        double[] hub = new double[size];
        double[] old = new double[size];
        Arrays.fill(hub, 1);
        double change = Double.MAX_VALUE;
        int step = 0;
        while (step < algorithmRun.maxStep() && change > enough) {
            System.arraycopy(authority, 0, old, 0, size);
            gather(algorithmRun, inMemoryGraph.in, hub, authority);
            gather(algorithmRun, inMemoryGraph.out, authority, hub);
            change = algorithmRun.sum(size, v -> Math.abs(authority[v] - old[v]));
            algorithmRun.progress(++step, algorithmRun.maxStep());
        }
        return AlgorithmOutcome.scores(inMemoryGraph, wanted == Score.HUB ? hub : authority)
                .with("steps", step)
                .with("converged", change <= enough);
    }

    /** Điểm mới của mỗi đỉnh là tổng điểm của các đỉnh ở đầu kia, rồi chia đều lại cho độ dài bằng 1. */
    private static void gather(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray, double[] from, double[] into) {
        algorithmRun.each(into.length, v -> {
            double sum = 0;
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                sum += from[adjacencyArray.to()[i]];
            }
            into[v] = sum;
        });
        double length = Math.sqrt(algorithmRun.sum(into.length, v -> into[v] * into[v]));
        if (length > 0) {
            algorithmRun.each(into.length, v -> into[v] /= length);
        }
    }

    /**
     * Hình dung một người đi ngẫu nhiên theo cạnh: mỗi bước, họ đi tiếp với xác suất {@code damping}, còn không thì
     * nhảy tới một đỉnh theo xác suất {@code home}. Hết đường đi thì cũng nhảy. Điểm là xác suất họ đang đứng ở đỉnh
     * đó.
     */
    private static AlgorithmOutcome spread(
            AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, double[] home, String prefix) {
        double damping = algorithmRun.algorithmParameters.real(prefix + ".damping", 0.85, 1);
        double enough = algorithmRun.algorithmParameters.real(prefix + ".diff_threshold", 0.00001, 1);
        int size = inMemoryGraph.size();
        int[] from = inMemoryGraph.in.to();
        double[] rank = home.clone();
        double[] share = new double[size];
        double[] next = new double[size];
        double change = Double.MAX_VALUE;
        int step = 0;
        while (step < algorithmRun.maxStep() && change > enough) {
            double[] now = rank;
            double[] then = next;
            algorithmRun.each(
                    size, v -> share[v] = inMemoryGraph.out.degree(v) == 0 ? 0 : now[v] / inMemoryGraph.out.degree(v));
            double stuck = algorithmRun.sum(size, v -> inMemoryGraph.out.degree(v) == 0 ? now[v] : 0);
            algorithmRun.each(size, v -> {
                double coming = 0;
                for (int i = inMemoryGraph.in.start()[v]; i < inMemoryGraph.in.start()[v + 1]; i++) {
                    coming += share[from[i]];
                }
                then[v] = damping * coming + (1 - damping + damping * stuck) * home[v];
            });
            change = algorithmRun.sum(size, v -> Math.abs(then[v] - now[v]));
            rank = then;
            next = now;
            algorithmRun.progress(++step, algorithmRun.maxStep());
        }
        return AlgorithmOutcome.scores(inMemoryGraph, rank).with("steps", step).with("converged", change <= enough);
    }
}

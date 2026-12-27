package vn.graphplatform.algorithm.olap.community;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/** Tìm nhóm bằng cách lan nhãn: ban đầu mỗi đỉnh một nhãn riêng, rồi mỗi đỉnh theo nhãn phổ biến quanh nó. */
@Component
public class LabelPropagation implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("lpa", LabelPropagation::one, "slpa", LabelPropagation::many);
    }

    /**
     * Mỗi đỉnh thuộc một nhóm. Đỉnh chỉ đổi khi có nhãn phổ biến hơn hẳn nhãn đang giữ, nên lần đổi nào cũng tăng số
     * cạnh nối hai đỉnh cùng nhãn, và việc này chắc chắn dừng.
     */
    private static AlgorithmOutcome one(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray = inMemoryGraph.both();
        int size = inMemoryGraph.size();
        int[] label = IntStream.range(0, size).toArray();
        int[] votes = new int[size];
        // Đi theo thứ tự trong kho thì một nhãn dễ chạy dọc theo các đỉnh liền nhau.
        int[] order = algorithmRun.shuffled(size);
        boolean changed = true;
        int step = 0;
        while (changed && step < algorithmRun.maxStep()) {
            changed = false;
            for (int at = 0; at < size; at++) {
                if (at % 4096 == 0) {
                    algorithmRun.alive();
                }
                int v = order[at];
                int best = label[v];
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    if (adjacencyArray.to()[i] != v) {
                        votes[label[adjacencyArray.to()[i]]]++;
                    }
                }
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    int other = label[adjacencyArray.to()[i]];
                    if (votes[other] > votes[best]
                            || votes[other] == votes[best] && best != label[v] && lot(other, v) < lot(best, v)) {
                        best = other;
                    }
                }
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    votes[label[adjacencyArray.to()[i]]] = 0;
                }
                changed |= best != label[v];
                label[v] = best;
            }
            algorithmRun.progress(++step, algorithmRun.maxStep());
        }
        return AlgorithmOutcome.groups(inMemoryGraph, label).with("steps", step).with("converged", !changed);
    }

    private enum Speak {
        MAX,
        RANDOM
    }

    /**
     * Mỗi đỉnh có thể thuộc vài nhóm. Mỗi vòng, từng hàng xóm nói ra một nhãn mà nó nhớ, đỉnh nhớ thêm nhãn nghe được
     * nhiều nhất. Cuối cùng giữ lại {@code slpa.k} nhãn nhớ nhiều nhất.
     */
    private static AlgorithmOutcome many(AlgorithmRun algorithmRun) {
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int most = (int) algorithmRun.algorithmParameters.whole("slpa.k", 10, 1, 1000);
        Speak speak = algorithmRun.algorithmParameters.choice("slpa.select_method", Speak.MAX);
        AdjacencyArray adjacencyArray = inMemoryGraph.both();
        int size = inMemoryGraph.size();
        int steps = algorithmRun.maxStep();
        algorithmRun.reserve(4L * size * steps);
        int[][] memory = new int[steps + 1][];
        memory[0] = IntStream.range(0, size).toArray();
        int[] said = memory[0].clone();
        for (int step = 1; step <= steps; step++) {
            int now = step;
            int[] heard = memory[step] = new int[size];
            algorithmRun.each(size, v -> {
                int[] labels = new int[adjacencyArray.degree(v)];
                int count = 0;
                SplittableRandom random = speak == Speak.RANDOM ? new SplittableRandom((long) now * size + v) : null;
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    int other = adjacencyArray.to()[i];
                    if (other != v) {
                        labels[count++] = random == null ? said[other] : memory[random.nextInt(now)][other];
                    }
                }
                heard[v] = count == 0 ? v : ranked(labels, count, v).getFirst();
            });
            if (speak == Speak.MAX) {
                algorithmRun.each(
                        size, v -> said[v] = remembered(memory, now, v).getFirst());
            }
            algorithmRun.progress(step, steps);
        }
        List<Row> rows = new ArrayList<>(size);
        for (int v = 0; v < size; v++) {
            List<Integer> labels = remembered(memory, steps, v);
            rows.add(new Row(
                    inMemoryGraph.id(v),
                    labels.stream().limit(most).map(inMemoryGraph::id).toList()));
        }
        return AlgorithmOutcome.rows(true, rows);
    }

    /**
     * Thăm của một nhãn khi đỉnh này phải chọn giữa vài nhãn phổ biến ngang nhau; nhỏ nhất thì thắng. Hai nhãn không
     * bao giờ có thăm bằng nhau, và lần nào chạy cũng vậy. Nếu luôn chọn nhãn nhỏ nhất thì nhãn đó sẽ tràn ra cả đồ
     * thị.
     */
    public static long lot(int label, int vertex) {
        int mixed = (label * 0x9E3779B9 ^ vertex) * 0x85EBCA6B;
        return (long) (mixed ^ mixed >>> 15) << 32 | label;
    }

    private static List<Integer> remembered(int[][] memory, int last, int vertex) {
        return ranked(
                IntStream.rangeClosed(0, last).map(step -> memory[step][vertex]).toArray(), last + 1, vertex);
    }

    /** Các nhãn khác nhau trong {@code count} ô đầu, nhiều đứng trước. */
    private static List<Integer> ranked(int[] labels, int count, int vertex) {
        Map<Integer, Integer> votes = new HashMap<>();
        for (int i = 0; i < count; i++) {
            votes.merge(labels[i], 1, Integer::sum);
        }
        return votes.keySet().stream()
                .sorted(Comparator.<Integer>comparingInt(label -> -votes.get(label))
                        .thenComparingLong(label -> lot(label, vertex)))
                .toList();
    }
}

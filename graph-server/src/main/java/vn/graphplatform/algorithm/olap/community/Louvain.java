package vn.graphplatform.algorithm.olap.community;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.algorithm.olap.engine.UnionFind;

/**
 * Chia nhóm sao cho cạnh nằm trong nhóm nhiều hơn hẳn mức ngẫu nhiên (modularity). Mỗi lượt gồm hai việc: chuyển từng
 * đỉnh sang nhóm có lợi nhất, rồi gộp mỗi nhóm thành một đỉnh và làm lại trên đồ thị nhỏ hơn đó. Không xét chiều cạnh.
 *
 * <p>Louvain đã gộp thì không tách ra được nữa, nên có thể để lại nhóm mà các đỉnh trong đó không còn nối với nhau.
 * Leiden thêm một việc ở giữa: xem lại từng nhóm và chỉ gộp những phần gắn chặt với nhau, để lượt sau còn chuyển được
 * từng phần sang nhóm khác.
 */
@Component
class Louvain implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of(
                "louvain",
                algorithmRun -> run(algorithmRun, "louvain", false),
                "leiden",
                algorithmRun -> run(algorithmRun, "leiden", true));
    }

    /**
     * Đồ thị của một lượt.
     *
     * @param links cạnh giữa hai đỉnh khác nhau, có ở cả hai đầu
     * @param inside hai lần tổng trọng số các cạnh nằm trong từng đỉnh đã gộp
     */
    private record Level(AdjacencyArray links, double[] inside) {
        /** Tổng trọng số cạnh chạm vào đỉnh. */
        double[] strength() {
            double[] strength = inside.clone();
            for (int v = 0; v < strength.length; v++) {
                for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
                    strength[v] += links.weight()[i];
                }
            }
            return strength;
        }
    }

    /** @param refined làm theo Leiden */
    private static AlgorithmOutcome run(AlgorithmRun algorithmRun, String name, boolean refined) {
        String property = algorithmRun.algorithmParameters.text(name + ".edge_weight_property");
        double resolution = algorithmRun.algorithmParameters.real(name + ".resolution", 1, 1000);
        double threshold = algorithmRun.algorithmParameters.real(name + ".threshold", 0.0000001, 1);
        int passes = (int) algorithmRun.algorithmParameters.whole(name + ".step", 10, 1, 10_000);
        InMemoryGraph inMemoryGraph = algorithmRun.load(property);
        Level whole = first(inMemoryGraph, property);
        Level level = whole;
        int[] groups = IntStream.range(0, inMemoryGraph.size()).toArray();
        double total = Arrays.stream(level.strength()).sum();
        int step = 0;
        // Nhóm của từng đỉnh ở lượt này. Louvain gộp hết cả nhóm nên lượt nào cũng bắt đầu bằng mỗi đỉnh một nhóm.
        int[] now = groups.clone();
        while (total > 0 && step < algorithmRun.maxStep()) {
            now = move(algorithmRun, level, now, resolution, threshold, passes, total);
            int count = number(now);
            algorithmRun.progress(++step, algorithmRun.maxStep());
            if (count == now.length) {
                break;
            }
            int[] merged = refined ? refine(level, now, count, resolution, total) : now;
            int parts = refined ? number(merged) : count;
            if (parts == now.length) {
                break;
            }
            for (int v = 0; v < groups.length; v++) {
                groups[v] = merged[groups[v]];
            }
            level = merge(level, merged, parts);
            int[] next = new int[parts];
            for (int v = 0; v < merged.length; v++) {
                next[merged[v]] = refined ? now[v] : merged[v];
            }
            now = next;
        }
        if (refined) {
            for (int v = 0; v < groups.length; v++) {
                groups[v] = now[groups[v]];
            }
            // Hết số lượt cho phép mà còn nhóm rời rạc thì tách ra. Tách những phần không nối với nhau thì chỉ tốt lên.
            groups = UnionFind.connected(algorithmRun, inMemoryGraph.out, groups);
            level = merge(whole, groups, number(groups));
        }
        double[] strength = level.strength();
        double quality = 0;
        for (int v = 0; total > 0 && v < strength.length; v++) {
            quality += level.inside[v] / total - resolution * (strength[v] / total) * (strength[v] / total);
        }
        return AlgorithmOutcome.groups(inMemoryGraph, groups)
                .with("modularity", quality)
                .with("steps", step);
    }

    /** Cạnh không ghi trọng số thì tính là 1. */
    private static Level first(InMemoryGraph inMemoryGraph, String property) {
        AdjacencyArray both = inMemoryGraph.both();
        double[] inside = new double[both.size()];
        double[] weight = both.weight() == null ? new double[both.to().length] : both.weight();
        for (int v = 0; v < both.size(); v++) {
            for (int i = both.start()[v]; i < both.start()[v + 1]; i++) {
                if (property == null || Double.isNaN(weight[i])) {
                    weight[i] = 1;
                }
                check(
                        weight[i] >= 0,
                        "Đỉnh '%s' có cạnh mang '%s' âm nên không chia nhóm được",
                        inMemoryGraph.id(v),
                        property);
                if (both.to()[i] != v) {
                    continue;
                }
                // Cạnh nối đỉnh với chính nó có mặt ở cả hai chiều nên đã được cộng hai lần.
                inside[v] += weight[i];
                weight[i] = 0;
            }
        }
        return new Level(new AdjacencyArray(both.start(), both.to(), weight), inside);
    }

    /**
     * Chuyển từng đỉnh sang nhóm có lợi nhất cho tới khi không đáng chuyển nữa. Trả về nhóm của từng đỉnh.
     *
     * @param first nhóm lúc bắt đầu
     */
    private static int[] move(
            AlgorithmRun algorithmRun,
            Level level,
            int[] first,
            double resolution,
            double threshold,
            int passes,
            double total) {
        AdjacencyArray adjacencyArray = level.links;
        int size = adjacencyArray.size();
        double[] strength = level.strength();
        int[] group = first.clone();
        double[] all = new double[size];
        for (int v = 0; v < size; v++) {
            all[group[v]] += strength[v];
        }
        double[] shared = new double[size];
        double gained = Double.MAX_VALUE;
        for (int pass = 0; pass < passes && gained > threshold; pass++) {
            gained = 0;
            for (int v = 0; v < size; v++) {
                if (v % 4096 == 0) {
                    algorithmRun.alive();
                }
                int old = group[v];
                all[old] -= strength[v];
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    shared[group[adjacencyArray.to()[i]]] += adjacencyArray.weight()[i];
                }
                double lose = resolution * strength[v] / total;
                double stay = shared[old] - lose * all[old];
                double most = stay;
                int best = old;
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    int other = group[adjacencyArray.to()[i]];
                    double gain = shared[other] - lose * all[other];
                    if (gain > most || gain == most && best != old && other < best) {
                        most = gain;
                        best = other;
                    }
                }
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    shared[group[adjacencyArray.to()[i]]] = 0;
                }
                all[best] += strength[v];
                group[v] = best;
                gained += 2 * (most - stay) / total;
            }
        }
        return group;
    }

    /**
     * Bắt đầu lại với mỗi đỉnh một phần, rồi chỉ gộp trong phạm vi nhóm {@code group}, và chỉ gộp những phần gắn đủ
     * chặt với cả nhóm. Vì vậy phần nào cũng liền một mảng. Trả về phần của từng đỉnh, lấy số của một đỉnh trong đó.
     */
    private static int[] refine(Level level, int[] group, int count, double resolution, double total) {
        return new GroupRefiner(level.links, level.strength(), group, resolution, total).refine(count);
    }

    /** Đánh số lại các nhóm từ 0, theo thứ tự đỉnh đầu tiên của nhóm. Trả về số nhóm. */
    private static int number(int[] group) {
        int[] number = BreadthFirstSearch.unvisited(group.length);
        int count = 0;
        for (int v = 0; v < group.length; v++) {
            if (number[group[v]] < 0) {
                number[group[v]] = count++;
            }
            group[v] = number[group[v]];
        }
        return count;
    }

    /** Mỗi nhóm thành một đỉnh; các cạnh giữa hai nhóm gộp thành một. */
    private static Level merge(Level level, int[] group, int count) {
        AdjacencyArray adjacencyArray = level.links;
        AdjacencyArray members = AdjacencyArray.of(
                count, group.length, group, IntStream.range(0, group.length).toArray(), null);
        double[] inside = new double[count];
        double[] sum = new double[count];
        boolean[] met = new boolean[count];
        int[] start = new int[count + 1];
        int[] to = new int[adjacencyArray.to().length];
        double[] weight = new double[adjacencyArray.to().length];
        int at = 0;
        for (int g = 0; g < count; g++) {
            for (int m = members.start()[g]; m < members.start()[g + 1]; m++) {
                int v = members.to()[m];
                inside[g] += level.inside[v];
                for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                    int other = group[adjacencyArray.to()[i]];
                    if (other == g) {
                        inside[g] += adjacencyArray.weight()[i];
                        continue;
                    }
                    if (!met[other]) {
                        to[at++] = other;
                    }
                    met[other] = true;
                    sum[other] += adjacencyArray.weight()[i];
                }
            }
            for (int i = start[g]; i < at; i++) {
                weight[i] = sum[to[i]];
                sum[to[i]] = 0;
                met[to[i]] = false;
            }
            start[g + 1] = at;
        }
        return new Level(new AdjacencyArray(start, Arrays.copyOf(to, at), Arrays.copyOf(weight, at)), inside);
    }
}

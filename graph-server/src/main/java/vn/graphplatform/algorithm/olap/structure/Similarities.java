package vn.graphplatform.algorithm.olap.structure;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;
import vn.graphplatform.graphdata.model.Direction;

/**
 * Với mỗi đỉnh, tìm những đỉnh có hàng xóm giống nó nhất. Chẳng hạn hai khách mua gần như cùng một danh sách hàng. Hai
 * đỉnh nối nhau bằng nhiều cạnh chỉ tính là một.
 */
@Component
class Similarities implements GlobalAlgorithm.Group {
    /** Mỗi phần việc giữ một mảng dài bằng số đỉnh, nên không chia quá nhỏ. */
    private static final int PARTS = 16;

    private static final int MOST = 1000;

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("node_similarity", Similarities::jaccard, "fusiform_similarity", Similarities::fusiform);
    }

    /** Hai đỉnh giống nhau tới đâu. */
    @FunctionalInterface
    private interface Score {
        double of(int common, int mine, int other);
    }

    /**
     * @param neighbors chỉ xét những đỉnh có từ ngần này hàng xóm
     * @param alpha giống nhau từ mức này trở lên mới tính
     * @param top với mỗi đỉnh, lấy nhiều nhất chừng này đỉnh giống nó
     */
    private record Defaults(int neighbors, double alpha, int top) {}

    /** Số hàng xóm chung chia cho tổng số hàng xóm của cả hai. */
    private static AlgorithmOutcome jaccard(AlgorithmRun algorithmRun) {
        return similar(
                algorithmRun,
                "node_similarity",
                new Defaults(1, 0.5, 10),
                1,
                (common, mine, other) -> (double) common / (mine + other - common));
    }

    /** Số hàng xóm chung chia cho số hàng xóm của đỉnh đang xét. Đỉnh kia có thể còn nhiều hàng xóm khác. */
    private static AlgorithmOutcome fusiform(AlgorithmRun algorithmRun) {
        int least = (int)
                algorithmRun.algorithmParameters.whole("fusiform_similarity.min_similars", 1, 1, Integer.MAX_VALUE);
        return similar(
                algorithmRun,
                "fusiform_similarity",
                new Defaults(10, 0.8, 100),
                least,
                (common, mine, other) -> (double) common / mine);
    }

    /**
     * Các đỉnh giống {@code v} đều cách nó đúng hai bước, nên chỉ cần đi hai bước và đếm mỗi đỉnh gặp mấy lần. Hàng xóm
     * có quá nhiều cạnh, như một thành phố mà ai cũng ở, nói lên rất ít mà lại nối với gần cả đồ thị, nên bỏ qua hẳn:
     * coi như không ai có hàng xóm đó.
     *
     * @param defaults giá trị của những tham số mà người gọi không nhập
     * @param similars bỏ những đỉnh có ít đỉnh giống nó hơn ngần này
     */
    private static AlgorithmOutcome similar(
            AlgorithmRun algorithmRun, String name, Defaults defaults, int similars, Score score) {
        AlgorithmParameters parameters = algorithmRun.algorithmParameters;
        Direction direction = parameters.choice(name + ".direction", Direction.BOTH);
        int least = (int) parameters.whole(name + ".min_neighbors", defaults.neighbors, 1, Integer.MAX_VALUE);
        double enough = parameters.real(name + ".alpha", defaults.alpha, 1);
        int most = (int) parameters.whole(name + ".top", defaults.top, 1, MOST);
        int busy = (int) parameters.whole(name + ".skip_degree", MOST, 1, Integer.MAX_VALUE);
        check(enough > 0, "'%s.alpha' phải lớn hơn 0", name);
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        int size = inMemoryGraph.size();
        AdjacencyArray back = inMemoryGraph.links(direction.opposite()).distinct();
        AdjacencyArray links = quiet(inMemoryGraph.links(direction).distinct(), back, busy);
        algorithmRun.reserve((long) size * Integer.BYTES * (most + 2L * PARTS));
        int[][] found = new int[size][];
        algorithmRun.share(PARTS, part -> {
            CommonNeighborCounter counter = new CommonNeighborCounter(links, back);
            for (int v = part; v < size; v += PARTS) {
                if (links.degree(v) >= least) {
                    int[] best = mostSimilar(counter, v, least, enough, most, score);
                    found[v] = best.length >= similars ? best : null;
                    reportSometimes(algorithmRun, v, size);
                }
            }
        });
        List<Row> rows = IntStream.range(0, size)
                .filter(v -> found[v] != null && found[v].length > 0)
                .mapToObj(v -> new Row(
                        inMemoryGraph.id(v),
                        Arrays.stream(found[v]).mapToObj(inMemoryGraph::id).toList()))
                .toList();
        return AlgorithmOutcome.rows(true, rows).with("found", rows.size());
    }

    /** Những đỉnh giống {@code v} nhất, giống nhiều đứng trước. */
    private static int[] mostSimilar(
            CommonNeighborCounter counter, int v, int least, double enough, int most, Score score) {
        AdjacencyArray links = counter.links;
        int mine = links.degree(v);
        IntToDoubleFunction scoreOf = other -> score.of(counter.common(other), mine, links.degree(other));
        int[] best = counter.count(v)
                .filter(other -> other != v && links.degree(other) >= least && scoreOf.applyAsDouble(other) >= enough)
                .boxed()
                .sorted(Comparator.<Integer>comparingDouble(other -> -scoreOf.applyAsDouble(other))
                        .thenComparingInt(other -> other))
                .limit(most)
                .mapToInt(other -> other)
                .toArray();
        counter.clear();
        return best;
    }

    private static void reportSometimes(AlgorithmRun algorithmRun, int v, int size) {
        if (v / PARTS % 256 == 0) {
            algorithmRun.progress(v, size);
        }
    }

    /** Đếm một đỉnh có bao nhiêu hàng xóm chung với từng đỉnh khác. Mỗi luồng giữ một bộ để dùng lại các mảng. */
    private static final class CommonNeighborCounter {
        private final AdjacencyArray links;
        private final AdjacencyArray back;
        private final int[] common;
        /** Những đỉnh đã gặp, theo thứ tự gặp. */
        private final int[] met;

        private int count;

        CommonNeighborCounter(AdjacencyArray links, AdjacencyArray back) {
            this.links = links;
            this.back = back;
            this.common = new int[links.size()];
            this.met = new int[links.size()];
        }

        /** Đi hai bước từ {@code v}, trả về những đỉnh gặp được. Xem xong phải gọi {@link #clear}. */
        IntStream count(int v) {
            for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
                int middle = links.to()[i];
                for (int j = back.start()[middle]; j < back.start()[middle + 1]; j++) {
                    int other = back.to()[j];
                    if (common[other]++ == 0) {
                        met[count++] = other;
                    }
                }
            }
            return Arrays.stream(met, 0, count);
        }

        int common(int other) {
            return common[other];
        }

        void clear() {
            for (int i = 0; i < count; i++) {
                common[met[i]] = 0;
            }
            count = 0;
        }
    }

    /** Bỏ những hàng xóm có quá nhiều cạnh. */
    private static AdjacencyArray quiet(AdjacencyArray adjacencyArray, AdjacencyArray back, int busy) {
        int[] start = new int[adjacencyArray.start().length];
        int[] to = new int[adjacencyArray.to().length];
        int at = 0;
        for (int v = 0; v < adjacencyArray.size(); v++) {
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                if (back.degree(adjacencyArray.to()[i]) <= busy) {
                    to[at++] = adjacencyArray.to()[i];
                }
            }
            start[v + 1] = at;
        }
        return new AdjacencyArray(start, Arrays.copyOf(to, at), null);
    }
}

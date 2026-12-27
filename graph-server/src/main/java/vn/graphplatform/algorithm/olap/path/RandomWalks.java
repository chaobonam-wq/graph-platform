package vn.graphplatform.algorithm.olap.path;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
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
import vn.graphplatform.graphdata.model.Direction;

/**
 * Từ mỗi đỉnh, đi vài lượt ngẫu nhiên theo cạnh và ghi lại đường đi. Các đường này là đầu vào quen thuộc cho học máy:
 * đỉnh hay xuất hiện cạnh nhau thì được coi là giống nhau (node2vec).
 */
@Component
class RandomWalks implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("random_walk", RandomWalks::run);
    }

    private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
        String property = algorithmRun.algorithmParameters.text("random_walk.weight_property");
        Direction direction = algorithmRun.algorithmParameters.choice("random_walk.direction", Direction.OUT);
        int times = (int) algorithmRun.algorithmParameters.whole("random_walk.per_vertex", 1, 1, 1000);
        int length = (int) algorithmRun.algorithmParameters.whole("random_walk.length", 10, 1, 1000);
        double back = algorithmRun.algorithmParameters.real("random_walk.return_factor", 1, 1000);
        double away = algorithmRun.algorithmParameters.real("random_walk.inout_factor", 1, 1000);
        InMemoryGraph inMemoryGraph = algorithmRun.load(property);
        AdjacencyArray adjacencyArray = inMemoryGraph.links(direction);
        if (property != null) {
            for (double weight : adjacencyArray.weight()) {
                check(!(weight < 0), "Có cạnh mang '%s' âm nên không chọn đường ngẫu nhiên được", property);
            }
        }
        Walker walker = new Walker(adjacencyArray, inMemoryGraph.simple(), length, 1 / back, 1 / away);
        // Đi tới đâu ghi tới đó, vì tất cả các đường cộng lại có thể lớn hơn bộ nhớ nhiều lần.
        return new AlgorithmOutcome(
                        false,
                        IntStream.range(0, inMemoryGraph.size())
                                .boxed()
                                .flatMap(v -> IntStream.range(0, times)
                                        .mapToObj(turn -> new Row(
                                                inMemoryGraph.id(v),
                                                walker.from(v, turn).stream()
                                                        .map(inMemoryGraph::id)
                                                        .toList())))
                                .iterator(),
                        new LinkedHashMap<>())
                .with("paths", (long) inMemoryGraph.size() * times);
    }

    /**
     * @param links đi theo những cạnh này, cạnh có trọng số lớn thì dễ được chọn hơn
     * @param near hàng xóm của từng đỉnh, xếp tăng dần
     * @param back nhân thêm vào khả năng quay lại đỉnh vừa rời
     * @param away nhân thêm vào khả năng đi tới đỉnh không phải hàng xóm của đỉnh vừa rời, tức là đi xa ra
     */
    private record Walker(AdjacencyArray links, AdjacencyArray near, int length, double back, double away) {
        /** Cùng một lượt của cùng một đỉnh thì lần nào chạy cũng ra một đường. */
        List<Integer> from(int start, int turn) {
            // Không dùng Random: hạt giống gần nhau thì con số đầu tiên của nó cũng gần như nhau, nên mọi đường sẽ cùng
            // rẽ một phía.
            SplittableRandom random = new SplittableRandom(start * 1_000_003L + turn);
            List<Integer> path = new ArrayList<>(List.of(start));
            int before = -1;
            int now = start;
            while (path.size() <= length) {
                int next = step(random, before, now);
                if (next < 0) {
                    break;
                }
                path.add(next);
                before = now;
                now = next;
            }
            return path;
        }

        /** Trả về -1 nếu không còn đường đi. */
        private int step(SplittableRandom random, int before, int now) {
            double all = 0;
            for (int i = links.start()[now]; i < links.start()[now + 1]; i++) {
                all += chance(before, i);
            }
            double pick = random.nextDouble() * all;
            int last = -1;
            for (int i = links.start()[now]; i < links.start()[now + 1]; i++) {
                double chance = chance(before, i);
                if (chance == 0) {
                    continue;
                }
                last = links.to()[i];
                pick -= chance;
                if (pick < 0) {
                    break;
                }
            }
            return last;
        }

        private double chance(int before, int edge) {
            double weight = links.weight() == null || Double.isNaN(links.weight()[edge]) ? 1 : links.weight()[edge];
            int to = links.to()[edge];
            if (before < 0 || back == 1 && away == 1) {
                return weight;
            }
            if (to == before) {
                return weight * back;
            }
            return Arrays.binarySearch(near.to(), near.start()[before], near.start()[before + 1], to) >= 0
                    ? weight
                    : weight * away;
        }
    }
}

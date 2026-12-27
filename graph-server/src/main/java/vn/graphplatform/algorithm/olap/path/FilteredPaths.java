package vn.graphplatform.algorithm.olap.path;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.algorithm.olap.engine.InMemoryGraph;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/** Tìm mọi đường đi thỏa điều kiện. Đường không đi qua đỉnh nào hai lần. */
@Component
class FilteredPaths implements GlobalAlgorithm.Group {
    /** Mỗi lần chạy trả về tối đa chừng này đường. */
    private static final int MOST = 100_000;

    private static final int LONGEST = 100;

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("cycle_detection", FilteredPaths::cycles, "links", FilteredPaths::links);
    }

    /** Các đường đã tìm được. */
    private static final class Found {
        private final InMemoryGraph inMemoryGraph;
        private final long most;
        private final List<Row> rows = new ArrayList<>();
        private boolean more;

        public Found(InMemoryGraph inMemoryGraph, long most) {
            this.inMemoryGraph = inMemoryGraph;
            this.most = most;
        }

        /** Trả về false nếu đã đủ. */
        boolean add(int[] path, int length) {
            if (rows.size() == most) {
                more = true;
                return false;
            }
            rows.add(new Row(
                    inMemoryGraph.id(path[0]),
                    Arrays.stream(path, 0, length).mapToObj(inMemoryGraph::id).toList()));
            return true;
        }

        AlgorithmOutcome outcome() {
            return AlgorithmOutcome.rows(false, rows).with("found", rows.size()).with("limit_reached", more);
        }
    }

    /** Đường đi rồi quay về chỗ cũ. Mỗi vòng chỉ xuất hiện một lần, bắt đầu từ đỉnh đứng trước nhất của nó. */
    private static AlgorithmOutcome cycles(AlgorithmRun algorithmRun) {
        boolean directed = algorithmRun.algorithmParameters.flag("cycle.directed", true);
        int least = (int) algorithmRun.algorithmParameters.whole("cycle.min_length", 2, 2, LONGEST);
        int most = (int) algorithmRun.algorithmParameters.whole("cycle.max_length", 5, 2, LONGEST);
        check(least <= most, "'cycle.min_length' không được lớn hơn 'cycle.max_length'");
        long limit = algorithmRun.algorithmParameters.whole("cycle.max_cycles", 1000, 1, MOST);
        InMemoryGraph inMemoryGraph = algorithmRun.load(null);
        AdjacencyArray adjacencyArray = directed ? inMemoryGraph.out.distinct() : inMemoryGraph.simple();
        AdjacencyArray back = directed ? inMemoryGraph.in.distinct() : adjacencyArray;
        // Đi rồi quay lại ngay trên cùng một cạnh không phải là vòng.
        Cycles search = new Cycles(
                algorithmRun,
                adjacencyArray,
                back,
                directed,
                directed ? least : Math.max(3, least),
                most,
                new Found(inMemoryGraph, limit));
        for (int v = 0; v < inMemoryGraph.size() && search.from(v); v++) {
            algorithmRun.progress(v, inMemoryGraph.size());
        }
        return search.found.outcome();
    }

    private static final class Cycles {
        private final AlgorithmRun algorithmRun;
        private final AdjacencyArray adjacencyArray;
        private final AdjacencyArray back;
        private final boolean directed;
        private final int least;
        private final int most;
        private final Found found;
        private final int[] path;
        private final boolean[] used;
        /** Còn mấy bước nữa thì về tới đỉnh bắt đầu, -1 là không về được. */
        private final int[] home;

        private final int[] queue;

        Cycles(
                AlgorithmRun algorithmRun,
                AdjacencyArray adjacencyArray,
                AdjacencyArray back,
                boolean directed,
                int least,
                int most,
                Found found) {
            this.algorithmRun = algorithmRun;
            this.adjacencyArray = adjacencyArray;
            this.back = back;
            this.directed = directed;
            this.least = least;
            this.most = most;
            this.found = found;
            this.path = new int[most];
            this.used = new boolean[adjacencyArray.size()];
            this.home = BreadthFirstSearch.unvisited(adjacencyArray.size());
            this.queue = new int[adjacencyArray.size()];
        }

        /** Tìm các vòng bắt đầu ở đỉnh này và chỉ đi qua những đỉnh đứng sau nó. Trả về false nếu đã đủ. */
        boolean from(int first) {
            home[first] = 0;
            queue[0] = first;
            int count = 1;
            for (int at = 0; at < count && home[queue[at]] < most - 1; at++) {
                for (int i = back.start()[queue[at]]; i < back.start()[queue[at] + 1]; i++) {
                    int next = back.to()[i];
                    if (next < first || home[next] >= 0) {
                        continue;
                    }
                    home[next] = home[queue[at]] + 1;
                    queue[count++] = next;
                }
            }
            path[0] = first;
            boolean go = extend(1);
            for (int at = 0; at < count; at++) {
                home[queue[at]] = -1;
            }
            return go;
        }

        private boolean extend(int length) {
            algorithmRun.alive();
            int last = path[length - 1];
            for (int i = adjacencyArray.start()[last]; i < adjacencyArray.start()[last + 1]; i++) {
                int next = adjacencyArray.to()[i];
                if (next == path[0]) {
                    // Không xét chiều thì mỗi vòng gặp hai lần, chỉ lấy lần đi về phía đỉnh nhỏ hơn trước.
                    if (length >= least && (directed || path[1] < last) && !found.add(path, length)) {
                        return false;
                    }
                    continue;
                }
                if (home[next] < 0 || used[next] || length + home[next] > most) {
                    continue;
                }
                path[length] = next;
                used[next] = true;
                boolean go = extend(length + 1);
                used[next] = false;
                if (!go) {
                    return false;
                }
            }
            return true;
        }
    }

    private enum Compare {
        NONE,
        INCREASE,
        DECREASE
    }

    /**
     * Các đường đi theo chiều cạnh, từ đỉnh thỏa {@code links.start} tới đỉnh thỏa {@code links.end}. Có thể đòi một
     * thuộc tính của cạnh tăng dần hoặc giảm dần dọc đường, ví dụ để lần theo dòng tiền theo thời gian.
     */
    private static AlgorithmOutcome links(AlgorithmRun algorithmRun) {
        String start = algorithmRun.algorithmParameters.text("links.start");
        String end = algorithmRun.algorithmParameters.text("links.end");
        check(start != null && end != null, "Hãy nhập điều kiện cho đỉnh bắt đầu và đỉnh kết thúc");
        Compare compare = algorithmRun.algorithmParameters.choice("links.compare", Compare.NONE);
        String property =
                compare == Compare.NONE ? null : algorithmRun.algorithmParameters.text("links.compare_property");
        check(compare == Compare.NONE || property != null, "Hãy chọn thuộc tính của cạnh để so sánh");
        int most = (int) algorithmRun.algorithmParameters.whole("links.max_length", 5, 1, LONGEST);
        InMemoryGraph inMemoryGraph = algorithmRun.load(property, start, end);
        Walks search = new Walks(
                algorithmRun,
                inMemoryGraph,
                compare,
                most,
                new Found(inMemoryGraph, algorithmRun.algorithmParameters.whole("links.max_results", 1000, 1, MOST)));
        int[] starts = inMemoryGraph.marked.getFirst().stream().toArray();
        for (int i = 0; i < starts.length && search.from(starts[i]); i++) {
            algorithmRun.progress(i, starts.length);
        }
        return search.found.outcome();
    }

    private static final class Walks {
        private final AlgorithmRun algorithmRun;
        private final InMemoryGraph inMemoryGraph;
        private final Compare compare;
        private final Found found;
        private final int[] path;
        private final boolean[] used;
        /** Còn ít nhất mấy bước nữa thì tới một đỉnh kết thúc, -1 là không tới được. */
        private final int[] left;

        Walks(AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, Compare compare, int most, Found found) {
            this.algorithmRun = algorithmRun;
            this.inMemoryGraph = inMemoryGraph;
            this.compare = compare;
            this.found = found;
            this.path = new int[most + 1];
            this.used = new boolean[inMemoryGraph.size()];
            this.left = BreadthFirstSearch.unvisited(inMemoryGraph.size());
            int[] queue = inMemoryGraph.marked.get(1).stream().toArray();
            int count = queue.length;
            queue = Arrays.copyOf(queue, inMemoryGraph.size());
            for (int i = 0; i < count; i++) {
                left[queue[i]] = 0;
            }
            for (int at = 0; at < count; at++) {
                for (int i = inMemoryGraph.in.start()[queue[at]];
                        i < inMemoryGraph.in.start()[queue[at] + 1];
                        i++) {
                    int next = inMemoryGraph.in.to()[i];
                    if (left[next] >= 0) {
                        continue;
                    }
                    left[next] = left[queue[at]] + 1;
                    queue[count++] = next;
                }
            }
        }

        boolean from(int start) {
            path[0] = start;
            used[start] = true;
            boolean go = extend(1, compare == Compare.DECREASE ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY);
            used[start] = false;
            return go;
        }

        /**
         * @param length số đỉnh đã đi qua
         * @param last giá trị ở cạnh vừa đi
         */
        private boolean extend(int length, double last) {
            algorithmRun.alive();
            if (length == path.length) {
                return true;
            }
            for (Entry<Integer, Double> way : ways(path[length - 1], last).entrySet()) {
                int next = way.getKey();
                // Ở đỉnh kế tiếp còn đi được path.length - 1 - length cạnh; đỉnh đó là đích thì chưa cần cạnh nào nữa.
                if (used[next] || left[next] < 0 || left[next] > path.length - 1 - length) {
                    continue;
                }
                path[length] = next;
                if (left[next] == 0 && !found.add(path, length + 1)) {
                    return false;
                }
                used[next] = true;
                boolean go = extend(length + 1, way.getValue());
                used[next] = false;
                if (!go) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Từ đỉnh này đi tiếp được tới đâu. Hai đỉnh nối nhau bằng nhiều cạnh thì lấy cạnh có giá trị sát với cạnh vừa
         * đi nhất, vì cạnh đó để lại nhiều đường đi tiếp nhất.
         */
        private Map<Integer, Double> ways(int vertex, double last) {
            Map<Integer, Double> ways = new TreeMap<>();
            AdjacencyArray out = inMemoryGraph.out;
            for (int i = out.start()[vertex]; i < out.start()[vertex + 1]; i++) {
                double value = compare == Compare.NONE ? 0 : out.weight()[i];
                switch (compare) {
                    case NONE -> ways.put(out.to()[i], value);
                    case INCREASE -> {
                        if (value > last) {
                            ways.merge(out.to()[i], value, Math::min);
                        }
                    }
                    case DECREASE -> {
                        if (value < last) {
                            ways.merge(out.to()[i], value, Math::max);
                        }
                    }
                }
            }
            return ways;
        }
    }
}

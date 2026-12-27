package vn.graphplatform.algorithm.olap.engine;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/**
 * Kết quả của một thuật toán trên toàn đồ thị.
 *
 * @param onVertices mỗi đỉnh một giá trị, nên hiện được trên đỉnh
 * @param rows các dòng, theo thứ tự nên xem trước
 * @param summary vài con số chung về cả đồ thị
 */
public record AlgorithmOutcome(boolean onVertices, Iterator<Row> rows, Map<String, Object> summary) {
    /** Mỗi đỉnh một số, {@link Double#NaN} là không có. Lớn đứng trước. */
    public static AlgorithmOutcome scores(InMemoryGraph inMemoryGraph, double[] scores) {
        return numbers(
                inMemoryGraph,
                scores,
                Comparator.<Integer>comparingDouble(v -> scores[v]).reversed(),
                false);
    }

    /** Mỗi đỉnh một số nguyên, số âm là không có. Lớn đứng trước. */
    public static AlgorithmOutcome counts(InMemoryGraph inMemoryGraph, long[] counts) {
        return numbers(
                inMemoryGraph,
                IntStream.range(0, counts.length)
                        .mapToDouble(v -> counts[v] < 0 ? Double.NaN : counts[v])
                        .toArray(),
                Comparator.<Integer>comparingLong(v -> counts[v]).reversed(),
                true);
    }

    /** Mỗi đỉnh cách nơi xuất phát mấy bước, số âm là không tới được. Gần đứng trước. */
    public static AlgorithmOutcome distances(InMemoryGraph inMemoryGraph, int[] distances) {
        return numbers(
                inMemoryGraph,
                IntStream.range(0, distances.length)
                        .mapToDouble(v -> distances[v] < 0 ? Double.NaN : distances[v])
                        .toArray(),
                Comparator.comparingInt(v -> distances[v]),
                true);
    }

    /**
     * Mỗi đỉnh thuộc một nhóm. Nhóm lấy tên theo đỉnh đứng đầu của nó; nhóm đông đứng trước.
     *
     * @param groups số hiệu nhóm của từng đỉnh, đặt thế nào cũng được
     */
    public static AlgorithmOutcome groups(InMemoryGraph inMemoryGraph, int[] groups) {
        Map<Integer, Integer> first = new HashMap<>();
        int[] size = new int[inMemoryGraph.size()];
        int[] leader = new int[inMemoryGraph.size()];
        for (int v = 0; v < leader.length; v++) {
            Integer known = first.putIfAbsent(groups[v], v);
            leader[v] = known == null ? v : known;
            size[leader[v]]++;
        }
        Stream<Integer> order = IntStream.range(0, leader.length)
                .boxed()
                .sorted(Comparator.<Integer>comparingInt(v -> -size[leader[v]]).thenComparingInt(v -> leader[v]));
        return new AlgorithmOutcome(
                        true,
                        order.map(v -> new Row(inMemoryGraph.id(v), inMemoryGraph.name(leader[v])))
                                .iterator(),
                        new LinkedHashMap<>())
                .with("groups", first.size())
                .with("largest", IntStream.of(size).max().orElse(0));
    }

    public static AlgorithmOutcome rows(boolean onVertices, List<Row> rows) {
        return rows(onVertices, rows.iterator());
    }

    public static AlgorithmOutcome rows(boolean onVertices, Iterator<Row> rows) {
        return new AlgorithmOutcome(onVertices, rows, new LinkedHashMap<>());
    }

    public AlgorithmOutcome with(String name, Object value) {
        summary.put(name, value);
        return this;
    }

    private static AlgorithmOutcome numbers(
            InMemoryGraph inMemoryGraph, double[] values, Comparator<Integer> order, boolean whole) {
        Stream<Integer> sorted = IntStream.range(0, values.length)
                .filter(v -> !Double.isNaN(values[v]))
                .boxed()
                .sorted(order);
        return new AlgorithmOutcome(
                true,
                sorted.map(v -> new Row(inMemoryGraph.id(v), whole ? (Object) (long) values[v] : (Object) values[v]))
                        .iterator(),
                new LinkedHashMap<>());
    }
}

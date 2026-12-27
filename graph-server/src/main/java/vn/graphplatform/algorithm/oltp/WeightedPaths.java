package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BiPredicate;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.algorithm.oltp.engine.TraversedPath;
import vn.graphplatform.graphdata.model.Edge;

/** Đường đi có tổng trọng số nhỏ nhất, tìm bằng thuật toán Dijkstra. */
@Component
class WeightedPaths implements LocalAlgorithm.Group {
    /**
     * Một cách tới một đỉnh.
     *
     * @param via cạnh vừa đi, null ở đỉnh xuất phát
     * @param order thứ tự tìm thấy, để hai cách dài bằng nhau thì lần nào chạy cũng chọn như nhau
     */
    private record Arrival(Object vertex, double distance, Edge via, long order) {}

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of("weightedshortestpath", WeightedPaths::toOne, "singlesourceshortestpath", WeightedPaths::toAll);
    }

    /** Từ một đỉnh tới một đỉnh. */
    private static TraversalResult toOne(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> pair = algorithmParameters.pair("source", "target");
        Object target = pair.getLast();
        Map<Object, Edge> via = new HashMap<>();
        TraversalResult result = new TraversalResult().vertices(pair);
        spread(
                graphWalker,
                pair.getFirst(),
                TraversalStep.from(algorithmParameters),
                algorithmParameters.numberProperty("weight"),
                via,
                (vertex, distance) -> {
                    if (vertex.equals(target)) {
                        result.with("weight", distance);
                    }
                    return !vertex.equals(target);
                });
        return via.containsKey(target) && result.value("weight") != null
                ? result.path(back(pair.getFirst(), target, via))
                : result;
    }

    /** Từ một đỉnh tới những đỉnh gần nó nhất. */
    private static TraversalResult toAll(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        long limit = Math.min(algorithmParameters.limit("limit"), graphWalker.results());
        Map<Object, Edge> via = new HashMap<>();
        Map<Object, Double> distances = new LinkedHashMap<>();
        spread(
                graphWalker,
                source,
                TraversalStep.from(algorithmParameters),
                algorithmParameters.numberProperty("weight"),
                via,
                (vertex, distance) -> {
                    if (!vertex.equals(source)) {
                        distances.put(vertex, distance);
                    }
                    return distances.size() < limit;
                });
        TraversalResult result = new TraversalResult().vertex(source);
        distances.keySet().forEach(vertex -> result.path(back(source, vertex, via)));
        return result.with("distances", distances).with("limit_reached", distances.size() >= limit);
    }

    /**
     * Đi tới các đỉnh theo thứ tự từ gần tới xa.
     *
     * @param via nhận cạnh cuối cùng trên đường ngắn nhất tới mỗi đỉnh
     * @param reached nhận từng đỉnh và khoảng cách, trả về false thì dừng
     */
    private static void spread(
            GraphWalker graphWalker,
            Object source,
            TraversalStep traversalStep,
            String weight,
            Map<Object, Edge> via,
            BiPredicate<Object, Double> reached) {
        PriorityQueue<Arrival> waiting = new PriorityQueue<>(
                Comparator.comparingDouble(Arrival::distance).thenComparingLong(Arrival::order));
        Map<Object, Double> best = new HashMap<>();
        Set<Object> done = new HashSet<>();
        long order = 0;
        waiting.add(new Arrival(source, 0, null, order));
        while (!waiting.isEmpty()) {
            Arrival now = waiting.poll();
            graphWalker.step();
            if (!done.add(now.vertex)) {
                continue;
            }
            if (now.via != null) {
                via.put(now.vertex, now.via);
            }
            if (!reached.test(now.vertex, now.distance)) {
                return;
            }
            for (Edge edge : graphWalker.edges(now.vertex, traversalStep)) {
                Object other = edge.other(now.vertex);
                double distance = now.distance + weight(edge, weight);
                if (done.contains(other) || distance >= best.getOrDefault(other, Double.POSITIVE_INFINITY)) {
                    continue;
                }
                best.put(other, distance);
                waiting.add(new Arrival(other, distance, edge, ++order));
            }
        }
    }

    /** Cạnh không có trọng số thì tính là 1. */
    private static double weight(Edge edge, String property) {
        double weight =
                property != null && edge.properties().get(property) instanceof Number number ? number.doubleValue() : 1;
        check(weight >= 0, "Cạnh '%s' có trọng số âm nên không tìm được đường ngắn nhất", edge.id());
        return weight;
    }

    private static TraversedPath back(Object source, Object target, Map<Object, Edge> via) {
        List<Edge> edges = new ArrayList<>();
        for (Object at = target; !at.equals(source); at = edges.getLast().other(at)) {
            edges.add(via.get(at));
        }
        return new TraversedPath(source, edges.reversed());
    }
}

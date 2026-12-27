package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.PathCollector;
import vn.graphplatform.algorithm.oltp.engine.PathSearch;
import vn.graphplatform.algorithm.oltp.engine.PathSearch.Leg;
import vn.graphplatform.algorithm.oltp.engine.PathSearch.Rule;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.algorithm.oltp.engine.TraversedPath;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;

/** Đường đi theo mẫu người dùng đặt ra: bước một theo loại cạnh này, bước hai theo loại cạnh kia. */
@Component
class PatternPaths implements LocalAlgorithm.Group {
    private static final int ENDS = 100;
    private static final int STEPS = 50;
    /** Phải nhớ hết các đường rồi mới biết chúng gặp nhau ở đâu. */
    private static final int KEPT = 100_000;

    enum Sort {
        NONE,
        INCR,
        DECR
    }

    /** @param order thứ tự tìm thấy, để hai đường nặng bằng nhau thì lần nào chạy cũng chọn như nhau */
    private record Weighed(TraversedPath path, List<Double> weights, double total, long order) {}

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of(
                "customizedpaths",
                PatternPaths::fromSources,
                "templatepaths",
                PatternPaths::toTargets,
                "customizedcrosspoints",
                PatternPaths::meetingPoints);
    }

    /**
     * Từ mỗi đỉnh xuất phát, đi đúng từng bước một. Xếp được theo tổng trọng số, nên hai cạnh song song cho hai đường
     * khác nhau: mỗi cạnh có thể nặng nhẹ khác nhau.
     */
    private static TraversalResult fromSources(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
        List<AlgorithmParameters> steps = steps(algorithmParameters);
        List<Leg> legs =
                steps.stream().map(step -> new Leg(TraversalStep.from(step), 1)).toList();
        Sort sort = algorithmParameters.choice("sort_by", Sort.NONE);
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        if (sort == Sort.NONE) {
            for (Vertex source : sources) {
                if (!pathCollector.full()) {
                    findFrom(graphWalker, source, legs, pathCollector::add);
                }
            }
            return pathCollector.result();
        }
        long limit = Math.min(algorithmParameters.limit("limit"), graphWalker.results());
        BestPaths best = new BestPaths(sort, steps, limit);
        for (Vertex source : sources) {
            findFrom(graphWalker, source, legs, best::add);
        }
        List<Weighed> sorted = best.sorted();
        sorted.forEach(one -> pathCollector.add(one.path));
        return pathCollector
                .result()
                .with("weights", sorted.stream().map(Weighed::weights).toList());
    }

    private static void findFrom(
            GraphWalker graphWalker, Vertex source, List<Leg> legs, Predicate<TraversedPath> found) {
        new PathSearch(graphWalker, source.id(), null, legs, Rule.SIMPLE)
                .eachEdge()
                .find(legs.size(), false, found);
    }

    /** Giữ lại những đường nặng nhất hoặc nhẹ nhất trong lúc tìm. */
    private static final class BestPaths {
        private final List<String> weightNames;
        private final List<Double> defaultWeights;
        private final long limit;
        private final Comparator<Weighed> order;
        /** Đường dở nhất nằm trên cùng, để bỏ ra khi thừa. */
        private final PriorityQueue<Weighed> kept;

        private long met;

        BestPaths(Sort sort, List<AlgorithmParameters> steps, long limit) {
            Comparator<Weighed> lightest = Comparator.comparingDouble(Weighed::total);
            this.order = (sort == Sort.INCR ? lightest : lightest.reversed()).thenComparingLong(Weighed::order);
            this.kept = new PriorityQueue<>(order.reversed());
            this.weightNames = new ArrayList<>();
            this.defaultWeights = new ArrayList<>();
            for (AlgorithmParameters step : steps) {
                weightNames.add(step.numberProperty("weight_by"));
                defaultWeights.add(step.weight("default_weight", 1));
            }
            this.limit = limit;
        }

        /** Luôn trả về true: phải xem hết mọi đường mới biết đường nào nặng nhất. */
        boolean add(TraversedPath path) {
            List<Double> weights = new ArrayList<>();
            double total = 0;
            for (int i = 0; i < path.edges().size(); i++) {
                double weight = weightOf(path.edges().get(i), i);
                weights.add(weight);
                total += weight;
            }
            kept.add(new Weighed(path, weights, total, met++));
            if (kept.size() > limit) {
                kept.poll();
            }
            return true;
        }

        private double weightOf(Edge edge, int step) {
            String name = weightNames.get(step);
            Object value = name == null ? null : edge.properties().get(name);
            return value instanceof Number number ? number.doubleValue() : defaultWeights.get(step);
        }

        List<Weighed> sorted() {
            return kept.stream().sorted(order).toList();
        }
    }

    /**
     * Từ nhóm đỉnh này tới nhóm đỉnh kia, mỗi bước được lặp lại tối đa {@code max_times} lần. Nếu {@code with_ring} thì
     * đường được đi vòng, qua lại một đỉnh hay một cạnh nhiều lần.
     */
    private static TraversalResult toTargets(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
        Set<Object> targets = new LinkedHashSet<>(algorithmParameters.vertices("targets", ENDS).stream()
                .map(Vertex::id)
                .toList());
        List<Leg> legs = steps(algorithmParameters).stream()
                .map(step -> new Leg(TraversalStep.from(step), step.depth("max_times")))
                .toList();
        Rule rule = algorithmParameters.flag("with_ring", false) ? Rule.LOOSE : Rule.SIMPLE;
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        for (Vertex source : sources) {
            Set<Object> ends = new LinkedHashSet<>(targets);
            if (rule == Rule.SIMPLE) {
                ends.remove(source.id());
            }
            if (!pathCollector.full()) {
                new PathSearch(graphWalker, source.id(), ends, legs, rule)
                        .find(Integer.MAX_VALUE, false, pathCollector::add);
            }
        }
        return pathCollector.result();
    }

    /** Những đỉnh mà đi từ đỉnh xuất phát nào, theo một trong các mẫu, cũng tới được. */
    private static TraversalResult meetingPoints(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
        List<AlgorithmParameters> patterns = algorithmParameters.list("path_patterns");
        check(!patterns.isEmpty(), "Chưa có mẫu đường đi nào ở 'path_patterns'");
        List<List<Leg>> routes = patterns.stream()
                .map(pattern -> steps(pattern).stream()
                        .map(step -> new Leg(TraversalStep.from(step), 1))
                        .toList())
                .toList();
        List<TraversedPath> paths = new ArrayList<>();
        Set<Object> common = null;
        for (Vertex source : sources) {
            Set<Object> reached = new LinkedHashSet<>();
            for (List<Leg> legs : routes) {
                new PathSearch(graphWalker, source.id(), null, legs, Rule.SIMPLE).find(legs.size(), false, path -> {
                    check(paths.size() < KEPT, "Có hơn %d đường đi. Hãy thêm điều kiện cho từng bước", KEPT);
                    paths.add(path);
                    reached.add(path.end());
                    return true;
                });
            }
            if (common == null) {
                common = reached;
            } else {
                common.retainAll(reached);
            }
        }
        List<Object> points =
                common.stream().limit(algorithmParameters.limit("limit")).toList();
        Set<Object> wanted = new HashSet<>(points);
        Map<Object, List<Object>> byPoint = new LinkedHashMap<>();
        points.forEach(point -> byPoint.put(point, new ArrayList<>()));
        TraversalResult result = new TraversalResult();
        for (TraversedPath path : paths) {
            if (!wanted.contains(path.end())) {
                continue;
            }
            result.vertex(path.start()).edges(path.edges());
            List<Object> shown = byPoint.get(path.end());
            if (shown.size() < graphWalker.results()) {
                shown.add(path.vertices());
            }
        }
        return result.vertices(points).with("crosspoints", points).with("paths_by_crosspoint", byPoint);
    }

    private static List<AlgorithmParameters> steps(AlgorithmParameters algorithmParameters) {
        List<AlgorithmParameters> steps = algorithmParameters.list("steps");
        check(!steps.isEmpty() && steps.size() <= STEPS, "Cần từ 1 đến %d bước", STEPS);
        return steps;
    }
}

package vn.graphplatform.algorithm.oltp;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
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
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;

/** Các hình đặc biệt quanh một đỉnh: vòng khép kín, đường tỏa ra tới tận cùng, chỗ hai đỉnh gặp nhau. */
@Component
class RingsAndRays implements LocalAlgorithm.Group {
    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of(
                "rings", RingsAndRays::rings, "rays", RingsAndRays::rays, "crosspoints", RingsAndRays::crossPoints);
    }

    /**
     * Đi từ một đỉnh cho tới khi gặp lại một đỉnh đã qua: đoạn cuối của đường là một vòng khép kín. Nếu
     * {@code source_in_ring} thì đỉnh gặp lại phải chính là đỉnh xuất phát. {@code max_depth} là số cạnh của cả đường.
     */
    private static TraversalResult rings(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        int depth = algorithmParameters.depth("max_depth");
        boolean mustReturnHome = algorithmParameters.flag("source_in_ring", true);
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        pathCollector.result.vertex(source);
        RingFilter filter = new RingFilter(mustReturnHome ? source : null, traversalStep.direction);
        Predicate<TraversedPath> close = path -> closings(graphWalker, traversalStep, path)
                .filter(filter::accepts)
                .allMatch(pathCollector::add);
        if (close.test(new TraversedPath(source, List.of())) && depth > 1) {
            route(graphWalker, source, traversalStep, depth - 1).find(depth - 1, false, close);
        }
        return pathCollector.result();
    }

    /** Từ cuối đường, đi thêm một cạnh nữa để quay lại từng đỉnh đã qua. Không đi lại chính cạnh vừa đi. */
    private static Stream<TraversedPath> closings(
            GraphWalker graphWalker, TraversalStep traversalStep, TraversedPath path) {
        Object end = path.end();
        Set<Object> passed = new HashSet<>(path.vertices());
        Edge last = path.edges().isEmpty() ? null : path.edges().getLast();
        return graphWalker.edges(end, traversalStep).stream()
                .filter(edge -> last == null || !edge.id().equals(last.id()))
                .filter(edge -> passed.remove(edge.other(end)))
                .map(edge -> new TraversedPath(
                        path.start(),
                        Stream.concat(path.edges().stream(), Stream.of(edge)).toList()));
    }

    /** Các đường tỏa ra từ một đỉnh, đi tới khi không còn đỉnh nào mới hoặc đủ {@code max_depth} bước. */
    private static TraversalResult rays(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        int depth = algorithmParameters.depth("max_depth");
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        pathCollector.result.vertex(source);
        route(graphWalker, source, traversalStep, depth)
                .find(
                        depth,
                        false,
                        path -> path.edges().size() < depth && goesOn(graphWalker, traversalStep, path)
                                || pathCollector.add(path));
        return pathCollector.result();
    }

    private static boolean goesOn(GraphWalker graphWalker, TraversalStep traversalStep, TraversedPath path) {
        Object end = path.end();
        List<Object> passed = path.vertices();
        return graphWalker.edges(end, traversalStep).stream().anyMatch(edge -> !passed.contains(edge.other(end)));
    }

    /** Mọi đường từ một đỉnh, dừng ở đâu cũng được. */
    private static PathSearch route(GraphWalker graphWalker, Object source, TraversalStep traversalStep, int depth) {
        return new PathSearch(graphWalker, source, null, PathSearch.repeat(traversalStep, depth), Rule.SIMPLE);
    }

    /**
     * Những đỉnh mà đi từ {@code source} và từ {@code target}, cùng theo một chiều cạnh, đều tới được. Tổng số bước từ
     * cả hai phía không quá {@code max_depth}.
     */
    private static TraversalResult crossPoints(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> pair = algorithmParameters.pair("source", "target");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        int depth = algorithmParameters.depth("max_depth");
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        pathCollector.result.vertices(pair);
        // Đi từ target tới chỗ gặp cũng là đi ngược từ chỗ gặp về target.
        List<Leg> legs = List.of(new Leg(traversalStep, depth), new Leg(traversalStep.opposite(), depth));
        // Hai đường qua cùng các đỉnh vẫn có thể gặp nhau ở chỗ khác nhau, tùy chiều của cạnh.
        new PathSearch(graphWalker, pair.getFirst(), PathSearch.only(pair.getLast()), legs, Rule.SIMPLE)
                .eachEdge()
                .find(depth, false, pathCollector::add);
        Set<Object> points = new LinkedHashSet<>();
        pathCollector.result.paths().forEach(path -> points.addAll(meeting(path, traversalStep.direction)));
        // Đi cả hai chiều thì đỉnh nào ở giữa đường cũng là chỗ gặp, khi đó lấy đỉnh chính giữa làm đại diện.
        List<Object> each = pathCollector.result.paths().stream()
                .map(path -> meeting(path, traversalStep.direction))
                .map(some -> some.get(some.size() / 2))
                .toList();
        return pathCollector.result().with("crosspoints", points).with("crosspoint_by_path", each);
    }

    /** Chỗ gặp nhau trên một đường: trước đó cạnh nào cũng thuận chiều, sau đó cạnh nào cũng ngược chiều. */
    private static List<Object> meeting(TraversedPath path, Direction direction) {
        List<Object> vertices = path.vertices();
        List<Object> inside = vertices.subList(1, vertices.size() - 1);
        if (direction == Direction.BOTH) {
            return inside;
        }
        int i = 1;
        while (path.edges().get(i).source().equals(vertices.get(i)) == (direction == Direction.OUT)) {
            i++;
        }
        return List.of(vertices.get(i));
    }

    /** Chọn những vòng cần trả về, mỗi vòng một lần. */
    private static final class RingFilter {
        /** Vòng phải khép lại ở đúng đỉnh này, null là ở đỉnh nào cũng được. */
        private final Object home;

        private final Direction direction;
        private final Set<List<Object>> known = new HashSet<>();

        RingFilter(Object home, Direction direction) {
            this.home = home;
            this.direction = direction;
        }

        boolean accepts(TraversedPath ring) {
            List<Object> vertices = ring.vertices();
            if (home != null && !vertices.getLast().equals(home)) {
                return false;
            }
            // Đi được cả hai chiều thì mỗi vòng gặp hai lần, lần sau ngược với lần trước.
            return direction != Direction.BOTH || !known.contains(vertices.reversed()) && known.add(vertices);
        }
    }
}

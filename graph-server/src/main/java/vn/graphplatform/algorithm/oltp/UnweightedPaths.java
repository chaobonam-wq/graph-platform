package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.PathCollector;
import vn.graphplatform.algorithm.oltp.engine.PathSearch;
import vn.graphplatform.algorithm.oltp.engine.PathSearch.Rule;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.algorithm.oltp.engine.TraversedPath;
import vn.graphplatform.execution.traversal.ShortestPaths;
import vn.graphplatform.graphdata.model.Vertex;

/** Đường đi giữa các đỉnh, tính theo số cạnh. */
@Component
class UnweightedPaths implements LocalAlgorithm.Group {
    private static final int ENDS = 100;
    private static final int MANY = 10;

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of(
                "shortestPath",
                (graphWalker, algorithmParameters) -> shortest(graphWalker, algorithmParameters, false),
                "allshortestpaths",
                (graphWalker, algorithmParameters) -> shortest(graphWalker, algorithmParameters, true),
                "multinodeshortestpath",
                UnweightedPaths::betweenMany,
                "paths",
                UnweightedPaths::all,
                "advancedPaths",
                UnweightedPaths::betweenGroups);
    }

    /** Đường ngắn nhất giữa hai đỉnh, một đường hoặc mọi đường cùng ngắn như vậy. */
    private static TraversalResult shortest(
            GraphWalker graphWalker, AlgorithmParameters algorithmParameters, boolean all) {
        List<Object> pair = algorithmParameters.pair("source", "target");
        PathCollector pathCollector = new PathCollector(graphWalker, Long.MAX_VALUE);
        pathCollector.result.vertices(pair);
        shortest(
                graphWalker,
                TraversalStep.from(algorithmParameters),
                pair,
                algorithmParameters.depth("max_depth"),
                all,
                pathCollector);
        return pathCollector.result();
    }

    /** Đường ngắn nhất giữa từng cặp trong một nhóm đỉnh. */
    private static TraversalResult betweenMany(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> vertices = algorithmParameters.vertices("vertices", MANY).stream()
                .map(Vertex::id)
                .toList();
        check(vertices.size() > 1, "Cần ít nhất hai đỉnh");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
        int depth = algorithmParameters.depth("max_depth");
        PathCollector pathCollector = new PathCollector(graphWalker, Long.MAX_VALUE);
        pathCollector.result.vertices(vertices);
        for (int i = 0; i < vertices.size(); i++) {
            for (int j = i + 1; j < vertices.size(); j++) {
                shortest(
                        graphWalker,
                        traversalStep,
                        List.of(vertices.get(i), vertices.get(j)),
                        depth,
                        false,
                        pathCollector);
            }
        }
        return pathCollector.result();
    }

    /** Mọi đường giữa hai đỉnh. */
    private static TraversalResult all(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        Object target = algorithmParameters.vertex("target");
        int depth = algorithmParameters.depth("max_depth");
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        pathCollector.result.vertex(source).vertex(target);
        new PathSearch(
                        graphWalker,
                        source,
                        PathSearch.only(target),
                        PathSearch.repeat(TraversalStep.from(algorithmParameters), depth),
                        Rule.SIMPLE)
                .find(depth, false, pathCollector::add);
        return pathCollector.result();
    }

    /** Mọi đường, hoặc chỉ những đường ngắn nhất, từ mỗi đỉnh nhóm này tới mỗi đỉnh nhóm kia. */
    private static TraversalResult betweenGroups(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> sources = algorithmParameters.vertices("sources", ENDS).stream()
                .map(Vertex::id)
                .toList();
        List<Object> targets = algorithmParameters.vertices("targets", ENDS).stream()
                .map(Vertex::id)
                .toList();
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
        int depth = algorithmParameters.depth("max_depth");
        boolean nearest = algorithmParameters.flag("nearest", true);
        PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
        for (Object source : sources) {
            for (Object target : targets) {
                if (pathCollector.full() || source.equals(target)) {
                    continue;
                }
                new PathSearch(
                                graphWalker,
                                source,
                                PathSearch.only(target),
                                PathSearch.repeat(traversalStep, depth),
                                Rule.SIMPLE)
                        .find(depth, nearest, pathCollector::add);
            }
        }
        return pathCollector.result();
    }

    private static void shortest(
            GraphWalker graphWalker,
            TraversalStep traversalStep,
            List<Object> pair,
            int depth,
            boolean all,
            PathCollector pathCollector) {
        ShortestPaths.find(
                (vertex, forward) -> graphWalker.near(vertex, traversalStep, forward).edges().stream()
                        .peek(edge -> graphWalker.step()),
                pair.getFirst(),
                pair.getLast(),
                depth,
                all,
                edges -> pathCollector.add(new TraversedPath(pair.getFirst(), new ArrayList<>(edges))));
    }
}

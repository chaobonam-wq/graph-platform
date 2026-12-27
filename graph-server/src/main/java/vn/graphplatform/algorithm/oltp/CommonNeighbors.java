package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToDoubleFunction;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.graphdata.model.Edge;

/** Hai đỉnh gần gũi đến đâu, xét theo những hàng xóm mà cả hai cùng có. */
@Component
class CommonNeighbors implements LocalAlgorithm.Group {
    private static final int PAIRS = 1000;

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of(
                "sameNeighbors",
                (graphWalker, algorithmParameters) ->
                        same(graphWalker, algorithmParameters, algorithmParameters.pair("vertex", "other")),
                "sameNeighbors_post",
                CommonNeighbors::sameOfMany,
                "sameneighborsbatch",
                CommonNeighbors::batch,
                "jaccardSimilarity",
                CommonNeighbors::jaccard,
                "jaccardSimilarity_post",
                CommonNeighbors::mostSimilar,
                "adamicadar",
                (graphWalker, algorithmParameters) ->
                        weigh(graphWalker, algorithmParameters, "adamic_adar", degree -> 1 / Math.log(degree)),
                "resourceallocation",
                (graphWalker, algorithmParameters) ->
                        weigh(graphWalker, algorithmParameters, "resource_allocation", degree -> 1.0 / degree));
    }

    /** Những hàng xóm mà mọi đỉnh này cùng có. */
    private static TraversalResult same(
            GraphWalker graphWalker, AlgorithmParameters algorithmParameters, List<Object> vertices) {
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        List<Object> common = common(graphWalker, vertices, traversalStep).stream()
                .limit(algorithmParameters.limit("limit"))
                .toList();
        return draw(new TraversalResult(), graphWalker, vertices, traversalStep, common)
                .with("found", common);
    }

    private static TraversalResult sameOfMany(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> vertices = algorithmParameters.vertexList("vertex_list");
        check(vertices.size() > 1 && vertices.size() <= PAIRS, "Hãy nhập từ 2 đến %d đỉnh khác nhau", PAIRS);
        return same(graphWalker, algorithmParameters, vertices);
    }

    private static TraversalResult batch(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<List<Object>> pairs = algorithmParameters.pairs("vertex_list");
        check(!pairs.isEmpty() && pairs.size() <= PAIRS, "Hãy nhập từ 1 đến %d cặp đỉnh", PAIRS);
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        long limit = algorithmParameters.limit("limit");
        TraversalResult result = new TraversalResult();
        List<List<Object>> found = new ArrayList<>();
        for (List<Object> pair : pairs) {
            List<Object> common = common(graphWalker, pair, traversalStep).stream()
                    .limit(limit)
                    .toList();
            draw(result, graphWalker, pair, traversalStep, common);
            found.add(common);
        }
        return result.with("found", found);
    }

    /** Hệ số Jaccard: số hàng xóm chung chia cho số hàng xóm của cả hai. */
    private static TraversalResult jaccard(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> pair = algorithmParameters.pair("vertex", "other");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        return draw(new TraversalResult(), graphWalker, pair, traversalStep, common(graphWalker, pair, traversalStep))
                .with("jaccardsimilarity", jaccard(graphWalker, pair.getFirst(), pair.getLast(), traversalStep));
    }

    /**
     * Những đỉnh giống đỉnh này nhất theo hệ số Jaccard. Nếu {@code nearby} thì kể cả những đỉnh chỉ cách một hai bước
     * mà không có hàng xóm chung nào; chúng được 0 điểm.
     */
    private static TraversalResult mostSimilar(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object vertex = algorithmParameters.vertex("vertex");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
        Map<Object, Double> scores = new HashMap<>();
        for (Object neighbor : graphWalker.neighbors(vertex, traversalStep, true)) {
            for (Object other : graphWalker.neighbors(neighbor, traversalStep, false)) {
                graphWalker.step();
                if (!other.equals(vertex)) {
                    scores.computeIfAbsent(other, any -> jaccard(graphWalker, vertex, other, traversalStep));
                }
            }
        }
        if (algorithmParameters.flag("nearby", false)) {
            Neighborhood.spread(graphWalker, List.of(vertex), traversalStep, 2, true, Long.MAX_VALUE).stream()
                    .skip(1)
                    .forEach(layer -> layer.keySet().forEach(other -> scores.putIfAbsent(other, 0.0)));
        }
        Map<Object, Double> top = TraversalResult.top(scores, algorithmParameters.limit("top"));
        TraversalResult result = new TraversalResult().vertex(vertex);
        top.keySet()
                .forEach(other -> draw(
                        result,
                        graphWalker,
                        List.of(vertex, other),
                        traversalStep,
                        common(graphWalker, List.of(vertex, other), traversalStep)));
        return result.with("jaccardsimilarity", top);
    }

    /** Cộng điểm của từng hàng xóm chung. Hàng xóm chung càng ít người biết thì càng đáng kể. */
    private static TraversalResult weigh(
            GraphWalker graphWalker, AlgorithmParameters algorithmParameters, String name, IntToDoubleFunction weight) {
        List<Object> pair = algorithmParameters.pair("vertex", "other");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
        Set<Object> common = common(graphWalker, pair, traversalStep);
        // Hàng xóm chung thì có ít nhất hai đỉnh nối tới, chỉ thấy ít hơn khi bị max_degree cắt bớt.
        double score = common.stream()
                .mapToDouble(vertex -> weight.applyAsDouble(Math.max(
                        2, graphWalker.neighbors(vertex, traversalStep, false).size())))
                .sum();
        return draw(new TraversalResult(), graphWalker, pair, traversalStep, common)
                .with(name, score);
    }

    private static Set<Object> common(GraphWalker graphWalker, List<Object> vertices, TraversalStep traversalStep) {
        Set<Object> common = graphWalker.neighbors(vertices.getFirst(), traversalStep, true);
        vertices.stream()
                .skip(1)
                .forEach(vertex -> common.retainAll(graphWalker.neighbors(vertex, traversalStep, true)));
        return common;
    }

    private static double jaccard(GraphWalker graphWalker, Object a, Object b, TraversalStep traversalStep) {
        int common = common(graphWalker, List.of(a, b), traversalStep).size();
        int all = graphWalker.neighbors(a, traversalStep, true).size()
                + graphWalker.neighbors(b, traversalStep, true).size()
                - common;
        return all == 0 ? 0 : (double) common / all;
    }

    /** Các đỉnh này, những hàng xóm chung và những cạnh nối chúng. */
    private static TraversalResult draw(
            TraversalResult result,
            GraphWalker graphWalker,
            List<Object> vertices,
            TraversalStep traversalStep,
            Collection<Object> common) {
        result.vertices(vertices).vertices(common);
        for (Object vertex : vertices) {
            for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
                if (common.contains(edge.other(vertex))) {
                    result.edge(edge);
                }
            }
        }
        return result;
    }
}

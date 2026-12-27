package vn.graphplatform.algorithm.oltp;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.algorithm.oltp.engine.TraversedPath;
import vn.graphplatform.graphdata.model.Edge;

/** Vùng quanh một đỉnh, loang ra từng lớp (Breadth-First Search). */
@Component
class Neighborhood implements LocalAlgorithm.Group {
    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of(
                "kout",
                (graphWalker, algorithmParameters) ->
                        kOut(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters)),
                "kout_post",
                (graphWalker, algorithmParameters) ->
                        kOut(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters.at("steps"))),
                "kneighbor",
                (graphWalker, algorithmParameters) ->
                        kNeighbor(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters)),
                "kneighbor_post",
                (graphWalker, algorithmParameters) -> kNeighbor(
                        graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters.at("steps"))),
                "egonet",
                Neighborhood::egonet);
    }

    /**
     * Những đỉnh cách đỉnh xuất phát đúng {@code max_depth} bước. Nếu {@code nearest} thì tính theo đường ngắn nhất,
     * còn không thì mọi cách đi hết chừng đó bước đều được, kể cả đi vòng lại, miễn không quay về đỉnh xuất phát.
     */
    private static TraversalResult kOut(
            GraphWalker graphWalker, AlgorithmParameters algorithmParameters, TraversalStep traversalStep) {
        Object source = algorithmParameters.vertex("source");
        int depth = algorithmParameters.depth("max_depth");
        List<Map<Object, Edge>> layers = spread(
                graphWalker,
                List.of(source),
                traversalStep,
                depth,
                algorithmParameters.flag("nearest", true),
                Long.MAX_VALUE);
        TraversalResult result = new TraversalResult().vertex(source);
        if (layers.size() <= depth) {
            return result.with("found", List.of());
        }
        List<Object> found = layers.getLast().keySet().stream()
                .limit(algorithmParameters.limit("limit"))
                .toList();
        boolean paths = algorithmParameters.flag("with_path", false);
        for (Object vertex : found) {
            TraversedPath path = back(layers, vertex, depth);
            if (paths) {
                result.path(path);
            } else {
                result.edges(path.edges());
            }
        }
        return result.vertices(found).with("found", found);
    }

    /** Lần ngược về xem đã đi đường nào để tới một đỉnh của lớp thứ {@code depth}. */
    private static TraversedPath back(List<Map<Object, Edge>> layers, Object vertex, int depth) {
        List<Edge> edges = new ArrayList<>();
        Object at = vertex;
        for (int i = depth; i > 0; i--) {
            Edge edge = layers.get(i).get(at);
            edges.add(edge);
            at = edge.other(at);
        }
        return new TraversedPath(at, edges.reversed());
    }

    /** Mọi đỉnh cách đỉnh xuất phát không quá {@code max_depth} bước. */
    private static TraversalResult kNeighbor(
            GraphWalker graphWalker, AlgorithmParameters algorithmParameters, TraversalStep traversalStep) {
        Object source = algorithmParameters.vertex("source");
        List<Map<Object, Edge>> layers = spread(
                graphWalker,
                List.of(source),
                traversalStep,
                algorithmParameters.depth("max_depth"),
                true,
                algorithmParameters.limit("limit"));
        TraversalResult result = new TraversalResult().vertex(source);
        List<Object> found = new ArrayList<>();
        layers.stream()
                .skip(1)
                .forEach(layer -> layer.forEach((vertex, edge) -> {
                    found.add(vertex);
                    result.edge(edge);
                }));
        if (algorithmParameters.flag("with_path", false)) {
            addPaths(result, layers);
        }
        return result.vertices(found).with("found", found);
    }

    private static void addPaths(TraversalResult result, List<Map<Object, Edge>> layers) {
        for (int i = 1; i < layers.size(); i++) {
            for (Object vertex : layers.get(i).keySet()) {
                result.path(back(layers, vertex, i));
            }
        }
    }

    /** Các đỉnh quanh một nhóm đỉnh, cùng mọi cạnh nối chúng với nhau. */
    private static TraversalResult egonet(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        List<Object> sources = algorithmParameters.vertexList("sources");
        TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("steps"));
        List<Map<Object, Edge>> layers = spread(
                graphWalker,
                sources,
                traversalStep,
                algorithmParameters.depth("max_depth"),
                true,
                algorithmParameters.limit("limit"));
        Set<Object> found = new LinkedHashSet<>();
        layers.forEach(layer -> found.addAll(layer.keySet()));
        TraversalResult result = new TraversalResult().vertices(found).with("found", found);
        if (algorithmParameters.flag("with_path", false)) {
            addPaths(result, layers);
        }
        for (Object vertex : found) {
            for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
                if (found.contains(edge.other(vertex))) {
                    result.edge(edge);
                }
            }
        }
        return result;
    }

    /**
     * Loang ra từng lớp. Mỗi lớp cho biết từng đỉnh và cạnh đã đi để tới đó; lớp 0 là các đỉnh xuất phát.
     *
     * @param nearest đỉnh đã gặp ở lớp trước thì không tính nữa; không thì chỉ các đỉnh xuất phát là không tính lại
     * @param limit dừng khi đã gặp chừng này đỉnh, không kể các đỉnh xuất phát
     */
    static List<Map<Object, Edge>> spread(
            GraphWalker graphWalker,
            Collection<Object> sources,
            TraversalStep traversalStep,
            int depth,
            boolean nearest,
            long limit) {
        Map<Object, Edge> start = new LinkedHashMap<>();
        sources.forEach(source -> start.put(source, null));
        List<Map<Object, Edge>> layers = new ArrayList<>(List.of(start));
        Set<Object> seen = new HashSet<>(sources);
        long count = 0;
        while (layers.size() <= depth && !layers.getLast().isEmpty()) {
            Map<Object, Edge> next = new LinkedHashMap<>();
            for (Object vertex : layers.getLast().keySet()) {
                for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
                    graphWalker.step();
                    Object other = edge.other(vertex);
                    if (nearest ? !seen.add(other) : start.containsKey(other)) {
                        continue;
                    }
                    if (next.putIfAbsent(other, edge) != null || ++count < limit) {
                        continue;
                    }
                    layers.add(next);
                    return layers;
                }
            }
            layers.add(next);
        }
        return layers;
    }
}

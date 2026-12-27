package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;

/** Một lần tìm những đỉnh có phần lớn hàng xóm trùng với các đỉnh cho trước. */
final class FusiformSearch {
    private static final int SOURCES = 10_000;

    private final GraphWalker graphWalker;
    private final List<Vertex> sources;
    private final TraversalStep step;
    /** Đỉnh đang xét phải có từ chừng này hàng xóm. */
    private final long minNeighbors;
    /** Phần hàng xóm chung, từ 0 tới 1, từ mức này trở lên mới tính. */
    private final double alpha;
    /** Phải có từ chừng này đỉnh giống nó. */
    private final long minSimilars;
    /** Chỉ lấy chừng này đỉnh giống nhất. */
    private final long top;
    /** Các đỉnh tìm được phải có từ chừng này giá trị khác nhau ở thuộc tính {@code group}. */
    private final String group;

    private final long minGroups;
    /** Kèm theo những hàng xóm chung. */
    private final boolean withShared;

    private final long limit;

    private final TraversalResult result = new TraversalResult();

    FusiformSearch(GraphWalker graphWalker, AlgorithmParameters parameters) {
        this.graphWalker = graphWalker;
        this.sources = parameters.vertices("sources", SOURCES);
        this.step = TraversalStep.from(parameters);
        this.minNeighbors = parameters.whole("min_neighbors", 1, 1, Integer.MAX_VALUE);
        this.alpha = parameters.real("alpha", 1, 1);
        this.minSimilars = parameters.whole("min_similars", 1, 1, Integer.MAX_VALUE);
        long most = parameters.whole("top", 0, 0, Integer.MAX_VALUE);
        this.top = most == 0 ? Long.MAX_VALUE : most;
        this.group = parameters.text("group_property");
        this.minGroups = parameters.whole("min_groups", 0, 0, Integer.MAX_VALUE);
        check(group != null || minGroups == 0, "Chưa nhập 'group_property' nên không dùng được 'min_groups'");
        this.withShared = parameters.flag("with_intermediary", false);
        this.limit = parameters.limit("limit");
    }

    TraversalResult run() {
        Map<Object, Object> found = new LinkedHashMap<>();
        for (Vertex source : sources) {
            if (found.size() == limit) {
                break;
            }
            Set<Object> neighbors = graphWalker.neighbors(source.id(), step, true);
            if (neighbors.size() >= minNeighbors) {
                Map<Object, List<Object>> shared = sharedNeighbors(source.id(), neighbors);
                Map<Object, Double> similars = mostSimilar(shared, neighbors.size());
                if (similars != null && hasEnoughGroups(source.id(), similars.keySet())) {
                    found.put(source.id(), describe(source.id(), similars, shared));
                }
            }
        }
        return result.with("similars", found);
    }

    /** Đỉnh → những hàng xóm mà nó có chung với đỉnh đang xét. */
    private Map<Object, List<Object>> sharedNeighbors(Object source, Set<Object> neighbors) {
        Map<Object, List<Object>> shared = new LinkedHashMap<>();
        for (Object neighbor : neighbors) {
            for (Object other : graphWalker.neighbors(neighbor, step, false)) {
                graphWalker.step();
                if (!other.equals(source)) {
                    shared.computeIfAbsent(other, any -> new ArrayList<>()).add(neighbor);
                }
            }
        }
        return shared;
    }

    /** Các đỉnh giống nhất kèm điểm, null nếu có ít đỉnh giống hơn mức cần. */
    private Map<Object, Double> mostSimilar(Map<Object, List<Object>> shared, int neighbors) {
        Map<Object, Double> scores = new LinkedHashMap<>();
        shared.forEach((other, common) -> {
            double score = (double) common.size() / neighbors;
            if (score >= alpha) {
                scores.put(other, score);
            }
        });
        return scores.size() < minSimilars ? null : TraversalResult.top(scores, top);
    }

    private boolean hasEnoughGroups(Object source, Set<Object> similars) {
        if (group == null) {
            return true;
        }
        Set<Object> groups = new HashSet<>();
        groups.add(groupOf(source));
        similars.forEach(similar -> groups.add(groupOf(similar)));
        return groups.size() >= minGroups;
    }

    private Object groupOf(Object vertex) {
        return graphWalker.vertex(vertex).properties().get(group);
    }

    private List<Map<String, Object>> describe(
            Object source, Map<Object, Double> similars, Map<Object, List<Object>> shared) {
        List<Map<String, Object>> rows = new ArrayList<>();
        similars.forEach((other, score) -> {
            Map<String, Object> row = new LinkedHashMap<>(Map.of("id", other, "score", score));
            result.vertex(other);
            if (withShared) {
                row.put("intermediaries", shared.get(other));
                draw(List.of(source, other), shared.get(other));
            }
            rows.add(row);
        });
        result.vertex(source);
        return rows;
    }

    /** Thêm vào hình các cạnh nối hai đỉnh này với những hàng xóm chung. */
    private void draw(List<Object> ends, List<Object> shared) {
        Set<Object> middle = new HashSet<>(shared);
        for (Object end : ends) {
            for (Edge edge : graphWalker.edges(end, step)) {
                if (middle.contains(edge.other(end))) {
                    result.edge(edge);
                }
            }
        }
    }
}

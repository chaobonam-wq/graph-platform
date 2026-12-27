package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.schema.model.EdgeLabel;

/** Gợi ý đỉnh liên quan: tưởng tượng một người đi ngẫu nhiên từ đỉnh xuất phát, đỉnh nào hay được ghé thì điểm cao. */
@Component
class PersonalizedRanking implements LocalAlgorithm.Group {
    private static final int LAYERS = 50;

    enum Keep {
        SAME_LABEL,
        OTHER_LABEL,
        BOTH_LABEL
    }

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of("personalrank", PersonalizedRanking::personal, "neighborrank", PersonalizedRanking::byLayer);
    }

    /**
     * Gợi ý kiểu "người mua cái này cũng mua cái kia", trên những cạnh nối hai loại đỉnh khác nhau (PersonalRank). Mỗi
     * bước, người đó đi tiếp với xác suất {@code alpha}, còn lại thì quay về đỉnh xuất phát.
     */
    private static TraversalResult personal(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        String home = graphWalker.vertex(source).label();
        EdgeLabel label = algorithmParameters.edgeLabel("label");
        check(
                !Objects.equals(label.sourceLabel(), label.targetLabel()),
                "Loại cạnh '%s' phải nối hai loại đỉnh khác nhau",
                label.name());
        check(
                home.equals(label.sourceLabel()) || home.equals(label.targetLabel()),
                "Loại cạnh '%s' không nối với loại đỉnh '%s'",
                label.name(),
                home);
        TraversalStep out = TraversalStep.from(algorithmParameters, Direction.OUT);
        TraversalStep in = out.opposite();
        double alpha = algorithmParameters.real("alpha", 0.85, 1);
        double enough = algorithmParameters.real("max_diff", 0.0001, 1);
        long depth = algorithmParameters.whole("max_depth", 5, 2, LAYERS);
        Keep keep = algorithmParameters.choice("with_label", Keep.BOTH_LABEL);

        Map<Object, Double> ranks = Map.of(source, 1.0);
        double change = Double.MAX_VALUE;
        for (int i = 0; i < depth && change >= enough; i++) {
            Map<Object, Double> next = new HashMap<>();
            next.put(source, 1 - alpha);
            for (Map.Entry<Object, Double> entry : ranks.entrySet()) {
                boolean atSource = graphWalker.vertex(entry.getKey()).label().equals(label.sourceLabel());
                Set<Object> neighbors = graphWalker.neighbors(entry.getKey(), atSource ? out : in, true);
                for (Object neighbor : neighbors) {
                    graphWalker.step();
                    next.merge(neighbor, entry.getValue() * alpha / neighbors.size(), Double::sum);
                }
            }
            change = difference(ranks, next);
            ranks = next;
        }
        // Những đỉnh đã nối thẳng với đỉnh xuất phát thì không cần gợi ý nữa.
        Map<Object, Double> suggested = new HashMap<>(ranks);
        suggested.remove(source);
        suggested.keySet().removeAll(graphWalker.neighbors(source, home.equals(label.sourceLabel()) ? out : in, true));
        if (keep != Keep.BOTH_LABEL) {
            suggested
                    .keySet()
                    .removeIf(vertex -> graphWalker.vertex(vertex).label().equals(home) != (keep == Keep.SAME_LABEL));
        }
        Map<Object, Double> top = TraversalResult.top(suggested, algorithmParameters.limit("limit"));
        return new TraversalResult().vertex(source).vertices(top.keySet()).with("ranks", top);
    }

    private static double difference(Map<Object, Double> before, Map<Object, Double> after) {
        Set<Object> all = new HashSet<>(before.keySet());
        all.addAll(after.keySet());
        return all.stream()
                .mapToDouble(vertex -> Math.abs(before.getOrDefault(vertex, 0.0) - after.getOrDefault(vertex, 0.0)))
                .sum();
    }

    /**
     * Chấm điểm từng lớp đỉnh quanh đỉnh xuất phát (NeighborRank). Mỗi đỉnh chia đều {@code alpha} phần điểm của mình
     * cho các hàng xóm: hàng xóm cùng lớp hay lớp trước thì được cộng thêm, hàng xóm mới thì thành lớp tiếp theo.
     */
    private static TraversalResult byLayer(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        double alpha = algorithmParameters.real("alpha", 0.85, 1);
        List<AlgorithmParameters> steps = algorithmParameters.list("steps");
        check(!steps.isEmpty() && steps.size() <= LAYERS, "Cần từ 1 đến %d bước", LAYERS);

        List<Map<Object, Double>> layers = new ArrayList<>(List.of(Map.of(source, 1.0)));
        Map<Object, Integer> layerOf = new HashMap<>(Map.of(source, 0));
        for (AlgorithmParameters step : steps) {
            TraversalStep traversalStep = TraversalStep.from(step);
            int last = layers.size() - 1;
            Map<Object, Double> extra = new HashMap<>();
            for (Map.Entry<Object, Double> one : layers.get(last).entrySet()) {
                double amount = one.getValue() * alpha;
                share(graphWalker, traversalStep, source, one.getKey(), amount, (neighbor, part) -> {
                    Integer layer = layerOf.get(neighbor);
                    if (layer != null) {
                        Map<Object, Double> receiving = layer == last ? extra : layers.get(layer);
                        receiving.merge(neighbor, part, Double::sum);
                    }
                });
            }
            extra.forEach((vertex, part) -> layers.get(last).merge(vertex, part, Double::sum));
            // Điểm nhận từ hàng xóm cùng lớp cũng được chia tiếp cho lớp sau.
            Map<Object, Double> next = new HashMap<>();
            for (Map.Entry<Object, Double> one : layers.get(last).entrySet()) {
                double amount = one.getValue() * alpha;
                share(graphWalker, traversalStep, source, one.getKey(), amount, (neighbor, part) -> {
                    if (!layerOf.containsKey(neighbor)) {
                        next.merge(neighbor, part, Double::sum);
                    }
                });
            }
            next.keySet().forEach(vertex -> layerOf.put(vertex, last + 1));
            layers.add(next);
        }
        TraversalResult result = new TraversalResult();
        List<Map<Object, Double>> shown = new ArrayList<>(List.of(layers.getFirst()));
        for (int i = 0; i < steps.size(); i++) {
            shown.add(TraversalResult.top(layers.get(i + 1), steps.get(i).whole("top", 100, 1, 1000)));
        }
        shown.forEach(layer -> result.vertices(layer.keySet()));
        return result.with("rankslist", shown);
    }

    private interface Receiver {
        void take(Object neighbor, double part);
    }

    /** Chia đều cho các hàng xóm, trừ đỉnh xuất phát. */
    private static void share(
            GraphWalker graphWalker,
            TraversalStep traversalStep,
            Object source,
            Object vertex,
            double amount,
            Receiver receiver) {
        Set<Object> neighbors = graphWalker.neighbors(vertex, traversalStep, true);
        neighbors.remove(source);
        for (Object neighbor : neighbors) {
            graphWalker.step();
            receiver.take(neighbor, amount / neighbors.size());
        }
    }
}

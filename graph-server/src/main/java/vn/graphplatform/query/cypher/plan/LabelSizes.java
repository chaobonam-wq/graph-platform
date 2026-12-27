package vn.graphplatform.query.cypher.plan;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.schema.model.Label;

/** Mỗi loại đỉnh, loại cạnh có khoảng bao nhiêu. Hỏi kho một lần rồi nhớ tới hết câu. */
final class LabelSizes {
    private final LimitedGraphSession data;
    private final Map<String, Double> vertices = new HashMap<>();
    private final Map<String, Double> edges = new HashMap<>();

    LabelSizes(LimitedGraphSession data) {
        this.data = data;
    }

    /** Rỗng là mọi loại. */
    double vertices(Collection<String> labels) {
        Collection<String> asked = labels.isEmpty()
                ? data.schema().vertexLabels().stream().map(Label::name).toList()
                : labels;
        return asked.stream()
                .mapToDouble(name -> count(name, vertices, data.schema().vertexLabels()))
                .sum();
    }

    double edges(String label) {
        return count(label, edges, data.schema().edgeLabels());
    }

    private double count(String name, Map<String, Double> known, List<? extends Label> labels) {
        return known.computeIfAbsent(
                name,
                _ -> labels.stream()
                        .filter(label -> label.name().equals(name))
                        .findFirst()
                        .map(label -> (double) data.estimate(label, List.of()).rows())
                        .orElse(0.0));
    }
}

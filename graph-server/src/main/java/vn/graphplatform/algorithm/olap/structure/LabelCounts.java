package vn.graphplatform.algorithm.olap.structure;

import java.util.List;
import java.util.Map;
import java.util.function.ToLongBiFunction;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.VertexLabel;

/** Đếm đỉnh hoặc cạnh của từng loại. Tổng cộng ghi ở tên {@code *}. */
@Component
class LabelCounts implements GlobalAlgorithm.Group {
    private static final String ALL = "*";

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("vertex_count", LabelCounts::countVertices, "edge_count", LabelCounts::countEdges);
    }

    private static AlgorithmOutcome countVertices(AlgorithmRun algorithmRun) {
        return algorithmRun.read(view -> {
            List<String> labels =
                    view.schema().vertexLabels().stream().map(VertexLabel::name).toList();
            return count(view, labels, LimitedGraphSession::countVertices);
        });
    }

    private static AlgorithmOutcome countEdges(AlgorithmRun algorithmRun) {
        return algorithmRun.read(view -> {
            List<String> labels = view.schema().edgeLabels().stream()
                    .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                    .map(EdgeLabel::name)
                    .toList();
            return count(view, labels, LimitedGraphSession::countEdges);
        });
    }

    private static AlgorithmOutcome count(
            LimitedGraphSession view, List<String> labels, ToLongBiFunction<LimitedGraphSession, List<String>> count) {
        AlgorithmOutcome algorithmOutcome = AlgorithmOutcome.rows(false, List.of());
        long all = 0;
        for (String label : labels) {
            long one = count.applyAsLong(view, List.of(label));
            algorithmOutcome.with(label, one);
            all += one;
        }
        return algorithmOutcome.with(ALL, all);
    }
}

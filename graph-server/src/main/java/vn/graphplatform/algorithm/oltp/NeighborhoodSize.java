package vn.graphplatform.algorithm.oltp;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.algorithm.oltp.engine.GraphWalker;
import vn.graphplatform.algorithm.oltp.engine.LocalAlgorithm;
import vn.graphplatform.algorithm.oltp.engine.TraversalResult;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep;
import vn.graphplatform.graphdata.model.Edge;

/** Chỉ đếm, không đưa ra danh sách, nên vùng rất lớn cũng đếm được. */
@Component
class NeighborhoodSize implements LocalAlgorithm.Group {
    private static final int STEPS = 50;

    @Override
    public Map<String, LocalAlgorithm> algorithms() {
        return Map.of("count", NeighborhoodSize::count);
    }

    /**
     * Đi lần lượt từng bước rồi đếm số cạnh đi được ở bước cuối. Nếu {@code contains_traversed} thì đếm cả những bước
     * trước và đỉnh xuất phát. Mỗi đỉnh chỉ đi tiếp một lần; {@code dedup_size} là số đỉnh được nhớ để tránh đi lại, 0
     * là không cần nhớ.
     */
    private static TraversalResult count(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
        Object source = algorithmParameters.vertex("source");
        List<TraversalStep> steps = algorithmParameters.list("steps").stream()
                .map(TraversalStep::from)
                .toList();
        check(!steps.isEmpty() && steps.size() <= STEPS, "Cần từ 1 đến %d bước", STEPS);
        boolean all = algorithmParameters.flag("contains_traversed", false);
        long memory = algorithmParameters.whole("dedup_size", 1_000_000, -1, Long.MAX_VALUE);
        long count = new Counter(graphWalker, steps, all, memory == -1 ? Long.MAX_VALUE : memory, new HashSet<>())
                .from(source, 0);
        return new TraversalResult().vertex(source).with("count", all ? count + 1 : count);
    }

    /** @param known những đỉnh đã đi qua */
    private record Counter(GraphWalker walker, List<TraversalStep> steps, boolean all, long memory, Set<Object> known) {
        long from(Object vertex, int at) {
            if (known.contains(vertex)) {
                return 0;
            }
            if (known.size() < memory) {
                known.add(vertex);
            }
            List<Edge> edges = walker.edges(vertex, steps.get(at));
            if (at == steps.size() - 1) {
                return edges.size();
            }
            long count = all ? edges.size() : 0;
            for (Edge edge : edges) {
                walker.step();
                count += from(edge.other(vertex), at + 1);
            }
            return count;
        }
    }
}

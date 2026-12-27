package vn.graphplatform.algorithm.oltp.engine;

import java.util.List;
import java.util.Set;
import vn.graphplatform.algorithm.domain.AlgorithmParameters;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;

/** Cách đi một bước: theo cạnh nào, tới đỉnh nào, mỗi đỉnh xem bao nhiêu cạnh. */
public final class TraversalStep {
    /**
     * Điều kiện của một cạnh hoặc một đỉnh.
     *
     * @param labels tên các loại, rỗng là mọi loại
     */
    record Filter(Set<String> labels, List<Condition> conditions) {}

    public final Direction direction;
    /** Cạnh chỉ cần khớp một trong các điều kiện. */
    final List<Filter> edges;
    /** Đỉnh ở đầu bên kia chỉ cần khớp một trong các điều kiện. Rỗng là đỉnh nào cũng được. */
    final List<Filter> vertices;
    /** Mỗi đỉnh chỉ xem chừng này cạnh. */
    final long maxDegree;
    /** Không đi tiếp từ đỉnh có từ chừng này cạnh trở lên, 0 là đỉnh nào cũng đi tiếp. */
    final long skipDegree;
    /** Mỗi đỉnh chỉ chọn ngẫu nhiên chừng này cạnh. */
    final long sample;

    TraversalStep(
            Direction direction,
            List<Filter> edges,
            List<Filter> vertices,
            long maxDegree,
            long skipDegree,
            long sample) {
        this.direction = direction;
        this.edges = edges;
        this.vertices = vertices;
        this.maxDegree = maxDegree;
        this.skipDegree = skipDegree;
        this.sample = sample;
    }

    public static TraversalStep from(AlgorithmParameters algorithmParameters) {
        return from(algorithmParameters, algorithmParameters.choice("direction", Direction.BOTH));
    }

    public static TraversalStep from(AlgorithmParameters algorithmParameters, Direction direction) {
        List<Filter> edges = algorithmParameters.list("edge_steps").stream()
                .map(item -> new Filter(item.edgeLabels(), item.conditions()))
                .toList();
        List<Filter> vertices = algorithmParameters.list("vertex_steps").stream()
                .map(item -> new Filter(item.vertexLabels(), item.conditions()))
                .toList();
        return new TraversalStep(
                direction,
                edges.isEmpty()
                        ? List.of(new Filter(algorithmParameters.edgeLabels(), algorithmParameters.conditions()))
                        : edges,
                vertices,
                algorithmParameters.limit("max_degree"),
                algorithmParameters.whole("skip_degree", 0, 0, Integer.MAX_VALUE),
                algorithmParameters.limit("sample"));
    }

    /** Như bước này nhưng đi ngược chiều cạnh. */
    public TraversalStep opposite() {
        return new TraversalStep(opposite(direction), edges, vertices, maxDegree, skipDegree, sample);
    }

    static Direction opposite(Direction direction) {
        return switch (direction) {
            case OUT -> Direction.IN;
            case IN -> Direction.OUT;
            case BOTH -> Direction.BOTH;
        };
    }
}

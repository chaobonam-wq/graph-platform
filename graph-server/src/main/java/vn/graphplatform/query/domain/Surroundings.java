package vn.graphplatform.query.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;

/**
 * Một đỉnh và những gì nối với nó, để kể cho người xem.
 *
 * <p>Mỗi loại quan hệ lấy riêng một ít và đếm riêng. Lấy chung một mẻ thì ở đỉnh "Hà Nội", mấy trăm người dân chiếm hết
 * chỗ, người xem không biết ở đó còn có trường học, công ty.
 *
 * @param relations số cạnh của từng loại quan hệ, chỉ gồm loại có cạnh
 */
public record Surroundings(Map<String, Object> graphView, List<Relation> relations) {
    /** Đếm tới đây là đủ biết "rất nhiều". Đỉnh có cả triệu cạnh mà đếm cho hết thì người xem phải ngồi chờ. */
    static final int COUNTED = 10_000;

    /** @param complete false nếu còn nhiều hơn {@code count} */
    public record Relation(String label, long count, boolean complete) {}

    /** @param each mỗi loại quan hệ lấy tối đa ngần này cạnh */
    public static Surroundings of(GraphReadSession view, Vertex start, List<EdgeLabel> labels, int each) {
        Map<Object, Vertex> vertices = new LinkedHashMap<>(Map.of(start.id(), start));
        Map<EdgeId, Edge> edges = new LinkedHashMap<>();
        List<Relation> relations = new ArrayList<>();
        for (EdgeLabel label : labels) {
            long[] count = {0};
            of(view, start, label).limit(COUNTED + 1L).forEach(edge -> {
                if (count[0]++ >= each) {
                    return;
                }
                Object other = edge.source().equals(start.id()) ? edge.target() : edge.source();
                vertices.computeIfAbsent(other, view::vertex);
                edges.put(edge.id(), edge);
            });
            if (count[0] > 0) {
                relations.add(new Relation(label.name(), Math.min(count[0], COUNTED), count[0] <= COUNTED));
            }
        }
        return new Surroundings(GraphJson.of(vertices.values(), edges.values()), List.copyOf(relations));
    }

    /** Mọi cạnh của một loại. Cạnh nối đỉnh với chính nó chỉ tính một lần. */
    public static Stream<Edge> of(GraphReadSession view, Vertex vertex, EdgeLabel label) {
        List<String> only = List.of(label.name());
        return Stream.concat(
                view.edges(vertex.id(), Direction.OUT, only),
                view.edges(vertex.id(), Direction.IN, only)
                        .filter(edge -> !edge.source().equals(edge.target())));
    }

    /** Những loại quan hệ mà đỉnh loại này có thể có, theo thứ tự khai báo. */
    public static List<EdgeLabel> labels(GraphReadSession view, Vertex vertex) {
        return view.schema().edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .filter(label -> vertex.label().equals(label.sourceLabel())
                        || vertex.label().equals(label.targetLabel()))
                .toList();
    }
}

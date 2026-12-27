package vn.graphplatform.ai.answer.application;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;

/**
 * Loang ra từng bước quanh vài đỉnh, gom các cạnh gặp được vào hình. Mỗi loại cạnh được một phần, để loại có hàng nghìn
 * cạnh không che mất loại chỉ có một cạnh.
 */
final class SurroundingsCollector {
    private static final int MOST_EDGES = 150;
    /** Số cạnh lấy cho mỗi đỉnh ở mỗi loại và mỗi chiều: bước đầu nhiều, bước sau ít. */
    private static final int[] EDGES_AT_STEP = {20, 4};
    /**
     * Đọc nhiều hơn số cần lấy chừng này lần, để chọn được cạnh tới nhiều đỉnh khác nhau. Đỉnh ở bước sau mà còn nhiều
     * hơn thế thì là chỗ mọi đường đều đi qua, như một thành phố: vài cư dân bất kỳ của nó không nói gì về người được
     * hỏi.
     */
    private static final int WIDER = 10;

    private final LimitedGraphSession view;
    private final DrawableGraph drawableGraph;
    private final List<String> labels;
    private final Set<Object> seen = new HashSet<>();
    /** Những loại cạnh chưa lấy hết. */
    private final Set<String> incomplete = new TreeSet<>();
    /** Còn được lấy bao nhiêu cạnh. */
    private int room = MOST_EDGES;

    SurroundingsCollector(LimitedGraphSession view, DrawableGraph drawableGraph) {
        this.view = view;
        this.drawableGraph = drawableGraph;
        this.labels = view.schema().edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .map(EdgeLabel::name)
                .toList();
    }

    /** @return câu nói rõ chỗ nào chưa lấy hết, để mô hình không đếm hay kết luận từ một danh sách thiếu */
    String collectAround(List<Vertex> starts) {
        List<Object> front = starts.stream().map(Vertex::id).filter(seen::add).toList();
        for (int step = 0; step < EDGES_AT_STEP.length; step++) {
            List<Object> next = new ArrayList<>();
            for (Edge edge : edgesOf(front, step)) {
                if (room-- <= 0) {
                    return "\nMới ghi một phần vì quanh đây có quá nhiều cạnh";
                }
                drawableGraph.add(edge);
                Stream.of(edge.source(), edge.target()).filter(seen::add).forEach(next::add);
            }
            front = next;
        }
        return incomplete.isEmpty() ? "" : "\nMới ghi một phần, còn nữa: cạnh loại " + String.join(", ", incomplete);
    }

    /** Loại nào lấy được đủ thì nói được nhiều hơn loại chỉ lấy vài cạnh làm mẫu, nên đứng trước. */
    private List<Edge> edgesOf(List<Object> front, int step) {
        List<Edge> whole = new ArrayList<>();
        List<Edge> samples = new ArrayList<>();
        for (Object vertex : front) {
            for (Direction direction : List.of(Direction.OUT, Direction.IN)) {
                for (String label : labels) {
                    if (whole.size() < room) {
                        readEdges(vertex, direction, label, step, whole, samples);
                    }
                }
            }
        }
        return Stream.concat(whole.stream(), samples.stream()).toList();
    }

    private void readEdges(
            Object vertex, Direction direction, String label, int step, List<Edge> whole, List<Edge> samples) {
        int most = EDGES_AT_STEP[step];
        List<Edge> found;
        try (Stream<Edge> edges = view.edges(vertex, direction, List.of(label))) {
            found = edges.limit((long) most * WIDER).toList();
        }
        boolean crossroads = step > 0 && found.size() == most * WIDER;
        if (found.size() > most) {
            incomplete.add(label);
        }
        if (!crossroads) {
            List<Edge> target = found.size() > most ? samples : whole;
            differentEndsFirst(found, vertex).limit(most).forEach(target::add);
        }
    }

    /** Mỗi đỉnh bên kia một cạnh trước đã, để người được gọi trăm lần không che mất người chỉ được gọi một lần. */
    private static Stream<Edge> differentEndsFirst(List<Edge> edges, Object vertex) {
        Set<Object> met = new HashSet<>();
        Map<Boolean, List<Edge>> firsts =
                edges.stream().collect(Collectors.partitioningBy(edge -> met.add(edge.other(vertex))));
        return Stream.concat(firsts.get(true).stream(), firsts.get(false).stream());
    }
}

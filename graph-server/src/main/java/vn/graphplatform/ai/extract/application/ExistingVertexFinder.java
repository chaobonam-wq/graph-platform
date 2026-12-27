package vn.graphplatform.ai.extract.application;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.ProposalMerger;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã. Không có bước này thì đọc
 * một bản tin về nhân viên sẽ đề xuất thêm một loạt nhân viên mới trùng tên với người cũ.
 */
@Component
class ExistingVertexFinder {
    /** Mã gồm một phần chữ giống nhau rồi tới số thứ tự: NG00001, NV-12. */
    private static final Pattern CODE = Pattern.compile("(\\D*)(\\d{1,15})");
    /** Xem chừng này đỉnh để biết loại đó đặt mã thế nào. */
    private static final int LOOK_AT = 20;
    /** Mã đoán ra đã có người dùng thì thử mã kế tiếp, nhiều nhất chừng này lần. */
    private static final int TRIES = 1_000;

    private final ExecutionService runner;
    private final VertexSearch vertices;

    ExistingVertexFinder(ExecutionService runner, VertexSearch vertices) {
        this.runner = runner;
        this.vertices = vertices;
    }

    /** Hỏi đồ thị một lần cho mọi cái tên vừa tìm thấy. */
    ProposalMerger.Known in(Graph graph, Schema schema, List<ExtractionResult> found) {
        Set<String> names = ProposalMerger.names(found);
        List<VertexLabel> labels = schema.vertexLabels().stream()
                .filter(label -> label.nameField().isPresent())
                .toList();
        if (names.isEmpty() || labels.isEmpty()) {
            return ProposalMerger.Known.NOTHING;
        }
        return runner.readNow(graph, "Tìm những đỉnh đã có", view -> {
            Map<String, Map<String, List<Vertex>>> called = new HashMap<>();
            Map<String, List<String>> free = new HashMap<>();
            for (VertexLabel label : labels) {
                called.put(label.name(), vertices.called(view, label, names));
                free.put(label.name(), free(view, label, names.size()));
            }
            return new ProposalMerger.Known(called, free);
        });
    }

    /** Những mã chưa ai dùng, đếm tiếp từ số đỉnh hiện có. Loại này không đặt mã theo số thứ tự thì không đoán. */
    private static List<String> free(LimitedGraphSession view, VertexLabel label, int wanted) {
        if (label.primaryKeys().size() != 1
                || label.property(label.primaryKeys().getFirst())
                        .filter(key -> key.dataType() == DataType.TEXT)
                        .isEmpty()) {
            return List.of();
        }
        List<Matcher> codes;
        try (Stream<Vertex> some = view.vertices(Search.label(label.name()))) {
            codes = some.limit(LOOK_AT)
                    .map(vertex -> CODE.matcher(String.valueOf(
                            vertex.properties().get(label.primaryKeys().getFirst()))))
                    .toList();
        }
        if (codes.isEmpty() || !codes.stream().allMatch(Matcher::matches)) {
            return List.of();
        }
        String letters = codes.getFirst().group(1);
        int digits = codes.getFirst().group(2).length();
        if (!codes.stream()
                .allMatch(
                        code -> code.group(1).equals(letters) && (code.group(2).length() == digits || digits == 1))) {
            return List.of();
        }
        return LongStream.iterate(view.countVertices(List.of(label.name())) + 1, number -> number + 1)
                .limit(TRIES)
                .mapToObj(number -> letters + ("%0" + digits + "d").formatted(number))
                .filter(code -> view.vertex(
                                Ids.primary(label, Map.of(label.primaryKeys().getFirst(), code)))
                        == null)
                .limit(wanted)
                .toList();
    }
}

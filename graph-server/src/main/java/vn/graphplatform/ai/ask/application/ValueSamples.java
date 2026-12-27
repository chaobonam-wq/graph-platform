package vn.graphplatform.ai.ask.application;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.shared.error.DomainException;

/**
 * Vài giá trị có thật của các thuộc tính chữ. Chỉ nhìn tên thuộc tính thì mô hình không biết "kỹ sư" nằm ở chức vụ hay
 * ở vai trò, và cũng không biết dữ liệu viết "đang chạy" hay "Đang thực hiện".
 */
@Component
public class ValueSamples {
    /** Schema có nhiều loại hơn thì thôi, vì lời dặn sẽ quá dài. */
    private static final int LABELS = 40;

    private static final int LOOK_AT = 200;
    /** Ít giá trị khác nhau thì là một danh mục, đáng kể ra hết. */
    private static final int CATEGORY = 12;

    private static final int EXAMPLES = 2;
    private static final int LONGEST = 40;

    private final ExecutionService runner;

    ValueSamples(ExecutionService runner) {
        this.runner = runner;
    }

    /** Tên loại, rồi tên thuộc tính. Đọc bằng quyền của người đang hỏi, nên không lộ thứ họ không được xem. */
    public Map<String, Map<String, List<String>>> of(Graph graph) {
        try {
            return runner.readNow(graph, "Xem vài giá trị mẫu cho AI", ValueSamples::read);
        } catch (DomainException e) {
            // Không có ví dụ thì mô hình viết kém chính xác hơn, nhưng vẫn viết được.
            return Map.of();
        }
    }

    private static Map<String, Map<String, List<String>>> read(LimitedGraphSession view) {
        List<? extends Label> vertices = view.schema().vertexLabels();
        List<? extends Label> edges = view.schema().edgeLabels();
        if (vertices.size() + edges.size() > LABELS) {
            return Map.of();
        }
        Map<String, Map<String, List<String>>> samples = new HashMap<>();
        for (Label label : vertices) {
            try (Stream<Vertex> found = view.vertices(Search.label(label.name()))) {
                samples.put(label.name(), values(label, found));
            }
        }
        for (Label label : edges) {
            try (Stream<Edge> found = view.edges(Search.label(label.name()))) {
                samples.put(label.name(), values(label, found));
            }
        }
        return samples;
    }

    private static Map<String, List<String>> values(Label label, Stream<? extends Element> elements) {
        Map<String, TreeSet<String>> seen = new LinkedHashMap<>();
        label.properties().stream()
                .filter(property -> property.dataType() == DataType.TEXT)
                .forEach(property -> seen.put(property.name(), new TreeSet<>()));
        if (seen.isEmpty()) {
            return Map.of();
        }
        elements.limit(LOOK_AT)
                .forEach(element -> seen.forEach((name, values) ->
                        addShortText(values, element.properties().get(name))));
        Map<String, List<String>> samples = new HashMap<>();
        seen.forEach((name, values) -> samples.put(
                name,
                values.stream()
                        .limit(values.size() <= CATEGORY ? CATEGORY : EXAMPLES)
                        .toList()));
        return samples;
    }

    /** Chỉ lấy chữ ngắn, viết trên một dòng. Đoạn văn dài thì không giúp mô hình biết giá trị trông thế nào. */
    private static void addShortText(TreeSet<String> values, Object value) {
        if (value instanceof String text
                && !text.isBlank()
                && text.length() <= LONGEST
                && text.lines().count() == 1) {
            values.add(text);
        }
    }
}

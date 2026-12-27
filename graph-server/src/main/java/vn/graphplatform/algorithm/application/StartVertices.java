package vn.graphplatform.algorithm.application;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Hiểu tên ở những ô chọn đỉnh. Thuật toán cần ID, nhưng người dùng hay gõ tên rồi chạy luôn mà không chọn trong danh
 * sách gợi ý. Chữ nào không phải là ID thì được coi là tên, miễn là chỉ có một đỉnh mang tên đó.
 */
@Component
class StartVertices {
    /**
     * Tham số chứa ID của đỉnh. Thuật toán trên toàn đồ thị viết thêm tên thuật toán ở trước, như {@code ppr.source}.
     */
    private static final Set<String> FIELDS =
            Set.of("source", "target", "vertex", "other", "sources", "targets", "ids", "vertex_list");

    private static final int LOOK_AT = 20;

    private final VertexSearch search;

    StartVertices(VertexSearch search) {
        this.search = search;
    }

    static boolean in(Map<String, Object> params) {
        return params.keySet().stream().anyMatch(StartVertices::isField);
    }

    /** Các tham số như cũ, chỉ đổi tên đỉnh thành ID. */
    Map<String, Object> resolve(LimitedGraphSession view, Map<String, Object> params) {
        Map<String, Object> resolved = new LinkedHashMap<>();
        params.forEach((name, value) -> resolved.put(name, resolve(view, isField(name), value)));
        return resolved;
    }

    private static boolean isField(String name) {
        return FIELDS.contains(name.substring(name.lastIndexOf('.') + 1));
    }

    @SuppressWarnings("unchecked")
    private Object resolve(LimitedGraphSession view, boolean vertex, Object value) {
        return switch (value) {
            case Map<?, ?> group -> resolve(view, (Map<String, Object>) group);
            case List<?> items ->
                items.stream().map(item -> resolve(view, vertex, item)).toList();
            case String text when vertex && !text.isBlank() -> id(view, text.strip());
            case null, default -> value;
        };
    }

    private Object id(LimitedGraphSession view, String text) {
        if (view.find(text).isPresent()) {
            return text;
        }
        List<Vertex> named = search.named(view, List.of(text), LOOK_AT).vertices().stream()
                .filter(vertex -> isCalled(view, vertex, text))
                .toList();
        if (named.size() > 1) {
            throw bad("Có %d đỉnh tên '%s'. Hãy gõ lại rồi chọn đúng đỉnh trong danh sách hiện ra", named.size(), text);
        }
        // Không có ai tên như vậy thì để nguyên, thuật toán sẽ báo thiếu đỉnh ở ô nào.
        return named.isEmpty() ? text : named.getFirst().id();
    }

    /** Tìm theo tên trả về cả những tên gần giống, còn ở đây phải đúng tên đó. */
    private static boolean isCalled(LimitedGraphSession view, Vertex vertex, String text) {
        VertexLabel label = view.schema().vertexLabel(vertex.label());
        return Stream.concat(label.displayFields().stream(), label.primaryKeys().stream())
                .map(vertex.properties()::get)
                .anyMatch(value -> value != null && value.toString().strip().equalsIgnoreCase(text));
    }
}

package vn.graphplatform.ai.answer.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.answer.domain.GraphText;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.traversal.ShortestPaths;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.VertexSearch;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/** Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng. */
@Component
public class GraphSearch {
    private static final int NAMES = 10;
    private static final int PAIRS = 5;
    private static final int LONGEST_PATH = 4;
    /**
     * Khi tìm đường nối, mỗi đỉnh chỉ đi tiếp ngần này cạnh mỗi chiều. Đủ nhỏ để cả lần tìm vẫn nằm trong số lần đọc
     * cho phép.
     */
    private static final int EDGES_PER_STEP = 30;
    /**
     * Tên riêng viết trong câu: "Nguyễn Văn An làm ở đâu?" có "Nguyễn Văn An". Giới hạn số chữ, vì lặp không giới hạn
     * thì tràn ngăn xếp.
     */
    private static final Pattern PROPER =
            Pattern.compile("\\p{Lu}[\\p{L}\\p{M}\\p{N}]*(?:\\s+\\p{Lu}[\\p{L}\\p{M}\\p{N}]*){0,9}");

    /**
     * Phần đồ thị tìm được.
     *
     * @param starts các đỉnh khớp với những tên đã đưa
     * @param names tên của chúng, như mô hình đọc thấy
     * @param picture hình cho giao diện
     * @param text như hình, viết thành chữ cho mô hình
     * @param brief như {@code text} nhưng chỉ các đỉnh tìm được mới có thuộc tính, còn đỉnh quanh chúng chỉ có tên
     * @param complete false nếu đồ thị quá lớn mà không có chỉ mục nên có thể còn sót
     */
    public record Part(
            List<Vertex> starts,
            List<String> names,
            Map<String, Object> picture,
            String text,
            String brief,
            boolean complete) {}

    private final ExecutionService runner;
    private final VertexSearch vertices;

    GraphSearch(ExecutionService runner, VertexSearch vertices) {
        this.runner = runner;
        this.vertices = vertices;
    }

    /** Phần đồ thị quanh những đỉnh có tên như vậy. Không tìm thấy đỉnh nào thì {@code starts} rỗng. */
    public Part around(Graph graph, Collection<String> names) {
        return around(graph, names, "");
    }

    /**
     * Như trên. Không có tên nào, hoặc tên nào cũng không thấy, thì dò các tên riêng viết trong câu hỏi: mô hình nhỏ
     * hay bỏ sót chúng.
     */
    Part around(Graph graph, Collection<String> names, String question) {
        return runner.readNow(graph, "Tìm quanh: " + (names.isEmpty() ? question : String.join(", ", names)), view -> {
            VertexSearch.Found found =
                    names.isEmpty() ? new VertexSearch.Found(List.of(), true) : vertices.named(view, names, NAMES);
            return grown(view, found.vertices().isEmpty() ? mentioned(view, question, found) : found);
        });
    }

    /**
     * Tên riêng nào viết trong câu cũng là tên của một đỉnh. Câu không có tên riêng nào thì không tính là biết: có thể
     * người hỏi viết thường.
     */
    boolean knows(Graph graph, String question) {
        // Chữ đầu câu nào cũng viết hoa, nên đứng một mình thì chưa phải là tên.
        Set<String> names =
                proper(question, match -> match.start() > 0 || match.group().contains(" "));
        return !names.isEmpty()
                && runner.readNow(graph, "Tìm tên: " + String.join(", ", names), view -> {
                    Set<String> known = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    vertices.named(view, names, NAMES)
                            .vertices()
                            .forEach(vertex -> called(view.schema(), vertex).forEach(known::add));
                    return known.containsAll(names);
                });
    }

    private static Set<String> proper(String question, Predicate<MatchResult> wanted) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        PROPER.matcher(question)
                .results()
                .filter(wanted)
                .map(MatchResult::group)
                .limit(NAMES)
                .forEach(names::add);
        return names;
    }

    /** Phần đồ thị quanh đúng một đỉnh. */
    public Part around(Graph graph, String label, Object id) {
        return runner.readNow(graph, "Tìm quanh: " + id, view -> {
            Vertex vertex = view.vertex(Ids.parse(view.schema().vertexLabel(label), id));
            if (vertex == null) {
                throw missing("Không có đỉnh '%s'", id);
            }
            return grown(view, new VertexSearch.Found(List.of(vertex), true));
        });
    }

    /** Chữ viết hoa chưa chắc là tên, nên chỉ nhận đỉnh mang đúng tên đó. */
    private VertexSearch.Found mentioned(LimitedGraphSession view, String question, VertexSearch.Found nothing) {
        Set<String> names = proper(question, _ -> true);
        if (names.isEmpty()) {
            return nothing;
        }
        VertexSearch.Found found = vertices.named(view, names, NAMES);
        return new VertexSearch.Found(
                found.vertices().stream()
                        .filter(vertex -> called(view.schema(), vertex).anyMatch(names::contains))
                        .toList(),
                found.complete());
    }

    private static Stream<String> called(Schema schema, Vertex vertex) {
        VertexLabel label = schema.vertexLabel(vertex.label());
        return Stream.concat(label.primaryKeys().stream(), label.displayFields().stream())
                .map(vertex.properties()::get)
                .filter(Objects::nonNull)
                .map(value -> String.valueOf(value).strip());
    }

    private static Part grown(LimitedGraphSession view, VertexSearch.Found found) {
        DrawableGraph drawableGraph = view.picture();
        found.vertices().forEach(drawableGraph::add);
        connect(view, found.vertices(), drawableGraph);
        return part(
                view,
                found,
                drawableGraph,
                new SurroundingsCollector(view, drawableGraph).collectAround(found.vertices()));
    }

    /** @param note điều mô hình cần biết thêm về phần đồ thị này */
    private static Part part(
            LimitedGraphSession view, VertexSearch.Found found, DrawableGraph drawableGraph, String note) {
        Map<String, Object> shown = drawableGraph.show();
        Map<?, ?> graph = (Map<?, ?>) shown.get("graph_view");
        GraphText text = GraphText.full(view.schema());
        int centres = found.vertices().size();
        // Hình giữ thứ tự thêm vào, nên các đỉnh tìm được nằm trước.
        List<String> names = ((Collection<?>) graph.get("vertices"))
                .stream()
                        .limit(centres)
                        .map(vertex -> text.name((Map<?, ?>) vertex))
                        .toList();
        return new Part(
                found.vertices(),
                names,
                shown,
                text.graph(graph, centres) + note,
                GraphText.brief(view.schema()).graph(graph, centres) + note,
                found.complete());
    }

    /** Câu hỏi nhắc tới nhiều đỉnh thì đường nối giữa chúng là phần đáng giá nhất, nên lấy trước. */
    private static void connect(LimitedGraphSession view, List<Vertex> starts, DrawableGraph drawableGraph) {
        int pairs = 0;
        for (int i = 0; i < starts.size(); i++) {
            for (int j = i + 1; j < starts.size() && pairs < PAIRS; j++, pairs++) {
                ShortestPaths.find(
                        (vertex, _) -> Stream.concat(
                                view.edges(vertex, Direction.OUT, List.of()).limit(EDGES_PER_STEP),
                                view.edges(vertex, Direction.IN, List.of()).limit(EDGES_PER_STEP)),
                        starts.get(i).id(),
                        starts.get(j).id(),
                        LONGEST_PATH,
                        false,
                        path -> {
                            path.forEach(drawableGraph::add);
                            return true;
                        });
            }
        }
    }
}

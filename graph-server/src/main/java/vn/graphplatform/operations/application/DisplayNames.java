package vn.graphplatform.operations.application;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.text.Names;

/**
 * Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó. Nhật ký chỉ lưu tên
 * kỹ thuật, vì tên hiển thị đổi được.
 */
@Component
public class DisplayNames {
    private final GraphCatalog graphs;

    DisplayNames(GraphCatalog graphs) {
        this.graphs = graphs;
    }

    /** Tên hiển thị vào lúc này, tra một lần rồi dùng cho cả danh sách. */
    public static final class Known {
        private final Map<String, String> spaces;
        private final Map<String, String> graphs;

        private Known(Map<String, String> spaces, Map<String, String> graphs) {
            this.spaces = spaces;
            this.graphs = graphs;
        }

        /** Ví dụ "Mặc định / Tập đoàn mẫu". Thứ đã xóa thì chỉ còn tên kỹ thuật. */
        public String of(String space, String graph) {
            if (space == null) {
                return "";
            }
            return space(space) + (graph == null ? "" : " / " + graphs.getOrDefault(space + "/" + graph, graph));
        }

        public String space(String name) {
            return spaces.getOrDefault(name, name);
        }
    }

    public Known known() {
        return new Known(
                graphs.spaceNames(),
                graphs.all().stream()
                        .collect(Collectors.toMap(graph -> graph.space() + "/" + graph.name(), Graph::nickname)));
    }

    /** Tên kỹ thuật của những không gian khớp với chữ này. */
    public List<String> spaces(String text) {
        return matching(List.copyOf(graphs.spaceNames().entrySet()), text, Map.Entry::getKey, Map.Entry::getValue);
    }

    /** Tên kỹ thuật của những đồ thị khớp với chữ này. */
    public List<String> graphs(String text) {
        return matching(graphs.all(), text, Graph::name, Graph::nickname);
    }

    /** Luôn kèm chính chữ người dùng gõ, vì thứ họ tìm có thể đã bị xóa nên không còn trong danh sách. */
    private static <T> List<String> matching(
            List<T> all, String text, Function<T, String> name, Function<T, String> shown) {
        String wanted = text.strip();
        if (wanted.isEmpty()) {
            return List.of("");
        }
        return Stream.concat(
                        Stream.of(wanted),
                        Names.search(all, wanted, one -> name.apply(one) + " " + shown.apply(one)).stream()
                                .map(name))
                .distinct()
                .toList();
    }
}

package vn.graphplatform.auth.model;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.relational.core.mapping.Table;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.model.Access.Action;

/**
 * Quyền trên một đồ thị. Có dòng này là được đọc.
 *
 * @param graph tên đồ thị; {@link #EVERY} là mọi đồ thị của không gian, {@code abc*} là mọi đồ thị có tên bắt đầu bằng
 *     abc
 * @param vertexLabels những loại đỉnh được đụng tới, dạng danh sách JSON; null là mọi loại
 * @param hiddenProperties những thuộc tính không được xem dù được xem đỉnh hoặc cạnh có nó, dạng danh sách JSON; null
 *     là không giấu gì
 */
@Table("role_grant")
public record Grant(
        String graph,
        boolean canWrite,
        boolean canDelete,
        boolean canExecute,
        String vertexLabels,
        String edgeLabels,
        String hiddenProperties) {
    public static final String EVERY = "*";
    private static final int MOST_LABELS = 500;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Set<String>> NAMES = new TypeReference<>() {};

    /** Cách API nhận và trả một dòng quyền. */
    public record Form(
            String graph,
            boolean write,
            boolean delete,
            boolean execute,
            List<String> vertexLabels,
            List<String> edgeLabels,
            List<String> hiddenProperties) {
        public Grant grant() {
            check(graph != null && !graph.isBlank(), "Chưa chọn đồ thị");
            boolean hides = hiddenProperties != null && !hiddenProperties.isEmpty();
            return new Grant(
                    graph,
                    write,
                    delete,
                    execute,
                    json(vertexLabels),
                    json(edgeLabels),
                    hides ? json(hiddenProperties) : null);
        }
    }

    public Form form() {
        return new Form(
                graph, canWrite, canDelete, canExecute, list(vertexLabels), list(edgeLabels), list(hiddenProperties));
    }

    /** @param vertexLabels null là mọi loại */
    public static Grant of(
            String graph,
            boolean write,
            boolean delete,
            boolean execute,
            Set<String> vertexLabels,
            Set<String> edgeLabels) {
        return new Grant(graph, write, delete, execute, json(vertexLabels), json(edgeLabels), null);
    }

    /** Tên kết thúc bằng dấu sao là mọi đồ thị có tên bắt đầu như vậy. */
    public boolean covers(String name) {
        return graph.endsWith(EVERY) ? name.startsWith(graph.substring(0, graph.length() - 1)) : graph.equals(name);
    }

    public Access.Part part() {
        Set<Action> actions = EnumSet.of(Action.READ);
        if (canWrite) {
            actions.add(Action.WRITE);
        }
        if (canDelete) {
            actions.add(Action.DELETE);
        }
        return new Access.Part(
                actions,
                names(vertexLabels),
                names(edgeLabels),
                hiddenProperties == null ? Set.of() : names(hiddenProperties));
    }

    private static Set<String> names(String json) {
        return json == null ? null : JSON.readValue(json, NAMES);
    }

    private static List<String> list(String json) {
        return json == null ? null : names(json).stream().sorted().toList();
    }

    private static String json(Collection<String> names) {
        if (names == null) {
            return null;
        }
        check(names.size() <= MOST_LABELS, "Mỗi dòng quyền chọn tối đa %d loại hoặc thuộc tính", MOST_LABELS);
        return JSON.writeValueAsString(new TreeSet<>(names));
    }
}

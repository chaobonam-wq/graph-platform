package vn.graphplatform.auth.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có. */
public final class Access {
    /** Ba việc phân quyền được trên đỉnh và cạnh. */
    public enum Action {
        READ,
        WRITE,
        DELETE
    }

    /**
     * Được làm những việc này trên những loại này. Null là mọi loại.
     *
     * @param hidden những thuộc tính không được xem dù được xem đỉnh hoặc cạnh có nó
     */
    public record Part(Set<Action> actions, Set<String> vertexLabels, Set<String> edgeLabels, Set<String> hidden) {
        /** Quyền đã tính xong thì không ai được sửa nữa. */
        public Part {
            actions = Collections.unmodifiableSet(EnumSet.copyOf(actions));
            vertexLabels = vertexLabels == null ? null : Set.copyOf(vertexLabels);
            edgeLabels = edgeLabels == null ? null : Set.copyOf(edgeLabels);
            hidden = Set.copyOf(hidden);
        }

        boolean vertex(String label) {
            return vertexLabels == null || vertexLabels.contains(label);
        }

        boolean edge(String label) {
            return edgeLabels == null || edgeLabels.contains(label);
        }

        /** Được làm việc này trên mọi loại đỉnh, hoặc mọi loại cạnh, mà không bị giấu gì. */
        private boolean whole(Action action, Set<String> labels) {
            return actions.contains(action) && labels == null && hidden.isEmpty();
        }
    }

    public static final Access ALL =
            new Access(List.of(new Part(EnumSet.allOf(Action.class), null, null, Set.of())), true);
    public static final Access NONE = new Access(List.of(), false);

    private final List<Part> parts;
    private final boolean execute;

    Access(List<Part> parts, boolean execute) {
        this.parts = List.copyOf(parts);
        this.execute = execute;
    }

    /** Có được nhìn thấy đồ thị này không, dù chỉ một phần. */
    public boolean any() {
        return !parts.isEmpty();
    }

    /** Có được chạy câu truy vấn và thuật toán không. Khi chạy thì chỉ thấy và chỉ sửa được những gì mình có quyền. */
    public boolean execute() {
        return execute;
    }

    /** Có được làm việc này với ít nhất một loại không. */
    public boolean some(Action action) {
        return parts.stream().anyMatch(part -> part.actions.contains(action));
    }

    /**
     * Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.
     */
    public boolean whole(Action action) {
        return parts.stream().anyMatch(part -> part.whole(action, part.vertexLabels))
                && parts.stream().anyMatch(part -> part.whole(action, part.edgeLabels));
    }

    /** Được đổi cả schema: người ghi và xóa được mọi thứ. */
    public boolean keeps() {
        return whole(Action.WRITE) && whole(Action.DELETE);
    }

    /** Những thuộc tính của loại đỉnh này mà người này không được xem. Chỉ cần một dòng quyền cho xem là được xem. */
    public Set<String> hiddenOfVertex(String label) {
        return hidden(parts.stream().filter(part -> part.vertex(label)));
    }

    /** @param parent loại cha, null nếu không có */
    public Set<String> hiddenOfEdge(String label, String parent) {
        return hidden(parts.stream().filter(part -> part.edge(label) || parent != null && part.edge(parent)));
    }

    private static Set<String> hidden(Stream<Part> seen) {
        return seen.map(Part::hidden)
                .reduce((first, second) ->
                        first.stream().filter(second::contains).collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    public boolean vertex(Action action, String label) {
        return parts.stream().anyMatch(part -> part.actions.contains(action) && part.vertex(label));
    }

    /** @param parent loại cha, null nếu không có. Quyền trên loại cha là quyền trên mọi loại con */
    public boolean edge(Action action, String label, String parent) {
        return parts.stream()
                .anyMatch(part ->
                        part.actions.contains(action) && (part.edge(label) || parent != null && part.edge(parent)));
    }
}

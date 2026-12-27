package vn.graphplatform.execution.traversal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.model.Edge;

/**
 * Tìm những đường ít cạnh nhất giữa hai đỉnh. Loang từng lớp từ cả hai đầu tới khi gặp nhau (Bidirectional BFS), lần
 * nào cũng loang bên đang có ít đỉnh hơn, nên phải đọc ít hơn nhiều so với loang từ một đầu.
 */
public final class ShortestPaths {
    /** Những cạnh đi tiếp được từ một đỉnh. {@code forward} là false khi đang lần ngược từ đích về. */
    @FunctionalInterface
    public interface Steps {
        Stream<Edge> from(Object vertex, boolean forward);
    }

    /** Qua cạnh này thì tới đỉnh kia. */
    private record Hop(Edge edge, Object vertex) {}

    private ShortestPaths() {}

    /**
     * Đưa cho {@code found} từng đường, mỗi đường là các cạnh theo thứ tự đi từ {@code source}. Trả về false nếu bên
     * nhận bảo dừng.
     *
     * @param most số cạnh nhiều nhất của một đường
     * @param all lấy mọi đường ngắn nhất, hay chỉ một
     */
    public static boolean find(
            Steps steps, Object source, Object target, long most, boolean all, Predicate<List<Edge>> found) {
        if (source.equals(target)) {
            return found.test(List.of());
        }
        Side start = new Side(source, true);
        Side end = new Side(target, false);
        Set<Object> meeting = new LinkedHashSet<>();
        for (long length = 1; meeting.isEmpty(); length++) {
            if (length > most || start.front.isEmpty() || end.front.isEmpty()) {
                return true;
            }
            Side near = start.front.size() <= end.front.size() ? start : end;
            Side far = near == start ? end : start;
            near.grow(steps, all);
            near.front.stream()
                    .filter(far.back::containsKey)
                    .limit(all ? Long.MAX_VALUE : 1)
                    .forEach(meeting::add);
        }
        // Từ chỗ gặp nhau, lần ngược về đầu để biết từ mỗi đỉnh phải đi cạnh nào thì tới đích.
        Map<Object, List<Hop>> next = new HashMap<>();
        Set<Object> layer = meeting;
        for (int i = 0; i < start.depth; i++) {
            Set<Object> before = new LinkedHashSet<>();
            for (Object vertex : layer) {
                for (Hop hop : start.back.get(vertex)) {
                    next.computeIfAbsent(hop.vertex, any -> new ArrayList<>(1)).add(new Hop(hop.edge, vertex));
                    before.add(hop.vertex);
                }
            }
            layer = before;
        }
        return walk(
                source, target, vertex -> next.containsKey(vertex) ? next.get(vertex) : end.back.get(vertex), found);
    }

    /**
     * Như trên, nhưng chỉ nhận những đường đạt {@code good}. Không đường ngắn nhất nào đạt thì xét tới những đường dài
     * hơn một cạnh, rồi hai cạnh… Cách này phải thử từng đường nên tốn hơn nhiều; điều kiện nào xét được trên từng cạnh
     * thì nên đưa vào {@code steps}.
     */
    public static boolean find(
            Steps steps,
            Object source,
            Object target,
            long most,
            boolean all,
            Predicate<List<Edge>> good,
            Predicate<List<Edge>> found) {
        Picky picky = new Picky(steps, target, all, good, found);
        find(steps, source, target, most, true, picky::take);
        while (!picky.done && picky.longer && picky.length < most) {
            picky.tryLonger(source);
        }
        return !picky.stopped;
    }

    /** Thử lần lượt từng đường, ngắn trước dài sau. */
    private static final class Picky {
        private final Steps steps;
        private final Object target;
        private final boolean all;
        private final Predicate<List<Edge>> good;
        private final Predicate<List<Edge>> found;
        /** Đang xét những đường có bấy nhiêu cạnh. */
        private int length;
        /** Còn có thể có đường dài hơn. */
        private boolean longer;

        private boolean done;
        private boolean stopped;

        Picky(Steps steps, Object target, boolean all, Predicate<List<Edge>> good, Predicate<List<Edge>> found) {
            this.steps = steps;
            this.target = target;
            this.all = all;
            this.good = good;
            this.found = found;
        }

        /** Trả về false nếu không cần xét thêm đường nào nữa. */
        private boolean take(List<Edge> path) {
            length = path.size();
            longer = true;
            if (!good.test(path)) {
                return true;
            }
            done = true;
            stopped = !found.test(path);
            return all && !stopped;
        }

        /** Đi thử mọi đường dài hơn một cạnh, không đi lại cạnh nào. */
        private void tryLonger(Object source) {
            length++;
            longer = false;
            List<Edge> path = new ArrayList<>();
            Set<Object> walked = new HashSet<>();
            Deque<Object> stops = new ArrayDeque<>(List.of(source));
            Deque<Iterator<Edge>> choices = new ArrayDeque<>(List.of(edges(source)));
            while (!choices.isEmpty()) {
                if (!choices.peek().hasNext()) {
                    choices.pop();
                    stops.pop();
                    if (!path.isEmpty()) {
                        walked.remove(path.removeLast().id());
                    }
                    continue;
                }
                Edge edge = choices.peek().next();
                if (walked.contains(edge.id())) {
                    continue;
                }
                Object other = edge.other(stops.peek());
                path.add(edge);
                if (path.size() < length) {
                    walked.add(edge.id());
                    stops.push(other);
                    choices.push(edges(other));
                    continue;
                }
                longer = true;
                if (other.equals(target) && !take(List.copyOf(path))) {
                    return;
                }
                path.removeLast();
            }
        }

        private Iterator<Edge> edges(Object vertex) {
            try (Stream<Edge> edges = steps.from(vertex, true)) {
                return edges.toList().iterator();
            }
        }
    }

    @FunctionalInterface
    private interface Next {
        List<Hop> from(Object vertex);
    }

    /** Nhánh nào cũng dẫn tới đích, vì chỉ còn lại những cạnh nằm trên một đường ngắn nhất. */
    private static boolean walk(Object source, Object target, Next next, Predicate<List<Edge>> found) {
        List<Edge> path = new ArrayList<>();
        Deque<Iterator<Hop>> choices = new ArrayDeque<>();
        choices.push(next.from(source).iterator());
        while (!choices.isEmpty()) {
            if (!choices.peek().hasNext()) {
                choices.pop();
                if (!path.isEmpty()) {
                    path.removeLast();
                }
                continue;
            }
            Hop hop = choices.peek().next();
            path.add(hop.edge);
            if (!hop.vertex.equals(target)) {
                choices.push(next.from(hop.vertex).iterator());
                continue;
            }
            if (!found.test(List.copyOf(path))) {
                return false;
            }
            path.removeLast();
        }
        return true;
    }

    /** Phần đã loang được từ một đầu. */
    private static final class Side {
        private final boolean forward;
        /** Từ mỗi đỉnh đã tới, đi cạnh nào thì về gần đầu này hơn một bước. */
        private final Map<Object, List<Hop>> back = new HashMap<>();

        private Set<Object> front;
        private int depth;

        Side(Object vertex, boolean forward) {
            this.forward = forward;
            back.put(vertex, List.of());
            front = Set.of(vertex);
        }

        void grow(Steps steps, boolean all) {
            Map<Object, List<Hop>> layer = new LinkedHashMap<>();
            for (Object vertex : front) {
                try (Stream<Edge> edges = steps.from(vertex, forward)) {
                    edges.forEach(edge -> {
                        Object other = edge.source().equals(vertex) ? edge.target() : edge.source();
                        if (back.containsKey(other)) {
                            return;
                        }
                        List<Hop> hops = layer.computeIfAbsent(other, any -> new ArrayList<>(1));
                        if (all || hops.isEmpty()) {
                            hops.add(new Hop(edge, vertex));
                        }
                    });
                }
            }
            back.putAll(layer);
            front = layer.keySet();
            depth++;
        }
    }
}

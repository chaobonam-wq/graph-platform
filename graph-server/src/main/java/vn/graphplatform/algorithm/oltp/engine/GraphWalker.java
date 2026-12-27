package vn.graphplatform.algorithm.oltp.engine;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import vn.graphplatform.algorithm.oltp.engine.TraversalStep.Filter;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Values;

/** Đi từng bước trong đồ thị. Nhớ lại những đỉnh đã xem, vì nhiều thuật toán quay lại cùng một đỉnh nhiều lần. */
public final class GraphWalker {
    private record Place(Object vertex, TraversalStep step, boolean forward) {}

    /** @param whole false nếu đỉnh này còn cạnh khác nhưng đã bị bỏ qua vì vượt {@code maxDegree} */
    public record Near(List<Edge> edges, boolean whole) {}

    private final LimitedGraphSession graph;
    private final long capacity;
    private final Map<Place, Near> seen = new HashMap<>();
    private final Map<Place, List<Edge>> single = new HashMap<>();
    private final Map<Object, Vertex> vertices = new HashMap<>();
    /** Số cạnh đã xem, cộng với số lần đi tiếp từ một đỉnh. Số đỉnh đã gặp không thể nhiều hơn số này. */
    private long most;
    /** Những đỉnh đã gặp. Chỉ bắt đầu nhớ khi có thể đã vượt {@code capacity}. */
    private Set<Object> met;

    /** @param capacity được gặp tối đa chừng này đỉnh khác nhau */
    GraphWalker(LimitedGraphSession graph, long capacity) {
        this.graph = graph;
        this.capacity = capacity;
    }

    /** Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ. */
    public void step() {
        graph.budget().step();
    }

    /** Số kết quả tối đa được trả về. */
    public int results() {
        return graph.results();
    }

    public Vertex vertex(Object id) {
        return vertices.computeIfAbsent(id, graph::vertex);
    }

    /** Các cạnh đi tiếp được từ đỉnh này. */
    public List<Edge> edges(Object vertex, TraversalStep traversalStep) {
        return near(vertex, traversalStep, true).edges;
    }

    /** Như {@link #edges}, nhưng có nhiều cạnh cùng dẫn tới một đỉnh thì chỉ lấy cạnh đầu tiên. */
    public List<Edge> oneEach(Object vertex, TraversalStep traversalStep) {
        return single.computeIfAbsent(new Place(vertex, traversalStep, true), place -> {
            List<Edge> edges = edges(vertex, traversalStep);
            Set<Object> others = new HashSet<>();
            List<Edge> found = edges.stream()
                    .filter(edge -> others.add(edge.other(vertex)))
                    .toList();
            return found.size() == edges.size() ? edges : found;
        });
    }

    /**
     * Như {@link #edges}, và cho biết có thiếu cạnh nào không.
     *
     * @param forward false là hỏi ngược lại: từ những đỉnh nào, theo cạnh nào thì đi một bước tới được đỉnh này
     */
    public Near near(Object vertex, TraversalStep traversalStep, boolean forward) {
        Place place = new Place(vertex, traversalStep, forward);
        Near known = seen.get(place);
        if (known == null) {
            known = forward ? ahead(vertex, traversalStep) : behind(vertex, traversalStep);
            seen.put(place, known);
            count(place, known);
        }
        return known;
    }

    private void count(Place place, Near near) {
        most += near.edges.size() + 1;
        if (most <= capacity) {
            return;
        }
        if (met == null) {
            met = new HashSet<>();
            seen.forEach(this::meet);
        } else {
            meet(place, near);
        }
        if (met.size() > capacity) {
            throw bad("Đã gặp hơn %d đỉnh, là giới hạn capacity. Hãy giảm số bước hoặc tăng giới hạn này", capacity);
        }
    }

    private void meet(Place place, Near near) {
        met.add(place.vertex);
        near.edges.forEach(edge -> met.add(edge.other(place.vertex)));
    }

    /** Những đỉnh khác nằm cách đỉnh này đúng một bước. */
    public Set<Object> neighbors(Object vertex, TraversalStep traversalStep, boolean forward) {
        Set<Object> neighbors = new LinkedHashSet<>();
        near(vertex, traversalStep, forward).edges.forEach(edge -> neighbors.add(edge.other(vertex)));
        neighbors.remove(vertex);
        return neighbors;
    }

    private Near ahead(Object vertex, TraversalStep traversalStep) {
        List<Edge> edges = read(
                vertex,
                traversalStep.edges,
                traversalStep.vertices,
                traversalStep.direction,
                Math.max(traversalStep.maxDegree, traversalStep.skipDegree));
        if (traversalStep.skipDegree > 0 && edges.size() >= traversalStep.skipDegree) {
            return new Near(List.of(), true);
        }
        boolean whole = edges.size() < traversalStep.maxDegree;
        if (edges.size() > traversalStep.maxDegree) {
            edges = edges.subList(0, (int) traversalStep.maxDegree);
        }
        return new Near(
                edges.size() > traversalStep.sample ? sample(vertex, edges, (int) traversalStep.sample) : edges, whole);
    }

    private Near behind(Object vertex, TraversalStep traversalStep) {
        // Điều kiện về đỉnh là của nơi bước tới, tức là chính đỉnh này. Nơi xuất phát thì đỉnh nào cũng được.
        if (!traversalStep.vertices.isEmpty() && !matches(vertex(vertex), traversalStep.vertices)) {
            return new Near(List.of(), true);
        }
        List<Edge> edges = read(
                vertex,
                traversalStep.edges,
                List.of(),
                TraversalStep.opposite(traversalStep.direction),
                traversalStep.maxDegree);
        boolean whole = edges.size() < traversalStep.maxDegree;
        if (traversalStep.skipDegree > 0) {
            edges = edges.stream()
                    .filter(edge -> !edges(edge.other(vertex), traversalStep).isEmpty())
                    .toList();
        }
        return new Near(edges, whole);
    }

    /** @param others điều kiện của đỉnh ở đầu bên kia, rỗng là đỉnh nào cũng được */
    private List<Edge> read(Object vertex, List<Filter> wanted, List<Filter> others, Direction direction, long most) {
        boolean everyLabel = wanted.stream().anyMatch(filter -> filter.labels().isEmpty());
        List<String> labels = everyLabel
                ? List.of()
                : wanted.stream()
                        .map(Filter::labels)
                        .flatMap(Collection::stream)
                        .distinct()
                        .toList();
        List<Edge> found = new ArrayList<>();
        Set<EdgeId> loops = new HashSet<>();
        try (Stream<Edge> edges = graph.edges(vertex, direction, labels)) {
            Iterator<Edge> rest = edges.iterator();
            while (found.size() < most && rest.hasNext()) {
                Edge edge = rest.next();
                // Cạnh nối đỉnh với chính nó gặp hai lần khi đi cả hai chiều.
                boolean again = edge.source().equals(edge.target()) && !loops.add(edge.id());
                if (!again
                        && matches(edge, wanted)
                        && (others.isEmpty() || matches(vertex(edge.other(vertex)), others))) {
                    found.add(edge);
                }
            }
        }
        return found;
    }

    private boolean matches(Element element, List<Filter> filters) {
        return filters.stream()
                .anyMatch(filter -> (filter.labels().isEmpty()
                                || filter.labels().contains(element.label()))
                        && filter.conditions().stream().allMatch(condition -> graph.matches(element, condition)));
    }

    /** Chọn ngẫu nhiên, nhưng lần nào chạy cũng chọn như nhau để cùng dữ liệu thì cùng kết quả. */
    private static List<Edge> sample(Object vertex, List<Edge> edges, int size) {
        SplittableRandom random =
                new SplittableRandom(Values.show(vertex).toString().hashCode());
        List<Edge> chosen = new ArrayList<>(size);
        for (int i = 0; chosen.size() < size; i++) {
            if (random.nextInt(edges.size() - i) < size - chosen.size()) {
                chosen.add(edges.get(i));
            }
        }
        return chosen;
    }
}

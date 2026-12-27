package vn.graphplatform.algorithm.oltp.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.model.Edge;

/**
 * Tìm mọi đường từ một đỉnh, đi qua lần lượt từng chặng, đường ít cạnh ra trước. Mỗi vòng chỉ tìm những đường có đúng
 * một số cạnh rồi mới tăng lên (Iterative Deepening), nên không phải giữ các đường dở dang trong bộ nhớ.
 *
 * <p>Một đường là một dãy đỉnh. Có nhiều cạnh cùng nối hai đỉnh liền nhau thì vẫn là một đường, và một trong các cạnh
 * đó làm đại diện. Muốn mỗi cạnh là một đường riêng thì gọi {@link #eachEdge}.
 */
public final class PathSearch {
    /** Một chặng: đi {@code step} từ 1 đến {@code most} lần. */
    public record Leg(TraversalStep step, int most) {}

    /** Đường đi có được quay lại chỗ đã qua không. */
    public enum Rule {
        /** Không đỉnh nào lặp lại. */
        SIMPLE,
        /** Đỉnh và cạnh đều lặp lại được. */
        LOOSE
    }

    /** Đang ở chặng nào và đã đi được mấy lần của chặng đó. */
    private record State(int leg, int times) {}

    /**
     * Sang một đỉnh kề.
     *
     * @param states tới đó thì có thể đang ở những trạng thái nào
     * @param edges với từng trạng thái, một cạnh đưa tới trạng thái đó
     */
    private record Move(Object vertex, List<State> states, List<Edge> edges) {}

    private record Place(Object vertex, int leg) {}

    private static final List<State> BEGIN = List.of(new State(-1, 1));

    private final GraphWalker graphWalker;
    private final Object start;
    private final Set<Object> ends;
    private final List<Leg> legs;
    private final Rule rule;
    private boolean eachEdge;

    /**
     * Từ mỗi nơi còn ít nhất mấy bước nữa thì tới đích. Chỉ tính cho những nơi cách đích không quá {@code measured}
     * bước.
     */
    private final Map<Place, Integer> toEnd = new HashMap<>();

    private int measured;

    private final List<Move> path = new ArrayList<>();
    private final Set<Object> used = new HashSet<>();
    /** Vòng này có nhánh nào phải dừng chỉ vì hết số cạnh không. Không có thì đi dài hơn cũng không thấy gì thêm. */
    private boolean cut;

    /** @param ends những đỉnh được phép dừng lại, null là đỉnh nào cũng được */
    public PathSearch(GraphWalker graphWalker, Object start, Set<Object> ends, List<Leg> legs, Rule rule) {
        this.graphWalker = graphWalker;
        this.start = start;
        this.ends = ends;
        this.legs = legs;
        this.rule = rule;
        used.add(start);
    }

    /** Hai đường qua cùng các đỉnh nhưng khác cạnh thì tính là hai đường. */
    public PathSearch eachEdge() {
        eachEdge = true;
        return this;
    }

    /**
     * Đưa từng đường cho {@code found}, dừng khi nó trả về false.
     *
     * @param longest số cạnh nhiều nhất của một đường
     * @param nearest chỉ lấy những đường ít cạnh nhất
     */
    public boolean find(int longest, boolean nearest, Predicate<TraversedPath> found) {
        int most = (int) Math.min(longest, legs.stream().mapToLong(Leg::most).sum());
        measure(most);
        boolean[] any = {false};
        cut = true;
        for (int length = legs.size(); length <= most && cut && !(nearest && any[0]); length++) {
            cut = false;
            boolean more = walk(start, BEGIN, length, traversedPath -> {
                any[0] = true;
                return found.test(traversedPath);
            });
            if (!more) {
                return false;
            }
        }
        return true;
    }

    /**
     * Loang ngược từ đích, tới nửa quãng đường. Nửa đầu cứ đi, nửa sau thì biết ngay nhánh nào không thể tới đích để
     * bỏ; nhờ vậy số chỗ phải xem ít hơn nhiều so với chỉ đi từ một đầu.
     */
    private void measure(int most) {
        if (ends == null) {
            return;
        }
        measured = Math.ceilDiv(most, 2);
        List<Place> layer =
                ends.stream().map(end -> new Place(end, legs.size() - 1)).toList();
        layer.forEach(place -> toEnd.put(place, 0));
        for (int steps = 1; steps <= measured; steps++) {
            if (layer.isEmpty()) {
                // Đã loang hết. Nơi nào chưa gặp thì không bao giờ tới được đích.
                measured = Integer.MAX_VALUE;
                return;
            }
            List<Place> next = new ArrayList<>();
            for (Place place : layer) {
                Leg leg = legs.get(place.leg);
                GraphWalker.Near near = graphWalker.near(place.vertex, leg.step, false);
                if (!near.whole()) {
                    // Không thấy hết cạnh tới đỉnh này, nên từ đây trở đi không dám nói nhánh nào là vô ích.
                    measured = steps - 1;
                    return;
                }
                for (Edge edge : near.edges()) {
                    Object before = edge.other(place.vertex);
                    if (leg.most > 1) {
                        reach(new Place(before, place.leg), steps, next);
                    }
                    if (place.leg > 0) {
                        reach(new Place(before, place.leg - 1), steps, next);
                    }
                }
            }
            layer = next;
        }
    }

    private void reach(Place place, int steps, List<Place> next) {
        if (toEnd.putIfAbsent(place, steps) == null) {
            next.add(place);
        }
    }

    private boolean walk(Object vertex, List<State> states, int left, Predicate<TraversedPath> found) {
        for (Move move : moves(vertex, states)) {
            graphWalker.step();
            if (!promising(move.vertex, move.states, left - 1)) {
                continue;
            }
            if (rule == Rule.SIMPLE && !used.add(move.vertex)) {
                continue;
            }
            path.add(move);
            cut |= left == 1;
            boolean more = left == 1 ? found.test(trail()) : walk(move.vertex, move.states, left - 1, found);
            path.removeLast();
            if (rule == Rule.SIMPLE) {
                used.remove(move.vertex);
            }
            if (!more) {
                return false;
            }
        }
        return true;
    }

    /** Từ đây có thể tới đích sau đúng chừng này bước nữa không. Trả về true cả khi chưa biết. */
    private boolean promising(Object vertex, List<State> states, int left) {
        if (left == 0 && states.stream().noneMatch(this::last)) {
            cut = true;
            return false;
        }
        if (ends == null || left > measured) {
            return true;
        }
        for (State state : states) {
            Integer steps = toEnd.get(new Place(vertex, state.leg));
            if (steps != null && steps <= left) {
                return true;
            }
            cut |= steps != null || measured < Integer.MAX_VALUE;
        }
        return false;
    }

    private boolean last(State state) {
        return state.leg == legs.size() - 1;
    }

    private Collection<Move> moves(Object vertex, List<State> states) {
        List<State> next = states.stream().flatMap(this::next).distinct().toList();
        if (next.size() == 1) {
            return edges(vertex, next.getFirst()).stream()
                    .map(edge -> new Move(edge.other(vertex), next, List.of(edge)))
                    .toList();
        }
        // Đi một bước có thể hợp với cả chặng này lẫn chặng sau. Gộp lại để mỗi đường chỉ ra một lần.
        Map<Object, Move> moves = new LinkedHashMap<>();
        for (State state : next) {
            for (Edge edge : edges(vertex, state)) {
                Move move = moves.computeIfAbsent(
                        eachEdge ? edge.id() : edge.other(vertex),
                        any -> new Move(edge.other(vertex), new ArrayList<>(1), new ArrayList<>(1)));
                move.states.add(state);
                move.edges.add(edge);
            }
        }
        return moves.values();
    }

    private List<Edge> edges(Object vertex, State next) {
        TraversalStep traversalStep = legs.get(next.leg).step;
        return eachEdge ? graphWalker.edges(vertex, traversalStep) : graphWalker.oneEach(vertex, traversalStep);
    }

    private Stream<State> next(State state) {
        Stream<State> again = state.leg >= 0 && state.times < legs.get(state.leg).most
                ? Stream.of(new State(state.leg, state.times + 1))
                : Stream.empty();
        Stream<State> onward = state.leg + 1 < legs.size() ? Stream.of(new State(state.leg + 1, 1)) : Stream.empty();
        return Stream.concat(again, onward);
    }

    /**
     * Đường vừa đi xong. Nếu có bước hợp với nhiều chặng thì lần ngược từ cuối lên, để mỗi bước lấy đúng cạnh của chặng
     * nó thuộc về.
     */
    private TraversedPath trail() {
        if (path.stream().allMatch(move -> move.states.size() == 1)) {
            return new TraversedPath(
                    start, path.stream().map(move -> move.edges.getFirst()).toList());
        }
        List<Edge> edges = new ArrayList<>(path.size());
        State at = path.getLast().states.stream().filter(this::last).findFirst().orElseThrow();
        for (int i = path.size() - 1; i >= 0; i--) {
            Move move = path.get(i);
            edges.add(move.edges.get(move.states.indexOf(at)));
            State after = at;
            at = (i == 0 ? BEGIN : path.get(i - 1).states)
                    .stream()
                            .filter(state -> next(state).anyMatch(after::equals))
                            .findFirst()
                            .orElseThrow();
        }
        return new TraversedPath(start, edges.reversed());
    }

    /** Một chặng duy nhất: đi {@code step} tối đa {@code most} lần. */
    public static List<Leg> repeat(TraversalStep traversalStep, int most) {
        return List.of(new Leg(traversalStep, most));
    }

    public static Set<Object> only(Object vertex) {
        return Set.of(vertex);
    }
}

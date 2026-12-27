package vn.graphplatform.query.cypher.match;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.query.cypher.plan.MatchPlan.Expand;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Đi mẫu nhiều bước như {@code *1..3}: đi sâu dần, không dùng lại cạnh đã đi. Không đệ quy để đường dài không làm tràn
 * ngăn xếp.
 */
final class MultiStepWalk {
    /** Một chặng: đang đứng ở {@code node}, còn những cạnh nào chưa thử. */
    private record Stop(Node node, Stream<Relationship> edges, Iterator<Relationship> untried) {
        static Stop at(Node node, Stream<Relationship> edges) {
            return new Stop(node, edges, edges.iterator());
        }
    }

    private final EdgeWalker walker;
    private final Expand step;
    private final Pattern.Edge edge;
    private final MatchPlace place;
    private final Predicate<Row> next;
    private final Map<String, Object> wantedProperties;

    /** Những cạnh đang đi, kể cả những cạnh đã đi sẵn. */
    private final List<Relationship> path;

    private final int alreadyWalked;
    private final Set<Relationship> walked;
    private final Deque<Stop> stops = new ArrayDeque<>();

    /** @param place có thể đã đi sẵn vài cạnh, khi đó chỉ tìm các đường đi tiếp từ đó */
    MultiStepWalk(EdgeWalker walker, Expand step, MatchPlace place, Predicate<Row> next) {
        this.walker = walker;
        this.step = step;
        this.edge = step.edge();
        this.place = place;
        this.next = next;
        this.wantedProperties = walker.wantedProperties(edge.properties(), place.row());
        this.path = new ArrayList<>(place.walkedSoFar());
        this.alreadyWalked = path.size();
        this.walked = new HashSet<>(path);
    }

    /** @param some cạnh kế tiếp chỉ là một trong những cạnh này, null là mọi cạnh */
    boolean run(Stream<Relationship> some) {
        Node start = EdgeWalker.endOf(step, place.row(), path);
        // Chỉ còn một khúc nghĩa là luồng khác đã lo việc dừng ngay ở đây.
        if (place.part() == null && !offerPath(start)) {
            return false;
        }
        if (path.size() == edge.most()) {
            return true;
        }
        try {
            stops.push(Stop.at(start, some != null ? some : walker.edgesFrom(step, place)));
            while (!stops.isEmpty()) {
                Stop here = stops.peek();
                if (!here.untried.hasNext()) {
                    goBack();
                } else if (!goAlong(here.untried.next(), here.node)) {
                    return false;
                }
            }
            return true;
        } finally {
            stops.forEach(stop -> stop.edges.close());
        }
    }

    private void goBack() {
        stops.pop().edges.close();
        if (path.size() > alreadyWalked) {
            walked.remove(path.removeLast());
        }
    }

    /** @return false nếu bên nhận bảo dừng */
    private boolean goAlong(Relationship relationship, Node from) {
        if (walked.contains(relationship)
                || EdgeWalker.isUsed(relationship, step.others(), place.row())
                || !walker.matches(relationship, wantedProperties)) {
            return true;
        }
        Node end = EdgeWalker.otherEnd(relationship, from, EdgeWalker.direction(step));
        path.add(relationship);
        if (!offerPath(end)) {
            return false;
        }
        if (path.size() < edge.most()) {
            walked.add(relationship);
            stops.push(Stop.at(end, walker.edgesFrom(step, end)));
        } else {
            path.removeLast();
        }
        return true;
    }

    /** Đã đi đủ số bước tối thiểu thì đường đang đi là một kết quả. */
    private boolean offerPath(Node end) {
        return path.size() < edge.least() || EdgeWalker.offer(EdgeWalker.arrive(step, place.row(), path, end), next);
    }
}

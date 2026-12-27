package vn.graphplatform.query.cypher.match;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.plan.MatchPlan.Expand;
import vn.graphplatform.query.cypher.plan.MatchPlan.Filter;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindEdge;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindNode;
import vn.graphplatform.query.cypher.plan.MatchPlan.NamePath;
import vn.graphplatform.query.cypher.plan.MatchPlan.Step;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Chia việc tìm mẫu thành nhiều chỗ ({@link MatchPlace}) để dừng được ở bất cứ đâu và để nhiều luồng cùng làm. Làm hết
 * các chỗ theo thứ tự thì ra đúng kết quả như {@link PatternMatcher#match} làm một mạch.
 */
public final class SearchSplitter {
    private final PatternMatcher matcher;
    private final StartFinder starts;
    private final EdgeWalker walker;
    private final LimitedGraphSession data;

    SearchSplitter(PatternMatcher matcher, StartFinder starts, EdgeWalker walker, LimitedGraphSession data) {
        this.matcher = matcher;
        this.starts = starts;
        this.walker = walker;
        this.data = data;
    }

    // ---- Từ chỗ này còn phải làm gì ----

    /**
     * Từ chỗ này còn phải đọc nhiều thứ nối tiếp nhau. Chỉ còn đọc một khúc rồi thôi thì không tính, vì khúc nào cũng
     * ngắn.
     */
    public static boolean needsMoreReads(MatchPlan plan, MatchPlace place) {
        if (readsAfter(plan, place.at())) {
            return true;
        }
        Step step = plan.steps().get(place.at());
        if (!(step instanceof Expand expand)) {
            return place.part() == null && readsGraph(step);
        }
        return !expand.edge().many()
                || place.walkedSoFar().size() < expand.edge().most();
    }

    /** Sau bước này còn bước nào phải đọc đồ thị không. */
    private static boolean readsAfter(MatchPlan plan, int at) {
        return plan.steps().stream().skip(at + 1L).anyMatch(SearchSplitter::readsGraph);
    }

    private static boolean readsGraph(Step step) {
        return !(step instanceof Filter || step instanceof NamePath);
    }

    /** Từ đây chỉ còn đi qua đúng một cạnh nữa. */
    public static boolean isOnLastEdge(MatchPlan plan, MatchPlace place) {
        if (!(plan.steps().get(place.at()) instanceof Expand step) || readsAfter(plan, place.at())) {
            return false;
        }
        return step.edge().many()
                ? place.walkedSoFar().size() + 1 == step.edge().most()
                : !place.row().has(step.edge().variable());
    }

    /**
     * Chỗ này đi theo các cạnh của một đỉnh, nên đang đi dở thì cắt phần còn lại bằng {@link #splitRemaining} được.
     */
    public static boolean followsEdges(MatchPlan plan, MatchPlace place) {
        return place.part() == null && plan.steps().get(place.at()) instanceof Expand;
    }

    // ---- Làm tiếp một mạch ----

    /** Làm tiếp từ đây cho tới hết mẫu. */
    public boolean resume(MatchPlan plan, MatchPlace place, Predicate<Row> found) {
        if (place.walked() == null && place.part() == null) {
            return matcher.runFrom(plan, place.at(), place.row(), found);
        }
        Predicate<Row> next = more -> matcher.runFrom(plan, place.at() + 1, more, found);
        return switch (plan.steps().get(place.at())) {
            case FindNode find ->
                StartFinder.offerNodes(find, data.open(place.part()).map(Vertex.class::cast), place.row(), next);
            case FindEdge find ->
                StartFinder.offerEdges(find, data.open(place.part()).map(Edge.class::cast), place.row(), next);
            case Expand expand -> walker.follow(expand, place, null, next);
            case Step step -> throw new IllegalStateException("Không chia được " + step);
        };
    }

    /**
     * Đi nốt cạnh cuối cùng từ đây một mạch. Đỉnh có quá nhiều cạnh thì chỉ đi {@code most} cạnh.
     *
     * @return phần chưa đi, chia thành nhiều khúc; null là bên nhận không cần thêm nữa
     */
    public List<MatchPlace> followLastEdges(
            MatchPlan plan, MatchPlace place, int most, int parts, Predicate<Row> found) {
        Expand step = (Expand) plan.steps().get(place.at());
        Predicate<Row> next = more -> matcher.runFrom(plan, place.at() + 1, more, found);
        List<Relationship> latest = new ArrayList<>();
        Stream<Relationship> edges = walker.edgesFrom(step, place);
        // Đã là một khúc thì không cắt nữa.
        if (place.part() == null) {
            edges = edges.limit(most).peek(latest::add);
        }
        if (!walker.follow(step, place, edges, next)) {
            return null;
        }
        return latest.size() < most ? List.of() : splitRemaining(plan, place, latest.getLast(), parts);
    }

    // ---- Chia ra ----

    /**
     * Làm đúng một bước, hoặc một chặng của bước đi nhiều chặng, vừa đọc vừa đưa ra những chỗ phải làm tiếp. Dùng xong
     * phải đóng.
     */
    public Stream<MatchPlace> nextPlaces(MatchPlan plan, MatchPlace place) {
        Row row = place.row();
        Step step = plan.steps().get(place.at());
        return switch (step) {
            case Expand expand when expand.edge().many() -> nextOfWalk(expand, place);
            case Expand expand when !row.has(expand.edge().variable()) -> nextOfEdge(expand, place);
            case FindNode find
            when StartFinder.idHint(find.hints()) == null ->
                verticesAt(find, place).map(vertex -> place.passed(StartFinder.bind(find, vertex, row)));
            case FindEdge find
            when !find.known() && StartFinder.idHint(find.hints()) == null ->
                edgesAt(find, place)
                        .flatMap(edge -> collect(to -> StartFinder.bindEnds(find, new Relationship(edge), row, to)))
                        .map(place::passed);
            default -> collect(to -> matcher.take(step, row, to)).map(place::passed);
        };
    }

    private Stream<MatchPlace> nextOfWalk(Expand step, MatchPlace place) {
        Row row = place.row();
        List<Relationship> path = place.walkedSoFar();
        Stream<MatchPlace> stopHere = Stream.empty();
        if (place.part() == null && path.size() >= step.edge().least()) {
            Row reached = EdgeWalker.arrive(step, row, path, EdgeWalker.endOf(step, row, path));
            stopHere = Stream.ofNullable(reached).map(place::passed);
        }
        if (path.size() == step.edge().most()) {
            return stopHere;
        }
        Map<String, Object> properties = walker.wantedProperties(step.edge().properties(), row);
        Stream<MatchPlace> goOn = walker.edgesFrom(step, place)
                .filter(relationship -> !path.contains(relationship)
                        && !EdgeWalker.isUsed(relationship, step.others(), row)
                        && walker.matches(relationship, properties))
                .map(place::walking);
        return Stream.concat(stopHere, goOn);
    }

    private Stream<MatchPlace> nextOfEdge(Expand step, MatchPlace place) {
        Row row = place.row();
        Node from = Node.require(row.get(step.from().variable()));
        return walker.edgesFrom(step, place)
                .filter(relationship -> !EdgeWalker.isUsed(relationship, step.others(), row))
                .map(relationship -> EdgeWalker.arrive(step, row, relationship, from))
                .filter(Objects::nonNull)
                .map(place::passed);
    }

    private Stream<Vertex> verticesAt(FindNode step, MatchPlace place) {
        if (place.part() != null) {
            return data.open(place.part()).map(Vertex.class::cast);
        }
        Search search = starts.search(step.node().labels(), step.hints(), place.row());
        return search == null ? Stream.empty() : data.vertices(search);
    }

    private Stream<Edge> edgesAt(FindEdge step, MatchPlace place) {
        if (place.part() != null) {
            return data.open(place.part()).map(Edge.class::cast);
        }
        Search search = starts.search(step.labels(), step.hints(), place.row());
        return search == null ? Stream.empty() : data.edges(search);
    }

    /** Gom những dòng mà một bước đưa ra. */
    private static Stream<Row> collect(Consumer<Predicate<Row>> step) {
        List<Row> rows = new ArrayList<>();
        step.accept(rows::add);
        return rows.stream();
    }

    /**
     * Bước này phải đọc cả một loại hoặc một đoạn chỉ mục dài thì chia việc đọc thành nhiều khúc. Bước khác thì trả về
     * rỗng.
     */
    public List<MatchPlace> splitReading(MatchPlan plan, MatchPlace place, int most) {
        if (place.part() != null) {
            return List.of();
        }
        List<? extends ResultPart<?>> parts = switch (plan.steps().get(place.at())) {
            case FindNode find
            when StartFinder.idHint(find.hints()) == null -> {
                Search search = starts.search(find.node().labels(), find.hints(), place.row());
                yield search == null ? List.of() : data.vertexParts(search, most);
            }
            case FindEdge find
            when !find.known() && StartFinder.idHint(find.hints()) == null -> {
                Search search = starts.search(find.labels(), find.hints(), place.row());
                yield search == null ? List.of() : data.edgeParts(search, most);
            }
            default -> List.of();
        };
        return parts.stream().map(place::only).toList();
    }

    /** Cạnh vừa đi từ {@code place} để tới {@code child}. */
    public static Relationship edgeBetween(MatchPlan plan, MatchPlace place, MatchPlace child) {
        if (child.at() == place.at()) {
            return child.walked().getLast();
        }
        Expand step = (Expand) plan.steps().get(place.at());
        return Relationship.require(child.row().get(step.edge().variable()));
    }

    /** Những gì còn lại sau khi đã đi từ {@code place} theo {@code latest}, chia thành nhiều khúc. */
    public List<MatchPlace> splitRemaining(MatchPlan plan, MatchPlace place, Relationship latest, int most) {
        Expand step = (Expand) plan.steps().get(place.at());
        Object from = EdgeWalker.endOf(step, place.row(), place.walkedSoFar()).id();
        Direction direction = EdgeWalker.direction(step);
        List<ResultPart<Edge>> parts = new ArrayList<>();
        // Đi cả hai chiều thì chiều ra trước, chiều vào sau, như ở EdgeWalker.edges.
        boolean goingOut = direction != Direction.IN && latest.id().source().equals(from);
        if (goingOut) {
            parts.addAll(data.edgeParts(from, Direction.OUT, step.labels(), latest.id(), most));
        }
        if (direction != Direction.OUT) {
            var after = goingOut ? null : latest.id();
            for (ResultPart<Edge> part : data.edgeParts(from, Direction.IN, step.labels(), after, most)) {
                parts.add(direction == Direction.IN ? part : withoutLoops(part, from));
            }
        }
        return parts.stream().map(place::only).toList();
    }

    /** Cạnh nối đỉnh với chính nó đã được đọc ở chiều ra. */
    private static ResultPart<Edge> withoutLoops(ResultPart<Edge> part, Object vertex) {
        return each -> part.open(each).filter(edge -> !edge.source().equals(vertex));
    }
}

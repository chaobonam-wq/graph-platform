package vn.graphplatform.query.cypher.match;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.query.cypher.plan.MatchPlan.Expand;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/** Đi theo cạnh từ một đỉnh đã biết. Đi nhiều bước thì giao cho {@link MultiStepWalk}. */
final class EdgeWalker {
    private final LimitedGraphSession data;
    private final ExpressionEvaluator evaluator;

    EdgeWalker(LimitedGraphSession data, ExpressionEvaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }

    /**
     * @param some chỉ thử những cạnh này, null là mọi cạnh
     * @return false nếu bên nhận bảo dừng
     */
    boolean follow(Expand step, MatchPlace place, Stream<Relationship> some, Predicate<Row> next) {
        if (step.edge().many()) {
            return new MultiStepWalk(this, step, place, next).run(some);
        }
        if (place.row().has(step.edge().variable())) {
            return checkKnownEdge(step, place.row(), next);
        }
        return tryEdges(step, place.row(), some != null ? some : edgesFrom(step, place), next);
    }

    /** Cạnh đã có từ trước, chỉ cần xem nó có nối đúng chỗ không. */
    private static boolean checkKnownEdge(Expand step, Row row, Predicate<Row> next) {
        Node from = Node.require(row.get(step.from().variable()));
        Relationship relationship = Relationship.require(row.get(step.edge().variable()));
        if (isUsed(relationship, step.others(), row)) {
            return true;
        }
        Direction direction = direction(step);
        boolean touches = direction != Direction.IN && relationship.source().equals(from)
                || direction != Direction.OUT && relationship.target().equals(from);
        return !touches || offer(arrive(step, row, relationship, from), next);
    }

    private static boolean tryEdges(Expand step, Row row, Stream<Relationship> some, Predicate<Row> next) {
        Node from = Node.require(row.get(step.from().variable()));
        try (Stream<Relationship> edges = some) {
            for (Iterator<Relationship> each = edges.iterator(); each.hasNext(); ) {
                Relationship relationship = each.next();
                if (!isUsed(relationship, step.others(), row) && !offer(arrive(step, row, relationship, from), next)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Những cạnh phải thử tiếp ở chỗ này. */
    Stream<Relationship> edgesFrom(Expand step, MatchPlace place) {
        if (place.part() != null) {
            return data.open(place.part()).map(edge -> new Relationship((Edge) edge));
        }
        Node end = endOf(step, place.row(), place.walkedSoFar());
        return edgesFrom(step, end);
    }

    Stream<Relationship> edgesFrom(Expand step, Node node) {
        return edges(node.id(), direction(step), step.labels()).map(Relationship::new);
    }

    Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
        if (direction != Direction.BOTH) {
            return data.edges(vertex, direction, labels);
        }
        // Cạnh nối đỉnh với chính nó có mặt ở cả hai chiều, chỉ lấy một lần.
        return Stream.concat(
                data.edges(vertex, Direction.OUT, labels),
                data.edges(vertex, Direction.IN, labels)
                        .filter(edge -> !edge.source().equals(vertex)));
    }

    /** Giá trị của những thuộc tính viết ngay trong mẫu, để so với từng cạnh. */
    Map<String, Object> wantedProperties(Map<String, Expr> properties, Row row) {
        return evaluator.values(properties, row);
    }

    boolean matches(Relationship relationship, Map<String, Object> wantedProperties) {
        for (Map.Entry<String, Object> wanted : wantedProperties.entrySet()) {
            Object actual = evaluator.property(relationship, wanted.getKey());
            if (!Boolean.TRUE.equals(CypherValues.equal(actual, wanted.getValue()))) {
                return false;
            }
        }
        return true;
    }

    // ---- Tới đâu ----

    /** Đi hết những cạnh này thì tới đâu. */
    static Node endOf(Expand step, Row row, List<Relationship> path) {
        Node at = Node.require(row.get(step.from().variable()));
        for (Relationship relationship : path) {
            at = otherEnd(relationship, at, direction(step));
        }
        return at;
    }

    static Node otherEnd(Relationship relationship, Node from, Direction direction) {
        boolean out = direction == Direction.OUT
                || direction == Direction.BOTH && relationship.source().equals(from);
        return out ? relationship.target() : relationship.source();
    }

    /** Đi theo một cạnh từ {@code from} thì được dòng nào. Xem {@link #reach}. */
    static Row arrive(Expand step, Row row, Relationship relationship, Node from) {
        return reach(step, row, relationship, otherEnd(relationship, from, direction(step)));
    }

    /** Đi hết {@code path} và đang đứng ở {@code end} thì được dòng nào. */
    static Row arrive(Expand step, Row row, List<Relationship> path, Node end) {
        return reach(step, row, List.copyOf(step.backward() ? path.reversed() : path), end);
    }

    /** Dòng có thêm cạnh vừa đi và đỉnh vừa tới, hoặc null nếu mẫu cần tới một đỉnh khác. */
    private static Row reach(Expand step, Row row, Object walked, Node end) {
        String to = step.to().variable();
        if (step.known() && !end.equals(row.get(to))) {
            return null;
        }
        Row found = row.with(step.edge().variable(), walked);
        return step.known() ? found : found.with(to, end);
    }

    /** Đưa dòng này cho bên nhận, null là không có gì để đưa. Trả về false nếu bên nhận bảo dừng. */
    static boolean offer(Row found, Predicate<Row> next) {
        return found == null || next.test(found);
    }

    // ---- Chiều đi ----

    static Direction direction(Expand step) {
        return step.backward() ? opposite(step.edge().direction()) : step.edge().direction();
    }

    static Direction opposite(Direction direction) {
        return switch (direction) {
            case OUT -> Direction.IN;
            case IN -> Direction.OUT;
            case BOTH -> Direction.BOTH;
        };
    }

    /** Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu. */
    static boolean isUsed(Relationship relationship, List<String> others, Row row) {
        for (String other : others) {
            Object value = row.get(other);
            boolean same = value instanceof List<?> path ? path.contains(relationship) : relationship.equals(value);
            if (same) {
                return true;
            }
        }
        return false;
    }
}

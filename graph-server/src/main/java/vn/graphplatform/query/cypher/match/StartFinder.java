package vn.graphplatform.query.cypher.match;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindEdge;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindNode;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/** Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục. */
final class StartFinder {
    private final LimitedGraphSession data;
    private final ExpressionEvaluator evaluator;

    StartFinder(LimitedGraphSession data, ExpressionEvaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }

    // ---- Đỉnh ----

    boolean findNode(FindNode step, Row row, Predicate<Row> next) {
        Hint id = idHint(step.hints());
        if (id != null) {
            return findNodesById(step, id, row, next);
        }
        Search search = search(step.node().labels(), step.hints(), row);
        return search == null || offerNodes(step, data.vertices(search), row, next);
    }

    private boolean findNodesById(FindNode step, Hint id, Row row, Predicate<Row> next) {
        Set<Object> seen = new HashSet<>();
        for (Object wanted : wantedIds(id, row)) {
            Vertex vertex = data.find(wanted).orElse(null);
            if (vertex != null && seen.add(vertex.id()) && !next.test(bind(step, vertex, row))) {
                return false;
            }
        }
        return true;
    }

    /** Đưa ra từng đỉnh trong {@code found}, rồi đóng nó. */
    static boolean offerNodes(FindNode step, Stream<Vertex> found, Row row, Predicate<Row> next) {
        try (Stream<Vertex> vertices = found) {
            for (Iterator<Vertex> each = vertices.iterator(); each.hasNext(); ) {
                if (!next.test(bind(step, each.next(), row))) {
                    return false;
                }
            }
            return true;
        }
    }

    static Row bind(FindNode step, Vertex vertex, Row row) {
        return row.with(step.node().variable(), new Node(vertex));
    }

    // ---- Cạnh ----

    boolean findEdge(FindEdge step, Row row, Predicate<Row> next) {
        if (step.known()) {
            Relationship known = Relationship.require(row.get(step.edge().variable()));
            return bindEnds(step, known, row, next);
        }
        Hint id = idHint(step.hints());
        if (id != null) {
            return findEdgesById(step, id, row, next);
        }
        Search search = search(step.labels(), step.hints(), row);
        return search == null || offerEdges(step, data.edges(search), row, next);
    }

    private boolean findEdgesById(FindEdge step, Hint id, Row row, Predicate<Row> next) {
        Set<EdgeId> seen = new HashSet<>();
        for (Object wanted : wantedIds(id, row)) {
            Edge edge = wanted instanceof String text ? data.edge(EdgeId.parse(text, data.schema())) : null;
            if (edge != null && seen.add(edge.id()) && !bindEnds(step, new Relationship(edge), row, next)) {
                return false;
            }
        }
        return true;
    }

    /** Đưa ra từng cạnh trong {@code found}, rồi đóng nó. */
    static boolean offerEdges(FindEdge step, Stream<Edge> found, Row row, Predicate<Row> next) {
        try (Stream<Edge> edges = found) {
            for (Iterator<Edge> each = edges.iterator(); each.hasNext(); ) {
                if (!bindEnds(step, new Relationship(each.next()), row, next)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Đã có cạnh, gán hai đầu của nó cho hai đỉnh trong mẫu. Mẫu không nói chiều thì thử cả hai cách. */
    static boolean bindEnds(FindEdge step, Relationship relationship, Row row, Predicate<Row> next) {
        if (EdgeWalker.isUsed(relationship, step.others(), row)) {
            return true;
        }
        Direction direction = step.edge().direction();
        Node source = relationship.source();
        Node target = relationship.target();
        Row found = step.known() ? row : row.with(step.edge().variable(), relationship);
        if (direction != Direction.IN && !bindEnds(step, source, target, found, next)) {
            return false;
        }
        boolean tryReversed = direction == Direction.IN || direction == Direction.BOTH && !source.equals(target);
        return !tryReversed || bindEnds(step, target, source, found, next);
    }

    private static boolean bindEnds(FindEdge step, Node left, Node right, Row row, Predicate<Row> next) {
        if (step.left().variable().equals(step.right().variable()) && !left.equals(right)) {
            return true;
        }
        return next.test(
                row.with(step.left().variable(), left).with(step.right().variable(), right));
    }

    // ---- Điều kiện tìm ----

    /** @return điều kiện nói rõ ID, null nếu không có */
    static Hint idHint(List<Hint> hints) {
        return hints.stream()
                .filter(hint -> hint.key().equals(MatchPlan.ID))
                .findFirst()
                .orElse(null);
    }

    private List<?> wantedIds(Hint id, Row row) {
        Object value = evaluator.value(id.value(), row);
        if (value == null) {
            return List.of();
        }
        return id.operator() == Operator.IN ? CypherValues.list(value) : List.of(value);
    }

    /** @return điều kiện để tìm trong kho, null nếu chắc chắn không có gì khớp */
    Search search(List<String> labels, List<Hint> hints, Row row) {
        List<Condition> conditions = new ArrayList<>();
        for (Hint hint : hints) {
            Object value = evaluator.value(hint.value(), row);
            if (value == null) {
                return null;
            }
            Object wanted = hint.operator() == Operator.IN ? CypherValues.list(value) : value;
            hint.condition(data.schema(), wanted).ifPresent(conditions::add);
        }
        return new Search(labels, conditions);
    }
}

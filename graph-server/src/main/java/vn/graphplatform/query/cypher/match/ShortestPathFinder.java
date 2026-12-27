package vn.graphplatform.query.cypher.match;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.execution.traversal.ShortestPaths;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.plan.MatchPlan.Shortest;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/** Tìm đường ngắn nhất giữa hai đỉnh đã biết, chỉ đi qua những cạnh và đỉnh đạt điều kiện của câu. */
final class ShortestPathFinder {
    private final EdgeWalker walker;
    private final ExpressionEvaluator evaluator;

    ShortestPathFinder(EdgeWalker walker, ExpressionEvaluator evaluator) {
        this.walker = walker;
        this.evaluator = evaluator;
    }

    boolean find(Shortest step, Row row, Predicate<Row> next) {
        Pattern.Edge edge = step.edge();
        Node from = Node.require(row.get(step.pattern().nodes().getFirst().variable()));
        Node to = Node.require(row.get(step.pattern().nodes().getLast().variable()));
        boolean impossible = from.equals(to) && edge.least() > 0;
        if (impossible || !passes(step.nodes(), from, row) || !passes(step.nodes(), to, row)) {
            return true;
        }
        Map<String, Object> properties = walker.wantedProperties(edge.properties(), row);
        ShortestPaths.Steps steps = (vertex, forward) -> usableEdges(step, row, properties, vertex, forward);
        Predicate<List<Edge>> found = path -> next.test(bindEdges(step, row, path));
        boolean all = step.pattern().choice() == Pattern.Choice.ALL_SHORTEST;
        if (step.whole().isEmpty()) {
            return ShortestPaths.find(steps, from.id(), to.id(), edge.most(), all, found);
        }
        Predicate<List<Edge>> good = path -> wholePathPasses(step, bindEdges(step, row, path));
        return ShortestPaths.find(steps, from.id(), to.id(), edge.most(), all, good, found);
    }

    private Stream<Edge> usableEdges(
            Shortest step, Row row, Map<String, Object> properties, Object vertex, boolean forward) {
        Direction direction = step.edge().direction();
        return walker.edges(vertex, forward ? direction : EdgeWalker.opposite(direction), step.labels())
                .filter(edge -> isUsable(step, row, properties, vertex, edge));
    }

    private boolean isUsable(Shortest step, Row row, Map<String, Object> properties, Object vertex, Edge edge) {
        Relationship relationship = new Relationship(edge);
        Node other = edge.source().equals(vertex) ? relationship.target() : relationship.source();
        return !EdgeWalker.isUsed(relationship, step.others(), row)
                && walker.matches(relationship, properties)
                && passes(step.links(), relationship, row)
                && passes(step.nodes(), other, row);
    }

    /** @param item cạnh hoặc đỉnh đang xét */
    private boolean passes(List<MatchPlan.Each> conditions, Object item, Row row) {
        return conditions.stream().allMatch(each -> evaluator.test(each.condition(), row.with(each.variable(), item)));
    }

    private boolean wholePathPasses(Shortest step, Row found) {
        Row whole = step.pattern().variable() == null ? found : PathBinder.bindPath(step.pattern(), found);
        return step.whole().stream().allMatch(condition -> evaluator.test(condition, whole));
    }

    private static Row bindEdges(Shortest step, Row row, List<Edge> path) {
        return row.with(
                step.edge().variable(), path.stream().map(Relationship::new).toList());
    }
}

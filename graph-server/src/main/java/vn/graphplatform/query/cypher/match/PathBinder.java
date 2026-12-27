package vn.graphplatform.query.cypher.match;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.query.model.Path;

/** Gom các đỉnh và cạnh vừa tìm được thành một đường đi, gán cho tên đặt trước dấu bằng của mẫu. */
public final class PathBinder {
    private PathBinder() {}

    /** {@code p = (a)-[r]->(b)}: dòng đã có a, r, b thì thêm p. */
    public static Row bindPath(Pattern pattern, Row row) {
        Node at = Node.require(row.get(pattern.nodes().getFirst().variable()));
        List<Object> steps = new ArrayList<>();
        steps.add(at);
        for (Pattern.Edge edge : pattern.edges()) {
            Object value = row.get(edge.variable());
            for (Object item : value instanceof List<?> many ? many : List.of(value)) {
                Relationship relationship = (Relationship) item;
                at = relationship.source().equals(at) ? relationship.target() : relationship.source();
                steps.add(relationship);
                steps.add(at);
            }
        }
        return row.with(pattern.variable(), new Path(steps));
    }
}

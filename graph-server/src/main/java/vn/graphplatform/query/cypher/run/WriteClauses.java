package vn.graphplatform.query.cypher.run;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.eval.Evaluator;
import vn.graphplatform.query.cypher.match.PathBinder;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.query.model.Path;

/** Các lệnh ghi: CREATE, SET, DELETE. Đếm luôn số thay đổi để trả lời cho câu không có RETURN. */
final class WriteClauses {
    static final List<String> COUNTS = List.of("Đỉnh thêm", "Cạnh thêm", "Thuộc tính đổi", "Đỉnh xóa", "Cạnh xóa");

    private final LimitedGraphSession data;
    private final Evaluator evaluator;
    private long verticesAdded;
    private long edgesAdded;
    private long propertiesSet;
    private long verticesRemoved;
    private long edgesRemoved;

    WriteClauses(LimitedGraphSession data, Evaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }

    List<Object> counts() {
        return List.of(verticesAdded, edgesAdded, propertiesSet, verticesRemoved, edgesRemoved);
    }

    /** Thêm mọi đỉnh và cạnh trong mẫu mà dòng này chưa có. */
    Row create(Pattern pattern, Row row) {
        Row now = row;
        for (Pattern.Node node : pattern.nodes()) {
            if (!now.has(node.variable())) {
                now = now.with(node.variable(), addVertex(node, now));
            }
        }
        for (int i = 0; i < pattern.edges().size(); i++) {
            Pattern.Edge edge = pattern.edges().get(i);
            Node left = Node.require(now.get(pattern.nodes().get(i).variable()));
            Node right = Node.require(now.get(pattern.nodes().get(i + 1).variable()));
            boolean forward = edge.direction() != Direction.IN;
            now = now.with(
                    edge.variable(), forward ? addEdge(edge, left, right, now) : addEdge(edge, right, left, now));
        }
        return pattern.variable() == null ? now : PathBinder.bindPath(pattern, now);
    }

    private Node addVertex(Pattern.Node node, Row row) {
        Map<String, Object> properties = values(node.properties(), row);
        Object id = null;
        for (String key : List.copyOf(properties.keySet())) {
            if (SemanticChecker.isId(data.schema(), key)) {
                id = properties.remove(key);
            }
        }
        Vertex vertex = data.editor().addVertex(node.labels().getFirst(), id, properties, IfExists.FAIL);
        verticesAdded++;
        return new Node(vertex);
    }

    private Relationship addEdge(Pattern.Edge edge, Node source, Node target, Row row) {
        Map<String, Object> properties = values(edge.properties(), row);
        Edge added =
                data.editor().addEdge(edge.labels().getFirst(), source.id(), target.id(), properties, IfExists.FAIL);
        edgesAdded++;
        return new Relationship(added);
    }

    /** Thuộc tính null nghĩa là không có thuộc tính đó. */
    private Map<String, Object> values(Map<String, Expr> properties, Row row) {
        Map<String, Object> values = evaluator.values(properties, row);
        values.values().removeIf(value -> value == null);
        return values;
    }

    /** SET: sửa thuộc tính theo từng phép gán, lần lượt. */
    void assign(List<Clause.Assignment> items, Row row) {
        for (Clause.Assignment item : items) {
            Object target = evaluator.value(item.target(), row);
            // Đỉnh từ OPTIONAL MATCH không tìm thấy thì bỏ qua.
            if (target != null) {
                hold(target);
                update(target, changesOf(item, target, evaluator.value(item.value(), row)));
            }
        }
    }

    /** Giữ khóa trước khi đọc thuộc tính cũ, để giao dịch khác không sửa xen vào giữa. */
    private void hold(Object target) {
        if (target instanceof Node node) {
            data.editor().holdVertex(node.id());
        }
        if (target instanceof Relationship relationship) {
            data.editor().holdEdge(relationship.id());
        }
    }

    /** Những thuộc tính phải đổi. Giá trị null nghĩa là bỏ thuộc tính đó. */
    private Map<String, Object> changesOf(Clause.Assignment item, Object target, Object value) {
        Map<String, Object> changes = new HashMap<>();
        if (item.key() != null) {
            changes.put(item.key(), value);
            return changes;
        }
        if (item.replace()) {
            evaluator.properties(target).keySet().forEach(key -> changes.put(key, null));
        }
        changes.putAll(value == null ? Map.of() : evaluator.properties(value));
        // Kết quả thuật toán đang hiện kèm đỉnh không phải thuộc tính của nó. Câu tự viết tên đó ra thì vẫn báo lỗi.
        changes.keySet().removeIf(key -> AlgorithmResults.isResult(key) && !isWrittenIn(value, key));
        return changes;
    }

    private static boolean isWrittenIn(Object value, String key) {
        return value instanceof Map<?, ?> written && written.containsKey(key);
    }

    private void update(Object target, Map<String, Object> changes) {
        for (String key : changes.keySet()) {
            check(!SemanticChecker.isId(data.schema(), key), "Không sửa được ID");
        }
        switch (target) {
            case Node node -> data.editor().updateVertex(node.id(), changes);
            case Relationship relationship -> data.editor().updateEdge(relationship.id(), changes);
            default ->
                throw bad("Chỉ sửa được thuộc tính của đỉnh và cạnh, không sửa được %s", CypherValues.describe(target));
        }
        propertiesSet += changes.size();
    }

    /** Xóa cho mọi dòng cùng lúc: cạnh trước, đỉnh sau, nên câu viết theo thứ tự nào cũng được. */
    void delete(Clause.Delete clause, List<Row> rows) {
        Set<Relationship> links = new LinkedHashSet<>();
        Set<Node> nodes = new LinkedHashSet<>();
        for (Row row : rows) {
            for (Expr element : clause.elements()) {
                gather(evaluator.value(element, row), nodes, links);
            }
        }
        for (Relationship relationship : links) {
            if (data.editor().removeEdge(relationship.id())) {
                edgesRemoved++;
            }
        }
        for (Node node : nodes) {
            if (data.vertex(node.id()) != null) {
                removeVertex(node, clause.detach());
            }
        }
    }

    /** @param withEdges xóa cả cạnh của đỉnh; không thì đỉnh còn cạnh sẽ báo lỗi */
    private void removeVertex(Node node, boolean withEdges) {
        if (!withEdges && hasEdges(node)) {
            throw conflict("Đỉnh '%s' còn cạnh. Muốn xóa cả cạnh thì dùng DETACH DELETE", CypherValues.text(node));
        }
        edgesRemoved += data.removeVertex(node.id());
        verticesRemoved++;
    }

    private boolean hasEdges(Node node) {
        try (Stream<Edge> edges = data.edges(node.id(), Direction.BOTH, List.of())) {
            return edges.iterator().hasNext();
        }
    }

    private static void gather(Object value, Set<Node> nodes, Set<Relationship> links) {
        switch (value) {
            case null -> {}
            case Node node -> nodes.add(node);
            case Relationship relationship -> links.add(relationship);
            case Path path -> path.steps().forEach(step -> gather(step, nodes, links));
            case List<?> items -> items.forEach(item -> gather(item, nodes, links));
            default ->
                throw bad("Chỉ xóa được đỉnh, cạnh và đường đi, không xóa được %s", CypherValues.describe(value));
        }
    }
}

package vn.graphplatform.query.cypher.value;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Vertex;

/** Đỉnh trong lúc chạy câu. Đi qua cạnh thì mới biết ID và loại; thuộc tính chỉ được đọc khi có chỗ cần tới. */
public final class Node {
    private final Object id;
    private final String label;
    private Vertex loaded;

    public Node(Vertex vertex) {
        this(vertex.id(), vertex.label());
        this.loaded = vertex;
    }

    public Node(Object id, String label) {
        this.id = id;
        this.label = label;
    }

    /** Giá trị này phải là một đỉnh, không thì câu viết sai. */
    public static Node require(Object value) {
        if (value instanceof Node node) {
            return node;
        }
        throw bad("Chỗ này cần một đỉnh, nhưng lại nhận được %s", CypherValues.describe(value));
    }

    public Object id() {
        return id;
    }

    public String label() {
        return label;
    }

    /** Nội dung đã đọc, null là chưa đọc. */
    public Vertex loaded() {
        return loaded;
    }

    /** Nhiều luồng có thể cùng hỏi một đỉnh. Cùng lắm là đọc hai lần, vì {@link Vertex} không sửa được. */
    public Vertex read(LimitedGraphSession data) {
        Vertex now = loaded;
        if (now == null) {
            Vertex found = data.vertex(id);
            now = found != null ? found : new Vertex(id, label, Map.of());
        }
        now = data.current(now);
        loaded = now;
        return now;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Node node && node.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}

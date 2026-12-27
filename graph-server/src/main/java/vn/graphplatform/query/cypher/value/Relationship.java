package vn.graphplatform.query.cypher.value;

import static vn.graphplatform.shared.error.DomainException.bad;

import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;

/** Cạnh trong lúc chạy câu. */
public final class Relationship {
    private Edge loaded;

    public Relationship(Edge edge) {
        this.loaded = edge;
    }

    /** Giá trị này phải là một cạnh, không thì câu viết sai. */
    public static Relationship require(Object value) {
        if (value instanceof Relationship relationship) {
            return relationship;
        }
        throw bad("Chỗ này cần một cạnh, nhưng lại nhận được %s", CypherValues.describe(value));
    }

    public EdgeId id() {
        return loaded.id();
    }

    public String label() {
        return loaded.label();
    }

    public Node source() {
        return new Node(loaded.source(), loaded.sourceLabel());
    }

    public Node target() {
        return new Node(loaded.target(), loaded.targetLabel());
    }

    public Edge loaded() {
        return loaded;
    }

    public Edge read(LimitedGraphSession data) {
        Edge now = data.current(loaded);
        loaded = now;
        return now;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Relationship relationship && relationship.id().equals(id());
    }

    @Override
    public int hashCode() {
        return id().hashCode();
    }
}

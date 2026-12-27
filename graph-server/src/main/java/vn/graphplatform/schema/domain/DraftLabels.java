package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Các loại đỉnh, loại cạnh đang có trong một bản nháp, kèm cách tra chúng. Ở đây chỉ cất và tìm; được đổi gì hay không
 * là việc của {@link SchemaDraft}.
 *
 * <p>Loại và chỉ mục là record nên không sửa tại chỗ được: mỗi lần đổi là {@link #put} một bản mới đè lên bản cũ.
 */
final class DraftLabels {
    private final Map<String, VertexLabel> vertexLabels = new LinkedHashMap<>();
    private final Map<String, EdgeLabel> edgeLabels = new LinkedHashMap<>();

    DraftLabels(Schema schema) {
        schema.everyVertexLabel().forEach(this::put);
        schema.everyEdgeLabel().forEach(this::put);
    }

    Collection<VertexLabel> vertexLabels() {
        return vertexLabels.values();
    }

    Collection<EdgeLabel> edgeLabels() {
        return edgeLabels.values();
    }

    /** @return null nếu không có, còn loại đang được dọn thì vẫn trả ra */
    VertexLabel vertexLabel(String name) {
        return vertexLabels.get(name);
    }

    /** @return null nếu không có, còn loại đang được dọn thì vẫn trả ra */
    EdgeLabel edgeLabel(String name) {
        return edgeLabels.get(name);
    }

    boolean hasVertexLabel(String name) {
        VertexLabel label = vertexLabels.get(name);
        return label != null && isAlive(label);
    }

    boolean hasEdgeLabel(String name) {
        EdgeLabel label = edgeLabels.get(name);
        return label != null && isAlive(label);
    }

    void put(Label label) {
        switch (label) {
            case VertexLabel vertex -> vertexLabels.put(vertex.name(), vertex);
            case EdgeLabel edge -> edgeLabels.put(edge.name(), edge);
        }
    }

    /** Bản mới nhất của loại này. */
    Label current(Label label) {
        return label instanceof VertexLabel ? vertexLabels.get(label.name()) : edgeLabels.get(label.name());
    }

    void removeEdgeLabel(String name) {
        edgeLabels.remove(name);
    }

    /** Chỉ bỏ loại đang được dọn: tên cũ có thể đã được dùng lại cho một loại mới. */
    void dropDeleted(Label label) {
        Collection<? extends Label> all = label instanceof VertexLabel ? vertexLabels.values() : edgeLabels.values();
        all.removeIf(other -> other.id() == label.id() && !isAlive(other));
    }

    private Stream<Label> labels() {
        return Stream.concat(vertexLabels.values().stream(), edgeLabels.values().stream());
    }

    List<Label> aliveLabels() {
        return labels().filter(DraftLabels::isAlive).toList();
    }

    Stream<Index> indexes() {
        return labels().flatMap(label -> label.propertyIndexes().stream());
    }

    /** Một loại đang dùng thuộc tính này, kể cả loại đang được dọn. */
    Optional<Label> usingProperty(String property) {
        return labels().filter(label -> label.property(property).isPresent()).findFirst();
    }

    /** Một loại cạnh đang nối vào loại đỉnh này. */
    Optional<EdgeLabel> linkedTo(String vertexLabel) {
        return edgeLabels.values().stream()
                .filter(DraftLabels::isAlive)
                .filter(edge -> vertexLabel.equals(edge.sourceLabel()) || vertexLabel.equals(edge.targetLabel()))
                .findFirst();
    }

    /** Loại có chỉ mục mang tên này. */
    Label owningIndex(String name) {
        for (Label label : aliveLabels()) {
            for (Index index : label.propertyIndexes()) {
                if (index.name().equals(name) && isAlive(index)) {
                    return label;
                }
            }
        }
        throw missing("Không có chỉ mục '%s'", name);
    }

    private Optional<Label> owningIndex(long id) {
        return labels().filter(label -> label.index(id).isPresent()).findFirst();
    }

    void setIndexStatus(long id, Status status) {
        owningIndex(id).ifPresent(label -> {
            List<Index> changed = label.propertyIndexes().stream()
                    .map(index -> index.id() == id ? index.with(status) : index)
                    .toList();
            put(label.with(changed));
        });
    }

    void dropIndex(long id) {
        owningIndex(id).ifPresent(label -> {
            List<Index> rest = label.propertyIndexes().stream()
                    .filter(index -> index.id() != id)
                    .toList();
            put(label.with(rest));
        });
    }

    static boolean isAlive(Label label) {
        return label.status() != Status.DELETING;
    }

    static boolean isAlive(Index index) {
        return index.status() != Status.DELETING;
    }
}

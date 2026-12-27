package vn.graphplatform.graphdata.write;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.olap.OlapProperties;
import vn.graphplatform.graphdata.read.ElementVisibility;
import vn.graphplatform.graphdata.read.VertexReader;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/** Thêm, sửa, gộp, xóa đỉnh. */
public final class VertexWriter {
    private final WriteContext context;
    private final ElementVisibility visibility;
    private boolean keepIds;

    public VertexWriter(WriteContext context) {
        this.context = context;
        this.visibility = context.read().visibility();
    }

    /** Từ đây nhận cả ID đưa vào cho những loại đỉnh mà bình thường tự sinh ID. */
    public void keepIds() {
        keepIds = true;
    }

    private boolean usesGivenId(VertexLabel label, Object id) {
        return switch (label.idStrategy()) {
            case PRIMARY_KEY -> false;
            case AUTOMATIC -> keepIds && id != null;
            case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> true;
        };
    }

    private static Object makeId(VertexLabel label, Map<String, Object> properties) {
        if (label.idStrategy() == IdStrategy.PRIMARY_KEY) {
            return Ids.primary(label, properties);
        }
        return Ids.next();
    }

    public Vertex add(String labelName, Object id, Map<String, ?> values, IfExists rule) {
        VertexLabel label = context.read().schema().vertexLabel(labelName);
        context.permissions().write(label, values);
        Map<String, Object> properties = context.properties().combine(label, Map.of(), values);
        boolean given = usesGivenId(label, id);
        Object vertexId = given ? Ids.parse(label, id) : makeId(label, properties);
        check(given || id == null || id.equals(vertexId), "Loại đỉnh '%s' tự đặt ID, không nhận ID đưa vào", labelName);
        StoredElement old = context.locks().vertex(vertexId);
        while (!given && label.idStrategy() == IdStrategy.AUTOMATIC && old != null) {
            vertexId = Ids.next();
            old = context.locks().vertex(vertexId);
        }
        if (old != null && !visibility.alive(old)) {
            // Đỉnh cũ đã hết hạn nhưng chưa được dọn: bỏ hẳn, để đỉnh mới không thừa hưởng cạnh của nó.
            context.rows().removeVertex(old);
            old = null;
        }
        // Có thật nhưng người này không được xem, nên không nói gì hơn ngoài việc ID đã có chủ.
        if (old != null && !visibility.readable(old.label())) {
            throw conflict("ID '%s' đã được dùng, hãy chọn ID khác", vertexId);
        }
        if (old != null && old.label().id() != label.id()) {
            throw conflict(
                    "Đỉnh '%s' đã có và thuộc loại '%s'", vertexId, old.label().name());
        }
        if (old != null && rule == IfExists.FAIL) {
            throw conflict("Đã có đỉnh '%s'", vertexId);
        }
        if (old != null && rule == IfExists.KEEP) {
            return (Vertex) visibility.show(old);
        }
        VertexLabel whole = context.read().full().vertexLabel(label.id());
        return put(
                old,
                vertexId,
                whole,
                old == null
                        ? context.fresh(label, whole, properties)
                        : context.merger().onto(old, properties));
    }

    public Vertex update(Object id, Map<String, ?> changes) {
        StoredElement old = existing(id);
        return update(old, context.merger().aggregate(old, changes));
    }

    private Vertex update(StoredElement old, Map<String, ?> changes) {
        context.permissions().write(old.label(), changes);
        return put(
                old,
                old.element().id(),
                (VertexLabel) old.label(),
                context.properties().change(old, changes));
    }

    /** @param old đỉnh đang mang ID này, null là chưa có */
    private Vertex put(StoredElement old, Object id, VertexLabel label, Map<String, Object> properties) {
        StoredElement now = new StoredElement(
                new Vertex(id, label.name(), properties),
                label,
                context.expiration().expiry(label, properties));
        context.rows().replace(old, now);
        return (Vertex) visibility.show(now);
    }

    /** Có rồi thì chỉ đụng tới những thuộc tính nằm trong {@code values}. */
    public Vertex merge(String labelName, Object id, Map<String, ?> values, Map<String, Merge> rules) {
        VertexLabel label = context.read().schema().vertexLabel(labelName);
        if (label.idStrategy() == IdStrategy.AUTOMATIC) {
            return add(labelName, id, values, IfExists.REPLACE);
        }
        boolean primary = label.idStrategy() == IdStrategy.PRIMARY_KEY;
        // Thiếu khóa thì để add báo lỗi.
        if (primary && label.primaryKeys().stream().anyMatch(key -> values.get(key) == null)) {
            return add(labelName, id, values, IfExists.REPLACE);
        }
        Object vertexId = primary
                ? VertexReader.id(
                        label, label.primaryKeys().stream().map(values::get).toList())
                : Ids.parse(label, id);
        StoredElement old = context.locks().vertex(vertexId);
        if (!visibility.visible(old) || old.label().id() != label.id()) {
            return add(labelName, id, values, IfExists.REPLACE);
        }
        return update(old, context.merger().merge(old, values, rules));
    }

    /** Ghi thuộc tính OLAP, không đụng tới thuộc tính thường. */
    public Vertex writeOlap(Object id, Map<String, ?> values) {
        StoredElement vertex = existing(id);
        context.permissions().write(vertex.label(), values);
        Schema full = context.read().full();
        values.forEach((name, value) -> {
            PropertyKey key = full.property(name);
            check(full.olap().contains(key), "'%s' là thuộc tính thường, phải ghi cùng với loại của đỉnh", name);
            OlapProperties.write(context.tx(), vertex, key, value);
        });
        return (Vertex) visibility.show(vertex);
    }

    private StoredElement existing(Object id) {
        StoredElement vertex = context.locks().vertex(id);
        if (!visibility.visible(vertex)) {
            throw missing("Không có đỉnh '%s'", id);
        }
        return vertex;
    }

    /** Trả về false nếu không có đỉnh này, hoặc không được xem. */
    public boolean remove(Object id) {
        StoredElement old = context.locks().vertex(id);
        if (old == null) {
            return false;
        }
        if (!visibility.alive(old)) {
            context.rows().removeVertex(old);
            return false;
        }
        if (!visibility.readable(old.label())) {
            return false;
        }
        context.permissions().remove(old);
        context.rows().removeVertex(old);
        return true;
    }

    /** Xóa trước một đợt cạnh của một đỉnh sắp bị xóa. Phải chắc là được xóa đỉnh thì mới đụng tới cạnh. */
    public int removeEdgesBefore(Object id, int limit) {
        StoredElement vertex = context.locks().vertex(id);
        if (!visibility.visible(vertex)) {
            return 0;
        }
        context.permissions().remove(vertex);
        return context.rows().removeEdges(id, limit);
    }

    /** Xóa đỉnh và mọi cạnh của nó nếu nó đã hết hạn. Có thể vừa có người ghi lại nên phải xem lại sau khi giữ lock. */
    public boolean removeExpired(Object id) {
        StoredElement old = context.locks().vertex(id);
        if (old == null || !old.expired(visibility.now())) {
            return false;
        }
        context.rows().removeVertex(old);
        return true;
    }
}

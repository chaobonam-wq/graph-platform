package vn.graphplatform.graphdata.write;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import java.util.function.Function;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.read.ElementVisibility;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;

/** Thêm, sửa, gộp, xóa cạnh. */
public final class EdgeWriter {
    private final WriteContext context;
    private final Schema schema;
    private final ElementVisibility visibility;

    public EdgeWriter(WriteContext context) {
        this.context = context;
        this.schema = context.read().schema();
        this.visibility = context.read().visibility();
    }

    public Edge add(String labelName, Object source, Object target, Map<String, ?> values, IfExists rule) {
        EdgeLabel label = concrete(labelName);
        context.permissions().write(label, values);
        Map<String, Object> properties = context.properties().combine(label, Map.of(), values);
        EdgeId id = id(label, source, target, properties::get);
        context.ends().require(label, id);
        StoredElement old = context.locks().edge(id);
        boolean exists = visibility.visible(old);
        if (exists && rule == IfExists.FAIL) {
            throw conflict("Đã có cạnh '%s'", id);
        }
        if (exists && rule == IfExists.KEEP) {
            return (Edge) visibility.show(old);
        }
        EdgeLabel whole = context.read().full().edgeLabel(label.id());
        return put(
                old,
                id,
                whole,
                exists ? context.merger().onto(old, properties) : context.fresh(label, whole, properties));
    }

    /** ID của cạnh nối hai đỉnh này, với giá trị của các khóa sắp xếp lấy từ {@code values}. */
    public EdgeId id(String labelName, Object source, Object target, Map<String, ?> values) {
        EdgeLabel label = concrete(labelName);
        return id(label, source, target, key -> Values.parse(label.property(key).orElseThrow(), values.get(key)));
    }

    private EdgeLabel concrete(String name) {
        EdgeLabel label = schema.edgeLabel(name);
        check(label.edgelabelType() != EdgeLabel.Type.PARENT, "'%s' là loại cha, hãy chọn một loại con", name);
        return label;
    }

    private EdgeId id(EdgeLabel label, Object source, Object target, Function<String, Object> sortKey) {
        return new EdgeId(
                Ids.parse(schema.vertexLabel(label.sourceLabel()), source),
                context.read().full().parentOf(label),
                label.id(),
                label.sortKeys().stream().map(sortKey).toList(),
                Ids.parse(schema.vertexLabel(label.targetLabel()), target));
    }

    /** @param old cạnh đang nằm ở ID này, null là chưa có */
    private Edge put(StoredElement old, EdgeId id, EdgeLabel label, Map<String, Object> properties) {
        Edge edge = new Edge(id, label.name(), label.sourceLabel(), label.targetLabel(), properties);
        StoredElement now = new StoredElement(edge, label, context.expiration().expiry(label, properties));
        context.rows().replace(old, now);
        return (Edge) visibility.show(now);
    }

    public Edge update(EdgeId id, Map<String, ?> changes) {
        StoredElement old = context.locks().edge(id);
        if (!visibility.visible(old)) {
            throw missing("Không có cạnh '%s'", id);
        }
        return update(old, context.merger().aggregate(old, changes));
    }

    private Edge update(StoredElement old, Map<String, ?> changes) {
        context.permissions().write(old.label(), changes);
        return put(
                old,
                ((Edge) old.element()).id(),
                (EdgeLabel) old.label(),
                context.properties().change(old, changes));
    }

    /** Có rồi thì chỉ đụng tới những thuộc tính nằm trong {@code values}. */
    public Edge merge(String labelName, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules) {
        EdgeLabel label = schema.edgeLabel(labelName);
        // Thiếu khóa sắp xếp thì để add báo lỗi.
        if (label.sortKeys().stream().anyMatch(key -> values.get(key) == null)) {
            return add(labelName, source, target, values, IfExists.REPLACE);
        }
        EdgeId id = id(labelName, source, target, values);
        StoredElement old = context.locks().edge(id);
        return visibility.visible(old)
                ? update(old, context.merger().merge(old, values, rules))
                : add(labelName, source, target, values, IfExists.REPLACE);
    }

    /** Trả về false nếu không có cạnh này, hoặc không được xem. */
    public boolean remove(EdgeId id) {
        StoredElement old = context.locks().edge(id);
        if (old == null) {
            return false;
        }
        boolean alive = visibility.alive(old);
        if (alive && !visibility.readable(old.label())) {
            return false;
        }
        context.permissions().remove(old);
        context.rows().replace(old, null);
        return alive;
    }

    /**
     * Xóa cạnh ở khóa này của bảng OUT nếu nó đã hết hạn. Có thể vừa có người ghi lại nên phải xem lại sau khi giữ
     * lock.
     */
    public boolean removeExpired(byte[] outKey) {
        StoredElement old = context.locks().edgeAt(outKey);
        if (old == null || !old.expired(visibility.now())) {
            return false;
        }
        context.rows().replace(old, null);
        return true;
    }
}

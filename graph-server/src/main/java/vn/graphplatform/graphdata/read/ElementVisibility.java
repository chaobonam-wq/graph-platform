package vn.graphplatform.graphdata.read;

import java.util.Map;
import java.util.Set;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/** Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì. */
public final class ElementVisibility {
    /** Mọi thứ hết hạn trước lúc này đều coi như không còn. */
    private final long now = System.currentTimeMillis();

    private final StoreReader rows;
    private final Schema full;
    private final Schema schema;

    ElementVisibility(StoreReader rows, Schema full, Schema schema) {
        this.rows = rows;
        this.full = full;
        this.schema = schema;
    }

    public long now() {
        return now;
    }

    /** Còn tồn tại, và người này được xem loại của nó. */
    public boolean visible(StoredElement stored) {
        return alive(stored) && readable(stored.label());
    }

    public boolean readable(Label label) {
        return label instanceof EdgeLabel
                ? schema.edgeLabel(label.id()) != null
                : schema.vertexLabel(label.id()) != null;
    }

    /** Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu. */
    public Element show(StoredElement stored) {
        if (schema == full) {
            return stored.element();
        }
        Set<String> hidden = schema.hidden(stored.label());
        if (hidden.isEmpty()) {
            return stored.element();
        }
        Map<String, Object> shown = new ShownProperties(stored.element().properties(), hidden);
        return switch (stored.element()) {
            case Vertex vertex -> new Vertex(vertex.id(), vertex.label(), shown);
            case Edge edge -> new Edge(edge.id(), edge.label(), edge.sourceLabel(), edge.targetLabel(), shown);
        };
    }

    /** Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn. Không xét quyền. */
    public boolean alive(StoredElement stored) {
        if (stored == null || stored.label().status() == Status.DELETING || stored.expired(now)) {
            return false;
        }
        return !(stored.element() instanceof Edge edge)
                || end(edge.source(), edge.sourceLabel()) && end(edge.target(), edge.targetLabel());
    }

    private boolean end(Object id, String label) {
        // Chỉ phải đọc thêm khi loại đỉnh này có thời hạn, vì xóa thường thì cạnh đã mất cùng lúc với đỉnh.
        if (full.vertexLabel(label).ttl() == 0) {
            return true;
        }
        byte[] key = ElementCodec.vertexKey(id);
        byte[] content = rows.get(Table.VERTEX, key);
        return content != null && alive(ElementCodec.vertex(full, key, content));
    }
}

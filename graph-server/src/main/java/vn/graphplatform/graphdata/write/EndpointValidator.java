package vn.graphplatform.graphdata.write;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashMap;
import java.util.Map;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/** Hai đầu của một cạnh phải có sẵn và đúng loại. */
public final class EndpointValidator {
    private final StoreTransaction tx;
    private final ReadContext read;
    /**
     * Những đỉnh giao dịch này đang giữ và đã biết là dùng làm đầu cạnh được: ID → loại. Một đỉnh hay có mặt ở nhiều
     * cạnh.
     */
    private final Map<Object, VertexLabel> known = new HashMap<>();

    EndpointValidator(StoreTransaction tx, ReadContext read) {
        this.tx = tx;
        this.read = read;
    }

    void require(EdgeLabel label, EdgeId id) {
        require("nguồn", read.schema().vertexLabel(label.sourceLabel()), id.source());
        require("đích", read.schema().vertexLabel(label.targetLabel()), id.target());
    }

    /** Giữ đỉnh ở đầu cạnh để không ai xóa được trong lúc đang nối, rồi kiểm tra loại của nó. */
    private void require(String which, VertexLabel label, Object id) {
        VertexLabel before = known.get(id);
        if (before != null && before.id() == label.id()) {
            return;
        }
        byte[] key = ElementCodec.vertexKey(id);
        byte[] content = tx.share(Table.VERTEX, key);
        StoredElement end = content == null ? null : ElementCodec.vertex(read.full(), key, content);
        if (end == null || !read.visibility().visible(end)) {
            throw bad("Không có đỉnh %s '%s'", which, id);
        }
        check(end.label().id() == label.id(), "Đỉnh %s '%s' phải thuộc loại '%s'", which, id, label.name());
        known.put(id, label);
    }

    /** Đỉnh này vừa đổi hoặc vừa bị xóa. */
    void forget(Object id) {
        known.remove(id);
    }

    /** Một phần của giao dịch vừa bị bỏ, và những lock lấy trong phần đó cũng được nhả. */
    public void forgetAll() {
        known.clear();
    }
}

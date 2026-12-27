package vn.graphplatform.graphdata.write;

import static vn.graphplatform.shared.error.DomainException.forbidden;

import java.util.Map;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.graphdata.read.ElementVisibility;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/** Người đang ghi được thêm, sửa, xóa loại nào. */
public final class WritePermissions {
    private final Access access;
    private final Schema schema;
    private final ElementVisibility visibility;

    WritePermissions(ReadContext read) {
        this.access = read.access();
        this.schema = read.schema();
        this.visibility = read.visibility();
    }

    /** @param values những thuộc tính sắp ghi */
    void write(Label label, Map<String, ?> values) {
        if (!allowed(Action.WRITE, label)) {
            throw forbidden("Bạn không có quyền ghi dữ liệu loại '%s'", label.name());
        }
        if (values == null) {
            return;
        }
        for (String name : schema.hidden(label)) {
            if (values.containsKey(name)) {
                throw forbidden(
                        "Bạn không được xem thuộc tính '%s' của loại '%s' nên không sửa được nó", name, label.name());
            }
        }
    }

    /** Thứ mới tạo mà thiếu thuộc tính bắt buộc thì hỏng, còn người này lại không được điền thuộc tính đó. */
    void create(Label whole, Map<String, Object> defaults) {
        for (String name : schema.hidden(whole)) {
            boolean lacking = whole.property(name)
                            .filter(property -> !property.nullable())
                            .isPresent()
                    && !defaults.containsKey(name);
            if (lacking) {
                throw forbidden(
                        "Loại '%s' có thuộc tính bắt buộc mà bạn không được xem, nên bạn không thêm được",
                        whole.name());
            }
        }
    }

    /** Thứ đã hết hạn hoặc đang bị dọn thì ai cũng dọn hộ được. */
    void remove(StoredElement old) {
        if (!visibility.alive(old) || allowed(Action.DELETE, old.label())) {
            return;
        }
        throw visibility.readable(old.label())
                ? forbidden(
                        "Bạn không có quyền xóa dữ liệu loại '%s'", old.label().name())
                : forbidden("Đỉnh này còn nối với dữ liệu mà bạn không có quyền, nên không xóa được");
    }

    private boolean allowed(Action action, Label label) {
        return label instanceof EdgeLabel edge
                ? access.edge(action, edge.name(), edge.parentLabel())
                : access.vertex(action, label.name());
    }
}

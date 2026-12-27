package vn.graphplatform.graphdata.model;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;

/**
 * Những gì phân biệt một cạnh với mọi cạnh khác. Viết thành chữ thì có dạng {@code S1:An>1>1>>S1:Bình}: đỉnh nguồn, số
 * hiệu loại cha, số hiệu loại, khóa sắp xếp, đỉnh đích.
 *
 * @param parent số hiệu loại cha, hoặc chính {@code label} nếu loại này không có cha
 * @param sortKeys giá trị các khóa sắp xếp, rỗng nếu loại này chỉ nối một lần
 */
public record EdgeId(Object source, long parent, long label, List<Object> sortKeys, Object target) {
    @Override
    public String toString() {
        return Ids.join(List.of(Ids.mark(source), "" + parent, "" + label, sortText(), Ids.mark(target)), '>');
    }

    /** Giá trị các khóa sắp xếp, viết liền thành chữ. */
    public String sortText() {
        return Ids.join(sortKeys.stream().map(Values::text).toList(), '!');
    }

    /** Đọc lại chuỗi do {@link #toString} viết ra. */
    public static EdgeId parse(String text, Schema schema) {
        List<String> parts = text == null ? List.of() : Ids.split(text, '>');
        check(parts.size() == 5 && parts.get(2).matches("\\d{1,9}"), "ID cạnh '%s' không đúng dạng", text);
        EdgeLabel label = schema.edgeLabel(Long.parseLong(parts.get(2)));
        check(label != null, "Loại của cạnh '%s' không còn", text);
        List<String> texts =
                label.sortKeys().isEmpty() && parts.get(3).isEmpty() ? List.of() : Ids.split(parts.get(3), '!');
        if (label.sortKeys().size() != texts.size()) {
            throw bad("ID cạnh '%s' không đúng dạng", text);
        }
        List<Object> sortKeys = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            sortKeys.add(Values.parse(label.property(label.sortKeys().get(i)).orElseThrow(), texts.get(i)));
        }
        return new EdgeId(
                Ids.unmark(parts.get(0)), schema.parentOf(label), label.id(), sortKeys, Ids.unmark(parts.get(4)));
    }
}

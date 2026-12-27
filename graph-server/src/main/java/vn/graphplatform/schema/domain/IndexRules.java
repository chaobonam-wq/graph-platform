package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashSet;
import java.util.List;
import vn.graphplatform.schema.domain.SchemaForms.IndexForm;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Luật của một chỉ mục: kiểu nào dùng được với thuộc tính nào, và chỉ mục nào làm thay được chỉ mục khác. */
final class IndexRules {
    private IndexRules() {}

    static void checkForm(Label label, IndexForm form) {
        String name = form.name();
        List<String> fields = form.fields();
        check(form.type() != null, "Chưa chọn kiểu cho chỉ mục '%s'", name);
        check(!isParent(label), "Loại cha không có chỉ mục");
        check(!fields.isEmpty(), "Chỉ mục '%s' chưa có thuộc tính nào", name);
        check(new HashSet<>(fields).size() == fields.size(), "Chỉ mục '%s' có thuộc tính bị lặp", name);
        List<Property> properties =
                fields.stream().map(field -> propertyOf(label, field)).toList();
        check(
                properties.stream().noneMatch(property -> property.dataType() == DataType.BLOB),
                "Chỉ mục '%s' không dùng được thuộc tính kiểu BLOB",
                name);
        checkFieldsFitType(form, properties);
    }

    private static Property propertyOf(Label label, String field) {
        return label.property(field).orElseThrow(() -> bad("Loại '%s' không có thuộc tính '%s'", label.name(), field));
    }

    private static void checkFieldsFitType(IndexForm form, List<Property> properties) {
        String name = form.name();
        int count = properties.size();
        boolean single = properties.stream().allMatch(Property::single);
        DataType last = properties.getLast().dataType();
        switch (form.type()) {
            case SECONDARY ->
                check(single || count == 1, "Chỉ mục '%s': thuộc tính nhiều giá trị phải đứng một mình", name);
            case RANGE ->
                check(
                        count == 1 && single && last.ordered(),
                        "Chỉ mục khoảng '%s' cần đúng một thuộc tính số hoặc ngày, có một giá trị",
                        name);
            case SHARD ->
                check(
                        count > 1 && single && last.ordered(),
                        "Chỉ mục ghép '%s' cần từ hai thuộc tính một giá trị, thuộc tính cuối là số hoặc ngày",
                        name);
            case SEARCH ->
                check(
                        count == 1 && last == DataType.TEXT,
                        "Chỉ mục tìm chữ '%s' cần đúng một thuộc tính kiểu TEXT",
                        name);
            case UNIQUE -> check(single, "Chỉ mục duy nhất '%s' chỉ dùng được thuộc tính một giá trị", name);
        }
    }

    /**
     * Chỉ mục {@code wide} trả lời được mọi câu hỏi mà chỉ mục {@code narrow} trả lời. Tìm theo mấy thuộc tính đầu của
     * một chỉ mục thì vẫn dùng được nó.
     */
    static boolean covers(Index.Type wide, List<String> wideFields, Index.Type narrow, List<String> narrowFields) {
        boolean startsWithNarrow = narrowFields.size() <= wideFields.size()
                && wideFields.subList(0, narrowFields.size()).equals(narrowFields);
        return switch (narrow) {
            case SECONDARY ->
                startsWithNarrow
                        && (wide == Index.Type.SECONDARY || wide == Index.Type.RANGE || wide == Index.Type.SHARD);
            case RANGE, SHARD, SEARCH -> startsWithNarrow && wide == narrow;
            // Ở đây là một lời cam kết chứ không phải để tìm: tên đã không trùng thì tên kèm tuổi cũng không trùng.
            case UNIQUE -> wide == narrow && narrowFields.containsAll(wideFields);
        };
    }

    static boolean isParent(Label label) {
        return label instanceof EdgeLabel edge && edge.edgelabelType() == EdgeLabel.Type.PARENT;
    }
}

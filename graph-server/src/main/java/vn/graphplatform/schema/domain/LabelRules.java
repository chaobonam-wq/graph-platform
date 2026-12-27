package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.HashSet;
import java.util.List;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/** Luật của một loại đỉnh hoặc loại cạnh mà chỉ cần biết những thuộc tính loại đó dùng. */
final class LabelRules {
    private LabelRules() {}

    static void checkPrimaryKeys(VertexForm form, List<Property> properties) {
        String name = form.name();
        List<String> keys = form.primaryKeys();
        check(form.idStrategy() != null, "Chưa chọn cách đặt ID cho loại đỉnh '%s'", name);
        if (form.idStrategy() == IdStrategy.PRIMARY_KEY) {
            check(!keys.isEmpty(), "Loại đỉnh '%s' đặt ID theo khóa chính nên phải có ít nhất một khóa chính", name);
            checkKeys("Khóa chính", keys, properties);
        } else {
            check(keys.isEmpty(), "Loại đỉnh '%s' không đặt ID theo khóa chính nên không có khóa chính", name);
        }
    }

    static void checkSortKeys(EdgeForm form, List<Property> properties) {
        String name = form.name();
        List<String> keys = form.sortKeys();
        if (form.linkMultiTimes()) {
            check(!keys.isEmpty(), "Muốn nối nhiều lần giữa hai đỉnh thì loại cạnh '%s' phải có khóa sắp xếp", name);
            checkKeys("Khóa sắp xếp", keys, properties);
        } else {
            check(keys.isEmpty(), "Loại cạnh '%s' chỉ nối một lần nên không có khóa sắp xếp", name);
        }
    }

    /** Loại cha chỉ là cái tên chung cho các loại con, nên không mang gì của riêng mình. */
    static void checkParentIsBare(EdgeForm form) {
        boolean noEnds = form.sourceLabel() == null && form.targetLabel() == null;
        boolean noFields = form.properties().isEmpty()
                && form.sortKeys().isEmpty()
                && form.propertyIndexes().isEmpty();
        check(
                noEnds && noFields && !form.linkMultiTimes() && form.ttl() == 0,
                "Loại cha '%s' chỉ để gom các loại con, không có đầu, thuộc tính hay chỉ mục",
                form.name());
    }

    /** Khóa chính và khóa sắp xếp được ghép vào ID, nên phải luôn có và chỉ có một giá trị. */
    private static void checkKeys(String what, List<String> keys, List<Property> properties) {
        check(new HashSet<>(keys).size() == keys.size(), "%s bị lặp", what);
        for (String key : keys) {
            Property property = properties.stream()
                    .filter(candidate -> candidate.name().equals(key))
                    .findFirst()
                    .orElseThrow(() -> bad("%s '%s' không nằm trong các thuộc tính của loại này", what, key));
            check(!property.nullable(), "%s '%s' phải là thuộc tính bắt buộc", what, key);
            check(
                    property.single() && property.dataType() != DataType.BLOB,
                    "%s '%s' phải là thuộc tính một giá trị và không phải BLOB",
                    what,
                    key);
        }
    }

    /** @param startTime tên thuộc tính ngày làm mốc tính thời hạn, hoặc null nếu tính từ lúc ghi */
    static void checkTtl(long ttl, String startTime, List<Property> properties) {
        check(ttl >= 0, "Thời hạn sống không được là số âm");
        if (startTime == null) {
            return;
        }
        check(ttl > 0, "Có mốc tính thời hạn thì phải có thời hạn");
        boolean isDate = properties.stream()
                .filter(property -> property.name().equals(startTime))
                .anyMatch(property -> property.dataType() == DataType.DATE && property.single());
        check(isDate, "Mốc tính thời hạn '%s' phải là thuộc tính kiểu DATE, một giá trị, của loại này", startTime);
    }
}

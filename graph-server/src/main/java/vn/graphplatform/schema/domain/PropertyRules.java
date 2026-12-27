package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Map;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.schema.model.Values;

/** Luật của một thuộc tính mà chỉ nhìn lời khai báo là biết đúng hay sai, không cần biết trong schema còn gì khác. */
final class PropertyRules {
    private PropertyRules() {}

    static void checkForm(PropertyForm form) {
        checkAggregate(form);
        checkOlap(form);
        checkDefaultValue(form.name(), form.dataType(), form.cardinality(), form.userData());
    }

    /** Cách gộp giá trị phải hợp với kiểu dữ liệu và với số giá trị được chứa. */
    private static void checkAggregate(PropertyForm form) {
        AggregateType aggregate = form.aggregateType();
        if (aggregate == null || aggregate == AggregateType.NONE) {
            return;
        }
        DataType type = form.dataType();
        Cardinality needed = switch (aggregate) {
            case SET -> Cardinality.SET;
            case LIST -> Cardinality.LIST;
            default -> Cardinality.SINGLE;
        };
        boolean typeFits = switch (aggregate) {
            case MAX, MIN -> type.ordered();
            case SUM -> type.number();
            default -> true;
        };
        check(
                form.cardinality() == needed && typeFits,
                "Thuộc tính '%s' kiểu %s không gộp theo cách %s được",
                form.name(),
                type,
                aggregate);
    }

    private static void checkOlap(PropertyForm form) {
        if (form.writeType() == WriteType.OLTP) {
            return;
        }
        String name = form.name();
        check(
                form.aggregateType() == null || form.aggregateType() == AggregateType.NONE,
                "Thuộc tính OLAP '%s' không gộp giá trị được",
                name);
        check(
                form.userData() == null || !form.userData().containsKey(PropertyKey.DEFAULT),
                "Thuộc tính OLAP '%s' không có giá trị mặc định",
                name);
        check(
                form.writeType() != WriteType.OLAP_RANGE || form.dataType().ordered(),
                "Thuộc tính '%s' kiểu %s không có thứ tự lớn nhỏ, không tìm theo khoảng được",
                name,
                form.dataType());
        boolean indexable = form.cardinality() == Cardinality.SINGLE && form.dataType() != DataType.BLOB;
        check(
                form.writeType() == WriteType.OLAP_COMMON || indexable,
                "Thuộc tính '%s' có nhiều giá trị hoặc là dữ liệu nhị phân thì chỉ khai báo kiểu OLAP_COMMON được",
                name);
    }

    /** Giá trị mặc định sai kiểu thì báo ngay lúc khai báo, chứ không đợi tới lúc đọc đỉnh. */
    static void checkDefaultValue(String name, DataType type, Cardinality cardinality, Map<String, Object> userData) {
        if (userData == null) {
            return;
        }
        Property property = new Property(name, true, type, cardinality);
        Values.parse(property, userData.get(PropertyKey.DEFAULT));
    }
}

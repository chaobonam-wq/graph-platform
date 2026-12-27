package vn.graphplatform.graphdata.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Gộp giá trị mới vào giá trị đang có của một thuộc tính. */
public enum Merge {
    /** Lấy giá trị mới. */
    OVERRIDE,
    /** Cộng dồn. */
    SUM,
    /** Giữ giá trị lớn hơn. */
    BIGGER,
    /** Giữ giá trị nhỏ hơn. */
    SMALLER,
    /** Danh sách: gộp lại, bỏ phần tử trùng. */
    UNION,
    /** Danh sách: chỉ giữ phần tử có ở cả hai bên. */
    INTERSECTION,
    /** Danh sách: nối thêm vào cuối. */
    APPEND,
    /** Danh sách: bỏ đi những phần tử có trong giá trị mới. */
    ELIMINATE;

    /** Cách gộp này có dùng được với thuộc tính này không. */
    public boolean fits(Property property) {
        DataType type = property.dataType();
        return switch (this) {
            case OVERRIDE -> true;
            case SUM ->
                property.single()
                        && switch (type) {
                            case BYTE, INT, LONG, FLOAT, DOUBLE -> true;
                            default -> false;
                        };
            case BIGGER, SMALLER -> property.single() && type != DataType.BLOB;
            case UNION, INTERSECTION, APPEND, ELIMINATE -> !property.single();
        };
    }

    /** Chạy lại lần nữa với cùng dữ liệu thì ra kết quả khác. */
    public boolean adds() {
        return this == SUM || this == APPEND;
    }

    /** Hai giá trị đều đã đúng kiểu và không trống. Số cộng lại vượt khoảng của kiểu thì lúc ghi sẽ báo lỗi. */
    public Object apply(Object before, Object after) {
        return switch (this) {
            case OVERRIDE -> after;
            case SUM ->
                before instanceof Double || before instanceof Float
                        ? (Object) (((Number) before).doubleValue() + ((Number) after).doubleValue())
                        : new BigDecimal(before.toString()).add(new BigDecimal(after.toString()));
            case BIGGER -> compare(before, after) >= 0 ? before : after;
            case SMALLER -> compare(before, after) <= 0 ? before : after;
            case UNION -> {
                LinkedHashSet<Object> all = new LinkedHashSet<>((List<?>) before);
                all.addAll((List<?>) after);
                yield new ArrayList<>(all);
            }
            case INTERSECTION ->
                ((List<?>) before).stream().filter(((List<?>) after)::contains).toList();
            case APPEND -> {
                List<Object> all = new ArrayList<>((List<?>) before);
                all.addAll((List<?>) after);
                yield all;
            }
            case ELIMINATE ->
                ((List<?>) before)
                        .stream()
                                .filter(item -> !((List<?>) after).contains(item))
                                .toList();
        };
    }

    @SuppressWarnings("unchecked")
    private static int compare(Object before, Object after) {
        return ((Comparable<Object>) before).compareTo(after);
    }
}

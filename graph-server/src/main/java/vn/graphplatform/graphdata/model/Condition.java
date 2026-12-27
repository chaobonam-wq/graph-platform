package vn.graphplatform.graphdata.model;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.shared.text.WordTokenizer;

/** Một điều kiện về thuộc tính. Đỉnh hoặc cạnh không có thuộc tính đó thì không bao giờ khớp. */
public record Condition(String property, Operator operator, Object value) {
    /** Đổi giá trị cần so về đúng kiểu của thuộc tính, để so được và tìm được trong chỉ mục. */
    public Condition typed(Property key) {
        check(value != null, "Điều kiện về '%s' chưa có giá trị", property);
        check(
                operator == Operator.CONTAINS || operator == Operator.SEARCH || key.single(),
                "Thuộc tính '%s' có nhiều giá trị, chỉ hỏi được là có chứa hay không",
                property);
        Object typed = switch (operator) {
            case IN ->
                ((Collection<?>) value)
                        .stream()
                                .map(item -> Values.parse(property, key.dataType(), item))
                                .distinct()
                                .toList();
            case OUTSIDE ->
                ((List<?>) value)
                        .stream()
                                .map(item -> Values.parse(property, key.dataType(), item))
                                .toList();
            case SEARCH -> List.copyOf(WordTokenizer.of(value));
            default -> Values.parse(property, key.dataType(), value);
        };
        return new Condition(property, operator, typed);
    }

    public boolean matches(Element element) {
        Object actual = element.properties().get(property);
        if (actual == null) {
            return false;
        }
        return switch (operator) {
            case EQ -> Objects.deepEquals(actual, value);
            case NEQ -> !Objects.deepEquals(actual, value);
            case GT -> compare(actual, value) > 0;
            case GTE -> compare(actual, value) >= 0;
            case LT -> compare(actual, value) < 0;
            case LTE -> compare(actual, value) <= 0;
            case OUTSIDE ->
                compare(actual, ((List<?>) value).getFirst()) < 0 || compare(actual, ((List<?>) value).getLast()) > 0;
            case IN -> ((Collection<?>) value).contains(actual);
            case CONTAINS -> actual instanceof Collection<?> items && items.contains(value);
            case SEARCH ->
                !((Collection<?>) value).isEmpty() && WordTokenizer.of(actual).containsAll((Collection<?>) value);
        };
    }

    @SuppressWarnings("unchecked")
    private int compare(Object actual, Object value) {
        check(actual instanceof Comparable, "Thuộc tính '%s' không so sánh lớn nhỏ được", property);
        return ((Comparable<Object>) actual).compareTo(value);
    }
}

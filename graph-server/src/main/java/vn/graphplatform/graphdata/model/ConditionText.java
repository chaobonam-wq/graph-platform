package vn.graphplatform.graphdata.model;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;

/**
 * Cách viết điều kiện trong JSON, giống của HugeGraph: một giá trị là phải bằng giá trị đó, một mảng là bằng một trong
 * các giá trị, còn chữ như {@code P.gt(10)} hay {@code P.within("a", "b")} là một phép so.
 */
public final class ConditionText {
    private static final String CALL = "P.";
    private static final Pattern PREDICATE = Pattern.compile("P\\.([a-z]+)\\((.*)\\)", Pattern.DOTALL);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ConditionText() {}

    /**
     * Các giá trị trong điều kiện chưa được đổi về kiểu của thuộc tính, xem {@link Condition#typed}.
     *
     * @param plain chữ nào cũng chỉ là chữ, kể cả khi bắt đầu bằng {@code P.}
     */
    public static List<Condition> read(PropertyKey key, Object written, boolean plain) {
        check(written != null, "Điều kiện về '%s' chưa có giá trị", key.name());
        if (!plain && written instanceof String text && text.startsWith(CALL)) {
            return predicate(key, text);
        }
        boolean single = key.cardinality() == Cardinality.SINGLE;
        if (!(written instanceof Collection<?> items)) {
            return List.of(new Condition(key.name(), single ? Operator.EQ : Operator.CONTAINS, written));
        }
        if (single) {
            return List.of(new Condition(key.name(), Operator.IN, items));
        }
        return items.stream()
                .map(item -> new Condition(key.name(), Operator.CONTAINS, item))
                .toList();
    }

    private static List<Condition> predicate(PropertyKey key, String text) {
        Matcher call = PREDICATE.matcher(text);
        check(
                call.matches(),
                "Không hiểu phép so '%s'. Hãy viết như P.gt(10); muốn tìm đúng chữ này thì viết P.eq(\"%s\")",
                text,
                text);
        List<Object> values = arguments(call.group(2));
        return switch (call.group(1)) {
            case "eq" -> one(key, Operator.EQ, values);
            case "neq" -> one(key, Operator.NEQ, values);
            case "lt" -> one(key, Operator.LT, values);
            case "lte" -> one(key, Operator.LTE, values);
            case "gt" -> one(key, Operator.GT, values);
            case "gte" -> one(key, Operator.GTE, values);
            case "contains" -> one(key, Operator.CONTAINS, values);
            case "textcontains" -> one(key, Operator.SEARCH, values);
            case "between" -> range(key, Operator.GTE, values);
            case "inside" -> range(key, Operator.GT, values);
            case "outside" -> {
                checkCount(key, values, 2);
                yield List.of(new Condition(key.name(), Operator.OUTSIDE, values));
            }
            case "within" -> List.of(new Condition(key.name(), Operator.IN, values));
            default -> throw bad("Không có phép so 'P.%s'", call.group(1));
        };
    }

    private static List<Condition> one(PropertyKey key, Operator operator, List<Object> values) {
        checkCount(key, values, 1);
        return List.of(new Condition(key.name(), operator, values.getFirst()));
    }

    /** Khoảng từ giá trị thứ nhất tới trước giá trị thứ hai. */
    private static List<Condition> range(PropertyKey key, Operator lower, List<Object> values) {
        checkCount(key, values, 2);
        return List.of(
                new Condition(key.name(), lower, values.getFirst()),
                new Condition(key.name(), Operator.LT, values.getLast()));
    }

    private static void checkCount(PropertyKey key, List<Object> values, int count) {
        check(values.size() == count, "Phép so về '%s' cần %d giá trị nhưng có %d", key.name(), count, values.size());
    }

    /** Các giá trị trong ngoặc, viết kiểu JSON. Ngày giờ thì để trong ngoặc kép hay không cũng được. */
    private static List<Object> arguments(String text) {
        try {
            return JSON.readValue(
                    "[" + text + "]", JSON.getTypeFactory().constructCollectionType(List.class, Object.class));
        } catch (JacksonException e) {
            return Arrays.stream(text.split(",")).<Object>map(String::strip).toList();
        }
    }
}

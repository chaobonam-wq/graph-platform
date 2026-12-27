package vn.graphplatform.query.cypher.value;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Values;

/**
 * Quy tắc của Cypher về giá trị. Trong câu chỉ có: null, Boolean, Long, Double, String, LocalDateTime, UUID, byte[],
 * List, Map, {@link Node}, {@link Relationship} và {@link Path}. Phép so sánh có null thì kết quả cũng là null, tức là
 * "không biết".
 */
public final class CypherValues {
    /** Danh sách hoặc chuỗi dài nhất mà một câu được tạo ra. */
    public static final int LONGEST = 1_000_000;

    private CypherValues() {}

    /** Giá trị này phải là danh sách. Null thì coi như danh sách rỗng. */
    public static List<?> list(Object value) {
        return switch (value) {
            case null -> List.of();
            case List<?> items -> items;
            default -> throw bad("Cần một danh sách, nhưng lại nhận được %s", describe(value));
        };
    }

    /** Đổi giá trị đang lưu hoặc được gửi lên về kiểu của Cypher, vốn chỉ có một kiểu số nguyên và một kiểu số thực. */
    public static Object of(Object stored) {
        return switch (stored) {
            case Integer _, Short _, Byte _ -> ((Number) stored).longValue();
            // Đổi qua chữ, nếu không 1.1 sẽ thành 1.100000023841858.
            case Float number -> Double.valueOf(number.toString());
            case BigInteger number -> throw bad("Số %s quá lớn", number);
            case List<?> items -> items.stream().map(CypherValues::of).toList();
            case Map<?, ?> entries -> {
                Map<Object, Object> changed = new LinkedHashMap<>();
                entries.forEach((key, value) -> changed.put(key, of(value)));
                yield changed;
            }
            case null, default -> stored;
        };
    }

    public static Boolean equal(Object a, Object b) {
        if (a == null || b == null) {
            return null;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return compareNumbers(x, y) == 0;
        }
        if (a instanceof LocalDateTime || b instanceof LocalDateTime) {
            return date(a) != null && Objects.equals(date(a), date(b));
        }
        if (a instanceof UUID || b instanceof UUID) {
            return a.toString().equalsIgnoreCase(b.toString());
        }
        if (a instanceof List<?> x && b instanceof List<?> y) {
            if (x.size() != y.size()) {
                return false;
            }
            Boolean all = true;
            Iterator<?> other = y.iterator();
            for (Object item : x) {
                Boolean same = equal(item, other.next());
                if (Boolean.FALSE.equals(same)) {
                    return false;
                }
                if (same == null) {
                    all = null;
                }
            }
            return all;
        }
        if (a instanceof Map<?, ?> x && b instanceof Map<?, ?> y) {
            if (!x.keySet().equals(y.keySet())) {
                return false;
            }
            Boolean all = true;
            for (Map.Entry<?, ?> entry : x.entrySet()) {
                Boolean same = equal(entry.getValue(), y.get(entry.getKey()));
                if (Boolean.FALSE.equals(same)) {
                    return false;
                }
                if (same == null) {
                    all = null;
                }
            }
            return all;
        }
        return Objects.deepEquals(a, b);
    }

    /** Âm, 0 hay dương như thường lệ, hoặc null nếu hai giá trị này không so lớn nhỏ được với nhau. */
    public static Integer compare(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) {
            return Double.isNaN(x.doubleValue()) || Double.isNaN(y.doubleValue()) ? null : compareNumbers(x, y);
        }
        if (a instanceof String x && b instanceof String y) {
            return x.compareTo(y);
        }
        if (a instanceof Boolean x && b instanceof Boolean y) {
            return x.compareTo(y);
        }
        if (a instanceof LocalDateTime || b instanceof LocalDateTime) {
            LocalDateTime x = date(a);
            LocalDateTime y = date(b);
            return x == null || y == null ? null : x.compareTo(y);
        }
        return null;
    }

    /** Thứ tự dùng cho ORDER BY, min và max: giá trị nào cũng so được với nhau, và null luôn đứng cuối. */
    public static final Comparator<Object> ORDER = CypherValues::order;

    private static int order(Object a, Object b) {
        int kinds = Integer.compare(kind(a), kind(b));
        if (kinds != 0) {
            return kinds;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return compareNumbers(x, y);
        }
        if (a instanceof List<?> x && b instanceof List<?> y) {
            Iterator<?> other = y.iterator();
            for (Object item : x) {
                if (!other.hasNext()) {
                    return 1;
                }
                int one = order(item, other.next());
                if (one != 0) {
                    return one;
                }
            }
            return other.hasNext() ? -1 : 0;
        }
        Integer simple = compare(a, b);
        return simple != null ? simple : text(a).compareTo(text(b));
    }

    private static int kind(Object value) {
        return switch (value) {
            case Map<?, ?> _ -> 0;
            case Node _ -> 1;
            case Relationship _ -> 2;
            case List<?> _ -> 3;
            case Path _ -> 4;
            case LocalDateTime _ -> 5;
            case String _, UUID _ -> 6;
            case Boolean _ -> 7;
            case Number _ -> 8;
            case null -> 10;
            default -> 9;
        };
    }

    /**
     * Đổi giá trị thành khóa dùng được trong HashMap, sao cho hai giá trị coi là một thì khóa bằng nhau, ví dụ 1 và
     * 1.0.
     */
    public static Object key(Object value) {
        return switch (value) {
            case Double number when number == Math.rint(number) && Math.abs(number) < 1L << 53 -> number.longValue();
            case byte[] bytes -> List.of("bytes", Values.show(bytes));
            case List<?> items -> items.stream().map(CypherValues::key).toList();
            case Map<?, ?> map -> {
                Map<Object, Object> keys = new HashMap<>();
                map.forEach((name, item) -> keys.put(name, key(item)));
                yield keys;
            }
            case null, default -> value;
        };
    }

    private static int compareNumbers(Number a, Number b) {
        if (a instanceof Long x && b instanceof Long y) {
            return x.compareTo(y);
        }
        double x = a.doubleValue();
        double y = b.doubleValue();
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            return Double.compare(x, y);
        }
        // So chính xác, vì số nguyên lớn đổi sang double sẽ bị làm tròn.
        return new BigDecimal(a.toString()).compareTo(new BigDecimal(b.toString()));
    }

    /** Ngày giờ viết dưới dạng chữ cũng so được với thuộc tính ngày giờ. */
    public static LocalDateTime date(Object value) {
        return switch (value) {
            case LocalDateTime time -> time;
            case String text -> (LocalDateTime) Values.parse("ngày giờ", DataType.DATE, text);
            case null, default -> null;
        };
    }

    /** Dạng chữ của một giá trị. */
    public static String text(Object value) {
        return switch (value) {
            case Node node -> String.valueOf(Values.show(node.id()));
            case Relationship relationship -> relationship.id().toString();
            case Path path ->
                path.steps().stream().map(CypherValues::text).toList().toString();
            case null, default -> String.valueOf(Values.show(value));
        };
    }

    /** Mô tả ngắn một giá trị, để viết câu báo lỗi. */
    public static String describe(Object value) {
        String kind = switch (value) {
            case null -> "null";
            case Node _ -> "đỉnh";
            case Relationship _ -> "cạnh";
            case Path _ -> "đường đi";
            case List<?> _ -> "danh sách";
            case Map<?, ?> _ -> "Map";
            case String text -> "'" + (text.length() > 40 ? text.substring(0, 40) + "…" : text) + "'";
            default -> text(value);
        };
        return kind;
    }

    public static Boolean truth(Object value) {
        if (value == null || value instanceof Boolean) {
            return (Boolean) value;
        }
        throw bad("Chỗ này cần đúng hoặc sai, nhưng lại nhận được %s", describe(value));
    }
}

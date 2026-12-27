package vn.graphplatform.schema.model;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.shared.error.DomainException;

/** Đổi giá trị thuộc tính giữa JSON và Java. */
public final class Values {
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS");
    /** Có hoặc không có phần giờ, có hoặc không có phần nghìn giây. Số nhỏ hơn 10 viết một hay hai chữ số cũng được. */
    private static final DateTimeFormatter READ = new DateTimeFormatterBuilder()
            .appendPattern("uuuu-M-d")
            .optionalStart()
            .appendPattern("[ ]['T']H:m:s")
            .appendFraction(ChronoField.MILLI_OF_SECOND, 0, 3, true)
            .optionalEnd()
            .parseDefaulting(ChronoField.HOUR_OF_DAY, 0)
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    private Values() {}

    /**
     * Bản chép không sửa được, giữ đúng thứ tự. Schema được nhiều luồng dùng chung nên không phần nào của nó được phép
     * đổi.
     */
    static Map<String, Object> fixed(Map<String, Object> values) {
        return values == null || values.isEmpty() ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    static <T> List<T> fixed(List<T> items) {
        return items == null ? List.of() : List.copyOf(items);
    }

    /** Giá trị đúng kiểu của thuộc tính, hoặc null nếu {@code raw} là trống. */
    public static Object parse(Property property, Object raw) {
        if (raw == null || raw.equals("") && !(property.single() && property.dataType() == DataType.TEXT)) {
            return null;
        }
        if (property.single()) {
            return parse(property.name(), property.dataType(), raw);
        }
        Collection<Object> parsed =
                property.cardinality() == Cardinality.SET ? new LinkedHashSet<>() : new ArrayList<>();
        for (Object item : itemsOf(raw)) {
            if (item == null) {
                throw bad("Thuộc tính '%s' có phần tử trống", property.name());
            }
            parsed.add(parse(property.name(), property.dataType(), item));
        }
        return parsed.isEmpty() ? null : List.copyOf(parsed);
    }

    /** Ô nhập trên màn hình và file CSV chỉ có chữ, nên nhiều giá trị được viết cách nhau bằng dấu phẩy. */
    private static Collection<?> itemsOf(Object raw) {
        if (raw instanceof String text) {
            return Arrays.stream(text.split(",")).map(String::strip).toList();
        }
        return raw instanceof Collection<?> collection ? collection : List.of(raw);
    }

    /** Giá trị đúng kiểu {@code type}. {@code name} chỉ để viết câu báo lỗi. */
    public static Object parse(String name, DataType type, Object raw) {
        try {
            return switch (type) {
                case TEXT -> (String) raw;
                case BOOLEAN -> raw instanceof Boolean flag ? flag : flag((String) raw);
                case BYTE -> (byte) whole(raw, Byte.MIN_VALUE, Byte.MAX_VALUE);
                case INT -> (int) whole(raw, Integer.MIN_VALUE, Integer.MAX_VALUE);
                case LONG -> whole(raw, Long.MIN_VALUE, Long.MAX_VALUE);
                case FLOAT -> (float) real(raw, Float.MAX_VALUE);
                case DOUBLE -> real(raw, Double.MAX_VALUE);
                case DATE -> date(raw);
                case UUID -> raw instanceof UUID id ? id : uuid((String) raw);
                case BLOB ->
                    raw instanceof byte[] bytes ? bytes : Base64.getDecoder().decode((String) raw);
            };
        } catch (ArithmeticException e) {
            throw bad("'%s': %s nằm ngoài khoảng của kiểu %s", name, raw, type);
        } catch (ClassCastException | IllegalArgumentException | DateTimeParseException e) {
            throw wrong(name, type, raw);
        }
    }

    private static boolean flag(String text) {
        return switch (text) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }

    private static LocalDateTime date(Object raw) {
        return switch (raw) {
            case LocalDateTime time -> time.truncatedTo(ChronoUnit.MILLIS);
            case LocalDate day -> day.atStartOfDay();
            default -> LocalDateTime.parse((String) raw, READ);
        };
    }

    /** Dạng trả ra JSON. */
    public static Object show(Object value) {
        return switch (value) {
            case LocalDateTime time -> SHOWN.format(time);
            case UUID id -> id.toString();
            case byte[] bytes -> Base64.getEncoder().encodeToString(bytes);
            case List<?> items -> items.stream().map(Values::show).toList();
            case null, default -> value;
        };
    }

    /** Dạng chữ, dùng trong ID. */
    public static String text(Object value) {
        return String.valueOf(show(value));
    }

    private static DomainException wrong(String name, DataType type, Object raw) {
        String shown = raw.toString();
        return bad(
                "'%s' phải là %s, nhưng nhận được '%s'",
                name, words(type), shown.length() > 50 ? shown.substring(0, 50) + "…" : shown);
    }

    /** Người nhập dữ liệu chưa chắc biết INT hay DATE là gì. */
    private static String words(DataType type) {
        return switch (type) {
            case TEXT -> "chữ (TEXT)";
            case BOOLEAN -> "true hoặc false (BOOLEAN)";
            case BYTE -> "số nguyên từ -128 tới 127 (BYTE)";
            case INT -> "số nguyên không quá 2,1 tỷ (INT)";
            case LONG -> "số nguyên (LONG)";
            case FLOAT, DOUBLE -> "số (" + type + ")";
            case DATE -> "ngày, viết như 2026-01-31 (DATE)";
            case UUID -> "mã UUID";
            case BLOB -> "dữ liệu viết bằng base64 (BLOB)";
            default -> type.name();
        };
    }

    /** Số nguyên trong khoảng cho phép. Có phần lẻ hoặc vượt khoảng thì báo lỗi chứ không cắt bớt. */
    private static long whole(Object raw, long least, long most) {
        BigDecimal number = decimal(raw);
        // So sánh trước, vì đổi một số như 1e999999999 thành số nguyên sẽ ngốn hết bộ nhớ.
        if (number.compareTo(BigDecimal.valueOf(least)) < 0 || number.compareTo(BigDecimal.valueOf(most)) > 0) {
            throw new ArithmeticException();
        }
        if (number.signum() != 0 && number.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException();
        }
        return number.longValue();
    }

    private static double real(Object raw, double most) {
        double number = raw instanceof Double || raw instanceof Float
                ? ((Number) raw).doubleValue()
                : decimal(raw).doubleValue();
        if (!(Math.abs(number) <= most)) {
            throw new ArithmeticException();
        }
        // Cộng 0 để -0.0 thành 0.0, nếu không hai số bằng nhau lại bị coi là khác nhau.
        return number + 0.0;
    }

    private static BigDecimal decimal(Object raw) {
        if (raw instanceof Number || raw instanceof String) {
            return new BigDecimal(raw.toString().strip());
        }
        throw new IllegalArgumentException();
    }

    private static UUID uuid(String text) {
        UUID id = UUID.fromString(text);
        // UUID.fromString nhận cả chuỗi thiếu số, ví dụ "1-1-1-1-1".
        if (!id.toString().equalsIgnoreCase(text)) {
            throw new IllegalArgumentException();
        }
        return id;
    }
}

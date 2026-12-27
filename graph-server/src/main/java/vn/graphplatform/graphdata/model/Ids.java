package vn.graphplatform.graphdata.model;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.schema.model.VertexLabel;

/** Tạo và đọc ID. */
public final class Ids {
    private static final int LONGEST = 512;
    private static final char ESCAPE = '`';
    private static final long START = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
    private static final AtomicLong LAST = new AtomicLong();

    private Ids() {}

    /**
     * Số tự sinh, luôn tăng. 41 bit đầu là thời gian nên không cần nhớ đã cấp tới đâu; tổng cộng 53 bit để JavaScript
     * đọc được chính xác.
     */
    public static long next() {
        long now = (System.currentTimeMillis() - START) << 12;
        return LAST.updateAndGet(last -> Math.max(last + 1, now));
    }

    /** Từ giờ chỉ cấp những số lớn hơn mọi số đã cấp tới thời điểm này, tính bằng mili giây. */
    public static void after(long time) {
        // Cấp dồn dập thì số chạy trước đồng hồ một chút, nên cộng thêm một giây.
        LAST.accumulateAndGet((time + 1_000 - START) << 12, Math::max);
    }

    /** ID của đỉnh đặt theo khóa chính, ví dụ {@code 1:An}. */
    public static String primary(VertexLabel label, Map<String, Object> properties) {
        List<String> values = label.primaryKeys().stream()
                .map(properties::get)
                .map(Values::text)
                .toList();
        check(values.stream().noneMatch(String::isBlank), "Khóa chính của loại '%s' không được để trống", label.name());
        // Một khóa thì để nguyên cho dễ đọc; nhiều khóa thì phải phân biệt được 'a!b' + 'c' với 'a' + 'b!c'.
        String id = label.id() + ":" + (values.size() == 1 ? values.getFirst() : join(values, '!'));
        check(id.length() <= LONGEST, "ID dài quá %d ký tự", LONGEST);
        return id;
    }

    /** ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng. */
    public static Object parse(VertexLabel label, Object id) {
        check(id != null && !id.toString().isBlank(), "Chưa có ID của đỉnh loại '%s'", label.name());
        Object parsed = switch (label.idStrategy()) {
            case PRIMARY_KEY, CUSTOMIZE_STRING -> id.toString();
            case AUTOMATIC, CUSTOMIZE_NUMBER -> Values.parse("ID", DataType.LONG, id);
            case CUSTOMIZE_UUID -> Values.parse("ID", DataType.UUID, id);
        };
        check(id.toString().length() <= LONGEST, "ID dài quá %d ký tự", LONGEST);
        return parsed;
    }

    /** Thêm một chữ ở đầu để biết ID là chữ, số hay UUID. */
    static String mark(Object id) {
        return switch (id) {
            case Long number -> "L" + number;
            case UUID uuid -> "U" + uuid;
            default -> "S" + id;
        };
    }

    static Object unmark(String text) {
        check(text.length() > 1, "ID đỉnh '%s' không đúng dạng", text);
        String id = text.substring(1);
        return switch (text.charAt(0)) {
            case 'S' -> id;
            case 'L' -> Values.parse("ID", DataType.LONG, id);
            case 'U' -> Values.parse("ID", DataType.UUID, id);
            default -> throw bad("ID đỉnh '%s' không đúng dạng", text);
        };
    }

    /** Nối các phần lại. Dấu ngăn nằm trong một phần thì được đánh dấu để {@link #split} tách lại đúng. */
    static String join(List<String> parts, char separator) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(separator);
            }
            for (char c : parts.get(i).toCharArray()) {
                if (c == separator || c == ESCAPE) {
                    out.append(ESCAPE);
                }
                out.append(c);
            }
        }
        return out.toString();
    }

    static List<String> split(String text, char separator) {
        List<String> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ESCAPE && i + 1 < text.length()) {
                part.append(text.charAt(++i));
            } else if (c == separator) {
                parts.add(part.toString());
                part.setLength(0);
            } else {
                part.append(c);
            }
        }
        parts.add(part.toString());
        return parts;
    }
}

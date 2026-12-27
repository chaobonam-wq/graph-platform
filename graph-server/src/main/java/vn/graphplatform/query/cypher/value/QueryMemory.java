package vn.graphplatform.query.cypher.value;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import vn.graphplatform.query.model.Path;

/**
 * Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ. Đơn vị là một dòng, chừng
 * 100 byte. Có hai phần: những gì một bước phải giữ lại ({@link #keep}), ví dụ để sắp xếp; và những danh sách, chữ dài
 * vừa tạo ra ({@link #made}), được bỏ đi khi làm xong dòng đang đứng.
 */
public final class QueryMemory {
    /** Tám câu cùng chạy hết phần thì chiếm chừng một nửa bộ nhớ. Máy chủ ít bộ nhớ thì phần của mỗi câu nhỏ đi. */
    private static final long MOST = Math.clamp(Runtime.getRuntime().maxMemory() / 2048, 100_000, 1_000_000);
    /** Nhiều luồng cùng ghi vào một chỗ thì chậm, nên mỗi luồng gom chừng này rồi mới báo một lần. */
    private static final int TOGETHER = 256;

    private static final int TEXT = 64;
    private static final int ITEMS = 4;
    private static final int ENTRIES = 2;

    private final AtomicLong all;
    private long reported;
    private long waiting;
    /** Phần của những giá trị vừa tạo ra, đã nằm trong {@code reported} và {@code waiting}. */
    private long made;

    /** Cho luồng chính. */
    public QueryMemory() {
        this(new AtomicLong());
    }

    /** @param all chỗ đếm chung của các luồng giúp cùng một câu */
    public QueryMemory(AtomicLong all) {
        this.all = all;
    }

    public void keep(long rows) {
        waiting += rows;
        if (Math.abs(waiting) >= TOGETHER) {
            report();
        }
    }

    public void drop(long rows) {
        keep(-rows);
    }

    // ---- Giá trị vừa tạo ra ----

    /** Tính giá trị vừa tạo vào phần đang chiếm. Những gì nằm bên trong nó đã được tính lúc chúng được tạo. */
    public Object made(Object value) {
        long rows = switch (value) {
            case String text -> text.length() / TEXT;
            case Collection<?> items -> items.size() / ITEMS;
            case Map<?, ?> map -> map.size() / ENTRIES;
            case null, default -> 0;
        };
        if (rows > 0) {
            hold(rows);
        }
        return value;
    }

    /** Đánh dấu lúc này, để sau đó {@link #back} bỏ hết những gì được tạo ra từ đây. */
    public long mark() {
        return made;
    }

    public void back(long mark) {
        if (made != mark) {
            hold(mark - made);
        }
    }

    /** Bỏ hết những gì được tạo ra từ lúc đánh dấu, trừ kết quả này. */
    public Object back(long mark, Object result) {
        back(mark);
        long rows = size(result);
        if (rows > 0) {
            hold(rows);
        }
        return result;
    }

    private void hold(long rows) {
        made += rows;
        keep(rows);
    }

    // ---- Độ nặng ----

    /** Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong. Quá phần của một câu thì thôi không đếm tiếp. */
    public static long size(Object value) {
        return size(value, MOST);
    }

    private static long size(Object value, long most) {
        return switch (value) {
            case String text -> text.length() / TEXT;
            // Mỗi danh sách tính ít nhất là một, để danh sách lồng nhau nhiều lớp cũng mau chạm mức dừng.
            case Collection<?> items -> 1 + items.size() / ITEMS + sum(items, most);
            case Map<?, ?> map -> 1 + map.size() / ENTRIES + sum(map.values(), most);
            case Path path -> 1 + path.steps().size();
            case Node node -> node.loaded() == null ? 0 : size(node.loaded().properties(), most);
            case Relationship relationship -> size(relationship.loaded().properties(), most);
            case null, default -> 0;
        };
    }

    private static long sum(Collection<?> items, long most) {
        long sum = 0;
        for (Object item : items) {
            sum += size(item, most - sum);
            if (sum > most) {
                break;
            }
        }
        return sum;
    }

    // ---- Giao cho luồng khác ----

    /** Giao mọi thứ đang giữ cho luồng khác. Trả về số lượng, để bên nhận trừ khỏi chỗ đếm chung khi đã nhận. */
    public long handOver() {
        report();
        long given = reported;
        reported = 0;
        return given;
    }

    /** Bỏ mọi thứ đang giữ. */
    public void forget() {
        all.addAndGet(-reported);
        reported = 0;
        waiting = 0;
        made = 0;
    }

    private void report() {
        reported += waiting;
        long total = all.addAndGet(waiting);
        waiting = 0;
        check(
                total <= MOST,
                "Câu này phải giữ quá nhiều dữ liệu trong bộ nhớ, hơn %d dòng (danh "
                        + "sách và chữ dài tính bằng nhiều dòng). "
                        + "Hãy thu hẹp điều kiện hoặc thêm LIMIT",
                MOST);
    }
}

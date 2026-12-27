package vn.graphplatform.execution.session;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.conflict;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/** Phần thời gian và số lần đọc mà một câu còn được dùng. Quá phần thì câu bị dừng bằng một lỗi đọc hiểu được. */
public final class ExecutionBudget {
    private static final int CHECK_EVERY = 256;

    /** Hạn chung từ lúc nhận câu, kể cả thời gian xếp hàng và các lần chạy lại trong giao dịch. */
    public static final class Deadline {
        private final Duration time;
        private final long end;

        public Deadline(Duration time) {
            this.time = time;
            this.end = System.nanoTime() + time.toNanos();
        }

        public long remainingNanos() {
            return Math.max(0, end - System.nanoTime());
        }

        public Duration remaining() {
            long left = remainingNanos();
            if (left == 0) {
                throw expired();
            }
            return Duration.ofNanos(left);
        }

        private RuntimeException expired() {
            return bad(
                    "Đã dừng vì chạy quá %d giây. Hãy thu hẹp điều kiện, hoặc chạy ở nền nếu có thể", time.toSeconds());
        }
    }

    private final Deadline deadline;
    private final Runnable alive;
    private long limit;
    /**
     * Chỉ luồng đang chạy câu được ghi, luồng khác chỉ xem. Ghi kiểu opaque thì họ thấy số mới mà không làm chậm vòng
     * lặp như volatile.
     */
    private final AtomicLong reads = new AtomicLong();

    private long steps;
    private volatile boolean stopped;
    /** Việc cần làm một lần khi câu chạy lâu hơn mức này. */
    private Runnable later;

    private long when;
    private int threads = 1;

    /** @param alive được gọi đều đặn khi câu đang chạy; ném lỗi ra thì câu dừng */
    public ExecutionBudget(Duration time, long limit, Runnable alive) {
        this(new Deadline(time), limit, alive);
    }

    public ExecutionBudget(Deadline deadline, long limit, Runnable alive) {
        this.deadline = deadline;
        this.limit = limit;
        this.alive = alive;
    }

    /** Phần của một luồng giúp việc: cùng hạn giờ, nhưng đếm số lần đọc riêng. */
    ExecutionBudget helper(Runnable alive) {
        return new ExecutionBudget(deadline, 0, alive);
    }

    /** Cho đọc thêm chừng này lần nữa. */
    void allow(long more) {
        limit = more > Long.MAX_VALUE - reads() ? Long.MAX_VALUE : reads() + more;
    }

    /** Còn được đọc bao nhiêu lần. */
    long left() {
        return limit - reads();
    }

    /** Tính những lần đọc mà luồng khác đã làm thay. Bên gọi đã xem còn đủ chỗ chưa. */
    void add(long more) {
        reads.setOpaque(reads.getPlain() + more);
    }

    /**
     * Câu chạy lâu hơn {@code wait} kể từ bây giờ thì làm {@code work} một lần, ngay trên luồng đang chạy câu. Null là
     * thôi.
     */
    void later(Duration wait, Runnable work) {
        when = System.nanoTime() + wait.toNanos();
        later = work;
    }

    /** Tính một lần đọc hoặc ghi một đỉnh, một cạnh. */
    public void read() {
        long now = reads.getPlain() + 1;
        reads.setOpaque(now);
        if (now > limit) {
            throw bad(
                    "Đã dừng vì phải đọc hơn %d đỉnh và cạnh. Hãy thu hẹp điều kiện, giảm số bước hoặc số kết quả",
                    limit);
        }
        step();
    }

    /** Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ. */
    public void step() {
        if (++steps % CHECK_EVERY == 0) {
            check();
        }
    }

    /** Kiểm tra cả trước khi trả kết quả, kể cả câu ngắn chưa đủ số bước để kiểm tra định kỳ. */
    public void checkTime() {
        if (stopped || deadline.remainingNanos() == 0) {
            throw timeout();
        }
    }

    /** Xem câu còn được chạy tiếp không, không thì ném lỗi. */
    void check() {
        checkTime();
        alive.run();
        if (later != null && System.nanoTime() - when >= 0) {
            Runnable work = later;
            later = null;
            work.run();
        }
    }

    /** Người khác yêu cầu dừng. Câu dừng ở bước kế tiếp. */
    public void stop() {
        stopped = true;
    }

    /**
     * Lỗi báo khi câu bị ngắt giữa chừng, thường là vì chạy quá lâu. Việc nền bị hủy thì chính {@code alive} ném lỗi
     * của nó ra.
     */
    public RuntimeException timeout() {
        alive.run();
        if (stopped) {
            return conflict("Quản trị hệ thống đã dừng câu này");
        }
        return deadline.expired();
    }

    public long reads() {
        return reads.getOpaque();
    }

    /** Câu đã chạy trên nhiều nhất bao nhiêu luồng. */
    public int threads() {
        return threads;
    }

    void threads(int used) {
        threads = Math.max(threads, used);
    }
}

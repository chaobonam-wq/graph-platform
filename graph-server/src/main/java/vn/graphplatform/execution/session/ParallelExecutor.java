package vn.graphplatform.execution.session;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

/**
 * Chạy một câu trên nhiều luồng mà kết quả y như trên một luồng (mẫu <i>Morsel-Driven Parallelism</i>). Câu được chia
 * thành nhiều phần việc nhỏ xếp theo thứ tự. Luồng nào rảnh thì nhận phần kế tiếp, còn kết quả luôn được giao lại cho
 * luồng chính đúng thứ tự đó. Phần nào nặng hơn hẳn thì luồng đang làm nó nhả bớt cho luồng rảnh (<i>Work Sharing</i>),
 * nên một đỉnh có rất nhiều cạnh không bắt mọi luồng khác ngồi chờ.
 *
 * <p>Hai điều giữ cho cách này không cho kết quả khác. Phần nào tới lượt mà chưa ai nhận thì luồng chính tự làm theo
 * lối thường. Và phần nào làm hỏng, vì bất cứ lý do gì, thì luồng chính cũng tự làm lại, nên lỗi của câu hiện ra đúng
 * như khi chạy một luồng.
 *
 * @param <T> một phần việc
 * @param <R> kết quả của một phần việc
 */
public final class ParallelExecutor<T, R> implements AutoCloseable {
    /** Luồng chính chờ kết quả thì cứ chừng này lại xem câu có bị dừng không. */
    private static final long GLANCE = TimeUnit.MILLISECONDS.toNanos(50);
    /** Làm chưa được chừng này thì chưa nhả bớt việc, vì giao nhận cũng tốn công. */
    private static final long WORTHWHILE = TimeUnit.MICROSECONDS.toNanos(200);
    /** Được làm trước chừng này phần cho mỗi luồng, để kết quả chờ giao không chiếm hết bộ nhớ. */
    private static final int AHEAD = 4;

    /** Người đưa việc và nhận kết quả. Chỉ chạy trên luồng chính. */
    public interface Lead<T, R> {
        /** Tự làm phần việc này theo lối thường. Trả về false là không cần làm gì thêm nữa. */
        boolean work(T task, Desk<T> desk);

        /** Nhận kết quả mà luồng khác làm. Trả về false là không cần làm gì thêm nữa. */
        boolean take(R result);
    }

    /** Một luồng giúp việc. */
    @FunctionalInterface
    public interface Worker<T, R> {
        /** Không bao giờ trả về null. */
        R work(T task, Desk<T> desk);
    }

    /** Nơi luồng đang làm một phần việc để lại những gì nó chưa làm. */
    public interface Desk<T> {
        /**
         * Có luồng đang ngồi không, và phần này làm cũng đã khá lâu. Khi đó nên dừng lại và {@link #leave} những gì
         * chưa làm.
         */
        boolean hungry();

        /**
         * Để lại những phần chưa làm; chúng được nối ngay sau phần đang làm. Sau đó chỉ còn việc trả kết quả của những
         * gì đã làm.
         */
        void leave(List<T> rest);

        /** Nên chia những gì để lại thành chừng này phần. */
        int parts();
    }

    /** Báo cho luồng giúp việc là không cần nó nữa. */
    private static final class Dismissed extends RuntimeException {
        Dismissed() {
            super(null, null, false, false);
        }
    }

    /** Một phần việc, nối với phần đứng ngay sau nó. */
    private static final class Piece<T, R> {
        private final T task;
        private Piece<T, R> next;
        private boolean claimed;
        private boolean done;
        /** Đã nhả bớt việc cho các phần đứng sau, nên {@code task} không còn đúng là việc của riêng nó. */
        private boolean shared;

        private R result;
        private long reads;

        Piece(T task) {
            this.task = task;
        }
    }

    private final class Bench implements Desk<T> {
        private Piece<T, R> piece;
        private long began;
        private List<T> left = List.of();

        void begin(Piece<T, R> next) {
            piece = next;
            began = System.nanoTime();
            left = List.of();
        }

        @Override
        public boolean hungry() {
            return (hungry || awaited == piece) && System.nanoTime() - began >= worthwhile;
        }

        @Override
        public void leave(List<T> rest) {
            left = rest;
        }

        @Override
        public int parts() {
            return AHEAD * helperThreads.most();
        }
    }

    private final LimitedGraphSession data;
    private final HelperThreads helperThreads;
    private final Function<LimitedGraphSession, Worker<T, R>> hiring;
    private final Lead<T, R> lead;
    private final long worthwhile;
    private final Bench bench = new Bench();
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition ready = lock.newCondition();
    private final Condition work = lock.newCondition();
    /** Những phần chưa giao kết quả, theo thứ tự. */
    private Piece<T, R> first;

    private Piece<T, R> last;
    private int size;
    /** Số luồng đang ở trong tổ, và số luồng trong đó đang không làm phần nào. */
    private int members;

    private int idle;
    /** Số luồng đã làm được ít nhất một phần. */
    private int used;
    /** Câu đã chạy đủ lâu để gọi thêm người. */
    private boolean open;
    /** Máy chủ không còn luồng nào cho mượn. */
    private boolean refused;

    private volatile boolean hungry;
    /** Phần mà luồng chính đang ngồi chờ, null là nó đang làm việc. */
    private volatile Piece<T, R> awaited;

    private volatile boolean closed;

    /** @param hiring dựng cho mỗi luồng giúp việc một bộ đồ nghề riêng, vì đồ nghề không dùng chung được */
    ParallelExecutor(
            LimitedGraphSession data,
            HelperThreads helperThreads,
            Function<LimitedGraphSession, Worker<T, R>> hiring,
            Lead<T, R> lead) {
        this.data = data;
        this.helperThreads = helperThreads;
        this.hiring = hiring;
        this.lead = lead;
        this.worthwhile = helperThreads.patience().isZero() ? 0 : WORTHWHILE;
        if (helperThreads.patience().isZero()) {
            open();
        } else {
            data.budget().later(helperThreads.patience(), this::open);
        }
    }

    // ---- Luồng chính ----

    /** Thêm một phần việc. Trả về false khi không cần làm gì thêm nữa. */
    public boolean give(T task) {
        put(false, List.of(task));
        while (size > (open ? AHEAD * helperThreads.most() : 0)) {
            if (!settle()) {
                return false;
            }
        }
        while (firstDone()) {
            if (!settle()) {
                return false;
            }
        }
        return true;
    }

    /** Thêm những phần việc cuối cùng, rồi làm cho xong tất cả. */
    public boolean finish(Collection<T> tasks) {
        put(false, tasks);
        while (size > 0) {
            if (!settle()) {
                return false;
            }
        }
        return true;
    }

    private void open() {
        lock.lock();
        try {
            open = true;
            changed();
        } finally {
            lock.unlock();
        }
        recruit();
    }

    /** Xong phần đầu hàng: chưa ai nhận thì tự làm, có người nhận rồi thì chờ. */
    private boolean settle() {
        Piece<T, R> piece = takeFirst();
        ExecutionBudget executionBudget = data.budget();
        boolean fits = piece.reads <= executionBudget.left();
        if (piece.result != null && (fits || piece.shared)) {
            executionBudget.add(piece.reads);
            if (!fits) {
                executionBudget.read();
            }
            return lead.take(piece.result);
        }
        bench.begin(piece);
        boolean more = lead.work(piece.task, bench);
        if (more) {
            put(true, bench.left);
        }
        return more;
    }

    /** Lấy phần đầu hàng ra. Phần đó chưa có kết quả nghĩa là luồng chính phải tự làm. */
    private Piece<T, R> takeFirst() {
        while (true) {
            lock.lock();
            try {
                Piece<T, R> piece = first;
                if (piece.claimed && !piece.done) {
                    awaited = piece;
                    ready.awaitNanos(GLANCE);
                }
                if (!piece.claimed || piece.done) {
                    awaited = null;
                    first = piece.next;
                    if (first == null) {
                        last = null;
                    }
                    size--;
                    changed();
                    return piece;
                }
            } catch (InterruptedException e) {
                throw data.budget().timeout();
            } finally {
                lock.unlock();
            }
            data.budget().check();
        }
    }

    private boolean firstDone() {
        lock.lock();
        try {
            return first != null && first.done;
        } finally {
            lock.unlock();
        }
    }

    /** Cho mọi luồng giúp việc nghỉ và chờ tới khi luồng cuối cùng rời đi, vì ngay sau đó dữ liệu có thể bị đóng. */
    @Override
    public void close() {
        data.budget().later(helperThreads.patience(), null);
        lock.lock();
        try {
            closed = true;
            work.signalAll();
            while (members > 0) {
                ready.awaitUninterruptibly();
            }
            data.budget().threads(used + 1);
        } finally {
            lock.unlock();
        }
    }

    // ---- Dùng chung ----

    /** Nối các phần việc vào đầu hoặc cuối hàng. */
    private void put(boolean ahead, Collection<T> tasks) {
        if (tasks.isEmpty()) {
            return;
        }
        lock.lock();
        try {
            insert(ahead ? null : last, tasks);
        } finally {
            lock.unlock();
        }
        recruit();
    }

    /** Nối các phần việc vào ngay sau {@code after}; null là đặt lên đầu. */
    private void insert(Piece<T, R> after, Collection<T> tasks) {
        Piece<T, R> at = after;
        for (T task : tasks) {
            Piece<T, R> piece = new Piece<>(task);
            piece.next = at == null ? first : at.next;
            if (at == null) {
                first = piece;
            } else {
                at.next = piece;
            }
            if (piece.next == null) {
                last = piece;
            }
            at = piece;
            size++;
        }
        changed();
    }

    /**
     * Phần kế tiếp mà luồng giúp việc được nhận: chưa ai nhận, và không đứng quá xa phần đang chờ giao. Luồng chính mà
     * đang ngồi chờ thì phần nó sắp tới lượt làm được để dành cho nó, không thì nó cứ phải chờ mãi.
     */
    private Piece<T, R> next() {
        int seen = 0;
        boolean reserved = awaited != null;
        for (Piece<T, R> piece = first;
                piece != null && seen < AHEAD * helperThreads.most();
                piece = piece.next, seen++) {
            if (!piece.claimed && !reserved) {
                return piece;
            }
            reserved &= piece.done;
        }
        return null;
    }

    /** Gọi khi đang giữ khóa, mỗi khi có gì đổi. */
    private void changed() {
        boolean waiting = open && next() != null;
        hungry = open && !waiting && (idle > 0 || members < helperThreads.most() && !refused);
        if (waiting && idle > 0) {
            work.signal();
        }
    }

    /** Còn việc chưa ai nhận mà không ai đang rảnh thì mượn thêm luồng. */
    private void recruit() {
        while (true) {
            lock.lock();
            try {
                if (!open || closed || refused || idle > 0 || members == helperThreads.most() || next() == null) {
                    return;
                }
                members++;
                idle++;
            } finally {
                lock.unlock();
            }
            if (!helperThreads.run(this::help)) {
                lock.lock();
                try {
                    refused = true;
                } finally {
                    lock.unlock();
                }
                leave(false);
                return;
            }
        }
    }

    // ---- Luồng giúp việc ----

    private void help() {
        boolean helped = false;
        try {
            ExecutionBudget executionBudget = data.budget().helper(() -> {
                if (closed) {
                    throw new Dismissed();
                }
            });
            Bench desk = new Bench();
            Worker<T, R> worker = null;
            for (Piece<T, R> piece = claim(); piece != null; piece = claim()) {
                recruit();
                long before = executionBudget.reads();
                R result = null;
                try {
                    executionBudget.allow(data.budget().left());
                    if (worker == null) {
                        worker = hiring.apply(data.with(executionBudget));
                    }
                    desk.begin(piece);
                    result = worker.work(piece.task, desk);
                    helped = true;
                } catch (RuntimeException | StackOverflowError e) {
                    // Luồng chính sẽ tự làm lại phần này. Đồ nghề đang dở dang nên bỏ.
                    worker = null;
                } finally {
                    deliver(piece, result, executionBudget.reads() - before, result == null ? List.of() : desk.left);
                }
            }
        } finally {
            leave(helped);
        }
    }

    /** Phần kế tiếp, chờ nếu chưa có. Null là hết việc. */
    private Piece<T, R> claim() {
        lock.lock();
        try {
            while (!closed) {
                Piece<T, R> piece = next();
                if (piece != null) {
                    piece.claimed = true;
                    idle--;
                    changed();
                    return piece;
                }
                work.awaitUninterruptibly();
            }
            return null;
        } finally {
            lock.unlock();
        }
    }

    private void deliver(Piece<T, R> piece, R result, long reads, List<T> left) {
        lock.lock();
        try {
            piece.result = result;
            piece.reads = reads;
            piece.done = true;
            piece.shared = !left.isEmpty();
            idle++;
            if (piece.shared) {
                insert(piece, left);
            } else {
                changed();
            }
            ready.signal();
        } finally {
            lock.unlock();
        }
    }

    private void leave(boolean helped) {
        lock.lock();
        try {
            members--;
            idle--;
            if (helped) {
                used++;
            }
            changed();
            ready.signal();
        } finally {
            lock.unlock();
        }
    }
}

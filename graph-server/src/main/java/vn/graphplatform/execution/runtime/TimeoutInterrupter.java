package vn.graphplatform.execution.runtime;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import vn.graphplatform.execution.session.ExecutionBudget;

/**
 * Hết giờ thì ngắt luồng đang chạy câu, vì có những vòng lặp nằm trong thư viện mà {@link ExecutionBudget} không xen
 * vào được. Chỉ ngắt khi luồng đang ở trong câu: ngắt đúng lúc nó đọc ghi SQL thì H2 sẽ đóng cả file dữ liệu.
 */
final class TimeoutInterrupter implements AutoCloseable {
    private final Thread thread = Thread.currentThread();
    private final List<Future<?>> timers = new ArrayList<>();
    private boolean on = true;
    private boolean pending;

    /** @param stopping được hỏi mỗi giây; trả lời có thì cũng ngắt, như khi hết giờ. Null là không cần hỏi */
    TimeoutInterrupter(ScheduledExecutorService clock, Duration time, BooleanSupplier stopping) {
        timers.add(clock.schedule(this::ring, time.toNanos(), TimeUnit.NANOSECONDS));
        if (stopping == null) {
            return;
        }
        timers.add(clock.scheduleWithFixedDelay(
                () -> {
                    if (stopping.getAsBoolean()) {
                        ring();
                    }
                },
                1,
                1,
                TimeUnit.SECONDS));
    }

    /** Làm một việc không được phép bị ngắt giữa chừng. */
    void quietly(Runnable work) {
        synchronized (this) {
            on = false;
            pending = Thread.interrupted();
        }
        try {
            work.run();
        } finally {
            synchronized (this) {
                on = true;
                if (pending) {
                    thread.interrupt();
                }
            }
        }
    }

    @Override
    public void close() {
        timers.forEach(timer -> timer.cancel(false));
        off();
    }

    /** Gọi được từ luồng khác, để dừng câu trước khi hết giờ. */
    synchronized void ring() {
        if (on) {
            thread.interrupt();
        } else {
            pending = true;
        }
    }

    private void off() {
        synchronized (this) {
            on = false;
        }
        // Xóa dấu vết của lần ngắt vừa rồi, nếu có, để việc sau đó không bị dừng oan.
        Thread.interrupted();
    }
}

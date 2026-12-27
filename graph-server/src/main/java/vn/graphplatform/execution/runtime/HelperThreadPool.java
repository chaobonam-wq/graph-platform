package vn.graphplatform.execution.runtime;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import vn.graphplatform.execution.session.HelperThreads;
import vn.graphplatform.shared.runtime.LogTrace;

/**
 * Những luồng giúp các câu nặng, cả máy chủ dùng chung. Nhiều nhất là mỗi nhân một luồng: hơn nữa thì chỉ giành nhau.
 */
final class HelperThreadPool implements HelperThreads, AutoCloseable {
    private final ExecutorService threads = Executors.newCachedThreadPool(
            Thread.ofPlatform().daemon().name("query-helper-", 1).factory());
    private final Semaphore free;
    private final int most;

    /** @param parallel 0 là nửa số nhân, 1 là không ai giúp */
    HelperThreadPool(int parallel) {
        int cores = Runtime.getRuntime().availableProcessors();
        int asked = parallel == 0 ? cores / 2 : parallel;
        this.most = asked < 2 ? 0 : asked;
        this.free = new Semaphore(Math.max(cores, most));
    }

    @Override
    public int most() {
        return most;
    }

    @Override
    public boolean run(Runnable work) {
        if (!free.tryAcquire()) {
            return false;
        }
        threads.execute(LogTrace.carry(() -> {
            try {
                work.run();
            } finally {
                free.release();
            }
        }));
        return true;
    }

    @Override
    public void close() {
        threads.shutdown();
    }
}

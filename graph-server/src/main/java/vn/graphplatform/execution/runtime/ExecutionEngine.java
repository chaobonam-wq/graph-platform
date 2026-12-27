package vn.graphplatform.execution.runtime;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.busy;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.runtime.QueryLimits.Limit;
import vn.graphplatform.execution.session.ExecutionBudget;
import vn.graphplatform.execution.session.ExecutionBudget.Deadline;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.session.WriteNeeded;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;

/** Chạy câu truy vấn hoặc thuật toán trong mức dùng cho phép. */
@Component
public class ExecutionEngine implements ExecutionService, DisposableBean {
    private static final int WAITING = 100;
    private static final Duration FOREVER = Duration.ofDays(365);

    private final GraphDataService data;
    private final QueryLimits limits;
    private final RunningWorkRegistry running;
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("query-clock").factory());
    /**
     * Một câu có thể tính toán liên tục hàng chục giây. Nếu chạy ngay trên luồng ảo của yêu cầu HTTP thì vài câu
     * như vậy đủ chiếm hết các nhân, và mọi yêu cầu khác phải chờ.
     */
    private final ThreadPoolExecutor workers;

    private final HelperThreadPool helperThreadPool;

    public ExecutionEngine(GraphDataService data, QueryLimits limits, RunningWorkRegistry running) {
        this.data = data;
        this.limits = limits;
        this.running = running;
        this.helperThreadPool = new HelperThreadPool(limits.parallel());
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                limits.workers(),
                limits.workers(),
                1,
                TimeUnit.MINUTES,
                new LinkedBlockingQueue<>(WAITING),
                Thread.ofPlatform().daemon().name("query-", 1).factory());
        pool.allowCoreThreadTimeOut(true);
        this.workers = pool;
    }

    @Override
    public <T> T runNow(Graph graph, String content, Function<LimitedGraphSession, T> work) {
        return await(deadline -> run(graph, content, work, deadline, null));
    }

    @Override
    public <T> T readNow(Graph graph, String content, Function<LimitedGraphSession, T> work) {
        return await(deadline -> readOnly(() -> data.read(graph, limited(graph, content, work, deadline, null))));
    }

    private <T> T await(Function<Deadline, T> work) {
        Deadline deadline = new Deadline(limits.direct().time());
        FutureTask<T> answer = new FutureTask<>(CurrentUser.carry(() -> {
            deadline.remaining();
            return work.apply(deadline);
        }));
        try {
            workers.execute(answer);
        } catch (RejectedExecutionException e) {
            throw busy("Đang có quá nhiều câu chờ chạy, hãy thử lại sau ít phút");
        }
        try {
            try {
                return answer.get(deadline.remainingNanos(), TimeUnit.NANOSECONDS);
            } catch (TimeoutException e) {
                if (workers.remove(answer)) {
                    throw busy("Đã hết thời gian chờ trong hàng đợi. Câu chưa chạy, hãy thử lại sau");
                }
                // Luồng đã nhận việc. Không ngắt giữa lúc mở kho hoặc chốt giao dịch SQL.
                // Chính luồng đó kiểm tra cùng hạn trước khi làm và trước khi trả kết quả.
                return answer.get();
            }
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException known) {
                throw known;
            }
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            workers.remove(answer);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng khi đang chờ kết quả", e);
        }
    }

    @Override
    public <T> T runInTask(Graph graph, String content, Function<LimitedGraphSession, T> work, Watcher watcher) {
        return run(graph, content, work, new Deadline(limits.task().time()), watcher);
    }

    @Override
    public <T> T readAll(Graph graph, Function<LimitedGraphSession, T> work, Runnable alive) {
        return readOnly(() -> data.read(
                graph,
                view -> work.apply(new LimitedGraphSession(
                        view,
                        new ExecutionBudget(FOREVER, Long.MAX_VALUE, alive),
                        Integer.MAX_VALUE,
                        helperThreadPool))));
    }

    private static <T> T readOnly(Supplier<T> work) {
        try {
            return work.get();
        } catch (WriteNeeded e) {
            throw bad(READ_ONLY);
        }
    }

    /** @param task bên cần theo dõi khi câu chạy ở nền, null là câu chạy ngay */
    private <T> T run(
            Graph graph, String content, Function<LimitedGraphSession, T> work, Deadline deadline, Watcher task) {
        Watcher watcher = task == null ? Watcher.NONE : task;
        Function<GraphReadSession, T> limited = limited(graph, content, work, deadline, task);
        try {
            return data.read(graph, limited);
        } catch (WriteNeeded e) {
            deadline.remaining();
            watcher.writing();
        }
        try {
            return data.write(graph, limited::apply);
        } catch (RuntimeException e) {
            watcher.undone();
            throw e;
        }
    }

    private <T> Function<GraphReadSession, T> limited(
            Graph graph, String content, Function<LimitedGraphSession, T> work, Deadline deadline, Watcher task) {
        Limit limit = task == null ? limits.direct() : limits.task();
        Watcher watcher = task == null ? Watcher.NONE : task;
        return view -> {
            try (TimeoutInterrupter timeoutInterrupter =
                    new TimeoutInterrupter(clock, deadline.remaining(), task == null ? null : task::stopping)) {
                ExecutionBudget executionBudget =
                        new ExecutionBudget(deadline, limit.reads(), () -> timeoutInterrupter.quietly(watcher::alive));
                try (RunningWorkRegistry.Entry _ =
                        running.add(graph, content, task != null, executionBudget, timeoutInterrupter)) {
                    T result = work.apply(
                            new LimitedGraphSession(view, executionBudget, limit.results(), helperThreadPool));
                    executionBudget.checkTime();
                    return result;
                }
            }
        };
    }

    @Override
    public void destroy() {
        // Không ngắt các câu đang chạy: ngắt đúng lúc đọc ghi SQL thì H2 đóng cả file dữ liệu.
        workers.shutdown();
        helperThreadPool.close();
        clock.shutdownNow();
    }
}

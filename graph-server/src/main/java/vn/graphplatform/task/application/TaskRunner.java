package vn.graphplatform.task.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.cluster.event.LeadershipLost;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.task.model.Task.Status;
import vn.graphplatform.task.persistence.TaskRepository;

/**
 * Lấy tác vụ trong hàng đợi ra chạy. Hàng đợi là bảng SQL. Một luồng duy nhất chọn việc, nên không có hai bên cùng lấy
 * một tác vụ; các luồng khác chỉ làm việc được giao.
 */
@Component
class TaskRunner implements SmartLifecycle {
    private static final Logger LOG = LoggerFactory.getLogger(TaskRunner.class);
    private static final long PROGRESS_EVERY = TimeUnit.MILLISECONDS.toNanos(500);
    /** Chạy mấy lần mà lần nào máy chủ cũng tắt đột ngột thì coi chính việc đó là nguyên nhân. */
    private static final int ATTEMPTS = 3;

    /** Việc phải dừng: bị hủy, đồ thị bị xóa, hoặc ứng dụng đang tắt. */
    private static final class Stopped extends RuntimeException {
        Stopped() {
            super(null, null, false, false);
        }
    }

    private final TaskRepository tasks;
    private final Map<String, TaskHandler> handlers;
    private final int limit;
    private final Map<Long, Run> running = new ConcurrentHashMap<>();
    private ScheduledExecutorService chooser;
    private ExecutorService workers;
    private volatile boolean started;
    /** Lần nhận vai thứ mấy. Việc của lần trước chưa kịp dừng thì không được tưởng lần này là của nó. */
    private final AtomicInteger term = new AtomicInteger();

    TaskRunner(TaskRepository tasks, List<TaskHandler> handlers, @Value("${graph.task.workers:4}") int limit) {
        this.tasks = tasks;
        this.handlers = handlers.stream().collect(Collectors.toMap(TaskHandler::type, Function.identity()));
        this.limit = limit;
    }

    @Override
    public void start() {
        tasks.requeue();
        chooser = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("task-chooser").factory());
        workers = Executors.newFixedThreadPool(
                limit, Thread.ofPlatform().name("task-", 1).factory());
        term.incrementAndGet();
        started = true;
        // Vẫn nhìn lại đều đặn, phòng khi một lần báo bị lỡ vì SQL gặp sự cố.
        chooser.scheduleWithFixedDelay(this::choose, 0, 5, TimeUnit.SECONDS);
    }

    /** Spring gọi trước khi đóng kho dữ liệu. Việc đang dở quay lại hàng đợi để lần sau làm lại. */
    @Override
    public void stop() {
        started = false;
        chooser.shutdownNow();
        workers.shutdown();
        try {
            if (!workers.awaitTermination(20, TimeUnit.SECONDS)) {
                LOG.warn("Còn {} tác vụ chưa kịp dừng", running.size());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return started;
    }

    /** Chỉ chạy ở máy chính: bắt đầu khi nhận vai, dừng khi thôi vai. */
    @Override
    public boolean isAutoStartup() {
        return false;
    }

    @EventListener
    void onLeadershipTaken(LeadershipTaken event) {
        if (!started) {
            start();
        }
    }

    @EventListener
    void onLeadershipLost(LeadershipLost event) {
        if (started) {
            stop();
        }
    }

    /** Chạy sau khi giao dịch của bên gửi đã xong. */
    @TransactionalEventListener(fallbackExecution = true)
    void afterTaskSubmitted(TaskSubmitted event) {
        wake();
    }

    private void wake() {
        if (!started) {
            return;
        }
        try {
            chooser.execute(this::choose);
        } catch (RejectedExecutionException e) {
            LOG.debug("Ứng dụng đang tắt, tác vụ mới sẽ chạy ở lần sau");
        }
    }

    private void choose() {
        try {
            for (Task task : tasks.waiting()) {
                if (!started || running.size() >= limit) {
                    return;
                }
                boolean wait = task.system()
                        && running.values().stream()
                                .anyMatch(other -> other.task.system() && other.graphId() == task.graphId());
                if (wait || tasks.start(task.id(), LocalDateTime.now()) == 0) {
                    continue;
                }
                Run run = new Run(task, term.get());
                running.put(task.id(), run);
                try {
                    workers.execute(() -> runTraced(run));
                } catch (RejectedExecutionException e) {
                    running.remove(task.id(), run);
                    throw e;
                }
            }
        } catch (RuntimeException e) {
            if (started) {
                LOG.error("Không lấy được tác vụ trong hàng đợi, sẽ thử lại", e);
            }
        }
    }

    private void runTraced(Run run) {
        long start = System.nanoTime();
        try (LogTrace.Scope _ = LogTrace.start("task-" + run.id())) {
            run(run);
            LOG.info(
                    "Tác vụ {} ({}) kết thúc sau {} ms",
                    run.id(),
                    run.task.type(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }

    private void run(Run run) {
        Task task = run.task;
        TaskHandler handler = handlers.get(task.type());
        try {
            if (handler == null) {
                throw new IllegalStateException("Không có cách chạy tác vụ loại " + task.type());
            }
            // Việc của hệ thống thì phải làm cho xong, nếu không chỉ mục hay dữ liệu sẽ dở dang.
            check(
                    task.system() || task.attempts() < ATTEMPTS,
                    "Máy chủ đã tắt đột ngột %d lần trong lúc chạy việc này nên không tự chạy lại nữa. "
                            + "Hãy thu hẹp việc cần làm rồi gửi lại",
                    task.attempts());
            // Việc của người gửi thì chạy với đúng quyền họ đang có lúc này, không phải lúc gửi.
            Object answer = CurrentUser.as(task.system() ? CurrentUser.SYSTEM : task.creator(), () -> handler.run(run));
            String result = TaskService.JSON.writeValueAsString(answer);
            tasks.finish(task.id(), Status.SUCCESS, 100, result, LocalDateTime.now());
        } catch (Exception | StackOverflowError | OutOfMemoryError e) {
            if (run.outdated()) {
                giveBack(run);
            } else if (e instanceof Stopped) {
                LOG.info("Tác vụ {} ({}) đã dừng", task.id(), task.type());
            } else {
                fail(task, handler, run, e);
            }
        } finally {
            running.remove(task.id(), run);
            wake();
        }
    }

    private void giveBack(Run run) {
        LOG.info("Tác vụ {} ({}) dừng vì ứng dụng tắt, lần sau sẽ làm lại", run.id(), run.task.type());
        // Đã bật lại rồi thì việc này đang được làm lại, không đụng vào nữa.
        if (run.began != term.get()) {
            return;
        }
        try {
            tasks.giveBack(run.id());
        } catch (RuntimeException e) {
            LOG.debug("SQL không nhận thay đổi nữa. Lần sau khởi động vẫn làm lại việc này", e);
        }
    }

    private void fail(Task task, TaskHandler handler, Run run, Throwable error) {
        try {
            if (handler != null) {
                handler.failed(run);
            }
        } catch (RuntimeException e) {
            error.addSuppressed(e);
        }
        String message = LogTrace.failureMessage();
        if (error instanceof DomainException known) {
            message = known.getMessage();
        } else {
            LOG.error("Tác vụ {} ({}) bị lỗi", task.id(), task.type(), error);
        }
        tasks.finish(task.id(), Status.FAILED, run.percent, message, LocalDateTime.now());
    }

    private final class Run implements TaskRun {
        private final Task task;
        private final int began;
        private int percent;
        private long written = System.nanoTime();
        private volatile boolean cancelled;

        Run(Task task, int began) {
            this.task = task;
            this.began = began;
        }

        /** Ứng dụng đang tắt, hoặc đã tắt rồi bật lại từ lúc việc này bắt đầu. */
        boolean outdated() {
            return !started || began != term.get();
        }

        @Override
        public long id() {
            return task.id();
        }

        @Override
        public long graphId() {
            return task.graphId();
        }

        @Override
        public <T> T input(Class<T> type) {
            return TaskService.JSON.readValue(task.input(), type);
        }

        @Override
        public void progress(int percent) {
            if (outdated() || cancelled) {
                throw new Stopped();
            }
            this.percent = Math.clamp(percent, 0, 99);
            if (System.nanoTime() - written < PROGRESS_EVERY) {
                return;
            }
            // Dòng không còn ở trạng thái RUNNING nghĩa là đã bị hủy hoặc bị xóa.
            if (tasks.progress(task.id(), this.percent, LocalDateTime.now()) == 0) {
                throw new Stopped();
            }
            written = System.nanoTime();
        }

        @Override
        public boolean stopping() {
            if (!outdated() && !cancelled) {
                cancelled = !tasks.running(task.id());
            }
            return outdated() || cancelled;
        }
    }
}

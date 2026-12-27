package vn.graphplatform.ingest.job.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.job.application.ImportService.RunsDeleted;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.ingest.job.persistence.ImportRunRepository;
import vn.graphplatform.ingest.load.ErrorFiles;
import vn.graphplatform.ingest.load.Importer;
import vn.graphplatform.shared.runtime.Cron;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.event.TaskCancelled;

/** Cho việc nhập chạy và dừng, xem lại các lần chạy. Phần đọc và ghi nằm ở {@link Importer}. */
@Service
public class ImportRunService {
    static final String TASK = "import";
    private static final Logger LOG = LoggerFactory.getLogger(ImportRunService.class);
    private static final int RUNS_KEPT = 50;

    /** Dữ liệu vào của tác vụ nền. */
    record Input(long run) {}

    /** Có một việc chạy suốt vừa được bật. */
    record LiveStarted(long job) {}

    private final ImportService imports;
    private final ImportJobRepository jobs;
    private final ImportRunRepository runs;
    private final BackgroundTasks tasks;
    private final ErrorFiles files;
    private final ApplicationEventPublisher events;

    ImportRunService(
            ImportService imports,
            ImportJobRepository jobs,
            ImportRunRepository runs,
            BackgroundTasks tasks,
            ErrorFiles files,
            ApplicationEventPublisher events) {
        this.imports = imports;
        this.jobs = jobs;
        this.runs = runs;
        this.tasks = tasks;
        this.files = files;
        this.events = events;
    }

    /** Lần chạy gần nhất của từng việc. */
    public Map<Long, ImportRun> latest(Graph graph) {
        return runs.latest(graph.id()).stream().collect(Collectors.toMap(ImportRun::jobId, Function.identity()));
    }

    public List<ImportRun> list(ImportJob job) {
        return runs.findByJobIdOrderByIdDesc(job.id());
    }

    public ImportRun get(ImportJob job, long id) {
        return runs.findById(id)
                .filter(run -> run.jobId() == job.id())
                .orElseThrow(() -> missing("Không có lần chạy %d", id));
    }

    public Path errors(ImportRun run) {
        return files.of(run.id());
    }

    /** Cho chạy từ đầu các việc vừa lập: được hết hoặc không việc nào chạy. */
    @Transactional
    public void startAll(Graph graph, List<ImportJob> jobs) {
        jobs.forEach(job -> start(graph, job.id(), false));
    }

    /**
     * Chạy với quyền của người hiện tại.
     *
     * @param resume làm tiếp lần chạy gần nhất, là lần đã hỏng hoặc bị dừng
     */
    @Transactional
    public ImportRun start(Graph graph, long id, boolean resume) {
        ImportJob job = imports.hold(graph, id);
        ImportRun last = runs.findFirstByJobIdOrderByIdDesc(id).orElse(null);
        if (last != null && !last.status().finished()) {
            throw conflict("Việc nhập '%s' đang chạy", job.name());
        }
        check(
                !resume || last != null && last.status() != Status.SUCCESS,
                "Lần chạy trước đã xong nên không có gì để chạy tiếp");
        LocalDateTime now = LocalDateTime.now();
        ImportRun run = resume
                ? last
                : runs.save(new ImportRun(
                        null, id, Status.WAITING, null, 0, 0, 0, 0, 0, null, CurrentUser.name(), now, now));
        if (job.schedule() == Schedule.LIVE) {
            // Việc chạy suốt sống lâu hơn phiên làm việc của người bấm, nên chạy với quyền của người lưu nó.
            imports.checkEdit(graph, job);
            jobs.enable(id, true);
            runs.again(run.id(), null, job.creator(), now);
            events.publishEvent(new LiveStarted(id));
        } else {
            long task = tasks.submit(graph, TASK, "Nhập dữ liệu: " + job.name(), new Input(run.id()))
                    .id();
            runs.again(run.id(), task, CurrentUser.name(), now);
        }
        List<Long> old = list(job).stream().skip(RUNS_KEPT).map(ImportRun::id).toList();
        runs.deleteAllById(old);
        events.publishEvent(new RunsDeleted(old));
        return runs.findById(run.id()).orElseThrow();
    }

    /**
     * Tới giờ hẹn thì chạy với quyền của người lưu lịch. Hẹn lần sau và tạo tác vụ nằm trong cùng một giao dịch, nên
     * máy chủ sập giữa chừng thì cả hai cùng chưa có, và lần kiểm tra kế tiếp sẽ làm lại.
     */
    @Transactional
    public void startPlanned(Graph graph, long id, LocalDateTime now) {
        ImportJob job = imports.hold(graph, id);
        // Trong lúc chờ giữ dòng, có thể đã có người tắt hoặc đổi lịch.
        if (!job.due(now)) {
            return;
        }
        jobs.next(id, Cron.next(job.cron(), now));
        if (runs.active(id).isPresent()) {
            LOG.warn("Việc nhập {} chưa chạy xong lần trước nên bỏ qua lần hẹn này", id);
            return;
        }
        CurrentUser.as(job.creator(), () -> start(graph, id, false));
    }

    @Transactional
    public void stop(Graph graph, long id) {
        ImportJob job = imports.hold(graph, id);
        ImportRun run = runs.active(id).orElseThrow(() -> conflict("Việc nhập '%s' không chạy", job.name()));
        if (run.taskId() != null) {
            tasks.cancel(graph, run.taskId());
            return;
        }
        imports.checkEdit(graph, job);
        jobs.enable(id, false);
        runs.finish(run.id(), 0, Status.STOPPED, null, LocalDateTime.now());
    }

    /**
     * Việc chạy suốt gặp lỗi mà thử lại cũng vô ích thì tắt hẳn, trừ khi có người đã dừng hoặc cho chạy lại trước đó.
     */
    @Transactional
    public void giveUp(long id, long run, String message) {
        jobs.hold(id);
        if (runs.finish(run, 0, Status.FAILED, message, LocalDateTime.now()) > 0) {
            jobs.enable(id, false);
        }
    }

    /** Người dùng có thể hủy ngay ở trang tác vụ. */
    @EventListener
    void onTaskCancelled(TaskCancelled event) {
        runs.stopByTask(event.id(), LocalDateTime.now());
    }

    @TransactionalEventListener
    void afterRunsDeleted(RunsDeleted event) {
        event.runs().forEach(files::delete);
    }
}

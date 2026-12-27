package vn.graphplatform.ingest.job.application;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.cluster.event.LeadershipLost;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.datasource.persistence.DatasourceRepository;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.ingest.job.persistence.ImportRunRepository;
import vn.graphplatform.ingest.load.Importer;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.shared.runtime.LogTrace;

/**
 * Những việc nhập chạy suốt. Mỗi việc một luồng riêng, không nằm trong hàng đợi tác vụ, vì chúng không bao giờ xong nên
 * sẽ chiếm hết chỗ của việc khác.
 */
@Component
class LiveImports implements SmartLifecycle {
    private static final Logger LOG = LoggerFactory.getLogger(LiveImports.class);
    private static final long LOOK_EVERY = TimeUnit.SECONDS.toMillis(1);

    /** Có người bấm dừng, việc này đã bị xóa, hoặc ứng dụng đang tắt. */
    private static final class Stopped extends RuntimeException {
        Stopped() {
            super(null, null, false, false);
        }
    }

    private final ImportRunService service;
    private final ImportJobRepository jobs;
    private final ImportRunRepository runs;
    private final DatasourceRepository datasources;
    private final GraphCatalog graphs;
    private final Importer importer;
    private final long retryAfter;
    private final Map<Long, Thread> threads = new ConcurrentHashMap<>();
    private volatile boolean started;

    LiveImports(
            ImportRunService service,
            ImportJobRepository jobs,
            ImportRunRepository runs,
            DatasourceRepository datasources,
            GraphCatalog graphs,
            Importer importer,
            @Value("${graph.ingest.retry-after:60s}") Duration retryAfter) {
        this.service = service;
        this.jobs = jobs;
        this.runs = runs;
        this.datasources = datasources;
        this.graphs = graphs;
        this.importer = importer;
        this.retryAfter = retryAfter.toMillis();
    }

    @Override
    public void start() {
        started = true;
        jobs.findByScheduleAndEnabled(Schedule.LIVE, true).forEach(job -> begin(job.id()));
    }

    @Override
    public void stop() {
        started = false;
        for (Thread thread : threads.values()) {
            try {
                thread.join(TimeUnit.SECONDS.toMillis(20));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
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

    @TransactionalEventListener
    void afterLiveStarted(ImportRunService.LiveStarted event) {
        if (started) {
            begin(event.job());
        }
    }

    /** Bấm dừng rồi bấm chạy ngay thì luồng cũ có thể còn đang dừng dở, nên luồng mới chờ nó xong đã. */
    private void begin(long job) {
        threads.compute(
                job,
                (id, before) -> Thread.ofPlatform().name("import-live-" + id).start(() -> runAfter(before, id)));
    }

    private void runAfter(Thread before, long job) {
        try (LogTrace.Scope _ = LogTrace.start("import-" + job)) {
            if (before != null) {
                before.join();
            }
            run(job);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            threads.remove(job, Thread.currentThread());
        }
    }

    private void run(long jobId) {
        try {
            while (true) {
                ImportJob job = jobs.findById(jobId).filter(ImportJob::enabled).orElseThrow(Stopped::new);
                ImportRun run = runs.findFirstByJobIdOrderByIdDesc(jobId).orElseThrow(Stopped::new);
                if (runs.running(run.id(), 0, LocalDateTime.now()) == 0) {
                    return;
                }
                String problem = attempt(job, run);
                runs.say(run.id(), problem + ". Đang chờ để thử lại", LocalDateTime.now());
                for (long waited = 0; waited < retryAfter; waited += LOOK_EVERY) {
                    TimeUnit.MILLISECONDS.sleep(Math.min(LOOK_EVERY, retryAfter));
                    look(run.id());
                }
            }
        } catch (Stopped e) {
            LOG.info("Việc nhập chạy suốt {} đã dừng", jobId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Chạy tới khi gặp trục trặc, trả về câu báo lỗi. Trục trặc mà thử lại cũng vô ích thì dừng hẳn. */
    private String attempt(ImportJob job, ImportRun run) {
        Graph graph = graphs.find(job.graphId()).orElseThrow(Stopped::new);
        Datasource source = datasources.findById(job.datasourceId()).orElseThrow(Stopped::new);
        LiveProgress progress = new LiveProgress(run);
        try {
            return CurrentUser.as(job.creator(), () -> {
                importer.run(ImportRunner.work(job, graph, source), run.id(), progress);
                return "Nguồn đã đóng";
            });
        } catch (DomainException e) {
            if (e.code() == ErrorCode.UPSTREAM_FAILED) {
                return e.getMessage();
            }
            service.giveUp(job.id(), run.id(), e.getMessage());
            throw new Stopped();
        } catch (Stopped e) {
            throw e;
        } catch (RuntimeException e) {
            LOG.error("Việc nhập chạy suốt {} bị lỗi", job.id(), e);
            return LogTrace.failureMessage();
        } finally {
            progress.counter.flush();
        }
    }

    /** Dừng nếu lần chạy này không còn được phép chạy. */
    private void look(long run) {
        if (!started
                || runs.findById(run)
                        .filter(now -> now.status() == Status.RUNNING)
                        .isEmpty()) {
            throw new Stopped();
        }
    }

    /** Sau mỗi đợt: ghi số đếm, xem có ai bấm dừng không, và xóa câu báo lỗi cũ vì đã chạy lại được. */
    private final class LiveProgress implements Importer.Progress {
        private final long run;
        private final ImportRunner.Counter counter;
        private boolean showsProblem;

        LiveProgress(ImportRun run) {
            this.run = run.id();
            this.counter = new ImportRunner.Counter(runs, run.id(), 0);
            this.showsProblem = run.message() != null;
        }

        @Override
        public void report(Importer.State state, int percent) {
            if (!counter.count(state, percent) && started) {
                return;
            }
            look(run);
            if (showsProblem) {
                runs.say(run, null, LocalDateTime.now());
                showsProblem = false;
            }
        }
    }
}

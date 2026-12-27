package vn.graphplatform.ingest.job.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.datasource.persistence.DatasourceRepository;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.ingest.job.persistence.ImportRunRepository;
import vn.graphplatform.ingest.load.Importer;
import vn.graphplatform.ingest.load.Importer.State;
import vn.graphplatform.ingest.load.Importer.Work;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Chạy một lần nhập trong hàng đợi tác vụ nền. */
@Component
class ImportRunner implements TaskHandler {
    /** Ghi số đếm của một lần chạy xuống SQL, nhiều nhất mỗi giây một lần. */
    static final class Counter {
        private static final long EVERY = TimeUnit.SECONDS.toNanos(1);
        private final ImportRunRepository runs;
        private final long run;
        private final long task;
        private State shown;
        private State latest;
        private int percent;
        private long written = System.nanoTime() - EVERY;

        /** @param task tác vụ đang làm lần chạy này, 0 nếu là việc chạy suốt */
        Counter(ImportRunRepository runs, long run, long task) {
            this.runs = runs;
            this.run = run;
            this.task = task;
        }

        /** Trả về false nếu vừa rồi đã ghi nên lần này bỏ qua. */
        boolean count(State state, int percent) {
            this.latest = state;
            this.percent = percent;
            if (System.nanoTime() - written < EVERY) {
                return false;
            }
            flush();
            return true;
        }

        void flush() {
            if (latest != null && latest != shown) {
                runs.count(
                        run,
                        task,
                        latest.read(),
                        latest.failed(),
                        latest.vertices(),
                        latest.edges(),
                        percent,
                        LocalDateTime.now());
            }
            shown = latest;
            written = System.nanoTime();
        }
    }

    private final Importer importer;
    private final ImportJobRepository jobs;
    private final ImportRunRepository runs;
    private final DatasourceRepository datasources;
    private final GraphCatalog graphs;

    ImportRunner(
            Importer importer,
            ImportJobRepository jobs,
            ImportRunRepository runs,
            DatasourceRepository datasources,
            GraphCatalog graphs) {
        this.importer = importer;
        this.jobs = jobs;
        this.runs = runs;
        this.datasources = datasources;
        this.graphs = graphs;
    }

    /** Việc nhập, đổi thành những gì bộ nhập cần biết. */
    static Work work(ImportJob job, Graph graph, Datasource source) {
        return new Work(job.id(), graph, source, job.mapping(), job.onlyNew(), job.schedule() == Schedule.LIVE);
    }

    @Override
    public String type() {
        return ImportRunService.TASK;
    }

    /** Máy chủ tắt giữa chừng thì tác vụ được chạy lại, và làm tiếp từ đợt cuối đã ghi. */
    @Override
    public Object run(TaskRun task) {
        long id = task.input(ImportRunService.Input.class).run();
        ImportRun run = runs.findById(id).orElseThrow(() -> missing("Việc nhập này không còn"));
        ImportJob job = jobs.findById(run.jobId()).orElseThrow();
        Datasource source = datasources.findById(job.datasourceId()).orElseThrow();
        Graph graph = graphs.find(task.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
        runs.running(id, task.id(), LocalDateTime.now());
        Counter counter = new Counter(runs, id, task.id());
        try {
            importer.run(work(job, graph, source), id, (state, percent) -> {
                counter.count(state, percent);
                task.progress(Math.max(0, percent));
            });
        } catch (DomainException e) {
            counter.flush();
            runs.finish(id, task.id(), Status.FAILED, e.getMessage(), LocalDateTime.now());
            throw e;
        } finally {
            counter.flush();
        }
        runs.finish(id, task.id(), Status.SUCCESS, null, LocalDateTime.now());
        State end = counter.latest;
        return Map.of("rows", end.read(), "failed", end.failed(), "vertices", end.vertices(), "edges", end.edges());
    }

    @Override
    public void failed(TaskRun task) {
        runs.finish(
                task.input(ImportRunService.Input.class).run(),
                task.id(),
                Status.FAILED,
                LogTrace.failureMessage(),
                LocalDateTime.now());
    }
}

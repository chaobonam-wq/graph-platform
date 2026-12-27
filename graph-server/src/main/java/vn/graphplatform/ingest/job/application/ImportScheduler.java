package vn.graphplatform.ingest.job.application;

import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.shared.error.DomainException;

/** Cho chạy những việc nhập tới giờ hẹn, với quyền của người lưu lịch. */
@Component
class ImportScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(ImportScheduler.class);

    private final ImportJobRepository jobs;
    private final ImportRunService runs;
    private final GraphCatalog graphs;

    ImportScheduler(ImportJobRepository jobs, ImportRunService runs, GraphCatalog graphs) {
        this.jobs = jobs;
        this.runs = runs;
        this.graphs = graphs;
    }

    @Scheduled(fixedDelayString = "${graph.ingest.check-every:30s}")
    void run() {
        run(LocalDateTime.now());
    }

    /** Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần. */
    void run(LocalDateTime now) {
        for (ImportJob job : jobs.findByEnabledTrueAndNextAtLessThanEqual(now)) {
            try {
                graphs.find(job.graphId()).ifPresent(graph -> runs.startPlanned(graph, job.id(), now));
            } catch (DomainException e) {
                LOG.warn("Bỏ qua một lần nhập theo lịch của việc {}: {}", job.id(), e.getMessage());
            } catch (RuntimeException e) {
                LOG.error("Không gửi được việc nhập theo lịch {}", job.id(), e);
            }
        }
    }
}

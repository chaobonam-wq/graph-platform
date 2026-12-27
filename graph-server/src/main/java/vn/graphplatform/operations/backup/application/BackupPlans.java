package vn.graphplatform.operations.backup.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.version.GraphVersion;
import vn.graphplatform.operations.backup.domain.BackupPlan;
import vn.graphplatform.operations.backup.persistence.BackupPlanRepository;
import vn.graphplatform.shared.runtime.Cron;
import vn.graphplatform.task.api.BackgroundTasks;

/** Sao lưu theo lịch. Mỗi đồ thị có nhiều nhất một lịch. */
@Service
public class BackupPlans {
    private static final Logger LOG = LoggerFactory.getLogger(BackupPlans.class);
    private static final int MOST = 100;

    private final BackupPlanRepository plans;
    private final BackupService backups;
    private final GraphCatalog graphs;
    private final GraphVersion versions;
    private final BackgroundTasks tasks;
    private final TransactionTemplate transaction;

    BackupPlans(
            BackupPlanRepository plans,
            BackupService backups,
            GraphCatalog graphs,
            GraphVersion versions,
            BackgroundTasks tasks,
            TransactionTemplate transaction) {
        this.plans = plans;
        this.backups = backups;
        this.graphs = graphs;
        this.versions = versions;
        this.tasks = tasks;
        this.transaction = transaction;
    }

    public Optional<BackupPlan> find(Graph graph) {
        return plans.findByGraphId(graph.id());
    }

    @Transactional
    public BackupPlan save(Graph graph, String cron, int keep) {
        LocalDateTime next = Cron.next(cron, LocalDateTime.now());
        check(keep >= 1 && keep <= MOST, "Số bản giữ lại phải từ 1 đến %d", MOST);
        versions.nextVersion(graph.id());
        return plans.save(
                new BackupPlan(find(graph).map(BackupPlan::id).orElse(null), graph.id(), cron.strip(), keep, next));
    }

    @Transactional
    public void delete(Graph graph) {
        plans.deleteByGraph(graph.id());
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        delete(event.graph());
    }

    @Scheduled(fixedDelayString = "${graph.backup.check-every:30s}")
    void run() {
        run(LocalDateTime.now());
    }

    /** Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần. */
    void run(LocalDateTime now) {
        for (BackupPlan plan : plans.findByNextAtLessThanEqual(now)) {
            try {
                transaction.executeWithoutResult(_ -> startPlanned(plan.id(), now));
            } catch (RuntimeException e) {
                LOG.error("Không gửi được việc sao lưu theo lịch {}", plan.id(), e);
            }
        }
    }

    /**
     * Hẹn lần sau và tạo tác vụ trong cùng một giao dịch: máy chủ sập giữa chừng thì cả hai cùng chưa có, lần kiểm tra
     * sau làm lại.
     */
    private void startPlanned(long id, LocalDateTime now) {
        // Trong lúc chờ giữ dòng, có thể đã có người bỏ hoặc đổi lịch.
        BackupPlan plan =
                plans.hold(id).filter(current -> !current.nextAt().isAfter(now)).orElse(null);
        if (plan == null) {
            return;
        }
        plans.next(id, Cron.next(plan.cron(), now));
        CurrentUser.asSystem(() -> {
            graphs.find(plan.graphId()).ifPresent(this::start);
            return null;
        });
    }

    private void start(Graph graph) {
        boolean unfinished = tasks.last(graph, BackupService.BACKUP)
                .filter(task -> !task.status().finished())
                .isPresent();
        if (unfinished) {
            LOG.warn("Lần sao lưu trước của đồ thị {} chưa xong nên bỏ qua lần này", graph.name());
        } else {
            backups.start(graph, true);
        }
    }
}

package vn.graphplatform.operations.backup.application;

import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.operations.backup.application.BackupService.BackupInput;
import vn.graphplatform.operations.backup.application.BackupService.RestoreInput;
import vn.graphplatform.operations.backup.domain.Backup;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Những việc vận hành chạy ở nền: sao lưu, khôi phục, dọn kho. */
@Configuration
class BackupTasks {
    static final String COMPACT = "compact";

    private interface Work {
        Object run(TaskRun run, Graph graph) throws Exception;
    }

    private final GraphCatalog graphs;
    private final GraphStoreAccess storage;
    private final PermissionService permissions;

    BackupTasks(GraphCatalog graphs, GraphStoreAccess storage, PermissionService permissions) {
        this.graphs = graphs;
        this.storage = storage;
        this.permissions = permissions;
    }

    @Bean
    TaskHandler backup(BackupService backups, BackupPlans plans) {
        return handler(BackupService.BACKUP, (run, graph) -> {
            boolean automatic = run.input(BackupInput.class).automatic();
            Backup backup = backups.create(graph.id(), automatic, run::progress);
            if (automatic) {
                plans.find(graph).ifPresent(plan -> backups.deleteOld(backup, plan.keep()));
            }
            return Map.of("backup", backup.id(), "size", backup.size());
        });
    }

    @Bean
    TaskHandler restore(BackupService backups) {
        return handler(BackupService.RESTORE, (run, graph) -> {
            backups.restore(graph.id(), run.input(RestoreInput.class).backup(), run::progress);
            return Map.of("graph", graph.name());
        });
    }

    @Bean
    TaskHandler compact() {
        return handler(COMPACT, (run, graph) -> {
            long before = storage.store(graph).bytes();
            storage.store(graph).compact();
            return Map.of("before", before, "after", storage.store(graph).bytes());
        });
    }

    /** Việc có thể phải chờ lâu trong hàng đợi, nên tới lúc chạy phải hỏi lại quyền của người gửi. */
    private TaskHandler handler(String type, Work work) {
        return new TaskHandler() {
            @Override
            public String type() {
                return type;
            }

            @Override
            public Object run(TaskRun run) throws Exception {
                Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
                if (!permissions.admin(graph.space())) {
                    throw forbidden("Người gửi việc này không còn quyền quản trị không gian '%s'", graph.space());
                }
                return work.run(run, graph);
            }
        };
    }
}

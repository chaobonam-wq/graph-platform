package vn.graphplatform.operations.backup.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.operations.backup.application.BackupPlans;
import vn.graphplatform.operations.backup.application.BackupService;
import vn.graphplatform.operations.backup.domain.Backup;
import vn.graphplatform.operations.backup.domain.BackupPlan;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Sao lưu, khôi phục, lịch sao lưu và dọn kho. */
@RestController
@RequestMapping(ApiPaths.SPACE)
class BackupController {
    private final BackupService backups;
    private final BackupPlans plans;
    private final GraphCatalog graphs;
    private final BackgroundTasks tasks;

    BackupController(BackupService backups, BackupPlans plans, GraphCatalog graphs, BackgroundTasks tasks) {
        this.backups = backups;
        this.plans = plans;
        this.graphs = graphs;
        this.tasks = tasks;
    }

    /** @param graph tên đồ thị nhận dữ liệu, để trống là đúng đồ thị cũ */
    record RestoreForm(String graph, String nickname, boolean replace) {}

    record PlanForm(String cron, int keep) {}

    @Allow.SpaceAdmin
    @GetMapping("/backups")
    Object page(@PathVariable String space, @RequestParam(defaultValue = "") String graph, Paging paging) {
        List<String> alive = graphs.list(space).stream().map(Graph::name).toList();
        return backups.page(space, graph, paging).map(backup -> {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", backup.id());
            view.put("graph", backup.graph());
            view.put("nickname", backup.nickname());
            view.put("graph_exists", alive.contains(backup.graph()));
            view.put("size", backup.size());
            view.put("automatic", backup.automatic());
            view.put("creator", backup.creator());
            view.put("created_at", backup.createdAt());
            return view;
        });
    }

    @Audit("Sao lưu đồ thị")
    @Allow.SpaceAdmin
    @PostMapping("/graphs/{graph}/backups")
    Object create(@PathVariable String space, @PathVariable String graph) {
        return started(backups.start(graphs.get(space, graph), false), graph);
    }

    @Audit("Khôi phục đồ thị")
    @Allow.SpaceAdmin
    @PostMapping("/backups/{id}/restore")
    Object restore(@PathVariable String space, @PathVariable long id, @RequestBody RestoreForm form) {
        Backup backup = backups.get(space, id);
        about(backup.title());
        Task task = backups.startRestore(backup, form.graph(), form.nickname(), form.replace());
        return started(task, graphs.find(task.graphId()).orElseThrow().name());
    }

    @Audit("Xóa bản sao lưu")
    @Allow.SpaceAdmin
    @DeleteMapping("/backups/{id}")
    void delete(@PathVariable String space, @PathVariable long id) {
        Backup backup = backups.get(space, id);
        about(backup.title());
        backups.delete(backup);
    }

    /** Tải về, để cất ở nơi khác. */
    @Allow.SpaceAdmin
    @GetMapping("/backups/{id}/file")
    ResponseEntity<StreamingResponseBody> download(@PathVariable String space, @PathVariable long id) {
        Backup backup = backups.get(space, id);
        Path file = backups.file(backup);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(backup.size())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(backup.file(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(out -> Files.copy(file, out));
    }

    /**
     * Nhận bản sao lưu từ máy chủ khác; nội dung yêu cầu chính là file. Chỉ quản trị hệ thống được làm, vì file này
     * được mở thẳng bằng RocksDB nên phải tin được nguồn gốc của nó.
     */
    @Audit("Tải lên bản sao lưu")
    @Allow.SuperAdmin
    @PostMapping(path = "/backups", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    Object upload(@PathVariable String space, HttpServletRequest request) throws IOException {
        return Map.of("id", backups.upload(space, request.getInputStream()).id());
    }

    /** Lịch sao lưu và lần chạy gần nhất. Chưa đặt lịch thì {@code cron} là chữ trống. */
    @Allow.SpaceAdmin
    @GetMapping("/graphs/{graph}/backup-plan")
    Object plan(@PathVariable String space, @PathVariable String graph) {
        Graph found = graphs.get(space, graph);
        BackupPlan plan = plans.find(found).orElse(null);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("cron", plan == null ? "" : plan.cron());
        view.put("keep", plan == null ? 7 : plan.keep());
        view.put("next_at", plan == null ? null : plan.nextAt());
        view.put(
                "last",
                tasks.last(found, BackupService.BACKUP)
                        .map(BackupController::last)
                        .orElse(null));
        return view;
    }

    @Audit("Đặt lịch sao lưu")
    @Allow.SpaceAdmin
    @PutMapping("/graphs/{graph}/backup-plan")
    Object plan(@PathVariable String space, @PathVariable String graph, @RequestBody PlanForm form) {
        plans.save(graphs.get(space, graph), form.cron(), form.keep());
        return plan(space, graph);
    }

    @Audit("Bỏ lịch sao lưu")
    @Allow.SpaceAdmin
    @DeleteMapping("/graphs/{graph}/backup-plan")
    void deletePlan(@PathVariable String space, @PathVariable String graph) {
        plans.delete(graphs.get(space, graph));
    }

    /** Dọn phần đã xóa trên đĩa và xếp lại file cho nhanh. RocksDB vẫn tự làm dần, gọi tay chỉ để có kết quả ngay. */
    @Audit("Dọn kho dữ liệu")
    @Allow.SpaceAdmin
    @PostMapping("/graphs/{graph}/compact")
    Object compact(@PathVariable String space, @PathVariable String graph) {
        Graph found = graphs.get(space, graph);
        return started(backups.startCompact(found), graph);
    }

    private static Map<String, Object> started(Task task, String graph) {
        return Map.of("task_id", task.id(), "graph", graph);
    }

    private static Map<String, Object> last(Task task) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("task_id", task.id());
        view.put("status", task.status());
        view.put("error", task.status() == Task.Status.FAILED ? task.result() : null);
        view.put("updated_at", task.updatedAt());
        return view;
    }
}

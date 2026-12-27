package vn.graphplatform.operations.monitor.web;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.operations.monitor.application.GraphActivityService;
import vn.graphplatform.operations.monitor.application.MonitorService;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Máy chủ đang khỏe hay yếu, đồ thị nào nặng, câu nào đang chạy. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations")
class MonitorController {
    private final MonitorService monitor;
    private final GraphActivityService activity;

    MonitorController(MonitorService monitor, GraphActivityService activity) {
        this.monitor = monitor;
        this.activity = activity;
    }

    @Allow.SuperAdmin
    @GetMapping("/overview")
    Object overview() {
        return monitor.overview();
    }

    @Allow.SuperAdmin
    @GetMapping("/graphs")
    Object graphs(@RequestParam(defaultValue = "") String query, Paging paging) {
        return activity.graphs(query, paging);
    }

    @Allow.SuperAdmin
    @GetMapping("/running")
    Object running() {
        return activity.running();
    }

    @Allow.SuperAdmin
    @GetMapping("/tasks")
    Object tasks() {
        return activity.tasks();
    }

    /** Tác vụ hỏng trong một ngày qua, đúng những tác vụ được đếm ở {@link #overview}. */
    @Allow.SuperAdmin
    @GetMapping("/tasks/failed")
    Object failedTasks() {
        return activity.failedTasks();
    }

    /** @param hours tính từ mấy giờ trước tới nay */
    @Allow.SuperAdmin
    @GetMapping("/queries/costly")
    Object costlyQueries(@RequestParam(defaultValue = "24") int hours) {
        return activity.costlyQueries(hours);
    }

    @Audit("Dừng câu đang chạy")
    @Allow.SuperAdmin
    @DeleteMapping("/running/{id}")
    void stop(@PathVariable long id) {
        activity.stop(id);
    }
}

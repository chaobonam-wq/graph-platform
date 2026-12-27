package vn.graphplatform.task.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.application.TaskService;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
@RequestMapping(ApiPaths.GRAPH + "/async-tasks")
class TaskController {
    private final TaskService tasks;
    private final GraphCatalog graphs;

    TaskController(TaskService tasks, GraphCatalog graphs) {
        this.tasks = tasks;
        this.graphs = graphs;
    }

    @Allow.GraphReader
    @GetMapping
    Object page(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String content,
            @RequestParam(defaultValue = "") List<String> names,
            Paging paging) {
        return tasks.page(graphs.get(space, graph), type, status, content, names, paging)
                .map(TaskController::view);
    }

    /** Vài tác vụ cùng lúc, để giao diện hỏi lại trạng thái. Tác vụ không còn thì không có trong kết quả. */
    @Allow.GraphReader
    @GetMapping("/ids")
    Object some(@PathVariable String space, @PathVariable String graph, @RequestParam List<Long> ids) {
        return tasks.some(graphs.get(space, graph), ids).stream()
                .map(TaskController::view)
                .toList();
    }

    @Allow.GraphReader
    @GetMapping("/{id}")
    Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        return view(tasks.get(graphs.get(space, graph), id));
    }

    @Audit("Hủy tác vụ")
    @Allow.GraphReader
    @PostMapping("/cancel/{id}")
    void cancel(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph found = graphs.get(space, graph);
        about(tasks.get(found, id).name());
        tasks.cancel(found, id);
    }

    @Audit("Xóa tác vụ")
    @Allow.GraphReader
    @DeleteMapping
    void delete(@PathVariable String space, @PathVariable String graph, @RequestParam List<Long> ids) {
        Graph found = graphs.get(space, graph);
        about(tasks.some(found, ids).stream().map(Task::name).collect(Collectors.joining("; ")));
        tasks.delete(found, ids);
    }

    private static Map<String, Object> view(Task task) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", task.id());
        view.put("task_id", task.id());
        view.put("task_name", task.name());
        view.put("task_type", task.type());
        view.put("task_status", task.status().name().toLowerCase(Locale.ROOT));
        view.put("task_progress", task.progress());
        // Giao diện lấy hiệu hai số này làm thời lượng, nên cần tới mili giây.
        view.put("task_create", millis(task.createdAt()));
        view.put("task_update", millis(task.updatedAt()));
        view.put("task_result", task.result());
        view.put("system", task.system());
        view.put("creator", task.creator());
        return view;
    }

    private static long millis(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}

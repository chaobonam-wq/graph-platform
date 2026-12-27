package vn.graphplatform.task.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.event.TaskCancelled;
import vn.graphplatform.task.event.TasksDeleted;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.task.model.Task.Status;
import vn.graphplatform.task.persistence.TaskFilter;
import vn.graphplatform.task.persistence.TaskRepository;

/** Gửi, xem và hủy tác vụ. Việc chạy nằm ở {@link TaskRunner}. */
@Service
public class TaskService implements BackgroundTasks {
    private static final Logger LOG = LoggerFactory.getLogger(TaskService.class);
    static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int LONGEST_NAME = 200;

    private final TaskRepository tasks;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    TaskService(TaskRepository tasks, PermissionService permissions, ApplicationEventPublisher events) {
        this.tasks = tasks;
        this.permissions = permissions;
        this.events = events;
    }

    @Transactional
    @Override
    public Task submit(Graph graph, String type, String name, Object input) {
        return add(graph, type, name, input, false);
    }

    @Transactional
    @Override
    public Task submitSystem(Graph graph, String type, String name, Object input) {
        return add(graph, type, name, input, true);
    }

    /** Tác vụ nằm trong cùng giao dịch với bên gọi: bên gọi hủy thì tác vụ cũng không có. */
    private Task add(Graph graph, String type, String name, Object input, boolean system) {
        LocalDateTime now = LocalDateTime.now();
        String shortName = name.length() <= LONGEST_NAME ? name : name.substring(0, LONGEST_NAME - 1) + "…";
        Task task = tasks.save(new Task(
                null,
                graph.id(),
                type,
                shortName,
                Task.Status.NEW,
                0,
                JSON.writeValueAsString(input),
                null,
                system,
                CurrentUser.name(),
                now,
                now,
                0));
        LOG.info("Thêm tác vụ {} ({}) cho đồ thị {}", task.id(), type, graph.id());
        events.publishEvent(new TaskSubmitted());
        return task;
    }

    @Override
    public Task get(Graph graph, long id) {
        return some(graph, List.of(id)).stream().findFirst().orElseThrow(() -> missing("Không có tác vụ %d", id));
    }

    @Override
    public List<Task> some(Graph graph, List<Long> ids) {
        String creator = creator(graph);
        return tasks.findAllById(ids).stream()
                .filter(task -> task.graphId() == graph.id()
                        && (creator.isEmpty() || task.creator().equals(creator)))
                .toList();
    }

    /**
     * Tên và kết quả của tác vụ có thể chứa dữ liệu, nên ai không xem được cả đồ thị thì chỉ thấy tác vụ của mình. Rỗng
     * là thấy hết.
     */
    private String creator(Graph graph) {
        return permissions.on(graph.space(), graph.name()).whole(Action.READ) ? "" : CurrentUser.name();
    }

    /** Dừng hay xóa việc của người khác thì phải là người giữ đồ thị này. */
    private void checkOwner(Graph graph, Task task) {
        if (task.creator().equals(CurrentUser.name())
                || permissions.on(graph.space(), graph.name()).keeps()) {
            return;
        }
        throw forbidden("Tác vụ '%s' là của người khác", task.name());
    }

    @Override
    public Page<Task> page(Graph graph, String type, String status, String search, Paging paging) {
        return page(graph, type, status, search, List.of(), paging);
    }

    /**
     * {@code names} là những tên cũng được coi là khớp: giao diện dịch tên thuật toán, nên người dùng tìm bằng tên mà
     * kho không có.
     */
    public Page<Task> page(Graph graph, String type, String status, String search, List<String> names, Paging paging) {
        String text = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
        String name = "%" + text.replaceAll("[\\\\%_]", "\\\\$0") + "%";
        long id = text.matches("#?\\d{1,18}") ? Long.parseLong(text.replace("#", "")) : -1;
        TaskFilter wanted = new TaskFilter(
                graph.id(),
                creator(graph),
                type == null ? "" : type,
                status == null ? "" : status.toUpperCase(Locale.ROOT),
                name,
                names.isEmpty() ? List.of("") : names,
                id);
        long total = tasks.count(wanted);
        return Page.of(tasks.page(wanted, paging.all() ? total : paging.size(), paging.offset()), total, paging);
    }

    @Override
    public boolean busy(Graph graph) {
        return tasks.unfinishedSystem(graph.id()) > 0;
    }

    @Override
    public Optional<Task> last(Graph graph, String type) {
        return tasks.findFirstByGraphIdAndTypeOrderByIdDesc(graph.id(), type);
    }

    @Override
    public List<Task> unfinished() {
        return tasks.unfinished();
    }

    @Override
    public List<Task> failed(LocalDateTime since) {
        return tasks.failed(since);
    }

    @Override
    public Map<Status, Long> count(LocalDateTime since) {
        Map<Status, Long> counts = new EnumMap<>(Status.class);
        for (Status status : Status.values()) {
            counts.put(status, tasks.countByStatusAndUpdatedAtAfter(status, since));
        }
        return counts;
    }

    @Transactional
    @Override
    public void cancel(Graph graph, long id) {
        Task task = get(graph, id);
        checkOwner(graph, task);
        check(!task.system(), "Tác vụ '%s' do hệ thống tạo để giữ dữ liệu đúng nên không hủy được", task.name());
        check(tasks.cancel(id, LocalDateTime.now()) > 0, "Tác vụ '%s' đã kết thúc", task.name());
        events.publishEvent(new TaskCancelled(graph, id));
    }

    @Transactional
    @Override
    public void delete(Graph graph, List<Long> ids) {
        for (long id : ids) {
            Task task = get(graph, id);
            checkOwner(graph, task);
            check(task.status().finished(), "Tác vụ '%s' chưa kết thúc nên chưa xóa được", task.name());
            tasks.deleteById(id);
        }
        events.publishEvent(new TasksDeleted(graph, ids));
    }

    /** Tên này sau có thể thuộc về người khác, họ không được coi là chủ của các tác vụ cũ. */
    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        tasks.forget(event.username());
    }

    /** Việc nào đang chạy thì dừng lại khi thấy dòng của mình không còn. */
    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        tasks.deleteByGraph(event.graph().id());
    }
}

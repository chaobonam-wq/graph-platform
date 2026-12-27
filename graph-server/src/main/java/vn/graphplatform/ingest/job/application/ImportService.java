package vn.graphplatform.ingest.job.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.ingest.job.persistence.ImportRunRepository;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.shared.runtime.Cron;
import vn.graphplatform.shared.text.Names;

/**
 * Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy. Cho chạy và dừng nằm ở {@link ImportRunService}.
 *
 * <p>Những hàm làm thay đổi chỉ nhận số hiệu, không nhận cả {@link ImportJob}: bản mà bên gọi đang cầm có thể đã cũ,
 * còn quyết định thì phải dựa vào bản đọc lại sau khi đã giữ dòng, xem {@link #hold}.
 */
@Service
public class ImportService {
    /** Những gì người dùng nhập khi tạo hoặc sửa một công việc nhập. */
    public record Form(
            String name,
            long datasourceId,
            Mapping mapping,
            boolean onlyNew,
            Schedule schedule,
            String cron,
            boolean enabled) {}

    /** Những lần chạy này đã bị xóa. */
    record RunsDeleted(List<Long> runs) {}

    private final ImportJobRepository jobs;
    private final ImportRunRepository runs;
    private final DatasourceService datasources;
    private final SchemaCatalog schemas;
    private final PermissionService permissions;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    ImportService(
            ImportJobRepository jobs,
            ImportRunRepository runs,
            DatasourceService datasources,
            SchemaCatalog schemas,
            PermissionService permissions,
            JsonMapper json,
            ApplicationEventPublisher events) {
        this.jobs = jobs;
        this.runs = runs;
        this.datasources = datasources;
        this.schemas = schemas;
        this.permissions = permissions;
        this.json = json;
        this.events = events;
    }

    public List<ImportJob> list(Graph graph) {
        return jobs.findByGraphIdOrderByIdDesc(graph.id());
    }

    public ImportJob get(Graph graph, long id) {
        return jobs.findById(id)
                .filter(job -> job.graphId() == graph.id())
                .orElseThrow(() -> missing("Không có việc nhập %d", id));
    }

    public boolean mayEdit(Graph graph, ImportJob job) {
        return job.creator().equals(CurrentUser.name()) || permissions.keeps(graph.space(), graph.name());
    }

    void checkEdit(Graph graph, ImportJob job) {
        if (!mayEdit(graph, job)) {
            throw forbidden("Việc nhập '%s' là của người khác", job.name());
        }
    }

    /** Giữ việc này tới hết giao dịch để không ai đổi nó, và trả về bản mới nhất. */
    ImportJob hold(Graph graph, long id) {
        return jobs.hold(id)
                .filter(job -> job.graphId() == graph.id())
                .orElseThrow(() -> missing("Không có việc nhập %d", id));
    }

    /** Giữ việc này để sửa hoặc xóa. */
    private ImportJob holdIdle(Graph graph, long id) {
        ImportJob job = hold(graph, id);
        checkEdit(graph, job);
        if (runs.active(id).isPresent()) {
            throw conflict("Việc nhập '%s' đang chạy, hãy dừng trước", job.name());
        }
        return job;
    }

    /** @param id việc đang sửa, null là tạo mới */
    @Transactional
    public ImportJob save(Graph graph, Long id, Form form) {
        ImportJob old = id == null ? null : holdIdle(graph, id);
        String name = Names.display(form.name(), "");
        check(!name.isEmpty(), "Chưa đặt tên cho việc nhập");
        jobs.findByGraphIdAndName(graph.id(), name)
                .filter(other -> !other.id().equals(id))
                .ifPresent(other -> {
                    throw conflict("Đã có việc nhập tên '%s'", name);
                });
        Datasource source = datasources.get(graph.space(), form.datasourceId());
        check(form.mapping() != null, "Chưa khai báo ánh xạ");
        form.mapping().validate(schemas.of(graph));
        Schedule schedule = form.schedule() == null ? Schedule.MANUAL : form.schedule();
        check(
                schedule != Schedule.LIVE || source.type() == Source.Type.KAFKA,
                "Chỉ nguồn Kafka mới chạy suốt được, nguồn khác hãy đặt lịch");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = schedule == Schedule.CRON ? Cron.next(form.cron(), now) : null;
        boolean enabled = schedule == Schedule.CRON && form.enabled();
        return jobs.save(new ImportJob(
                id,
                graph.id(),
                name,
                source.id(),
                json.writeValueAsString(form.mapping()),
                form.onlyNew() || schedule == Schedule.LIVE,
                schedule,
                schedule == Schedule.CRON ? form.cron().strip() : null,
                enabled,
                enabled ? next : null,
                CurrentUser.name(),
                old == null ? now : old.createdAt(),
                now));
    }

    @Transactional
    public void delete(Graph graph, long id) {
        holdIdle(graph, id);
        List<Long> old =
                runs.findByJobIdOrderByIdDesc(id).stream().map(ImportRun::id).toList();
        jobs.deleteById(id);
        events.publishEvent(new RunsDeleted(old));
    }

    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        for (ImportJob job : jobs.holdOf(event.username())) {
            if (job.schedule() == Schedule.LIVE) {
                runs.active(job.id())
                        .ifPresent(run -> runs.finish(
                                run.id(),
                                0,
                                Status.STOPPED,
                                "Tài khoản của người lưu việc này đã bị xóa",
                                LocalDateTime.now()));
            }
        }
        jobs.forget(event.username());
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        List<Long> old = runs.idsByGraph(event.graph().id());
        jobs.deleteByGraph(event.graph().id());
        events.publishEvent(new RunsDeleted(old));
    }
}

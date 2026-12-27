package vn.graphplatform.ai.extract.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.ai.extract.persistence.ProposalRepository;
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

/**
 * Các đề xuất đang có: ai được xem, đếm các mục, và xóa. Dựng đồ thị từ văn bản đi qua ba bước (Human-in-the-Loop):
 * {@link ExtractionService} gửi văn bản cho mô hình đọc, {@link ProposalReviewService} cho người dùng xem, sửa, nhận
 * hoặc loại từng mục, và chỉ mục được nhận mới được {@link ProposalWriter} ghi vào đồ thị.
 */
@Service
public class ProposalService {
    private final ProposalRepository proposals;
    private final ProposalItemRepository items;
    private final PermissionService permissions;
    private final BackgroundTasks tasks;

    ProposalService(
            ProposalRepository proposals,
            ProposalItemRepository items,
            PermissionService permissions,
            BackgroundTasks tasks) {
        this.proposals = proposals;
        this.items = items;
        this.permissions = permissions;
        this.tasks = tasks;
    }

    boolean running(Graph graph, Proposal proposal) {
        return proposal.taskId() != null
                && tasks.some(graph, List.of(proposal.taskId())).stream()
                        .anyMatch(task -> !task.status().finished());
    }

    /** Đề xuất có thể chứa bất cứ thứ gì trong văn bản, nên chỉ người gửi và người xem được cả đồ thị mới thấy. */
    private String creator(Graph graph) {
        return permissions.on(graph.space(), graph.name()).whole(Action.READ) ? "" : CurrentUser.name();
    }

    public Page<Proposal> page(Graph graph, Paging paging) {
        String creator = creator(graph);
        long total = proposals.count(graph.id(), creator);
        return Page.of(
                proposals.page(graph.id(), creator, paging.all() ? total : paging.size(), paging.offset()),
                total,
                paging);
    }

    /** Số mục theo trạng thái của từng đề xuất. */
    public Map<Long, Map<ProposalItem.Status, Long>> counts(Collection<Long> ids) {
        Map<Long, Map<ProposalItem.Status, Long>> counts = new HashMap<>();
        if (ids.isEmpty()) {
            return counts;
        }
        items.count(ids)
                .forEach(count -> counts.computeIfAbsent(count.proposalId(), any -> new HashMap<>())
                        .put(count.status(), count.items()));
        return counts;
    }

    public Proposal get(Graph graph, long id) {
        String creator = creator(graph);
        return proposals
                .findById(id)
                .filter(proposal -> proposal.graphId() == graph.id()
                        && (creator.isEmpty() || proposal.creator().equals(creator)))
                .orElseThrow(() -> missing("Không có đề xuất %d", id));
    }

    /** Bỏ đề xuất. Những gì đã ghi vào đồ thị thì vẫn còn. */
    @Transactional
    public void delete(Graph graph, long id) {
        Proposal proposal = get(graph, id);
        if (running(graph, proposal)) {
            tasks.cancel(graph, proposal.taskId());
        }
        proposals.deleteById(id);
    }

    @EventListener
    void onTaskCancelled(TaskCancelled event) {
        proposals.stopped(event.id(), "Đã dừng theo yêu cầu");
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        proposals.deleteByGraph(event.graph().id());
    }

    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        proposals.forget(event.username());
        items.forget(event.username());
    }
}

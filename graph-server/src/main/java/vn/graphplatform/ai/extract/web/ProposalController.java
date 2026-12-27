package vn.graphplatform.ai.extract.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.extract.application.ExtractionService;
import vn.graphplatform.ai.extract.application.ProposalReviewService;
import vn.graphplatform.ai.extract.application.ProposalReviewService.Decided;
import vn.graphplatform.ai.extract.application.ProposalReviewService.Decision;
import vn.graphplatform.ai.extract.application.ProposalReviewService.Entry;
import vn.graphplatform.ai.extract.application.ProposalService;
import vn.graphplatform.ai.extract.application.SchemaSuggester;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Dựng đồ thị từ văn bản, có người duyệt. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/proposals")
class ProposalController {
    private final GraphCatalog graphs;
    private final ProposalService proposals;
    private final ExtractionService extraction;
    private final ProposalReviewService review;
    private final SchemaSuggester suggester;
    private final DocumentService documents;
    private final AiGateway aiGateway;

    ProposalController(
            GraphCatalog graphs,
            ProposalService proposals,
            ExtractionService extraction,
            ProposalReviewService review,
            SchemaSuggester suggester,
            DocumentService documents,
            AiGateway aiGateway) {
        this.graphs = graphs;
        this.proposals = proposals;
        this.extraction = extraction;
        this.review = review;
        this.suggester = suggester;
        this.documents = documents;
        this.aiGateway = aiGateway;
    }

    /** Văn bản nằm ở {@code documentId} hoặc {@code text}. */
    record TextForm(String name, Long documentId, String text, String note) {}

    /** @param items null là mọi mục đang chờ */
    record DecisionForm(Decision decision, List<Long> items) {}

    record ItemForm(String name, Map<String, Object> properties) {}

    @Allow.GraphReader
    @GetMapping
    Object page(@PathVariable String space, @PathVariable String graph, Paging paging) {
        var page = proposals.page(graphs.get(space, graph), paging);
        var counts = proposals.counts(page.records().stream().map(Proposal::id).toList());
        return page.map(proposal -> view(proposal, counts.getOrDefault(proposal.id(), Map.of())));
    }

    @Allow.GraphReader
    @GetMapping("/{id}")
    Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph target = graphs.get(space, graph);
        Proposal proposal = proposals.get(target, id);
        Map<String, Object> view = view(proposal, proposals.counts(List.of(id)).getOrDefault(id, Map.of()));
        // Văn bản dán thẳng vào thì không nằm ở đâu khác, trả lại để người dùng sửa rồi đọc lại.
        view.put("text", proposal.documentId() == null ? proposal.content() : null);
        view.put(
                "items",
                review.entries(target, proposal).stream()
                        .map(ProposalController::view)
                        .toList());
        return view;
    }

    @Audit("Nhờ AI dựng đồ thị từ văn bản")
    @Allow.GraphWriter
    @PostMapping
    Object create(@PathVariable String space, @PathVariable String graph, @RequestBody TextForm form) {
        about(form.name());
        return view(
                extraction.read(graphs.get(space, graph), form.name(), form.documentId(), form.text(), form.note()),
                Map.of());
    }

    @Audit("Đọc tiếp văn bản bằng AI")
    @Allow.GraphWriter
    @PostMapping("/{id}/resume")
    void resume(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        extraction.resume(named(space, graph, id), id);
    }

    @Audit("Duyệt đề xuất của AI")
    @Allow.GraphWriter
    @PostMapping("/{id}/decisions")
    Object decide(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable long id,
            @RequestBody DecisionForm form) {
        Decided decided = review.decide(named(space, graph, id), id, form.decision(), form.items());
        return Map.of(
                "changed",
                decided.changed(),
                "failed",
                decided.failed().stream()
                        .map(item -> Map.of(
                                "id", item.id(), "label", item.label(), "name", item.name(), "problem", item.problem()))
                        .toList());
    }

    @Audit("Sửa đề xuất của AI")
    @Allow.GraphWriter
    @PutMapping("/{id}/items/{item}")
    void edit(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable long id,
            @PathVariable long item,
            @RequestBody ItemForm form) {
        about(form.name());
        review.edit(graphs.get(space, graph), id, item, form.name(), form.properties());
    }

    @Audit("Xóa đề xuất của AI")
    @Allow.GraphWriter
    @DeleteMapping("/{id}")
    void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        proposals.delete(named(space, graph, id), id);
    }

    /** Đồ thị chứa đề xuất này. Tên đề xuất được đưa vào nhật ký. */
    private Graph named(String space, String graph, long id) {
        Graph found = graphs.get(space, graph);
        about(proposals.get(found, id).name());
        return found;
    }

    /** Gợi ý cấu trúc từ văn bản mẫu. Chỉ trả về câu lệnh, chưa đổi gì. */
    @Audit("Nhờ AI gợi ý cấu trúc")
    @Allow.GraphKeeper
    @PostMapping("/schema")
    Object suggest(@PathVariable String space, @PathVariable String graph, @RequestBody TextForm form) {
        Graph target = graphs.get(space, graph);
        aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
        return suggester.suggest(
                target,
                form.documentId() == null
                        ? ExtractionService.parts(form.text())
                        : documents.contents(documents.get(target, form.documentId())),
                form.note());
    }

    private static Map<String, Object> view(Proposal proposal, Map<ProposalItem.Status, Long> counts) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", proposal.id());
        view.put("name", proposal.name());
        view.put("document_id", proposal.documentId());
        view.put("note", proposal.note());
        view.put("status", proposal.status());
        view.put("message", proposal.message());
        view.put("total", proposal.total());
        view.put("done", proposal.done());
        view.put("task_id", proposal.taskId());
        view.put("creator", proposal.creator());
        view.put("created_at", proposal.createdAt());
        for (ProposalItem.Status status : ProposalItem.Status.values()) {
            view.put(status.name().toLowerCase(Locale.ROOT), counts.getOrDefault(status, 0L));
        }
        return view;
    }

    private static Map<String, Object> view(Entry entry) {
        ProposalItem item = entry.item();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", item.id());
        view.put("kind", item.kind());
        view.put("label", item.label());
        view.put("name", item.name());
        view.put("properties", item.values());
        view.put("source_item", item.sourceItem());
        view.put("target_item", item.targetItem());
        view.put("quote", item.quote());
        view.put("status", item.status());
        view.put("exists", entry.exists());
        view.put("problem", entry.problem());
        view.put("element_id", item.elementId());
        view.put("reviewer", item.reviewer());
        return view;
    }
}

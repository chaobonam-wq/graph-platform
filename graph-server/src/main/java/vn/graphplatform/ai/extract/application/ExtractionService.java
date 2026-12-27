package vn.graphplatform.ai.extract.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.document.domain.TextSplitter;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.Proposal.Status;
import vn.graphplatform.ai.extract.domain.ProposalMerger;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.ai.extract.persistence.ProposalRepository;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/** Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở. */
@Service
public class ExtractionService {
    static final String TASK = "extract";
    private static final int LONGEST_NAME = 200;
    private static final int OPENING = 60;
    private static final int LONGEST_NOTE = 2_000;
    private static final int LONGEST_TEXT = 1_000_000;

    /** Dữ liệu vào của tác vụ. */
    record Input(long proposal) {}

    private final ProposalService service;
    private final ProposalRepository proposals;
    private final ProposalItemRepository items;
    private final DocumentService documents;
    private final AiGateway aiGateway;
    private final SchemaCatalog schemas;
    private final ExistingVertexFinder known;
    private final BackgroundTasks tasks;

    ExtractionService(
            ProposalService service,
            ProposalRepository proposals,
            ProposalItemRepository items,
            DocumentService documents,
            AiGateway aiGateway,
            SchemaCatalog schemas,
            ExistingVertexFinder known,
            BackgroundTasks tasks) {
        this.service = service;
        this.proposals = proposals;
        this.items = items;
        this.documents = documents;
        this.aiGateway = aiGateway;
        this.schemas = schemas;
        this.known = known;
        this.tasks = tasks;
    }

    private String titleFor(Graph graph, String name, Long documentId, String text) {
        if (name != null && !name.isBlank()) {
            return name;
        }
        return documentId == null
                ? opening(text)
                : documents.get(graph, documentId).name();
    }

    /** Gửi một văn bản cho mô hình đọc ở nền. Văn bản là một tài liệu đã có, hoặc đưa thẳng vào {@code text}. */
    @Transactional
    public Proposal read(Graph graph, String name, Long documentId, String text, String note) {
        aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
        checkSchema(graph);
        List<String> parts = documentId == null ? parts(text) : documents.contents(documents.get(graph, documentId));
        String title = titleFor(graph, name, documentId, text);
        String wish = note == null ? "" : note.strip();
        check(wish.length() <= LONGEST_NOTE, "Lời dặn thêm dài tối đa %d ký tự", LONGEST_NOTE);
        return submit(
                graph,
                proposals.save(create(
                        graph,
                        title,
                        documentId,
                        documentId == null ? text : null,
                        wish,
                        parts.size(),
                        Status.READING)));
    }

    /** Mấy chữ đầu của văn bản, không cắt giữa một từ. */
    private static String opening(String text) {
        String line = text.strip().lines().findFirst().orElseThrow().strip();
        if (line.length() <= OPENING) {
            return line;
        }
        int cut = line.lastIndexOf(' ', OPENING);
        return line.substring(0, cut > 0 ? cut : OPENING) + "…";
    }

    /** Ghi lại một đề xuất đã có sẵn nội dung, ví dụ do trợ lý AI bên ngoài gửi tới. */
    @Transactional
    public Proposal propose(Graph graph, String name, ExtractionResult found) {
        checkSchema(graph);
        Proposal proposal = proposals.save(create(graph, name, null, null, "", 1, Status.READY));
        Schema schema = schemas.seen(graph);
        ProposalMerger proposalMerger = new ProposalMerger(proposal.id(), schema, List.of(), items::save);
        proposalMerger.add(found, known.in(graph, schema, List.of(found)));
        check(
                !proposalMerger.items().isEmpty(),
                "Không có mục nào dùng được. %s",
                proposalMerger.notes().orElse("Hãy kiểm tra lại tên loại và thuộc tính trong cấu trúc"));
        return proposals.save(
                proposal.with(1, Status.READY, proposalMerger.notes().orElse(null)));
    }

    /** Đọc nốt những đoạn còn lại của một lần đã dừng giữa chừng. */
    @Transactional
    public Proposal resume(Graph graph, long id) {
        Proposal proposal = service.get(graph, id);
        check(
                proposal.status() == Status.STOPPED && !service.running(graph, proposal),
                "Đề xuất này không dừng giữa chừng");
        aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
        return submit(graph, proposal.with(proposal.done(), Status.READING, null));
    }

    private Proposal submit(Graph graph, Proposal proposal) {
        Task task = tasks.submit(graph, TASK, "Đọc: " + proposal.name(), new Input(proposal.id()));
        return proposals.save(proposal.with(task.id()));
    }

    private static Proposal create(
            Graph graph, String name, Long documentId, String text, String note, int total, Status status) {
        String title = name == null ? "" : name.strip();
        check(!title.isEmpty() && title.length() <= LONGEST_NAME, "Tên đề xuất dài từ 1 đến %d ký tự", LONGEST_NAME);
        LocalDateTime now = LocalDateTime.now();
        return new Proposal(
                null,
                graph.id(),
                title,
                documentId,
                text,
                note,
                total,
                0,
                status,
                null,
                null,
                CurrentUser.name(),
                now,
                now);
    }

    private void checkSchema(Graph graph) {
        if (schemas.seen(graph).vertexLabels().isEmpty()) {
            throw conflict("Đồ thị chưa có loại đỉnh nào, hãy khai báo cấu trúc trước");
        }
    }

    public static List<String> parts(String text) {
        check(text != null && !text.isBlank(), "Chưa có văn bản");
        check(text.length() <= LONGEST_TEXT, "Văn bản dài tối đa %,d ký tự", LONGEST_TEXT);
        return TextSplitter.split(text);
    }
}

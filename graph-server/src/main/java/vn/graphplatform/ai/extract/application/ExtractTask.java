package vn.graphplatform.ai.extract.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.extract.domain.ProposalMerger;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.ai.extract.persistence.ProposalRepository;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Đọc văn bản ở nền, từng nhóm đoạn một. Nhóm nào xong là lưu ngay, nên dừng giữa chừng thì lần sau đọc tiếp từ đó. */
@Component
class ExtractTask implements TaskHandler {
    /** Số đoạn đọc cùng lúc. */
    private static final int TOGETHER = 4;
    /** Số tên đã tìm thấy được nhắc lại cho mô hình, để nó gọi cùng một người bằng cùng một tên. */
    private static final int REMINDED = 100;

    private final ProposalRepository proposals;
    private final ProposalItemRepository items;
    private final DocumentService documents;
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final TextExtractor extractor;
    private final ExistingVertexFinder known;
    private final TransactionTemplate transaction;

    ExtractTask(
            ProposalRepository proposals,
            ProposalItemRepository items,
            DocumentService documents,
            GraphCatalog graphs,
            SchemaCatalog schemas,
            TextExtractor extractor,
            ExistingVertexFinder known,
            TransactionTemplate transaction) {
        this.proposals = proposals;
        this.items = items;
        this.documents = documents;
        this.graphs = graphs;
        this.schemas = schemas;
        this.extractor = extractor;
        this.known = known;
        this.transaction = transaction;
    }

    @Override
    public String type() {
        return ExtractionService.TASK;
    }

    @Override
    public Object run(TaskRun task) throws InterruptedException {
        long id = task.input(ExtractionService.Input.class).proposal();
        String problem = null;
        try {
            return Map.of("proposal", id, "items", read(task, id));
        } catch (DomainException e) {
            problem = e.getMessage();
            throw e;
        } finally {
            // Ra khỏi đây bằng đường nào mà chưa đọc hết thì cũng phải ghi lại là đã dừng, nếu không sẽ không ai đọc
            // tiếp được.
            proposals.stopped(task.id(), problem);
        }
    }

    private int read(TaskRun task, long id) throws InterruptedException {
        Graph graph = graphs.find(task.graphId()).orElseThrow(() -> missing("Đồ thị vừa bị xóa"));
        Proposal found = proposals.findById(id).orElseThrow(() -> missing("Đề xuất vừa bị xóa"));
        Proposal proposal = proposals.save(found.with(found.done(), Proposal.Status.READING, found.message()));
        List<String> parts = proposal.documentId() == null
                ? ExtractionService.parts(proposal.content())
                : documents.contents(documents.get(graph, proposal.documentId()));
        Schema schema = schemas.seen(graph);
        String instructions = extractor.instructions(graph, schema);
        ProposalMerger proposalMerger =
                new ProposalMerger(id, schema, items.findByProposalIdOrderById(id), items::save);
        for (int from = proposal.done(); from < parts.size(); from += TOGETHER) {
            task.progress(from * 100 / parts.size());
            int to = Math.min(from + TOGETHER, parts.size());
            String reminder = reminder(proposal.note(), proposalMerger);
            List<ExtractionResult> answers = extractor.read(parts.subList(from, to), instructions, reminder);
            // Người dùng có thể vừa bấm dừng hoặc xóa đề xuất trong lúc mô hình đang đọc.
            task.progress(to * 100 / parts.size());
            boolean last = to == parts.size() || full(proposalMerger, answers);
            Proposal now = proposal.with(to, last ? Proposal.Status.READY : Proposal.Status.READING, null);
            ProposalMerger.Known existing = known.in(graph, schema, answers);
            transaction.executeWithoutResult(_ -> {
                answers.forEach(answer -> proposalMerger.add(answer, existing));
                proposals.save(now.with(to, now.status(), message(proposalMerger, to, parts.size(), last)));
            });
            if (last) {
                break;
            }
        }
        return proposalMerger.items().size();
    }

    private static boolean full(ProposalMerger proposalMerger, List<ExtractionResult> found) {
        int more = found.stream()
                .mapToInt(part -> (part.entities() == null ? 0 : part.entities().size())
                        + (part.relations() == null ? 0 : part.relations().size()))
                .sum();
        return proposalMerger.items().size() + more >= ProposalMerger.MOST;
    }

    private static String message(ProposalMerger proposalMerger, int done, int total, boolean last) {
        List<String> notes = new ArrayList<>();
        if (last && done < total) {
            notes.add("Đã đủ %,d mục nên dừng ở đoạn %d trong %d đoạn. Hãy tách văn bản ra để đọc nốt phần còn lại"
                    .formatted(ProposalMerger.MOST, done, total));
        }
        proposalMerger.notes().ifPresent(notes::add);
        return notes.isEmpty() ? null : String.join(". ", notes);
    }

    private static String reminder(String note, ProposalMerger proposalMerger) {
        StringBuilder text = new StringBuilder();
        if (note != null && !note.isBlank()) {
            text.append("Lời dặn thêm của người dùng: ").append(note).append("\n\n");
        }
        String names = proposalMerger.items().stream()
                .filter(ProposalItem::isVertex)
                .limit(REMINDED)
                .map(item -> item.name() + " (" + item.label() + ")")
                .collect(Collectors.joining(", "));
        if (!names.isEmpty()) {
            text.append("Những đỉnh đã tìm thấy ở các đoạn trước, nếu gặp lại thì dùng đúng tên này: ")
                    .append(names)
                    .append("\n\n");
        }
        return text.toString();
    }
}

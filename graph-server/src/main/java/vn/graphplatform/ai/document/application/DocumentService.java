package vn.graphplatform.ai.document.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.graphplatform.ai.document.domain.Chunk;
import vn.graphplatform.ai.document.domain.Document;
import vn.graphplatform.ai.document.domain.TextSplitter;
import vn.graphplatform.ai.document.integration.DocumentIndex;
import vn.graphplatform.ai.document.integration.TextReader;
import vn.graphplatform.ai.document.persistence.ChunkRepository;
import vn.graphplatform.ai.document.persistence.DocumentRepository;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/**
 * Tài liệu của một đồ thị. Trong tài liệu có thể có bất cứ thứ gì, không chia theo loại đỉnh loại cạnh được, nên chỉ
 * người xem được cả đồ thị mới thấy.
 */
@Service
public class DocumentService {
    static final String TASK = "document";
    private static final int LONGEST_NAME = 200;

    /** @param vectors số đoạn đã tìm theo nghĩa được */
    public record Entry(Document document, int vectors) {}

    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final DocumentIndex index;
    private final AiGateway aiGateway;
    private final PermissionService permissions;
    private final BackgroundTasks tasks;

    DocumentService(
            DocumentRepository documents,
            ChunkRepository chunks,
            DocumentIndex index,
            AiGateway aiGateway,
            PermissionService permissions,
            BackgroundTasks tasks) {
        this.documents = documents;
        this.chunks = chunks;
        this.index = index;
        this.aiGateway = aiGateway;
        this.permissions = permissions;
        this.tasks = tasks;
    }

    public boolean readable(Graph graph) {
        return permissions.on(graph.space(), graph.name()).whole(Action.READ);
    }

    public boolean writable(Graph graph) {
        Access access = permissions.on(graph.space(), graph.name());
        return access.whole(Action.READ) && access.whole(Action.WRITE);
    }

    void checkReadable(Graph graph) {
        if (!readable(graph)) {
            throw forbidden("Tài liệu chỉ dành cho người xem được cả đồ thị");
        }
    }

    private void checkWritable(Graph graph) {
        if (!writable(graph)) {
            throw forbidden("Chỉ người ghi được mọi loại của đồ thị mới thêm và xóa được tài liệu");
        }
    }

    public List<Entry> list(Graph graph) {
        checkReadable(graph);
        Map<Long, Integer> vectors = aiGateway
                .name(ModelPurpose.EMBEDDING)
                .map(model -> documents.embedded(graph.id(), model).stream()
                        .collect(Collectors.toMap(
                                DocumentRepository.Embedded::documentId, DocumentRepository.Embedded::vectors)))
                .orElse(Map.of());
        return documents.findByGraphIdOrderByIdDesc(graph.id()).stream()
                .map(document -> new Entry(document, vectors.getOrDefault(document.id(), 0)))
                .toList();
    }

    public Document get(Graph graph, long id) {
        checkReadable(graph);
        return documents
                .findById(id)
                .filter(document -> document.graphId() == graph.id())
                .orElseThrow(() -> missing("Không có tài liệu %d", id));
    }

    public Page<Chunk> page(Document document, Paging paging) {
        return Page.of(
                chunks.page(document.id(), paging.offset(), paging.all() ? document.chunks() : paging.size()),
                document.chunks(),
                paging);
    }

    /** Mọi đoạn của một tài liệu, theo thứ tự. */
    public List<String> contents(Document document) {
        return chunks.findByDocumentIdOrderBySeq(document.id()).stream()
                .map(Chunk::content)
                .toList();
    }

    /**
     * Thêm tài liệu. Tìm theo từ được ngay; vector thì tính ở nền sau, nếu quản trị viên đã bật.
     *
     * @param replace có tài liệu trùng tên thì thay, không thì báo trùng
     */
    @Transactional
    public Document add(Graph graph, String name, byte[] file, boolean replace) {
        checkWritable(graph);
        String title = name == null ? "" : name.strip();
        check(!title.isEmpty() && title.length() <= LONGEST_NAME, "Tên tài liệu dài từ 1 đến %d ký tự", LONGEST_NAME);
        List<String> parts = TextSplitter.split(TextReader.read(file));
        Optional<Document> old = documents.findByGraphIdAndName(graph.id(), title);
        if (old.isPresent()) {
            if (!replace) {
                throw conflict("Đã có tài liệu tên '%s'", title);
            }
            documents.delete(old.get());
        }
        Document document = documents.save(new Document(
                null, graph.id(), title, file.length, parts.size(), 1, null, CurrentUser.name(), LocalDateTime.now()));
        chunks.saveAll(IntStream.range(0, parts.size())
                .mapToObj(i -> new Chunk(null, document.id(), i + 1, parts.get(i), null, null))
                .toList());
        if (aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).isEmpty()) {
            submit(graph);
        }
        return document;
    }

    @Transactional
    public void delete(Graph graph, long id) {
        checkWritable(graph);
        documents.delete(get(graph, id));
    }

    /** Tính vector cho những đoạn chưa có, hoặc có rồi nhưng của mô hình khác. */
    @Transactional
    public Task embed(Graph graph) {
        checkWritable(graph);
        aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).ifPresent(reason -> {
            throw conflict("%s", reason);
        });
        check(
                chunks.countWithoutVector(
                                graph.id(),
                                aiGateway.name(ModelPurpose.EMBEDDING).orElseThrow())
                        > 0,
                "Mọi tài liệu đều đã tìm theo nghĩa được");
        return submit(graph);
    }

    private Task submit(Graph graph) {
        // Tác vụ đang đợi tới lượt sẽ làm luôn cả tài liệu vừa thêm.
        return tasks.last(graph, TASK)
                .filter(last -> last.status() == Task.Status.NEW)
                .orElseGet(() -> tasks.submit(graph, TASK, "Tính vector cho tài liệu", Map.of()));
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        documents.deleteByGraph(event.graph().id());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void afterGraphDeleted(GraphDeleted event) {
        index.forget(event.graph().id());
    }

    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        documents.forget(event.username());
    }

    /** Tên các tài liệu này, để ghi nguồn cho từng đoạn. */
    Map<Long, String> names(List<Chunk> found) {
        return documents
                .findAllById(found.stream().map(Chunk::documentId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Document::id, Document::name));
    }

    /** Các đoạn theo đúng thứ tự số hiệu đưa vào. Đoạn vừa bị xóa thì không có trong kết quả. */
    List<Chunk> chunks(List<Long> ids) {
        Map<Long, Chunk> found = chunks.findAllById(ids).stream().collect(Collectors.toMap(Chunk::id, chunk -> chunk));
        return new ArrayList<>(
                ids.stream().filter(found::containsKey).map(found::get).toList());
    }
}

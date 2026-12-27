package vn.graphplatform.ai.document.application;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.ai.document.domain.Chunk;
import vn.graphplatform.ai.document.integration.DocumentIndex;
import vn.graphplatform.ai.document.persistence.ChunkRepository;
import vn.graphplatform.ai.document.persistence.DocumentRepository;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/** Tính vector cho tài liệu ở nền. Đoạn nào xong là lưu ngay, nên bị dừng giữa chừng thì lần sau làm tiếp từ đó. */
@Component
class DocumentTask implements TaskHandler {
    private static final int TOGETHER = 32;

    private final ChunkRepository chunks;
    private final DocumentRepository documents;
    private final DocumentIndex index;
    private final AiGateway aiGateway;
    private final TransactionTemplate transaction;
    /** Hai tác vụ cùng chạy thì sẽ tính trùng nhau, mà mỗi lần tính có thể mất tiền, nên lần lượt từng cái. */
    private final ReentrantLock turn = new ReentrantLock();

    DocumentTask(
            ChunkRepository chunks,
            DocumentRepository documents,
            DocumentIndex index,
            AiGateway aiGateway,
            TransactionTemplate transaction) {
        this.chunks = chunks;
        this.documents = documents;
        this.index = index;
        this.aiGateway = aiGateway;
        this.transaction = transaction;
    }

    @Override
    public String type() {
        return DocumentService.TASK;
    }

    @Override
    public Object run(TaskRun task) throws InterruptedException {
        while (!turn.tryLock(1, TimeUnit.SECONDS)) {
            task.progress(0);
        }
        try {
            return Map.of("chunks", embed(task));
        } finally {
            turn.unlock();
        }
    }

    private long embed(TaskRun task) {
        long done = 0;
        Set<Long> touched = new HashSet<>();
        String problem = null;
        try {
            while (true) {
                String model = aiGateway.name(ModelPurpose.EMBEDDING).orElse("");
                List<Chunk> batch = chunks.withoutVector(task.graphId(), model, TOGETHER);
                if (batch.isEmpty()) {
                    return done;
                }
                batch.forEach(chunk -> touched.add(chunk.documentId()));
                List<float[]> vectors =
                        aiGateway.embed(batch.stream().map(Chunk::content).toList());
                transaction.executeWithoutResult(_ -> {
                    for (int i = 0; i < batch.size(); i++) {
                        chunks.embed(batch.get(i).id(), Chunk.bytes(vectors.get(i)), model);
                    }
                });
                done += batch.size();
                task.progress((int) (done * 100 / (done + chunks.countWithoutVector(task.graphId(), model))));
            }
        } catch (DomainException e) {
            problem = e.getMessage();
            throw e;
        } finally {
            String message = problem;
            transaction.executeWithoutResult(_ -> touched.forEach(id -> documents.changed(id, message)));
            // Chép sang chỉ mục luôn ở đây, để người tìm đầu tiên không phải chờ.
            index.update(task.graphId());
        }
    }
}

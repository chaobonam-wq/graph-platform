package vn.graphplatform.ai.document.application;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.graphplatform.ai.document.domain.Chunk;
import vn.graphplatform.ai.document.integration.DocumentIndex;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.error.DomainException;

/** Tìm những đoạn tài liệu liên quan tới một câu hỏi. */
@Service
public class DocumentSearch {
    /** Mỗi cách tìm lấy ngần này đoạn rồi mới trộn lại. */
    private static final int EACH = 40;
    /** Hằng số của cách trộn Reciprocal Rank Fusion, theo bài báo gốc. */
    private static final int RANK_BASE = 60;

    /** Một đoạn tìm được. */
    public record Found(long documentId, String document, int seq, String content) {}

    /** @param wordsOnly vì sao lần này chỉ tìm theo từ, null nếu tìm được cả theo nghĩa */
    public record Result(List<Found> found, String wordsOnly) {}

    private final DocumentService documents;
    private final DocumentIndex index;
    private final AiGateway aiGateway;

    DocumentSearch(DocumentService documents, DocumentIndex index, AiGateway aiGateway) {
        this.documents = documents;
        this.index = index;
        this.aiGateway = aiGateway;
    }

    /**
     * Tìm theo từ và theo nghĩa rồi trộn hai danh sách theo thứ hạng: điểm của hai cách tính khác hẳn nhau nên không
     * cộng thẳng được. Chưa có mô hình tạo vector, hoặc nó đang hỏng, thì vẫn tìm theo từ.
     */
    public Result search(Graph graph, String question, int limit) {
        documents.checkReadable(graph);
        List<Long> words = index.byWords(graph.id(), question, EACH);
        List<Long> meaning = List.of();
        String problem = aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).orElse(null);
        if (problem == null) {
            try {
                float[] vector = aiGateway.embedQuestion(question);
                meaning = index.byMeaning(
                        graph.id(), aiGateway.name(ModelPurpose.EMBEDDING).orElseThrow(), vector, EACH);
                if (meaning.isEmpty()) {
                    problem = "Tài liệu chưa được tính vector";
                }
            } catch (DomainException e) {
                problem = e.getMessage();
            }
        }
        List<Chunk> chunks = documents.chunks(fuse(words, meaning, limit));
        Map<Long, String> names = documents.names(chunks);
        return new Result(
                chunks.stream()
                        .map(chunk -> new Found(
                                chunk.documentId(),
                                names.getOrDefault(chunk.documentId(), ""),
                                chunk.seq(),
                                chunk.content()))
                        .toList(),
                problem);
    }

    /**
     * Mỗi danh sách cho một điểm là 1 / (60 + thứ hạng); đứng cao ở cả hai danh sách thì lên đầu. Bằng điểm thì tin
     * phần tìm theo nghĩa hơn: tìm theo từ dễ trúng nhầm vì những chữ ngắn hay gặp như "đi", "khi".
     */
    static List<Long> fuse(List<Long> words, List<Long> meaning, int limit) {
        Map<Long, Double> scores = new HashMap<>();
        for (List<Long> list : List.of(words, meaning)) {
            for (int i = 0; i < list.size(); i++) {
                scores.merge(list.get(i), 1.0 / (RANK_BASE + i + 1), Double::sum);
            }
        }
        Comparator<Long> best = Comparator.comparingDouble((Long id) -> -scores.get(id))
                .thenComparingInt(id -> meaning.contains(id) ? meaning.indexOf(id) : EACH);
        return scores.keySet().stream()
                .sorted(best.thenComparing(Comparator.naturalOrder()))
                .limit(limit)
                .toList();
    }
}

package vn.graphplatform.algorithm.similar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.stream.Collectors;
import vn.graphplatform.algorithm.olap.embedding.EmbeddingLayout;
import vn.graphplatform.algorithm.similar.SimilarResult.Named;
import vn.graphplatform.algorithm.similar.SimilarResult.Similar;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;
import vn.graphplatform.graphdata.model.Vertex;

/**
 * Một lần tìm đỉnh giống một đỉnh cho trước: chấm điểm mọi đỉnh cùng loại, rồi nói rõ những đỉnh đứng đầu giống ở đâu.
 */
public final class SimilarSearch {
    private static final int CHUNK = 5000;
    /** Nêu vài đỉnh chung và vài việc giống nhau là đủ hiểu vì sao. */
    private static final int SHARED = 5;

    private static final int ALIKE = 3;
    /** Điểm thấp hơn thế này thì chẳng khác gì hai đỉnh lấy bừa. */
    private static final double LEAST = 0.1;

    /** Nơi đọc các vector đã tính. */
    @FunctionalInterface
    public interface VectorReader {
        /**
         * @param from đọc từ vị trí này
         * @param count nhiều nhất chừng này vector
         */
        List<Row> read(long from, int count);
    }

    private record Scored(Object vertex, byte[] vector, double score) {}

    private final LimitedGraphSession view;
    private final EmbeddingLayout layout;
    private final Vertex asked;
    private final SimilarityScorer scorer;

    public SimilarSearch(LimitedGraphSession view, EmbeddingLayout layout, Vertex asked, SimilarityScorer scorer) {
        this.view = view;
        this.layout = layout;
        this.asked = asked;
        this.scorer = scorer;
    }

    /** Những đỉnh giống nhất, giống nhiều đứng trước. */
    public List<Similar> find(
            VectorReader vectors, EmbeddingLayout.Kind kind, List<SimilarityAspect> aspects, int limit) {
        return explain(best(vectors, kind, aspects, limit));
    }

    private List<Scored> best(
            VectorReader vectors, EmbeddingLayout.Kind kind, List<SimilarityAspect> aspects, int limit) {
        PriorityQueue<Scored> best = new PriorityQueue<>(Comparator.comparingDouble(Scored::score));
        long end = kind.first() + kind.size();
        for (long from = kind.first(); from < end; from += CHUNK) {
            for (Row row : vectors.read(from, (int) Math.min(CHUNK, end - from))) {
                view.budget().step();
                byte[] vector = (byte[]) row.value();
                double score = scorer.score(vector, aspects);
                boolean tooLow = score < LEAST || best.size() == limit && score <= best.peek().score;
                if (tooLow || row.vertex().equals(asked.id())) {
                    continue;
                }
                best.add(new Scored(row.vertex(), vector, score));
                if (best.size() > limit) {
                    best.poll();
                }
            }
        }
        return best.stream()
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .toList();
    }

    private List<Similar> explain(List<Scored> best) {
        VertexProfile mine = new VertexProfile(view, layout, asked);
        Map<String, Integer> sizes = layout.kinds().stream()
                .collect(Collectors.toMap(EmbeddingLayout.Kind::label, EmbeddingLayout.Kind::size));
        List<Similar> similar = new ArrayList<>();
        for (Scored scored : best) {
            // Đỉnh có thể đã bị xóa từ sau lúc tính vector.
            view.find(scored.vertex).ifPresent(vertex -> similar.add(explain(mine, vertex, scored, sizes)));
        }
        return similar;
    }

    /** @param sizes mỗi loại đỉnh có bao nhiêu đỉnh */
    private Similar explain(VertexProfile mine, Vertex vertex, Scored scored, Map<String, Integer> sizes) {
        VertexProfile other = new VertexProfile(view, layout, vertex);
        List<Object> shared = mine.shared(other);
        // Cùng quen một người đáng nói hơn cùng ở một tỉnh, nên đỉnh thuộc loại đông đứng trước.
        List<Named> named = shared.stream()
                .flatMap(id -> view.find(id).stream())
                .sorted(Comparator.comparingInt(one -> -sizes.getOrDefault(one.label(), 0)))
                .limit(SHARED)
                .map(this::named)
                .toList();
        return new Similar(
                named(vertex),
                SimilarityScorer.round(scored.score),
                scorer.scores(scored.vector),
                mine.direct(other),
                named,
                shared.size(),
                mine.alike(other).stream().limit(ALIKE).toList());
    }

    private Named named(Vertex vertex) {
        return new Named(
                vertex.id(),
                vertex.label(),
                view.schema().vertexLabel(vertex.label()).nameOf(vertex.properties()));
    }
}

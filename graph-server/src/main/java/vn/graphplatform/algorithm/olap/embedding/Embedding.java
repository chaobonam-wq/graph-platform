package vn.graphplatform.algorithm.olap.embedding;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.algorithm.olap.embedding.TypedGraph.Kind;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;

/**
 * Tính cho mỗi đỉnh một vector nói lên nó quan hệ với ai, hoạt động ra sao và có đặc điểm gì, để tìm được đỉnh giống
 * nhau. Xem {@link EmbeddingLayout}.
 */
@Component
class Embedding implements GlobalAlgorithm.Group {
    /** Các cột của những đỉnh cùng loại. */
    private record Columns(List<byte[]> activity, List<byte[]> numbers, List<byte[]> choices) {
        EmbeddingLayout.Kind describe(Kind kind) {
            return new EmbeddingLayout.Kind(
                    kind.name(), kind.first() + 1L, kind.size(), activity.size(), numbers.size(), choices.size());
        }

        byte[] vector(byte[] relations, int at) {
            byte[] vector = new byte[EmbeddingLayout.RELATIONS + activity.size() + numbers.size() + choices.size()];
            System.arraycopy(relations, 0, vector, 0, EmbeddingLayout.RELATIONS);
            int next = EmbeddingLayout.RELATIONS;
            for (List<byte[]> part : List.of(activity, numbers, choices)) {
                for (byte[] column : part) {
                    vector[next++] = column[at];
                }
            }
            return vector;
        }
    }

    private final JsonMapper json;

    Embedding(JsonMapper json) {
        this.json = json;
    }

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of(AlgorithmResults.VECTORS, this::run);
    }

    private AlgorithmOutcome run(AlgorithmRun algorithmRun) {
        TypedGraph graph = TypedGraph.load(algorithmRun);
        byte[][] relations = FastRp.of(algorithmRun, graph);
        List<Columns> columns = new ArrayList<>();
        for (Kind kind : graph.kinds) {
            algorithmRun.alive();
            List<byte[]> numbers = kind.numbers().stream()
                    .map(NumberColumn::standard)
                    .filter(Objects::nonNull)
                    .toList();
            columns.add(new Columns(
                    ActivityFeatures.of(graph, kind),
                    numbers,
                    kind.choices().stream()
                            .map(categoryColumn -> categoryColumn.codes)
                            .toList()));
        }
        List<EmbeddingLayout.Kind> kinds = IntStream.range(0, columns.size())
                .mapToObj(k -> columns.get(k).describe(graph.kinds.get(k)))
                .toList();
        Row layout = new Row(
                null, json.writeValueAsString(new EmbeddingLayout(LocalDateTime.now(), kinds, graph.ownerships)));
        Stream<Row> vectors = IntStream.range(0, columns.size()).boxed().flatMap(k -> {
            Kind kind = graph.kinds.get(k);
            return IntStream.range(0, kind.size())
                    .mapToObj(at -> new Row(
                            graph.ids[kind.first() + at], columns.get(k).vector(relations[kind.first() + at], at)));
        });
        return AlgorithmOutcome.rows(
                        false, Stream.concat(Stream.of(layout), vectors).iterator())
                .with("vertices", graph.size())
                .with(
                        "owned",
                        graph.ownerships.stream()
                                .map(EmbeddingLayout.Ownership::label)
                                .collect(Collectors.joining(", ")));
    }
}

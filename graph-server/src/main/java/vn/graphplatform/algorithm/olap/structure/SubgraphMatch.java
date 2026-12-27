package vn.graphplatform.algorithm.olap.structure;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import vn.graphplatform.algorithm.olap.engine.AlgorithmOutcome;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.GlobalAlgorithm;
import vn.graphplatform.graphdata.api.AlgorithmResults.Row;
import vn.graphplatform.graphdata.model.Vertex;

/** Tìm mọi chỗ trong đồ thị khớp với một mẫu nhỏ. Hai đỉnh của mẫu phải ứng với hai đỉnh khác nhau. */
@Component
class SubgraphMatch implements GlobalAlgorithm.Group {
    private static final int MOST = 100_000;

    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("subgraph_match", SubgraphMatch::run);
    }

    private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
        String pattern = algorithmRun.algorithmParameters.text("subgraph.pattern");
        check(pattern != null, "Hãy nhập mẫu cần tìm");
        long most = algorithmRun.algorithmParameters.whole("subgraph.max_results", 1000, 1, MOST);
        List<Row> rows = new ArrayList<>();
        boolean[] more = {false};
        List<Integer> places = new ArrayList<>();
        List<String> names = algorithmRun.match(pattern, values -> {
            // Mẫu có thể đặt tên cho cả cạnh, nhưng kết quả chỉ ghi đỉnh nên cũng chỉ lấy tên cột của đỉnh.
            if (places.isEmpty()) {
                IntStream.range(0, values.size())
                        .filter(i -> values.get(i) instanceof Vertex)
                        .forEach(places::add);
            }
            List<Object> ids = values.stream()
                    .filter(Vertex.class::isInstance)
                    .map(value -> ((Vertex) value).id())
                    .toList();
            check(!ids.isEmpty(), "Hãy đặt tên cho các đỉnh trong mẫu, ví dụ (a)-[:knows]->(b)");
            if (new HashSet<>(ids).size() < ids.size()) {
                return true;
            }
            more[0] = rows.size() == most;
            if (!more[0]) {
                rows.add(new Row(ids.getFirst(), ids));
            }
            return !more[0];
        });
        List<String> columns =
                places.isEmpty() ? names : places.stream().map(names::get).toList();
        return AlgorithmOutcome.rows(false, rows)
                .with("found", rows.size())
                .with("limit_reached", more[0])
                .with("columns", columns);
    }
}

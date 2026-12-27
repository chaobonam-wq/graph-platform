package vn.graphplatform.ingest.load;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.ingest.load.Mapping.EdgeRule;
import vn.graphplatform.ingest.load.Mapping.Rule;
import vn.graphplatform.ingest.load.Mapping.VertexRule;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Chia một đợt dòng thành nhiều phần ghi được cùng lúc. Những dòng sửa cùng một đỉnh hoặc cạnh luôn ở cùng một phần và
 * giữ đúng thứ tự, nên kết quả giống hệt như ghi lần lượt từ trên xuống. Chỉ so chữ trong ô, nên có thể sót; sót thì
 * kho dữ liệu thấy hai phần đụng nhau và báo lại.
 */
final class Splitter {
    /** Phần nhỏ hơn thế này thì chia ra cũng không nhanh hơn. */
    private static final int SMALLEST = 250;

    /** Hai dòng có cùng giá trị ở những cột này là cùng sửa một thứ. */
    private record Key(String what, List<String> columns) {}

    private final Mapping mapping;
    private final List<Key> keys = new ArrayList<>();

    /**
     * @param vertices đợt này có ghi đỉnh không
     * @param edges đợt này có ghi cạnh không
     * @param ends có coi hai dòng cùng trỏ tới một đỉnh là đụng nhau không. Đỉnh ấy thường có sẵn rồi, khi đó không cần
     */
    Splitter(Mapping mapping, Schema schema, boolean vertices, boolean edges, boolean ends) {
        this.mapping = mapping;
        if (vertices) {
            for (VertexRule rule : mapping.vertices()) {
                VertexLabel label = schema.vertexLabel(rule.label());
                if (!ends && Mapping.refers(rule, label)) {
                    continue;
                }
                add(
                        "đỉnh " + label.name(),
                        rule.id() == null ? columns(rule, label.primaryKeys()) : List.of(rule.id()));
                addUnique(rule, label);
            }
        }
        if (edges) {
            for (EdgeRule rule : mapping.edges()) {
                EdgeLabel label = schema.edgeLabel(rule.label());
                add(
                        "cạnh " + label.name(),
                        Stream.of(rule.source(), rule.target(), columns(rule, label.sortKeys()))
                                .flatMap(List::stream)
                                .toList());
                addUnique(rule, label);
                if (!vertices) {
                    continue;
                }
                // Đỉnh ở đầu cạnh có thể do một dòng khác trong đợt này tạo ra, nên phải ghi sau dòng đó.
                add("đỉnh " + label.sourceLabel(), rule.source());
                add("đỉnh " + label.targetLabel(), rule.target());
            }
        }
    }

    private static List<String> columns(Rule rule, List<String> properties) {
        return properties.stream()
                .map(rule.fields()::get)
                .filter(Objects::nonNull)
                .toList();
    }

    private void addUnique(Rule rule, Label label) {
        label.propertyIndexes().stream()
                .filter(index -> index.type() == Index.Type.UNIQUE)
                .forEach(index -> add("chỉ mục " + index.name(), columns(rule, index.fields())));
    }

    private void add(String what, List<String> columns) {
        if (!columns.isEmpty()) {
            keys.add(new Key(what, columns));
        }
    }

    List<List<SourceRow>> split(List<SourceRow> rows, int most) {
        int count = Math.min(most, rows.size() / SMALLEST);
        if (count < 2) {
            return List.of(rows);
        }
        int[] leaders = groups(rows);
        int[] sizes = new int[leaders.length];
        for (int leader : leaders) {
            sizes[leader]++;
        }
        int[] places = new int[leaders.length];
        Arrays.fill(places, -1);
        int[] loads = new int[count];
        List<List<SourceRow>> parts = Stream.generate(() -> (List<SourceRow>) new ArrayList<SourceRow>())
                .limit(count)
                .toList();
        for (int i = 0; i < leaders.length; i++) {
            int leader = leaders[i];
            if (places[leader] < 0) {
                places[leader] = IntStream.range(0, count)
                        .reduce((a, b) -> loads[b] < loads[a] ? b : a)
                        .orElseThrow();
                loads[places[leader]] += sizes[leader];
            }
            parts.get(places[leader]).add(rows.get(i));
        }
        return parts.stream().filter(part -> !part.isEmpty()).toList();
    }

    /** Dòng nào cùng nhóm với dòng nào: trả về số thứ tự của dòng đại diện cho nhóm. Đây là thuật toán union-find. */
    private int[] groups(List<SourceRow> rows) {
        int[] leaders = IntStream.range(0, rows.size()).toArray();
        Map<Object, Integer> first = new HashMap<>();
        for (int i = 0; i < leaders.length; i++) {
            for (Key key : keys) {
                for (Object value : values(key, rows.get(i))) {
                    Integer other = first.putIfAbsent(value, i);
                    if (other != null) {
                        leaders[leader(leaders, i)] = leader(leaders, other);
                    }
                }
            }
        }
        for (int i = 0; i < leaders.length; i++) {
            leaders[i] = leader(leaders, i);
        }
        return leaders;
    }

    private static int leader(int[] leaders, int i) {
        while (leaders[i] != i) {
            leaders[i] = leaders[leaders[i]];
            i = leaders[i];
        }
        return i;
    }

    private List<Object> values(Key key, SourceRow sourceRow) {
        if (sourceRow.problem() != null) {
            return List.of();
        }
        List<Object> values = new ArrayList<>();
        values.add(key.what());
        for (String column : key.columns()) {
            Object value = mapping.value(column, sourceRow);
            if (value == null) {
                return List.of();
            }
            // Một ô chứa cả danh sách thì mỗi phần tử là một đỉnh.
            if (value instanceof List<?> many && key.columns().size() == 1) {
                return many.stream()
                        .filter(Objects::nonNull)
                        .<Object>map(one -> List.of(key.what(), SourceRow.text(one)))
                        .toList();
            }
            values.add(SourceRow.text(value));
        }
        return List.of(values);
    }
}

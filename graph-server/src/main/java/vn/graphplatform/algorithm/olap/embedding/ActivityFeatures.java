package vn.graphplatform.algorithm.olap.embedding;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.IntUnaryOperator;
import vn.graphplatform.algorithm.olap.embedding.TypedGraph.Kind;
import vn.graphplatform.algorithm.olap.embedding.TypedGraph.Relation;

/**
 * Mỗi đỉnh hoạt động nhiều ít ra sao: với từng loại quan hệ, nó có bao nhiêu cạnh và số ghi trên cạnh trung bình là bao
 * nhiêu. Việc của những thứ nó làm chủ được kể cho nó, nên số tiền chuyển đi từ mọi tài khoản của một người là của
 * người đó.
 */
final class ActivityFeatures {
    private ActivityFeatures() {}

    /** Các cột của những đỉnh loại này. */
    static List<byte[]> of(TypedGraph graph, Kind kind) {
        List<NumberColumn> columns = new ArrayList<>();
        for (Relation relation : graph.relations) {
            for (TypedGraph.End end : relation.ends()) {
                if (end.kind() == kind) {
                    add(columns, relation, kind.size(), edge -> end.vertices()[edge] - kind.first());
                } else if (graph.owns(kind, end.kind())) {
                    add(columns, relation, kind.size(), edge -> place(graph, kind, end.vertices()[edge]));
                }
            }
        }
        for (Kind owned : graph.kinds) {
            if (!graph.owns(kind, owned)) {
                continue;
            }
            for (NumberColumn numberColumn : owned.numbers()) {
                if (!numberColumn.even()) {
                    columns.add(numberColumn.mean(kind.size(), i -> place(graph, kind, owned.first() + i)));
                }
            }
        }
        // Chuyến đi nào cũng có đúng một nơi đi và một nơi đến, nên ba cột đếm giống hệt nhau. Giữ một, để một việc
        // không được tính ba lần.
        List<byte[]> different = new ArrayList<>();
        columns.stream()
                .map(NumberColumn::standard)
                .filter(Objects::nonNull)
                .filter(column -> different.stream().noneMatch(known -> Arrays.equals(known, column)))
                .forEach(different::add);
        return different;
    }

    private static int place(TypedGraph graph, Kind kind, int vertex) {
        return graph.owner[vertex] < 0 ? -1 : graph.owner[vertex] - kind.first();
    }

    private static void add(List<NumberColumn> columns, Relation relation, int size, IntUnaryOperator place) {
        double[] count = new double[size];
        for (int edge = 0; edge < relation.size(); edge++) {
            int at = place.applyAsInt(edge);
            if (at >= 0) {
                count[at]++;
            }
        }
        columns.add(new NumberColumn(relation.name(), false, count));
        relation.numbers().stream()
                .filter(numberColumn -> !numberColumn.even())
                .forEach(numberColumn -> columns.add(numberColumn.mean(size, place)));
    }
}

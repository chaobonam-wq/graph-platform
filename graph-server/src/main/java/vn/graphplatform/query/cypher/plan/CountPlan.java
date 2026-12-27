package vn.graphplatform.query.cypher.plan;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;

/**
 * Câu chỉ hỏi có bao nhiêu đỉnh hoặc cạnh của vài loại, như {@code MATCH (n:người) RETURN count(n)}. Câu như vậy chỉ
 * cần đếm khóa trong kho, không đọc nội dung, nên đồ thị lớn cũng không vượt giới hạn đọc.
 *
 * @param labels đếm những loại này, rỗng là mọi loại
 * @param column tên cột kết quả
 */
public record CountPlan(boolean edges, List<String> labels, String column) {

    /** Rỗng nếu câu hỏi nhiều hơn một phép đếm. */
    public static Optional<CountPlan> of(Schema schema, Clause.Statement statement) {
        if (statement.parts().size() != 1 || statement.parts().getFirst().size() != 2) {
            return Optional.empty();
        }
        if (!(statement.parts().getFirst().getFirst() instanceof Clause.Match match)
                || match.optional()
                || match.where() != null
                || match.patterns().size() != 1) {
            return Optional.empty();
        }
        if (!(statement.parts().getFirst().getLast() instanceof Clause.Project project)
                || project.columns().size() != 1
                || project.everything()
                || project.skip() != null
                || project.limit() != null
                || !project.order().isEmpty()) {
            return Optional.empty();
        }
        Pattern pattern = match.patterns().getFirst();
        Clause.Column column = project.columns().getFirst();
        if (!counts(column.value(), pattern)) {
            return Optional.empty();
        }
        if (pattern.edges().isEmpty()) {
            Pattern.Node node = pattern.nodes().getFirst();
            return node.properties().isEmpty()
                    ? Optional.of(new CountPlan(false, node.labels(), column.name()))
                    : Optional.empty();
        }
        return pattern.edges().size() == 1 ? edges(schema, pattern, column.name()) : Optional.empty();
    }

    /** {@code count(*)}, hoặc count của một đỉnh, cạnh trong mẫu: những thứ này không bao giờ null. */
    private static boolean counts(Expr value, Pattern pattern) {
        if (!(value instanceof Expr.Call call) || !call.function().equals("count") || call.distinct()) {
            return false;
        }
        if (call.arguments().isEmpty()) {
            return true;
        }
        return call.arguments().getFirst() instanceof Expr.Variable(String name)
                && Stream.concat(
                                pattern.nodes().stream().map(Pattern.Node::variable),
                                pattern.edges().stream().map(Pattern.Edge::variable))
                        .anyMatch(name::equals);
    }

    private static Optional<CountPlan> edges(Schema schema, Pattern pattern, String column) {
        Pattern.Edge edge = pattern.edges().getFirst();
        Pattern.Node left = pattern.nodes().getFirst();
        Pattern.Node right = pattern.nodes().getLast();
        boolean plain = !edge.many()
                && edge.direction() != Direction.BOTH
                && edge.properties().isEmpty()
                && left.properties().isEmpty()
                && right.properties().isEmpty()
                && pattern.choice() == Pattern.Choice.EVERY
                && !left.variable().equals(right.variable());
        if (!plain) {
            return Optional.empty();
        }
        Pattern.Node source = edge.direction() == Direction.OUT ? left : right;
        Pattern.Node target = edge.direction() == Direction.OUT ? right : left;
        Stream<EdgeLabel> asked = edge.labels().isEmpty()
                ? schema.edgeLabels().stream()
                : edge.labels().stream().flatMap(label -> schema.family(schema.edgeLabel(label)).stream());
        // Loại của hai đầu do schema quy định, nên chỉ cần giữ những loại cạnh nối đúng hai loại đỉnh đang hỏi.
        Set<String> labels = asked.filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .filter(label -> (source.labels().isEmpty() || source.labels().contains(label.sourceLabel()))
                        && (target.labels().isEmpty() || target.labels().contains(label.targetLabel())))
                .map(EdgeLabel::name)
                .collect(Collectors.toSet());
        return labels.isEmpty() ? Optional.empty() : Optional.of(new CountPlan(true, List.copyOf(labels), column));
    }
}

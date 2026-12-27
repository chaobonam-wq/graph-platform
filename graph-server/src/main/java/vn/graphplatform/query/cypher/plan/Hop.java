package vn.graphplatform.query.cypher.plan;

import java.util.List;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.syntax.Pattern.Choice;

/**
 * Một cạnh của mẫu, kèm hai đỉnh ở hai đầu.
 *
 * @param labels tên mọi loại cạnh khớp được, đã kể cả loại con; rỗng là mọi loại
 * @param pattern mẫu chứa cạnh này
 */
record Hop(Pattern.Edge edge, List<String> labels, Pattern.Node left, Pattern.Node right, Pattern pattern) {
    boolean shortest() {
        return pattern.choice() != Choice.EVERY;
    }

    /** Viết lại như trong câu, ví dụ {@code (a)-[:quen]->(b)}. */
    String text() {
        return ExprText.of(left) + ExprText.of(edge) + ExprText.of(right);
    }
}

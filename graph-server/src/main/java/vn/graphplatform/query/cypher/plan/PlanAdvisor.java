package vn.graphplatform.query.cypher.plan;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.query.model.QueryPlan.Advice;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/** Gom lời khuyên để người viết sửa câu hoặc thêm chỉ mục cho nhanh hơn. */
final class PlanAdvisor {
    /** Từ chừng này dòng thì mới đáng khuyên thêm chỉ mục. */
    private static final int MANY_ROWS = 1000;

    private final Schema schema;
    private final Set<Advice> advice = new LinkedHashSet<>();

    PlanAdvisor(Schema schema) {
        this.schema = schema;
    }

    List<Advice> advice() {
        return List.copyOf(advice);
    }

    /** Mẫu có một phần không nối với những phần đã tìm trước đó. */
    void adviseDisconnected(SearchStart start) {
        boolean linkedByCondition = start.hints().stream()
                .anyMatch(hint -> !ExprVariables.of(hint.value()).isEmpty());
        if (!linkedByCondition) {
            add("Các phần của mẫu không nối với nhau, nên mỗi dòng của phần trước lại phải ghép với mọi " + start.text()
                    + ". Hãy nối chúng bằng một cạnh hoặc một điều kiện");
        }
    }

    /** @param conditions những điều kiện của câu chưa được xét, có thể nhờ chỉ mục giúp */
    void adviseSlowStart(SearchStart start, AccessPath path, List<Expr> conditions) {
        if (path.direct() || path.index() != null || path.reads() < MANY_ROWS) {
            return;
        }
        if (start.labels().isEmpty()) {
            String example = start.isNode() ? "(n:`tên loại`)" : "-[:`tên loại`]->";
            add("Chưa nói rõ loại của " + start.text() + " nên phải đọc cả đồ thị. Hãy ghi loại vào, ví dụ " + example);
            return;
        }
        for (String name : start.labels()) {
            Label label = start.isNode() ? schema.vertexLabel(name) : schema.edgeLabel(name);
            for (Expr condition : conditions) {
                IndexAdvisor.advise(schema, label, condition, start.variable()).ifPresent(advice::add);
            }
        }
    }

    void adviseUnlimitedWalk(Hop hop) {
        if (hop.edge().many() && hop.edge().most() == Long.MAX_VALUE) {
            add("Mẫu " + ExprText.of(hop.edge())
                    + " không có số bước tối đa nên có thể đi khắp đồ thị. Hãy đặt giới hạn, ví dụ *1..3");
        }
    }

    private void add(String text) {
        advice.add(new Advice(text, null));
    }
}

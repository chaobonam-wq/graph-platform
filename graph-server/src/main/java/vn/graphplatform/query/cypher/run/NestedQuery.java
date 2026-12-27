package vn.graphplatform.query.cypher.run;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.query.cypher.value.Row;

/**
 * {@code CALL { … }}: với mỗi dòng, chạy trọn câu bên trong rồi ghép từng kết quả của nó vào dòng đó. Câu bên trong
 * không RETURN gì thì dòng đi tiếp như cũ.
 */
final class NestedQuery implements RowConsumer {
    private final QueryPipeline inner;
    private final List<RowConsumer> parts;
    /** Mỗi phần của câu bên trong thấy những biến nào của câu bên ngoài. */
    private final List<List<String>> visible;

    private final Set<String> added = new LinkedHashSet<>();
    private final Map<String, VariableKind> after;

    private RowConsumer next;
    private Row outer;
    private boolean wanted;

    /** @param operations nơi ghi các bước của câu bên trong */
    NestedQuery(
            Clause.Nested call, Map<String, VariableKind> scope, QueryContext context, OperationRecorder operations) {
        List<Map<String, VariableKind>> scopes = call.statement().parts().stream()
                .map(part -> scopeOf(call, part, scope))
                .toList();
        this.visible = scopes.stream().map(seen -> List.copyOf(seen.keySet())).toList();
        this.inner = QueryPipeline.nested(context, operations, call.statement(), this::found);
        this.parts = inner.build(call.statement(), scopes);
        this.after = new LinkedHashMap<>(scope);
        for (Map<String, VariableKind> columns : inner.returned()) {
            columns.forEach((name, kind) -> addColumn(name, kind, scope));
        }
    }

    /** Những biến mà phần này của câu bên trong nhìn thấy. */
    private static Map<String, VariableKind> scopeOf(
            Clause.Nested call, List<Clause> part, Map<String, VariableKind> scope) {
        Map<String, VariableKind> seen = new LinkedHashMap<>(scope);
        List<String> imports = importsOf(call, part);
        for (String name : imports) {
            check(name.equals("*") || scope.containsKey(name), "Chưa có biến '%s'", name);
        }
        if (!imports.contains("*")) {
            seen.keySet().retainAll(imports);
        }
        return seen;
    }

    /** Kiểu viết cũ: câu bên trong chỉ thấy những biến mà lệnh WITH đứng đầu nó nhắc tới. */
    private static List<String> importsOf(Clause.Nested call, List<Clause> part) {
        if (call.imports() != null) {
            return call.imports();
        }
        if (!(part.getFirst() instanceof Clause.Project first) || first.returning()) {
            return List.of();
        }
        if (first.everything()) {
            return List.of("*");
        }
        return first.columns().stream()
                .flatMap(column -> ExprVariables.of(column.value()).stream())
                .toList();
    }

    private void addColumn(String name, VariableKind kind, Map<String, VariableKind> scope) {
        check(!scope.containsKey(name), "Đã có biến '%s', hãy đặt tên khác cho cột mà CALL { … } trả về", name);
        after.merge(name, kind, (first, second) -> first == second ? first : VariableKind.VALUE);
        added.add(name);
    }

    /** Những biến có được sau khi chạy xong câu bên trong. */
    Map<String, VariableKind> after() {
        return after;
    }

    /** Nối mệnh đề sau vào. Chỉ làm được sau khi đã biết {@link #after}. */
    RowConsumer connectTo(RowConsumer following) {
        next = following;
        return this;
    }

    @Override
    public boolean row(Row row) {
        outer = row;
        wanted = true;
        for (int i = 0; i < parts.size(); i++) {
            if (wanted) {
                parts.get(i).row(row.only(visible.get(i)));
            }
            parts.get(i).end();
        }
        inner.forgetSentRows();
        return added.isEmpty() ? next.row(row) : wanted;
    }

    /** Câu bên trong vừa đưa ra một dòng. */
    private boolean found(Row result) {
        if (!wanted) {
            return false;
        }
        Row row = outer;
        for (String name : added) {
            row = row.with(name, result.get(name));
        }
        wanted = next.row(row);
        return wanted;
    }

    @Override
    public void end() {
        next.end();
    }
}

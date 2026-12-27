package vn.graphplatform.query.cypher.operator;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.query.cypher.check.AggregateCalls;
import vn.graphplatform.query.cypher.match.ExpressionEvaluator;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/**
 * WITH và RETURN có hàm gộp: các dòng giống nhau ở mọi cột không gộp thì vào chung một nhóm, mỗi nhóm cho ra một dòng.
 */
public final class Aggregation implements RowConsumer {
    /** @param size độ nặng của {@code keys} */
    public record Group(Row keys, long size, List<AggregateTotal> totals) {}

    private final ExpressionEvaluator evaluator;
    private final QueryMemory queryMemory;
    private final RetainedMemory retainedMemory;
    private final List<Clause.Column> keys = new ArrayList<>();
    /** Các lần gọi hàm gộp, kèm tên ẩn mang kết quả của nó. */
    private final Map<Expr, String> calls = new LinkedHashMap<>();

    private final List<Clause.Column> columns;
    private final RowConsumer next;
    private Map<Object, Group> groups = new LinkedHashMap<>();

    public Aggregation(
            ExpressionEvaluator evaluator, QueryMemory queryMemory, List<Clause.Column> columns, RowConsumer next) {
        this.evaluator = evaluator;
        this.queryMemory = queryMemory;
        this.retainedMemory = new RetainedMemory(queryMemory);
        this.next = next;
        for (Clause.Column column : columns) {
            if (AggregateCalls.isIn(column.value())) {
                AggregateCalls.of(column.value())
                        .forEach(call -> calls.putIfAbsent(call, Pattern.hidden("gộp " + calls.size())));
            } else {
                keys.add(column);
            }
        }
        Map<Expr, String> names = new LinkedHashMap<>(calls);
        keys.forEach(key -> names.put(key.value(), key.name()));
        this.columns = columns.stream()
                .map(column -> new Clause.Column(column.name(), column.value().withNames(names)))
                .toList();
        for (Clause.Column column : this.columns) {
            ExprVariables.of(column.value()).stream()
                    .filter(name -> !names.containsValue(name))
                    .findFirst()
                    .ifPresent(name -> {
                        throw bad(
                                "Cột '%s' trộn hàm gộp với '%s'. Hãy đưa phần không gộp thành một cột riêng",
                                column.name(), name);
                    });
        }
    }

    @Override
    public boolean row(Row row) {
        long mark = queryMemory.mark();
        Row values = Row.EMPTY;
        List<Object> key = new ArrayList<>();
        for (Clause.Column column : keys) {
            Object value = evaluator.value(column.value(), row);
            values = values.with(column.name(), value);
            key.add(CypherValues.key(value));
        }
        Group group = groups.get(key);
        if (group == null) {
            groups.put(key, group = new Group(values, retainedMemory.row(values), totals()));
        }
        for (AggregateTotal total : group.totals) {
            total.addFrom(row, evaluator, retainedMemory);
        }
        queryMemory.back(mark);
        return true;
    }

    private List<AggregateTotal> totals() {
        return calls.keySet().stream()
                .map(call -> new AggregateTotal((Expr.Call) call))
                .toList();
    }

    /** Lấy ra những nhóm đã gom được để giao cho luồng khác, còn mình thì trở về như lúc đầu. */
    public Map<Object, Group> release() {
        Map<Object, Group> released = groups;
        groups = new LinkedHashMap<>();
        retainedMemory.handOver();
        return released;
    }

    /** Ghép thêm những nhóm mà luồng khác gom từ các dòng đứng ngay sau những dòng đã có ở đây. */
    public void merge(Map<Object, Group> more) {
        more.forEach((key, group) -> {
            Group mine = groups.putIfAbsent(key, group);
            if (mine == null) {
                retainedMemory.keep(group.size
                        + group.totals.stream().mapToLong(AggregateTotal::size).sum());
                return;
            }
            for (int i = 0; i < mine.totals.size(); i++) {
                retainedMemory.keep(mine.totals.get(i).merge(group.totals.get(i)));
            }
        });
    }

    @Override
    public void end() {
        // Không có dòng nào thì count(*) vẫn phải trả về 0.
        if (groups.isEmpty() && keys.isEmpty()) {
            groups.put(List.of(), new Group(Row.EMPTY, 0, totals()));
        }
        for (Group group : groups.values()) {
            Row values = group.keys;
            int at = 0;
            for (String name : calls.values()) {
                values = values.with(name, group.totals.get(at++).result());
            }
            Row result = Row.EMPTY;
            for (Clause.Column column : columns) {
                result = result.with(column.name(), evaluator.value(column.value(), values));
            }
            if (!next.row(result)) {
                break;
            }
        }
        retainedMemory.clear();
        release();
        next.end();
    }
}

package vn.graphplatform.query.cypher.operator;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.query.cypher.match.ExpressionEvaluator;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.ExactSum;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/** Kết quả đang cộng dồn của một hàm gộp trong một nhóm. Giá trị null bị bỏ qua. */
final class AggregateTotal {
    private final Expr.Call call;
    /** Khi có DISTINCT: các giá trị khác nhau đã gặp, tới lúc lấy kết quả mới tính. Null là không có DISTINCT. */
    private final Map<Object, Object> different;

    private final List<Object> items = new ArrayList<>();
    /** Chỉ sum và avg mới cần. */
    private final ExactSum sum;

    private long count;
    private Object best;
    /** Độ nặng của những giá trị đang giữ. */
    private long size;

    AggregateTotal(Expr.Call call) {
        this.call = call;
        this.different = call.distinct() ? new LinkedHashMap<>() : null;
        this.sum = Set.of("sum", "avg").contains(call.function()) ? new ExactSum() : null;
    }

    long size() {
        return size;
    }

    /** Tính đối số của hàm trên dòng này rồi cộng thêm vào. {@code count(*)} không có đối số thì chỉ đếm dòng. */
    void addFrom(Row row, ExpressionEvaluator evaluator, RetainedMemory retainedMemory) {
        if (call.arguments().isEmpty()) {
            count++;
            return;
        }
        Object item = evaluator.value(call.arguments().getFirst(), row);
        if (item != null && add(item)) {
            size += retainedMemory.value(item);
        }
    }

    /** Trả về true nếu phải giữ giá trị này lại. */
    private boolean add(Object item) {
        if (different != null) {
            return different.putIfAbsent(CypherValues.key(item), item) == null;
        }
        count++;
        switch (call.function()) {
            case "sum", "avg" -> sum.add(number(item));
            case "min", "max" -> best = better(item);
            case "collect" -> {
                return items.add(item);
            }
            default -> {}
        }
        return false;
    }

    /** Hai giá trị ngang nhau thì giữ cái gặp trước. */
    private Object better(Object item) {
        if (best == null) {
            return item;
        }
        int sign = CypherValues.ORDER.compare(item, best);
        boolean better = call.function().equals("min") ? sign < 0 : sign > 0;
        return better ? item : best;
    }

    /** Ghép thêm phần đứng ngay sau. Trả về độ nặng phải giữ thêm. */
    long merge(AggregateTotal after) {
        long before = size;
        if (different != null) {
            after.different.forEach((key, item) -> {
                if (different.putIfAbsent(key, item) == null) {
                    size += 1 + QueryMemory.size(item);
                }
            });
            return size - before;
        }
        count += after.count;
        if (after.best != null) {
            best = better(after.best);
        }
        if (sum != null) {
            sum.add(after.sum);
        }
        items.addAll(after.items);
        size += after.size;
        return size - before;
    }

    Object result() {
        if (different != null) {
            if (call.function().equals("count")) {
                return (long) different.size();
            }
            AggregateTotal all = new AggregateTotal(new Expr.Call(call.function(), false, call.arguments()));
            different.values().forEach(all::add);
            return all.result();
        }
        return switch (call.function()) {
            case "count" -> count;
            case "sum" -> sum.result();
            case "avg" -> count == 0 ? null : (Object) (sum.doubleValue() / count);
            case "collect" -> Collections.unmodifiableList(items);
            default -> best;
        };
    }

    private Number number(Object item) {
        if (item instanceof Number number) {
            return number;
        }
        throw bad("Hàm %s() chỉ tính được số, không tính được %s", call.function(), CypherValues.describe(item));
    }
}

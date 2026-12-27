package vn.graphplatform.graphdata.index;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.store.session.StoreReader;

/** Chọn cách tìm: chỉ mục nào, đọc những đoạn khóa nào. Không đọc gì trong kho, chỉ nhìn vào khai báo và điều kiện. */
public final class IndexPlanner {
    /** Một cách dùng chỉ mục. {@code score} càng cao thì càng ít dòng phải đọc. */
    private record Choice(Index index, int score, List<Range> ranges) {}

    private IndexPlanner() {}

    /** Chọn chỉ mục giúp được nhiều điều kiện nhất. Không có cái nào thì đọc hết cả loại. */
    public static IndexPlan plan(Label label, List<Condition> conditions) {
        return plan(label.propertyIndexes(), conditions)
                .orElseGet(() -> new IndexPlan(
                        null, List.of(Range.prefix(ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id())))));
    }

    /** Rỗng nếu không chỉ mục nào giúp được gì. */
    public static Optional<IndexPlan> plan(List<Index> indexes, List<Condition> conditions) {
        return indexes.stream()
                .filter(index -> index.status() == Status.CREATED)
                .flatMap(index -> choice(index, conditions).stream())
                .max(Comparator.comparingInt(Choice::score))
                .map(best -> new IndexPlan(best.index(), best.ranges()));
    }

    /** Đọc hết một chỉ mục. */
    public static IndexPlan whole(Index index) {
        return new IndexPlan(index, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), List.of()))));
    }

    private static Optional<Choice> choice(Index index, List<Condition> conditions) {
        List<String> fields = index.fields();
        return switch (index.type()) {
            case UNIQUE -> {
                List<Object> values = equal(fields, conditions);
                yield values.size() < fields.size()
                        ? Optional.empty()
                        : Optional.of(new Choice(
                                index, 1000, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), values)))));
            }
            case SECONDARY -> {
                List<Object> values = equal(fields, conditions);
                yield values.isEmpty()
                        ? among(index, conditions)
                        : Optional.of(new Choice(
                                index,
                                10 * values.size(),
                                List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), values)))));
            }
            case RANGE, SHARD -> {
                List<Object> values = equal(fields, conditions);
                byte[] prefix = ElementCodec.indexPrefix(index.id(), values);
                int score = 10 * values.size();
                if (values.size() == fields.size()) {
                    yield Optional.of(new Choice(index, score, List.of(Range.prefix(prefix))));
                }
                Range range = between(index, values, fields.get(values.size()), conditions);
                if (range != null) {
                    yield Optional.of(new Choice(index, score + 5, List.of(range)));
                }
                yield values.isEmpty()
                        ? among(index, conditions)
                        : Optional.of(new Choice(index, score, List.of(Range.prefix(prefix))));
            }
            // Đọc theo từ dài nhất, vì từ dài thường hiếm hơn.
            case SEARCH ->
                find(conditions, fields.getFirst(), Operator.SEARCH)
                        .flatMap(search -> ((List<?>) search.value())
                                .stream().map(Object::toString).max(Comparator.comparingInt(String::length)))
                        .map(word -> new Choice(
                                index, 7, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), List.of(word))))));
        };
    }

    /** Thuộc tính đầu tiên của chỉ mục phải là một trong vài giá trị: đọc riêng từng giá trị. */
    private static Optional<Choice> among(Index index, List<Condition> conditions) {
        return find(conditions, index.fields().getFirst(), Operator.IN)
                .map(in -> new Choice(
                        index,
                        8,
                        ((List<?>) in.value())
                                .stream()
                                        .map(ElementRows::indexed)
                                        .distinct()
                                        .map(item -> Range.prefix(ElementCodec.indexPrefix(index.id(), List.of(item))))
                                        .toList()));
    }

    /** Giá trị của những thuộc tính đầu tiên trong chỉ mục mà điều kiện nói rõ là bằng bao nhiêu. */
    private static List<Object> equal(List<String> fields, List<Condition> conditions) {
        return fields.stream()
                .map(field -> find(conditions, field, Operator.EQ).or(() -> find(conditions, field, Operator.CONTAINS)))
                .takeWhile(Optional::isPresent)
                .map(condition -> ElementRows.indexed(condition.orElseThrow().value()))
                .toList();
    }

    /** Đoạn khóa ứng với các điều kiện lớn hơn, nhỏ hơn trên {@code field}. Null nếu không có điều kiện nào. */
    private static Range between(Index index, List<Object> before, String field, List<Condition> conditions) {
        byte[] all = ElementCodec.indexPrefix(index.id(), before);
        byte[] from = all;
        byte[] to = StoreReader.after(all);
        boolean found = false;
        for (Condition condition : conditions) {
            if (!condition.property().equals(field)) {
                continue;
            }
            byte[] at = ElementCodec.indexPrefix(
                    index.id(),
                    Stream.concat(before.stream(), Stream.of(condition.value())).toList());
            switch (condition.operator()) {
                case GT -> from = later(from, StoreReader.after(at));
                case GTE -> from = later(from, at);
                case LT -> to = earlier(to, at);
                case LTE -> to = earlier(to, StoreReader.after(at));
                default -> {
                    continue;
                }
            }
            found = true;
        }
        return found ? new Range(from, to) : null;
    }

    private static byte[] later(byte[] a, byte[] b) {
        return Arrays.compareUnsigned(a, b) >= 0 ? a : b;
    }

    private static byte[] earlier(byte[] a, byte[] b) {
        return Arrays.compareUnsigned(a, b) <= 0 ? a : b;
    }

    private static Optional<Condition> find(List<Condition> conditions, String property, Operator operator) {
        return conditions.stream()
                .filter(c -> c.property().equals(property) && c.operator() == operator)
                .findFirst();
    }
}

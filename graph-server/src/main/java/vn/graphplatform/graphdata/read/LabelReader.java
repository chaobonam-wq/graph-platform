package vn.graphplatform.graphdata.read;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.index.IndexLookup;
import vn.graphplatform.graphdata.index.IndexPlan;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.index.IndexPlanner;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.SearchEstimate;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreReader;

/** Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm. */
public final class LabelReader {
    private final ReadContext context;

    public LabelReader(ReadContext context) {
        this.context = context;
    }

    Stream<Element> find(Label label, List<Condition> conditions, Runnable each) {
        return ElementMatcher.typed(label, conditions)
                .map(typed -> candidates(label, typed, each)
                        .filter(stored -> ElementMatcher.matches(stored, label, typed))
                        .map(context.visibility()::show))
                .orElseGet(Stream::empty);
    }

    /** Chia việc của {@link #find} thành nhiều khúc. */
    Stream<ResultPart<Element>> parts(Label label, List<Condition> conditions, int most) {
        List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
        if (typed == null) {
            return Stream.empty();
        }
        if (label instanceof VertexLabel vertex && primaryId(vertex, typed) != null) {
            return Stream.of(each -> find(label, conditions, each));
        }
        return IndexLookup.parts(context.rows(), IndexPlanner.plan(label, typed), most).stream()
                .map(plan -> part(label, plan, typed));
    }

    private ResultPart<Element> part(Label label, IndexPlan plan, List<Condition> conditions) {
        return each -> candidates(label, plan, each)
                .filter(stored -> ElementMatcher.matches(stored, label, conditions))
                .map(context.visibility()::show);
    }

    /** Những đỉnh hoặc cạnh có thể khớp, null là không còn hoặc không được xem. */
    private Stream<StoredElement> candidates(Label label, List<Condition> conditions, Runnable each) {
        String id = label instanceof VertexLabel vertex ? primaryId(vertex, conditions) : null;
        if (id != null) {
            return Stream.of(ElementCodec.vertexKey(id)).peek(key -> each.run()).map(context.loader()::vertex);
        }
        return candidates(label, IndexPlanner.plan(label, conditions), each);
    }

    private Stream<StoredElement> candidates(Label label, IndexPlan plan, Runnable each) {
        ElementLoader loader = context.loader();
        boolean edge = label instanceof EdgeLabel;
        Stream<byte[]> keys = IndexLookup.owners(context.rows(), plan, each);
        return plan.index() == null ? loader.inOrder(edge, keys) : keys.map(key -> loader.at(edge, key));
    }

    public SearchEstimate estimate(Label label, List<Condition> conditions) {
        List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
        if (typed == null) {
            return new SearchEstimate(null, false, 0);
        }
        if (label instanceof VertexLabel vertex && primaryId(vertex, typed) != null) {
            return new SearchEstimate(null, true, 1);
        }
        IndexPlan plan = IndexPlanner.plan(label, typed);
        return new SearchEstimate(
                plan.index(),
                false,
                plan.ranges().stream()
                        .mapToLong(range -> context.rows().estimate(plan.table(), range.from(), range.to()))
                        .sum());
    }

    /** Điều kiện nói rõ mọi khóa chính thì tính ra ngay ID, không phải tìm. Thiếu khóa nào thì trả về null. */
    private static String primaryId(VertexLabel label, List<Condition> conditions) {
        if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
            return null;
        }
        Map<String, Object> known = new HashMap<>();
        conditions.stream().filter(c -> c.operator() == Operator.EQ).forEach(c -> known.put(c.property(), c.value()));
        boolean enough = label.primaryKeys().stream()
                .allMatch(key ->
                        known.containsKey(key) && !known.get(key).toString().isBlank());
        return enough ? Ids.primary(label, known) : null;
    }

    /**
     * Tối đa {@code limit} đỉnh hoặc cạnh đứng sau {@code after} và không quá {@code last}, theo thứ tự ID. Null là
     * không chặn đầu đó.
     */
    public List<Element> slice(Label label, String after, String last, int limit) {
        boolean edge = label instanceof EdgeLabel;
        byte[] prefix = ElementCodec.labelPrefix(edge, label.id());
        byte[] from = after == null ? prefix : behind(prefix, label, after);
        byte[] to = last == null ? StoreReader.after(prefix) : behind(prefix, label, last);
        try (Stream<StoredElement> all = context.loader()
                .inOrder(
                        edge,
                        RowScanner.scan(context.rows(), Table.LABEL, from, to)
                                .map(row -> ElementCodec.keyInLabel(row.key())))) {
            return all.filter(Objects::nonNull)
                    .map(context.visibility()::show)
                    .limit(limit)
                    .toList();
        }
    }

    /** Khóa đứng ngay sau dòng của đỉnh hoặc cạnh này trong bảng LABEL. */
    private byte[] behind(byte[] prefix, Label label, String id) {
        byte[] key = label instanceof VertexLabel vertex
                ? ElementCodec.vertexKey(Ids.parse(vertex, id))
                : ElementCodec.outKey(EdgeId.parse(id, context.schema()));
        byte[] all = Arrays.copyOf(prefix, prefix.length + key.length + 1);
        System.arraycopy(key, 0, all, prefix.length, key.length);
        return all;
    }

    /**
     * Đếm hết, chia thành nhiều khúc. Loại có thời hạn thì phải mở từng thứ ra xem còn sống không, loại khác chỉ cần
     * đếm dòng.
     */
    public List<ToLongFunction<Runnable>> countParts(Label label, int most) {
        Schema schema = context.schema();
        boolean expires = label.ttl() != 0
                || label instanceof EdgeLabel edge
                        && edge.edgelabelType() != EdgeLabel.Type.PARENT
                        && (schema.vertexLabel(edge.sourceLabel()).ttl() != 0
                                || schema.vertexLabel(edge.targetLabel()).ttl() != 0);
        if (expires) {
            return parts(label, List.of(), most).map(LabelReader::countAlive).toList();
        }
        byte[] prefix = ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id());
        return IndexLookup.cut(context.rows(), Table.LABEL, new Range(prefix, StoreReader.after(prefix)), most).stream()
                .map(this::countRows)
                .toList();
    }

    private static ToLongFunction<Runnable> countAlive(ResultPart<Element> part) {
        return each -> part.open(each).mapToLong(found -> 1).sum();
    }

    private ToLongFunction<Runnable> countRows(Range range) {
        return each -> RowScanner.scan(context.rows(), Table.LABEL, range.from(), range.to())
                .peek(row -> each.run())
                .mapToLong(row -> 1)
                .sum();
    }

    /** Đếm dòng, dừng lại khi đủ {@code limit}. */
    public long count(Label label, long limit) {
        byte[] prefix = ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id());
        try (KeyRangeScan keyRangeScan = context.rows().prefix(Table.LABEL, prefix)) {
            long count = 0;
            while (count < limit && keyRangeScan.next()) {
                count++;
            }
            return count;
        }
    }
}

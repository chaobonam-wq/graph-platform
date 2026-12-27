package vn.graphplatform.graphdata.read;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.index.IndexLookup;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/** Đọc các cạnh quanh một đỉnh. Chúng nằm liền nhau trong kho nên chỉ là đọc một đoạn khóa, không phải tìm. */
public final class AdjacencyReader {
    private final ReadContext context;

    public AdjacencyReader(ReadContext context) {
        this.context = context;
    }

    /** @param labels trống là mọi loại */
    public Stream<Edge> edges(Object vertex, Direction direction, List<EdgeLabel> labels) {
        return switch (direction) {
            case OUT -> edges(vertex, false, labels);
            case IN -> edges(vertex, true, labels);
            case BOTH -> Stream.concat(edges(vertex, false, labels), edges(vertex, true, labels));
        };
    }

    private Stream<Edge> edges(Object vertex, boolean incoming, List<EdgeLabel> labels) {
        return edges(
                prefixes(vertex, context.full(), labels).map(prefix -> new Range(prefix, StoreReader.after(prefix))),
                incoming);
    }

    /**
     * Chia việc đọc thành nhiều khúc.
     *
     * @param after chỉ lấy những cạnh đứng sau cạnh này, là một cạnh của chính đỉnh này theo chiều này; null là lấy hết
     */
    public List<ResultPart<Edge>> parts(
            Object vertex, boolean incoming, List<EdgeLabel> labels, EdgeId after, int most) {
        byte[] key = after == null ? null : keyOf(after, incoming);
        return prefixes(vertex, context.full(), labels)
                .dropWhile(prefix -> key != null && !starts(key, prefix))
                .map(prefix ->
                        new Range(key != null && starts(key, prefix) ? behind(key) : prefix, StoreReader.after(prefix)))
                .flatMap(
                        range -> IndexLookup.cut(context.rows(), incoming ? Table.IN : Table.OUT, range, most).stream())
                .map(range -> part(range, incoming))
                .toList();
    }

    private ResultPart<Edge> part(Range range, boolean incoming) {
        return each -> edges(Stream.of(range), incoming).peek(edge -> each.run());
    }

    private static byte[] keyOf(EdgeId edge, boolean incoming) {
        return incoming ? ElementCodec.inKey(edge) : ElementCodec.outKey(edge);
    }

    private static boolean starts(byte[] key, byte[] prefix) {
        return key.length >= prefix.length && Arrays.equals(key, 0, prefix.length, prefix, 0, prefix.length);
    }

    /** Khóa đứng ngay sau khóa này. */
    private static byte[] behind(byte[] key) {
        return Arrays.copyOf(key, key.length + 1);
    }

    private Stream<Edge> edges(Stream<Range> ranges, boolean incoming) {
        Schema full = context.full();
        Table table = incoming ? Table.IN : Table.OUT;
        return RowScanner.chain(ranges, range -> RowScanner.scan(context.rows(), table, range.from(), range.to()))
                .map(entry -> ElementCodec.edge(full, entry.key(), entry.value(), incoming))
                .filter(context.visibility()::visible)
                .map(stored -> (Edge) context.visibility().show(stored));
    }

    /** Phần đầu khóa của các cạnh cần đọc, mỗi loại một phần. */
    static Stream<byte[]> prefixes(Object vertex, Schema full, List<EdgeLabel> labels) {
        return labels.isEmpty()
                ? Stream.of(ElementCodec.edgesOf(vertex, full, null))
                : labels.stream().map(label -> ElementCodec.edgesOf(vertex, full, label));
    }
}

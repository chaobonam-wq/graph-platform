package vn.graphplatform.graphdata.read;

import java.util.List;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.index.IndexLookup;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;

/** Đọc cạnh: theo ID, hoặc tìm theo loại và điều kiện. Cạnh quanh một đỉnh thì ở {@link AdjacencyReader}. */
public final class EdgeReader {
    private static final Range WHOLE = new Range(new byte[0], null);

    private final ReadContext context;
    private final LabelReader labels;

    public EdgeReader(ReadContext context, LabelReader labels) {
        this.context = context;
        this.labels = labels;
    }

    /** Null là không có, hoặc không được xem. */
    public Edge find(EdgeId id) {
        StoredElement stored = context.loader().edge(ElementCodec.outKey(id));
        return stored == null ? null : (Edge) context.visibility().show(stored);
    }

    public Stream<Edge> search(Search search, Runnable each) {
        if (search.labels().isEmpty() && search.conditions().isEmpty()) {
            return all(WHOLE, each);
        }
        return RowScanner.chain(labels(search), label -> labels.find(label, search.conditions(), each))
                .map(Edge.class::cast);
    }

    /** Chia việc của {@link #search} thành nhiều khúc. */
    public List<ResultPart<Edge>> parts(Search search, int most) {
        if (search.labels().isEmpty() && search.conditions().isEmpty()) {
            return IndexLookup.cut(context.rows(), Table.OUT, WHOLE, most).stream()
                    .<ResultPart<Edge>>map(range -> each -> all(range, each))
                    .toList();
        }
        return labels(search)
                .flatMap(label -> labels.parts(label, search.conditions(), most))
                .<ResultPart<Edge>>map(
                        resultPart -> each -> resultPart.open(each).map(Edge.class::cast))
                .toList();
    }

    /** Mọi cạnh trong một đoạn khóa. */
    private Stream<Edge> all(Range range, Runnable each) {
        return RowScanner.scan(context.rows(), Table.OUT, range.from(), range.to())
                .peek(entry -> each.run())
                .map(entry -> ElementCodec.edge(context.full(), entry.key(), entry.value(), false))
                .filter(context.visibility()::visible)
                .map(stored -> (Edge) context.visibility().show(stored));
    }

    /** Những loại cạnh cần tìm. Hỏi loại cha là hỏi mọi loại con. */
    private Stream<EdgeLabel> labels(Search search) {
        Schema schema = context.schema();
        Stream<EdgeLabel> labels = search.labels().isEmpty()
                ? schema.edgeLabels().stream()
                : search.labels().stream()
                        .map(schema::edgeLabel)
                        .flatMap(label -> schema.family(label).stream())
                        .distinct();
        return labels.filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT);
    }
}

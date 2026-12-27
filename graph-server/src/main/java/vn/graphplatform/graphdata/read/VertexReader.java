package vn.graphplatform.graphdata.read;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.graphdata.index.IndexLookup;
import vn.graphplatform.graphdata.index.IndexPlan;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.olap.OlapProperties;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;
import vn.graphplatform.store.model.Table;

/** Đọc đỉnh: theo ID, hoặc tìm theo loại và điều kiện. Đỉnh trả ra đã kèm kết quả tính toán cần hiện. */
public final class VertexReader {
    private static final Range WHOLE = new Range(new byte[0], null);

    private final ReadContext context;
    private final LabelReader labels;

    public VertexReader(ReadContext context, LabelReader labels) {
        this.context = context;
        this.labels = labels;
    }

    /** Null là không có, hoặc không được xem. */
    public Vertex find(Object id) {
        StoredElement stored = context.loader().vertex(ElementCodec.vertexKey(id));
        return stored == null ? null : shown(stored);
    }

    public Stream<Vertex> search(Search search, Runnable each) {
        if (search.labels().isEmpty() && search.conditions().isEmpty()) {
            return all(WHOLE, each);
        }
        IndexPlan olap = olap(search);
        if (olap != null) {
            return olap(olap, search, each);
        }
        return RowScanner.chain(labels(search), label -> labels.find(label, search.conditions(), each))
                .map(this::shown);
    }

    /** Chia việc của {@link #search} thành nhiều khúc. */
    public List<ResultPart<Vertex>> parts(Search search, int most) {
        if (search.labels().isEmpty() && search.conditions().isEmpty()) {
            return IndexLookup.cut(context.rows(), Table.VERTEX, WHOLE, most).stream()
                    .<ResultPart<Vertex>>map(range -> each -> all(range, each))
                    .toList();
        }
        IndexPlan olap = olap(search);
        if (olap != null) {
            return IndexLookup.parts(context.rows(), olap, most).stream()
                    .<ResultPart<Vertex>>map(plan -> each -> olap(plan, search, each))
                    .toList();
        }
        return labels(search)
                .flatMap(label -> labels.parts(label, search.conditions(), most))
                .<ResultPart<Vertex>>map(
                        resultPart -> each -> resultPart.open(each).map(this::shown))
                .toList();
    }

    /** Mọi đỉnh trong một đoạn khóa. */
    private Stream<Vertex> all(Range range, Runnable each) {
        return RowScanner.scan(context.rows(), Table.VERTEX, range.from(), range.to())
                .peek(entry -> each.run())
                .map(entry -> ElementCodec.vertex(context.full(), entry.key(), entry.value()))
                .filter(context.visibility()::visible)
                .map(this::shown);
    }

    private Stream<Vertex> olap(IndexPlan plan, Search search, Runnable each) {
        return IndexLookup.owners(context.rows(), plan, each)
                .map(context.loader()::vertex)
                .filter(stored -> fits(stored, search))
                .map(this::shown);
    }

    /**
     * Như {@link #search}, nhưng đọc từng phần: mỗi yêu cầu một phần, chỗ đọc tiếp do {@link CursorPagination} ghi lại.
     */
    public ResultSlice<Vertex> search(Search search, String after, long limit, Runnable each) {
        CursorPagination pages = new CursorPagination(context, each);
        IndexPlan olap = olap(search);
        if (olap != null) {
            return shown(pages.olap(olap, stored -> fits(stored, search), after, limit));
        }
        return shown(
                search.labels().isEmpty() && search.conditions().isEmpty()
                        ? pages.all(after, limit)
                        : pages.search(labels(search).toList(), search.conditions(), after, limit));
    }

    private Stream<VertexLabel> labels(Search search) {
        Schema schema = context.schema();
        return search.labels().isEmpty()
                ? schema.vertexLabels().stream()
                : search.labels().stream().distinct().map(schema::vertexLabel);
    }

    /**
     * Cách tìm khi có điều kiện về thuộc tính OLAP, null là không có. Thuộc tính đó không của riêng loại nào nên phải
     * tìm từ chính nó.
     */
    private IndexPlan olap(Search search) {
        return OlapProperties.plan(
                context.full(), search.conditions(), context.results().any());
    }

    /** Đỉnh tìm được qua thuộc tính OLAP có đúng loại và khớp mọi điều kiện không. */
    private boolean fits(StoredElement stored, Search search) {
        return stored != null
                && (search.labels().isEmpty()
                        || search.labels().contains(stored.label().name()))
                && context.matcher().matches(shown(stored), search.conditions());
    }

    private Vertex shown(StoredElement stored) {
        return shown(context.visibility().show(stored));
    }

    private Vertex shown(Element vertex) {
        return context.results().on((Vertex) vertex);
    }

    public ResultSlice<Vertex> shown(ResultSlice<Element> found) {
        return new ResultSlice<>(found.items().stream().map(this::shown).toList(), found.next());
    }

    /** ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID. */
    public static Object id(VertexLabel label, List<?> keys) {
        if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
            return Ids.parse(label, keys.getFirst());
        }
        Map<String, Object> known = new HashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            String key = label.primaryKeys().get(i);
            known.put(key, Values.parse(label.property(key).orElseThrow(), keys.get(i)));
        }
        return Ids.primary(label, known);
    }
}

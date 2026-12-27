package vn.graphplatform.graphdata.read;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.index.IndexPlan;
import vn.graphplatform.graphdata.index.IndexPlanner;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.RowScanner.Entry;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.store.model.Table;

/**
 * Đọc một danh sách đỉnh lớn thành nhiều phần, mỗi phần một yêu cầu, mà không giữ gì trên máy chủ ở giữa. Chỗ đọc tiếp
 * chính là khóa của dòng cuối cùng đã đọc. Thứ được thêm hay xóa giữa hai lần đọc có thể có hoặc không có trong kết
 * quả, những thứ còn lại có đúng một lần.
 */
public final class CursorPagination {
    /** Một đoạn khóa cần đọc, và cách tìm ra đỉnh từ một dòng của nó; null là dòng này không khớp. */
    private record Source(Table table, byte[] from, byte[] to, Function<Entry, StoredElement> read) {
        boolean has(byte[] key) {
            return Arrays.compareUnsigned(key, from) >= 0 && (to == null || Arrays.compareUnsigned(key, to) < 0);
        }
    }

    /** Dòng cuối cùng đã đọc: nằm ở đoạn thứ mấy và có khóa gì. */
    private record Position(int source, byte[] key) {
        static Position parse(String text, List<Source> sources) {
            try {
                int dot = text.indexOf('.');
                Position position = new Position(
                        Integer.parseInt(text.substring(0, dot)),
                        Base64.getUrlDecoder().decode(text.substring(dot + 1)));
                // Khóa nằm ngoài đoạn nghĩa là câu hỏi đã khác, hoặc chỉ mục vừa thay đổi.
                if (sources.get(position.source()).has(position.key())) {
                    return position;
                }
            } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
                // Báo lỗi chung ở dưới.
            }
            throw bad("Chỗ đọc tiếp '%s' không còn đúng, hãy đọc lại từ đầu", text);
        }

        @Override
        public String toString() {
            return source + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(key);
        }
    }

    private final ReadContext context;
    private final Runnable each;

    /** @param each được gọi ở mỗi dòng đọc được, để đếm và để dừng giữa chừng */
    public CursorPagination(ReadContext context, Runnable each) {
        this.context = context;
        this.each = each;
    }

    /** Mọi đỉnh. */
    ResultSlice<Element> all(String after, long limit) {
        return read(
                List.of(new Source(
                        Table.VERTEX,
                        new byte[0],
                        null,
                        entry -> ElementCodec.vertex(context.full(), entry.key(), entry.value()))),
                after,
                limit);
    }

    /** Những đỉnh thuộc các loại này và khớp điều kiện. Thứ tự các loại phải như nhau ở mọi lần đọc. */
    ResultSlice<Element> search(List<VertexLabel> labels, List<Condition> conditions, String after, long limit) {
        return read(labels.stream().flatMap(label -> sources(label, conditions)).toList(), after, limit);
    }

    /** Những đỉnh khớp điều kiện, tìm từ một thuộc tính OLAP. */
    ResultSlice<Element> olap(IndexPlan plan, Predicate<StoredElement> fits, String after, long limit) {
        return read(
                plan.ranges().stream()
                        .map(range -> new Source(plan.table(), range.from(), range.to(), entry -> {
                            StoredElement found = context.loader().at(false, plan.owner(entry.key(), entry.value()));
                            return fits.test(found) ? found : null;
                        }))
                        .toList(),
                after,
                limit);
    }

    private Stream<Source> sources(VertexLabel label, List<Condition> conditions) {
        List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
        if (typed == null) {
            return Stream.empty();
        }
        IndexPlan plan = IndexPlanner.plan(label, typed);
        return plan.ranges().stream()
                .map(range -> new Source(plan.table(), range.from(), range.to(), entry -> {
                    StoredElement found = context.loader().at(false, plan.owner(entry.key(), entry.value()));
                    return ElementMatcher.matches(found, label, typed) ? found : null;
                }));
    }

    private ResultSlice<Element> read(List<Source> sources, String after, long limit) {
        Position start = after == null || after.isEmpty() ? new Position(0, null) : Position.parse(after, sources);
        List<Element> items = new ArrayList<>();
        Position last = null;
        for (int i = start.source(); i < sources.size(); i++) {
            Source source = sources.get(i);
            // Khóa đứng ngay sau khóa cuối cùng là chính nó thêm một byte 0.
            byte[] from = i == start.source() && start.key() != null
                    ? Arrays.copyOf(start.key(), start.key().length + 1)
                    : source.from();
            try (Stream<Entry> rows = RowScanner.scan(context.rows(), source.table(), from, source.to())) {
                for (Entry row : (Iterable<Entry>) rows::iterator) {
                    each.run();
                    StoredElement found = source.read().apply(row);
                    if (!context.visibility().visible(found)) {
                        continue;
                    }
                    if (items.size() == limit) {
                        return new ResultSlice<>(items, String.valueOf(last));
                    }
                    items.add(context.visibility().show(found));
                    last = new Position(i, row.key());
                }
            }
        }
        return new ResultSlice<>(items, null);
    }
}

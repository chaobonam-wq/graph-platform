package vn.graphplatform.graphdata.index;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.index.IndexPlan.Range;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/** Đi theo một {@link IndexPlan} để ra những đỉnh, cạnh có thể khớp. */
public final class IndexLookup {
    /** Khúc ít dòng hơn thế này thì tự đọc còn nhanh hơn là chia cho luồng khác. */
    private static final int WORTH = 1000;

    private IndexLookup() {}

    /** Khóa ở bảng chính của chúng. {@code each} được gọi ở mỗi dòng đọc được, để đếm và để dừng giữa chừng. */
    public static Stream<byte[]> owners(StoreReader rows, IndexPlan plan, Runnable each) {
        return RowScanner.chain(
                        plan.ranges().stream(), range -> RowScanner.scan(rows, plan.table(), range.from(), range.to()))
                .peek(entry -> each.run())
                .map(entry -> plan.owner(entry.key(), entry.value()));
    }

    /** Chia một cách tìm thành nhiều khúc theo đúng thứ tự, mỗi đoạn khóa thành nhiều nhất {@code most} khúc. */
    public static List<IndexPlan> parts(StoreReader rows, IndexPlan plan, int most) {
        List<Range> ranges = plan.ranges();
        // Nhiều đoạn, ví dụ từ một điều kiện IN dài, thì chia theo số đoạn, không hỏi kho từng đoạn nặng bao nhiêu.
        if (ranges.size() > 1) {
            int size = Math.ceilDiv(ranges.size(), most);
            return IntStream.range(0, Math.ceilDiv(ranges.size(), size))
                    .mapToObj(at -> new IndexPlan(
                            plan.index(), ranges.subList(at * size, Math.min(ranges.size(), (at + 1) * size))))
                    .toList();
        }
        return ranges.stream()
                .flatMap(range -> cut(rows, plan.table(), range, most).stream())
                .map(range -> new IndexPlan(plan.index(), List.of(range)))
                .toList();
    }

    /** Cắt một đoạn khóa. Đoạn ngắn thì để nguyên. */
    public static List<Range> cut(StoreReader rows, Table table, Range range, int most) {
        long parts = Math.min(most, rows.estimate(table, range.from(), range.to()) / WORTH);
        if (parts < 2) {
            return List.of(range);
        }
        List<Range> cut = new ArrayList<>();
        byte[] from = range.from();
        for (byte[] to : rows.split(table, from, range.to(), (int) parts)) {
            cut.add(new Range(from, to));
            from = to;
        }
        cut.add(new Range(from, range.to()));
        return cut;
    }
}

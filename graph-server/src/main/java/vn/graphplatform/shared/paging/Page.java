package vn.graphplatform.shared.paging;

import java.util.List;
import java.util.function.Function;

/** Một trang của danh sách. */
public record Page<T>(List<T> records, long total, long current, long size, long pages) {
    public static <T> Page<T> of(List<T> records, long total, Paging paging) {
        long size = paging.all() ? total : paging.size();
        return new Page<>(
                records, total, paging.all() ? 1 : paging.page(), size, size == 0 ? 0 : (total + size - 1) / size);
    }

    /** Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. */
    public static <T> Page<T> cut(List<T> all, Paging paging) {
        List<T> records = paging.all()
                ? all
                : all.stream().skip(paging.offset()).limit(paging.size()).toList();
        return of(records, all.size(), paging);
    }

    public <R> Page<R> map(Function<? super T, ? extends R> change) {
        return new Page<>(records.stream().<R>map(change).toList(), total, current, size, pages);
    }
}

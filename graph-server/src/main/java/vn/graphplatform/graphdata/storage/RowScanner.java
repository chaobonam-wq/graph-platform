package vn.graphplatform.graphdata.storage;

import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreReader;

/** Đọc các dòng của kho thành {@link Stream}, bên nhận lấy tới đâu thì đọc tới đó chứ không nạp hết vào bộ nhớ. */
public final class RowScanner {
    /** Một dòng vừa đọc được từ kho. */
    public record Entry(byte[] key, byte[] value) {}

    private RowScanner() {}

    public static Stream<Entry> scan(StoreReader rows, Table table, byte[] from, byte[] to) {
        KeyRangeScan keyRangeScan = rows.scan(table, from, to);
        return StreamSupport.stream(
                        new Spliterators.AbstractSpliterator<Entry>(Long.MAX_VALUE, 0) {
                            @Override
                            public boolean tryAdvance(Consumer<? super Entry> action) {
                                if (keyRangeScan.next()) {
                                    action.accept(new Entry(keyRangeScan.key(), keyRangeScan.value()));
                                    return true;
                                }
                                return false;
                            }
                        },
                        false)
                .onClose(keyRangeScan::close);
    }

    /**
     * Như {@link Stream#flatMap}, nhưng lấy từng phần tử một. Bản của Java đọc hết cả nhóm vào bộ nhớ khi bên gọi dùng
     * {@link Stream#iterator}, mà một nhóm ở đây có thể là cả triệu cạnh.
     */
    public static <T, R> Stream<R> chain(Stream<T> groups, Function<T, Stream<R>> open) {
        final class Chained extends Spliterators.AbstractSpliterator<R> {
            private final Spliterator<T> rest = groups.spliterator();
            private Stream<R> group = Stream.empty();
            private Spliterator<R> items = group.spliterator();

            Chained() {
                super(Long.MAX_VALUE, 0);
            }

            @Override
            public boolean tryAdvance(Consumer<? super R> action) {
                while (!items.tryAdvance(action)) {
                    group.close();
                    if (!rest.tryAdvance(next -> group = open.apply(next))) {
                        return false;
                    }
                    items = group.spliterator();
                }
                return true;
            }
        }
        Chained chained = new Chained();
        return StreamSupport.stream(chained, false).onClose(() -> chained.group.close());
    }
}

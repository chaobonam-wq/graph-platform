package vn.graphplatform.catalog.application;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import vn.graphplatform.catalog.model.Graph;

/**
 * Nhớ bản mới nhất của từng đồ thị, vì mỗi lần đọc hay ghi đỉnh đều phải hỏi tới. Đồ thị nào đang có người đổi thì ai
 * hỏi cũng đọc thẳng từ SQL, nên ngay khi thay đổi được chốt là không còn ai thấy bản cũ.
 */
final class KnownGraphs {
    /**
     * @param generation thế hệ lúc bắt đầu đọc bản này. Khác thế hệ hiện tại thì coi như chưa nhớ
     * @param turn tăng mỗi khi một thay đổi bắt đầu hoặc kết thúc, để bản đọc được từ trước đó không bị nhớ nhầm
     * @param changing số giao dịch đang đổi đồ thị này
     * @param graph null là chưa nhớ
     */
    private record Known(long generation, long turn, int changing, Graph graph) {
        static final Known NOTHING = new Known(0, 0, 0, null);
    }

    private final Map<Long, Known> graphs = new ConcurrentHashMap<>();
    private final AtomicLong generation = new AtomicLong();

    /**
     * Quên mọi bản đã nhớ, kể cả những bản đang đọc dở. Không xóa {@link #graphs}, vì giao dịch nào đang đổi thì vẫn
     * đang đổi: xóa mất số đếm là lúc giao dịch đó xong sẽ đếm lệch.
     */
    void forget() {
        generation.incrementAndGet();
    }

    Optional<Graph> find(long id, Supplier<Optional<Graph>> load) {
        long started = generation.get();
        Known known = graphs.getOrDefault(id, Known.NOTHING);
        if (known.graph != null && known.generation == started) {
            return Optional.of(known.graph);
        }
        Optional<Graph> loaded = load.get();
        loaded.ifPresent(graph -> graphs.compute(id, (key, now) -> {
            Known current = now == null ? Known.NOTHING : now;
            boolean same = current.turn == known.turn && current.changing == 0 && current.generation <= started;
            return same ? new Known(started, known.turn, 0, graph) : now;
        }));
        return loaded;
    }

    /** Gọi trong giao dịch SQL, trước khi đổi. */
    void changing(long id) {
        turn(id, 1);
    }

    /** Gọi khi giao dịch đó đã xong, được hay không cũng vậy. */
    void changed(long id) {
        turn(id, -1);
    }

    private void turn(long id, int more) {
        graphs.compute(id, (key, now) -> {
            Known before = now == null ? Known.NOTHING : now;
            return new Known(before.generation, before.turn + 1, before.changing + more, null);
        });
    }
}

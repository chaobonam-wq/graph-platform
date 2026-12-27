package vn.graphplatform.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.catalog.model.Graph;

class KnownGraphsTest {
    private final KnownGraphs known = new KnownGraphs();

    private static Graph version(long version) {
        return new Graph(1L, "s", "g", "g", "kho", version, false, false, Graph.Changes.OFF, "x", null);
    }

    private long read(long inSql) {
        return known.find(1, () -> Optional.of(version(inSql))).orElseThrow().version();
    }

    @Test
    @DisplayName("CHU-9: bản đồ thị nhớ trong bộ nhớ được dùng lại, đang có người đổi thì đọc thẳng từ SQL")
    void remembers() {
        assertThat(read(1)).isEqualTo(1);
        assertThat(read(99)).as("đã nhớ").isEqualTo(1);
        known.changing(1);
        assertThat(read(2)).isEqualTo(2);
        known.changing(1);
        known.changed(1);
        assertThat(read(3)).as("còn một người đang đổi").isEqualTo(3);
        assertThat(read(4)).isEqualTo(4);
        known.changed(1);
        assertThat(read(5)).isEqualTo(5);
        assertThat(read(99)).isEqualTo(5);
        assertThat(known.find(2, Optional::empty)).isEmpty();
        assertThat(known.find(2, () -> Optional.of(version(7)))).isPresent();
    }

    @Test
    @DisplayName("CHU-9: đọc SQL xong mà trong lúc đó có người đổi thì không nhớ bản vừa đọc")
    void forgetsWhatIsLate() {
        known.find(1, () -> {
            known.changing(1);
            known.changed(1);
            return Optional.of(version(1));
        });
        assertThat(read(2)).isEqualTo(2);
    }

    @Test
    @DisplayName("CHU-9: vừa thành máy chính thì bản đọc dở từ trước đó không được "
            + "nhớ, vì máy chính cũ có thể đã đổi đồ thị")
    void dropsReadsFromBeforeTakingOver() {
        known.find(1, () -> {
            known.forget();
            return Optional.of(version(1));
        });
        assertThat(read(2)).isEqualTo(2);
        assertThat(read(99)).as("bản đọc sau khi thành máy chính thì nhớ").isEqualTo(2);
        known.forget();
        assertThat(read(3)).isEqualTo(3);
    }

    @Test
    @DisplayName("CHU-9: thành máy chính trong lúc có người đang đổi thì vẫn biết là đang có người đổi, xong "
            + "thì nhớ lại được như thường")
    void keepsCountingThroughTakeOver() {
        known.changing(1);
        known.forget();
        assertThat(read(1)).isEqualTo(1);
        assertThat(read(2)).as("còn người đang đổi nên chưa được nhớ").isEqualTo(2);
        known.changed(1);
        assertThat(read(3)).isEqualTo(3);
        assertThat(read(99)).as("đã nhớ").isEqualTo(3);

        known.changing(1);
        assertThat(read(4)).as("người đổi sau đó vẫn được tính đúng").isEqualTo(4);
        assertThat(read(5)).isEqualTo(5);
        known.changed(1);
        assertThat(read(6)).isEqualTo(6);
    }

    @Test
    @DisplayName("CHU-9: nhiều luồng cùng đọc và đổi, có lúc đổi máy chính, không ai "
            + "thấy bản cũ hơn bản đã chốt trước lúc hỏi")
    void neverStale() throws Exception {
        AtomicLong sql = new AtomicLong(1);
        AtomicBoolean done = new AtomicBoolean();
        AtomicInteger stale = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (int i = 0; i < 4; i++) {
                pool.submit(() -> {
                    while (!done.get()) {
                        long committed = sql.get();
                        long seen = known.find(1, () -> Optional.of(version(sql.get())))
                                .orElseThrow()
                                .version();
                        if (seen < committed) {
                            stale.incrementAndGet();
                        }
                    }
                });
            }
            Future<?> writer = pool.submit(() -> {
                for (int i = 0; i < 200_000; i++) {
                    if (i % 100 == 0) {
                        known.forget();
                    }
                    known.changing(1);
                    sql.incrementAndGet();
                    known.changed(1);
                }
            });
            writer.get();
            done.set(true);
        }
        assertThat(stale).hasValue(0);
        assertThat(known.find(1, () -> Optional.of(version(sql.get())))
                        .orElseThrow()
                        .version())
                .isEqualTo(sql.get());
    }
}

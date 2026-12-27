package vn.graphplatform.execution.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.execution.session.ParallelExecutor.Desk;
import vn.graphplatform.shared.error.DomainException;

/**
 * Việc ở đây là chép lại một dãy số. Chia thế nào, ai làm, hỏng ở đâu thì dãy số nhận được cũng phải đúng và đúng thứ
 * tự.
 */
class ParallelExecutorTest {
    /** Chép các số từ {@code from} tới ngay trước {@code to}. */
    private record Range(int from, int to) {}

    private final ExecutorService threads = Executors.newCachedThreadPool();

    @AfterEach
    void stop() {
        threads.shutdownNow();
    }

    private LimitedGraphSession view(int most, long reads) {
        HelperThreads helperThreads = new HelperThreads() {
            @Override
            public Duration patience() {
                return Duration.ZERO;
            }

            @Override
            public int most() {
                return most;
            }

            @Override
            public boolean run(Runnable work) {
                threads.execute(work);
                return true;
            }
        };
        return new LimitedGraphSession(
                null, new ExecutionBudget(Duration.ofSeconds(20), reads, () -> {}), 10, helperThreads);
    }

    /** Chép từng số, đọc mỗi số một lần. Có người rảnh thì để lại phần sau, chia làm nhiều khúc. */
    private static List<Integer> copy(LimitedGraphSession view, Range range, Desk<Range> desk) {
        List<Integer> copied = new ArrayList<>();
        for (int i = range.from; i < range.to; i++) {
            if (i > range.from && desk.hungry()) {
                int size = Math.ceilDiv(range.to - i, desk.parts());
                int start = i;
                desk.leave(IntStream.iterate(start, from -> from < range.to, from -> from + size)
                        .mapToObj(from -> new Range(from, Math.min(range.to, from + size)))
                        .toList());
                break;
            }
            view.budget().read();
            copied.add(i);
        }
        return copied;
    }

    /** Luồng chính: gom các số nhận được, thôi khi đủ {@code enough} số. */
    private static final class Collector implements ParallelExecutor.Lead<Range, List<Integer>> {
        private final LimitedGraphSession view;
        private final int enough;
        private final List<Integer> all = new ArrayList<>();

        Collector(LimitedGraphSession view, int enough) {
            this.view = view;
            this.enough = enough;
        }

        @Override
        public boolean work(Range range, Desk<Range> desk) {
            return take(copy(view, range, desk));
        }

        @Override
        public boolean take(List<Integer> copied) {
            all.addAll(copied);
            return all.size() < enough;
        }
    }

    private static List<Integer> numbers(int to) {
        return IntStream.range(0, to).boxed().toList();
    }

    @Test
    @DisplayName(
            "QRY-14: chia việc cho bao nhiêu luồng, có luồng làm hỏng hay không, thì kết quả vẫn đủ và đúng thứ tự")
    void keepsTheOrder() {
        for (int round = 0; round < 300; round++) {
            Random random = new Random(round);
            int most = random.nextInt(5);
            int total = 1 + random.nextInt(3000);
            LimitedGraphSession view = view(most, total);
            Collector collector = new Collector(view, Integer.MAX_VALUE);
            try (ParallelExecutor<Range, List<Integer>> parallelExecutor = view.crew(
                    own -> (range, desk) -> {
                        if (ThreadLocalRandom.current().nextInt(10) == 0) {
                            throw new IllegalStateException("hỏng");
                        }
                        return copy(own, range, desk);
                    },
                    collector)) {
                int at = 0;
                while (at < total && random.nextInt(20) > 0) {
                    int to = Math.min(total, at + random.nextInt(200));
                    assertThat(parallelExecutor.give(new Range(at, to))).isTrue();
                    at = to;
                }
                assertThat(parallelExecutor.finish(List.of(new Range(at, total))))
                        .isTrue();
            }
            assertThat(collector.all).as("lượt %d, %d luồng", round, most).isEqualTo(numbers(total));
            assertThat(view.budget().reads()).as("lượt %d", round).isEqualTo(total);
        }
    }

    @Test
    @DisplayName("QRY-14: nhiều luồng cùng đọc thì vẫn dừng đúng ở giới hạn của cả câu")
    void sharesOneLimit() {
        for (int round = 0; round < 100; round++) {
            LimitedGraphSession view = view(4, 999);
            Collector collector = new Collector(view, Integer.MAX_VALUE);
            try (ParallelExecutor<Range, List<Integer>> parallelExecutor =
                    view.crew(own -> (range, desk) -> copy(own, range, desk), collector)) {
                assertThatThrownBy(() -> parallelExecutor.finish(List.of(new Range(0, 400), new Range(400, 1000))))
                        .isInstanceOf(DomainException.class)
                        .hasMessageContaining("phải đọc hơn 999");
            }
        }
    }

    @Test
    @DisplayName("QRY-14: đủ kết quả thì thôi, và chỉ đi tiếp khi mọi luồng đã rời khỏi dữ liệu")
    void leavesNobodyBehind() {
        for (int round = 0; round < 100; round++) {
            LimitedGraphSession view = view(4, Long.MAX_VALUE);
            Collector collector = new Collector(view, 50);
            AtomicBoolean closed = new AtomicBoolean();
            AtomicInteger late = new AtomicInteger();
            try (ParallelExecutor<Range, List<Integer>> parallelExecutor = view.crew(
                    own -> (range, desk) -> {
                        List<Integer> copied = copy(own, range, desk);
                        if (closed.get()) {
                            late.incrementAndGet();
                        }
                        return copied;
                    },
                    collector)) {
                assertThat(parallelExecutor.finish(IntStream.range(0, 2000)
                                .mapToObj(i -> new Range(i * 10, i * 10 + 10))
                                .toList()))
                        .isFalse();
            }
            closed.set(true);
            assertThat(collector.all)
                    .startsWith(numbers(50).toArray(new Integer[0]))
                    .isEqualTo(numbers(collector.all.size()));
            assertThat(late).hasValue(0);
        }
    }

    @Test
    @DisplayName("QRY-14: một phần nặng hơn hẳn các phần khác thì cũng được chia cho nhiều luồng")
    void sharesOneHeavyPiece() {
        LimitedGraphSession view = view(3, Long.MAX_VALUE);
        Collector collector = new Collector(view, Integer.MAX_VALUE);
        AtomicInteger helped = new AtomicInteger();
        try (ParallelExecutor<Range, List<Integer>> parallelExecutor = view.crew(
                own -> (range, desk) -> {
                    helped.incrementAndGet();
                    return copy(own, range, desk);
                },
                collector)) {
            parallelExecutor.finish(List.of(new Range(0, 2_000_000)));
        }
        assertThat(collector.all).hasSize(2_000_000);
        assertThat(helped.get()).isGreaterThan(3);
        assertThat(view.budget().threads()).isEqualTo(4);
    }
}

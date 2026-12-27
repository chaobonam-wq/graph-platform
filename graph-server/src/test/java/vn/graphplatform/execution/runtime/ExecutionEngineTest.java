package vn.graphplatform.execution.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.shared.error.DomainException;

class ExecutionEngineTest {
    /** Giữ luồng ở bước mở kho, nơi không được phép ngắt luồng bằng interrupt. */
    private static final class SlowStore implements GraphDataService {
        final CountDownLatch opened = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        @Override
        public <T> T read(Graph graph, Function<GraphReadSession, T> work) {
            opened.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("Chưa cho mở kho");
                }
            } catch (InterruptedException e) {
                throw new AssertionError("Không được ngắt lúc đang mở kho", e);
            }
            return work.apply(null);
        }

        @Override
        public <T> T write(Graph graph, Function<GraphWriteSession, T> work) {
            throw new AssertionError("Không được ghi sau khi hết hạn");
        }

        @Override
        public boolean removeVertex(Graph graph, Object id) {
            throw new AssertionError();
        }
    }

    @Test
    @DisplayName("QRY-1: hết hạn trong hàng đợi thì trả lỗi ngay và không chạy muộn sau khi có luồng rảnh")
    void queueCountsTowardDeadline() throws Exception {
        SlowStore store = new SlowStore();
        QueryLimits.Limit limit = new QueryLimits.Limit(Duration.ofMillis(500), 100, 10);
        ExecutionEngine engine =
                new ExecutionEngine(store, new QueryLimits(1, 1, limit, limit), new RunningWorkRegistry());
        AtomicBoolean ran = new AtomicBoolean();
        try (var callers = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = callers.submit(() -> CurrentUser.asSystem(() -> engine.readNow(null, "đầu", view -> 1)));
            try {
                assertThat(store.opened.await(5, TimeUnit.SECONDS)).isTrue();
                var queued = callers.submit(
                        () -> CurrentUser.asSystem(() -> engine.runNow(null, "sau", view -> ran.getAndSet(true))));
                assertThatThrownBy(() -> queued.get(3, TimeUnit.SECONDS)).hasCauseInstanceOf(DomainException.class);
                assertThat(first.isDone()).isFalse();
            } finally {
                store.release.countDown();
            }
            assertThatThrownBy(() -> first.get(3, TimeUnit.SECONDS)).hasCauseInstanceOf(DomainException.class);
            int result = CurrentUser.asSystem(() -> engine.runNow(null, "mới", view -> 7));
            assertThat(result).isEqualTo(7);
            assertThat(ran).isFalse();
        } finally {
            engine.destroy();
        }
    }

    @Test
    @DisplayName("QRY-1: yêu cầu dừng đến lúc kiểm tra tác vụ phải có hiệu lực sau đoạn không được ngắt")
    void deferredStop() {
        try (var clock = Executors.newSingleThreadScheduledExecutor()) {
            try (var alarm = new TimeoutInterrupter(clock, Duration.ofDays(1), null)) {
                alarm.quietly(() -> {
                    alarm.ring();
                    assertThat(Thread.currentThread().isInterrupted()).isFalse();
                });
                assertThat(Thread.currentThread().isInterrupted()).isTrue();
            }
            assertThat(Thread.currentThread().isInterrupted()).isFalse();
        }
    }
}

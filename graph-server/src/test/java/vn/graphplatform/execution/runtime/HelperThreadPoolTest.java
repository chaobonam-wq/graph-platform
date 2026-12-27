package vn.graphplatform.execution.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.shared.runtime.LogTrace;

class HelperThreadPoolTest {
    private static final int CORES = Runtime.getRuntime().availableProcessors();

    @Test
    @DisplayName("QRY-14: luồng giúp tính cũng mang mã yêu cầu của người gọi")
    void carriesTrace() throws Exception {
        try (HelperThreadPool pool = new HelperThreadPool(2);
                LogTrace.Scope _ = LogTrace.start("query-17")) {
            var seen = new CompletableFuture<String>();
            assertThat(pool.run(() -> seen.complete(LogTrace.current()))).isTrue();
            assertThat(seen.get(5, TimeUnit.SECONDS)).isEqualTo("query-17");
        }
    }

    @Test
    @DisplayName("QRY-14: 0 là nửa số nhân, 1 là không ai giúp")
    void most() {
        try (HelperThreadPool half = new HelperThreadPool(0);
                HelperThreadPool none = new HelperThreadPool(1);
                HelperThreadPool three = new HelperThreadPool(3)) {
            assertThat(half.most()).isEqualTo(CORES / 2 < 2 ? 0 : CORES / 2);
            assertThat(none.most()).isZero();
            assertThat(three.most()).isEqualTo(3);
        }
    }

    @Test
    @DisplayName("QRY-14: cả máy chủ chỉ cho mượn một số luồng nhất định, hết thì câu tự chạy một mình, có "
            + "người trả thì lại mượn được")
    void seats() throws InterruptedException {
        int seats = Math.max(CORES, 3);
        CountDownLatch working = new CountDownLatch(seats);
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch again = new CountDownLatch(1);
        try (HelperThreadPool helperThreadPool = new HelperThreadPool(3)) {
            for (int i = 0; i < seats; i++) {
                assertThat(helperThreadPool.run(() -> {
                            working.countDown();
                            try {
                                go.await();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        }))
                        .isTrue();
            }
            assertThat(working.await(10, TimeUnit.SECONDS)).isTrue();
            assertThat(helperThreadPool.run(again::countDown)).isFalse();
            go.countDown();
            while (!helperThreadPool.run(again::countDown)) {
                Thread.onSpinWait();
            }
            assertThat(again.await(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}

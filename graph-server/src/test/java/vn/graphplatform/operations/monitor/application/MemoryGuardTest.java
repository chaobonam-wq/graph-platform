package vn.graphplatform.operations.monitor.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Số liệu bộ nhớ do bài kiểm thử đưa vào, nên kết quả không phụ thuộc máy ảo Java lúc đó đang giữ bao nhiêu. */
class MemoryGuardTest {
    private int cleanings;

    /** @param left phần vẫn bị giữ sau khi dọn kỹ */
    private MemoryGuard guard(double left) {
        return new MemoryGuard(0.9, () -> {
            cleanings++;
            return left;
        });
    }

    @Test
    @DisplayName("OPS-4: chưa quá ngưỡng thì không báo đầy và không dọn rác")
    void enough() {
        MemoryGuard guard = guard(0.1);
        guard.collected(0.9);
        assertThat(guard.isFull()).isFalse();
        assertThat(cleanings).isZero();
    }

    @Test
    @DisplayName("OPS-4: quá ngưỡng thì dọn kỹ một lần, dọn xong mà đủ chỗ thì không báo đầy")
    void enoughAfterCleaning() {
        MemoryGuard guard = guard(0.4);
        guard.collected(0.95);
        assertThat(guard.isFull()).isFalse();
        assertThat(guard.kept()).isEqualTo(0.4);
        assertThat(guard.isFull()).isFalse();
        assertThat(cleanings).isEqualTo(1);
    }

    @Test
    @DisplayName("OPS-4: dọn kỹ rồi vẫn đầy thì báo đầy, và không dọn dồn dập")
    void full() {
        MemoryGuard guard = guard(0.95);
        guard.collected(0.95);
        for (int i = 0; i < 3; i++) {
            assertThat(guard.isFull()).isTrue();
        }
        assertThat(cleanings).isEqualTo(1);
        guard.collected(0.5);
        assertThat(guard.isFull()).isFalse();
    }

    @Test
    @DisplayName("OPS-4: Java dọn rác xong thì số liệu được cập nhật")
    void hearsTheCollector() throws Exception {
        MemoryGuard guard = new MemoryGuard(0.9);
        guard.listen();
        try {
            System.gc();
            for (int i = 0; i < 1000 && guard.kept() == 0; i++) {
                Thread.sleep(10);
            }
            assertThat(guard.kept()).isGreaterThan(0).isLessThanOrEqualTo(1);
        } finally {
            guard.stopListening();
        }
    }
}

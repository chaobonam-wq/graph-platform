package vn.graphplatform.shared.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.transaction.CannotCreateTransactionException;

@Timeout(20)
class WriteBehindTest {
    private final List<Integer> written = Collections.synchronizedList(new ArrayList<>());

    @Test
    @DisplayName("Dòng nào rồi cũng được ghi, đúng thứ tự, không cần ai gọi")
    void writesByItself() throws Exception {
        CountDownLatch all = new CountDownLatch(1000);
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", batch -> {
            written.addAll(batch);
            batch.forEach(row -> all.countDown());
        })) {
            IntStream.range(0, 1000).forEach(rows::add);
            assertThat(all.await(10, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(written)
                .containsExactlyElementsOf(IntStream.range(0, 1000).boxed().toList());
    }

    @Test
    @DisplayName("Gọi flush xong là thấy mọi dòng đã thêm trước đó, kể cả khi đang có lô khác ghi dở")
    void flushSeesEverything() {
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", batch -> {
            pause();
            written.addAll(batch);
        })) {
            for (int i = 0; i < 20; i++) {
                rows.add(i);
                rows.flush();
                assertThat(written).contains(i);
            }
        }
    }

    @Test
    @DisplayName("Trong lúc ghi lô này thì các dòng mới dồn vào lô sau, nên số lần ghi ít hơn số dòng")
    void batchesWhileBusy() {
        AtomicInteger times = new AtomicInteger();
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", batch -> {
            times.incrementAndGet();
            pause();
            written.addAll(batch);
        })) {
            IntStream.range(0, 400).forEach(rows::add);
        }
        assertThat(written).hasSize(400);
        assertThat(times.get()).isLessThan(40);
    }

    @Test
    @DisplayName("Một dòng hỏng chỉ mất đúng dòng đó, các dòng cùng lô vẫn được ghi và không bị ghi hai lần")
    void oneBadRow() {
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", batch -> {
            if (batch.contains(37)) {
                throw new IllegalArgumentException("dòng hỏng");
            }
            written.addAll(batch);
        })) {
            IntStream.range(0, 100).forEach(rows::add);
        }
        assertThat(written).hasSize(99).doesNotContain(37).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Cơ sở dữ liệu không trả lời thì bỏ cả lô sau một lần chờ, và lần sau vẫn ghi tiếp được")
    void databaseAway() {
        AtomicInteger times = new AtomicInteger();
        try (WriteBehind<List<Integer>> rows = new WriteBehind<>("thử", batch -> {
            times.incrementAndGet();
            if (batch.getFirst().size() > 1) {
                throw new CannotCreateTransactionException("mất kết nối");
            }
            batch.forEach(written::addAll);
        })) {
            rows.add(List.of(1, 2));
            rows.flush();
            assertThat(times.get()).isEqualTo(1);
            rows.add(List.of(3));
        }
        assertThat(written).containsExactly(3);
    }

    @Test
    @DisplayName("Quá nhiều dòng chờ thì người gửi phải ghi giúp, không dòng nào bị bỏ")
    void fullQueue() {
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", written::addAll)) {
            IntStream.range(0, 50_000).forEach(rows::add);
        }
        assertThat(written).hasSize(50_000).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Bỏ dòng đang chờ mà không phải đợi lô đang ghi dở, nên người đang giữ khóa trong SQL không bị kẹt")
    void forgetDoesNotWait() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (WriteBehind<Integer> rows = new WriteBehind<>("thử", batch -> {
            started.countDown();
            await(release);
            written.addAll(batch);
        })) {
            rows.add(1);
            assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
            rows.add(2);
            rows.add(3);
            rows.forget(row -> row == 2);
            release.countDown();
        }
        assertThat(written).containsExactly(1, 3);
    }

    @Test
    @DisplayName("Đóng rồi mà vẫn còn dòng tới muộn thì ghi thẳng")
    void lateRow() {
        WriteBehind<Integer> rows = new WriteBehind<>("thử", written::addAll);
        rows.close();
        rows.add(5);
        assertThat(written).containsExactly(5);
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

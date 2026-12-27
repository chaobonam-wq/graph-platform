package vn.graphplatform.store.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.error.StoreClosedException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;

class GraphStoreTest {
    @TempDir
    Path directory;

    @Test
    void openingWhileStoppingFailsInsteadOfCrashingTheProcess() throws Exception {
        for (int round = 0; round < 20; round++) {
            GraphStores closing = stores(directory.resolve("tắt" + round));
            List<String> names = IntStream.range(0, 6).mapToObj(i -> "k" + i).toList();
            CountDownLatch started = new CountDownLatch(names.size());
            try (ExecutorService pool = Executors.newFixedThreadPool(names.size())) {
                List<Future<?>> work = names.stream()
                        .<Future<?>>map(name -> pool.submit(() -> {
                            closing.create(name);
                            started.countDown();
                            while (true) {
                                try {
                                    closing.open(name).read(reader -> reader.get(Table.VERTEX, new byte[] {1}));
                                } catch (StoreClosedException e) {
                                    // Kho đóng trước, bộ máy tắt sau; lần nào hỏi sau đó cũng phải được trả lời rõ
                                    // ràng.
                                    if (e.code() == ErrorCode.UNAVAILABLE) {
                                        return;
                                    }
                                }
                            }
                        }))
                        .toList();
                started.await();
                closing.close();
                for (Future<?> each : work) {
                    each.get(20, TimeUnit.SECONDS);
                }
            }
            assertThatThrownBy(() -> closing.open("k0"))
                    .isInstanceOf(StoreClosedException.class)
                    .hasMessageContaining("đang tắt");
        }
    }

    private GraphStores stores;
    private GraphStore store;

    @BeforeEach
    void open() {
        stores = stores();
        store = stores.create("a");
    }

    @AfterEach
    void close() {
        stores.close();
    }

    @Test
    void scansOnlyThePrefixInOrder() {
        put("b2", "b1", "a", "c", "b");
        assertThat(keys("b")).containsExactly("b", "b1", "b2");
        assertThat(store.<Boolean>read(reader -> reader.get(Table.VERTEX, bytes("zz")) == null))
                .isTrue();
    }

    @Test
    void oneCursorFindsManyKeysInOrder() {
        put("a", "b", "c", "e", "g");
        List<String> found = store.read(reader -> {
            try (KeyRangeScan keyRangeScan = reader.scan(Table.VERTEX, new byte[0], null)) {
                return Stream.of("a", "b", "bb", "c", "d", "e", "f", "g", "y", "z")
                        .filter(key -> keyRangeScan.find(bytes(key)) != null)
                        .toList();
            }
        });
        assertThat(found).containsExactly("a", "b", "c", "e", "g");
    }

    @Test
    @DisplayName("QRY-14: cắt một đoạn khóa thành nhiều khúc rồi nối lại thì được đúng "
            + "đoạn đó, và các khúc nặng gần bằng nhau")
    void splitsARangeIntoEvenPieces() {
        // Phần lớn khóa có chung một đoạn đầu dài, như cạnh của một đỉnh có rất nhiều cạnh.
        List<String> all = IntStream.range(0, 20_000)
                .mapToObj(i -> i % 5 == 0 ? "b%05d".formatted(i) : "bmmmmmmmmmmmm%08d".formatted(i * 37L % 1_000_003))
                .sorted()
                .toList();
        store.write(tx -> {
            all.forEach(key -> tx.put(Table.VERTEX, bytes(key), new byte[100]));
            tx.put(Table.VERTEX, bytes("a"), new byte[1]);
            tx.put(Table.VERTEX, bytes("c"), new byte[1]);
            return null;
        });
        store.read(reader -> {
            for (int parts : new int[] {1, 2, 7, 64}) {
                List<byte[]> cuts = reader.split(Table.VERTEX, bytes("b"), bytes("c"), parts);
                List<byte[]> ends = new ArrayList<>(cuts);
                ends.add(bytes("c"));
                List<String> joined = new ArrayList<>();
                byte[] from = bytes("b");
                int largest = 0;
                for (byte[] to : ends) {
                    List<String> piece = new ArrayList<>();
                    try (KeyRangeScan keyRangeScan = reader.scan(Table.VERTEX, from, to)) {
                        while (keyRangeScan.next()) {
                            piece.add(new String(keyRangeScan.key(), StandardCharsets.UTF_8));
                        }
                    }
                    assertThat(piece).isNotEmpty();
                    largest = Math.max(largest, piece.size());
                    joined.addAll(piece);
                    from = to;
                }
                assertThat(joined).isEqualTo(all);
                assertThat(cuts.size()).as("cần %d khúc", parts).isBetween(parts - 1, 3 * parts);
                assertThat(largest).as("cần %d khúc", parts).isLessThan(3 * all.size() / parts + 1);
            }
            assertThat(reader.split(Table.VERTEX, bytes("x"), bytes("y"), 4)).isEmpty();
            assertThat(reader.split(Table.VERTEX, bytes("a"), bytes("b"), 4)).isEmpty();
            return null;
        });
    }

    @Test
    void aReaderKeepsSeeingTheSameMoment() {
        put("a");
        store.read(reader -> {
            put("b");
            try (KeyRangeScan keyRangeScan = reader.prefix(Table.VERTEX, new byte[0])) {
                assertThat(keyRangeScan.next()).isTrue();
                assertThat(keyRangeScan.next()).isFalse();
            }
            return null;
        });
        assertThat(keys("")).containsExactly("a", "b");
    }

    @Test
    void aFailedTransactionLeavesNothing() {
        assertThatThrownBy(() -> store.write(tx -> {
                    tx.put(Table.VERTEX, bytes("a"), bytes("1"));
                    assertThat(tx.get(Table.VERTEX, bytes("a"))).isEqualTo(bytes("1"));
                    throw new IllegalStateException("dừng");
                }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(keys("")).isEmpty();
    }

    @Test
    void concurrentUpdatesAreNotLost() throws Exception {
        byte[] key = bytes("đếm");
        inParallel(8, () -> {
            for (int i = 0; i < 50; i++) {
                store.write(tx -> {
                    byte[] old = tx.lock(Table.VERTEX, key);
                    int count = old == null ? 0 : (int) new ByteReader(old).value();
                    tx.put(Table.VERTEX, key, new ByteWriter().value(count + 1).bytes());
                    return null;
                });
            }
        });
        assertThat(store.<Object>read(reader -> new ByteReader(reader.get(Table.VERTEX, key)).value()))
                .isEqualTo(400);
    }

    @Test
    void opposingLocksAreRetriedInsteadOfHanging() throws Exception {
        put("x", "y");
        List<String> order = List.of("x", "y");
        inParallel(2, () -> {
            for (int i = 0; i < 100; i++) {
                List<String> mine = i % 2 == 0 ? order : order.reversed();
                store.write(tx -> {
                    mine.forEach(k -> tx.lock(Table.VERTEX, bytes(k)));
                    mine.forEach(k -> tx.put(Table.VERTEX, bytes(k), bytes("v")));
                    return null;
                });
            }
        });
    }

    @Test
    void survivesReopening() {
        put("a", "b");
        stores.close();
        stores = stores();
        store = stores.open("a");
        assertThat(keys("")).containsExactly("a", "b");
    }

    @Test
    void aCopyIsIndependent() {
        put("a");
        stores.copy("a", "b");
        put("sau");
        GraphStore copy = stores.open("b");
        assertThat(copy.<Boolean>read(r -> r.get(Table.VERTEX, bytes("a")) != null))
                .isTrue();
        assertThat(copy.<Boolean>read(r -> r.get(Table.VERTEX, bytes("sau")) != null))
                .isFalse();
    }

    @Test
    void aDeletedStoreRefusesWorkAndLeavesNoFiles() {
        put("a");
        stores.delete("a");
        assertThat(stores.folder("a")).doesNotExist();
        assertThatThrownBy(() -> keys("")).isInstanceOf(StoreException.class);
        assertThatThrownBy(() -> stores.open("a")).isInstanceOf(StoreException.class);
    }

    @Test
    void compactingKeepsTheData() {
        put("a", "b", "c");
        store.write(tx -> {
            tx.delete(Table.VERTEX, bytes("b"));
            return null;
        });
        assertThat(store.bytes()).as("dữ liệu vừa ghi cũng được tính").isBetween(1L, 1_000_000L);
        store.compact();
        assertThat(keys("")).containsExactly("a", "c");
        assertThat(store.estimate(Table.VERTEX)).isEqualTo(2);
        assertThat(store.bytes()).isPositive();
    }

    private GraphStores stores() {
        return stores(directory);
    }

    private static GraphStores stores(Path directory) {
        return new GraphStores(new StoreProperties(
                directory, DataSize.ofMegabytes(8), DataSize.ofMegabytes(8), false, Duration.ofSeconds(5)));
    }

    @Test
    @DisplayName("QRY-14: một dòng rất nặng nằm một mình thì không cắt được nữa, và việc cắt phải dừng")
    void splittingStopsAtOneHeavyRow() {
        store.write(tx -> {
            tx.put(Table.VERTEX, bytes("ab"), new byte[1_000_000]);
            tx.put(Table.VERTEX, bytes("ac"), new byte[1]);
            return null;
        });
        store.compact();
        store.read(reader -> {
            for (int parts : new int[] {2, 8, 100}) {
                List<byte[]> cuts = assertTimeoutPreemptively(
                        Duration.ofSeconds(10), () -> reader.split(Table.VERTEX, bytes("a"), bytes("b"), parts));
                assertThat(cuts.size()).isLessThanOrEqualTo(1);
            }
            return null;
        });
    }

    private void put(String... keys) {
        store.write(tx -> {
            for (String key : keys) {
                tx.put(Table.VERTEX, bytes(key), bytes("1"));
            }
            return null;
        });
    }

    private List<String> keys(String prefix) {
        return store.read(reader -> {
            List<String> found = new ArrayList<>();
            try (KeyRangeScan keyRangeScan = reader.prefix(Table.VERTEX, bytes(prefix))) {
                while (keyRangeScan.next()) {
                    found.add(new String(keyRangeScan.key(), StandardCharsets.UTF_8));
                }
            }
            return found;
        });
    }

    private static void inParallel(int threads, Runnable work) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> running = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                running.add(pool.submit(work));
            }
            for (Future<?> f : running) {
                f.get();
            }
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}

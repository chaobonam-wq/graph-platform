package vn.graphplatform.store.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.model.Table;

/** Một giao dịch được chia cho nhiều luồng ghi. */
class TogetherTest {
    private static final int PARTS = 8;

    @TempDir
    Path directory;

    private GraphStores stores;
    private GraphStore store;

    @BeforeEach
    void open() {
        stores = stores(directory);
        store = stores.create("a");
    }

    @AfterEach
    void close() {
        stores.close();
    }

    @Test
    @DisplayName("CHU-10: các phần được chốt cùng nhau và trả kết quả theo đúng thứ tự")
    void allPartsAreCommitted() {
        List<String> results = store.write(tx -> {
            put(tx, "chính");
            return tx.together(List.of("a", "b", "c"), (part, key) -> {
                put(part, key);
                return key + "!";
            });
        });
        assertThat(results).containsExactly("a!", "b!", "c!");
        assertThat(keys(store)).containsExactly("a", "b", "c", "chính");
    }

    @Test
    @DisplayName(
            "CHU-10: một phần hỏng, hoặc giao dịch chính hỏng, thì không phần nào còn lại và không khóa nào bị giữ")
    void oneFailureUndoesEverything() {
        assertThatThrownBy(() -> store.write(tx -> tx.together(List.of("a", "b", "c"), (part, key) -> {
                    put(part, key);
                    if (key.equals("b")) {
                        throw new IllegalStateException("hỏng");
                    }
                    return null;
                })))
                .hasMessage("hỏng");
        assertThatThrownBy(() -> store.write(tx -> {
                    tx.together(List.of("a", "b", "c"), TogetherTest::put);
                    throw new IllegalStateException("dừng");
                }))
                .hasMessage("dừng");
        assertThat(keys(store)).isEmpty();
        long start = System.nanoTime();
        store.write(tx -> tx.together(List.of("c", "b", "a"), TogetherTest::put));
        assertThat(keys(store)).containsExactly("a", "b", "c");
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("CHU-10: hai phần sửa cùng một khóa thì cả giao dịch được chạy lại")
    void collidingPartsStartOver() {
        int[] tries = new int[1];
        store.write(tx -> {
            tries[0]++;
            List<String> pieces = tries[0] == 1 ? List.of("chung", "chung") : List.of("chung");
            return tx.together(pieces, TogetherTest::put);
        });
        assertThat(tries[0]).isEqualTo(2);
        assertThat(keys(store)).containsExactly("chung");
    }

    @Test
    @DisplayName("CHU-10: máy tắt sau khi giao dịch chính đã chốt thì mở lại vẫn đủ mọi phần")
    void finishesWhatWasDecided() {
        assertThatThrownBy(() -> store.write(tx -> {
                    put(tx, "chính");
                    tx.together(List.of("a", "b"), TogetherTest::put);
                    tx.decide();
                    throw new IllegalStateException("mất điện");
                }))
                .hasMessage("mất điện");
        assertThat(keys(store)).containsExactly("chính");
        reopen();
        assertThat(keys(store)).containsExactly("a", "b", "chính");
        store.write(tx -> put(tx, "a"));
        reopen();
        assertThat(keys(store)).containsExactly("a", "b", "chính");
    }

    @Test
    @DisplayName("CHU-10: bản chép lúc giao dịch chưa chốt thì không có phần nào")
    void forgetsWhatWasNotDecided() {
        store.write(tx -> {
            put(tx, "chính");
            tx.together(List.of("a", "b"), TogetherTest::put);
            stores.copy("a", "b");
            return null;
        });
        GraphStore copy = stores.open("b");
        assertThat(keys(copy)).isEmpty();
        copy.write(tx -> put(tx, "a"));
        assertThat(keys(copy)).containsExactly("a");
        assertThat(keys(store)).containsExactly("a", "b", "chính");
    }

    /** Windows có thể nhả khóa file chậm vài nhịp sau khi tiến trình đã bị giết, nhất là lúc máy đang bận. */
    private static GraphStore reopen(GraphStores stores) throws InterruptedException {
        for (int i = 0; ; i++) {
            try {
                return stores.open("k");
            } catch (StoreException e) {
                if (i == 100 || !e.getCause().getMessage().contains("lock file")) {
                    throw e;
                }
                Thread.sleep(100);
            }
        }
    }

    @Test
    @DisplayName("CHU-10: giết tiến trình ở lúc bất kỳ thì mọi phần vẫn khớp nhau")
    void survivesBeingKilled() throws Exception {
        // Danh sách thư viện có thể vượt giới hạn chiều dài lệnh trên Windows.
        Path arguments = directory.resolve("classpath.args");
        String classpath =
                System.getProperty("java.class.path").replace("\\", "\\\\").replace("\"", "\\\"");
        Files.writeString(arguments, "-cp \"" + classpath + "\"");
        long before = 0;
        for (int i = 0; i < 4; i++) {
            Path home = directory.resolve("con");
            Process process = new ProcessBuilder(
                            ProcessHandle.current().info().command().orElseThrow(),
                            "--enable-native-access=ALL-UNNAMED",
                            "@" + arguments,
                            TogetherTest.class.getName(),
                            home.toString())
                    // JVM có thể in cảnh báo ra stderr. Chỉ stdout là tín hiệu giao dịch đã ghi xong.
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
            try (BufferedReader out = process.inputReader(StandardCharsets.UTF_8)) {
                int writes = ThreadLocalRandom.current().nextInt(20, 80);
                for (int w = 0; w < writes; w++) {
                    assertThat(out.readLine()).isEqualTo("ghi");
                }
            } finally {
                process.destroyForcibly().waitFor();
            }
            try (GraphStores opened = stores(home)) {
                List<Long> counts = reopen(opened)
                        .read(reader -> IntStream.rangeClosed(0, PARTS)
                                .mapToObj(part -> count(reader, part))
                                .toList());
                assertThat(counts).containsOnly(counts.getFirst());
                assertThat(counts.getFirst()).isGreaterThan(before);
                before = counts.getFirst();
            }
        }
    }

    /** Tiến trình sẽ bị giết: mỗi lần ghi cộng thêm 1 vào số đếm của giao dịch chính và của từng phần. */
    public static void main(String[] args) {
        try (GraphStores stores = stores(Path.of(args[0]))) {
            GraphStore store = stores.folder("k").toFile().exists() ? stores.open("k") : stores.create("k");
            while (true) {
                store.write(tx -> {
                    add(tx, 0);
                    return tx.together(IntStream.rangeClosed(1, PARTS).boxed().toList(), TogetherTest::add);
                });
                System.out.println("ghi");
            }
        }
    }

    private static Object add(StoreTransaction tx, int part) {
        byte[] key = bytes("đếm " + part);
        byte[] old = tx.lock(Table.VERTEX, key);
        tx.put(
                Table.VERTEX,
                key,
                new ByteWriter()
                        .number(old == null ? 1 : new ByteReader(old).number() + 1)
                        .bytes());
        return null;
    }

    private static long count(StoreReader reader, int part) {
        return new ByteReader(reader.get(Table.VERTEX, bytes("đếm " + part))).number();
    }

    private void reopen() {
        stores.close();
        stores = stores(directory);
        store = stores.open("a");
    }

    private static GraphStores stores(Path directory) {
        return new GraphStores(new StoreProperties(
                directory, DataSize.ofMegabytes(8), DataSize.ofMegabytes(8), true, Duration.ofSeconds(5)));
    }

    private static Object put(StoreTransaction tx, String key) {
        tx.lock(Table.VERTEX, bytes(key));
        tx.put(Table.VERTEX, bytes(key), bytes("1"));
        return null;
    }

    private static List<String> keys(GraphStore store) {
        return store.read(reader -> {
            List<String> found = new ArrayList<>();
            try (KeyRangeScan keyRangeScan = reader.prefix(Table.VERTEX, new byte[0])) {
                while (keyRangeScan.next()) {
                    found.add(new String(keyRangeScan.key(), StandardCharsets.UTF_8));
                }
            }
            return found;
        });
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}

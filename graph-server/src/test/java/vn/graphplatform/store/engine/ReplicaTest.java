package vn.graphplatform.store.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongPredicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.error.MissingStoreException;
import vn.graphplatform.store.error.NotLeadingException;
import vn.graphplatform.store.log.Change;
import vn.graphplatform.store.log.ChangeLog;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreTransaction;

/** Máy chính ghi qua nhật ký chung, máy phụ làm theo. Ở đây nhật ký chỉ là một danh sách trong bộ nhớ. */
class ReplicaTest {
    @TempDir
    Path directory;

    private final MemoryLog log = new MemoryLog();
    private Machine main;
    private Machine other;

    /** Mỗi máy có thư mục riêng, và nhớ mình đã làm theo tới đâu. */
    private final class Machine implements AutoCloseable {
        final Path folder;
        GraphStores stores;
        Replica replica;

        Machine(String name) {
            folder = directory.resolve(name);
            open();
        }

        void open() {
            stores = new GraphStores(new StoreProperties(
                    folder, DataSize.ofMegabytes(16), DataSize.ofMegabytes(8), true, Duration.ofSeconds(2)));
            replica = stores.join(log);
        }

        /** Làm theo từ thay đổi số {@code from}, kể cả những thay đổi đã làm rồi. */
        void follow(int from) {
            for (int i = from; i <= log.entries.size(); i++) {
                replica.apply(Change.of(ByteBuffer.wrap(log.entries.get(i - 1))), i, null);
            }
        }

        @Override
        public void close() {
            stores.close();
        }
    }

    private final class MemoryLog implements ChangeLog {
        final List<byte[]> entries = new ArrayList<>();
        volatile boolean leading = true;
        /** Giả làm trường hợp câu trả lời bị lạc: thay đổi đã vào nhật ký nhưng máy gửi thì tưởng là không. */
        volatile boolean loseAnswer;

        @Override
        public void check() {
            if (!leading) {
                throw new NotLeadingException();
            }
        }

        @Override
        public synchronized void append(Change change, LongPredicate shortcut) {
            check();
            entries.add(change.toBytes());
            if (loseAnswer) {
                throw new NotLeadingException();
            }
            main.replica.apply(Change.of(ByteBuffer.wrap(entries.getLast())), entries.size(), shortcut);
        }
    }

    @BeforeEach
    void open() {
        main = new Machine("may-chinh");
        other = new Machine("may-phu");
    }

    @AfterEach
    void close() {
        main.close();
        other.close();
    }

    @Test
    @DisplayName("OPS-5: nhiều luồng cùng ghi, chia phần, đụng khóa nhau; máy phụ làm theo thì giống hệt, làm "
            + "theo lần nữa cũng không khác")
    void sameData() throws Exception {
        GraphStore store = main.stores.create("a");
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<Void>> work = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                work.add(pool.submit((Callable<Void>) () -> {
                    for (int n = 0; n < 60; n++) {
                        randomWrite(store);
                    }
                    return null;
                }));
            }
            for (Future<Void> each : work) {
                each.get();
            }
        }
        assertThat(total(store)).isEqualTo(8 * 60);

        other.follow(1);
        assertThat(rows(other, "a")).isEqualTo(rows(main, "a")).isNotEmpty();
        // Tắt rồi mở lại, đọc lại nhật ký từ đầu: số đếm cộng dồn mà làm lại là sai ngay.
        other.close();
        other.open();
        other.follow(1);
        assertThat(rows(other, "a")).isEqualTo(rows(main, "a"));
    }

    @Test
    @DisplayName("OPS-5: tạo, chép, nhận kho dựng sẵn và xóa kho thì máy phụ cũng có đúng những kho đó")
    void sameStores() {
        put(main.stores.create("a"), "x", 1);
        main.stores.copy("a", "b");
        put(main.stores.open("a"), "x", 2);
        put(main.stores.open("b"), "y", 3);

        Path prepared = main.stores.temporary();
        main.stores.open("b").copyTo(prepared);
        main.stores.adopt(prepared, "c");
        assertThat(prepared).doesNotExist();
        main.stores.delete("a");

        other.follow(1);
        assertThat(other.replica.names()).isEqualTo(main.replica.names()).containsExactly("b", "c");
        assertThat(rows(other, "b")).isEqualTo(rows(main, "b")).hasSize(2);
        assertThat(rows(other, "c")).isEqualTo(rows(main, "c")).hasSize(2);
    }

    @Test
    @DisplayName("OPS-5: kho đã bỏ chỉ được dọn khi phần nhật ký đó không còn cần, và đọc "
            + "lại nhật ký thì không coi là thiếu dữ liệu")
    void deletedStore() {
        put(main.stores.create("a"), "x", 1);
        main.stores.copy("a", "b");
        main.stores.delete("a");
        int last = log.entries.size();

        main.replica.clean(last - 1, 0);
        assertThat(main.folder.resolve("a")).exists();
        main.replica.sync();
        await(() -> {
            main.replica.clean(last, 0);
            return !Files.exists(main.folder.resolve("a"));
        });
        main.follow(1);
        assertThat(main.replica.names()).containsExactly("b");
        assertThat(rows(main, "b")).hasSize(1);
        main.replica.clean(last, last);
        assertThat(main.folder).isDirectoryNotContaining(path -> path.toString().endsWith(".deleted"));
    }

    @Test
    @DisplayName("OPS-5: máy thiếu kho thì phát hiện ra, chép trọn bộ từ máy khác rồi theo "
            + "tiếp được; chép đứt giữa chừng thì làm nốt")
    void copyEverything() throws Exception {
        put(main.stores.create("a"), "x", 1);
        put(main.stores.create("b"), "y", 2);
        assertThatThrownBy(() -> other.replica.apply(new Change.Check(List.of("a", "b")), 9, null))
                .isInstanceOf(MissingStoreException.class);
        put(other.stores.createHere("thừa"), "z", 0);

        int at = log.entries.size();
        Path ready = Files.createDirectories(other.folder.resolve(".ready"));
        main.replica.flush();
        main.replica.copyTo(ready);
        put(main.stores.open("a"), "x", 5);

        // Lần trước mới đưa được một kho vào chỗ thì máy tắt.
        other.stores.closeAll();
        Files.move(ready.resolve("a"), other.folder.resolve("a"));
        other.replica.replaceAll(ready, List.of("a", "b"));
        assertThat(other.replica.names()).containsExactly("a", "b");
        other.follow(at + 1);
        assertThat(rows(other, "a")).isEqualTo(rows(main, "a"));
        assertThat(rows(other, "b")).isEqualTo(rows(main, "b"));
    }

    @Test
    @DisplayName("OPS-5: hết làm máy chính thì giao dịch đang mở dừng ngay ở thao tác kế tiếp và không để lại gì")
    void losesLeadership() {
        GraphStore store = main.stores.create("a");
        put(store, "x", 1);
        assertThatThrownBy(() -> store.write(tx -> {
                    tx.put(Table.VERTEX, key("y"), number(1));
                    log.leading = false;
                    tx.put(Table.VERTEX, key("z"), number(1));
                    return null;
                }))
                .isInstanceOf(NotLeadingException.class);
        assertThat(rows(main, "a")).hasSize(1);
    }

    @Test
    @DisplayName("OPS-5: không biết đã ghi hay chưa thì báo lỗi chứ không tự ghi lại; "
            + "nhật ký có thay đổi đó thì vẫn làm theo được")
    void lostAnswer() {
        GraphStore store = main.stores.create("a");
        put(store, "x", 1);
        log.loseAnswer = true;
        assertThatThrownBy(() -> put(store, "x", 7)).isInstanceOf(NotLeadingException.class);
        assertThat(total(store)).isEqualTo(1);
        main.follow(log.entries.size());
        assertThat(total(store)).isEqualTo(8);
    }

    /** Cộng dồn một ô mà nhiều luồng giành nhau, kèm vài dòng riêng, đôi khi chia thành nhiều phần. */
    private static void randomWrite(GraphStore store) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        String own = Long.toString(random.nextLong(), 36);
        boolean split = random.nextInt(4) == 0;
        store.write(tx -> {
            add(tx, "đếm" + own.charAt(own.length() - 1) % 3, 1);
            if (random.nextInt(3) == 0) {
                tx.delete(Table.OUT, key(Integer.toString(random.nextInt(50))));
            }
            tx.put(Table.OUT, key(Integer.toString(random.nextInt(50))), key(own));
            if (split) {
                tx.together(List.of(1, 2, 3), (part, piece) -> {
                    part.put(Table.LABEL, key(own + piece), new byte[0]);
                    return null;
                });
            }
            return null;
        });
    }

    private static void put(GraphStore store, String key, long amount) {
        store.write(tx -> {
            add(tx, key, amount);
            return null;
        });
    }

    private static void add(StoreTransaction tx, String key, long amount) {
        byte[] old = tx.lock(Table.VERTEX, key(key));
        tx.put(
                Table.VERTEX,
                key(key),
                number((old == null ? 0 : ByteBuffer.wrap(old).getLong()) + amount));
    }

    private static long total(GraphStore store) {
        return store.read(reader -> {
            long total = 0;
            try (KeyRangeScan rows = reader.scan(Table.VERTEX, new byte[0], null)) {
                while (rows.next()) {
                    total += ByteBuffer.wrap(rows.value()).getLong();
                }
            }
            return total;
        });
    }

    private static TreeMap<String, String> rows(Machine machine, String store) {
        return machine.stores.open(store).read(reader -> {
            TreeMap<String, String> found = new TreeMap<>();
            for (Table table : Table.values()) {
                try (KeyRangeScan rows = reader.scan(table, new byte[0], null)) {
                    while (rows.next()) {
                        found.put(
                                table + new String(rows.key(), StandardCharsets.UTF_8),
                                HexFormat.of().formatHex(rows.value()));
                    }
                }
            }
            return found;
        });
    }

    private static byte[] key(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] number(long value) {
        return ByteBuffer.allocate(8).putLong(value).array();
    }

    private static void await(Callable<Boolean> done) {
        for (int i = 0; i < 200; i++) {
            try {
                if (done.call()) {
                    return;
                }
                Thread.sleep(10);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("Chờ mãi không xong");
    }
}

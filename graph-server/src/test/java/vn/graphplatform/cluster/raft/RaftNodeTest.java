package vn.graphplatform.cluster.raft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.graphplatform.cluster.api.Cluster.Server;
import vn.graphplatform.cluster.model.ClusterMember;
import vn.graphplatform.cluster.raft.Trio.Machine;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.store.error.NotLeadingException;
import vn.graphplatform.store.error.StoreClosedException;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;

/** Ba máy chủ thật nói chuyện với nhau qua mạng, chỉ bỏ phần SQL và phần web. */
class RaftNodeTest {
    @TempDir
    Path directory;

    private Trio trio;

    @BeforeEach
    void open() {
        trio = new Trio(directory);
    }

    @AfterEach
    void close() {
        trio.close();
    }

    @Test
    @DisplayName("OPS-5: ghi ở máy chính thì cả ba máy có dữ liệu giống nhau; máy khác không ghi được")
    void everyServerHasTheSameData() throws Exception {
        Machine leader = trio.leader();
        GraphStore store = leader.stores.create("a");
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> work = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                work.add(pool.submit(() -> {
                    for (int n = 0; n < 50; n++) {
                        add(store, "đếm" + n % 5);
                    }
                }));
            }
            for (Future<?> each : work) {
                each.get();
            }
        }
        assertThat(rows(leader, "a").values().stream()
                        .mapToLong(Long::longValue)
                        .sum())
                .isEqualTo(400);
        same("a");
        GraphStore copy = trio.followers().getFirst().stores.open("a");
        assertThatThrownBy(() -> add(copy, "x")).isInstanceOf(NotLeadingException.class);
    }

    @Test
    @DisplayName("OPS-5: tắt máy chính thì hai máy còn lại bầu máy khác và đọc ghi tiếp, "
            + "không mất gì; máy cũ bật lại thì theo kịp")
    void leaderStops() {
        Machine old = trio.leader();
        add(old.stores.create("a"), "x");
        old.stop();

        Machine next = trio.leader();
        assertThat(next).isNotSameAs(old);
        assertThat(rows(next, "a")).isEqualTo(Map.of("x", 1L));
        add(next.stores.open("a"), "x");
        add(next.stores.create("b"), "y");

        old.start();
        same("a");
        same("b");
        assertThat(rows(old, "a")).isEqualTo(Map.of("x", 2L));
    }

    @Test
    @DisplayName("OPS-5: đổi máy chính ngay lúc đang có nhiều người đọc và ghi: việc đã báo xong thì còn đủ, và "
            + "không ai đọc phải dữ liệu cũ")
    void changesLeaderUnderLoad() throws Exception {
        AtomicReference<Machine> leader = new AtomicReference<>(trio.leader());
        leader.get().stores.create("a");
        Set<String> done = ConcurrentHashMap.newKeySet();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicInteger reads = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> work = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                String who = "người " + i;
                work.add(pool.submit(() -> {
                    for (int n = 0; !stop.get(); n++) {
                        String key = who + " việc " + n;
                        // Bị từ chối, hay không biết đã xong chưa, thì hỏi lại máy chính mới, như giao diện vẫn làm.
                        while (!tried(() -> add(leader.get().stores.open("a"), key))) {
                            Thread.sleep(2);
                        }
                        done.add(key);
                    }
                    return null;
                }));
            }
            for (int i = 0; i < 2; i++) {
                work.add(pool.submit(() -> {
                    while (!stop.get()) {
                        Set<String> before = Set.copyOf(done);
                        Machine asked = leader.get();
                        RaftNode node = asked.node;
                        Set<String> seen = new HashSet<>();
                        boolean answered = node != null
                                && tried(() -> {
                                    node.confirm();
                                    seen.addAll(rows(asked, "a").keySet());
                                });
                        if (!answered) {
                            continue;
                        }
                        assertThat(seen).as("đọc ở máy chính").containsAll(before);
                        reads.incrementAndGet();
                    }
                    return null;
                }));
            }

            for (int turn = 0; turn < 3; turn++) {
                Thread.sleep(300);
                Machine old = leader.get();
                Machine next = trio.followers().getFirst();
                old.cluster.handOver(next.clusterMember.id());
                Trio.await("nhường được vai", next.node::elected);
                old.node.serve(false);
                leader.set(trio.leader());
            }
            Thread.sleep(300);
            leader.get().stop();
            leader.set(trio.leader());
            Thread.sleep(300);
            stop.set(true);
            for (Future<?> each : work) {
                each.get();
            }
        }
        assertThat(rows(leader.get(), "a").keySet()).containsAll(done);
        assertThat(done).hasSizeGreaterThan(100);
        assertThat(reads).hasPositiveValue();
    }

    private static boolean tried(Runnable work) {
        try {
            work.run();
            return true;
        } catch (NotLeadingException | StoreClosedException e) {
            return false;
        }
    }

    @Test
    @DisplayName("OPS-5: chỉ còn một máy trong ba thì không ghi được, chứ không tự ghi một mình")
    void minority() {
        Machine leader = trio.leader();
        GraphStore store = leader.stores.create("a");
        trio.followers().forEach(Machine::stop);
        assertThatThrownBy(() -> add(store, "x")).isInstanceOf(NotLeadingException.class);
        assertThatThrownBy(leader.node::confirm).isInstanceOf(NotLeadingException.class);
    }

    @Test
    @DisplayName("OPS-5: máy tắt lâu tới mức nhật ký đã bỏ phần nó cần thì tự chép trọn bộ kho rồi theo tiếp")
    void tooFarBehind() {
        Machine leader = trio.leader();
        add(leader.stores.create("a"), "x");
        same("a");
        Machine late = trio.followers().getFirst();
        late.stop();
        // Phải đẩy xuống đĩa vài lần thì phần nhật ký cũ mới thật sự bị bỏ.
        for (int i = 0; i < 3; i++) {
            for (int n = 0; n < 40; n++) {
                add(leader.stores.open("a"), "x" + n, new byte[1 << 20]);
            }
            leader.node.sync();
        }
        leader.stores.create("b");
        leader.stores.delete("a");
        add(leader.stores.create("c"), "z");

        late.start();
        same("c");
        assertThat(late.stores.folder("b")).exists();
        assertThat(late.stores.folder("a")).doesNotExist();
        // Máy này chưa tự đẩy xuống đĩa lần nào, nên có file vị trí nghĩa là nó đã chép trọn bộ chứ không đi lại từng
        // bước.
        assertThat(directory.resolve(late.clusterMember.id()).resolve("raft/position"))
                .exists();
    }

    @Test
    @DisplayName("OPS-5: mất hết thư mục dữ liệu của một máy thì máy đó tự lấy lại từ máy khác")
    void lostDisk() throws Exception {
        Machine leader = trio.leader();
        add(leader.stores.create("a"), "x");
        same("a");
        Machine broken = trio.followers().getFirst();
        // Đẩy xuống đĩa rồi thì khởi động lại không đọc nhật ký từ đầu nữa, nên không tự dựng lại được kho.
        broken.node.sync();
        add(leader.stores.open("a"), "x");
        same("a");
        broken.node.sync();
        broken.stop();
        try (var files = Files.walk(directory.resolve(broken.clusterMember.id()).resolve("graphs"))) {
            for (Path file : files.sorted((x, y) -> y.compareTo(x)).toList()) {
                Files.delete(file);
            }
        }
        add(leader.stores.open("a"), "x");
        broken.start();
        leader.node.announceStores();
        same("a");
        assertThat(rows(broken, "a")).isEqualTo(Map.of("x", 3L));
    }

    @Test
    @DisplayName("OPS-5: thêm máy mới, nhường vai cho nó rồi bỏ máy cũ ra")
    void changeServers() throws Exception {
        Machine leader = trio.leader();
        add(leader.stores.create("a"), "x");
        ClusterMember fresh = Trio.member("d");
        assertThatThrownBy(() -> leader.cluster.add(fresh))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("đã chạy");
        Machine added = trio.join(fresh);
        // Chưa được mời thì nó ngồi yên, không tự ra ứng cử.
        Thread.sleep(1_000);
        trio.slowCopy = 3_000;
        leader.cluster.add(fresh);
        assertThat(leader.cluster.servers()).extracting(Server::id).containsExactly("a", "b", "c", "d");
        same("a");

        leader.cluster.handOver("d");
        Trio.await("nhường được vai", added.node::elected);
        leader.node.serve(false);
        assertThat(trio.leader()).isSameAs(added);
        assertThat(added.node.leaderAddress()).isEqualTo(fresh.httpAddress());
        String gone = leader.clusterMember.id();
        assertThatThrownBy(() -> added.cluster.remove("d"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nhường");
        added.cluster.remove(gone);
        assertThat(added.cluster.servers())
                .extracting(Server::id)
                .doesNotContain(gone)
                .hasSize(3);
        assertThat(added.cluster.servers())
                .filteredOn(Server::leading)
                .extracting(Server::id)
                .containsExactly("d");
        assertThatThrownBy(() -> added.cluster.handOver("z"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("z");
        assertThatThrownBy(() -> added.cluster.handOver("d"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("rồi");
        add(added.stores.open("a"), "x");
    }

    @Test
    @DisplayName("OPS-5: một lần ghi quá lớn thì bị từ chối với lý do rõ ràng, lần ghi sau vẫn bình thường")
    void tooLarge() {
        Machine leader = trio.leader();
        GraphStore store = leader.stores.create("a");
        assertThatThrownBy(() -> add(store, "to", new byte[9 << 20]))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("8 MB");
        add(store, "vừa", new byte[7 << 20]);
        add(store, "x");
        same("a");
    }

    /** Mọi máy đang chạy có cùng dữ liệu trong kho này. */
    private void same(String store) {
        Map<String, Long> expected = rows(trio.leader(), store);
        for (Machine machine : trio.machines) {
            if (machine.node == null) {
                continue;
            }
            Trio.await(
                    "thấy kho " + store + " ở máy " + machine.clusterMember.id() + " giống máy chính",
                    () -> expected.equals(rows(machine, store)));
        }
    }

    private static void add(GraphStore store, String key) {
        store.write(tx -> {
            byte[] old = tx.lock(Table.VERTEX, bytes(key));
            tx.put(
                    Table.VERTEX,
                    bytes(key),
                    ByteBuffer.allocate(8)
                            .putLong((old == null ? 0 : ByteBuffer.wrap(old).getLong()) + 1)
                            .array());
            return null;
        });
    }

    private static void add(GraphStore store, String key, byte[] value) {
        store.write(tx -> {
            tx.put(Table.VERTEX, bytes(key), value);
            return null;
        });
    }

    /** null nếu máy đó chưa có kho này. */
    private static Map<String, Long> rows(Machine machine, String name) {
        GraphStores stores = machine.stores;
        if (!Files.exists(stores.folder(name).resolve("CURRENT"))) {
            return null;
        }
        return stores.open(name).read(reader -> {
            Map<String, Long> found = new TreeMap<>();
            try (KeyRangeScan rows = reader.scan(Table.VERTEX, new byte[0], null)) {
                while (rows.next()) {
                    found.put(
                            new String(rows.key(), StandardCharsets.UTF_8),
                            ByteBuffer.wrap(rows.value()).getLong());
                }
            }
            return found;
        });
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}

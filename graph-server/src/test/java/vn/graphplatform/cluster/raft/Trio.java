package vn.graphplatform.cluster.raft;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.model.ClusterMember;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.engine.GraphStores;

/**
 * Vài máy chủ chạy chung trong một tiến trình, mỗi máy một thư mục và một cổng riêng. Nhận vai và thôi vai ở đây làm
 * thật gọn.
 */
final class Trio implements AutoCloseable {
    private static final String SECRET = "mat-khau-chung-cua-cum";

    private final Path directory;
    private final List<ClusterMember> first;
    /** Giả làm một bộ kho lớn, chép rất lâu. */
    volatile long slowCopy;

    final List<Machine> machines = new ArrayList<>();

    Trio(Path directory) {
        this.directory = directory;
        this.first = List.of(member("a"), member("b"), member("c"));
        for (ClusterMember clusterMember : first) {
            machines.add(new Machine(clusterMember, first));
        }
    }

    static ClusterMember member(String id) {
        return new ClusterMember(id, "127.0.0.1", freePort(), freePort());
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Thêm một máy chưa có gì, nhưng chưa cho vào cụm. */
    Machine join(ClusterMember clusterMember) {
        Machine machine = new Machine(clusterMember, first);
        machines.add(machine);
        return machine;
    }

    /** Chờ tới khi có máy chính rồi trả về máy đó. */
    Machine leader() {
        await("có máy chính", () -> machines.stream().anyMatch(Machine::serve));
        return machines.stream()
                .filter(machine -> machine.node != null && machine.node.leading())
                .findFirst()
                .orElseThrow();
    }

    List<Machine> followers() {
        Machine leader = leader();
        return machines.stream()
                .filter(machine -> machine != leader && machine.node != null)
                .toList();
    }

    @Override
    public void close() {
        machines.forEach(Machine::stop);
    }

    static void await(String what, Callable<Boolean> done) {
        long end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < end) {
            try {
                if (done.call()) {
                    return;
                }
                Thread.sleep(20);
            } catch (Exception e) {
                throw new AssertionError("Lỗi khi chờ " + what, e);
            }
        }
        throw new AssertionError("Chờ mãi mà chưa " + what);
    }

    final class Machine {
        final ClusterMember clusterMember;
        private final List<ClusterMember> members;
        GraphStores stores;
        RaftNode node;
        RaftCluster cluster;
        private HttpServer http;

        Machine(ClusterMember clusterMember, List<ClusterMember> members) {
            this.clusterMember = clusterMember;
            this.members = members;
            start();
        }

        void start() {
            Path own = directory.resolve(clusterMember.id());
            try {
                stores = new GraphStores(new StoreProperties(
                        own.resolve("graphs"),
                        DataSize.ofMegabytes(16),
                        DataSize.ofMegabytes(8),
                        true,
                        Duration.ofSeconds(2)));
                node = new RaftNode(
                        new ClusterSettings(
                                true,
                                members.contains(clusterMember) ? clusterMember.id() : text(clusterMember),
                                members.stream().map(Trio::text).toList(),
                                own.resolve("raft"),
                                SECRET,
                                DataSize.ofMegabytes(8),
                                Duration.ofMillis(300)),
                        stores);
                cluster = new RaftCluster(node);
                node.start();
                http = HttpServer.create(new InetSocketAddress(clusterMember.host(), clusterMember.httpPort()), 0);
                RaftNode answering = node;
                http.createContext(RaftNode.COPY_PATH, exchange -> {
                    boolean allowed = SECRET.equals(exchange.getRequestHeaders().getFirst(RaftNode.SECRET_HEADER))
                            && answering.complete();
                    exchange.sendResponseHeaders(allowed ? 200 : 503, 0);
                    try (OutputStream out = exchange.getResponseBody()) {
                        Thread.sleep(slowCopy);
                        if (allowed) {
                            answering.send(out);
                        }
                    } catch (InterruptedException e) {
                        throw new IllegalStateException(e);
                    }
                });
                http.start();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        /** Được bầu thì nhận vai luôn. */
        boolean serve() {
            if (node == null || !node.elected()) {
                return false;
            }
            node.allowWrites(true);
            node.announceStores();
            node.serve(true);
            return true;
        }

        void stop() {
            if (node == null) {
                return;
            }
            try {
                http.stop(0);
                node.close();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            stores.close();
            node = null;
        }
    }

    private static String text(ClusterMember clusterMember) {
        return "%s=%s:%d:%d"
                .formatted(
                        clusterMember.id(), clusterMember.host(), clusterMember.httpPort(), clusterMember.raftPort());
    }
}

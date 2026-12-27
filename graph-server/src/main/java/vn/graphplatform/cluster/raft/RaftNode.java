package vn.graphplatform.cluster.raft;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongPredicate;
import java.util.stream.Stream;
import org.apache.ratis.protocol.ClientId;
import org.apache.ratis.protocol.Message;
import org.apache.ratis.protocol.RaftClientReply;
import org.apache.ratis.protocol.RaftClientRequest;
import org.apache.ratis.protocol.RaftGroup;
import org.apache.ratis.protocol.RaftGroupId;
import org.apache.ratis.protocol.RaftPeer;
import org.apache.ratis.protocol.RaftPeerId;
import org.apache.ratis.protocol.SnapshotManagementRequest;
import org.apache.ratis.protocol.exceptions.ResourceUnavailableException;
import org.apache.ratis.server.RaftServer;
import org.apache.ratis.server.RaftServer.Division;
import org.apache.ratis.server.storage.RaftStorage.StartupOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.model.ClusterMember;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.store.engine.Replica;
import vn.graphplatform.store.error.NotLeadingException;
import vn.graphplatform.store.log.Change;
import vn.graphplatform.store.log.ChangeLog;

/**
 * Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. Phần bầu cử và nhật ký do Apache
 * Ratis lo.
 */
@Component
@EnableConfigurationProperties(ClusterSettings.class)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
public class RaftNode implements ChangeLog, AutoCloseable {
    /** Địa chỉ để máy khác tới chép trọn bộ kho, và dòng mang mật khẩu chung của cụm. */
    public static final String COPY_PATH = FullCopy.PATH;

    public static final String SECRET_HEADER = FullCopy.SECRET;
    private static final Logger LOG = LoggerFactory.getLogger(RaftNode.class);
    private static final RaftGroupId GROUP =
            RaftGroupId.valueOf(UUID.nameUUIDFromBytes("graph-platform".getBytes(StandardCharsets.UTF_8)));
    private static final long ANSWER_SECONDS = 120;
    private static final long LEAVE_WITHIN = TimeUnit.SECONDS.toNanos(3);

    private final ClusterSettings settings;
    private final GraphStores stores;
    private final Replica replica;
    private final StoreStateMachine machine;
    private final RaftServer server;
    private final RaftPeerId self;
    private final ClientId client = ClientId.randomId();
    private final AtomicLong calls = new AtomicLong();
    /** Đã được phép ghi vào nhật ký, và đã làm xong mọi việc chuẩn bị để nhận yêu cầu. */
    private volatile boolean writable;

    private volatile boolean leading;
    /** Sắp nhường vai: làm nốt yêu cầu đang dở, không nhận thêm. */
    private volatile boolean leaving;

    private final AtomicInteger requests = new AtomicInteger();

    RaftNode(ClusterSettings settings, GraphStores stores) throws IOException {
        this.settings = settings;
        this.stores = stores;
        this.self = RaftPeerId.valueOf(settings.self().id());
        this.replica = stores.join(this);
        if (isEmpty(settings.directory().resolve("log"))) {
            // Vị trí cũ thuộc về một nhật ký không còn nữa.
            Files.deleteIfExists(settings.directory().resolve("position"));
            replica.restart();
        }
        this.machine = new StoreStateMachine(
                replica,
                stores.folder(""),
                settings.directory(),
                settings.secret(),
                this::others,
                () -> writable = false);
        this.server = RaftServer.newBuilder()
                .setServerId(self)
                .setGroup(RaftGroup.valueOf(
                        GROUP, settings.founders().stream().map(RaftNode::peer).toList()))
                .setProperties(RaftOptions.of(settings))
                .setStateMachine(machine)
                .setOption(StartupOption.RECOVER)
                .build();
    }

    private static boolean isEmpty(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return true;
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.findAny().isEmpty();
        }
    }

    static RaftPeer peer(ClusterMember clusterMember) {
        return RaftPeer.newBuilder()
                .setId(clusterMember.id())
                .setAddress(clusterMember.raftAddress())
                .setAdminAddress(clusterMember.httpAddress())
                .build();
    }

    void start() throws IOException {
        server.start();
    }

    /** Một yêu cầu quản trị gửi tới chính máy này. */
    interface Request {
        RaftClientReply send(RaftServer server, ClientId client, RaftGroupId group, long call) throws IOException;
    }

    void change(String failure, Request request) {
        try {
            RaftClientReply reply = request.send(server, client, GROUP, calls.incrementAndGet());
            if (!reply.isSuccess()) {
                throw reply.getException();
            }
        } catch (IOException e) {
            LOG.warn(failure, e);
            throw DomainException.bad("%s. Lý do nằm trong nhật ký của máy chính", failure);
        }
    }

    RaftPeerId self() {
        return self;
    }

    Division division() {
        try {
            return server.getDivision(GROUP);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // --- Nhật ký chung ---

    @Override
    public void check() {
        if (!writable) {
            throw new NotLeadingException();
        }
    }

    @Override
    public void append(Change change, LongPredicate shortcut) {
        check();
        StoreStateMachine.Local message = StoreStateMachine.Local.of(change, shortcut);
        DomainException.check(
                message.content().size() <= settings.largestWrite().toBytes(),
                "Một lần ghi lớn %d MB, quá mức %d MB mà cụm máy chủ cho phép. Hãy chia nhỏ ra, "
                        + "hoặc tăng graph.cluster.largest-write",
                message.content().size() >> 20,
                settings.largestWrite().toMegabytes());
        RaftClientRequest request = request(message, RaftClientRequest.writeRequestType());
        while (true) {
            try {
                ask(request);
                return;
            } catch (ResourceUnavailableException e) {
                // Hàng chờ đang đầy, thay đổi này chưa vào nhật ký nên gửi lại được.
                pause();
            } catch (IOException e) {
                throw new NotLeadingException(
                        "Hệ thống đang chuyển sang máy chủ khác nên không biết việc này đã ghi xong hay "
                                + "chưa. Hãy xem lại rồi thử lại",
                        e);
            }
        }
    }

    /** Chắc chắn máy này vẫn là máy chính ngay lúc này, chứ không phải đã bị thay mà chưa biết. */
    public void confirm() {
        try {
            ask(request(Message.EMPTY, RaftClientRequest.readRequestType()));
        } catch (IOException e) {
            throw new NotLeadingException();
        }
    }

    private RaftClientRequest request(Message message, RaftClientRequest.Type type) {
        return RaftClientRequest.newBuilder()
                .setClientId(client)
                .setServerId(self)
                .setGroupId(GROUP)
                .setCallId(calls.incrementAndGet())
                .setMessage(message)
                .setType(type)
                .build();
    }

    /** Không dừng giữa chừng được, kể cả khi người hỏi đã bỏ đi: thay đổi đã gửi thì phải biết kết cục của nó. */
    private void ask(RaftClientRequest request) throws IOException {
        CompletableFuture<RaftClientReply> asked = server.submitClientRequestAsync(request);
        RaftClientReply reply;
        try {
            reply = asked.orTimeout(ANSWER_SECONDS, TimeUnit.SECONDS).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof IOException cause) {
                throw cause;
            }
            throw new IOException(e.getCause());
        }
        if (!reply.isSuccess()) {
            throw reply.getException() == null ? new IOException("Không rõ lý do") : reply.getException();
        }
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NotLeadingException("Bị dừng khi đang chờ ghi", e);
        }
    }

    // --- Ai là máy chính ---

    /** Được bầu, và đã làm theo xong mọi thay đổi của các máy chính trước. */
    boolean elected() {
        return division().getInfo().isLeaderReady();
    }

    /** Máy đã bị bỏ khỏi cụm, hoặc Ratis đã dừng vì gặp lỗi, thì không bao giờ tự chạy lại. */
    public boolean stopped() {
        return !division().getInfo().isAlive();
    }

    long term() {
        return division().getInfo().getCurrentTerm();
    }

    void allowWrites(boolean allowed) {
        writable = allowed;
    }

    void serve(boolean serving) {
        leading = serving;
    }

    public boolean leading() {
        return leading && writable;
    }

    /**
     * @return false nếu máy này sắp nhường vai, yêu cầu này nên chờ rồi sang máy mới. True thì phải gọi {@link #leave}
     * khi làm xong.
     */
    public boolean enter() {
        requests.incrementAndGet();
        if (!leaving) {
            return true;
        }
        requests.decrementAndGet();
        return false;
    }

    public void leave() {
        requests.decrementAndGet();
    }

    /**
     * Ngừng nhận yêu cầu mới và chờ những yêu cầu đang dở, nhưng chỉ chờ một lúc: một câu dài không được giữ cả hệ
     * thống lại.
     */
    void finishRequests() {
        leaving = true;
        long end = System.nanoTime() + LEAVE_WITHIN;
        while (requests.get() > 0 && System.nanoTime() < end) {
            pause();
        }
    }

    void acceptRequests() {
        leaving = false;
    }

    /** Tính từ đồng hồ của các máy chính trước, để không bao giờ cấp lại một ID đã cấp. */
    long latest() {
        return machine.time();
    }

    /** Máy nào thiếu một trong các kho đang có ở đây thì sẽ tự biết mà chép lại. */
    void announceStores() {
        append(new Change.Check(replica.names()), null);
    }

    /** Địa chỉ API của máy chính, null nếu chưa bầu xong. */
    public String leaderAddress() {
        RaftPeerId leader = division().getInfo().getLeaderId();
        RaftPeer peer = leader == null ? null : division().getRaftConf().getPeer(leader);
        return peer == null ? null : peer.getAdminAddress();
    }

    public String ownAddress() {
        return settings.self().httpAddress();
    }

    private List<String> others() {
        String leader = leaderAddress();
        return division().getRaftConf().getAllPeers().stream()
                .filter(peer -> !peer.getId().equals(self))
                .map(RaftPeer::getAdminAddress)
                .sorted(Comparator.comparing(address -> !address.equals(leader)))
                .toList();
    }

    // --- Đẩy xuống ổ đĩa và chép cho máy khác ---

    long unsynced() {
        return machine.unsynced();
    }

    void sync() {
        try {
            server.snapshotManagement(SnapshotManagementRequest.newCreate(
                    client, self, GROUP, calls.incrementAndGet(), TimeUnit.MINUTES.toMillis(5)));
        } catch (IOException e) {
            throw new UncheckedIOException("Chưa đẩy được dữ liệu xuống ổ đĩa", e);
        }
    }

    /** Có đủ dữ liệu cho máy khác tới chép không. */
    public boolean complete() {
        return machine.complete();
    }

    public void send(OutputStream out) throws IOException {
        machine.send(stores.temporary(), out);
    }

    @Override
    public void close() throws IOException {
        writable = false;
        leading = false;
        server.close();
    }
}

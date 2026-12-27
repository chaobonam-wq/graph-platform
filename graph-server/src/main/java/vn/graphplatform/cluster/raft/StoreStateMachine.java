package vn.graphplatform.cluster.raft;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongPredicate;
import org.apache.ratis.proto.RaftProtos.LogEntryProto;
import org.apache.ratis.proto.RaftProtos.RoleInfoProto;
import org.apache.ratis.protocol.Message;
import org.apache.ratis.protocol.RaftClientRequest;
import org.apache.ratis.protocol.RaftGroupId;
import org.apache.ratis.server.RaftServer;
import org.apache.ratis.server.protocol.TermIndex;
import org.apache.ratis.server.raftlog.RaftLog;
import org.apache.ratis.server.storage.RaftStorage;
import org.apache.ratis.statemachine.SnapshotInfo;
import org.apache.ratis.statemachine.TransactionContext;
import org.apache.ratis.statemachine.impl.BaseStateMachine;
import org.apache.ratis.statemachine.impl.FileListSnapshotInfo;
import org.apache.ratis.thirdparty.com.google.protobuf.ByteString;
import org.apache.ratis.thirdparty.com.google.protobuf.UnsafeByteOperations;
import org.apache.ratis.util.LifeCycle.State;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.FileSystemUtils;
import vn.graphplatform.store.engine.Replica;
import vn.graphplatform.store.error.MissingStoreException;
import vn.graphplatform.store.log.Change;

/**
 * Nối Raft với các kho: Raft quyết định thứ tự các thay đổi, lớp này làm theo từng cái một. Chỉ cần chờ ổ đĩa ở phía
 * nhật ký; các kho thì lâu lâu mới đẩy xuống đĩa một lần, vì phần chưa kịp xuống luôn làm lại được từ nhật ký.
 */
final class StoreStateMachine extends BaseStateMachine {
    private static final Logger LOG = LoggerFactory.getLogger(StoreStateMachine.class);
    private static final long RETRY_MS = 3_000;
    /** Trong file ghi vị trí: chưa có chỗ nào để đọc lại, phải đọc từ đầu nhật ký. */
    private static final String NOWHERE = "-";

    /** Thay đổi do chính máy này gửi, mang theo luôn cách làm nhanh. Những thứ này không đi sang máy khác. */
    record Local(ByteString content, Change change, LongPredicate shortcut) implements Message {
        @Override
        public ByteString getContent() {
            return content;
        }

        static Local of(Change change, LongPredicate shortcut) {
            byte[] bytes = change.toBytes();
            byte[] all = ByteBuffer.allocate(Long.BYTES + bytes.length)
                    .putLong(System.currentTimeMillis())
                    .put(bytes)
                    .array();
            return new Local(UnsafeByteOperations.unsafeWrap(all), change, shortcut);
        }
    }

    /** Những máy có thể chép dữ liệu từ đó, máy nên thử trước đứng trước. */
    interface Sources {
        List<String> addresses();
    }

    private final Replica replica;
    private final Path positions;
    private final Path incoming;
    private final Path ready;
    private final String secret;
    private final Sources sources;
    private final Runnable lostLeadership;
    /**
     * Khởi động lại thì đọc nhật ký từ đây. Cố ý giữ chậm một nhịp, để máy khác tụt lại một chút vẫn theo được bằng
     * nhật ký.
     */
    private volatile LogPosition from;
    /** Mọi thay đổi tới đây chắc chắn đã nằm trên ổ đĩa. */
    private LogPosition synced;

    private volatile long time;
    private volatile long unsynced;
    private volatile boolean copying;
    private volatile boolean closed;

    StoreStateMachine(
            Replica replica, Path stores, Path directory, String secret, Sources sources, Runnable lostLeadership) {
        this.replica = replica;
        this.positions = directory.resolve("position");
        this.incoming = stores.resolve(".incoming");
        this.ready = stores.resolve(".ready");
        this.secret = secret;
        this.sources = sources;
        this.lostLeadership = lostLeadership;
        try {
            if (Files.exists(positions)) {
                List<String> lines = Files.readAllLines(positions);
                from = lines.getFirst().equals(NOWHERE) ? null : LogPosition.parse(lines.getFirst());
                synced = LogPosition.parse(lines.getLast());
                time = synced.time();
            }
            if (Files.exists(ready)) {
                useCopy();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Không đọc được " + directory, e);
        }
    }

    @Override
    public void initialize(RaftServer server, RaftGroupId group, RaftStorage storage) throws IOException {
        super.initialize(server, group, storage);
        getLifeCycle().startAndTransition(() -> {});
        if (from != null) {
            setLastAppliedTermIndex(from.toTermIndex());
        }
    }

    @Override
    public TransactionContext startTransaction(RaftClientRequest request) {
        return TransactionContext.newBuilder()
                .setStateMachine(this)
                .setClientRequest(request)
                .setStateMachineContext(request.getMessage() instanceof Local local ? local : null)
                .build();
    }

    @Override
    public synchronized CompletableFuture<Message> applyTransaction(TransactionContext transaction) {
        LogEntryProto entry = transaction.getLogEntry();
        long index = entry.getIndex();
        // Vừa chép trọn bộ từ máy khác thì các kho đã đi trước nhật ký một đoạn.
        if (from == null || index > from.index()) {
            ByteBuffer content = entry.getStateMachineLogEntry().getLogData().asReadOnlyByteBuffer();
            time = Math.max(time, content.getLong());
            unsynced += content.remaining();
            Local local = (Local) transaction.getStateMachineContext();
            try {
                if (local != null) {
                    replica.apply(local.change(), index, local.shortcut());
                } else {
                    replica.apply(Change.of(content), index, null);
                }
            } catch (MissingStoreException e) {
                LOG.warn("{}. Chép lại toàn bộ từ máy khác", e.getMessage());
                copyFromOthers(index);
            }
        }
        // Lỗi khác thì cứ để bay ra: Ratis dừng hẳn máy này. Bỏ qua một thay đổi rồi đi tiếp thì dữ liệu sai mà không
        // ai biết.
        updateLastAppliedTermIndex(entry.getTerm(), index);
        return CompletableFuture.completedFuture(Message.EMPTY);
    }

    /** Không đọc gì ở đây. Câu hỏi được trả lời nghĩa là đa số máy chủ vẫn coi máy này là máy chính. */
    @Override
    public CompletableFuture<Message> query(Message request) {
        return CompletableFuture.completedFuture(Message.EMPTY);
    }

    @Override
    public SnapshotInfo getLatestSnapshot() {
        return from == null ? null : new FileListSnapshotInfo(List.of(), from.toTermIndex());
    }

    /** Đẩy các kho xuống ổ đĩa, để bỏ được phần nhật ký cũ. */
    @Override
    public synchronized long takeSnapshot() throws IOException {
        TermIndex applied = getLastAppliedTermIndex();
        // Các kho vừa được chép về, còn đi trước nhật ký.
        if (applied == null || from != null && applied.getIndex() <= from.index()) {
            return from == null ? RaftLog.INVALID_LOG_INDEX : from.index();
        }
        replica.sync();
        save(synced, new LogPosition(applied.getTerm(), applied.getIndex(), time));
        unsynced = 0;
        replica.clean(synced.index(), from == null ? 0 : from.index());
        return from == null ? RaftLog.INVALID_LOG_INDEX : from.index();
    }

    private void save(LogPosition from, LogPosition synced) throws IOException {
        LogPosition.write(positions, List.of(from == null ? NOWHERE : from.toString(), synced.toString()));
        this.from = from;
        this.synced = synced;
    }

    /** Số byte đã làm theo từ lần đẩy xuống ổ đĩa gần nhất. */
    long unsynced() {
        return unsynced;
    }

    long time() {
        return time;
    }

    /**
     * Máy này có đủ dữ liệu để máy khác chép không. Đang chép dở từ máy khác thì không; hai máy mà chờ nhau thì chờ
     * mãi.
     */
    boolean complete() {
        return !copying && getLastAppliedTermIndex() != null && getLifeCycleState() == State.RUNNING;
    }

    /** Gửi trọn bộ kho ở đây cho một máy khác. */
    void send(Path folder, OutputStream out) throws IOException {
        replica.flush();
        FullCopy.Contents contents;
        try {
            synchronized (this) {
                TermIndex applied = getLastAppliedTermIndex();
                // Vừa chép về từ máy khác thì các kho đi trước nhật ký.
                LogPosition now = from != null && applied.getIndex() < from.index()
                        ? from
                        : new LogPosition(applied.getTerm(), applied.getIndex(), time);
                contents = new FullCopy.Contents(now, replica.names());
                Files.createDirectories(folder);
                replica.copyTo(folder);
            }
            FullCopy.write(contents, folder, out);
        } finally {
            FileSystemUtils.deleteRecursively(folder);
        }
    }

    /** Nhật ký của máy chính đã bỏ phần mà máy này cần. */
    @Override
    public CompletableFuture<TermIndex> notifyInstallSnapshotFromLeader(RoleInfoProto role, TermIndex firstInLog) {
        LOG.info("Máy này tụt lại quá xa, nhật ký chỉ còn từ {}. Chép lại toàn bộ từ máy khác", firstInLog.getIndex());
        return CompletableFuture.supplyAsync(
                () -> {
                    synchronized (this) {
                        copyFromOthers(firstInLog.getIndex() - 1);
                        return from.toTermIndex();
                    }
                },
                work -> Thread.ofVirtual().start(work));
    }

    /** Thử lần lượt từng máy tới khi được. Trong lúc đó máy này không làm theo gì thêm. */
    private void copyFromOthers(long atLeast) {
        copying = true;
        try {
            tryOthers(atLeast);
        } finally {
            copying = false;
        }
    }

    private void tryOthers(long atLeast) {
        while (!closed) {
            for (String address : sources.addresses()) {
                try {
                    FileSystemUtils.deleteRecursively(incoming);
                    Files.createDirectories(incoming);
                    FullCopy.Contents contents = FullCopy.fetch(address, secret, atLeast, incoming);
                    if (contents == null) {
                        continue;
                    }
                    LogPosition.write(incoming.resolve("contents"), contents.lines());
                    Files.move(incoming, ready);
                    useCopy();
                    LOG.info(
                            "Đã chép xong {} kho từ {}, tới thay đổi {}",
                            contents.stores().size(),
                            address,
                            contents.position().index());
                    return;
                } catch (IOException e) {
                    LOG.warn("Chưa chép được dữ liệu từ {}: {}", address, e.toString());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Bị dừng khi đang chép dữ liệu", e);
                }
            }
            try {
                Thread.sleep(RETRY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Bị dừng khi đang chép dữ liệu", e);
            }
        }
        throw new IllegalStateException("Máy chủ đang tắt");
    }

    /** Đưa bộ kho vừa chép vào dùng. Máy tắt ở bất kỳ đâu trong hàm này thì lần khởi động sau làm nốt. */
    private void useCopy() throws IOException {
        FullCopy.Contents contents = FullCopy.Contents.parse(Files.readAllLines(ready.resolve("contents")));
        replica.replaceAll(ready, contents.stores());
        save(contents.position(), contents.position());
        time = Math.max(time, contents.position().time());
        unsynced = 0;
        FileSystemUtils.deleteRecursively(ready);
    }

    @Override
    public void pause() {
        getLifeCycle().transition(State.PAUSING);
        getLifeCycle().transition(State.PAUSED);
    }

    @Override
    public void reinitialize() {
        if (from != null) {
            setLastAppliedTermIndex(from.toTermIndex());
        }
        if (getLifeCycleState() == State.PAUSED) {
            getLifeCycle().transition(State.STARTING);
            getLifeCycle().transition(State.RUNNING);
        }
    }

    @Override
    public void notifyNotLeader(Collection<TransactionContext> pending) {
        lostLeadership.run();
    }

    @Override
    public void close() throws IOException {
        closed = true;
        super.close();
    }
}

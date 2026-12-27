package vn.graphplatform.store.session;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ReadOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.Transaction;
import org.rocksdb.TransactionDB;
import org.rocksdb.TransactionOptions;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;
import org.springframework.modulith.NamedInterface;
import vn.graphplatform.store.error.ConflictException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.Change;
import vn.graphplatform.store.log.ChangeLog;
import vn.graphplatform.store.model.Table;

/** Một giao dịch ghi. Đọc trong giao dịch thì thấy cả những gì chính nó vừa ghi. */
@NamedInterface("session")
public final class StoreTransaction extends StoreReader {
    private static final TransactionOptions WHOLE = new TransactionOptions().setDeadlockDetect(true);
    /**
     * Hai phần của một giao dịch mà chờ nhau thì chờ mãi, vì chúng chỉ nhả khóa cùng lúc. Nên chỉ chờ đủ lâu cho người
     * ngoài làm xong.
     */
    private static final TransactionOptions PART =
            new TransactionOptions().setDeadlockDetect(true).setLockTimeout(100);
    /** Tên của dòng ghi lại đã làm theo nhật ký chung tới đâu, trong bảng dấu. */
    static final byte[] FOLLOWED = key("followed");
    /** Phần đầu của một gói ghi: 8 byte số thứ tự, 4 byte số dòng. */
    private static final int BATCH_HEADER = 12;

    private static final byte PLACEHOLDER = 0x0D;
    /** Dùng cho những lần ghi mà mất cũng làm lại được. */
    private static final WriteOptions NO_WAIT = new WriteOptions();

    /**
     * Kho mà giao dịch chạy trên đó.
     *
     * @param marks bảng chứa dấu của những lần chốt nhiều phần, xem {@link #commit}, và chỗ đã làm theo nhật ký chung
     * @param log nhật ký chung của các máy chủ, null nếu chỉ có một máy
     */
    record Target(
            String name,
            TransactionDB db,
            Map<Table, ColumnFamilyHandle> tables,
            ColumnFamilyHandle marks,
            WriteOptions writing,
            ChangeLog log) {
        long followed() {
            byte[] index = run(() -> db.get(marks, FOLLOWED));
            return index == null ? 0 : ByteBuffer.wrap(index).getLong();
        }
    }

    private interface Action<T> {
        T run() throws RocksDBException;
    }

    private final Target target;
    private final Transaction tx;
    private final ReadOptions options = new ReadOptions();
    private final List<StoreTransaction> parts = new ArrayList<>();
    private final String name = UUID.randomUUID().toString();
    private boolean committed;

    StoreTransaction(Target target) {
        this(target, WHOLE);
    }

    private StoreTransaction(Target target, TransactionOptions kind) {
        super(target.tables());
        this.target = target;
        this.tx = target.db().beginTransaction(target.writing(), kind);
    }

    @Override
    public byte[] get(Table table, byte[] key) {
        return use(() -> tx.get(options, handle(table), key));
    }

    /** Giữ khóa này cho riêng mình đến hết giao dịch, rồi trả về giá trị mới nhất. Giữ được cả khóa chưa tồn tại. */
    public byte[] lock(Table table, byte[] key) {
        return use(() -> tx.getForUpdate(options, handle(table), key, true));
    }

    /** Như {@link #lock} nhưng nhiều giao dịch cùng giữ được, chỉ chặn giao dịch muốn sửa hoặc xóa khóa này. */
    public byte[] share(Table table, byte[] key) {
        return use(() -> tx.getForUpdate(options, handle(table), key, false));
    }

    public void put(Table table, byte[] key, byte[] value) {
        use(() -> {
            tx.put(handle(table), key, value);
            return null;
        });
    }

    public void delete(Table table, byte[] key) {
        use(() -> {
            tx.delete(handle(table), key);
            return null;
        });
    }

    /** Đánh dấu chỗ này, để {@link #back} quay lại được. */
    public void mark() {
        run(() -> {
            tx.setSavePoint();
            return null;
        });
    }

    /** Bỏ mọi thứ đã ghi từ lần {@link #mark} gần nhất chưa quay lại. */
    public void back() {
        run(() -> {
            tx.rollbackToSavePoint();
            return null;
        });
    }

    /**
     * Chia việc cho nhiều luồng. Mỗi phần là một giao dịch riêng, nhưng được chốt cùng lúc với giao dịch này hoặc cùng
     * bị bỏ. Phần này không thấy phần kia vừa ghi gì, và hai phần đụng cùng một khóa thì báo {@link ConflictException}.
     */
    public <P, T> List<T> together(List<P> pieces, BiFunction<StoreTransaction, P, T> work) {
        int before = parts.size();
        for (int i = 0; i < pieces.size(); i++) {
            parts.add(new StoreTransaction(target, PART));
        }
        return parallel(pieces.size(), i -> {
            StoreTransaction part = parts.get(before + i);
            T result = work.apply(part, pieces.get(i));
            // Có nhật ký chung thì chính nó giữ các phần đi cùng nhau, không cần chốt hai pha.
            if (target.log() == null) {
                part.prepare(name + ":" + (before + i));
            }
            return result;
        });
    }

    /** Ghi phần này xuống nhật ký. Từ đây nó chốt được bất cứ lúc nào, kể cả sau khi máy tắt rồi mở lại. */
    private void prepare(String name) {
        run(() -> {
            tx.setName(name);
            tx.prepare();
            return null;
        });
    }

    /**
     * Giao dịch có nhiều phần thì chốt hai pha: các phần đã nằm sẵn trong nhật ký, giao dịch chính chốt kèm một cái
     * dấu, rồi tới lượt các phần. Máy tắt ở giữa thì khi mở lại, {@link #recover} thấy dấu là chốt nốt, không thấy dấu
     * là bỏ.
     */
    void commit() {
        if (target.log() != null) {
            share();
            return;
        }
        decide();
        if (!parts.isEmpty()) {
            complete();
        }
    }

    void decide() {
        run(() -> {
            if (!parts.isEmpty()) {
                tx.put(target.marks(), key(name), new byte[0]);
            }
            tx.commit();
            return null;
        });
        committed = true;
        // Giao dịch chính đã chốt nên các phần chỉ còn một đường là chốt theo.
        parts.forEach(part -> part.committed = true);
    }

    private void complete() {
        parallel(
                parts.size(),
                i -> run(() -> {
                    Transaction part = parts.get(i).tx;
                    part.setWriteOptions(NO_WAIT);
                    part.commit();
                    return null;
                }));
        run(() -> {
            target.db().delete(target.marks(), NO_WAIT, key(name));
            return null;
        });
    }

    /**
     * Chốt qua nhật ký chung. Mọi khóa vẫn được giữ trong lúc chờ đa số máy chủ nhận thay đổi này, rồi luồng làm theo
     * nhật ký chốt luôn giao dịch đang mở, khỏi phải ghi lại từ đầu.
     */
    private void share() {
        List<byte[]> changes = Stream.concat(parts.stream(), Stream.of(this))
                .map(StoreTransaction::changes)
                .filter(Objects::nonNull)
                .toList();
        if (changes.isEmpty()) {
            return;
        }
        AtomicBoolean taken = new AtomicBoolean();
        CompletableFuture<Void> done = new CompletableFuture<>();
        try {
            target.log().append(new Change.Write(target.name(), changes), index -> {
                if (!taken.compareAndSet(false, true)) {
                    return false;
                }
                try {
                    follow(index);
                    done.complete(null);
                } catch (RuntimeException e) {
                    done.completeExceptionally(e);
                    throw e;
                }
                return true;
            });
        } catch (RuntimeException e) {
            // Không có ai chốt thì bỏ giao dịch này. Đang có người chốt thì nó thành công, dù câu trả lời đã lạc mất.
            if (taken.compareAndSet(false, true)) {
                throw e;
            }
            done.join();
        }
    }

    /** Những gì đã ghi, dạng gói của RocksDB; null nếu chưa ghi gì. */
    private byte[] changes() {
        return run(() -> {
            WriteBatch batch = tx.getWriteBatch().getWriteBatch();
            return batch.count() == 0 ? null : withoutPlaceholder(batch.data());
        });
    }

    /**
     * RocksDB để sẵn một byte ngay sau phần đầu của gói, phòng khi giao dịch được chốt hai pha. Ghi lại gói đó ở máy
     * khác thì chính RocksDB không nhận byte này, nên phải bỏ đi.
     */
    private static byte[] withoutPlaceholder(byte[] batch) {
        if (batch[BATCH_HEADER] != PLACEHOLDER) {
            return batch;
        }
        byte[] rest = new byte[batch.length - 1];
        System.arraycopy(batch, 0, rest, 0, BATCH_HEADER);
        System.arraycopy(batch, BATCH_HEADER + 1, rest, BATCH_HEADER, rest.length - BATCH_HEADER);
        return rest;
    }

    /**
     * Giao dịch chính chốt sau cùng, kèm chỗ đã làm theo. Máy tắt ở giữa thì chỗ đó chưa đổi, nên khi mở lại cả thay
     * đổi này được làm lại.
     */
    private void follow(long index) {
        parallel(parts.size(), i -> {
            parts.get(i).commitWithoutWaiting();
            return null;
        });
        run(() -> {
            tx.put(target.marks(), FOLLOWED, number(index));
            return null;
        });
        commitWithoutWaiting();
    }

    /** Không chờ ổ đĩa ghi xong, vì mất thì còn làm lại được từ nhật ký chung. */
    private void commitWithoutWaiting() {
        run(() -> {
            tx.setWriteOptions(NO_WAIT);
            tx.commit();
            return null;
        });
        committed = true;
    }

    static byte[] number(long index) {
        return ByteBuffer.allocate(Long.BYTES).putLong(index).array();
    }

    /** Làm nốt những lần chốt nhiều phần bị đứt giữa chừng. Gọi khi vừa mở kho, trước khi có ai dùng. */
    static void recover(TransactionDB db, ColumnFamilyHandle marks) throws RocksDBException {
        for (Transaction part : db.getAllPreparedTransactions()) {
            String name = part.getName().substring(0, part.getName().indexOf(':'));
            if (db.get(marks, key(name)) == null) {
                part.rollback();
            } else {
                part.commit();
            }
        }
        try (RocksIterator done = db.newIterator(marks)) {
            for (done.seekToFirst(); done.isValid(); done.next()) {
                if (!Arrays.equals(done.key(), FOLLOWED)) {
                    db.delete(marks, done.key());
                }
            }
        }
    }

    private static byte[] key(String name) {
        return name.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean frozen() {
        return false;
    }

    @Override
    ReadOptions options() {
        return options;
    }

    @Override
    RocksDB db() {
        return target.db();
    }

    @Override
    RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options) {
        return tx.getIterator(options, table);
    }

    @Override
    public void close() {
        parts.forEach(StoreTransaction::close);
        super.close();
        try {
            if (!committed) {
                tx.rollback();
            }
        } catch (RocksDBException e) {
            throw new StoreException("Không hủy được giao dịch", e);
        } finally {
            tx.close();
            options.close();
        }
    }

    /** Luôn chờ đủ mọi luồng, kể cả khi có luồng hỏng, vì không được hủy một giao dịch mà luồng khác còn đang dùng. */
    @SuppressWarnings("unchecked")
    private static <T> List<T> parallel(int count, IntFunction<T> work) {
        Object[] results = new Object[count];
        Throwable[] errors = new Throwable[count];
        IntStream.range(0, count).parallel().forEach(i -> {
            try {
                results[i] = work.apply(i);
            } catch (Throwable e) {
                errors[i] = e;
            }
        });
        for (Throwable error : errors) {
            if (error instanceof RuntimeException e) {
                throw e;
            }
            if (error instanceof Error e) {
                throw e;
            }
        }
        return (List<T>) Arrays.asList(results);
    }

    /** Máy này không còn là máy chính thì dừng ngay ở đây, để nhả các khóa đang giữ. */
    private <T> T use(Action<T> action) {
        if (target.log() != null) {
            target.log().check();
        }
        return run(action);
    }

    private static <T> T run(Action<T> action) {
        try {
            return action.run();
        } catch (RocksDBException e) {
            throw conflict(e) ? new ConflictException(e) : new StoreException("Ghi dữ liệu bị lỗi", e);
        }
    }

    static boolean conflict(RocksDBException e) {
        return switch (e.getStatus() == null ? null : e.getStatus().getCode()) {
            case Busy, TimedOut, TryAgain -> true;
            case null, default -> false;
        };
    }
}

package vn.graphplatform.store.session;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.RocksDBException;
import org.rocksdb.TransactionDB;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;
import vn.graphplatform.store.error.ConflictException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.ChangeLog;
import vn.graphplatform.store.model.Table;

/**
 * Mở và kết thúc các phiên trên một kho đã được GraphStore giữ khóa. Chỉ phần quản lý kho gọi lớp này.
 * Giao dịch phải chốt trước khi trả kết quả. Mỗi lần thử lại tạo một giao dịch mới.
 */
public final class StoreSessions {
    private static final int ATTEMPTS = 10;

    private final StoreTransaction.Target target;
    /** Vị trí trong nhật ký khi mở kho và sau mỗi lần phát lại. */
    private volatile long followed;

    public StoreSessions(
            String name,
            TransactionDB db,
            Map<Table, ColumnFamilyHandle> tables,
            ColumnFamilyHandle marks,
            WriteOptions writing,
            ChangeLog log)
            throws RocksDBException {
        StoreTransaction.recover(db, marks);
        target = new StoreTransaction.Target(name, db, tables, marks, writing, log);
        followed = target.followed();
    }

    public <T> T read(Function<StoreReader, T> work) {
        try (SnapshotReader reader = new SnapshotReader(target.db(), target.tables())) {
            return work.apply(reader);
        }
    }

    public <T> T write(Function<StoreTransaction, T> work) {
        for (int attempt = 1; ; attempt++) {
            try (StoreTransaction tx = new StoreTransaction(target)) {
                T result = work.apply(tx);
                tx.commit();
                return result;
            } catch (ConflictException e) {
                if (attempt == ATTEMPTS) {
                    throw e;
                }
                pause(attempt);
            }
        }
    }

    /** Ghi lại đúng những gói mà máy chính đã ghi. Đã làm theo rồi thì bỏ qua. */
    public void follow(List<byte[]> batches, long index) {
        if (index <= followed) {
            return;
        }
        for (int i = 0; i < batches.size(); i++) {
            try (WriteBatch batch = new WriteBatch(batches.get(i));
                    WriteOptions options = new WriteOptions()) {
                if (i == batches.size() - 1) {
                    batch.put(target.marks(), StoreTransaction.FOLLOWED, StoreTransaction.number(index));
                }
                write(options, batch);
            } catch (RocksDBException e) {
                throw new StoreException("Không làm theo được nhật ký chung", e);
            }
        }
        followed = index;
    }

    /** Máy này vừa thôi làm máy chính thì có thể còn giao dịch dở đang giữ khóa. Chúng sắp bị bỏ nên chờ là được. */
    private void write(WriteOptions options, WriteBatch batch) throws RocksDBException {
        for (int attempt = 1; ; attempt++) {
            try {
                target.db().write(options, batch);
                return;
            } catch (RocksDBException e) {
                if (!StoreTransaction.conflict(e)) {
                    throw e;
                }
                pause(Math.min(attempt, ATTEMPTS));
            }
        }
    }

    public void forgetFollowed() {
        try {
            target.db().delete(target.marks(), StoreTransaction.FOLLOWED);
        } catch (RocksDBException e) {
            throw new StoreException("Không đặt lại được chỗ đã làm theo", e);
        }
        followed = 0;
    }

    private static void pause(int attempt) {
        try {
            // Chờ một lúc ngẫu nhiên để hai giao dịch vừa đụng nhau không đụng lại đúng lúc đó.
            Thread.sleep(ThreadLocalRandom.current().nextInt(5 * attempt) + 1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StoreException("Bị dừng khi đang chờ ghi lại", e);
        }
    }
}

package vn.graphplatform.store.engine;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.rocksdb.Checkpoint;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.CompactRangeOptions;
import org.rocksdb.CompactRangeOptions.BottommostLevelCompaction;
import org.rocksdb.FlushOptions;
import org.rocksdb.LogFile;
import org.rocksdb.RocksDBException;
import org.rocksdb.TransactionDB;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;
import vn.graphplatform.store.error.StoreClosedException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.ChangeLog;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;
import vn.graphplatform.store.session.StoreReader;
import vn.graphplatform.store.session.StoreSessions;
import vn.graphplatform.store.session.StoreTransaction;

/** Kho dữ liệu của một đồ thị, nằm trọn trong một thư mục. */
public final class GraphStore {
    /** Chép cả kho qua nhật ký chung thì mỗi lần gửi chừng này. */
    private static final long PACKET = 4 << 20;

    private final TransactionDB db;
    private final Map<Table, ColumnFamilyHandle> tables;
    private final ColumnFamilyHandle marks;
    private final StoreSessions sessions;
    /** Ai đang dùng kho thì giữ khóa đọc, đóng kho thì cần khóa ghi. Nhờ vậy kho không bị đóng giữa chừng. */
    private final ReentrantReadWriteLock use = new ReentrantReadWriteLock();

    private final ReentrantReadWriteLock writers = new ReentrantReadWriteLock();
    private volatile long schemaVersion;
    private boolean closed;

    GraphStore(
            String name,
            TransactionDB db,
            Map<Table, ColumnFamilyHandle> tables,
            ColumnFamilyHandle marks,
            WriteOptions writing,
            ChangeLog log)
            throws RocksDBException {
        this.db = db;
        this.tables = tables;
        this.marks = marks;
        this.sessions = new StoreSessions(name, db, tables, marks, writing, log);
    }

    /** Đọc trên một ảnh chụp: từ đầu đến cuối {@code work} chỉ thấy dữ liệu của cùng một thời điểm. */
    public <T> T read(Function<StoreReader, T> work) {
        return using(() -> sessions.read(work));
    }

    /**
     * Ghi trong một giao dịch: được hết hoặc không được gì. Khi đụng giao dịch khác thì {@code work} được chạy lại từ
     * đầu, nên nó không được sửa gì bên ngoài kho.
     */
    public <T> T write(Function<StoreTransaction, T> work) {
        return using(() -> holding(writers.readLock(), () -> sessions.write(work)));
    }

    /** Phiên bản schema mà mọi lần ghi đang chạy đều theo. */
    public long schemaVersion() {
        return schemaVersion;
    }

    /**
     * Chờ mọi giao dịch đang ghi chạy xong rồi mới chuyển sang phiên bản schema mới. Nhờ vậy không bao giờ có hai bên
     * cùng ghi mà theo hai schema khác nhau.
     */
    public void useSchema(long version) {
        holding(writers.writeLock(), () -> schemaVersion = Math.max(schemaVersion, version));
    }

    /** Chép kho sang thư mục khác trong lúc vẫn đọc ghi bình thường. Cùng ổ đĩa thì gần như tức thì. */
    public void copyTo(Path folder) {
        using(() -> {
            try (Checkpoint checkpoint = Checkpoint.create(db)) {
                checkpoint.createCheckpoint(folder.toString());
                return null;
            } catch (RocksDBException e) {
                throw new StoreException("Không chép được dữ liệu sang " + folder, e);
            }
        });
    }

    /** Phát lại thay đổi của máy chính trong khi kho còn mở. */
    void follow(List<byte[]> batches, long index) {
        using(() -> {
            sessions.follow(batches, index);
            return null;
        });
    }

    void forgetFollowed() {
        using(() -> {
            sessions.forgetFollowed();
            return null;
        });
    }

    void sync() {
        holding(use.readLock(), () -> {
            if (closed) {
                return null;
            }
            try {
                db.syncWal();
            } catch (RocksDBException e) {
                throw new StoreException("Không ghi được nhật ký xuống đĩa", e);
            }
            return null;
        });
    }

    void flush() {
        using(() -> {
            try (FlushOptions wait = new FlushOptions().setWaitForFlush(true)) {
                db.flush(wait, List.copyOf(tables.values()));
            } catch (RocksDBException e) {
                throw new StoreException("Không ghi được dữ liệu xuống file", e);
            }
            return null;
        });
    }

    /** Gửi mọi dòng của kho kia tới {@code sink}, thành từng gói mà ghi vào kho này là đúng bảng. */
    void fillFrom(GraphStore source, Consumer<byte[]> sink) {
        source.read(reader -> {
            try (WriteBatch batch = new WriteBatch()) {
                for (Table table : Table.values()) {
                    try (KeyRangeScan rows = reader.scan(table, new byte[0], null)) {
                        while (rows.next()) {
                            batch.put(tables.get(table), rows.key(), rows.value());
                            if (batch.getDataSize() >= PACKET) {
                                send(batch, sink);
                            }
                        }
                    }
                }
                send(batch, sink);
            } catch (RocksDBException e) {
                throw new StoreException("Không chép được dữ liệu vào kho mới", e);
            }
            return null;
        });
    }

    private static void send(WriteBatch batch, Consumer<byte[]> sink) throws RocksDBException {
        if (batch.count() == 0) {
            return;
        }
        sink.accept(batch.data());
        batch.clear();
    }

    /** Số khóa ước lượng, lấy ngay không phải đếm. */
    public long estimate(Table table) {
        return property(table, "rocksdb.estimate-num-keys");
    }

    /** Tăng sau mỗi lần ghi. Hai lần hỏi ra cùng một số thì giữa hai lần đó không có gì đổi. */
    public long version() {
        return using(() -> db.getLatestSequenceNumber());
    }

    /** Dung lượng trên đĩa, gồm cả nhật ký vì phần vừa ghi mới chỉ nằm ở đó. */
    public long bytes() {
        long total = 0;
        for (Table table : Table.values()) {
            total += property(table, "rocksdb.total-sst-files-size");
        }
        return total
                + using(() -> {
                    try {
                        return db.getSortedWalFiles().stream()
                                .mapToLong(LogFile::sizeFileBytes)
                                .sum();
                    } catch (RocksDBException e) {
                        throw new StoreException("Không đọc được số liệu của kho", e);
                    }
                });
    }

    /** Dọn phần đã xóa và xếp lại file để đọc nhanh hơn. */
    public void compact() {
        using(() -> {
            try (FlushOptions flush = new FlushOptions().setWaitForFlush(true);
                    CompactRangeOptions all = new CompactRangeOptions()
                            .setBottommostLevelCompaction(BottommostLevelCompaction.kForceOptimized)) {
                for (ColumnFamilyHandle table : tables.values()) {
                    db.flush(flush, table);
                    db.compactRange(table, null, null, all);
                }
                return null;
            } catch (RocksDBException e) {
                throw new StoreException("Không dọn được dữ liệu", e);
            }
        });
    }

    void close() {
        holding(use.writeLock(), () -> {
            if (closed) {
                return null;
            }
            closed = true;
            try {
                db.syncWal();
            } catch (RocksDBException e) {
                throw new StoreException("Không ghi được nhật ký xuống đĩa khi đóng", e);
            } finally {
                tables.values().forEach(ColumnFamilyHandle::close);
                marks.close();
                db.close();
            }
            return null;
        });
    }

    private long property(Table table, String name) {
        return using(() -> {
            try {
                return db.getLongProperty(tables.get(table), name);
            } catch (RocksDBException e) {
                throw new StoreException("Không đọc được số liệu của kho", e);
            }
        });
    }

    private <T> T using(Supplier<T> work) {
        return holding(use.readLock(), () -> {
            if (closed) {
                throw new StoreClosedException();
            }
            return work.get();
        });
    }

    private static <T> T holding(Lock lock, Supplier<T> work) {
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }
}

package vn.graphplatform.store.session;

import java.util.Map;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ReadOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.Snapshot;
import org.rocksdb.TransactionDB;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.model.Table;

final class SnapshotReader extends StoreReader {
    private final TransactionDB db;
    private final Snapshot snapshot;
    private final ReadOptions options;

    SnapshotReader(TransactionDB db, Map<Table, ColumnFamilyHandle> tables) {
        super(tables);
        this.db = db;
        this.snapshot = db.getSnapshot();
        this.options = new ReadOptions().setSnapshot(snapshot);
    }

    @Override
    public byte[] get(Table table, byte[] key) {
        try {
            return db.get(handle(table), options, key);
        } catch (RocksDBException e) {
            throw new StoreException("Đọc dữ liệu bị lỗi", e);
        }
    }

    @Override
    public boolean frozen() {
        return true;
    }

    @Override
    ReadOptions options() {
        return options;
    }

    @Override
    RocksDB db() {
        return db;
    }

    @Override
    RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options) {
        return db.newIterator(table, options);
    }

    @Override
    public void close() {
        super.close();
        options.close();
        db.releaseSnapshot(snapshot);
    }
}

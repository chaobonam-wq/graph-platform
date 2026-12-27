package vn.graphplatform.store.engine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.rocksdb.BlockBasedTableConfig;
import org.rocksdb.BloomFilter;
import org.rocksdb.Cache;
import org.rocksdb.ColumnFamilyDescriptor;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.CompressionType;
import org.rocksdb.DBOptions;
import org.rocksdb.InfoLogLevel;
import org.rocksdb.LRUCache;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.TransactionDB;
import org.rocksdb.TransactionDBOptions;
import org.rocksdb.WriteBufferManager;
import org.rocksdb.WriteOptions;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.ChangeLog;
import vn.graphplatform.store.model.Table;

/** Cấu hình RocksDB dùng chung, để mọi đồ thị cùng nằm trong một giới hạn bộ nhớ. */
final class StoreEngine implements AutoCloseable {
    static {
        RocksDB.loadLibrary();
    }

    private final Cache cache;
    private final WriteBufferManager writeBuffers;
    private final BloomFilter filter = new BloomFilter(10);
    private final ColumnFamilyOptions tableOptions;
    private final DBOptions existing;
    private final DBOptions creating;
    private final TransactionDBOptions locking;
    private final WriteOptions writing;

    StoreEngine(StoreProperties settings) {
        cache = new LRUCache(settings.cache().toBytes());
        writeBuffers = new WriteBufferManager(settings.writeBuffer().toBytes(), cache);
        tableOptions = new ColumnFamilyOptions()
                .setTableFormatConfig(new BlockBasedTableConfig()
                        .setBlockCache(cache)
                        .setFilterPolicy(filter)
                        .setBlockSize(16 << 10)
                        .setCacheIndexAndFilterBlocks(true)
                        .setPinL0FilterAndIndexBlocksInCache(true))
                .setWriteBufferSize(Math.max(4 << 20, settings.writeBuffer().toBytes() / 4))
                .setLevelCompactionDynamicLevelBytes(true)
                .setCompressionType(CompressionType.LZ4_COMPRESSION)
                .setBottommostCompressionType(CompressionType.ZSTD_COMPRESSION);
        existing = new DBOptions()
                .setCreateMissingColumnFamilies(true)
                .setWriteBufferManager(writeBuffers)
                .setMaxBackgroundJobs(4)
                .setInfoLogLevel(InfoLogLevel.WARN_LEVEL)
                .setKeepLogFileNum(2);
        creating = new DBOptions(existing).setCreateIfMissing(true).setErrorIfExists(true);
        long timeout = settings.lockTimeout().toMillis();
        locking = new TransactionDBOptions().setTransactionLockTimeout(timeout).setDefaultLockTimeout(timeout);
        writing = new WriteOptions().setSync(settings.sync());
    }

    /** @param log nhật ký chung của các máy chủ, hoặc null nếu chỉ có một máy */
    GraphStore create(Path folder, String name, ChangeLog log) {
        try {
            Files.createDirectories(folder);
        } catch (java.io.IOException e) {
            throw new StoreException("Không tạo được thư mục " + folder, e);
        }
        return open(folder, name, log, creating);
    }

    GraphStore open(Path folder, String name, ChangeLog log) {
        return open(folder, name, log, existing);
    }

    private GraphStore open(Path folder, String name, ChangeLog log, DBOptions options) {
        List<ColumnFamilyDescriptor> names = new ArrayList<>();
        names.add(new ColumnFamilyDescriptor(RocksDB.DEFAULT_COLUMN_FAMILY, tableOptions));
        for (Table table : Table.values()) {
            names.add(new ColumnFamilyDescriptor(table.name().getBytes(StandardCharsets.UTF_8), tableOptions));
        }
        List<ColumnFamilyHandle> handles = new ArrayList<>();
        try {
            TransactionDB db = TransactionDB.open(options, locking, folder.toString(), names, handles);
            Map<Table, ColumnFamilyHandle> tables = new EnumMap<>(Table.class);
            for (Table table : Table.values()) {
                tables.put(table, handles.get(table.ordinal() + 1));
            }
            return new GraphStore(name, db, tables, handles.getFirst(), writing, log);
        } catch (RocksDBException e) {
            throw new StoreException("Không mở được dữ liệu ở " + folder, e);
        }
    }

    @Override
    public void close() {
        writing.close();
        locking.close();
        creating.close();
        existing.close();
        tableOptions.close();
        filter.close();
        writeBuffers.close();
        cache.close();
    }
}

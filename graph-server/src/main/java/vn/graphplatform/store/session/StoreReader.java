package vn.graphplatform.store.session;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.Range;
import org.rocksdb.ReadOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.SizeApproximationFlag;
import org.rocksdb.Slice;
import org.springframework.modulith.NamedInterface;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.model.Table;

/** Đọc các bảng của một đồ thị. Chỉ dùng trong hàm truyền cho {@code GraphStore.read} hoặc {@code GraphStore.write}. */
@NamedInterface("session")
public abstract sealed class StoreReader implements AutoCloseable permits SnapshotReader, StoreTransaction {
    /** Tới chừng này khóa thì thôi đếm mà chuyển sang ước lượng. */
    private static final int COUNTED = 100;

    private static final byte[] LAST = {-1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1};

    /** Tìm điểm giữa của hai khóa thì xét chừng này byte, vừa đủ để một số long không bị âm. */
    private static final int NUMBER = 7;

    private final Map<Table, ColumnFamilyHandle> tables;
    private final Set<KeyRangeScan> scans = ConcurrentHashMap.newKeySet();

    StoreReader(Map<Table, ColumnFamilyHandle> tables) {
        this.tables = tables;
    }

    /** Giá trị của khóa, hoặc null nếu không có. */
    public abstract byte[] get(Table table, byte[] key);

    /**
     * Dữ liệu có đứng yên trong suốt lúc đọc không. Trong một giao dịch ghi thì không, vì chính nó có thể vừa đọc vừa
     * sửa.
     */
    public abstract boolean frozen();

    abstract ReadOptions options();

    abstract RocksDB db();

    abstract RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options);

    /** Mọi khóa từ {@code from} đến ngay trước {@code to}. {@code to} là null thì chạy tới cuối bảng. */
    public KeyRangeScan scan(Table table, byte[] from, byte[] to) {
        KeyRangeScan keyRangeScan = new KeyRangeScan(this, handle(table), from, to);
        scans.add(keyRangeScan);
        return keyRangeScan;
    }

    /** Mọi khóa bắt đầu bằng {@code prefix}. */
    public KeyRangeScan prefix(Table table, byte[] prefix) {
        return scan(table, prefix, after(prefix));
    }

    /**
     * Khoảng bao nhiêu khóa nằm từ {@code from} đến ngay trước {@code to}. Ít thì đếm đúng, nhiều thì suy từ dung lượng
     * của đoạn đó, nên đồ thị lớn mấy cũng trả lời ngay.
     */
    public long estimate(Table table, byte[] from, byte[] to) {
        long count = 0;
        try (KeyRangeScan keyRangeScan = scan(table, from, to)) {
            while (count < COUNTED && keyRangeScan.next()) {
                count++;
            }
        }
        if (count < COUNTED) {
            return count;
        }
        ColumnFamilyHandle handle = handle(table);
        try (Slice start = new Slice(from);
                Slice end = new Slice(to == null ? LAST : to)) {
            Range range = new Range(start, end);
            long waiting = db().getLongProperty(handle, "rocksdb.num-entries-active-mem-table")
                    + db().getLongProperty(handle, "rocksdb.num-entries-imm-mem-tables");
            long inFiles = Math.max(0, db().getLongProperty(handle, "rocksdb.estimate-num-keys") - waiting);
            long size = db().getLongProperty(handle, "rocksdb.live-sst-files-size");
            long part = db().getApproximateSizes(handle, List.of(range), SizeApproximationFlag.INCLUDE_FILES)[0];
            long filed = size == 0 ? 0 : Math.round((double) part / size * inFiles);
            return Math.max(count, filed + db().getApproximateMemTableStats(handle, range).count);
        } catch (RocksDBException e) {
            throw new StoreException("Không đọc được số liệu của kho", e);
        }
    }

    /**
     * Những khóa cắt đoạn từ {@code from} đến ngay trước {@code to} thành chừng {@code parts} khúc nặng gần bằng nhau,
     * xếp tăng dần. Độ nặng chỉ là ước lượng, nhưng cắt ở đâu thì nối các khúc lại cũng vẫn được đúng đoạn ban đầu.
     */
    public List<byte[]> split(Table table, byte[] from, byte[] to, int parts) {
        List<byte[]> cuts = new ArrayList<>();
        byte[] last;
        try (KeyRangeScan ends = scan(table, from, to)) {
            last = ends.last();
        }
        if (last != null) {
            cut(table, from, last, bytes(table, from, last) / parts, cuts);
        }
        return cuts;
    }

    /** Khúc này còn nặng thì cắt đôi ở giữa khoảng khóa, rồi làm tiếp với hai nửa. */
    private void cut(Table table, byte[] from, byte[] last, long most, List<byte[]> cuts) {
        if (bytes(table, from, last) <= most) {
            return;
        }
        byte[] first = first(table, from, last);
        if (first == null) {
            return;
        }
        // Cắt ở khóa có thật đầu tiên kể từ điểm giữa. Nửa sau không có khóa nào thì mọi khóa nằm ở nửa đầu, nên tìm
        // tiếp điểm giữa của nửa đó.
        byte[] middle = null;
        for (byte[] end = last; middle == null; ) {
            byte[] half = middle(first, end);
            // Không còn gì ở giữa hai khóa thì đoạn này nặng vì một dòng, cắt nữa cũng vậy.
            if (Arrays.compareUnsigned(half, first) <= 0 || Arrays.compareUnsigned(half, end) >= 0) {
                return;
            }
            end = half;
            middle = first(table, end, last);
        }
        cut(table, first, middle, most, cuts);
        cuts.add(middle);
        cut(table, middle, last, most, cuts);
    }

    private byte[] first(Table table, byte[] from, byte[] to) {
        try (KeyRangeScan keyRangeScan = scan(table, from, to)) {
            return keyRangeScan.next() ? keyRangeScan.key() : null;
        }
    }

    /** Điểm giữa của hai khóa, coi mấy byte kể từ chỗ chúng khác nhau là một số. */
    private static byte[] middle(byte[] low, byte[] high) {
        int same = Arrays.mismatch(low, high);
        long a = number(low, same);
        long half = a + (number(high, same) - a) / 2;
        byte[] middle = Arrays.copyOf(low, same + NUMBER);
        for (int i = 0; i < NUMBER; i++) {
            middle[same + i] = (byte) (half >>> Byte.SIZE * (NUMBER - 1 - i));
        }
        return middle;
    }

    private static long number(byte[] key, int at) {
        long number = 0;
        for (int i = 0; i < NUMBER; i++) {
            number = number << Byte.SIZE | (at + i < key.length ? key[at + i] & 0xFF : 0);
        }
        return number;
    }

    private long bytes(Table table, byte[] from, byte[] to) {
        try (Slice start = new Slice(from);
                Slice end = new Slice(to)) {
            return db().getApproximateSizes(
                            handle(table),
                            List.of(new Range(start, end)),
                            SizeApproximationFlag.INCLUDE_FILES,
                            SizeApproximationFlag.INCLUDE_MEMTABLES)[0];
        }
    }

    /** Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng {@code prefix}, null nếu không có khóa nào như vậy. */
    public static byte[] after(byte[] prefix) {
        int last = prefix.length - 1;
        while (last >= 0 && prefix[last] == (byte) 0xFF) {
            last--;
        }
        if (last < 0) {
            return null;
        }
        byte[] next = Arrays.copyOf(prefix, last + 1);
        next[last]++;
        return next;
    }

    ColumnFamilyHandle handle(Table table) {
        return tables.get(table);
    }

    void closed(KeyRangeScan keyRangeScan) {
        scans.remove(keyRangeScan);
    }

    @Override
    public void close() {
        scans.forEach(KeyRangeScan::close);
    }
}

package vn.graphplatform.store.session;

import java.util.Arrays;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ReadOptions;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.Slice;
import org.springframework.modulith.NamedInterface;
import vn.graphplatform.store.error.StoreClosedException;
import vn.graphplatform.store.error.StoreException;

/** Con trỏ chạy qua một khoảng khóa, từ nhỏ đến lớn. Gọi {@link #next()} trước khi đọc khóa đầu tiên. */
@NamedInterface("session")
public final class KeyRangeScan implements AutoCloseable {
    private final StoreReader owner;
    private final byte[] from;
    private final Slice end;
    private final ReadOptions options;
    private final RocksIterator cursor;
    private boolean started;
    private boolean closed;

    KeyRangeScan(StoreReader owner, ColumnFamilyHandle table, byte[] from, byte[] to) {
        this.owner = owner;
        this.from = from;
        this.options = new ReadOptions(owner.options());
        this.end = to == null ? null : new Slice(to);
        // RocksDB tự dừng ở điểm cuối nên không phải lội qua phần đã xóa nằm sau đó.
        if (end != null) {
            options.setIterateUpperBound(end);
        }
        this.cursor = owner.iterator(table, options);
    }

    /** Sang khóa kế tiếp. Trả về false khi đã hết hoặc đã đóng. */
    public boolean next() {
        if (closed) {
            return false;
        }
        if (started) {
            cursor.next();
        } else {
            cursor.seek(from);
            started = true;
        }
        if (cursor.isValid()) {
            return true;
        }
        check();
        close();
        return false;
    }

    /**
     * Giá trị của khóa này, null nếu không có. Dùng khi hỏi nhiều khóa theo thứ tự tăng dần: khóa sau thường nằm ngay
     * cạnh khóa trước, nên nhanh hơn {@link StoreReader#get}. Đã dùng hàm này thì không dùng {@link #next}.
     */
    public byte[] find(byte[] key) {
        if (closed) {
            throw new StoreClosedException();
        }
        if (started && cursor.isValid()) {
            cursor.next();
        }
        if (!started || !cursor.isValid() || !Arrays.equals(cursor.key(), key)) {
            cursor.seek(key);
        }
        started = true;
        if (cursor.isValid()) {
            return Arrays.equals(cursor.key(), key) ? cursor.value() : null;
        }
        check();
        return null;
    }

    /** Khóa cuối cùng của khoảng, null nếu khoảng này trống. Gọi xong thì không đọc tiếp bằng con trỏ này nữa. */
    byte[] last() {
        if (closed) {
            throw new StoreClosedException();
        }
        cursor.seekToLast();
        if (!cursor.isValid()) {
            check();
            return null;
        }
        byte[] key = cursor.key();
        return Arrays.compareUnsigned(key, from) < 0 ? null : key;
    }

    private void check() {
        try {
            cursor.status();
        } catch (RocksDBException e) {
            throw new StoreException("Đọc dữ liệu bị lỗi", e);
        }
    }

    public byte[] key() {
        return cursor.key();
    }

    public byte[] value() {
        return cursor.value();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        cursor.close();
        options.close();
        if (end != null) {
            end.close();
        }
        owner.closed(this);
    }
}

# Kho, giao dịch và ảnh chụp

Thuộc module [`store`](../store.md).

Trang này có 22 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`store/package-info.java`](#storepackage-infojava) | Khai báo package | Phần kỹ thuật: đọc và ghi RocksDB. |
| [`GraphStore.java`](#graphstorejava) | Lớp | Kho dữ liệu của một đồ thị, nằm trọn trong một thư mục. |
| [`GraphStores.java`](#graphstoresjava) | Bean | Mở, tạo và xóa kho dữ liệu. |
| [`KeyRangeScan.java`](#keyrangescanjava) | Lớp | Con trỏ chạy qua một khoảng khóa, từ nhỏ đến lớn. |
| [`Replica.java`](#replicajava) | Lớp | Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung. |
| [`SnapshotReader.java`](#snapshotreaderjava) | Lớp | Đọc kho qua một *ảnh chụp* của RocksDB: từ lúc mở tới lúc đóng luôn thấy đúng dữ liệu của một thời điểm, dù người khác đang ghi. |
| [`StoreEngine.java`](#storeenginejava) | Lớp | Cấu hình RocksDB dùng chung, để mọi đồ thị cùng nằm trong một giới hạn bộ nhớ. |
| [`StoreProperties.java`](#storepropertiesjava) | Nhóm cài đặt | Các cài đặt có tiền tố `graph.store`. |
| [`StoreReader.java`](#storereaderjava) | Lớp nền (abstract) | Đọc các bảng của một đồ thị. |
| [`StoreTransaction.java`](#storetransactionjava) | Lớp | Một giao dịch ghi. |
| [`Table.java`](#tablejava) | Enum | Các bảng của một đồ thị. |
| [`store/error/package-info.java`](#storeerrorpackage-infojava) | Khai báo package | Những gì có thể hỏng khi đọc ghi kho. |
| [`ConflictException.java`](#conflictexceptionjava) | Loại lỗi | Hai giao dịch cùng muốn sửa một chỗ. |
| [`MissingStoreException.java`](#missingstoreexceptionjava) | Loại lỗi | Nhật ký nói tới một kho mà máy này không có, nghĩa là máy này thiếu dữ liệu và phải chép lại từ máy khác. |
| [`NotLeadingException.java`](#notleadingexceptionjava) | Loại lỗi | Máy chủ này không còn là máy chính, nên không được ghi nữa. |
| [`StoreClosedException.java`](#storeclosedexceptionjava) | Loại lỗi | Kho đã đóng: đồ thị vừa bị xóa, vừa được thay kho mới, hoặc cả máy chủ đang tắt. |
| [`StoreException.java`](#storeexceptionjava) | Loại lỗi | Lỗi khi đọc hoặc ghi xuống đĩa. |
| [`store/config/package-info.java`](#storeconfigpackage-infojava) | Khai báo package | Đường dẫn, bộ nhớ đệm, đồng bộ ổ đĩa và giới hạn chờ khóa của RocksDB. |
| [`store/engine/package-info.java`](#storeenginepackage-infojava) | Khai báo package | Quản lý vòng đời kho. GraphStores mở và đóng, GraphStore giữ khóa cho từng thao tác, Replica theo nhật ký. |
| [`store/model/package-info.java`](#storemodelpackage-infojava) | Khai báo package | Tên bảng trong mỗi kho. Các tên này cũng được dùng trong dữ liệu đã lưu trên đĩa. |
| [`store/session/package-info.java`](#storesessionpackage-infojava) | Khai báo package | Phiên đọc và giao dịch ghi. Chỉ StoreReader, KeyRangeScan và StoreTransaction là giao diện cho miền khác. |
| [`StoreSessions.java`](#storesessionsjava) | Lớp | Mở ảnh chụp, quản lý giao dịch và phát lại thay đổi. |

## `store/package-info.java`

Mỗi đồ thị có một `GraphStore`. Đọc [bản đồ thư mục](../store.md) trước khi đi vào từng lớp.

- `engine` quản lý tài nguyên và khóa của kho.
- `session` đọc ảnh chụp, thử ghi và phát lại các thay đổi.
- `config` giữ cấu hình, `model` liệt kê bảng và `bytes` chuyển giá trị sang byte.
- `log` kết nối với nhật ký chung của cụm. `error` khai báo các ngoại lệ.

```java 18
@ApplicationModule(allowedDependencies = "shared::error")
package vn.graphplatform.store;
```

- **Dòng 18.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `shared::error`.

## `store/config/package-info.java`

Đường dẫn, bộ nhớ đệm, đồng bộ ổ đĩa và giới hạn chờ khóa của RocksDB.

```java 2
package vn.graphplatform.store.config;
```

## `store/engine/package-info.java`

Quản lý vòng đời kho. GraphStores mở và đóng, GraphStore giữ khóa cho từng thao tác, Replica theo nhật ký.

```java 2
@NamedInterface("engine")
package vn.graphplatform.store.engine;
```

## `store/model/package-info.java`

Tên bảng trong mỗi kho. Các tên này cũng được dùng trong dữ liệu đã lưu trên đĩa.

```java 2
@NamedInterface("model")
package vn.graphplatform.store.model;
```

## `store/session/package-info.java`

Phiên đọc và giao dịch ghi. Chỉ StoreReader, KeyRangeScan và StoreTransaction là giao diện cho miền khác.

```java 2
package vn.graphplatform.store.session;
```

## `StoreSessions.java`

*Lớp, 114 dòng, `store/session/StoreSessions.java`.*

[`GraphStore`](#graphstorejava) giữ khóa bảo vệ kho. Lớp này lo phần bên trong mỗi lần đọc, ghi và phát lại nhật ký. Các miền khác chỉ được dùng `StoreReader`, `StoreTransaction` và `KeyRangeScan` trong gói `session`.

### Khai báo

```java 21
public final class StoreSessions {
    private static final int ATTEMPTS = 10;

    private final StoreTransaction.Target target;
    /** Vị trí trong nhật ký khi mở kho và sau mỗi lần phát lại. */
    private volatile long followed;
```

- **Dòng 22.** Một lần ghi của ứng dụng được thử tối đa mười lần, kể cả lần đầu.
- **Dòng 24.** `Target` chứa kho, các bảng, bảng dấu và nhật ký mà mọi giao dịch ở đây cùng dùng.
- **Dòng 26.** `followed` ghi nhớ vị trí cuối đã áp dụng.

### `StoreSessions (tạo)`

```java 28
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
```

- **Dòng 36.** [`StoreTransaction.recover`](#storetransactionrecover) xử lý giao dịch còn dang dở trước khi mở kho cho người dùng.
- **Dòng 38.** Đọc dấu phát lại từ đĩa để giữ đúng vị trí sau khi khởi động lại.

### `StoreSessions.read`

```java 41
public <T> T read(Function<StoreReader, T> work) {
    try (SnapshotReader reader = new SnapshotReader(target.db(), target.tables())) {
        return work.apply(reader);
    }
}
```

- **Dòng 42.** Mỗi lượt đọc mở một [ảnh chụp](#snapshotreaderjava). Khối `try` tự trả tài nguyên dù hàm `work` thành công hay ném ngoại lệ.

### `StoreSessions.write`

```java 47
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
```

- **Dòng 49.** Mỗi lần thử bắt đầu bằng một [giao dịch mới](#storetransactionjava).
- **Dòng 51.** Chỉ trả kết quả sau khi [chốt thành công](#storetransactioncommit).
- **Dòng 53.** Chỉ thử lại khi gặp xung đột. Hàm `work` có thể chạy nhiều lần, nên tránh tác động ra bên ngoài kho.
- **Dòng 57.** Chờ một khoảng ngẫu nhiên rồi thử lại.

### `StoreSessions.follow`

```java 63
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
```

- **Dòng 64.** Bỏ qua vị trí đã phát lại.
- **Dòng 70.** Gói cuối và dấu vị trí được ghi cùng nhau để có thể tiếp tục sau khi khởi động lại.
- **Dòng 78.** Chỉ cập nhật vị trí trong bộ nhớ sau khi ghi các gói thành công.

### `StoreSessions.write (2)`

```java 82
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
```

- **Dòng 85.** Ghi nguyên gói thay đổi nhận từ máy chính.
- **Dòng 88.** Nếu lỗi không phải xung đột, trả lỗi cho bên gọi ngay.
- **Dòng 91.** Khi phát lại, chỉ chặn trên thời gian chờ mỗi lượt. Vẫn chờ nếu giao dịch cũ chưa nhả khóa.

### `StoreSessions.forgetFollowed`

```java 96
public void forgetFollowed() {
    try {
        target.db().delete(target.marks(), StoreTransaction.FOLLOWED);
    } catch (RocksDBException e) {
        throw new StoreException("Không đặt lại được chỗ đã làm theo", e);
    }
    followed = 0;
}
```

- **Dòng 98.** Xóa dấu trên đĩa trước khi đặt lại vị trí trong bộ nhớ.

### `StoreSessions.pause`

```java 105
private static void pause(int attempt) {
    try {
        // Chờ một lúc ngẫu nhiên để hai giao dịch vừa đụng nhau không đụng lại đúng lúc đó.
        Thread.sleep(ThreadLocalRandom.current().nextInt(5 * attempt) + 1);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new StoreException("Bị dừng khi đang chờ ghi lại", e);
    }
}
```

- **Dòng 108.** Chờ ngẫu nhiên để các giao dịch ít có khả năng đụng nhau lần nữa.
- **Dòng 110.** Khôi phục cờ ngắt của luồng rồi báo dừng thao tác ghi.

## `GraphStore.java`

*Lớp, 259 dòng, `store/engine/GraphStore.java`.*

Kho dữ liệu của một đồ thị, nằm trọn trong một thư mục.

Lớp mà phần còn lại của dự án cầm trong tay. Có hai cửa: [`GraphStore.read`](#graphstoreread) và [`GraphStore.write`](#graphstorewrite).

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `Lock` (khóa, mỗi lúc một luồng vào), `ReentrantReadWriteLock` (khóa đọc ghi, vào lại được).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Function` (một vào, một ra), `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Kho khóa và giá trị (RocksDB): `Checkpoint` (chụp lại cả kho gần như ngay lập tức), `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `CompactRangeOptions` (cách dồn dữ liệu), `BottommostLevelCompaction` (có dồn cả tầng dưới cùng không), `FlushOptions` (cách đẩy bộ nhớ xuống đĩa), `LogFile` (file ghi trước của RocksDB), `RocksDBException` (lỗi từ kho), `TransactionDB` (kho có hỗ trợ giao dịch và khóa từng dòng), `WriteBatch` (gói nhiều lần ghi thành một), `WriteOptions` (cách ghi: có chờ xuống đĩa không).

**Dùng của dự án:** [`ConflictException`](#conflictexceptionjava), [`StoreClosedException`](#storeclosedexceptionjava), [`StoreException`](#storeexceptionjava).

### Khai báo

```java 31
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
```

- **Dòng 33.** Một gói sao chép nhắm tới 4 MiB. Dòng vừa thêm có thể làm gói cuối lớn hơn mức này.
- **Dòng 37.** `marks` giữ dấu phục hồi trong bảng mặc định. `GraphStore.close` đóng nó cùng các bảng dữ liệu.
- **Dòng 38.** [`StoreSessions`](#storesessionsjava) giữ trạng thái phiên và vị trí phát lại của kho này.
- **Dòng 40.** Khóa đọc bảo vệ người đang dùng kho. Khóa ghi chờ tất cả họ rời kho trước khi đóng.
- **Dòng 42.** Khóa riêng cho việc đổi schema. Nhiều giao dịch vẫn có thể ghi đồng thời.

### `GraphStore (tạo)`

*Ai gọi: [`StoreEngine.open`](#storeengineopen-2).*

```java 46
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
```

- **Dòng 57.** Tạo [bộ quản lý phiên](#storesessionsjava) trước khi trả kho về cho bên gọi. Lỗi phục hồi được chuyển về `StoreEngine` để thu hồi tài nguyên.

### `GraphStore.read`

Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm.

*Ai gọi: [`OutboxService.first`](../graphdata/bao-tri.md#outboxservicefirst), [`OutboxService.waiting`](../graphdata/bao-tri.md#outboxservicewaiting), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`GraphSessions.reading`](../graphdata/phien.md#graphsessionsreading), [`GraphStore.fillFrom`](#graphstorefillfrom). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 61
public <T> T read(Function<StoreReader, T> work) {
    return using(() -> sessions.read(work));
}
```

- **Dòng 62.** [`using`](#graphstoreusing) giữ kho mở đến khi [phiên đọc](#storesessionsread) đóng ảnh chụp, kể cả lúc hàm của người gọi báo lỗi.

### `GraphStore.write`

Ghi trong một giao dịch: được hết hoặc không được gì. Khi đụng giao dịch khác thì `work` được chạy lại từ đầu, nên nó không được sửa gì bên ngoài kho.

*Ai gọi: [`OutboxService.startOver`](../graphdata/bao-tri.md#outboxservicestartover), [`OutboxService.delete`](../graphdata/bao-tri.md#outboxservicedelete), [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 69
public <T> T write(Function<StoreTransaction, T> work) {
    return using(() -> holding(writers.readLock(), () -> sessions.write(work)));
}
```

- **Dòng 70.** Giữ kho mở và giữ nguyên phiên bản schema trong suốt mọi lần [thử ghi](#storesessionswrite).

### `GraphStore.schemaVersion`

Phiên bản schema mà mọi lần ghi đang chạy đều theo.

*Ai gọi: [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting).*

```java 74
public long schemaVersion() {
    return schemaVersion;
}
```

### `GraphStore.useSchema`

Chờ mọi giao dịch đang ghi chạy xong rồi mới chuyển sang phiên bản schema mới. Nhờ vậy không bao giờ có hai bên cùng ghi mà theo hai schema khác nhau.

Ví dụ vì sao cần: Bình đang ghi đỉnh theo schema cũ chưa có chỉ mục tuổi. An vừa thêm chỉ mục tuổi và việc dựng bắt đầu đọc dữ liệu. Nếu không đợi Bình xong, đỉnh của Bình lọt vào kho sau lúc quét và không bao giờ có trong chỉ mục.

*Ai gọi: [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting), [`CurrentStore.useLatestSchema`](../graphdata/ma-hoa.md#currentstoreuselatestschema).*

```java 82
public void useSchema(long version) {
    holding(writers.writeLock(), () -> schemaVersion = Math.max(schemaVersion, version));
}
```

- **Dòng 83.** `max` của `Math`: lấy số lớn hơn.

### `GraphStore.copyTo`

Chép kho sang thư mục khác trong lúc vẫn đọc ghi bình thường. Cùng ổ đĩa thì gần như tức thì.

*Ai gọi: [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture), [`GraphStores.copy`](#graphstorescopy), [`Replica.copy`](#replicacopy), [`Replica.copyTo`](#replicacopyto). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 87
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
```

- **Dòng 90.** `checkpoint.createCheckpoint(folder.toString());`: File SST không bao giờ bị sửa sau khi viết, nên bản chép chỉ là tạo *hard link* tới cùng file. Kho to mấy cũng chép xong gần như ngay, và lúc đầu chưa tốn thêm chỗ.

### `GraphStore.follow`

Ghi lại đúng những gói mà máy chính đã ghi. Đã làm theo rồi thì bỏ qua.

Dùng ở máy phụ trong cụm: máy chính ghi gì thì ghi lại y vậy.

*Ai gọi: [`Replica.apply`](#replicaapply).*

```java 99
void follow(List<byte[]> batches, long index) {
    using(() -> {
        sessions.follow(batches, index);
        return null;
    });
}
```

- **Dòng 101.** Bên trong khóa bảo vệ kho, [phiên phát lại](#storesessionsfollow) kiểm tra vị trí đã ghi trước khi áp dụng từng gói.

### `GraphStore.forgetFollowed`

*Ai gọi: [`Replica.restart`](#replicarestart).*

```java 106
void forgetFollowed() {
    using(() -> {
        sessions.forgetFollowed();
        return null;
    });
}
```

- **Dòng 108.** [`StoreSessions.forgetFollowed`](#storesessionsforgetfollowed) xóa dấu đã phát lại để bắt đầu lại từ bản sao.

### `GraphStore.sync`

*Ai gọi: [`Replica.sync`](#replicasync).*

```java 113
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
```

- **Dòng 115.** `if (closed) {`: [`GraphStore.close`](#graphstoreclose) đã ép xuống đĩa trước khi đóng rồi.
- **Dòng 119.** `db.syncWal();`: Ép nhật ký của RocksDB xuống đĩa. Sau dòng này mất điện cũng không mất.

### `GraphStore.flush`

*Ai gọi: [`Replica.flush`](#replicaflush).*

```java 127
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
```

- **Dòng 130.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `GraphStore.fillFrom`

Gửi mọi dòng của kho kia tới `sink`, thành từng gói mà ghi vào kho này là đúng bảng.

*Ai gọi: [`GraphStores.send`](#graphstoressend).*

```java 139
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
```

- **Dòng 140.** [`GraphStore.read`](#graphstoreread): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm.
- **Dòng 142.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 143.** [`StoreReader.scan`](#storereaderscan): Mọi khóa từ `from` đến ngay trước `to`. `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 144.** [`KeyRangeScan.next`](#keyrangescannext): Sang khóa kế tiếp.
- **Dòng 146.** `if (batch.getDataSize() >= PACKET)`: Gửi từng gói 4 MB, không gom cả kho vào bộ nhớ.

### `GraphStore.send`

*Ai gọi: [`GraphStore.fillFrom`](#graphstorefillfrom).*

```java 160
private static void send(WriteBatch batch, Consumer<byte[]> sink) throws RocksDBException {
    if (batch.count() == 0) {
        return;
    }
    sink.accept(batch.data());
    batch.clear();
}
```

### `GraphStore.estimate`

Số khóa ước lượng, lấy ngay không phải đếm.

*Ai gọi: [`GraphStatistics.describe`](../graphdata/dich-vu.md#graphstatisticsdescribe), [`DataSweep.eachOf`](../graphdata/bao-tri.md#datasweepeachof), [`GraphSizes.of`](../operations/theo-doi.md#graphsizesof). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 169
public long estimate(Table table) {
    return property(table, "rocksdb.estimate-num-keys");
}
```

### `GraphStore.version`

Tăng sau mỗi lần ghi. Hai lần hỏi ra cùng một số thì giữa hai lần đó không có gì đổi.

Dùng để biết "từ lần đếm trước tới giờ có gì đổi không" mà không phải đếm lại.

*Ai gọi: [`GraphStatistics.count`](../graphdata/dich-vu.md#graphstatisticscount), [`GraphStatistics.describe`](../graphdata/dich-vu.md#graphstatisticsdescribe).*

```java 174
public long version() {
    return using(() -> db.getLatestSequenceNumber());
}
```

### `GraphStore.bytes`

Dung lượng trên đĩa, gồm cả nhật ký vì phần vừa ghi mới chỉ nằm ở đó.

*Ai gọi: [`GraphStatistics.storage`](../graphdata/dich-vu.md#graphstatisticsstorage), [`BackupTasks.compact`](../operations/sao-luu.md#backuptaskscompact), [`GraphSizes.of`](../operations/theo-doi.md#graphsizesof). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 179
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
```

- **Dòng 187.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 188.** `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 189.** `sum` của `LongStream`: cộng tất cả.

### `GraphStore.compact`

Dọn phần đã xóa và xếp lại file để đọc nhanh hơn.

*Ai gọi: [`BackupTasks.compact`](../operations/sao-luu.md#backuptaskscompact). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 197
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
```

- **Dòng 201.** Viết lại cả tầng cuối. Bình thường RocksDB bỏ qua tầng này, nên phần đã xóa còn nằm lại đó.
- **Dòng 203.** `db.flush(flush, table);`: Đẩy phần trong bộ nhớ xuống file trước, để nó cũng được dọn.
- **Dòng 204.** `db.compactRange(table, null, null, all);`: Hai chữ `null` là "từ đầu" và "tới cuối".

### `GraphStore.close`

*Ai gọi: [`GraphStores.send`](#graphstoressend), [`GraphStores.delete`](#graphstoresdelete), [`GraphStores.closeAll`](#graphstorescloseall), [`Replica.delete`](#replicadelete).*

```java 213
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
```

- **Dòng 214.** Khóa ghi đợi mọi lần đọc và ghi đang dùng kho kết thúc.
- **Dòng 215.** Đóng nhiều lần vẫn an toàn.
- **Dòng 220.** Đồng bộ nhật ký xuống đĩa trước khi đóng.
- **Dòng 223.** Khối `finally` đóng cả bảng dữ liệu, bảng dấu và kho ngay cả khi đồng bộ thất bại.

### `GraphStore.property`

*Ai gọi: [`GraphStore.estimate`](#graphstoreestimate), [`GraphStore.bytes`](#graphstorebytes).*

```java 232
private long property(Table table, String name) {
    return using(() -> {
        try {
            return db.getLongProperty(tables.get(table), name);
        } catch (RocksDBException e) {
            throw new StoreException("Không đọc được số liệu của kho", e);
        }
    });
}
```

### `GraphStore.using`

*Ai gọi: [`GraphStore.read`](#graphstoreread), [`GraphStore.write`](#graphstorewrite), [`GraphStore.copyTo`](#graphstorecopyto), [`GraphStore.follow`](#graphstorefollow), [`GraphStore.forgetFollowed`](#graphstoreforgetfollowed), [`GraphStore.flush`](#graphstoreflush) và 4 chỗ khác.*

```java 242
private <T> T using(Supplier<T> work) {
    return holding(use.readLock(), () -> {
        if (closed) {
            throw new StoreClosedException();
        }
        return work.get();
    });
}
```

- **Dòng 244.** `if (closed) {`: Kiểm **sau khi** đã giữ khóa. Kiểm trước rồi mới khóa thì kho có thể bị đóng ở giữa hai bước.

### `GraphStore.holding`

Khung khóa dùng chung: khóa, làm, và mở khóa trong `finally` để lỗi cũng mở.

*Ai gọi: [`GraphStore.write`](#graphstorewrite), [`GraphStore.useSchema`](#graphstoreuseschema), [`GraphStore.sync`](#graphstoresync), [`GraphStore.close`](#graphstoreclose), [`GraphStore.using`](#graphstoreusing).*

```java 251
private static <T> T holding(Lock lock, Supplier<T> work) {
    lock.lock();
    try {
        return work.get();
    } finally {
        lock.unlock();
    }
}
```

## `GraphStores.java`

*Bean, 222 dòng, `store/engine/GraphStores.java`.*

Mở, tạo và xóa kho dữ liệu. Mỗi kho mang một tên ngẫu nhiên; đồ thị nào dùng kho nào thì ghi ở bảng graph.

Một đối tượng duy nhất cho cả chương trình. Nó là **sổ các kho đang mở**: hỏi tên, trả về kho, chưa mở thì mở.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- File và thư mục: `FileStore` (ổ đĩa đang chứa file), `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn), `ReadWriteLock` (nhiều người đọc cùng lúc, người ghi phải một mình), `ReentrantReadWriteLock` (khóa đọc ghi, vào lại được).
- Hàm truyền như giá trị: `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Lõi Spring: `FileSystemUtils` (chép, xóa cả thư mục).

**Dùng của dự án:** [`StoreClosedException`](#storeclosedexceptionjava), [`StoreException`](#storeexceptionjava), [`Change`](byte-va-nhat-ky.md#changejava), [`ChangeLog`](byte-va-nhat-ky.md#changelogjava).

### Khai báo

```java 26
@Component
@EnableConfigurationProperties(StoreProperties.class)
public class GraphStores implements AutoCloseable {
    /** Đầu tên của những thư mục chỉ dùng tạm, còn sót lại sau khi máy chủ dừng đột ngột thì xóa được ngay. */
    static final String TEMPORARY = "tmp-";

    private final Path directory;
    private final StoreEngine engine;
    private final Map<String, GraphStore> stores = new ConcurrentHashMap<>();
    /**
     * Mở kho thì giữ khóa đọc, báo tắt thì giữ khóa ghi. RocksDB không tự kiểm tra: mở một kho sau khi {@link #engine}
     * đã đóng là đụng vào bộ nhớ đã trả lại, và cả tiến trình Java sập theo chứ không chỉ báo lỗi.
     */
    private final ReadWriteLock opening = new ReentrantReadWriteLock();

    private boolean stopping;
    /** Nhật ký chung của các máy chủ; null là chỉ có một máy, ghi thẳng xuống đây. */
    private ChangeLog log;
```

- **Dòng 26.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 27.** [`@EnableConfigurationProperties`](../annotation.md#enableconfigurationproperties) Đăng ký `value = StoreProperties` làm bean, để chỗ khác xin được.
- **Dòng 28.** `implements`: `AutoCloseable`.
- **Dòng 32.** `directory`: đường dẫn tới một file.
- **Dòng 33.** `engine`: [`StoreEngine`](#storeenginejava). Cấu hình RocksDB dùng chung, để mọi đồ thị cùng nằm trong một giới hạn bộ nhớ.
- **Dòng 34.** `stores`: bảng tra từ khóa ra giá trị.
- **Dòng 39.** `private final ReadWriteLock opening`: Khóa hai chế độ: nhiều người cùng giữ khóa đọc được, còn khóa ghi thì chỉ một người và phải đợi mọi người đọc xong. Ở đây "đọc" là mở kho, "ghi" là tắt máy.
- **Dòng 43.** `private ChangeLog log;`: Null là chạy một máy. Gần như mỗi hàm bên dưới đều hỏi `log != null` để chọn đường: ghi thẳng, hay gửi qua nhật ký chung.

### `GraphStores (tạo)`

*Kiểm thử gọi thẳng: `Trio`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 45
public GraphStores(StoreProperties settings) {
    this.directory = settings.directory().toAbsolutePath().normalize();
    this.engine = new StoreEngine(settings);
    deleteTemporary();
}
```

- **Dòng 46.** `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `GraphStores.join`

Từ giờ mọi thay đổi đi qua nhật ký chung. Phải gọi trước khi có ai mở kho.

*Ai gọi: [`RaftNode`](../cluster/raft.md#raftnode-tạo). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 52
public Replica join(ChangeLog log) {
    if (!stores.isEmpty()) {
        throw new IllegalStateException("Đã có kho được mở trước khi vào cụm");
    }
    this.log = log;
    return new Replica(this);
}
```

### `GraphStores.deleteTemporary`

*Ai gọi: [`GraphStores`](#graphstores-tạo).*

```java 60
private void deleteTemporary() {
    if (!Files.isDirectory(directory)) {
        return;
    }
    try (Stream<Path> folders = Files.list(directory)) {
        for (Path folder : folders.filter(
                        path -> path.getFileName().toString().startsWith(TEMPORARY))
                .toList()) {
            FileSystemUtils.deleteRecursively(folder);
        }
    } catch (IOException e) {
        throw new StoreException("Không dọn được thư mục " + directory, e);
    }
}
```

- **Dòng 64.** `list` của `Files`: liệt kê thư mục. Phải đóng lại sau khi dùng.
- **Dòng 65.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 67.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 68.** `deleteRecursively` của `FileSystemUtils`: xóa cả thư mục và mọi thứ bên trong.

### `GraphStores.temporary`

Tên một thư mục tạm chưa có, cùng ổ đĩa với các kho nên chép và đổi chỗ gần như tức thì.

Vì sao thư mục tạm phải nằm **cùng ổ đĩa** với kho? Vì đổi tên thư mục trong cùng ổ là việc tức thì và nguyên vẹn, còn chuyển sang ổ khác là chép từng byte.

*Ai gọi: [`RaftNode.send`](../cluster/raft.md#raftnodesend), [`BackupService.create`](../operations/sao-luu.md#backupservicecreate), [`BackupService.restore`](../operations/sao-luu.md#backupservicerestore). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 76
public Path temporary() {
    try {
        Files.createDirectories(directory);
    } catch (IOException e) {
        throw new StoreException("Không tạo được thư mục " + directory, e);
    }
    return folder(TEMPORARY + newName());
}
```

- **Dòng 78.** `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi.

### `GraphStores.adopt`

Lấy dữ liệu đã chuẩn bị sẵn trong một thư mục tạm làm kho mới.

*Ai gọi: [`GraphService.replace`](../catalog/dich-vu.md#graphservicereplace). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 86
public GraphStore adopt(Path prepared, String name) {
    if (log != null) {
        return send(prepared, name);
    }
    try {
        Files.move(prepared, folder(name));
    } catch (IOException e) {
        throw new StoreException("Không chuyển được " + prepared + " thành kho mới", e);
    }
    return open(name);
}
```

- **Dòng 88.** [`GraphStores.send`](#graphstoressend): Các máy khác không có thư mục này, nên phải gửi từng phần qua nhật ký.
- **Dòng 91.** `Files.move(prepared, folder(name));`: Đổi tên thư mục. Trước dòng này chưa ai thấy kho mới, sau dòng này kho đã đủ, không có lúc nào dở dang. `move` của `Files`: đổi tên hoặc chuyển chỗ file.

### `GraphStores.send`

Các máy khác không có thư mục này, nên phải gửi từng phần qua nhật ký. Kho chưa thuộc đồ thị nào nên chưa ai thấy nó dở dang.

*Ai gọi: [`GraphStores.adopt`](#graphstoresadopt).*

```java 102
private GraphStore send(Path prepared, String name) {
    GraphStore store = create(name);
    GraphStore source = opening(() -> engine.open(prepared, name, null));
    try {
        store.fillFrom(source, batch -> log.append(new Change.Write(name, List.of(batch)), null));
    } finally {
        source.close();
    }
    try {
        FileSystemUtils.deleteRecursively(prepared);
    } catch (IOException e) {
        throw new StoreException("Không xóa được thư mục " + prepared, e);
    }
    return store;
}
```

- **Dòng 106.** [`GraphStore.fillFrom`](#graphstorefillfrom): Gửi mọi dòng của kho kia tới `sink`, thành từng gói mà ghi vào kho này là đúng bảng. [`ChangeLog.append`](byte-va-nhat-ky.md#changelogjava): Trả về khi đa số máy chủ đã giữ thay đổi này và máy này đã làm theo xong. `of` của `List`: danh sách ghi sẵn, không sửa được.

### `GraphStores.newName`

*Ai gọi: [`GraphService.newStore`](../catalog/dich-vu.md#graphservicenewstore), [`GraphStores.temporary`](#graphstorestemporary).*

```java 118
public static String newName() {
    return UUID.randomUUID().toString();
}
```

- **Dòng 119.** `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.

### `GraphStores.open`

*Ai gọi: [`GraphService.store`](../catalog/dich-vu.md#graphservicestore), [`GraphStores.adopt`](#graphstoresadopt), [`GraphStores.create`](#graphstorescreate), [`GraphStores.copy`](#graphstorescopy), [`Replica.existing`](#replicaexisting), [`Replica.restart`](#replicarestart) và 1 chỗ khác. Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 122
public GraphStore open(String name) {
    GraphStore opened = stores.get(name);
    return opened != null
            ? opened
            : opening(() -> stores.computeIfAbsent(name, n -> engine.open(folder(n), n, log)));
}
```

- **Dòng 123.** `GraphStore opened = stores.get(name);`: Hỏi nhanh trước, không khóa. Hầu hết lời gọi dừng ở đây.
- **Dòng 126.** Hai người cùng mở một kho thì chỉ một người mở thật, người kia đợi rồi nhận cùng đối tượng. RocksDB không cho mở một thư mục hai lần. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `GraphStores.create`

*Ai gọi: [`GraphService.create`](../catalog/dich-vu.md#graphservicecreate), [`GraphService.copy`](../catalog/dich-vu.md#graphservicecopy), [`GraphService.clear`](../catalog/dich-vu.md#graphserviceclear), [`GraphStores.send`](#graphstoressend). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 129
public GraphStore create(String name) {
    if (log == null) {
        return createHere(name);
    }
    log.append(new Change.Create(name), null);
    return open(name);
}
```

### `GraphStores.createHere`

*Ai gọi: [`GraphStores.create`](#graphstorescreate), [`Replica.create`](#replicacreate). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 137
GraphStore createHere(String name) {
    return opening(() -> stores.computeIfAbsent(name, n -> engine.create(folder(n), n, log)));
}
```

### `GraphStores.opening`

*Ai gọi: [`GraphStores.send`](#graphstoressend), [`GraphStores.open`](#graphstoresopen), [`GraphStores.createHere`](#graphstorescreatehere).*

```java 141
private GraphStore opening(Supplier<GraphStore> work) {
    opening.readLock().lock();
    try {
        if (stopping) {
            throw StoreClosedException.stopping();
        }
        return work.get();
    } finally {
        opening.readLock().unlock();
    }
}
```

- **Dòng 142.** `opening.readLock().lock();`: Nhiều kho cùng mở được một lúc, nên dùng nửa "đọc" của khóa. Lúc tắt máy chủ lấy nửa "ghi": chờ mọi lần mở dở xong, rồi không cho mở thêm.
- **Dòng 144.** `if (stopping) {`: Đang tắt máy.

### `GraphStores.copy`

*Ai gọi: [`GraphService.copy`](../catalog/dich-vu.md#graphservicecopy). Kiểm thử gọi thẳng: `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 153
public void copy(String from, String to) {
    if (log != null) {
        log.append(new Change.Copy(from, to), null);
        return;
    }
    try {
        Files.createDirectories(directory);
    } catch (IOException e) {
        throw new StoreException("Không tạo được thư mục " + directory, e);
    }
    open(from).copyTo(folder(to));
}
```

- **Dòng 163.** [`GraphStore.copyTo`](#graphstorecopyto): Chép kho sang thư mục khác trong lúc vẫn đọc ghi bình thường.

### `GraphStores.delete`

Chờ những ai đang dùng kho xong việc, rồi đóng và xóa hẳn. Trong cụm thì không chờ, thư mục được dọn sau.

*Ai gọi: [`GraphService.newStore`](../catalog/dich-vu.md#graphservicenewstore), [`StoreCleaner.clean`](../catalog/dich-vu.md#storecleanerclean). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`.*

```java 167
public void delete(String name) {
    if (log != null) {
        log.append(new Change.Delete(name), null);
        return;
    }
    GraphStore store = stores.remove(name);
    if (store != null) {
        store.close();
    }
    try {
        FileSystemUtils.deleteRecursively(folder(name));
    } catch (IOException e) {
        throw new StoreException("Không xóa được thư mục " + folder(name), e);
    }
}
```

- **Dòng 173.** `if (store != null) {`: `close` đợi mọi người đang đọc xong. Xóa thư mục khi còn người đọc thì trên Windows báo lỗi, trên Linux thì đọc ra rác.

### `GraphStores.Disk`

Ổ đĩa chứa các kho còn trống bao nhiêu, và tất cả là bao nhiêu.

```java 184
public record Disk(long free, long total) {}
```

- **Dòng 184.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `GraphStores.disk`

*Ai gọi: [`MonitorService.overview`](../operations/theo-doi.md#monitorserviceoverview).*

```java 186
public Disk disk() {
    try {
        Files.createDirectories(directory);
        FileStore drive = Files.getFileStore(directory);
        return new Disk(drive.getUsableSpace(), drive.getTotalSpace());
    } catch (IOException e) {
        throw new StoreException("Không đọc được số liệu của ổ đĩa chứa " + directory, e);
    }
}
```

- **Dòng 188.** `Files.createDirectories(directory);`: Lần chạy đầu thư mục chưa có. Hỏi ổ đĩa của một thư mục không tồn tại là lỗi.
- **Dòng 190.** `drive.getUsableSpace()`: Phần chương trình này được dùng, có thể ít hơn phần trống.

### `GraphStores.folder`

*Ai gọi: [`RaftNode`](../cluster/raft.md#raftnode-tạo), [`GraphStores.temporary`](#graphstorestemporary), [`GraphStores.adopt`](#graphstoresadopt), [`GraphStores.open`](#graphstoresopen), [`GraphStores.createHere`](#graphstorescreatehere), [`GraphStores.copy`](#graphstorescopy) và 10 chỗ khác. Kiểm thử gọi thẳng: `GraphServiceTest`, `RaftNodeTest`, `BackupTest`, `GraphStoreTest` và 1 lớp khác.*

```java 196
public Path folder(String name) {
    return directory.resolve(name);
}
```

- **Dòng 197.** `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này.

### `GraphStores.forget`

*Ai gọi: [`Replica.delete`](#replicadelete).*

```java 200
GraphStore forget(String name) {
    return stores.remove(name);
}
```

### `GraphStores.opened`

*Ai gọi: [`Replica.sync`](#replicasync), [`Replica.flush`](#replicaflush).*

```java 204
Collection<GraphStore> opened() {
    return List.copyOf(stores.values());
}
```

### `GraphStores.closeAll`

*Ai gọi: [`GraphStores.close`](#graphstoresclose), [`Replica.replaceAll`](#replicareplaceall). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 208
void closeAll() {
    stores.values().forEach(GraphStore::close);
    stores.clear();
}
```

### `GraphStores.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`. Kiểm thử gọi thẳng: `Trio`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 213
@Override
public void close() {
    // Chờ những kho đang mở dở mở xong, để không sót kho nào chưa đóng.
    opening.writeLock().lock();
    stopping = true;
    opening.writeLock().unlock();
    closeAll();
    engine.close();
}
```

- **Dòng 213.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 217.** `stopping = true;`: Từ đây ai xin mở kho sẽ nhận câu "máy chủ đang tắt".
- **Dòng 220.** `engine.close();`: Phải là dòng cuối. Mọi kho dùng chung bộ nhớ của `engine`, đóng nó trước là sập cả tiến trình.

## `KeyRangeScan.java`

*Lớp, 120 dòng, `store/session/KeyRangeScan.java`.*

```java 14
@NamedInterface("session")
```

- **Dòng 14.** Nhóm `store::session` chỉ công khai `StoreReader`, `StoreTransaction` và `KeyRangeScan` cho các miền khác.

Con trỏ chạy qua một khoảng khóa, từ nhỏ đến lớn. Gọi `next()` trước khi đọc khóa đầu tiên.

Con trỏ đọc lần lượt. Cách dùng luôn là:

```java
try (KeyRangeScan scan = reader.prefix(Table.OUT, khoaCuaAn)) {
    while (scan.next()) dùng(scan.key(), scan.value());
}
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).
- Kho khóa và giá trị (RocksDB): `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `ReadOptions` (cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không), `RocksDBException` (lỗi từ kho), `RocksIterator` (đi qua các khóa theo thứ tự), `Slice` (một đoạn byte, dùng làm mốc dừng).

**Dùng của dự án:** [`StoreClosedException`](#storeclosedexceptionjava), [`StoreException`](#storeexceptionjava).

### Khai báo

```java 15
public final class KeyRangeScan implements AutoCloseable {
    private final StoreReader owner;
    private final byte[] from;
    private final Slice end;
    private final ReadOptions options;
    private final RocksIterator cursor;
    private boolean started;
    private boolean closed;
```

- **Dòng 15.** `implements`: `AutoCloseable`.
- **Dòng 16.** `owner`: [`StoreReader`](#storereaderjava). Đọc các bảng của một đồ thị.
- **Dòng 18.** `end`: một đoạn byte, dùng làm mốc dừng.
- **Dòng 19.** `options`: cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không.
- **Dòng 20.** `cursor`: đi qua các khóa theo thứ tự.

### `KeyRangeScan (tạo)`

*Ai gọi: [`StoreReader.scan`](#storereaderscan).*

```java 24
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
```

- **Dòng 28.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 30.** `if (end != null) {`: Nói trước điểm dừng cho RocksDB. Không nói thì sau khi xóa nhiều, con trỏ phải lội qua hàng triệu dấu xóa nằm sau điểm dừng rồi mới biết là hết.

### `KeyRangeScan.next`

Sang khóa kế tiếp. Trả về false khi đã hết hoặc đã đóng.

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`OutboxService.first`](../graphdata/bao-tri.md#outboxservicefirst), [`OutboxService.waiting`](../graphdata/bao-tri.md#outboxservicewaiting), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`LabelReader.count`](../graphdata/doc.md#labelreadercount), [`RowScanner.scan`](../graphdata/ma-hoa.md#rowscannerscan) và 3 chỗ khác. Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 37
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
```

- **Dòng 44.** `cursor.seek(from);`: Lần đầu thì nhảy tới điểm bắt đầu, những lần sau chỉ bước một bước.
- **Dòng 47.** `isValid` của `AbstractRocksIterator`: con trỏ còn đứng ở một khóa không.
- **Dòng 50.** `check();`: `isValid()` trả về false cho cả hai trường hợp: hết dữ liệu và đọc lỗi. Phải hỏi lại `status()`, nếu không lỗi đĩa sẽ bị hiểu là "hết rồi" và người dùng nhận kết quả thiếu mà không biết.

### `KeyRangeScan.find`

Giá trị của khóa này, null nếu không có. Dùng khi hỏi nhiều khóa theo thứ tự tăng dần: khóa sau thường nằm ngay cạnh khóa trước, nên nhanh hơn `StoreReader.get`. Đã dùng hàm này thì không dùng `next`.

*Ai gọi: [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 59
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
```

- **Dòng 63.** `if (started && cursor.isValid()) {`: Thử bước một bước trước, vì khóa cần tìm thường nằm ngay cạnh. Không đúng mới nhảy.
- **Dòng 66.** `equals` của `Arrays`: so hai mảng theo từng phần tử. `key` của `RocksIterator`: khóa tại chỗ con trỏ đang đứng.

### `KeyRangeScan.last`

Khóa cuối cùng của khoảng, null nếu khoảng này trống. Gọi xong thì không đọc tiếp bằng con trỏ này nữa.

*Ai gọi: [`StoreReader.split`](#storereadersplit).*

```java 78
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
```

- **Dòng 88.** `compareUnsigned` của `Arrays`: so hai mảng byte theo thứ tự từ điển, coi byte là số không âm.

### `KeyRangeScan.check`

*Ai gọi: [`KeyRangeScan.next`](#keyrangescannext), [`KeyRangeScan.find`](#keyrangescanfind), [`KeyRangeScan.last`](#keyrangescanlast).*

```java 91
private void check() {
    try {
        cursor.status();
    } catch (RocksDBException e) {
        throw new StoreException("Đọc dữ liệu bị lỗi", e);
    }
}
```

### `KeyRangeScan.key`

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`OutboxService.first`](../graphdata/bao-tri.md#outboxservicefirst), [`OutboxService.waiting`](../graphdata/bao-tri.md#outboxservicewaiting), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`RowScanner.scan`](../graphdata/ma-hoa.md#rowscannerscan), [`GraphStore.fillFrom`](#graphstorefillfrom) và 1 chỗ khác. Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 99
public byte[] key() {
    return cursor.key();
}
```

### `KeyRangeScan.value`

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`OutboxService.first`](../graphdata/bao-tri.md#outboxservicefirst), [`RowScanner.scan`](../graphdata/ma-hoa.md#rowscannerscan), [`GraphStore.fillFrom`](#graphstorefillfrom). Kiểm thử gọi thẳng: `RaftNodeTest`, `ReplicaTest`.*

```java 103
public byte[] value() {
    return cursor.value();
}
```

### `KeyRangeScan.close`

*Ai gọi: [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder), [`RowScanner.scan`](../graphdata/ma-hoa.md#rowscannerscan), [`KeyRangeScan.next`](#keyrangescannext), [`StoreReader.close`](#storereaderclose).*

```java 107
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
```

- **Dòng 107.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `Replica.java`

*Lớp, 236 dòng, `store/engine/Replica.java`.*

Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung. Làm lại một thay đổi đã làm rồi thì không sao: mỗi kho nhớ mình đã theo tới đâu. Nhờ vậy máy tắt đột ngột chỉ cần đọc lại nhật ký từ một chỗ chắc chắn đã xuống ổ đĩa.

Người gọi phải tự lo để mỗi lúc chỉ có một luồng ở trong lớp này, trừ `flush`.

Chỉ dùng khi chạy nhiều máy. Mỗi máy có một nhật ký giống hệt nhau, và lớp này **làm theo** từng dòng. Ý tưởng tên là *state machine replication*: bắt đầu giống nhau, làm cùng việc theo cùng thứ tự, thì kết quả giống nhau.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp), `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Hàm truyền như giá trị: `LongPredicate` (số nguyên lớn vào, đúng/sai ra), `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Lõi Spring: `FileSystemUtils` (chép, xóa cả thư mục).

**Dùng của dự án:** [`MissingStoreException`](#missingstoreexceptionjava), [`StoreException`](#storeexceptionjava), [`Change`](byte-va-nhat-ky.md#changejava).

### Khai báo

```java 26
public final class Replica {
    /** Kho bị bỏ thì có thêm một file mang tên này, trong đó là số thứ tự của lần xóa. */
    private static final String DELETED = ".deleted";

    private final GraphStores stores;
    private final Map<String, CompletableFuture<Void>> closing = new ConcurrentHashMap<>();

    Replica(GraphStores stores) {
        this.stores = stores;
    }
```

- **Dòng 30.** `stores`: [`GraphStores`](#graphstoresjava). Mở, tạo và xóa kho dữ liệu.
- **Dòng 31.** `closing`: bảng tra từ khóa ra giá trị.

### `Replica.apply`

- `shortcut`: xem `ChangeLog.append`

*Ai gọi: [`StoreStateMachine.applyTransaction`](../cluster/raft.md#storestatemachineapplytransaction). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 38
public void apply(Change change, long index, LongPredicate shortcut) {
    switch (change) {
        case Change.Create(String store) -> create(store);
        case Change.Copy(String from, String to) -> copy(from, to);
        case Change.Delete(String store) -> delete(store, index);
        case Change.Write(String store, List<byte[]> batches) -> {
            if (!dropped(store) && (shortcut == null || !shortcut.test(index))) {
                existing(store).follow(batches, index);
            }
        }
        case Change.Check(List<String> names) ->
            names.stream().filter(name -> !dropped(name)).forEach(this::existing);
    }
}
```

- **Dòng 39.** `switch (change)`: Năm loại thay đổi. [`Change`](byte-va-nhat-ky.md#changejava) là sealed nên thêm loại mới mà quên ở đây thì không biên dịch được. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 45.** [`GraphStore.follow`](#graphstorefollow): Ghi lại đúng những gói mà máy chính đã ghi.
- **Dòng 49.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `Replica.create`

*Ai gọi: [`Replica.apply`](#replicaapply).*

```java 53
private void create(String store) {
    // Có CURRENT là lần tạo trước đã xong. Chưa có thì phần dở dang bỏ đi được, vì chưa ai ghi gì vào đó.
    if (dropped(store) || Files.exists(stores.folder(store).resolve("CURRENT"))) {
        return;
    }
    deleteFolder(stores.folder(store));
    stores.createHere(store);
}
```

- **Dòng 55.** `resolve("CURRENT")`: File `CURRENT` do RocksDB viết sau cùng khi tạo kho. Có nó là kho đã tạo xong. `exists` của `Files`: có file này không.

### `Replica.copy`

*Ai gọi: [`Replica.apply`](#replicaapply).*

```java 62
private void copy(String from, String to) {
    // Kho chỉ hiện ra dưới tên này khi đã chép xong, nên có là đủ.
    if (dropped(to) || Files.exists(stores.folder(to))) {
        return;
    }
    // Kho gốc bị bỏ rồi mà bản chép chưa có thì chính bản chép cũng bị bỏ ở phía sau: chép xong mới tới lượt xóa.
    existing(from).copyTo(stores.folder(to));
}
```

- **Dòng 68.** [`GraphStore.copyTo`](#graphstorecopyto): Chép kho sang thư mục khác trong lúc vẫn đọc ghi bình thường.

### `Replica.delete`

Đánh dấu trước, xóa sau. Nếu xóa ngay thì khi đọc lại nhật ký từ đầu, gặp lệnh ghi vào kho này sẽ tưởng là máy bị thiếu dữ liệu.

*Ai gọi: [`Replica.apply`](#replicaapply).*

```java 71
private void delete(String store, long index) {
    if (!Files.exists(stores.folder(store))) {
        return;
    }
    try {
        Files.writeString(marker(store), Long.toString(index));
    } catch (IOException e) {
        throw new StoreException("Không đánh dấu được kho đã bỏ " + store, e);
    }
    // Có người đang đọc thì cứ để họ đọc nốt, nhật ký không chờ.
    GraphStore open = stores.forget(store);
    if (open != null) {
        closing.put(
                store,
                CompletableFuture.runAsync(
                        open::close, work -> Thread.ofVirtual().start(work)));
    }
}
```

- **Dòng 86.** `ofVirtual` của `Thread`: luồng ảo, rẻ tới mức mở hàng nghìn cái được.

### `Replica.existing`

*Ai gọi: [`Replica.apply`](#replicaapply), [`Replica.copy`](#replicacopy).*

```java 90
private GraphStore existing(String store) {
    if (!Files.exists(stores.folder(store))) {
        throw new MissingStoreException(store);
    }
    return stores.open(store);
}
```

### `Replica.sync`

Đưa mọi thứ đã làm theo xuống ổ đĩa, để không cần giữ phần nhật ký đó nữa.

*Ai gọi: [`StoreStateMachine.takeSnapshot`](../cluster/raft.md#storestatemachinetakesnapshot). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 98
public void sync() {
    stores.opened().forEach(GraphStore::sync);
}
```

### `Replica.clean`

Dọn những kho đã bỏ.

- `synced`: mọi thay đổi tới số này đã chắc chắn nằm trên ổ đĩa
- `from`: nhật ký sẽ không bao giờ được đọc lại từ trước số này

*Ai gọi: [`StoreStateMachine.takeSnapshot`](../cluster/raft.md#storestatemachinetakesnapshot). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 108
public void clean(long synced, long from) {
    for (Path marker : list(path -> name(path).endsWith(DELETED))) {
        long index = indexIn(marker);
        String store = name(marker).substring(0, name(marker).length() - DELETED.length());
        if (index > synced
                || !closing.getOrDefault(store, CompletableFuture.completedFuture(null))
                        .isDone()) {
            continue;
        }
        closing.remove(store);
        deleteFolder(stores.folder(store));
        // Cái dấu ở lại lâu hơn: đọc lại nhật ký mà gặp kho này thì phải biết là nó đã bị bỏ, chứ không phải bị
        // thiếu.
        if (index <= from) {
            deleteFile(marker);
        }
    }
}
```

- **Dòng 113.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 115.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

### `Replica.restart`

Nhật ký mới tinh thì đánh số lại từ đầu, nên phải quên những số cũ.

*Ai gọi: [`RaftNode`](../cluster/raft.md#raftnode-tạo).*

```java 128
public void restart() {
    names().forEach(name -> stores.open(name).forgetFollowed());
    list(path -> name(path).endsWith(DELETED)).forEach(marker -> {
        deleteFolder(stores.folder(name(marker).substring(0, name(marker).length() - DELETED.length())));
        deleteFile(marker);
    });
}
```

- **Dòng 129.** [`Replica.names`](#replicanames): Tên mọi kho đang có.

### `Replica.names`

Tên mọi kho đang có.

*Ai gọi: [`RaftNode.announceStores`](../cluster/raft.md#raftnodeannouncestores), [`StoreStateMachine.send`](../cluster/raft.md#storestatemachinesend), [`Replica.restart`](#replicarestart), [`Replica.copyTo`](#replicacopyto), [`Replica.replaceAll`](#replicareplaceall). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 137
public List<String> names() {
    return list(path -> Files.isDirectory(path)
                    && !name(path).startsWith(".")
                    && !name(path).startsWith(GraphStores.TEMPORARY))
            .stream()
            .map(Replica::name)
            .filter(name -> !dropped(name))
            .sorted()
            .toList();
}
```

- **Dòng 142.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 144.** `sorted` của `Stream`: sắp thứ tự.

### `Replica.flush`

Đẩy phần lớn dữ liệu xuống file trước khi `copyTo`, để lúc phải dừng lại thì còn rất ít việc.

*Ai gọi: [`StoreStateMachine.send`](../cluster/raft.md#storestatemachinesend). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 149
public void flush() {
    stores.opened().forEach(GraphStore::flush);
}
```

### `Replica.copyTo`

Chép mọi kho sang thư mục khác. Trong lúc đó không thay đổi nào được làm theo thì mọi bản chép là của cùng một thời điểm.

*Ai gọi: [`StoreStateMachine.send`](../cluster/raft.md#storestatemachinesend). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 157
public void copyTo(Path folder) {
    names().forEach(name -> stores.open(name).copyTo(folder.resolve(name)));
}
```

### `Replica.replaceAll`

Bỏ hết các kho ở đây, thay bằng bộ kho chép từ máy khác. Đứt giữa chừng thì gọi lại với cùng danh sách là làm nốt.

- `ready`: thư mục chứa các kho vừa chép về, cùng ổ đĩa với các kho ở đây
- `names`: tên mọi kho phải có sau khi xong

*Ai gọi: [`StoreStateMachine.useCopy`](../cluster/raft.md#storestatemachineusecopy). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 168
public void replaceAll(Path ready, List<String> names) {
    stores.closeAll();
    closing.values().forEach(CompletableFuture::join);
    closing.clear();
    for (String name : names) {
        if (!Files.exists(ready.resolve(name))) {
            continue;
        }
        deleteFolder(stores.folder(name));
        try {
            Files.move(ready.resolve(name), stores.folder(name));
        } catch (IOException e) {
            throw new StoreException("Không đưa được kho " + name + " vào chỗ", e);
        }
    }
    list(path -> name(path).endsWith(DELETED)).forEach(Replica::deleteFile);
    names().stream().filter(name -> !names.contains(name)).forEach(name -> deleteFolder(stores.folder(name)));
}
```

- **Dòng 170.** `join` của `CompletableFuture`: chờ kết quả.

### `Replica.dropped`

*Ai gọi: [`Replica.apply`](#replicaapply), [`Replica.create`](#replicacreate), [`Replica.copy`](#replicacopy), [`Replica.names`](#replicanames).*

```java 187
private boolean dropped(String store) {
    return Files.exists(marker(store));
}
```

### `Replica.marker`

*Ai gọi: [`Replica.delete`](#replicadelete), [`Replica.dropped`](#replicadropped).*

```java 191
private Path marker(String store) {
    return stores.folder(store + DELETED);
}
```

### `Replica.list`

*Ai gọi: [`Replica.clean`](#replicaclean), [`Replica.restart`](#replicarestart), [`Replica.names`](#replicanames), [`Replica.replaceAll`](#replicareplaceall).*

```java 195
private List<Path> list(Predicate<Path> kind) {
    Path directory = stores.folder("");
    if (!Files.isDirectory(directory)) {
        return List.of();
    }
    try (Stream<Path> all = Files.list(directory)) {
        return all.filter(kind).toList();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 197.** `if (!Files.isDirectory(directory)) {`: Máy mới tinh, chưa có kho nào.
- **Dòng 200.** `try (Stream<Path> all = Files.list(directory)) {`: Đóng ngay khi xong. Trên Windows, thư mục còn đang mở thì không xóa được.

### `Replica.name`

*Ai gọi: [`Replica.clean`](#replicaclean), [`Replica.restart`](#replicarestart), [`Replica.names`](#replicanames), [`Replica.replaceAll`](#replicareplaceall).*

```java 207
private static String name(Path path) {
    return path.getFileName().toString();
}
```

### `Replica.indexIn`

*Ai gọi: [`Replica.clean`](#replicaclean).*

```java 211
private static long indexIn(Path marker) {
    try {
        String text = Files.readString(marker);
        // Trống là máy tắt đúng lúc đang đánh dấu; lần xóa đó sẽ được làm lại.
        return text.isBlank() ? Long.MAX_VALUE : Long.parseLong(text);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 215.** `isBlank` của `String`: trống hoặc toàn dấu cách.

### `Replica.deleteFile`

*Ai gọi: [`Replica.clean`](#replicaclean), [`Replica.restart`](#replicarestart), [`Replica.replaceAll`](#replicareplaceall).*

```java 221
private static void deleteFile(Path file) {
    try {
        Files.deleteIfExists(file);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 223.** `deleteIfExists` của `Files`: xóa file nếu có.

### `Replica.deleteFolder`

*Ai gọi: [`Replica.create`](#replicacreate), [`Replica.clean`](#replicaclean), [`Replica.restart`](#replicarestart), [`Replica.replaceAll`](#replicareplaceall).*

```java 229
private static void deleteFolder(Path folder) {
    try {
        FileSystemUtils.deleteRecursively(folder);
    } catch (IOException e) {
        throw new StoreException("Không xóa được thư mục " + folder, e);
    }
}
```

## `SnapshotReader.java`

*Lớp, 61 dòng, `store/session/SnapshotReader.java`.*

Đọc kho qua một *ảnh chụp* của RocksDB: từ lúc mở tới lúc đóng luôn thấy đúng dữ liệu của một thời điểm, dù người khác đang ghi. Đây là bản chỉ đọc của [`StoreReader`](#storereaderjava); bản đọc trong lúc ghi là [`StoreTransaction`](#storetransactionjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Kho khóa và giá trị (RocksDB): `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `ReadOptions` (cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không), `RocksDB` (kho đang mở), `RocksDBException` (lỗi từ kho), `RocksIterator` (đi qua các khóa theo thứ tự), `Snapshot` (ảnh chụp tại một thời điểm, người khác ghi cũng không ảnh hưởng), `TransactionDB` (kho có hỗ trợ giao dịch và khóa từng dòng).

**Dùng của dự án:** [`StoreException`](#storeexceptionjava).

### Khai báo

```java 14
final class SnapshotReader extends StoreReader {
    private final TransactionDB db;
    private final Snapshot snapshot;
    private final ReadOptions options;
```

- **Dòng 14.** `extends StoreReader`: thừa hưởng từ [`StoreReader`](#storereaderjava).
- **Dòng 15.** `db`: kho có hỗ trợ giao dịch và khóa từng dòng.
- **Dòng 16.** `snapshot`: ảnh chụp tại một thời điểm, người khác ghi cũng không ảnh hưởng.
- **Dòng 17.** `options`: cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không.

### `SnapshotReader (tạo)`

*Được gọi bởi [`StoreSessions.read`](#storesessionsread).*

```java 19
SnapshotReader(TransactionDB db, Map<Table, ColumnFamilyHandle> tables) {
    super(tables);
    this.db = db;
    this.snapshot = db.getSnapshot();
    this.options = new ReadOptions().setSnapshot(snapshot);
}
```

### `SnapshotReader.get`

*Làm theo lời hứa của [`StoreReader.get`](#storereaderget). Ai gọi: [`ResultStore.position`](../graphdata/dich-vu.md#resultstoreposition), [`ShownResults.on`](../graphdata/chi-muc.md#shownresultson), [`ElementLoader.vertex`](../graphdata/doc.md#elementloadervertex), [`ElementLoader.edge`](../graphdata/doc.md#elementloaderedge), [`ElementVisibility.end`](../graphdata/doc.md#elementvisibilityend), [`ReadSession.note`](../graphdata/phien.md#readsessionnote). Kiểm thử gọi thẳng: `GraphStoreTest`, `TogetherTest`.*

```java 26
@Override
public byte[] get(Table table, byte[] key) {
    try {
        return db.get(handle(table), options, key);
    } catch (RocksDBException e) {
        throw new StoreException("Đọc dữ liệu bị lỗi", e);
    }
}
```

- **Dòng 26.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SnapshotReader.frozen`

*Làm theo lời hứa của [`StoreReader.frozen`](#storereaderfrozen). Ai gọi: [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder).*

```java 35
@Override
public boolean frozen() {
    return true;
}
```

### `SnapshotReader.options`

*Làm theo lời hứa của [`StoreReader.options`](#storereaderoptions). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 40
@Override
ReadOptions options() {
    return options;
}
```

### `SnapshotReader.db`

*Làm theo lời hứa của [`StoreReader.db`](#storereaderdb). Ai gọi: [`StoreReader.estimate`](#storereaderestimate), [`StoreReader.bytes`](#storereaderbytes).*

```java 45
@Override
RocksDB db() {
    return db;
}
```

### `SnapshotReader.iterator`

*Làm theo lời hứa của [`StoreReader.iterator`](#storereaderiterator). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 50
@Override
RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options) {
    return db.newIterator(table, options);
}
```

### `SnapshotReader.close`

*Làm theo lời hứa của [`StoreReader.close`](#storereaderclose). Ai gọi: [`StoreTransaction.close`](#storetransactionclose).*

```java 55
@Override
public void close() {
    super.close();
    options.close();
    db.releaseSnapshot(snapshot);
}
```

- **Dòng 59.** `db.releaseSnapshot(snapshot);`: Còn giữ ảnh chụp thì RocksDB không được dọn phiên bản cũ. Quên thả là đĩa phình dần.

## `StoreEngine.java`

*Lớp, 116 dòng, `store/engine/StoreEngine.java`.*

Cấu hình RocksDB dùng chung, để mọi đồ thị cùng nằm trong một giới hạn bộ nhớ.

Mọi đồ thị dùng chung một bộ nhớ đệm và một ngưỡng bộ nhớ ghi. Nếu mỗi đồ thị tự lấy 512 MB thì mở 50 đồ thị là hết bộ nhớ máy.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `EnumMap` (bảng tra có khóa là enum, rất gọn), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Kho khóa và giá trị (RocksDB): `BlockBasedTableConfig` (cách xếp dữ liệu trong file: cỡ khối, bộ lọc), `BloomFilter` (hỏi nhanh "chắc chắn không có", khỏi phải đọc đĩa), `Cache` (vùng nhớ giữ những khối vừa đọc), `ColumnFamilyDescriptor` (tên và cài đặt của một ngăn), `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `ColumnFamilyOptions` (cài đặt của ngăn), `CompressionType` (kiểu nén), `DBOptions` (cài đặt cả kho), `InfoLogLevel` (ghi nhật ký nhiều hay ít), `LRUCache` (bộ nhớ đệm bỏ thứ lâu không dùng trước), `RocksDB` (kho đang mở), `RocksDBException` (lỗi từ kho), `TransactionDB` (kho có hỗ trợ giao dịch và khóa từng dòng), `TransactionDBOptions` (cài đặt phần giao dịch), `WriteBufferManager` (giới hạn bộ nhớ đệm ghi của mọi kho cộng lại), `WriteOptions` (cách ghi: có chờ xuống đĩa không).

**Dùng của dự án:** [`StoreException`](#storeexceptionjava), [`ChangeLog`](byte-va-nhat-ky.md#changelogjava).

### Khai báo

```java 32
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
```

- **Dòng 32.** `implements`: `AutoCloseable`.
- **Dòng 34.** `RocksDB.loadLibrary();`: Nạp phần viết bằng C++. Khối `static` chạy đúng một lần, lúc lớp được dùng lần đầu.
- **Dòng 37.** `cache`: vùng nhớ giữ những khối vừa đọc.
- **Dòng 38.** `writeBuffers`: giới hạn bộ nhớ đệm ghi của mọi kho cộng lại.
- **Dòng 39.** `new BloomFilter(10)`: *Bloom filter*: một mảng bit nhỏ cho mỗi file, trả lời "khóa này chắc chắn không có" mà không cần đọc file. 10 bit cho mỗi khóa thì đoán nhầm khoảng 1%.
- **Dòng 40.** `tableOptions`: cài đặt của ngăn.
- **Dòng 41.** `existing`: cài đặt cả kho.
- **Dòng 43.** `locking`: cài đặt phần giao dịch.
- **Dòng 44.** `writing`: cách ghi: có chờ xuống đĩa không.

### `StoreEngine (tạo)`

*Ai gọi: [`GraphStores`](#graphstores-tạo).*

```java 46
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
```

- **Dòng 48.** Tính luôn bộ nhớ ghi vào phần của bộ nhớ đệm, để tổng không vượt mức đã đặt.
- **Dòng 53.** `.setBlockSize(16 << 10)`: Đọc từ đĩa mỗi lần một khối 16 KB. Khối lớn thì đọc liền nhau nhanh, khối nhỏ thì lấy lẻ nhanh. 16 KB là mức giữa, hợp với đi theo cạnh.
- **Dòng 54.** `setCacheIndexAndFilterBlocks(true)`: Bắt cả chỉ mục của file phải nằm trong bộ nhớ đệm có giới hạn. Không bật thì đồ thị càng lớn, bộ nhớ ngoài kiểm soát càng phình.
- **Dòng 58.** `CompressionType.LZ4_COMPRESSION`: Dữ liệu mới nén nhanh bằng LZ4. Tầng cuối chứa khoảng 90% dữ liệu thì nén kỹ hơn bằng ZSTD.
- **Dòng 66.** Hai bộ cài đặt cho hai việc. **Tạo** mà thư mục đã có thì báo lỗi, **mở** mà chưa có cũng báo lỗi. Không bao giờ lặng lẽ tạo kho trống khi kho thật bị lạc mất.
- **Dòng 67.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.

### `StoreEngine.create`

- `log`: nhật ký chung của các máy chủ, hoặc null nếu chỉ có một máy

*Ai gọi: [`GraphStores.createHere`](#graphstorescreatehere).*

```java 73
GraphStore create(Path folder, String name, ChangeLog log) {
    try {
        Files.createDirectories(folder);
    } catch (java.io.IOException e) {
        throw new StoreException("Không tạo được thư mục " + folder, e);
    }
    return open(folder, name, log, creating);
}
```

### `StoreEngine.open`

*Ai gọi: [`GraphStores.send`](#graphstoressend), [`GraphStores.open`](#graphstoresopen).*

```java 82
GraphStore open(Path folder, String name, ChangeLog log) {
    return open(folder, name, log, existing);
}
```

### `StoreEngine.open (2)`

*Ai gọi: [`StoreEngine.create`](#storeenginecreate), [`StoreEngine.open`](#storeengineopen).*

```java 86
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
```

- **Dòng 88.** RocksDB luôn có một bảng tên "default". Dự án dùng nó làm bảng dấu, xem [`StoreTransaction.commit`](#storetransactioncommit).
- **Dòng 90.** `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.
- **Dòng 97.** `handles.get(table.ordinal() + 1)`: Cộng 1 vì vị trí 0 là bảng default.
- **Dòng 99.** Truyền bảng mặc định cho kho mới. [Bộ quản lý phiên](#storesessionsjava) gọi `StoreTransaction.recover` trước khi trả kho cho bên mở.

### `StoreEngine.close`

*Ai gọi: [`GraphStores.close`](#graphstoresclose).*

```java 105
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
```

- **Dòng 105.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `StoreProperties.java`

*Nhóm cài đặt, 35 dòng, `store/config/StoreProperties.java`.*

Các cài đặt có tiền tố `graph.store`.

- `directory`: nơi chứa dữ liệu của mọi đồ thị
- `cache`: bộ nhớ đệm khi đọc, dùng chung cho mọi đồ thị. Để trống là một phần tám bộ nhớ của máy, ít nhất 256MB
- `writeBuffer`: bộ nhớ giữ dữ liệu mới trước khi đẩy xuống file, dùng chung cho mọi đồ thị
- `sync`: true là mỗi giao dịch chờ ổ đĩa ghi xong mới báo thành công, nên mất điện cũng không mất dữ liệu
- `lockTimeout`: chờ giao dịch khác nhả khóa tối đa bao lâu

**Mượn từ thư viện**

- Đo máy ảo Java: `OperatingSystemMXBean` (đọc mức dùng CPU, bộ nhớ của máy), `ManagementFactory` (cửa vào mọi số đo của máy ảo Java).
- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Lõi Spring: `DataSize` (dung lượng, đọc được `20MB`).

### Khai báo

```java 18
@ConfigurationProperties("graph.store")
public record StoreProperties(
        @DefaultValue("./data/graphs") Path directory,
        DataSize cache,
        @DefaultValue("128MB") DataSize writeBuffer,
        @DefaultValue("true") boolean sync,
        @DefaultValue("5s") Duration lockTimeout) {
```

- **Dòng 18.** [`@ConfigurationProperties`](../annotation.md#configurationproperties) Mỗi trường của record nhận một cài đặt bắt đầu bằng `graph.store.`. Trường `maxGraphs` ứng với `max-graphs`.
- **Dòng 23.** `@DefaultValue("true") boolean sync`: Tắt đi thì ghi nhanh hơn nhiều, nhưng mất điện là mất vài giây dữ liệu cuối dù đã báo thành công. Bài kiểm thử tắt nó đi cho nhanh.

### `StoreProperties (tạo)`

*Kiểm thử gọi thẳng: `Trio`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 25
public StoreProperties {
    if (cache == null) {
        cache = DataSize.ofBytes(Math.max(256L << 20, memory() / 8));
    }
}
```

- **Dòng 20.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `directory`: Không đặt thì dùng `./data/graphs`.
- **Dòng 22.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `writeBuffer`: Không đặt thì dùng `128MB`.
- **Dòng 23.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `sync`: Không đặt thì dùng `true`.
- **Dòng 24.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `lockTimeout`: Không đặt thì dùng `5s`.
- **Dòng 27.** `Math.max(256L << 20, memory() / 8)`: `256L << 20` là 256 nhân 2 mũ 20, tức 256 MB. Viết dịch bit cho gọn và nhìn ra ngay là "bao nhiêu mega".

### `StoreProperties.memory`

Bộ nhớ của máy, hoặc phần được cấp nếu chạy trong container.

*Ai gọi: [`StoreProperties`](#storeproperties-tạo).*

```java 32
private static long memory() {
    return ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getTotalMemorySize();
}
```

## `StoreReader.java`

*Lớp nền (abstract), 201 dòng, `store/session/StoreReader.java`.*

```java 22
@NamedInterface("session")
```

- **Dòng 22.** Nhóm `store::session` chỉ công khai `StoreReader`, `StoreTransaction` và `KeyRangeScan` cho các miền khác.

Đọc các bảng của một đồ thị. Chỉ dùng được bên trong `GraphStore.read` hoặc `GraphStore.write`.

Cha chung của người đọc và người ghi. Trong giao dịch ghi cũng cần đọc, nên phần đọc được viết một lần ở đây.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Kho khóa và giá trị (RocksDB): `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `Range` (một khoảng khóa), `ReadOptions` (cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không), `RocksDB` (kho đang mở), `RocksDBException` (lỗi từ kho), `RocksIterator` (đi qua các khóa theo thứ tự), `SizeApproximationFlag` (ước lượng dung lượng tính cả gì), `Slice` (một đoạn byte, dùng làm mốc dừng).

**Dùng của dự án:** [`StoreException`](#storeexceptionjava).

### Khai báo

```java 23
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
```

- **Dòng 23.** `implements`: `AutoCloseable`. `permits`: chỉ `SnapshotReader`, `StoreTransaction` được thực hiện interface này, nên `switch` theo kiểu không sót trường hợp nào.
- **Dòng 25.** `private static final int COUNTED = 100;`: Dùng cho việc ước lượng số dòng: bộ lập kế hoạch truy vấn cần biết "khoảng bao nhiêu" để chọn đường đi, không cần đúng từng số.
- **Dòng 27.** `private static final byte[] LAST`: Số -1 trong một byte là `FF`, giá trị lớn nhất. Mười sáu byte như vậy đứng sau mọi khóa thật.
- **Dòng 32.** `tables`: bảng tra từ khóa ra giá trị.
- **Dòng 33.** `private final Set<KeyRangeScan> scans`: Nhớ mọi con trỏ đã phát ra. Ai quên đóng thì khi đóng người đọc, chúng được đóng theo.

### `StoreReader.get`

Giá trị của khóa, hoặc null nếu không có.

*Người làm thật: [`SnapshotReader.get`](#snapshotreaderget), [`StoreTransaction.get`](#storetransactionget). Ai gọi: [`ResultStore.position`](../graphdata/dich-vu.md#resultstoreposition), [`ShownResults.on`](../graphdata/chi-muc.md#shownresultson), [`ElementLoader.vertex`](../graphdata/doc.md#elementloadervertex), [`ElementLoader.edge`](../graphdata/doc.md#elementloaderedge), [`ElementVisibility.end`](../graphdata/doc.md#elementvisibilityend), [`ReadSession.note`](../graphdata/phien.md#readsessionnote). Kiểm thử gọi thẳng: `GraphStoreTest`, `TogetherTest`.*

```java 40
public abstract byte[] get(Table table, byte[] key);
```

### `StoreReader.frozen`

Dữ liệu có đứng yên trong suốt lúc đọc không. Trong một giao dịch ghi thì không, vì chính nó có thể vừa đọc vừa sửa.

*Người làm thật: [`SnapshotReader.frozen`](#snapshotreaderfrozen), [`StoreTransaction.frozen`](#storetransactionfrozen). Ai gọi: [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder).*

```java 46
public abstract boolean frozen();
```

### `StoreReader.options`

*Người làm thật: [`SnapshotReader.options`](#snapshotreaderoptions), [`StoreTransaction.options`](#storetransactionoptions). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 48
abstract ReadOptions options();
```

### `StoreReader.db`

*Người làm thật: [`SnapshotReader.db`](#snapshotreaderdb), [`StoreTransaction.db`](#storetransactiondb). Ai gọi: [`StoreReader.estimate`](#storereaderestimate), [`StoreReader.bytes`](#storereaderbytes).*

```java 50
abstract RocksDB db();
```

### `StoreReader.iterator`

*Người làm thật: [`SnapshotReader.iterator`](#snapshotreaderiterator), [`StoreTransaction.iterator`](#storetransactioniterator). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 52
abstract RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options);
```

### `StoreReader.scan`

Mọi khóa từ `from` đến ngay trước `to`. `to` là null thì chạy tới cuối bảng.

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`OutboxService.first`](../graphdata/bao-tri.md#outboxservicefirst), [`OutboxService.waiting`](../graphdata/bao-tri.md#outboxservicewaiting), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder), [`RowScanner.scan`](../graphdata/ma-hoa.md#rowscannerscan) và 5 chỗ khác. Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`.*

```java 55
public KeyRangeScan scan(Table table, byte[] from, byte[] to) {
    KeyRangeScan keyRangeScan = new KeyRangeScan(this, handle(table), from, to);
    scans.add(keyRangeScan);
    return keyRangeScan;
}
```

### `StoreReader.prefix`

Mọi khóa bắt đầu bằng `prefix`.

*Ai gọi: [`LabelReader.count`](../graphdata/doc.md#labelreadercount). Kiểm thử gọi thẳng: `GraphStoreTest`, `TogetherTest`.*

```java 62
public KeyRangeScan prefix(Table table, byte[] prefix) {
    return scan(table, prefix, after(prefix));
}
```

- **Dòng 63.** [`StoreReader.scan`](#storereaderscan): Mọi khóa từ `from` đến ngay trước `to`. [`StoreReader.after`](#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.

### `StoreReader.estimate`

Khoảng bao nhiêu khóa nằm từ `from` đến ngay trước `to`. Ít thì đếm đúng, nhiều thì suy từ dung lượng của đoạn đó, nên đồ thị lớn mấy cũng trả lời ngay.

Hai cách trong một hàm. Dưới 100 khóa thì đếm thật nên đúng tuyệt đối. Nhiều hơn thì hỏi RocksDB "đoạn này nặng bao nhiêu byte" rồi suy ra số khóa.

*Ai gọi: [`IndexLookup.cut`](../graphdata/chi-muc.md#indexlookupcut), [`LabelReader.estimate`](../graphdata/doc.md#labelreaderestimate).*

```java 70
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
```

- **Dòng 73.** [`KeyRangeScan.next`](#keyrangescannext): Sang khóa kế tiếp.
- **Dòng 89.** `long filed = size == 0 ? 0`: Tính tỷ lệ: đoạn này chiếm mấy phần của cả bảng thì có chừng ấy phần số khóa.

### `StoreReader.split`

Những khóa cắt đoạn từ `from` đến ngay trước `to` thành chừng `parts` khúc nặng gần bằng nhau, xếp tăng dần. Độ nặng chỉ là ước lượng, nhưng cắt ở đâu thì nối các khúc lại cũng vẫn được đúng đoạn ban đầu.

Cắt một đoạn khóa thành nhiều khúc nặng xấp xỉ nhau, để nhiều nhân CPU đọc song song.

*Ai gọi: [`IndexLookup.cut`](../graphdata/chi-muc.md#indexlookupcut). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 100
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
```

- **Dòng 104.** [`KeyRangeScan.last`](#keyrangescanlast): Khóa cuối cùng của khoảng, null nếu khoảng này trống.
- **Dòng 107.** [`StoreReader.cut`](#storereadercut): Khúc này còn nặng thì cắt đôi ở giữa khoảng khóa, rồi làm tiếp với hai nửa.

### `StoreReader.cut`

Khúc này còn nặng thì cắt đôi ở giữa khoảng khóa, rồi làm tiếp với hai nửa.

Đệ quy: khúc còn nặng thì tìm khóa ở giữa, cắt đôi, làm tiếp với mỗi nửa.

*Ai gọi: [`StoreReader.split`](#storereadersplit).*

```java 113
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
```

- **Dòng 125.** [`StoreReader.middle`](#storereadermiddle): Điểm giữa của hai khóa, coi mấy byte kể từ chỗ chúng khác nhau là một số.
- **Dòng 127.** `if (Arrays.compareUnsigned(half, first) <= 0`: Điều kiện dừng quan trọng. Thiếu nó thì khi một dòng nặng hơn cả khúc, hàm cắt mãi không xong.

### `StoreReader.first`

*Ai gọi: [`StoreReader.cut`](#storereadercut).*

```java 138
private byte[] first(Table table, byte[] from, byte[] to) {
    try (KeyRangeScan keyRangeScan = scan(table, from, to)) {
        return keyRangeScan.next() ? keyRangeScan.key() : null;
    }
}
```

### `StoreReader.middle`

Điểm giữa của hai khóa, coi mấy byte kể từ chỗ chúng khác nhau là một số.

*Ai gọi: [`StoreReader.cut`](#storereadercut).*

```java 145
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
```

- **Dòng 146.** `int same = Arrays.mismatch(low, high);`: Hai khóa thường giống nhau ở phần đầu. Bỏ phần giống, coi 7 byte kế tiếp là một số rồi lấy trung bình cộng.
- **Dòng 148.** `long half = a + (number(high, same) - a) / 2;`: Viết vậy thay cho `(a + b) / 2` để tổng không tràn số.
- **Dòng 149.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `StoreReader.number`

*Ai gọi: [`StoreReader.middle`](#storereadermiddle).*

```java 156
private static long number(byte[] key, int at) {
    long number = 0;
    for (int i = 0; i < NUMBER; i++) {
        number = number << Byte.SIZE | (at + i < key.length ? key[at + i] & 0xFF : 0);
    }
    return number;
}
```

- **Dòng 159.** `key[at + i] & 0xFF`: Byte trong Java có dấu, từ -128 tới 127. `& 0xFF` đổi về 0 tới 255.

### `StoreReader.bytes`

*Ai gọi: [`StoreReader.split`](#storereadersplit), [`StoreReader.cut`](#storereadercut).*

```java 164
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
```

### `StoreReader.after`

Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.

Muốn quét "mọi khóa bắt đầu bằng `AB`" thì đọc từ `AB` tới trước `AC`. Hàm này tính ra `AC`: cộng 1 vào byte cuối, byte nào đã là `FF` thì bỏ đi rồi cộng vào byte trước nó.
Cho biết khóa đầu tiên nằm **ngoài** một tiền tố. Quét mọi khóa bắt đầu bằng `ab` là quét từ `ab` tới trước `ac`.

*Ai gọi: [`ResultStore.rows`](../graphdata/dich-vu.md#resultstorerows), [`ResultStore.delete`](../graphdata/dich-vu.md#resultstoredelete-2), [`IndexPlan.Range.prefix`](../graphdata/chi-muc.md#indexplanrangeprefix), [`IndexPlanner.between`](../graphdata/chi-muc.md#indexplannerbetween), [`DataSweep.eachOf`](../graphdata/bao-tri.md#datasweepeachof), [`DataSweep.removeRows`](../graphdata/bao-tri.md#datasweepremoverows) và 6 chỗ khác.*

```java 176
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
```

- **Dòng 178.** `while (last >= 0 && prefix[last] == (byte) 0xFF) {`: Byte `FF` là lớn nhất, không cộng thêm được. Bỏ nó đi và cộng vào byte trước.
- **Dòng 181.** `if (last < 0) {`: Toàn `FF`: không có khóa nào ở phía sau, nên quét tới hết.
- **Dòng 185.** `next[last]++;`: `ab` thành `ac`.

### `StoreReader.handle`

*Ai gọi: [`SnapshotReader.get`](#snapshotreaderget), [`StoreReader.scan`](#storereaderscan), [`StoreReader.estimate`](#storereaderestimate), [`StoreReader.bytes`](#storereaderbytes), [`StoreTransaction.get`](#storetransactionget), [`StoreTransaction.lock`](#storetransactionlock) và 3 chỗ khác.*

```java 189
ColumnFamilyHandle handle(Table table) {
    return tables.get(table);
}
```

### `StoreReader.closed`

*Ai gọi: [`KeyRangeScan.close`](#keyrangescanclose).*

```java 193
void closed(KeyRangeScan keyRangeScan) {
    scans.remove(keyRangeScan);
}
```

### `StoreReader.close`

*Người làm thật: [`SnapshotReader.close`](#snapshotreaderclose), [`StoreTransaction.close`](#storetransactionclose). Ai gọi: [`SnapshotReader.close`](#snapshotreaderclose), [`StoreTransaction.close`](#storetransactionclose).*

```java 197
@Override
public void close() {
    scans.forEach(KeyRangeScan::close);
}
```

- **Dòng 197.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `StoreTransaction.java`

*Lớp, 404 dòng, `store/session/StoreTransaction.java`.*

```java 35
@NamedInterface("session")
```

- **Dòng 35.** Nhóm `store::session` chỉ công khai `StoreReader`, `StoreTransaction` và `KeyRangeScan` cho các miền khác.

Một giao dịch ghi. Đọc trong giao dịch thì thấy cả những gì chính nó vừa ghi.

**File khó nhất của module.** Đọc `put`, `get`, `commit` trước, bỏ qua phần nhiều luồng và cụm ở lần đầu.

Giao dịch cho bốn lời hứa, viết tắt là ACID: được hết hoặc không gì cả; dữ liệu luôn hợp lệ; người khác không thấy phần dở dang; đã báo xong thì không mất.

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp), `AtomicBoolean` (đúng/sai mà nhiều luồng đổi an toàn).
- Hàm truyền như giá trị: `BiFunction` (nhận hai thứ, trả một), `IntFunction` (số nguyên vào, một thứ ra).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Kho khóa và giá trị (RocksDB): `ColumnFamilyHandle` (tay cầm của một ngăn đang mở), `ReadOptions` (cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không), `RocksDB` (kho đang mở), `RocksDBException` (lỗi từ kho), `RocksIterator` (đi qua các khóa theo thứ tự), `Transaction` (nhóm thay đổi cùng thành hoặc cùng hủy), `TransactionDB` (kho có hỗ trợ giao dịch và khóa từng dòng), `TransactionOptions` (cài đặt một giao dịch), `WriteBatch` (gói nhiều lần ghi thành một), `WriteOptions` (cách ghi: có chờ xuống đĩa không).

**Dùng của dự án:** [`ConflictException`](#conflictexceptionjava), [`StoreException`](#storeexceptionjava), [`Change`](byte-va-nhat-ky.md#changejava), [`ChangeLog`](byte-va-nhat-ky.md#changelogjava).

### Khai báo

```java 36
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
```

- **Dòng 36.** `extends StoreReader`: thừa hưởng từ [`StoreReader`](#storereaderjava).
- **Dòng 37.** `setDeadlockDetect(true)`: *Deadlock*: An giữ khóa 1 chờ khóa 2, Bình giữ khóa 2 chờ khóa 1. RocksDB nhận ra vòng chờ và báo lỗi cho một người, người đó làm lại từ đầu.
- **Dòng 49.** `private static final byte PLACEHOLDER = 0x0D;`: Chi tiết bên trong của RocksDB, xem `withoutPlaceholder`. Nâng phiên bản RocksDB thì phải kiểm lại chỗ này.
- **Dòng 77.** `tx`: nhóm thay đổi cùng thành hoặc cùng hủy.
- **Dòng 78.** `options`: cách đọc: ảnh chụp nào, có nạp vào bộ nhớ đệm không.

### `StoreTransaction.Target`

Kho mà giao dịch chạy trên đó.

- `marks`: bảng chứa dấu của những lần chốt nhiều phần, xem `commit`, và chỗ đã làm theo nhật ký chung
- `log`: nhật ký chung của các máy chủ, null nếu chỉ có một máy

Gói mọi thứ một giao dịch cần, để hàm tạo không phải nhận sáu tham số.

```java 59
record Target(
        String name,
        TransactionDB db,
        Map<Table, ColumnFamilyHandle> tables,
        ColumnFamilyHandle marks,
        WriteOptions writing,
        ChangeLog log) {
```

### `StoreTransaction.Target.followed`

*Ai gọi: [`GraphStore`](#graphstore-tạo).*

```java 66
long followed() {
    byte[] index = run(() -> db.get(marks, FOLLOWED));
    return index == null ? 0 : ByteBuffer.wrap(index).getLong();
}
```

- **Dòng 68.** `getLong` của `ByteBuffer`: đọc một số 8 byte. `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.

### `StoreTransaction.Action`

```java 72
private interface Action<T> {
    T run() throws RocksDBException;
}
```

- **Dòng 72.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 73.** `run`. Ai gọi: [`StoreTransaction.run`](#storetransactionrun).

### `StoreTransaction (tạo)`

*Ai gọi: [`StoreSessions.write`](#storesessionswrite).*

```java 83
StoreTransaction(Target target) {
    this(target, WHOLE);
}
```

### `StoreTransaction (tạo) (2)`

*Ai gọi: [`StoreTransaction`](#storetransaction-tạo), [`StoreTransaction.together`](#storetransactiontogether).*

```java 87
private StoreTransaction(Target target, TransactionOptions kind) {
    super(target.tables());
    this.target = target;
    this.tx = target.db().beginTransaction(target.writing(), kind);
}
```

### `StoreTransaction.get`

*Làm theo lời hứa của [`StoreReader.get`](#storereaderget). Ai gọi: [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`ResultStore.position`](../graphdata/dich-vu.md#resultstoreposition), [`ShownResults.on`](../graphdata/chi-muc.md#shownresultson), [`ElementLoader.vertex`](../graphdata/doc.md#elementloadervertex), [`ElementLoader.edge`](../graphdata/doc.md#elementloaderedge), [`ElementVisibility.end`](../graphdata/doc.md#elementvisibilityend) và 1 chỗ khác. Kiểm thử gọi thẳng: `GraphStoreTest`, `TogetherTest`.*

```java 93
@Override
public byte[] get(Table table, byte[] key) {
    return use(() -> tx.get(options, handle(table), key));
}
```

- **Dòng 93.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 95.** [`StoreTransaction.use`](#storetransactionuse): Máy này không còn là máy chính thì dừng ngay ở đây, để nhả các khóa đang giữ.

### `StoreTransaction.lock`

Giữ khóa này cho riêng mình đến hết giao dịch, rồi trả về giá trị mới nhất. Giữ được cả khóa chưa tồn tại.

Vì sao cần giữ khóa khi mới chỉ đọc? Ví dụ hai người cùng cộng 1 vào số lượt xem đang là 10. Không giữ thì cả hai đọc 10, cả hai ghi 11, mất một lượt. Giữ rồi thì người sau đợi và đọc được 11.

*Ai gọi: [`UniqueConstraintChecker.check`](../graphdata/chi-muc.md#uniqueconstraintcheckercheck), [`UniqueConstraintChecker.owns`](../graphdata/chi-muc.md#uniqueconstraintcheckerowns), [`WriteSession.holdNote`](../graphdata/phien.md#writesessionholdnote), [`ElementLocks.vertexAt`](../graphdata/ghi.md#elementlocksvertexat), [`ElementLocks.edgeAt`](../graphdata/ghi.md#elementlocksedgeat). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 99
public byte[] lock(Table table, byte[] key) {
    return use(() -> tx.getForUpdate(options, handle(table), key, true));
}
```

### `StoreTransaction.share`

Như `lock` nhưng nhiều giao dịch cùng giữ được, chỉ chặn giao dịch muốn sửa hoặc xóa khóa này.

Dùng khi thêm cạnh: phải chắc rằng đỉnh An còn đó tới lúc chốt, nhưng nhiều người cùng thêm cạnh vào An thì không cần chờ nhau.

*Ai gọi: [`EndpointValidator.require`](../graphdata/ghi.md#endpointvalidatorrequire-2).*

```java 104
public byte[] share(Table table, byte[] key) {
    return use(() -> tx.getForUpdate(options, handle(table), key, false));
}
```

### `StoreTransaction.put`

*Ai gọi: [`IndexMaintainer.put`](../graphdata/chi-muc.md#indexmaintainerput), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`OutboxEntry.keep`](../graphdata/bao-tri.md#outboxentrykeep), [`WriteSession.note`](../graphdata/phien.md#writesessionnote), [`WriteSession.putRow`](../graphdata/phien.md#writesessionputrow), [`ElementRowWriter.put`](../graphdata/ghi.md#elementrowwriterput). Kiểm thử gọi thẳng: `RaftNodeTest`, `GraphStoreTest`, `ReplicaTest`, `TogetherTest`.*

```java 108
public void put(Table table, byte[] key, byte[] value) {
    use(() -> {
        tx.put(handle(table), key, value);
        return null;
    });
}
```

### `StoreTransaction.delete`

*Ai gọi: [`IndexMaintainer.delete`](../graphdata/chi-muc.md#indexmaintainerdelete), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`OutboxService.delete`](../graphdata/bao-tri.md#outboxservicedelete), [`WriteSession.removeRow`](../graphdata/phien.md#writesessionremoverow), [`ElementRowWriter.delete`](../graphdata/ghi.md#elementrowwriterdelete). Kiểm thử gọi thẳng: `GraphStoreTest`, `ReplicaTest`.*

```java 115
public void delete(Table table, byte[] key) {
    use(() -> {
        tx.delete(handle(table), key);
        return null;
    });
}
```

### `StoreTransaction.mark`

Đánh dấu chỗ này, để `back` quay lại được.

*Ai gọi: [`WriteSession.attempt`](../graphdata/phien.md#writesessionattempt).*

```java 123
public void mark() {
    run(() -> {
        tx.setSavePoint();
        return null;
    });
}
```

### `StoreTransaction.back`

Bỏ mọi thứ đã ghi từ lần `mark` gần nhất chưa quay lại.

*Ai gọi: [`WriteSession.attempt`](../graphdata/phien.md#writesessionattempt).*

```java 131
public void back() {
    run(() -> {
        tx.rollbackToSavePoint();
        return null;
    });
}
```

### `StoreTransaction.together`

Chia việc cho nhiều luồng. Mỗi phần là một giao dịch riêng, nhưng được chốt cùng lúc với giao dịch này hoặc cùng bị bỏ. Phần này không thấy phần kia vừa ghi gì, và hai phần đụng cùng một khóa thì báo `ConflictException`.

Ghi 100 nghìn đỉnh bằng 8 nhân CPU mà vẫn là **một** giao dịch.

*Ai gọi: [`WriteSession.together`](../graphdata/phien.md#writesessiontogether). Kiểm thử gọi thẳng: `ReplicaTest`, `TogetherTest`.*

```java 142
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
```

- **Dòng 147.** [`StoreTransaction.parallel`](#storetransactionparallel): Luôn chờ đủ mọi luồng, kể cả khi có luồng hỏng, vì không được hủy một giao dịch mà luồng khác còn đang dùng.
- **Dòng 151.** `if (target.log() == null) {`: Chỉ cần chốt hai pha khi chạy một máy. Trong cụm, cả lượt nằm trong một mục nhật ký nên đã nguyên vẹn sẵn.
- **Dòng 152.** [`StoreTransaction.prepare`](#storetransactionprepare): Ghi phần này xuống nhật ký.

### `StoreTransaction.prepare`

Ghi phần này xuống nhật ký. Từ đây nó chốt được bất cứ lúc nào, kể cả sau khi máy tắt rồi mở lại.

*Ai gọi: [`StoreTransaction.together`](#storetransactiontogether).*

```java 159
private void prepare(String name) {
    run(() -> {
        tx.setName(name);
        tx.prepare();
        return null;
    });
}
```

### `StoreTransaction.commit`

Giao dịch có nhiều phần thì chốt hai pha: các phần đã nằm sẵn trong nhật ký, giao dịch chính chốt kèm một cái dấu, rồi tới lượt các phần. Máy tắt ở giữa thì khi mở lại, `recover` thấy dấu là chốt nốt, không thấy dấu là bỏ.

*Two-phase commit*, chốt hai pha. Bài toán: có 8 giao dịch nhỏ phải cùng thành công, mà máy có thể tắt sau khi chốt được 3 cái.

```text
pha 1: cả 8 phần ghi nội dung xuống nhật ký, chưa có hiệu lực      (prepare)
quyết: giao dịch chính chốt, kèm một dấu "lượt X đã chốt"           (decide)
pha 2: chốt nốt 8 phần, xóa dấu                                     (complete)

tắt trước khi có dấu ─► mở lại: không thấy dấu ─► bỏ cả 8
tắt sau khi có dấu   ─► mở lại: thấy dấu       ─► chốt nốt
```

*Ai gọi: [`StoreSessions.write`](#storesessionswrite).*

```java 172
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
```

- **Dòng 174.** [`StoreTransaction.share`](#storetransactionshare-2): Chốt qua nhật ký chung.

### `StoreTransaction.decide`

*Ai gọi: [`StoreTransaction.commit`](#storetransactioncommit). Kiểm thử gọi thẳng: `TogetherTest`.*

```java 183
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
```

- **Dòng 186.** `tx.put(target.marks(), key(name), new byte[0]);`: Dấu nằm trong chính giao dịch chính. Vì vậy "giao dịch chính đã chốt" và "có dấu" luôn đi cùng nhau.
- **Dòng 188.** `commit` của `Transaction`: chốt giao dịch của kho.
- **Dòng 193.** `parts.forEach(part -> part.committed = true);`: Đánh dấu để lúc đóng không hủy nhầm phần đã chốt.

### `StoreTransaction.complete`

Bước hai của lần ghi chia nhiều phần: quyết định đã nằm trên đĩa, giờ chốt từng phần.

*Ai gọi: [`StoreTransaction.commit`](#storetransactioncommit).*

```java 196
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
```

- **Dòng 201.** `part.setWriteOptions(NO_WAIT);`: Không cần chờ đĩa nữa. Mất điện lúc này thì khởi động lại vẫn thấy quyết định và chốt nốt.
- **Dòng 206.** `target.db().delete(target.marks(), NO_WAIT, key(name));`: Mọi phần xong rồi mới xóa quyết định.

### `StoreTransaction.share (2)`

Chốt qua nhật ký chung. Mọi khóa vẫn được giữ trong lúc chờ đa số máy chủ nhận thay đổi này, rồi luồng làm theo nhật ký chốt luôn giao dịch đang mở, khỏi phải ghi lại từ đầu.

Đường đi khi chạy cụm. Giao dịch giữ nguyên mọi khóa, gửi nội dung vào nhật ký chung, đợi đa số máy nhận rồi mới chốt.

*Ai gọi: [`StoreTransaction.commit`](#storetransactioncommit).*

```java 215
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
```

- **Dòng 216.** `concat` của `Stream`: nối hai dòng phần tử. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 217.** [`StoreTransaction.changes`](#storetransactionchanges): Những gì đã ghi, dạng gói của RocksDB; null nếu chưa ghi gì.
- **Dòng 218.** `nonNull` của `Objects`: khác null.
- **Dòng 226.** [`ChangeLog.append`](byte-va-nhat-ky.md#changelogjava): Trả về khi đa số máy chủ đã giữ thay đổi này và máy này đã làm theo xong.
- **Dòng 227.** `if (!taken.compareAndSet(false, true)) {`: `AtomicBoolean` đảm bảo chỉ một bên thắng: hoặc luồng nhật ký chốt giao dịch này, hoặc luồng đang chờ bỏ nó. Không bao giờ cả hai. `compareAndSet` của `AtomicBoolean`: chỉ đổi nếu đang đúng giá trị này. Nhiều luồng cùng thử thì chỉ một luồng được.
- **Dòng 231.** [`StoreTransaction.follow`](#storetransactionfollow): Giao dịch chính chốt sau cùng, kèm chỗ đã làm theo.

### `StoreTransaction.changes`

Những gì đã ghi, dạng gói của RocksDB; null nếu chưa ghi gì.

*Ai gọi: [`StoreTransaction.share`](#storetransactionshare-2).*

```java 249
private byte[] changes() {
    return run(() -> {
        WriteBatch batch = tx.getWriteBatch().getWriteBatch();
        return batch.count() == 0 ? null : withoutPlaceholder(batch.data());
    });
}
```

- **Dòng 252.** [`StoreTransaction.withoutPlaceholder`](#storetransactionwithoutplaceholder): RocksDB để sẵn một byte ngay sau phần đầu của gói, phòng khi giao dịch được chốt hai pha.

### `StoreTransaction.withoutPlaceholder`

RocksDB để sẵn một byte ngay sau phần đầu của gói, phòng khi giao dịch được chốt hai pha. Ghi lại gói đó ở máy khác thì chính RocksDB không nhận byte này, nên phải bỏ đi.

*Ai gọi: [`StoreTransaction.changes`](#storetransactionchanges).*

```java 260
private static byte[] withoutPlaceholder(byte[] batch) {
    if (batch[BATCH_HEADER] != PLACEHOLDER) {
        return batch;
    }
    byte[] rest = new byte[batch.length - 1];
    System.arraycopy(batch, 0, rest, 0, BATCH_HEADER);
    System.arraycopy(batch, BATCH_HEADER + 1, rest, BATCH_HEADER, rest.length - BATCH_HEADER);
    return rest;
}
```

- **Dòng 265.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.

### `StoreTransaction.follow`

Giao dịch chính chốt sau cùng, kèm chỗ đã làm theo. Máy tắt ở giữa thì chỗ đó chưa đổi, nên khi mở lại cả thay đổi này được làm lại.

Dùng khi chạy nhiều máy: nhật ký chung đã giữ thay đổi, nên không phần nào phải chờ đĩa.

*Ai gọi: [`StoreTransaction.share`](#storetransactionshare-2).*

```java 274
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
```

- **Dòng 276.** [`StoreTransaction.commitWithoutWaiting`](#storetransactioncommitwithoutwaiting): Không chờ ổ đĩa ghi xong, vì mất thì còn làm lại được từ nhật ký chung.
- **Dòng 280.** `tx.put(target.marks(), FOLLOWED, number(index));`: Ghi "đã theo tới số này" **cuối cùng**. Đứt giữa chừng thì số chưa đổi, và thay đổi được làm lại từ đầu, không sao.

### `StoreTransaction.commitWithoutWaiting`

Không chờ ổ đĩa ghi xong, vì mất thì còn làm lại được từ nhật ký chung.

*Ai gọi: [`StoreTransaction.follow`](#storetransactionfollow).*

```java 287
private void commitWithoutWaiting() {
    run(() -> {
        tx.setWriteOptions(NO_WAIT);
        tx.commit();
        return null;
    });
    committed = true;
}
```

### `StoreTransaction.number`

*Ai gọi: [`StoreSessions.follow`](#storesessionsfollow), [`StoreTransaction.follow`](#storetransactionfollow).*

```java 296
static byte[] number(long index) {
    return ByteBuffer.allocate(Long.BYTES).putLong(index).array();
}
```

- **Dòng 297.** `putLong` của `ByteBuffer`: ghi một số 8 byte. `allocate` của `ByteBuffer`: tạo vùng byte mới.

### `StoreTransaction.recover`

Làm nốt những lần chốt nhiều phần bị đứt giữa chừng. Gọi khi vừa mở kho, trước khi có ai dùng.

*Được gọi bởi hàm khởi tạo [`StoreSessions`](#storesessionsjava).*

```java 301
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
```

- **Dòng 302.** `for (Transaction part : db.getAllPreparedTransactions())`: Những phần đã qua pha 1 mà chưa rõ số phận. Có dấu thì chốt, không có thì bỏ.

### `StoreTransaction.key`

*Ai gọi: [`StoreTransaction`](#storetransactionjava), [`StoreTransaction.decide`](#storetransactiondecide), [`StoreTransaction.complete`](#storetransactioncomplete), [`StoreTransaction.recover`](#storetransactionrecover).*

```java 319
private static byte[] key(String name) {
    return name.getBytes(StandardCharsets.UTF_8);
}
```

### `StoreTransaction.frozen`

*Làm theo lời hứa của [`StoreReader.frozen`](#storereaderfrozen). Ai gọi: [`ElementLoader.inOrder`](../graphdata/doc.md#elementloaderinorder).*

```java 323
@Override
public boolean frozen() {
    return false;
}
```

### `StoreTransaction.options`

*Làm theo lời hứa của [`StoreReader.options`](#storereaderoptions). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 328
@Override
ReadOptions options() {
    return options;
}
```

### `StoreTransaction.db`

*Làm theo lời hứa của [`StoreReader.db`](#storereaderdb). Ai gọi: [`StoreReader.estimate`](#storereaderestimate), [`StoreReader.bytes`](#storereaderbytes).*

```java 333
@Override
RocksDB db() {
    return target.db();
}
```

### `StoreTransaction.iterator`

*Làm theo lời hứa của [`StoreReader.iterator`](#storereaderiterator). Ai gọi: [`KeyRangeScan`](#keyrangescan-tạo).*

```java 338
@Override
RocksIterator iterator(ColumnFamilyHandle table, ReadOptions options) {
    return tx.getIterator(options, table);
}
```

### `StoreTransaction.close`

*Làm theo lời hứa của [`StoreReader.close`](#storereaderclose). Ai gọi: [`SnapshotReader.close`](#snapshotreaderclose).*

```java 343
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
```

- **Dòng 348.** `if (!committed) {`: Người gọi ném lỗi giữa chừng thì rơi vào đây. Không ai phải tự nhớ gọi hủy.

### `StoreTransaction.parallel`

Luôn chờ đủ mọi luồng, kể cả khi có luồng hỏng, vì không được hủy một giao dịch mà luồng khác còn đang dùng.

*Ai gọi: [`StoreTransaction.together`](#storetransactiontogether), [`StoreTransaction.complete`](#storetransactioncomplete), [`StoreTransaction.follow`](#storetransactionfollow).*

```java 360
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
```

- **Dòng 360.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 364.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 366.** `results[i] = work.apply(i);`: Mỗi luồng ghi vào ô riêng của mình nên không cần khóa.
- **Dòng 367.** `} catch (Throwable e) {`: Giữ lỗi lại chứ không ném ngay. Ném ngay thì hàm kết thúc trong khi luồng khác còn đang dùng giao dịch.
- **Dòng 372.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `StoreTransaction.use`

Máy này không còn là máy chính thì dừng ngay ở đây, để nhả các khóa đang giữ.

*Ai gọi: [`StoreTransaction.get`](#storetransactionget), [`StoreTransaction.lock`](#storetransactionlock), [`StoreTransaction.share`](#storetransactionshare), [`StoreTransaction.put`](#storetransactionput), [`StoreTransaction.delete`](#storetransactiondelete).*

```java 383
private <T> T use(Action<T> action) {
    if (target.log() != null) {
        target.log().check();
    }
    return run(action);
}
```

- **Dòng 385.** [`ChangeLog.check`](byte-va-nhat-ky.md#changelogjava): Máy này còn được ghi không.

### `StoreTransaction.run`

*Ai gọi: [`StoreTransaction.Target.followed`](#storetransactiontargetfollowed), [`StoreTransaction.mark`](#storetransactionmark), [`StoreTransaction.back`](#storetransactionback), [`StoreTransaction.prepare`](#storetransactionprepare), [`StoreTransaction.decide`](#storetransactiondecide), [`StoreTransaction.complete`](#storetransactioncomplete) và 4 chỗ khác.*

```java 390
private static <T> T run(Action<T> action) {
    try {
        return action.run();
    } catch (RocksDBException e) {
        throw conflict(e) ? new ConflictException(e) : new StoreException("Ghi dữ liệu bị lỗi", e);
    }
}
```

### `StoreTransaction.conflict`

*Ai gọi: [`StoreSessions.write`](#storesessionswrite-2), [`StoreTransaction.run`](#storetransactionrun).*

```java 398
static boolean conflict(RocksDBException e) {
    return switch (e.getStatus() == null ? null : e.getStatus().getCode()) {
        case Busy, TimedOut, TryAgain -> true;
        case null, default -> false;
    };
}
```

- **Dòng 400.** `case Busy, TimedOut, TryAgain -> true;`: Ba mã này của RocksDB đều có nghĩa "thử lại thì được". Mọi mã khác là lỗi thật.

### `StoreTransaction.target`

```java 76
private final Target target;
```

### `StoreTransaction.tx`

```java 77
private final Transaction tx;
```

### `StoreTransaction.options`

```java 78
private final ReadOptions options = new ReadOptions();
```

### `StoreTransaction.parts`

```java 79
private final List<StoreTransaction> parts = new ArrayList<>();
```

- **Dòng 79.** `private final List<StoreTransaction> parts`: Các phần chạy song song. Phần lớn giao dịch không có phần nào.

### `StoreTransaction.name`

```java 80
private final String name = UUID.randomUUID().toString();
```

### `StoreTransaction.committed`

```java 81
private boolean committed;
```

## `Table.java`

*Enum, 23 dòng, `store/model/Table.java`.*

Các bảng của một đồ thị. Mỗi bảng là một column family của RocksDB, khóa được xếp theo thứ tự byte.

Thứ tự các tên ở đây **có nghĩa**: [`StoreEngine`](#storeenginejava) mở bảng theo `ordinal()`. Thêm bảng mới thì viết vào cuối.

### Khai báo

```java 4
public enum Table {
    /** ID đỉnh → nội dung đỉnh. */
    VERTEX,
    /** Đỉnh nguồn, nhãn, khóa sắp xếp, đỉnh đích → nội dung cạnh. */
    OUT,
    /** Như OUT nhưng nhìn từ đỉnh đích, để đi ngược chiều cạnh cũng nhanh như đi xuôi. */
    IN,
    /** Nhãn → các đỉnh hoặc cạnh mang nhãn đó. */
    LABEL,
    /** Chỉ mục, giá trị → các đỉnh hoặc cạnh có giá trị đó. */
    INDEX,
    /** Thời điểm hết hạn → đỉnh hoặc cạnh. */
    EXPIRY,
    /** Thuộc tính OLAP, ID đỉnh → giá trị do thuật toán tính ra. */
    OLAP,
    /** Tên → ghi chú nhỏ mà miền ở trên muốn ghi cùng lúc với dữ liệu, ví dụ đã nhập tới đâu. */
    NOTE,
    /** Số thứ tự → những đỉnh, cạnh vừa đổi, đang chờ gửi cho hệ thống khác. */
    CHANGE
}
```

- **Dòng 4.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 6.** `VERTEX,`: Khóa là mã đỉnh, giá trị là loại và các thuộc tính.
- **Dòng 8.** `OUT,`: Khóa bắt đầu bằng mã đỉnh nguồn. Nhờ vậy mọi cạnh đi ra của một đỉnh nằm sát nhau.
- **Dòng 10.** `IN,`: Cùng cạnh đó, khóa bắt đầu bằng đỉnh đích. Tốn gấp đôi chỗ để đổi lấy việc hỏi "ai chuyển tiền cho Bình" cũng nhanh.
- **Dòng 16.** `EXPIRY,`: Xếp theo giờ hết hạn. Việc dọn chỉ đọc từ đầu bảng tới "bây giờ" rồi dừng.
- **Dòng 20.** `NOTE,`: Ví dụ Kafka: vị trí đã đọc được ghi vào đây trong **cùng giao dịch** với dữ liệu. Máy tắt giữa chừng thì cả hai cùng mất hoặc cùng còn, không nhập trùng.

## `store/error/package-info.java`

Những gì có thể hỏng khi đọc ghi kho. Mọi lỗi đều là `StoreException`.

```java 2
@NamedInterface("error")
package vn.graphplatform.store.error;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `error`. Module khác khai `tên-module::error` thì mới được dùng.

## `ConflictException.java`

*Loại lỗi, 16 dòng, `store/error/ConflictException.java`.*

Hai giao dịch cùng muốn sửa một chỗ. Làm lại từ đầu thì thường sẽ được.

Kế thừa [`StoreException`](#storeexceptionjava) và thực hiện [`CodedError`](../shared/chung.md#codederrorjava) để tầng web biết trả mã 409. [`GraphStore.write`](#graphstorewrite) bắt riêng loại này để làm lại.

**Dùng của dự án:** [`CodedError`](../shared/chung.md#codederrorjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 7
public final class ConflictException extends StoreException implements CodedError {
```

- **Dòng 7.** `extends StoreException`: thừa hưởng từ [`StoreException`](#storeexceptionjava). `implements`: [`CodedError`](../shared/chung.md#codederrorjava) (Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc).

### `ConflictException (tạo)`

*Ai gọi: [`StoreTransaction.run`](#storetransactionrun).*

```java 8
public ConflictException(Throwable cause) {
    super("Có yêu cầu khác đang sửa cùng dữ liệu, hãy thử lại", cause);
}
```

### `ConflictException.code`

*Làm theo lời hứa của [`CodedError.code`](../shared/chung.md#codederrorjava). Ai gọi: [`EventStream.fail`](../web/http.md#eventstreamfail), [`ApiErrors.handle`](../web/http.md#apierrorshandle).*

```java 12
@Override
public ErrorCode code() {
    return ErrorCode.CONFLICT;
}
```

- **Dòng 12.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `MissingStoreException.java`

*Loại lỗi, 8 dòng, `store/error/MissingStoreException.java`.*

Nhật ký nói tới một kho mà máy này không có, nghĩa là máy này thiếu dữ liệu và phải chép lại từ máy khác.

### Khai báo

```java 4
public final class MissingStoreException extends StoreException {
```

- **Dòng 4.** `extends StoreException`: thừa hưởng từ [`StoreException`](#storeexceptionjava).

### `MissingStoreException (tạo)`

*Ai gọi: [`Replica.existing`](#replicaexisting).*

```java 5
public MissingStoreException(String store) {
    super("Máy chủ này thiếu kho " + store, null);
}
```

## `NotLeadingException.java`

*Loại lỗi, 20 dòng, `store/error/NotLeadingException.java`.*

Máy chủ này không còn là máy chính, nên không được ghi nữa.

**Dùng của dự án:** [`CodedError`](../shared/chung.md#codederrorjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 7
public final class NotLeadingException extends StoreException implements CodedError {
```

- **Dòng 7.** `extends StoreException`: thừa hưởng từ [`StoreException`](#storeexceptionjava). `implements`: [`CodedError`](../shared/chung.md#codederrorjava) (Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc).

### `NotLeadingException (tạo)`

*Ai gọi: [`RaftNode.append`](../cluster/raft.md#raftnodeappend), [`RaftNode.pause`](../cluster/raft.md#raftnodepause), [`Forwarder.forward`](../cluster/chuyen-tiep.md#forwarderforward), [`NotLeadingException`](#notleadingexception-tạo-2). Kiểm thử gọi thẳng: `ForwardFilterTest`.*

```java 8
public NotLeadingException(String message, Throwable cause) {
    super(message, cause);
}
```

### `NotLeadingException (tạo) (2)`

*Ai gọi: [`RaftNode.check`](../cluster/raft.md#raftnodecheck), [`RaftNode.confirm`](../cluster/raft.md#raftnodeconfirm). Kiểm thử gọi thẳng: `ForwardFilterTest`, `ReplicaTest`.*

```java 12
public NotLeadingException() {
    this("Hệ thống đang chuyển sang máy chủ khác, hãy thử lại sau vài giây", null);
}
```

### `NotLeadingException.code`

*Làm theo lời hứa của [`CodedError.code`](../shared/chung.md#codederrorjava). Ai gọi: [`EventStream.fail`](../web/http.md#eventstreamfail), [`ApiErrors.handle`](../web/http.md#apierrorshandle).*

```java 16
@Override
public ErrorCode code() {
    return ErrorCode.UNAVAILABLE;
}
```

- **Dòng 16.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `StoreClosedException.java`

*Loại lỗi, 27 dòng, `store/error/StoreClosedException.java`.*

Kho đã đóng: đồ thị vừa bị xóa, vừa được thay kho mới, hoặc cả máy chủ đang tắt.

**Dùng của dự án:** [`CodedError`](../shared/chung.md#codederrorjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 7
public final class StoreClosedException extends StoreException implements CodedError {
    private final ErrorCode code;
```

- **Dòng 7.** `extends StoreException`: thừa hưởng từ [`StoreException`](#storeexceptionjava). `implements`: [`CodedError`](../shared/chung.md#codederrorjava) (Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc).
- **Dòng 8.** `code`: [`ErrorCode`](../shared/chung.md#errorcodejava). Lỗi thuộc loại nào.

### `StoreClosedException (tạo)`

*Ai gọi: [`GraphStore.using`](#graphstoreusing), [`KeyRangeScan.find`](#keyrangescanfind), [`KeyRangeScan.last`](#keyrangescanlast).*

```java 10
public StoreClosedException() {
    this("Đồ thị vừa bị xóa hoặc vừa được thay dữ liệu, hãy thử lại", ErrorCode.CONFLICT);
}
```

### `StoreClosedException (tạo) (2)`

*Ai gọi: [`StoreClosedException`](#storeclosedexception-tạo), [`StoreClosedException.stopping`](#storeclosedexceptionstopping).*

```java 14
private StoreClosedException(String message, ErrorCode code) {
    super(message, null);
    this.code = code;
}
```

### `StoreClosedException.stopping`

*Ai gọi: [`GraphStores.opening`](#graphstoresopening).*

```java 19
public static StoreClosedException stopping() {
    return new StoreClosedException("Máy chủ đang tắt, hãy thử lại sau ít phút", ErrorCode.UNAVAILABLE);
}
```

### `StoreClosedException.code`

*Làm theo lời hứa của [`CodedError.code`](../shared/chung.md#codederrorjava). Ai gọi: [`EventStream.fail`](../web/http.md#eventstreamfail), [`ApiErrors.handle`](../web/http.md#apierrorshandle). Kiểm thử gọi thẳng: `GraphStoreTest`.*

```java 23
@Override
public ErrorCode code() {
    return code;
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `StoreException.java`

*Loại lỗi, 8 dòng, `store/error/StoreException.java`.*

Lỗi khi đọc hoặc ghi xuống đĩa.

### Khai báo

```java 4
public class StoreException extends RuntimeException {
```

- **Dòng 4.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `StoreException (tạo)`

*Ai gọi: [`ByteReader.value`](byte-va-nhat-ky.md#bytereadervalue), [`ConflictException`](#conflictexception-tạo), [`MissingStoreException`](#missingstoreexception-tạo), [`NotLeadingException`](#notleadingexception-tạo), [`StoreClosedException`](#storeclosedexception-tạo-2), [`GraphStore.copyTo`](#graphstorecopyto) và 27 chỗ khác.*

```java 5
public StoreException(String message, Throwable cause) {
    super(message, cause);
}
```

# store: chỗ đọc và ghi đĩa

`store` là tầng thấp nhất. Nó chỉ biết một việc: **cất những cặp khóa và giá trị xuống đĩa**, nhanh, không mất, không lẫn lộn khi nhiều người cùng ghi. Nó không biết đỉnh là gì, cạnh là gì. Đổi đỉnh thành khóa và giá trị là việc của [`graphdata`](graphdata.md).

Tầng này đứng trên **RocksDB**, một thư viện C++ do Facebook viết, chạy ngay bên trong chương trình Java. Không có máy chủ cơ sở dữ liệu riêng: mỗi đồ thị là một thư mục trên đĩa.

## Hiểu RocksDB trong năm phút

Hãy coi nó là một cuốn từ điển khổng lồ, các từ xếp **theo thứ tự**. Có đúng bốn việc:

| Việc | Ví dụ |
|---|---|
| Ghi một khóa | `put("tk:0123", "An, 5 triệu")` |
| Lấy theo khóa | `get("tk:0123")` |
| Xóa một khóa | `delete("tk:0123")` |
| Đọc lần lượt từ khóa này tới khóa kia | từ `tk:` tới `tk;` là mọi tài khoản |

Việc thứ tư quan trọng nhất. Vì khóa nằm theo thứ tự, "mọi cạnh đi ra từ An" chỉ là đọc một đoạn liền nhau trên đĩa, dù đồ thị có một tỷ cạnh.

Bên trong, dữ liệu đi như sau. Kiểu tổ chức này tên là **LSM-tree**:

```text
ghi ─► nhật ký (WAL) trên đĩa ─► bảng trong bộ nhớ (memtable)
                                      │ đầy
                                      ▼
                                 file SST tầng 0 ─► tầng 1 ─► … ─► tầng cuối
                                      (nền: gộp file, bỏ phần đã xóa, gọi là compaction)
đọc ─► bộ nhớ ─► file mới ─► file cũ      (bloom filter giúp bỏ qua file chắc chắn không có)
```

- **Nhật ký ghi trước**: mất điện thì đọc lại nhật ký, không mất gì đã báo thành công.
- **Xóa chỉ là ghi thêm một dấu xóa.** Dung lượng chỉ giảm sau khi gộp file. Vì vậy vừa xóa nhiều mà đĩa chưa trống là bình thường.

## Chín bảng của một đồ thị

[`Table`](store/kho.md#tablejava) liệt kê các bảng. Trong RocksDB mỗi bảng gọi là một *column family*: chung nhật ký nên ghi nhiều bảng trong một giao dịch được, nhưng xếp thứ tự riêng.

Thêm cạnh "An chuyển tiền Bình" sẽ ghi vào `OUT` (nhìn từ An), `IN` (nhìn từ Bình), `LABEL` (mọi cạnh loại này), và `INDEX` nếu có chỉ mục. Ghi nhiều chỗ để sau này đọc từ hướng nào cũng nhanh.

## Bản đồ thư mục

```text
store/
  package-info.java
  bytes/
    ByteReader.java
    ByteWriter.java
    package-info.java
  config/
    package-info.java
    StoreProperties.java
  engine/
    GraphStore.java
    GraphStores.java
    package-info.java
    Replica.java
    StoreEngine.java
  error/
    ConflictException.java
    MissingStoreException.java
    NotLeadingException.java
    package-info.java
    StoreClosedException.java
    StoreException.java
  log/
    Change.java
    ChangeLog.java
    package-info.java
  model/
    package-info.java
    Table.java
  session/
    KeyRangeScan.java
    package-info.java
    SnapshotReader.java
    StoreReader.java
    StoreSessions.java
    StoreTransaction.java
```

```text
GraphStores  ── giữ mọi kho đang mở, tạo, chép, xóa kho
    │ mở
    ▼
GraphStore   ── một kho = một đồ thị = một thư mục
    │ read(…)                      │ write(…)
    ▼                              ▼
StoreSessions.read             StoreSessions.write
    │                              │
    ▼                              ▼
SnapshotReader                 StoreTransaction      ── cả hai đều là StoreReader
    │ scan(…)                      │
    ▼                              ▼
   KeyRangeScan  ── con trỏ đi qua các khóa
```

`StoreEngine` giữ cấu hình chung, `bytes` đổi giá trị Java thành byte, `log` và [`Replica`](store/kho.md#replicajava) chỉ dùng khi chạy nhiều máy, `error` chứa năm loại lỗi mà kho có thể ném ra.

## Cách dùng, nhìn từ ngoài

```java
store.read(reader -> reader.get(Table.VERTEX, khoa));          // đọc trên một ảnh chụp
store.write(tx -> { tx.put(Table.VERTEX, khoa, giaTri); return null; });  // được hết hoặc không gì cả
```

Người dùng đưa vào **việc cần làm**, kho tự lo mở, đóng, chốt, làm lại khi đụng nhau. Tên cách này: *Execute Around*. Lợi ích: không ai quên đóng được. Mà quên đóng thì nặng, vì bộ nhớ của RocksDB nằm ngoài Java, bộ dọn rác không động tới.

## Bốn điều phải nhớ khi sửa module này

1. **Đối tượng của RocksDB phải được đóng bằng tay.** `ReadOptions`, `Slice`, `RocksIterator`… Mở cái nào thì đặt trong `try (…)`. Dùng sau khi đã đóng thì **cả tiến trình Java sập**, không phải ném lỗi.
2. **Hàm truyền vào `write` có thể chạy nhiều lần**, vì đụng nhau thì làm lại từ đầu. Đừng gửi thư hay sửa biến bên ngoài ở trong đó.
3. **Thứ tự của byte phải bằng thứ tự của giá trị.** Đổi [`ByteWriter`](store/byte-va-nhat-ky.md#bytewriterjava) là đổi cách cất dữ liệu: kho cũ không đọc được nữa. Muốn đổi phải có đường chuyển đổi.
4. **Không đổi thứ tự các bảng trong [`Table`](store/kho.md#tablejava).** Thêm bảng thì thêm vào cuối.

## Muốn sửa thì đụng vào đâu

| Muốn | Mở |
|---|---|
| Đổi bộ nhớ đệm, mức nén, số luồng gộp file | [`StoreEngine`](store/kho.md#storeenginejava), [`StoreProperties`](store/kho.md#storepropertiesjava) |
| Thêm một kiểu giá trị lưu được | [`ByteWriter`](store/byte-va-nhat-ky.md#bytewriterjava) **và** [`ByteReader`](store/byte-va-nhat-ky.md#bytereaderjava), thêm số kiểu mới, đừng dùng lại số cũ |
| Thêm một bảng | [`Table`](store/kho.md#tablejava). Kho cũ tự có thêm bảng khi mở nhờ `setCreateMissingColumnFamilies` |
| Đổi cách làm lại khi đụng nhau | `ATTEMPTS` và `pause` trong [`StoreSessions`](store/kho.md#storesessionsjava) |

## Mã nguồn từng dòng

- [Kho, giao dịch và ảnh chụp](store/kho.md) gồm 22 tệp.
- [Mã hóa byte và nhật ký thay đổi](store/byte-va-nhat-ky.md): 6 file, thư mục `store/bytes`, `store/log`.

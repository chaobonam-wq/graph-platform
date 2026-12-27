# Mã hóa byte và nhật ký thay đổi

Thuộc module [`store`](../store.md).

Trang này có 6 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`store/bytes/package-info.java`](#storebytespackage-infojava) | Khai báo package | Xếp nhiều giá trị vào một dãy byte và đọc lại. |
| [`ByteReader.java`](#bytereaderjava) | Lớp | Đọc lại những gì `ByteWriter` đã viết, theo đúng thứ tự đã viết. |
| [`ByteWriter.java`](#bytewriterjava) | Lớp | Viết dữ liệu thành byte. |
| [`store/log/package-info.java`](#storelogpackage-infojava) | Khai báo package | Nhật ký chung khi nhiều máy chủ giữ cùng một dữ liệu: những thay đổi nào được ghi vào đó, và cách gửi. |
| [`Change.java`](#changejava) | Sealed interface | Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt. |
| [`ChangeLog.java`](#changelogjava) | Interface | Nhật ký chung của các máy chủ. |

## `store/bytes/package-info.java`

Xếp nhiều giá trị vào một dãy byte và đọc lại.

```java 2
@NamedInterface("bytes")
package vn.graphplatform.store.bytes;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `bytes`. Module khác khai `tên-module::bytes` thì mới được dùng.

## `ByteReader.java`

*Lớp, 107 dòng, `store/bytes/ByteReader.java`.*

Đọc lại những gì `ByteWriter` đã viết, theo đúng thứ tự đã viết.

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `Instant` (một thời điểm, không tùy múi giờ), `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneOffset` (độ lệch so với giờ gốc).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `UUID` (mã ngẫu nhiên không trùng).

**Dùng của dự án:** [`StoreException`](kho.md#storeexceptionjava).

### Khai báo

```java 14
public final class ByteReader {
    private final ByteBuffer in;
```

- **Dòng 15.** `in`: một mảng byte kèm vị trí đang đọc ghi. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `ByteReader (tạo)`

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`ElementCodec.keyInLabel`](../graphdata/ma-hoa.md#elementcodeckeyinlabel), [`ElementCodec.keyInIndex`](../graphdata/ma-hoa.md#elementcodeckeyinindex), [`ElementCodec.keyInExpiry`](../graphdata/ma-hoa.md#elementcodeckeyinexpiry), [`ByteReader`](#bytereader-tạo-2). Kiểm thử gọi thẳng: `BytesTest`.*

```java 17
public ByteReader(byte[] bytes, int from) {
    this.in = ByteBuffer.wrap(bytes, from, bytes.length - from);
}
```

- **Dòng 18.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.

### `ByteReader (tạo) (2)`

*Ai gọi: [`ResultStore.position`](../graphdata/dich-vu.md#resultstoreposition), [`ResultStore.rows`](../graphdata/dich-vu.md#resultstorerows), [`UniqueConstraintChecker.check`](../graphdata/chi-muc.md#uniqueconstraintcheckercheck), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`ShownResults.on`](../graphdata/chi-muc.md#shownresultson) và 3 chỗ khác. Kiểm thử gọi thẳng: `BytesTest`, `GraphStoreTest`, `TogetherTest`.*

```java 21
public ByteReader(byte[] bytes) {
    this(bytes, 0);
}
```

### `ByteReader.more`

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`LazyProperties.read`](../graphdata/ma-hoa.md#lazypropertiesread). Kiểm thử gọi thẳng: `BytesTest`.*

```java 25
public boolean more() {
    return in.hasRemaining();
}
```

### `ByteReader.raw`

Một byte để nguyên.

*Ai gọi: [`ElementCodec.vertex`](../graphdata/ma-hoa.md#elementcodecvertex), [`ElementCodec.edge`](../graphdata/ma-hoa.md#elementcodecedge).*

```java 30
public byte raw() {
    return in.get();
}
```

### `ByteReader.number`

*Ai gọi: [`UniqueConstraintChecker.check`](../graphdata/chi-muc.md#uniqueconstraintcheckercheck), [`ElementCodec.vertex`](../graphdata/ma-hoa.md#elementcodecvertex), [`ElementCodec.edge`](../graphdata/ma-hoa.md#elementcodecedge), [`LazyProperties.read`](../graphdata/ma-hoa.md#lazypropertiesread). Kiểm thử gọi thẳng: `BytesTest`, `TogetherTest`.*

```java 34
public long number() {
    return in.getInt();
}
```

### `ByteReader.whole`

*Ai gọi: [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`ElementCodec.vertex`](../graphdata/ma-hoa.md#elementcodecvertex), [`ElementCodec.edge`](../graphdata/ma-hoa.md#elementcodecedge), [`ByteReader.value`](#bytereadervalue).*

```java 38
public long whole() {
    return in.getLong() ^ Long.MIN_VALUE;
}
```

- **Dòng 39.** `getLong` của `ByteBuffer`: đọc một số 8 byte.

### `ByteReader.rest`

Phần còn lại, chưa đọc.

*Ai gọi: [`ElementCodec.keyInLabel`](../graphdata/ma-hoa.md#elementcodeckeyinlabel), [`ElementCodec.keyInIndex`](../graphdata/ma-hoa.md#elementcodeckeyinindex), [`ElementCodec.keyInExpiry`](../graphdata/ma-hoa.md#elementcodeckeyinexpiry).*

```java 43
public byte[] rest() {
    byte[] rest = new byte[in.remaining()];
    in.get(rest);
    return rest;
}
```

- **Dòng 44.** `new kiểu[n]`: tạo mảng `n` ô.

### `ByteReader.value`

*Ai gọi: [`ResultStore.position`](../graphdata/dich-vu.md#resultstoreposition), [`ResultStore.rows`](../graphdata/dich-vu.md#resultstorerows), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`ResultRows.heads`](../graphdata/chi-muc.md#resultrowsheads), [`ShownResults.on`](../graphdata/chi-muc.md#shownresultson), [`ElementCodec.vertexId`](../graphdata/ma-hoa.md#elementcodecvertexid) và 3 chỗ khác. Kiểm thử gọi thẳng: `BytesTest`, `GraphStoreTest`.*

```java 49
public Object value() {
    byte type = in.get();
    return switch (type) {
        case ByteWriter.NONE -> null;
        case ByteWriter.BOOLEAN -> in.get() == 1;
        case ByteWriter.BYTE -> (byte) whole();
        case ByteWriter.INT -> (int) whole();
        case ByteWriter.LONG -> whole();
        case ByteWriter.FLOAT -> (float) real();
        case ByteWriter.DOUBLE -> real();
        case ByteWriter.DATE -> LocalDateTime.ofInstant(Instant.ofEpochMilli(whole()), ZoneOffset.UTC);
        case ByteWriter.TEXT -> text();
        case ByteWriter.ID -> new UUID(in.getLong(), in.getLong());
        case ByteWriter.BINARY -> {
            byte[] bytes = new byte[in.getInt()];
            in.get(bytes);
            yield bytes;
        }
        case ByteWriter.LIST -> {
            int count = in.getInt();
            List<Object> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(value());
            }
            yield items;
        }
        default -> throw new StoreException("Dữ liệu hỏng: không có kiểu " + type, null);
    };
}
```

- **Dòng 51.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 52.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 62.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 65.** `yield`: giá trị mà nhánh `switch` này cho ra.

### `ByteReader.real`

*Ai gọi: [`ByteReader.value`](#bytereadervalue).*

```java 79
private double real() {
    long bits = in.getLong();
    return Double.longBitsToDouble(bits < 0 ? bits ^ Long.MIN_VALUE : ~bits);
}
```

- **Dòng 81.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ByteReader.text`

*Ai gọi: [`ByteReader.value`](#bytereadervalue).*

```java 84
private String text() {
    byte[] all = in.array();
    int start = in.arrayOffset() + in.position();
    int end = start;
    boolean escaped = false;
    while (all[end] != 0 || end + 1 < all.length && all[end + 1] == (byte) 0xFF) {
        escaped |= all[end] == 0;
        end += all[end] == 0 ? 2 : 1;
    }
    in.position(in.position() + end - start + 1);
    if (!escaped) {
        return new String(all, start, end - start, StandardCharsets.UTF_8);
    }
    byte[] plain = new byte[end - start];
    int size = 0;
    for (int i = start; i < end; i++) {
        plain[size++] = all[i];
        if (all[i] == 0) {
            i++;
        }
    }
    return new String(plain, 0, size, StandardCharsets.UTF_8);
}
```

- **Dòng 94.** `if (!escaped) {`: Gần như mọi chuỗi không có byte 0 nên đi đường tắt này, không phải chép qua mảng phụ.

## `ByteWriter.java`

*Lớp, 116 dòng, `store/bytes/ByteWriter.java`.*

Viết dữ liệu thành byte. So sánh từng byte của hai kết quả cũng chính là so sánh giá trị bên trong, nhờ vậy quét một khoảng khóa là quét một khoảng giá trị.

Mẹo cốt lõi của cả kho dữ liệu nằm ở file này. RocksDB xếp khóa theo **byte**, không biết số với chữ. Vậy phải viết giá trị sao cho xếp theo byte cũng là xếp theo giá trị. Khi đó "số dư từ 1 tới 5 tỷ" chỉ là đọc một đoạn khóa liền nhau.

| Giá trị | Viết bình thường | Viết ở đây | Vì sao |
|---|---|---|---|
| `-1` | `FF FF …` | `7F FF …` | Bình thường -1 đứng **sau** 1, vì `FF` lớn nhất |
| `1` | `00 … 01` | `80 … 01` | Đảo bit dấu thì số âm bắt đầu bằng `0…`, số dương bằng `8…` |

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneOffset` (độ lệch so với giờ gốc).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `UUID` (mã ngẫu nhiên không trùng).

### Khai báo

```java 15
public final class ByteWriter {
    static final byte NONE = 0;
    static final byte BOOLEAN = 1;
    static final byte BYTE = 2;
    static final byte INT = 3;
    static final byte LONG = 4;
    static final byte FLOAT = 5;
    static final byte DOUBLE = 6;
    static final byte DATE = 7;
    static final byte TEXT = 8;
    static final byte ID = 9;
    static final byte BINARY = 10;
    static final byte LIST = 11;

    private byte[] buffer = new byte[64];
    private int size;
```

- **Dòng 16.** `static final byte NONE = 0;`: Mười hai số kiểu. Chúng đã nằm trong dữ liệu của người dùng nên **không bao giờ được đổi số**, chỉ được thêm số mới.
- **Dòng 29.** `private byte[] buffer = new byte[64];`: Bộ đệm tự lớn dần. 64 byte đủ cho phần lớn khóa nên hiếm khi phải xin thêm.

### `ByteWriter.raw`

*Ai gọi: [`OlapProperties.prefix`](../graphdata/chi-muc.md#olappropertiesprefix), [`OlapProperties.valueKey`](../graphdata/chi-muc.md#olappropertiesvaluekey), [`ResultRows.start`](../graphdata/chi-muc.md#resultrowsstart), [`ElementCodec.labelPrefix`](../graphdata/ma-hoa.md#elementcodeclabelprefix), [`ElementCodec.labelKey`](../graphdata/ma-hoa.md#elementcodeclabelkey), [`ElementCodec.expiryKey`](../graphdata/ma-hoa.md#elementcodecexpirykey) và 3 chỗ khác. Kiểm thử gọi thẳng: `BytesTest`.*

```java 32
public ByteWriter raw(byte... bytes) {
    room(bytes.length);
    System.arraycopy(bytes, 0, buffer, size, bytes.length);
    size += bytes.length;
    return this;
}
```

- **Dòng 32.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 33.** [`ByteWriter.room`](#bytewriterroom): Bảo đảm còn đủ chỗ.
- **Dòng 34.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.

### `ByteWriter.number`

Số không âm, 4 byte: ID của schema hoặc số lượng.

*Ai gọi: [`ElementCodec.edgesOf`](../graphdata/ma-hoa.md#elementcodecedgesof), [`ElementCodec.labelPrefix`](../graphdata/ma-hoa.md#elementcodeclabelprefix), [`ElementCodec.indexPrefix`](../graphdata/ma-hoa.md#elementcodecindexprefix), [`ElementCodec.content`](../graphdata/ma-hoa.md#elementcodeccontent), [`ElementCodec.edgeKey`](../graphdata/ma-hoa.md#elementcodecedgekey), [`ByteWriter.value`](#bytewritervalue). Kiểm thử gọi thẳng: `BytesTest`, `TogetherTest`.*

```java 40
public ByteWriter number(long value) {
    room(4);
    ByteBuffer.wrap(buffer).putInt(size, Math.toIntExact(value));
    size += 4;
    return this;
}
```

### `ByteWriter.whole`

Số 8 byte, số âm đứng trước số dương.

*Ai gọi: [`ResultStore.writeBatch`](../graphdata/dich-vu.md#resultstorewritebatch), [`ResultStore.rows`](../graphdata/dich-vu.md#resultstorerows), [`OlapProperties.prefix`](../graphdata/chi-muc.md#olappropertiesprefix), [`ResultRows.start`](../graphdata/chi-muc.md#resultrowsstart), [`ElementCodec.expiryKey`](../graphdata/ma-hoa.md#elementcodecexpirykey), [`ElementCodec.expiredBy`](../graphdata/ma-hoa.md#elementcodecexpiredby) và 2 chỗ khác.*

```java 48
public ByteWriter whole(long value) {
    // Đảo bit dấu, nếu không số âm sẽ đứng sau số dương khi so sánh theo byte.
    return bits(value ^ Long.MIN_VALUE);
}
```

- **Dòng 50.** `value ^ Long.MIN_VALUE`: `^` là phép XOR. `Long.MIN_VALUE` chỉ có bit cao nhất bằng 1, nên phép này lật đúng bit dấu.

### `ByteWriter.value`

Giá trị kèm kiểu của nó. null được viết thành một dấu riêng, đứng trước mọi giá trị.

*Ai gọi: [`ResultStore.writeBatch`](../graphdata/dich-vu.md#resultstorewritebatch), [`ResultStore.head`](../graphdata/dich-vu.md#resultstorehead), [`OlapProperties.valueKey`](../graphdata/chi-muc.md#olappropertiesvaluekey), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`ResultRows.valueKey`](../graphdata/chi-muc.md#resultrowsvaluekey), [`ElementCodec.vertexKey`](../graphdata/ma-hoa.md#elementcodecvertexkey) và 4 chỗ khác. Kiểm thử gọi thẳng: `BytesTest`, `GraphStoreTest`.*

```java 54
public ByteWriter value(Object value) {
    return switch (value) {
        case null -> raw(NONE);
        case Boolean b -> raw(BOOLEAN, (byte) (b ? 1 : 0));
        case Byte n -> raw(BYTE).whole(n);
        case Integer n -> raw(INT).whole(n);
        case Long n -> raw(LONG).whole(n);
        case Float n -> raw(FLOAT).real(n);
        case Double n -> raw(DOUBLE).real(n);
        case LocalDateTime time ->
            raw(DATE).whole(time.toInstant(ZoneOffset.UTC).toEpochMilli());
        case String text -> raw(TEXT).text(text);
        case UUID id -> raw(ID).bits(id.getMostSignificantBits()).bits(id.getLeastSignificantBits());
        case byte[] bytes -> raw(BINARY).number(bytes.length).raw(bytes);
        case List<?> items -> {
            raw(LIST).number(items.size());
            items.forEach(this::value);
            yield this;
        }
        default ->
            throw new IllegalArgumentException(
                    "Không lưu được kiểu " + value.getClass().getName());
    };
}
```

- **Dòng 58.** [`ByteWriter.whole`](#bytewriterwhole): Số 8 byte, số âm đứng trước số dương.
- **Dòng 64.** `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.
- **Dòng 65.** [`ByteWriter.text`](#bytewritertext): Kết thúc bằng byte 0, nên chuỗi ngắn đứng trước chuỗi dài hơn.
- **Dòng 67.** [`ByteWriter.number`](#bytewriternumber): Số không âm, 4 byte: ID của schema hoặc số lượng.
- **Dòng 70.** `forEach` của `Iterable`: làm một việc với từng phần tử. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `ByteWriter.bytes`

*Ai gọi: [`ResultStore.writeBatch`](../graphdata/dich-vu.md#resultstorewritebatch), [`ResultStore.rows`](../graphdata/dich-vu.md#resultstorerows), [`ResultStore.delete`](../graphdata/dich-vu.md#resultstoredelete-2), [`ResultStore.head`](../graphdata/dich-vu.md#resultstorehead), [`OlapProperties.prefix`](../graphdata/chi-muc.md#olappropertiesprefix), [`OlapProperties.valueKey`](../graphdata/chi-muc.md#olappropertiesvaluekey) và 12 chỗ khác. Kiểm thử gọi thẳng: `BytesTest`, `GraphStoreTest`, `TogetherTest`.*

```java 79
public byte[] bytes() {
    return Arrays.copyOf(buffer, size);
}
```

- **Dòng 80.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `ByteWriter.real`

*Ai gọi: [`ByteWriter.value`](#bytewritervalue).*

```java 83
private ByteWriter real(double value) {
    long bits = Double.doubleToLongBits(value + 0.0);
    // Số dương chỉ đảo bit dấu; số âm đảo hết để số âm lớn hơn đứng sau.
    return bits(bits < 0 ? ~bits : bits ^ Long.MIN_VALUE);
}
```

- **Dòng 84.** `value + 0.0`: Đổi `-0.0` thành `0.0`. Hai số bằng nhau thì byte cũng phải bằng nhau.
- **Dòng 86.** `bits < 0 ? ~bits`: Số thực âm viết theo chuẩn IEEE 754 thì càng âm byte càng lớn, ngược với cần. `~` lật mọi bit để đảo lại.

### `ByteWriter.bits`

*Ai gọi: [`ByteWriter.whole`](#bytewriterwhole), [`ByteWriter.value`](#bytewritervalue), [`ByteWriter.real`](#bytewriterreal).*

```java 89
private ByteWriter bits(long bits) {
    room(8);
    ByteBuffer.wrap(buffer).putLong(size, bits);
    size += 8;
    return this;
}
```

- **Dòng 91.** `putLong` của `ByteBuffer`: ghi một số 8 byte.

### `ByteWriter.text`

Kết thúc bằng byte 0, nên chuỗi ngắn đứng trước chuỗi dài hơn. Byte 0 nằm trong chuỗi được viết thành 0, 255.

Không thể viết độ dài trước rồi tới chữ, vì khi đó "b" (dài 1) đứng trước "aa" (dài 2). Nên viết chữ trước, kết thúc bằng một byte 0.

*Ai gọi: [`ByteWriter.value`](#bytewritervalue).*

```java 97
private ByteWriter text(String text) {
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    room(2 * bytes.length + 1);
    for (byte b : bytes) {
        buffer[size++] = b;
        if (b == 0) {
            buffer[size++] = (byte) 0xFF;
        }
    }
    buffer[size++] = 0;
    return this;
}
```

- **Dòng 98.** `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.
- **Dòng 100.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 102.** `if (b == 0) {`: Nếu trong chữ có sẵn byte 0 thì nó bị nhầm là hết chữ. Viết thành cặp `0, 255` để phân biệt.

### `ByteWriter.room`

Bảo đảm còn đủ chỗ. Có thể thay `buffer` bằng mảng khác, nên phải gọi trước khi dùng tới nó.

*Ai gọi: [`ByteWriter.raw`](#bytewriterraw), [`ByteWriter.number`](#bytewriternumber), [`ByteWriter.bits`](#bytewriterbits), [`ByteWriter.text`](#bytewritertext).*

```java 111
private void room(int length) {
    if (size + length > buffer.length) {
        buffer = Arrays.copyOf(buffer, Math.max(buffer.length * 2, size + length));
    }
}
```

- **Dòng 113.** `Math.max(buffer.length * 2, size + length)`: Mỗi lần thiếu thì tăng gấp đôi. Tăng từng chút thì viết 1 MB phải chép đi chép lại hàng nghìn lần. `max` của `Math`: lấy số lớn hơn.

## `store/log/package-info.java`

Nhật ký chung khi nhiều máy chủ giữ cùng một dữ liệu: những thay đổi nào được ghi vào đó, và cách gửi.

```java 2
@NamedInterface("log")
package vn.graphplatform.store.log;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `log`. Module khác khai `tên-module::log` thì mới được dùng.

## `Change.java`

*Sealed interface, 74 dòng, `store/log/Change.java`.*

Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt.

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

### Khai báo

```java 9
public sealed interface Change {
```

- **Dòng 9.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `Change.Create`

Tạo một kho mới, còn trống.

```java 11
record Create(String store) implements Change {}
```

- **Dòng 11.** `implements`: [`Change`](#changejava) (Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt).

### `Change.Copy`

Chép cả một kho thành kho khác, dùng khi nhân bản đồ thị.

```java 14
record Copy(String from, String to) implements Change {}
```

- **Dòng 14.** `implements`: [`Change`](#changejava) (Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt).

### `Change.Delete`

Xóa hẳn một kho.

```java 17
record Delete(String store) implements Change {}
```

- **Dòng 17.** `implements`: [`Change`](#changejava) (Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt).

### `Change.Write`

- `batches`: những gói ghi của RocksDB, được ghi hết hoặc không gói nào

```java 20
record Write(String store, List<byte[]> batches) implements Change {}
```

- **Dòng 20.** `implements`: [`Change`](#changejava) (Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt).

### `Change.Check`

Không đổi gì, chỉ để máy nào thiếu một trong những kho này thì tự biết mà chép lại.

```java 23
record Check(List<String> stores) implements Change {}
```

- **Dòng 23.** `implements`: [`Change`](#changejava) (Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt).

### `Change.toBytes`

Ghi thành byte: một số cho biết loại, rồi tới từng phần, phần nào cũng có độ dài đứng trước.

*Ai gọi: [`StoreStateMachine.Local.of`](../cluster/raft.md#storestatemachinelocalof). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 26
default byte[] toBytes() {
    return switch (this) {
        case Create(String store) -> join(1, List.of(bytes(store)));
        case Copy(String from, String to) -> join(2, List.of(bytes(from), bytes(to)));
        case Delete(String store) -> join(3, List.of(bytes(store)));
        case Write(String store, List<byte[]> batches) -> {
            List<byte[]> fields = new ArrayList<>(List.of(bytes(store)));
            fields.addAll(batches);
            yield join(4, fields);
        }
        case Check(List<String> stores) ->
            join(5, stores.stream().map(Change::bytes).toList());
    };
}
```

- **Dòng 28.** `case Create(String store) ->`: *Record pattern*: vừa hỏi "có phải Create không" vừa lấy luôn trường bên trong ra thành biến. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 34.** `yield join(4, fields);`: Trong `switch` dạng biểu thức, nhánh nhiều dòng trả kết quả bằng `yield`.
- **Dòng 37.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

### `Change.of`

*Ai gọi: [`StoreStateMachine.applyTransaction`](../cluster/raft.md#storestatemachineapplytransaction). Kiểm thử gọi thẳng: `ReplicaTest`.*

```java 41
static Change of(ByteBuffer in) {
    int kind = in.get();
    List<byte[]> fields = new ArrayList<>();
    while (in.hasRemaining()) {
        byte[] field = new byte[in.getInt()];
        in.get(field);
        fields.add(field);
    }
    return switch (kind) {
        case 1 -> new Create(text(fields.getFirst()));
        case 2 -> new Copy(text(fields.getFirst()), text(fields.get(1)));
        case 3 -> new Delete(text(fields.getFirst()));
        case 4 -> new Write(text(fields.getFirst()), fields.subList(1, fields.size()));
        case 5 -> new Check(fields.stream().map(Change::text).toList());
        default -> throw new IllegalArgumentException("Không hiểu loại thay đổi " + kind + " trong nhật ký");
    };
}
```

- **Dòng 50.** `getFirst` của `List`: phần tử đầu.
- **Dòng 53.** `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `Change.join`

*Ai gọi: [`Change.toBytes`](#changetobytes).*

```java 59
private static byte[] join(int kind, List<byte[]> fields) {
    ByteBuffer out = ByteBuffer.allocate(Math.toIntExact(
            1 + fields.stream().mapToLong(field -> 4L + field.length).sum()));
    out.put((byte) kind);
    fields.forEach(field -> out.putInt(field.length).put(field));
    return out.array();
}
```

- **Dòng 60.** `allocate` của `ByteBuffer`: tạo vùng byte mới.
- **Dòng 61.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.

### `Change.bytes`

*Ai gọi: [`Change.toBytes`](#changetobytes).*

```java 67
private static byte[] bytes(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
}
```

### `Change.text`

*Ai gọi: [`Change.of`](#changeof).*

```java 71
private static String text(byte[] bytes) {
    return new String(bytes, StandardCharsets.UTF_8);
}
```

## `ChangeLog.java`

*Interface, 20 dòng, `store/log/ChangeLog.java`.*

Nhật ký chung của các máy chủ. Chạy nhiều máy thì mọi thay đổi vào đây trước, theo một thứ tự duy nhất, rồi máy nào cũng làm theo đúng thứ tự đó. Miền `cluster` cắm phần thật vào; chạy một máy thì không có.

Một ví dụ đẹp của *Dependency Inversion*: `store` ở tầng thấp nhất, không được biết tới [`cluster`](../cluster.md). Nó chỉ khai "tôi cần một nhật ký chung có hai hàm này", và [`cluster`](../cluster.md) viết phần thật bằng thuật toán Raft.

**Mượn từ thư viện**

- Hàm truyền như giá trị: `LongPredicate` (số nguyên lớn vào, đúng/sai ra).

### Khai báo

```java 9
public interface ChangeLog {
    /** Máy này còn được ghi không. Không còn thì báo {@code NotLeadingException}. */
    void check();

    /**
     * Trả về khi đa số máy chủ đã giữ thay đổi này và máy này đã làm theo xong.
     *
     * @param shortcut cách làm nhanh ở chính máy này, nhận số thứ tự của thay đổi và trả lời có làm được không. Không
     *     làm được, hoặc null, thì thay đổi được làm lại từ nội dung trong nhật ký như ở những máy khác
     */
    void append(Change change, LongPredicate shortcut);
}
```

- **Dòng 11.** `check`. Người làm: [`RaftNode.check`](../cluster/raft.md#raftnodecheck). Ai gọi: [`StoreTransaction.use`](kho.md#storetransactionuse).
- **Dòng 19.** `append`. Người làm: [`RaftNode.append`](../cluster/raft.md#raftnodeappend). Ai gọi: [`GraphStores.send`](kho.md#graphstoressend), [`GraphStores.create`](kho.md#graphstorescreate), [`GraphStores.copy`](kho.md#graphstorescopy), [`GraphStores.delete`](kho.md#graphstoresdelete), [`StoreTransaction.share`](kho.md#storetransactionshare-2).

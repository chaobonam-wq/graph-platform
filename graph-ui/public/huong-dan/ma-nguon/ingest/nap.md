# Nạp vào đồ thị

Thuộc module [`ingest`](../ingest.md).

Trang này có 6 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ErrorFile.java`](#errorfilejava) | Lớp | Những dòng không nhập được của một lần chạy, kèm lý do. |
| [`ErrorFiles.java`](#errorfilesjava) | Bean | Nơi cất các `ErrorFile`, mỗi lần chạy có một file. |
| [`Importer.java`](#importerjava) | Bean | Đọc nguồn theo từng đợt và ghi vào đồ thị. |
| [`Mapping.java`](#mappingjava) | Record | Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào. |
| [`RowWriter.java`](#rowwriterjava) | Lớp | Biến từng dòng của nguồn thành đỉnh và cạnh, theo ánh xạ và theo schema ở thời điểm ghi. |
| [`Splitter.java`](#splitterjava) | Lớp | Chia một đợt dòng thành nhiều phần ghi được cùng lúc. |

## `ErrorFile.java`

*Lớp, 139 dòng, `ingest/load/ErrorFile.java`.*

Những dòng không nhập được của một lần chạy, kèm lý do. Là file CSV có đủ các cột của nguồn, nên sửa ngay trong đó rồi nhập lại được. Kích thước file nằm trong chỗ đánh dấu ở đồ thị, vì vậy chạy lại một đợt không làm một dòng xuất hiện hai lần.

Một file một triệu dòng, 30 dòng sai. Thay vì bỏ cả file, nhập phần đúng và ghi 30 dòng sai ra đây kèm lý do. Người dùng mở bằng Excel, sửa ngay, rồi nhập lại chính file đó.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Đọc ghi file: `FileChannel` (đọc ghi file ở mức thấp, ép được dữ liệu xuống đĩa).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file), `StandardOpenOption` (lựa chọn khi mở file).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`CsvWriter`](dinh-dang.md#csvwriterjava), [`Format`](dinh-dang.md#formatjava), [`Format.Kind`](dinh-dang.md#formatjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 26
public final class ErrorFile implements AutoCloseable {
    public static final String PLACE = "~dòng";
    public static final String PROBLEM = "~lỗi";
    private static final Format FORMAT = new Format(Kind.CSV, null, null, true, true, null);

    private final Path path;
    private final List<String> columns;
    private FileChannel channel;

    /** @param columns các cột của nguồn, null nếu mỗi dòng có những cột khác nhau */
    ErrorFile(Path path, List<String> columns) {
        this.path = path;
        this.columns = columns;
    }
```

- **Dòng 26.** `implements`: `AutoCloseable`.
- **Dòng 27.** `public static final String PLACE = "~dòng";`: Dấu ngã đứng đầu để gần như không trùng tên cột thật.
- **Dòng 29.** `FORMAT`: [`Format`](dinh-dang.md#formatjava). Cách viết dữ liệu trong một file hoặc trong một tin Kafka. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 31.** `path`: đường dẫn tới một file. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 32.** `columns`: danh sách có thứ tự.
- **Dòng 33.** `channel`: đọc ghi file ở mức thấp, ép được dữ liệu xuống đĩa.
- **Dòng 37.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ErrorFile.cut`

Bỏ mọi thứ từ vị trí này trở đi.

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 42
static void cut(Path path, long size) {
    try {
        if (size == 0) {
            Files.deleteIfExists(path);
        } else if (Files.exists(path)) {
            try (FileChannel file = FileChannel.open(path, StandardOpenOption.WRITE)) {
                file.truncate(size);
            }
        }
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 45.** `deleteIfExists` của `Files`: xóa file nếu có.
- **Dòng 46.** `exists` của `Files`: có file này không.
- **Dòng 47.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 51.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `ErrorFile.write`

Viết tiếp từ vị trí này, bỏ mọi thứ đang có phía sau. Trả về kích thước mới. Gọi lại với cùng dữ liệu thì ra cùng một file.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite).*

```java 60
long write(long at, List<SourceRow> rows) {
    if (rows.isEmpty()) {
        return at;
    }
    StringBuilder text = new StringBuilder();
    if (at == 0) {
        text.append(CsvWriter.BOM)
                .append(CsvWriter.line(line(PLACE, PROBLEM, columns == null ? List.of(SourceRow.RAW) : columns)));
    }
    for (SourceRow sourceRow : rows) {
        text.append(CsvWriter.line(line(sourceRow.place(), sourceRow.problem(), cells(sourceRow))));
    }
    ByteBuffer bytes = ByteBuffer.wrap(text.toString().getBytes(StandardCharsets.UTF_8));
    try {
        if (channel == null) {
            channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        }
        channel.truncate(at);
        channel.position(at);
        while (bytes.hasRemaining()) {
            channel.write(bytes);
        }
        return channel.position();
    } catch (IOException e) {
        throw new UncheckedIOException("Không ghi được file các dòng hỏng", e);
    }
}
```

- **Dòng 67.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần. `of` của `List`: danh sách ghi sẵn, không sửa được. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 69.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 72.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí. `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.
- **Dòng 77.** `channel.truncate(at);`: Trước khi viết, cắt bỏ mọi thứ sau vị trí `at`. Lần trước sập máy giữa chừng thì phần viết dở biến mất. Làm lại bao nhiêu lần cũng ra một file, tính chất này tên là *idempotent*.
- **Dòng 79.** `while (bytes.hasRemaining()) {`: `write` có quyền ghi ít hơn mình đưa. Phải lặp tới hết.

### `ErrorFile.cells`

*Ai gọi: [`ErrorFile.write`](#errorfilewrite).*

```java 88
private List<Object> cells(SourceRow sourceRow) {
    if (columns != null) {
        return columns.stream().map(sourceRow.values()::get).toList();
    }
    return List.of(
            sourceRow.values().containsKey(SourceRow.RAW)
                    ? sourceRow.values().get(SourceRow.RAW)
                    : SourceRow.text(sourceRow.values()));
}
```

- **Dòng 90.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 95.** [`SourceRow.text`](dinh-dang.md#sourcerowtext): Dạng chữ của một ô.

### `ErrorFile.line`

*Ai gọi: [`ErrorFile.write`](#errorfilewrite).*

```java 98
private static List<Object> line(String place, String problem, List<?> cells) {
    List<Object> line = new ArrayList<>(List.of(place, problem));
    line.addAll(cells);
    return line;
}
```

### `ErrorFile.read`

Đọc `limit` dòng đầu.

*Ai gọi: [`ImportController.errors`](viec-nhap.md#importcontrollererrors), [`ErrorFile.places`](#errorfileplaces). Kiểm thử gọi thẳng: `ImporterTest`, `LiveImportsTest`.*

```java 105
public static List<SourceRow> read(Path path, long limit) {
    if (!Files.exists(path)) {
        return List.of();
    }
    List<SourceRow> rows = new ArrayList<>();
    try (RowReader reader = FORMAT.read(Files.newInputStream(path), 0, 0, limit)) {
        for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
            rows.add(sourceRow);
        }
        return rows;
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 110.** [`Format.read`](dinh-dang.md#formatread): Đọc các dòng từ sau dòng thứ `from` tới hết dòng thứ `to`.
- **Dòng 111.** [`RowReader.next`](dinh-dang.md#rowreaderjava): Dòng kế tiếp.

### `ErrorFile.places`

Chỗ của những dòng đã hỏng.

Dòng nào hỏng ở lượt ghi đỉnh thì lượt ghi cạnh cũng bỏ qua, để không đếm hỏng hai lần.

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 121
static Set<String> places(Path path) {
    Set<String> places = new HashSet<>();
    for (SourceRow sourceRow : read(path, Long.MAX_VALUE)) {
        places.add((String) sourceRow.values().get(PLACE));
    }
    return places;
}
```

- **Dòng 123.** [`ErrorFile.read`](#errorfileread): Đọc `limit` dòng đầu.

### `ErrorFile.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`.*

```java 129
@Override
public void close() {
    try {
        if (channel != null) {
            channel.close();
        }
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 129.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `ErrorFiles.java`

*Bean, 31 dòng, `ingest/load/ErrorFiles.java`.*

Nơi cất các `ErrorFile`, mỗi lần chạy có một file.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).

### Khai báo

```java 11
@Component
public class ErrorFiles {
    private final Path directory;
```

- **Dòng 11.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 13.** `directory`: đường dẫn tới một file.

### `ErrorFiles (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 15
ErrorFiles(@Value("${graph.ingest.directory:./data/ingest}") Path root) throws IOException {
    this.directory =
            Files.createDirectories(root.toAbsolutePath().normalize().resolve("errors"));
}
```

- **Dòng 15.** [`@Value`](../annotation.md#value) trên `root`: Lấy cài đặt `graph.ingest.directory`, không đặt thì lấy `./data/ingest`.
- **Dòng 17.** `root.toAbsolutePath().normalize()`: Đổi `./data/ingest` thành đường dẫn đầy đủ một lần lúc khởi động. Về sau thư mục hiện tại có đổi cũng không ảnh hưởng. `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi. `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này. `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `ErrorFiles.of`

*Ai gọi: [`ImportRunService.errors`](viec-nhap.md#importrunserviceerrors), [`ErrorFiles.delete`](#errorfilesdelete), [`Importer.Run`](#importerrun-tạo). Kiểm thử gọi thẳng: `ImporterTest`, `IngestApiTest`, `LiveImportsTest`, `Sheets`.*

```java 20
public Path of(long run) {
    return directory.resolve(run + ".csv");
}
```

### `ErrorFiles.delete`

*Ai gọi: [`ImportRunService.afterRunsDeleted`](viec-nhap.md#importrunserviceafterrunsdeleted).*

```java 24
public void delete(long run) {
    try {
        Files.deleteIfExists(of(run));
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

## `Importer.java`

*Bean, 454 dòng, `ingest/load/Importer.java`.*

Đọc nguồn theo từng đợt và ghi vào đồ thị. Mỗi đợt là một giao dịch gồm cả dữ liệu lẫn chỗ đã đọc tới, nên dừng ở bất cứ đâu, kể cả khi mất điện, chạy tiếp cũng không thiếu và không ghi hai lần.

**Lớp quan trọng nhất của module.** Đọc nguồn theo từng đợt và ghi vào đồ thị.

Bài toán khó: đang nhập dòng 700.000 trên một triệu thì mất điện. Bật máy lên phải làm tiếp, không thiếu dòng nào, không dòng nào vào hai lần. Lời giải là **ghi dữ liệu và ghi "đã đọc tới đâu" trong cùng một giao dịch**:

```text
Một đợt = một giao dịch
  ├─ ghi 1000 đỉnh
  └─ ghi mảnh giấy nhớ: "việc 5: đã đọc tới dòng 700.000"

Mất điện trước khi chốt: cả hai cùng không có. Đọc lại đợt đó.
Mất điện sau khi chốt:   cả hai cùng có. Đọc tiếp từ dòng 700.001.
```

Không có trường hợp thứ ba. Mảnh giấy nhớ là `note`, nằm trong chính RocksDB của đồ thị. Để nó ở SQL thì hai nơi không thể chốt cùng lúc.

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `IdentityHashMap` (bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng), `UUID` (mã ngẫu nhiên không trùng).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`GraphWriteSession`](../graphdata/hop-dong.md#graphwritesessionjava), [`Source`](noi-nguon.md#sourcejava), [`Source.Part`](noi-nguon.md#sourcejava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 30
@Component
public class Importer {
    /** Mỗi luồng ghi ngần này dòng một lần. */
    private static final int ROWS = 1000;
    /** Chừa lại một nửa số nhân cho người đang dùng. */
    private static final int MOST_THREADS = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);

    private static final int CAREFUL = 8;
    /** Một đợt không chứa quá ngần này chữ, để các dòng dài không làm đầy bộ nhớ. */
    private static final long LETTERS = 16_000_000;

    private static final JsonMapper JSON = JsonMapper.builder().build();
```

- **Dòng 30.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 35.** `private static final int MOST_THREADS`: Một nửa số nhân, ít nhất 1, nhiều nhất 8. Đang nhập dữ liệu thì người khác vẫn phải dùng được đồ thị. `clamp` của `Math`: ép số vào giữa hai mốc. `availableProcessors` của `Runtime`: số lõi của máy.
- **Dòng 39.** `private static final long LETTERS = 16_000_000;`: Đếm dòng chưa đủ: 1000 dòng, mỗi dòng một bài viết dài thì vẫn đầy bộ nhớ.
- **Dòng 41.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 408.** `graphs`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.
- **Dòng 409.** `datasources`: [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu.
- **Dòng 410.** `files`: [`ErrorFiles`](#errorfilesjava). Nơi cất các `ErrorFile`, mỗi lần chạy có một file.
- **Dòng 412.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `Importer.Pass`

Một lượt đọc qua nguồn. Cạnh chỉ nối được những đỉnh đã có, mà đỉnh có thể nằm ở dòng phía sau, nên phải đọc hai lượt: lượt đầu ghi đỉnh, lượt sau ghi cạnh.

```java 47
enum Pass {
    VERTICES,
    EDGES,
    /** Nguồn không quay lại được thì ghi cả hai trong một lượt. */
    BOTH
}
```

- **Dòng 47.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Importer.State`

Đã nhập tới đâu, cất ngay trong đồ thị.

- `source`: cấu hình của nguồn; đổi nguồn thì chỗ đánh dấu cũ không còn nghĩa
- `attempt`: mỗi lần bắt đầu chạy có một mã mới, để lần chạy cũ còn sót lại biết mình đã bị thay
- `from`: chỗ bắt đầu của lần chạy này
- `to`: chỗ lượt đầu đã đọc tới; lượt sau dừng đúng ở đó
- `at`: đã đọc tới đâu trong lượt hiện tại, null là nguồn không đánh dấu được hoặc chưa đọc gì
- `seen`: số dòng đã đọc trong lượt hiện tại
- `errors`: kích thước của file các dòng hỏng

Mảnh giấy nhớ. Lưu dưới dạng JSON, và là `record` nên hai bản giống hệt nhau thì `equals` đúng, điều mà [`Importer.checkMine`](#importercheckmine) dựa vào.

```java 65
public record State(
        long run,
        String source,
        String attempt,
        Pass pass,
        String from,
        String to,
        String at,
        long seen,
        long read,
        long failed,
        long vertices,
        long edges,
        long errors,
        boolean done) {
```

- **Dòng 65.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 68.** `String attempt`: Mã ngẫu nhiên của mỗi lần bắt đầu. Hai máy chủ cùng tưởng mình đang làm việc này thì mã chỉ khớp với một bên.

### `Importer.State.fresh`

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin).*

```java 80
static State fresh(long run, String source, Pass pass, String from) {
    return new State(run, source, null, pass, from, null, from, 0, 0, 0, 0, 0, 0, false);
}
```

### `Importer.State.handOver`

Lần chạy khác nối tiếp phần còn dở, đếm lại từ không.

Lần trước hỏng, lần này là một lần chạy mới của cùng việc: chỗ đọc giữ nguyên, số đếm về 0 vì hiển thị cho lần chạy mới.

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin).*

```java 85
State handOver(long run) {
    return new State(run, source, null, pass, from, to, at, seen, 0, 0, 0, 0, 0, false);
}
```

### `Importer.State.by`

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin).*

```java 89
State by(String attempt) {
    return new State(
            run, source, attempt, pass, from, to, at, seen, read, failed, vertices, edges, errors, done);
}
```

### `Importer.State.at`

*Ai gọi: [`Importer.Run.pass`](#importerrunpass).*

```java 94
State at(String position) {
    return new State(
            run, source, attempt, pass, from, to, position, seen, read, failed, vertices, edges, errors, done);
}
```

### `Importer.State.after`

Sau khi ghi thêm một đợt.

- `position`: đã đọc tới đâu
- `rows`: số dòng của đợt này
- `firstPass`: lượt sau đọc lại đúng những dòng cũ, nên số dòng đã đọc chỉ tính ở lượt đầu

*Ai gọi: [`Importer.Run.write`](#importerrunwrite).*

```java 106
State after(
        String position, int rows, boolean firstPass, int failedRows, List<Written> written, long errorSize) {
    return new State(
            run,
            source,
            attempt,
            pass,
            from,
            to,
            position,
            seen + rows,
            read + (firstPass ? rows : 0),
            failed + failedRows,
            vertices + written.stream().mapToLong(Written::vertices).sum(),
            edges + written.stream().mapToLong(Written::edges).sum(),
            errorSize,
            false);
}
```

- **Dòng 119.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `Importer.State.then`

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 125
State then(Pass pass) {
    return new State(
            run, source, attempt, pass, from, at, from, 0, read, failed, vertices, edges, errors, false);
}
```

- **Dòng 126.** `return new State(`: Sang lượt cạnh: quay về chỗ bắt đầu (`from`) và ghi chỗ phải dừng là nơi lượt đỉnh vừa dừng (`at`). File có thêm dòng mới trong lúc đó thì để lần sau.

### `Importer.State.finished`

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 130
State finished() {
    return new State(
            run,
            source,
            attempt,
            pass,
            from,
            to,
            to == null ? at : to,
            seen,
            read,
            failed,
            vertices,
            edges,
            errors,
            true);
}
```

### `Importer.Work`

Một việc cần nhập.

- `id`: chỗ đã đọc tới được cất theo số này, nên lần chạy sau của cùng một việc biết lần trước dừng ở đâu
- `mapping`: `Mapping` dạng JSON
- `onlyNew`: chỉ đọc phần mới thêm từ lần trước
- `live`: đọc mãi, có dữ liệu mới là ghi ngay

```java 157
public record Work(long id, Graph graph, Datasource source, String mapping, boolean onlyNew, boolean live) {}
```

### `Importer.Progress`

Được gọi sau mỗi đợt. Ném lỗi ra từ đây thì việc nhập dừng lại, dữ liệu đã ghi vẫn đúng.

```java 160
public interface Progress {
    void report(State state, int percent);
}
```

- **Dòng 160.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 161.** `report`. Người làm: [`LiveImports.LiveProgress.report`](viec-nhap.md#liveimportsliveprogressreport). Ai gọi: [`Importer.Run.run`](#importerrunrun), [`Importer.Run.pass`](#importerrunpass).

### `Importer.Written`

- `problems`: dòng hỏng → vì sao

```java 165
private record Written(long vertices, long edges, Map<SourceRow, String> problems) {}
```

### `Importer.Run`

Những gì một lần chạy cần biết.

```java 168
private final class Run {
    private final Graph graph;
    private final Work work;
    private final Mapping mapping;
    private final Path errorPath;
    private final Progress progress;
    private State state;
    /** Các dòng đã hỏng ở lượt đầu, lượt sau không thử lại. */
    private Set<String> broken = Set.of();
    /**
     * Đợt sắp tới chia cho mấy luồng. Bắt đầu từ một rồi tăng gấp đôi, để ánh xạ sai thì biết ngay từ đợt nhỏ đầu
     * tiên.
     */
    private int threads = 1;
    /** Còn ngần này đợt phải coi hai dòng cùng trỏ tới một đỉnh là đụng nhau, vì vừa gặp những đỉnh chưa có. */
    private int careful;
    /** Số dòng hỏng tính từ lúc bắt đầu chạy. Việc chạy suốt thì đếm lại mỗi khi có dòng tốt. */
    private long failures;
```

- **Dòng 169.** `graph`: [`Graph`](../catalog/hop-dong.md#graphjava).
- **Dòng 171.** `mapping`: [`Mapping`](#mappingjava). Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào.
- **Dòng 172.** `errorPath`: đường dẫn tới một file.
- **Dòng 176.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 181.** `private int threads = 1;`: Bắt đầu nhỏ. Ánh xạ sai thì biết ngay sau 1000 dòng, không phải sau 8000.

### `Importer.Run (tạo)`

*Ai gọi: [`Importer.run`](#importerrun).*

```java 187
Run(Work work, long run, Progress progress) {
    this.work = work;
    this.graph = work.graph();
    this.mapping = datasources.read(work.mapping(), Mapping.class);
    this.errorPath = files.of(run);
    this.progress = progress;
}
```

- **Dòng 190.** [`DatasourceService.read`](nguon-khai-bao.md#datasourceserviceread): Đọc lại JSON do chính miền này đã lưu.

### `Importer.Run.run`

*Ai gọi: [`Importer.run`](#importerrun).*

```java 195
void run(long run) {
    Datasource source = work.source();
    List<Pass> passes = passes(source.type());
    begin(source, run, passes);
    // Những dòng viết ra file rồi mà giao dịch chưa chốt thì bỏ đi, vì sắp được đọc lại.
    ErrorFile.cut(errorPath, state.errors());
    for (int i = passes.indexOf(state.pass()); i < passes.size() && !state.done(); i++) {
        boolean second = i > 0;
        if (state.pass() != passes.get(i)) {
            mark(state.then(passes.get(i)));
        }
        // Chỗ của dòng chỉ đáng tin khi nguồn có thứ tự.
        if (second && state.to() != null) {
            broken = ErrorFile.places(errorPath);
        }
        if (!second || state.read() > 0 || state.to() != null) {
            pass(source, i, passes.size());
        }
    }
    if (!state.done()) {
        mark(state.finished());
    }
    progress.report(state, 100);
}
```

- **Dòng 198.** [`Importer.Run.begin`](#importerrunbegin): Xem lần trước dừng ở đâu rồi quyết định bắt đầu từ đâu.
- **Dòng 200.** `ErrorFile.cut(errorPath, state.errors());`: File dòng hỏng nằm ngoài giao dịch, nên cắt về đúng kích thước ghi trong giấy nhớ.
- **Dòng 201.** Chạy tiếp thì bắt đầu ngay từ lượt đang dở.
- **Dòng 204.** [`Importer.Run.mark`](#importerrunmark): Đổi lượt hoặc báo xong.
- **Dòng 208.** [`ErrorFile.places`](#errorfileplaces): Chỗ của những dòng đã hỏng.

### `Importer.Run.passes`

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 220
private List<Pass> passes(Source.Type type) {
    if (type == Source.Type.KAFKA) {
        return List.of(Pass.BOTH);
    }
    if (mapping.vertices().isEmpty()) {
        return List.of(Pass.EDGES);
    }
    return mapping.edges().isEmpty() ? List.of(Pass.VERTICES) : List.of(Pass.VERTICES, Pass.EDGES);
}
```

- **Dòng 221.** `if (type == Source.Type.KAFKA) {`: Kafka chảy mãi, không có "hết lượt một" để quay lại lượt hai.

### `Importer.Run.begin`

Xem lần trước dừng ở đâu rồi quyết định bắt đầu từ đâu.

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 231
private void begin(Datasource source, long run, List<Pass> passes) {
    String identity = source.id() + " " + source.config();
    state = graphs.write(graph, editor -> {
        // Schema có thể đã đổi từ lúc lưu, và người chạy có thể không được thấy hết các loại.
        mapping.validate(editor.schema());
        State old = parse(editor.holdNote(note()));
        if (old != null && (!old.source().equals(identity) || !passes.contains(old.pass()))) {
            old = null;
        }
        State next;
        if (old == null) {
            next = State.fresh(run, identity, passes.getFirst(), null);
        } else if (old.run() == run) {
            next = old;
        } else if (!work.onlyNew() && !work.live()) {
            next = State.fresh(run, identity, passes.getFirst(), null);
        } else {
            next = old.done() ? State.fresh(run, identity, passes.getFirst(), old.at()) : old.handOver(run);
        }
        if (!next.done() && next.at() == null && (next.seen() > 0 || next.pass() != passes.getFirst())) {
            check(
                    !mapping.adds(editor.schema()),
                    "Nguồn này không có khóa để đánh dấu chỗ đang đọc, mà ánh xạ có cộng dồn hoặc "
                            + "tự sinh ID, nên chạy lại sẽ "
                            + "tính hai lần những dòng đã nhập. Hãy chọn cột đánh dấu cho nguồn, "
                            + "hoặc bắt đầu một lần chạy mới");
            next = State.fresh(run, identity, passes.getFirst(), null);
        }
        next = next.by(UUID.randomUUID().toString());
        editor.note(note(), JSON.writeValueAsString(next));
        return next;
    });
}
```

- **Dòng 232.** `String identity = source.id() + " " + source.config();`: Đổi sang file khác thì "dòng 5000" cũ chẳng còn nghĩa gì.
- **Dòng 233.** [`GraphDataService.write`](../graphdata/hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 235.** [`Mapping.validate`](#mappingvalidate): Báo lỗi nếu ánh xạ không khớp với schema. [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 236.** [`GraphWriteSession.holdNote`](../graphdata/hop-dong.md#graphwritesessionjava): Đọc một ghi chú và giữ nó tới hết giao dịch, không ai khác đổi được.
- **Dòng 242.** `getFirst` của `List`: phần tử đầu.
- **Dòng 243.** `} else if (old.run() == run) {`: Cùng lần chạy, tức là tác vụ được chạy lại sau khi máy sập: tiếp tục.
- **Dòng 248.** "Chỉ lấy phần mới": lần trước xong thì bắt đầu từ chỗ nó dừng, lần trước dở thì làm nốt.
- **Dòng 251.** `check(`: Nguồn không đánh dấu được chỗ đọc thì phải đọc lại từ đầu. Với ánh xạ kiểu "cộng dồn", đọc lại là cộng hai lần. Từ chối còn hơn cho ra số sai.
- **Dòng 252.** [`Mapping.adds`](#mappingadds): Nhập cùng một dòng hai lần thì ra kết quả khác với nhập một lần.
- **Dòng 259.** `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.
- **Dòng 260.** [`GraphWriteSession.note`](../graphdata/hop-dong.md#graphwritesessionjava): Lưu một ghi chú nhỏ cùng lúc với dữ liệu: dữ liệu ghi được thì ghi chú cũng ghi được, và ngược lại. `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `Importer.Run.pass`

*Ai gọi: [`Importer.Run.run`](#importerrunrun).*

```java 265
private void pass(Datasource source, int index, int passes) {
    Part part = new Part(state.at(), state.to(), work.live(), "import-" + work.id());
    try (RowReader reader = datasources.open(source, part)) {
        if (reader.columns() != null) {
            mapping.validateColumns(reader.columns());
        }
        // Nguồn "chỉ lấy tin mới" bắt đầu ở đâu là tùy lúc mở, nên phải nhớ ngay cả khi chưa có dòng nào.
        if (state.at() == null && reader.position() != null) {
            mark(state.at(reader.position()));
        }
        ErrorFile errors = new ErrorFile(errorPath, reader.columns());
        try (errors) {
            while (true) {
                List<SourceRow> rows = take(reader, ROWS * threads);
                if (!rows.isEmpty()) {
                    write(rows, reader.position(), errors);
                    reader.written();
                }
                progress.report(state, percent(reader.percent(), index, passes));
                check(
                        failures <= mapping.maxErrors(),
                        "Dừng lại vì đã có %d dòng hỏng, quá mức cho phép là %d",
                        failures,
                        mapping.maxErrors());
                if (rows.isEmpty() && !work.live()) {
                    return;
                }
            }
        }
    }
}
```

- **Dòng 267.** [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen): Mở nguồn để đọc, với quyền của người hiện tại.
- **Dòng 268.** `if (reader.columns() != null) {`: File thiếu cột thì báo ngay, không đợi tới lúc mọi dòng đều hỏng.
- **Dòng 269.** [`Mapping.validateColumns`](#mappingvalidatecolumns): Báo lỗi nếu nguồn thiếu cột mà ánh xạ cần.
- **Dòng 272.** [`RowReader.position`](dinh-dang.md#rowreaderjava): Chỗ ngay sau dòng vừa trả về.
- **Dòng 281.** `reader.written();`: Chỉ gọi sau khi giao dịch đã chốt.
- **Dòng 283.** [`RowReader.percent`](dinh-dang.md#rowreaderpercent): Đã đọc được khoảng bao nhiêu phần trăm, hoặc -1 nếu không biết.
- **Dòng 284.** `check(`: Chọn nhầm cột thì cả triệu dòng đều hỏng. Dừng sớm để người dùng sửa.

### `Importer.Run.write`

*Ai gọi: [`Importer.Run.pass`](#importerrunpass).*

```java 297
private void write(List<SourceRow> rows, String position, ErrorFile errors) {
    State before = state;
    int[] tries = new int[1];
    state = graphs.write(graph, editor -> {
        checkMine(before, parse(editor.holdNote(note())));
        List<Written> written = writeParts(editor, before, rows, tries[0]++);
        List<SourceRow> failed = failedRows(rows, written);
        // Giao dịch có thể chạy lại, nhưng lần nào cũng viết cùng nội dung vào cùng một chỗ của file.
        long errorSize = errors.write(before.errors(), failed);
        State next = before.after(position, rows.size(), first(), failed.size(), written, errorSize);
        editor.note(note(), JSON.writeValueAsString(next));
        return next;
    });
    careful = tries[0] > 1 ? CAREFUL : Math.max(0, careful - 1);
    threads = tries[0] > 2 ? 1 : Math.min(threads * 2, MOST_THREADS);
    long failed = state.failed() - before.failed();
    failures = work.live() && failed < rows.size() ? 0 : failures + failed;
}
```

- **Dòng 299.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 301.** `checkMine(before, parse(editor.holdNote(note())));`: `holdNote` vừa đọc vừa khóa giấy nhớ. Không còn đúng như mình ghi lần trước thì có người khác đã chen vào.
- **Dòng 302.** [`Importer.Run.writeParts`](#importerrunwriteparts): Phải làm lại thì có thể vì hai phần đụng nhau: lần thứ hai chia kỹ hơn, từ lần thứ ba thì chỉ dùng một luồng.
- **Dòng 303.** [`Importer.Run.failedRows`](#importerrunfailedrows): Các dòng không ghi được, theo đúng thứ tự trong nguồn, mỗi dòng kèm lý do.
- **Dòng 305.** [`ErrorFile.write`](#errorfilewrite): Viết tiếp từ vị trí này, bỏ mọi thứ đang có phía sau.
- **Dòng 306.** [`Importer.State.after`](#importerstateafter): Sau khi ghi thêm một đợt. [`Importer.Run.first`](#importerrunfirst): Đang ở lượt đọc đầu tiên.
- **Dòng 310.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 311.** Suôn sẻ thì gấp đôi, đụng nhau nhiều thì về một. Cách tự dò này giống cách mạng Internet chỉnh tốc độ gửi. `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 313.** Việc chạy suốt nhiều tháng thì tổng số dòng hỏng sớm muộn cũng quá mức. Chỉ dừng khi hỏng **liên tiếp**.

### `Importer.Run.writeParts`

Phải làm lại thì có thể vì hai phần đụng nhau: lần thứ hai chia kỹ hơn, từ lần thứ ba thì chỉ dùng một luồng.

- `tried`: giao dịch này đã phải làm lại mấy lần

*Ai gọi: [`Importer.Run.write`](#importerrunwrite).*

```java 321
private List<Written> writeParts(GraphWriteSession editor, State before, List<SourceRow> rows, int tried) {
    if (tried > 1) {
        return List.of(write(editor, rows));
    }
    Splitter splitter = new Splitter(
            mapping,
            editor.schema(),
            before.pass() != Pass.EDGES,
            before.pass() != Pass.VERTICES,
            tried > 0 || careful > 0);
    List<List<SourceRow>> parts = splitter.split(rows, threads);
    return parts.size() == 1 ? List.of(write(editor, rows)) : editor.together(parts, this::write);
}
```

- **Dòng 323.** [`Importer.Run.write`](#importerrunwrite-2): Mỗi dòng được hết hoặc không được gì; dòng hỏng không làm hỏng các dòng khác.
- **Dòng 332.** `editor.together(parts, this::write)`: Nhiều luồng cùng ghi vào **một** giao dịch, mỗi luồng một phần không đụng nhau.

### `Importer.Run.failedRows`

Các dòng không ghi được, theo đúng thứ tự trong nguồn, mỗi dòng kèm lý do.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite).*

```java 336
private static List<SourceRow> failedRows(List<SourceRow> rows, List<Written> written) {
    Map<SourceRow, String> problems = new IdentityHashMap<>();
    written.forEach(one -> problems.putAll(one.problems()));
    return rows.stream()
            .filter(problems::containsKey)
            .map(row -> new SourceRow(row.place(), row.values(), problems.get(row)))
            .toList();
}
```

- **Dòng 337.** `Map<SourceRow, String> problems = new IdentityHashMap<>();`: So theo đúng đối tượng, không theo nội dung: hai dòng giống hệt nhau vẫn là hai dòng.
- **Dòng 338.** `forEach` của `Iterable`: làm một việc với từng phần tử. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 340.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `Importer.Run.write (2)`

Mỗi dòng được hết hoặc không được gì; dòng hỏng không làm hỏng các dòng khác.

*Ai gọi: [`Importer.Run.writeParts`](#importerrunwriteparts).*

```java 346
private Written write(GraphWriteSession editor, List<SourceRow> rows) {
    RowWriter writer = new RowWriter(mapping, editor);
    Map<SourceRow, String> problems = new IdentityHashMap<>();
    long vertices = 0;
    long edges = 0;
    for (SourceRow sourceRow : rows) {
        if (!first() && (sourceRow.problem() != null || broken.contains(sourceRow.place()))) {
            continue;
        }
        int[] now = new int[2];
        String problem = sourceRow.problem() != null
                ? sourceRow.problem()
                : editor.attempt(() -> {
                    if (state.pass() != Pass.EDGES) {
                        now[0] = writer.vertices(sourceRow);
                    }
                    if (state.pass() != Pass.VERTICES) {
                        now[1] = writer.edges(sourceRow);
                    }
                    if (first() && now[0] + now[1] == 0) {
                        throw bad("Dòng này để trống khóa nên không tạo ra đỉnh hay cạnh nào");
                    }
                });
        if (problem != null) {
            problems.put(sourceRow, problem);
        } else {
            vertices += now[0];
            edges += now[1];
        }
    }
    return new Written(vertices, edges, problems);
}
```

- **Dòng 353.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 358.** `editor.attempt(() -> {`: Một dòng có hai đỉnh, đỉnh thứ hai sai thì đỉnh thứ nhất cũng phải rút lại. `attempt` đặt điểm quay lui cho từng dòng.
- **Dòng 360.** [`RowWriter.vertices`](#rowwritervertices): Ghi các đỉnh của dòng này, trả về số đỉnh.
- **Dòng 363.** [`RowWriter.edges`](#rowwriteredges): Ghi các cạnh của dòng này, trả về số cạnh.
- **Dòng 366.** Dòng không tạo ra gì là dấu hiệu sai, phải nói cho người dùng biết.

### `Importer.Run.first`

Đang ở lượt đọc đầu tiên.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite), [`Importer.Run.write`](#importerrunwrite-2).*

```java 380
private boolean first() {
    return state.pass() != Pass.EDGES || mapping.vertices().isEmpty();
}
```

### `Importer.Run.mark`

Đổi lượt hoặc báo xong.

*Ai gọi: [`Importer.Run.run`](#importerrunrun), [`Importer.Run.pass`](#importerrunpass).*

```java 385
private void mark(State next) {
    State before = state;
    state = graphs.write(graph, editor -> {
        checkMine(before, parse(editor.holdNote(note())));
        editor.note(note(), JSON.writeValueAsString(next));
        return next;
    });
}
```

### `Importer.Run.percent`

*Ai gọi: [`Importer.Run.pass`](#importerrunpass).*

```java 394
private int percent(int reader, int index, int passes) {
    // Lượt sau đọc đúng những dòng của lượt đầu, nên biết trước là có bao nhiêu.
    int now = reader;
    if (reader < 0 && index > 0) {
        now = (int) Math.min(100, state.seen() * 100 / Math.max(1, state.read()));
    }
    return now < 0 ? -1 : (index * 100 + now) / passes;
}
```

- **Dòng 400.** `return now < 0 ? -1 : (index * 100 + now) / passes;`: Hai lượt thì lượt đầu chạy 0–50 %, lượt sau 50–100 %.

### `Importer.Run.note`

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin), [`Importer.Run.write`](#importerrunwrite), [`Importer.Run.mark`](#importerrunmark).*

```java 403
private String note() {
    return "import:" + work.id();
}
```

### `Importer.run`

Chạy tới khi hết nguồn, hoặc chạy mãi. Gọi lại với cùng số hiệu lần chạy thì làm tiếp phần còn dở.

*Ai gọi: [`ImportRunner.run`](viec-nhap.md#importrunnerrun), [`LiveImports.attempt`](viec-nhap.md#liveimportsattempt). Kiểm thử gọi thẳng: `ImporterTest`, `SpeedCheck`.*

```java 419
public void run(Work work, long run, Progress progress) {
    new Run(work, run, progress).run(run);
}
```

- **Dòng 420.** `new Run(work, run, progress).run(run);`: Mọi trạng thái của một lần chạy nằm trong đối tượng riêng. [`Importer`](#importerjava) là một bean dùng chung cho mọi luồng nên không được giữ gì.

### `Importer.parse`

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin), [`Importer.Run.write`](#importerrunwrite), [`Importer.Run.mark`](#importerrunmark).*

```java 423
private static State parse(String note) {
    return note == null ? null : JSON.readValue(note, State.class);
}
```

- **Dòng 424.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `Importer.checkMine`

Ba câu báo lỗi cho ba chuyện khác nhau: đồ thị bị xóa sạch, việc này đã chạy lại ở nơi khác, hoặc có người vừa khôi phục bản sao lưu.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite), [`Importer.Run.mark`](#importerrunmark).*

```java 427
private static void checkMine(State mine, State now) {
    if (now == null) {
        throw conflict("Dữ liệu của đồ thị vừa bị xóa hoặc bị thay nên việc nhập dừng lại");
    }
    if (!mine.attempt().equals(now.attempt())) {
        throw conflict("Việc nhập này đã được chạy lại ở nơi khác");
    }
    if (!mine.equals(now)) {
        throw conflict("Dữ liệu của đồ thị vừa được khôi phục nên việc nhập dừng lại, hãy chạy tiếp từ chỗ đó");
    }
}
```

### `Importer.take`

*Ai gọi: [`Importer.Run.pass`](#importerrunpass).*

```java 439
private static List<SourceRow> take(RowReader reader, int most) {
    List<SourceRow> rows = new ArrayList<>();
    long letters = 0;
    while (rows.size() < most && letters < LETTERS) {
        SourceRow sourceRow = reader.next();
        if (sourceRow == null) {
            break;
        }
        rows.add(sourceRow);
        for (Object value : sourceRow.values().values()) {
            letters += value instanceof String text ? text.length() : 16;
        }
    }
    return rows;
}
```

- **Dòng 443.** [`RowReader.next`](dinh-dang.md#rowreaderjava): Dòng kế tiếp.
- **Dòng 449.** `letters += value instanceof String text ? text.length() : 16`: Ước lượng cho các kiểu khác. Không cần chính xác, chỉ cần không vượt xa. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `Importer.graphs`

```java 408
private final GraphDataService graphs;
```

### `Importer.datasources`

```java 409
private final DatasourceService datasources;
```

### `Importer.files`

```java 410
private final ErrorFiles files;
```

### `Importer.Importer`

```java 412
Importer(GraphDataService graphs, DatasourceService datasources, ErrorFiles files) {
    this.graphs = graphs;
    this.datasources = datasources;
    this.files = files;
}
```

## `Mapping.java`

*Record, 258 dòng, `ingest/load/Mapping.java`.*

Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào.

Bản khai "cột nào thành thuộc tính nào". Ví dụ file `chuyen_tien.csv` có cột `tu, den, so_tien`:

```json
{
  "vertices": [ {"label": "nguoi", "fields": {"ma": "tu"}},
                {"label": "nguoi", "fields": {"ma": "den"}} ],
  "edges":    [ {"label": "chuyen_tien", "source": ["tu"], "target": ["den"],
                 "fields": {"so_tien": "so_tien"}} ]
}
```

Một dòng `NG01, NG02, 500000` thành hai đỉnh và một cạnh.

- `nullValues`: những chữ được coi là không có giá trị, ngoài ô trống
- `dateFormat`: ngày giờ viết theo kiểu nào, ví dụ `dd/MM/yyyy`; để trống là `2026-01-31 08:00:00`
- `decimalComma`: số viết kiểu 1.234,5
- `listSeparator`: dấu ngăn các phần tử trong một ô có nhiều giá trị
- `values`: tên cột → chữ trong nguồn → chữ thay vào
- `maxErrors`: quá số dòng hỏng này thì dừng

**Mượn từ thư viện**

- Ngày giờ: `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu), `ResolverStyle` (chặt hay lỏng khi gặp ngày như 31/02).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Merge`](../graphdata/kieu.md#mergejava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 32
public record Mapping(
        List<VertexRule> vertices,
        List<EdgeRule> edges,
        List<String> nullValues,
        String dateFormat,
        boolean decimalComma,
        String listSeparator,
        Map<String, Map<String, String>> values,
        Integer maxErrors) {
    static final String EPOCH_SECONDS = "epoch_s";
    static final String EPOCH_MILLIS = "epoch_ms";
    private static final int MOST_RULES = 50;
    private static final int MOST_ERRORS = 100_000;
```

### `Mapping.reading`

Cùng ánh xạ, nhưng số và ngày trong nguồn viết theo kiểu này.

*Ai gọi: [`FileImportService.build`](tu-bang.md#fileimportservicebuild).*

```java 47
public Mapping reading(String dateFormat, boolean decimalComma) {
    return new Mapping(vertices, edges, nullValues, dateFormat, decimalComma, listSeparator, values, maxErrors);
}
```

### `Mapping.Existing`

Gặp đỉnh hoặc cạnh đã có thì làm gì.

```java 52
public enum Existing {
    /** Chỉ sửa những thuộc tính có trong ánh xạ và có giá trị. */
    MERGE,
    /** Thay toàn bộ thuộc tính. */
    REPLACE,
    /** Giữ nguyên. */
    KEEP
}
```

### `Mapping.Rule`

Phần chung của hai loại quy tắc.

```java 62
public sealed interface Rule {
    String label();

    /** Tên thuộc tính → tên cột. */
    Map<String, String> fields();

    Existing exists();

    /** Tên thuộc tính → cách gộp với giá trị đang có. Không nói thì là ghi đè. */
    Map<String, Merge> merges();
}
```

- **Dòng 62.** `sealed interface Rule`: Chỉ hai lớp được cài: [`Mapping.VertexRule`](#mappingjava) và [`Mapping.EdgeRule`](#mappingjava). Trình biên dịch biết là hết, không còn loại thứ ba.
- **Dòng 63.** `label`. Hiện chưa có chỗ nào gọi qua hợp đồng này.
- **Dòng 66.** `fields`. Ai gọi: [`Mapping.validate`](#mappingvalidate-2), [`Mapping.validateColumns`](#mappingvalidatecolumns), [`RowWriter.fields`](#rowwriterfields), [`Splitter.columns`](#splittercolumns).
- **Dòng 68.** `exists`. Ai gọi: [`Mapping.adds`](#mappingadds), [`RowWriter.ifExists`](#rowwriterifexists).
- **Dòng 71.** `merges`. Ai gọi: [`Mapping.validate`](#mappingvalidate-2), [`Mapping.adds`](#mappingadds).

### `Mapping.VertexRule`

- `id`: cột chứa ID, chỉ cần với loại đỉnh do người dùng đặt ID

```java 75
public record VertexRule(
        String label, String id, Map<String, String> fields, Existing exists, Map<String, Merge> merges)
        implements Rule {
```

- **Dòng 75.** `implements`: [`Rule`](#mappingjava) (Phần chung của hai loại quy tắc).

### `Mapping.VertexRule (tạo)`

*Ai gọi: [`PlanWriter.rule`](tu-bang.md#planwriterrule).*

```java 78
public VertexRule {
    id = id == null || id.isBlank() ? null : id;
    fields = fields == null ? Map.of() : fields;
    exists = exists == null ? Existing.MERGE : exists;
    merges = merges == null ? Map.of() : merges;
}
```

- **Dòng 79.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 80.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `Mapping.EdgeRule`

- `source`: các cột cho biết đỉnh nguồn: đủ các khóa chính theo thứ tự, hoặc cột chứa ID

```java 87
public record EdgeRule(
        String label,
        List<String> source,
        List<String> target,
        Map<String, String> fields,
        Existing exists,
        Map<String, Merge> merges)
        implements Rule {
```

- **Dòng 87.** `implements`: [`Rule`](#mappingjava) (Phần chung của hai loại quy tắc).

### `Mapping.EdgeRule (tạo)`

*Ai gọi: [`PlanWriter.mapVertex`](tu-bang.md#planwritermapvertex), [`PlanWriter.mapEdge`](tu-bang.md#planwritermapedge).*

```java 95
public EdgeRule {
    source = source == null ? List.of() : source;
    target = target == null ? List.of() : target;
    fields = fields == null ? Map.of() : fields;
    exists = exists == null ? Existing.MERGE : exists;
    merges = merges == null ? Map.of() : merges;
}
```

### `Mapping (tạo)`

Mọi trường được đưa về dạng không null ngay khi tạo. Đây là chỗ duy nhất phải nghĩ tới "người dùng bỏ trống ô này".

*Ai gọi: [`Mapping.reading`](#mappingreading), [`PlanWriter.mapping`](tu-bang.md#planwritermapping).*

```java 104
public Mapping {
    vertices = vertices == null ? List.of() : vertices;
    edges = edges == null ? List.of() : edges;
    nullValues = nullValues == null
            ? List.of()
            : nullValues.stream().map(String::strip).toList();
    dateFormat = dateFormat == null || dateFormat.isBlank() ? null : dateFormat.strip();
    listSeparator = listSeparator == null || listSeparator.isEmpty() ? "," : listSeparator;
    values = values == null ? Map.of() : values;
    maxErrors = maxErrors == null ? 500 : maxErrors;
}
```

- **Dòng 109.** `strip` của `String`: bỏ dấu cách ở hai đầu.

### `Mapping.rules`

*Ai gọi: [`Mapping.validateColumns`](#mappingvalidatecolumns), [`Mapping.adds`](#mappingadds).*

```java 116
private Stream<Rule> rules() {
    return Stream.concat(vertices.stream(), edges.stream());
}
```

- **Dòng 117.** `concat` của `Stream`: nối hai dòng phần tử.

### `Mapping.validate`

Báo lỗi nếu ánh xạ không khớp với schema.

*Ai gọi: [`ImportService.save`](viec-nhap.md#importservicesave), [`Importer.Run.begin`](#importerrunbegin). Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 121
public void validate(Schema schema) {
    check(!vertices.isEmpty() || !edges.isEmpty(), "Chưa khai báo loại đỉnh hay loại cạnh nào");
    check(vertices.size() + edges.size() <= MOST_RULES, "Mỗi việc nhập khai báo tối đa %d loại", MOST_RULES);
    check(maxErrors >= 0 && maxErrors <= MOST_ERRORS, "Số dòng hỏng cho phép phải từ 0 đến %,d", MOST_ERRORS);
    formatter(dateFormat);
    for (VertexRule rule : vertices) {
        VertexLabel label = schema.vertexLabel(rule.label());
        boolean custom = label.idStrategy() != IdStrategy.PRIMARY_KEY && label.idStrategy() != IdStrategy.AUTOMATIC;
        check(
                custom == (rule.id() != null),
                custom ? "Loại đỉnh '%s' cần một cột làm ID" : "Loại đỉnh '%s' tự đặt ID, không chọn cột làm ID",
                label.name());
        validate(rule, label, label.primaryKeys());
    }
    for (EdgeRule rule : edges) {
        EdgeLabel label = schema.edgeLabel(rule.label());
        check(
                label.edgelabelType() != EdgeLabel.Type.PARENT,
                "'%s' là loại cha, hãy chọn một loại con",
                label.name());
        validateEnd("nguồn", rule.source(), schema.vertexLabel(label.sourceLabel()), label);
        validateEnd("đích", rule.target(), schema.vertexLabel(label.targetLabel()), label);
        validate(rule, label, label.sortKeys());
    }
}
```

- **Dòng 122.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 125.** [`Mapping.formatter`](#mappingformatter): Null nếu không cần: ngày giờ viết theo kiểu mặc định, hoặc là một con số.
- **Dòng 128.** Chỉ loại đỉnh do người dùng tự đặt ID mới cần cột ID.
- **Dòng 138.** `label.edgelabelType() != EdgeLabel.Type.PARENT`: Loại cha chỉ để gom nhóm, không chứa cạnh.

### `Mapping.validate (2)`

*Ai gọi: [`Mapping.validate`](#mappingvalidate).*

```java 147
private static void validate(Rule rule, Label label, List<String> keys) {
    rule.fields().forEach((name, column) -> {
        check(label.property(name).isPresent(), "Loại '%s' không có thuộc tính '%s'", label.name(), name);
        check(
                column != null && !column.isBlank(),
                "Thuộc tính '%s' của loại '%s' chưa chọn cột",
                name,
                label.name());
    });
    for (Property property : label.properties()) {
        check(
                property.nullable() || rule.fields().containsKey(property.name()),
                "Loại '%s' bắt buộc có thuộc tính '%s', hãy chọn cột cho nó",
                label.name(),
                property.name());
    }
    rule.merges().forEach((name, merge) -> {
        check(
                rule.fields().containsKey(name),
                "Thuộc tính '%s' của loại '%s' có cách gộp mà chưa chọn cột",
                name,
                label.name());
        check(
                !keys.contains(name) || merge == Merge.OVERRIDE,
                "Thuộc tính '%s' của loại '%s' là khóa nên không gộp được",
                name,
                label.name());
        check(
                merge.fits(label.property(name).orElseThrow()),
                "Kiểu của thuộc tính '%s' (loại '%s') không gộp theo cách này được",
                name,
                label.name());
    });
}
```

- **Dòng 148.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. [`Mapping.Rule.fields`](#mappingrule): Tên thuộc tính → tên cột.
- **Dòng 149.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 158.** Thuộc tính bắt buộc mà quên chọn cột thì mọi dòng đều sẽ hỏng. Báo trước.
- **Dòng 163.** [`Mapping.Rule.merges`](#mappingrule): Tên thuộc tính → cách gộp với giá trị đang có.
- **Dòng 175.** [`Merge.fits`](../graphdata/kieu.md#mergefits): Cách gộp này có dùng được với thuộc tính này không. `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `Mapping.validateEnd`

*Ai gọi: [`Mapping.validate`](#mappingvalidate).*

```java 182
private static void validateEnd(String end, List<String> columns, VertexLabel vertex, EdgeLabel label) {
    int needed = Math.max(1, vertex.primaryKeys().size());
    check(
            columns.size() == needed && columns.stream().noneMatch(column -> column == null || column.isBlank()),
            "Loại cạnh '%s' cần %d cột để tìm đỉnh %s: %s",
            label.name(),
            needed,
            end,
            vertex.primaryKeys().isEmpty() ? "ID" : String.join(", ", vertex.primaryKeys()));
}
```

- **Dòng 185.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.
- **Dòng 190.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `Mapping.value`

Nội dung của một ô sau khi bỏ khoảng trắng và thay chữ, null nếu ô đó không có giá trị.

*Ai gọi: [`RowWriter.vertices`](#rowwritervertices), [`RowWriter.ends`](#rowwriterends), [`RowWriter.fields`](#rowwriterfields), [`Splitter.values`](#splittervalues).*

```java 194
Object value(String column, SourceRow sourceRow) {
    Object value = sourceRow.values().get(column);
    if (value instanceof String text) {
        String clean = text.strip();
        if (clean.isEmpty() || nullValues.contains(clean)) {
            return null;
        }
        value = clean;
    }
    Map<String, String> replaced = values.get(column);
    return replaced == null || value == null
            ? value
            : replaced.getOrDefault(SourceRow.text(value), SourceRow.text(value));
}
```

- **Dòng 198.** `if (clean.isEmpty() || nullValues.contains(clean)) {`: Nhiều hệ thống xuất chữ `NULL`, `N/A`, `-` cho ô trống.
- **Dòng 206.** Bảng thay chữ: `M` thành `Nam`. Không có trong bảng thì giữ nguyên. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `Mapping.validateColumns`

Báo lỗi nếu nguồn thiếu cột mà ánh xạ cần.

*Ai gọi: [`Importer.Run.pass`](#importerrunpass).*

```java 210
void validateColumns(List<String> columns) {
    Stream.concat(
                    rules().flatMap(rule -> rule.fields().values().stream()),
                    Stream.concat(
                            vertices.stream().map(VertexRule::id).filter(Objects::nonNull),
                            edges.stream()
                                    .flatMap(
                                            rule -> Stream.concat(rule.source().stream(), rule.target().stream()))))
            .forEach(column -> check(
                    columns.contains(column),
                    "Nguồn không có cột '%s'. Các cột đang có: %s",
                    column,
                    String.join(", ", columns)));
}
```

- **Dòng 212.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 214.** `nonNull` của `Objects`: khác null.
- **Dòng 218.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `Mapping.refers`

Quy tắc này chỉ cần đỉnh có mặt để nối tới, không ghi thêm gì vào đỉnh đã có. Đó là đỉnh ở đầu kia của một quan hệ. Loại có thời hạn sống thì không tính, vì ghi lại là gia hạn.

Dòng "An gọi cho Bình" chỉ cần đỉnh Bình **có mặt**, không sửa gì ở Bình. Nhận ra trường hợp này thì bỏ được rất nhiều lần ghi, và các luồng đỡ đụng nhau.

*Ai gọi: [`RowWriter.vertices`](#rowwritervertices), [`Splitter`](#splitter-tạo).*

```java 229
static boolean refers(VertexRule rule, VertexLabel label) {
    if (rule.exists() == Existing.REPLACE || label.idStrategy() == IdStrategy.AUTOMATIC || label.ttl() > 0) {
        return false;
    }
    return label.idStrategy() == IdStrategy.PRIMARY_KEY
            ? rule.fields().keySet().equals(Set.copyOf(label.primaryKeys()))
            : rule.fields().isEmpty();
}
```

- **Dòng 234.** `copyOf` của `Set`: chép ra một tập hợp không sửa được.

### `Mapping.adds`

Nhập cùng một dòng hai lần thì ra kết quả khác với nhập một lần.

Nhập lại cùng một dòng có làm số đổi không? Cộng dồn thì có. Tự sinh ID cũng có, vì mỗi lần là một đỉnh mới.

*Ai gọi: [`Importer.Run.begin`](#importerrunbegin).*

```java 239
boolean adds(Schema schema) {
    return rules().anyMatch(rule -> rule.exists() == Existing.MERGE
                    && rule.merges().values().stream().anyMatch(Merge::adds))
            || vertices.stream()
                    .anyMatch(rule -> schema.vertexLabel(rule.label()).idStrategy() == IdStrategy.AUTOMATIC);
}
```

- **Dòng 240.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 241.** [`Merge.adds`](../graphdata/kieu.md#mergeadds): Chạy lại lần nữa với cùng dữ liệu thì ra kết quả khác.

### `Mapping.formatter`

Null nếu không cần: ngày giờ viết theo kiểu mặc định, hoặc là một con số.

*Ai gọi: [`Mapping.validate`](#mappingvalidate), [`RowWriter`](#rowwriter-tạo).*

```java 247
static DateTimeFormatter formatter(String format) {
    if (format == null || format.equals(EPOCH_SECONDS) || format.equals(EPOCH_MILLIS)) {
        return null;
    }
    try {
        // Trong Java, 'y' cần thêm chữ chỉ trước hay sau công nguyên thì mới kiểm tra chặt được, còn 'u' thì không.
        return DateTimeFormatter.ofPattern(format.replace('y', 'u')).withResolverStyle(ResolverStyle.STRICT);
    } catch (IllegalArgumentException e) {
        throw bad("Kiểu ngày giờ '%s' không hợp lệ, ví dụ đúng: dd/MM/yyyy HH:mm", format);
    }
}
```

- **Dòng 253.** `format.replace('y', 'u')`: `STRICT` để 31/02 bị từ chối thay vì lặng lẽ thành 28/02. Trong chế độ chặt, `y` đòi thêm chữ "sau Công nguyên", còn `u` thì không.

## `RowWriter.java`

*Lớp, 237 dòng, `ingest/load/RowWriter.java`.*

Biến từng dòng của nguồn thành đỉnh và cạnh, theo ánh xạ và theo schema ở thời điểm ghi.

Biến một dòng thành đỉnh và cạnh. [`Importer`](#importerjava) lo "khi nào", lớp này lo "thành gì".

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Ngày giờ: `DateTimeException` (ngày giờ không hợp lệ), `Instant` (một thời điểm, không tùy múi giờ), `LocalDate` (ngày, không có giờ), `LocalDateTime` (ngày và giờ, không có múi giờ), `OffsetDateTime` (ngày giờ kèm độ lệch múi giờ), `ZoneId` (tên múi giờ), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu), `TemporalAccessor` (bất cứ thứ gì hỏi được năm, tháng, ngày).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).

**Dùng của dự án:** [`GraphWriteSession`](../graphdata/hop-dong.md#graphwritesessionjava), [`IfExists`](../graphdata/kieu.md#ifexistsjava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`Mapping.EdgeRule`](#mappingjava), [`Mapping.Existing`](#mappingjava), [`Mapping.Rule`](#mappingjava), [`Mapping.VertexRule`](#mappingjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 38
final class RowWriter {
    /** Giờ có kèm múi giờ, kiểu JSON hay dùng: 2026-01-31T08:00:00Z. */
    private static final Pattern WITH_ZONE = Pattern.compile("[^T]*+T.*(Z|[+-]\\d\\d:\\d\\d)");

    private final Mapping mapping;
    private final GraphWriteSession editor;
    private final Schema schema;
    private final DateTimeFormatter dates;
```

- **Dòng 40.** `Pattern.compile("[^T]*+T.*(Z|[+-]\\d\\d:\\d\\d)")`: `*+` là lượng từ không lùi lại. Không có dấu cộng, một chuỗi dài cố ý viết sai có thể làm biểu thức chạy rất lâu (*ReDoS*). `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 42.** `mapping`: [`Mapping`](#mappingjava). Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào.
- **Dòng 43.** `editor`: [`GraphWriteSession`](../graphdata/hop-dong.md#graphwritesessionjava). Sửa một đồ thị.
- **Dòng 44.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 45.** `dates`: đọc và viết ngày giờ theo mẫu.

### `RowWriter (tạo)`

*Ai gọi: [`Importer.Run.write`](#importerrunwrite-2).*

```java 47
RowWriter(Mapping mapping, GraphWriteSession editor) {
    this.mapping = mapping;
    this.editor = editor;
    this.schema = editor.schema();
    this.dates = Mapping.formatter(mapping.dateFormat());
}
```

- **Dòng 50.** [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 51.** [`Mapping.formatter`](#mappingformatter): Null nếu không cần: ngày giờ viết theo kiểu mặc định, hoặc là một con số.

### `RowWriter.vertices`

Ghi các đỉnh của dòng này, trả về số đỉnh. Dòng để trống khóa của loại nào thì không có đỉnh loại đó.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite-2).*

```java 55
int vertices(SourceRow sourceRow) {
    int count = 0;
    for (VertexRule rule : mapping.vertices()) {
        VertexLabel label = schema.vertexLabel(rule.label());
        Map<String, Object> values = fields(rule, label, sourceRow);
        Object id = rule.id() == null ? null : mapping.value(rule.id(), sourceRow);
        boolean blank = switch (label.idStrategy()) {
            case PRIMARY_KEY -> label.primaryKeys().stream().anyMatch(key -> values.get(key) == null);
            case AUTOMATIC -> values.isEmpty();
            case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> id == null;
        };
        if (blank) {
            continue;
        }
        count++;
        if (Mapping.refers(rule, label)
                && editor.vertex(editor.vertexId(
                                label.name(),
                                id != null
                                        ? List.of(id)
                                        : label.primaryKeys().stream()
                                                .map(values::get)
                                                .toList()))
                        != null) {
            continue;
        }
        if (rule.exists() == Existing.MERGE) {
            editor.mergeVertex(rule.label(), id, values, rule.merges());
        } else {
            editor.addVertex(rule.label(), id, values, ifExists(rule));
        }
    }
    return count;
}
```

- **Dòng 59.** [`RowWriter.fields`](#rowwriterfields): Những thuộc tính có giá trị.
- **Dòng 60.** [`Mapping.value`](#mappingvalue): Nội dung của một ô sau khi bỏ khoảng trắng và thay chữ, null nếu ô đó không có giá trị.
- **Dòng 61.** `boolean blank = switch (label.idStrategy()) {`: Mỗi cách đặt ID có một định nghĩa riêng cho "để trống". `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 66.** `if (blank) {`: Ô "mã công ty" trống nghĩa là người này không có công ty. Không phải lỗi.
- **Dòng 70.** [`Mapping.refers`](#mappingrefers): Quy tắc này chỉ cần đỉnh có mặt để nối tới, không ghi thêm gì vào đỉnh đã có.
- **Dòng 71.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. [`GraphReadSession.vertexId`](../graphdata/hop-dong.md#graphreadsessionjava): ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID.
- **Dòng 82.** [`GraphWriteSession.mergeVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Thêm đỉnh nếu chưa có.

### `RowWriter.edges`

Ghi các cạnh của dòng này, trả về số cạnh. Dòng để trống một đầu thì không có cạnh.

*Ai gọi: [`Importer.Run.write`](#importerrunwrite-2).*

```java 91
int edges(SourceRow sourceRow) {
    int count = 0;
    for (EdgeRule rule : mapping.edges()) {
        EdgeLabel label = schema.edgeLabel(rule.label());
        List<Object> sources = ends(rule.source(), schema.vertexLabel(label.sourceLabel()), sourceRow);
        List<Object> targets = ends(rule.target(), schema.vertexLabel(label.targetLabel()), sourceRow);
        if (sources.isEmpty() || targets.isEmpty()) {
            continue;
        }
        Map<String, Object> values = fields(rule, label, sourceRow);
        for (Object source : sources) {
            for (Object target : targets) {
                if (rule.exists() == Existing.MERGE) {
                    editor.mergeEdge(rule.label(), source, target, values, rule.merges());
                } else {
                    editor.addEdge(rule.label(), source, target, values, ifExists(rule));
                }
                count++;
            }
        }
    }
    return count;
}
```

- **Dòng 95.** [`RowWriter.ends`](#rowwriterends): ID các đỉnh ở một đầu cạnh.
- **Dòng 101.** `for (Object source : sources) {`: Một ô JSON chứa ba người nhận thì thành ba cạnh.
- **Dòng 104.** [`GraphWriteSession.mergeEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Như `mergeVertex`, với cạnh.

### `RowWriter.ifExists`

*Ai gọi: [`RowWriter.vertices`](#rowwritervertices), [`RowWriter.edges`](#rowwriteredges).*

```java 115
private static IfExists ifExists(Rule rule) {
    return rule.exists() == Existing.KEEP ? IfExists.KEEP : IfExists.REPLACE;
}
```

### `RowWriter.ends`

ID các đỉnh ở một đầu cạnh. Nguồn JSON có thể để cả danh sách trong một cột, khi đó mỗi phần tử là một cạnh.

*Ai gọi: [`RowWriter.edges`](#rowwriteredges).*

```java 120
private List<Object> ends(List<String> columns, VertexLabel label, SourceRow sourceRow) {
    if (columns.size() == 1 && mapping.value(columns.getFirst(), sourceRow) instanceof List<?> many) {
        return many.stream()
                .filter(Objects::nonNull)
                .map(one -> end(label, List.of(one)))
                .toList();
    }
    List<Object> keys = columns.stream()
            .map(column -> mapping.value(column, sourceRow))
            .filter(Objects::nonNull)
            .toList();
    return keys.size() < columns.size() ? List.of() : List.of(end(label, keys));
}
```

### `RowWriter.end`

*Ai gọi: [`RowWriter.ends`](#rowwriterends).*

```java 134
private Object end(VertexLabel label, List<?> keys) {
    if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
        return editor.vertexId(label.name(), keys);
    }
    List<Object> typed = new ArrayList<>();
    for (int i = 0; i < keys.size(); i++) {
        typed.add(convert(label.property(label.primaryKeys().get(i)).orElseThrow(), keys.get(i)));
    }
    return editor.vertexId(label.name(), typed);
}
```

- **Dòng 140.** Khóa kiểu số thì chữ `"007"` phải thành số 7 trước khi ghép ID, không thì tìm ra đỉnh khác.

### `RowWriter.fields`

Những thuộc tính có giá trị.

*Ai gọi: [`RowWriter.vertices`](#rowwritervertices), [`RowWriter.edges`](#rowwriteredges).*

```java 146
private Map<String, Object> fields(Rule rule, Label label, SourceRow sourceRow) {
    Map<String, Object> values = new HashMap<>();
    rule.fields().forEach((name, column) -> {
        Object raw = mapping.value(column, sourceRow);
        Property property = label.property(name)
                .orElseThrow(() -> bad("Loại '%s' không còn thuộc tính '%s'", label.name(), name));
        Object value = raw == null ? null : convert(property, raw);
        if (value != null) {
            values.put(name, value);
        }
    });
    return values;
}
```

- **Dòng 148.** [`Mapping.Rule.fields`](#mappingrule): Tên thuộc tính → tên cột.

### `RowWriter.convert`

*Ai gọi: [`RowWriter.end`](#rowwriterend), [`RowWriter.fields`](#rowwriterfields).*

```java 160
private Object convert(Property property, Object raw) {
    if (property.single()) {
        return convert(property.dataType(), raw);
    }
    List<Object> values = itemsOf(raw).stream()
            .filter(Objects::nonNull)
            .map(item -> convert(property.dataType(), item))
            .toList();
    return values.isEmpty() ? null : values;
}
```

- **Dòng 162.** [`RowWriter.convert`](#rowwriterconvert-2): Đưa về dạng mà miền đỉnh và cạnh nhận.
- **Dòng 164.** [`RowWriter.itemsOf`](#rowwriteritemsof): Các phần tử của một ô nhiều giá trị.

### `RowWriter.itemsOf`

Các phần tử của một ô nhiều giá trị. Ô chữ thì cắt theo dấu ngăn cách đã khai báo.

*Ai gọi: [`RowWriter.convert`](#rowwriterconvert).*

```java 172
private List<?> itemsOf(Object raw) {
    if (raw instanceof List<?> list) {
        return list;
    }
    if (raw instanceof String text) {
        return Arrays.stream(text.split(Pattern.quote(mapping.listSeparator())))
                .map(String::strip)
                .filter(item -> !item.isEmpty())
                .toList();
    }
    return List.of(raw);
}
```

- **Dòng 177.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách. `quote` của `Pattern`: coi các ký tự đặc biệt như chữ thường.

### `RowWriter.convert (2)`

Đưa về dạng mà miền đỉnh và cạnh nhận. Không đổi được thì để nguyên, miền đó sẽ báo lỗi.

*Ai gọi: [`RowWriter.convert`](#rowwriterconvert).*

```java 186
private Object convert(DataType type, Object raw) {
    return switch (type) {
        case TEXT -> SourceRow.text(raw);
        case DATE -> date(raw);
        case BOOLEAN ->
            raw instanceof Boolean
                    ? raw
                    : switch (SourceRow.text(raw).toLowerCase(Locale.ROOT)) {
                        case "true", "1", "yes", "y", "t", "có", "đúng" -> true;
                        case "false", "0", "no", "n", "f", "không", "sai" -> false;
                        default -> raw;
                    };
        case BYTE, INT, LONG, FLOAT, DOUBLE ->
            mapping.decimalComma() && raw instanceof String text
                    ? text.replace(".", "").replace(',', '.')
                    : raw;
        case UUID, BLOB -> raw;
    };
}
```

- **Dòng 188.** [`SourceRow.text`](dinh-dang.md#sourcerowtext): Dạng chữ của một ô.
- **Dòng 193.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 194.** `case "true", "1", "yes", "y", "t", "có", "đúng" -> true;`: Nhận cả cách viết tiếng Việt.
- **Dòng 200.** `text.replace(".", "").replace(',', '.')`: `1.234,5` thành `1234.5`. Chỉ làm khi người dùng đã chọn kiểu số này, vì `1.234` cũng có thể là một phẩy hai.

### `RowWriter.date`

*Ai gọi: [`RowWriter.convert`](#rowwriterconvert-2).*

```java 206
private Object date(Object raw) {
    boolean seconds = Mapping.EPOCH_SECONDS.equals(mapping.dateFormat());
    if (raw instanceof Number || seconds || Mapping.EPOCH_MILLIS.equals(mapping.dateFormat())) {
        try {
            long number = new BigDecimal(SourceRow.text(raw)).longValueExact();
            return LocalDateTime.ofInstant(
                    seconds ? Instant.ofEpochSecond(number) : Instant.ofEpochMilli(number), ZoneId.systemDefault());
        } catch (ArithmeticException | NumberFormatException | DateTimeException e) {
            throw bad("'%s' không phải là số giây hay số mili giây", raw);
        }
    }
    if (!(raw instanceof String text)) {
        return raw;
    }
    try {
        if (dates != null) {
            TemporalAccessor time = dates.parseBest(text, LocalDateTime::from, LocalDate::from);
            return time instanceof LocalDate day ? day.atStartOfDay() : time;
        }
        if (WITH_ZONE.matcher(text).matches()) {
            return OffsetDateTime.parse(text)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDateTime();
        }
        return text;
    } catch (DateTimeException e) {
        throw bad(
                "'%s' không có trong lịch, hoặc không viết theo kiểu ngày giờ %s",
                text, dates == null ? "có múi giờ" : mapping.dateFormat());
    }
}
```

- **Dòng 222.** `dates.parseBest(text, LocalDateTime::from, LocalDate::from)`: Thử đọc thành ngày có giờ, không được thì thành ngày.
- **Dòng 225.** `matches` của `Matcher`: cả đoạn có khớp mẫu không. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

## `Splitter.java`

*Lớp, 172 dòng, `ingest/load/Splitter.java`.*

Chia một đợt dòng thành nhiều phần ghi được cùng lúc. Những dòng sửa cùng một đỉnh hoặc cạnh luôn ở cùng một phần và giữ đúng thứ tự, nên kết quả giống hệt như ghi lần lượt từ trên xuống. Chỉ so chữ trong ô, nên có thể sót; sót thì kho dữ liệu thấy hai phần đụng nhau và báo lại.

Chia 8000 dòng cho 8 luồng. Bẫy: dòng 1 sửa An, dòng 5000 cũng sửa An. Đưa cho hai luồng thì ai ghi sau? Vì vậy những dòng đụng nhau phải ở **cùng một phần** và giữ thứ tự.

```text
dòng 1: An → Bình     ┐
dòng 2: Cúc → Dung    │   Dòng 1 và 3 cùng có Bình, nên một nhóm.
dòng 3: Bình → Em     ┘   Dòng 2 đứng riêng.
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`SourceRow`](dinh-dang.md#sourcerowjava), [`Mapping.EdgeRule`](#mappingjava), [`Mapping.Rule`](#mappingjava), [`Mapping.VertexRule`](#mappingjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 26
final class Splitter {
    /** Phần nhỏ hơn thế này thì chia ra cũng không nhanh hơn. */
    private static final int SMALLEST = 250;
```

- **Dòng 33.** `mapping`: [`Mapping`](#mappingjava). Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào.
- **Dòng 34.** `keys`: danh sách có thứ tự.

### `Splitter.Key`

Hai dòng có cùng giá trị ở những cột này là cùng sửa một thứ.

```java 31
private record Key(String what, List<String> columns) {}
```

### `Splitter (tạo)`

- `vertices`: đợt này có ghi đỉnh không
- `edges`: đợt này có ghi cạnh không
- `ends`: có coi hai dòng cùng trỏ tới một đỉnh là đụng nhau không. Đỉnh ấy thường có sẵn rồi, khi đó không cần

*Ai gọi: [`Importer.Run.writeParts`](#importerrunwriteparts). Kiểm thử gọi thẳng: `SplitterTest`.*

```java 41
Splitter(Mapping mapping, Schema schema, boolean vertices, boolean edges, boolean ends) {
    this.mapping = mapping;
    if (vertices) {
        for (VertexRule rule : mapping.vertices()) {
            VertexLabel label = schema.vertexLabel(rule.label());
            if (!ends && Mapping.refers(rule, label)) {
                continue;
            }
            add(
                    "đỉnh " + label.name(),
                    rule.id() == null ? columns(rule, label.primaryKeys()) : List.of(rule.id()));
            addUnique(rule, label);
        }
    }
    if (edges) {
        for (EdgeRule rule : mapping.edges()) {
            EdgeLabel label = schema.edgeLabel(rule.label());
            add(
                    "cạnh " + label.name(),
                    Stream.of(rule.source(), rule.target(), columns(rule, label.sortKeys()))
                            .flatMap(List::stream)
                            .toList());
            addUnique(rule, label);
            if (!vertices) {
                continue;
            }
            // Đỉnh ở đầu cạnh có thể do một dòng khác trong đợt này tạo ra, nên phải ghi sau dòng đó.
            add("đỉnh " + label.sourceLabel(), rule.source());
            add("đỉnh " + label.targetLabel(), rule.target());
        }
    }
}
```

- **Dòng 46.** `if (!ends && Mapping.refers(rule, label)) {`: Đỉnh chỉ được trỏ tới thì thường có sẵn, không ai ghi nên không đụng. Bỏ qua để chia được nhỏ hơn. Đoán sai thì giao dịch chạy lại và lần sau `ends` là true.
- **Dòng 60.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.

### `Splitter.columns`

*Ai gọi: [`Splitter`](#splitter-tạo), [`Splitter.addUnique`](#splitteraddunique).*

```java 74
private static List<String> columns(Rule rule, List<String> properties) {
    return properties.stream()
            .map(rule.fields()::get)
            .filter(Objects::nonNull)
            .toList();
}
```

- **Dòng 76.** [`Mapping.Rule.fields`](#mappingrule): Tên thuộc tính → tên cột.

### `Splitter.addUnique`

*Ai gọi: [`Splitter`](#splitter-tạo).*

```java 81
private void addUnique(Rule rule, Label label) {
    label.propertyIndexes().stream()
            .filter(index -> index.type() == Index.Type.UNIQUE)
            .forEach(index -> add("chỉ mục " + index.name(), columns(rule, index.fields())));
}
```

### `Splitter.add`

*Ai gọi: [`Splitter`](#splitter-tạo), [`Splitter.addUnique`](#splitteraddunique).*

```java 87
private void add(String what, List<String> columns) {
    if (!columns.isEmpty()) {
        keys.add(new Key(what, columns));
    }
}
```

### `Splitter.split`

*Ai gọi: [`Importer.Run.writeParts`](#importerrunwriteparts). Kiểm thử gọi thẳng: `SplitterTest`.*

```java 93
List<List<SourceRow>> split(List<SourceRow> rows, int most) {
    int count = Math.min(most, rows.size() / SMALLEST);
    if (count < 2) {
        return List.of(rows);
    }
    int[] leaders = groups(rows);
    int[] sizes = new int[leaders.length];
    for (int leader : leaders) {
        sizes[leader]++;
    }
    int[] places = new int[leaders.length];
    Arrays.fill(places, -1);
    int[] loads = new int[count];
    List<List<SourceRow>> parts = Stream.generate(() -> (List<SourceRow>) new ArrayList<SourceRow>())
            .limit(count)
            .toList();
    for (int i = 0; i < leaders.length; i++) {
        int leader = leaders[i];
        if (places[leader] < 0) {
            places[leader] = IntStream.range(0, count)
                    .reduce((a, b) -> loads[b] < loads[a] ? b : a)
                    .orElseThrow();
            loads[places[leader]] += sizes[leader];
        }
        parts.get(places[leader]).add(rows.get(i));
    }
    return parts.stream().filter(part -> !part.isEmpty()).toList();
}
```

- **Dòng 94.** `int count = Math.min(most, rows.size() / SMALLEST);`: Ít dòng thì việc chia tốn hơn việc làm.
- **Dòng 98.** [`Splitter.groups`](#splittergroups): Dòng nào cùng nhóm với dòng nào: trả về số thứ tự của dòng đại diện cho nhóm.
- **Dòng 104.** `fill` của `Arrays`: điền một giá trị vào cả mảng.
- **Dòng 107.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 112.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 113.** `reduce((a, b) -> loads[b] < loads[a] ? b : a)`: Đưa nhóm vào phần đang nhẹ nhất.

### `Splitter.groups`

Dòng nào cùng nhóm với dòng nào: trả về số thứ tự của dòng đại diện cho nhóm. Đây là thuật toán union-find.

*Ai gọi: [`Splitter.split`](#splittersplit).*

```java 123
private int[] groups(List<SourceRow> rows) {
    int[] leaders = IntStream.range(0, rows.size()).toArray();
    Map<Object, Integer> first = new HashMap<>();
    for (int i = 0; i < leaders.length; i++) {
        for (Key key : keys) {
            for (Object value : values(key, rows.get(i))) {
                Integer other = first.putIfAbsent(value, i);
                if (other != null) {
                    leaders[leader(leaders, i)] = leader(leaders, other);
                }
            }
        }
    }
    for (int i = 0; i < leaders.length; i++) {
        leaders[i] = leader(leaders, i);
    }
    return leaders;
}
```

- **Dòng 129.** `Integer other = first.putIfAbsent(value, i);`: Ai đầu tiên mang giá trị này? Đã có người thì nhập hai nhóm làm một. Cùng ý với [`UnionFind`](../algorithm/may-toan-do-thi.md#unionfindjava). `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.

### `Splitter.leader`

*Ai gọi: [`Splitter.groups`](#splittergroups).*

```java 142
private static int leader(int[] leaders, int i) {
    while (leaders[i] != i) {
        leaders[i] = leaders[leaders[i]];
        i = leaders[i];
    }
    return i;
}
```

### `Splitter.values`

*Ai gọi: [`Splitter.groups`](#splittergroups).*

```java 150
private List<Object> values(Key key, SourceRow sourceRow) {
    if (sourceRow.problem() != null) {
        return List.of();
    }
    List<Object> values = new ArrayList<>();
    values.add(key.what());
    for (String column : key.columns()) {
        Object value = mapping.value(column, sourceRow);
        if (value == null) {
            return List.of();
        }
        // Một ô chứa cả danh sách thì mỗi phần tử là một đỉnh.
        if (value instanceof List<?> many && key.columns().size() == 1) {
            return many.stream()
                    .filter(Objects::nonNull)
                    .<Object>map(one -> List.of(key.what(), SourceRow.text(one)))
                    .toList();
        }
        values.add(SourceRow.text(value));
    }
    return List.of(values);
}
```

- **Dòng 157.** [`Mapping.value`](#mappingvalue): Nội dung của một ô sau khi bỏ khoảng trắng và thay chữ, null nếu ô đó không có giá trị.
- **Dòng 158.** `if (value == null) {`: Ô trống thì dòng này không đụng tới ai ở khóa đó.
- **Dòng 165.** [`SourceRow.text`](dinh-dang.md#sourcerowtext): Dạng chữ của một ô.

### `Splitter.mapping`

```java 33
private final Mapping mapping;
```

### `Splitter.keys`

```java 34
private final List<Key> keys = new ArrayList<>();
```

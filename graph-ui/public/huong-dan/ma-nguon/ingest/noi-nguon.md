# Nối tới từng loại nguồn

Thuộc module [`ingest`](../ingest.md).

Trang này có 11 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AllowedHosts.java`](#allowedhostsjava) | Bean | Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo. |
| [`DatabaseReader.java`](#databasereaderjava) | Lớp | Đọc một bảng hoặc một câu SELECT, xếp theo khóa. |
| [`DatabaseSource.java`](#databasesourcejava) | Bean | Một bảng hoặc một câu SELECT ở cơ sở dữ liệu khác. |
| [`DatabaseTable.java`](#databasetablejava) | Record | Một bảng của cơ sở dữ liệu quan hệ, hoặc một file nhìn như một bảng, đủ để biết nó giữ những gì và nối tới đâu. |
| [`FileSource.java`](#filesourcejava) | Bean | File người dùng tải lên. |
| [`GraphSource.java`](#graphsourcejava) | Bean | Một loại đỉnh hoặc loại cạnh của đồ thị khác trong cùng không gian. |
| [`HdfsSource.java`](#hdfssourcejava) | Bean | File hoặc cả thư mục trên HDFS, đọc qua WebHDFS, là cách đọc bằng HTTP có sẵn trong Hadoop. |
| [`KafkaSource.java`](#kafkasourcejava) | Bean | Một topic của Kafka. |
| [`Source.java`](#sourcejava) | Interface | Cách đọc một loại nguồn dữ liệu. |
| [`TableMetadataReader.java`](#tablemetadatareaderjava) | Lớp | Hỏi cơ sở dữ liệu xem một bảng có những cột nào, khóa nào. |
| [`UploadStorage.java`](#uploadstoragejava) | Bean | Các file người dùng tải lên. |

## `AllowedHosts.java`

*Bean, 40 dòng, `ingest/connector/AllowedHosts.java`.*

Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo. Thiếu danh sách này thì ai tạo được nguồn cũng mượn được máy chủ để dò mạng nội bộ.

Chống *SSRF*: mượn máy chủ của ta để gõ cửa những máy mà người ngoài không vào được. Mặc định danh sách **trống**, tức là không nối đi đâu cả.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

### Khai báo

```java 15
@Component
class AllowedHosts {
    /** Tên máy, địa chỉ IPv4, hoặc địa chỉ IPv6 trong ngoặc vuông. */
    private static final String NAME = "[A-Za-z0-9._-]{1,253}|\\[[0-9A-Fa-f:.]{2,45}]";

    private final Set<String> hosts;
```

- **Dòng 15.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 20.** `hosts`: tập hợp không trùng. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `AllowedHosts (tạo)`

- `hosts`: mỗi mục là `máy` (mọi cổng) hoặc `máy:cổng`

*Kiểm thử gọi thẳng: `DatabaseReaderTest`, `DatabaseSourceTest`, `HdfsSourceTest`.*

```java 23
AllowedHosts(@Value("${graph.ingest.hosts:}") Set<String> hosts) {
    this.hosts = hosts.stream()
            .map(host -> host.strip().toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());
}
```

- **Dòng 23.** [`@Value`](../annotation.md#value) trên `hosts`: Lấy cài đặt `graph.ingest.hosts`, không đặt thì là rỗng.
- **Dòng 24.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 25.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `toLowerCase` của `String`: đổi về chữ thường. `strip` của `String`: bỏ dấu cách ở hai đầu. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 26.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toSet` của `Collectors`: gom thành tập hợp không trùng.

### `AllowedHosts.require`

*Ai gọi: [`DatabaseSource.checkConnection`](#databasesourcecheckconnection), [`HdfsSource.validate`](#hdfssourcevalidate), [`HdfsSource.open`](#hdfssourceopen-2), [`KafkaSource.validate`](#kafkasourcevalidate), [`KafkaSource.Reader`](#kafkasourcereader-tạo).*

```java 29
void require(String host, int port) {
    check(host != null && host.matches(NAME), "Tên máy chủ '%s' không hợp lệ", host);
    check(port > 0 && port < 65536, "Cổng %d không hợp lệ", port);
    String name = host.toLowerCase(Locale.ROOT);
    check(
            hosts.contains(name) || hosts.contains(name + ":" + port),
            "Máy chủ này chưa được phép nối tới %s:%d. Người quản trị cần thêm "
                    + "địa chỉ đó vào GRAPH_INGEST_HOSTS rồi khởi động lại",
            host,
            port);
}
```

- **Dòng 30.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 34.** `hosts.contains(name) || hosts.contains(name + ":" + port)`: So nguyên văn. Không nhận dấu sao, vì `*.congty.vn` thường rộng hơn người khai tưởng.

## `DatabaseReader.java`

*Lớp, 272 dòng, `ingest/connector/DatabaseReader.java`.*

Đọc một bảng hoặc một câu SELECT, xếp theo khóa. Chỗ đang đọc là giá trị khóa của dòng cuối cùng, nên đọc tiếp không phải đi lại từ đầu. Không có khóa thì chỉ đọc được một mạch từ đầu tới cuối.

Đọc một bảng rất dài và nhớ được chỗ dừng. Cách ngây thơ là `offset 700000`, nhưng máy chủ vẫn phải đếm qua 700.000 dòng, và có dòng mới chen vào thì lệch hết. Ở đây nhớ **khóa của dòng cuối**: `where id > 700123 order by id`. Tên: *keyset pagination*.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Nói chuyện với SQL (JDBC): `Array` (một mảng nằm trong cột SQL), `Clob` (đoạn chữ dài trong SQL), `Connection` (một kết nối tới SQL), `PreparedStatement` (câu SQL có chỗ trống điền tham số, không bị chèn mã), `ResultSet` (các dòng SQL trả về), `ResultSetMetaData` (tên và kiểu của các cột trả về), `SQLException` (lỗi từ SQL), `Time` (giờ trong ngày kiểu SQL), `Types` (mã số các kiểu cột).
- Ngày giờ: `LocalDate` (ngày, không có giờ), `LocalDateTime` (ngày và giờ, không có múi giờ), `OffsetDateTime` (ngày giờ kèm độ lệch múi giờ), `ZoneId` (tên múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `TreeMap` (bảng tra luôn sắp theo khóa), `UUID` (mã ngẫu nhiên không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `IntStream` (dòng số nguyên).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`DatabaseSource.Config`](#databasesourcejava), [`Source.Part`](#sourcejava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`TextInput`](dinh-dang.md#textinputjava).

### Khai báo

```java 41
final class DatabaseReader implements RowReader {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int FETCH = 1000;

    private final Connection connection;
    private final String quote;
    private final List<String> columns = new ArrayList<>();
    private final List<Integer> types = new ArrayList<>();
    /** Thứ tự của các cột khóa trong {@link #columns}, rỗng là không có khóa. */
    private final int[] keys;

    private final PreparedStatement statement;
    private final ResultSet rows;
    private List<Object> last;
    private String position;
    private long count;
```

- **Dòng 41.** `implements`: [`RowReader`](dinh-dang.md#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 42.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 45.** `connection`: một kết nối tới SQL.
- **Dòng 47.** `columns`: danh sách có thứ tự.
- **Dòng 52.** `statement`: câu SQL có chỗ trống điền tham số, không bị chèn mã.
- **Dòng 53.** `rows`: các dòng SQL trả về.

### `DatabaseReader (tạo)`

*Ai gọi: [`DatabaseSource.open`](#databasesourceopen). Kiểm thử gọi thẳng: `DatabaseReaderTest`.*

```java 58
DatabaseReader(Connection connection, Config config, Part part) throws SQLException {
    this.connection = connection;
    String mark = connection.getMetaData().getIdentifierQuoteString();
    this.quote = mark == null || mark.isBlank() ? "" : mark;
    String from = config.hasQuery() ? "(" + config.query().strip() + ") nguon" : table(config);
    readColumns("select * from " + from + " where 1 = 0");
    keys = orderColumns(config).stream().mapToInt(this::column).toArray();
    position = part.from();

    List<Object> values = new ArrayList<>();
    List<String> conditions = new ArrayList<>();
    if (part.from() != null) {
        conditions.add(compare(decode(part.from()), ">", ">", values));
    }
    if (part.to() != null) {
        conditions.add(compare(decode(part.to()), "<", "<=", values));
    }
    String where = conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    String sorted = Arrays.stream(keys).mapToObj(this::quoted).collect(Collectors.joining(", "));
    String orderBy = sorted.isEmpty() ? "" : " order by " + sorted;
    statement = connection.prepareStatement("select * from " + from + where + orderBy);
    statement.setFetchSize(FETCH);
    for (int i = 0; i < values.size(); i++) {
        statement.setObject(i + 1, values.get(i));
    }
    rows = statement.executeQuery();
}
```

- **Dòng 59.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 61.** `isBlank` của `String`: trống hoặc toàn dấu cách. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 63.** `readColumns("select * from " + from + " where 1 = 0");`: Câu không trả về dòng nào nhưng vẫn cho biết tên và kiểu mọi cột.
- **Dòng 64.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên. [`DatabaseReader.orderColumns`](#databasereaderordercolumns): Đọc theo thứ tự nào. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 70.** [`DatabaseReader.compare`](#databasereadercompare): So cả bộ khóa với một bộ giá trị, theo thứ tự từ trái sang.
- **Dòng 75.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 76.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng. `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.
- **Dòng 78.** `prepareStatement` của `Connection`: chuẩn bị câu SQL có chỗ trống.
- **Dòng 79.** `statement.setFetchSize(FETCH);`: Lấy 1000 dòng mỗi lần qua mạng.
- **Dòng 81.** `statement.setObject(i + 1, values.get(i));`: Giá trị đi riêng, không ghép vào câu SQL. Chỉ tên cột là phải ghép, và đã được bọc bằng [`DatabaseReader.quoted`](#databasereaderquoted).
- **Dòng 83.** `executeQuery` của `PreparedStatement`: chạy câu đọc.

### `DatabaseReader.orderColumns`

Đọc theo thứ tự nào. Câu truy vấn tự viết mà không nói thứ tự thì không đoán thay được.

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 87
private List<String> orderColumns(Config config) throws SQLException {
    if (!config.orderBy().isEmpty()) {
        return config.orderBy();
    }
    return config.hasQuery() ? List.of() : primaryKey(config);
}
```

- **Dòng 91.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `DatabaseReader.columns`

*Làm theo lời hứa của [`RowReader.columns`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `DatabaseReaderTest`, `HdfsSourceTest`.*

```java 94
@Override
public List<String> columns() {
    return columns;
}
```

- **Dòng 94.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `DatabaseReader.next`

*Làm theo lời hứa của [`RowReader.next`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](dinh-dang.md#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác. Kiểm thử gọi thẳng: `DatabaseReaderTest`, `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 99
@Override
public SourceRow next() {
    try {
        if (!rows.next()) {
            return null;
        }
        count++;
        Map<String, Object> values = LinkedHashMap.newLinkedHashMap(columns.size());
        for (int i = 0; i < columns.size(); i++) {
            values.put(columns.get(i), value(i));
        }
        if (keys.length == 0) {
            return SourceRow.of("" + count, values);
        }
        List<Object> key = Arrays.stream(keys)
                .mapToObj(i -> values.get(columns.get(i)))
                .toList();
        // Hai dòng cùng khóa mà dừng ở giữa thì lần đọc tiếp sẽ bỏ sót dòng sau.
        check(
                !key.equals(last),
                "Có hai dòng cùng %s nên không đánh dấu được chỗ đang đọc, hãy chọn cột khác",
                place(key));
        last = key;
        position = encode(key);
        return SourceRow.of(place(key), values);
    } catch (SQLException e) {
        throw unreachable("Đang đọc thì cơ sở dữ liệu báo lỗi: %s", DatabaseSource.reason(e));
    }
}
```

- **Dòng 102.** `next` của `ResultSet`: sang dòng kế, hết thì trả về `false`.
- **Dòng 115.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 117.** `check(`: Hai dòng cùng khóa đứng ở hai đợt thì `>` sẽ bỏ sót dòng sau. Báo lỗi còn hơn mất dữ liệu.
- **Dòng 122.** [`DatabaseReader.encode`](#databasereaderencode): Khóa kèm kiểu của nó, vì có cơ sở dữ liệu không chịu so số với chữ.
- **Dòng 124.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 125.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `DatabaseReader.position`

*Làm theo lời hứa của [`RowReader.position`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseReaderTest`, `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 129
@Override
public String position() {
    return position;
}
```

### `DatabaseReader.close`

*Làm theo lời hứa của [`RowReader.close`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`HdfsSource.Reader.close`](#hdfssourcereaderclose).*

```java 134
@Override
public void close() {
    DatabaseSource.close(connection);
}
```

### `DatabaseReader.table`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 139
private String table(Config config) {
    String schema = config.schema() == null || config.schema().isBlank() ? "" : quoted(config.schema()) + ".";
    return schema + quoted(config.table());
}
```

### `DatabaseReader.readColumns`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 144
private void readColumns(String sql) throws SQLException {
    try (PreparedStatement empty = connection.prepareStatement(sql);
            ResultSet none = empty.executeQuery()) {
        ResultSetMetaData about = none.getMetaData();
        for (int i = 1; i <= about.getColumnCount(); i++) {
            String name = about.getColumnLabel(i);
            check(!columns.contains(name), "Có hai cột cùng tên '%s', hãy đặt tên khác bằng AS", name);
            columns.add(name);
            types.add(about.getColumnType(i));
        }
    }
}
```

- **Dòng 145.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `DatabaseReader.primaryKey`

*Ai gọi: [`DatabaseReader.orderColumns`](#databasereaderordercolumns).*

```java 157
private List<String> primaryKey(Config config) throws SQLException {
    Map<Integer, String> found = new TreeMap<>();
    String schema = config.schema() == null || config.schema().isBlank() ? connection.getSchema() : config.schema();
    try (ResultSet keys =
            connection.getMetaData().getPrimaryKeys(connection.getCatalog(), schema, config.table())) {
        while (keys.next()) {
            found.put(keys.getInt("KEY_SEQ"), keys.getString("COLUMN_NAME"));
        }
    }
    return List.copyOf(found.values());
}
```

- **Dòng 163.** `getString` của `ResultSet`: đọc một cột dạng chữ.
- **Dòng 166.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `DatabaseReader.column`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 169
private int column(String name) {
    return IntStream.range(0, columns.size())
            .filter(i -> columns.get(i).equalsIgnoreCase(name))
            .findFirst()
            .orElseThrow(() -> bad("Không có cột '%s' để đánh dấu chỗ đang đọc", name));
}
```

- **Dòng 170.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 171.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.

### `DatabaseReader.quoted`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo), [`DatabaseReader.compare`](#databasereadercompare).*

```java 176
private String quoted(int column) {
    return quoted(columns.get(column));
}
```

### `DatabaseReader.quoted (2)`

*Ai gọi: [`DatabaseReader.table`](#databasereadertable), [`DatabaseReader.quoted`](#databasereaderquoted).*

```java 180
private String quoted(String name) {
    return quote + (quote.isEmpty() ? name : name.replace(quote, quote + quote)) + quote;
}
```

### `DatabaseReader.compare`

So cả bộ khóa với một bộ giá trị, theo thứ tự từ trái sang. Viết thành từng cột vì SQL Server và Oracle không so được cả bộ một lúc.

Khóa gồm hai cột `(tinh, huyen)`, đã đọc tới `('HN', 5)`. Câu viết ra là:

```sql
((tinh > 'HN') or (tinh = 'HN' and huyen > 5))
```

- `end`: dấu so sánh ở cột cuối cùng

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 190
private String compare(List<Object> key, String sign, String end, List<Object> values) {
    check(key.size() == keys.length, "Khóa của nguồn đã đổi nên không đọc tiếp được, hãy chạy lại từ đầu");
    List<String> either = new ArrayList<>();
    for (int i = 0; i < keys.length; i++) {
        StringBuilder all = new StringBuilder("(");
        for (int before = 0; before < i; before++) {
            all.append(quoted(keys[before])).append(" = ? and ");
            values.add(key.get(before));
        }
        either.add(all.append(quoted(keys[i]))
                .append(' ')
                .append(i == keys.length - 1 ? end : sign)
                .append(" ?)")
                .toString());
        values.add(key.get(i));
    }
    return "(" + String.join(" or ", either) + ")";
}
```

- **Dòng 196.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `DatabaseReader.value`

*Ai gọi: [`DatabaseReader.next`](#databasereadernext).*

```java 209
private Object value(int i) throws SQLException {
    int at = i + 1;
    Object value = switch (types.get(i)) {
        case Types.TIMESTAMP -> rows.getTimestamp(at);
        case Types.CLOB, Types.NCLOB, Types.LONGVARCHAR, Types.LONGNVARCHAR, Types.SQLXML -> rows.getString(at);
        default -> rows.getObject(at);
    };
    return switch (value) {
        case null -> null;
        case java.sql.Timestamp time -> time.toLocalDateTime();
        case java.sql.Date day -> day.toLocalDate();
        case Time time -> time.toString();
        case OffsetDateTime time ->
            time.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        case Array array -> Arrays.asList((Object[]) array.getArray());
        case Clob text -> text.getSubString(1, (int) Math.min(text.length(), TextInput.LONGEST));
        case Number _, Boolean _, String _, byte[] _, UUID _, LocalDate _, LocalDateTime _ -> value;
        // Kiểu riêng của từng loại cơ sở dữ liệu, như json hay enum của PostgreSQL.
        default -> value.toString();
    };
}
```

- **Dòng 211.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 212.** `case Types.TIMESTAMP -> rows.getTimestamp(at);`: `getObject` của Oracle trả về lớp riêng của Oracle. Hỏi đúng kiểu thì hãng nào cũng trả lời giống nhau.
- **Dòng 224.** `min` của `Math`: lấy số nhỏ hơn.

### `DatabaseReader.place`

*Ai gọi: [`DatabaseReader.next`](#databasereadernext).*

```java 231
private String place(List<Object> key) {
    return IntStream.range(0, keys.length)
            .mapToObj(i -> columns.get(keys[i]) + "=" + key.get(i))
            .collect(Collectors.joining(", "));
}
```

### `DatabaseReader.encode`

Khóa kèm kiểu của nó, vì có cơ sở dữ liệu không chịu so số với chữ.

*Ai gọi: [`DatabaseReader.next`](#databasereadernext).*

```java 238
private static String encode(List<Object> key) {
    return JSON.writeValueAsString(key.stream()
            .map(value -> switch (value) {
                case Long _, Integer _, Short _, Byte _ -> "long:" + value;
                case Number _ -> "number:" + value;
                case String _ -> "text:" + value;
                case UUID _ -> "uuid:" + value;
                case LocalDate _ -> "day:" + value;
                case LocalDateTime _ -> "time:" + value;
                case null -> throw bad("Cột đánh dấu chỗ đang đọc có giá trị trống, hãy chọn cột khác");
                default ->
                    throw bad(
                            "Kiểu %s không dùng để đánh dấu chỗ đang đọc được, hãy chọn cột khác",
                            value.getClass().getSimpleName());
            })
            .toList());
}
```

- **Dòng 239.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.
- **Dòng 241.** `case Long _, Integer _, Short _, Byte _ -> "long:" + value;`: Ghi kèm kiểu, vì JSON không phân biệt số 5 với chữ "5", còn PostgreSQL thì phân biệt.

### `DatabaseReader.decode`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo).*

```java 256
private static List<Object> decode(String position) {
    return Arrays.stream(JSON.readValue(position, String[].class))
            .map(text -> {
                String value = text.substring(text.indexOf(':') + 1);
                return (Object)
                        switch (text.substring(0, text.indexOf(':'))) {
                            case "long" -> Long.valueOf(value);
                            case "number" -> new BigDecimal(value);
                            case "uuid" -> UUID.fromString(value);
                            case "day" -> LocalDate.parse(value);
                            case "time" -> LocalDateTime.parse(value);
                            default -> value;
                        };
            })
            .toList();
}
```

- **Dòng 257.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 258.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.

## `DatabaseSource.java`

*Bean, 291 dòng, `ingest/connector/DatabaseSource.java`.*

Một bảng hoặc một câu SELECT ở cơ sở dữ liệu khác. Địa chỉ JDBC do máy chủ ghép lấy, vì địa chỉ JDBC viết tự do có thể bật những chức năng nguy hiểm của trình điều khiển, như đọc file hay nạp lớp Java.

**Mượn từ thư viện**

- Nói chuyện với SQL (JDBC): `Connection` (một kết nối tới SQL), `Driver` (phần nối tới một loại SQL), `ResultSet` (các dòng SQL trả về), `SQLException` (lỗi từ SQL).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Properties` (các cặp tên và giá trị dạng chữ), `Set` (tập hợp không trùng).
- Lõi Spring: `BeanUtils` (tiện ích tạo đối tượng), `ClassUtils` (tiện ích về lớp).

**Dùng của dự án:** [`RowReader`](dinh-dang.md#rowreaderjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 26
@Component
public class DatabaseSource implements Source<DatabaseSource.Config> {
    private static final int MOST_TABLES = 2000;
```

- **Dòng 26.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 27.** `implements`: [`Source<DatabaseSource.Config>`](#sourcejava) (Cách đọc một loại nguồn dữ liệu).
- **Dòng 132.** `hosts`: [`AllowedHosts`](#allowedhostsjava). Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo.
- **Dòng 134.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `DatabaseSource.Kind`

Mỗi hãng một bộ: lớp trình điều khiển, mẫu địa chỉ, tùy chọn luôn bật, tùy chọn khi mã hóa, tùy chọn khi không.

```java 30
enum Kind {
    POSTGRESQL(
            "org.postgresql.Driver",
            "jdbc:postgresql://%s:%d/%s",
            Map.of("connectTimeout", "10", "tcpKeepAlive", "true"),
            Map.of("sslmode", "verify-full", "sslfactory", "org.postgresql.ssl.DefaultJavaSSLFactory"),
            Map.of("sslmode", "prefer")),
    MYSQL(
            "com.mysql.cj.jdbc.Driver",
            "jdbc:mysql://%s:%d/%s",
            Map.of(
                    "connectTimeout",
                    "10000",
                    "useCursorFetch",
                    "true",
                    "allowLoadLocalInfile",
                    "false",
                    "zeroDateTimeBehavior",
                    "CONVERT_TO_NULL"),
            Map.of("sslMode", "VERIFY_IDENTITY"),
            Map.of("sslMode", "PREFERRED", "allowPublicKeyRetrieval", "true")),
    SQLSERVER(
            "com.microsoft.sqlserver.jdbc.SQLServerDriver",
            "jdbc:sqlserver://%s:%d;databaseName=%s",
            Map.of("loginTimeout", "10"),
            Map.of("encrypt", "true"),
            Map.of("encrypt", "false")),
    ORACLE(
            "oracle.jdbc.OracleDriver",
            "jdbc:oracle:thin:@%s:%d/%s",
            Map.of("oracle.net.CONNECT_TIMEOUT", "10000"),
            Map.of("oracle.net.ssl_server_dn_match", "true"),
            Map.of());

    private final String driver;
    private final String url;
    private final Map<String, String> always;
    private final Map<String, String> secured;
    private final Map<String, String> plain;

    Kind(
            String driver,
            String url,
            Map<String, String> always,
            Map<String, String> secured,
            Map<String, String> plain) {
        this.driver = driver;
        this.url = url;
        this.always = always;
        this.secured = secured;
        this.plain = plain;
    }
}
```

- **Dòng 30.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 34.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 45.** `"allowLoadLocalInfile",`: Tính năng của MySQL cho phép máy chủ MySQL **đọc file trên máy ta**. Máy chủ lạ mà bật cái này thì mất dữ liệu.
- **Dòng 66.** `always`: bảng tra từ khóa ra giá trị.

### `DatabaseSource.Config`

- `database`: tên cơ sở dữ liệu; với Oracle là tên dịch vụ
- `tls`: bắt buộc mã hóa, và chứng thư của máy chủ phải hợp lệ
- `schema`: để trống là schema mặc định
- `table`: đọc cả bảng này, hoặc
- `query`: đọc kết quả của câu SELECT này
- `orderBy`: những cột đánh dấu chỗ đã đọc, gộp lại không được trùng; để trống là khóa chính của bảng

Cấu hình lưu thành JSON. Không có ô mật khẩu, vì mật khẩu nằm ở cột riêng đã mã hóa.

```java 97
public record Config(
        Kind kind,
        String host,
        int port,
        boolean tls,
        String database,
        String username,
        String schema,
        String table,
        String query,
        List<String> orderBy) {
```

- **Dòng 97.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `DatabaseSource.Config (tạo)`

*Ai gọi: [`DatabaseSource.Config.of`](#databasesourceconfigof). Kiểm thử gọi thẳng: `DatabaseReaderTest`, `DatabaseSourceTest`.*

```java 108
public Config {
    orderBy = orderBy == null ? List.of() : List.copyOf(orderBy);
}
```

### `DatabaseSource.Config.of`

Cùng nơi này nhưng đọc cả bảng `name`, xếp theo khóa chính của nó.

*Ai gọi: [`DatasourceService.of`](nguon-khai-bao.md#datasourceserviceof).*

```java 113
public Config of(DatabaseTable.Name name) {
    return new Config(
            kind,
            host,
            port,
            tls,
            database,
            username,
            name.schema().isEmpty() ? null : name.schema(),
            name.table(),
            null,
            null);
}
```

### `DatabaseSource.Config.hasQuery`

*Ai gọi: [`DatabaseReader`](#databasereader-tạo), [`DatabaseReader.orderColumns`](#databasereaderordercolumns), [`DatabaseSource.validate`](#databasesourcevalidate).*

```java 127
boolean hasQuery() {
    return query != null && !query.isBlank();
}
```

### `DatabaseSource.type`

*Làm theo lời hứa của [`Source.type`](#sourcejava). Ai gọi: [`DatasourceService`](nguon-khai-bao.md#datasourceservice-tạo).*

```java 138
@Override
public Type type() {
    return Type.DATABASE;
}
```

- **Dòng 138.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `DatabaseSource.config`

*Làm theo lời hứa của [`Source.config`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 143
@Override
public Class<Config> config() {
    return Config.class;
}
```

### `DatabaseSource.validate`

*Làm theo lời hứa của [`Source.validate`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2). Kiểm thử gọi thẳng: `DatabaseReaderTest`.*

```java 148
@Override
public void validate(String space, Config config) {
    checkConnection(config);
    boolean table = config.table() != null && !config.table().isBlank();
    check(table != config.hasQuery(), "Hãy chọn một bảng, hoặc viết một câu SELECT");
    if (!config.hasQuery()) {
        return;
    }
    check(config.query().strip().matches("(?is)(select|with)\\b.*"), "Câu lệnh phải bắt đầu bằng SELECT hoặc WITH");
    check(!config.query().contains(";"), "Chỉ viết một câu SELECT, không có dấu chấm phẩy");
}
```

- **Dòng 152.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 156.** `config.query().strip().matches("(?is)(select|with)\\b.*")`: Chỉ là hàng rào đầu. Hàng rào thật là kết nối chỉ đọc ở [`DatabaseSource.connect`](#databasesourceconnect).

### `DatabaseSource.target`

*Làm theo lời hứa của [`Source.target`](#sourcetarget). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2).*

```java 160
@Override
public String target(Config config) {
    return "%s %s:%d %s %s".formatted(config.kind(), config.host(), config.port(), config.tls(), config.username());
}
```

- **Dòng 162.** `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.

### `DatabaseSource.open`

*Làm theo lời hứa của [`Source.open`](#sourcejava). Ai gọi: [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2). Kiểm thử gọi thẳng: `DatabaseSourceTest`.*

```java 165
@Override
public RowReader open(String space, Config config, String password, Part part) {
    Connection connection = connect(config, password);
    try {
        return new DatabaseReader(connection, config, part);
    } catch (SQLException e) {
        close(connection);
        throw bad("Không đọc được dữ liệu: %s", reason(e));
    } catch (RuntimeException e) {
        close(connection);
        throw e;
    }
}
```

- **Dòng 169.** `return new DatabaseReader(connection, config, part);`: Từ đây lớp đọc giữ kết nối và tự đóng khi xong.
- **Dòng 170.** `} catch (SQLException e) {`: Chưa kịp giao kết nối cho ai mà hỏng, thì chính chỗ này phải đóng. Quên là rò rỉ kết nối.

### `DatabaseSource.tables`

Tên các bảng và view, để người dùng chọn.

*Ai gọi: [`DatasourceService.tables`](nguon-khai-bao.md#datasourceservicetables). Kiểm thử gọi thẳng: `DatabaseSourceTest`.*

```java 180
public List<Map<String, String>> tables(Config config, String password) {
    checkConnection(config);
    List<Map<String, String>> found = new ArrayList<>();
    Connection connection = connect(config, password);
    try (ResultSet rows = connection
            .getMetaData()
            .getTables(connection.getCatalog(), null, "%", new String[] {"TABLE", "VIEW", "PARTITIONED TABLE"})) {
        while (rows.next() && found.size() < MOST_TABLES) {
            String schema = rows.getString("TABLE_SCHEM");
            if (schema != null && schema.matches("(?i)information_schema|pg_catalog|sys|system")) {
                continue;
            }
            found.add(Map.of("schema", schema == null ? "" : schema, "table", rows.getString("TABLE_NAME")));
        }
        return found;
    } catch (SQLException e) {
        throw bad("Không lấy được danh sách bảng: %s", reason(e));
    } finally {
        close(connection);
    }
}
```

- **Dòng 186.** `new String[] {"TABLE", "VIEW", "PARTITIONED TABLE"}`: PostgreSQL xếp bảng chia phần thành một loại riêng. Thiếu nó thì những bảng to nhất lại không hiện ra. `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 190.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 197.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.

### `DatabaseSource.describe`

Các cột, khóa chính và khóa ngoại của từng bảng.

*Ai gọi: [`DatasourceService.describe`](nguon-khai-bao.md#datasourceservicedescribe).*

```java 203
public List<DatabaseTable> describe(Config config, String password, List<DatabaseTable.Name> names) {
    checkConnection(config);
    Connection connection = connect(config, password);
    try {
        TableMetadataReader reader = new TableMetadataReader(connection);
        List<DatabaseTable> tables = new ArrayList<>();
        for (DatabaseTable.Name name : names) {
            tables.add(reader.read(name));
        }
        return tables;
    } catch (SQLException e) {
        throw bad("Không đọc được cấu trúc của bảng: %s", reason(e));
    } finally {
        close(connection);
    }
}
```

- **Dòng 209.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `DatabaseSource.checkConnection`

*Ai gọi: [`DatabaseSource.validate`](#databasesourcevalidate), [`DatabaseSource.tables`](#databasesourcetables), [`DatabaseSource.describe`](#databasesourcedescribe).*

```java 220
private void checkConnection(Config config) {
    check(config.kind() != null, "Chưa chọn loại cơ sở dữ liệu");
    check(
            ClassUtils.isPresent(config.kind().driver, null),
            "Máy chủ chưa có trình điều khiển %s. Người cài đặt xem mục 'Nhập dữ liệu' trong README để thêm",
            config.kind());
    hosts.require(config.host(), config.port());
    check(
            config.database() != null && config.database().matches("[\\p{L}\\p{N}_.$-]{1,128}"),
            "Tên cơ sở dữ liệu không hợp lệ");
}
```

### `DatabaseSource.connect`

*Ai gọi: [`DatabaseSource.open`](#databasesourceopen), [`DatabaseSource.tables`](#databasesourcetables), [`DatabaseSource.describe`](#databasesourcedescribe).*

```java 232
private static Connection connect(Config config, String password) {
    Properties options = new Properties();
    options.putAll(config.kind().always);
    options.putAll(config.tls() ? config.kind().secured : config.kind().plain);
    if (config.username() != null) {
        options.put("user", config.username());
    }
    if (password != null) {
        options.put("password", password);
    }
    String url = config.kind().url.formatted(config.host(), config.port(), config.database());
    if (config.kind() == Kind.ORACLE && config.tls()) {
        url = url.replace("@", "@tcps://");
    }
    try {
        Driver driver =
                (Driver) BeanUtils.instantiateClass(ClassUtils.resolveClassName(config.kind().driver, null));
        Connection connection = driver.connect(url, options);
        // Đọc trong một giao dịch chỉ đọc. Vài trình điều khiển cũng chỉ trả kết quả theo từng đoạn khi làm vậy.
        connection.setAutoCommit(false);
        connection.setReadOnly(true);
        return connection;
    } catch (SQLException e) {
        throw refusal(config, e);
    }
}
```

- **Dòng 248.** Trình điều khiển MySQL và Oracle không đi kèm dự án vì giấy phép. Gọi theo tên, thiếu thì báo lỗi rõ ràng chứ không làm hỏng việc biên dịch.
- **Dòng 251.** `connection.setAutoCommit(false);`: Trình điều khiển PostgreSQL mặc định nạp **cả bảng** vào bộ nhớ. Tắt tự chốt thì nó mới đưa từng đoạn.
- **Dòng 255.** [`DatabaseSource.refusal`](#databasesourcerefusal): Hai chỗ hay điền nhầm nhất thì nói thẳng ra.

### `DatabaseSource.refusal`

Hai chỗ hay điền nhầm nhất thì nói thẳng ra. Còn lại thì kèm câu của trình điều khiển, thường bằng tiếng Anh, vì người quản trị cần đọc nó.

Hai lỗi hay gặp nhất được nói thẳng bằng tiếng Việt. Mỗi hãng báo sai mật khẩu bằng một mã khác nhau.

*Ai gọi: [`DatabaseSource.connect`](#databasesourceconnect). Kiểm thử gọi thẳng: `DatabaseReaderTest`.*

```java 263
static DomainException refusal(Config config, SQLException e) {
    String state = e.getSQLState() == null ? "" : e.getSQLState();
    if (state.startsWith("28") || WRONG_LOGIN.contains(e.getErrorCode())) {
        return bad("Tên đăng nhập hoặc mật khẩu không đúng");
    }
    if (state.equals("3D000") || NO_DATABASE.contains(e.getErrorCode())) {
        return bad("Máy chủ %s không có cơ sở dữ liệu nào tên '%s'", config.host(), config.database());
    }
    return unreachable(
            "Không nối được tới %s:%d. Hãy xem lại địa chỉ, cổng, và máy đó có đang chạy không. Chi tiết: %s",
            config.host(), config.port(), reason(e));
}
```

- **Dòng 271.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `DatabaseSource.reason`

*Ai gọi: [`DatabaseReader.next`](#databasereadernext), [`DatabaseSource.open`](#databasesourceopen), [`DatabaseSource.tables`](#databasesourcetables), [`DatabaseSource.describe`](#databasesourcedescribe), [`DatabaseSource.refusal`](#databasesourcerefusal).*

```java 276
static String reason(SQLException e) {
    String message = e.getMessage() == null
            ? e.getClass().getSimpleName()
            : e.getMessage().strip();
    return message.length() <= 500 ? message : message.substring(0, 500) + "…";
}
```

### `DatabaseSource.close`

*Ai gọi: [`DatabaseReader.close`](#databasereaderclose), [`DatabaseSource.open`](#databasesourceopen), [`DatabaseSource.tables`](#databasesourcetables), [`DatabaseSource.describe`](#databasesourcedescribe).*

```java 283
static void close(Connection connection) {
    try {
        connection.rollback();
        connection.close();
    } catch (SQLException e) {
        // Kết nối đã hỏng thì cũng coi như đã đóng.
    }
}
```

- **Dòng 285.** `connection.rollback();`: Đóng mà chưa kết thúc giao dịch thì có hãng tự chốt, có hãng báo lỗi. Nói rõ là bỏ.

### `DatabaseSource.WRONG_LOGIN`

```java 85
private static final Set<Integer> WRONG_LOGIN = Set.of(18456, 1017);
```

- **Dòng 85.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `DatabaseSource.NO_DATABASE`

```java 87
private static final Set<Integer> NO_DATABASE = Set.of(1049, 4060, 12514);
```

### `DatabaseSource.hosts`

```java 132
private final AllowedHosts hosts;
```

### `DatabaseSource.DatabaseSource`

```java 134
DatabaseSource(AllowedHosts hosts) {
    this.hosts = hosts;
}
```

## `DatabaseTable.java`

*Record, 78 dòng, `ingest/connector/DatabaseTable.java`.*

Một bảng của cơ sở dữ liệu quan hệ, hoặc một file nhìn như một bảng, đủ để biết nó giữ những gì và nối tới đâu.

Hình dạng chung cho cả bảng thật lẫn file. [`GraphPlanner`](tu-bang.md#graphplannerjava) chỉ biết lớp này nên dùng được cho cả hai đường nhập.

- `primaryKey`: các cột khóa chính theo đúng thứ tự, rỗng là bảng không có khóa

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 12
public record DatabaseTable(Name name, List<Column> columns, List<String> primaryKey, List<ForeignKey> foreignKeys) {
```

### `DatabaseTable (tạo)`

*Ai gọi: [`TableMetadataReader.read`](#tablemetadatareaderread), [`FileTables.table`](tu-bang.md#filetablestable).*

```java 13
public DatabaseTable {
    columns = List.copyOf(columns);
    primaryKey = List.copyOf(primaryKey);
    foreignKeys = List.copyOf(foreignKeys);
}
```

### `DatabaseTable.Name`

- `schema`: trống nếu loại cơ sở dữ liệu này không chia schema

```java 20
public record Name(String schema, String table) {
```

### `DatabaseTable.Name (tạo)`

*Ai gọi: [`TableMetadataReader.foreignKeys`](#tablemetadatareaderforeignkeys), [`DatasourceService.onDatabase`](nguon-khai-bao.md#datasourceserviceondatabase), [`DatabasePlan.Link.target`](tu-bang.md#databaseplanlinktarget), [`DatabasePlan.TablePlan.name`](tu-bang.md#databaseplantableplanname), [`FileTables.table`](tu-bang.md#filetablestable), [`FileTables.suggestion`](tu-bang.md#filetablessuggestion). Kiểm thử gọi thẳng: `H2Tables`, `GraphPlannerTest`, `RelationalImportTest`.*

```java 21
public Name {
    schema = schema == null ? "" : schema;
}
```

### `DatabaseTable.Name.toString`

*Ai gọi: [`GraphPlanner.notes`](tu-bang.md#graphplannernotes).*

```java 25
@Override
public String toString() {
    return schema.isEmpty() ? table : schema + "." + table;
}
```

- **Dòng 25.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `DatabaseTable.Column`

- `type`: kiểu gần nhất trong đồ thị; null nếu đồ thị không cất được, như cột kiểu mảng
- `optional`: cột được phép trống; với file thì là cột có trống thật
- `distinct`: dòng nào cũng có giá trị và không giá trị nào lặp lại; chỉ biết với file, vì file được đọc thử
- `nearly`: những kiểu khác mà ít nhất nửa số giá trị viết đúng, chỉ có ở file vì file không khai báo kiểu

```java 37
public record Column(String name, DataType type, boolean optional, boolean distinct, Set<DataType> nearly) {
```

### `DatabaseTable.Column (tạo)`

*Ai gọi: [`DatabaseTable.Column`](#databasetablecolumn-tạo-2), [`FileTables.table`](tu-bang.md#filetablestable).*

```java 38
public Column {
    nearly = Set.copyOf(nearly);
}
```

- **Dòng 39.** `copyOf` của `Set`: chép ra một tập hợp không sửa được.

### `DatabaseTable.Column (tạo) (2)`

Cột của cơ sở dữ liệu: kiểu đã được khai báo sẵn.

*Ai gọi: [`TableMetadataReader.columns`](#tablemetadatareadercolumns).*

```java 43
public Column(String name, DataType type, boolean optional) {
    this(name, type, optional, false, Set.of());
}
```

### `DatabaseTable.ForeignKey`

Một mối nối sang bảng khác.

- `targetColumns`: cột thứ i của `columns` trỏ tới cột thứ i ở đây
- `evidence`: null nếu nguồn có khai báo khóa ngoại; khác null nghĩa là không ai khai báo, máy chỉ thấy các giá trị trùng nhau

```java 55
public record ForeignKey(List<String> columns, Name target, List<String> targetColumns, Evidence evidence) {
```

### `DatabaseTable.ForeignKey (tạo)`

*Ai gọi: [`DatabaseTable.ForeignKey`](#databasetableforeignkey-tạo-2), [`FileTables.suggestion`](tu-bang.md#filetablessuggestion), [`GraphPlanner.inKeyOrder`](tu-bang.md#graphplannerinkeyorder).*

```java 56
public ForeignKey {
    columns = List.copyOf(columns);
    targetColumns = List.copyOf(targetColumns);
}
```

### `DatabaseTable.ForeignKey (tạo) (2)`

*Ai gọi: [`TableMetadataReader.Half.done`](#tablemetadatareaderhalfdone), [`PastImports.link`](tu-bang.md#pastimportslink).*

```java 61
public ForeignKey(List<String> columns, Name target, List<String> targetColumns) {
    this(columns, target, targetColumns, null);
}
```

### `DatabaseTable.ForeignKey.declared`

*Ai gọi: [`GraphPlanner.isConfirmed`](tu-bang.md#graphplannerisconfirmed). Kiểm thử gọi thẳng: `FileTablesTest`.*

```java 65
public boolean declared() {
    return evidence == null;
}
```

### `DatabaseTable.Evidence`

Căn cứ của một mối nối mà máy thấy trong dữ liệu.

- `matched`: bao nhiêu giá trị có trong khóa của bảng kia
- `checked`: đã đem so bao nhiêu giá trị khác nhau
- `partial`: bảng kia dài quá nên mới xem phần đầu, vì vậy có giá trị chưa tìm thấy

```java 77
public record Evidence(long matched, long checked, boolean partial) {}
```

## `FileSource.java`

*Bean, 59 dòng, `ingest/connector/FileSource.java`.*

File người dùng tải lên. Chỉ đọc trong thư mục tải lên, không nhận đường dẫn.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).

**Dùng của dự án:** [`Format`](dinh-dang.md#formatjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 14
@Component
public class FileSource implements Source<FileSource.Config> {
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `implements`: [`Source<FileSource.Config>`](#sourcejava) (Cách đọc một loại nguồn dữ liệu).
- **Dòng 22.** `uploadStorage`: [`UploadStorage`](#uploadstoragejava). Các file người dùng tải lên.

### `FileSource.Config`

- `file`: mã của file đã tải lên
- `fileName`: tên gốc, chỉ để hiện

```java 20
public record Config(String file, String fileName, Format format) {}
```

### `FileSource.type`

*Làm theo lời hứa của [`Source.type`](#sourcejava). Ai gọi: [`DatasourceService`](nguon-khai-bao.md#datasourceservice-tạo).*

```java 28
@Override
public Type type() {
    return Type.FILE;
}
```

- **Dòng 28.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `FileSource.config`

*Làm theo lời hứa của [`Source.config`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 33
@Override
public Class<Config> config() {
    return Config.class;
}
```

### `FileSource.validate`

*Làm theo lời hứa của [`Source.validate`](#sourcejava). Ai gọi: [`FileImportService.open`](tu-bang.md#fileimportserviceopen), [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 38
@Override
public void validate(String space, Config config) {
    uploadStorage.file(config.file());
    check(config.format() != null, "Chưa chọn định dạng của file");
    config.format().validate();
}
```

- **Dòng 41.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `FileSource.open`

*Làm theo lời hứa của [`Source.open`](#sourcejava). Ai gọi: [`FileImportService.open`](tu-bang.md#fileimportserviceopen), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 45
@Override
public RowReader open(String space, Config config, String password, Part part) {
    Path file = uploadStorage.file(config.file());
    try {
        return config.format()
                .read(
                        Files.newInputStream(file),
                        Files.size(file),
                        Format.rows(part.from(), 0),
                        Format.rows(part.to(), Long.MAX_VALUE));
    } catch (IOException e) {
        throw DomainException.unreachable("Không đọc được file '%s'", config.fileName());
    }
}
```

- **Dòng 50.** [`Format.read`](dinh-dang.md#formatread): Đọc các dòng từ sau dòng thứ `from` tới hết dòng thứ `to`.
- **Dòng 52.** `size` của `Files`: dung lượng file.
- **Dòng 53.** [`Format.rows`](dinh-dang.md#formatrows): Số dòng đã qua, viết trong chỗ đánh dấu.
- **Dòng 54.** `Format.rows(part.to(), Long.MAX_VALUE)`: Không nói chỗ dừng thì đọc tới hết.
- **Dòng 56.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `FileSource.uploadStorage`

```java 22
private final UploadStorage uploadStorage;
```

### `FileSource.FileSource`

```java 24
FileSource(UploadStorage uploadStorage) {
    this.uploadStorage = uploadStorage;
}
```

## `GraphSource.java`

*Bean, 177 dòng, `ingest/connector/GraphSource.java`.*

Một loại đỉnh hoặc loại cạnh của đồ thị khác trong cùng không gian. Chỉ đọc được những gì người chạy có quyền xem.

Chép dữ liệu từ đồ thị này sang đồ thị khác, hoặc xuất ra CSV.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Element`](../graphdata/kieu.md#elementjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 28
@Component
public class GraphSource implements Source<GraphSource.Config> {
    private static final int PART = 500;
    static final String ID = "~id";
    static final String FROM = "~from";
    static final String TO = "~to";
```

- **Dòng 28.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 29.** `implements`: [`Source<GraphSource.Config>`](#sourcejava) (Cách đọc một loại nguồn dữ liệu).
- **Dòng 32.** `static final String FROM = "~from";`: Cột tự thêm có dấu ngã đứng đầu để không trùng tên thuộc tính.
- **Dòng 38.** `services`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 39.** `graphs`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

### `GraphSource.Config`

- `edges`: đọc một loại cạnh, không phải loại đỉnh

```java 36
public record Config(String graph, boolean edges, String label) {}
```

### `GraphSource.type`

*Làm theo lời hứa của [`Source.type`](#sourcejava). Ai gọi: [`DatasourceService`](nguon-khai-bao.md#datasourceservice-tạo).*

```java 46
@Override
public Type type() {
    return Type.GRAPH;
}
```

- **Dòng 46.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GraphSource.config`

*Làm theo lời hứa của [`Source.config`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 51
@Override
public Class<Config> config() {
    return Config.class;
}
```

### `GraphSource.validate`

*Làm theo lời hứa của [`Source.validate`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 56
@Override
public void validate(String space, Config config) {
    check(config.graph() != null && !config.graph().isBlank(), "Chưa chọn đồ thị");
    check(config.label() != null && !config.label().isBlank(), "Chưa chọn loại đỉnh hoặc loại cạnh");
    graphs.read(services.get(space, config.graph()), view -> label(view.schema(), config));
}
```

- **Dòng 58.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 60.** [`GraphDataService.read`](../graphdata/hop-dong.md#graphdataservicejava): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm. [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.

### `GraphSource.open`

*Làm theo lời hứa của [`Source.open`](#sourcejava). Ai gọi: [`ExportService.open`](ra-ngoai.md#exportserviceopen), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 63
@Override
public RowReader open(String space, Config config, String password, Part part) {
    return new Reader(services.get(space, config.graph()), config, part);
}
```

### `GraphSource.label`

*Ai gọi: [`GraphSource.validate`](#graphsourcevalidate), [`GraphSource.Reader`](#graphsourcereader-tạo), [`GraphSource.Reader.take`](#graphsourcereadertake).*

```java 68
private static Label label(Schema schema, Config config) {
    return config.edges() ? schema.edgeLabel(config.label()) : schema.vertexLabel(config.label());
}
```

### `GraphSource.keys`

Khóa chính của đỉnh ở một đầu cạnh, để tìm lại đỉnh đó ở đồ thị khác.

*Ai gọi: [`GraphSource.Reader.ends`](#graphsourcereaderends), [`GraphSource.Reader.end`](#graphsourcereaderend).*

```java 73
private static List<String> keys(Schema schema, String vertexLabel) {
    return schema.vertexLabel(vertexLabel).primaryKeys();
}
```

### `GraphSource.Reader`

Chỗ đang đọc là ID của đỉnh hoặc cạnh cuối cùng.

```java 78
private final class Reader implements RowReader {
    private final Graph graph;
    private final Config config;
    private final Part part;
    private final List<String> columns = new ArrayList<>();
    private String position;
    /** ID cuối cùng của đoạn đang có trong tay. */
    private String taken;

    private Iterator<SourceRow> rows;
```

- **Dòng 78.** `implements`: [`RowReader`](dinh-dang.md#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 79.** `graph`: [`Graph`](../catalog/hop-dong.md#graphjava).
- **Dòng 82.** `columns`: danh sách có thứ tự.
- **Dòng 87.** `rows`: lấy từng phần tử một, không cần có sẵn tất cả.

### `GraphSource.Reader (tạo)`

*Ai gọi: [`GraphSource.open`](#graphsourceopen).*

```java 89
Reader(Graph graph, Config config, Part part) {
    this.graph = graph;
    this.config = config;
    this.part = part;
    position = taken = part.from();
    graphs.read(graph, view -> {
        Label label = label(view.schema(), config);
        columns.add(ID);
        if (label instanceof EdgeLabel edge) {
            ends(view.schema(), edge);
        }
        label.properties().stream().map(Property::name).forEach(columns::add);
        return null;
    });
    take();
}
```

- **Dòng 97.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 100.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `GraphSource.Reader.ends`

*Ai gọi: [`GraphSource.Reader`](#graphsourcereader-tạo).*

```java 106
private void ends(Schema schema, EdgeLabel edge) {
    columns.add(FROM);
    keys(schema, edge.sourceLabel()).forEach(key -> columns.add(FROM + "." + key));
    columns.add(TO);
    keys(schema, edge.targetLabel()).forEach(key -> columns.add(TO + "." + key));
}
```

- **Dòng 108.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`GraphSource.keys`](#graphsourcekeys): Khóa chính của đỉnh ở một đầu cạnh, để tìm lại đỉnh đó ở đồ thị khác.

### `GraphSource.Reader.take`

*Ai gọi: [`GraphSource.Reader`](#graphsourcereader-tạo), [`GraphSource.Reader.next`](#graphsourcereadernext).*

```java 113
private void take() {
    rows = graphs.read(graph, view -> {
                List<Element> elements = view.slice(label(view.schema(), config), taken, part.to(), PART);
                if (!elements.isEmpty()) {
                    taken = elements.getLast().id().toString();
                }
                return elements.stream()
                        .map(element -> row(view, element))
                        .toList();
            })
            .iterator();
}
```

- **Dòng 115.** Mỗi lần 500 phần tử, trong một lần đọc riêng. Giữ một ảnh chụp mở suốt hàng giờ thì RocksDB không dọn được dữ liệu cũ.
- **Dòng 117.** `getLast` của `List`: phần tử cuối.

### `GraphSource.Reader.row`

*Ai gọi: [`GraphSource.Reader.take`](#graphsourcereadertake).*

```java 126
private SourceRow row(GraphReadSession view, Element element) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put(ID, element.id().toString());
    if (element instanceof Edge edge) {
        end(view, FROM, edge.source(), edge.sourceLabel(), values);
        end(view, TO, edge.target(), edge.targetLabel(), values);
    }
    values.putAll(element.properties());
    return SourceRow.of(element.id().toString(), values);
}
```

- **Dòng 133.** [`Element.properties`](../graphdata/kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.

### `GraphSource.Reader.end`

ID `1:An` chỉ đúng trong đồ thị này, vì số 1 là số hiệu loại đỉnh. Kèm khóa chính `ten = An` thì đồ thị khác mới tìm ra được.

*Ai gọi: [`GraphSource.Reader.row`](#graphsourcereaderrow).*

```java 137
private void end(GraphReadSession view, String name, Object id, String label, Map<String, Object> values) {
    values.put(name, id.toString());
    List<String> keys = keys(view.schema(), label);
    if (keys.isEmpty()) {
        return;
    }
    Vertex vertex = view.vertex(id);
    keys.forEach(key -> values.put(
            name + "." + key,
            vertex == null ? null : vertex.properties().get(key)));
}
```

- **Dòng 143.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null.

### `GraphSource.Reader.columns`

*Làm theo lời hứa của [`RowReader.columns`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 149
@Override
public List<String> columns() {
    return columns;
}
```

### `GraphSource.Reader.next`

*Làm theo lời hứa của [`RowReader.next`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](dinh-dang.md#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác. Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 154
@Override
public SourceRow next() {
    if (!rows.hasNext()) {
        take();
    }
    if (!rows.hasNext()) {
        return null;
    }
    SourceRow sourceRow = rows.next();
    position = sourceRow.place();
    return sourceRow;
}
```

- **Dòng 156.** `if (!rows.hasNext()) {`: Hết lô đang có thì lấy lô tiếp theo từ đồ thị nguồn.
- **Dòng 163.** `position = sourceRow.place();`: Nhớ đã tới đâu, để lần chạy sau tiếp từ đó.

### `GraphSource.Reader.position`

*Làm theo lời hứa của [`RowReader.position`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 167
@Override
public String position() {
    return position;
}
```

### `GraphSource.Reader.close`

*Làm theo lời hứa của [`RowReader.close`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`HdfsSource.Reader.close`](#hdfssourcereaderclose).*

```java 172
@Override
public void close() {
    // Mỗi đoạn đọc trong một ảnh chụp riêng nên không giữ gì cả.
}
```

### `GraphSource.services`

```java 38
private final GraphCatalog services;
```

### `GraphSource.graphs`

```java 39
private final GraphDataService graphs;
```

### `GraphSource.GraphSource`

```java 41
GraphSource(GraphCatalog services, GraphDataService graphs) {
    this.services = services;
    this.graphs = graphs;
}
```

## `HdfsSource.java`

*Bean, 261 dòng, `ingest/connector/HdfsSource.java`.*

File hoặc cả thư mục trên HDFS, đọc qua WebHDFS, là cách đọc bằng HTTP có sẵn trong Hadoop. Chưa hỗ trợ Kerberos.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc).
- Mạng: `URI` (địa chỉ đã tách thành từng phần), `URLEncoder` (đổi chữ có dấu, dấu cách thành dạng dùng được trong địa chỉ).
- Gọi HTTP ra ngoài: `HttpClient` (người gọi HTTP có sẵn của Java), `HttpRequest` (yêu cầu sắp gửi), `HttpResponse` (câu trả lời nhận về), `BodyHandlers` (nhận phần thân thành chuỗi, file hay dòng đọc).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonNode` (một mẩu JSON chưa đổi thành kiểu Java), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Format`](dinh-dang.md#formatjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 32
@Component
class HdfsSource implements Source<HdfsSource.Config> {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration PATIENCE = Duration.ofSeconds(30);
```

- **Dòng 32.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 33.** `implements`: [`Source<HdfsSource.Config>`](#sourcejava) (Cách đọc một loại nguồn dữ liệu).
- **Dòng 34.** `JSON`: đọc và viết JSON.
- **Dòng 35.** `PATIENCE`: một khoảng thời gian.
- **Dòng 47.** `hosts`: [`AllowedHosts`](#allowedhostsjava). Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo.
- **Dòng 49.** `http`: người gọi HTTP có sẵn của Java.

### `HdfsSource.Config`

- `port`: cổng HTTP của NameNode, thường là 9870
- `username`: đọc với tư cách người này
- `path`: đường dẫn tới file hoặc thư mục

```java 42
record Config(String host, int port, boolean tls, String username, String path, Format format) {}
```

### `HdfsSource.Item`

- `path`: đường dẫn đầy đủ

```java 45
private record Item(String path, long size) {}
```

### `HdfsSource.type`

*Làm theo lời hứa của [`Source.type`](#sourcejava). Ai gọi: [`DatasourceService`](nguon-khai-bao.md#datasourceservice-tạo).*

```java 58
@Override
public Type type() {
    return Type.HDFS;
}
```

- **Dòng 58.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `HdfsSource.config`

*Làm theo lời hứa của [`Source.config`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 63
@Override
public Class<Config> config() {
    return Config.class;
}
```

### `HdfsSource.validate`

*Làm theo lời hứa của [`Source.validate`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 68
@Override
public void validate(String space, Config config) {
    hosts.require(config.host(), config.port());
    check(config.path() != null && config.path().startsWith("/"), "Đường dẫn trên HDFS phải bắt đầu bằng dấu /");
    check(config.format() != null, "Chưa chọn định dạng của file");
    config.format().validate();
}
```

- **Dòng 71.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `HdfsSource.open`

*Làm theo lời hứa của [`Source.open`](#sourcejava). Ai gọi: [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 76
@Override
public RowReader open(String space, Config config, String password, Part part) {
    return new Reader(config, part);
}
```

### `HdfsSource.files`

Các file cần đọc, xếp theo tên. File ẩn và file báo hiệu của Hadoop như `_SUCCESS` thì bỏ qua.

*Ai gọi: [`HdfsSource.Reader`](#hdfssourcereader-tạo).*

```java 82
private List<Item> files(Config config) {
    HttpResponse<InputStream> response = send(url(config, config.path(), "LISTSTATUS"));
    try (InputStream in = response.body()) {
        JsonNode list = JSON.readTree(in).path("FileStatuses").path("FileStatus");
        List<Item> files = list.valueStream()
                .filter(item -> item.path("type").asString().equals("FILE"))
                .map(item -> new Item(
                        join(config.path(), item.path("pathSuffix").asString()),
                        item.path("length").asLong()))
                .filter(item -> !item.path.matches(".*/[._][^/]*"))
                .sorted(Comparator.comparing(Item::path))
                .toList();
        check(!files.isEmpty(), "Thư mục %s trên HDFS không có file nào", config.path());
        return files;
    } catch (IOException | JacksonException e) {
        throw unreachable("%s:%d không trả lời đúng kiểu WebHDFS", config.host(), config.port());
    }
}
```

- **Dòng 85.** `path` của `JsonNode`: đi vào một trường của JSON, không có thì cho ra nút rỗng chứ không lỗi.
- **Dòng 91.** `!item.path.matches(".*/[._][^/]*")`: Hadoop để file `_SUCCESS` trong thư mục để báo đã ghi xong. Không phải dữ liệu. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 92.** `sorted` của `Stream`: sắp thứ tự. `comparing` của `Comparator`: sắp theo một giá trị của phần tử.
- **Dòng 97.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `HdfsSource.open (2)`

*Ai gọi: [`HdfsSource.Reader.start`](#hdfssourcereaderstart).*

```java 101
private InputStream open(Config config, String path) {
    URI at = url(config, path, "OPEN");
    // NameNode chỉ đường sang DataNode đang giữ nội dung file.
    for (int i = 0; i < 5; i++) {
        HttpResponse<InputStream> response = send(at);
        if (response.statusCode() < 300) {
            return response.body();
        }
        close(response.body());
        at = at.resolve(response.headers()
                .firstValue("Location")
                .orElseThrow(() -> unreachable("HDFS chuyển hướng mà không nói đi đâu")));
        hosts.require(at.getHost(), at.getPort());
    }
    throw unreachable("HDFS chuyển hướng quá nhiều lần");
}
```

- **Dòng 112.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 113.** `hosts.require(at.getHost(), at.getPort());`: Kiểm từng chặng chuyển hướng.

### `HdfsSource.send`

*Ai gọi: [`HdfsSource.files`](#hdfssourcefiles), [`HdfsSource.open`](#hdfssourceopen-2).*

```java 118
private HttpResponse<InputStream> send(URI url) {
    try {
        HttpResponse<InputStream> response =
                http.send(HttpRequest.newBuilder(url).timeout(PATIENCE).build(), BodyHandlers.ofInputStream());
        if (response.statusCode() < 400) {
            return response;
        }
        try (InputStream in = response.body()) {
            String said = new String(in.readNBytes(2000), StandardCharsets.UTF_8);
            throw bad("HDFS từ chối (%d): %s", response.statusCode(), reason(said));
        }
    } catch (IOException e) {
        throw unreachable("Không nối được tới HDFS ở %s:%d", url.getHost(), url.getPort());
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw unreachable("Đang đọc HDFS thì bị dừng");
    }
}
```

- **Dòng 121.** `send` của `HttpClient`: gửi yêu cầu và chờ trả lời.
- **Dòng 132.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `HdfsSource.reason`

*Ai gọi: [`HdfsSource.send`](#hdfssourcesend).*

```java 137
private static String reason(String said) {
    try {
        return JSON.readTree(said).path("RemoteException").path("message").asString(said);
    } catch (JacksonException e) {
        return said;
    }
}
```

### `HdfsSource.url`

*Ai gọi: [`HdfsSource.files`](#hdfssourcefiles), [`HdfsSource.open`](#hdfssourceopen-2).*

```java 145
private static URI url(Config config, String path, String operation) {
    String encoded = Arrays.stream(path.split("/")).map(HdfsSource::encode).collect(Collectors.joining("/"));
    String user = config.username() == null || config.username().isBlank()
            ? ""
            : "&user.name=" + encode(config.username());
    return URI.create((config.tls() ? "https://" : "http://") + config.host() + ":" + config.port() + "/webhdfs/v1"
            + encoded + "?op=" + operation + user);
}
```

- **Dòng 146.** `Arrays.stream(path.split("/")).map(HdfsSource::encode)`: Mã hóa từng đoạn đường dẫn, giữ nguyên dấu `/`. `split` của `String`: cắt chuỗi tại dấu ngăn cách.

### `HdfsSource.encode`

*Ai gọi: [`HdfsSource.url`](#hdfssourceurl).*

```java 154
private static String encode(String text) {
    return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
}
```

- **Dòng 155.** `replace("+", "%20")`: `URLEncoder` viết dấu cách thành `+`, đúng với biểu mẫu nhưng sai với đường dẫn.

### `HdfsSource.join`

*Ai gọi: [`HdfsSource.files`](#hdfssourcefiles).*

```java 158
private static String join(String folder, String name) {
    return name.isEmpty() ? folder : folder.replaceAll("/+$", "") + "/" + name;
}
```

- **Dòng 159.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.

### `HdfsSource.close`

*Ai gọi: [`HdfsSource.open`](#hdfssourceopen-2).*

```java 162
private static void close(InputStream in) {
    try {
        in.close();
    } catch (IOException e) {
        // Chỉ là phần thân của câu chuyển hướng.
    }
}
```

### `HdfsSource.Reader`

Đọc lần lượt từng file. Chỗ đang đọc gồm số dòng đã qua và tên file, ví dụ `120 /kho/part-0001`.

Mười file trong một thư mục trông như một file dài. Chỗ đang đọc gồm số dòng và tên file.

```java 171
private final class Reader implements RowReader {
    private final Config config;
    private final List<Item> files;
    private final String to;
    private int index;
    private RowReader current;
    private List<String> columns;
    private String position;
```

- **Dòng 171.** `implements`: [`RowReader`](dinh-dang.md#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 173.** `files`: danh sách có thứ tự.
- **Dòng 176.** `current`: [`RowReader`](dinh-dang.md#rowreaderjava). Đang đọc một nguồn.

### `HdfsSource.Reader (tạo)`

*Ai gọi: [`HdfsSource.open`](#hdfssourceopen).*

```java 180
Reader(Config config, Part part) {
    this.config = config;
    this.files = files(config);
    this.to = part.to();
    this.position = part.from();
    String from = path(part.from());
    // File xếp theo tên, nên mọi file đứng trước file đang đọc dở đều đã đọc xong.
    while (from != null && index < files.size() && files.get(index).path.compareTo(from) < 0) {
        index++;
    }
    boolean same = index < files.size() && files.get(index).path.equals(from);
    if (index < files.size()) {
        start(same ? rows(part.from()) : 0);
    }
}
```

- **Dòng 182.** [`HdfsSource.files`](#hdfssourcefiles): Các file cần đọc, xếp theo tên.

### `HdfsSource.Reader.start`

*Ai gọi: [`HdfsSource.Reader`](#hdfssourcereader-tạo), [`HdfsSource.Reader.next`](#hdfssourcereadernext).*

```java 196
private void start(long skip) {
    Item file = files.get(index);
    long until = file.path.equals(path(to)) ? rows(to) : Long.MAX_VALUE;
    current = config.format().read(open(config, file.path), file.size, skip, until);
    if (columns == null) {
        columns = current.columns();
    }
    check(
            columns == null || columns.equals(current.columns()),
            "Các file trong thư mục không có cùng những cột: %s",
            file.path);
}
```

- **Dòng 199.** [`Format.read`](dinh-dang.md#formatread): Đọc các dòng từ sau dòng thứ `from` tới hết dòng thứ `to`.
- **Dòng 201.** [`RowReader.columns`](dinh-dang.md#rowreaderjava): Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau.

### `HdfsSource.Reader.columns`

*Làm theo lời hứa của [`RowReader.columns`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 209
@Override
public List<String> columns() {
    return columns;
}
```

### `HdfsSource.Reader.next`

*Làm theo lời hứa của [`RowReader.next`](dinh-dang.md#rowreaderjava). Ai gọi: [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](dinh-dang.md#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 214
@Override
public SourceRow next() {
    while (current != null) {
        SourceRow sourceRow = current.next();
        Item file = files.get(index);
        if (sourceRow != null) {
            position = current.position() + " " + file.path;
            return files.size() == 1
                    ? sourceRow
                    : new SourceRow(
                            file.path + ":" + sourceRow.place(), sourceRow.values(), sourceRow.problem());
        }
        current.close();
        current = null;
        if (file.path.equals(path(to)) || ++index == files.size()) {
            return null;
        }
        start(0);
    }
    return null;
}
```

- **Dòng 217.** [`RowReader.next`](dinh-dang.md#rowreaderjava): Dòng kế tiếp.
- **Dòng 220.** [`RowReader.position`](dinh-dang.md#rowreaderjava): Chỗ ngay sau dòng vừa trả về.
- **Dòng 228.** `if (file.path.equals(path(to)) || ++index == files.size()) {`: Hết file này thì sang file kế, trừ khi đã tới chỗ phải dừng.

### `HdfsSource.Reader.position`

*Làm theo lời hứa của [`RowReader.position`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 236
@Override
public String position() {
    return position;
}
```

### `HdfsSource.Reader.percent`

*Làm theo lời hứa của [`RowReader.percent`](dinh-dang.md#rowreaderpercent). Ai gọi: [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `FormatTest`.*

```java 241
@Override
public int percent() {
    return current == null ? 100 : (index * 100 + current.percent()) / files.size();
}
```

- **Dòng 243.** [`RowReader.percent`](dinh-dang.md#rowreaderpercent): Đã đọc được khoảng bao nhiêu phần trăm, hoặc -1 nếu không biết.

### `HdfsSource.Reader.close`

*Làm theo lời hứa của [`RowReader.close`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext).*

```java 246
@Override
public void close() {
    if (current != null) {
        current.close();
    }
}
```

### `HdfsSource.Reader.path`

*Ai gọi: [`HdfsSource.Reader`](#hdfssourcereader-tạo), [`HdfsSource.Reader.start`](#hdfssourcereaderstart), [`HdfsSource.Reader.next`](#hdfssourcereadernext).*

```java 253
private static String path(String position) {
    return position == null ? null : position.substring(position.indexOf(' ') + 1);
}
```

### `HdfsSource.Reader.rows`

*Ai gọi: [`HdfsSource.Reader`](#hdfssourcereader-tạo), [`HdfsSource.Reader.start`](#hdfssourcereaderstart).*

```java 257
private static long rows(String position) {
    return Long.parseLong(position.substring(0, position.indexOf(' ')));
}
```

### `HdfsSource.hosts`

```java 47
private final AllowedHosts hosts;
```

### `HdfsSource.http`

```java 49
private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();
```

- **Dòng 51.** `followRedirects(HttpClient.Redirect.NEVER)`: HDFS trả lời "nội dung nằm ở máy kia". Tự đi theo thì kẻ xấu chỉ đường tới đâu máy chủ ta đi tới đó, qua mặt [`AllowedHosts`](#allowedhostsjava).

### `HdfsSource.HdfsSource`

```java 54
HdfsSource(AllowedHosts hosts) {
    this.hosts = hosts;
}
```

## `KafkaSource.java`

*Bean, 341 dòng, `ingest/connector/KafkaSource.java`.*

Một topic của Kafka. Đã đọc tới đâu thì ghi cùng giao dịch với dữ liệu trong đồ thị, nên mỗi tin được ghi đúng một lần; số báo lại cho Kafka chỉ để người vận hành Kafka theo dõi.

Mỗi tin Kafka có số thứ tự (*offset*) trong phân vùng của nó. "Đã đọc tới đâu" là một bảng: phân vùng → số kế tiếp.

Cách thường dùng là báo số này cho Kafka giữ. Ở đây ta **tự giữ, cùng giao dịch với dữ liệu**, nên mỗi tin được ghi đúng một lần (*exactly-once*), dù sập máy ở đâu.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `TreeMap` (bảng tra luôn sắp theo khóa).
- Kafka: `CloseOptions` (cách đóng bộ đọc), `ConsumerConfig` (tên các cài đặt của bộ đọc), `ConsumerRecord` (một tin đọc được), `KafkaConsumer` (bộ đọc tin), `OffsetAndMetadata` (đã đọc tới đâu), `KafkaException` (lỗi chung của Kafka), `PartitionInfo` (thông tin một ngăn của chủ đề), `TopicPartition` (chủ đề và số ngăn), `SaslConfigs` (tên các cài đặt đăng nhập), `SslConfigs` (tên các cài đặt mã hóa đường truyền), `ByteArrayDeserializer` (giữ nguyên byte, không đổi).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- JSON (Jackson): `TypeReference` (nói rõ kiểu có `<…>` khi đọc), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Format`](dinh-dang.md#formatjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 39
@Component
public class KafkaSource implements Source<KafkaSource.Config> {
    private static final Logger LOG = LoggerFactory.getLogger(KafkaSource.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration WAIT = Duration.ofMillis(500);
    private static final long PATIENCE = Duration.ofSeconds(60).toNanos();
    /** Khóa và giờ gửi của tin, thêm vào các cột đọc được từ nội dung. */
    public static final String KEY = "~key";

    public static final String TIME = "~time";
```

- **Dòng 39.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 40.** `implements`: [`Source<KafkaSource.Config>`](#sourcejava) (Cách đọc một loại nguồn dữ liệu).
- **Dòng 41.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 42.** `JSON`: đọc và viết JSON.
- **Dòng 43.** `WAIT`: một khoảng thời gian.
- **Dòng 76.** `hosts`: [`AllowedHosts`](#allowedhostsjava). Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo.

### `KafkaSource.Login`

Bốn cách đăng nhập vào Kafka. Mỗi cách là một cặp: tên cơ chế và lớp của Kafka làm việc đó.

```java 50
enum Login {
    NONE(null, null),
    PLAIN("PLAIN", "org.apache.kafka.common.security.plain.PlainLoginModule"),
    SCRAM_SHA_256("SCRAM-SHA-256", "org.apache.kafka.common.security.scram.ScramLoginModule"),
    SCRAM_SHA_512("SCRAM-SHA-512", "org.apache.kafka.common.security.scram.ScramLoginModule");

    private final String mechanism;
    private final String module;

    Login(String mechanism, String module) {
        this.mechanism = mechanism;
        this.module = module;
    }
}
```

- **Dòng 51.** `NONE(null, null),`: Không cần đăng nhập, dùng khi thử trên máy mình.
- **Dòng 52.** `PLAIN("PLAIN"`: Gửi thẳng tên và mật khẩu. Chỉ an toàn khi đường truyền có mã hóa.
- **Dòng 53.** `SCRAM_SHA_256("SCRAM-SHA-256"`: Chứng minh là biết mật khẩu mà không gửi nó đi.

### `KafkaSource.Config`

- `servers`: các máy chủ Kafka, dạng `máy:cổng` cách nhau bằng dấu phẩy
- `newOnly`: lần đầu chỉ đọc những tin gửi từ lúc này, bỏ qua tin đã có

```java 69
public record Config(
        String servers, String topic, boolean newOnly, boolean tls, Login login, String username, Format format) {
```

### `KafkaSource.Config (tạo)`

*Kiểm thử gọi thẳng: `LiveImportsTest`.*

```java 71
public Config {
    login = login == null ? Login.NONE : login;
}
```

### `KafkaSource.type`

*Làm theo lời hứa của [`Source.type`](#sourcejava). Ai gọi: [`DatasourceService`](nguon-khai-bao.md#datasourceservice-tạo).*

```java 82
@Override
public Type type() {
    return Type.KAFKA;
}
```

- **Dòng 82.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `KafkaSource.config`

*Làm theo lời hứa của [`Source.config`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 87
@Override
public Class<Config> config() {
    return Config.class;
}
```

### `KafkaSource.validate`

*Làm theo lời hứa của [`Source.validate`](#sourcejava). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2), [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 92
@Override
public void validate(String space, Config config) {
    check(config.servers() != null && !config.servers().isBlank(), "Chưa có địa chỉ Kafka");
    for (String server : config.servers().split(",")) {
        int colon = server.lastIndexOf(':');
        check(
                colon > 0 && server.strip().matches(".*:\\d{1,5}"),
                "Địa chỉ Kafka '%s' phải có dạng máy:cổng",
                server.strip());
        hosts.require(
                server.substring(0, colon).strip(),
                Integer.parseInt(server.substring(colon + 1).strip()));
    }
    check(config.topic() != null && config.topic().matches("[A-Za-z0-9._-]{1,249}"), "Tên topic không hợp lệ");
    check(config.format() != null, "Chưa chọn định dạng của tin");
    config.format().validate();
    check(
            config.format().kind() != Format.Kind.CSV
                    || !config.format().columns().isEmpty(),
            "Tin viết kiểu CSV thì phải khai báo tên các cột");
}
```

- **Dòng 94.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `KafkaSource.target`

*Làm theo lời hứa của [`Source.target`](#sourcetarget). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2).*

```java 114
@Override
public String target(Config config) {
    return "%s %s %s %s".formatted(config.servers(), config.tls(), config.login(), config.username());
}
```

### `KafkaSource.open`

*Làm theo lời hứa của [`Source.open`](#sourcejava). Ai gọi: [`DatasourceService.open`](nguon-khai-bao.md#datasourceserviceopen-2).*

```java 119
@Override
public RowReader open(String space, Config config, String password, Part part) {
    KafkaConsumer<byte[], byte[]> consumer;
    try {
        consumer = new KafkaConsumer<>(
                options(config, password, part.reader()), new ByteArrayDeserializer(), new ByteArrayDeserializer());
    } catch (KafkaException e) {
        throw bad("Không tạo được kết nối tới Kafka: %s", reason(e));
    }
    try {
        return new Reader(consumer, config, part);
    } catch (KafkaException e) {
        close(consumer);
        throw unreachable("Không đọc được Kafka ở %s: %s", config.servers(), reason(e));
    } catch (RuntimeException e) {
        close(consumer);
        throw e;
    }
}
```

- **Dòng 131.** [`KafkaSource.close`](#kafkasourceclose): Kafka không trả lời thì cũng không chờ lâu, vì không có gì cần báo cho nó.
- **Dòng 132.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `KafkaSource.options`

*Ai gọi: [`KafkaSource.open`](#kafkasourceopen).*

```java 139
private static Map<String, Object> options(Config config, String password, String reader) {
    Map<String, Object> options = new HashMap<>();
    options.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, config.servers());
    options.put(ConsumerConfig.GROUP_ID_CONFIG, "graph-platform-" + reader);
    options.put(ConsumerConfig.CLIENT_ID_CONFIG, "graph-platform-" + reader);
    options.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    options.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "none");
    options.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
    options.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 1000);
    options.put(ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 15_000);
    options.put(ConsumerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10_000);
    options.put(
            "security.protocol",
            (config.login() == Login.NONE ? "" : "SASL_") + (config.tls() ? "SSL" : "PLAINTEXT"));
    if (config.tls()) {
        options.put(SslConfigs.SSL_ENDPOINT_IDENTIFICATION_ALGORITHM_CONFIG, "https");
    }
    if (config.login() != Login.NONE) {
        options.put(SaslConfigs.SASL_MECHANISM, config.login().mechanism);
        options.put(
                SaslConfigs.SASL_JAAS_CONFIG,
                "%s required username=%s password=%s;"
                        .formatted(config.login().module, quoted(config.username()), quoted(password)));
    }
    return options;
}
```

- **Dòng 144.** Không để thư viện tự báo "đã đọc" trong khi ta chưa ghi xong.
- **Dòng 145.** Chỗ cần đọc không còn thì báo lỗi. Hai giá trị kia (`earliest`, `latest`) sẽ âm thầm nhảy chỗ.
- **Dòng 146.** Bên gửi có giao dịch bị hủy thì không đọc những tin đó.
- **Dòng 161.** [`KafkaSource.quoted`](#kafkasourcequoted): Tên và mật khẩu nằm trong một dòng cấu hình, nên dấu nháy trong đó không được làm hỏng dòng này.

### `KafkaSource.quoted`

Tên và mật khẩu nằm trong một dòng cấu hình, nên dấu nháy trong đó không được làm hỏng dòng này.

Một mật khẩu có dấu `"` có thể kết thúc sớm dòng cấu hình và chèn thêm thiết lập khác.

*Ai gọi: [`KafkaSource.options`](#kafkasourceoptions).*

```java 167
private static String quoted(String text) {
    return '"' + (text == null ? "" : text.replace("\\", "\\\\").replace("\"", "\\\"")) + '"';
}
```

### `KafkaSource.close`

Kafka không trả lời thì cũng không chờ lâu, vì không có gì cần báo cho nó.

*Ai gọi: [`KafkaSource.open`](#kafkasourceopen), [`KafkaSource.Reader.close`](#kafkasourcereaderclose).*

```java 172
private static void close(KafkaConsumer<?, ?> consumer) {
    consumer.close(CloseOptions.timeout(Duration.ofSeconds(5)));
}
```

### `KafkaSource.reason`

*Ai gọi: [`KafkaSource.open`](#kafkasourceopen), [`KafkaSource.Reader.next`](#kafkasourcereadernext).*

```java 176
private static String reason(Throwable e) {
    Throwable cause = e;
    while (cause.getCause() != null) {
        cause = cause.getCause();
    }
    return cause.getMessage();
}
```

### `KafkaSource.Reader`

```java 184
private final class Reader implements RowReader {
    private final KafkaConsumer<byte[], byte[]> consumer;
    private final Config config;
    private final boolean live;
    /** Partition → tin kế tiếp cần đọc. Đây là chỗ đang đọc. */
    private final Map<Integer, Long> next = new TreeMap<>();

    private final Map<TopicPartition, Long> ends;
    private Iterator<ConsumerRecord<byte[], byte[]>> waiting =
            List.<ConsumerRecord<byte[], byte[]>>of().iterator();
    /** Câu báo về những tin Kafka đã xóa trước khi kịp đọc. */
    private final Iterator<SourceRow> lost;

    private final long first;
```

- **Dòng 184.** `implements`: [`RowReader`](dinh-dang.md#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 185.** `consumer`: bộ đọc tin.
- **Dòng 192.** `waiting`: lấy từng phần tử một, không cần có sẵn tất cả.

### `KafkaSource.Reader (tạo)`

*Ai gọi: [`KafkaSource.open`](#kafkasourceopen).*

```java 199
Reader(KafkaConsumer<byte[], byte[]> consumer, Config config, Part part) {
    this.consumer = consumer;
    this.config = config;
    this.live = part.live();
    List<PartitionInfo> partitions = consumer.partitionsFor(config.topic());
    check(partitions != null && !partitions.isEmpty(), "Kafka không có topic '%s'", config.topic());
    // Kafka tự nói các máy chủ của nó nằm ở đâu, nên phải xem lại những địa chỉ đó.
    partitions.stream()
            .map(PartitionInfo::leader)
            .filter(node -> node != null && !node.isEmpty())
            .distinct()
            .forEach(node -> hosts.require(node.host(), node.port()));
    List<TopicPartition> all = partitions.stream()
            .map(info -> new TopicPartition(info.topic(), info.partition()))
            .toList();
    consumer.assign(all);
    Map<TopicPartition, Long> starts = consumer.beginningOffsets(all);
    ends = consumer.endOffsets(all);
    Map<Integer, Long> from = part.from() == null
            ? Map.of()
            : JSON.readValue(part.from(), new TypeReference<Map<Integer, Long>>() {});
    List<SourceRow> missed = new ArrayList<>();
    for (TopicPartition partition : all) {
        long start = starts.get(partition);
        long at = start;
        if (from.containsKey(partition.partition())) {
            at = from.get(partition.partition());
        } else if (config.newOnly() && from.isEmpty()) {
            // Partition mới thêm sau lần đọc trước thì vẫn đọc từ đầu, kể cả khi chỉ lấy tin mới.
            at = ends.get(partition);
        }
        check(
                at <= ends.get(partition),
                "Topic '%s' đã được tạo lại nên không đọc tiếp được, hãy chạy lại từ đầu",
                config.topic());
        if (at < start) {
            missed.add(SourceRow.broken(
                    partition.partition() + ":" + at,
                    "",
                    "Kafka đã xóa các tin từ số " + at + " tới " + (start - 1) + " trước khi kịp đọc"));
            at = start;
        }
        consumer.seek(partition, at);
        next.put(partition.partition(), at);
    }
    lost = missed.iterator();
    first = sum(next);
}
```

- **Dòng 209.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 214.** `consumer.assign(all);`: Tự nhận phân vùng, không dùng cơ chế chia nhóm của Kafka. Chỉ có một người đọc nên không cần chia.
- **Dòng 230.** `check(`: Đã đọc tới tin 5000 mà topic chỉ có 10 tin: ai đó đã xóa và tạo lại topic.
- **Dòng 235.** `missed.add(SourceRow.broken(`: Kafka chỉ giữ tin vài ngày. Tin đã mất thì hiện thành một dòng hỏng để người dùng biết, không im lặng bỏ qua.

### `KafkaSource.Reader.columns`

*Làm theo lời hứa của [`RowReader.columns`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 248
@Override
public List<String> columns() {
    return null;
}
```

### `KafkaSource.Reader.next`

*Làm theo lời hứa của [`RowReader.next`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](dinh-dang.md#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác. Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 253
@Override
public SourceRow next() {
    if (lost.hasNext()) {
        return lost.next();
    }
    try {
        long giveUp = System.nanoTime() + PATIENCE;
        while (true) {
            while (waiting.hasNext()) {
                ConsumerRecord<byte[], byte[]> message = waiting.next();
                next.put(message.partition(), message.offset() + 1);
                // Tin không có nội dung là cách Kafka báo khóa này đã bị xóa.
                if (message.value() != null) {
                    return row(message);
                }
            }
            if (!live && ended()) {
                return null;
            }
            waiting = consumer.poll(WAIT).iterator();
            if (live && !waiting.hasNext()) {
                return null;
            }
            if (waiting.hasNext()) {
                giveUp = System.nanoTime() + PATIENCE;
            } else if (System.nanoTime() > giveUp) {
                throw unreachable("Kafka không gửi thêm tin nào dù topic '%s' chưa hết", config.topic());
            }
        }
    } catch (KafkaException e) {
        throw unreachable("Đang đọc Kafka thì gặp lỗi: %s", reason(e));
    }
}
```

- **Dòng 259.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 265.** `if (message.value() != null) {`: Tin rỗng là "bia mộ" báo xóa, không phải dữ liệu.
- **Dòng 269.** `if (!live && ended()) {`: Không chạy suốt thì dừng ở cuối **lúc mở ra**. Không có dòng này, topic nhận tin liên tục sẽ đọc mãi.

### `KafkaSource.Reader.ended`

*Ai gọi: [`KafkaSource.Reader.next`](#kafkasourcereadernext).*

```java 287
private boolean ended() {
    return ends.entrySet().stream().allMatch(end -> consumer.position(end.getKey()) >= end.getValue());
}
```

- **Dòng 288.** `allMatch` của `Stream`: có phải tất cả đều thỏa không. `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

### `KafkaSource.Reader.row`

*Ai gọi: [`KafkaSource.Reader.next`](#kafkasourcereadernext).*

```java 291
private SourceRow row(ConsumerRecord<byte[], byte[]> message) {
    SourceRow sourceRow = config.format().parse(message.partition() + ":" + message.offset(), message.value());
    if (sourceRow.problem() != null) {
        return sourceRow;
    }
    Map<String, Object> values = new LinkedHashMap<>(sourceRow.values());
    if (message.key() != null) {
        values.put(
                KEY,
                new String(message.key(), Format.charset(config.format().charset())));
    }
    values.put(TIME, message.timestamp());
    return SourceRow.of(sourceRow.place(), values);
}
```

- **Dòng 292.** [`Format.parse`](dinh-dang.md#formatparse): Đọc một tin chỉ gồm một dòng.

### `KafkaSource.Reader.position`

*Làm theo lời hứa của [`RowReader.position`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 306
@Override
public String position() {
    return JSON.writeValueAsString(next);
}
```

### `KafkaSource.Reader.percent`

*Làm theo lời hứa của [`RowReader.percent`](dinh-dang.md#rowreaderpercent). Ai gọi: [`HdfsSource.Reader.percent`](#hdfssourcereaderpercent), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `FormatTest`.*

```java 311
@Override
public int percent() {
    if (live) {
        return -1;
    }
    long all = ends.values().stream().mapToLong(Long::longValue).sum() - first;
    return all <= 0 ? 100 : (int) Math.min(100, (sum(next) - first) * 100 / all);
}
```

- **Dòng 316.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.

### `KafkaSource.Reader.sum`

*Ai gọi: [`KafkaSource.Reader`](#kafkasourcereader-tạo), [`KafkaSource.Reader.percent`](#kafkasourcereaderpercent).*

```java 320
private static long sum(Map<Integer, Long> offsets) {
    return offsets.values().stream().mapToLong(Long::longValue).sum();
}
```

### `KafkaSource.Reader.written`

*Làm theo lời hứa của [`RowReader.written`](dinh-dang.md#rowreaderwritten). Ai gọi: [`Importer.Run.pass`](nap.md#importerrunpass).*

```java 324
@Override
public void written() {
    Map<TopicPartition, OffsetAndMetadata> offsets = new HashMap<>();
    next.forEach((partition, offset) ->
            offsets.put(new TopicPartition(config.topic(), partition), new OffsetAndMetadata(offset)));
    consumer.commitAsync(offsets, (done, error) -> {
        if (error != null) {
            LOG.debug("Kafka chưa nhận số đã đọc tới của topic {}", config.topic(), error);
        }
    });
}
```

- **Dòng 327.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 329.** `consumer.commitAsync(offsets, (done, error) -> {`: Báo cho Kafka chỉ để công cụ theo dõi hiện đúng độ trễ. Báo hỏng cũng không sao.

### `KafkaSource.Reader.close`

*Làm theo lời hứa của [`RowReader.close`](dinh-dang.md#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](#hdfssourcereadernext), [`HdfsSource.Reader.close`](#hdfssourcereaderclose).*

```java 336
@Override
public void close() {
    KafkaSource.close(consumer);
}
```

### `KafkaSource.hosts`

```java 76
private final AllowedHosts hosts;
```

### `KafkaSource.KafkaSource`

```java 78
KafkaSource(AllowedHosts hosts) {
    this.hosts = hosts;
}
```

## `Source.java`

*Interface, 48 dòng, `ingest/connector/Source.java`.*

Cách đọc một loại nguồn dữ liệu. Thêm một loại nguồn là thêm một lớp thực hiện interface này.

Mẫu *Strategy*. Năm loại nguồn, năm lớp, cùng một hình dạng. Muốn đọc thêm Google Sheets thì viết lớp thứ sáu, thêm một giá trị vào [`Source.Type`](#sourcejava), phần còn lại chạy được ngay.

- `<C>`: cấu hình của loại nguồn này, không gồm mật khẩu

**Dùng của dự án:** [`RowReader`](dinh-dang.md#rowreaderjava).

### Khai báo

```java 10
public interface Source<C> {
```

- **Dòng 10.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `Source.Type`

Dữ liệu lấy từ đâu.

```java 12
enum Type {
    FILE,
    HDFS,
    DATABASE,
    KAFKA,
    GRAPH
}
```

### `Source.Part`

Đọc phần nào của nguồn.

- `from`: chỗ đã đọc tới ở lần trước, null là đọc từ đầu
- `to`: chỗ phải dừng, null là đọc tới hết
- `live`: đọc hết rồi thì chờ dữ liệu mới
- `reader`: tên của việc đang đọc, để máy chủ nguồn biết ai đang nối tới

"Đọc từ đâu tới đâu". `from` và `to` là chuỗi mà chính nguồn đó đã viết ra qua [`RowReader.position`](dinh-dang.md#rowreaderjava), không ai khác hiểu.

```java 28
record Part(String from, String to, boolean live, String reader) {
```

### `Source.Part.all`

*Ai gọi: [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.open`](ra-ngoai.md#exportserviceopen), [`FileImportService.open`](tu-bang.md#fileimportserviceopen). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 29
public static Part all(String reader) {
    return new Part(null, null, false, reader);
}
```

### `Source.target`

Mật khẩu của nguồn được gửi tới đâu, với tên nào. Null là loại nguồn này không có mật khẩu.

Nơi mật khẩu sẽ được gửi tới. Đổi nơi này thì phải nhập lại mật khẩu, xem [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure).

*Người làm thật: [`DatabaseSource.target`](#databasesourcetarget), [`KafkaSource.target`](#kafkasourcetarget). Ai gọi: [`DatasourceService.configure`](nguon-khai-bao.md#datasourceserviceconfigure-2).*

```java 42
default String target(C config) {
    return null;
}
```

### `Source.type`

```java 34
Type type();
```

### `Source.config`

```java 36
Class<C> config();
```

### `Source.validate`

```java 39
void validate(String space, C config);
```

### `Source.open`

```java 47
RowReader open(String space, C config, String password, Part part);
```

## `TableMetadataReader.java`

*Lớp, 148 dòng, `ingest/connector/TableMetadataReader.java`.*

Hỏi cơ sở dữ liệu xem một bảng có những cột nào, khóa nào. Chỉ đọc phần khai báo, không đọc dòng nào.

Hỏi "bảng này trông thế nào" qua `DatabaseMetaData` của JDBC. Nhờ vậy không phải viết riêng câu hỏi cho từng hãng.

**Mượn từ thư viện**

- Nói chuyện với SQL (JDBC): `Connection` (một kết nối tới SQL), `DatabaseMetaData` (hỏi SQL có những bảng, cột, khóa nào), `ResultSet` (các dòng SQL trả về), `SQLException` (lỗi từ SQL), `Types` (mã số các kiểu cột).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `TreeMap` (bảng tra luôn sắp theo khóa).

**Dùng của dự án:** [`DatabaseTable.Column`](#databasetablejava), [`DatabaseTable.ForeignKey`](#databasetablejava), [`DatabaseTable.Name`](#databasetablejava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 22
final class TableMetadataReader {
    /** Số có nhiều chữ số hơn thế thì không vừa kiểu LONG. */
    private static final int LONGEST_WHOLE = 18;
```

- **Dòng 34.** `about`: hỏi SQL có những bảng, cột, khóa nào.

### `TableMetadataReader.Half`

Một khóa ngoại đang đọc dở: mỗi dòng trả về chỉ nói về một cột.

```java 27
private record Half(Name target, TreeMap<Integer, String> columns, TreeMap<Integer, String> targetColumns) {
```

### `TableMetadataReader.Half.done`

*Ai gọi: [`TableMetadataReader.foreignKeys`](#tablemetadatareaderforeignkeys).*

```java 28
ForeignKey done() {
    return new ForeignKey(List.copyOf(columns.values()), target, List.copyOf(targetColumns.values()));
}
```

### `TableMetadataReader (tạo)`

*Ai gọi: [`DatabaseSource.describe`](#databasesourcedescribe). Kiểm thử gọi thẳng: `H2Tables`.*

```java 36
TableMetadataReader(Connection connection) throws SQLException {
    this.catalog = connection.getCatalog();
    this.about = connection.getMetaData();
}
```

### `TableMetadataReader.read`

*Ai gọi: [`DatabaseSource.describe`](#databasesourcedescribe). Kiểm thử gọi thẳng: `H2Tables`.*

```java 41
DatabaseTable read(Name name) throws SQLException {
    List<Column> columns = columns(name);
    if (columns.isEmpty()) {
        throw missing("Không có bảng '%s', hoặc tài khoản này không được xem nó", name);
    }
    // Trình điều khiển xếp khóa ngoại theo tên bảng ở đầu kia. Xếp lại theo cột, vì cột đứng trước thường là đầu đi
    // của quan hệ.
    List<String> order = columns.stream().map(Column::name).toList();
    List<ForeignKey> links = foreignKeys(name).stream()
            .sorted(Comparator.comparingInt(
                    key -> order.indexOf(key.columns().getFirst())))
            .toList();
    return new DatabaseTable(name, columns, primaryKey(name), links);
}
```

- **Dòng 50.** `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 51.** `getFirst` của `List`: phần tử đầu.

### `TableMetadataReader.columns`

*Ai gọi: [`TableMetadataReader.read`](#tablemetadatareaderread).*

```java 56
private List<Column> columns(Name name) throws SQLException {
    Map<Integer, Column> found = new TreeMap<>();
    try (ResultSet rows = about.getColumns(catalog, schemaPattern(name), pattern(name.table()), "%")) {
        while (rows.next()) {
            // Trình điều khiển nào không hiểu dấu thoát thì có thể trả về cả bảng có tên na ná.
            if (!name.table().equals(rows.getString("TABLE_NAME"))) {
                continue;
            }
            String column = rows.getString("COLUMN_NAME");
            found.put(
                    rows.getInt("ORDINAL_POSITION"),
                    new Column(
                            column,
                            type(
                                    rows.getInt("DATA_TYPE"),
                                    rows.getString("TYPE_NAME"),
                                    rows.getInt("COLUMN_SIZE"),
                                    rows.getInt("DECIMAL_DIGITS")),
                            rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls));
        }
    }
    return List.copyOf(found.values());
}
```

- **Dòng 58.** [`TableMetadataReader.pattern`](#tablemetadatareaderpattern): `getColumns` coi gạch dưới và phần trăm là ký tự thay thế, nên tên bảng phải được thoát trước.
- **Dòng 61.** `if (!name.table().equals(rows.getString("TABLE_NAME"))) {`: `getColumns` nhận **mẫu**, không nhận tên. `don_hang` cũng khớp `donXhang` vì gạch dưới nghĩa là một ký tự bất kỳ.
- **Dòng 67.** [`DatabaseTable.Column`](#databasetablecolumn-tạo-2): Cột của cơ sở dữ liệu: kiểu đã được khai báo sẵn.

### `TableMetadataReader.primaryKey`

*Ai gọi: [`TableMetadataReader.read`](#tablemetadatareaderread).*

```java 80
private List<String> primaryKey(Name name) throws SQLException {
    Map<Integer, String> found = new TreeMap<>();
    try (ResultSet rows = about.getPrimaryKeys(catalog, schema(name), name.table())) {
        while (rows.next()) {
            found.put(rows.getInt("KEY_SEQ"), rows.getString("COLUMN_NAME"));
        }
    }
    return List.copyOf(found.values());
}
```

### `TableMetadataReader.foreignKeys`

*Ai gọi: [`TableMetadataReader.read`](#tablemetadatareaderread).*

```java 90
private List<ForeignKey> foreignKeys(Name name) throws SQLException {
    Map<String, Half> found = new LinkedHashMap<>();
    int unnamed = 0;
    try (ResultSet rows = about.getImportedKeys(catalog, schema(name), name.table())) {
        while (rows.next()) {
            int at = rows.getInt("KEY_SEQ");
            Name target = new Name(rows.getString("PKTABLE_SCHEM"), rows.getString("PKTABLE_NAME"));
            String key = rows.getString("FK_NAME");
            // Khóa ngoại được phép không có tên, khi đó cột đầu tiên của nó mở ra một khóa mới.
            if (key == null) {
                key = "#" + (at == 1 ? ++unnamed : unnamed);
            }
            Half half = found.computeIfAbsent(key, _ -> new Half(target, new TreeMap<>(), new TreeMap<>()));
            half.columns().put(at, rows.getString("FKCOLUMN_NAME"));
            half.targetColumns().put(at, rows.getString("PKCOLUMN_NAME"));
        }
    }
    List<ForeignKey> all = new ArrayList<>();
    found.values().forEach(half -> all.add(half.done()));
    return all;
}
```

- **Dòng 102.** Khóa ngoại hai cột được trả về thành hai dòng. Gom lại theo tên khóa. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `TableMetadataReader.schema`

*Ai gọi: [`TableMetadataReader.primaryKey`](#tablemetadatareaderprimarykey), [`TableMetadataReader.foreignKeys`](#tablemetadatareaderforeignkeys).*

```java 112
private static String schema(Name name) {
    return name.schema().isEmpty() ? null : name.schema();
}
```

### `TableMetadataReader.schemaPattern`

*Ai gọi: [`TableMetadataReader.columns`](#tablemetadatareadercolumns).*

```java 116
private String schemaPattern(Name name) throws SQLException {
    return name.schema().isEmpty() ? null : pattern(name.schema());
}
```

### `TableMetadataReader.pattern`

`getColumns` coi gạch dưới và phần trăm là ký tự thay thế, nên tên bảng phải được thoát trước.

*Ai gọi: [`TableMetadataReader.columns`](#tablemetadatareadercolumns), [`TableMetadataReader.schemaPattern`](#tablemetadatareaderschemapattern).*

```java 121
private String pattern(String name) throws SQLException {
    String escape = about.getSearchStringEscape();
    if (escape == null || escape.isEmpty()) {
        return name;
    }
    return name.replace(escape, escape + escape).replace("_", escape + "_").replace("%", escape + "%");
}
```

### `TableMetadataReader.type`

*Ai gọi: [`TableMetadataReader.columns`](#tablemetadatareadercolumns).*

```java 129
static DataType type(int jdbc, String name, int size, int digits) {
    // Mỗi hãng báo kiểu này một cách: OTHER, BINARY, CHAR.
    if ("uuid".equalsIgnoreCase(name)) {
        return DataType.UUID;
    }
    return switch (jdbc) {
        case Types.BOOLEAN -> DataType.BOOLEAN;
        case Types.BIT -> size <= 1 ? DataType.BOOLEAN : DataType.TEXT;
        case Types.TINYINT, Types.SMALLINT, Types.INTEGER, Types.BIGINT -> DataType.LONG;
        // Oracle khai báo NUMBER trống thì không có số chữ số; coi là số lẻ cho chắc.
        case Types.NUMERIC, Types.DECIMAL ->
            digits == 0 && size > 0 && size <= LONGEST_WHOLE ? DataType.LONG : DataType.DOUBLE;
        case Types.REAL, Types.FLOAT, Types.DOUBLE -> DataType.DOUBLE;
        case Types.DATE, Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> DataType.DATE;
        case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> DataType.BLOB;
        case Types.ARRAY, Types.STRUCT, Types.REF, Types.REF_CURSOR -> null;
        default -> DataType.TEXT;
    };
}
```

- **Dòng 139.** `case Types.NUMERIC, Types.DECIMAL ->`: Không có phần lẻ và tối đa 18 chữ số thì vừa kiểu số nguyên.

### `TableMetadataReader.catalog`

```java 33
private final String catalog;
```

### `TableMetadataReader.about`

```java 34
private final DatabaseMetaData about;
```

## `UploadStorage.java`

*Bean, 103 dòng, `ingest/connector/UploadStorage.java`.*

Các file người dùng tải lên. Tên file trên đĩa do máy chủ đặt.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `OutputStream` (dòng byte để ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Ngày giờ: `Duration` (một khoảng thời gian), `Instant` (một thời điểm, không tùy múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Set` (tập hợp không trùng), `UUID` (mã ngẫu nhiên không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Lõi Spring: `DataSize` (dung lượng, đọc được `20MB`).

### Khai báo

```java 23
@Component
public class UploadStorage {
    private static final Duration UNUSED_KEPT = Duration.ofDays(1);
    private static final String ID = "[0-9a-f-]{36}";

    private final Path directory;
    private final DataSize limit;
```

- **Dòng 23.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** `UNUSED_KEPT`: một khoảng thời gian.
- **Dòng 26.** `private static final String ID = "[0-9a-f-]{36}";`: Mã file là UUID do máy chủ đặt. Người dùng gửi `../../etc/passwd` thì không khớp mẫu này. Tên của kiểu tấn công đó: *path traversal*.
- **Dòng 28.** `directory`: đường dẫn tới một file.
- **Dòng 29.** `limit`: dung lượng, đọc được `20MB`.

### `UploadStorage (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 31
UploadStorage(
        @Value("${graph.ingest.directory:./data/ingest}") Path root,
        @Value("${graph.ingest.upload-limit:2GB}") DataSize limit)
        throws IOException {
    this.directory =
            Files.createDirectories(root.toAbsolutePath().normalize().resolve("uploads"));
    this.limit = limit;
}
```

- **Dòng 32.** [`@Value`](../annotation.md#value) trên `root`: Lấy cài đặt `graph.ingest.directory`, không đặt thì lấy `./data/ingest`.
- **Dòng 33.** [`@Value`](../annotation.md#value) trên `limit`: Lấy cài đặt `graph.ingest.upload-limit`, không đặt thì lấy `2GB`.
- **Dòng 36.** `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi. `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này. `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `UploadStorage.receive`

Cất một file tải lên, trả về mã của nó.

*Ai gọi: [`UploadService.receive`](nguon-khai-bao.md#uploadservicereceive), [`UploadService.receiveTables`](nguon-khai-bao.md#uploadservicereceivetables). Kiểm thử gọi thẳng: `Sheets`, `SpeedCheck`.*

```java 41
public String receive(InputStream in) throws IOException {
    String id = UUID.randomUUID().toString();
    Path file = directory.resolve(id);
    try (OutputStream out = Files.newOutputStream(file)) {
        byte[] buffer = new byte[1 << 16];
        long total = 0;
        for (int size; (size = in.read(buffer)) > 0; ) {
            total += size;
            if (total > limit.toBytes()) {
                throw bad("File lớn quá %d MB", limit.toMegabytes());
            }
            out.write(buffer, 0, size);
        }
        if (total == 0) {
            throw bad("File trống");
        }
    } catch (IOException | RuntimeException e) {
        Files.deleteIfExists(file);
        throw e;
    }
    return id;
}
```

- **Dòng 42.** `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.
- **Dòng 45.** `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 49.** `if (total > limit.toBytes()) {`: Đếm trong lúc ghi. Không tin vào kích thước mà trình duyệt khai, vì khai sao cũng được.
- **Dòng 58.** `Files.deleteIfExists(file);`: Mạng đứt giữa chừng thì xóa phần đã nhận. `deleteIfExists` của `Files`: xóa file nếu có.

### `UploadStorage.file`

*Ai gọi: [`FileSource.validate`](#filesourcevalidate), [`FileSource.open`](#filesourceopen), [`UploadService.receive`](nguon-khai-bao.md#uploadservicereceive), [`UploadService.receiveTables`](nguon-khai-bao.md#uploadservicereceivetables), [`UploadService.text`](nguon-khai-bao.md#uploadservicetext). Kiểm thử gọi thẳng: `IngestApiTest`.*

```java 64
public Path file(String id) {
    if (id == null || !id.matches(ID)) {
        throw bad("Chưa tải file lên");
    }
    Path file = directory.resolve(id);
    if (!Files.isRegularFile(file)) {
        throw missing("File đã tải lên không còn trên máy chủ, hãy tải lại");
    }
    return file;
}
```

### `UploadStorage.delete`

*Ai gọi: [`DatasourceService.afterFileUnused`](nguon-khai-bao.md#datasourceserviceafterfileunused), [`UploadService.receive`](nguon-khai-bao.md#uploadservicereceive), [`UploadService.receiveTables`](nguon-khai-bao.md#uploadservicereceivetables).*

```java 75
public void delete(String id) {
    if (id != null && id.matches(ID)) {
        delete(directory.resolve(id));
    }
}
```

### `UploadStorage.deleteUnused`

Xóa những file tải lên rồi mà không tạo nguồn.

*Ai gọi: [`DatasourceService.deleteUnusedFiles`](nguon-khai-bao.md#datasourceservicedeleteunusedfiles).*

```java 82
public void deleteUnused(Set<String> used) throws IOException {
    Instant oldest = Instant.now().minus(UNUSED_KEPT);
    List<Path> files;
    try (Stream<Path> list = Files.list(directory)) {
        files = list.filter(file -> !used.contains(file.getFileName().toString()))
                .toList();
    }
    for (Path file : files) {
        if (Files.getLastModifiedTime(file).toInstant().isBefore(oldest)) {
            delete(file);
        }
    }
}
```

- **Dòng 85.** `list` của `Files`: liệt kê thư mục. Phải đóng lại sau khi dùng.
- **Dòng 90.** `Files.getLastModifiedTime(file).toInstant().isBefore(oldest)`: Chờ một ngày. Người dùng có thể vừa tải lên và đang điền tiếp các ô.

### `UploadStorage.delete (2)`

*Ai gọi: [`UploadStorage.delete`](#uploadstoragedelete), [`UploadStorage.deleteUnused`](#uploadstoragedeleteunused).*

```java 96
private static void delete(Path file) {
    try {
        Files.deleteIfExists(file);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

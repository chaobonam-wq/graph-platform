# Đổi đỉnh, cạnh thành byte

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 6 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`CurrentStore.java`](#currentstorejava) | Bean | Kho mà một đồ thị đang dùng ngay lúc này. |
| [`ElementCodec.java`](#elementcodecjava) | Lớp | Đổi đỉnh và cạnh thành khóa và giá trị của RocksDB, rồi đổi ngược lại. |
| [`ElementRows.java`](#elementrowsjava) | Lớp | Liệt kê mọi dòng mà một đỉnh hoặc cạnh chiếm trong RocksDB. |
| [`LazyProperties.java`](#lazypropertiesjava) | Lớp | Thuộc tính của một đỉnh hoặc cạnh, chỉ được giải mã khi có người xem tới. |
| [`RowScanner.java`](#rowscannerjava) | Lớp | Đọc các dòng của kho thành `Stream`, bên nhận lấy tới đâu thì đọc tới đó chứ không nạp hết vào bộ nhớ. |
| [`StoredElement.java`](#storedelementjava) | Record | Một đỉnh hoặc cạnh kèm những gì cần để ghi xuống. |

## `CurrentStore.java`

*Bean, 42 dòng, `graphdata/storage/CurrentStore.java`.*

Kho mà một đồ thị đang dùng ngay lúc này. Xóa hết dữ liệu hay khôi phục bản sao đều đổi đồ thị sang kho khác, nên phải hỏi lại mỗi lần.

Đối tượng `Graph` mà bạn đang cầm có thể đã cũ. Trong lúc đó ai đó bấm "Khôi phục bản sao lưu", và đồ thị chuyển sang một kho khác. Lớp này luôn hỏi lại danh mục.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`GraphStore`](../store/kho.md#graphstorejava).

### Khai báo

```java 16
@Component
public class CurrentStore {
    private final GraphCatalog graphs;
    private final GraphStoreAccess storage;
    private final SchemaCatalog schemas;

    CurrentStore(GraphCatalog graphs, GraphStoreAccess storage, SchemaCatalog schemas) {
        this.graphs = graphs;
        this.storage = storage;
        this.schemas = schemas;
    }
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 19.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.
- **Dòng 20.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 22.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 23.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `CurrentStore.graph`

Bản mới nhất trong danh mục của đồ thị này.

*Ai gọi: [`GraphSessions.reading`](phien.md#graphsessionsreading), [`GraphSessions.writing`](phien.md#graphsessionswriting), [`CurrentStore.of`](#currentstoreof), [`CurrentStore.useLatestSchema`](#currentstoreuselatestschema).*

```java 29
public Graph graph(Graph graph) {
    return graphs.find(graph.id()).orElseThrow(() -> missing("Đồ thị '%s' vừa bị xóa", graph.name()));
}
```

- **Dòng 30.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `CurrentStore.of`

*Ai gọi: [`GraphStatistics.count`](dich-vu.md#graphstatisticscount), [`GraphStatistics.storage`](dich-vu.md#graphstatisticsstorage), [`GraphStatistics.describe`](dich-vu.md#graphstatisticsdescribe), [`DataSweep.eachOf`](bao-tri.md#datasweepeachof), [`OutboxService.first`](bao-tri.md#outboxservicefirst), [`OutboxService.sent`](bao-tri.md#outboxservicesent) và 1 chỗ khác.*

```java 33
public GraphStore of(Graph graph) {
    return storage.store(graph(graph));
}
```

- **Dòng 34.** [`CurrentStore.graph`](#currentstoregraph): Bản mới nhất trong danh mục của đồ thị này.

### `CurrentStore.useLatestSchema`

Từ lúc hàm này trả về, mọi lần ghi đều theo schema mới nhất.

Gọi trước khi quét dữ liệu cũ. Sau dòng này không còn ai đang ghi bằng schema cũ, nên quét một lượt là đủ.

*Ai gọi: [`DataSweep.eachOf`](bao-tri.md#datasweepeachof), [`DataSweep.removeRows`](bao-tri.md#datasweepremoverows), [`OutboxService.change`](bao-tri.md#outboxservicechange).*

```java 38
public void useLatestSchema(Graph graph) {
    Graph now = graph(graph);
    storage.store(now).useSchema(schemas.of(now).version());
}
```

- **Dòng 40.** [`GraphStore.useSchema`](../store/kho.md#graphstoreuseschema): Chờ mọi giao dịch đang ghi chạy xong rồi mới chuyển sang phiên bản schema mới. [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.

## `ElementCodec.java`

*Lớp, 186 dòng, `graphdata/storage/ElementCodec.java`.*

Đổi đỉnh và cạnh thành khóa và giá trị của RocksDB, rồi đổi ngược lại. Mọi hiểu biết về cách xếp byte nằm ở đây.

```text
VERTEX   ID đỉnh                                          → nội dung
OUT      ID nguồn, số loại cha, số loại, sắp xếp, ID đích → nội dung
IN       ID đích, số loại cha, số loại, sắp xếp, ID nguồn → nội dung
LABEL    đỉnh hay cạnh, số loại, khóa ở VERTEX hoặc OUT   → trống
INDEX    số chỉ mục, các giá trị, khóa ở VERTEX hoặc OUT  → trống
INDEX    số chỉ mục, các giá trị (loại UNIQUE)            → khóa ở VERTEX hoặc OUT
EXPIRY   lúc hết hạn, đỉnh hay cạnh, khóa ở VERTEX hoặc OUT → trống
```

Lớp duy nhất biết một đỉnh thành byte ra sao. Bảng ở đầu lớp là **đặc tả định dạng dữ liệu** của cả sản phẩm.

Ví dụ khóa của An ở bảng `VERTEX` là giá trị `"1:An"` qua [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava). Khóa của cạnh An → Bình ở bảng `OUT` là:

```text
"1:An" | 0001 | 0001 | (khóa sắp xếp nếu có) | "1:Bình"
nguồn    cha    loại                            đích
```

Vì nguồn đứng đầu, "mọi cạnh của An" là một đoạn. Vì loại đứng thứ hai, "mọi lần chuyển tiền của An" là một đoạn nhỏ hơn nằm trong đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Element`](kieu.md#elementjava), [`Vertex`](kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava), [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava).

### Khai báo

```java 28
public final class ElementCodec {
    private static final byte VERTEX = 0;
    private static final byte EDGE = 1;
    private static final byte HAS_EXPIRY = 1;

    private ElementCodec() {}
```

- **Dòng 29.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 31.** `private static final byte HAS_EXPIRY = 1;`: Đa số đỉnh không có hạn sống. Một byte 0 hoặc 1 cho biết có 8 byte giờ hết hạn theo sau không, đỡ tốn 8 byte cho mỗi đỉnh.

### `ElementCodec.vertexKey`

*Ai gọi: [`ElementVisibility.end`](doc.md#elementvisibilityend), [`LabelReader.candidates`](doc.md#labelreadercandidates), [`LabelReader.behind`](doc.md#labelreaderbehind), [`VertexReader.find`](doc.md#vertexreaderfind), [`ElementCodec.key`](#elementcodeckey), [`ElementRows.of`](#elementrowsof) và 2 chỗ khác. Kiểm thử gọi thẳng: `Fixture`.*

```java 35
public static byte[] vertexKey(Object id) {
    return new ByteWriter().value(id).bytes();
}
```

- **Dòng 36.** [`ByteWriter.value`](../store/byte-va-nhat-ky.md#bytewritervalue): Giá trị kèm kiểu của nó.

### `ElementCodec.vertexId`

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep), [`LabelCleanupJob.run`](bao-tri.md#labelcleanupjobrun), [`ElementCodec.vertex`](#elementcodecvertex).*

```java 39
public static Object vertexId(byte[] vertexKey) {
    return new ByteReader(vertexKey).value();
}
```

### `ElementCodec.outKey`

*Ai gọi: [`AdjacencyReader.keyOf`](doc.md#adjacencyreaderkeyof), [`EdgeReader.find`](doc.md#edgereaderfind), [`LabelReader.behind`](doc.md#labelreaderbehind), [`ElementCodec.key`](#elementcodeckey), [`ElementRows.of`](#elementrowsof), [`ElementLocks.edge`](ghi.md#elementlocksedge) và 1 chỗ khác.*

```java 43
public static byte[] outKey(EdgeId id) {
    return edgeKey(id.source(), id, id.target());
}
```

### `ElementCodec.inKey`

*Ai gọi: [`AdjacencyReader.keyOf`](doc.md#adjacencyreaderkeyof), [`ElementRows.of`](#elementrowsof).*

```java 47
public static byte[] inKey(EdgeId id) {
    return edgeKey(id.target(), id, id.source());
}
```

- **Dòng 48.** `edgeKey(id.target(), id, id.source())`: Cùng một hàm, chỉ đảo hai đầu.

### `ElementCodec.key`

Khóa ở bảng chính: VERTEX với đỉnh, OUT với cạnh.

*Ai gọi: [`ElementCodec.labelKey`](#elementcodeclabelkey), [`ElementCodec.expiryKey`](#elementcodecexpirykey), [`ElementRows.of`](#elementrowsof-2).*

```java 52
static byte[] key(Element element) {
    return switch (element) {
        case Vertex vertex -> vertexKey(vertex.id());
        case Edge edge -> outKey(edge.id());
    };
}
```

- **Dòng 53.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `ElementCodec.edgesOf`

Phần đầu khóa của mọi cạnh gắn với một đỉnh. `label` là null thì gồm mọi loại; là loại cha thì gồm mọi loại con.

*Ai gọi: [`AdjacencyReader.prefixes`](doc.md#adjacencyreaderprefixes), [`ElementRowWriter.removeEdges`](ghi.md#elementrowwriterremoveedges).*

```java 63
public static byte[] edgesOf(Object vertex, Schema schema, EdgeLabel label) {
    ByteWriter key = new ByteWriter().value(vertex);
    if (label != null) {
        key.number(schema.parentOf(label));
        if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
            key.number(label.id());
        }
    }
    return key.bytes();
}
```

- **Dòng 66.** [`ByteWriter.number`](../store/byte-va-nhat-ky.md#bytewriternumber): Số không âm, 4 byte: ID của schema hoặc số lượng. [`Schema.parentOf`](../schema/kieu.md#schemaparentof): Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha.
- **Dòng 67.** `if (label.edgelabelType() != EdgeLabel.Type.PARENT) {`: Hỏi loại cha thì dừng khóa ở số cha, nên đoạn đọc bao cả mọi loại con. Đây là lý do khóa có chỗ riêng cho số cha.

### `ElementCodec.labelPrefix`

*Ai gọi: [`IndexPlanner.plan`](chi-muc.md#indexplannerplan), [`DataSweep.eachOf`](bao-tri.md#datasweepeachof), [`LabelReader.slice`](doc.md#labelreaderslice), [`LabelReader.countParts`](doc.md#labelreadercountparts), [`LabelReader.count`](doc.md#labelreadercount), [`ElementCodec.labelKey`](#elementcodeclabelkey).*

```java 74
public static byte[] labelPrefix(boolean edge, long label) {
    return new ByteWriter().raw(edge ? EDGE : VERTEX).number(label).bytes();
}
```

- **Dòng 75.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ElementCodec.labelKey`

*Ai gọi: [`ElementRows.of`](#elementrowsof).*

```java 78
static byte[] labelKey(StoredElement stored) {
    return new ByteWriter()
            .raw(labelPrefix(stored.edge(), stored.label().id()))
            .raw(key(stored.element()))
            .bytes();
}
```

- **Dòng 80.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.
- **Dòng 81.** [`ElementCodec.key`](#elementcodeckey): Khóa ở bảng chính: VERTEX với đỉnh, OUT với cạnh.

### `ElementCodec.keyInLabel`

Khóa ở bảng chính nằm trong một khóa của LABEL.

*Ai gọi: [`IndexPlan.owner`](chi-muc.md#indexplanowner), [`DataSweep.eachOf`](bao-tri.md#datasweepeachof), [`LabelReader.slice`](doc.md#labelreaderslice).*

```java 86
public static byte[] keyInLabel(byte[] key) {
    return new ByteReader(key, 5).rest();
}
```

- **Dòng 87.** `new ByteReader(key, 5).rest()`: Bỏ 5 byte đầu: 1 byte "đỉnh hay cạnh" và 4 byte số loại. Phần còn lại là khóa ở bảng chính.

### `ElementCodec.indexPrefix`

*Ai gọi: [`IndexPlanner.whole`](chi-muc.md#indexplannerwhole), [`IndexPlanner.choice`](chi-muc.md#indexplannerchoice), [`IndexPlanner.among`](chi-muc.md#indexplanneramong), [`IndexPlanner.between`](chi-muc.md#indexplannerbetween), [`IndexBuildJob.run`](bao-tri.md#indexbuildjobrun), [`IndexCleanupJob.run`](bao-tri.md#indexcleanupjobrun) và 3 chỗ khác.*

```java 90
public static byte[] indexPrefix(long index, List<?> values) {
    ByteWriter key = new ByteWriter().number(index);
    values.forEach(key::value);
    return key.bytes();
}
```

- **Dòng 92.** `forEach` của `Iterable`: làm một việc với từng phần tử. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `ElementCodec.keyInIndex`

Khóa ở bảng chính nằm trong một khóa của INDEX có `fields` giá trị.

*Ai gọi: [`IndexPlan.owner`](chi-muc.md#indexplanowner).*

```java 97
public static byte[] keyInIndex(byte[] key, int fields) {
    ByteReader in = new ByteReader(key, 4);
    for (int i = 0; i < fields; i++) {
        in.value();
    }
    return in.rest();
}
```

- **Dòng 99.** `for (int i = 0; i < fields; i++) {`: Đọc rồi bỏ từng giá trị để nhảy qua chúng. Mỗi giá trị dài ngắn khác nhau nên không tính trước được vị trí.

### `ElementCodec.expiryKey`

*Ai gọi: [`ElementRows.of`](#elementrowsof).*

```java 105
static byte[] expiryKey(StoredElement stored) {
    return new ByteWriter()
            .whole(stored.expiry())
            .raw(stored.edge() ? EDGE : VERTEX)
            .raw(key(stored.element()))
            .bytes();
}
```

- **Dòng 107.** [`ByteWriter.whole`](../store/byte-va-nhat-ky.md#bytewriterwhole): Số 8 byte, số âm đứng trước số dương.

### `ElementCodec.expiredBy`

Điểm ngay sau mọi khóa của EXPIRY hết hạn không muộn hơn `time`.

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 114
public static byte[] expiredBy(long time) {
    return new ByteWriter().whole(time + 1).bytes();
}
```

- **Dòng 115.** `new ByteWriter().whole(time + 1).bytes()`: Mọi khóa có giờ nhỏ hơn hoặc bằng `time` đều đứng trước điểm này.

### `ElementCodec.edgeInExpiry`

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 118
public static boolean edgeInExpiry(byte[] key) {
    return key[8] == EDGE;
}
```

### `ElementCodec.keyInExpiry`

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 122
public static byte[] keyInExpiry(byte[] key) {
    return new ByteReader(key, 9).rest();
}
```

### `ElementCodec.content`

*Ai gọi: [`ElementRows.of`](#elementrowsof).*

```java 126
static byte[] content(Schema schema, StoredElement stored) {
    ByteWriter out = new ByteWriter();
    if (stored.expiry() == 0) {
        out.raw((byte) 0);
    } else {
        out.raw(HAS_EXPIRY).whole(stored.expiry());
    }
    out.number(stored.label().id());
    stored.element()
            .properties()
            .forEach((name, value) -> out.number(schema.property(name).id()).value(value));
    return out.bytes();
}
```

- **Dòng 135.** [`Element.properties`](kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.
- **Dòng 136.** `out.number(schema.property(name).id()).value(value)`: Cất **số hiệu** của thuộc tính, không cất tên. Đổi tên thuộc tính vì vậy không phải sửa dữ liệu, và mỗi đỉnh cũng gọn hơn. `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `ElementCodec.vertex`

Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.

*Ai gọi: [`CursorPagination.all`](doc.md#cursorpaginationall), [`ElementLoader.vertex`](doc.md#elementloadervertex-2), [`ElementVisibility.end`](doc.md#elementvisibilityend), [`VertexReader.all`](doc.md#vertexreaderall), [`ElementLocks.vertexAt`](ghi.md#elementlocksvertexat), [`EndpointValidator.require`](ghi.md#endpointvalidatorrequire-2). Kiểm thử gọi thẳng: `Fixture`.*

```java 141
public static StoredElement vertex(Schema schema, byte[] key, byte[] content) {
    ByteReader in = new ByteReader(content);
    long expiry = in.raw() == HAS_EXPIRY ? in.whole() : 0;
    VertexLabel label = schema.vertexLabel(in.number());
    if (label == null) {
        return null;
    }
    return new StoredElement(
            new Vertex(vertexId(key), label.name(), new LazyProperties(schema, label, in)), label, expiry);
}
```

- **Dòng 143.** [`ByteReader.raw`](../store/byte-va-nhat-ky.md#bytereaderraw): Một byte để nguyên.
- **Dòng 145.** `if (label == null) {`: Loại đã bị xóa khỏi schema mà dữ liệu chưa dọn xong: coi như không có.
- **Dòng 149.** `new LazyProperties(schema, label, in)`: Chưa đọc thuộc tính. Chỉ cầm chỗ đang đứng, ai hỏi mới đọc.

### `ElementCodec.edge`

Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`. Null nếu loại của nó không còn.

*Ai gọi: [`AdjacencyReader.edges`](doc.md#adjacencyreaderedges-3), [`EdgeReader.all`](doc.md#edgereaderall), [`ElementLoader.edge`](doc.md#elementloaderedge-2), [`ElementLocks.edgeAt`](ghi.md#elementlocksedgeat), [`ElementRowWriter.outKey`](ghi.md#elementrowwriteroutkey). Kiểm thử gọi thẳng: `Fixture`.*

```java 153
public static StoredElement edge(Schema schema, byte[] key, byte[] content, boolean incoming) {
    ByteReader from = new ByteReader(key);
    Object near = from.value();
    long parent = from.number();
    EdgeLabel label = schema.edgeLabel(from.number());
    if (label == null) {
        return null;
    }
    List<Object> sort = new ArrayList<>();
    for (int i = 0; i < label.sortKeys().size(); i++) {
        sort.add(from.value());
    }
    Object far = from.value();
    EdgeId id = new EdgeId(incoming ? far : near, parent, label.id(), sort, incoming ? near : far);
    ByteReader in = new ByteReader(content);
    long expiry = in.raw() == HAS_EXPIRY ? in.whole() : 0;
    in.number();
    return new StoredElement(
            new Edge(
                    id,
                    label.name(),
                    label.sourceLabel(),
                    label.targetLabel(),
                    new LazyProperties(schema, label, in)),
            label,
            expiry);
}
```

- **Dòng 166.** Đọc từ bảng `IN` thì đầu gần là đích, nên đảo lại cho đúng chiều.
- **Dòng 169.** `in.number();`: Đọc rồi bỏ: số loại đã biết từ khóa. Phải đọc để con trỏ đứng đúng chỗ thuộc tính.

### `ElementCodec.edgeKey`

*Ai gọi: [`ElementCodec.outKey`](#elementcodecoutkey), [`ElementCodec.inKey`](#elementcodecinkey).*

```java 181
private static byte[] edgeKey(Object near, EdgeId id, Object far) {
    ByteWriter key = new ByteWriter().value(near).number(id.parent()).number(id.label());
    id.sortKeys().forEach(key::value);
    return key.value(far).bytes();
}
```

## `ElementRows.java`

*Lớp, 105 dòng, `graphdata/storage/ElementRows.java`.*

Liệt kê mọi dòng mà một đỉnh hoặc cạnh chiếm trong RocksDB. Thêm, sửa, xóa và dựng chỉ mục đều hỏi lớp này, nên các bảng phụ không thể lệch với dữ liệu chính.

Câu trả lời duy nhất cho "một đỉnh hay cạnh chiếm những dòng nào". Thêm, sửa, xóa, dựng chỉ mục đều hỏi chỗ này. Đó là lý do bảng phụ không thể lệch.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `SortedMap` (bảng tra có thứ tự), `TreeMap` (bảng tra luôn sắp theo khóa).

**Dùng của dự án:** [`Edge`](kieu.md#edgejava), [`Vertex`](kieu.md#vertexjava), [`Index`](../schema/kieu.md#indexjava), [`Schema`](../schema/kieu.md#schemajava), [`Status`](../schema/kieu.md#statusjava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava), [`Table`](../store/kho.md#tablejava), [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava).

### Khai báo

```java 21
public final class ElementRows {
    static final byte[] EMPTY = {};
    /** Chữ dài hơn thì chỉ phần đầu nằm trong chỉ mục. Kết quả tìm được luôn được kiểm lại nên vẫn đúng. */
    public static final int LONGEST_INDEXED = 512;
```

- **Dòng 22.** `static final byte[] EMPTY = {};`: Nhiều dòng chỉ cần khóa. Dùng chung một mảng rỗng, đỡ tạo hàng triệu cái.
- **Dòng 24.** `public static final int LONGEST_INDEXED = 512;`: Một bài viết dài 100 nghìn chữ mà đưa hết vào khóa thì chỉ mục phình to. Cắt còn 512 là đủ phân biệt gần hết.

### `ElementRows.Row`

Một dòng cần ghi vào kho: thuộc bảng nào và khóa là gì.

```java 27
public record Row(Table table, byte[] key) implements Comparable<Row> {
```

- **Dòng 27.** `implements`: `Comparable<Row>`.

### `ElementRows.Row.compareTo`

*Ai gọi: [`Condition.compare`](kieu.md#conditioncompare), [`Merge.compare`](kieu.md#mergecompare).*

```java 28
@Override
public int compareTo(Row other) {
    int tables = table.compareTo(other.table);
    return tables != 0 ? tables : Arrays.compareUnsigned(key, other.key);
}
```

- **Dòng 28.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 31.** So bảng trước, cùng bảng thì so khóa. `Unsigned` vì RocksDB xếp byte từ 0 tới 255, còn `byte` của Java là từ -128 tới 127. `compareUnsigned` của `Arrays`: so hai mảng byte theo thứ tự từ điển, coi byte là số không âm.

### `ElementRows.of`

*Ai gọi: [`ElementRowWriter.replace`](ghi.md#elementrowwriterreplace). Kiểm thử gọi thẳng: `Fixture`.*

```java 37
public static SortedMap<Row, byte[]> of(Schema schema, StoredElement stored) {
    SortedMap<Row, byte[]> rows = new TreeMap<>();
    byte[] content = ElementCodec.content(schema, stored);
    switch (stored.element()) {
        case Vertex vertex -> rows.put(new Row(Table.VERTEX, ElementCodec.vertexKey(vertex.id())), content);
        case Edge edge -> {
            rows.put(new Row(Table.OUT, ElementCodec.outKey(edge.id())), content);
            rows.put(new Row(Table.IN, ElementCodec.inKey(edge.id())), content);
        }
    }
    rows.put(new Row(Table.LABEL, ElementCodec.labelKey(stored)), EMPTY);
    if (stored.expiry() != 0) {
        rows.put(new Row(Table.EXPIRY, ElementCodec.expiryKey(stored)), EMPTY);
    }
    for (Index index : stored.label().propertyIndexes()) {
        if (index.status() == Status.CREATING || index.status() == Status.CREATED) {
            rows.putAll(of(index, stored));
        }
    }
    return rows;
}
```

- **Dòng 38.** `SortedMap<Row, byte[]> rows = new TreeMap<>();`: Luôn theo một thứ tự cố định. Hai giao dịch cùng giữ khóa theo một thứ tự thì khó khóa chéo nhau (*deadlock*).
- **Dòng 42.** `case Edge edge -> {`: Một cạnh, hai dòng chính, cùng nội dung. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 51.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 52.** Chỉ mục **đang dựng** cũng phải ghi. Nếu chỉ ghi vào chỉ mục đã xong thì những đỉnh thêm trong lúc dựng bị sót.
- **Dòng 53.** [`ElementRows.of`](#elementrowsof-2): Các dòng trong một chỉ mục.

### `ElementRows.of (2)`

Các dòng trong một chỉ mục. Riêng UNIQUE thì khóa chỉ có giá trị, còn chủ của nó nằm ở phần giá trị.

*Ai gọi: [`IndexMaintainer.add`](chi-muc.md#indexmaintaineradd), [`OlapProperties.rows`](chi-muc.md#olappropertiesrows), [`ElementRows.of`](#elementrowsof).*

```java 60
public static SortedMap<Row, byte[]> of(Index index, StoredElement stored) {
    SortedMap<Row, byte[]> rows = new TreeMap<>();
    byte[] owner = ElementCodec.key(stored.element());
    List<Object> values = stored.values(index.fields());
    switch (index.type()) {
        case UNIQUE -> {
            if (!values.contains(null)) {
                rows.put(new Row(Table.INDEX, ElementCodec.indexPrefix(index.id(), values)), owner);
            }
        }
        case SECONDARY, RANGE, SHARD -> {
            if (values.getFirst() == null) {
                return rows;
            }
            if (values.getFirst() instanceof Collection<?> items) {
                items.forEach(item -> add(rows, index, List.of(indexed(item)), owner));
            } else {
                add(rows, index, values.stream().map(ElementRows::indexed).toList(), owner);
            }
        }
        case SEARCH -> {
            if (values.getFirst() != null) {
                WordTokenizer.of(values.getFirst()).forEach(word -> add(rows, index, List.of(word), owner));
            }
        }
    }
    return rows;
}
```

- **Dòng 62.** [`ElementCodec.key`](#elementcodeckey): Khóa ở bảng chính: VERTEX với đỉnh, OUT với cạnh.
- **Dòng 66.** `if (!values.contains(null))`: Thiếu một giá trị thì không xét trùng: mười người chưa có số căn cước không phải là trùng nhau.
- **Dòng 71.** `if (values.getFirst() == null) {`: Chỉ mục nhiều trường mà thiếu trường đầu thì không tìm được từ nó, nên không ghi. `getFirst` của `List`: phần tử đầu.
- **Dòng 74.** `if (values.getFirst() instanceof Collection<?> items)`: Một người có ba số điện thoại thì có ba dòng chỉ mục, tìm số nào cũng ra. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 75.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 77.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 82.** Mỗi từ một dòng. Tên kiểu chỉ mục này: *inverted index* (chỉ mục đảo).

### `ElementRows.indexed`

Phải gọi ở cả lúc ghi lẫn lúc tìm. Quên một bên thì chữ dài tìm không ra.

*Ai gọi: [`IndexPlanner.among`](chi-muc.md#indexplanneramong), [`IndexPlanner.equal`](chi-muc.md#indexplannerequal), [`ElementRows.of`](#elementrowsof-2).*

```java 89
public static Object indexed(Object value) {
    return value instanceof String text && text.length() > LONGEST_INDEXED
            ? text.substring(0, LONGEST_INDEXED)
            : value;
}
```

### `ElementRows.add`

*Ai gọi: [`ElementRows.of`](#elementrowsof-2).*

```java 95
private static void add(SortedMap<Row, byte[]> rows, Index index, List<Object> values, byte[] owner) {
    rows.put(
            new Row(
                    Table.INDEX,
                    new ByteWriter()
                            .raw(ElementCodec.indexPrefix(index.id(), values))
                            .raw(owner)
                            .bytes()),
            EMPTY);
}
```

### `ElementRows.ElementRows`

```java 35
private ElementRows() {}
```

## `LazyProperties.java`

*Lớp, 66 dòng, `graphdata/storage/LazyProperties.java`.*

Thuộc tính của một đỉnh hoặc cạnh, chỉ được giải mã khi có người xem tới. Đi trên đồ thị thì phần lớn chỉ cần biết cạnh nối với ai. Không sửa được.

*Lazy* nghĩa là "lười": tới lúc cần mới làm. Thuật toán đi qua một triệu cạnh mà chỉ cần biết cạnh nối với ai, nên không giải mã thuộc tính là đỡ được phần lớn thời gian.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `AbstractMap` (khung có sẵn để tự viết một `Map`), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị), `Entry` (một cặp khóa và giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Label`](../schema/kieu.md#labeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava).

### Khai báo

```java 18
final class LazyProperties extends AbstractMap<String, Object> {
    private final Schema schema;
    private final ByteReader content;
    private final Map<String, Object> defaults;
    private Map<String, Object> read;
```

- **Dòng 18.** `extends AbstractMap<String, Object>`: Chỉ cần viết `entrySet`, lớp cha lo phần còn lại của `Map`. Bên ngoài nhìn vào thấy một `Map` bình thường, không biết nó lười. `extends AbstractMap<String, Object>`: thừa hưởng từ thư viện: khung có sẵn để tự viết một `Map`.
- **Dòng 19.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 20.** `content`: [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava). Đọc lại những gì `ByteWriter` đã viết, theo đúng thứ tự đã viết.
- **Dòng 21.** `defaults`: bảng tra từ khóa ra giá trị.

### `LazyProperties (tạo)`

- `content`: đang đứng ở thuộc tính đầu tiên

*Ai gọi: [`ElementCodec.vertex`](#elementcodecvertex), [`ElementCodec.edge`](#elementcodecedge).*

```java 25
LazyProperties(Schema schema, Label label, ByteReader content) {
    this.schema = schema;
    this.content = content;
    this.defaults = schema.defaults(label);
}
```

- **Dòng 28.** [`Schema.defaults`](../schema/kieu.md#schemadefaults): Giá trị mà đỉnh hoặc cạnh loại này được coi là có khi thiếu thuộc tính: tên thuộc tính → giá trị đúng kiểu.

### `LazyProperties.read`

*Ai gọi: [`LazyProperties.get`](#lazypropertiesget), [`LazyProperties.containsKey`](#lazypropertiescontainskey), [`LazyProperties.size`](#lazypropertiessize), [`LazyProperties.entrySet`](#lazypropertiesentryset).*

```java 31
private synchronized Map<String, Object> read() {
    if (read != null) {
        return read;
    }
    Map<String, Object> properties = new LinkedHashMap<>();
    while (content.more()) {
        PropertyKey key = schema.property(content.number());
        Object value = content.value();
        if (key != null) {
            properties.put(key.name(), value);
        }
    }
    defaults.forEach(properties::putIfAbsent);
    return read = Collections.unmodifiableMap(properties);
}
```

- **Dòng 31.** `private synchronized Map<String, Object> read()`: Hai luồng cùng xem một đỉnh thì chỉ một luồng giải mã. `ByteReader` có vị trí đọc bên trong nên hai luồng đọc chung là hỏng. `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 37.** [`Schema.property`](../schema/kieu.md#schemaproperty-2): Tìm theo số hiệu, kể cả loại đang bị xóa.
- **Dòng 39.** `if (key != null) {`: Thuộc tính đã bị xóa khỏi schema thì bỏ qua, nhưng vẫn phải đọc giá trị để nhảy qua nó.
- **Dòng 43.** `defaults.forEach(properties::putIfAbsent);`: Thêm thuộc tính mới có giá trị mặc định thì đỉnh cũ có ngay, không phải sửa hàng triệu dòng trên đĩa. `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 44.** `return read = Collections.unmodifiableMap(properties);`: Vừa gán vừa trả về. Bọc lại để không ai sửa được bản dùng chung. `unmodifiableMap` của `Collections`: nhìn được mà không sửa được.

### `LazyProperties.get`

*Ai gọi: [`AnswerService.about`](../ai/tra-loi.md#answerserviceabout), [`AnswerService.byQuery`](../ai/tra-loi.md#answerservicebyquery), [`AnswerService.describe`](../ai/tra-loi.md#answerservicedescribe), [`AnswerService.byNames`](../ai/tra-loi.md#answerservicebynames), [`GraphSearch.called`](../ai/tra-loi.md#graphsearchcalled), [`GraphSearch.part`](../ai/tra-loi.md#graphsearchpart) và 208 chỗ khác. Kiểm thử gọi thẳng: `AnswerTest`, `AskTest`, `ProposalWriterTest`, `McpTest` và 25 lớp khác.*

```java 47
@Override
public Object get(Object key) {
    return read().get(key);
}
```

- **Dòng 47.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `LazyProperties.containsKey`

*Ai gọi: [`GraphText.isEdge`](../ai/tra-loi.md#graphtextisedge), [`GraphText.collect`](../ai/tra-loi.md#graphtextcollect), [`GraphText.value`](../ai/tra-loi.md#graphtextvalue), [`GraphText.end`](../ai/tra-loi.md#graphtextend), [`DocumentService.chunks`](../ai/tai-lieu.md#documentservicechunks), [`DocumentIndex.update`](../ai/tai-lieu.md#documentindexupdate) và 54 chỗ khác. Kiểm thử gọi thẳng: `AnswerTest`, `LocalAlgorithmsTest`, `Fixture`, `OutboxTest` và 3 lớp khác.*

```java 52
@Override
public boolean containsKey(Object key) {
    return read().containsKey(key);
}
```

### `LazyProperties.size`

*Ai gọi: [`ProposalMerger.full`](../ai/rut-trich.md#proposalmergerfull), [`ProposalMerger.complete`](../ai/rut-trich.md#proposalmergercomplete), [`CategoryColumn.set`](../algorithm/giong-nhau.md#categorycolumnset), [`CategoryColumn.useful`](../algorithm/giong-nhau.md#categorycolumnuseful), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`AlgorithmOutcome.groups`](../algorithm/may-toan-do-thi.md#algorithmoutcomegroups) và 23 chỗ khác. Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`, `LocalAlgorithmsTest`, `FileImportApiTest`, `RandomPatternTest`.*

```java 57
@Override
public int size() {
    return read().size();
}
```

### `LazyProperties.entrySet`

*Ai gọi: [`GraphText.value`](../ai/tra-loi.md#graphtextvalue), [`GraphText.properties`](../ai/tra-loi.md#graphtextproperties), [`DocumentIndex.update`](../ai/tai-lieu.md#documentindexupdate), [`ProposalMerger.notes`](../ai/rut-trich.md#proposalmergernotes), [`SuggestedSchemaScript.text`](../ai/rut-trich.md#suggestedschemascripttext), [`GraphTools.values`](../ai/mcp.md#graphtoolsvalues) và 25 chỗ khác. Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`, `AllowTest`, `Browser`, `HdfsSourceTest` và 6 lớp khác.*

```java 62
@Override
public Set<Entry<String, Object>> entrySet() {
    return read().entrySet();
}
```

- **Dòng 64.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

## `RowScanner.java`

*Lớp, 66 dòng, `graphdata/storage/RowScanner.java`.*

Đọc các dòng của kho thành `Stream`, bên nhận lấy tới đâu thì đọc tới đó chứ không nạp hết vào bộ nhớ.

Cầu nối giữa con trỏ của kho ([`KeyRangeScan`](../store/kho.md#keyrangescanjava)) và `Stream` của Java.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Spliterator` (duyệt phần tử, chia đôi được để chạy song song), `Spliterators` (tiện ích tạo `Spliterator`).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Function` (một vào, một ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom), `StreamSupport` (tạo `Stream` từ thứ tự viết).

**Dùng của dự án:** [`KeyRangeScan`](../store/kho.md#keyrangescanjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 14
public final class RowScanner {
```

### `RowScanner.Entry`

Một dòng vừa đọc được từ kho.

```java 16
public record Entry(byte[] key, byte[] value) {}
```

- **Dòng 16.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `RowScanner.scan`

*Ai gọi: [`ResultStore.rows`](dich-vu.md#resultstorerows), [`IndexLookup.owners`](chi-muc.md#indexlookupowners), [`AdjacencyReader.edges`](doc.md#adjacencyreaderedges-3), [`CursorPagination.read`](doc.md#cursorpaginationread), [`EdgeReader.all`](doc.md#edgereaderall), [`LabelReader.slice`](doc.md#labelreaderslice) và 4 chỗ khác. Kiểm thử gọi thẳng: `Fixture`.*

```java 20
public static Stream<Entry> scan(StoreReader rows, Table table, byte[] from, byte[] to) {
    KeyRangeScan keyRangeScan = rows.scan(table, from, to);
    return StreamSupport.stream(
                    new Spliterators.AbstractSpliterator<Entry>(Long.MAX_VALUE, 0) {
                        @Override
                        public boolean tryAdvance(Consumer<? super Entry> action) {
                            if (keyRangeScan.next()) {
                                action.accept(new Entry(keyRangeScan.key(), keyRangeScan.value()));
                                return true;
                            }
                            return false;
                        }
                    },
                    false)
            .onClose(keyRangeScan::close);
}
```

- **Dòng 21.** [`StoreReader.scan`](../store/kho.md#storereaderscan): Mọi khóa từ `from` đến ngay trước `to`.
- **Dòng 23.** `Spliterator` là nguồn của một `Stream`. `Long.MAX_VALUE` nghĩa là "không biết có bao nhiêu phần tử".
- **Dòng 25.** `public boolean tryAdvance(Consumer<? super Entry> action)`: "Còn thì đưa cho tôi một cái và trả về true". Mỗi lần gọi mới đọc một dòng.
- **Dòng 26.** [`KeyRangeScan.next`](../store/kho.md#keyrangescannext): Sang khóa kế tiếp.
- **Dòng 34.** `.onClose(keyRangeScan::close);`: Đóng `Stream` thì đóng luôn con trỏ. Vì vậy `Stream` lấy từ đây nên đặt trong `try (…)`.

### `RowScanner.chain`

Như `Stream.flatMap`, nhưng lấy từng phần tử một. Bản của Java đọc hết cả nhóm vào bộ nhớ khi bên gọi dùng `Stream.iterator`, mà một nhóm ở đây có thể là cả triệu cạnh.

Nối nhiều nhóm thành một dòng chảy. Ví dụ: ba loại cạnh là ba đoạn khóa, bên gọi chỉ thấy một `Stream` cạnh.

*Ai gọi: [`IndexLookup.owners`](chi-muc.md#indexlookupowners), [`AdjacencyReader.edges`](doc.md#adjacencyreaderedges-3), [`EdgeReader.search`](doc.md#edgereadersearch), [`VertexReader.search`](doc.md#vertexreadersearch).*

```java 41
public static <T, R> Stream<R> chain(Stream<T> groups, Function<T, Stream<R>> open) {
    final class Chained extends Spliterators.AbstractSpliterator<R> {
        private final Spliterator<T> rest = groups.spliterator();
        private Stream<R> group = Stream.empty();
        private Spliterator<R> items = group.spliterator();

        Chained() {
            super(Long.MAX_VALUE, 0);
        }

        @Override
        public boolean tryAdvance(Consumer<? super R> action) {
            while (!items.tryAdvance(action)) {
                group.close();
                if (!rest.tryAdvance(next -> group = open.apply(next))) {
                    return false;
                }
                items = group.spliterator();
            }
            return true;
        }
    }
    Chained chained = new Chained();
    return StreamSupport.stream(chained, false).onClose(() -> chained.group.close());
}
```

- **Dòng 42.** Lớp khai báo ngay trong hàm, chỉ hàm này dùng.
- **Dòng 53.** `while (!items.tryAdvance(action))`: Nhóm hiện tại hết thì đóng nó, mở nhóm kế tiếp, thử lại. Vòng `while` vì nhóm kế tiếp cũng có thể rỗng.
- **Dòng 64.** `.onClose(() -> chained.group.close())`: Dừng giữa chừng thì nhóm đang mở dở vẫn được đóng.

### `RowScanner.RowScanner`

```java 18
private RowScanner() {}
```

## `StoredElement.java`

*Record, 29 dòng, `graphdata/storage/StoredElement.java`.*

Một đỉnh hoặc cạnh kèm những gì cần để ghi xuống.

[`Element`](kieu.md#elementjava) là thứ người dùng thấy. `StoredElement` thêm những gì chỉ kho cần: khai báo của loại và giờ hết hạn. Lớp này không ra khỏi module.

- `expiry`: thời điểm hết hạn, tính bằng mili giây từ 1970; 0 là không hết hạn

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Element`](kieu.md#elementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava).

### Khai báo

```java 13
public record StoredElement(Element element, Label label, long expiry) {
```

### `StoredElement.edge`

*Ai gọi: [`ElementCodec.labelKey`](#elementcodeclabelkey), [`ElementCodec.expiryKey`](#elementcodecexpirykey), [`ElementRowWriter.replace`](ghi.md#elementrowwriterreplace).*

```java 14
public boolean edge() {
    return label instanceof EdgeLabel;
}
```

### `StoredElement.expired`

*Ai gọi: [`ElementVisibility.alive`](doc.md#elementvisibilityalive), [`EdgeWriter.removeExpired`](ghi.md#edgewriterremoveexpired), [`VertexWriter.removeExpired`](ghi.md#vertexwriterremoveexpired).*

```java 18
public boolean expired(long now) {
    return expiry != 0 && expiry <= now;
}
```

- **Dòng 19.** `expiry != 0 && expiry <= now`: Số 0 mang nghĩa "không hết hạn". Quên vế đầu thì mọi đỉnh thường đều hết hạn từ năm 1970.

### `StoredElement.value`

*Ai gọi: [`StoredElement.values`](#storedelementvalues), [`PropertyMerger.aggregate`](ghi.md#propertymergeraggregate), [`PropertyMerger.merge`](ghi.md#propertymergermerge), [`PropertyValidator.change`](ghi.md#propertyvalidatorchange).*

```java 22
public Object value(String property) {
    return element.properties().get(property);
}
```

- **Dòng 23.** [`Element.properties`](kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.

### `StoredElement.values`

*Ai gọi: [`ElementRows.of`](#elementrowsof-2).*

```java 26
List<Object> values(List<String> names) {
    return names.stream().map(this::value).toList();
}
```

# Phiên làm việc

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 3 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`GraphSessions.java`](#graphsessionsjava) | Bean | Cửa vào của mọi việc đọc và ghi đỉnh, cạnh. |
| [`ReadSession.java`](#readsessionjava) | Lớp | Một lần đọc đồ thị. |
| [`WriteSession.java`](#writesessionjava) | Lớp | Đọc và sửa một đồ thị trong một giao dịch. |

## `GraphSessions.java`

*Bean, 180 dòng, `graphdata/session/GraphSessions.java`.*

Cửa vào của mọi việc đọc và ghi đỉnh, cạnh. Quyền của người hiện tại được áp ở đây, nên không câu truy vấn hay thuật toán nào thấy hoặc sửa được thứ họ không có quyền.

Cài đặt của [`GraphDataService`](hop-dong.md#graphdataservicejava) và là lớp có nhiều tính toán về đồng thời nhất module. Ba việc: hỏi quyền, mở kho đúng, làm lại khi kho hoặc schema vừa đổi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Function` (một vào, một ra), `LongConsumer` (nhận một số nguyên lớn).

**Dùng của dự án:** [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access`](../auth/hop-dong.md#accessjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Graph.Changes`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`GraphDataService`](hop-dong.md#graphdataservicejava), [`GraphReadSession`](hop-dong.md#graphreadsessionjava), [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Direction`](kieu.md#directionjava), [`ChangeRecorder`](bao-tri.md#changerecorderjava), [`ReadContext`](doc.md#readcontextjava), [`CurrentStore`](ma-hoa.md#currentstorejava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`GraphStore`](../store/kho.md#graphstorejava), [`Table`](../store/kho.md#tablejava), [`StoreException`](../store/kho.md#storeexceptionjava).

### Khai báo

```java 34
@Component
public class GraphSessions implements GraphDataService {
    private static final int BATCH = 500;
    private static final int EDGES_AT_ONCE = 1000;
    private static final int ATTEMPTS = 20;
```

- **Dòng 34.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 35.** `implements`: [`GraphDataService`](hop-dong.md#graphdataservicejava) (Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi).
- **Dòng 36.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 47.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.
- **Dòng 48.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 49.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 50.** `stores`: [`CurrentStore`](ma-hoa.md#currentstorejava). Kho mà một đồ thị đang dùng ngay lúc này.
- **Dòng 52.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `GraphSessions.Outdated`

Kho hoặc schema vừa đổi nên phải làm lại từ đầu.

```java 41
private static final class Outdated extends RuntimeException {
```

- **Dòng 41.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `GraphSessions.Outdated (tạo)`

Ngoại lệ chỉ dùng nội bộ, để thoát ra khỏi giao dịch và làm lại từ đầu.

*Ai gọi: [`GraphSessions.writing`](#graphsessionswriting).*

```java 42
Outdated() {
    super(null, null, false, false);
}
```

- **Dòng 43.** `super(null, null, false, false);`: Không ghi lại vết gọi hàm. Tạo vết là phần tốn thời gian nhất của một ngoại lệ, mà cái này không ai đọc.

### `GraphSessions.read`

*Làm theo lời hứa của [`GraphDataService.read`](hop-dong.md#graphdataservicejava). Ai gọi: [`GraphSessions.removeVertex`](#graphsessionsremovevertex), [`ProposalReviewService.entries`](../ai/rut-trich.md#proposalreviewserviceentries), [`ProposalReviewService.accept`](../ai/rut-trich.md#proposalreviewserviceaccept), [`ExecutionEngine.readNow`](../execution/chay.md#executionenginereadnow), [`ExecutionEngine.readAll`](../execution/chay.md#executionenginereadall), [`ExecutionEngine.run`](../execution/chay.md#executionenginerun) và 9 chỗ khác. Kiểm thử gọi thẳng: `GraphFileImportTest`, `ElementTest`, `OutboxTest`, `RandomOperationsTest` và 15 lớp khác.*

```java 59
@Override
public <T> T read(Graph graph, Function<GraphReadSession, T> work) {
    return reading(graph, work);
}
```

- **Dòng 59.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 61.** [`GraphSessions.reading`](#graphsessionsreading): Như `read`, cho những phần trong miền cần đọc thẳng các dòng của kho.

### `GraphSessions.write`

*Làm theo lời hứa của [`GraphDataService.write`](hop-dong.md#graphdataservicejava). Ai gọi: [`GraphSessions.removeVertex`](#graphsessionsremovevertex), [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite), [`ExecutionEngine.run`](../execution/chay.md#executionenginerun), [`EdgeService.addEdge`](dich-vu.md#edgeserviceaddedge), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge), [`EdgeService.removeEdge`](dich-vu.md#edgeserviceremoveedge) và 8 chỗ khác. Kiểm thử gọi thẳng: `GraphFileImportTest`, `ElementTest`, `Fixture`, `SchemaJobsTest` và 30 lớp khác.*

```java 64
@Override
public <T> T write(Graph graph, Function<GraphWriteSession, T> work) {
    return writing(graph, work);
}
```

- **Dòng 66.** [`GraphSessions.writing`](#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.

### `GraphSessions.reading`

Như `read`, cho những phần trong miền cần đọc thẳng các dòng của kho.

*Ai gọi: [`GraphStatistics.scan`](dich-vu.md#graphstatisticsscan), [`ResultStore.save`](dich-vu.md#resultstoresave), [`ResultStore.position`](dich-vu.md#resultstoreposition), [`ResultStore.rows`](dich-vu.md#resultstorerows), [`ResultStore.heads`](dich-vu.md#resultstoreheads), [`GraphSessions.read`](#graphsessionsread) và 1 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`, `Fixture`, `SchemaJobsTest`, `OlapTest`.*

```java 70
public <T> T reading(Graph graph, Function<? super ReadSession, T> work) {
    Access access = access(graph);
    for (int attempt = 1; ; attempt++) {
        Graph now = stores.graph(graph);
        try {
            // Chụp dữ liệu trước rồi mới lấy schema, nên schema không bao giờ cũ hơn dữ liệu đọc được.
            return storage.store(now)
                    .read(reader -> work.apply(new ReadSession(
                            ReadContext.of(reader, schemas.of(stores.graph(graph)), access, now.readOlap()))));
        } catch (StoreException e) {
            if (attempt == ATTEMPTS || stores.graph(graph).store().equals(now.store())) {
                throw e;
            }
        }
    }
}
```

- **Dòng 73.** `Graph now = stores.graph(graph);`: Hỏi lại danh mục ở mỗi lần thử, vì kho có thể vừa bị thay.
- **Dòng 77.** [`GraphStore.read`](../store/kho.md#graphstoreread): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 78.** `schemas.of(stores.graph(graph))`: Lấy schema **sau** khi chụp dữ liệu. Ngược lại thì có thể gặp dữ liệu có thuộc tính mà schema trong tay chưa biết.
- **Dòng 79.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 80.** Kho báo lỗi. Nếu kho vẫn là kho cũ thì lỗi là thật, ném tiếp. Nếu đồ thị đã sang kho khác thì chỉ là ta cầm kho cũ, thử lại.

### `GraphSessions.writing`

Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.

*Ai gọi: [`ResultStore.save`](dich-vu.md#resultstoresave), [`ResultStore.removeRows`](dich-vu.md#resultstoreremoverows), [`ResultStore.head`](dich-vu.md#resultstorehead), [`DataSweep.removeRows`](bao-tri.md#datasweepremoverows-2), [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep), [`IndexBuildJob.addToIndex`](bao-tri.md#indexbuildjobaddtoindex) và 3 chỗ khác.*

```java 88
public <T> T writing(Graph graph, Function<? super WriteSession, T> work) {
    Access access = access(graph);
    for (int attempt = 1; ; attempt++) {
        Graph now = stores.graph(graph);
        try {
            GraphStore store = storage.store(now);
            long version = schemas.of(now).version();
            // Đổi phiên bản phải chờ mọi lần ghi đang chạy, nên chỉ làm khi thật sự có bản mới.
            if (store.schemaVersion() < version) {
                store.useSchema(version);
            }
            return store.write(tx -> {
                Graph latest = stores.graph(graph);
                Schema schema = schemas.of(latest);
                // Mọi lần ghi cùng lúc phải theo cùng một schema, nếu không người giữ bản cũ sẽ làm mất thuộc tính
                // hoặc dòng chỉ mục mà người giữ bản mới vừa thêm.
                if (!latest.store().equals(now.store()) || schema.version() != store.schemaVersion()) {
                    throw new Outdated();
                }
                WriteSession session =
                        new WriteSession(tx, ReadContext.of(tx, schema, access, now.readOlap()), recorder(latest));
                T result = work.apply(session);
                session.finish();
                return result;
            });
        } catch (Outdated e) {
            if (attempt == ATTEMPTS) {
                throw new IllegalStateException("Schema đổi liên tục nên chưa ghi được", e);
            }
        } catch (StoreException e) {
            if (attempt == ATTEMPTS || stores.graph(graph).store().equals(now.store())) {
                throw e;
            }
        }
    }
}
```

- **Dòng 96.** `if (store.schemaVersion() < version) {`: Báo cho kho biết có bản mới. `useSchema` đợi mọi lần ghi đang chạy xong.
- **Dòng 97.** [`GraphStore.useSchema`](../store/kho.md#graphstoreuseschema): Chờ mọi giao dịch đang ghi chạy xong rồi mới chuyển sang phiên bản schema mới.
- **Dòng 99.** [`GraphStore.write`](../store/kho.md#graphstorewrite): Ghi trong một giao dịch: được hết hoặc không được gì. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 104.** Đã ở trong giao dịch mới kiểm lần cuối. Từ đây tới lúc chốt không ai đổi được schema nữa.
- **Dòng 110.** `session.finish();`: Kiểm thiếu thuộc tính và cất tin báo. Đứng trước lúc chốt, nên lỗi ở đây thì không có gì được ghi.

### `GraphSessions.removeVertex`

*Làm theo lời hứa của [`GraphDataService.removeVertex`](hop-dong.md#graphdataservicejava). Ai gọi: [`LabelCleanupJob.run`](bao-tri.md#labelcleanupjobrun), [`VertexService.removeVertex`](dich-vu.md#vertexserviceremovevertex). Kiểm thử gọi thẳng: `ElementTest`, `SchemaJobsTest`, `OlapTest`, `RandomOperationsTest`.*

```java 125
@Override
public boolean removeVertex(Graph graph, Object id) {
    while (true) {
        boolean many = read(
                        graph,
                        view -> view.edges(id, Direction.BOTH, List.of())
                                .limit(EDGES_AT_ONCE + 1)
                                .count())
                > EDGES_AT_ONCE;
        if (!many) {
            return write(graph, editor -> editor.removeVertex(id));
        }
        writing(graph, editor -> editor.removeEdgesBefore(id, EDGES_AT_ONCE));
    }
}
```

- **Dòng 128.** [`GraphSessions.read`](#graphsessionsread): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm.
- **Dòng 130.** [`GraphReadSession.edges`](hop-dong.md#graphreadsessionjava): Các cạnh gắn với một đỉnh. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 131.** `.limit(EDGES_AT_ONCE + 1)`: Muốn biết "có hơn 1000 không" thì đếm tới 1001 là dừng, không đếm cả triệu cạnh. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 132.** `count` của `Stream`: đếm.
- **Dòng 134.** `if (!many) {`: Còn ít thì xóa nốt cùng với đỉnh trong một giao dịch.
- **Dòng 135.** [`GraphSessions.write`](#graphsessionswrite): Ghi trong một giao dịch: được hết hoặc không được gì. [`GraphWriteSession.removeVertex`](hop-dong.md#graphwritesessionjava): Xóa đỉnh cùng mọi cạnh của nó.
- **Dòng 137.** [`WriteSession.removeEdgesBefore`](#writesessionremoveedgesbefore): Xóa trước một đợt cạnh của một đỉnh sắp bị xóa.

### `GraphSessions.batches`

Chạy qua một đoạn khóa theo từng đợt, để việc dài không giữ lock và ảnh chụp quá lâu.

Khung chung cho mọi việc quét dài: đọc 500 khóa trong một ảnh chụp ngắn, xử lý, rồi đọc tiếp.

- `done`: được báo tổng số khóa đã qua sau mỗi đợt

*Ai gọi: [`ResultStore.delete`](dich-vu.md#resultstoredelete-2), [`DataSweep.eachOf`](bao-tri.md#datasweepeachof), [`DataSweep.removeRows`](bao-tri.md#datasweepremoverows), [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 146
public void batches(
        Graph graph, Table table, byte[] from, byte[] to, LongConsumer done, Consumer<List<byte[]>> work) {
    byte[] at = from;
    long count = 0;
    while (true) {
        byte[] start = at;
        List<byte[]> keys = reading(
                graph,
                view -> RowScanner.scan(view.rows(), table, start, to)
                        .limit(BATCH)
                        .map(RowScanner.Entry::key)
                        .toList());
        if (keys.isEmpty()) {
            return;
        }
        work.accept(keys);
        count += keys.size();
        done.accept(count);
        // Khóa đứng ngay sau khóa cuối cùng là chính nó thêm một byte 0.
        at = Arrays.copyOf(keys.getLast(), keys.getLast().length + 1);
    }
}
```

- **Dòng 151.** `byte[] start = at;`: Lambda chỉ dùng được biến không đổi giá trị nữa, nên chép `at` ra một biến mới.
- **Dòng 154.** [`ReadSession.rows`](#readsessionrows): Các dòng của kho, cho những phần trong miền đọc loại dòng riêng của mình.
- **Dòng 156.** `.map(RowScanner.Entry::key)`: Chỉ lấy khóa. Nội dung đọc lại sau, khi đã giữ khóa. `map` của `Stream`: đổi từng phần tử thành thứ khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 157.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 165.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác. `getLast` của `List`: phần tử cuối.

### `GraphSessions.recorder`

Trả về null khi đồ thị không báo thay đổi ra ngoài. Mọi nơi dùng đều phải kiểm null, đổi lại là không tốn gì cho đồ thị thường.

*Ai gọi: [`GraphSessions.writing`](#graphsessionswriting).*

```java 169
private static ChangeRecorder recorder(Graph graph) {
    return graph.changes() == Changes.OFF ? null : new ChangeRecorder(graph.changes() == Changes.FULL);
}
```

- **Dòng 170.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `GraphSessions.access`

Hỏi quyền **một lần** cho cả phiên. Quyền bị thu hồi giữa chừng thì phiên này vẫn chạy nốt.

*Ai gọi: [`GraphSessions.reading`](#graphsessionsreading), [`GraphSessions.writing`](#graphsessionswriting).*

```java 173
private Access access(Graph graph) {
    Access access = permissions.on(graph.space(), graph.name());
    if (!access.any()) {
        throw forbidden("Bạn không có quyền xem đồ thị này");
    }
    return access;
}
```

- **Dòng 175.** [`Access.any`](../auth/hop-dong.md#accessany): Có được nhìn thấy đồ thị này không, dù chỉ một phần.

### `GraphSessions.storage`

```java 47
private final GraphStoreAccess storage;
```

- **Dòng 47.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `GraphSessions.schemas`

```java 48
private final SchemaCatalog schemas;
```

### `GraphSessions.permissions`

```java 49
private final PermissionService permissions;
```

### `GraphSessions.stores`

```java 50
private final CurrentStore stores;
```

### `GraphSessions.GraphSessions`

```java 52
GraphSessions(GraphStoreAccess storage, SchemaCatalog schemas, PermissionService permissions, CurrentStore stores) {
    this.storage = storage;
    this.schemas = schemas;
    this.permissions = permissions;
    this.stores = stores;
}
```

- **Dòng 53.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

## `ReadSession.java`

*Lớp, 166 dòng, `graphdata/session/ReadSession.java`.*

Một lần đọc đồ thị. Chỉ dùng được bên trong `GraphDataService.read` hoặc `GraphDataService.write`; các `Stream` trả ra cũng vậy. Lớp này chỉ là mặt tiền (mẫu *Facade*): việc đọc nằm ở các lớp trong thư mục `read`.

Mẫu *Facade* (mặt tiền): bên ngoài thấy một đối tượng có đủ mọi hàm, bên trong mỗi hàm chuyển cho đúng lớp chuyên trách. Nếu dồn hết vào một lớp thì nó dài cả nghìn dòng.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `ToLongFunction` (một vào, số nguyên lớn ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphReadSession`](hop-dong.md#graphreadsessionjava), [`ResultPart`](hop-dong.md#resultpartjava), [`Condition`](kieu.md#conditionjava), [`Direction`](kieu.md#directionjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Element`](kieu.md#elementjava), [`Ids`](kieu.md#idsjava), [`ResultSlice`](kieu.md#resultslicejava), [`Search`](kieu.md#searchjava), [`SearchEstimate`](kieu.md#searchestimatejava), [`Vertex`](kieu.md#vertexjava), [`AdjacencyReader`](doc.md#adjacencyreaderjava), [`EdgeReader`](doc.md#edgereaderjava), [`LabelReader`](doc.md#labelreaderjava), [`ReadContext`](doc.md#readcontextjava), [`VertexReader`](doc.md#vertexreaderjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 36
public class ReadSession implements GraphReadSession {
    protected final ReadContext context;
    private final LabelReader labels;
    private final VertexReader vertices;
    private final EdgeReader edges;
    private final AdjacencyReader adjacency;
```

- **Dòng 36.** `implements`: [`GraphReadSession`](hop-dong.md#graphreadsessionjava) (Đọc một đồ thị).
- **Dòng 37.** `protected final ReadContext context;`: `protected`: lớp con ([`WriteSession`](#writesessionjava)) dùng được, bên ngoài thì không.
- **Dòng 38.** `labels`: [`LabelReader`](doc.md#labelreaderjava). Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm.
- **Dòng 39.** `vertices`: [`VertexReader`](doc.md#vertexreaderjava). Đọc đỉnh: theo ID, hoặc tìm theo loại và điều kiện.
- **Dòng 40.** `edges`: [`EdgeReader`](doc.md#edgereaderjava). Đọc cạnh: theo ID, hoặc tìm theo loại và điều kiện.
- **Dòng 41.** `adjacency`: [`AdjacencyReader`](doc.md#adjacencyreaderjava). Đọc các cạnh quanh một đỉnh.

### `ReadSession (tạo)`

*Ai gọi: [`GraphSessions.reading`](#graphsessionsreading), [`WriteSession`](#writesession-tạo).*

```java 43
ReadSession(ReadContext context) {
    this.context = context;
    this.labels = new LabelReader(context);
    this.vertices = new VertexReader(context, labels);
    this.edges = new EdgeReader(context, labels);
    this.adjacency = new AdjacencyReader(context);
}
```

### `ReadSession.schema`

*Làm theo lời hứa của [`GraphReadSession.schema`](hop-dong.md#graphreadsessionjava). Ai gọi: [`GraphStatistics.scan`](dich-vu.md#graphstatisticsscan), [`ReadSession.vertexId`](#readsessionvertexid), [`ReadSession.vertexId`](#readsessionvertexid-2), [`ReadSession.edgeLabels`](#readsessionedgelabels), [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex) và 15 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`, `Fixture`, `ExtractTest`, `FileImportApiTest`.*

```java 51
@Override
public Schema schema() {
    return context.schema();
}
```

- **Dòng 51.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `ReadSession.vertex`

*Làm theo lời hứa của [`GraphReadSession.vertex`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`DrawableGraph.addVertex`](../execution/hop-dong.md#drawablegraphaddvertex), [`DrawableGraph.add`](../execution/hop-dong.md#drawablegraphadd-2), [`LimitedGraphSession.vertex`](../execution/hop-dong.md#limitedgraphsessionvertex), [`EdgeService.endsOf`](dich-vu.md#edgeserviceendsof) và 7 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`, `OlapTest`, `PermissionTest`, `GraphFileImportTest` và 2 lớp khác.*

```java 56
@Override
public Vertex vertex(Object id) {
    return vertices.find(id);
}
```

- **Dòng 58.** [`VertexReader.find`](doc.md#vertexreaderfind): Null là không có, hoặc không được xem.

### `ReadSession.edge`

*Làm theo lời hứa của [`GraphReadSession.edge`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`LimitedGraphSession.edge`](../execution/hop-dong.md#limitedgraphsessionedge), [`EdgeService.findEdge`](dich-vu.md#edgeservicefindedge). Kiểm thử gọi thẳng: `ElementTest`.*

```java 61
@Override
public Edge edge(EdgeId id) {
    return edges.find(id);
}
```

- **Dòng 63.** [`EdgeReader.find`](doc.md#edgereaderfind): Null là không có, hoặc không được xem.

### `ReadSession.edges`

*Làm theo lời hứa của [`GraphReadSession.edges`](hop-dong.md#graphreadsessionjava). Ai gọi: [`DrawableGraph.near`](../execution/hop-dong.md#drawablegraphnear), [`LimitedGraphSession.edges`](../execution/hop-dong.md#limitedgraphsessionedges), [`GraphSessions.removeVertex`](#graphsessionsremovevertex), [`ExploreService.edgesOfLabel`](../query/hop-dong.md#exploreserviceedgesoflabel), [`ExploreService.addRemainingEdges`](../query/hop-dong.md#exploreserviceaddremainingedges), [`Surroundings.of`](../query/lich-su.md#surroundingsof-2). Kiểm thử gọi thẳng: `ElementTest`, `ExtractTest`, `PermissionTest`, `GraphFileImportTest` và 2 lớp khác.*

```java 66
@Override
public Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
    return adjacency.edges(vertex, direction, edgeLabels(labels));
}
```

### `ReadSession.edgeParts`

*Làm theo lời hứa của [`GraphReadSession.edgeParts`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts-2).*

```java 71
@Override
public List<ResultPart<Edge>> edgeParts(
        Object vertex, Direction direction, List<String> labels, EdgeId after, int most) {
    return adjacency.parts(vertex, direction == Direction.IN, edgeLabels(labels), after, most);
}
```

- **Dòng 74.** [`AdjacencyReader.parts`](doc.md#adjacencyreaderparts): Chia việc đọc thành nhiều khúc.

### `ReadSession.vertices`

*Làm theo lời hứa của [`GraphReadSession.vertices`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2). Kiểm thử gọi thẳng: `ElementTest`, `Fixture`, `SchemaJobsTest`, `OlapTest` và 15 lớp khác.*

```java 77
@Override
public Stream<Vertex> vertices(Search search) {
    return vertices(search, () -> {});
}
```

- **Dòng 79.** `return vertices(search, () -> {});`: `() -> { }` là một việc rỗng: không ai cần đếm thì vẫn gọi hàm kia, chỉ là đếm vào hư không.

### `ReadSession.vertices (2)`

*Làm theo lời hứa của [`GraphReadSession.vertices`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ReadSession.vertices`](#readsessionvertices), [`LimitedGraphSession.vertices`](../execution/hop-dong.md#limitedgraphsessionvertices).*

```java 82
@Override
public Stream<Vertex> vertices(Search search, Runnable each) {
    return vertices.search(search, each);
}
```

### `ReadSession.edges (2)`

*Làm theo lời hứa của [`GraphReadSession.edges`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2). Kiểm thử gọi thẳng: `ElementTest`, `SchemaJobsTest`, `Company`, `ProposalWriterTest` và 9 lớp khác.*

```java 87
@Override
public Stream<Edge> edges(Search search) {
    return edges(search, () -> {});
}
```

### `ReadSession.edges (3)`

*Làm theo lời hứa của [`GraphReadSession.edges`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ReadSession.edges`](#readsessionedges-2), [`LimitedGraphSession.edges`](../execution/hop-dong.md#limitedgraphsessionedges-2).*

```java 92
@Override
public Stream<Edge> edges(Search search, Runnable each) {
    return edges.search(search, each);
}
```

### `ReadSession.vertexParts`

*Làm theo lời hứa của [`GraphReadSession.vertexParts`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.vertexParts`](../execution/hop-dong.md#limitedgraphsessionvertexparts).*

```java 97
@Override
public List<ResultPart<Vertex>> vertexParts(Search search, int most) {
    return vertices.parts(search, most);
}
```

- **Dòng 99.** [`VertexReader.parts`](doc.md#vertexreaderparts): Chia việc của `search` thành nhiều khúc.

### `ReadSession.edgeParts (2)`

*Làm theo lời hứa của [`GraphReadSession.edgeParts`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts).*

```java 102
@Override
public List<ResultPart<Edge>> edgeParts(Search search, int most) {
    return edges.parts(search, most);
}
```

- **Dòng 104.** [`EdgeReader.parts`](doc.md#edgereaderparts): Chia việc của `search` thành nhiều khúc.

### `ReadSession.vertices (3)`

*Làm theo lời hứa của [`GraphReadSession.vertices`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.vertices`](../execution/hop-dong.md#limitedgraphsessionvertices-2). Kiểm thử gọi thẳng: `OlapTest`.*

```java 107
@Override
public ResultSlice<Vertex> vertices(Search search, String after, long limit, Runnable each) {
    return vertices.search(search, after, limit, each);
}
```

- **Dòng 109.** [`VertexReader.search`](doc.md#vertexreadersearch-2): Như `search`, nhưng đọc từng phần: mỗi yêu cầu một phần, chỗ đọc tiếp do `CursorPagination` ghi lại.

### `ReadSession.vertexId`

*Làm theo lời hứa của [`GraphReadSession.vertexId`](hop-dong.md#graphreadsessionjava). Ai gọi: [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.findVertex`](dich-vu.md#vertexservicefindvertex), [`VertexService.updateVertex`](dich-vu.md#vertexserviceupdatevertex), [`VertexService.writeComputedValues`](dich-vu.md#vertexservicewritecomputedvalues-2), [`ExploreService.requireVertex`](../query/hop-dong.md#exploreservicerequirevertex).*

```java 112
@Override
public Object vertexId(String label, Object id) {
    return Ids.parse(schema().vertexLabel(label), id);
}
```

- **Dòng 114.** [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng. [`ReadSession.schema`](#readsessionschema): Phần schema người đang đọc được biết.

### `ReadSession.vertexId (2)`

*Làm theo lời hứa của [`GraphReadSession.vertexId`](hop-dong.md#graphreadsessionjava). Ai gọi: [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices), [`RowWriter.end`](../ingest/nap.md#rowwriterend). Kiểm thử gọi thẳng: `AnswerTest`, `MergeTest`, `RelationalImportTest`, `PlanTest` và 1 lớp khác.*

```java 117
@Override
public Object vertexId(String label, List<?> keys) {
    return VertexReader.id(schema().vertexLabel(label), keys);
}
```

- **Dòng 119.** [`VertexReader.id`](doc.md#vertexreaderid): ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID.

### `ReadSession.slice`

*Làm theo lời hứa của [`GraphReadSession.slice`](hop-dong.md#graphreadsessionjava). Ai gọi: [`GraphSource.Reader.take`](../ingest/noi-nguon.md#graphsourcereadertake). Kiểm thử gọi thẳng: `MergeTest`.*

```java 122
@Override
public List<Element> slice(Label label, String after, String last, int limit) {
    return labels.slice(label, after, last, limit);
}
```

- **Dòng 124.** [`LabelReader.slice`](doc.md#labelreaderslice): Tối đa `limit` đỉnh hoặc cạnh đứng sau `after` và không quá `last`, theo thứ tự ID.

### `ReadSession.note`

*Làm theo lời hứa của [`GraphReadSession.note`](hop-dong.md#graphreadsessionjava). Kiểm thử gọi thẳng: `MergeTest`.*

```java 127
@Override
public String note(String name) {
    byte[] content = context.rows().get(Table.NOTE, name.getBytes(StandardCharsets.UTF_8));
    return content == null ? null : new String(content, StandardCharsets.UTF_8);
}
```

- **Dòng 129.** `name.getBytes(StandardCharsets.UTF_8)`: Luôn nói rõ bảng mã. Bỏ trống thì mỗi hệ điều hành ra một kiểu. `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.

### `ReadSession.matches`

*Làm theo lời hứa của [`GraphReadSession.matches`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.matches`](../execution/hop-dong.md#limitedgraphsessionmatches), [`ExploreService.addShareOfEachLabel`](../query/hop-dong.md#exploreserviceaddshareofeachlabel), [`ExploreService.addRemainingEdges`](../query/hop-dong.md#exploreserviceaddremainingedges).*

```java 133
@Override
public boolean matches(Element element, List<Condition> conditions) {
    return context.matcher().matches(element, conditions);
}
```

- **Dòng 135.** [`ElementMatcher.matches`](doc.md#elementmatchermatches): Thuộc tính được hỏi có thể là của loại, hoặc là thuộc tính OLAP.

### `ReadSession.countParts`

*Làm theo lời hứa của [`GraphReadSession.countParts`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.count`](../execution/hop-dong.md#limitedgraphsessioncount).*

```java 138
@Override
public List<ToLongFunction<Runnable>> countParts(Label label, int most) {
    return labels.countParts(label, most);
}
```

- **Dòng 140.** [`LabelReader.countParts`](doc.md#labelreadercountparts): Đếm hết, chia thành nhiều khúc.

### `ReadSession.estimate`

*Làm theo lời hứa của [`GraphReadSession.estimate`](hop-dong.md#graphreadsessionjava). Ai gọi: [`LimitedGraphSession.estimate`](../execution/hop-dong.md#limitedgraphsessionestimate).*

```java 143
@Override
public SearchEstimate estimate(Label label, List<Condition> conditions) {
    return labels.estimate(label, conditions);
}
```

### `ReadSession.count`

Đếm đỉnh hoặc cạnh của một loại, dừng lại khi đủ `limit`.

*Ai gọi: [`GraphStatistics.count`](dich-vu.md#graphstatisticscount-2).*

```java 149
public long count(Label label, long limit) {
    return labels.count(label, limit);
}
```

- **Dòng 150.** [`LabelReader.count`](doc.md#labelreadercount): Đếm dòng, dừng lại khi đủ `limit`.

### `ReadSession.whole`

*Làm theo lời hứa của [`GraphReadSession.whole`](hop-dong.md#graphreadsessionjava). Ai gọi: [`ResultStore.save`](dich-vu.md#resultstoresave), [`LimitedGraphSession.whole`](../execution/hop-dong.md#limitedgraphsessionwhole).*

```java 153
@Override
public boolean whole() {
    return context.access().whole(Action.READ);
}
```

- **Dòng 155.** [`Access.whole`](../auth/hop-dong.md#accesswhole): Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

### `ReadSession.rows`

Các dòng của kho, cho những phần trong miền đọc loại dòng riêng của mình.

Cửa sau cho các lớp **cùng module** cần đọc bảng riêng của mình. Không có trong giao diện ở `api`, nên module khác không thấy.

*Ai gọi: [`ResultStore.position`](dich-vu.md#resultstoreposition), [`ResultStore.rows`](dich-vu.md#resultstorerows), [`ResultStore.heads`](dich-vu.md#resultstoreheads), [`GraphSessions.batches`](#graphsessionsbatches). Kiểm thử gọi thẳng: `Fixture`.*

```java 159
public StoreReader rows() {
    return context.rows();
}
```

### `ReadSession.edgeLabels`

*Ai gọi: [`ReadSession.edges`](#readsessionedges), [`ReadSession.edgeParts`](#readsessionedgeparts).*

```java 163
private List<EdgeLabel> edgeLabels(List<String> names) {
    return names.stream().map(schema()::edgeLabel).toList();
}
```

- **Dòng 164.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

## `WriteSession.java`

*Lớp, 202 dòng, `graphdata/session/WriteSession.java`.*

Đọc và sửa một đồ thị trong một giao dịch. Chỉ dùng được bên trong `GraphDataService.write`. Như `ReadSession`, lớp này chỉ là mặt tiền: việc ghi nằm ở các lớp trong thư mục `write`.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `BiFunction` (nhận hai thứ, trả một).

**Dùng của dự án:** [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`IfExists`](kieu.md#ifexistsjava), [`Merge`](kieu.md#mergejava), [`Vertex`](kieu.md#vertexjava), [`ChangeRecorder`](bao-tri.md#changerecorderjava), [`ReadContext`](doc.md#readcontextjava), [`EdgeWriter`](ghi.md#edgewriterjava), [`VertexWriter`](ghi.md#vertexwriterjava), [`WriteContext`](ghi.md#writecontextjava), [`Index`](../schema/kieu.md#indexjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 28
public final class WriteSession extends ReadSession implements GraphWriteSession {
    private final StoreTransaction tx;
    private final WriteContext write;
    private final VertexWriter vertices;
    private final EdgeWriter edges;
    /** Null là không ai cần biết đồ thị này đổi gì. */
    private final ChangeRecorder recorder;
```

- **Dòng 28.** `extends ReadSession`: thừa hưởng từ [`ReadSession`](#readsessionjava). `implements`: [`GraphWriteSession`](hop-dong.md#graphwritesessionjava) (Sửa một đồ thị).
- **Dòng 29.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi.
- **Dòng 30.** `write`: [`WriteContext`](ghi.md#writecontextjava). Những gì mọi phần của một giao dịch ghi dùng chung.
- **Dòng 31.** `vertices`: [`VertexWriter`](ghi.md#vertexwriterjava). Thêm, sửa, gộp, xóa đỉnh.
- **Dòng 32.** `edges`: [`EdgeWriter`](ghi.md#edgewriterjava). Thêm, sửa, gộp, xóa cạnh.

### `WriteSession (tạo)`

*Ai gọi: [`GraphSessions.writing`](#graphsessionswriting), [`WriteSession.together`](#writesessiontogether).*

```java 36
WriteSession(StoreTransaction tx, ReadContext context, ChangeRecorder recorder) {
    super(context);
    this.tx = tx;
    this.recorder = recorder;
    this.write = WriteContext.of(tx, context, recorder);
    this.vertices = new VertexWriter(write);
    this.edges = new EdgeWriter(write);
}
```

- **Dòng 37.** `super(context);`: Phiên ghi cũng đọc được, nên kế thừa phiên đọc và đưa phần đọc cho lớp cha.
- **Dòng 40.** `this.write = WriteContext.of(tx, context, recorder);`: Dựng bộ đồ nghề một lần, dùng cho mọi đỉnh và cạnh của phiên này.

### `WriteSession.finish`

Gọi ở cuối giao dịch, trước khi chốt.

*Ai gọi: [`GraphSessions.writing`](#graphsessionswriting), [`WriteSession.together`](#writesessiontogether).*

```java 46
void finish() {
    write.properties().requireComplete();
    if (recorder != null) {
        recorder.finish(tx);
    }
}
```

- **Dòng 47.** `write.properties().requireComplete();`: Lúc này mọi mệnh đề đã chạy xong, thứ gì còn thiếu là thiếu thật.

### `WriteSession.completeLater`

*Làm theo lời hứa của [`GraphWriteSession.completeLater`](hop-dong.md#graphwritesessionjava). Ai gọi: [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor).*

```java 53
@Override
public void completeLater() {
    write.properties().completeLater();
}
```

- **Dòng 53.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 55.** [`PropertyValidator.completeLater`](ghi.md#propertyvalidatorcompletelater): Từ đây chỉ kiểm tra thuộc tính bắt buộc ở cuối giao dịch.

### `WriteSession.keepIds`

*Làm theo lời hứa của [`GraphWriteSession.keepIds`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite).*

```java 58
@Override
public void keepIds() {
    vertices.keepIds();
}
```

- **Dòng 60.** [`VertexWriter.keepIds`](ghi.md#vertexwriterkeepids): Từ đây nhận cả ID đưa vào cho những loại đỉnh mà bình thường tự sinh ID.

### `WriteSession.addVertex`

*Làm theo lời hứa của [`GraphWriteSession.addVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.addVertex`](dich-vu.md#vertexserviceaddvertex). Kiểm thử gọi thẳng: `AnswerTest`, `AskTest`, `Company`, `ProposalWriterTest` và 29 lớp khác.*

```java 63
@Override
public Vertex addVertex(String label, Object id, Map<String, ?> values) {
    return addVertex(label, id, values, IfExists.REPLACE);
}
```

### `WriteSession.addVertex (2)`

*Làm theo lời hứa của [`GraphWriteSession.addVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`WriteSession.addVertex`](#writesessionaddvertex), [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload), [`WriteClauses.addVertex`](../query/chay.md#writeclausesaddvertex), [`GremlinGraph.addVertex`](../query/gremlin.md#gremlingraphaddvertex). Kiểm thử gọi thẳng: `SpeedCheck`.*

```java 68
@Override
public Vertex addVertex(String label, Object id, Map<String, ?> values, IfExists rule) {
    return vertices.add(label, id, values, rule);
}
```

### `WriteSession.holdVertex`

*Làm theo lời hứa của [`GraphWriteSession.holdVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`WriteClauses.hold`](../query/chay.md#writeclauseshold).*

```java 73
@Override
public void holdVertex(Object id) {
    write.locks().vertex(id);
}
```

### `WriteSession.holdEdge`

*Làm theo lời hứa của [`GraphWriteSession.holdEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`WriteClauses.hold`](../query/chay.md#writeclauseshold).*

```java 78
@Override
public void holdEdge(EdgeId id) {
    write.locks().edge(id);
}
```

### `WriteSession.updateVertex`

*Làm theo lời hứa của [`GraphWriteSession.updateVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.updateVertex`](dich-vu.md#vertexserviceupdatevertex), [`WriteClauses.update`](../query/chay.md#writeclausesupdate), [`GremlinProperties.OfVertex.remove`](../query/gremlin.md#gremlinpropertiesofvertexremove), [`GremlinVertex.property`](../query/gremlin.md#gremlinvertexproperty). Kiểm thử gọi thẳng: `ElementTest`, `SchemaJobsTest`, `OutboxTest`, `RandomOperationsTest` và 1 lớp khác.*

```java 83
@Override
public Vertex updateVertex(Object id, Map<String, ?> changes) {
    return vertices.update(id, changes);
}
```

### `WriteSession.writeOlap`

*Làm theo lời hứa của [`GraphWriteSession.writeOlap`](hop-dong.md#graphwritesessionjava). Ai gọi: [`VertexService.writeComputedValues`](dich-vu.md#vertexservicewritecomputedvalues-2). Kiểm thử gọi thẳng: `OlapTest`, `ExploreTest`.*

```java 88
@Override
public Vertex writeOlap(Object id, Map<String, ?> values) {
    return vertices.writeOlap(id, values);
}
```

- **Dòng 90.** [`VertexWriter.writeOlap`](ghi.md#vertexwriterwriteolap): Ghi thuộc tính OLAP, không đụng tới thuộc tính thường.

### `WriteSession.mergeVertex`

*Làm theo lời hứa của [`GraphWriteSession.mergeVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices). Kiểm thử gọi thẳng: `OutboxTest`, `MergeTest`.*

```java 93
@Override
public Vertex mergeVertex(String label, Object id, Map<String, ?> values, Map<String, Merge> rules) {
    return vertices.merge(label, id, values, rules);
}
```

- **Dòng 95.** [`VertexWriter.merge`](ghi.md#vertexwritermerge): Có rồi thì chỉ đụng tới những thuộc tính nằm trong `values`.

### `WriteSession.removeVertex`

*Làm theo lời hứa của [`GraphWriteSession.removeVertex`](hop-dong.md#graphwritesessionjava). Ai gọi: [`LimitedGraphSession.removeVertex`](../execution/hop-dong.md#limitedgraphsessionremovevertex), [`GraphSessions.removeVertex`](#graphsessionsremovevertex). Kiểm thử gọi thẳng: `SimilarVerticesTest`, `GraphFileImportTest`, `StatisticsTest`, `OlapTest` và 1 lớp khác.*

```java 98
@Override
public boolean removeVertex(Object id) {
    return vertices.remove(id);
}
```

- **Dòng 100.** [`VertexWriter.remove`](ghi.md#vertexwriterremove): Trả về false nếu không có đỉnh này, hoặc không được xem.

### `WriteSession.addEdge`

*Làm theo lời hứa của [`GraphWriteSession.addEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`EdgeService.addEdge`](dich-vu.md#edgeserviceaddedge-2), [`GraphFileImport.write`](dich-vu.md#graphfileimportwrite). Kiểm thử gọi thẳng: `AnswerTest`, `AskTest`, `Company`, `SimilarVerticesTest` và 21 lớp khác.*

```java 103
@Override
public Edge addEdge(String label, Object source, Object target, Map<String, ?> values) {
    return addEdge(label, source, target, values, IfExists.REPLACE);
}
```

### `WriteSession.addEdge (2)`

*Làm theo lời hứa của [`GraphWriteSession.addEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`WriteSession.addEdge`](#writesessionaddedge), [`RowWriter.edges`](../ingest/nap.md#rowwriteredges), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload), [`WriteClauses.addEdge`](../query/chay.md#writeclausesaddedge), [`GremlinGraph.addEdge`](../query/gremlin.md#gremlingraphaddedge). Kiểm thử gọi thẳng: `SpeedCheck`.*

```java 108
@Override
public Edge addEdge(String label, Object source, Object target, Map<String, ?> values, IfExists rule) {
    return edges.add(label, source, target, values, rule);
}
```

### `WriteSession.updateEdge`

*Làm theo lời hứa của [`GraphWriteSession.updateEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge), [`WriteClauses.update`](../query/chay.md#writeclausesupdate), [`GremlinEdge.property`](../query/gremlin.md#gremlinedgeproperty). Kiểm thử gọi thẳng: `ElementTest`.*

```java 113
@Override
public Edge updateEdge(EdgeId id, Map<String, ?> changes) {
    return edges.update(id, changes);
}
```

### `WriteSession.mergeEdge`

*Làm theo lời hứa của [`GraphWriteSession.mergeEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`RowWriter.edges`](../ingest/nap.md#rowwriteredges). Kiểm thử gọi thẳng: `MergeTest`.*

```java 118
@Override
public Edge mergeEdge(String label, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules) {
    return edges.merge(label, source, target, values, rules);
}
```

- **Dòng 120.** [`EdgeWriter.merge`](ghi.md#edgewritermerge): Có rồi thì chỉ đụng tới những thuộc tính nằm trong `values`.

### `WriteSession.removeEdge`

*Làm theo lời hứa của [`GraphWriteSession.removeEdge`](hop-dong.md#graphwritesessionjava). Ai gọi: [`EdgeService.removeEdge`](dich-vu.md#edgeserviceremoveedge), [`WriteClauses.delete`](../query/chay.md#writeclausesdelete), [`GremlinEdge.remove`](../query/gremlin.md#gremlinedgeremove). Kiểm thử gọi thẳng: `ElementTest`, `RandomOperationsTest`.*

```java 123
@Override
public boolean removeEdge(EdgeId id) {
    return edges.remove(id);
}
```

- **Dòng 125.** [`EdgeWriter.remove`](ghi.md#edgewriterremove): Trả về false nếu không có cạnh này, hoặc không được xem.

### `WriteSession.attempt`

*Làm theo lời hứa của [`GraphWriteSession.attempt`](hop-dong.md#graphwritesessionjava). Ai gọi: [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite-2), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite-2). Kiểm thử gọi thẳng: `OutboxTest`, `MergeTest`.*

```java 128
@Override
public String attempt(Runnable work) {
    tx.mark();
    int recorded = recorder == null ? 0 : recorder.size();
    try {
        work.run();
        return null;
    } catch (DomainException e) {
        if (e.code() == ErrorCode.ACCESS_DENIED) {
            throw e;
        }
        tx.back();
        if (recorder != null) {
            recorder.back(recorded);
        }
        write.ends().forgetAll();
        return e.getMessage();
    }
}
```

- **Dòng 130.** `tx.mark();`: Đánh dấu một chỗ trong giao dịch. Tên trong SQL: *savepoint*.
- **Dòng 136.** `if (e.code() == ErrorCode.ACCESS_DENIED) {`: Thiếu quyền thì dòng nào cũng thiếu. Báo 500 lỗi giống nhau không giúp gì.
- **Dòng 139.** `tx.back();`: Quay về chỗ đánh dấu, những gì ghi trước đó còn nguyên.
- **Dòng 140.** `if (recorder != null) {`: Danh sách tin báo cũng phải quay lại, nếu không sẽ báo ra ngoài một thay đổi chưa từng xảy ra.
- **Dòng 141.** [`ChangeRecorder.back`](bao-tri.md#changerecorderback): Bỏ những gì nhớ sau lúc có `size` bước, vì phần đó của giao dịch vừa bị bỏ.
- **Dòng 143.** [`EndpointValidator.forgetAll`](ghi.md#endpointvalidatorforgetall): Một phần của giao dịch vừa bị bỏ, và những lock lấy trong phần đó cũng được nhả.

### `WriteSession.together`

*Làm theo lời hứa của [`GraphWriteSession.together`](hop-dong.md#graphwritesessionjava). Ai gọi: [`Importer.Run.writeParts`](../ingest/nap.md#importerrunwriteparts).*

```java 148
@Override
public <P, T> List<T> together(List<P> pieces, BiFunction<GraphWriteSession, P, T> work) {
    return tx.together(pieces, (part, piece) -> {
        WriteSession session = new WriteSession(
                part,
                ReadContext.of(part, context.full(), context.access(), false),
                recorder == null ? null : recorder.another());
        T result = work.apply(session, piece);
        session.finish();
        return result;
    });
}
```

- **Dòng 150.** [`StoreTransaction.together`](../store/kho.md#storetransactiontogether): Chia việc cho nhiều luồng.
- **Dòng 153.** Mỗi luồng có hộp đồ nghề riêng. Dùng chung thì hai luồng giẫm lên biến của nhau.
- **Dòng 154.** [`ChangeRecorder.another`](bao-tri.md#changerecorderanother): Cho một phần khác của cùng giao dịch, xem `GraphWriteSession.together`.
- **Dòng 156.** [`WriteSession.finish`](#writesessionfinish): Gọi ở cuối giao dịch, trước khi chốt.

### `WriteSession.holdNote`

*Làm theo lời hứa của [`GraphWriteSession.holdNote`](hop-dong.md#graphwritesessionjava). Ai gọi: [`Importer.Run.begin`](../ingest/nap.md#importerrunbegin), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite), [`Importer.Run.mark`](../ingest/nap.md#importerrunmark).*

```java 161
@Override
public String holdNote(String name) {
    byte[] content = tx.lock(Table.NOTE, name.getBytes(StandardCharsets.UTF_8));
    return content == null ? null : new String(content, StandardCharsets.UTF_8);
}
```

- **Dòng 163.** [`StoreTransaction.lock`](../store/kho.md#storetransactionlock): Giữ khóa này cho riêng mình đến hết giao dịch, rồi trả về giá trị mới nhất.

### `WriteSession.note`

*Làm theo lời hứa của [`GraphWriteSession.note`](hop-dong.md#graphwritesessionjava). Ai gọi: [`Importer.Run.begin`](../ingest/nap.md#importerrunbegin), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite), [`Importer.Run.mark`](../ingest/nap.md#importerrunmark). Kiểm thử gọi thẳng: `MergeTest`.*

```java 167
@Override
public void note(String name, String content) {
    tx.put(Table.NOTE, name.getBytes(StandardCharsets.UTF_8), content.getBytes(StandardCharsets.UTF_8));
}
```

### `WriteSession.removeEdgeAt`

Cạnh ở khóa này của bảng OUT, xóa kể cả khi loại của nó đang bị dọn.

*Ai gọi: [`LabelCleanupJob.run`](bao-tri.md#labelcleanupjobrun).*

```java 173
public void removeEdgeAt(byte[] outKey) {
    write.rows().removeEdge(outKey);
}
```

- **Dòng 174.** [`ElementRowWriter.removeEdge`](ghi.md#elementrowwriterremoveedge): Xóa cạnh ở khóa này của bảng OUT, kể cả khi loại của nó đang bị dọn.

### `WriteSession.removeEdgesBefore`

Xóa trước một đợt cạnh của một đỉnh sắp bị xóa.

*Ai gọi: [`GraphSessions.removeVertex`](#graphsessionsremovevertex).*

```java 178
int removeEdgesBefore(Object id, int limit) {
    return vertices.removeEdgesBefore(id, limit);
}
```

- **Dòng 179.** [`VertexWriter.removeEdgesBefore`](ghi.md#vertexwriterremoveedgesbefore): Xóa trước một đợt cạnh của một đỉnh sắp bị xóa.

### `WriteSession.removeExpiredEdge`

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 182
public boolean removeExpiredEdge(byte[] outKey) {
    return edges.removeExpired(outKey);
}
```

- **Dòng 183.** [`EdgeWriter.removeExpired`](ghi.md#edgewriterremoveexpired): Xóa cạnh ở khóa này của bảng OUT nếu nó đã hết hạn.

### `WriteSession.removeExpiredVertex`

*Ai gọi: [`ExpirationSweeper.sweep`](bao-tri.md#expirationsweepersweep).*

```java 186
public boolean removeExpiredVertex(Object id) {
    return vertices.removeExpired(id);
}
```

- **Dòng 187.** [`VertexWriter.removeExpired`](ghi.md#vertexwriterremoveexpired): Xóa đỉnh và mọi cạnh của nó nếu nó đã hết hạn.

### `WriteSession.addToIndex`

Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng.

*Ai gọi: [`IndexBuildJob.addToIndex`](bao-tri.md#indexbuildjobaddtoindex).*

```java 191
public void addToIndex(Index index, boolean edge, byte[] key) {
    write.rows().addToIndex(index, edge, key);
}
```

- **Dòng 192.** [`ElementRowWriter.addToIndex`](ghi.md#elementrowwriteraddtoindex): Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng.

### `WriteSession.putRow`

*Ai gọi: [`ResultStore.writeBatch`](dich-vu.md#resultstorewritebatch), [`ResultStore.head`](dich-vu.md#resultstorehead).*

```java 195
public void putRow(Table table, byte[] key, byte[] value) {
    tx.put(table, key, value);
}
```

### `WriteSession.removeRow`

*Ai gọi: [`ResultStore.removeRows`](dich-vu.md#resultstoreremoverows), [`DataSweep.removeRows`](bao-tri.md#datasweepremoverows-2).*

```java 199
public void removeRow(Table table, byte[] key) {
    tx.delete(table, key);
}
```

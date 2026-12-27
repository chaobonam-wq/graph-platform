# Việc chạy nền và thay đổi chờ gửi

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 12 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`DataSweep.java`](#datasweepjava) | Bean | Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được. |
| [`ExpirationSweeper.java`](#expirationsweeperjava) | Bean | Dọn đỉnh và cạnh đã hết thời hạn sống. |
| [`IndexBuildJob.java`](#indexbuildjobjava) | Lớp | Đưa dữ liệu có sẵn vào một chỉ mục mới, hoặc dựng lại một chỉ mục cũ. |
| [`IndexCleanupJob.java`](#indexcleanupjobjava) | Lớp | Xóa các dòng của một chỉ mục đã bỏ. |
| [`LabelCleanupJob.java`](#labelcleanupjobjava) | Lớp | Xóa mọi đỉnh hoặc cạnh của một loại đã bỏ. |
| [`OlapCleanupJob.java`](#olapcleanupjobjava) | Lớp | Xóa giá trị của một thuộc tính OLAP ở mọi đỉnh. |
| [`SchemaChangeListener.java`](#schemachangelistenerjava) | Bean | Khi schema đổi thì dữ liệu có sẵn phải đổi theo. |
| [`SchemaJob.java`](#schemajobjava) | Lớp nền (abstract) | Một tác vụ nền sửa dữ liệu có sẵn cho khớp với một thay đổi của schema. |
| [`SchemaJobConfiguration.java`](#schemajobconfigurationjava) | Cấu hình Spring | Các tác vụ đi theo thay đổi của schema. |
| [`ChangeRecorder.java`](#changerecorderjava) | Lớp | Nhớ những đỉnh, cạnh mà một giao dịch đã đổi, để cuối giao dịch cất vào `OutboxEntry`. |
| [`OutboxEntry.java`](#outboxentryjava) | Record | Một dòng của bảng CHANGE: những thay đổi của một giao dịch, đang chờ báo ra ngoài. |
| [`OutboxService.java`](#outboxservicejava) | Bean | Những thay đổi của đồ thị đang chờ gửi cho hệ thống khác (mẫu *Transactional Outbox*). |

## `DataSweep.java`

*Bean, 58 dòng, `graphdata/maintenance/DataSweep.java`.*

Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaJob.Target`](#schemajobjava), [`GraphSessions`](phien.md#graphsessionsjava), [`CurrentStore`](ma-hoa.md#currentstorejava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 16
@Component
class DataSweep {
    private final GraphSessions data;
    private final CurrentStore stores;

    DataSweep(GraphSessions data, CurrentStore stores) {
        this.data = data;
        this.stores = stores;
    }
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `data`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 19.** `stores`: [`CurrentStore`](ma-hoa.md#currentstorejava). Kho mà một đồ thị đang dùng ngay lúc này.
- **Dòng 21.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 22.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `DataSweep.eachOf`

Đưa cho `work` khóa của mọi đỉnh hoặc cạnh thuộc một loại.

*Ai gọi: [`IndexBuildJob.run`](#indexbuildjobrun), [`LabelCleanupJob.run`](#labelcleanupjobrun).*

```java 27
void eachOf(Graph graph, Target target, TaskRun run, Consumer<List<byte[]>> work) {
    byte[] prefix = ElementCodec.labelPrefix(target.edge(), target.label());
    long total = Math.max(1, stores.of(graph).estimate(Table.LABEL));
    stores.useLatestSchema(graph);
    data.batches(
            graph,
            Table.LABEL,
            prefix,
            StoreReader.after(prefix),
            done -> run.progress((int) (100 * done / total)),
            keys -> work.accept(keys.stream().map(ElementCodec::keyInLabel).toList()));
}
```

- **Dòng 29.** Ít nhất là 1, để phép chia phần trăm không chia cho 0. `max` của `Math`: lấy số lớn hơn.
- **Dòng 30.** `stores.useLatestSchema(graph);`: Phải đứng trước lúc quét, xem [`CurrentStore.useLatestSchema`](ma-hoa.md#currentstoreuselatestschema).
- **Dòng 31.** [`GraphSessions.batches`](phien.md#graphsessionsbatches): Chạy qua một đoạn khóa theo từng đợt, để việc dài không giữ lock và ảnh chụp quá lâu.
- **Dòng 35.** [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.
- **Dòng 36.** [`TaskRun.progress`](../task/tac-vu.md#taskrunjava): Báo đã làm được bao nhiêu phần trăm. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 37.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`ElementCodec.keyInLabel`](ma-hoa.md#elementcodeckeyinlabel): Khóa ở bảng chính nằm trong một khóa của LABEL. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `DataSweep.removeRows`

Xóa mọi dòng có khóa bắt đầu như vậy.

*Ai gọi: [`IndexBuildJob.run`](#indexbuildjobrun), [`IndexCleanupJob.run`](#indexcleanupjobrun), [`OlapCleanupJob.run`](#olapcleanupjobrun).*

```java 41
void removeRows(Graph graph, Table table, byte[] prefix, TaskRun run) {
    stores.useLatestSchema(graph);
    data.batches(
            graph,
            table,
            prefix,
            StoreReader.after(prefix),
            done -> run.progress(0),
            keys -> removeRows(graph, table, keys));
}
```

- **Dòng 48.** `run.progress(0)`: Không biết tổng số nên báo 0, nhưng vẫn phải gọi: đây cũng là lúc tác vụ biết mình có bị hủy không.

### `DataSweep.removeRows (2)`

*Ai gọi: [`DataSweep.removeRows`](#datasweepremoverows).*

```java 52
private void removeRows(Graph graph, Table table, List<byte[]> keys) {
    data.writing(graph, session -> {
        keys.forEach(key -> session.removeRow(table, key));
        return null;
    });
}
```

- **Dòng 53.** [`GraphSessions.writing`](phien.md#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 54.** `forEach` của `Iterable`: làm một việc với từng phần tử.

## `ExpirationSweeper.java`

*Bean, 64 dòng, `graphdata/maintenance/ExpirationSweeper.java`.*

Dọn đỉnh và cạnh đã hết thời hạn sống. Người đọc không thấy chúng từ lúc hết hạn, ở đây chỉ là lấy lại chỗ.

**Mượn từ thư viện**

- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphSessions`](phien.md#graphsessionsjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 16
@Component
public class ExpirationSweeper {
    private static final Logger LOG = LoggerFactory.getLogger(ExpirationSweeper.class);

    private final GraphSessions data;
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;

    ExpirationSweeper(GraphSessions data, GraphCatalog graphs, SchemaCatalog schemas) {
        this.data = data;
        this.graphs = graphs;
        this.schemas = schemas;
    }
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 20.** `data`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.
- **Dòng 21.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 22.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.

### `ExpirationSweeper.sweepAll`

*Ai gọi: bộ hẹn giờ của Spring.*

```java 30
@Scheduled(fixedDelayString = "${graph.element.sweep-every:1m}")
void sweepAll() {
    for (Graph graph : graphs.all()) {
        try {
            if (schemas.of(graph).everyLabel().stream().anyMatch(label -> label.ttl() > 0)) {
                CurrentUser.asSystem(() -> {
                    sweep(graph);
                    return null;
                });
            }
        } catch (RuntimeException e) {
            LOG.warn("Chưa dọn được dữ liệu hết hạn của đồ thị {}, sẽ thử lại sau", graph.id(), e);
        }
    }
}
```

- **Dòng 30.** Chạy lại sau khi lần trước xong một phút. Đọc từ cấu hình, sau dấu hai chấm là giá trị mặc định. [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 1 phút, đổi được bằng cài đặt `graph.element.sweep-every`.
- **Dòng 32.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 34.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. [`Schema.everyLabel`](../schema/kieu.md#schemaeverylabel): Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa. [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi. [`Label.ttl`](../schema/kieu.md#labeljava): Thời hạn sống tính bằng mili giây, 0 là không hết hạn.
- **Dòng 35.** `CurrentUser.asSystem(() -> {`: Việc nền không có ai đăng nhập. Chạy dưới danh nghĩa hệ thống để qua được chỗ hỏi quyền.
- **Dòng 40.** `} catch (RuntimeException e) {`: Bắt trong vòng lặp: một đồ thị hỏng không làm các đồ thị khác bị bỏ. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 41.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

### `ExpirationSweeper.sweep`

*Ai gọi: [`ExpirationSweeper.sweepAll`](#expirationsweepersweepall). Kiểm thử gọi thẳng: `ElementTest`, `OutboxTest`.*

```java 46
public void sweep(Graph graph) {
    data.batches(
            graph,
            Table.EXPIRY,
            new byte[0],
            ElementCodec.expiredBy(System.currentTimeMillis()),
            done -> {},
            keys -> {
                for (byte[] key : keys) {
                    byte[] owner = ElementCodec.keyInExpiry(key);
                    if (ElementCodec.edgeInExpiry(key)) {
                        data.writing(graph, editor -> editor.removeExpiredEdge(owner));
                    } else {
                        data.writing(graph, editor -> editor.removeExpiredVertex(ElementCodec.vertexId(owner)));
                    }
                }
            });
}
```

- **Dòng 47.** [`GraphSessions.batches`](phien.md#graphsessionsbatches): Chạy qua một đoạn khóa theo từng đợt, để việc dài không giữ lock và ảnh chụp quá lâu.
- **Dòng 50.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 51.** `ElementCodec.expiredBy(System.currentTimeMillis())`: Bảng `EXPIRY` xếp theo giờ, nên chỉ đọc phần đã hết hạn. Một tỷ đỉnh mà không cái nào hết hạn thì gần như không tốn gì. `currentTimeMillis` của `System`: giờ hiện tại, tính bằng phần nghìn giây.
- **Dòng 57.** [`GraphSessions.writing`](phien.md#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.

## `IndexBuildJob.java`

*Lớp, 56 dòng, `graphdata/maintenance/IndexBuildJob.java`.*

Đưa dữ liệu có sẵn vào một chỉ mục mới, hoặc dựng lại một chỉ mục cũ.

Dựng chỉ mục trong lúc hệ thống vẫn chạy, không ai phải dừng. Ba bước:

1. Chỉ mục mang trạng thái `CREATING`. Từ lúc này ai ghi gì mới cũng ghi vào nó.
2. Tác vụ quét dữ liệu cũ, đưa từng đỉnh vào.
3. Xong thì chuyển sang `CREATED`, từ lúc này việc tìm mới dùng nó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphSessions`](phien.md#graphsessionsjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Status`](../schema/kieu.md#statusjava), [`Table`](../store/kho.md#tablejava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 16
class IndexBuildJob extends SchemaJob {
    static final String BUILD = "create_index";
    static final String REBUILD = "rebuild_index";

    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;
```

- **Dòng 16.** `extends SchemaJob`: thừa hưởng từ [`SchemaJob`](#schemajobjava).
- **Dòng 20.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 21.** `data`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.
- **Dòng 22.** `sweep`: [`DataSweep`](#datasweepjava). Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

### `IndexBuildJob (tạo)`

*Ai gọi: [`SchemaJobConfiguration.indexBuilder`](#schemajobconfigurationindexbuilder), [`SchemaJobConfiguration.indexRebuilder`](#schemajobconfigurationindexrebuilder).*

```java 24
IndexBuildJob(String type, GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
    super(type, graphs);
    this.schemas = schemas;
    this.data = data;
    this.sweep = sweep;
}
```

### `IndexBuildJob.run`

*Làm theo lời hứa của [`SchemaJob.run`](#schemajobrun). Ai gọi: [`SchemaJob.run`](#schemajobrun-2).*

```java 31
@Override
void run(Graph graph, TaskRun run) {
    Target target = run.input(Target.class);
    Label label = target.find(schemas.of(graph));
    Index index = label == null ? null : label.index(target.index()).orElse(null);
    if (index == null || index.status() != Status.CREATING || label.status() == Status.DELETING) {
        return;
    }
    // Bỏ những gì lần dựng trước để lại, rồi mới quét. Trong lúc quét, ai ghi gì mới thì tự ghi cả vào chỉ mục.
    sweep.removeRows(graph, Table.INDEX, ElementCodec.indexPrefix(index.id(), List.of()), run);
    sweep.eachOf(graph, target, run, keys -> addToIndex(graph, index, target.edge(), keys));
    schemas.indexBuilt(graph.id(), index.id(), true);
}
```

- **Dòng 31.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 33.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 34.** [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.
- **Dòng 35.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 36.** Trong lúc chờ, chỉ mục đã bị xóa hoặc đã dựng xong. Tác vụ chạy lại vẫn an toàn.
- **Dòng 40.** [`DataSweep.removeRows`](#datasweepremoverows): Xóa mọi dòng có khóa bắt đầu như vậy. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 41.** [`DataSweep.eachOf`](#datasweepeachof): Đưa cho `work` khóa của mọi đỉnh hoặc cạnh thuộc một loại.
- **Dòng 42.** [`SchemaCatalog.indexBuilt`](../schema/hop-dong.md#schemacatalogjava): Báo chỉ mục đã dựng xong, hoặc dựng lỗi.

### `IndexBuildJob.addToIndex`

*Ai gọi: [`IndexBuildJob.run`](#indexbuildjobrun).*

```java 45
private void addToIndex(Graph graph, Index index, boolean edge, List<byte[]> keys) {
    data.writing(graph, session -> {
        keys.forEach(key -> session.addToIndex(index, edge, key));
        return null;
    });
}
```

- **Dòng 46.** [`GraphSessions.writing`](phien.md#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.
- **Dòng 47.** [`WriteSession.addToIndex`](phien.md#writesessionaddtoindex): Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng.

### `IndexBuildJob.failed`

*Làm theo lời hứa của [`TaskHandler.failed`](../task/tac-vu.md#taskhandlerfailed). Ai gọi: [`TaskRunner.fail`](../task/tac-vu.md#taskrunnerfail).*

```java 52
@Override
public void failed(TaskRun run) {
    schemas.indexBuilt(run.graphId(), run.input(Target.class).index(), false);
}
```

- **Dòng 54.** Đánh dấu hỏng để màn hình hiện nút dựng lại. Hay gặp nhất: dựng chỉ mục duy nhất trên dữ liệu có trùng.

## `IndexCleanupJob.java`

*Lớp, 31 dòng, `graphdata/maintenance/IndexCleanupJob.java`.*

Xóa các dòng của một chỉ mục đã bỏ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Table`](../store/kho.md#tablejava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 13
class IndexCleanupJob extends SchemaJob {
    static final String TYPE = "remove_index";

    private final SchemaCatalog schemas;
    private final DataSweep sweep;
```

- **Dòng 13.** `extends SchemaJob`: thừa hưởng từ [`SchemaJob`](#schemajobjava).
- **Dòng 16.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 17.** `sweep`: [`DataSweep`](#datasweepjava). Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

### `IndexCleanupJob (tạo)`

*Ai gọi: [`SchemaJobConfiguration.indexCleaner`](#schemajobconfigurationindexcleaner).*

```java 19
IndexCleanupJob(GraphCatalog graphs, SchemaCatalog schemas, DataSweep sweep) {
    super(TYPE, graphs);
    this.schemas = schemas;
    this.sweep = sweep;
}
```

### `IndexCleanupJob.run`

*Làm theo lời hứa của [`SchemaJob.run`](#schemajobrun). Ai gọi: [`SchemaJob.run`](#schemajobrun-2).*

```java 25
@Override
void run(Graph graph, TaskRun run) {
    long index = run.input(Target.class).index();
    sweep.removeRows(graph, Table.INDEX, ElementCodec.indexPrefix(index, List.of()), run);
    schemas.indexCleaned(graph.id(), index);
}
```

- **Dòng 25.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 27.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 28.** [`DataSweep.removeRows`](#datasweepremoverows): Xóa mọi dòng có khóa bắt đầu như vậy.
- **Dòng 29.** `schemas.indexCleaned(graph.id(), index);`: Dọn dữ liệu xong mới bỏ khai báo. Làm ngược lại mà máy tắt giữa chừng thì không còn ai biết phải dọn gì.

## `LabelCleanupJob.java`

*Lớp, 49 dòng, `graphdata/maintenance/LabelCleanupJob.java`.*

Xóa mọi đỉnh hoặc cạnh của một loại đã bỏ.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphSessions`](phien.md#graphsessionsjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Label`](../schema/kieu.md#labeljava), [`Status`](../schema/kieu.md#statusjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 13
class LabelCleanupJob extends SchemaJob {
    static final String TYPE = "remove_schema";

    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;
```

- **Dòng 13.** `extends SchemaJob`: thừa hưởng từ [`SchemaJob`](#schemajobjava).
- **Dòng 16.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 17.** `data`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.
- **Dòng 18.** `sweep`: [`DataSweep`](#datasweepjava). Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

### `LabelCleanupJob (tạo)`

*Ai gọi: [`SchemaJobConfiguration.labelCleaner`](#schemajobconfigurationlabelcleaner).*

```java 20
LabelCleanupJob(GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
    super(TYPE, graphs);
    this.schemas = schemas;
    this.data = data;
    this.sweep = sweep;
}
```

### `LabelCleanupJob.run`

*Làm theo lời hứa của [`SchemaJob.run`](#schemajobrun). Ai gọi: [`SchemaJob.run`](#schemajobrun-2).*

```java 27
@Override
void run(Graph graph, TaskRun run) {
    Target target = run.input(Target.class);
    Label label = target.find(schemas.of(graph));
    if (label == null || label.status() != Status.DELETING) {
        return;
    }
    sweep.eachOf(graph, target, run, keys -> {
        if (target.edge()) {
            data.writing(graph, session -> {
                keys.forEach(session::removeEdgeAt);
                return null;
            });
        } else {
            for (byte[] key : keys) {
                run.progress(0);
                data.removeVertex(graph, ElementCodec.vertexId(key));
            }
        }
    });
    schemas.labelCleaned(graph.id(), label);
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 29.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 30.** [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.
- **Dòng 34.** [`DataSweep.eachOf`](#datasweepeachof): Đưa cho `work` khóa của mọi đỉnh hoặc cạnh thuộc một loại.
- **Dòng 36.** [`GraphSessions.writing`](phien.md#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.
- **Dòng 37.** `keys.forEach(session::removeEdgeAt);`: Cạnh thì xóa cả đợt trong một giao dịch.
- **Dòng 42.** [`TaskRun.progress`](../task/tac-vu.md#taskrunjava): Báo đã làm được bao nhiêu phần trăm.
- **Dòng 43.** `data.removeVertex(graph, ElementCodec.vertexId(key));`: Đỉnh thì từng cái một, vì mỗi đỉnh có thể kéo theo rất nhiều cạnh.
- **Dòng 47.** [`SchemaCatalog.labelCleaned`](../schema/hop-dong.md#schemacatalogjava): Báo đã dọn xong mọi đỉnh hoặc cạnh của một loại bị xóa.

## `OlapCleanupJob.java`

*Lớp, 29 dòng, `graphdata/maintenance/OlapCleanupJob.java`.*

Xóa giá trị của một thuộc tính OLAP ở mọi đỉnh.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`OlapProperties`](chi-muc.md#olappropertiesjava), [`Table`](../store/kho.md#tablejava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 10
class OlapCleanupJob extends SchemaJob {
    static final String TYPE = "olap_property_key_clear";
```

- **Dòng 10.** `extends SchemaJob`: thừa hưởng từ [`SchemaJob`](#schemajobjava).
- **Dòng 15.** `sweep`: [`DataSweep`](#datasweepjava). Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

### `OlapCleanupJob.Cleared`

```java 13
record Cleared(long property) {}
```

- **Dòng 13.** `long property`: Dữ liệu vào của tác vụ này, chỉ có một số hiệu. `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `OlapCleanupJob (tạo)`

*Ai gọi: [`SchemaJobConfiguration.olapCleaner`](#schemajobconfigurationolapcleaner).*

```java 17
OlapCleanupJob(GraphCatalog graphs, DataSweep sweep) {
    super(TYPE, graphs);
    this.sweep = sweep;
}
```

### `OlapCleanupJob.run`

*Làm theo lời hứa của [`SchemaJob.run`](#schemajobrun). Ai gọi: [`SchemaJob.run`](#schemajobrun-2).*

```java 22
@Override
void run(Graph graph, TaskRun run) {
    long property = run.input(Cleared.class).property();
    // Bỏ chỉ mục trước, để từ lúc này không ai tìm ra một phần của những giá trị đang bị xóa.
    sweep.removeRows(graph, Table.INDEX, OlapProperties.indexPrefix(property), run);
    sweep.removeRows(graph, Table.OLAP, OlapProperties.prefix(property), run);
}
```

- **Dòng 22.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 24.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 26.** [`DataSweep.removeRows`](#datasweepremoverows): Xóa mọi dòng có khóa bắt đầu như vậy.

### `OlapCleanupJob.sweep`

```java 15
private final DataSweep sweep;
```

## `SchemaChangeListener.java`

*Bean, 105 dòng, `graphdata/maintenance/SchemaChangeListener.java`.*

Khi schema đổi thì dữ liệu có sẵn phải đổi theo. Việc này chạy ở nền, mỗi thay đổi một tác vụ hệ thống.

[`schema`](../schema.md) chỉ báo "vừa thêm chỉ mục". Nó không biết ai nghe. Lớp này nghe và giao việc nền. Nhờ sự kiện, module dưới không phải gọi ngược lên module trên.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`SchemaJob.Target`](#schemajobjava), [`Ids`](kieu.md#idsjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`IndexAdded`](../schema/hop-dong.md#indexaddedjava), [`IndexRemoved`](../schema/hop-dong.md#indexremovedjava), [`LabelRemoved`](../schema/hop-dong.md#labelremovedjava), [`OlapCleared`](../schema/hop-dong.md#olapclearedjava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`Status`](../schema/kieu.md#statusjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava).

### Khai báo

```java 22
@Component
class SchemaChangeListener {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final BackgroundTasks tasks;

    SchemaChangeListener(GraphCatalog graphs, SchemaCatalog schemas, BackgroundTasks tasks) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.tasks = tasks;
    }
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 24.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 25.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 26.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.

### `SchemaChangeListener.onIndexAdded`

*Ai gọi: Spring, khi có sự kiện.*

```java 34
@EventListener
void onIndexAdded(IndexAdded event) {
    submit(
            event.graph(),
            event.again() ? IndexBuildJob.REBUILD : IndexBuildJob.BUILD,
            (event.again() ? "Dựng lại chỉ mục " : "Dựng chỉ mục ")
                    + event.index().name(),
            event.label(),
            event.index());
}
```

- **Dòng 34.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `IndexAdded`, ngay trong giao dịch của bên phát.
- **Dòng 38.** `event.again() ? IndexBuildJob.REBUILD : IndexBuildJob.BUILD`: Cùng một việc, khác tên để người xem danh sách tác vụ phân biệt được.

### `SchemaChangeListener.onIndexRemoved`

*Ai gọi: Spring, khi có sự kiện; và [`SchemaChangeListener.resumeCleanups`](#schemachangelistenerresumecleanups).*

```java 45
@EventListener
void onIndexRemoved(IndexRemoved event) {
    submit(
            event.graph(),
            IndexCleanupJob.TYPE,
            "Dọn chỉ mục " + event.index().name(),
            event.label(),
            event.index());
}
```

- **Dòng 45.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `IndexRemoved`, ngay trong giao dịch của bên phát.

### `SchemaChangeListener.onLabelRemoved`

*Ai gọi: Spring, khi có sự kiện; và [`SchemaChangeListener.resumeCleanups`](#schemachangelistenerresumecleanups).*

```java 55
@EventListener
void onLabelRemoved(LabelRemoved event) {
    submit(
            event.graph(),
            LabelCleanupJob.TYPE,
            "Dọn dữ liệu loại " + event.label().name(),
            event.label(),
            null);
}
```

- **Dòng 55.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LabelRemoved`, ngay trong giao dịch của bên phát.

### `SchemaChangeListener.onOlapCleared`

*Ai gọi: Spring, khi có sự kiện.*

```java 65
@EventListener
void onOlapCleared(OlapCleared event) {
    tasks.submitSystem(
            event.graph(),
            OlapCleanupJob.TYPE,
            "Xóa giá trị của thuộc tính " + event.key().name(),
            new OlapCleanupJob.Cleared(event.key().id()));
}
```

- **Dòng 65.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `OlapCleared`, ngay trong giao dịch của bên phát.
- **Dòng 67.** [`BackgroundTasks.submitSystem`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ mà dữ liệu cần có để đúng, ví dụ dựng chỉ mục.

### `SchemaChangeListener.onLeadershipTaken`

ID tự sinh có phần đầu là thời gian. Đồng hồ máy này chậm hơn máy chính trước thì phải đi tiếp từ chỗ máy kia.

Máy phụ vừa lên làm máy chính. Đồng hồ hai máy lệch nhau thì ID mới có thể trùng ID cũ, xem [`Ids.after`](kieu.md#idsafter).

*Ai gọi: Spring, khi có sự kiện.*

```java 77
@EventListener
void onLeadershipTaken(LeadershipTaken event) {
    Ids.after(event.latest());
    resumeCleanups();
}
```

- **Dòng 77.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeadershipTaken`, ngay trong giao dịch của bên phát.
- **Dòng 79.** [`Ids.after`](kieu.md#idsafter): Từ giờ chỉ cấp những số lớn hơn mọi số đã cấp tới thời điểm này, tính bằng mili giây.
- **Dòng 80.** [`SchemaChangeListener.resumeCleanups`](#schemachangelistenerresumecleanups): Việc dọn từng bị lỗi, ví dụ vì hết ổ đĩa, thì được thử lại mỗi lần khởi động.

### `SchemaChangeListener.resumeCleanups`

Việc dọn từng bị lỗi, ví dụ vì hết ổ đĩa, thì được thử lại mỗi lần khởi động.

Chạy lúc khởi động hoặc lúc lên làm máy chính: tìm những thứ còn mang dấu "đang xóa" rồi giao dọn tiếp.

*Ai gọi: [`SchemaChangeListener.onLeadershipTaken`](#schemachangelisteneronleadershiptaken).*

```java 84
private void resumeCleanups() {
    for (Graph graph : graphs.all()) {
        if (tasks.busy(graph)) {
            continue;
        }
        Schema schema = schemas.of(graph);
        for (Label label : schema.everyLabel()) {
            if (label.status() == Status.DELETING) {
                onLabelRemoved(new LabelRemoved(graph, label));
            } else {
                label.propertyIndexes().stream()
                        .filter(index -> index.status() == Status.DELETING)
                        .forEach(index -> onIndexRemoved(new IndexRemoved(graph, label, index)));
            }
        }
    }
}
```

- **Dòng 86.** `if (tasks.busy(graph)) {`: Đang có tác vụ chờ chạy thì để nó tự làm.
- **Dòng 87.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 89.** [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.
- **Dòng 90.** [`Schema.everyLabel`](../schema/kieu.md#schemaeverylabel): Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa.
- **Dòng 95.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 96.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `SchemaChangeListener.submit`

*Ai gọi: [`SchemaChangeListener.onIndexAdded`](#schemachangelisteneronindexadded), [`SchemaChangeListener.onIndexRemoved`](#schemachangelisteneronindexremoved), [`SchemaChangeListener.onLabelRemoved`](#schemachangelisteneronlabelremoved).*

```java 102
private void submit(Graph graph, String type, String name, Label label, Index index) {
    tasks.submitSystem(graph, type, name, Target.of(label, index));
}
```

## `SchemaJob.java`

*Lớp nền (abstract), 48 dòng, `graphdata/maintenance/SchemaJob.java`.*

Một tác vụ nền sửa dữ liệu có sẵn cho khớp với một thay đổi của schema. Đồ thị bị xóa trước khi tác vụ chạy thì không còn gì để làm.

Mẫu *Template Method*: lớp cha viết khung (`run` kiểm đồ thị còn không), lớp con viết phần riêng.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 16
abstract class SchemaJob implements TaskHandler {
```

- **Dòng 16.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 29.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `SchemaJob.Target`

Loại và chỉ mục cần xử lý, ghi bằng số hiệu vì tên có thể đã đổi chủ khi tác vụ chạy.

```java 18
record Target(boolean edge, long label, long index) {
```

- **Dòng 18.** `long label`: Dữ liệu vào của tác vụ được cất dưới dạng JSON trong bảng SQL. Dùng số hiệu vì trong lúc chờ, người ta có thể đổi tên loại.

### `SchemaJob.Target.of`

*Ai gọi: [`SchemaChangeListener.submit`](#schemachangelistenersubmit).*

```java 19
static Target of(Label label, Index index) {
    return new Target(label instanceof EdgeLabel, label.id(), index == null ? 0 : index.id());
}
```

- **Dòng 20.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.

### `SchemaJob.Target.find`

*Ai gọi: [`IndexBuildJob.run`](#indexbuildjobrun), [`LabelCleanupJob.run`](#labelcleanupjobrun).*

```java 23
Label find(Schema schema) {
    return edge ? schema.edgeLabel(label) : schema.vertexLabel(label);
}
```

### `SchemaJob.run`

*Người làm thật: [`IndexBuildJob.run`](#indexbuildjobrun), [`IndexCleanupJob.run`](#indexcleanupjobrun), [`LabelCleanupJob.run`](#labelcleanupjobrun), [`OlapCleanupJob.run`](#olapcleanupjobrun). Ai gọi: [`SchemaJob.run`](#schemajobrun-2).*

```java 36
abstract void run(Graph graph, TaskRun run);
```

### `SchemaJob.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 38
@Override
public final String type() {
    return type;
}
```

- **Dòng 38.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SchemaJob.run (2)`

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 43
@Override
public final Object run(TaskRun run) {
    graphs.find(run.graphId()).ifPresent(graph -> run(graph, run));
    return null;
}
```

- **Dòng 44.** `public final Object run(TaskRun run)`: `final`: lớp con không sửa được khung. Chúng chỉ viết hàm `run` hai tham số.
- **Dòng 45.** `graphs.find(run.graphId()).ifPresent(`: Đồ thị bị xóa trong lúc tác vụ chờ thì kết thúc êm, không phải lỗi. `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `SchemaJob.type`

```java 28
private final String type;
```

### `SchemaJob.graphs`

```java 29
private final GraphCatalog graphs;
```

### `SchemaJob.SchemaJob`

```java 31
SchemaJob(String type, GraphCatalog graphs) {
    this.type = type;
    this.graphs = graphs;
}
```

## `SchemaJobConfiguration.java`

*Cấu hình Spring, 52 dòng, `graphdata/maintenance/SchemaJobConfiguration.java`.*

Các tác vụ đi theo thay đổi của schema. Dựng và dựng lại chỉ mục là cùng một việc, chỉ khác tên để người xem phân biệt.

Vì sao không ghi `@Component` lên từng lớp tác vụ? Vì [`IndexBuildJob`](#indexbuildjobjava) cần **hai** đối tượng khác tên từ cùng một lớp, mà `@Component` chỉ tạo một.

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`GraphSessions`](phien.md#graphsessionsjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava).

### Khai báo

```java 14
@Configuration(proxyBeanMethods = false)
class SchemaJobConfiguration {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;

    SchemaJobConfiguration(GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.data = data;
        this.sweep = sweep;
    }
```

- **Dòng 14.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 16.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 17.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 18.** `data`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.
- **Dòng 19.** `sweep`: [`DataSweep`](#datasweepjava). Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được.

### `SchemaJobConfiguration.indexBuilder`

*Ai gọi: Spring, lúc khởi động.*

```java 28
@Bean
TaskHandler indexBuilder() {
    return new IndexBuildJob(IndexBuildJob.BUILD, graphs, schemas, data, sweep);
}
```

- **Dòng 28.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SchemaJobConfiguration.indexRebuilder`

*Ai gọi: Spring, lúc khởi động.*

```java 33
@Bean
TaskHandler indexRebuilder() {
    return new IndexBuildJob(IndexBuildJob.REBUILD, graphs, schemas, data, sweep);
}
```

- **Dòng 33.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SchemaJobConfiguration.indexCleaner`

*Ai gọi: Spring, lúc khởi động.*

```java 38
@Bean
TaskHandler indexCleaner() {
    return new IndexCleanupJob(graphs, schemas, sweep);
}
```

- **Dòng 38.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SchemaJobConfiguration.labelCleaner`

*Ai gọi: Spring, lúc khởi động.*

```java 43
@Bean
TaskHandler labelCleaner() {
    return new LabelCleanupJob(graphs, schemas, data, sweep);
}
```

- **Dòng 43.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SchemaJobConfiguration.olapCleaner`

*Ai gọi: Spring, lúc khởi động.*

```java 48
@Bean
TaskHandler olapCleaner() {
    return new OlapCleanupJob(graphs, sweep);
}
```

- **Dòng 48.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

## `ChangeRecorder.java`

*Lớp, 84 dòng, `graphdata/outbox/ChangeRecorder.java`.*

Nhớ những đỉnh, cạnh mà một giao dịch đã đổi, để cuối giao dịch cất vào `OutboxEntry`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphChangeReader.Action`](hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Change`](hop-dong.md#graphchangereaderjava), [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Edge`](kieu.md#edgejava), [`Element`](kieu.md#elementjava), [`GraphJson`](kieu.md#graphjsonjava), [`Vertex`](kieu.md#vertexjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Values`](../schema/kieu.md#valuesjava), [`StoreTransaction`](../store/kho.md#storetransactionjava).

### Khai báo

```java 19
public final class ChangeRecorder {
```

- **Dòng 24.** `steps`: danh sách có thứ tự.

### `ChangeRecorder.Step`

- `last`: nội dung cuối cùng còn thấy được, là nội dung cũ nếu đã bị xóa

```java 21
private record Step(boolean existed, boolean exists, Element last) {}
```

### `ChangeRecorder.another`

Cho một phần khác của cùng giao dịch, xem `GraphWriteSession.together`.

*Ai gọi: [`WriteSession.together`](phien.md#writesessiontogether).*

```java 32
public ChangeRecorder another() {
    return new ChangeRecorder(full);
}
```

### `ChangeRecorder.add`

*Ai gọi: [`ElementRowWriter.replace`](ghi.md#elementrowwriterreplace).*

```java 36
public void add(StoredElement old, StoredElement now) {
    steps.add(new Step(old != null, now != null, (now == null ? old : now).element()));
}
```

- **Dòng 37.** `(now == null ? old : now).element()`: Đã xóa thì nhớ nội dung cũ, để còn biết ID và loại mà báo.

### `ChangeRecorder.size`

*Ai gọi: [`WriteSession.attempt`](phien.md#writesessionattempt).*

```java 40
public int size() {
    return steps.size();
}
```

### `ChangeRecorder.back`

Bỏ những gì nhớ sau lúc có `size` bước, vì phần đó của giao dịch vừa bị bỏ.

*Ai gọi: [`WriteSession.attempt`](phien.md#writesessionattempt).*

```java 45
public void back(int size) {
    steps.subList(size, steps.size()).clear();
}
```

- **Dòng 46.** `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `ChangeRecorder.finish`

*Ai gọi: [`WriteSession.finish`](phien.md#writesessionfinish).*

```java 49
public void finish(StoreTransaction tx) {
    // Một câu truy vấn có thể tạo đỉnh rồi gán từng thuộc tính. Bên ngoài chỉ cần biết trước và sau giao dịch.
    Map<Object, Step> merged = new LinkedHashMap<>();
    for (Step step : steps) {
        merged.merge(
                step.last().id(), step, (first, last) -> new Step(first.existed(), last.exists(), last.last()));
    }
    OutboxEntry.keep(
            tx,
            merged.values().stream()
                    .filter(step -> step.existed() || step.exists())
                    .map(this::change)
                    .toList());
}
```

- **Dòng 53.** `merged.merge(`: Câu truy vấn tạo đỉnh rồi gán năm thuộc tính là sáu bước. Gộp còn một: "trước giao dịch có không" lấy từ bước đầu, "sau giao dịch có không" lấy từ bước cuối. `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.
- **Dòng 59.** `.filter(step -> step.existed() || step.exists())`: Tạo rồi xóa trong cùng giao dịch thì bên ngoài không cần biết.

### `ChangeRecorder.actionOf`

*Ai gọi: [`ChangeRecorder.change`](#changerecorderchange).*

```java 64
private static Action actionOf(Step step) {
    if (!step.exists()) {
        return Action.DELETED;
    }
    return step.existed() ? Action.UPDATED : Action.CREATED;
}
```

### `ChangeRecorder.change`

*Ai gọi: [`ChangeRecorder.finish`](#changerecorderfinish).*

```java 71
private Change change(Step step) {
    Action action = actionOf(step);
    Map<String, Object> data =
            step.last() instanceof Edge edge ? GraphJson.of(edge) : GraphJson.of((Vertex) step.last());
    if (!full || action == Action.DELETED) {
        data.remove("properties");
    }
    return new Change(
            step.last() instanceof Edge ? "edge" : "vertex",
            action,
            Values.text(step.last().id()),
            data);
}
```

- **Dòng 74.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 75.** `if (!full || action == Action.DELETED) {`: Người quản trị chọn chỉ báo ID, không gửi nội dung ra ngoài.
- **Dòng 81.** [`Values.text`](../schema/kieu.md#valuestext): Dạng chữ, dùng trong ID.

### `ChangeRecorder.full`

```java 23
private final boolean full;
```

### `ChangeRecorder.steps`

```java 24
private final List<Step> steps = new ArrayList<>();
```

### `ChangeRecorder.ChangeRecorder`

```java 27
public ChangeRecorder(boolean full) {
    this.full = full;
}
```

## `OutboxEntry.java`

*Record, 42 dòng, `graphdata/outbox/OutboxEntry.java`.*

Một dòng của bảng CHANGE: những thay đổi của một giao dịch, đang chờ báo ra ngoài.

- `time`: lúc giao dịch được ghi

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`GraphChangeReader.Change`](hop-dong.md#graphchangereaderjava), [`Ids`](kieu.md#idsjava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 16
public record OutboxEntry(long time, List<Change> changes) {
    /** Giao dịch lớn thì chia ra, để người gửi không phải đọc một dòng quá dài. */
    private static final int MOST_IN_ROW = 1000;

    private static final JsonMapper JSON = JsonMapper.builder().build();
```

- **Dòng 20.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.

### `OutboxEntry.keep`

*Ai gọi: [`ChangeRecorder.finish`](#changerecorderfinish), [`OutboxService.startOver`](#outboxservicestartover).*

```java 22
static void keep(StoreTransaction tx, List<Change> changes) {
    for (int from = 0; from < changes.size(); from += MOST_IN_ROW) {
        List<Change> some = changes.subList(from, Math.min(changes.size(), from + MOST_IN_ROW));
        // Kèm số thay đổi trong khóa, để đếm được mà không phải đọc nội dung.
        byte[] key = ByteBuffer.allocate(Long.BYTES + Integer.BYTES)
                .putLong(Ids.next())
                .putInt(some.size())
                .array();
        tx.put(Table.CHANGE, key, JSON.writeValueAsBytes(new OutboxEntry(System.currentTimeMillis(), some)));
    }
}
```

- **Dòng 24.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 26.** `byte[] key = ByteBuffer.allocate(Long.BYTES + Integer.BYTES)`: Khóa 12 byte: 8 byte số luôn tăng để giữ thứ tự, 4 byte số lượng thay đổi. `allocate` của `ByteBuffer`: tạo vùng byte mới.
- **Dòng 27.** `putLong` của `ByteBuffer`: ghi một số 8 byte. [`Ids.next`](kieu.md#idsnext): Số tự sinh, luôn tăng.
- **Dòng 30.** `writeValueAsBytes` của `ObjectMapper`: viết đối tượng Java thành JSON dạng byte.

### `OutboxEntry.read`

*Ai gọi: [`OutboxService.first`](#outboxservicefirst).*

```java 34
static OutboxEntry read(byte[] value) {
    return JSON.readValue(value, OutboxEntry.class);
}
```

- **Dòng 35.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `OutboxEntry.count`

Dòng này có bao nhiêu thay đổi.

Đếm mà không mở nội dung JSON. Hàng chờ có 10 triệu thay đổi thì màn hình vẫn hiện số nhanh.

*Ai gọi: [`OutboxService.waiting`](#outboxservicewaiting).*

```java 39
static int count(byte[] key) {
    return ByteBuffer.wrap(key).getInt(Long.BYTES);
}
```

- **Dòng 40.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.

## `OutboxService.java`

*Bean, 139 dòng, `graphdata/outbox/OutboxService.java`.*

Những thay đổi của đồ thị đang chờ gửi cho hệ thống khác (mẫu *Transactional Outbox*). Chúng được cất vào kho trong chính giao dịch đã đổi đỉnh, cạnh: dữ liệu ghi được thì chắc chắn có tin, không ghi được thì không có. Gửi đi được rồi mới xóa.

Mỗi giao dịch là một dòng. Khóa là một số luôn tăng, lấy lúc giao dịch còn giữ lock của mọi thứ nó đổi, nên hai lần đổi cùng một đỉnh luôn nằm đúng thứ tự.

Bài toán: vừa ghi dữ liệu vừa báo Kafka. Ghi xong mà máy tắt trước khi báo thì mất tin. Báo trước mà ghi hỏng thì báo sai. Cách giải, tên là **Transactional Outbox**: cất tin vào chính kho dữ liệu, trong cùng giao dịch, rồi một việc nền đọc ra gửi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphSettings`](../catalog/hop-dong.md#graphsettingsjava), [`GraphCleared`](../catalog/hop-dong.md#graphclearedjava), [`GraphReplaced`](../catalog/hop-dong.md#graphreplacedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Graph.Changes`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`GraphChangeReader`](hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Action`](hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Change`](hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Row`](hop-dong.md#graphchangereaderjava), [`CurrentStore`](ma-hoa.md#currentstorejava), [`GraphStore`](../store/kho.md#graphstorejava), [`KeyRangeScan`](../store/kho.md#keyrangescanjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 31
@Component
public class OutboxService implements GraphChangeReader {
    private static final int DELETE_AT_ONCE = 1000;

    private final GraphSettings settings;
    private final GraphStoreAccess storage;
    private final CurrentStore stores;

    OutboxService(GraphSettings settings, GraphStoreAccess storage, CurrentStore stores) {
        this.settings = settings;
        this.storage = storage;
        this.stores = stores;
    }
```

- **Dòng 31.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 32.** `implements`: [`GraphChangeReader`](hop-dong.md#graphchangereaderjava) (Những thay đổi của đồ thị đang chờ báo cho hệ thống khác).
- **Dòng 35.** `settings`: [`GraphSettings`](../catalog/hop-dong.md#graphsettingsjava). Những lựa chọn đi kèm một đồ thị.
- **Dòng 36.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.
- **Dòng 37.** `stores`: [`CurrentStore`](ma-hoa.md#currentstorejava). Kho mà một đồ thị đang dùng ngay lúc này.

### `OutboxService.change`

*Làm theo lời hứa của [`GraphChangeReader.change`](hop-dong.md#graphchangereaderjava). Ai gọi: [`ChangeFeeds.change`](../ingest/ra-ngoai.md#changefeedschange). Kiểm thử gọi thẳng: `OutboxTest`, `BackupTest`.*

```java 45
@Override
public void change(Graph graph, Changes changes) {
    if (graph.changes() == Changes.OFF) {
        clear(graph);
    }
    settings.sendChanges(graph, changes);
    stores.useLatestSchema(graph);
    if (changes == Changes.OFF) {
        clear(graph);
    }
}
```

- **Dòng 45.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 47.** `if (graph.changes() == Changes.OFF) {`: Bật lại sau một thời gian tắt: bỏ tin cũ còn sót.
- **Dòng 50.** [`GraphSettings.sendChanges`](../catalog/hop-dong.md#graphsettingsjava): Đổi việc ghi lại thay đổi để gửi đi.
- **Dòng 51.** `stores.useLatestSchema(graph);`: Đợi mọi lần ghi đang chạy xong. Sau dòng này không còn ai ghi theo cách cũ.

### `OutboxService.first`

*Làm theo lời hứa của [`GraphChangeReader.first`](hop-dong.md#graphchangereaderjava). Ai gọi: [`ChangeSender.send`](../ingest/ra-ngoai.md#changesendersend). Kiểm thử gọi thẳng: `OutboxTest`, `BackupTest`.*

```java 57
@Override
public List<Row> first(Graph graph, int most) {
    return stores.of(graph).read(reader -> {
        List<Row> rows = new ArrayList<>();
        int count = 0;
        try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
            while (count < most && keyRangeScan.next()) {
                OutboxEntry entry = OutboxEntry.read(keyRangeScan.value());
                rows.add(new Row(keyRangeScan.key(), entry.time(), entry.changes()));
                count += entry.changes().size();
            }
        }
        return rows;
    });
}
```

- **Dòng 59.** [`GraphStore.read`](../store/kho.md#graphstoreread): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm.
- **Dòng 62.** Đếm theo **số thay đổi**, không theo số dòng, vì một dòng có thể chứa tới 1000 thay đổi. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 63.** [`KeyRangeScan.next`](../store/kho.md#keyrangescannext): Sang khóa kế tiếp.

### `OutboxService.sent`

*Làm theo lời hứa của [`GraphChangeReader.sent`](hop-dong.md#graphchangereaderjava). Ai gọi: [`ChangeSender.send`](../ingest/ra-ngoai.md#changesendersend). Kiểm thử gọi thẳng: `OutboxTest`.*

```java 73
@Override
public void sent(Graph graph, List<Row> rows) {
    delete(stores.of(graph), rows.stream().map(Row::key).toList());
}
```

### `OutboxService.waiting`

*Làm theo lời hứa của [`GraphChangeReader.waiting`](hop-dong.md#graphchangereaderjava). Ai gọi: [`ChangeController.get`](../ingest/ra-ngoai.md#changecontrollerget). Kiểm thử gọi thẳng: `OutboxTest`, `PublishTest`, `BackupTest`.*

```java 78
@Override
public long waiting(Graph graph) {
    return stores.of(graph).read(reader -> {
        long count = 0;
        try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
            while (keyRangeScan.next()) {
                count += OutboxEntry.count(keyRangeScan.key());
            }
        }
        return count;
    });
}
```

- **Dòng 84.** [`OutboxEntry.count`](#outboxentrycount): Dòng này có bao nhiêu thay đổi.

### `OutboxService.onGraphCleared`

*Ai gọi: Spring, khi có sự kiện.*

```java 91
@EventListener
void onGraphCleared(GraphCleared event) {
    startOver(event.graph(), Action.CLEARED);
}
```

- **Dòng 91.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphCleared`, ngay trong giao dịch của bên phát.
- **Dòng 93.** [`OutboxService.startOver`](#outboxservicestartover): Kho mới chưa ai ghi vào được, nên tin này chắc chắn đứng trước mọi thay đổi sau đó.

### `OutboxService.onGraphReplaced`

Dữ liệu vừa thay vào mang theo cả những thay đổi chưa gửi ở thời điểm nó được chép ra.

*Ai gọi: Spring, khi có sự kiện.*

```java 97
@EventListener
void onGraphReplaced(GraphReplaced event) {
    clear(event.graph());
    startOver(event.graph(), Action.RESTORED);
}
```

- **Dòng 97.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphReplaced`, ngay trong giao dịch của bên phát.
- **Dòng 100.** `startOver(event.graph(), Action.RESTORED);`: Báo cho bên nhận: những gì bạn biết không còn đúng, hãy đọc lại từ đầu.

### `OutboxService.startOver`

Kho mới chưa ai ghi vào được, nên tin này chắc chắn đứng trước mọi thay đổi sau đó.

*Ai gọi: [`OutboxService.onGraphCleared`](#outboxserviceongraphcleared), [`OutboxService.onGraphReplaced`](#outboxserviceongraphreplaced).*

```java 104
private void startOver(Graph graph, Action action) {
    if (graph.changes() == Changes.OFF) {
        return;
    }
    storage.store(graph).write(tx -> {
        OutboxEntry.keep(tx, List.of(new Change("graph", action, graph.name(), Map.of())));
        return null;
    });
}
```

- **Dòng 108.** [`GraphStore.write`](../store/kho.md#graphstorewrite): Ghi trong một giao dịch: được hết hoặc không được gì.
- **Dòng 109.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `OutboxService.clear`

Xóa theo từng đợt 1000 dòng, mỗi đợt một giao dịch ngắn.

*Ai gọi: [`OutboxService.change`](#outboxservicechange), [`OutboxService.onGraphReplaced`](#outboxserviceongraphreplaced).*

```java 114
private void clear(Graph graph) {
    GraphStore store = storage.store(graph);
    while (true) {
        List<byte[]> keys = store.read(reader -> {
            List<byte[]> some = new ArrayList<>();
            try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
                while (some.size() < DELETE_AT_ONCE && keyRangeScan.next()) {
                    some.add(keyRangeScan.key());
                }
            }
            return some;
        });
        if (keys.isEmpty()) {
            return;
        }
        delete(store, keys);
    }
}
```

- **Dòng 117.** `store.read(reader -> {`: Đọc trước một nắm khóa, đóng ảnh chụp, rồi mới xóa. Không vừa quét vừa xóa.
- **Dòng 120.** Mỗi lượt một số có hạn, để không ôm hết vào bộ nhớ.
- **Dòng 126.** `if (keys.isEmpty()) {`: Lối ra duy nhất của `while (true)`.

### `OutboxService.delete`

*Ai gọi: [`OutboxService.sent`](#outboxservicesent), [`OutboxService.clear`](#outboxserviceclear).*

```java 133
private static void delete(GraphStore store, List<byte[]> keys) {
    store.write(tx -> {
        keys.forEach(key -> tx.delete(Table.CHANGE, key));
        return null;
    });
}
```

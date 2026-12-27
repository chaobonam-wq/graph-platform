# Hợp đồng và sự kiện

Thuộc module [`schema`](../schema.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`schema/package-info.java`](#schemapackage-infojava) | Khai báo package | Khai báo thuộc tính, loại đỉnh, loại cạnh và chỉ mục. |
| [`schema/api/package-info.java`](#schemaapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`SchemaCatalog.java`](#schemacatalogjava) | Interface | Schema của từng đồ thị. |
| [`SchemaCopies.java`](#schemacopiesjava) | Interface | Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục. |
| [`schema/event/package-info.java`](#schemaeventpackage-infojava) | Khai báo package | Những sự kiện miền này báo ra. |
| [`IndexAdded.java`](#indexaddedjava) | Sự kiện (record) | Dữ liệu có sẵn của một loại cần được đưa vào chỉ mục này. |
| [`IndexRemoved.java`](#indexremovedjava) | Sự kiện (record) | Vừa bỏ một chỉ mục. |
| [`LabelRemoved.java`](#labelremovedjava) | Sự kiện (record) | Vừa xóa một loại. |
| [`OlapCleared.java`](#olapclearedjava) | Sự kiện (record) | Mọi giá trị của thuộc tính OLAP này không dùng nữa. |

## `schema/package-info.java`

Khai báo thuộc tính, loại đỉnh, loại cạnh và chỉ mục.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `event`: những chuyện miền này báo cho miền khác biết
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `domain`: luật và dữ liệu riêng của miền, chỉ là Java
- `persistence`: đọc, ghi bảng SQL
- `script`: đọc và viết câu lệnh schema dạng chữ

Đọc mã thì bắt đầu từ đây. Thêm một loại đỉnh:
- `web.VertexLabelController` đọc form
- `application.SchemaService` khóa đồ thị, đọc schema từ `persistence.SchemaStorage` ra một bản nháp
- `domain.SchemaDraft` sửa bản nháp theo luật ở `domain.LabelRules` và `domain.IndexRules`
- lưu phần đã khác, tăng phiên bản, rồi phát sự kiện: có chỉ mục mới thì `graphdata` dựng chỉ mục ở nền

Bài thử đi hết đường đó: `schema/domain/SchemaDraftTest`.

```java 30
@ApplicationModule(
        allowedDependencies = {
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::version",
            "auth::api",
            "auth::model",
            "web::api",
            "shared::paging",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.schema;
```

- **Dòng 30.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `catalog::api`, `catalog::event`, `catalog::model`, `catalog::version`, `auth::api`, `auth::model`, `web::api`, `shared::paging`, `shared::text`, `shared::error`.

## `schema/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.schema.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `SchemaCatalog.java`

*Interface, 29 dòng, `schema/api/SchemaCatalog.java`.*

Schema của từng đồ thị.

Cửa duy nhất để module khác chạm vào schema. Tên có chữ *Catalog* vì phần lớn lời gọi là tra cứu.

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Label`](kieu.md#labeljava), [`Schema`](kieu.md#schemajava).

### Khai báo

```java 8
public interface SchemaCatalog {
    /** Phần schema người hiện tại được biết. Trả gì cho người dùng xem thì phải lấy ở đây. */
    Schema seen(Graph graph);

    /** Toàn bộ schema ở phiên bản của {@code graph}, hoặc mới hơn nếu vừa có người đổi. Không xét quyền. */
    Schema of(Graph graph);

    /** Chạy câu lệnh schema. Một lệnh sai thì không lệnh nào được lưu. */
    void run(Graph graph, String script);

    /** Chạy thử câu lệnh schema mà không lưu gì. Báo lỗi đúng như khi chạy thật. */
    void check(Graph graph, String script);

    /** Báo chỉ mục đã dựng xong, hoặc dựng lỗi. */
    void indexBuilt(long graphId, long indexId, boolean success);

    /** Báo đã dọn xong mọi dòng của một chỉ mục bị bỏ. */
    void indexCleaned(long graphId, long indexId);

    /** Báo đã dọn xong mọi đỉnh hoặc cạnh của một loại bị xóa. */
    void labelCleaned(long graphId, Label label);
}
```

- **Dòng 8.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 10.** `Schema seen(Graph graph);`: Dùng khi kết quả sẽ tới mắt người dùng. Bên trong lấy quyền của người đang gọi rồi cắt bớt. `seen`. Người làm: [`SchemaService.seen`](dich-vu.md#schemaserviceseen). Ai gọi: [`AnswerService.plan`](../ai/tra-loi.md#answerserviceplan), [`AnswerService.byQuery`](../ai/tra-loi.md#answerservicebyquery), [`QueryWriter.prepare`](../ai/viet-cau.md#querywriterprepare), [`QueryWriter.write`](../ai/viet-cau.md#querywriterwrite), [`ExtractionService.propose`](../ai/rut-trich.md#extractionservicepropose), [`ExtractionService.checkSchema`](../ai/rut-trich.md#extractionservicecheckschema) và 8 chỗ khác.
- **Dòng 13.** `Schema of(Graph graph);`: Dùng cho việc nội bộ, ví dụ dựng chỉ mục ở nền. Đưa kết quả của hàm này ra API là lộ tên các loại bị giấu. `of`. Người làm: [`SchemaService.of`](dich-vu.md#schemaserviceof). Ai gọi: [`ProposalWriter.reserve`](../ai/rut-trich.md#proposalwriterreserve), [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`LabelCleanupJob.run`](../graphdata/bao-tri.md#labelcleanupjobrun), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`GraphSessions.reading`](../graphdata/phien.md#graphsessionsreading) và 5 chỗ khác.
- **Dòng 16.** `void run(Graph graph, String script);`: Module [`ingest`](../ingest.md) và [`ai`](../ai.md) dùng hàm này để tạo loại mới: chúng viết ra câu lệnh, không tự ghi bảng. `run`. Người làm: [`SchemaService.run`](dich-vu.md#schemaservicerun). Ai gọi: [`GraphBuilder.build`](../ingest/tu-bang.md#graphbuilderbuild), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload).
- **Dòng 19.** `void check(Graph graph, String script);`: Chạy trên bản nháp rồi vứt đi. Nhờ vậy màn hình xem trước báo lỗi giống hệt lúc làm thật. `check`. Người làm: [`SchemaService.check`](dich-vu.md#schemaservicecheck). Ai gọi: [`SchemaSuggester.problemOf`](../ai/rut-trich.md#schemasuggesterproblemof).
- **Dòng 22.** `indexBuilt`. Người làm: [`SchemaService.indexBuilt`](dich-vu.md#schemaserviceindexbuilt). Ai gọi: [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed).
- **Dòng 25.** `indexCleaned`. Người làm: [`SchemaService.indexCleaned`](dich-vu.md#schemaserviceindexcleaned). Ai gọi: [`IndexCleanupJob.run`](../graphdata/bao-tri.md#indexcleanupjobrun).
- **Dòng 28.** `labelCleaned`. Người làm: [`SchemaService.labelCleaned`](dich-vu.md#schemaservicelabelcleaned). Ai gọi: [`LabelCleanupJob.run`](../graphdata/bao-tri.md#labelcleanupjobrun).

## `SchemaCopies.java`

*Interface, 15 dòng, `schema/api/SchemaCopies.java`.*

Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục.

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 6
public interface SchemaCopies {
    /**
     * Chép schema thành chữ. Phải gọi trong giao dịch đang giữ đồ thị, để đi cùng dữ liệu của đúng lúc này. Báo trùng
     * (409) nếu có chỉ mục hay loại nào đang dựng, đang dọn dở.
     */
    String export(Graph graph);

    /** Thay toàn bộ schema bằng một bản do {@link #export} viết ra. Kho dữ liệu phải được thay trong cùng giao dịch. */
    void restore(Graph graph, String exported);
}
```

- **Dòng 11.** `String export(Graph graph);`: Chép ra kèm cả số hiệu, vì đỉnh và cạnh trong bản sao lưu ghi theo số hiệu. Khác với kịch bản: kịch bản chỉ có tên. `export`. Người làm: [`SchemaCopyService.export`](dich-vu.md#schemacopyserviceexport). Ai gọi: [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture).
- **Dòng 14.** `restore`. Người làm: [`SchemaCopyService.restore`](dich-vu.md#schemacopyservicerestore). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace).

## `schema/event/package-info.java`

Những sự kiện miền này báo ra.

```java 2
@NamedInterface("event")
package vn.graphplatform.schema.event;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `event`. Module khác khai `tên-module::event` thì mới được dùng.

## `IndexAdded.java`

*Sự kiện (record), 12 dòng, `schema/event/IndexAdded.java`.*

Dữ liệu có sẵn của một loại cần được đưa vào chỉ mục này.

- `again`: chỉ mục đã có từ trước và đang được dựng lại, không phải vừa thêm

Phát ra ở: [`SchemaDraft.addIndex`](luat.md#schemadraftaddindex-2), [`SchemaDraft.rebuildIndexes`](luat.md#schemadraftrebuildindexes). Nghe ở: [`SchemaChangeListener.onIndexAdded`](../graphdata/bao-tri.md#schemachangelisteneronindexadded).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava).

### Khai báo

```java 12
public record IndexAdded(Graph graph, Label label, Index index, boolean again) {}
```

- **Dòng 12.** `boolean again`: Dựng lại thì phải dọn các dòng cũ trước. Vừa thêm thì chưa có dòng nào nên bỏ qua bước đó. `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

## `IndexRemoved.java`

*Sự kiện (record), 8 dòng, `schema/event/IndexRemoved.java`.*

Vừa bỏ một chỉ mục. Các dòng của nó cần được dọn.

Phát ra ở: [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`SchemaDraft.removeIndex`](luat.md#schemadraftremoveindex-2). Nghe ở: [`SchemaChangeListener.onIndexRemoved`](../graphdata/bao-tri.md#schemachangelisteneronindexremoved).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava).

### Khai báo

```java 8
public record IndexRemoved(Graph graph, Label label, Index index) {}
```

## `LabelRemoved.java`

*Sự kiện (record), 7 dòng, `schema/event/LabelRemoved.java`.*

Vừa xóa một loại. Mọi đỉnh hoặc cạnh của nó cần được dọn.

Phát ra ở: [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`SchemaDraft.startRemoving`](luat.md#schemadraftstartremoving). Nghe ở: [`SchemaChangeListener.onLabelRemoved`](../graphdata/bao-tri.md#schemachangelisteneronlabelremoved).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Label`](kieu.md#labeljava).

### Khai báo

```java 7
public record LabelRemoved(Graph graph, Label label) {}
```

## `OlapCleared.java`

*Sự kiện (record), 7 dòng, `schema/event/OlapCleared.java`.*

Mọi giá trị của thuộc tính OLAP này không dùng nữa. Khai báo có thể vẫn còn, hoặc vừa bị xóa.

OLAP ở đây nghĩa là: giá trị do một phép tính ghi vào (ví dụ điểm PageRank), không phải do người nhập. Chúng nằm ở một vùng riêng trong kho nên có cách xóa riêng.

Phát ra ở: [`SchemaDraft.clearPropertyKey`](luat.md#schemadraftclearpropertykey), [`SchemaDraft.removePropertyKey`](luat.md#schemadraftremovepropertykey). Nghe ở: [`SchemaChangeListener.onOlapCleared`](../graphdata/bao-tri.md#schemachangelisteneronolapcleared).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`PropertyKey`](kieu.md#propertykeyjava).

### Khai báo

```java 7
public record OlapCleared(Graph graph, PropertyKey key) {}
```

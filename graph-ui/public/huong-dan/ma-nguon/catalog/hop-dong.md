# Hợp đồng, kiểu dữ liệu và sự kiện

Thuộc module [`catalog`](../catalog.md).

Trang này có 20 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`catalog/package-info.java`](#catalogpackage-infojava) | Khai báo package | Danh mục không gian và đồ thị. |
| [`catalog/api/package-info.java`](#catalogapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`catalog/model/package-info.java`](#catalogmodelpackage-infojava) | Khai báo package | Kiểu dữ liệu mà miền khác cũng được dùng. |
| [`catalog/event/package-info.java`](#catalogeventpackage-infojava) | Khai báo package | Những sự kiện miền này báo ra. |
| [`catalog/storage/package-info.java`](#catalogstoragepackage-infojava) | Khai báo package | Đường vào kho dữ liệu vật lý. |
| [`catalog/version/package-info.java`](#catalogversionpackage-infojava) | Khai báo package | Khóa và phiên bản của đồ thị. |
| [`Graph.java`](#graphjava) | Dòng của bảng SQL | Mười một trường, chia làm ba nhóm cho dễ nhớ: |
| [`GraphCatalog.java`](#graphcatalogjava) | Interface | Tra cứu đồ thị. |
| [`GraphLifecycle.java`](#graphlifecyclejava) | Interface | Vòng đời của đồ thị, từ lúc tạo tới lúc xóa. |
| [`GraphSettings.java`](#graphsettingsjava) | Interface | Những lựa chọn đi kèm một đồ thị. |
| [`GraphVariables.java`](#graphvariablesjava) | Interface | Các biến của đồ thị: tên và giá trị do người dùng đặt. |
| [`GraphDetail.java`](#graphdetailjava) | Interface | Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách. |
| [`GraphStoreAccess.java`](#graphstoreaccessjava) | Interface | Từ đồ thị tới kho chứa đỉnh và cạnh của nó. |
| [`GraphVersion.java`](#graphversionjava) | Interface | Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị. |
| [`GraphCreated.java`](#graphcreatedjava) | Sự kiện (record) | Đồ thị vừa được tạo. |
| [`GraphCloned.java`](#graphclonedjava) | Sự kiện (record) | Đồ thị `copy` vừa được chép ra từ `source`. |
| [`GraphCleared.java`](#graphclearedjava) | Sự kiện (record) | Đồ thị vừa bị xóa trắng. |
| [`GraphReplaced.java`](#graphreplacedjava) | Sự kiện (record) | Toàn bộ đỉnh và cạnh của đồ thị vừa được thay bằng dữ liệu khác, ví dụ từ một bản sao lưu. |
| [`GraphDeleted.java`](#graphdeletedjava) | Sự kiện (record) | Đồ thị vừa bị xóa. |
| [`SpaceDeleted.java`](#spacedeletedjava) | Sự kiện (record) | Không gian vừa bị xóa. |

## `catalog/package-info.java`

Danh mục không gian và đồ thị. Có một đồ thị nghĩa là có một dòng ở đây và một kho dữ liệu trong `store`.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `event`: những chuyện miền này báo cho miền khác biết
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `domain`: luật và dữ liệu riêng của miền, chỉ là Java
- `persistence`: đọc, ghi bảng SQL
- `storage`: mở kho RocksDB của một đồ thị; chỉ vài miền được dùng, xem `package-info` của nó
- `version`: khóa dòng của đồ thị và tăng số phiên bản, để hai người không cùng lúc đổi một thứ; cũng chỉ vài miền được dùng

Đọc mã thì bắt đầu từ đây. Tạo một đồ thị:
- `web.GraphController` nhận tên
- `application.GraphService` giữ dòng của không gian, kiểm tra giới hạn, ghi dòng mới vào SQL rồi tạo kho
- `event.GraphCreated` báo cho miền khác, trong cùng giao dịch
- xóa đồ thị thì `application.StoreCleaner` xóa file của kho sau, khi giao dịch đã chắc chắn xong

Bài thử đi hết đường đó: `catalog/application/GraphServiceTest`.

```java 31
@ApplicationModule(
        allowedDependencies = {
            "auth::api",
            "auth::model",
            "cluster::event",
            "store::engine",
            "store::error",
            "web::api",
            "shared::paging",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.catalog;
```

- **Dòng 31.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `auth::api`, `auth::model`, `cluster::event`, `store::engine`, `store::error`, `web::api`, `shared::paging`, `shared::text`, `shared::error`.

## `catalog/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.catalog.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `catalog/model/package-info.java`

Kiểu dữ liệu mà miền khác cũng được dùng.

```java 2
@NamedInterface("model")
package vn.graphplatform.catalog.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `catalog/event/package-info.java`

Những sự kiện miền này báo ra.

```java 2
@NamedInterface("event")
package vn.graphplatform.catalog.event;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `event`. Module khác khai `tên-module::event` thì mới được dùng.

## `catalog/storage/package-info.java`

Đường vào kho dữ liệu vật lý. Tách khỏi `api` để chỉ miền nào khai báo `catalog::storage` mới lấy được kho: `graphdata` đọc ghi, `operations` sao lưu và khôi phục.

```java 5
@NamedInterface("storage")
package vn.graphplatform.catalog.storage;
```

- **Dòng 5.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `storage`. Module khác khai `tên-module::storage` thì mới được dùng.

## `catalog/version/package-info.java`

Khóa và phiên bản của đồ thị. Chỉ miền nào có dữ liệu phải đổi cùng phiên bản mới khai báo `catalog::version`: `schema` và `operations`.

```java 5
@NamedInterface("version")
package vn.graphplatform.catalog.version;
```

- **Dòng 5.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `version`. Module khác khai `tên-module::version` thì mới được dùng.

## `Graph.java`

*Dòng của bảng SQL, 53 dòng, `catalog/model/Graph.java`.*

Mười một trường, chia làm ba nhóm cho dễ nhớ:

- **Nó là ai**: `id`, `space`, `name`, `nickname`, `creator`, `createdAt`.
- **Dữ liệu ở đâu và mới tới đâu**: `store`, `version`.
- **Lựa chọn**: `isDefault`, `readOlap`, `changes`.

Record không sửa được, nên muốn đổi một trường thì tạo bản mới giống hệt, trừ trường đó. Năm hàm `with…` bên dưới đều làm vậy. Lợi ích: một `Graph` đang nằm trong tay luồng khác không bao giờ tự nhiên đổi giá trị.

- `store`: tên thư mục RocksDB đang chứa đỉnh và cạnh
- `version`: tăng mỗi lần đổi schema hoặc đổi kho, để biết bản đang nhớ còn đúng không
- `readOlap`: có hiện kết quả thuật toán trên đỉnh không
- `changes`: có gửi mỗi lần đổi đỉnh, cạnh cho hệ thống khác không

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 13
@Table
public record Graph(
        @Id Long id,
        String space,
        String name,
        String nickname,
        String store,
        long version,
        boolean isDefault,
        boolean readOlap,
        Changes changes,
        String creator,
        LocalDateTime createdAt) {
```

- **Dòng 13.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `graph`.
- **Dòng 14.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 15.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `Graph.Changes`

IDS: chỉ báo đỉnh, cạnh nào đổi. FULL: kèm thuộc tính.

```java 27
public enum Changes {
    OFF,
    IDS,
    FULL
}
```

- **Dòng 27.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Graph.withNickname`

Mẫu chung của cả năm hàm: gọi hàm tạo với mọi trường cũ, thay đúng một trường.

*Ai gọi: [`GraphService.rename`](dich-vu.md#graphservicerename).*

```java 33
public Graph withNickname(String nickname) {
    return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
}
```

### `Graph.withStore`

*Ai gọi: [`GraphService.clear`](dich-vu.md#graphserviceclear), [`GraphService.replace`](dich-vu.md#graphservicereplace).*

```java 37
public Graph withStore(String store) {
    return new Graph(
            id, space, name, nickname, store, version + 1, isDefault, readOlap, changes, creator, createdAt);
}
```

- **Dòng 39.** `version + 1`: Đây là hàm `with…` duy nhất tăng phiên bản. Đổi kho nghĩa là mọi thứ người khác đang nhớ về đồ thị này đều cũ, nên số phiên bản phải khác đi để họ nhận ra.

### `Graph.withReadOlap`

*Ai gọi: [`GraphService.showResults`](dich-vu.md#graphserviceshowresults).*

```java 42
public Graph withReadOlap(boolean readOlap) {
    return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
}
```

### `Graph.withChanges`

*Ai gọi: [`GraphService.sendChanges`](dich-vu.md#graphservicesendchanges).*

```java 46
public Graph withChanges(Changes changes) {
    return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
}
```

### `Graph.withDefault`

*Ai gọi: [`GraphService.makeDefault`](dich-vu.md#graphservicemakedefault).*

```java 50
public Graph withDefault(boolean isDefault) {
    return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
}
```

## `GraphCatalog.java`

*Interface, 31 dòng, `catalog/api/GraphCatalog.java`.*

Tra cứu đồ thị. Hầu hết các miền chỉ cần chừng này. Muốn đổi đồ thị thì dùng `GraphLifecycle` và `GraphSettings`.

Interface được dùng nhiều nhất của module. Hầu như việc nào trong hệ thống cũng bắt đầu bằng một câu: "đưa tôi đồ thị `giao_dich` của không gian `ngan_hang`".

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 12
public interface GraphCatalog {
    Graph get(String space, String name);

    /** Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa. */
    Optional<Graph> find(long id);

    /** Những đồ thị trong không gian mà người hiện tại được xem, dù chỉ một phần. */
    List<Graph> list(String space);

    List<Graph> all();

    /** Số đồ thị trong không gian, kể cả những đồ thị người hiện tại không được xem. */
    int count(String space);

    /** Tên kỹ thuật của từng không gian → tên hiển thị. */
    Map<String, String> spaceNames();

    /** Báo lỗi nếu không có không gian này. */
    void checkSpace(String space);
}
```

- **Dòng 12.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 13.** `Graph get(String space, String name);`: Tìm theo tên người dùng gõ. Không có thì ném lỗi 404, nên bên gọi không phải kiểm null. `get`. Người làm: [`GraphService.get`](dich-vu.md#graphserviceget). Ai gọi: [`AnswerController.question`](../ai/tra-loi.md#answercontrollerquestion), [`AskController.write`](../ai/viet-cau.md#askcontrollerwrite), [`AskController.stream`](../ai/viet-cau.md#askcontrollerstream), [`DocumentController.page`](../ai/tai-lieu.md#documentcontrollerpage), [`DocumentController.add`](../ai/tai-lieu.md#documentcontrolleradd), [`DocumentController.delete`](../ai/tai-lieu.md#documentcontrollerdelete) và 98 chỗ khác.
- **Dòng 16.** `Optional<Graph> find(long id);`: Tìm theo số hiệu, và **lấy bản mới nhất**. Dùng khi đã cầm một `Graph` từ lúc nãy mà muốn biết giờ nó còn không, có đổi kho không. Trả về `Optional` vì "đã bị xóa" là chuyện bình thường ở đây, không phải lỗi. `find`. Người làm: [`GraphService.find`](dich-vu.md#graphservicefind). Ai gọi: [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`SchemaJob.run`](../graphdata/bao-tri.md#schemajobrun-2), [`CurrentStore.graph`](../graphdata/ma-hoa.md#currentstoregraph), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun), [`ImportScheduler.run`](../ingest/viec-nhap.md#importschedulerrun-2) và 6 chỗ khác.
- **Dòng 19.** `list`. Người làm: [`GraphService.list`](dich-vu.md#graphservicelist). Ai gọi: [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore), [`BackupController.page`](../operations/sao-luu.md#backupcontrollerpage).
- **Dòng 21.** `List<Graph> all();`: Mọi đồ thị, không xét quyền. Chỉ dùng cho việc nội bộ chạy ngầm, đừng trả thẳng ra giao diện. `all`. Người làm: [`GraphService.all`](dich-vu.md#graphserviceall). Ai gọi: [`GraphTools.listGraphs`](../ai/mcp.md#graphtoolslistgraphs), [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`DisplayNames.known`](../operations/dung-chung.md#displaynamesknown), [`DisplayNames.graphs`](../operations/dung-chung.md#displaynamesgraphs), [`GraphActivityService.graphs`](../operations/theo-doi.md#graphactivityservicegraphs) và 2 chỗ khác.
- **Dòng 24.** `count`. Người làm: [`GraphService.count`](dich-vu.md#graphservicecount). Ai gọi: [`SpaceService.delete`](dich-vu.md#spaceservicedelete).
- **Dòng 27.** `spaceNames`. Người làm: [`GraphService.spaceNames`](dich-vu.md#graphservicespacenames). Ai gọi: [`DisplayNames.known`](../operations/dung-chung.md#displaynamesknown), [`DisplayNames.spaces`](../operations/dung-chung.md#displaynamesspaces).
- **Dòng 30.** `void checkSpace(String space);`: Chỉ để hỏi "có không gian này không". Không trả về gì: im lặng là có, ném lỗi là không. `checkSpace`. Người làm: [`GraphService.checkSpace`](dich-vu.md#graphservicecheckspace). Ai gọi: [`BackupService.upload`](../operations/sao-luu.md#backupserviceupload), [`SchemaTemplateService.create`](../schema/dich-vu.md#schematemplateservicecreate).

## `GraphLifecycle.java`

*Interface, 18 dòng, `catalog/api/GraphLifecycle.java`.*

Vòng đời của đồ thị, từ lúc tạo tới lúc xóa.

Tách khỏi [`GraphCatalog`](#graphcatalogjava) vì phần lớn module chỉ tra cứu. Ai xin interface này là nói rõ: tôi có tạo hoặc xóa đồ thị.

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public interface GraphLifecycle {
    Graph create(String space, String name, String nickname, String template);

    /** Chép schema, và cả đỉnh, cạnh nếu {@code data} là true. Bản gốc vẫn đọc ghi bình thường trong lúc chép. */
    Graph copy(Graph source, String space, String name, String nickname, boolean data);

    Graph rename(Graph graph, String nickname);

    /** Xóa hết dữ liệu và schema, đồ thị thì còn. */
    void clear(Graph graph);

    void delete(Graph graph);
}
```

- **Dòng 7.** `Graph create(`: `name` là tên kỹ thuật dùng trong địa chỉ web, `nickname` là tên tiếng Việt để hiện, `template` là tên mẫu cấu trúc để dựng sẵn schema (null là để trống). `create`. Người làm: [`GraphService.create`](dich-vu.md#graphservicecreate). Ai gọi: [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore).
- **Dòng 10.** `copy`. Người làm: [`GraphService.copy`](dich-vu.md#graphservicecopy).
- **Dòng 12.** `Graph rename(`: Chỉ đổi tên hiển thị. Tên kỹ thuật không đổi được, vì địa chỉ web và câu truy vấn của người khác đang trỏ vào nó. `rename`. Người làm: [`GraphService.rename`](dich-vu.md#graphservicerename).
- **Dòng 15.** `clear`. Người làm: [`GraphService.clear`](dich-vu.md#graphserviceclear).
- **Dòng 17.** `void delete(Graph graph);`: Khác `clear`: `clear` để lại một đồ thị trống, còn hàm này xóa hẳn khỏi danh mục. `delete`. Người làm: [`GraphService.delete`](dich-vu.md#graphservicedelete).

## `GraphSettings.java`

*Interface, 19 dòng, `catalog/api/GraphSettings.java`.*

Những lựa chọn đi kèm một đồ thị. Đổi chúng không đụng tới dữ liệu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Graph`](#graphjava), [`Graph.Changes`](#graphjava).

### Khai báo

```java 8
public interface GraphSettings {
    /** Hiện hoặc ẩn kết quả thuật toán trên đỉnh. */
    Graph showResults(Graph graph, boolean show);

    /** Đổi việc ghi lại thay đổi để gửi đi. Ghi lại thế nào là việc của miền {@code graphdata}. */
    Graph sendChanges(Graph graph, Changes changes);

    /** Những đồ thị đang gửi thay đổi ra ngoài. */
    List<Graph> sending();

    void makeDefault(Graph graph);
}
```

- **Dòng 10.** `showResults`. Người làm: [`GraphService.showResults`](dich-vu.md#graphserviceshowresults).
- **Dòng 13.** `sendChanges`. Người làm: [`GraphService.sendChanges`](dich-vu.md#graphservicesendchanges). Ai gọi: [`OutboxService.change`](../graphdata/bao-tri.md#outboxservicechange).
- **Dòng 16.** `sending`. Người làm: [`GraphService.sending`](dich-vu.md#graphservicesending). Ai gọi: [`ChangeSender.sendAll`](../ingest/ra-ngoai.md#changesendersendall).
- **Dòng 18.** `makeDefault`. Người làm: [`GraphService.makeDefault`](dich-vu.md#graphservicemakedefault).

## `GraphVariables.java`

*Interface, 19 dòng, `catalog/api/GraphVariables.java`.*

Các biến của đồ thị: tên và giá trị do người dùng đặt.

Số nhiều, có chữ `s`. Đây là **hợp đồng**. Còn [`GraphVariable`](luat-va-bang.md#graphvariablejava) số ít là **một dòng trong bảng**. Hai tên giống nhau nên rất dễ mở nhầm.

Người dùng interface này nhiều nhất là phần sao lưu của [`operations`](../operations.md): lấy hết biến bằng `all`, và khi khôi phục thì đặt lại hết bằng `replace`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 7
public interface GraphVariables {
    Map<String, Object> all(Graph graph);

    Object get(Graph graph, String name);

    /** Đặt giá trị, có rồi thì thay. */
    void put(Graph graph, String name, Object value);

    void delete(Graph graph, String name);

    /** Bỏ hết biến đang có, thay bằng những biến này. */
    void replace(Graph graph, Map<String, Object> values);
}
```

- **Dòng 8.** `all`. Người làm: [`GraphVariableService.all`](dich-vu.md#graphvariableserviceall). Ai gọi: [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture).
- **Dòng 10.** `get`. Người làm: [`GraphVariableService.get`](dich-vu.md#graphvariableserviceget).
- **Dòng 13.** `put`. Người làm: [`GraphVariableService.put`](dich-vu.md#graphvariableserviceput).
- **Dòng 15.** `delete`. Người làm: [`GraphVariableService.delete`](dich-vu.md#graphvariableservicedelete).
- **Dòng 18.** `replace`. Người làm: [`GraphVariableService.replace`](dich-vu.md#graphvariableservicereplace). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace).

## `GraphDetail.java`

*Interface, 9 dòng, `catalog/api/GraphDetail.java`.*

Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách.

Đây là mẹo để **module dưới lấy được thông tin của module trên mà không cần biết tới nó**.

Màn hình Đồ thị cần hiện số đỉnh, số cạnh. Số đó do [`graphdata`](../graphdata.md) biết. Nhưng `catalog` nằm dưới [`graphdata`](../graphdata.md), theo luật thì không được gọi lên. Cách giải: `catalog` viết ra lời mời "ai có gì để thêm thì thêm vào đây", còn `graphdata` viết lớp thực hiện. Lúc khởi động, Spring gom mọi lớp như vậy vào một danh sách rồi đưa cho [`GraphController`](dich-vu.md#graphcontrollerjava).

Tên của cách làm: *Dependency Inversion*, và mẫu *Plugin*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 7
public interface GraphDetail {
    void describe(Graph graph, Map<String, Object> detail);
}
```

- **Dòng 8.** `void describe(`: `detail` là bảng sẽ đổi thành JSON. Lớp thực hiện chỉ việc `put` thêm mục của mình vào. `describe`. Người làm: [`GraphStatistics.describe`](../graphdata/dich-vu.md#graphstatisticsdescribe), [`SchemaScriptController.describe`](../schema/dich-vu.md#schemascriptcontrollerdescribe). Ai gọi: [`GraphController.view`](dich-vu.md#graphcontrollerview-2).

## `GraphStoreAccess.java`

*Interface, 17 dòng, `catalog/storage/GraphStoreAccess.java`.*

Từ đồ thị tới kho chứa đỉnh và cạnh của nó.

Interface này nguy hiểm nên có cửa riêng. Ai cầm được `GraphStore` là ghi thẳng được vào RocksDB, bỏ qua mọi phép kiểm về schema, chỉ mục và quyền. Vì vậy nó không nằm trong `api`, mà ở nhóm `catalog::storage`, và chỉ [`graphdata`](../graphdata.md) cùng [`operations`](../operations.md) khai tên nhóm này.

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).

**Dùng của dự án:** [`Graph`](#graphjava), [`GraphStore`](../store/kho.md#graphstorejava), [`GraphStores`](../store/kho.md#graphstoresjava).

### Khai báo

```java 9
public interface GraphStoreAccess {
    GraphStore store(Graph graph);

    /**
     * Thay toàn bộ đỉnh và cạnh bằng dữ liệu đã chuẩn bị sẵn trong một thư mục tạm của {@link GraphStores#temporary}.
     * Người đang đọc kho cũ được đọc nốt. Bên gọi phải thay schema trong cùng giao dịch.
     */
    Graph replace(Graph graph, Path prepared);
}
```

- **Dòng 10.** `GraphStore store(Graph graph);`: Mở kho nếu chưa mở. Gọi nhiều lần vẫn ra cùng một đối tượng. `store`. Người làm: [`GraphService.store`](dich-vu.md#graphservicestore). Ai gọi: [`OutboxService.startOver`](../graphdata/bao-tri.md#outboxservicestartover), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`GraphSessions.reading`](../graphdata/phien.md#graphsessionsreading), [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting), [`CurrentStore.of`](../graphdata/ma-hoa.md#currentstoreof), [`CurrentStore.useLatestSchema`](../graphdata/ma-hoa.md#currentstoreuselatestschema) và 3 chỗ khác.
- **Dòng 16.** `Graph replace(Graph graph, Path prepared);`: Dùng khi khôi phục bản sao lưu: dữ liệu được dựng xong xuôi trong thư mục tạm rồi mới đổi chỗ một phát, nên không ai thấy đồ thị dở dang. `replace`. Người làm: [`GraphService.replace`](dich-vu.md#graphservicereplace). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace).

## `GraphVersion.java`

*Interface, 9 dòng, `catalog/version/GraphVersion.java`.*

Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị.

Một con số làm hai việc cùng lúc:

1. **Khóa**: câu `update` giữ dòng của đồ thị tới hết giao dịch, người khác muốn đổi phải chờ.
2. **Dấu hiệu "đã khác"**: ai đang nhớ schema của phiên bản 5 mà thấy đồ thị đã sang 6 thì biết phải đọc lại.

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public interface GraphVersion {
    /** Tăng phiên bản và giữ đồ thị cho riêng giao dịch này. Phải gọi trước khi đổi schema. */
    Graph nextVersion(long id);
}
```

- **Dòng 8.** `nextVersion`. Người làm: [`GraphService.nextVersion`](dich-vu.md#graphservicenextversion). Ai gọi: [`GraphVariableService.put`](dich-vu.md#graphvariableserviceput), [`BackupPlans.save`](../operations/sao-luu.md#backupplanssave), [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture), [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace), [`SchemaService.change`](../schema/dich-vu.md#schemaservicechange).

## `GraphCreated.java`

*Sự kiện (record), 6 dòng, `catalog/event/GraphCreated.java`.*

Đồ thị vừa được tạo. `template` là tên mẫu cấu trúc cần áp dụng, null nếu không chọn mẫu.

Vì sao tin báo lại mang theo `template`? Vì `catalog` không hiểu schema. Người dùng chọn mẫu ở màn hình tạo đồ thị, `catalog` chỉ chuyển tên mẫu đi, còn [`schema`](../schema.md) nghe tin này rồi tự dựng.

Phát ra ở: [`GraphService.create`](dich-vu.md#graphservicecreate). Nghe ở: [`SchemaLifecycle.onGraphCreated`](../schema/dich-vu.md#schemalifecycleongraphcreated).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public record GraphCreated(Graph graph, String template) {}
```

## `GraphCloned.java`

*Sự kiện (record), 6 dòng, `catalog/event/GraphCloned.java`.*

Đồ thị `copy` vừa được chép ra từ `source`.

Phát ra ở: [`GraphService.copy`](dich-vu.md#graphservicecopy). Nghe ở: [`GraphVariableService.onGraphCloned`](dich-vu.md#graphvariableserviceongraphcloned), [`SchemaCopyService.onGraphCloned`](../schema/dich-vu.md#schemacopyserviceongraphcloned).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public record GraphCloned(Graph source, Graph copy) {}
```

## `GraphCleared.java`

*Sự kiện (record), 6 dòng, `catalog/event/GraphCleared.java`.*

Đồ thị vừa bị xóa trắng.

Lúc nhận tin này, đồ thị đã trỏ sang một kho mới và trống. Người nghe chỉ cần dọn phần của mình.

Phát ra ở: [`GraphService.clear`](dich-vu.md#graphserviceclear). Nghe ở: [`OutboxService.onGraphCleared`](../graphdata/bao-tri.md#outboxserviceongraphcleared), [`SchemaLifecycle.onGraphCleared`](../schema/dich-vu.md#schemalifecycleongraphcleared).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public record GraphCleared(Graph graph) {}
```

## `GraphReplaced.java`

*Sự kiện (record), 6 dòng, `catalog/event/GraphReplaced.java`.*

Toàn bộ đỉnh và cạnh của đồ thị vừa được thay bằng dữ liệu khác, ví dụ từ một bản sao lưu.

Phát ra ở: [`GraphService.replace`](dich-vu.md#graphservicereplace). Nghe ở: [`OutboxService.onGraphReplaced`](../graphdata/bao-tri.md#outboxserviceongraphreplaced).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public record GraphReplaced(Graph graph) {}
```

## `GraphDeleted.java`

*Sự kiện (record), 6 dòng, `catalog/event/GraphDeleted.java`.*

Đồ thị vừa bị xóa.

Tin này mang cả đối tượng `Graph`, không chỉ số hiệu, vì lúc người nghe chạy thì dòng trong SQL đã mất, muốn hỏi thêm tên hay không gian cũng không còn chỗ hỏi.

Phát ra ở: [`GraphService.delete`](dich-vu.md#graphservicedelete). Nghe ở: [`DocumentService.onGraphDeleted`](../ai/tai-lieu.md#documentserviceongraphdeleted), [`DocumentService.afterGraphDeleted`](../ai/tai-lieu.md#documentserviceaftergraphdeleted), [`ProposalService.onGraphDeleted`](../ai/rut-trich.md#proposalserviceongraphdeleted), [`GraphVariableService.onGraphDeleted`](dich-vu.md#graphvariableserviceongraphdeleted), [`ImportService.onGraphDeleted`](../ingest/viec-nhap.md#importserviceongraphdeleted), [`ChangeSender.onGraphDeleted`](../ingest/ra-ngoai.md#changesenderongraphdeleted), [`BackupPlans.onGraphDeleted`](../operations/sao-luu.md#backupplansongraphdeleted), [`QueryService.onGraphDeleted`](../query/hop-dong.md#queryserviceongraphdeleted), [`SchemaLifecycle.onGraphDeleted`](../schema/dich-vu.md#schemalifecycleongraphdeleted), [`TaskService.onGraphDeleted`](../task/tac-vu.md#taskserviceongraphdeleted).

**Dùng của dự án:** [`Graph`](#graphjava).

### Khai báo

```java 6
public record GraphDeleted(Graph graph) {}
```

## `SpaceDeleted.java`

*Sự kiện (record), 4 dòng, `catalog/event/SpaceDeleted.java`.*

Không gian vừa bị xóa. Lúc này nó không còn đồ thị nào.

Phát ra ở: [`SpaceService.delete`](dich-vu.md#spaceservicedelete). Nghe ở: [`DatasourceService.onSpaceDeleted`](../ingest/nguon-khai-bao.md#datasourceserviceonspacedeleted), [`BackupService.onSpaceDeleted`](../operations/sao-luu.md#backupserviceonspacedeleted), [`SchemaLifecycle.onSpaceDeleted`](../schema/dich-vu.md#schemalifecycleonspacedeleted).

### Khai báo

```java 4
public record SpaceDeleted(String space) {}
```

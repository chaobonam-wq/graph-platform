# Dựng đồ thị từ bảng

Thuộc module [`ingest`](../ingest.md).

Trang này có 14 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`DatabaseImportController.java`](#databaseimportcontrollerjava) | Controller | Dựng đồ thị từ một cơ sở dữ liệu quan hệ. |
| [`FileImportController.java`](#fileimportcontrollerjava) | Controller | Dựng đồ thị từ một bộ file đã tải lên. |
| [`StartedImports.java`](#startedimportsjava) | Record | Những việc nhập vừa được lập và cho chạy, để giao diện theo dõi từng việc. |
| [`DatabaseImportService.java`](#databaseimportservicejava) | Service | Dựng đồ thị từ một cơ sở dữ liệu quan hệ: đọc cấu trúc các bảng rồi đề xuất, `GraphBuilder` lo phần dựng. |
| [`FileImportService.java`](#fileimportservicejava) | Service | Dựng đồ thị từ một bộ file nói về cùng một chủ đề, như thể mỗi file là một bảng của một cơ sở dữ liệu. |
| [`GraphBuilder.java`](#graphbuilderjava) | Bean | Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập. |
| [`ColumnProfile.java`](#columnprofilejava) | Lớp | Những gì biết được về một cột của file sau khi xem các giá trị của nó. |
| [`DatabasePlan.java`](#databaseplanjava) | Record | Mỗi bảng của cơ sở dữ liệu, hoặc mỗi file của một bộ file, trở thành gì trong đồ thị. |
| [`FileProfile.java`](#fileprofilejava) | Lớp | Những gì biết được về một file sau khi đọc thử phần đầu của nó (Data Profiling). |
| [`FileTables.java`](#filetablesjava) | Lớp | Xem một bộ file nói về cùng một chủ đề như các bảng của một cơ sở dữ liệu. |
| [`GraphNaming.java`](#graphnamingjava) | Lớp | Đổi tên bảng, tên cột thành tên dùng trong đồ thị. |
| [`GraphPlanner.java`](#graphplannerjava) | Lớp | Đề xuất mỗi bảng nên thành gì. |
| [`PastImports.java`](#pastimportsjava) | Lớp | Những gì người dùng đã quyết định ở lần nhập trước: bảng nào thành gì, cột nào nối đi đâu, gọi là gì, theo chiều nào. |
| [`PlanWriter.java`](#planwriterjava) | Lớp | Đổi phương án đã duyệt thành câu lệnh khai báo cấu trúc và một ánh xạ nhập cho từng bảng. |

## `DatabaseImportController.java`

*Controller, 56 dòng, `ingest/relational/web/DatabaseImportController.java`.*

Dựng đồ thị từ một cơ sở dữ liệu quan hệ. Chỉ quản trị không gian mới nối ra máy chủ khác được, `DatasourceService` kiểm việc đó.

Hai bước tách riêng: `/plan` chỉ đề xuất, không đụng vào đồ thị. Người dùng xem, sửa, rồi gửi lại để làm thật.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ImportRunService`](viec-nhap.md#importrunservicejava), [`ImportJob`](viec-nhap.md#importjobjava), [`DatabaseImportService`](#databaseimportservicejava), [`DatabaseImportService.Form`](#databaseimportservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 25
@RestController
@RequestMapping(ApiPaths.GRAPH + "/imports/database")
class DatabaseImportController {
    private final DatabaseImportService builder;
    private final ImportRunService runs;
    private final GraphCatalog graphs;

    DatabaseImportController(DatabaseImportService builder, ImportRunService runs, GraphCatalog graphs) {
        this.builder = builder;
        this.runs = runs;
        this.graphs = graphs;
    }
```

- **Dòng 25.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 26.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/imports/database"`.
- **Dòng 28.** `builder`: [`DatabaseImportService`](#databaseimportservicejava). Dựng đồ thị từ một cơ sở dữ liệu quan hệ: đọc cấu trúc các bảng rồi đề xuất, `GraphBuilder` lo phần dựng. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 29.** `runs`: [`ImportRunService`](viec-nhap.md#importrunservicejava). Cho việc nhập chạy và dừng, xem lại các lần chạy.
- **Dòng 30.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 32.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 33.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `DatabaseImportController.propose`

Đề xuất, chưa đụng gì tới đồ thị.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/database/plan`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Audit("")
@Allow.GraphKeeper
@PostMapping("/plan")
Object propose(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    return builder.propose(graphs.get(space, graph), form);
}
```

- **Dòng 39.** [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 40.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 41.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/plan`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 42.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `DatabaseImportController.build`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/database`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 46
@Audit("Dựng đồ thị từ cơ sở dữ liệu")
@Allow.GraphKeeper
@PostMapping
Object build(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    Graph found = graphs.get(space, graph);
    about(form.name());
    List<ImportJob> jobs = builder.build(found, form);
    runs.startAll(found, jobs);
    return StartedImports.of(jobs);
}
```

- **Dòng 46.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dựng đồ thị từ cơ sở dữ liệu".
- **Dòng 47.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 48.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 52.** [`DatabaseImportService.build`](#databaseimportservicebuild): Hỏi máy chủ kia có thể lâu, nên đọc xong hết rồi `GraphBuilder` mới mở giao dịch.
- **Dòng 53.** [`ImportRunService.startAll`](viec-nhap.md#importrunservicestartall): Cho chạy từ đầu các việc vừa lập: được hết hoặc không việc nào chạy.

## `FileImportController.java`

*Controller, 53 dòng, `ingest/relational/web/FileImportController.java`.*

Dựng đồ thị từ một bộ file đã tải lên. Dạng của phương án và câu trả lời giống `DatabaseImportController`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ImportRunService`](viec-nhap.md#importrunservicejava), [`ImportJob`](viec-nhap.md#importjobjava), [`FileImportService`](#fileimportservicejava), [`FileImportService.Form`](#fileimportservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 22
@RestController
@RequestMapping(ApiPaths.GRAPH + "/imports/files")
class FileImportController {
    private final FileImportService builder;
    private final ImportRunService runs;
    private final GraphCatalog graphs;

    FileImportController(FileImportService builder, ImportRunService runs, GraphCatalog graphs) {
        this.builder = builder;
        this.runs = runs;
        this.graphs = graphs;
    }
```

- **Dòng 22.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 23.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/imports/files"`.
- **Dòng 25.** `builder`: [`FileImportService`](#fileimportservicejava). Dựng đồ thị từ một bộ file nói về cùng một chủ đề, như thể mỗi file là một bảng của một cơ sở dữ liệu.
- **Dòng 26.** `runs`: [`ImportRunService`](viec-nhap.md#importrunservicejava). Cho việc nhập chạy và dừng, xem lại các lần chạy.
- **Dòng 27.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `FileImportController.propose`

Đề xuất, chưa đụng gì tới đồ thị.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/files/plan`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 36
@Audit("")
@Allow.GraphKeeper
@PostMapping("/plan")
Object propose(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    return builder.propose(graphs.get(space, graph), form);
}
```

- **Dòng 36.** [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 37.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/plan`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 39.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `FileImportController.build`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/files`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Dựng đồ thị từ bộ file")
@Allow.GraphKeeper
@PostMapping
Object build(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    Graph found = graphs.get(space, graph);
    about(form.name());
    List<ImportJob> jobs = builder.build(found, form);
    runs.startAll(found, jobs);
    return StartedImports.of(jobs);
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dựng đồ thị từ bộ file".
- **Dòng 44.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 50.** [`ImportRunService.startAll`](viec-nhap.md#importrunservicestartall): Cho chạy từ đầu các việc vừa lập: được hết hoặc không việc nào chạy.

## `StartedImports.java`

*Record, 15 dòng, `ingest/relational/web/StartedImports.java`.*

Những việc nhập vừa được lập và cho chạy, để giao diện theo dõi từng việc.

Câu trả lời sau khi bấm Dựng đồ thị: danh sách việc nhập vừa chạy, để màn hình theo dõi từng việc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ImportJob`](viec-nhap.md#importjobjava).

### Khai báo

```java 7
record StartedImports(List<StartedImport> jobs) {
```

- **Dòng 7.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `StartedImports.StartedImport`

```java 8
record StartedImport(long id, String name) {}
```

### `StartedImports.of`

*Ai gọi: [`DatabaseImportController.build`](#databaseimportcontrollerbuild), [`FileImportController.build`](#fileimportcontrollerbuild).*

```java 10
static StartedImports of(List<ImportJob> jobs) {
    return new StartedImports(jobs.stream()
            .map(job -> new StartedImport(job.id(), job.name()))
            .toList());
}
```

- **Dòng 11.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 12.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 13.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

## `DatabaseImportService.java`

*Service, 65 dòng, `ingest/relational/application/DatabaseImportService.java`.*

Dựng đồ thị từ một cơ sở dữ liệu quan hệ: đọc cấu trúc các bảng rồi đề xuất, `GraphBuilder` lo phần dựng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự).
- JSON (Jackson): `JsonNode` (một mẩu JSON chưa đổi thành kiểu Java).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`Source.Type`](noi-nguon.md#sourcejava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`ImportJob`](viec-nhap.md#importjobjava), [`DatabasePlan`](#databaseplanjava).

### Khai báo

```java 18
@Service
public class DatabaseImportService {
    private static final int MOST_TABLES = 100;
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 20.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 33.** `datasources`: [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu.
- **Dòng 34.** `builder`: [`GraphBuilder`](#graphbuilderjava). Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập.

### `DatabaseImportService.Form`

- `name`: tên gọi của cơ sở dữ liệu, đứng đầu tên các nguồn và việc nhập
- `tables`: những bảng cần xem, chỉ dùng khi xin đề xuất
- `plan`: phương án đã duyệt, chỉ dùng khi dựng

```java 27
public record Form(String name, JsonNode config, String password, List<Name> tables, DatabasePlan plan) {
```

### `DatabaseImportService.Form.source`

*Ai gọi: [`DatabaseImportService.build`](#databaseimportservicebuild), [`DatabaseImportService.read`](#databaseimportserviceread).*

```java 28
private DatasourceService.Form source() {
    return new DatasourceService.Form("x", Type.DATABASE, config, password);
}
```

### `DatabaseImportService.propose`

*Ai gọi: [`DatabaseImportController.propose`](#databaseimportcontrollerpropose).*

```java 41
public DatabasePlan propose(Graph graph, Form form) {
    return builder.propose(graph, read(graph, form, form.tables()), false);
}
```

- **Dòng 42.** Đọc cấu trúc bảng rồi đề xuất theo khóa đã khai báo. Không đọc một dòng dữ liệu nào.

### `DatabaseImportService.build`

Hỏi máy chủ kia có thể lâu, nên đọc xong hết rồi `GraphBuilder` mới mở giao dịch.

*Ai gọi: [`DatabaseImportController.build`](#databaseimportcontrollerbuild).*

```java 46
public List<ImportJob> build(Graph graph, Form form) {
    check(form.plan() != null, "Chưa có phương án nào để dựng");
    List<DatabaseTable> tables = read(graph, form, form.plan().used());
    return builder.build(
            graph,
            new GraphBuilder.Order(
                    form.name(),
                    form.plan(),
                    tables,
                    (name, table) -> datasources.of(form.source(), name, table),
                    (_, mapping) -> mapping));
}
```

- **Dòng 47.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 48.** [`DatabasePlan.used`](#databaseplanused): Những bảng sẽ được nhập.
- **Dòng 49.** [`GraphBuilder.build`](#graphbuilderbuild): Được hết hoặc không được gì.
- **Dòng 55.** `(name, table) -> datasources.of(form.source(), name, table),`: Truyền hai hàm cho [`GraphBuilder`](#graphbuilderjava): cách tạo nguồn, và cách chỉnh ánh xạ. Đường nhập từ file truyền hai hàm khác, phần còn lại dùng chung.

### `DatabaseImportService.read`

*Ai gọi: [`DatabaseImportService.propose`](#databaseimportservicepropose), [`DatabaseImportService.build`](#databaseimportservicebuild).*

```java 59
private List<DatabaseTable> read(Graph graph, Form form, List<Name> names) {
    check(names != null && !names.isEmpty(), "Chưa chọn bảng nào");
    check(names.size() <= MOST_TABLES, "Mỗi lần dựng được tối đa %d bảng", MOST_TABLES);
    check(new HashSet<>(names).size() == names.size(), "Có bảng được chọn hai lần");
    return datasources.describe(graph.space(), form.source(), names);
}
```

- **Dòng 63.** [`DatasourceService.describe`](nguon-khai-bao.md#datasourceservicedescribe): Cấu trúc của những bảng này.

### `DatabaseImportService.datasources`

```java 33
private final DatasourceService datasources;
```

### `DatabaseImportService.builder`

```java 34
private final GraphBuilder builder;
```

### `DatabaseImportService.DatabaseImportService`

```java 36
DatabaseImportService(DatasourceService datasources, GraphBuilder builder) {
    this.datasources = datasources;
    this.builder = builder;
}
```

## `FileImportService.java`

*Service, 123 dòng, `ingest/relational/application/FileImportService.java`.*

Dựng đồ thị từ một bộ file nói về cùng một chủ đề, như thể mỗi file là một bảng của một cơ sở dữ liệu.

Kéo mười file CSV vào rồi dựng đồ thị. Ý tưởng: coi mỗi file là một bảng, rồi đi chung đường với cơ sở dữ liệu. File không khai báo khóa, nên cột nào khớp với cột nào chỉ được đưa ra làm gợi ý, người dùng chọn mới thành quan hệ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`DatabaseTable`](noi-nguon.md#databasetablejava), [`FileSource`](noi-nguon.md#filesourcejava), [`Source.Part`](noi-nguon.md#sourcejava), [`Source.Type`](noi-nguon.md#sourcejava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`RowReader`](dinh-dang.md#rowreaderjava), [`ImportJob`](viec-nhap.md#importjobjava), [`DatabasePlan`](#databaseplanjava), [`FileProfile.Input`](#fileprofilejava), [`FileTables`](#filetablesjava), [`FileTables.InspectedFile`](#filetablesjava), [`GraphNaming`](#graphnamingjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 30
@Service
public class FileImportService {
    private static final int MOST_FILES = 50;
```

- **Dòng 30.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 49.** `source`: [`FileSource`](noi-nguon.md#filesourcejava). File người dùng tải lên.
- **Dòng 50.** `builder`: [`GraphBuilder`](#graphbuilderjava). Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập.
- **Dòng 51.** `json`: đọc và viết JSON.

### `FileImportService.Form`

- `name`: tên gọi của bộ file, đứng đầu tên các nguồn và việc nhập
- `files`: các file đã tải lên. Tên file, bỏ phần đuôi, là tên bảng
- `keys`: tên bảng → cột phân biệt các dòng mà người dùng chọn lại. Bảng nào không có ở đây thì theo cột không lặp mà máy thấy
- `acceptSuggestions`: dùng luôn mọi mối nối máy thấy giữa các file, null là không. Chỉ dùng khi xin đề xuất
- `plan`: phương án đã duyệt, chỉ dùng khi dựng

```java 42
public record Form(
        String name,
        List<FileSource.Config> files,
        Map<String, List<String>> keys,
        Boolean acceptSuggestions,
        DatabasePlan plan) {}
```

### `FileImportService.propose`

*Ai gọi: [`FileImportController.propose`](#fileimportcontrollerpropose).*

```java 59
public DatabasePlan propose(Graph graph, Form form) {
    List<DatabaseTable> tables =
            inspect(graph, form).stream().map(InspectedFile::table).toList();
    return builder.propose(graph, tables, Boolean.TRUE.equals(form.acceptSuggestions()));
}
```

- **Dòng 61.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 62.** [`GraphBuilder.propose`](#graphbuilderpropose): Đề xuất cho người dùng xem, dựa vào khóa của các bảng và những gì họ đã chọn ở lần nhập trước.

### `FileImportService.build`

*Ai gọi: [`FileImportController.build`](#fileimportcontrollerbuild).*

```java 65
public List<ImportJob> build(Graph graph, Form form) {
    check(form.plan() != null, "Chưa có phương án nào để dựng");
    Map<String, FileSource.Config> files = files(form);
    // Phương án nhận từ ngoài vào, nên phải xem lại file để biết cột nào có thật và là kiểu gì.
    Map<String, InspectedFile> inspected = inspect(graph, form).stream()
            .collect(Collectors.toMap(file -> file.table().name().table(), Function.identity()));
    return builder.build(
            graph,
            new GraphBuilder.Order(
                    form.name(),
                    form.plan(),
                    inspected.values().stream().map(InspectedFile::table).toList(),
                    (name, table) -> new DatasourceService.Form(
                            name, Type.FILE, json.valueToTree(files.get(table.table())), null),
                    (table, mapping) -> {
                        InspectedFile file = inspected.get(table.table());
                        return mapping.reading(file.dateFormat(), file.decimalComma());
                    }));
}
```

- **Dòng 66.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 70.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.
- **Dòng 71.** [`GraphBuilder.build`](#graphbuilderbuild): Được hết hoặc không được gì.
- **Dòng 79.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 80.** `InspectedFile file = inspected.get(table.table());`: File viết ngày kiểu `31/01/2026` thì ghi kiểu đó vào ánh xạ.
- **Dòng 81.** [`Mapping.reading`](nap.md#mappingreading): Cùng ánh xạ, nhưng số và ngày trong nguồn viết theo kiểu này.

### `FileImportService.inspect`

*Ai gọi: [`FileImportService.propose`](#fileimportservicepropose), [`FileImportService.build`](#fileimportservicebuild).*

```java 85
private List<InspectedFile> inspect(Graph graph, Form form) {
    List<Input> inputs = files(form).entrySet().stream()
            .map(file -> new Input(file.getKey(), () -> open(graph, file.getValue())))
            .toList();
    return FileTables.inspect(inputs, form.keys() == null ? Map.of() : form.keys());
}
```

- **Dòng 86.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 89.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `FileImportService.open`

*Ai gọi: [`FileImportService.inspect`](#fileimportserviceinspect).*

```java 92
private RowReader open(Graph graph, FileSource.Config file) {
    try {
        source.validate(graph.space(), file);
        return source.open(graph.space(), file, null, Part.all("inspect"));
    } catch (DomainException e) {
        throw bad("File '%s': %s", file.fileName(), e.getMessage());
    }
}
```

- **Dòng 94.** [`FileSource.validate`](noi-nguon.md#filesourcevalidate): Báo lỗi nếu cấu hình thiếu, sai, hoặc người hiện tại không được dùng nguồn này.
- **Dòng 95.** [`FileSource.open`](noi-nguon.md#filesourceopen): Nối tới nguồn.
- **Dòng 96.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `FileImportService.files`

*Ai gọi: [`FileImportService.build`](#fileimportservicebuild), [`FileImportService.inspect`](#fileimportserviceinspect).*

```java 101
private static Map<String, FileSource.Config> files(Form form) {
    check(form.files() != null && !form.files().isEmpty(), "Chưa có file nào");
    check(form.files().size() <= MOST_FILES, "Mỗi lần dựng được tối đa %d file", MOST_FILES);
    Map<String, FileSource.Config> files = new LinkedHashMap<>();
    for (FileSource.Config file : form.files()) {
        String table = table(file.fileName());
        check(!table.isEmpty(), "Có file chưa có tên");
        if (files.put(table, file) != null) {
            throw bad("Có hai file cùng tên '%s', hãy đổi tên một file", table);
        }
    }
    return files;
}
```

- **Dòng 105.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 106.** [`FileImportService.table`](#fileimportservicetable): `Cuộc gọi.csv` là bảng `cuộc_gọi`.

### `FileImportService.table`

`Cuộc gọi.csv` là bảng `cuộc_gọi`.

*Ai gọi: [`FileImportService.files`](#fileimportservicefiles). Kiểm thử gọi thẳng: `FileTablesTest`.*

```java 116
public static String table(String fileName) {
    String bare = fileName == null
            ? ""
            : fileName.replaceAll("(?i)(\\.(csv|txt|tsv|json|jsonl|ndjson|xlsx|xlsm))?(\\.gz)?$", "")
                    .replaceAll("[-.]+", " ");
    return GraphNaming.clean(bare).toLowerCase(Locale.ROOT);
}
```

- **Dòng 119.** `(?i)` là không phân biệt hoa thường, `$` là chỉ ở cuối.
- **Dòng 120.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 121.** `toLowerCase` của `String`: đổi về chữ thường. [`GraphNaming.clean`](#graphnamingclean): Bỏ những dấu mà đồ thị không nhận.

### `FileImportService.source`

```java 49
private final FileSource source;
```

### `FileImportService.builder`

```java 50
private final GraphBuilder builder;
```

### `FileImportService.json`

```java 51
private final JsonMapper json;
```

### `FileImportService.FileImportService`

```java 53
FileImportService(FileSource source, GraphBuilder builder, JsonMapper json) {
    this.source = source;
    this.builder = builder;
    this.json = json;
}
```

## `GraphBuilder.java`

*Bean, 140 dòng, `ingest/relational/application/GraphBuilder.java`.*

Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `BiFunction` (nhận hai thứ, trả một), `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`ImportService`](viec-nhap.md#importservicejava), [`ImportJob`](viec-nhap.md#importjobjava), [`ImportJob.Schedule`](viec-nhap.md#importjobjava), [`Mapping`](nap.md#mappingjava), [`DatabasePlan`](#databaseplanjava), [`GraphPlanner`](#graphplannerjava), [`PlanWriter`](#planwriterjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 31
@Component
class GraphBuilder {
    /** Tên hiển thị dài tối đa 48 ký tự, phải chừa chỗ cho tên bảng. */
    private static final int LONGEST_NAME = 20;

    private static final int LONGEST_FULL_NAME = 48;
    private static final String SEPARATOR = ": ";
    private static final String CUT = "…";
```

- **Dòng 31.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 53.** `datasources`: [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu.
- **Dòng 54.** `imports`: [`ImportService`](viec-nhap.md#importservicejava). Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy.
- **Dòng 55.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 56.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `GraphBuilder.Order`

- `name`: tên gọi chung, đứng đầu tên các nguồn và việc nhập
- `tables`: cấu trúc thật của các bảng, để đối chiếu với phương án
- `source`: nguồn để đọc một bảng, nhận tên của nguồn và tên bảng
- `reading`: chỉnh cách đọc số và ngày của một bảng, sau khi đã biết mỗi cột thành gì

```java 46
record Order(
        String name,
        DatabasePlan plan,
        List<DatabaseTable> tables,
        BiFunction<String, Name, DatasourceService.Form> source,
        BiFunction<Name, Mapping, Mapping> reading) {}
```

### `GraphBuilder.propose`

Đề xuất cho người dùng xem, dựa vào khóa của các bảng và những gì họ đã chọn ở lần nhập trước. Chưa đụng gì tới đồ thị.

*Ai gọi: [`DatabaseImportService.propose`](#databaseimportservicepropose), [`FileImportService.propose`](#fileimportservicepropose).*

```java 69
DatabasePlan propose(Graph graph, List<DatabaseTable> tables, boolean acceptSuggestions) {
    return GraphPlanner.propose(tables, schemas.of(graph), lastMappings(graph, tables), acceptSuggestions);
}
```

- **Dòng 70.** [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi. [`GraphBuilder.lastMappings`](#graphbuilderlastmappings): Bảng → ánh xạ của lần nhập gần nhất vào đồ thị này.

### `GraphBuilder.lastMappings`

Bảng → ánh xạ của lần nhập gần nhất vào đồ thị này.

*Ai gọi: [`GraphBuilder.propose`](#graphbuilderpropose).*

```java 74
private Map<Name, Mapping> lastMappings(Graph graph, List<DatabaseTable> tables) {
    List<ImportJob> newestFirst = imports.list(graph);
    Map<Name, Mapping> found = new HashMap<>();
    for (DatabaseTable table : tables) {
        newestFirst.stream()
                .filter(job -> isAbout(job.name(), table.name().table()))
                .findFirst()
                .ifPresent(job -> found.put(table.name(), datasources.read(job.mapping(), Mapping.class)));
    }
    return found;
}
```

- **Dòng 79.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. [`GraphBuilder.isAbout`](#graphbuilderisabout): Việc nhập này được lập cho bảng ấy, dưới bất kỳ tên gọi chung nào, xem `fullName`.
- **Dòng 80.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 81.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`DatasourceService.read`](nguon-khai-bao.md#datasourceserviceread): Đọc lại JSON do chính miền này đã lưu.

### `GraphBuilder.build`

Được hết hoặc không được gì. Dựng lại với cùng tên gọi thì sửa những nguồn và việc cũ.

- Trả về: các việc nhập, bảng thành đỉnh đứng trước

*Ai gọi: [`DatabaseImportService.build`](#databaseimportservicebuild), [`FileImportService.build`](#fileimportservicebuild).*

```java 91
@Transactional
public List<ImportJob> build(Graph graph, Order order) {
    String name = Names.display(order.name(), "");
    check(
            !name.isEmpty() && name.length() <= LONGEST_NAME,
            "Hãy đặt một tên gọi cho phần dữ liệu này, tối đa %d ký tự",
            LONGEST_NAME);
    PlanWriter.Result written = PlanWriter.write(order.plan(), order.tables(), schemas.of(graph));
    if (!written.script().isEmpty()) {
        schemas.run(graph, written.script());
    }
    // Schema vừa đổi nên phải lấy lại đồ thị ở phiên bản mới.
    Graph now = graphs.get(graph.space(), graph.name());

    Map<String, ImportJob> jobs =
            imports.list(now).stream().collect(Collectors.toMap(ImportJob::name, Function.identity()));
    List<ImportJob> built = new ArrayList<>();
    written.mappings().forEach((table, mapping) -> {
        String fullName = fullName(name, table.table());
        ImportJob old = jobs.get(fullName);
        Datasource source = datasources.saveForJob(
                graph.space(),
                old == null ? null : old.datasourceId(),
                order.source().apply(fullName, table));
        Mapping reading = order.reading().apply(table, mapping);
        built.add(imports.save(
                now,
                old == null ? null : old.id(),
                new ImportService.Form(fullName, source.id(), reading, false, Schedule.MANUAL, null, false)));
    });
    return built;
}
```

- **Dòng 91.** `@Transactional`: Khai cấu trúc, tạo nguồn, tạo việc nhập: hỏng ở bảng thứ bảy thì cả sáu bảng trước cũng rút lại. [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 93.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 94.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 100.** [`SchemaCatalog.run`](../schema/hop-dong.md#schemacatalogjava): Chạy câu lệnh schema.
- **Dòng 103.** `Graph now = graphs.get(graph.space(), graph.name());`: `Graph` là `record` không đổi được. Bản cũ còn mang số phiên bản schema cũ.
- **Dòng 108.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 109.** [`GraphBuilder.fullName`](#graphbuilderfullname): Tên của nguồn và của việc nhập cho một bảng: `Bộ mẫu: người`.
- **Dòng 111.** [`DatasourceService.saveForJob`](nguon-khai-bao.md#datasourceservicesaveforjob): Lưu nguồn cho một việc nhập do hệ thống lập.

### `GraphBuilder.fullName`

Tên của nguồn và của việc nhập cho một bảng: `Bộ mẫu: người`.

*Ai gọi: [`GraphBuilder.build`](#graphbuilderbuild).*

```java 125
private static String fullName(String name, String table) {
    String full = name + SEPARATOR + table;
    return full.length() <= LONGEST_FULL_NAME ? full : full.substring(0, LONGEST_FULL_NAME - CUT.length()) + CUT;
}
```

### `GraphBuilder.isAbout`

Việc nhập này được lập cho bảng ấy, dưới bất kỳ tên gọi chung nào, xem `fullName`.

*Ai gọi: [`GraphBuilder.lastMappings`](#graphbuilderlastmappings).*

```java 131
private static boolean isAbout(String jobName, String table) {
    if (jobName.endsWith(SEPARATOR + table)) {
        return true;
    }
    int start = jobName.indexOf(SEPARATOR);
    return start >= 0
            && jobName.endsWith(CUT)
            && table.startsWith(jobName.substring(start + SEPARATOR.length(), jobName.length() - CUT.length()));
}
```

### `GraphBuilder.datasources`

```java 53
private final DatasourceService datasources;
```

### `GraphBuilder.imports`

```java 54
private final ImportService imports;
```

### `GraphBuilder.schemas`

```java 55
private final SchemaCatalog schemas;
```

### `GraphBuilder.graphs`

```java 56
private final GraphCatalog graphs;
```

### `GraphBuilder.GraphBuilder`

```java 58
GraphBuilder(DatasourceService datasources, ImportService imports, SchemaCatalog schemas, GraphCatalog graphs) {
    this.datasources = datasources;
    this.imports = imports;
    this.schemas = schemas;
    this.graphs = graphs;
}
```

## `ColumnProfile.java`

*Lớp, 265 dòng, `ingest/relational/domain/ColumnProfile.java`.*

Những gì biết được về một cột của file sau khi xem các giá trị của nó.

Nhìn từng giá trị của một cột, rút ra: kiểu gì, có trống không, có lặp không.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `EnumMap` (bảng tra có khóa là enum, rất gọn), `EnumSet` (tập hợp giá trị enum, rất gọn), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).

**Dùng của dự án:** [`DatabaseTable.Evidence`](noi-nguon.md#databasetablejava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 15
final class ColumnProfile {
    private static final Pattern WHOLE = Pattern.compile("-?(0|[1-9]\\d{0,17})");
    private static final Pattern POINT = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?");
    /** Kiểu viết số của Việt Nam: 1.234.567,8. */
    private static final Pattern COMMA = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|0|[1-9]\\d*)(,\\d+)?");

    private static final Pattern FLAG = Pattern.compile("(?i)true|false");
    /** Chữ dài hơn thế này thì không phải mã, khỏi nhớ. */
    private static final int LONGEST_KEY = 100;
    /** Trùng quá một phần ngần này thì không còn là cột phân biệt các dòng, dù dữ liệu có vài dòng bị lặp. */
    private static final int REPEATED = 10;

    private static final int SURE_AFTER = 100;
    private static final int MOST_SHAPES = 20;
```

- **Dòng 16.** `WHOLE`: mẫu chữ đã biên dịch. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 73.** `dated`: bảng tra từ khóa ra giá trị.
- **Dòng 74.** `dates`: tập hợp không trùng.

### `ColumnProfile.DateStyle`

Các kiểu viết ngày nhận ra được.

```java 31
enum DateStyle {
    ISO(null, "(?<y>\\d{4})-(?<m>\\d{2})-(?<d>\\d{2})([ T]\\d{2}:\\d{2}(:\\d{2})?)?"),
    SLASH("d/M/yyyy[ H:mm[:ss]]", "(?<d>\\d{1,2})/(?<m>\\d{1,2})/(?<y>\\d{4})( \\d{1,2}:\\d{2}(:\\d{2})?)?"),
    DASH("d-M-yyyy[ H:mm[:ss]]", "(?<d>\\d{1,2})-(?<m>\\d{1,2})-(?<y>\\d{4})( \\d{1,2}:\\d{2}(:\\d{2})?)?");

    /** Viết như trong ánh xạ nhập, null là kiểu mặc định. */
    final String format;

    private final Pattern pattern;
```

- **Dòng 31.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 32.** `(?<y>\\d{4})-(?<m>\\d{2})-(?<d>\\d{2})`: Nhóm có tên, để lấy ra bằng `group("m")` thay vì phải đếm ngoặc.

### `ColumnProfile.DateStyle (tạo)`

*Ai gọi: [`ColumnProfile.DateStyle`](#columnprofilejava).*

```java 41
DateStyle(String format, String pattern) {
    this.format = format;
    this.pattern = Pattern.compile(pattern);
}
```

### `ColumnProfile.DateStyle.fits`

*Ai gọi: [`ColumnProfile.see`](#columnprofilesee).*

```java 46
private boolean fits(String text) {
    Matcher found = pattern.matcher(text);
    return found.matches() && within(found.group("d"), 31) && within(found.group("m"), 12);
}
```

- **Dòng 47.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 48.** `matches` của `Matcher`: cả đoạn có khớp mẫu không. `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.

### `ColumnProfile.DateStyle.within`

`31/01/2026` hợp với kiểu ngày/tháng, `01/31/2026` thì không vì không có tháng 31.

*Ai gọi: [`ColumnProfile.DateStyle.fits`](#columnprofiledatestylefits).*

```java 51
private static boolean within(String part, int most) {
    int value = Integer.parseInt(part);
    return value >= 1 && value <= most;
}
```

### `ColumnProfile.see`

*Ai gọi: [`FileProfile`](#fileprofile-tạo).*

```java 86
void see(String value) {
    if (value.isEmpty()) {
        return;
    }
    filled++;
    boolean asPoint = POINT.matcher(value).matches();
    boolean asComma = COMMA.matcher(value).matches();
    boolean asWhole = WHOLE.matcher(value).matches();
    boolean asFlag = FLAG.matcher(value).matches();
    if (asWhole) {
        wholes++;
    }
    if (asPoint) {
        points++;
    }
    if (asComma) {
        commas++;
    }
    if (asFlag) {
        flags++;
    }
    whole = whole && asWhole;
    point = point && asPoint;
    comma = comma && asComma;
    onlyPoint |= asPoint && !asComma;
    onlyComma |= asComma && !asPoint;
    fraction |= value.indexOf(',') >= 0;
    flag = flag && asFlag;
    for (DateStyle style : DateStyle.values()) {
        if (style.fits(value)) {
            dated.merge(style, 1L, Long::sum);
        } else {
            dates.remove(style);
        }
    }
    if (samples.size() < 2_000) {
        samples.add(value.length() > LONGEST_KEY ? "" : value);
    }
    if (shapes.size() < MOST_SHAPES) {
        shapes.add(shape(value));
    }
    if (distinct == null) {
        return;
    }
    if (value.length() > LONGEST_KEY) {
        distinct = null;
    } else if (!distinct.add(value) && ++repeated * REPEATED > filled && filled > SURE_AFTER) {
        distinct = null;
    }
}
```

- **Dòng 107.** `whole = whole && asWhole;`: Bắt đầu là đúng, gặp một giá trị sai là sai mãi.
- **Dòng 116.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.
- **Dòng 125.** [`ColumnProfile.shape`](#columnprofileshape): Chữ giữ nguyên, dãy số chỉ còn là "có số ở đây": NG000123 và NG99 cùng một dáng.
- **Dòng 132.** `++repeated * REPEATED > filled && filled > SURE_AFTER`: Hơn 100 dòng mà trùng quá một phần mười thì không thể là khóa.

### `ColumnProfile.shape`

Chữ giữ nguyên, dãy số chỉ còn là "có số ở đây": NG000123 và NG99 cùng một dáng.

*Ai gọi: [`ColumnProfile.see`](#columnprofilesee).*

```java 138
private static String shape(String value) {
    return value.length() > LONGEST_KEY ? "" : value.replaceAll("\\d+", "9");
}
```

### `ColumnProfile.writesComma`

Mọi giá trị đều là số, và có số chỉ viết được theo kiểu Việt Nam, như 1.234.567 hay 12,5.

*Ai gọi: [`FileProfile.decimalComma`](#fileprofiledecimalcomma).*

```java 143
boolean writesComma() {
    return filled > 0 && comma && onlyComma;
}
```

### `ColumnProfile.writesPoint`

*Ai gọi: [`FileProfile.decimalComma`](#fileprofiledecimalcomma).*

```java 147
boolean writesPoint() {
    return filled > 0 && point && onlyPoint;
}
```

### `ColumnProfile.dateStyle`

Kiểu viết ngày của cột, null nếu cột không chứa ngày.

*Ai gọi: [`ColumnProfile.canBeKey`](#columnprofilecanbekey), [`FileProfile.dateStyle`](#fileprofiledatestyle).*

```java 152
DateStyle dateStyle() {
    return filled == 0 || dates.isEmpty() ? null : dates.iterator().next();
}
```

### `ColumnProfile.nearDateStyle`

Như trên, nhưng cho phép tới nửa số ô viết sai.

*Ai gọi: [`FileProfile.dateStyle`](#fileprofiledatestyle).*

```java 157
DateStyle nearDateStyle() {
    return dated.entrySet().stream()
            .filter(style -> most(style.getValue()))
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(null);
}
```

- **Dòng 162.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `ColumnProfile.most`

*Ai gọi: [`ColumnProfile.nearDateStyle`](#columnprofileneardatestyle), [`ColumnProfile.nearly`](#columnprofilenearly).*

```java 165
private boolean most(long fitting) {
    return fitting * 2 >= filled;
}
```

### `ColumnProfile.nearly`

Những kiểu hợp với ít nhất nửa số giá trị; cột trống thì kiểu nào cũng hợp. Dùng khi đồ thị đã biết cột này: lần trước "tuổi" là số thì lần này một ô ghi "hai mươi" là ô viết sai, chứ không phải lý do để thêm một thuộc tính "tuổi" thứ hai bằng chữ.

Dùng khi đồ thị đã có sẵn thuộc tính. Ví dụ `tuoi` đang là số, file mới có vài ô ghi "hai mươi". Đó là ô sai, báo hỏng vài dòng. Đừng đổi cả cột thành chữ.

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 174
Set<DataType> nearly(boolean decimalComma, DateStyle dateStyle) {
    Set<DataType> found = EnumSet.noneOf(DataType.class);
    if (most(wholes)) {
        found.add(DataType.LONG);
    }
    if (most(decimalComma ? commas : points)) {
        found.add(DataType.DOUBLE);
    }
    if (most(flags)) {
        found.add(DataType.BOOLEAN);
    }
    if (filled == 0 || dateStyle != null && most(dated.getOrDefault(dateStyle, 0L))) {
        found.add(DataType.DATE);
    }
    return found;
}
```

- **Dòng 185.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `ColumnProfile.type`

*Ai gọi: [`ColumnProfile.canBeKey`](#columnprofilecanbekey), [`FileTables.table`](#filetablestable).*

```java 191
DataType type(boolean decimalComma, DateStyle dateStyle) {
    if (filled == 0) {
        return DataType.TEXT;
    }
    if (whole) {
        return DataType.LONG;
    }
    if (decimalComma ? comma : point) {
        return decimalComma && !fraction ? DataType.LONG : DataType.DOUBLE;
    }
    if (flag) {
        return DataType.BOOLEAN;
    }
    return dates.contains(dateStyle) ? DataType.DATE : DataType.TEXT;
}
```

### `ColumnProfile.canBeKey`

Chữ hoặc số nguyên. Ngày giờ và số lẻ không lặp lại chỉ là tình cờ.

*Ai gọi: [`FileProfile.keyColumn`](#fileprofilekeycolumn), [`FileTables.table`](#filetablestable).*

```java 208
boolean canBeKey() {
    DataType type = type(false, dateStyle());
    return type == DataType.TEXT || type == DataType.LONG;
}
```

- **Dòng 209.** [`ColumnProfile.dateStyle`](#columnprofiledatestyle): Kiểu viết ngày của cột, null nếu cột không chứa ngày.

### `ColumnProfile.optional`

Có trống thật, chứ không phải một hai ô bị sót trong một file dài.

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 214
boolean optional(long rows) {
    return (rows - filled) * 100 > rows;
}
```

- **Dòng 215.** `(rows - filled) * 100 > rows`: Trống hơn 1 % số dòng mới gọi là cột được phép trống.

### `ColumnProfile.unique`

Dòng nào cũng có giá trị, và không giá trị nào lặp lại.

*Ai gọi: [`FileProfile.keyColumn`](#fileprofilekeycolumn), [`FileTables.table`](#filetablestable).*

```java 219
boolean unique(long rows) {
    return rows > 0 && filled == rows && distinct != null && repeated == 0;
}
```

### `ColumnProfile.nearlyUnique`

Như trên nhưng bỏ qua vài dòng bị lặp trong một file dài.

*Ai gọi: [`FileProfile.keyColumn`](#fileprofilekeycolumn).*

```java 224
boolean nearlyUnique(long rows) {
    return rows > SURE_AFTER && filled == rows && distinct != null && repeated * 50 <= filled;
}
```

### `ColumnProfile.size`

*Ai gọi: [`FileTables.match`](#filetablesmatch), [`FileTables.extendsOther`](#filetablesextendsother).*

```java 228
int size() {
    return distinct == null ? 0 : distinct.size();
}
```

### `ColumnProfile.uniform`

Các giá trị viết theo cùng vài dáng, như NG01, NG02 hay 1, 2, 3. Mã thì như vậy, còn họ tên thì mỗi người một dáng, nên họ tên không trùng trong một file ngắn chỉ là tình cờ.

*Ai gọi: [`FileProfile.keyColumn`](#fileprofilekeycolumn).*

```java 236
boolean uniform() {
    return shapes.size() == 1 || shapes.size() < MOST_SHAPES && shapes.size() * 2L <= filled;
}
```

### `ColumnProfile.coded`

Mã có chữ hoặc có số 0 đứng đầu, như NG0012 hay 0987. Trùng được những mã ấy thì không phải tình cờ, còn các số 1, 2, 3 thì có.

*Ai gọi: [`FileProfile.keyColumn`](#fileprofilekeycolumn), [`FileTables.match`](#filetablesmatch).*

```java 244
boolean coded() {
    return filled > 0 && !whole;
}
```

### `ColumnProfile.matches`

So các giá trị của cột này với khóa của bảng khác. Đủ khớp thì trả về số liệu, để người dùng tự quyết có nối hai bảng hay không. Dữ liệu thật hay có vài dòng trỏ vào chỗ không có, nên chỉ đòi chín phần mười.

- `complete`: đã xem hết file kia. Chưa hết thì không tìm thấy chưa nói lên điều gì, đành so dáng của mã

*Ai gọi: [`FileTables.match`](#filetablesmatch).*

```java 254
Optional<Evidence> matches(ColumnProfile key, boolean complete) {
    if (filled == 0 || key.distinct == null) {
        return Optional.empty();
    }
    long matched = samples.stream().filter(key.distinct::contains).count();
    long checked = samples.size();
    boolean enough = complete
            ? matched * 10 >= checked * 9
            : matched > 0 && key.shapes.size() < MOST_SHAPES && key.shapes.containsAll(shapes);
    return enough ? Optional.of(new Evidence(matched, checked, !complete)) : Optional.empty();
}
```

- **Dòng 256.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 258.** `count` của `Stream`: đếm.
- **Dòng 263.** `of` của `Optional`: gói một giá trị chắc chắn có.

### `ColumnProfile.name`

```java 57
final String name;
```

### `ColumnProfile.filled`

```java 58
private long filled;
```

### `ColumnProfile.repeated`

```java 59
private long repeated;
```

### `ColumnProfile.whole`

```java 60
private boolean whole = true;
```

### `ColumnProfile.point`

```java 61
private boolean point = true;
```

### `ColumnProfile.comma`

```java 62
private boolean comma = true;
```

### `ColumnProfile.flag`

```java 63
private boolean flag = true;
```

### `ColumnProfile.onlyComma`

```java 64
private boolean onlyComma;
```

### `ColumnProfile.onlyPoint`

```java 65
private boolean onlyPoint;
```

### `ColumnProfile.fraction`

```java 66
private boolean fraction;
```

### `ColumnProfile.wholes`

```java 68
private long wholes;
```

### `ColumnProfile.points`

```java 70
private long points;
```

### `ColumnProfile.commas`

```java 71
private long commas;
```

### `ColumnProfile.flags`

```java 72
private long flags;
```

### `ColumnProfile.dated`

```java 73
private final Map<DateStyle, Long> dated = new EnumMap<>(DateStyle.class);
```

### `ColumnProfile.dates`

```java 74
private final Set<DateStyle> dates = EnumSet.allOf(DateStyle.class);
```

### `ColumnProfile.distinct`

```java 76
private Set<String> distinct = new HashSet<>();
```

- **Dòng 76.** `private Set<String> distinct = new HashSet<>();`: Đặt thành `null` khi biết chắc cột lặp nhiều, để trả bộ nhớ.

### `ColumnProfile.samples`

```java 78
private final Set<String> samples = new HashSet<>();
```

### `ColumnProfile.shapes`

```java 80
private final Set<String> shapes = new HashSet<>();
```

### `ColumnProfile.ColumnProfile`

```java 82
ColumnProfile(String name) {
    this.name = name;
}
```

## `DatabasePlan.java`

*Record, 139 dòng, `ingest/relational/domain/DatabasePlan.java`.*

Mỗi bảng của cơ sở dữ liệu, hoặc mỗi file của một bộ file, trở thành gì trong đồ thị. Máy đề xuất, người dùng sửa, rồi gửi lại đúng dạng này.

Nhận từ ngoài vào nên không tin được: `PlanWriter` kiểm lại từng tên với cấu trúc thật của cơ sở dữ liệu.

Bản phương án đi qua đi lại giữa máy chủ và trình duyệt.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DatabaseTable.Evidence`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 16
public record DatabasePlan(List<TablePlan> tables) {
```

### `DatabasePlan (tạo)`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2). Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 17
public DatabasePlan {
    tables = tables == null ? List.of() : List.copyOf(tables);
}
```

- **Dòng 18.** `of` của `List`: danh sách ghi sẵn, không sửa được. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `DatabasePlan.Use`

Bảng này trở thành gì trong đồ thị.

Bốn số phận của một bảng. Ví dụ: bảng `nguoi` là `VERTEX`, `cuoc_goi` là `EDGE`, `ho_so_suc_khoe` là `EXTEND`.

```java 22
public enum Use {
    /** Mỗi dòng là một đỉnh. */
    VERTEX,
    /** Mỗi dòng là một cạnh nối hai bảng khác, như bảng "sinh viên học lớp nào". */
    EDGE,
    /**
     * Mỗi dòng là thông tin thêm cho một đỉnh của bảng khác, như bảng "hồ sơ sức khỏe" có khóa chính cũng là mã
     * người.
     */
    EXTEND,
    SKIP
}
```

### `DatabasePlan.Remark`

Điều người dùng nên biết về một bảng. Câu chữ do giao diện viết.

Máy chủ chỉ gửi mã, giao diện viết câu. Nhờ vậy đổi ngôn ngữ không phải đụng máy chủ.

```java 36
public enum Remark {
    /** Không có khóa chính nên không phân biệt được các dòng, bảng bị bỏ qua. */
    NO_KEY,
    /** Không có khóa chính, nên hai dòng cùng nối một cặp sẽ gộp thành một cạnh. */
    ROWS_MERGED,
    /** Khóa ngoại trỏ tới cột không phải khóa chính, nên được giữ làm thuộc tính thường. */
    NOT_ON_KEY,
    /** Khóa ngoại trỏ tới bảng không nằm trong những bảng đã chọn. */
    OUTSIDE,
    /** Cột kiểu tệp hoặc kiểu mảng, mặc định không nhập. */
    NOT_IMPORTED,
    /**
     * Mỗi dòng nối hai dòng của cùng một bảng, như cuộc gọi giữa hai số điện thoại. Muốn vẽ nó thành đường nối thì
     * đổi được.
     */
    COULD_BE_EDGE
}
```

### `DatabasePlan.Note`

- `columns`: những cột mà điều này nói tới
- `table`: bảng ở đầu kia của khóa ngoại, null nếu không nói về khóa ngoại

```java 58
public record Note(Remark remark, List<String> columns, String table) {}
```

### `DatabasePlan.Field`

- `key`: là một phần của khóa chính, luôn được nhập
- `distinct`: không giá trị nào lặp lại, nên làm khóa được; chỉ biết với file

```java 64
public record Field(String column, DataType type, boolean key, boolean distinct, boolean use) {}
```

### `DatabasePlan.Link`

Một mối nối sang bảng khác, được chọn thì trở thành quan hệ.

- `columns`: các cột của khóa, xếp theo thứ tự khóa chính của bảng đích
- `label`: tên quan hệ, ban đầu là tên cột
- `inward`: quan hệ đi từ bảng đích về dòng này. Máy luôn đề xuất chiều đi ra, đúng chiều mà cột trỏ tới
- `use`: người dùng đã đồng ý. Mối nối do nguồn khai báo thì đồng ý sẵn, còn mối nối máy thấy thì chờ người dùng chọn
- `evidence`: vì sao máy gợi ý mối nối này, null nếu nguồn có khai báo hoặc người dùng tự thêm

```java 76
public record Link(
        List<String> columns,
        String schema,
        String table,
        String label,
        boolean inward,
        boolean use,
        Evidence evidence) {
```

### `DatabasePlan.Link (tạo)`

*Ai gọi: [`DatabasePlan.Link`](#databaseplanlink-tạo-2), [`GraphPlanner.toLink`](#graphplannertolink).*

```java 84
public Link {
    columns = columns == null ? List.of() : List.copyOf(columns);
}
```

### `DatabasePlan.Link (tạo) (2)`

*Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 88
public Link(List<String> columns, String schema, String table, String label, boolean inward, boolean use) {
    this(columns, schema, table, label, inward, use, null);
}
```

### `DatabasePlan.Link.target`

*Ai gọi: [`PlanWriter.pointedTo`](#planwriterpointedto), [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.mapEdge`](#planwritermapedge), [`PlanWriter.links`](#planwriterlinks).*

```java 92
Name target() {
    return new Name(schema, table);
}
```

### `DatabasePlan.TablePlan`

- `label`: tên loại đỉnh, hoặc tên loại cạnh
- `display`: cột làm tên hiện trên hình, null là hiện bằng khóa
- `fields`: cột khóa đứng trước, đúng thứ tự của khóa
- `links`: khi mỗi dòng là một cạnh thì cạnh đi từ mối nối thứ nhất tới mối nối thứ hai

```java 103
public record TablePlan(
        String schema,
        String table,
        Use use,
        String label,
        String display,
        List<Field> fields,
        List<Link> links,
        List<Note> notes) {
```

### `DatabasePlan.TablePlan (tạo)`

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan). Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 112
public TablePlan {
    use = use == null ? Use.SKIP : use;
    fields = fields == null ? List.of() : List.copyOf(fields);
    links = links == null ? List.of() : List.copyOf(links);
    notes = notes == null ? List.of() : List.copyOf(notes);
}
```

### `DatabasePlan.TablePlan.name`

*Ai gọi: [`DatabasePlan.used`](#databaseplanused), [`DatabasePlan.of`](#databaseplanof), [`PlanWriter.write`](#planwriterwrite-2), [`PlanWriter.pointedTo`](#planwriterpointedto), [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapExtension`](#planwritermapextension) và 3 chỗ khác.*

```java 119
Name name() {
    return new Name(schema, table);
}
```

### `DatabasePlan.TablePlan.used`

*Ai gọi: [`PlanWriter.pointedTo`](#planwriterpointedto), [`PlanWriter.links`](#planwriterlinks).*

```java 123
public Stream<Link> used() {
    return links.stream().filter(Link::use);
}
```

### `DatabasePlan.used`

Những bảng sẽ được nhập.

*Ai gọi: [`DatabaseImportService.build`](#databaseimportservicebuild).*

```java 129
public List<Name> used() {
    return tables.stream()
            .filter(table -> table.use() != Use.SKIP)
            .map(TablePlan::name)
            .toList();
}
```

### `DatabasePlan.of`

*Ai gọi: [`PlanWriter.links`](#planwriterlinks). Kiểm thử gọi thẳng: `GraphPlannerTest`, `RelationalImportTest`.*

```java 136
public Optional<TablePlan> of(Name name) {
    return tables.stream().filter(table -> table.name().equals(name)).findFirst();
}
```

## `FileProfile.java`

*Lớp, 164 dòng, `ingest/relational/domain/FileProfile.java`.*

Những gì biết được về một file sau khi đọc thử phần đầu của nó (Data Profiling). Chỉ ghi điều thấy trong dữ liệu, không suy diễn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).

**Dùng của dự án:** [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`ColumnProfile.DateStyle`](#columnprofilejava).

### Khai báo

```java 21
public final class FileProfile {
    /**
     * Xem ngần này dòng đầu của mỗi file. Đủ để biết mỗi cột chứa gì, mà bộ nhớ vẫn có giới hạn dù file dài bao nhiêu.
     */
    static final int ROWS_READ = 20_000;
```

- **Dòng 31.** `columns`: bảng tra từ khóa ra giá trị.

### `FileProfile.Input`

- `open`: mỗi lần gọi là mở lại file từ đầu

```java 28
public record Input(String table, Supplier<RowReader> open) {}
```

### `FileProfile (tạo)`

*Ai gọi: [`FileTables`](#filetables-tạo).*

```java 35
FileProfile(Input input) {
    this.input = input;
    read(
            names -> names.forEach(name -> columns.put(name, new ColumnProfile(name))),
            sourceRow -> {
                rows++;
                sourceRow
                        .values()
                        .forEach((name, value) -> columns.computeIfAbsent(name, ColumnProfile::new)
                                .see(text(value)));
            },
            () -> complete = false);
}
```

- **Dòng 37.** [`FileProfile.read`](#fileprofileread): Đọc phần đầu của file, bỏ qua dòng hỏng: lúc nhập thì những dòng ấy sẽ được báo.
- **Dòng 38.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 43.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `FileProfile.rows`

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 49
long rows() {
    return rows;
}
```

### `FileProfile.complete`

Đã đọc tới dòng cuối của file.

*Ai gọi: [`FileTables.match`](#filetablesmatch).*

```java 54
boolean complete() {
    return complete;
}
```

### `FileProfile.columns`

*Ai gọi: [`FileTables.table`](#filetablestable), [`FileTables.matchesOf`](#filetablesmatchesof), [`FileTables.pairKey`](#filetablespairkey).*

```java 58
Collection<ColumnProfile> columns() {
    return columns.values();
}
```

### `FileProfile.column`

*Ai gọi: [`FileTables.keyOf`](#filetableskeyof).*

```java 62
ColumnProfile column(String name) {
    return columns.get(name);
}
```

### `FileProfile.hasColumns`

*Ai gọi: [`FileTables`](#filetables-tạo).*

```java 66
boolean hasColumns(Collection<String> names) {
    return columns.keySet().containsAll(names);
}
```

### `FileProfile.keyColumn`

Cột phân biệt các dòng, chỉ dựa vào dữ liệu chứ không dựa vào tên cột. Người dùng luôn chọn lại được.
- cột đầu tiên, nếu nó không lặp và viết theo một dáng chung, như NG01, NG02. File dài thì bỏ qua vài dòng bị lặp
- cột mã bất kỳ, không lặp và có dáng chung
- cột đầu tiên, nếu nó không lặp

- Trả về: rỗng nếu không cột nào như vậy. Thà để người dùng chọn còn hơn lấy nhầm cột lương chỉ vì chưa ai trùng lương

*Ai gọi: [`FileTables`](#filetables-tạo).*

```java 83
Optional<String> keyColumn() {
    List<ColumnProfile> candidates =
            columns.values().stream().filter(ColumnProfile::canBeKey).toList();
    Optional<ColumnProfile> first = columns.values().stream()
            .limit(1)
            .filter(ColumnProfile::canBeKey)
            .findFirst();
    return first.filter(column -> column.uniform() && (column.unique(rows) || column.nearlyUnique(rows)))
            .or(() -> candidates.stream()
                    .filter(column -> column.unique(rows) && column.coded() && column.uniform())
                    .findFirst())
            .or(() -> first.filter(column -> column.unique(rows)))
            .map(column -> column.name);
}
```

- **Dòng 85.** [`ColumnProfile.canBeKey`](#columnprofilecanbekey): Chữ hoặc số nguyên.
- **Dòng 87.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 90.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có. [`ColumnProfile.uniform`](#columnprofileuniform): Các giá trị viết theo cùng vài dáng, như NG01, NG02 hay 1, 2, 3. [`ColumnProfile.unique`](#columnprofileunique): Dòng nào cũng có giá trị, và không giá trị nào lặp lại. [`ColumnProfile.nearlyUnique`](#columnprofilenearlyunique): Như trên nhưng bỏ qua vài dòng bị lặp trong một file dài.
- **Dòng 92.** [`ColumnProfile.coded`](#columnprofilecoded): Mã có chữ hoặc có số 0 đứng đầu, như NG0012 hay 0987.
- **Dòng 94.** `or` của `Optional`: không có thì thử cách khác.
- **Dòng 95.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `FileProfile.uniqueAmong`

Trong những bộ cột này, những bộ mà dòng nào cũng có đủ giá trị và không hai dòng nào giống nhau. Giữ nguyên thứ tự.

*Ai gọi: [`FileTables.pairKey`](#filetablespairkey).*

```java 102
List<List<String>> uniqueAmong(List<List<String>> wanted) {
    Map<List<String>, Set<String>> seen = new LinkedHashMap<>();
    wanted.forEach(names -> seen.put(names, new HashSet<>()));
    read(
            _ -> {},
            sourceRow -> seen.entrySet().removeIf(one -> !addsNew(sourceRow, one.getKey(), one.getValue())),
            () -> {});
    return List.copyOf(seen.keySet());
}
```

- **Dòng 107.** Thử nhiều bộ cột trong một lần đọc file. Bộ nào gặp dòng trùng thì loại ngay, giải phóng bộ nhớ của nó. `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.

### `FileProfile.addsNew`

*Ai gọi: [`FileProfile.uniqueAmong`](#fileprofileuniqueamong).*

```java 112
private static boolean addsNew(SourceRow sourceRow, List<String> names, Set<String> seen) {
    List<String> values =
            names.stream().map(name -> text(sourceRow.values().get(name))).toList();
    return !values.contains("") && seen.add(String.join("\n", values));
}
```

- **Dòng 115.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `FileProfile.decimalComma`

File viết số kiểu Việt Nam, 1.234,5: có cột chỉ đọc được theo kiểu ấy, và không cột nào chỉ đọc được theo kiểu kia.

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 122
boolean decimalComma() {
    return columns.values().stream().anyMatch(ColumnProfile::writesComma)
            && columns.values().stream().noneMatch(ColumnProfile::writesPoint);
}
```

- **Dòng 123.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. [`ColumnProfile.writesComma`](#columnprofilewritescomma): Mọi giá trị đều là số, và có số chỉ viết được theo kiểu Việt Nam, như 1.234.567 hay 12,5.
- **Dòng 124.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `FileProfile.dateStyle`

Kiểu viết ngày của file. Một việc nhập chỉ có một kiểu viết ngày, nên cột viết ngày theo kiểu khác đành để là chữ.

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 131
Optional<DateStyle> dateStyle() {
    Optional<DateStyle> sure = columns.values().stream()
            .map(ColumnProfile::dateStyle)
            .filter(Objects::nonNull)
            .findFirst();
    return sure.or(() -> columns.values().stream()
            .map(ColumnProfile::nearDateStyle)
            .filter(Objects::nonNull)
            .findFirst());
}
```

- **Dòng 133.** [`ColumnProfile.dateStyle`](#columnprofiledatestyle): Kiểu viết ngày của cột, null nếu cột không chứa ngày.
- **Dòng 134.** `nonNull` của `Objects`: khác null.
- **Dòng 137.** [`ColumnProfile.nearDateStyle`](#columnprofileneardatestyle): Như trên, nhưng cho phép tới nửa số ô viết sai.

### `FileProfile.read`

Đọc phần đầu của file, bỏ qua dòng hỏng: lúc nhập thì những dòng ấy sẽ được báo.

*Ai gọi: [`FileProfile`](#fileprofile-tạo), [`FileProfile.uniqueAmong`](#fileprofileuniqueamong).*

```java 143
private void read(Consumer<List<String>> onHeader, Consumer<SourceRow> onRow, Runnable onMore) {
    try (RowReader reader = input.open().get()) {
        if (reader.columns() != null) {
            onHeader.accept(reader.columns());
        }
        int count = 0;
        for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
            if (++count > ROWS_READ) {
                onMore.run();
                return;
            }
            if (sourceRow.problem() == null) {
                onRow.accept(sourceRow);
            }
        }
    }
}
```

- **Dòng 144.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 145.** [`RowReader.columns`](dinh-dang.md#rowreaderjava): Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau.
- **Dòng 149.** [`RowReader.next`](dinh-dang.md#rowreaderjava): Dòng kế tiếp.

### `FileProfile.text`

*Ai gọi: [`FileProfile`](#fileprofile-tạo), [`FileProfile.addsNew`](#fileprofileaddsnew).*

```java 161
private static String text(Object value) {
    return value == null ? "" : SourceRow.text(value).strip();
}
```

- **Dòng 162.** `strip` của `String`: bỏ dấu cách ở hai đầu. [`SourceRow.text`](dinh-dang.md#sourcerowtext): Dạng chữ của một ô.

### `FileProfile.input`

```java 30
private final Input input;
```

### `FileProfile.columns`

```java 31
private final Map<String, ColumnProfile> columns = new LinkedHashMap<>();
```

### `FileProfile.rows`

```java 32
private long rows;
```

### `FileProfile.complete`

```java 33
private boolean complete = true;
```

## `FileTables.java`

*Lớp, 201 dòng, `ingest/relational/domain/FileTables.java`.*

Xem một bộ file nói về cùng một chủ đề như các bảng của một cơ sở dữ liệu.

File không khai báo khóa ngoại. Cột nào có giá trị nằm gọn trong khóa của file khác thì được ghi lại thành một **gợi ý** kèm số liệu (Inclusion Dependency), chứ không tự thành quan hệ: hai cột trùng giá trị chưa chắc đã nói về cùng một thứ.

File CSV không nói cột nào là khóa. Lớp này đọc phần đầu của mỗi file rồi ghi lại điều nó **thấy**:

1. Cột `ma_nguoi` không lặp lần nào → chọn sẵn làm khóa của file `nguoi`. Người dùng đổi được.
2. Giá trị của cột `chu_so_huu` trong file `tai_khoan` đều có trong `nguoi.ma_nguoi` → ghi thành một gợi ý, kèm số liệu. Nó **chưa** là quan hệ: hai cột trùng giá trị chưa chắc đã nói về cùng một thứ. Người dùng đánh dấu chọn thì mới thành quan hệ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.Column`](noi-nguon.md#databasetablejava), [`DatabaseTable.Evidence`](noi-nguon.md#databasetablejava), [`DatabaseTable.ForeignKey`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`ColumnProfile.DateStyle`](#columnprofilejava), [`FileProfile.Input`](#fileprofilejava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 30
public final class FileTables {
```

- **Dòng 42.** `files`: bảng tra từ khóa ra giá trị.

### `FileTables.InspectedFile`

Một file nhìn như một bảng.

- `dateFormat`: kiểu viết ngày trong file, null là kiểu mặc định
- `decimalComma`: file viết số kiểu 1.234,5

```java 37
public record InspectedFile(DatabaseTable table, String dateFormat, boolean decimalComma) {}
```

### `FileTables.Match`

- `table`: file mà cột trỏ tới

```java 40
private record Match(String table, Evidence evidence, int nameScore, int size) {}
```

### `FileTables (tạo)`

*Ai gọi: [`FileTables.inspect`](#filetablesinspect).*

```java 53
private FileTables(List<Input> inputs, Map<String, List<String>> chosenKeys) {
    for (Input input : inputs) {
        boolean added = files.put(input.table(), new FileProfile(input)) == null;
        check(added, "Có hai file cùng tên '%s', hãy đổi tên một file", input.table());
    }
    chosenKeys.forEach((table, columns) -> check(
            files.containsKey(table) && files.get(table).hasColumns(columns),
            "File '%s' không có cột đã chọn",
            table));
    files.forEach((table, file) -> keys.put(
            table,
            chosenKeys.getOrDefault(table, file.keyColumn().map(List::of).orElse(List.of()))));
    for (String table : files.keySet()) {
        if (keys.get(table).size() == 1 && match(table, keyOf(table)).isPresent()) {
            followers.add(table);
        }
    }
    files.keySet().forEach(table -> matches.put(table, matchesOf(table)));
    for (String table : files.keySet()) {
        if (!chosenKeys.containsKey(table)) {
            usePairAsKey(table);
        }
    }
}
```

- **Dòng 56.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 64.** [`FileProfile.keyColumn`](#fileprofilekeycolumn): Cột phân biệt các dòng, chỉ dựa vào dữ liệu chứ không dựa vào tên cột.
- **Dòng 66.** `isPresent` của `Optional`: có giá trị không. [`FileTables.match`](#filetablesmatch): File mà cột này có vẻ trỏ tới.
- **Dòng 73.** [`FileTables.usePairAsKey`](#filetablesusepairaskey): File toàn quan hệ, như "ai quen ai", không có cột mã riêng nên lấy cặp hai đầu làm khóa.

### `FileTables.inspect`

- `chosenKeys`: tên file → những cột người dùng đã chọn làm khóa, thay cho khóa máy tìm thấy

*Ai gọi: [`FileImportService.inspect`](#fileimportserviceinspect). Kiểm thử gọi thẳng: `FileTablesTest`.*

```java 81
public static List<InspectedFile> inspect(List<Input> inputs, Map<String, List<String>> chosenKeys) {
    FileTables all = new FileTables(inputs, chosenKeys);
    return all.files.keySet().stream().map(all::table).toList();
}
```

### `FileTables.table`

*Ai gọi: [`FileTables.inspect`](#filetablesinspect).*

```java 86
private InspectedFile table(String table) {
    FileProfile file = files.get(table);
    boolean comma = file.decimalComma();
    DateStyle date = file.dateStyle().orElse(null);
    List<String> key = keys.get(table);
    List<Column> columns = file.columns().stream()
            .map(column -> {
                // Khóa luôn là chữ, để mã như 00123 giữ được số 0 ở đầu.
                boolean soleKey = key.equals(List.of(column.name));
                return new Column(
                        column.name,
                        soleKey ? DataType.TEXT : column.type(comma, date),
                        column.optional(file.rows()),
                        column.canBeKey() && column.unique(file.rows()),
                        soleKey ? Set.of() : column.nearly(comma, date));
            })
            .toList();
    List<ForeignKey> suggestions = matches.get(table).entrySet().stream()
            .filter(match -> keys.get(match.getValue().table()).size() == 1)
            .map(match -> suggestion(match.getKey(), match.getValue()))
            .toList();
    return new InspectedFile(
            new DatabaseTable(new Name(null, table), columns, key, suggestions),
            date == null ? null : date.format,
            comma);
}
```

- **Dòng 88.** [`FileProfile.decimalComma`](#fileprofiledecimalcomma): File viết số kiểu Việt Nam, 1.234,5: có cột chỉ đọc được theo kiểu ấy, và không cột nào chỉ đọc được theo kiểu kia.
- **Dòng 89.** [`FileProfile.dateStyle`](#fileprofiledatestyle): Kiểu viết ngày của file.
- **Dòng 95.** `return new Column(`: Mã `00123` đọc thành số là 123, mất hai số 0. Khóa luôn giữ là chữ.
- **Dòng 98.** [`ColumnProfile.optional`](#columnprofileoptional): Có trống thật, chứ không phải một hai ô bị sót trong một file dài.
- **Dòng 99.** [`ColumnProfile.canBeKey`](#columnprofilecanbekey): Chữ hoặc số nguyên. [`ColumnProfile.unique`](#columnprofileunique): Dòng nào cũng có giá trị, và không giá trị nào lặp lại.
- **Dòng 100.** `of` của `Set`: tập hợp ghi sẵn, không sửa được. [`ColumnProfile.nearly`](#columnprofilenearly): Những kiểu hợp với ít nhất nửa số giá trị; cột trống thì kiểu nào cũng hợp.

### `FileTables.suggestion`

*Ai gọi: [`FileTables.table`](#filetablestable).*

```java 113
private ForeignKey suggestion(String column, Match match) {
    return new ForeignKey(
            List.of(column), new Name(null, match.table()), keys.get(match.table()), match.evidence());
}
```

### `FileTables.keyOf`

*Ai gọi: [`FileTables`](#filetables-tạo), [`FileTables.match`](#filetablesmatch).*

```java 118
private ColumnProfile keyOf(String table) {
    return files.get(table).column(keys.get(table).getFirst());
}
```

- **Dòng 119.** `getFirst` của `List`: phần tử đầu.

### `FileTables.matchesOf`

*Ai gọi: [`FileTables`](#filetables-tạo).*

```java 122
private Map<String, Match> matchesOf(String table) {
    Map<String, Match> found = new LinkedHashMap<>();
    for (ColumnProfile column : files.get(table).columns()) {
        match(table, column).ifPresent(match -> found.put(column.name, match));
    }
    return found;
}
```

### `FileTables.match`

File mà cột này có vẻ trỏ tới. Nhiều file cùng khớp thì chọn file được cột gọi đúng tên, rồi tới file có nhiều dòng nhất.

*Ai gọi: [`FileTables`](#filetables-tạo), [`FileTables.matchesOf`](#filetablesmatchesof).*

```java 134
private Optional<Match> match(String table, ColumnProfile column) {
    boolean isKey = keys.get(table).equals(List.of(column.name));
    List<Match> found = new ArrayList<>();
    files.forEach((other, file) -> {
        if (keys.get(other).size() != 1 || isKey && other.equals(table)) {
            return;
        }
        ColumnProfile key = keyOf(other);
        int nameScore = nameScore(column.name, other, key.name);
        if (isKey && !extendsOther(table, column, key, nameScore)) {
            return;
        }
        if (!isKey && nameScore < 2 && followers.contains(other)) {
            return;
        }
        // Số thứ tự 1, 2, 3 trùng nhau thường chỉ là tình cờ, nên phải có thêm căn cứ ở tên cột.
        if (nameScore == 0 && !key.coded()) {
            return;
        }
        column.matches(key, file.complete())
                .ifPresent(evidence -> found.add(new Match(other, evidence, nameScore, key.size())));
    });
    return found.stream().max(Comparator.comparingInt(Match::nameScore).thenComparingInt(Match::size));
}
```

- **Dòng 142.** [`FileTables.nameScore`](#filetablesnamescore): 2 nếu tên cột có tên của file kia, 1 nếu có tên cột khóa của nó, 0 nếu tên không nói gì.
- **Dòng 143.** [`FileTables.extendsOther`](#filetablesextendsother): Hồ sơ sức khỏe có khóa là mã người thì trỏ tới người; còn người, cũng có khóa là mã người, thì không trỏ tới hồ sơ sức khỏe.
- **Dòng 150.** [`ColumnProfile.coded`](#columnprofilecoded): Mã có chữ hoặc có số 0 đứng đầu, như NG0012 hay 0987.
- **Dòng 153.** [`ColumnProfile.matches`](#columnprofilematches): So các giá trị của cột này với khóa của bảng khác. [`FileProfile.complete`](#fileprofilecomplete): Đã đọc tới dòng cuối của file.
- **Dòng 156.** `max` của `Stream`: lấy phần tử lớn nhất. `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.

### `FileTables.nameScore`

2 nếu tên cột có tên của file kia, 1 nếu có tên cột khóa của nó, 0 nếu tên không nói gì. Chỉ so chữ với chữ, không cần hiểu nghĩa.

*Ai gọi: [`FileTables.match`](#filetablesmatch).*

```java 163
private static int nameScore(String column, String table, String key) {
    if (GraphNaming.mentions(column, table)) {
        return 2;
    }
    return GraphNaming.isSpecific(key) && GraphNaming.mentions(column, key) ? 1 : 0;
}
```

- **Dòng 164.** [`GraphNaming.mentions`](#graphnamingmentions): Tên cột có chứa trọn tên này không, không kể dấu và chữ hoa: `mã_người_gọi` có chứa `Người`.
- **Dòng 167.** [`GraphNaming.isSpecific`](#graphnamingisspecific): Tên có từ hai tiếng trở lên.

### `FileTables.extendsOther`

Hồ sơ sức khỏe có khóa là mã người thì trỏ tới người; còn người, cũng có khóa là mã người, thì không trỏ tới hồ sơ sức khỏe.

*Ai gọi: [`FileTables.match`](#filetablesmatch).*

```java 174
private static boolean extendsOther(String table, ColumnProfile column, ColumnProfile otherKey, int nameScore) {
    return nameScore > 0 && !GraphNaming.mentions(column.name, table) && otherKey.size() >= column.size();
}
```

### `FileTables.usePairAsKey`

File toàn quan hệ, như "ai quen ai", không có cột mã riêng nên lấy cặp hai đầu làm khóa. Cột đầu của nó cũng có khi tình cờ không trùng, nhất là file ngắn.

*Ai gọi: [`FileTables`](#filetables-tạo).*

```java 182
private void usePairAsKey(String table) {
    List<String> pointing = List.copyOf(matches.get(table).keySet());
    if (pointing.size() >= 2 && pointing.containsAll(keys.get(table))) {
        keys.put(table, pairKey(files.get(table), pointing.subList(0, 2)));
    }
}
```

- **Dòng 184.** File `cuoc_goi` có cột đầu là `so_goi`, trong 50 dòng tình cờ không trùng. Nhưng nó trỏ sang file khác, vậy khóa thật là cả cặp.
- **Dòng 185.** [`FileTables.pairKey`](#filetablespairkey): Cặp hai đầu, hoặc cặp ấy kèm thêm một cột nếu một cặp có nhiều dòng. `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `FileTables.pairKey`

Cặp hai đầu, hoặc cặp ấy kèm thêm một cột nếu một cặp có nhiều dòng. Không có thì rỗng.

Một cặp gọi nhau nhiều lần thì phải thêm cột thời gian vào khóa mới phân biệt được.

*Ai gọi: [`FileTables.usePairAsKey`](#filetablesusepairaskey).*

```java 190
private static List<String> pairKey(FileProfile file, List<String> pair) {
    if (!file.uniqueAmong(List.of(pair)).isEmpty()) {
        return pair;
    }
    List<List<String>> triples = file.columns().stream()
            .map(column -> column.name)
            .filter(name -> !pair.contains(name))
            .map(name -> List.of(pair.getFirst(), pair.getLast(), name))
            .toList();
    return file.uniqueAmong(triples).stream().findFirst().orElse(List.of());
}
```

- **Dòng 191.** [`FileProfile.uniqueAmong`](#fileprofileuniqueamong): Trong những bộ cột này, những bộ mà dòng nào cũng có đủ giá trị và không hai dòng nào giống nhau.
- **Dòng 197.** `getLast` của `List`: phần tử cuối.

### `FileTables.files`

```java 42
private final Map<String, FileProfile> files = new LinkedHashMap<>();
```

### `FileTables.keys`

```java 44
private final Map<String, List<String>> keys = new HashMap<>();
```

### `FileTables.followers`

```java 49
private final Set<String> followers = new HashSet<>();
```

### `FileTables.matches`

```java 51
private final Map<String, Map<String, Match>> matches = new HashMap<>();
```

## `GraphNaming.java`

*Lớp, 68 dòng, `ingest/relational/domain/GraphNaming.java`.*

Đổi tên bảng, tên cột thành tên dùng trong đồ thị.

Tên luôn lấy nguyên từ nguồn, chỉ bỏ những dấu mà đồ thị không nhận. Không thêm chữ nào và không dịch nghĩa, vì dữ liệu có thể viết bằng bất kỳ ngôn ngữ nào.

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Set` (tập hợp không trùng).

### Khai báo

```java 16
public final class GraphNaming {
    /** Chỉ dùng để chọn sẵn cột hiện trên hình. Đoán sai thì hình hiện mã thay cho tên, dữ liệu không đổi gì. */
    private static final Set<String> DISPLAY_WORDS = Set.of("ten", "name", "hoten", "fullname", "title", "tieude");

    private GraphNaming() {}
```

### `GraphNaming.clean`

Bỏ những dấu mà đồ thị không nhận. Tên viết toàn chữ hoa, kiểu Oracle, thì đổi thành chữ thường cho dễ đọc.

*Ai gọi: [`FileImportService.table`](#fileimportservicetable), [`GraphNaming.isDisplayName`](#graphnamingisdisplayname), [`GraphNaming.words`](#graphnamingwords), [`GraphPlanner.vertexLabel`](#graphplannervertexlabel), [`GraphPlanner.pairLabel`](#graphplannerpairlabel), [`GraphPlanner.edgeName`](#graphplanneredgename) và 3 chỗ khác. Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 23
public static String clean(String name) {
    if (name == null) {
        return "";
    }
    String clean = name.replaceAll("[/\\\\%;,\\s\\p{Cntrl}]+", "_").replaceAll("^[~_]+|_+$", "");
    return clean.equals(clean.toUpperCase(Locale.ROOT)) ? clean.toLowerCase(Locale.ROOT) : clean;
}
```

- **Dòng 28.** `KHACH_HANG` thành `khach_hang`. Oracle viết hoa mọi tên.

### `GraphNaming.mentions`

Tên cột có chứa trọn tên này không, không kể dấu và chữ hoa: `mã_người_gọi` có chứa `Người`.

*Ai gọi: [`FileTables.nameScore`](#filetablesnamescore), [`FileTables.extendsOther`](#filetablesextendsother). Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 32
static boolean mentions(String column, String name) {
    List<String> wanted = words(name);
    return !wanted.isEmpty() && Collections.indexOfSubList(words(column), wanted) >= 0;
}
```

- **Dòng 33.** [`GraphNaming.words`](#graphnamingwords): Các tiếng trong tên.

### `GraphNaming.isSpecific`

Tên có từ hai tiếng trở lên. Tên một tiếng như `id` thì cột nào cũng có, nên không nói lên điều gì.

*Ai gọi: [`FileTables.nameScore`](#filetablesnamescore).*

```java 38
static boolean isSpecific(String name) {
    return words(name).size() > 1;
}
```

### `GraphNaming.isDisplayName`

Cột này có vẻ là tên gọi của dòng.

*Ai gọi: [`GraphPlanner.displayColumn`](#graphplannerdisplaycolumn). Kiểm thử gọi thẳng: `GraphPlannerTest`.*

```java 43
static boolean isDisplayName(String column) {
    String plain = plain(splitCamelCase(clean(column)));
    return DISPLAY_WORDS.contains(plain.replace("_", ""))
            || Arrays.stream(plain.split("_")).anyMatch(DISPLAY_WORDS::contains);
}
```

- **Dòng 44.** [`GraphNaming.splitCamelCase`](#graphnamingsplitcamelcase): `departmentId` thành `department_Id`. [`GraphNaming.clean`](#graphnamingclean): Bỏ những dấu mà đồ thị không nhận.
- **Dòng 46.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách.

### `GraphNaming.words`

Các tiếng trong tên. Chữ s số nhiều ở cuối được bỏ, để `customer_id` khớp với bảng `customers`.

*Ai gọi: [`GraphNaming.mentions`](#graphnamingmentions), [`GraphNaming.isSpecific`](#graphnamingisspecific).*

```java 50
private static List<String> words(String text) {
    return Arrays.stream(plain(splitCamelCase(clean(text))).split("[^\\p{L}\\p{N}]+"))
            .filter(word -> !word.isEmpty())
            .map(word -> word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word)
            .toList();
}
```

- **Dòng 53.** `customers` và `customer` là một.

### `GraphNaming.splitCamelCase`

`departmentId` thành `department_Id`.

*Ai gọi: [`GraphNaming.isDisplayName`](#graphnamingisdisplayname), [`GraphNaming.words`](#graphnamingwords).*

```java 58
private static String splitCamelCase(String text) {
    return text.replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", "_");
}
```

- **Dòng 59.** `replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", "_")`: Chèn gạch dưới giữa chữ thường và chữ hoa: `departmentId` thành `department_Id`. Hai ngoặc này chỉ **nhìn**, không ăn mất ký tự nào.

### `GraphNaming.plain`

*Ai gọi: [`GraphNaming.isDisplayName`](#graphnamingisdisplayname), [`GraphNaming.words`](#graphnamingwords).*

```java 62
private static String plain(String text) {
    return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .replaceAll("[đĐ]", "d")
            .toLowerCase(Locale.ROOT);
}
```

- **Dòng 63.** `return Normalizer.normalize(text, Normalizer.Form.NFD)`: Tách `ế` thành `e` cộng hai dấu, rồi bỏ dấu. Chữ `đ` không tách được nên phải thay riêng. `normalize` của `Normalizer`: tách chữ có dấu thành chữ và dấu riêng, để bỏ dấu.

## `GraphPlanner.java`

*Lớp, 435 dòng, `ingest/relational/domain/GraphPlanner.java`.*

Đề xuất mỗi bảng nên thành gì. Mọi quyết định theo đúng thứ tự ưu tiên này, không có luật nào dựa vào nghĩa của tên
cột:
- điều người dùng đã chọn ở lần nhập trước, xem `PastImports`
- điều nguồn khai báo: khóa chính, khóa ngoại
- điều máy thấy trong dữ liệu thì chỉ kèm theo làm gợi ý, chưa dùng tới khi người dùng đồng ý

Từ khóa đã khai báo thì đổi thẳng sang đồ thị:
- bảng có khóa chính là một loại đỉnh
- bảng mà khóa chính gồm đúng hai khóa ngoại chỉ để nối hai bảng, nên là một loại cạnh
- mỗi khóa ngoại còn lại là một loại cạnh, mang tên cột, đi theo chiều cột trỏ tới
- bảng có khóa chính cũng là khóa ngoại thì chỉ ghi thêm thông tin cho đỉnh của bảng kia

Đề xuất bảng nào thành đỉnh, bảng nào thành cạnh. Theo thứ tự: lựa chọn của người dùng ở lần nhập trước, rồi tới khóa mà nguồn khai báo. Điều máy thấy trong dữ liệu chỉ đi kèm làm gợi ý. Không có luật nào dựa vào nghĩa của tên cột.

```text
nguoi(ma, ten)                      → đỉnh nguoi
lop(ma, ten)                        → đỉnh lop
sinh_vien_lop(ma_nguoi, ma_lop)     → cạnh, vì khóa chính gồm đúng hai khóa ngoại
nhan_vien(ma, ten, phong)           → đỉnh, và cạnh "phong": tên cạnh là tên cột
suc_khoe(ma_nguoi, nhom_mau)        → ghi thêm vào đỉnh nguoi
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.Column`](noi-nguon.md#databasetablejava), [`DatabaseTable.ForeignKey`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`Mapping`](nap.md#mappingjava), [`Mapping.EdgeRule`](nap.md#mappingjava), [`DatabasePlan.Field`](#databaseplanjava), [`DatabasePlan.Link`](#databaseplanjava), [`DatabasePlan.Note`](#databaseplanjava), [`DatabasePlan.Remark`](#databaseplanjava), [`DatabasePlan.TablePlan`](#databaseplanjava), [`DatabasePlan.Use`](#databaseplanjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 52
public final class GraphPlanner {
    private final Map<Name, DatabaseTable> tables = new LinkedHashMap<>();
    private final Schema schema;
    private final PastImports past;
    private final boolean acceptSuggestions;

    /** Mọi mối nối dùng được của từng bảng, kể cả mối nối mới chỉ là gợi ý. */
    private final Map<Name, List<ForeignKey>> links = new HashMap<>();
    /** Những mối nối sẽ thành quan hệ. */
    private final Map<Name, List<ForeignKey>> confirmed = new HashMap<>();

    private final Map<Name, Use> uses = new HashMap<>();
    private final Map<Name, String> vertexLabels = new HashMap<>();
    /** Tên loại cạnh đã có chủ → nó nối gì với gì, xem {@link #shape}. */
    private final Map<String, String> edgeLabels = new HashMap<>();
```

- **Dòng 53.** `tables`: bảng tra từ khóa ra giá trị.
- **Dòng 54.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 55.** `past`: [`PastImports`](#pastimportsjava). Những gì người dùng đã quyết định ở lần nhập trước: bảng nào thành gì, cột nào nối đi đâu, gọi là gì, theo chiều nào.

### `GraphPlanner (tạo)`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose).*

```java 68
private GraphPlanner(
        List<DatabaseTable> tables, Schema schema, Map<Name, Mapping> before, boolean acceptSuggestions) {
    this.schema = schema;
    this.acceptSuggestions = acceptSuggestions;
    tables.forEach(table -> this.tables.put(table.name(), table));
    this.past = new PastImports(this.tables, before, schema);
    for (EdgeLabel label : schema.edgeLabels()) {
        edgeLabels.put(
                label.name(),
                shape(
                        label.sourceLabel(),
                        label.targetLabel(),
                        label.sortKeys().size()));
    }
}
```

- **Dòng 74.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 77.** [`GraphPlanner.shape`](#graphplannershape): Hai loại cạnh nhập chung được khi cùng nối hai loại đỉnh này và phân biệt các cạnh bằng ngần ấy khóa.

### `GraphPlanner.propose`

- `before`: bảng → ánh xạ của lần nhập gần nhất
- `acceptSuggestions`: người dùng đồng ý dùng hết các mối nối mà máy thấy trong dữ liệu

*Ai gọi: [`GraphBuilder.propose`](#graphbuilderpropose). Kiểm thử gọi thẳng: `FileTablesTest`, `GraphPlannerTest`, `RelationalImportTest`.*

```java 88
public static DatabasePlan propose(
        List<DatabaseTable> tables, Schema schema, Map<Name, Mapping> before, boolean acceptSuggestions) {
    return new GraphPlanner(tables, schema, before, acceptSuggestions).propose();
}
```

### `GraphPlanner.propose (2)`

Thứ tự các vòng lặp có ý nghĩa: phải biết bảng nào là cạnh rồi mới biết bảng nào chỉ ghi thêm, biết cả hai rồi mới đặt tên loại đỉnh.

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose).*

```java 93
private DatabasePlan propose() {
    Set<Name> referenced = new HashSet<>();
    for (DatabaseTable table : tables.values()) {
        List<ForeignKey> usable = usableLinks(table);
        links.put(table.name(), usable);
        confirmed.put(
                table.name(),
                usable.stream().filter(link -> isConfirmed(table, link)).toList());
        usable.forEach(link -> referenced.add(link.target()));
    }
    for (DatabaseTable table : tables.values()) {
        uses.put(table.name(), useOf(table, referenced.contains(table.name())));
    }
    Set<String> taken = new HashSet<>();
    for (DatabaseTable table : tables.values()) {
        Use use = uses.get(table.name());
        if (use != Use.EDGE && use != Use.EXTEND) {
            vertexLabels.put(table.name(), vertexLabel(table, taken));
        }
    }
    return new DatabasePlan(tables.values().stream().map(this::plan).toList());
}
```

- **Dòng 104.** Có bảng khác trỏ vào thì phải là đỉnh. Cạnh không thể có cạnh nối vào.

### `GraphPlanner.usableLinks`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2).*

```java 118
private List<ForeignKey> usableLinks(DatabaseTable table) {
    List<ForeignKey> known = table.foreignKeys().stream()
            .filter(this::pointsToKey)
            .map(this::inKeyOrder)
            .toList();
    return Stream.concat(known.stream(), past.addedByUser(table, known).stream())
            .toList();
}
```

- **Dòng 120.** [`GraphPlanner.pointsToKey`](#graphplannerpointstokey): Khóa ngoại dùng được: bảng kia cũng được chọn, và nó trỏ đúng vào khóa chính của bảng kia.
- **Dòng 123.** `concat` của `Stream`: nối hai dòng phần tử. [`PastImports.addedByUser`](#pastimportsaddedbyuser): Những mối nối lần trước người dùng tự thêm, mà nguồn không khai báo và máy cũng không thấy.

### `GraphPlanner.pointsToKey`

Khóa ngoại dùng được: bảng kia cũng được chọn, và nó trỏ đúng vào khóa chính của bảng kia.

*Ai gọi: [`GraphPlanner.usableLinks`](#graphplannerusablelinks), [`GraphPlanner.notes`](#graphplannernotes).*

```java 128
private boolean pointsToKey(ForeignKey link) {
    DatabaseTable target = tables.get(link.target());
    return target != null && keyed(target) && sameColumns(link.targetColumns(), target.primaryKey());
}
```

- **Dòng 130.** [`GraphPlanner.keyed`](#graphplannerkeyed): Có khóa chính, và khóa ấy làm được khóa của đỉnh.

### `GraphPlanner.inKeyOrder`

Bảng kia có khóa `(tinh, huyen)`, khóa ngoại viết `(huyen, tinh)`. Xếp lại cho đúng thứ tự.

*Ai gọi: [`GraphPlanner.usableLinks`](#graphplannerusablelinks).*

```java 133
private ForeignKey inKeyOrder(ForeignKey link) {
    List<String> order = tables.get(link.target()).primaryKey();
    List<String> columns = order.stream()
            .map(column -> link.columns().get(link.targetColumns().indexOf(column)))
            .toList();
    return new ForeignKey(columns, link.target(), order, link.evidence());
}
```

### `GraphPlanner.isConfirmed`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2).*

```java 141
private boolean isConfirmed(DatabaseTable table, ForeignKey link) {
    if (acceptSuggestions && !link.declared()) {
        return true;
    }
    return past.used(table, link).orElse(link.declared());
}
```

- **Dòng 145.** [`PastImports.used`](#pastimportsused): Lần trước người dùng có dùng mối nối này không.

### `GraphPlanner.useOf`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2).*

```java 150
private Use useOf(DatabaseTable table, boolean referenced) {
    Optional<Use> before = past.use(table);
    if (before.isPresent()
            && before.get() == Use.EDGE
            && confirmed.get(table.name()).size() == 2) {
        return Use.EDGE;
    }
    if (before.isEmpty() && !referenced && isJoin(table)) {
        return Use.EDGE;
    }
    if (!referenced && identity(table).isPresent()) {
        return Use.EXTEND;
    }
    return keyed(table) ? Use.VERTEX : Use.SKIP;
}
```

- **Dòng 151.** [`PastImports.use`](#pastimportsuse): Lần trước mỗi dòng của bảng này thành gì.
- **Dòng 157.** `isEmpty` của `Optional`: có phải là không có giá trị không. [`GraphPlanner.isJoin`](#graphplannerisjoin): Bảng chỉ để nối.
- **Dòng 160.** [`GraphPlanner.identity`](#graphplanneridentity): Khóa ngoại cũng chính là khóa chính, nên mỗi dòng ứng với đúng một dòng của bảng kia.

### `GraphPlanner.keyed`

Có khóa chính, và khóa ấy làm được khóa của đỉnh.

*Ai gọi: [`GraphPlanner.pointsToKey`](#graphplannerpointstokey), [`GraphPlanner.useOf`](#graphplanneruseof), [`PlanWriter.declareVertex`](#planwriterdeclarevertex).*

```java 167
static boolean keyed(DatabaseTable table) {
    return !table.primaryKey().isEmpty()
            && table.columns().stream()
                    .filter(column -> table.primaryKey().contains(column.name()))
                    .allMatch(GraphPlanner::importable);
}
```

- **Dòng 171.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.

### `GraphPlanner.isJoin`

Bảng chỉ để nối. Không có khóa chính thì không thành đỉnh được, nhưng nối đúng hai bảng thì vẫn thành cạnh được.

*Ai gọi: [`GraphPlanner.useOf`](#graphplanneruseof).*

```java 177
private boolean isJoin(DatabaseTable table) {
    List<ForeignKey> ends = confirmed.get(table.name());
    return ends.size() == 2
            && (table.primaryKey().isEmpty()
                    || ends.stream().allMatch(link -> table.primaryKey().containsAll(link.columns())));
}
```

- **Dòng 180.** `&& (table.primaryKey().isEmpty()`: Bảng nối thuần túy: khóa chính gồm đúng hai khóa ngoại, hoặc không có khóa chính mà nối đúng hai bảng.

### `GraphPlanner.identity`

Khóa ngoại cũng chính là khóa chính, nên mỗi dòng ứng với đúng một dòng của bảng kia.

*Ai gọi: [`GraphPlanner.useOf`](#graphplanneruseof), [`GraphPlanner.plan`](#graphplannerplan).*

```java 185
private Optional<ForeignKey> identity(DatabaseTable table) {
    return confirmed.get(table.name()).stream()
            .filter(link -> !link.target().equals(table.name()) && sameColumns(link.columns(), table.primaryKey()))
            .findFirst();
}
```

### `GraphPlanner.couldBeEdge`

Dòng có mã riêng nên là một đối tượng, nhưng cũng nối đủ hai dòng của cùng một bảng: người dùng có thể muốn vẽ thành đường nối.

*Ai gọi: [`GraphPlanner.notes`](#graphplannernotes).*

```java 195
private boolean couldBeEdge(DatabaseTable table) {
    List<ForeignKey> ends = confirmed.get(table.name());
    return uses.get(table.name()) == Use.VERTEX
            && ends.size() == 2
            && ends.getFirst().target().equals(ends.getLast().target())
            && !ends.getFirst().target().equals(table.name())
            && ends.stream()
                    .flatMap(link -> link.columns().stream())
                    .noneMatch(column -> table.primaryKey().contains(column) || isOptional(table, column));
}
```

- **Dòng 197.** `return uses.get(table.name()) == Use.VERTEX`: Trường hợp thứ hai: có mã riêng nhưng nối hai dòng của **cùng một** bảng, như cuộc gọi giữa hai số điện thoại.
- **Dòng 202.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.

### `GraphPlanner.isOptional`

*Ai gọi: [`GraphPlanner.couldBeEdge`](#graphplannercouldbeedge).*

```java 206
private static boolean isOptional(DatabaseTable table, String name) {
    return table.columns().stream().anyMatch(column -> column.name().equals(name) && column.optional());
}
```

### `GraphPlanner.importable`

*Ai gọi: [`GraphPlanner.keyed`](#graphplannerkeyed), [`GraphPlanner.fields`](#graphplannerfields), [`GraphPlanner.notes`](#graphplannernotes).*

```java 210
private static boolean importable(Column column) {
    return column.type() != null && column.type() != DataType.BLOB;
}
```

### `GraphPlanner.plan`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2).*

```java 216
private TablePlan plan(DatabaseTable table) {
    Use use = uses.get(table.name());
    List<ForeignKey> ordered = use == Use.EDGE ? endsFirst(table) : links.get(table.name());
    String label = switch (use) {
        case EDGE -> pairLabel(table, ordered.get(0), ordered.get(1));
        case EXTEND -> vertexLabels.get(identity(table).orElseThrow().target());
        case VERTEX, SKIP -> vertexLabels.get(table.name());
    };
    List<Link> planned =
            ordered.stream().map(link -> link(table, label, link)).toList();
    String display = use == Use.EXTEND ? null : displayColumn(table);
    return new TablePlan(
            table.name().schema(), table.name().table(), use, label, display, fields(table), planned, notes(table));
}
```

- **Dòng 218.** [`GraphPlanner.endsFirst`](#graphplannerendsfirst): Bảng nối thì cạnh đi từ mối nối thứ nhất tới mối nối thứ hai.
- **Dòng 219.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 221.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 225.** [`GraphPlanner.link`](#graphplannerlink): Mối nối sang bảng khác.
- **Dòng 228.** [`GraphPlanner.fields`](#graphplannerfields): Cột khóa đứng trước, đúng thứ tự của khóa: người dùng tự nối bảng khác vào thì ghép từng cột theo thứ tự này.

### `GraphPlanner.fields`

Cột khóa đứng trước, đúng thứ tự của khóa: người dùng tự nối bảng khác vào thì ghép từng cột theo thứ tự này.

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 232
private static List<Field> fields(DatabaseTable table) {
    List<String> key = table.primaryKey();
    return table.columns().stream()
            .filter(column -> column.type() != null)
            .sorted(Comparator.comparingInt(
                    column -> key.contains(column.name()) ? key.indexOf(column.name()) : key.size()))
            .map(column -> new Field(
                    column.name(),
                    column.type(),
                    key.contains(column.name()),
                    column.distinct(),
                    importable(column)))
            .toList();
}
```

- **Dòng 236.** `sorted` của `Stream`: sắp thứ tự.

### `GraphPlanner.displayColumn`

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 247
private static String displayColumn(DatabaseTable table) {
    return table.columns().stream()
            .filter(column ->
                    column.type() == DataType.TEXT && !table.primaryKey().contains(column.name()))
            .map(Column::name)
            .filter(GraphNaming::isDisplayName)
            .findFirst()
            .orElse(null);
}
```

- **Dòng 252.** [`GraphNaming.isDisplayName`](#graphnamingisdisplayname): Cột này có vẻ là tên gọi của dòng.

### `GraphPlanner.notes`

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 257
private List<Note> notes(DatabaseTable table) {
    Use use = uses.get(table.name());
    List<Note> notes = new ArrayList<>();
    if (use == Use.SKIP) {
        notes.add(new Note(Remark.NO_KEY, table.primaryKey(), null));
    }
    if (use == Use.EDGE && table.primaryKey().isEmpty()) {
        notes.add(new Note(Remark.ROWS_MERGED, List.of(), null));
    }
    if (couldBeEdge(table)) {
        notes.add(new Note(
                Remark.COULD_BE_EDGE,
                List.of(),
                confirmed.get(table.name()).getFirst().target().toString()));
    }
    for (ForeignKey key : table.foreignKeys()) {
        if (pointsToKey(key)) {
            continue;
        }
        Remark remark = tables.containsKey(key.target()) ? Remark.NOT_ON_KEY : Remark.OUTSIDE;
        notes.add(new Note(remark, key.columns(), key.target().toString()));
    }
    List<String> left = table.columns().stream()
            .filter(column -> !importable(column))
            .map(Column::name)
            .toList();
    if (!left.isEmpty()) {
        notes.add(new Note(Remark.NOT_IMPORTED, left, null));
    }
    return notes;
}
```

- **Dòng 266.** [`GraphPlanner.couldBeEdge`](#graphplannercouldbeedge): Dòng có mã riêng nên là một đối tượng, nhưng cũng nối đủ hai dòng của cùng một bảng: người dùng có thể muốn vẽ thành đường nối.
- **Dòng 274.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

### `GraphPlanner.link`

Mối nối sang bảng khác. Tên là tên cột, chiều là chiều cột trỏ tới; người dùng đã đổi ở lần trước thì theo lần trước.

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 293
private Link link(DatabaseTable table, String label, ForeignKey link) {
    boolean use = confirmed.get(table.name()).contains(link);
    String target = vertexLabels.get(link.target());
    String wanted = edgeName(link);
    if (uses.get(table.name()) == Use.EDGE) {
        return toLink(link, wanted, false, use);
    }

    Optional<EdgeRule> before = past.rule(table, link);
    if (before.isPresent()) {
        boolean inward = before.get().source().equals(link.columns());
        String shape = inward ? shape(target, label, 0) : shape(label, target, 0);
        if (shape.equals(edgeLabels.get(before.get().label()))) {
            edgeLabels.put(before.get().label(), "");
            return toLink(link, before.get().label(), inward, use);
        }
    }
    return toLink(link, freeEdgeLabel(wanted, table.name(), shape(label, target, 0)), false, use);
}
```

- **Dòng 296.** [`GraphPlanner.edgeName`](#graphplanneredgename): Tên cột, để nguyên như trong nguồn.
- **Dòng 301.** [`PastImports.rule`](#pastimportsrule): Quy tắc mà lần trước mối nối này đã sinh ra.
- **Dòng 310.** [`GraphPlanner.freeEdgeLabel`](#graphplannerfreeedgelabel): Tên loại cạnh chưa dùng cho hai loại đỉnh khác.

### `GraphPlanner.toLink`

*Ai gọi: [`GraphPlanner.link`](#graphplannerlink).*

```java 313
private static Link toLink(ForeignKey link, String label, boolean inward, boolean use) {
    return new Link(
            link.columns(), link.target().schema(), link.target().table(), label, inward, use, link.evidence());
}
```

### `GraphPlanner.endsFirst`

Bảng nối thì cạnh đi từ mối nối thứ nhất tới mối nối thứ hai. Lần trước người dùng đã đổi chiều thì giữ chiều ấy.

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 321
private List<ForeignKey> endsFirst(DatabaseTable table) {
    List<ForeignKey> ends = confirmed.get(table.name());
    boolean turned = past.pairRule(table)
            .filter(rule -> rule.source().equals(ends.getLast().columns()))
            .isPresent();
    return Stream.concat(
                    (turned ? ends.reversed() : ends).stream(),
                    links.get(table.name()).stream().filter(link -> !ends.contains(link)))
            .toList();
}
```

- **Dòng 323.** [`PastImports.pairRule`](#pastimportspairrule): Quy tắc của bảng mà mỗi dòng là một cạnh: không đầu nào là khóa của chính bảng ấy.
- **Dòng 327.** `reversed` của `List`: nhìn danh sách theo chiều ngược lại.

### `GraphPlanner.vertexLabel`

*Ai gọi: [`GraphPlanner.propose`](#graphplannerpropose-2).*

```java 334
private String vertexLabel(DatabaseTable table, Set<String> taken) {
    Predicate<String> free = name -> !taken.contains(name)
            && schema.vertexLabels().stream()
                    .filter(old -> old.name().equals(name))
                    .allMatch(old -> sameKey(old, table));
    String wanted = GraphNaming.clean(table.name().table());
    String longer =
            GraphNaming.clean(wanted + "_" + GraphNaming.clean(table.name().schema()));
    String label = past.vertexLabel(table).filter(free).orElseGet(() -> firstFree(wanted, longer, free));
    taken.add(label);
    return label;
}
```

- **Dòng 336.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 338.** [`GraphPlanner.sameKey`](#graphplannersamekey): Loại đỉnh đã có phân biệt các đỉnh bằng đúng những cột này, nên nhập thêm vào nó được.
- **Dòng 339.** [`GraphNaming.clean`](#graphnamingclean): Bỏ những dấu mà đồ thị không nhận.
- **Dòng 342.** `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính. [`PastImports.vertexLabel`](#pastimportsvertexlabel): Tên loại đỉnh mà lần trước người dùng đặt cho bảng này.

### `GraphPlanner.pairLabel`

*Ai gọi: [`GraphPlanner.plan`](#graphplannerplan).*

```java 347
private String pairLabel(DatabaseTable table, ForeignKey from, ForeignKey to) {
    long sortKeys = table.primaryKey().stream()
            .filter(column ->
                    !from.columns().contains(column) && !to.columns().contains(column))
            .count();
    String shape = shape(vertexLabels.get(from.target()), vertexLabels.get(to.target()), (int) sortKeys);
    Optional<String> before =
            past.pairRule(table).map(EdgeRule::label).filter(label -> shape.equals(edgeLabels.get(label)));
    if (before.isPresent()) {
        edgeLabels.put(before.get(), "");
        return before.get();
    }
    return freeEdgeLabel(GraphNaming.clean(table.name().table()), table.name(), shape);
}
```

### `GraphPlanner.edgeName`

Tên cột, để nguyên như trong nguồn. Tên cột toàn dấu lạ thì lấy tên bảng kia.

*Ai gọi: [`GraphPlanner.link`](#graphplannerlink).*

```java 363
private static String edgeName(ForeignKey link) {
    String name = GraphNaming.clean(String.join("_", link.columns()));
    return name.isEmpty() ? GraphNaming.clean(link.target().table()) : name;
}
```

### `GraphPlanner.freeEdgeLabel`

Tên loại cạnh chưa dùng cho hai loại đỉnh khác. Loại cạnh cùng tên của lần nhập trước, nối đúng hai loại này, thì dùng tiếp.

*Ai gọi: [`GraphPlanner.link`](#graphplannerlink), [`GraphPlanner.pairLabel`](#graphplannerpairlabel).*

```java 372
private String freeEdgeLabel(String wanted, Name from, String shape) {
    String owner = GraphNaming.clean(from.table());
    String longer = wanted.equals(owner) ? wanted : wanted + "_" + owner;
    String label = firstFree(
            wanted, longer, name -> edgeLabels.getOrDefault(name, shape).equals(shape));
    edgeLabels.put(label, "");
    return label;
}
```

- **Dòng 376.** `edgeLabels.getOrDefault(name, shape).equals(shape)`: Tên đã dùng cho cặp loại đỉnh khác thì phải đặt tên khác. Cùng cặp thì dùng tiếp, để nhập lần hai không đẻ ra loại mới.

### `GraphPlanner.firstFree`

*Ai gọi: [`GraphPlanner.vertexLabel`](#graphplannervertexlabel), [`GraphPlanner.freeEdgeLabel`](#graphplannerfreeedgelabel).*

```java 381
private static String firstFree(String wanted, String longer, Predicate<String> free) {
    if (free.test(wanted)) {
        return wanted;
    }
    if (free.test(longer)) {
        return longer;
    }
    int turn = 2;
    while (!free.test(longer + "_" + turn)) {
        turn++;
    }
    return longer + "_" + turn;
}
```

### `GraphPlanner.shape`

Hai loại cạnh nhập chung được khi cùng nối hai loại đỉnh này và phân biệt các cạnh bằng ngần ấy khóa.

*Ai gọi: [`GraphPlanner`](#graphplanner-tạo), [`GraphPlanner.link`](#graphplannerlink), [`GraphPlanner.pairLabel`](#graphplannerpairlabel).*

```java 396
private static String shape(String source, String target, int keys) {
    return source + "\n" + target + "\n" + keys;
}
```

### `GraphPlanner.sameKey`

Loại đỉnh đã có phân biệt các đỉnh bằng đúng những cột này, nên nhập thêm vào nó được. Tên thuộc tính có thể đã phải thêm tên loại vào sau, xem `propertyName`.

*Ai gọi: [`GraphPlanner.vertexLabel`](#graphplannervertexlabel), [`PlanWriter.declareVertex`](#planwriterdeclarevertex).*

```java 404
static boolean sameKey(VertexLabel label, DatabaseTable table) {
    List<String> keys = label.primaryKeys();
    List<String> columns = table.primaryKey();
    return label.idStrategy() == IdStrategy.PRIMARY_KEY
            && keys.size() == columns.size()
            && IntStream.range(0, keys.size()).allMatch(at -> isPropertyOf(keys.get(at), columns.get(at), label));
}
```

- **Dòng 409.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối. [`GraphPlanner.isPropertyOf`](#graphplannerispropertyof): Thuộc tính này được đặt tên từ cột ấy, theo một trong các tên mà `propertyName` có thể sinh ra.

### `GraphPlanner.isPropertyOf`

Thuộc tính này được đặt tên từ cột ấy, theo một trong các tên mà `propertyName` có thể sinh ra.

*Ai gọi: [`GraphPlanner.sameKey`](#graphplannersamekey).*

```java 413
private static boolean isPropertyOf(String property, String column, VertexLabel label) {
    return IntStream.range(0, 3).anyMatch(turn -> property.equals(propertyName(column, label.name(), turn)));
}
```

- **Dòng 414.** [`GraphPlanner.propertyName`](#graphplannerpropertyname): Tên thuộc tính cho một cột.

### `GraphPlanner.propertyName`

Tên thuộc tính cho một cột. Thuộc tính dùng chung cho cả đồ thị, nên tên đã dùng cho kiểu khác thì phải thử tên khác.

- `turn`: lần thử thứ mấy, bắt đầu từ 0

*Ai gọi: [`GraphPlanner.isPropertyOf`](#graphplannerispropertyof), [`PlanWriter.property`](#planwriterproperty), [`PlanWriter.kept`](#planwriterkept).*

```java 423
static String propertyName(String column, String owner, int turn) {
    String wanted = GraphNaming.clean(column).isEmpty() ? "cột" : GraphNaming.clean(column);
    return switch (turn) {
        case 0 -> wanted;
        case 1 -> wanted + "_" + owner;
        default -> wanted + "_" + owner + "_" + turn;
    };
}
```

- **Dòng 425.** `return switch (turn) {`: `ngay`, rồi `ngay_hoa_don`, rồi `ngay_hoa_don_2`. Trong một đồ thị, một tên thuộc tính chỉ có một kiểu.

### `GraphPlanner.sameColumns`

*Ai gọi: [`GraphPlanner.pointsToKey`](#graphplannerpointstokey), [`GraphPlanner.identity`](#graphplanneridentity).*

```java 432
private static boolean sameColumns(List<String> one, List<String> other) {
    return new HashSet<>(one).equals(new HashSet<>(other));
}
```

## `PastImports.java`

*Lớp, 186 dòng, `ingest/relational/domain/PastImports.java`.*

Những gì người dùng đã quyết định ở lần nhập trước: bảng nào thành gì, cột nào nối đi đâu, gọi là gì, theo chiều nào.

Lần sau đề xuất lại y như vậy. Nhờ thế người dùng chỉ phải chọn một lần, còn máy không cần đoán ý họ bằng luật viết sẵn.

Lần nhập trước người dùng đã chọn cột nào nối đi đâu, đặt tên gì, theo chiều nào. Lớp này đọc lại các lựa chọn đó từ ánh xạ đã lưu, nên lần nhập sau không phải chọn lại.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.ForeignKey`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`Mapping`](nap.md#mappingjava), [`Mapping.EdgeRule`](nap.md#mappingjava), [`DatabasePlan.Use`](#databaseplanjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 26
final class PastImports {
    private final Map<Name, DatabaseTable> tables;
    private final Map<Name, Mapping> mappings;
    private final Schema schema;
    /** Tên loại đỉnh → bảng sinh ra loại đỉnh ấy. */
    private final Map<String, Name> owners = new HashMap<>();
```

- **Dòng 27.** `tables`: bảng tra từ khóa ra giá trị.
- **Dòng 29.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `PastImports (tạo)`

- `mappings`: bảng → ánh xạ của lần nhập gần nhất. Bảng chưa nhập bao giờ thì không có ở đây

*Ai gọi: [`GraphPlanner`](#graphplanner-tạo).*

```java 34
PastImports(Map<Name, DatabaseTable> tables, Map<Name, Mapping> mappings, Schema schema) {
    this.tables = tables;
    this.mappings = mappings;
    this.schema = schema;
    for (DatabaseTable table : tables.values()) {
        if (mainLabel(table).isPresent() && !isExtension(table)) {
            owners.putIfAbsent(mainLabel(table).get(), table.name());
        }
    }
}
```

- **Dòng 39.** [`PastImports.mainLabel`](#pastimportsmainlabel): Loại đỉnh mà mỗi dòng của bảng này được ghi vào, nếu loại ấy còn trong đồ thị và vẫn phân biệt các đỉnh bằng khóa của bảng. [`PastImports.isExtension`](#pastimportsisextension): Khóa của bảng này cũng là khóa của bảng khác, và lần trước cả hai cùng ghi vào một loại đỉnh.
- **Dòng 40.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.

### `PastImports.use`

Lần trước mỗi dòng của bảng này thành gì.

*Ai gọi: [`GraphPlanner.useOf`](#graphplanneruseof).*

```java 46
Optional<Use> use(DatabaseTable table) {
    Mapping past = mappings.get(table.name());
    if (past == null || past.vertices().isEmpty()) {
        return Optional.empty();
    }
    if (pairRule(table).isPresent()) {
        return Optional.of(Use.EDGE);
    }
    return Optional.of(isExtension(table) ? Use.EXTEND : Use.VERTEX);
}
```

- **Dòng 51.** [`PastImports.pairRule`](#pastimportspairrule): Quy tắc của bảng mà mỗi dòng là một cạnh: không đầu nào là khóa của chính bảng ấy.

### `PastImports.vertexLabel`

Tên loại đỉnh mà lần trước người dùng đặt cho bảng này.

*Ai gọi: [`GraphPlanner.vertexLabel`](#graphplannervertexlabel).*

```java 58
Optional<String> vertexLabel(DatabaseTable table) {
    return mainLabel(table).filter(label -> table.name().equals(owners.get(label)));
}
```

### `PastImports.pairRule`

Quy tắc của bảng mà mỗi dòng là một cạnh: không đầu nào là khóa của chính bảng ấy.

*Ai gọi: [`GraphPlanner.endsFirst`](#graphplannerendsfirst), [`GraphPlanner.pairLabel`](#graphplannerpairlabel), [`PastImports.use`](#pastimportsuse), [`PastImports.mainLabel`](#pastimportsmainlabel).*

```java 63
Optional<EdgeRule> pairRule(DatabaseTable table) {
    List<EdgeRule> rules = rules(table);
    boolean pair = rules.size() == 1
            && !isKey(table, rules.getFirst().source())
            && !isKey(table, rules.getFirst().target());
    return pair ? Optional.of(rules.getFirst()) : Optional.empty();
}
```

### `PastImports.rule`

Quy tắc mà lần trước mối nối này đã sinh ra.

*Ai gọi: [`GraphPlanner.link`](#graphplannerlink), [`PastImports.used`](#pastimportsused).*

```java 72
Optional<EdgeRule> rule(DatabaseTable table, ForeignKey link) {
    return rules(table).stream()
            .filter(rule ->
                    rule.source().equals(link.columns()) || rule.target().equals(link.columns()))
            .findFirst();
}
```

### `PastImports.used`

Lần trước người dùng có dùng mối nối này không.

- Trả về: rỗng nếu lần trước chưa có cột này, nên chưa ai quyết định

*Ai gọi: [`GraphPlanner.isConfirmed`](#graphplannerisconfirmed).*

```java 84
Optional<Boolean> used(DatabaseTable table, ForeignKey link) {
    Mapping past = mappings.get(table.name());
    if (past == null) {
        return Optional.empty();
    }
    if (isKey(table, link.columns())) {
        return Optional.of(isExtension(table) && mainLabel(table).equals(mainLabel(tables.get(link.target()))));
    }
    if (rule(table, link).isPresent()) {
        return Optional.of(true);
    }
    boolean keptAsProperty =
            past.vertices().stream().anyMatch(rule -> rule.fields().values().containsAll(link.columns()));
    return keptAsProperty ? Optional.of(false) : Optional.empty();
}
```

- **Dòng 92.** [`PastImports.rule`](#pastimportsrule): Quy tắc mà lần trước mối nối này đã sinh ra.
- **Dòng 97.** Ba câu trả lời khác nhau: đã chọn, đã bỏ, hoặc chưa ai quyết định vì lần trước chưa có cột này.

### `PastImports.addedByUser`

Những mối nối lần trước người dùng tự thêm, mà nguồn không khai báo và máy cũng không thấy.

*Ai gọi: [`GraphPlanner.usableLinks`](#graphplannerusablelinks).*

```java 101
List<ForeignKey> addedByUser(DatabaseTable table, List<ForeignKey> known) {
    Predicate<List<String>> isNew = columns -> !isKey(table, columns)
            && known.stream().noneMatch(link -> link.columns().equals(columns));
    return rules(table).stream()
            .flatMap(rule -> {
                Optional<EdgeLabel> label = edgeLabel(rule.label());
                if (label.isEmpty()) {
                    return Stream.empty();
                }
                return Stream.of(
                                isNew.test(rule.source())
                                        ? link(
                                                table,
                                                rule.source(),
                                                label.get().sourceLabel())
                                        : Optional.<ForeignKey>empty(),
                                isNew.test(rule.target())
                                        ? link(
                                                table,
                                                rule.target(),
                                                label.get().targetLabel())
                                        : Optional.<ForeignKey>empty())
                        .flatMap(Optional::stream);
            })
            .toList();
}
```

- **Dòng 110.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 123.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.

### `PastImports.link`

*Ai gọi: [`PastImports.addedByUser`](#pastimportsaddedbyuser).*

```java 128
private Optional<ForeignKey> link(DatabaseTable table, List<String> columns, String targetLabel) {
    Name owner = owners.get(targetLabel);
    if (owner == null) {
        return Optional.empty();
    }
    List<String> key = tables.get(owner).primaryKey();
    boolean stillThere = table.columns().stream()
            .map(DatabaseTable.Column::name)
            .toList()
            .containsAll(columns);
    return stillThere && key.size() == columns.size()
            ? Optional.of(new ForeignKey(columns, owner, key))
            : Optional.empty();
}
```

### `PastImports.edgeLabel`

*Ai gọi: [`PastImports.addedByUser`](#pastimportsaddedbyuser).*

```java 143
Optional<EdgeLabel> edgeLabel(String name) {
    return schema.edgeLabels().stream()
            .filter(label -> label.name().equals(name))
            .findFirst();
}
```

- **Dòng 144.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `PastImports.isExtension`

Khóa của bảng này cũng là khóa của bảng khác, và lần trước cả hai cùng ghi vào một loại đỉnh.

*Ai gọi: [`PastImports`](#pastimports-tạo), [`PastImports.use`](#pastimportsuse), [`PastImports.used`](#pastimportsused).*

```java 150
private boolean isExtension(DatabaseTable table) {
    return table.foreignKeys().stream()
            .filter(link -> !link.target().equals(table.name())
                    && isKey(table, link.columns())
                    && tables.containsKey(link.target()))
            .anyMatch(link ->
                    mainLabel(table).isPresent() && mainLabel(table).equals(mainLabel(tables.get(link.target()))));
}
```

### `PastImports.mainLabel`

Loại đỉnh mà mỗi dòng của bảng này được ghi vào, nếu loại ấy còn trong đồ thị và vẫn phân biệt các đỉnh bằng khóa của bảng.

*Ai gọi: [`PastImports`](#pastimports-tạo), [`PastImports.vertexLabel`](#pastimportsvertexlabel), [`PastImports.used`](#pastimportsused), [`PastImports.isExtension`](#pastimportsisextension).*

```java 163
private Optional<String> mainLabel(DatabaseTable table) {
    Mapping past = mappings.get(table.name());
    if (past == null || past.vertices().isEmpty() || pairRule(table).isPresent()) {
        return Optional.empty();
    }
    String label = past.vertices().getFirst().label();
    return schema.vertexLabels().stream()
            .filter(known -> known.name().equals(label)
                    && known.primaryKeys().size() == table.primaryKey().size())
            .map(VertexLabel::name)
            .findFirst();
}
```

- **Dòng 169.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.

### `PastImports.rules`

*Ai gọi: [`PastImports.pairRule`](#pastimportspairrule), [`PastImports.rule`](#pastimportsrule), [`PastImports.addedByUser`](#pastimportsaddedbyuser).*

```java 176
private List<EdgeRule> rules(DatabaseTable table) {
    Mapping past = mappings.get(table.name());
    return past == null ? List.of() : past.edges();
}
```

### `PastImports.isKey`

*Ai gọi: [`PastImports.pairRule`](#pastimportspairrule), [`PastImports.used`](#pastimportsused), [`PastImports.addedByUser`](#pastimportsaddedbyuser), [`PastImports.isExtension`](#pastimportsisextension).*

```java 181
private static boolean isKey(DatabaseTable table, List<String> columns) {
    return !columns.isEmpty()
            && columns.size() == table.primaryKey().size()
            && new HashSet<>(columns).equals(new HashSet<>(table.primaryKey()));
}
```

## `PlanWriter.java`

*Lớp, 474 dòng, `ingest/relational/domain/PlanWriter.java`.*

Đổi phương án đã duyệt thành câu lệnh khai báo cấu trúc và một ánh xạ nhập cho từng bảng.

Mỗi khóa ngoại được ghi thành hai thứ: đỉnh ở đầu kia, chỉ có khóa, rồi mới tới cạnh. Nhờ vậy các bảng nhập theo thứ tự nào cũng được, kể cả hai bảng trỏ vòng tới nhau; bảng kia nhập tới thì điền nốt phần còn thiếu của đỉnh.

Biến phương án thành hai thứ máy làm được: một đoạn lệnh khai schema, và một [`Mapping`](nap.md#mappingjava) cho mỗi bảng.

Mẹo quan trọng nhất: mỗi khóa ngoại được ghi thành **đỉnh trống ở đầu kia, rồi mới tới cạnh**. Bảng `nhan_vien` nhập trước bảng `phong` thì đỉnh phòng "P01" đã có mặt, chỉ có mã. Lát sau bảng `phong` điền nốt tên. Nhờ vậy không cần lo thứ tự nhập, kể cả khi hai bảng trỏ vòng vào nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DatabaseTable`](noi-nguon.md#databasetablejava), [`DatabaseTable.Column`](noi-nguon.md#databasetablejava), [`DatabaseTable.Name`](noi-nguon.md#databasetablejava), [`Mapping`](nap.md#mappingjava), [`Mapping.EdgeRule`](nap.md#mappingjava), [`Mapping.Existing`](nap.md#mappingjava), [`Mapping.VertexRule`](nap.md#mappingjava), [`DatabasePlan.Field`](#databaseplanjava), [`DatabasePlan.Link`](#databaseplanjava), [`DatabasePlan.TablePlan`](#databaseplanjava), [`DatabasePlan.Use`](#databaseplanjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`PropertyKey.Cardinality`](../schema/kieu.md#propertykeyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`PropertyKey.WriteType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 44
public final class PlanWriter {
```

- **Dòng 57.** `plan`: [`DatabasePlan`](#databaseplanjava). Mỗi bảng của cơ sở dữ liệu, hoặc mỗi file của một bộ file, trở thành gì trong đồ thị.
- **Dòng 58.** `tables`: bảng tra từ khóa ra giá trị.
- **Dòng 59.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `PlanWriter.Result`

- `script`: câu lệnh khai báo cấu trúc, chạy lại lần nữa cũng không sao
- `mappings`: ánh xạ của từng bảng, bảng thành đỉnh đứng trước

```java 49
public record Result(String script, Map<Name, Mapping> mappings) {}
```

### `PlanWriter.PlannedVertex`

- `keys`: tên thuộc tính ứng với từng cột khóa chính
- `taken`: mọi tên thuộc tính loại này đã dùng

```java 55
private record PlannedVertex(String label, List<String> keys, Set<String> taken) {}
```

### `PlanWriter (tạo)`

*Ai gọi: [`PlanWriter.write`](#planwriterwrite).*

```java 69
private PlanWriter(DatabasePlan plan, List<DatabaseTable> tables, Schema schema) {
    this.plan = plan;
    this.tables = tables.stream().collect(Collectors.toMap(DatabaseTable::name, Function.identity()));
    this.schema = schema;
    schema.properties()
            .forEach(key -> properties.put(
                    key.name(),
                    key.cardinality() == Cardinality.SINGLE && key.writeType() == WriteType.OLTP
                            ? key.dataType()
                            : null));
}
```

### `PlanWriter.write`

*Ai gọi: [`GraphBuilder.build`](#graphbuilderbuild). Kiểm thử gọi thẳng: `FileTablesTest`, `GraphPlannerTest`, `RelationalImportTest`.*

```java 81
public static Result write(DatabasePlan plan, List<DatabaseTable> tables, Schema schema) {
    return new PlanWriter(plan, tables, schema).write();
}
```

### `PlanWriter.write (2)`

*Ai gọi: [`PlanWriter.write`](#planwriterwrite).*

```java 85
private Result write() {
    // Loại được nhiều bảng trỏ tới nhất là nhân vật chính, đứng đầu thì màn hình nào mở ra cũng thấy nó trước.
    List<TablePlan> vertices = plan.tables().stream()
            .filter(table -> table.use() == Use.VERTEX)
            .sorted(Comparator.comparingLong(this::pointedTo).reversed())
            .toList();
    List<TablePlan> joins =
            plan.tables().stream().filter(table -> table.use() == Use.EDGE).toList();
    check(!vertices.isEmpty(), "Chưa có bảng nào được chọn làm đối tượng");
    Map<Name, Map<String, String>> fields = new HashMap<>();
    for (TablePlan table : vertices) {
        fields.put(table.name(), declareVertex(table));
    }
    Map<Name, Mapping> mappings = new LinkedHashMap<>();
    for (TablePlan table : vertices) {
        mappings.put(
                table.name(),
                mapVertex(
                        table,
                        kinds.get(table.name()),
                        real(table).primaryKey(),
                        fields.get(table.name()),
                        links(table)));
    }
    for (TablePlan table : plan.tables().stream()
            .filter(table -> table.use() == Use.EXTEND)
            .toList()) {
        mappings.put(table.name(), mapExtension(table));
    }
    for (TablePlan table : joins) {
        mappings.put(table.name(), mapEdge(table));
    }
    return new Result(script.toString(), mappings);
}
```

- **Dòng 89.** `sorted(Comparator.comparingLong(this::pointedTo).reversed())`: Loại được trỏ tới nhiều nhất được khai trước, nên đứng đầu mọi danh sách trên màn hình. `reversed` của `Comparator`: đảo chiều sắp. `comparingLong` của `Comparator`: sắp theo một số nguyên lớn của phần tử.
- **Dòng 93.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 96.** [`PlanWriter.declareVertex`](#planwriterdeclarevertex): Khai báo một loại đỉnh.
- **Dòng 107.** [`PlanWriter.links`](#planwriterlinks): Những mối nối được giữ và có bảng ở đầu kia được nhập, sau khi đã đối chiếu với khóa ngoại thật.
- **Dòng 112.** [`PlanWriter.mapExtension`](#planwritermapextension): Thêm thông tin vào đỉnh của bảng kia.

### `PlanWriter.pointedTo`

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2).*

```java 120
private long pointedTo(TablePlan target) {
    return plan.tables().stream()
            .filter(table -> table.use() != Use.SKIP)
            .flatMap(TablePlan::used)
            .filter(link -> link.target().equals(target.name()))
            .count();
}
```

### `PlanWriter.declareVertex`

Khai báo một loại đỉnh. Trả về tên thuộc tính → tên cột, gồm cả khóa.

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2).*

```java 129
private Map<String, String> declareVertex(TablePlan table) {
    DatabaseTable real = real(table);
    String label = label(table.label(), "Bảng '%s' chưa có tên loại đỉnh", table.name());
    check(
            kinds.values().stream().noneMatch(kind -> kind.label().equals(label)),
            "Hai bảng cùng thành loại đỉnh '%s', hãy đặt tên khác",
            label);
    check(
            GraphPlanner.keyed(real),
            "Bảng '%s' không có khóa chính nên không phân biệt được các dòng",
            table.name());
    Optional<VertexLabel> old = schema.vertexLabels().stream()
            .filter(one -> one.name().equals(label))
            .findFirst();
    check(
            old.isEmpty() || GraphPlanner.sameKey(old.get(), real),
            "Đồ thị đã có loại đỉnh '%s' dùng khóa khác, hãy đặt tên khác",
            label);

    Set<String> taken = new HashSet<>();
    List<String> keys = old.map(VertexLabel::primaryKeys)
            .orElseGet(() -> real.primaryKey().stream()
                    .map(column -> property(column, keyType(type(real, column)), label, taken))
                    .toList());
    taken.addAll(keys);
    kinds.put(table.name(), new PlannedVertex(label, keys, taken));
    Map<String, String> fields = fields(table, real, label, taken, links(table), real.primaryKey());
    List<String> display = fields.entrySet().stream()
            .filter(field -> field.getValue().equals(table.display()))
            .map(Map.Entry::getKey)
            .toList();
    for (int i = 0; i < keys.size(); i++) {
        fields.put(keys.get(i), real.primaryKey().get(i));
    }

    List<String> others =
            fields.keySet().stream().filter(name -> !keys.contains(name)).toList();
    if (old.isPresent()) {
        append("vertexLabel", old.get(), others);
    } else {
        script.append("schema.vertexLabel(")
                .append(quote(label))
                .append(").usePrimaryKeyId()")
                .append(call("primaryKeys", keys))
                .append(call("properties", List.copyOf(fields.keySet())))
                .append(call("nullableKeys", others))
                .append(call("displayFields", display.isEmpty() ? keys : display))
                .append(".create()\n");
    }
    return fields;
}
```

- **Dòng 137.** [`GraphPlanner.keyed`](#graphplannerkeyed): Có khóa chính, và khóa ấy làm được khóa của đỉnh.
- **Dòng 140.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 143.** `check(`: Đồ thị đã có loại `nguoi` dùng khóa `cccd`, còn bảng này dùng khóa `ma`. Trộn vào thì một người thành hai đỉnh, nên từ chối.
- **Dòng 144.** [`GraphPlanner.sameKey`](#graphplannersamekey): Loại đỉnh đã có phân biệt các đỉnh bằng đúng những cột này, nên nhập thêm vào nó được.
- **Dòng 151.** [`PlanWriter.property`](#planwriterproperty): Thuộc tính cho một cột. [`PlanWriter.keyType`](#planwriterkeytype): Số lẻ làm khóa thì hai cách viết của cùng một số có thể ra hai đỉnh, nên giữ nguyên dạng chữ.
- **Dòng 155.** [`PlanWriter.fields`](#planwriterfields): Những cột thành thuộc tính: tên thuộc tính → tên cột.
- **Dòng 167.** [`PlanWriter.append`](#planwriterappend): Thêm vào loại đã có những thuộc tính nó chưa có.
- **Dòng 174.** `call("nullableKeys", others)`: Mọi thuộc tính ngoài khóa đều cho phép trống. Đỉnh trống tạo từ khóa ngoại chỉ có khóa, bắt buộc thứ khác thì không tạo được.
- **Dòng 176.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `PlanWriter.mapExtension`

Thêm thông tin vào đỉnh của bảng kia. Các mối nối còn lại cũng đi từ đỉnh ấy.

Bảng `suc_khoe(ma_nguoi, nhom_mau)`: không tạo loại đỉnh mới, chỉ thêm thuộc tính `nhom_mau` vào loại `nguoi`.

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2).*

```java 182
private Mapping mapExtension(TablePlan table) {
    DatabaseTable real = real(table);
    List<Link> links = links(table);
    Link identity = links.stream()
            .filter(link -> new HashSet<>(link.columns()).equals(new HashSet<>(real.primaryKey())))
            .findFirst()
            .orElseThrow(() -> bad(
                    "Bảng '%s' chỉ ghi thêm thông tin cho bảng khác, mà bảng ấy không được nhập làm đối tượng",
                    table.name()));
    PlannedVertex kind = kinds.get(identity.target());
    Map<String, String> fields = fields(table, real, kind.label(), kind.taken(), links, real.primaryKey());
    List<String> added = List.copyOf(fields.keySet());
    Optional<VertexLabel> old = schema.vertexLabels().stream()
            .filter(one -> one.name().equals(kind.label()))
            .findFirst();
    if (old.isPresent()) {
        append("vertexLabel", old.get(), added);
    } else if (!added.isEmpty()) {
        append("vertexLabel", kind.label(), added);
    }
    for (int i = 0; i < kind.keys().size(); i++) {
        fields.put(kind.keys().get(i), identity.columns().get(i));
    }
    return mapVertex(
            table,
            kind,
            identity.columns(),
            fields,
            links.stream().filter(link -> link != identity).toList());
}
```

### `PlanWriter.mapVertex`

- `key`: các cột ghi khóa của đỉnh, theo thứ tự khóa của loại đỉnh

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2), [`PlanWriter.mapExtension`](#planwritermapextension).*

```java 214
private Mapping mapVertex(
        TablePlan table, PlannedVertex kind, List<String> key, Map<String, String> fields, List<Link> links) {
    List<VertexRule> vertices = new ArrayList<>(List.of(rule(kind.label(), fields)));
    List<EdgeRule> relations = new ArrayList<>();
    for (Link link : links) {
        PlannedVertex target = kinds.get(link.target());
        String label = label(link.label(), "Mối nối từ bảng '%s' chưa có tên quan hệ", table.name());
        declareEdge(label, link.inward() ? target : kind, link.inward() ? kind : target, List.of(), List.of());
        vertices.add(end(target, link));
        relations.add(new EdgeRule(
                label,
                link.inward() ? link.columns() : key,
                link.inward() ? key : link.columns(),
                Map.of(),
                Existing.MERGE,
                null));
    }
    return mapping(vertices, relations);
}
```

- **Dòng 222.** [`PlanWriter.end`](#planwriterend): Đỉnh ở đầu kia của khóa ngoại, chỉ có khóa.
- **Dòng 225.** `link.inward() ? link.columns() : key`: "An là quản lý của Bình": cột nằm ở dòng của Bình nhưng cạnh đi từ An. Đổi hai đầu.

### `PlanWriter.mapEdge`

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2).*

```java 234
private Mapping mapEdge(TablePlan table) {
    DatabaseTable real = real(table);
    String label = label(table.label(), "Bảng '%s' chưa có tên quan hệ", table.name());
    List<Link> ends = links(table);
    check(
            ends.size() == 2,
            "Bảng '%s' thành quan hệ thì phải nối đúng hai bảng, và cả hai đều được nhập",
            table.name());
    Link from = ends.getFirst();
    Link to = ends.getLast();
    Set<String> taken = new HashSet<>();
    // Khóa chính còn cột nào ngoài hai đầu thì một cặp có thể nối với nhau nhiều lần, phân biệt bằng cột đó.
    List<String> extra = real.primaryKey().stream()
            .filter(column ->
                    !from.columns().contains(column) && !to.columns().contains(column))
            .toList();
    List<String> keys = extra.stream()
            .map(column -> property(column, keyType(type(real, column)), label, taken))
            .toList();
    Map<String, String> fields = fields(table, real, label, taken, ends, extra);
    List<String> others = List.copyOf(fields.keySet());
    for (int i = 0; i < keys.size(); i++) {
        fields.put(keys.get(i), extra.get(i));
    }
    PlannedVertex source = kinds.get(from.target());
    PlannedVertex target = kinds.get(to.target());
    declareEdge(label, source, target, keys, others);
    return mapping(
            List.of(end(source, from), end(target, to)),
            List.of(new EdgeRule(label, from.columns(), to.columns(), fields, Existing.MERGE, null)));
}
```

- **Dòng 246.** `List<String> extra = real.primaryKey().stream()`: Bảng `diem(sinh_vien, mon, hoc_ky)`: một cặp có nhiều dòng, phân biệt bằng học kỳ. Phần dư của khóa chính thành khóa phân biệt cạnh.

### `PlanWriter.declareEdge`

*Ai gọi: [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 266
private void declareEdge(
        String label, PlannedVertex source, PlannedVertex target, List<String> keys, List<String> others) {
    String ends = source.label() + "\n" + target.label();
    check(edges.putIfAbsent(label, ends) == null, "Hai mối nối cùng tên '%s', hãy đặt tên khác nhau", label);
    Optional<EdgeLabel> old = schema.edgeLabels().stream()
            .filter(one -> one.name().equals(label))
            .findFirst();
    if (old.isPresent()) {
        EdgeLabel known = old.get();
        check(
                known.edgelabelType() == EdgeLabel.Type.NORMAL
                        && ends.equals(known.sourceLabel() + "\n" + known.targetLabel())
                        && known.sortKeys().equals(keys),
                "Đồ thị đã có loại cạnh '%s' nối kiểu khác, hãy đặt tên khác",
                label);
        append("edgeLabel", known, others);
        return;
    }
    List<String> all = new ArrayList<>(keys);
    all.addAll(others);
    script.append("schema.edgeLabel(")
            .append(quote(label))
            .append(')')
            .append(call("link", List.of(source.label(), target.label())))
            .append(keys.isEmpty() ? "" : ".multiTimes()")
            .append(call("sortKeys", keys))
            .append(call("properties", all))
            .append(call("nullableKeys", others))
            .append(".create()\n");
}
```

- **Dòng 270.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 290.** `keys.isEmpty() ? "" : ".multiTimes()"`: Có khóa phân biệt thì một cặp đỉnh được nối nhiều lần.

### `PlanWriter.append`

Thêm vào loại đã có những thuộc tính nó chưa có.

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.declareEdge`](#planwriterdeclareedge).*

```java 298
private void append(String what, Label label, List<String> names) {
    List<String> missing =
            names.stream().filter(name -> label.property(name).isEmpty()).toList();
    if (!missing.isEmpty()) {
        append(what, label.name(), missing);
    }
}
```

### `PlanWriter.append (2)`

*Ai gọi: [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.append`](#planwriterappend).*

```java 306
private void append(String what, String label, List<String> missing) {
    script.append("schema.")
            .append(what)
            .append('(')
            .append(quote(label))
            .append(')')
            .append(call("properties", missing))
            .append(call("nullableKeys", missing))
            .append(".append()\n");
}
```

### `PlanWriter.end`

Đỉnh ở đầu kia của khóa ngoại, chỉ có khóa.

*Ai gọi: [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 318
private static VertexRule end(PlannedVertex kind, Link link) {
    Map<String, String> fields = new LinkedHashMap<>();
    for (int i = 0; i < kind.keys().size(); i++) {
        fields.put(kind.keys().get(i), link.columns().get(i));
    }
    return rule(kind.label(), fields);
}
```

### `PlanWriter.rule`

*Ai gọi: [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.end`](#planwriterend).*

```java 326
private static VertexRule rule(String label, Map<String, String> fields) {
    return new VertexRule(label, null, fields, Existing.MERGE, null);
}
```

### `PlanWriter.mapping`

*Ai gọi: [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 330
private static Mapping mapping(List<VertexRule> vertices, List<EdgeRule> edges) {
    return new Mapping(vertices, edges, null, null, false, null, null, null);
}
```

### `PlanWriter.fields`

Những cột thành thuộc tính: tên thuộc tính → tên cột. Bỏ cột đã thành quan hệ và những cột trong `apart`.

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 337
private Map<String, String> fields(
        TablePlan table,
        DatabaseTable real,
        String label,
        Set<String> taken,
        List<Link> links,
        List<String> apart) {
    Map<String, String> fields = new LinkedHashMap<>();
    for (Field field : table.fields()) {
        String column = field.column();
        if (!field.use()
                || apart.contains(column)
                || links.stream().anyMatch(link -> link.columns().contains(column))) {
            continue;
        }
        DataType type = kept(column(real, column), label);
        if (type != null) {
            fields.put(property(column, type, label, taken), column);
        }
    }
    return fields;
}
```

- **Dòng 352.** [`PlanWriter.kept`](#planwriterkept): Loại đã có thuộc tính này thì giữ kiểu cũ nếu cột vẫn viết được theo kiểu ấy; vài ô viết sai sẽ được báo là dòng hỏng.

### `PlanWriter.links`

Những mối nối được giữ và có bảng ở đầu kia được nhập, sau khi đã đối chiếu với khóa ngoại thật.

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2), [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 361
private List<Link> links(TablePlan table) {
    DatabaseTable real = real(table);
    return table.used()
            .filter(link -> plan.of(link.target())
                    .filter(target -> target.use() == Use.VERTEX)
                    .isPresent())
            .peek(link -> {
                DatabaseTable target = real(plan.of(link.target()).orElseThrow());
                check(
                        link.columns().size() == target.primaryKey().size()
                                && link.columns().stream().allMatch(column -> type(real, column) != null),
                        "Mối nối từ bảng '%s' tới bảng '%s' không khớp với khóa của chúng",
                        real.name(),
                        target.name());
            })
            .toList();
}
```

- **Dòng 367.** `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó.

### `PlanWriter.property`

Thuộc tính cho một cột. Thuộc tính dùng chung cho cả đồ thị, nên tên đã dùng cho kiểu khác thì thêm tên loại vào sau.

- `taken`: những tên đã dùng trong cùng loại này

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapEdge`](#planwritermapedge), [`PlanWriter.fields`](#planwriterfields).*

```java 385
private String property(String column, DataType type, String owner, Set<String> taken) {
    for (int turn = 0; ; turn++) {
        String name = GraphPlanner.propertyName(column, owner, turn);
        if (taken.contains(name)) {
            continue;
        }
        if (!properties.containsKey(name)) {
            properties.put(name, type);
            script.append("schema.propertyKey(")
                    .append(quote(name))
                    .append(").")
                    .append(
                            type == DataType.UUID
                                    ? "asUUID"
                                    : "as" + type.name().charAt(0)
                                            + type.name().substring(1).toLowerCase(Locale.ROOT))
                    .append("().create()\n");
        } else if (properties.get(name) != type && properties.get(name) != DataType.TEXT) {
            continue;
        }
        taken.add(name);
        return name;
    }
}
```

- **Dòng 387.** [`GraphPlanner.propertyName`](#graphplannerpropertyname): Tên thuộc tính cho một cột.
- **Dòng 402.** Tên đã có mà khác kiểu thì thử tên khác. Riêng kiểu chữ thì nhận được mọi thứ nên dùng luôn.

### `PlanWriter.keyType`

Số lẻ làm khóa thì hai cách viết của cùng một số có thể ra hai đỉnh, nên giữ nguyên dạng chữ.

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 411
private static DataType keyType(DataType type) {
    return type == DataType.DOUBLE ? DataType.TEXT : type;
}
```

### `PlanWriter.real`

*Ai gọi: [`PlanWriter.write`](#planwriterwrite-2), [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapExtension`](#planwritermapextension), [`PlanWriter.mapEdge`](#planwritermapedge), [`PlanWriter.links`](#planwriterlinks).*

```java 415
private DatabaseTable real(TablePlan table) {
    DatabaseTable real = tables.get(table.name());
    if (real == null) {
        throw bad("Cơ sở dữ liệu không còn bảng '%s', hãy đề xuất lại", table.name());
    }
    return real;
}
```

### `PlanWriter.kept`

Loại đã có thuộc tính này thì giữ kiểu cũ nếu cột vẫn viết được theo kiểu ấy; vài ô viết sai sẽ được báo là dòng hỏng.

*Ai gọi: [`PlanWriter.fields`](#planwriterfields).*

```java 427
private DataType kept(Column column, String label) {
    if (column == null) {
        return null;
    }
    String name = GraphPlanner.propertyName(column.name(), label, 0);
    boolean known = Stream.concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
            .anyMatch(one -> one.name().equals(label) && one.property(name).isPresent());
    DataType old = known ? properties.get(name) : null;
    return old != null && column.nearly().contains(widest(old)) ? old : column.type();
}
```

- **Dòng 435.** Lần trước cột này là số. Lần này nửa số ô vẫn là số thì giữ là số.

### `PlanWriter.widest`

Khi đoán kiểu của cột, số nguyên luôn được tính là LONG và số thực luôn là DOUBLE.

*Ai gọi: [`PlanWriter.kept`](#planwriterkept).*

```java 439
private static DataType widest(DataType type) {
    return switch (type) {
        case INT -> DataType.LONG;
        case FLOAT -> DataType.DOUBLE;
        default -> type;
    };
}
```

### `PlanWriter.type`

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapEdge`](#planwritermapedge), [`PlanWriter.links`](#planwriterlinks).*

```java 447
private static DataType type(DatabaseTable table, String name) {
    Column column = column(table, name);
    return column == null ? null : column.type();
}
```

### `PlanWriter.column`

*Ai gọi: [`PlanWriter.fields`](#planwriterfields), [`PlanWriter.type`](#planwritertype).*

```java 452
private static Column column(DatabaseTable table, String name) {
    return table.columns().stream()
            .filter(one -> one.name().equals(name))
            .findFirst()
            .orElse(null);
}
```

### `PlanWriter.label`

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.mapVertex`](#planwritermapvertex), [`PlanWriter.mapEdge`](#planwritermapedge).*

```java 459
private static String label(String text, String missing, Name table) {
    String label = GraphNaming.clean(text);
    check(!label.isEmpty(), missing, table);
    return label;
}
```

- **Dòng 460.** [`GraphNaming.clean`](#graphnamingclean): Bỏ những dấu mà đồ thị không nhận.

### `PlanWriter.call`

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.declareEdge`](#planwriterdeclareedge), [`PlanWriter.append`](#planwriterappend-2).*

```java 465
private static String call(String name, List<String> args) {
    return args.isEmpty()
            ? ""
            : args.stream().map(PlanWriter::quote).collect(Collectors.joining(", ", "." + name + "(", ")"));
}
```

- **Dòng 468.** `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `PlanWriter.quote`

*Ai gọi: [`PlanWriter.declareVertex`](#planwriterdeclarevertex), [`PlanWriter.declareEdge`](#planwriterdeclareedge), [`PlanWriter.append`](#planwriterappend-2), [`PlanWriter.property`](#planwriterproperty), [`PlanWriter.call`](#planwritercall).*

```java 471
private static String quote(String text) {
    return "'" + text.replace("\\", "\\\\").replace("'", "\\'") + "'";
}
```

- **Dòng 472.** `text.replace("\\", "\\\\").replace("'", "\\'")`: Tên bảng `O'Brien` không được làm gãy câu lệnh. Đây là cách chống chèn lệnh (*injection*).

### `PlanWriter.plan`

```java 57
private final DatabasePlan plan;
```

### `PlanWriter.tables`

```java 58
private final Map<Name, DatabaseTable> tables;
```

### `PlanWriter.schema`

```java 59
private final Schema schema;
```

### `PlanWriter.properties`

```java 61
private final Map<String, DataType> properties = new HashMap<>();
```

### `PlanWriter.kinds`

```java 63
private final Map<Name, PlannedVertex> kinds = new LinkedHashMap<>();
```

### `PlanWriter.edges`

```java 65
private final Map<String, String> edges = new HashMap<>();
```

### `PlanWriter.script`

```java 67
private final StringBuilder script = new StringBuilder();
```

- **Dòng 67.** `private final StringBuilder script = new StringBuilder();`: Gom các câu lệnh khai cấu trúc. Cuối cùng chạy một lần bằng đúng bộ chạy lệnh mà người dùng gõ tay vẫn dùng, xem [`SchemaScript`](../schema/kich-ban.md#schemascriptjava).

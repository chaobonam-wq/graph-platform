# Việc nhập và lịch chạy

Thuộc module [`ingest`](../ingest.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ImportController.java`](#importcontrollerjava) | Controller | Các việc nhập của một đồ thị. |
| [`ImportRunner.java`](#importrunnerjava) | Bean | Chạy một lần nhập trong hàng đợi tác vụ nền. |
| [`ImportRunService.java`](#importrunservicejava) | Service | Cho việc nhập chạy và dừng, xem lại các lần chạy. |
| [`ImportScheduler.java`](#importschedulerjava) | Bean | Cho chạy những việc nhập tới giờ hẹn, với quyền của người lưu lịch. |
| [`ImportService.java`](#importservicejava) | Service | Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy. |
| [`LiveImports.java`](#liveimportsjava) | Bean | Những việc nhập chạy suốt. |
| [`ImportJob.java`](#importjobjava) | Dòng của bảng SQL | Một việc nhập: đọc nguồn nào, thành đỉnh và cạnh gì, khi nào chạy. |
| [`ImportRun.java`](#importrunjava) | Dòng của bảng SQL | Một lần chạy của một việc nhập. |
| [`ImportJobRepository.java`](#importjobrepositoryjava) | Repository | Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần. |
| [`ImportRunRepository.java`](#importrunrepositoryjava) | Repository | Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong. |

## `ImportController.java`

*Controller, 206 dòng, `ingest/job/web/ImportController.java`.*

Các việc nhập của một đồ thị.

**Mượn từ thư viện**

- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Spring MVC: `ResponseEntity` (câu trả lời kèm mã và phần đầu), `StreamingResponseBody` (gửi file lớn dần dần, không giữ hết trong bộ nhớ).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`ImportRunService`](#importrunservicejava), [`ImportService`](#importservicejava), [`ImportService.Form`](#importservicejava), [`ImportJob`](#importjobjava), [`ImportRun`](#importrunjava), [`ErrorFile`](nap.md#errorfilejava), [`Mapping`](nap.md#mappingjava), [`CsvDownload`](nguon-khai-bao.md#csvdownloadjava), [`SourceRowView`](nguon-khai-bao.md#sourcerowviewjava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 44
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ImportController {
    private static final int ERRORS_SHOWN = 100;

    private final ImportService imports;
    private final ImportRunService runs;
    private final DatasourceService datasources;
    private final GraphCatalog graphs;

    ImportController(ImportService imports, ImportRunService runs, DatasourceService datasources, GraphCatalog graphs) {
        this.imports = imports;
        this.runs = runs;
        this.datasources = datasources;
        this.graphs = graphs;
    }
```

- **Dòng 44.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 45.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 47.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 49.** `imports`: [`ImportService`](#importservicejava). Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 50.** `runs`: [`ImportRunService`](#importrunservicejava). Cho việc nhập chạy và dừng, xem lại các lần chạy.
- **Dòng 51.** `datasources`: [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu.
- **Dòng 52.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 54.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 55.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ImportController.RunForm`

```java 61
record RunForm(boolean resume) {}
```

- **Dòng 61.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `ImportController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/imports`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 63
@Allow.GraphWriter
@GetMapping("/imports")
Object page(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String query,
        Paging paging) {
    Graph found = graphs.get(space, graph);
    Map<Long, ImportRun> latest = runs.latest(found);
    Map<Long, Datasource> sources =
            datasources.list(space).stream().collect(Collectors.toMap(Datasource::id, Function.identity()));
    return Page.cut(Names.search(imports.list(found), query, ImportJob::name), paging)
            .map(job -> view(found, job, sources.get(job.datasourceId()), latest.get(job.id())));
}
```

- **Dòng 63.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 64.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/imports`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 66.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 68.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 71.** [`ImportRunService.latest`](#importrunservicelatest): Lần chạy gần nhất của từng việc.
- **Dòng 73.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 74.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.
- **Dòng 75.** `sources.get(job.datasourceId())`: Lấy tất cả nguồn một lần rồi tra trong bảng, thay vì hỏi SQL cho từng việc. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `ImportController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 78
@Allow.GraphWriter
@GetMapping("/imports/{id}")
Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph found = graphs.get(space, graph);
    return full(found, imports.get(found, id));
}
```

- **Dòng 78.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 79.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/imports/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `ImportController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 85
@Audit("Tạo việc nhập dữ liệu")
@Allow.GraphWriter
@PostMapping("/imports")
Object create(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    Graph found = graphs.get(space, graph);
    about(form.name());
    return full(found, imports.save(found, null, form));
}
```

- **Dòng 85.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo việc nhập dữ liệu".
- **Dòng 86.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 87.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/imports`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 88.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `ImportController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 94
@Audit("Sửa việc nhập dữ liệu")
@Allow.GraphWriter
@PutMapping("/imports/{id}")
Object update(
        @PathVariable String space, @PathVariable String graph, @PathVariable long id, @RequestBody Form form) {
    Graph found = graphs.get(space, graph);
    about(form.name());
    return full(found, imports.save(found, id, form));
}
```

- **Dòng 94.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa việc nhập dữ liệu".
- **Dòng 95.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 96.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/imports/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `ImportController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 104
@Audit("Xóa việc nhập dữ liệu")
@Allow.GraphWriter
@DeleteMapping("/imports/{id}")
void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    imports.delete(named(space, graph, id), id);
}
```

- **Dòng 104.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa việc nhập dữ liệu".
- **Dòng 105.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 106.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/imports/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 108.** [`ImportController.named`](#importcontrollernamed): Đồ thị chứa việc nhập này.

### `ImportController.run`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}/run`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 111
@Audit("Chạy việc nhập dữ liệu")
@Allow.GraphWriter
@PostMapping("/imports/{id}/run")
Object run(
        @PathVariable String space, @PathVariable String graph, @PathVariable long id, @RequestBody RunForm form) {
    return view(runs.start(named(space, graph, id), id, form.resume()));
}
```

- **Dòng 111.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy việc nhập dữ liệu".
- **Dòng 112.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 113.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/imports/{id}/run`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 116.** [`ImportRunService.start`](#importrunservicestart): Chạy với quyền của người hiện tại.

### `ImportController.stop`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}/stop`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 119
@Audit("Dừng việc nhập dữ liệu")
@Allow.GraphWriter
@PostMapping("/imports/{id}/stop")
void stop(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    runs.stop(named(space, graph, id), id);
}
```

- **Dòng 119.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dừng việc nhập dữ liệu".
- **Dòng 120.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 121.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/imports/{id}/stop`, tính tiếp từ địa chỉ gốc của controller.

### `ImportController.named`

Đồ thị chứa việc nhập này. Tên việc nhập được đưa vào nhật ký.

*Ai gọi: [`ImportController.delete`](#importcontrollerdelete), [`ImportController.run`](#importcontrollerrun), [`ImportController.stop`](#importcontrollerstop).*

```java 127
private Graph named(String space, String graph, long id) {
    Graph found = graphs.get(space, graph);
    about(imports.get(found, id).name());
    return found;
}
```

- **Dòng 129.** `about(imports.get(found, id).name());`: Địa chỉ chỉ có số 17. Nhật ký cần tên mà người đọc hiểu.

### `ImportController.runs`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}/runs`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 133
@Allow.GraphWriter
@GetMapping("/imports/{id}/runs")
Object runs(@PathVariable String space, @PathVariable String graph, @PathVariable long id, Paging paging) {
    return Page.cut(runs.list(imports.get(graphs.get(space, graph), id)), paging)
            .map(ImportController::view);
}
```

- **Dòng 133.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 134.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/imports/{id}/runs`, tính tiếp từ địa chỉ gốc của controller.

### `ImportController.errors`

Vài dòng hỏng đầu tiên của một lần chạy.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}/runs/{run}/errors`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 141
@Allow.GraphWriter
@GetMapping("/imports/{id}/runs/{run}/errors")
Object errors(
        @PathVariable String space, @PathVariable String graph, @PathVariable long id, @PathVariable long run) {
    Path file = runs.errors(runs.get(imports.get(graphs.get(space, graph), id), run));
    return ErrorFile.read(file, ERRORS_SHOWN).stream()
            .map(SourceRowView::of)
            .toList();
}
```

- **Dòng 141.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 142.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/imports/{id}/runs/{run}/errors`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 146.** [`ErrorFile.read`](nap.md#errorfileread): Đọc `limit` dòng đầu.
- **Dòng 147.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 148.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `ImportController.errorFile`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/imports/{id}/runs/{run}/errors/file`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 151
@Allow.GraphWriter
@GetMapping("/imports/{id}/runs/{run}/errors/file")
ResponseEntity<StreamingResponseBody> errorFile(
        @PathVariable String space, @PathVariable String graph, @PathVariable long id, @PathVariable long run) {
    ImportJob job = imports.get(graphs.get(space, graph), id);
    Path file = runs.errors(runs.get(job, run));
    check(Files.exists(file), "Lần chạy này không có dòng nào hỏng");
    return CsvDownload.of("Dòng hỏng - " + job.name() + ".csv", out -> Files.copy(file, out));
}
```

- **Dòng 151.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 152.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/imports/{id}/runs/{run}/errors/file`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 157.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `exists` của `Files`: có file này không.
- **Dòng 158.** `out -> Files.copy(file, out)`: Chép thẳng từ ổ đĩa ra mạng.

### `ImportController.full`

*Ai gọi: [`ImportController.get`](#importcontrollerget), [`ImportController.create`](#importcontrollercreate), [`ImportController.update`](#importcontrollerupdate).*

```java 161
private Map<String, Object> full(Graph graph, ImportJob job) {
    return view(
            graph,
            job,
            datasources.get(graph.space(), job.datasourceId()),
            runs.list(job).stream().findFirst().orElse(null));
}
```

- **Dòng 166.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `ImportController.view`

*Ai gọi: [`ImportController.page`](#importcontrollerpage), [`ImportController.full`](#importcontrollerfull).*

```java 169
private Map<String, Object> view(Graph graph, ImportJob job, Datasource source, ImportRun last) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", job.id());
    view.put("name", job.name());
    view.put("datasource_id", job.datasourceId());
    view.put("datasource_name", source.name());
    view.put("datasource_type", source.type());
    view.put("mapping", datasources.read(job.mapping(), Mapping.class));
    view.put("only_new", job.onlyNew());
    view.put("schedule", job.schedule());
    view.put("cron", job.cron());
    view.put("enabled", job.enabled());
    view.put("next_at", job.nextAt());
    view.put("editable", imports.mayEdit(graph, job));
    view.put("creator", job.creator());
    view.put("created_at", job.createdAt());
    view.put("updated_at", job.updatedAt());
    view.put("last_run", last == null ? null : view(last));
    return view;
}
```

- **Dòng 176.** [`DatasourceService.read`](nguon-khai-bao.md#datasourceserviceread): Đọc lại JSON do chính miền này đã lưu.
- **Dòng 186.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ImportController.view (2)`

*Ai gọi: [`ImportController.run`](#importcontrollerrun), [`ImportController.runs`](#importcontrollerruns), [`ImportController.view`](#importcontrollerview).*

```java 190
private static Map<String, Object> view(ImportRun run) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", run.id());
    view.put("status", run.status());
    view.put("task_id", run.taskId());
    view.put("rows_read", run.rowsRead());
    view.put("rows_failed", run.rowsFailed());
    view.put("vertices", run.vertices());
    view.put("edges", run.edges());
    view.put("progress", run.progress());
    view.put("message", run.message());
    view.put("creator", run.creator());
    view.put("started_at", run.startedAt());
    view.put("updated_at", run.updatedAt());
    return view;
}
```

- **Dòng 194.** `view.put("task_id", run.taskId());`: Để bấm sang màn hình tác vụ.
- **Dòng 196.** `view.put("rows_failed", run.rowsFailed());`: Khác 0 thì giao diện hiện nút tải các dòng hỏng.

## `ImportRunner.java`

*Bean, 141 dòng, `ingest/job/application/ImportRunner.java`.*

Chạy một lần nhập trong hàng đợi tác vụ nền.

Cầu nối giữa hàng đợi tác vụ ([`task`](../task.md)) và phần đọc ghi thật ([`Importer`](nap.md#importerjava)).

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`DatasourceRepository`](nguon-khai-bao.md#datasourcerepositoryjava), [`ImportJob`](#importjobjava), [`ImportJob.Schedule`](#importjobjava), [`ImportRun`](#importrunjava), [`ImportRun.Status`](#importrunjava), [`ImportJobRepository`](#importjobrepositoryjava), [`ImportRunRepository`](#importrunrepositoryjava), [`Importer`](nap.md#importerjava), [`Importer.State`](nap.md#importerjava), [`Importer.Work`](nap.md#importerjava), [`LogTrace`](../shared/chung.md#logtracejava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 28
@Component
class ImportRunner implements TaskHandler {
```

- **Dòng 28.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 29.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 76.** `importer`: [`Importer`](nap.md#importerjava). Đọc nguồn theo từng đợt và ghi vào đồ thị.
- **Dòng 77.** `jobs`: [`ImportJobRepository`](#importjobrepositoryjava). Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.
- **Dòng 78.** `runs`: [`ImportRunRepository`](#importrunrepositoryjava). Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong.
- **Dòng 79.** `datasources`: [`DatasourceRepository`](nguon-khai-bao.md#datasourcerepositoryjava). Các nguồn dữ liệu của một không gian.
- **Dòng 80.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `ImportRunner.Counter`

Ghi số đếm của một lần chạy xuống SQL, nhiều nhất mỗi giây một lần.

Đếm thì đổi mỗi 1000 dòng, nhưng ghi SQL mỗi giây một lần là đủ cho mắt người. Tên của cách này: *throttling*.

```java 31
static final class Counter {
    private static final long EVERY = TimeUnit.SECONDS.toNanos(1);
    private final ImportRunRepository runs;
    private final long run;
    private final long task;
    private State shown;
    private State latest;
    private int percent;
    private long written = System.nanoTime() - EVERY;

    /** @param task tác vụ đang làm lần chạy này, 0 nếu là việc chạy suốt */
    Counter(ImportRunRepository runs, long run, long task) {
        this.runs = runs;
        this.run = run;
        this.task = task;
    }
```

- **Dòng 36.** `shown`: [`Importer.State`](nap.md#importerjava). Đã nhập tới đâu, cất ngay trong đồ thị.
- **Dòng 39.** `private long written = System.nanoTime() - EVERY;`: Lùi một giây để lần đếm đầu tiên được ghi ngay. `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.

### `ImportRunner.Counter.count`

Trả về false nếu vừa rồi đã ghi nên lần này bỏ qua.

*Ai gọi: [`ImportRunner.run`](#importrunnerrun), [`LiveImports.LiveProgress.report`](#liveimportsliveprogressreport).*

```java 49
boolean count(State state, int percent) {
    this.latest = state;
    this.percent = percent;
    if (System.nanoTime() - written < EVERY) {
        return false;
    }
    flush();
    return true;
}
```

### `ImportRunner.Counter.flush`

*Ai gọi: [`ImportRunner.Counter.count`](#importrunnercountercount), [`ImportRunner.run`](#importrunnerrun), [`LiveImports.attempt`](#liveimportsattempt).*

```java 59
void flush() {
    if (latest != null && latest != shown) {
        runs.count(
                run,
                task,
                latest.read(),
                latest.failed(),
                latest.vertices(),
                latest.edges(),
                percent,
                LocalDateTime.now());
    }
    shown = latest;
    written = System.nanoTime();
}
```

- **Dòng 61.** [`ImportRunRepository.count`](#importrunrepositorycount): Số đếm thì lúc nào cũng ghi, vì đợt cuối có thể xong ngay sau khi có người bấm dừng.
- **Dòng 69.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `ImportRunner.work`

Việc nhập, đổi thành những gì bộ nhập cần biết.

*Ai gọi: [`ImportRunner.run`](#importrunnerrun), [`LiveImports.attempt`](#liveimportsattempt). Kiểm thử gọi thẳng: `ImporterTest`.*

```java 96
static Work work(ImportJob job, Graph graph, Datasource source) {
    return new Work(job.id(), graph, source, job.mapping(), job.onlyNew(), job.schedule() == Schedule.LIVE);
}
```

### `ImportRunner.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 100
@Override
public String type() {
    return ImportRunService.TASK;
}
```

- **Dòng 100.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `ImportRunner.run`

Máy chủ tắt giữa chừng thì tác vụ được chạy lại, và làm tiếp từ đợt cuối đã ghi.

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 106
@Override
public Object run(TaskRun task) {
    long id = task.input(ImportRunService.Input.class).run();
    ImportRun run = runs.findById(id).orElseThrow(() -> missing("Việc nhập này không còn"));
    ImportJob job = jobs.findById(run.jobId()).orElseThrow();
    Datasource source = datasources.findById(job.datasourceId()).orElseThrow();
    Graph graph = graphs.find(task.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
    runs.running(id, task.id(), LocalDateTime.now());
    Counter counter = new Counter(runs, id, task.id());
    try {
        importer.run(work(job, graph, source), id, (state, percent) -> {
            counter.count(state, percent);
            task.progress(Math.max(0, percent));
        });
    } catch (DomainException e) {
        counter.flush();
        runs.finish(id, task.id(), Status.FAILED, e.getMessage(), LocalDateTime.now());
        throw e;
    } finally {
        counter.flush();
    }
    runs.finish(id, task.id(), Status.SUCCESS, null, LocalDateTime.now());
    State end = counter.latest;
    return Map.of("rows", end.read(), "failed", end.failed(), "vertices", end.vertices(), "edges", end.edges());
}
```

- **Dòng 108.** `task.input(ImportRunService.Input.class).run()`: Tác vụ chỉ mang số hiệu lần chạy. Mọi thứ khác đọc lại từ SQL, nên chạy lại sau khi sập máy vẫn đúng.
- **Dòng 109.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 112.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 113.** [`TaskRun.id`](../task/tac-vu.md#taskrunjava): Số hiệu của tác vụ.
- **Dòng 116.** [`Importer.run`](nap.md#importerrun): Chạy tới khi hết nguồn, hoặc chạy mãi. [`ImportRunner.work`](#importrunnerwork): Việc nhập, đổi thành những gì bộ nhập cần biết. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 117.** [`ImportRunner.Counter.count`](#importrunnercountercount): Trả về false nếu vừa rồi đã ghi nên lần này bỏ qua.
- **Dòng 118.** [`TaskRun.progress`](../task/tac-vu.md#taskrunjava): Báo đã làm được bao nhiêu phần trăm. `max` của `Math`: lấy số lớn hơn.
- **Dòng 120.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 124.** `finally {`: Dù xong hay hỏng, con số cuối cùng phải được ghi xuống. `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 129.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `ImportRunner.failed`

Gọi khi máy chủ sập nhiều lần đúng lúc làm việc này. Không có nó thì lần chạy hiện "đang chạy" mãi mãi.

*Làm theo lời hứa của [`TaskHandler.failed`](../task/tac-vu.md#taskhandlerfailed). Ai gọi: [`TaskRunner.fail`](../task/tac-vu.md#taskrunnerfail).*

```java 132
@Override
public void failed(TaskRun task) {
    runs.finish(
            task.input(ImportRunService.Input.class).run(),
            task.id(),
            Status.FAILED,
            LogTrace.failureMessage(),
            LocalDateTime.now());
}
```

- **Dòng 138.** [`LogTrace.failureMessage`](../shared/chung.md#logtracefailuremessage): Câu báo cho người dùng khi gặp lỗi không lường trước.

### `ImportRunner.importer`

```java 76
private final Importer importer;
```

### `ImportRunner.jobs`

```java 77
private final ImportJobRepository jobs;
```

### `ImportRunner.runs`

```java 78
private final ImportRunRepository runs;
```

### `ImportRunner.datasources`

```java 79
private final DatasourceRepository datasources;
```

### `ImportRunner.graphs`

```java 80
private final GraphCatalog graphs;
```

### `ImportRunner.ImportRunner`

```java 82
ImportRunner(
        Importer importer,
        ImportJobRepository jobs,
        ImportRunRepository runs,
        DatasourceRepository datasources,
        GraphCatalog graphs) {
    this.importer = importer;
    this.jobs = jobs;
    this.runs = runs;
    this.datasources = datasources;
    this.graphs = graphs;
}
```

## `ImportRunService.java`

*Service, 185 dòng, `ingest/job/application/ImportRunService.java`.*

Cho việc nhập chạy và dừng, xem lại các lần chạy. Phần đọc và ghi nằm ở `Importer`.

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ImportService.RunsDeleted`](#importservicejava), [`ImportJob`](#importjobjava), [`ImportJob.Schedule`](#importjobjava), [`ImportRun`](#importrunjava), [`ImportRun.Status`](#importrunjava), [`ImportJobRepository`](#importjobrepositoryjava), [`ImportRunRepository`](#importrunrepositoryjava), [`ErrorFiles`](nap.md#errorfilesjava), [`Importer`](nap.md#importerjava), [`Cron`](../shared/chung.md#cronjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`TaskCancelled`](../task/tac-vu.md#taskcancelledjava).

### Khai báo

```java 36
@Service
public class ImportRunService {
    static final String TASK = "import";
    private static final Logger LOG = LoggerFactory.getLogger(ImportRunService.class);
    private static final int RUNS_KEPT = 50;
```

- **Dòng 36.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 39.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 48.** `imports`: [`ImportService`](#importservicejava). Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy.
- **Dòng 49.** `jobs`: [`ImportJobRepository`](#importjobrepositoryjava). Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.
- **Dòng 50.** `runs`: [`ImportRunRepository`](#importrunrepositoryjava). Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong.
- **Dòng 51.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 52.** `files`: [`ErrorFiles`](nap.md#errorfilesjava). Nơi cất các `ErrorFile`, mỗi lần chạy có một file.
- **Dòng 53.** `events`: phát sự kiện cho ai đang nghe.

### `ImportRunService.Input`

Dữ liệu vào của tác vụ nền.

```java 43
record Input(long run) {}
```

### `ImportRunService.LiveStarted`

Có một việc chạy suốt vừa được bật.

Sự kiện phát ra trong giao dịch, nhưng chỉ được nghe sau khi giao dịch chốt.

```java 46
record LiveStarted(long job) {}
```

### `ImportRunService.latest`

Lần chạy gần nhất của từng việc.

*Ai gọi: [`ImportController.page`](#importcontrollerpage).*

```java 71
public Map<Long, ImportRun> latest(Graph graph) {
    return runs.latest(graph.id()).stream().collect(Collectors.toMap(ImportRun::jobId, Function.identity()));
}
```

### `ImportRunService.list`

*Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`ImportController.runs`](#importcontrollerruns), [`ImportController.full`](#importcontrollerfull). Kiểm thử gọi thẳng: `IngestApiTest`, `DatabaseImportApiTest`, `FileImportApiTest`.*

```java 75
public List<ImportRun> list(ImportJob job) {
    return runs.findByJobIdOrderByIdDesc(job.id());
}
```

### `ImportRunService.get`

*Ai gọi: [`ImportController.errors`](#importcontrollererrors), [`ImportController.errorFile`](#importcontrollererrorfile).*

```java 79
public ImportRun get(ImportJob job, long id) {
    return runs.findById(id)
            .filter(run -> run.jobId() == job.id())
            .orElseThrow(() -> missing("Không có lần chạy %d", id));
}
```

- **Dòng 81.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `ImportRunService.errors`

*Ai gọi: [`ImportController.errors`](#importcontrollererrors), [`ImportController.errorFile`](#importcontrollererrorfile).*

```java 85
public Path errors(ImportRun run) {
    return files.of(run.id());
}
```

### `ImportRunService.startAll`

Cho chạy từ đầu các việc vừa lập: được hết hoặc không việc nào chạy.

Cả danh sách nằm trong một giao dịch: một việc không chạy được thì không việc nào chạy.

*Ai gọi: [`DatabaseImportController.build`](tu-bang.md#databaseimportcontrollerbuild), [`FileImportController.build`](tu-bang.md#fileimportcontrollerbuild).*

```java 90
@Transactional
public void startAll(Graph graph, List<ImportJob> jobs) {
    jobs.forEach(job -> start(graph, job.id(), false));
}
```

- **Dòng 90.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 92.** `jobs.forEach(job -> start(graph, job.id(), false));`: Bảng thành đỉnh đứng trước trong danh sách, nên cũng được xếp hàng trước. `forEach` của `Iterable`: làm một việc với từng phần tử.

### `ImportRunService.start`

Chạy với quyền của người hiện tại.

- `resume`: làm tiếp lần chạy gần nhất, là lần đã hỏng hoặc bị dừng

*Ai gọi: [`ImportRunService.startAll`](#importrunservicestartall), [`ImportRunService.startPlanned`](#importrunservicestartplanned), [`ImportController.run`](#importcontrollerrun). Kiểm thử gọi thẳng: `ImporterTest`, `LiveImportsTest`, `Sheets`.*

```java 100
@Transactional
public ImportRun start(Graph graph, long id, boolean resume) {
    ImportJob job = imports.hold(graph, id);
    ImportRun last = runs.findFirstByJobIdOrderByIdDesc(id).orElse(null);
    if (last != null && !last.status().finished()) {
        throw conflict("Việc nhập '%s' đang chạy", job.name());
    }
    check(
            !resume || last != null && last.status() != Status.SUCCESS,
            "Lần chạy trước đã xong nên không có gì để chạy tiếp");
    LocalDateTime now = LocalDateTime.now();
    ImportRun run = resume
            ? last
            : runs.save(new ImportRun(
                    null, id, Status.WAITING, null, 0, 0, 0, 0, 0, null, CurrentUser.name(), now, now));
    if (job.schedule() == Schedule.LIVE) {
        // Việc chạy suốt sống lâu hơn phiên làm việc của người bấm, nên chạy với quyền của người lưu nó.
        imports.checkEdit(graph, job);
        jobs.enable(id, true);
        runs.again(run.id(), null, job.creator(), now);
        events.publishEvent(new LiveStarted(id));
    } else {
        long task = tasks.submit(graph, TASK, "Nhập dữ liệu: " + job.name(), new Input(run.id()))
                .id();
        runs.again(run.id(), task, CurrentUser.name(), now);
    }
    List<Long> old = list(job).stream().skip(RUNS_KEPT).map(ImportRun::id).toList();
    runs.deleteAllById(old);
    events.publishEvent(new RunsDeleted(old));
    return runs.findById(run.id()).orElseThrow();
}
```

- **Dòng 100.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 102.** [`ImportService.hold`](#importservicehold): Giữ việc này tới hết giao dịch để không ai đổi nó, và trả về bản mới nhất.
- **Dòng 104.** `last != null && !last.status().finished()`: Một việc chỉ có một lần chạy tại một lúc. Dòng việc đang bị khóa nên hai người cùng bấm cũng không lọt.
- **Dòng 107.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 113.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 117.** `imports.checkEdit(graph, job);`: Bấm chạy một việc thường thì chạy bằng quyền **của mình**. Việc chạy suốt thì chạy bằng quyền **của chủ**, nên phải là người sửa được nó.
- **Dòng 120.** `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.
- **Dòng 122.** [`BackgroundTasks.submit`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ người dùng gửi.
- **Dòng 126.** `list(job).stream().skip(RUNS_KEPT)`: Giữ 50 lần gần nhất, bỏ phần cũ hơn. `skip` của `Stream`: bỏ qua từng ấy phần tử đầu.

### `ImportRunService.startPlanned`

Tới giờ hẹn thì chạy với quyền của người lưu lịch. Hẹn lần sau và tạo tác vụ nằm trong cùng một giao dịch, nên máy chủ sập giữa chừng thì cả hai cùng chưa có, và lần kiểm tra kế tiếp sẽ làm lại.

*Ai gọi: [`ImportScheduler.run`](#importschedulerrun-2).*

```java 136
@Transactional
public void startPlanned(Graph graph, long id, LocalDateTime now) {
    ImportJob job = imports.hold(graph, id);
    // Trong lúc chờ giữ dòng, có thể đã có người tắt hoặc đổi lịch.
    if (!job.due(now)) {
        return;
    }
    jobs.next(id, Cron.next(job.cron(), now));
    if (runs.active(id).isPresent()) {
        LOG.warn("Việc nhập {} chưa chạy xong lần trước nên bỏ qua lần hẹn này", id);
        return;
    }
    CurrentUser.as(job.creator(), () -> start(graph, id, false));
}
```

- **Dòng 136.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 140.** `if (!job.due(now)) {`: Kiểm lại sau khi đã khóa. Mẫu *double-checked*: điều kiện đúng lúc nhìn chưa chắc còn đúng lúc làm.
- **Dòng 143.** `jobs.next(id, Cron.next(job.cron(), now));`: Hẹn lần sau **trước**, kể cả khi lần này bị bỏ qua. Không thì 30 giây sau lại thử tiếp mãi.
- **Dòng 144.** `isPresent` của `Optional`: có giá trị không. [`ImportRunRepository.active`](#importrunrepositoryactive): Lần chạy chưa xong của việc này.
- **Dòng 145.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.
- **Dòng 148.** [`CurrentUser.as`](../auth/hop-dong.md#currentuseras): Làm thay một người, với đúng quyền người đó đang có.

### `ImportRunService.stop`

*Ai gọi: [`ImportController.stop`](#importcontrollerstop). Kiểm thử gọi thẳng: `LiveImportsTest`.*

```java 151
@Transactional
public void stop(Graph graph, long id) {
    ImportJob job = imports.hold(graph, id);
    ImportRun run = runs.active(id).orElseThrow(() -> conflict("Việc nhập '%s' không chạy", job.name()));
    if (run.taskId() != null) {
        tasks.cancel(graph, run.taskId());
        return;
    }
    imports.checkEdit(graph, job);
    jobs.enable(id, false);
    runs.finish(run.id(), 0, Status.STOPPED, null, LocalDateTime.now());
}
```

- **Dòng 151.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `ImportRunService.giveUp`

Việc chạy suốt gặp lỗi mà thử lại cũng vô ích thì tắt hẳn, trừ khi có người đã dừng hoặc cho chạy lại trước đó.

*Ai gọi: [`LiveImports.attempt`](#liveimportsattempt).*

```java 167
@Transactional
public void giveUp(long id, long run, String message) {
    jobs.hold(id);
    if (runs.finish(run, 0, Status.FAILED, message, LocalDateTime.now()) > 0) {
        jobs.enable(id, false);
    }
}
```

- **Dòng 167.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 169.** [`ImportJobRepository.hold`](#importjobrepositoryjava): Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất.
- **Dòng 170.** Chỉ tắt khi chính mình đổi được trạng thái. Người khác đã bấm chạy lại thì đừng tắt của họ.

### `ImportRunService.onTaskCancelled`

Người dùng có thể hủy ngay ở trang tác vụ.

*Ai gọi: Spring, khi có sự kiện.*

```java 176
@EventListener
void onTaskCancelled(TaskCancelled event) {
    runs.stopByTask(event.id(), LocalDateTime.now());
}
```

- **Dòng 176.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `TaskCancelled`, ngay trong giao dịch của bên phát.

### `ImportRunService.afterRunsDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 181
@TransactionalEventListener
void afterRunsDeleted(RunsDeleted event) {
    event.runs().forEach(files::delete);
}
```

- **Dòng 181.** [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `RunsDeleted`, sau khi giao dịch đã chốt.

### `ImportRunService.imports`

```java 48
private final ImportService imports;
```

### `ImportRunService.jobs`

```java 49
private final ImportJobRepository jobs;
```

### `ImportRunService.runs`

```java 50
private final ImportRunRepository runs;
```

### `ImportRunService.tasks`

```java 51
private final BackgroundTasks tasks;
```

### `ImportRunService.files`

```java 52
private final ErrorFiles files;
```

### `ImportRunService.events`

```java 53
private final ApplicationEventPublisher events;
```

### `ImportRunService.ImportRunService`

```java 55
ImportRunService(
        ImportService imports,
        ImportJobRepository jobs,
        ImportRunRepository runs,
        BackgroundTasks tasks,
        ErrorFiles files,
        ApplicationEventPublisher events) {
    this.imports = imports;
    this.jobs = jobs;
    this.runs = runs;
    this.tasks = tasks;
    this.files = files;
    this.events = events;
}
```

## `ImportScheduler.java`

*Bean, 45 dòng, `ingest/job/application/ImportScheduler.java`.*

Cho chạy những việc nhập tới giờ hẹn, với quyền của người lưu lịch.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`ImportJob`](#importjobjava), [`ImportJobRepository`](#importjobrepositoryjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 14
@Component
class ImportScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(ImportScheduler.class);

    private final ImportJobRepository jobs;
    private final ImportRunService runs;
    private final GraphCatalog graphs;

    ImportScheduler(ImportJobRepository jobs, ImportRunService runs, GraphCatalog graphs) {
        this.jobs = jobs;
        this.runs = runs;
        this.graphs = graphs;
    }
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 16.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 18.** `jobs`: [`ImportJobRepository`](#importjobrepositoryjava). Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.
- **Dòng 19.** `runs`: [`ImportRunService`](#importrunservicejava). Cho việc nhập chạy và dừng, xem lại các lần chạy.
- **Dòng 20.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `ImportScheduler.run`

*Ai gọi: bộ hẹn giờ của Spring.*

```java 28
@Scheduled(fixedDelayString = "${graph.ingest.check-every:30s}")
void run() {
    run(LocalDateTime.now());
}
```

- **Dòng 28.** Đọc từ cấu hình, không có thì 30 giây. Cứ 30 giây hỏi SQL: có việc nào tới giờ chưa? [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 30 giây, đổi được bằng cài đặt `graph.ingest.check-every`.
- **Dòng 30.** [`ImportScheduler.run`](#importschedulerrun-2): Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần.

### `ImportScheduler.run (2)`

Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần.

*Ai gọi: [`ImportScheduler.run`](#importschedulerrun). Kiểm thử gọi thẳng: `IngestApiTest`.*

```java 34
void run(LocalDateTime now) {
    for (ImportJob job : jobs.findByEnabledTrueAndNextAtLessThanEqual(now)) {
        try {
            graphs.find(job.graphId()).ifPresent(graph -> runs.startPlanned(graph, job.id(), now));
        } catch (DomainException e) {
            LOG.warn("Bỏ qua một lần nhập theo lịch của việc {}: {}", job.id(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.error("Không gửi được việc nhập theo lịch {}", job.id(), e);
        }
    }
}
```

- **Dòng 35.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 37.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa. [`ImportRunService.startPlanned`](#importrunservicestartplanned): Tới giờ hẹn thì chạy với quyền của người lưu lịch.
- **Dòng 40.** `catch (RuntimeException e)`: Một việc hỏng không được làm các việc sau trong danh sách bị bỏ.
- **Dòng 41.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.

## `ImportService.java`

*Service, 185 dòng, `ingest/job/application/ImportService.java`.*

Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy. Cho chạy và dừng nằm ở `ImportRunService`.

Những hàm làm thay đổi chỉ nhận số hiệu, không nhận cả `ImportJob`: bản mà bên gọi đang cầm có thể đã cũ, còn quyết định thì phải dựa vào bản đọc lại sau khi đã giữ dòng, xem `hold`.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Source`](noi-nguon.md#sourcejava), [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`ImportJob`](#importjobjava), [`ImportJob.Schedule`](#importjobjava), [`ImportRun`](#importrunjava), [`ImportRun.Status`](#importrunjava), [`ImportJobRepository`](#importjobrepositoryjava), [`ImportRunRepository`](#importrunrepositoryjava), [`Mapping`](nap.md#mappingjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Cron`](../shared/chung.md#cronjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 40
@Service
public class ImportService {
```

- **Dòng 40.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 55.** `jobs`: [`ImportJobRepository`](#importjobrepositoryjava). Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.
- **Dòng 56.** `runs`: [`ImportRunRepository`](#importrunrepositoryjava). Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong.
- **Dòng 57.** `datasources`: [`DatasourceService`](nguon-khai-bao.md#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu.
- **Dòng 58.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 59.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 60.** `json`: đọc và viết JSON.
- **Dòng 61.** `events`: phát sự kiện cho ai đang nghe.

### `ImportService.Form`

Những gì người dùng nhập khi tạo hoặc sửa một công việc nhập.

```java 43
public record Form(
        String name,
        long datasourceId,
        Mapping mapping,
        boolean onlyNew,
        Schedule schedule,
        String cron,
        boolean enabled) {}
```

### `ImportService.RunsDeleted`

Những lần chạy này đã bị xóa.

```java 53
record RunsDeleted(List<Long> runs) {}
```

### `ImportService.list`

*Ai gọi: [`ImportController.page`](#importcontrollerpage), [`GraphBuilder.lastMappings`](tu-bang.md#graphbuilderlastmappings), [`GraphBuilder.build`](tu-bang.md#graphbuilderbuild).*

```java 80
public List<ImportJob> list(Graph graph) {
    return jobs.findByGraphIdOrderByIdDesc(graph.id());
}
```

### `ImportService.get`

*Ai gọi: [`ImportController.get`](#importcontrollerget), [`ImportController.named`](#importcontrollernamed), [`ImportController.runs`](#importcontrollerruns), [`ImportController.errors`](#importcontrollererrors), [`ImportController.errorFile`](#importcontrollererrorfile). Kiểm thử gọi thẳng: `ImporterTest`, `DatabaseImportApiTest`, `FileImportApiTest`.*

```java 84
public ImportJob get(Graph graph, long id) {
    return jobs.findById(id)
            .filter(job -> job.graphId() == graph.id())
            .orElseThrow(() -> missing("Không có việc nhập %d", id));
}
```

### `ImportService.mayEdit`

*Ai gọi: [`ImportService.checkEdit`](#importservicecheckedit), [`ImportController.view`](#importcontrollerview).*

```java 90
public boolean mayEdit(Graph graph, ImportJob job) {
    return job.creator().equals(CurrentUser.name()) || permissions.keeps(graph.space(), graph.name());
}
```

### `ImportService.checkEdit`

*Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`ImportRunService.stop`](#importrunservicestop), [`ImportService.holdIdle`](#importserviceholdidle).*

```java 94
void checkEdit(Graph graph, ImportJob job) {
    if (!mayEdit(graph, job)) {
        throw forbidden("Việc nhập '%s' là của người khác", job.name());
    }
}
```

### `ImportService.hold`

Giữ việc này tới hết giao dịch để không ai đổi nó, và trả về bản mới nhất.

Mọi việc sửa đều bắt đầu bằng hàm này. Đọc rồi mới khóa thì giữa hai bước đã có thể có người đổi. Khóa trước, đọc sau.

*Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`ImportRunService.startPlanned`](#importrunservicestartplanned), [`ImportRunService.stop`](#importrunservicestop), [`ImportService.holdIdle`](#importserviceholdidle).*

```java 101
ImportJob hold(Graph graph, long id) {
    return jobs.hold(id)
            .filter(job -> job.graphId() == graph.id())
            .orElseThrow(() -> missing("Không có việc nhập %d", id));
}
```

- **Dòng 102.** [`ImportJobRepository.hold`](#importjobrepositoryjava): Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất.

### `ImportService.holdIdle`

Giữ việc này để sửa hoặc xóa.

*Ai gọi: [`ImportService.save`](#importservicesave), [`ImportService.delete`](#importservicedelete).*

```java 108
private ImportJob holdIdle(Graph graph, long id) {
    ImportJob job = hold(graph, id);
    checkEdit(graph, job);
    if (runs.active(id).isPresent()) {
        throw conflict("Việc nhập '%s' đang chạy, hãy dừng trước", job.name());
    }
    return job;
}
```

- **Dòng 109.** [`ImportService.hold`](#importservicehold): Giữ việc này tới hết giao dịch để không ai đổi nó, và trả về bản mới nhất.
- **Dòng 111.** [`ImportRunRepository.active`](#importrunrepositoryactive): Lần chạy chưa xong của việc này.

### `ImportService.save`

- `id`: việc đang sửa, null là tạo mới

*Ai gọi: [`ImportController.create`](#importcontrollercreate), [`ImportController.update`](#importcontrollerupdate), [`GraphBuilder.build`](tu-bang.md#graphbuilderbuild). Kiểm thử gọi thẳng: `ImporterTest`, `Sheets`, `RelationalImportTest`.*

```java 118
@Transactional
public ImportJob save(Graph graph, Long id, Form form) {
    ImportJob old = id == null ? null : holdIdle(graph, id);
    String name = Names.display(form.name(), "");
    check(!name.isEmpty(), "Chưa đặt tên cho việc nhập");
    jobs.findByGraphIdAndName(graph.id(), name)
            .filter(other -> !other.id().equals(id))
            .ifPresent(other -> {
                throw conflict("Đã có việc nhập tên '%s'", name);
            });
    Datasource source = datasources.get(graph.space(), form.datasourceId());
    check(form.mapping() != null, "Chưa khai báo ánh xạ");
    form.mapping().validate(schemas.of(graph));
    Schedule schedule = form.schedule() == null ? Schedule.MANUAL : form.schedule();
    check(
            schedule != Schedule.LIVE || source.type() == Source.Type.KAFKA,
            "Chỉ nguồn Kafka mới chạy suốt được, nguồn khác hãy đặt lịch");
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime next = schedule == Schedule.CRON ? Cron.next(form.cron(), now) : null;
    boolean enabled = schedule == Schedule.CRON && form.enabled();
    return jobs.save(new ImportJob(
            id,
            graph.id(),
            name,
            source.id(),
            json.writeValueAsString(form.mapping()),
            form.onlyNew() || schedule == Schedule.LIVE,
            schedule,
            schedule == Schedule.CRON ? form.cron().strip() : null,
            enabled,
            enabled ? next : null,
            CurrentUser.name(),
            old == null ? now : old.createdAt(),
            now));
}
```

- **Dòng 118.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 120.** [`ImportService.holdIdle`](#importserviceholdidle): Giữ việc này để sửa hoặc xóa.
- **Dòng 121.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 122.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 130.** `form.mapping().validate(schemas.of(graph));`: Kiểm ánh xạ với schema ngay lúc lưu, để không phải chờ tới nửa đêm chạy lịch mới biết sai.
- **Dòng 136.** [`Cron.next`](../shared/chung.md#cronnext): Lần chạy kế tiếp sau một thời điểm.
- **Dòng 143.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.
- **Dòng 144.** `form.onlyNew() || schedule == Schedule.LIVE`: Việc chạy suốt thì hiển nhiên chỉ đọc phần mới.
- **Dòng 146.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 149.** `CurrentUser.name(),`: Người lưu **lần cuối** thành chủ, vì lịch chạy bằng quyền của người này. Giữ chủ cũ thì ai sửa được việc cũng mượn được quyền của họ.

### `ImportService.delete`

*Ai gọi: [`ImportController.delete`](#importcontrollerdelete). Kiểm thử gọi thẳng: `LiveImportsTest`.*

```java 154
@Transactional
public void delete(Graph graph, long id) {
    holdIdle(graph, id);
    List<Long> old =
            runs.findByJobIdOrderByIdDesc(id).stream().map(ImportRun::id).toList();
    jobs.deleteById(id);
    events.publishEvent(new RunsDeleted(old));
}
```

- **Dòng 154.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 159.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `ImportService.onAccountDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 163
@EventListener
void onAccountDeleted(AccountDeleted event) {
    for (ImportJob job : jobs.holdOf(event.username())) {
        if (job.schedule() == Schedule.LIVE) {
            runs.active(job.id())
                    .ifPresent(run -> runs.finish(
                            run.id(),
                            0,
                            Status.STOPPED,
                            "Tài khoản của người lưu việc này đã bị xóa",
                            LocalDateTime.now()));
        }
    }
    jobs.forget(event.username());
}
```

- **Dòng 163.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.
- **Dòng 168.** `.ifPresent(run -> runs.finish(`: Việc chạy suốt phải dừng ngay. Luồng của nó tự thấy khi hỏi lại trạng thái, xem [`LiveImports.look`](#liveimportslook).
- **Dòng 176.** [`ImportJobRepository.forget`](#importjobrepositoryjava): Lịch chạy với quyền của người này nên không chạy được nữa.

### `ImportService.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 179
@EventListener
void onGraphDeleted(GraphDeleted event) {
    List<Long> old = runs.idsByGraph(event.graph().id());
    jobs.deleteByGraph(event.graph().id());
    events.publishEvent(new RunsDeleted(old));
}
```

- **Dòng 179.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `ImportService.jobs`

```java 55
private final ImportJobRepository jobs;
```

### `ImportService.runs`

```java 56
private final ImportRunRepository runs;
```

### `ImportService.datasources`

```java 57
private final DatasourceService datasources;
```

### `ImportService.schemas`

```java 58
private final SchemaCatalog schemas;
```

### `ImportService.permissions`

```java 59
private final PermissionService permissions;
```

### `ImportService.json`

```java 60
private final JsonMapper json;
```

### `ImportService.events`

```java 61
private final ApplicationEventPublisher events;
```

### `ImportService.ImportService`

```java 63
ImportService(
        ImportJobRepository jobs,
        ImportRunRepository runs,
        DatasourceService datasources,
        SchemaCatalog schemas,
        PermissionService permissions,
        JsonMapper json,
        ApplicationEventPublisher events) {
    this.jobs = jobs;
    this.runs = runs;
    this.datasources = datasources;
    this.schemas = schemas;
    this.permissions = permissions;
    this.json = json;
    this.events = events;
}
```

## `LiveImports.java`

*Bean, 229 dòng, `ingest/job/application/LiveImports.java`.*

Những việc nhập chạy suốt. Mỗi việc một luồng riêng, không nằm trong hàng đợi tác vụ, vì chúng không bao giờ xong nên sẽ chiếm hết chỗ của việc khác.

Việc theo dõi Kafka không bao giờ xong. Để trong hàng đợi có 4 chỗ thì bốn việc như vậy là chặn hết mọi việc khác. Vì vậy mỗi việc có luồng riêng.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn), `TimeUnit` (đơn vị thời gian).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `SmartLifecycle` (tự quyết lúc nào bật, lúc nào tắt).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`LeadershipLost`](../cluster/mot-may.md#leadershiplostjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`Datasource`](nguon-khai-bao.md#datasourcejava), [`DatasourceRepository`](nguon-khai-bao.md#datasourcerepositoryjava), [`ImportJob`](#importjobjava), [`ImportJob.Schedule`](#importjobjava), [`ImportRun`](#importrunjava), [`ImportRun.Status`](#importrunjava), [`ImportJobRepository`](#importjobrepositoryjava), [`ImportRunRepository`](#importrunrepositoryjava), [`Importer`](nap.md#importerjava), [`LogTrace`](../shared/chung.md#logtracejava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 37
@Component
class LiveImports implements SmartLifecycle {
    private static final Logger LOG = LoggerFactory.getLogger(LiveImports.class);
    private static final long LOOK_EVERY = TimeUnit.SECONDS.toMillis(1);
```

- **Dòng 37.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 38.** `implements`: `SmartLifecycle` (tự quyết lúc nào bật, lúc nào tắt).
- **Dòng 39.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 49.** `service`: [`ImportRunService`](#importrunservicejava). Cho việc nhập chạy và dừng, xem lại các lần chạy.
- **Dòng 50.** `jobs`: [`ImportJobRepository`](#importjobrepositoryjava). Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.
- **Dòng 51.** `runs`: [`ImportRunRepository`](#importrunrepositoryjava). Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong.
- **Dòng 52.** `datasources`: [`DatasourceRepository`](nguon-khai-bao.md#datasourcerepositoryjava). Các nguồn dữ liệu của một không gian.
- **Dòng 53.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 54.** `importer`: [`Importer`](nap.md#importerjava). Đọc nguồn theo từng đợt và ghi vào đồ thị.

### `LiveImports.Stopped`

Có người bấm dừng, việc này đã bị xóa, hoặc ứng dụng đang tắt.

Ngoại lệ dùng để thoát khỏi nhiều tầng gọi cùng lúc. `super(null, null, false, false)` tắt việc ghi lại đường gọi, vì đây không phải lỗi.

```java 43
private static final class Stopped extends RuntimeException {
```

- **Dòng 43.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `LiveImports.Stopped (tạo)`

*Ai gọi: [`LiveImports.run`](#liveimportsrun), [`LiveImports.attempt`](#liveimportsattempt), [`LiveImports.look`](#liveimportslook).*

```java 44
Stopped() {
    super(null, null, false, false);
}
```

### `LiveImports (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 59
LiveImports(
        ImportRunService service,
        ImportJobRepository jobs,
        ImportRunRepository runs,
        DatasourceRepository datasources,
        GraphCatalog graphs,
        Importer importer,
        @Value("${graph.ingest.retry-after:60s}") Duration retryAfter) {
    this.service = service;
    this.jobs = jobs;
    this.runs = runs;
    this.datasources = datasources;
    this.graphs = graphs;
    this.importer = importer;
    this.retryAfter = retryAfter.toMillis();
}
```

- **Dòng 66.** [`@Value`](../annotation.md#value) trên `retryAfter`: Lấy cài đặt `graph.ingest.retry-after`, không đặt thì lấy `60s`.
- **Dòng 73.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.

### `LiveImports.start`

*Ai gọi: [`LiveImports.onLeadershipTaken`](#liveimportsonleadershiptaken). Kiểm thử gọi thẳng: `LiveImportsTest`.*

```java 76
@Override
public void start() {
    started = true;
    jobs.findByScheduleAndEnabled(Schedule.LIVE, true).forEach(job -> begin(job.id()));
}
```

- **Dòng 76.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 79.** [`LiveImports.begin`](#liveimportsbegin): Bấm dừng rồi bấm chạy ngay thì luồng cũ có thể còn đang dừng dở, nên luồng mới chờ nó xong đã.

### `LiveImports.stop`

*Ai gọi: [`LiveImports.onLeadershipLost`](#liveimportsonleadershiplost). Kiểm thử gọi thẳng: `LiveImportsTest`.*

```java 82
@Override
public void stop() {
    started = false;
    for (Thread thread : threads.values()) {
        try {
            thread.join(TimeUnit.SECONDS.toMillis(20));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
    }
}
```

- **Dòng 87.** `thread.join(TimeUnit.SECONDS.toMillis(20));`: Chờ luồng ghi xong đợt dở, tối đa 20 giây mỗi luồng. Không ngắt ngang. `join` của `Thread`: chờ luồng kia chạy xong.
- **Dòng 89.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `LiveImports.isRunning`

*Ai gọi: thư viện, qua `Lifecycle.isRunning`.*

```java 95
@Override
public boolean isRunning() {
    return started;
}
```

### `LiveImports.isAutoStartup`

Chỉ chạy ở máy chính: bắt đầu khi nhận vai, dừng khi thôi vai.

Nhiều máy chủ mà máy nào cũng đọc Kafka thì dữ liệu vào nhiều lần. Chờ sự kiện [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava) rồi mới bắt đầu.

*Ai gọi: thư viện, qua `SmartLifecycle.isAutoStartup`.*

```java 101
@Override
public boolean isAutoStartup() {
    return false;
}
```

### `LiveImports.onLeadershipTaken`

*Ai gọi: Spring, khi có sự kiện.*

```java 106
@EventListener
void onLeadershipTaken(LeadershipTaken event) {
    if (!started) {
        start();
    }
}
```

- **Dòng 106.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeadershipTaken`, ngay trong giao dịch của bên phát.

### `LiveImports.onLeadershipLost`

*Ai gọi: Spring, khi có sự kiện.*

```java 113
@EventListener
void onLeadershipLost(LeadershipLost event) {
    if (started) {
        stop();
    }
}
```

- **Dòng 113.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeadershipLost`, ngay trong giao dịch của bên phát.

### `LiveImports.afterLiveStarted`

*Ai gọi: Spring, khi có sự kiện.*

```java 120
@TransactionalEventListener
void afterLiveStarted(ImportRunService.LiveStarted event) {
    if (started) {
        begin(event.job());
    }
}
```

- **Dòng 120.** `@TransactionalEventListener`: Bắt đầu trước khi giao dịch chốt thì luồng mới đọc SQL sẽ chưa thấy việc này được bật. [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `ImportRunService.LiveStarted`, sau khi giao dịch đã chốt.

### `LiveImports.begin`

Bấm dừng rồi bấm chạy ngay thì luồng cũ có thể còn đang dừng dở, nên luồng mới chờ nó xong đã.

*Ai gọi: [`LiveImports.start`](#liveimportsstart), [`LiveImports.afterLiveStarted`](#liveimportsafterlivestarted).*

```java 128
private void begin(long job) {
    threads.compute(
            job,
            (id, before) -> Thread.ofPlatform().name("import-live-" + id).start(() -> runAfter(before, id)));
}
```

- **Dòng 129.** `compute` của `Map`: tính giá trị mới từ giá trị cũ. Với `ConcurrentHashMap`, lúc tính không ai khác chen vào được khóa đó.
- **Dòng 131.** `ofPlatform` của `Thread`: luồng thật của hệ điều hành.

### `LiveImports.runAfter`

*Ai gọi: [`LiveImports.begin`](#liveimportsbegin).*

```java 134
private void runAfter(Thread before, long job) {
    try (LogTrace.Scope _ = LogTrace.start("import-" + job)) {
        if (before != null) {
            before.join();
        }
        run(job);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    } finally {
        threads.remove(job, Thread.currentThread());
    }
}
```

- **Dòng 135.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 136.** `if (before != null) {`: Hai luồng cùng đọc một nguồn thì ghi trùng. Chờ luồng cũ xong hẳn.
- **Dòng 143.** `threads.remove(job, Thread.currentThread());`: Chỉ xóa khi ô đó vẫn là mình. Có luồng mới thay rồi thì để yên.

### `LiveImports.run`

*Ai gọi: [`LiveImports.runAfter`](#liveimportsrunafter).*

```java 147
private void run(long jobId) {
    try {
        while (true) {
            ImportJob job = jobs.findById(jobId).filter(ImportJob::enabled).orElseThrow(Stopped::new);
            ImportRun run = runs.findFirstByJobIdOrderByIdDesc(jobId).orElseThrow(Stopped::new);
            if (runs.running(run.id(), 0, LocalDateTime.now()) == 0) {
                return;
            }
            String problem = attempt(job, run);
            runs.say(run.id(), problem + ". Đang chờ để thử lại", LocalDateTime.now());
            for (long waited = 0; waited < retryAfter; waited += LOOK_EVERY) {
                TimeUnit.MILLISECONDS.sleep(Math.min(LOOK_EVERY, retryAfter));
                look(run.id());
            }
        }
    } catch (Stopped e) {
        LOG.info("Việc nhập chạy suốt {} đã dừng", jobId);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}
```

- **Dòng 155.** [`LiveImports.attempt`](#liveimportsattempt): Chạy tới khi gặp trục trặc, trả về câu báo lỗi.
- **Dòng 157.** Chờ 60 giây nhưng cứ mỗi giây ngẩng lên xem có ai bấm dừng không.
- **Dòng 158.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 159.** [`LiveImports.look`](#liveimportslook): Dừng nếu lần chạy này không còn được phép chạy.
- **Dòng 163.** `info` của `Logger`: ghi một dòng thông tin.

### `LiveImports.attempt`

Chạy tới khi gặp trục trặc, trả về câu báo lỗi. Trục trặc mà thử lại cũng vô ích thì dừng hẳn.

*Ai gọi: [`LiveImports.run`](#liveimportsrun).*

```java 170
private String attempt(ImportJob job, ImportRun run) {
    Graph graph = graphs.find(job.graphId()).orElseThrow(Stopped::new);
    Datasource source = datasources.findById(job.datasourceId()).orElseThrow(Stopped::new);
    LiveProgress progress = new LiveProgress(run);
    try {
        return CurrentUser.as(job.creator(), () -> {
            importer.run(ImportRunner.work(job, graph, source), run.id(), progress);
            return "Nguồn đã đóng";
        });
    } catch (DomainException e) {
        if (e.code() == ErrorCode.UPSTREAM_FAILED) {
            return e.getMessage();
        }
        service.giveUp(job.id(), run.id(), e.getMessage());
        throw new Stopped();
    } catch (Stopped e) {
        throw e;
    } catch (RuntimeException e) {
        LOG.error("Việc nhập chạy suốt {} bị lỗi", job.id(), e);
        return LogTrace.failureMessage();
    } finally {
        progress.counter.flush();
    }
}
```

- **Dòng 171.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 175.** [`CurrentUser.as`](../auth/hop-dong.md#currentuseras): Làm thay một người, với đúng quyền người đó đang có.
- **Dòng 176.** [`Importer.run`](nap.md#importerrun): Chạy tới khi hết nguồn, hoặc chạy mãi. [`ImportRunner.work`](#importrunnerwork): Việc nhập, đổi thành những gì bộ nhập cần biết.
- **Dòng 180.** `if (e.code() == ErrorCode.UPSTREAM_FAILED) {`: Kafka mất mạng thì chờ rồi thử lại. Sai cấu hình thì thử một nghìn lần cũng sai, nên tắt.
- **Dòng 183.** [`ImportRunService.giveUp`](#importrunservicegiveup): Việc chạy suốt gặp lỗi mà thử lại cũng vô ích thì tắt hẳn, trừ khi có người đã dừng hoặc cho chạy lại trước đó.
- **Dòng 189.** [`LogTrace.failureMessage`](../shared/chung.md#logtracefailuremessage): Câu báo cho người dùng khi gặp lỗi không lường trước.

### `LiveImports.look`

Dừng nếu lần chạy này không còn được phép chạy.

*Ai gọi: [`LiveImports.run`](#liveimportsrun), [`LiveImports.LiveProgress.report`](#liveimportsliveprogressreport).*

```java 196
private void look(long run) {
    if (!started
            || runs.findById(run)
                    .filter(now -> now.status() == Status.RUNNING)
                    .isEmpty()) {
        throw new Stopped();
    }
}
```

- **Dòng 200.** `isEmpty` của `Optional`: có phải là không có giá trị không.

### `LiveImports.LiveProgress`

Sau mỗi đợt: ghi số đếm, xem có ai bấm dừng không, và xóa câu báo lỗi cũ vì đã chạy lại được.

```java 206
private final class LiveProgress implements Importer.Progress {
    private final long run;
    private final ImportRunner.Counter counter;
    private boolean showsProblem;
```

- **Dòng 206.** `implements`: `Importer.Progress`.
- **Dòng 208.** `counter`: [`ImportRunner.Counter`](#importrunnerjava). Ghi số đếm của một lần chạy xuống SQL, nhiều nhất mỗi giây một lần.

### `LiveImports.LiveProgress (tạo)`

*Ai gọi: [`LiveImports.attempt`](#liveimportsattempt).*

```java 211
LiveProgress(ImportRun run) {
    this.run = run.id();
    this.counter = new ImportRunner.Counter(runs, run.id(), 0);
    this.showsProblem = run.message() != null;
}
```

### `LiveImports.LiveProgress.report`

*Làm theo lời hứa của [`Importer.Progress.report`](nap.md#importerprogress). Ai gọi: [`Importer.Run.run`](nap.md#importerrunrun), [`Importer.Run.pass`](nap.md#importerrunpass).*

```java 217
@Override
public void report(Importer.State state, int percent) {
    if (!counter.count(state, percent) && started) {
        return;
    }
    look(run);
    if (showsProblem) {
        runs.say(run, null, LocalDateTime.now());
        showsProblem = false;
    }
}
```

- **Dòng 219.** [`ImportRunner.Counter.count`](#importrunnercountercount): Trả về false nếu vừa rồi đã ghi nên lần này bỏ qua.

### `LiveImports.service`

```java 49
private final ImportRunService service;
```

### `LiveImports.jobs`

```java 50
private final ImportJobRepository jobs;
```

### `LiveImports.runs`

```java 51
private final ImportRunRepository runs;
```

### `LiveImports.datasources`

```java 52
private final DatasourceRepository datasources;
```

### `LiveImports.graphs`

```java 53
private final GraphCatalog graphs;
```

### `LiveImports.importer`

```java 54
private final Importer importer;
```

### `LiveImports.retryAfter`

```java 55
private final long retryAfter;
```

### `LiveImports.threads`

```java 56
private final Map<Long, Thread> threads = new ConcurrentHashMap<>();
```

- **Dòng 56.** Số hiệu việc → luồng đang chạy nó.

### `LiveImports.started`

```java 57
private volatile boolean started;
```

- **Dòng 57.** `volatile`: một luồng đổi thì luồng khác thấy ngay.

## `ImportJob.java`

*Dòng của bảng SQL, 43 dòng, `ingest/job/domain/ImportJob.java`.*

Một việc nhập: đọc nguồn nào, thành đỉnh và cạnh gì, khi nào chạy.

*Việc nhập* là bản khai báo, dùng được nhiều lần. [`ImportRun`](#importrunjava) là một lần làm theo bản đó.

- `mapping`: cột nào thành thuộc tính nào, dạng JSON
- `onlyNew`: mỗi lần chạy chỉ đọc phần mới thêm từ lần trước
- `enabled`: lịch đang bật; với LIVE là đang theo dõi nguồn
- `creator`: người lưu lần cuối, lịch chạy với quyền của họ

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 15
@Table
public record ImportJob(
        @Id Long id,
        long graphId,
        String name,
        long datasourceId,
        String mapping,
        boolean onlyNew,
        Schedule schedule,
        String cron,
        boolean enabled,
        LocalDateTime nextAt,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
```

- **Dòng 15.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `import_job`.
- **Dòng 17.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `ImportJob.Schedule`

Khi nào thì công việc tự chạy.

```java 31
public enum Schedule {
    /** Chỉ chạy khi có người bấm. */
    MANUAL,
    CRON,
    /** Chạy suốt, có dữ liệu mới là nhập ngay. */
    LIVE
}
```

- **Dòng 31.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `ImportJob.due`

Đã tới giờ hẹn.

*Ai gọi: [`ImportRunService.startPlanned`](#importrunservicestartplanned).*

```java 40
public boolean due(LocalDateTime now) {
    return enabled && nextAt != null && !nextAt.isAfter(now);
}
```

## `ImportRun.java`

*Dòng của bảng SQL, 42 dòng, `ingest/job/domain/ImportRun.java`.*

Một lần chạy của một việc nhập.

- `taskId`: tác vụ nền đang làm việc này, null nếu là việc chạy suốt
- `rowsFailed`: số dòng không nhập được
- `progress`: phần trăm, -1 là không biết
- `message`: vì sao dừng, hoặc đang gặp trục trặc gì

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 15
@Table
public record ImportRun(
        @Id Long id,
        long jobId,
        Status status,
        Long taskId,
        long rowsRead,
        long rowsFailed,
        long vertices,
        long edges,
        int progress,
        String message,
        String creator,
        LocalDateTime startedAt,
        LocalDateTime updatedAt) {
```

- **Dòng 15.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `import_run`.
- **Dòng 17.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `ImportRun.Status`

Lần chạy này đang ở đâu.

```java 31
public enum Status {
    WAITING,
    RUNNING,
    SUCCESS,
    FAILED,
    STOPPED;
```

### `ImportRun.Status.finished`

*Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`ImportRunRepository.active`](#importrunrepositoryactive). Kiểm thử gọi thẳng: `Sheets`.*

```java 38
public boolean finished() {
    return this != WAITING && this != RUNNING;
}
```

- **Dòng 39.** `return this != WAITING && this != RUNNING;`: `enum` trong Java chứa được cả hàm. Hỏi `status.finished()` rõ hơn liệt kê ở từng nơi.

## `ImportJobRepository.java`

*Repository, 47 dòng, `ingest/job/persistence/ImportJobRepository.java`.*

Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần.

Đọc ghi bảng `import_job`. `hold` giữ một dòng rồi trả bản mới nhất; có câu riêng để tìm việc tới giờ chạy.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`ImportJob`](#importjobjava).

### Khai báo

```java 12
public interface ImportJobRepository extends ListCrudRepository<ImportJob, Long> {
    List<ImportJob> findByGraphIdOrderByIdDesc(long graphId);

    Optional<ImportJob> findByGraphIdAndName(long graphId, String name);

    List<ImportJob> findByScheduleAndEnabled(ImportJob.Schedule schedule, boolean enabled);

    List<ImportJob> findByEnabledTrueAndNextAtLessThanEqual(LocalDateTime now);

    /**
     * Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. Từ đây về sau chỉ được dùng bản này, bản đọc trước đó có
     * thể đã cũ.
     */
    @Query("select * from import_job where id = :id for update")
    Optional<ImportJob> hold(long id);

    @Query("select * from import_job where creator = :username order by id for update")
    List<ImportJob> holdOf(String username);

    @Modifying
    @Query("update import_job set next_at = :next where id = :id")
    void next(long id, LocalDateTime next);

    @Modifying
    @Query("update import_job set enabled = :enabled where id = :id")
    void enable(long id, boolean enabled);

    /** Lịch chạy với quyền của người này nên không chạy được nữa. */
    @Modifying
    @Query("update import_job set creator = '(đã xóa)', enabled = false where creator = :username")
    void forget(String username);

    @Modifying
    @Query("delete from import_job where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
```

- **Dòng 12.** `extends`: `ListCrudRepository<ImportJob, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findByGraphIdOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_job where graph_id = :graphId order by id desc`. Ai gọi: [`ImportService.list`](#importservicelist).
- **Dòng 15.** `findByGraphIdAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_job where graph_id = :graphId and name = :name`. Ai gọi: [`ImportService.save`](#importservicesave).
- **Dòng 17.** `findByScheduleAndEnabled`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_job where schedule = :schedule and enabled = :enabled`. Ai gọi: [`LiveImports.start`](#liveimportsstart).
- **Dòng 19.** `findByEnabledTrueAndNextAtLessThanEqual(LocalDateTime now);`: Tên hàm chính là câu hỏi: đang bật **và** giờ hẹn không muộn hơn bây giờ. Spring Data đọc tên rồi tự viết SQL. `findByEnabledTrueAndNextAtLessThanEqual`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_job where enabled = true and next_at <= :now`. Ai gọi: [`ImportScheduler.run`](#importschedulerrun-2).
- **Dòng 25.** [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:id` lấy từ tham số cùng tên.
- **Dòng 26.** `hold`. Ai gọi: [`ImportRunService.giveUp`](#importrunservicegiveup), [`ImportService.hold`](#importservicehold).
- **Dòng 28.** `order by id for update`: Khóa nhiều dòng thì luôn khóa theo một thứ tự. Hai giao dịch khóa ngược thứ tự nhau sẽ chờ nhau mãi (*deadlock*). [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:username` lấy từ tham số cùng tên.
- **Dòng 29.** `holdOf`. Ai gọi: [`ImportService.onAccountDeleted`](#importserviceonaccountdeleted).
- **Dòng 31.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 32.** [`@Query`](../annotation.md#query) `:next`, `:id` lấy từ tham số cùng tên.
- **Dòng 33.** `next`. Ai gọi: [`ImportRunService.startPlanned`](#importrunservicestartplanned).
- **Dòng 35.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 36.** [`@Query`](../annotation.md#query) `:enabled`, `:id` lấy từ tham số cùng tên.
- **Dòng 37.** `enable`. Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`ImportRunService.stop`](#importrunservicestop), [`ImportRunService.giveUp`](#importrunservicegiveup).
- **Dòng 40.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 41.** `enabled = false`: Lịch chạy bằng quyền của người đã bị xóa thì phải tắt, không thì đó là lối vào sau lưng. [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.
- **Dòng 42.** `forget`. Ai gọi: [`ImportService.onAccountDeleted`](#importserviceonaccountdeleted).
- **Dòng 44.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 45.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 46.** `deleteByGraph`. Ai gọi: [`ImportService.onGraphDeleted`](#importserviceongraphdeleted).

## `ImportRunRepository.java`

*Repository, 89 dòng, `ingest/job/persistence/ImportRunRepository.java`.*

Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong. Dừng rồi chạy tiếp thì lần chạy được giao cho tác vụ khác, và tác vụ cũ còn sót lại không đổi được gì nữa: `task` phải đúng là tác vụ đang giữ nó, 0 nếu là việc chạy suốt.

Mọi câu `update` ở đây đều có điều kiện "và vẫn còn đang chạy". Cách này tên là *Compare-And-Set*: chỉ đổi khi trạng thái còn đúng như mình nghĩ. Số dòng trả về cho biết có đổi được không.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`ImportRun`](#importrunjava).

### Khai báo

```java 16
public interface ImportRunRepository extends ListCrudRepository<ImportRun, Long> {
    List<ImportRun> findByJobIdOrderByIdDesc(long jobId);

    Optional<ImportRun> findFirstByJobIdOrderByIdDesc(long jobId);
```

- **Dòng 16.** `extends`: `ListCrudRepository<ImportRun, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 17.** `findByJobIdOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_run where job_id = :jobId order by id desc`. Ai gọi: [`ImportRunService.list`](#importrunservicelist), [`ImportService.delete`](#importservicedelete).
- **Dòng 19.** `findFirstByJobIdOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from import_run where job_id = :jobId order by id desc limit 1`. Ai gọi: [`ImportRunService.start`](#importrunservicestart), [`LiveImports.run`](#liveimportsrun), [`ImportRunRepository.active`](#importrunrepositoryactive).

### `ImportRunRepository.active`

Lần chạy chưa xong của việc này.

*Ai gọi: [`ImportRunService.startPlanned`](#importrunservicestartplanned), [`ImportRunService.stop`](#importrunservicestop), [`ImportService.holdIdle`](#importserviceholdidle), [`ImportService.onAccountDeleted`](#importserviceonaccountdeleted).*

```java 22
default Optional<ImportRun> active(long jobId) {
    return findFirstByJobIdOrderByIdDesc(jobId).filter(run -> !run.status().finished());
}
```

### `ImportRunRepository.latest`

*Ai gọi: [`ImportRunService.latest`](#importrunservicelatest).*

```java 26
@Query("""
        select r.*
        from import_run r
        join (select max(id) as id from import_run group by job_id) latest on latest.id = r.id
        join import_job j on j.id = r.job_id
        where j.graph_id = :graphId
        """)
List<ImportRun> latest(long graphId);
```

- **Dòng 26.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 29.** `select max(id) as id from import_run group by job_id`: Lần chạy mới nhất của mỗi việc, lấy trong một câu.

### `ImportRunRepository.again`

*Ai gọi: [`ImportRunService.start`](#importrunservicestart).*

```java 38
@Modifying
@Query("""
        update import_run
        set status = 'WAITING', task_id = :taskId, message = null, creator = :creator, updated_at = :now
        where id = :id
        """)
void again(long id, Long taskId, String creator, LocalDateTime now);
```

- **Dòng 38.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 39.** [`@Query`](../annotation.md#query) `:taskId`, `:creator`, `:now`, `:id` lấy từ tham số cùng tên.
- **Dòng 41.** `set status = 'WAITING', task_id = :taskId`: Chạy tiếp thì giao lần chạy cho tác vụ mới. Từ đây tác vụ cũ, nếu còn sót, không ghi được gì nữa.

### `ImportRunRepository.running`

*Ai gọi: [`ImportRunner.run`](#importrunnerrun), [`LiveImports.run`](#liveimportsrun).*

```java 46
@Modifying
@Query("""
        update import_run
        set status = 'RUNNING', updated_at = :now
        where id = :id
          and coalesce(task_id, 0) = :task
          and status in ('WAITING', 'RUNNING')
        """)
int running(long id, long task, LocalDateTime now);
```

- **Dòng 46.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 47.** [`@Query`](../annotation.md#query) `:now`, `:id`, `:task` lấy từ tham số cùng tên.
- **Dòng 51.** `coalesce(task_id, 0) = :task`: `coalesce` lấy giá trị đầu tiên không rỗng. Trong SQL, `null = null` không đúng, nên phải đổi null thành 0 rồi mới so.

### `ImportRunRepository.count`

Số đếm thì lúc nào cũng ghi, vì đợt cuối có thể xong ngay sau khi có người bấm dừng.

*Ai gọi: [`ImportRunner.Counter.flush`](#importrunnercounterflush).*

```java 57
@Modifying
@Query("""
        update import_run
        set rows_read = :read, rows_failed = :failed, vertices = :vertices, edges = :edges,
          progress = :progress, updated_at = :now
        where id = :id
          and coalesce(task_id, 0) = :task
        """)
void count(long id, long task, long read, long failed, long vertices, long edges, int progress, LocalDateTime now);
```

- **Dòng 57.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 58.** [`@Query`](../annotation.md#query) `:read`, `:failed`, `:vertices`, `:edges`, `:progress`, `:now`, `:id`, `:task` lấy từ tham số cùng tên.

### `ImportRunRepository.finish`

*Ai gọi: [`ImportRunner.run`](#importrunnerrun), [`ImportRunner.failed`](#importrunnerfailed), [`ImportRunService.stop`](#importrunservicestop), [`ImportRunService.giveUp`](#importrunservicegiveup), [`ImportService.onAccountDeleted`](#importserviceonaccountdeleted).*

```java 71
@Modifying
@Query("""
        update import_run
        set status = :status, message = :message, updated_at = :now
        where id = :id
          and coalesce(task_id, 0) = :task
          and status in ('WAITING', 'RUNNING')
        """)
int finish(long id, long task, ImportRun.Status status, String message, LocalDateTime now);
```

- **Dòng 71.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 72.** [`@Query`](../annotation.md#query) `:status`, `:message`, `:now`, `:id`, `:task` lấy từ tham số cùng tên.

### `ImportRunRepository.stopByTask`

*Ai gọi: [`ImportRunService.onTaskCancelled`](#importrunserviceontaskcancelled).*

```java 81
@Modifying
@Query("""
        update import_run
        set status = 'STOPPED', updated_at = :now
        where task_id = :taskId
          and status in ('WAITING', 'RUNNING')
        """)
void stopByTask(long taskId, LocalDateTime now);
```

- **Dòng 81.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 82.** [`@Query`](../annotation.md#query) `:now`, `:taskId` lấy từ tham số cùng tên.

### `ImportRunRepository.idsByGraph`

```java 35
@Query("select r.id from import_run r join import_job j on j.id = r.job_id where j.graph_id = :graphId")
List<Long> idsByGraph(long graphId);
```

- **Dòng 35.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.

### `ImportRunRepository.say`

```java 67
@Modifying
@Query("update import_run set message = :message, updated_at = :now where id = :id")
void say(long id, String message, LocalDateTime now);
```

- **Dòng 67.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 68.** [`@Query`](../annotation.md#query) `:message`, `:now`, `:id` lấy từ tham số cùng tên.

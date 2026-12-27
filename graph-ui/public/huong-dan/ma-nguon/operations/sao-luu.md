# Sao lưu và khôi phục

Thuộc module [`operations`](../operations.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`BackupController.java`](#backupcontrollerjava) | Controller | Sao lưu, khôi phục, lịch sao lưu và dọn kho. |
| [`BackupFiles.java`](#backupfilesjava) | Bean | Các file sao lưu trên đĩa. |
| [`BackupPlans.java`](#backupplansjava) | Service | Sao lưu theo lịch. |
| [`BackupService.java`](#backupservicejava) | Service | Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại. |
| [`BackupTasks.java`](#backuptasksjava) | Cấu hình Spring | Những việc vận hành chạy ở nền: sao lưu, khôi phục, dọn kho. |
| [`GraphSnapshots.java`](#graphsnapshotsjava) | Bean | Chụp cả một đồ thị ở đúng một thời điểm, và đặt lại một đồ thị theo bản đã chụp. |
| [`Backup.java`](#backupjava) | Dòng của bảng SQL | Một bản sao lưu đã xong. |
| [`BackupPlan.java`](#backupplanjava) | Dòng của bảng SQL | Lịch sao lưu của một đồ thị. |
| [`BackupPlanRepository.java`](#backupplanrepositoryjava) | Repository | Lịch sao lưu tự động của từng đồ thị. |
| [`BackupRepository.java`](#backuprepositoryjava) | Repository | Các bản sao lưu đã có. |

## `BackupController.java`

*Controller, 188 dòng, `operations/backup/web/BackupController.java`.*

Sao lưu, khôi phục, lịch sao lưu và dọn kho.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Spring MVC: `ContentDisposition` (tên file khi tải xuống), `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `MediaType` (kiểu nội dung như JSON), `ResponseEntity` (câu trả lời kèm mã và phần đầu), `StreamingResponseBody` (gửi file lớn dần dần, không giữ hết trong bộ nhớ).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`BackupPlans`](#backupplansjava), [`BackupService`](#backupservicejava), [`Backup`](#backupjava), [`BackupPlan`](#backupplanjava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 41
@RestController
@RequestMapping(ApiPaths.SPACE)
class BackupController {
    private final BackupService backups;
    private final BackupPlans plans;
    private final GraphCatalog graphs;
    private final BackgroundTasks tasks;

    BackupController(BackupService backups, BackupPlans plans, GraphCatalog graphs, BackgroundTasks tasks) {
        this.backups = backups;
        this.plans = plans;
        this.graphs = graphs;
        this.tasks = tasks;
    }
```

- **Dòng 41.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 42.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACE`.
- **Dòng 44.** `backups`: [`BackupService`](#backupservicejava). Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 45.** `plans`: [`BackupPlans`](#backupplansjava). Sao lưu theo lịch.
- **Dòng 46.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 47.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 49.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 50.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `BackupController.RestoreForm`

- `graph`: tên đồ thị nhận dữ liệu, để trống là đúng đồ thị cũ

```java 57
record RestoreForm(String graph, String nickname, boolean replace) {}
```

- **Dòng 57.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `BackupController.PlanForm`

```java 59
record PlanForm(String cron, int keep) {}
```

### `BackupController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/backups`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 61
@Allow.SpaceAdmin
@GetMapping("/backups")
Object page(@PathVariable String space, @RequestParam(defaultValue = "") String graph, Paging paging) {
    List<String> alive = graphs.list(space).stream().map(Graph::name).toList();
    return backups.page(space, graph, paging).map(backup -> {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", backup.id());
        view.put("graph", backup.graph());
        view.put("nickname", backup.nickname());
        view.put("graph_exists", alive.contains(backup.graph()));
        view.put("size", backup.size());
        view.put("automatic", backup.automatic());
        view.put("creator", backup.creator());
        view.put("created_at", backup.createdAt());
        return view;
    });
}
```

- **Dòng 61.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 62.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/backups`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 63.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestParam`](../annotation.md#requestparam) trên `graph`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 64.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`GraphCatalog.list`](../catalog/hop-dong.md#graphcatalogjava): Những đồ thị trong không gian mà người hiện tại được xem, dù chỉ một phần. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 65.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 70.** `view.put("graph_exists", alive.contains(backup.graph()));`: Để giao diện nói "đồ thị này đã bị xóa".

### `BackupController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/backups`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 79
@Audit("Sao lưu đồ thị")
@Allow.SpaceAdmin
@PostMapping("/graphs/{graph}/backups")
Object create(@PathVariable String space, @PathVariable String graph) {
    return started(backups.start(graphs.get(space, graph), false), graph);
}
```

- **Dòng 79.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sao lưu đồ thị".
- **Dòng 80.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 81.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/graphs/{graph}/backups`, tính tiếp từ địa chỉ gốc của controller.

### `BackupController.restore`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/backups/{id}/restore`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 86
@Audit("Khôi phục đồ thị")
@Allow.SpaceAdmin
@PostMapping("/backups/{id}/restore")
Object restore(@PathVariable String space, @PathVariable long id, @RequestBody RestoreForm form) {
    Backup backup = backups.get(space, id);
    about(backup.title());
    Task task = backups.startRestore(backup, form.graph(), form.nickname(), form.replace());
    return started(task, graphs.find(task.graphId()).orElseThrow().name());
}
```

- **Dòng 86.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Khôi phục đồ thị".
- **Dòng 87.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 88.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/backups/{id}/restore`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 89.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 91.** [`Backup.title`](#backuptitle): Tên cho người đọc: của đồ thị nào, lúc nào.
- **Dòng 93.** `graphs.find(task.graphId()).orElseThrow().name()`: Có thể vừa tạo ra một đồ thị mới. Trả tên về để giao diện mở đúng chỗ. `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `BackupController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/backups/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 96
@Audit("Xóa bản sao lưu")
@Allow.SpaceAdmin
@DeleteMapping("/backups/{id}")
void delete(@PathVariable String space, @PathVariable long id) {
    Backup backup = backups.get(space, id);
    about(backup.title());
    backups.delete(backup);
}
```

- **Dòng 96.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa bản sao lưu".
- **Dòng 97.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 98.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/backups/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `BackupController.download`

Tải về, để cất ở nơi khác.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/backups/{id}/file`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 106
@Allow.SpaceAdmin
@GetMapping("/backups/{id}/file")
ResponseEntity<StreamingResponseBody> download(@PathVariable String space, @PathVariable long id) {
    Backup backup = backups.get(space, id);
    Path file = backups.file(backup);
    return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .contentLength(backup.size())
            .header(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment()
                            .filename(backup.file(), StandardCharsets.UTF_8)
                            .build()
                            .toString())
            .body(out -> Files.copy(file, out));
}
```

- **Dòng 106.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 107.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/backups/{id}/file`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 108.** `StreamingResponseBody`: Vừa đọc file vừa gửi, không nạp cả file vào bộ nhớ.
- **Dòng 116.** `ContentDisposition.attachment()`: Bảo trình duyệt lưu thành file thay vì mở ra.
- **Dòng 120.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `BackupController.upload`

Nhận bản sao lưu từ máy chủ khác; nội dung yêu cầu chính là file. Chỉ quản trị hệ thống được làm, vì file này được mở thẳng bằng RocksDB nên phải tin được nguồn gốc của nó.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/backups`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 127
@Audit("Tải lên bản sao lưu")
@Allow.SuperAdmin
@PostMapping(path = "/backups", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
Object upload(@PathVariable String space, HttpServletRequest request) throws IOException {
    return Map.of("id", backups.upload(space, request.getInputStream()).id());
}
```

- **Dòng 127.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tải lên bản sao lưu".
- **Dòng 128.** `@Allow.SuperAdmin`: Chặt hơn các việc khác trong lớp này. File được mở thẳng bằng RocksDB, một thư viện C++, nên chỉ nhận từ người đáng tin. [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 129.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/backups`, tính tiếp từ địa chỉ gốc của controller. `consumes` chỉ nhận đúng kiểu nội dung đó.
- **Dòng 131.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. [`BackupService.upload`](#backupserviceupload): Nhận bản sao lưu lấy từ máy chủ khác.

### `BackupController.plan`

Lịch sao lưu và lần chạy gần nhất. Chưa đặt lịch thì `cron` là chữ trống.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/backup-plan`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này; và [`BackupController.plan`](#backupcontrollerplan-2).*

```java 135
@Allow.SpaceAdmin
@GetMapping("/graphs/{graph}/backup-plan")
Object plan(@PathVariable String space, @PathVariable String graph) {
    Graph found = graphs.get(space, graph);
    BackupPlan plan = plans.find(found).orElse(null);
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("cron", plan == null ? "" : plan.cron());
    view.put("keep", plan == null ? 7 : plan.keep());
    view.put("next_at", plan == null ? null : plan.nextAt());
    view.put(
            "last",
            tasks.last(found, BackupService.BACKUP)
                    .map(BackupController::last)
                    .orElse(null));
    return view;
}
```

- **Dòng 135.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 136.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/graphs/{graph}/backup-plan`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 139.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.
- **Dòng 141.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 142.** `plan == null ? 7 : plan.keep()`: Chưa đặt lịch thì gợi ý sẵn "giữ 7 bản".
- **Dòng 146.** [`BackgroundTasks.last`](../task/tac-vu.md#backgroundtasksjava): Tác vụ gửi gần đây nhất của một loại, hoặc rỗng nếu chưa có.
- **Dòng 147.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `BackupController.plan (2)`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/backup-plan`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 152
@Audit("Đặt lịch sao lưu")
@Allow.SpaceAdmin
@PutMapping("/graphs/{graph}/backup-plan")
Object plan(@PathVariable String space, @PathVariable String graph, @RequestBody PlanForm form) {
    plans.save(graphs.get(space, graph), form.cron(), form.keep());
    return plan(space, graph);
}
```

- **Dòng 152.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đặt lịch sao lưu".
- **Dòng 153.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 154.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/graphs/{graph}/backup-plan`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 157.** [`BackupController.plan`](#backupcontrollerplan): Lịch sao lưu và lần chạy gần nhất.

### `BackupController.deletePlan`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/backup-plan`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 160
@Audit("Bỏ lịch sao lưu")
@Allow.SpaceAdmin
@DeleteMapping("/graphs/{graph}/backup-plan")
void deletePlan(@PathVariable String space, @PathVariable String graph) {
    plans.delete(graphs.get(space, graph));
}
```

- **Dòng 160.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ lịch sao lưu".
- **Dòng 161.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 162.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/graphs/{graph}/backup-plan`, tính tiếp từ địa chỉ gốc của controller.

### `BackupController.compact`

Dọn phần đã xóa trên đĩa và xếp lại file cho nhanh. RocksDB vẫn tự làm dần, gọi tay chỉ để có kết quả ngay.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/compact`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 168
@Audit("Dọn kho dữ liệu")
@Allow.SpaceAdmin
@PostMapping("/graphs/{graph}/compact")
Object compact(@PathVariable String space, @PathVariable String graph) {
    Graph found = graphs.get(space, graph);
    return started(backups.startCompact(found), graph);
}
```

- **Dòng 168.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dọn kho dữ liệu".
- **Dòng 169.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 170.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/graphs/{graph}/compact`, tính tiếp từ địa chỉ gốc của controller.

### `BackupController.started`

*Ai gọi: [`BackupController.create`](#backupcontrollercreate), [`BackupController.restore`](#backupcontrollerrestore), [`BackupController.compact`](#backupcontrollercompact).*

```java 176
private static Map<String, Object> started(Task task, String graph) {
    return Map.of("task_id", task.id(), "graph", graph);
}
```

### `BackupController.last`

*Ai gọi: [`BackupController.plan`](#backupcontrollerplan).*

```java 180
private static Map<String, Object> last(Task task) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("task_id", task.id());
    view.put("status", task.status());
    view.put("error", task.status() == Task.Status.FAILED ? task.result() : null);
    view.put("updated_at", task.updatedAt());
    return view;
}
```

- **Dòng 184.** `task.status() == Task.Status.FAILED ? task.result() : null`: Cột `result` chứa kết quả khi xong và lý do khi hỏng.

## `BackupFiles.java`

*Bean, 279 dòng, `operations/backup/application/BackupFiles.java`.*

Các file sao lưu trên đĩa. Mỗi bản là một file zip: `manifest.json` nói đây là đồ thị nào, `schema.json` là schema, còn `data/` là các file của kho RocksDB.

Một bản sao lưu là một file zip bình thường, mở được bằng công cụ nào cũng được:

```text
DEFAULT-ban_hang-20260131-020000-3f9a1c22.zip
├── manifest.json     đồ thị nào, chụp lúc nào, định dạng số mấy
├── schema.json       các loại đỉnh, loại cạnh
└── data/             file của RocksDB, chép nguyên
```

**Mượn từ thư viện**

- Đọc ghi dòng byte: `ByteArrayOutputStream` (gom byte ghi ra vào bộ nhớ), `EOFException` (đọc tới hết file mà vẫn còn cần), `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `OutputStream` (dòng byte để ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file), `StandardCopyOption` (lựa chọn khi chép: ghi đè, chuyển một phát).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Hàm truyền như giá trị: `IntConsumer` (nhận một số nguyên).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Nén: `CheckedInputStream` (vừa đọc vừa tính tổng kiểm), `Deflater` (bộ nén), `ZipEntry` (một file bên trong file zip), `ZipException` (file zip hỏng), `ZipFile` (mở file zip để đọc), `ZipOutputStream` (ghi ra file zip).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`Backup`](#backupjava).

### Khai báo

```java 43
@Component
class BackupFiles {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    /** Cách xếp file hiện nay. Sau này đổi thì tăng lên, để máy chủ cũ biết mình không đọc được. */
    private static final int FORMAT = 1;

    private static final String MANIFEST = "manifest.json";
    private static final String SCHEMA = "schema.json";
    private static final String DATA = "data/";
    /** File đang viết dở. */
    static final String PARTIAL = ".part";
```

- **Dòng 43.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 45.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 46.** `TIME`: đọc và viết ngày giờ theo mẫu.
- **Dòng 71.** `directory`: đường dẫn tới một file.

### `BackupFiles.Manifest`

```java 56
record Manifest(
        int format,
        String space,
        String graph,
        String nickname,
        LocalDateTime createdAt,
        Map<String, Object> variables) {
```

- **Dòng 57.** `int format`: Số của định dạng, đọc đầu tiên để biết có hiểu phần sau không.

### `BackupFiles.Manifest (tạo)`

*Ai gọi: [`BackupService.upload`](#backupserviceupload), [`GraphSnapshots.capture`](#graphsnapshotscapture).*

```java 63
Manifest(String space, String graph, String nickname, LocalDateTime createdAt, Map<String, Object> variables) {
    this(FORMAT, space, graph, nickname, createdAt, variables);
}
```

### `BackupFiles.Partial`

Một file đã viết xong nhưng chưa mang tên thật, để file hỏng không bao giờ bị nhầm là bản sao lưu.

```java 69
record Partial(Path path, String name) {}
```

- **Dòng 69.** `Path path, String name`: `path` là nơi đang viết, `name` là tên sẽ mang khi xong.

### `BackupFiles (tạo)`

*Kiểm thử gọi thẳng: `BackupFilesTest`.*

```java 73
BackupFiles(@Value("${graph.backup.directory:./data/backups}") String directory) {
    this.directory = Path.of(directory).toAbsolutePath().normalize();
}
```

- **Dòng 73.** [`@Value`](../annotation.md#value) trên `directory`: Lấy cài đặt `graph.backup.directory`, không đặt thì lấy `./data/backups`.
- **Dòng 74.** `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `BackupFiles.createDirectory`

*Ai gọi: Spring, ngay sau khi tạo đối tượng. Kiểm thử gọi thẳng: `BackupFilesTest`.*

```java 77
@PostConstruct
void createDirectory() throws IOException {
    Files.createDirectories(directory);
}
```

- **Dòng 77.** [`@PostConstruct`](../annotation.md#postconstruct) Chạy một lần khi đối tượng vừa tạo xong.
- **Dòng 79.** `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi.

### `BackupFiles.onLeadershipTaken`

Máy chủ dừng đột ngột thì file viết dở còn lại, không dùng được nữa. Chỉ dọn khi đã là máy chính: trong cụm, các máy dùng chung thư mục này, nên một máy vừa khởi động mà dọn là xóa mất file máy chính đang viết.

*Ai gọi: Spring, khi có sự kiện.*

```java 86
@EventListener(LeadershipTaken.class)
void onLeadershipTaken() throws IOException {
    deletePartial();
}
```

- **Dòng 86.** `@EventListener(LeadershipTaken.class)`: Chỉ máy chính được dọn. [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = LeadershipTaken`, ngay trong giao dịch của bên phát.

### `BackupFiles.deletePartial`

*Ai gọi: [`BackupFiles.onLeadershipTaken`](#backupfilesonleadershiptaken). Kiểm thử gọi thẳng: `BackupFilesTest`.*

```java 91
void deletePartial() throws IOException {
    try (Stream<Path> files = Files.list(directory)) {
        for (Path file :
                files.filter(path -> path.toString().endsWith(PARTIAL)).toList()) {
            Files.delete(file);
        }
    }
}
```

- **Dòng 92.** `list` của `Files`: liệt kê thư mục. Phải đóng lại sau khi dùng. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 94.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `BackupFiles.write`

- `progress`: nhận số phần trăm đã xong, báo lỗi ở đó thì dừng viết

*Ai gọi: [`BackupService.create`](#backupservicecreate).*

```java 101
Partial write(Manifest manifest, String schema, Path data, IntConsumer progress) throws IOException {
    Partial partial = partial(manifest);
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(partial.path));
            Stream<Path> list = Files.list(data)) {
        // Dữ liệu trong kho đã nén sẵn, nén thêm chỉ tốn thời gian.
        zip.setLevel(Deflater.BEST_SPEED);
        add(zip, MANIFEST, JSON.writeValueAsBytes(manifest));
        add(zip, SCHEMA, schema.getBytes(StandardCharsets.UTF_8));
        List<Path> files = list.sorted().toList();
        long total = 0;
        for (Path file : files) {
            total += Files.size(file);
        }
        Copier copier = new Copier(total, progress);
        for (Path file : files) {
            zip.putNextEntry(new ZipEntry(DATA + file.getFileName()));
            try (InputStream in = Files.newInputStream(file)) {
                copier.copy(in, zip);
            }
            zip.closeEntry();
        }
    } catch (IOException | RuntimeException | Error e) {
        Files.deleteIfExists(partial.path);
        throw e;
    }
    return partial;
}
```

- **Dòng 102.** [`BackupFiles.partial`](#backupfilespartial): Tên file có cả giờ và một đoạn ngẫu nhiên, nên hai bản không bao giờ trùng tên.
- **Dòng 103.** Hai thứ mở trong một `try`, tự đóng theo thứ tự ngược lại.
- **Dòng 107.** `writeValueAsBytes` của `ObjectMapper`: viết đối tượng Java thành JSON dạng byte.
- **Dòng 108.** `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.
- **Dòng 109.** `sorted` của `Stream`: sắp thứ tự.
- **Dòng 111.** `for (Path file : files) {`: Cộng trước để tính được phần trăm. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 112.** `size` của `Files`: dung lượng file.
- **Dòng 122.** `} catch (IOException | RuntimeException | Error e) {`: Bắt cả `Error`: hết bộ nhớ giữa chừng cũng phải xóa file dở. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 123.** `deleteIfExists` của `Files`: xóa file nếu có.

### `BackupFiles.receive`

Nhận một file từ ngoài vào, báo lỗi nếu không phải bản sao lưu đọc được.

*Ai gọi: [`BackupService.upload`](#backupserviceupload).*

```java 130
Partial receive(InputStream in) throws IOException {
    Path path = directory.resolve(UUID.randomUUID() + PARTIAL);
    try {
        Files.copy(in, path);
        return new Partial(path, name(manifest(path)));
    } catch (IOException | RuntimeException e) {
        Files.deleteIfExists(path);
        throw e;
    }
}
```

- **Dòng 131.** `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này. `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.
- **Dòng 134.** `return new Partial(path, name(manifest(path)));`: Đọc thử phần mô tả. File linh tinh thì hỏng ngay ở đây.

### `BackupFiles.manifest`

*Ai gọi: [`BackupFiles.receive`](#backupfilesreceive), [`BackupService.startRestore`](#backupservicestartrestore), [`BackupService.upload`](#backupserviceupload), [`BackupService.restore`](#backupservicerestore).*

```java 141
Manifest manifest(Path file) {
    return read(file, zip -> {
        Manifest manifest = JSON.readValue(text(zip, MANIFEST), Manifest.class);
        if (manifest.format() > FORMAT) {
            throw bad("Bản sao lưu này do một phiên bản mới hơn tạo ra, máy chủ này không đọc được");
        }
        return manifest;
    });
}
```

- **Dòng 143.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 144.** `if (manifest.format() > FORMAT) {`: File của phiên bản mới hơn thì nói thẳng là không đọc được, thay vì đọc sai.

### `BackupFiles.schema`

*Ai gọi: [`BackupService.restore`](#backupservicerestore).*

```java 151
String schema(Path file) {
    return read(file, zip -> text(zip, SCHEMA));
}
```

### `BackupFiles.extract`

Bung phần dữ liệu ra một thư mục chưa có.

*Ai gọi: [`BackupService.restore`](#backupservicerestore).*

```java 156
void extract(Path file, Path folder, IntConsumer progress) {
    read(file, zip -> {
        Files.createDirectory(folder);
        List<? extends ZipEntry> entries = zip.stream()
                .filter(entry -> entry.getName().startsWith(DATA))
                .toList();
        Copier copier =
                new Copier(entries.stream().mapToLong(ZipEntry::getSize).sum(), progress);
        for (ZipEntry entry : entries) {
            String name = entry.getName().substring(DATA.length());
            // File từ ngoài vào có thể chứa tên như ../../x để ghi đè chỗ khác.
            if (!name.matches("[A-Za-z0-9_-]+(\\.[a-z]+)?")) {
                throw bad("File sao lưu có phần lạ: %s", entry.getName());
            }
            try (OutputStream out = Files.newOutputStream(folder.resolve(name))) {
                unpack(zip, entry, in -> copier.copy(in, out));
            }
        }
        return null;
    });
}
```

- **Dòng 163.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.
- **Dòng 167.** `if (!name.matches("[A-Za-z0-9_-]+(\\.[a-z]+)?")) {`: Tấn công *zip slip*: trong zip có file tên `../../chay.sh`, bung ra là ghi đè chỗ khác. Chỉ nhận tên đúng kiểu RocksDB. `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 171.** [`BackupFiles.unpack`](#backupfilesunpack): Java không tự so mã kiểm khi đọc file zip, nên phải so ở đây: sai một bit là báo lỗi.

### `BackupFiles.keep`

Cho file mang tên thật, từ đây nó mới là một bản sao lưu.

*Ai gọi: [`BackupService.save`](#backupservicesave).*

```java 179
void keep(Partial partial) throws IOException {
    Files.move(partial.path, directory.resolve(partial.name), StandardCopyOption.ATOMIC_MOVE);
}
```

- **Dòng 180.** `StandardCopyOption.ATOMIC_MOVE`: Đổi tên là một bước không cắt đôi được: hoặc có đủ file, hoặc chưa có gì. `move` của `Files`: đổi tên hoặc chuyển chỗ file.

### `BackupFiles.delete`

*Ai gọi: [`BackupService.deleteLater`](#backupservicedeletelater).*

```java 183
void delete(Path file) {
    try {
        Files.deleteIfExists(file);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

### `BackupFiles.file`

*Ai gọi: [`BackupService.file`](#backupservicefile), [`BackupService.startRestore`](#backupservicestartrestore), [`BackupService.restore`](#backupservicerestore), [`BackupService.deleteLater`](#backupservicedeletelater).*

```java 191
Path file(Backup backup) {
    return directory.resolve(backup.file());
}
```

### `BackupFiles.partial`

Tên file có cả giờ và một đoạn ngẫu nhiên, nên hai bản không bao giờ trùng tên.

*Ai gọi: [`BackupFiles.write`](#backupfileswrite).*

```java 196
private Partial partial(Manifest manifest) throws IOException {
    Files.createDirectories(directory);
    String name = name(manifest);
    return new Partial(directory.resolve(name + PARTIAL), name);
}
```

### `BackupFiles.name`

*Ai gọi: [`BackupFiles.receive`](#backupfilesreceive), [`BackupFiles.partial`](#backupfilespartial).*

```java 202
private static String name(Manifest manifest) {
    for (String part : new String[] {manifest.space(), manifest.graph()}) {
        if (part == null || !part.matches("[A-Za-z][A-Za-z0-9_]{0,47}")) {
            throw bad("File sao lưu ghi tên đồ thị không hợp lệ");
        }
    }
    return manifest.space() + "-" + manifest.graph() + "-" + TIME.format(manifest.createdAt()) + "-"
            + UUID.randomUUID().toString().substring(0, 8) + ".zip";
}
```

- **Dòng 203.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 204.** Tên này lấy từ file người khác gửi, sắp dùng làm tên file trên đĩa.

### `BackupFiles.ZipWork`

```java 212
private interface ZipWork<T> {
    T run(ZipFile zip) throws IOException;
}
```

- **Dòng 212.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 213.** `run`. Ai gọi: [`BackupFiles.read`](#backupfilesread).

### `BackupFiles.read`

*Ai gọi: [`BackupFiles.manifest`](#backupfilesmanifest), [`BackupFiles.schema`](#backupfilesschema), [`BackupFiles.extract`](#backupfilesextract).*

```java 216
private static <T> T read(Path file, ZipWork<T> work) {
    if (!Files.isRegularFile(file)) {
        throw missing("File sao lưu %s không còn trên máy chủ", file.getFileName());
    }
    try (ZipFile zip = new ZipFile(file.toFile())) {
        return work.run(zip);
    } catch (ZipException | EOFException | JacksonException e) {
        throw bad("File sao lưu bị hỏng hoặc không phải do hệ thống này tạo ra");
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 222.** `} catch (ZipException | EOFException | JacksonException e) {`: Ba kiểu hỏng, một nghĩa: không phải bản sao lưu dùng được.

### `BackupFiles.add`

*Ai gọi: [`BackupFiles.write`](#backupfileswrite).*

```java 229
private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(content);
    zip.closeEntry();
}
```

### `BackupFiles.text`

*Ai gọi: [`BackupFiles.manifest`](#backupfilesmanifest), [`BackupFiles.schema`](#backupfilesschema).*

```java 235
private static String text(ZipFile zip, String name) throws IOException {
    ZipEntry entry = zip.getEntry(name);
    if (entry == null) {
        throw new ZipException("thiếu " + name);
    }
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    unpack(zip, entry, in -> in.transferTo(content));
    return content.toString(StandardCharsets.UTF_8);
}
```

### `BackupFiles.Reading`

```java 245
private interface Reading {
    void read(InputStream in) throws IOException;
}
```

- **Dòng 246.** `read`. Ai gọi: [`BackupFiles.unpack`](#backupfilesunpack).

### `BackupFiles.unpack`

Java không tự so mã kiểm khi đọc file zip, nên phải so ở đây: sai một bit là báo lỗi.

*Ai gọi: [`BackupFiles.extract`](#backupfilesextract), [`BackupFiles.text`](#backupfilestext).*

```java 250
private static void unpack(ZipFile zip, ZipEntry entry, Reading reading) throws IOException {
    try (CheckedInputStream in = new CheckedInputStream(zip.getInputStream(entry), new CRC32())) {
        reading.read(in);
        if (in.getChecksum().getValue() != entry.getCrc()) {
            throw new ZipException("sai mã kiểm của " + entry.getName());
        }
    }
}
```

- **Dòng 251.** Vừa đọc vừa tính mã kiểm, đọc xong thì so với mã ghi trong zip.

### `BackupFiles.Copier`

Chép nhiều file và báo đã được bao nhiêu phần trăm của tất cả.

```java 260
private static final class Copier {
    private final byte[] buffer = new byte[1 << 16];
    private final long total;
    private final IntConsumer progress;
    private long done;
```

- **Dòng 261.** `private final byte[] buffer = new byte[1 << 16];`: 64 KB, dùng lại cho mọi file. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 263.** `progress`: nhận một số nguyên.

### `BackupFiles.Copier (tạo)`

*Ai gọi: [`BackupFiles.write`](#backupfileswrite), [`BackupFiles.extract`](#backupfilesextract).*

```java 266
Copier(long total, IntConsumer progress) {
    this.total = Math.max(total, 1);
    this.progress = progress;
}
```

- **Dòng 267.** `Math.max(total, 1)`: Tránh chia cho 0 khi kho trống. `max` của `Math`: lấy số lớn hơn.

### `BackupFiles.Copier.copy`

*Ai gọi: [`BackupFiles.write`](#backupfileswrite), [`BackupFiles.extract`](#backupfilesextract).*

```java 271
void copy(InputStream in, OutputStream out) throws IOException {
    for (int size; (size = in.read(buffer)) > 0; ) {
        out.write(buffer, 0, size);
        done += size;
        progress.accept((int) Math.min(99, done * 100 / total));
    }
}
```

- **Dòng 272.** `for (int size; (size = in.read(buffer)) > 0; ) {`: Đọc tới khi hết. `size` là số byte thật sự đọc được lần này.
- **Dòng 275.** `Math.min(99, done * 100 / total)`: Dừng ở 99: còn phải ghi SQL nữa mới thật sự xong. `min` của `Math`: lấy số nhỏ hơn.

### `BackupFiles.directory`

```java 71
private final Path directory;
```

## `BackupPlans.java`

*Service, 119 dòng, `operations/backup/application/BackupPlans.java`.*

Sao lưu theo lịch. Mỗi đồ thị có nhiều nhất một lịch.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphVersion`](../catalog/hop-dong.md#graphversionjava), [`BackupPlan`](#backupplanjava), [`BackupPlanRepository`](#backupplanrepositoryjava), [`Cron`](../shared/chung.md#cronjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava).

### Khai báo

```java 25
@Service
public class BackupPlans {
    private static final Logger LOG = LoggerFactory.getLogger(BackupPlans.class);
    private static final int MOST = 100;

    private final BackupPlanRepository plans;
    private final BackupService backups;
    private final GraphCatalog graphs;
    private final GraphVersion versions;
    private final BackgroundTasks tasks;
    private final TransactionTemplate transaction;

    BackupPlans(
            BackupPlanRepository plans,
            BackupService backups,
            GraphCatalog graphs,
            GraphVersion versions,
            BackgroundTasks tasks,
            TransactionTemplate transaction) {
        this.plans = plans;
        this.backups = backups;
        this.graphs = graphs;
        this.versions = versions;
        this.tasks = tasks;
        this.transaction = transaction;
    }
```

- **Dòng 25.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 27.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 30.** `plans`: [`BackupPlanRepository`](#backupplanrepositoryjava). Lịch sao lưu tự động của từng đồ thị.
- **Dòng 31.** `backups`: [`BackupService`](#backupservicejava). Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại.
- **Dòng 32.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 33.** `versions`: [`GraphVersion`](../catalog/hop-dong.md#graphversionjava). Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị.
- **Dòng 34.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 35.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `BackupPlans.find`

*Ai gọi: [`BackupPlans.save`](#backupplanssave), [`BackupTasks.backup`](#backuptasksbackup), [`BackupController.plan`](#backupcontrollerplan).*

```java 52
public Optional<BackupPlan> find(Graph graph) {
    return plans.findByGraphId(graph.id());
}
```

### `BackupPlans.save`

*Ai gọi: [`BackupController.plan`](#backupcontrollerplan-2). Kiểm thử gọi thẳng: `BackupTest`.*

```java 56
@Transactional
public BackupPlan save(Graph graph, String cron, int keep) {
    LocalDateTime next = Cron.next(cron, LocalDateTime.now());
    check(keep >= 1 && keep <= MOST, "Số bản giữ lại phải từ 1 đến %d", MOST);
    versions.nextVersion(graph.id());
    return plans.save(
            new BackupPlan(find(graph).map(BackupPlan::id).orElse(null), graph.id(), cron.strip(), keep, next));
}
```

- **Dòng 56.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 58.** [`Cron.next`](../shared/chung.md#cronnext): Lần chạy kế tiếp sau một thời điểm. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 59.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 60.** `versions.nextVersion(graph.id());`: Giữ dòng của đồ thị trước (luật CHU-14), nên không đặt lịch được cho đồ thị đang bị xóa.
- **Dòng 61.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 62.** `strip` của `String`: bỏ dấu cách ở hai đầu.

### `BackupPlans.delete`

*Ai gọi: [`BackupPlans.onGraphDeleted`](#backupplansongraphdeleted), [`BackupController.deletePlan`](#backupcontrollerdeleteplan).*

```java 65
@Transactional
public void delete(Graph graph) {
    plans.deleteByGraph(graph.id());
}
```

- **Dòng 65.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `BackupPlans.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 70
@EventListener
void onGraphDeleted(GraphDeleted event) {
    delete(event.graph());
}
```

- **Dòng 70.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `BackupPlans.run`

*Ai gọi: bộ hẹn giờ của Spring.*

```java 75
@Scheduled(fixedDelayString = "${graph.backup.check-every:30s}")
void run() {
    run(LocalDateTime.now());
}
```

- **Dòng 75.** Nửa phút ngó một lần. Trong cụm chỉ máy chính chạy. [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 30 giây, đổi được bằng cài đặt `graph.backup.check-every`.
- **Dòng 77.** [`BackupPlans.run`](#backupplansrun-2): Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần.

### `BackupPlans.run (2)`

Máy chủ tắt qua mấy lần hẹn thì khi mở lại chỉ chạy bù một lần.

*Ai gọi: [`BackupPlans.run`](#backupplansrun). Kiểm thử gọi thẳng: `BackupTest`.*

```java 81
void run(LocalDateTime now) {
    for (BackupPlan plan : plans.findByNextAtLessThanEqual(now)) {
        try {
            transaction.executeWithoutResult(_ -> startPlanned(plan.id(), now));
        } catch (RuntimeException e) {
            LOG.error("Không gửi được việc sao lưu theo lịch {}", plan.id(), e);
        }
    }
}
```

- **Dòng 84.** Mỗi lịch một giao dịch riêng, một lịch hỏng không kéo theo lịch khác. `executeWithoutResult` của `TransactionOperations`: chạy đoạn mã trong một giao dịch riêng.
- **Dòng 86.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.

### `BackupPlans.startPlanned`

Hẹn lần sau và tạo tác vụ trong cùng một giao dịch: máy chủ sập giữa chừng thì cả hai cùng chưa có, lần kiểm tra sau làm lại.

*Ai gọi: [`BackupPlans.run`](#backupplansrun-2).*

```java 95
private void startPlanned(long id, LocalDateTime now) {
    // Trong lúc chờ giữ dòng, có thể đã có người bỏ hoặc đổi lịch.
    BackupPlan plan =
            plans.hold(id).filter(current -> !current.nextAt().isAfter(now)).orElse(null);
    if (plan == null) {
        return;
    }
    plans.next(id, Cron.next(plan.cron(), now));
    CurrentUser.asSystem(() -> {
        graphs.find(plan.graphId()).ifPresent(this::start);
        return null;
    });
}
```

- **Dòng 98.** `filter(current -> !current.nextAt().isAfter(now))`: Hỏi lại sau khi đã giữ được dòng. `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 102.** `plans.next(id, Cron.next(plan.cron(), now));`: Tính lần kế tiếp từ **bây giờ**, không từ lần hẹn cũ. Tắt máy ba ngày thì chỉ chạy bù một lần.
- **Dòng 103.** `CurrentUser.asSystem(() -> {`: Không có người bấm, nên là việc của máy chủ.
- **Dòng 104.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.

### `BackupPlans.start`

*Ai gọi: [`BackupPlans.startPlanned`](#backupplansstartplanned).*

```java 109
private void start(Graph graph) {
    boolean unfinished = tasks.last(graph, BackupService.BACKUP)
            .filter(task -> !task.status().finished())
            .isPresent();
    if (unfinished) {
        LOG.warn("Lần sao lưu trước của đồ thị {} chưa xong nên bỏ qua lần này", graph.name());
    } else {
        backups.start(graph, true);
    }
}
```

- **Dòng 110.** [`BackgroundTasks.last`](../task/tac-vu.md#backgroundtasksjava): Tác vụ gửi gần đây nhất của một loại, hoặc rỗng nếu chưa có.
- **Dòng 112.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 113.** `if (unfinished) {`: Lần trước chưa xong thì bỏ lần này, tránh dồn đống.
- **Dòng 114.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

## `BackupService.java`

*Service, 215 dòng, `operations/backup/application/BackupService.java`.*

Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại. Việc nặng chạy ở nền, xem `BackupTasks`.

**Chụp mà không phải dừng.** RocksDB không sửa file đã viết, chỉ thêm file mới. Vì vậy chép một kho 50 GB chỉ là tạo thêm **liên kết cứng** tới các file đang có, gần như tức thì. Phần lâu là nén thành zip thì làm sau, lúc đó mọi người vẫn đọc ghi bình thường.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `IntConsumer` (nhận một số nguyên).
- Giao dịch SQL: `TransactionSynchronization` (việc làm khi giao dịch kết thúc), `TransactionSynchronizationManager` (đăng ký việc đó với giao dịch đang mở), `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).
- Lõi Spring: `FileSystemUtils` (chép, xóa cả thư mục).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`GraphLifecycle`](../catalog/hop-dong.md#graphlifecyclejava), [`SpaceDeleted`](../catalog/hop-dong.md#spacedeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`BackupFiles.Manifest`](#backupfilesjava), [`BackupFiles.Partial`](#backupfilesjava), [`GraphSnapshots.Snapshot`](#graphsnapshotsjava), [`Backup`](#backupjava), [`BackupRepository`](#backuprepositoryjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`GraphStores`](../store/kho.md#graphstoresjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 40
@Service
public class BackupService {
    public static final String BACKUP = "backup";
    static final String RESTORE = "restore";
```

- **Dòng 40.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 50.** `backups`: [`BackupRepository`](#backuprepositoryjava). Các bản sao lưu đã có.
- **Dòng 51.** `files`: [`BackupFiles`](#backupfilesjava). Các file sao lưu trên đĩa.
- **Dòng 52.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 53.** `lifecycle`: [`GraphLifecycle`](../catalog/hop-dong.md#graphlifecyclejava). Vòng đời của đồ thị, từ lúc tạo tới lúc xóa.
- **Dòng 54.** `snapshots`: [`GraphSnapshots`](#graphsnapshotsjava). Chụp cả một đồ thị ở đúng một thời điểm, và đặt lại một đồ thị theo bản đã chụp.
- **Dòng 55.** `stores`: [`GraphStores`](../store/kho.md#graphstoresjava). Mở, tạo và xóa kho dữ liệu.
- **Dòng 56.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 57.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `BackupService.BackupInput`

- `automatic`: do lịch gửi

```java 46
record BackupInput(boolean automatic) {}
```

### `BackupService.RestoreInput`

```java 48
record RestoreInput(long backup) {}
```

### `BackupService.page`

*Ai gọi: [`BackupController.page`](#backupcontrollerpage). Kiểm thử gọi thẳng: `BackupTest`.*

```java 78
public Page<Backup> page(String space, String graph, Paging paging) {
    long total = backups.count(space, graph);
    return Page.of(
            backups.page(space, graph, paging.all() ? total : paging.size(), paging.offset()), total, paging);
}
```

### `BackupService.get`

*Ai gọi: [`BackupController.restore`](#backupcontrollerrestore), [`BackupController.delete`](#backupcontrollerdelete), [`BackupController.download`](#backupcontrollerdownload). Kiểm thử gọi thẳng: `BackupTest`.*

```java 84
public Backup get(String space, long id) {
    return backups.findBySpaceAndId(space, id).orElseThrow(() -> missing("Không có bản sao lưu %d", id));
}
```

### `BackupService.file`

*Ai gọi: [`BackupController.download`](#backupcontrollerdownload). Kiểm thử gọi thẳng: `BackupTest`.*

```java 88
public Path file(Backup backup) {
    return files.file(backup);
}
```

### `BackupService.start`

*Ai gọi: [`BackupPlans.start`](#backupplansstart), [`BackupController.create`](#backupcontrollercreate). Kiểm thử gọi thẳng: `BackupTest`.*

```java 92
public Task start(Graph graph, boolean automatic) {
    return tasks.submit(
            graph,
            BACKUP,
            (automatic ? "Sao lưu theo lịch" : "Sao lưu") + " '" + graph.nickname() + "'",
            new BackupInput(automatic));
}
```

- **Dòng 93.** [`BackgroundTasks.submit`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ người dùng gửi.

### `BackupService.startCompact`

*Ai gọi: [`BackupController.compact`](#backupcontrollercompact).*

```java 100
public Task startCompact(Graph graph) {
    return tasks.submit(graph, BackupTasks.COMPACT, "Dọn kho của '" + graph.nickname() + "'", Map.of());
}
```

### `BackupService.startRestore`

*Ai gọi: [`BackupController.restore`](#backupcontrollerrestore). Kiểm thử gọi thẳng: `BackupTest`.*

```java 104
@Transactional
public Task startRestore(Backup backup, String name, String nickname, boolean replace) {
    files.manifest(files.file(backup));
    String target = name == null || name.isBlank() ? backup.graph() : name;
    Graph graph = graphs.list(backup.space()).stream()
            .filter(known -> known.name().equals(target))
            .findFirst()
            .orElse(null);
    if (graph == null) {
        graph = lifecycle.create(
                backup.space(),
                target,
                nickname == null || nickname.isBlank() ? backup.nickname() : nickname,
                null);
    } else if (!replace) {
        throw conflict("Đã có đồ thị '%s'. Khôi phục vào đó sẽ thay hết dữ liệu đang có", target);
    }
    return tasks.submit(
            graph,
            RESTORE,
            "Khôi phục '" + graph.nickname() + "' từ " + backup.title(),
            new RestoreInput(backup.id()));
}
```

- **Dòng 104.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 106.** `files.manifest(files.file(backup));`: Đọc thử ngay lúc bấm. File hỏng thì báo liền, không để tác vụ nền hỏng rồi mới biết.
- **Dòng 107.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 108.** [`GraphCatalog.list`](../catalog/hop-dong.md#graphcatalogjava): Những đồ thị trong không gian mà người hiện tại được xem, dù chỉ một phần.
- **Dòng 110.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 119.** Phải nói rõ `replace=true` mới được đè.
- **Dòng 124.** [`Backup.title`](#backuptitle): Tên cho người đọc: của đồ thị nào, lúc nào.

### `BackupService.create`

*Ai gọi: [`BackupTasks.backup`](#backuptasksbackup).*

```java 128
Backup create(long graphId, boolean automatic, IntConsumer progress) throws IOException, InterruptedException {
    Path data = stores.temporary();
    try {
        Snapshot snapshot = snapshots.capture(graphId, data, progress);
        Partial partial = files.write(snapshot.manifest(), snapshot.schema(), data, progress);
        return save(partial, snapshot.manifest(), automatic);
    } finally {
        FileSystemUtils.deleteRecursively(data);
    }
}
```

- **Dòng 129.** `Path data = stores.temporary();`: Thư mục tạm nằm cùng ổ đĩa với kho, vì liên kết cứng không đi qua ổ khác được.
- **Dòng 131.** [`GraphSnapshots.capture`](#graphsnapshotscapture): Giữ đồ thị để schema không đổi, rồi chép schema và kho của cùng một thời điểm.
- **Dòng 134.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 135.** `FileSystemUtils.deleteRecursively(data);`: Xóa liên kết chứ không xóa file thật của kho. `deleteRecursively` của `FileSystemUtils`: xóa cả thư mục và mọi thứ bên trong.

### `BackupService.upload`

Nhận bản sao lưu lấy từ máy chủ khác. Nó thuộc về không gian này, dù trước đây ở đâu.

*Ai gọi: [`BackupController.upload`](#backupcontrollerupload). Kiểm thử gọi thẳng: `BackupTest`.*

```java 140
public Backup upload(String space, InputStream in) throws IOException {
    graphs.checkSpace(space);
    Partial partial = files.receive(in);
    Manifest from = files.manifest(partial.path());
    return save(
            partial, new Manifest(space, from.graph(), from.nickname(), from.createdAt(), from.variables()), false);
}
```

- **Dòng 141.** [`GraphCatalog.checkSpace`](../catalog/hop-dong.md#graphcatalogjava): Báo lỗi nếu không có không gian này.
- **Dòng 142.** [`BackupFiles.receive`](#backupfilesreceive): Nhận một file từ ngoài vào, báo lỗi nếu không phải bản sao lưu đọc được.
- **Dòng 145.** `new Manifest(space, from.graph()`: Đổi tên không gian thành nơi đang nhận.

### `BackupService.save`

*Ai gọi: [`BackupService.create`](#backupservicecreate), [`BackupService.upload`](#backupserviceupload).*

```java 148
private Backup save(Partial partial, Manifest manifest, boolean automatic) throws IOException {
    try {
        Backup backup = transaction.execute(_ -> {
            try {
                Backup saved = backups.save(new Backup(
                        null,
                        manifest.space(),
                        manifest.graph(),
                        manifest.nickname(),
                        partial.name(),
                        Files.size(partial.path()),
                        automatic,
                        CurrentUser.name(),
                        manifest.createdAt()));
                files.keep(partial);
                return saved;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        return backup;
    } finally {
        Files.deleteIfExists(partial.path());
    }
}
```

- **Dòng 150.** `execute` của `TransactionTemplate`: chạy đoạn mã trong một giao dịch và lấy kết quả.
- **Dòng 162.** `files.keep(partial);`: Đổi tên file **bên trong** giao dịch SQL. Đổi tên hỏng thì dòng SQL cũng quay lui.
- **Dòng 170.** `Files.deleteIfExists(partial.path());`: Thành công thì file đã đổi tên nên không còn gì để xóa; hỏng thì dọn phần dở.

### `BackupService.restore`

Dữ liệu cũ còn nguyên cho tới khi dữ liệu mới đã mở được và schema mới đã ghi xong.

*Ai gọi: [`BackupTasks.restore`](#backuptasksrestore).*

```java 175
Graph restore(long graphId, long backupId, IntConsumer progress) throws IOException {
    Backup backup = backups.findById(backupId).orElseThrow(() -> missing("Bản sao lưu này vừa bị xóa"));
    Path file = files.file(backup);
    Snapshot snapshot = new Snapshot(files.manifest(file), files.schema(file));
    Path data = stores.temporary();
    try {
        files.extract(file, data, progress);
        return snapshots.replace(graphId, snapshot, data);
    } finally {
        FileSystemUtils.deleteRecursively(data);
    }
}
```

- **Dòng 176.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 181.** `files.extract(file, data, progress);`: Bung ra chỗ tạm trước. Đây là phần lâu, chưa đụng gì tới dữ liệu đang dùng.
- **Dòng 182.** [`GraphSnapshots.replace`](#graphsnapshotsreplace): Thay toàn bộ dữ liệu, schema và biến của đồ thị.

### `BackupService.delete`

*Ai gọi: [`BackupService.deleteOld`](#backupservicedeleteold), [`BackupController.delete`](#backupcontrollerdelete). Kiểm thử gọi thẳng: `BackupTest`.*

```java 188
@Transactional
public void delete(Backup backup) {
    backups.deleteById(backup.id());
    deleteLater(backup);
}
```

- **Dòng 188.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 190.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.
- **Dòng 191.** [`BackupService.deleteLater`](#backupservicedeletelater): File chỉ mất sau khi dòng trong SQL đã chắc chắn mất.

### `BackupService.deleteOld`

Bỏ những bản do lịch tạo đã quá cũ.

*Ai gọi: [`BackupTasks.backup`](#backuptasksbackup).*

```java 195
@Transactional
public void deleteOld(Backup newest, int keep) {
    backups.old(newest.space(), newest.graph(), keep).forEach(this::delete);
}
```

- **Dòng 195.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 197.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`BackupRepository.old`](#backuprepositoryjava): Những bản do lịch tạo, trừ `keep` bản mới nhất.

### `BackupService.deleteLater`

File chỉ mất sau khi dòng trong SQL đã chắc chắn mất.

*Ai gọi: [`BackupService.delete`](#backupservicedelete).*

```java 201
private void deleteLater(Backup backup) {
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCommit() {
            files.delete(files.file(backup));
        }
    });
}
```

- **Dòng 202.** `TransactionSynchronizationManager.registerSynchronization(`: "Chốt giao dịch xong thì gọi tôi". Xóa file trước rồi SQL quay lui thì còn dòng mà mất file. `registerSynchronization` của `TransactionSynchronizationManager`: đăng ký một việc sẽ chạy khi giao dịch SQL kết thúc.

### `BackupService.onSpaceDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 210
@EventListener
void onSpaceDeleted(SpaceDeleted event) {
    long count = backups.count(event.space(), "");
    check(count == 0, "Không gian còn %d bản sao lưu, hãy tải về hoặc xóa trước", count);
}
```

- **Dòng 210.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `SpaceDeleted`, ngay trong giao dịch của bên phát.
- **Dòng 213.** Người nghe sự kiện có quyền ngăn: ném lỗi ở đây thì việc xóa không gian cũng quay lui.

### `BackupService.backups`

```java 50
private final BackupRepository backups;
```

### `BackupService.files`

```java 51
private final BackupFiles files;
```

### `BackupService.graphs`

```java 52
private final GraphCatalog graphs;
```

### `BackupService.lifecycle`

```java 53
private final GraphLifecycle lifecycle;
```

### `BackupService.snapshots`

```java 54
private final GraphSnapshots snapshots;
```

### `BackupService.stores`

```java 55
private final GraphStores stores;
```

### `BackupService.tasks`

```java 56
private final BackgroundTasks tasks;
```

### `BackupService.transaction`

```java 57
private final TransactionTemplate transaction;
```

### `BackupService.BackupService`

```java 59
BackupService(
        BackupRepository backups,
        BackupFiles files,
        GraphCatalog graphs,
        GraphLifecycle lifecycle,
        GraphSnapshots snapshots,
        GraphStores stores,
        BackgroundTasks tasks,
        TransactionTemplate transaction) {
    this.backups = backups;
    this.files = files;
    this.graphs = graphs;
    this.lifecycle = lifecycle;
    this.snapshots = snapshots;
    this.stores = stores;
    this.tasks = tasks;
    this.transaction = transaction;
}
```

## `BackupTasks.java`

*Cấu hình Spring, 85 dòng, `operations/backup/application/BackupTasks.java`.*

Những việc vận hành chạy ở nền: sao lưu, khôi phục, dọn kho.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`BackupService.BackupInput`](#backupservicejava), [`BackupService.RestoreInput`](#backupservicejava), [`Backup`](#backupjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 20
@Configuration
class BackupTasks {
    static final String COMPACT = "compact";
```

- **Dòng 20.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 28.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 29.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.
- **Dòng 30.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.

### `BackupTasks.Work`

Hình dạng chung của ba việc, để [`BackupTasks.handler`](#backuptaskshandler) bọc thêm phần kiểm quyền.

```java 24
private interface Work {
    Object run(TaskRun run, Graph graph) throws Exception;
}
```

- **Dòng 25.** `run`. Ai gọi: [`BackupTasks.handler`](#backuptaskshandler).

### `BackupTasks.backup`

*Ai gọi: Spring, lúc khởi động.*

```java 38
@Bean
TaskHandler backup(BackupService backups, BackupPlans plans) {
    return handler(BackupService.BACKUP, (run, graph) -> {
        boolean automatic = run.input(BackupInput.class).automatic();
        Backup backup = backups.create(graph.id(), automatic, run::progress);
        if (automatic) {
            plans.find(graph).ifPresent(plan -> backups.deleteOld(backup, plan.keep()));
        }
        return Map.of("backup", backup.id(), "size", backup.size());
    });
}
```

- **Dòng 38.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 40.** [`BackupTasks.handler`](#backuptaskshandler): Việc có thể phải chờ lâu trong hàng đợi, nên tới lúc chạy phải hỏi lại quyền của người gửi.
- **Dòng 41.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 42.** [`TaskRun.progress`](../task/tac-vu.md#taskrunjava): Báo đã làm được bao nhiêu phần trăm.
- **Dòng 43.** `if (automatic) {`: Có bản mới rồi mới xóa bản cũ, không bao giờ ngược lại.
- **Dòng 44.** [`BackupService.deleteOld`](#backupservicedeleteold): Bỏ những bản do lịch tạo đã quá cũ.

### `BackupTasks.restore`

*Ai gọi: Spring, lúc khởi động.*

```java 50
@Bean
TaskHandler restore(BackupService backups) {
    return handler(BackupService.RESTORE, (run, graph) -> {
        backups.restore(graph.id(), run.input(RestoreInput.class).backup(), run::progress);
        return Map.of("graph", graph.name());
    });
}
```

- **Dòng 50.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 53.** [`BackupService.restore`](#backupservicerestore): Dữ liệu cũ còn nguyên cho tới khi dữ liệu mới đã mở được và schema mới đã ghi xong.

### `BackupTasks.compact`

*Ai gọi: Spring, lúc khởi động.*

```java 58
@Bean
TaskHandler compact() {
    return handler(COMPACT, (run, graph) -> {
        long before = storage.store(graph).bytes();
        storage.store(graph).compact();
        return Map.of("before", before, "after", storage.store(graph).bytes());
    });
}
```

- **Dòng 58.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 61.** [`GraphStore.bytes`](../store/kho.md#graphstorebytes): Dung lượng trên đĩa, gồm cả nhật ký vì phần vừa ghi mới chỉ nằm ở đó.
- **Dòng 62.** [`GraphStore.compact`](../store/kho.md#graphstorecompact): Dọn phần đã xóa và xếp lại file để đọc nhanh hơn.
- **Dòng 63.** Cho người dùng thấy dọn được bao nhiêu.

### `BackupTasks.handler`

Việc có thể phải chờ lâu trong hàng đợi, nên tới lúc chạy phải hỏi lại quyền của người gửi.

*Ai gọi: [`BackupTasks.backup`](#backuptasksbackup), [`BackupTasks.restore`](#backuptasksrestore), [`BackupTasks.compact`](#backuptaskscompact).*

```java 68
private TaskHandler handler(String type, Work work) {
    return new TaskHandler() {
        @Override
        public String type() {
            return type;
        }

        @Override
        public Object run(TaskRun run) throws Exception {
            Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
            if (!permissions.admin(graph.space())) {
                throw forbidden("Người gửi việc này không còn quyền quản trị không gian '%s'", graph.space());
            }
            return work.run(run, graph);
        }
    };
}
```

- **Dòng 77.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 78.** `if (!permissions.admin(graph.space())) {`: Sáng gửi, chiều mới tới lượt, trưa đã bị thu quyền: phải hỏi lại.

### `BackupTasks.graphs`

```java 28
private final GraphCatalog graphs;
```

### `BackupTasks.storage`

```java 29
private final GraphStoreAccess storage;
```

### `BackupTasks.permissions`

```java 30
private final PermissionService permissions;
```

### `BackupTasks.BackupTasks`

```java 32
BackupTasks(GraphCatalog graphs, GraphStoreAccess storage, PermissionService permissions) {
    this.graphs = graphs;
    this.storage = storage;
    this.permissions = permissions;
}
```

## `GraphSnapshots.java`

*Bean, 91 dòng, `operations/backup/application/GraphSnapshots.java`.*

Chụp cả một đồ thị ở đúng một thời điểm, và đặt lại một đồ thị theo bản đã chụp.

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Hàm truyền như giá trị: `IntConsumer` (nhận một số nguyên).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`GraphVariables`](../catalog/hop-dong.md#graphvariablesjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`GraphVersion`](../catalog/hop-dong.md#graphversionjava), [`BackupFiles.Manifest`](#backupfilesjava), [`SchemaCopies`](../schema/hop-dong.md#schemacopiesjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava).

### Khai báo

```java 21
@Component
class GraphSnapshots {
    /** Đang dựng chỉ mục thì schema chưa ổn định, chờ tối đa chừng này lần, mỗi lần một giây. */
    private static final int PATIENCE = 600;
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 29.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.
- **Dòng 30.** `versions`: [`GraphVersion`](../catalog/hop-dong.md#graphversionjava). Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị.
- **Dòng 31.** `variables`: [`GraphVariables`](../catalog/hop-dong.md#graphvariablesjava). Các biến của đồ thị: tên và giá trị do người dùng đặt.
- **Dòng 32.** `schemas`: [`SchemaCopies`](../schema/hop-dong.md#schemacopiesjava). Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục.
- **Dòng 33.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 34.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `GraphSnapshots.Snapshot`

Mọi thứ của đồ thị trừ các file của kho, vốn nằm trong một thư mục riêng.

```java 27
record Snapshot(Manifest manifest, String schema) {}
```

### `GraphSnapshots.capture`

Giữ đồ thị để schema không đổi, rồi chép schema và kho của cùng một thời điểm. Kho được chép bằng liên kết cứng nên gần như không tốn thời gian.

- `data`: thư mục nhận các file của kho

*Ai gọi: [`BackupService.create`](#backupservicecreate).*

```java 57
Snapshot capture(long graphId, Path data, IntConsumer progress) throws InterruptedException {
    for (int attempt = 1; ; attempt++) {
        try {
            return transaction.execute(_ -> {
                Graph graph = versions.nextVersion(graphId);
                String schema = schemas.export(graph);
                Manifest manifest = new Manifest(
                        graph.space(), graph.name(), graph.nickname(), LocalDateTime.now(), variables.all(graph));
                storage.store(graph).copyTo(data);
                return new Snapshot(manifest, schema);
            });
        } catch (DomainException e) {
            if (e.code() != ErrorCode.CONFLICT || attempt == PATIENCE) {
                throw e;
            }
            progress.accept(0);
            Thread.sleep(1000);
        }
    }
}
```

- **Dòng 61.** `Graph graph = versions.nextVersion(graphId);`: Giữ dòng của đồ thị: ai muốn sửa schema phải đợi cho tới khi chụp xong.
- **Dòng 62.** [`SchemaCopies.export`](../schema/hop-dong.md#schemacopiesjava): Chép schema thành chữ.
- **Dòng 65.** [`GraphStore.copyTo`](../store/kho.md#graphstorecopyto): Chép kho sang thư mục khác trong lúc vẫn đọc ghi bình thường.
- **Dòng 69.** `if (e.code() != ErrorCode.CONFLICT || attempt == PATIENCE) {`: Chỉ thử lại khi lỗi là "đang bận dựng chỉ mục".
- **Dòng 72.** `progress.accept(0);`: Vẫn là 0%, nhưng gọi để người dùng bấm hủy được trong lúc chờ.
- **Dòng 73.** `sleep` của `Thread`: ngủ một lúc.

### `GraphSnapshots.replace`

Thay toàn bộ dữ liệu, schema và biến của đồ thị. Hỏng giữa chừng thì đồ thị vẫn như cũ.

*Ai gọi: [`BackupService.restore`](#backupservicerestore).*

```java 79
Graph replace(long graphId, Snapshot snapshot, Path data) {
    return transaction.execute(_ -> {
        Graph graph = versions.nextVersion(graphId);
        if (tasks.busy(graph)) {
            throw conflict("Đồ thị đang dựng hoặc dọn chỉ mục, hãy đợi xong rồi khôi phục lại");
        }
        Graph replaced = storage.replace(graph, data);
        schemas.restore(replaced, snapshot.schema());
        variables.replace(replaced, snapshot.manifest().variables());
        return replaced;
    });
}
```

- **Dòng 82.** `if (tasks.busy(graph)) {`: Tác vụ dựng chỉ mục đang viết vào kho cũ thì không được thay kho.
- **Dòng 85.** `Graph replaced = storage.replace(graph, data);`: Đồ thị chuyển sang kho mới. Kho cũ chỉ bị bỏ sau khi giao dịch chốt.
- **Dòng 86.** `schemas.restore(replaced, snapshot.schema());`: Schema nằm ở SQL nên cùng một giao dịch với việc đổi kho.
- **Dòng 87.** [`GraphVariables.replace`](../catalog/hop-dong.md#graphvariablesjava): Bỏ hết biến đang có, thay bằng những biến này.

### `GraphSnapshots.storage`

```java 29
private final GraphStoreAccess storage;
```

### `GraphSnapshots.versions`

```java 30
private final GraphVersion versions;
```

### `GraphSnapshots.variables`

```java 31
private final GraphVariables variables;
```

### `GraphSnapshots.schemas`

```java 32
private final SchemaCopies schemas;
```

### `GraphSnapshots.tasks`

```java 33
private final BackgroundTasks tasks;
```

### `GraphSnapshots.transaction`

```java 34
private final TransactionTemplate transaction;
```

### `GraphSnapshots.GraphSnapshots`

```java 36
GraphSnapshots(
        GraphStoreAccess storage,
        GraphVersion versions,
        GraphVariables variables,
        SchemaCopies schemas,
        BackgroundTasks tasks,
        TransactionTemplate transaction) {
    this.storage = storage;
    this.versions = versions;
    this.variables = variables;
    this.schemas = schemas;
    this.tasks = tasks;
    this.transaction = transaction;
}
```

## `Backup.java`

*Dòng của bảng SQL, 32 dòng, `operations/backup/domain/Backup.java`.*

Một bản sao lưu đã xong. Ghi tên đồ thị chứ không ghi số hiệu, vì đồ thị bị xóa rồi vẫn cần bản này để lấy lại.

- `file`: tên file trong thư mục sao lưu
- `automatic`: do lịch tạo ra, nên cũng do lịch xóa đi

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu).

### Khai báo

```java 14
@Table
public record Backup(
        @Id Long id,
        String space,
        String graph,
        String nickname,
        String file,
        long size,
        boolean automatic,
        String creator,
        LocalDateTime createdAt) {
    /** Viết ngày như trên giao diện. */
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `backup`.
- **Dòng 16.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 17.** `String space,`: Ghi tên, không ghi số hiệu đồ thị. Bản sao lưu cần nhất chính là lúc đồ thị đã mất.

### `Backup.title`

Tên cho người đọc: của đồ thị nào, lúc nào.

*Ai gọi: [`BackupService.startRestore`](#backupservicestartrestore), [`BackupController.restore`](#backupcontrollerrestore), [`BackupController.delete`](#backupcontrollerdelete).*

```java 29
public String title() {
    return nickname + ", bản lúc " + SHOWN.format(createdAt);
}
```

## `BackupPlan.java`

*Dòng của bảng SQL, 13 dòng, `operations/backup/domain/BackupPlan.java`.*

Lịch sao lưu của một đồ thị.

- `keep`: giữ lại bao nhiêu bản mới nhất do lịch tạo

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 12
@Table
public record BackupPlan(@Id Long id, long graphId, String cron, int keep, LocalDateTime nextAt) {}
```

- **Dòng 12.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `backup_plan`.
- **Dòng 13.** `LocalDateTime nextAt`: Tính sẵn giờ chạy kế tiếp. Tìm việc tới hạn chỉ là một phép so ngày, không phải hiểu biểu thức cron của từng dòng. [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `BackupPlanRepository.java`

*Repository, 28 dòng, `operations/backup/persistence/BackupPlanRepository.java`.*

Lịch sao lưu tự động của từng đồ thị.

Đọc ghi bảng `backup_plan`: lịch sao lưu và lần chạy kế tiếp.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`BackupPlan`](#backupplanjava).

### Khai báo

```java 12
public interface BackupPlanRepository extends ListCrudRepository<BackupPlan, Long> {
    Optional<BackupPlan> findByGraphId(long graphId);

    List<BackupPlan> findByNextAtLessThanEqual(LocalDateTime now);

    /** Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. */
    @Query("select * from backup_plan where id = :id for update")
    Optional<BackupPlan> hold(long id);

    @Modifying
    @Query("update backup_plan set next_at = :next where id = :id")
    void next(long id, LocalDateTime next);

    @Modifying
    @Query("delete from backup_plan where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
```

- **Dòng 12.** `extends`: `ListCrudRepository<BackupPlan, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findByGraphId`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from backup_plan where graph_id = :graphId`. Ai gọi: [`BackupPlans.find`](#backupplansfind).
- **Dòng 15.** `findByNextAtLessThanEqual`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from backup_plan where next_at <= :now`. Ai gọi: [`BackupPlans.run`](#backupplansrun-2).
- **Dòng 18.** `where id = :id for update`: Giữ dòng lịch, để hai lần kiểm không cùng khởi động một bản sao lưu. [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:id` lấy từ tham số cùng tên.
- **Dòng 19.** `hold`. Ai gọi: [`BackupPlans.startPlanned`](#backupplansstartplanned).
- **Dòng 21.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 22.** [`@Query`](../annotation.md#query) `:next`, `:id` lấy từ tham số cùng tên.
- **Dòng 23.** `next`. Ai gọi: [`BackupPlans.startPlanned`](#backupplansstartplanned).
- **Dòng 25.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 26.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 27.** `deleteByGraph`. Ai gọi: [`BackupPlans.delete`](#backupplansdelete).

## `BackupRepository.java`

*Repository, 28 dòng, `operations/backup/persistence/BackupRepository.java`.*

Các bản sao lưu đã có. File của bản sao lưu nằm trên ổ đĩa, bảng này chỉ ghi thông tin.

Đọc ghi bảng `backup`: các bản sao lưu đã có. `old` tìm những bản tự động đã quá số bản muốn giữ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Backup`](#backupjava).

### Khai báo

```java 10
public interface BackupRepository extends ListCrudRepository<Backup, Long> {
    Optional<Backup> findBySpaceAndId(String space, long id);
```

- **Dòng 10.** `extends`: `ListCrudRepository<Backup, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 11.** `findBySpaceAndId`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from backup where space = :space and id = :id`. Ai gọi: [`BackupService.get`](#backupserviceget).

### `BackupRepository.page`

*Ai gọi: [`BackupService.page`](#backupservicepage).*

```java 13
@Query("""
        select *
        from backup
        where space = :space
          and (:graph = '' or graph = :graph)
        order by id desc limit :size offset :offset
        """)
List<Backup> page(String space, String graph, long size, long offset);
```

- **Dòng 13.** [`@Query`](../annotation.md#query) `:space`, `:graph`, `:size`, `:offset` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.

### `BackupRepository.count`

```java 22
@Query("select count(*) from backup where space = :space and (:graph = '' or graph = :graph)")
long count(String space, String graph);
```

- **Dòng 22.** [`@Query`](../annotation.md#query) `:space`, `:graph` lấy từ tham số cùng tên.

### `BackupRepository.old`

```java 26
@Query("select * from backup where space = :space and graph = :graph and automatic order by id desc offset :keep")
List<Backup> old(String space, String graph, int keep);
```

- **Dòng 26.** `and automatic order by id desc offset :keep`: Bỏ qua `keep` bản mới nhất, lấy phần còn lại để xóa. Bản do người bấm tay không bao giờ bị tự xóa. [`@Query`](../annotation.md#query) `:space`, `:graph`, `:keep` lấy từ tham số cùng tên.

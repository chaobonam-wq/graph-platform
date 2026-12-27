# Toàn bộ module

Thuộc module [`task`](../task.md).

Trang này có 16 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`task/package-info.java`](#taskpackage-infojava) | Khai báo package | Hàng đợi tác vụ nền: chạy, theo dõi, hủy. |
| [`task/api/package-info.java`](#taskapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`BackgroundTasks.java`](#backgroundtasksjava) | Interface | Gửi việc chạy ở nền, theo dõi và hủy. |
| [`TaskHandler.java`](#taskhandlerjava) | Interface | Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ. |
| [`TaskRun.java`](#taskrunjava) | Interface | Một lần chạy của tác vụ, đưa cho `TaskHandler`. |
| [`task/event/package-info.java`](#taskeventpackage-infojava) | Khai báo package | Những sự kiện miền này báo ra. |
| [`TaskCancelled.java`](#taskcancelledjava) | Sự kiện (record) | Người dùng vừa hủy tác vụ này, trong cùng giao dịch. |
| [`TasksDeleted.java`](#tasksdeletedjava) | Sự kiện (record) | Người dùng đã xóa các tác vụ này. |
| [`task/model/package-info.java`](#taskmodelpackage-infojava) | Khai báo package | Kiểu dữ liệu mà miền khác cũng được dùng. |
| [`Task.java`](#taskjava) | Dòng của bảng SQL | Một tác vụ nền. |
| [`TaskController.java`](#taskcontrollerjava) | Controller | Địa chỉ API của màn hình Tác vụ: danh sách, chi tiết, hủy, xóa. |
| [`TaskRunner.java`](#taskrunnerjava) | Bean | Lấy tác vụ trong hàng đợi ra chạy. |
| [`TaskService.java`](#taskservicejava) | Service | Gửi, xem và hủy tác vụ. |
| [`TaskSubmitted.java`](#tasksubmittedjava) | Record | Có tác vụ mới trong hàng đợi. |
| [`TaskFilter.java`](#taskfilterjava) | Record | Điều kiện tìm tác vụ của một đồ thị. |
| [`TaskRepository.java`](#taskrepositoryjava) | Repository | Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng. |

## `task/package-info.java`

Hàng đợi tác vụ nền: chạy, theo dõi, hủy. Không biết từng loại tác vụ tính cái gì: miền nào có việc thì đưa vào một `TaskHandler`.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `event`: những chuyện miền này báo cho miền khác biết
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `persistence`: đọc, ghi bảng SQL

Đọc mã thì bắt đầu từ đây. Một tác vụ:
- miền có việc gọi `BackgroundTasks``.submit` trong giao dịch của mình
- `application.TaskService` ghi một dòng và phát `TaskSubmitted`; giao dịch đó xong thì `application.TaskRunner` mới được đánh thức
- từ đây việc chạy trên một luồng khác, với đúng danh tính của người gửi
- `TaskRunner` gọi `TaskHandler` đúng loại, rồi ghi kết quả hoặc lý do hỏng

Bài thử đi hết đường đó: `task/application/TaskTest`.

```java 28
@ApplicationModule(
        allowedDependencies = {
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "auth::model",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.task;
```

- **Dòng 28.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `catalog::api`, `catalog::event`, `catalog::model`, `auth::api`, `auth::event`, `auth::model`, `cluster::event`, `web::api`, `shared::paging`, `shared::runtime`, `shared::error`.

## `task/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.task.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `BackgroundTasks.java`

*Interface, 52 dòng, `task/api/BackgroundTasks.java`.*

Gửi việc chạy ở nền, theo dõi và hủy.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`Task`](#taskjava), [`Task.Status`](#taskjava).

### Khai báo

```java 14
public interface BackgroundTasks {
    /** Thêm tác vụ người dùng gửi. Họ hủy và xóa được. */
    Task submit(Graph graph, String type, String name, Object input);

    /** Thêm tác vụ mà dữ liệu cần có để đúng, ví dụ dựng chỉ mục. Người dùng không hủy được. */
    Task submitSystem(Graph graph, String type, String name, Object input);

    Task get(Graph graph, long id);

    /** Vài tác vụ của đồ thị này. Tác vụ không còn, hoặc không được xem, thì không có trong kết quả. */
    List<Task> some(Graph graph, List<Long> ids);

    /**
     * Các tác vụ, mới đứng trước, không kèm dữ liệu vào và kết quả. Tìm theo một phần tên, hoặc theo số hiệu viết là
     * #12.
     */
    Page<Task> page(Graph graph, String type, String status, String search, Paging paging);

    /** Đồ thị còn tác vụ hệ thống chưa xong không. */
    boolean busy(Graph graph);

    /** Tác vụ gửi gần đây nhất của một loại, hoặc rỗng nếu chưa có. */
    Optional<Task> last(Graph graph, String type);

    /** Mọi tác vụ chưa xong của cả máy chủ, việc đang chạy đứng trước. Dành cho quản trị hệ thống. */
    List<Task> unfinished();

    /**
     * Những tác vụ hỏng của cả máy chủ từ {@code since} tới giờ, mới đứng trước, kèm lý do. Dành cho quản trị hệ thống.
     */
    List<Task> failed(LocalDateTime since);

    /** Số tác vụ của cả máy chủ theo trạng thái, tính những tác vụ đổi trạng thái sau {@code since}. */
    Map<Status, Long> count(LocalDateTime since);

    void cancel(Graph graph, long id);

    void delete(Graph graph, List<Long> ids);
}
```

- **Dòng 14.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 16.** `input` là đối tượng bất kỳ đổi được thành JSON. Đừng đưa vào thứ rất lớn, vì nó nằm trong một ô của bảng SQL. `submit`. Người làm: [`TaskService.submit`](#taskservicesubmit). Ai gọi: [`DocumentService.submit`](../ai/tai-lieu.md#documentservicesubmit), [`ExtractionService.submit`](../ai/rut-trich.md#extractionservicesubmit), [`ImportRunService.start`](../ingest/viec-nhap.md#importrunservicestart), [`BackupService.start`](../operations/sao-luu.md#backupservicestart), [`BackupService.startCompact`](../operations/sao-luu.md#backupservicestartcompact), [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore) và 1 chỗ khác.
- **Dòng 19.** `submitSystem`. Người làm: [`TaskService.submitSystem`](#taskservicesubmitsystem). Ai gọi: [`SchemaChangeListener.onOlapCleared`](../graphdata/bao-tri.md#schemachangelisteneronolapcleared), [`SchemaChangeListener.submit`](../graphdata/bao-tri.md#schemachangelistenersubmit).
- **Dòng 21.** `get`. Người làm: [`TaskService.get`](#taskserviceget). Ai gọi: [`AlgorithmService.find`](../algorithm/dich-vu.md#algorithmservicefind), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind).
- **Dòng 24.** `some`. Người làm: [`TaskService.some`](#taskservicesome). Ai gọi: [`ProposalService.running`](../ai/rut-trich.md#proposalservicerunning), [`QueryService.history`](../query/hop-dong.md#queryservicehistory).
- **Dòng 30.** `page`. Người làm: [`TaskService.page`](#taskservicepage). Ai gọi: [`AlgorithmService.runs`](../algorithm/dich-vu.md#algorithmserviceruns), [`SimilarService.lastPreparing`](../algorithm/dich-vu.md#similarservicelastpreparing).
- **Dòng 33.** `boolean busy(Graph graph);`: Việc khôi phục bản sao lưu hỏi câu này: chỉ mục đang dựng dở thì phải đợi. `busy`. Người làm: [`TaskService.busy`](#taskservicebusy). Ai gọi: [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace).
- **Dòng 36.** `last`. Người làm: [`TaskService.last`](#taskservicelast). Ai gọi: [`DocumentService.submit`](../ai/tai-lieu.md#documentservicesubmit), [`BackupPlans.start`](../operations/sao-luu.md#backupplansstart), [`BackupController.plan`](../operations/sao-luu.md#backupcontrollerplan).
- **Dòng 39.** `unfinished`. Người làm: [`TaskService.unfinished`](#taskserviceunfinished). Ai gọi: [`GraphActivityService.tasks`](../operations/theo-doi.md#graphactivityservicetasks).
- **Dòng 44.** `failed`. Người làm: [`TaskService.failed`](#taskservicefailed). Ai gọi: [`GraphActivityService.failedTasks`](../operations/theo-doi.md#graphactivityservicefailedtasks).
- **Dòng 47.** `Map<Status, Long> count(LocalDateTime since);`: Cho màn hình theo dõi: trong một ngày qua bao nhiêu việc xong, bao nhiêu việc hỏng. `count`. Người làm: [`TaskService.count`](#taskservicecount). Ai gọi: [`MonitorService.overview`](../operations/theo-doi.md#monitorserviceoverview).
- **Dòng 49.** `cancel`. Người làm: [`TaskService.cancel`](#taskservicecancel). Ai gọi: [`ProposalService.delete`](../ai/rut-trich.md#proposalservicedelete), [`ImportRunService.stop`](../ingest/viec-nhap.md#importrunservicestop).
- **Dòng 51.** `delete`. Người làm: [`TaskService.delete`](#taskservicedelete).

## `TaskHandler.java`

*Interface, 16 dòng, `task/api/TaskHandler.java`.*

Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ.

Mẫu *Strategy* kèm *Dependency Inversion*: module `task` định nghĩa giao diện, module ở trên cài đặt. Nhờ vậy `task` không phụ thuộc vào thuật toán hay nhập dữ liệu.

### Khai báo

```java 4
public interface TaskHandler {
    /** Tên loại, không trùng nhau. */
    String type();

    /**
     * Làm việc và trả về kết quả, null cũng được. Ứng dụng tắt giữa chừng thì việc được làm lại từ đầu, nên chạy lại
     * phải an toàn.
     */
    Object run(TaskRun run) throws Exception;
```

- **Dòng 6.** `type`. Người làm: [`DocumentTask.type`](../ai/tai-lieu.md#documenttasktype), [`ExtractTask.type`](../ai/rut-trich.md#extracttasktype), [`AlgorithmTask.type`](../algorithm/dich-vu.md#algorithmtasktype), [`SchemaJob.type`](../graphdata/bao-tri.md#schemajobtype), [`ImportRunner.type`](../ingest/viec-nhap.md#importrunnertype) và 1 lớp khác. Ai gọi: [`TaskRunner`](#taskrunner-tạo).
- **Dòng 12.** `Object run(TaskRun run) throws Exception;`: Cho ném mọi loại ngoại lệ, bên chạy lo bắt. `run`. Người làm: [`DocumentTask.run`](../ai/tai-lieu.md#documenttaskrun), [`ExtractTask.run`](../ai/rut-trich.md#extracttaskrun), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`SchemaJob.run`](../graphdata/bao-tri.md#schemajobrun-2), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun) và 1 lớp khác. Ai gọi: [`TaskRunner.run`](#taskrunnerrun).

### `TaskHandler.failed`

Được gọi khi `run` báo lỗi, để dọn dẹp. Không gọi khi tác vụ bị hủy hay ứng dụng đang tắt.

*Người làm thật: [`AlgorithmTask.failed`](../algorithm/dich-vu.md#algorithmtaskfailed), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed), [`ImportRunner.failed`](../ingest/viec-nhap.md#importrunnerfailed), [`QueryTask.failed`](../query/hop-dong.md#querytaskfailed). Ai gọi: [`TaskRunner.fail`](#taskrunnerfail).*

```java 15
default void failed(TaskRun run) {}
```

## `TaskRun.java`

*Interface, 24 dòng, `task/api/TaskRun.java`.*

Một lần chạy của tác vụ, đưa cho `TaskHandler`.

### Khai báo

```java 4
public interface TaskRun {
    /** Số hiệu của tác vụ. */
    long id();

    long graphId();

    /** Dữ liệu vào, như lúc gửi. */
    <T> T input(Class<T> type);

    /**
     * Báo đã làm được bao nhiêu phần trăm. Gọi thường xuyên được, vì đây cũng là chỗ việc dừng lại khi bị hủy hoặc khi
     * ứng dụng đang tắt.
     */
    void progress(int percent);

    /**
     * Có phải dừng không, vì bị hủy hoặc vì ứng dụng đang tắt. Gọi được từ luồng khác, dành cho việc có vòng lặp nằm
     * trong thư viện nên không gọi {@link #progress} được.
     */
    boolean stopping();
}
```

- **Dòng 6.** `id`. Người làm: [`TaskRunner.Run.id`](#taskrunnerrunid). Ai gọi: [`ExtractTask.run`](../ai/rut-trich.md#extracttaskrun), [`AlgorithmTask.save`](../algorithm/dich-vu.md#algorithmtasksave), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun), [`ImportRunner.failed`](../ingest/viec-nhap.md#importrunnerfailed).
- **Dòng 8.** `graphId`. Người làm: [`TaskRunner.Run.graphId`](#taskrunnerrungraphid). Ai gọi: [`DocumentTask.embed`](../ai/tai-lieu.md#documenttaskembed), [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed), [`SchemaJob.run`](../graphdata/bao-tri.md#schemajobrun-2), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun) và 2 chỗ khác.
- **Dòng 11.** `<T> T input(Class<T> type);`: Đọc lại JSON thành đúng kiểu đã gửi. Truyền `Input.class` vì lúc chạy Java không còn nhớ `T` là gì. `input`. Người làm: [`TaskRunner.Run.input`](#taskrunnerruninput). Ai gọi: [`ExtractTask.run`](../ai/rut-trich.md#extracttaskrun), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`AlgorithmTask.failed`](../algorithm/dich-vu.md#algorithmtaskfailed), [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed), [`IndexCleanupJob.run`](../graphdata/bao-tri.md#indexcleanupjobrun) và 8 chỗ khác.
- **Dòng 17.** `void progress(int percent);`: Vừa báo tiến độ vừa là **điểm dừng**. Vòng lặp dài mà không gọi hàm này thì không hủy được. `progress`. Người làm: [`TaskRunner.Run.progress`](#taskrunnerrunprogress). Ai gọi: [`DocumentTask.run`](../ai/tai-lieu.md#documenttaskrun), [`DocumentTask.embed`](../ai/tai-lieu.md#documenttaskembed), [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.compute`](../algorithm/dich-vu.md#algorithmtaskcompute), [`AlgorithmTask.save`](../algorithm/dich-vu.md#algorithmtasksave), [`DataSweep.eachOf`](../graphdata/bao-tri.md#datasweepeachof) và 6 chỗ khác.
- **Dòng 23.** `stopping`. Người làm: [`TaskRunner.Run.stopping`](#taskrunnerrunstopping). Ai gọi: [`QueryTask.run`](../query/hop-dong.md#querytaskrun).

## `task/event/package-info.java`

Những sự kiện miền này báo ra.

```java 2
@NamedInterface("event")
package vn.graphplatform.task.event;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `event`. Module khác khai `tên-module::event` thì mới được dùng.

## `TaskCancelled.java`

*Sự kiện (record), 6 dòng, `task/event/TaskCancelled.java`.*

Người dùng vừa hủy tác vụ này, trong cùng giao dịch.

Phát **trong cùng giao dịch** với việc hủy. Bên nghe đổi dữ liệu của mình cùng lúc, ví dụ việc nhập chuyển sang "đã hủy".

Phát ra ở: [`TaskService.cancel`](#taskservicecancel). Nghe ở: [`ProposalService.onTaskCancelled`](../ai/rut-trich.md#proposalserviceontaskcancelled), [`ImportRunService.onTaskCancelled`](../ingest/viec-nhap.md#importrunserviceontaskcancelled).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 6
public record TaskCancelled(Graph graph, long id) {}
```

- **Dòng 6.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

## `TasksDeleted.java`

*Sự kiện (record), 7 dòng, `task/event/TasksDeleted.java`.*

Người dùng đã xóa các tác vụ này.

Phát ra ở: [`TaskService.delete`](#taskservicedelete). Nghe ở: [`AlgorithmService.afterTasksDeleted`](../algorithm/dich-vu.md#algorithmserviceaftertasksdeleted).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 7
public record TasksDeleted(Graph graph, List<Long> ids) {}
```

## `task/model/package-info.java`

Kiểu dữ liệu mà miền khác cũng được dùng.

```java 2
@NamedInterface("model")
package vn.graphplatform.task.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `Task.java`

*Dòng của bảng SQL, 42 dòng, `task/model/Task.java`.*

Một tác vụ nền.

Một dòng của bảng `task`. `@Table` nói với Spring Data JDBC đây là một bảng, `@Id` là khóa chính.

- `input`: dữ liệu vào, dạng JSON
- `result`: kết quả dạng JSON, hoặc câu báo lỗi nếu không thành
- `system`: tác vụ do hệ thống tự tạo để giữ dữ liệu đúng, người dùng không hủy được
- `attempts`: đã bắt đầu bao nhiêu lần mà chưa lần nào kết thúc, tức là số lần máy chủ sập giữa chừng

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 15
@Table
public record Task(
        @Id Long id,
        long graphId,
        String type,
        String name,
        Status status,
        int progress,
        String input,
        String result,
        boolean system,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        int attempts) {
```

- **Dòng 15.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `task`.
- **Dòng 17.** `@Id Long id`: `Long` viết hoa để được phép null: chưa lưu thì chưa có số. [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 24.** `String result`: Một cột hai nghĩa, tùy trạng thái: kết quả hoặc câu lỗi.

### `Task.Status`

Tác vụ đang ở đâu.

```java 31
public enum Status {
    NEW,
    RUNNING,
    SUCCESS,
    FAILED,
    CANCELLED;
```

- **Dòng 31.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Task.Status.finished`

*Ai gọi: [`ProposalService.running`](../ai/rut-trich.md#proposalservicerunning), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind), [`BackupPlans.start`](../operations/sao-luu.md#backupplansstart), [`QueryService.status`](../query/hop-dong.md#queryservicestatus), [`TaskService.delete`](#taskservicedelete). Kiểm thử gọi thẳng: `DocumentTest`, `BackupTest`, `RestartTest`.*

```java 38
public boolean finished() {
    return this != NEW && this != RUNNING;
}
```

- **Dòng 39.** `return this != NEW && this != RUNNING;`: Hỏi theo kiểu loại trừ: thêm trạng thái kết thúc mới thì không phải sửa.

## `TaskController.java`

*Controller, 106 dòng, `task/web/TaskController.java`.*

Địa chỉ API của màn hình Tác vụ: danh sách, chi tiết, hủy, xóa.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneId` (tên múi giờ).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Paging`](../shared/chung.md#pagingjava), [`TaskService`](#taskservicejava), [`Task`](#taskjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 28
@RestController
@RequestMapping(ApiPaths.GRAPH + "/async-tasks")
class TaskController {
    private final TaskService tasks;
    private final GraphCatalog graphs;

    TaskController(TaskService tasks, GraphCatalog graphs) {
        this.tasks = tasks;
        this.graphs = graphs;
    }
```

- **Dòng 28.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 29.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/async-tasks"`.
- **Dòng 31.** `tasks`: [`TaskService`](#taskservicejava). Gửi, xem và hủy tác vụ. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 32.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 34.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 35.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `TaskController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/async-tasks`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.GraphReader
@GetMapping
Object page(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String content,
        @RequestParam(defaultValue = "") List<String> names,
        Paging paging) {
    return tasks.page(graphs.get(space, graph), type, status, content, names, paging)
            .map(TaskController::view);
}
```

- **Dòng 39.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 42.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 44.** [`@RequestParam`](../annotation.md#requestparam) trên `type`, `status`, `content`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 47.** [`@RequestParam`](../annotation.md#requestparam) trên `names`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 48.** `Paging paging`: Không có `@RequestParam`: Spring tự gom `page_no` và `page_size` trên đường dẫn thành một đối tượng.
- **Dòng 49.** [`TaskService.page`](#taskservicepage-2): `names` là những tên cũng được coi là khớp: giao diện dịch tên thuật toán, nên người dùng tìm bằng tên mà kho không có.
- **Dòng 50.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `TaskController.some`

Vài tác vụ cùng lúc, để giao diện hỏi lại trạng thái. Tác vụ không còn thì không có trong kết quả.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/async-tasks/ids`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 54
@Allow.GraphReader
@GetMapping("/ids")
Object some(@PathVariable String space, @PathVariable String graph, @RequestParam List<Long> ids) {
    return tasks.some(graphs.get(space, graph), ids).stream()
            .map(TaskController::view)
            .toList();
}
```

- **Dòng 54.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 55.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/ids`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 56.** [`@RequestParam`](../annotation.md#requestparam) trên `ids`: Lấy từ phần sau dấu `?`.
- **Dòng 57.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`TaskService.some`](#taskservicesome): Vài tác vụ của đồ thị này.
- **Dòng 58.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 59.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `TaskController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/async-tasks/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 62
@Allow.GraphReader
@GetMapping("/{id}")
Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    return view(tasks.get(graphs.get(space, graph), id));
}
```

- **Dòng 62.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 63.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `TaskController.cancel`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/async-tasks/cancel/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 68
@Audit("Hủy tác vụ")
@Allow.GraphReader
@PostMapping("/cancel/{id}")
void cancel(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph found = graphs.get(space, graph);
    about(tasks.get(found, id).name());
    tasks.cancel(found, id);
}
```

- **Dòng 68.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Hủy tác vụ".
- **Dòng 69.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 70.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/cancel/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 73.** `about(tasks.get(found, id).name());`: Nhật ký thao tác ghi thêm **tên** tác vụ. Chỉ ghi số hiệu thì sau này xóa đi là không ai biết nó là gì.

### `TaskController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/async-tasks`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 77
@Audit("Xóa tác vụ")
@Allow.GraphReader
@DeleteMapping
void delete(@PathVariable String space, @PathVariable String graph, @RequestParam List<Long> ids) {
    Graph found = graphs.get(space, graph);
    about(tasks.some(found, ids).stream().map(Task::name).collect(Collectors.joining("; ")));
    tasks.delete(found, ids);
}
```

- **Dòng 77.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa tác vụ".
- **Dòng 78.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 79.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới chính địa chỉ gốc của controller.
- **Dòng 82.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `TaskController.view`

Tên trường ở đây (`task_name`, `task_status`…) là của giao diện lấy từ Hubble. Đổi tên là màn hình trống.

*Ai gọi: [`TaskController.page`](#taskcontrollerpage), [`TaskController.some`](#taskcontrollersome), [`TaskController.get`](#taskcontrollerget).*

```java 86
private static Map<String, Object> view(Task task) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", task.id());
    view.put("task_id", task.id());
    view.put("task_name", task.name());
    view.put("task_type", task.type());
    view.put("task_status", task.status().name().toLowerCase(Locale.ROOT));
    view.put("task_progress", task.progress());
    // Giao diện lấy hiệu hai số này làm thời lượng, nên cần tới mili giây.
    view.put("task_create", millis(task.createdAt()));
    view.put("task_update", millis(task.updatedAt()));
    view.put("task_result", task.result());
    view.put("system", task.system());
    view.put("creator", task.creator());
    return view;
}
```

- **Dòng 89.** `view.put("task_id", task.id());`: Gửi cả `id` lẫn `task_id`, vì các màn hình lấy từ Hubble đọc tên sau.
- **Dòng 92.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 95.** `view.put("task_create", millis(task.createdAt()));`: Mili giây tính từ 1970, kiểu giờ mà JavaScript hiểu.

### `TaskController.millis`

*Ai gọi: [`TaskController.view`](#taskcontrollerview).*

```java 103
private static long millis(LocalDateTime time) {
    return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
}
```

- **Dòng 104.** `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.

## `TaskRunner.java`

*Bean, 296 dòng, `task/application/TaskRunner.java`.*

Lấy tác vụ trong hàng đợi ra chạy. Hàng đợi là bảng SQL. Một luồng duy nhất chọn việc, nên không có hai bên cùng lấy một tác vụ; các luồng khác chỉ làm việc được giao.

`SmartLifecycle` là giao diện của Spring cho thứ có bật và tắt. Spring gọi `stop` **trước** khi đóng cơ sở dữ liệu, nên việc dở kịp ghi lại trạng thái.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn), `ExecutorService` (nơi nhận việc và phân cho các luồng), `Executors` (tạo sẵn các kiểu `ExecutorService`), `RejectedExecutionException` (hết chỗ nên không nhận việc), `ScheduledExecutorService` (chạy việc sau một khoảng, hoặc lặp lại), `TimeUnit` (đơn vị thời gian), `AtomicInteger` (số đếm nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `SmartLifecycle` (tự quyết lúc nào bật, lúc nào tắt).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`LeadershipLost`](../cluster/mot-may.md#leadershiplostjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`LogTrace`](../shared/chung.md#logtracejava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`TaskHandler`](#taskhandlerjava), [`TaskRun`](#taskrunjava), [`Task`](#taskjava), [`Task.Status`](#taskjava), [`TaskRepository`](#taskrepositoryjava).

### Khai báo

```java 39
@Component
class TaskRunner implements SmartLifecycle {
    private static final Logger LOG = LoggerFactory.getLogger(TaskRunner.class);
    private static final long PROGRESS_EVERY = TimeUnit.MILLISECONDS.toNanos(500);
    /** Chạy mấy lần mà lần nào máy chủ cũng tắt đột ngột thì coi chính việc đó là nguyên nhân. */
    private static final int ATTEMPTS = 3;
```

- **Dòng 39.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 40.** `implements`: `SmartLifecycle` (tự quyết lúc nào bật, lúc nào tắt).
- **Dòng 41.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 44.** `private static final int ATTEMPTS = 3;`: Có việc làm máy chủ hết bộ nhớ và sập. Không giới hạn thì mỗi lần bật lên nó lại làm sập tiếp, không bao giờ dứt.
- **Dòng 53.** `tasks`: [`TaskRepository`](#taskrepositoryjava). Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng.
- **Dòng 54.** `handlers`: bảng tra từ khóa ra giá trị.
- **Dòng 57.** `chooser`: chạy việc sau một khoảng, hoặc lặp lại.
- **Dòng 58.** `workers`: nơi nhận việc và phân cho các luồng.

### `TaskRunner.Stopped`

Việc phải dừng: bị hủy, đồ thị bị xóa, hoặc ứng dụng đang tắt.

```java 47
private static final class Stopped extends RuntimeException {
```

- **Dòng 47.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `TaskRunner.Stopped (tạo)`

*Ai gọi: [`TaskRunner.Run.progress`](#taskrunnerrunprogress).*

```java 48
Stopped() {
    super(null, null, false, false);
}
```

### `TaskRunner (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 63
TaskRunner(TaskRepository tasks, List<TaskHandler> handlers, @Value("${graph.task.workers:4}") int limit) {
    this.tasks = tasks;
    this.handlers = handlers.stream().collect(Collectors.toMap(TaskHandler::type, Function.identity()));
    this.limit = limit;
}
```

- **Dòng 63.** `List<TaskHandler> handlers`: Spring đưa vào **mọi** bean cài đặt giao diện này, dù chúng ở module nào. `@Value("${graph.task.workers:4}") int limit`: Đọc một giá trị cấu hình, mặc định 4. [`@Value`](../annotation.md#value) trên `limit`: Lấy cài đặt `graph.task.workers`, không đặt thì lấy `4`.
- **Dòng 65.** `Collectors.toMap(TaskHandler::type, Function.identity())`: Thành bảng tra "tên loại → đối tượng". Hai lớp trùng tên loại thì ném lỗi ngay lúc khởi động. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.

### `TaskRunner.start`

*Ai gọi: [`TaskRunner.onLeadershipTaken`](#taskrunneronleadershiptaken).*

```java 69
@Override
public void start() {
    tasks.requeue();
    chooser = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("task-chooser").factory());
    workers = Executors.newFixedThreadPool(
            limit, Thread.ofPlatform().name("task-", 1).factory());
    term.incrementAndGet();
    started = true;
    // Vẫn nhìn lại đều đặn, phòng khi một lần báo bị lỡ vì SQL gặp sự cố.
    chooser.scheduleWithFixedDelay(this::choose, 0, 5, TimeUnit.SECONDS);
}
```

- **Dòng 69.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 71.** [`TaskRepository.requeue`](#taskrepositoryjava): Những việc đang dở khi ứng dụng tắt đột ngột thì quay lại hàng đợi.
- **Dòng 73.** `ofPlatform` của `Thread`: luồng thật của hệ điều hành.
- **Dòng 76.** `incrementAndGet` của `AtomicInteger`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.
- **Dòng 79.** Có chuông báo rồi mà vẫn nhìn lại mỗi 5 giây. Chuông có thể bị lỡ, nhìn lại thì không.

### `TaskRunner.stop`

Spring gọi trước khi đóng kho dữ liệu. Việc đang dở quay lại hàng đợi để lần sau làm lại.

*Ai gọi: [`TaskRunner.onLeadershipLost`](#taskrunneronleadershiplost).*

```java 83
@Override
public void stop() {
    started = false;
    chooser.shutdownNow();
    workers.shutdown();
    try {
        if (!workers.awaitTermination(20, TimeUnit.SECONDS)) {
            LOG.warn("Còn {} tác vụ chưa kịp dừng", running.size());
        }
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}
```

- **Dòng 86.** `shutdownNow` của `ExecutorService`: bảo mọi việc dừng ngay.
- **Dòng 89.** `if (!workers.awaitTermination(20, TimeUnit.SECONDS))`: Cho các việc 20 giây để dừng ở lần gọi `progress` kế tiếp.
- **Dòng 90.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.
- **Dòng 92.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 93.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `TaskRunner.isRunning`

*Ai gọi: thư viện, qua `Lifecycle.isRunning`.*

```java 97
@Override
public boolean isRunning() {
    return started;
}
```

### `TaskRunner.isAutoStartup`

Chỉ chạy ở máy chính: bắt đầu khi nhận vai, dừng khi thôi vai.

*Ai gọi: thư viện, qua `SmartLifecycle.isAutoStartup`.*

```java 103
@Override
public boolean isAutoStartup() {
    return false;
}
```

- **Dòng 105.** `return false;`: Đừng tự bật. Đợi sự kiện "tôi là máy chính". Chạy một máy thì sự kiện đó đến ngay lúc khởi động.

### `TaskRunner.onLeadershipTaken`

*Ai gọi: Spring, khi có sự kiện.*

```java 108
@EventListener
void onLeadershipTaken(LeadershipTaken event) {
    if (!started) {
        start();
    }
}
```

- **Dòng 108.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeadershipTaken`, ngay trong giao dịch của bên phát.

### `TaskRunner.onLeadershipLost`

*Ai gọi: Spring, khi có sự kiện.*

```java 115
@EventListener
void onLeadershipLost(LeadershipLost event) {
    if (started) {
        stop();
    }
}
```

- **Dòng 115.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeadershipLost`, ngay trong giao dịch của bên phát.
- **Dòng 118.** [`TaskRunner.stop`](#taskrunnerstop): Spring gọi trước khi đóng kho dữ liệu.

### `TaskRunner.afterTaskSubmitted`

Chạy sau khi giao dịch của bên gửi đã xong.

*Ai gọi: Spring, khi có sự kiện.*

```java 123
@TransactionalEventListener(fallbackExecution = true)
void afterTaskSubmitted(TaskSubmitted event) {
    wake();
}
```

- **Dòng 123.** `@TransactionalEventListener(fallbackExecution = true)`: Chỉ chạy sau khi giao dịch gửi việc **đã chốt**. Chạy sớm hơn thì đọc bảng chưa thấy việc mới. `fallbackExecution` là: không có giao dịch thì chạy luôn. [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `TaskSubmitted`, sau khi giao dịch đã chốt. `fallbackExecution = true`: không có giao dịch nào thì chạy ngay.

### `TaskRunner.wake`

*Ai gọi: [`TaskRunner.afterTaskSubmitted`](#taskrunneraftertasksubmitted), [`TaskRunner.run`](#taskrunnerrun).*

```java 128
private void wake() {
    if (!started) {
        return;
    }
    try {
        chooser.execute(this::choose);
    } catch (RejectedExecutionException e) {
        LOG.debug("Ứng dụng đang tắt, tác vụ mới sẽ chạy ở lần sau");
    }
}
```

### `TaskRunner.choose`

Chỉ chạy trên một luồng, nên không có hai bên cùng chọn.

*Ai gọi: [`TaskRunner.start`](#taskrunnerstart), [`TaskRunner.wake`](#taskrunnerwake).*

```java 139
private void choose() {
    try {
        for (Task task : tasks.waiting()) {
            if (!started || running.size() >= limit) {
                return;
            }
            boolean wait = task.system()
                    && running.values().stream()
                            .anyMatch(other -> other.task.system() && other.graphId() == task.graphId());
            if (wait || tasks.start(task.id(), LocalDateTime.now()) == 0) {
                continue;
            }
            Run run = new Run(task, term.get());
            running.put(task.id(), run);
            try {
                workers.execute(() -> runTraced(run));
            } catch (RejectedExecutionException e) {
                running.remove(task.id(), run);
                throw e;
            }
        }
    } catch (RuntimeException e) {
        if (started) {
            LOG.error("Không lấy được tác vụ trong hàng đợi, sẽ thử lại", e);
        }
    }
}
```

- **Dòng 141.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 142.** `if (!started || running.size() >= limit) {`: Đủ 4 việc rồi thì thôi. Việc nào xong sẽ gọi lại hàm này.
- **Dòng 145.** `boolean wait = task.system()`: Việc hệ thống trên cùng đồ thị phải làm lần lượt: "dựng chỉ mục" rồi mới "dọn chỉ mục đó", không được đảo.
- **Dòng 147.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 148.** `tasks.start(task.id(), LocalDateTime.now()) == 0`: Không nhận được thì sang việc kế tiếp. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 149.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 162.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.

### `TaskRunner.runTraced`

*Ai gọi: [`TaskRunner.choose`](#taskrunnerchoose).*

```java 167
private void runTraced(Run run) {
    long start = System.nanoTime();
    try (LogTrace.Scope _ = LogTrace.start("task-" + run.id())) {
        run(run);
        LOG.info(
                "Tác vụ {} ({}) kết thúc sau {} ms",
                run.id(),
                run.task.type(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    }
}
```

- **Dòng 168.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 169.** [`TaskRunner.Run.id`](#taskrunnerrunid): Số hiệu của tác vụ. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 171.** `info` của `Logger`: ghi một dòng thông tin.

### `TaskRunner.run`

*Ai gọi: [`TaskRunner.runTraced`](#taskrunnerruntraced).*

```java 179
private void run(Run run) {
    Task task = run.task;
    TaskHandler handler = handlers.get(task.type());
    try {
        if (handler == null) {
            throw new IllegalStateException("Không có cách chạy tác vụ loại " + task.type());
        }
        // Việc của hệ thống thì phải làm cho xong, nếu không chỉ mục hay dữ liệu sẽ dở dang.
        check(
                task.system() || task.attempts() < ATTEMPTS,
                "Máy chủ đã tắt đột ngột %d lần trong lúc chạy việc này nên không tự chạy lại nữa. "
                        + "Hãy thu hẹp việc cần làm rồi gửi lại",
                task.attempts());
        // Việc của người gửi thì chạy với đúng quyền họ đang có lúc này, không phải lúc gửi.
        Object answer = CurrentUser.as(task.system() ? CurrentUser.SYSTEM : task.creator(), () -> handler.run(run));
        String result = TaskService.JSON.writeValueAsString(answer);
        tasks.finish(task.id(), Status.SUCCESS, 100, result, LocalDateTime.now());
    } catch (Exception | StackOverflowError | OutOfMemoryError e) {
        if (run.outdated()) {
            giveBack(run);
        } else if (e instanceof Stopped) {
            LOG.info("Tác vụ {} ({}) đã dừng", task.id(), task.type());
        } else {
            fail(task, handler, run, e);
        }
    } finally {
        running.remove(task.id(), run);
        wake();
    }
}
```

- **Dòng 187.** `check(`: `check` ném lỗi khi điều kiện sai, và lỗi đó đi vào nhánh `catch` bên dưới như mọi lỗi khác.
- **Dòng 193.** Chạy việc dưới tên người gửi. Người đó vừa bị rút quyền thì việc cũng không đọc được nữa. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 194.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.
- **Dòng 196.** Bắt cả hết bộ nhớ, vì thường chỉ việc này xin quá nhiều. Bắt được thì các việc khác vẫn sống.
- **Dòng 197.** [`TaskRunner.Run.outdated`](#taskrunnerrunoutdated): Ứng dụng đang tắt, hoặc đã tắt rồi bật lại từ lúc việc này bắt đầu.
- **Dòng 204.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 206.** `wake();`: Vừa trống một chỗ, chọn việc kế tiếp.

### `TaskRunner.giveBack`

*Ai gọi: [`TaskRunner.run`](#taskrunnerrun).*

```java 210
private void giveBack(Run run) {
    LOG.info("Tác vụ {} ({}) dừng vì ứng dụng tắt, lần sau sẽ làm lại", run.id(), run.task.type());
    // Đã bật lại rồi thì việc này đang được làm lại, không đụng vào nữa.
    if (run.began != term.get()) {
        return;
    }
    try {
        tasks.giveBack(run.id());
    } catch (RuntimeException e) {
        LOG.debug("SQL không nhận thay đổi nữa. Lần sau khởi động vẫn làm lại việc này", e);
    }
}
```

- **Dòng 213.** `if (run.began != term.get()) {`: Đã tắt rồi bật lại. `requeue` lúc bật đã trả việc này về hàng đợi, có khi đang chạy lại.
- **Dòng 217.** [`TaskRepository.giveBack`](#taskrepositorygiveback): Việc dừng lại vì ứng dụng tắt đúng cách, nên lần này không tính.

### `TaskRunner.fail`

*Ai gọi: [`TaskRunner.run`](#taskrunnerrun).*

```java 223
private void fail(Task task, TaskHandler handler, Run run, Throwable error) {
    try {
        if (handler != null) {
            handler.failed(run);
        }
    } catch (RuntimeException e) {
        error.addSuppressed(e);
    }
    String message = LogTrace.failureMessage();
    if (error instanceof DomainException known) {
        message = known.getMessage();
    } else {
        LOG.error("Tác vụ {} ({}) bị lỗi", task.id(), task.type(), error);
    }
    tasks.finish(task.id(), Status.FAILED, run.percent, message, LocalDateTime.now());
}
```

- **Dòng 226.** [`TaskHandler.failed`](#taskhandlerfailed): Được gọi khi `run` báo lỗi, để dọn dẹp.
- **Dòng 229.** `error.addSuppressed(e);`: Dọn dẹp cũng hỏng thì gắn lỗi thứ hai vào lỗi thứ nhất, không để nó che mất nguyên nhân gốc.
- **Dòng 231.** [`LogTrace.failureMessage`](../shared/chung.md#logtracefailuremessage): Câu báo cho người dùng khi gặp lỗi không lường trước.
- **Dòng 232.** `if (error instanceof DomainException known) {`: Lỗi do người dùng thì đưa nguyên câu. Lỗi của chương trình thì chỉ nói chung chung và ghi chi tiết vào nhật ký, tránh lộ thứ bên trong. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `TaskRunner.Run`

```java 240
private final class Run implements TaskRun {
    private final Task task;
    private final int began;
    private int percent;
    private long written = System.nanoTime();
    private volatile boolean cancelled;

    Run(Task task, int began) {
        this.task = task;
        this.began = began;
    }
```

- **Dòng 240.** `implements`: [`TaskRun`](#taskrunjava) (Một lần chạy của tác vụ, đưa cho `TaskHandler`).
- **Dòng 241.** `task`: [`Task`](#taskjava). Một tác vụ nền.
- **Dòng 245.** `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `TaskRunner.Run.outdated`

Ứng dụng đang tắt, hoặc đã tắt rồi bật lại từ lúc việc này bắt đầu.

*Ai gọi: [`TaskRunner.run`](#taskrunnerrun), [`TaskRunner.Run.progress`](#taskrunnerrunprogress), [`TaskRunner.Run.stopping`](#taskrunnerrunstopping).*

```java 253
boolean outdated() {
    return !started || began != term.get();
}
```

### `TaskRunner.Run.id`

*Làm theo lời hứa của [`TaskRun.id`](#taskrunjava). Ai gọi: [`TaskRunner.runTraced`](#taskrunnerruntraced), [`TaskRunner.giveBack`](#taskrunnergiveback), [`ExtractTask.run`](../ai/rut-trich.md#extracttaskrun), [`AlgorithmTask.save`](../algorithm/dich-vu.md#algorithmtasksave), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun), [`ImportRunner.failed`](../ingest/viec-nhap.md#importrunnerfailed).*

```java 257
@Override
public long id() {
    return task.id();
}
```

### `TaskRunner.Run.graphId`

*Làm theo lời hứa của [`TaskRun.graphId`](#taskrunjava). Ai gọi: [`TaskRunner.choose`](#taskrunnerchoose), [`DocumentTask.embed`](../ai/tai-lieu.md#documenttaskembed), [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed), [`SchemaJob.run`](../graphdata/bao-tri.md#schemajobrun-2) và 3 chỗ khác.*

```java 262
@Override
public long graphId() {
    return task.graphId();
}
```

### `TaskRunner.Run.input`

*Làm theo lời hứa của [`TaskRun.input`](#taskrunjava). Ai gọi: [`ExtractTask.run`](../ai/rut-trich.md#extracttaskrun), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`AlgorithmTask.failed`](../algorithm/dich-vu.md#algorithmtaskfailed), [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed), [`IndexCleanupJob.run`](../graphdata/bao-tri.md#indexcleanupjobrun) và 8 chỗ khác. Kiểm thử gọi thẳng: `TaskTest`.*

```java 267
@Override
public <T> T input(Class<T> type) {
    return TaskService.JSON.readValue(task.input(), type);
}
```

- **Dòng 269.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `TaskRunner.Run.progress`

*Làm theo lời hứa của [`TaskRun.progress`](#taskrunjava). Ai gọi: [`DocumentTask.run`](../ai/tai-lieu.md#documenttaskrun), [`DocumentTask.embed`](../ai/tai-lieu.md#documenttaskembed), [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.compute`](../algorithm/dich-vu.md#algorithmtaskcompute), [`AlgorithmTask.save`](../algorithm/dich-vu.md#algorithmtasksave), [`DataSweep.eachOf`](../graphdata/bao-tri.md#datasweepeachof) và 6 chỗ khác. Kiểm thử gọi thẳng: `TaskTest`.*

```java 272
@Override
public void progress(int percent) {
    if (outdated() || cancelled) {
        throw new Stopped();
    }
    this.percent = Math.clamp(percent, 0, 99);
    if (System.nanoTime() - written < PROGRESS_EVERY) {
        return;
    }
    // Dòng không còn ở trạng thái RUNNING nghĩa là đã bị hủy hoặc bị xóa.
    if (tasks.progress(task.id(), this.percent, LocalDateTime.now()) == 0) {
        throw new Stopped();
    }
    written = System.nanoTime();
}
```

- **Dòng 277.** `Math.clamp(percent, 0, 99)`: Ép vào khoảng 0 tới 99. Số 100 chỉ dành cho lúc xong thật. `clamp` của `Math`: ép số vào giữa hai mốc.
- **Dòng 278.** `if (System.nanoTime() - written < PROGRESS_EVERY) {`: Gọi một triệu lần cũng chỉ ghi SQL nửa giây một lần.
- **Dòng 282.** Không đổi được dòng nào nghĩa là dòng đó không còn `RUNNING`: có người đã hủy hoặc xóa.

### `TaskRunner.Run.stopping`

Chuông [`TimeoutInterrupter`](../execution/chay.md#timeoutinterrupterjava) hỏi hàm này mỗi giây từ một luồng khác.

*Làm theo lời hứa của [`TaskRun.stopping`](#taskrunjava). Ai gọi: [`QueryTask.run`](../query/hop-dong.md#querytaskrun).*

```java 288
@Override
public boolean stopping() {
    if (!outdated() && !cancelled) {
        cancelled = !tasks.running(task.id());
    }
    return outdated() || cancelled;
}
```

### `TaskRunner.tasks`

```java 53
private final TaskRepository tasks;
```

### `TaskRunner.handlers`

```java 54
private final Map<String, TaskHandler> handlers;
```

### `TaskRunner.limit`

```java 55
private final int limit;
```

### `TaskRunner.running`

```java 56
private final Map<Long, Run> running = new ConcurrentHashMap<>();
```

### `TaskRunner.chooser`

```java 57
private ScheduledExecutorService chooser;
```

### `TaskRunner.workers`

```java 58
private ExecutorService workers;
```

### `TaskRunner.started`

```java 59
private volatile boolean started;
```

### `TaskRunner.term`

```java 61
private final AtomicInteger term = new AtomicInteger();
```

- **Dòng 61.** `private final AtomicInteger term`: Đánh số mỗi lần bật. Việc của lần bật trước còn sót lại nhận ra mình đã cũ nhờ số này.

## `TaskService.java`

*Service, 206 dòng, `task/application/TaskService.java`.*

Gửi, xem và hủy tác vụ. Việc chạy nằm ở `TaskRunner`.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `EnumMap` (bảng tra có khóa là enum, rất gọn), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](#backgroundtasksjava), [`TaskCancelled`](#taskcancelledjava), [`TasksDeleted`](#tasksdeletedjava), [`Task`](#taskjava), [`Task.Status`](#taskjava), [`TaskFilter`](#taskfilterjava), [`TaskRepository`](#taskrepositoryjava).

### Khai báo

```java 37
@Service
public class TaskService implements BackgroundTasks {
    private static final Logger LOG = LoggerFactory.getLogger(TaskService.class);
    static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int LONGEST_NAME = 200;

    private final TaskRepository tasks;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    TaskService(TaskRepository tasks, PermissionService permissions, ApplicationEventPublisher events) {
        this.tasks = tasks;
        this.permissions = permissions;
        this.events = events;
    }
```

- **Dòng 37.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 38.** `implements`: [`BackgroundTasks`](#backgroundtasksjava) (Gửi việc chạy ở nền, theo dõi và hủy).
- **Dòng 39.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 40.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 43.** `tasks`: [`TaskRepository`](#taskrepositoryjava). Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng.
- **Dòng 44.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 45.** `events`: phát sự kiện cho ai đang nghe.

### `TaskService.submit`

*Làm theo lời hứa của [`BackgroundTasks.submit`](#backgroundtasksjava). Ai gọi: [`DocumentService.submit`](../ai/tai-lieu.md#documentservicesubmit), [`ExtractionService.submit`](../ai/rut-trich.md#extractionservicesubmit), [`ImportRunService.start`](../ingest/viec-nhap.md#importrunservicestart), [`BackupService.start`](../operations/sao-luu.md#backupservicestart), [`BackupService.startCompact`](../operations/sao-luu.md#backupservicestartcompact), [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore) và 1 chỗ khác. Kiểm thử gọi thẳng: `TaskTest`.*

```java 53
@Transactional
@Override
public Task submit(Graph graph, String type, String name, Object input) {
    return add(graph, type, name, input, false);
}
```

- **Dòng 53.** `@Transactional`: Có sẵn giao dịch thì vào chung, chưa có thì mở mới. Nhờ vậy việc và thay đổi sinh ra nó cùng được lưu. [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 54.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 56.** [`TaskService.add`](#taskserviceadd): Tác vụ nằm trong cùng giao dịch với bên gọi: bên gọi hủy thì tác vụ cũng không có.

### `TaskService.submitSystem`

*Làm theo lời hứa của [`BackgroundTasks.submitSystem`](#backgroundtasksjava). Ai gọi: [`SchemaChangeListener.onOlapCleared`](../graphdata/bao-tri.md#schemachangelisteneronolapcleared), [`SchemaChangeListener.submit`](../graphdata/bao-tri.md#schemachangelistenersubmit). Kiểm thử gọi thẳng: `TaskTest`.*

```java 59
@Transactional
@Override
public Task submitSystem(Graph graph, String type, String name, Object input) {
    return add(graph, type, name, input, true);
}
```

- **Dòng 59.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `TaskService.add`

Tác vụ nằm trong cùng giao dịch với bên gọi: bên gọi hủy thì tác vụ cũng không có.

*Ai gọi: [`TaskService.submit`](#taskservicesubmit), [`TaskService.submitSystem`](#taskservicesubmitsystem).*

```java 66
private Task add(Graph graph, String type, String name, Object input, boolean system) {
    LocalDateTime now = LocalDateTime.now();
    String shortName = name.length() <= LONGEST_NAME ? name : name.substring(0, LONGEST_NAME - 1) + "…";
    Task task = tasks.save(new Task(
            null,
            graph.id(),
            type,
            shortName,
            Task.Status.NEW,
            0,
            JSON.writeValueAsString(input),
            null,
            system,
            CurrentUser.name(),
            now,
            now,
            0));
    LOG.info("Thêm tác vụ {} ({}) cho đồ thị {}", task.id(), type, graph.id());
    events.publishEvent(new TaskSubmitted());
    return task;
}
```

- **Dòng 68.** `name.substring(0, LONGEST_NAME - 1) + "…"`: Cột tên dài 200 ký tự. Cắt bớt còn hơn báo lỗi cho người dùng vì một cái tên.
- **Dòng 69.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 84.** `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `TaskService.get`

*Làm theo lời hứa của [`BackgroundTasks.get`](#backgroundtasksjava). Ai gọi: [`TaskService.cancel`](#taskservicecancel), [`TaskService.delete`](#taskservicedelete), [`TaskController.get`](#taskcontrollerget), [`TaskController.cancel`](#taskcontrollercancel), [`AlgorithmService.find`](../algorithm/dich-vu.md#algorithmservicefind), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind). Kiểm thử gọi thẳng: `TaskTest`, `BackupTest`, `RestartTest`.*

```java 88
@Override
public Task get(Graph graph, long id) {
    return some(graph, List.of(id)).stream().findFirst().orElseThrow(() -> missing("Không có tác vụ %d", id));
}
```

- **Dòng 90.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. [`TaskService.some`](#taskservicesome): Vài tác vụ của đồ thị này. `of` của `List`: danh sách ghi sẵn, không sửa được.

### `TaskService.some`

*Làm theo lời hứa của [`BackgroundTasks.some`](#backgroundtasksjava). Ai gọi: [`TaskService.get`](#taskserviceget), [`TaskController.some`](#taskcontrollersome), [`TaskController.delete`](#taskcontrollerdelete), [`ProposalService.running`](../ai/rut-trich.md#proposalservicerunning), [`QueryService.history`](../query/hop-dong.md#queryservicehistory). Kiểm thử gọi thẳng: `TaskTest`.*

```java 93
@Override
public List<Task> some(Graph graph, List<Long> ids) {
    String creator = creator(graph);
    return tasks.findAllById(ids).stream()
            .filter(task -> task.graphId() == graph.id()
                    && (creator.isEmpty() || task.creator().equals(creator)))
            .toList();
}
```

- **Dòng 95.** [`TaskService.creator`](#taskservicecreator): Tên và kết quả của tác vụ có thể chứa dữ liệu, nên ai không xem được cả đồ thị thì chỉ thấy tác vụ của mình.
- **Dòng 96.** `findAllById` của `ListCrudRepository`: đọc nhiều dòng theo khóa chính.
- **Dòng 97.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `TaskService.creator`

Tên và kết quả của tác vụ có thể chứa dữ liệu, nên ai không xem được cả đồ thị thì chỉ thấy tác vụ của mình. Rỗng là thấy hết.

*Ai gọi: [`TaskService.some`](#taskservicesome), [`TaskService.page`](#taskservicepage-2).*

```java 106
private String creator(Graph graph) {
    return permissions.on(graph.space(), graph.name()).whole(Action.READ) ? "" : CurrentUser.name();
}
```

- **Dòng 107.** `? "" : CurrentUser.name()`: Chữ rỗng là thấy hết. Người chỉ xem được một phần đồ thị thì chỉ thấy việc của chính mình, vì kết quả việc của người khác có thể chứa dữ liệu họ không được xem.

### `TaskService.checkOwner`

Dừng hay xóa việc của người khác thì phải là người giữ đồ thị này.

*Ai gọi: [`TaskService.cancel`](#taskservicecancel), [`TaskService.delete`](#taskservicedelete).*

```java 111
private void checkOwner(Graph graph, Task task) {
    if (task.creator().equals(CurrentUser.name())
            || permissions.on(graph.space(), graph.name()).keeps()) {
        return;
    }
    throw forbidden("Tác vụ '%s' là của người khác", task.name());
}
```

- **Dòng 113.** `permissions.on(graph.space(), graph.name()).keeps()`: Người giữ đồ thị dừng được việc của mọi người trong đồ thị đó.

### `TaskService.page`

*Làm theo lời hứa của [`BackgroundTasks.page`](#backgroundtasksjava). Ai gọi: [`AlgorithmService.runs`](../algorithm/dich-vu.md#algorithmserviceruns), [`SimilarService.lastPreparing`](../algorithm/dich-vu.md#similarservicelastpreparing).*

```java 119
@Override
public Page<Task> page(Graph graph, String type, String status, String search, Paging paging) {
    return page(graph, type, status, search, List.of(), paging);
}
```

- **Dòng 121.** [`TaskService.page`](#taskservicepage-2): `names` là những tên cũng được coi là khớp: giao diện dịch tên thuật toán, nên người dùng tìm bằng tên mà kho không có.

### `TaskService.page (2)`

`names` là những tên cũng được coi là khớp: giao diện dịch tên thuật toán, nên người dùng tìm bằng tên mà kho không có.

*Ai gọi: [`TaskService.page`](#taskservicepage), [`TaskController.page`](#taskcontrollerpage).*

```java 128
public Page<Task> page(Graph graph, String type, String status, String search, List<String> names, Paging paging) {
    String text = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
    String name = "%" + text.replaceAll("[\\\\%_]", "\\\\$0") + "%";
    long id = text.matches("#?\\d{1,18}") ? Long.parseLong(text.replace("#", "")) : -1;
    TaskFilter wanted = new TaskFilter(
            graph.id(),
            creator(graph),
            type == null ? "" : type,
            status == null ? "" : status.toUpperCase(Locale.ROOT),
            name,
            names.isEmpty() ? List.of("") : names,
            id);
    long total = tasks.count(wanted);
    return Page.of(tasks.page(wanted, paging.all() ? total : paging.size(), paging.offset()), total, paging);
}
```

- **Dòng 129.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 130.** `text.replaceAll("[\\\\%_]", "\\\\$0")`: Trong SQL `like`, dấu `%` và `_` có nghĩa đặc biệt. Người dùng gõ `50%` thì phải tìm đúng chữ đó, nên đánh dấu chúng lại. `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 131.** Gõ `#12` hoặc `12` là tìm theo số hiệu. Không phải số thì dùng -1, số không việc nào có. `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 138.** `names.isEmpty() ? List.of("") : names`: `in ()` không phải SQL hợp lệ, nên đưa vào một chữ rỗng.
- **Dòng 141.** [`TaskRepository.page`](#taskrepositoryjava): Không kèm dữ liệu vào và kết quả, vì có thể rất lớn.

### `TaskService.busy`

*Làm theo lời hứa của [`BackgroundTasks.busy`](#backgroundtasksjava). Ai gọi: [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace). Kiểm thử gọi thẳng: `Fixture`, `SchemaJobsTest`, `Lab`, `RestartTest`.*

```java 144
@Override
public boolean busy(Graph graph) {
    return tasks.unfinishedSystem(graph.id()) > 0;
}
```

### `TaskService.last`

*Làm theo lời hứa của [`BackgroundTasks.last`](#backgroundtasksjava). Ai gọi: [`DocumentService.submit`](../ai/tai-lieu.md#documentservicesubmit), [`BackupPlans.start`](../operations/sao-luu.md#backupplansstart), [`BackupController.plan`](../operations/sao-luu.md#backupcontrollerplan). Kiểm thử gọi thẳng: `DocumentTest`, `BackupTest`.*

```java 149
@Override
public Optional<Task> last(Graph graph, String type) {
    return tasks.findFirstByGraphIdAndTypeOrderByIdDesc(graph.id(), type);
}
```

### `TaskService.unfinished`

*Làm theo lời hứa của [`BackgroundTasks.unfinished`](#backgroundtasksjava). Ai gọi: [`GraphActivityService.tasks`](../operations/theo-doi.md#graphactivityservicetasks).*

```java 154
@Override
public List<Task> unfinished() {
    return tasks.unfinished();
}
```

### `TaskService.failed`

*Làm theo lời hứa của [`BackgroundTasks.failed`](#backgroundtasksjava). Ai gọi: [`GraphActivityService.failedTasks`](../operations/theo-doi.md#graphactivityservicefailedtasks).*

```java 159
@Override
public List<Task> failed(LocalDateTime since) {
    return tasks.failed(since);
}
```

- **Dòng 161.** [`TaskRepository.failed`](#taskrepositoryfailed): Kết quả của tác vụ hỏng là câu báo lỗi, nên không lớn.

### `TaskService.count`

*Làm theo lời hứa của [`BackgroundTasks.count`](#backgroundtasksjava). Ai gọi: [`MonitorService.overview`](../operations/theo-doi.md#monitorserviceoverview).*

```java 164
@Override
public Map<Status, Long> count(LocalDateTime since) {
    Map<Status, Long> counts = new EnumMap<>(Status.class);
    for (Status status : Status.values()) {
        counts.put(status, tasks.countByStatusAndUpdatedAtAfter(status, since));
    }
    return counts;
}
```

- **Dòng 166.** `new EnumMap<>(Status.class)`: `Map` dành riêng cho khóa kiểu `enum`: nhanh, gọn, và luôn đúng thứ tự khai báo.

### `TaskService.cancel`

*Làm theo lời hứa của [`BackgroundTasks.cancel`](#backgroundtasksjava). Ai gọi: [`TaskController.cancel`](#taskcontrollercancel), [`ProposalService.delete`](../ai/rut-trich.md#proposalservicedelete), [`ImportRunService.stop`](../ingest/viec-nhap.md#importrunservicestop). Kiểm thử gọi thẳng: `TaskTest`.*

```java 173
@Transactional
@Override
public void cancel(Graph graph, long id) {
    Task task = get(graph, id);
    checkOwner(graph, task);
    check(!task.system(), "Tác vụ '%s' do hệ thống tạo để giữ dữ liệu đúng nên không hủy được", task.name());
    check(tasks.cancel(id, LocalDateTime.now()) > 0, "Tác vụ '%s' đã kết thúc", task.name());
    events.publishEvent(new TaskCancelled(graph, id));
}
```

- **Dòng 173.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 177.** [`TaskService.checkOwner`](#taskservicecheckowner): Dừng hay xóa việc của người khác thì phải là người giữ đồ thị này.
- **Dòng 178.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 179.** `check(tasks.cancel(id, LocalDateTime.now()) > 0,`: Giữa lúc xem và lúc bấm hủy, việc có thể đã xong. Số dòng bằng 0 nói lên điều đó.

### `TaskService.delete`

*Làm theo lời hứa của [`BackgroundTasks.delete`](#backgroundtasksjava). Ai gọi: [`TaskController.delete`](#taskcontrollerdelete). Kiểm thử gọi thẳng: `TaskTest`.*

```java 183
@Transactional
@Override
public void delete(Graph graph, List<Long> ids) {
    for (long id : ids) {
        Task task = get(graph, id);
        checkOwner(graph, task);
        check(task.status().finished(), "Tác vụ '%s' chưa kết thúc nên chưa xóa được", task.name());
        tasks.deleteById(id);
    }
    events.publishEvent(new TasksDeleted(graph, ids));
}
```

- **Dòng 183.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 190.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `TaskService.onAccountDeleted`

Tên này sau có thể thuộc về người khác, họ không được coi là chủ của các tác vụ cũ.

Người dùng tên `lan` bị xóa, sau đó có người khác cũng lấy tên `lan`. Không đổi tên chủ thì người mới thấy và hủy được việc của người cũ.

*Ai gọi: Spring, khi có sự kiện.*

```java 196
@EventListener
void onAccountDeleted(AccountDeleted event) {
    tasks.forget(event.username());
}
```

- **Dòng 196.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.

### `TaskService.onGraphDeleted`

Việc nào đang chạy thì dừng lại khi thấy dòng của mình không còn.

*Ai gọi: Spring, khi có sự kiện.*

```java 202
@EventListener
void onGraphDeleted(GraphDeleted event) {
    tasks.deleteByGraph(event.graph().id());
}
```

- **Dòng 202.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

## `TaskSubmitted.java`

*Record, 4 dòng, `task/application/TaskSubmitted.java`.*

Có tác vụ mới trong hàng đợi.

Sự kiện không mang dữ liệu gì, chỉ là tiếng chuông "có việc mới". Không để `public` vì chỉ dùng trong thư mục này.

Phát ra ở: [`TaskService.add`](#taskserviceadd). Nghe ở: [`TaskRunner.afterTaskSubmitted`](#taskrunneraftertasksubmitted).

### Khai báo

```java 4
record TaskSubmitted() {}
```

## `TaskFilter.java`

*Record, 13 dòng, `task/persistence/TaskFilter.java`.*

Điều kiện tìm tác vụ của một đồ thị. Chữ rỗng là bỏ qua điều kiện đó. Tác vụ khớp khi tên giống `name`, hoặc tên nằm trong `names`, hoặc số là `id`.

- `name`: mẫu cho `like`, viết thường
- `names`: không được rỗng, vì danh sách rỗng làm câu SQL sai cú pháp

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 12
public record TaskFilter(
        long graphId, String creator, String type, String status, String name, List<String> names, long id) {}
```

## `TaskRepository.java`

*Repository, 107 dòng, `task/persistence/TaskRepository.java`.*

Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng.

Spring Data JDBC tự viết phần cài đặt của giao diện này lúc khởi động. Hàm có `@Query` thì chạy câu SQL đó, hàm không có thì Spring đọc **tên hàm** để đoán câu SQL.

Mẹo quan trọng nằm ở các câu `update`: đều có `and status = 'RUNNING'` hay tương tự. Nhìn số dòng bị đổi là biết mình thắng hay thua. Tên kỹ thuật: *compare-and-set*.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Task`](#taskjava).

### Khai báo

```java 12
public interface TaskRepository extends ListCrudRepository<Task, Long> {
    String COLUMNS = "id, graph_id, type, name, status, progress, null as input, null as result, system, creator, "
            + "created_at, updated_at, attempts";

    @Query("select * from task where status = 'NEW' order by id limit 1000")
    List<Task> waiting();

    String MATCHING = """
             from task
            where graph_id = :#{#wanted.graphId()}
              and (:#{#wanted.creator()} = '' or creator = :#{#wanted.creator()})
              and (:#{#wanted.type()} = '' or type = :#{#wanted.type()})
              and (:#{#wanted.status()} = '' or status = :#{#wanted.status()})
              and (lower(name) like :#{#wanted.name()} or name in (:#{#wanted.names()}) or id = :#{#wanted.id()})
            """;

    /** Không kèm dữ liệu vào và kết quả, vì có thể rất lớn. */
    @Query("select " + COLUMNS + MATCHING + "order by id desc limit :size offset :offset")
    List<Task> page(TaskFilter wanted, long size, long offset);

    @Query("select count(*)" + MATCHING)
    long count(TaskFilter wanted);

    @Query("select count(*) from task where graph_id = :graphId and system and status in ('NEW', 'RUNNING')")
    long unfinishedSystem(long graphId);

    @Query("select " + COLUMNS + " from task where status in ('NEW', 'RUNNING') order by status desc, id limit 1000")
    List<Task> unfinished();
```

- **Dòng 12.** `extends`: `ListCrudRepository<Task, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `String COLUMNS =`: Danh sách tác vụ không cần dữ liệu vào và kết quả, mà hai cột đó có thể vài mê-ga. `null as input` giữ đủ cột để dựng được `Task`.
- **Dòng 16.** [`@Query`](../annotation.md#query) Câu SQL cố định, không có tham số.
- **Dòng 17.** `waiting`. Ai gọi: [`TaskRunner.choose`](#taskrunnerchoose).
- **Dòng 19.** `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 23.** `and (:#{#wanted.type()} = '' or type = :#{#wanted.type()})`: Chữ rỗng nghĩa là "không lọc". Một câu SQL phục vụ mọi cách lọc, không phải ghép chuỗi.
- **Dòng 29.** [`@Query`](../annotation.md#query) `:size`, `:offset` lấy từ tham số cùng tên.
- **Dòng 30.** `page`. Ai gọi: [`TaskService.page`](#taskservicepage-2).
- **Dòng 32.** [`@Query`](../annotation.md#query) Câu SQL cố định, không có tham số.
- **Dòng 33.** `count`. Ai gọi: [`TaskService.page`](#taskservicepage-2).
- **Dòng 35.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 36.** `unfinishedSystem`. Ai gọi: [`TaskService.busy`](#taskservicebusy).
- **Dòng 38.** `order by status desc`: Theo bảng chữ cái, `RUNNING` đứng sau `NEW`, nên xếp ngược lại là việc đang chạy lên đầu. [`@Query`](../annotation.md#query) Câu SQL cố định, không có tham số.
- **Dòng 39.** `unfinished`. Ai gọi: [`TaskService.unfinished`](#taskserviceunfinished).

### `TaskRepository.failed`

Kết quả của tác vụ hỏng là câu báo lỗi, nên không lớn.

*Ai gọi: [`TaskService.failed`](#taskservicefailed).*

```java 42
@Query("""
        select id, graph_id, type, name, status, progress, null as input, result, system, creator,
          created_at, updated_at, attempts
        from task
        where status = 'FAILED'
          and updated_at > :since
        order by updated_at desc limit 200
        """)
List<Task> failed(LocalDateTime since);
```

- **Dòng 42.** [`@Query`](../annotation.md#query) `:since` lấy từ tham số cùng tên.

### `TaskRepository.start`

*Ai gọi: [`TaskRunner.choose`](#taskrunnerchoose).*

```java 56
@Modifying
@Query("""
        update task
        set status = 'RUNNING', updated_at = :now, attempts = attempts + 1
        where id = :id
          and status = 'NEW'
        """)
int start(long id, LocalDateTime now);
```

- **Dòng 56.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 57.** [`@Query`](../annotation.md#query) `:now`, `:id` lấy từ tham số cùng tên.
- **Dòng 59.** Nhận việc và đếm lần thử trong cùng một câu. Máy sập ngay sau đó thì lần thử vẫn đã được đếm.
- **Dòng 63.** `int start(long id, LocalDateTime now);`: Trả về 0 nghĩa là việc vừa bị hủy trước khi kịp nhận.

### `TaskRepository.finish`

*Ai gọi: [`TaskRunner.run`](#taskrunnerrun), [`TaskRunner.fail`](#taskrunnerfail).*

```java 72
@Modifying
@Query("""
        update task
        set status = :status, progress = :progress, result = :result, updated_at = :now
        where id = :id
          and status = 'RUNNING'
        """)
int finish(long id, Task.Status status, int progress, String result, LocalDateTime now);
```

- **Dòng 72.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 73.** [`@Query`](../annotation.md#query) `:status`, `:progress`, `:result`, `:now`, `:id` lấy từ tham số cùng tên.

### `TaskRepository.giveBack`

Việc dừng lại vì ứng dụng tắt đúng cách, nên lần này không tính.

*Ai gọi: [`TaskRunner.giveBack`](#taskrunnergiveback).*

```java 86
@Modifying
@Query("""
        update task
        set status = 'NEW', progress = 0, attempts = attempts - 1
        where id = :id
          and status = 'RUNNING'
        """)
int giveBack(long id);
```

- **Dòng 86.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 87.** [`@Query`](../annotation.md#query) `:id` lấy từ tham số cùng tên.
- **Dòng 89.** `attempts = attempts - 1`: Tắt máy đàng hoàng thì không tính là một lần sập.

### `TaskRepository.findFirstByGraphIdAndTypeOrderByIdDesc`

```java 52
Optional<Task> findFirstByGraphIdAndTypeOrderByIdDesc(long graphId, String type);
```

- **Dòng 52.** Tên hàm chính là câu hỏi: dòng đầu tiên, theo `graph_id` và `type`, xếp `id` giảm dần.

### `TaskRepository.countByStatusAndUpdatedAtAfter`

```java 54
long countByStatusAndUpdatedAtAfter(Task.Status status, LocalDateTime since);
```

### `TaskRepository.running`

```java 65
@Query("select count(*) > 0 from task where id = :id and status = 'RUNNING'")
boolean running(long id);
```

- **Dòng 65.** [`@Query`](../annotation.md#query) `:id` lấy từ tham số cùng tên.

### `TaskRepository.progress`

```java 68
@Modifying
@Query("update task set progress = :progress, updated_at = :now where id = :id and status = 'RUNNING'")
int progress(long id, int progress, LocalDateTime now);
```

- **Dòng 68.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 69.** [`@Query`](../annotation.md#query) `:progress`, `:now`, `:id` lấy từ tham số cùng tên.

### `TaskRepository.cancel`

```java 81
@Modifying
@Query("update task set status = 'CANCELLED', updated_at = :now where id = :id and status in ('NEW', 'RUNNING')")
int cancel(long id, LocalDateTime now);
```

- **Dòng 81.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 82.** [`@Query`](../annotation.md#query) `:now`, `:id` lấy từ tham số cùng tên.

### `TaskRepository.requeue`

```java 96
@Modifying
@Query("update task set status = 'NEW', progress = 0 where status = 'RUNNING'")
int requeue();
```

- **Dòng 96.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 97.** [`@Query`](../annotation.md#query) Câu SQL cố định, không có tham số.
- **Dòng 98.** `int requeue();`: Chạy lúc khởi động. Không thể còn việc nào thật sự đang chạy, nên mọi dòng `RUNNING` là việc bị bỏ dở.

### `TaskRepository.forget`

```java 100
@Modifying
@Query("update task set creator = '(đã xóa)' where creator = :username")
void forget(String username);
```

- **Dòng 100.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 101.** [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

### `TaskRepository.deleteByGraph`

```java 104
@Modifying
@Query("delete from task where graph_id = :graphId")
void deleteByGraph(long graphId);
```

- **Dòng 104.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 105.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.

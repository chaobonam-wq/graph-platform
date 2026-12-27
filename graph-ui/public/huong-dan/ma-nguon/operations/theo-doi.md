# Theo dõi và bảo vệ bộ nhớ

Thuộc module [`operations`](../operations.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`MemoryInterceptor.java`](#memoryinterceptorjava) | Bean | Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. |
| [`MonitorController.java`](#monitorcontrollerjava) | Controller | Máy chủ đang khỏe hay yếu, đồ thị nào nặng, câu nào đang chạy. |
| [`ServerController.java`](#servercontrollerjava) | Controller | Các máy chủ trong cụm. |
| [`DatabaseHealth.java`](#databasehealthjava) | Bean | Cơ sở dữ liệu SQL có trả lời không, và nhanh hay chậm. |
| [`GraphActivityService.java`](#graphactivityservicejava) | Service | Chuyện đang xảy ra trên mọi đồ thị: đồ thị nào nặng, câu nào đang chạy, câu nào tốn máy, tác vụ nào hỏng. |
| [`GraphSizes.java`](#graphsizesjava) | Bean | Đồ thị to chừng nào, hỏi thẳng từ kho. |
| [`MemoryGuard.java`](#memoryguardjava) | Bean | Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. |
| [`MetricsRecorder.java`](#metricsrecorderjava) | Bean | Cứ mười giây ghi lại tình hình máy chủ một lần, nhớ một giờ gần nhất. |
| [`MonitorService.java`](#monitorservicejava) | Service | Máy chủ khỏe hay yếu: bộ nhớ, ổ đĩa, cơ sở dữ liệu, và đang bận tới đâu. |

## `MemoryInterceptor.java`

*Bean, 30 dòng, `operations/monitor/web/MemoryInterceptor.java`.*

Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `DispatcherType` (yêu cầu này là lần đầu, hay lần xử lý tiếp), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Spring MVC: `HandlerInterceptor` (xen vào trước và sau controller).

**Dùng của dự án:** [`MemoryGuard`](#memoryguardjava).

### Khai báo

```java 13
@Component
public class MemoryInterceptor implements HandlerInterceptor {
    private final MemoryGuard memory;

    MemoryInterceptor(MemoryGuard memory) {
        this.memory = memory;
    }
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 14.** `implements`: `HandlerInterceptor` (xen vào trước và sau controller).
- **Dòng 15.** `memory`: [`MemoryGuard`](#memoryguardjava). Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 17.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 18.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `MemoryInterceptor.preHandle`

*Ai gọi: thư viện, qua `HandlerInterceptor.preHandle`. Kiểm thử gọi thẳng: `MemoryInterceptorTest`.*

```java 21
@Override
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    // Lượt ASYNC là phần kết của một yêu cầu đã nhận từ trước, phải để nó trả lời cho xong.
    boolean finishing = request.getDispatcherType() == DispatcherType.ASYNC;
    if (!finishing && memory.isFull()) {
        throw busy("Máy chủ sắp hết bộ nhớ nên tạm không nhận việc mới, hãy thử lại sau ít phút");
    }
    return true;
}
```

- **Dòng 21.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 24.** `request.getDispatcherType() == DispatcherType.ASYNC`: Lượt thứ hai của một câu trả lời gửi dần: việc đã nhận rồi thì phải cho xong.
- **Dòng 25.** [`MemoryGuard.isFull`](#memoryguardisfull): Bộ nhớ đã quá mức cho phép chưa.

## `MonitorController.java`

*Controller, 72 dòng, `operations/monitor/web/MonitorController.java`.*

Máy chủ đang khỏe hay yếu, đồ thị nào nặng, câu nào đang chạy.

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphActivityService`](#graphactivityservicejava), [`MonitorService`](#monitorservicejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 17
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations")
class MonitorController {
    private final MonitorService monitor;
    private final GraphActivityService activity;

    MonitorController(MonitorService monitor, GraphActivityService activity) {
        this.monitor = monitor;
        this.activity = activity;
    }
```

- **Dòng 17.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 18.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/operations"`.
- **Dòng 20.** `monitor`: [`MonitorService`](#monitorservicejava). Máy chủ khỏe hay yếu: bộ nhớ, ổ đĩa, cơ sở dữ liệu, và đang bận tới đâu.
- **Dòng 21.** `activity`: [`GraphActivityService`](#graphactivityservicejava). Chuyện đang xảy ra trên mọi đồ thị: đồ thị nào nặng, câu nào đang chạy, câu nào tốn máy, tác vụ nào hỏng.

### `MonitorController.overview`

*Địa chỉ: `GET /api/v1.3/operations/overview`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 28
@Allow.SuperAdmin
@GetMapping("/overview")
Object overview() {
    return monitor.overview();
}
```

- **Dòng 28.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 29.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/overview`, tính tiếp từ địa chỉ gốc của controller.

### `MonitorController.graphs`

*Địa chỉ: `GET /api/v1.3/operations/graphs`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 34
@Allow.SuperAdmin
@GetMapping("/graphs")
Object graphs(@RequestParam(defaultValue = "") String query, Paging paging) {
    return activity.graphs(query, paging);
}
```

- **Dòng 34.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 35.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/graphs`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 36.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không gửi thì là ``.

### `MonitorController.running`

*Địa chỉ: `GET /api/v1.3/operations/running`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 40
@Allow.SuperAdmin
@GetMapping("/running")
Object running() {
    return activity.running();
}
```

- **Dòng 40.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 41.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/running`, tính tiếp từ địa chỉ gốc của controller.

### `MonitorController.tasks`

*Địa chỉ: `GET /api/v1.3/operations/tasks`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 46
@Allow.SuperAdmin
@GetMapping("/tasks")
Object tasks() {
    return activity.tasks();
}
```

- **Dòng 46.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/tasks`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 49.** [`GraphActivityService.tasks`](#graphactivityservicetasks): Tác vụ đang chạy và đang chờ của mọi đồ thị.

### `MonitorController.failedTasks`

Tác vụ hỏng trong một ngày qua, đúng những tác vụ được đếm ở `overview`.

*Địa chỉ: `GET /api/v1.3/operations/tasks/failed`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 53
@Allow.SuperAdmin
@GetMapping("/tasks/failed")
Object failedTasks() {
    return activity.failedTasks();
}
```

- **Dòng 53.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 54.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/tasks/failed`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 56.** [`GraphActivityService.failedTasks`](#graphactivityservicefailedtasks): Tác vụ hỏng trong một ngày qua của mọi đồ thị.

### `MonitorController.costlyQueries`

- `hours`: tính từ mấy giờ trước tới nay

*Địa chỉ: `GET /api/v1.3/operations/queries/costly`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 60
@Allow.SuperAdmin
@GetMapping("/queries/costly")
Object costlyQueries(@RequestParam(defaultValue = "24") int hours) {
    return activity.costlyQueries(hours);
}
```

- **Dòng 60.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 61.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/queries/costly`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 62.** [`@RequestParam`](../annotation.md#requestparam) trên `hours`: Lấy từ phần sau dấu `?`, không gửi thì là `24`.
- **Dòng 63.** [`GraphActivityService.costlyQueries`](#graphactivityservicecostlyqueries): Dạng câu nào chiếm nhiều thời gian của máy chủ nhất trong những giờ qua.

### `MonitorController.stop`

*Địa chỉ: `DELETE /api/v1.3/operations/running/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 66
@Audit("Dừng câu đang chạy")
@Allow.SuperAdmin
@DeleteMapping("/running/{id}")
void stop(@PathVariable long id) {
    activity.stop(id);
}
```

- **Dòng 66.** `@Audit("Dừng câu đang chạy")`: Dừng việc của người khác thì phải để lại dấu vết. [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dừng câu đang chạy".
- **Dòng 67.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 68.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/running/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 69.** [`@PathVariable`](../annotation.md#pathvariable) trên `id`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

## `ServerController.java`

*Controller, 56 dòng, `operations/monitor/web/ServerController.java`.*

Các máy chủ trong cụm. Chạy một máy thì danh sách trống, và giao diện không hiện màn hình này.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`Cluster`](../cluster/mot-may.md#clusterjava), [`ClusterMember`](../cluster/mot-may.md#clustermemberjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 18
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations/servers")
class ServerController {
```

- **Dòng 18.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 19.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/operations/servers"`.
- **Dòng 24.** `cluster`: [`Cluster`](../cluster/mot-may.md#clusterjava). Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính.

### `ServerController.NewServer`

- `address`: viết như `d=10.0.0.4:8080:9080`

```java 22
record NewServer(String address) {}
```

- **Dòng 22.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `ServerController.list`

*Địa chỉ: `GET /api/v1.3/operations/servers`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 30
@Allow.SuperAdmin
@GetMapping
Object list() {
    return Map.of("enabled", cluster.enabled(), "servers", cluster.servers());
}
```

- **Dòng 30.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 31.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 33.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. [`Cluster.enabled`](../cluster/mot-may.md#clusterjava): false là chỉ có một máy, và những việc bên dưới không làm được.

### `ServerController.add`

*Địa chỉ: `POST /api/v1.3/operations/servers`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 36
@Audit("Thêm máy chủ vào cụm")
@Allow.SuperAdmin
@PostMapping
void add(@RequestBody NewServer server) {
    cluster.add(ClusterMember.parse(server.address == null ? "" : server.address));
}
```

- **Dòng 36.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm máy chủ vào cụm".
- **Dòng 37.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 39.** [`@RequestBody`](../annotation.md#requestbody) trên `server`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 40.** `Member.parse(server.address == null ? "" : server.address)`: Đọc `d=10.0.0.4:8080:9080` thành tên, địa chỉ, cổng web, cổng Raft. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ServerController.handOver`

Đổi máy chính có chủ ý, ví dụ trước khi tắt máy để bảo trì.

*Địa chỉ: `POST /api/v1.3/operations/servers/{id}/lead`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Đổi máy chính")
@Allow.SuperAdmin
@PostMapping("/{id}/lead")
void handOver(@PathVariable String id) {
    cluster.handOver(id);
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi máy chính".
- **Dòng 44.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{id}/lead`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 46.** [`@PathVariable`](../annotation.md#pathvariable) trên `id`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 47.** [`Cluster.handOver`](../cluster/mot-may.md#clusterjava): Nhường vai máy chính cho máy khác.

### `ServerController.remove`

*Địa chỉ: `DELETE /api/v1.3/operations/servers/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 50
@Audit("Bỏ máy chủ khỏi cụm")
@Allow.SuperAdmin
@DeleteMapping("/{id}")
void remove(@PathVariable String id) {
    cluster.remove(id);
}
```

- **Dòng 50.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ máy chủ khỏi cụm".
- **Dòng 51.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 52.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `ServerController.cluster`

```java 24
private final Cluster cluster;
```

### `ServerController.ServerController`

```java 26
ServerController(Cluster cluster) {
    this.cluster = cluster;
}
```

## `DatabaseHealth.java`

*Bean, 39 dòng, `operations/monitor/application/DatabaseHealth.java`.*

Cơ sở dữ liệu SQL có trả lời không, và nhanh hay chậm.

**Mượn từ thư viện**

- Nói chuyện với SQL (JDBC): `Connection` (một kết nối tới SQL), `DatabaseMetaData` (hỏi SQL có những bảng, cột, khóa nào), `SQLException` (lỗi từ SQL), `DataSource` (nơi xin kết nối SQL).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).

### Khai báo

```java 11
@Component
class DatabaseHealth {
    private static final int PATIENCE_SECONDS = 2;

    private final DataSource database;

    DatabaseHealth(DataSource database) {
        this.database = database;
    }
```

- **Dòng 11.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 13.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 15.** `database`: nơi xin kết nối SQL.

### `DatabaseHealth.Health`

- `product`: tên và phiên bản, rỗng nếu không nối được

```java 22
record Health(String product, boolean alive, long milliseconds) {}
```

### `DatabaseHealth.check`

*Ai gọi: [`MonitorService.overview`](#monitorserviceoverview).*

```java 24
Health check() {
    long start = System.nanoTime();
    try (Connection connection = database.getConnection()) {
        boolean alive = connection.isValid(PATIENCE_SECONDS);
        DatabaseMetaData about = connection.getMetaData();
        return new Health(
                about.getDatabaseProductName() + " " + about.getDatabaseProductVersion(), alive, since(start));
    } catch (SQLException e) {
        return new Health("", false, since(start));
    }
}
```

- **Dòng 25.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 26.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 27.** `connection.isValid(PATIENCE_SECONDS)`: Trình điều khiển tự gửi một câu rất nhẹ. Đợi nhiều nhất hai giây.
- **Dòng 31.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 32.** `return new Health("", false, since(start));`: Không ném lỗi: trang giám sát phải mở được **nhất là** khi SQL hỏng.

### `DatabaseHealth.since`

*Ai gọi: [`DatabaseHealth.check`](#databasehealthcheck).*

```java 36
private static long since(long start) {
    return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
}
```

## `GraphActivityService.java`

*Service, 218 dòng, `operations/monitor/application/GraphActivityService.java`.*

Chuyện đang xảy ra trên mọi đồ thị: đồ thị nào nặng, câu nào đang chạy, câu nào tốn máy, tác vụ nào hỏng.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`RunningWork`](../execution/hop-dong.md#runningworkjava), [`DisplayNames`](dung-chung.md#displaynamesjava), [`QueryStatistics`](../query/hop-dong.md#querystatisticsjava), [`Language`](../query/hop-dong.md#languagejava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 24
@Service
public class GraphActivityService {
    private static final int MOST_GRAPHS = 50;
    private static final int MOST_QUERIES = 100;
    private static final int LONGEST_PERIOD = 24 * 90;

    private final RunningWork running;
    private final GraphCatalog graphs;
    private final GraphSizes sizes;
    private final BackgroundTasks tasks;
    private final DisplayNames displayNames;
    private final QueryStatistics queries;

    GraphActivityService(
            RunningWork running,
            GraphCatalog graphs,
            GraphSizes sizes,
            BackgroundTasks tasks,
            DisplayNames displayNames,
            QueryStatistics queries) {
        this.running = running;
        this.graphs = graphs;
        this.sizes = sizes;
        this.tasks = tasks;
        this.displayNames = displayNames;
        this.queries = queries;
    }
```

- **Dòng 24.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 30.** `running`: [`RunningWork`](../execution/hop-dong.md#runningworkjava). Những việc đang chạy trên các đồ thị.
- **Dòng 31.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 32.** `sizes`: [`GraphSizes`](#graphsizesjava). Đồ thị to chừng nào, hỏi thẳng từ kho.
- **Dòng 33.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 34.** `displayNames`: [`DisplayNames`](dung-chung.md#displaynamesjava). Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó.
- **Dòng 35.** `queries`: [`QueryStatistics`](../query/hop-dong.md#querystatisticsjava). Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người.

### `GraphActivityService.GraphSize`

Số đỉnh và số cạnh là ước lượng, xem `Size`.

```java 53
record GraphSize(
        String space, String spaceNickname, String graph, String nickname, long bytes, long vertices, long edges) {}
```

### `GraphActivityService.AnyTask`

- `place`: nơi tác vụ chạy, viết bằng tên hiển thị
- `problem`: lý do hỏng, null nếu không hỏng

```java 60
record AnyTask(
        long id,
        String space,
        String graph,
        String place,
        String type,
        String name,
        Task.Status status,
        int progress,
        boolean system,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String problem) {}
```

### `GraphActivityService.Query`

- `place`: nơi câu này chạy, viết bằng tên hiển thị

```java 76
record Query(
        long id,
        String username,
        String space,
        String graph,
        String place,
        String content,
        boolean background,
        long milliseconds,
        long reads) {}
```

### `GraphActivityService.CostlyQuery`

Những lần chạy có chung một dạng câu, xem `Usage`.

- `share`: phần thời gian của dạng câu này trong tổng thời gian của các dạng câu được liệt kê, từ 0 tới 1

```java 92
record CostlyQuery(
        String space,
        String graph,
        String place,
        Language language,
        String shape,
        String sample,
        long times,
        long average,
        long longest,
        long total,
        double share,
        long reads,
        long failed,
        LocalDateTime lastRun) {}
```

### `GraphActivityService.graphs`

*Ai gọi: [`MonitorController.graphs`](#monitorcontrollergraphs).*

```java 108
public Page<GraphSize> graphs(String query, Paging paging) {
    DisplayNames.Known known = displayNames.known();
    List<Graph> found = Names.search(
            graphs.all(),
            query,
            graph -> graph.space() + " " + graph.name() + " " + known.of(graph.space(), graph.name()));
    return Page.cut(found, paging.all() ? new Paging(1, MOST_GRAPHS) : paging)
            .map(graph -> {
                GraphSizes.Size size = sizes.of(graph);
                return new GraphSize(
                        graph.space(),
                        known.space(graph.space()),
                        graph.name(),
                        graph.nickname(),
                        size.bytes(),
                        size.vertices(),
                        size.edges());
            });
}
```

- **Dòng 110.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.
- **Dòng 113.** [`DisplayNames.Known.of`](dung-chung.md#displaynamesknownof): Ví dụ "Mặc định / Tập đoàn mẫu". `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 114.** Cắt trang **trước**, đo kích thước sau. Đo cả nghìn đồ thị để hiện 20 thì phí.
- **Dòng 115.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.

### `GraphActivityService.running`

*Ai gọi: [`MonitorController.running`](#monitorcontrollerrunning).*

```java 128
public List<Query> running() {
    DisplayNames.Known known = displayNames.known();
    return running.list().stream()
            .map(one -> new Query(
                    one.id(),
                    one.username(),
                    one.space(),
                    one.graph(),
                    known.of(one.space(), one.graph()),
                    one.content(),
                    one.background(),
                    one.milliseconds(),
                    one.reads()))
            .toList();
}
```

- **Dòng 130.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`RunningWork.list`](../execution/hop-dong.md#runningworkjava): Chạy lâu nhất đứng trước.
- **Dòng 131.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 141.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `GraphActivityService.costlyQueries`

Dạng câu nào chiếm nhiều thời gian của máy chủ nhất trong những giờ qua.

Xếp theo **tổng** thời gian, không theo câu chậm nhất. Câu 50 ms chạy một triệu lần tốn hơn câu 10 giây chạy một lần.

*Ai gọi: [`MonitorController.costlyQueries`](#monitorcontrollercostlyqueries).*

```java 145
public List<CostlyQuery> costlyQueries(int hours) {
    check(hours >= 1 && hours <= LONGEST_PERIOD, "Khoảng thời gian phải từ 1 tới %d giờ", LONGEST_PERIOD);
    List<QueryStatistics.Usage> found =
            queries.costliest(LocalDateTime.now().minusHours(hours), MOST_QUERIES);
    double all = Math.max(
            1, found.stream().mapToLong(QueryStatistics.Usage::total).sum());
    Map<Long, Graph> known = byId();
    DisplayNames.Known names = displayNames.known();
    return found.stream()
            .filter(one -> known.containsKey(one.graphId()))
            .map(one -> {
                Graph graph = known.get(one.graphId());
                return new CostlyQuery(
                        graph.space(),
                        graph.name(),
                        names.of(graph.space(), graph.name()),
                        one.language(),
                        one.shape(),
                        one.sample(),
                        one.times(),
                        one.average(),
                        one.longest(),
                        one.total(),
                        one.total() / all,
                        one.reads(),
                        one.failed(),
                        one.lastRun());
            })
            .toList();
}
```

- **Dòng 146.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 148.** [`QueryStatistics.costliest`](../query/hop-dong.md#querystatisticsjava): Những dạng câu tốn nhất từ lúc `since`, cộng thời gian của mọi lần chạy, tốn nhiều đứng trước. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 149.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 150.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 154.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 168.** `one.total() / all`: Phần trăm so với mọi câu trong danh sách.

### `GraphActivityService.stop`

*Ai gọi: [`MonitorController.stop`](#monitorcontrollerstop).*

```java 176
public void stop(long id) {
    running.stop(id);
}
```

### `GraphActivityService.tasks`

Tác vụ đang chạy và đang chờ của mọi đồ thị.

*Ai gọi: [`MonitorController.tasks`](#monitorcontrollertasks).*

```java 181
public List<AnyTask> tasks() {
    return view(tasks.unfinished());
}
```

- **Dòng 182.** [`BackgroundTasks.unfinished`](../task/tac-vu.md#backgroundtasksjava): Mọi tác vụ chưa xong của cả máy chủ, việc đang chạy đứng trước.

### `GraphActivityService.failedTasks`

Tác vụ hỏng trong một ngày qua của mọi đồ thị.

*Ai gọi: [`MonitorController.failedTasks`](#monitorcontrollerfailedtasks).*

```java 186
public List<AnyTask> failedTasks() {
    return view(tasks.failed(MonitorService.yesterday()));
}
```

- **Dòng 187.** [`BackgroundTasks.failed`](../task/tac-vu.md#backgroundtasksjava): Những tác vụ hỏng của cả máy chủ từ `since` tới giờ, mới đứng trước, kèm lý do.

### `GraphActivityService.byId`

*Ai gọi: [`GraphActivityService.costlyQueries`](#graphactivityservicecostlyqueries), [`GraphActivityService.view`](#graphactivityserviceview).*

```java 190
private Map<Long, Graph> byId() {
    return graphs.all().stream().collect(Collectors.toMap(Graph::id, Function.identity()));
}
```

- **Dòng 191.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.

### `GraphActivityService.view`

*Ai gọi: [`GraphActivityService.tasks`](#graphactivityservicetasks), [`GraphActivityService.failedTasks`](#graphactivityservicefailedtasks).*

```java 194
private List<AnyTask> view(List<Task> some) {
    Map<Long, Graph> known = byId();
    DisplayNames.Known names = displayNames.known();
    return some.stream()
            .filter(task -> known.containsKey(task.graphId()))
            .map(task -> {
                Graph graph = known.get(task.graphId());
                return new AnyTask(
                        task.id(),
                        graph.space(),
                        graph.name(),
                        names.of(graph.space(), graph.name()),
                        task.type(),
                        task.name(),
                        task.status(),
                        task.progress(),
                        task.system(),
                        task.creator(),
                        task.createdAt(),
                        task.updatedAt(),
                        task.result());
            })
            .toList();
}
```

- **Dòng 198.** `filter(task -> known.containsKey(task.graphId()))`: Đồ thị vừa bị xóa giữa hai lần đọc thì bỏ qua.

## `GraphSizes.java`

*Bean, 29 dòng, `operations/monitor/application/GraphSizes.java`.*

Đồ thị to chừng nào, hỏi thẳng từ kho. Nơi khác không cần biết đỉnh và cạnh nằm ở bảng nào.

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava), [`GraphStore`](../store/kho.md#graphstorejava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 10
@Component
class GraphSizes {
    private final GraphStoreAccess storage;

    GraphSizes(GraphStoreAccess storage) {
        this.storage = storage;
    }
```

- **Dòng 10.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 12.** `storage`: [`GraphStoreAccess`](../catalog/hop-dong.md#graphstoreaccessjava). Từ đồ thị tới kho chứa đỉnh và cạnh của nó.

### `GraphSizes.Size`

- `bytes`: dung lượng đĩa đang chiếm
- `vertices`: ước lượng, có thể tính cả phần vừa xóa chưa dọn
- `edges`: ước lượng như trên

```java 23
record Size(long bytes, long vertices, long edges) {}
```

### `GraphSizes.of`

*Ai gọi: [`GraphActivityService.graphs`](#graphactivityservicegraphs).*

```java 25
Size of(Graph graph) {
    GraphStore store = storage.store(graph);
    return new Size(store.bytes(), store.estimate(Table.VERTEX), store.estimate(Table.OUT));
}
```

- **Dòng 27.** `store.estimate(Table.OUT)`: Mỗi cạnh được cất hai lần, chiều đi và chiều về. Đếm một chiều là đủ.

## `MemoryGuard.java`

*Bean, 115 dòng, `operations/monitor/application/MemoryGuard.java`.*

Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. Bộ nhớ đang dùng lúc nào cũng gồm cả rác chưa dọn, nên phải xem phần còn lại ngay sau mỗi lần Java dọn rác. Mà lần dọn nhanh thì bỏ sót nhiều, nên trước khi từ chối phải dọn kỹ một lần rồi xem lại.

Một câu truy vấn nặng có thể làm cả máy chủ hết bộ nhớ, mọi người cùng chết. Lớp này từ chối **người mới** để cứu những người đang làm dở.

**Mượn từ thư viện**

- Đo máy ảo Java: `GarbageCollectionNotificationInfo` (thông tin của một lần dọn bộ nhớ), `GarbageCollectorMXBean` (xem bộ dọn bộ nhớ đã chạy bao nhiêu lần), `ManagementFactory` (cửa vào mọi số đo của máy ảo Java), `MemoryPoolMXBean` (xem từng vùng nhớ), `MemoryType` (vùng nhớ đối tượng hay vùng khác), `Notification` (thông báo từ máy ảo), `NotificationEmitter` (nơi phát thông báo), `NotificationListener` (người nghe thông báo), `CompositeData` (gói số liệu kèm thông báo).
- Danh sách, bảng tra và tiện ích: `Set` (tập hợp không trùng).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian), `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `DoubleSupplier` (trả một số thực).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

### Khai báo

```java 28
@Component
public class MemoryGuard {
    /** Dọn kỹ làm mọi việc khựng lại, nên không được làm dồn dập. */
    private static final long CLEAN_EVERY = TimeUnit.SECONDS.toNanos(30);

    private final double limit;
    private final DoubleSupplier cleaning;
    private final Set<String> heap = ManagementFactory.getMemoryPoolMXBeans().stream()
            .filter(pool -> pool.getType() == MemoryType.HEAP)
            .map(MemoryPoolMXBean::getName)
            .collect(Collectors.toSet());
    private final NotificationListener listener = this::onCollected;
    private final AtomicLong cleaned = new AtomicLong(System.nanoTime() - CLEAN_EVERY);
    private volatile double kept;
```

- **Dòng 28.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 34.** `cleaning`: trả một số thực.
- **Dòng 35.** `heap`: tập hợp không trùng.
- **Dòng 38.** `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 39.** Cất vào biến, vì lúc gỡ phải đưa đúng đối tượng đã đăng ký. Viết `this::onCollected` hai lần là hai đối tượng khác nhau.
- **Dòng 40.** `cleaned`: số đếm lớn nhiều luồng tăng an toàn.
- **Dòng 41.** `private volatile double kept;`: `volatile`: luồng dọn rác ghi, luồng trả lời đọc, và thấy ngay giá trị mới. `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `MemoryGuard (tạo)`

- `limit`: phần bộ nhớ, từ 0 đến 1, mà quá đó thì từ chối

*Kiểm thử gọi thẳng: `MemoryGuardTest`.*

```java 44
@Autowired
MemoryGuard(@Value("${graph.memory.limit:0.9}") double limit) {
    this(limit, MemoryGuard::clean);
}
```

- **Dòng 44.** `@Autowired`: Lớp có hai hàm tạo nên phải chỉ cho Spring biết dùng cái nào. Cái kia dành cho kiểm thử. [`@Autowired`](../annotation.md#autowired) Lớp này có hai constructor, một cái cho kiểm thử. Nhãn chỉ cho Spring cái phải dùng.
- **Dòng 45.** [`@Value`](../annotation.md#value) trên `limit`: Lấy cài đặt `graph.memory.limit`, không đặt thì lấy `0.9`.

### `MemoryGuard.clean`

*Ai gọi: [`MemoryGuard`](#memoryguard-tạo).*

```java 55
private static double clean() {
    System.gc();
    return (double) ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()
            / Runtime.getRuntime().maxMemory();
}
```

- **Dòng 56.** `System.gc();`: Thường thì không nên gọi. Ở đây gọi để chắc chắn là hết bộ nhớ thật trước khi từ chối ai.
- **Dòng 58.** `maxMemory` của `Runtime`: bộ nhớ tối đa Java được dùng.

### `MemoryGuard.listen`

*Ai gọi: Spring, ngay sau khi tạo đối tượng. Kiểm thử gọi thẳng: `MemoryGuardTest`.*

```java 61
@PostConstruct
void listen() {
    for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
        if (collector instanceof NotificationEmitter emitter) {
            emitter.addNotificationListener(listener, null, null);
        }
    }
}
```

- **Dòng 61.** [`@PostConstruct`](../annotation.md#postconstruct) Chạy một lần khi đối tượng vừa tạo xong.
- **Dòng 63.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 64.** `if (collector instanceof NotificationEmitter emitter) {`: Java tự báo mỗi lần dọn rác xong. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `MemoryGuard.stopListening`

*Ai gọi: Spring, lúc ứng dụng tắt. Kiểm thử gọi thẳng: `MemoryGuardTest`.*

```java 70
@PreDestroy
void stopListening() throws Exception {
    for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
        if (collector instanceof NotificationEmitter emitter) {
            emitter.removeNotificationListener(listener);
        }
    }
}
```

- **Dòng 70.** [`@PreDestroy`](../annotation.md#predestroy) Chạy khi ứng dụng đang tắt, để làm nốt việc dở.

### `MemoryGuard.onCollected`

*Ai gọi: [`MemoryGuard`](#memoryguardjava).*

```java 79
private void onCollected(Notification notification, Object nothing) {
    if (!notification.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) {
        return;
    }
    long left = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData())
            .getGcInfo()
            .getMemoryUsageAfterGc()
            .entrySet()
            .stream()
            .filter(pool -> heap.contains(pool.getKey()))
            .mapToLong(pool -> pool.getValue().getUsed())
            .sum();
    collected((double) left / Runtime.getRuntime().maxMemory());
}
```

- **Dòng 85.** `getMemoryUsageAfterGc()`: Bộ nhớ còn lại **sau** khi dọn, tức là phần thật sự đang được giữ.
- **Dòng 86.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

### `MemoryGuard.collected`

- `kept`: phần bộ nhớ vẫn bị giữ sau khi dọn rác

*Ai gọi: [`MemoryGuard.onCollected`](#memoryguardoncollected), [`MemoryGuard.isFull`](#memoryguardisfull). Kiểm thử gọi thẳng: `MemoryGuardTest`, `OperationsApiTest`.*

```java 95
public void collected(double kept) {
    this.kept = kept;
}
```

### `MemoryGuard.kept`

*Ai gọi: [`MonitorService.overview`](#monitorserviceoverview). Kiểm thử gọi thẳng: `MemoryGuardTest`.*

```java 99
public double kept() {
    return kept;
}
```

### `MemoryGuard.isFull`

Bộ nhớ đã quá mức cho phép chưa. Gần tới mức thì dọn rác kỹ một lần rồi mới trả lời.

*Ai gọi: [`MemoryInterceptor.preHandle`](#memoryinterceptorprehandle). Kiểm thử gọi thẳng: `MemoryGuardTest`, `MemoryInterceptorTest`.*

```java 104
public boolean isFull() {
    if (kept <= limit) {
        return false;
    }
    long last = cleaned.get();
    long now = System.nanoTime();
    if (now - last >= CLEAN_EVERY && cleaned.compareAndSet(last, now)) {
        collected(cleaning.getAsDouble());
    }
    return kept > limit;
}
```

- **Dòng 105.** `if (kept <= limit) {`: Gần như lúc nào cũng dừng ở đây, chỉ là so hai con số.
- **Dòng 110.** `cleaned.compareAndSet(last, now)`: Trăm yêu cầu cùng tới thì chỉ một cái được đi dọn. Lệnh này chỉ thành công với người đầu tiên.

### `MemoryGuard.MemoryGuard`

```java 50
MemoryGuard(double limit, DoubleSupplier cleaning) {
    this.limit = limit;
    this.cleaning = cleaning;
}
```

## `MetricsRecorder.java`

*Bean, 92 dòng, `operations/monitor/application/MetricsRecorder.java`.*

Cứ mười giây ghi lại tình hình máy chủ một lần, nhớ một giờ gần nhất. Muốn xem lâu hơn thì dùng Prometheus.

**Mượn từ thư viện**

- Đo máy ảo Java: `OperatingSystemMXBean` (đọc mức dùng CPU, bộ nhớ của máy), `ManagementFactory` (cửa vào mọi số đo của máy ảo Java).
- Đo đạc: `MeterRegistry` (nơi gom mọi số đo của ứng dụng), `Timer` (đo thời gian và số lần của một việc).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `Collection` (kiểu chung của danh sách và tập hợp), `Deque` (hàng đợi hai đầu), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).

**Dùng của dự án:** [`RunningWork`](../execution/hop-dong.md#runningworkjava).

### Khai báo

```java 18
@Component
public class MetricsRecorder {
    private static final int REMEMBERED = 360;
```

- **Dòng 18.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 20.** `private static final int REMEMBERED = 360;`: 360 lần, mỗi lần 10 giây, là một giờ.
- **Dòng 43.** `meters`: nơi gom mọi số đo của ứng dụng.
- **Dòng 44.** `running`: [`RunningWork`](../execution/hop-dong.md#runningworkjava). Những việc đang chạy trên các đồ thị.
- **Dòng 45.** `system`: đọc mức dùng CPU, bộ nhớ của máy.
- **Dòng 46.** `samples`: hàng đợi hai đầu.

### `MetricsRecorder.Sample`

Tình hình ở một thời điểm.

- `cpu`: phần CPU của cả máy mà máy chủ này dùng, từ 0 đến 1
- `heap`: bộ nhớ Java đang dùng, tính cả rác chưa dọn
- `requests`: số yêu cầu mỗi giây, tính từ lần ghi trước
- `milliseconds`: thời gian trả lời trung bình
- `errors`: số yêu cầu mà máy chủ bị lỗi (mã 5xx), tính từ lần ghi trước

```java 31
record Sample(
        LocalDateTime time,
        double cpu,
        long heap,
        double requests,
        double milliseconds,
        long errors,
        int running) {}
```

### `MetricsRecorder.Total`

Các bộ đếm chỉ có tăng, nên phải nhớ lần đọc trước để biết khoảng vừa rồi có bao nhiêu.

```java 41
private record Total(long nanos, long requests, double milliseconds, long errors) {}
```

### `MetricsRecorder (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 49
MetricsRecorder(MeterRegistry meters, RunningWork running) {
    this.meters = meters;
    this.running = running;
    this.before = total();
}
```

- **Dòng 52.** `this.before = total();`: Phải có mốc đầu tiên để lần sau trừ đi.

### `MetricsRecorder.record`

*Ai gọi: bộ hẹn giờ của Spring. Kiểm thử gọi thẳng: `OperationsApiTest`.*

```java 55
@Scheduled(fixedRateString = "10s")
public synchronized void record() {
    Total now = total();
    long requests = now.requests - before.requests;
    double seconds = Math.max(1, now.nanos - before.nanos) / 1e9;
    Runtime java = Runtime.getRuntime();
    samples.addLast(new Sample(
            LocalDateTime.now(),
            Math.max(0, system.getProcessCpuLoad()),
            java.totalMemory() - java.freeMemory(),
            requests / seconds,
            requests == 0 ? 0 : (now.milliseconds - before.milliseconds) / requests,
            now.errors - before.errors,
            running.list().size()));
    if (samples.size() > REMEMBERED) {
        samples.removeFirst();
    }
    before = now;
}
```

- **Dòng 55.** [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại mỗi 10 giây.
- **Dòng 56.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 58.** `long requests = now.requests - before.requests;`: Bộ đếm chỉ tăng, như công tơ điện. Muốn biết tháng này dùng bao nhiêu thì lấy số mới trừ số cũ.
- **Dòng 63.** `Math.max(0, system.getProcessCpuLoad())`: Java trả về số âm khi chưa đo được.
- **Dòng 66.** `requests == 0 ? 0 :`: Không có yêu cầu nào thì không chia cho 0.
- **Dòng 68.** [`RunningWork.list`](../execution/hop-dong.md#runningworkjava): Chạy lâu nhất đứng trước.

### `MetricsRecorder.samples`

*Ai gọi: [`MonitorService.overview`](#monitorserviceoverview).*

```java 75
synchronized List<Sample> samples() {
    return List.copyOf(samples);
}
```

- **Dòng 76.** `return List.copyOf(samples);`: Trả bản chép. Người đọc cầm danh sách gốc thì lần ghi kế tiếp làm họ lỗi. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `MetricsRecorder.total`

*Ai gọi: [`MetricsRecorder`](#metricsrecorder-tạo), [`MetricsRecorder.record`](#metricsrecorderrecord).*

```java 79
private Total total() {
    Collection<Timer> timers = meters.find("http.server.requests").timers();
    return new Total(
            System.nanoTime(),
            timers.stream().mapToLong(Timer::count).sum(),
            timers.stream()
                    .mapToDouble(timer -> timer.totalTime(TimeUnit.MILLISECONDS))
                    .sum(),
            timers.stream()
                    .filter(timer -> "SERVER_ERROR".equals(timer.getId().getTag("outcome")))
                    .mapToLong(Timer::count)
                    .sum());
}
```

- **Dòng 80.** `meters.find("http.server.requests").timers()`: Spring Boot tự đếm mọi yêu cầu web dưới tên này.
- **Dòng 85.** `mapToDouble` của `Stream`: đổi từng phần tử thành số thực.

### `MetricsRecorder.meters`

```java 43
private final MeterRegistry meters;
```

### `MetricsRecorder.running`

```java 44
private final RunningWork running;
```

### `MetricsRecorder.system`

```java 45
private final OperatingSystemMXBean system = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
```

### `MetricsRecorder.samples`

```java 46
private final Deque<Sample> samples = new ArrayDeque<>();
```

### `MetricsRecorder.before`

```java 47
private Total before;
```

## `MonitorService.java`

*Service, 81 dòng, `operations/monitor/application/MonitorService.java`.*

Máy chủ khỏe hay yếu: bộ nhớ, ổ đĩa, cơ sở dữ liệu, và đang bận tới đâu.

Lớp này có mười thứ phụ thuộc vì nhiệm vụ của nó đúng là đi gom số từ khắp nơi. Nó không tính toán gì phức tạp.

**Mượn từ thư viện**

- Đo máy ảo Java: `ManagementFactory` (cửa vào mọi số đo của máy ảo Java).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`RunningWork`](../execution/hop-dong.md#runningworkjava), [`GraphStores`](../store/kho.md#graphstoresjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 15
@Service
public class MonitorService {
    private final MetricsRecorder metricsRecorder;
    private final MemoryGuard memory;
    private final RunningWork running;
    private final GraphCatalog graphs;
    private final GraphStores stores;
    private final BackgroundTasks tasks;
    private final DatabaseHealth database;

    MonitorService(
            MetricsRecorder metricsRecorder,
            MemoryGuard memory,
            RunningWork running,
            GraphCatalog graphs,
            GraphStores stores,
            BackgroundTasks tasks,
            DatabaseHealth database) {
        this.metricsRecorder = metricsRecorder;
        this.memory = memory;
        this.running = running;
        this.graphs = graphs;
        this.stores = stores;
        this.tasks = tasks;
        this.database = database;
    }
```

- **Dòng 15.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 17.** `metricsRecorder`: [`MetricsRecorder`](#metricsrecorderjava). Cứ mười giây ghi lại tình hình máy chủ một lần, nhớ một giờ gần nhất.
- **Dòng 18.** `memory`: [`MemoryGuard`](#memoryguardjava). Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được.
- **Dòng 19.** `running`: [`RunningWork`](../execution/hop-dong.md#runningworkjava). Những việc đang chạy trên các đồ thị.
- **Dòng 20.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 21.** `stores`: [`GraphStores`](../store/kho.md#graphstoresjava). Mở, tạo và xóa kho dữ liệu.
- **Dòng 22.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 23.** `database`: [`DatabaseHealth`](#databasehealthjava). Cơ sở dữ liệu SQL có trả lời không, và nhanh hay chậm.

### `MonitorService.Overview`

- `uptime`: mili giây từ lúc bật máy chủ
- `heapKept`: phần bộ nhớ vẫn bị giữ sau khi dọn rác
- `tasks`: số tác vụ theo trạng thái trong một ngày qua

```java 47
record Overview(
        String java,
        int processors,
        long uptime,
        long heap,
        long heapMax,
        double heapKept,
        GraphStores.Disk disk,
        DatabaseHealth.Health database,
        int graphs,
        Map<Task.Status, Long> tasks,
        int running,
        List<MetricsRecorder.Sample> samples) {}
```

### `MonitorService.overview`

*Ai gọi: [`MonitorController.overview`](#monitorcontrolleroverview).*

```java 61
public Overview overview() {
    Runtime java = Runtime.getRuntime();
    return new Overview(
            Runtime.version().toString(),
            java.availableProcessors(),
            ManagementFactory.getRuntimeMXBean().getUptime(),
            java.totalMemory() - java.freeMemory(),
            java.maxMemory(),
            memory.kept(),
            stores.disk(),
            database.check(),
            graphs.all().size(),
            tasks.count(yesterday()),
            running.list().size(),
            metricsRecorder.samples());
}
```

- **Dòng 65.** `availableProcessors` của `Runtime`: số lõi của máy.
- **Dòng 67.** `java.totalMemory() - java.freeMemory()`: Bộ nhớ đang dùng, gồm cả rác chưa dọn. `memory.kept()` mới là phần giữ thật.
- **Dòng 73.** [`BackgroundTasks.count`](../task/tac-vu.md#backgroundtasksjava): Số tác vụ của cả máy chủ theo trạng thái, tính những tác vụ đổi trạng thái sau `since`.
- **Dòng 74.** [`RunningWork.list`](../execution/hop-dong.md#runningworkjava): Chạy lâu nhất đứng trước.

### `MonitorService.yesterday`

*Ai gọi: [`GraphActivityService.failedTasks`](#graphactivityservicefailedtasks), [`MonitorService.overview`](#monitorserviceoverview).*

```java 78
static LocalDateTime yesterday() {
    return LocalDateTime.now().minusDays(1);
}
```

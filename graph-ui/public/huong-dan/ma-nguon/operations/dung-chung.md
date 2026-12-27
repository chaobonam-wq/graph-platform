# Phần dùng chung và cấu hình web

Thuộc module [`operations`](../operations.md).

Trang này có 5 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`operations/package-info.java`](#operationspackage-infojava) | Khai báo package | Vận hành: theo dõi máy chủ, nhật ký ai đã làm gì, sao lưu và khôi phục, tài liệu API. |
| [`ApiDocs.java`](#apidocsjava) | Cấu hình Spring | Tài liệu API theo chuẩn OpenAPI, cho người viết chương trình gọi tới máy chủ này. |
| [`ConfigController.java`](#configcontrollerjava) | Controller | Giao diện hỏi địa chỉ này trước khi đăng nhập, để biết cần hiện những màn hình nào. |
| [`WebInterceptorConfig.java`](#webinterceptorconfigjava) | Cấu hình Spring | Những việc làm quanh mọi yêu cầu gửi tới API. |
| [`DisplayNames.java`](#displaynamesjava) | Bean | Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó. |

## `operations/package-info.java`

Vận hành: theo dõi máy chủ, nhật ký ai đã làm gì, sao lưu và khôi phục, tài liệu API. Ba việc đầu không dính gì tới nhau nên chia theo việc trước, bên trong mỗi việc lại chia `web`, `application`, `domain`, `persistence` như mọi miền.

Các thư mục:
- `audit`: nhật ký: ai đã làm gì, lúc nào, có được không
- `backup`: sao lưu, khôi phục, lịch sao lưu, dọn kho
- `monitor`: máy chủ khỏe hay yếu, đang chạy những gì, và từ chối bớt khi sắp hết bộ nhớ
- `application`, `web`: phần các việc trên dùng chung: tên hiển thị, những việc làm quanh mọi yêu cầu, tài liệu API

Đọc mã thì bắt đầu từ đây. Sao lưu một đồ thị:
- `backup.web.BackupController` gọi `backup.application.BackupService`, vốn gửi một tác vụ nền
- `backup.application.BackupTasks` chạy trên luồng của `task` và kiểm lại quyền của người gửi
- `backup.application.GraphSnapshots` chụp schema, biến và kho của cùng một thời điểm
- `backup.application.BackupFiles` nén thành một file, rồi `BackupService` ghi dòng vào SQL

Bài thử đi hết đường đó: `operations/backup/application/BackupTest`.

```java 27
@ApplicationModule(
        allowedDependencies = {
            "query::api",
            "query::model",
            "execution::api",
            "schema::api",
            "task::api",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::storage",
            "catalog::version",
            "auth::api",
            "auth::event",
            "cluster::api",
            "cluster::model",
            "cluster::event",
            "store::engine",
            "store::model",
            "store::error",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.operations;
```

- **Dòng 27.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `query::api`, `query::model`, `execution::api`, `schema::api`, `task::api`, `task::model`, `catalog::api`, `catalog::event`, `catalog::model`, `catalog::storage`, `catalog::version`, `auth::api`, `auth::event`, `cluster::api`, `cluster::model`, `cluster::event`, `store::engine`, `store::model`, `store::error`, `web::api`, `shared::paging`, `shared::runtime`, `shared::text`, `shared::error`.

## `ApiDocs.java`

*Cấu hình Spring, 136 dòng, `operations/web/ApiDocs.java`.*

Tài liệu API theo chuẩn OpenAPI, cho người viết chương trình gọi tới máy chủ này. Tài liệu sinh từ chính mã nguồn nên không bị cũ: tên việc lấy từ `Audit`, ai gọi được lấy từ `Allow`.

*OpenAPI* là chuẩn mô tả API bằng một file JSON. *Swagger UI* đọc file đó và vẽ thành trang web có nút gọi thử, ở `/api/docs`.

**Mượn từ thư viện**

- Tài liệu API: `ModelResolver` (đổi kiểu Java thành mô tả trong tài liệu API), `Components` (các phần dùng chung trong tài liệu API), `OpenAPI` (cả bản tài liệu API), `Operation` (mô tả một địa chỉ API), `Info` (tên và phiên bản của API), `IntegerSchema` (mô tả một số nguyên), `QueryParameter` (mô tả một tham số sau dấu `?`), `SecurityRequirement` (địa chỉ này cần đăng nhập kiểu nào), `SecurityScheme` (mô tả một kiểu đăng nhập), `Tag` (nhóm các địa chỉ API), `GlobalOperationCustomizer` (sửa mô tả của mọi địa chỉ API), `SpringDocUtils` (dặn bộ sinh tài liệu bỏ qua hay thay kiểu nào).
- Tự viết annotation: `Annotation` (kiểu chung của mọi annotation).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring MVC: `HandlerMethod` (hàm controller sắp được gọi).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`Paging`](../shared/chung.md#pagingjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 33
@Configuration
class ApiDocs {
    private static final String TOKEN = "token";
```

- **Dòng 33.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 35.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 62.** `CALLERS`: bảng tra từ khóa ra giá trị.

### `ApiDocs.Area`

Các miền có địa chỉ API, theo thứ tự hiện ra. Tên hằng là tên thư mục chứa controller.

```java 38
private enum Area {
    AUTH("Tài khoản và quyền"),
    CATALOG("Không gian và đồ thị"),
    SCHEMA("Cấu trúc đồ thị"),
    GRAPHDATA("Đỉnh và cạnh"),
    QUERY("Truy vấn"),
    ALGORITHM("Thuật toán"),
    INGEST("Nhập dữ liệu"),
    TASK("Tác vụ chạy nền"),
    AI("AI"),
    OPERATIONS("Vận hành");

    private final String title;

    Area(String title) {
        this.title = title;
    }
```

- **Dòng 38.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 50.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 53.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ApiDocs.Area.of`

*Ai gọi: [`ApiDocs.describe`](#apidocsdescribe).*

```java 56
static Area of(HandlerMethod handler) {
    return valueOf(
            handler.getBeanType().getPackageName().split("\\.")[2].toUpperCase(Locale.ROOT));
}
```

- **Dòng 58.** `vn.graphplatform.auth.token` tách theo dấu chấm, phần thứ ba là `auth`. Thêm module có địa chỉ API thì phải thêm vào [`ApiDocs.Area`](#apidocsjava). `split` của `String`: cắt chuỗi tại dấu ngăn cách.

### `ApiDocs.openApi`

*Ai gọi: Spring, lúc khởi động.*

```java 75
@Bean
OpenAPI openApi() {
    SpringDocUtils.getConfig().addRequestWrapperToIgnore(Paging.class);
    return new OpenAPI()
            .info(new Info().title("Nền tảng đồ thị").version("v1.3").description("""
                    Mọi câu trả lời có dạng `{"status", "data", "message", "path"}`; \
                    phần cần dùng nằm trong `data`. \
                    Chương trình gọi API bằng khóa tạo ở trang Hồ sơ, \
                    gửi trong tiêu đề `Authorization: Bearer <khóa>`."""))
            .tags(Arrays.stream(Area.values())
                    .map(area -> new Tag().name(area.title))
                    .toList())
            .components(new Components()
                    .addSecuritySchemes(
                            TOKEN,
                            new SecurityScheme()
                                    .type(SecurityScheme.Type.HTTP)
                                    .scheme("bearer")))
            .addSecurityItem(new SecurityRequirement().addList(TOKEN));
}
```

- **Dòng 75.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 77.** [`Paging`](../shared/chung.md#pagingjava) là kiểu riêng, công cụ không hiểu. Bảo nó bỏ qua, rồi tự thêm hai tham số ở `addPaging`.
- **Dòng 79.** `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 84.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.
- **Dòng 85.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 86.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 93.** `.addSecurityItem(new SecurityRequirement().addList(TOKEN))`: Hiện nút **Authorize** để dán token.

### `ApiDocs.sameNames`

Dùng đúng bộ đọc ghi JSON của máy chủ, nên tên trường trong tài liệu giống hệt tên thật.

*Ai gọi: Spring, lúc khởi động.*

```java 97
@Bean
ModelResolver sameNames(JsonMapper json) {
    return new ModelResolver(json);
}
```

- **Dòng 97.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 99.** `new ModelResolver(json)`: Dùng chung bộ JSON đã cài kiểu tên `snake_case`.

### `ApiDocs.describe`

*Ai gọi: Spring, lúc khởi động.*

```java 102
@Bean
GlobalOperationCustomizer describe() {
    return (operation, handler) -> {
        Audit audit = handler.getMethodAnnotation(Audit.class);
        if (audit != null && !audit.value().isBlank()) {
            operation.setSummary(audit.value());
        }
        callers(handler).ifPresent(who -> operation.setDescription("Ai gọi được: " + who + "."));
        operation.setTags(List.of(Area.of(handler).title));
        if (Arrays.stream(handler.getMethodParameters())
                .anyMatch(parameter -> parameter.getParameterType() == Paging.class)) {
            addPaging(operation);
        }
        return operation;
    };
}
```

- **Dòng 102.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 104.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 106.** `if (audit != null && !audit.value().isBlank()) {`: Câu `@Audit("Xóa đồ thị")` vừa dùng cho nhật ký vừa thành tên trong tài liệu. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 109.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.
- **Dòng 110.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 112.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `ApiDocs.callers`

*Ai gọi: [`ApiDocs.describe`](#apidocsdescribe).*

```java 119
private static Optional<String> callers(HandlerMethod handler) {
    return CALLERS.entrySet().stream()
            .filter(caller -> handler.hasMethodAnnotation(caller.getKey()))
            .map(Map.Entry::getValue)
            .findFirst();
}
```

- **Dòng 120.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 121.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 122.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 123.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `ApiDocs.addPaging`

*Ai gọi: [`ApiDocs.describe`](#apidocsdescribe).*

```java 126
private static void addPaging(Operation operation) {
    operation.addParametersItem(new QueryParameter()
            .name("page_no")
            .description("Trang thứ mấy, tính từ 1")
            .schema(new IntegerSchema()));
    operation.addParametersItem(new QueryParameter()
            .name("page_size")
            .description("Số dòng mỗi trang, -1 là tất cả")
            .schema(new IntegerSchema()));
}
```

### `ApiDocs.CALLERS`

```java 62
private static final Map<Class<? extends Annotation>, String> CALLERS = Map.ofEntries(
        Map.entry(Allow.Anyone.class, "ai cũng gọi được, kể cả khi chưa đăng nhập"),
        Map.entry(Allow.User.class, "mọi người có tài khoản"),
        Map.entry(Allow.SignedIn.class, "người đăng nhập bằng mật khẩu; API token không dùng được"),
        Map.entry(Allow.SuperAdmin.class, "quản trị hệ thống"),
        Map.entry(Allow.SpaceAdmin.class, "quản trị không gian"),
        Map.entry(Allow.SpaceMember.class, "người có mặt trong không gian"),
        Map.entry(Allow.SpaceWriter.class, "người ghi được vào ít nhất một đồ thị của không gian"),
        Map.entry(Allow.GraphReader.class, "người xem được đồ thị"),
        Map.entry(Allow.GraphWriter.class, "người ghi được vào đồ thị"),
        Map.entry(Allow.GraphRunner.class, "người được chạy truy vấn và thuật toán"),
        Map.entry(Allow.GraphKeeper.class, "người ghi và xóa được mọi loại trong đồ thị"));
```

- **Dòng 63.** `entry` của `Map`: một cặp khóa và giá trị.

## `ConfigController.java`

*Controller, 51 dòng, `operations/web/ConfigController.java`.*

Giao diện hỏi địa chỉ này trước khi đăng nhập, để biết cần hiện những màn hình nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`Cluster`](../cluster/mot-may.md#clusterjava), [`ApiPaths`](../web/http.md#apipathsjava).

### Khai báo

```java 14
@RestController
class ConfigController {
    private static final List<String> READY = List.of(
            "pd_enabled",
            "server_capabilities_verified",
            "auth_enabled",
            "graph_create_enabled",
            "schema_clone_enabled",
            "gremlin_enabled",
            "cypher_enabled",
            "algorithms_enabled",
            "data_import_enabled",
            "text2gql_enabled");

    private final boolean companyLogin;
    private final boolean kafka;
    private final Cluster cluster;
```

- **Dòng 14.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 16.** `private static final List<String> READY`: Giao diện gốc hỏi từng tính năng có hay không. Ở đây có đủ nên luôn trả `true`.
- **Dòng 30.** `cluster`: [`Cluster`](../cluster/mot-may.md#clusterjava). Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính.

### `ConfigController (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 32
ConfigController(
        @Value("${graph.oidc.enabled:false}") boolean companyLogin,
        @Value("${spring.kafka.bootstrap-servers:}") String kafkaServers,
        Cluster cluster) {
    this.companyLogin = companyLogin;
    this.kafka = !kafkaServers.isBlank();
    this.cluster = cluster;
}
```

- **Dòng 33.** [`@Value`](../annotation.md#value) trên `companyLogin`: Lấy cài đặt `graph.oidc.enabled`, không đặt thì lấy `false`.
- **Dòng 34.** Dấu hai chấm rồi để trống: không khai thì nhận chuỗi rỗng thay vì lỗi khởi động. [`@Value`](../annotation.md#value) trên `kafkaServers`: Lấy cài đặt `spring.kafka.bootstrap-servers`, không đặt thì là rỗng.

### `ConfigController.config`

*Địa chỉ: `GET /api/v1.3/config`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 41
@Allow.Anyone
@GetMapping(ApiPaths.ROOT + "/config")
Object config() {
    Map<String, Object> view = new LinkedHashMap<>();
    READY.forEach(name -> view.put(name, true));
    view.put("company_login_enabled", companyLogin);
    view.put("cluster_enabled", cluster.enabled());
    view.put("kafka_enabled", kafka);
    return view;
}
```

- **Dòng 41.** [`@Allow.Anyone`](../annotation.md#allowanyone) Chỉ bất kỳ ai, kể cả chưa đăng nhập được gọi. Người khác nhận mã 403.
- **Dòng 42.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/config`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 45.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 47.** [`Cluster.enabled`](../cluster/mot-may.md#clusterjava): false là chỉ có một máy, và những việc bên dưới không làm được.

## `WebInterceptorConfig.java`

*Cấu hình Spring, 28 dòng, `operations/web/WebInterceptorConfig.java`.*

Những việc làm quanh mọi yêu cầu gửi tới API.

**Mượn từ thư viện**

- Spring MVC: `InterceptorRegistry` (đăng ký phần xen vào), `WebMvcConfigurer` (chỉnh Spring MVC).

**Dùng của dự án:** [`AuditInterceptor`](nhat-ky.md#auditinterceptorjava), [`MemoryInterceptor`](theo-doi.md#memoryinterceptorjava).

### Khai báo

```java 10
@Configuration
class WebInterceptorConfig implements WebMvcConfigurer {
    private final AuditInterceptor audit;
    private final MemoryInterceptor memory;

    WebInterceptorConfig(AuditInterceptor audit, MemoryInterceptor memory) {
        this.audit = audit;
        this.memory = memory;
    }
```

- **Dòng 10.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 11.** `implements`: `WebMvcConfigurer` (chỉnh Spring MVC).
- **Dòng 12.** `audit`: [`AuditInterceptor`](nhat-ky.md#auditinterceptorjava). Ghi nhật ký cho mọi địa chỉ API có nhãn `Audit`, kể cả khi việc đó bị từ chối.
- **Dòng 13.** `memory`: [`MemoryInterceptor`](theo-doi.md#memoryinterceptorjava). Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được.
- **Dòng 15.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `WebInterceptorConfig.addInterceptors`

Nhật ký đứng ngoài cùng, nên yêu cầu bị từ chối vì thiếu bộ nhớ cũng được ghi lại.

*Ai gọi: thư viện, qua `WebMvcConfigurer.addInterceptors`.*

```java 21
@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(audit).addPathPatterns("/api/**");
    registry.addInterceptor(memory)
            .addPathPatterns("/api/**")
            .excludePathPatterns("/api/*/config", "/api/*/auth/**", "/api/*/operations/**");
}
```

- **Dòng 21.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 23.** `registry.addInterceptor(audit).addPathPatterns("/api/**");`: Khai trước là đứng ngoài.
- **Dòng 26.** Hết bộ nhớ thì quản trị viên vẫn phải đăng nhập và vào trang giám sát được, để còn dừng câu đang ngốn bộ nhớ.

## `DisplayNames.java`

*Bean, 79 dòng, `operations/application/DisplayNames.java`.*

Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó. Nhật ký chỉ lưu tên kỹ thuật, vì tên hiển thị đổi được.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 17
@Component
public class DisplayNames {
    private final GraphCatalog graphs;

    DisplayNames(GraphCatalog graphs) {
        this.graphs = graphs;
    }
```

- **Dòng 17.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 19.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `DisplayNames.Known`

Tên hiển thị vào lúc này, tra một lần rồi dùng cho cả danh sách.

```java 26
public static final class Known {
    private final Map<String, String> spaces;
    private final Map<String, String> graphs;

    private Known(Map<String, String> spaces, Map<String, String> graphs) {
        this.spaces = spaces;
        this.graphs = graphs;
    }
```

- **Dòng 27.** `spaces`: bảng tra từ khóa ra giá trị.

### `DisplayNames.Known.of`

Ví dụ "Mặc định / Tập đoàn mẫu". Thứ đã xóa thì chỉ còn tên kỹ thuật.

*Ai gọi: [`AuditLog.row`](nhat-ky.md#auditlogrow), [`GraphActivityService.graphs`](theo-doi.md#graphactivityservicegraphs), [`GraphActivityService.running`](theo-doi.md#graphactivityservicerunning), [`GraphActivityService.costlyQueries`](theo-doi.md#graphactivityservicecostlyqueries), [`GraphActivityService.view`](theo-doi.md#graphactivityserviceview).*

```java 36
public String of(String space, String graph) {
    if (space == null) {
        return "";
    }
    return space(space) + (graph == null ? "" : " / " + graphs.getOrDefault(space + "/" + graph, graph));
}
```

- **Dòng 40.** `graphs.getOrDefault(space + "/" + graph, graph)`: Không tìm thấy thì trả lại chính tên kỹ thuật. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `DisplayNames.Known.space`

*Ai gọi: [`DisplayNames.Known.of`](#displaynamesknownof), [`GraphActivityService.graphs`](theo-doi.md#graphactivityservicegraphs).*

```java 43
public String space(String name) {
    return spaces.getOrDefault(name, name);
}
```

### `DisplayNames.known`

*Ai gọi: [`AuditLog.page`](nhat-ky.md#auditlogpage), [`GraphActivityService.graphs`](theo-doi.md#graphactivityservicegraphs), [`GraphActivityService.running`](theo-doi.md#graphactivityservicerunning), [`GraphActivityService.costlyQueries`](theo-doi.md#graphactivityservicecostlyqueries), [`GraphActivityService.view`](theo-doi.md#graphactivityserviceview).*

```java 48
public Known known() {
    return new Known(
            graphs.spaceNames(),
            graphs.all().stream()
                    .collect(Collectors.toMap(graph -> graph.space() + "/" + graph.name(), Graph::nickname)));
}
```

- **Dòng 50.** [`GraphCatalog.spaceNames`](../catalog/hop-dong.md#graphcatalogjava): Tên kỹ thuật của từng không gian → tên hiển thị.
- **Dòng 52.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.

### `DisplayNames.spaces`

Tên kỹ thuật của những không gian khớp với chữ này.

*Ai gọi: [`AuditLog.page`](nhat-ky.md#auditlogpage).*

```java 56
public List<String> spaces(String text) {
    return matching(List.copyOf(graphs.spaceNames().entrySet()), text, Map.Entry::getKey, Map.Entry::getValue);
}
```

- **Dòng 57.** [`DisplayNames.matching`](#displaynamesmatching): Luôn kèm chính chữ người dùng gõ, vì thứ họ tìm có thể đã bị xóa nên không còn trong danh sách. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `DisplayNames.graphs`

Tên kỹ thuật của những đồ thị khớp với chữ này.

*Ai gọi: [`AuditLog.page`](nhat-ky.md#auditlogpage).*

```java 61
public List<String> graphs(String text) {
    return matching(graphs.all(), text, Graph::name, Graph::nickname);
}
```

### `DisplayNames.matching`

Luôn kèm chính chữ người dùng gõ, vì thứ họ tìm có thể đã bị xóa nên không còn trong danh sách.

*Ai gọi: [`DisplayNames.spaces`](#displaynamesspaces), [`DisplayNames.graphs`](#displaynamesgraphs).*

```java 66
private static <T> List<String> matching(
        List<T> all, String text, Function<T, String> name, Function<T, String> shown) {
    String wanted = text.strip();
    if (wanted.isEmpty()) {
        return List.of("");
    }
    return Stream.concat(
                    Stream.of(wanted),
                    Names.search(all, wanted, one -> name.apply(one) + " " + shown.apply(one)).stream()
                            .map(name))
            .distinct()
            .toList();
}
```

- **Dòng 68.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 69.** `if (wanted.isEmpty()) {`: Danh sách rỗng làm câu SQL `in ()` sai cú pháp. Đưa một chuỗi rỗng vào cho hợp lệ, còn điều kiện thì đã tắt ở vế trước.
- **Dòng 72.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 73.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 74.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.
- **Dòng 76.** `distinct` của `Stream`: bỏ phần tử trùng.

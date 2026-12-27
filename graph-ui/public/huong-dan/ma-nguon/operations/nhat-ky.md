# Nhật ký

Thuộc module [`operations`](../operations.md).

Trang này có 7 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AuditController.java`](#auditcontrollerjava) | Controller | Xem nhật ký. |
| [`AuditInterceptor.java`](#auditinterceptorjava) | Bean | Ghi nhật ký cho mọi địa chỉ API có nhãn `Audit`, kể cả khi việc đó bị từ chối. |
| [`AuditLog.java`](#auditlogjava) | Service | Nhật ký: ai đã làm gì, lúc nào, có được không. |
| [`AuditEntry.java`](#auditentryjava) | Dòng của bảng SQL | Một dòng nhật ký: ai, lúc nào, làm gì, được hay không. |
| [`AuditFilter.java`](#auditfilterjava) | Record | Điều kiện mà người xem nhật ký chọn. |
| [`AuditCriteria.java`](#auditcriteriajava) | Record | `AuditFilter` đã đổi thành những giá trị mà câu SQL dùng được. |
| [`AuditRepository.java`](#auditrepositoryjava) | Repository | Nhật ký ai đã làm gì. |

## `AuditController.java`

*Controller, 59 dòng, `operations/audit/web/AuditController.java`.*

Xem nhật ký.

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `Collator` (so sánh chữ đúng thứ tự tiếng Việt).
- Ngày giờ: `LocalDate` (ngày, không có giờ).
- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng).
- Spring MVC: `ISO` (các mẫu ngày chuẩn), `RequestMappingHandlerMapping` (danh sách mọi địa chỉ API).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`AuditLog`](#auditlogjava), [`AuditFilter`](#auditfilterjava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 22
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations/audit")
class AuditController {
    private final AuditLog log;
    private final RequestMappingHandlerMapping addresses;

    AuditController(AuditLog log, @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping addresses) {
        this.log = log;
        this.addresses = addresses;
    }
```

- **Dòng 22.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 23.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/operations/audit"`.
- **Dòng 25.** `log`: [`AuditLog`](#auditlogjava). Nhật ký: ai đã làm gì, lúc nào, có được không. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 26.** `addresses`: danh sách mọi địa chỉ API.
- **Dòng 28.** Sổ của Spring ghi mọi địa chỉ và hàm ứng với nó. Trong ứng dụng có hơn một cuốn sổ kiểu này nên phải nói rõ tên. Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả. [`@Qualifier`](../annotation.md#qualifier) trên `addresses`: Có nhiều bean cùng kiểu, lấy đúng cái tên `requestMappingHandlerMapping`.
- **Dòng 29.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AuditController.actions`

Tên mọi việc có thể có trong nhật ký, để chọn khi lọc.

*Địa chỉ: `GET /api/v1.3/operations/audit/actions`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 34
@Allow.SuperAdmin
@GetMapping("/actions")
Object actions() {
    return addresses.getHandlerMethods().values().stream()
            .map(method -> method.getMethodAnnotation(Audit.class))
            .filter(audit -> audit != null && !audit.value().isEmpty())
            .map(Audit::value)
            .distinct()
            .sorted(Collator.getInstance(Locale.of("vi")))
            .toList();
}
```

- **Dòng 34.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 35.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/actions`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 37.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 38.** `method.getMethodAnnotation(Audit.class)`: Danh sách để lọc được gom từ chính các nhãn trong code, không phải viết tay ở nơi thứ hai. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 39.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 40.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 41.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 42.** `sorted(Collator.getInstance(Locale.of("vi")))`: Xếp theo thứ tự chữ cái tiếng Việt: `Đ` đứng sau `D`, không phải sau `Z`. `sorted` của `Stream`: sắp thứ tự.
- **Dòng 43.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `AuditController.page`

*Địa chỉ: `GET /api/v1.3/operations/audit`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 46
@Allow.SuperAdmin
@GetMapping
Object page(
        @RequestParam(defaultValue = "") String username,
        @RequestParam(defaultValue = "") String action,
        @RequestParam(defaultValue = "") String space,
        @RequestParam(defaultValue = "") String graph,
        @RequestParam(defaultValue = "false") boolean failed,
        @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
        Paging paging) {
    return log.page(new AuditFilter(username, action, space, graph, failed, from, to), paging);
}
```

- **Dòng 46.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 49.** [`@RequestParam`](../annotation.md#requestparam) trên `username`, `action`, `space`, `graph`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 53.** [`@RequestParam`](../annotation.md#requestparam) trên `failed`: Lấy từ phần sau dấu `?`, không gửi thì là `false`.
- **Dòng 54.** `@DateTimeFormat(iso = ISO.DATE) LocalDate from`: Nhận chữ `2026-01-31` trên địa chỉ web và đổi thành ngày. [`@RequestParam`](../annotation.md#requestparam) trên `from`, `to`: Lấy từ phần sau dấu `?`, không bắt buộc. [`@DateTimeFormat`](../annotation.md#datetimeformat) trên `from`, `to`: Đọc ngày theo dạng `2026-12-25`.
- **Dòng 57.** [`AuditLog.page`](#auditlogpage): Mới nhất đứng trước.

## `AuditInterceptor.java`

*Bean, 90 dòng, `operations/audit/web/AuditInterceptor.java`.*

Ghi nhật ký cho mọi địa chỉ API có nhãn `Audit`, kể cả khi việc đó bị từ chối.

*Interceptor* giống filter nhưng nằm trong Spring MVC, nên biết yêu cầu sắp vào hàm nào và hàm đó có nhãn gì. Nhờ vậy người viết controller chỉ dán `@Audit("Xóa đồ thị")` là xong.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị), `TreeMap` (bảng tra luôn sắp theo khóa).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).
- Spring MVC: `HandlerMethod` (hàm controller sắp được gọi), `HandlerInterceptor` (xen vào trước và sau controller), `HandlerMapping` (tìm hàm ứng với địa chỉ).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`AuditLog`](#auditlogjava), [`AuditEntry`](#auditentryjava), [`Audit`](../web/http.md#auditjava), [`AuditTarget`](../web/http.md#audittargetjava).

### Khai báo

```java 22
@Component
public class AuditInterceptor implements HandlerInterceptor {
    private static final String START = "audit.start";

    private final AuditLog log;

    AuditInterceptor(AuditLog log) {
        this.log = log;
    }
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `implements`: `HandlerInterceptor` (xen vào trước và sau controller).
- **Dòng 24.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 26.** `log`: [`AuditLog`](#auditlogjava). Nhật ký: ai đã làm gì, lúc nào, có được không.

### `AuditInterceptor.preHandle`

*Ai gọi: thư viện, qua `HandlerInterceptor.preHandle`.*

```java 32
@Override
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    // Câu trả lời gửi dần thì hàm này được gọi hai lần, lần sau là lúc đã xong.
    if (request.getAttribute(START) == null) {
        request.setAttribute(START, System.nanoTime());
    }
    return true;
}
```

- **Dòng 32.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 35.** `getAttribute` của `ServletRequest`: lấy giá trị đã gắn vào yêu cầu.
- **Dòng 36.** `setAttribute` của `ServletRequest`: gắn một giá trị vào yêu cầu, để phần xử lý sau lấy ra. `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 38.** `return true;`: `true` là cho đi tiếp.

### `AuditInterceptor.describeAction`

*Ai gọi: [`AuditInterceptor.afterCompletion`](#auditinterceptoraftercompletion).*

```java 41
private static String describeAction(Audit.Done done, Audit audit) {
    if (done != null) {
        return done.what();
    }
    return audit == null ? "" : audit.value();
}
```

- **Dòng 45.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `AuditInterceptor.describeTarget`

- `names`: những phần còn lại của đường dẫn, dùng khi controller không nói rõ việc này tác động vào đâu

*Ai gọi: [`AuditInterceptor.afterCompletion`](#auditinterceptoraftercompletion).*

```java 49
private static String describeTarget(Object target, Map<String, String> names) {
    if (target != null) {
        return target.toString();
    }
    return names.isEmpty() ? null : String.join(", ", names.values());
}
```

- **Dòng 53.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `AuditInterceptor.afterCompletion`

Chạy sau khi đã trả lời, kể cả khi có lỗi. Vì vậy việc **bị từ chối** cũng được ghi.

*Ai gọi: thư viện, qua `HandlerInterceptor.afterCompletion`.*

```java 56
@Override
public void afterCompletion(
        HttpServletRequest request, HttpServletResponse response, Object handler, Exception error) {
    Audit audit = handler instanceof HandlerMethod method ? method.getMethodAnnotation(Audit.class) : null;
    Audit.Done done = (Audit.Done) request.getAttribute(Audit.DONE);
    String what = describeAction(done, audit);
    if (what.isEmpty()) {
        return;
    }
    Map<String, String> names = new TreeMap<>();
    if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> known) {
        known.forEach((name, value) -> names.put(name.toString(), value.toString()));
    }
    String space = done != null ? done.space() : names.remove("space");
    String graph = done != null ? done.graph() : names.remove("graph");
    Object who = request.getAttribute(Audit.WHO);
    String about = describeTarget(request.getAttribute(AuditTarget.NAME), names);
    AuditEntry entry = new AuditEntry(
            null,
            LocalDateTime.now(),
            cut(who == null ? CurrentUser.name() : who.toString(), 64),
            request.getRemoteAddr(),
            what,
            cut(space, 48),
            cut(graph, 48),
            cut(about, 200),
            done != null ? done.status() : response.getStatus(),
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - (long) request.getAttribute(START)));
    if (audit != null && audit.often()) {
        log.addSoon(entry);
    } else {
        log.add(entry);
    }
}
```

- **Dòng 59.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 60.** Có nơi tự nói lấy "tôi vừa làm gì", như [`GraphTools.answer`](../ai/mcp.md#graphtoolsanswer).
- **Dòng 62.** `if (what.isEmpty()) {`: Hàm không có nhãn, hoặc nhãn để trống có chủ ý, thì không ghi.
- **Dòng 66.** `HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE`: Các phần trong ngoặc nhọn của địa chỉ. `/graphspaces/{space}/graphs/{graph}` cho ra `space` và `graph`.
- **Dòng 67.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 75.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 84.** `if (audit != null && audit.often()) {`: Việc xảy ra liên tục thì ghi gộp, việc thường thì ghi ngay.
- **Dòng 85.** [`AuditLog.addSoon`](#auditlogaddsoon): Cho những việc xảy ra liên tục, xem `Audit.often()`.
- **Dòng 87.** [`AuditLog.add`](#auditlogadd): Việc đã làm xong rồi, nên không ghi được nhật ký thì cũng không báo hỏng cho người dùng.

## `AuditLog.java`

*Service, 122 dòng, `operations/audit/application/AuditLog.java`.*

Nhật ký: ai đã làm gì, lúc nào, có được không.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`ExternalSignIn`](../auth/hop-dong.md#externalsigninjava), [`DisplayNames`](dung-chung.md#displaynamesjava), [`AuditEntry`](#auditentryjava), [`AuditFilter`](#auditfilterjava), [`AuditCriteria`](#auditcriteriajava), [`AuditRepository`](#auditrepositoryjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`WriteBehind`](../shared/chung.md#writebehindjava).

### Khai báo

```java 23
@Service
public class AuditLog {
    private static final Logger LOG = LoggerFactory.getLogger(AuditLog.class);
    private static final int LARGEST_PAGE = 100;

    private final AuditRepository entries;
    private final DisplayNames displayNames;
    private final Duration keep;
    private final WriteBehind<AuditEntry> frequent;
```

- **Dòng 23.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 25.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 28.** `entries`: [`AuditRepository`](#auditrepositoryjava). Nhật ký ai đã làm gì.
- **Dòng 29.** `displayNames`: [`DisplayNames`](dung-chung.md#displaynamesjava). Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó.
- **Dòng 30.** `keep`: một khoảng thời gian.
- **Dòng 31.** `frequent`: [`WriteBehind`](../shared/chung.md#writebehindjava). Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải chờ ổ đĩa cho từng dòng.

### `AuditLog (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 33
AuditLog(AuditRepository entries, DisplayNames displayNames, @Value("${graph.audit.keep:90d}") Duration keep) {
    this.entries = entries;
    this.displayNames = displayNames;
    this.keep = keep;
    this.frequent = new WriteBehind<>("nhật ký", entries::saveAll);
}
```

- **Dòng 33.** [`@Value`](../annotation.md#value) trên `keep`: Lấy cài đặt `graph.audit.keep`, không đặt thì lấy `90d`.
- **Dòng 37.** `new WriteBehind<>("nhật ký", entries::saveAll)`: Gom nhiều dòng rồi ghi một lượt, xem [`WriteBehind`](../shared/chung.md#writebehindjava). `saveAll` của `ListCrudRepository`: lưu nhiều dòng.

### `AuditLog.stop`

*Ai gọi: Spring, lúc ứng dụng tắt.*

```java 40
@PreDestroy
void stop() {
    frequent.close();
}
```

- **Dòng 40.** [`@PreDestroy`](../annotation.md#predestroy) Chạy khi ứng dụng đang tắt, để làm nốt việc dở.
- **Dòng 42.** `frequent.close();`: Ghi nốt những dòng còn đang gom trước khi tắt.

### `AuditLog.addSoon`

Cho những việc xảy ra liên tục, xem `Audit.often()`.

*Ai gọi: [`AuditInterceptor.afterCompletion`](#auditinterceptoraftercompletion).*

```java 46
public void addSoon(AuditEntry entry) {
    frequent.add(entry);
}
```

### `AuditLog.add`

Việc đã làm xong rồi, nên không ghi được nhật ký thì cũng không báo hỏng cho người dùng.

*Ai gọi: [`AuditLog.onExternalSignIn`](#auditlogonexternalsignin), [`AuditInterceptor.afterCompletion`](#auditinterceptoraftercompletion).*

```java 51
public void add(AuditEntry entry) {
    try {
        entries.save(entry);
    } catch (RuntimeException e) {
        LOG.error("Không ghi được nhật ký cho '{}'", entry.action(), e);
    }
}
```

- **Dòng 53.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 54.** `} catch (RuntimeException e) {`: Việc của người dùng đã thành công. Báo lỗi lúc này thì họ tưởng chưa làm được và bấm lần nữa. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 55.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.

### `AuditLog.Row`

- `place`: nơi việc đó xảy ra, viết bằng tên hiển thị

```java 60
record Row(
        long id,
        LocalDateTime createdAt,
        String username,
        String address,
        String action,
        String space,
        String graph,
        String place,
        String target,
        int status,
        long duration) {}
```

- **Dòng 60.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AuditLog.page`

Mới nhất đứng trước.

*Ai gọi: [`AuditController.page`](#auditcontrollerpage).*

```java 74
public Page<Row> page(AuditFilter filter, Paging paging) {
    frequent.flush();
    AuditCriteria wanted =
            AuditCriteria.of(filter, displayNames.spaces(filter.space()), displayNames.graphs(filter.graph()));
    long size = paging.all() ? LARGEST_PAGE : Math.min(paging.size(), LARGEST_PAGE);
    DisplayNames.Known known = displayNames.known();
    return Page.of(entries.page(wanted, size, paging.offset()), entries.count(wanted), paging)
            .map(entry -> row(entry, known));
}
```

- **Dòng 75.** `frequent.flush();`: Ghi hết phần đang gom rồi mới đọc, để dòng vừa xảy ra cũng hiện.
- **Dòng 77.** [`DisplayNames.spaces`](dung-chung.md#displaynamesspaces): Tên kỹ thuật của những không gian khớp với chữ này. [`DisplayNames.graphs`](dung-chung.md#displaynamesgraphs): Tên kỹ thuật của những đồ thị khớp với chữ này.
- **Dòng 78.** `min` của `Math`: lấy số nhỏ hơn.

### `AuditLog.row`

*Ai gọi: [`AuditLog.page`](#auditlogpage).*

```java 84
private static Row row(AuditEntry entry, DisplayNames.Known known) {
    return new Row(
            entry.id(),
            entry.createdAt(),
            entry.username(),
            entry.address(),
            entry.action(),
            entry.space(),
            entry.graph(),
            known.of(entry.space(), entry.graph()),
            entry.target(),
            entry.status(),
            entry.duration());
}
```

- **Dòng 93.** [`DisplayNames.Known.of`](dung-chung.md#displaynamesknownof): Ví dụ "Mặc định / Tập đoàn mẫu".

### `AuditLog.onExternalSignIn`

Đăng nhập qua công ty đi bằng filter của Spring Security, không vào controller nào, nên [`AuditInterceptor`](#auditinterceptorjava) không thấy.

*Ai gọi: Spring, khi có sự kiện.*

```java 99
@EventListener
void onExternalSignIn(ExternalSignIn event) {
    add(new AuditEntry(
            null,
            LocalDateTime.now(),
            cut(event.username(), 64),
            event.address(),
            event.what(),
            null,
            null,
            null,
            event.status(),
            0));
}
```

- **Dòng 99.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `ExternalSignIn`, ngay trong giao dịch của bên phát.
- **Dòng 101.** [`AuditLog.add`](#auditlogadd): Việc đã làm xong rồi, nên không ghi được nhật ký thì cũng không báo hỏng cho người dùng.

### `AuditLog.deleteOld`

*Ai gọi: bộ hẹn giờ của Spring. Kiểm thử gọi thẳng: `OperationsApiTest`.*

```java 114
@Scheduled(fixedDelayString = "1h")
public void deleteOld() {
    entries.deleteBefore(LocalDateTime.now().minus(keep));
}
```

- **Dòng 114.** `@Scheduled(fixedDelayString = "1h")`: Mỗi giờ dọn một lần những dòng quá hạn. [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 1 giờ.

### `AuditLog.cut`

*Ai gọi: [`AuditLog.onExternalSignIn`](#auditlogonexternalsignin), [`AuditInterceptor.afterCompletion`](#auditinterceptoraftercompletion).*

```java 119
public static String cut(String text, int length) {
    return text == null || text.length() <= length ? text : text.substring(0, length);
}
```

## `AuditEntry.java`

*Dòng của bảng SQL, 25 dòng, `operations/audit/domain/AuditEntry.java`.*

Một dòng nhật ký: ai, lúc nào, làm gì, được hay không. Không có nội dung dữ liệu.

Cố ý **không** ghi nội dung dữ liệu: nhật ký được giữ lâu và nhiều người đọc.

- `target`: tên thứ bị đụng tới nếu có, ví dụ tên tài khoản hay tên loại đỉnh
- `status`: mã trả lời, từ 400 trở lên là không được
- `duration`: mili giây

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 14
@Table("audit_log")
public record AuditEntry(
        @Id Long id,
        LocalDateTime createdAt,
        String username,
        String address,
        String action,
        String space,
        String graph,
        String target,
        int status,
        long duration) {}
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `audit_log`.
- **Dòng 16.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `AuditFilter.java`

*Record, 13 dòng, `operations/audit/domain/AuditFilter.java`.*

Điều kiện mà người xem nhật ký chọn. Để trống điều kiện nào thì bỏ qua điều kiện đó. Người, không gian và đồ thị thì chỉ cần gõ một phần tên.

- `failed`: true là chỉ những việc không được
- `to`: ngày cuối, tính cả ngày đó

**Mượn từ thư viện**

- Ngày giờ: `LocalDate` (ngày, không có giờ).

### Khai báo

```java 12
public record AuditFilter(
        String username, String action, String space, String graph, boolean failed, LocalDate from, LocalDate to) {}
```

## `AuditCriteria.java`

*Record, 43 dòng, `operations/audit/persistence/AuditCriteria.java`.*

`AuditFilter` đã đổi thành những giá trị mà câu SQL dùng được.

- `spaces`: tên kỹ thuật của những không gian khớp với chữ trong `space`
- `graphs`: tên kỹ thuật của những đồ thị khớp với chữ trong `graph`
- `status`: mã HTTP nhỏ nhất cần lấy: 0 là mọi việc, 400 là chỉ những việc không được
- `stop`: chỉ lấy những việc xảy ra trước lúc này

**Mượn từ thư viện**

- Ngày giờ: `LocalDate` (ngày, không có giờ), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`AuditFilter`](#auditfilterjava).

### Khai báo

```java 16
public record AuditCriteria(
        String username,
        String action,
        String space,
        List<String> spaces,
        String graph,
        List<String> graphs,
        int status,
        LocalDateTime start,
        LocalDateTime stop) {
    private static final LocalDate LONG_AGO = LocalDate.of(2000, 1, 1);
    private static final LocalDate FAR_AWAY = LocalDate.of(9999, 1, 1);
```

- **Dòng 26.** `LONG_AGO`: ngày, không có giờ.
- **Dòng 27.** `LocalDate.of(9999, 1, 1)`: Không chọn ngày thì dùng một ngày rất xa, để câu SQL chỉ có một dạng.

### `AuditCriteria.of`

*Ai gọi: [`AuditLog.page`](#auditlogpage).*

```java 29
public static AuditCriteria of(AuditFilter filter, List<String> spaces, List<String> graphs) {
    LocalDate first = filter.from() == null ? LONG_AGO : filter.from();
    LocalDate dayAfterLast = filter.to() == null ? FAR_AWAY : filter.to().plusDays(1);
    return new AuditCriteria(
            filter.username().strip(),
            filter.action(),
            filter.space().strip(),
            spaces,
            filter.graph().strip(),
            graphs,
            filter.failed() ? 400 : 0,
            first.atStartOfDay(),
            dayAfterLast.atStartOfDay());
}
```

- **Dòng 31.** "Tới ngày 31" nghĩa là hết ngày 31, tức trước 0 giờ ngày hôm sau.
- **Dòng 33.** `strip` của `String`: bỏ dấu cách ở hai đầu.

## `AuditRepository.java`

*Repository, 33 dòng, `operations/audit/persistence/AuditRepository.java`.*

Nhật ký ai đã làm gì. Chỉ thêm và đọc, cùng một câu xóa những dòng đã quá hạn giữ.

Đọc ghi bảng `audit_log`. Mọi ô lọc trên màn hình Nhật ký dùng chung một mệnh đề `where`; để trống ô nào thì bỏ qua điều kiện đó.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`AuditEntry`](#auditentryjava).

### Khai báo

```java 11
public interface AuditRepository extends ListCrudRepository<AuditEntry, Long> {
    /** Điều kiện nào là chữ rỗng thì bỏ qua điều kiện đó. */
    String MATCHING = """
             from audit_log
            where (:#{#wanted.username()} = '' or position(lower(:#{#wanted.username()}) in lower(username)) > 0)
              and (:#{#wanted.action()} = '' or action = :#{#wanted.action()})
              and (:#{#wanted.space()} = '' or space in (:#{#wanted.spaces()}))
              and (:#{#wanted.graph()} = '' or graph in (:#{#wanted.graphs()}))
              and status >= :#{#wanted.status()}
              and created_at >= :#{#wanted.start()}
              and created_at < :#{#wanted.stop()}
            """;

    @Query("select *" + MATCHING + "order by id desc limit :size offset :offset")
    List<AuditEntry> page(AuditCriteria wanted, long size, long offset);

    @Query("select count(*)" + MATCHING)
    long count(AuditCriteria wanted);

    @Modifying
    @Query("delete from audit_log where created_at < :before")
    int deleteBefore(LocalDateTime before);
}
```

- **Dòng 11.** `extends`: `ListCrudRepository<AuditEntry, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `String MATCHING = """`: Hằng số để hai câu lấy trang và đếm tổng luôn cùng điều kiện. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 15.** Để trống thì vế đầu đúng nên bỏ qua. `position(… in …)` tìm một chuỗi nằm trong chuỗi khác, không bị rắc rối với dấu `%` như `LIKE`.
- **Dòng 24.** `order by id desc`: Số hiệu tăng dần theo thời gian, nên xếp theo số hiệu cũng là xếp theo giờ, mà dùng được khóa chính. [`@Query`](../annotation.md#query) `:size`, `:offset` lấy từ tham số cùng tên.
- **Dòng 25.** `page`. Ai gọi: [`AuditLog.page`](#auditlogpage).
- **Dòng 27.** [`@Query`](../annotation.md#query) Câu SQL cố định, không có tham số.
- **Dòng 28.** `count`. Ai gọi: [`AuditLog.page`](#auditlogpage).
- **Dòng 30.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 31.** [`@Query`](../annotation.md#query) `:before` lấy từ tham số cùng tên.
- **Dòng 32.** `deleteBefore`. Ai gọi: [`AuditLog.deleteOld`](#auditlogdeleteold).

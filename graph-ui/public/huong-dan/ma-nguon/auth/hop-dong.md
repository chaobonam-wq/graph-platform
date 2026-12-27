# Hợp đồng, kiểu dữ liệu và sự kiện

Thuộc module [`auth`](../auth.md).

Trang này có 13 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`auth/package-info.java`](#authpackage-infojava) | Khai báo package | Ai được vào và được làm gì: tài khoản, thành viên, vai trò, đăng nhập, mã truy cập. |
| [`auth/api/package-info.java`](#authapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`Allow.java`](#allowjava) | Lớp | Ai gọi được một địa chỉ API. |
| [`CurrentUser.java`](#currentuserjava) | Lớp | Việc đang làm là của ai. |
| [`PermissionService.java`](#permissionservicejava) | Interface | Người hiện tại được làm gì. |
| [`SpaceRoleService.java`](#spaceroleservicejava) | Interface | Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. |
| [`auth/model/package-info.java`](#authmodelpackage-infojava) | Khai báo package | Kiểu dữ liệu mà miền khác cũng được dùng. |
| [`Access.java`](#accessjava) | Lớp | Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có. |
| [`Grant.java`](#grantjava) | Dòng của bảng SQL | Quyền trên một đồ thị. |
| [`SpaceAccess.java`](#spaceaccessjava) | Lớp | Một người được làm gì trong một không gian. |
| [`auth/event/package-info.java`](#autheventpackage-infojava) | Khai báo package | Những sự kiện miền này báo ra. |
| [`AccountDeleted.java`](#accountdeletedjava) | Sự kiện (record) | Một tài khoản vừa bị xóa, trong cùng giao dịch. |
| [`ExternalSignIn.java`](#externalsigninjava) | Sự kiện (record) | Vừa có người đi qua máy chủ danh tính bên ngoài. |

## `auth/package-info.java`

Ai được vào và được làm gì: tài khoản, thành viên, vai trò, đăng nhập, mã truy cập.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `event`: những chuyện miền này báo cho miền khác biết
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `domain`: luật và dữ liệu riêng của miền, chỉ là Java
- `persistence`: đọc, ghi bảng SQL
- `integration`: đăng nhập bằng tài khoản công ty và nhận JWT, theo chuẩn OpenID Connect
- `security`: gắn việc đăng nhập và kiểm quyền vào Spring Security

Đọc mã thì bắt đầu từ đây. Một lần đăng nhập:
- `web.LoginController` nhận tên và mật khẩu
- `application.LoginService` nhờ `application.PasswordVerifier` so mật khẩu; `application.LoginGuard` đếm số lần sai và khóa tạm khi sai nhiều
- `application.SessionService` mở phiên; từ đó mỗi yêu cầu đi qua `security.AccessFilter`
- nhãn `Allow` trên hàm controller hỏi `application.PermissionEvaluator` người này có được làm không

Bài thử đi hết đường đó: `auth/web/AccountApiTest`, `auth/PermissionTest`.

```java 31
@ApplicationModule(
        allowedDependencies = {
            "cluster::api",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.auth;
```

- **Dòng 31.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `cluster::api`, `cluster::event`, `web::api`, `shared::paging`, `shared::runtime`, `shared::text`, `shared::error`.

## `auth/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.auth.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `Allow.java`

*Lớp, 84 dòng, `auth/api/Allow.java`.*

Ai gọi được một địa chỉ API. Mỗi hàm trong controller mang đúng một nhãn ở đây, có kiểm thử canh việc này. Các nhãn có `Space` và `Graph` cần tham số tên là `space` và `graph`.

Mười một nhãn trả lời câu "ai gọi được địa chỉ này?". Mỗi nhãn là một annotation tự viết, gói sẵn một câu `@PreAuthorize` bên trong.

| Nhãn | Ai qua được |
|---|---|
| `Anyone` | Cả người chưa đăng nhập |
| `User` | Có tài khoản |
| `SignedIn` | Đăng nhập bằng mật khẩu, không phải token |
| `SpaceMember`, `SpaceWriter`, `SpaceAdmin` | Có mặt, ghi được, quản trị một không gian |
| `GraphReader`, `GraphWriter`, `GraphRunner`, `GraphKeeper` | Xem, ghi, chạy câu, đổi cấu trúc một đồ thị |
| `SuperAdmin` | Quản trị hệ thống |

**Mượn từ thư viện**

- Tự viết annotation: `ElementType` (chỗ được gắn: hàm, lớp, trường), `RetentionPolicy` (các mức sống của annotation).

### Khai báo

```java 13
public final class Allow {
    private Allow() {}
```

### `Allow.Anyone`

Cả người chưa đăng nhập.

```java 17
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("permitAll()")
public @interface Anyone {}
```

- **Dòng 17.** `@Target(ElementType.METHOD)`: Nhãn này chỉ dán được lên hàm. [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 18.** `@Retention(RetentionPolicy.RUNTIME)`: Còn đọc được lúc chương trình chạy. Thiếu dòng này thì Spring không thấy nhãn và **không chặn ai**. [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 19.** `@PreAuthorize("permitAll()")`: Kiểm trước khi vào hàm. Chữ trong ngoặc là một biểu thức Spring tự hiểu. [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `permitAll()`.

### `Allow.User`

Mọi người có tài khoản, kể cả khi gọi bằng API token.

```java 23
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("isAuthenticated()")
public @interface User {}
```

- **Dòng 23.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 24.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 25.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `isAuthenticated()`.

### `Allow.SignedIn`

Phải đăng nhập bằng mật khẩu, API token không dùng được: đổi mật khẩu, tạo token.

```java 29
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.signedIn()")
public @interface SignedIn {}
```

- **Dòng 29.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 30.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 31.** `@PreAuthorize("@permissions.signedIn()")`: `@permissions` là bean tên `permissions`, tức [`PermissionEvaluator`](dich-vu.md#permissionevaluatorjava). [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.signedIn()`.

### `Allow.SuperAdmin`

Chỉ quản trị hệ thống.

```java 35
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.superAdmin()")
public @interface SuperAdmin {}
```

- **Dòng 35.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 36.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 37.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.superAdmin()`.

### `Allow.SpaceAdmin`

Quản trị của không gian đồ thị này, hoặc quản trị hệ thống.

```java 41
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.admin(#space)")
public @interface SpaceAdmin {}
```

- **Dòng 41.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 42.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 43.** `@PreAuthorize("@permissions.admin(#space)")`: `#space` là tham số tên `space` của hàm trong controller. Vì vậy tham số **bắt buộc** mang đúng tên này. [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.admin(#space)`.

### `Allow.SpaceMember`

Mọi thành viên của không gian đồ thị này, kể cả người chưa có vai trò nào.

```java 47
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.member(#space)")
public @interface SpaceMember {}
```

- **Dòng 47.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 48.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 49.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.member(#space)`.

### `Allow.GraphReader`

Được xem ít nhất một phần đồ thị. Ghi và xóa đỉnh, cạnh cũng dùng nhãn này, vì quyền ghi và xóa còn tùy từng loại nên được kiểm lúc ghi.

```java 56
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.reads(#space, #graph)")
public @interface GraphReader {}
```

- **Dòng 56.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 57.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 58.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.reads(#space, #graph)`.

### `Allow.SpaceWriter`

Ghi được vào ít nhất một đồ thị của không gian, nên dùng được các nguồn dữ liệu.

```java 62
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.writesIn(#space)")
public @interface SpaceWriter {}
```

- **Dòng 62.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 63.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 64.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.writesIn(#space)`.

### `Allow.GraphWriter`

Ghi được ít nhất một loại đỉnh hoặc cạnh.

```java 68
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.writes(#space, #graph)")
public @interface GraphWriter {}
```

- **Dòng 68.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 69.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 70.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.writes(#space, #graph)`.

### `Allow.GraphRunner`

Được chạy câu truy vấn và thuật toán.

```java 74
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.runs(#space, #graph)")
public @interface GraphRunner {}
```

- **Dòng 74.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 75.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 76.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.runs(#space, #graph)`.

### `Allow.GraphKeeper`

Ghi và xóa được mọi loại, nên đổi được cả schema.

```java 80
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@permissions.keeps(#space, #graph)")
public @interface GraphKeeper {}
```

- **Dòng 80.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 81.** [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.
- **Dòng 82.** [`@PreAuthorize`](../annotation.md#preauthorize) Điều kiện để được vào: `@permissions.keeps(#space, #graph)`.

## `CurrentUser.java`

*Lớp, 112 dòng, `auth/api/CurrentUser.java`.*

Việc đang làm là của ai. Danh tính gắn với luồng đang chạy, nên việc chuyển sang luồng khác phải mang nó theo. Quên thì báo lỗi, chứ không bao giờ thành có hết quyền.

Câu hỏi "ai đang làm việc này?" được hỏi ở khắp nơi. Spring Security cất câu trả lời theo **luồng** (`ThreadLocal`). Việc nhảy sang luồng khác thì câu trả lời không tự đi theo, đó là lý do có [`CurrentUser.carry`](#currentusercarry).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `Callable` (một việc có trả về kết quả).
- Spring Security: `AbstractAuthenticationToken` (khung để tự viết một kiểu "đã đăng nhập"), `DelegatingSecurityContextCallable` (mang thông tin người dùng sang luồng khác), `Authentication` (người đang gọi là ai), `SecurityContext` (chỗ giữ `Authentication` của yêu cầu này), `SecurityContextHolder` (lấy chỗ đó ra từ luồng hiện tại).

**Dùng của dự án:** [`LogTrace`](../shared/chung.md#logtracejava).

### Khai báo

```java 16
public final class CurrentUser {
    /** Tên ghi cho việc máy chủ tự làm. Không ai đặt được tên đăng nhập này. */
    public static final String SYSTEM = "system";
```

### `CurrentUser.Known`

Người được nhận ra bằng cách khác với đăng nhập: chủ của tác vụ, chủ của API token, hoặc chính máy chủ.

```java 21
static final class Known extends AbstractAuthenticationToken {
    private final String name;
    private final boolean system;
```

- **Dòng 21.** `extends AbstractAuthenticationToken`: thừa hưởng từ thư viện: khung để tự viết một kiểu "đã đăng nhập".
- **Dòng 22.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 23.** `private final boolean system;`: Chỉ lớp này tạo được đối tượng có cờ `system`, nên nơi khác không giả làm máy chủ được.

### `CurrentUser.Known (tạo)`

*Ai gọi: [`CurrentUser.known`](#currentuserknown), [`CurrentUser.asSystem`](#currentuserassystem), [`CurrentUser.as`](#currentuseras).*

```java 25
private Known(String name, boolean system) {
    super(List.of());
    this.name = name;
    this.system = system;
    setAuthenticated(true);
}
```

- **Dòng 26.** `super(List.of());`: Không có quyền kiểu Spring. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 27.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `CurrentUser.Known.getName`

*Ai gọi: [`CurrentUser.name`](#currentusername), [`CurrentUser.with`](#currentuserwith), [`PasswordVerifier.check`](dich-vu.md#passwordverifiercheck), [`PendingLogins.signedIn`](luat-va-bang.md#pendingloginssignedin), [`AccessFilter.doFilterInternal`](api-va-bao-ve.md#accessfilterdofilterinternal), [`AccessFilter.dropOldSession`](api-va-bao-ve.md#accessfilterdropoldsession) và 1 chỗ khác.*

```java 32
@Override
public String getName() {
    return name;
}
```

- **Dòng 32.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `CurrentUser.Known.getPrincipal`

*Ai gọi: [`CompanyLogin.succeeded`](luat-va-bang.md#companyloginsucceeded).*

```java 37
@Override
public Object getPrincipal() {
    return name;
}
```

### `CurrentUser.Known.getCredentials`

*Ai gọi: thư viện, qua `Authentication.getCredentials`.*

```java 42
@Override
public Object getCredentials() {
    return null;
}
```

### `CurrentUser.Work`

- `<E>`: lỗi phải khai báo mà việc này có thể ném ra, không có thì trình biên dịch tự hiểu

```java 49
@FunctionalInterface
public interface Work<T, E extends Exception> {
    T run() throws E;
}
```

- **Dòng 49.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 50.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 51.** `T run() throws E;`: Giống `Supplier` nhưng được phép ném lỗi. Kiểu lỗi `E` do nơi gọi quyết định. `run`. Ai gọi: [`CurrentUser.with`](#currentuserwith).

### `CurrentUser.name`

*Ai gọi: [`DocumentService.add`](../ai/tai-lieu.md#documentserviceadd), [`ExtractionService.create`](../ai/rut-trich.md#extractionservicecreate), [`ProposalService.creator`](../ai/rut-trich.md#proposalservicecreator), [`ProposalItem.accepted`](../ai/rut-trich.md#proposalitemaccepted), [`ProposalItem.rejected`](../ai/rut-trich.md#proposalitemrejected), [`AiOptions.set`](../ai/cai-dat.md#aioptionsset) và 31 chỗ khác.*

```java 56
public static String name() {
    return authentication().getName();
}
```

### `CurrentUser.isSystem`

Việc này do máy chủ tự làm, không phải của người nào.

*Ai gọi: [`PermissionEvaluator.superAdmin`](dich-vu.md#permissionevaluatorsuperadmin), [`PermissionEvaluator.in`](dich-vu.md#permissionevaluatorin).*

```java 61
public static boolean isSystem() {
    return authentication() instanceof Known known && known.system;
}
```

- **Dòng 62.** `authentication() instanceof Known known && known.system`: Vừa hỏi kiểu vừa đặt tên biến, không phải ép kiểu lần nữa. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `CurrentUser.signedIn`

Việc này đến từ người đã đăng nhập bằng mật khẩu, không phải từ API token.

*Ai gọi: [`PermissionEvaluator.signedIn`](dich-vu.md#permissionevaluatorsignedin).*

```java 66
public static boolean signedIn() {
    return !(authentication() instanceof Known);
}
```

- **Dòng 67.** `!(authentication() instanceof Known)`: Token và tác vụ nền đều là `Known`. Đăng nhập bằng mật khẩu là kiểu của Spring.

### `CurrentUser.known`

*Ai gọi: [`CurrentUser.as`](#currentuseras), [`AccessFilter.doFilterInternal`](api-va-bao-ve.md#accessfilterdofilterinternal).*

```java 70
public static Authentication known(String username) {
    return new Known(username, false);
}
```

### `CurrentUser.asSystem`

Làm việc của chính máy chủ, với đủ mọi quyền.

Dùng cho việc theo lịch: không có người nào bấm cả.

*Ai gọi: [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`BackupPlans.startPlanned`](../operations/sao-luu.md#backupplansstartplanned). Kiểm thử gọi thẳng: `AnswerTest`, `AskTest`, `Company`, `DocumentTest` và 12 lớp khác.*

```java 75
public static <T, E extends Exception> T asSystem(Work<T, E> work) throws E {
    return with(new Known(SYSTEM, true), work);
}
```

### `CurrentUser.as`

Làm thay một người, với đúng quyền người đó đang có.

Dùng khi chạy tác vụ của một người: người đó có thể đã đăng xuất từ lâu.

*Ai gọi: [`ExportController.export`](../ingest/ra-ngoai.md#exportcontrollerexport), [`ImportRunService.startPlanned`](../ingest/viec-nhap.md#importrunservicestartplanned), [`LiveImports.attempt`](../ingest/viec-nhap.md#liveimportsattempt), [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun). Kiểm thử gọi thẳng: `PermissionTest`, `StatisticsTest`, `OlapTest`, `IngestApiTest` và 2 lớp khác.*

```java 80
public static <T, E extends Exception> T as(String username, Work<T, E> work) throws E {
    return with(username.equals(SYSTEM) ? new Known(SYSTEM, true) : known(username), work);
}
```

- **Dòng 81.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `CurrentUser.carry`

Việc này chạy trên luồng khác nhưng vẫn là của người hiện tại.

*Ai gọi: [`AnswerService.search`](../ai/tra-loi.md#answerservicesearch), [`AnswerController.stream`](../ai/tra-loi.md#answercontrollerstream), [`AskController.stream`](../ai/viet-cau.md#askcontrollerstream), [`TextExtractor.read`](../ai/rut-trich.md#textextractorread), [`ExecutionEngine.await`](../execution/chay.md#executionengineawait). Kiểm thử gọi thẳng: `GraphServiceTest`, `ElementTest`, `OutboxTest`, `RandomOperationsTest` và 3 lớp khác.*

```java 85
public static <T> Callable<T> carry(Callable<T> work) {
    return LogTrace.carry(new DelegatingSecurityContextCallable<>(work, SecurityContextHolder.getContext()));
}
```

- **Dòng 86.** Chụp lại người hiện tại ngay lúc này. Khi việc chạy ở luồng khác, nó đặt lại đúng người đó rồi mới chạy. `getContext` của `SecurityContextHolder`: lấy thông tin người đang gọi từ luồng hiện tại.

### `CurrentUser.authentication`

*Ai gọi: [`CurrentUser.name`](#currentusername), [`CurrentUser.isSystem`](#currentuserissystem), [`CurrentUser.signedIn`](#currentusersignedin).*

```java 89
private static Authentication authentication() {
    Authentication user = SecurityContextHolder.getContext().getAuthentication();
    if (user == null) {
        throw new IllegalStateException("Không rõ việc này là của ai");
    }
    return user;
}
```

- **Dòng 92.** Quên mang danh tính theo thì hỏng ngay. Nếu im lặng coi là máy chủ thì thành lỗ hổng.

### `CurrentUser.with`

*Ai gọi: [`CurrentUser.asSystem`](#currentuserassystem), [`CurrentUser.as`](#currentuseras).*

```java 97
private static <T, E extends Exception> T with(Authentication who, Work<T, E> work) throws E {
    SecurityContext before = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(who);
    SecurityContextHolder.setContext(context);
    try (LogTrace.Scope _ = LogTrace.as(who.getName())) {
        return work.run();
    } finally {
        if (before.getAuthentication() == null) {
            SecurityContextHolder.clearContext();
        } else {
            SecurityContextHolder.setContext(before);
        }
    }
}
```

- **Dòng 99.** Luôn tạo ngăn mới, không sửa ngăn cũ, vì luồng khác có thể đang dùng chung ngăn cũ.
- **Dòng 102.** [`LogTrace.as`](../shared/chung.md#logtraceas): Việc trong khoảng này là của người khác với bên ngoài. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 104.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 105.** `if (before.getAuthentication() == null) {`: Xong việc thì trả lại như cũ. Luồng được dùng lại cho người khác, để sót danh tính là lộ quyền.
- **Dòng 106.** `clearContext` của `SecurityContextHolder`: xóa thông tin người gọi khỏi luồng.

### `CurrentUser.CurrentUser`

```java 54
private CurrentUser() {}
```

## `PermissionService.java`

*Interface, 23 dòng, `auth/api/PermissionService.java`.*

Người hiện tại được làm gì. Đổi quyền là có tác dụng ngay, kể cả với phiên đang mở và tác vụ đang chờ.

Hợp đồng cho module khác hỏi quyền. Chỉ có những câu hỏi các module khác thật sự dùng; phần còn lại nằm ở lớp cài [`PermissionEvaluator`](dich-vu.md#permissionevaluatorjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Access`](#accessjava), [`SpaceAccess`](#spaceaccessjava).

### Khai báo

```java 8
public interface PermissionService {
    boolean superAdmin();

    SpaceAccess in(String space);

    Access on(String space, String graph);

    /** Tên những không gian mình có mặt. Quản trị hệ thống thì thấy mọi không gian, không cần hỏi ở đây. */
    Set<String> spaces();

    boolean admin(String space);

    boolean runs(String space, String graph);

    boolean keeps(String space, String graph);
}
```

- **Dòng 9.** `superAdmin`. Người làm: [`PermissionEvaluator.superAdmin`](dich-vu.md#permissionevaluatorsuperadmin). Ai gọi: [`SpaceService.mine`](../catalog/dich-vu.md#spaceservicemine), [`SpaceService.update`](../catalog/dich-vu.md#spaceserviceupdate).
- **Dòng 11.** `in`. Người làm: [`PermissionEvaluator.in`](dich-vu.md#permissionevaluatorin). Ai gọi: [`GraphService.list`](../catalog/dich-vu.md#graphservicelist).
- **Dòng 13.** `on`. Người làm: [`PermissionEvaluator.on`](dich-vu.md#permissionevaluatoron). Ai gọi: [`DocumentService.readable`](../ai/tai-lieu.md#documentservicereadable), [`DocumentService.writable`](../ai/tai-lieu.md#documentservicewritable), [`ProposalReviewService.entries`](../ai/rut-trich.md#proposalreviewserviceentries), [`ProposalReviewService.accept`](../ai/rut-trich.md#proposalreviewserviceaccept), [`ProposalService.creator`](../ai/rut-trich.md#proposalservicecreator), [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite) và 9 chỗ khác.
- **Dòng 16.** `spaces`. Người làm: [`PermissionEvaluator.spaces`](dich-vu.md#permissionevaluatorspaces). Ai gọi: [`SpaceService.mine`](../catalog/dich-vu.md#spaceservicemine).
- **Dòng 18.** `admin`. Người làm: [`PermissionEvaluator.admin`](dich-vu.md#permissionevaluatoradmin). Ai gọi: [`GraphController.copy`](../catalog/dich-vu.md#graphcontrollercopy), [`SpaceController.view`](../catalog/dich-vu.md#spacecontrollerview), [`DatasourceService.mayEdit`](../ingest/nguon-khai-bao.md#datasourceservicemayedit), [`DatasourceService.configure`](../ingest/nguon-khai-bao.md#datasourceserviceconfigure), [`BackupTasks.handler`](../operations/sao-luu.md#backuptaskshandler).
- **Dòng 20.** `runs`. Người làm: [`PermissionEvaluator.runs`](dich-vu.md#permissionevaluatorruns). Ai gọi: [`AskController.config`](../ai/viet-cau.md#askcontrollerconfig).
- **Dòng 22.** `keeps`. Người làm: [`PermissionEvaluator.keeps`](dich-vu.md#permissionevaluatorkeeps). Ai gọi: [`ImportService.mayEdit`](../ingest/viec-nhap.md#importservicemayedit).

## `SpaceRoleService.java`

*Interface, 22 dòng, `auth/api/SpaceRoleService.java`.*

Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa.

Module [`catalog`](../catalog.md) gọi vào đây khi tạo hoặc xóa không gian, đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 8
public interface SpaceRoleService {
```

### `SpaceRoleService.Place`

Một không gian mà một người có mặt.

```java 10
record Place(String space, boolean admin) {}
```

- **Dòng 10.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `SpaceRoleService.spaceCreated`

```java 13
void spaceCreated(String space);
```

### `SpaceRoleService.spaceDeleted`

```java 15
void spaceDeleted(String space);
```

### `SpaceRoleService.graphDeleted`

```java 18
void graphDeleted(String space, String graph);
```

### `SpaceRoleService.of`

```java 21
Map<Long, List<Place>> of(Collection<Long> accounts);
```

## `auth/model/package-info.java`

Kiểu dữ liệu mà miền khác cũng được dùng.

```java 2
@NamedInterface("model")
package vn.graphplatform.auth.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `Access.java`

*Lớp, 114 dòng, `auth/model/Access.java`.*

Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có.

Kết quả cuối của việc xét quyền, cho **một người trên một đồ thị**. Module [`graphdata`](../graphdata.md) cầm đối tượng này để lọc từng đỉnh, từng cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `EnumSet` (tập hợp giá trị enum, rất gọn), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

### Khai báo

```java 11
public final class Access {
```

- **Dòng 51.** `parts`: danh sách có thứ tự.

### `Access.Action`

Ba việc phân quyền được trên đỉnh và cạnh.

```java 13
public enum Action {
    READ,
    WRITE,
    DELETE
}
```

- **Dòng 13.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Access.Part`

Được làm những việc này trên những loại này. Null là mọi loại.

- `hidden`: những thuộc tính không được xem dù được xem đỉnh hoặc cạnh có nó

```java 24
public record Part(Set<Action> actions, Set<String> vertexLabels, Set<String> edgeLabels, Set<String> hidden) {
```

- **Dòng 24.** `Set<String> hidden`: Thuộc tính bị giấu, ví dụ `lương`.

### `Access.Part (tạo)`

Quyền đã tính xong thì không ai được sửa nữa.

*Ai gọi: [`Access`](#accessjava), [`Grant.part`](#grantpart).*

```java 26
public Part {
    actions = Collections.unmodifiableSet(EnumSet.copyOf(actions));
    vertexLabels = vertexLabels == null ? null : Set.copyOf(vertexLabels);
    edgeLabels = edgeLabels == null ? null : Set.copyOf(edgeLabels);
    hidden = Set.copyOf(hidden);
}
```

- **Dòng 27.** `EnumSet.copyOf(actions)`: `EnumSet` cất tập giá trị liệt kê trong vài bit, hỏi rất nhanh. Hàm này được hỏi cho từng đỉnh.
- **Dòng 28.** `vertexLabels == null ? null : Set.copyOf(vertexLabels)`: `null` có nghĩa riêng: **mọi loại, kể cả loại khai báo sau này**. Khác hẳn danh sách rỗng. `copyOf` của `Set`: chép ra một tập hợp không sửa được.

### `Access.Part.vertex`

*Ai gọi: [`Access.hiddenOfVertex`](#accesshiddenofvertex), [`Access.vertex`](#accessvertex).*

```java 33
boolean vertex(String label) {
    return vertexLabels == null || vertexLabels.contains(label);
}
```

### `Access.Part.edge`

*Ai gọi: [`Access.hiddenOfEdge`](#accesshiddenofedge), [`Access.edge`](#accessedge).*

```java 37
boolean edge(String label) {
    return edgeLabels == null || edgeLabels.contains(label);
}
```

### `Access.Part.whole`

Được làm việc này trên mọi loại đỉnh, hoặc mọi loại cạnh, mà không bị giấu gì.

*Ai gọi: [`Access.whole`](#accesswhole).*

```java 42
private boolean whole(Action action, Set<String> labels) {
    return actions.contains(action) && labels == null && hidden.isEmpty();
}
```

### `Access (tạo)`

*Ai gọi: [`Access`](#accessjava), [`SpaceAccess.on`](#spaceaccesson).*

```java 54
Access(List<Part> parts, boolean execute) {
    this.parts = List.copyOf(parts);
    this.execute = execute;
}
```

- **Dòng 55.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `Access.any`

Có được nhìn thấy đồ thị này không, dù chỉ một phần.

*Ai gọi: [`GraphTools.listGraphs`](../ai/mcp.md#graphtoolslistgraphs), [`GraphTools.describeGraph`](../ai/mcp.md#graphtoolsdescribegraph), [`GraphTools.searchDocuments`](../ai/mcp.md#graphtoolssearchdocuments), [`GraphTools.open`](../ai/mcp.md#graphtoolsopen), [`PermissionEvaluator.reads`](dich-vu.md#permissionevaluatorreads), [`GraphService.list`](../catalog/dich-vu.md#graphservicelist) và 1 chỗ khác.*

```java 60
public boolean any() {
    return !parts.isEmpty();
}
```

### `Access.execute`

Có được chạy câu truy vấn và thuật toán không. Khi chạy thì chỉ thấy và chỉ sửa được những gì mình có quyền.

*Ai gọi: [`GraphTools.queryGraph`](../ai/mcp.md#graphtoolsquerygraph), [`GraphTools.findVertices`](../ai/mcp.md#graphtoolsfindvertices), [`AiStatusController.status`](../ai/cai-dat.md#aistatuscontrollerstatus), [`PermissionEvaluator.runs`](dich-vu.md#permissionevaluatorruns), [`GraphController.access`](../catalog/dich-vu.md#graphcontrolleraccess).*

```java 65
public boolean execute() {
    return execute;
}
```

### `Access.some`

Có được làm việc này với ít nhất một loại không.

*Ai gọi: [`GraphTools.proposeChanges`](../ai/mcp.md#graphtoolsproposechanges), [`AiStatusController.status`](../ai/cai-dat.md#aistatuscontrollerstatus), [`PermissionEvaluator.writes`](dich-vu.md#permissionevaluatorwrites), [`GraphController.access`](../catalog/dich-vu.md#graphcontrolleraccess).*

```java 70
public boolean some(Action action) {
    return parts.stream().anyMatch(part -> part.actions.contains(action));
}
```

- **Dòng 71.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `Access.whole`

Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

Hai lượt hỏi riêng cho đỉnh và cạnh, vì hai dòng quyền khác nhau có thể cùng góp lại thành "mọi thứ".

*Ai gọi: [`DocumentService.readable`](../ai/tai-lieu.md#documentservicereadable), [`DocumentService.writable`](../ai/tai-lieu.md#documentservicewritable), [`ProposalService.creator`](../ai/rut-trich.md#proposalservicecreator), [`AiStatusController.status`](../ai/cai-dat.md#aistatuscontrollerstatus), [`Access.keeps`](#accesskeeps), [`GraphStatistics.whole`](../graphdata/dich-vu.md#graphstatisticswhole) và 4 chỗ khác.*

```java 77
public boolean whole(Action action) {
    return parts.stream().anyMatch(part -> part.whole(action, part.vertexLabels))
            && parts.stream().anyMatch(part -> part.whole(action, part.edgeLabels));
}
```

- **Dòng 78.** [`Access.Part.whole`](#accesspartwhole): Được làm việc này trên mọi loại đỉnh, hoặc mọi loại cạnh, mà không bị giấu gì.

### `Access.keeps`

Được đổi cả schema: người ghi và xóa được mọi thứ.

*Ai gọi: [`AiStatusController.status`](../ai/cai-dat.md#aistatuscontrollerstatus), [`PermissionEvaluator.keeps`](dich-vu.md#permissionevaluatorkeeps), [`GraphController.access`](../catalog/dich-vu.md#graphcontrolleraccess), [`TaskService.checkOwner`](../task/tac-vu.md#taskservicecheckowner).*

```java 83
public boolean keeps() {
    return whole(Action.WRITE) && whole(Action.DELETE);
}
```

- **Dòng 84.** [`Access.whole`](#accesswhole): Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

### `Access.hiddenOfVertex`

Những thuộc tính của loại đỉnh này mà người này không được xem. Chỉ cần một dòng quyền cho xem là được xem.

*Ai gọi: [`Schema.only`](../schema/kieu.md#schemaonly).*

```java 88
public Set<String> hiddenOfVertex(String label) {
    return hidden(parts.stream().filter(part -> part.vertex(label)));
}
```

- **Dòng 89.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `Access.hiddenOfEdge`

- `parent`: loại cha, null nếu không có

*Ai gọi: [`Schema.only`](../schema/kieu.md#schemaonly).*

```java 93
public Set<String> hiddenOfEdge(String label, String parent) {
    return hidden(parts.stream().filter(part -> part.edge(label) || parent != null && part.edge(parent)));
}
```

### `Access.hidden`

*Ai gọi: [`Access.hiddenOfVertex`](#accesshiddenofvertex), [`Access.hiddenOfEdge`](#accesshiddenofedge).*

```java 97
private static Set<String> hidden(Stream<Part> seen) {
    return seen.map(Part::hidden)
            .reduce((first, second) ->
                    first.stream().filter(second::contains).collect(Collectors.toSet()))
            .orElse(Set.of());
}
```

- **Dòng 98.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 99.** `.reduce((first, second) ->`: Lấy **phần chung**. Vai trò A giấu `lương`, vai trò B không giấu gì, thì người có cả hai được xem `lương`.
- **Dòng 100.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 101.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `Access.vertex`

*Ai gọi: [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`WritePermissions.allowed`](../graphdata/ghi.md#writepermissionsallowed), [`Schema.only`](../schema/kieu.md#schemaonly).*

```java 104
public boolean vertex(Action action, String label) {
    return parts.stream().anyMatch(part -> part.actions.contains(action) && part.vertex(label));
}
```

### `Access.edge`

- `parent`: loại cha, null nếu không có. Quyền trên loại cha là quyền trên mọi loại con

*Ai gọi: [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`WritePermissions.allowed`](../graphdata/ghi.md#writepermissionsallowed), [`Schema.only`](../schema/kieu.md#schemaonly).*

```java 109
public boolean edge(Action action, String label, String parent) {
    return parts.stream()
            .anyMatch(part ->
                    part.actions.contains(action) && (part.edge(label) || parent != null && part.edge(parent)));
}
```

- **Dòng 112.** `parent != null && part.edge(parent)`: Quyền trên loại cha `quan_hệ` bao gồm mọi loại con.

### `Access.ALL`

```java 47
public static final Access ALL =
        new Access(List.of(new Part(EnumSet.allOf(Action.class), null, null, Set.of())), true);
```

- **Dòng 48.** [`Access.Part`](#accesspart-tạo): Quyền đã tính xong thì không ai được sửa nữa.

### `Access.NONE`

```java 49
public static final Access NONE = new Access(List.of(), false);
```

### `Access.parts`

```java 51
private final List<Part> parts;
```

### `Access.execute`

```java 52
private final boolean execute;
```

## `Grant.java`

*Dòng của bảng SQL, 112 dòng, `auth/model/Grant.java`.*

Quyền trên một đồ thị. Có dòng này là được đọc.

- `graph`: tên đồ thị; `EVERY` là mọi đồ thị của không gian, `abc*` là mọi đồ thị có tên bắt đầu bằng abc
- `vertexLabels`: những loại đỉnh được đụng tới, dạng danh sách JSON; null là mọi loại
- `hiddenProperties`: những thuộc tính không được xem dù được xem đỉnh hoặc cạnh có nó, dạng danh sách JSON; null là không giấu gì

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `EnumSet` (tập hợp giá trị enum, rất gọn), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng), `TreeSet` (tập hợp luôn sắp thứ tự).
- JSON (Jackson): `TypeReference` (nói rõ kiểu có `<…>` khi đọc), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Access.Action`](#accessjava).

### Khai báo

```java 24
@Table("role_grant")
public record Grant(
        String graph,
        boolean canWrite,
        boolean canDelete,
        boolean canExecute,
        String vertexLabels,
        String edgeLabels,
        String hiddenProperties) {
    public static final String EVERY = "*";
    private static final int MOST_LABELS = 500;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Set<String>> NAMES = new TypeReference<>() {};
```

- **Dòng 24.** `@Table("role_grant")`: Bảng không tên `grant` vì đó là từ khóa của SQL. [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `role_grant`.
- **Dòng 34.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 35.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 36.** Java quên kiểu bên trong `Set<…>` lúc chạy. Lớp con rỗng này giữ lại thông tin đó cho Jackson.

### `Grant.Form`

Cách API nhận và trả một dòng quyền.

```java 39
public record Form(
        String graph,
        boolean write,
        boolean delete,
        boolean execute,
        List<String> vertexLabels,
        List<String> edgeLabels,
        List<String> hiddenProperties) {
```

### `Grant.Form.grant`

*Ai gọi: [`RoleService.save`](dich-vu.md#roleservicesave).*

```java 47
public Grant grant() {
    check(graph != null && !graph.isBlank(), "Chưa chọn đồ thị");
    boolean hides = hiddenProperties != null && !hiddenProperties.isEmpty();
    return new Grant(
            graph,
            write,
            delete,
            execute,
            json(vertexLabels),
            json(edgeLabels),
            hides ? json(hiddenProperties) : null);
}
```

- **Dòng 48.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 57.** `hides ? json(hiddenProperties) : null`: Danh sách rỗng và không gửi gì đều là "không giấu".

### `Grant.form`

*Ai gọi: [`RoleController.view`](api-va-bao-ve.md#rolecontrollerview). Kiểm thử gọi thẳng: `RoleMigrationTest`.*

```java 61
public Form form() {
    return new Form(
            graph, canWrite, canDelete, canExecute, list(vertexLabels), list(edgeLabels), list(hiddenProperties));
}
```

### `Grant.of`

- `vertexLabels`: null là mọi loại

*Ai gọi: [`SpaceRoles.spaceCreated`](dich-vu.md#spacerolesspacecreated). Kiểm thử gọi thẳng: `RoleMigrationTest`.*

```java 67
public static Grant of(
        String graph,
        boolean write,
        boolean delete,
        boolean execute,
        Set<String> vertexLabels,
        Set<String> edgeLabels) {
    return new Grant(graph, write, delete, execute, json(vertexLabels), json(edgeLabels), null);
}
```

### `Grant.covers`

Tên kết thúc bằng dấu sao là mọi đồ thị có tên bắt đầu như vậy.

*Ai gọi: [`SpaceAccess.on`](#spaceaccesson).*

```java 78
public boolean covers(String name) {
    return graph.endsWith(EVERY) ? name.startsWith(graph.substring(0, graph.length() - 1)) : graph.equals(name);
}
```

- **Dòng 79.** `*` là mọi đồ thị vì tên nào cũng bắt đầu bằng chuỗi rỗng. `ban_*` là các đồ thị bắt đầu bằng `ban_`.

### `Grant.part`

*Ai gọi: [`SpaceAccess.on`](#spaceaccesson).*

```java 82
public Access.Part part() {
    Set<Action> actions = EnumSet.of(Action.READ);
    if (canWrite) {
        actions.add(Action.WRITE);
    }
    if (canDelete) {
        actions.add(Action.DELETE);
    }
    return new Access.Part(
            actions,
            names(vertexLabels),
            names(edgeLabels),
            hiddenProperties == null ? Set.of() : names(hiddenProperties));
}
```

- **Dòng 83.** `EnumSet.of(Action.READ)`: Đã có dòng quyền thì chắc chắn được đọc.
- **Dòng 90.** [`Access.Part`](#accesspart-tạo): Quyền đã tính xong thì không ai được sửa nữa.

### `Grant.names`

*Ai gọi: [`Grant.part`](#grantpart), [`Grant.list`](#grantlist).*

```java 97
private static Set<String> names(String json) {
    return json == null ? null : JSON.readValue(json, NAMES);
}
```

- **Dòng 98.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `Grant.list`

*Ai gọi: [`Grant.form`](#grantform).*

```java 101
private static List<String> list(String json) {
    return json == null ? null : names(json).stream().sorted().toList();
}
```

- **Dòng 102.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `sorted` của `Stream`: sắp thứ tự.

### `Grant.json`

*Ai gọi: [`Grant.Form.grant`](#grantformgrant), [`Grant.of`](#grantof).*

```java 105
private static String json(Collection<String> names) {
    if (names == null) {
        return null;
    }
    check(names.size() <= MOST_LABELS, "Mỗi dòng quyền chọn tối đa %d loại hoặc thuộc tính", MOST_LABELS);
    return JSON.writeValueAsString(new TreeSet<>(names));
}
```

- **Dòng 110.** `new TreeSet<>(names)`: Xếp thứ tự trước khi viết. Hai dòng quyền giống nhau ra cùng một chuỗi, nên bỏ trùng được. `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

## `SpaceAccess.java`

*Lớp, 45 dòng, `auth/model/SpaceAccess.java`.*

Một người được làm gì trong một không gian. Lấy một lần rồi hỏi cho nhiều đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 6
public final class SpaceAccess {
    public static final SpaceAccess ADMIN = new SpaceAccess(true, true, List.of());
    public static final SpaceAccess NONE = new SpaceAccess(false, false, List.of());

    private final boolean admin;
    private final boolean member;
    private final List<Grant> grants;

    private SpaceAccess(boolean admin, boolean member, List<Grant> grants) {
        this.admin = admin;
        this.member = member;
        this.grants = grants;
    }
```

- **Dòng 12.** `grants`: danh sách có thứ tự.

### `SpaceAccess.of`

*Ai gọi: [`PermissionEvaluator.in`](dich-vu.md#permissionevaluatorin).*

```java 20
public static SpaceAccess of(List<Grant> grants) {
    return new SpaceAccess(false, true, grants);
}
```

### `SpaceAccess.admin`

Quản trị không gian này, hoặc quản trị hệ thống.

*Ai gọi: [`PermissionEvaluator.admin`](dich-vu.md#permissionevaluatoradmin).*

```java 25
public boolean admin() {
    return admin;
}
```

### `SpaceAccess.member`

*Ai gọi: [`PermissionEvaluator.member`](dich-vu.md#permissionevaluatormember).*

```java 29
public boolean member() {
    return member;
}
```

### `SpaceAccess.writes`

Có được ghi vào ít nhất một đồ thị của không gian không.

*Ai gọi: [`PermissionEvaluator.writesIn`](dich-vu.md#permissionevaluatorwritesin).*

```java 34
public boolean writes() {
    return admin || grants.stream().anyMatch(Grant::canWrite);
}
```

### `SpaceAccess.on`

*Ai gọi: [`PermissionEvaluator.on`](dich-vu.md#permissionevaluatoron), [`GraphService.list`](../catalog/dich-vu.md#graphservicelist).*

```java 38
public Access on(String graph) {
    if (admin) {
        return Access.ALL;
    }
    List<Grant> mine = grants.stream().filter(grant -> grant.covers(graph)).toList();
    return new Access(mine.stream().map(Grant::part).toList(), mine.stream().anyMatch(Grant::canExecute));
}
```

- **Dòng 39.** `if (admin) {`: Quản trị thì khỏi xét từng dòng.
- **Dòng 42.** [`Grant.covers`](#grantcovers): Tên kết thúc bằng dấu sao là mọi đồ thị có tên bắt đầu như vậy.
- **Dòng 43.** `mine.stream().anyMatch(Grant::canExecute)`: Một dòng cho chạy là được chạy. Khi chạy vẫn chỉ thấy phần mình được xem.

## `auth/event/package-info.java`

Những sự kiện miền này báo ra.

```java 2
@NamedInterface("event")
package vn.graphplatform.auth.event;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `event`. Module khác khai `tên-module::event` thì mới được dùng.

## `AccountDeleted.java`

*Sự kiện (record), 7 dòng, `auth/event/AccountDeleted.java`.*

Một tài khoản vừa bị xóa, trong cùng giao dịch. Ai giữ dữ liệu theo tên người dùng thì phải bỏ, vì tên này có thể được cấp lại.

Các module [`ai`](../ai.md), [`ingest`](../ingest.md), [`query`](../query.md) và [`task`](../task.md) nghe sự kiện này để xóa tên người đó khỏi dữ liệu của mình.

Phát ra ở: [`AccountService.delete`](dich-vu.md#accountservicedelete). Nghe ở: [`DocumentService.onAccountDeleted`](../ai/tai-lieu.md#documentserviceonaccountdeleted), [`ProposalService.onAccountDeleted`](../ai/rut-trich.md#proposalserviceonaccountdeleted), [`DatasourceService.onAccountDeleted`](../ingest/nguon-khai-bao.md#datasourceserviceonaccountdeleted), [`ImportService.onAccountDeleted`](../ingest/viec-nhap.md#importserviceonaccountdeleted), [`QueryService.onAccountDeleted`](../query/hop-dong.md#queryserviceonaccountdeleted), [`TaskService.onAccountDeleted`](../task/tac-vu.md#taskserviceonaccountdeleted).

### Khai báo

```java 7
public record AccountDeleted(String username) {}
```

## `ExternalSignIn.java`

*Sự kiện (record), 10 dòng, `auth/event/ExternalSignIn.java`.*

Vừa có người đi qua máy chủ danh tính bên ngoài. Báo riêng để ghi nhật ký, vì việc này không đi qua hàm nào của controller.

Module [`operations`](../operations.md) nghe để ghi nhật ký.

- `username`: rỗng nếu chưa kịp biết là ai
- `status`: mã trả lời, từ 400 trở lên là không vào được

Phát ra ở: [`CompanyLogin.done`](luat-va-bang.md#companylogindone). Nghe ở: [`AuditLog.onExternalSignIn`](../operations/nhat-ky.md#auditlogonexternalsignin).

### Khai báo

```java 10
public record ExternalSignIn(String username, String address, String what, int status) {}
```

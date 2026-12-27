# API và lớp bảo vệ

Thuộc module [`auth`](../auth.md).

Trang này có 12 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AccountController.java`](#accountcontrollerjava) | Controller | Quản trị hệ thống quản lý các tài khoản. |
| [`AccountViews.java`](#accountviewsjava) | Lớp | Một tài khoản dưới dạng trả về cho giao diện. |
| [`AddressController.java`](#addresscontrollerjava) | Controller | Quản trị hệ thống quản lý các địa chỉ mạng được phép vào. |
| [`LinkController.java`](#linkcontrollerjava) | Controller | Tài khoản của mình đã nối với tài khoản công ty nào chưa. |
| [`LoginController.java`](#logincontrollerjava) | Controller | Vào, ra, và phiên đăng nhập đang dùng. |
| [`MemberController.java`](#membercontrollerjava) | Controller | Quản trị không gian giao quyền cho người khác. |
| [`ProfileController.java`](#profilecontrollerjava) | Controller | Mỗi người xem và sửa hồ sơ của chính mình. |
| [`RoleController.java`](#rolecontrollerjava) | Controller | Quản trị không gian đặt ra các vai trò. |
| [`TokenController.java`](#tokencontrollerjava) | Controller | API token của chính người đang đăng nhập. |
| [`AccessFilter.java`](#accessfilterjava) | Lớp | Đứng trước mọi địa chỉ: chặn mạng lạ, nhận API token hoặc JWT gửi kèm yêu cầu, và bỏ phiên của tài khoản đã bị khóa, bị xóa hoặc đổi mật khẩu. |
| [`ExternalLogin.java`](#externalloginjava) | Interface | Cách đăng nhập nhờ một máy chủ danh tính bên ngoài. |
| [`SecurityConfig.java`](#securityconfigjava) | Cấu hình Spring | Hai lớp canh cửa. |

## `AccountController.java`

*Controller, 79 dòng, `auth/web/AccountController.java`.*

Quản trị hệ thống quản lý các tài khoản.

Chỉ quản trị hệ thống dùng được các địa chỉ ở đây. Người thường sửa hồ sơ của mình ở [`ProfileController`](#profilecontrollerjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`SpaceRoleService`](hop-dong.md#spaceroleservicejava), [`SpaceRoleService.Place`](hop-dong.md#spaceroleservicejava), [`AccountService`](dich-vu.md#accountservicejava), [`Account`](luat-va-bang.md#accountjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 27
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth")
class AccountController {
    private final AccountService accounts;
    private final SpaceRoleService spaces;

    AccountController(AccountService accounts, SpaceRoleService spaces) {
        this.accounts = accounts;
        this.spaces = spaces;
    }
```

- **Dòng 27.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 28.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/auth"`.
- **Dòng 30.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 31.** `spaces`: [`SpaceRoleService`](hop-dong.md#spaceroleservicejava). Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa.
- **Dòng 33.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 34.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AccountController.page`

*Địa chỉ: `GET /api/v1.3/auth/users`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 38
@Allow.SuperAdmin
@GetMapping("/users")
Object page(@RequestParam(required = false) String query, Paging paging) {
    Page<Account> page = Page.cut(accounts.list(query), paging);
    Map<Long, List<Place>> places =
            spaces.of(page.records().stream().map(Account::id).toList());
    return page.map(account -> AccountViews.managed(account, places.getOrDefault(account.id(), List.of())));
}
```

- **Dòng 38.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 39.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/users`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 40.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 41.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ.
- **Dòng 43.** `spaces.of(page.records().stream().map(Account::id).toList())`: Hỏi quyền cho cả trang trong **một** câu SQL. Hỏi từng người thì trang 20 người là 20 câu (lỗi quen thuộc tên là *N+1*). `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 44.** [`AccountViews.managed`](#accountviewsmanaged): Cho quản trị viên xem. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế. `of` của `List`: danh sách ghi sẵn, không sửa được. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AccountController.create`

*Địa chỉ: `POST /api/v1.3/auth/users`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 47
@Audit("Tạo tài khoản")
@Allow.SuperAdmin
@PostMapping("/users")
Object create(@RequestBody AccountService.Form form) {
    about(form.username());
    return view(accounts.create(List.of(form)).getFirst());
}
```

- **Dòng 47.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo tài khoản".
- **Dòng 48.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 49.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/users`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 50.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 52.** `accounts.create(List.of(form)).getFirst()`: Tạo một người là tạo danh sách có một người. Nhờ vậy chỉ có một đường kiểm tra. `getFirst` của `List`: phần tử đầu.

### `AccountController.createMany`

*Địa chỉ: `POST /api/v1.3/auth/users/batch`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit("Tạo nhiều tài khoản")
@Allow.SuperAdmin
@PostMapping("/users/batch")
Object createMany(@RequestBody List<AccountService.Form> forms) {
    return Map.of("created", accounts.create(forms).size());
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo nhiều tài khoản".
- **Dòng 56.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/users/batch`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 59.** `Map.of("created", accounts.create(forms).size())`: Dán cả danh sách nhân viên từ Excel vào. Một dòng sai thì không ai được tạo. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `AccountController.update`

*Địa chỉ: `PUT /api/v1.3/auth/users/{username}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 62
@Audit("Sửa tài khoản")
@Allow.SuperAdmin
@PutMapping("/users/{username}")
Object update(@PathVariable String username, @RequestBody AccountService.Form form) {
    return view(accounts.update(username, form));
}
```

- **Dòng 62.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa tài khoản".
- **Dòng 63.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 64.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/users/{username}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 65.** [`@PathVariable`](../annotation.md#pathvariable) trên `username`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

### `AccountController.delete`

*Địa chỉ: `DELETE /api/v1.3/auth/users/{username}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 69
@Audit("Xóa tài khoản")
@Allow.SuperAdmin
@DeleteMapping("/users/{username}")
void delete(@PathVariable String username) {
    accounts.delete(username);
}
```

- **Dòng 69.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa tài khoản".
- **Dòng 70.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 71.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/users/{username}`, tính tiếp từ địa chỉ gốc của controller.

### `AccountController.view`

*Ai gọi: [`AccountController.create`](#accountcontrollercreate), [`AccountController.update`](#accountcontrollerupdate).*

```java 76
private Object view(Account account) {
    return AccountViews.managed(account, spaces.of(List.of(account.id())).getOrDefault(account.id(), List.of()));
}
```

## `AccountViews.java`

*Lớp, 40 dòng, `auth/web/AccountViews.java`.*

Một tài khoản dưới dạng trả về cho giao diện. Không bao giờ kèm mật khẩu, kể cả bản đã băm.

Nơi duy nhất đổi tài khoản thành JSON. Cả `password` lẫn `stamp` đều không có mặt ở đây.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava).

### Khai báo

```java 8
final class AccountViews {
    private AccountViews() {}
```

### `AccountViews.managed`

Cho quản trị viên xem.

*Ai gọi: [`AccountController.page`](#accountcontrollerpage), [`AccountController.view`](#accountcontrollerview).*

```java 12
public static Map<String, Object> managed(Account account, Object spaces) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("username", account.username());
    view.put("nickname", account.nickname());
    view.put("description", account.description());
    view.put("super_admin", account.superAdmin());
    view.put("disabled", account.disabled());
    view.put("created_at", account.createdAt());
    view.put("spaces", spaces);
    return view;
}
```

- **Dòng 14.** `view.put("username", account.username());`: Viết tay từng dòng thay vì trả thẳng [`Account`](luat-va-bang.md#accountjava): đối tượng đó có mật khẩu đã băm, không được đưa ra ngoài.

### `AccountViews.own`

Cho chính người đó xem. Tên trường theo giao diện Hubble.

*Ai gọi: [`LoginController.login`](#logincontrollerlogin), [`ProfileController.mine`](#profilecontrollermine), [`ProfileController.change`](#profilecontrollerchange).*

```java 25
public static Map<String, Object> own(Account account) {
    return Map.of(
            "id",
            account.username(),
            "user_name",
            account.username(),
            "user_nickname",
            account.nickname(),
            "user_description",
            account.description(),
            "user_create",
            account.createdAt(),
            "is_superadmin",
            account.superAdmin());
}
```

- **Dòng 26.** `return Map.of(`: Tên trường lạ mắt vì giao diện gốc đã đọc những tên này.

## `AddressController.java`

*Controller, 51 dòng, `auth/web/AddressController.java`.*

Quản trị hệ thống quản lý các địa chỉ mạng được phép vào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`AddressService`](dich-vu.md#addressservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 19
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/addresses")
class AddressController {
    private final AddressService addresses;

    AddressController(AddressService addresses) {
        this.addresses = addresses;
    }
```

- **Dòng 19.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 20.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/auth/addresses"`.
- **Dòng 22.** `addresses`: [`AddressService`](dich-vu.md#addressservicejava). Những địa chỉ mạng được phép gọi máy chủ.

### `AddressController.Form`

```java 28
record Form(String address, String note) {}
```

- **Dòng 28.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AddressController.list`

*Địa chỉ: `GET /api/v1.3/auth/addresses`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 30
@Allow.SuperAdmin
@GetMapping
Object list() {
    return Map.of("addresses", addresses.list(), "current", AddressService.current());
}
```

- **Dòng 30.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 31.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 33.** `"current", AddressService.current()`: Trả luôn địa chỉ của người đang xem, để họ thêm đúng địa chỉ mình.

### `AddressController.add`

*Địa chỉ: `POST /api/v1.3/auth/addresses`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 36
@Audit("Thêm địa chỉ mạng được phép")
@Allow.SuperAdmin
@PostMapping
Object add(@RequestBody Form form) {
    about(form.address());
    return addresses.add(form.address(), form.note());
}
```

- **Dòng 36.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm địa chỉ mạng được phép".
- **Dòng 37.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 39.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `AddressController.remove`

*Địa chỉ: `DELETE /api/v1.3/auth/addresses/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 44
@Audit("Bỏ địa chỉ mạng được phép")
@Allow.SuperAdmin
@DeleteMapping("/{id}")
void remove(@PathVariable long id) {
    addresses.list().stream().filter(item -> item.id() == id).findFirst().ifPresent(item -> about(item.address()));
    addresses.remove(id);
}
```

- **Dòng 44.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ địa chỉ mạng được phép".
- **Dòng 45.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 46.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 47.** [`@PathVariable`](../annotation.md#pathvariable) trên `id`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 48.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

## `LinkController.java`

*Controller, 49 dòng, `auth/web/LinkController.java`.*

Tài khoản của mình đã nối với tài khoản công ty nào chưa. Nối thì mở địa chỉ `start/company?link=true` trên trình duyệt.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`CurrentUser`](hop-dong.md#currentuserjava), [`IdentityLinker`](dich-vu.md#identitylinkerjava), [`OidcSettings`](dich-vu.md#oidcsettingsjava), [`Identity`](luat-va-bang.md#identityjava), [`CompanyLogin`](luat-va-bang.md#companyloginjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 21
@RestController
@RequestMapping(CompanyLogin.ROOT + "/link")
class LinkController {
    private final IdentityLinker identityLinker;
    private final OidcSettings settings;

    LinkController(IdentityLinker identityLinker, OidcSettings settings) {
        this.identityLinker = identityLinker;
        this.settings = settings;
    }
```

- **Dòng 21.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 22.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `CompanyLogin.ROOT + "/link"`.
- **Dòng 24.** `identityLinker`: [`IdentityLinker`](dich-vu.md#identitylinkerjava). Người bên ngoài ứng với tài khoản nào ở đây.
- **Dòng 25.** `settings`: [`OidcSettings`](dich-vu.md#oidcsettingsjava). Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google…

### `LinkController.link`

*Địa chỉ: `GET /link`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 32
@Allow.SignedIn
@GetMapping
Object link() {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("available", settings.enabled());
    view.put(
            "linked_at",
            identityLinker.of(CurrentUser.name()).map(Identity::createdAt).orElse(null));
    return view;
}
```

- **Dòng 32.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 33.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 36.** `settings.enabled()`: Lớp này có mặt cả khi không bật OIDC, để giao diện hỏi mà biết là "không có".
- **Dòng 39.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `LinkController.unlink`

*Địa chỉ: `DELETE /link`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Bỏ nối tài khoản công ty")
@Allow.SignedIn
@DeleteMapping
void unlink() {
    identityLinker.unlink(CurrentUser.name());
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ nối tài khoản công ty".
- **Dòng 44.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới chính địa chỉ gốc của controller.

## `LoginController.java`

*Controller, 98 dòng, `auth/web/LoginController.java`.*

Vào, ra, và phiên đăng nhập đang dùng.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi), `HttpSession` (phiên đăng nhập).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Spring Security: `Authentication` (người đang gọi là ai).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`CurrentUser`](hop-dong.md#currentuserjava), [`AccountService`](dich-vu.md#accountservicejava), [`LoginService`](dich-vu.md#loginservicejava), [`SessionService`](dich-vu.md#sessionservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 25
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth")
class LoginController {
    private final LoginService logins;
    private final SessionService sessions;
    private final AccountService accounts;

    LoginController(LoginService logins, SessionService sessions, AccountService accounts) {
        this.logins = logins;
        this.sessions = sessions;
        this.accounts = accounts;
    }
```

- **Dòng 25.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 26.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/auth"`.
- **Dòng 28.** `logins`: [`LoginService`](dich-vu.md#loginservicejava). Đăng nhập bằng tên và mật khẩu, và cho biết người đã đăng nhập được dùng những gì.
- **Dòng 29.** `sessions`: [`SessionService`](dich-vu.md#sessionservicejava). Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết.
- **Dòng 30.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.

### `LoginController.Login`

```java 38
record Login(
        @NotBlank(message = "Chưa nhập tên đăng nhập") String userName,
        @NotBlank(message = "Chưa nhập mật khẩu") String userPassword) {}
```

- **Dòng 39.** `@NotBlank(message = "Chưa nhập tên đăng nhập")`: Spring kiểm trước khi vào hàm, nhờ `@Valid` ở tham số. [`@NotBlank`](../annotation.md#notblank) Không được để trống. Trống thì trả lời: "Chưa nhập tên đăng nhập".
- **Dòng 40.** [`@NotBlank`](../annotation.md#notblank) Không được để trống. Trống thì trả lời: "Chưa nhập mật khẩu".

### `LoginController.login`

*Địa chỉ: `POST /api/v1.3/auth/login`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 42
@Audit("Đăng nhập")
@Allow.Anyone
@PostMapping("/login")
Object login(@Valid @RequestBody Login login, HttpServletRequest request, HttpServletResponse response) {
    // Nhật ký cần biết ai đang thử, kể cả khi không vào được.
    request.setAttribute(Audit.WHO, login.userName());
    return AccountViews.own(logins.login(login.userName(), login.userPassword(), request, response));
}
```

- **Dòng 42.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đăng nhập".
- **Dòng 43.** [`@Allow.Anyone`](../annotation.md#allowanyone) Chỉ bất kỳ ai, kể cả chưa đăng nhập được gọi. Người khác nhận mã 403.
- **Dòng 44.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/login`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 45.** [`@Valid`](../annotation.md#valid) trên `login`: Kiểm các điều kiện khai trên trường trước khi vào hàm. [`@RequestBody`](../annotation.md#requestbody) trên `login`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 47.** `request.setAttribute(Audit.WHO, login.userName());`: Chưa đăng nhập xong thì chưa có "người hiện tại". Tự ghi tên vào yêu cầu để nhật ký biết ai đang thử. `setAttribute` của `ServletRequest`: gắn một giá trị vào yêu cầu, để phần xử lý sau lấy ra.
- **Dòng 48.** [`AccountViews.own`](#accountviewsown): Cho chính người đó xem.

### `LoginController.logout`

Dùng `GET` theo giao diện gốc. Người lạ dụ bấm vào liên kết này thì cùng lắm là bị đăng xuất; cookie `SameSite=Strict` cũng không được gửi kèm từ trang khác.

*Địa chỉ: `GET /api/v1.3/auth/logout`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 51
@Allow.Anyone
@GetMapping("/logout")
void logout(HttpServletRequest request) {
    sessions.close(request);
}
```

- **Dòng 51.** [`@Allow.Anyone`](../annotation.md#allowanyone) Chỉ bất kỳ ai, kể cả chưa đăng nhập được gọi. Người khác nhận mã 403.
- **Dòng 52.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/logout`, tính tiếp từ địa chỉ gốc của controller.

### `LoginController.status`

*Địa chỉ: `GET /api/v1.3/auth/status`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 57
@Allow.Anyone
@GetMapping("/status")
Object status(Authentication user) {
    return user == null
            ? Map.of("logged_in", false)
            : Map.of("logged_in", true, "level", LoginService.role(accounts.find(user.getName())));
}
```

- **Dòng 57.** [`@Allow.Anyone`](../annotation.md#allowanyone) Chỉ bất kỳ ai, kể cả chưa đăng nhập được gọi. Người khác nhận mã 403.
- **Dòng 58.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/status`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 60.** `return user == null`: Chưa đăng nhập thì trả lời "chưa", không phải lỗi 401.

### `LoginController.context`

Giao diện dựa vào đây để biết hiện những màn hình nào.

*Địa chỉ: `GET /api/v1.3/auth/context`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 66
@Allow.User
@GetMapping("/context")
LoginService.Context context() {
    return logins.context(CurrentUser.name());
}
```

- **Dòng 66.** [`@Allow.User`](../annotation.md#allowuser) Chỉ người có tài khoản được gọi. Người khác nhận mã 403.
- **Dòng 67.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/context`, tính tiếp từ địa chỉ gốc của controller.

### `LoginController.SessionView`

- `activityScope`: mã nhận ra phiên này mà không lộ mã phiên thật

```java 73
record SessionView(int idleTimeoutSeconds, long minIdleSeconds, long maxIdleSeconds, String activityScope) {
```

### `LoginController.SessionView.of`

*Ai gọi: [`LoginController.session`](#logincontrollersession), [`LoginController.changeSession`](#logincontrollerchangesession).*

```java 74
static SessionView of(HttpSession session) {
    return new SessionView(
            session.getMaxInactiveInterval(),
            SessionService.SHORTEST.toSeconds(),
            SessionService.LONGEST.toSeconds(),
            Integer.toHexString((session.getId() + session.getCreationTime()).hashCode()));
}
```

- **Dòng 79.** Giao diện cần biết "vẫn phiên cũ hay phiên mới" nhưng không được biết mã phiên thật.

### `LoginController.session`

*Địa chỉ: `GET /api/v1.3/auth/session`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 83
@Allow.SignedIn
@GetMapping("/session")
SessionView session(HttpSession session) {
    return SessionView.of(session);
}
```

- **Dòng 83.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 84.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/session`, tính tiếp từ địa chỉ gốc của controller.

### `LoginController.SessionChange`

```java 89
record SessionChange(int idleTimeoutSeconds) {}
```

### `LoginController.changeSession`

*Địa chỉ: `PUT /api/v1.3/auth/session`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 91
@Audit("Đổi thời gian hết phiên")
@Allow.SignedIn
@PutMapping("/session")
SessionView changeSession(@RequestBody SessionChange change, HttpSession session) {
    sessions.changeIdleTime(session, change.idleTimeoutSeconds());
    return SessionView.of(session);
}
```

- **Dòng 91.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi thời gian hết phiên".
- **Dòng 92.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 93.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/session`, tính tiếp từ địa chỉ gốc của controller.

## `MemberController.java`

*Controller, 58 dòng, `auth/web/MemberController.java`.*

Quản trị không gian giao quyền cho người khác.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`AccountService`](dich-vu.md#accountservicejava), [`MemberService`](dich-vu.md#memberservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 19
@RestController
@RequestMapping(ApiPaths.SPACE + "/auth")
class MemberController {
    private final MemberService members;
    private final AccountService accounts;

    MemberController(MemberService members, AccountService accounts) {
        this.members = members;
        this.accounts = accounts;
    }
```

- **Dòng 19.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 20.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACE + "/auth"`.
- **Dòng 22.** `members`: [`MemberService`](dich-vu.md#memberservicejava). Thành viên và vai trò của từng không gian.
- **Dòng 23.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.

### `MemberController.MemberForm`

```java 30
record MemberForm(boolean admin, List<Long> roles) {}
```

### `MemberController.members`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/auth/members`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 32
@Allow.SpaceAdmin
@GetMapping("/members")
Object members(@PathVariable String space) {
    return members.members(space);
}
```

- **Dòng 32.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 33.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/members`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 34.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

### `MemberController.candidates`

Tìm tài khoản để thêm vào không gian.

Quản trị không gian không được xem danh sách tài khoản đầy đủ, chỉ tìm được theo tên.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/auth/candidates`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.SpaceAdmin
@GetMapping("/candidates")
Object candidates(@PathVariable String space, @RequestParam(defaultValue = "") String query) {
    return accounts.names(query);
}
```

- **Dòng 39.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/candidates`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 41.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 42.** [`AccountService.names`](dich-vu.md#accountservicenames): Vài tài khoản có tên khớp, để chọn khi giao quyền.

### `MemberController.save`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/auth/members/{username}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Audit("Đổi quyền của thành viên")
@Allow.SpaceAdmin
@PutMapping("/members/{username}")
Object save(@PathVariable String space, @PathVariable String username, @RequestBody MemberForm form) {
    return members.save(space, username, form.admin(), form.roles());
}
```

- **Dòng 45.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi quyền của thành viên".
- **Dòng 46.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/members/{username}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 48.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 49.** [`MemberService.save`](dich-vu.md#memberservicesave): Thêm người vào không gian, hoặc thay toàn bộ vai trò của họ trong đó.

### `MemberController.remove`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/auth/members/{username}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 52
@Audit("Bỏ thành viên khỏi không gian")
@Allow.SpaceAdmin
@DeleteMapping("/members/{username}")
void remove(@PathVariable String space, @PathVariable String username) {
    members.remove(space, username);
}
```

- **Dòng 52.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bỏ thành viên khỏi không gian".
- **Dòng 53.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 54.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/members/{username}`, tính tiếp từ địa chỉ gốc của controller.

## `ProfileController.java`

*Controller, 55 dòng, `auth/web/ProfileController.java`.*

Mỗi người xem và sửa hồ sơ của chính mình. Nằm ở đây chứ không ở `account` vì đổi mật khẩu thì phải lo cả phiên đang mở.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpSession` (phiên đăng nhập).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`CurrentUser`](hop-dong.md#currentuserjava), [`AccountService`](dich-vu.md#accountservicejava), [`SessionService`](dich-vu.md#sessionservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 21
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/users")
class ProfileController {
    private final AccountService accounts;
    private final SessionService sessions;

    ProfileController(AccountService accounts, SessionService sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }
```

- **Dòng 21.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 22.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/auth/users"`.
- **Dòng 24.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.
- **Dòng 25.** `sessions`: [`SessionService`](dich-vu.md#sessionservicejava). Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết.

### `ProfileController.mine`

*Địa chỉ: `GET /api/v1.3/auth/users/getpersonal`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 32
@Allow.User
@GetMapping("/getpersonal")
Object mine() {
    return AccountViews.own(accounts.find(CurrentUser.name()));
}
```

- **Dòng 32.** [`@Allow.User`](../annotation.md#allowuser) Chỉ người có tài khoản được gọi. Người khác nhận mã 403.
- **Dòng 33.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/getpersonal`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 35.** [`AccountViews.own`](#accountviewsown): Cho chính người đó xem.

### `ProfileController.ProfileForm`

```java 38
record ProfileForm(String nickname, String description) {}
```

### `ProfileController.change`

*Địa chỉ: `PUT /api/v1.3/auth/users/personal`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 40
@Audit("Sửa hồ sơ của mình")
@Allow.SignedIn
@PutMapping("/personal")
Object change(@RequestBody ProfileForm form) {
    return AccountViews.own(accounts.updateProfile(CurrentUser.name(), form.nickname(), form.description()));
}
```

- **Dòng 40.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa hồ sơ của mình".
- **Dòng 41.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 42.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/personal`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 43.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 44.** [`AccountService.updateProfile`](dich-vu.md#accountserviceupdateprofile): Người dùng tự đổi tên hiển thị và mô tả của mình.

### `ProfileController.PasswordChange`

```java 47
record PasswordChange(String oldpwd, String newpwd) {}
```

### `ProfileController.changePassword`

*Địa chỉ: `POST /api/v1.3/auth/users/updatepwd`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 49
@Audit("Đổi mật khẩu của mình")
@Allow.SignedIn
@PostMapping("/updatepwd")
void changePassword(@RequestBody PasswordChange change, HttpSession session) {
    sessions.keep(session, accounts.changePassword(CurrentUser.name(), change.oldpwd(), change.newpwd()));
}
```

- **Dòng 49.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi mật khẩu của mình".
- **Dòng 50.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 51.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/updatepwd`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 53.** `sessions.keep(session, accounts.changePassword(`: Đổi mật khẩu làm mọi phiên cũ hết hiệu lực. Riêng phiên đang bấm nút thì được đóng dấu mới để dùng tiếp.

## `RoleController.java`

*Controller, 80 dòng, `auth/web/RoleController.java`.*

Quản trị không gian đặt ra các vai trò.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`RoleService`](dich-vu.md#roleservicejava), [`Role`](luat-va-bang.md#rolejava), [`Grant`](hop-dong.md#grantjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 24
@RestController
@RequestMapping(ApiPaths.SPACE + "/auth/roles")
class RoleController {
    /** Một đồ thị có thể có nhiều dòng, nên sắp cả theo nội dung để lần nào xem cũng cùng một thứ tự. */
    private static final Comparator<Grant.Form> ORDER =
            Comparator.comparing(Grant.Form::graph).thenComparing(Grant.Form::toString);

    private final RoleService roles;

    RoleController(RoleService roles) {
        this.roles = roles;
    }
```

- **Dòng 24.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 25.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACE + "/auth/roles"`.
- **Dòng 28.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 29.** `thenComparing` của `Comparator`: bằng nhau thì so tiếp giá trị này. `comparing` của `Comparator`: sắp theo một giá trị của phần tử.
- **Dòng 31.** `roles`: [`RoleService`](dich-vu.md#roleservicejava). Các vai trò mà quản trị không gian tự đặt ra.

### `RoleController.RoleForm`

```java 37
record RoleForm(String name, String description, List<Grant.Form> grants) {}
```

### `RoleController.list`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/auth/roles`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.SpaceAdmin
@GetMapping
Object list(@PathVariable String space) {
    return roles.list(space).stream().map(RoleController::view).toList();
}
```

- **Dòng 39.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 41.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

### `RoleController.add`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/auth/roles`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Audit("Tạo vai trò")
@Allow.SpaceAdmin
@PostMapping
Object add(@PathVariable String space, @RequestBody RoleForm form) {
    about(form.name());
    return view(roles.save(space, null, form.name(), form.description(), form.grants()));
}
```

- **Dòng 45.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo vai trò".
- **Dòng 46.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 48.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `RoleController.change`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/auth/roles/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 53
@Audit("Sửa vai trò")
@Allow.SpaceAdmin
@PutMapping("/{id}")
Object change(@PathVariable String space, @PathVariable long id, @RequestBody RoleForm form) {
    about(form.name());
    return view(roles.save(space, id, form.name(), form.description(), form.grants()));
}
```

- **Dòng 53.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa vai trò".
- **Dòng 54.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 55.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `RoleController.remove`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/auth/roles/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 61
@Audit("Xóa vai trò")
@Allow.SpaceAdmin
@DeleteMapping("/{id}")
void remove(@PathVariable String space, @PathVariable long id) {
    about(roles.find(space, id).name());
    roles.remove(space, id);
}
```

- **Dòng 61.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa vai trò".
- **Dòng 62.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 63.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `RoleController.view`

*Ai gọi: [`RoleController.list`](#rolecontrollerlist), [`RoleController.add`](#rolecontrolleradd), [`RoleController.change`](#rolecontrollerchange).*

```java 69
private static Map<String, Object> view(Role role) {
    return Map.of(
            "id",
            role.id(),
            "name",
            role.name(),
            "description",
            role.description(),
            "grants",
            role.grants().stream().map(Grant::form).sorted(ORDER).toList());
}
```

- **Dòng 78.** `sorted(ORDER)`: `Set` không có thứ tự. Không xếp lại thì mỗi lần mở trang các dòng nhảy lung tung. `sorted` của `Stream`: sắp thứ tự.

## `TokenController.java`

*Controller, 75 dòng, `auth/web/TokenController.java`.*

API token của chính người đang đăng nhập.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`CurrentUser`](hop-dong.md#currentuserjava), [`AccountService`](dich-vu.md#accountservicejava), [`TokenService`](dich-vu.md#tokenservicejava), [`Account`](luat-va-bang.md#accountjava), [`ApiToken`](luat-va-bang.md#apitokenjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 24
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/tokens")
class TokenController {
    private final TokenService tokens;
    private final AccountService accounts;

    TokenController(TokenService tokens, AccountService accounts) {
        this.tokens = tokens;
        this.accounts = accounts;
    }
```

- **Dòng 24.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 25.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.ROOT + "/auth/tokens"`.
- **Dòng 27.** `tokens`: [`TokenService`](dich-vu.md#tokenservicejava). API token của từng người.
- **Dòng 28.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.

### `TokenController.TokenForm`

```java 35
record TokenForm(String name, Integer days) {}
```

### `TokenController.list`

*Địa chỉ: `GET /api/v1.3/auth/tokens`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 37
@Allow.SignedIn
@GetMapping
Object list() {
    return tokens.list(me()).stream().map(TokenController::view).toList();
}
```

- **Dòng 37.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.

### `TokenController.create`

*Địa chỉ: `POST /api/v1.3/auth/tokens`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Tạo API token")
@Allow.SignedIn
@PostMapping
Object create(@RequestBody TokenForm form) {
    about(form.name());
    TokenService.Created created = tokens.create(me(), form.name(), form.days());
    Map<String, Object> view = view(created.token());
    view.put("secret", created.secret());
    return view;
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo API token".
- **Dòng 44.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 46.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 50.** `view.put("secret", created.secret());`: Lần duy nhất chuỗi thật được trả về.

### `TokenController.delete`

*Địa chỉ: `DELETE /api/v1.3/auth/tokens/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 54
@Audit("Xóa API token")
@Allow.SignedIn
@DeleteMapping("/{id}")
void delete(@PathVariable long id) {
    about(tokens.find(me(), id).name());
    tokens.delete(me(), id);
}
```

- **Dòng 54.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa API token".
- **Dòng 55.** [`@Allow.SignedIn`](../annotation.md#allowsignedin) Chỉ người đang đăng nhập bằng mật khẩu được gọi. Người khác nhận mã 403.
- **Dòng 56.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 57.** [`@PathVariable`](../annotation.md#pathvariable) trên `id`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

### `TokenController.me`

*Ai gọi: [`TokenController.list`](#tokencontrollerlist), [`TokenController.create`](#tokencontrollercreate), [`TokenController.delete`](#tokencontrollerdelete).*

```java 62
private Account me() {
    return accounts.find(CurrentUser.name());
}
```

### `TokenController.view`

*Ai gọi: [`TokenController.list`](#tokencontrollerlist), [`TokenController.create`](#tokencontrollercreate).*

```java 66
private static Map<String, Object> view(ApiToken token) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", token.id());
    view.put("name", token.name());
    view.put("created_at", token.createdAt());
    view.put("expires_at", token.expiresAt());
    view.put("last_used", token.lastUsed());
    return view;
}
```

- **Dòng 72.** `view.put("last_used", token.lastUsed());`: Giúp thấy token nào không ai dùng nữa để thu hồi. Bản thân token không có ở đây: nó chỉ hiện đúng một lần lúc tạo.

## `AccessFilter.java`

*Lớp, 120 dòng, `auth/security/AccessFilter.java`.*

Đứng trước mọi địa chỉ: chặn mạng lạ, nhận API token hoặc JWT gửi kèm yêu cầu, và bỏ phiên của tài khoản đã bị khóa, bị xóa hoặc đổi mật khẩu.

Mọi yêu cầu đi qua đây trước khi tới controller. Ba câu hỏi, theo thứ tự: *gọi từ đâu, là ai, phiên còn dùng được không?*

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `FilterChain` (những bộ lọc còn lại phía sau), `ServletException` (lỗi khi xử lý một yêu cầu), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi), `HttpSession` (phiên đăng nhập).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Spring MVC: `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `HttpStatus` (mã trả lời như 404), `OncePerRequestFilter` (bộ lọc chạy đúng một lần mỗi yêu cầu).
- Spring Security: `Authentication` (người đang gọi là ai), `SecurityContext` (chỗ giữ `Authentication` của yêu cầu này), `SecurityContextHolder` (lấy chỗ đó ra từ luồng hiện tại).

**Dùng của dự án:** [`CurrentUser`](hop-dong.md#currentuserjava), [`AccountService`](dich-vu.md#accountservicejava), [`AddressService`](dich-vu.md#addressservicejava), [`SessionService`](dich-vu.md#sessionservicejava), [`TokenService`](dich-vu.md#tokenservicejava), [`LogTrace`](../shared/chung.md#logtracejava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorStatus`](../web/http.md#errorstatusjava), [`RequestCache`](../web/http.md#requestcachejava).

### Khai báo

```java 31
class AccessFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";
```

- **Dòng 31.** `extends OncePerRequestFilter`: thừa hưởng từ thư viện: bộ lọc chạy đúng một lần mỗi yêu cầu.
- **Dòng 39.** `addresses`: [`AddressService`](dich-vu.md#addressservicejava). Những địa chỉ mạng được phép gọi máy chủ.
- **Dòng 40.** `tokens`: [`TokenService`](dich-vu.md#tokenservicejava). API token của từng người.
- **Dòng 41.** `accounts`: [`AccountService`](dich-vu.md#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.

### `AccessFilter.Refusal`

Cách trả lời khi từ chối. Do [`SecurityConfig`](#securityconfigjava) đưa vào, để mọi lời từ chối có cùng một dạng JSON.

```java 34
interface Refusal {
    void answer(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
            throws IOException;
}
```

- **Dòng 34.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 36.** `answer`. Ai gọi: [`AccessFilter.doFilterInternal`](#accessfilterdofilterinternal), [`SecurityConfig.security`](#securityconfigsecurity).

### `AccessFilter.shouldNotFilterAsyncDispatch`

Câu trả lời gửi dần thì khi xong, yêu cầu đi qua đây lần nữa. Lúc đó API token vẫn phải được nhận ra.

*Ai gọi: thư viện, qua `OncePerRequestFilter.shouldNotFilterAsyncDispatch`.*

```java 61
@Override
protected boolean shouldNotFilterAsyncDispatch() {
    return false;
}
```

- **Dòng 61.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 63.** `return false;`: Phủ định của phủ định: "không bỏ qua", tức là vẫn chạy ở lượt thứ hai.

### `AccessFilter.doFilterInternal`

*Ai gọi: thư viện, qua `OncePerRequestFilter.doFilterInternal`.*

```java 66
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    if (!addresses.allows(request.getRemoteAddr())) {
        refusal.answer(request, response, HttpStatus.FORBIDDEN, "Địa chỉ mạng của bạn không được phép truy cập");
        return;
    }
    RequestCache.start(request);
    try {
        String owner = owner(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (owner == null) {
            dropOldSession(request);
        } else {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(CurrentUser.known(owner));
            SecurityContextHolder.setContext(context);
        }
    } catch (DomainException e) {
        refusal.answer(request, response, ErrorStatus.of(e.code()), e.getMessage());
        return;
    }
    Authentication user = SecurityContextHolder.getContext().getAuthentication();
    try (LogTrace.Scope _ = LogTrace.as(user == null ? "?" : user.getName())) {
        next.doFilter(request, response);
    }
}
```

- **Dòng 69.** `if (!addresses.allows(request.getRemoteAddr())) {`: Chặn mạng lạ sớm nhất có thể, trước cả khi xem token.
- **Dòng 73.** `RequestCache.start(request);`: Mở ngăn nhớ cho yêu cầu này.
- **Dòng 75.** [`AccessFilter.owner`](#accessfilterowner): Người mà yêu cầu này nói là của họ, null nếu không gửi kèm gì. `getHeader` của `HttpServletRequest`: một dòng ở phần đầu yêu cầu.
- **Dòng 76.** `if (owner == null) {`: Không gửi token thì xét phiên trong cookie.
- **Dòng 80.** `context.setAuthentication(CurrentUser.known(owner));`: Có token thì người gọi là chủ token, bỏ qua cookie.
- **Dòng 83.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 87.** `getContext` của `SecurityContextHolder`: lấy thông tin người đang gọi từ luồng hiện tại.
- **Dòng 88.** [`LogTrace.as`](../shared/chung.md#logtraceas): Việc trong khoảng này là của người khác với bên ngoài. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 89.** `next.doFilter(request, response);`: Cho đi tiếp. Mọi `return` phía trên đều là chặn lại. `doFilter` của `FilterChain`: cho yêu cầu đi tiếp sang bộ lọc sau.

### `AccessFilter.owner`

Người mà yêu cầu này nói là của họ, null nếu không gửi kèm gì.

*Ai gọi: [`AccessFilter.doFilterInternal`](#accessfilterdofilterinternal).*

```java 94
private String owner(String header) {
    if (header == null) {
        return null;
    }
    if (!header.startsWith(BEARER)) {
        return null;
    }
    String token = header.substring(BEARER.length()).strip();
    if (outside != null && !TokenService.isOurs(token)) {
        return outside.owner(token);
    }
    return tokens.owner(token).orElseThrow(() -> unauthorized("API token không đúng hoặc đã hết hạn"));
}
```

- **Dòng 101.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 102.** `if (outside != null && !TokenService.isOurs(token)) {`: Token của máy chủ này bắt đầu bằng `gp_`. Khác thế thì coi là JWT của công ty.
- **Dòng 103.** [`ExternalLogin.owner`](#externalloginjava): Tên tài khoản của người giữ JWT này.
- **Dòng 105.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`TokenService.owner`](dich-vu.md#tokenserviceowner): Chủ của token, rỗng nếu token sai, hết hạn hoặc chủ đang bị khóa. [`DomainException.unauthorized`](../shared/chung.md#domainexceptionunauthorized): Chưa biết người gọi là ai.

### `AccessFilter.dropOldSession`

*Ai gọi: [`AccessFilter.doFilterInternal`](#accessfilterdofilterinternal).*

```java 108
private void dropOldSession(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session == null) {
        return;
    }
    Authentication user = SecurityContextHolder.getContext().getAuthentication();
    if (user == null || accounts.stillValid(user.getName(), session.getAttribute(SessionService.STAMP))) {
        return;
    }
    session.invalidate();
    SecurityContextHolder.clearContext();
}
```

- **Dòng 114.** So con dấu ở mỗi yêu cầu. Khóa tài khoản lúc 9 giờ thì yêu cầu lúc 9 giờ 01 đã bị chặn.
- **Dòng 118.** `clearContext` của `SecurityContextHolder`: xóa thông tin người gọi khỏi luồng.

### `AccessFilter.addresses`

```java 39
private final AddressService addresses;
```

### `AccessFilter.tokens`

```java 40
private final TokenService tokens;
```

### `AccessFilter.accounts`

```java 41
private final AccountService accounts;
```

### `AccessFilter.outside`

```java 43
private final ExternalLogin outside;
```

### `AccessFilter.refusal`

```java 45
private final Refusal refusal;
```

### `AccessFilter.AccessFilter`

```java 47
AccessFilter(
        AddressService addresses,
        TokenService tokens,
        AccountService accounts,
        ExternalLogin outside,
        Refusal refusal) {
    this.addresses = addresses;
    this.tokens = tokens;
    this.accounts = accounts;
    this.outside = outside;
    this.refusal = refusal;
}
```

## `ExternalLogin.java`

*Interface, 12 dòng, `auth/security/ExternalLogin.java`.*

Cách đăng nhập nhờ một máy chủ danh tính bên ngoài. Không cấu hình thì không có.

Chỗ cắm. Lớp bảo vệ chỉ biết có "một cách đăng nhập khác", không biết đó là OIDC. Muốn thêm LDAP thì cài hợp đồng này.

**Mượn từ thư viện**

- Spring Security: `HttpSecurity` (khai luật bảo mật cho HTTP).

### Khai báo

```java 6
public interface ExternalLogin {
    /** Thêm đường đi sang máy chủ danh tính và đường quay về. */
    void addTo(HttpSecurity http) throws Exception;

    /** Tên tài khoản của người giữ JWT này. Báo lỗi nếu JWT không dùng được. */
    String owner(String jwt);
}
```

- **Dòng 8.** `addTo`. Người làm: [`CompanyLogin.addTo`](luat-va-bang.md#companyloginaddto). Ai gọi: [`SecurityConfig.security`](#securityconfigsecurity).
- **Dòng 11.** `owner`. Người làm: [`CompanyLogin.owner`](luat-va-bang.md#companyloginowner). Ai gọi: [`AccessFilter.owner`](#accessfilterowner).

## `SecurityConfig.java`

*Cấu hình Spring, 108 dòng, `auth/security/SecurityConfig.java`.*

Hai lớp canh cửa. Ở đây chặn người chưa đăng nhập khỏi mọi API; sau đó từng hàm trong controller nói rõ ai được gọi, bằng các nhãn trong `Allow`.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Lõi Spring: `ObjectProvider` (xin một bean có thể không có).
- Spring MVC: `HttpStatus` (mã trả lời như 404), `MediaType` (kiểu nội dung như JSON), `ResponseEntity` (câu trả lời kèm mã và phần đầu).
- Spring Security: `AuthenticationManager` (nơi kiểm tên và mật khẩu), `AuthorizationDecision` (cho qua hay không), `AuthenticationConfiguration` (lấy `AuthenticationManager` có sẵn), `HttpSecurity` (khai luật bảo mật cho HTTP), `AbstractHttpConfigurer` (dùng để tắt một phần có sẵn), `PasswordEncoderFactories` (tạo bộ băm mật khẩu mặc định), `PasswordEncoder` (băm mật khẩu và so lại), `SecurityFilterChain` (dãy bộ lọc bảo mật), `HttpSessionSecurityContextRepository` (nhớ người đăng nhập trong phiên), `SecurityContextHolderFilter` (bộ lọc nạp người đăng nhập vào luồng), `SecurityContextRepository` (nơi nhớ người đăng nhập).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Allow`](hop-dong.md#allowjava), [`AccountService`](dich-vu.md#accountservicejava), [`AddressService`](dich-vu.md#addressservicejava), [`PermissionEvaluator`](dich-vu.md#permissionevaluatorjava), [`TokenService`](dich-vu.md#tokenservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`ErrorAnswers`](../web/http.md#erroranswersjava).

### Khai báo

```java 36
@Configuration
@EnableMethodSecurity(proxyTargetClass = true)
class SecurityConfig {
```

- **Dòng 36.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 37.** `@EnableMethodSecurity(proxyTargetClass = true)`: Bật `@PreAuthorize`. Không có dòng này thì mọi nhãn [`Allow`](hop-dong.md#allowjava) chỉ là chữ. [`@EnableMethodSecurity`](../annotation.md#enablemethodsecurity) Bật kiểm quyền trên từng hàm. `proxyTargetClass = true` để bọc được cả những lớp không có interface.

### `SecurityConfig.security`

*Ai gọi: Spring, lúc khởi động.*

```java 39
@Bean
SecurityFilterChain security(
        HttpSecurity http,
        SecurityContextRepository contexts,
        JsonMapper json,
        AddressService addresses,
        TokenService tokens,
        AccountService accounts,
        PermissionEvaluator permissions,
        ObjectProvider<ExternalLogin> outside)
        throws Exception {
    ExternalLogin company = outside.getIfAvailable();
    if (company != null) {
        company.addTo(http);
    }
    AccessFilter.Refusal refusal = (request, response, status, message) ->
            answer(response, ErrorAnswers.of(status, message, request), json);
    return http.authorizeHttpRequests(rules -> rules.requestMatchers(
                            ApiPaths.ROOT + "/config",
                            ApiPaths.ROOT + "/auth/login",
                            ApiPaths.ROOT + "/auth/status",
                            ApiPaths.ROOT + "/auth/logout",
                            "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/actuator/**")
                    .access((user, context) -> new AuthorizationDecision(permissions.superAdmin()))
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
            // Cookie phiên là SameSite=Strict nên trang web khác không gửi kèm được, không cần thêm mã CSRF.
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .securityContext(context -> context.securityContextRepository(contexts))
            .addFilterAfter(
                    new AccessFilter(addresses, tokens, accounts, company, refusal),
                    SecurityContextHolderFilter.class)
            .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, e) -> refusal.answer(
                            request, response, HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập hoặc phiên đã hết hạn"))
                    .accessDeniedHandler((request, response, e) -> refusal.answer(
                            request, response, HttpStatus.FORBIDDEN, "Bạn không có quyền làm việc này")))
            .build();
}
```

- **Dòng 39.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 48.** `ObjectProvider<ExternalLogin> outside`: "Có thì đưa, không có thì thôi". Xin thẳng `ExternalLogin` thì ứng dụng không khởi động được khi OIDC tắt.
- **Dòng 52.** [`ExternalLogin.addTo`](#externalloginjava): Thêm đường đi sang máy chủ danh tính và đường quay về.
- **Dòng 56.** Bốn địa chỉ cần gọi được khi chưa đăng nhập, và địa chỉ báo sức khỏe.
- **Dòng 63.** `.requestMatchers("/actuator/**")`: Số liệu máy chủ: chỉ quản trị hệ thống.
- **Dòng 65.** `.requestMatchers("/api/**")`: Mọi API còn lại phải biết là ai. Quên dán nhãn thì vẫn còn lớp chặn này.
- **Dòng 67.** `.anyRequest()`: Các file giao diện. Chúng không chứa dữ liệu.
- **Dòng 70.** `.csrf(AbstractHttpConfigurer::disable)`: CSRF là trang khác lén gửi yêu cầu kèm cookie của bạn. `SameSite=Strict` đã khiến cookie không đi theo.
- **Dòng 76.** `.addFilterAfter(`: Đứng ngay sau bước lấy danh tính ra từ phiên.

### `SecurityConfig.answer`

*Ai gọi: [`SecurityConfig.security`](#securityconfigsecurity).*

```java 86
private static void answer(HttpServletResponse response, ResponseEntity<Object> answer, JsonMapper json)
        throws IOException {
    response.setStatus(answer.getStatusCode().value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write(json.writeValueAsString(answer.getBody()));
}
```

- **Dòng 91.** Bộ lọc nằm ngoài Spring MVC, phải tự viết JSON. `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `SecurityConfig.contexts`

*Ai gọi: Spring, lúc khởi động.*

```java 94
@Bean
SecurityContextRepository contexts() {
    return new HttpSessionSecurityContextRepository();
}
```

- **Dòng 94.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SecurityConfig.authentication`

*Ai gọi: Spring, lúc khởi động.*

```java 99
@Bean
AuthenticationManager authentication(AuthenticationConfiguration configuration) throws Exception {
    return configuration.getAuthenticationManager();
}
```

- **Dòng 99.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `SecurityConfig.encoder`

*Ai gọi: Spring, lúc khởi động.*

```java 104
@Bean
PasswordEncoder encoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
}
```

- **Dòng 104.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 106.** `PasswordEncoderFactories.createDelegatingPasswordEncoder()`: Bản băm mang tên thuật toán ở đầu, như `{bcrypt}$2a$…`. Sau này đổi thuật toán thì mật khẩu cũ vẫn kiểm được.

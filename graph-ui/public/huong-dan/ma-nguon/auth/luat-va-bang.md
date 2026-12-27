# Luật, bảng SQL và máy chủ của công ty

Thuộc module [`auth`](../auth.md).

Trang này có 17 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Account.java`](#accountjava) | Dòng của bảng SQL | Một tài khoản, đúng như một dòng của bảng `account`. |
| [`AllowedAddress.java`](#allowedaddressjava) | Dòng của bảng SQL | Một địa chỉ mạng được phép vào, kèm ghi chú. |
| [`ApiToken.java`](#apitokenjava) | Dòng của bảng SQL | Chìa khóa để chương trình khác gọi API thay một người, với đúng quyền của người đó. |
| [`ExternalUser.java`](#externaluserjava) | Record | Một người mà máy chủ danh tính đã xác nhận, cùng những gì nó nói về họ. |
| [`Identity.java`](#identityjava) | Dòng của bảng SQL | Tài khoản này là của người nào ở máy chủ danh tính. |
| [`LoginRefusedException.java`](#loginrefusedexceptionjava) | Loại lỗi | Người này có thật nhưng chưa vào được. |
| [`Member.java`](#memberjava) | Dòng của bảng SQL | Một tài khoản có mặt trong một không gian. |
| [`Role.java`](#rolejava) | Dòng của bảng SQL | Vai trò trong một không gian: một nhóm quyền đặt tên sẵn để giao cho nhiều người. |
| [`AccountRepository.java`](#accountrepositoryjava) | Repository | Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng. |
| [`AllowedAddressRepository.java`](#allowedaddressrepositoryjava) | Repository | Các địa chỉ máy được phép gọi vào, khi hệ thống bật danh sách này. |
| [`IdentityRepository.java`](#identityrepositoryjava) | Repository | Tài khoản nào ở đây ứng với người nào trên máy chủ danh tính của công ty. |
| [`MemberRepository.java`](#memberrepositoryjava) | Repository | Ai là thành viên của không gian nào, và được giao những vai trò gì. |
| [`RoleRepository.java`](#rolerepositoryjava) | Repository | Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho. |
| [`TokenRepository.java`](#tokenrepositoryjava) | Repository | Các mã truy cập cho chương trình khác gọi vào. |
| [`auth/integration/package-info.java`](#authintegrationpackage-infojava) | Khai báo package | Đăng nhập bằng tài khoản công ty theo chuẩn OpenID Connect, và nhận JWT của chương trình khác. |
| [`CompanyLogin.java`](#companyloginjava) | Bean | Đăng nhập nhờ máy chủ danh tính của công ty, theo luồng Authorization Code có PKCE của OpenID Connect. |
| [`PendingLogins.java`](#pendingloginsjava) | Bean | Những lần đăng nhập đang dở: trình duyệt đã sang máy chủ danh tính và chưa quay về. |

## `Account.java`

*Dòng của bảng SQL, 40 dòng, `auth/domain/Account.java`.*

Một tài khoản, đúng như một dòng của bảng `account`. Là record nên không sửa được: các hàm `with…` tạo ra bản mới.

- `password`: bản băm, không bao giờ là mật khẩu thật
- `disabled`: đang bị khóa: không đăng nhập được, phiên và token đang có cũng ngừng tác dụng
- `stamp`: đổi mỗi lần đổi mật khẩu, để phiên đăng nhập bằng mật khẩu cũ không dùng được nữa

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `UUID` (mã ngẫu nhiên không trùng).

### Khai báo

```java 13
@Table
public record Account(
        @Id Long id,
        String username,
        String password,
        String nickname,
        String description,
        boolean superAdmin,
        boolean disabled,
        String stamp,
        LocalDateTime createdAt) {
```

- **Dòng 13.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `account`.
- **Dòng 14.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 15.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `Account.withPassword`

*Ai gọi: [`AccountService.update`](dich-vu.md#accountserviceupdate), [`AccountService.changePassword`](dich-vu.md#accountservicechangepassword).*

```java 24
public Account withPassword(String hash) {
    return new Account(
            id,
            username,
            hash,
            nickname,
            description,
            superAdmin,
            disabled,
            UUID.randomUUID().toString(),
            createdAt);
}
```

- **Dòng 33.** `UUID.randomUUID().toString()`: Đổi mật khẩu là đổi con dấu. Đây là chỗ duy nhất con dấu thay đổi. `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.

### `Account.with`

*Ai gọi: [`AccountService.update`](dich-vu.md#accountserviceupdate), [`AccountService.updateProfile`](dich-vu.md#accountserviceupdateprofile).*

```java 37
public Account with(String nickname, String description, boolean superAdmin, boolean disabled) {
    return new Account(id, username, password, nickname, description, superAdmin, disabled, stamp, createdAt);
}
```

## `AllowedAddress.java`

*Dòng của bảng SQL, 9 dòng, `auth/domain/AllowedAddress.java`.*

Một địa chỉ mạng được phép vào, kèm ghi chú.

- `address`: một địa chỉ IP, hoặc cả một mạng, ví dụ 10.1.0.0/16

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 8
@Table
public record AllowedAddress(@Id Long id, String address, String note, LocalDateTime createdAt) {}
```

- **Dòng 8.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `allowed_address`.
- **Dòng 9.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `ApiToken.java`

*Dòng của bảng SQL, 21 dòng, `auth/domain/ApiToken.java`.*

Chìa khóa để chương trình khác gọi API thay một người, với đúng quyền của người đó.

Dùng cho chương trình: `curl -H "Authorization: Bearer gp_…"`.

- `hash`: bản băm; chuỗi thật chỉ hiện một lần lúc tạo
- `expiresAt`: null là không hết hạn

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 13
@Table
public record ApiToken(
        @Id Long id,
        long accountId,
        String name,
        String hash,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        LocalDateTime lastUsed) {}
```

- **Dòng 13.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `api_token`.
- **Dòng 15.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `ExternalUser.java`

*Record, 17 dòng, `auth/domain/ExternalUser.java`.*

Một người mà máy chủ danh tính đã xác nhận, cùng những gì nó nói về họ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
public record ExternalUser(String issuer, String subject, Map<String, Object> claims) {
```

### `ExternalUser.text`

*Ai gọi: [`IdentityLinker.open`](dich-vu.md#identitylinkeropen), [`ExternalUser.domain`](#externaluserdomain), [`CompanyLogin.succeeded`](#companyloginsucceeded).*

```java 7
public String text(String claim) {
    return claims.get(claim) instanceof String text ? text.strip() : "";
}
```

- **Dòng 8.** `strip` của `String`: bỏ dấu cách ở hai đầu. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `ExternalUser.domain`

Tên miền của email, rỗng nếu email chưa được xác minh.

*Ai gọi: [`IdentityLinker.open`](dich-vu.md#identitylinkeropen).*

```java 12
public String domain() {
    boolean verified = "true".equals(String.valueOf(claims.get("email_verified")));
    String email = text("email");
    return verified ? email.substring(email.lastIndexOf('@') + 1) : "";
}
```

- **Dòng 13.** `"true".equals(String.valueOf(claims.get("email_verified")))`: Có nơi gửi `true`, có nơi gửi chữ `"true"`. Email chưa xác minh thì ai cũng tự khai được.

## `Identity.java`

*Dòng của bảng SQL, 9 dòng, `auth/domain/Identity.java`.*

Tài khoản này là của người nào ở máy chủ danh tính. Nhận ra bằng số hiệu, vì tên và email của họ đổi được.

Bảng `account_identity`. Cặp `issuer` và `subject` là duy nhất.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 8
@Table("account_identity")
public record Identity(@Id Long id, long accountId, String issuer, String subject, LocalDateTime createdAt) {}
```

- **Dòng 8.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `account_identity`.
- **Dòng 9.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `LoginRefusedException.java`

*Loại lỗi, 31 dòng, `auth/domain/LoginRefusedException.java`.*

Người này có thật nhưng chưa vào được.

**Dùng của dự án:** [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 7
public final class LoginRefusedException extends DomainException {
```

- **Dòng 7.** `extends DomainException`: thừa hưởng từ [`DomainException`](../shared/chung.md#domainexceptionjava).

### `LoginRefusedException.Reason`

Vì sao chưa vào được, kèm câu nói cho người dùng.

```java 9
public enum Reason {
    NO_ACCOUNT("Bạn chưa có tài khoản ở đây, hãy nhờ quản trị hệ thống mở"),
    NAME_TAKEN("Tên của bạn trùng với một tài khoản đã có. Nếu đó là của bạn thì đăng nhập bằng mật khẩu "
            + "rồi nối hai tài khoản với nhau"),
    BAD_NAME("Máy chủ danh tính không cho biết tên nào dùng làm tên đăng nhập được"),
    DISABLED("Tài khoản này đang bị khóa, hãy hỏi quản trị hệ thống"),
    USED("Tài khoản công ty này đã nối với một tài khoản khác"),
    ALREADY_LINKED("Tài khoản của bạn đã nối với một tài khoản công ty, hãy bỏ nối trước");

    private final String message;

    Reason(String message) {
        this.message = message;
    }
}
```

- **Dòng 9.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 18.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 21.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `LoginRefusedException (tạo)`

*Ai gọi: [`IdentityLinker.account`](dich-vu.md#identitylinkeraccount), [`IdentityLinker.open`](dich-vu.md#identitylinkeropen), [`IdentityLinker.link`](dich-vu.md#identitylinkerlink).*

```java 27
public LoginRefusedException(Reason reason) {
    super(ErrorCode.ACCESS_DENIED, reason.message);
    this.reason = reason;
}
```

### `LoginRefusedException.reason`

```java 25
public final Reason reason;
```

- **Dòng 25.** `final Reason reason;`: Giao diện nhận tên lý do (`no_account`), nhật ký và API nhận câu tiếng Việt.

## `Member.java`

*Dòng của bảng SQL, 22 dòng, `auth/domain/Member.java`.*

Một tài khoản có mặt trong một không gian.

- `admin`: quản trị không gian: làm được mọi việc với mọi đồ thị trong đó, và giao quyền cho người khác

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Set` (tập hợp không trùng).

### Khai báo

```java 13
@Table
public record Member(
        @Id Long id,
        String space,
        long accountId,
        boolean admin,
        @MappedCollection(idColumn = "member_id") Set<MemberRole> roles) {
```

- **Dòng 13.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `member`.
- **Dòng 15.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 19.** Spring Data JDBC tự đọc và ghi bảng con `member_role` cùng với dòng cha. [`@MappedCollection`](../annotation.md#mappedcollection) Các phần tử nằm ở bảng con, cột `member_id` chỉ về dòng này.

### `Member.MemberRole`

Một vai trò mà thành viên này được giao.

```java 21
public record MemberRole(long roleId) {}
```

## `Role.java`

*Dòng của bảng SQL, 18 dòng, `auth/domain/Role.java`.*

Vai trò trong một không gian: một nhóm quyền đặt tên sẵn để giao cho nhiều người.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Grant`](hop-dong.md#grantjava).

### Khai báo

```java 12
@Table
public record Role(
        @Id Long id,
        String space,
        String name,
        String description,
        @MappedCollection(idColumn = "role_id") Set<Grant> grants) {}
```

- **Dòng 12.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `role`.
- **Dòng 14.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 18.** `@MappedCollection(idColumn = "role_id") Set<Grant> grants`: Một vai trò có nhiều dòng quyền. Lưu vai trò là thay cả bộ dòng quyền. [`@MappedCollection`](../annotation.md#mappedcollection) Các phần tử nằm ở bảng con, cột `role_id` chỉ về dòng này.

## `AccountRepository.java`

*Repository, 36 dòng, `auth/persistence/AccountRepository.java`.*

Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng.

Đọc ghi bảng `account`. Có hai cách đọc một tài khoản: `asked` để xét quyền, nhớ lại trong suốt một yêu cầu; và `hold` khi sắp sửa, giữ dòng đó lại để không ai khác sửa cùng lúc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Account`](#accountjava), [`RequestCache`](../web/http.md#requestcachejava).

### Khai báo

```java 11
public interface AccountRepository extends ListCrudRepository<Account, Long> {
    Optional<Account> findByUsername(String username);
```

- **Dòng 11.** `extends`: `ListCrudRepository<Account, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `findByUsername`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from account where username = :username`. Ai gọi: [`AccountService.exists`](dich-vu.md#accountserviceexists), [`AccountService.find`](dich-vu.md#accountservicefind), [`MemberService.account`](dich-vu.md#memberserviceaccount), [`AccountRepository.asked`](#accountrepositoryasked).

### `AccountRepository.asked`

Để xét quyền: trong một yêu cầu thì chỉ hỏi SQL một lần. Sắp sửa tài khoản thì phải dùng `hold`.

*Ai gọi: [`AccountService.stillValid`](dich-vu.md#accountservicestillvalid), [`PermissionEvaluator.me`](dich-vu.md#permissionevaluatorme).*

```java 15
default Optional<Account> asked(String username) {
    return RequestCache.get("account " + username, () -> findByUsername(username));
}
```

- **Dòng 16.** Một yêu cầu web xét quyền nhiều lần. Lần đầu hỏi SQL, các lần sau lấy lại câu trả lời cũ. Hết yêu cầu thì quên. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AccountRepository.findAllByOrderByUsername`

```java 19
List<Account> findAllByOrderByUsername();
```

### `AccountRepository.hold`

```java 25
@Query("select * from account where username = :username for update")
Optional<Account> hold(String username);
```

- **Dòng 25.** `where username = :username for update`: SQL khóa dòng này tới hết giao dịch. Người thứ hai muốn sửa phải đợi, rồi đọc được bản mới nhất. [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:username` lấy từ tham số cùng tên.

### `AccountRepository.taken`

```java 28
@Query("select count(*) > 0 from account where lower(username) = lower(:username)")
boolean taken(String username);
```

- **Dòng 28.** `lower(username) = lower(:username)`: `An` và `an` coi như trùng, để không ai lập tài khoản giả gần giống. [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

### `AccountRepository.lockSuperAdmins`

```java 34
@Query("select id from account where super_admin and not disabled for update")
List<Long> lockSuperAdmins();
```

- **Dòng 34.** `where super_admin and not disabled for update`: Khóa mọi quản trị viên cùng lúc. Xem [`AccountService.checkOthers`](dich-vu.md#accountservicecheckothers). [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. Câu SQL cố định, không có tham số.

## `AllowedAddressRepository.java`

*Repository, 12 dòng, `auth/persistence/AllowedAddressRepository.java`.*

Các địa chỉ máy được phép gọi vào, khi hệ thống bật danh sách này.

Đọc ghi bảng các địa chỉ mạng được phép vào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`AllowedAddress`](#allowedaddressjava).

### Khai báo

```java 8
public interface AllowedAddressRepository extends ListCrudRepository<AllowedAddress, Long> {
    List<AllowedAddress> findAllByOrderById();

    boolean existsByAddress(String address);
}
```

- **Dòng 8.** `extends`: `ListCrudRepository<AllowedAddress, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 9.** `findAllByOrderById`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from allowed_address order by id`. Ai gọi: [`AddressService.list`](dich-vu.md#addressservicelist).
- **Dòng 11.** `existsByAddress`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select … (có dòng nào không) from allowed_address where address = :address`. Ai gọi: [`AddressService.add`](dich-vu.md#addressserviceadd).

## `IdentityRepository.java`

*Repository, 12 dòng, `auth/persistence/IdentityRepository.java`.*

Tài khoản nào ở đây ứng với người nào trên máy chủ danh tính của công ty.

Đọc ghi bảng `account_identity`: tài khoản nào ứng với người nào ở máy chủ danh tính.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Identity`](#identityjava).

### Khai báo

```java 8
public interface IdentityRepository extends ListCrudRepository<Identity, Long> {
    Optional<Identity> findByAccountId(long accountId);

    Optional<Identity> findByIssuerAndSubject(String issuer, String subject);
}
```

- **Dòng 8.** `extends`: `ListCrudRepository<Identity, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 9.** `findByAccountId`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from identity where account_id = :accountId`. Ai gọi: [`IdentityLinker.of`](dich-vu.md#identitylinkerof), [`IdentityLinker.link`](dich-vu.md#identitylinkerlink).
- **Dòng 11.** `findByIssuerAndSubject`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from identity where issuer = :issuer and subject = :subject`. Ai gọi: [`IdentityLinker.known`](dich-vu.md#identitylinkerknown), [`IdentityLinker.link`](dich-vu.md#identitylinkerlink).

## `MemberRepository.java`

*Repository, 28 dòng, `auth/persistence/MemberRepository.java`.*

Ai là thành viên của không gian nào, và được giao những vai trò gì.

Đọc ghi bảng `member`. `seats` trả lời "ai ở không gian nào" cho cả trang tài khoản bằng một câu SQL.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Member`](#memberjava).

### Khai báo

```java 12
public interface MemberRepository extends ListCrudRepository<Member, Long> {
    List<Member> findBySpace(String space);

    List<Member> findByAccountId(long accountId);
```

- **Dòng 12.** `extends`: `ListCrudRepository<Member, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findBySpace`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from member where space = :space`. Ai gọi: [`MemberService.members`](dich-vu.md#memberservicemembers).
- **Dòng 15.** `findByAccountId`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from member where account_id = :accountId`. Ai gọi: [`PermissionEvaluator.members`](dich-vu.md#permissionevaluatormembers).

### `MemberRepository.Seat`

Chỉ biết ai ở không gian nào, không đọc vai trò, nên hỏi cho cả trang tài khoản cũng chỉ là một câu SQL.

```java 18
record Seat(long accountId, String space, boolean admin) {}
```

### `MemberRepository.seats`

```java 20
@Query("select account_id, space, admin from member where account_id in (:accounts) order by space")
List<Seat> seats(Collection<Long> accounts);
```

- **Dòng 20.** `where account_id in (:accounts)`: Cả danh sách trong một câu. [`@Query`](../annotation.md#query) `:accounts` lấy từ tham số cùng tên.

### `MemberRepository.findBySpaceAndAccountId`

```java 23
Optional<Member> findBySpaceAndAccountId(String space, long accountId);
```

### `MemberRepository.deleteBySpace`

```java 25
@Modifying
@Query("delete from member where space = :space")
void deleteBySpace(String space);
```

- **Dòng 25.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 26.** [`@Query`](../annotation.md#query) `:space` lấy từ tham số cùng tên.

## `RoleRepository.java`

*Repository, 35 dòng, `auth/persistence/RoleRepository.java`.*

Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho.

Đọc ghi bảng `role` và `role_grant`. `grantsOf` gom quyền từ mọi vai trò của một thành viên, là câu SQL quan trọng nhất khi xét quyền.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Role`](#rolejava), [`Grant`](hop-dong.md#grantjava).

### Khai báo

```java 12
public interface RoleRepository extends ListCrudRepository<Role, Long> {
    List<Role> findBySpaceOrderByName(String space);

    Optional<Role> findByIdAndSpace(long id, String space);

    boolean existsBySpaceAndName(String space, String name);
```

- **Dòng 12.** `extends`: `ListCrudRepository<Role, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findBySpaceOrderByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from role where space = :space order by name`. Ai gọi: [`MemberService.save`](dich-vu.md#memberservicesave), [`RoleService.list`](dich-vu.md#roleservicelist).
- **Dòng 15.** `findByIdAndSpace`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from role where id = :id and space = :space`. Ai gọi: [`RoleService.find`](dich-vu.md#roleservicefind).
- **Dòng 17.** `existsBySpaceAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select … (có dòng nào không) from role where space = :space and name = :name`. Ai gọi: [`RoleService.save`](dich-vu.md#roleservicesave).

### `RoleRepository.grantsOf`

*Ai gọi: [`PermissionEvaluator.in`](dich-vu.md#permissionevaluatorin).*

```java 19
@Query("""
        select g.graph, g.can_write, g.can_delete, g.can_execute, g.vertex_labels, g.edge_labels,
          g.hidden_properties
        from role_grant g
        join member_role r on r.role_id = g.role_id
        where r.member_id = :member
        """)
List<Grant> grantsOf(long member);
```

- **Dòng 19.** [`@Query`](../annotation.md#query) `:member` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 23.** `join member_role r on r.role_id = g.role_id`: Mọi dòng quyền của mọi vai trò người này có, trong một câu.

### `RoleRepository.deleteBySpace`

```java 28
@Modifying
@Query("delete from role where space = :space")
void deleteBySpace(String space);
```

- **Dòng 28.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 29.** [`@Query`](../annotation.md#query) `:space` lấy từ tham số cùng tên.

### `RoleRepository.deleteGrants`

```java 32
@Modifying
@Query("delete from role_grant where graph = :graph and role_id in (select id from role where space = :space)")
void deleteGrants(String space, String graph);
```

- **Dòng 32.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 33.** [`@Query`](../annotation.md#query) `:graph`, `:space` lấy từ tham số cùng tên.

## `TokenRepository.java`

*Repository, 20 dòng, `auth/persistence/TokenRepository.java`.*

Các mã truy cập cho chương trình khác gọi vào. Chỉ lưu bản băm nên không đọc lại được mã.

Đọc ghi bảng `api_token`. Tìm token bằng mã băm, vì token thật không được lưu ở đâu cả.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`ApiToken`](#apitokenjava).

### Khai báo

```java 12
public interface TokenRepository extends ListCrudRepository<ApiToken, Long> {
    Optional<ApiToken> findByHash(String hash);

    List<ApiToken> findByAccountIdOrderByIdDesc(long accountId);

    @Modifying
    @Query("update api_token set last_used = :now where id = :id")
    void used(long id, LocalDateTime now);
}
```

- **Dòng 12.** `extends`: `ListCrudRepository<ApiToken, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findByHash`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from api_token where hash = :hash`. Ai gọi: [`TokenService.owner`](dich-vu.md#tokenserviceowner).
- **Dòng 15.** `findByAccountIdOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from api_token where account_id = :accountId order by id desc`. Ai gọi: [`TokenService.list`](dich-vu.md#tokenservicelist).
- **Dòng 17.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 18.** `update api_token set last_used = :now where id = :id`: Chỉ sửa một cột, không đọc cả dòng lên. [`@Query`](../annotation.md#query) `:now`, `:id` lấy từ tham số cùng tên.
- **Dòng 19.** `used`. Ai gọi: [`TokenService.owner`](dich-vu.md#tokenserviceowner).

## `auth/integration/package-info.java`

Đăng nhập bằng tài khoản công ty theo chuẩn OpenID Connect, và nhận JWT của chương trình khác.

## `CompanyLogin.java`

*Bean, 226 dòng, `auth/integration/CompanyLogin.java`.*

Đăng nhập nhờ máy chủ danh tính của công ty, theo luồng Authorization Code có PKCE của OpenID Connect. Spring Security lo phần giao thức; ở đây chỉ đổi người đã được xác nhận thành một tài khoản, rồi mở phiên y như khi đăng nhập bằng mật khẩu. Vì vậy quyền, khóa tài khoản và nhật ký chỉ có một kiểu. Mã truy cập mà máy chủ danh tính cấp thì không giữ lại.

**OpenID Connect** (OIDC) là cách "đăng nhập bằng tài khoản Google / Microsoft / công ty". Đường đi:

```text
Trình duyệt          Máy chủ này              Máy chủ danh tính (Keycloak, Entra…)
    │── bấm nút ──────────►│
    │◄─ chuyển hướng ──────│
    │── gõ mật khẩu công ty ───────────────────────►│
    │◄─ quay về kèm một mã dùng một lần ────────────│
    │── đưa mã ───────────►│── đổi mã lấy danh tính ►│
    │                      │◄─ "đây là An, số 7f3a" ─│
    │◄─ mở phiên ──────────│
```

Máy chủ này không bao giờ thấy mật khẩu công ty.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- Spring MVC: `HttpStatus` (mã trả lời như 404).
- Spring Security: `ObjectPostProcessor` (chỉnh đối tượng Spring Security vừa tạo), `HttpSecurity` (khai luật bảo mật cho HTTP), `Authentication` (người đang gọi là ai), `AuthenticationException` (đăng nhập không thành), `NullSecurityContextRepository` (không nhớ gì, mỗi yêu cầu tự chứng minh).
- Đăng nhập công ty (OIDC): `OAuth2AuthorizedClient` (thẻ truy cập đã nhận từ máy chủ định danh), `ClientRegistration` (thông tin ứng dụng này ở máy chủ định danh), `ClientRegistrations` (tự lấy thông tin đó từ địa chỉ của máy chủ), `InMemoryClientRegistrationRepository` (giữ sẵn trong bộ nhớ), `SupplierClientRegistrationRepository` (chỉ lấy khi cần lần đầu), `OAuth2AuthorizationRequestRedirectFilter` (đưa người dùng sang trang công ty), `OAuth2AuthorizedClientRepository` (nhớ thẻ truy cập), `OAuth2LoginAuthenticationFilter` (nhận người dùng quay về), `OidcUser` (người dùng do máy chủ định danh xác nhận).
- Thẻ JWT: `BadJwtException` (thẻ sai hoặc hết hạn), `Jwt` (thẻ đã đọc), `JwtClaimValidator` (kiểm một mục trong thẻ), `JwtDecoder` (đọc và kiểm chữ ký thẻ), `JwtDecoderInitializationException` (chưa lấy được khóa để kiểm), `JwtDecoders` (tạo bộ đọc từ địa chỉ máy chủ), `JwtException` (mọi lỗi về thẻ), `JwtIssuerValidator` (thẻ có đúng do máy chủ đó cấp không), `JwtTypeValidator` (kiểm loại thẻ), `JwtValidators` (các phép kiểm có sẵn), `NimbusJwtDecoder` (bộ đọc thẻ mặc định), `SupplierJwtDecoder` (chỉ tạo bộ đọc khi cần lần đầu).

**Dùng của dự án:** [`IdentityLinker`](dich-vu.md#identitylinkerjava), [`OidcSettings`](dich-vu.md#oidcsettingsjava), [`SessionService`](dich-vu.md#sessionservicejava), [`Account`](#accountjava), [`ExternalUser`](#externaluserjava), [`LoginRefusedException`](#loginrefusedexceptionjava), [`ExternalSignIn`](hop-dong.md#externalsigninjava), [`ExternalLogin`](api-va-bao-ve.md#externalloginjava), [`ApiPaths`](../web/http.md#apipathsjava), [`ErrorStatus`](../web/http.md#errorstatusjava).

### Khai báo

```java 60
@Component
@ConditionalOnBooleanProperty("graph.oidc.enabled")
public class CompanyLogin implements ExternalLogin {
    public static final String ROOT = ApiPaths.ROOT + "/auth/oidc";
    private static final Logger LOG = LoggerFactory.getLogger(CompanyLogin.class);
    private static final String ID = "company";

    private final OidcSettings settings;
    private final IdentityLinker identityLinker;
    private final PendingLogins pending;
    private final SessionService sessions;
    private final ApplicationEventPublisher events;
    /**
     * Địa chỉ và khóa của máy chủ danh tính chỉ được đọc khi cần tới, nên nó đang tắt thì máy chủ này vẫn khởi động
     * được.
     */
    private final JwtDecoder tokens = new SupplierJwtDecoder(this::decoder);

    CompanyLogin(
            OidcSettings settings,
            IdentityLinker identityLinker,
            PendingLogins pending,
            SessionService sessions,
            ApplicationEventPublisher events) {
        this.settings = settings;
        this.identityLinker = identityLinker;
        this.pending = pending;
        this.sessions = sessions;
        this.events = events;
    }
```

- **Dòng 60.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 61.** `@ConditionalOnBooleanProperty("graph.oidc.enabled")`: Không bật thì bean này không tồn tại, mọi đường vào kiểu này cũng không có. [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.oidc.enabled=true`.
- **Dòng 62.** `implements`: [`ExternalLogin`](api-va-bao-ve.md#externalloginjava) (Cách đăng nhập nhờ một máy chủ danh tính bên ngoài).
- **Dòng 64.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 67.** `settings`: [`OidcSettings`](dich-vu.md#oidcsettingsjava). Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google…
- **Dòng 68.** `identityLinker`: [`IdentityLinker`](dich-vu.md#identitylinkerjava). Người bên ngoài ứng với tài khoản nào ở đây.
- **Dòng 69.** `pending`: [`PendingLogins`](#pendingloginsjava). Những lần đăng nhập đang dở: trình duyệt đã sang máy chủ danh tính và chưa quay về.
- **Dòng 70.** `sessions`: [`SessionService`](dich-vu.md#sessionservicejava). Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết.
- **Dòng 71.** `events`: phát sự kiện cho ai đang nghe.
- **Dòng 76.** `new SupplierJwtDecoder(this::decoder)`: Chỉ gọi `decoder()` ở lần dùng đầu tiên. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 78.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `CompanyLogin.addTo`

*Làm theo lời hứa của [`ExternalLogin.addTo`](api-va-bao-ve.md#externalloginjava). Ai gọi: [`SecurityConfig.security`](api-va-bao-ve.md#securityconfigsecurity).*

```java 91
@Override
public void addTo(HttpSecurity http) throws Exception {
    http.oauth2Login(login -> login.loginPage("/login")
            .clientRegistrationRepository(new SupplierClientRegistrationRepository(
                    () -> new InMemoryClientRegistrationRepository(registration())))
            .authorizedClientRepository(new KeepNothing())
            .authorizationEndpoint(
                    leaving -> leaving.baseUri(ROOT + "/start").authorizationRequestRepository(pending))
            .redirectionEndpoint(coming -> coming.baseUri(ROOT + "/callback/*"))
            .successHandler(this::succeeded)
            .failureHandler(this::failed)
            .withObjectPostProcessor(new ObjectPostProcessor<OAuth2LoginAuthenticationFilter>() {
                @Override
                public <F extends OAuth2LoginAuthenticationFilter> F postProcess(F filter) {
                    // Bộ lọc này chỉ xác nhận người. Để nó tự mở phiên thì phiên đang có của người muốn nối tài
                    // khoản bị thay mất.
                    filter.setSecurityContextRepository(new NullSecurityContextRepository());
                    return filter;
                }
            })
            .withObjectPostProcessor(new ObjectPostProcessor<OAuth2AuthorizationRequestRedirectFilter>() {
                @Override
                public <F extends OAuth2AuthorizationRequestRedirectFilter> F postProcess(F filter) {
                    filter.setAuthenticationFailureHandler(CompanyLogin.this::failed);
                    return filter;
                }
            }));
}
```

- **Dòng 91.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 93.** `.loginPage("/login")`: Trang đăng nhập là của giao diện, không dùng trang Spring tự sinh.
- **Dòng 96.** `.authorizedClientRepository(new KeepNothing())`: Không cất mã truy cập nhận được, vì không gọi gì thay người dùng.
- **Dòng 107.** Không cho Spring tự mở phiên. [`CompanyLogin.succeeded`](#companyloginsucceeded) còn phải xem đây là đăng nhập hay nối tài khoản.

### `CompanyLogin.registration`

*Ai gọi: [`CompanyLogin.addTo`](#companyloginaddto).*

```java 120
private ClientRegistration registration() {
    String home = settings.publicUrl().isBlank()
            ? "{baseUrl}"
            : settings.publicUrl().replaceAll("/+$", "");
    return ClientRegistrations.fromOidcIssuerLocation(settings.issuer())
            .registrationId(ID)
            .clientId(settings.clientId())
            .clientSecret(settings.clientSecret())
            .scope("openid", "profile", "email")
            .redirectUri(home + ROOT + "/callback/" + ID)
            .clientSettings(ClientRegistration.ClientSettings.builder()
                    .requireProofKey(true)
                    .build())
            .build();
}
```

- **Dòng 121.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 122.** `"{baseUrl}"`: Spring tự thay bằng địa chỉ người dùng đang vào. Đứng sau proxy thì nên khai `GRAPH_PUBLIC_URL`.
- **Dòng 123.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 131.** `.requireProofKey(true)`: PKCE: kẻ trộm được mã dùng một lần cũng không đổi được, vì thiếu chuỗi bí mật đã gửi lúc đầu.

### `CompanyLogin.succeeded`

*Ai gọi: [`CompanyLogin.addTo`](#companyloginaddto).*

```java 136
private void succeeded(HttpServletRequest request, HttpServletResponse response, Authentication user)
        throws IOException {
    OidcUser person = (OidcUser) user.getPrincipal();
    ExternalUser who = new ExternalUser(settings.issuer(), person.getSubject(), person.getClaims());
    String link = PendingLogins.link(request);
    try {
        if (link == null) {
            Account account = identityLinker.account(who);
            sessions.open(account, request, response);
            done(account.username(), "Đăng nhập bằng tài khoản công ty", request, HttpStatus.OK);
            response.sendRedirect("/login?company=ok");
        } else if (link.isEmpty()) {
            response.sendRedirect("/login?company=session_expired");
        } else {
            identityLinker.link(link, who);
            done(link, "Nối tài khoản công ty", request, HttpStatus.OK);
            response.sendRedirect("/profile?company=linked");
        }
    } catch (LoginRefusedException e) {
        String name = link == null || link.isEmpty() ? who.text(settings.usernameClaim()) : link;
        done(
                name,
                link == null ? "Đăng nhập bằng tài khoản công ty" : "Nối tài khoản công ty",
                request,
                ErrorStatus.of(e.code()));
        response.sendRedirect((link == null ? "/login" : "/profile") + "?company="
                + e.reason.name().toLowerCase(Locale.ROOT));
    }
}
```

- **Dòng 139.** `person.getSubject()`: Số hiệu cố định của người đó. Tên và email đổi được, số này thì không.
- **Dòng 140.** [`PendingLogins.link`](#pendingloginslink): Lần này là để nối vào tài khoản nào: null là đăng nhập bình thường, rỗng là muốn nối mà phiên đã hết.
- **Dòng 142.** `if (link == null) {`: Ba trường hợp: `null` là đăng nhập, rỗng là muốn nối nhưng phiên đã hết, còn lại là tên tài khoản cần nối.
- **Dòng 143.** [`IdentityLinker.account`](dich-vu.md#identitylinkeraccount): Tài khoản của người này.
- **Dòng 146.** `response.sendRedirect("/login?company=ok");`: Trang đăng nhập đọc chữ `ok` rồi đi tiếp vào trong.
- **Dòng 154.** `} catch (LoginRefusedException e) {`: Người thật nhưng chưa được vào. Lý do được gửi về giao diện bằng một từ, để giao diện dịch. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 162.** `toLowerCase` của `String`: đổi về chữ thường.

### `CompanyLogin.failed`

*Ai gọi: [`CompanyLogin.addTo`](#companyloginaddto).*

```java 166
private void failed(HttpServletRequest request, HttpServletResponse response, AuthenticationException error)
        throws IOException {
    LOG.warn("Đăng nhập bằng tài khoản công ty không thành: {}", error.getMessage(), error.getCause());
    done("", "Đăng nhập bằng tài khoản công ty", request, HttpStatus.UNAUTHORIZED);
    response.sendRedirect("/login?company=failed");
}
```

- **Dòng 168.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

### `CompanyLogin.done`

*Ai gọi: [`CompanyLogin.succeeded`](#companyloginsucceeded), [`CompanyLogin.failed`](#companyloginfailed).*

```java 173
private void done(String username, String what, HttpServletRequest request, HttpStatus status) {
    events.publishEvent(new ExternalSignIn(username, request.getRemoteAddr(), what, status.value()));
}
```

- **Dòng 174.** `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `CompanyLogin.owner`

Chương trình khác gọi API bằng JWT của công ty thay cho token của máy chủ này.

*Làm theo lời hứa của [`ExternalLogin.owner`](api-va-bao-ve.md#externalloginjava). Ai gọi: [`AccessFilter.owner`](api-va-bao-ve.md#accessfilterowner).*

```java 177
@Override
public String owner(String jwt) {
    Jwt token;
    try {
        token = tokens.decode(jwt);
    } catch (BadJwtException e) {
        throw unauthorized("JWT không đúng, đã hết hạn hoặc không phải cấp cho máy chủ này");
    } catch (JwtException | JwtDecoderInitializationException e) {
        LOG.warn("Không hỏi được khóa của máy chủ danh tính {}", settings.issuer(), e);
        throw unreachable("Máy chủ danh tính không trả lời nên chưa kiểm tra được JWT, hãy thử lại sau");
    }
    return identityLinker
            .account(new ExternalUser(settings.issuer(), token.getSubject(), token.getClaims()))
            .username();
}
```

- **Dòng 182.** `} catch (BadJwtException e) {`: JWT sai: lỗi của người gọi, 401.
- **Dòng 183.** [`DomainException.unauthorized`](../shared/chung.md#domainexceptionunauthorized): Chưa biết người gọi là ai.
- **Dòng 184.** Không hỏi được khóa: máy chủ danh tính đang hỏng, 502. Trả 401 ở đây thì người dùng tưởng mình sai mật khẩu.
- **Dòng 186.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.

### `CompanyLogin.decoder`

*Ai gọi: [`CompanyLogin`](#companyloginjava).*

```java 193
private JwtDecoder decoder() {
    NimbusJwtDecoder decoder = JwtDecoders.fromOidcIssuerLocation(settings.issuer());
    JwtTypeValidator type = new JwtTypeValidator("JWT", "at+jwt");
    type.setAllowEmpty(true);
    // Cùng một máy chủ danh tính cấp JWT cho nhiều ứng dụng, nên phải xem JWT này có phải cấp cho mình không.
    decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(
            new JwtIssuerValidator(settings.issuer()),
            type,
            new JwtClaimValidator<List<String>>(
                    "aud", names -> names != null && names.contains(settings.audience())),
            new JwtClaimValidator<String>("sub", subject -> subject != null && !subject.isBlank()))));
    return decoder;
}
```

- **Dòng 198.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 199.** `new JwtIssuerValidator(settings.issuer())`: Kiểm "ai cấp".
- **Dòng 201.** `new JwtClaimValidator<List<String>>(`: Kiểm "cấp cho ai". Bỏ dòng này thì JWT cấp cho ứng dụng chấm công cũng mở được đồ thị.

### `CompanyLogin.KeepNothing`

Chỉ cần biết người này là ai, không gọi gì thay họ, nên mã truy cập nhận được thì bỏ đi.

```java 208
private static final class KeepNothing implements OAuth2AuthorizedClientRepository {
```

- **Dòng 208.** `implements`: `OAuth2AuthorizedClientRepository` (nhớ thẻ truy cập).

### `CompanyLogin.KeepNothing.loadAuthorizedClient`

*Ai gọi: thư viện, qua `OAuth2AuthorizedClientRepository.loadAuthorizedClient`.*

```java 209
@Override
public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
        String registration, Authentication user, HttpServletRequest request) {
    return null;
}
```

### `CompanyLogin.KeepNothing.saveAuthorizedClient`

*Ai gọi: thư viện, qua `OAuth2AuthorizedClientRepository.saveAuthorizedClient`.*

```java 215
@Override
public void saveAuthorizedClient(
        OAuth2AuthorizedClient client,
        Authentication user,
        HttpServletRequest request,
        HttpServletResponse response) {}
```

### `CompanyLogin.KeepNothing.removeAuthorizedClient`

*Ai gọi: thư viện, qua `OAuth2AuthorizedClientRepository.removeAuthorizedClient`.*

```java 222
@Override
public void removeAuthorizedClient(
        String registration, Authentication user, HttpServletRequest request, HttpServletResponse response) {}
```

## `PendingLogins.java`

*Bean, 94 dòng, `auth/integration/PendingLogins.java`.*

Những lần đăng nhập đang dở: trình duyệt đã sang máy chủ danh tính và chưa quay về. Không cất trong phiên được, vì cookie phiên là SameSite=Strict nên trình duyệt không gửi kèm khi quay về từ trang khác. Vì vậy dùng một cookie riêng, chỉ để biết người quay về đúng là người đã đi.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `Cookie` (mẩu dữ liệu trình duyệt giữ và gửi kèm mỗi yêu cầu), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Spring MVC: `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `ResponseCookie` (cookie gửi về trình duyệt), `WebUtils` (tiện ích, như tìm cookie).
- Spring Security: `UsernamePasswordAuthenticationToken` (tên và mật khẩu vừa gõ), `Authentication` (người đang gọi là ai), `SecurityContextHolder` (lấy chỗ đó ra từ luồng hiện tại).
- Đăng nhập công ty (OIDC): `AuthorizationRequestRepository` (nhớ yêu cầu đăng nhập đang dở), `OAuth2AuthorizationRequest` (yêu cầu đăng nhập gửi đi).

### Khai báo

```java 25
@Component
class PendingLogins implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    private static final String COOKIE = "GRAPH_OIDC";
    private static final String LINK = PendingLogins.class.getName();
    private static final Duration PATIENCE = Duration.ofMinutes(10);
    private static final int MOST = 10_000;
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `AuthorizationRequestRepository<OAuth2AuthorizationRequest>` (nhớ yêu cầu đăng nhập đang dở).
- **Dòng 28.** Lấy tên lớp làm tên ô nhớ trong yêu cầu, chắc chắn không trùng với ai.
- **Dòng 29.** `PATIENCE`: một khoảng thời gian.

### `PendingLogins.Pending`

```java 32
private record Pending(OAuth2AuthorizationRequest request, String browser, String link, long since) {}
```

### `PendingLogins.loadAuthorizationRequest`

*Ai gọi: [`PendingLogins.removeAuthorizationRequest`](#pendingloginsremoveauthorizationrequest).*

```java 42
@Override
public synchronized OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
    Pending found = pending.get(String.valueOf(request.getParameter("state")));
    Cookie cookie = WebUtils.getCookie(request, COOKIE);
    boolean same = found != null && cookie != null && found.browser.equals(cookie.getValue());
    return same && System.nanoTime() - found.since < PATIENCE.toNanos() ? found.request : null;
}
```

- **Dòng 42.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 43.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 46.** `found.browser.equals(cookie.getValue())`: Người quay về phải là đúng trình duyệt đã đi. Chặn kiểu tấn công đưa đường dẫn quay về của mình cho người khác bấm.
- **Dòng 47.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.

### `PendingLogins.saveAuthorizationRequest`

*Ai gọi: thư viện, qua `AuthorizationRequestRepository.saveAuthorizationRequest`.*

```java 50
@Override
public void saveAuthorizationRequest(
        OAuth2AuthorizationRequest wanted, HttpServletRequest request, HttpServletResponse response) {
    // Mở hai thẻ cùng lúc thì dùng chung một cookie, để thẻ nào về trước cũng được.
    Cookie cookie = WebUtils.getCookie(request, COOKIE);
    String browser = cookie == null || cookie.getValue().length() != 36
            ? UUID.randomUUID().toString()
            : cookie.getValue();
    String link = Boolean.parseBoolean(request.getParameter("link")) ? signedIn() : null;
    synchronized (this) {
        pending.put(wanted.getState(), new Pending(wanted, browser, link, System.nanoTime()));
    }
    response.addHeader(
            HttpHeaders.SET_COOKIE,
            ResponseCookie.from(COOKIE, browser)
                    .path(CompanyLogin.ROOT)
                    .httpOnly(true)
                    .sameSite("Lax")
                    .secure(request.isSecure())
                    .maxAge(PATIENCE)
                    .build()
                    .toString());
}
```

- **Dòng 55.** `cookie.getValue().length() != 36`: Mã UUID dài đúng 36 ký tự. Khác thì bỏ, tạo mới.
- **Dòng 58.** [`PendingLogins.signedIn`](#pendingloginssignedin): Người đang có phiên đăng nhập, để nối tài khoản công ty vào đúng tài khoản của họ.
- **Dòng 65.** `.path(CompanyLogin.ROOT)`: Cookie này chỉ được gửi tới các địa chỉ đăng nhập công ty.
- **Dòng 67.** `.sameSite("Lax")`: `Lax` được gửi kèm khi quay về từ trang khác, `Strict` thì không.

### `PendingLogins.signedIn`

Người đang có phiên đăng nhập, để nối tài khoản công ty vào đúng tài khoản của họ.

*Ai gọi: [`PendingLogins.saveAuthorizationRequest`](#pendingloginssaveauthorizationrequest).*

```java 75
private static String signedIn() {
    Authentication user = SecurityContextHolder.getContext().getAuthentication();
    return user instanceof UsernamePasswordAuthenticationToken ? user.getName() : "";
}
```

- **Dòng 76.** `getContext` của `SecurityContextHolder`: lấy thông tin người đang gọi từ luồng hiện tại.

### `PendingLogins.removeAuthorizationRequest`

*Ai gọi: thư viện, qua `AuthorizationRequestRepository.removeAuthorizationRequest`.*

```java 80
@Override
public synchronized OAuth2AuthorizationRequest removeAuthorizationRequest(
        HttpServletRequest request, HttpServletResponse response) {
    OAuth2AuthorizationRequest found = loadAuthorizationRequest(request);
    if (found != null) {
        request.setAttribute(LINK, pending.remove(found.getState()).link);
    }
    return found;
}
```

- **Dòng 85.** `pending.remove(found.getState()).link`: Dùng một lần rồi bỏ. `setAttribute` của `ServletRequest`: gắn một giá trị vào yêu cầu, để phần xử lý sau lấy ra.

### `PendingLogins.link`

Lần này là để nối vào tài khoản nào: null là đăng nhập bình thường, rỗng là muốn nối mà phiên đã hết.

*Ai gọi: [`CompanyLogin.succeeded`](#companyloginsucceeded).*

```java 91
static String link(HttpServletRequest request) {
    return (String) request.getAttribute(LINK);
}
```

- **Dòng 92.** `getAttribute` của `ServletRequest`: lấy giá trị đã gắn vào yêu cầu.

### `PendingLogins.pending`

```java 35
private final Map<String, Pending> pending = new LinkedHashMap<>() {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Pending> eldest) {
        return size() > MOST;
    }
};
```

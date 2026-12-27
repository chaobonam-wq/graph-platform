# auth: ai là ai, và được làm gì

Mọi yêu cầu gửi tới máy chủ đều phải qua hai câu hỏi:

1. **Bạn là ai?** Tên kỹ thuật là *xác thực* (*authentication*).
2. **Bạn được làm việc này không?** Tên kỹ thuật là *phân quyền* (*authorization*).

Module này trả lời cả hai cho toàn hệ thống. Các module khác không tự kiểm quyền từ đầu, chúng hỏi ở đây.

## Vài từ cần biết trước

| Từ | Nghĩa đơn giản |
|---|---|
| **Phiên** (*session*) | Máy chủ nhớ rằng trình duyệt này đã đăng nhập. Trình duyệt chỉ giữ một mã |
| **Cookie** | Mẩu chữ trình duyệt tự gửi kèm mỗi lần gọi. Mã phiên nằm trong đó |
| **Băm** (*hash*) | Biến mật khẩu thành chuỗi không đổi ngược lại được. Chỉ so, không đọc |
| **API token** | Chìa khóa cho chương trình, thay cho tên và mật khẩu |
| **Vai trò** (*role*) | Một nhóm quyền có tên, giao cho nhiều người |
| **OIDC** | Đăng nhập nhờ máy chủ của công ty, như "Đăng nhập bằng Google" |
| **JWT** | Tờ giấy có chữ ký điện tử, do máy chủ danh tính cấp, ghi "đây là An" |
| **Filter** | Đoạn code chạy trước mọi yêu cầu |

## Bản đồ thư mục

```text
auth/
  package-info.java
  api/
    Allow.java
    CurrentUser.java
    package-info.java
    PermissionService.java
    SpaceRoleService.java
  application/
    AccountService.java
    AddressService.java
    IdentityLinker.java
    LoginGuard.java
    LoginService.java
    MemberService.java
    OidcSettings.java
    PasswordVerifier.java
    PermissionEvaluator.java
    RoleService.java
    SessionService.java
    SpaceRoles.java
    TokenService.java
  domain/
    Account.java
    AllowedAddress.java
    ApiToken.java
    ExternalUser.java
    Identity.java
    LoginRefusedException.java
    Member.java
    Role.java
  event/
    AccountDeleted.java
    ExternalSignIn.java
    package-info.java
  integration/
    CompanyLogin.java
    package-info.java
    PendingLogins.java
  model/
    Access.java
    Grant.java
    package-info.java
    SpaceAccess.java
  persistence/
    AccountRepository.java
    AllowedAddressRepository.java
    IdentityRepository.java
    MemberRepository.java
    RoleRepository.java
    TokenRepository.java
  security/
    AccessFilter.java
    ExternalLogin.java
    SecurityConfig.java
  web/
    AccountController.java
    AccountViews.java
    AddressController.java
    LinkController.java
    LoginController.java
    MemberController.java
    ProfileController.java
    RoleController.java
    TokenController.java
```

| Thư mục | Câu hỏi nó trả lời |
|---|---|
| `api` | Module khác hỏi quyền bằng cách nào? |
| `model` | Tài khoản, dòng quyền, kết quả xét quyền trông ra sao? |
| `event` | Báo gì cho module khác? |
| `web` | Có những địa chỉ API nào: đăng nhập, hồ sơ của mình, tài khoản, vai trò, thành viên, token, địa chỉ mạng |
| `application` | Từng việc được làm theo thứ tự nào? Mỗi việc một lớp: [`LoginService`](auth/dich-vu.md#loginservicejava), [`AccountService`](auth/dich-vu.md#accountservicejava), [`MemberService`](auth/dich-vu.md#memberservicejava)… [`PermissionEvaluator`](auth/dich-vu.md#permissionevaluatorjava) từ các vai trò tính ra được làm gì |
| `domain` | Tài khoản, vai trò, thành viên, token trông ra sao, luật của chúng là gì? |
| `persistence` | Đọc ghi bảng SQL nào? |
| `integration` | Đăng nhập bằng tài khoản công ty: hỏi máy chủ của công ty thế nào? |
| `security` | Lớp canh cửa đứng trước mọi địa chỉ |

## Một yêu cầu đi qua mấy lớp cửa

An bấm mở đồ thị `ban_hang`:

```text
GET /api/v1.3/graphspaces/DEFAULT/graphs/ban_hang/…      cookie: GRAPH_SESSION=…
   ▼
AccessFilter        mạng này được vào không?  → phiên này còn đúng con dấu không?
   ▼
SecurityConfig      địa chỉ /api/** thì phải đăng nhập
   ▼
@Allow.GraphReader  An có được xem đồ thị ban_hang không?     → 403 nếu không
   ▼
Controller
   ▼
graphdata           An được xem loại "khach", không được xem loại "luong"
```

Lớp cuối là quan trọng nhất: hai người cùng chạy một câu Cypher có thể nhận hai kết quả khác nhau.

## Quyền được tính ra sao

```text
Tài khoản An
   └─ là thành viên của không gian DEFAULT
         └─ có hai vai trò
               ├─ "Người xem"        đồ thị *        xem, chạy câu
               └─ "Kế toán"          đồ thị ban_hang xem, ghi loại hoa_don; giấu thuộc tính luong
```

Ba luật, nhớ được là hiểu hết module:

1. **Chỉ cộng, không trừ.** Có một dòng cho phép là được. Không có dòng "cấm".
2. **Có dòng là được xem.** Ghi, xóa, chạy câu thì phải bật thêm.
3. **`null` là mọi loại, kể cả loại chưa có.** Danh sách `[khach, hoa_don]` thì chỉ đúng hai loại đó.

Thuộc tính bị giấu cũng theo luật 1: chỉ cần một vai trò cho xem thì được xem.

## Bốn bậc người dùng

| Bậc | Làm được gì |
|---|---|
| Quản trị hệ thống | Mọi thứ |
| Quản trị không gian | Mọi thứ trong một không gian, giao quyền cho người khác |
| Thành viên | Đúng những gì vai trò cho |
| Người ngoài | Không thấy không gian đó tồn tại |

## Ba cách chứng minh "tôi là An"

| Cách | Dành cho | Lớp |
|---|---|---|
| Tên và mật khẩu | Người dùng trình duyệt | [`LoginService`](auth/dich-vu.md#loginservicejava) |
| API token `gp_…` | Chương trình | [`TokenService`](auth/dich-vu.md#tokenservicejava) |
| Tài khoản công ty (OIDC) | Người của công ty, và chương trình cầm JWT | [`CompanyLogin`](auth/luat-va-bang.md#companyloginjava) |

Token không làm được hai việc: đổi mật khẩu và tạo token mới. Kẻ trộm được token cũng không tự nối dài quyền của mình.

## Thu hồi là mất ngay

Nhiều hệ thống nhét quyền vào phiên lúc đăng nhập, thu hồi quyền thì phải đợi người đó đăng nhập lại. Ở đây quyền được **đọc lại từ SQL ở mỗi yêu cầu**, trong một yêu cầu chỉ đọc một lần (xem [`RequestCache`](web/http.md#requestcachejava)).

Đổi mật khẩu cũng vậy. Mỗi tài khoản có một **con dấu** (`stamp`), phiên giữ một bản chép. Đổi mật khẩu thì con dấu đổi, mọi phiên mang dấu cũ bị đuổi ra ở yêu cầu kế tiếp.

## Các kiểu tấn công đã nghĩ tới

| Kiểu | Cách chặn | Ở đâu |
|---|---|---|
| Thử mật khẩu liên tục | Sai năm lần liền thì nghỉ một phút | [`LoginGuard`](auth/dich-vu.md#loginguardjava) |
| Dò xem tên nào có thật | Sai tên hay sai mật khẩu đều báo như nhau | [`PasswordVerifier`](auth/dich-vu.md#passwordverifierjava) |
| Trộm cơ sở dữ liệu | Mật khẩu và token chỉ có bản băm | [`AccountService`](auth/dich-vu.md#accountservicejava), [`TokenService`](auth/dich-vu.md#tokenservicejava) |
| Đưa sẵn mã phiên cho nạn nhân | Đăng nhập xong thì đổi mã phiên | [`SessionService.open`](auth/dich-vu.md#sessionserviceopen) |
| Trang khác lén gửi yêu cầu | Cookie `SameSite=Strict` | `application.properties` |
| Đặt tên `admin` ở máy chủ danh tính | Không bao giờ tự nối theo tên | [`IdentityLinker.open`](auth/dich-vu.md#identitylinkeropen) |
| Đồ thị trùng tên được tạo lại | Xóa đồ thị là xóa quyền cấp riêng | [`SpaceRoles.graphDeleted`](auth/dich-vu.md#spacerolesgraphdeleted) |
| Quên dán nhãn quyền lên địa chỉ mới | Kiểm thử `AllowTest` báo hỏng | `auth/AllowTest` |

## Việc chạy trên luồng khác

Danh tính gắn với luồng đang chạy. Bắt đầu một việc ở luồng khác thì phải mang theo:

```java
pool.submit(CurrentUser.carry(() -> graphs.read(...)));   // vẫn là An
CurrentUser.asSystem(() -> { ... });                      // việc của máy chủ
CurrentUser.as("an", () -> { ... });                      // tác vụ An gửi từ tối qua
```

Quên thì gặp lỗi "Không rõ việc này là của ai". Thấy lỗi này là biết phải sửa ở đâu.

## Bảng trong cơ sở dữ liệu

| Bảng | Chứa gì |
|---|---|
| `account` | Tài khoản, mật khẩu đã băm, con dấu |
| `member`, `member_role` | Ai ở không gian nào, có vai trò nào |
| `role`, `role_grant` | Vai trò và từng dòng quyền |
| `api_token` | Token đã băm |
| `allowed_address` | Mạng được phép |
| `account_identity` | Tài khoản này là ai ở máy chủ danh tính |

Các bảng tên `compat_…` từng có ở `V7` đã bị bỏ ở `V11`.

## Cấu hình

| Khóa trong `application.properties` | Nghĩa |
|---|---|
| `graph.admin-password` | Mật khẩu cho tài khoản `admin` đầu tiên. Đặt bằng `GRAPH_ADMIN_PASSWORD`. Để trống thì tự sinh và in ra nhật ký một lần |
| `graph.shortest-password` | Mật khẩu ngắn nhất, mặc định 8 ký tự |
| `server.servlet.session.timeout` | Không đụng tới bao lâu thì hết phiên, mặc định 30 phút |
| `graph.oidc.…` | Đăng nhập bằng tài khoản công ty, xem [`OidcSettings`](auth/dich-vu.md#oidcsettingsjava) |

## Muốn sửa thì đụng vào đâu

| Muốn | Làm |
|---|---|
| Thêm một địa chỉ API | Dán đúng một nhãn [`Allow`](auth/hop-dong.md#allowjava). Thay đổi dữ liệu thì dán thêm [`@Audit`](annotation.md#audit) |
| Thêm một mức quyền mới | Thêm nhãn trong [`Allow`](auth/hop-dong.md#allowjava), thêm hàm cùng ý trong [`PermissionEvaluator`](auth/dich-vu.md#permissionevaluatorjava) |
| Thêm một quyền trong vai trò, ví dụ "xuất file" | Thêm cột bằng file Flyway mới, sửa [`Grant`](auth/hop-dong.md#grantjava), [`Access`](auth/hop-dong.md#accessjava), rồi giao diện |
| Đăng nhập bằng LDAP | Viết lớp cài [`ExternalLogin`](auth/api-va-bao-ve.md#externalloginjava) |
| Đổi luật đặt mật khẩu | [`AccountService.checkPassword`](auth/dich-vu.md#accountservicecheckpassword) |
| Đổi số lần được sai | Hằng số ở [`LoginGuard`](auth/dich-vu.md#loginguardjava) |

## Chỗ còn yếu, biết để không ngạc nhiên

- Số lần đăng nhập sai nằm trong bộ nhớ, khởi động lại là quên.
- Đứng sau một proxy mà chưa khai `server.forward-headers-strategy` thì máy chủ thấy mọi người cùng một địa chỉ, là địa chỉ của proxy. Khi đó danh sách mạng được phép không phân biệt được ai, và cookie phiên không có cờ `Secure`.
- Người có tên hiển thị dài hơn 48 ký tự ở máy chủ danh tính thì lần đăng nhập đầu tiên bị lỗi, vì tên hiển thị ở đây tối đa 48.
- Phần OIDC được kiểm bằng một máy chủ danh tính giả, chưa thử với Keycloak hay Microsoft Entra thật.

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `auth/AllowTest` | Mọi địa chỉ có đúng một nhãn quyền |
| `AccountApiTest` | Tài khoản, phiên, token, địa chỉ mạng |
| `PermissionTest` | Ai được làm gì, đi từ ngoài vào |
| `RequestCostTest` | Mỗi yêu cầu hỏi SQL bao nhiêu lần, đổi quyền có tác dụng ngay |
| `auth/integration/CompanyLoginTest` | Đăng nhập công ty, nối tài khoản, JWT |
| `auth/integration/UnreachableTest` | Máy chủ danh tính đang tắt |
| `auth/application/RoleMigrationTest` | Vai trò cũ sau khi nâng cấp |

## Mã nguồn từng dòng

- [Hợp đồng, kiểu dữ liệu và sự kiện](auth/hop-dong.md): 13 file, thư mục `auth`, `auth/api`, `auth/model`, `auth/event`.
- [API và lớp bảo vệ](auth/api-va-bao-ve.md): 12 file, thư mục `auth/web`, `auth/security`.
- [Dịch vụ: đăng nhập, xét quyền, tài khoản](auth/dich-vu.md): 13 file, thư mục `auth/application`.
- [Luật, bảng SQL và máy chủ của công ty](auth/luat-va-bang.md): 17 file, thư mục `auth/domain`, `auth/persistence`, `auth/integration`.

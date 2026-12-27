# Dịch vụ: đăng nhập, xét quyền, tài khoản

Thuộc module [`auth`](../auth.md).

Trang này có 13 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AccountService.java`](#accountservicejava) | Service | Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập. |
| [`AddressService.java`](#addressservicejava) | Service | Những địa chỉ mạng được phép gọi máy chủ. |
| [`IdentityLinker.java`](#identitylinkerjava) | Service | Người bên ngoài ứng với tài khoản nào ở đây. |
| [`LoginGuard.java`](#loginguardjava) | Bean | Tạm khóa một tên khi đăng nhập sai nhiều lần liền, để không dò được mật khẩu. |
| [`LoginService.java`](#loginservicejava) | Service | Đăng nhập bằng tên và mật khẩu, và cho biết người đã đăng nhập được dùng những gì. |
| [`MemberService.java`](#memberservicejava) | Service | Thành viên và vai trò của từng không gian. |
| [`OidcSettings.java`](#oidcsettingsjava) | Nhóm cài đặt | Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google… |
| [`PasswordVerifier.java`](#passwordverifierjava) | Bean | Kiểm tra tên và mật khẩu người dùng nhập ở màn hình đăng nhập. |
| [`PermissionEvaluator.java`](#permissionevaluatorjava) | Service | Người hiện tại được làm gì. |
| [`RoleService.java`](#roleservicejava) | Service | Các vai trò mà quản trị không gian tự đặt ra. |
| [`SessionService.java`](#sessionservicejava) | Bean | Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết. |
| [`SpaceRoles.java`](#spacerolesjava) | Service | Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. |
| [`TokenService.java`](#tokenservicejava) | Service | API token của từng người. |

## `AccountService.java`

*Service, 276 dòng, `auth/application/AccountService.java`.*

Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.

Mọi việc với tài khoản: tạo một hoặc nhiều tài khoản, sửa, khóa, đổi mật khẩu, xóa, gợi ý tên khi giao quyền. Lần đầu máy chủ chạy, lớp này tạo tài khoản quản trị. Nó cũng thực hiện `UserDetailsService`, tức là chỗ Spring Security hỏi "người này là ai".

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Bảo mật: `SecureRandom` (số ngẫu nhiên không đoán được).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng), `UUID` (mã ngẫu nhiên không trùng).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- Spring Security: `User` (người dùng kiểu có sẵn), `UserDetails` (thông tin cần để kiểm mật khẩu), `UserDetailsService` (tìm người dùng theo tên), `UsernameNotFoundException` (không có tên này), `PasswordEncoder` (băm mật khẩu và so lại).

**Dùng của dự án:** [`CurrentUser`](hop-dong.md#currentuserjava), [`Account`](luat-va-bang.md#accountjava), [`AccountDeleted`](hop-dong.md#accountdeletedjava), [`AccountRepository`](luat-va-bang.md#accountrepositoryjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`Names`](../shared/chung.md#namesjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 39
@Service
public class AccountService implements UserDetailsService {
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);
    private static final int MOST_AT_ONCE = 200;
    private static final int SUGGESTIONS = 20;
```

- **Dòng 39.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 40.** `implements UserDetailsService`: Hợp đồng của Spring Security: "cho tôi tên, tôi đưa lại mật khẩu đã băm". Nhờ vậy Spring tự so mật khẩu được.
- **Dòng 41.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 61.** `accounts`: [`AccountRepository`](luat-va-bang.md#accountrepositoryjava). Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng.
- **Dòng 62.** `encoder`: băm mật khẩu và so lại.
- **Dòng 63.** `events`: phát sự kiện cho ai đang nghe.

### `AccountService.Name`

Đủ để nhận ra một người, không hơn.

```java 46
record Name(String username, String nickname) {}
```

- **Dòng 46.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AccountService.Form`

Những gì quản trị hệ thống nhập cho một tài khoản. Khi sửa, để null là giữ nguyên.

- `password`: khi sửa thì đây là mật khẩu mới do quản trị đặt lại

```java 53
public record Form(
        String username,
        String password,
        String nickname,
        String description,
        Boolean superAdmin,
        Boolean disabled) {}
```

### `AccountService (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 67
AccountService(
        AccountRepository accounts,
        PasswordEncoder encoder,
        ApplicationEventPublisher events,
        @Value("${graph.admin-password}") String firstPassword,
        @Value("${graph.shortest-password}") int shortest) {
    this.accounts = accounts;
    this.encoder = encoder;
    this.events = events;
    this.firstPassword = firstPassword;
    this.shortest = shortest;
}
```

- **Dòng 71.** [`@Value`](../annotation.md#value) trên `firstPassword`: Lấy cài đặt `graph.admin-password`, bắt buộc phải có, thiếu thì ứng dụng không khởi động.
- **Dòng 72.** [`@Value`](../annotation.md#value) trên `shortest`: Lấy cài đặt `graph.shortest-password`, bắt buộc phải có, thiếu thì ứng dụng không khởi động.
- **Dòng 73.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AccountService.onLeadershipTaken`

Lần chạy đầu chưa có ai thì tạo tài khoản quản trị.

*Ai gọi: Spring, khi có sự kiện.*

```java 81
@EventListener(LeadershipTaken.class)
@Transactional
void onLeadershipTaken() {
    if (accounts.count() == 0) {
        createFirstAdmin();
    }
}
```

- **Dòng 81.** `@EventListener(LeadershipTaken.class)`: Chạy khi máy này trở thành máy chính, không phải lúc khởi động. Trong cụm ba máy thì chỉ một máy được tạo. [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = LeadershipTaken`, ngay trong giao dịch của bên phát.
- **Dòng 82.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 84.** `if (accounts.count() == 0) {`: Chỉ lần đầu tiên, khi bảng còn trống. `count` của `CrudRepository`: đếm số dòng của bảng.

### `AccountService.createFirstAdmin`

*Ai gọi: [`AccountService.onLeadershipTaken`](#accountserviceonleadershiptaken).*

```java 89
private void createFirstAdmin() {
    String password = firstPassword;
    if (password.isBlank()) {
        password = randomPassword();
        LOG.warn("Đã tạo tài khoản admin, mật khẩu: {}  (chỉ hiện một lần, hãy đổi sau khi đăng nhập)", password);
    }
    accounts.save(account(new Form("admin", null, "Quản trị viên", "", true, false), encoder.encode(password)));
}
```

- **Dòng 91.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 93.** Không đặt sẵn mật khẩu kiểu `admin/admin`. Quên đổi thì cả thế giới biết. `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.
- **Dòng 95.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó. `encode` của `PasswordEncoder`: băm mật khẩu, không đổi ngược lại được.

### `AccountService.exists`

*Kiểm thử gọi thẳng: `CompanyLoginTest`.*

```java 98
public boolean exists(String username) {
    return accounts.findByUsername(username).isPresent();
}
```

- **Dòng 99.** `isPresent` của `Optional`: có giá trị không.

### `AccountService.taken`

Tên này đã có người dùng, không phân biệt chữ hoa chữ thường.

*Ai gọi: [`IdentityLinker.open`](#identitylinkeropen).*

```java 103
public boolean taken(String username) {
    return accounts.taken(username);
}
```

### `AccountService.byId`

*Ai gọi: [`IdentityLinker.known`](#identitylinkerknown).*

```java 107
public Optional<Account> byId(long id) {
    return accounts.findById(id);
}
```

- **Dòng 108.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.

### `AccountService.find`

Ném lỗi của Spring Security chứ không phải lỗi 404 của dự án, vì Spring gọi hàm này lúc đăng nhập.

*Ai gọi: [`AccountService.loadUserByUsername`](#accountserviceloaduserbyusername), [`IdentityLinker.of`](#identitylinkerof), [`IdentityLinker.link`](#identitylinkerlink), [`LoginService.context`](#loginservicecontext), [`PasswordVerifier.check`](#passwordverifiercheck), [`LoginController.status`](api-va-bao-ve.md#logincontrollerstatus) và 2 chỗ khác. Kiểm thử gọi thẳng: `CompanyLoginTest`.*

```java 111
public Account find(String username) {
    return accounts.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException(username));
}
```

- **Dòng 112.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AccountService.list`

*Ai gọi: [`AccountService.names`](#accountservicenames), [`AccountController.page`](api-va-bao-ve.md#accountcontrollerpage).*

```java 115
public List<Account> list(String query) {
    return Names.search(
            accounts.findAllByOrderByUsername(), query, account -> account.username() + " " + account.nickname());
}
```

- **Dòng 116.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.

### `AccountService.names`

Vài tài khoản có tên khớp, để chọn khi giao quyền.

*Ai gọi: [`MemberController.candidates`](api-va-bao-ve.md#membercontrollercandidates).*

```java 121
public List<Name> names(String query) {
    return list(query).stream()
            .filter(account -> !account.disabled())
            .limit(SUGGESTIONS)
            .map(account -> new Name(account.username(), account.nickname()))
            .toList();
}
```

- **Dòng 122.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 123.** `.filter(account -> !account.disabled())`: Quản trị không gian chỉ cần nhận ra người để chọn: 20 tên, không kèm gì khác. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 124.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 125.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 126.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `AccountService.stillValid`

Phiên đăng nhập từ trước có còn dùng được không: tài khoản chưa bị khóa, bị xóa hay đổi mật khẩu.

*Ai gọi: [`AccessFilter.dropOldSession`](api-va-bao-ve.md#accessfilterdropoldsession).*

```java 130
public boolean stillValid(String username, Object stamp) {
    return accounts.asked(username)
            .filter(account -> !account.disabled() && account.stamp().equals(stamp))
            .isPresent();
}
```

- **Dòng 131.** [`AccountRepository.asked`](luat-va-bang.md#accountrepositoryasked): Để xét quyền: trong một yêu cầu thì chỉ hỏi SQL một lần.
- **Dòng 132.** `account.stamp().equals(stamp)`: Con dấu trong phiên phải giống con dấu trong bảng. Đổi mật khẩu là dấu đổi, mọi phiên cũ hết hiệu lực. `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `AccountService.create`

*Ai gọi: [`AccountService.open`](#accountserviceopen), [`AccountController.create`](api-va-bao-ve.md#accountcontrollercreate), [`AccountController.createMany`](api-va-bao-ve.md#accountcontrollercreatemany).*

```java 136
@Transactional
public List<Account> create(List<Form> forms) {
    check(!forms.isEmpty(), "Danh sách trống");
    check(forms.size() <= MOST_AT_ONCE, "Mỗi lần tạo tối đa %d tài khoản", MOST_AT_ONCE);
    Set<String> names = new HashSet<>();
    for (int i = 0; i < forms.size(); i++) {
        Form form = forms.get(i);
        try {
            checkName(form.username());
            checkPassword(form.username(), form.password());
            if (!names.add(form.username().toLowerCase(Locale.ROOT)) || accounts.taken(form.username())) {
                throw conflict("Đã có tài khoản '%s'", form.username());
            }
        } catch (DomainException e) {
            throw forms.size() == 1 ? e : e.at("Dòng " + (i + 1));
        }
    }
    // Băm mật khẩu cố ý chậm, nên nhiều tài khoản thì làm cùng lúc trên nhiều nhân.
    List<String> hashes = forms.parallelStream()
            .map(form -> encoder.encode(form.password()))
            .toList();
    return IntStream.range(0, forms.size())
            .mapToObj(i -> accounts.save(account(forms.get(i), hashes.get(i))))
            .toList();
}
```

- **Dòng 136.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 138.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 146.** Trùng ngay trong danh sách đang dán vào, hoặc trùng với người đã có. `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 149.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 150.** `throw forms.size() == 1 ? e : e.at("Dòng " + (i + 1));`: Nhiều dòng thì nói rõ dòng nào sai. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 154.** `List<String> hashes = forms.parallelStream()`: Băm bcrypt cố ý chậm để kẻ trộm khó dò. 200 người thì phải chia cho nhiều nhân.
- **Dòng 157.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 158.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng.

### `AccountService.open`

Mở tài khoản cho người đăng nhập bằng cách khác. Mật khẩu là chuỗi ngẫu nhiên không ai biết, quản trị đặt lại được.

Dùng khi người của công ty đăng nhập lần đầu qua máy chủ danh tính.

*Ai gọi: [`IdentityLinker.open`](#identitylinkeropen).*

```java 166
@Transactional
public Account open(String username, String nickname) {
    return create(List.of(new Form(username, randomPassword(), nickname, "", false, false)))
            .getFirst();
}
```

- **Dòng 166.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 168.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 169.** `getFirst` của `List`: phần tử đầu.

### `AccountService.randomPassword`

*Ai gọi: [`AccountService.createFirstAdmin`](#accountservicecreatefirstadmin), [`AccountService.open`](#accountserviceopen).*

```java 172
private static String randomPassword() {
    byte[] random = new byte[32];
    new SecureRandom().nextBytes(random);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
}
```

- **Dòng 173.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 174.** `new SecureRandom().nextBytes(random);`: `SecureRandom` không đoán được. `Random` thường thì đoán được, không dùng cho mật khẩu.

### `AccountService.account`

*Ai gọi: [`AccountService.createFirstAdmin`](#accountservicecreatefirstadmin), [`AccountService.create`](#accountservicecreate).*

```java 178
private static Account account(Form form, String hash) {
    return new Account(
            null,
            form.username(),
            hash,
            Names.display(form.nickname(), form.username()),
            Names.note(form.description()),
            Boolean.TRUE.equals(form.superAdmin()),
            Boolean.TRUE.equals(form.disabled()),
            UUID.randomUUID().toString(),
            LocalDateTime.now());
}
```

- **Dòng 183.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 184.** [`Names.note`](../shared/chung.md#namesnote): Mô tả tự do, để trống cũng được.
- **Dòng 185.** `Boolean.TRUE.equals(form.superAdmin())`: Trường này có thể `null`. Viết vậy thì `null` thành `false` mà không văng lỗi.
- **Dòng 187.** `UUID.randomUUID().toString()`: Con dấu đầu tiên. `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.
- **Dòng 188.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `AccountService.update`

*Ai gọi: [`AccountController.update`](api-va-bao-ve.md#accountcontrollerupdate). Kiểm thử gọi thẳng: `CompanyLoginTest`.*

```java 191
@Transactional
public Account update(String username, Form form) {
    List<Long> admins = accounts.lockSuperAdmins();
    Account old = hold(username);
    Account changed = old.with(
            form.nickname() == null ? old.nickname() : Names.display(form.nickname(), old.username()),
            form.description() == null ? old.description() : Names.note(form.description()),
            form.superAdmin() == null ? old.superAdmin() : form.superAdmin(),
            form.disabled() == null ? old.disabled() : form.disabled());
    if (!changed.superAdmin() || changed.disabled()) {
        checkOthers(admins, old);
    }
    if (form.password() != null) {
        checkPassword(username, form.password());
        changed = changed.withPassword(encoder.encode(form.password()));
    }
    return accounts.save(changed);
}
```

- **Dòng 191.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 193.** `List<Long> admins = accounts.lockSuperAdmins();`: Khóa các quản trị viên **trước**, rồi mới khóa người bị sửa. Luôn theo một thứ tự nên hai người cùng sửa không chờ nhau mãi.
- **Dòng 196.** `form.nickname() == null ? old.nickname() :`: Trường nào không gửi lên thì giữ nguyên.
- **Dòng 200.** `if (!changed.superAdmin() || changed.disabled()) {`: Hạ cấp hoặc khóa một quản trị viên thì phải còn người khác.

### `AccountService.delete`

*Ai gọi: [`AccountController.delete`](api-va-bao-ve.md#accountcontrollerdelete).*

```java 210
@Transactional
public void delete(String username) {
    List<Long> admins = accounts.lockSuperAdmins();
    Account old = hold(username);
    checkOthers(admins, old);
    accounts.delete(old);
    events.publishEvent(new AccountDeleted(username));
}
```

- **Dòng 210.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 215.** `delete` của `CrudRepository`: xóa dòng này.
- **Dòng 216.** `events.publishEvent(new AccountDeleted(username));`: Các module khác tự dọn phần của mình. `auth` không cần biết có những ai. `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `AccountService.checkOthers`

*Ai gọi: [`AccountService.update`](#accountserviceupdate), [`AccountService.delete`](#accountservicedelete).*

```java 219
private static void checkOthers(List<Long> admins, Account leaving) {
    check(
            !admins.equals(List.of(leaving.id())),
            "'%s' là quản trị hệ thống cuối cùng, hãy chọn người khác làm quản trị trước",
            leaving.username());
}
```

- **Dòng 221.** `!admins.equals(List.of(leaving.id()))`: Danh sách quản trị viên đúng bằng một mình người này thì không cho đi. Không ai quản trị nữa là không ai mở lại được.

### `AccountService.hold`

*Ai gọi: [`AccountService.update`](#accountserviceupdate), [`AccountService.delete`](#accountservicedelete), [`AccountService.updateProfile`](#accountserviceupdateprofile), [`AccountService.changePassword`](#accountservicechangepassword).*

```java 226
private Account hold(String username) {
    return accounts.hold(username).orElseThrow(() -> missing("Không có tài khoản '%s'", username));
}
```

- **Dòng 227.** [`AccountRepository.hold`](luat-va-bang.md#accountrepositoryjava): Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất, để hai người cùng sửa thì không ai ghi đè mất phần của người kia.

### `AccountService.updateProfile`

Người dùng tự đổi tên hiển thị và mô tả của mình.

*Ai gọi: [`ProfileController.change`](api-va-bao-ve.md#profilecontrollerchange).*

```java 231
@Transactional
public Account updateProfile(String username, String nickname, String description) {
    Account old = hold(username);
    return accounts.save(
            old.with(Names.display(nickname, username), Names.note(description), old.superAdmin(), old.disabled()));
}
```

- **Dòng 231.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `AccountService.changePassword`

*Ai gọi: [`ProfileController.changePassword`](api-va-bao-ve.md#profilecontrollerchangepassword).*

```java 238
@Transactional
public Account changePassword(String username, String current, String wanted) {
    Account account = hold(username);
    check(current != null && encoder.matches(current, account.password()), "Mật khẩu hiện tại không đúng");
    checkPassword(username, wanted);
    return accounts.save(account.withPassword(encoder.encode(wanted)));
}
```

- **Dòng 238.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 241.** `encoder.matches(current, account.password())`: Hỏi lại mật khẩu cũ: người lạ ngồi vào máy đang mở cũng không đổi được.

### `AccountService.isName`

Chuỗi này dùng làm tên đăng nhập được.

*Ai gọi: [`AccountService.checkName`](#accountservicecheckname), [`IdentityLinker.open`](#identitylinkeropen).*

```java 247
public static boolean isName(String username) {
    return username != null
            && username.matches("[A-Za-z0-9][A-Za-z0-9._@-]{1,63}")
            && !username.equalsIgnoreCase(CurrentUser.SYSTEM);
}
```

- **Dòng 249.** `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 250.** `!username.equalsIgnoreCase(CurrentUser.SYSTEM)`: `system` là tên của chính máy chủ. Đặt được tên này là giả làm máy chủ. `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.

### `AccountService.checkName`

*Ai gọi: [`AccountService.create`](#accountservicecreate).*

```java 253
private static void checkName(String username) {
    check(!CurrentUser.SYSTEM.equalsIgnoreCase(username), "'%s' là tên dành cho máy chủ", username);
    check(
            isName(username),
            "Tên đăng nhập phải từ 2 đến 64 ký tự, chỉ gồm chữ không dấu, số và "
                    + "các dấu . _ @ -, bắt đầu bằng chữ hoặc số");
}
```

- **Dòng 256.** [`AccountService.isName`](#accountserviceisname): Chuỗi này dùng làm tên đăng nhập được.

### `AccountService.checkPassword`

*Ai gọi: [`AccountService.create`](#accountservicecreate), [`AccountService.update`](#accountserviceupdate), [`AccountService.changePassword`](#accountservicechangepassword).*

```java 261
private void checkPassword(String username, String password) {
    check(password != null && password.length() >= shortest, "Mật khẩu phải có ít nhất %d ký tự", shortest);
    // Thuật toán bcrypt chỉ dùng 72 byte đầu, dài hơn thì phần sau vô nghĩa.
    check(password.getBytes(StandardCharsets.UTF_8).length <= 72, "Mật khẩu dài quá");
    check(!password.equalsIgnoreCase(username), "Mật khẩu không được trùng với tên đăng nhập");
}
```

- **Dòng 264.** `password.getBytes(StandardCharsets.UTF_8).length <= 72`: Đếm theo **byte**: chữ `ế` chiếm 3 byte. `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.

### `AccountService.loadUserByUsername`

*Ai gọi: thư viện, qua `UserDetailsService.loadUserByUsername`.*

```java 268
@Override
public UserDetails loadUserByUsername(String username) {
    Account account = find(username);
    return User.withUsername(account.username())
            .password(account.password())
            .authorities(List.of())
            .build();
}
```

- **Dòng 268.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 273.** `.authorities(List.of())`: Không giao quyền gì cho Spring giữ. Quyền được đọc lại từ SQL ở mỗi yêu cầu.

### `AccountService.accounts`

```java 61
private final AccountRepository accounts;
```

- **Dòng 61.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `AccountService.encoder`

```java 62
private final PasswordEncoder encoder;
```

### `AccountService.events`

```java 63
private final ApplicationEventPublisher events;
```

### `AccountService.firstPassword`

```java 64
private final String firstPassword;
```

### `AccountService.shortest`

```java 65
private final int shortest;
```

## `AddressService.java`

*Service, 87 dòng, `auth/application/AddressService.java`.*

Những địa chỉ mạng được phép gọi máy chủ. Danh sách trống thì ai cũng gọi được. Từ chính máy chủ thì luôn gọi được.

**Mượn từ thư viện**

- Mạng: `InetAddress` (địa chỉ IP).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Spring Security: `IpAddressMatcher` (địa chỉ IP có nằm trong dải không).
- Spring MVC: `RequestContextHolder` (lấy yêu cầu hiện tại từ luồng), `ServletRequestAttributes` (bản dùng cho servlet).

**Dùng của dự án:** [`AllowedAddress`](luat-va-bang.md#allowedaddressjava), [`AllowedAddressRepository`](luat-va-bang.md#allowedaddressrepositoryjava).

### Khai báo

```java 21
@Service
public class AddressService {
    private final AllowedAddressRepository addresses;

    AddressService(AllowedAddressRepository addresses) {
        this.addresses = addresses;
    }
```

- **Dòng 21.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 23.** `addresses`: [`AllowedAddressRepository`](luat-va-bang.md#allowedaddressrepositoryjava). Các địa chỉ máy được phép gọi vào, khi hệ thống bật danh sách này.
- **Dòng 25.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `AddressService.list`

*Ai gọi: [`AddressService.allows`](#addressserviceallows), [`AddressService.add`](#addressserviceadd), [`AddressService.remove`](#addressserviceremove), [`AddressController.list`](api-va-bao-ve.md#addresscontrollerlist), [`AddressController.remove`](api-va-bao-ve.md#addresscontrollerremove).*

```java 29
public List<AllowedAddress> list() {
    return addresses.findAllByOrderById();
}
```

### `AddressService.allows`

*Ai gọi: [`AccessFilter.doFilterInternal`](api-va-bao-ve.md#accessfilterdofilterinternal).*

```java 33
public boolean allows(String remote) {
    return allows(list(), remote);
}
```

### `AddressService.allows (2)`

*Ai gọi: [`AddressService.allows`](#addressserviceallows), [`AddressService.checkSelf`](#addressservicecheckself).*

```java 37
private static boolean allows(List<AllowedAddress> list, String remote) {
    return list.isEmpty()
            || InetAddress.ofLiteral(remote).isLoopbackAddress()
            || list.stream().anyMatch(item -> new IpAddressMatcher(item.address()).matches(remote));
}
```

- **Dòng 38.** `return list.isEmpty()`: Chưa khai gì thì mở cho mọi người. Gọi từ chính máy chủ thì luôn được, để còn đường vào sửa khi lỡ tay.
- **Dòng 40.** `new IpAddressMatcher(item.address()).matches(remote)`: Hiểu cả một mạng: `10.1.0.0/16` là mọi địa chỉ bắt đầu bằng `10.1`. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `AddressService.valid`

*Ai gọi: [`AddressService.add`](#addressserviceadd).*

```java 43
public boolean valid(String address) {
    try {
        new IpAddressMatcher(address);
        return true;
    } catch (IllegalArgumentException e) {
        return false;
    }
}
```

- **Dòng 47.** `} catch (IllegalArgumentException e) {`: Spring không có hàm "kiểm giúp tôi", nên thử tạo rồi xem có lỗi không.

### `AddressService.current`

Địa chỉ của người đang gọi.

*Ai gọi: [`AddressService.checkSelf`](#addressservicecheckself), [`AddressController.list`](api-va-bao-ve.md#addresscontrollerlist).*

```java 53
public static String current() {
    return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes())
            .getRequest()
            .getRemoteAddr();
}
```

- **Dòng 54.** `RequestContextHolder.currentRequestAttributes()`: Lấy yêu cầu web đang chạy từ luồng hiện tại, khỏi phải truyền nó qua từng hàm.

### `AddressService.add`

*Ai gọi: [`AddressController.add`](api-va-bao-ve.md#addresscontrolleradd).*

```java 59
@Transactional
public AllowedAddress add(String raw, String note) {
    String address = raw == null ? "" : raw.strip();
    check(valid(address), "'%s' không phải địa chỉ mạng, hãy viết như 10.1.2.3 hoặc 10.1.0.0/16", address);
    if (addresses.existsByAddress(address)) {
        throw conflict("Đã có địa chỉ '%s'", address);
    }
    String text = note == null ? "" : note.strip();
    check(text.length() <= 200, "Ghi chú dài tối đa 200 ký tự");
    AllowedAddress added = new AllowedAddress(null, address, text, LocalDateTime.now());
    List<AllowedAddress> after = new ArrayList<>(list());
    after.add(added);
    checkSelf(after);
    return addresses.save(added);
}
```

- **Dòng 59.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 61.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 62.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 71.** `checkSelf(after);`: Thử danh sách **sau khi đổi** với địa chỉ của chính người đang bấm. Không có bước này thì thêm một địa chỉ là tự nhốt mình ở ngoài.

### `AddressService.remove`

*Ai gọi: [`AddressController.remove`](api-va-bao-ve.md#addresscontrollerremove).*

```java 75
@Transactional
public void remove(long id) {
    checkSelf(list().stream().filter(item -> item.id() != id).toList());
    addresses.deleteById(id);
}
```

- **Dòng 75.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 78.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `AddressService.checkSelf`

*Ai gọi: [`AddressService.add`](#addressserviceadd), [`AddressService.remove`](#addressserviceremove).*

```java 81
private static void checkSelf(List<AllowedAddress> after) {
    check(
            allows(after, current()),
            "Đổi như vậy thì chính bạn, đang ở địa chỉ %s, sẽ không vào được nữa",
            current());
}
```

- **Dòng 83.** [`AddressService.current`](#addressservicecurrent): Địa chỉ của người đang gọi.

## `IdentityLinker.java`

*Service, 102 dòng, `auth/application/IdentityLinker.java`.*

Người bên ngoài ứng với tài khoản nào ở đây.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Lỗi SQL: `DataIntegrityViolationException` (vi phạm ràng buộc của bảng).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava), [`ExternalUser`](luat-va-bang.md#externaluserjava), [`Identity`](luat-va-bang.md#identityjava), [`LoginRefusedException`](luat-va-bang.md#loginrefusedexceptionjava), [`LoginRefusedException.Reason`](luat-va-bang.md#loginrefusedexceptionjava), [`IdentityRepository`](luat-va-bang.md#identityrepositoryjava).

### Khai báo

```java 18
@Service
public class IdentityLinker {
    private final IdentityRepository identities;
    private final AccountService accounts;
    private final OidcSettings settings;
    private final TransactionTemplate transaction;

    public IdentityLinker(
            IdentityRepository identities,
            AccountService accounts,
            OidcSettings settings,
            TransactionTemplate transaction) {
        this.identities = identities;
        this.accounts = accounts;
        this.settings = settings;
        this.transaction = transaction;
    }
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 20.** `identities`: [`IdentityRepository`](luat-va-bang.md#identityrepositoryjava). Tài khoản nào ở đây ứng với người nào trên máy chủ danh tính của công ty.
- **Dòng 21.** `accounts`: [`AccountService`](#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.
- **Dòng 22.** `settings`: [`OidcSettings`](#oidcsettingsjava). Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google…
- **Dòng 23.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `IdentityLinker.account`

Tài khoản của người này. Chưa có thì mở mới, nếu cấu hình cho phép.

*Ai gọi: [`CompanyLogin.succeeded`](luat-va-bang.md#companyloginsucceeded), [`CompanyLogin.owner`](luat-va-bang.md#companyloginowner). Kiểm thử gọi thẳng: `CompanyLoginTest`.*

```java 37
public Account account(ExternalUser who) {
    Account account = known(who).orElseGet(() -> open(who));
    if (account.disabled()) {
        throw new LoginRefusedException(Reason.DISABLED);
    }
    return account;
}
```

- **Dòng 38.** `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính.

### `IdentityLinker.known`

*Ai gọi: [`IdentityLinker.account`](#identitylinkeraccount), [`IdentityLinker.open`](#identitylinkeropen).*

```java 45
private Optional<Account> known(ExternalUser who) {
    return identities
            .findByIssuerAndSubject(who.issuer(), who.subject())
            .flatMap(identity -> accounts.byId(identity.accountId()));
}
```

- **Dòng 48.** `flatMap` của `Optional`: như `map`, khi hàm đổi cũng trả về "có thể không có".

### `IdentityLinker.open`

*Ai gọi: [`IdentityLinker.account`](#identitylinkeraccount).*

```java 51
private Account open(ExternalUser who) {
    boolean ours = settings.emailDomains().isEmpty()
            || settings.emailDomains().stream().anyMatch(who.domain()::equalsIgnoreCase);
    if (!settings.createAccounts() || !ours) {
        throw new LoginRefusedException(Reason.NO_ACCOUNT);
    }
    String name = Stream.of(who.text(settings.usernameClaim()), who.text("email"), who.subject())
            .filter(AccountService::isName)
            .findFirst()
            .orElseThrow(() -> new LoginRefusedException(Reason.BAD_NAME));
    try {
        return transaction.execute(_ -> {
            // Không bao giờ tự nối theo tên: ai đặt được tên 'admin' ở bên kia thì không vì thế mà thành admin ở
            // đây.
            if (accounts.taken(name)) {
                throw new LoginRefusedException(Reason.NAME_TAKEN);
            }
            Account account = accounts.open(name, who.text("name"));
            identities.save(new Identity(null, account.id(), who.issuer(), who.subject(), LocalDateTime.now()));
            return account;
        });
    } catch (DataIntegrityViolationException e) {
        // Hai yêu cầu đầu tiên của cùng một người đến cùng lúc: yêu cầu kia vừa mở xong.
        return known(who).orElseThrow(() -> new LoginRefusedException(Reason.NAME_TAKEN));
    }
}
```

- **Dòng 53.** Chỉ tự mở cho email của công ty.
- **Dòng 57.** Thử ba nguồn, lấy cái đầu tiên dùng làm tên đăng nhập được. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 58.** [`AccountService.isName`](#accountserviceisname): Chuỗi này dùng làm tên đăng nhập được. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 59.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 62.** `execute` của `TransactionTemplate`: chạy đoạn mã trong một giao dịch và lấy kết quả. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 65.** `if (accounts.taken(name)) {`: Trùng tên thì **không** tự nối. Muốn nối thì chủ tài khoản phải đăng nhập bằng mật khẩu trước.
- **Dòng 68.** [`AccountService.open`](#accountserviceopen): Mở tài khoản cho người đăng nhập bằng cách khác.
- **Dòng 72.** `} catch (DataIntegrityViolationException e) {`: Hai thẻ trình duyệt cùng vào lần đầu. Ràng buộc duy nhất trong SQL chặn người đến sau, ở đây chỉ việc đọc lại.

### `IdentityLinker.of`

*Ai gọi: [`IdentityLinker.unlink`](#identitylinkerunlink), [`LinkController.link`](api-va-bao-ve.md#linkcontrollerlink).*

```java 78
public Optional<Identity> of(String username) {
    return identities.findByAccountId(accounts.find(username).id());
}
```

### `IdentityLinker.link`

*Ai gọi: [`CompanyLogin.succeeded`](luat-va-bang.md#companyloginsucceeded).*

```java 82
@Transactional
public void link(String username, ExternalUser who) {
    Account account = accounts.find(username);
    Optional<Identity> used = identities.findByIssuerAndSubject(who.issuer(), who.subject());
    if (used.isPresent() && used.get().accountId() == account.id()) {
        return;
    }
    if (used.isPresent()) {
        throw new LoginRefusedException(Reason.USED);
    }
    if (identities.findByAccountId(account.id()).isPresent()) {
        throw new LoginRefusedException(Reason.ALREADY_LINKED);
    }
    identities.save(new Identity(null, account.id(), who.issuer(), who.subject(), LocalDateTime.now()));
}
```

- **Dòng 82.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 86.** Nối lại đúng cái đã nối thì coi như xong.

### `IdentityLinker.unlink`

*Ai gọi: [`LinkController.unlink`](api-va-bao-ve.md#linkcontrollerunlink).*

```java 98
@Transactional
public void unlink(String username) {
    of(username).ifPresent(identities::delete);
}
```

- **Dòng 98.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 100.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

## `LoginGuard.java`

*Bean, 46 dòng, `auth/application/LoginGuard.java`.*

Tạm khóa một tên khi đăng nhập sai nhiều lần liền, để không dò được mật khẩu. Tên không có thật cũng bị khóa y như vậy.

Chống dò mật khẩu: năm lần sai liền thì nghỉ một phút.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 14
@Component
class LoginGuard {
    private static final int TRIES = 5;
    private static final long LOCKED = Duration.ofMinutes(1).toNanos();
    private static final int MOST_NAMES = 10_000;
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.

### `LoginGuard.Attempts`

```java 20
private record Attempts(int count, long last) {}
```

### `LoginGuard.enter`

Gọi trước khi kiểm tra mật khẩu. Lần thử nào cũng tính là sai cho tới khi biết là đúng, nên thử nhiều lần cùng lúc cũng không lách được.

*Ai gọi: [`PasswordVerifier.check`](#passwordverifiercheck).*

```java 33
synchronized void enter(String name) {
    Attempts before = attempts.get(name);
    long now = System.nanoTime();
    boolean fresh = before == null || now - before.last > LOCKED;
    if (!fresh && before.count >= TRIES) {
        throw busy("Đăng nhập sai nhiều lần liền nên tên này tạm khóa, hãy thử lại sau 1 phút");
    }
    attempts.put(name, new Attempts(fresh ? 1 : before.count + 1, now));
}
```

- **Dòng 33.** `synchronized void enter(String name)`: Mỗi lúc một luồng. Gửi 100 lần thử cùng lúc thì vẫn được đếm lần lượt. `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 35.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 36.** `now - before.last > LOCKED`: `System.nanoTime` chỉ để đo khoảng cách. Đổi giờ máy cũng không lách được.
- **Dòng 40.** Ghi là "sai" **trước khi** kiểm mật khẩu. Đúng thì xóa đi.

### `LoginGuard.succeeded`

*Ai gọi: [`PasswordVerifier.check`](#passwordverifiercheck).*

```java 43
synchronized void succeeded(String name) {
    attempts.remove(name);
}
```

### `LoginGuard.attempts`

```java 22
private final Map<String, Attempts> attempts = new LinkedHashMap<>(16, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
        return size() > MOST_NAMES;
    }
};
```

- **Dòng 22.** `new LinkedHashMap<>(16, 0.75f, true)`: `true` là xếp theo lần dùng gần nhất. Cùng với `removeEldestEntry` thành một bộ nhớ đệm tự bỏ mục lâu không đụng tới.
- **Dòng 25.** `return size() > MOST_NAMES;`: Kẻ xấu gửi một triệu tên bịa cũng không làm đầy bộ nhớ.

## `LoginService.java`

*Service, 88 dòng, `auth/application/LoginService.java`.*

Đăng nhập bằng tên và mật khẩu, và cho biết người đã đăng nhập được dùng những gì.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava).

### Khai báo

```java 13
@Service
public class LoginService {
```

- **Dòng 13.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 35.** `passwords`: [`PasswordVerifier`](#passwordverifierjava). Kiểm tra tên và mật khẩu người dùng nhập ở màn hình đăng nhập.
- **Dòng 36.** `sessions`: [`SessionService`](#sessionservicejava). Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết.
- **Dòng 37.** `accounts`: [`AccountService`](#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.
- **Dòng 38.** `permissions`: [`PermissionEvaluator`](#permissionevaluatorjava). Người hiện tại được làm gì.

### `LoginService.Context`

Những gì giao diện cần để quyết định hiện màn hình nào.

- `capabilities`: các màn hình được mở
- `actions`: được làm gì với từng loại đối tượng

```java 21
public record Context(
        String userName,
        String role,
        String mode,
        List<String> capabilities,
        Map<String, List<String>> actions,
        Scopes scopes) {}
```

### `LoginService.Scopes`

- `adminGraphspaces`: những không gian người này quản trị
- `writeGraphspaces`: những không gian người này ghi được vào ít nhất một đồ thị

```java 33
public record Scopes(boolean allGraphspaces, Set<String> adminGraphspaces, Set<String> writeGraphspaces) {}
```

### `LoginService.login`

Hai bước: đúng người chưa, rồi mở phiên. Đăng nhập qua công ty dùng chung bước hai.

*Ai gọi: [`LoginController.login`](api-va-bao-ve.md#logincontrollerlogin).*

```java 51
public Account login(String username, String password, HttpServletRequest request, HttpServletResponse response) {
    Account account = passwords.check(username, password);
    sessions.open(account, request, response);
    return account;
}
```

### `LoginService.role`

*Ai gọi: [`LoginService.context`](#loginservicecontext), [`LoginController.status`](api-va-bao-ve.md#logincontrollerstatus).*

```java 57
public static String role(Account account) {
    return account.superAdmin() ? "SUPERADMIN" : "USER";
}
```

### `LoginService.context`

Giao diện dùng danh sách này để ẩn hiện menu. Đây chỉ là cho gọn mắt; chặn thật vẫn nằm ở từng địa chỉ.

*Ai gọi: [`LoginController.context`](api-va-bao-ve.md#logincontrollercontext).*

```java 61
public Context context(String username) {
    Account account = accounts.find(username);
    boolean all = account.superAdmin();
    Set<String> adminSpaces = permissions.adminSpaces();
    Set<String> writable = permissions.writableSpaces();
    List<String> screens = new ArrayList<>(List.of("graphspaces_read"));
    if (all || !writable.isEmpty()) {
        screens.add("data_import");
    }
    if (all) {
        screens.addAll(List.of("accounts_manage", "operations_read", "model_settings_manage"));
    }
    if (all || !adminSpaces.isEmpty()) {
        screens.addAll(List.of("graphspace_members_manage", "backups_manage"));
    }
    return new Context(
            account.username(),
            role(account),
            "AUTH",
            screens,
            Map.of(
                    "account",
                    List.of("update", "change_password"),
                    "graphspaces",
                    all ? List.of("create", "update", "delete") : List.of()),
            new Scopes(all, adminSpaces, writable));
}
```

- **Dòng 64.** [`PermissionEvaluator.adminSpaces`](#permissionevaluatoradminspaces): Tên những không gian mình quản trị.
- **Dòng 65.** [`PermissionEvaluator.writableSpaces`](#permissionevaluatorwritablespaces): Tên những không gian mình được ghi vào ít nhất một đồ thị.
- **Dòng 67.** `if (all || !writable.isEmpty()) {`: Không ghi được vào đồ thị nào thì không hiện trang nhập dữ liệu.
- **Dòng 81.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `LoginService.passwords`

```java 35
private final PasswordVerifier passwords;
```

### `LoginService.sessions`

```java 36
private final SessionService sessions;
```

### `LoginService.accounts`

```java 37
private final AccountService accounts;
```

### `LoginService.permissions`

```java 38
private final PermissionEvaluator permissions;
```

### `LoginService.LoginService`

```java 40
LoginService(
        PasswordVerifier passwords,
        SessionService sessions,
        AccountService accounts,
        PermissionEvaluator permissions) {
    this.passwords = passwords;
    this.sessions = sessions;
    this.accounts = accounts;
    this.permissions = permissions;
}
```

## `MemberService.java`

*Service, 85 dòng, `auth/application/MemberService.java`.*

Thành viên và vai trò của từng không gian.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava), [`Member`](luat-va-bang.md#memberjava), [`Role`](luat-va-bang.md#rolejava), [`AccountRepository`](luat-va-bang.md#accountrepositoryjava), [`MemberRepository`](luat-va-bang.md#memberrepositoryjava), [`RoleRepository`](luat-va-bang.md#rolerepositoryjava).

### Khai báo

```java 24
@Service
public class MemberService {
```

- **Dòng 24.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 29.** `members`: [`MemberRepository`](luat-va-bang.md#memberrepositoryjava). Ai là thành viên của không gian nào, và được giao những vai trò gì.
- **Dòng 30.** `roles`: [`RoleRepository`](luat-va-bang.md#rolerepositoryjava). Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho.
- **Dòng 31.** `accounts`: [`AccountRepository`](luat-va-bang.md#accountrepositoryjava). Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng.

### `MemberService.MemberView`

- `roles`: số hiệu các vai trò

```java 27
record MemberView(String username, String nickname, boolean admin, List<Long> roles) {}
```

### `MemberService.members`

*Ai gọi: [`MemberController.members`](api-va-bao-ve.md#membercontrollermembers).*

```java 39
public List<MemberView> members(String space) {
    Map<Long, Account> names =
            accounts.findAll().stream().collect(Collectors.toMap(Account::id, Function.identity()));
    return members.findBySpace(space).stream()
            .map(member -> view(member, names.get(member.accountId())))
            .sorted(Comparator.comparing(MemberView::username))
            .toList();
}
```

- **Dòng 41.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `findAll` của `ListCrudRepository`: đọc mọi dòng của bảng. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.
- **Dòng 44.** `sorted` của `Stream`: sắp thứ tự. `comparing` của `Comparator`: sắp theo một giá trị của phần tử.

### `MemberService.view`

*Ai gọi: [`MemberService.members`](#memberservicemembers), [`MemberService.save`](#memberservicesave).*

```java 48
private static MemberView view(Member member, Account account) {
    return new MemberView(
            account.username(),
            account.nickname(),
            member.admin(),
            member.roles().stream().map(Member.MemberRole::roleId).sorted().toList());
}
```

### `MemberService.save`

Thêm người vào không gian, hoặc thay toàn bộ vai trò của họ trong đó.

*Ai gọi: [`MemberController.save`](api-va-bao-ve.md#membercontrollersave).*

```java 57
@Transactional
public MemberView save(String space, String username, boolean admin, List<Long> wanted) {
    Account account = account(username);
    Set<Long> known =
            roles.findBySpaceOrderByName(space).stream().map(Role::id).collect(Collectors.toSet());
    Set<Long> chosen = wanted == null ? Set.of() : new HashSet<>(wanted);
    check(known.containsAll(chosen), "Có vai trò không còn, hãy tải lại trang");
    Optional<Member> old = members.findBySpaceAndAccountId(space, account.id());
    check(admin || !chosen.isEmpty(), "Hãy chọn ít nhất một vai trò, hoặc cho làm quản trị không gian");
    return view(
            members.save(new Member(
                    old.map(Member::id).orElse(null),
                    space,
                    account.id(),
                    admin,
                    chosen.stream().map(Member.MemberRole::new).collect(Collectors.toSet()))),
            account);
}
```

- **Dòng 57.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 61.** `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 62.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 63.** Vừa bắt lỗi vai trò đã xóa, vừa chặn gửi số hiệu vai trò của **không gian khác**.
- **Dòng 68.** `old.map(Member::id).orElse(null)`: Có rồi thì giữ số hiệu cũ để `UPDATE`, chưa có thì `INSERT`. `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `MemberService.remove`

*Ai gọi: [`MemberController.remove`](api-va-bao-ve.md#membercontrollerremove).*

```java 76
@Transactional
public void remove(String space, String username) {
    members.delete(members.findBySpaceAndAccountId(space, account(username).id())
            .orElseThrow(() -> missing("'%s' không có trong không gian này", username)));
}
```

- **Dòng 76.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `MemberService.account`

*Ai gọi: [`MemberService.save`](#memberservicesave), [`MemberService.remove`](#memberserviceremove).*

```java 82
private Account account(String username) {
    return accounts.findByUsername(username).orElseThrow(() -> missing("Không có tài khoản '%s'", username));
}
```

### `MemberService.members`

```java 29
private final MemberRepository members;
```

### `MemberService.roles`

```java 30
private final RoleRepository roles;
```

### `MemberService.accounts`

```java 31
private final AccountRepository accounts;
```

### `MemberService.MemberService`

```java 33
MemberService(MemberRepository members, RoleRepository roles, AccountRepository accounts) {
    this.members = members;
    this.roles = roles;
    this.accounts = accounts;
}
```

## `OidcSettings.java`

*Nhóm cài đặt, 51 dòng, `auth/application/OidcSettings.java`.*

Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google…

- `issuer`: địa chỉ của máy chủ danh tính. Các địa chỉ và khóa khác được tự đọc từ đó
- `publicUrl`: địa chỉ mà trình duyệt dùng để vào máy chủ này. Để trống thì lấy theo yêu cầu gửi tới
- `audience`: JWT phải ghi là cấp cho tên này. Để trống là `clientId`
- `usernameClaim`: trường chứa tên đăng nhập
- `createAccounts`: người chưa có tài khoản ở đây thì tự mở cho họ một tài khoản, chưa có quyền gì
- `emailDomains`: chỉ tự mở cho người có email đã xác minh thuộc các tên miền này. Để trống là mọi người

**Mượn từ thư viện**

- Mạng: `URI` (địa chỉ đã tách thành từng phần).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 18
@ConfigurationProperties("graph.oidc")
public record OidcSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("") String issuer,
        @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret,
        @DefaultValue("") String publicUrl,
        @DefaultValue("") String audience,
        @DefaultValue("preferred_username") String usernameClaim,
        @DefaultValue("false") boolean createAccounts,
        @DefaultValue List<String> emailDomains) {
    /** Những nơi ai cũng tự mở tài khoản được, nên không coi được là người của công ty. */
    private static final List<String> PUBLIC =
            List.of("accounts.google.com", "login.live.com", "appleid.apple.com", "gitlab.com");
```

- **Dòng 18.** `@ConfigurationProperties("graph.oidc")`: Mọi khóa bắt đầu bằng `graph.oidc.` được đổ vào record này. `create-accounts` thành `createAccounts`. [`@ConfigurationProperties`](../annotation.md#configurationproperties) Mỗi trường của record nhận một cài đặt bắt đầu bằng `graph.oidc.`. Trường `maxGraphs` ứng với `max-graphs`.
- **Dòng 20.** `@DefaultValue("false") boolean enabled`: Giá trị khi không khai.
- **Dòng 31.** Những nơi ai cũng lập được tài khoản.

### `OidcSettings (tạo)`

*Kiểm thử gọi thẳng: `CompanyLoginTest`.*

```java 33
public OidcSettings {
    if (audience.isBlank()) {
        audience = clientId;
    }
    if (enabled) {
        if (issuer.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalArgumentException(
                    "Bật graph.oidc.enabled thì phải có đủ graph.oidc.issuer, graph.oidc.client-id "
                            + "và graph.oidc.client-secret");
        }
        if (createAccounts
                && emailDomains.isEmpty()
                && PUBLIC.contains(URI.create(issuer).getHost())) {
            throw new IllegalArgumentException("Ai cũng có tài khoản ở " + issuer
                    + ", nên phải đặt graph.oidc.email-domains trước khi cho tự mở tài khoản");
        }
    }
}
```

- **Dòng 20.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `enabled`, `createAccounts`: Không đặt thì dùng `false`.
- **Dòng 21.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `issuer`, `clientId`, `clientSecret`, `publicUrl`, `audience`: Không đặt thì dùng ``.
- **Dòng 26.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `usernameClaim`: Không đặt thì dùng `preferred_username`.
- **Dòng 28.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `emailDomains`: Không đặt thì dùng ``.
- **Dòng 34.** `if (audience.isBlank()) {`: Trong hàm tạo rút gọn của record, gán vào tham số là sửa giá trị sắp cất.
- **Dòng 43.** `if (createAccounts`: Cấu hình nguy hiểm thì **không cho khởi động**: cả thế giới sẽ tự mở được tài khoản.

## `PasswordVerifier.java`

*Bean, 43 dòng, `auth/application/PasswordVerifier.java`.*

Kiểm tra tên và mật khẩu người dùng nhập ở màn hình đăng nhập.

**Mượn từ thư viện**

- Spring Security: `AuthenticationManager` (nơi kiểm tên và mật khẩu), `UsernamePasswordAuthenticationToken` (tên và mật khẩu vừa gõ), `AuthenticationException` (đăng nhập không thành).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava).

### Khai báo

```java 13
@Component
public class PasswordVerifier {
    private final AuthenticationManager authentication;
    private final AccountService accounts;
    private final LoginGuard guard;

    PasswordVerifier(AuthenticationManager authentication, AccountService accounts, LoginGuard guard) {
        this.authentication = authentication;
        this.accounts = accounts;
        this.guard = guard;
    }
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `authentication`: nơi kiểm tên và mật khẩu.
- **Dòng 16.** `accounts`: [`AccountService`](#accountservicejava). Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập.
- **Dòng 17.** `guard`: [`LoginGuard`](#loginguardjava). Tạm khóa một tên khi đăng nhập sai nhiều lần liền, để không dò được mật khẩu.

### `PasswordVerifier.check`

*Ai gọi: [`LoginService.login`](#loginservicelogin).*

```java 25
public Account check(String username, String password) {
    guard.enter(username);
    String known;
    try {
        known = authentication
                .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password))
                .getName();
    } catch (AuthenticationException e) {
        // Sai tên hay sai mật khẩu đều báo như nhau, để người ngoài không dò được tên nào có thật.
        throw unauthorized("Tên đăng nhập hoặc mật khẩu không đúng");
    }
    guard.succeeded(username);
    Account account = accounts.find(known);
    if (account.disabled()) {
        throw forbidden("Tài khoản này đang bị khóa, hãy hỏi quản trị hệ thống");
    }
    return account;
}
```

- **Dòng 26.** `guard.enter(username);`: Trước hết hỏi [`LoginGuard`](#loginguardjava) xem tên này có đang bị khóa tạm không.
- **Dòng 30.** Tờ đơn "tôi nói tôi là …, chưa ai xác nhận". `authenticate` trả lại tờ đã xác nhận.
- **Dòng 34.** Không nói sai cái nào.
- **Dòng 38.** `if (account.disabled()) {`: Chỉ người gõ **đúng** mật khẩu mới biết tài khoản đang bị khóa.

## `PermissionEvaluator.java`

*Service, 135 dòng, `auth/application/PermissionEvaluator.java`.*

Người hiện tại được làm gì. Đọc từ SQL ở mỗi yêu cầu, nên đổi quyền là có tác dụng ngay, kể cả với phiên đang mở và tác vụ đang chờ. Trong cùng một yêu cầu thì chỉ đọc một lần, xem `RequestCache`.

Trái tim của việc xét quyền. Bốn bảng, ba bước:

```text
tài khoản ──► thành viên của không gian ──► các vai trò ──► các dòng quyền
 account           member                    role           role_grant
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`CurrentUser`](hop-dong.md#currentuserjava), [`PermissionService`](hop-dong.md#permissionservicejava), [`Account`](luat-va-bang.md#accountjava), [`Member`](luat-va-bang.md#memberjava), [`Access`](hop-dong.md#accessjava), [`SpaceAccess`](hop-dong.md#spaceaccessjava), [`AccountRepository`](luat-va-bang.md#accountrepositoryjava), [`MemberRepository`](luat-va-bang.md#memberrepositoryjava), [`RoleRepository`](luat-va-bang.md#rolerepositoryjava), [`RequestCache`](../web/http.md#requestcachejava).

### Khai báo

```java 23
@Service("permissions")
public class PermissionEvaluator implements PermissionService {
    private final AccountRepository accounts;
    private final MemberRepository members;
    private final RoleRepository roles;

    PermissionEvaluator(AccountRepository accounts, MemberRepository members, RoleRepository roles) {
        this.accounts = accounts;
        this.members = members;
        this.roles = roles;
    }
```

- **Dòng 23.** `@Service("permissions")`: Đặt tên cho bean, để các nhãn trong [`Allow`](hop-dong.md#allowjava) gọi bằng `@permissions`. [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 24.** `implements`: [`PermissionService`](hop-dong.md#permissionservicejava) (Người hiện tại được làm gì).
- **Dòng 25.** `accounts`: [`AccountRepository`](luat-va-bang.md#accountrepositoryjava). Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng.
- **Dòng 26.** `members`: [`MemberRepository`](luat-va-bang.md#memberrepositoryjava). Ai là thành viên của không gian nào, và được giao những vai trò gì.
- **Dòng 27.** `roles`: [`RoleRepository`](luat-va-bang.md#rolerepositoryjava). Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho.

### `PermissionEvaluator.superAdmin`

*Làm theo lời hứa của [`PermissionService.superAdmin`](hop-dong.md#permissionservicejava). Ai gọi: [`SecurityConfig.security`](api-va-bao-ve.md#securityconfigsecurity), [`SpaceService.mine`](../catalog/dich-vu.md#spaceservicemine), [`SpaceService.update`](../catalog/dich-vu.md#spaceserviceupdate).*

```java 35
@Override
public boolean superAdmin() {
    return CurrentUser.isSystem() || me().filter(Account::superAdmin).isPresent();
}
```

- **Dòng 35.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 37.** [`CurrentUser.isSystem`](hop-dong.md#currentuserissystem): Việc này do máy chủ tự làm, không phải của người nào.

### `PermissionEvaluator.in`

*Làm theo lời hứa của [`PermissionService.in`](hop-dong.md#permissionservicejava). Ai gọi: [`PermissionEvaluator.on`](#permissionevaluatoron), [`PermissionEvaluator.admin`](#permissionevaluatoradmin), [`PermissionEvaluator.member`](#permissionevaluatormember), [`PermissionEvaluator.writesIn`](#permissionevaluatorwritesin), [`GraphService.list`](../catalog/dich-vu.md#graphservicelist).*

```java 40
@Override
public SpaceAccess in(String space) {
    if (CurrentUser.isSystem()) {
        return SpaceAccess.ADMIN;
    }
    Account me = me().orElse(null);
    if (me == null) {
        return SpaceAccess.NONE;
    }
    if (me.superAdmin()) {
        return SpaceAccess.ADMIN;
    }
    return RequestCache.get("access " + me.id() + " " + space, () -> {
        Member member = members(me).stream()
                .filter(one -> one.space().equals(space))
                .findFirst()
                .orElse(null);
        if (member == null) {
            return SpaceAccess.NONE;
        }
        return member.admin() ? SpaceAccess.ADMIN : SpaceAccess.of(roles.grantsOf(member.id()));
    });
}
```

- **Dòng 42.** `if (CurrentUser.isSystem()) {`: Việc của chính máy chủ.
- **Dòng 46.** `if (me == null) {`: Bị khóa hoặc đã xóa thì không còn quyền gì, kể cả tác vụ đang chạy dở.
- **Dòng 52.** Nhớ trong một yêu cầu. Yêu cầu sau đọc lại từ SQL, nên thu hồi quyền là có tác dụng ngay.

### `PermissionEvaluator.on`

Hai bước tách rời: đọc quyền trong không gian (chạm SQL), rồi lọc theo đồ thị (chỉ tính trong bộ nhớ).

*Làm theo lời hứa của [`PermissionService.on`](hop-dong.md#permissionservicejava). Ai gọi: [`PermissionEvaluator.writes`](#permissionevaluatorwrites), [`PermissionEvaluator.reads`](#permissionevaluatorreads), [`PermissionEvaluator.runs`](#permissionevaluatorruns), [`PermissionEvaluator.keeps`](#permissionevaluatorkeeps), [`DocumentService.readable`](../ai/tai-lieu.md#documentservicereadable), [`DocumentService.writable`](../ai/tai-lieu.md#documentservicewritable) và 13 chỗ khác.*

```java 64
@Override
public Access on(String space, String graph) {
    return in(space).on(graph);
}
```

### `PermissionEvaluator.spaces`

*Làm theo lời hứa của [`PermissionService.spaces`](hop-dong.md#permissionservicejava). Ai gọi: [`PermissionEvaluator.writableSpaces`](#permissionevaluatorwritablespaces), [`SpaceService.mine`](../catalog/dich-vu.md#spaceservicemine).*

```java 69
@Override
public Set<String> spaces() {
    return me().stream()
            .flatMap(me -> members(me).stream())
            .map(Member::space)
            .collect(Collectors.toSet());
}
```

- **Dòng 71.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.
- **Dòng 72.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.

### `PermissionEvaluator.adminSpaces`

Tên những không gian mình quản trị.

*Ai gọi: [`LoginService.context`](#loginservicecontext).*

```java 78
public Set<String> adminSpaces() {
    return me().stream()
            .flatMap(me -> members(me).stream())
            .filter(Member::admin)
            .map(Member::space)
            .collect(Collectors.toSet());
}
```

### `PermissionEvaluator.writableSpaces`

Tên những không gian mình được ghi vào ít nhất một đồ thị.

*Ai gọi: [`LoginService.context`](#loginservicecontext).*

```java 87
public Set<String> writableSpaces() {
    return spaces().stream().filter(this::writesIn).collect(Collectors.toSet());
}
```

- **Dòng 88.** [`PermissionEvaluator.spaces`](#permissionevaluatorspaces): Tên những không gian mình có mặt.

### `PermissionEvaluator.signedIn`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 93
public boolean signedIn() {
    return CurrentUser.signedIn() && me().isPresent();
}
```

- **Dòng 94.** [`CurrentUser.signedIn`](hop-dong.md#currentusersignedin): Việc này đến từ người đã đăng nhập bằng mật khẩu, không phải từ API token.

### `PermissionEvaluator.admin`

*Làm theo lời hứa của [`PermissionService.admin`](hop-dong.md#permissionservicejava). Ai gọi: [`GraphController.copy`](../catalog/dich-vu.md#graphcontrollercopy), [`SpaceController.view`](../catalog/dich-vu.md#spacecontrollerview), [`DatasourceService.mayEdit`](../ingest/nguon-khai-bao.md#datasourceservicemayedit), [`DatasourceService.configure`](../ingest/nguon-khai-bao.md#datasourceserviceconfigure), [`BackupTasks.handler`](../operations/sao-luu.md#backuptaskshandler).*

```java 97
@Override
public boolean admin(String space) {
    return in(space).admin();
}
```

- **Dòng 99.** [`SpaceAccess.admin`](hop-dong.md#spaceaccessadmin): Quản trị không gian này, hoặc quản trị hệ thống.

### `PermissionEvaluator.member`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 102
public boolean member(String space) {
    return in(space).member();
}
```

### `PermissionEvaluator.writesIn`

Từ đây xuống là các hàm một dòng cho nhãn trong [`Allow`](hop-dong.md#allowjava). Tên hàm ngắn vì nó hiện ra trong biểu thức `@PreAuthorize`.

*Ai gọi: [`PermissionEvaluator.writableSpaces`](#permissionevaluatorwritablespaces).*

```java 106
public boolean writesIn(String space) {
    return in(space).writes();
}
```

- **Dòng 107.** [`SpaceAccess.writes`](hop-dong.md#spaceaccesswrites): Có được ghi vào ít nhất một đồ thị của không gian không.

### `PermissionEvaluator.writes`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 110
public boolean writes(String space, String graph) {
    return on(space, graph).some(Access.Action.WRITE);
}
```

- **Dòng 111.** [`Access.some`](hop-dong.md#accesssome): Có được làm việc này với ít nhất một loại không.

### `PermissionEvaluator.reads`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 114
public boolean reads(String space, String graph) {
    return on(space, graph).any();
}
```

- **Dòng 115.** [`Access.any`](hop-dong.md#accessany): Có được nhìn thấy đồ thị này không, dù chỉ một phần.

### `PermissionEvaluator.runs`

*Làm theo lời hứa của [`PermissionService.runs`](hop-dong.md#permissionservicejava). Ai gọi: [`AskController.config`](../ai/viet-cau.md#askcontrollerconfig).*

```java 118
@Override
public boolean runs(String space, String graph) {
    return on(space, graph).execute();
}
```

- **Dòng 120.** [`Access.execute`](hop-dong.md#accessexecute): Có được chạy câu truy vấn và thuật toán không.

### `PermissionEvaluator.keeps`

*Làm theo lời hứa của [`PermissionService.keeps`](hop-dong.md#permissionservicejava). Ai gọi: [`ImportService.mayEdit`](../ingest/viec-nhap.md#importservicemayedit).*

```java 123
@Override
public boolean keeps(String space, String graph) {
    return on(space, graph).keeps();
}
```

- **Dòng 125.** [`Access.keeps`](hop-dong.md#accesskeeps): Được đổi cả schema: người ghi và xóa được mọi thứ.

### `PermissionEvaluator.me`

*Ai gọi: [`PermissionEvaluator.superAdmin`](#permissionevaluatorsuperadmin), [`PermissionEvaluator.in`](#permissionevaluatorin), [`PermissionEvaluator.spaces`](#permissionevaluatorspaces), [`PermissionEvaluator.adminSpaces`](#permissionevaluatoradminspaces), [`PermissionEvaluator.signedIn`](#permissionevaluatorsignedin).*

```java 128
private Optional<Account> me() {
    return accounts.asked(CurrentUser.name()).filter(account -> !account.disabled());
}
```

- **Dòng 129.** `filter(account -> !account.disabled())`: Một chỗ lọc cho mọi câu hỏi về quyền.

### `PermissionEvaluator.members`

*Ai gọi: [`PermissionEvaluator.in`](#permissionevaluatorin), [`PermissionEvaluator.spaces`](#permissionevaluatorspaces), [`PermissionEvaluator.adminSpaces`](#permissionevaluatoradminspaces).*

```java 132
private List<Member> members(Account account) {
    return RequestCache.get("members " + account.id(), () -> members.findByAccountId(account.id()));
}
```

## `RoleService.java`

*Service, 59 dòng, `auth/application/RoleService.java`.*

Các vai trò mà quản trị không gian tự đặt ra.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Role`](luat-va-bang.md#rolejava), [`Grant`](hop-dong.md#grantjava), [`RoleRepository`](luat-va-bang.md#rolerepositoryjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 19
@Service
public class RoleService {
    private static final int MOST_GRANTS = 200;

    private final RoleRepository roles;

    public RoleService(RoleRepository roles) {
        this.roles = roles;
    }
```

- **Dòng 19.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 23.** `roles`: [`RoleRepository`](luat-va-bang.md#rolerepositoryjava). Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho.

### `RoleService.list`

*Ai gọi: [`RoleController.list`](api-va-bao-ve.md#rolecontrollerlist). Kiểm thử gọi thẳng: `RoleMigrationTest`.*

```java 29
public List<Role> list(String space) {
    return roles.findBySpaceOrderByName(space);
}
```

### `RoleService.save`

*Ai gọi: [`RoleController.add`](api-va-bao-ve.md#rolecontrolleradd), [`RoleController.change`](api-va-bao-ve.md#rolecontrollerchange). Kiểm thử gọi thẳng: `RoleMigrationTest`.*

```java 33
@Transactional
public Role save(String space, Long id, String rawName, String description, List<Grant.Form> forms) {
    Role old = id == null ? null : find(space, id);
    String name = Names.display(rawName, "");
    check(!name.isEmpty(), "Chưa đặt tên cho vai trò");
    if ((old == null || !old.name().equals(name)) && roles.existsBySpaceAndName(space, name)) {
        throw conflict("Đã có vai trò '%s'", name);
    }
    List<Grant.Form> wanted = Objects.requireNonNullElse(forms, List.of());
    check(!wanted.isEmpty(), "Vai trò cần ít nhất một dòng quyền");
    check(wanted.size() <= MOST_GRANTS, "Vai trò có tối đa %d dòng quyền", MOST_GRANTS);
    // Một đồ thị có thể có nhiều dòng, ví dụ xem mọi loại nhưng chỉ ghi loại Person. Dòng giống hệt nhau thì chỉ
    // giữ một.
    // Không được gộp các dòng khác nhau, vì gộp lại thì thành ghi được mọi loại.
    Set<Grant> grants = wanted.stream().map(Grant.Form::grant).collect(Collectors.toSet());
    return roles.save(new Role(id, space, name, Names.note(description), grants));
}
```

- **Dòng 33.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 36.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 37.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 38.** `roles.existsBySpaceAndName(space, name)`: Đổi tên thành trùng, hoặc tạo mới mà trùng.
- **Dòng 47.** Dòng giống hệt nhau tự mất. Dòng khác nhau thì giữ riêng.
- **Dòng 48.** [`Names.note`](../shared/chung.md#namesnote): Mô tả tự do, để trống cũng được.

### `RoleService.remove`

*Ai gọi: [`RoleController.remove`](api-va-bao-ve.md#rolecontrollerremove).*

```java 51
@Transactional
public void remove(String space, long id) {
    roles.delete(find(space, id));
}
```

- **Dòng 51.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `RoleService.find`

*Ai gọi: [`RoleService.save`](#roleservicesave), [`RoleService.remove`](#roleserviceremove), [`RoleController.remove`](api-va-bao-ve.md#rolecontrollerremove).*

```java 56
public Role find(String space, long id) {
    return roles.findByIdAndSpace(id, space).orElseThrow(() -> missing("Vai trò này không còn"));
}
```

- **Dòng 57.** `roles.findByIdAndSpace(id, space)`: Tìm bằng cả hai. Chỉ tìm theo số hiệu thì quản trị không gian A sửa được vai trò của không gian B.

## `SessionService.java`

*Bean, 64 dòng, `auth/application/SessionService.java`.*

Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết.

**Phiên** là cách máy chủ nhớ bạn giữa hai lần bấm. Trình duyệt giữ một mã trong cookie `GRAPH_SESSION`, máy chủ giữ phần còn lại.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi), `HttpSession` (phiên đăng nhập).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Security: `UsernamePasswordAuthenticationToken` (tên và mật khẩu vừa gõ), `SecurityContext` (chỗ giữ `Authentication` của yêu cầu này), `SecurityContextHolder` (lấy chỗ đó ra từ luồng hiện tại), `SecurityContextRepository` (nơi nhớ người đăng nhập).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava).

### Khai báo

```java 18
@Component
public class SessionService {
    /** Tên ô nhớ trong phiên đăng nhập, giữ {@link Account#stamp} lúc đăng nhập. */
    public static final String STAMP = "stamp";

    public static final Duration SHORTEST = Duration.ofMinutes(15);
    public static final Duration LONGEST = Duration.ofHours(24);

    private final SecurityContextRepository contexts;

    SessionService(SecurityContextRepository contexts) {
        this.contexts = contexts;
    }
```

- **Dòng 18.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `SHORTEST`: một khoảng thời gian.
- **Dòng 26.** `contexts`: nơi nhớ người đăng nhập.

### `SessionService.open`

*Ai gọi: [`LoginService.login`](#loginservicelogin), [`CompanyLogin.succeeded`](luat-va-bang.md#companyloginsucceeded).*

```java 32
public void open(Account account, HttpServletRequest request, HttpServletResponse response) {
    request.getSession().setAttribute(STAMP, account.stamp());
    // Đổi mã phiên, để mã phiên có từ trước khi đăng nhập không dùng được nữa.
    request.changeSessionId();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(account.username(), null, List.of()));
    SecurityContextHolder.setContext(context);
    contexts.saveContext(context, request, response);
}
```

- **Dòng 33.** `request.getSession().setAttribute(STAMP, account.stamp());`: Chép con dấu của tài khoản vào phiên, để sau này so.
- **Dòng 35.** `request.changeSessionId();`: Chống tấn công *session fixation*: kẻ xấu đưa sẵn cho bạn một mã phiên rồi đợi bạn đăng nhập vào đó.
- **Dòng 40.** `contexts.saveContext(context, request, response);`: Từ Spring Security 6, phải tự gọi dòng này thì đăng nhập mới được nhớ cho lần sau.

### `SessionService.close`

*Ai gọi: [`LoginController.logout`](api-va-bao-ve.md#logincontrollerlogout).*

```java 43
public void close(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
        session.invalidate();
    }
    SecurityContextHolder.clearContext();
}
```

- **Dòng 44.** `HttpSession session = request.getSession(false);`: `false` là "không có thì thôi, đừng tạo mới".
- **Dòng 48.** `clearContext` của `SecurityContextHolder`: xóa thông tin người gọi khỏi luồng.

### `SessionService.keep`

Mật khẩu vừa đổi: phiên này dùng tiếp được, còn những phiên khác của người đó hết hiệu lực vì vẫn mang dấu cũ.

*Ai gọi: [`ProfileController.changePassword`](api-va-bao-ve.md#profilecontrollerchangepassword).*

```java 54
public void keep(HttpSession session, Account account) {
    session.setAttribute(STAMP, account.stamp());
}
```

### `SessionService.changeIdleTime`

*Ai gọi: [`LoginController.changeSession`](api-va-bao-ve.md#logincontrollerchangesession).*

```java 58
public void changeIdleTime(HttpSession session, int seconds) {
    check(
            seconds >= SHORTEST.toSeconds() && seconds <= LONGEST.toSeconds(),
            "Thời gian hết phiên phải từ 15 phút đến 24 giờ");
    session.setMaxInactiveInterval(seconds);
}
```

- **Dòng 59.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

## `SpaceRoles.java`

*Service, 68 dòng, `auth/application/SpaceRoles.java`.*

Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`SpaceRoleService`](hop-dong.md#spaceroleservicejava), [`Role`](luat-va-bang.md#rolejava), [`Grant`](hop-dong.md#grantjava), [`MemberRepository`](luat-va-bang.md#memberrepositoryjava), [`MemberRepository.Seat`](luat-va-bang.md#memberrepositoryjava), [`RoleRepository`](luat-va-bang.md#rolerepositoryjava).

### Khai báo

```java 18
@Service
public class SpaceRoles implements SpaceRoleService {
    private final MemberRepository members;
    private final RoleRepository roles;

    SpaceRoles(MemberRepository members, RoleRepository roles) {
        this.members = members;
        this.roles = roles;
    }
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 19.** `implements`: [`SpaceRoleService`](hop-dong.md#spaceroleservicejava) (Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa).
- **Dòng 20.** `members`: [`MemberRepository`](luat-va-bang.md#memberrepositoryjava). Ai là thành viên của không gian nào, và được giao những vai trò gì.
- **Dòng 21.** `roles`: [`RoleRepository`](luat-va-bang.md#rolerepositoryjava). Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho.

### `SpaceRoles.spaceCreated`

*Làm theo lời hứa của [`SpaceRoleService.spaceCreated`](hop-dong.md#spaceroleservicejava). Ai gọi: [`SpaceService.onLeadershipTaken`](../catalog/dich-vu.md#spaceserviceonleadershiptaken), [`SpaceService.create`](../catalog/dich-vu.md#spaceservicecreate).*

```java 28
@Transactional
@Override
public void spaceCreated(String space) {
    roles.save(new Role(
            null,
            space,
            "Người xem",
            "Xem dữ liệu, chạy truy vấn và thuật toán",
            Set.of(Grant.of(Grant.EVERY, false, false, true, null, null))));
    roles.save(new Role(
            null,
            space,
            "Người sửa",
            "Như Người xem, thêm quyền ghi và xóa",
            Set.of(Grant.of(Grant.EVERY, true, true, true, null, null))));
}
```

- **Dòng 28.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 29.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 36.** `Grant.of(Grant.EVERY, false, false, true, null, null)`: Mọi đồ thị; không ghi, không xóa, được chạy; mọi loại đỉnh, mọi loại cạnh.

### `SpaceRoles.spaceDeleted`

*Làm theo lời hứa của [`SpaceRoleService.spaceDeleted`](hop-dong.md#spaceroleservicejava). Ai gọi: [`SpaceService.delete`](../catalog/dich-vu.md#spaceservicedelete).*

```java 45
@Transactional
@Override
public void spaceDeleted(String space) {
    members.deleteBySpace(space);
    roles.deleteBySpace(space);
}
```

- **Dòng 45.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SpaceRoles.graphDeleted`

*Làm theo lời hứa của [`SpaceRoleService.graphDeleted`](hop-dong.md#spaceroleservicejava). Ai gọi: [`GraphService.delete`](../catalog/dich-vu.md#graphservicedelete).*

```java 52
@Transactional
@Override
public void graphDeleted(String space, String graph) {
    roles.deleteGrants(space, graph);
}
```

- **Dòng 52.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 55.** `roles.deleteGrants(space, graph);`: Hôm nay xóa đồ thị `luong`, mai người khác tạo lại `luong`. Không dọn thì người cũ tự nhiên xem được đồ thị mới.

### `SpaceRoles.of`

*Làm theo lời hứa của [`SpaceRoleService.of`](hop-dong.md#spaceroleservicejava). Ai gọi: [`AccountController.page`](api-va-bao-ve.md#accountcontrollerpage), [`AccountController.view`](api-va-bao-ve.md#accountcontrollerview).*

```java 58
@Override
public Map<Long, List<Place>> of(Collection<Long> accounts) {
    if (accounts.isEmpty()) {
        return Map.of();
    }
    return members.seats(accounts).stream()
            .collect(Collectors.groupingBy(
                    Seat::accountId,
                    Collectors.mapping(seat -> new Place(seat.space(), seat.admin()), Collectors.toList())));
}
```

- **Dòng 64.** `.collect(Collectors.groupingBy(`: Gom theo tài khoản: `{12: [không gian A, B], 15: [A]}`. `groupingBy` của `Collectors`: chia nhóm theo một giá trị.

## `TokenService.java`

*Service, 116 dòng, `auth/application/TokenService.java`.*

API token của từng người.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Bảo mật: `MessageDigest` (tính mã băm như SHA-256), `NoSuchAlgorithmException` (máy không có thuật toán này), `SecureRandom` (số ngẫu nhiên không đoán được).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `HexFormat` (đổi byte sang chữ số 16 và ngược lại), `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`Account`](luat-va-bang.md#accountjava), [`ApiToken`](luat-va-bang.md#apitokenjava), [`AccountRepository`](luat-va-bang.md#accountrepositoryjava), [`TokenRepository`](luat-va-bang.md#tokenrepositoryjava), [`Cluster`](../cluster/mot-may.md#clusterjava), [`Names`](../shared/chung.md#namesjava), [`RequestCache`](../web/http.md#requestcachejava).

### Khai báo

```java 26
@Service
public class TokenService {
    private static final String PREFIX = "gp_";
    private static final int MOST = 20;
    private static final int LONGEST_DAYS = 3650;
    private static final SecureRandom RANDOM = new SecureRandom();
```

- **Dòng 26.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 28.** `private static final String PREFIX = "gp_";`: Nhìn là biết token của hệ thống nào. Các công cụ quét mã nguồn cũng dựa vào chữ đầu để phát hiện token bị lộ.
- **Dòng 31.** `RANDOM`: số ngẫu nhiên không đoán được.
- **Dòng 36.** `tokens`: [`TokenRepository`](luat-va-bang.md#tokenrepositoryjava). Các mã truy cập cho chương trình khác gọi vào.
- **Dòng 37.** `accounts`: [`AccountRepository`](luat-va-bang.md#accountrepositoryjava). Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng.
- **Dòng 38.** `cluster`: [`Cluster`](../cluster/mot-may.md#clusterjava). Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính.

### `TokenService.Created`

- `secret`: chuỗi để dán vào chương trình, sau này không xem lại được

```java 34
public record Created(ApiToken token, String secret) {}
```

### `TokenService.list`

*Ai gọi: [`TokenService.create`](#tokenservicecreate), [`TokenController.list`](api-va-bao-ve.md#tokencontrollerlist).*

```java 46
public List<ApiToken> list(Account owner) {
    return tokens.findByAccountIdOrderByIdDesc(owner.id());
}
```

### `TokenService.create`

- `days`: dùng được bao nhiêu ngày, null là không hết hạn

*Ai gọi: [`TokenController.create`](api-va-bao-ve.md#tokencontrollercreate).*

```java 51
@Transactional
public Created create(Account owner, String rawName, Integer days) {
    String name = Names.display(rawName, "");
    check(!name.isEmpty(), "Hãy đặt tên để sau này nhớ token này dùng ở đâu");
    check(days == null || days >= 1 && days <= LONGEST_DAYS, "Thời hạn phải từ 1 đến %d ngày", LONGEST_DAYS);
    check(list(owner).size() < MOST, "Mỗi người có tối đa %d token, hãy xóa bớt token cũ", MOST);
    String secret = secret();
    LocalDateTime now = LocalDateTime.now();
    return new Created(
            tokens.save(new ApiToken(
                    null, owner.id(), name, hash(secret), now, days == null ? null : now.plusDays(days), null)),
            secret);
}
```

- **Dòng 51.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 53.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 54.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 61.** `days == null ? null : now.plusDays(days)`: Để trống là không hết hạn.

### `TokenService.secret`

*Ai gọi: [`TokenService.create`](#tokenservicecreate).*

```java 65
private static String secret() {
    byte[] random = new byte[32];
    RANDOM.nextBytes(random);
    return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
}
```

- **Dòng 66.** `byte[] random = new byte[32];`: 256 bit ngẫu nhiên, không thể đoán.

### `TokenService.delete`

*Ai gọi: [`TokenController.delete`](api-va-bao-ve.md#tokencontrollerdelete).*

```java 71
@Transactional
public void delete(Account owner, long id) {
    tokens.delete(find(owner, id));
}
```

- **Dòng 71.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `TokenService.find`

*Ai gọi: [`TokenService.delete`](#tokenservicedelete), [`TokenController.delete`](api-va-bao-ve.md#tokencontrollerdelete).*

```java 76
public ApiToken find(Account owner, long id) {
    return tokens.findById(id)
            .filter(token -> token.accountId() == owner.id())
            .orElseThrow(() -> missing("Token này không còn"));
}
```

### `TokenService.isOurs`

Chuỗi này do máy chủ này sinh ra, không phải JWT của nơi khác.

*Ai gọi: [`AccessFilter.owner`](api-va-bao-ve.md#accessfilterowner).*

```java 83
public static boolean isOurs(String secret) {
    return secret.startsWith(PREFIX);
}
```

### `TokenService.owner`

Chủ của token, rỗng nếu token sai, hết hạn hoặc chủ đang bị khóa.

*Ai gọi: [`AccessFilter.owner`](api-va-bao-ve.md#accessfilterowner).*

```java 88
public Optional<String> owner(String secret) {
    LocalDateTime now = LocalDateTime.now();
    ApiToken token = tokens.findByHash(hash(secret))
            .filter(found -> found.expiresAt() == null || found.expiresAt().isAfter(now))
            .orElse(null);
    if (token == null) {
        return Optional.empty();
    }
    // Ghi lại lúc dùng, nhưng chương trình gọi liên tục thì mỗi phút ghi một lần là đủ. Máy phụ chỉ trả lời
    // /actuator và không ghi được gì.
    boolean recorded = token.lastUsed() != null && !token.lastUsed().isBefore(now.minusMinutes(1));
    if (!recorded && cluster.leading()) {
        tokens.used(token.id(), now);
    }
    Optional<Account> owner = accounts.findById(token.accountId()).filter(account -> !account.disabled());
    owner.ifPresent(account -> RequestCache.put("account " + account.username(), owner));
    return owner.map(Account::username);
}
```

- **Dòng 90.** `tokens.findByHash(hash(secret))`: Bảng chỉ có bản băm. Trộm được cả cơ sở dữ liệu cũng không dùng được token nào.
- **Dòng 94.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 98.** `!token.lastUsed().isBefore(now.minusMinutes(1))`: Mới ghi trong một phút qua thì thôi.
- **Dòng 99.** `if (!recorded && cluster.leading()) {`: Chỉ máy chính được ghi.
- **Dòng 103.** `RequestCache.put("account " + account.username(), owner)`: Đã đọc tài khoản rồi thì để dành, phần xét quyền ngay sau đó khỏi hỏi lại.

### `TokenService.hash`

Token là chuỗi ngẫu nhiên dài nên băm nhanh là đủ, không cần cố ý làm chậm như mật khẩu.

*Ai gọi: [`TokenService.create`](#tokenservicecreate), [`TokenService.owner`](#tokenserviceowner).*

```java 108
private static String hash(String secret) {
    try {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
        throw new IllegalStateException(e);
    }
}
```

- **Dòng 111.** `MessageDigest.getInstance("SHA-256")`: Mật khẩu người đặt thì ngắn, dễ đoán, nên phải băm chậm. Chuỗi 256 bit ngẫu nhiên thì băm nhanh là đủ.

### `TokenService.tokens`

```java 36
private final TokenRepository tokens;
```

### `TokenService.accounts`

```java 37
private final AccountRepository accounts;
```

### `TokenService.cluster`

```java 38
private final Cluster cluster;
```

### `TokenService.TokenService`

```java 40
TokenService(TokenRepository tokens, AccountRepository accounts, Cluster cluster) {
    this.tokens = tokens;
    this.accounts = accounts;
    this.cluster = cluster;
}
```

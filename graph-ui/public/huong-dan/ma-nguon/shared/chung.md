# Toàn bộ module

Thuộc module [`shared`](../shared.md).

Trang này có 17 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`shared/package-info.java`](#sharedpackage-infojava) | Khai báo package | Những kiểu mà miền nào cũng cần: lỗi báo cho người dùng, phân trang, đặt tên, lịch chạy, mã hóa. |
| [`Cron.java`](#cronjava) | Lớp | Lịch chạy định kỳ, viết theo kiểu cron của Spring: giây phút giờ ngày tháng thứ. |
| [`LogTrace.java`](#logtracejava) | Lớp | Dấu gắn vào mọi dòng nhật ký, để từ một dòng lần ra được cả chuỗi việc: nó thuộc yêu cầu HTTP nào hay tác vụ nào, và của ai. |
| [`Names.java`](#namesjava) | Lớp | Kiểm tra và tìm theo tên. |
| [`Page.java`](#pagejava) | Record | Một trang của danh sách. |
| [`Paging.java`](#pagingjava) | Record | Trang muốn xem. |
| [`Secrets.java`](#secretsjava) | Bean | Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI. |
| [`WordTokenizer.java`](#wordtokenizerjava) | Lớp | Tách chữ thành từ để tìm kiếm, không phân biệt hoa thường và dấu: gõ "nguyen" ra cả "Nguyễn". |
| [`WriteBehind.java`](#writebehindjava) | Lớp | Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải chờ ổ đĩa cho từng dòng. |
| [`shared/error/package-info.java`](#sharederrorpackage-infojava) | Khai báo package | Cách mọi miền báo lỗi. |
| [`CodedError.java`](#codederrorjava) | Interface | Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc. |
| [`DomainException.java`](#domainexceptionjava) | Loại lỗi | Yêu cầu không làm được. |
| [`ErrorCode.java`](#errorcodejava) | Enum | Lỗi thuộc loại nào. |
| [`shared/paging/package-info.java`](#sharedpagingpackage-infojava) | Khai báo package | Yêu cầu lấy trang và kết quả của một trang. |
| [`shared/runtime/package-info.java`](#sharedruntimepackage-infojava) | Khai báo package | Tiện ích lúc chạy tác vụ, gồm lịch chạy, truy vết và gom các lần ghi. |
| [`shared/security/package-info.java`](#sharedsecuritypackage-infojava) | Khai báo package | Bảo vệ thông tin đăng nhập của nguồn dữ liệu và nhà cung cấp AI. |
| [`shared/text/package-info.java`](#sharedtextpackage-infojava) | Khai báo package | Kiểm tra tên và tách từ trong văn bản tìm kiếm. |

## `shared/package-info.java`

Những kiểu mà miền nào cũng cần: lỗi báo cho người dùng, phân trang, đặt tên, lịch chạy, mã hóa. Không có luật nghiệp vụ nào ở đây, và không gì ở đây biết tới HTTP. Riêng lỗi nằm ở `shared::error`, vì `store` chỉ được dùng chừng đó.

```java 12
@ApplicationModule(allowedDependencies = {})
package vn.graphplatform.shared;
```

- **Dòng 12.** [`@ApplicationModule`](../annotation.md#applicationmodule) Miền này độc lập với các miền khác của ứng dụng.

## `shared/paging/package-info.java`

Yêu cầu lấy trang và kết quả của một trang.

```java 2
@NamedInterface("paging")
package vn.graphplatform.shared.paging;
```

## `shared/runtime/package-info.java`

Tiện ích lúc chạy tác vụ, gồm lịch chạy, truy vết và gom các lần ghi.

```java 2
@NamedInterface("runtime")
package vn.graphplatform.shared.runtime;
```

## `shared/security/package-info.java`

Bảo vệ thông tin đăng nhập của nguồn dữ liệu và nhà cung cấp AI.

```java 2
@NamedInterface("security")
package vn.graphplatform.shared.security;
```

## `shared/text/package-info.java`

Kiểm tra tên và tách từ trong văn bản tìm kiếm.

```java 2
@NamedInterface("text")
package vn.graphplatform.shared.text;
```

## `Cron.java`

*Lớp, 38 dòng, `shared/runtime/Cron.java`.*

Lịch chạy định kỳ, viết theo kiểu cron của Spring: giây phút giờ ngày tháng thứ.

*Cron* là cách viết lịch có từ thời Unix. Kiểu của Spring có sáu phần: giây, phút, giờ, ngày, tháng, thứ.

| Viết | Nghĩa |
|---|---|
| `0 0 2 * * *` | 2 giờ sáng mỗi ngày |
| `0 30 8 * * MON-FRI` | 8 giờ 30, thứ hai tới thứ sáu |
| `0 */15 * * * *` | Mỗi 15 phút |

Dùng ở lịch sao lưu ([`BackupPlans`](../operations/sao-luu.md#backupplansjava)) và lịch nhập dữ liệu ([`ImportService`](../ingest/viec-nhap.md#importservicejava)).

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Việc theo lịch: `CronExpression` (đọc biểu thức lịch như `0 0 2 * * *`).

### Khai báo

```java 11
public final class Cron {
    private static final Duration SHORTEST = Duration.ofMinutes(5);

    private Cron() {}
```

- **Dòng 12.** `SHORTEST`: một khoảng thời gian. `static final`: hằng số, cả lớp dùng chung một giá trị.

### `Cron.next`

Lần chạy kế tiếp sau một thời điểm. Báo lỗi nếu viết sai, không bao giờ chạy, hoặc chạy quá dày.

*Ai gọi: [`ImportRunService.startPlanned`](../ingest/viec-nhap.md#importrunservicestartplanned), [`ImportService.save`](../ingest/viec-nhap.md#importservicesave), [`BackupPlans.save`](../operations/sao-luu.md#backupplanssave), [`BackupPlans.startPlanned`](../operations/sao-luu.md#backupplansstartplanned).*

```java 17
public static LocalDateTime next(String expression, LocalDateTime after) {
    CronExpression cron;
    try {
        cron = CronExpression.parse(expression == null ? "" : expression.strip());
    } catch (IllegalArgumentException e) {
        throw bad(
                "Lịch '%s' viết sai, cần sáu phần: giây phút giờ ngày tháng thứ, "
                        + "ví dụ '0 0 2 * * *' là 2 giờ sáng mỗi ngày",
                expression);
    }
    LocalDateTime next = cron.next(after);
    check(next != null, "Lịch '%s' không bao giờ chạy", expression);
    LocalDateTime second = cron.next(next);
    check(
            second == null
                    || !Duration.between(next, second).minus(SHORTEST).isNegative(),
            "Lịch '%s' chạy quá dày, hai lần phải cách nhau ít nhất %d phút",
            expression,
            SHORTEST.toMinutes());
    return next;
}
```

- **Dòng 20.** `expression == null ? "" : expression.strip()`: Chưa nhập gì thì coi như chữ rỗng, để cùng đi vào câu báo lỗi bên dưới. `strip` của `String`: bỏ dấu cách ở hai đầu. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 21.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 28.** `check(next != null`: Viết đúng nhưng không có ngày nào như vậy, ví dụ ngày 30 tháng 2.
- **Dòng 29.** `LocalDateTime second = cron.next(next);`: Tính thêm lần thứ hai để biết hai lần cách nhau bao xa.
- **Dòng 32.** `.minus(SHORTEST).isNegative()`: Khoảng cách trừ 5 phút mà âm là dày quá. Lưu ý chỉ đo hai lần kế tiếp. `between` của `Duration`: khoảng giữa hai thời điểm.

## `LogTrace.java`

*Lớp, 85 dòng, `shared/runtime/LogTrace.java`.*

Dấu gắn vào mọi dòng nhật ký, để từ một dòng lần ra được cả chuỗi việc: nó thuộc yêu cầu HTTP nào hay tác vụ nào, và của ai. Dấu đi theo luồng đang chạy (MDC của SLF4J), nên việc chuyển sang luồng khác phải mang nó theo bằng `carry`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `Callable` (một việc có trả về kết quả).

### Khai báo

```java 12
public final class LogTrace {
    private static final String TRACE = "trace";
    private static final String USER = "user";
```

### `LogTrace.Scope`

Đóng lại thì dấu trở về như trước lúc mở.

```java 17
@FunctionalInterface
public interface Scope extends AutoCloseable {
    @Override
    void close();
}
```

- **Dòng 17.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 18.** `extends`: `AutoCloseable`.
- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 20.** `close`. Hiện chưa có chỗ nào gọi qua hợp đồng này.

### `LogTrace.start`

- `trace`: mã của yêu cầu, hoặc tên của việc chạy nền như `task-12`

*Ai gọi: [`LiveImports.runAfter`](../ingest/viec-nhap.md#liveimportsrunafter), [`TaskRunner.runTraced`](../task/tac-vu.md#taskrunnerruntraced), [`RequestTraceFilter.doFilterInternal`](../web/http.md#requesttracefilterdofilterinternal). Kiểm thử gọi thẳng: `LogTraceTest`.*

```java 26
public static Scope start(String trace) {
    return with(TRACE, trace);
}
```

### `LogTrace.as`

Việc trong khoảng này là của người khác với bên ngoài.

*Ai gọi: [`CurrentUser.with`](../auth/hop-dong.md#currentuserwith), [`AccessFilter.doFilterInternal`](../auth/api-va-bao-ve.md#accessfilterdofilterinternal).*

```java 31
public static Scope as(String username) {
    return with(USER, username);
}
```

### `LogTrace.with`

*Ai gọi: [`LogTrace.start`](#logtracestart), [`LogTrace.as`](#logtraceas).*

```java 35
private static Scope with(String key, String value) {
    Map<String, String> before = MDC.getCopyOfContextMap();
    MDC.put(key, value);
    return () -> restore(before);
}
```

- **Dòng 38.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `LogTrace.restore`

*Ai gọi: [`LogTrace.with`](#logtracewith), [`LogTrace.carry`](#logtracecarry).*

```java 41
private static void restore(Map<String, String> marks) {
    if (marks == null) {
        MDC.clear();
    } else {
        MDC.setContextMap(marks);
    }
}
```

### `LogTrace.current`

Mã của việc đang chạy, null nếu không thuộc việc nào.

*Ai gọi: [`Forwarder.copy`](../cluster/chuyen-tiep.md#forwardercopy), [`LogTrace.failureMessage`](#logtracefailuremessage). Kiểm thử gọi thẳng: `LogTraceTest`.*

```java 50
public static String current() {
    return MDC.get(TRACE);
}
```

### `LogTrace.failureMessage`

Câu báo cho người dùng khi gặp lỗi không lường trước. Chi tiết chỉ nằm trong nhật ký, tìm được bằng mã này.

*Ai gọi: [`ImportRunner.failed`](../ingest/viec-nhap.md#importrunnerfailed), [`LiveImports.attempt`](../ingest/viec-nhap.md#liveimportsattempt), [`TaskRunner.fail`](../task/tac-vu.md#taskrunnerfail), [`EventStream.fail`](../web/http.md#eventstreamfail), [`ApiErrors.unexpected`](../web/http.md#apierrorsunexpected). Kiểm thử gọi thẳng: `LogTraceTest`.*

```java 55
public static String failureMessage() {
    String trace = current();
    return "Máy chủ gặp lỗi, xem chi tiết trong nhật ký" + (trace == null ? "" : " với mã " + trace);
}
```

- **Dòng 56.** [`LogTrace.current`](#logtracecurrent): Mã của việc đang chạy, null nếu không thuộc việc nào.

### `LogTrace.install`

Lưu ngữ cảnh ghi nhật ký của luồng nhận việc. Khi thoát khối try, khôi phục đúng ngữ cảnh trước đó.

```java 60
private static Scope install(Map<String, String> marks) {
    Map<String, String> before = MDC.getCopyOfContextMap();
    restore(marks);
    return () -> restore(before);
}
```

### `LogTrace.carry (Runnable)`

Chụp mã yêu cầu trước khi chuyển việc sang luồng hỗ trợ. Phương thức này chỉ mang thông tin ghi nhật ký.

```java 67
public static Runnable carry(Runnable work) {
    Map<String, String> marks = MDC.getCopyOfContextMap();
    return () -> {
        try (Scope _ = install(marks)) {
            work.run();
        }
    };
}
```

### `LogTrace.carry`

Việc này chạy trên luồng khác nhưng nhật ký của nó vẫn mang dấu của luồng hiện tại.

*Ai gọi: [`CurrentUser.carry`](../auth/hop-dong.md#currentusercarry). Kiểm thử gọi thẳng: `LogTraceTest`.*

```java 77
public static <T> Callable<T> carry(Callable<T> work) {
    Map<String, String> marks = MDC.getCopyOfContextMap();
    return () -> {
        try (Scope _ = install(marks)) {
            return work.call();
        }
    };
}
```

- **Dòng 79.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 80.** Khi đóng Scope, ngữ cảnh nhật ký cũ của luồng được phục hồi kể cả khi công việc ném lỗi.

### `LogTrace.LogTrace`

```java 23
private LogTrace() {}
```

## `Names.java`

*Lớp, 150 dòng, `shared/text/Names.java`.*

Kiểm tra và tìm theo tên.

Mọi chuyện về tên: đặt có hợp lệ không, tìm không dấu, gợi ý khi gõ sai. Nằm ở `shared` vì hầu hết module đều cần.

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

### Khai báo

```java 17
public final class Names {
    /** Khác nhau quá một phần ba số chữ cái thì coi như hai tên khác hẳn. */
    private static final double CLOSE = 0.34;

    private static final int LONGEST_COMPARED = 100;
    private static final int LONGEST_DISPLAY = 48;

    private Names() {}
```

### `Names.code`

Tên dùng trong địa chỉ web: chữ thường không dấu, số, gạch dưới.

*Ai gọi: [`GraphService.add`](../catalog/dich-vu.md#graphserviceadd), [`SpaceService.create`](../catalog/dich-vu.md#spaceservicecreate), [`SchemaTemplateService.create`](../schema/dich-vu.md#schematemplateservicecreate).*

```java 27
public static String code(String what, String name) {
    check(
            name != null && name.matches("[a-z][a-z0-9_]{0,47}"),
            "Tên %s phải bắt đầu bằng chữ thường, chỉ gồm chữ thường không dấu, số và gạch dưới, tối đa 48 ký tự",
            what);
    return name;
}
```

- **Dòng 28.** [`DomainException.check`](#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 29.** `[a-z][a-z0-9_]{0,47}`: Một chữ thường, rồi tới 47 chữ thường, số hoặc gạch dưới. Tên này nằm trên địa chỉ web nên không được có dấu hay khoảng trắng. `matches` của `String`: cả chuỗi có đúng mẫu không.

### `Names.display`

Tên để hiển thị. Bỏ trống thì dùng `fallback`.

*Ai gọi: [`AccountService.account`](../auth/dich-vu.md#accountserviceaccount), [`AccountService.update`](../auth/dich-vu.md#accountserviceupdate), [`AccountService.updateProfile`](../auth/dich-vu.md#accountserviceupdateprofile), [`RoleService.save`](../auth/dich-vu.md#roleservicesave), [`TokenService.create`](../auth/dich-vu.md#tokenservicecreate), [`GraphService.rename`](../catalog/dich-vu.md#graphservicerename) và 6 chỗ khác.*

```java 36
public static String display(String text, String fallback) {
    String name = text == null || text.isBlank() ? fallback : text.strip();
    check(name.length() <= LONGEST_DISPLAY, "Tên hiển thị dài tối đa %d ký tự", LONGEST_DISPLAY);
    return name;
}
```

- **Dòng 37.** `isBlank` của `String`: trống hoặc toàn dấu cách.

### `Names.numbered`

Tên đã có người dùng thì thêm số: `Nhân sự (2)`. Tên dài thì cắt bớt để vẫn đủ chỗ cho số.

*Ai gọi: [`DatasourceService.saveForJob`](../ingest/nguon-khai-bao.md#datasourceservicesaveforjob).*

```java 43
public static String numbered(String display, int number) {
    String suffix = " (" + number + ")";
    return display.substring(0, Math.min(display.length(), LONGEST_DISPLAY - suffix.length())) + suffix;
}
```

- **Dòng 45.** `min` của `Math`: lấy số nhỏ hơn.

### `Names.note`

Mô tả tự do, để trống cũng được.

*Ai gọi: [`AccountService.account`](../auth/dich-vu.md#accountserviceaccount), [`AccountService.update`](../auth/dich-vu.md#accountserviceupdate), [`AccountService.updateProfile`](../auth/dich-vu.md#accountserviceupdateprofile), [`RoleService.save`](../auth/dich-vu.md#roleservicesave), [`SpaceService.create`](../catalog/dich-vu.md#spaceservicecreate), [`SpaceService.update`](../catalog/dich-vu.md#spaceserviceupdate).*

```java 49
public static String note(String text) {
    String note = text == null ? "" : text.strip();
    check(note.length() <= 500, "Mô tả dài tối đa 500 ký tự");
    return note;
}
```

### `Names.search`

Những mục có tên chứa `query`, không phân biệt hoa thường. Gõ không dấu thì tìm bất kể dấu, "ha noi" ra cả "Hà Nội"; gõ có dấu thì tìm đúng dấu đó. Bỏ trống `query` thì giữ hết.

*Ai gọi: [`DocumentController.page`](../ai/tai-lieu.md#documentcontrollerpage), [`AccountService.list`](../auth/dich-vu.md#accountservicelist), [`GraphController.page`](../catalog/dich-vu.md#graphcontrollerpage), [`SpaceController.page`](../catalog/dich-vu.md#spacecontrollerpage), [`DatasourceController.page`](../ingest/nguon-khai-bao.md#datasourcecontrollerpage), [`ImportController.page`](../ingest/viec-nhap.md#importcontrollerpage) và 8 chỗ khác. Kiểm thử gọi thẳng: `NamesTest`.*

```java 59
public static <T> List<T> search(List<T> items, String query, Function<T, String> name) {
    if (query == null || query.isBlank()) {
        return items;
    }
    String wanted = tidy(query.strip());
    boolean anyMark = !plain(wanted).equals(wanted);
    return items.stream()
            .filter(item -> {
                String text = tidy(name.apply(item));
                return (anyMark ? text : plain(text)).contains(wanted);
            })
            .toList();
}
```

- **Dòng 63.** [`Names.tidy`](#namestidy): Một chữ có dấu có thể viết bằng hai cách trong máy, nên đưa về cùng một cách trước khi so.
- **Dòng 64.** `boolean anyMark = !plain(wanted).equals(wanted);`: Bỏ dấu đi mà khác tức là người dùng có gõ dấu. Khi đó `hà` không ra `hạ`.
- **Dòng 65.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 66.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 68.** `(anyMark ? text : plain(text)).contains(wanted)`: Gõ không dấu thì bỏ dấu cả bên dữ liệu rồi mới so.
- **Dòng 70.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `Names.matcher`

Tra ngược: chữ trong dữ liệu là những tên nào trong số tên người dùng đã gõ. Cùng quy tắc với `search`, nhưng phải khớp trọn tên.

Dùng khi phải so **rất nhiều** dữ liệu với vài tên đã gõ. Chuẩn bị sẵn bảng tra một lần, sau đó mỗi dòng dữ liệu chỉ là một lần tra.

- Trả về: nhận chữ trong dữ liệu, trả về các tên khớp, viết như lúc gõ

*Ai gọi: [`OneStepQuestion`](../ai/viet-cau.md#onestepquestion-tạo), [`NameSearch.mentioned`](../query/lich-su.md#namesearchmentioned). Kiểm thử gọi thẳng: `NamesTest`.*

```java 79
public static Function<String, List<String>> matcher(Collection<String> typed) {
    Map<String, List<String>> exact = typed.stream().collect(Collectors.groupingBy(Names::tidy));
    Map<String, List<String>> bare = typed.stream()
            .filter(name -> bare(name).equals(tidy(name)))
            .collect(Collectors.groupingBy(Names::bare));
    return actual -> {
        String name = tidy(actual.strip());
        return Stream.concat(
                        exact.getOrDefault(name, List.of()).stream(),
                        bare.isEmpty() ? Stream.empty() : bare.getOrDefault(plain(name), List.of()).stream())
                .distinct()
                .toList();
    };
}
```

- **Dòng 80.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `groupingBy` của `Collectors`: chia nhóm theo một giá trị. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 82.** `filter(name -> bare(name).equals(tidy(name)))`: Chỉ những tên gõ không dấu mới được so theo kiểu bỏ dấu.
- **Dòng 86.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 87.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 88.** `bare.isEmpty() ? Stream.empty()`: Ai cũng gõ có dấu thì khỏi bỏ dấu cho từng dòng dữ liệu, việc đó tốn thời gian.
- **Dòng 89.** `distinct` của `Stream`: bỏ phần tử trùng.

### `Names.bare`

Chữ thường đã bỏ dấu: "Đồ thị" thành "do thi".

*Ai gọi: [`GeneralQuestion.rest`](../ai/viet-cau.md#generalquestionrest), [`OneStepQuestion.along`](../ai/viet-cau.md#onestepquestionalong), [`Names.matcher`](#namesmatcher), [`Names.loose`](#namesloose).*

```java 95
public static String bare(String text) {
    return plain(tidy(text));
}
```

### `Names.hint`

Lời gợi ý khi gõ tên không có: ". Tên gần giống: 'họ_tên'", hoặc rỗng nếu chẳng có tên nào giống. Gần giống là khác dấu, khác hoa thường, thừa thiếu vài chữ cái, hoặc tên này nằm trong tên kia.

Nhờ hàm này, gõ sai tên thì câu báo lỗi nói luôn tên đúng: "Chưa khai báo loại đỉnh 'nguoi'. Tên gần giống: 'Người'".

*Ai gọi: [`Functions.verify`](../query/gia-tri.md#functionsverify), [`SearchStrategy.family`](../query/gremlin.md#searchstrategyfamily), [`Schema.property`](../schema/kieu.md#schemaproperty), [`Schema.alive`](../schema/kieu.md#schemaalive). Kiểm thử gọi thẳng: `NamesTest`.*

```java 103
public static String hint(String wanted, Collection<String> names) {
    String word = loose(wanted);
    List<String> close = names.stream()
            .filter(name -> distance(word, loose(name)) <= CLOSE)
            .sorted(Comparator.comparingDouble(name -> distance(word, loose(name))))
            .limit(3)
            .toList();
    return close.isEmpty() ? "" : ". Tên gần giống: '" + String.join("', '", close) + "'";
}
```

- **Dòng 106.** [`Names.distance`](#namesdistance): Từ 0 là như nhau tới 1 là khác hẳn.
- **Dòng 107.** `sorted` của `Stream`: sắp thứ tự. `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 108.** `.limit(3)`: Nhiều hơn ba gợi ý thì không ai đọc. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 110.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `Names.loose`

*Ai gọi: [`Names.hint`](#nameshint).*

```java 113
private static String loose(String name) {
    return bare(name).replaceAll("[\\s_-]+", "_");
}
```

- **Dòng 114.** `replaceAll("[\\s_-]+", "_")`: Coi khoảng trắng, gạch dưới, gạch ngang là một. `replaceAll` của `String`: thay mọi chỗ khớp mẫu.

### `Names.distance`

Từ 0 là như nhau tới 1 là khác hẳn.

*Ai gọi: [`Names.hint`](#nameshint).*

```java 118
private static double distance(String a, String b) {
    int longest = Math.max(a.length(), b.length());
    if (Math.min(a.length(), b.length()) >= 3 && (a.contains(b) || b.contains(a))) {
        return CLOSE * (longest - Math.min(a.length(), b.length())) / longest;
    }
    if (longest > LONGEST_COMPARED) {
        return 1;
    }
    // Khoảng cách Levenshtein: ít nhất phải thêm, bớt, đổi mấy chữ cái để chữ này thành chữ kia.
    int[] row = IntStream.rangeClosed(0, b.length()).toArray();
    for (int i = 1; i <= a.length(); i++) {
        int corner = row[0];
        row[0] = i;
        for (int j = 1; j <= b.length(); j++) {
            int changed = corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
            corner = row[j];
            row[j] = Math.min(changed, 1 + Math.min(row[j], row[j - 1]));
        }
    }
    return longest == 0 ? 0 : (double) row[b.length()] / longest;
}
```

- **Dòng 119.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 120.** `a.contains(b) || b.contains(a)`: "Người" nằm trong "Người bệnh" thì chắc chắn là gần. Kết quả luôn dưới ngưỡng `CLOSE`.
- **Dòng 127.** `int[] row = IntStream.rangeClosed(0, b.length()).toArray();`: Thuật toán đúng cần bảng hai chiều, nhưng mỗi hàng chỉ nhìn hàng ngay trên. Giữ một hàng là đủ.
- **Dòng 132.** Cách đi chéo: hai chữ giống nhau thì không tốn gì, khác nhau thì tốn một lần đổi.
- **Dòng 134.** `Math.min(changed, 1 + Math.min(row[j], row[j - 1]))`: Chọn rẻ nhất trong ba: đổi, bớt, thêm.
- **Dòng 137.** `(double) row[b.length()] / longest`: Chia cho độ dài, vì sai một chữ trong tên ba chữ nặng hơn sai một chữ trong tên hai mươi chữ.

### `Names.tidy`

Một chữ có dấu có thể viết bằng hai cách trong máy, nên đưa về cùng một cách trước khi so.

*Ai gọi: [`Names.search`](#namessearch), [`Names.matcher`](#namesmatcher), [`Names.bare`](#namesbare).*

```java 141
private static String tidy(String text) {
    return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
}
```

- **Dòng 142.** `Normalizer.Form.NFC`: Chữ `ế` có thể là một ký tự, hoặc là `e` cộng hai dấu rời. Mắt nhìn như nhau, máy so thì khác. NFC gộp lại thành một. `toLowerCase` của `String`: đổi về chữ thường. `normalize` của `Normalizer`: tách chữ có dấu thành chữ và dấu riêng, để bỏ dấu.

### `Names.plain`

*Ai gọi: [`Names.search`](#namessearch), [`Names.matcher`](#namesmatcher), [`Names.bare`](#namesbare).*

```java 145
private static String plain(String text) {
    return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .replace('đ', 'd');
}
```

- **Dòng 146.** `Normalizer.Form.NFD`: Tách ngược lại: chữ gốc và dấu rời nhau.
- **Dòng 147.** `replaceAll("\\p{M}+", "")`: `\p{M}` là mọi ký tự dấu. Xóa đi còn chữ gốc.
- **Dòng 148.** `replace('đ', 'd')`: `đ` là một chữ riêng chứ không phải `d` thêm dấu, nên phải đổi tay.

## `Page.java`

*Record, 25 dòng, `shared/paging/Page.java`.*

Một trang của danh sách.

Chữ `<T>` là *kiểu tổng quát*: `Page<Graph>` là trang các đồ thị, `Page<Account>` là trang các tài khoản, cùng một code.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Function` (một vào, một ra).

### Khai báo

```java 7
public record Page<T>(List<T> records, long total, long current, long size, long pages) {
```

- **Dòng 7.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Page.of`

*Ai gọi: [`DocumentService.page`](../ai/tai-lieu.md#documentservicepage), [`ProposalService.page`](../ai/rut-trich.md#proposalservicepage), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AuditLog.page`](../operations/nhat-ky.md#auditlogpage), [`BackupService.page`](../operations/sao-luu.md#backupservicepage), [`QueryLog.page`](../query/hop-dong.md#querylogpage) và 2 chỗ khác.*

```java 8
public static <T> Page<T> of(List<T> records, long total, Paging paging) {
    long size = paging.all() ? total : paging.size();
    return new Page<>(
            records, total, paging.all() ? 1 : paging.page(), size, size == 0 ? 0 : (total + size - 1) / size);
}
```

- **Dòng 11.** `(total + size - 1) / size`: Chia làm tròn lên. 21 dòng, mỗi trang 10 dòng, là 3 trang.

### `Page.cut`

Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ.

*Ai gọi: [`DocumentController.page`](../ai/tai-lieu.md#documentcontrollerpage), [`AccountController.page`](../auth/api-va-bao-ve.md#accountcontrollerpage), [`GraphController.page`](../catalog/dich-vu.md#graphcontrollerpage), [`SpaceController.page`](../catalog/dich-vu.md#spacecontrollerpage), [`DatasourceController.page`](../ingest/nguon-khai-bao.md#datasourcecontrollerpage), [`ImportController.page`](../ingest/viec-nhap.md#importcontrollerpage) và 8 chỗ khác.*

```java 15
public static <T> Page<T> cut(List<T> all, Paging paging) {
    List<T> records = paging.all()
            ? all
            : all.stream().skip(paging.offset()).limit(paging.size()).toList();
    return of(records, all.size(), paging);
}
```

- **Dòng 18.** `skip(paging.offset()).limit(paging.size())`: Bỏ qua các trang trước, lấy đúng một trang. `skip` của `Stream`: bỏ qua từng ấy phần tử đầu.

### `Page.map`

*Ai gọi: [`DocumentController.page`](../ai/tai-lieu.md#documentcontrollerpage), [`DocumentController.chunks`](../ai/tai-lieu.md#documentcontrollerchunks), [`ProposalController.page`](../ai/rut-trich.md#proposalcontrollerpage), [`AlgorithmService.runs`](../algorithm/dich-vu.md#algorithmserviceruns), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AccountController.page`](../auth/api-va-bao-ve.md#accountcontrollerpage) và 13 chỗ khác.*

```java 22
public <R> Page<R> map(Function<? super T, ? extends R> change) {
    return new Page<>(records.stream().<R>map(change).toList(), total, current, size, pages);
}
```

- **Dòng 22.** `Function<? super T, ? extends R> change`: Đổi từng dòng sang dạng khác, giữ nguyên các con số của trang. Ví dụ đổi `Account` thành bản không có mật khẩu.
- **Dòng 23.** `map` của `Stream`: đổi từng phần tử thành thứ khác.

## `Paging.java`

*Record, 17 dòng, `shared/paging/Paging.java`.*

Trang muốn xem. Cỡ trang -1 là lấy hết. Tham số để trống thì lấy trang đầu, mỗi trang 10 dòng.

### Khai báo

```java 4
public record Paging(Integer page, Integer size) {
```

- **Dòng 4.** `Integer page, Integer size`: `Integer` chứ không phải `int`, vì cần phân biệt "không gửi" (`null`) với số 0.

### `Paging (tạo)`

*Ai gọi: [`SimilarService.lastPreparing`](../algorithm/dich-vu.md#similarservicelastpreparing), [`GraphActivityService.graphs`](../operations/theo-doi.md#graphactivityservicegraphs), [`PagingArgument.resolveArgument`](../web/http.md#pagingargumentresolveargument). Kiểm thử gọi thẳng: `BackupTest`.*

```java 5
public Paging {
    page = page == null || page < 1 ? 1 : page;
    size = size == null || size == 0 ? 10 : size;
}
```

- **Dòng 6.** `page = page == null || page < 1 ? 1 : page;`: Constructor rút gọn của record: sửa giá trị trước khi cất vào.

### `Paging.all`

*Ai gọi: [`DocumentService.page`](../ai/tai-lieu.md#documentservicepage), [`ProposalService.page`](../ai/rut-trich.md#proposalservicepage), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AuditLog.page`](../operations/nhat-ky.md#auditlogpage), [`BackupService.page`](../operations/sao-luu.md#backupservicepage), [`GraphActivityService.graphs`](../operations/theo-doi.md#graphactivityservicegraphs) và 5 chỗ khác.*

```java 10
public boolean all() {
    return size < 0;
}
```

### `Paging.offset`

*Ai gọi: [`DocumentService.page`](../ai/tai-lieu.md#documentservicepage), [`ProposalService.page`](../ai/rut-trich.md#proposalservicepage), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AlgorithmService.ofLabel`](../algorithm/dich-vu.md#algorithmserviceoflabel), [`AuditLog.page`](../operations/nhat-ky.md#auditlogpage), [`BackupService.page`](../operations/sao-luu.md#backupservicepage) và 3 chỗ khác.*

```java 14
public long offset() {
    return all() ? 0 : (page - 1L) * size;
}
```

- **Dòng 15.** `(page - 1L) * size`: Chữ `L` ép tính bằng `long`. Tính bằng `int` thì trang rất lớn bị tràn số thành âm.

## `Secrets.java`

*Bean, 76 dòng, `shared/security/Secrets.java`.*

Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI. Chìa để giải mã nằm ngoài cơ sở dữ liệu, nên ai chỉ lấy được bản sao của cơ sở dữ liệu thì không đọc được.

Mật khẩu **người dùng** được *băm*: không ai đọc ngược lại được, xem [`PasswordVerifier`](../auth/dich-vu.md#passwordverifierjava). Mật khẩu của **nguồn dữ liệu** thì khác: máy chủ phải dùng lại nó để đăng nhập, nên phải *mã hóa* và giải mã được.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file), `StandardOpenOption` (lựa chọn khi mở file), `PosixFilePermissions` (quyền đọc ghi file trên Linux).
- Mã hóa: `SecretKeySpec` (khóa mã hóa làm từ mảng byte).
- Spring Security: `AesGcmBytesEncryptor` (mã hóa AES có kiểm toàn vẹn), `BytesEncryptor` (mã hóa và giải mã byte), `KeyGenerators` (sinh chuỗi ngẫu nhiên an toàn).

### Khai báo

```java 23
@Component
public class Secrets {
    private static final int KEY_BYTES = 32;

    private final BytesEncryptor cipher;
```

- **Dòng 23.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** `private static final int KEY_BYTES = 32;`: 32 byte là 256 bit, cỡ lớn nhất của AES.
- **Dòng 27.** `cipher`: mã hóa và giải mã byte. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `Secrets (tạo)`

- `key`: 32 byte viết dạng base64; để trống thì tự sinh một lần rồi cất vào `file`

*Kiểm thử gọi thẳng: `SecretsTest`.*

```java 30
Secrets(@Value("${graph.secret-key:}") String key, @Value("${graph.secret-key-file:./data/secret.key}") String file)
        throws IOException {
    byte[] bytes = decode(key.isBlank() ? load(Path.of(file)) : key);
    cipher = AesGcmBytesEncryptor.withSecretKey(new SecretKeySpec(bytes, "AES"))
            .build();
}
```

- **Dòng 30.** `@Value("${graph.secret-key:}") String key`: Phần sau dấu `:` là giá trị khi không cấu hình, ở đây là chữ rỗng. [`@Value`](../annotation.md#value) trên `key`: Lấy cài đặt `graph.secret-key`, không đặt thì là rỗng. [`@Value`](../annotation.md#value) trên `file`: Lấy cài đặt `graph.secret-key-file`, không đặt thì lấy `./data/secret.key`.
- **Dòng 32.** `decode(key.isBlank() ? load(Path.of(file)) : key)`: Không đặt khóa thì tự sinh và cất vào file. Chạy nhiều máy thì **phải** đặt, để mọi máy dùng cùng một khóa.
- **Dòng 33.** `AesGcmBytesEncryptor.withSecretKey(`: AES kiểu GCM: ngoài giấu nội dung còn phát hiện được nếu ai sửa bản mã.

### `Secrets.lock`

*Ai gọi: [`ModelSettings.draft`](../ai/cai-dat.md#modelsettingsdraft), [`DatasourceService.configure`](../ingest/nguon-khai-bao.md#datasourceserviceconfigure). Kiểm thử gọi thẳng: `IngestApiTest`, `SecretsTest`.*

```java 37
public String lock(String secret) {
    return Base64.getEncoder().encodeToString(cipher.encrypt(secret.getBytes(StandardCharsets.UTF_8)));
}
```

- **Dòng 38.** `Base64.getEncoder().encodeToString(`: Kết quả mã hóa là byte lung tung. Base64 viết nó bằng chữ thường để cất được vào cột chữ. `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.

### `Secrets.open`

Báo lỗi nếu nội dung bị sửa, hoặc đã mã hóa bằng khóa khác.

*Ai gọi: [`ModelSettings.key`](../ai/cai-dat.md#modelsettingskey), [`DatasourceService.password`](../ingest/nguon-khai-bao.md#datasourceservicepassword). Kiểm thử gọi thẳng: `IngestApiTest`, `SecretsTest`.*

```java 42
public String open(String locked) {
    try {
        return new String(cipher.decrypt(Base64.getDecoder().decode(locked)), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException | IllegalStateException e) {
        throw conflict("Khóa mã hóa của máy chủ đã đổi nên không đọc được mật khẩu và khóa đã lưu, hãy nhập lại");
    }
}
```

- **Dòng 45.** Khóa đã đổi, hoặc nội dung bị sửa. Người dùng chỉ có một cách là nhập lại mật khẩu, nên nói thẳng như vậy.

### `Secrets.decode`

*Ai gọi: [`Secrets`](#secrets-tạo).*

```java 50
private static byte[] decode(String key) {
    try {
        byte[] bytes = Base64.getDecoder().decode(key.strip());
        if (bytes.length == KEY_BYTES) {
            return bytes;
        }
    } catch (IllegalArgumentException e) {
        // Báo lỗi chung ở dưới.
    }
    throw new IllegalStateException("graph.secret-key phải là 32 byte viết dạng base64");
}
```

### `Secrets.load`

*Ai gọi: [`Secrets`](#secrets-tạo).*

```java 62
private static String load(Path file) throws IOException {
    if (Files.exists(file)) {
        return Files.readString(file);
    }
    Files.createDirectories(file.toAbsolutePath().getParent());
    String key = Base64.getEncoder()
            .encodeToString(KeyGenerators.secureRandom(KEY_BYTES).generateKey());
    Files.writeString(file, key, StandardOpenOption.CREATE_NEW);
    // Chỉ người chạy máy chủ đọc được. Windows không có kiểu quyền này, ở đó theo quyền của thư mục.
    if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
    }
    return key;
}
```

- **Dòng 63.** `exists` của `Files`: có file này không.
- **Dòng 66.** `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.
- **Dòng 69.** `StandardOpenOption.CREATE_NEW`: File đã có thì báo lỗi chứ không ghi đè. Ghi đè file khóa là mất mọi bí mật đã lưu.
- **Dòng 72.** `"rw-------"`: Quyền file kiểu Linux: chủ file đọc và ghi, người khác không được gì.

## `WordTokenizer.java`

*Lớp, 42 dòng, `shared/text/WordTokenizer.java`.*

Tách chữ thành từ để tìm kiếm, không phân biệt hoa thường và dấu: gõ "nguyen" ra cả "Nguyễn".

Tách "Nguyễn Văn An" thành `nguyen`, `van`, `an`. Lúc cất chỉ mục và lúc tìm đều gọi **đúng hàm này**, nên hai bên luôn khớp.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `StringReader` (đọc từ một chuỗi như đọc file), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `Set` (tập hợp không trùng).
- Tìm kiếm chữ (Lucene): `LowerCaseFilter` (đổi về chữ thường), `TokenStream` (dòng các từ đang cắt ra), `ASCIIFoldingFilter` (bỏ dấu, để gõ không dấu vẫn tìm ra), `StandardTokenizer` (cắt từ theo chuẩn Unicode), `CharTermAttribute` (chữ của từ hiện tại).

### Khai báo

```java 17
public final class WordTokenizer {
    private WordTokenizer() {}
```

### `WordTokenizer.of`

- `value`: chữ, hoặc nhiều chữ

*Ai gọi: [`QueryWriter.examples`](../ai/viet-cau.md#querywriterexamples), [`GeneralQuestion`](../ai/viet-cau.md#generalquestionjava), [`GeneralQuestion.answer`](../ai/viet-cau.md#generalquestionanswer), [`SchemaExamples.write`](../ai/viet-cau.md#schemaexampleswrite), [`SchemaExamples.same`](../ai/viet-cau.md#schemaexamplessame), [`ProposalMerger.loose`](../ai/rut-trich.md#proposalmergerloose) và 8 chỗ khác. Kiểm thử gọi thẳng: `FakeModel`, `WordTokenizerTest`.*

```java 21
public static Set<String> of(Object value) {
    String text = value instanceof Collection<?> items
            ? String.join("\n", items.stream().map(Object::toString).toList())
            : value.toString();
    // Cùng chữ "ễ" có thể là một ký tự hoặc ba ký tự ghép lại, nên đưa về một cách viết trước.
    String composed = Normalizer.normalize(text, Normalizer.Form.NFC);
    Set<String> words = new LinkedHashSet<>();
    StandardTokenizer tokenizer = new StandardTokenizer();
    tokenizer.setReader(new StringReader(composed));
    try (TokenStream tokens = new ASCIIFoldingFilter(new LowerCaseFilter(tokenizer))) {
        CharTermAttribute word = tokens.addAttribute(CharTermAttribute.class);
        tokens.reset();
        while (tokens.incrementToken()) {
            words.add(word.toString());
        }
        tokens.end();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
    return words;
}
```

- **Dòng 22.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 26.** `Normalizer.normalize(text, Normalizer.Form.NFC)`: Máy Mac hay viết "ễ" thành ba ký tự ghép, Windows viết một ký tự. Nhìn giống hệt nhưng byte khác nhau. Dòng này đưa về một dạng.
- **Dòng 30.** `new ASCIIFoldingFilter(new LowerCaseFilter(tokenizer))`: Lồng các bộ lọc: tách từ, rồi đổi chữ thường, rồi bỏ dấu. Mẫu thiết kế *Decorator*. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 31.** Cách riêng của thư viện Lucene: đối tượng này được ghi đè mỗi lần sang từ mới, nên phải `toString()` ngay.

## `WriteBehind.java`

*Lớp, 110 dòng, `shared/runtime/WriteBehind.java`.*

Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải chờ ổ đĩa cho từng dòng. Lúc rảnh thì dòng nào tới là ghi ngay; lúc bận thì trong khi ghi lô này, lô sau tự dày lên.

Đổi lại, máy tắt đột ngột thì mất vài dòng cuối chưa kịp ghi. Vì vậy chỉ dùng cho thứ thiếu vài dòng cũng không làm sai dữ liệu.

**Bài toán:** mỗi câu truy vấn ghi một dòng lịch sử. Ghi xuống đĩa mất vài phần nghìn giây, trong khi câu truy vấn nhỏ chạy chưa tới một phần nghìn giây. Người dùng chờ ghi lịch sử lâu hơn chờ kết quả.

**Cách giải:** bỏ dòng đó vào hàng chờ rồi trả lời ngay. Một luồng riêng lấy ra ghi từng lô.

Dùng ở [`AuditLog`](../operations/nhat-ky.md#auditlogjava) và [`QueryLog`](../query/hop-dong.md#querylogjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `BlockingQueue` (hàng đợi mà bên lấy biết chờ khi trống), `LinkedBlockingQueue` (hàng đợi biết chờ), `Semaphore` (số chỗ có hạn, ai đến sau phải chờ), `ReentrantLock` (khóa mà luồng đang giữ vào lại được).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Predicate` (một vào, đúng/sai ra).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Giao dịch SQL: `TransactionException` (lỗi khi mở hoặc chốt giao dịch).

### Khai báo

```java 22
public final class WriteBehind<T> implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(WriteBehind.class);
    private static final int MOST_WAITING = 10_000;
    private static final int LARGEST_BATCH = 500;

    private final String name;
    private final Consumer<List<T>> write;
    private final BlockingQueue<T> waiting = new LinkedBlockingQueue<>(MOST_WAITING);
    private final Semaphore arrived = new Semaphore(0);
    /** Công bằng, để người chờ đọc không bị luồng ghi giành lượt mãi. */
    private final ReentrantLock writing = new ReentrantLock(true);

    private volatile boolean closed;
```

- **Dòng 22.** `implements`: `AutoCloseable`.
- **Dòng 23.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 28.** `write`: nhận một thứ, không trả gì.
- **Dòng 29.** `new LinkedBlockingQueue<>(MOST_WAITING)`: Hàng chờ chịu được nhiều luồng và **có giới hạn**. Không giới hạn thì lúc ổ đĩa chậm bộ nhớ sẽ đầy.
- **Dòng 30.** `private final Semaphore arrived = new Semaphore(0);`: Dùng như cái chuông: có dòng mới thì rung, luồng ghi đang ngủ thì dậy.
- **Dòng 32.** `new ReentrantLock(true)`: `true` là ai tới trước được trước.
- **Dòng 34.** `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `WriteBehind (tạo)`

- `write`: ghi cả lô hoặc không ghi gì, tức là phải nằm trong một giao dịch

*Ai gọi: [`AuditLog`](../operations/nhat-ky.md#auditlog-tạo), [`QueryLog`](../query/hop-dong.md#querylog-tạo). Kiểm thử gọi thẳng: `WriteBehindTest`.*

```java 37
public WriteBehind(String name, Consumer<List<T>> write) {
    this.name = name;
    this.write = write;
    Thread.ofVirtual().name("ghi " + name).start(this::keepWriting);
}
```

- **Dòng 38.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 40.** Luồng ghi sống cùng đối tượng này. `ofVirtual` của `Thread`: luồng ảo, rẻ tới mức mở hàng nghìn cái được.

### `WriteBehind.add`

*Ai gọi: [`AuditLog.addSoon`](../operations/nhat-ky.md#auditlogaddsoon), [`QueryLog.record`](../query/hop-dong.md#querylogrecord). Kiểm thử gọi thẳng: `WriteBehindTest`.*

```java 43
public void add(T row) {
    // Ghi không kịp thì người gửi phải ghi giúp, để hàng chờ không phình mãi.
    while (!waiting.offer(row)) {
        flush();
    }
    if (closed) {
        flush();
    } else {
        arrived.release();
    }
}
```

- **Dòng 45.** `while (!waiting.offer(row)) {`: `offer` trả `false` khi hàng đầy, không chờ. Đầy thì chính người gửi đi ghi giúp.
- **Dòng 46.** [`WriteBehind.flush`](#writebehindflush): Ghi hết những dòng đang chờ.
- **Dòng 48.** `if (closed) {`: Đã đóng thì luồng ghi không còn, phải tự ghi.
- **Dòng 51.** `release` của `Semaphore`: trả lại một chỗ.

### `WriteBehind.forget`

Bỏ những dòng đang chờ mà không ghi nữa, khi thứ chúng nói tới sắp bị xóa. Không chờ lô đang ghi dở: người gọi thường đang giữ khóa trong SQL, mà lô đó lại có thể đang chờ đúng khóa ấy.

*Ai gọi: [`QueryLog.deleteOf`](../query/hop-dong.md#querylogdeleteof), [`QueryLog.deleteOf`](../query/hop-dong.md#querylogdeleteof-2). Kiểm thử gọi thẳng: `WriteBehindTest`.*

```java 59
public void forget(Predicate<T> unwanted) {
    waiting.removeIf(unwanted);
}
```

- **Dòng 60.** `waiting.removeIf(unwanted);`: Ví dụ đồ thị sắp bị xóa thì lịch sử của nó không cần ghi nữa. `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.

### `WriteBehind.flush`

Ghi hết những dòng đang chờ. Ai sắp đọc nơi đó thì gọi trước, để luôn thấy dòng vừa thêm.

*Ai gọi: [`AuditLog.page`](../operations/nhat-ky.md#auditlogpage), [`QueryLog.costliest`](../query/hop-dong.md#querylogcostliest), [`QueryLog.page`](../query/hop-dong.md#querylogpage), [`WriteBehind.add`](#writebehindadd), [`WriteBehind.keepWriting`](#writebehindkeepwriting), [`WriteBehind.close`](#writebehindclose). Kiểm thử gọi thẳng: `WriteBehindTest`.*

```java 64
public void flush() {
    writing.lock();
    try {
        // Chỉ lấy những dòng có từ trước, không thì lúc bận sẽ không bao giờ dừng.
        for (int left = waiting.size(); left > 0; left -= LARGEST_BATCH) {
            List<T> batch = new ArrayList<>();
            waiting.drainTo(batch, Math.min(left, LARGEST_BATCH));
            save(batch);
        }
    } finally {
        writing.unlock();
    }
}
```

- **Dòng 65.** `lock` của `ReentrantLock`: giữ khóa, có người đang giữ thì chờ.
- **Dòng 70.** `waiting.drainTo(batch, Math.min(left, LARGEST_BATCH));`: Rút nhiều dòng ra một lượt, tối đa 500.
- **Dòng 71.** [`WriteBehind.save`](#writebehindsave): Một dòng hỏng thì không được kéo theo cả lô: chia đôi dần cho tới khi chỉ còn đúng dòng đó.
- **Dòng 74.** `unlock` của `ReentrantLock`: nhả khóa. Luôn đặt trong `finally` để lỗi cũng nhả.

### `WriteBehind.save`

Một dòng hỏng thì không được kéo theo cả lô: chia đôi dần cho tới khi chỉ còn đúng dòng đó.

*Ai gọi: [`WriteBehind.flush`](#writebehindflush).*

```java 79
private void save(List<T> batch) {
    try {
        write.accept(batch);
    } catch (TransactionException e) {
        // Cơ sở dữ liệu không trả lời. Chia nhỏ thì mỗi phần lại chờ hết giờ thêm một lần nữa.
        LOG.error("Mất {} dòng của {} vì không mở được giao dịch", batch.size(), name, e);
    } catch (RuntimeException e) {
        if (batch.size() == 1) {
            LOG.error("Không ghi được một dòng vào {}", name, e);
            return;
        }
        save(batch.subList(0, batch.size() / 2));
        save(batch.subList(batch.size() / 2, batch.size()));
    }
}
```

- **Dòng 84.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.
- **Dòng 90.** `save(batch.subList(0, batch.size() / 2));`: Hàm tự gọi lại chính nó trên nửa lô. Một dòng hỏng trong 500 dòng thì sau khoảng 9 lần chia là tìm ra, 499 dòng kia vẫn được ghi. `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `WriteBehind.keepWriting`

*Ai gọi: [`WriteBehind`](#writebehind-tạo).*

```java 95
private void keepWriting() {
    while (!closed) {
        arrived.acquireUninterruptibly();
        arrived.drainPermits();
        flush();
    }
}
```

- **Dòng 97.** `arrived.acquireUninterruptibly();`: Ngủ tới khi chuông rung.
- **Dòng 98.** `arrived.drainPermits();`: Xóa các lần rung còn lại: ghi một lượt là hết, không cần dậy thêm mấy lần nữa.

### `WriteBehind.close`

Ghi nốt rồi nghỉ. Không ngắt luồng đang ghi, vì H2 đóng cả file dữ liệu khi luồng đang ghi bị ngắt.

*Ai gọi: [`AuditLog.stop`](../operations/nhat-ky.md#auditlogstop), [`QueryLog.stop`](../query/hop-dong.md#querylogstop). Kiểm thử gọi thẳng: `WriteBehindTest`.*

```java 104
@Override
public void close() {
    closed = true;
    arrived.release();
    flush();
}
```

- **Dòng 104.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 107.** `arrived.release();`: Rung chuông để luồng ghi dậy, thấy đã đóng và kết thúc.
- **Dòng 108.** `flush();`: Ghi nốt trước khi tắt máy.

## `shared/error/package-info.java`

Cách mọi miền báo lỗi. Ở đây chỉ nói lỗi thuộc loại nào, không nói gì tới HTTP: cùng một lỗi có thể thành câu trả lời REST, lý do hỏng của một tác vụ nền, hay câu trả lời cho trợ lý AI. Đổi ra mã HTTP là việc của `web`.

```java 5
@NamedInterface("error")
package vn.graphplatform.shared.error;
```

- **Dòng 5.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `error`. Module khác khai `tên-module::error` thì mới được dùng.

## `CodedError.java`

*Interface, 10 dòng, `shared/error/CodedError.java`.*

Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc. Ngoại lệ khác bị coi là lỗi của máy chủ.

Là *interface* chứ không phải lớp cha, vì có những lỗi phải kế thừa lớp khác: [`ConflictException`](../store/kho.md#conflictexceptionjava), [`StoreClosedException`](../store/kho.md#storeclosedexceptionjava) và [`NotLeadingException`](../store/kho.md#notleadingexceptionjava) đều là con của [`StoreException`](../store/kho.md#storeexceptionjava), mà vẫn cần mang câu báo cho người dùng.

### Khai báo

```java 6
public interface CodedError {
    ErrorCode code();

    String getMessage();
}
```

- **Dòng 6.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 7.** `code`. Người làm: [`DomainException.code`](#domainexceptioncode), [`ConflictException.code`](../store/kho.md#conflictexceptioncode), [`NotLeadingException.code`](../store/kho.md#notleadingexceptioncode), [`StoreClosedException.code`](../store/kho.md#storeclosedexceptioncode). Ai gọi: [`EventStream.fail`](../web/http.md#eventstreamfail), [`ApiErrors.handle`](../web/http.md#apierrorshandle).
- **Dòng 9.** `getMessage`. Ai gọi: [`ApiErrors.handle`](../web/http.md#apierrorshandle).

## `DomainException.java`

*Loại lỗi, 58 dòng, `shared/error/DomainException.java`.*

Yêu cầu không làm được. Câu báo lỗi được trả nguyên cho người dùng, nên phải viết để họ đọc hiểu.

Các hàm tạo lỗi có tên ngắn để đọc như câu văn: `throw missing("Không có đồ thị '%s'", name)`. Khắp nơi dùng `import static` nên không phải viết tên lớp.

### Khai báo

```java 4
public class DomainException extends RuntimeException implements CodedError {
    private final ErrorCode code;
```

- **Dòng 4.** `extends RuntimeException`: Loại không bắt buộc phải khai báo `throws`. Phần lớn nơi gọi không xử lý được gì, cứ để nó bay lên tới [`ApiErrors`](../web/http.md#apierrorsjava). `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.
- **Dòng 5.** `code`: [`ErrorCode`](#errorcodejava). Lỗi thuộc loại nào.

### `DomainException (tạo)`

*Ai gọi: [`LoginRefusedException`](../auth/luat-va-bang.md#loginrefusedexception-tạo), [`DomainException.bad`](#domainexceptionbad), [`DomainException.missing`](#domainexceptionmissing), [`DomainException.conflict`](#domainexceptionconflict), [`DomainException.unauthorized`](#domainexceptionunauthorized), [`DomainException.forbidden`](#domainexceptionforbidden) và 3 chỗ khác.*

```java 7
protected DomainException(ErrorCode code, String message) {
    super(message);
    this.code = code;
}
```

### `DomainException.bad`

*Ai gọi: [`AskController.Form.parsed`](../ai/viet-cau.md#askcontrollerformparsed), [`TextReader.plain`](../ai/tai-lieu.md#textreaderplain), [`TextReader.pdf`](../ai/tai-lieu.md#textreaderpdf), [`TextReader.word`](../ai/tai-lieu.md#textreaderword), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`ProposalValidator.end`](../ai/rut-trich.md#proposalvalidatorend) và 117 chỗ khác. Kiểm thử gọi thẳng: `OutboxTest`, `MergeTest`, `TaskTest`.*

```java 12
public static DomainException bad(String message, Object... args) {
    return new DomainException(ErrorCode.INVALID_ARGUMENT, message.formatted(args));
}
```

- **Dòng 12.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 13.** `message.formatted(args)`: `%s` được thay bằng tham số. Chú ý: chữ do người dùng gõ phải là **tham số**, không ghép vào `message`, vì dấu `%` trong đó sẽ làm hỏng câu. `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.

### `DomainException.missing`

*Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`DocumentService.get`](../ai/tai-lieu.md#documentserviceget), [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`ProposalReviewService.edit`](../ai/rut-trich.md#proposalreviewserviceedit), [`ProposalService.get`](../ai/rut-trich.md#proposalserviceget), [`ModelSettings.delete`](../ai/cai-dat.md#modelsettingsdelete) và 52 chỗ khác.*

```java 16
public static DomainException missing(String message, Object... args) {
    return new DomainException(ErrorCode.NOT_FOUND, message.formatted(args));
}
```

### `DomainException.conflict`

*Ai gọi: [`DocumentService.add`](../ai/tai-lieu.md#documentserviceadd), [`DocumentService.embed`](../ai/tai-lieu.md#documentserviceembed), [`ExtractionService.checkSchema`](../ai/rut-trich.md#extractionservicecheckschema), [`AiGateway.allowed`](../ai/cai-dat.md#aigatewayallowed), [`AccountService.create`](../auth/dich-vu.md#accountservicecreate), [`AddressService.add`](../auth/dich-vu.md#addressserviceadd) và 25 chỗ khác.*

```java 20
public static DomainException conflict(String message, Object... args) {
    return new DomainException(ErrorCode.CONFLICT, message.formatted(args));
}
```

### `DomainException.unauthorized`

Chưa biết người gọi là ai.

*Ai gọi: [`PasswordVerifier.check`](../auth/dich-vu.md#passwordverifiercheck), [`CompanyLogin.owner`](../auth/luat-va-bang.md#companyloginowner), [`AccessFilter.owner`](../auth/api-va-bao-ve.md#accessfilterowner).*

```java 25
public static DomainException unauthorized(String message) {
    return new DomainException(ErrorCode.UNAUTHENTICATED, message);
}
```

### `DomainException.forbidden`

*Ai gọi: [`AnswerService.question`](../ai/tra-loi.md#answerservicequestion), [`DocumentService.checkReadable`](../ai/tai-lieu.md#documentservicecheckreadable), [`DocumentService.checkWritable`](../ai/tai-lieu.md#documentservicecheckwritable), [`GraphTools.open`](../ai/mcp.md#graphtoolsopen), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind), [`PasswordVerifier.check`](../auth/dich-vu.md#passwordverifiercheck) và 10 chỗ khác.*

```java 29
public static DomainException forbidden(String message, Object... args) {
    return new DomainException(ErrorCode.ACCESS_DENIED, message.formatted(args));
}
```

### `DomainException.busy`

*Ai gọi: [`AiGateway.inTurn`](../ai/cai-dat.md#aigatewayinturn), [`ModelErrors.refused`](../ai/cai-dat.md#modelerrorsrefused), [`LoginGuard.enter`](../auth/dich-vu.md#loginguardenter), [`ExecutionEngine.await`](../execution/chay.md#executionengineawait), [`MemoryInterceptor.preHandle`](../operations/theo-doi.md#memoryinterceptorprehandle).*

```java 33
public static DomainException busy(String message) {
    return new DomainException(ErrorCode.BUSY, message);
}
```

### `DomainException.unreachable`

Một máy chủ khác mà mình cần đang không trả lời. Lát nữa thử lại thì có thể được.

*Ai gọi: [`AiGateway.fill`](../ai/cai-dat.md#aigatewayfill), [`AiGateway.read`](../ai/cai-dat.md#aigatewayread), [`AiGateway.embed`](../ai/cai-dat.md#aigatewayembed-2), [`ModelErrors.explain`](../ai/cai-dat.md#modelerrorsexplain), [`ModelErrors.refused`](../ai/cai-dat.md#modelerrorsrefused), [`CompanyLogin.owner`](../auth/luat-va-bang.md#companyloginowner) và 10 chỗ khác.*

```java 38
public static DomainException unreachable(String message, Object... args) {
    return new DomainException(ErrorCode.UPSTREAM_FAILED, message.formatted(args));
}
```

### `DomainException.check`

Báo yêu cầu sai nếu `ok` là false.

*Ai gọi: [`AnswerService.question`](../ai/tra-loi.md#answerservicequestion), [`QueryWriter.prepare`](../ai/viet-cau.md#querywriterprepare), [`DocumentService.add`](../ai/tai-lieu.md#documentserviceadd), [`DocumentService.embed`](../ai/tai-lieu.md#documentserviceembed), [`TextReader.read`](../ai/tai-lieu.md#textreaderread), [`TextReader.plain`](../ai/tai-lieu.md#textreaderplain) và 218 chỗ khác.*

```java 43
public static void check(boolean ok, String message, Object... args) {
    if (!ok) {
        throw bad(message, args);
    }
}
```

- **Dòng 44.** `if (!ok) {`: Viết gọn cho "phải đúng thế này, không thì báo".

### `DomainException.at`

Cùng lỗi này, thêm chữ ở đầu câu để biết lỗi xảy ra ở đâu.

*Ai gọi: [`AccountService.create`](../auth/dich-vu.md#accountservicecreate), [`SchemaScript.run`](../schema/kich-ban.md#schemascriptrun).*

```java 50
public DomainException at(String place) {
    return new DomainException(code, place + ": " + getMessage());
}
```

- **Dòng 51.** `place + ": " + getMessage()`: "Dòng 12: Chưa khai báo thuộc tính…". Giữ nguyên loại lỗi nên mã HTTP không đổi.

### `DomainException.code`

*Làm theo lời hứa của [`CodedError.code`](#codederrorjava). Ai gọi: [`QueryWriter.write`](../ai/viet-cau.md#querywriterwrite), [`GraphTools.answer`](../ai/mcp.md#graphtoolsanswer), [`CompanyLogin.succeeded`](../auth/luat-va-bang.md#companyloginsucceeded), [`AccessFilter.doFilterInternal`](../auth/api-va-bao-ve.md#accessfilterdofilterinternal), [`GraphFileImport.at`](../graphdata/dich-vu.md#graphfileimportat), [`WriteSession.attempt`](../graphdata/phien.md#writesessionattempt) và 4 chỗ khác. Kiểm thử gọi thẳng: `AiGatewayTest`, `GraphServiceTest`, `ElementTest`, `RandomOperationsTest` và 3 lớp khác.*

```java 54
@Override
public ErrorCode code() {
    return code;
}
```

- **Dòng 54.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `ErrorCode.java`

*Enum, 19 dòng, `shared/error/ErrorCode.java`.*

Lỗi thuộc loại nào. Chia theo việc người gọi nên làm gì tiếp, còn lỗi cụ thể ra sao thì đọc câu báo lỗi.

Tám loại, chia theo câu hỏi "người gọi nên làm gì tiếp": sửa yêu cầu, đăng nhập, xin quyền, hay chờ rồi thử lại. Mã HTTP tương ứng nằm ở [`ErrorStatus`](../web/http.md#errorstatusjava).

### Khai báo

```java 4
public enum ErrorCode {
    /** Yêu cầu sai, sửa lại rồi mới gửi tiếp được. */
    INVALID_ARGUMENT,
    /** Chưa biết người gọi là ai. */
    UNAUTHENTICATED,
    ACCESS_DENIED,
    NOT_FOUND,
    /** Đụng với dữ liệu đang có, hoặc với người khác đang sửa cùng chỗ. */
    CONFLICT,
    /** Đang có quá nhiều việc, lát nữa thử lại. */
    BUSY,
    /** Một máy chủ khác mà mình cần đang không trả lời. */
    UPSTREAM_FAILED,
    /** Máy chủ này tạm thời chưa phục vụ được, ví dụ đang đổi máy chính. */
    UNAVAILABLE
}
```

- **Dòng 4.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

# Toàn bộ module

Thuộc module [`web`](../web.md).

Trang này có 16 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`web/package-info.java`](#webpackage-infojava) | Khai báo package | Hạ tầng HTTP dùng chung: địa chỉ gốc, khuôn câu trả lời, cách báo lỗi, đẩy tin dần về trình duyệt. |
| [`web/api/package-info.java`](#webapipackage-infojava) | Khai báo package | Những gì controller của các miền dùng. |
| [`ApiPaths.java`](#apipathsjava) | Lớp | Các đường dẫn gốc của API. |
| [`Audit.java`](#auditjava) | Annotation | Tên việc được ghi vào nhật ký mỗi khi địa chỉ API này được gọi. |
| [`AuditTarget.java`](#audittargetjava) | Lớp | Tên của thứ mà yêu cầu đang làm tác động tới, để cột "Đối tượng" của nhật ký ghi "Nhân viên y tế" chứ không ghi số 7. |
| [`Envelope.java`](#envelopejava) | Record | Khuôn chung của mọi câu trả lời. |
| [`ErrorAnswers.java`](#erroranswersjava) | Lớp | Viết một lỗi thành câu trả lời theo khuôn chung `Envelope`. |
| [`ErrorStatus.java`](#errorstatusjava) | Lớp | Chỗ duy nhất đổi loại lỗi thành mã HTTP. |
| [`EventStream.java`](#eventstreamjava) | Lớp | Câu trả lời gửi dần từng phần (Server-Sent Events), cho những việc lâu mà người dùng muốn thấy kết quả hiện ra từ từ. |
| [`RequestCache.java`](#requestcachejava) | Lớp | Những gì yêu cầu đang xử lý đã hỏi rồi thì không hỏi lại (mẫu Identity Map). |
| [`RequestId.java`](#requestidjava) | Lớp | Mã của một yêu cầu HTTP. |
| [`ApiErrors.java`](#apierrorsjava) | Bọc quanh controller | Đổi lỗi thành câu trả lời. |
| [`EnvelopeAdvice.java`](#envelopeadvicejava) | Bọc quanh controller | Bọc kết quả của mọi địa chỉ dưới `ApiPaths.ROOT` vào `Envelope`, để controller chỉ cần trả về dữ liệu. |
| [`PagingArgument.java`](#pagingargumentjava) | Lớp | Đọc `?page_no=&page_size=` thành `Paging`, để `Paging` không phải biết tham số trên địa chỉ tên là gì. |
| [`RequestTraceFilter.java`](#requesttracefilterjava) | Bean | Đứng ngoài cùng: đặt mã cho từng yêu cầu. |
| [`WebConfig.java`](#webconfigjava) | Cấu hình Spring | Cách viết thời gian trong JSON, cách đọc tham số phân trang và chỗ lấy file giao diện. |

## `web/package-info.java`

Hạ tầng HTTP dùng chung: địa chỉ gốc, khuôn câu trả lời, cách báo lỗi, đẩy tin dần về trình duyệt.
- `api`: những gì controller của các miền dùng
- `config`: gắn những cách đó vào Spring MVC

```java 9
@ApplicationModule(allowedDependencies = {"shared::paging", "shared::runtime", "shared::error"})
package vn.graphplatform.web;
```

- **Dòng 9.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `shared::paging`, `shared::runtime`, `shared::error`.

## `web/api/package-info.java`

Những gì controller của các miền dùng.

```java 2
@NamedInterface("api")
package vn.graphplatform.web.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `ApiPaths.java`

*Lớp, 12 dòng, `web/api/ApiPaths.java`.*

Các đường dẫn gốc của API. Số phiên bản chỉ nằm ở đây.

### Khai báo

```java 4
public final class ApiPaths {
    public static final String ROOT = "/api/v1.3";
    public static final String SPACES = ROOT + "/graphspaces";
    public static final String SPACE = SPACES + "/{space}";
    public static final String GRAPHS = SPACE + "/graphs";
    public static final String GRAPH = GRAPHS + "/{graph}";

    private ApiPaths() {}
}
```

- **Dòng 5.** `public static final String ROOT = "/api/v1.3";`: Mọi controller ghép từ đây: `@RequestMapping(ApiPaths.GRAPH + "/schema")`. Đổi phiên bản là sửa một dòng.
- **Dòng 8.** `GRAPHS = SPACE + "/graphs"`: Ghép hằng số với hằng số vẫn là hằng số, nên dùng được bên trong annotation.

## `Audit.java`

*Annotation, 35 dòng, `web/api/Audit.java`.*

Tên việc được ghi vào nhật ký mỗi khi địa chỉ API này được gọi. Mọi địa chỉ không phải GET đều phải có nhãn này, có kiểm thử canh. Tên trống nghĩa là chỉ đọc nên không ghi.

Một annotation tự viết. Bản thân nó không làm gì, chỉ là cái nhãn dán lên hàm. [`AuditInterceptor`](../operations/nhat-ky.md#auditinterceptorjava) đọc nhãn lúc chạy.

**Mượn từ thư viện**

- Tự viết annotation: `ElementType` (chỗ được gắn: hàm, lớp, trường), `RetentionPolicy` (các mức sống của annotation).

### Khai báo

```java 12
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {
    /** Tên thuộc tính của yêu cầu, nói ai đang làm khi họ chưa đăng nhập. */
    String WHO = "audit.who";
    /** Tên thuộc tính của yêu cầu, chứa một {@link Done}, cho những yêu cầu không đi vào hàm nào gắn nhãn này được. */
    String DONE = "audit.done";
```

- **Dòng 12.** [`@Target`](../annotation.md#target) Nhãn này chỉ gắn được lên hàm.
- **Dòng 13.** `@Retention(RetentionPolicy.RUNTIME)`: Giữ nhãn tới lúc chạy. Mặc định của Java là bỏ khi nạp lớp, và lúc đó không ai đọc được nữa. [`@Retention`](../annotation.md#retention) Giữ nhãn tới lúc chạy, để Spring đọc được.

### `Audit.Done`

Việc đã làm và làm trên đồ thị nào.

- `status`: kết quả thật của việc, vì có giao thức trả lỗi về trong một câu trả lời mang mã 200

```java 25
record Done(String what, String space, String graph, int status) {}
```

- **Dòng 25.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Audit.value`

```java 27
String value();
```

- **Dòng 27.** `String value();`: Tên `value` là tên đặc biệt: viết được `@Audit("Xóa đồ thị")` thay vì `@Audit(value = "Xóa đồ thị")`.

### `Audit.often`

```java 34
boolean often() default false;
```

- **Dòng 34.** `boolean often() default false;`: Có `default` nên không bắt buộc phải ghi.

## `AuditTarget.java`

*Lớp, 25 dòng, `web/api/AuditTarget.java`.*

Tên của thứ mà yêu cầu đang làm tác động tới, để cột "Đối tượng" của nhật ký ghi "Nhân viên y tế" chứ không ghi số 7.

Gọi trước khi làm: việc bị từ chối cũng phải biết là định đụng vào cái gì, còn xóa xong thì không tra lại được tên nữa.

Nằm ở module `web` chứ không ở `operations`, vì mọi controller đều gọi, mà không ai được gọi ngược lên `operations`. Hai bên gặp nhau qua một ngăn chứa trong yêu cầu.

**Mượn từ thư viện**

- Spring MVC: `RequestAttributes` (các giá trị gắn kèm yêu cầu), `RequestContextHolder` (lấy yêu cầu hiện tại từ luồng).

### Khai báo

```java 12
public final class AuditTarget {
    /** Tên thuộc tính của yêu cầu. Không có thì nhật ký dùng những gì nằm trong địa chỉ. */
    public static final String NAME = "audit.target";

    private AuditTarget() {}
```

### `AuditTarget.about`

- `name`: trống thì thôi

*Ai gọi: [`DocumentController.add`](../ai/tai-lieu.md#documentcontrolleradd), [`DocumentController.delete`](../ai/tai-lieu.md#documentcontrollerdelete), [`ProposalController.create`](../ai/rut-trich.md#proposalcontrollercreate), [`ProposalController.edit`](../ai/rut-trich.md#proposalcontrolleredit), [`ProposalController.named`](../ai/rut-trich.md#proposalcontrollernamed), [`AccountController.create`](../auth/api-va-bao-ve.md#accountcontrollercreate) và 28 chỗ khác.*

```java 19
public static void about(String name) {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    if (request != null && name != null && !name.isBlank()) {
        request.setAttribute(NAME, name.strip(), RequestAttributes.SCOPE_REQUEST);
    }
}
```

- **Dòng 21.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 22.** `request.setAttribute(NAME, name.strip()`: Để lại mẩu giấy trong yêu cầu. [`AuditInterceptor.afterCompletion`](../operations/nhat-ky.md#auditinterceptoraftercompletion) đọc sau khi mọi việc xong. `strip` của `String`: bỏ dấu cách ở hai đầu.

## `Envelope.java`

*Record, 14 dòng, `web/api/Envelope.java`.*

Khuôn chung của mọi câu trả lời.

Giao diện luôn nhận bốn trường này, dù được hay hỏng:

```json
{"status": 404, "data": null, "message": "Không có đồ thị 'ban_hang'", "path": "/api/v1.3/…"}
```

**Mượn từ thư viện**

- Spring MVC: `HttpStatus` (mã trả lời như 404).

### Khai báo

```java 6
public record Envelope(int status, Object data, String message, String path) {
```

### `Envelope.ok`

*Ai gọi: [`EnvelopeAdvice.beforeBodyWrite`](#envelopeadvicebeforebodywrite).*

```java 7
public static Envelope ok(Object data) {
    return new Envelope(200, data, "", "");
}
```

- **Dòng 8.** `new Envelope(200, data, "", "")`: Được việc thì không có gì để nhắn.

### `Envelope.error`

*Ai gọi: [`McpGate.doFilterInternal`](../ai/mcp.md#mcpgatedofilterinternal), [`ForwardFilter.refuse`](../cluster/chuyen-tiep.md#forwardfilterrefuse), [`ErrorAnswers.of`](#erroranswersof).*

```java 11
public static Envelope error(HttpStatus status, String message, String path) {
    return new Envelope(status.value(), null, message, path);
}
```

## `ErrorAnswers.java`

*Lớp, 14 dòng, `web/api/ErrorAnswers.java`.*

Viết một lỗi thành câu trả lời theo khuôn chung `Envelope`.

Dùng ở hai nơi: [`ApiErrors`](#apierrorsjava) cho lỗi trong controller, và [`SecurityConfig`](../auth/api-va-bao-ve.md#securityconfigjava) cho lỗi xảy ra trước khi tới controller, như chưa đăng nhập hay không đủ quyền.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Spring MVC: `HttpStatus` (mã trả lời như 404), `ResponseEntity` (câu trả lời kèm mã và phần đầu).

### Khai báo

```java 8
public final class ErrorAnswers {
    private ErrorAnswers() {}
```

### `ErrorAnswers.of`

*Ai gọi: [`SecurityConfig.security`](../auth/api-va-bao-ve.md#securityconfigsecurity), [`ApiErrors.answer`](#apierrorsanswer).*

```java 11
public static ResponseEntity<Object> of(HttpStatus status, String message, HttpServletRequest request) {
    return ResponseEntity.status(status).body(Envelope.error(status, message, request.getRequestURI()));
}
```

- **Dòng 12.** `getRequestURI` của `HttpServletRequest`: địa chỉ được gọi.

## `ErrorStatus.java`

*Lớp, 22 dòng, `web/api/ErrorStatus.java`.*

Chỗ duy nhất đổi loại lỗi thành mã HTTP.

Các module nghiệp vụ chỉ nói "không tìm thấy", không nói "404". Chúng không biết mình đang được gọi qua HTTP hay từ tác vụ nền. Việc đổi sang số nằm ở đây.

**Mượn từ thư viện**

- Spring MVC: `HttpStatus` (mã trả lời như 404).

**Dùng của dự án:** [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 7
public final class ErrorStatus {
    private ErrorStatus() {}
```

### `ErrorStatus.of`

*Ai gọi: [`GraphTools.answer`](../ai/mcp.md#graphtoolsanswer), [`CompanyLogin.succeeded`](../auth/luat-va-bang.md#companyloginsucceeded), [`AccessFilter.doFilterInternal`](../auth/api-va-bao-ve.md#accessfilterdofilterinternal), [`EventStream.fail`](#eventstreamfail), [`ApiErrors.handle`](#apierrorshandle). Kiểm thử gọi thẳng: `AiGatewayTest`.*

```java 10
public static HttpStatus of(ErrorCode code) {
    return switch (code) {
        case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
        case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
        case ACCESS_DENIED -> HttpStatus.FORBIDDEN;
        case NOT_FOUND -> HttpStatus.NOT_FOUND;
        case CONFLICT -> HttpStatus.CONFLICT;
        case BUSY -> HttpStatus.TOO_MANY_REQUESTS;
        case UPSTREAM_FAILED -> HttpStatus.BAD_GATEWAY;
        case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
    };
}
```

- **Dòng 11.** `return switch (code) {`: `switch` trên enum mà không có `default`: thêm một loại lỗi mới vào [`ErrorCode`](../shared/chung.md#errorcodejava) mà quên ở đây thì **không biên dịch được**. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 12.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

## `EventStream.java`

*Lớp, 110 dòng, `web/api/EventStream.java`.*

Câu trả lời gửi dần từng phần (Server-Sent Events), cho những việc lâu mà người dùng muốn thấy kết quả hiện ra từ từ. Mỗi phần là một dòng JSON có `type`. Việc hỏng giữa chừng thì phần cuối có `type` là `error`, vì lúc đó mã HTTP đã gửi đi rồi.

Câu trả lời của AI mất cả phút. Gửi một lần khi xong thì người dùng nhìn màn hình trống. *Server-Sent Events* là cách giữ câu trả lời HTTP mở và gửi từng dòng `data: {…}`.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `Callable` (một việc có trả về kết quả), `TimeUnit` (đơn vị thời gian).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Spring MVC: `CacheControl` (dặn trình duyệt nhớ đệm bao lâu), `HttpStatus` (mã trả lời như 404), `MediaType` (kiểu nội dung như JSON), `ResponseEntity` (câu trả lời kèm mã và phần đầu), `SseEmitter` (gửi dần từng mẩu về trình duyệt).

**Dùng của dự án:** [`LogTrace`](../shared/chung.md#logtracejava), [`CodedError`](../shared/chung.md#codederrorjava).

### Khai báo

```java 25
public final class EventStream {
    private static final Logger LOG = LoggerFactory.getLogger(EventStream.class);
```

- **Dòng 26.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 35.** `emitter`: gửi dần từng mẩu về trình duyệt.

### `EventStream.Gone`

Người dùng đã đóng trang hoặc bấm dừng.

```java 29
public static final class Gone extends RuntimeException {
```

- **Dòng 29.** `public static final class Gone extends RuntimeException`: Không phải lỗi. Là cách dừng một việc sâu trong nhiều tầng hàm khi không còn ai chờ kết quả. `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `EventStream.Gone (tạo)`

*Ai gọi: [`EventStream.send`](#eventstreamsend).*

```java 30
private Gone(Throwable cause) {
    super("Người dùng không còn chờ câu trả lời", cause);
}
```

### `EventStream.open`

Trả lời ngay, rồi làm việc trên một luồng riêng.

- `work`: nhận chỗ để gửi từng phần và trả về việc cần làm; bên gọi tự lo để việc đó vẫn là của đúng người đang hỏi

*Ai gọi: [`AnswerController.stream`](../ai/tra-loi.md#answercontrollerstream), [`AskController.stream`](../ai/viet-cau.md#askcontrollerstream).*

```java 48
public static ResponseEntity<SseEmitter> open(Duration limit, Function<EventStream, Callable<?>> work) {
    SseEmitter emitter = new SseEmitter(limit.toMillis());
    EventStream out = new EventStream(emitter);
    Callable<?> prepared = work.apply(out);
    Thread.ofVirtual().name("event-stream").start(() -> out.run(prepared));
    // Nginx mặc định gom cả câu trả lời rồi mới gửi, dòng X-Accel-Buffering bảo nó đừng làm vậy.
    return ResponseEntity.ok()
            .contentType(MediaType.TEXT_EVENT_STREAM)
            .cacheControl(CacheControl.noStore())
            .header("X-Accel-Buffering", "no")
            .body(emitter);
}
```

- **Dòng 49.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.
- **Dòng 51.** `Callable<?> prepared = work.apply(out);`: Chạy ở luồng của yêu cầu, **trước** khi mở luồng mới. Lúc này còn biết ai đang đăng nhập, nên bên gọi gói được thông tin đó vào việc.
- **Dòng 52.** `Thread.ofVirtual().name("event-stream").start(`: Luồng ảo rất rẻ, chờ AI cả phút cũng không tốn gì. `ofVirtual` của `Thread`: luồng ảo, rẻ tới mức mở hàng nghìn cái được.
- **Dòng 56.** `cacheControl(CacheControl.noStore())`: Đừng ai giữ lại câu trả lời này.

### `EventStream.run`

*Ai gọi: [`EventStream.open`](#eventstreamopen).*

```java 61
private void run(Callable<?> work) {
    try {
        work.call();
    } catch (Gone e) {
        // Không còn ai để báo.
    } catch (Exception e) {
        fail(e);
    } finally {
        emitter.complete();
    }
}
```

- **Dòng 64.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 68.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 69.** `emitter.complete();`: Đóng câu trả lời. Trong `finally` để trình duyệt không bao giờ chờ mãi.

### `EventStream.fail`

*Ai gọi: [`EventStream.run`](#eventstreamrun).*

```java 73
private void fail(Exception error) {
    HttpStatus status =
            error instanceof CodedError known ? ErrorStatus.of(known.code()) : HttpStatus.INTERNAL_SERVER_ERROR;
    if (!(error instanceof CodedError)) {
        LOG.error("Lỗi khi đang gửi dần câu trả lời", error);
    }
    try {
        send(
                "error",
                Map.of(
                        "status",
                        status.value(),
                        "message",
                        error instanceof CodedError ? error.getMessage() : LogTrace.failureMessage(),
                        "duration_ms",
                        elapsed()));
    } catch (Gone e) {
        // Không còn ai để báo.
    }
}
```

- **Dòng 75.** `error instanceof CodedError known`: Lỗi có câu cho người dùng thì đưa nguyên câu. Lỗi lạ thì chỉ nói chung chung, chi tiết vào nhật ký. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 77.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.
- **Dòng 80.** [`EventStream.send`](#eventstreamsend): Gửi một phần.
- **Dòng 82.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 86.** [`LogTrace.failureMessage`](../shared/chung.md#logtracefailuremessage): Câu báo cho người dùng khi gặp lỗi không lường trước.
- **Dòng 88.** [`EventStream.elapsed`](#eventstreamelapsed): Số mili giây từ lúc bắt đầu.

### `EventStream.send`

Gửi một phần. Người dùng đã bỏ đi thì ném `Gone` để việc dừng lại.

*Ai gọi: [`AnswerController.sendAnswer`](../ai/tra-loi.md#answercontrollersendanswer), [`AskController.sendQuery`](../ai/viet-cau.md#askcontrollersendquery), [`EventStream.fail`](#eventstreamfail).*

```java 95
public void send(String type, Map<String, ?> content) {
    Map<String, Object> event = new LinkedHashMap<>();
    event.put("type", type);
    event.putAll(content);
    try {
        emitter.send(event, MediaType.APPLICATION_JSON);
    } catch (IOException | IllegalStateException e) {
        throw new Gone(e);
    }
}
```

- **Dòng 97.** `event.put("type", type);`: `type` đứng đầu để giao diện biết đây là phần nào: bước đang làm, một đoạn chữ, hay kết quả.
- **Dòng 101.** `} catch (IOException | IllegalStateException e) {`: `IOException` khi đường truyền đứt, `IllegalStateException` khi câu trả lời đã bị đóng vì hết giờ.

### `EventStream.elapsed`

Số mili giây từ lúc bắt đầu.

*Ai gọi: [`AnswerController.sendAnswer`](../ai/tra-loi.md#answercontrollersendanswer), [`AskController.sendQuery`](../ai/viet-cau.md#askcontrollersendquery), [`EventStream.fail`](#eventstreamfail).*

```java 107
public long elapsed() {
    return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
}
```

- **Dòng 108.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.

### `EventStream.emitter`

```java 35
private final SseEmitter emitter;
```

- **Dòng 35.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `EventStream.start`

```java 36
private final long start = System.nanoTime();
```

### `EventStream.EventStream`

```java 38
private EventStream(SseEmitter emitter) {
    this.emitter = emitter;
}
```

- **Dòng 39.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

## `RequestCache.java`

*Lớp, 56 dòng, `web/api/RequestCache.java`.*

Những gì yêu cầu đang xử lý đã hỏi rồi thì không hỏi lại (mẫu Identity Map). Liệt kê 100 đồ thị là 100 lần xét quyền của cùng một người, mà quyền đó chỉ cần đọc từ SQL một lần. Yêu cầu sau lại hỏi mới, nên đổi quyền vẫn có tác dụng ngay.

Việc chạy ngoài một yêu cầu, như tác vụ nền, thì lần nào cũng hỏi thẳng.

**Vấn đề cụ thể:** trang danh sách có 100 đồ thị, mỗi đồ thị phải xét quyền, mỗi lần xét phải đọc tài khoản và vai trò. Không nhớ gì thì là vài trăm câu SQL giống hệt nhau cho một trang.

Nhớ lâu hơn một yêu cầu thì nguy hiểm: quản trị viên vừa tước quyền mà người kia vẫn vào được. Nhớ **trong đúng một yêu cầu** thì vừa nhanh vừa đúng.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Hàm truyền như giá trị: `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Spring MVC: `RequestAttributes` (các giá trị gắn kèm yêu cầu), `RequestContextHolder` (lấy yêu cầu hiện tại từ luồng).

### Khai báo

```java 17
public final class RequestCache {
    private static final String NAME = RequestCache.class.getName();

    private RequestCache() {}
```

- **Dòng 18.** Tên của ngăn chứa trong yêu cầu. Dùng tên đầy đủ của lớp để không trùng với ai.

### `RequestCache.start`

Gọi một lần ở đầu mỗi yêu cầu.

[`AccessFilter`](../auth/api-va-bao-ve.md#accessfilterjava) gọi ở đầu mỗi yêu cầu.

*Ai gọi: [`AccessFilter.doFilterInternal`](../auth/api-va-bao-ve.md#accessfilterdofilterinternal).*

```java 23
public static void start(HttpServletRequest request) {
    request.setAttribute(NAME, new ConcurrentHashMap<String, Object>());
}
```

- **Dòng 24.** `new ConcurrentHashMap<String, Object>()`: Một yêu cầu có thể chia việc cho vài luồng, nên bảng nhớ phải chịu được nhiều luồng. `setAttribute` của `ServletRequest`: gắn một giá trị vào yêu cầu, để phần xử lý sau lấy ra.

### `RequestCache.get`

*Ai gọi: [`PermissionEvaluator.in`](../auth/dich-vu.md#permissionevaluatorin), [`PermissionEvaluator.members`](../auth/dich-vu.md#permissionevaluatormembers), [`AccountRepository.asked`](../auth/luat-va-bang.md#accountrepositoryasked).*

```java 27
@SuppressWarnings("unchecked")
public static <T> T get(String question, Supplier<T> ask) {
    Map<String, Object> known = known();
    if (known == null) {
        return ask.get();
    }
    Object answer = known.get(question);
    if (answer == null) {
        answer = ask.get();
        known.put(question, answer);
    }
    return (T) answer;
}
```

- **Dòng 27.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 30.** `if (known == null) {`: Không ở trong yêu cầu nào thì cứ hỏi thẳng.
- **Dòng 38.** `return (T) answer;`: Bảng chứa mọi loại, nên phải ép kiểu. An toàn khi mỗi câu hỏi luôn cho cùng một loại câu trả lời; người gọi giữ lời hứa đó.

### `RequestCache.put`

Đã biết câu trả lời nhờ việc khác.

*Ai gọi: [`TokenService.owner`](../auth/dich-vu.md#tokenserviceowner).*

```java 42
public static void put(String question, Object answer) {
    Map<String, Object> known = known();
    if (known != null) {
        known.put(question, answer);
    }
}
```

### `RequestCache.known`

*Ai gọi: [`RequestCache.get`](#requestcacheget), [`RequestCache.put`](#requestcacheput).*

```java 49
@SuppressWarnings("unchecked")
private static Map<String, Object> known() {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    return request == null
            ? null
            : (Map<String, Object>) request.getAttribute(NAME, RequestAttributes.SCOPE_REQUEST);
}
```

- **Dòng 49.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 51.** `RequestContextHolder.getRequestAttributes()`: Spring gắn yêu cầu hiện tại vào luồng. Trả `null` nếu luồng này không phục vụ yêu cầu nào.

## `RequestId.java`

*Lớp, 20 dòng, `web/api/RequestId.java`.*

Mã của một yêu cầu HTTP. Mã nằm trong câu trả lời và trong mọi dòng nhật ký của yêu cầu đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `UUID` (mã ngẫu nhiên không trùng).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 7
public final class RequestId {
    public static final String HEADER = "X-Request-Id";
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{8,64}");
    private static final int LENGTH = 8;

    private RequestId() {}
```

- **Dòng 9.** `SAFE`: mẫu chữ đã biên dịch. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `RequestId.of`

Bên gọi đã đặt mã thì dùng mã đó, miễn là viết được vào nhật ký mà không lẫn với phần khác.

*Ai gọi: [`Forwarder.copy`](../cluster/chuyen-tiep.md#forwardercopy), [`RequestTraceFilter.doFilterInternal`](#requesttracefilterdofilterinternal).*

```java 15
public static String of(String wanted) {
    return wanted != null && SAFE.matcher(wanted).matches()
            ? wanted
            : UUID.randomUUID().toString().substring(0, LENGTH);
}
```

- **Dòng 16.** `matches` của `Matcher`: cả đoạn có khớp mẫu không. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 18.** `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.

## `ApiErrors.java`

*Bọc quanh controller, 51 dòng, `web/config/ApiErrors.java`.*

Đổi lỗi thành câu trả lời. Lỗi không lường trước thì ghi chi tiết vào nhật ký, không trả ra ngoài.

`@RestControllerAdvice` là "người đứng cạnh mọi controller". Controller ném lỗi thì Spring đưa về đây. Nhờ vậy không controller nào phải viết `try/catch` để trả lỗi.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lỗi SQL: `DuplicateKeyException` (trùng khóa duy nhất).
- Spring MVC: `HttpStatus` (mã trả lời như 404), `ResponseEntity` (câu trả lời kèm mã và phần đầu), `HttpMessageNotReadableException` (thân yêu cầu không đọc được), `ErrorResponse` (lỗi có sẵn mã HTTP), `MethodArgumentNotValidException` (dữ liệu gửi lên không qua được phép kiểm), `MaxUploadSizeExceededException` (file tải lên quá lớn).
- Spring Security: `AccessDeniedException` (không đủ quyền).

**Dùng của dự án:** [`LogTrace`](../shared/chung.md#logtracejava), [`CodedError`](../shared/chung.md#codederrorjava), [`ErrorAnswers`](#erroranswersjava), [`ErrorStatus`](#errorstatusjava).

### Khai báo

```java 22
@RestControllerAdvice
class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);
```

- **Dòng 22.** [`@RestControllerAdvice`](../annotation.md#restcontrolleradvice) Bọc quanh mọi controller.
- **Dòng 24.** `LOG`: nơi ghi các dòng nhật ký.

### `ApiErrors.handle`

*Ai gọi: Spring MVC, khi controller ném lỗi.*

```java 26
@ExceptionHandler
ResponseEntity<Object> handle(Exception error, HttpServletRequest request) {
    return switch (error) {
        case CodedError e -> answer(ErrorStatus.of(e.code()), e.getMessage(), request);
        case MethodArgumentNotValidException e ->
            answer(HttpStatus.BAD_REQUEST, e.getAllErrors().getFirst().getDefaultMessage(), request);
        case HttpMessageNotReadableException e ->
            answer(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không đọc được", request);
        case MaxUploadSizeExceededException e -> answer(HttpStatus.CONTENT_TOO_LARGE, "File quá lớn", request);
        case DuplicateKeyException e -> answer(HttpStatus.CONFLICT, "Tên này đã có", request);
        case AccessDeniedException e -> answer(HttpStatus.FORBIDDEN, "Bạn không có quyền làm việc này", request);
        case ErrorResponse e ->
            answer(HttpStatus.valueOf(e.getStatusCode().value()), "Yêu cầu không hợp lệ", request);
        default -> unexpected(error, request);
    };
}
```

- **Dòng 26.** [`@ExceptionHandler`](../annotation.md#exceptionhandler) Nhận mọi lỗi controller ném ra.
- **Dòng 28.** `return switch (error) {`: So theo **kiểu** của lỗi, từ trên xuống, gặp cái đầu tiên đúng thì dừng.
- **Dòng 29.** `case CodedError e`: Lỗi do chính ứng dụng báo. Phần lớn lỗi đi đường này.
- **Dòng 30.** `case MethodArgumentNotValidException e`: Dữ liệu vi phạm `@NotBlank`, `@Size`… ở đầu vào.
- **Dòng 31.** `getFirst` của `List`: phần tử đầu.
- **Dòng 35.** `case DuplicateKeyException e`: Hai người cùng tạo một tên trong cùng một khoảnh khắc. Code đã kiểm trước, nhưng chỉ ràng buộc duy nhất của SQL mới bắt được trường hợp này.
- **Dòng 37.** `case ErrorResponse e`: Lỗi của chính Spring: địa chỉ không có, sai phương thức…
- **Dòng 39.** `default -> unexpected(error, request);`: Không ngờ tới. Đây là lỗi của chúng ta.

### `ApiErrors.unexpected`

*Ai gọi: [`ApiErrors.handle`](#apierrorshandle).*

```java 43
private ResponseEntity<Object> unexpected(Exception error, HttpServletRequest request) {
    LOG.error("Lỗi khi xử lý {} {}", request.getMethod(), request.getRequestURI(), error);
    return answer(HttpStatus.INTERNAL_SERVER_ERROR, LogTrace.failureMessage(), request);
}
```

- **Dòng 45.** [`LogTrace.failureMessage`](../shared/chung.md#logtracefailuremessage): Câu báo cho người dùng khi gặp lỗi không lường trước.

### `ApiErrors.answer`

*Ai gọi: [`ApiErrors.handle`](#apierrorshandle), [`ApiErrors.unexpected`](#apierrorsunexpected).*

```java 48
private ResponseEntity<Object> answer(HttpStatus status, String message, HttpServletRequest request) {
    return ErrorAnswers.of(status, message, request);
}
```

## `EnvelopeAdvice.java`

*Bọc quanh controller, 37 dòng, `web/config/EnvelopeAdvice.java`.*

Bọc kết quả của mọi địa chỉ dưới `ApiPaths.ROOT` vào `Envelope`, để controller chỉ cần trả về dữ liệu.

Controller viết `return graph;`, người gọi nhận `{"status":200,"data":{…}}`. Lớp này đứng giữa.

**Mượn từ thư viện**

- Lõi Spring: `MethodParameter` (thông tin một tham số của hàm).
- Spring MVC: `MediaType` (kiểu nội dung như JSON), `HttpMessageConverter` (đổi giữa Java và nội dung HTTP), `StringHttpMessageConverter` (phần chuyên gửi chữ thô), `ServerHttpRequest` (yêu cầu, nhìn từ lớp bọc), `ServerHttpResponse` (câu trả lời, nhìn từ lớp bọc), `ResponseBodyAdvice` (sửa câu trả lời trước khi gửi).

**Dùng của dự án:** [`ApiPaths`](#apipathsjava), [`Envelope`](#envelopejava).

### Khai báo

```java 17
@RestControllerAdvice("vn.graphplatform")
class EnvelopeAdvice implements ResponseBodyAdvice<Object> {
```

- **Dòng 17.** `@RestControllerAdvice("vn.graphplatform")`: Chỉ áp dụng cho controller của ta. Không bọc câu trả lời của Swagger hay Actuator. [`@RestControllerAdvice`](../annotation.md#restcontrolleradvice) Bọc quanh mọi controller trong package `vn.graphplatform`.
- **Dòng 18.** `implements`: `ResponseBodyAdvice<Object>` (sửa câu trả lời trước khi gửi).

### `EnvelopeAdvice.supports`

*Ai gọi: thư viện, qua `ResponseBodyAdvice.supports`.*

```java 19
@Override
public boolean supports(MethodParameter method, Class<? extends HttpMessageConverter<?>> converter) {
    // Chữ thuần, như file schema tải về, thì giữ nguyên.
    return !StringHttpMessageConverter.class.isAssignableFrom(converter);
}
```

- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 22.** Câu trả lời là chữ thuần thì không bọc. Bộ viết chữ chỉ nhận `String`, đưa `Envelope` cho nó là lỗi.

### `EnvelopeAdvice.beforeBodyWrite`

*Ai gọi: thư viện, qua `ResponseBodyAdvice.beforeBodyWrite`.*

```java 25
@Override
public Object beforeBodyWrite(
        Object body,
        MethodParameter method,
        MediaType type,
        Class<? extends HttpMessageConverter<?>> converter,
        ServerHttpRequest request,
        ServerHttpResponse response) {
    return body instanceof Envelope || !request.getURI().getRawPath().startsWith(ApiPaths.ROOT)
            ? body
            : Envelope.ok(body);
}
```

- **Dòng 33.** `body instanceof Envelope`: Lỗi đã được [`ErrorAnswers`](#erroranswersjava) bọc rồi, bọc nữa thành hai lớp.

## `PagingArgument.java`

*Lớp, 42 dòng, `web/config/PagingArgument.java`.*

Đọc `?page_no=&page_size=` thành `Paging`, để `Paging` không phải biết tham số trên địa chỉ tên là gì.

Nhờ lớp này, controller chỉ cần viết thêm tham số `Paging paging` là có phân trang.

**Mượn từ thư viện**

- Lõi Spring: `MethodParameter` (thông tin một tham số của hàm).
- Spring MVC: `WebDataBinderFactory` (đổi chữ trong địa chỉ thành kiểu Java), `NativeWebRequest` (yêu cầu hiện tại), `HandlerMethodArgumentResolver` (tự điền một kiểu tham số của controller), `ModelAndViewContainer` (dữ liệu của trang, ở đây không dùng).

**Dùng của dự án:** [`Paging`](../shared/chung.md#pagingjava).

### Khai báo

```java 16
final class PagingArgument implements HandlerMethodArgumentResolver {
```

- **Dòng 16.** `implements`: `HandlerMethodArgumentResolver` (tự điền một kiểu tham số của controller).

### `PagingArgument.supportsParameter`

*Ai gọi: thư viện, qua `HandlerMethodArgumentResolver.supportsParameter`.*

```java 17
@Override
public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType() == Paging.class;
}
```

- **Dòng 17.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 19.** `parameter.getParameterType() == Paging.class`: Spring hỏi từng tham số của từng hàm: "anh lo được cái này không?".

### `PagingArgument.resolveArgument`

*Ai gọi: thư viện, qua `HandlerMethodArgumentResolver.resolveArgument`.*

```java 22
@Override
public Paging resolveArgument(
        MethodParameter parameter,
        ModelAndViewContainer container,
        NativeWebRequest request,
        WebDataBinderFactory binders) {
    return new Paging(number(request, "page_no"), number(request, "page_size"));
}
```

### `PagingArgument.number`

*Ai gọi: [`PagingArgument.resolveArgument`](#pagingargumentresolveargument).*

```java 31
private static Integer number(NativeWebRequest request, String name) {
    String text = request.getParameter(name);
    if (text == null || text.isBlank()) {
        return null;
    }
    try {
        return Integer.valueOf(text.strip());
    } catch (NumberFormatException e) {
        throw bad("Tham số %s phải là số nguyên", name);
    }
}
```

- **Dòng 34.** `return null;`: Không gửi thì để [`Paging`](../shared/chung.md#pagingjava) tự chọn giá trị mặc định.

## `RequestTraceFilter.java`

*Bean, 60 dòng, `web/config/RequestTraceFilter.java`.*

Đứng ngoài cùng: đặt mã cho từng yêu cầu. Muốn thấy mọi yêu cầu trong nhật ký thì bật `logging.level.vn.graphplatform.web.config.RequestTraceFilter=debug`.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `FilterChain` (những bộ lọc còn lại phía sau), `ServletException` (lỗi khi xử lý một yêu cầu), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `Ordered` (các mức thứ tự).
- Spring MVC: `OncePerRequestFilter` (bộ lọc chạy đúng một lần mỗi yêu cầu), `HandlerMapping` (tìm hàm ứng với địa chỉ).

**Dùng của dự án:** [`LogTrace`](../shared/chung.md#logtracejava), [`RequestId`](#requestidjava).

### Khai báo

```java 23
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestTraceFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestTraceFilter.class);
```

- **Dòng 23.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 24.** [`@Order`](../annotation.md#order) Phải chạy trước tất cả.
- **Dòng 25.** `extends OncePerRequestFilter`: thừa hưởng từ thư viện: bộ lọc chạy đúng một lần mỗi yêu cầu.
- **Dòng 26.** `LOG`: nơi ghi các dòng nhật ký.

### `RequestTraceFilter.shouldNotFilterAsyncDispatch`

Câu trả lời gửi dần thì khi xong, yêu cầu đi qua đây lần nữa, trên một luồng khác.

*Ai gọi: thư viện, qua `OncePerRequestFilter.shouldNotFilterAsyncDispatch`.*

```java 29
@Override
protected boolean shouldNotFilterAsyncDispatch() {
    return false;
}
```

- **Dòng 29.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `RequestTraceFilter.doFilterInternal`

*Ai gọi: thư viện, qua `OncePerRequestFilter.doFilterInternal`.*

```java 34
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    String given =
            isAsyncDispatch(request) ? response.getHeader(RequestId.HEADER) : request.getHeader(RequestId.HEADER);
    String id = RequestId.of(given);
    response.setHeader(RequestId.HEADER, id);
    long start = System.nanoTime();
    try (LogTrace.Scope _ = LogTrace.start(id)) {
        next.doFilter(request, response);
        log(request, response, start);
    }
}
```

- **Dòng 38.** `getHeader` của `HttpServletRequest`: một dòng ở phần đầu yêu cầu.
- **Dòng 39.** [`RequestId.of`](#requestidof): Bên gọi đã đặt mã thì dùng mã đó, miễn là viết được vào nhật ký mà không lẫn với phần khác.
- **Dòng 42.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 43.** `doFilter` của `FilterChain`: cho yêu cầu đi tiếp sang bộ lọc sau.
- **Dòng 44.** [`RequestTraceFilter.log`](#requesttracefilterlog): Chỉ ghi mẫu của địa chỉ, vì ID của đỉnh nằm ngay trên địa chỉ mà nội dung đồ thị thì không được vào nhật ký.

### `RequestTraceFilter.log`

Chỉ ghi mẫu của địa chỉ, vì ID của đỉnh nằm ngay trên địa chỉ mà nội dung đồ thị thì không được vào nhật ký.

*Ai gọi: [`RequestTraceFilter.doFilterInternal`](#requesttracefilterdofilterinternal).*

```java 49
private static void log(HttpServletRequest request, HttpServletResponse response, long start) {
    Object address = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
    if (LOG.isDebugEnabled() && address != null) {
        LOG.debug(
                "{} {} → {}, {} ms",
                request.getMethod(),
                address,
                response.getStatus(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    }
}
```

- **Dòng 50.** `getAttribute` của `ServletRequest`: lấy giá trị đã gắn vào yêu cầu.

## `WebConfig.java`

*Cấu hình Spring, 84 dòng, `web/config/WebConfig.java`.*

Cách viết thời gian trong JSON, cách đọc tham số phân trang và chỗ lấy file giao diện.

`WebMvcConfigurer` là giao diện của Spring gồm nhiều hàm trống; cần chỉnh gì thì viết đè hàm đó.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Boot: `JsonMapperBuilderCustomizer` (chỉnh cách đọc viết JSON chung).
- Lõi Spring: `Resource` (một file, ở đâu cũng được).
- Spring MVC: `CacheControl` (dặn trình duyệt nhớ đệm bao lâu), `HandlerMethodArgumentResolver` (tự điền một kiểu tham số của controller), `ResourceHandlerRegistry` (đăng ký thư mục file tĩnh), `ViewControllerRegistry` (địa chỉ nào ra trang nào), `WebMvcConfigurer` (chỉnh Spring MVC), `PathResourceResolver` (tìm file tĩnh theo địa chỉ).
- JSON (Jackson): `EnumFeature` (cách đọc viết enum), `LocalDateTimeSerializer` (viết ngày giờ ra JSON), `SimpleModule` (thêm cách đọc viết cho kiểu riêng).

### Khai báo

```java 25
@Configuration
class WebConfig implements WebMvcConfigurer {
    private final Path ui;
```

- **Dòng 25.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 26.** `implements`: `WebMvcConfigurer` (chỉnh Spring MVC).
- **Dòng 27.** `ui`: đường dẫn tới một file.

### `WebConfig (tạo)`

Nhận chữ rồi tự đổi sang Path, vì Spring sẽ đi tìm đường dẫn tương đối bên trong ứng dụng web.

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 30
WebConfig(@Value("${graph.ui.directory}") String ui) {
    this.ui = Path.of(ui).toAbsolutePath().normalize();
}
```

- **Dòng 30.** `@Value("${graph.ui.directory}") String ui`: Lấy một dòng cấu hình vào tham số. [`@Value`](../annotation.md#value) trên `ui`: Lấy cài đặt `graph.ui.directory`, bắt buộc phải có, thiếu thì ứng dụng không khởi động.
- **Dòng 31.** `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `WebConfig.json`

*Ai gọi: Spring, lúc khởi động.*

```java 34
@Bean
JsonMapperBuilderCustomizer json() {
    SimpleModule module = new SimpleModule();
    module.addSerializer(
            LocalDateTime.class, new LocalDateTimeSerializer(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    // Tên loại phải gửi bằng chữ: nhận cả số thì một mẫu gửi nhầm vẫn được lưu, nhưng thành loại khác.
    return builder -> builder.addModule(module).enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS);
}
```

- **Dòng 34.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 38.** Mặc định là `2026-01-31T08:30:00.123`. Giao diện cần kiểu dễ đọc hơn.
- **Dòng 40.** `EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS`: Jackson vốn hiểu số `0` là giá trị đầu tiên của enum. Tắt đi vì đó gần như luôn là gửi nhầm.

### `WebConfig.addArgumentResolvers`

*Ai gọi: thư viện, qua `WebMvcConfigurer.addArgumentResolvers`.*

```java 43
@Override
public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(new PagingArgument());
}
```

- **Dòng 43.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 45.** `resolvers.add(new PagingArgument());`: Đăng ký để Spring biết có lớp đó.

### `WebConfig.addViewControllers`

Phần phục vụ file bỏ qua địa chỉ trống, nên trang chủ phải chỉ rõ.

*Ai gọi: thư viện, qua `WebMvcConfigurer.addViewControllers`.*

```java 49
@Override
public void addViewControllers(ViewControllerRegistry registry) {
    registry.addViewController("/").setViewName("forward:/index.html");
}
```

- **Dòng 51.** `forward:/index.html`: Chuyển bên trong máy chủ, địa chỉ trên trình duyệt không đổi.

### `WebConfig.addResourceHandlers`

File trong `assets` mang mã băm trong tên, nội dung đổi thì tên đổi, nên trình duyệt được giữ mãi. Trang chính thì lần nào cũng phải hỏi lại, vì nó là nơi chỉ ra tên file mới sau khi nâng cấp.

Giao diện là một *ứng dụng một trang*: chỉ có một file `index.html`, còn địa chỉ `/graphs`, `/help` do JavaScript tự xử lý.

*Ai gọi: thư viện, qua `WebMvcConfigurer.addResourceHandlers`.*

```java 58
@Override
public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/assets/**")
            .addResourceLocations(ui.resolve("assets").toUri().toString())
            .setCacheControl(
                    CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    registry.addResourceHandler("/**")
            .addResourceLocations(ui.toUri().toString())
            .setCacheControl(CacheControl.noCache())
            .resourceChain(false)
            .addResolver(new PathResourceResolver() {
                /**
                 * Giao diện tự xử lý địa chỉ của các màn hình, nên địa chỉ không phải file thì trả về trang chính.
                 */
                @Override
                protected Resource getResource(String path, Resource location) throws IOException {
                    Resource file = super.getResource(path, location);
                    if (file != null) {
                        return file;
                    }
                    boolean screen = !path.startsWith("api/")
                            && !path.substring(path.lastIndexOf('/') + 1).contains(".");
                    return screen ? super.getResource("index.html", location) : null;
                }
            });
}
```

- **Dòng 61.** `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này.
- **Dòng 63.** Giữ một năm, không cần hỏi lại. Lần mở thứ hai rất nhanh.
- **Dòng 66.** `CacheControl.noCache()`: Tên gây hiểu nhầm: vẫn được giữ, nhưng mỗi lần dùng phải hỏi "có bản mới không?".
- **Dòng 78.** `boolean screen = !path.startsWith("api/")`: Không phải API và đoạn cuối không có dấu chấm thì là địa chỉ của một màn hình. Có dấu chấm như `logo.png` mà không thấy file thì đúng là 404.

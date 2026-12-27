# Chuyển yêu cầu sang máy chính

Thuộc module [`cluster`](../cluster.md).

Trang này có 4 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ClusterHealth.java`](#clusterhealthjava) | Bean | Chưa biết ai là máy chính thì mọi yêu cầu tới máy này đều phải chờ, nên bộ cân bằng tải nên gửi sang máy khác. |
| [`ForwardedBody.java`](#forwardedbodyjava) | Lớp | Nội dung của một yêu cầu đang được chuyển đi. |
| [`Forwarder.java`](#forwarderjava) | Bean | Gửi nguyên một yêu cầu sang máy chính rồi đưa câu trả lời về, từng đoạn một nên file lớn hay câu trả lời gửi dần đều qua được. |
| [`ForwardFilter.java`](#forwardfilterjava) | Bean | Đứng trước cả đăng nhập, chỉ sau chỗ đặt mã cho yêu cầu. |

## `ClusterHealth.java`

*Bean, 31 dòng, `cluster/web/ClusterHealth.java`.*

Chưa biết ai là máy chính thì mọi yêu cầu tới máy này đều phải chờ, nên bộ cân bằng tải nên gửi sang máy khác.

Spring Boot gọi mọi lớp `HealthIndicator` khi có người hỏi `/actuator/health`. *Bộ cân bằng tải* là máy đứng trước cụm, chia yêu cầu cho các máy; nó hỏi `/actuator/health/readiness` để biết máy nào nhận được việc.

**Mượn từ thư viện**

- Spring Boot: `Health` (khỏe hay không, kèm chi tiết), `HealthIndicator` (góp một mục vào trang sức khỏe).

**Dùng của dự án:** [`RaftNode`](raft.md#raftnodejava).

### Khai báo

```java 10
@Component("cluster")
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class ClusterHealth implements HealthIndicator {
    private final RaftNode node;

    ClusterHealth(RaftNode node) {
        this.node = node;
    }
```

- **Dòng 10.** `@Component("cluster")`: Tên này được nhắc trong `application-cluster.properties`, ở nhóm `readiness`. [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 11.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 12.** `implements`: `HealthIndicator` (góp một mục vào trang sức khỏe).
- **Dòng 13.** `node`: [`RaftNode`](raft.md#raftnodejava). Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 15.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 16.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ClusterHealth.health`

*Ai gọi: thư viện, qua `HealthIndicator.health`.*

```java 19
@Override
public Health health() {
    if (node.stopped()) {
        return Health.down()
                .withDetail("reason", "Máy này đã bị bỏ khỏi cụm hoặc đã dừng vì lỗi, xem nhật ký")
                .build();
    }
    String leader = node.leaderAddress();
    return leader == null
            ? Health.outOfService().build()
            : Health.up().withDetail("leader", leader).build();
}
```

- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 21.** [`RaftNode.stopped`](raft.md#raftnodestopped): Máy đã bị bỏ khỏi cụm, hoặc Ratis đã dừng vì gặp lỗi, thì không bao giờ tự chạy lại.
- **Dòng 22.** `Health.down()`: Hỏng, phải có người tới xem.
- **Dòng 26.** [`RaftNode.leaderAddress`](raft.md#raftnodeleaderaddress): Địa chỉ API của máy chính, null nếu chưa bầu xong.
- **Dòng 28.** `Health.outOfService()`: Tạm nghỉ, chờ một lúc.

## `ForwardedBody.java`

*Lớp, 55 dòng, `cluster/web/ForwardedBody.java`.*

Nội dung của một yêu cầu đang được chuyển đi. Đoạn đầu được đọc ra trước: yêu cầu nhỏ thì nằm trọn trong đó, nên gửi lại sang máy khác được.

Nội dung của một yêu cầu HTTP là dòng chảy, đọc một lần là hết. Chuyển tiếp mà máy kia trả lời "tôi không phải máy chính" thì phải gửi lại, nhưng nước đã chảy đi rồi. Lớp này giữ lại 1 MB đầu.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Đọc ghi dòng byte: `ByteArrayInputStream` (đọc từ một mảng byte như đọc file), `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `SequenceInputStream` (nối nhiều dòng đọc thành một).
- Gọi HTTP ra ngoài: `BodyPublisher` (nguồn cho phần thân yêu cầu), `BodyPublishers` (các kiểu nguồn có sẵn: chuỗi, file, dòng đọc).

### Khai báo

```java 15
final class ForwardedBody {
    private static final int SMALL = 1 << 20;

    private final byte[] start;
    /** Phần còn lại, chỉ đọc được một lần. Null là {@code start} đã đủ. */
    private final InputStream rest;

    private final long length;
    private volatile boolean restUsed;

    private ForwardedBody(byte[] start, InputStream rest, long length) {
        this.start = start;
        this.rest = rest;
        this.length = length;
    }
```

- **Dòng 16.** `static final`: hằng số, cả lớp dùng chung một giá trị. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 23.** `private volatile boolean restUsed;`: Đã động tới phần còn lại chưa. Rồi thì không gửi lại được. `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `ForwardedBody.of`

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer). Kiểm thử gọi thẳng: `ForwarderTest`.*

```java 31
static ForwardedBody of(HttpServletRequest request) throws IOException {
    long length = request.getContentLengthLong();
    if (length == 0 || length < 0 && request.getHeader("Transfer-Encoding") == null) {
        return new ForwardedBody(new byte[0], null, 0);
    }
    InputStream in = request.getInputStream();
    byte[] start = in.readNBytes(SMALL);
    return new ForwardedBody(start, start.length < SMALL ? null : in, length);
}
```

- **Dòng 33.** `length < 0 && request.getHeader("Transfer-Encoding") == null`: Không có độ dài, cũng không báo là gửi từng khúc, thì theo chuẩn HTTP là không có nội dung. `getHeader` của `HttpServletRequest`: một dòng ở phần đầu yêu cầu.
- **Dòng 34.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 38.** `start.length < SMALL ? null : in`: Đọc chưa đầy 1 MB nghĩa là đã hết. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ForwardedBody.canSend`

*Ai gọi: [`Forwarder.forward`](#forwarderforward).*

```java 41
boolean canSend() {
    return !restUsed;
}
```

### `ForwardedBody.publisher`

*Ai gọi: [`Forwarder.copy`](#forwardercopy).*

```java 45
BodyPublisher publisher() {
    if (rest == null) {
        return start.length == 0 ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(start);
    }
    BodyPublisher stream = BodyPublishers.ofInputStream(() -> {
        restUsed = true;
        return new SequenceInputStream(new ByteArrayInputStream(start), rest);
    });
    return length < 0 ? stream : BodyPublishers.fromPublisher(stream, length);
}
```

- **Dòng 49.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 50.** `restUsed = true;`: Nằm trong hàm được gọi khi thư viện **bắt đầu gửi**. Chưa nối được tới máy kia thì dòng này chưa chạy, vẫn thử máy khác được.
- **Dòng 51.** Nối hai dòng chảy thành một: phần đã đọc rồi tới phần chưa đọc.
- **Dòng 53.** `BodyPublishers.fromPublisher(stream, length)`: Biết độ dài thì nói trước, để máy kia chặn được file quá lớn ngay từ đầu.

## `Forwarder.java`

*Bean, 185 dòng, `cluster/web/Forwarder.java`.*

Gửi nguyên một yêu cầu sang máy chính rồi đưa câu trả lời về, từng đoạn một nên file lớn hay câu trả lời gửi dần đều qua được.

Một *reverse proxy* nhỏ viết tay: nhận yêu cầu, gửi y nguyên đi nơi khác, đưa câu trả lời về.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `OutputStream` (dòng byte để ghi).
- Mạng: `ConnectException` (không nối được tới máy kia), `URI` (địa chỉ đã tách thành từng phần).
- Gọi HTTP ra ngoài: `HttpClient` (người gọi HTTP có sẵn của Java), `Version` (HTTP/1.1 hay HTTP/2), `HttpConnectTimeoutException` (chờ nối quá lâu), `HttpRequest` (yêu cầu sắp gửi), `HttpResponse` (câu trả lời nhận về), `BodyHandlers` (nhận phần thân thành chuỗi, file hay dòng đọc).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Spring MVC: `HttpMethod` (GET, POST…).

**Dùng của dự án:** [`ClusterSettings`](mot-may.md#clustersettingsjava), [`LeaderChanged`](raft.md#leaderchangedjava), [`RaftNode`](raft.md#raftnodejava), [`LogTrace`](../shared/chung.md#logtracejava), [`NotLeadingException`](../store/kho.md#notleadingexceptionjava), [`RequestId`](../web/http.md#requestidjava).

### Khai báo

```java 38
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class Forwarder implements AutoCloseable {
    /** Địa chỉ mạng của người gọi thật. */
    static final String CLIENT = "X-Graph-Client";
    /** Có trong câu trả lời nghĩa là máy đó không phải máy chính, và chưa làm gì với yêu cầu. */
    static final String NOT_LEADER = "X-Graph-Not-Leader";
    /** Những dòng chỉ nói về một chặng đường truyền, và những dòng thư viện tự viết. */
    private static final Set<String> OWN = Set.of(
            "connection",
            "content-length",
            "expect",
            "host",
            "keep-alive",
            "te",
            "trailer",
            "transfer-encoding",
            "upgrade",
            "http2-settings",
            CLIENT.toLowerCase(Locale.ROOT),
            RequestId.HEADER.toLowerCase(Locale.ROOT),
            RaftNode.SECRET_HEADER.toLowerCase(Locale.ROOT));

    private static final String PLAIN = "-._~!$&'()*+,;=:@/?%";

    private final HttpClient client = HttpClient.newBuilder()
            .version(Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final String secret;
    /** Luồng nào đang chờ máy nào. */
    private final Map<Thread, String> waiting = new HashMap<>();
```

- **Dòng 38.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 39.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 40.** `implements`: `AutoCloseable`.
- **Dòng 46.** `private static final Set<String> OWN`: Những dòng đầu yêu cầu không được chép sang. `connection`, `keep-alive` chỉ nói về một chặng mạng. Hai dòng cuối là của riêng cụm: người ngoài tự gửi chúng thì phải bỏ đi, kẻo họ giả làm máy chủ. `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 57.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 63.** `client`: người gọi HTTP có sẵn của Java.
- **Dòng 64.** `.version(Version.HTTP_1_1)`: Không thử nâng lên HTTP/2, vì Tomcat ở đầu kia nói HTTP/1.1.
- **Dòng 69.** `private final Map<Thread, String> waiting = new HashMap<>();`: Mọi nơi dùng đều nằm trong `synchronized (waiting)`.

### `Forwarder (tạo)`

*Kiểm thử gọi thẳng: `ForwarderTest`.*

```java 71
Forwarder(ClusterSettings settings) {
    this.secret = settings.secret();
}
```

### `Forwarder.onLeaderChanged`

Máy chính cũ hỏng hẳn thì không bao giờ trả lời, nên ai đang chờ nó thì thôi.

*Ai gọi: Spring, khi có sự kiện. Kiểm thử gọi thẳng: `ForwarderTest`.*

```java 76
@EventListener
void onLeaderChanged(LeaderChanged event) {
    synchronized (waiting) {
        waiting.forEach((thread, address) -> {
            if (!address.equals(event.address())) {
                thread.interrupt();
            }
        });
    }
}
```

- **Dòng 76.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `LeaderChanged`, ngay trong giao dịch của bên phát.
- **Dòng 78.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 79.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 81.** `thread.interrupt()`: Đánh thức luồng đang chờ máy chính cũ. Không có dòng này thì chờ tới khi hệ điều hành phát hiện mất kết nối, có thể rất lâu. `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi.

### `Forwarder.forward`

- Trả về: false nếu chưa có gì được gửi đi hay trả về, nên thử máy khác được

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer). Kiểm thử gọi thẳng: `ForwarderTest`, `ForwardFilterTest`.*

```java 88
boolean forward(
        String address, HttpServletRequest request, ForwardedBody forwardedBody, HttpServletResponse response)
        throws IOException {
    if (!forwardedBody.canSend()) {
        throw new NotLeadingException(
                "Máy chính vừa đổi giữa lúc đang nhận một yêu cầu lớn. Yêu cầu này chưa được làm, hãy gửi lại",
                null);
    }
    synchronized (waiting) {
        waiting.put(Thread.currentThread(), address);
    }
    try {
        HttpResponse<InputStream> answer =
                client.send(copy(address, request, forwardedBody), BodyHandlers.ofInputStream());
        try (InputStream content = answer.body()) {
            if (answer.headers().firstValue(NOT_LEADER).isPresent()) {
                return false;
            }
            give(answer, content, response);
        }
        return true;
    } catch (IOException | InterruptedException e) {
        boolean unsent = e instanceof ConnectException || e instanceof HttpConnectTimeoutException;
        if (!response.isCommitted() && (unsent || HttpMethod.GET.matches(request.getMethod()))) {
            return false;
        }
        throw new NotLeadingException(
                "Máy chính vừa dừng giữa lúc đang làm, không biết việc này đã "
                        + "xong hay chưa. Hãy xem lại rồi thử lại",
                e);
    } finally {
        synchronized (waiting) {
            waiting.remove(Thread.currentThread());
            // Bị gọi dậy đúng lúc vừa xong thì cái dấu đó không được theo luồng này sang việc khác.
            Thread.interrupted();
        }
    }
}
```

- **Dòng 97.** `currentThread` của `Thread`: luồng đang chạy đoạn mã này.
- **Dòng 101.** `send` của `HttpClient`: gửi yêu cầu và chờ trả lời.
- **Dòng 102.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 103.** `if (answer.headers().firstValue(NOT_LEADER).isPresent()) {`: Máy kia vừa thôi vai và chưa làm gì, nên thử máy khác an toàn. `isPresent` của `Optional`: có giá trị không.
- **Dòng 109.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 110.** `boolean unsent = e instanceof ConnectException`: Chưa nối được thì chắc chắn chưa có gì được làm.
- **Dòng 111.** `HttpMethod.GET.matches(request.getMethod())`: Câu hỏi chỉ đọc thì hỏi lại không hại gì. Câu ghi thì không được tự gửi lại: có thể thành hai lần.
- **Dòng 118.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 122.** `Thread.interrupted();`: Đọc và **xóa** dấu ngắt. Luồng này còn được dùng cho yêu cầu khác.

### `Forwarder.copy`

*Ai gọi: [`Forwarder.forward`](#forwarderforward).*

```java 127
private HttpRequest copy(String address, HttpServletRequest request, ForwardedBody forwardedBody) {
    String query = request.getQueryString();
    String target = request.getRequestURI() + (query == null ? "" : "?" + query);
    HttpRequest.Builder copy = HttpRequest.newBuilder(URI.create("http://" + address + encoded(target)))
            .method(request.getMethod(), forwardedBody.publisher());
    for (String name : Collections.list(request.getHeaderNames())) {
        if (OWN.contains(name.toLowerCase(Locale.ROOT))) {
            continue;
        }
        Collections.list(request.getHeaders(name)).forEach(value -> copy.header(name, value));
    }
    // Hai máy cùng ghi một mã, nên lần theo được yêu cầu qua cả hai nhật ký.
    return copy.header(CLIENT, request.getRemoteAddr())
            .header(RequestId.HEADER, RequestId.of(LogTrace.current()))
            .header(RaftNode.SECRET_HEADER, secret)
            .build();
}
```

- **Dòng 129.** `getRequestURI` của `HttpServletRequest`: địa chỉ được gọi.
- **Dòng 130.** [`Forwarder.encoded`](#forwarderencoded): Tomcat nhận vài ký tự chưa mã hóa mà `URI` không nhận.
- **Dòng 132.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 133.** `if (OWN.contains(name.toLowerCase(Locale.ROOT))) {`: Tên dòng đầu yêu cầu không phân biệt hoa thường.
- **Dòng 134.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 136.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 139.** `copy.header(CLIENT, request.getRemoteAddr())`: Ghi kèm địa chỉ thật của người dùng và mật khẩu chung.
- **Dòng 140.** [`RequestId.of`](../web/http.md#requestidof): Bên gọi đã đặt mã thì dùng mã đó, miễn là viết được vào nhật ký mà không lẫn với phần khác. [`LogTrace.current`](../shared/chung.md#logtracecurrent): Mã của việc đang chạy, null nếu không thuộc việc nào.

### `Forwarder.encoded`

Tomcat nhận vài ký tự chưa mã hóa mà `URI` không nhận.

*Ai gọi: [`Forwarder.copy`](#forwardercopy).*

```java 146
private static String encoded(String target) {
    StringBuilder out = new StringBuilder();
    target.codePoints().forEach(c -> {
        if (c < 128 && (Character.isLetterOrDigit(c) || PLAIN.indexOf(c) >= 0)) {
            out.appendCodePoint(c);
        } else {
            for (byte b : Character.toString(c).getBytes(StandardCharsets.UTF_8)) {
                out.append('%').append(String.format("%02X", b));
            }
        }
    });
    return out.toString();
}
```

- **Dòng 152.** `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.
- **Dòng 153.** `String.format("%02X", b)`: Viết một byte thành hai chữ số hệ 16, như `%C3`. `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `Forwarder.give`

*Ai gọi: [`Forwarder.forward`](#forwarderforward).*

```java 160
private static void give(HttpResponse<InputStream> answer, InputStream body, HttpServletResponse response)
        throws IOException {
    response.setStatus(answer.statusCode());
    answer.headers().map().forEach((name, values) -> {
        if (!OWN.contains(name.toLowerCase(Locale.ROOT))) {
            values.forEach(value -> response.addHeader(name, value));
        }
    });
    answer.headers().firstValueAsLong("content-length").ifPresent(response::setContentLengthLong);
    OutputStream out = response.getOutputStream();
    byte[] buffer = new byte[1 << 14];
    for (int read = body.read(buffer); read >= 0; read = body.read(buffer)) {
        out.write(buffer, 0, read);
        // Hết phần đang có sẵn thì đẩy đi luôn, vì câu trả lời của AI tới từng chữ.
        if (body.available() == 0) {
            out.flush();
        }
    }
    response.flushBuffer();
}
```

- **Dòng 165.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 168.** `ifPresent(response::setContentLengthLong)`: Biết trước độ dài thì trình duyệt vẽ được thanh tiến độ khi tải file. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 174.** `if (body.available() == 0) {`: `available` là số byte đang có sẵn. Bằng 0 nghĩa là bên kia đang nghĩ, nên đẩy ngay những gì đã nhận.

### `Forwarder.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`. Kiểm thử gọi thẳng: `ForwarderTest`.*

```java 181
@Override
public void close() {
    client.shutdownNow();
}
```

- **Dòng 181.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `ForwardFilter.java`

*Bean, 191 dòng, `cluster/web/ForwardFilter.java`.*

Đứng trước cả đăng nhập, chỉ sau chỗ đặt mã cho yêu cầu. Gọi vào máy nào cũng được: không phải máy chính thì yêu cầu được chuyển nguyên vẹn sang máy chính, và đang đổi máy chính thì yêu cầu chờ một lúc. Hai thứ mỗi máy tự trả lời: `/actuator`, để theo dõi từng máy, và dữ liệu cho máy khác tới chép.

Người dùng không cần biết máy nào là máy chính. Gọi vào đâu cũng được, lớp này lo phần còn lại.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `FilterChain` (những bộ lọc còn lại phía sau), `ServletException` (lỗi khi xử lý một yêu cầu), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletRequestWrapper` (bọc yêu cầu lại để đổi vài thứ), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Bảo mật: `MessageDigest` (tính mã băm như SHA-256).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).
- Lõi Spring: `Ordered` (các mức thứ tự).
- Spring MVC: `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `HttpStatus` (mã trả lời như 404), `MediaType` (kiểu nội dung như JSON), `OncePerRequestFilter` (bộ lọc chạy đúng một lần mỗi yêu cầu).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`ClusterSettings`](mot-may.md#clustersettingsjava), [`RaftNode`](raft.md#raftnodejava), [`NotLeadingException`](../store/kho.md#notleadingexceptionjava), [`Envelope`](../web/http.md#envelopejava).

### Khai báo

```java 31
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class ForwardFilter extends OncePerRequestFilter {
    private static final String COPY = RaftNode.COPY_PATH;
    private static final long WAIT = TimeUnit.SECONDS.toNanos(15);
    private static final long LOOK_MS = 50;

    private final RaftNode node;
    private final Forwarder forwarder;
    private final byte[] secret;
    private final JsonMapper json;
```

- **Dòng 31.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 32.** `@Order(Ordered.HIGHEST_PRECEDENCE + 10)`: Đứng trước mọi filter khác, kể cả phần đăng nhập. Phiên và quyền do máy chính kiểm. [`@Order`](../annotation.md#order) Phải chạy trước tất cả.
- **Dòng 33.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 34.** `extends OncePerRequestFilter`: thừa hưởng từ thư viện: bộ lọc chạy đúng một lần mỗi yêu cầu.
- **Dòng 36.** Bầu máy chính mới mất vài giây. Chờ được thì người dùng chỉ thấy trang chậm một nhịp thay vì thấy lỗi.
- **Dòng 39.** `node`: [`RaftNode`](raft.md#raftnodejava). Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính.
- **Dòng 40.** `forwarder`: [`Forwarder`](#forwarderjava). Gửi nguyên một yêu cầu sang máy chính rồi đưa câu trả lời về, từng đoạn một nên file lớn hay câu trả lời gửi dần đều qua được.
- **Dòng 42.** `json`: đọc và viết JSON.

### `ForwardFilter (tạo)`

*Kiểm thử gọi thẳng: `ForwardFilterTest`.*

```java 44
ForwardFilter(RaftNode node, Forwarder forwarder, ClusterSettings settings, JsonMapper json) {
    this.node = node;
    this.forwarder = forwarder;
    this.secret = settings.secret().getBytes(StandardCharsets.UTF_8);
    this.json = json;
}
```

### `ForwardFilter.doFilterInternal`

*Ai gọi: thư viện, qua `OncePerRequestFilter.doFilterInternal`.*

```java 51
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    String path = request.getRequestURI();
    if (path.equals(COPY)) {
        sendCopy(request, response);
        return;
    }
    if (path.startsWith("/actuator")) {
        next.doFilter(request, response);
        return;
    }
    try {
        answer(request, response, next);
    } catch (NotLeadingException e) {
        refuse(response, HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), path);
    }
}
```

- **Dòng 51.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 55.** `if (path.equals(COPY)) {`: Máy khác tới chép trọn bộ kho.
- **Dòng 59.** `if (path.startsWith("/actuator")) {`: Theo dõi thì phải hỏi đúng máy đó, chuyển đi là sai.
- **Dòng 60.** `doFilter` của `FilterChain`: cho yêu cầu đi tiếp sang bộ lọc sau.
- **Dòng 65.** `} catch (NotLeadingException e) {`: Đang làm dở thì mất vai. Trả mã 503.

### `ForwardFilter.answer`

*Ai gọi: [`ForwardFilter.doFilterInternal`](#forwardfilterdofilterinternal).*

```java 70
private void answer(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    if (fromServer(request)) {
        // Không chuyển tiếp nữa kẻo hai máy đẩy qua đẩy lại. Máy gửi tới sẽ tự tìm máy chính khác.
        if (!answerHere(new Forwarded(request), response, next)) {
            response.setHeader(Forwarder.NOT_LEADER, "true");
        }
        return;
    }
    ForwardedBody forwardedBody = null;
    long end = System.nanoTime() + WAIT;
    while (System.nanoTime() < end) {
        if (forwardedBody == null && answerHere(request, response, next)) {
            return;
        }
        String leader = node.leaderAddress();
        // Nội dung đã đọc ra rồi thì có vừa thành máy chính cũng phải gửi cho chính mình qua mạng.
        if (leader != null && (forwardedBody != null || !leader.equals(node.ownAddress()))) {
            if (forwardedBody == null) {
                forwardedBody = ForwardedBody.of(request);
            }
            if (forwarder.forward(leader, request, forwardedBody, response)) {
                return;
            }
        }
        pause();
    }
    refuse(
            response,
            HttpStatus.SERVICE_UNAVAILABLE,
            "Các máy chủ đang bầu máy chính hoặc không đủ quá nửa số máy đang chạy, hãy thử lại sau ít phút",
            request.getRequestURI());
}
```

- **Dòng 72.** `if (fromServer(request)) {`: Yêu cầu do một máy khác trong cụm chuyển tới.
- **Dòng 80.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 81.** `while (System.nanoTime() < end) {`: Mỗi vòng thử hai cách: tự trả lời, hoặc chuyển cho máy chính. Không được cả hai thì nghỉ 50 phần nghìn giây.
- **Dòng 85.** [`RaftNode.leaderAddress`](raft.md#raftnodeleaderaddress): Địa chỉ API của máy chính, null nếu chưa bầu xong.
- **Dòng 88.** `if (forwardedBody == null) {`: Chỉ đọc nội dung khi chắc chắn phải chuyển đi. Đọc rồi thì chính máy này không đưa cho controller được nữa.

### `ForwardFilter.answerHere`

- Trả về: false nếu máy này không phải máy chính, và chưa làm gì

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer).*

```java 105
private boolean answerHere(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    if (!leading() || !node.enter()) {
        return false;
    }
    try {
        next.doFilter(request, response);
        return true;
    } finally {
        node.leave();
    }
}
```

- **Dòng 107.** `if (!leading() || !node.enter()) {`: Là máy chính và chưa sắp nhường vai.
- **Dòng 114.** `node.leave();`: Trong `finally`, vì quên một lần là [`RaftNode.finishRequests`](raft.md#raftnodefinishrequests) luôn phải chờ hết giờ.

### `ForwardFilter.leading`

Hỏi lại các máy kia mỗi lần, vì máy chính cũ có thể chưa biết mình đã bị thay.

*Ai gọi: [`ForwardFilter.answerHere`](#forwardfilteranswerhere).*

```java 119
private boolean leading() {
    if (!node.leading()) {
        return false;
    }
    try {
        node.confirm();
        return true;
    } catch (NotLeadingException e) {
        return false;
    }
}
```

- **Dòng 124.** [`RaftNode.confirm`](raft.md#raftnodeconfirm): Chắc chắn máy này vẫn là máy chính ngay lúc này, chứ không phải đã bị thay mà chưa biết.

### `ForwardFilter.fromServer`

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer), [`ForwardFilter.sendCopy`](#forwardfiltersendcopy).*

```java 131
private boolean fromServer(HttpServletRequest request) {
    String given = request.getHeader(RaftNode.SECRET_HEADER);
    return given != null && MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), secret);
}
```

- **Dòng 133.** `MessageDigest.isEqual(`: So hết mọi byte rồi mới trả lời. So bằng `equals` thì dừng ở byte sai đầu tiên, và đo thời gian trả lời có thể đoán dần ra mật khẩu.

### `ForwardFilter.sendCopy`

*Ai gọi: [`ForwardFilter.doFilterInternal`](#forwardfilterdofilterinternal).*

```java 136
private void sendCopy(HttpServletRequest request, HttpServletResponse response) throws IOException {
    if (!fromServer(request)) {
        refuse(response, HttpStatus.FORBIDDEN, "Địa chỉ này chỉ dành cho các máy chủ trong cụm", COPY);
    } else if (!node.complete()) {
        refuse(response, HttpStatus.SERVICE_UNAVAILABLE, "Máy này cũng chưa có đủ dữ liệu", COPY);
    } else {
        response.setContentType("application/zip");
        node.send(response.getOutputStream());
    }
}
```

- **Dòng 139.** [`RaftNode.complete`](raft.md#raftnodecomplete): Có đủ dữ liệu cho máy khác tới chép không.
- **Dòng 143.** `node.send(response.getOutputStream());`: Toàn bộ dữ liệu của hệ thống đi qua đây. Đường này là HTTP thường, nên các máy phải nằm trong mạng riêng.

### `ForwardFilter.refuse`

*Ai gọi: [`ForwardFilter.doFilterInternal`](#forwardfilterdofilterinternal), [`ForwardFilter.answer`](#forwardfilteranswer), [`ForwardFilter.sendCopy`](#forwardfiltersendcopy).*

```java 147
private void refuse(HttpServletResponse response, HttpStatus status, String message, String path)
        throws IOException {
    if (response.isCommitted()) {
        return;
    }
    response.setStatus(status.value());
    if (status == HttpStatus.SERVICE_UNAVAILABLE) {
        response.setHeader(HttpHeaders.RETRY_AFTER, "5");
    }
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.getWriter().write(json.writeValueAsString(Envelope.error(status, message, path)));
}
```

- **Dòng 149.** `if (response.isCommitted()) {`: Đã gửi phần đầu câu trả lời thì không đổi mã lỗi được nữa.
- **Dòng 154.** `response.setHeader(HttpHeaders.RETRY_AFTER, "5");`: Dòng chuẩn của HTTP, nói "5 giây nữa hãy thử lại".
- **Dòng 158.** Đứng ngoài Spring MVC nên phải tự viết khuôn trả lời, cho giống mọi lỗi khác. `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `ForwardFilter.pause`

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer).*

```java 161
private static void pause() {
    try {
        Thread.sleep(LOOK_MS);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}
```

- **Dòng 163.** `sleep` của `Thread`: ngủ một lúc.

### `ForwardFilter.Forwarded`

Với nhật ký và danh sách địa chỉ được phép thì người gọi là người gọi thật, không phải máy chủ vừa chuyển yêu cầu tới.

Bọc yêu cầu để đổi đúng một câu trả lời: "ai gọi?".

```java 173
private static final class Forwarded extends HttpServletRequestWrapper {
    private final String address;
```

- **Dòng 173.** `extends HttpServletRequestWrapper`: thừa hưởng từ thư viện: bọc yêu cầu lại để đổi vài thứ.

### `ForwardFilter.Forwarded (tạo)`

*Ai gọi: [`ForwardFilter.answer`](#forwardfilteranswer).*

```java 176
Forwarded(HttpServletRequest request) {
    super(request);
    this.address = request.getHeader(Forwarder.CLIENT);
}
```

- **Dòng 178.** `request.getHeader(Forwarder.CLIENT)`: Địa chỉ thật do máy chuyển tiếp ghi kèm. Chỉ tin vì đã kiểm mật khẩu chung ở [`ForwardFilter.answer`](#forwardfilteranswer).

### `ForwardFilter.Forwarded.getRemoteAddr`

*Ai gọi: [`ForwardFilter.Forwarded.getRemoteHost`](#forwardfilterforwardedgetremotehost), [`AddressService.current`](../auth/dich-vu.md#addressservicecurrent), [`CompanyLogin.done`](../auth/luat-va-bang.md#companylogindone), [`AccessFilter.doFilterInternal`](../auth/api-va-bao-ve.md#accessfilterdofilterinternal), [`Forwarder.copy`](#forwardercopy), [`AuditInterceptor.afterCompletion`](../operations/nhat-ky.md#auditinterceptoraftercompletion). Kiểm thử gọi thẳng: `ForwardFilterTest`.*

```java 181
@Override
public String getRemoteAddr() {
    return address == null ? super.getRemoteAddr() : address;
}
```

### `ForwardFilter.Forwarded.getRemoteHost`

*Ai gọi: thư viện, qua `ServletRequestWrapper.getRemoteHost`.*

```java 186
@Override
public String getRemoteHost() {
    return getRemoteAddr();
}
```

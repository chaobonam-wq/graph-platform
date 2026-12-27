# Gửi ra Kafka, xuất và dữ liệu mẫu

Thuộc module [`ingest`](../ingest.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ChangeController.java`](#changecontrollerjava) | Controller | Bật, tắt và xem việc gửi thay đổi của một đồ thị ra Kafka. |
| [`ChangeFeeds.java`](#changefeedsjava) | Service | Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào. |
| [`ChangeEvents.java`](#changeeventsjava) | Lớp | Viết thay đổi thành tin theo chuẩn CloudEvents 1.0, để bên nhận dùng được thư viện có sẵn. |
| [`ChangeSender.java`](#changesenderjava) | Bean | Lấy thay đổi đang chờ trong `GraphChangeReader` gửi vào Kafka, Kafka nhận đủ rồi mới xóa. |
| [`PublishConfig.java`](#publishconfigjava) | Cấu hình Spring | Thay bộ nghe mặc định của Spring Kafka bằng một bộ không ghi gì, vì bộ mặc định ghi ID của đỉnh vào nhật ký khi gửi hỏng. |
| [`ExportController.java`](#exportcontrollerjava) | Controller | Xuất dữ liệu của đồ thị ra CSV. |
| [`ExportService.java`](#exportservicejava) | Service | Xuất mọi đỉnh hoặc mọi cạnh của một loại ra CSV. |
| [`SampleController.java`](#samplecontrollerjava) | Controller | Một địa chỉ duy nhất: nạp dữ liệu mẫu vào đồ thị. |
| [`SampleService.java`](#sampleservicejava) | Service | Nạp dữ liệu mẫu. |

## `ChangeController.java`

*Controller, 62 dòng, `ingest/publish/web/ChangeController.java`.*

Bật, tắt và xem việc gửi thay đổi của một đồ thị ra Kafka.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Graph.Changes`](../catalog/hop-dong.md#graphjava), [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava), [`ChangeFeeds`](#changefeedsjava), [`ChangeSender`](#changesenderjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 22
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ChangeController {
    private final GraphCatalog graphs;
    private final ChangeFeeds feeds;
    private final ChangeSender sender;
    private final GraphChangeReader outbox;

    ChangeController(GraphCatalog graphs, ChangeFeeds feeds, ChangeSender sender, GraphChangeReader outbox) {
        this.graphs = graphs;
        this.feeds = feeds;
        this.sender = sender;
        this.outbox = outbox;
    }
```

- **Dòng 22.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 23.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 25.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 26.** `feeds`: [`ChangeFeeds`](#changefeedsjava). Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào.
- **Dòng 27.** `sender`: [`ChangeSender`](#changesenderjava). Lấy thay đổi đang chờ trong `GraphChangeReader` gửi vào Kafka, Kafka nhận đủ rồi mới xóa.
- **Dòng 28.** `outbox`: [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava). Những thay đổi của đồ thị đang chờ báo cho hệ thống khác.
- **Dòng 30.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 31.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ChangeController.Form`

```java 37
record Form(Changes changes) {}
```

- **Dòng 37.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `ChangeController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/changes`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này; và [`ChangeController.change`](#changecontrollerchange).*

```java 39
@Allow.SpaceAdmin
@GetMapping("/changes")
Object get(@PathVariable String space, @PathVariable String graph) {
    Graph found = graphs.get(space, graph);
    ChangeSender.State state = sender.state(found);
    boolean on = found.changes() != Changes.OFF;
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("ready", feeds.ready());
    view.put("changes", found.changes());
    view.put("topic", feeds.topic(found));
    view.put("waiting", on ? outbox.waiting(found) : 0);
    view.put("sent_at", on ? state.sentAt() : null);
    view.put("error", on ? state.error() : null);
    return view;
}
```

- **Dòng 39.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/changes`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 41.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 46.** [`ChangeFeeds.ready`](#changefeedsready): Người vận hành đã khai báo máy chủ Kafka chưa.
- **Dòng 48.** [`ChangeFeeds.topic`](#changefeedstopic): Tên không gian và đồ thị không có dấu gạch ngang, nên hai đồ thị không bao giờ trùng topic.
- **Dòng 49.** [`GraphChangeReader.waiting`](../graphdata/hop-dong.md#graphchangereaderjava): Số thay đổi chưa gửi. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ChangeController.change`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/changes`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit("Đổi việc gửi thay đổi ra Kafka")
@Allow.SpaceAdmin
@PutMapping("/changes")
Object change(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    feeds.change(graphs.get(space, graph), form.changes());
    return get(space, graph);
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi việc gửi thay đổi ra Kafka".
- **Dòng 56.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/changes`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 58.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 60.** `return get(space, graph);`: Sửa xong trả luôn trạng thái mới, giao diện khỏi hỏi thêm lần nữa.

## `ChangeFeeds.java`

*Service, 81 dòng, `ingest/publish/application/ChangeFeeds.java`.*

Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào.

Chiều ngược lại của nhập: đồ thị thay đổi thì báo ra Kafka cho hệ thống khác biết. Tên của ý tưởng: *Change Data Capture* (CDC).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Optional` (có thể có, có thể không, thay cho trả về null).
- Kafka: `NewTopic` (chủ đề Kafka sắp tạo), `TimeoutException` (Kafka không trả lời kịp), `KafkaException` (lỗi khi gửi qua Spring Kafka), `KafkaAdmin` (tạo và xem chủ đề).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `NestedExceptionUtils` (tìm lỗi gốc nằm trong cùng).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Graph.Changes`](../catalog/hop-dong.md#graphjava), [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava).

### Khai báo

```java 21
@Service
public class ChangeFeeds {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeFeeds.class);

    private final GraphChangeReader outbox;
    private final KafkaAdmin kafka;
    private final String servers;
    private final String prefix;
```

- **Dòng 21.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 23.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 25.** `outbox`: [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava). Những thay đổi của đồ thị đang chờ báo cho hệ thống khác.
- **Dòng 26.** `kafka`: tạo và xem chủ đề.

### `ChangeFeeds (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 30
ChangeFeeds(
        GraphChangeReader outbox,
        KafkaAdmin kafka,
        @Value("${spring.kafka.bootstrap-servers:}") String servers,
        @Value("${graph.changes.topic-prefix}") String prefix) {
    this.outbox = outbox;
    this.kafka = kafka;
    this.servers = servers;
    this.prefix = prefix;
}
```

- **Dòng 33.** [`@Value`](../annotation.md#value) trên `servers`: Lấy cài đặt `spring.kafka.bootstrap-servers`, không đặt thì là rỗng.
- **Dòng 34.** [`@Value`](../annotation.md#value) trên `prefix`: Lấy cài đặt `graph.changes.topic-prefix`, bắt buộc phải có, thiếu thì ứng dụng không khởi động.

### `ChangeFeeds.ready`

Người vận hành đã khai báo máy chủ Kafka chưa.

*Ai gọi: [`ChangeFeeds.change`](#changefeedschange), [`ChangeSender.sendAll`](#changesendersendall), [`ChangeController.get`](#changecontrollerget).*

```java 42
public boolean ready() {
    return !servers.isBlank();
}
```

- **Dòng 43.** `isBlank` của `String`: trống hoặc toàn dấu cách.

### `ChangeFeeds.topic`

Tên không gian và đồ thị không có dấu gạch ngang, nên hai đồ thị không bao giờ trùng topic.

*Ai gọi: [`ChangeFeeds.change`](#changefeedschange), [`ChangeSender.send`](#changesendersend-2), [`ChangeController.get`](#changecontrollerget).*

```java 47
public String topic(Graph graph) {
    return prefix + "-" + graph.space() + "-" + graph.name();
}
```

### `ChangeFeeds.change`

*Ai gọi: [`ChangeController.change`](#changecontrollerchange).*

```java 51
public void change(Graph graph, Changes changes) {
    check(changes != null, "Hãy chọn OFF, IDS hoặc FULL");
    if (changes != Changes.OFF) {
        check(
                ready(),
                "Máy chủ này chưa khai báo Kafka. Người vận hành cần đặt GRAPH_KAFKA_SERVERS rồi khởi động lại");
        prepare(topic(graph));
    }
    if (changes != graph.changes()) {
        outbox.change(graph, changes);
    }
}
```

- **Dòng 52.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 55.** [`ChangeFeeds.ready`](#changefeedsready): Người vận hành đã khai báo máy chủ Kafka chưa.
- **Dòng 57.** [`ChangeFeeds.prepare`](#changefeedsprepare): Có topic thì mới cho bật, để lỗi về quyền hay địa chỉ hiện ra ngay chứ không đợi tới lúc gửi. [`ChangeFeeds.topic`](#changefeedstopic): Tên không gian và đồ thị không có dấu gạch ngang, nên hai đồ thị không bao giờ trùng topic.
- **Dòng 60.** [`GraphChangeReader.change`](../graphdata/hop-dong.md#graphchangereaderjava): Từ lúc hàm này trả về, mọi lần ghi đều theo cách mới.

### `ChangeFeeds.prepare`

Có topic thì mới cho bật, để lỗi về quyền hay địa chỉ hiện ra ngay chứ không đợi tới lúc gửi.

*Ai gọi: [`ChangeFeeds.change`](#changefeedschange).*

```java 65
private void prepare(String topic) {
    try {
        // Không nói số phân vùng thì Kafka dùng số mặc định của nó. Topic có sẵn thì giữ nguyên.
        kafka.createOrModifyTopics(new NewTopic(topic, Optional.empty(), Optional.empty()));
        kafka.describeTopics(topic);
    } catch (KafkaException | org.apache.kafka.common.KafkaException e) {
        LOG.warn("Chưa chuẩn bị được topic {}", topic, e);
        throw bad("Chưa dùng được topic '%s' của Kafka: %s", topic, reason(e));
    }
}
```

- **Dòng 68.** Thử ngay lúc bật. Không có quyền tạo topic thì người bấm nút thấy lỗi, thay vì nửa đêm mới hiện trong nhật ký. `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 71.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

### `ChangeFeeds.reason`

*Ai gọi: [`ChangeFeeds.prepare`](#changefeedsprepare), [`ChangeSender.send`](#changesendersend).*

```java 76
public static String reason(Throwable error) {
    Throwable cause = NestedExceptionUtils.getMostSpecificCause(error);
    String text = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    return cause instanceof TimeoutException ? "Kafka không trả lời (" + text + ")" : text;
}
```

- **Dòng 77.** `NestedExceptionUtils.getMostSpecificCause(error)`: Lỗi Kafka bị bọc ba bốn lớp. Lấy lớp trong cùng, là nguyên nhân thật.

## `ChangeEvents.java`

*Lớp, 58 dòng, `ingest/publish/domain/ChangeEvents.java`.*

Viết thay đổi thành tin theo chuẩn CloudEvents 1.0, để bên nhận dùng được thư viện có sẵn.

**Mượn từ thư viện**

- Ngày giờ: `Instant` (một thời điểm, không tùy múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphChangeReader.Change`](../graphdata/hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Row`](../graphdata/hop-dong.md#graphchangereaderjava).

### Khai báo

```java 15
public final class ChangeEvents {
    public static final String CONTENT_TYPE = "application/cloudevents+json; charset=UTF-8";
    private static final String TYPE = "vn.graphplatform.";
    private static final JsonMapper JSON = JsonMapper.builder().build();
```

- **Dòng 18.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.

### `ChangeEvents.Event`

- `key`: các tin cùng khóa vào cùng một phân vùng nên giữ đúng thứ tự; null nếu tin này phải tới mọi phân vùng
- `body`: nội dung tin

```java 24
public record Event(String key, byte[] body) {}
```

### `ChangeEvents.of`

*Ai gọi: [`ChangeSender.send`](#changesendersend-2).*

```java 28
public static List<Event> of(Graph graph, Row row) {
    List<Event> events = new ArrayList<>();
    for (Change change : row.changes()) {
        byte[] body = JSON.writeValueAsBytes(envelope(graph, change, number(row, events.size()), row.time()));
        events.add(new Event(change.action().whole() ? null : change.kind() + "/" + change.id(), body));
    }
    return events;
}
```

- **Dòng 30.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 31.** `writeValueAsBytes` của `ObjectMapper`: viết đối tượng Java thành JSON dạng byte. [`ChangeEvents.number`](#changeeventsnumber): Gửi lại thì vẫn cùng số này.
- **Dòng 32.** Khóa của tin: `vertex/1:An`.

### `ChangeEvents.number`

Gửi lại thì vẫn cùng số này. Đủ số 0 ở đầu, nên so như chữ cũng ra đúng trước sau: một đợt gửi hỏng nửa chừng có thể làm tin mới tới trước rồi tin cũ mới tới, và bên nhận cần biết để bỏ tin cũ.

*Ai gọi: [`ChangeEvents.of`](#changeeventsof).*

```java 41
private static String number(Row row, int index) {
    return String.format(Locale.ROOT, "%016d-%03d", row.number(), index);
}
```

- **Dòng 42.** `0000000000000042-001`. So như chữ mà vẫn đúng thứ tự số, nhờ các số 0 ở đầu.

### `ChangeEvents.envelope`

Dạng *CloudEvents*, một chuẩn chung cho phong bì của sự kiện. Bên nhận viết bằng ngôn ngữ nào cũng có thư viện đọc sẵn.

*Ai gọi: [`ChangeEvents.of`](#changeeventsof).*

```java 45
private static Map<String, Object> envelope(Graph graph, Change change, String number, long time) {
    Map<String, Object> event = new LinkedHashMap<>();
    event.put("specversion", "1.0");
    event.put("id", number);
    event.put("source", "/graphspaces/" + graph.space() + "/graphs/" + graph.name());
    event.put("type", TYPE + change.kind() + "." + change.action().name().toLowerCase(Locale.ROOT));
    event.put("subject", change.id());
    event.put("time", Instant.ofEpochMilli(time).toString());
    event.put("sequence", number);
    event.put("datacontenttype", "application/json");
    event.put("data", change.data());
    return event;
}
```

- **Dòng 50.** `toLowerCase` của `String`: đổi về chữ thường.

### `ChangeEvents.ChangeEvents`

```java 26
private ChangeEvents() {}
```

## `ChangeSender.java`

*Bean, 133 dòng, `ingest/publish/integration/ChangeSender.java`.*

Lấy thay đổi đang chờ trong `GraphChangeReader` gửi vào Kafka, Kafka nhận đủ rồi mới xóa. Hỏng giữa chừng thì gửi lại, nên bên nhận có thể gặp một tin hai lần nhưng không bao giờ thiếu. Trong cụm thì chỉ máy chính gửi.

Mẫu **Transactional Outbox**. Ghi đồ thị rồi gửi Kafka là hai việc ở hai hệ thống, không chốt chung được. Cách giải: trong giao dịch ghi đồ thị, viết luôn "tin cần gửi" vào một ngăn riêng (`outbox`). Lớp này đi vòng, lấy tin trong ngăn đem gửi, gửi xong mới xóa.

Sập máy sau khi gửi, trước khi xóa: tin được gửi lần hai. Vì vậy bên nhận phải chịu được tin trùng. Tên của lời hứa này là *at-least-once*.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp), `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Kafka: `ProducerRecord` (một tin sắp gửi), `RecordHeader` (thông tin kèm theo một tin), `KafkaTemplate` (gửi tin).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`GraphSettings`](../catalog/hop-dong.md#graphsettingsjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava), [`GraphChangeReader.Row`](../graphdata/hop-dong.md#graphchangereaderjava), [`ChangeFeeds`](#changefeedsjava), [`ChangeEvents`](#changeeventsjava), [`ChangeEvents.Event`](#changeeventsjava).

### Khai báo

```java 32
@Component
public class ChangeSender {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeSender.class);
    private static final int AT_ONCE = 5000;
    /** Một đồ thị đổi liên tục không được chiếm hết lượt của những đồ thị khác. */
    private static final int ROUNDS = 20;
```

- **Dòng 32.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 34.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 47.** `feeds`: [`ChangeFeeds`](#changefeedsjava). Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào.
- **Dòng 48.** `outbox`: [`GraphChangeReader`](../graphdata/hop-dong.md#graphchangereaderjava). Những thay đổi của đồ thị đang chờ báo cho hệ thống khác.
- **Dòng 49.** `settings`: [`GraphSettings`](../catalog/hop-dong.md#graphsettingsjava). Những lựa chọn đi kèm một đồ thị.
- **Dòng 50.** `kafka`: gửi tin.
- **Dòng 51.** `states`: bảng tra từ khóa ra giá trị.

### `ChangeSender.State`

- `sentAt`: lần gửi được gần nhất kể từ khi máy này làm máy chính, null là chưa có
- `error`: vì sao đang không gửi được, null là vẫn ổn

```java 43
public record State(LocalDateTime sentAt, String error) {}
```

### `ChangeSender.state`

*Ai gọi: [`ChangeSender.send`](#changesendersend), [`ChangeController.get`](#changecontrollerget).*

```java 61
public State state(Graph graph) {
    return states.getOrDefault(graph.id(), NOTHING);
}
```

- **Dòng 62.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `ChangeSender.onLeadershipTaken`

*Ai gọi: Spring, khi có sự kiện.*

```java 65
@EventListener(LeadershipTaken.class)
void onLeadershipTaken() {
    states.clear();
}
```

- **Dòng 65.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = LeadershipTaken`, ngay trong giao dịch của bên phát.

### `ChangeSender.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 70
@EventListener
void onGraphDeleted(GraphDeleted event) {
    states.remove(event.graph().id());
}
```

- **Dòng 70.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `ChangeSender.sendAll`

*Ai gọi: bộ hẹn giờ của Spring.*

```java 75
@Scheduled(fixedDelayString = "${graph.changes.send-every:500ms}")
void sendAll() {
    if (feeds.ready()) {
        settings.sending().forEach(this::send);
    }
}
```

- **Dòng 75.** Mỗi nửa giây ngó một lần. Không có gì thì chỉ là một lần đọc RocksDB. [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong nửa giây, đổi được bằng cài đặt `graph.changes.send-every`.
- **Dòng 77.** [`ChangeFeeds.ready`](#changefeedsready): Người vận hành đã khai báo máy chủ Kafka chưa.
- **Dòng 78.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`GraphSettings.sending`](../catalog/hop-dong.md#graphsettingsjava): Những đồ thị đang gửi thay đổi ra ngoài. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `ChangeSender.send`

*Ai gọi: [`ChangeSender.sendAll`](#changesendersendall).*

```java 82
private void send(Graph graph) {
    try {
        for (int i = 0; i < ROUNDS; i++) {
            List<Row> rows = outbox.first(graph, AT_ONCE);
            if (rows.isEmpty()) {
                return;
            }
            send(graph, rows);
            outbox.sent(graph, rows);
            if (states.put(graph.id(), new State(LocalDateTime.now(), null)) instanceof State old
                    && old.error() != null) {
                LOG.info("Lại gửi được thay đổi của đồ thị {} ra Kafka", graph.name());
            }
        }
    } catch (RuntimeException e) {
        State before = state(graph);
        states.put(graph.id(), new State(before.sentAt(), ChangeFeeds.reason(e)));
        // Kafka hỏng thì lần nào cũng lỗi, nên chỉ ghi lần đầu.
        if (before.error() == null) {
            LOG.warn("Chưa gửi được thay đổi của đồ thị {} ra Kafka, sẽ thử lại", graph.name(), e);
        }
    }
}
```

- **Dòng 85.** [`GraphChangeReader.first`](../graphdata/hop-dong.md#graphchangereaderjava): Những dòng cũ nhất, đủ `most` thay đổi thì thôi.
- **Dòng 90.** `outbox.sent(graph, rows);`: Xóa **sau** khi Kafka xác nhận.
- **Dòng 91.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 93.** `info` của `Logger`: ghi một dòng thông tin.
- **Dòng 96.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 100.** `if (before.error() == null) {`: Kafka hỏng cả đêm mà ghi mỗi nửa giây một dòng thì nhật ký đầy ổ đĩa.

### `ChangeSender.send (2)`

*Ai gọi: [`ChangeSender.send`](#changesendersend).*

```java 106
private void send(Graph graph, List<Row> rows) {
    String topic = feeds.topic(graph);
    List<CompletableFuture<?>> sending = new ArrayList<>();
    for (Row row : rows) {
        for (Event event : ChangeEvents.of(graph, row)) {
            if (event.key() != null) {
                sending.add(send(topic, null, event));
            } else {
                // Mỗi phân vùng một bản, để ai đọc phân vùng nào cũng biết từ chỗ đó là bắt đầu lại.
                kafka.partitionsFor(topic)
                        .forEach(partition -> sending.add(send(topic, partition.partition(), event)));
            }
        }
    }
    kafka.flush();
    CompletableFuture.allOf(sending.toArray(CompletableFuture[]::new)).join();
}
```

- **Dòng 107.** [`ChangeFeeds.topic`](#changefeedstopic): Tên không gian và đồ thị không có dấu gạch ngang, nên hai đồ thị không bao giờ trùng topic.
- **Dòng 111.** `if (event.key() != null) {`: Tin về một đỉnh thì có khóa: cùng khóa vào cùng phân vùng nên giữ đúng thứ tự. Tin "đồ thị bị xóa sạch" thì mọi phân vùng đều phải nghe.
- **Dòng 116.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 121.** Gửi hết một loạt rồi mới chờ. Gửi một tin chờ một tin thì chậm hơn rất nhiều. `join` của `CompletableFuture`: chờ kết quả.

### `ChangeSender.send (3)`

*Ai gọi: [`ChangeSender.send`](#changesendersend-2).*

```java 124
private CompletableFuture<?> send(String topic, Integer partition, Event event) {
    return kafka.send(new ProducerRecord<>(
            topic,
            partition,
            null,
            event.key(),
            event.body(),
            List.of(new RecordHeader("content-type", ChangeEvents.CONTENT_TYPE.getBytes(StandardCharsets.UTF_8)))));
}
```

- **Dòng 131.** `of` của `List`: danh sách ghi sẵn, không sửa được. `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã.

### `ChangeSender.NOTHING`

```java 45
private static final State NOTHING = new State(null, null);
```

### `ChangeSender.feeds`

```java 47
private final ChangeFeeds feeds;
```

### `ChangeSender.outbox`

```java 48
private final GraphChangeReader outbox;
```

### `ChangeSender.settings`

```java 49
private final GraphSettings settings;
```

### `ChangeSender.kafka`

```java 50
private final KafkaTemplate<String, byte[]> kafka;
```

### `ChangeSender.states`

```java 51
private final Map<Long, State> states = new ConcurrentHashMap<>();
```

### `ChangeSender.ChangeSender`

```java 53
ChangeSender(
        ChangeFeeds feeds, GraphChangeReader outbox, GraphSettings settings, KafkaTemplate<String, byte[]> kafka) {
    this.feeds = feeds;
    this.outbox = outbox;
    this.settings = settings;
    this.kafka = kafka;
}
```

## `PublishConfig.java`

*Cấu hình Spring, 17 dòng, `ingest/publish/integration/PublishConfig.java`.*

Thay bộ nghe mặc định của Spring Kafka bằng một bộ không ghi gì, vì bộ mặc định ghi ID của đỉnh vào nhật ký khi gửi hỏng.

**Mượn từ thư viện**

- Kafka: `ProducerListener` (nghe kết quả gửi).

### Khai báo

```java 7
@Configuration(proxyBeanMethods = false)
class PublishConfig {
```

- **Dòng 7.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.

### `PublishConfig.quietListener`

Bộ nghe có sẵn của Spring ghi khóa của tin gửi hỏng vào log, mà khóa là ID của đỉnh, tức là dữ liệu của người dùng.

Thay bean có sẵn của Spring bằng một bản không làm gì. ID của đỉnh có thể là số căn cước, không được nằm trong nhật ký.

*Ai gọi: Spring, lúc khởi động.*

```java 13
@Bean
ProducerListener<Object, Object> quietListener() {
    return new ProducerListener<>() {};
}
```

- **Dòng 13.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

## `ExportController.java`

*Controller, 39 dòng, `ingest/export/web/ExportController.java`.*

Xuất dữ liệu của đồ thị ra CSV.

**Mượn từ thư viện**

- Spring MVC: `ResponseEntity` (câu trả lời kèm mã và phần đầu), `StreamingResponseBody` (gửi file lớn dần dần, không giữ hết trong bộ nhớ).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`ExportService`](#exportservicejava), [`RowReader`](dinh-dang.md#rowreaderjava), [`CsvDownload`](nguon-khai-bao.md#csvdownloadjava), [`ApiPaths`](../web/http.md#apipathsjava).

### Khai báo

```java 17
@RestController
class ExportController {
    private final ExportService exports;

    ExportController(ExportService exports) {
        this.exports = exports;
    }
```

- **Dòng 17.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 19.** `exports`: [`ExportService`](#exportservicejava). Xuất mọi đỉnh hoặc mọi cạnh của một loại ra CSV.

### `ExportController.export`

Mọi đỉnh hoặc cạnh của một loại, chỉ gồm những gì người gọi được xem. File này nhập lại được.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/export`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 26
@Allow.GraphReader
@GetMapping(ApiPaths.GRAPH + "/export")
ResponseEntity<StreamingResponseBody> export(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(defaultValue = "false") boolean edges,
        @RequestParam String label) {
    // Mở nguồn ngay ở đây, để thiếu quyền hay sai tên thì còn kịp báo lỗi thay vì trả về một file cụt.
    RowReader reader = exports.open(space, graph, edges, label);
    String user = CurrentUser.name();
    String fileName = graph + " - " + label + ".csv";
    return CsvDownload.of(fileName, out -> CurrentUser.as(user, () -> exports.write(reader, out)));
}
```

- **Dòng 26.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 27.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/export`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 29.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 31.** [`@RequestParam`](../annotation.md#requestparam) trên `edges`: Lấy từ phần sau dấu `?`, không gửi thì là `false`.
- **Dòng 32.** [`@RequestParam`](../annotation.md#requestparam) trên `label`: Lấy từ phần sau dấu `?`.
- **Dòng 34.** [`ExportService.open`](#exportserviceopen): Mở để đọc, chỉ gồm những gì người gọi được xem.
- **Dòng 35.** `String user = CurrentUser.name();`: Hàm viết file chạy trên một luồng khác, nơi không biết ai đang đăng nhập. Nhớ tên ở đây rồi mang sang.
- **Dòng 37.** [`CurrentUser.as`](../auth/hop-dong.md#currentuseras): Làm thay một người, với đúng quyền người đó đang có.

## `ExportService.java`

*Service, 46 dòng, `ingest/export/application/ExportService.java`.*

Xuất mọi đỉnh hoặc mọi cạnh của một loại ra CSV. File này nhập lại được.

Xuất chia hai bước. `open` chạy lúc máy chủ còn kịp trả lời "không có quyền". `write` chạy sau, khi trình duyệt đã bắt đầu nhận file.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `OutputStream` (dòng byte để ghi), `OutputStreamWriter` (đổi chữ thành byte rồi ghi), `Writer` (dòng chữ để ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`GraphSource`](noi-nguon.md#graphsourcejava), [`Source.Part`](noi-nguon.md#sourcejava), [`CsvWriter`](dinh-dang.md#csvwriterjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 18
@Service
public class ExportService {
    private final GraphSource source;

    ExportService(GraphSource source) {
        this.source = source;
    }
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 20.** `source`: [`GraphSource`](noi-nguon.md#graphsourcejava). Một loại đỉnh hoặc loại cạnh của đồ thị khác trong cùng không gian.

### `ExportService.open`

Mở để đọc, chỉ gồm những gì người gọi được xem. Thiếu quyền hay sai tên thì báo lỗi ngay ở đây.

*Ai gọi: [`ExportController.export`](#exportcontrollerexport).*

```java 27
public RowReader open(String space, String graph, boolean edges, String label) {
    return source.open(space, new GraphSource.Config(graph, edges, label), null, Part.all("export"));
}
```

- **Dòng 28.** Dùng lại đúng lớp đọc đồ thị khi **nhập**. Xuất ra chỉ là "đọc nguồn đồ thị, viết CSV".

### `ExportService.write`

- Trả về: số dòng đã ghi, không kể dòng tên cột

*Ai gọi: [`ExportController.export`](#exportcontrollerexport).*

```java 32
public long write(RowReader reader, OutputStream out) throws IOException {
    Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
    writer.write(CsvWriter.BOM + CsvWriter.line(reader.columns()));
    long written = 0;
    for (SourceRow row; (row = reader.next()) != null; written++) {
        List<Object> cells = new ArrayList<>();
        for (String column : reader.columns()) {
            cells.add(row.values().get(column));
        }
        writer.write(CsvWriter.line(cells));
    }
    writer.flush();
    return written;
}
```

- **Dòng 34.** [`RowReader.columns`](dinh-dang.md#rowreaderjava): Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau.
- **Dòng 36.** Khuôn "đọc tới khi hết": gán rồi so sánh trong cùng một điều kiện.

## `SampleController.java`

*Controller, 29 dòng, `ingest/sample/web/SampleController.java`.*

Một địa chỉ duy nhất: nạp dữ liệu mẫu vào đồ thị.

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`SampleService`](#sampleservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 13
@RestController
class SampleController {
    private final SampleService samples;
    private final GraphCatalog graphs;

    SampleController(SampleService samples, GraphCatalog graphs) {
        this.samples = samples;
        this.graphs = graphs;
    }
```

- **Dòng 13.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 15.** `samples`: [`SampleService`](#sampleservicejava). Nạp dữ liệu mẫu.
- **Dòng 16.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `SampleController.load`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/sample`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 23
@Audit("Nạp dữ liệu mẫu")
@Allow.GraphKeeper
@PostMapping(ApiPaths.GRAPH + "/sample")
Object load(@PathVariable String space, @PathVariable String graph, @RequestParam String dataset) {
    return samples.load(graphs.get(space, graph), dataset);
}
```

- **Dòng 23.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nạp dữ liệu mẫu".
- **Dòng 24.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 25.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/sample`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 26.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestParam`](../annotation.md#requestparam) trên `dataset`: Lấy từ phần sau dấu `?`.
- **Dòng 27.** [`SampleService.load`](#sampleserviceload): Chỉ thêm thứ còn thiếu, nên nạp lại lần nữa cũng không sửa hay xóa gì.

## `SampleService.java`

*Service, 86 dòng, `ingest/sample/application/SampleService.java`.*

Nạp dữ liệu mẫu. Mỗi bộ gồm một file câu lệnh schema và một file đỉnh, cạnh trong `resources/samples`.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Lõi Spring: `ClassPathResource` (file đóng gói cùng ứng dụng).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`IfExists`](../graphdata/kieu.md#ifexistsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava).

### Khai báo

```java 22
@Service
public class SampleService {
    private static final List<String> NAMES = List.of("kieu", "phan_mem", "phim");
    private static final JsonMapper JSON = JsonMapper.builder().build();
```

- **Dòng 22.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 24.** `NAMES`: danh sách có thứ tự.
- **Dòng 25.** `JSON`: đọc và viết JSON.
- **Dòng 42.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 43.** `graphs`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

### `SampleService.Link`

- `from`: tên của đỉnh nguồn trong cùng file

```java 28
record Link(String from, String to, Map<String, Object> properties) {
```

### `SampleService.Link (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 29
Link {
    properties = properties == null ? Map.of() : properties;
}
```

- **Dòng 30.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `SampleService.Sample`

- `vertices`: theo từng loại, danh sách thuộc tính của các đỉnh
- `edges`: theo từng loại, danh sách các cạnh

```java 38
record Sample(Map<String, List<Map<String, Object>>> vertices, Map<String, List<Link>> edges) {}
```

### `SampleService.Loaded`

```java 40
record Loaded(int vertices, int edges) {}
```

### `SampleService.load`

Chỉ thêm thứ còn thiếu, nên nạp lại lần nữa cũng không sửa hay xóa gì.

*Ai gọi: [`SampleController.load`](#samplecontrollerload).*

```java 51
public Loaded load(Graph graph, String name) {
    if (!NAMES.contains(name)) {
        throw missing("Không có bộ dữ liệu mẫu '%s'", name);
    }
    Sample sample = JSON.readValue(read(name + ".json"), Sample.class);
    schemas.run(graph, read(name + ".groovy"));
    return graphs.write(graph, editor -> {
        Map<Object, Object> ids = new HashMap<>();
        for (Map.Entry<String, List<Map<String, Object>>> vertices :
                sample.vertices().entrySet()) {
            for (Map<String, Object> properties : vertices.getValue()) {
                Vertex vertex = editor.addVertex(vertices.getKey(), null, properties, IfExists.KEEP);
                ids.put(properties.get("tên"), vertex.id());
            }
        }
        int count = 0;
        for (Map.Entry<String, List<Link>> edges : sample.edges().entrySet()) {
            for (Link link : edges.getValue()) {
                Object source = ids.get(link.from());
                Object target = ids.get(link.to());
                editor.addEdge(edges.getKey(), source, target, link.properties(), IfExists.KEEP);
                count++;
            }
        }
        return new Loaded(ids.size(), count);
    });
}
```

- **Dòng 52.** `if (!NAMES.contains(name)) {`: Tên bộ mẫu đi vào đường dẫn file. Chỉ nhận tên trong danh sách thì không ai xin được `../../mat-khau`.
- **Dòng 55.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 56.** [`SchemaCatalog.run`](../schema/hop-dong.md#schemacatalogjava): Chạy câu lệnh schema.
- **Dòng 57.** [`GraphDataService.write`](../graphdata/hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 60.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 62.** File mẫu nối các đỉnh bằng tên cho dễ đọc. Nhớ tên → ID thật để tạo cạnh.

### `SampleService.read`

*Ai gọi: [`SampleService.load`](#sampleserviceload).*

```java 79
private static String read(String file) {
    try (InputStream in = new ClassPathResource("samples/" + file).getInputStream()) {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 80.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `SampleService.schemas`

```java 42
private final SchemaCatalog schemas;
```

### `SampleService.graphs`

```java 43
private final GraphDataService graphs;
```

### `SampleService.SampleService`

```java 45
SampleService(SchemaCatalog schemas, GraphDataService graphs) {
    this.schemas = schemas;
    this.graphs = graphs;
}
```

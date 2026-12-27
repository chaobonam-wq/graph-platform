# Raft: thống nhất giữa các máy

Thuộc module [`cluster`](../cluster.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`FullCopy.java`](#fullcopyjava) | Lớp | Trọn bộ kho của một máy chủ gửi sang máy khác, dùng khi máy đó mới vào hoặc tụt lại quá xa. |
| [`LeaderChanged.java`](#leaderchangedjava) | Record | Khác với [`LeadershipTaken`](mot-may.md#leadershiptakenjava): sự kiện này phát ở **mọi** máy khi biết có máy chính mới, kể cả khi máy chính là máy khác. |
| [`LeaderOnlySchedules.java`](#leaderonlyschedulesjava) | Cấu hình Spring | Trong cụm thì những việc `@Scheduled` chỉ chạy ở máy chính. |
| [`Leadership.java`](#leadershipjava) | Bean | Canh xem máy này có được bầu làm máy chính không. |
| [`LogPosition.java`](#logpositionjava) | Record | Các kho đã có mọi thay đổi tới đâu trong nhật ký chung. |
| [`RaftCluster.java`](#raftclusterjava) | Bean | Xem và đổi thành phần của cụm. |
| [`RaftNode.java`](#raftnodejava) | Bean | Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. |
| [`RaftOptions.java`](#raftoptionsjava) | Lớp | Cấu hình của Ratis. |
| [`SqlFence.java`](#sqlfencejava) | Bean | Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi, kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay. |
| [`StoreStateMachine.java`](#storestatemachinejava) | Lớp | Nối Raft với các kho: Raft quyết định thứ tự các thay đổi, lớp này làm theo từng cái một. |

## `FullCopy.java`

*Lớp, 122 dòng, `cluster/raft/FullCopy.java`.*

Trọn bộ kho của một máy chủ gửi sang máy khác, dùng khi máy đó mới vào hoặc tụt lại quá xa. Trên đường đi nó là một file zip: dòng đầu cho biết đang ở đâu trong nhật ký và có những kho nào, rồi tới từng file, cuối cùng là một mục trống để biết đã nhận đủ.

Máy mới vào cụm thì chưa có gì. Đọc lại toàn bộ nhật ký từ ngày đầu là không thể, vì phần cũ đã bị cắt. Nên nó xin trọn bộ kho của một máy khác qua HTTP.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `BufferedInputStream` (đọc từng cục lớn cho nhanh), `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `OutputStream` (dòng byte để ghi).
- Mạng: `URI` (địa chỉ đã tách thành từng phần).
- Gọi HTTP ra ngoài: `HttpClient` (người gọi HTTP có sẵn của Java), `HttpRequest` (yêu cầu sắp gửi), `HttpResponse` (câu trả lời nhận về), `BodyHandlers` (nhận phần thân thành chuỗi, file hay dòng đọc).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Nén: `Deflater` (bộ nén), `ZipEntry` (một file bên trong file zip), `ZipInputStream` (đọc zip từ một dòng byte), `ZipOutputStream` (ghi ra file zip).

### Khai báo

```java 29
final class FullCopy {
    static final String PATH = "/cluster/snapshot";
    static final String SECRET = "X-Graph-Secret";
    private static final String CONTENTS = "contents";
    private static final String END = "end";
    private static final Duration CONNECT = Duration.ofSeconds(5);
```

- **Dòng 30.** `static final String PATH = "/cluster/snapshot";`: Địa chỉ để máy khác tới lấy. [`ForwardFilter`](chuyen-tiep.md#forwardfilterjava) đón địa chỉ này trước cả phần đăng nhập, và đòi mật khẩu chung.
- **Dòng 32.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 33.** `private static final String END = "end";`: Mục cuối của file zip. Nhận được nó nghĩa là đã đủ. Đường truyền đứt giữa chừng thì không có.
- **Dòng 34.** `CONNECT`: một khoảng thời gian.

### `FullCopy.Contents`

- `stores`: tên mọi kho phải có

Trang bìa của gói hàng: chụp lúc nào, có những kho nào.

```java 37
record Contents(LogPosition position, List<String> stores) {
```

- **Dòng 37.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `FullCopy.Contents.lines`

*Ai gọi: [`FullCopy.write`](#fullcopywrite), [`StoreStateMachine.tryOthers`](#storestatemachinetryothers).*

```java 38
List<String> lines() {
    List<String> lines = new ArrayList<>(List.of(position.toString()));
    lines.addAll(stores);
    return lines;
}
```

- **Dòng 39.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `FullCopy.Contents.parse`

*Ai gọi: [`FullCopy.fetch`](#fullcopyfetch), [`StoreStateMachine.useCopy`](#storestatemachineusecopy).*

```java 44
static Contents parse(List<String> lines) {
    return new Contents(
            LogPosition.parse(lines.getFirst()),
            lines.subList(1, lines.size()).stream()
                    .filter(line -> !line.isBlank())
                    .toList());
}
```

- **Dòng 46.** `Position.parse(lines.getFirst())`: Dòng đầu là vị trí trong nhật ký, các dòng sau mỗi dòng một tên kho. `getFirst` của `List`: phần tử đầu.
- **Dòng 47.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `subList` của `List`: một khúc của danh sách, chưa chép ra.
- **Dòng 48.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `isBlank` của `String`: trống hoặc toàn dấu cách. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 49.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `FullCopy.write`

- `folder`: mỗi thư mục con là một kho

*Ai gọi: [`StoreStateMachine.send`](#storestatemachinesend).*

```java 56
static void write(Contents contents, Path folder, OutputStream out) throws IOException {
    ZipOutputStream zip = new ZipOutputStream(out);
    // File của RocksDB đã nén sẵn rồi.
    zip.setLevel(Deflater.NO_COMPRESSION);
    zip.putNextEntry(new ZipEntry(CONTENTS));
    zip.write(String.join("\n", contents.lines()).getBytes(StandardCharsets.UTF_8));
    for (String store : contents.stores()) {
        for (Path file : files(folder.resolve(store))) {
            zip.putNextEntry(new ZipEntry(store + "/" + file.getFileName()));
            Files.copy(file, zip);
        }
    }
    zip.putNextEntry(new ZipEntry(END));
    zip.finish();
    out.flush();
}
```

- **Dòng 59.** `zip.setLevel(Deflater.NO_COMPRESSION);`: Nén cái đã nén chỉ tốn CPU mà không nhỏ đi.
- **Dòng 60.** `zip.putNextEntry(new ZipEntry(CONTENTS));`: `putNextEntry` là mở một file mới bên trong zip. Trang bìa đi đầu để bên nhận biết ngay có đáng nhận tiếp không.
- **Dòng 61.** `getBytes` của `String`: đổi chuỗi thành byte theo bảng mã. `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 62.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 63.** `resolve` của `Path`: đường dẫn tới thứ nằm bên trong thư mục này.
- **Dòng 65.** `Files.copy(file, zip);`: Chép thẳng từ đĩa ra mạng, không nạp cả file vào bộ nhớ.
- **Dòng 69.** `zip.finish();`: Viết phần kết của zip mà **không đóng** `out`, vì `out` là của máy chủ web.

### `FullCopy.fetch`

Chép từ một máy khác về thư mục trống `into`.

- Trả về: null nếu máy đó còn chưa tới thay đổi số `atLeast`, chép về cũng không đủ

*Ai gọi: [`StoreStateMachine.tryOthers`](#storestatemachinetryothers).*

```java 78
static Contents fetch(String httpAddress, String secret, long atLeast, Path into)
        throws IOException, InterruptedException {
    try (HttpClient client = HttpClient.newBuilder().connectTimeout(CONNECT).build()) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://" + httpAddress + PATH))
                .header(SECRET, secret)
                .build();
        HttpResponse<InputStream> answer = client.send(request, BodyHandlers.ofInputStream());
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(answer.body(), 1 << 16))) {
            if (answer.statusCode() != 200) {
                throw new IOException(httpAddress + " trả lời " + answer.statusCode());
            }
            ZipEntry first = zip.getNextEntry();
            if (first == null || !first.getName().equals(CONTENTS)) {
                throw new IOException(httpAddress + " gửi về thứ không hiểu được");
            }
            Contents contents = Contents.parse(new String(zip.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList());
            if (contents.position().index() < atLeast) {
                return null;
            }
            for (String store : contents.stores()) {
                Files.createDirectories(into.resolve(store));
            }
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals(END)) {
                    return contents;
                }
                Path file = into.resolve(entry.getName()).normalize();
                if (!file.startsWith(into)) {
                    throw new IOException("Tên file lạ: " + entry.getName());
                }
                Files.copy(zip, file);
            }
            throw new IOException("Đường truyền từ " + httpAddress + " bị đứt giữa chừng");
        }
    }
}
```

- **Dòng 80.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 84.** `BodyHandlers.ofInputStream()`: Nhận câu trả lời dưới dạng dòng chảy, tới đâu ghi đĩa tới đó. `send` của `HttpClient`: gửi yêu cầu và chờ trả lời.
- **Dòng 85.** `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 94.** `lines` của `String`: đi qua từng dòng chữ.
- **Dòng 96.** `if (contents.position().index() < atLeast) {`: Máy kia cũng đang chậm, bộ kho của nó thiếu đúng phần mình cần. Thử máy khác.
- **Dòng 100.** `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi.
- **Dòng 106.** `Path file = into.resolve(entry.getName()).normalize();`: Tên file do máy kia gửi. Tên như `../../x` sẽ trỏ ra ngoài thư mục. `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn.
- **Dòng 107.** `if (!file.startsWith(into))`: Chặn kiểu tấn công gọi là *Zip Slip*: file zip chứa tên có `..` để ghi đè file ở chỗ khác.
- **Dòng 112.** `bị đứt giữa chừng`: Ra khỏi vòng lặp mà chưa gặp mục `end` thì là thiếu.

### `FullCopy.files`

*Ai gọi: [`FullCopy.write`](#fullcopywrite).*

```java 117
private static List<Path> files(Path folder) throws IOException {
    try (Stream<Path> all = Files.list(folder)) {
        return all.filter(Files::isRegularFile).sorted().toList();
    }
}
```

- **Dòng 118.** `Files.list(folder)`: Trả về một `Stream` đang giữ thư mục mở, nên phải nằm trong `try (…)` để được đóng. `list` của `Files`: liệt kê thư mục. Phải đóng lại sau khi dùng.
- **Dòng 119.** `sorted` của `Stream`: sắp thứ tự. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `FullCopy.FullCopy`

```java 53
private FullCopy() {}
```

## `LeaderChanged.java`

*Record, 4 dòng, `cluster/raft/LeaderChanged.java`.*

Khác với [`LeadershipTaken`](mot-may.md#leadershiptakenjava): sự kiện này phát ở **mọi** máy khi biết có máy chính mới, kể cả khi máy chính là máy khác. Chỉ [`Forwarder`](chuyen-tiep.md#forwarderjava) nghe. Nó nằm trong thư mục `raft` chứ không ở `event`, vì đó là chuyện nội bộ của module này.

- `address`: địa chỉ API của máy chính mới

Phát ra ở: [`Leadership.look`](#leadershiplook). Nghe ở: [`Forwarder.onLeaderChanged`](chuyen-tiep.md#forwarderonleaderchanged).

### Khai báo

```java 4
public record LeaderChanged(String address) {}
```

## `LeaderOnlySchedules.java`

*Cấu hình Spring, 72 dòng, `cluster/raft/LeaderOnlySchedules.java`.*

Trong cụm thì những việc `@Scheduled` chỉ chạy ở máy chính. Máy khác tới giờ cũng bỏ qua, vì không được ghi gì.

Trong code có nhiều hàm `@Scheduled`: tới giờ sao lưu, dọn nhật ký, chạy việc nhập theo lịch. Ba máy cùng chạy thì sao lưu ba lần. Lớp này sửa ở một chỗ cho tất cả: thay bộ hẹn giờ của Spring bằng bộ hẹn giờ biết hỏi "máy này có đang là máy chính không".

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `Instant` (một thời điểm, không tùy múi giờ).
- Nhiều luồng cùng chạy: `ScheduledFuture` (việc đã hẹn giờ, hủy được).
- Việc theo lịch: `TaskScheduler` (nơi hẹn giờ), `Trigger` (tính lần chạy kế tiếp), `SimpleAsyncTaskScheduler` (bộ hẹn giờ dùng luồng ảo).

### Khai báo

```java 16
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class LeaderOnlySchedules {
```

- **Dòng 16.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.
- **Dòng 17.** `@ConditionalOnBooleanProperty("graph.cluster.enabled")`: Chỉ có tác dụng khi chạy cụm. Chạy một máy thì Spring dùng bộ hẹn giờ thường. [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.

### `LeaderOnlySchedules.taskScheduler`

*Ai gọi: Spring, lúc khởi động.*

```java 19
@Bean
TaskScheduler taskScheduler(RaftNode node) {
    Scheduler scheduler = new Scheduler(node);
    scheduler.setVirtualThreads(true);
    scheduler.setThreadNamePrefix("scheduling-");
    return scheduler;
}
```

- **Dòng 19.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 20.** `TaskScheduler taskScheduler(RaftNode node)`: Tên hàm là tên bean. Spring tìm đúng tên `taskScheduler` để chạy các hàm `@Scheduled`.
- **Dòng 22.** `scheduler.setVirtualThreads(true);`: Việc theo giờ (`cron`, `fixedRate`) mỗi lần chạy trên một luồng ảo. Việc kiểu `fixedDelay` thì bộ hẹn giờ này vẫn chạy lần lượt trên một luồng.

### `LeaderOnlySchedules.Scheduler`

Mẫu **Decorator**: giữ nguyên bộ hẹn giờ của Spring, bọc thêm một câu hỏi quanh từng việc.

```java 27
private static final class Scheduler extends SimpleAsyncTaskScheduler {
    private final transient RaftNode node;

    Scheduler(RaftNode node) {
        this.node = node;
    }
```

- **Dòng 27.** `extends SimpleAsyncTaskScheduler`: thừa hưởng từ thư viện: bộ hẹn giờ dùng luồng ảo.
- **Dòng 28.** `node`: [`RaftNode`](#raftnodejava). Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 31.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `LeaderOnlySchedules.Scheduler.onlyLeading`

*Ai gọi: [`LeaderOnlySchedules.Scheduler.schedule`](#leaderonlyschedulesschedulerschedule), [`LeaderOnlySchedules.Scheduler.schedule`](#leaderonlyschedulesschedulerschedule-2), [`LeaderOnlySchedules.Scheduler.scheduleAtFixedRate`](#leaderonlyschedulesschedulerscheduleatfixedrate), [`LeaderOnlySchedules.Scheduler.scheduleAtFixedRate`](#leaderonlyschedulesschedulerscheduleatfixedrate-2), [`LeaderOnlySchedules.Scheduler.scheduleWithFixedDelay`](#leaderonlyschedulesschedulerschedulewithfixeddelay), [`LeaderOnlySchedules.Scheduler.scheduleWithFixedDelay`](#leaderonlyschedulesschedulerschedulewithfixeddelay-2).*

```java 34
private Runnable onlyLeading(Runnable task) {
    return () -> {
        if (node.leading()) {
            task.run();
        }
    };
}
```

- **Dòng 35.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 36.** `if (node.leading()) {`: Hỏi **lúc tới giờ chạy**, không phải lúc đăng ký lịch, vì vai máy chính đổi được.

### `LeaderOnlySchedules.Scheduler.schedule`

Sáu hàm giống nhau vì lớp cha có sáu cách hẹn giờ. Quên một hàm là có một loại lịch chạy ở mọi máy.

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.schedule`.*

```java 42
@Override
public ScheduledFuture<?> schedule(Runnable task, Trigger trigger) {
    return super.schedule(onlyLeading(task), trigger);
}
```

- **Dòng 42.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `LeaderOnlySchedules.Scheduler.schedule (2)`

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.schedule`.*

```java 47
@Override
public ScheduledFuture<?> schedule(Runnable task, Instant start) {
    return super.schedule(onlyLeading(task), start);
}
```

### `LeaderOnlySchedules.Scheduler.scheduleAtFixedRate`

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.scheduleAtFixedRate`.*

```java 52
@Override
public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Instant start, Duration period) {
    return super.scheduleAtFixedRate(onlyLeading(task), start, period);
}
```

### `LeaderOnlySchedules.Scheduler.scheduleAtFixedRate (2)`

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.scheduleAtFixedRate`.*

```java 57
@Override
public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Duration period) {
    return super.scheduleAtFixedRate(onlyLeading(task), period);
}
```

### `LeaderOnlySchedules.Scheduler.scheduleWithFixedDelay`

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.scheduleWithFixedDelay`.*

```java 62
@Override
public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Instant start, Duration delay) {
    return super.scheduleWithFixedDelay(onlyLeading(task), start, delay);
}
```

### `LeaderOnlySchedules.Scheduler.scheduleWithFixedDelay (2)`

*Ai gọi: thư viện, qua `SimpleAsyncTaskScheduler.scheduleWithFixedDelay`.*

```java 67
@Override
public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Duration delay) {
    return super.scheduleWithFixedDelay(onlyLeading(task), delay);
}
```

## `Leadership.java`

*Bean, 181 dòng, `cluster/raft/Leadership.java`.*

Canh xem máy này có được bầu làm máy chính không. Được bầu thì phải làm đủ các bước nhận vai rồi mới nhận yêu cầu; thôi vai thì dừng mọi việc đang chạy. Mọi bước chạy trên một luồng duy nhất nên không bao giờ vừa nhận vừa thôi.

Ratis chỉ nói "máy này được bầu". Từ đó tới lúc nhận được yêu cầu còn nhiều bước, và bước nào cũng có thể hỏng. Lớp này là người canh cửa.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian), `AtomicBoolean` (đúng/sai mà nhiều luồng đổi an toàn).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `DisposableBean` (có hàm chạy khi ứng dụng tắt), `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- Spring Boot: `ApplicationReadyEvent` (ứng dụng đã sẵn sàng nhận yêu cầu).

**Dùng của dự án:** [`LeadershipLost`](mot-may.md#leadershiplostjava), [`LeadershipTaken`](mot-may.md#leadershiptakenjava).

### Khai báo

```java 21
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class Leadership implements DisposableBean {
    private static final Logger LOG = LoggerFactory.getLogger(Leadership.class);
    private static final long LOOK_MS = 100;
    private static final long RETRY_MS = 1_000;
    /** Nhận vai hỏng chừng này lần liền thì để máy khác thử. */
    private static final int GIVE_UP_AFTER = 5;

    private static final long SYNC_BYTES = 256L << 20;
    private static final long SYNC_EVERY = TimeUnit.MINUTES.toNanos(10);

    private final RaftNode node;
    private final RaftCluster cluster;
    private final SqlFence sql;
    private final ApplicationEventPublisher events;
    private final AtomicBoolean syncing = new AtomicBoolean();
    private volatile boolean stopping;
    private Thread watcher;
    /** Đang giữ vai ở nhiệm kỳ nào, 0 là không giữ. */
    private volatile long term;

    private int failures;
    private String leader;
    private long lastSync = System.nanoTime();

    Leadership(RaftNode node, RaftCluster cluster, SqlFence sql, ApplicationEventPublisher events) {
        this.node = node;
        this.cluster = cluster;
        this.sql = sql;
        this.events = events;
    }
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 23.** `implements`: `DisposableBean` (có hàm chạy khi ứng dụng tắt).
- **Dòng 24.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 25.** `private static final long LOOK_MS = 100;`: Mỗi giây ngó mười lần. Đổi máy chính chậm thêm nhiều nhất 0,1 giây vì chuyện ngó.
- **Dòng 30.** `private static final long SYNC_BYTES = 256L << 20;`: `<< 20` là nhân 1.048.576, tức 256 MB.
- **Dòng 33.** `node`: [`RaftNode`](#raftnodejava). Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính.
- **Dòng 34.** `cluster`: [`RaftCluster`](#raftclusterjava). Xem và đổi thành phần của cụm.
- **Dòng 35.** `sql`: [`SqlFence`](#sqlfencejava). Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi, kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay.
- **Dòng 36.** `events`: phát sự kiện cho ai đang nghe.
- **Dòng 37.** `syncing`: đúng/sai mà nhiều luồng đổi an toàn.
- **Dòng 38.** `volatile`: một luồng đổi thì luồng khác thấy ngay.
- **Dòng 41.** `private volatile long term;`: *Nhiệm kỳ* là số tăng dần, mỗi lần bầu tăng thêm. Biết đang giữ nhiệm kỳ nào thì phát hiện được "mất vai rồi được bầu lại".
- **Dòng 45.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 47.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `Leadership.start`

*Ai gọi: Spring, khi có sự kiện.*

```java 54
@EventListener(ApplicationReadyEvent.class)
void start() throws IOException {
    node.start();
    watcher = Thread.ofPlatform().name("leadership").start(this::watch);
}
```

- **Dòng 54.** `@EventListener(ApplicationReadyEvent.class)`: Ứng dụng dựng xong hết rồi mới vào cụm. Vào sớm thì có thể được bầu khi chưa sẵn sàng. [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = ApplicationReadyEvent`, ngay trong giao dịch của bên phát.
- **Dòng 57.** `Thread.ofPlatform()`: Luồng thật của hệ điều hành, vì vòng lặp này sống suốt đời máy chủ. `ofPlatform` của `Thread`: luồng thật của hệ điều hành.

### `Leadership.watch`

*Ai gọi: [`Leadership.start`](#leadershipstart).*

```java 60
private void watch() {
    while (!stopping) {
        try {
            look();
            Thread.sleep(LOOK_MS);
        } catch (InterruptedException e) {
            return;
        } catch (RuntimeException e) {
            LOG.error("Lỗi khi canh vai máy chính", e);
            pause();
        }
    }
}
```

- **Dòng 64.** `sleep` của `Thread`: ngủ một lúc.
- **Dòng 65.** `} catch (InterruptedException e) {`: Có ai bảo dừng thì thôi. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 68.** `LOG.error("Lỗi khi canh vai máy chính", e);`: Lỗi gì cũng phải canh tiếp. Luồng này chết là máy không bao giờ nhận vai nữa. `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.

### `Leadership.look`

*Ai gọi: [`Leadership.watch`](#leadershipwatch).*

```java 74
private void look() {
    boolean elected = node.elected();
    long now = node.term();
    // Mất vai rồi được bầu lại ngay thì cũng phải nhận vai từ đầu, vì giữa hai lần có thể đã có máy khác làm máy
    // chính.
    if (term != 0 && (!elected || now != term || !node.leading())) {
        stepDown();
    }
    if (elected && term == 0) {
        takeOver(now);
    }

    String address = node.leaderAddress();
    if (address != null && !address.equals(leader)) {
        leader = address;
        events.publishEvent(new LeaderChanged(address));
    }
    syncSometimes();
}
```

- **Dòng 75.** [`RaftNode.elected`](#raftnodeelected): Được bầu, và đã làm theo xong mọi thay đổi của các máy chính trước.
- **Dòng 79.** Đang giữ vai mà: không còn được bầu, hoặc nhiệm kỳ đã khác, hoặc quyền ghi đã bị rút.
- **Dòng 82.** `if (elected && term == 0) {`: Được bầu mà chưa nhận vai.
- **Dòng 86.** [`RaftNode.leaderAddress`](#raftnodeleaderaddress): Địa chỉ API của máy chính, null nếu chưa bầu xong.
- **Dòng 89.** `events.publishEvent(new LeaderChanged(address));`: Báo cho [`Forwarder`](chuyen-tiep.md#forwarderjava) thả những yêu cầu đang chờ máy chính cũ. `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.
- **Dòng 91.** [`Leadership.syncSometimes`](#leadershipsyncsometimes): Đẩy các kho xuống ổ đĩa mất một lúc, nên làm ở luồng khác.

### `Leadership.takeOver`

Thứ tự ở đây là phần quan trọng nhất của lớp.

*Ai gọi: [`Leadership.look`](#leadershiplook).*

```java 94
private void takeOver(long now) {
    long start = System.nanoTime();
    try {
        sql.takeOver(node::confirm);
        long sqlDone = System.nanoTime();
        node.allowWrites(true);
        events.publishEvent(new LeadershipTaken(node.latest()));
        node.announceStores();
        node.serve(true);
        term = now;
        failures = 0;
        LOG.info(
                "Máy này bắt đầu làm máy chính, nhiệm kỳ {}. Nhận vai hết {} "
                        + "ms, trong đó {} ms giành quyền ghi SQL",
                now,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                TimeUnit.NANOSECONDS.toMillis(sqlDone - start));
    } catch (RuntimeException e) {
        stepDown();
        if (stopping) {
            return;
        }
        LOG.error("Được bầu làm máy chính nhưng chưa nhận vai được, sẽ thử lại", e);
        if (++failures >= GIVE_UP_AFTER) {
            failures = 0;
            cluster.giveUp();
        }
        pause();
    }
}
```

- **Dòng 97.** `sql.takeOver(node::confirm);`: **Bước 1.** Giành quyền ghi bảng SQL và cắt kết nối của máy chính cũ. Xong bước này máy cũ không ghi được gì vào SQL nữa.
- **Dòng 99.** `node.allowWrites(true);`: **Bước 2.** Cho phép ghi vào nhật ký chung. Phải trước bước 3 vì những nơi nghe sự kiện cần ghi.
- **Dòng 100.** `events.publishEvent(new LeadershipTaken(node.latest()));`: **Bước 3.** Mọi module quên bộ nhớ đệm cũ và làm tiếp việc dở. Sự kiện của Spring chạy ngay tại chỗ, nên về tới dòng dưới là mọi nơi đã làm xong.
- **Dòng 101.** `node.announceStores();`: **Bước 4.** Gửi danh sách kho vào nhật ký. Máy nào thiếu kho sẽ tự phát hiện.
- **Dòng 102.** `node.serve(true);`: **Bước 5.** Bây giờ mới nhận yêu cầu của người dùng.
- **Dòng 105.** `info` của `Logger`: ghi một dòng thông tin.
- **Dòng 117.** `if (++failures >= GIVE_UP_AFTER)`: Năm lần liền không nhận được vai, ví dụ máy này không nối được PostgreSQL, thì nhường cho máy khác thử.
- **Dòng 119.** [`RaftCluster.giveUp`](#raftclustergiveup): Thôi làm máy chính, máy nào thay cũng được.

### `Leadership.stepDown`

*Ai gọi: [`Leadership.look`](#leadershiplook), [`Leadership.takeOver`](#leadershiptakeover), [`Leadership.destroy`](#leadershipdestroy).*

```java 125
private void stepDown() {
    node.serve(false);
    node.allowWrites(false);
    term = 0;
    events.publishEvent(new LeadershipLost());
    LOG.info("Máy này không còn là máy chính");
}
```

- **Dòng 126.** `node.serve(false);`: Ngược với nhận vai: đóng cửa trước, rút quyền ghi sau.

### `Leadership.syncSometimes`

Đẩy các kho xuống ổ đĩa mất một lúc, nên làm ở luồng khác.

Các kho không ép xuống đĩa sau mỗi thay đổi, vì nhật ký đã chắc chắn trên đĩa rồi. Lâu lâu mới ép một lần để cắt bớt nhật ký.

*Ai gọi: [`Leadership.look`](#leadershiplook).*

```java 134
private void syncSometimes() {
    long bytes = node.unsynced();
    if (bytes == 0
            || bytes < SYNC_BYTES && System.nanoTime() - lastSync < SYNC_EVERY
            || !syncing.compareAndSet(false, true)) {
        return;
    }
    lastSync = System.nanoTime();
    Thread.ofVirtual().start(() -> {
        try {
            node.sync();
        } catch (RuntimeException e) {
            if (!stopping) {
                LOG.warn("Chưa đẩy được dữ liệu xuống ổ đĩa, lát nữa thử lại", e);
            }
        } finally {
            syncing.set(false);
        }
    });
}
```

- **Dòng 137.** Chưa tới 256 MB **và** chưa đủ 10 phút thì chưa làm.
- **Dòng 138.** `!syncing.compareAndSet(false, true)`: Chuyển từ `false` sang `true` trong một bước không ai xen vào được. Trả `false` nghĩa là lần trước còn đang chạy. `compareAndSet` của `AtomicBoolean`: chỉ đổi nếu đang đúng giá trị này. Nhiều luồng cùng thử thì chỉ một luồng được.
- **Dòng 142.** `ofVirtual` của `Thread`: luồng ảo, rẻ tới mức mở hàng nghìn cái được.
- **Dòng 147.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.
- **Dòng 149.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.

### `Leadership.pause`

*Ai gọi: [`Leadership.watch`](#leadershipwatch), [`Leadership.takeOver`](#leadershiptakeover).*

```java 155
private void pause() {
    try {
        Thread.sleep(RETRY_MS);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}
```

- **Dòng 159.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `Leadership.destroy`

Tắt có chủ ý thì nhường vai trước, để máy khác thay ngay chứ không phải chờ hết giờ mới bầu.

*Ai gọi: thư viện, qua `DisposableBean.destroy`.*

```java 164
@Override
public void destroy() throws InterruptedException {
    stopping = true;
    if (watcher == null) {
        return;
    }
    watcher.join();
    if (term == 0) {
        return;
    }
    stepDown();
    try {
        cluster.giveUp();
    } catch (RuntimeException e) {
        LOG.warn("Chưa nhường được vai máy chính, các máy khác sẽ tự bầu", e);
    }
}
```

- **Dòng 164.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 170.** `watcher.join();`: Chờ luồng canh dừng hẳn. Không thì nó có thể nhận vai lại đúng lúc đang tắt. `join` của `Thread`: chờ luồng kia chạy xong.
- **Dòng 176.** `cluster.giveUp();`: Nhường trước khi tắt, máy khác thay ngay thay vì phải chờ hết giờ mới biết.

## `LogPosition.java`

*Record, 45 dòng, `cluster/raft/LogPosition.java`.*

Các kho đã có mọi thay đổi tới đâu trong nhật ký chung.

Ba con số đủ để nói "tôi đang ở đâu": nhiệm kỳ, số thứ tự thay đổi, và đồng hồ. Ghi thành một dòng chữ để người trông máy mở file ra đọc được.

- `time`: đồng hồ của máy chính lúc gửi thay đổi đó

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Đọc ghi file: `FileChannel` (đọc ghi file ở mức thấp, ép được dữ liệu xuống đĩa).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file), `StandardCopyOption` (lựa chọn khi chép: ghi đè, chuyển một phát), `StandardOpenOption` (lựa chọn khi mở file).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Đồng thuận Raft (Ratis): `TermIndex` (nhiệm kỳ và số thứ tự của một dòng).

### Khai báo

```java 19
record LogPosition(long term, long index, long time) {
```

### `LogPosition.toTermIndex`

*Ai gọi: [`StoreStateMachine.initialize`](#storestatemachineinitialize), [`StoreStateMachine.getLatestSnapshot`](#storestatemachinegetlatestsnapshot), [`StoreStateMachine.notifyInstallSnapshotFromLeader`](#storestatemachinenotifyinstallsnapshotfromleader), [`StoreStateMachine.reinitialize`](#storestatemachinereinitialize).*

```java 20
TermIndex toTermIndex() {
    return TermIndex.valueOf(term, index);
}
```

### `LogPosition.toString`

*Ai gọi: [`FullCopy.Contents.lines`](#fullcopycontentslines), [`StoreStateMachine.save`](#storestatemachinesave).*

```java 24
@Override
public String toString() {
    return term + " " + index + " " + time;
}
```

- **Dòng 24.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `LogPosition.parse`

*Ai gọi: [`FullCopy.Contents.parse`](#fullcopycontentsparse), [`StoreStateMachine`](#storestatemachine-tạo).*

```java 29
static LogPosition parse(String line) {
    String[] parts = line.strip().split(" ");
    return new LogPosition(Long.parseLong(parts[0]), Long.parseLong(parts[1]), Long.parseLong(parts[2]));
}
```

- **Dòng 30.** `split` của `String`: cắt chuỗi tại dấu ngăn cách. `strip` của `String`: bỏ dấu cách ở hai đầu.

### `LogPosition.write`

Ghi ra file khác rồi mới đổi chỗ, để không bao giờ có một file dở dang mang tên này.

*Ai gọi: [`StoreStateMachine.save`](#storestatemachinesave), [`StoreStateMachine.tryOthers`](#storestatemachinetryothers).*

```java 35
static void write(Path file, List<String> lines) throws IOException {
    Files.createDirectories(file.getParent());
    Path fresh = file.resolveSibling(file.getFileName() + ".new");
    try (FileChannel out = FileChannel.open(
            fresh, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
        out.write(ByteBuffer.wrap(String.join("\n", lines).getBytes(StandardCharsets.UTF_8)));
        out.force(true);
    }
    Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
}
```

- **Dòng 37.** File bên cạnh, cùng thư mục nên cùng ổ đĩa. Đổi tên trong cùng ổ đĩa mới là một bước.
- **Dòng 40.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.
- **Dòng 41.** `out.force(true);`: Ép xuống đĩa thật. `write` xong thì dữ liệu mới chỉ nằm ở bộ nhớ của hệ điều hành.
- **Dòng 43.** `StandardCopyOption.ATOMIC_MOVE`: Mất điện lúc này thì còn file cũ hoặc file mới, không bao giờ là nửa file. `move` của `Files`: đổi tên hoặc chuyển chỗ file.

## `RaftCluster.java`

*Bean, 185 dòng, `cluster/raft/RaftCluster.java`.*

Xem và đổi thành phần của cụm. Chỉ máy chính làm được, mà yêu cầu nào cũng được chuyển tới máy chính nên không phải lo.

Phần quản trị: ai trong cụm, thêm, bớt, nhường vai. Phần chạy hằng ngày nằm ở [`RaftNode`](#raftnodejava).

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Mạng: `InetSocketAddress` (địa chỉ IP kèm số cổng), `Socket` (một kết nối mạng).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp), `TimeUnit` (đơn vị thời gian).
- Đồng thuận Raft (Ratis): `ServerRpcProto` (thông tin liên lạc với một máy), `RaftPeer` (một máy trong nhóm), `RaftPeerId` (mã của máy), `SetConfigurationRequest` (yêu cầu đổi danh sách máy), `TransferLeadershipRequest` (yêu cầu nhường vai chính), `Division` (phần của một nhóm trên máy này).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`Cluster`](mot-may.md#clusterjava), [`ClusterMember`](mot-may.md#clustermemberjava).

### Khai báo

```java 32
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class RaftCluster implements Cluster {
    private static final Logger LOG = LoggerFactory.getLogger(RaftCluster.class);
    private static final long HAND_OVER_MS = 5_000;
    private static final long ANSWER_FIRST_MS = 300;
    private static final int REACH_MS = 3_000;
    /** Máy nào im lâu hơn thế này thì coi là không liên lạc được. */
    private static final long SILENT_MS = 5_000;

    private final RaftNode node;

    RaftCluster(RaftNode node) {
        this.node = node;
    }
```

- **Dòng 32.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 33.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 34.** `implements`: [`Cluster`](mot-may.md#clusterjava) (Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính).
- **Dòng 35.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 37.** `private static final long ANSWER_FIRST_MS = 300;`: Để câu trả lời kịp về tới trình duyệt trước khi máy này thôi vai.
- **Dòng 42.** `node`: [`RaftNode`](#raftnodejava). Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính.

### `RaftCluster.enabled`

*Làm theo lời hứa của [`Cluster.enabled`](mot-may.md#clusterjava). Ai gọi: [`ServerController.list`](../operations/theo-doi.md#servercontrollerlist), [`ConfigController.config`](../operations/dung-chung.md#configcontrollerconfig).*

```java 48
@Override
public boolean enabled() {
    return true;
}
```

- **Dòng 48.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `RaftCluster.leading`

*Làm theo lời hứa của [`Cluster.leading`](mot-may.md#clusterjava). Ai gọi: [`TokenService.owner`](../auth/dich-vu.md#tokenserviceowner).*

```java 53
@Override
public boolean leading() {
    return node.leading();
}
```

### `RaftCluster.servers`

*Làm theo lời hứa của [`Cluster.servers`](mot-may.md#clusterjava). Ai gọi: [`RaftCluster.handOver`](#raftclusterhandover), [`RaftCluster.giveUp`](#raftclustergiveup), [`RaftCluster.remove`](#raftclusterremove), [`ServerController.list`](../operations/theo-doi.md#servercontrollerlist). Kiểm thử gọi thẳng: `RaftNodeTest`.*

```java 58
@Override
public List<Server> servers() {
    Division division = node.division();
    long last = division.getRaftLog().getLastEntryTermIndex() == null
            ? 0
            : division.getRaftLog().getLastEntryTermIndex().getIndex();
    List<ServerRpcProto> followers =
            division.getInfo().getRoleInfoProto().getLeaderInfo().getFollowerInfoList();
    long[] received = division.getInfo().getFollowerMatchIndices();
    RaftPeerId leader = division.getInfo().getLeaderId();
    List<Server> servers = new ArrayList<>();
    for (RaftPeer peer : peers()) {
        boolean isLeader = peer.getId().equals(leader);
        boolean alive = isLeader;
        long behind = 0;
        for (int i = 0; i < followers.size() && !isLeader; i++) {
            if (!RaftPeerId.valueOf(followers.get(i).getId().getId()).equals(peer.getId())) {
                continue;
            }
            alive = followers.get(i).getLastRpcElapsedTimeMs() < SILENT_MS;
            behind = received != null && i < received.length ? Math.max(0, last - received[i]) : 0;
        }
        servers.add(new Server(
                peer.getId().toString(), peer.getAdminAddress(), peer.getAddress(), isLeader, alive, behind));
    }
    servers.sort(Comparator.comparing(Server::id));
    return servers;
}
```

- **Dòng 66.** `getFollowerMatchIndices()`: Mỗi máy đã nhận tới thay đổi số mấy. Lấy số cuối trừ đi là còn thiếu bao nhiêu.
- **Dòng 73.** `for (int i = 0; i < followers.size() && !isLeader; i++)`: Hai danh sách của Ratis xếp cùng thứ tự, nên vị trí `i` ở bên này là vị trí `i` ở bên kia.
- **Dòng 75.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 77.** `getLastRpcElapsedTimeMs() < SILENT_MS`: Máy phụ trả lời máy chính nhiều lần mỗi giây. Im quá 5 giây là có chuyện.
- **Dòng 78.** `max` của `Math`: lấy số lớn hơn. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 83.** `comparing` của `Comparator`: sắp theo một giá trị của phần tử.

### `RaftCluster.peers`

*Ai gọi: [`RaftCluster.servers`](#raftclusterservers), [`RaftCluster.add`](#raftclusteradd), [`RaftCluster.remove`](#raftclusterremove).*

```java 87
private Collection<RaftPeer> peers() {
    return node.division().getRaftConf().getCurrentPeers();
}
```

### `RaftCluster.handOver`

*Làm theo lời hứa của [`Cluster.handOver`](mot-may.md#clusterjava). Ai gọi: [`ServerController.handOver`](../operations/theo-doi.md#servercontrollerhandover). Kiểm thử gọi thẳng: `RaftNodeTest`.*

```java 91
@Override
public void handOver(String id) {
    Server next = servers().stream()
            .filter(server -> server.id().equals(id))
            .findFirst()
            .orElseThrow(() -> bad("Cụm không có máy '%s'", id));
    check(!next.leading(), "Máy '%s' đang là máy chính rồi", id);
    check(next.alive(), "Không liên lạc được với máy '%s' nên chưa nhường được", id);
    CompletableFuture.delayedExecutor(
                    ANSWER_FIRST_MS,
                    TimeUnit.MILLISECONDS,
                    work -> Thread.ofVirtual().start(work))
            .execute(() -> {
                try {
                    handOverNow(id);
                } catch (RuntimeException e) {
                    LOG.warn("Máy này vẫn là máy chính", e);
                }
            });
}
```

- **Dòng 95.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 96.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 97.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 98.** `check(next.alive()`: Nhường cho máy đang hỏng thì cả hệ thống đứng.
- **Dòng 99.** `CompletableFuture.delayedExecutor(`: Hẹn 0,3 giây sau làm ở luồng khác, còn hàm này trả lời ngay.

### `RaftCluster.handOverNow`

*Ai gọi: [`RaftCluster.handOver`](#raftclusterhandover), [`RaftCluster.giveUp`](#raftclustergiveup).*

```java 112
void handOverNow(String id) {
    node.finishRequests();
    try {
        node.change(
                "Chưa nhường được cho máy '" + id + "'",
                (server, client, group, call) -> server.transferLeadership(new TransferLeadershipRequest(
                        client, node.self(), group, call, RaftPeerId.valueOf(id), HAND_OVER_MS)));
    } finally {
        node.acceptRequests();
    }
}
```

- **Dòng 113.** `node.finishRequests();`: Chờ các yêu cầu đang dở làm xong, không nhận thêm.
- **Dòng 120.** `node.acceptRequests();`: Nằm trong `finally`: nhường được hay không cũng mở cửa lại. Nhường được rồi thì [`ForwardFilter`](chuyen-tiep.md#forwardfilterjava) chuyển yêu cầu sang máy mới.

### `RaftCluster.giveUp`

Thôi làm máy chính, máy nào thay cũng được.

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover), [`Leadership.destroy`](#leadershipdestroy).*

```java 125
void giveUp() {
    servers().stream()
            .filter(other -> !other.leading() && other.alive())
            .min(Comparator.comparing(Server::behind))
            .ifPresent(next -> handOverNow(next.id()));
}
```

- **Dòng 128.** `.min(Comparator.comparing(Server::behind))`: Chọn máy còn sống và theo kịp nhất, nó nhận vai nhanh nhất.
- **Dòng 129.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `RaftCluster.add`

*Làm theo lời hứa của [`Cluster.add`](mot-may.md#clusterjava). Ai gọi: [`ServerController.add`](../operations/theo-doi.md#servercontrolleradd). Kiểm thử gọi thẳng: `RaftNodeTest`.*

```java 132
@Override
public void add(ClusterMember clusterMember) {
    List<RaftPeer> after = new ArrayList<>(peers());
    check(
            after.stream().noneMatch(peer -> peer.getId().toString().equals(clusterMember.id())),
            "Cụm đã có máy '%s'",
            clusterMember.id());
    reach(clusterMember, clusterMember.httpPort());
    reach(clusterMember, clusterMember.raftPort());
    after.add(RaftNode.peer(clusterMember));
    reconfigure("Chưa thêm được máy '" + clusterMember.id() + "'", after);
}
```

- **Dòng 136.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.
- **Dòng 139.** [`RaftCluster.reach`](#raftclusterreach): Hỏi trước cho nhanh.

### `RaftCluster.reach`

Hỏi trước cho nhanh. Để Ratis tự phát hiện thì mất nửa phút.

*Ai gọi: [`RaftCluster.add`](#raftclusteradd).*

```java 146
private static void reach(ClusterMember clusterMember, int port) {
    try (Socket socket = new Socket()) {
        socket.connect(new InetSocketAddress(clusterMember.host(), port), REACH_MS);
    } catch (IOException e) {
        throw bad(
                "Không nối được tới %s:%d, hãy xem máy '%s' đã chạy chưa",
                clusterMember.host(), port, clusterMember.id());
    }
}
```

- **Dòng 148.** Chỉ mở kết nối rồi đóng, để biết có ai nghe ở đó không.

### `RaftCluster.remove`

*Làm theo lời hứa của [`Cluster.remove`](mot-may.md#clusterjava). Ai gọi: [`ServerController.remove`](../operations/theo-doi.md#servercontrollerremove). Kiểm thử gọi thẳng: `RaftNodeTest`.*

```java 156
@Override
public void remove(String id) {
    List<Server> others =
            servers().stream().filter(server -> !server.id().equals(id)).toList();
    List<RaftPeer> after = new ArrayList<>(peers());
    check(after.removeIf(peer -> peer.getId().toString().equals(id)), "Cụm không có máy '%s'", id);
    check(!after.isEmpty(), "Không bỏ được máy cuối cùng");
    check(
            !RaftPeerId.valueOf(id).equals(node.self()),
            "Máy này đang là máy chính, hãy nhường vai đó cho máy khác trước");
    check(
            others.stream().filter(Server::alive).count() * 2 > others.size(),
            "Bỏ máy '%s' thì không còn quá nửa số máy đang chạy, hệ thống sẽ dừng",
            id);
    reconfigure("Chưa bỏ được máy '" + id + "'", after);
}
```

- **Dòng 161.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.
- **Dòng 167.** `count() * 2 > others.size()`: Raft cần quá nửa số máy sống. Cụm ba máy mà một máy đang hỏng, bỏ nhầm máy khỏe thì còn 1 trên 2, không quá nửa, hệ thống dừng. `count` của `Stream`: đếm.

### `RaftCluster.reconfigure`

*Ai gọi: [`RaftCluster.add`](#raftclusteradd), [`RaftCluster.remove`](#raftclusterremove).*

```java 173
private void reconfigure(String failure, List<RaftPeer> after) {
    node.change(
            failure,
            (server, client, group, call) -> server.setConfiguration(new SetConfigurationRequest(
                    client,
                    node.self(),
                    group,
                    call,
                    SetConfigurationRequest.Arguments.newBuilder()
                            .setServersInNewConf(after)
                            .build())));
}
```

- **Dòng 182.** `setServersInNewConf(after)`: Gửi **danh sách mới** đầy đủ, không gửi "thêm một" hay "bớt một". Ratis lo phần chuyển từ danh sách cũ sang.

## `RaftNode.java`

*Bean, 361 dòng, `cluster/raft/RaftNode.java`.*

Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. Phần bầu cử và nhật ký do Apache Ratis lo.

Lớp trung tâm của cụm. Với module `store` nó là [`ChangeLog`](../store/byte-va-nhat-ky.md#changelogjava): nơi nhận mọi thay đổi. Với phần còn lại của module này nó là người biết ai đang là máy chính.

**Raft** là cách để nhiều máy đồng ý với nhau về một danh sách việc, theo cùng thứ tự. Thư viện Apache Ratis lo phần khó. Lớp này chỉ gửi vào và hỏi ra.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `OutputStream` (dòng byte để ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp), `CompletionException` (việc chạy sau bị lỗi), `TimeUnit` (đơn vị thời gian), `AtomicInteger` (số đếm nhiều luồng tăng an toàn), `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `LongPredicate` (số nguyên lớn vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Đồng thuận Raft (Ratis): `ClientId` (mã của bên gửi), `Message` (nội dung gửi đi), `RaftClientReply` (câu trả lời của cụm), `RaftClientRequest` (yêu cầu gửi vào cụm), `RaftGroup` (nhóm các máy), `RaftGroupId` (mã của nhóm), `RaftPeer` (một máy trong nhóm), `RaftPeerId` (mã của máy), `SnapshotManagementRequest` (yêu cầu chụp lại trạng thái), `ResourceUnavailableException` (cụm đang quá tải), `RaftServer` (phần chạy Raft trên máy này), `Division` (phần của một nhóm trên máy này), `StartupOption` (mở sổ cũ hay tạo sổ mới).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`ClusterSettings`](mot-may.md#clustersettingsjava), [`ClusterMember`](mot-may.md#clustermemberjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`GraphStores`](../store/kho.md#graphstoresjava), [`Replica`](../store/kho.md#replicajava), [`NotLeadingException`](../store/kho.md#notleadingexceptionjava), [`Change`](../store/byte-va-nhat-ky.md#changejava), [`ChangeLog`](../store/byte-va-nhat-ky.md#changelogjava).

### Khai báo

```java 50
@Component
@EnableConfigurationProperties(ClusterSettings.class)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
public class RaftNode implements ChangeLog, AutoCloseable {
    /** Địa chỉ để máy khác tới chép trọn bộ kho, và dòng mang mật khẩu chung của cụm. */
    public static final String COPY_PATH = FullCopy.PATH;

    public static final String SECRET_HEADER = FullCopy.SECRET;
    private static final Logger LOG = LoggerFactory.getLogger(RaftNode.class);
    private static final RaftGroupId GROUP =
            RaftGroupId.valueOf(UUID.nameUUIDFromBytes("graph-platform".getBytes(StandardCharsets.UTF_8)));
    private static final long ANSWER_SECONDS = 120;
    private static final long LEAVE_WITHIN = TimeUnit.SECONDS.toNanos(3);

    private final ClusterSettings settings;
    private final GraphStores stores;
    private final Replica replica;
    private final StoreStateMachine machine;
    private final RaftServer server;
    private final RaftPeerId self;
    private final ClientId client = ClientId.randomId();
    private final AtomicLong calls = new AtomicLong();
    /** Đã được phép ghi vào nhật ký, và đã làm xong mọi việc chuẩn bị để nhận yêu cầu. */
    private volatile boolean writable;

    private volatile boolean leading;
    /** Sắp nhường vai: làm nốt yêu cầu đang dở, không nhận thêm. */
    private volatile boolean leaving;

    private final AtomicInteger requests = new AtomicInteger();
```

- **Dòng 50.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 51.** [`@EnableConfigurationProperties`](../annotation.md#enableconfigurationproperties) Đăng ký `value = ClusterSettings` làm bean, để chỗ khác xin được.
- **Dòng 52.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 53.** `implements`: [`ChangeLog`](../store/byte-va-nhat-ky.md#changelogjava) (Nhật ký chung của các máy chủ); `AutoCloseable`.
- **Dòng 58.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 59.** `GROUP`: mã của nhóm.
- **Dòng 60.** `RaftGroupId.valueOf(UUID.nameUUIDFromBytes(`: Mã nhóm sinh từ chữ `graph-platform`, nên máy nào cũng tính ra cùng một mã.
- **Dòng 61.** `private static final long ANSWER_SECONDS = 120;`: Chờ lâu tới vậy vì bỏ chờ thì không biết việc đã ghi hay chưa.
- **Dòng 64.** `settings`: [`ClusterSettings`](mot-may.md#clustersettingsjava).
- **Dòng 65.** `stores`: [`GraphStores`](../store/kho.md#graphstoresjava). Mở, tạo và xóa kho dữ liệu.
- **Dòng 66.** `replica`: [`Replica`](../store/kho.md#replicajava). Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung.
- **Dòng 67.** `machine`: [`StoreStateMachine`](#storestatemachinejava). Nối Raft với các kho: Raft quyết định thứ tự các thay đổi, lớp này làm theo từng cái một.
- **Dòng 68.** `server`: phần chạy Raft trên máy này.
- **Dòng 69.** `self`: mã của máy.
- **Dòng 70.** `client`: mã của bên gửi.
- **Dòng 71.** `calls`: số đếm lớn nhiều luồng tăng an toàn.
- **Dòng 73.** `private volatile boolean writable;`: `volatile` để luồng khác thấy ngay khi đổi. Hai cờ riêng vì giữa lúc nhận vai có đoạn đã được ghi mà chưa được nhận yêu cầu.
- **Dòng 79.** `private final AtomicInteger requests = new AtomicInteger();`: Đếm số yêu cầu đang làm dở.

### `RaftNode (tạo)`

*Kiểm thử gọi thẳng: `Trio`.*

```java 81
RaftNode(ClusterSettings settings, GraphStores stores) throws IOException {
    this.settings = settings;
    this.stores = stores;
    this.self = RaftPeerId.valueOf(settings.self().id());
    this.replica = stores.join(this);
    if (isEmpty(settings.directory().resolve("log"))) {
        // Vị trí cũ thuộc về một nhật ký không còn nữa.
        Files.deleteIfExists(settings.directory().resolve("position"));
        replica.restart();
    }
    this.machine = new StoreStateMachine(
            replica,
            stores.folder(""),
            settings.directory(),
            settings.secret(),
            this::others,
            () -> writable = false);
    this.server = RaftServer.newBuilder()
            .setServerId(self)
            .setGroup(RaftGroup.valueOf(
                    GROUP, settings.founders().stream().map(RaftNode::peer).toList()))
            .setProperties(RaftOptions.of(settings))
            .setStateMachine(machine)
            .setOption(StartupOption.RECOVER)
            .build();
}
```

- **Dòng 85.** `this.replica = stores.join(this);`: Báo cho [`GraphStores`](../store/kho.md#graphstoresjava): từ nay ghi gì cũng phải qua tôi. Nhận về bản sao để làm theo.
- **Dòng 86.** `if (isEmpty(settings.directory().resolve("log")))`: Nhật ký mới tinh sẽ đánh số lại từ đầu. Số cũ mà các kho còn nhớ sẽ làm chúng tưởng "đã làm rồi" và bỏ qua.
- **Dòng 88.** `deleteIfExists` của `Files`: xóa file nếu có.
- **Dòng 89.** [`Replica.restart`](../store/kho.md#replicarestart): Nhật ký mới tinh thì đánh số lại từ đầu, nên phải quên những số cũ.
- **Dòng 101.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`ClusterSettings.founders`](mot-may.md#clustersettingsfounders): Những máy lập nên cụm.
- **Dòng 104.** `setOption(StartupOption.RECOVER)`: Có dữ liệu cũ thì dùng tiếp, không xóa đi làm lại.

### `RaftNode.isEmpty`

*Ai gọi: [`RaftNode`](#raftnode-tạo).*

```java 108
private static boolean isEmpty(Path directory) throws IOException {
    if (!Files.isDirectory(directory)) {
        return true;
    }
    try (Stream<Path> files = Files.list(directory)) {
        return files.findAny().isEmpty();
    }
}
```

- **Dòng 113.** `isEmpty` của `Optional`: có phải là không có giá trị không.

### `RaftNode.peer`

*Ai gọi: [`RaftCluster.add`](#raftclusteradd), [`RaftNode`](#raftnode-tạo).*

```java 117
static RaftPeer peer(ClusterMember clusterMember) {
    return RaftPeer.newBuilder()
            .setId(clusterMember.id())
            .setAddress(clusterMember.raftAddress())
            .setAdminAddress(clusterMember.httpAddress())
            .build();
}
```

- **Dòng 121.** `.setAdminAddress(clusterMember.httpAddress())`: Ratis có sẵn một ô cho "địa chỉ quản trị". Ta để địa chỉ API ở đó, nhờ vậy biết máy chính là biết luôn chuyển yêu cầu đi đâu.

### `RaftNode.start`

*Ai gọi: [`Leadership.start`](#leadershipstart). Kiểm thử gọi thẳng: `Trio`.*

```java 125
void start() throws IOException {
    server.start();
}
```

### `RaftNode.Request`

Một yêu cầu quản trị gửi tới chính máy này.

Kiểu hàm nhận bốn thứ mà mọi yêu cầu quản trị của Ratis đều cần, để [`RaftNode.change`](#raftnodechange) lo chung phần báo lỗi.

```java 130
interface Request {
    RaftClientReply send(RaftServer server, ClientId client, RaftGroupId group, long call) throws IOException;
}
```

- **Dòng 130.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 131.** `send`. Ai gọi: [`RaftNode.change`](#raftnodechange).

### `RaftNode.change`

*Ai gọi: [`RaftCluster.handOverNow`](#raftclusterhandovernow), [`RaftCluster.reconfigure`](#raftclusterreconfigure).*

```java 134
void change(String failure, Request request) {
    try {
        RaftClientReply reply = request.send(server, client, GROUP, calls.incrementAndGet());
        if (!reply.isSuccess()) {
            throw reply.getException();
        }
    } catch (IOException e) {
        LOG.warn(failure, e);
        throw DomainException.bad("%s. Lý do nằm trong nhật ký của máy chính", failure);
    }
}
```

- **Dòng 136.** `incrementAndGet` của `AtomicLong`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.
- **Dòng 141.** `LOG.warn(failure, e);`: Người dùng đọc một câu ngắn. Lý do kỹ thuật nằm ở nhật ký.

### `RaftNode.self`

*Ai gọi: [`RaftCluster.handOverNow`](#raftclusterhandovernow), [`RaftCluster.remove`](#raftclusterremove), [`RaftCluster.reconfigure`](#raftclusterreconfigure).*

```java 146
RaftPeerId self() {
    return self;
}
```

### `RaftNode.division`

*Ai gọi: [`RaftCluster.servers`](#raftclusterservers), [`RaftCluster.peers`](#raftclusterpeers), [`RaftNode.elected`](#raftnodeelected), [`RaftNode.stopped`](#raftnodestopped), [`RaftNode.term`](#raftnodeterm), [`RaftNode.leaderAddress`](#raftnodeleaderaddress) và 1 chỗ khác.*

```java 150
Division division() {
    try {
        return server.getDivision(GROUP);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

### `RaftNode.check`

*Làm theo lời hứa của [`ChangeLog.check`](../store/byte-va-nhat-ky.md#changelogjava). Ai gọi: [`RaftNode.append`](#raftnodeappend), [`StoreTransaction.use`](../store/kho.md#storetransactionuse).*

```java 160
@Override
public void check() {
    if (!writable) {
        throw new NotLeadingException();
    }
}
```

- **Dòng 160.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 162.** `if (!writable) {`: Hỏi một biến trong bộ nhớ, rất rẻ, nên gọi được trước mỗi lần ghi.

### `RaftNode.append`

Đường đi của **mọi** lần ghi trong cụm. Về được tới đây nghĩa là đa số máy đã giữ thay đổi.

*Làm theo lời hứa của [`ChangeLog.append`](../store/byte-va-nhat-ky.md#changelogjava). Ai gọi: [`RaftNode.announceStores`](#raftnodeannouncestores), [`GraphStores.send`](../store/kho.md#graphstoressend), [`GraphStores.create`](../store/kho.md#graphstorescreate), [`GraphStores.copy`](../store/kho.md#graphstorescopy), [`GraphStores.delete`](../store/kho.md#graphstoresdelete), [`StoreTransaction.share`](../store/kho.md#storetransactionshare-2).*

```java 167
@Override
public void append(Change change, LongPredicate shortcut) {
    check();
    StoreStateMachine.Local message = StoreStateMachine.Local.of(change, shortcut);
    DomainException.check(
            message.content().size() <= settings.largestWrite().toBytes(),
            "Một lần ghi lớn %d MB, quá mức %d MB mà cụm máy chủ cho phép. Hãy chia nhỏ ra, "
                    + "hoặc tăng graph.cluster.largest-write",
            message.content().size() >> 20,
            settings.largestWrite().toMegabytes());
    RaftClientRequest request = request(message, RaftClientRequest.writeRequestType());
    while (true) {
        try {
            ask(request);
            return;
        } catch (ResourceUnavailableException e) {
            // Hàng chờ đang đầy, thay đổi này chưa vào nhật ký nên gửi lại được.
            pause();
        } catch (IOException e) {
            throw new NotLeadingException(
                    "Hệ thống đang chuyển sang máy chủ khác nên không biết việc này đã ghi xong hay "
                            + "chưa. Hãy xem lại rồi thử lại",
                    e);
        }
    }
}
```

- **Dòng 169.** [`RaftNode.check`](#raftnodecheck): Máy này còn được ghi không.
- **Dòng 170.** Gói thay đổi thành byte để gửi đi, và kèm "cách làm nhanh" chỉ dùng ở máy này.
- **Dòng 171.** `DomainException.check(`: Quá lớn thì vùng đệm của Ratis không chứa nổi. Báo trước bằng câu người dùng hiểu được.
- **Dòng 177.** `RaftClientRequest request = request(message`: Tạo **ngoài** vòng lặp. Gửi lại cùng một yêu cầu với cùng số hiệu thì Ratis nhận ra và không ghi hai lần.
- **Dòng 180.** [`RaftNode.ask`](#raftnodeask): Không dừng giữa chừng được, kể cả khi người hỏi đã bỏ đi: thay đổi đã gửi thì phải biết kết cục của nó.
- **Dòng 182.** `} catch (ResourceUnavailableException e) {`: Hàng chờ đầy, chắc chắn chưa vào nhật ký, nên thử lại vô hại.
- **Dòng 187.** Câu báo lỗi nói thật. Có thể đã ghi, có thể chưa. Tự gửi lại sang máy khác thì có thể thành hai lần.

### `RaftNode.confirm`

Chắc chắn máy này vẫn là máy chính ngay lúc này, chứ không phải đã bị thay mà chưa biết.

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover), [`ForwardFilter.leading`](chuyen-tiep.md#forwardfilterleading). Kiểm thử gọi thẳng: `RaftNodeTest`, `ForwardFilterTest`.*

```java 195
public void confirm() {
    try {
        ask(request(Message.EMPTY, RaftClientRequest.readRequestType()));
    } catch (IOException e) {
        throw new NotLeadingException();
    }
}
```

- **Dòng 197.** `RaftClientRequest.readRequestType()`: Một câu hỏi đọc rỗng. Ratis chỉ trả lời nếu đa số máy còn công nhận máy này. Đa số vừa xác nhận xong thì trả lời ngay, không phải hỏi lại qua mạng.

### `RaftNode.request`

*Ai gọi: [`RaftNode.append`](#raftnodeappend), [`RaftNode.confirm`](#raftnodeconfirm).*

```java 203
private RaftClientRequest request(Message message, RaftClientRequest.Type type) {
    return RaftClientRequest.newBuilder()
            .setClientId(client)
            .setServerId(self)
            .setGroupId(GROUP)
            .setCallId(calls.incrementAndGet())
            .setMessage(message)
            .setType(type)
            .build();
}
```

### `RaftNode.ask`

Không dừng giữa chừng được, kể cả khi người hỏi đã bỏ đi: thay đổi đã gửi thì phải biết kết cục của nó.

*Ai gọi: [`RaftNode.append`](#raftnodeappend), [`RaftNode.confirm`](#raftnodeconfirm).*

```java 215
private void ask(RaftClientRequest request) throws IOException {
    CompletableFuture<RaftClientReply> asked = server.submitClientRequestAsync(request);
    RaftClientReply reply;
    try {
        reply = asked.orTimeout(ANSWER_SECONDS, TimeUnit.SECONDS).join();
    } catch (CompletionException e) {
        if (e.getCause() instanceof IOException cause) {
            throw cause;
        }
        throw new IOException(e.getCause());
    }
    if (!reply.isSuccess()) {
        throw reply.getException() == null ? new IOException("Không rõ lý do") : reply.getException();
    }
}
```

- **Dòng 219.** `orTimeout(ANSWER_SECONDS, TimeUnit.SECONDS).join()`: `join` không bị ngắt giữa chừng, khác với `get`. Đó là chủ ý: đã gửi thì phải biết kết cục. `join` của `CompletableFuture`: chờ kết quả.
- **Dòng 221.** `if (e.getCause() instanceof IOException cause) {`: `join` bọc lỗi thật vào `CompletionException`. Bóc ra để bên ngoài phân biệt được loại lỗi. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `RaftNode.pause`

*Ai gọi: [`RaftNode.append`](#raftnodeappend), [`RaftNode.finishRequests`](#raftnodefinishrequests).*

```java 231
private static void pause() {
    try {
        Thread.sleep(5);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new NotLeadingException("Bị dừng khi đang chờ ghi", e);
    }
}
```

### `RaftNode.elected`

Được bầu, và đã làm theo xong mọi thay đổi của các máy chính trước.

*Ai gọi: [`Leadership.look`](#leadershiplook). Kiểm thử gọi thẳng: `RaftNodeTest`, `Trio`.*

```java 243
boolean elected() {
    return division().getInfo().isLeaderReady();
}
```

- **Dòng 244.** `isLeaderReady()`: Khác với "là máy chính": còn đòi đã làm theo xong mọi thay đổi cũ. Chưa xong mà trả lời thì người dùng thấy dữ liệu cũ.

### `RaftNode.stopped`

Máy đã bị bỏ khỏi cụm, hoặc Ratis đã dừng vì gặp lỗi, thì không bao giờ tự chạy lại.

*Ai gọi: [`ClusterHealth.health`](chuyen-tiep.md#clusterhealthhealth).*

```java 248
public boolean stopped() {
    return !division().getInfo().isAlive();
}
```

### `RaftNode.term`

*Ai gọi: [`Leadership.look`](#leadershiplook).*

```java 252
long term() {
    return division().getInfo().getCurrentTerm();
}
```

### `RaftNode.allowWrites`

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover), [`Leadership.stepDown`](#leadershipstepdown). Kiểm thử gọi thẳng: `Trio`.*

```java 256
void allowWrites(boolean allowed) {
    writable = allowed;
}
```

### `RaftNode.serve`

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover), [`Leadership.stepDown`](#leadershipstepdown). Kiểm thử gọi thẳng: `RaftNodeTest`, `Trio`.*

```java 260
void serve(boolean serving) {
    leading = serving;
}
```

### `RaftNode.leading`

*Ai gọi: [`LeaderOnlySchedules.Scheduler.onlyLeading`](#leaderonlyschedulesscheduleronlyleading), [`Leadership.look`](#leadershiplook), [`RaftCluster.leading`](#raftclusterleading), [`ForwardFilter.leading`](chuyen-tiep.md#forwardfilterleading). Kiểm thử gọi thẳng: `Trio`, `ForwardFilterTest`.*

```java 264
public boolean leading() {
    return leading && writable;
}
```

- **Dòng 265.** `return leading && writable;`: Cả hai cờ phải bật. [`StoreStateMachine.notifyNotLeader`](#storestatemachinenotifynotleader) tắt `writable` ngay khi Ratis báo mất vai.

### `RaftNode.enter`

- Trả về: false nếu máy này sắp nhường vai, yêu cầu này nên chờ rồi sang máy mới. True thì phải gọi `leave` khi làm xong.

*Ai gọi: [`ForwardFilter.answerHere`](chuyen-tiep.md#forwardfilteranswerhere). Kiểm thử gọi thẳng: `ForwardFilterTest`.*

```java 272
public boolean enter() {
    requests.incrementAndGet();
    if (!leaving) {
        return true;
    }
    requests.decrementAndGet();
    return false;
}
```

- **Dòng 273.** `requests.incrementAndGet();`: Đếm **trước** rồi mới nhìn cờ. Nhìn trước rồi đếm sau thì có khe hở: người kia thấy số 0, tưởng không còn ai, trong khi yêu cầu này đang bước vào. `incrementAndGet` của `AtomicInteger`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.

### `RaftNode.leave`

*Ai gọi: [`ForwardFilter.answerHere`](chuyen-tiep.md#forwardfilteranswerhere).*

```java 281
public void leave() {
    requests.decrementAndGet();
}
```

### `RaftNode.finishRequests`

Ngừng nhận yêu cầu mới và chờ những yêu cầu đang dở, nhưng chỉ chờ một lúc: một câu dài không được giữ cả hệ thống lại.

*Ai gọi: [`RaftCluster.handOverNow`](#raftclusterhandovernow).*

```java 289
void finishRequests() {
    leaving = true;
    long end = System.nanoTime() + LEAVE_WITHIN;
    while (requests.get() > 0 && System.nanoTime() < end) {
        pause();
    }
}
```

- **Dòng 291.** `System.nanoTime() + LEAVE_WITHIN`: Chờ tối đa 3 giây. Một câu truy vấn 30 giây không được bắt cả hệ thống đợi.

### `RaftNode.acceptRequests`

*Ai gọi: [`RaftCluster.handOverNow`](#raftclusterhandovernow).*

```java 297
void acceptRequests() {
    leaving = false;
}
```

### `RaftNode.latest`

Tính từ đồng hồ của các máy chính trước, để không bao giờ cấp lại một ID đã cấp.

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover).*

```java 302
long latest() {
    return machine.time();
}
```

### `RaftNode.announceStores`

Máy nào thiếu một trong các kho đang có ở đây thì sẽ tự biết mà chép lại.

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover). Kiểm thử gọi thẳng: `RaftNodeTest`, `Trio`.*

```java 307
void announceStores() {
    append(new Change.Check(replica.names()), null);
}
```

- **Dòng 308.** `new Change.Check(replica.names())`: Không đổi gì, chỉ là danh sách tên. Máy thiếu một kho trong đó sẽ gặp [`MissingStoreException`](../store/kho.md#missingstoreexceptionjava) và tự đi chép.

### `RaftNode.leaderAddress`

Địa chỉ API của máy chính, null nếu chưa bầu xong.

*Ai gọi: [`Leadership.look`](#leadershiplook), [`RaftNode.others`](#raftnodeothers), [`ClusterHealth.health`](chuyen-tiep.md#clusterhealthhealth), [`ForwardFilter.answer`](chuyen-tiep.md#forwardfilteranswer). Kiểm thử gọi thẳng: `RaftNodeTest`, `ForwardFilterTest`.*

```java 312
public String leaderAddress() {
    RaftPeerId leader = division().getInfo().getLeaderId();
    RaftPeer peer = leader == null ? null : division().getRaftConf().getPeer(leader);
    return peer == null ? null : peer.getAdminAddress();
}
```

- **Dòng 314.** `getRaftConf().getPeer(leader)`: Từ tên máy tra ra địa chỉ.

### `RaftNode.ownAddress`

*Ai gọi: [`ForwardFilter.answer`](chuyen-tiep.md#forwardfilteranswer). Kiểm thử gọi thẳng: `ForwardFilterTest`.*

```java 318
public String ownAddress() {
    return settings.self().httpAddress();
}
```

### `RaftNode.others`

*Ai gọi: [`RaftNode`](#raftnode-tạo).*

```java 322
private List<String> others() {
    String leader = leaderAddress();
    return division().getRaftConf().getAllPeers().stream()
            .filter(peer -> !peer.getId().equals(self))
            .map(RaftPeer::getAdminAddress)
            .sorted(Comparator.comparing(address -> !address.equals(leader)))
            .toList();
}
```

- **Dòng 323.** [`RaftNode.leaderAddress`](#raftnodeleaderaddress): Địa chỉ API của máy chính, null nếu chưa bầu xong.
- **Dòng 327.** `false` xếp trước `true`, nên máy chính đứng đầu: dữ liệu ở đó mới nhất.

### `RaftNode.unsynced`

*Ai gọi: [`Leadership.syncSometimes`](#leadershipsyncsometimes).*

```java 333
long unsynced() {
    return machine.unsynced();
}
```

- **Dòng 334.** [`StoreStateMachine.unsynced`](#storestatemachineunsynced): Số byte đã làm theo từ lần đẩy xuống ổ đĩa gần nhất.

### `RaftNode.sync`

*Ai gọi: [`Leadership.syncSometimes`](#leadershipsyncsometimes). Kiểm thử gọi thẳng: `RaftNodeTest`.*

```java 337
void sync() {
    try {
        server.snapshotManagement(SnapshotManagementRequest.newCreate(
                client, self, GROUP, calls.incrementAndGet(), TimeUnit.MINUTES.toMillis(5)));
    } catch (IOException e) {
        throw new UncheckedIOException("Chưa đẩy được dữ liệu xuống ổ đĩa", e);
    }
}
```

- **Dòng 339.** `SnapshotManagementRequest.newCreate(`: Bảo Ratis "chụp lại". Ratis gọi ngược về [`StoreStateMachine.takeSnapshot`](#storestatemachinetakesnapshot), rồi cắt bỏ phần nhật ký cũ.

### `RaftNode.complete`

Có đủ dữ liệu cho máy khác tới chép không.

*Ai gọi: [`ForwardFilter.sendCopy`](chuyen-tiep.md#forwardfiltersendcopy). Kiểm thử gọi thẳng: `Trio`, `ForwardFilterTest`.*

```java 347
public boolean complete() {
    return machine.complete();
}
```

- **Dòng 348.** [`StoreStateMachine.complete`](#storestatemachinecomplete): Máy này có đủ dữ liệu để máy khác chép không.

### `RaftNode.send`

*Ai gọi: [`ForwardFilter.sendCopy`](chuyen-tiep.md#forwardfiltersendcopy). Kiểm thử gọi thẳng: `Trio`, `ForwardFilterTest`.*

```java 351
public void send(OutputStream out) throws IOException {
    machine.send(stores.temporary(), out);
}
```

- **Dòng 352.** `machine.send(stores.temporary(), out);`: Đưa một thư mục tạm để chụp vào đó.

### `RaftNode.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`. Kiểm thử gọi thẳng: `Trio`.*

```java 355
@Override
public void close() throws IOException {
    writable = false;
    leading = false;
    server.close();
}
```

## `RaftOptions.java`

*Lớp, 80 dòng, `cluster/raft/RaftOptions.java`.*

Cấu hình của Ratis. Các con số chọn theo lần đo ghi ở THIET-KE.md.

Ratis có hàng trăm cấu hình. Lớp này gom những cái đã đổi so với mặc định vào một chỗ, mỗi cái kèm lý do. Muốn đổi thì đo lại, đừng đoán.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).
- Đồng thuận Raft (Ratis): `RaftProperties` (bộ cài đặt của Ratis), `GrpcConfigKeys` (cài đặt phần mạng), `RaftServerConfigKeys` (cài đặt của phần đó), `Log` (cài đặt sổ chung), `Read` (cài đặt việc đọc), `Rpc` (cài đặt liên lạc và thời gian chờ), `Snapshot` (cài đặt việc chụp trạng thái), `SizeInBytes` (một dung lượng), `TimeDuration` (một khoảng thời gian).

**Dùng của dự án:** [`ClusterSettings`](mot-may.md#clustersettingsjava).

### Khai báo

```java 17
final class RaftOptions {
    /** Phần bọc quanh một thay đổi khi nằm trong nhật ký và khi đi trên mạng. */
    private static final long WRAPPING = 1 << 20;

    private static final long SEGMENT = 32 << 20;

    private RaftOptions() {}
```

- **Dòng 21.** `private static final long SEGMENT = 32 << 20;`: Nhật ký được cắt thành từng file 32 MB. Bỏ phần cũ là xóa cả file.

### `RaftOptions.of`

*Ai gọi: [`RaftNode`](#raftnode-tạo).*

```java 25
static RaftProperties of(ClusterSettings settings) {
    RaftProperties to = new RaftProperties();
    RaftServerConfigKeys.setStorageDir(
            to, List.of(settings.directory().resolve("log").toFile()));
    GrpcConfigKeys.Server.setPort(to, settings.self().raftPort());
    elections(to, settings.electionTimeout().toMillis());
    sizes(to, settings.largestWrite().toBytes() + WRAPPING);

    // Máy vừa thêm vào có thể đang ở nhịp chờ nối lại của lần thêm hụt trước.
    RaftServerConfigKeys.setStagingTimeout(to, TimeDuration.valueOf(30, TimeUnit.SECONDS));

    // Trả lời đọc được ngay khi đa số máy vừa xác nhận máy chính, không phải hỏi lại từng lần.
    Read.setOption(to, Read.Option.LINEARIZABLE);
    Read.setLeaderLeaseEnabled(to, true);

    // Ổ đĩa là chỗ chậm nhất. Hai dòng này gom nhiều thay đổi vào một lần chờ ổ đĩa, nhanh gấp gần năm lần khi có
    // nhiều người cùng ghi.
    Log.setLogMetadataEnabled(to, false);
    GrpcConfigKeys.Server.setLeaderOutstandingAppendsMax(to, 1);

    // Chép trọn bộ kho thì tự làm qua HTTP; Ratis chỉ báo là cần. Lúc nào đẩy xuống ổ đĩa cũng tự quyết.
    Log.Appender.setInstallSnapshotEnabled(to, false);
    Snapshot.setAutoTriggerEnabled(to, false);
    // Nếu không thì Ratis lặng lẽ bỏ qua khi mới có chưa tới 1024 thay đổi, dù chúng rất lớn.
    Snapshot.setCreationGap(to, 1);
    Snapshot.setTriggerWhenStopEnabled(to, false);
    Snapshot.setTriggerWhenRemoveEnabled(to, false);
    Log.setPurgeUptoSnapshotIndex(to, true);
    Log.setPurgeGap(to, 1);
    return to;
}
```

- **Dòng 30.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.
- **Dòng 31.** [`RaftOptions.sizes`](#raftoptionssizes): Thay đổi lớn nhất phải lọt qua mọi vùng đệm trên đường đi của nó.
- **Dòng 37.** `Read.Option.LINEARIZABLE`: Đọc xong chắc chắn thấy mọi thứ đã ghi trước đó, kể cả khi máy chính vừa đổi.
- **Dòng 38.** `Read.setLeaderLeaseEnabled(to, true);`: *Lease* là "giấy phép có hạn": đa số máy vừa xác nhận thì trong một khoảng ngắn không cần hỏi lại.
- **Dòng 43.** `GrpcConfigKeys.Server.setLeaderOutstandingAppendsMax(to, 1);`: Mỗi lúc chỉ một gói trên đường tới mỗi máy phụ. Trong lúc chờ, các thay đổi mới tự gom thành gói lớn hơn, và máy phụ chỉ ép đĩa một lần cho cả gói.
- **Dòng 46.** `Log.Appender.setInstallSnapshotEnabled(to, false);`: Không dùng cách chép trọn bộ của Ratis, xem [`StoreStateMachine.notifyInstallSnapshotFromLeader`](#storestatemachinenotifyinstallsnapshotfromleader).
- **Dòng 52.** `Log.setPurgeUptoSnapshotIndex(to, true);`: Cho phép cắt nhật ký tới đúng chỗ đã chụp.

### `RaftOptions.elections`

*Ai gọi: [`RaftOptions.of`](#raftoptionsof).*

```java 57
private static void elections(RaftProperties to, long timeout) {
    Rpc.setTimeoutMin(to, ms(timeout));
    Rpc.setTimeoutMax(to, ms(timeout * 2));
    Rpc.setFirstElectionTimeoutMin(to, ms(timeout / 2));
    Rpc.setFirstElectionTimeoutMax(to, ms(timeout));
}
```

- **Dòng 59.** `Rpc.setTimeoutMax(to, ms(timeout * 2));`: Mỗi máy chờ một thời gian **ngẫu nhiên** trong khoảng từ 1 tới 2 lần. Chờ bằng nhau thì mọi máy cùng ứng cử một lúc và không ai đủ phiếu.

### `RaftOptions.sizes`

Thay đổi lớn nhất phải lọt qua mọi vùng đệm trên đường đi của nó.

*Ai gọi: [`RaftOptions.of`](#raftoptionsof).*

```java 65
private static void sizes(RaftProperties to, long largest) {
    Log.setSegmentSizeMax(to, SizeInBytes.valueOf(SEGMENT));
    Log.setPreallocatedSize(to, SizeInBytes.valueOf(1 << 20));
    Log.setSegmentCacheSizeMax(to, SizeInBytes.valueOf(2 * largest));
    Log.Appender.setBufferByteLimit(to, SizeInBytes.valueOf(largest));
    Log.setWriteBufferSize(to, SizeInBytes.valueOf(largest + WRAPPING));
    Log.setQueueByteLimit(to, SizeInBytes.valueOf(3 * largest));
    RaftServerConfigKeys.Write.setByteLimit(to, SizeInBytes.valueOf(3 * largest));
    GrpcConfigKeys.setMessageSizeMax(to, SizeInBytes.valueOf(largest + 2 * WRAPPING));
    GrpcConfigKeys.setFlowControlWindow(to, SizeInBytes.valueOf(4 << 20));
}
```

- **Dòng 71.** `3 * largest`: Chứa được vài thay đổi lớn nhất cùng lúc.
- **Dòng 74.** `setFlowControlWindow(to, SizeInBytes.valueOf(4 << 20))`: Được gửi 4 MB trước khi phải chờ bên kia nói "nhận rồi".

### `RaftOptions.ms`

*Ai gọi: [`RaftOptions.elections`](#raftoptionselections).*

```java 77
private static TimeDuration ms(long value) {
    return TimeDuration.valueOf(value, TimeUnit.MILLISECONDS);
}
```

## `SqlFence.java`

*Bean, 141 dòng, `cluster/raft/SqlFence.java`.*

Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi, kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay. Bảng `cluster_leader` cho biết tới lượt ai (*Fencing Token*). Kết nối nào mở ra cũng xem bảng này trước, không phải lượt mình thì chỉ được đọc; câu lệnh đó nằm trong `application-cluster.properties`. Kết nối đã mở từ trước thì bị cắt.

Bài toán: máy A là máy chính, bị treo 10 giây. Cụm bầu máy B. A tỉnh dậy, **chưa biết** mình bị thay, và ghi tiếp vào PostgreSQL. Hai máy cùng ghi là hỏng.

Phần đồ thị không lo, vì ghi phải qua nhật ký Raft và A không gửi được nữa. Phần SQL thì cần hàng rào riêng.

```text
B được bầu ─► tăng số lượt trong bảng cluster_leader và ghi tên B
          ─► cắt mọi kết nối PostgreSQL mở trước lúc đó
          ─► A mở kết nối mới: câu lệnh đầu tiên thấy tên B, tự chuyển sang chỉ đọc
```

Câu lệnh đầu tiên đó là dòng `connection-init-sql` trong `application-cluster.properties`.

**Mượn từ thư viện**

- Bể kết nối SQL: `HikariDataSource` (giữ sẵn một số kết nối SQL để dùng chung), `HikariPoolMXBean` (xem bể đang có bao nhiêu kết nối bận, rảnh).
- Nói chuyện với SQL (JDBC): `Connection` (một kết nối tới SQL), `DriverManager` (danh sách các driver đang có), `PreparedStatement` (câu SQL có chỗ trống điền tham số, không bị chèn mã), `ResultSet` (các dòng SQL trả về), `SQLException` (lỗi từ SQL), `Statement` (câu SQL không có tham số), `DataSource` (nơi xin kết nối SQL).
- Ngày giờ: `OffsetDateTime` (ngày giờ kèm độ lệch múi giờ).
- Danh sách, bảng tra và tiện ích: `Objects` (so sánh, kiểm null an toàn), `Properties` (các cặp tên và giá trị dạng chữ).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian), `LockSupport` (cho luồng ngủ và đánh thức nó).
- Spring Boot: `DataSourceProperties` (cài đặt kết nối SQL).

**Dùng của dự án:** [`ClusterSettings`](mot-may.md#clustersettingsjava).

### Khai báo

```java 28
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class SqlFence {
    /** Tên mà mọi kết nối của ứng dụng này mang, đặt trong {@code application-cluster.properties}. */
    private static final String APPLICATION = "graph-platform";
    /** Kết nối mở sau khi đã giành lượt thì tự biết là không được ghi, nên chỉ cần cắt những cái mở từ trước. */
    private static final String OLDER = """
            from pg_stat_activity
            where application_name = ?
              and datname = current_database()
              and usename = current_user
              and backend_start < ?""";

    private static final long CUT_WITHIN = TimeUnit.SECONDS.toNanos(5);
    private static final long LOOK_MS = 10;

    private final String id;
    private final String url;
    private final Properties login = new Properties();
    private final DataSource pool;
```

- **Dòng 28.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 29.** [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled=true`.
- **Dòng 34.** `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 35.** `from pg_stat_activity`: Bảng hệ thống của PostgreSQL, mỗi dòng là một kết nối đang mở.
- **Dòng 39.** `backend_start < ?`: Chỉ những kết nối mở **trước** lúc giành lượt.
- **Dòng 46.** `login`: các cặp tên và giá trị dạng chữ.
- **Dòng 47.** `pool`: nơi xin kết nối SQL.

### `SqlFence (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 49
SqlFence(ClusterSettings settings, DataSourceProperties sql, DataSource pool) {
    this.id = settings.id();
    this.pool = pool;
    this.url = sql.determineUrl();
    if (url == null || !url.startsWith("jdbc:postgresql:")) {
        throw new IllegalStateException(
                "Chạy nhiều máy chủ thì phải dùng PostgreSQL chung cho cả cụm, hiện đang là " + url);
    }
    login.setProperty("user", Objects.requireNonNull(sql.determineUsername(), "Chưa có tên đăng nhập PostgreSQL"));
    String password = sql.determinePassword();
    if (password != null) {
        login.setProperty("password", password);
    }
    login.setProperty("ApplicationName", APPLICATION + "-fence");
}
```

- **Dòng 53.** `!url.startsWith("jdbc:postgresql:")`: H2 là file trên một máy, các máy khác không vào được. Báo ngay lúc khởi động.
- **Dòng 62.** Kết nối của chính hàng rào mang tên khác, để không tự cắt mình.

### `SqlFence.takeOver`

- `confirm`: báo lỗi nếu máy này không còn là máy chính

*Ai gọi: [`Leadership.takeOver`](#leadershiptakeover).*

```java 66
void takeOver(Runnable confirm) {
    try (Connection sql = DriverManager.getConnection(url, login)) {
        long turn;
        do {
            turn = turn(sql);
            // Hỏi sau khi đọc lượt: máy chính mới hơn mà đã giành lượt thì lượt đã tăng, và câu lệnh bên dưới không
            // sửa được dòng nào.
            confirm.run();
        } while (!claim(sql, turn));
        cutOthers(sql);
    } catch (SQLException e) {
        throw new IllegalStateException("Chưa giành được quyền ghi vào cơ sở dữ liệu SQL", e);
    }
    dropOwnConnections();
}
```

- **Dòng 67.** `DriverManager.getConnection(url, login)`: Mở thẳng, không mượn từ bể kết nối. Kết nối trong bể lúc này chỉ được đọc.
- **Dòng 74.** `} while (!claim(sql, turn));`: Có máy khác vừa giành trước một bước thì đọc lại lượt mới và thử lại. Nhưng nếu máy đó mới là máy chính thật thì `confirm` ở vòng sau sẽ báo lỗi và dừng.
- **Dòng 75.** [`SqlFence.cutOthers`](#sqlfencecutothers): Cắt tất cả rồi mới chờ.
- **Dòng 79.** `dropOwnConnections();`: Kết nối của mình mở từ trước cũng đang chỉ đọc, bỏ đi mở lại.

### `SqlFence.turn`

*Ai gọi: [`SqlFence.takeOver`](#sqlfencetakeover).*

```java 82
private static long turn(Connection sql) throws SQLException {
    try (Statement ask = sql.createStatement();
            ResultSet row = ask.executeQuery("select turn from cluster_leader")) {
        if (!row.next()) {
            throw new SQLException("Bảng cluster_leader phải có đúng một dòng");
        }
        return row.getLong(1);
    }
}
```

- **Dòng 85.** `next` của `ResultSet`: sang dòng kế, hết thì trả về `false`.

### `SqlFence.claim`

*Ai gọi: [`SqlFence.takeOver`](#sqlfencetakeover).*

```java 92
private boolean claim(Connection sql, long turn) throws SQLException {
    try (PreparedStatement claim =
            sql.prepareStatement("update cluster_leader set server = ?, turn = turn + 1 where turn = ?")) {
        claim.setString(1, id);
        claim.setLong(2, turn);
        return claim.executeUpdate() == 1;
    }
}
```

- **Dòng 94.** `set server = ?, turn = turn + 1 where turn = ?`: So và đổi trong một câu. Số lượt đã khác thì sửa 0 dòng. Đây là *khóa lạc quan* viết tay. `prepareStatement` của `Connection`: chuẩn bị câu SQL có chỗ trống.

### `SqlFence.cutOthers`

Cắt tất cả rồi mới chờ. Chờ từng cái một thì PostgreSQL mất ít nhất 0,1 giây cho mỗi kết nối.

*Ai gọi: [`SqlFence.takeOver`](#sqlfencetakeover).*

```java 102
private static void cutOthers(Connection sql) throws SQLException {
    OffsetDateTime now;
    try (Statement ask = sql.createStatement();
            ResultSet row = ask.executeQuery("select clock_timestamp()")) {
        row.next();
        now = row.getObject(1, OffsetDateTime.class);
    }
    count(sql, "select count(pg_terminate_backend(pid)) " + OLDER, now);
    long end = System.nanoTime() + CUT_WITHIN;
    while (count(sql, "select count(*) " + OLDER, now) > 0) {
        if (System.nanoTime() > end) {
            throw new SQLException("Còn kết nối của máy chính cũ chưa cắt được");
        }
        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(LOOK_MS));
    }
}
```

- **Dòng 105.** `select clock_timestamp()`: Lấy giờ của **PostgreSQL**, không lấy giờ máy này: đồng hồ hai máy có thể lệch nhau.
- **Dòng 109.** `pg_terminate_backend(pid)`: Hàm của PostgreSQL để đóng một kết nối. Giao dịch dở trên đó bị hủy.
- **Dòng 111.** `while (count(sql, "select count(*) " + OLDER, now) > 0)`: Lệnh cắt chỉ là lời yêu cầu. Phải chờ tới khi không còn cái nào.

### `SqlFence.count`

*Ai gọi: [`SqlFence.cutOthers`](#sqlfencecutothers).*

```java 119
private static long count(Connection sql, String query, OffsetDateTime before) throws SQLException {
    try (PreparedStatement count = sql.prepareStatement(query)) {
        count.setString(1, APPLICATION);
        count.setObject(2, before);
        try (ResultSet row = count.executeQuery()) {
            row.next();
            return row.getLong(1);
        }
    }
}
```

- **Dòng 123.** `executeQuery` của `PreparedStatement`: chạy câu đọc.

### `SqlFence.dropOwnConnections`

Kết nối của chính máy này mở lúc chưa tới lượt nên chỉ đọc được, phải mở lại.

*Ai gọi: [`SqlFence.takeOver`](#sqlfencetakeover).*

```java 131
private void dropOwnConnections() {
    try {
        HikariPoolMXBean connections = pool.unwrap(HikariDataSource.class).getHikariPoolMXBean();
        if (connections != null) {
            connections.softEvictConnections();
        }
    } catch (SQLException e) {
        throw new IllegalStateException(e);
    }
}
```

- **Dòng 135.** `connections.softEvictConnections();`: Cái đang rảnh thì đóng ngay, cái đang dùng thì đóng lúc trả về bể.

## `StoreStateMachine.java`

*Lớp, 324 dòng, `cluster/raft/StoreStateMachine.java`.*

Nối Raft với các kho: Raft quyết định thứ tự các thay đổi, lớp này làm theo từng cái một. Chỉ cần chờ ổ đĩa ở phía nhật ký; các kho thì lâu lâu mới đẩy xuống đĩa một lần, vì phần chưa kịp xuống luôn làm lại được từ nhật ký.

*Máy trạng thái* (*State Machine*) là nửa kia của Raft. Raft lo "mọi máy có cùng danh sách việc, cùng thứ tự". Máy trạng thái lo "làm từng việc". Cùng bắt đầu, cùng danh sách, cùng thứ tự thì cùng kết quả.

Lớp cha `BaseStateMachine` của Ratis gọi vào các hàm ở đây. Ta không gọi chúng.

Hai vị trí phải nhớ:

| Tên | Nghĩa |
|---|---|
| `synced` | Tới đây chắc chắn đã trên ổ đĩa |
| `from` | Khởi động lại thì đọc nhật ký từ đây. Bằng `synced` của lần **trước** |

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `OutputStream` (dòng byte để ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `CompletableFuture` (kết quả sẽ có sau, gắn thêm được việc làm tiếp).
- Hàm truyền như giá trị: `LongPredicate` (số nguyên lớn vào, đúng/sai ra).
- Đồng thuận Raft (Ratis): `LogEntryProto` (một dòng trong sổ chung), `RoleInfoProto` (máy này đang giữ vai gì), `Message` (nội dung gửi đi), `RaftClientRequest` (yêu cầu gửi vào cụm), `RaftGroupId` (mã của nhóm), `RaftServer` (phần chạy Raft trên máy này), `TermIndex` (nhiệm kỳ và số thứ tự của một dòng), `RaftLog` (sổ chung trên máy này), `RaftStorage` (thư mục chứa sổ), `SnapshotInfo` (thông tin một bản chụp), `TransactionContext` (một thay đổi đang đi qua cụm), `BaseStateMachine` (khung để tự viết phần áp dụng thay đổi), `FileListSnapshotInfo` (bản chụp gồm nhiều file), `ByteString` (dãy byte không sửa được), `UnsafeByteOperations` (bọc mảng byte mà không chép lại), `State` (đang mở, đang chạy hay đã đóng).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `FileSystemUtils` (chép, xóa cả thư mục).

**Dùng của dự án:** [`Replica`](../store/kho.md#replicajava), [`MissingStoreException`](../store/kho.md#missingstoreexceptionjava), [`Change`](../store/byte-va-nhat-ky.md#changejava).

### Khai báo

```java 40
final class StoreStateMachine extends BaseStateMachine {
    private static final Logger LOG = LoggerFactory.getLogger(StoreStateMachine.class);
    private static final long RETRY_MS = 3_000;
    /** Trong file ghi vị trí: chưa có chỗ nào để đọc lại, phải đọc từ đầu nhật ký. */
    private static final String NOWHERE = "-";
```

- **Dòng 40.** `extends BaseStateMachine`: thừa hưởng từ thư viện: khung để tự viết phần áp dụng thay đổi.
- **Dòng 41.** `LOG`: nơi ghi các dòng nhật ký.
- **Dòng 42.** `private static final long RETRY_MS = 3_000;`: Chép không được thì 3 giây sau thử lại.
- **Dòng 68.** `replica`: [`Replica`](../store/kho.md#replicajava). Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung.
- **Dòng 69.** `positions`: đường dẫn tới một file.

### `StoreStateMachine.Local`

Thay đổi do chính máy này gửi, mang theo luôn cách làm nhanh. Những thứ này không đi sang máy khác.

Hai thứ đi cùng nhau: byte để gửi cho máy khác, và đối tượng gốc để máy này khỏi phải đọc ngược byte.

```java 47
record Local(ByteString content, Change change, LongPredicate shortcut) implements Message {
```

- **Dòng 47.** `implements`: `Message` (nội dung gửi đi).

### `StoreStateMachine.Local.getContent`

*Ai gọi: thư viện, qua `Message.getContent`.*

```java 48
@Override
public ByteString getContent() {
    return content;
}
```

- **Dòng 48.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `StoreStateMachine.Local.of`

*Ai gọi: [`RaftNode.append`](#raftnodeappend).*

```java 53
static Local of(Change change, LongPredicate shortcut) {
    byte[] bytes = change.toBytes();
    byte[] all = ByteBuffer.allocate(Long.BYTES + bytes.length)
            .putLong(System.currentTimeMillis())
            .put(bytes)
            .array();
    return new Local(UnsafeByteOperations.unsafeWrap(all), change, shortcut);
}
```

- **Dòng 54.** [`Change.toBytes`](../store/byte-va-nhat-ky.md#changetobytes): Ghi thành byte: một số cho biết loại, rồi tới từng phần, phần nào cũng có độ dài đứng trước.
- **Dòng 55.** `ByteBuffer.allocate(Long.BYTES + bytes.length)`: 8 byte đầu là đồng hồ của máy chính, phần sau là thay đổi. `allocate` của `ByteBuffer`: tạo vùng byte mới.
- **Dòng 56.** `putLong` của `ByteBuffer`: ghi một số 8 byte. `currentTimeMillis` của `System`: giờ hiện tại, tính bằng phần nghìn giây.
- **Dòng 59.** `UnsafeByteOperations.unsafeWrap(all)`: Bọc mảng mà không chép. "Unsafe" vì phải hứa không sửa mảng sau đó, và ở đây không ai giữ nó.

### `StoreStateMachine.Sources`

Những máy có thể chép dữ liệu từ đó, máy nên thử trước đứng trước.

Hàm trả về danh sách địa chỉ. [`RaftNode.others`](#raftnodeothers) được đưa vào đây, để lớp này không phải biết `RaftNode`.

```java 64
interface Sources {
    List<String> addresses();
}
```

- **Dòng 65.** `addresses`. Ai gọi: [`StoreStateMachine.tryOthers`](#storestatemachinetryothers).

### `StoreStateMachine (tạo)`

*Ai gọi: [`RaftNode`](#raftnode-tạo).*

```java 88
StoreStateMachine(
        Replica replica, Path stores, Path directory, String secret, Sources sources, Runnable lostLeadership) {
    this.replica = replica;
    this.positions = directory.resolve("position");
    this.incoming = stores.resolve(".incoming");
    this.ready = stores.resolve(".ready");
    this.secret = secret;
    this.sources = sources;
    this.lostLeadership = lostLeadership;
    try {
        if (Files.exists(positions)) {
            List<String> lines = Files.readAllLines(positions);
            from = lines.getFirst().equals(NOWHERE) ? null : LogPosition.parse(lines.getFirst());
            synced = LogPosition.parse(lines.getLast());
            time = synced.time();
        }
        if (Files.exists(ready)) {
            useCopy();
        }
    } catch (IOException e) {
        throw new UncheckedIOException("Không đọc được " + directory, e);
    }
}
```

- **Dòng 92.** `this.incoming = stores.resolve(".incoming");`: Đang chép dở thì nằm ở `.incoming`. Chép đủ thì đổi tên thành `.ready`.
- **Dòng 98.** `exists` của `Files`: có file này không.
- **Dòng 101.** `getLast` của `List`: phần tử cuối.
- **Dòng 104.** `if (Files.exists(ready)) {`: Lần trước đã chép đủ nhưng tắt máy lúc đang thay. Làm nốt.
- **Dòng 105.** [`StoreStateMachine.useCopy`](#storestatemachineusecopy): Đưa bộ kho vừa chép vào dùng.

### `StoreStateMachine.initialize`

*Ai gọi: thư viện, qua `BaseStateMachine.initialize`.*

```java 112
@Override
public void initialize(RaftServer server, RaftGroupId group, RaftStorage storage) throws IOException {
    super.initialize(server, group, storage);
    getLifeCycle().startAndTransition(() -> {});
    if (from != null) {
        setLastAppliedTermIndex(from.toTermIndex());
    }
}
```

- **Dòng 117.** `setLastAppliedTermIndex(from.toTermIndex())`: Nói với Ratis "tôi đã làm tới đây", nó sẽ gửi tiếp từ đó.

### `StoreStateMachine.startTransaction`

*Ai gọi: thư viện, qua `BaseStateMachine.startTransaction`.*

```java 121
@Override
public TransactionContext startTransaction(RaftClientRequest request) {
    return TransactionContext.newBuilder()
            .setStateMachine(this)
            .setClientRequest(request)
            .setStateMachineContext(request.getMessage() instanceof Local local ? local : null)
            .build();
}
```

- **Dòng 126.** `request.getMessage() instanceof Local local ? local : null`: Giữ lại đối tượng gốc cho lúc [`StoreStateMachine.applyTransaction`](#storestatemachineapplytransaction) ở chính máy này. Máy khác chỉ nhận byte.

### `StoreStateMachine.applyTransaction`

Trái tim của việc nhân bản. Chạy trên **mọi** máy, cho **mọi** thay đổi, đúng thứ tự.

*Ai gọi: thư viện, qua `BaseStateMachine.applyTransaction`.*

```java 130
@Override
public synchronized CompletableFuture<Message> applyTransaction(TransactionContext transaction) {
    LogEntryProto entry = transaction.getLogEntry();
    long index = entry.getIndex();
    // Vừa chép trọn bộ từ máy khác thì các kho đã đi trước nhật ký một đoạn.
    if (from == null || index > from.index()) {
        ByteBuffer content = entry.getStateMachineLogEntry().getLogData().asReadOnlyByteBuffer();
        time = Math.max(time, content.getLong());
        unsynced += content.remaining();
        Local local = (Local) transaction.getStateMachineContext();
        try {
            if (local != null) {
                replica.apply(local.change(), index, local.shortcut());
            } else {
                replica.apply(Change.of(content), index, null);
            }
        } catch (MissingStoreException e) {
            LOG.warn("{}. Chép lại toàn bộ từ máy khác", e.getMessage());
            copyFromOthers(index);
        }
    }
    // Lỗi khác thì cứ để bay ra: Ratis dừng hẳn máy này. Bỏ qua một thay đổi rồi đi tiếp thì dữ liệu sai mà không
    // ai biết.
    updateLastAppliedTermIndex(entry.getTerm(), index);
    return CompletableFuture.completedFuture(Message.EMPTY);
}
```

- **Dòng 131.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 135.** `if (from == null || index > from.index())`: Thay đổi đã nằm sẵn trong kho thì bỏ qua.
- **Dòng 137.** `time = Math.max(time, content.getLong());`: Đọc 8 byte đồng hồ. Giữ số lớn nhất để máy chính sau không cấp lại ID đã cấp. `getLong` của `ByteBuffer`: đọc một số 8 byte.
- **Dòng 141.** `if (local != null) {`: Máy chính đã có sẵn lô ghi, dùng luôn cho nhanh.
- **Dòng 143.** `} else {`: Máy phụ đọc byte ra rồi làm lại.
- **Dòng 146.** `} catch (MissingStoreException e) {`: Thiếu hẳn một kho thì không làm theo được nữa, phải chép trọn bộ.
- **Dòng 148.** [`StoreStateMachine.copyFromOthers`](#storestatemachinecopyfromothers): Thử lần lượt từng máy tới khi được.
- **Dòng 153.** `updateLastAppliedTermIndex(entry.getTerm(), index);`: Ghi nhận đã xong thay đổi này.

### `StoreStateMachine.query`

Không đọc gì ở đây. Câu hỏi được trả lời nghĩa là đa số máy chủ vẫn coi máy này là máy chính.

*Ai gọi: thư viện, qua `BaseStateMachine.query`.*

```java 158
@Override
public CompletableFuture<Message> query(Message request) {
    return CompletableFuture.completedFuture(Message.EMPTY);
}
```

### `StoreStateMachine.getLatestSnapshot`

*Ai gọi: thư viện, qua `BaseStateMachine.getLatestSnapshot`.*

```java 163
@Override
public SnapshotInfo getLatestSnapshot() {
    return from == null ? null : new FileListSnapshotInfo(List.of(), from.toTermIndex());
}
```

- **Dòng 165.** `new FileListSnapshotInfo(List.of(), from.toTermIndex())`: Danh sách file trống: "có bản chụp ở vị trí này, nhưng đừng tự gửi file".

### `StoreStateMachine.takeSnapshot`

Đẩy các kho xuống ổ đĩa, để bỏ được phần nhật ký cũ.

*Ai gọi: thư viện, qua `BaseStateMachine.takeSnapshot`.*

```java 169
@Override
public synchronized long takeSnapshot() throws IOException {
    TermIndex applied = getLastAppliedTermIndex();
    // Các kho vừa được chép về, còn đi trước nhật ký.
    if (applied == null || from != null && applied.getIndex() <= from.index()) {
        return from == null ? RaftLog.INVALID_LOG_INDEX : from.index();
    }
    replica.sync();
    save(synced, new LogPosition(applied.getTerm(), applied.getIndex(), time));
    unsynced = 0;
    replica.clean(synced.index(), from == null ? 0 : from.index());
    return from == null ? RaftLog.INVALID_LOG_INDEX : from.index();
}
```

- **Dòng 176.** `replica.sync();`: Ép mọi kho xuống đĩa. Chưa xong dòng này thì chưa được nói là đã chắc.
- **Dòng 177.** `synced` cũ trở thành `from`, vị trí hiện tại trở thành `synced`. Vì vậy nhật ký luôn còn dư một đoạn cho máy tụt lại.
- **Dòng 179.** `replica.clean(`: Giờ mới xóa hẳn thư mục của những kho đã bỏ.
- **Dòng 180.** Nói với Ratis cắt nhật ký tới `from`, không phải tới `synced`.

### `StoreStateMachine.save`

*Ai gọi: [`StoreStateMachine.takeSnapshot`](#storestatemachinetakesnapshot), [`StoreStateMachine.useCopy`](#storestatemachineusecopy).*

```java 183
private void save(LogPosition from, LogPosition synced) throws IOException {
    LogPosition.write(positions, List.of(from == null ? NOWHERE : from.toString(), synced.toString()));
    this.from = from;
    this.synced = synced;
}
```

- **Dòng 184.** [`LogPosition.write`](#logpositionwrite): Ghi ra file khác rồi mới đổi chỗ, để không bao giờ có một file dở dang mang tên này.

### `StoreStateMachine.unsynced`

Số byte đã làm theo từ lần đẩy xuống ổ đĩa gần nhất.

*Ai gọi: [`RaftNode.unsynced`](#raftnodeunsynced).*

```java 190
long unsynced() {
    return unsynced;
}
```

### `StoreStateMachine.time`

*Ai gọi: [`RaftNode.latest`](#raftnodelatest).*

```java 194
long time() {
    return time;
}
```

### `StoreStateMachine.complete`

Máy này có đủ dữ liệu để máy khác chép không. Đang chép dở từ máy khác thì không; hai máy mà chờ nhau thì chờ mãi.

*Ai gọi: [`RaftNode.complete`](#raftnodecomplete).*

```java 202
boolean complete() {
    return !copying && getLastAppliedTermIndex() != null && getLifeCycleState() == State.RUNNING;
}
```

- **Dòng 203.** `!copying`: Máy A đang chép từ B thì B không được chép từ A.

### `StoreStateMachine.send`

Gửi trọn bộ kho ở đây cho một máy khác.

*Ai gọi: [`RaftNode.send`](#raftnodesend).*

```java 207
void send(Path folder, OutputStream out) throws IOException {
    replica.flush();
    FullCopy.Contents contents;
    try {
        synchronized (this) {
            TermIndex applied = getLastAppliedTermIndex();
            // Vừa chép về từ máy khác thì các kho đi trước nhật ký.
            LogPosition now = from != null && applied.getIndex() < from.index()
                    ? from
                    : new LogPosition(applied.getTerm(), applied.getIndex(), time);
            contents = new FullCopy.Contents(now, replica.names());
            Files.createDirectories(folder);
            replica.copyTo(folder);
        }
        FullCopy.write(contents, folder, out);
    } finally {
        FileSystemUtils.deleteRecursively(folder);
    }
}
```

- **Dòng 208.** `replica.flush();`: Làm phần nặng **trước** khi khóa, để lúc khóa chỉ còn rất ít việc.
- **Dòng 211.** `synchronized (this) {`: Khi giữ khóa này thì [`StoreStateMachine.applyTransaction`](#storestatemachineapplytransaction) phải đợi, nên mọi kho được chụp ở cùng một thời điểm.
- **Dòng 217.** [`Replica.names`](../store/kho.md#replicanames): Tên mọi kho đang có.
- **Dòng 219.** `replica.copyTo(folder);`: Chụp bằng liên kết cứng nên rất nhanh.
- **Dòng 221.** `FullCopy.write(contents, folder, out);`: Gửi qua mạng thì lâu, nên làm sau khi đã thả khóa.
- **Dòng 223.** `deleteRecursively` của `FileSystemUtils`: xóa cả thư mục và mọi thứ bên trong.

### `StoreStateMachine.notifyInstallSnapshotFromLeader`

Nhật ký của máy chính đã bỏ phần mà máy này cần.

Ratis gọi khi máy này cần thay đổi số 500 mà nhật ký của máy chính chỉ còn từ 900.

*Ai gọi: thư viện, qua `FollowerEventApi.notifyInstallSnapshotFromLeader`.*

```java 228
@Override
public CompletableFuture<TermIndex> notifyInstallSnapshotFromLeader(RoleInfoProto role, TermIndex firstInLog) {
    LOG.info("Máy này tụt lại quá xa, nhật ký chỉ còn từ {}. Chép lại toàn bộ từ máy khác", firstInLog.getIndex());
    return CompletableFuture.supplyAsync(
            () -> {
                synchronized (this) {
                    copyFromOthers(firstInLog.getIndex() - 1);
                    return from.toTermIndex();
                }
            },
            work -> Thread.ofVirtual().start(work));
}
```

- **Dòng 231.** `CompletableFuture.supplyAsync(`: Trả lời ngay cho Ratis bằng một lời hứa, việc chép chạy ở luồng ảo.
- **Dòng 234.** `copyFromOthers(firstInLog.getIndex() - 1);`: Bộ kho chép về phải tới ít nhất 899 thì mới nối tiếp được.

### `StoreStateMachine.copyFromOthers`

Thử lần lượt từng máy tới khi được. Trong lúc đó máy này không làm theo gì thêm.

*Ai gọi: [`StoreStateMachine.applyTransaction`](#storestatemachineapplytransaction), [`StoreStateMachine.notifyInstallSnapshotFromLeader`](#storestatemachinenotifyinstallsnapshotfromleader).*

```java 242
private void copyFromOthers(long atLeast) {
    copying = true;
    try {
        tryOthers(atLeast);
    } finally {
        copying = false;
    }
}
```

### `StoreStateMachine.tryOthers`

*Ai gọi: [`StoreStateMachine.copyFromOthers`](#storestatemachinecopyfromothers).*

```java 251
private void tryOthers(long atLeast) {
    while (!closed) {
        for (String address : sources.addresses()) {
            try {
                FileSystemUtils.deleteRecursively(incoming);
                Files.createDirectories(incoming);
                FullCopy.Contents contents = FullCopy.fetch(address, secret, atLeast, incoming);
                if (contents == null) {
                    continue;
                }
                LogPosition.write(incoming.resolve("contents"), contents.lines());
                Files.move(incoming, ready);
                useCopy();
                LOG.info(
                        "Đã chép xong {} kho từ {}, tới thay đổi {}",
                        contents.stores().size(),
                        address,
                        contents.position().index());
                return;
            } catch (IOException e) {
                LOG.warn("Chưa chép được dữ liệu từ {}: {}", address, e.toString());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Bị dừng khi đang chép dữ liệu", e);
            }
        }
        try {
            Thread.sleep(RETRY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng khi đang chép dữ liệu", e);
        }
    }
    throw new IllegalStateException("Máy chủ đang tắt");
}
```

- **Dòng 255.** `FileSystemUtils.deleteRecursively(incoming);`: Xóa phần dở của lần trước.
- **Dòng 257.** [`FullCopy.fetch`](#fullcopyfetch): Chép từ một máy khác về thư mục trống `into`.
- **Dòng 262.** `Files.move(incoming, ready);`: Đổi tên là một bước. Có thư mục `.ready` nghĩa là chắc chắn đủ.
- **Dòng 278.** `Thread.sleep(RETRY_MS);`: Mọi máy đều chưa cho chép được thì nghỉ rồi đi một vòng nữa. Không bỏ cuộc, vì thiếu dữ liệu thì máy này không làm gì được.

### `StoreStateMachine.useCopy`

Đưa bộ kho vừa chép vào dùng. Máy tắt ở bất kỳ đâu trong hàm này thì lần khởi động sau làm nốt.

*Ai gọi: [`StoreStateMachine`](#storestatemachine-tạo), [`StoreStateMachine.tryOthers`](#storestatemachinetryothers).*

```java 288
private void useCopy() throws IOException {
    FullCopy.Contents contents = FullCopy.Contents.parse(Files.readAllLines(ready.resolve("contents")));
    replica.replaceAll(ready, contents.stores());
    save(contents.position(), contents.position());
    time = Math.max(time, contents.position().time());
    unsynced = 0;
    FileSystemUtils.deleteRecursively(ready);
}
```

- **Dòng 290.** `replica.replaceAll(ready, contents.stores());`: Thay từng kho. Làm lại từ đầu với cùng danh sách vẫn ra kết quả đúng.
- **Dòng 291.** `save(contents.position(), contents.position());`: Ghi vị trí **sau** khi thay xong. Đứt trước dòng này thì lần sau làm lại.
- **Dòng 294.** `FileSystemUtils.deleteRecursively(ready);`: Xóa cuối cùng, vì thư mục này là dấu hiệu "còn việc phải làm nốt".

### `StoreStateMachine.pause`

Hai hàm này do Ratis đòi khi thay bộ kho giữa lúc đang chạy.

*Ai gọi: thư viện, qua `BaseStateMachine.pause`.*

```java 297
@Override
public void pause() {
    getLifeCycle().transition(State.PAUSING);
    getLifeCycle().transition(State.PAUSED);
}
```

### `StoreStateMachine.reinitialize`

*Ai gọi: thư viện, qua `BaseStateMachine.reinitialize`.*

```java 303
@Override
public void reinitialize() {
    if (from != null) {
        setLastAppliedTermIndex(from.toTermIndex());
    }
    if (getLifeCycleState() == State.PAUSED) {
        getLifeCycle().transition(State.STARTING);
        getLifeCycle().transition(State.RUNNING);
    }
}
```

### `StoreStateMachine.notifyNotLeader`

*Ai gọi: thư viện, qua `LeaderEventApi.notifyNotLeader`.*

```java 314
@Override
public void notifyNotLeader(Collection<TransactionContext> pending) {
    lostLeadership.run();
}
```

- **Dòng 316.** `lostLeadership.run();`: Chạy `writable = false` ở [`RaftNode`](#raftnodejava). Không chờ [`Leadership`](#leadershipjava) ngó tới, vì trong 0,1 giây đó đã có thể ghi nhầm.

### `StoreStateMachine.close`

*Ai gọi: [`RaftNode.close`](#raftnodeclose).*

```java 319
@Override
public void close() throws IOException {
    closed = true;
    super.close();
}
```

### `StoreStateMachine.replica`

```java 68
private final Replica replica;
```

### `StoreStateMachine.positions`

```java 69
private final Path positions;
```

### `StoreStateMachine.incoming`

```java 70
private final Path incoming;
```

### `StoreStateMachine.ready`

```java 71
private final Path ready;
```

### `StoreStateMachine.secret`

```java 72
private final String secret;
```

### `StoreStateMachine.sources`

```java 73
private final Sources sources;
```

### `StoreStateMachine.lostLeadership`

```java 74
private final Runnable lostLeadership;
```

### `StoreStateMachine.from`

```java 79
private volatile LogPosition from;
```

### `StoreStateMachine.synced`

```java 81
private LogPosition synced;
```

### `StoreStateMachine.time`

```java 83
private volatile long time;
```

### `StoreStateMachine.unsynced`

```java 84
private volatile long unsynced;
```

### `StoreStateMachine.copying`

```java 85
private volatile boolean copying;
```

- **Dòng 85.** `private volatile boolean copying;`: Đang chép từ máy khác, nên chưa cho ai chép từ mình.

### `StoreStateMachine.closed`

```java 86
private volatile boolean closed;
```

# Hợp đồng, cài đặt và chế độ một máy

Thuộc module [`cluster`](../cluster.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`cluster/package-info.java`](#clusterpackage-infojava) | Khai báo package | Nhiều máy chủ giữ cùng một dữ liệu, mất một máy trong ba thì vẫn đọc ghi được. |
| [`cluster/api/package-info.java`](#clusterapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`Cluster.java`](#clusterjava) | Interface | Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính. |
| [`cluster/model/package-info.java`](#clustermodelpackage-infojava) | Khai báo package | Kiểu dữ liệu mà miền khác cũng được dùng. |
| [`ClusterMember.java`](#clustermemberjava) | Record | Một máy chủ của cụm. |
| [`ClusterSettings.java`](#clustersettingsjava) | Nhóm cài đặt | `@ConfigurationProperties` gom mọi dòng bắt đầu bằng `graph.cluster.` vào một record. |
| [`cluster/event/package-info.java`](#clustereventpackage-infojava) | Khai báo package | Những sự kiện miền này báo ra. |
| [`LeadershipLost.java`](#leadershiplostjava) | Sự kiện (record) | Máy này thôi làm máy chính. |
| [`LeadershipTaken.java`](#leadershiptakenjava) | Sự kiện (record) | Máy này bắt đầu làm máy chính. |
| [`SingleServer.java`](#singleserverjava) | Bean | Chỉ có một máy chủ: nó luôn là máy chính. |

## `cluster/package-info.java`

Nhiều máy chủ giữ cùng một dữ liệu, mất một máy trong ba thì vẫn đọc ghi được. Mặc định tắt: khi đó `SingleServer` đứng thay và không có gì khác đi.

Mỗi lúc có một **máy chính** làm mọi việc. Các máy khác chép theo từng thay đổi của nó, và chuyển yêu cầu nhận
được sang cho nó. Các tên gọi khi trình bày: *Raft* và *Replicated State Machine* cho dữ liệu đồ thị,
*Fencing Token* cho bảng SQL.
- `api`, `model`, `event`: phần miền khác được dùng
- `config`: cài đặt của cụm
- `single`: khi chỉ có một máy chủ
- `raft`: bầu máy chính, làm theo nhật ký chung, chép dữ liệu cho máy mới
- `web`: chuyển yêu cầu HTTP sang máy chính, phát dữ liệu cho máy khác tới chép

```java 17
@ApplicationModule(
        allowedDependencies = {
            "store::engine",
            "store::error",
            "store::log",
            "web::api",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.cluster;
```

- **Dòng 17.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `store::engine`, `store::error`, `store::log`, `web::api`, `shared::runtime`, `shared::error`.

## `cluster/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.cluster.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `Cluster.java`

*Interface, 32 dòng, `cluster/api/Cluster.java`.*

Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính.

Cánh cửa duy nhất để module khác hỏi về cụm. Có hai lớp cài đặt: [`SingleServer`](#singleserverjava) khi chạy một máy và [`RaftCluster`](raft.md#raftclusterjava) khi chạy nhiều máy. Mỗi lần chạy, Spring chỉ tạo **một** trong hai, tùy `graph.cluster.enabled`. Bên gọi ([`ServerController`](../operations/theo-doi.md#servercontrollerjava), [`ConfigController`](../operations/dung-chung.md#configcontrollerjava), [`TokenService`](../auth/dich-vu.md#tokenservicejava)) không biết và không cần biết là lớp nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ClusterMember`](#clustermemberjava).

### Khai báo

```java 7
public interface Cluster {
```

- **Dòng 7.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `Cluster.Server`

- `alive`: máy chính vừa nghe tin máy này trong vài giây gần đây
- `behind`: còn bao nhiêu thay đổi chưa nhận được

Một dòng trong bảng các máy chủ trên màn hình.

```java 12
record Server(String id, String httpAddress, String raftAddress, boolean leading, boolean alive, long behind) {}
```

- **Dòng 12.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Cluster.enabled`

```java 15
boolean enabled();
```

### `Cluster.leading`

```java 18
boolean leading();
```

- **Dòng 18.** `boolean leading();`: Câu hỏi quan trọng nhất: "tôi có được ghi không?".

### `Cluster.servers`

```java 20
List<Server> servers();
```

### `Cluster.handOver`

```java 26
void handOver(String id);
```

### `Cluster.add`

```java 29
void add(ClusterMember clusterMember);
```

### `Cluster.remove`

```java 31
void remove(String id);
```

## `cluster/model/package-info.java`

Kiểu dữ liệu mà miền khác cũng được dùng.

```java 2
@NamedInterface("model")
package vn.graphplatform.cluster.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `ClusterMember.java`

*Record, 38 dòng, `cluster/model/ClusterMember.java`.*

Một máy chủ của cụm. Viết gọn là `a=10.0.0.1:8080:9080`; hai cổng bỏ được nếu dùng đúng như ví dụ.

- `httpPort`: cổng của API, các máy khác chuyển yêu cầu tới đây
- `raftPort`: cổng riêng để các máy chủ nói chuyện với nhau

**Mượn từ thư viện**

- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 14
public record ClusterMember(String id, String host, int httpPort, int raftPort) {
    private static final Pattern SHAPE = Pattern.compile(
            "([a-z0-9][a-z0-9_-]{0,31})=([A-Za-z0-9._-]+|\\[[0-9a-fA-F:.]+])(?::(\\d{1,5})(?::(\\d{1,5}))?)?");
```

- **Dòng 15.** `Pattern.compile(`: Biểu thức cho chữ như `a=10.0.0.1:8080:9080`. Đọc từng khúc: tên máy, dấu `=`, địa chỉ (hoặc địa chỉ IPv6 trong ngoặc vuông), rồi hai cổng không bắt buộc. Mỗi cặp ngoặc tròn thường là một *nhóm* lấy ra được; ngoặc mở bằng `(?:` chỉ để gom, không tính là nhóm. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần. `static final`: hằng số, cả lớp dùng chung một giá trị.

### `ClusterMember.parse`

*Ai gọi: [`ClusterSettings`](#clustersettings-tạo), [`ClusterSettings.members`](#clustersettingsmembers), [`ClusterSettings.self`](#clustersettingsself), [`ServerController.add`](../operations/theo-doi.md#servercontrolleradd). Kiểm thử gọi thẳng: `ClusterSettingsTest`.*

```java 18
public static ClusterMember parse(String text) {
    Matcher found = SHAPE.matcher(text.strip());
    check(found.matches(), "Không hiểu máy chủ '%s', phải viết như a=10.0.0.1:8080:9080", text);
    return new ClusterMember(
            found.group(1), found.group(2), port(found.group(3), 8080), port(found.group(4), 9080));
}
```

- **Dòng 19.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ. `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 20.** `check(found.matches()`: Viết sai thì báo kèm ví dụ viết đúng, vì người đọc câu này đang sửa file cấu hình. `matches` của `Matcher`: cả đoạn có khớp mẫu không.
- **Dòng 22.** `port(found.group(3), 8080)`: Bỏ trống cổng thì dùng số quen: 8080 cho API, 9080 cho đường nói chuyện giữa các máy. `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.

### `ClusterMember.port`

*Ai gọi: [`ClusterMember.parse`](#clustermemberparse).*

```java 25
private static int port(String text, int usual) {
    int port = text == null ? usual : Integer.parseInt(text);
    check(port > 0 && port < 65536, "Cổng %d không dùng được", port);
    return port;
}
```

- **Dòng 26.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 27.** `port > 0 && port < 65536`: Số cổng trong mạng chỉ dài 16 bit nên lớn nhất là 65535.

### `ClusterMember.httpAddress`

*Ai gọi: [`RaftNode.peer`](raft.md#raftnodepeer), [`RaftNode.ownAddress`](raft.md#raftnodeownaddress). Kiểm thử gọi thẳng: `ClusterSettingsTest`, `RaftNodeTest`.*

```java 31
public String httpAddress() {
    return host + ":" + httpPort;
}
```

### `ClusterMember.raftAddress`

*Ai gọi: [`RaftNode.peer`](raft.md#raftnodepeer).*

```java 35
public String raftAddress() {
    return host + ":" + raftPort;
}
```

## `ClusterSettings.java`

*Nhóm cài đặt, 88 dòng, `cluster/config/ClusterSettings.java`.*

`@ConfigurationProperties` gom mọi dòng bắt đầu bằng `graph.cluster.` vào một record. Spring tự đổi `graph.cluster.largest-write=64MB` thành `largestWrite` kiểu `DataSize`.

- `id`: tên của máy này, là một trong các tên ở `servers`. Máy thêm vào một cụm đang chạy thì viết đủ cả địa chỉ, như `d=10.0.0.4:8080:9080`, còn `servers` giữ nguyên như ở các máy kia; nhờ vậy nó biết phải chờ được thêm vào
- `servers`: mọi máy của cụm, xem `ClusterMember`. Chỉ dùng ở lần chạy đầu; sau đó thêm bớt máy trên giao diện
- `directory`: nơi để nhật ký chung
- `secret`: mật khẩu chung của các máy chủ, để chúng tin nhau khi chuyển yêu cầu và chép dữ liệu
- `largestWrite`: một lần ghi lớn nhất được gửi qua nhật ký
- `electionTimeout`: không nghe tin máy chính chừng này thì bầu máy khác

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Lõi Spring: `DataSize` (dung lượng, đọc được `20MB`).

**Dùng của dự án:** [`ClusterMember`](#clustermemberjava).

### Khai báo

```java 22
@ConfigurationProperties("graph.cluster")
public record ClusterSettings(
        @DefaultValue("false") boolean enabled,
        String id,
        @DefaultValue List<String> servers,
        @DefaultValue("./data/raft") Path directory,
        String secret,
        @DefaultValue("64MB") DataSize largestWrite,
        @DefaultValue("1s") Duration electionTimeout) {
    private static final int SHORTEST_SECRET = 16;
```

- **Dòng 22.** [`@ConfigurationProperties`](../annotation.md#configurationproperties) Mỗi trường của record nhận một cài đặt bắt đầu bằng `graph.cluster.`. Trường `maxGraphs` ứng với `max-graphs`.
- **Dòng 31.** `private static final int SHORTEST_SECRET = 16;`: Mật khẩu chung ngắn quá thì đoán được. Ai biết nó thì tải được toàn bộ dữ liệu, xem [`ForwardFilter.sendCopy`](chuyen-tiep.md#forwardfiltersendcopy).

### `ClusterSettings (tạo)`

Kiểm cấu hình ngay lúc khởi động. Sai thì máy chủ không chạy và nói rõ sai gì, tốt hơn là chạy được rồi hỏng lúc nửa đêm.

*Kiểm thử gọi thẳng: `ClusterSettingsTest`, `Trio`, `ForwarderTest`, `ForwardFilterTest`.*

```java 33
public ClusterSettings {
    directory = directory.toAbsolutePath().normalize();
    if (enabled) {
        List<ClusterMember> members =
                servers.stream().map(ClusterMember::parse).toList();
        need(
                members.stream().map(ClusterMember::id).distinct().count() == members.size(),
                "graph.cluster.servers có hai máy trùng tên");
        need(id != null, "Chưa đặt graph.cluster.id");
        String name = isNew(id) ? ClusterMember.parse(id).id() : id;
        boolean known = members.stream().anyMatch(member -> member.id().equals(name));
        need(
                known != isNew(id),
                known
                        ? "Tên '" + name
                                + "' đã có trong graph.cluster.servers, hãy bỏ phần địa chỉ ở graph.cluster.id"
                        : "graph.cluster.id phải là tên của một máy trong graph.cluster.servers, hoặc "
                                + "viết đủ như d=10.0.0.4:8080:9080 nếu là máy mới");
        need(
                secret != null && secret.length() >= SHORTEST_SECRET,
                "graph.cluster.secret phải dài từ " + SHORTEST_SECRET + " ký tự");
    }
}
```

- **Dòng 24.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `enabled`: Không đặt thì dùng `false`.
- **Dòng 26.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `servers`: Không đặt thì dùng ``.
- **Dòng 27.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `directory`: Không đặt thì dùng `./data/raft`.
- **Dòng 29.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `largestWrite`: Không đặt thì dùng `64MB`.
- **Dòng 30.** [`@DefaultValue`](../annotation.md#defaultvalue) trên `electionTimeout`: Không đặt thì dùng `1s`.
- **Dòng 34.** `directory = directory.toAbsolutePath().normalize();`: Đổi sang đường dẫn đầy đủ để nhật ký và câu báo lỗi chỉ đúng chỗ. `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.
- **Dòng 35.** `if (enabled) {`: Chạy một máy thì không cần dòng nào khác, nên không kiểm.
- **Dòng 37.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 39.** `count` của `Stream`: đếm. `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 43.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 44.** `need(`: Hai trường hợp đúng: tên có trong danh sách và viết gọn, hoặc tên chưa có và viết đủ địa chỉ. Hai trường hợp còn lại đều sai, nên chỉ cần so "khác nhau".

### `ClusterSettings.need`

*Ai gọi: [`ClusterSettings`](#clustersettings-tạo).*

```java 57
private static void need(boolean ok, String message) {
    if (!ok) {
        throw new IllegalStateException(message);
    }
}
```

- **Dòng 59.** `throw new IllegalStateException(message)`: Không dùng [`DomainException`](../shared/chung.md#domainexceptionjava) vì đây là lỗi của người cài đặt máy chủ, không phải của người dùng.

### `ClusterSettings.isNew`

*Ai gọi: [`ClusterSettings`](#clustersettings-tạo), [`ClusterSettings.founders`](#clustersettingsfounders), [`ClusterSettings.self`](#clustersettingsself).*

```java 63
private static boolean isNew(String id) {
    return id.contains("=");
}
```

- **Dòng 64.** `id.contains("=")`: Viết `d=10.0.0.4:8080:9080` là máy thêm sau. Viết `d` là máy có từ đầu.

### `ClusterSettings.founders`

Những máy lập nên cụm. Trống nếu máy này được thêm vào sau: nó không tự nhận mình ở trong cụm mà chờ máy chính gọi.

Máy mới mà tự nhận mình ở trong cụm thì nó có thể tự bầu cử với chính nó. Danh sách trống bắt nó ngồi chờ máy chính gọi.

*Ai gọi: [`RaftNode`](raft.md#raftnode-tạo). Kiểm thử gọi thẳng: `ClusterSettingsTest`.*

```java 71
public List<ClusterMember> founders() {
    return isNew(id) ? List.of() : members();
}
```

- **Dòng 72.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `ClusterSettings.members`

*Ai gọi: [`ClusterSettings.founders`](#clustersettingsfounders), [`ClusterSettings.self`](#clustersettingsself).*

```java 75
private List<ClusterMember> members() {
    return servers.stream().map(ClusterMember::parse).toList();
}
```

### `ClusterSettings.self`

*Ai gọi: [`RaftNode`](raft.md#raftnode-tạo), [`RaftNode.ownAddress`](raft.md#raftnodeownaddress), [`RaftOptions.of`](raft.md#raftoptionsof). Kiểm thử gọi thẳng: `ClusterSettingsTest`.*

```java 79
public ClusterMember self() {
    if (isNew(id)) {
        return ClusterMember.parse(id);
    }
    return members().stream()
            .filter(clusterMember -> clusterMember.id().equals(id))
            .findFirst()
            .orElseThrow();
}
```

- **Dòng 84.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 85.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 86.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

## `cluster/event/package-info.java`

Những sự kiện miền này báo ra.

```java 2
@NamedInterface("event")
package vn.graphplatform.cluster.event;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `event`. Module khác khai `tên-module::event` thì mới được dùng.

## `LeadershipLost.java`

*Sự kiện (record), 4 dòng, `cluster/event/LeadershipLost.java`.*

Máy này thôi làm máy chính. Việc đang chạy nền phải dừng; máy chính mới sẽ làm tiếp.

Ai nghe: [`TaskRunner`](../task/tac-vu.md#taskrunnerjava) dừng các tác vụ, [`LiveImports`](../ingest/viec-nhap.md#liveimportsjava) dừng các luồng nhận dữ liệu.

Phát ra ở: [`Leadership.stepDown`](raft.md#leadershipstepdown). Nghe ở: [`LiveImports.onLeadershipLost`](../ingest/viec-nhap.md#liveimportsonleadershiplost), [`TaskRunner.onLeadershipLost`](../task/tac-vu.md#taskrunneronleadershiplost).

### Khai báo

```java 4
public record LeadershipLost() {}
```

## `LeadershipTaken.java`

*Sự kiện (record), 11 dòng, `cluster/event/LeadershipTaken.java`.*

Máy này bắt đầu làm máy chính. Chạy một máy thì sự kiện này tới một lần, ngay khi khởi động xong. Ai có việc phải làm lúc khởi động mà ghi vào bảng SQL hay vào đồ thị thì nghe sự kiện này thay cho `ApplicationReadyEvent`, và phải quên những gì đang nhớ trong bộ nhớ, vì máy chính trước đó có thể đã đổi chúng. Việc làm hỏng giữa chừng thì sự kiện được phát lại, nên làm hai lần phải không sao.

Ai nghe: [`AccountService`](../auth/dich-vu.md#accountservicejava), [`SpaceService`](../catalog/dich-vu.md#spaceservicejava), [`GraphService`](../catalog/dich-vu.md#graphservicejava), [`SchemaChangeListener`](../graphdata/bao-tri.md#schemachangelistenerjava), [`LiveImports`](../ingest/viec-nhap.md#liveimportsjava), [`ChangeSender`](../ingest/ra-ngoai.md#changesenderjava), [`BackupFiles`](../operations/sao-luu.md#backupfilesjava), [`TaskRunner`](../task/tac-vu.md#taskrunnerjava).

Vì sao không dùng `ApplicationReadyEvent` có sẵn của Spring: sự kiện đó tới một lần khi máy khởi động. Trong cụm, một máy có thể khởi động lúc 8 giờ mà tới 15 giờ mới thành máy chính. Việc phải làm là lúc 15 giờ.

- `latest`: đồng hồ của máy chính trước đó đã tới đâu, mili giây; 0 nếu chưa có

Phát ra ở: [`Leadership.takeOver`](raft.md#leadershiptakeover), [`SingleServer.start`](#singleserverstart). Nghe ở: [`AccountService.onLeadershipTaken`](../auth/dich-vu.md#accountserviceonleadershiptaken), [`GraphService.onLeadershipTaken`](../catalog/dich-vu.md#graphserviceonleadershiptaken), [`SpaceService.onLeadershipTaken`](../catalog/dich-vu.md#spaceserviceonleadershiptaken), [`SchemaChangeListener.onLeadershipTaken`](../graphdata/bao-tri.md#schemachangelisteneronleadershiptaken), [`LiveImports.onLeadershipTaken`](../ingest/viec-nhap.md#liveimportsonleadershiptaken), [`ChangeSender.onLeadershipTaken`](../ingest/ra-ngoai.md#changesenderonleadershiptaken), [`BackupFiles.onLeadershipTaken`](../operations/sao-luu.md#backupfilesonleadershiptaken), [`TaskRunner.onLeadershipTaken`](../task/tac-vu.md#taskrunneronleadershiptaken).

### Khai báo

```java 11
public record LeadershipTaken(long latest) {}
```

## `SingleServer.java`

*Bean, 91 dòng, `cluster/single/SingleServer.java`.*

Chỉ có một máy chủ: nó luôn là máy chính.

Mẫu **Null Object**: thay vì để `Cluster` là `null` khi chạy một máy và bắt mọi nơi kiểm tra, ta có một lớp thật trả lời "có, tôi là máy chính".

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Spring Boot: `ApplicationReadyEvent` (ứng dụng đã sẵn sàng nhận yêu cầu).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe), `ContextRestartedEvent` (ứng dụng được chạy tiếp sau khi tạm dừng).

**Dùng của dự án:** [`Cluster`](#clusterjava), [`ClusterSettings`](#clustersettingsjava), [`LeadershipTaken`](#leadershiptakenjava), [`ClusterMember`](#clustermemberjava).

### Khai báo

```java 24
@Component
@EnableConfigurationProperties(ClusterSettings.class)
@ConditionalOnBooleanProperty(name = "graph.cluster.enabled", havingValue = false, matchIfMissing = true)
class SingleServer implements Cluster {
    private final ApplicationEventPublisher events;
```

- **Dòng 24.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** [`@EnableConfigurationProperties`](../annotation.md#enableconfigurationproperties) Đăng ký `value = ClusterSettings` làm bean, để chỗ khác xin được.
- **Dòng 26.** `havingValue = false, matchIfMissing = true`: Dùng lớp này khi cấu hình là `false` **hoặc** không ghi gì. [`@ConditionalOnBooleanProperty`](../annotation.md#conditionalonbooleanproperty) Chỉ tạo khi `graph.cluster.enabled` là `false` hoặc không đặt.
- **Dòng 27.** `implements`: [`Cluster`](#clusterjava) (Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính).
- **Dòng 28.** `events`: phát sự kiện cho ai đang nghe. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `SingleServer (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 30
SingleServer(ClusterSettings settings, ApplicationEventPublisher events) {
    this.events = events;
    // Ghi mà không qua nhật ký chung thì các máy còn lại không biết, và lần sau vào cụm thì dữ liệu mỗi nơi một
    // khác.
    if (used(settings.directory())) {
        throw new IllegalStateException("Dữ liệu ở máy này thuộc một cụm (có nhật ký ở " + settings.directory()
                + "). Muốn tách nó ra chạy một mình thì xóa thư mục đó trước; muốn chạy trong "
                + "cụm thì bật graph.cluster.enabled");
    }
}
```

- **Dòng 31.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 34.** `if (used(settings.directory()))`: Chặn một tai nạn: máy trong cụm bị khởi động nhầm ở chế độ một máy, ghi thêm vài dòng, rồi lại vào cụm.

### `SingleServer.used`

*Ai gọi: [`SingleServer`](#singleserver-tạo).*

```java 41
private static boolean used(Path directory) {
    if (!Files.isDirectory(directory)) {
        return false;
    }
    try (Stream<Path> files = Files.list(directory)) {
        return files.findAny().isPresent();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 45.** `list` của `Files`: liệt kê thư mục. Phải đóng lại sau khi dùng. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 46.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 47.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `SingleServer.start`

Spring cho tạm dừng rồi chạy lại thì cũng nhận vai lại, để những việc đã dừng được chạy tiếp.

*Ai gọi: Spring, khi có sự kiện.*

```java 53
@EventListener({ApplicationReadyEvent.class, ContextRestartedEvent.class})
void start() {
    events.publishEvent(new LeadershipTaken(0));
}
```

- **Dòng 53.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = {ApplicationReadyEvent, ContextRestartedEvent}`, ngay trong giao dịch của bên phát.
- **Dòng 55.** `events.publishEvent(new LeadershipTaken(0));`: Phát cùng sự kiện như trong cụm. Nhờ vậy các module khác chỉ viết một đường code cho cả hai cách chạy. `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `SingleServer.enabled`

*Làm theo lời hứa của [`Cluster.enabled`](#clusterjava). Ai gọi: [`ServerController.list`](../operations/theo-doi.md#servercontrollerlist), [`ConfigController.config`](../operations/dung-chung.md#configcontrollerconfig).*

```java 58
@Override
public boolean enabled() {
    return false;
}
```

- **Dòng 58.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SingleServer.leading`

*Làm theo lời hứa của [`Cluster.leading`](#clusterjava). Ai gọi: [`TokenService.owner`](../auth/dich-vu.md#tokenserviceowner).*

```java 63
@Override
public boolean leading() {
    return true;
}
```

### `SingleServer.servers`

*Làm theo lời hứa của [`Cluster.servers`](#clusterjava). Ai gọi: [`ServerController.list`](../operations/theo-doi.md#servercontrollerlist).*

```java 68
@Override
public List<Server> servers() {
    return List.of();
}
```

### `SingleServer.handOver`

*Làm theo lời hứa của [`Cluster.handOver`](#clusterjava). Ai gọi: [`ServerController.handOver`](../operations/theo-doi.md#servercontrollerhandover).*

```java 73
@Override
public void handOver(String id) {
    throw alone();
}
```

### `SingleServer.add`

*Làm theo lời hứa của [`Cluster.add`](#clusterjava). Ai gọi: [`ServerController.add`](../operations/theo-doi.md#servercontrolleradd).*

```java 78
@Override
public void add(ClusterMember clusterMember) {
    throw alone();
}
```

### `SingleServer.remove`

*Làm theo lời hứa của [`Cluster.remove`](#clusterjava). Ai gọi: [`ServerController.remove`](../operations/theo-doi.md#servercontrollerremove).*

```java 83
@Override
public void remove(String id) {
    throw alone();
}
```

### `SingleServer.alone`

*Ai gọi: [`SingleServer.handOver`](#singleserverhandover), [`SingleServer.add`](#singleserveradd), [`SingleServer.remove`](#singleserverremove).*

```java 88
private static RuntimeException alone() {
    return bad("Máy chủ này đang chạy một mình, không thuộc cụm nào");
}
```

- **Dòng 89.** `return bad(`: Trả lỗi về chứ không ném, để ba hàm trên viết `throw alone();` và trình biên dịch hiểu là hàm kết thúc ở đó.

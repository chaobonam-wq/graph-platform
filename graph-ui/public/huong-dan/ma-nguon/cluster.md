# cluster: nhiều máy chủ giữ cùng một dữ liệu

Chạy một máy thì máy hỏng là mọi người nghỉ. Module này cho **ba máy trở lên** cùng giữ một bản dữ liệu giống hệt nhau. Một máy hỏng, máy khác thay sau vài giây, và những gì đã báo "xong" thì không mất.

Nếu bạn chỉ chạy một máy, cả module này gần như ngủ: chỉ còn [`SingleServer`](cluster/mot-may.md#singleserverjava), một lớp luôn trả lời "tôi là máy chính". Có thể để phần này đọc sau cùng.

## Hiểu Raft bằng chuyện ba người thư ký

Ba thư ký cùng giữ ba cuốn sổ giống nhau. Làm sao để sổ không bao giờ lệch?

1. Bầu một người làm **trưởng**. Chỉ trưởng được nhận việc.
2. Có việc mới, trưởng viết vào sổ mình và đọc cho hai người kia chép.
3. Khi **ít nhất hai trong ba** đã chép xong, trưởng mới nói với khách "xong rồi".
4. Trưởng im lặng quá lâu, hai người còn lại bầu trưởng mới. Ai chép thiếu thì không được bầu.

Vì việc đã báo xong luôn nằm ở ít nhất hai cuốn sổ, và bầu trưởng cần hai phiếu, nên trưởng mới chắc chắn biết mọi việc đã báo xong.

| Trong chuyện | Trong code |
|---|---|
| Trưởng | *Leader*, ở đây gọi là **máy chính** |
| Người chép | *Follower*, máy phụ |
| Cuốn sổ | *Nhật ký chung* (*log*), thư mục `data/raft/log` |
| Một dòng trong sổ | [`Change`](store/byte-va-nhat-ky.md#changejava) |
| Làm theo sổ | [`StoreStateMachine.applyTransaction`](cluster/raft.md#storestatemachineapplytransaction) |
| Lần bầu thứ mấy | *Nhiệm kỳ* (*term*) |
| Quá nửa số người | *Quorum*, *đa số* |

Vì sao là ba mà không phải hai? Hai người thì "quá nửa" là cả hai, một người nghỉ là dừng. Ba người chịu được một người nghỉ, năm người chịu được hai.

Phần bầu cử và chép sổ do thư viện **Apache Ratis** làm. Code ở đây nối nó với các kho dữ liệu, với SQL và với HTTP.

## Bản đồ thư mục

```text
cluster/
  package-info.java
  api/
    Cluster.java
    package-info.java
  config/
    ClusterSettings.java
  event/
    LeadershipLost.java
    LeadershipTaken.java
    package-info.java
  model/
    ClusterMember.java
    package-info.java
  raft/
    FullCopy.java
    LeaderChanged.java
    LeaderOnlySchedules.java
    Leadership.java
    LogPosition.java
    RaftCluster.java
    RaftNode.java
    RaftOptions.java
    SqlFence.java
    StoreStateMachine.java
  single/
    SingleServer.java
  web/
    ClusterHealth.java
    ForwardedBody.java
    Forwarder.java
    ForwardFilter.java
```

| Thư mục | Việc |
|---|---|
| `api` | [`Cluster`](cluster/mot-may.md#clusterjava): câu hỏi mà module khác được hỏi |
| `model` | [`ClusterMember`](cluster/mot-may.md#clustermemberjava): một máy trong cụm, để màn hình Máy chủ vẽ ra |
| `config` | Đọc và kiểm các dòng `graph.cluster.…` |
| `event` | Hai tin báo: "tôi lên làm máy chính", "tôi thôi" |
| `single` | Khi chạy một máy |
| `raft` | Khi chạy nhiều máy |
| `web` | Chuyển yêu cầu của người dùng tới đúng máy chính |

## Ba loại dữ liệu, ba cách giữ

Đây là điều dễ lẫn nhất. Không phải thứ gì cũng đi qua Raft.

| Dữ liệu | Nằm ở | Ai giữ cho giống nhau |
|---|---|---|
| Đỉnh, cạnh | RocksDB trên **từng** máy | Raft, tức module này |
| Tài khoản, schema, tác vụ, lịch sử | **Một** PostgreSQL dùng chung | PostgreSQL. [`SqlFence`](cluster/raft.md#sqlfencejava) lo chỉ máy chính được ghi |
| Phiên đăng nhập | **Một** Redis dùng chung | Redis, nên đổi máy chính không ai bị đăng xuất |

Vì vậy PostgreSQL và Redis cũng là chỗ có thể hỏng. Muốn chắc hoàn toàn thì phải có bản dự phòng cho cả hai, và đó là việc của người cài đặt chúng.

## Đường đi của một lần ghi

```text
Người dùng ─► máy B (máy phụ)
                │ ForwardFilter: tôi không phải máy chính, gửi sang A
                ▼
              máy A (máy chính)
                │ controller ─► graphdata ─► store
                │ StoreTransaction.commit
                ▼
              RaftNode.append(thay đổi)
                ├─► chép sang B ─► B nói "đã giữ"
                └─► chép sang C        (không cần chờ C nữa: A và B đã là đa số)
                ▼
              StoreStateMachine.applyTransaction: làm vào RocksDB của A
                ▼
              trả lời "xong" ─► B ─► người dùng
```

Lát sau B và C cũng chạy `applyTransaction` cho đúng thay đổi đó.

## Khi máy chính hỏng

```text
giây 0      A tắt đột ngột
~1–2 giây   B và C không nghe tin A nữa, bầu B
            Leadership ở B thấy mình được bầu:
              1. SqlFence      giành quyền ghi SQL, cắt kết nối cũ của A
              2. allowWrites   được ghi vào nhật ký chung
              3. LeadershipTaken      mọi module quên bộ nhớ đệm, làm tiếp việc dở
              4. announceStores
              5. serve         bắt đầu nhận yêu cầu
trong lúc đó  yêu cầu tới B, C được giữ lại tối đa 15 giây chứ không báo lỗi
```

Đo bằng tay trên một máy tính chạy ba máy chủ: khoảng 2,5 giây từ lúc tắt tới lúc trả lời lại được.

Có một trường hợp phải báo lỗi: yêu cầu **ghi** đang làm dở đúng lúc máy chính chết. Không ai biết đã ghi xong hay chưa. Ứng dụng nói thật như vậy và để người dùng xem lại, chứ không tự làm lần hai.

## Khi một máy tụt lại

| Tụt bao xa | Cách theo kịp |
|---|---|
| Một chút | Ratis gửi tiếp phần nhật ký còn thiếu |
| Nhật ký của máy chính đã cắt mất phần đó | [`FullCopy`](cluster/raft.md#fullcopyjava): chép trọn bộ kho qua HTTP |
| Máy mới tinh | Như trên |
| Mất ổ đĩa | Thay ổ, khởi động lại với thư mục trống, rồi như trên |

## Cấu hình

Bật bằng `SPRING_PROFILES_ACTIVE=cluster`. Spring khi đó đọc thêm file `application-cluster.properties`.

| Khóa | Nghĩa |
|---|---|
| `graph.cluster.id` | Tên máy này, khác nhau ở mỗi máy |
| `graph.cluster.servers` | Danh sách mọi máy, giống nhau ở mọi máy |
| `graph.cluster.secret` | Mật khẩu chung, từ 16 ký tự |
| `graph.cluster.directory` | Nơi để nhật ký chung |
| `graph.cluster.largest-write` | Một lần ghi lớn nhất, mặc định 64 MB |
| `graph.cluster.election-timeout` | Im bao lâu thì bầu lại, mặc định 1 giây. Mạng chập chờn thì tăng lên |

Ngoài ra mọi máy phải dùng chung `GRAPH_SECRET_KEY`, PostgreSQL, Redis, và một ổ chung cho thư mục sao lưu và thư mục nhập dữ liệu. Các lệnh đầy đủ nằm trong `README.md`, mục "Chạy nhiều máy chủ".

**Mạng:** cổng 9080 chỉ mở giữa các máy trong cụm, không mở ra ngoài. Các máy nói chuyện với nhau không mã hóa, nên phải đặt trong mạng riêng.

## Trông coi cụm hằng ngày

| Việc | Cách làm |
|---|---|
| Xem máy nào sống | **Quản trị → Vận hành → Máy chủ**, hoặc `/actuator/health` của từng máy |
| Nâng cấp phiên bản | Tắt, thay file, bật **từng máy một**, máy chính làm cuối. Chờ cột **Thay đổi chưa nhận** về 0 rồi mới sang máy tiếp |
| Bỏ một máy | Bấm bỏ trên màn hình trước, tắt máy sau |
| Thêm một máy | Chạy máy mới trước với `GRAPH_CLUSTER_ID` viết đủ địa chỉ, rồi thêm trên màn hình |
| Một máy báo `DOWN` | Đọc nhật ký của máy đó. Đã bị bỏ khỏi cụm hoặc gặp lỗi thì nó không tự chạy lại |

Nâng cấp từng máy chỉ an toàn khi bản mới không đổi khuôn dữ liệu trong nhật ký chung ([`Change`](store/byte-va-nhat-ky.md#changejava)) và trong bảng SQL. Đổi những thứ đó thì phải tắt cả cụm. Cách nâng cấp này là suy ra từ thiết kế, **chưa được thử**, nên hãy sao lưu trước.

## Muốn sửa thì đụng vào đâu

| Muốn | Đụng vào |
|---|---|
| Thêm một loại thay đổi mới | [`Change`](store/byte-va-nhat-ky.md#changejava) và [`Replica.apply`](store/kho.md#replicaapply), không phải ở đây |
| Có việc phải làm khi lên làm máy chính | Nghe sự kiện [`LeadershipTaken`](cluster/mot-may.md#leadershiptakenjava) ở module của bạn. Làm hai lần phải không sao |
| Có việc nền phải dừng khi thôi vai | Nghe [`LeadershipLost`](cluster/mot-may.md#leadershiplostjava) |
| Đổi cấu hình của Ratis | [`RaftOptions`](cluster/raft.md#raftoptionsjava). Đo trước và sau |
| Thêm một địa chỉ mà từng máy tự trả lời | [`ForwardFilter.doFilterInternal`](cluster/chuyen-tiep.md#forwardfilterdofilterinternal) |

**Đừng bao giờ** bắt lỗi rồi bỏ qua trong [`StoreStateMachine.applyTransaction`](cluster/raft.md#storestatemachineapplytransaction). Một máy bỏ qua một thay đổi là từ đó nó lệch với các máy khác, và không ai biết.

## Chỗ còn yếu, biết để không ngạc nhiên

- Mọi yêu cầu, kể cả chỉ đọc, đều do **máy chính** trả lời. Thêm máy là thêm an toàn, không thêm tốc độ.
- Chưa chia dữ liệu ra nhiều máy (*sharding*). Mỗi máy giữ trọn bộ, nên dữ liệu không được lớn hơn ổ đĩa của một máy.
- Các việc `@Scheduled(fixedDelay…)` chạy chung một luồng. Một việc chạy lâu thì việc khác đợi.
- [`FullCopy.fetch`](cluster/raft.md#fullcopyfetch) có giới hạn thời gian lúc nối, nhưng không có lúc đang tải. Máy kia treo giữa chừng thì phải chờ hệ điều hành phát hiện.
- Các file vừa chép về không được ép xuống đĩa ngay. Mất điện đúng lúc vừa chép xong thì có thể phải xóa thư mục và chép lại.
- [`Leadership`](cluster/raft.md#leadershipjava), [`SqlFence`](cluster/raft.md#sqlfencejava) và [`LeaderOnlySchedules`](cluster/raft.md#leaderonlyschedulesjava) chưa có kiểm thử tự động, mới thử bằng tay với ba máy chủ trên một máy tính.
- **Chưa từng chạy trên các máy thật tách rời**, cũng chưa chạy trên Linux. Trước khi dùng thật hãy thử trên đúng môi trường của bạn: rút dây mạng, tắt nóng máy chính, làm đầy ổ đĩa.

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `cluster/config/ClusterSettingsTest` | Cấu hình đúng, máy mới, các kiểu viết sai |
| `cluster/raft/RaftNodeTest` | Dựng ba máy thật trong một chương trình: dữ liệu giống nhau, máy chính dừng, đổi máy chính lúc đang ghi, mất đa số, tụt quá xa, mất ổ đĩa, thêm bớt máy, ghi quá lớn |
| `cluster/web/ForwardFilterTest` | Máy chính tự trả lời, máy phụ chuyển đi, máy chính cũ, kết quả không rõ, các địa chỉ riêng của từng máy |
| `cluster/web/ForwarderTest` | Chuyển nguyên vẹn, nội dung lớn, đứt giữa chừng, câu trả lời gửi dần, máy kia treo |

## Mã nguồn từng dòng

- [Hợp đồng, cài đặt và chế độ một máy](cluster/mot-may.md): 10 file, thư mục `cluster`, `cluster/api`, `cluster/model`, `cluster/config`, `cluster/event`, `cluster/single`.
- [Raft: thống nhất giữa các máy](cluster/raft.md): 10 file, thư mục `cluster/raft`.
- [Chuyển yêu cầu sang máy chính](cluster/chuyen-tiep.md): 4 file, thư mục `cluster/web`.

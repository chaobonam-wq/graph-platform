# Thiết kế: miền, kiến trúc và Spring

Cập nhật ngày 25/12/2026. Tài liệu này trả lời ba câu, dùng được khi trình bày:

1. Hệ thống chia thành những miền nào, ranh giới ở đâu? (mục 1, 2)
2. Spring Boot dùng vào việc gì? (mục 3)
3. Kiến trúc source tên là gì, trình bày thế nào? (mục 4)

Từng miền có tính năng gì, luật gì, API gì thì xem [DAC-TA.md](DAC-TA.md). Đã làm đến đâu thì xem [KE-HOACH.md](KE-HOACH.md). Cách lưu đỉnh và cạnh ở [COT-LOI.md](COT-LOI.md).

## 1. Bức tranh chung

Tên kiến trúc: **Modular Monolith** (giải thích ở mục 4). Cả hệ thống là **một ứng dụng Spring Boot**, bên trong chia thành mười miền.

- **Miền** (domain) là một mảng nghiệp vụ, mỗi miền là một module và nằm trong một package.
- **Ranh giới** (domain boundary) là luật: dữ liệu của miền nào thì chỉ miền đó được sửa. Nơi khác muốn đổi phải gọi qua service của miền đó.

| Miền | Loại | Lo việc gì | Màn hình trên giao diện |
|---|---|---|---|
| `schema` | Lõi | Có những loại đỉnh, loại cạnh, thuộc tính, chỉ mục nào | Schema, mẫu schema |
| `graphdata` | Lõi | Đỉnh và cạnh | Thêm, sửa đỉnh và cạnh; số liệu đồ thị |
| `query` | Lõi | Gremlin và Cypher | Truy vấn, lịch sử, câu lệnh lưu sẵn |
| `algorithm` | Lõi | Đường ngắn nhất, PageRank, tìm cộng đồng… | Thuật toán |
| `catalog` | Hỗ trợ | Không gian và danh sách đồ thị | Không gian, đồ thị |
| `ingest` | Hỗ trợ | Đưa dữ liệu từ ngoài vào | Nguồn dữ liệu, nhập dữ liệu |
| `task` | Hỗ trợ | Việc chạy nền lâu | Tác vụ |
| `ai` | Hỗ trợ | Hỏi bằng tiếng Việt, tài liệu, dựng đồ thị từ văn bản | Hỏi đáp, tài liệu, duyệt đề xuất, mô hình AI, ô hỏi trong màn hình truy vấn |
| `auth` | Chung | Ai đăng nhập, được làm gì | Đăng nhập, tài khoản, vai trò |
| `operations` | Chung | Theo dõi, sao lưu, nhật ký | Vận hành |

- **Lõi** (core) là thứ làm nên một cơ sở dữ liệu đồ thị. Phần này tự viết kỹ.
- **Hỗ trợ** (supporting) là thứ sản phẩm cần có. Phần này viết gọn bằng Spring.
- **Chung** (generic) là thứ ứng dụng nào cũng có. Phần này dùng tối đa đồ sẵn của Spring.

Ngoài mười miền còn năm phần kỹ thuật:

| Phần | Lo việc gì |
|---|---|
| `store` | Đọc và ghi RocksDB |
| `execution` | Chạy một việc có giới hạn thời gian và số lần đọc, dừng giữa chừng được. Truy vấn và thuật toán cùng dùng |
| `cluster` | Nhiều máy chủ giữ cùng một dữ liệu (mục 6) |
| `web` | Khuôn câu trả lời, cách báo lỗi, đẩy tin dần về trình duyệt |
| `shared` | Kiểu dùng chung không dính tới HTTP: lỗi, phân trang, đặt tên |

### Mười miền đã đủ chưa

Đủ cho những gì kế hoạch này nhận làm. Cách kiểm tra là lấy từng chức năng của HugeGraph rồi hỏi nó thuộc miền nào:

| Phần của HugeGraph | Kết quả đối chiếu |
|---|---|
| Máy chủ, 192 điểm cuối API | 191 điểm cuối có miền. Điểm còn lại là Arthas, bỏ ra có chủ ý |
| Giao diện Hubble | Mọi lời gọi API mà các màn hình dùng đều có miền |
| Loader, 5 loại nguồn dữ liệu | `ingest` |
| Tools, 26 lệnh | 22 lệnh có miền. Bốn lệnh cài đặt và bật tắt máy chủ thì không cần |
| Computer và Vermeer | `algorithm` |
| HugeGraph-AI | `ai`, trừ các phần ghi ở "Chưa đưa vào kế hoạch" trong [DAC-TA.md](DAC-TA.md) |

Một chức năng chỉ cần thêm miền mới khi nó có **dữ liệu riêng và luật riêng**. Không thì nó vào miền đang giữ dữ liệu đó. `ai` là một miền vì nó giữ tài liệu đã nạp, chỉ mục tìm theo nghĩa và cấu hình mô hình, những thứ không miền nào khác có.

### Miền nào được gọi miền nào

```
 operations
 ai
 algorithm     ingest
 query
 execution
 graphdata
 schema    task
 catalog
 auth
 cluster
```

Miền ở dòng trên được gọi miền ở dòng dưới. Không gọi ngược lên, không gọi ngang. `store` chỉ mở cho `graphdata`, `catalog`, `operations` và `cluster`. `web` và `shared` thì ai cũng dùng được.

### Vì sao là một ứng dụng, không phải nhiều dịch vụ

Truy vấn phải nằm cùng chỗ với RocksDB thì mới nhanh, vì một câu có thể đọc hàng trăm nghìn cạnh. Tách ra nhiều dịch vụ thì mỗi lần đọc thành một lần gọi qua mạng. Khi ranh giới đã rõ, sau này vẫn tách được những miền ít dính tới dữ liệu như `ingest` hay `auth`.

## 2. Các miền nói chuyện với nhau

Có hai cách chính:

- **Gọi service** của miền ở dưới, khi cần câu trả lời ngay.
- **Phát sự kiện** của Spring, khi miền ở trên phải làm gì đó theo. Miền phát không cần biết ai đang nghe.

Ngoài ra có hai chỗ miền dưới khai báo sẵn một interface để miền trên cắm vào, ghi ở mục 2 của [DAC-TA.md](DAC-TA.md).

Đọc tới một chỗ `publishEvent` thì tra bảng này để biết việc chạy tiếp ở đâu. Hàm nghe mang đúng tên sự kiện (CHU-20), nên tìm chữ `GraphDeleted(` là ra cả chỗ phát lẫn mọi chỗ nghe.

| Sự kiện | Ai phát | Ai nghe, để làm gì |
|---|---|---|
| `GraphCreated` | `catalog` | `schema` áp dụng mẫu cấu trúc đã chọn |
| `GraphCloned` | `catalog` | `schema` chép khai báo sang đồ thị mới; `catalog` chép biến của đồ thị |
| `GraphCleared` | `catalog` | `schema` xóa khai báo; `graphdata` ghi vào danh sách chờ gửi là đồ thị đã bị xóa trắng |
| `GraphReplaced` | `catalog` | `graphdata` ghi vào danh sách chờ gửi là cả đồ thị đã được thay |
| `GraphDeleted` | `catalog` | `task` dừng việc đang chạy; `ingest` bỏ việc nhập và thôi gửi ra Kafka; `ai` xóa tài liệu và đề xuất; `schema`, `query`, `operations` xóa phần của mình |
| `SpaceDeleted` | `catalog` | `ingest` xóa nguồn; `schema` xóa mẫu cấu trúc; `operations` xóa lịch sao lưu |
| `IndexAdded` | `schema` | `graphdata` dựng chỉ mục từ dữ liệu có sẵn |
| `IndexRemoved`, `LabelRemoved`, `OlapCleared` | `schema` | `graphdata` dọn dữ liệu tương ứng |
| `AccountDeleted` | `auth` | `query` xóa câu đã lưu và lịch sử của người đó; `task`, `ingest`, `ai` giữ lại những gì họ đã làm nhưng gỡ tên; `ingest` dừng việc nhập liên tục của họ |
| `ExternalSignIn` | `auth` | `operations` ghi vào nhật ký thao tác |
| `TaskSubmitted` | `task` | `task` đánh thức bộ chạy, **sau khi** giao dịch của bên gửi đã xong |
| `TaskCancelled` | `task` | `ingest` và `ai` ghi việc của mình là đã hủy |
| `TasksDeleted` | `task` | `algorithm` xóa kết quả đi kèm |
| `LeadershipTaken` | `cluster` | `catalog` quên những gì đang nhớ, vì máy chính trước có thể đã đổi, và tạo không gian mặc định nếu chưa có; `auth` tạo tài khoản quản trị nếu chưa có ai; `graphdata` đánh số ID tiếp từ chỗ máy kia và dọn nốt việc dở; `task` và phần nhập liên tục bắt đầu chạy; `operations` xóa file sao lưu viết dở |
| `LeadershipLost` | `cluster` | `task` và phần nhập liên tục dừng lại |

**Chạy lúc nào.** Mặc định là ngay lúc phát, trên cùng luồng và trong cùng giao dịch: bên nghe hỏng thì việc của bên phát cũng bị hủy (CHU-3). Tên hàm nói rõ lúc chạy: `onGraphDeleted` là chạy ngay như trên, `afterRunsDeleted` là chờ giao dịch xong rồi mới chạy (`@TransactionalEventListener`), dùng cho việc không rút lại được như xóa file.

**Sang luồng khác.** Tên luồng nằm trong mọi dòng nhật ký, nên nhìn tên là biết mã đang chạy ở đâu:

| Tên luồng | Ai gửi việc | Làm gì | Hỏng thì thấy ở đâu |
|---|---|---|---|
| `task-…` | `TaskService` ghi tác vụ vào SQL, `TaskRunner` lấy ra chạy | Mọi tác vụ nền | Màn Tác vụ, và nhật ký |
| `import-live-…` | `LiveImports` | Nhập liên tục từ Kafka | Lần chạy của việc nhập |
| `query-…` | `ExecutionService` | Câu truy vấn có giới hạn thời gian và bộ nhớ. Người gửi đứng chờ kết quả | Ném lại cho người gửi |
| `query-helper-…` | `ParallelExecutor` | Chia một câu nặng cho nhiều nhân | Ném lại cho người gửi |
| `algorithm-…` | `AlgorithmRun` | Chia một thuật toán cho nhiều nhân | Ném lại cho người gửi |
| `event-stream` | `EventStream` | Gửi dần câu trả lời của AI về trình duyệt | Tin cuối cùng của luồng, và nhật ký |
| `scheduling-…` | Các hàm `@Scheduled` | Dọn phần hết hạn, gửi thay đổi ra Kafka, xem lịch nhập và lịch sao lưu | Nhật ký |
| `ghi …` | `WriteBehind` | Ghi nhật ký thao tác và lịch sử truy vấn theo nhóm | Nhật ký |

Luồng làm việc cho một người (`query`, `event-stream`) mang theo người đó và mã của yêu cầu, qua `CurrentUser.carry`, nên nhật ký không bị đứt.

### Báo cho hệ thống khác

Ghi vào RocksDB rồi gửi Kafka là hai việc ở hai nơi, không chung một giao dịch được. Gửi trước thì có thể báo một việc không xảy ra; ghi trước rồi máy tắt thì mất tin. Cách giải là **Transactional Outbox**:

```
 một giao dịch RocksDB                            máy chính, mỗi nửa giây
┌───────────────────────────┐    ┌──────────────────────────────────────────────┐
│ đổi đỉnh, cạnh            │    │ đọc bảng CHANGE từ dòng cũ nhất              │
│ cất danh sách thay đổi    │ ─► │ gửi vào Kafka, chờ Kafka báo đã nhận đủ      │
│ vào bảng CHANGE           │    │ rồi mới xóa các dòng đó                      │
└───────────────────────────┘    └──────────────────────────────────────────────┘
```

- Mọi lần thêm, sửa, xóa đều đi qua một hàm duy nhất, `ElementRowWriter.replace`, nên không có đường nào đổi dữ liệu mà không có tin.
- Số thứ tự của dòng được lấy lúc giao dịch còn giữ khóa của mọi thứ nó đổi. Vì vậy hai lần đổi cùng một đỉnh luôn nằm đúng thứ tự.
- Trong cụm thì bảng `CHANGE` cũng được chép sang các máy, nên đổi máy chính không mất tin.
- Tắt ngang ngay sau khi gửi mà chưa kịp xóa, hoặc Kafka chỉ nhận được một phần của đợt, thì gửi lại cả đợt. Vì vậy bên nhận có thể thấy một tin hai lần. Mỗi tin mang `sequence` (phần mở rộng có sẵn của CloudEvents) để bên nhận biết tin nào cũ hơn mà bỏ.

Đã thử với Kafka thật ngày 24/12/2026: tắt ngang Kafka, ghi tiếp 200 lần rồi bật lại thì phần chờ được gửi nốt sau 2,8 giây, đủ và không trùng. Bật gửi thì ghi chậm đi khoảng một phần tư (từ 87 xuống khoảng 61 đến 64 nghìn đỉnh mỗi giây khi ghi theo lô qua API).

Đã thử tiếp trong cụm ba máy: tắt ngang máy chính hai lần trong lúc 12 luồng đang ghi. Đồ thị có 4.791 đỉnh, Kafka có đúng 4.791 tin, không đỉnh nào thiếu tin, không tin nào thừa hay trùng.

### Quyền được kiểm ở đâu

Hai lớp, mỗi lớp một việc:

- **Cửa vào:** mỗi hàm trong controller mang một nhãn như `@Allow.GraphReader`, bên trong là `@PreAuthorize` của Spring Security. Thiếu nhãn thì kiểm thử báo lỗi.
- **Lúc đọc ghi:** `graphdata` hỏi `auth` xem người này được thấy và được ghi những loại nào, rồi lọc ngay ở chỗ đọc đỉnh và cạnh. Gremlin, Cypher và thuật toán đều đi qua chỗ đó nên không cần tự kiểm.

Việc chạy nền mang theo tên người tạo, và hỏi lại quyền lúc chạy.

### Ba cách chứng minh mình là ai

| Cách | Dành cho | Giữ ở đâu |
|---|---|---|
| Mật khẩu, hoặc tài khoản công ty qua OpenID Connect | Người mở trình duyệt | Phiên trên máy chủ, trình duyệt chỉ cầm mã phiên trong cookie |
| API token `gp_…` | Chương trình, do người dùng tự tạo | Bản băm trong bảng SQL, thu hồi được ngay |
| JWT của công ty | Chương trình đã có sẵn danh tính ở công ty | Không giữ gì; mỗi lần gọi thì kiểm chữ ký bằng khóa công khai của máy chủ danh tính |

Trình duyệt dùng phiên chứ không dùng JWT, vì phiên thu hồi được ngay (AUT-12) và mã của trang web không đọc được cookie. JWT chỉ dùng cho chương trình gọi API, nơi nó hợp nhất.

### Xóa đồ thị và quyền

`auth` nằm dưới cùng nên không nghe sự kiện của miền nào. Khi xóa đồ thị, `catalog` gọi thẳng `auth` để thu hồi các quyền đã cấp trên đồ thị đó. Thiếu bước này thì đồ thị mới trùng tên sẽ nhận luôn quyền cũ.

Ví dụ tạo đồ thị theo mẫu schema. `catalog` không hề biết tới `schema` (mã rút gọn):

```java
// Miền catalog, thư mục graph
@Service
class GraphService implements GraphCatalog {
    private final GraphRepository graphs;
    private final ApplicationEventPublisher events;

    @Transactional
    public Graph create(String space, String name, String template) {
        Graph graph = graphs.save(new Graph(null, space, name));
        events.publishEvent(new GraphCreated(graph, template));
        return graph;
    }
}

// Miền schema, thư mục application
@Service
class SchemaService implements SchemaCatalog {
    @EventListener
    void applyTemplate(GraphCreated event) { /* đọc mẫu rồi lưu các khai báo */ }
}
```

Cả hai chạy trong cùng một giao dịch, nên mẫu sai thì đồ thị cũng không được tạo. Mình đã chạy thử một bản nhỏ của cách này trên Spring Boot 4.2.1 và Java 25, đúng như vậy.

## 3. Spring Boot dùng vào việc gì

| Phần của Spring | Dùng để | Ở miền |
|---|---|---|
| Spring Boot | Khởi động, cấu hình, đóng gói thành một file `.jar` | tất cả |
| Spring MVC | REST API cho giao diện, trả luôn các file giao diện | tất cả |
| Validation | Kiểm tra dữ liệu gửi lên | tất cả |
| Spring Data JDBC | Đọc ghi các bảng SQL: tài khoản, đồ thị, schema, tác vụ, lịch sử | mọi miền có bảng SQL |
| `@Transactional` | Lưu được hết hoặc không được gì, xuyên qua nhiều miền | mọi miền có bảng SQL |
| Flyway | Tạo và nâng cấp bảng SQL | mọi miền có bảng SQL |
| Sự kiện của Spring | Nối các miền mà không phải gọi ngược | `auth`, `catalog`, `schema`, `graphdata`, `task`, `ingest`, `ai`, `cluster` |
| Spring Modulith | Tự kiểm tra ranh giới miền khi chạy kiểm thử | tất cả |
| Spring Security | Đăng nhập, phiên, kiểm tra quyền bằng `@PreAuthorize` | `auth` |
| Spring Security OAuth2 Client, Resource Server | Đăng nhập bằng tài khoản công ty (OpenID Connect), nhận JWT khi chương trình khác gọi API | `auth` |
| Spring Session, Spring Data Redis | Giữ phiên đăng nhập ở Redis khi chạy nhiều máy, để đổi máy chính không ai bị đăng xuất. Chạy một máy thì không cần Redis | `cluster` |
| `TaskExecutor`, `@Scheduled` | Chạy nền, chạy theo lịch | `task`, `ingest`, `operations` |
| Actuator, Micrometer | Số liệu theo dõi máy chủ | `operations` |
| Spring AI | Gọi mô hình AI, đổi chữ thành vector, máy chủ MCP | `ai` |
| Spring for Apache Kafka | Gửi thay đổi của đồ thị ra Kafka | `ingest` |
| springdoc-openapi | Sinh tài liệu API từ chính các controller | `operations` |
| Spring Boot Test | Kiểm thử với RocksDB và H2 thật | tất cả |

**Chỗ không dùng Spring:** phần đổi dữ liệu thành byte, phần đọc ghi RocksDB và vòng lặp bên trong thuật toán. Chúng chạy hàng triệu lần mỗi giây nên viết bằng Java thuần. Spring vẫn tạo và cấu hình chúng: `GraphStores` trong `store` hiện đã là một `@Component`, còn cấu hình thì đọc bằng `@ConfigurationProperties`.

**Hai chỗ không dùng đồ có sẵn của Spring**, cả hai ở phần nhập dữ liệu của miền `ingest`:

- **Spring Batch** cất chỗ đang đọc trong bảng SQL, còn dữ liệu thì nằm ở RocksDB. Hai nơi không chung một giao dịch được, nên tắt máy đúng lúc là có đợt bị ghi hai lần hoặc bị mất. Bản này cất chỗ đang đọc ngay trong đồ thị, cùng giao dịch với dữ liệu. Spring Batch cũng có hàng đợi việc của riêng nó, trùng với miền `task`.
- **Spring for Apache Kafka** chỉ dùng cho chiều **gửi**. Chiều **đọc** thì gọi thẳng thư viện của Kafka: phần đọc của Spring hợp với những topic biết trước lúc viết mã, còn ở đây người dùng khai báo topic trên giao diện. Vì cùng lý do trên, chỗ đang đọc cũng nằm trong đồ thị chứ không nằm ở Kafka.

**Spring AI cũng chỉ dùng một phần**, ở miền `ai`:

- **Dùng:** `ChatModel` và `EmbeddingModel` để gọi Claude, OpenAI và Ollama bằng cùng một cách; `BeanOutputConverter` để nhận câu trả lời theo đúng mẫu; `@McpTool` cho máy chủ MCP.
- **Không dùng `ChatClient`:** thư viện của nó kéo theo bản ANTLR mới hơn bản mà bộ máy Gremlin cần, và làm Gremlin hỏng. `ChatModel` ở tầng dưới đủ dùng.
- **Không dùng `VectorStore`:** các kho vector có sẵn cần thêm một máy chủ nữa. Ở đây tài liệu nằm trong bảng SQL, còn tìm theo từ và theo nghĩa thì Lucene, vốn đã có trong dự án, làm được cả hai.

Các thư viện ngoài Spring: RocksDB (lưu trữ), Apache TinkerPop (bộ máy Gremlin; Cypher thì tự viết), Kafka Clients (đọc Kafka), Apache Ratis (nhật ký chung của nhiều máy chủ), Lucene (tách từ, để gõ "nguyen" ra "Nguyễn"; tìm trong tài liệu), PDFBox (đọc PDF), FastExcel (đọc Excel), H2 hoặc PostgreSQL (các bảng SQL).

## 4. Kiến trúc source

### Tên kiến trúc

**Modular Monolith, chia module theo Domain-Driven Design (DDD).** Tiếng Việt là kiến trúc nguyên khối chia module. Nói gọn thì chỉ cần *Modular Monolith*.

Đó là tên của cả hệ thống. Từng phần bên trong cũng có tên riêng, dùng khi bị hỏi sâu hơn:

| Câu hỏi | Tên | Trong source này |
|---|---|---|
| Cả hệ thống là kiểu gì? | **Modular Monolith** | Một ứng dụng Spring Boot, gồm mười module nghiệp vụ và năm module kỹ thuật |
| Chia module theo gì? | **Bounded Context** trong DDD | Mỗi miền nghiệp vụ là một module |
| Xếp thư mục thế nào? | **Package by Feature** ở ngoài, **Layered** ở trong | Mỗi module là một package. Bên trong module nào cũng là `web`, `application`, `domain`, `persistence`; xem "Một bộ thư mục cho mọi miền" bên dưới |
| Module này thấy gì của module kia? | **Published Interface**, trong Spring Modulith gọi là **Named Interface** | Ba thư mục `api`, `model`, `event`. Phần còn lại là phần riêng |
| Vì sao miền dưới chạy được mã của miền trên mà không gọi ngược? | **Dependency Inversion** | `TaskHandler` trong `task.api`, `GraphDetail` trong `catalog.api`, `ChangeLog` trong `store.log`: miền dưới khai báo interface, miền trên thực hiện |
| Bên trong một module? | **Layered Architecture** | Bốn lớp: `web` (Controller), `application` (Service), `domain` (luật), `persistence` (Repository) |
| Nhiều máy chủ giữ dữ liệu giống nhau bằng cách nào? | **Replicated State Machine** trên **Raft** | Apache Ratis lo bầu cử và nhật ký, mục 6 |
| Các module báo cho nhau thế nào? | **Domain Event** | `GraphCreated` và các sự kiện ở mục 2 |
| Báo cho hệ thống khác thế nào mà không mất tin? | **Transactional Outbox**, tin theo chuẩn **CloudEvents** | `OutboxService` trong `graphdata`, `ChangeSender` trong `ingest`, xem ngay dưới bảng sự kiện ở mục 2 |
| Giữ ranh giới bằng gì? | **Spring Modulith** | Một kiểm thử đọc toàn bộ mã và báo chỗ gọi sai |
| Câu Cypher được làm nhanh nhất bằng cách nào? | **Cost-Based Optimizer** | `query.cypher.plan`: so các thứ tự làm bằng số đỉnh, số cạnh và chỉ mục đang có |
| Nhật ký và lịch sử ghi thế nào mà không làm chậm câu trả lời? | **Write-Behind** | `shared.runtime.WriteBehind`: gom lại, ghi theo nhóm ở nền |
| Một yêu cầu hỏi quyền nhiều lần thì sao? | **Identity Map** trong phạm vi một yêu cầu | `web.api.RequestCache`: hỏi SQL đúng một lần rồi nhớ tới hết yêu cầu |

### Cách trình bày

> Hệ thống được thiết kế theo kiến trúc Modular Monolith: chạy như một ứng dụng Spring Boot duy nhất, nhưng bên trong chia thành mười module theo nghiệp vụ. Ranh giới của các module xác định theo Domain-Driven Design. Mỗi module công khai một hợp đồng gồm các interface, kiểu dữ liệu và sự kiện; module khác chỉ thấy đúng phần đó. Spring Modulith và ArchUnit kiểm tra luật này mỗi lần chạy kiểm thử. Bên trong mỗi module chia bốn lớp giống hệt nhau: Controller, Service, luật nghiệp vụ, Repository.

Ba câu dễ bị hỏi:

- **Khác gì monolith thường?** Monolith thường thì chỗ nào cũng gọi được chỗ nào. Ở đây mỗi module chỉ thấy phần công khai của module khác. Gọi sai thì kiểm thử báo lỗi.
- **Có phải DDD đầy đủ không?** Không. Bản này dùng phần chia miền và vạch ranh giới (Strategic Design), cùng với Domain Event. Các mẫu chi tiết hơn như Aggregate hay Factory chỉ dùng khi cần.
- **Có phải Event-Driven Architecture không?** Bên trong thì không: các module báo cho nhau bằng sự kiện của Spring, không qua Kafka. Với bên ngoài thì có hỗ trợ: đồ thị gửi được mỗi lần đổi dữ liệu ra Kafka, để hệ thống khác dựng kiến trúc hướng sự kiện trên đó.

Nếu bị hỏi sao không chọn kiểu khác, xem bảng "Các kiểu khác" bên dưới.

Nguồn để dẫn. Các câu trích đã đối chiếu với trang gốc ngày 23/12/2026:

| Ý | Nguồn |
|---|---|
| Modular Monolith là gì | [Shopify Engineering, 21/02/2019](https://shopify.engineering/deconstructing-monolith-designing-software-maximizes-developer-productivity): "A modular monolith is a system where all of the code powers a single application and there are strictly enforced boundaries between different domains." |
| Chia theo nghiệp vụ trước, trong mỗi module mới chia lớp | [Martin Fowler, 26/08/2015](https://martinfowler.com/bliki/PresentationDomainDataLayering.html): "once any of these layers gets too big you should split your top level into domain oriented modules which are internally layered" |
| Bounded Context | [Martin Fowler, 15/01/2014](https://martinfowler.com/bliki/BoundedContext.html): "Bounded Context is a central pattern in Domain-Driven Design." |
| Nên bắt đầu bằng một ứng dụng | [Martin Fowler, 03/06/2015](https://martinfowler.com/bliki/MonolithFirst.html): "Almost all the successful microservice stories have started with a monolith that got too big and was broken up" |
| Spring có thư viện chính thức cho cách này | [Spring Modulith](https://spring.io/projects/spring-modulith): "guides developers in finding and working with application modules driven by the domain" |

### Một bộ thư mục cho mọi miền

Mở miền nào ra cũng gặp cùng những thư mục này, và mỗi loại lớp chỉ có một chỗ để nằm. Biết một miền là tìm được đường trong chín miền còn lại.

| Thư mục | Chứa gì | Miền khác dùng được |
|---|---|---|
| `api` | Hợp đồng Java: nhờ miền này làm được những việc gì. **Không phải** địa chỉ REST, và không chứa dữ liệu | Có |
| `model` | Dữ liệu trao qua lại với miền khác, kể cả kết quả của những hàm ở `api` | Có |
| `event` | Sự kiện miền này phát ra | Có |
| `web` | Controller và các mẫu yêu cầu, trả lời. Chỉ đổi HTTP rồi gọi service | Không |
| `application` | Service: từng việc người dùng làm được. Giao dịch, khóa, quyền và sự kiện nằm ở đây | Không |
| `domain` | Luật nghiệp vụ, chỉ là Java: không Spring, HTTP hay SQL | Không |
| `persistence` | Đọc ghi bảng SQL, và điều kiện tìm đã viết sẵn cho câu SQL | Không |
| `integration` | Gọi ra thư viện hoặc dịch vụ bên ngoài | Không |

Một yêu cầu luôn đi theo một chiều:

```
HTTP ─► web ─► application ─► domain          tính và kiểm tra
                    │
                    ├───────► persistence     bảng SQL
                    ├───────► integration     dịch vụ bên ngoài
                    └───────► api của miền khác
```

Không tạo thư mục rỗng cho đủ bộ: `algorithm` không có bảng SQL nên không có `persistence`.

**Bộ máy thì xếp theo bước xử lý.** Có những phần không phải là "nhận yêu cầu, kiểm tra, lưu bảng": chạy một câu Cypher, tính PageRank, xếp một đỉnh thành byte. Phần đó nằm trong thư mục riêng, đặt tên theo bước, và là Java thuần. Danh sách đầy đủ, `ModuleTest` không cho thêm thư mục nào ngoài bảng này:

| Miền | Thư mục bộ máy | Làm gì |
|---|---|---|
| `graphdata` | `session` `read` `write` `index` `storage` `olap` `outbox` `maintenance` | Đọc ghi đỉnh, cạnh và các dòng phụ của chúng |
| `query` | `cypher` `gremlin` `search` | Hai ngôn ngữ truy vấn, và tìm theo mẫu điền sẵn |
| `algorithm` | `olap` `oltp` `similar` | Thuật toán cả đồ thị, thuật toán quanh một đỉnh, tìm đỉnh giống nhau |
| `ingest` | `connector` `format` `load` | Nối tới nguồn, hiểu từng kiểu file, chép dòng thành đỉnh và cạnh |
| `ai` | `mcp` | Cho trợ lý AI bên ngoài dùng đồ thị |
| `schema` | `script` | Đọc và viết cấu trúc dạng câu lệnh |
| `catalog` | `storage` `version` | Hai hợp đồng hẹp, chỉ mở cho miền thật sự cần |
| `auth` | `security` | Gắn phần đăng nhập vào Spring Security |

**`ai`, `ingest` và `operations` chia theo chức năng trước**, vì mỗi miền gồm nhiều việc không dính gì tới nhau: trong `operations`, phần sao lưu không gọi một lớp nào của phần nhật ký hay phần theo dõi máy chủ. Bên trong mỗi chức năng lại là đúng bộ thư mục ở trên. Thứ mà vài chức năng dùng chung thì nằm ở `web` hoặc `application` ngay dưới miền.

### Cây thư mục

```
graph-server/src/main/java/vn/graphplatform/
├── GraphPlatformApplication.java
├── auth/  catalog/  schema/  task/                       mười miền nghiệp vụ
├── graphdata/  query/  algorithm/
├── ingest/  ai/  operations/
├── execution/                  phần kỹ thuật: chạy có giới hạn
├── cluster/                    phần kỹ thuật: nhiều máy chủ
├── store/                      phần kỹ thuật: RocksDB
└── web/  shared/               phần kỹ thuật: đồ dùng chung
```

Một miền thường, ví dụ `auth`:

```
auth/
├── package-info.java           miền được gọi những miền nào, mỗi thư mục làm gì, đọc mã bắt đầu từ đâu
├── api/                        CurrentUser, PermissionService, SpaceRoleService, Allow
├── model/                      Access, Grant, SpaceAccess
├── event/                      AccountDeleted, ExternalSignIn
│
├── web/                        AccountController, LoginController, RoleController…
├── application/                AccountService, LoginService, MemberService, PermissionEvaluator…
├── domain/                     Account, Role, Member, ApiToken…
├── persistence/                AccountRepository, RoleRepository…
├── integration/                CompanyLogin: hỏi máy chủ đăng nhập của công ty
└── security/                   AccessFilter, SecurityConfig: gắn vào Spring Security
```

Một miền chia theo chức năng trước, ví dụ `ingest`:

```
ingest/
├── datasource/                 nguồn dữ liệu và file tải lên
│   ├── web/  application/  domain/  persistence/
├── job/                        việc nhập: khai báo, chạy, chạy liên tục
│   ├── web/  application/  domain/  persistence/
├── relational/                 dựng đồ thị từ cơ sở dữ liệu hoặc từ một bộ file
│   ├── web/  application/  domain/
├── sample/  export/  publish/  dữ liệu mẫu; tải đồ thị về; gửi thay đổi ra Kafka
│
├── web/                        dạng trả lời dùng chung: tải file CSV, xem một dòng của nguồn
└── connector/  format/  load/  bộ máy: nối tới nguồn, đọc từng kiểu file, chép vào đồ thị
```

`datasource` giữ lời khai báo của người dùng ("file này, mật khẩu này"), còn `connector` là mã thật sự nối tới từng loại nguồn.

`operations` cũng vậy:

```
operations/
├── audit/                      nhật ký ai đã làm gì
│   ├── web/  application/  domain/  persistence/
├── backup/                     sao lưu, khôi phục, lịch sao lưu, dọn kho
│   ├── web/  application/  domain/  persistence/
├── monitor/                    máy chủ khỏe hay yếu, đang chạy những gì
│   ├── web/  application/
└── web/  application/          tài liệu API, việc làm quanh mọi yêu cầu; tên hiển thị
```

Một miền có bộ máy lớn, ví dụ `graphdata`:

```
graphdata/
├── api/  model/                GraphDataService, GraphReadSession, GraphWriteSession; Vertex, Edge, Condition…
├── web/                        VertexController, EdgeController, StatisticsController và các mẫu yêu cầu, trả lời
├── application/                VertexService, EdgeService, GraphStatistics, GraphFileImport, ResultStore
│
├── session/                    mở phiên đọc, phiên ghi. ReadSession và WriteSession chỉ là mặt tiền (Facade)
├── read/                       VertexReader, EdgeReader, AdjacencyReader, LabelReader, CursorPagination
│                               ElementVisibility: ai được thấy gì; ElementMatcher: có khớp điều kiện không
├── write/                      VertexWriter, EdgeWriter, PropertyMerger, PropertyValidator, EndpointValidator,
│                               ExpirationPolicy; ElementRowWriter: chỗ duy nhất đổi dòng trong kho
├── index/                      IndexPlanner chọn, IndexLookup đi theo, IndexMaintainer giữ cho khớp,
│                               UniqueConstraintChecker canh giá trị trùng
├── storage/                    ElementCodec, ElementRows: xếp đỉnh, cạnh thành byte
├── outbox/                     ChangeRecorder, OutboxEntry, OutboxService
├── maintenance/                mỗi việc nền một lớp: IndexBuildJob, LabelCleanupJob, ExpirationSweeper…
└── olap/                       coi kết quả thuật toán như thuộc tính của đỉnh
```

Bộ máy Cypher xếp đúng theo đường đi của một câu truy vấn:

```
query/cypher/
├── syntax/                     chữ người dùng gõ ─► cây cú pháp
├── check/                      biến có khai báo chưa, hàm có thật không
├── plan/                       chọn thứ tự làm rẻ nhất
├── match/                      đi tìm các mẫu (a)-[r]->(b) trong đồ thị
├── eval/  value/               tính biểu thức; so sánh và đổi kiểu giá trị
├── operator/                   gộp nhóm, sắp xếp, cắt trang
├── run/                        ghép các bước lại và chạy, một hoặc nhiều nhân
└── profile/                    số liệu cho EXPLAIN và PROFILE
```

### Đọc mã thì bắt đầu từ đâu

Mở `package-info.java` của miền. File đó có ba thứ: miền này để làm gì, mỗi thư mục chứa gì, và **một việc tiêu biểu đi qua những lớp nào theo đúng thứ tự**, kèm tên bài thử chạy hết đường đó. Đặt điểm dừng ở lớp đầu tiên rồi chạy bài thử ấy là nhìn thấy cả đường đi.

### Chia thư mục trong một miền

Tám quy tắc:

1. **Thư mục gốc của miền** chỉ có `package-info.java`. Lớp Java nằm trong thư mục chỉ rõ trách nhiệm của nó, kể cả ở `store` và `shared`.
2. **Miền khác chỉ gọi phần công khai đã khai báo** (CHU-2). Các hợp đồng nghiệp vụ thường nằm trong `api`, `model` và `event`. Xem các nhóm `@NamedInterface` của miền cung cấp và danh sách `allowedDependencies` bên gọi.
3. **Hợp đồng không gọi vào phần thực hiện** (CHU-11). Nhờ vậy đọc hợp đồng là đủ hiểu miền làm được gì, và đổi bên trong không ảnh hưởng ai.
4. **Miền nào cũng dùng đúng bộ thư mục chung** (CHU-16), và **mỗi loại lớp nằm đúng chỗ của nó** (CHU-17).
5. **Luật nghiệp vụ và phần lõi đọc ghi chỉ là Java** (CHU-13), nên kiểm thử được mà không cần bật Spring.
6. **Các thư mục con không gọi vòng lẫn nhau** (CHU-7).
7. **Quá 15 file trong một thư mục thì phải nhìn lại** (CHU-8). Hoặc thư mục đang ôm hai việc thì tách ra, hoặc các lớp thật sự cần ở chung (như dùng `sealed`) thì ghi lý do vào `ModuleTest`. Không cắt đôi chỉ để đủ số.
8. **Bài thử xếp giống mã.** Bài thử của `ingest/job` nằm trong `ingest/job` bên `src/test`.

Quy tắc 2 lấy từ tài liệu Spring Modulith 2.2.0, đọc ngày 24/12/2026, mục [Application Modules](https://docs.spring.io/spring-modulith/reference/fundamentals.html): "Code within those must not be referred to from other modules" và "In case you would like to expose additional packages to other modules, you need to use named interfaces". Con số 15 là do dự án tự đặt.

### Khi nào thì tạo interface

Hai trường hợp, ngoài ra thì gọi thẳng lớp:

- **Miền khác cần gọi.** Interface nằm trong `api`, chỉ có những hàm miền khác thật sự dùng. Tên theo nghiệp vụ (`GraphCatalog`), còn lớp bên trong giữ tên thường (`GraphService`).
- **Có từ hai cách làm trở lên**, như `Cluster` (một máy hoặc nhiều máy), `QueryEngine` (Gremlin, Cypher).

Service chỉ dùng trong miền, như `SavedQueryService`, không có interface.

**Hợp đồng chia theo người dùng nó** (Interface Segregation). `GraphService` là một lớp, nhưng ra ngoài thành năm interface hẹp, để miền nào cũng chỉ thấy phần mình cần:

| Interface | Cho làm gì | Ai được dùng |
|---|---|---|
| `catalog.api.GraphCatalog` | Tìm và liệt kê đồ thị | Mọi miền ở trên |
| `catalog.api.GraphLifecycle` | Tạo, nhân bản, đổi tên, xóa | Mọi miền ở trên |
| `catalog.api.GraphSettings` | Đồ thị mặc định, hiện kết quả thuật toán, gửi thay đổi ra Kafka | Mọi miền ở trên |
| `catalog.storage.GraphStoreAccess` | Lấy kho RocksDB của đồ thị, thay kho khi khôi phục | Chỉ `graphdata`, `operations` |
| `catalog.version.GraphVersion` | Tăng số phiên bản khi khai báo đổi | Chỉ `schema`, `operations` |

### Hai người sửa cùng lúc

Đọc một dòng SQL, quyết định, rồi ghi lại: giữa lúc đọc và lúc ghi, người khác có thể đã đổi dòng đó. Có hai cách hỏng, cả hai đều đã tái hiện được bằng kiểm thử trước khi sửa:

- **Quyết định theo bản cũ.** Người A mở một việc nhập đang chạy suốt, người B đổi nó thành chạy tay, A bấm chạy thì máy chủ vẫn bật chế độ chạy suốt.
- **Ghi đè mất phần của người khác.** Quản trị khóa một tài khoản đúng lúc người đó đổi mật khẩu, thì lần ghi mật khẩu mở khóa lại tài khoản.

Cách làm chung là **Pessimistic Lock** (CHU-14): hàm sửa chỉ nhận số hiệu, giữ dòng bằng `select … for update`, rồi chỉ dùng bản vừa đọc được.

```java
@Transactional
public ImportRun start(Graph graph, long id, boolean resume) {
    ImportJob job = imports.hold(graph, id);   // từ đây tới hết giao dịch không ai đổi được dòng này
    …
}
```

Nhận số hiệu thay vì cả đối tượng là có chủ ý: bên gọi không có cách nào đưa nhầm bản cũ vào. Áp dụng cho việc nhập, nguồn dữ liệu, tài khoản, lịch sao lưu và không gian.

**Lịch chạy** (CHU-15) cũng theo cách đó: giữ dòng, xem còn tới hạn không, hẹn lần sau, tạo tác vụ, tất cả trong một giao dịch. Trước đây hẹn lần sau xong mới tạo tác vụ, nên máy chủ sập ở giữa là mất một lần chạy mà không ai biết.

### Báo lỗi

Miền nghiệp vụ ném `DomainException` kèm một `ErrorCode`: sai dữ liệu, chưa đăng nhập, không có quyền, không thấy, trùng, đang bận, dịch vụ ngoài hỏng, chưa sẵn sàng. Mã này chỉ nói lỗi **thuộc loại nào**, không nói gì tới HTTP. Nơi trả lời tự đổi: REST đổi ra mã HTTP ở đúng một chỗ (`web.api.ErrorStatus`), tác vụ nền ghi thành lý do hỏng, máy chủ MCP trả thành lỗi của công cụ. Lỗi do `store` ném ra cũng mang `ErrorCode` qua interface `CodedError`, nên `store` không cần biết miền nào ở trên.

### Lần theo một yêu cầu trong nhật ký

Mỗi yêu cầu HTTP có một mã. Mọi dòng nhật ký của nó, ở miền nào và luồng nào, đều mở đầu bằng mã đó và tên người đang đăng nhập (CHU-19):

```
[d3845ec8 admin] v.g.task.application.TaskService : Thêm tác vụ 1 (algorithm) cho đồ thị 1
[task-1 ]        v.g.task.application.TaskRunner  : Tác vụ 1 kết thúc sau 111 ms
```

| Việc | Dấu ở đầu dòng |
|---|---|
| Yêu cầu HTTP | Mã 8 ký tự, trả về trong header `X-Request-Id`. Bên gọi tự đặt mã cũng được |
| Tác vụ nền | `task-<số>`, đúng số hiện trên màn Tác vụ |
| Nhập liên tục | `import-<số>` |

Lỗi ngoài dự tính báo cho người dùng: "Máy chủ gặp lỗi, xem chi tiết trong nhật ký với mã d3845ec8". Tìm mã đó là ra vết lỗi. Trong cụm nhiều máy, máy phụ chuyển yêu cầu đi thì gửi kèm mã.

Muốn thấy từng yêu cầu đi vào thì bật `logging.level.vn.graphplatform.web=debug`. Dòng đó chỉ có dạng của địa chỉ (`/graphs/{graph}/vertices/{id}`), không có ID hay giá trị (CHU-6). Làm bằng MDC của SLF4J, trong `shared.runtime.LogTrace` và `web.config.RequestTraceFilter`.

### Tìm lớp trong `store` và `shared`

Trong `store/engine`, `GraphStores` mở kho, `GraphStore` giữ khóa khi đọc, ghi và đóng kho. `Replica` nhận thay đổi từ các máy khác. Cấu hình bộ nhớ ở `config`, tên bảng ở `model/Table`, định dạng dữ liệu ở `bytes`, nhật ký ở `log` và các ngoại lệ ở `error`.

Trong `store/session`, `StoreSessions` mở ảnh chụp hoặc giao dịch, xử lý xung đột và phát lại nhật ký. `StoreReader` cùng hai lớp kế thừa nằm trong một gói để giữ quy tắc `sealed`. Các miền khác chỉ thấy ba kiểu của nhóm `store::session` gồm `StoreReader`, `StoreTransaction` và `KeyRangeScan`. Phương thức chốt giao dịch vẫn chỉ gọi được trong gói.

Trong `shared`, tìm `Page` và `Paging` ở `paging`, kiểm tra tên và tách từ ở `text`, lập lịch và ghi log ở `runtime`, mã hóa bí mật ở `security` và các loại lỗi dùng chung ở `error`. Miền `store` chỉ dùng `shared::error`.

### Chỗ cố ý làm khác bản đề xuất

| Đề xuất | Đang làm | Vì sao |
|---|---|---|
| `ErrorCode` có một mã cho từng trường hợp (`GRAPH_NOT_FOUND`, `DUPLICATE_VERTEX`…), và lớp `ValidationException` | Tám mã theo loại lỗi, một lớp `DomainException` | Nơi trả lời chỉ cần biết loại lỗi. Trường hợp cụ thể đã nằm trong câu báo lỗi; thêm mã cho từng trường hợp thì thành một danh sách dài mà không ai đọc |
| `GraphStatistics` trong `graphdata.api` | Trong `graphdata.application` | Chưa miền nào khác gọi. Khi nào cần thì mới đưa ra `api` |
| `ElementMapper` trong `graphdata.web` | `GraphJson` trong `graphdata.model` | `query`, `algorithm` và `ai` cũng cần đúng cách viết đó |
| `store` chia chín thư mục | Bảy thư mục theo trách nhiệm | Giữ các lớp đọc và giao dịch trong cùng gói `session` để bảo vệ thao tác chốt |

### Các kiểu khác

| Kiểu | Vì sao không chọn |
|---|---|
| **Package by Layer**: ngoài cùng là `controller/`, `service/`, `repository/` | Một tính năng nằm rải ở ba, bốn thư mục. Mọi service đều phải `public` nên không giữ được ranh giới miền |
| **Hexagonal**, **Clean Architecture** | Mỗi miền thêm port, adapter và lớp chuyển đổi, nhiều file cho cùng một việc. Hợp khi hay phải thay công nghệ bên dưới. Ở đây chỉ mượn ý "phụ thuộc vào hợp đồng" ở ranh giới giữa các miền |
| **Microservices** | Mỗi lần đọc thành một lần gọi qua mạng, lại phải vận hành nhiều ứng dụng |

### Bốn lớp của một chức năng

| Lớp | Việc |
|---|---|
| Controller | Nhận yêu cầu HTTP, đổi sang kiểu Java, ghi rõ ai được gọi, đổi kết quả thành JSON |
| Service | Một hàm cho mỗi việc người dùng làm được. Mở giao dịch, giữ khóa, gọi luật, lưu, phát sự kiện |
| Luật (`domain`) | Tính và kiểm tra, chỉ là Java |
| Repository | Đọc ghi bảng SQL |

Dữ liệu là các `record`. Không thêm lớp trung gian nào khác. Riêng `graphdata` không có Repository mà gọi `store`, còn `algorithm` không có dữ liệu riêng nên không cần cả hai.

### Giữ ranh giới bằng gì

Mỗi miền ghi rõ mình được gọi những miền nào. Các kiểm thử trong `ModuleTest` đọc toàn bộ mã và báo chỗ sai:

| Kiểm thử | Báo lỗi khi |
|---|---|
| CHU-2 | Gọi miền chưa khai báo, gọi vòng giữa các miền, hoặc đụng vào phần riêng của miền khác |
| CHU-7 | Các thư mục con trong một miền gọi vòng lẫn nhau |
| CHU-8 | Có thư mục quá 15 file mà chưa ghi lý do trong `CROWDED_FOR_A_REASON` |
| CHU-11 | `api`, `model` hoặc `event` gọi vào phần thực hiện |
| CHU-12 | Controller dùng thẳng repository, SQL (`DataSource`, `JdbcTemplate`), RocksDB hoặc kho của đồ thị. Tầng `web` dùng lớp của tầng `persistence`. Controller gọi controller |
| CHU-13 | Luật trong `domain`, hoặc phần lõi đọc ghi của `graphdata`, gọi tới Spring, HTTP, SQL hay các lớp bên ngoài nó, kể cả gọi vòng qua lớp khác. `domain` hoặc `model` dùng kiểu khai báo bên trong một dịch vụ. Bộ máy của `ingest` dùng lớp HTTP |
| CHU-16 | Một miền có thư mục ngoài bộ chung và ngoài danh sách bộ máy, hoặc chia nhỏ thêm bên trong `web`, `application`… |
| CHU-17 | Controller nằm ngoài `web`, `@Service` hoặc `@Transactional` nằm ngoài `application`, Repository nằm ngoài `persistence`, `record` hoặc `enum` nằm trong `api` |
| CHU-18 | Controller đưa cho service một đoạn lambda để chạy hộ, thay vì gọi một hàm có tên |
| CHU-20 | Hàm nghe sự kiện không mang tên sự kiện, hoặc tên không nói đúng lúc nó chạy |

```java
@ApplicationModule(allowedDependencies = {"schema::api", "schema::event", "schema::model", "catalog::api", "store"})   // rút gọn
package vn.graphplatform.graphdata;
```

**Cái giá của việc chia nhỏ:** Java không có mức "chỉ trong miền này thấy", nên lớp ở thư mục con nào mà thư mục khác trong miền cần thì phải khai báo `public`. Hiện có 419 lớp `public` trong 638 file. Trình biên dịch không chặn được việc miền khác dùng chúng; CHU-2 chặn. Những hàm mà gọi sai là hỏng dữ liệu, như hàm ghi thẳng một dòng vào RocksDB, vẫn không `public`.

### Dựng đồ thị từ dữ liệu có bảng

Nguồn là cơ sở dữ liệu quan hệ hoặc một bộ file Excel, CSV. Hai đường đi chung một lõi, trong `ingest.relational`:

```
 cơ sở dữ liệu ─► đọc khóa chính, khóa ngoại ─┐
                                              ├─► GraphPlanner ─► người dùng ─► PlanWriter ─► GraphBuilder
 bộ file ───────► FileTables: tìm cột khớp ───┘     đề xuất        xem, sửa      viết cấu trúc   tạo nguồn, việc nhập, chạy
```

`GraphPlanner` chỉ là Java: vào là danh sách bảng, ra là một phương án. Nhờ vậy kiểm thử được bằng hàng trăm cơ sở dữ liệu sinh ngẫu nhiên. Phương án không tự ghi gì: nó thành cấu trúc và những việc nhập bình thường, nên chạy lại, đặt lịch, xem dòng hỏng đều dùng lại phần đã có.

### Công cụ canh chất lượng

`mvn verify` chạy hết những thứ dưới đây, thứ nào không đạt thì dừng:

| Công cụ | Canh gì |
|---|---|
| `javac -Xlint:all -Werror` | Cảnh báo của trình biên dịch là lỗi |
| JUnit, ArchUnit, Spring Modulith | Luật nghiệp vụ và ranh giới module |
| JaCoCo | Kiểm thử phải đi qua ít nhất 88% số dòng, 75% số nhánh |
| SpotBugs, FindSecBugs | Lỗi hay gặp và lỗ hổng bảo mật. Chỗ bỏ qua phải ghi lý do trong `spotbugs-exclude.xml` |
| CycloneDX | Danh sách thư viện đi kèm (SBOM) |
| Maven Enforcer | Đúng bản JDK, Maven |
| Spotless, palantir-java-format | Mọi file Java cùng một cách trình bày. Sửa bằng `mvn spotless:apply` |
| Checkstyle | Dòng không quá 120 cột, hàm không quá 50 dòng, file không quá 600 dòng, `if` luôn có ngoặc, không lồng `?:`, lambda lồng nhiều nhất hai tầng, lớp công khai phải có chú thích |

## 5. Tốc độ

Đo bằng `SpeedCheck` trong thư mục kiểm thử: mạng chuyển tiền giả có 100 nghìn người và 1 triệu giao dịch, cấu hình mặc định, bộ nhớ Java 2 GB, máy Ryzen 7 5700G (8 nhân, 16 luồng), ngày 25/12/2026. Cột "Trước" là lúc chưa tối ưu.

| Việc | Trước | Sau |
|---|---|---|
| Nhập đỉnh từ CSV, 2 chỉ mục | 27 nghìn dòng/giây | 88 nghìn |
| Nhập cạnh từ CSV | 17 nghìn dòng/giây | 91 nghìn |
| Đọc một đỉnh | 26 nghìn lần/giây | 354 nghìn |
| Đọc một đỉnh, 8 luồng | 118 nghìn lần/giây | 1,8 triệu |
| Đọc các cạnh của một đỉnh | 6,1 nghìn lần/giây | 28 nghìn |
| Lân cận 2 bước | 890 lần/giây | 1.883 |
| Đường ngắn nhất, tối đa 6 bước | 229 lần/giây | 503 |
| Tìm bằng chỉ mục, lấy 100 đỉnh | 1,1 nghìn lần/giây | 3,5 nghìn |
| Cypher đếm người ở cách 2 bước | 447 lần/giây | 1.358 |
| Cypher quét và gộp 100 nghìn đỉnh | 859 ms | 138 ms |
| Cypher nối nhóm rất đông với nhóm rất ít | 4.908 ms | 90 ms |
| Cypher đếm hết các cặp nối nhau | 1.715 ms | 298 ms |
| Thêm một đỉnh, chờ ổ đĩa, 32 luồng | 2,1 nghìn lần/giây | 5,3 nghìn |
| PageRank cả đồ thị | 1,5 giây | 1,2 đến 1,5 giây, coi như không đổi |

Các câu Cypher ở bảng này chạy trên một luồng. Chia cho nhiều nhân thì còn nhanh hơn, xem ngay bên dưới.

Mười bốn thuật toán toàn đồ thị khác trên cùng mạng này đều xong trong 1,1 đến 1,8 giây, chậm nhất là `leiden`.

Chỗ nghẽn và cách sửa:

| Nghẽn ở đâu | Đã làm gì |
|---|---|
| Lần đọc nào cũng hỏi SQL xem đồ thị đang dùng kho nào, chiếm 78% thời gian đọc một đỉnh | Nhớ dòng mới nhất trong bộ nhớ, và quên ngay khi có người bắt đầu đổi nó (CHU-9) |
| Bộ nhớ đệm cố định 256MB, đồ thị 1 triệu cạnh đã không vừa | Mặc định lấy một phần tám bộ nhớ máy |
| Nhập dữ liệu chỉ dùng một luồng | Mỗi đợt chia cho tối đa 8 luồng rồi **chốt hai pha** (Two-Phase Commit, có sẵn trong RocksDB). Vẫn là một giao dịch: máy tắt lúc nào cũng không thiếu và không ghi hai lần (CHU-10). Các dòng cùng sửa một đỉnh hoặc cạnh được gom về một luồng bằng thuật toán union-find |
| Thêm một cạnh phải khóa và đọc lại hai đỉnh ở hai đầu, đỉnh có nhiều cạnh thì đọc đi đọc lại | Trong một giao dịch, đỉnh nào đã giữ khóa rồi thì không khóa lại |
| Đọc đỉnh nào cũng giải mã hết thuộc tính | Chỉ giải mã khi có người xem tới |
| Quét cả một loại thì với mỗi khóa phải tìm lại nội dung | Hai bảng xếp cùng thứ tự nên cho hai con trỏ chạy song song |
| Câu Cypher làm theo đúng thứ tự người viết, có khi bắt đầu từ chỗ đông nhất | Ước tính số dòng của từng cách rồi chọn cách rẻ nhất (**Cost-Based Optimizer**) |
| Câu nào cũng chờ ghi lịch sử và nhật ký xuống SQL | Ghi theo nhóm ở nền (**Write-Behind**). Cái giá: máy chủ sập đột ngột thì mất vài dòng cuối |
| Một yêu cầu hỏi quyền nhiều lần; danh sách đồ thị thì mỗi đồ thị hỏi SQL một lượt (N+1) | Quyền hỏi một lần cho cả yêu cầu; danh sách lấy hết bằng vài câu. `RequestCostTest` đếm số câu SQL để lỗi này không quay lại |

Thêm lẻ từng đỉnh thì gần như toàn bộ thời gian là chờ ổ đĩa ghi xong (khoảng 3 ms), nên muốn nhanh hơn thì ghi theo lô.

### Một câu Cypher trên nhiều nhân

Cùng mạng 100 nghìn người và 1 triệu giao dịch, thời gian ở giữa của nhiều lần chạy. Cột "thêm 8 luồng" là mức mặc định trên máy này: 8 luồng giúp luồng chính.

| Câu | 1 luồng | Thêm 8 luồng |
|---|---|---|
| Quét và gộp 100 nghìn đỉnh | 150 ms | 40 ms |
| Nối nhóm rất đông với nhóm rất ít | 96 ms | 25 ms |
| Đếm hết các cặp nối nhau | 307 ms | 65 ms |
| Tổng tiền chuyển đi của từng tỉnh, qua 1 triệu cạnh | 4,2 giây | 0,8 giây |
| Mọi đường tiền đi 1 tới 4 bước từ một người | 773 ms | 279 ms |
| Xếp mọi người theo tuổi, lấy 20 | 193 ms | 45 ms |
| Đếm người ở cách 2 bước, câu nhỏ | 0,5 ms | 0,5 ms, không chia |

Cách này tên là **Morsel-Driven Parallelism**, cũng là tên cách làm của nhiều cơ sở dữ liệu phân tích. Phần dữ liệu đầu tiên của câu được cắt thành tối đa 128 khúc xếp theo thứ tự khóa. Luồng nào rảnh thì nhận khúc kế tiếp, làm trọn đoạn từ `MATCH` tới chỗ phải gom dòng, rồi luồng chính ghép kết quả lại đúng thứ tự khúc.

| Chỗ khó | Cách xử lý |
|---|---|
| Mạng thật luôn có vài đỉnh rất đông cạnh, luồng nào gặp phải thì các luồng khác ngồi chờ | Luồng đang làm khúc nặng nhả bớt nhánh cho luồng rảnh (**Work Sharing**), đỉnh đông quá thì cắt cả danh sách cạnh của nó |
| Kết quả phải y hệt khi chạy một luồng (QRY-14) | Ghép theo thứ tự khúc. Tổng số thập phân được cộng chính xác tuyệt đối rồi mới làm tròn một lần, nên cộng theo thứ tự nào cũng như nhau |
| Lỗi và giới hạn cũng phải y hệt | Khúc nào hỏng thì luồng chính tự làm lại từ đầu khúc đó, nên lỗi hiện ra đúng chỗ. Mọi luồng trừ chung một mức giới hạn đọc và bộ nhớ |
| Nhiều người cùng chạy câu nặng | Cả máy chủ dùng chung một nhóm luồng, nhiều nhất bằng số nhân. Hết luồng rảnh thì câu chạy một luồng chứ không đứng chờ |

Thêm 16 luồng trên máy 8 nhân này thì chậm hơn thêm 8 luồng, nên mặc định là nửa số luồng mà máy báo.

### Tìm đỉnh giống nhau

Mỗi đỉnh được đổi thành một **vector** (Node Embedding), hai đỉnh giống nhau thì vector gần nhau. Vector có ba phần, ứng với ba mặt giống nhau ở ALG-7:

| Mặt | Tính thế nào |
|---|---|
| Quan hệ | **FastRP** (Fast Random Projection), 256 chiều: mỗi đỉnh nhận một dấu ngẫu nhiên cố định, vector của một đỉnh là tổng dấu của những đỉnh quanh nó trong ba bước, gần thì nhiều, xa thì ít |
| Hoạt động | Với từng loại quan hệ: bao nhiêu cạnh, số trên cạnh trung bình là bao nhiêu. Lấy logarit rồi quy về cùng một thước đo (z-score), để số tiền lớn không lấn át số cuộc gọi |
| Đặc điểm | Thuộc tính số, ngày và những thuộc tính chữ có ít giá trị khác nhau |

**Vì sao phải gộp đồ vật với chủ của nó.** Trong "Con người 360", người không gọi thẳng cho người: số điện thoại gọi số điện thoại, tài khoản chuyển tiền cho tài khoản. FastRP nguyên bản coi hai người cùng gọi một số là cách nhau bốn bước, nên gần như không nhận ra. Ở đây máy tự tìm loại đỉnh nào chỉ thuộc về một chủ rồi tính chung với chủ. Thử với sáu người trong một vòng chuyển tiền có sẵn trong dữ liệu mẫu: bản thử đầu không gộp thì không tìm ra cặp nào trong 30 cặp. Gộp rồi thì tìm ra 14 cặp nếu chỉ xét quan hệ, 20 cặp nếu xét cả quan hệ và hoạt động.

**Vì sao so với mọi đỉnh mà không dùng chỉ mục HNSW.** Đọc hết vector của 100 nghìn người mất khoảng 80 phần nghìn giây, đủ nhanh cho một lần bấm, và luôn ra đúng những người gần nhất. HNSW nhanh hơn khi có hàng chục triệu đỉnh, nhưng phải tốn thêm bộ nhớ, thêm thời gian dựng, và có thể bỏ sót.

| Việc, 100 nghìn người và 1 triệu giao dịch | Thời gian |
|---|---|
| Tính vector cho cả đồ thị, chạy nền | 2,9 giây, thêm 0,9 giây để ghi xuống |
| Tìm 10 người giống một người | khoảng 80 ms, 99% dưới 200 ms |

Lý do ghi cạnh mỗi kết quả không lấy từ vector mà đọc lại từ dữ liệu hiện tại, nên người dùng kiểm lại được bằng mắt.

### Qua HTTP

Máy gọi và máy chủ chung một máy, nên số thật qua mạng sẽ thấp hơn. "Trước" là trước khi có Write-Behind và nhớ quyền theo yêu cầu.

| Việc | 1 người, trước | 1 người, sau | 32 người, trước | 32 người, sau |
|---|---|---|---|---|
| Câu Cypher nhỏ | 3,3 ms | 0,62 ms | 1.732 lần/giây | 9.375 |
| Xem trước cách chạy một câu | 1,2 ms | 0,61 ms | 8.888 lần/giây | 11.663 |
| Đọc một đỉnh | 0,55 ms | 0,45 ms | 14.212 lần/giây | 18.094 |
| Hỏi tôi là ai, được làm gì | 0,47 ms | 0,37 ms | 14.630 lần/giây | 21.976 |

Mở danh sách 8 đồ thị trước đây cần 46 câu SQL, giờ cần 4. Trang đầu tiên của giao diện trước đây tải khoảng 6,3 MB, giờ là 1,5 MB, nén lại còn 0,5 MB.

**Chưa đo:** chính Apache HugeGraph hay Neo4j trên cùng máy, nên không có cơ sở để nói nhanh hay chậm hơn; đồ thị lớn hơn bộ nhớ; người dùng ở nhiều máy khác nhau.

### Mô hình AI chạy ngay trên máy

Đo ngày 25/12/2026 với Qwen3.5 4B (bản nén 4 bit) qua Ollama, chỉ dùng CPU của máy phát triển, trên đồ thị mẫu "Con người 360" và một đồ thị bán hàng.

| Việc | Kết quả | Mất bao lâu |
|---|---|---|
| Đọc lời dặn, viết câu trả lời | | 108 và 6,2 token mỗi giây |
| Viết câu truy vấn, 26 câu hỏi đã dùng để chỉnh phần mềm | 21 đúng, 3 đúng một phần, 2 sai | 10 đến 35 giây mỗi câu |
| Viết câu truy vấn, 13 câu hỏi mới | 10 đúng | 10 đến 35 giây mỗi câu |
| Hỏi đáp có dẫn nguồn, 6 câu | cả 6 đúng | 40 đến 50 giây; câu đầu sau khi mở máy 86 giây, câu cần trả lời dài 108 giây |
| Dựng đồ thị từ một đoạn văn | 9 mục, đọc lại thấy hợp lý | 162 giây |

Con số đáng tin là dòng 13 câu mới, vì 26 câu kia đã được xem đi xem lại lúc sửa. Mười ba câu là ít, nên chỉ nên hiểu là "khoảng ba phần tư". Chạy bằng card đồ họa gắn trong thì chậm hơn CPU.

Phần chậm nhất là mô hình viết ra từng chữ, nên đổi sang dịch vụ bên ngoài hoặc máy có card đồ họa rời sẽ nhanh hơn hẳn. Mô hình nhỏ còn hay đoán giới tính từ tên người, và sai ở câu hỏi phải đi qua nhiều loại quan hệ.

## 6. Nhiều máy chủ

```
                 người dùng, chương trình
                    │ gọi máy nào cũng được
      ┌─────────────┼─────────────┐
      ▼             ▼             ▼
   máy a ◄──────  máy b        máy c      máy phụ chuyển yêu cầu sang máy chính
 (máy chính) ◄──────────────────┘
      │ nhật ký chung (Raft): đa số máy ghi xuống đĩa rồi mới báo xong
      ├────────────►│────────────►│
   RocksDB       RocksDB       RocksDB    ba bản giống nhau
      │
      └──► PostgreSQL (chỉ máy chính được ghi)     Redis (phiên đăng nhập)
```

Bốn vấn đề phải giải, và tên gọi khi trình bày:

| Vấn đề | Cách giải | Tên |
|---|---|---|
| Ba bản RocksDB phải giống hệt nhau | Máy chính chạy giao dịch, rồi gửi **những dòng đã đổi** vào nhật ký. Mọi máy áp dụng theo đúng thứ tự đó. Gửi kết quả chứ không gửi câu lệnh, nên không sợ mỗi máy tính ra một khác | Raft, Replicated State Machine |
| Bảng SQL không đi qua nhật ký, mà máy chính cũ có thể tỉnh lại và ghi chồng | Bảng `cluster_leader` ghi tới lượt ai. Mỗi kết nối vừa mở là xem bảng này, không phải lượt mình thì chỉ được đọc. Máy mới nhận vai thì tăng lượt rồi cắt mọi kết nối mở từ trước | Fencing Token |
| Máy chính cũ chưa biết mình bị thay, có thể trả lời bằng dữ liệu cũ | Trước mỗi yêu cầu, máy chính phải chắc rằng đa số máy vẫn công nhận nó. Vừa được công nhận thì không phải hỏi lại, nên chỉ mất vài chục phần triệu giây | Linearizable Read, Leader Lease |
| Máy mới, hoặc máy tắt quá lâu, thì nhật ký không còn đủ | Chép trọn bộ kho từ một máy khác qua HTTP rồi theo tiếp từ đó | Snapshot |

Khi đổi máy chính, `SqlFence` ngắt những kết nối cũ mang tên ứng dụng `graph-platform` trong cùng cơ sở dữ liệu và cùng tài khoản. Việc này tác động cả đến các kết nối đang rảnh ở máy phụ. Ngay sau chuyển vai, đọc SQL trực tiếp qua một kết nối cũ có thể gặp `08006`. Khi kiểm tra trạng thái cụm, mở lại kết nối và đối chiếu `server`, `turn` trong `cluster_leader` với máy chính do Raft báo. Không tự gửi lại một giao dịch ghi nếu chưa biết lần trước đã chốt hay chưa. Các yêu cầu nghiệp vụ qua HTTP được chuyển tới máy chính.

**Vì sao chọn Apache Ratis:** HugeGraph dùng SOFAJRaft. Ratis cùng loại, thuộc quỹ Apache, được Apache Ozone dùng, và có bản mới trong năm nay. Tự viết Raft thì học được nhiều nhưng rất dễ sai ở những ca hiếm, mà sai ở đây là mất dữ liệu.

**Các miền không biết mình đang ở trong cụm.** Chỗ duy nhất chúng thấy là hai sự kiện: `LeadershipTaken` (bắt đầu làm máy chính, thay cho sự kiện khởi động của Spring) và `LeadershipLost`. Chạy một máy thì `SingleServer` phát `LeadershipTaken` một lần lúc khởi động.

Đã thử ngày 24/12/2026 với ba tiến trình trên một máy, PostgreSQL 19 và Redis 5, dữ liệu giả:

| Thử | Kết quả |
|---|---|
| 12 luồng đang ghi, tắt ngang máy chính, rồi tắt ngang tiếp máy thay nó | Không mất đỉnh nào trong khoảng 4.700 đỉnh đã báo ghi xong. Máy khác thay sau 2,5 giây |
| Treo máy chính 7 giây rồi cho tỉnh lại, trong lúc ghi cả đồ thị lẫn SQL | Không mất và không ghi chồng. Máy cũ tự thôi vai |
| Nhường vai, thêm máy thứ tư, bỏ một máy, trong lúc đang ghi | Không yêu cầu nào lỗi |
| Tắt ngang cả ba máy lúc đang ghi rồi bật lại | Không mất gì trong 26.900 đỉnh đã báo ghi xong, phiên đăng nhập còn nguyên |
| Sao lưu, tải về, tải lên và khôi phục, gọi qua máy phụ | Đúng, và còn nguyên sau khi đổi máy chính |

**Chưa thử:** ba máy thật nối qua mạng, đứt mạng giữa chừng, mất điện (tắt ngang tiến trình thì hệ điều hành vẫn kịp ghi nốt xuống đĩa), Linux, bộ dữ liệu lớn hơn vài trăm MB.

## 7. Đã chốt ngày 23/12/2026

| | Chọn | Vì sao |
|---|---|---|
| Cách chia miền | Mười miền, `ai` làm sau cùng | Đủ chỗ cho mọi chức năng đã nhận làm |
| Đọc ghi bảng SQL | **Spring Data JDBC** | Dùng được `record`, ít mã, mỗi miền giữ dữ liệu riêng rất tự nhiên. JPA/Hibernate phổ biến hơn nhưng nhiều mã và nhiều quy tắc ngầm hơn |
| Lưu đỉnh và cạnh | **RocksDB** | Đi nhiều bước nhanh, giống HugeGraph. So sánh với PostgreSQL và Neo4j ở [COT-LOI.md](COT-LOI.md), mục 10 |

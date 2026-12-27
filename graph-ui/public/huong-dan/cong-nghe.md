# Công nghệ sử dụng

Dành cho người mới. Trang này giải thích từng công nghệ: nó là gì, ở đây dùng vào việc gì, vì sao chọn nó mà không chọn thứ khác, và mở file nào để thấy nó được dùng thật.

Không cần biết hết mới bắt đầu được. Mục 2 nói cái nào phải có, mục 11 gợi ý thứ tự học.

Muốn hiểu các khối ghép với nhau ra sao thì đọc [Kiến trúc tổng thể](/help/architecture). Muốn biết mã nằm ở đâu thì đọc [Kiến trúc source code](/help/source).

## 1. Bản đồ

Đọc từ trên xuống: người dùng ở trên cùng, ổ đĩa ở dưới cùng.

![Bản đồ công nghệ, xếp theo tầng từ giao diện xuống nơi cất dữ liệu](hinh/cong-nghe.svg)

Nói gọn trong ba câu:

- **Giao diện** viết bằng JavaScript với React.
- **Máy chủ** viết bằng Java với Spring Boot.
- **Dữ liệu** nằm ở hai chỗ: đỉnh và cạnh trong RocksDB, mọi thứ còn lại trong H2 hoặc PostgreSQL.

## 2. Bắt buộc và tùy chọn

Danh sách ở dưới dài, nhưng để **chạy** phần mềm bạn chỉ phải cài đúng một thứ: JDK 25.

| Nhóm | Gồm | Bạn phải làm gì |
|---|---|---|
| **Phải cài** | JDK 25 | Tải về và cài một lần |
| **Có sẵn bên trong** | Spring Boot, RocksDB, H2, Lucene, Gremlin, giao diện web… | Không gì cả, chúng nằm trong file `.jar` |
| **Nên có khi dùng thật** | PostgreSQL | Cài riêng, khai báo địa chỉ |
| **Chỉ khi chạy nhiều máy** | Redis, một ổ dùng chung | Cài riêng |
| **Chỉ khi cần tính năng đó** | Dịch vụ AI, Kafka, máy chủ danh tính của công ty, Prometheus | Để trống thì tính năng đó tắt, phần còn lại vẫn chạy |
| **Chỉ khi sửa mã** | Maven, Node.js, pnpm | Cài trên máy của người viết mã |

Để **đọc hiểu mã máy chủ**, cần biết trước Java và một ít Spring Boot. Những công nghệ khác gặp tới đâu học tới đó.

## 3. Nền của máy chủ

### Java 25

**Là gì.** Ngôn ngữ lập trình của toàn bộ máy chủ. Bản 25 là bản được hỗ trợ dài hạn.

**Ở đây dùng những gì mới của nó.** Ba thứ bạn sẽ gặp liên tục mà sách Java cũ không có:

| Tính năng | Nghĩa là | Ví dụ |
|---|---|---|
| `record` | Lớp chỉ để giữ dữ liệu, viết trong một dòng | `record Vertex(Object id, String label, …)` |
| `sealed` và `switch` theo kiểu | Khai báo hết các trường hợp có thể có; quên xử lý một trường hợp thì trình biên dịch báo lỗi | Các loại biểu thức của Cypher trong `query/cypher/syntax/Expr.java` |
| Luồng ảo (virtual thread) | Mỗi yêu cầu một luồng mà không tốn bộ nhớ, nên viết mã tuần tự dễ đọc vẫn phục vụ được nhiều người | Bật bằng một dòng: `spring.threads.virtual.enabled=true` |

**Vì sao Java.** Mục đích của dự án là luyện Java và Spring Boot. Ngoài ra HugeGraph và Neo4j cũng viết bằng Java, nên có chỗ để so sánh cách làm.

### Spring Boot 4.2

**Là gì.** Bộ khung để viết ứng dụng máy chủ. Nó lo những việc ứng dụng nào cũng cần: nghe cổng mạng, đọc cấu hình, kết nối cơ sở dữ liệu, ghi nhật ký. Bạn chỉ viết phần nghiệp vụ.

**Hiểu một ý là đủ bắt đầu.** Bạn không tự tạo đối tượng bằng `new`. Bạn dán nhãn lên lớp, Spring tạo ra và đưa tới chỗ cần:

```java
@Service                                     // Spring: hãy tạo sẵn một cái
public class SpaceService {
    private final SpaceRepository spaces;

    SpaceService(SpaceRepository spaces) {   // cần gì ghi ở đây, Spring đưa vào
        this.spaces = spaces;
    }
}
```

Cách này tên là *Dependency Injection*. Lợi ở chỗ: lớp nào cần gì nhìn hàm khởi tạo là thấy hết, và lúc kiểm thử thay được từng phần.

**Spring gồm nhiều phần.** Dưới đây là những phần dự án dùng:

| Phần | Lo việc | Mở để xem |
|---|---|---|
| Spring MVC | Nhận yêu cầu HTTP, đổi JSON thành Java và ngược lại | `catalog/web/SpaceController.java` |
| Spring Data JDBC | Đọc ghi bảng SQL mà không phải viết SQL cho việc đơn giản | `catalog/persistence/SpaceRepository.java` |
| `@Transactional` | Nhiều thay đổi được hết hoặc không được gì | `catalog/application/SpaceService.java` |
| Spring Security | Đăng nhập, phiên, quyền | `auth/security/SecurityConfig.java` |
| Spring Modulith | Canh ranh giới giữa các miền | `architecture/ModuleTest.java` trong thư mục kiểm thử |
| Sự kiện | Miền này báo tin, miền khác nghe | `catalog/application/GraphService.java`, tìm `publishEvent` |
| Actuator, Micrometer | Số liệu về máy chủ: bộ nhớ, số yêu cầu, thời gian trả lời | `operations/monitor/application/MetricsRecorder.java` |
| Spring AI | Gọi mô hình AI | `ai/gateway/integration/ModelFactory.java` |

**Chỗ không dùng Spring.** Phần đọc ghi RocksDB và vòng lặp trong thuật toán chạy hàng triệu lần mỗi giây, nên viết bằng Java thuần.

### Maven

**Là gì.** Công cụ tải thư viện, dịch mã, chạy kiểm thử và đóng gói thành một file `.jar`. Mọi khai báo nằm trong `graph-server/pom.xml`.

Ba lệnh hay dùng:

```powershell
mvn test                    # chạy kiểm thử
mvn verify                  # kiểm thử và mọi bước soát mã
mvn package -DskipTests     # chỉ đóng gói
```

## 4. Nơi cất dữ liệu

### RocksDB 11: cất đỉnh và cạnh

**Là gì.** Một thư viện cất dữ liệu kiểu từ điển: đưa khóa vào thì lấy nội dung ra, các khóa luôn xếp theo thứ tự. Nó do Facebook làm ra, viết bằng C++, và nằm ngay trong chương trình chứ không phải máy chủ cài riêng.

**Ở đây dùng làm gì.** Giữ mọi đỉnh, cạnh và chỉ mục. Mọi cạnh của một người có khóa bắt đầu giống nhau nên nằm liền nhau trên đĩa. Tìm "An nối với ai" là nhảy tới một chỗ rồi đọc một mạch.

**Vì sao chọn, và cái giá:**

| Cách | Được | Mất |
|---|---|---|
| **RocksDB** (đang dùng) | Đi nhiều bước nhanh; nhiều đồ thị; sao lưu khi đang chạy; tự hiểu được lõi của một cơ sở dữ liệu đồ thị | Phải tự viết nhiều; dùng sai có thể làm sập cả chương trình |
| PostgreSQL | Có sẵn mọi thứ, ít mã | Mỗi bước đi là một lần ghép bảng, đi xa thì chậm |
| Neo4j bản miễn phí | Có sẵn Cypher và lõi tốt | Một đồ thị mỗi máy, không sao lưu được khi đang chạy, và không còn gì để tự xây |

**Mở để xem.** `store/engine/GraphStore.java`. Chỉ thư mục `store` được gọi RocksDB, vì dùng sai thì rất nguy hiểm.

### H2 và PostgreSQL: cất mọi thứ còn lại

**Là gì.** Hai cơ sở dữ liệu dạng bảng, dùng ngôn ngữ SQL.

- **H2** nằm trong chương trình, dữ liệu là một file. Hợp để học và chạy thử vì không phải cài.
- **PostgreSQL** là máy chủ cài riêng, chắc chắn hơn. Hợp để dùng thật, và bắt buộc khi chạy nhiều máy.

**Ở đây dùng làm gì.** Giữ tài khoản, quyền, danh sách đồ thị, khai báo cấu trúc, việc nền, lịch sử, tài liệu.

**Vì sao không cất luôn vào RocksDB cho gọn?** Dữ liệu này nhỏ nhưng nhiều ràng buộc, ví dụ "tên đăng nhập không được trùng". SQL lo sẵn những việc đó.

**Đổi từ H2 sang PostgreSQL** chỉ là đổi địa chỉ kết nối. Cùng một bộ kiểm thử chạy được trên cả hai.

### Flyway: nâng cấp bảng

**Là gì.** Công cụ chạy các file SQL theo thứ tự số và nhớ đã chạy tới đâu.

**Ở đây dùng làm gì.** Khi mở phần mềm, Flyway xem thư mục `db/migration`, thấy file nào chưa chạy thì chạy: `V1__nen.sql`, `V2__truy_van.sql`… Nhờ vậy cài bản mới là bảng tự được nâng cấp, không ai phải gõ SQL bằng tay.

### Spring Data JDBC, không phải JPA

**Là gì.** Phần của Spring để đọc ghi bảng SQL. Khai báo một interface, Spring tự viết câu SQL.

**Vì sao không dùng JPA hay Hibernate, thứ phổ biến hơn?** JPA có nhiều việc ngầm: tự lưu khi bạn chỉ sửa một trường, tự đọc thêm khi bạn chạm vào một danh sách. Với người mới, những việc ngầm đó rất khó đoán. Spring Data JDBC thì gọi `save` mới lưu, gọi `find` mới đọc.

### Lucene: tìm theo chữ

**Là gì.** Thư viện tìm kiếm văn bản. Elasticsearch cũng dựng trên nó.

**Ở đây dùng hai việc:**

1. Tách từ và bỏ dấu, để gõ `nguyen` ra "Nguyễn". Xem `shared/text/WordTokenizer.java`.
2. Tìm trong tài liệu đã tải lên, vừa theo chữ vừa theo nghĩa. Xem `ai/document/integration/DocumentIndex.java`.

**Vì sao không dùng Elasticsearch?** Phải cài và trông coi thêm một máy chủ, trong khi ở đây chỉ cần phần lõi của nó.

## 5. Hai ngôn ngữ truy vấn

Cùng một câu hỏi "An quen ai", viết bằng hai ngôn ngữ:

```
g.V().has('người', 'tên', 'An').out('quen')            Gremlin

MATCH (a:người {tên: 'An'})-[:quen]->(b) RETURN b       Cypher
```

| | Gremlin | Cypher |
|---|---|---|
| Cách nghĩ | Ra lệnh từng bước: đứng ở đây, đi theo cạnh này | Vẽ hình cần tìm, máy tự chọn cách đi |
| Ai hay dùng | HugeGraph, JanusGraph | Neo4j |
| Ở đây | Dùng bộ máy của **Apache TinkerPop 3.8** | **Tự viết**, không dùng thư viện |
| Mở để xem | `query/gremlin/GremlinEngine.java` | `query/cypher/CypherEngine.java` |

**Vì sao Gremlin thì mượn, còn Cypher thì tự viết?** TinkerPop là bộ máy chuẩn của Gremlin và được làm để ghép vào kho dữ liệu của người khác: chỉ cần chỉ cho nó cách đọc đỉnh và cạnh. Với Cypher thì tự viết để làm được hai điều: chọn cách chạy dựa trên số liệu thật của đồ thị, và chia một câu cho nhiều nhân CPU.

**Vì sao không cho chạy Groovy như HugeGraph?** Groovy là một ngôn ngữ lập trình đầy đủ, nên ai gõ được câu truy vấn là chạy được lệnh bất kỳ trên máy chủ. Ở đây câu Gremlin chỉ được đọc như một chuỗi các bước, không chạy như một chương trình.

## 6. Nối với bên ngoài

Đăng nhập bằng tài khoản công ty, AI và Kafka đều tắt sẵn, khi nào cần mới khai báo. Những thứ còn lại trong mục này dùng được ngay.

### Đăng nhập và bảo mật

| Công nghệ | Là gì | Dùng khi |
|---|---|---|
| **Phiên đăng nhập** | Trình duyệt giữ một mã, máy chủ nhớ mã đó là ai | Người dùng mở giao diện |
| **Token** `gp_…` | Một chuỗi bí mật do bạn tạo, có ngày hết hạn | Chương trình khác gọi API |
| **OpenID Connect** | Chuẩn để đăng nhập bằng tài khoản có sẵn của công ty | Công ty đã có Keycloak, Microsoft Entra… |
| **JWT** | Một tấm thẻ có chữ ký; đọc thẻ là biết ai, không cần hỏi lại nơi cấp | Chương trình của công ty gọi API |

Mở để xem: `auth/security/SecurityConfig.java`, `auth/integration/CompanyLogin.java`.

### AI

| Công nghệ | Là gì | Ở đây |
|---|---|---|
| **Spring AI** | Gọi nhiều dịch vụ AI bằng cùng một cách | Dùng Claude, OpenAI hoặc Ollama; đổi trên giao diện, không sửa mã |
| **Ollama** | Phần mềm chạy mô hình AI ngay trên máy mình | Dữ liệu không ra khỏi máy |
| **Embedding** | Đổi một đoạn chữ thành dãy số, hai đoạn gần nghĩa thì hai dãy số gần nhau | Tìm tài liệu theo nghĩa, không cần trùng chữ |
| **MCP** | Chuẩn để trợ lý AI dùng được công cụ bên ngoài | Trợ lý như Claude Code hỏi được đồ thị, chỉ đọc |

Mở để xem: `ai/gateway/integration/ModelFactory.java`, `ai/mcp/GraphTools.java`.

### Kafka

**Là gì.** Một hộp thư chung cho nhiều hệ thống. Bên gửi bỏ tin vào, bên nhận lấy ra lúc nào cũng được, không cần hai bên cùng đang chạy.

**Ở đây dùng hai chiều:** nhận dữ liệu từ Kafka vào đồ thị (`ingest/connector/KafkaSource.java`), và gửi mỗi thay đổi của đồ thị ra Kafka (`ingest/publish/integration/ChangeSender.java`).

### Đọc file

| Thư viện | Đọc |
|---|---|
| **FastExcel** | File Excel, đọc lần lượt từng dòng nên không phải giữ cả file trong bộ nhớ |
| **PDFBox** | Chữ trong file PDF |
| **Jackson** | JSON |

CSV thì tự viết bộ đọc, `ingest/format/CsvReader.java`, vì cần đoán bảng mã và dấu phân cách, và cần chỉ ra đúng số dòng bị hỏng.

### Tài liệu API: springdoc

**Là gì.** Thư viện đọc các Controller rồi tự dựng trang liệt kê mọi địa chỉ API. Mã đổi thì trang đổi theo. Xem ở dấu **?** góc trên, mục tài liệu API.

## 7. Khi chạy nhiều máy

| Công nghệ | Là gì | Vì sao cần |
|---|---|---|
| **Apache Ratis** | Thư viện làm theo thuật toán **Raft**: nhiều máy thống nhất với nhau về một nhật ký chung | Giữ ba bản dữ liệu giống nhau; máy chính hỏng thì tự bầu máy khác |
| **Redis** cùng **Spring Session** | Kho nhớ nhanh dùng chung | Giữ phiên đăng nhập ở ngoài, để đổi máy chính không ai bị đăng xuất |
| **PostgreSQL** | Xem mục 4 | H2 chỉ một chương trình mở được, còn ở đây ba máy cùng cần |

Chạy một máy thì không cần cái nào trong bảng này.

**Vì sao không tự viết Raft?** Thuật toán này có rất nhiều tình huống hiếm: mạng đứt nửa chừng, hai máy cùng tưởng mình là máy chính. Sai một chỗ là mất dữ liệu. Chỗ như vậy nên dùng thư viện đã được nhiều nơi chạy thật.

Mở để xem: `cluster/raft/RaftNode.java`.

## 8. Giao diện

### Nền

| Công nghệ | Là gì | Ở đây |
|---|---|---|
| **React 19** | Thư viện dựng màn hình từ các mảnh nhỏ gọi là *component*. Dữ liệu đổi thì màn hình tự vẽ lại | Mọi trang trong `graph-ui/src/pages` |
| **Ant Design 6** | Bộ nút, bảng, ô nhập làm sẵn | Màu và cỡ chữ chỉnh lại ở `src/styles/theme.ts` |
| **React Router** | Địa chỉ nào mở trang nào | `src/routes/index.js` |
| **axios** | Gọi máy chủ | `src/api/http/request.js` |
| **i18next** | Chữ tiếng Việt và tiếng Anh | `src/i18n` |
| **Sass** | Viết CSS gọn hơn | Các file `.module.scss` nằm cạnh từng trang |

### Vẽ và soạn

| Công nghệ | Dùng để |
|---|---|
| **G6** | Vẽ đồ thị 2D |
| **3d-force-graph**, dựa trên **three.js** | Vẽ đồ thị 3D |
| **ECharts** | Biểu đồ đường và cột |
| **CodeMirror 6** | Ô gõ câu truy vấn: tô màu từ khóa, gợi ý khi gõ |
| **react-markdown** | Hiện chính trang bạn đang đọc, từ một file chữ thường |
| **Be Vietnam Pro** | Phông chữ làm riêng cho tiếng Việt, dấu không bị chồng |

### Công cụ khi viết giao diện

- **Node.js 24** chạy các công cụ bên dưới. Người dùng cuối không cần cài.
- **pnpm** tải thư viện, giống Maven bên Java. Danh sách nằm ở `graph-ui/package.json`.
- **Vite** gom mã thành các file nhỏ để trình duyệt tải nhanh.
- **TypeScript** là JavaScript có ghi kiểu dữ liệu, viết sai kiểu thì báo trước khi chạy. Ở đây mới dùng cho phần vẽ đồ thị; các trang còn lại là JavaScript.

## 9. Công cụ giữ chất lượng

Mỗi công cụ bắt một loại lỗi khác nhau. Lệnh `mvn verify` chạy mọi công cụ bên máy chủ.

| Công cụ | Bắt lỗi gì |
|---|---|
| **JUnit** | Luật nghiệp vụ sai. Chạy với RocksDB và H2 thật, không giả lập |
| **ArchUnit**, **Spring Modulith** | Gọi tắt qua ranh giới miền, thư mục gọi vòng, thư mục quá đông |
| **Spotless** | Mã trình bày khác kiểu chung. Lệnh `mvn spotless:apply` tự xếp lại |
| **Checkstyle** | Dòng quá 120 cột, hàm quá 50 dòng, `if` thiếu ngoặc nhọn, điều kiện `? :` lồng nhau |
| **SpotBugs** kèm **Find Security Bugs** | Lỗi hay gặp và lỗ hổng bảo mật, tìm bằng cách đọc mã đã dịch |
| **JaCoCo** | Chỗ chưa được kiểm thử. Dưới 88% số dòng thì dừng |
| **CycloneDX** | Không bắt lỗi; ghi lại danh sách mọi thư viện và giấy phép vào trong file `.jar` |
| **Jest**, **Testing Library** | Trang hiện sai, bấm nút không đúng việc |
| **Playwright** | Mở trình duyệt thật để thử và chụp ảnh |
| **ESLint** | Lỗi hay gặp trong JavaScript và React |

## 10. Những thứ cố ý không dùng

Hay bị hỏi "sao không dùng X". Đây là lý do.

| Không dùng | Vì sao |
|---|---|
| **Neo4j** | Mục đích là tự xây lõi. Bản miễn phí của Neo4j cũng thiếu nhiều đồ thị, sao lưu khi đang chạy và chạy nhiều máy |
| **Microservices** | Truy vấn đọc hàng trăm nghìn cạnh, mỗi lần đọc mà qua mạng thì quá chậm |
| **JPA, Hibernate** | Nhiều việc ngầm, khó đoán với người mới |
| **Spring Batch** | Nó nhớ chỗ đang đọc trong SQL, còn dữ liệu nằm ở RocksDB. Hai nơi không chung một giao dịch, tắt máy đúng lúc là ghi trùng hoặc mất. Ở đây chỗ đang đọc nằm cùng giao dịch với dữ liệu |
| **Elasticsearch** | Thêm một máy chủ phải trông, trong khi Lucene đã đủ |
| **Kho vector riêng** | Cùng lý do: Lucene đã tìm được theo nghĩa |
| **`ChatClient` của Spring AI** | Kéo theo một thư viện khác bản với thứ bộ máy Gremlin cần, làm Gremlin hỏng. Dùng tầng thấp hơn là `ChatModel` |
| **Groovy** | Gõ được câu truy vấn là chạy được lệnh bất kỳ trên máy chủ |
| **Kubernetes** | Chưa cần. Một file `.jar` chạy được ở bất cứ đâu có Java |

## 11. Nên học theo thứ tự nào

Nếu bắt đầu từ con số không và muốn sửa được mã máy chủ:

| Bước | Học | Đủ khi bạn làm được |
|---|---|---|
| 1 | Java căn bản: lớp, interface, `List`, `Map`, ngoại lệ | Viết chương trình đọc một file CSV rồi đếm |
| 2 | Java mới: `record`, `stream`, `Optional`, `switch` theo kiểu | Đọc trôi `catalog/application/SpaceService.java` |
| 3 | SQL: bảng, khóa chính, khóa ngoại, giao dịch | Hiểu `V1__nen.sql` |
| 4 | Spring Boot: Controller, Service, Repository, `@Transactional` | Thêm được một trường cho Không gian, theo mục 10 của [Kiến trúc source code](/help/source) |
| 5 | JUnit | Viết được kiểm thử cho trường vừa thêm |
| 6 | Cypher, thử ngay ở trang **Truy vấn** | Tìm được "bạn của bạn" |
| 7 | RocksDB: khóa, nội dung, đọc theo đoạn | Giải thích được vì sao cạnh phải ghi hai lần |
| 8 | Spring Security, rồi phần nào cần thì học phần đó | |

Muốn sửa giao diện thì đi đường khác: JavaScript, rồi React, rồi Ant Design. Không cần biết Java.

Nơi học chính thức, miễn phí:

- Java: [dev.java/learn](https://dev.java/learn/)
- Spring Boot: [spring.io/guides](https://spring.io/guides)
- React: [react.dev/learn](https://react.dev/learn)
- RocksDB: [wiki của RocksDB](https://github.com/facebook/rocksdb/wiki)
- Gremlin: [tài liệu của TinkerPop](https://tinkerpop.apache.org/docs/current/)
- Cypher: [opencypher.org](https://opencypher.org/)

## 12. Phiên bản và giấy phép

Phiên bản đúng như trong bản đang phát hành. Danh sách đủ mọi thư viện của máy chủ nằm trong file `.jar`, ở `META-INF/sbom/application.cdx.json`.

| Máy chủ | Bản | Giấy phép |
|---|---|---|
| Spring Boot, Spring Framework | 4.2.1, 7.1.1 | Apache-2.0 |
| Spring Security | 7.2.1 | Apache-2.0 |
| Spring Modulith | 2.2.0 | Apache-2.0 |
| Spring AI | 2.1.1 | Apache-2.0 |
| RocksDB | 11.14.0 | Apache-2.0 hoặc GPL-2.0 |
| H2 | 2.6.260 | MPL-2.0 hoặc EPL-1.0 |
| Bộ kết nối PostgreSQL | 42.7.15 | BSD-2-Clause |
| Flyway | 12.11.0 | Apache-2.0 |
| Lucene | 10.6.1 | Apache-2.0 |
| Apache TinkerPop | 3.8.3 | Apache-2.0 |
| Apache Ratis | 3.3.1 | Apache-2.0 |
| Kafka Clients | 4.4.0 | Apache-2.0 |
| MCP SDK | 2.2.1 | MIT |
| PDFBox | 3.0.8 | Apache-2.0 |
| FastExcel | 0.20.4 | Apache-2.0 |
| springdoc | 3.3.1 | Apache-2.0 |

| Giao diện | Bản | Giấy phép |
|---|---|---|
| React | 19.3.1 | MIT |
| Ant Design | 6.6.6 | MIT |
| G6 | 5.1.1 | MIT |
| 3d-force-graph, three.js | 1.80.1, 0.186.1 | MIT |
| CodeMirror | 6.0.2 | MIT |
| ECharts | 6.1.0 | Apache-2.0 |
| i18next | 26.5.2 | MIT |
| Vite | 8.3.4 | MIT |
| TypeScript | 6.0.3 | Apache-2.0 |
| Be Vietnam Pro | 5.3.1 | OFL-1.1 |

Đây là giấy phép của **thư viện**, không phải của dự án. Riêng phần giao diện được sửa từ Hubble của Apache HugeGraph, nên các file lấy từ đó vẫn mang giấy phép của tác giả gốc; chi tiết ở `graph-ui/NOTICE`.

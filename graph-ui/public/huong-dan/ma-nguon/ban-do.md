# Đọc mã nguồn từ con số không

Bộ tài liệu này dành cho người **chưa biết gì**: chưa biết Java, chưa biết Spring, chưa mở dự án này lần nào. Đọc xong và làm theo, bạn tự sửa và tự nuôi được dự án.

Phần máy chủ (`graph-server`) được giải thích tới **từng file, từng hàm, từng annotation, từng dòng đáng nói**. Phần giao diện (`graph-ui`) chỉ nói kiến trúc và việc của từng thư mục.

## Đi từ đâu

| Bạn đang ở mức | Đọc theo thứ tự |
|---|---|
| Chưa biết lập trình Java | [Java cơ bản](../hoc/01-java-co-ban.md) → [Spring](../hoc/03-spring.md) → quay lại đây |
| Biết Java, chưa biết dự án | [Kiến trúc tổng thể](../kien-truc.md) → mục "Bốn câu hỏi" bên dưới → module [`catalog`](catalog.md) |
| Đang mở một file và không hiểu | [Tra tên file](tra-cuu.md), bấm vào tên file đó |
| Gặp một chữ `@…` lạ | [Từ điển annotation](annotation.md) |
| Gặp một tên lạ ở dòng `import` | [Từ điển thư viện](thu-vien.md) |
| Phải sửa hoặc thêm một thứ | [Sổ tay bảo trì](bao-tri.md) |

## Bốn câu hỏi để không bị lạc

Dự án có 696 file Java. Đừng đọc lần lượt. Với bất kỳ file nào, hỏi bốn câu:

1. **Nó ở module nào?** Tên thư mục đầu tiên. `catalog/application/GraphService.java` thuộc module `catalog`.
2. **Nó là loại file gì?** Nhìn đuôi tên: `…Controller`, `…Service`, `…Repository`, hay danh từ trơn. Bảng ở dưới.
3. **Ai gọi nó?** Mỗi hàm trong tài liệu này có dòng *Ai gọi*, bấm là nhảy tới.
4. **Nó gọi ai?** Mục *Dùng của dự án* ở đầu mỗi file.

## Toàn cảnh

```text
  Trình duyệt ── graph-ui (React)            Chương trình khác ── API token
        │  HTTP + JSON                               │
        ▼                                            ▼
┌──────────────────────────── graph-server (một chương trình Java) ───────────────────────────┐
│  web, auth       kiểm người gọi, bọc câu trả lời, đổi lỗi thành mã HTTP                      │
│                                                                                             │
│  operations   ai   ingest   algorithm   query        ← khai thác: mỗi module một việc        │
│                 │     │         │         │                                                 │
│              task, execution                         ← hàng đợi, giới hạn giờ và bộ nhớ      │
│                 │                                                                           │
│  catalog      schema      graphdata                  ← lõi: đồ thị nào, loại gì, đỉnh cạnh   │
│     │            │            │                                                             │
│     └────────────┴── SQL ──┐  └── store ──┐          ← hai nơi cất dữ liệu                   │
└────────────────────────────┼──────────────┼─────────────────────────────────────────────────┘
                             ▼              ▼
                    H2 hoặc PostgreSQL    RocksDB (thư mục trên đĩa)
                    tài khoản, danh mục,  đỉnh, cạnh, chỉ mục
                    schema, lịch sử…
```

Kiến trúc này tên là **Modular Monolith**: một chương trình duy nhất, bên trong chia thành module có ranh giới thật. Khác *microservices* ở chỗ không phải gọi nhau qua mạng, khác "một cục" thông thường ở chỗ có luật ai được gọi ai, và kiểm thử `ModuleTest` báo lỗi nếu phạm luật.

## Mười lăm module, xếp theo thứ tự nên đọc

**Nhóm A, lõi của cơ sở dữ liệu đồ thị.** Đọc nhóm này trước, hiểu bốn module là hiểu nền của cả dự án.

| Module | Trả lời câu | Ví dụ với dữ liệu ngân hàng |
|---|---|---|
| [`catalog`](catalog.md) | Có những đồ thị nào, nằm ở đâu? | Tạo không gian `ngan_hang`, đồ thị `giao_dich` |
| [`schema`](schema.md) | Trong đồ thị được có những loại gì? | Loại đỉnh "Tài khoản", loại cạnh "Chuyển tiền", thuộc tính "Số tiền" |
| [`store`](store.md) | Ghi byte xuống đĩa sao cho nhanh và không mất? | Mỗi tài khoản thành vài cặp khóa và giá trị |
| [`graphdata`](graphdata.md) | Thêm, sửa, xóa, tìm đỉnh và cạnh thế nào? | Thêm tài khoản A, tài khoản B, cạnh "A chuyển B 5 triệu" |

**Nhóm B, điều phối.** Lo cho việc nặng không làm sập máy.

| Module | Trả lời câu | Ví dụ |
|---|---|---|
| [`execution`](execution.md) | Một việc được chạy bao lâu, dùng bao nhiêu bộ nhớ? | Câu truy vấn quá 30 giây thì dừng |
| [`task`](task.md) | Việc lâu thì xếp hàng và chạy nền ra sao? | Nhập một triệu giao dịch, xem tiến độ, bấm hủy |

**Nhóm C, khai thác.** Bốn cách lấy giá trị từ dữ liệu.

| Module | Trả lời câu | Ví dụ |
|---|---|---|
| [`query`](query.md) | Hiểu và chạy câu Cypher, Gremlin thế nào? | "Những tài khoản nhận tiền từ A" |
| [`algorithm`](algorithm.md) | Tính trên cả mạng lưới thế nào? | Nhóm tài khoản hay chuyển vòng cho nhau |
| [`ingest`](ingest.md) | Đưa dữ liệu từ file, SQL, Kafka vào thế nào? | Nhập file Excel giao dịch |
| [`ai`](ai.md) | Hỏi bằng tiếng Việt, đọc văn bản thành đồ thị thế nào? | "An chuyển tiền cho ai nhiều nhất?" |

**Nhóm D, bảo vệ và vận hành.**

| Module | Trả lời câu | Ví dụ |
|---|---|---|
| [`auth`](auth.md) | Ai được vào, được làm gì? | Bình chỉ được xem, không thấy cột số dư |
| [`operations`](operations.md) | Máy có khỏe không, ai đã làm gì, mất thì lấy lại thế nào? | Sao lưu lúc 2 giờ sáng |
| [`cluster`](cluster.md) | Một máy chết thì sao? | Ba máy giữ cùng dữ liệu |
| [`web`](web.md) | Mọi câu trả lời có chung một khuôn thế nào? | `{"status":200,"data":…}` |
| [`shared`](shared.md) | Những mảnh nhỏ ai cũng dùng | Lỗi, phân trang, mã hóa |

## Ai được gọi ai

Module ở hàng trên được gọi hàng dưới, không bao giờ ngược lại:

```text
operations
ai
algorithm   ingest
query
execution
graphdata
schema   task
catalog
auth
cluster
──────────────────────────
store (chỉ graphdata, catalog, operations, cluster được gọi)   web   shared
```

Cần chuyển tin lên trên thì có hai cách, và cả dự án chỉ dùng hai cách này:

- **Phát sự kiện.** `catalog` phát `GraphDeleted`, tám nơi ở trên tự nghe. Xem [`GraphDeleted`](catalog/hop-dong.md#graphdeletedjava).
- **Để sẵn một interface trống.** Module dưới khai interface, module trên viết phần thực hiện. Xem [`GraphDetail`](catalog/hop-dong.md#graphdetailjava), [`TaskHandler`](task/tac-vu.md#taskhandlerjava).

## Nhìn tên file đoán được việc

| Đuôi tên | Là gì | Không được làm | Ví dụ |
|---|---|---|---|
| `…Controller` | Nhận HTTP, gọi Service, trả JSON | Không chứa luật, không đụng SQL | [`SpaceController`](catalog/dich-vu.md#spacecontrollerjava) |
| `…Service` | Luật và thứ tự làm việc, mở giao dịch SQL | Không biết tới HTTP | [`SpaceService`](catalog/dich-vu.md#spaceservicejava) |
| `…Repository` | Câu SQL. Chỉ là interface, Spring Data tự viết phần thực hiện | Không chứa luật | [`SpaceRepository`](catalog/luat-va-bang.md#spacerepositoryjava) |
| `…Task`, `…Job` | Một loại việc chạy nền | | [`AlgorithmTask`](algorithm/dich-vu.md#algorithmtaskjava) |
| `…Settings`, `…Properties`, `…Limits` | Nhóm cài đặt đọc từ `application.properties` | | [`QueryLimits`](execution/chay.md#querylimitsjava) |
| `…Config` | Khai báo đối tượng cho Spring tạo | | [`SecurityConfig`](auth/api-va-bao-ve.md#securityconfigjava) |
| `…Exception` | Một loại lỗi | | [`DomainException`](shared/chung.md#domainexceptionjava) |
| Danh từ trơn | Dữ liệu, thường là record | Không gọi ai | [`Graph`](catalog/hop-dong.md#graphjava), [`Vertex`](graphdata/kieu.md#vertexjava) |
| Động từ thì quá khứ | Một sự kiện vừa xảy ra | | [`GraphDeleted`](catalog/hop-dong.md#graphdeletedjava) |
| `package-info` | Không có mã. Nói thư mục này để làm gì và được gọi module nào | | có ở mọi module |

## Bên trong module nào cũng giống nhau

Mở module nghiệp vụ nào ra cũng gặp cùng những thư mục này. Học một module là biết đường đi trong chín module còn lại.

| Thư mục | Chứa gì | Ví dụ |
|---|---|---|
| `api` | Việc nhận làm hộ module khác | [`GraphCatalog`](catalog/hop-dong.md#graphcatalogjava) |
| `model` | Kiểu dữ liệu được đi ra ngoài | [`Graph`](catalog/hop-dong.md#graphjava) |
| `event` | Tin báo khi có chuyện | [`GraphDeleted`](catalog/hop-dong.md#graphdeletedjava) |
| `web` | Nhận HTTP, gọi dịch vụ, trả JSON | [`GraphController`](catalog/dich-vu.md#graphcontrollerjava) |
| `application` | Từng việc người dùng làm được, mở giao dịch SQL | [`GraphService`](catalog/dich-vu.md#graphservicejava) |
| `domain` | Luật, chỉ là Java | [`SchemaDraft`](schema/luat.md#schemadraftjava) |
| `persistence` | Câu SQL | [`GraphRepository`](catalog/luat-va-bang.md#graphrepositoryjava) |
| `integration` | Gọi ra thư viện hoặc dịch vụ bên ngoài | [`DocumentIndex`](ai/tai-lieu.md#documentindexjava) |

Hai điều khác nhau, và đều có lý do:

- **`ai` và `ingest` chia theo việc trước.** Mỗi module gồm năm, sáu việc khác hẳn nhau, nên bên ngoài là `document`, `extract`, `job`…, mở từng việc ra mới gặp các thư mục trên.
- **Bộ máy xếp theo bước xử lý.** Chạy một câu Cypher không phải là "nhận yêu cầu, kiểm tra, lưu bảng". `query/cypher` đi theo đường của câu: `syntax` đọc chữ, `check` kiểm tra nghĩa, `plan` chọn cách làm, `match` đi tìm, `run` chạy. [`graphdata`](graphdata.md) xếp theo thao tác: `read`, `write`, `index`. [`algorithm`](algorithm.md) xếp theo cách tính: từ vài đỉnh, hay cả đồ thị.

Máy canh việc này: thêm một thư mục lạ, hoặc để nhầm chỗ một controller, thì bài kiểm thử `ModuleTest` báo đỏ.

## Đọc một module theo tám bước

1. `package-info.java` của module: nó lo việc gì, được gọi ai, và mục **Đọc mã thì bắt đầu từ đây**: một việc tiêu biểu đi qua những lớp nào.
2. `api/`: nó hứa làm gì cho module khác.
3. `model/` và `domain/`: dữ liệu và luật.
4. `web/`: việc bắt đầu từ đâu.
5. `application/`: việc được làm theo thứ tự nào.
6. `persistence/`, hoặc `storage/` của [`graphdata`](graphdata.md): cất ở đâu.
7. Các hàm `on…` và `after…`: ai phản ứng tiếp khi có tin báo.
8. Kiểm thử: ví dụ gọi thật, kèm kết quả mong đợi.

## Đi trọn một yêu cầu: thêm đỉnh "An"

Bạn bấm **Lưu**. Trình duyệt gửi `POST /api/v1.3/graphspaces/DEFAULT/graphs/hoc_tap/vertex`. Trên máy chủ:

| Bước | File | Làm gì |
|---|---|---|
| 1 | [`RequestTraceFilter`](web/http.md#requesttracefilterjava) | Đặt cho yêu cầu một mã. Mọi dòng nhật ký của nó sẽ mang mã này |
| 2 | [`AccessFilter`](auth/api-va-bao-ve.md#accessfilterjava) | Địa chỉ mạng này có được phép không, người gọi là ai |
| 3 | [`MemoryInterceptor`](operations/theo-doi.md#memoryinterceptorjava) | Bộ nhớ sắp hết thì từ chối ngay, để những việc đang chạy còn xong được |
| 4 | [`Allow`](auth/hop-dong.md#allowjava) | Nhãn trên hàm: người này có xem được đồ thị không |
| 5 | [`VertexController`](graphdata/dich-vu.md#vertexcontrollerjava) | Đổi JSON thành đối tượng Java |
| 6 | [`VertexService`](graphdata/dich-vu.md#vertexservicejava) | Việc "thêm một đỉnh" gồm những gì |
| 7 | [`GraphSessions`](graphdata/phien.md#graphsessionsjava) | Mở một phiên ghi, áp quyền của người đó |
| 8 | [`VertexWriter`](graphdata/ghi.md#vertexwriterjava) | Kiểm theo schema, tính mã của đỉnh |
| 9 | [`ElementRowWriter`](graphdata/ghi.md#elementrowwriterjava) | Đổi đỉnh thành các dòng: nội dung, chỉ mục, danh sách theo loại |
| 10 | [`StoreTransaction`](store/kho.md#storetransactionjava) | Ghi tất cả xuống RocksDB trong một lần, được hết hoặc không gì cả |
| 11 | [`EnvelopeAdvice`](web/http.md#envelopeadvicejava) | Bọc kết quả vào khuôn `{"status":200,"data":…}` |
| 12 | [`AuditInterceptor`](operations/nhat-ky.md#auditinterceptorjava) | Ghi nhật ký: ai, việc gì, kết quả |

Việc nào khác cũng lần được y như vậy: mở thẻ **Network** của trình duyệt, xem địa chỉ, tìm địa chỉ đó trong [Tra tên file](tra-cuu.md#địa-chỉ-api).

## Cách đọc một trang chi tiết

Mỗi file là một mục lớn. Bên trong có:

- **Việc của file**, bằng lời thường.
- **Mượn từ thư viện** và **Dùng của dự án**: giải thích từng tên ở phần `import`.
- **Từng khối mã** kèm số dòng thật. Dưới mỗi khối là lời giải theo dòng.
- *Ai gọi*, *Làm theo lời hứa của*: lấy từ trình biên dịch Java, nên đúng với mã.

Một cú pháp hay một hàm thư viện chỉ được giải thích ở lần đầu xuất hiện trong mỗi trang.

## `GraphPlatformApplication.java`

*Điểm khởi động, 16 dòng, `GraphPlatformApplication.java`.*

```java 1
package vn.graphplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Điểm bắt đầu của cả máy chủ. Spring quét các gói nằm dưới gói này để tìm bean. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class GraphPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(GraphPlatformApplication.class, args);
    }
}
```

- **Dòng 1.** Gói gốc quyết định phạm vi tìm thành phần của ứng dụng.
- **Dòng 3–6.** Nhập các lớp khởi động, cấu hình và hẹn giờ của Spring.
- **Dòng 9.** `@SpringBootApplication` bật cấu hình tự động và quét các thành phần.
- **Dòng 10.** `@ConfigurationPropertiesScan` tìm các lớp ánh xạ cấu hình.
- **Dòng 11.** `@EnableScheduling` bật những công việc được hẹn giờ.
- **Dòng 12–16.** JVM gọi `main`, sau đó Spring nhận lớp gốc và các tham số để khởi động máy chủ.

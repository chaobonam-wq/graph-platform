# Sổ tay bảo trì

Trang này để làm theo từng bước. Chưa biết gì vẫn làm được, miễn là đi đúng thứ tự.

## Chuẩn bị máy lần đầu

| Cần | Bản | Kiểm tra bằng |
|---|---|---|
| JDK (bộ công cụ Java) | 25 | `java -version` |
| Maven (dựng chương trình) | 3.9 trở lên | `mvn -v`, xem dòng *Java version* cũng phải là 25 |
| Node và pnpm | 24 và 12, **chỉ khi** sửa giao diện | `node -v`, `pnpm -v` |

Máy đang dùng Java khác cho dự án khác thì đừng đổi `JAVA_HOME` chung. Chỉ đặt cho cửa sổ đang mở:

```powershell
$env:JAVA_HOME = "C:\đường\dẫn\tới\jdk-25"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

## Chạy để thử

```powershell
cd graph-server
$env:GRAPH_PORT = "8090"
$env:GRAPH_ADMIN_PASSWORD = "mat-khau-cua-ban"
mvn spring-boot:run
```

Mở `http://127.0.0.1:8090`. Dữ liệu nằm trong `graph-server/data`. Muốn làm lại từ đầu thì tắt máy chủ rồi xóa thư mục đó. **Chỉ làm vậy với dữ liệu thử.**

Trong thư mục `data` có:

| Thư mục, file | Chứa gì | Mất thì sao |
|---|---|---|
| `graph-server.mv.db` | Cơ sở dữ liệu SQL (H2): tài khoản, danh mục, schema | Mất hết |
| `graphs/` | Kho RocksDB, mỗi đồ thị một thư mục | Mất đỉnh và cạnh |
| `secret.key` | Khóa mã hóa mật khẩu nguồn dữ liệu và khóa AI | Phải nhập lại các mật khẩu đó |
| `backups/` | Bản sao lưu | Không khôi phục được |
| `ingest/` | File đã tải lên, file lỗi | Phải tải lại |
| `search/` | Chỉ mục tìm tài liệu | Tự dựng lại từ SQL |

## Vòng làm việc mỗi khi sửa mã

1. **Tìm chỗ sửa.** Biết màn hình thì mở thẻ Network của trình duyệt, lấy địa chỉ API, tra ở [Tra tên file](tra-cuu.md#địa-chỉ-api).
2. **Viết bài kiểm thử cho hành vi mong muốn, chạy và thấy nó đỏ.** Bài chưa từng đỏ thì chưa chắc đã kiểm được gì.
3. **Sửa mã.**
4. Chạy riêng bài đó: `mvn test -Dtest=GraphServiceTest`. Chạy một hàm: `-Dtest=GraphServiceTest#limit`.
5. **Chạy hết trước khi giao:** `mvn verify`. Lệnh này biên dịch, chạy mọi kiểm thử, soi lỗi bằng SpotBugs, đo độ phủ. Mất khoảng 7 phút.
6. Mở ứng dụng bấm thử tận tay.

Lỗi biên dịch hay gặp: dự án bật `-Werror`, nên **cảnh báo cũng là lỗi**. Đọc đúng dòng nó chỉ, sửa, đừng tắt cảnh báo.

## Muốn đổi X thì mở đâu

### Đổi một con số

| Con số | Ở đâu |
|---|---|
| Câu truy vấn chạy tối đa 30 giây, đọc 800 nghìn dòng, trả 1000 dòng | `application.properties`: `graph.query.direct.*`, đọc bởi [`QueryLimits`](execution/chay.md#querylimitsjava) |
| Việc nền chạy tối đa 10 phút | `graph.query.task.time` |
| Số việc nền chạy cùng lúc | `graph.task.workers` |
| Dung lượng file tải lên | `graph.ingest.upload-limit` |
| Phiên đăng nhập tự hết sau 30 phút | `server.servlet.session.timeout` |
| Giữ nhật ký 90 ngày | `graph.audit.keep` |
| Số đồ thị tối đa của một không gian | Hằng `MOST_GRAPHS` trong [`SpaceService`](catalog/dich-vu.md#spaceservicejava) |

Mọi dòng trong `application.properties` đổi được mà không cần sửa file: thêm `--graph.query.direct.time=60s` khi chạy, hoặc đặt biến môi trường `GRAPH_QUERY_DIRECT_TIME=60s`.

### Thêm một cột vào bảng SQL

1. Tạo file mới trong `src/main/resources/db/migration`, số kế tiếp: `V15__ten_viec.sql`. Viết `alter table … add column … default … not null;`. Phải có `default`, vì bảng đang có dữ liệu.
2. Thêm trường vào record của bảng đó. Trình biên dịch sẽ chỉ từng chỗ còn thiếu.
3. Khởi động lại. Flyway tự chạy file mới.

**Không bao giờ sửa file `V…` cũ.** Flyway nhớ mã kiểm của từng file đã chạy, sửa một chữ là máy chủ từ chối khởi động.

### Thêm một địa chỉ API

```java
@Audit("Tên việc, hiện trong nhật ký")   // bắt buộc, trừ GET
@Allow.SpaceAdmin                        // bắt buộc, đúng một nhãn
@PostMapping("/{graph}/viec-moi")
Object viecMoi(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    return service.viecMoi(graphs.get(space, graph), form.ten());
}
```

- Chọn nhãn quyền ở [Từ điển annotation](annotation.md#quyền). Nhãn cần `space`, `graph` thì tham số phải mang đúng hai tên đó.
- Trả về đối tượng thường. [`EnvelopeAdvice`](web/http.md#envelopeadvicejava) tự bọc.
- Báo lỗi bằng `check(điều kiện, "câu tiếng Việt")` hoặc `throw missing("…")`, trong [`DomainException`](shared/chung.md#domainexceptionjava). Đừng tự dựng mã HTTP.
- Quên nhãn nào thì `AllowTest` báo đỏ.

### Thêm một thuật toán

Đi từ vài đỉnh (chạy ngay):

1. Mở lớp cùng họ trong `algorithm/oltp`, ví dụ [`CommonNeighbors`](algorithm/tu-vai-dinh.md#commonneighborsjava).
2. Viết một hàm nhận `(GraphWalker walker, AlgorithmParameters params)`, trả về [`TraversalResult`](algorithm/may-duyet.md#traversalresultjava). Đi sang hàng xóm bằng [`GraphWalker`](algorithm/may-duyet.md#graphwalkerjava), đọc tham số bằng [`AlgorithmParameters`](algorithm/dich-vu.md#algorithmparametersjava).
3. Thêm một dòng `"ten_thuat_toan", CommonNeighbors::hamMoi` vào hàm `algorithms()`. Vậy là xong phía máy chủ, địa chỉ API tự có.
4. Khai biểu mẫu nhập ở `graph-ui/src/modules/algorithm/algorithmsForm/algorithms.js`, chữ ở `i18n/resources/*/modules/analysis.json`.

Trên toàn đồ thị (chạy nền): làm y như vậy trong `algorithm/olap`, hàm nhận [`AlgorithmRun`](algorithm/may-toan-do-thi.md#algorithmrunjava), trả về [`AlgorithmOutcome`](algorithm/may-toan-do-thi.md#algorithmoutcomejava). Xem [`PageRank`](algorithm/toan-do-thi.md#pagerankjava) làm mẫu.

### Thêm một hàm cho Cypher

Một dòng trong khối `static` của [`Functions`](query/gia-tri.md#functionsjava):

```java
one("daodau", value -> -((Number) value).doubleValue());
```

`one` là hàm một tham số và tự trả null khi nhận null. Nhiều tham số thì dùng `define(tên, ít nhất, nhiều nhất, hàm)`. Viết bài thử trong `CypherTest`.

### Đọc thêm một loại nguồn dữ liệu

1. Thêm giá trị vào enum `Type` trong [`Source`](ingest/noi-nguon.md#sourcejava).
2. Viết lớp `…Source` có `@Component`, thực hiện năm hàm của interface đó. [`FileSource`](ingest/noi-nguon.md#filesourcejava) là mẫu dễ nhất.
3. Mọi địa chỉ mạng phải qua [`AllowedHosts`](ingest/noi-nguon.md#allowedhostsjava), nếu không người dùng sẽ bắt máy chủ gọi hộ vào mạng nội bộ.

### Thêm một loại việc chạy nền

Viết lớp `@Component` thực hiện [`TaskHandler`](task/tac-vu.md#taskhandlerjava): `type()` là tên, `run()` là việc. Nhớ câu trong lời giải thích của nó: máy tắt giữa chừng thì việc **chạy lại từ đầu**, nên chạy hai lần phải ra kết quả như một lần.

### Làm một việc khi đồ thị bị tạo, chép, xóa

Viết hàm `@EventListener` ở module của bạn, nhận [`GraphCreated`](catalog/hop-dong.md#graphcreatedjava), [`GraphCloned`](catalog/hop-dong.md#graphclonedjava) hoặc [`GraphDeleted`](catalog/hop-dong.md#graphdeletedjava). Module nào có bảng gắn với `graph_id` thì **bắt buộc** nghe `GraphDeleted`, nếu không bảng đó đầy rác mãi.

### Đổi lời dặn cho AI

Các file `.txt` trong `src/main/resources/ai`, mỗi file một việc. Đổi xong thì hỏi thử vài câu quen thuộc để so: mô hình nhạy với từng chữ.

## Khi có lỗi

### Người dùng báo lỗi, tìm nguyên nhân theo thứ tự

1. **Câu báo lỗi trên màn hình.** Tìm nguyên văn câu đó trong mã, ra ngay dòng ném lỗi.
2. **Trang Vận hành → Nhật ký**: ai, việc gì, lúc nào, có thành không.
3. **Cửa sổ máy chủ.** Lỗi do người dùng gõ sai thì không in gì. Chỉ lỗi thật mới có dòng `ERROR` kèm vết. Đọc vết từ trên xuống, dừng ở dòng đầu tiên có `vn.graphplatform`.
4. **Chạy lại trong kiểm thử**: viết bài thử tái hiện đúng lỗi đó rồi mới sửa.

### Mã HTTP nói gì

| Mã | Nghĩa | Thường do |
|---|---|---|
| 400 | Dữ liệu gửi lên sai | `check(…)` hoặc `bad(…)` |
| 401 | Chưa đăng nhập, hoặc phiên đã hết | [`AccessFilter`](auth/api-va-bao-ve.md#accessfilterjava) |
| 403 | Không đủ quyền | Nhãn `@Allow` hoặc `forbidden(…)` |
| 404 | Không có thứ đó | `missing(…)` |
| 409 | Đụng với việc khác, trùng tên | `conflict(…)` |
| 429 | Máy đang quá bận | [`MemoryGuard`](operations/theo-doi.md#memoryguardjava), hàng đợi đầy |
| 500 | Lỗi của chương trình | Xem cửa sổ máy chủ, đây là việc của bạn |
| 502 | Dịch vụ bên ngoài không trả lời | SQL nguồn, Kafka, mô hình AI |

### Những sự cố hay gặp

| Hiện tượng | Vì sao | Làm gì |
|---|---|---|
| `release version 25 not supported` | Maven dùng Java cũ | Đặt lại `JAVA_HOME` trong cửa sổ đó |
| `Port 8080 was already in use` | Có chương trình khác ở cổng này | Đặt `GRAPH_PORT` khác. Đừng tắt chương trình lạ |
| Không khởi động, nói về `Validate failed: Migration checksum mismatch` | Có người sửa file `V…` cũ | Trả file về như cũ, viết file mới |
| Không khởi động, nói `No qualifying bean of type …` | Thiếu `@Component`/`@Service`, hoặc cài đặt đang tắt bean đó | Xem lớp được nhắc tên |
| Không khởi động, nói về file khóa của H2 hoặc RocksDB | Một bản khác đang chạy trên cùng thư mục `data` | Tắt bản kia |
| Quên mật khẩu `admin` | | Đăng nhập bằng một quản trị hệ thống khác rồi đặt lại. Không có ai khác thì phải khôi phục từ bản sao lưu |
| `@Transactional` hay `@Allow` không có tác dụng | Gọi hàm từ chính bên trong lớp, không đi qua lớp vỏ của Spring | Chuyển hàm sang lớp khác |
| Đổ đầy ổ đĩa | Kho cũ chờ dọn, nhiều bản sao lưu, file tải lên | Xem trang Vận hành, giảm số bản sao lưu giữ lại |

## Nâng thư viện

Phiên bản nằm trong `graph-server/pom.xml`. Làm **từng thư viện một**: đổi số, `mvn verify`, xanh rồi mới tới cái sau. Hai chỗ phải cẩn thận:

- **RocksDB, Lucene**: ghi file ra đĩa. Bản mới thường đọc được file cũ, nhưng ghi xong thì bản cũ không đọc lại được. Sao lưu trước.
- **TinkerPop**: lớp trong `query/gremlin` dựa vào các lớp bên trong của nó, đổi bản lớn là phải sửa.

## Sao lưu và khôi phục

Trên giao diện: **Vận hành → Sao lưu**. Có bản làm tay và bản theo lịch. Một bản sao lưu là một file zip gồm đỉnh, cạnh, schema, biến của **một đồ thị**. Tài khoản và quyền **không** nằm trong đó: chúng ở SQL, sao lưu bằng công cụ của PostgreSQL. Mã ở [`BackupService`](operations/sao-luu.md#backupservicejava).

Bản sao lưu chưa từng thử khôi phục thì chưa gọi là bản sao lưu. Mỗi tháng nên khôi phục thử một bản vào tên đồ thị khác.

## Trước khi mở cho nhiều người dùng

1. Dùng PostgreSQL thay cho H2: đặt `GRAPH_DB_URL`, `GRAPH_DB_USERNAME`, `GRAPH_DB_PASSWORD`.
2. Đặt sau một máy chủ HTTPS. Đừng mở thẳng cổng ra mạng.
3. Đặt `GRAPH_SECRET_KEY` và cất ở nơi khác với dữ liệu.
4. Bật sao lưu theo lịch, để thư mục sao lưu trên ổ đĩa khác.
5. Cần chạy liên tục thì dùng ba máy, xem module [`cluster`](cluster.md).

## Những điều nên biết là chưa có

- Dữ liệu của một đồ thị không chia được ra nhiều máy. Đồ thị phải vừa ổ đĩa của một máy.
- Máy phụ trong cụm không trả lời câu đọc, nó chuyển sang máy chính.
- Sao lưu luôn là bản đầy đủ, chưa có bản chỉ gồm phần thay đổi.
- Chưa có cổng Bolt, nên trình điều khiển của Neo4j không nối vào được. Chương trình khác dùng API HTTP.

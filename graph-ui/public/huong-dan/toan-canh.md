# Toàn cảnh: cả dự án trên một trang

Trang này là **cửa chính** của toàn bộ tài liệu. Đọc xong, bạn biết ba điều: dự án có những gì, học được những gì từ nó, và muốn biết sâu một chuyện thì mở trang nào.

Tài liệu gồm **115 trang, khoảng 764.000 từ** kể cả mã trích dẫn, chia ba nhóm ở cột bên trái: tìm hiểu phần mềm, học lập trình, và mã nguồn từng dòng. Danh sách đầy đủ ở [cuối trang](#9-danh-sách-mọi-trang).

## 1. Bạn đang cần gì

| Bạn là | Bắt đầu ở | Rồi tới |
|---|---|---|
| Người dùng, chỉ muốn làm được việc | [Làm theo từ đầu đến cuối](bat-dau.md) | [Hướng dẫn theo từng chức năng](huong-dan.md) |
| Muốn hiểu dữ liệu được cất ra sao | [Mô phỏng: dữ liệu đi đâu](mo-phong.md) | [Cơ sở dữ liệu và kho đồ thị](hoc/05-luu-tru.md) |
| Người mới học lập trình | [Mở đầu bộ bài học](hoc/00-mo-dau.md) | [Java cơ bản](hoc/01-java-co-ban.md), rồi đi theo thứ tự |
| Lập trình viên mới nhận dự án | [Kiến trúc tổng thể](kien-truc.md) | [Bản đồ mã nguồn](ma-nguon/ban-do.md), [Sổ tay bảo trì](ma-nguon/bao-tri.md) |
| Đang sửa một file mà không hiểu | [Tra tên file và địa chỉ API](ma-nguon/tra-cuu.md) | Trang của module chứa file đó |
| Người phải trình bày kiến trúc | [Slide thuyết trình](thuyet-trinh.md) | [Quyết định thiết kế](thiet-ke.md), [Hỏi nhanh, đáp nhanh](kien-truc.md#13-hỏi-nhanh-đáp-nhanh) |
| Muốn biết đúng luật của một chức năng | [Đặc tả chi tiết](dac-ta.md) | Trang mã nguồn của module đó |
| Chuẩn bị phỏng vấn backend | [Bản đồ kiến thức](hoc/ban-do-kien-thuc.md) | Phần "Nhớ lại nhanh" cuối mỗi bài học |
| Người cài và nuôi máy chủ | [Công cụ làm việc](hoc/14-cong-cu.md) | [Kiểm thử và vận hành](hoc/11-kiem-thu-van-hanh.md) |

## 2. Dự án này là gì

**Một câu:** đây là một **cơ sở dữ liệu đồ thị** có giao diện web tiếng Việt, tự viết bằng Java.

Cơ sở dữ liệu thường cất dữ liệu trong bảng. Cơ sở dữ liệu đồ thị cất dữ liệu thành **đỉnh** và **cạnh**:

```text
(An, 25 tuổi) ──quen, từ năm 2020──> (Bình, 30 tuổi) ──làm ở──> (Công ty Sao Mai)
```

Cách cất này hợp với những câu hỏi về **mối quan hệ**: ai quen ai, tiền đi vòng qua những tài khoản nào, hai người lạ nối với nhau qua ai. Với bảng, mỗi bước quan hệ là một lần nối bảng. Với đồ thị, mỗi bước chỉ là đi theo một cạnh.

Trên cái lõi đó, dự án có thêm mọi thứ một sản phẩm thật cần: đăng nhập, phân quyền, nhập dữ liệu, hỏi bằng tiếng Việt, sao lưu, chạy nhiều máy.

| Con số | |
|---|---|
| Mã máy chủ | 696 file Java, khoảng 65.000 dòng, 15 module |
| Địa chỉ API | 199 |
| Bảng SQL | 31 |
| Luật nghiệp vụ được viết ra và canh bằng kiểm thử | 146 |
| Bài kiểm thử tự động của máy chủ | hơn 1.100 |
| Thuật toán đồ thị | 57 mục chọn được trên giao diện |
| Ngôn ngữ truy vấn | 2: Cypher (tự viết bộ máy) và Gremlin (nối với Apache TinkerPop) |

Giao diện được sửa từ Hubble, phần giao diện mã mở của Apache HugeGraph. Toàn bộ máy chủ là mã tự viết.

## 3. Cả hệ thống trong một hình

![Người dùng, chương trình khác và trợ lý AI ở bên trái; phần mềm ở giữa; dịch vụ bên ngoài ở bên phải; ba nơi cất dữ liệu ở dưới](hinh/tong-the.svg)

Giải thích từng khối ở [Kiến trúc tổng thể, mục 3](kien-truc.md#3-nhìn-từ-ngoài-vào). Ba điều đủ nhớ:

1. **Chỉ có một chương trình** để chạy. Nó chứa cả giao diện, cả máy chủ, cả kho dữ liệu RocksDB.
2. **Có hai nơi cất dữ liệu.** Đỉnh và cạnh nằm trong RocksDB. Mọi thứ còn lại, như tài khoản hay cấu trúc, nằm trong bảng SQL.
3. **Mọi thứ nối ra ngoài đều tắt sẵn**: mô hình AI, Kafka, Redis, đăng nhập công ty.

Tên của kiến trúc này là **Modular Monolith**: một chương trình, bên trong chia thành module có ranh giới thật.

## 4. Mười lăm module, mỗi module giải một bài toán

Đây là phần quan trọng nhất của trang. Mỗi module trả lời ba câu: *bài toán gì*, *giải bằng cách nào*, *học được gì từ đó*.

### `catalog`: có những đồ thị nào

- **Bài toán.** Mỗi phòng ban có nhiều đồ thị. Phải tạo, nhân bản, xóa được mà người đang đọc không bị cắt ngang.
- **Cách giải.** Danh mục nằm trong SQL, mỗi đồ thị trỏ tới một kho RocksDB. Xóa trắng một đồ thị là **trỏ sang kho mới**, kho cũ được dọn sau.
- **Học được.** Giao dịch SQL, sự kiện trong Spring, bộ nhớ đệm không bao giờ cũ.
- **Đọc.** [Module catalog](ma-nguon/catalog.md), luật GRA ở [Đặc tả](dac-ta.md).

### `schema`: trong đồ thị được có những gì

- **Bài toán.** Nếu ai muốn ghi gì cũng được thì một tháng sau có `tuoi`, `Tuổi` và `age` cùng nghĩa.
- **Cách giải.** Khai báo trước loại đỉnh, loại cạnh, thuộc tính, chỉ mục. Mỗi lần đổi được kiểm qua một bản nháp, đúng hết mới lưu.
- **Học được.** Mô hình hóa dữ liệu, tách luật khỏi SQL, phiên bản của cấu trúc.
- **Đọc.** [Module schema](ma-nguon/schema.md), [Hướng dẫn: năm từ cần biết](huong-dan.md#2-năm-từ-cần-biết).

### `store`: ghi byte xuống đĩa

- **Bài toán.** Ghi nhanh, đọc nhanh, mất điện không hỏng dữ liệu, người đọc không phải chờ người ghi.
- **Cách giải.** Dùng thư viện RocksDB, bọc lại thành kho, giao dịch và ảnh chụp cho dễ dùng và khó dùng sai.
- **Học được.** Cây LSM, mã hóa thứ tự byte, ảnh chụp, chốt hai pha, gọi thư viện C++ từ Java.
- **Đọc.** [Module store](ma-nguon/store.md), [Bài 5](hoc/05-luu-tru.md).

### `graphdata`: thêm, sửa, xóa, tìm đỉnh và cạnh

- **Bài toán.** Một cạnh phải tìm được từ cả hai đầu, theo loại, theo từng chỉ mục, và không bao giờ có chỗ này ghi rồi mà chỗ kia chưa.
- **Cách giải.** Một cạnh thành vài dòng trong RocksDB, ghi cùng một giao dịch. Mọi lần ghi đi qua đúng một lớp.
- **Học được.** Thiết kế khóa, chỉ mục, phân quyền ở tầng dữ liệu, hạn dùng, xử lý hai người ghi cùng lúc.
- **Đọc.** [Module graphdata](ma-nguon/graphdata.md), [Cốt lõi trên đĩa](cot-loi.md).

### `query`: hiểu và chạy câu truy vấn

- **Bài toán.** Người dùng gõ một dòng chữ. Máy phải hiểu, chọn đường ít tốn nhất, chạy, và dừng đúng lúc.
- **Cách giải.** Cắt câu thành từ, dựng cây, kiểm nghĩa, lập kế hoạch theo chi phí, rồi đẩy từng dòng qua một dây chuyền.
- **Học được.** Cách một ngôn ngữ được đọc và chạy, bộ tối ưu truy vấn, chạy song song mà kết quả không đổi.
- **Đọc.** [Module query](ma-nguon/query.md), [Bài 7](hoc/07-truy-van.md).

### `algorithm`: câu hỏi phải nhìn cả mạng lưới

- **Bài toán.** Ai quan trọng nhất? Có những nhóm nào? Tiền có chạy vòng không?
- **Cách giải.** 57 thuật toán, chia hai kiểu: đi từ vài đỉnh (trả lời ngay) và quét cả đồ thị (chạy nền).
- **Học được.** BFS, Dijkstra, PageRank, chia cộng đồng, cất đồ thị gọn trong bộ nhớ, chia việc cho nhiều nhân.
- **Đọc.** [Module algorithm](ma-nguon/algorithm.md), [Bài 6](hoc/06-thuat-toan.md), [Lý thuyết đồ thị từ đầu](hoc/13-do-thi.md).

### `execution`: không để một việc giết cả máy chủ

- **Bài toán.** Một câu truy vấn viết vụng có thể đọc cả tỷ cạnh.
- **Cách giải.** Câu nào cũng chạy trong một ngân sách: bao nhiêu giây, bao nhiêu lần đọc, bao nhiêu bộ nhớ. Hết ngân sách thì dừng.
- **Học được.** Bể luồng, hàng đợi, hủy một việc đang chạy.
- **Đọc.** [Module execution](ma-nguon/execution.md).

### `task`: việc lâu thì chạy nền

- **Bài toán.** Nhập một triệu dòng mất vài phút. Trình duyệt không chờ được lâu như vậy, và máy có thể tắt giữa chừng.
- **Cách giải.** Mỗi việc là một dòng trong SQL, có tiến độ, hủy được, và được làm lại sau khi máy khởi động.
- **Học được.** Hàng đợi bền, chạy lại an toàn, mang danh tính người dùng sang luồng khác.
- **Đọc.** [Module task](ma-nguon/task.md).

### `ingest`: đưa dữ liệu vào và báo thay đổi ra

- **Bài toán.** Dữ liệu thật nằm trong Excel, SQL, Kafka, và luôn có dòng hỏng.
- **Cách giải.** Năm loại nguồn cùng một giao diện đọc. Chỗ đang đọc được cất **cùng giao dịch** với dữ liệu, nên mất điện vẫn không trùng, không sót.
- **Học được.** ETL, dòng chảy dữ liệu, Kafka, Transactional Outbox, đổi khóa ngoại thành cạnh của đồ thị.
- **Đọc.** [Module ingest](ma-nguon/ingest.md), [Bài 9](hoc/09-du-lieu.md).

### `ai`: hỏi bằng tiếng Việt

- **Bài toán.** Mô hình ngôn ngữ hay bịa, và không được nhìn thứ người hỏi không được nhìn.
- **Cách giải.** Mô hình viết câu truy vấn, máy chủ kiểm rồi mới chạy, chỉ đọc, theo đúng quyền của người hỏi. Mọi câu trả lời kèm nguồn.
- **Học được.** Prompt, embedding, tìm kiếm trộn, RAG, công cụ cho trợ lý AI (MCP), người duyệt trước khi ghi.
- **Đọc.** [Module ai](ma-nguon/ai.md), [Bài 10](hoc/10-ai.md).

### `auth`: ai là ai, được làm gì

- **Bài toán.** Kế toán xem được hóa đơn nhưng không được thấy lương. Thu hồi quyền là phải mất ngay.
- **Cách giải.** Vai trò cho phép tới từng loại đỉnh, từng thuộc tính. Quyền được đọc lại ở mỗi yêu cầu và áp ngay tại chỗ đọc dữ liệu.
- **Học được.** Phiên, cookie, băm mật khẩu, token, JWT, OpenID Connect, phân quyền theo vai trò.
- **Đọc.** [Module auth](ma-nguon/auth.md), [Bài 12: web và bảo mật](hoc/12-web-va-bao-mat.md).

### `operations`: nuôi máy chủ

- **Bài toán.** Máy có khỏe không, hôm qua ai xóa đồ thị, lỡ tay thì lấy lại thế nào?
- **Cách giải.** Màn hình theo dõi, nhật ký mọi việc làm thay đổi dữ liệu, sao lưu trong lúc vẫn đang ghi.
- **Học được.** Số liệu vận hành, nhật ký kiểm toán, sao lưu nhất quán.
- **Đọc.** [Module operations](ma-nguon/operations.md), [Bài 11](hoc/11-kiem-thu-van-hanh.md).

### `cluster`: một máy chết mà không ai mất dữ liệu

- **Bài toán.** Ổ đĩa hỏng. Hoặc khó hơn: máy chính đứt mạng mà vẫn tưởng mình là máy chính.
- **Cách giải.** Ba máy cùng ghi một cuốn nhật ký, quá nửa đồng ý mới tính là xong (thuật toán Raft, qua thư viện Apache Ratis).
- **Học được.** Bầu máy chính, sao chép, chặn máy chính cũ, đọc đúng bản mới nhất.
- **Đọc.** [Module cluster](ma-nguon/cluster.md), [Bài 8](hoc/08-phan-tan.md).

### `web`: mọi câu trả lời cùng một khuôn

- **Bài toán.** 199 địa chỉ mà mỗi nơi báo lỗi một kiểu thì giao diện không viết nổi.
- **Cách giải.** Một chỗ bọc kết quả, một chỗ đổi lỗi thành mã HTTP, một chỗ từ chối khi sắp hết bộ nhớ.
- **Học được.** Spring MVC từ bên trong, đẩy tin dần về trình duyệt.
- **Đọc.** [Module web](ma-nguon/web.md).

### `shared`: những mảnh nhỏ ai cũng dùng

- **Bài toán.** Lỗi, phân trang, mã hóa, đặt tên: viết một lần, dùng khắp nơi.
- **Cách giải.** Chín file nhỏ, không phụ thuộc module nào.
- **Học được.** Thiết kế ngoại lệ, mã hóa đối xứng, ghi gom theo nhóm.
- **Đọc.** [Module shared](ma-nguon/shared.md).

**Ai được gọi ai?** Module đứng trên được gọi module đứng dưới, không ngược lại. Có một bài kiểm thử đọc toàn bộ mã để canh luật này. Hình và lý do ở [Quyết định thiết kế](thiet-ke.md#miền-nào-được-gọi-miền-nào).

## 5. Một cú bấm đi qua những đâu

Bạn thêm cạnh "An quen Bình" trên màn hình rồi bấm **Lưu**. Mười chặng, mỗi chặng là một mảng kiến thức:

| # | Chuyện xảy ra | Module | Kiến thức | Học ở |
|---|---|---|---|---|
| 1 | Trình duyệt gửi một yêu cầu HTTP kèm cookie | giao diện | HTTP, JSON, cookie | [Bài 12](hoc/12-web-va-bao-mat.md) |
| 2 | Kiểm địa chỉ mạng, phiên, quyền trên đồ thị | `auth` | Xác thực, phân quyền | [Bài 12](hoc/12-web-va-bao-mat.md) |
| 3 | Đổi JSON thành đối tượng Java | `web` | Spring MVC, record | [Bài 3](hoc/03-spring.md), [Bài 1](hoc/01-java-co-ban.md) |
| 4 | Mở một phiên ghi | `graphdata` | Giao dịch | [Bài 5](hoc/05-luu-tru.md) |
| 5 | Đối chiếu với khai báo: loại `quen` có thật không, `từ_năm` có phải số không | `schema` | Mô hình hóa dữ liệu | [Bài 13](hoc/13-do-thi.md) |
| 6 | Giữ hai đỉnh An và Bình để không ai xóa mất giữa chừng | `store` | Khóa, tranh chấp | [Bài 2](hoc/02-java-nang-cao.md) |
| 7 | Ghi dòng xuôi, dòng ngược, dòng chỉ mục cùng lúc | `store` | RocksDB, mã hóa khóa | [Bài 5](hoc/05-luu-tru.md) |
| 8 | Chạy nhiều máy thì chờ quá nửa số máy ghi xong | `cluster` | Raft | [Bài 8](hoc/08-phan-tan.md) |
| 9 | Để lại một tin, gửi ra Kafka sau | `graphdata`, `ingest` | Outbox | [Bài 9](hoc/09-du-lieu.md) |
| 10 | Bọc câu trả lời, ghi nhật ký ai đã làm | `web`, `operations` | Interceptor | [Bài 3](hoc/03-spring.md) |

Đi theo từng file, từng hàm thì đọc [Bản đồ mã nguồn](ma-nguon/ban-do.md#đi-trọn-một-yêu-cầu-thêm-đỉnh-an).

## 6. Học được những kiến thức gì

Mười ba mảng. Trang [Bản đồ kiến thức](hoc/ban-do-kien-thuc.md) tách tiếp thành từng khái niệm, mỗi khái niệm có một câu giải nghĩa, chỗ dùng trong dự án và bài học tương ứng.

| Mảng | Vài thứ tiêu biểu | Học ở |
|---|---|---|
| Java cơ bản | Lớp, interface, record, sealed, generics, stream, ngoại lệ | [Bài 1](hoc/01-java-co-ban.md) |
| Java nâng cao | Luồng, khóa, luồng ảo, bộ nhớ, reflection | [Bài 2](hoc/02-java-nang-cao.md) |
| Hệ sinh thái Spring | DI, MVC, Security, Data JDBC, giao dịch, sự kiện, Actuator | [Bài 3](hoc/03-spring.md) |
| Kiến trúc phần mềm | SOLID, mẫu thiết kế, Modular Monolith, Hexagonal, DDD | [Bài 4](hoc/04-thiet-ke.md) |
| Cơ sở dữ liệu | SQL, chỉ mục, LSM, ACID, ảnh chụp, chốt hai pha | [Bài 5](hoc/05-luu-tru.md) |
| Lý thuyết đồ thị và mô hình hóa | Đỉnh, bậc, chiều, thành phần liên thông, bảng thành đồ thị | [Bài 13](hoc/13-do-thi.md) |
| Cấu trúc dữ liệu và thuật toán | O lớn, BFS, Dijkstra, PageRank, Louvain | [Bài 6](hoc/06-thuat-toan.md) |
| Bộ máy ngôn ngữ | Tách từ, cây cú pháp, tối ưu theo chi phí | [Bài 7](hoc/07-truy-van.md) |
| Hệ phân tán | Raft, đa số, chặn máy chính cũ, làm lại không sao | [Bài 8](hoc/08-phan-tan.md) |
| Kỹ thuật dữ liệu | ETL, CSV, Kafka, Outbox, đúng một lần | [Bài 9](hoc/09-du-lieu.md) |
| Kỹ thuật AI | Prompt, embedding, RAG, MCP, người duyệt | [Bài 10](hoc/10-ai.md) |
| Web và bảo mật | HTTP, cookie, phiên, JWT, OpenID Connect, phân quyền, các kiểu tấn công | [Bài 12](hoc/12-web-va-bao-mat.md) |
| Kiểm thử, công cụ, vận hành | JUnit, Maven, Git, gỡ lỗi, Docker, theo dõi | [Bài 11](hoc/11-kiem-thu-van-hanh.md), [Bài 14](hoc/14-cong-cu.md) |

## 7. Làm được những gì trên màn hình

Bốn khu, mười lăm màn hình. Mỗi nút, thuật toán, hàm Cypher và module đứng sau nằm ở trang [Mọi chức năng](chuc-nang.md).

| Khu | Màn hình |
|---|---|
| **Tra cứu** | Trang chủ, Tìm dữ liệu, Hỏi đáp |
| **Dữ liệu** | Danh sách đồ thị, Nhập dữ liệu, Nguồn dữ liệu, Mẫu cấu trúc, Tài liệu, Dựng đồ thị bằng AI |
| **Phân tích** | Truy vấn đồ thị, Thuật toán đồ thị, Tác vụ nền |
| **Quản trị** | Vận hành, Tài khoản và quyền, Mô hình AI |

## 8. Lộ trình đọc hết

Không cần đọc hết mới bắt đầu được việc. Nếu muốn hiểu trọn dự án, thứ tự này ít bị vấp nhất:

| Chặng | Đọc | Xong thì bạn làm được |
|---|---|---|
| 1 | [Làm theo từ đầu đến cuối](bat-dau.md), rồi [Mô phỏng](mo-phong.md) | Dùng thành thạo phần mềm |
| 2 | [Kiến trúc tổng thể](kien-truc.md), [Công nghệ](cong-nghe.md) | Vẽ lại được hình tổng thể ra giấy |
| 3 | Bài [1](hoc/01-java-co-ban.md), [12](hoc/12-web-va-bao-mat.md), [3](hoc/03-spring.md), [14](hoc/14-cong-cu.md) | Đọc được một controller và một service, tự chạy và gỡ lỗi |
| 4 | [Kiến trúc source](source.md), [Bản đồ mã nguồn](ma-nguon/ban-do.md), module [catalog](ma-nguon/catalog.md) | Sửa được một chức năng nhỏ |
| 5 | Bài [2](hoc/02-java-nang-cao.md), [5](hoc/05-luu-tru.md), [4](hoc/04-thiet-ke.md); module [store](ma-nguon/store.md), [graphdata](ma-nguon/graphdata.md) | Hiểu lõi của cơ sở dữ liệu |
| 6 | Bài [13](hoc/13-do-thi.md), [6](hoc/06-thuat-toan.md), [7](hoc/07-truy-van.md); module [query](ma-nguon/query.md), [algorithm](ma-nguon/algorithm.md) | Thêm được một hàm Cypher, một thuật toán |
| 7 | Bài [9](hoc/09-du-lieu.md), [10](hoc/10-ai.md), [8](hoc/08-phan-tan.md), [11](hoc/11-kiem-thu-van-hanh.md) | Nuôi được cả hệ thống |
| 8 | [Đặc tả](dac-ta.md), [Quyết định thiết kế](thiet-ke.md) | Trả lời được câu "vì sao lại làm như vậy" |

## 9. Danh sách mọi trang

### Tìm hiểu phần mềm

| Trang | Trả lời câu hỏi |
|---|---|
| Toàn cảnh | Trang bạn đang đọc |
| [Làm theo từ đầu đến cuối](bat-dau.md) | Đi trọn một vòng với một kho bán hàng nhỏ: đưa file vào, xem, hỏi, sửa, dọn |
| [Mô phỏng: dữ liệu đi đâu](mo-phong.md) | Một dòng trong kho thành những dòng nào trong RocksDB, rồi được đọc ra ra sao? Bấm từng bước |
| [Slide thuyết trình](thuyet-trinh.md) | Trình bày kiến trúc và lý do lựa chọn cho người khác thế nào? 24 trang kèm lời nói gợi ý |
| [Hướng dẫn theo từng chức năng](huong-dan.md) | Bấm vào đâu để làm được việc mình cần? Từng bước, có hình |
| [Mọi chức năng](chuc-nang.md) | Phần mềm làm được những gì, mã của từng chức năng ở đâu? |
| [Kiến trúc tổng thể](kien-truc.md) | Gồm những khối nào, khối nào nói chuyện với khối nào? |
| [Kiến trúc source code](source.md) | Thư mục nào chứa gì, muốn sửa thì mở đâu? |
| [Công nghệ sử dụng](cong-nghe.md) | Từng thư viện là gì, vì sao chọn, vì sao không chọn cái khác? |
| [Đặc tả chi tiết](dac-ta.md) | Từng miền phải làm gì, theo luật nào, API nào? |
| [Quyết định thiết kế](thiet-ke.md) | Vì sao lại làm như vậy, đo được nhanh chậm ra sao? |
| [Cốt lõi: đỉnh và cạnh trên đĩa](cot-loi.md) | Dữ liệu nằm thành những byte nào, đọc và ghi ra sao? |

### Học lập trình qua dự án

| Trang | Dạy |
|---|---|
| [Mở đầu](hoc/00-mo-dau.md) | Học gì, theo thứ tự nào, dựng đồ thị "An quen Bình" để thực hành |
| [Bản đồ kiến thức](hoc/ban-do-kien-thuc.md) | Hơn 280 khái niệm, mỗi cái một câu, kèm chỗ dùng và chỗ học |
| [1. Java cơ bản](hoc/01-java-co-ban.md) | Lớp, record, interface, collections, stream, ngoại lệ, chữ và byte |
| [2. Nhiều luồng và bộ nhớ](hoc/02-java-nang-cao.md) | Khóa, deadlock, luồng ảo, hủy việc, dọn rác |
| [3. Spring và Spring Boot](hoc/03-spring.md) | Từ một địa chỉ web tới một phương thức Java |
| [4. Thiết kế phần mềm](hoc/04-thiet-ke.md) | SOLID, mẫu thiết kế, chia miền |
| [5. Cơ sở dữ liệu và kho đồ thị](hoc/05-luu-tru.md) | SQL, RocksDB, từng byte của một cạnh |
| [6. Thuật toán đồ thị](hoc/06-thuat-toan.md) | Từ BFS tới Leiden, kèm mã thật |
| [7. Một câu hỏi chạy thế nào](hoc/07-truy-van.md) | Bên trong bộ máy Cypher |
| [8. Nhiều máy chủ](hoc/08-phan-tan.md) | Raft và những cái bẫy của hệ phân tán |
| [9. Đưa dữ liệu vào, báo thay đổi ra](hoc/09-du-lieu.md) | Nhập một triệu dòng mà không sợ mất điện |
| [10. Hỏi bằng AI](hoc/10-ai.md) | Prompt, tìm theo nghĩa, RAG, MCP |
| [11. Kiểm thử và vận hành](hoc/11-kiem-thu-van-hanh.md) | Làm sao biết nó đúng và còn đúng tháng sau |
| [12. Web và bảo mật](hoc/12-web-va-bao-mat.md) | HTTP, cookie, phiên, JWT, phân quyền, các kiểu tấn công |
| [13. Lý thuyết đồ thị từ đầu](hoc/13-do-thi.md) | Từ vựng, mô hình hóa, khi nào nên dùng đồ thị |
| [14. Công cụ làm việc](hoc/14-cong-cu.md) | Dòng lệnh, Git, gỡ lỗi, đọc vết lỗi, Docker, theo dõi |

### Mã nguồn: từng file, từng dòng

Mỗi module có một trang tổng quan. Các trang con giải thích từng file, từng hàm, từng annotation.

| Trang | Trang con |
|---|---|
| [Bắt đầu từ đây: bản đồ mã nguồn](ma-nguon/ban-do.md) |  |
| [Sổ tay bảo trì](ma-nguon/bao-tri.md) |  |
| [catalog: Không gian và đồ thị](ma-nguon/catalog.md) | [Hợp đồng, kiểu dữ liệu và sự kiện](ma-nguon/catalog/hop-dong.md); [API và dịch vụ](ma-nguon/catalog/dich-vu.md); [Luật và bảng SQL](ma-nguon/catalog/luat-va-bang.md) |
| [schema: Cấu trúc dữ liệu](ma-nguon/schema.md) | [Hợp đồng và sự kiện](ma-nguon/schema/hop-dong.md); [Loại đỉnh, loại cạnh, thuộc tính, chỉ mục](ma-nguon/schema/kieu.md); [Luật khi đổi cấu trúc](ma-nguon/schema/luat.md); [API, dịch vụ và bảng SQL](ma-nguon/schema/dich-vu.md); [Cấu trúc viết bằng câu lệnh](ma-nguon/schema/kich-ban.md) |
| [store: Kho RocksDB](ma-nguon/store.md) | [Kho, giao dịch và ảnh chụp](ma-nguon/store/kho.md); [Mã hóa byte và nhật ký thay đổi](ma-nguon/store/byte-va-nhat-ky.md) |
| [graphdata: Đỉnh và cạnh](ma-nguon/graphdata.md) | [Hợp đồng](ma-nguon/graphdata/hop-dong.md); [Kiểu dữ liệu](ma-nguon/graphdata/kieu.md); [API và dịch vụ](ma-nguon/graphdata/dich-vu.md); [Đổi đỉnh, cạnh thành byte](ma-nguon/graphdata/ma-hoa.md); [Đọc](ma-nguon/graphdata/doc.md); [Ghi](ma-nguon/graphdata/ghi.md); [Phiên làm việc](ma-nguon/graphdata/phien.md); [Chỉ mục và ô kết quả thuật toán](ma-nguon/graphdata/chi-muc.md); [Việc chạy nền và thay đổi chờ gửi](ma-nguon/graphdata/bao-tri.md) |
| [execution: Kiểm soát việc chạy](ma-nguon/execution.md) | [Hợp đồng, phiên có giới hạn và cách nối bảng](ma-nguon/execution/hop-dong.md); [Phần chạy](ma-nguon/execution/chay.md) |
| [task: Tác vụ nền](ma-nguon/task.md) | [Toàn bộ module](ma-nguon/task/tac-vu.md) |
| [query: Cypher và Gremlin](ma-nguon/query.md) | [Hợp đồng, API và dịch vụ](ma-nguon/query/hop-dong.md); [Lịch sử, câu đã lưu và tìm nhanh](ma-nguon/query/lich-su.md); [Cypher: đọc câu và kiểm tra nghĩa](ma-nguon/query/cu-phap.md); [Cypher: lập kế hoạch](ma-nguon/query/ke-hoach.md); [Cypher: đi tìm mẫu](ma-nguon/query/tim-mau.md); [Cypher: chạy](ma-nguon/query/chay.md); [Cypher: tính biểu thức và giá trị](ma-nguon/query/gia-tri.md); [Gremlin](ma-nguon/query/gremlin.md) |
| [algorithm: Thuật toán](ma-nguon/algorithm.md) | [API, dịch vụ và tham số](ma-nguon/algorithm/dich-vu.md); [Thuật toán đi từ vài đỉnh](ma-nguon/algorithm/tu-vai-dinh.md); [Máy đi trên đồ thị](ma-nguon/algorithm/may-duyet.md); [Quan trọng và cộng đồng](ma-nguon/algorithm/toan-do-thi.md); [Đường đi và cấu trúc](ma-nguon/algorithm/duong-di-va-cau-truc.md); [Máy chạy toàn đồ thị](ma-nguon/algorithm/may-toan-do-thi.md); [Vector và tìm mục giống](ma-nguon/algorithm/giong-nhau.md) |
| [ingest: Nhập dữ liệu](ma-nguon/ingest.md) | [Khai báo nguồn dữ liệu](ma-nguon/ingest/nguon-khai-bao.md); [Nối tới từng loại nguồn](ma-nguon/ingest/noi-nguon.md); [Đọc CSV, Excel, JSON](ma-nguon/ingest/dinh-dang.md); [Nạp vào đồ thị](ma-nguon/ingest/nap.md); [Việc nhập và lịch chạy](ma-nguon/ingest/viec-nhap.md); [Dựng đồ thị từ bảng](ma-nguon/ingest/tu-bang.md); [Gửi ra Kafka, xuất và dữ liệu mẫu](ma-nguon/ingest/ra-ngoai.md) |
| [ai: Trí tuệ nhân tạo](ma-nguon/ai.md) | [Cửa ra dịch vụ AI và cài đặt](ma-nguon/ai/cai-dat.md); [Viết câu truy vấn từ câu hỏi](ma-nguon/ai/viet-cau.md); [Trả lời câu hỏi](ma-nguon/ai/tra-loi.md); [Tài liệu và tìm trong tài liệu](ma-nguon/ai/tai-lieu.md); [Rút đỉnh, cạnh từ văn bản](ma-nguon/ai/rut-trich.md); [Công cụ cho trợ lý AI (MCP)](ma-nguon/ai/mcp.md) |
| [auth: Tài khoản và quyền](ma-nguon/auth.md) | [Hợp đồng, kiểu dữ liệu và sự kiện](ma-nguon/auth/hop-dong.md); [API và lớp bảo vệ](ma-nguon/auth/api-va-bao-ve.md); [Dịch vụ: đăng nhập, xét quyền, tài khoản](ma-nguon/auth/dich-vu.md); [Luật, bảng SQL và máy chủ của công ty](ma-nguon/auth/luat-va-bang.md) |
| [operations: Vận hành](ma-nguon/operations.md) | [Phần dùng chung và cấu hình web](ma-nguon/operations/dung-chung.md); [Nhật ký](ma-nguon/operations/nhat-ky.md); [Sao lưu và khôi phục](ma-nguon/operations/sao-luu.md); [Theo dõi và bảo vệ bộ nhớ](ma-nguon/operations/theo-doi.md) |
| [cluster: Nhiều máy chủ](ma-nguon/cluster.md) | [Hợp đồng, cài đặt và chế độ một máy](ma-nguon/cluster/mot-may.md); [Raft: thống nhất giữa các máy](ma-nguon/cluster/raft.md); [Chuyển yêu cầu sang máy chính](ma-nguon/cluster/chuyen-tiep.md) |
| [web: Hạ tầng HTTP](ma-nguon/web.md) | [Toàn bộ module](ma-nguon/web/http.md) |
| [shared: Dùng chung](ma-nguon/shared.md) | [Toàn bộ module](ma-nguon/shared/chung.md) |
| [Từ điển annotation](ma-nguon/annotation.md) |  |
| [Từ điển thư viện](ma-nguon/thu-vien.md) |  |
| [Cài đặt, bảng SQL, lời dặn AI](ma-nguon/sql.md) |  |
| [Kiểm thử](ma-nguon/kiem-thu.md) |  |
| [Kiến trúc giao diện](ma-nguon/giao-dien.md) |  |
| [Tra tên file và địa chỉ API](ma-nguon/tra-cuu.md) |  |

## 10. Những gì chưa có

Biết trước để không đi tìm:

- Một đồ thị **không chia được ra nhiều máy**. Nó phải vừa ổ đĩa của một máy.
- Trong cụm, máy phụ **không trả lời câu đọc** mà chuyển sang máy chính.
- Sao lưu luôn là **bản đầy đủ**.
- Chưa có cổng Bolt, nên trình điều khiển của Neo4j không nối vào được. Chương trình khác gọi qua API HTTP.
- Docker và CI **có sẵn file nhưng chưa chạy lần nào**. Cụm ba máy mới chạy trên cùng một máy tính.
- Giao diện chỉ được giải thích ở mức kiến trúc và thư mục, xem [Kiến trúc giao diện](ma-nguon/giao-dien.md).

Bảng đầy đủ kèm lý do ở [Kiến trúc tổng thể, mục 12](kien-truc.md#12-những-gì-chưa-có) và [Đặc tả](dac-ta.md#chưa-đưa-vào-kế-hoạch).

# Kiến trúc tổng thể

Dành cho người mới, chưa biết gì về dự án. Đọc từ trên xuống mất khoảng 20 phút. Đọc xong bạn trả lời được: phần mềm này làm gì, gồm những khối nào, mỗi khối lo việc gì, và khi bấm một nút thì chuyện gì xảy ra bên trong.

Muốn biết mã nằm ở đâu thì đọc tiếp [Kiến trúc source code](/help/source). Muốn biết từng công nghệ là gì thì đọc [Công nghệ sử dụng](/help/technology).

## 1. Phần mềm này làm gì

Đây là một **cơ sở dữ liệu đồ thị**, kèm giao diện web để người không biết lập trình cũng dùng được.

Cơ sở dữ liệu thường gặp cất dữ liệu trong bảng. Cơ sở dữ liệu đồ thị cất **các thứ** và **đường nối giữa chúng**. Cùng một dữ liệu, hai cách cất:

![Cùng một dữ liệu, bên trái là bốn bảng, bên phải là ba vòng tròn nối với nhau](hinh/vi-du.svg)

Câu hỏi "bạn của bạn An là ai" ở dạng bảng phải ghép bảng `quen` với chính nó. Hỏi "bạn của bạn của bạn" thì ghép thêm lần nữa, càng đi xa càng chậm. Ở dạng đồ thị thì chỉ việc đứng ở An rồi đi theo đường nối.

Vì vậy đồ thị hợp với những câu hỏi về **quan hệ**: ai liên quan tới ai, tiền đi qua những tài khoản nào, hai người có điểm gì chung. Còn việc cộng sổ hay in hóa đơn thì cơ sở dữ liệu bảng vẫn hợp hơn.

## 2. Vài từ cần biết trước

Mười từ này xuất hiện ở khắp nơi, trên màn hình lẫn trong mã.

| Từ | Nghĩa | Ví dụ |
|---|---|---|
| **Đỉnh** (vertex) | Một thứ có thật | An, Bình, công ty Sao Mai |
| **Cạnh** (edge) | Một đường nối, luôn có chiều | An → quen → Bình |
| **Thuộc tính** (property) | Thông tin ghi trên đỉnh hoặc cạnh | tuổi 30; quen từ 2020 |
| **Loại** (label) | Đỉnh hay cạnh này thuộc nhóm nào | người, công ty; quen, làm ở |
| **Cấu trúc** (schema) | Bản khai báo: có những loại nào, mỗi loại có thuộc tính gì | "người có tên và tuổi, tuổi là số" |
| **Chỉ mục** (index) | Bảng tra cho nhanh, như mục lục cuối sách | tìm người theo tuổi |
| **Đồ thị** (graph) | Một bộ dữ liệu hoàn chỉnh | "Con người 360" |
| **Không gian** (graph space) | Ngăn chứa nhiều đồ thị, có thành viên riêng | phòng Kinh doanh |
| **Truy vấn** (query) | Câu hỏi viết bằng ngôn ngữ của máy: Gremlin hoặc Cypher | `MATCH (n:người) RETURN n` |
| **Giao dịch** (transaction) | Nhiều thay đổi gom làm một: được hết hoặc không được gì | thêm An, Bình và cạnh nối cùng lúc |

## 3. Nhìn từ ngoài vào

Đây là toàn bộ hệ thống trong một hình. Mỗi số vàng là một khối, giải thích ở bảng ngay dưới.

![Người dùng, chương trình khác và trợ lý AI ở bên trái; phần mềm ở giữa; dịch vụ bên ngoài ở bên phải; ba nơi cất dữ liệu ở dưới](hinh/tong-the.svg)

| Số | Khối | Làm gì | Thử hình dung như |
|---|---|---|---|
| 1 | Giao diện web | Các trang bạn đang xem. Chạy trong trình duyệt, tự nó không giữ dữ liệu | Quầy lễ tân |
| 2 | Cổng vào | Kiểm tra bạn là ai, được làm gì, rồi mới cho đi tiếp | Bảo vệ ở cổng |
| 3 | Lõi đồ thị | Cất đỉnh và cạnh, trả lời câu hỏi, chạy thuật toán | Kho hàng và người thủ kho giỏi |
| 4 | Phần hỗ trợ | Nhập dữ liệu, hỏi AI, sao lưu, theo dõi | Các phòng ban khác |
| 5 | Phần kỹ thuật | Đọc ghi ổ đĩa, canh giờ, giữ nhiều máy giống nhau | Điện, nước, thang máy của tòa nhà |
| 6 | RocksDB | Nơi cất đỉnh và cạnh | Kho chính |
| 7 | H2 hoặc PostgreSQL | Nơi cất mọi thứ còn lại: tài khoản, quyền, cấu trúc, việc đang chạy | Tủ hồ sơ |
| 8 | Thư mục trên ổ đĩa | File tải lên, bản sao lưu | Phòng để đồ |

Ba điều đáng nhớ:

- **Khối 1 tới 5 là một chương trình duy nhất.** Tải về một file `.jar`, chạy bằng một lệnh là đủ, không phải cài thêm máy chủ nào.
- **Khối 6 cũng nằm trong chương trình đó.** RocksDB là một thư viện, không phải phần mềm cài riêng.
- **Mọi thứ nét đứt đều tắt sẵn.** Không bật AI, không có Kafka thì phần mềm vẫn chạy đủ các việc chính.

## 4. Kiến trúc này tên là gì

Tên là **Modular Monolith**, tiếng Việt là *nguyên khối chia miền*. Nhìn cạnh hai kiểu hay gặp khác thì dễ hiểu hơn:

![So sánh nguyên khối thường, nguyên khối chia miền và nhiều dịch vụ nhỏ](hinh/ba-kieu.svg)

- **Nguyên khối** nghĩa là chỉ có một chương trình để chạy, để cài, để theo dõi.
- **Chia miền** nghĩa là bên trong ngăn thành nhiều phần theo nghiệp vụ. Mỗi phần có một "cửa" công khai. Phần khác muốn nhờ việc thì phải qua cửa đó, không được thò tay vào trong.

**Vì sao không tách thành nhiều dịch vụ nhỏ (microservices)?** Một câu truy vấn có thể đọc hàng trăm nghìn cạnh. Đọc trong cùng chương trình thì mỗi lần mất vài phần triệu giây. Nếu phần truy vấn và phần cất dữ liệu nằm ở hai dịch vụ, mỗi lần đọc thành một lần gọi qua mạng, chậm hơn hàng trăm lần.

**Vì sao không để một khối không chia?** Lúc đầu nhanh, nhưng khi có 65.000 dòng thì sửa một chỗ hỏng chỗ khác. Ở đây ranh giới được máy canh: mỗi lần chạy kiểm thử, một công cụ đọc toàn bộ mã và báo lỗi nếu có chỗ gọi tắt.

## 5. Mười miền và năm phần kỹ thuật

"Miền" là một mảng nghiệp vụ. Tên tiếng Việt in đậm, tên trong mã ở dòng cuối của mỗi ô.

![Mười miền xếp thành bốn nhóm: cất giữ, khai thác, đưa vào và trông coi, bảo vệ; bên dưới là năm phần kỹ thuật](hinh/cac-mien.svg)

### Nhóm A: cất giữ

| Miền | Trả lời câu hỏi | Bạn gặp nó ở màn hình |
|---|---|---|
| Danh sách đồ thị, `catalog` | Có những không gian và đồ thị nào, đồ thị này nằm ở kho nào | Danh sách đồ thị, Không gian |
| Cấu trúc, `schema` | Đồ thị này có những loại đỉnh, loại cạnh, thuộc tính nào | Cấu trúc dữ liệu |
| Dữ liệu, `graphdata` | An có những thông tin gì, An nối với ai | Xem dữ liệu, thêm và sửa đỉnh |

### Nhóm B: khai thác

| Miền | Trả lời câu hỏi | Bạn gặp nó ở màn hình |
|---|---|---|
| Truy vấn, `query` | Câu Gremlin hoặc Cypher này cho kết quả gì | Truy vấn, Tìm dữ liệu |
| Thuật toán, `algorithm` | Ai quan trọng nhất, có những nhóm nào, đường ngắn nhất là gì | Thuật toán đồ thị, Tìm người giống |
| Trợ lý AI, `ai` | Câu hỏi bằng tiếng Việt này trả lời thế nào | Hỏi đáp, Tài liệu, Dựng đồ thị từ văn bản |

### Nhóm C: đưa vào và trông coi

| Miền | Lo việc | Bạn gặp nó ở màn hình |
|---|---|---|
| Nhập dữ liệu, `ingest` | Đọc Excel, CSV, cơ sở dữ liệu, Kafka rồi biến thành đỉnh và cạnh | Thêm dữ liệu |
| Việc chạy nền, `task` | Giữ những việc mất vài phút trở lên, có tiến độ, dừng được | Tác vụ |
| Vận hành, `operations` | Theo dõi máy chủ, sao lưu, ghi lại ai đã làm gì | Quản trị → Vận hành |

### Nhóm D: bảo vệ

| Miền | Lo việc | Bạn gặp nó ở màn hình |
|---|---|---|
| Tài khoản và quyền, `auth` | Đăng nhập, vai trò, ai được thấy loại dữ liệu nào | Đăng nhập, Tài khoản và quyền |

### Năm phần kỹ thuật

Người dùng không thấy chúng, nhưng miền nào cũng dựa vào.

| Phần | Lo việc | Nếu thiếu thì sao |
|---|---|---|
| Đọc ghi ổ đĩa, `store` | Nơi duy nhất nói chuyện với RocksDB | Dùng sai RocksDB có thể sập cả chương trình, nên chỉ để một chỗ được dùng |
| Chạy có giới hạn, `execution` | Mỗi câu chỉ được chạy bấy nhiêu giây, đọc bấy nhiêu lần | Một câu viết dở làm treo máy chủ của mọi người |
| Nhiều máy chủ, `cluster` | Giữ ba máy có dữ liệu giống nhau | Một máy hỏng là ngừng hoạt động |
| Khuôn HTTP, `web` | Mọi câu trả lời cùng một dạng, mọi lỗi cùng một cách báo | Giao diện phải xử lý mỗi nơi một kiểu |
| Đồ dùng chung, `shared` | Kiểu dữ liệu nhỏ ai cũng cần: lỗi, phân trang | Mỗi miền viết lại một lần |

## 6. Theo chân một việc

Đọc tên khối thì khó nhớ. Đi theo một việc từ đầu tới cuối thì dễ hơn. Dưới đây là bốn việc hay làm nhất.

### Việc 1: chạy một câu truy vấn

Bạn gõ câu này ở trang Truy vấn rồi bấm **Chạy**. Nghĩa của nó: tìm những người mà An quen.

```
MATCH (a:người {tên: 'An'})-[:quen]->(b) RETURN b
```

![Bảy bước của một câu truy vấn, từ trình duyệt tới ổ đĩa rồi quay lại](hinh/cau-truy-van.svg)

| Bước | Chuyện gì xảy ra | Nếu không ổn |
|---|---|---|
| 1. Cổng vào | Nhìn phiên đăng nhập hoặc token để biết bạn là ai | Báo "Bạn chưa đăng nhập" |
| 2. Nơi nhận | Hỏi `auth` xem bạn có được đọc đồ thị này không | Báo "Bạn không có quyền" |
| 3. Người canh giờ | Xếp chỗ cho câu này, đặt đồng hồ 30 giây | Quá giờ thì dừng câu và báo lý do |
| 4. Bộ máy Cypher | Đọc câu, soát tên, chọn cách làm, chạy | Gõ sai thì chỉ đúng chỗ sai trong câu |
| 5. Phần đọc đỉnh và cạnh | Lấy dữ liệu, bỏ những gì bạn không được xem | Bạn thấy như thể thứ đó không tồn tại |
| 6. Phần đọc ổ đĩa | Nhảy tới đúng chỗ của An rồi đọc một mạch | |
| 7. Kết quả | Trả về bảng, hình và JSON | |

**Bước 4 chọn cách làm nghĩa là gì?** Có hai cách tìm. Cách một: tìm An trước, rồi xem An quen ai. Cách hai: xét từng người trong đồ thị, xem người đó có được An quen không. Kết quả như nhau, nhưng cách một chỉ đọc vài dòng, cách hai phải đọc hết. Bộ máy ước tính số dòng phải đọc của từng cách rồi chọn cách ít nhất.

### Việc 2: thêm một cạnh

Bạn nối An với Bình bằng quan hệ "quen".

![Sáu bước trong một giao dịch ghi, rồi tới RocksDB, máy chủ khác và Kafka](hinh/mot-lan-ghi.svg)

Vì sao một cạnh mà phải ghi nhiều bảng?

- **`OUT` và `IN`**: cùng một cạnh ghi hai lần. Hỏi "An quen ai" thì đọc `OUT`, hỏi "ai quen An" thì đọc `IN`. Tốn gấp đôi chỗ để đi chiều nào cũng nhanh.
- **`LABEL`, `INDEX`, `EXPIRY`**: các bảng tra cho nhanh. Ví dụ `INDEX` để tìm mọi quan hệ bắt đầu từ năm 2020.

Tất cả nằm trong **một giao dịch**. Máy tắt ở bất cứ bước nào thì hoặc có đủ mọi dòng, hoặc không có dòng nào, không bao giờ có nửa cạnh. Màn hình chỉ báo xong khi ổ đĩa đã báo ghi xong.

### Việc 3: nhập một file Excel

![Nguồn dữ liệu, phần đề xuất cấu trúc, người dùng xem lại, rồi ghi từng đợt](hinh/nhap-du-lieu.svg)

1. Bạn thả file vào trang **Thêm dữ liệu**.
2. Máy đọc thử rồi chỉ ra: cột nào không lặp nên làm khóa được, cột nào khớp với khóa của bảng khác, cột nào là ngày hay số.
3. Bạn chọn cột nào đúng là quan hệ, đặt tên cho nó rồi bấm dựng. Chưa bấm thì chưa có gì được ghi.
4. Máy ghi từng đợt một nghìn dòng. **Mỗi đợt ghi luôn cả chỗ đã đọc tới**, trong cùng một giao dịch. Nhờ vậy tắt máy giữa chừng rồi chạy tiếp thì không thiếu dòng nào và không dòng nào bị ghi hai lần.
5. Dòng hỏng, ví dụ ô tuổi ghi "ba mươi", được để riêng ra một file kèm lý do. Sửa rồi nhập lại chỉ những dòng đó.

### Việc 4: hỏi AI bằng tiếng Việt

![Câu hỏi đi qua phần hiểu câu hỏi, tìm trong đồ thị và tài liệu, đánh số nguồn, rồi mới tới mô hình AI](hinh/hoi-ai.svg)

Mô hình AI không biết gì về dữ liệu của bạn, nên phải **tìm trước, trả lời sau**. Cách này tên là RAG (Retrieval-Augmented Generation), áp dụng cho đồ thị thì gọi là GraphRAG.

1. Máy đọc câu hỏi, tìm các tên có trong đồ thị. Câu nào cần thì nhờ AI viết một câu truy vấn; máy chủ chạy câu đó ở chế độ **chỉ đọc**, với đúng quyền của bạn.
2. Song song, tìm trong tài liệu đã tải lên.
3. Những gì tìm được đánh số [1], [2]… rồi gửi cho mô hình cùng câu hỏi.
4. Mô hình viết câu trả lời, kèm số để bạn bấm vào kiểm lại.

AI không bao giờ tự ghi vào đồ thị. Khi dựng đồ thị từ văn bản, AI chỉ đưa ra đề xuất và chờ người duyệt.

## 7. Dữ liệu nằm ở đâu

Có ba nơi, mỗi nơi hợp với một loại dữ liệu.

| Nơi | Cất gì | Vì sao ở đây |
|---|---|---|
| **RocksDB**, mỗi đồ thị một thư mục | Đỉnh, cạnh, chỉ mục, kết quả thuật toán | Đọc "mọi cạnh của An" cực nhanh |
| **Bảng SQL**, H2 hoặc PostgreSQL, 31 bảng | Tài khoản, quyền, không gian, cấu trúc, việc nền, lịch sử, tài liệu | Dữ liệu nhỏ, nhiều ràng buộc, cần sửa đan xen |
| **Thư mục** `data/` | File tải lên, dòng hỏng, bản sao lưu, chỉ mục tìm trong tài liệu, khóa mã hóa | Là file nguyên vẹn, không cần tra bên trong |

### RocksDB cất một đồ thị ra sao

RocksDB giống một cuốn từ điển khổng lồ: mỗi mục có **khóa** và **nội dung**, và các mục luôn xếp theo thứ tự khóa. Cái hay nằm ở cách đặt khóa. Ví dụ ở đầu trang được cất thành (rút gọn):

```
VERTEX   1:An                               người, tuổi 30
VERTEX   1:Bình                             người, tuổi 27
VERTEX   2:Sao Mai                          công ty

OUT      1:An        làm ở   2:Sao Mai
OUT      1:An        quen    1:Bình         từ 2020

IN       1:Bình      quen    1:An           từ 2020
IN       2:Sao Mai   làm ở   1:An
```

Khóa của mọi cạnh đi ra từ An đều bắt đầu bằng `1:An`, nên chúng **nằm liền nhau**. Muốn biết An nối với ai thì nhảy tới `1:An` rồi đọc tiếp cho tới khi hết. Đồ thị có thêm một tỷ cạnh khác thì đoạn này vẫn chỉ có hai dòng.

## 8. Dữ liệu được bảo vệ thế nào

Mỗi yêu cầu phải qua đủ bốn cửa.

![Bốn cửa: địa chỉ mạng, bạn là ai, được làm việc này, được thấy gì](hinh/cac-lop-bao-ve.svg)

| Cửa | Ví dụ |
|---|---|
| 1. Địa chỉ mạng | Quản trị viên chỉ cho máy trong công ty vào. Để trống danh sách thì ai cũng vào được cửa này |
| 2. Bạn là ai | Người dùng trình duyệt có phiên đăng nhập. Chương trình dùng token `gp_…` hoặc JWT của công ty |
| 3. Được làm việc này | Người chỉ xem mà gọi địa chỉ xóa đỉnh thì bị từ chối |
| 4. Được thấy gì | Nhân viên y tế không được thấy loại "tài khoản" thì truy vấn, thuật toán và AI đều coi như loại đó không có |

**Vì sao cửa 4 nằm ở chỗ đọc dữ liệu, không nằm ở từng màn hình?** Có nhiều đường đọc: truy vấn, thuật toán, tìm kiếm, AI, xuất file. Kiểm ở từng đường thì sớm muộn cũng quên một đường. Kiểm ở chỗ đọc chung thì không đường nào lọt.

Ngoài ra: mật khẩu chỉ lưu dạng băm; mật khẩu của nguồn dữ liệu và khóa AI được mã hóa; máy chủ chỉ nối ra những địa chỉ đã cho phép; mỗi việc làm thay đổi dữ liệu đều để lại một dòng trong nhật ký.

## 9. Một máy hỏng thì sao

Mặc định phần mềm chạy trên một máy. Khi không được phép ngừng, chạy ba máy:

![Ba máy chủ, máy a là máy chính, máy b và c chuyển yêu cầu sang và nhận nhật ký](hinh/nhieu-may-chu.svg)

- Lúc nào cũng có đúng một **máy chính** làm mọi việc. Hai máy kia giữ bản sao đầy đủ và chuyển yêu cầu nhận được sang máy chính.
- Mỗi thay đổi được ghi vào một **nhật ký chung**. Có ít nhất hai trên ba máy ghi xong thì mới báo thành công. Nhờ vậy mất bất kỳ một máy nào, dữ liệu đã báo xong vẫn còn.
- Máy chính hỏng thì hai máy còn lại tự bầu máy mới. Trong lần thử, việc này mất khoảng 2,5 giây.

Cách bầu và ghi nhật ký này có tên là **Raft**. Dự án dùng thư viện Apache Ratis, không tự viết.

Chạy ba máy **không làm phần mềm nhanh hơn**: máy phụ chưa trả lời câu đọc, và mỗi máy giữ trọn dữ liệu chứ không chia ra.

## 10. Nối với hệ thống khác

| Cần gì | Dùng cách nào |
|---|---|
| Chương trình khác đọc, ghi đồ thị | REST API ở `/api/v1.3`, kèm token tạo ở **Hồ sơ của tôi**. Danh sách đầy đủ: bấm dấu **?** ở góc trên, chọn tài liệu API |
| Trợ lý AI như Claude Code dùng đồ thị | Giao thức MCP, chỉ đọc; quản trị viên bật ở trang Mô hình AI |
| Hệ thống khác biết ngay khi đồ thị đổi | Bật gửi thay đổi ra Kafka cho đồ thị đó |
| Lấy dữ liệu từ nơi khác | Trang **Thêm dữ liệu**: file, cơ sở dữ liệu, Kafka, HDFS |
| Đăng nhập bằng tài khoản công ty | OpenID Connect |
| Theo dõi bằng Prometheus, Grafana | Địa chỉ `/actuator/prometheus` |

Chưa có thư viện kết nối (driver) riêng và chưa nói được giao thức Bolt của Neo4j, nên chương trình khác gọi qua HTTP.

Ví dụ một lần gọi:

```
curl -H "Authorization: Bearer gp_..." \
     http://127.0.0.1:8080/api/v1.3/graphspaces/DEFAULT/graphs
```

Câu trả lời luôn có cùng một khuôn. Dữ liệu nằm trong `data`; có lỗi thì `message` nói lý do bằng tiếng Việt:

```json
{"status": 200, "data": {"records": [], "total": 0}, "message": "", "path": ""}
```

## 11. Chạy thật cần những gì

| Mức | Cần | Hợp với |
|---|---|---|
| **Thử** | Một máy có JDK 25. Dữ liệu SQL nằm trong một file H2 | Học, chạy thử, dùng một mình |
| **Dùng thật** | Thêm PostgreSQL, HTTPS ở phía trước, sao lưu theo lịch sang ổ đĩa khác | Một nhóm hoặc một công ty |
| **Không được ngừng** | Ba máy chủ, một PostgreSQL, một Redis, một ổ dùng chung | Hệ thống nhiều người phụ thuộc |

PostgreSQL và Redis nằm ngoài phần mềm này. Muốn chúng cũng không ngừng thì phải tự lo dự phòng cho chúng.

## 12. Những gì chưa có

Biết giới hạn từ đầu thì đỡ chọn nhầm.

- **Chưa chia một đồ thị ra nhiều máy.** Đồ thị phải vừa ổ đĩa của một máy; thuật toán trên cả đồ thị phải vừa bộ nhớ của một máy.
- **Máy phụ chưa trả lời câu đọc**, nên thêm máy không tăng tốc.
- **Sao lưu chép cả đồ thị mỗi lần**, chưa có kiểu chỉ chép phần mới.
- **Chưa thử** trên ba máy thật nối qua mạng, trên Linux, với Docker, với khóa thật của Claude hay OpenAI, với Keycloak hay Microsoft Entra thật.
- **Chưa đo so với** HugeGraph hay Neo4j trên cùng một máy, nên không nói được nhanh hơn hay chậm hơn.

## 13. Hỏi nhanh, đáp nhanh

Dùng khi phải trình bày cho người khác.

**Kiến trúc tên gì?** Modular Monolith: một ứng dụng Spring Boot, bên trong chia mười miền nghiệp vụ và năm phần kỹ thuật.

**Chia miền theo cái gì?** Theo nghiệp vụ, không theo lớp kỹ thuật. Mỗi miền giữ dữ liệu của mình, miền khác muốn sửa phải nhờ. Ý này lấy từ Domain-Driven Design, gọi là Bounded Context.

**Các miền nói chuyện với nhau thế nào?** Hai cách: gọi thẳng khi cần câu trả lời ngay, hoặc phát một sự kiện "vừa có việc này" để ai quan tâm thì tự làm phần mình.

**Lấy gì bảo đảm ranh giới?** Một kiểm thử đọc toàn bộ mã, gọi sai là báo lỗi. Công cụ là Spring Modulith và ArchUnit.

**Sao không dùng Neo4j luôn?** Mục đích là tự xây lõi. Ngoài ra bản miễn phí của Neo4j chỉ có một đồ thị trên một máy chủ, không sao lưu được khi đang chạy và không chạy nhiều máy.

**Có dùng mã của HugeGraph không?** Chỉ phần giao diện web, lấy từ Hubble rồi sửa lại và thêm tiếng Việt. Máy chủ viết mới hoàn toàn.

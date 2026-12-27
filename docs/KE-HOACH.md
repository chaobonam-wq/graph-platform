# Kế hoạch: nền tảng đồ thị tự xây

Bản 14, ngày 25/12/2026. Tên tạm: `graph-platform`.

Một nền tảng đồ thị có đủ chức năng như Apache HugeGraph, backend tự viết bằng Java và Spring Boot để luyện tay, giao diện tiếng Việt.

Tài liệu này là thứ tự làm. Cách chạy nằm ở [README.md](../README.md). Ba tài liệu đi kèm:

- [THIET-KE.md](THIET-KE.md): kiến trúc, các miền và ranh giới, Spring dùng vào việc gì.
- [DAC-TA.md](DAC-TA.md): từng miền giữ dữ liệu gì, theo luật nào, có API nào, khi nào thì xong.
- [COT-LOI.md](COT-LOI.md): cách lưu, đọc và ghi đỉnh, cạnh.

## 1. Quyết định

| Phần | Quyết định | Trạng thái |
|---|---|---|
| Giao diện | Lấy frontend React của Hubble (giấy phép Apache 2.0), thêm tiếng Việt. Đây là phần **duy nhất** lấy từ HugeGraph. Ngày 25/12/2026 đổi khung trang, màu sắc, phông chữ và cách vẽ hình 2D, 3D cho hợp với người Việt | Bạn đã chốt |
| Backend | Tự viết toàn bộ bằng Java và Spring Boot. Không dùng thư viện hay mã Java nào của HugeGraph | Bạn đã chốt |
| Kiến trúc | **Modular Monolith**: một ứng dụng, mười miền | Bạn đã chốt |
| Đỉnh và cạnh | Lõi lưu trữ tự viết trên RocksDB, không dùng Neo4j | Bạn đã chốt |
| Schema, tài khoản, tác vụ, lịch sử | Cơ sở dữ liệu quan hệ, đọc ghi bằng Spring Data JDBC. Mặc định là H2 trong một file, chạy thật thì dùng PostgreSQL | Bạn đã chốt |

## 2. Các pha

Mỗi pha xong là có màn hình dùng được, kèm kiểm thử tự động.

| Pha | Bạn thấy được gì | Miền |
|---|---|---|
| 1. Nền | Mở giao diện tiếng Việt, đăng nhập, tạo không gian và đồ thị, tạo schema, thêm đỉnh và cạnh, nạp dữ liệu mẫu | `auth`, `catalog`, `schema`, `task`, `graphdata`, `ingest` |
| 2. Truy vấn | Chạy Gremlin và Cypher, xem kết quả dạng hình, bảng và JSON, xem lịch sử, lưu câu hay dùng | `query` |
| 3. Thuật toán | Thuật toán đi từ vài đỉnh và trên toàn đồ thị, chạy nền, xem kết quả trên hình | `algorithm` |
| 4. Quản trị | Tài khoản, vai trò, quyền theo đồ thị và theo loại dữ liệu, giám sát, sao lưu khi đang chạy | `auth`, `operations` |
| 5. Nhập dữ liệu | File, cơ sở dữ liệu quan hệ, Kafka, HDFS, lịch chạy định kỳ | `ingest` |
| 6. Cụm và AI | Nhiều máy chủ dự phòng cho nhau (Raft); hỏi bằng tiếng Việt, hỏi đáp dựa trên đồ thị, dựng đồ thị từ văn bản | `operations`, `ai` |

### Đang ở đâu

**Cả sáu pha đã xong.** Lần kiểm tra toàn bộ gần nhất là ngày 26/12/2026: 1.135 bài kiểm thử máy chủ qua hết trên H2 và trên PostgreSQL, 2.224 bài kiểm thử giao diện qua hết. Độ phủ 94% số dòng, 83% số nhánh. Cùng ngày, sau khi mã được chia lại, mọi màn hình và mọi trang trợ giúp đã được mở lại bằng trình duyệt: không lỗi trang, không lời gọi API nào hỏng. Một luồng thật cũng đã chạy bằng nút bấm: tạo đồ thị, nhập Excel, tìm, truy vấn, thuật toán, sao lưu, khôi phục, xóa. Trên H2 có 4 bài bỏ qua vì chỉ dành cho PostgreSQL.

- Ngày 24/12/2026 mỗi miền có phần công khai riêng (`api`, `model`, `event`). Ngày 26/12/2026 mọi miền dùng chung một bộ thư mục (`web`, `application`, `domain`, `persistence`), và mã được định dạng lại cho dễ đọc. Xem [THIET-KE.md](THIET-KE.md), mục 4.
- Nhiều máy chủ: ba máy giữ dữ liệu giống nhau, một máy hỏng thì máy khác thay sau khoảng 2 đến 3 giây, không mất việc đã báo xong. Có màn hình xem các máy, đổi máy chính, thêm và bỏ máy. Mới thử bằng ba tiến trình trên một máy, chưa thử ba máy thật. Cách chạy ở [README.md](../README.md), cách hoạt động ở [THIET-KE.md](THIET-KE.md), mục 6.
- Gửi mỗi lần đổi đỉnh, cạnh ra Kafka để hệ thống khác biết, không mất tin khi Kafka hỏng hay khi đổi máy chính. Đã thử với Kafka thật.
- Đăng nhập bằng tài khoản công ty (OpenID Connect) và gọi API bằng JWT. Mới thử với máy chủ danh tính giả.
- Đã bỏ phần nhận API kiểu HugeGraph (ngày 24/12/2026): chỉ công cụ viết riêng cho HugeGraph mới cần, giao diện không dùng. Những chỗ khác HugeGraph ghi ở [DAC-TA.md](DAC-TA.md), mục 3.11.
- Phần AI có: hỏi bằng lời ra Gremlin hoặc Cypher, hỏi đáp có dẫn nguồn, tìm trong tài liệu, dựng đồ thị từ văn bản có người duyệt, gợi ý schema, máy chủ MCP. Đã thử với một mô hình thật chạy trên máy này (Qwen3.5 4B), kết quả ở [THIET-KE.md](THIET-KE.md), mục 5. Chưa thử với khóa thật của Claude hay OpenAI.
- Pha 5 có: nhập từ file Excel, CSV, JSON, HDFS, bốn loại cơ sở dữ liệu, Kafka và đồ thị khác; ghép cột trên màn hình; chạy theo lịch hoặc chạy suốt; dừng rồi chạy tiếp mà không mất, không lặp dòng nào; xuất ra CSV. Dựng được cả đồ thị từ một bộ file hoặc một cơ sở dữ liệu quan hệ: máy đọc khóa đã khai báo và gợi ý những cột khớp nhau, người dùng chọn rồi bấm dựng. Mới thử với PostgreSQL và H2.
- Có bộ dữ liệu mẫu "Con người 360" (17 bảng, 36.509 dòng, toàn tên và số bịa) để thử mọi chức năng.
- Tốc độ sau khi tối ưu: nhập 91 nghìn cạnh mỗi giây, đọc 354 nghìn đỉnh mỗi giây trên một luồng. Bảng đầy đủ ở [THIET-KE.md](THIET-KE.md), mục 5.
- Pha 4 có: tài khoản, vai trò theo từng đồ thị và từng loại, API token, chặn theo địa chỉ mạng, theo dõi máy chủ, dừng câu đang chạy, sao lưu theo lịch, khôi phục, nhật ký.
- Có 59 thuật toán: 25 đi từ vài đỉnh, 34 trên toàn đồ thị. Thời gian chạy ở [THIET-KE.md](THIET-KE.md), mục 5.
- Tìm được những người, tài khoản, số điện thoại giống nhau bằng vector, kèm lý do giống. Phải bấm **Tính lại** khi dữ liệu đã đổi nhiều, máy chưa tự tính lại.
- Một câu Cypher chỉ đọc chạy được trên nhiều nhân: câu nặng nhanh hơn 3 đến 5 lần khi có 8 luồng giúp, câu nhỏ giữ nguyên.

## 3. Kiểm thử

- Mỗi miền có kiểm thử riêng, chạy trên RocksDB và H2 thật, không giả lập.
- Một kiểm thử canh ranh giới: miền này gọi ngược miền kia là báo lỗi.
- Mỗi màn hình được mở thử với máy chủ thật trước khi coi là xong.
- Chỉ dùng dữ liệu giả.

# Các thay đổi

Theo [Keep a Changelog](https://keepachangelog.com/vi/1.1.0/). Số phiên bản theo [Semantic Versioning](https://semver.org/lang/vi/).

## Chưa phát hành

### Có gì
- Kho đồ thị trên RocksDB: giao dịch, chỉ mục, thời hạn sống, sao lưu khi đang chạy.
- Cypher, Gremlin, hỏi đáp bằng lời, 59 thuật toán.
- Tìm những đỉnh giống một đỉnh theo quan hệ, hoạt động và đặc điểm, có nói vì sao giống.
- Câu Cypher chỉ đọc mà nặng thì tự chạy trên nhiều nhân của máy, kết quả y hệt khi chạy một luồng.
- Nhập từ Excel, CSV, JSON, PostgreSQL, SQL Server, MySQL, Oracle, Kafka, HDFS; gửi thay đổi ra Kafka.
- Dựng đồ thị từ một bộ file Excel, CSV hoặc từ một cơ sở dữ liệu quan hệ: máy chỉ ra các cột khớp nhau, người dùng chọn cột nào là quan hệ, xem lại rồi mới dựng.
- Dựng đồ thị từ văn bản bằng AI, có người duyệt từng mục.
- Cypher tự chọn thứ tự làm rẻ nhất; `EXPLAIN`, `PROFILE`, gợi ý chỉ mục, thống kê những dạng câu tốn thời gian.
- Tài khoản, vai trò tới từng loại đỉnh và cạnh, ẩn được từng thuộc tính, đăng nhập công ty bằng OpenID Connect, nhật ký thao tác.
- Chạy một máy hoặc một cụm, đổi máy chính tự động.
- Tài liệu API ở `/api/docs`, hướng dẫn sử dụng có hình ở `/help`; kiến trúc tổng thể, kiến trúc source code và công nghệ sử dụng viết cho người mới ở `/help/architecture`, `/help/source`, `/help/technology`; giải thích mã máy chủ tới từng file, từng dòng và sổ tay bảo trì ở `/help/code-ban-do`.

- Trong `/help` có trang làm theo từ đầu đến cuối với một kho bán hàng, trang mô phỏng từng bước dữ liệu đi vào RocksDB rồi được đọc ra, và bộ slide về kiến trúc (chiếu trên web hoặc tải bản PowerPoint).

### Mã nguồn dễ đọc hơn
- Miền nghiệp vụ nào cũng chia bằng cùng một bộ thư mục: `web`, `application`, `domain`, `persistence`, `integration`, và ba thư mục công khai `api`, `model`, `event`. `ModuleTest` canh việc này.
- 88 lớp có tên mơ hồ được đặt lại, ví dụ `Crew` thành `ParallelExecutor`, `Models` thành `AiGateway`, `Scan` thành `KeyRangeScan`.
- File lớn được chia theo trách nhiệm, nhiều nhất là bộ máy Cypher và phần cấu trúc.
- Rà lại chỗ nằm của từng file: `api` chỉ còn những gì gọi được, dữ liệu nằm ở `model`; `operations` chia thành nhật ký, sao lưu, theo dõi. `ModuleTest` có thêm luật giữ cách xếp này.
- Mọi file cùng một cách trình bày (Spotless, palantir-java-format). Checkstyle chặn dòng dài, hàm dài, `?:` lồng nhau và lambda lồng sâu.
- `package-info.java` của mỗi miền chỉ rõ đọc mã bắt đầu từ đâu.
- Địa chỉ API, dữ liệu trong SQL và RocksDB không đổi.

### Lần theo lỗi trong nhật ký
- Mỗi yêu cầu có một mã, trả về trong header `X-Request-Id` và in ở đầu mọi dòng nhật ký của yêu cầu đó. Tác vụ nền mang `task-<số>`, nhập liên tục mang `import-<số>`.
- Lỗi ngoài dự tính báo cho người dùng kèm mã để người quản trị tìm trong nhật ký.

### Nhập dữ liệu không còn đoán ý người dùng
- Chỉ khóa ngoại do cơ sở dữ liệu khai báo mới tự thành quan hệ. Với file, máy nêu các cột khớp nhau kèm số đếm ("10 trên 10 giá trị khác nhau có trong khóa của khách hàng"), người dùng đồng ý thì mới dùng.
- Quan hệ mang đúng tên cột, đi đúng chiều cột trỏ tới. Trước đây máy tự thêm chữ "có_" và tự đổi chiều vài loại.
- Bỏ mọi danh sách từ khóa dùng để tìm khóa và quan hệ. Dữ liệu viết bằng ngôn ngữ nào cũng được đối xử như nhau.
- Tự thêm được mối nối mà máy không thấy.
- Nhập lại thì theo đúng những gì đã chọn lần trước: loại, tên, chiều, cột được tách.
- Nhập nhanh: không cột nào tự tách thành đối tượng riêng nữa, cột đáng tách thì có ghi chú và nút tách.
- Hai đồ thị trong một không gian đặt trùng tên bộ thì mỗi bên có nguồn riêng. Trước đây đồ thị sau ghi đè file nguồn của đồ thị trước.

### Sửa trong lúc thử với dữ liệu "Con người 360"
- Mở rộng một đỉnh mà không chọn loại cạnh thì vẫn theo đúng chiều đã chọn; trước đây ra cả hai chiều.
- Số đỉnh và cạnh đã đếm được nhớ lại, danh sách đồ thị mở nhanh và hiện số đúng.
- Nhật ký ghi tên của vật bị đụng tới, không ghi số hiệu.
- Xóa đồ thị phải gõ đúng tên. Nguồn và việc nhập chạy hoặc xóa được nhiều dòng một lúc.
- Lỗi nối cơ sở dữ liệu ở lại trên màn và nói rõ sai chỗ nào.
- Lăn chuột qua hình nhỏ thì trang cuộn, không làm hình co lại; giữ Ctrl để phóng to.
- Mọi màn dùng được ở bề rộng điện thoại.
- Nhập thêm một file có vài ô ghi sai thì giữ kiểu cũ của thuộc tính, dòng sai nằm trong danh sách dòng hỏng; trước đây máy lặng lẽ tạo thêm một thuộc tính trùng nghĩa. Nhập nhanh báo trước ô nào sẽ hỏng.
- Dựng lại từ cùng một nguồn thì dùng lại đúng tên loại cạnh đã có, không sinh thêm loại đuôi `_2`.
- Bảng có mã riêng và hai chỗ nối, mà một chỗ được để trống (ví dụ đơn hàng có người lập và người duyệt), nay thành đỉnh. Trước đây nó thành cạnh nên dòng thiếu người duyệt bị rơi vào danh sách dòng hỏng.
- Tài khoản chưa có quyền gì được ghi rõ "Chưa xem được gì", kèm nút cấp quyền ngay tại dòng.
- Lịch của nguồn là file nói rõ máy chỉ đọc lại file đang lưu.

### Giao diện mới
- Bốn khu việc ở đầu trang: Tra cứu, Dữ liệu, Phân tích, Quản trị. Menu bên trái chỉ còn các trang của khu đang mở, mỗi trang có một dòng nói nó để làm gì.
- Bấm `/` ở bất cứ trang nào rồi gõ: gõ tên thì ra người, gõ câu hỏi thì chuyển cho AI.
- Trang chủ có câu hỏi mẫu viết từ dữ liệu thật và những hồ sơ vừa xem.
- Hồ sơ một người có thêm dòng thời gian, xếp mọi việc có ngày tháng quanh người đó. Số tiền lớn được đọc ra lời, ví dụ "108,5 triệu".
- Phông chữ Be Vietnam Pro, dấu tiếng Việt rõ. Màu mặc định của các loại đỉnh được chọn lại; mười màu đầu đã thử để người mù màu cũng phân biệt được.
- Hình 2D: mỗi đỉnh có biểu tượng đoán từ tên loại, đỉnh nhiều quan hệ to hơn, rê chuột vào chú giải thì chỉ sáng loại đó, hình dàn ngang theo khung.
- Hình 3D: nền trời đêm, đỉnh phát sáng, hạt sáng chạy theo chiều của quan hệ, bấm một đỉnh thì bay tới. Có nút toàn màn hình.
- Nút chuyển 2D và 3D nằm ngay trên thanh công cụ.
- Trên điện thoại, mở một hồ sơ thì hồ sơ thay chỗ danh sách.

### Hỏi đáp
- Hỏi về một cái tên có thật thì máy chủ tự nhận ra, kể cả khi gõ không dấu. Câu hỏi đi một bước được trả lời ngay, không chờ mô hình.
- Mô hình viết câu truy vấn sai chỗ hoặc quên dấu nháy thì máy tự sửa những lỗi hay gặp; không sửa được thì nói rõ và giữ câu đó lại cho người dùng xem.

### Bảo mật
- `toFloat()` không còn treo máy chủ khi gặp chuỗi số rất dài.
- Mô hình AI viết ra một câu truy vấn lặp hay toàn khoảng trắng không còn làm treo máy chủ lúc máy thử sửa câu đó.
- Trình điều khiển MySQL và Oracle không đi kèm bản phát hành nữa, thêm bằng `-Pdrivers`.

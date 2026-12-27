# Đóng góp

## Chuẩn bị

JDK 25 và Maven 3.9 trở lên cho máy chủ; Node 24 và pnpm cho giao diện. Cách chạy nằm ở [README.md](README.md).

## Đọc mã bắt đầu từ đâu

[Bản đồ mã nguồn](docs/README.md) ghép từng tính năng với nơi đặt mã và bài thử. Gốc mỗi miền Java giữ `package-info.java`. Chọn thư mục theo trách nhiệm của lớp, cập nhật giao diện Spring Modulith khi có kiểu cần chia sẻ. Đặt mã giao diện dùng chung vào nhóm thích hợp trong `api`, `customHook` hoặc `utils`. Bài thử theo tệp nằm cạnh mã, bài thử nhiều màn hình ở `src/contracts`.

Mở `package-info.java` của miền cần sửa. File đó nói miền này làm gì, mỗi thư mục chứa gì, và chỉ một việc tiêu biểu đi qua những lớp nào, kèm bài thử chạy hết đường đó. Đặt điểm dừng ở lớp đầu tiên rồi chạy bài thử ấy.

Miền nào cũng chia giống nhau: `web` nhận HTTP, `application` làm từng việc, `domain` giữ luật, `persistence` đọc ghi SQL. Hình đầy đủ ở [THIET-KE.md](docs/THIET-KE.md), mục 4.

Gặp lỗi lúc chạy thì lấy mã trong câu báo lỗi, hoặc header `X-Request-Id`, rồi tìm mã đó trong nhật ký: mọi dòng của cùng một yêu cầu đều mang nó.

## Trước khi gửi thay đổi

```sh
cd graph-server && mvn spotless:apply  # tự trình bày lại mã cho đúng kiểu chung
cd graph-server && mvn verify          # trình bày, Checkstyle, biên dịch không cảnh báo, kiểm thử, SpotBugs, độ phủ
cd graph-ui && pnpm lint && pnpm test:ci && pnpm build
```

CI chạy đúng những lệnh này. Kiểm thử của máy chủ tự dùng H2 và RocksDB thật trong thư mục tạm, không cần cài gì thêm. Muốn chạy trên PostgreSQL thì đặt các biến `GRAPH_TEST_DB_*` như trong [ci.yml](.github/workflows/ci.yml).
Để chạy cả bốn bài nhập dữ liệu từ PostgreSQL, đặt thêm `GRAPH_TEST_POSTGRES` theo mẫu
`127.0.0.1:5432/ten_co_so_du_lieu/ten_nguoi_dung` và `GRAPH_TEST_POSTGRES_PASSWORD` nếu cần mật khẩu.
Dùng cơ sở dữ liệu riêng cho kiểm thử. Các bài này tạo và xóa dữ liệu thử.
Surefire mặc định cho phép dùng tối đa 1 GiB heap. Có thể đặt lại qua `mvn "-Dtest.heap=1536m" verify`.

## Những luật mà máy tự kiểm tra

Danh sách đầy đủ là các mã CHU-* ở mục 2 của [DAC-TA.md](docs/DAC-TA.md), phần lớn do `ModuleTest` kiểm tra. Hay gặp nhất:

- Module chỉ gọi module khác qua gói `api`, `model`, `event`, và chỉ theo một chiều.
- Lớp ở `domain` và `model` là Java thuần, không dùng Spring, không đụng cơ sở dữ liệu.
- Controller không tự đọc SQL hay kho; mỗi địa chỉ API có đúng một quy định `@Allow`, và có `@Audit` nếu nó thay đổi thứ gì.
- Mỗi loại lớp có một chỗ: controller ở `web`, `@Service` và `@Transactional` ở `application`, repository ở `persistence`. Miền nào cũng chỉ dùng đúng bộ thư mục chung.
- Controller gọi một hàm có tên của service (`vertices.create(…)`), không đưa lambda cho service chạy hộ.
- Hàm nghe sự kiện tên là `on<tên sự kiện>`; nếu chờ giao dịch xong mới chạy thì là `after<tên sự kiện>`.
- Dòng trong SQL được sửa dựa trên nội dung cũ thì phải giữ khóa trước (`select … for update`).

Thêm một luật thì thêm một bài kiểm thử có tên mang mã của luật đó.

## Cách viết mã

Checkstyle ([checkstyle.xml](graph-server/checkstyle.xml)) dừng bản build khi có dòng quá 120 cột, hàm quá 50 dòng, file quá 600 dòng, `if` không có ngoặc, `?:` lồng nhau, lambda lồng quá hai tầng, hoặc lớp công khai không có chú thích. Phần máy không đo được:

- Tên hàm là một việc: động từ và thứ bị tác động. Tên lớp nói đúng trách nhiệm của nó.
- Chỉ tách lớp khi phần tách ra có trách nhiệm riêng gọi tên được, không tách để cho đủ số dòng.
- Chú thích nói **vì sao**, không kể lại mã đang làm gì.
- Mỗi lỗi báo cho người dùng phải nói được họ cần làm gì tiếp.
- Sửa một lỗi thì viết bài kiểm thử hỏng trước, rồi mới sửa.
- Chữ trên giao diện thêm vào cả `vi-VN` và `en-US`.
- Dữ liệu trong kiểm thử và tài liệu luôn là dữ liệu giả.

## Giấy phép

Dự án chưa cấp giấy phép nào: mọi quyền thuộc về chủ dự án. Riêng `graph-ui` sửa từ giao diện Hubble của Apache HugeGraph nên phần đó vẫn theo [giấy phép của họ](graph-ui/LICENSE); đừng xóa file này, file `NOTICE` cạnh nó và dòng ghi nguồn ở đầu các file.

Thêm thư viện mới thì xem giấy phép của nó trước: GPL, AGPL và giấy phép riêng của hãng không được đi kèm trong bản phát hành.

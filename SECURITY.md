# Bảo mật

## Báo lỗ hổng

Đừng mở issue công khai. Hãy gửi qua mục **Security → Report a vulnerability** của kho mã, kèm phiên bản, các bước làm lại và hậu quả. Không gửi dữ liệu thật hay mật khẩu thật.

## Trước khi mở máy chủ ra mạng

- Đặt sau một máy chủ lo HTTPS. Mặc định máy chủ chỉ nghe ở `127.0.0.1`.
- Đặt `GRAPH_ADMIN_PASSWORD` ở lần chạy đầu và `GRAPH_SECRET_KEY`; cất khóa này ngoài cơ sở dữ liệu và ngoài bản sao lưu.
- Chỉ khai báo trong `GRAPH_INGEST_HOSTS` những máy chủ được phép lấy dữ liệu.
- Trong cụm, cổng nội bộ giữa các máy phải nằm trong mạng riêng.

Mật khẩu người dùng được băm; mật khẩu của nguồn dữ liệu và khóa AI được mã hóa AES-256-GCM. Bản sao lưu của một đồ thị chứa dữ liệu ở dạng đọc được, nên cần giữ như chính dữ liệu đó.

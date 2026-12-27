# shared: đồ dùng chung

Mười một kiểu Java dùng chung mà module nào cũng có thể cần. Module này **không biết gì** về đồ thị, về web hay về cơ sở dữ liệu của ứng dụng, và không được gọi module nào khác.

Nếu bạn mới học Java, hãy bắt đầu đọc code từ đây: mỗi file làm đúng một việc và không phụ thuộc vào đâu.

## Bản đồ thư mục

```text
shared/
  package-info.java
  error/
    CodedError.java
    DomainException.java
    ErrorCode.java
    package-info.java
  paging/
    package-info.java
    Page.java
    Paging.java
  runtime/
    Cron.java
    LogTrace.java
    package-info.java
    WriteBehind.java
  security/
    package-info.java
    Secrets.java
  text/
    Names.java
    package-info.java
    WordTokenizer.java
```

| Lớp | Trả lời câu hỏi | Ví dụ |
|---|---|---|
| [`DomainException`](shared/chung.md#domainexceptionjava), [`ErrorCode`](shared/chung.md#errorcodejava), [`CodedError`](shared/chung.md#codederrorjava) | Báo lỗi cho người dùng thế nào? | `throw missing("Không có đồ thị '%s'", name)` |
| [`Names`](shared/chung.md#namesjava) | Tên hợp lệ không? Tìm không dấu ra sao? | Gõ `ha noi` ra `Hà Nội` |
| [`Paging`](shared/chung.md#pagingjava), [`Page`](shared/chung.md#pagejava) | Chia danh sách dài thành từng trang | Trang 2, mỗi trang 10 dòng |
| [`Cron`](shared/chung.md#cronjava) | Lần chạy tới là lúc nào? | `0 0 2 * * *` là 2 giờ sáng |
| [`Secrets`](shared/chung.md#secretsjava) | Cất mật khẩu của nguồn dữ liệu sao cho an toàn? | Mã hóa trước khi ghi vào SQL |
| [`WriteBehind`](shared/chung.md#writebehindjava) | Ghi nhiều dòng nhỏ mà không bắt người dùng chờ? | Lịch sử truy vấn, nhật ký |

## Báo lỗi: từ một dòng Java tới màn hình

```text
throw missing("Không có đồ thị '%s'", "ban_hang")        ở một service
        │
        ▼
DomainException mang ErrorCode.NOT_FOUND và câu chữ       ◄── module này
        │   bay lên, không ai phải bắt
        ▼
ApiErrors  ─►  ErrorStatus: NOT_FOUND là 404              (module web)
        │
        ▼
{"status": 404, "message": "Không có đồ thị 'ban_hang'"}
        │
        ▼
Giao diện hiện đúng câu đó cho người dùng
```

Vì câu chữ đi thẳng tới màn hình, viết nó cho người dùng: nói **cái gì sai** và **làm gì tiếp**. Đừng viết "Invalid argument".

| Hàm | Khi nào dùng | Mã HTTP |
|---|---|---|
| `check(điều kiện, câu báo)` | Kiểm đầu vào | 400 |
| `bad` | Yêu cầu sai | 400 |
| `unauthorized` | Chưa đăng nhập | 401 |
| `forbidden` | Không có quyền | 403 |
| `missing` | Không tìm thấy | 404 |
| `conflict` | Trùng, hoặc có người khác vừa sửa | 409 |
| `busy` | Quá nhiều việc | 429 |
| `unreachable` | Dịch vụ bên ngoài không trả lời | 502 |

## Khóa mã hóa: thứ không được làm mất

[`Secrets`](shared/chung.md#secretsjava) tự sinh file `data/secret.key` ở lần chạy đầu. Mọi mật khẩu nguồn dữ liệu và khóa AI được mã hóa bằng nó.

- **Mất file này** thì không giải mã được nữa. Phải nhập lại từng mật khẩu. Dữ liệu đồ thị không bị ảnh hưởng.
- **Để file này cùng chỗ với bản sao lưu SQL** thì ai lấy được cả hai là đọc được mật khẩu. Cất riêng.
- Muốn tự đặt khóa thì dùng biến môi trường `GRAPH_SECRET_KEY`, 32 byte viết kiểu base64. Chạy nhiều máy thì bắt buộc, và giống nhau ở mọi máy.

Bản sao lưu đồ thị trong ứng dụng **không** kèm khóa này.

## Khi nào được thêm đồ vào `shared`

Module kiểu này dễ thành cái kho chứa đủ thứ. Chỉ thêm khi đủ cả ba:

1. Ít nhất hai module cần.
2. Không nhắc tới khái niệm nghiệp vụ nào như đồ thị, tài khoản, nguồn dữ liệu.
3. Không cần gọi module khác.

Không đủ thì để ở module đang dùng nó.

## Muốn sửa thì đụng vào đâu

| Muốn | Đụng vào |
|---|---|
| Cho phép tên dài hơn 48 ký tự | [`Names.code`](shared/chung.md#namescode), [`Names.display`](shared/chung.md#namesdisplay), và độ rộng cột trong SQL bằng một file Flyway mới |
| Cho phép lịch chạy dày hơn 5 phút | `SHORTEST` ở [`Cron`](shared/chung.md#cronjava) |
| Gợi ý tên gần giống rộng tay hơn | `CLOSE` ở [`Names`](shared/chung.md#namesjava) |
| Đổi khóa mã hóa đang dùng | Chưa có công cụ. Đổi khóa rồi nhập lại các mật khẩu trên giao diện |

## Chỗ còn yếu, biết để không ngạc nhiên

- [`WriteBehind`](shared/chung.md#writebehindjava) giữ dòng trong bộ nhớ một lúc ngắn. Máy mất điện thì mất vài dòng cuối. Vì vậy chỉ dùng cho lịch sử và nhật ký của việc xảy ra liên tục.
- [`Cron.next`](shared/chung.md#cronnext) chỉ đo khoảng cách giữa hai lần kế tiếp. Lịch thưa ban đầu nhưng dày về sau thì không bị phát hiện ngay.
- Chưa có cách đổi khóa mã hóa mà giữ được các mật khẩu cũ.

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `shared/text/NamesTest` | Tìm có dấu và không dấu, khớp trọn tên, chữ viết bằng hai cách trong máy |
| `shared/security/SecretsTest` | Mã hóa rồi mở lại, khóa chỉ tự sinh một lần |
| `shared/runtime/WriteBehindTest` | Ghi gộp lúc bận, một dòng hỏng, cơ sở dữ liệu mất, hàng đầy, dòng tới lúc đang đóng |

## Mã nguồn từng dòng

- [Toàn bộ module](shared/chung.md) gồm 17 tệp.

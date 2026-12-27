# Đặc tả chi tiết

Bản 9, ngày 25/12/2026. Tài liệu này nói từng miền phải làm gì, giữ dữ liệu nào, theo luật nào, mở API nào và khi nào thì coi là xong. Mã viết theo tài liệu này; hai bên lệch nhau thì phải sửa một bên ngay.

| Muốn biết | Đọc |
|---|---|
| Kiến trúc tên gì, chia miền thế nào, vì sao | [THIET-KE.md](THIET-KE.md) |
| Từng miền làm gì, luật gì, API gì | Tài liệu này |
| Đỉnh và cạnh nằm trên đĩa ra sao | [COT-LOI.md](COT-LOI.md) |
| Làm cái gì trước, đã xong đến đâu | [KE-HOACH.md](KE-HOACH.md) |

Số trong ngoặc như (5) là pha sẽ làm. Mục không ghi số là đã có.

## 1. Phạm vi

Một nền tảng cơ sở dữ liệu đồ thị có giao diện web tiếng Việt. Người dùng khai báo schema, nhập đỉnh và cạnh, truy vấn bằng Gremlin hoặc Cypher, chạy thuật toán và quản trị hệ thống.

| Đã chốt | |
|---|---|
| Kiến trúc | Modular Monolith, mười miền, một ứng dụng Spring Boot 4.2 trên Java 25 |
| Đỉnh và cạnh | RocksDB, qua phần kỹ thuật `store` tự viết |
| Mọi dữ liệu khác | Bảng SQL, đọc ghi bằng Spring Data JDBC; H2 khi phát triển, PostgreSQL khi chạy thật |
| Giao diện | Frontend React, sửa từ Hubble: tiếng Việt, bố cục, màu sắc và cách vẽ hình đều làm lại |

Những thứ **không** làm: chia một đồ thị ra nhiều máy, thư viện client cho ngôn ngữ khác, học máy trên đồ thị, Ontogeny, Arthas. Lý do ở cuối mục 3.

### Từ dùng trong tài liệu

| Từ | Nghĩa |
|---|---|
| Không gian | Nhóm nhiều đồ thị, ví dụ mỗi phòng ban một không gian |
| Đồ thị | Một bộ đỉnh, cạnh và schema riêng, tách biệt với đồ thị khác |
| Schema | Khai báo thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị |
| Kho | Thư mục RocksDB chứa đỉnh và cạnh của một đồ thị |
| Tác vụ | Việc chạy nền, xem được tiến độ và kết quả |

## 2. Quy ước chung

### API

Mọi địa chỉ bắt đầu bằng `/api/v1.3`, nhận và trả JSON UTF-8, tên trường viết kiểu `snake_case`. Trong tài liệu này, `{g}` là viết tắt của `/graphspaces/{không gian}/graphs/{đồ thị}`.

Mọi câu trả lời có chung một khuôn:

```json
{"status": 200, "data": {"name": "ban_be"}, "message": "", "path": ""}
```

Khi có lỗi thì `data` là `null`, `message` là câu tiếng Việt người dùng đọc hiểu được, còn mã HTTP trùng với `status`:

| Mã | Khi nào |
|---|---|
| 400 | Dữ liệu gửi lên sai, hoặc phạm luật nghiệp vụ |
| 401 | Chưa đăng nhập hoặc hết phiên |
| 403 | Đã đăng nhập nhưng không có quyền |
| 404 | Không có thứ được hỏi |
| 409 | Trùng tên, hoặc có người khác đang sửa cùng dữ liệu |
| 429 | Máy chủ đang quá tải: đã có hơn 100 câu truy vấn chờ tới lượt, hoặc sắp hết bộ nhớ |
| 500 | Lỗi của máy chủ. Chi tiết chỉ ghi vào nhật ký, không trả ra ngoài |

Danh sách có phân trang nhận `page_no` (từ 1) và `page_size` (mặc định 10; `-1` là lấy hết), trả về:

```json
{"records": [], "total": 0, "current": 1, "size": 10, "pages": 0}
```

Thời gian trả ra dạng `2026-12-23 14:30:00` theo giờ máy chủ.

### Luật chung

| Mã | Luật |
|---|---|
| CHU-1 | Miền chỉ sửa dữ liệu của chính mình. Muốn đổi dữ liệu miền khác thì gọi service của miền đó |
| CHU-2 | Miền trên gọi miền dưới, không gọi ngược và không gọi ngang. Chỉ được dùng ba thư mục `api`, `model`, `event` của miền khác. Thứ tự ở [THIET-KE.md](THIET-KE.md), mục 1 |
| CHU-3 | Miền dưới cần báo lên trên thì phát sự kiện. Sự kiện chạy trong cùng giao dịch, nên bên nghe lỗi thì bên phát cũng bị hủy |
| CHU-4 | Bảng của hai miền không nối khóa ngoại với nhau. Dọn dữ liệu liên quan là việc của sự kiện |
| CHU-5 | Việc nào lâu hơn vài giây thì là tác vụ nền, không bắt người dùng chờ yêu cầu HTTP |
| CHU-6 | Không ghi mật khẩu, token, nội dung đỉnh và cạnh vào nhật ký |
| CHU-7 | Các thư mục con trong một miền không gọi vòng lẫn nhau |
| CHU-8 | Thư mục mã Java nào quá 15 file thì phải chia lại, hoặc ghi rõ vì sao nên để chung |
| CHU-9 | Dòng của đồ thị nhớ trong bộ nhớ không bao giờ cũ hơn trong SQL. Lúc có người đang đổi nó thì ai cũng đọc thẳng từ SQL |
| CHU-10 | Một giao dịch được chia cho nhiều luồng ghi thì vẫn được hết hoặc không được gì, kể cả khi máy tắt đúng lúc đang chốt (chốt hai pha) |
| CHU-11 | `api`, `model` và `event` là hợp đồng của miền, không gọi vào phần thực hiện |
| CHU-12 | Controller chỉ đổi HTTP rồi gọi service. Tầng `web` không dùng gì của tầng `persistence`, và controller này không nhờ controller khác |
| CHU-13 | Luật trong `domain` và phần lõi đọc ghi của `graphdata` chỉ là Java, không gọi tới Spring, HTTP hay SQL. `domain` và `model` cũng không nhắc tới dịch vụ nào, kể cả kiểu dữ liệu khai báo bên trong dịch vụ. Bộ máy nhập dữ liệu (`connector`, `format`, `load`) không biết tới HTTP |
| CHU-14 | Sửa một dòng SQL dựa trên nội dung đang có của nó thì giữ dòng đó trước (`select … for update`), và chỉ quyết định theo bản đọc được lúc giữ. Bản đọc từ trước có thể đã cũ, nên những hàm sửa chỉ nhận số hiệu |
| CHU-15 | Tới giờ hẹn thì hẹn lần sau và tạo tác vụ trong cùng một giao dịch, nên máy chủ sập lúc nào cũng không mất lần chạy đó |
| CHU-16 | Miền nghiệp vụ nào cũng chia bằng cùng một bộ thư mục: `web`, `application`, `domain`, `persistence`, `integration`, cùng ba thư mục công khai. Thư mục bộ máy phải có tên trong `ModuleTest`. `ai`, `ingest` và `operations` chia theo chức năng trước, rồi mới tới bộ thư mục đó. Trong các thư mục này không chia nhỏ thêm |
| CHU-17 | Mỗi loại lớp có một chỗ: controller ở `web`, `@Service` và `@Transactional` ở `application`, repository ở `persistence`. `api` nói nhờ làm được việc gì, còn dữ liệu trao qua lại (`record`, `enum`) thì ở `model` |
| CHU-18 | Controller gọi service bằng tên của việc cần làm, không đưa một đoạn mã cho service chạy hộ. Riêng việc gửi dần từng phần thì được đưa chỗ nhận |
| CHU-19 | Mỗi yêu cầu và mỗi việc nền có một mã, in ở đầu mọi dòng nhật ký của nó. Lỗi ngoài dự tính trả cho người dùng đúng mã đó |
| CHU-20 | Hàm nghe sự kiện mang tên sự kiện đó. `on…` chạy ngay trong giao dịch của bên phát, `after…` chạy khi giao dịch đã xong |

### Chỗ cắm

Có hai chỗ miền dưới cần kết quả do miền trên tính ra. Miền dưới khai báo một interface, miền trên viết lớp thực hiện, Spring tự gom lại:

| Interface | Ở miền | Ai thực hiện | Để làm gì |
|---|---|---|---|
| `TaskHandler` | `task` | `graphdata`, `query`, `algorithm`, `ingest`, `ai`… | `task` biết cách chạy từng loại tác vụ mà không cần biết nó tính cái gì |
| `GraphDetail` | `catalog` | `schema`, `graphdata` | Danh sách đồ thị hiện được số đỉnh, số cạnh và hình schema |

### Hai kho dữ liệu, một thao tác

SQL và RocksDB không có chung giao dịch. Vì vậy mỗi thao tác chỉ có **một** chỗ quyết định thành công:

- Thêm, sửa, xóa đỉnh và cạnh: chỉ ghi RocksDB.
- Sửa schema: chỉ ghi SQL. Phần dữ liệu cần làm theo, như dựng chỉ mục, là một tác vụ được ghi trong cùng giao dịch SQL đó.
- Tạo, nhân bản, xóa trắng, khôi phục đồ thị: chuẩn bị kho mới trước, rồi đổi một dòng SQL trỏ sang kho mới. Đổi không thành thì bỏ kho mới, kho cũ còn nguyên.
- Duyệt đề xuất của AI: đỉnh, cạnh vào RocksDB, còn việc đã duyệt nằm ở SQL, nên buộc phải ghi cả hai. Mỗi lượt có ba bước (**Write-Ahead Intent**): cất ID sắp dùng vào SQL, ghi đồ thị bằng đúng ID đó, rồi cất vào SQL là đã xong. Máy tắt ở bước nào thì duyệt lại cũng gặp lại đúng đỉnh cũ, không sinh đỉnh trùng.

## 3. Miền

### 3.1 `auth`: tài khoản và quyền

**Nắm giữ:** tài khoản, phiên đăng nhập, vai trò, quyền. **Không biết** đồ thị chứa gì, chỉ biết tên không gian và tên đồ thị.

Bảng `account`:

| Cột | Kiểu | Ghi chú |
|---|---|---|
| `id` | số | |
| `username` | chữ, 64 | không trùng, không đổi được |
| `password` | chữ | bản băm bcrypt |
| `nickname`, `description` | chữ | tên hiển thị, mô tả |
| `super_admin` | đúng/sai | quản trị hệ thống |
| `disabled` | đúng/sai | bị khóa thì không đăng nhập được |
| `stamp` | chữ | đổi mỗi lần đổi mật khẩu; phiên mang giá trị cũ thì hết hiệu lực |
| `created_at` | thời gian | |

Các bảng khác:

| Bảng | Giữ gì |
|---|---|
| `member` | Ai thuộc không gian nào, có quản trị không gian đó không |
| `role` | Vai trò của một không gian: tên, mô tả |
| `role_grant` | Vai trò được làm gì trên đồ thị nào: `can_write`, `can_delete`, `can_execute`, `vertex_labels`, `edge_labels`. Có dòng là được xem. `graph` là `*` nghĩa là mọi đồ thị của không gian, `abc*` là mọi đồ thị có tên bắt đầu bằng abc (chỉ có ở vai trò tạo từ bản cũ). Một vai trò có thể có nhiều dòng trên cùng một đồ thị; danh sách loại để trống nghĩa là mọi loại |
| `member_role` | Thành viên mang những vai trò nào |
| `api_token` | Bản băm SHA-256 của token, tên, thời hạn, lần dùng cuối |
| `allowed_address` | Địa chỉ hoặc dải địa chỉ mạng được phép gọi |
| `account_identity` | Tài khoản nào là của người nào ở máy chủ danh tính của công ty: `issuer`, `subject`. Mỗi tài khoản nhiều nhất một dòng |

Quyền giữ theo **tên** không gian, đồ thị và loại, vì `auth` nằm dưới cùng, không biết gì về các miền trên. Đổi tên những thứ này không làm được, nên tên không bao giờ lệch; xóa đồ thị thì `graph` gọi `auth` thu hồi. HugeGraph có thêm `project` để gom đồ thị; ở đây một vai trò có nhiều dòng quyền, mỗi dòng một đồ thị, nên không cần.

| Mã | Luật |
|---|---|
| AUT-1 | Lần chạy đầu tự tạo tài khoản `admin`. Mật khẩu lấy từ biến `GRAPH_ADMIN_PASSWORD`; không đặt thì sinh ngẫu nhiên và in ra màn hình đúng một lần |
| AUT-2 | Mật khẩu chỉ lưu bản băm. Sai tên hay sai mật khẩu đều báo cùng một câu |
| AUT-3 | Cookie phiên là `HttpOnly` và `SameSite=Strict`; đăng nhập xong thì đổi mã phiên |
| AUT-4 | Không dùng quá 30 phút thì hết phiên. Mỗi người tự đổi được cho phiên của mình, từ 15 phút đến 24 giờ |
| AUT-5 | Chỉ `config`, `auth/login`, `auth/status`, `auth/logout` và các file giao diện mở được khi chưa đăng nhập |
| AUT-6 | Đăng nhập sai 5 lần liền thì tạm khóa tên đó 1 phút |
| AUT-7 | Có ba cấp: quản trị hệ thống làm được mọi việc; quản trị không gian lo đồ thị, thành viên, vai trò, sao lưu của không gian đó; người dùng chỉ có những gì vai trò cho |
| AUT-8 | Vai trò cấp bốn quyền xem, ghi, xóa, chạy; theo đồ thị, hoặc hẹp hơn theo loại đỉnh, loại cạnh. Nhiều vai trò, hoặc nhiều dòng trên cùng một đồ thị, thì cộng lại: một dòng cho xem mọi loại và một dòng cho ghi loại Person là xem hết nhưng chỉ ghi được Person. Các dòng không bao giờ bị gộp, chỉ bỏ dòng giống hệt nhau. Đổi schema thì phải ghi và xóa được mọi loại |
| AUT-9 | Không có quyền xem thì kết quả không chứa thứ đó, kể cả trong số đếm và đường đi. Muốn thấy một cạnh thì phải xem được loại cạnh đó và cả hai loại đỉnh ở hai đầu |
| AUT-10 | Đồ thị bị xóa thì mọi quyền đã cấp trên nó bị thu hồi trong cùng giao dịch |
| AUT-11 | Không xóa, khóa hay hạ cấp được quản trị hệ thống cuối cùng |
| AUT-12 | Đổi quyền là có tác dụng từ yêu cầu kế tiếp, kể cả với phiên đang mở và tác vụ đang chờ. Trong một yêu cầu, quyền chỉ đọc một lần rồi dùng cho cả yêu cầu đó. Khóa, xóa hoặc đặt lại mật khẩu của một người thì mọi phiên của người đó hết hiệu lực |
| AUT-13 | API token có đúng quyền của người tạo, trừ việc đổi mật khẩu, sửa hồ sơ và tạo token khác. Token chỉ hiện một lần; máy chủ chỉ giữ bản băm. Mỗi người có tối đa 20 token |
| AUT-14 | Danh sách địa chỉ mạng trống thì ai cũng gọi được. Có ít nhất một dòng thì chỉ những địa chỉ đó và chính máy chạy máy chủ gọi được. Không lưu được thay đổi tự chặn chính mình |
| AUT-15 | Hàm nào trong controller cũng phải ghi rõ ai được gọi, bằng một nhãn trong `Allow`. Một kiểm thử canh việc này |
| AUT-16 | Đăng nhập được bằng tài khoản công ty qua OpenID Connect, bên cạnh mật khẩu. Người được nhận ra bằng cặp `issuer` và `subject`, không bằng tên hay email. Trùng tên với tài khoản đã có thì **không** tự vào tài khoản đó: chủ của nó phải đăng nhập bằng mật khẩu rồi tự nối ở trang hồ sơ. Chưa có tài khoản thì bị từ chối, trừ khi quản trị bật tự mở tài khoản; tài khoản tự mở chưa có quyền gì |
| AUT-17 | Chương trình gọi được API bằng JWT của máy chủ danh tính. Chỉ nhận JWT còn hạn, đúng nơi phát, cấp cho đúng ứng dụng này, chữ ký khớp với khóa công khai của nơi phát. Người gọi có đúng quyền của tài khoản đã nối, và như API token, không đổi được mật khẩu hay tạo token |
| AUT-18 | Một dòng quyền giấu được từng thuộc tính (`hidden_properties`). Người bị giấu thấy đồ thị như thể thuộc tính đó không tồn tại: không đọc, không lọc, không xếp thứ tự theo nó được, kể cả qua chỉ mục. Họ sửa đỉnh thì giá trị bị giấu vẫn còn nguyên |

| API | Việc |
|---|---|
| `POST /auth/login`, `GET /auth/logout`, `GET /auth/status` | Đăng nhập, đăng xuất, còn phiên hay không |
| `GET /auth/context` | Tôi là ai, thấy được những màn hình nào (`capabilities`), quản trị những không gian nào (`scopes`) |
| `GET, PUT /auth/session` | Xem và đổi thời gian hết phiên |
| `GET /auth/users/getpersonal`, `PUT /auth/users/personal`, `POST /auth/users/updatepwd` | Thông tin của tôi, sửa hồ sơ, đổi mật khẩu |
| `GET, POST /auth/tokens`, `DELETE /auth/tokens/{id}` | API token của tôi. Gửi kèm yêu cầu dạng `Authorization: Bearer gp_…`. Không bắt đầu bằng `gp_` thì được hiểu là JWT |
| `GET /auth/oidc/start/company` | Sang trang đăng nhập của công ty; thêm `?link=true` để nối với tài khoản đang dùng |
| `GET /auth/oidc/callback/company` | Máy chủ danh tính đưa người dùng về đây. Địa chỉ này phải khai báo ở phía bên kia |
| `GET, DELETE /auth/oidc/link` | Đã nối tài khoản công ty chưa; bỏ nối |
| `GET, POST /auth/users`, `PUT, DELETE /auth/users/{tên}`, `POST /auth/users/batch` | Tài khoản, tạo nhiều tài khoản một lần (tối đa 200, sai một dòng thì không tạo dòng nào) |
| `GET, POST /auth/addresses`, `DELETE /auth/addresses/{id}` | Địa chỉ mạng được phép |
| `GET /graphspaces/{s}/auth/members`, `PUT, DELETE …/members/{tên}`, `GET …/candidates?query=` | Thành viên của không gian; tìm tài khoản để thêm vào |
| `GET, POST /graphspaces/{s}/auth/roles`, `PUT, DELETE …/roles/{id}` | Vai trò và các dòng quyền |

Không gian mới có sẵn hai vai trò: *Người xem* (xem và chạy truy vấn trên mọi đồ thị) và *Người sửa* (thêm ghi và xóa).

Quyền được kiểm ở hai chỗ. Ở cửa vào, nhãn `Allow` trên từng hàm của controller hỏi có được đụng tới đồ thị không. Trong `graphdata`, mỗi lần đọc ghi lại lọc theo loại đỉnh và loại cạnh. Nhờ vậy Gremlin, Cypher và mọi thuật toán tự động chỉ thấy phần được phép, không phải viết lại việc lọc ở từng nơi.

**Đăng nhập bằng tài khoản công ty** đi theo luồng Authorization Code có PKCE, do Spring Security lo. Mật khẩu của công ty không bao giờ đi qua máy chủ này. Máy chủ danh tính hỏng thì đăng nhập bằng mật khẩu và API token vẫn chạy. Ba điều cần biết khi dùng:

- Đăng xuất ở đây không đăng xuất ở máy chủ danh tính.
- Nhóm và vai trò khai báo ở máy chủ danh tính không được mang sang. Quyền vẫn giao ở màn hình Tài khoản và quyền.
- Đang bật tự mở tài khoản mà muốn chặn một người thì **khóa** tài khoản của họ. Xóa thì lần sau họ vào lại được bằng tài khoản mới.

Máy chủ nhìn địa chỉ mạng của bên gọi trực tiếp. Đặt sau proxy thì đó là địa chỉ của proxy, khi đó hãy chặn địa chỉ ở proxy.

**Xong khi:** chưa đăng nhập thì mọi API nghiệp vụ trả 401; đăng nhập sai không lộ tên nào có thật; đổi mật khẩu xong thì mật khẩu cũ không dùng được nữa.

### 3.2 `catalog`: không gian và đồ thị

**Nắm giữ:** danh sách không gian, danh sách đồ thị và kho của từng đồ thị. **Không biết** trong đồ thị có loại đỉnh nào.

Bảng `space`: `id`, `name`, `nickname`, `description`, `max_graphs`, `created_at`.

Bảng `graph`:

| Cột | Kiểu | Ghi chú |
|---|---|---|
| `id` | số | miền khác nhận ra đồ thị bằng số này |
| `space`, `name` | chữ, 48 | cặp này không trùng |
| `nickname` | chữ, 48 | tên hiển thị |
| `store` | chữ, 36 | tên thư mục RocksDB, sinh ngẫu nhiên |
| `version` | số | tăng 1 mỗi lần đổi schema hoặc đổi kho |
| `is_default` | đúng/sai | đồ thị mở sẵn của không gian |
| `read_olap` | đúng/sai | có hiện kết quả thuật toán trên đỉnh không |
| `creator`, `created_at` | | |

Bảng `unused_store`: tên những kho đã bỏ, chờ xóa thư mục. Bảng `graph_variable`: biến tự đặt gắn với đồ thị, giá trị là JSON, tối đa 1000 biến mỗi đồ thị.

| Mã | Luật |
|---|---|
| GRA-1 | Tên không gian và tên đồ thị: chữ thường không dấu, số, gạch dưới; bắt đầu bằng chữ; tối đa 48 ký tự. Riêng `DEFAULT` là không gian có sẵn |
| GRA-2 | Trong một không gian, tên đồ thị không trùng |
| GRA-3 | Không tạo được đồ thị khi không gian đã đủ `max_graphs` |
| GRA-4 | Không xóa được `DEFAULT` và không gian còn đồ thị |
| GRA-5 | Mỗi không gian có nhiều nhất một đồ thị mặc định |
| GRA-6 | Tạo đồ thị với mẫu schema sai thì không có gì được tạo |
| GRA-7 | Xóa trắng là thay kho mới rồi xóa cả schema. Người đang đọc kho cũ được đọc nốt |
| GRA-8 | Nhân bản chép schema, và chép cả dữ liệu nếu được chọn. Bản gốc vẫn đọc ghi bình thường trong lúc chép |
| GRA-9 | Kho bỏ đi được xóa ở nền sau khi giao dịch xong. Ứng dụng tắt giữa chừng thì lần chạy sau xóa tiếp |

| API | Việc |
|---|---|
| `GET, POST /graphspaces`, `GET, PUT, DELETE /graphspaces/{s}`, `GET /graphspaces/list` | Không gian |
| `GET /graphspaces/{s}/graphs`, `…/graphs/list`, `…/graphs/default` | Danh sách đồ thị, đồ thị mặc định |
| `POST, PUT, DELETE {g}`, `GET {g}/get` | Tạo, đổi tên hiển thị, xóa, xem một đồ thị |
| `POST {g}/clear`, `POST {g}/clone`, `POST {g}/default` | Xóa trắng, nhân bản, đặt làm mặc định |
| `GET, PUT {g}/graph_read_mode` | Bật, tắt hiện kết quả thuật toán |
| `GET, PUT, DELETE {g}/variables[/{tên}]` | Biến của đồ thị |

Phát: `GraphCreated`, `GraphCloned`, `GraphCleared`, `GraphDeleted`, `SpaceDeleted`.

**Xong khi:** tạo, nhân bản, xóa trắng, xóa chạy đúng khi có người đang đọc và ghi; giao dịch bị hủy thì không để lại dòng SQL nào.

### 3.3 `schema`: khai báo dữ liệu

**Nắm giữ:** khai báo của từng đồ thị và các mẫu schema. **Không đọc, không ghi** đỉnh hay cạnh nào.

Bảng `schema_element`, mỗi khai báo một dòng:

| Cột | Ghi chú |
|---|---|
| `id`, `graph_id` | |
| `kind` | `PROPERTY`, `VERTEX`, `EDGE` |
| `code` | số hiệu ghi xuống RocksDB, không bao giờ dùng lại trong cùng một đồ thị |
| `name` | không trùng trong cùng đồ thị và cùng `kind` |
| `definition` | toàn bộ khai báo dạng JSON: thuộc tính, khóa, chỉ mục, trạng thái, hình thức, lúc tạo |

Chỉ mục nằm trong `definition` của loại sở hữu nó, không có dòng riêng.

Bảng `schema_counter` giữ số hiệu đã cấp tới đâu. Bảng `schema_template`: `id`, `space`, `name`, `script`, `creator`, `created_at`, `updated_at`.

**Thuộc tính** có kiểu `TEXT`, `BOOLEAN`, `BYTE`, `INT`, `LONG`, `FLOAT`, `DOUBLE`, `DATE`, `UUID` hoặc `BLOB`, và chứa một giá trị (`SINGLE`), danh sách (`LIST`) hoặc tập hợp không trùng (`SET`).

Thuộc tính khai báo thêm được hai thứ. **Giá trị mặc định** là giá trị mà đỉnh hoặc cạnh thiếu thuộc tính đó được coi như có. **Cách gộp** cho biết ghi thêm thì làm gì với giá trị đang có: lấy số lớn hơn, nhỏ hơn, cộng dồn, giữ giá trị cũ, hoặc gom vào danh sách hay tập hợp.

**Thuộc tính OLAP** (`OLAP_COMMON`, `OLAP_SECONDARY`, `OLAP_RANGE`) dành cho kết quả tính toán ở bên ngoài ghi vào. Nó không thuộc loại đỉnh nào: khai báo xong là ghi được lên mọi đỉnh. Dữ liệu nằm ở bảng riêng, nên ghi hàng triệu kết quả không phải viết lại đỉnh.

**Loại đỉnh** có cách đặt ID:

| Cách | ID là gì |
|---|---|
| `PRIMARY_KEY` | số hiệu loại đỉnh, dấu `:`, các khóa chính nối bằng `!`. Ví dụ `1:An` |
| `AUTOMATIC` | số do hệ thống cấp |
| `CUSTOMIZE_STRING`, `CUSTOMIZE_NUMBER`, `CUSTOMIZE_UUID` | do người dùng đưa vào |

**Loại cạnh** có ba dạng: thường (`NORMAL`), cha (`PARENT`), con (`SUB`). Loại cha chỉ để gom: hỏi theo loại cha thì ra cạnh của mọi loại con.

| Mã | Luật |
|---|---|
| SCH-1 | Tên từ 1 đến 128 ký tự, dùng được tiếng Việt có dấu và khoảng trắng ở giữa; không bắt đầu bằng `~`, không chứa ký tự điều khiển hay một trong các ký tự `/ \ % ; ,`, vì tên nằm trong địa chỉ của API |
| SCH-2 | Kiểu và số lượng giá trị của thuộc tính không đổi được sau khi tạo |
| SCH-3 | Không xóa được thuộc tính đang có loại đỉnh hoặc loại cạnh dùng |
| SCH-4 | `PRIMARY_KEY` phải có ít nhất một khóa chính. Khóa chính là thuộc tính bắt buộc, một giá trị, không phải `BLOB`. Các cách khác không có khóa chính |
| SCH-5 | Thuộc tính thêm sau khi tạo loại phải là loại cho phép trống, vì dữ liệu cũ chưa có nó |
| SCH-6 | Loại cạnh phải có loại đỉnh nguồn và đích đang tồn tại. Loại cha thì không có đầu, thuộc tính hay chỉ mục |
| SCH-7 | Muốn nối nhiều lần giữa hai đỉnh thì phải có khóa sắp xếp, cùng điều kiện như khóa chính ở SCH-4 |
| SCH-8 | Không xóa được loại đỉnh đang có loại cạnh dùng, hay loại cha đang có loại con |
| SCH-9 | Chỉ mục phải hợp với thuộc tính, theo bảng dưới |
| SCH-10 | Mỗi lần đổi schema là một giao dịch và tăng `version` của đồ thị. Hai người đổi cùng lúc thì lần lượt từng người |
| SCH-11 | Chạy một câu lệnh schema dài mà sai ở giữa thì không phần nào được lưu |
| SCH-12 | Thời hạn sống tính bằng mili giây, không âm; 0 là không có hạn. Mốc tính hạn, nếu có, phải là thuộc tính `DATE`, một giá trị, của chính loại đó |
| SCH-13 | Mọi khai báo mang được thông tin tự đặt (`user_data`). Giá trị mặc định phải đúng kiểu của thuộc tính |
| SCH-14 | Cách gộp phải hợp với kiểu: cộng thì phải là số, lớn hơn và nhỏ hơn thì phải có thứ tự, gom thì phải là danh sách hoặc tập hợp |
| SCH-15 | Thuộc tính bắt buộc đổi được thành cho phép trống, trừ thuộc tính tạo nên ID. Thời hạn sống đổi được |
| SCH-16 | Chỉ mục mà một chỉ mục khác đã làm thay được thì bị từ chối. Thêm chỉ mục rộng hơn thì chỉ mục cũ thừa ra tự bỏ |
| SCH-17 | Khôi phục schema từ nơi khác thì giữ được số hiệu cũ, miễn là số đó chưa có chủ |
| SCH-18 | Thuộc tính OLAP không khai báo trong loại nào, không có cách gộp và giá trị mặc định. `OLAP_RANGE` phải có thứ tự, `OLAP_SECONDARY` và `OLAP_RANGE` chỉ một giá trị và không phải `BLOB`; `OLAP_COMMON` thì không tìm theo được |
| SCH-19 | Câu lệnh schema sửa được thứ đang có: `append()` thêm thuộc tính và thông tin tự đặt, `eliminate()` bỏ thông tin tự đặt, `remove()` xóa hẳn. `displayFields(…)` chọn thuộc tính làm tên hiện trên hình |

| Kiểu chỉ mục | Số thuộc tính | Điều kiện |
|---|---|---|
| `SECONDARY` | 1 hoặc nhiều | không phải `BLOB`; danh sách và tập hợp chỉ được đứng một mình |
| `RANGE` | đúng 1 | số hoặc ngày, một giá trị |
| `SHARD` | 2 trở lên | một giá trị, không phải `BLOB`; thuộc tính cuối là số hoặc ngày |
| `SEARCH` | đúng 1 | `TEXT` |
| `UNIQUE` | 1 hoặc nhiều | một giá trị, không phải `BLOB` |

Trạng thái của một loại hoặc một chỉ mục:

```
        dựng xong                 xóa
CREATING ────────▶ CREATED ────────────▶ DELETING ──▶ biến mất
    │                                       (dữ liệu được dọn ở nền)
    └─ dựng lỗi ──▶ INVALID ── dựng lại ──▶ CREATING
```

Câu truy vấn chỉ dùng chỉ mục `CREATED`. Mỗi lần ghi thì cập nhật chỉ mục `CREATING` và `CREATED`; chỉ mục `INVALID` bị bỏ qua cho tới khi dựng lại. Loại đang `DELETING` không nhận dữ liệu mới, và đỉnh, cạnh của nó không hiện ra nữa.

**Câu lệnh schema** dùng để nhập, xuất và lưu mẫu. Cú pháp giống HugeGraph:

```
graph.schema().propertyKey('tuổi').asInt().ifNotExist().create();
graph.schema().vertexLabel('người').properties('tên', 'tuổi').primaryKeys('tên').nullableKeys('tuổi').create();
graph.schema().indexLabel('người_theo_tuổi').onV('người').by('tuổi').range().create();
```

Bộ đọc chỉ hiểu các lệnh khai báo, không chạy mã. Có `ifNotExist()` thì gặp tên đã có là bỏ qua. Câu lệnh xuất ra không có màu và hình thức. Loại chưa chọn hình thức thì được một màu riêng, và đỉnh hiện khóa chính thay vì ID.

| API | Việc |
|---|---|
| `{g}/schema/propertykeys`, `/vertexlabels`, `/edgelabels` | `GET` danh sách, `POST` tạo, `DELETE ?names=` xóa |
| `PUT {g}/schema/propertykeys/{tên}` | Sửa thông tin tự đặt của thuộc tính, trong đó `~default_value` là giá trị mặc định |
| `DELETE {g}/schema/propertykeys/{tên}/values` | Xóa trắng một thuộc tính OLAP ở mọi đỉnh, chạy nền |
| `{g}/schema/propertykeys/check_using`, `/vertexlabels/check_using` | Tên nào đang được dùng |
| `{g}/schema/vertexlabels/{tên}`, `/edgelabels/{tên}` | `GET` một khai báo, `PUT` sửa hình thức, thêm thuộc tính, thêm và bớt chỉ mục |
| `{g}/schema/vertexlabels/{tên}/link` | Loại cạnh nào nối được từ loại đỉnh này |
| `GET {g}/schema/propertyindexes` | Danh sách chỉ mục |
| `POST {g}/schema/propertyindexes/{tên}/rebuild` | Dựng lại một chỉ mục |
| `GET {g}/schema/graphview` | Schema dạng hình |
| `GET, POST {g}/schema/groovy`, `GET …/groovy/export` | Xuất, chạy câu lệnh schema |
| `/graphspaces/{s}/schematemplates…` | Mẫu schema |

Phát: `IndexAdded`, `IndexRemoved`, `LabelRemoved`. Nghe: `GraphCreated`, `GraphCloned`, `GraphCleared`, `GraphDeleted`, `SpaceDeleted`.

**Xong khi:** mỗi luật SCH có kiểm thử; xuất câu lệnh rồi chạy lại trên đồ thị trống cho ra đúng schema cũ.

### 3.4 `task`: tác vụ nền

**Nắm giữ:** hàng đợi, trạng thái, tiến độ, kết quả. **Không biết** việc đó tính cái gì.

Bảng `task`: `id`, `graph_id`, `type`, `name`, `status`, `progress` (0 đến 100), `input`, `result`, `system`, `creator`, `created_at`, `updated_at`.

```
new ──▶ running ──▶ success
 │         ├──────▶ failed
 └─────────┴──────▶ cancelled
```

| Mã | Luật |
|---|---|
| TSK-1 | Dòng tác vụ được ghi trong cùng giao dịch với thay đổi sinh ra nó. Giao dịch hủy thì tác vụ cũng không có |
| TSK-2 | Tác vụ chỉ bắt đầu sau khi giao dịch đó xong |
| TSK-3 | Ứng dụng tắt giữa chừng thì lần chạy sau làm lại việc dở từ đầu. Vì vậy chạy lại phải an toàn |
| TSK-4 | Tối đa 4 tác vụ cùng lúc, chỉnh được. Mỗi đồ thị chỉ chạy một tác vụ hệ thống tại một thời điểm, theo thứ tự |
| TSK-5 | Tác vụ hệ thống, như dựng chỉ mục hay dọn loại đã xóa, thì không hủy và không xóa được khi chưa xong |
| TSK-6 | Hủy là báo cho việc tự dừng ở lần kiểm tra gần nhất, không cắt ngang |
| TSK-7 | Xóa đồ thị thì hủy mọi tác vụ của nó, kể cả tác vụ hệ thống |
| TSK-8 | Tác vụ chạy với quyền của người tạo ở lúc chạy, không phải lúc gửi. Người khác chỉ thấy tác vụ đó khi đổi được cả đồ thị, tức là ghi và xóa được mọi loại |

| API | Việc |
|---|---|
| `GET {g}/async-tasks`, `…/ids?ids=`, `…/{id}` | Danh sách có lọc, xem một hoặc nhiều tác vụ. Thời điểm tạo và cập nhật tính bằng mili giây |
| `POST {g}/async-tasks/cancel/{id}`, `DELETE {g}/async-tasks?ids=` | Hủy, xóa |

Nghe: `GraphDeleted`.

**Xong khi:** tắt ứng dụng giữa lúc đang dựng chỉ mục rồi mở lại thì chỉ mục vẫn dựng xong và đúng.

### 3.5 `graphdata`: đỉnh và cạnh

**Nắm giữ:** đỉnh, cạnh và mọi dòng phụ của chúng trong RocksDB, cách xếp ở [COT-LOI.md](COT-LOI.md). **Không biết** Gremlin, Cypher hay ai đang đăng nhập.

| Mã | Luật |
|---|---|
| ELE-1 | Chỉ ghi thuộc tính đã khai báo, đúng kiểu, không thiếu thuộc tính bắt buộc. Số vượt khoảng của kiểu thì báo lỗi, không tự cắt bớt |
| ELE-2 | ID đúng theo cách đặt của loại đỉnh. Thêm đỉnh đã có ID đó thì thay toàn bộ thuộc tính; nếu đỉnh cũ thuộc loại khác thì báo lỗi |
| ELE-3 | Cạnh phải có đủ hai đầu, đúng loại đỉnh đã khai báo |
| ELE-4 | Bảy bảng luôn khớp nhau sau mỗi giao dịch |
| ELE-5 | Xóa đỉnh thì mất mọi cạnh của nó. Trên 1000 cạnh thì xóa theo đợt |
| ELE-6 | Khóa chính, khóa sắp xếp và hai đầu cạnh không sửa được |
| ELE-7 | Chỉ mục `UNIQUE`: hai đỉnh cùng loại không có cùng giá trị, kể cả khi hai người thêm cùng lúc. Có thuộc tính trống thì không tính |
| ELE-8 | Thời hạn sống tính từ lần ghi cuối, hoặc từ mốc đã khai báo. Hết hạn thì không thấy nữa ngay lập tức; phần chiếm chỗ được dọn mỗi phút, chỉnh được |
| ELE-9 | Tìm kiếm chọn đường rẻ nhất: theo ID, theo chỉ mục, theo loại, cuối cùng mới quét hết. Kết quả luôn được kiểm lại với đủ mọi điều kiện |
| ELE-10 | Chỉ mục dựng lúc đang có người ghi thì không sót và không thừa dòng nào |
| ELE-11 | Mọi lần ghi cùng lúc vào một đồ thị phải theo cùng một phiên bản schema. Schema vừa đổi thì lần ghi đang dở được làm lại theo bản mới |
| ELE-12 | Ghi gộp vào đỉnh hoặc cạnh đã có thì chỉ đụng tới những thuộc tính được đưa vào, mỗi thuộc tính theo cách đã chọn: lấy giá trị mới, cộng dồn, lấy số lớn hơn hoặc nhỏ hơn; với danh sách thì nối, gộp, lấy phần chung hoặc bớt đi. Đỉnh để hệ thống tự sinh ID thì lần nào cũng là đỉnh mới |
| ELE-13 | Đỉnh hoặc cạnh thiếu thuộc tính có giá trị mặc định thì coi như có giá trị đó, cả khi đọc, khi tìm, và với dữ liệu ghi từ trước lúc khai báo |
| ELE-14 | Thuộc tính có khai báo cách gộp thì mỗi lần ghi thêm được gộp vào giá trị đang có |
| ELE-15 | Giá trị của thuộc tính OLAP: ghi lại thì thay, sửa đỉnh thì còn nguyên, xóa đỉnh thì mất. Chỉ hiện trên đỉnh khi đồ thị bật `graph_read_mode`, và chỉ với người xem được cả đồ thị |
| ELE-16 | Nhập cả nhóm đỉnh và cạnh (cùng dạng với file JSON xuất ra) thì hoặc ghi hết, hoặc không ghi gì, và lỗi nói rõ nằm ở đâu |
| ELE-17 | Số đỉnh và cạnh đếm xong thì được nhớ lại, dùng tiếp khi dữ liệu chưa đổi. Vừa có ai ghi hay xóa là phải đếm lại. Người chỉ được xem vài loại thì số của họ được đếm riêng, không lẫn với số của người xem được hết |

Giá trị trong JSON:

| Kiểu | Nhận | Trả |
|---|---|---|
| Số | số; chữ chỉ gồm số cũng được | số |
| `DATE` | `2026-12-23`, `2026-12-23 14:30:00`, `2026-12-23 14:30:00.123` | `2026-12-23 14:30:00.000` |
| `BLOB` | chuỗi base64 | chuỗi base64 |
| `UUID` | chuỗi UUID | chuỗi UUID |
| `LIST`, `SET` | mảng, hoặc một chuỗi ngăn bằng dấu phẩy | mảng |

ID của cạnh trả ra dạng `S1:An>1>1>>S1:Bình`: đỉnh nguồn, số hiệu loại cha, số hiệu loại, khóa sắp xếp, đỉnh đích. Chữ đầu của mỗi đỉnh cho biết ID là chữ (`S`), số (`L`) hay UUID (`U`).

| API | Việc |
|---|---|
| `GET {g}/vertex?label=&id=`, `GET {g}/edge?id=` | Xem một đỉnh, một cạnh |
| `POST {g}/vertex`, `POST {g}/edge` | Thêm |
| `PUT {g}/vertex`, `PUT {g}/edge` | Sửa những thuộc tính được gửi lên; gửi `null` là bỏ thuộc tính đó |
| `PUT {g}/vertices/olap` | Ghi giá trị thuộc tính OLAP lên tối đa 1.000 đỉnh có sẵn; được hết hoặc không được gì |
| `DELETE {g}/vertex?label=&id=`, `DELETE {g}/edge?id=` | Xóa |
| `GET {g}/vertexlabel/{loại}`, `GET {g}/edgelabel/{loại}` | Khai báo của một loại, để màn hình vẽ ô nhập |
| `POST {g}/import` | Thêm hoặc sửa cả một nhóm đỉnh và cạnh, cùng dạng với file JSON xuất ra. Một chỗ sai thì không ghi gì, và nói rõ sai ở đâu (ELE-16) |
| `GET {g}/gremlin-query`, `GET, POST {g}/statistics` | Số đỉnh, số cạnh, tổng và theo từng loại; dung lượng trên đĩa tính bằng KB |

ID nằm trong nội dung hoặc tham số, không nằm trong đường dẫn, vì ID chứa được cả dấu gạch chéo.

Kết quả lớn thì đọc từng phần: mỗi phần mang theo chỗ đọc tiếp, đọc hết các phần thì gặp mỗi đỉnh, mỗi cạnh đúng một lần.

Miền khác dùng `GraphDataService.read(đồ thị, việc)` và `GraphDataService.write(đồ thị, việc)`: trong `read` chỉ thấy một thời điểm, trong `write` thì được hết hoặc không được gì.

Nghe: `IndexAdded`, `IndexRemoved`, `LabelRemoved`. Mỗi sự kiện thành một tác vụ hệ thống.

**Xong khi:** sau hàng nghìn thao tác ngẫu nhiên từ nhiều luồng, đọc lại bảy bảng vẫn khớp nhau từng dòng.

### 3.6 `query`: truy vấn

**Nắm giữ:** hai bảng dưới đây. **Không đọc thẳng** RocksDB, mọi thứ lấy qua `graphdata`.

- `query_history`: `graph_id`, `username`, `language` (`GREMLIN`, `CYPHER`, `ALGORITHM`), `content`, `status`, `duration` (mili giây), `error`, `task_id` nếu chạy nền, `created_at`.
- `saved_query`: `graph_id`, `username`, `language`, `name`, `content`, `created_at`.

| Mã | Luật |
|---|---|
| QRY-1 | Câu nào cũng có giới hạn, chỉnh được ở mục 4. Chạm giới hạn thời gian hoặc số lần đọc thì câu bị dừng và báo lỗi |
| QRY-2 | Chạm giới hạn kết quả thì báo rõ là danh sách bị cắt, không im lặng bỏ bớt. Hình của một câu dừng ở 1000 đỉnh, hình xem trước và hình mở rộng dừng ở 300 đỉnh; hình nào cũng tối đa 500 cạnh, và cạnh nào đã vẽ thì có đủ hai đầu |
| QRY-3 | Chỉ nhận câu Gremlin thuần, không chạy mã Groovy, không đọc ghi được file trên máy chủ |
| QRY-4 | Một lần chạy là một giao dịch: sai ở bước cuối thì những bước trước cũng không được ghi. Người chạy phải có quyền ghi loại đó |
| QRY-5 | Điều kiện có chỉ mục phù hợp thì phải dùng chỉ mục |
| QRY-6 | Câu chạy lâu thì gửi thành tác vụ nền, xem lại kết quả và hủy được. Máy chủ tắt giữa chừng thì lần sau câu đọc được chạy lại, còn câu đang ghi thì báo lỗi, vì chạy lại có thể ghi hai lần |
| QRY-7 | Gõ sai tên loại, tên thuộc tính hay tên hàm thì báo lỗi kèm tên gần giống nhất, không trả về danh sách rỗng. Sai cú pháp thì chỉ ra dòng và ký tự |
| QRY-8 | Lịch sử và câu đã lưu là của riêng từng người trên từng đồ thị. Xem được 500 lần chạy gần nhất; lưu tối đa 500 câu mỗi ngôn ngữ, tên không trùng |
| QRY-9 | Nhiều người ghi cùng lúc bằng Cypher thì không mất thay đổi: cùng `MERGE` một đỉnh chỉ ra một đỉnh, cùng `SET c.lần = c.lần + 1` thì được cộng đủ |
| QRY-10 | Cypher tự chọn thứ tự làm rẻ nhất, dựa vào số đỉnh, số cạnh và chỉ mục đang có, không theo thứ tự người viết. Chỉ hỏi có bao nhiêu thì đếm khóa, không đọc nội dung |
| QRY-11 | `EXPLAIN` cho xem kế hoạch mà không chạy. `PROFILE` chạy thật, và cho biết từng bước đọc bao nhiêu. Với Gremlin thì thêm bước `profile()` vào cuối câu, kết quả hiện cùng một dạng |
| QRY-12 | Câu chậm vì thiếu chỉ mục thì có lời khuyên nên thêm chỉ mục nào |
| QRY-13 | Xem quanh một đỉnh hoặc mở rộng nó thì loại quan hệ nào cũng có mặt, dù một loại có hàng nghìn cạnh. Mỗi loại kèm tổng số đúng, đếm tới 10.000 |
| QRY-14 | Câu Cypher chỉ đọc mà nặng thì nhiều nhân máy cùng làm. Kết quả, thứ tự các dòng, số lần đọc và lời báo lỗi giống hệt khi chạy trên một luồng. Câu ghi, câu có `PROFILE` và lúc máy chủ không còn nhân nào rảnh thì chạy trên một luồng |

| Giới hạn | Chạy ngay | Chạy nền |
|---|---|---|
| Thời gian | 30 giây | 10 phút |
| Đỉnh và cạnh đọc ra | 800 nghìn | 10 triệu |
| Kết quả giữ lại | 1000 | 10 nghìn |

Tối đa 8 câu chạy ngay cùng lúc, câu sau thì chờ. Một câu dài tối đa 20 nghìn ký tự.

Với câu chạy ngay, thời gian tính từ lúc đưa vào hàng đợi. Nếu hết hạn trước khi luồng nhận việc, máy chủ gỡ câu khỏi hàng đợi và trả HTTP 429. Lúc chuyển từ đọc sang ghi hoặc chạy lại giao dịch, câu chỉ còn phần thời gian chưa dùng. Nếu đã bắt đầu mở kho hoặc chốt giao dịch, máy chủ chờ thao tác đó kết thúc an toàn. Vì vậy thời gian chờ phản hồi HTTP có thể dài hơn thời gian cho phép xử lý câu.

Một câu nặng được thêm tối đa nửa số nhân của máy, câu chỉ đọc ít dữ liệu thì không chia. Giới hạn ở bảng trên tính cho cả câu, không phải cho từng luồng. Kết quả có trường `threads` cho biết bao nhiêu luồng đã cùng làm, kể cả luồng chính.

| API | Việc |
|---|---|
| `GET {g}/preview` | Một phần đồ thị để vẽ ngay khi mở trang, ưu tiên những đỉnh có cạnh |
| `GET {g}/search?text=&label=&after=` | Tìm đỉnh theo tên, không phân biệt dấu. Chỉ dùng `after` của trang trước khi giữ nguyên không gian, đồ thị, từ khóa và nhãn |
| `GET {g}/surroundings?id=&label=&edge_label=&size=` | Một đỉnh và những gì nối với nó (QRY-13) |
| `POST {g}/cypher/explain` | Xem trước cách chạy một câu, hoặc chạy và đo từng bước. Không vào lịch sử nếu chỉ xem |
| `PUT {g}/gremlin-query` | Mở rộng một đỉnh trên hình: theo chiều, theo loại cạnh (không chọn là mọi loại), theo điều kiện của cạnh: bằng, khác, lớn hơn, nhỏ hơn, trong khoảng, chứa chữ |
| `POST {g}/gremlin-query`, `POST {g}/cypher` | Chạy ngay. Gửi `{"content": "câu", "parameters": {"tên": "An"}}`; `parameters` bỏ được |
| `POST {g}/gremlin-query/async-task`, `POST {g}/cypher/async-task` | Chạy ở nền, trả về `{"task_id": 12}`. Xem kết quả bằng API của `task` |
| `GET {g}/execute-histories?type=` | Lịch sử, mới nhất đứng trước; `type` là 1 với thuật toán, 6 với Gremlin, 7 với Cypher |
| `GET, POST {g}/gremlin-collections`, `PUT, DELETE …/{id}` | Câu đã lưu. Danh sách nhận `type` (`GREMLIN`, `CYPHER`), `content` để tìm theo tên hoặc nội dung, `time_order` hoặc `name_order` (`asc`, `desc`) |

Kết quả chạy ngay có đủ ba dạng, để giao diện chuyển qua lại mà không phải chạy lại câu:

```json
{
  "graph_view": {"vertices": [], "edges": []},
  "table_view": {"header": ["tên"], "rows": [{"tên": "An"}]},
  "json_view": {"data": [{"tên": "An"}]},
  "graph_truncated": false, "graph_node_limit": 1000, "graph_edge_limit": 500,
  "result_truncated": false, "result_limit": 1000
}
```

Câu bắt đầu bằng `EXPLAIN` hoặc `PROFILE` thì có thêm `plan_view`: cây các bước, mỗi bước có số dòng ước tính và số lần đọc thật.

Kết quả chỉ có đỉnh thì hình tự nối thêm các cạnh giữa những đỉnh đó.

Trong lịch sử, `duration` là số mili giây, câu chưa xong thì để trống. Giao diện tự đổi ra "35 ms", "1,4 giây" theo ngôn ngữ.

#### Gremlin

Bộ máy là Apache TinkerPop 3.8.3, đọc câu theo văn phạm `gremlin-lang`. Một lần chạy viết được nhiều câu, ngăn bằng `;` hoặc xuống dòng: câu nào cũng được chạy, kết quả là của câu cuối.

- Điều kiện `has()` đứng ngay sau `g.V()` hoặc `g.E()` được gộp vào bước tìm, nên dùng được chỉ mục.
- `g.V().count()` và `g.V().hasLabel('x').count()` chỉ đếm khóa, không tính vào giới hạn đọc.
- `addV()` trùng ID với đỉnh đã có thì báo lỗi, không ghi đè.
- Không chạy: `io()`, `subgraph()`, các bước tính trên cả đồ thị (`pageRank()`, `shortestPath()`…), hàm tự viết bằng Groovy.
- Tìm theo từ, dùng chỉ mục `SEARCH`: `g.call('search', ['label': 'người', 'key': 'tên', 'text': 'nguyen'])`. `TextP.containing` cũng chạy, nhưng phải đọc hết các đỉnh của loại đó.
- Tham số gửi kèm thì viết trần trong câu: `g.V().has('người', 'tên', x)` với `{"x": "An"}`.
- Sửa thuộc tính dựa trên giá trị cũ thì không được bảo vệ như QRY-9. Việc đó nên viết bằng Cypher.

#### Cypher

Bộ máy tự viết, theo cú pháp openCypher 9 cùng vài phần mới hơn của Neo4j.

| Có | |
|---|---|
| Đọc | `MATCH`, `OPTIONAL MATCH`, `WHERE`, `WITH`, `UNWIND`, `RETURN`, `DISTINCT`, `ORDER BY`, `SKIP`, `LIMIT`, `UNION`, `UNION ALL`, `CALL { }`, `CALL db.labels()`, `db.relationshipTypes()`, `db.propertyKeys()` |
| Ghi | `CREATE`, `MERGE` (`ON CREATE SET`, `ON MATCH SET`), `SET` (`=`, `+=`), `REMOVE` thuộc tính, `DELETE`, `DETACH DELETE`, `FOREACH` |
| Mẫu | nhiều loại `:A\|B`, nhiều bước `*1..3`, đặt tên cho đường đi, `shortestPath`, `allShortestPaths`, `EXISTS { }`, `COUNT { }`, danh sách từ mẫu `[(a)-->(b) \| b.tên]` |
| Biểu thức | tham số `$x`, `CASE`, `IN`, `=~`, `STARTS WITH`, `ENDS WITH`, `CONTAINS`, `[x IN … WHERE … \| …]`, `all`, `any`, `none`, `single`, `reduce`, `n {.tên, …}` |
| Hàm gộp | `count`, `sum`, `avg`, `min`, `max`, `collect`, có `DISTINCT` |
| Hàm | trên đỉnh, cạnh và đường đi: `id`, `elementId`, `labels`, `type`, `properties`, `keys`, `startNode`, `endNode`, `nodes`, `relationships`, `length`; cùng các hàm về chữ, số, danh sách, ngày giờ và đổi kiểu |

Khác với Neo4j ở những điểm sau:

- `id` trong `{id: 1}` hay `n.id` là ID của đỉnh, nếu schema không có thuộc tính nào tên `id`. Viết `` `~id` `` thì luôn là ID.
- Mỗi đỉnh chỉ có một loại, và không đổi được loại.
- `search(n.tên, 'nguyen')` tìm theo từ, không phân biệt dấu, và dùng chỉ mục `SEARCH` nếu có.
- `ORDER BY` xếp được theo một hàm gộp không có trong `RETURN`: `RETURN n.tên ORDER BY count(*) DESC`.
- `CREATE` trùng ID, hoặc trùng cạnh của loại chỉ cho một cạnh giữa hai đỉnh, thì báo lỗi.
- Câu ghi không có `RETURN` thì trả về số đỉnh, cạnh và thuộc tính đã đổi.
- Chưa có: `LOAD CSV`. Khai báo loại và chỉ mục thì làm ở màn hình schema.

Trong một giao dịch ghi, câu đọc thấy dữ liệu mới nhất đã ghi xong của người khác (mức cô lập Read Committed), chứ không phải ảnh chụp lúc bắt đầu như câu chỉ đọc.

**Xong khi:** bộ câu Gremlin mẫu cho kết quả giống TinkerGraph, là đồ thị trong bộ nhớ của chính TinkerPop; và hàng nghìn mẫu `MATCH` ngẫu nhiên cho đúng tập kết quả của cách thử hết mọi khả năng.

### 3.7 `algorithm`: thuật toán

**Không có bảng riêng.** Lần chạy là một tác vụ của `task`. Kết quả do `graphdata` giữ trong bảng `OLAP` của kho, còn dòng lịch sử thì nhờ `query` ghi.

**Đi từ vài đỉnh** (OLTP), trả lời ngay:

| Nhóm | Thuật toán, trong ngoặc là tên trên API |
|---|---|
| Vùng quanh một đỉnh | đúng k bước (`kout`), trong k bước (`kneighbor`), hàng xóm chung của hai đỉnh (`sameNeighbors`) hoặc nhiều cặp (`sameneighborsbatch`), mạng quanh vài đỉnh (`egonet`) |
| Đường đi | ngắn nhất (`shortestPath`), mọi đường ngắn nhất (`allshortestpaths`), theo trọng số (`weightedshortestpath`), từ một đỉnh tới mọi đỉnh (`singlesourceshortestpath`), giữa từng cặp trong một nhóm (`multinodeshortestpath`), mọi đường (`paths`), giữa hai nhóm đỉnh (`advancedPaths`), theo mẫu tự đặt (`customizedpaths`, `templatepaths`) |
| Hình dạng | vòng kín (`rings`), tia (`rays`), điểm gặp nhau (`crosspoints`), điểm gặp nhau theo mẫu (`customizedcrosspoints`) |
| Giống nhau và gợi ý | `jaccardSimilarity`, `adamicadar`, `resourceallocation`, đồng dạng hình thoi (`fusiformsimilarity`), xếp hạng cá nhân (`personalrank`), xếp hạng hàng xóm (`neighborrank`) |
| Đếm | số đỉnh gặp khi đi theo một mẫu nhiều bước (`count`) |

**Trên toàn đồ thị** (OLAP), chạy nền:

| Nhóm | Thuật toán |
|---|---|
| Quan trọng | `pagerank`, PageRank cá nhân (`ppr`), bậc (`degree`), `closeness_centrality`, `betweenness_centrality`, `stress_centrality`, `eigenvector_centrality`, trung tâm và nguồn dẫn (`hits`) |
| Cộng đồng | `louvain` và `leiden` (có trọng số nếu chọn thuộc tính), lan truyền nhãn (`lpa`), `slpa`, liên thông yếu (`wcc`), liên thông mạnh (`scc`), `kcore` |
| Khoảng cách | từ một nguồn (`sssp`), k bước (`kout`), độ sâu (`depth`), độ giống nhau với một đỉnh (`jaccard`) |
| Giống nhau | từng cặp đỉnh có chung hàng xóm (`node_similarity`), đồng dạng hình thoi (`fusiform_similarity`), vector để tìm đỉnh giống nhau (`fastrp`) |
| Chỗ yếu của mạng | đỉnh và cạnh mà bỏ đi thì mạng bị tách rời (`articulation_points`, `bridges`), cây khung nhỏ nhất (`minimum_spanning_tree`) |
| Hình dạng | đếm tam giác (`triangle_count`), hệ số cụm (`clustering_coefficient`), vòng kín (`cycle_detection`), chuỗi có điều kiện (`links`), đồ thị con khớp mẫu (`subgraph_match`), số liệu chung (`subgraph_stat`) |
| Lấy mẫu | đi ngẫu nhiên, có trọng số và kiểu node2vec (`random_walk`) |
| Đếm | số đỉnh (`vertex_count`), số cạnh (`edge_count`) theo từng loại |

| Mã | Luật |
|---|---|
| ALG-1 | Thuật toán đi từ vài đỉnh chạy trong một ảnh chụp, có giới hạn số bước, số đỉnh ghé qua và bậc của đỉnh. Nó cũng chịu giới hạn thời gian và số lần đọc như một câu truy vấn chạy ngay (QRY-1) |
| ALG-2 | Thuật toán toàn đồ thị là tác vụ nền, có tiến độ và hủy được |
| ALG-3 | Tính trước bộ nhớ cần dùng. Không đủ thì từ chối ngay, không chạy tới khi hết bộ nhớ |
| ALG-4 | Cùng dữ liệu, cùng tham số thì ra cùng kết quả, kể cả khi dùng nhiều nhân máy |
| ALG-5 | Mỗi đồ thị giữ 20 kết quả mới nhất của thuật toán toàn đồ thị, không kể bộ vector (ALG-8). Xóa tác vụ thì xóa luôn kết quả |
| ALG-6 | Bật `graph_read_mode` thì đỉnh có thêm thuộc tính tên `~tên_thuật_toán`, lấy từ lần chạy mới nhất. Dùng được trong Gremlin và Cypher như thuộc tính thường, nhưng không sửa được |
| ALG-7 | Tìm những đỉnh giống một đỉnh, chỉ trong các đỉnh cùng loại, theo ba mặt: **quan hệ** (nối với cùng những ai), **hoạt động** (mỗi loại quan hệ có bao nhiêu cạnh, số trung bình trên cạnh là bao nhiêu), **đặc điểm** (thuộc tính của chính nó). Không chọn thì xét quan hệ và hoạt động. Mỗi đỉnh tìm được kèm điểm từng mặt và lý do đọc từ dữ liệu hiện tại: nối thẳng với nhau bằng gì, cùng nối tới ai, loại quan hệ nào nhiều ngang nhau |
| ALG-8 | Mỗi đồ thị giữ một bộ vector mới nhất, và nói rõ nó được tính lúc nào. Đỉnh thêm sau lúc đó thì báo là chưa có, không coi là không giống ai. Đỉnh đã xóa thì không hiện |
| ALG-9 | Chỉ người xem được cả đồ thị mới tính và tìm được đỉnh giống nhau, vì điểm số nói lên cả phần dữ liệu người đó không được xem. Vector không xem và không tải ra được |

| API | Việc |
|---|---|
| `POST {g}/algorithms/oltp/{tên}` | Chạy và chờ kết quả. Thân là các tham số |
| `POST {g}/algorithms/olap/{tên}` | Gửi chạy nền, trả về `{"task_id": 12}` |
| `GET {g}/algorithms/olap`, `…/{id}` | Các lần chạy; tham số, tiến độ và tóm tắt của một lần |
| `GET {g}/algorithms/olap/{id}/rows?label=` | Một trang kết quả, kèm hình của những đỉnh trong trang. Lọc theo loại đỉnh thì chỉ xem trong 200.000 dòng đầu |
| `GET {g}/algorithms/olap/{id}/csv` | Tải hết kết quả |
| `GET {g}/algorithms/similar?vertex=&by=&limit=` | Những đỉnh giống một đỉnh (ALG-7). `by` là `RELATIONS`, `ACTIVITY`, `TRAITS`, cách nhau bằng dấu phẩy; `limit` tối đa 50. Chưa có vector thì `computed_at` là `null`: gọi `POST {g}/algorithms/olap/fastrp` để tính |

Tham số của những thuật toán vừa thêm:

| Thuật toán | Tham số |
|---|---|
| `hits` | `hits.score` (`authority`, `hub`), `hits.diff_threshold` |
| `minimum_spanning_tree` | `spanning_tree.weight_property` (bắt buộc), `spanning_tree.largest` để lấy cây lớn nhất |
| `node_similarity`, `fusiform_similarity` | `.direction`, `.min_neighbors`, `.alpha`, `.top`, `.skip_degree`; riêng `fusiform_similarity` có `.min_similars` |
| `random_walk` | `.per_vertex`, `.length`, `.direction`, `.weight_property`, `.return_factor`, `.inout_factor` |

Chỗ nào nhận ID của đỉnh thì trên giao diện gõ tên cũng được. Trong ba mặt giống nhau của ALG-7, đỉnh chỉ thuộc về một chủ, như điện thoại hay tài khoản của một người, được tính chung với chủ của nó. Cách tính ở [THIET-KE.md](THIET-KE.md), mục 5.

Thuật toán toàn đồ thị lọc được phần cần tính bằng biểu thức Cypher: `filter.vertex_expr` với biến `n`, `filter.edge_expr` với biến `r`.

**Xong khi:** mỗi thuật toán cho kết quả giống một cách tính đơn giản, dễ kiểm, trên hàng trăm đồ thị nhỏ ngẫu nhiên.

### 3.8 `ingest`: nhập dữ liệu

**Nắm giữ:** `datasource` (nguồn của một không gian), `import_job` (việc nhập của một đồ thị: đọc nguồn nào, cột nào thành gì, khi nào chạy), `import_run` (từng lần chạy), file đã tải lên và file dòng hỏng. **Không tự ghi** vào kho, mọi thứ qua `graphdata`.

Một việc nhập đi qua bốn bước: đọc nguồn thành từng **dòng** gồm các ô có tên → đổi chữ thành giá trị đúng kiểu → mỗi dòng tạo ra bao nhiêu đỉnh và cạnh cũng được → ghi theo đợt.

| Nguồn | Đọc thế nào | Lần sau đọc tiếp nhờ |
|---|---|---|
| File Excel, CSV, JSON | Tải lên qua giao diện. File Excel nhiều trang thì chọn trang, hoặc nhập cả bộ (ING-14). Tự đoán bảng mã và dấu ngăn cột; đọc được cả file nén gzip | Số dòng đã đọc |
| HDFS | Một file hoặc cả thư mục, qua WebHDFS. Chưa có Kerberos | Tên file và số dòng đã đọc |
| Cơ sở dữ liệu | PostgreSQL, MySQL, SQL Server, Oracle: một bảng hoặc một câu `SELECT` | Khóa chính, hoặc các cột người dùng chỉ ra |
| Kafka | Một topic, tin viết kiểu CSV hoặc JSON. Đọc từng lượt hoặc chạy suốt | Vị trí của từng phân vùng |
| Đồ thị khác | Mọi đỉnh hoặc cạnh của một loại, trong cùng không gian | ID cuối cùng đã đọc |

| Mã | Luật |
|---|---|
| ING-1 | Có ba bộ dữ liệu mẫu bằng tiếng Việt: Truyện Kiều (`kieu`), phim ảnh (`phim`), người và phần mềm (`phan_mem`). Nạp mẫu chỉ thêm thứ còn thiếu, không sửa và không xóa gì; bấm lại lần nữa vẫn an toàn |
| ING-2 | Đọc đúng năm loại nguồn ở bảng trên. Xem thử 20 dòng đầu trước khi lưu. Dữ liệu sai bảng mã thì báo lỗi, không âm thầm thay chữ |
| ING-3 | Dòng hỏng được ghi ra một file riêng, kèm số dòng và lý do, sửa xong nhập lại được ngay. Nó không kéo theo dòng khác. Quá số dòng hỏng cho phép thì dừng |
| ING-4 | Tắt máy hay bấm dừng ở bất kỳ lúc nào rồi chạy tiếp, mỗi dòng vẫn được tính **đúng một lần**, kể cả khi đang cộng dồn. Làm được vì chỗ đang đọc nằm trong đồ thị, cùng giao dịch với dữ liệu |
| ING-5 | Mật khẩu của nguồn được mã hóa khi lưu và không bao giờ trả ra API. Đổi địa chỉ của nguồn thì phải nhập lại mật khẩu |
| ING-6 | Chỉ đọc file đã tải lên; chỉ nối tới máy chủ có trong `GRAPH_INGEST_HOSTS`. Nguồn chỉ bị đọc, không bao giờ bị sửa |
| ING-7 | Ai ghi được đồ thị thì tạo được việc nhập cho nó, nhưng việc đó không ghi được quá quyền của người tạo. Việc của người khác thì phải ghi và xóa được mọi loại của đồ thị đó mới sửa được. Nguồn nối ra máy khác thì chỉ quản trị không gian khai báo được |
| ING-8 | Chạy theo lịch với quyền của người lưu lần cuối; người đó mất quyền thì lần chạy báo lỗi, tài khoản bị xóa thì lịch tự tắt. Máy chủ tắt lâu thì khi mở lại chỉ chạy bù một lần. Lần trước chưa xong thì bỏ qua, chờ lần hẹn kế |
| ING-9 | Dừng được ở trang nhập hoặc trang tác vụ. Xóa đồ thị thì việc nhập và file dòng hỏng của nó cũng hết |
| ING-10 | Đồ thị gửi được mỗi lần thêm, sửa, xóa đỉnh và cạnh ra Kafka. Giao dịch ghi được thì chắc chắn có tin, giao dịch hỏng thì không có tin nào. Ghi lại đúng dữ liệu đang có thì không phải là đổi |
| ING-11 | Mỗi tin tới **ít nhất một lần**; gửi lại thì vẫn mang số cũ. Tin của cùng một đỉnh hoặc một cạnh được gửi đúng thứ tự, và mang số tăng dần để bên nhận bỏ được tin cũ khi có gửi lại. Kafka hỏng thì thay đổi nằm chờ trong kho và việc ghi đồ thị vẫn bình thường |
| ING-12 | Mặc định không gửi gì. Quản trị không gian bật cho từng đồ thị: chỉ báo ID, hoặc kèm thuộc tính. Địa chỉ Kafka thì chỉ người vận hành đặt được |
| ING-13 | Dựng được đồ thị từ một cơ sở dữ liệu quan hệ có sẵn. Máy đọc khóa chính, khóa ngoại rồi đề xuất: bảng có khóa thành loại đỉnh, bảng chỉ để nối hai bảng thành loại cạnh, mỗi khóa ngoại còn lại thành một loại cạnh **mang đúng tên cột**, đi theo chiều cột trỏ tới. Người dùng sửa được trước khi dựng: đổi tên, đổi chiều, bỏ bớt, tự thêm mối nối. Dựng lại thì theo đúng những gì đã chọn lần trước, không sinh ra đỉnh hay cạnh trùng. Đồ thị khác đặt trùng tên bộ thì có nguồn riêng, không ghi đè nguồn của nhau |
| ING-14 | Dựng được đồ thị từ một bộ file, mỗi file hoặc mỗi trang Excel là một bảng. File không khai báo quan hệ nên **không cột nào tự thành quan hệ**: máy chỉ nêu các cột khớp nhau kèm số đếm, người dùng đồng ý thì mới dùng, xem ở dưới. Nhập lần sau vào cùng loại thì giữ kiểu thuộc tính đang có nếu ít nhất một nửa số ô hợp kiểu đó; ô không hợp thành dòng hỏng, chứ không sinh thuộc tính mới |

Nối tới cơ sở dữ liệu không được thì nói rõ là sai mật khẩu, không có cơ sở dữ liệu tên đó, hay không tới được máy kia.

Đợt đầu có 1.000 dòng, sau đó tăng dần tới 1.000 dòng cho mỗi luồng ghi, nhiều nhất 8 luồng. Cả đợt vẫn là một giao dịch (CHU-10).

| API | Việc |
|---|---|
| `POST {g}/sample?dataset=` | Nạp dữ liệu mẫu |
| `GET, POST /graphspaces/{s}/datasources`, `PUT, DELETE …/{id}` | Các nguồn |
| `POST …/datasources/files?name=` | Tải file lên, trả về định dạng đoán được |
| `GET …/datasources/{id}/preview`, `POST …/datasources/preview` | Xem thử nguồn đã lưu, nguồn đang khai báo |
| `POST …/datasources/tables` | Các bảng của cơ sở dữ liệu đang khai báo |
| `POST …/datasources/files/tables?name=` | Tải lên một file cho cả bộ. Trả về từng bảng trong file |
| `POST {g}/imports/database/plan`, `POST {g}/imports/database` | Đề xuất cách dựng từ cơ sở dữ liệu; dựng và nhập. Phải có quyền đổi cấu trúc |
| `POST {g}/imports/files/plan`, `POST {g}/imports/files` | Như trên, với bộ file. Lời gọi thứ nhất nhận thêm `keys` (bảng → cột phân biệt các dòng do người dùng chọn) và `accept_suggestions` (`true` là dùng hết các mối nối gợi ý, mặc định `false`) |
| `GET, POST {g}/imports`, `GET, PUT, DELETE …/{id}` | Các việc nhập |
| `POST …/imports/{id}/run`, `…/stop` | Chạy (`{"resume": true}` là chạy tiếp chỗ đang dở), dừng |
| `GET …/imports/{id}/runs`, `…/runs/{lần}/errors`, `…/errors/file` | Các lần chạy; 100 dòng hỏng đầu; tải cả file dòng hỏng |
| `GET {g}/export?edges=&label=` | Xuất một loại ra CSV, nhập lại được |
| `GET, PUT {g}/changes` | Việc gửi ra Kafka: chế độ (`OFF`, `IDS`, `FULL`), topic, còn bao nhiêu thay đổi chưa gửi, lỗi gần nhất |

#### Khóa và mối nối của bộ file

Nguyên tắc: **máy chỉ nói điều nó đếm được, người dùng quyết định nghĩa.** Không có luật nào dựa vào nghĩa của tên cột, vì dữ liệu có thể đến từ bất kỳ ngành nào và viết bằng bất kỳ ngôn ngữ nào. Thứ tự ưu tiên khi lập đề xuất:

1. Điều người dùng đã chọn ở lần nhập trước.
2. Điều nguồn khai báo: khóa chính, khóa ngoại. Bộ file thì không có phần này.
3. Điều máy thấy trong dữ liệu: chỉ kèm theo làm gợi ý, chưa dùng tới khi người dùng đồng ý.

Máy xem 20.000 dòng đầu của mỗi bảng.

- **Cột phân biệt các dòng** được chọn sẵn từ dữ liệu: cột đầu tiên nếu không lặp và các giá trị cùng một dáng (NG01, NG02), rồi tới cột mã không lặp bất kỳ. File dài thì bỏ qua vài dòng lặp. Không cột nào như vậy thì để trống cho người dùng chọn. Các cột không lặp được đánh dấu để dễ chọn.
- **Mối nối gợi ý** là cột có từ 90% giá trị nằm trong khóa của bảng khác. Đề xuất kèm hai con số: bao nhiêu giá trị khớp trên bao nhiêu giá trị đã xem. Cột toàn số nguyên thì phải có thêm một bằng chứng là tên cột nhắc tới bảng kia, vì các số 1, 2, 3 trùng nhau chỉ là tình cờ.
- **Tên quan hệ** ban đầu là tên cột, chiều là từ dòng tới bảng mà cột trỏ tới. Máy không thêm chữ nào; muốn gọi là "của" hay "gồm" thì người dùng tự đặt.
- **Mối nối máy không thấy** thì người dùng tự thêm: chọn bảng ở đầu kia, rồi chọn cột nào ghi khóa của nó.
- Hai bảng **cùng một khóa**, như người và sức khỏe, mà người dùng đồng ý nối, thì bảng phụ chỉ ghi thêm thuộc tính vào đỉnh của bảng chính.
- Bảng có khóa gồm đúng hai mối nối đã đồng ý, như "ai học trường nào", thì thành cạnh.
- Bảng có mã riêng mà nối hai dòng của **cùng một bảng**, như cuộc gọi giữa hai số điện thoại, thì vẫn là đỉnh. Máy nhắc rằng có thể đổi nó thành đường nối, đổi hay không là tùy người dùng.

Nhập nhanh một bảng cũng theo nguyên tắc ấy: mọi cột là thông tin, cột nào đáng tách thì có ghi chú kèm số đếm và nút tách.

#### Gửi thay đổi ra Kafka

Mỗi đồ thị một topic, tên là `graph-<không gian>-<đồ thị>`. Mỗi tin viết theo chuẩn CloudEvents 1.0:

```json
{
  "specversion": "1.0",
  "id": "0126405210832896-000",
  "source": "/graphspaces/DEFAULT/graphs/ban_hang",
  "type": "vn.graphplatform.vertex.updated",
  "subject": "1:An",
  "time": "2026-12-24T04:24:07.176Z",
  "sequence": "0126405210832896-000",
  "datacontenttype": "application/json",
  "data": {"id": "1:An", "label": "người", "properties": {"tên": "An", "tuổi": 30}}
}
```

`type` là `vertex` hoặc `edge`, rồi `created`, `updated` hoặc `deleted`. Cạnh có thêm `source`, `target` trong `data`. Đỉnh hoặc cạnh đã xóa thì không kèm thuộc tính.

Hai loại tin nói về cả đồ thị là `graph.cleared` (bị xóa trắng) và `graph.restored` (bị thay bằng bản sao lưu). Chúng được gửi vào **mọi phân vùng**. Nhận được thì bỏ hết những gì đã biết về đồ thị; với `restored` thì phải đọc lại đồ thị từ API.

Điều bên nhận cần biết:

- Với mỗi `subject`, nhớ `sequence` lớn nhất đã xử lý và bỏ những tin không lớn hơn nó. `sequence` so như chữ là ra trước sau. Đừng chỉ bỏ tin trùng theo `id`: một đợt gửi hỏng nửa chừng rồi gửi lại thì có thể thấy tin mới, tin cũ, rồi lại tin mới.
- `sequence` không liên tục. Có khoảng trống không có nghĩa là mất tin.
- Tin của hai đỉnh khác nhau có thể tới lệch thứ tự, vì nằm ở hai phân vùng. Tin về cạnh có thể tới trước tin về đỉnh ở đầu cạnh đó.
- Dữ liệu có từ trước khi bật thì không được gửi. Bật trước, rồi mới đọc trọn đồ thị một lần.
- Không báo khi: đổi schema, thuật toán ghi kết quả lên đỉnh, xóa cả đồ thị. Xóa một loại đỉnh thì từng đỉnh được báo là đã xóa.
- Ai đọc được topic thì thấy mọi loại, không theo quyền đặt ở đây. Quyền đọc topic do người vận hành Kafka đặt.

Kafka hỏng càng lâu thì phần chờ càng chiếm ổ đĩa, và hiện chưa có giới hạn. Màn hình của đồ thị cho biết còn bao nhiêu thay đổi chưa gửi.

**Đã thử với:** PostgreSQL 19 và Kafka 4.4 thật, cả đọc lẫn gửi. Kafka có mật khẩu hoặc TLS thì chưa thử phần gửi. HDFS mới thử với máy chủ WebHDFS giả lập. **Chưa thử** với MySQL, SQL Server và Oracle thật.

**Xong khi:** ngắt việc nhập ở nhiều chỗ bất kỳ rồi chạy tiếp thì số liệu cộng dồn vẫn đúng từng đồng.

### 3.9 `ai`: trợ lý AI

**Nắm giữ:** `model_setting` (mỗi việc dùng mô hình nào), `ai_option` (lời dặn đã sửa, cửa MCP đang đóng hay mở), `document` và `document_chunk` (tài liệu, cắt thành đoạn kèm vector), `proposal` và `proposal_item` (đỉnh và cạnh đang chờ duyệt). Chỉ mục tìm kiếm trên đĩa chỉ là bản sao của hai bảng tài liệu, mất thì tự dựng lại. **Không tự đọc ghi** đồ thị: truy vấn nhờ `query`, ghi nhờ `graphdata`.

| Việc | Tên chính thức | Làm thế nào |
|---|---|---|
| Hỏi bằng lời ở trang truy vấn | Text-to-Query | Mô hình nhận schema, danh sách những gì ngôn ngữ truy vấn này có, vài câu mẫu viết bằng chính các loại gần với câu hỏi, và nếu quản trị viên cho gửi dữ liệu thì thêm vài câu người dùng đã lưu có tên gần giống. Câu viết ra được dịch thử; sai thì mô hình được xem lỗi và sửa một lần |
| Hỏi đáp | GraphRAG | Đọc hiểu câu hỏi, tìm ba nơi cùng lúc, rồi mới trả lời và ghi rõ dựa vào nguồn nào |
| Tìm trong tài liệu | Hybrid Search, Reciprocal Rank Fusion | Tìm theo từ và theo nghĩa rồi trộn hai bảng xếp hạng |
| Dựng đồ thị từ văn bản | Knowledge Graph Extraction, Human-in-the-Loop | AI đọc từng phần, gộp những gì trùng nhau thành một bản đề xuất, người duyệt từng mục |
| Gợi ý schema | | AI đọc văn bản mẫu rồi viết câu lệnh khai báo, người dùng xem lại rồi tự bấm chạy |
| Mở cho trợ lý AI bên ngoài | Máy chủ MCP (Model Context Protocol) | Sáu công cụ, gọi bằng API token |

**Ba nơi tìm của phần hỏi đáp:**

1. Câu Cypher do AI viết. Câu hỏi cần đếm, lọc hay xếp hạng thì chỉ cách này trả lời đúng được.
2. Những đỉnh có tên trong câu hỏi, đường nối giữa chúng và hai bước xung quanh. Tên được so theo từ, không so theo nghĩa.
3. Các đoạn tài liệu gần câu hỏi nhất.

Người dùng chọn được chỉ tìm trong đồ thị, chỉ tìm trong tài liệu, cả hai, hoặc không tìm gì.

| Mã | Luật |
|---|---|
| AI-1 | AI chỉ thấy dữ liệu mà người hỏi được phép xem, kể cả phần schema gửi cho mô hình. Tài liệu không chia theo loại đỉnh được, nên chỉ người xem được cả đồ thị mới xem và hỏi được tài liệu |
| AI-2 | Câu truy vấn do AI viết chỉ được đọc. Câu có ghi thì bị từ chối ngay khi dịch; lúc chạy lại chặn thêm một lần ở chỗ ghi dữ liệu |
| AI-3 | Đỉnh và cạnh do AI đề xuất phải đúng schema và có người duyệt rồi mới ghi, ghi bằng quyền của người duyệt. Đỉnh đã có thì chỉ được bổ sung thuộc tính còn trống, không bị sửa đè. Máy tắt giữa lúc ghi thì duyệt lại không sinh ra đỉnh trùng |
| AI-4 | Khóa dịch vụ AI được mã hóa khi lưu, không trả ra API. Đổi địa chỉ dịch vụ thì phải nhập lại khóa |
| AI-5 | Mặc định mọi thứ tắt. Bật mô hình rồi vẫn phải cho phép riêng thì nội dung tài liệu và đồ thị mới được gửi đi; chưa cho phép thì mô hình chỉ nhận câu hỏi và schema. Cửa MCP cũng do quản trị viên mở |
| AI-6 | Chữ do AI viết chỉ được hiện như chữ thường, không bao giờ thành HTML, liên kết hay hình. Chữ trong tài liệu được đưa cho mô hình như dữ liệu, không như lời dặn |
| AI-7 | Dữ liệu gửi kèm câu hỏi được cắt cho vừa sức mô hình: 4.000 ký tự với mô hình chạy trên máy mình, 40.000 với dịch vụ bên ngoài. Nguồn ngắn giữ nguyên, chỗ còn lại chia đều cho nguồn dài, chỗ bị cắt thì nói rõ là còn nữa. Người hỏi vẫn thấy đủ |
| AI-8 | Câu hỏi nhắc tới một đỉnh có thật thì máy chủ tự nhận ra đỉnh đó, gõ không dấu hay viết thường cũng được. Hỏi chung về một hai cái tên, hoặc hỏi đi đúng một bước từ một cái tên ("Thu làm ở đâu", "Thu bao nhiêu tuổi"), thì máy chủ tự viết câu truy vấn, không chờ mô hình. Còn thừa dù chỉ một chữ không hiểu thì nhường cho mô hình, kèm tên và loại của đỉnh đã nhận ra |

**Mô hình:** ba loại dịch vụ là Claude (Anthropic), OpenAI và mọi dịch vụ nói chuyện theo kiểu của OpenAI, trong đó có Ollama chạy ngay trên máy mình. Mỗi việc chọn được mô hình riêng: trò chuyện, viết câu truy vấn, đọc văn bản, đổi chữ thành vector. Ba lời dặn cho mô hình sửa được trên giao diện.

| API | Việc |
|---|---|
| `GET /settings/ai`, `PUT, DELETE …/models/{việc}`, `POST …/models/{việc}/test` | Cấu hình mô hình, gọi thử. Chỉ quản trị hệ thống |
| `PUT /settings/ai/prompts/{tên}`, `PUT /settings/ai/mcp` | Sửa lời dặn; đóng mở cửa MCP |
| `GET {g}/ai-status` | Người đang dùng làm được việc AI nào, chưa được thì vì sao |
| `POST {g}/text2gql`, `…/stream`, `GET …/config` | Viết câu Gremlin hoặc Cypher từ câu hỏi |
| `GET, POST {g}/documents`, `DELETE …/{id}`, `GET …/{id}/chunks`, `…/search`, `POST …/vectors` | Tài liệu PDF, Word (.docx) và file chữ, lớn nhất 20MB; tìm trong tài liệu; tính lại vector |
| `POST {g}/answers`, `…/stream` | Hỏi đáp, trả lời một lần hoặc gửi dần |
| `GET, POST {g}/proposals`, `GET, DELETE …/{id}`, `POST …/{id}/resume`, `…/{id}/decisions`, `PUT …/{id}/items/{mục}` | Dựng đồ thị từ văn bản, duyệt, sửa từng mục |
| `POST {g}/proposals/schema` | Gợi ý schema |
| `POST /mcp` | Máy chủ MCP: `list_graphs`, `describe_graph`, `query_graph`, `find_vertices`, `search_documents`, `propose_changes` |

**Máy chủ tự sửa câu Cypher của mô hình.** Mô hình nhỏ hay sai vài kiểu giống nhau. Schema đã cho biết phải viết thế nào thì máy chủ sửa luôn, đỡ phải hỏi lại mô hình:

- quên bọc dấu `` ` `` cho tên có khoảng trắng hoặc gạch ngang;
- viết ngược mũi tên;
- đặt `WHERE` vào giữa đường đi;
- viết người chuyển tiền cho người, trong khi cạnh nối hai tài khoản. Máy chủ thêm đoạn đường còn thiếu, chỉ khi xem thử 100 tài khoản mà cái nào cũng không quá một chủ.

Đường thêm vào thì được trả về cùng kết quả, để hình vẽ đủ cả đoạn giữa.

Chỗ nào không chắc thì báo lỗi kèm cách viết đúng, và mô hình được viết lại một lần. Câu do người viết không bao giờ bị sửa.

**Kiểm tra lại đề xuất của AI.** Trước khi đưa người duyệt, máy chủ dùng luật để soát:

- loại đỉnh nào có mã mà văn bản không nói tới thì được điền mã còn trống kế tiếp, và báo cho người duyệt biết đó là mã tự điền;
- mã đã có trong đồ thị nhưng tên lại khác hẳn thì đánh dấu, vì nhiều khả năng là hai người khác nhau;
- cạnh thiếu một đầu, hoặc thiếu thuộc tính bắt buộc, thì để ở trạng thái chưa đủ, phải điền rồi mới duyệt được.

**Bỏ bớt lần gọi mô hình.** Câu hỏi đứng một mình mà tên riêng nào cũng có trong đồ thị thì bỏ bước đọc hiểu. Đang xem một đỉnh rồi hỏi về nó (`about`) thì không cần viết câu truy vấn.

**Giới hạn:** một bản đề xuất đọc tối đa 1 triệu ký tự và giữ tối đa 2.000 mục; hỏi đáp nhớ sáu lượt gần nhất; tối đa 8 cuộc gọi mô hình cùng lúc.

**So với HugeGraph-AI:** có đủ bốn cách hỏi đáp, viết câu truy vấn, dựng đồ thị, gợi ý schema, chọn mô hình theo việc và máy chủ MCP. Khác hai chỗ: kết quả tìm được xếp hạng bằng công thức chứ không gọi thêm mô hình xếp hạng riêng (reranker), và đỉnh được tìm theo từ trong tên chứ không theo vector.

**Đã thử với:** một dịch vụ mô hình giả, đúng cách gọi của từng loại dịch vụ, cho mọi kiểm thử tự động; và một mô hình thật chạy trên máy này, Qwen3.5 4B qua Ollama, không có card đồ họa. Kết quả ở [THIET-KE.md](THIET-KE.md), mục 5. **Chưa thử** với khóa thật của Claude hay OpenAI.

**Xong khi:** bộ câu hỏi mẫu cho câu truy vấn chạy được; mọi cách dụ AI ghi dữ liệu đều bị chặn.

### 3.10 `operations`: vận hành

**Nắm giữ:** ba bảng dưới đây và các file sao lưu. **Không sửa** dữ liệu đồ thị, trừ khi khôi phục.

- `backup`: những bản sao lưu đã xong. Giữ tên đồ thị chứ không giữ số hiệu, vì đồ thị bị xóa rồi vẫn cần bản sao lưu để lấy lại.
- `backup_plan`: lịch sao lưu của từng đồ thị, `cron` và số bản giữ lại.
- `audit_log`: ai, từ địa chỉ nào, lúc nào, làm gì, ở đâu, kết quả, mất bao lâu.

Một bản sao lưu là một file zip: `manifest.json` (đồ thị nào, lúc nào, phiên bản nào), `schema.json` và `data/` là các file RocksDB. Mở được bằng mọi chương trình đọc zip.

| Mã | Luật |
|---|---|
| OPS-1 | Sao lưu khi vẫn đang đọc ghi. Bản sao lưu gồm schema, đỉnh, cạnh của cùng một thời điểm |
| OPS-2 | Khôi phục vào kho mới rồi mới đổi sang. Khôi phục lỗi thì dữ liệu hiện tại còn nguyên. File hỏng hay bị sửa thì bị từ chối trước khi đụng tới RocksDB |
| OPS-3 | Nhật ký ghi ai, lúc nào, làm gì, trên đồ thị nào, với vật nào (tên tài khoản, tên nguồn, bản sao lưu lúc nào, chứ không phải số hiệu), được hay không, kể cả việc bị từ chối. Không ghi nội dung dữ liệu và câu truy vấn. Giữ 90 ngày, chỉnh được. Dòng của câu truy vấn và thuật toán được ghi theo nhóm ở nền, nên máy chủ sập đột ngột thì mất vài dòng cuối; mọi việc khác ghi ngay |
| OPS-4 | Máy chủ sắp hết bộ nhớ thì từ chối yêu cầu mới bằng mã 429, việc đang chạy vẫn chạy tiếp. Đăng nhập và các màn hình vận hành thì vẫn vào được |
| OPS-5 | Nhiều máy chủ giữ bản sao giống nhau; mất một máy trong ba thì vẫn đọc ghi được. Việc đã báo xong thì không mất khi đổi máy chính. Không đủ quá nửa số máy thì ngừng đọc ghi, không máy nào tự chạy một mình |
| OPS-6 | Lịch sao lưu chạy cách nhau ít nhất 5 phút. Chỉ bản tạo theo lịch bị xóa bớt cho đủ số giữ lại, bản tạo bằng tay thì không |
| OPS-7 | Còn bản sao lưu thì không xóa được không gian. Xóa đồ thị thì bản sao lưu của nó vẫn còn |
| OPS-8 | Tải lên một bản sao lưu từ bên ngoài là việc của quản trị hệ thống |
| OPS-9 | Câu truy vấn được gộp theo dạng (bỏ giá trị, giữ tên loại và thuộc tính) để thấy dạng nào tốn thời gian nhất, chạy bao nhiêu lần, hỏng bao nhiêu lần. Chỉ tính trên phần lịch sử còn giữ |
| OPS-10 | Tài liệu API sinh thẳng từ mã nguồn: mỗi địa chỉ có tên việc và ai gọi được. Phải đăng nhập mới xem được |

API: `GET /config` cho giao diện biết phần nào đã có (`gremlin_enabled`, `cypher_enabled`, `text2gql_enabled`, `algorithms_enabled`, `data_import_enabled`, `kafka_enabled`, `cluster_enabled`), phần chưa có thì giao diện ẩn đi. Phần còn lại:

| API | Việc |
|---|---|
| `GET /graphspaces/{s}/backups`, `POST {g}/backups` | Danh sách bản sao lưu; sao lưu ngay, trả về số hiệu tác vụ |
| `GET …/backups/{id}/file`, `POST /graphspaces/{s}/backups` | Tải về, tải lên |
| `POST …/backups/{id}/restore`, `DELETE …/backups/{id}` | Khôi phục thành đồ thị mới hoặc thay đồ thị đang có (`replace`); xóa |
| `GET, PUT, DELETE {g}/backup-plan` | Lịch sao lưu |
| `POST {g}/compact` | Dọn kho: xóa hẳn phần đã bỏ, xếp lại file |
| `GET /operations/overview` | CPU, bộ nhớ, ổ đĩa, số yêu cầu và thời gian trả lời trong một giờ gần nhất |
| `GET /operations/graphs`, `/operations/tasks` | Dung lượng từng đồ thị; tác vụ chưa xong của mọi đồ thị |
| `GET /operations/running`, `DELETE /operations/running/{id}` | Câu truy vấn đang chạy; dừng một câu |
| `GET /operations/queries/costly?hours=` | Những dạng câu tốn thời gian nhất (OPS-9) |
| `GET /operations/tasks/failed` | Tác vụ hỏng trong 24 giờ qua |
| `GET /api/docs`, `/api/openapi` | Tài liệu API để đọc; bản OpenAPI cho công cụ (OPS-10) |
| `GET /operations/audit`, `/operations/audit/actions` | Nhật ký, lọc theo người, việc, nơi, ngày, kết quả |
| `GET, POST /operations/servers`, `DELETE …/{id}` | Các máy chủ trong cụm; thêm máy; bỏ máy |
| `POST /operations/servers/{id}/lead` | Cho máy này làm máy chính. Trả lời rồi mới nhường |
| `GET /actuator/health`, `/actuator/prometheus` | Cho công cụ theo dõi bên ngoài. Prometheus đọc bằng API token của quản trị hệ thống |
| `GET /actuator/health/readiness` | Cho bộ cân bằng tải: máy này nhận yêu cầu được chưa |

**Xong khi:** sao lưu trong lúc đang ghi rồi khôi phục cho ra đúng dữ liệu của một thời điểm.

#### Nhiều máy chủ (OPS-5)

Mặc định tắt, bật bằng `SPRING_PROFILES_ACTIVE=cluster`. Mỗi lúc có một **máy chính** làm mọi việc đọc và ghi; các **máy phụ** giữ bản sao và chuyển yêu cầu nhận được sang máy chính. Gọi vào máy nào cũng ra kết quả như nhau.

| Khi | Thì |
|---|---|
| Máy chính hỏng đột ngột | Máy khác thay sau khoảng 2 đến 3 giây. Yêu cầu mới thì chờ, tối đa 15 giây. Yêu cầu ghi đang chạy dở nhận mã 503 và phải tự xem lại đã xong hay chưa |
| Nhường vai, hoặc tắt máy chính đúng cách | Máy chính làm nốt việc dở, tối đa 3 giây, rồi mới nhường |
| Máy chính bị treo rồi tỉnh lại | Không ghi được gì nữa, vào đồ thị hay vào bảng SQL |
| Máy phụ tắt một lúc rồi bật lại | Tự theo kịp. Tụt lại quá xa hoặc mất ổ đĩa thì tự chép trọn bộ từ máy khác |
| Còn không quá nửa số máy | Ngừng đọc ghi, trả mã 503, và chạy lại ngay khi đủ máy |

Giới hạn, cần biết trước khi dùng:

- Máy phụ không chia bớt việc đọc. Cụm để không bị ngừng, không phải để nhanh hơn: ghi chậm hơn một máy vì phải chờ đa số máy ghi xuống ổ đĩa.
- Máy nào cũng giữ toàn bộ dữ liệu, nên mọi đồ thị cộng lại phải vừa ổ đĩa của từng máy.
- PostgreSQL và Redis dùng chung cho cả cụm và không do cụm này lo. Hai thứ đó hỏng thì hệ thống dừng, nên chúng cần dự phòng riêng.
- Phải nối thẳng tới PostgreSQL, không qua PgBouncer.
- Đường nối giữa các máy không mã hóa, nên đặt trong mạng riêng.
- Thư mục sao lưu và thư mục nhập dữ liệu phải là ổ dùng chung của mọi máy.
- Một lần ghi tối đa 64 MB, đổi được bằng `graph.cluster.largest-write`.
- Đổi máy chính thì câu truy vấn đang chạy bị dừng, và số lần gõ sai mật khẩu được đếm lại từ đầu.
- Nâng cấp phần mềm thì phải tắt cả cụm nếu bản mới có đổi bảng SQL.

### 3.11 Những chỗ cố ý khác HugeGraph

Chức năng thì tương đương, còn cách nối vào thì không: từ ngày 24/12/2026 máy chủ này **chỉ có API riêng của nó**. Công cụ viết cho HugeGraph (thư viện client, bộ nhập, bộ nối Spark) không nối thẳng vào được. Trước đó có một lớp phiên dịch giao thức, đã bỏ vì giao diện không dùng và nó chiếm khoảng 15 % mã nguồn.

- Cạnh phải có sẵn hai đầu. HugeGraph có thể ghi cạnh treo.
- Không chạy mã Groovy (QRY-3).
- Tên trong schema không chứa `/ \ % ; ,` (SCH-1). Mật khẩu ngắn nhất 8 ký tự, đổi được bằng `graph.shortest-password`.
- Quyền cấp theo vai trò trên từng đồ thị và từng loại, không có nhóm, đích và dự án như HugeGraph.
- Thứ tự giá trị trong tập hợp sau khi gộp có thể khác.
- Adamic-Adar và Jaccard có chọn chiều thì tính trên đúng chiều đó ở cả hai đỉnh.
- Một câu trả lời quá 1.000 đường hoặc 200.000 giá trị thì báo lỗi, không trả thiếu.
- Mật khẩu đã băm không bao giờ được trả ra.
- Kho chỉ là RocksDB, không có bản dùng HBase.

### Chưa đưa vào kế hoạch

- **Chia một đồ thị ra nhiều máy.** HugeGraph làm được nhờ HugeGraph Store. Ở đây nhiều máy chủ chỉ giữ các bản sao giống nhau, nên mỗi đồ thị vẫn phải vừa ổ đĩa của một máy.
- **Thư viện client** cho Java, Go, Python và bộ nối với Spark.
- **Học máy trên đồ thị:** khoảng 20 mô hình viết bằng Python, không hợp với mục đích luyện Java.
- **Ontogeny:** một sản phẩm riêng trong bộ HugeGraph-AI, dùng để mô tả đối tượng, quan hệ và hành động nghiệp vụ của doanh nghiệp.
- **Arthas:** công cụ chẩn đoán máy ảo Java.

Nếu sau này làm thì chỉ Ontogeny cần thêm miền mới.

## 4. Yêu cầu chung

### An toàn

- Mặc định chỉ nghe ở địa chỉ `127.0.0.1`. Muốn mở ra mạng thì phải đổi cấu hình, và nên đặt sau HTTPS.
- Không có chỗ nào chạy mã do người dùng gửi lên.
- Câu SQL luôn dùng tham số, không ghép chuỗi.
- Tên đồ thị không bao giờ thành đường dẫn thư mục; kho mang tên ngẫu nhiên.

### Dữ liệu

- Đã báo thành công thì máy chủ chết ngay sau đó dữ liệu vẫn còn, kể cả khi bị tắt ngang.
- Mất điện cả máy: đỉnh và cạnh vẫn còn vì RocksDB chờ ổ đĩa ghi xong (`graph.store.sync`). Phần trong SQL thì PostgreSQL giữ được, còn file H2 có thể mất vài giây cuối; đó là một lý do để dùng PostgreSQL khi chạy thật.
- Bảng SQL chỉ đổi qua Flyway; file đã phát hành thì không sửa lại.

### Tốc độ

Mục tiêu đặt ra cho máy 4 nhân, và số đo được ngày 24/12/2026 trên một máy Ryzen 7 5700G (8 nhân, 16 luồng), mạng chuyển tiền giả có 100 nghìn người và 1 triệu giao dịch:

| Việc | Mục tiêu | Đo được |
|---|---|---|
| Đọc một đỉnh theo ID | dưới 1 ms | 0,003 ms |
| Đọc các cạnh của một đỉnh, trung bình 20 cạnh | | 0,035 ms |
| Đếm người ở cách 2 bước, bằng Cypher | | 0,4 ms |
| Thêm một đỉnh, chờ ổ đĩa ghi xong | dưới 10 ms | 3 ms |
| Nhập cạnh từ CSV | trên 20 nghìn cạnh mỗi giây | 87 nghìn cạnh mỗi giây |

Bảng đầy đủ và cách đo ở [THIET-KE.md](THIET-KE.md), mục 5. Chưa đo trên máy 4 nhân.

### Cấu hình

| Khóa | Mặc định | Để làm gì |
|---|---|---|
| `GRAPH_ADDRESS`, `GRAPH_PORT` | `127.0.0.1`, `8080` | Địa chỉ và cổng |
| `GRAPH_DB_URL`, `GRAPH_DB_USERNAME`, `GRAPH_DB_PASSWORD` | file H2 trong `./data` | Cơ sở dữ liệu SQL |
| `GRAPH_ADMIN_PASSWORD` | sinh ngẫu nhiên | Mật khẩu `admin` ở lần chạy đầu |
| `graph.shortest-password` | `8` | Mật khẩu ngắn nhất được đặt |
| `GRAPH_OIDC` | `false` | Bật đăng nhập bằng tài khoản công ty và gọi API bằng JWT |
| `GRAPH_OIDC_ISSUER`, `GRAPH_OIDC_CLIENT_ID`, `GRAPH_OIDC_CLIENT_SECRET` | trống | Địa chỉ máy chủ danh tính; tên và mật khẩu của ứng dụng này ở đó |
| `GRAPH_PUBLIC_URL` | trống | Địa chỉ mà trình duyệt dùng để mở hệ thống này, ví dụ `https://do-thi.cong-ty.vn` |
| `graph.oidc.audience` | tên ứng dụng | JWT gửi tới API phải được cấp cho tên này |
| `graph.oidc.username-claim` | `preferred_username` | Lấy tên đăng nhập của tài khoản tự mở từ mục nào |
| `graph.oidc.create-accounts` | `false` | Tự mở tài khoản cho người vào lần đầu |
| `graph.oidc.email-domains` | trống | Chỉ tự mở cho email đã xác minh thuộc những tên miền này. Bắt buộc với nơi ai cũng đăng ký được, như Google |
| `graph.store.directory` | `./data/graphs` | Nơi chứa các kho RocksDB |
| `graph.store.cache` (`GRAPH_STORE_CACHE`) | một phần tám bộ nhớ của máy | Bộ nhớ đệm khi đọc, chung cho mọi đồ thị. Ảnh hưởng tới tốc độ đọc nhiều nhất |
| `graph.store.write-buffer` | `128MB` | Bộ nhớ giữ dữ liệu mới trước khi đẩy xuống file, tính vào bộ nhớ đệm ở trên |
| `graph.store.sync` | `true` | Chờ ổ đĩa ghi xong mới báo thành công |
| `graph.store.clean-every` | `30s` | Bao lâu thì xóa thư mục của các kho đã bỏ một lần |
| `graph.element.sweep-every` | `1m` | Bao lâu thì dọn đỉnh và cạnh hết hạn một lần |
| `graph.task.workers` | `4` | Số tác vụ chạy cùng lúc |
| `graph.query.workers` | `8` | Số câu truy vấn chạy ngay cùng lúc |
| `graph.query.parallel` | `0` | Thêm nhiều nhất bao nhiêu luồng giúp luồng chính chạy một câu Cypher nặng. `0` là nửa số nhân của máy, `1` là không chia |
| `graph.query.direct.time`, `.reads`, `.results` | `30s`, `800000`, `1000` | Giới hạn của một câu chạy ngay |
| `graph.query.task.time`, `.reads`, `.results` | `10m`, `10000000`, `10000` | Giới hạn của một câu chạy nền |
| `graph.algorithm.memory` | một nửa bộ nhớ của Java | Bộ nhớ tối đa cho các thuật toán toàn đồ thị |
| `GRAPH_INGEST_HOSTS` | trống | Những máy mà nguồn dữ liệu được nối tới, ví dụ `10.0.0.5:5432, kafka.noibo`. Trống thì chỉ nhập từ file và đồ thị khác |
| `GRAPH_KAFKA_SERVERS` | trống | Kafka nhận thay đổi của các đồ thị. Trống thì không bật gửi được. Mật khẩu và TLS đặt bằng các khóa `spring.kafka.*` của Spring Boot |
| `graph.changes.topic-prefix` | `graph` | Phần đầu của tên topic |
| `graph.ingest.directory`, `graph.ingest.upload-limit` | `./data/ingest`, `2GB` | Nơi để file tải lên và file dòng hỏng; file lớn nhất được tải lên |
| `GRAPH_SECRET_KEY` | sinh ra, cất ở `./data/secret.key` | Khóa mã hóa mật khẩu của các nguồn và khóa dịch vụ AI, 32 byte viết kiểu base64. Mất khóa thì phải nhập lại những thứ đó |
| `graph.ai.concurrent`, `graph.ai.timeout` | `8`, `5m` | Số cuộc gọi mô hình cùng lúc; chờ một câu trả lời tối đa bao lâu |
| `graph.ai.document-limit` | `20MB` | Tài liệu lớn nhất được tải lên |
| `graph.ai.search-directory` | `./data/search` | Nơi để chỉ mục tìm trong tài liệu, xóa đi thì tự dựng lại |
| `graph.backup.directory` | `./data/backups` | Nơi để các bản sao lưu, nên ở ổ đĩa khác |
| `GRAPH_CLUSTER_ID`, `GRAPH_CLUSTER_SERVERS` | trống | Tên máy này; mọi máy lập nên cụm, như `a=10.0.0.1:8080:9080` (tên, địa chỉ, cổng API, cổng giữa các máy). Chỉ dùng khi bật cụm, như mọi dòng `cluster` và `REDIS` |
| `GRAPH_CLUSTER_SECRET` | trống | Mật khẩu chung để các máy tin nhau, từ 16 ký tự |
| `graph.cluster.directory` | `./data/raft` | Nơi để nhật ký chung. Mỗi máy một thư mục riêng |
| `graph.cluster.largest-write`, `graph.cluster.election-timeout` | `64MB`, `1s` | Một lần ghi lớn nhất; không nghe tin máy chính bao lâu thì bầu máy khác |
| `GRAPH_REDIS_HOST`, `GRAPH_REDIS_PORT`, `GRAPH_REDIS_USERNAME`, `GRAPH_REDIS_PASSWORD` | `127.0.0.1`, `6379`, trống, trống | Redis giữ phiên đăng nhập của cả cụm |
| `graph.audit.keep` | `90d` | Nhật ký giữ bao lâu |
| `graph.memory.limit` | `0.9` | Phần bộ nhớ còn bị giữ sau khi dọn rác mà quá đó thì tạm không nhận yêu cầu mới |
| `graph.ui.directory` | `../graph-ui/build` | Nơi chứa giao diện đã build |

## 5. Kiểm thử

- Mỗi luật có mã ở mục 3 thì có ít nhất một kiểm thử, tên kiểm thử ghi mã luật.
- Chạy trên RocksDB và H2 thật, không giả lập. Trước khi phát hành thì chạy thêm một lượt trên PostgreSQL.
- `ModuleTest` canh CHU-2, CHU-7, CHU-8, CHU-11, CHU-12, CHU-13, CHU-16, CHU-17, CHU-18 và CHU-20 cho toàn bộ mã.
- Bài thử xếp thư mục giống mã, nên biết lớp nằm ở đâu là biết bài thử của nó nằm ở đâu.
- Mỗi màn hình được mở thử với máy chủ thật trước khi coi là xong.
- Chỉ dùng dữ liệu giả.

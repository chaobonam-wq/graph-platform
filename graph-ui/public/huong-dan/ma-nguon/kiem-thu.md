# Kiểm thử của máy chủ

Kiểm thử nằm trong `graph-server/src/test`. Bài thử theo miền đi cùng cấu trúc của `main`. Ví dụ, `graphdata/ElementTest.java` thử những gì nằm trong `graphdata`.

Kiểm thử còn là **tài liệu tốt nhất về cách dùng**. Không hiểu một lớp chạy thế nào thì mở file kiểm thử của nó: ở đó có ví dụ gọi thật và kết quả mong đợi.

## Bốn kiểu kiểm thử ở đây

| Kiểu | Chạy những gì | Ví dụ |
|---|---|---|
| Thử một lớp | Chỉ một lớp Java, không cần Spring. Mất vài mili giây | `SchemaDraftTest`, `BytesTest` |
| Thử một miền | Cả ứng dụng với H2 trong bộ nhớ và RocksDB thật ở thư mục tạm | `ElementTest`, `TaskTest` |
| Thử từ ngoài vào | Gọi địa chỉ API đúng như giao diện gửi | `ApiTest`, `PermissionTest` |
| Thử bằng số ngẫu nhiên | Tạo đồ thị và câu hỏi ngẫu nhiên, so với cách tính chậm mà chắc chắn đúng | `RandomPatternTest`, `GlobalAlgorithmsTest` |

Không dùng cơ sở dữ liệu giả: RocksDB, H2 và Kafka trong kiểm thử đều là thật. Chỉ dịch vụ ở ngoài như mô hình AI, máy chủ danh tính, HDFS mới có bản giả.

Chạy một file: `mvn test -Dtest=ElementTest`. Chạy tất cả: `mvn verify`.

Các lớp dùng chung ở `support`, quy tắc cấu trúc ở `architecture`, bài thử xuyên miền ở `integration` và đo hiệu năng ở `performance`.

## Đồ dùng chung của kiểm thử

Những file này không thử gì cả. Chúng dựng sẵn khung cảnh để các bài khác dùng lại. Nên đọc trước.

### `ai/Company.java`

*đồ dùng chung, không có bài nào · 79 dòng*

Đồ thị nhỏ cho kiểm thử AI: vài người, vài công ty.

### `ai/FakeModel.java`

*đồ dùng chung, không có bài nào · 232 dòng*

Dịch vụ mô hình giả, chạy ngay trong kiểm thử: ghi lại mọi yêu cầu nhận được và trả lời theo kịch bản.

### `support/AppTest.java`

*đồ dùng chung, không có bài nào · 19 dòng*

Kiểm thử chạy cả ứng dụng, với H2 trong bộ nhớ và một thư mục RocksDB tạm.

### `auth/integration/Browser.java`

*đồ dùng chung, không có bài nào · 69 dòng*

Một trình duyệt: giữ cookie, và không gửi cookie SameSite=Strict khi được trang khác đưa tới.

### `auth/integration/IdentityServer.java`

*đồ dùng chung, không có bài nào · 203 dòng*

Máy chủ danh tính giả, đủ cho luồng Authorization Code có PKCE. Người đang ngồi trước trình duyệt là `person`.

### `cluster/raft/Trio.java`

*đồ dùng chung, không có bài nào · 184 dòng*

Vài máy chủ chạy chung trong một tiến trình, mỗi máy một thư mục và một cổng riêng. Nhận vai và thôi vai ở đây làm thật gọn.

### `graphdata/Fixture.java`

*đồ dùng chung, không có bài nào · 170 dòng*

Đồ dùng chung cho kiểm thử đỉnh và cạnh.

### `ingest/connector/H2Tables.java`

*đồ dùng chung, không có bài nào · 21 dòng*

Đọc cấu trúc các bảng của một H2 trong bộ nhớ, bằng đúng lớp dùng cho cơ sở dữ liệu thật.

### `ingest/job/application/Sheets.java`

*đồ dùng chung, không có bài nào · 202 dòng*

Đồ dùng chung cho kiểm thử nhập dữ liệu.

### `support/People.java`

*đồ dùng chung, không có bài nào · 124 dòng*

Tạo nhanh tài khoản và quyền cho kiểm thử. Chạy lại thì thay quyền cũ.

### `support/PortTest.java`

*đồ dùng chung, không có bài nào · 18 dòng*

Như `AppTest`, nhưng máy chủ nghe trên một cổng thật: dành cho những thứ chỉ hỏng khi đi qua mạng.

### `query/Lab.java`

*đồ dùng chung, không có bài nào · 266 dòng*

Đồ dùng chung cho kiểm thử hai ngôn ngữ truy vấn: chạy thẳng bộ máy và lấy kết quả thô.

### `performance/SpeedCheck.java`

*đồ dùng chung, không có bài nào · 570 dòng*

Đo tốc độ trên một mạng chuyển tiền giả, bằng đúng cấu hình mặc định. Không nằm trong bộ kiểm thử, muốn đo thì chạy hàm `main`. Đổi kích thước bằng `-Dpeople=…` và `-Dtransfers=…`; chỉ đo vài mục bằng `-Donly=3,5`, theo số in ở đầu dòng; đo thêm câu của mình bằng `-Dqueries=file`.

### `support/SystemIdentity.java`

*đồ dùng chung, không có bài nào · 52 dòng*

Kiểm thử gọi thẳng vào service thì chạy với danh nghĩa máy chủ, trừ khi tự nói rõ là ai.

### `support/Trouble.java`

*đồ dùng chung, không có bài nào · 56 dòng*

Tạo ra những lúc trớ trêu mà chạy bình thường hiếm khi gặp: hai người làm cùng lúc, máy chủ sập giữa chừng.

### `support/Visitor.java`

*đồ dùng chung, không có bài nào · 80 dòng*

Một người gọi API qua mạng thật, đăng nhập bằng mật khẩu như trên trình duyệt hoặc dùng API token như một chương trình.

## Thử cả ứng dụng, từ ngoài vào

### `integration/ApiTest.java`

*9 bài · 317 dòng*

Đi từ ngoài vào, đúng những gì giao diện gửi.

- Giao diện: trang chủ và địa chỉ của màn hình nào cũng trả về trang chính, chưa đăng nhập cũng mở được
- Giao diện: file mang mã băm trong tên thì trình duyệt giữ lại mãi, trang chính thì lần nào cũng hỏi lại
- AUT-2, AUT-5: chưa đăng nhập thì mọi API đều trả 401, trừ những địa chỉ công khai
- Đăng xuất rồi thì phiên cũ không dùng được nữa
- AUT-4: đổi được thời gian tự đăng xuất trong khoảng cho phép
- SCH-13, SCH-18, ELE-15: đổi giá trị mặc định, ghi kết quả tính ở ngoài lên đỉnh rồi xóa trắng, đều làm được qua API
- Từ tạo đồ thị tới thêm đỉnh, cạnh qua API
- ING-1: nạp mỗi bộ mẫu hai lần, lần hai không đổi gì
- GRA-6, SCH-11: mẫu schema sai thì không lưu được; tạo đồ thị theo mẫu thì có ngay schema

### `architecture/ModuleTest.java`

*16 bài · 404 dòng*

**File canh kiến trúc.** Đọc toàn bộ mã đã biên dịch rồi kiểm các luật chia miền. Thêm một lời gọi sai chỗ là bài ở đây báo đỏ ngay, kèm tên lớp và dòng.

- CHU-2: miền chỉ gọi những miền đã khai báo, không vòng, không đụng phần riêng của miền khác
- CHU-7: các thư mục con trong một miền không gọi vòng lẫn nhau
- CHU-11: api, model và event là hợp đồng, không gọi vào phần thực hiện
- CHU-12: controller chỉ đổi HTTP rồi gọi dịch vụ, không đụng thẳng vào bảng, kết nối SQL hay kho dữ liệu
- CHU-12: tầng web không dùng gì của tầng persistence, và không controller nào nhờ controller khác
- CHU-13: bộ máy nhập dữ liệu không biết tới HTTP, nên câu trả lời tải file nằm ở tầng web
- CHU-13: luật nghiệp vụ và phần lõi đọc ghi chỉ là Java, không biết tới Spring, HTTP hay SQL
- CHU-13: domain không biết ai dùng nó, nên không nhắc tới dịch vụ nào, kể cả kiểu dữ liệu khai báo bên trong dịch vụ
- CHU-13: lõi, kho và những kiểu dùng chung không dính tới HTTP, kể cả đi vòng qua lớp khác
- CHU-8: thư mục nào quá 15 file thì phải chia lại, hoặc ghi rõ vì sao nên để chung
- CHU-16: miền nào cũng chia bằng cùng một bộ thư mục
- Gốc mỗi miền chỉ chứa `package-info.java`. Lớp xử lý phải nằm trong thư mục phù hợp với công việc.
- CHU-17: controller ở web, dịch vụ và giao dịch ở application, bảng SQL ở persistence
- CHU-17: api chỉ nói nhờ làm được việc gì; dữ liệu trao qua lại thì ở model
- CHU-18: controller gọi dịch vụ bằng tên của việc cần làm, không đưa cách làm vào cho dịch vụ chạy
- CHU-20: hàm nghe mang tên sự kiện: on… chạy ngay trong giao dịch của bên phát, after… thì chờ xong

### `performance/RequestCostTest.java`

*7 bài · 239 dòng*

Mỗi yêu cầu chỉ hỏi SQL những gì cần, mà đổi quyền vẫn có tác dụng ngay.

- Liệt kê đồ thị: nhiều đồ thị hơn không làm tăng số câu SQL, với cả quản trị lẫn người chỉ được xem
- Liệt kê tài khoản và nguồn dữ liệu: nhiều dòng hơn không làm tăng số câu SQL
- Chạy một câu truy vấn: tài khoản chỉ đọc một lần, lịch sử và nhật ký không bắt người dùng chờ
- Câu vừa chạy hiện ngay trong lịch sử và trong nhật ký, kể cả khi 200 câu dồn tới cùng lúc
- Lịch sử không phình mãi: luôn còn ít nhất 500 lần chạy gần nhất, và không quá xa con số đó
- AUT-12: đổi quyền hoặc khóa tài khoản là yêu cầu ngay sau đó đã theo quyền mới
- Xóa tài khoản thì lịch sử truy vấn đi theo, người sau trùng tên không thấy được; xóa đồ thị cũng vậy

### `integration/RestartTest.java`

*4 bài · 249 dòng*

Tắt rồi mở lại cả ứng dụng, với dữ liệu nằm trên đĩa.

- TSK-3: tắt giữa lúc đang dựng chỉ mục, mở lại thì chỉ mục vẫn dựng xong và đúng
- QRY-6: máy chủ chết đúng lúc một câu nền đang ghi thì mở lại không tự chạy câu đó lần nữa; đang đọc thì chạy lại
- AUT-1, AUT-2, AUT-3: lần đầu sinh mật khẩu quản trị và chỉ in một lần; chỉ lưu bản băm; đăng nhập xong thì đổi mã phiên
- GRA-9: kho bỏ đi mà chưa kịp xóa thì lần chạy sau xóa tiếp

## Miền `ai`

### `ai/answer/AnswerTest.java`

*19 bài · 611 dòng*

- Trả lời dựa trên câu truy vấn, phần đồ thị quanh các tên được nhắc và tài liệu; nguồn nào cũng có số
- Đỉnh có khóa là mã số thì mô hình vẫn đọc được tên người dùng chọn để hiện, ở cả đỉnh lẫn hai đầu cạnh
- Tên riêng trong câu đều đã có trong đồ thị thì khỏi nhờ mô hình đọc hiểu; còn tên lạ thì vẫn phải nhờ
- Tìm đỉnh theo tên viết đủ, viết tắt, không dấu, theo ID, hoặc theo chữ trong phần giới thiệu
- Nhắc tới hai người thì lấy cả đường nối giữa họ; loại có nghìn cạnh không che mất loại có một cạnh
- Hỏi về đúng mục đang xem: không nhầm với mục trùng tên, và chỉ phải gọi mô hình một lần
- Mô hình bỏ sót tên khi đọc câu hỏi thì vẫn tìm theo tên riêng viết trong câu, và chỉ nhận đúng tên đó
- AI-7: dữ liệu gửi kèm vừa sức mô hình chạy trên máy mình mà vẫn đủ mọi dòng, vì thiếu chỗ thì đỉnh chỉ gọi tên; người hỏi vẫn thấy đủ bảng
- AI-7: thiếu chỗ thì nhiều cạnh cùng loại giữa hai đỉnh gộp làm một dòng có số lượng, nên không che mất những đỉnh khác
- Còn chỗ thì đỉnh có đủ thuộc tính ở lần gặp đầu, gặp lại chỉ gọi tên
- Quanh một đỉnh có quá nhiều cạnh thì nói rõ là mới ghi một phần
- AI-2: câu truy vấn định ghi thì bị bỏ, dữ liệu còn nguyên, và người hỏi được báo
- AI-1: người chỉ xem được một loại đỉnh thì không có gì của loại khác, và không có tài liệu nào, tới được mô hình
- Hỏi tiếp: mô hình thấy các lượt trước để hiểu câu hỏi; chỉ vài lượt cuối được gửi lại
- Không tìm gì thì mô hình chỉ nhận đúng câu hỏi
- AI-5: chưa cho gửi nội dung dữ liệu thì chỉ hỏi được câu không kèm dữ liệu nào
- Giao diện biết người này dùng được phần AI nào, và vì sao chưa dùng được
- AI-6: chữ trong tài liệu không thoát ra khỏi phần nguồn được, dù có viết giống thẻ đóng
- Câu truy vấn hỏng giữa chừng thì vẫn trả lời bằng những nguồn còn lại, và nói rõ chỗ nào chưa tìm được

### `ai/answer/domain/AnswerSourceTest.java`

*3 bài · 71 dòng*

- AI-7: nguồn ngắn được giữ nguyên, chỗ còn lại chia đều cho nguồn dài, nên câu hỏi luôn vừa sức mô hình
- AI-7: thiếu chỗ thì viết gọn nguồn dài nhất trước, gọn vừa đủ thì dừng, gọn hết mà vẫn dài mới cắt
- Cắt ở cuối dòng và nói rõ là còn nữa, để mô hình không tưởng đó là tất cả

### `ai/answer/StreamTest.java`

*3 bài · 151 dòng*

Câu trả lời gửi dần qua mạng thật: việc chạy trên luồng khác luồng nhận yêu cầu, nên đăng nhập kiểu nào cũng phải thử.

- Hỏi đáp gửi dần được cả khi đăng nhập trên trình duyệt lẫn khi dùng API token; chưa đăng nhập thì không
- Viết câu truy vấn cũng gửi dần, và lỗi của dịch vụ mô hình thành phần cuối của dòng trả lời
- Người hỏi bỏ đi giữa chừng thì những lần gọi sau vẫn trả lời bình thường

### `ai/ask/AskTest.java`

*16 bài · 478 dòng*

- Lấy đúng câu truy vấn từ những gì mô hình viết, và câu đó chạy được
- AI-1: mô hình quên bọc dấu nháy cho tên có khoảng trắng hay gạch ngang thì máy chủ tự bọc, chữ trong chuỗi giữ nguyên
- AI-8: hỏi chung về một hai cái tên có thật thì máy chủ tự viết câu truy vấn, không phải chờ mô hình, và câu đó chạy ra kết quả
- AI-8: hỏi đi đúng một bước từ một cái tên thì máy chủ khớp chữ với schema rồi tự viết, và câu đó có kết quả
- AI-8: tên đứng đầu câu là bên làm việc đó, nên không đọc ngược chiều cạnh khi câu chưa nhắc tới đầu bên kia
- AI-8: hỏi thêm điều cụ thể thì vẫn nhờ mô hình, và cho nó biết tên nào có thật, nằm ở đâu
- Câu mẫu viết bằng loại của chính đồ thị này, chỉ chọn quan hệ gần với điều đang hỏi, câu hợp nhất đứng sát câu hỏi
- Có câu mẫu cho khoảng thời gian và cho hai quan hệ của cùng một đỉnh, vì mô hình nhỏ hay viết sai hai kiểu này
- Quan hệ nối hai tài khoản mà hỏi về người thì có câu mẫu đi qua tài khoản để tới người
- Câu chưa dùng được thì cho mô hình biết lỗi và viết lại một lần
- Mô hình nói không trả lời được thì đưa lý do cho người dùng, không có câu nào để chạy
- AI-2: bị dụ viết câu ghi thì câu bị từ chối và không được đưa ra để chạy; tự chạy ở chế độ chỉ đọc cũng không ghi được
- AI-1: mô hình chỉ biết phần schema mà người hỏi được xem; câu hỏi tới phần còn lại thì không dùng được
- AI-5: mô hình chỉ thấy vài giá trị có thật khi quản trị viên cho gửi dữ liệu, và chỉ những gì người hỏi được xem
- Câu người hỏi đã lưu mà giống câu hỏi thì được gửi kèm làm ví dụ, của người khác hoặc khi chưa cho gửi dữ liệu thì không
- Giao diện biết có hỏi bằng lời được không và bằng mô hình nào

### `ai/ask/domain/MisplacedPathTest.java`

*5 bài · 108 dòng*

- Điều kiện đặt giữa đường đi được chuyển ra sau cả đường
- Đường đi tới RETURN mới viết được đưa về MATCH
- Danh sách theo đường đi mà viết như lấy từ danh sách có sẵn thì bỏ phần thừa
- Câu không mắc lỗi này thì giữ nguyên
- Mô hình lặp mãi một đoạn thì câu dài bao nhiêu cũng đọc xong ngay

### `ai/document/application/DocumentSearchTest.java`

*1 bài · 17 dòng*

- Trộn hai cách tìm: đứng cao ở cả hai cách tìm thì lên đầu, bằng điểm thì theo cách tìm theo nghĩa

### `ai/document/DocumentTest.java`

*8 bài · 354 dòng*

- Tìm theo từ được ngay, không cần AI: đúng dấu đứng trước, gõ không dấu cũng ra, cặp từ đáng giá hơn từ rời
- Tính vector ở nền rồi tìm được theo nghĩa; dịch vụ hỏng thì vẫn tìm theo từ và nói rõ
- Đổi mô hình tạo vector thì phải tính lại; tính dở mà hỏng thì lần sau làm tiếp phần còn thiếu
- Thay, xóa tài liệu thì kết quả tìm đổi theo ngay; đồ thị khác không tìm thấy; xóa đồ thị thì tài liệu mất theo
- Đọc được PDF, Word và file chữ; file khác hoặc hỏng thì báo rõ
- Cắt đoạn: không đoạn nào quá dài, không mất chữ nào, hai đoạn liền nhau có chung vài câu
- AI-1: chỉ người xem được cả đồ thị mới thấy tài liệu; chỉ người ghi được mọi loại mới thêm và xóa
- AI-5: chưa cho gửi nội dung dữ liệu thì tải tài liệu lên và tìm cũng không gửi gì ra ngoài

### `ai/extract/application/ProposalWriterTest.java`

*3 bài · 203 dòng*

Đồ thị nằm ở RocksDB, còn việc duyệt nằm ở SQL. Hai nơi không chung giao dịch, nên phải chịu được việc máy tắt ở giữa.

- AI-3: máy tắt giữa lúc ghi đồ thị và lưu việc duyệt, thì duyệt lại không sinh ra đỉnh trùng
- AI-3: bài kiểm thử ở trên đã thử đủ mọi lần lưu, không còn lần nào khác
- AI-3: máy tắt nhiều lần liên tiếp, giữa chừng có người sửa mục, vẫn đúng một đỉnh cho mỗi mục

### `ai/extract/ExtractTest.java`

*16 bài · 663 dòng*

- AI-3: không tìm thấy gì vẫn là đọc xong, và trả lại văn bản để người dùng sửa rồi đọc lại
- AI-3: đọc xong thì đồ thị vẫn như cũ; người duyệt nhận rồi mới ghi; đỉnh đã có chỉ được bổ sung phần còn thiếu
- Đồ thị phân biệt bằng mã còn văn bản chỉ gọi tên: nhận ra người đã có, không tạo thêm người trùng tên; trùng tên thì hỏi mã
- Người mới mà văn bản không nói mã thì được đặt mã trống kế tiếp và báo lại; văn bản nói mã thật ở đoạn sau thì dùng mã thật
- Mã đã là của người khác thì không ghi, để không trộn hai người làm một; tên viết thiếu một phần thì vẫn là một người
- Mô hình ghi tên loại thay cho tên đỉnh: câu làm căn cứ nói rõ là ai thì hiểu ra, không rõ thì bỏ cạnh chứ không tạo đỉnh lạ
- Cùng một đỉnh nhắc ở nhiều đoạn thì gộp lại; các đoạn sau được nhắc tên đã tìm thấy
- Văn bản chỉ nói tháng và năm thì để trống ngày và báo lại, không chặn cả mục
- Mục còn sai thì nói rõ sai gì và không ghi được, sửa xong thì ghi được; mục sai không làm hỏng mục khác
- Loại một đỉnh thì loại luôn cạnh của nó, đưa lại được; nhận một cạnh thì nhận luôn hai đỉnh
- Cạnh còn thiếu thông tin thì chưa ghi, và cũng chưa ghi hai đỉnh của nó; ngày sửa tay được viết lại cùng kiểu với ngày AI đọc được
- Dịch vụ hỏng giữa chừng thì giữ những gì đã đọc, làm tiếp chỉ đọc phần còn lại; xóa đề xuất đang đọc thì tác vụ dừng
- AI-1: mô hình chỉ thấy phần schema người gửi được xem; người khác không thấy đề xuất; ghi bằng đúng quyền người duyệt
- Gợi ý schema: câu lệnh chạy được ngay, tên lạ được dọn, loại đã có không khai báo lại, và chưa đổi gì cho tới khi người dùng chạy
- Không đặt tên thì đề xuất mang mấy chữ đầu của văn bản, không cắt giữa một từ
- AI-5: chưa cho gửi nội dung thì không gửi văn bản đi; đồ thị chưa có schema thì nhắc khai báo trước

### `ai/gateway/AiGatewayTest.java`

*17 bài · 375 dòng*

- Gọi được cả ba loại dịch vụ, nhận chữ từng phần, gửi đủ lời dặn và các lượt trước
- Nhận về một mẫu đã điền; dịch vụ không hiểu cách bắt đúng mẫu thì gửi lại cách đơn giản và nhớ luôn
- Mẫu điền sai thì hỏi lại một lần, vẫn sai thì báo lỗi
- Bỏ phần suy nghĩ của mô hình, kể cả khi dấu &lt;think> bị cắt làm nhiều khúc
- Câu trả lời bị cắt, bị từ chối hoặc trống thì báo lỗi chứ không đưa ra như câu trả lời thật
- Lỗi của dịch vụ AI: nói rõ nguyên nhân, không trả mã 401 ra ngoài, không chép lại khóa
- Không nối được tới dịch vụ AI, hoặc ở đó không phải dịch vụ AI, thì báo rõ
- Người dùng bỏ đi giữa chừng thì lỗi của bên nhận được giữ nguyên, không bị coi là lỗi của mô hình
- Đổi chữ thành vector: đúng thứ tự gửi vào, độ dài bằng 1
- AI-5: mặc định là tắt, chưa bật thì không gửi gì; bật rồi vẫn phải cho phép riêng mới gửi nội dung dữ liệu
- Mô hình chạy bằng Ollama được dặn đừng suy nghĩ thành lời, vì trên máy thường thì phải chờ nhiều phút; dịch vụ khác thì để nguyên
- Việc chưa chọn mô hình riêng thì dùng mô hình trò chuyện; đã chọn riêng mà tắt thì là tắt
- AI-4: khóa dịch vụ nằm trong cơ sở dữ liệu ở dạng mã hóa, không trả ra API, và phải nhập lại khi đổi địa chỉ
- Đang dùng dịch vụ có khóa mà chuyển sang Ollama thì không đòi khóa, khóa cũ bị bỏ chứ không gửi đi
- Chỉ quản trị hệ thống xem và đổi được cấu hình AI
- Sửa lời dặn rồi quay về bản có sẵn
- Cấu hình sai thì báo ngay lúc lưu

### `ai/mcp/McpTest.java`

*7 bài · 338 dòng*

Dùng đúng thư viện MCP mà các trợ lý AI dùng để nối vào máy chủ đang chạy.

- AI-5: cửa MCP đóng cho tới khi quản trị viên mở; mở rồi vẫn phải có API token còn hạn
- Trợ lý thấy sáu việc, việc nào chỉ đọc thì ghi rõ, và tham số nào cũng có lời giải thích
- Trợ lý đọc được schema, chạy được truy vấn, tìm được đỉnh theo tên gõ không dấu và đoạn tài liệu
- AI-1: trợ lý có đúng quyền của chủ token, không hơn
- AI-2: câu truy vấn có ghi bị từ chối, kể cả khi chủ token là quản trị không gian
- AI-3: thứ trợ lý đề xuất chỉ được ghi sau khi có người nhận trên trang Duyệt đề xuất
- Lỗi trả về thành lời cho trợ lý đọc mà sửa, và việc nào trợ lý làm cũng có trong nhật ký, không kèm nội dung

## Miền `algorithm`

### `algorithm/application/SimilarVerticesTest.java`

*4 bài · 293 dòng*

Sáu mươi người, mỗi người một số điện thoại và một tài khoản. Người gọi nhau qua số, chuyển tiền qua tài khoản. Trong đó có cài sẵn: An và Bình cùng hay gọi cho ba người; Chi và Dung chuyển tiền nhiều và đều như nhau, nhưng cho những người khác nhau; Em và Gấm cùng tuổi, cùng nghề.

- ALG-7: hai người gọi cho cùng những người thì giống nhau về quan hệ, dù chỉ các số điện thoại của họ nối với nhau, và nói được vì sao
- ALG-7: giống về hoạt động thì không cần chung ai, giống về đặc điểm thì chỉ xét thuộc tính; bỏ trống thì xét quan hệ và hoạt động
- ALG-8: mỗi đồ thị giữ một bộ vector mới nhất, không bị kết quả khác đẩy đi; đỉnh thêm sau đó thì báo là chưa có, đỉnh đã xóa thì không hiện
- ALG-9: chỉ người xem được cả đồ thị mới tính và tìm được, vì điểm số nói lên cả phần dữ liệu họ không thấy

### `algorithm/olap/embedding/NumberColumnTest.java`

*3 bài · 46 dòng*

- Mọi cột về cùng một thước đo: 0 là trung bình, 32 là một độ lệch chuẩn, không có giá trị thì coi như trung bình
- Số tiền thì so theo gấp mấy lần, nên một người giàu nhất không làm mọi người khác trông như nhau
- Trung bình theo chỗ bỏ qua giá trị thiếu và chỗ âm, chỗ không có gì thì để trống

### `algorithm/olap/GlobalAlgorithmsTest.java`

*25 bài · 1500 dòng*

So từng thuật toán với cách tính thẳng theo định nghĩa. Trong kho là `GRAPHS` đồ thị nhỏ ngẫu nhiên rời nhau và một đồ thị lớn hơn; mỗi lần chạy lọc lấy đúng một đồ thị bằng thuộc tính `g`.

- PageRank và PageRank cá nhân bằng nghiệm của hệ phương trình
- Khoảng cách từ một đỉnh, theo mọi chiều, và tầng của từng đỉnh
- Năm cách đo đỉnh trung tâm
- Eigenvector hội tụ về đúng vector riêng của ma trận kề
- Các phần liền nhau, có và không xét chiều cạnh
- Lan nhãn: dừng khi đỉnh nào cũng đang giữ một nhãn phổ biến nhất quanh nó
- Louvain: không tệ hơn để riêng từng đỉnh, không vượt cách chia tốt nhất, và gần như luôn sát cách tốt nhất
- Leiden: như Louvain, mà nhóm nào cũng liền một mảng
- HITS hội tụ về vector riêng của AᵀA và AAᵀ
- Đỉnh và cạnh mà bỏ đi thì đồ thị đứt
- Bộ khung nhẹ nhất: đủ nối mọi đỉnh vốn nối được, và không bộ khung nào nhẹ hơn
- Những đỉnh có hàng xóm giống nhau nhất
- Đường đi ngẫu nhiên chỉ đi theo cạnh, dừng khi hết đường, và cạnh nặng được chọn nhiều hơn đúng tỷ lệ
- Đường đi ngẫu nhiên từ hai đỉnh khác nhau không cùng rẽ một phía
- Các con số chung về cả đồ thị
- Đếm từng loại đỉnh, loại cạnh
- Tam giác, hệ số cụm, phần lõi và độ giống nhau
- Mọi vòng, mỗi vòng đúng một lần
- Các đường nối hai nhóm đỉnh, với thuộc tính của cạnh tăng dần hoặc giảm dần
- Mọi chỗ khớp với một mẫu nhỏ
- ALG-4: dùng bao nhiêu luồng cũng ra đúng một kết quả, và lần sau giống lần trước
- Các nhóm rõ ràng thì tìm ra đúng
- ALG-3: không đủ bộ nhớ thì từ chối ngay, và trả lại đủ phần đã giữ sau mỗi lần chạy
- Tiến độ chỉ tăng, và dừng được giữa chừng
- Tham số sai thì báo rõ sai ở đâu

### `algorithm/oltp/LocalAlgorithmsTest.java`

*10 bài · 1105 dòng*

So từng thuật toán với cách chậm mà chắc: liệt kê hết mọi đường. Trong kho là `GRAPHS` đồ thị nhỏ ngẫu nhiên rời nhau, mỗi đồ thị một dải ID.

- Đếm số cách đi, không đưa ra danh sách
- Loang từng lớp: đúng k bước, không quá k bước, và cả vùng quanh một nhóm đỉnh
- Hàng xóm chung: danh sách, Jaccard, Adamic-Adar, Resource Allocation và đỉnh giống nhất
- Fusiform Similarity: đủ số hàng xóm, đủ tỉ lệ trùng, đủ số đỉnh giống và đủ số nhóm
- Đường đi: ngắn nhất, mọi đường ngắn nhất, mọi đường, giữa hai nhóm đỉnh, giữa từng cặp
- Đường có tổng trọng số nhỏ nhất, tới một đỉnh và tới mọi đỉnh
- Đường theo mẫu: từng bước một, mỗi bước lặp được nhiều lần, và những đỉnh mọi nơi cùng tới được
- Vòng khép kín, đường tỏa ra, chỗ hai đỉnh gặp nhau
- Chấm điểm gợi ý: PersonalRank và NeighborRank khớp với công thức tính trên ma trận
- ALG-1: tham số sai hoặc vượt giới hạn thì báo lỗi đọc hiểu được

### `algorithm/web/AlgorithmApiTest.java`

*6 bài · 333 dòng*

Trang thuật toán gửi gì thì ở đây gửi đúng như vậy.

- Gõ tên thay cho ID thì vẫn chạy, còn hai đỉnh trùng tên thì phải chọn
- Thuật toán đi từ vài đỉnh: có kết quả, có hình, có trong lịch sử
- ALG-2: thuật toán toàn đồ thị chạy nền, xem được tóm tắt, từng trang kèm hình, và tải về
- ALG-6: bật hiện kết quả thì đỉnh có thêm thuộc tính ~tên thuật toán, dùng được trong câu hỏi, và không bị lưu lẫn vào đỉnh
- ALG-5: chưa công bố kết quả thì không đọc được cả dòng lẫn vị trí vector
- ALG-5: mỗi đồ thị chỉ giữ 20 kết quả mới nhất

### `algorithm/web/CsvCellTest.java`

*1 bài · 19 dòng*

- File CSV mở bằng Excel: chữ trông như công thức thì được thêm dấu nháy, số âm thì giữ nguyên

## Miền `auth`

### `auth/AllowTest.java`

*2 bài · 78 dòng*

- AUT-15: mỗi địa chỉ API nói rõ ai được gọi, và chỉ nói một lần
- OPS-3: mọi địa chỉ làm thay đổi thứ gì đó đều có tên để ghi nhật ký

### `auth/application/RoleMigrationTest.java`

*1 bài · 91 dòng*

Vai trò tạo từ thời còn nói theo giao thức của HugeGraph, sau khi nâng cấp thì vẫn sửa được như vai trò thường.

- AUT-8: nâng cấp từ bản cũ, vai trò có hai dòng trên cùng một đồ thị thì giữ nguyên cả hai, và sửa mỗi phần mô tả vẫn lưu được

### `auth/integration/CompanyLoginTest.java`

*10 bài · 295 dòng*

- AUT-16: đăng nhập bằng tài khoản công ty lần đầu thì có tài khoản mới chưa có quyền gì, lần sau vẫn là tài khoản đó dù tên bên kia đã đổi
- AUT-16: trùng tên với một tài khoản đã có thì không vào được tài khoản đó
- AUT-16: tự nối tài khoản đang dùng với tài khoản công ty rồi bỏ nối; mỗi tài khoản công ty chỉ nối với một tài khoản
- AUT-16: người khác đăng nhập trên trình duyệt còn phiên cũ thì vào tài khoản của họ, không bị nối vào phiên cũ
- AUT-16: quay về bằng trình duyệt khác, quay về hai lần hoặc bị từ chối ở bên kia thì không vào được
- AUT-16: tài khoản bị khóa thì không vào được, phiên đang mở cũng hết hiệu lực ngay
- AUT-17: chương trình gọi API bằng JWT với đúng quyền của người đó, và không đổi được mật khẩu hay tạo API token
- AUT-17: JWT cấp cho ứng dụng khác, đã hết hạn, của nơi khác hoặc do người khác ký thì không dùng được
- AUT-16: chỉ tự mở tài khoản khi được bật, và chỉ cho email đã xác minh thuộc tên miền cho phép
- AUT-16: cấu hình thiếu, hoặc cho cả thế giới tự mở tài khoản, thì máy chủ báo ngay khi khởi động

### `auth/integration/UnreachableTest.java`

*1 bài · 49 dòng*

Máy chủ danh tính đang tắt: cổng 1 không có ai nghe.

- AUT-16, AUT-17: máy chủ danh tính đang tắt thì vẫn khởi động được, vẫn đăng nhập được bằng mật khẩu và API token

### `auth/PermissionTest.java`

*8 bài · 576 dòng*

Ai được làm gì, đi từ ngoài vào.

- AUT-18: thuộc tính bị giấu không lộ ra ở màn hình nào, người khác sửa thì nó còn nguyên, và không ai ghi mò vào nó được
- AUT-7, AUT-8: người ngoài, người xem, người sửa, quản trị không gian và quản trị hệ thống mỗi người làm được đúng phần của mình
- AUT-9: loại không được xem thì không lộ ở đâu cả: truy vấn, số đếm, đường đi, schema, thống kê, thuật toán, tác vụ
- AUT-8: quyền ghi và xóa theo loại; dữ liệu đang bị che thì không ghi đè, không xóa theo được
- AUT-8: một vai trò có nhiều dòng trên cùng một đồ thị thì quyền là tổng của các dòng, không dòng nào mở rộng dòng nào
- AUT-12, TSK-8: Đổi quyền có tác dụng ngay với phiên đang mở; tác vụ chạy với quyền lúc chạy; người bị bỏ khỏi không gian thì không còn thấy gì
- AUT-10: xóa đồ thị thì quyền cấp riêng cho nó mất theo, đồ thị mới trùng tên không ai được thừa hưởng
- Xóa tài khoản rồi tạo lại cùng tên: người mới không thấy lịch sử, câu lưu và tác vụ của người cũ

### `auth/web/AccountApiTest.java`

*8 bài · 340 dòng*

Tài khoản, phiên đăng nhập, API token và địa chỉ mạng, đi từ ngoài vào.

- AUT-6: sai mật khẩu 5 lần liền thì khóa tên đó, đúng mật khẩu cũng chưa vào được; tên không có thật cũng bị như vậy
- Quản trị tạo, sửa, khóa, đặt lại mật khẩu và xóa tài khoản; người thường không làm được
- Tạo nhiều tài khoản một lần: một dòng sai thì không tài khoản nào được tạo, và báo đúng dòng sai
- AUT-11: không xóa, khóa hay hạ cấp được quản trị hệ thống cuối cùng
- AUT-12: Đổi mật khẩu của mình: phiên này dùng tiếp được, phiên ở máy khác thì hết hiệu lực
- CHU-14, AUT-12: hai người cùng lúc sửa một tài khoản thì không ai ghi đè mất phần của người kia: đang bị khóa vẫn khóa, mật khẩu mới vẫn là mới
- AUT-13: API token: gọi thay chủ với đúng quyền của chủ, không tự tạo token hay đổi mật khẩu được, xóa hoặc hết hạn là thôi
- AUT-14: Địa chỉ mạng được phép: có danh sách thì mạng lạ bị chặn ở mọi địa chỉ, và không tự khóa mình ra ngoài được

## Miền `catalog`

### `catalog/application/GraphServiceTest.java`

*4 bài · 122 dòng*

- GRA-1, GRA-2: tên đúng dạng và không trùng
- GRA-3: nhiều người cùng tạo cũng không vượt được giới hạn của không gian
- GRA-4: không xóa được không gian mặc định và không gian còn đồ thị
- GRA-6, GRA-9: giao dịch bị hủy thì kho mới cũng bị bỏ; kho của đồ thị đã xóa được dọn ở nền

### `catalog/application/KnownGraphsTest.java`

*5 bài · 129 dòng*

- CHU-9: bản đồ thị nhớ trong bộ nhớ được dùng lại, đang có người đổi thì đọc thẳng từ SQL
- CHU-9: đọc SQL xong mà trong lúc đó có người đổi thì không nhớ bản vừa đọc
- CHU-9: vừa thành máy chính thì bản đọc dở từ trước đó không được nhớ, vì máy chính cũ có thể đã đổi đồ thị
- CHU-9: thành máy chính trong lúc có người đang đổi thì vẫn biết là đang có người đổi, xong thì nhớ lại được như thường
- CHU-9: nhiều luồng cùng đọc và đổi, có lúc đổi máy chính, không ai thấy bản cũ hơn bản đã chốt trước lúc hỏi

## Miền `cluster`

### `cluster/config/ClusterSettingsTest.java`

*4 bài · 62 dòng*

- OPS-5: địa chỉ máy chủ viết gọn được, bỏ cổng thì lấy cổng thường dùng
- OPS-5: địa chỉ máy chủ viết sai thì báo ngay
- OPS-5: máy thêm vào sau thì viết đủ địa chỉ của mình, và không tự nhận là đã ở trong cụm
- OPS-5: cấu hình cụm sai thì không khởi động, và nói rõ sai ở đâu

### `cluster/raft/RaftNodeTest.java`

*8 bài · 358 dòng*

Ba máy chủ thật nói chuyện với nhau qua mạng, chỉ bỏ phần SQL và phần web.

- OPS-5: ghi ở máy chính thì cả ba máy có dữ liệu giống nhau; máy khác không ghi được
- OPS-5: tắt máy chính thì hai máy còn lại bầu máy khác và đọc ghi tiếp, không mất gì; máy cũ bật lại thì theo kịp
- OPS-5: đổi máy chính ngay lúc đang có nhiều người đọc và ghi: việc đã báo xong thì còn đủ, và không ai đọc phải dữ liệu cũ
- OPS-5: chỉ còn một máy trong ba thì không ghi được, chứ không tự ghi một mình
- OPS-5: máy tắt lâu tới mức nhật ký đã bỏ phần nó cần thì tự chép trọn bộ kho rồi theo tiếp
- OPS-5: mất hết thư mục dữ liệu của một máy thì máy đó tự lấy lại từ máy khác
- OPS-5: thêm máy mới, nhường vai cho nó rồi bỏ máy cũ ra
- OPS-5: một lần ghi quá lớn thì bị từ chối với lý do rõ ràng, lần ghi sau vẫn bình thường

### `cluster/web/ForwarderTest.java`

*6 bài · 244 dòng*

Máy chính ở đây là một máy chủ HTTP nhỏ, trả lời theo ý từng bài.

- OPS-5: yêu cầu sang máy chính nguyên vẹn: địa chỉ có chữ lạ, tham số, header và nội dung; câu trả lời về cũng vậy
- OPS-5: máy kia nói nó không phải máy chính thì thử lại được, nội dung vẫn còn nguyên
- OPS-5: yêu cầu lớn được gửi dần chứ không giữ hết trong bộ nhớ, nên chỉ gửi được một lần; không gửi lại được thì nói rõ là chưa làm
- OPS-5: chưa nối được thì thử lại được; đứt giữa chừng thì chỉ thử lại việc đọc, việc ghi phải báo là không biết đã xong chưa
- OPS-5: câu trả lời gửi dần thì tới người dùng từng đoạn một, không đợi đủ
- OPS-5: máy chính treo cứng thì ai đang chờ nó được gọi dậy ngay khi có máy chính mới

### `cluster/web/ForwardFilterTest.java`

*5 bài · 119 dòng*

- OPS-5: máy chính tự trả lời; chỉ tin địa chỉ người gọi khi máy gửi tới biết mật khẩu của cụm
- OPS-5: máy phụ chuyển yêu cầu đi; nhận phải yêu cầu do máy khác chuyển tới thì trả lại ngay chứ không đẩy tiếp
- OPS-5: máy chính cũ chưa biết mình bị thay thì hỏi lại sẽ biết, và không trả lời bằng dữ liệu cũ
- OPS-5: không biết việc đã xong hay chưa thì báo 503 kèm lý do
- OPS-5: trọn bộ dữ liệu chỉ gửi cho máy biết mật khẩu của cụm; theo dõi thì máy nào tự trả lời máy đó

## Miền `execution`

### `execution/runtime/ExecutionEngineTest.java`

*2 bài · 93 dòng*

- QRY-1: hết hạn trong hàng đợi thì trả lỗi ngay và không chạy muộn sau khi có luồng rảnh
- QRY-1: yêu cầu dừng đến lúc kiểm tra tác vụ phải có hiệu lực sau đoạn không được ngắt

### `execution/runtime/HelperThreadPoolTest.java`

*3 bài · 67 dòng*

- QRY-14: luồng giúp tính cũng mang mã yêu cầu của người gọi
- QRY-14: 0 là nửa số nhân, 1 là không ai giúp
- QRY-14: cả máy chủ chỉ cho mượn một số luồng nhất định, hết thì câu tự chạy một mình, có người trả thì lại mượn được

### `execution/session/ParallelExecutorTest.java`

*4 bài · 199 dòng*

Việc ở đây là chép lại một dãy số. Chia thế nào, ai làm, hỏng ở đâu thì dãy số nhận được cũng phải đúng và đúng thứ tự.

- QRY-14: chia việc cho bao nhiêu luồng, có luồng làm hỏng hay không, thì kết quả vẫn đủ và đúng thứ tự
- QRY-14: nhiều luồng cùng đọc thì vẫn dừng đúng ở giới hạn của cả câu
- QRY-14: đủ kết quả thì thôi, và chỉ đi tiếp khi mọi luồng đã rời khỏi dữ liệu
- QRY-14: một phần nặng hơn hẳn các phần khác thì cũng được chia cho nhiều luồng

## Miền `graphdata`

### `graphdata/application/GraphFileImportTest.java`

*2 bài · 125 dòng*

- ELE-16: file xuất ra nhập lại được, vào chính đồ thị đó hay đồ thị khác có cùng cấu trúc
- ELE-16: một chỗ sai thì không ghi gì, và nói rõ sai ở đâu; người không được ghi thì không nhập được

### `graphdata/application/StatisticsTest.java`

*2 bài · 95 dòng*

- ELE-17: số đỉnh và cạnh được nhớ lại, nhưng vừa ghi thêm hay xóa bớt là đếm lại ngay
- ELE-17: người chỉ được xem vài loại thì số của họ không lẫn với số của người xem được hết

### `graphdata/ElementTest.java`

*9 bài · 451 dòng*

- ELE-1, ELE-2: thêm đỉnh theo từng cách đặt ID
- ELE-3: cạnh cần đủ hai đầu đúng loại; loại cha thì không nối được
- ELE-5: xóa đỉnh thì mất mọi cạnh, kể cả đỉnh có hơn 1000 cạnh và cạnh nối vào chính nó
- ELE-6: sửa thuộc tính thường được, thuộc tính tạo nên ID thì không
- ELE-7: hai người cùng thêm một số điện thoại thì chỉ một người được
- ELE-8: hết hạn thì không thấy ngay, dọn sau; đỉnh mới cùng ID không thừa hưởng gì
- ELE-11: schema không đổi thì một lần ghi kéo dài không bắt người khác phải chờ
- ELE-9: mọi kiểu điều kiện cho kết quả đúng và dùng đúng chỉ mục
- Đỉnh bị xóa trong lúc người khác nối cạnh vào: hoặc cạnh bị xóa theo, hoặc người nối được báo lỗi

### `graphdata/maintenance/SchemaJobsTest.java`

*7 bài · 226 dòng*

Dữ liệu có sẵn đổi theo schema.

- Xóa loại đỉnh, loại cạnh: không thấy nữa ngay, dữ liệu được dọn ở nền, rồi tên dùng lại được
- Chỉ mục duy nhất dựng trên dữ liệu bị trùng thì hỏng; sửa dữ liệu rồi dựng lại thì được
- Bỏ chỉ mục thì các dòng của nó được dọn
- TSK-1, SCH-11: đổi schema bị hủy thì tác vụ cũng không có, schema trong bộ nhớ vẫn đúng
- SCH-10: nhiều người đổi schema cùng lúc thì lần lượt từng người, mỗi lần tăng phiên bản một bậc
- SCH-17: chép schema sang đồ thị khác thì giữ nguyên số hiệu, kể cả khoảng trống do đã xóa
- GRA-7, GRA-8: nhân bản có đủ dữ liệu và chỉ mục, không dính tới bản gốc; xóa trắng thì mất cả schema

### `graphdata/model/ConditionTextTest.java`

*4 bài · 89 dòng*

- ELE: cách viết điều kiện trong JSON
- Mỗi phép so một giá trị
- Các phép so nhiều giá trị, và khoảng thì gồm đầu nhỏ, không gồm đầu lớn
- Không phải phép so thì là bằng, hoặc có chứa nếu thuộc tính giữ nhiều giá trị
- Viết sai thì nói sai ở đâu

### `graphdata/model/IdsTest.java`

*1 bài · 21 dòng*

- Nối các phần của ID rồi tách lại không lẫn nhau

### `graphdata/olap/OlapTest.java`

*7 bài · 219 dòng*

Thuộc tính OLAP: kết quả một chương trình tính ở ngoài ghi vào đỉnh có sẵn.

- ELE-15: hiện trên đỉnh khi đồ thị bật hiện kết quả tính toán, và chỉ với người xem được cả đồ thị
- ELE-15: tìm theo khoảng, theo giá trị, kèm loại đỉnh và thuộc tính thường; kiểu OLAP_COMMON thì không tìm được
- ELE-15: đọc từng phần thì mỗi đỉnh gặp đúng một lần
- ELE-15: ghi lại thì thay giá trị cũ, sửa đỉnh thì giữ nguyên, xóa đỉnh rồi tạo lại thì không còn
- SCH-18: xóa trắng thì còn khai báo, xóa khai báo thì không còn dòng nào trong kho
- SCH-18: thuộc tính OLAP không khai báo trong loại, không gộp giá trị, tìm theo khoảng thì phải có thứ tự; viết ra câu lệnh và đọc lại được
- ELE-15: ghi, sửa, bỏ, xóa ngẫu nhiên rồi so với cách tìm bằng tay

### `graphdata/outbox/OutboxTest.java`

*5 bài · 225 dòng*

- ING-10: mỗi giao dịch báo đúng những gì đã đổi so với trước nó; giao dịch hỏng thì không báo gì
- ING-10: chỉ báo ID thì không kèm thuộc tính; mặc định không báo gì; tắt đi thì bỏ phần chưa gửi
- ING-10: xóa trắng thì chỉ còn báo là đã xóa trắng; bản chép ra thì không tự gửi
- ING-10: dữ liệu hết hạn bị dọn thì cũng được báo là đã xóa
- ING-11: nhiều người cùng ghi, ai làm lại từ đầu theo đúng thứ tự các tin thì có đúng đồ thị đó

### `graphdata/RandomOperationsTest.java`

*2 bài · 163 dòng*

ELE-4, ELE-10: nhiều luồng cùng thêm, sửa, xóa trong lúc schema cũng đang đổi.

- Sau hàng nghìn thao tác ngẫu nhiên, bảy bảng vẫn khớp nhau từng dòng
- ELE-11: thêm, bỏ chỉ mục và thuộc tính trong lúc đang ghi thì không sót và không thừa dòng nào

### `graphdata/write/MergeTest.java`

*6 bài · 284 dòng*

- ELE-12: gộp vào đỉnh đã có thì chỉ đụng tới thuộc tính được đưa vào, theo cách gộp đã chọn
- ELE-13: thiếu thuộc tính có giá trị mặc định thì coi như có giá trị đó, cả khi đọc, khi tìm và với dữ liệu ghi từ trước
- ELE-14: thuộc tính khai báo cách gộp thì mỗi lần ghi thêm được gộp vào giá trị đang có
- ELE-12: gộp cạnh theo khóa phân biệt; đỉnh tự đặt ID luôn là đỉnh mới
- ING-3: một dòng hỏng chỉ mất phần của dòng đó, ghi chú đi cùng dữ liệu
- ING-2: đọc hết một loại theo từng đoạn, không thiếu và không lặp

## Miền `ingest`

### `ingest/connector/DatabaseReaderTest.java`

*5 bài · 174 dòng*

- ING-1: bản phát hành không kèm trình điều khiển của hãng khác, thiếu thì báo cách thêm
- ING-1: nối không được thì nói rõ sai mật khẩu, sai tên cơ sở dữ liệu, hay không tới được máy kia
- ING-4: đọc bảng theo khóa chính, dừng ở đâu cũng đọc tiếp được, khóa một cột hay nhiều cột
- ING-4: không có khóa thì không đánh dấu được chỗ đọc; khóa trùng hoặc trống thì báo lỗi
- ING-2: đổi các kiểu của SQL về kiểu của Java

### `ingest/connector/DatabaseSourceTest.java`

*3 bài · 182 dòng*

Đọc từ một PostgreSQL thật. Chỉ chạy khi có biến GRAPH_TEST_POSTGRES dạng máy:cổng/cơ sở dữ liệu/người dùng. Đặt mật khẩu qua `GRAPH_TEST_POSTGRES_PASSWORD` nếu máy chủ yêu cầu.

- ING-2: đọc PostgreSQL thật: mọi kiểu cột, tên tiếng Việt, tự tìm khóa chính
- ING-4: đọc PostgreSQL từng đoạn rồi đọc tiếp, kể cả khóa nhiều cột, không thiếu và không lặp
- ING-6: nguồn chỉ đọc được, không sửa được dữ liệu của nơi khác; nối không được thì nói rõ

### `ingest/connector/HdfsSourceTest.java`

*3 bài · 180 dòng*

Một máy chủ giả nói đúng cách của WebHDFS: hỏi NameNode thì được chỉ sang DataNode.

- ING-2: đọc một file hoặc cả thư mục trên HDFS qua WebHDFS, bỏ qua file ẩn và file báo hiệu
- ING-4: dừng ở giữa thư mục thì đọc tiếp đúng chỗ; file thêm sau có tên đứng sau thì được đọc ở lần kế tiếp
- ING-6: chỉ nối tới máy được phép, kể cả khi HDFS chỉ sang máy khác; HDFS từ chối thì nói rõ lý do

### `ingest/format/ExcelFileTest.java`

*6 bài · 207 dòng*

File thử được viết tay từng phần XML như Excel ghi ra: kiểu 0 là thường, 1 là ngày, 2 là tiền, 3 là ngày kèm giờ.

- ING-1: file Excel thành CSV: ngày viết theo ISO, tiền lấy số thật, chữ có dấu phẩy nằm trong ngoặc kép
- ING-1: bỏ dòng tiêu đề lớn, dòng trống và cột trống quanh bảng
- ING-1: lấy trang đầu tiên có dữ liệu, kể tên các trang bị bỏ qua, không kể trang ẩn và trang trống
- ING-14: lấy lần lượt mọi trang có dữ liệu, mỗi trang là một bảng
- ING-1: ô nằm ngoài bảng ở dòng xa thì dòng đó lệch cột, không mất ô mà không báo
- ING-1: file hỏng hoặc không phải Excel thì nói rõ

### `ingest/format/FormatTest.java`

*6 bài · 163 dòng*

- ING-2: CSV có ngoặc kép, dấu phẩy và xuống dòng trong ô, dòng trống, BOM, kiểu xuống dòng nào cũng được
- ING-2: file chữ với dấu ngăn tùy chọn, không có dòng tên cột
- ING-2: JSON dạng danh sách hoặc mỗi dòng một đối tượng; đối tượng lồng nhau thành cột có dấu chấm
- ING-2: đọc được bảng mã khác và file nén; sai bảng mã thì báo lỗi chứ không thay chữ
- ING-4: mở lại file ở chỗ đang đọc dở thì được đúng những dòng còn lại
- ING-2: tin Kafka viết kiểu CSV hoặc JSON

### `ingest/job/application/ImporterTest.java`

*7 bài · 345 dòng*

- ING-3: mỗi dòng thành nhiều đỉnh và cạnh; cạnh trỏ tới đỉnh nằm ở dòng sau vẫn nối được; dòng hỏng ra file riêng kèm lý do
- ING-3: đổi giá trị trước khi ghi: chữ coi là trống, ngày kiểu Việt Nam, số dấu phẩy, danh sách, thay chữ; gộp với giá trị đang có
- ING-3: quá số dòng hỏng cho phép thì dừng; sửa ánh xạ rồi chạy tiếp thì đi tiếp từ đợt đang dở
- ING-4: bị ngắt nhiều lần ở chỗ bất kỳ rồi chạy tiếp thì mỗi dòng được tính đúng một lần, kể cả khi cộng dồn
- ING-4: chỉ lấy phần mới từ lần trước; đổi nguồn hoặc xóa dữ liệu đồ thị thì đọc lại từ đầu
- ING-4: xóa dữ liệu đồ thị trong lúc nhập thì việc nhập dừng, không ghi tiếp vào giữa chừng
- ING-3: ánh xạ sai với schema hoặc thiếu cột thì báo ngay, chưa ghi gì

### `ingest/job/application/IngestApiTest.java`

*9 bài · 483 dòng*

Nguồn dữ liệu và việc nhập, đi từ ngoài vào.

- ING-2, ING-3: tải file, xem thử, khai báo ánh xạ, chạy, xem và tải các dòng hỏng, xuất ra rồi nhập lại
- ING-5: mật khẩu được mã hóa khi lưu, không bao giờ trả ra; đổi địa chỉ thì phải nhập lại
- ING-12: chưa khai báo Kafka thì không bật gửi thay đổi được, và màn hình biết vì sao
- ING-6: chỉ đọc file trong thư mục tải lên, chỉ nối tới máy được phép
- ING-7: ai ghi được đồ thị thì nhập được; việc của người khác thì không sửa được; không ghi quá quyền của mình
- ING-8: chạy theo lịch với quyền của người lưu, máy chủ tắt lâu cũng chỉ chạy bù một lần; người đó mất quyền thì lịch không ghi được
- CHU-14, ING-7: việc nhập vừa bị người khác sửa hoặc xóa thì chạy, dừng, sửa, xóa đều theo bản mới nhất, không theo bản đọc trước đó
- CHU-15, ING-8: máy chủ sập giữa lúc hẹn lần sau và tạo tác vụ thì không mất lần chạy đó; lần trước chưa xong thì bỏ qua, chờ lần hẹn kế
- ING-9: dừng việc đang chạy từ trang nhập hay trang tác vụ đều được; xóa đồ thị thì việc nhập và file lỗi cũng hết

### `ingest/job/application/LiveImportsTest.java`

*5 bài · 288 dòng*

Đọc từ một máy chủ Kafka thật chạy ngay trong kiểm thử.

- ING-2, ING-4: mỗi lần chạy đọc hết các tin đang có, lần sau đọc tiếp, mỗi tin tính đúng một lần
- ING-4: chạy suốt thì tin tới là nhập ngay; tắt mở máy chủ, bấm dừng rồi chạy lại vẫn không thiếu và không lặp
- ING-4: mất Kafka thì báo và tự thử lại; lỗi mà thử lại cũng vô ích thì dừng hẳn
- ING-4: chỉ lấy tin mới; tin Kafka đã xóa trước khi kịp đọc thì được báo là dòng hỏng chứ không lẳng lặng bỏ qua
- ING-2: tin viết kiểu CSV phải khai báo cột; địa chỉ Kafka phải đúng dạng và được phép

### `ingest/load/SplitterTest.java`

*1 bài · 104 dòng*

- ING-4: các dòng không liên quan thì được chia đều; dòng sửa cùng một thứ thì ở cùng một phần, giữ thứ tự

### `ingest/publish/PublishTest.java`

*3 bài · 278 dòng*

Gửi vào một máy chủ Kafka thật chạy ngay trong kiểm thử.

- ING-10, ING-11: bật lên thì có topic, mỗi lần đổi là một tin CloudEvents, tin của cùng một đỉnh tới đúng thứ tự
- ING-11: Kafka không nhận thì thay đổi nằm chờ và lỗi hiện ra; nhận lại được thì gửi nốt, không thiếu tin nào
- ING-12: chỉ quản trị không gian bật tắt và xem được; giá trị lạ thì bị từ chối

### `ingest/relational/domain/FileTablesTest.java`

*9 bài · 287 dòng*

- ING-14: nhận ra khóa của từng file, cột nào trỏ sang file nào, kể cả trỏ về chính file ấy
- ING-14: file toàn quan hệ thì khóa là hai đầu, một cặp có nhiều dòng thì thêm cột phân biệt; không có cột nào như vậy thì không có khóa
- ING-14: file không khai báo quan hệ nên máy chỉ gợi ý kèm số liệu; người dùng đồng ý thì gợi ý mới thành quan hệ
- ING-14: chọn khóa theo dữ liệu chứ không theo tên cột: họ tên không trùng chỉ là tình cờ, cột mã cùng dáng mới là khóa; lương không trùng thì không phải
- ING-14: số thứ tự 1, 2, 3 trùng với mã của file khác chỉ là tình cờ, trừ khi tên cột gọi đúng tên file ấy
- ING-14: hai file cùng khóa thì hồ sơ trỏ tới người, không ngược lại; file khác cũng trỏ tới người
- ING-14: đọc được ngày và số viết kiểu Việt Nam; mã có số 0 đứng đầu thì giữ là chữ; cột trống hay lẫn lộn là chữ
- ING-14: file dài chỉ xem phần đầu, mã giống dáng và có gặp vài mã thật thì vẫn nối được; vài dòng lặp không làm mất khóa
- ING-14: người dùng chọn lại khóa thì theo người dùng; chọn cột không có, hoặc hai file cùng tên thì báo rõ

### `ingest/relational/domain/GraphPlannerTest.java`

*12 bài · 476 dòng*

- ING-13: bảng có khóa chính thành loại đỉnh, bảng chỉ để nối thành loại cạnh, khóa ngoại thành quan hệ
- ING-13: quan hệ mang đúng tên cột, không thêm chữ, không dịch nghĩa, dù cột viết bằng tiếng nào
- ING-13: dòng có mã riêng luôn là đối tượng; nó nối đủ hai dòng của cùng một bảng thì chỉ nhắc là đổi thành quan hệ được
- ING-13: thả lại đúng bộ bảng cũ thì dùng lại mọi loại đã có, kể cả loại phải mang tên dài và loại có mã riêng
- ING-13: phương án thành cấu trúc đúng, cột đã thành quan hệ thì không lặp lại trong đỉnh; dựng lại lần nữa thì không đổi gì
- ING-13: tên đã có trong đồ thị mà khác khóa hoặc nối kiểu khác thì tự đặt tên khác; bảng có thêm cột thì loại cũ có thêm thuộc tính
- ING-13: người dùng đổi tên, bỏ mối nối, bỏ bảng, đổi bảng nối thành đỉnh đều được; phương án sai thì nói rõ sai ở đâu
- ING-13: bảng có khóa chính cũng là khóa ngoại thì chỉ ghi thêm thông tin cho đỉnh của bảng kia, mối nối còn lại đi từ đỉnh ấy
- ING-13: lần nhập sau đề xuất đúng như người dùng đã chọn: tên, chiều, cột bỏ nối, bảng đổi thành đỉnh hay thành quan hệ
- ING-13: kho dữ liệu không khai báo khóa ngoại thì không có quan hệ nào; người dùng tự thêm thì dựng được, và lần sau vẫn nhớ
- ING-13: lần trước đổi chiều của một bảng quan hệ thì lần sau giữ chiều ấy
- ING-13: chỉ dọn dấu mà đồ thị không nhận; so tên là so chữ với chữ, kể cả kiểu tiếng Anh và kiểu toàn chữ hoa của Oracle

### `ingest/relational/RelationalImportTest.java`

*1 bài · 311 dòng*

Tạo ngẫu nhiên một cơ sở dữ liệu, dựng thành đồ thị, rồi so từng dòng, từng khóa ngoại với đồ thị.

- ING-13: dựng một cơ sở dữ liệu bất kỳ, nhập các bảng theo thứ tự bất kỳ, thì mỗi dòng ra đúng một đỉnh hoặc cạnh, mỗi khóa ngoại ra đúng một cạnh

### `ingest/relational/web/DatabaseImportApiTest.java`

*2 bài · 180 dòng*

Dựng đồ thị từ cơ sở dữ liệu, đi từ ngoài vào.

- ING-6, ING-7, ING-13: chỉ quản trị không gian dựng được, và chỉ nối tới máy chủ được phép
- ING-13: đọc một PostgreSQL thật, xin đề xuất, dựng, rồi dựng lại khi bảng có thêm dòng và thêm cột

### `ingest/relational/web/FileImportApiTest.java`

*4 bài · 253 dòng*

Dựng đồ thị từ một bộ file, đi từ ngoài vào: tải lên, xin đề xuất, dựng, rồi dựng lại bằng file mới.

- ING-14: người dùng đồng ý với các gợi ý thì bộ file nối nhau thành một đồ thị; thông tin thêm gộp vào người; dựng lại thì sửa đúng việc cũ
- ING-14: đồ thị khác nhập bộ trùng tên thì có nguồn riêng, nguồn của đồ thị trước giữ nguyên file của nó
- ING-14: lần sau có cột toàn số tròn hay vài ô viết sai thì vẫn dùng thuộc tính cũ; ô sai thành dòng hỏng, không sinh thêm thuộc tính
- ING-14: người chỉ được xem thì không dựng được; thiếu file, thiếu phương án, file đã mất hay chọn khóa lạ đều được báo rõ

## Miền `operations`

### `operations/backup/application/BackupFilesTest.java`

*1 bài · 28 dòng*

- OPS-5: máy phụ khởi động không đụng vào bản sao lưu máy chính đang viết; nhận vai máy chính rồi mới dọn file dở

### `operations/backup/application/BackupTest.java`

*10 bài · 412 dòng*

- OPS-1: đang ghi liên tục mà sao lưu thì bản sao lưu vẫn là dữ liệu của đúng một thời điểm
- OPS-1: đang dựng chỉ mục thì sao lưu chờ dựng xong, nên chỉ mục trong bản sao lưu luôn dùng được
- OPS-2: khôi phục trả lại đúng dữ liệu, schema và biến của lúc sao lưu, rồi ghi tiếp bình thường
- ING-10: khôi phục thì báo một tin RESTORED, bỏ những thay đổi chưa gửi của cả dữ liệu cũ lẫn bản sao lưu, rồi báo tiếp bình thường
- OPS-2: file sao lưu hỏng thì khôi phục báo lỗi và dữ liệu đang có còn nguyên
- OPS-2: file tải lên không phải bản sao lưu thì bị từ chối, và không ghi được ra ngoài thư mục
- OPS-7: Bản sao lưu còn lại sau khi đồ thị bị xóa, và lấy lại được đồ thị cùng tên
- Tới lúc chạy mà người gửi đã mất quyền quản trị thì việc sao lưu bị từ chối
- OPS-6: Lịch: tới giờ thì sao lưu một lần, chỉ giữ số bản đã đặt, và không đụng tới bản tạo bằng tay
- CHU-15, OPS-6: Lịch: máy chủ sập giữa lúc hẹn lần sau và tạo tác vụ thì không mất lần sao lưu đó

### `operations/monitor/application/MemoryGuardTest.java`

*4 bài · 68 dòng*

Số liệu bộ nhớ do bài kiểm thử đưa vào, nên kết quả không phụ thuộc máy ảo Java lúc đó đang giữ bao nhiêu.

- OPS-4: chưa quá ngưỡng thì không báo đầy và không dọn rác
- OPS-4: quá ngưỡng thì dọn kỹ một lần, dọn xong mà đủ chỗ thì không báo đầy
- OPS-4: dọn kỹ rồi vẫn đầy thì báo đầy, và không dọn dồn dập
- OPS-4: Java dọn rác xong thì số liệu được cập nhật

### `operations/monitor/web/MemoryInterceptorTest.java`

*2 bài · 42 dòng*

- OPS-4: còn bộ nhớ thì nhận việc mới
- OPS-4: hết bộ nhớ thì từ chối việc mới, còn việc đang chạy vẫn được chạy nốt

### `operations/web/ApiDocsTest.java`

*2 bài · 64 dòng*

Tài liệu API sinh từ mã nguồn.

- OPS-10: người đã đăng nhập xem được tài liệu API; mỗi địa chỉ ghi tên việc, ai gọi được, và nằm đúng nhóm
- OPS-10: chưa đăng nhập thì không xem được tài liệu API

### `operations/web/OperationsApiTest.java`

*11 bài · 478 dòng*

Sao lưu, nhật ký và giám sát, đi từ ngoài vào.

- OPS-5: chạy một máy thì danh sách máy chủ trống, và thêm bớt máy bị từ chối; chỉ quản trị hệ thống được xem
- OPS-8: sao lưu, tải về, xóa, tải lên lại rồi khôi phục thành đồ thị mới
- Đặt, xem và bỏ lịch sao lưu
- Biến của đồ thị: người xem đọc được, người sửa đặt được, nhân bản thì có theo, xóa đồ thị thì hết
- OPS-3: đối tượng trong nhật ký là tên người dùng đặt, kể cả khi địa chỉ chỉ có mã số và thứ đó đã bị xóa
- OPS-3: nhật ký ghi ai làm gì ở đâu, được hay không; không ghi nội dung, không ghi việc chỉ xem
- OPS-3: dòng nhật ký quá hạn thì được xóa
- OPS-4: sắp hết bộ nhớ thì dọn rác, vẫn đầy thì yêu cầu mới bị từ chối bằng mã 429, quản trị vẫn vào xem được
- Quản trị thấy câu đang chạy và dừng được nó
- OPS-9: câu tốn thời gian được gộp theo dạng, có số lần chạy, số lần hỏng, số đã đọc và nguyên văn lần lâu nhất
- Màn hình giám sát: số liệu máy chủ, dung lượng từng đồ thị, tác vụ của mọi đồ thị, số liệu cho Prometheus

## Miền `query`

### `query/application/QueryLimitTest.java`

*6 bài · 266 dòng*

Chạy câu với những giới hạn rất nhỏ. Chỉ test thời gian mới dùng `hurried`: câu đầu tiên còn phải nạp thư viện nên có thể chậm.

- QRY-1: đọc quá nhiều đỉnh và cạnh thì câu bị dừng, kể cả những đỉnh đọc lên mới thấy không khớp
- QRY-1: chạy quá lâu thì bị dừng, kể cả vòng lặp không đọc dữ liệu; sau đó mọi thứ vẫn dùng được
- QRY-2: quá số kết quả thì cắt và báo là đã cắt, vừa đủ thì không báo
- Ba dạng kết quả: hình có đủ hai đầu mỗi cạnh, bảng có cột theo nội dung, JSON giữ nguyên cấu trúc
- QRY-4: một câu ghi là một giao dịch: sai ở bước cuối thì những bước trước cũng không được ghi
- QRY-9: nhiều người cùng MERGE và cùng cộng vào một số thì không mất lần nào

### `query/cypher/CypherTest.java`

*12 bài · 596 dòng*

Kết quả đúng ở đây được tính bằng tay theo ngữ nghĩa của Cypher, trên đồ thị mẫu "modern".

- Câu đọc cho đúng kết quả
- Ghi: thêm, sửa, bỏ thuộc tính, xóa; câu không có RETURN thì trả về số thay đổi
- DELETE đỉnh và mọi cạnh của nó trong một câu thì được, viết theo thứ tự nào cũng vậy; DETACH DELETE xóa luôn cạnh
- MERGE: có rồi thì dùng lại, chưa có thì thêm; chạy lại nhiều lần vẫn chỉ có một
- Thuộc tính bắt buộc được gán ở mệnh đề sau cũng được, miễn là cuối câu thì đủ
- Lệnh tìm không nhìn thấy những gì lệnh ghi đứng sau nó tạo ra, và ghi đủ dù kết quả bị cắt
- Ghi bên trong CALL { … } và FOREACH: mỗi dòng chạy một lần, dòng ngoài vẫn đi tiếp
- Tham số $x: mọi kiểu giá trị, dùng được chỉ mục, và không bao giờ bị hiểu thành một đoạn câu lệnh
- QRY-5: điều kiện có chỉ mục, có ID hay có khóa chính thì chỉ đọc những đỉnh và cạnh khớp
- Ngày giờ, UUID, số thực, danh sách và loại cạnh cha
- QRY-7: câu sai thì báo lỗi đọc hiểu được, kể cả khi đồ thị không có dữ liệu nào để chạy tới chỗ sai
- Đổi một chuỗi toàn chữ số rất dài ra số không làm treo máy chủ

### `query/cypher/HeavyQueryTest.java`

*3 bài · 81 dòng*

Những câu viết ra để làm nặng máy chủ, dù vô tình hay cố ý.

- QRY-1: ngoặc lồng nhau nhiều lớp vẫn đọc xong ngay, vì mỗi chỗ chỉ thử đọc thành mẫu một lần
- QRY-1: danh sách và chữ dài cũng được tính vào phần bộ nhớ của câu, dù nằm trong một dòng
- QRY-1: tạo ra rồi bỏ đi ngay thì không tính, nên câu dài mà gọn vẫn chạy hết

### `query/cypher/ParallelQueryTest.java`

*6 bài · 372 dòng*

Mỗi câu chạy hai lần, một luồng rồi nhiều luồng, và hai lần phải giống hệt nhau: từng giá trị, cả thứ tự, cả số lần đọc.

- QRY-14: nhiều luồng cùng làm một câu thì kết quả giống hệt chạy một luồng, đúng cả thứ tự
- QRY-14: số lần đọc của câu nhiều luồng bằng câu một luồng
- QRY-14: câu ngẫu nhiên cũng vậy, với số luồng nào cũng vậy
- QRY-14: lỗi của câu và giới hạn số lần đọc hiện ra y như khi chạy một luồng
- QRY-14: dừng một câu đang chạy trên nhiều luồng thì nó dừng ngay, và không luồng nào còn làm nữa
- QRY-14: câu ghi, PROFILE và khi không mượn được luồng nào thì chạy trên một luồng

### `query/cypher/PlanTest.java`

*8 bài · 227 dòng*

Câu Cypher được chạy theo đường nào, và người viết xem được những gì về đường đó.

- QRY-10: bắt đầu từ chỗ ít dữ liệu hơn, dù câu viết ngược lại và không loại nào có chỉ mục
- QRY-10: hỏi mọi cạnh của một loại thì đọc thẳng các cạnh, không đọc đỉnh trước
- QRY-10: chỉ hỏi có bao nhiêu thì đếm khóa, không đọc nội dung nên không tính vào giới hạn đọc
- QRY-10: nhiều chỉ mục dùng được thì chọn cái ra ít kết quả hơn
- QRY-11: EXPLAIN chỉ cho xem kế hoạch: không đọc, không ghi
- QRY-11: PROFILE vừa trả kết quả vừa cho biết từng bước đọc bao nhiêu, cộng lại đúng bằng cả câu
- QRY-11: câu ghi chạy bằng PROFILE thì ghi thật
- QRY-12: câu chậm vì thiếu chỉ mục thì được khuyên, làm theo lời khuyên là câu nhanh lên

### `query/cypher/RandomPatternTest.java`

*1 bài · 301 dòng*

Tìm những mẫu ngẫu nhiên, rồi so với cách chậm mà chắc: thử mọi cách gán đỉnh và cạnh vào mẫu.

- Mẫu ngẫu nhiên: thứ tự tìm nào cũng cho đúng tập kết quả

### `query/cypher/value/ExactSumTest.java`

*3 bài · 84 dòng*

- QRY-14: tổng số thực là số gần tổng thật nhất, cộng theo thứ tự nào và chia cụm thế nào cũng vậy
- QRY-14: tổng số nguyên chỉ báo quá lớn khi chính kết quả cuối cùng quá lớn
- QRY-14: có một số thực thì tổng là số thực; vô cực và NaN theo đúng quy tắc của số thực

### `query/domain/QueryShapeTest.java`

*2 bài · 47 dòng*

Những lần chạy nào được coi là cùng một câu.

- OPS-9: bỏ giá trị, giữ nhãn và tên thuộc tính, nên câu chỉ khác giá trị thì chung một dạng
- OPS-9: câu dài nhất, ngoặc và nháy không đóng cũng rút gọn được ngay

### `query/gremlin/GremlinTest.java`

*10 bài · 555 dòng*

Phần lớn kiểm thử ở đây chạy cùng một câu trên TinkerGraph, bản mẫu của TinkerPop, rồi đòi hai bên giống nhau.

- Câu đọc cho kết quả giống TinkerGraph
- Câu ghi để lại đồ thị giống TinkerGraph
- QRY-3: không đọc được file, không gọi được mã Java, và không tắt được phần kiểm tra
- QRY-5: điều kiện có chỉ mục thì chỉ đọc những đỉnh khớp, đếm theo loại thì không đọc đỉnh nào
- call('search', …) tìm theo từ bằng chỉ mục SEARCH, không cần gõ dấu, rồi đi tiếp như mọi bước khác
- QRY-11: profile() cho biết từng bước đưa ra bao nhiêu và mất bao lâu, cùng dạng với PROFILE của Cypher
- Tham số trong câu Gremlin
- QRY-7: câu sai thì báo lỗi đọc hiểu được, có vị trí
- Câu vừa quét vừa ghi thì không quét lại thứ nó vừa ghi, và ghi đủ dù kết quả bị cắt
- Ngày giờ, UUID, số thực và thuộc tính nhiều giá trị so sánh đúng kiểu

### `query/RandomPermissionTest.java`

*2 bài · 312 dòng*

Người chỉ được xem vài loại, hỏi trên đồ thị đầy đủ, phải nhận đúng câu trả lời như khi hỏi trên một đồ thị khác chỉ có những loại đó.

- AUT-9: hỏi trên đồ thị đầy đủ với quyền hẹp giống hệt hỏi trên đồ thị chỉ có phần được xem
- AUT-18: thuộc tính bị giấu thì câu trả lời giống hệt khi hỏi trên đồ thị không hề có thuộc tính đó, tìm qua chỉ mục cũng vậy

### `query/ReadOnlyTest.java`

*10 bài · 307 dòng*

Chạy câu mà mình không tin người viết: AI, hoặc trợ lý bên ngoài.

- AI-2: câu đọc vẫn chạy, kể cả khi tên loại hay chữ cần tìm trùng với tên lệnh ghi
- AI viết ngược mũi tên thì máy chủ tự xoay lại, vì chiều của cạnh đã ghi rõ trong schema
- AI viết người gọi người, trong khi số máy mới gọi số máy và mỗi số có một chủ, thì máy chủ thêm đoạn đường còn thiếu
- Câu đúng luật Cypher nhưng chắc chắn không ra gì, như hỏi thuộc tính của loại khác, thì báo để AI viết lại
- Câu còn có thể ra kết quả thì không bị báo nhầm
- Câu Gremlin của AI cũng được soát theo schema trước khi chạy
- Câu Gremlin còn có thể ra kết quả thì không bị báo nhầm
- Xem câu mà không chạy: câu viết sai hoặc nói tới loại chưa khai báo thì báo lỗi

### `query/web/ExploreTest.java`

*8 bài · 269 dòng*

- Xem trước đồ thị nhỏ thì thấy hết, kể cả đỉnh không có cạnh; đồ thị trống cũng trả về hình trống
- QRY-2: đồ thị lớn thì hình bị cắt ở giới hạn, có báo là bị cắt, và cạnh nào cũng đủ hai đầu
- Mở rộng một đỉnh: theo mọi loại, theo một loại, theo chiều, theo điều kiện của cạnh
- QRY-13: xem một đỉnh thì loại quan hệ nào cũng có mặt và được đếm đúng, dù một loại có hàng trăm cạnh
- Mở rộng sai đỉnh, sai loại hoặc sai điều kiện thì báo lỗi
- Tìm tên một người thì không ra những người mà thuật toán xếp cùng nhóm với người đó
- Tìm đỉnh bằng chữ: không cần dấu, gõ dở cũng ra, khớp trọn từ đứng trước, và tìm được cả theo số
- Chưa gõ gì thì lật từng trang tới hết, không sót và không lặp

### `query/web/QueryApiTest.java`

*5 bài · 271 dòng*

Trang phân tích gửi gì thì ở đây gửi đúng như vậy.

- Chạy Gremlin và Cypher ngay: ba dạng kết quả, câu sai trả 400 kèm lý do, và lần nào cũng vào lịch sử
- QRY-11: xem trước cách chạy thì không chạy câu và không vào lịch sử; đo từng bước thì chạy thật
- QRY-6: chạy ở nền: có tác vụ, xem được kết quả, lịch sử theo kịp trạng thái, hủy được
- QRY-8: lịch sử chỉ giữ 500 lần gần nhất của mỗi người, và mất cùng với đồ thị
- QRY-8: câu hay dùng: lưu, tìm, sắp xếp, sửa, xóa; tên không trùng; người khác không thấy

## Miền `schema`

### `schema/domain/SchemaDraftTest.java`

*21 bài · 531 dòng*

Các luật SCH không cần SQL.

- SCH-1: tên tiếng Việt được, ký tự lạ thì không
- SCH-2: thuộc tính đã tạo thì không đổi được kiểu và số lượng giá trị
- SCH-3: không xóa được thuộc tính đang dùng, kể cả khi loại dùng nó đang được dọn
- SCH-4: khóa chính phải có, bắt buộc, một giá trị, không phải BLOB
- SCH-5: thuộc tính thêm sau phải cho phép trống
- SCH-6: loại cạnh cần đủ hai đầu; loại cha thì không có gì cả
- SCH-7: nối nhiều lần thì phải có khóa sắp xếp
- SCH-8: không xóa được loại đang có loại khác dùng
- SCH-9: chỉ mục phải hợp với thuộc tính
- Vòng đời chỉ mục: dựng cho loại đã có, dùng ngay cho loại mới, dựng lại khi lỗi
- Số hiệu không được cấp lại sau khi xóa
- SCH-17: số hiệu sắp cấp mà đã có chủ thì từ chối, không ghi đè lên khai báo đang có
- SCH-12: thời hạn sống không âm, mốc tính là thuộc tính ngày
- SCH-13: thuộc tính, loại và chỉ mục mang được thông tin tự đặt; giá trị mặc định phải đúng kiểu
- SCH-14: cách gộp phải hợp với kiểu của thuộc tính
- SCH-15: thuộc tính bắt buộc đổi được thành để trống được, trừ thuộc tính tạo nên ID; thời hạn đổi được
- SCH-16: chỉ mục thừa thì bị từ chối; chỉ mục mới làm được việc của chỉ mục cũ thì chỉ mục cũ tự bỏ
- Thêm chỉ mục mà chưa dựng thì phải dựng lại mới dùng được, trừ khi loại đó chưa có gì
- Xuất câu lệnh rồi chạy lại trên schema trống thì được đúng schema cũ
- SCH-19: câu lệnh sửa và xóa: append() thêm vào thứ đang có, eliminate() bỏ thông tin tự đặt, remove() xóa hẳn
- Câu lệnh sai thì báo đúng dòng, và không chạy được mã nào khác

### `schema/model/ValuesTest.java`

*4 bài · 90 dòng*

ELE-1: đổi giá trị giữa JSON và Java.

- Số: nhận số và chữ gồm số, không cắt phần lẻ, không cho vượt khoảng
- Ngày: có hoặc không có giờ, ngày không có thật thì từ chối
- Các kiểu còn lại
- Danh sách, tập hợp và giá trị trống

## Miền `shared`

### `shared/runtime/LogTraceTest.java`

*3 bài · 52 dòng*

- Xong một việc thì dấu trở về như trước, kể cả khi việc lồng trong việc
- Sang luồng khác thì mang dấu theo, xong việc thì luồng đó không còn dấu
- CHU-19: câu báo lỗi cho người dùng có mã để tìm trong nhật ký

### `shared/text/NamesTest.java`

*4 bài · 68 dòng*

- Gõ không dấu thì tìm bất kể dấu, gõ có dấu thì tìm đúng dấu, hoa thường như nhau
- Gõ sai tên thì gợi ý tên gần giống nhất, không có tên nào giống thì thôi
- Tra ngược từ chữ trong dữ liệu: phải khớp trọn tên, gõ có dấu thì đúng dấu, gõ không dấu thì dấu nào cũng được
- Chữ có dấu viết kiểu tách rời (như máy Mac) vẫn tìm ra

### `shared/security/SecretsTest.java`

*2 bài · 44 dòng*

- Mỗi lần khóa ra một chữ khác nhau, mở ra vẫn đúng, và đọc được cả bí mật khóa từ bản trước
- Chưa có khóa thì tự sinh một lần rồi cất vào file; khóa khác thì không mở được

### `shared/text/WordTokenizerTest.java`

*1 bài · 16 dòng*

- Tìm chữ không phân biệt hoa thường, dấu và cách gõ dấu

### `shared/runtime/WriteBehindTest.java`

*8 bài · 152 dòng*

- Dòng nào rồi cũng được ghi, đúng thứ tự, không cần ai gọi
- Gọi flush xong là thấy mọi dòng đã thêm trước đó, kể cả khi đang có lô khác ghi dở
- Trong lúc ghi lô này thì các dòng mới dồn vào lô sau, nên số lần ghi ít hơn số dòng
- Một dòng hỏng chỉ mất đúng dòng đó, các dòng cùng lô vẫn được ghi và không bị ghi hai lần
- Cơ sở dữ liệu không trả lời thì bỏ cả lô sau một lần chờ, và lần sau vẫn ghi tiếp được
- Quá nhiều dòng chờ thì người gửi phải ghi giúp, không dòng nào bị bỏ
- Bỏ dòng đang chờ mà không phải đợi lô đang ghi dở, nên người đang giữ khóa trong SQL không bị kẹt
- Đóng rồi mà vẫn còn dòng tới muộn thì ghi thẳng

## Miền `store`

### `store/bytes/BytesTest.java`

*4 bài · 84 dòng*

Thứ tự của các byte phải đúng bằng thứ tự của giá trị. Kho RocksDB xếp khóa theo byte, nên chỉ cần sai một chỗ là câu "tuổi lớn hơn 30" ra thiếu kết quả mà không báo lỗi gì.

### `store/engine/GraphStoreTest.java`

*13 bài · 320 dòng*

- QRY-14: cắt một đoạn khóa thành nhiều khúc rồi nối lại thì được đúng đoạn đó, và các khúc nặng gần bằng nhau
- QRY-14: một dòng rất nặng nằm một mình thì không cắt được nữa, và việc cắt phải dừng

### `store/engine/ReplicaTest.java`

*6 bài · 323 dòng*

Máy chính ghi qua nhật ký chung, máy phụ làm theo. Ở đây nhật ký chỉ là một danh sách trong bộ nhớ.

- OPS-5: nhiều luồng cùng ghi, chia phần, đụng khóa nhau; máy phụ làm theo thì giống hệt, làm theo lần nữa cũng không khác
- OPS-5: tạo, chép, nhận kho dựng sẵn và xóa kho thì máy phụ cũng có đúng những kho đó
- OPS-5: kho đã bỏ chỉ được dọn khi phần nhật ký đó không còn cần, và đọc lại nhật ký thì không coi là thiếu dữ liệu
- OPS-5: máy thiếu kho thì phát hiện ra, chép trọn bộ từ máy khác rồi theo tiếp được; chép đứt giữa chừng thì làm nốt
- OPS-5: hết làm máy chính thì giao dịch đang mở dừng ngay ở thao tác kế tiếp và không để lại gì
- OPS-5: không biết đã ghi hay chưa thì báo lỗi chứ không tự ghi lại; nhật ký có thay đổi đó thì vẫn làm theo được

### `store/session/TogetherTest.java`

*6 bài · 251 dòng*

Một giao dịch được chia cho nhiều luồng ghi.

- CHU-10: các phần được chốt cùng nhau và trả kết quả theo đúng thứ tự
- CHU-10: một phần hỏng, hoặc giao dịch chính hỏng, thì không phần nào còn lại và không khóa nào bị giữ
- CHU-10: hai phần sửa cùng một khóa thì cả giao dịch được chạy lại
- CHU-10: máy tắt sau khi giao dịch chính đã chốt thì mở lại vẫn đủ mọi phần
- CHU-10: bản chép lúc giao dịch chưa chốt thì không có phần nào
- CHU-10: giết tiến trình ở lúc bất kỳ thì mọi phần vẫn khớp nhau

## Miền `task`

### `task/application/TaskTest.java`

*4 bài · 239 dòng*

- TSK-1, TSK-2, TSK-4, TSK-5, TSK-6: chỉ chạy sau khi giao dịch xong, tối đa 4 việc cùng lúc, hủy được
- Việc bị lỗi: lỗi nghiệp vụ hiện nguyên câu, lỗi khác không lộ chi tiết
- TSK-3: ứng dụng tạm dừng rồi chạy tiếp thì việc trong hàng đợi vẫn được làm
- TSK-3: máy chủ sập ba lần khi đang chạy cùng một việc thì việc đó không được chạy lại nữa; tắt đúng cách thì không tính

## Miền `web`

### `web/config/RequestTraceTest.java`

*2 bài · 35 dòng*

- CHU-19: câu trả lời nào cũng có mã, để tìm lại trong nhật ký
- Bên gọi đặt mã thì dùng mã đó, trừ mã có thể làm rối nhật ký

## Tài nguyên cho kiểm thử

| File | Để làm gì |
|---|---|
| `resources/application-test.properties` | Cài đặt khi thử: H2 trong bộ nhớ, thư mục tạm trong `target`, không chờ đĩa ghi xong. Đặt biến `GRAPH_TEST_DB_URL` thì chạy cùng những bài đó trên PostgreSQL |
| `resources/ui/` | Một giao diện tí hon, để thử việc máy chủ gửi file giao diện mà không cần dựng giao diện thật |

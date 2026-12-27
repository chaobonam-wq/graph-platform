# Thiết kế: nguồn gốc và lịch sử



Ngày 26/12/2026. **Bản để duyệt, chưa có dòng mã nào.** Đây là bước 1 của hướng "đồ thị có bằng chứng và trí nhớ".

Đọc mục 1 đến 3 là đủ hiểu ý. Mục 4 trở đi dành cho người sẽ viết mã. Ba điều cần bạn chọn nằm ở [mục 13](#13-ba-điều-cần-bạn-chọn).

## 1. Đang thiếu gì

Đồ thị bây giờ chỉ nhớ **giá trị cuối cùng**. Lấy một người tên Bình, dữ liệu đến từ file `nhan-su.xlsx`:

| Việc xảy ra | Bây giờ | Đúng ra phải |
|---|---|---|
| Lan sửa tay tuổi của Bình từ 30 thành 31, tuần sau có người nhập lại file cũ | Tuổi quay về 30. Công sửa của Lan mất, không ai được báo | Vẫn là 31, vì file không nói gì mới |
| File mới ghi Bình chuyển từ công ty A sang công ty B | Bình có **hai** mũi tên "làm tại": tới A và tới B | Mũi tên tới A được đóng lại, chỉ còn B |
| Có người hỏi "ai bảo Bình làm ở B?" | Không trả lời được | File nào, dòng mấy, ai nhập, hôm nào |
| Có người hỏi "tháng 4 Bình làm ở đâu?" | Không trả lời được | Công ty A |

Bốn dòng này cùng một nguyên nhân: **khi ghi giá trị mới, máy vứt luôn chuyện ai nói và giá trị cũ là gì.**

## 2. Ý chính: giữ lời khai của từng nguồn

Hãy nghĩ tới một điều tra viên. Người đó không ghi "Bình 31 tuổi". Người đó ghi "**theo file nhân sự**, Bình 30 tuổi" và "**theo Lan**, Bình 31 tuổi". Hai lời khai nằm riêng. Kết luận được rút ra từ các lời khai.

Đồ thị sẽ làm như vậy:

- **Bản khai**: một nguồn nói gì về một đỉnh hoặc một cạnh, từ lúc nào đến lúc nào. Không nguồn nào ghi đè được bản khai của nguồn khác.
- **Đỉnh và cạnh đang thấy**: kết luận rút ra từ các bản khai còn hiệu lực. Phần này lưu y như bây giờ, nên câu hỏi về hiện tại vẫn đọc đúng chỗ cũ.

```text
  file nhan-su.xlsx ──► bản khai 1: tỉnh Huế, tuổi 30 ─┐
                                                        ├──► Bình: tỉnh Huế, tuổi 31
  Lan sửa tay ────────► bản khai 2: tuổi 31 ───────────┘
```

Quy tắc rút ra kết luận chỉ có một: **với mỗi thuộc tính, ai nói sau thì thắng.** "Nói sau" tính từ lúc nguồn đó bắt đầu nói giá trị ấy, không tính từ lúc file được nhập lại.

## 3. Đi hết một ví dụ

| Ngày | Chuyện gì | Máy ghi | Kết luận về Bình |
|---|---|---|---|
| 01/03 | Nhập `nhan-su.xlsx`, dòng 3: Bình, Huế, 30 tuổi, công ty A | Bản khai của file: tỉnh Huế, tuổi 30. Bản khai của file: Bình làm tại A | Huế, 30, làm tại A |
| 10/03 | Lan sửa tay tuổi thành 31 | Bản khai của Lan: tuổi 31 | Huế, **31**, làm tại A |
| 01/04 | Nhập lại đúng file cũ | File vẫn nói 30 **từ 01/03**, không có gì mới. Chỉ đánh dấu "lần này vẫn thấy" | Huế, **31**, làm tại A |
| 01/05 | File mới: dòng 3 ghi công ty B, tuổi vẫn 30 | Bản khai mới: làm tại B, từ 01/05. Mũi tên tới A không còn trong file: máy báo, bạn đồng ý thì đóng ở 01/05 | Huế, 31, **làm tại B** |

Giờ bốn câu ở mục 1 trả lời được hết:

- *Bình bao nhiêu tuổi?* 31, theo Lan, từ 10/03. File nhân sự nói khác: 30.
- *Ai bảo Bình làm ở B?* `nhan-su.xlsx`, dòng 3, lần nhập 01/05.
- *Tháng 4 Bình làm ở đâu?* Công ty A.
- *Nhập lại file có mất công sửa tay không?* Không.

## 4. Các luật

| Mã | Luật |
|---|---|
| HIS-1 | Mỗi lần ghi phải biết **nguồn**: việc nhập nào, người nào, hay đề xuất AI nào. Không nói rõ thì lấy tài khoản đang đăng nhập |
| HIS-2 | Một nguồn chỉ sửa được bản khai của chính nó |
| HIS-3 | Mỗi thuộc tính lấy giá trị của nguồn nói sau cùng. Các nguồn nói khác nhau thì kết luận vẫn có, và người xem được báo là có khác nhau |
| HIS-4 | Đỉnh, cạnh còn sống khi còn ít nhất một bản khai hiệu lực. Hết bản khai thì **đóng lại**, không xóa |
| HIS-5 | Nhập xong **trọn vẹn** một nguồn mà có mục lần này không thấy, máy đếm và báo. Đóng, giữ, hay hỏi là do người dùng chọn, việc nhập nhớ lựa chọn đó |
| HIS-6 | Không bao giờ tự đóng khi: chỉ đọc phần mới, đang chạy suốt từ Kafka, chạy chưa hết, hoặc có dòng hỏng. Lúc đó "không thấy" không có nghĩa là "không còn" |
| HIS-7 | Đóng một đỉnh thì đóng luôn các cạnh của nó. Còn cạnh nào được nguồn khác khai thì chưa đóng đỉnh, đưa ra cho người xem |
| HIS-8 | **Xóa** thường là đóng lại, xem được quá khứ. **Xóa hẳn** là việc riêng, cần quyền quản lý đồ thị, và không để lại gì (mục 9) |
| HIS-9 | Ai không được xem một thuộc tính thì cũng không thấy nó trong bản khai và trong lịch sử |
| HIS-10 | Bật, tắt theo từng đồ thị, kèm số ngày giữ quá khứ. Tắt thì đồ thị chạy đúng như bây giờ, không tốn thêm gì |

Luật HIS-5 theo đúng nguyên tắc đã thống nhất ở phần nhập: **máy nói điều đếm được, người quyết định, lần sau nhớ.**

## 5. Lưu xuống RocksDB

Chín bảng hiện có giữ nguyên, thêm bốn bảng:

| Bảng | Khóa | Nội dung | Để làm gì |
|---|---|---|---|
| `CLAIM` | đỉnh hay cạnh, khóa chính của nó, số nguồn, **lúc bắt đầu viết ngược** | đến lúc nào, chỗ trong nguồn, câu trích, từng thuộc tính kèm "nói từ lúc nào" | Bản khai |
| `SEEN` | số nguồn, đỉnh hay cạnh, khóa chính | lần chạy cuối cùng còn thấy | Tìm nhanh "mục nào lần này không thấy" |
| `PAST` | loại và khóa chính; hoặc đỉnh đích và khóa chính | lúc đóng | Tìm những gì đã đóng, để quay về quá khứ |
| `ORIGIN` | số nguồn; hoặc số nguồn và số lần | tên nguồn; ai chạy, lúc nào, file nào, mã SHA-256 của file | Dịch con số thành tên cho người đọc |

Ví dụ ở mục 3, sau ngày 01/05 (`1:NG02` là Bình, `2:A` và `2:B` là hai công ty, nguồn 1 là file, nguồn 2 là Lan):

```text
CLAIM
  đỉnh | 1:NG02               | 1 | 01/03  →  còn hiệu lực, dòng 3, tỉnh=Huế (từ 01/03), tuổi=30 (từ 01/03)
  đỉnh | 1:NG02               | 2 | 10/03  →  còn hiệu lực, tuổi=31 (từ 10/03)
  cạnh | 1:NG02 làm_tại 2:A   | 1 | 01/03  →  đến 01/05, dòng 3
  cạnh | 1:NG02 làm_tại 2:B   | 1 | 01/05  →  còn hiệu lực, dòng 3
SEEN
  1 | đỉnh | 1:NG02               →  lần 3
  1 | cạnh | 1:NG02 làm_tại 2:B   →  lần 3
PAST
  loại làm_tại | 1:NG02 làm_tại 2:A       →  01/05
  tới 2:A      | 1:NG02 làm_tại 2:A       →  01/05
ORIGIN
  1      →  việc nhập "nhan-su.xlsx"
  1 | 3  →  01/05 08:00, Minh bấm chạy, SHA-256 9f2c…
  2      →  tài khoản lan
```

**Vì sao thời gian viết ngược?** RocksDB xếp khóa tăng dần. Viết ngược thì bản mới nhất đứng đầu, nên lấy bản đang hiệu lực là nhảy thẳng tới một chỗ. Hỏi "ngày 15/04" cũng vậy: nhảy tới đúng khóa của ngày đó, bản đầu tiên gặp là bản đúng. Không phải đọc qua cả lịch sử.

**Vì sao khóa của cạnh dùng lại khóa của bảng `OUT`?** Khóa đó bắt đầu bằng đỉnh nguồn, nên mọi cạnh **từng có** của Bình nằm liền nhau trong `CLAIM`. Đi ngược mũi tên thì dùng `PAST`.

**Kho đang có thì sao?** `StoreEngine` đã bật `setCreateMissingColumnFamilies(true)`: mở kho cũ là RocksDB tự thêm bảng trống, không phải chuyển đổi. Mặt trái: đã mở bằng bản mới thì bản cũ không mở lại được, nên phải sao lưu trước khi nâng cấp.

**Bật lịch sử cho đồ thị đã có dữ liệu thì sao?** Đỉnh, cạnh cũ không có bản khai. Máy coi chúng là lời của nguồn số 0, tên hiện ra là "có từ trước khi bật lịch sử". Không bịa ra nguồn cho chúng.

## 6. Ghi chạy thế nào

Trong mã, mọi thay đổi của đỉnh và cạnh đều đi qua đúng một hàm: `ElementRowWriter.replace(cũ, mới)`. Hàm này giữ nguyên. Việc mới chen vào **ngay trước** nó:

```text
RowWriter (một dòng của file)
   │  nói: nguồn 1, lần 3, "dòng 3"
   ▼
VertexWriter / EdgeWriter        kiểm tra quyền, kiểu dữ liệu, giữ khóa của đỉnh   (như cũ)
   ▼
ClaimWriter          (mới)       1. đọc bản khai đang hiệu lực của đỉnh này
                                 2. nguồn này nói y như trước?  chỉ ghi SEEN
                                    nói khác?                   đóng bản cũ, ghi bản mới
                                 3. ClaimMerger rút ra kết luận
   ▼
ElementRowWriter.replace         đổi VERTEX, OUT, IN, LABEL, INDEX, EXPIRY          (như cũ)
```

Tất cả nằm trong **một giao dịch** như bây giờ. Mất điện giữa chừng thì không có chuyện kết luận đã đổi mà bản khai chưa ghi.

Đỉnh chưa từng có thì bỏ qua bước 1, vì không có gì để đọc.

Ai cung cấp nguồn:

| Đường ghi | Nguồn | Chỗ trong nguồn |
|---|---|---|
| Nhập file, cơ sở dữ liệu, Kafka | việc nhập | `Row.place()`, đã có sẵn |
| Duyệt đề xuất của AI | tài liệu | câu trích `quote`, kèm người duyệt. Đang có ở SQL, giờ đi theo tới tận đỉnh |
| Sửa trên màn hình, Cypher, Gremlin, API | tài khoản | không có |
| Đọc file đồ thị JSON | tên file | không có |

Kết quả thuật toán (bảng `OLAP`) không có bản khai. Đó là số máy tính ra, chạy lại là có, và đã có lịch sử chạy riêng.

## 7. Quay về quá khứ

Người gọi thêm một thời điểm, phần đọc đổi như sau:

| Cần | Hôm nay | Ở thời điểm T |
|---|---|---|
| Một đỉnh | `VERTEX` | Với mỗi nguồn, nhảy tới bản khai của T trong `CLAIM`, rồi rút ra kết luận |
| Cạnh đi ra | `OUT` | Đọc đoạn cạnh của đỉnh đó trong `CLAIM`, giữ những bản hiệu lực ở T |
| Cạnh đi vào | `IN` | `IN` cộng với `PAST`, rồi kiểm lại từng cạnh như trên |
| Mọi đỉnh của một loại | `LABEL` | `LABEL` cộng với `PAST`, rồi kiểm lại |
| Tìm theo điều kiện có chỉ mục | `INDEX` | **Không dùng được chỉ mục**, vì chỉ mục chỉ có giá trị hôm nay. Phải đọc cả loại, có giới hạn, và nói rõ cho người hỏi |

Bước 1 mở quá khứ cho: hồ sơ, bản đồ quan hệ, và câu Cypher chỉ đọc. Thuật toán vẫn chạy trên hiện tại.

### Hai loại thời gian

- **Lúc hệ thống biết**: máy tự ghi. Mọi thứ ở trên nói về loại này.
- **Lúc đúng ngoài đời**: Bình thật ra chuyển việc từ 20/04, tới 01/05 file mới ghi. Máy không tự biết được. Nguồn có cột "từ ngày", "đến ngày" thì người dùng **chỉ ra hai cột đó** cho loại quan hệ, và màn hình có thêm lựa chọn "theo ngày trong dữ liệu".

Máy không tự đoán cột nào là ngày bắt đầu. Không ai chỉ ra thì hồ sơ chỉ ghi "thấy từ lần nhập 01/05", không ghi "làm từ 01/05".

## 8. Người dùng thấy gì

1. **Hồ sơ.** Cạnh mỗi giá trị có dòng nhỏ: "theo nhan-su.xlsx, dòng 3". Bấm vào ra bảng *Vì sao có điều này*: các nguồn, từng nguồn nói gì, từ lúc nào. Các nguồn nói khác nhau thì có dấu nhắc.
2. **Dòng thời gian.** Thêm các lần đổi: "10/03 Lan sửa tuổi 30 thành 31".
3. **Bản đồ quan hệ.** Thêm ô "Xem lúc", chọn ngày thì hình trở về ngày đó.
4. **Kết quả nhập.** "37 quan hệ không còn trong file lần này", bấm xem danh sách, rồi **Đóng cả 37** hoặc **Giữ lại**.
5. **Cài đặt đồ thị.** Bật, tắt, giữ bao nhiêu ngày.

API mới (`{g}` là địa chỉ của đồ thị):

| Địa chỉ | Việc | Quyền |
|---|---|---|
| `GET {g}/evidence?kind=&id=` | Các bản khai của một đỉnh hoặc cạnh | đọc đồ thị |
| `GET {g}/history?kind=&id=` | Các lần đổi, mới trước cũ sau, có phân trang | đọc đồ thị |
| `GET {g}/surroundings?…&at=` | Hồ sơ và quan hệ ở một thời điểm. Địa chỉ đã có, thêm `at` | đọc đồ thị |
| `POST {g}/cypher` thêm `at` | Câu đọc ở một thời điểm. Câu ghi có `at` thì bị từ chối | chạy truy vấn |
| `GET {g}/imports/{id}/missing` | Những mục lần chạy vừa rồi không thấy | ghi đồ thị |
| `POST {g}/imports/{id}/missing/close` | Đóng những mục đó | ghi đồ thị |
| `POST {g}/erasures` | Xóa hẳn một đỉnh | quản lý đồ thị |
| `PUT {g}/history-settings` | Bật, tắt, số ngày giữ | quản lý đồ thị |

## 9. Xóa hẳn dữ liệu cá nhân

Nhớ mọi thứ thì phải có cách **quên thật**. Xóa hẳn một người gồm:

1. Đỉnh, mọi cạnh, mọi dòng chỉ mục.
2. Mọi bản khai cũ và mới trong `CLAIM`, dòng trong `SEEN` và `PAST`, kể cả của những cạnh đã đóng từ lâu.
3. Thay đổi đang chờ gửi ra Kafka trong `CHANGE`.
4. Đề xuất AI đã duyệt có nhắc tới đỉnh đó, trong PostgreSQL.
5. Yêu cầu RocksDB nén lại đoạn khóa vừa xóa. Không làm bước này thì dữ liệu cũ còn nằm trên đĩa tới lần nén tự nhiên.

Ba chỗ **không** với tới được, màn hình phải nói rõ trước khi bấm:

- File gốc đã tải lên. Phải xóa nguồn hoặc thay file, nếu không lần nhập sau người đó quay lại.
- Các bản sao lưu cũ. Chúng hết hạn theo lịch giữ bản sao lưu.
- Những hệ thống đã nhận tin qua Kafka.

Nhật ký kiểm toán ghi "đã xóa hẳn một đỉnh loại người", kèm ai làm và lúc nào, **không** ghi tên hay mã của người bị xóa.

## 10. Cái giá, và cách đo

Đếm được ngay từ thiết kế, số dòng ghi cho mỗi mục khi nhập (chưa kể chỉ mục):

| | Bây giờ | Có lịch sử |
|---|---|---|
| Đỉnh mới | 2 (`VERTEX`, `LABEL`) | 4 (thêm `CLAIM`, `SEEN`) |
| Cạnh mới | 3 (`OUT`, `IN`, `LABEL`) | 5 (thêm `CLAIM`, `SEEN`) |
| Nhập lại, không có gì đổi | 0 | 1 (`SEEN`) |
| Hỏi về hiện tại | | không đọc bảng nào mới |

Đếm dòng chưa phải là đo. Tốn thêm bao nhiêu giây và bao nhiêu đĩa thì **chưa biết**, nên việc đầu tiên sau khi được duyệt là làm đúng phần ghi rồi đo:

- Dữ liệu: `con-nguoi-360.xlsx`, 36.509 dòng. Mỗi trường hợp chạy 5 lần, tắt và bật lịch sử.
- Đo: thời gian nhập lần đầu, thời gian nhập lại, dung lượng sau khi nén, thời gian của ba câu hỏi về hiện tại.
- Ngưỡng mình đề nghị: hỏi hiện tại chậm thêm không quá 5%, nhập không quá 1,5 lần, đĩa không quá 2 lần. **Vượt ngưỡng thì dừng lại báo bạn**, không làm tiếp.

Con số tham khảo của nơi khác: AeonG, một nghiên cứu cũng để hiện tại và quá khứ ở hai chỗ trên RocksDB, báo chậm đi 9,74% so với bản không có thời gian. Máy khác, dữ liệu khác, nên chỉ để biết cỡ.

**Không nên bật** cho đồ thị nhận số đếm liên tục từ Kafka: mỗi lần cộng 1 là một bản khai mới.

## 11. Đổi những chỗ nào trong mã

```text
store/model/Table.java                  thêm CLAIM, SEEN, PAST, ORIGIN ở cuối danh sách
graphdata/model/Origin.java       nguồn là ai: việc nhập, tài khoản, tài liệu
graphdata/api/GraphDataService    thêm write(đồ thị, nguồn, việc)
graphdata/history/  (mới)
    Claim, ClaimCodec             bản khai và cách viết nó thành byte
    ClaimWriter, ClaimMerger      ghi bản khai, rút ra kết luận
    OriginBook                    cấp số cho nguồn, dịch số thành tên
    PastReader                    đọc ở một thời điểm
    MissingItems                  tìm và đóng những mục không còn thấy
    HistorySweeper                bỏ quá khứ quá hạn giữ
    Eraser                        xóa hẳn
    HistoryController             các địa chỉ ở mục 8
ingest/load/Importer, RowWriter   nói nguồn và chỗ của từng dòng; báo số mục không thấy khi chạy xong
ai/extract/…/ProposalWriter       nói tài liệu, câu trích, người duyệt
graphdata/maintenance/…Cleanup    bỏ một loại thì bỏ cả bản khai của loại đó
db/migration/V15                  graph: bật lịch sử, số ngày giữ; import_job: làm gì khi không thấy
```

`ClaimMerger` là Java thuần, không đụng RocksDB, nên kiểm thử được từng luật chỉ bằng dữ liệu trong bộ nhớ.

Sao lưu, khôi phục và nhân bản chép cả thư mục RocksDB nên có luôn bốn bảng mới. Nhiều máy chủ cũng vậy: nhật ký chung mang nguyên gói ghi của RocksDB. Nhưng **mọi máy phải nâng cấp trước khi bật**, vì máy bản cũ không biết bảng mới.

Xuất đồ thị ra JSON chỉ có hiện tại, không kèm lịch sử.

## 12. Thứ tự làm

| Đợt | Làm gì | Xong khi |
|---|---|---|
| 1 | Bốn bảng, bản khai khi nhập file, `GET evidence`, rồi **đo** | Có số đo so với ngưỡng ở mục 10 |
| 2 | Báo và đóng những mục không còn trong nguồn, kèm màn hình kết quả nhập | Đổi công ty của Bình rồi nhập lại: chỉ còn một mũi tên |
| 3 | Sửa tay, Cypher, AI có nguồn; *Vì sao có điều này* trên hồ sơ | Nhập lại file không làm mất sửa tay |
| 4 | Đọc quá khứ: lịch sử, "Xem lúc", Cypher có `at` | Hỏi tháng 4 ra công ty A |
| 5 | Xóa hẳn, hạn giữ, tài liệu | Quét cả thư mục RocksDB không còn thấy chữ của người đã xóa |

Kiểm thử chính, ngoài các luật ở mục 4: ghi một chuỗi thao tác ngẫu nhiên, chụp lại đồ thị sau mỗi bước, rồi hỏi "đồ thị ở bước k" và so với bản chụp. Cách này bắt được lỗi mà ví dụ viết tay không nghĩ tới.

## 13. Ba điều cần bạn chọn

| | Câu hỏi | Mình chọn sẵn | Vì sao |
|---|---|---|---|
| 1 | Mục không còn trong file thì làm gì, nếu chưa ai chọn? | **Hỏi** | Tải nhầm file thiếu một nửa mà tự đóng thì mất nửa đồ thị |
| 2 | Sửa tay rồi, sau đó file đổi sang một giá trị **mới hẳn**, ai thắng? | **File**, vì nói sau | Người sửa tay được báo là có khác nhau. Chọn "sửa tay luôn thắng" thì dữ liệu dễ cũ mãi |
| 3 | Đồ thị mới tạo có bật sẵn lịch sử không? | **Có**, nếu số đo ở đợt 1 đạt ngưỡng | Đây là điểm khác biệt chính. Đồ thị đang có thì giữ tắt, tự bật khi muốn |

## 14. Không làm ở bước này

- Nhận ra hai đỉnh là cùng một người. Đó là bước 2. Bản khai để riêng theo nguồn chính là nền của nó: gộp sai thì tách ra được, vì lời của từng nguồn còn nguyên.
- Chấm điểm tin cậy cho nguồn. Bước này chỉ có "nói sau thì thắng".
- Thuật toán chạy trên quá khứ, chỉ mục cho quá khứ.
- Lịch sử của **cấu trúc**: bỏ một thuộc tính thì các bản khai cũ của nó cũng không đọc được nữa.

## 15. Khi trình bày

| Trong tài liệu này | Tên chính thức |
|---|---|
| Nguồn gốc | **Data provenance**. Cách chia "nguồn, việc, người làm" theo mô hình W3C PROV |
| Bản khai của từng nguồn | **Claim** (assertion). Kết luận là một *materialized view* của các claim |
| Giữ hiện tại riêng, quá khứ riêng | **Temporal property graph** với *current store* và *history store* |
| Lúc hệ thống biết, lúc đúng ngoài đời | **Transaction time** và **valid time**. Có cả hai là **bitemporal** |
| Xem đồ thị ở một ngày | **As-of query**, còn gọi là *time travel* |
| Xóa hẳn | **Right to erasure** |

Người nghe hay hỏi "có phải Event Sourcing không?". Không. Event Sourcing dựng hiện tại bằng cách chạy lại mọi sự kiện. Ở đây hiện tại được lưu sẵn, quá khứ chỉ mở ra khi có người hỏi.

**Khác gì những sản phẩm đang có?** Theo nhóm viết AeonG, Neo4j, Memgraph, ArangoDB và Dgraph chỉ giữ trạng thái mới nhất. Graphiti giữ thời hạn và nguồn của từng điều, nhưng làm bộ nhớ cho trợ lý AI và chạy trên một cơ sở dữ liệu khác. Phần này đặt cả hai vào ngay trong lõi lưu trữ, gắn với việc nhập từ bảng và có người duyệt.

Nguồn đọc thêm:

- [AeonG: An Efficient Built-in Temporal Support in Graph Databases](https://arxiv.org/abs/2304.12212)
- [Graphiti, mã nguồn trên GitHub](https://github.com/getzep/graphiti)
- [PROV-DM: The PROV Data Model, W3C](https://www.w3.org/TR/prov-dm/)

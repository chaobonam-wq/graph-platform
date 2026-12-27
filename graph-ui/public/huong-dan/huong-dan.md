# Hướng dẫn theo từng chức năng

**Lần đầu dùng?** Hãy đi trang [Làm theo từ đầu đến cuối](bat-dau.md) trước: một bộ dữ liệu nhỏ, từ lúc đưa file vào đến lúc hỏi ra. Trang này để tra khi cần một việc cụ thể.

Mỗi mục đi theo từng bước, số trong khung đỏ trên hình là thứ tự bấm. Bấm vào hình để phóng to.

Mọi người, số điện thoại, tài khoản trong hình đều là dữ liệu bịa ra để thử.

**Mới vào thì đọc mục 1 đến mục 6 là đủ dùng.** Các mục sau khi nào cần hãy xem.

## 1. Chương trình này để làm gì

Bảng Excel cho biết *từng dòng* có gì. Chương trình này cho biết các dòng ấy *dính với nhau* ra sao.

Ví dụ có danh sách người, danh sách tài khoản ngân hàng và danh sách chuyển tiền. Nhìn từng bảng thì không thấy gì lạ. Nối lại thành đồ thị thì hỏi được:

- Người này liên quan tới ai, qua việc gì?
- Có khoản tiền nào đi một vòng rồi quay về chỗ cũ không?
- Số điện thoại nào gọi đi nhiều bất thường?

Việc hay làm nhất chỉ có ba bước: **đưa dữ liệu vào**, **tìm một cái tên**, **xem nó nối với những gì**.

## 2. Năm từ cần biết

| Từ | Nghĩa | Ví dụ |
|---|---|---|
| **Đồ thị** | Một bộ dữ liệu riêng, gồm các đối tượng và quan hệ | "Con người 360" |
| **Đỉnh** | Một đối tượng, vẽ bằng hình tròn | Võ Ngọc Loan, số 0100111553, Hà Nội |
| **Cạnh** | Một quan hệ giữa hai đỉnh, vẽ bằng mũi tên | Võ Ngọc Loan *quen biết* Đặng Thành Tú |
| **Thuộc tính** | Thông tin ghi trên đỉnh hoặc cạnh | tuổi: 31, từ năm: 2013 |
| **Cấu trúc** | Đồ thị chứa được những loại đỉnh, loại cạnh nào | loại *người*, *điện thoại*; cạnh *gọi cho* |

Ở trang chủ và trang tìm kiếm, đỉnh được gọi là **đối tượng** và cạnh là **quan hệ** cho dễ đọc. Hai cách gọi là một.

## 3. Mở chương trình và đăng nhập

Người dùng bình thường chỉ cần địa chỉ web, tên đăng nhập và mật khẩu do quản trị viên đưa.

Nếu chính bạn là người chạy chương trình trên máy Windows của mình:

1. Bấm đúp file `chay.cmd`. Lần đầu mất vài phút vì máy phải đóng gói. Báo "Chua thay Java" hoặc "Dang dung Java 21" thì cài JDK 25 rồi làm theo dòng chữ trên màn hình.
2. Máy chủ sẵn sàng thì trình duyệt tự mở `http://127.0.0.1:8090`. Không tự mở thì gõ địa chỉ đó vào trình duyệt.
3. Lần chạy đầu tiên, cửa sổ đen in ra **mật khẩu của `admin` đúng một lần**. Chép lại ngay.
4. Muốn tắt thì đóng cửa sổ đen. Dữ liệu vẫn còn.

![Trang đăng nhập](anh/01-dang-nhap.png)

Gõ tên (1), mật khẩu (2), bấm **Đăng nhập** (3). Gõ sai 5 lần liền thì tên đó bị khóa 1 phút. Quên mật khẩu thì nhờ quản trị viên đặt lại.

Vào rồi bạn thấy trang chủ. Lúc chưa có dữ liệu nó như thế này:

![Trang chủ khi chưa có đồ thị nào](anh/02-trang-chu-trong.png)

- **Trên cùng** là bốn khu việc: **Tra cứu**, **Dữ liệu**, **Phân tích**, **Quản trị**. Khu nào bạn không có quyền thì không hiện.
- **Bên trái** là các trang của khu đang mở, và ô **Đồ thị đang xem**. Tìm kiếm hay hỏi đáp đều nằm trong đồ thị này.
- **Ô tìm ở đầu trang** dùng được ở mọi nơi: bấm phím `/` rồi gõ. Gõ một cái tên thì ra người, gõ một câu hỏi thì chuyển cho AI.
- **Góc phải** có nút đổi tiếng Việt/tiếng Anh, dấu **?** mở bản hướng dẫn này, và hình tròn có chữ cái là tài khoản của bạn.

> Chỉ muốn nghịch thử? Tạo một đồ thị và chọn **Truyện Kiều** ở dòng "Nạp sẵn dữ liệu mẫu?", rồi nhảy tới [mục 5](#5-tìm-một-cái-tên-và-xem-nó-nối-với-những-gì).

## 4. Dựng đồ thị đầu tiên từ file Excel

Mục này dùng file mẫu [con-nguoi-360.xlsx](file-mau/con-nguoi-360.xlsx): 17 trang tính, hơn 36 nghìn dòng về người, gia đình, việc làm, điện thoại, tài khoản, xe, nhà đất, khám bệnh, chuyến đi. Tải về rồi làm theo.

**Bước 1. Tạo đồ thị.** Vào **Dữ liệu → Danh sách đồ thị**, bấm **Tạo đồ thị đầu tiên**.

![Danh sách đồ thị còn trống](anh/03-danh-sach-trong.png)

Gõ tên (1), viết tiếng Việt có dấu được. Ô *Tên kỹ thuật* máy tự điền. Bấm **Tạo** (2).

![Hộp tạo đồ thị](anh/04-tao-do-thi.png)

**Bước 2. Chọn cách đưa dữ liệu vào.** Bấm **Thêm dữ liệu** (1), chọn **Nhập cả bộ file** (2).

![Chọn cách thêm dữ liệu](anh/05-them-du-lieu.png)

Chọn cách nào?

| Bạn có | Chọn |
|---|---|
| Một bảng Excel hoặc CSV | **Nhập nhanh từ file** ([mục 7](#7-nhập-một-bảng-excel-đơn-giản)) |
| Nhiều bảng liên quan tới nhau, hoặc file Excel nhiều trang tính | **Nhập cả bộ file** |
| Một cơ sở dữ liệu đang chạy | **Dựng từ cơ sở dữ liệu** ([mục 13](#13-dựng-đồ-thị-từ-cơ-sở-dữ-liệu)) |
| Một đoạn văn, một bản báo cáo | **Dựng đồ thị từ văn bản** ([mục 12](#12-dựng-đồ-thị-từ-một-đoạn-văn)) |

**Bước 3. Thả file vào khung.** Mỗi trang tính thành một bảng. Bảng nào không cần thì bấm **Bỏ ra**.

![Thả file vào](anh/06-tha-file.png)

**Bước 4. Chọn cột nào là quan hệ.** Máy đọc dữ liệu rồi báo có bao nhiêu cột khớp với bảng khác. File không khai báo quan hệ nên máy không tự nối: bạn bấm **Dùng cả …**, hoặc mở từng bảng ra để chọn. Cạnh mỗi cột có con số để bạn cân nhắc, ví dụ "1.836 trên 1.836 giá trị khác nhau có trong khóa của người".

![Mỗi bảng thành gì](anh/07-xem-lai.png)

Muốn đặt tên cho quan hệ, đổi chiều, bỏ bớt cột thì bấm dấu **+** ở đầu dòng (1). Quan hệ ban đầu mang tên cột (2), bạn nên đổi thành chữ đọc lên thành câu: đổi `mã_chủ` thành `của` thì câu bên phải đọc là "điện thoại của người". Đọc thấy ngược thì bấm mũi tên hai chiều để đổi chiều. Máy không thấy mối nối bạn cần thì bấm **Thêm mối nối** (3). Lần nhập sau máy nhớ những gì bạn đã chọn.

![Mở một bảng để sửa](anh/08-mo-mot-bang.png)

**Bước 5. Nhìn hình rồi bấm Dựng và nhập dữ liệu.** Hình tròn là loại đỉnh, mũi tên là loại cạnh.

![Hình cấu trúc sắp dựng](anh/09-hinh-cau-truc.png)

Đợi thanh xanh chạy hết rồi bấm **Xem dữ liệu**.

![Đã nhập xong](anh/10-nhap-xong.png)

## 5. Tìm một cái tên và xem nó nối với những gì

Vào **Tra cứu → Tìm dữ liệu**, hoặc gõ ngay vào ô lớn ở trang chủ. Trang chủ còn có sẵn vài câu hỏi mẫu và những hồ sơ bạn vừa xem.

![Trang tìm dữ liệu](anh/11-xem-du-lieu.png)

1. Gõ tên cần tìm (1). **Không cần gõ dấu**: "vo ngoc loan" vẫn ra Võ Ngọc Loan.
2. Bấm vào một dòng kết quả (2). Bên phải hiện thông tin của người đó.

![Tìm và xem một người](anh/12-tim-va-xem.png)

Hồ sơ có bốn thẻ:

| Thẻ | Cho biết |
|---|---|
| **Hồ sơ** | Thông tin và danh sách quan hệ, viết thành câu để đọc |
| **Dòng thời gian** | Mọi việc có ngày tháng: sinh, đi làm, khám bệnh… việc mới nhất đứng trước |
| **Bản đồ quan hệ** | Hình vẽ người đó và những gì nối với họ |
| **Người tương tự** | Những người giống người này |

Kéo xuống trong thẻ **Hồ sơ** là danh sách quan hệ:

![Các quan hệ của Võ Ngọc Loan](anh/13-quan-he.png)

Bấm vào một chữ xanh hay một hình tròn là chuyển sang xem đối tượng đó. Cứ thế đi từ người này sang người kia. Nhiều kết quả quá thì bấm một loại (người, điện thoại…) ở hàng nút dưới ô tìm để lọc.

### Tìm người giống một người

Đang xem một người, bấm thẻ **Người tương tự**. Với điện thoại, tài khoản hay thứ khác cũng vậy, thẻ sẽ là "Điện thoại tương tự"…

![Thẻ Người tương tự](anh/16-nut-tim-giong.png)

Lần đầu máy hỏi có đọc cả đồ thị không: bấm **Bắt đầu**, đợi vài giây. Sau đó mở ai cũng có kết quả ngay.

![Những người giống Trần Khánh Uyên](anh/17-nguoi-giong.png)

1. Chọn muốn so về mặt nào (1):

   | Mặt | Giống nghĩa là |
   |---|---|
   | Quan hệ | Quen, gọi, chuyển tiền cho cùng những người, cùng nơi làm, cùng trường |
   | Hoạt động | Gọi nhiều như nhau, chuyển tiền nhiều như nhau, dù không chung ai |
   | Đặc điểm | Tuổi, nghề, thu nhập… gần nhau |

2. Bấm vào tên (2) để sang xem người đó. Bấm nút quay lại của trình duyệt thì danh sách vẫn còn.
3. Phần bên dưới tên cho biết **vì sao giống**: hai người nối thẳng với nhau bằng gì, cùng liên quan tới ai, và bảng so số quan hệ của hai bên (3).

Trong ví dụ này, người giống nhất là Nguyễn Quang Phát: số lần và số tiền chuyển đi gần bằng nhau. Đó cũng là người đứng ngay sau Trần Khánh Uyên trong vòng tiền ở [mục 10](#10-để-máy-tự-tìm-điều-đáng-chú-ý).

> Giống nhau chỉ là gợi ý để xem kỹ hơn, không phải bằng chứng. Con số phần trăm dùng để xếp thứ tự; hãy đọc phần lý do trước khi kết luận.

Dòng cuối ghi kết quả tính theo dữ liệu lúc mấy giờ. Vừa nhập thêm nhiều dữ liệu thì bấm **Tính lại**. Tài khoản chỉ được xem một phần đồ thị thì không dùng được chức năng này.

## 6. Hỏi bằng lời thường

Vào **Tra cứu → Hỏi đáp**. Trang này cần có mô hình AI, xem [mục 16](#16-bật-mô-hình-ai).

![Trang hỏi đáp](anh/14-hoi-dap.png)

Gõ câu hỏi như nói với người, rồi bấm Enter.

![AI trả lời kèm nguồn](anh/15-tra-loi.png)

- Số **[1]**, **[2]** trong câu trả lời là chỗ lấy thông tin. Bấm vào nguồn bên dưới để kiểm lại.
- Ô **Trả lời dựa vào** cho chọn chỉ dùng đồ thị, chỉ dùng tài liệu, hoặc cả hai.
- Hỏi sang chuyện khác thì bấm **Cuộc trò chuyện mới**, để câu cũ không làm AI hiểu nhầm.

> **AI có thể sai.** Việc quan trọng thì mở nguồn ra xem trước khi tin. AI chạy trên máy không có card đồ họa mất khoảng 40 đến 90 giây một câu, đó là bình thường.

Câu hỏi rõ thì trả lời đúng hơn:

| Khó cho AI | Dễ hơn |
|---|---|
| Loan thế nào? | Võ Ngọc Loan quen biết những ai? |
| Ai ở đó? | Những người nào có nơi ở Hà Nội? |

**Hỏi cả tài liệu.** Vào **Dữ liệu → Tài liệu**, thả file PDF, Word hoặc file chữ (tối đa 20 MB). Sau đó trang Hỏi đáp tìm cả trong những file này. Thử với [bản quy định làm việc mẫu](file-mau/quy-dinh-lam-viec.txt), rồi hỏi "Mỗi năm được nghỉ mấy ngày?".

![Danh sách tài liệu](anh/41-tai-lieu.png)

## 7. Nhập một bảng Excel đơn giản

Dùng file mẫu [nhan-vien.csv](file-mau/nhan-vien.csv). File của bạn cần **dòng đầu là tên cột**, dữ liệu nằm ngay bên dưới.

Mở đồ thị, bấm **Thêm dữ liệu → Nhập nhanh từ file**, rồi chọn file.

![Mỗi dòng là gì](anh/51-nhap-nhanh.png)

- **Mỗi dòng là một…**: nhân viên, khách hàng, sản phẩm…
- **Cột để phân biệt các dòng**: cột không bị trùng, như mã nhân viên. Máy chọn sẵn nếu thấy một cột mã không lặp, không thấy thì bạn chọn. Nhờ nó, nhập lại lần sau thì dòng cũ được *cập nhật* chứ không bị thêm trùng.
- **Cột dùng làm tên gọi**: chữ hiện trên hình và khi tìm.

Kéo xuống phần các cột. Ban đầu cột nào cũng là **Thông tin**. Dưới một số cột có ghi chú như "10 dòng chỉ có 3 giá trị khác nhau" kèm nút **Tách thành quan hệ**: đó là gợi ý, bạn thấy đúng thì mới bấm. Mỗi cột có hai cách dùng:

![Chọn cột là thông tin hay quan hệ](anh/52-nhap-nhanh-cot.png)

| Chọn | Khi nào | Ví dụ |
|---|---|---|
| **Thông tin** | Chỉ để đọc | tuổi, ngày vào làm |
| **Quan hệ tới đối tượng khác** | Muốn biết ai *chung* với ai | phòng ban, thành phố, người quản lý |

Tách rồi thì đặt tên cho quan hệ, ban đầu nó mang tên cột. Đổi `thành_phố` thành `ở` thì câu bên dưới đọc là "Nguyễn Thị Lan ở Hà Nội". Lần sau nhập file cùng tên thì máy nhớ những gì bạn đã chọn. Xem hình ở dưới, thấy ổn thì bấm **Bắt đầu nhập**.

![Kết quả nhập](anh/53-nhap-nhanh-xong.png)

**Có ô ghi sai thì sao?** Máy báo trước khi nhập, chỉ rõ cột nào và ví dụ ô nào:

![Cảnh báo trước khi nhập](anh/54-canh-bao.png)

Bạn sửa file rồi chọn lại, hoặc cứ nhập. Dòng sai bị bỏ ra, các dòng khác vẫn vào.

## 8. Sửa dòng hỏng, nhập lại, đặt lịch

Vào **Dữ liệu → Nhập dữ liệu** để thấy mọi lần đã nhập. Mỗi lần như thế gọi là một **việc nhập**, chạy lại lúc nào cũng được.

![Danh sách việc nhập](anh/50b-viec.png)

**Xem dòng hỏng.** Bấm vào tên việc nhập, rồi bấm con số đỏ ở cột *Dòng hỏng*. Máy ghi rõ vì sao từng dòng không vào được.

![Các dòng hỏng và lý do](anh/55-dong-hong.png)

Bấm **Tải các dòng hỏng**, sửa trong Excel, rồi nhập lại đúng file nhỏ đó.

**Có số liệu mới.** Vào **Nguồn dữ liệu**, bấm **Sửa** ở nguồn cần thay, thả file mới vào khung, bấm **Lưu**. Rồi quay lại **Nhập dữ liệu** bấm **Chạy**.

![Thay file của một nguồn](anh/59-thay-file.png)

**Cho máy tự chạy.** Bấm **Sửa** ở việc nhập, kéo xuống phần *Khi nào thì chạy*, chọn **Hằng ngày** hoặc **Hằng tuần** (1), chọn giờ, bấm **Lưu** (2).

![Đặt lịch cho việc nhập](anh/56-dat-lich.png)

> Lịch có ích nhất khi nguồn là cơ sở dữ liệu. Với nguồn là file, máy chỉ đọc lại đúng file đang lưu, nên bạn phải thay file trước giờ chạy.

## 9. Xem và khám phá trên hình

Vào **Phân tích → Truy vấn đồ thị**. Trang này vẽ được hình lớn và mở rộng dần ra.

**Không biết viết câu truy vấn thì hỏi bằng lời.** Gõ vào ô *Câu hỏi* (1), bấm **Viết và chạy** (2). AI viết câu truy vấn, máy chạy rồi vẽ kết quả.

![Hỏi bằng lời, AI viết câu truy vấn](anh/27-viet-bang-loi.png)

**Biết viết thì viết thẳng** vào ô *Câu truy vấn* (1) rồi bấm **Chạy truy vấn** (2). Có hai ngôn ngữ là Cypher và Gremlin, đổi ở nút **Ngôn ngữ**.

![Viết câu truy vấn](anh/20-truy-van.png)

Vài câu để chép và sửa:

```
MATCH (a:người) RETURN a LIMIT 20
MATCH (a:người)-[r:quen_biết]-(b:người) WHERE a.họ_tên = "Võ Ngọc Loan" RETURN a, r, b
MATCH (a:người)-[:mã_nơi_ở]->(b:địa_phương) WHERE b.tên = "Lâm Đồng" RETURN a.họ_tên, a.tuổi
```

**Thao tác trên hình:**

| Muốn | Làm |
|---|---|
| Xem thông tin một đỉnh | Bấm vào nó |
| Mở các đỉnh nối với nó | Bấm đúp |
| Việc khác | Bấm chuột phải |
| Dời hình | Kéo chỗ trống |
| Phóng to, thu nhỏ | Các nút có hình kính lúp ở góc phải |
| Chỉ xem dạng bảng | Bấm **Bảng** ở bên trái |
| Chỉ nổi một loại đỉnh | Rê chuột vào tên loại đó ở góc trái của hình |
| Xem toàn màn hình | Nút bốn mũi tên ở góc phải |

![Bấm đúp để mở rộng](anh/23-mo-rong.png)

Đỉnh có quá nhiều cạnh thì đừng mở hết. Bấm chuột phải, chọn **Tìm cạnh của đỉnh này…**, rồi chọn loại cạnh và chiều cần xem.

![Danh mục khi bấm chuột phải](anh/21-chuot-phai.png)

![Chỉ tìm loại cạnh cần xem](anh/22-tim-quanh.png)

**Hình 3D.** Bấm **3D** ở thanh trên hình. Kéo chuột trái để xoay, lăn để phóng to, bấm vào một đỉnh để bay tới nó. Hạt sáng chạy theo chiều của quan hệ. Muốn sửa dữ liệu hay xuất hình thì bấm **2D** để quay lại.

![Hình 3D](anh/28-hinh-3d.png)

**Lưu hình.** Bấm **Xuất**, chọn **Hình (PNG)** để dán vào báo cáo.

![Xuất hình hoặc dữ liệu](anh/24-xuat.png)

## 10. Để máy tự tìm điều đáng chú ý

Vào **Phân tích → Thuật toán đồ thị**. Có 57 thuật toán, chia hai nhóm:

- **Từ vài đỉnh**: bắt đầu từ một chỗ bạn chọn. Có kết quả ngay.
- **Toàn đồ thị**: tính trên mọi đỉnh, ra bảng xếp hạng.

Những thứ hay dùng:

| Muốn biết | Gõ vào ô *Tìm thuật toán* |
|---|---|
| Hai người liên hệ với nhau qua đâu | Đường ngắn nhất |
| Tiền có đi vòng về chỗ cũ không | Vòng khép kín |
| Ai có nhiều mối quan hệ nhất | Degree |
| Ai quan trọng nhất | PageRank |
| Những nhóm hay qua lại với nhau | Louvain |
| Ai là cầu nối giữa các nhóm | Betweenness |

### Ví dụ: tìm tiền đi vòng

1. Ở **Từ vài đỉnh**, gõ "vòng khép" vào ô tìm (1).
2. Ở **Đỉnh bắt đầu** gõ số tài khoản `9000104394` rồi chọn nó (2). *Số bước* để 6.

![Chọn thuật toán và đỉnh bắt đầu](anh/30-chon-thuat-toan.png)

3. *Đi theo chiều cạnh* chọn **Chiều đi ra**, *Loại cạnh* chọn `chuyển_tiền_cho`. Bấm **Chạy**.

![Vòng chuyển tiền qua sáu tài khoản](anh/31-vong-kin.png)

Hình cho thấy tiền đi qua sáu tài khoản rồi về đúng chỗ xuất phát. Đây là dấu hiệu *đáng xem lại*, chưa phải bằng chứng ai làm sai.

### Ví dụ: tìm số điện thoại gọi nhiều bất thường

1. Bấm **Toàn đồ thị** (1), tìm "degree", bấm **Chạy** (2). Đứng đầu là các thành phố, vì ai cũng nối tới nơi mình ở.

![Đếm số cạnh của mọi đỉnh](anh/32-dem-canh.png)

2. Chọn loại **điện thoại** để chỉ so các số điện thoại với nhau.

![Lọc riêng điện thoại](anh/33-loc-dien-thoai.png)

Số `0100111553` có 321 cạnh, trong khi số đứng thứ hai chỉ có 28. Bấm **Tải CSV** nếu muốn mở bằng Excel.

## 11. Thêm, sửa, xóa bằng tay

Dùng khi chỉ cần sửa vài chỗ. Làm ở trang **Truy vấn đồ thị**.

**Xem và sửa.** Bấm vào một đỉnh trên hình, khung bên phải hiện ra. Bấm **Sửa**, đổi thông tin, rồi lưu.

![Xem một đỉnh](anh/26-xem-dinh.png)

**Thêm đỉnh.** Bấm **Thêm** ở thanh trên hình, chọn **Thêm đỉnh**, chọn loại, điền thông tin. Ô có dấu * đỏ là bắt buộc.

![Thêm một đỉnh](anh/25-them-dinh.png)

**Thêm cạnh.** Bấm chuột phải vào đỉnh, chọn **Thêm cạnh đi ra** hoặc **Thêm cạnh đi vào**.

**Bỏ đi.** Có hai việc rất khác nhau:

- **Ẩn khỏi hình**: chỉ không vẽ nữa, dữ liệu còn nguyên.
- **Xóa khỏi đồ thị…**: mất thật, kéo theo mọi cạnh nối với đỉnh đó.

**Việc với cả đồ thị** nằm ở nút ba chấm trên thẻ, trong **Danh sách đồ thị**: đổi tên, đặt làm mặc định, chép cấu trúc sang đồ thị mới, xóa.

![Danh mục của một đồ thị](anh/18-menu-do-thi.png)

> Trước khi xóa đồ thị hãy [sao lưu](#15-sao-lưu-và-khôi-phục). Xóa rồi mà không có bản sao lưu thì không lấy lại được.

**Đổi cấu trúc** (thêm loại đỉnh, thêm thuộc tính): mở đồ thị, bấm **Cấu trúc**. Nhập từ file thì máy đã tự tạo, bạn ít khi phải vào đây.

![Cấu trúc của đồ thị](anh/19-cau-truc.png)

## 12. Dựng đồ thị từ một đoạn văn

Có một bản tin, một biên bản, muốn rút ra ai làm gì với ai. Cần có [mô hình AI](#16-bật-mô-hình-ai). Thử với [tin-du-an.txt](file-mau/tin-du-an.txt).

**Bước 1. Cho AI gợi ý cấu trúc.** Tạo một đồ thị trống, chọn **Thêm dữ liệu → Dựng đồ thị từ văn bản**, bấm **Gợi ý cấu trúc**. Dán đoạn văn vào, bấm **Gợi ý**.

![Hai cách dùng AI](anh/42-chon-cach.png)

![Dán văn bản để AI gợi ý](anh/43-goi-y-cau-truc.png)

Xem các loại AI đề nghị, thấy hợp thì bấm **Thêm vào cấu trúc**.

**Bước 2. Cho AI đọc.** Hộp tiếp theo tự mở, có sẵn đoạn văn vừa dán. Bấm **Bắt đầu đọc**. Lần sau có đoạn văn khác thì bấm **Dựng đồ thị từ văn bản** rồi dán vào. Đoạn vài câu mất khoảng 4 phút trên máy không có card đồ họa. Bạn làm việc khác trong lúc đợi được.

![Dán văn bản để AI đọc](anh/46-dan-van-ban.png)

**Bước 3. Duyệt.** AI chỉ *đề xuất*, chưa ghi gì. Mỗi dòng có **Câu làm căn cứ** lấy từ đoạn văn để bạn so.

![Duyệt từng mục AI tìm được](anh/47-de-xuat.png)

- Đúng thì bấm **Nhận** (1). Sai chút ít thì **Sửa**, sai hẳn thì **Loại**.
- Đọc hết thấy đúng cả thì **Nhận tất cả** (2).

![Đã ghi vào đồ thị](anh/48-da-ghi.png)

## 13. Dựng đồ thị từ cơ sở dữ liệu

Việc này cần người biết địa chỉ và mật khẩu của cơ sở dữ liệu, và tài khoản của bạn phải là quản trị không gian.

Chọn **Thêm dữ liệu → Dựng từ cơ sở dữ liệu**, điền thông tin, bấm **Lấy danh sách bảng**. Các bước sau giống [mục 4](#4-dựng-đồ-thị-đầu-tiên-từ-file-excel).

![Nối tới cơ sở dữ liệu](anh/58-tu-csdl.png)

- Nối được ngay với PostgreSQL và SQL Server. MySQL và Oracle thì người cài đặt phải thêm trình nối riêng.
- Cơ sở dữ liệu kia chỉ bị **đọc**, không bị sửa. Nên dùng tài khoản chỉ có quyền đọc.
- Báo địa chỉ chưa được phép thì nhờ người cài đặt máy chủ thêm địa chỉ đó vào danh sách cho phép.

## 14. Cho người khác vào dùng

Làm theo ba bước: tạo **vai trò** (được xem gì), tạo **tài khoản**, rồi **cấp quyền**. Có sẵn hai vai trò dùng ngay được: *Người xem* và *Người sửa*. Đủ dùng thì bỏ qua bước 1.

**Bước 1. Tạo vai trò.** Vào **Quản trị → Tài khoản và quyền → Vai trò**, bấm **Tạo vai trò**. Ví dụ dưới đây là nhân viên y tế: chỉ xem được người, lượt khám, tổ chức, và không thấy ngày sinh, email.

![Tạo vai trò nhân viên y tế](anh/61-tao-vai-tro.png)

> **Giấu thông tin cho kỹ.** Một thông tin có thể nằm ở nhiều chỗ. Trong dữ liệu mẫu, cạnh *gia đình* có thuộc tính `từ_ngày` ghi đúng ngày sinh của con, nên giấu `ngày_sinh` thì phải giấu cả `từ_ngày`. Hãy đăng nhập thử bằng tài khoản mới để kiểm tra.

**Bước 2. Tạo tài khoản.** Sang thẻ **Tài khoản**, bấm **Tạo tài khoản**.

![Tạo tài khoản](anh/63-tao-tai-khoan.png)

**Bước 3. Cấp quyền.** Tài khoản mới chưa xem được gì. Bấm **Cấp quyền** ngay trên dòng đó (2).

![Tài khoản mới chưa có quyền](anh/64-tai-khoan.png)

![Chọn vai trò](anh/65-cap-quyen.png)

Người đó đăng nhập vào sẽ chỉ thấy phần của mình:

![Những gì nhân viên y tế thấy](anh/68-yta-xem.png)

**Người nghỉ việc:** bấm **Sửa** ở tài khoản, chọn **Khóa tài khoản này**. Họ bị đẩy ra ngay, nhật ký về họ vẫn còn. **Người quên mật khẩu:** cũng bấm **Sửa**, gõ mật khẩu mới vào ô *Đặt lại mật khẩu*.

## 15. Sao lưu và khôi phục

Vào **Quản trị → Vận hành → Sao lưu**. Chọn đồ thị (1), bấm **Sao lưu ngay** (2). Mọi người vẫn dùng bình thường trong lúc sao lưu.

![Sao lưu một đồ thị](anh/71-chon-do-thi.png)

![Bản sao lưu vừa tạo](anh/72-sao-luu-xong.png)

**Để máy tự làm mỗi đêm.** Bấm **Đặt lịch**, chọn giờ và số bản giữ lại.

![Lịch sao lưu](anh/73-lich-sao-luu.png)

**Khôi phục.** Bấm **Khôi phục** ở bản cần lấy.

![Khôi phục](anh/74-khoi-phuc.png)

- **Tạo đồ thị mới**: an toàn, dữ liệu hiện tại còn nguyên. Nên chọn cách này để xem trước.
- **Thay dữ liệu**: dữ liệu hiện tại của đồ thị bị thay hết bằng bản cũ.

> Bản sao lưu nằm trên cùng máy với dữ liệu. Thỉnh thoảng bấm **Tải về** rồi cất sang ổ khác, phòng khi hỏng máy. Tài liệu tải lên và các đề xuất của AI không nằm trong bản sao lưu.

## 16. Bật mô hình AI

Chỉ quản trị hệ thống làm được. Không bật thì mọi thứ khác vẫn chạy, chỉ các chỗ hỏi AI là tắt.

Vào **Quản trị → Mô hình AI**, bấm **Chọn mô hình** ở ô *Trả lời câu hỏi*.

![Các mô hình AI đang dùng](anh/78-cai-dat-ai.png)

| Cách | Được | Mất |
|---|---|---|
| **Ollama trên máy mình** | Dữ liệu không ra khỏi máy, không tốn tiền | Chậm, hay sai hơn |
| **Dịch vụ như Claude, OpenAI** | Nhanh, trả lời tốt hơn | Tốn tiền, dữ liệu được gửi sang dịch vụ đó |

Nếu bộ cài có thư mục `ai-local`: bấm đúp `chay-ai.cmd` trong đó trước, rồi chọn *Ollama trên máy mình*. Máy nên còn trống khoảng 8 GB bộ nhớ.

- Ô **Tìm theo nghĩa** là tùy chọn. Bật thì hỏi "được nghỉ mấy hôm" vẫn tìm ra đoạn viết "số ngày phép".
- **Được gửi nội dung** quyết định có đưa dữ liệu thật cho mô hình không. Dùng dịch vụ bên ngoài thì hỏi người có trách nhiệm trước khi bật.

## 17. Theo dõi máy chủ

Ở **Quản trị → Vận hành**:

![Tổng quan máy chủ](anh/75-van-hanh.png)

| Thẻ | Dùng khi |
|---|---|
| **Tổng quan** | Xem máy có quá tải, ổ đĩa có sắp đầy không |
| **Đang chạy** | Có câu chạy mãi không xong, muốn dừng |
| **Câu tốn thời gian** | Muốn biết vì sao chậm |
| **Nhật ký** | Muốn biết ai đã làm gì, lúc nào |

![Nhật ký](anh/76-nhat-ky.png)

Nhật ký giữ 90 ngày, ghi cả những lần bị từ chối, và không ghi nội dung dữ liệu.

## 18. Chức năng nào ở đâu

| Muốn làm | Vào | Độ khó |
|---|---|---|
| Tìm một cái tên | Tra cứu → Tìm dữ liệu | Dễ |
| Tìm người giống một người | Tra cứu → Tìm dữ liệu, mở một người | Dễ |
| Hỏi bằng lời | Tra cứu → Hỏi đáp | Dễ |
| Tạo đồ thị, đổi tên, xóa | Dữ liệu → Danh sách đồ thị | Dễ |
| Đưa file vào | Dữ liệu → Nhập dữ liệu | Dễ |
| Thay file, nối cơ sở dữ liệu | Dữ liệu → Nguồn dữ liệu | Vừa |
| Lưu một cấu trúc để dùng lại | Dữ liệu → Mẫu cấu trúc | Vừa |
| Tải tài liệu lên để hỏi | Dữ liệu → Tài liệu | Dễ |
| Biến văn bản thành đồ thị | Dữ liệu → Dựng đồ thị bằng AI | Vừa |
| Vẽ hình, viết câu truy vấn | Phân tích → Truy vấn đồ thị | Khó nếu tự viết, dễ nếu hỏi bằng lời |
| Tìm vòng, đường đi, xếp hạng | Phân tích → Thuật toán đồ thị | Vừa |
| Xem việc đang chạy ngầm | Phân tích → Tác vụ nền | Dễ |
| Sao lưu, nhật ký | Quản trị → Vận hành | Dễ |
| Tài khoản, vai trò | Quản trị → Tài khoản và quyền | Vừa |
| Chọn mô hình AI | Quản trị → Mô hình AI | Vừa |
| Xem hình 3D | Phân tích → Truy vấn đồ thị, nút **3D** ở thanh trên hình | Dễ |
| Đổi mật khẩu, tạo API token | Hình tròn ở góc phải → Hồ sơ của tôi | Dễ |

Không thấy một mục nào đó nghĩa là tài khoản của bạn chưa có quyền. Hãy hỏi quản trị viên.

## 19. Hay gặp

**Tìm không ra dù chắc chắn có.** Xem ô **Đồ thị đang xem** ở bên trái: có thể bạn đang ở đồ thị khác. Cũng có thể đang lọc theo một loại, bấm **Tất cả**.

**Nhập xong mà thiếu dòng.** Bấm vào việc nhập, xem số ở cột *Dòng hỏng* ([mục 8](#8-sửa-dòng-hỏng-nhập-lại-đặt-lịch)).

**Nhập hai lần cùng file có bị trùng không?** Không, nếu cột phân biệt các dòng giữ nguyên. Dòng cũ được cập nhật.

**Chữ tiếng Việt trong file CSV thành ký tự lạ.** Trong Excel chọn *Lưu thành*, kiểu **CSV UTF-8**, rồi nhập lại. Hoặc nhập thẳng file `.xlsx`.

**Hình rối quá.** Bấm **Xóa trắng**, bắt đầu lại từ một đỉnh, rồi dùng *Tìm cạnh của đỉnh này…* thay vì mở hết.

**Câu truy vấn báo hết giờ.** Câu chạy ngay được tối đa 30 giây. Thêm `LIMIT 100`, hoặc bấm **Chế độ: chạy ngay** để đổi sang chạy nền, được 10 phút.

**Dưới câu truy vấn ghi "9 luồng cùng làm" là gì?** Câu đó nặng nên máy chia cho nhiều nhân cùng làm cho nhanh. Kết quả không khác gì.

**AI báo chưa trả lời được.** Hỏi lại cho rõ tên và quan hệ cần biết. Vẫn không được thì tìm bằng tay ở **Tìm dữ liệu**.

**Trang trắng hoặc không vào được.** Chương trình trên máy chủ có thể đã tắt. Báo người quản trị, hoặc mở lại `chay.cmd` nếu bạn chạy trên máy mình.

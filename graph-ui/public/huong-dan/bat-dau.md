# Làm theo từ đầu đến cuối

Trang này dắt bạn đi trọn một vòng với một kho bán hàng nhỏ: đưa file vào, chọn cái gì nối với cái gì, dựng thành đồ thị, hỏi đủ kiểu, sửa thử một đơn, rồi dọn đi. Chưa biết gì về đồ thị cũng làm được.

**Cách dùng trang này:** cứ để nó mở. Các chữ xanh mở màn hình cần dùng ở một thẻ khác, làm xong thì quay lại đọc bước tiếp theo. Mỗi bước có ba phần:

- **Làm**: bấm gì, gõ gì.
- **Thấy**: màn hình phải ra gì. Không giống thì xem [mục cuối](#không-ra-như-trong-hình).
- **Bên trong**: máy vừa làm gì với dữ liệu. Bỏ qua cũng được.

Muốn nhìn tận mắt từng dòng chạy đi đâu thì mở thêm trang [Mô phỏng](mo-phong.md). Hai trang dùng cùng một bộ dữ liệu.

## 1. Xem dữ liệu trước đã

**Làm:** tải [kho-ban-hang.xlsx](file-mau/kho-ban-hang.xlsx) về máy và mở ra xem. File có ba trang tính, dữ liệu là bịa.

| Trang tính | Số dòng | Dòng đầu tiên |
|---|---|---|
| khách hàng | 10 | KH01, An, Huế, 25 tuổi |
| sản phẩm | 8 | SP01, Bút, Văn phòng phẩm, giá 5.000 |
| đơn hàng | 24 | DH01, khách **KH01**, hàng **SP01**, số lượng 3, ngày 01/12/2026 |

Để ý trang *đơn hàng*: hai ô `KH01` và `SP01` không phải thông tin của đơn. Chúng chỉ sang dòng khác ở trang khác. Hai ô đó sẽ thành **mũi tên**, phần còn lại thành **hình tròn**.

## 2. Tạo một đồ thị trống

**Làm:** mở [Danh sách đồ thị](/graphspace/DEFAULT). Chưa có đồ thị nào thì bấm **Tạo đồ thị đầu tiên**, có rồi thì bấm **Tạo đồ thị**. Gõ tên `Kho bán hàng` (1), bấm **Tạo** (2). Các ô khác để nguyên.

![Hộp tạo đồ thị](anh/bd01-tao-do-thi.png)

**Thấy:** trang "Đồ thị này còn trống".

**Bên trong:** cơ sở dữ liệu quản lý có thêm **một dòng** ghi tên đồ thị. Ổ đĩa có thêm **một thư mục** của RocksDB để chứa dữ liệu. Chưa có khách hàng nào cả.

## 3. Thả file vào

**Làm:** mở [Nhập cả bộ file](/task/files). Xem ô *Đồ thị đang xem* ở góc trái có đúng là Kho bán hàng không. Thả file vào khung (1), đợi ba bảng hiện ra, bấm **Đề xuất cấu trúc** (2).

![Thả file vào](anh/bd02-tha-file.png)

**Thấy:** phần "2. Mỗi bảng thành gì?" hiện ra bên dưới, kèm dòng **Máy thấy 2 cột khớp với khóa của bảng khác**.

![Máy nêu hai cột khớp nhau](anh/bd03-goi-y.png)

**Bên trong:** máy đọc tối đa 20.000 dòng đầu của mỗi bảng rồi đếm hai thứ:

1. *Cột nào không lặp?* Cột đó phân biệt được các dòng. Ở đây là mã khách hàng, mã sản phẩm, mã đơn hàng.
2. *Cột nào khớp với cột mã của bảng khác?* Cột *mã khách hàng* của đơn hàng có 10 giá trị khác nhau, cả 10 đều nằm trong bảng khách hàng.

Máy dừng ở đó. Hai cột khớp nhau có đúng là quan hệ hay không, và quan hệ ấy nghĩa là gì, thì trong file không ghi. Bạn mới là người biết.

## 4. Chọn quan hệ và đặt tên cho nó

**Làm:**

1. Bấm **Dùng cả 2** trong khung màu xanh. Cả hai cột đúng là quan hệ.
2. Bấm dấu **+** ở dòng *đơn hàng* (1) để mở ra.
3. Sửa hai tên. Ô thứ nhất gõ `của` (2), ô thứ hai gõ `gồm` (3).

![Xem lại phương án](anh/bd03-xem-lai.png)

**Thấy:** hai câu "Đọc là: đơn hàng **của** khách hàng" và "Đọc là: đơn hàng **gồm** sản phẩm". Đọc lên nghe xuôi là đúng.

> **Vì sao phải tự đặt tên?** Ban đầu máy lấy nguyên tên cột, `mã_khách_hàng`. File chỉ cho biết đơn hàng *dính* với khách hàng, không nói dính theo kiểu gì, nên máy không tự bịa thêm chữ nào. Bạn đặt tên thế nào thì tên ấy nằm trong mọi câu truy vấn về sau. Hãy gõ đúng `của` và `gồm` để các câu mẫu ở dưới chạy được.

Mấy việc khác làm được ngay ở đây:

- Cột khớp nhau chỉ là tình cờ: bỏ dấu chọn. Giá trị của nó vẫn được giữ làm thông tin.
- Đọc lên nghe ngược: bấm mũi tên hai chiều bên cạnh.
- Có quan hệ mà máy không thấy: bấm **Thêm mối nối**, chọn bảng ở đầu kia rồi chọn cột ghi mã của nó.

## 5. Dựng và nhập

**Làm:** bấm **Dựng và nhập dữ liệu** (4 ở hình trên).

![Đã nhập xong](anh/bd04-nhap-xong.png)

**Thấy:** "Xong 3 trên 3 bảng, đã đọc 42 dòng". 42 là 10 khách + 8 sản phẩm + 24 đơn.

**Bên trong:** máy làm hai việc theo thứ tự.

1. **Ghi khung** vào cơ sở dữ liệu quản lý: 3 loại đỉnh, 2 loại cạnh, các thuộc tính.
2. **Ghi dữ liệu** vào RocksDB. Mỗi dòng trong file thành một đỉnh. Mỗi đơn hàng có thêm hai mũi tên, một tới khách, một tới sản phẩm. Vậy có 24 × 2 = **48 cạnh**.

Mỗi mũi tên được ghi hai lần: một dòng xếp theo đầu đi, một dòng xếp theo đầu đến. Nhờ vậy hỏi "đơn này của ai" hay "khách này có đơn nào" đều nhanh như nhau. Phần 2 của trang [Mô phỏng](mo-phong.md) cho xem từng dòng này.

## 6. Nhìn cấu trúc vừa dựng

**Làm:** mở [Cấu trúc của đồ thị](/graphspace/DEFAULT/graph/kho_ban_hang/meta), bấm **Dạng hình**.

![Cấu trúc](anh/bd14-cau-truc.png)

**Thấy:** ba hình tròn, hai mũi tên. Đây là *khuôn*, chưa phải dữ liệu: nó cho biết đồ thị chứa được những gì.

## 7. Tìm một khách hàng

**Làm:** mở [Tìm dữ liệu](/explore?space=DEFAULT&graph=kho_ban_hang). Gõ `an` (1), bấm vào dòng An (2).

![Tìm An](anh/bd05-tim-an.png)

**Thấy:** hồ sơ của An cùng hai đơn DH01, DH02. Trong file, dòng của An không hề nhắc tới đơn nào. Đồ thị thì đi ngược mũi tên là ra.

**Làm tiếp:** bấm **Bản đồ quan hệ** (3). Bấm vào hình tròn DH01, rồi bấm vào Bút, rồi bấm vào một đơn khác. Bạn đang đi từ người này sang người khác qua món hàng chung.

![Bản đồ quan hệ của An](anh/bd06-ban-do.png)

## 8. Viết câu hỏi đầu tiên

Tìm theo tên thì chưa cần viết gì. Hỏi khó hơn thì dùng **Cypher**, một ngôn ngữ mà câu lệnh trông giống hình vẽ:

| Viết | Nghĩa |
|---|---|
| `(k:khách_hàng)` | Một hình tròn loại khách hàng, gọi tắt là k |
| `-[:của]->` | Một mũi tên loại "của", đi sang phải |
| `<-[:của]-` | Cũng mũi tên đó, đi sang trái |
| `k.tuổi` | Thông tin tuổi của k |
| `MATCH … RETURN …` | Tìm chỗ nào có hình giống thế này, rồi trả về… |

**Câu 1. Khách nào trên 40 tuổi?** Bấm **Mở câu này ở trang Truy vấn** ở dưới khối câu lệnh, rồi ở trang đó bấm **Chạy truy vấn**.

```cypher thử
MATCH (k:khách_hàng) WHERE k.tuổi > 40
RETURN k.tên, k.tuổi, k.tỉnh
ORDER BY k.tuổi DESC
```

![Câu đầu tiên](anh/bd07-cau-dau.png)

**Thấy:** Nga 52, Khánh 47, Dũng 41.

## 9. Hỏi đi qua mũi tên

**Câu 2. An đã mua gì?** Đi từ An, ngược mũi tên về đơn hàng, rồi xuôi mũi tên tới sản phẩm.

```cypher thử
MATCH (k:khách_hàng {mã_khách_hàng:'KH01'})<-[a:của]-(d)-[b:gồm]->(p)
RETURN k, a, d, b, p
```

![An, hai đơn và hai món hàng](anh/bd08-hinh.png)

**Thấy:** hình có 5 đỉnh, 4 cạnh. Trả về cả đỉnh và cạnh thì máy vẽ hình, trả về `p.tên` thì máy ra bảng.

Bấm **3D** ở thanh trên hình để xoay xem. Bấm **2D** để quay lại.

![Hình 3D](anh/bd09-3d.png)

**Bên trong:** máy đọc đúng 9 mục: 1 dòng của An, 2 mũi tên tới đơn, 2 mũi tên tới sản phẩm, rồi nội dung của 2 đơn và 2 sản phẩm. Kho có một triệu đơn mà An vẫn chỉ có hai thì câu này vẫn đọc chừng đó, vì các mũi tên của An nằm liền nhau trên đĩa.

**Câu 3. Ai đã mua bút, mua mấy cái?**

```cypher thử
MATCH (p:sản_phẩm {tên:'Bút'})<-[:gồm]-(d)-[:của]->(k)
RETURN k.tên, d.số_lượng
ORDER BY d.số_lượng DESC
```

**Thấy:** Dũng 10, Lan 6, An 3, Bình 2.

## 10. Cộng số liệu

**Câu 4. Tỉnh nào mua nhiều tiền nhất?**

```cypher thử
MATCH (k:khách_hàng)<-[:của]-(d)-[:gồm]->(p)
RETURN k.tỉnh AS tỉnh, sum(d.số_lượng * p.giá) AS doanh_thu
ORDER BY doanh_thu DESC
```

![Doanh thu theo tỉnh](anh/bd10-doanh-thu.png)

**Thấy:** Đà Nẵng 1.710.000, Hà Nội 1.105.000, Huế 727.000, Cần Thơ 181.000.

Không cần ghi "gộp theo tỉnh" như trong SQL. Cứ có một phép cộng, máy tự gộp theo các cột còn lại.

## 11. Câu mà bảng tính khó làm

**Câu 5. Gợi ý món hàng cho An.** Ai từng mua chung món với An? Những người đó còn mua gì mà An chưa mua?

```cypher thử
MATCH (a:khách_hàng {mã_khách_hàng:'KH01'})<-[:của]-()-[:gồm]->()
      <-[:gồm]-()-[:của]->(b)
WHERE b <> a
WITH DISTINCT a, b
MATCH (b)<-[:của]-()-[:gồm]->(q)
WHERE NOT (a)<-[:của]-()-[:gồm]->(q)
RETURN q.tên AS gợi_ý, count(DISTINCT b) AS số_người_đã_mua
ORDER BY số_người_đã_mua DESC, gợi_ý
```

**Thấy:** Sách toán 3 người, Sách văn 2, rồi Balo, Máy tính bỏ túi, Thước mỗi món 1 người.

Với SQL, câu này phải nối bảng đơn hàng với chính nó vài lần. Với đồ thị thì chỉ là đi tiếp thêm mấy mũi tên. Đây là lý do người ta dùng cơ sở dữ liệu đồ thị.

## 12. Đo xem câu nào tốn

**Làm:** thêm chữ `PROFILE` ở đầu câu, hoặc bấm **Cách chạy** rồi chọn **Chạy và đo từng bước**.

```cypher thử
PROFILE MATCH (k:khách_hàng {tên:'An'}) RETURN k.tỉnh
```

![Đo từng bước](anh/bd11-do.png)

**Thấy:** bước "Đọc hết một loại đỉnh" đọc **10 mục**, tức là cả 10 khách, chỉ để tìm một người.

Giờ tìm theo mã thay vì theo tên:

```cypher thử
PROFILE MATCH (k:khách_hàng {mã_khách_hàng:'KH01'}) RETURN k.tỉnh
```

**Thấy:** máy tới thẳng dòng của An, chỉ đọc **1 mục**. Mười khách thì chẳng khác gì, mười triệu khách thì khác rất nhiều. Hay tìm theo tên thì tạo **chỉ mục** cho cột tên, ở trang Cấu trúc.

## 13. Hỏi bằng Gremlin

Gremlin là ngôn ngữ thứ hai. Nó viết theo kiểu *đi từng bước* thay vì vẽ hình. Câu 2 viết lại:

```gremlin thử
g.V('1:KH01').in('của').out('gồm').values('tên')
```

**Thấy:** Bút, Vở.

`1:KH01` là ID của An: số 1 là số thứ tự của loại *khách hàng*, KH01 là mã. Biết loại và mã là ghép ra được ID, không phải tra ở đâu.

## 14. Hỏi bằng lời thường

Bước này cần mô hình AI. Chưa cài thì bỏ qua, các bước khác không phụ thuộc vào nó. Cách cài ở [mục 16 của bản hướng dẫn theo chức năng](huong-dan.md#16-bật-mô-hình-ai).

**Làm:** mở [Hỏi đáp](/ask), gõ "An đã mua những gì?" rồi bấm Enter. Hoặc ở trang [Truy vấn đồ thị](/gremlin), gõ câu hỏi vào ô bên trái, bấm **Viết và chạy**: AI viết câu Cypher, bạn nhìn được câu đó trước khi tin kết quả.

AI chỉ được viết câu **đọc**. Nó không sửa được dữ liệu.

## 15. Để máy tự tìm

Có những câu không viết ra được bằng một hình mẫu. Lúc đó dùng [Thuật toán đồ thị](/algorithms).

**An và Dũng liên hệ với nhau qua đâu?**

**Làm:** ở thẻ **Từ vài đỉnh**, gõ `đường ngắn nhất` vào ô tìm, mở mục đầu tiên. *Đỉnh bắt đầu* gõ An rồi chọn. *Đỉnh kết thúc* gõ Dũng rồi chọn. *Số bước* để 6. Bấm **Chạy**.

![Đường từ An tới Dũng](anh/bd12-duong-di.png)

**Thấy:** An → DH01 → Bút → DH07 → Dũng. Hai người cùng mua bút.

**Món hàng nào là trung tâm?**

**Làm:** bấm **Toàn đồ thị**, gõ `pagerank` vào ô tìm, mở mục đầu tiên, bấm **Chạy**.

![Kết quả PageRank](anh/bd13-pagerank.png)

**Thấy:** Vở đứng đầu, vì có 5 đơn trỏ tới, nhiều nhất trong các món. Bút và Sách toán theo sau với 4 đơn.

**Bên trong:** máy đọc cả đồ thị lên bộ nhớ một lần rồi tính trên đó, nên thuật toán toàn đồ thị chạy nền. Việc chạy lâu thì theo dõi ở [Tác vụ nền](/asyncTasks).

## 16. Thêm, sửa, xóa

**Thêm một đơn:** An mua một cái balo.

```cypher thử
MATCH (k:khách_hàng {mã_khách_hàng:'KH01'}), (p:sản_phẩm {mã_sản_phẩm:'SP06'})
CREATE (d:đơn_hàng {mã_đơn_hàng:'DH25', số_lượng:1, ngày:date('2026-12-26')})
CREATE (d)-[:của]->(k)
CREATE (d)-[:gồm]->(p)
RETURN d.mã_đơn_hàng, k.tên, p.tên
```

**Thấy:** DH25, An, Balo. Mở lại hồ sơ của An ở [Tìm dữ liệu](/explore?space=DEFAULT&graph=kho_ban_hang) thì có ba đơn.

![An có thêm đơn DH25](anh/bd15-don-moi.png)

**Sửa** số lượng thành 2:

```cypher thử
MATCH (d:đơn_hàng {mã_đơn_hàng:'DH25'}) SET d.số_lượng = 2 RETURN d.số_lượng
```

**Xóa** đơn đó. `DETACH` nghĩa là gỡ luôn các mũi tên dính vào nó.

```cypher thử
MATCH (d:đơn_hàng {mã_đơn_hàng:'DH25'}) DETACH DELETE d
```

**Thấy:** 1 đỉnh xóa, 2 cạnh xóa.

**Bên trong:** mỗi câu là một *giao dịch*: mọi dòng cùng được ghi, hoặc không dòng nào được ghi. Mất điện giữa chừng cũng không có chuyện đơn đã xóa mà mũi tên còn lại.

Không thích viết lệnh thì làm bằng chuột: bấm vào một đỉnh trên hình rồi bấm **Sửa**, hoặc bấm chuột phải.

## 17. Khi có số liệu mới

**Làm:** sửa file Excel (đổi tuổi của An, thêm một đơn), rồi làm lại bước 3 đến bước 5 với cùng đồ thị.

**Thấy:** máy nhớ những gì bạn đã chọn, nên hai quan hệ đã được chọn sẵn với tên `của` và `gồm`. Dòng nào trùng mã thì được *cập nhật*, dòng mới thì được thêm. Nhập hai lần cùng một file vẫn là 42 đỉnh, 48 cạnh, không bị nhân đôi.

> **Nhập lại không xóa gì cả.** Có hai trường hợp bạn phải tự dọn:
>
> - Dòng đã bỏ khỏi file thì đỉnh của nó vẫn còn trong đồ thị.
> - Đơn DH01 đổi từ khách An sang khách Bình thì có thêm mũi tên tới Bình, còn mũi tên cũ tới An vẫn ở đó.
>
> Muốn đồ thị khớp hoàn toàn với file thì xóa hết dữ liệu (bước 18) rồi nhập lại.

## 18. Cất và dọn

**Sao lưu:** mở [Sao lưu](/operations/backups), chọn đồ thị, bấm **Sao lưu ngay**. Bản sao có đủ khung và dữ liệu, khôi phục được thành một đồ thị mới.

**Lấy ra dùng chỗ khác:** ở trang Truy vấn, bấm **Xuất** ở thanh trên hình để lấy hình hoặc dữ liệu đang hiện. Muốn lấy cả loại đỉnh ra CSV thì vào [Nhập dữ liệu](/task), bấm **Xuất ra CSV**.

**Làm lại từ đầu:** mở [Danh sách đồ thị](/graphspace/DEFAULT), bấm nút ba chấm trên thẻ của đồ thị rồi chọn một trong hai:

- **Xóa hết dữ liệu và cấu trúc**: đồ thị trống trơn nhưng vẫn còn đó.
- **Xóa đồ thị**: mất luôn.

Cả hai đều không quay lại được, trừ khi đã sao lưu.

## Đi từ cơ sở dữ liệu thay vì file

Kho thật thường nằm trong PostgreSQL, SQL Server… chứ không phải Excel. Khi đó chỉ bước 3 đổi khác.

1. Muốn thử thì chạy [kho-ban-hang.sql](file-mau/kho-ban-hang.sql) trên một PostgreSQL của bạn. File tạo ba bảng cùng dữ liệu ở trên.
2. Tạo một đồ thị trống khác, mở [Dựng từ cơ sở dữ liệu](/task/database).
3. Điền địa chỉ, cổng, tên cơ sở dữ liệu, tên đăng nhập, mật khẩu. Bấm **Lấy danh sách bảng**, chọn ba bảng. Từ đây làm tiếp như bước 4.

Có hai điểm khác:

- **Quan hệ được chọn sẵn.** Trong SQL có dòng `references khach_hang`, tức là *khóa ngoại*. Nguồn đã nói thẳng cột nào chỉ sang bảng nào nên không cần hỏi lại. Cơ sở dữ liệu nào không khai báo khóa ngoại thì bấm **Thêm mối nối** ở từng bảng.
- **Tên lấy theo bảng.** Bảng trong file SQL viết không dấu nên các loại sẽ là `khach_hang`, `don_hang`, còn hai quan hệ mang tên cột `ma_khach_hang`, `ma_san_pham` cho tới khi bạn đổi. Các câu mẫu ở trên phải sửa tên theo.

Cơ sở dữ liệu kia chỉ bị đọc. Máy chủ chỉ nối tới những địa chỉ người cài đặt đã cho phép trong `GRAPH_INGEST_HOSTS`.

## Không ra như trong hình

| Gặp | Vì sao, làm gì |
|---|---|
| Câu truy vấn báo không có loại `khách_hàng`, `của` hoặc `gồm` | Bạn đang ở đồ thị khác: xem ô *Đồ thị đang xem*. Hoặc ở bước 4 bạn đã đặt tên khác, khi đó sửa tên trong câu |
| Mở câu mẫu mà ô truy vấn hiện ngôn ngữ khác | Bấm nút **Ngôn ngữ** để đổi Cypher hay Gremlin |
| Kết quả ra bảng, không ra hình | Câu chỉ trả về chữ và số. Trả về cả đỉnh và cạnh, như câu 2, thì mới có hình |
| Số lượng đơn khác 24 | Bạn chưa xóa đơn DH25 ở bước 16 |
| Không thấy nút Tạo đồ thị | Tài khoản chưa có quyền, nhờ quản trị viên |

Làm xong một vòng này, bạn đã dùng gần hết những gì hay dùng nhất. Chức năng còn lại ở [Hướng dẫn theo từng chức năng](huong-dan.md).

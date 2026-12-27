# Slide thuyết trình

Bộ slide 24 trang nói ba chuyện: phần mềm nhìn từ ngoài, mã Java nhìn từ trong, và vì sao chọn như vậy. Mỗi trang có sẵn lời nói gợi ý.

| Bản | Dùng khi nào |
|---|---|
| [Mở bản trình chiếu trên web](thuyet-trinh/trinh-chieu.html) | Trình bày ngay, không cần cài gì |
| [Tải bản PowerPoint](thuyet-trinh/graph-platform-kien-truc.pptx) | Muốn sửa chữ, đổi màu, thêm trang của mình |

Hai bản cùng nội dung. Sửa bản PowerPoint thì bản trên web không đổi theo.

![Trang 5: một chương trình Java ở giữa, hai kho dữ liệu ở dưới, các phần tùy chọn bên phải](anh/tt05.png)

## Cách trình chiếu

| Muốn | Bấm |
|---|---|
| Sang trang sau, lùi trang trước | Phím mũi tên phải, trái. Trên điện thoại thì vuốt |
| Phủ kín màn hình | Phím F, thoát bằng Esc |
| Xem lời nói gợi ý | Phím N |
| Nhảy tới một trang | Chọn tên trang ở thanh dưới |
| Lưu thành PDF | Nút **In ra PDF**, rồi chọn máy in "Lưu dưới dạng PDF" |

Lời gợi ý hiện ngay trên màn hình đang chiếu, người nghe cũng thấy. Muốn chỉ mình thấy thì dùng bản PowerPoint: lời gợi ý nằm trong phần ghi chú, bật Presenter View khi chiếu.

## Nói gì ở từng phần

Trọn bộ khoảng 40 phút. Chỉ có 20 phút thì bỏ các trang 6, 13, 20 và 24.

| Trang | Phần | Khoảng | Người nghe cần nhớ |
|---|---|---|---|
| 1 đến 4 | Mở đầu | 6 phút | Đồ thị trả lời câu "ai liên quan tới ai", bảng thì phải nối nhiều lần |
| 5 đến 8 | Kiến trúc tổng thể | 10 phút | Một chương trình, hai kho. Mỗi mũi tên ghi hai dòng |
| 9 đến 14 | Kiến trúc mã Java | 10 phút | Modular Monolith, 15 module, chỉ gọi xuống, máy canh ranh giới |
| 15 đến 21 | Vì sao chọn như vậy | 11 phút | Mỗi lựa chọn có lý do quyết định và cái giá |
| 22 đến 24 | Kết | 3 phút | Còn thiếu gì, ba điều cần nhớ, hỏi đáp |

![Trang 10: các module xếp thành bốn tầng, câu hỏi "An mua gì?" đi từ query xuống graphdata, catalog rồi store](anh/tt10.png)

## Chiếu kèm phần mềm

Ba chỗ nên dừng slide và mở phần mềm:

1. Sau trang 4: mở [Làm theo từ đầu đến cuối](bat-dau.md), nhập file kho bán hàng, cho xem bản đồ. Khoảng 5 phút.
2. Ở trang 7 và 8: mở [Mô phỏng: dữ liệu đi đâu](mo-phong.md), bấm từng bước tới lúc dữ liệu nằm trong RocksDB.
3. Sau trang 19: chạy một câu Cypher với `PROFILE` ở đầu, cho xem mỗi bước đọc bao nhiêu mục.

Nhập sẵn dữ liệu trước buổi trình bày. Khi trình bày, nếu bước nhập trục trặc thì chuyển thẳng sang đồ thị đã nhập sẵn.

## Câu hỏi khó và cách trả lời

![Trang 16: đọc trong cùng chương trình khoảng 3 phần triệu giây, gọi qua mạng khoảng 500](anh/tt16.png)

**Đây có phải chép HugeGraph không?** Giao diện web lấy từ Hubble của HugeGraph, đã sửa và thêm tiếng Việt. Máy chủ viết mới hoàn toàn. Nói thẳng câu này từ đầu, đừng đợi bị hỏi.

**Một khối thì sau này phình ra thì sao?** Mỗi module đã có cửa công khai và danh sách được gọi ai. Cần tách thì tách theo đúng ranh giới đó. Chưa tách vì tách ra thì mỗi lần đọc dữ liệu phải đi qua mạng.

**Có nhanh hơn Neo4j không?** Chưa đo trên cùng một máy nên không biết. Số ở trang 21 chỉ so với chính phần mềm này trước khi tối ưu.

**Đồ thị một tỷ cạnh có chạy được không?** Chưa thử. Lớn nhất đã đo là 1 triệu cạnh. Đồ thị phải vừa ổ đĩa của một máy, thuật toán toàn đồ thị phải vừa bộ nhớ.

**Sao không dùng JPA cho quen?** Thông tin đồ thị được nhớ sẵn và nhiều luồng dùng chung một bản, nên bản đó phải là thứ không sửa được, tức là `record`. JPA không dùng `record` làm entity được.

**Con số 500 ở trang 16 lấy ở đâu?** Là ước lượng cho một lần gọi trong mạng nội bộ, không phải số đo. Số 3 bên cạnh thì đo thật.

Nhiều câu hỏi hơn ở mục [Hỏi nhanh, đáp nhanh](kien-truc.md#13-hỏi-nhanh-đáp-nhanh). Lý do đầy đủ của từng lựa chọn ở [Quyết định thiết kế](thiet-ke.md).

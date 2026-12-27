# Mô phỏng: dữ liệu đi đâu

Trang này cho bạn thấy một dòng trong kho dữ liệu biến thành những gì trên đĩa, rồi được đọc ra trả lời câu hỏi như thế nào.

Bấm **Bước tiếp** và nhìn xem dòng nào đổi màu. Muốn nhảy tới một phần thì bấm tên phần đó ở hàng trên cùng.

```mo-phong
mo-phong/kho-ban-hang.json
```

## Nhớ bốn điều

1. **PostgreSQL giữ khung, RocksDB giữ dữ liệu.** Khung gồm: có đồ thị nào, có những loại gì, lấy dữ liệu từ đâu. Dữ liệu là từng khách, từng đơn, từng mũi tên.
2. **Một dòng của bảng thành một đỉnh.** Ô nào chứa mã của bảng khác thì thành mũi tên.
3. **Một mũi tên là hai dòng**, một dòng viết xuôi và một dòng viết ngược. Nhờ vậy hỏi chiều nào cũng nhanh.
4. **Dòng của cùng một người nằm liền nhau**, vì RocksDB luôn xếp theo khóa. Tìm được dòng đầu là đọc tiếp được cả nhóm.

## Trong bảng gọi là gì, trong đồ thị gọi là gì

| Trong kho | Trong đồ thị | Ghi xuống RocksDB |
|---|---|---|
| Một dòng của bảng | Một đỉnh | 1 dòng ở ngăn VERTEX |
| Một ô chứa mã của bảng khác | Một mũi tên (cạnh) | 1 dòng ở OUT, 1 dòng ở IN |
| Một dòng của bảng chỉ để nối hai bảng khác | Một mũi tên | 1 dòng ở OUT, 1 dòng ở IN |
| Ô bình thường: tên, tuổi, giá | Thuộc tính | Nằm trong phần nội dung |

## Những gì trang này đã bỏ bớt

- RocksDB còn vài ngăn phụ: LABEL là danh sách đỉnh và cạnh theo từng loại, INDEX là các chỉ mục để tìm nhanh theo thuộc tính. Mỗi đỉnh và mỗi cạnh có thêm một dòng ở LABEL.
- Trên đĩa mọi thứ là byte chứ không phải chữ. Bật **Hiện con số thật được ghi** để thấy chỗ nào là số. Muốn xem tới từng byte thì đọc [bài Cơ sở dữ liệu và kho đồ thị](hoc/05-luu-tru.md).
- Bật máy lên mà chưa cấu hình gì thì phần khung nằm trong H2, một cơ sở dữ liệu nhỏ đi kèm. Chạy thật thì đổi sang PostgreSQL. Các bảng và các dòng giống hệt nhau.

## Tự làm trên dữ liệu thật

Ba bảng ở trên lấy từ [kho-ban-hang.xlsx](file-mau/kho-ban-hang.xlsx), mỗi bảng lấy vài dòng đầu. Trang [Làm theo từ đầu đến cuối](bat-dau.md) đưa cả file đó vào chương trình, rồi hỏi lại đúng những câu này.

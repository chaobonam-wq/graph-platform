# Giao diện

Ứng dụng React của nền tảng đồ thị, tiếng Việt là ngôn ngữ mặc định, có thêm tiếng Anh. Mã gốc là giao diện Hubble của
Apache HugeGraph, đã sửa lại; giấy phép ở `LICENSE`, phần đã sửa ghi trong `NOTICE`.

## Tìm mã

[Bản đồ dự án](../docs/README.md) có các luồng đọc từ giao diện đến kho. Trong `src`, bắt đầu từ `pages/<màn hình>/index.js`, xem `customHook` cho trạng thái dùng lại và `api/index.js` cho lời gọi máy chủ. Các hàm thuần dùng chung nằm trong `utils` theo mục đích. Xem [chi tiết các nhóm](public/huong-dan/ma-nguon/giao-dien.md).

## Chạy khi phát triển

Cần Node 24 (bản ghi trong `.node-version`) và pnpm đúng bản ghi trong `package.json`.

```sh
pnpm install --frozen-lockfile
pnpm dev
```

Mở <http://127.0.0.1:3000>. Giao diện gọi máy chủ ở `http://127.0.0.1:8080`; máy chủ ở chỗ khác thì đặt biến môi trường
`GRAPH_API_TARGET`.

## Kiểm tra và đóng gói

```sh
pnpm lint          # soát mã
pnpm test:ci       # kiểm thử
pnpm i18n:check    # hai ngôn ngữ có đủ cùng bộ khóa
pnpm build         # tạo thư mục build/
```

Máy chủ tự phục vụ thư mục `build/`, nên khi chạy thật không cần Node.

## Chữ trên giao diện

Mỗi câu chữ nằm trong `src/i18n/resources/vi-VN` và `en-US`, cùng tên file, cùng khóa. Thêm một câu thì thêm vào cả hai.
`pnpm i18n:check` báo ngay khi hai bên lệch nhau.

## Màu, chữ và khung trang

| Muốn đổi | Sửa ở |
|---|---|
| Màu chung, phông chữ, độ bo góc | `src/styles/theme.ts` cho antd, `src/styles/workbench.scss` cho phần còn lại. Hai nơi phải ghi cùng một màu |
| Màu mặc định của các loại đỉnh, loại cạnh | `src/styles/palette.ts`. Mười màu đầu phải giống `COLORS` trong `SchemaDraft.java` của máy chủ |
| Các khu việc, menu | `src/components/Shell/areas.js` |
| Biểu tượng đoán từ tên loại đỉnh | `src/visualization/hubble/kindIcon.ts` |
| Dáng vẻ hình 2D | `src/visualization/runtime/g6/looks.ts` |
| Dáng vẻ hình 3D | `src/modules/component/Canvas3D/scene.js` |

## Bản vá thư viện G6

G6 ghim ở 5.1.1 và được vá bằng `patches/@antv__g6@5.1.1.patch`, pnpm tự áp khi cài. Bản vá sửa bốn chỗ:

- Xuất ảnh PNG luôn giải phóng canvas tạm, kể cả khi lỗi, và chờ tối đa 10 giây.
- Ảnh xuất ra chép đúng hình đang có (nhãn, mũi tên, độ mờ) và tính cả viền, bóng khi lấy khung.
- Bản đồ thu nhỏ cập nhật lại sau khi bố cục đổi.
- `DragElement.destroy()` gỡ hết bộ nghe phím, tránh giữ lại canvas cũ.

Khi nâng bản G6: xem bản mới đã có các sửa này chưa, thử lại xuất ảnh và thay canvas trên trình duyệt thật, rồi mới bỏ bản vá.

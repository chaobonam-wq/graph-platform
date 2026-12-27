# Kiến trúc giao diện

Mở `src/index.js` để xem cách khởi động. Tìm màn hình trong `pages` rồi đi theo các dòng import.

| Cần tìm | Thư mục trong `src` |
|---|---|
| Gọi máy chủ, gắn ngôn ngữ, xử lý lỗi đường truyền | `api/http` |
| Lời gọi theo nghiệp vụ | `api/graph`, `api/admin`, `api/ai` |
| Hook dùng lại | `customHook/graph`, `customHook/request`, `customHook/ui` |
| Hàm hỗ trợ | `utils/graph`, `utils/query`, `utils/navigation`, `utils/auth`, `utils/config/config`, `utils/format`, `utils/form` |
| Điều phối và vẽ | `visualization/runtime/controller`, `visualization/runtime/g6` |
| Bài thử chung nhiều màn hình | `contracts` |

Tệp `*.test.js` và `*.test.ts` của từng chức năng nằm cạnh mã được thử.

Giao diện là một chương trình riêng, viết bằng **React**, chạy trong trình duyệt. Nó không giữ dữ liệu nào đáng kể: mọi thứ lấy từ máy chủ qua API. Dựng xong nó thành một thư mục file tĩnh (`graph-ui/build`), và chính máy chủ Java gửi các file đó cho trình duyệt.

```text
Người bấm
   │
   ▼
pages/        màn hình ứng với một địa chỉ web
   │ dùng
   ├──► modules/        phần ruột lớn: truy vấn, thuật toán, tác vụ
   │        └──► visualization/   bộ vẽ đồ thị, không biết gì về máy chủ
   ├──► components/     mảnh dùng chung nhiều màn hình
   ├──► customHook/     cách làm dùng lại: tải dữ liệu, nhớ lựa chọn
   └──► api/            nơi duy nhất gọi máy chủ
            │  HTTP + JSON
            ▼
       graph-server
```

Ba điều cần nhớ khi mở mã:

- **Thành phần** (component) là một hàm trả về giao diện. `<GraphSelect />` là gọi hàm `GraphSelect` rồi đặt kết quả vào chỗ đó.
- **Hook** là hàm tên bắt đầu bằng `use`, giúp thành phần nhớ dữ liệu hoặc làm việc khi mở ra.
- File `index.js` trong một thư mục là file chính của thư mục đó.

Một phần mã giao diện sửa từ Hubble của Apache HugeGraph. Những file đó còn dòng ghi nguồn ở đầu và phải được giữ nguyên dòng đó, xem `graph-ui/NOTICE`.

## Công nghệ

| Việc | Dùng |
|---|---|
| Dựng màn hình | React 19, thành phần có sẵn của antd 6 |
| Đi giữa các trang | React Router 7 |
| Gọi máy chủ | axios, gom trong `src/api` |
| Vẽ đồ thị 2D và 3D | G6 5, 3d-force-graph trên three.js |
| Ô viết câu truy vấn | CodeMirror 6 |
| Biểu đồ | echarts 6 |
| Đa ngôn ngữ | i18next, chữ nằm trong file JSON |
| Đóng gói | Vite 8 |
| Kiểm thử | Jest cho từng phần, Playwright cho cả trình duyệt |

## Màn hình nào ở thư mục nào

| Trên menu | Thư mục |
|---|---|
| Trang chủ | `pages/Navigation`, ruột ở `modules/navigation` |
| Tìm dữ liệu | `pages/Explore` |
| Truy vấn, Thuật toán, Tác vụ | `pages/GraphAnalysis`, ruột ở `modules/analysis`, `modules/algorithm`, `modules/asyncTasks` |
| Hỏi đáp, Tài liệu, Đề xuất, Mô hình AI | `pages/Ai` |
| Đồ thị, Không gian, Cấu trúc | `pages/Graph`, `pages/GraphSpace`, `pages/GraphDetail`, `pages/Meta`, `pages/Schema` |
| Nhập dữ liệu | `pages/Ingest` |
| Tài khoản, Vận hành, Hồ sơ | `pages/Account`, `pages/Operations`, `pages/My` |
| Trợ giúp | `pages/Help` |

## Các file ở `graph-ui`

| File | Để làm gì |
|---|---|
| `index.html` | Trang HTML duy nhất. Chỉ có một thẻ `<div id="root">`, React vẽ mọi thứ vào đó |
| `package.json` | Thư viện đang dùng và các lệnh: `start`, `build`, `test`, `lint` |
| `pnpm-lock.yaml` | Phiên bản chính xác của từng thư viện, máy tự ghi, không sửa tay |
| `pnpm-workspace.yaml` | Luật cài đặt: thư viện nào được chạy mã lúc cài, bản vá nào được áp |
| `vite.config.mjs` | Cách dựng và máy chủ phát triển ở cổng 3000; chuyển `/api/v1.3` sang máy chủ Java |
| `eslint.config.mjs` | Luật soát lỗi mã. Có một cảnh báo là coi như hỏng |
| `tsconfig.json` | Kiểm kiểu cho phần viết bằng TypeScript: `visualization`, `styles` |
| `jest.config.cjs` | Cách chạy kiểm thử |
| `.node-version` | Phiên bản Node cần dùng |
| `LICENSE`, `NOTICE` | Giấy phép của phần có gốc từ Hubble |
| `public/` | File gửi nguyên cho trình duyệt: biểu tượng, và tài liệu trong `huong-dan/` |
| `patches/` | Bản vá cho thư viện vẽ G6: sửa hai chỗ không dọn dẹp khi đóng hình |
| `scripts/check-i18n.js` | Soát bộ chữ: hai ngôn ngữ có đủ các mục như nhau không |
| `scripts/dev-proxy.cjs` | Địa chỉ máy chủ Java khi phát triển, đổi bằng biến `GRAPH_API_TARGET` |
| `scripts/test-asset.cjs`, `scripts/test-globals.cjs` | Hai file nhỏ giúp kiểm thử chạy được ngoài trình duyệt |

File kiểm thử nằm **ngay cạnh** file được thử: `useLoad.js` có `useLoad.test.js`. File `.module.scss` là kiểu dáng của thành phần cùng thư mục. Hai loại này không liệt kê riêng.

## Phần nền

### Đi theo một việc: mở trang Hỏi đáp

1. `index` vẽ `App`. `App` hỏi máy chủ những chức năng nào đang bật.
2. `auth/AuthContext` hỏi người đang vào là ai. Chưa đăng nhập thì về trang đăng nhập.
3. `routes` xem địa chỉ trên thanh trình duyệt rồi chọn trang. Mỗi trang chỉ được tải khi cần, nhờ `routes/page`.
4. Trang gọi `customHook/request/useLoad` để lấy dữ liệu, hàm lấy dữ liệu nằm ở `api/ai/ai`.
5. Mọi lời gọi đi qua `api/http/request`: gắn ngôn ngữ, bắt lỗi, hết phiên thì đưa về trang đăng nhập.

### `src`

Ngay trong `src`: hai file khởi động và một file chuẩn bị cho kiểm thử.

*3 file mã.*

### `src/api`

Mọi lời gọi tới máy chủ. Mỗi file ứng với một phần của API. Màn hình không bao giờ tự gọi `fetch` hay `axios`, mà gọi hàm ở đây.

*16 file mã.*

### `src/auth`

Ai đang đăng nhập, được làm gì, và tự đăng xuất khi để không quá lâu.

*3 file mã.*

### `src/routes`

Địa chỉ nào mở trang nào.

*2 file mã.*

### `src/customHook`

Các hook dùng chung. Hầu hết chỉ vài chục dòng, là chỗ tốt nhất để học React trong dự án này.

*13 file mã.*

### `src/utils`

Hàm nhỏ không vẽ gì: đổi ngày giờ, viết số, đọc tên, kiểm ô nhập. Nhiều file đọc xong trong một phút.

*36 file mã.*

### `src/styles`

Màu sắc, cỡ chữ, khoảng cách của cả giao diện. Đổi ở đây là đổi mọi màn hình.

*2 file mã.*

### `src/i18n`

Chữ hiện trên màn hình. Mã không viết thẳng tiếng Việt mà gọi `t('help.title')`, chữ thật nằm trong các file JSON của `vi-VN` và `en-US`. Hai bên phải có đúng các mục như nhau.

| File JSON | Chữ của phần nào |
|---|---|
| `components/common.json` | Dùng chung: nút, báo lỗi, trợ giúp |
| `components/board.json` | Trang phân tích |
| `modules/home.json` | Trang chủ |
| `modules/pages.json` | Các trang: đồ thị, không gian, cấu trúc, hồ sơ |
| `modules/analysis.json` | Truy vấn, thuật toán, tác vụ |
| `modules/modules.json` | Khung vẽ và các bảng cạnh nó |
| `modules/manage.json` | Phần quản lý |
| `modules/admin.json` | Tài khoản, vận hành |
| `modules/ingest.json` | Nhập dữ liệu |
| `modules/ai.json` | Hỏi đáp, tài liệu, đề xuất |
| `modules/explore.json` | Tìm dữ liệu, hồ sơ một mục |

*8 file mã.*

## Thành phần dùng chung

### `components/Shell`

Khung bao quanh mọi trang: thanh trên cùng, menu trái, và chỗ đặt nội dung.

*5 file mã.*

### `components/CodeEditor`

Ô viết câu truy vấn có tô màu và gợi ý, dựng trên thư viện CodeMirror 6.

*5 file mã.*

### `Chọn không gian, đồ thị, đỉnh`

Những thành phần trả lời câu "đang làm việc trên cái gì".

*9 file mã.*

### `Ô nhập liệu`

Các ô nhập có thêm chút hiểu biết so với ô có sẵn của antd.

*9 file mã.*

### `Trình bày và khung trang`

Cách hiện dữ liệu, thông báo và các mảnh nhỏ của trang.

*18 file mã.*

## Các trang màn hình

### `pages/Explore`

**Tìm dữ liệu** và hồ sơ của một đỉnh. Màn hình dành cho người không viết câu truy vấn.

*6 file mã.*

### `pages/Ai`

Bốn màn hình dùng AI: hỏi đáp, tài liệu, duyệt đề xuất, và cấu hình mô hình.

*2 file mã.*

### `pages/Ai/ask`

Màn hình **Hỏi đáp**.

*6 file mã.*

### `pages/Ai/documents`

Màn hình **Tài liệu**.

*3 file mã.*

### `pages/Ai/proposals`

Màn hình **Dựng đồ thị từ văn bản**: nhờ AI đọc, rồi người duyệt từng mục.

*11 file mã.*

### `pages/Ai/settings`

Màn hình **Mô hình AI**, chỉ quản trị hệ thống thấy.

*5 file mã.*

### `pages/Graph`

Màn hình **Đồ thị**: danh sách, tạo, đổi tên, nhân bản, xóa.

*6 file mã.*

### `pages/GraphDetail`

Trang **Tổng quan** của một đồ thị.

*1 file mã.*

### `pages/GraphSpace`

Màn hình **Không gian**.

*3 file mã.*

### `pages/Meta`

Màn hình **Cấu trúc**: xem bằng hình hoặc bằng bảng, thêm sửa xóa thuộc tính, loại đỉnh, loại cạnh, chỉ mục.

*17 file mã.*

### `pages/Schema`

Màn hình **Mẫu cấu trúc** của một không gian.

*4 file mã.*

### `pages/Ingest`

Mọi cách đưa dữ liệu vào. Hai file chung nằm ngay đây, mỗi cách nhập một thư mục con.

*1 file mã.*

### `pages/Ingest/quick`

**Nhập nhanh từ file**: không cần khai báo cấu trúc trước.

*8 file mã.*

### `pages/Ingest/relational`

Dựng đồ thị từ **cả bộ file** hoặc từ **một cơ sở dữ liệu**.

*13 file mã.*

### `pages/Ingest/job`

**Việc nhập** tự khai báo: danh sách, soạn, theo dõi.

*12 file mã.*

### `pages/Ingest/source`

**Nguồn dữ liệu** đã khai báo.

*3 file mã.*

### `pages/Ingest/changes`

Gửi thay đổi ra Kafka.

*1 file mã.*

### `pages/Account`

Màn hình **Tài khoản và quyền**: tài khoản, thành viên, vai trò, địa chỉ mạng.

*10 file mã.*

### `pages/Operations`

Màn hình **Vận hành**: tình hình máy chủ, việc đang chạy, sao lưu, nhật ký.

*14 file mã.*

### `pages/My`

**Hồ sơ của tôi**.

*5 file mã.*

### `pages/Login`

Trang đăng nhập.

*1 file mã.*

### `pages/Help`

Trang trợ giúp bạn đang đọc.

*5 file mã.*

### `Các trang chỉ làm vỏ`

Vài dòng mỗi file: nhận địa chỉ rồi gọi phần ruột ở `src/modules`.

*4 file mã.*

## Phân tích và vẽ đồ thị

### Đi theo một việc: bấm "Chạy" ở trang Truy vấn

1. `modules/analysis/QueryBar/Home` là ô viết câu; bấm **Chạy** gọi hàm của `modules/analysis/Home`.
2. `modules/analysis/Home` gửi câu qua `api/graph/analysis` và giữ kết quả.
3. `modules/analysis/QueryResult/Home` chọn cách hiện: hình, bảng, JSON hay cách chạy.
4. Xem dạng hình thì `modules/analysis/QueryResult/GraphResult/Home` dựng khung với các nút xung quanh; `modules/component/Graph/useAnalysisGraph` nối nút bấm với hình.
5. `visualization/hubble/adapter` đổi dữ liệu của máy chủ sang dạng bộ vẽ hiểu; `visualization/react/GraphCanvas` đặt khung vẽ vào trang; `visualization/runtime/controller/GraphController` giữ dữ liệu và xếp hàng các lần thay đổi; `visualization/runtime/g6/G6Runtime` nói chuyện với G6.
6. Chuyển sang 3D thì `modules/component/Canvas3D` vẽ thay, bằng thư viện three.js.

### `visualization/model`

Dữ liệu của hình: đỉnh, cạnh, kiểu vẽ. Chỉ là dữ liệu và hàm tính, không đụng tới màn hình.

*5 file mã.*

### `visualization/runtime`

Bộ máy vẽ: nối với thư viện G6, xếp hàng các thay đổi, sắp xếp vị trí.

*9 file mã.*

### `visualization/react`

Bọc bộ máy vẽ thành một thành phần React.

*2 file mã.*

### `visualization/hubble`

Đổi dữ liệu và kiểu vẽ mà máy chủ lưu sang dạng của bộ vẽ.

*4 file mã.*

### `modules/GraphAnalysis và Context`

Vỏ chung của ba trang Truy vấn, Thuật toán, Tác vụ.

*2 file mã.*

### `modules/analysis`

Trang **Truy vấn**.

*19 file mã.*

### `modules/algorithm`

Trang **Thuật toán**.

*22 file mã.*

### `modules/asyncTasks`

Trang **Tác vụ**.

*5 file mã.*

### `modules/navigation`

Ruột của trang chủ.

*1 file mã.*

### `modules/component/Graph và Canvas3D`

Khung vẽ 2D và 3D, dùng chung cho trang Truy vấn và trang Thuật toán.

*10 file mã.*

### `modules/component/layoutConfigPanel`

Bảng **Sắp xếp**: mỗi kiểu sắp xếp đỉnh có một biểu mẫu riêng.

*9 file mã.*

### `modules/component/StatisticsPanel`

Bảng **Thống kê** cạnh hình.

*7 file mã.*

### `modules/component: thêm, sửa, lọc`

Các ngăn kéo để thêm đỉnh, thêm cạnh, sửa, tìm quanh một đỉnh, lọc hình và đổi kiểu hiển thị.

*18 file mã.*

### `modules/component: nút và chú giải`

Các nút nhỏ trên thanh công cụ của hình. Mỗi nút một file, phần lớn dưới 60 dòng.

*19 file mã.*

## Một yêu cầu đi từ nút bấm tới máy chủ

1. Người bấm **Lưu**. Hàm `onFinish` của biểu mẫu trong `pages/…` chạy.
2. Nó gọi một hàm trong `src/api`, ví dụ `addVertex(space, graph, values)`.
3. Hàm đó đi qua `src/api/http/request.js`. Đây là chỗ chung cho mọi lời gọi: thêm địa chỉ gốc `/api/v1.3`, mở khuôn `{status, data, message}`, hiện câu lỗi, và đưa về trang đăng nhập khi phiên hết.
4. Thành công thì màn hình tải lại phần dữ liệu đã đổi.

## Sửa và dựng lại giao diện

```powershell
cd graph-ui
pnpm install        # lần đầu
pnpm start          # mở ở cổng 3000, sửa là thấy ngay; lời gọi API được chuyển sang máy chủ Java
pnpm lint           # soi lỗi
pnpm test:ci        # kiểm thử
pnpm build          # dựng ra thư mục build cho máy chủ dùng
```

Đổi chữ trên màn hình thì sửa ở `src/i18n/resources/vi-VN`, và nhớ sửa cả `en-US`: hai bên phải có đúng những mục như nhau.

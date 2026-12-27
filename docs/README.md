# Bản đồ mã nguồn

Nếu đang tìm nơi sửa một tính năng, chọn dòng gần nhất dưới đây. Nếu muốn hiểu cách các lớp phối hợp, đọc tiếp ví dụ tìm một đỉnh.

| Việc cần làm | Giao diện | Bắt đầu ở máy chủ |
|---|---|---|
| Tài khoản, vai trò, quyền | [Account](../graph-ui/src/pages/Account) | [auth](../graph-server/src/main/java/vn/graphplatform/auth/package-info.java) |
| Không gian và đồ thị | [Graph](../graph-ui/src/pages/Graph) | [catalog](../graph-server/src/main/java/vn/graphplatform/catalog/package-info.java) |
| Nhãn và chỉ mục | [Meta](../graph-ui/src/pages/Meta) | [schema](../graph-server/src/main/java/vn/graphplatform/schema/package-info.java) |
| Đọc và sửa đỉnh, cạnh | [Explore](../graph-ui/src/pages/Explore) | [graphdata](../graph-server/src/main/java/vn/graphplatform/graphdata/package-info.java) |
| Cypher, Gremlin và tìm kiếm | [analysis](../graph-ui/src/modules/analysis) | [query](../graph-server/src/main/java/vn/graphplatform/query/package-info.java) |
| Thuật toán | [algorithm](../graph-ui/src/modules/algorithm) | [algorithm](../graph-server/src/main/java/vn/graphplatform/algorithm/package-info.java) |
| Nhập và xuất dữ liệu | [Ingest](../graph-ui/src/pages/Ingest) | [ingest](../graph-server/src/main/java/vn/graphplatform/ingest/package-info.java) |
| Hỏi đáp và đề xuất từ văn bản | [Ai](../graph-ui/src/pages/Ai) | [ai](../graph-server/src/main/java/vn/graphplatform/ai/package-info.java) |
| Theo dõi tác vụ | [asyncTasks](../graph-ui/src/modules/asyncTasks) | [task](../graph-server/src/main/java/vn/graphplatform/task/package-info.java) |
| Giám sát và sao lưu | [Operations](../graph-ui/src/pages/Operations) | [operations](../graph-server/src/main/java/vn/graphplatform/operations/package-info.java) |
| Đồng bộ giữa các máy | [cluster](../graph-ui/src/pages/Operations/cluster) | [cluster](../graph-server/src/main/java/vn/graphplatform/cluster/package-info.java) |

Bốn miền còn lại lo [HTTP và lỗi trả về](../graph-server/src/main/java/vn/graphplatform/web/package-info.java), [giới hạn thực thi](../graph-server/src/main/java/vn/graphplatform/execution/package-info.java), [lưu trữ](../graph-server/src/main/java/vn/graphplatform/store/package-info.java) và [tiện ích dùng chung](../graph-server/src/main/java/vn/graphplatform/shared/package-info.java). Mỗi `package-info.java` mô tả công việc và các nhóm mà miền được phép gọi.

## Lần theo một lần tìm đỉnh

1. [Explore.js](../graph-ui/src/pages/Explore/Explore.js) dùng [useSearch.js](../graph-ui/src/customHook/graph/useSearch.js) để theo dõi nội dung đang gõ. Lệnh `api.explore.search` nằm trong [api/graph/explore.js](../graph-ui/src/api/graph/explore.js).
2. [ExploreController.search](../graph-server/src/main/java/vn/graphplatform/query/web/ExploreController.java) lấy đồ thị rồi gọi [ExploreService.searchVertices](../graph-server/src/main/java/vn/graphplatform/query/application/ExploreService.java). Ô tìm kiếm trống thì duyệt từng trang. Có chữ thì đi qua [NameSearch](../graph-server/src/main/java/vn/graphplatform/query/search/NameSearch.java).
3. [ExecutionEngine.readNow](../graph-server/src/main/java/vn/graphplatform/execution/runtime/ExecutionEngine.java) giới hạn thời gian đọc. [GraphSessions.reading](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java) tìm kho qua [GraphStoreAccess](../graph-server/src/main/java/vn/graphplatform/catalog/storage/GraphStoreAccess.java).
4. [GraphStore.read](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java) giữ kho mở. [StoreSessions.read](../graph-server/src/main/java/vn/graphplatform/store/session/StoreSessions.java) tạo [SnapshotReader](../graph-server/src/main/java/vn/graphplatform/store/session/SnapshotReader.java) để mọi lần đọc trong cùng phiên nhìn thấy dữ liệu ở cùng một thời điểm.

Đặt điểm dừng ở bước cần xem rồi chạy [ExploreTest](../graph-server/src/test/java/vn/graphplatform/query/web/ExploreTest.java). Muốn xem riêng giao diện, mở [useSearch.test.js](../graph-ui/src/customHook/graph/useSearch.test.js).

## Đọc phần lưu trữ

| Cần biết | Tệp nên mở |
|---|---|
| Đường dẫn, bộ nhớ, thời gian chờ | [config/StoreProperties](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java) |
| Khi nào tạo, mở, sao chép hoặc đóng kho | [engine/GraphStores](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStores.java) và [engine/StoreEngine](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java) |
| Khóa khi dùng kho và đổi schema | [engine/GraphStore](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java) |
| Ai thử lại khi ghi xung đột | [session/StoreSessions](../graph-server/src/main/java/vn/graphplatform/store/session/StoreSessions.java) |
| Giao dịch chốt và khôi phục ra sao | [session/StoreTransaction](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) |
| Tên bảng, cách ghi khóa và giá trị | [model/Table](../graph-server/src/main/java/vn/graphplatform/store/model/Table.java) và [bytes](../graph-server/src/main/java/vn/graphplatform/store/bytes) |
| Phát lại thay đổi, xử lý lỗi | [engine/Replica](../graph-server/src/main/java/vn/graphplatform/store/engine/Replica.java), [log](../graph-server/src/main/java/vn/graphplatform/store/log) và [error](../graph-server/src/main/java/vn/graphplatform/store/error) |

Khi ghi, `GraphStore.write` giữ khóa cho cả lượt. `StoreSessions.write` tạo giao dịch mới mỗi lần thử và chỉ trả kết quả sau khi chốt. Xem [GraphStoreTest](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java), [TogetherTest](../graph-server/src/test/java/vn/graphplatform/store/session/TogetherTest.java) và [ReplicaTest](../graph-server/src/test/java/vn/graphplatform/store/engine/ReplicaTest.java).

## Đặt tệp mới ở đâu

- **Java** — Chọn miền theo chức năng. Trong miền, `web` nhận HTTP, `application` phối hợp công việc, `domain` giữ quy tắc và `persistence` làm việc với SQL. `api`, `model` và `event` chứa hợp đồng, kiểu dữ liệu và sự kiện. Miền lớn có thể chia theo tính năng trước, như [ingest/job](../graph-server/src/main/java/vn/graphplatform/ingest/job).
- **Tiện ích Java** — [shared](../graph-server/src/main/java/vn/graphplatform/shared) chia thành `paging`, `text`, `runtime`, `security` và `error`. Ví dụ, kiểm tra tên ở [Names](../graph-server/src/main/java/vn/graphplatform/shared/text/Names.java), phân trang ở [Paging](../graph-server/src/main/java/vn/graphplatform/shared/paging/Paging.java).
- **React** — Đặt phần riêng của màn hình trong [pages](../graph-ui/src/pages). Lời gọi máy chủ ở [api](../graph-ui/src/api), hook dùng lại ở [customHook](../graph-ui/src/customHook), hàm hỗ trợ ở [utils](../graph-ui/src/utils). Xem [bản đồ giao diện](../graph-ui/public/huong-dan/ma-nguon/giao-dien.md).
- **Kiểm thử** — Java có [support](../graph-server/src/test/java/vn/graphplatform/support), [integration](../graph-server/src/test/java/vn/graphplatform/integration), [performance](../graph-server/src/test/java/vn/graphplatform/performance) và [architecture](../graph-server/src/test/java/vn/graphplatform/architecture). Các bài thử riêng từng miền nằm trong thư mục mang tên miền. Bài thử React ở cạnh mã được thử, riêng các bài kiểm tra nhiều màn hình nằm trong [contracts](../graph-ui/src/contracts).

[ModuleTest](../graph-server/src/test/java/vn/graphplatform/architecture/ModuleTest.java) kiểm tra ranh giới Java. [source-layout.test.js](../graph-ui/src/contracts/source-layout.test.js) kiểm tra thư mục dùng chung của React.

## Tài liệu liên quan

[Chạy ứng dụng](../README.md) · [Đóng góp](../CONTRIBUTING.md) · [Thiết kế](THIET-KE.md) · [Đặc tả](DAC-TA.md) · [Lõi lưu trữ](COT-LOI.md) · [Đọc từng lớp](../graph-ui/public/huong-dan/ma-nguon/ban-do.md) · [Học Java](HOC-JAVA-SPRING-BOOT.md) · [Kế hoạch](KE-HOACH.md) · [Lịch sử](THIET-KE-LICH-SU.md)

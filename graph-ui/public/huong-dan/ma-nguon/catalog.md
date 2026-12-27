# catalog: không gian và đồ thị

`catalog` là **sổ danh bạ** của cả hệ thống. Nó trả lời: có những không gian nào, trong mỗi không gian có những đồ thị nào, và dữ liệu của mỗi đồ thị nằm ở thư mục nào trên đĩa. Bản thân nó **không** biết đồ thị có bao nhiêu đỉnh, loại đỉnh nào, cạnh nối ra sao. Những việc đó thuộc [`graphdata`](graphdata.md) và [`schema`](schema.md).

Hãy hình dung một thư viện. `catalog` là quyển sổ ghi "sách Toán lớp 12 ở kệ B3". Muốn đọc nội dung sách thì phải ra kệ, và người trông kệ là người khác.

## Một ví dụ đi suốt module

Bạn làm ở một ngân hàng và muốn xem các tài khoản chuyển tiền cho nhau thế nào. Bạn làm bốn việc trên giao diện:

| Bạn bấm | Module làm gì | Chỗ trong mã |
|---|---|---|
| Tạo không gian `ngan_hang` | Thêm một dòng vào bảng `space` | [`SpaceService.create`](catalog/dich-vu.md#spaceservicecreate) |
| Tạo đồ thị `giao_dich` | Thêm một dòng vào bảng `graph` **và** tạo một thư mục RocksDB trống | [`GraphService.create`](catalog/dich-vu.md#graphservicecreate) |
| Ghi chú "người phụ trách: An" cho đồ thị | Thêm một dòng vào bảng `graph_variable` | [`GraphVariableService.put`](catalog/dich-vu.md#graphvariableserviceput) |
| Xóa đồ thị | Xóa dòng trong `graph`, ghi tên thư mục vào sổ chờ dọn, dọn thật sau đó | [`GraphService.delete`](catalog/dich-vu.md#graphservicedelete), [`StoreCleaner.clean`](catalog/dich-vu.md#storecleanerclean) |

Sau hai bước đầu, trong SQL có:

```text
space                                      graph
id | name      | nickname  | max_graphs    id | space     | name      | store      | version | is_default
 7 | ngan_hang | Ngân hàng | 100           42 | ngan_hang | giao_dich | 3f2a-…-91c |       1 | true
```

Cột `store` là tên thư mục, đặt ngẫu nhiên: `data/graphs/3f2a-…-91c`. Vì sao không đặt luôn là `giao_dich`? Vì có lúc một đồ thị phải **đổi kho** (xóa trắng, khôi phục từ bản sao lưu). Khi đó chỉ cần tạo một thư mục mới rồi sửa một ô trong bảng. Người đang đọc thư mục cũ vẫn đọc nốt được.

## Bản đồ thư mục

```text
catalog/
  package-info.java
  api/
    GraphCatalog.java
    GraphDetail.java
    GraphLifecycle.java
    GraphSettings.java
    GraphVariables.java
    package-info.java
  application/
    GraphService.java
    GraphVariableService.java
    KnownGraphs.java
    SpaceService.java
    StoreCleaner.java
  domain/
    GraphVariable.java
    Space.java
    UnusedStore.java
  event/
    GraphCleared.java
    GraphCloned.java
    GraphCreated.java
    GraphDeleted.java
    GraphReplaced.java
    package-info.java
    SpaceDeleted.java
  model/
    Graph.java
    package-info.java
  persistence/
    GraphRepository.java
    GraphVariableRepository.java
    SpaceRepository.java
    UnusedStoreRepository.java
  storage/
    GraphStoreAccess.java
    package-info.java
  version/
    GraphVersion.java
    package-info.java
  web/
    GraphController.java
    GraphVariableController.java
    SpaceController.java
```

Đọc cây trên theo ba lớp:

- **Lớp vỏ, module khác được chạm vào**: `api` (nhờ làm hộ việc gì), `model` (kiểu dữ liệu đi ra ngoài), `event` (tin báo khi có chuyện), cùng hai cửa hẹp `storage` và `version` chỉ mở cho vài module.
- **Phần ruột chia theo bốn lớp**: `web` nhận HTTP (`…Controller`), `application` quyết định (`…Service`), `domain` giữ luật và kiểu dữ liệu riêng, `persistence` nói chuyện với SQL (`…Repository`). Ba việc không gian, đồ thị, biến đi qua cùng bốn lớp đó, nên cần sửa về biến thì tìm chữ `GraphVariable`.
- **Việc chạy ngầm**: [`StoreCleaner`](catalog/dich-vu.md#storecleanerjava) trong `application`.

## Vì sao một lớp GraphService nhận tới năm hợp đồng

```text
                         GraphService (một lớp, một bảng graph)
        ┌──────────────┬───────────────┬──────────────────┬────────────────┐
  GraphCatalog   GraphLifecycle   GraphSettings    GraphStoreAccess    GraphVersion
   tra cứu        tạo, chép,       lựa chọn đi      lấy kho RocksDB     khóa và số
                  xóa trắng, xóa   kèm              của đồ thị          phiên bản
        │              │                │                  │                │
  gần như mọi    operations,       graphdata,        graphdata,         schema,
  module dùng    ingest…           ingest…           operations         operations
```

Các việc này đều sửa cùng một bảng và dùng chung một bộ nhớ đệm, nên để trong một lớp cho dễ giữ đúng. Nhưng module khác chỉ nhìn thấy phần nó cần. Ví dụ [`ai`](ai.md) chỉ xin `GraphCatalog`, nên trong mã của [`ai`](ai.md) không có cách nào viết được lệnh xóa đồ thị.

Hai nguyên tắc trong bộ SOLID nằm ở đây:

- *Interface Segregation*: chia hợp đồng nhỏ theo người dùng, không bắt ai thấy cả nắm hàm họ không cần.
- *Dependency Inversion*: bên gọi phụ thuộc vào lời hứa (`GraphCatalog`), không phụ thuộc vào người làm (`GraphService`). Mai kia tách `GraphService` làm hai lớp thì bên gọi không phải sửa dòng nào.

## Ba bài toán khó mà module này giải

### 1. Hai người cùng tạo đồ thị, không được vượt giới hạn

Không gian cho tối đa 100 đồ thị, đang có 99. An và Bình bấm "Tạo" cùng lúc.

```text
Không khóa:                              Có khóa (đang dùng):
An:   đếm thấy 99  ─┐                    An:   select … for update  → giữ dòng không gian
Bình: đếm thấy 99  ─┤ cùng lúc           Bình: select … for update  → phải đứng chờ
An:   99 < 100, thêm│                    An:   đếm 99, thêm, chốt   → nhả
Bình: 99 < 100, thêm┘                    Bình: được vào, đếm 100    → báo "đã đủ 100 đồ thị"
Kết quả: 101, sai                        Kết quả: 100, đúng
```

Đây là *race condition*, và cách chữa tên là *pessimistic locking*. Xem [`SpaceRepository`](catalog/luat-va-bang.md#spacerepositoryjava) và [`GraphService.add`](catalog/dich-vu.md#graphserviceadd).

### 2. SQL biết hủy, thư mục trên đĩa thì không

Tạo đồ thị là làm hai việc ở hai nơi: thêm dòng SQL và tạo thư mục RocksDB. SQL có giao dịch, lỗi thì tự quay lại như cũ. Thư mục thì không. Module xử lý theo hai chiều:

- **Tạo mà hỏng**: [`GraphService.newStore`](catalog/dich-vu.md#graphservicenewstore) đăng ký sẵn một việc "nếu giao dịch không chốt thì xóa thư mục vừa tạo".
- **Xóa**: không xóa thư mục ngay, mà ghi tên nó vào bảng `unused_store` **trong cùng giao dịch**. Chốt xong thì [`StoreCleaner`](catalog/dich-vu.md#storecleanerjava) mới dọn ở nền. Mất điện giữa chừng? Bật lại máy, danh sách vẫn còn, dọn tiếp.

### 3. Nhớ sẵn cho nhanh mà không bao giờ đưa bản cũ

Đọc một đỉnh cũng phải hỏi "đồ thị này đang ở kho nào, phiên bản mấy". Hỏi SQL mỗi lần thì chậm, nên [`KnownGraphs`](catalog/dich-vu.md#knowngraphsjava) nhớ sẵn trong bộ nhớ. Cái khó là không được đưa ra bản cũ khi vừa có người đổi. Cách làm: trước khi đổi thì báo "đang đổi", từ lúc đó ai hỏi cũng phải đọc thẳng SQL, đổi xong mới được nhớ lại. Phần giải thích từng dòng ở [trang Đồ thị](catalog/dich-vu.md#knowngraphsjava).

## Khi một đồ thị bị xóa, ai biết và làm gì

`catalog` không gọi thẳng tới các module khác để bảo họ dọn. Nó chỉ phát một tin `GraphDeleted`. Ai quan tâm thì tự nghe:

```text
GraphService.delete ──phát──► GraphDeleted
                                  │  (chạy ngay, cùng một giao dịch SQL)
   ├─► GraphVariableService   xóa các biến
   ├─► SchemaService          xóa khai báo loại đỉnh, loại cạnh
   ├─► QueryService           xóa lịch sử và câu đã lưu
   ├─► TaskService            hủy và xóa tác vụ
   ├─► ImportService          xóa việc nhập
   ├─► ChangeSender           thôi gửi thay đổi
   ├─► BackupPlans            bỏ lịch sao lưu
   └─► DocumentService, ProposalService   xóa tài liệu và đề xuất
```

Cách này tên là *Observer* hay *Domain Event*. Được gì? Mai này thêm một module mới có dữ liệu gắn với đồ thị thì chỉ viết thêm một hàm nghe ở module đó, không đụng tới `catalog`. Vì các hàm nghe chạy chung giao dịch, một hàm lỗi thì cả việc xóa bị hủy: không bao giờ có cảnh đồ thị mất mà việc nhập còn.

## Muốn sửa hoặc thêm thì đụng vào đâu

| Bạn muốn | Các bước |
|---|---|
| Thêm một trường cho đồ thị, ví dụ "phòng ban" | 1. Thêm file SQL `V15__….sql` với `alter table graph add column department …`. 2. Thêm trường vào record [`Graph`](catalog/hop-dong.md#graphjava) và mọi hàm `with…` của nó (trình biên dịch sẽ chỉ từng chỗ thiếu). 3. Điền giá trị ở [`GraphService.add`](catalog/dich-vu.md#graphserviceadd). 4. Đưa ra giao diện ở hàm `view` của [`GraphController`](catalog/dich-vu.md#graphcontrollerjava) |
| Đổi số đồ thị tối đa của một không gian | Hằng `MOST_GRAPHS` trong [`SpaceService`](catalog/dich-vu.md#spaceservicejava) |
| Thêm thông tin của module khác vào danh sách đồ thị | Viết một lớp thực hiện [`GraphDetail`](catalog/hop-dong.md#graphdetailjava) ở module đó. Không sửa gì trong `catalog` |
| Làm một việc khi có đồ thị mới | Viết hàm `@EventListener` nhận `GraphCreated` ở module của bạn |
| Thêm địa chỉ API | Thêm hàm vào Controller, gắn đủ một nhãn [`@Allow.GraphReader`](annotation.md#allowgraphreader) (hoặc nhãn quyền khác) và [`@Audit`](annotation.md#audit) nếu không phải GET. Quên thì `AllowTest` báo lỗi |

**Đừng làm:** đừng sửa bảng `graph` ở nơi nào mà không gọi [`GraphService.nextVersion`](catalog/dich-vu.md#graphservicenextversion) trước. Bỏ bước đó thì hai người đổi cùng lúc sẽ đè lên nhau, và [`KnownGraphs`](catalog/dich-vu.md#knowngraphsjava) đưa ra bản cũ.

## Kiểm thử của module

`GraphServiceTest` (tên, giới hạn, dọn kho), `KnownGraphsTest` (bộ nhớ đệm không đưa bản cũ, thử với nhiều luồng), và phần API nằm trong `ApiTest`, `OperationsApiTest`. Chạy riêng: `mvn test -Dtest=GraphServiceTest,KnownGraphsTest`.

## Mã nguồn từng dòng

- [Hợp đồng, kiểu dữ liệu và sự kiện](catalog/hop-dong.md): 20 file, thư mục `catalog`, `catalog/api`, `catalog/model`, `catalog/event`, `catalog/storage`, `catalog/version`.
- [API và dịch vụ](catalog/dich-vu.md): 8 file, thư mục `catalog/web`, `catalog/application`.
- [Luật và bảng SQL](catalog/luat-va-bang.md): 7 file, thư mục `catalog/domain`, `catalog/persistence`.

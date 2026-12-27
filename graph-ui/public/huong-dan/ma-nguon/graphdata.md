# graphdata: đỉnh, cạnh và mọi luật quanh chúng

Đây là trái tim của dự án. [`store`](store.md) chỉ biết khóa và giá trị, còn module này biết **đỉnh, cạnh, thuộc tính, chỉ mục, quyền xem, hạn sống**. Mọi phần khác (câu truy vấn, thuật toán, nhập dữ liệu, trí tuệ nhân tạo) muốn đọc hay sửa một đỉnh đều phải đi qua đây. Không có cửa thứ hai.

## Một ví dụ xuyên suốt

Đồ thị ngân hàng có loại đỉnh `nguoi` (số hiệu 1, khóa chính là `ten`) và loại cạnh `chuyen_tien` (số hiệu 1). Ta thêm:

```text
(An) ──chuyen_tien {so_tien: 5000000}──► (Bình)
```

Người dùng thấy ba thứ. Trên đĩa thì chúng thành chín dòng:

| Bảng | Khóa | Giá trị | Để làm gì |
|---|---|---|---|
| `VERTEX` | `1:An` | loại 1, ten = An | Mở đỉnh An |
| `VERTEX` | `1:Bình` | loại 1, ten = Bình | Mở đỉnh Bình |
| `LABEL` | đỉnh, loại 1, `1:An` | trống | Liệt kê mọi người |
| `LABEL` | đỉnh, loại 1, `1:Bình` | trống | Như trên |
| `OUT` | `1:An`, cha 1, loại 1, `1:Bình` | loại 1, so_tien = 5 triệu | An chuyển cho ai |
| `IN` | `1:Bình`, cha 1, loại 1, `1:An` | loại 1, so_tien = 5 triệu | Ai chuyển cho Bình |
| `LABEL` | cạnh, loại 1, khóa ở `OUT` | trống | Liệt kê mọi lần chuyển |
| `INDEX` | chỉ mục 2, 5 triệu, khóa ở `OUT` | trống | Tìm theo số tiền (nếu có chỉ mục) |
| `EXPIRY` | giờ hết hạn, cạnh, khóa ở `OUT` | trống | Tự dọn (nếu loại này có hạn sống) |

Hai điều rút ra:

- **Hỏi "An chuyển tiền cho ai" không phải là tìm.** Mọi cạnh đi ra từ An có khóa bắt đầu bằng `1:An` nên nằm liền nhau. Đọc một đoạn là xong, dù cả đồ thị có một tỷ cạnh. Kỹ thuật này tên là *index-free adjacency* (kề nhau không cần chỉ mục).
- **Một cạnh nằm ở nhiều bảng.** Nếu ai đó sửa `OUT` mà quên `IN` thì hai chiều nói khác nhau. Vì vậy chỉ một lớp được quyền nói "một cạnh chiếm những dòng nào": [`ElementRows`](graphdata/ma-hoa.md#elementrowsjava).

## Bản đồ thư mục

```text
graphdata/
  package-info.java
  api/
    AlgorithmResults.java
    GraphChangeReader.java
    GraphDataService.java
    GraphReadSession.java
    GraphWriteSession.java
    package-info.java
    ResultPart.java
  application/
    EdgeService.java
    GraphFileImport.java
    GraphStatistics.java
    ResultStore.java
    VertexService.java
  index/
    IndexLookup.java
    IndexMaintainer.java
    IndexPlan.java
    IndexPlanner.java
    UniqueConstraintChecker.java
  maintenance/
    DataSweep.java
    ExpirationSweeper.java
    IndexBuildJob.java
    IndexCleanupJob.java
    LabelCleanupJob.java
    OlapCleanupJob.java
    SchemaChangeListener.java
    SchemaJob.java
    SchemaJobConfiguration.java
  model/
    Condition.java
    ConditionText.java
    Direction.java
    Edge.java
    EdgeId.java
    Element.java
    GraphJson.java
    Ids.java
    IfExists.java
    Merge.java
    Operator.java
    package-info.java
    ResultSlice.java
    Search.java
    SearchEstimate.java
    Vertex.java
  olap/
    OlapProperties.java
    ResultRows.java
    ShownResults.java
  outbox/
    ChangeRecorder.java
    OutboxEntry.java
    OutboxService.java
  read/
    AdjacencyReader.java
    CursorPagination.java
    EdgeReader.java
    ElementLoader.java
    ElementMatcher.java
    ElementVisibility.java
    LabelReader.java
    ReadContext.java
    ShownProperties.java
    VertexReader.java
  session/
    GraphSessions.java
    ReadSession.java
    WriteSession.java
  storage/
    CurrentStore.java
    ElementCodec.java
    ElementRows.java
    LazyProperties.java
    RowScanner.java
    StoredElement.java
  web/
    EdgeController.java
    EdgeRequest.java
    GraphFileController.java
    LabelFieldsResponse.java
    StatisticsController.java
    StatisticsResponse.java
    TotalsResponse.java
    VertexController.java
    VertexRequest.java
  write/
    EdgeWriter.java
    ElementLocks.java
    ElementRowWriter.java
    EndpointValidator.java
    ExpirationPolicy.java
    PropertyMerger.java
    PropertyValidator.java
    VertexWriter.java
    WriteContext.java
    WritePermissions.java
```

| Thư mục | Trả lời câu hỏi |
|---|---|
| `api` | Module khác được gọi những gì? |
| `model` | Một đỉnh, một cạnh, một điều kiện trông ra sao trong Java? |
| `web` | Có những địa chỉ API nào? |
| `application` | Từng việc người dùng làm được: thêm đỉnh, nhập file từ khung vẽ, đếm số liệu, cất kết quả thuật toán |
| `storage` | Đỉnh, cạnh thành byte như thế nào? |
| `read` | Tìm và đọc ra sao, ai được thấy gì? |
| `write` | Ghi cần kiểm những gì, theo thứ tự nào? |
| `session` | Mở một lần đọc, một lần ghi như thế nào? |
| `index` | Chọn chỉ mục nào, đọc đoạn khóa nào? |
| `olap` | Điểm số của thuật toán nằm ở đâu, hiện lên đỉnh ra sao? |
| `maintenance` | Schema đổi rồi thì dữ liệu cũ đổi theo như thế nào? |
| `outbox` | Báo cho hệ thống khác biết dữ liệu vừa đổi |

## Đường đi của một lần đọc

Ví dụ: màn hình mở đỉnh An.

```text
VertexController.vertex
   └► GraphDataService.read(đồ thị, việc cần làm)        ← chỉ là hợp đồng
        └► GraphSessions.reading                        ← hỏi quyền, mở kho, chụp dữ liệu, lấy schema
             └► ReadSession.vertex                      ← mặt tiền, chuyển tiếp
                  └► VertexReader.find
                       └► ElementLoader.vertex           ← lấy byte ở bảng VERTEX
                            ├► ElementCodec.vertex       ← byte thành đỉnh
                            └► ElementVisibility.visible ← còn sống không, được xem không
                       └► ElementVisibility.show         ← bỏ thuộc tính bị giấu
                       └► ShownResults.on                ← kèm điểm thuật toán nếu đang bật
```

Mỗi lớp làm một việc nhỏ. Tách như vậy để khi có lỗi "người này thấy thứ không được thấy" thì chỉ có một lớp phải mở ra: [`ElementVisibility`](graphdata/doc.md#elementvisibilityjava).

## Đường đi của một lần ghi

Ví dụ: thêm người tên Cúc.

```text
GraphSessions.writing      1. hỏi quyền vào đồ thị
                           2. mở giao dịch, xác nhận kho và schema chưa đổi
  VertexWriter.add         3. loại này có cho người này ghi không      WritePermissions
                           4. thuộc tính có khai báo, đúng kiểu, đủ     PropertyValidator
                           5. tính ID từ khóa chính                     Ids
                           6. giữ khóa rồi đọc bản cũ                   ElementLocks
                           7. bản cũ còn hạn không, trùng thì làm gì    ElementVisibility, IfExists
                           8. gộp với bản cũ                            PropertyMerger
                           9. tính giờ hết hạn                          ExpirationPolicy
  ElementRowWriter.replace 10. so dòng cũ với dòng mới, chỉ ghi chỗ khác
                           11. ghi chỉ mục, kiểm trùng                  IndexMaintainer
                           12. nhớ thay đổi để báo ra ngoài             ChangeRecorder
WriteSession.finish        13. còn thiếu thuộc tính bắt buộc không
                           14. cất tin vào bảng CHANGE, rồi chốt
```

Bước 6 phải đứng **trước** bước 7 và 8. Đọc trước rồi mới giữ khóa thì giữa hai bước có người khác sửa, và ta ghi đè lên thay đổi của họ.

## Hai bản schema trong một lần đọc

Đây là chỗ người mới hay nhầm nhất. [`ReadContext`](graphdata/doc.md#readcontextjava) giữ hai bản:

| Tên | Gồm gì | Dùng để |
|---|---|---|
| `full` | Mọi loại, mọi thuộc tính | Đọc và viết byte. Thiếu một loại là không giải mã nổi dòng của nó |
| `schema` | Chỉ những gì người này được biết | Quyết định cho thấy gì, báo lỗi gì |

Dùng nhầm `full` ở chỗ trả kết quả là **lộ dữ liệu**. Dùng nhầm `schema` ở chỗ giải mã là **hỏng dữ liệu**. Khi sửa code trong module này, câu hỏi đầu tiên luôn là "chỗ này cần bản nào".

## Ba điều bảo đảm

1. **Đọc luôn nhất quán.** Cả lần đọc nhìn một ảnh chụp, người khác ghi gì cũng không thấy.
2. **Ghi được hết hoặc không gì cả.** Kể cả bảng phụ, chỉ mục và tin báo ra ngoài.
3. **Không ai ghi bằng schema cũ.** Xem [`GraphSessions.writing`](graphdata/phien.md#graphsessionswriting).

## Muốn sửa thì đụng vào đâu

| Muốn | Mở |
|---|---|
| Thêm một phép so, ví dụ "bắt đầu bằng" | [`Operator`](graphdata/kieu.md#operatorjava), rồi [`Condition`](graphdata/kieu.md#conditionjava) (`typed` và `matches`), rồi [`IndexPlanner`](graphdata/chi-muc.md#indexplannerjava) nếu chỉ mục giúp được |
| Thêm một kiểu chỉ mục | `Index.Type` ở [`schema`](schema.md), rồi [`ElementRows`](graphdata/ma-hoa.md#elementrowsjava) (ghi dòng nào) và [`IndexPlanner`](graphdata/chi-muc.md#indexplannerjava) (đọc đoạn nào) |
| Thêm một cách gộp giá trị | [`Merge`](graphdata/kieu.md#mergejava) |
| Đổi luật ai thấy gì | [`ElementVisibility`](graphdata/doc.md#elementvisibilityjava) cho việc đọc, [`WritePermissions`](graphdata/ghi.md#writepermissionsjava) cho việc ghi |
| Đổi cách xếp byte | [`ElementCodec`](graphdata/ma-hoa.md#elementcodecjava). Kho cũ sẽ không đọc được, phải có đường chuyển đổi |
| Thêm một việc nền khi schema đổi | Viết một lớp con của [`SchemaJob`](graphdata/bao-tri.md#schemajobjava), khai báo ở [`SchemaJobConfiguration`](graphdata/bao-tri.md#schemajobconfigurationjava), gọi từ [`SchemaChangeListener`](graphdata/bao-tri.md#schemachangelistenerjava) |
| Thêm một thông tin vào tin gửi ra ngoài | [`ChangeRecorder`](graphdata/bao-tri.md#changerecorderjava) |

## Bốn cái bẫy

1. **`Stream` phải được đọc hết hoặc đóng, và chỉ dùng trong lúc phiên còn mở.** Nó đang cầm một con trỏ của RocksDB. Trả `Stream` ra khỏi hàm `read` rồi mới đọc là lỗi.
2. **Hàm đưa vào `write` có thể chạy nhiều lần.** Đừng cộng vào một biến ở bên ngoài.
3. **Tìm bằng chỉ mục xong vẫn phải kiểm lại.** Chỉ mục được phép trả thừa (chữ dài bị cắt còn 512 ký tự), không được phép trả thiếu.
4. **`null` ở module này có nghĩa "không có, hoặc bạn không được biết là có".** Đừng đổi thành câu lỗi "bạn không có quyền xem đỉnh này", vì câu đó đã tiết lộ là đỉnh có thật.

## Mã nguồn từng dòng

- [Hợp đồng](graphdata/hop-dong.md): 8 file, thư mục `graphdata`, `graphdata/api`.
- [Kiểu dữ liệu](graphdata/kieu.md): 16 file, thư mục `graphdata/model`.
- [API và dịch vụ](graphdata/dich-vu.md): 14 file, thư mục `graphdata/web`, `graphdata/application`.
- [Đổi đỉnh, cạnh thành byte](graphdata/ma-hoa.md): 6 file, thư mục `graphdata/storage`.
- [Đọc](graphdata/doc.md): 10 file, thư mục `graphdata/read`.
- [Ghi](graphdata/ghi.md): 10 file, thư mục `graphdata/write`.
- [Phiên làm việc](graphdata/phien.md): 3 file, thư mục `graphdata/session`.
- [Chỉ mục và ô kết quả thuật toán](graphdata/chi-muc.md): 8 file, thư mục `graphdata/index`, `graphdata/olap`.
- [Việc chạy nền và thay đổi chờ gửi](graphdata/bao-tri.md): 12 file, thư mục `graphdata/maintenance`, `graphdata/outbox`.

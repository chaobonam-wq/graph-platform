# schema: bản khai báo của một đồ thị

Trước khi thêm dữ liệu, phải nói cho máy biết trong đồ thị **được có những gì**: loại đỉnh nào, loại cạnh nào, mỗi loại có thuộc tính gì, kiểu chữ hay kiểu số, tìm nhanh theo cái nào. Tập hợp các khai báo đó gọi là **schema**, trên màn hình gọi là *Cấu trúc*.

So với bảng tính Excel: schema là hàng tiêu đề và luật nhập của từng cột. Dữ liệu thật nằm ở [`graphdata`](graphdata.md).

## Bốn thứ được khai báo

Dùng lại ví dụ ngân hàng:

| Thứ | Là gì | Ví dụ | Trong mã |
|---|---|---|---|
| Thuộc tính | Một ô thông tin, có tên và kiểu | `so_du` kiểu số thực, `ngay_mo` kiểu ngày | [`PropertyKey`](schema/kieu.md#propertykeyjava) |
| Loại đỉnh | Một loại "vật" | `tai_khoan`, có `so_tk`, `chu_tk`, `so_du` | [`VertexLabel`](schema/kieu.md#vertexlabeljava) |
| Loại cạnh | Một loại quan hệ có chiều | `chuyen_tien`: từ `tai_khoan` tới `tai_khoan`, có `so_tien`, `luc` | [`EdgeLabel`](schema/kieu.md#edgelabeljava) |
| Chỉ mục | Danh sách xếp sẵn để tìm nhanh | Chỉ mục khoảng theo `so_du`: hỏi "số dư trên 1 tỷ" không phải đọc hết | [`Index`](schema/kieu.md#indexjava) |

Khai bằng câu lệnh thì viết thế này. [`SchemaScript`](schema/kich-ban.md#schemascriptjava) đọc chữ này, [`SchemaDraft`](schema/luat.md#schemadraftjava) kiểm luật:

```text
schema.propertyKey('so_tk').asText().create()
schema.propertyKey('so_du').asDouble().create()
schema.vertexLabel('tai_khoan').properties('so_tk','so_du').primaryKeys('so_tk').create()
schema.indexLabel('theo_so_du').onV('tai_khoan').by('so_du').range().create()
```

**Khóa chính** `so_tk` quyết định mã của đỉnh: tài khoản `0123` luôn có cùng một mã, nên nhập hai lần cùng file thì không sinh ra hai tài khoản.

## Bản đồ thư mục

```text
schema/
  package-info.java
  api/
    package-info.java
    SchemaCatalog.java
    SchemaCopies.java
  application/
    SchemaCopyService.java
    SchemaLifecycle.java
    SchemaReader.java
    SchemaService.java
    SchemaTemplateService.java
  domain/
    CommonRules.java
    DraftLabels.java
    IndexRules.java
    LabelRules.java
    LabelStyles.java
    PropertyRules.java
    SchemaCounter.java
    SchemaDraft.java
    SchemaForms.java
    SchemaTemplate.java
  event/
    IndexAdded.java
    IndexRemoved.java
    LabelRemoved.java
    OlapCleared.java
    package-info.java
  model/
    EdgeLabel.java
    Index.java
    Label.java
    package-info.java
    Property.java
    PropertyKey.java
    Schema.java
    Status.java
    Values.java
    VertexLabel.java
  persistence/
    SchemaCounterRepository.java
    SchemaRow.java
    SchemaRowRepository.java
    SchemaStorage.java
    SchemaTemplateRepository.java
  script/
    SchemaScript.java
    SchemaScriptParser.java
    SchemaScriptWriter.java
    ScriptCall.java
    ScriptForms.java
    ScriptWords.java
  web/
    EdgeLabelController.java
    NamesRequest.java
    PropertyIndexController.java
    PropertyKeyController.java
    SchemaScriptController.java
    SchemaTemplateController.java
    SchemaViews.java
    VertexLabelController.java
```

Luật nằm riêng một chỗ, không dính SQL hay HTTP:

```text
web (HTTP) ──► application (giao dịch, khóa, báo tin) ──► domain (luật)
                      │
                      └──► persistence (SQL)
script: đổi chữ thành lời gọi vào domain
api, model, event: phần cho module khác dùng
```

Muốn sửa **luật**, ví dụ "tên dài tối đa 128 ký tự", thì chỉ mở [`SchemaDraft`](schema/luat.md#schemadraftjava).

## Vì sao có tới bốn "hình dạng" của cùng một loại đỉnh

| Lớp | Nó là gì | Sống bao lâu |
|---|---|---|
| `VertexForm` trong [`SchemaForms`](schema/luat.md#schemaformsjava) | Điều người dùng **muốn**, chưa kiểm | Một yêu cầu |
| [`VertexLabel`](schema/kieu.md#vertexlabeljava) | Khai báo **đã hợp lệ**, có số hiệu, có trạng thái | Tới khi schema đổi |
| [`SchemaRow`](schema/dich-vu.md#schemarowjava) | Khai báo đó khi nằm trong SQL: một dòng, nội dung là JSON | Mãi |
| [`Schema`](schema/kieu.md#schemajava) | Cả bộ khai báo của đồ thị, tra được theo tên và theo số | Tới khi schema đổi |

Tách ra để không ai nhầm dữ liệu chưa kiểm với dữ liệu đã kiểm: hàm nào nhận `VertexLabel` thì không cần kiểm lại.

## Bốn ý quan trọng nhất

### 1. Số hiệu thay cho tên

Mỗi khai báo có một số: `tai_khoan` là 1, `so_du` là 7. RocksDB ghi **số**, không ghi tên. Một triệu đỉnh mà mỗi đỉnh lặp lại chữ `so_du` thì tốn đĩa. Hệ quả phải nhớ: **số đã dùng thì không bao giờ cấp lại**, kể cả khi loại đó đã xóa. Nếu cấp lại, dữ liệu cũ chưa dọn xong sẽ bị hiểu thành loại mới. [`SchemaCounter`](schema/luat.md#schemacounterjava) giữ việc này.

### 2. Đổi schema là đổi một bản nháp

```text
SchemaService.change:
  giữ khóa đồ thị, tăng phiên bản  ─► đọc các dòng cũ ─► dựng SchemaDraft
  ─► áp dụng việc cần làm (sai luật thì ném lỗi, chưa lưu gì)
  ─► so với bản cũ, chỉ ghi dòng đã khác ─► báo tin
```

Một kịch bản 50 lệnh mà lệnh thứ 50 sai thì 49 lệnh trước cũng không được lưu.

### 3. Schema không bao giờ bị sửa, chỉ bị thay

[`Schema`](schema/kieu.md#schemajava) là đối tượng bất biến. Hàng trăm luồng đọc chung không cần khóa. Đổi schema thì tạo đối tượng mới với số phiên bản lớn hơn. Ai còn cầm bản cũ thì so số phiên bản là biết.

### 4. Việc nặng được đẩy ra nền

Thêm chỉ mục cho 10 triệu đỉnh mất nhiều phút. Không thể bắt người dùng chờ, nên trạng thái đi theo đường này:

```text
thêm chỉ mục ─► CREATING ──dựng xong──► CREATED (dùng được)
                   └──────lỗi─────────► INVALID (bấm dựng lại)
xóa chỉ mục, xóa loại ─► DELETING ──dọn xong──► mất hẳn khỏi schema
```

Module này chỉ đổi trạng thái và phát tin [`IndexAdded`](schema/hop-dong.md#indexaddedjava), [`IndexRemoved`](schema/hop-dong.md#indexremovedjava), [`LabelRemoved`](schema/hop-dong.md#labelremovedjava). Dựng và dọn là việc của `graphdata`: [`IndexBuildJob`](graphdata/bao-tri.md#indexbuildjobjava), [`IndexCleanupJob`](graphdata/bao-tri.md#indexcleanupjobjava), [`LabelCleanupJob`](graphdata/bao-tri.md#labelcleanupjobjava). Làm xong chúng gọi ngược lại `indexBuilt`, `indexCleaned`, `labelCleaned`.

## Ai được thấy phần nào

`SchemaCatalog` có hai hàm lấy schema, và nhầm hai hàm này là lộ dữ liệu:

- `of(graph)`: đủ mọi thứ, không xét quyền. Cho việc nội bộ.
- `seen(graph)`: đã bỏ những loại và thuộc tính người đang gọi không được biết. **Trả gì cho người dùng thì phải lấy ở đây.**

## Muốn sửa thì đụng vào đâu

| Muốn | Mở |
|---|---|
| Thêm một kiểu dữ liệu, ví dụ `TIME` | `DataType` trong [`PropertyKey`](schema/kieu.md#propertykeyjava), rồi [`Values`](schema/kieu.md#valuesjava), rồi [`ByteWriter`](store/byte-va-nhat-ky.md#bytewriterjava) để biết ghi xuống đĩa thế nào. Trình biên dịch sẽ báo từng `switch` còn thiếu |
| Đổi luật đặt tên, luật khóa chính, luật chỉ mục | [`SchemaDraft`](schema/luat.md#schemadraftjava) |
| Thêm một lệnh vào kịch bản | [`SchemaScript`](schema/kich-ban.md#schemascriptjava), cả phần đọc lẫn phần `write` |
| Thêm một trường vào loại đỉnh | [`VertexLabel`](schema/kieu.md#vertexlabeljava) và `VertexForm`. Không cần đổi bảng SQL vì nội dung là JSON, nhưng phải chấp nhận null: dòng cũ không có trường này |
| Đổi màu mặc định của loại mới | `COLORS` trong [`SchemaDraft`](schema/luat.md#schemadraftjava), và bảng màu cùng thứ tự ở giao diện |

## Mã nguồn từng dòng

- [Hợp đồng và sự kiện](schema/hop-dong.md): 9 file, thư mục `schema`, `schema/api`, `schema/event`.
- [Loại đỉnh, loại cạnh, thuộc tính, chỉ mục](schema/kieu.md): 10 file, thư mục `schema/model`.
- [Luật khi đổi cấu trúc](schema/luat.md): 10 file, thư mục `schema/domain`.
- [API, dịch vụ và bảng SQL](schema/dich-vu.md): 18 file, thư mục `schema/web`, `schema/application`, `schema/persistence`.
- [Cấu trúc viết bằng câu lệnh](schema/kich-ban.md): 6 file, thư mục `schema/script`.

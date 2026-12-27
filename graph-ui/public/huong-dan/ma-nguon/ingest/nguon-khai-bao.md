# Khai báo nguồn dữ liệu

Thuộc module [`ingest`](../ingest.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ingest/package-info.java`](#ingestpackage-infojava) | Khai báo package | Nhập dữ liệu từ bên ngoài vào đồ thị, xuất ra lại, và báo cho bên ngoài biết đồ thị vừa đổi gì. |
| [`CsvDownload.java`](#csvdownloadjava) | Lớp | Câu trả lời mà trình duyệt tải về thành một file CSV. |
| [`SourceRowView.java`](#sourcerowviewjava) | Record | Một dòng của nguồn để hiện lên màn hình: xem thử nguồn, và xem những dòng không nhập được. |
| [`DatasourceController.java`](#datasourcecontrollerjava) | Controller | Nguồn dữ liệu của một không gian. |
| [`DatasourceService.java`](#datasourceservicejava) | Service | Khai báo, xem thử và mở nguồn dữ liệu. |
| [`UploadService.java`](#uploadservicejava) | Service | Nhận file người dùng tải lên và đoán cách đọc nó. |
| [`Datasource.java`](#datasourcejava) | Dòng của bảng SQL | Một nguồn dữ liệu đã khai báo, dùng chung trong một không gian. |
| [`DatasourceRepository.java`](#datasourcerepositoryjava) | Repository | Các nguồn dữ liệu của một không gian. |

## `ingest/package-info.java`

Nhập dữ liệu từ bên ngoài vào đồ thị, xuất ra lại, và báo cho bên ngoài biết đồ thị vừa đổi gì. Không miền nào gọi vào đây. Miền này có nhiều việc khác hẳn nhau nên chia theo việc trước, bên trong mỗi việc lại chia `web`, `application`, `domain`, `persistence` như mọi miền.

Các thư mục:
- `datasource`: các nguồn người dùng đã khai báo
- `job`: việc nhập: khi nào chạy, chạy tới đâu
- `relational`: đọc khóa chính, khóa ngoại của một cơ sở dữ liệu hoặc một bộ file để dựng cả đồ thị
- `sample`: bộ dữ liệu mẫu
- `export`: xuất ra CSV
- `publish`: gửi mỗi lần đổi đỉnh, cạnh ra Kafka
- `web`: những dạng trả lời mà vài việc ở trên dùng chung: tải file CSV, xem một dòng của nguồn
- `connector`: lõi: nối tới từng loại nguồn (file, HDFS, cơ sở dữ liệu, Kafka, đồ thị khác) và đọc ra các dòng. Khác với `datasource`, là nơi giữ lời khai báo của người dùng về nguồn
- `format`: lõi: đọc và viết CSV, JSON, Excel
- `load`: lõi: biến dòng của nguồn thành đỉnh và cạnh

Đọc mã thì bắt đầu từ đây. Chạy một việc nhập:
- `job.web.ImportController` gọi `job.application.ImportRunService`, vốn gửi một tác vụ nền
- `job.application.ImportRunner` chạy trên luồng của `task`, gọi `load.Importer`
- `load.Importer` đọc từng đợt dòng; mỗi đợt là một giao dịch, ghi cả dữ liệu lẫn chỗ đã đọc tới, nên đứt giữa chừng thì chạy tiếp đúng chỗ
- `load.RowWriter` đổi một dòng thành đỉnh, cạnh theo `load.Mapping`; dòng hỏng được ghi ra file lỗi

Bài thử đi hết đường đó: `ingest/job/application/ImporterTest`.

```java 35
@ApplicationModule(
        allowedDependencies = {
            "graphdata::api",
            "graphdata::model",
            "schema::api",
            "schema::model",
            "task::api",
            "task::event",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::security",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.ingest;
```

- **Dòng 35.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `graphdata::api`, `graphdata::model`, `schema::api`, `schema::model`, `task::api`, `task::event`, `task::model`, `catalog::api`, `catalog::event`, `catalog::model`, `auth::api`, `auth::event`, `cluster::event`, `web::api`, `shared::paging`, `shared::runtime`, `shared::security`, `shared::text`, `shared::error`.

## `CsvDownload.java`

*Lớp, 25 dòng, `ingest/web/CsvDownload.java`.*

Câu trả lời mà trình duyệt tải về thành một file CSV.

Hai nơi cho tải file CSV: xuất đồ thị, và tải các dòng nhập hỏng. Cả hai dùng chung lớp này.

**Mượn từ thư viện**

- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Spring MVC: `ContentDisposition` (tên file khi tải xuống), `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `MediaType` (kiểu nội dung như JSON), `ResponseEntity` (câu trả lời kèm mã và phần đầu), `StreamingResponseBody` (gửi file lớn dần dần, không giữ hết trong bộ nhớ).

### Khai báo

```java 11
public final class CsvDownload {
    private CsvDownload() {}
```

### `CsvDownload.of`

*Ai gọi: [`ExportController.export`](ra-ngoai.md#exportcontrollerexport), [`ImportController.errorFile`](viec-nhap.md#importcontrollererrorfile).*

```java 14
public static ResponseEntity<StreamingResponseBody> of(String name, StreamingResponseBody body) {
    return ResponseEntity.ok()
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .header(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment()
                            .filename(name, StandardCharsets.UTF_8)
                            .build()
                            .toString())
            .body(body);
}
```

- **Dòng 19.** `ContentDisposition.attachment()`: `attachment` bảo trình duyệt tải về chứ đừng mở. Ghi bảng mã thì tên file tiếng Việt mới đúng.

## `SourceRowView.java`

*Record, 20 dòng, `ingest/web/SourceRowView.java`.*

Một dòng của nguồn để hiện lên màn hình: xem thử nguồn, và xem những dòng không nhập được.

Một dòng của nguồn, theo dạng màn hình cần. Màn xem thử nguồn và màn xem dòng hỏng dùng chung.

- `place`: dòng này nằm ở đâu trong nguồn
- `problem`: vì sao dòng hỏng, null là dòng đọc được
- `cells`: tên cột → chữ trong ô, null là ô trống

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`SourceRow`](dinh-dang.md#sourcerowjava).

### Khai báo

```java 14
public record SourceRowView(String place, String problem, Map<String, String> cells) {
```

- **Dòng 14.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `SourceRowView.of`

*Ai gọi: [`DatasourceController.view`](#datasourcecontrollerview-3), [`ImportController.errors`](viec-nhap.md#importcontrollererrors).*

```java 15
public static SourceRowView of(SourceRow row) {
    Map<String, String> cells = new LinkedHashMap<>();
    row.values().forEach((column, value) -> cells.put(column, value == null ? null : SourceRow.text(value)));
    return new SourceRowView(row.place(), row.problem(), cells);
}
```

- **Dòng 17.** Đổi mọi ô thành chữ để hiện. `null` giữ là `null`, để giao diện phân biệt "không có" với "chữ trống". `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

## `DatasourceController.java`

*Controller, 154 dòng, `ingest/datasource/web/DatasourceController.java`.*

Nguồn dữ liệu của một không gian. Mật khẩu chỉ nhận vào, không bao giờ trả ra.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- Spring MVC: `MediaType` (kiểu nội dung như JSON).
- JSON (Jackson): `JsonNode` (một mẩu JSON chưa đổi thành kiểu Java).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`DatasourceService`](#datasourceservicejava), [`DatasourceService.Form`](#datasourceservicejava), [`DatasourceService.Preview`](#datasourceservicejava), [`UploadService`](#uploadservicejava), [`Datasource`](#datasourcejava), [`SourceRowView`](#sourcerowviewjava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 34
@RestController
@RequestMapping(ApiPaths.SPACE + "/datasources")
public class DatasourceController {
    private final DatasourceService datasources;
    private final UploadService uploads;

    DatasourceController(DatasourceService datasources, UploadService uploads) {
        this.datasources = datasources;
        this.uploads = uploads;
    }
```

- **Dòng 34.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 35.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACE + "/datasources"`.
- **Dòng 37.** `datasources`: [`DatasourceService`](#datasourceservicejava). Khai báo, xem thử và mở nguồn dữ liệu. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 38.** `uploads`: [`UploadService`](#uploadservicejava). Nhận file người dùng tải lên và đoán cách đọc nó.
- **Dòng 40.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 41.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `DatasourceController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/datasources`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Allow.SpaceWriter
@GetMapping
Object page(@PathVariable String space, @RequestParam(required = false) String query, Paging paging) {
    Map<Long, Long> uses = datasources.uses(space);
    return Page.cut(Names.search(datasources.list(space), query, Datasource::name), paging)
            .map(source -> view(source, uses.getOrDefault(source.id(), 0L)));
}
```

- **Dòng 45.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 46.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 47.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 48.** `Map<Long, Long> uses = datasources.uses(space);`: Đếm một lần cho cả trang. Đếm riêng từng nguồn thì 50 nguồn là 50 câu SQL, lỗi quen thuộc tên *N+1 query*.
- **Dòng 49.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 50.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `DatasourceController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/datasources`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 53
@Audit("Tạo nguồn dữ liệu")
@Allow.SpaceWriter
@PostMapping
Object create(@PathVariable String space, @RequestBody Form form) {
    about(form.name());
    return view(datasources.create(space, form));
}
```

- **Dòng 53.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo nguồn dữ liệu".
- **Dòng 54.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 55.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 56.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 57.** `about(form.name());`: Ghi tên nguồn vào nhật ký kiểm toán, để dòng nhật ký nói rõ "tạo nguồn dữ liệu nào".

### `DatasourceController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/datasources/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 61
@Audit("Sửa nguồn dữ liệu")
@Allow.SpaceWriter
@PutMapping("/{id}")
Object update(@PathVariable String space, @PathVariable long id, @RequestBody Form form) {
    about(form.name());
    return view(datasources.update(space, id, form));
}
```

- **Dòng 61.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa nguồn dữ liệu".
- **Dòng 62.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 63.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `DatasourceController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/datasources/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 69
@Audit("Xóa nguồn dữ liệu")
@Allow.SpaceWriter
@DeleteMapping("/{id}")
void delete(@PathVariable String space, @PathVariable long id) {
    about(datasources.get(space, id).name());
    datasources.delete(space, id);
}
```

- **Dòng 69.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa nguồn dữ liệu".
- **Dòng 70.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 71.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `DatasourceController.preview`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/datasources/{id}/preview`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 77
@Allow.SpaceWriter
@GetMapping("/{id}/preview")
Object preview(@PathVariable String space, @PathVariable long id) {
    return view(datasources.preview(datasources.get(space, id)));
}
```

- **Dòng 77.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 78.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{id}/preview`, tính tiếp từ địa chỉ gốc của controller.

### `DatasourceController.preview (2)`

Thử một cấu hình chưa lưu. `id` là nguồn đang sửa, để không phải nhập lại mật khẩu. `rows` là số dòng muốn xem.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/datasources/preview`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 87
@Audit("Thử nối tới nguồn dữ liệu")
@Allow.SpaceWriter
@PostMapping("/preview")
Object preview(
        @PathVariable String space,
        @RequestParam(required = false) Long id,
        @RequestParam(defaultValue = "20") int rows,
        @RequestBody Form form) {
    about(form.name());
    return view(datasources.preview(space, id == null ? null : datasources.get(space, id), form, rows));
}
```

- **Dòng 87.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thử nối tới nguồn dữ liệu".
- **Dòng 88.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 89.** `@PostMapping("/preview")`: Chỉ xem, nhưng dùng `POST` vì cấu hình có mật khẩu. Đưa vào địa chỉ `GET` thì mật khẩu nằm lại trong nhật ký máy chủ và lịch sử trình duyệt. [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/preview`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 92.** [`@RequestParam`](../annotation.md#requestparam) trên `id`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 93.** [`@RequestParam`](../annotation.md#requestparam) trên `rows`: Lấy từ phần sau dấu `?`, không gửi thì là `20`.
- **Dòng 96.** [`DatasourceService.preview`](#datasourceservicepreview): Thử cấu hình chưa lưu.

### `DatasourceController.tables`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/datasources/tables`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 99
@Audit("")
@Allow.SpaceWriter
@PostMapping("/tables")
Object tables(@PathVariable String space, @RequestParam(required = false) Long id, @RequestBody Form form) {
    return datasources.tables(space, id == null ? null : datasources.get(space, id), form);
}
```

- **Dòng 99.** `@Audit("")`: Chuỗi rỗng nghĩa là "đã nghĩ tới và quyết định không ghi". Bài kiểm tra tự động đòi mọi địa chỉ không phải `GET` đều có `@Audit`, nên không thể quên. [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 100.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 101.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/tables`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 102.** [`@RequestParam`](../annotation.md#requestparam) trên `id`: Lấy từ phần sau dấu `?`, không bắt buộc.

### `DatasourceController.upload`

Nhận một file; nội dung yêu cầu chính là file. Trả về định dạng đoán được cùng vài dòng đầu.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/datasources/files`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 107
@Audit("Tải lên file dữ liệu")
@Allow.SpaceWriter
@PostMapping(path = "/files", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
Object upload(@PathVariable String space, @RequestParam String name, HttpServletRequest request)
        throws IOException {
    about(name);
    return uploads.receive(name, request.getInputStream());
}
```

- **Dòng 107.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tải lên file dữ liệu".
- **Dòng 108.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 109.** `consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE`: Thân yêu cầu **chính là** file, không bọc trong biểu mẫu. File đi thẳng từ mạng xuống ổ đĩa. [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/files`, tính tiếp từ địa chỉ gốc của controller. `consumes` chỉ nhận đúng kiểu nội dung đó.
- **Dòng 110.** [`@RequestParam`](../annotation.md#requestparam) trên `name`: Lấy từ phần sau dấu `?`.
- **Dòng 113.** [`UploadService.receive`](#uploadservicereceive): File không đọc được thì từ chối và xóa ngay.

### `DatasourceController.uploadTables`

Như trên, nhưng file Excel thì lấy mọi trang tính, mỗi trang tính là một bảng riêng mang tên trang.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/datasources/files/tables`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 117
@Audit("Tải lên bộ file dữ liệu")
@Allow.SpaceWriter
@PostMapping(path = "/files/tables", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
Object uploadTables(@PathVariable String space, @RequestParam String name, HttpServletRequest request)
        throws IOException {
    about(name);
    return uploads.receiveTables(name, request.getInputStream());
}
```

- **Dòng 117.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tải lên bộ file dữ liệu".
- **Dòng 118.** [`@Allow.SpaceWriter`](../annotation.md#allowspacewriter) Chỉ người ghi được vào ít nhất một đồ thị của không gian được gọi. Người khác nhận mã 403.
- **Dòng 119.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/files/tables`, tính tiếp từ địa chỉ gốc của controller. `consumes` chỉ nhận đúng kiểu nội dung đó.
- **Dòng 123.** [`UploadService.receiveTables`](#uploadservicereceivetables): Mọi bảng có trong file: mỗi trang tính của file Excel là một bảng, file khác là đúng một bảng.

### `DatasourceController.view`

*Ai gọi: [`DatasourceController.create`](#datasourcecontrollercreate), [`DatasourceController.update`](#datasourcecontrollerupdate).*

```java 126
private Map<String, Object> view(Datasource source) {
    return view(source, datasources.uses(source));
}
```

### `DatasourceController.view (2)`

*Ai gọi: [`DatasourceController.page`](#datasourcecontrollerpage), [`DatasourceController.view`](#datasourcecontrollerview).*

```java 130
private Map<String, Object> view(Datasource source, long uses) {
    Map<String, Object> view = new LinkedHashMap<>();
    boolean editable = datasources.mayEdit(source);
    view.put("id", source.id());
    view.put("name", source.name());
    view.put("type", source.type());
    // Địa chỉ và tên đăng nhập chỉ cho người sửa được nguồn này thấy.
    view.put("config", editable ? datasources.read(source.config(), JsonNode.class) : null);
    view.put("has_password", source.secret() != null);
    view.put("editable", editable);
    view.put("used_by", uses);
    view.put("creator", source.creator());
    view.put("created_at", source.createdAt());
    view.put("updated_at", source.updatedAt());
    return view;
}
```

- **Dòng 132.** `boolean editable = datasources.mayEdit(source);`: Gửi quyền kèm dữ liệu, để giao diện biết có hiện nút Sửa hay không. Máy chủ vẫn kiểm lại lúc sửa.
- **Dòng 137.** [`DatasourceService.read`](#datasourceserviceread): Đọc lại JSON do chính miền này đã lưu.

### `DatasourceController.view (3)`

*Ai gọi: [`DatasourceController.preview`](#datasourcecontrollerpreview), [`DatasourceController.preview`](#datasourcecontrollerpreview-2).*

```java 147
private static Map<String, Object> view(Preview preview) {
    return Map.of(
            "columns",
            preview.columns(),
            "rows",
            preview.rows().stream().map(SourceRowView::of).toList());
}
```

- **Dòng 148.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 152.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

## `DatasourceService.java`

*Service, 415 dòng, `ingest/datasource/application/DatasourceService.java`.*

Khai báo, xem thử và mở nguồn dữ liệu.

Chỗ quyết định ai được khai báo nguồn nào, và giữ mật khẩu cho an toàn.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `EnumMap` (bảng tra có khóa là enum, rất gọn), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonNode` (một mẩu JSON chưa đổi thành kiểu Java), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`SpaceDeleted`](../catalog/hop-dong.md#spacedeletedjava), [`DatabaseSource`](noi-nguon.md#databasesourcejava), [`DatabaseTable`](noi-nguon.md#databasetablejava), [`FileSource`](noi-nguon.md#filesourcejava), [`Source`](noi-nguon.md#sourcejava), [`Source.Part`](noi-nguon.md#sourcejava), [`Source.Type`](noi-nguon.md#sourcejava), [`UploadStorage`](noi-nguon.md#uploadstoragejava), [`Datasource`](#datasourcejava), [`DatasourceRepository`](#datasourcerepositoryjava), [`RowReader`](dinh-dang.md#rowreaderjava), [`SourceRow`](dinh-dang.md#sourcerowjava), [`Names`](../shared/chung.md#namesjava), [`Secrets`](../shared/chung.md#secretsjava).

### Khai báo

```java 51
@Service
public class DatasourceService {
    private static final Logger LOG = LoggerFactory.getLogger(DatasourceService.class);
    /** Xem thử thì đọc ngần này dòng để biết có những cột nào, nhưng chỉ đưa ra vài dòng đầu. */
    private static final int LOOKED_AT = 100;

    private static final int SHOWN = 20;
    private static final int MOST_SHOWN = 500;
```

- **Dòng 51.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 53.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 73.** `datasources`: [`DatasourceRepository`](#datasourcerepositoryjava). Các nguồn dữ liệu của một không gian.
- **Dòng 74.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 75.** `secrets`: [`Secrets`](../shared/chung.md#secretsjava). Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI.
- **Dòng 76.** `uploadStorage`: [`UploadStorage`](noi-nguon.md#uploadstoragejava). Các file người dùng tải lên.
- **Dòng 77.** `json`: đọc và viết JSON.
- **Dòng 78.** `events`: phát sự kiện cho ai đang nghe.
- **Dòng 79.** `sources`: bảng tra từ khóa ra giá trị.

### `DatasourceService.Form`

- `password`: null là giữ mật khẩu đang lưu, chữ trống là bỏ mật khẩu

```java 61
public record Form(String name, Type type, JsonNode config, String password) {
```

- **Dòng 61.** `String password`: Ba trường hợp khác nhau: `null` là giữ mật khẩu đang lưu, chữ trống là bỏ, có chữ là đổi.

### `DatasourceService.Form.named`

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob).*

```java 62
private Form named(String name) {
    return new Form(name, type, config, password);
}
```

### `DatasourceService.Preview`

Tên các cột và vài dòng đầu của nguồn, để người dùng xem thử.

```java 68
public record Preview(List<String> columns, List<SourceRow> rows) {}
```

### `DatasourceService.FileUnused`

File này không còn nguồn nào dùng.

Sự kiện nội bộ: "file này không ai dùng nữa". Phát ra để việc xóa file chờ tới khi giao dịch SQL chốt.

```java 71
record FileUnused(String file) {}
```

### `DatasourceService (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 81
DatasourceService(
        DatasourceRepository datasources,
        PermissionService permissions,
        Secrets secrets,
        UploadStorage uploadStorage,
        JsonMapper json,
        ApplicationEventPublisher events,
        List<Source<?>> sources) {
    this.datasources = datasources;
    this.permissions = permissions;
    this.secrets = secrets;
    this.uploadStorage = uploadStorage;
    this.json = json;
    this.events = events;
    sources.forEach(source -> this.sources.put(source.type(), source));
}
```

- **Dòng 95.** Spring đưa vào mọi lớp cài [`Source`](noi-nguon.md#sourcejava). Xếp vào bảng theo loại. Thêm một loại nguồn mới thì lớp này không phải sửa. `forEach` của `Iterable`: làm một việc với từng phần tử.

### `DatasourceService.list`

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob), [`DatasourceService.onSpaceDeleted`](#datasourceserviceonspacedeleted), [`DatasourceController.page`](#datasourcecontrollerpage), [`ImportController.page`](viec-nhap.md#importcontrollerpage).*

```java 98
public List<Datasource> list(String space) {
    return datasources.findBySpaceOrderByIdDesc(space);
}
```

### `DatasourceService.get`

*Ai gọi: [`DatasourceController.delete`](#datasourcecontrollerdelete), [`DatasourceController.preview`](#datasourcecontrollerpreview), [`DatasourceController.preview`](#datasourcecontrollerpreview-2), [`DatasourceController.tables`](#datasourcecontrollertables), [`ImportService.save`](viec-nhap.md#importservicesave), [`ImportController.full`](viec-nhap.md#importcontrollerfull).*

```java 102
public Datasource get(String space, long id) {
    return datasources
            .findById(id)
            .filter(source -> source.space().equals(space))
            .orElseThrow(() -> missing("Không có nguồn dữ liệu %d", id));
}
```

- **Dòng 104.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 105.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 106.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `DatasourceService.uses`

*Ai gọi: [`DatasourceService.delete`](#datasourceservicedelete), [`DatasourceController.view`](#datasourcecontrollerview).*

```java 109
public long uses(Datasource source) {
    return datasources.countJobs(source.id());
}
```

### `DatasourceService.uses (2)`

Số việc nhập dùng mỗi nguồn. Nguồn chưa ai dùng thì không có trong kết quả.

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob), [`DatasourceController.page`](#datasourcecontrollerpage).*

```java 114
public Map<Long, Long> uses(String space) {
    return datasources.usedIn(space).stream()
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
}
```

- **Dòng 115.** [`DatasourceRepository.usedIn`](#datasourcerepositoryusedin): Mỗi việc nhập của không gian này một dòng, ghi nguồn mà việc đó dùng.
- **Dòng 116.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `groupingBy` của `Collectors`: chia nhóm theo một giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.

### `DatasourceService.mayEdit`

Nối ra máy chủ khác thì phải là quản trị không gian; file và đồ thị thì người khai báo tự lo được.

*Ai gọi: [`DatasourceService.replaceable`](#datasourceservicereplaceable), [`DatasourceService.checkOwner`](#datasourceservicecheckowner), [`DatasourceController.view`](#datasourcecontrollerview-2).*

```java 120
public boolean mayEdit(Datasource source) {
    return permissions.admin(source.space())
            || !connects(source.type()) && source.creator().equals(CurrentUser.name());
}
```

- **Dòng 121.** `return permissions.admin(source.space())`: `&&` làm trước `||`. Đọc là: quản trị thì luôn được; người khác thì chỉ với nguồn file hoặc đồ thị do chính mình tạo.

### `DatasourceService.connects`

Nguồn nối ra ngoài nguy hiểm hơn file: nó cho phép máy chủ của ta gõ cửa máy khác trong mạng nội bộ. Vì vậy chỉ quản trị không gian mới khai báo được.

*Ai gọi: [`DatasourceService.mayEdit`](#datasourceservicemayedit), [`DatasourceService.configure`](#datasourceserviceconfigure).*

```java 125
private static boolean connects(Type type) {
    return type != Type.FILE && type != Type.GRAPH;
}
```

### `DatasourceService.create`

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob), [`DatasourceController.create`](#datasourcecontrollercreate). Kiểm thử gọi thẳng: `Sheets`, `SpeedCheck`.*

```java 129
@Transactional
public Datasource create(String space, Form form) {
    LocalDateTime now = LocalDateTime.now();
    return datasources.save(prepare(
            new Datasource(null, space, form.name(), form.type(), null, null, CurrentUser.name(), now, now), form));
}
```

- **Dòng 129.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 131.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 132.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó. [`DatasourceService.prepare`](#datasourceserviceprepare): Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu.

### `DatasourceService.update`

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob), [`DatasourceController.update`](#datasourcecontrollerupdate).*

```java 136
@Transactional
public Datasource update(String space, long id, Form form) {
    Datasource old = hold(space, id);
    check(old.type() == form.type(), "Không đổi được loại của nguồn, hãy tạo nguồn khác");
    Datasource changed = datasources.save(prepare(old, form));
    if (!Objects.equals(file(old), file(changed))) {
        events.publishEvent(new FileUnused(file(old)));
    }
    return changed;
}
```

- **Dòng 136.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 138.** [`DatasourceService.hold`](#datasourceservicehold): Giữ nguồn này để sửa hoặc xóa, và đọc lại bản mới nhất.
- **Dòng 139.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 141.** `if (!Objects.equals(file(old), file(changed))) {`: Đổi sang file khác thì file cũ thành rác.
- **Dòng 142.** `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `DatasourceService.saveForJob`

Lưu nguồn cho một việc nhập do hệ thống lập. Không bao giờ ghi đè nguồn mà việc khác đang dùng: đồ thị khác trong cùng không gian có thể đã có nguồn trùng tên. Khi ấy nguồn mới mang tên khác, thêm số ở cuối.

- `current`: nguồn mà việc ấy đang dùng, null nếu việc chưa có

*Ai gọi: [`GraphBuilder.build`](tu-bang.md#graphbuilderbuild).*

```java 153
@Transactional
public Datasource saveForJob(String space, Long current, Form form) {
    Map<Long, Long> uses = uses(space);
    List<Datasource> all = list(space);
    Optional<Datasource> own = all.stream()
            .filter(source -> source.id().equals(current) && uses.get(current) == 1 && replaceable(source, form))
            .findFirst();
    if (own.isPresent()) {
        return update(space, current, form.named(own.get().name()));
    }

    Map<String, Datasource> byName = all.stream().collect(Collectors.toMap(Datasource::name, Function.identity()));
    for (int turn = 1; ; turn++) {
        Form named = turn == 1 ? form : form.named(Names.numbered(form.name(), turn));
        Datasource same = byName.get(named.name());
        if (same == null) {
            return create(space, named);
        }
        if (!uses.containsKey(same.id()) && replaceable(same, form)) {
            return update(space, same.id(), named);
        }
    }
}
```

- **Dòng 153.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 155.** [`DatasourceService.uses`](#datasourceserviceuses-2): Số việc nhập dùng mỗi nguồn.
- **Dòng 158.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 159.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 160.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 164.** `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.
- **Dòng 166.** [`Names.numbered`](../shared/chung.md#namesnumbered): Tên đã có người dùng thì thêm số: `Nhân sự (2)`.

### `DatasourceService.replaceable`

*Ai gọi: [`DatasourceService.saveForJob`](#datasourceservicesaveforjob).*

```java 177
private boolean replaceable(Datasource source, Form form) {
    return source.type() == form.type() && mayEdit(source);
}
```

- **Dòng 178.** [`DatasourceService.mayEdit`](#datasourceservicemayedit): Nối ra máy chủ khác thì phải là quản trị không gian; file và đồ thị thì người khai báo tự lo được.

### `DatasourceService.delete`

*Ai gọi: [`DatasourceController.delete`](#datasourcecontrollerdelete).*

```java 181
@Transactional
public void delete(String space, long id) {
    Datasource source = hold(space, id);
    long uses = uses(source);
    if (uses > 0) {
        throw conflict("Nguồn '%s' đang được %d việc nhập dùng nên chưa xóa được", source.name(), uses);
    }
    datasources.delete(source);
    if (source.type() == Type.FILE) {
        events.publishEvent(new FileUnused(file(source)));
    }
}
```

- **Dòng 181.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 185.** `if (uses > 0) {`: Không xóa dây chuyền. Xóa nguồn mà kéo theo việc nhập của người khác là điều không ai ngờ.
- **Dòng 188.** `delete` của `CrudRepository`: xóa dòng này.

### `DatasourceService.hold`

Giữ nguồn này để sửa hoặc xóa, và đọc lại bản mới nhất.

*Ai gọi: [`DatasourceService.update`](#datasourceserviceupdate), [`DatasourceService.delete`](#datasourceservicedelete).*

```java 195
private Datasource hold(String space, long id) {
    Datasource source = datasources
            .hold(id)
            .filter(now -> now.space().equals(space))
            .orElseThrow(() -> missing("Không có nguồn dữ liệu %d", id));
    checkOwner(source);
    return source;
}
```

- **Dòng 197.** [`DatasourceRepository.hold`](#datasourcerepositoryjava): Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất.

### `DatasourceService.checkOwner`

*Ai gọi: [`DatasourceService.hold`](#datasourceservicehold), [`DatasourceService.draft`](#datasourceservicedraft).*

```java 204
private void checkOwner(Datasource source) {
    if (!mayEdit(source)) {
        throw forbidden("Nguồn '%s' chỉ người tạo hoặc quản trị không gian sửa được", source.name());
    }
}
```

### `DatasourceService.prepare`

Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu.

*Ai gọi: [`DatasourceService.create`](#datasourceservicecreate), [`DatasourceService.update`](#datasourceserviceupdate).*

```java 211
private Datasource prepare(Datasource old, Form form) {
    String name = Names.display(form.name(), "");
    check(!name.isEmpty(), "Chưa đặt tên cho nguồn");
    Datasource changed = configure(old, form);
    datasources
            .findBySpaceAndName(old.space(), name)
            .filter(other -> !other.id().equals(old.id()))
            .ifPresent(other -> {
                throw conflict("Đã có nguồn tên '%s'", name);
            });
    if (changed.type() == Type.FILE) {
        boolean taken = datasources.findByType(Type.FILE).stream()
                .anyMatch(
                        other -> !other.id().equals(old.id()) && file(other).equals(file(changed)));
        check(!taken, "File này đã thuộc về một nguồn khác, hãy tải lên lần nữa");
    }
    return new Datasource(
            old.id(),
            old.space(),
            name,
            changed.type(),
            changed.config(),
            changed.secret(),
            old.creator(),
            old.createdAt(),
            LocalDateTime.now());
}
```

- **Dòng 212.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 218.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 222.** `boolean taken = datasources.findByType(Type.FILE)`: Hai nguồn chung một file thì xóa nguồn này sẽ làm hỏng nguồn kia.
- **Dòng 223.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `DatasourceService.configure`

*Ai gọi: [`DatasourceService.prepare`](#datasourceserviceprepare), [`DatasourceService.draft`](#datasourceservicedraft).*

```java 239
private Datasource configure(Datasource old, Form form) {
    check(form.type() != null && form.config() != null, "Chưa chọn loại nguồn");
    if (connects(form.type()) && !permissions.admin(old.space())) {
        throw forbidden("Chỉ quản trị không gian khai báo được nguồn nối ra máy chủ khác");
    }
    String[] targets = new String[2];
    String config = configure(sources.get(form.type()), old, form.config(), targets);
    String secret = old.secret();
    // Đổi địa chỉ mà vẫn dùng mật khẩu đang lưu thì ai sửa được nguồn cũng lấy được mật khẩu, bằng cách trỏ sang
    // máy của họ.
    if (secret != null && form.password() == null) {
        check(targets[0].equals(targets[1]), "Đã đổi địa chỉ hoặc tên đăng nhập, hãy nhập lại mật khẩu");
    }
    if (form.password() != null) {
        secret = form.password().isEmpty() || targets[1] == null ? null : secrets.lock(form.password());
    }
    return new Datasource(
            old.id(),
            old.space(),
            old.name(),
            form.type(),
            config,
            secret,
            old.creator(),
            old.createdAt(),
            old.updatedAt());
}
```

- **Dòng 244.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 250.** Kẻ xấu có quyền sửa nguồn nhưng không biết mật khẩu có thể trỏ địa chỉ sang máy của mình, rồi bấm Thử. Máy chủ sẽ tự gửi mật khẩu tới đó.
- **Dòng 253.** `secrets.lock(form.password())`: Mã hóa trước khi lưu, xem [`Secrets`](../shared/chung.md#secretsjava).

### `DatasourceService.configure (2)`

*Ai gọi: [`DatasourceService.configure`](#datasourceserviceconfigure).*

```java 267
private <C> String configure(Source<C> source, Datasource old, JsonNode raw, String[] targets) {
    C config;
    try {
        config = json.treeToValue(raw, source.config());
    } catch (JacksonException e) {
        throw bad("Cấu hình của nguồn không đúng dạng: %s", e.getOriginalMessage());
    }
    source.validate(old.space(), config);
    if (old.config() != null) {
        targets[0] = source.target(read(old.config(), source.config()));
    }
    targets[1] = source.target(config);
    return json.writeValueAsString(config);
}
```

- **Dòng 267.** `private <C> String configure(Source<C> source,`: Mỗi loại nguồn có kiểu cấu hình riêng. Chữ `C` giúp Java hiểu cấu hình đọc ra đúng là loại mà `source` này cần.
- **Dòng 271.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 274.** [`Source.validate`](noi-nguon.md#sourcejava): Báo lỗi nếu cấu hình thiếu, sai, hoặc người hiện tại không được dùng nguồn này.
- **Dòng 276.** [`Source.target`](noi-nguon.md#sourcetarget): Mật khẩu của nguồn được gửi tới đâu, với tên nào. [`DatasourceService.read`](#datasourceserviceread): Đọc lại JSON do chính miền này đã lưu.
- **Dòng 278.** `targets[1] = source.target(config);`: Mảng hai phần tử để hàm trả về thêm hai giá trị nữa. "Đích" là địa chỉ kèm tên đăng nhập, tức là nơi mật khẩu sẽ được gửi tới.
- **Dòng 279.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `DatasourceService.preview`

Thử cấu hình chưa lưu. `old` là nguồn đang sửa, để dùng lại mật khẩu; null là nguồn mới.

*Ai gọi: [`DatasourceController.preview`](#datasourcecontrollerpreview-2).*

```java 283
public Preview preview(String space, Datasource old, Form form, int shown) {
    check(shown > 0 && shown <= MOST_SHOWN, "Chỉ xem thử được từ 1 tới %d dòng", MOST_SHOWN);
    return preview(draft(space, old, form), shown);
}
```

### `DatasourceService.preview (2)`

*Ai gọi: [`DatasourceController.preview`](#datasourcecontrollerpreview). Kiểm thử gọi thẳng: `ImporterTest`, `LiveImportsTest`.*

```java 288
public Preview preview(Datasource source) {
    return preview(source, SHOWN);
}
```

### `DatasourceService.preview (3)`

*Ai gọi: [`DatasourceService.preview`](#datasourceservicepreview), [`DatasourceService.preview`](#datasourceservicepreview-2).*

```java 292
private Preview preview(Datasource source, int shown) {
    List<SourceRow> rows = new ArrayList<>();
    Set<String> columns = new LinkedHashSet<>();
    try (RowReader reader = open(source, Part.all("preview"))) {
        while (rows.size() < Math.max(shown, LOOKED_AT)) {
            SourceRow sourceRow = reader.next();
            if (sourceRow == null) {
                break;
            }
            rows.add(sourceRow);
            if (sourceRow.problem() == null) {
                columns.addAll(sourceRow.values().keySet());
            }
        }
        return new Preview(
                reader.columns() != null ? reader.columns() : List.copyOf(columns),
                rows.stream().limit(shown).toList());
    }
}
```

- **Dòng 295.** [`DatasourceService.open`](#datasourceserviceopen): Mở nguồn để đọc, với quyền của người hiện tại. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 296.** `Math.max(shown, LOOKED_AT)`: Đọc 100 dòng dù chỉ hiện 20: file JSON có thể tới dòng 50 mới xuất hiện thêm một cột. `max` của `Math`: lấy số lớn hơn.
- **Dòng 297.** [`RowReader.next`](dinh-dang.md#rowreaderjava): Dòng kế tiếp.
- **Dòng 302.** `if (sourceRow.problem() == null) {`: Dòng hỏng có cột giả tên `~nội dung`, không được tính là cột của file.
- **Dòng 307.** [`RowReader.columns`](dinh-dang.md#rowreaderjava): Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 308.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `DatasourceService.tables`

*Ai gọi: [`DatasourceController.tables`](#datasourcecontrollertables).*

```java 312
public List<Map<String, String>> tables(String space, Datasource old, Form form) {
    return onDatabase(space, old, form, DatabaseSource::tables);
}
```

- **Dòng 313.** [`DatabaseSource.tables`](noi-nguon.md#databasesourcetables): Tên các bảng và view, để người dùng chọn.

### `DatasourceService.describe`

Cấu trúc của những bảng này. `form` chưa cần chọn bảng nào.

*Ai gọi: [`DatabaseImportService.read`](tu-bang.md#databaseimportserviceread).*

```java 317
public List<DatabaseTable> describe(String space, Form form, List<DatabaseTable.Name> names) {
    return onDatabase(space, null, form, (source, config, password) -> source.describe(config, password, names));
}
```

- **Dòng 318.** [`DatabaseSource.describe`](noi-nguon.md#databasesourcedescribe): Các cột, khóa chính và khóa ngoại của từng bảng.

### `DatasourceService.of`

Cùng nơi nối tới, nhưng đọc cả bảng này.

*Ai gọi: [`DatasourceService.onDatabase`](#datasourceserviceondatabase), [`DatabaseImportService.build`](tu-bang.md#databaseimportservicebuild).*

```java 322
public Form of(Form form, String name, DatabaseTable.Name table) {
    return new Form(
            name,
            form.type(),
            json.valueToTree(json.treeToValue(form.config(), DatabaseSource.Config.class)
                    .of(table)),
            form.password());
}
```

- **Dòng 326.** JSON thành đối tượng, đổi bảng, rồi thành JSON lại.
- **Dòng 327.** [`DatabaseSource.Config.of`](noi-nguon.md#databasesourceconfigof): Cùng nơi này nhưng đọc cả bảng `name`, xếp theo khóa chính của nó.

### `DatasourceService.DatabaseWork`

```java 331
@FunctionalInterface
private interface DatabaseWork<T> {
    T run(DatabaseSource source, DatabaseSource.Config config, String password);
}
```

- **Dòng 331.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 332.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 333.** `run`. Ai gọi: [`DatasourceService.onDatabase`](#datasourceserviceondatabase).

### `DatasourceService.onDatabase`

*Ai gọi: [`DatasourceService.tables`](#datasourceservicetables), [`DatasourceService.describe`](#datasourceservicedescribe).*

```java 336
private <T> T onDatabase(String space, Datasource old, Form form, DatabaseWork<T> work) {
    check(form.type() == Type.DATABASE && form.config() != null, "Chỉ cơ sở dữ liệu mới có bảng");
    // Lúc này người dùng chưa chọn bảng, nên đưa tạm một tên để phần còn lại vẫn được kiểm tra như thường.
    Form whole = of(form, form.name(), new DatabaseTable.Name(null, "x"));
    Datasource draft = draft(space, old, whole);
    return work.run(
            (DatabaseSource) sources.get(Type.DATABASE),
            read(draft.config(), DatabaseSource.Config.class),
            password(draft));
}
```

- **Dòng 339.** Cấu hình chưa chọn bảng thì không qua được bước kiểm tra. Điền tạm để dùng chung mọi kiểm tra còn lại, nhất là danh sách máy chủ được phép.

### `DatasourceService.draft`

*Ai gọi: [`DatasourceService.preview`](#datasourceservicepreview), [`DatasourceService.onDatabase`](#datasourceserviceondatabase).*

```java 347
private Datasource draft(String space, Datasource old, Form form) {
    if (old != null) {
        checkOwner(old);
    }
    return configure(
            old != null
                    ? old
                    : new Datasource(null, space, "", form.type(), null, null, CurrentUser.name(), null, null),
            form);
}
```

### `DatasourceService.open`

Mở nguồn để đọc, với quyền của người hiện tại.

*Ai gọi: [`DatasourceService.preview`](#datasourceservicepreview-3), [`Importer.Run.pass`](nap.md#importerrunpass).*

```java 359
public RowReader open(Datasource source, Part part) {
    return open(sources.get(source.type()), source, part);
}
```

### `DatasourceService.open (2)`

*Ai gọi: [`DatasourceService.open`](#datasourceserviceopen).*

```java 363
private <C> RowReader open(Source<C> type, Datasource source, Part part) {
    C config = read(source.config(), type.config());
    // Kiểm lại lúc mở, vì danh sách máy chủ được phép có thể đã đổi từ lúc lưu.
    type.validate(source.space(), config);
    return type.open(source.space(), config, password(source), part);
}
```

- **Dòng 366.** `type.validate(source.space(), config);`: Kiểm hai lần: lúc lưu và lúc mở. Quản trị vừa cấm một máy chủ thì các nguồn cũ trỏ tới đó phải ngừng ngay.
- **Dòng 367.** [`Source.open`](noi-nguon.md#sourcejava): Nối tới nguồn.

### `DatasourceService.password`

*Ai gọi: [`DatasourceService.onDatabase`](#datasourceserviceondatabase), [`DatasourceService.open`](#datasourceserviceopen-2).*

```java 370
private String password(Datasource source) {
    return source.secret() == null ? null : secrets.open(source.secret());
}
```

- **Dòng 371.** [`Secrets.open`](../shared/chung.md#secretsopen): Báo lỗi nếu nội dung bị sửa, hoặc đã mã hóa bằng khóa khác.

### `DatasourceService.read`

Đọc lại JSON do chính miền này đã lưu.

*Ai gọi: [`DatasourceService.configure`](#datasourceserviceconfigure-2), [`DatasourceService.onDatabase`](#datasourceserviceondatabase), [`DatasourceService.open`](#datasourceserviceopen-2), [`DatasourceService.file`](#datasourceservicefile), [`DatasourceController.view`](#datasourcecontrollerview-2), [`ImportController.view`](viec-nhap.md#importcontrollerview) và 2 chỗ khác.*

```java 375
public <T> T read(String text, Class<T> type) {
    return json.readValue(text, type);
}
```

- **Dòng 376.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `DatasourceService.file`

*Ai gọi: [`DatasourceService.update`](#datasourceserviceupdate), [`DatasourceService.delete`](#datasourceservicedelete), [`DatasourceService.prepare`](#datasourceserviceprepare), [`DatasourceService.onSpaceDeleted`](#datasourceserviceonspacedeleted), [`DatasourceService.deleteUnusedFiles`](#datasourceservicedeleteunusedfiles).*

```java 379
private String file(Datasource source) {
    return source.type() == Type.FILE
            ? read(source.config(), FileSource.Config.class).file()
            : null;
}
```

### `DatasourceService.afterFileUnused`

*Ai gọi: Spring, khi có sự kiện.*

```java 385
@TransactionalEventListener
void afterFileUnused(FileUnused event) {
    uploadStorage.delete(event.file());
}
```

- **Dòng 385.** `@TransactionalEventListener`: Chạy **sau khi** giao dịch chốt. Xóa file ngay mà giao dịch lại hỏng thì nguồn còn đó nhưng file mất. [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `FileUnused`, sau khi giao dịch đã chốt.

### `DatasourceService.onSpaceDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 390
@EventListener
void onSpaceDeleted(SpaceDeleted event) {
    for (Datasource source : list(event.space())) {
        datasources.delete(source);
        if (source.type() == Type.FILE) {
            events.publishEvent(new FileUnused(file(source)));
        }
    }
}
```

- **Dòng 390.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `SpaceDeleted`, ngay trong giao dịch của bên phát.
- **Dòng 392.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `DatasourceService.onAccountDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 400
@EventListener
void onAccountDeleted(AccountDeleted event) {
    datasources.forget(event.username());
}
```

- **Dòng 400.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.

### `DatasourceService.deleteUnusedFiles`

Có người tải file lên rồi bỏ ngang, không tạo nguồn.

*Ai gọi: bộ hẹn giờ của Spring.*

```java 406
@Scheduled(fixedDelayString = "PT1H")
void deleteUnusedFiles() {
    try {
        uploadStorage.deleteUnused(
                datasources.findByType(Type.FILE).stream().map(this::file).collect(Collectors.toSet()));
    } catch (IOException e) {
        LOG.warn("Không dọn được file tải lên, sẽ thử lại sau", e);
    }
}
```

- **Dòng 406.** `@Scheduled(fixedDelayString = "PT1H")`: Mỗi giờ một lần, tính từ lúc lần trước xong. `PT1H` là cách viết thời lượng ISO-8601. [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 1 giờ.
- **Dòng 409.** [`UploadStorage.deleteUnused`](noi-nguon.md#uploadstoragedeleteunused): Xóa những file tải lên rồi mà không tạo nguồn.
- **Dòng 410.** `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 412.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

### `DatasourceService.datasources`

```java 73
private final DatasourceRepository datasources;
```

### `DatasourceService.permissions`

```java 74
private final PermissionService permissions;
```

### `DatasourceService.secrets`

```java 75
private final Secrets secrets;
```

### `DatasourceService.uploadStorage`

```java 76
private final UploadStorage uploadStorage;
```

### `DatasourceService.json`

```java 77
private final JsonMapper json;
```

### `DatasourceService.events`

```java 78
private final ApplicationEventPublisher events;
```

### `DatasourceService.sources`

```java 79
private final Map<Type, Source<?>> sources = new EnumMap<>(Type.class);
```

## `UploadService.java`

*Service, 105 dòng, `ingest/datasource/application/UploadService.java`.*

Nhận file người dùng tải lên và đoán cách đọc nó.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file), `StandardCopyOption` (lựa chọn khi chép: ghi đè, chuyển một phát).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`UploadStorage`](noi-nguon.md#uploadstoragejava), [`ExcelFile`](dinh-dang.md#excelfilejava), [`Format`](dinh-dang.md#formatjava).

### Khai báo

```java 18
@Service
public class UploadService {
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 29.** `uploadStorage`: [`UploadStorage`](noi-nguon.md#uploadstoragejava). Các file người dùng tải lên.

### `UploadService.Received`

Một file đã cất.

- `sheet`: trang tính đã lấy, null nếu không phải file Excel

```java 25
public record Received(String file, String fileName, long size, Format format, ExcelFile.Taken sheet) {}
```

### `UploadService.receive`

File không đọc được thì từ chối và xóa ngay.

*Ai gọi: [`DatasourceController.upload`](#datasourcecontrollerupload).*

```java 36
public Received receive(String name, InputStream in) throws IOException {
    String id = uploadStorage.receive(in);
    try {
        Path file = uploadStorage.file(id);
        byte[] start = start(file);
        return ExcelFile.is(start)
                ? new Received(id, name, Files.size(file), Format.OWN_CSV, convert(file))
                : text(id, name, start);
    } catch (IOException | RuntimeException e) {
        uploadStorage.delete(id);
        throw e;
    }
}
```

- **Dòng 37.** [`UploadStorage.receive`](noi-nguon.md#uploadstoragereceive): Cất một file tải lên, trả về mã của nó.
- **Dòng 41.** `ExcelFile.is(start)`: Nhìn vài byte đầu, không tin tên file. Nhiều người đổi đuôi `.xlsx` thành `.csv` rồi tưởng đã thành CSV.
- **Dòng 42.** `size` của `Files`: dung lượng file.
- **Dòng 45.** `uploadStorage.delete(id);`: File không dùng được thì dọn ngay, rồi ném lại đúng lỗi cũ.

### `UploadService.receiveTables`

Mọi bảng có trong file: mỗi trang tính của file Excel là một bảng, file khác là đúng một bảng.

*Ai gọi: [`DatasourceController.uploadTables`](#datasourcecontrolleruploadtables).*

```java 51
public List<Received> receiveTables(String name, InputStream in) throws IOException {
    String id = uploadStorage.receive(in);
    List<Received> tables = new ArrayList<>();
    try {
        Path file = uploadStorage.file(id);
        byte[] start = start(file);
        if (!ExcelFile.is(start)) {
            return List.of(text(id, name, start));
        }
        Path csv = file.resolveSibling(file.getFileName() + ".csv");
        try {
            ExcelFile.eachSheet(file, csv, sheet -> {
                try (InputStream table = Files.newInputStream(csv)) {
                    tables.add(new Received(
                            uploadStorage.receive(table), sheet, Files.size(csv), Format.OWN_CSV, null));
                }
            });
        } finally {
            Files.deleteIfExists(csv);
        }
        uploadStorage.delete(id);
        return tables;
    } catch (IOException | RuntimeException e) {
        uploadStorage.delete(id);
        tables.forEach(table -> uploadStorage.delete(table.file()));
        throw e;
    }
}
```

- **Dòng 58.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 62.** [`ExcelFile.eachSheet`](dinh-dang.md#excelfileeachsheet): Ghi lần lượt từng trang tính có dữ liệu ra `csv`, trang sau đè trang trước, mỗi trang xong thì gọi `work`.
- **Dòng 68.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 69.** `deleteIfExists` của `Files`: xóa file nếu có.
- **Dòng 75.** `tables.forEach(table -> uploadStorage.delete(table.file()));`: Hỏng ở trang tính thứ ba thì phải xóa cả hai trang đã cất. Hoặc có đủ, hoặc không có gì.

### `UploadService.text`

*Ai gọi: [`UploadService.receive`](#uploadservicereceive), [`UploadService.receiveTables`](#uploadservicereceivetables).*

```java 80
private Received text(String id, String name, byte[] start) throws IOException {
    check(
            !ExcelFile.isOld(start),
            "File này là kiểu Excel cũ (.xls) hoặc có đặt mật khẩu. Hãy mở nó trong Excel, bỏ mật khẩu nếu có, "
                    + "rồi chọn Lưu thành (Save As), kiểu 'Excel Workbook (.xlsx)'");
    check(Format.isText(start), "File này không phải một bảng dữ liệu. Ở đây nhận file Excel (.xlsx), CSV và JSON");
    return new Received(id, name, Files.size(uploadStorage.file(id)), Format.guess(name, start), null);
}
```

- **Dòng 81.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 82.** `!ExcelFile.isOld(start)`: Câu báo lỗi chỉ rõ từng bước phải làm trong Excel. Người dùng không biết "OLE2" là gì.
- **Dòng 85.** [`Format.isText`](dinh-dang.md#formatistext): Chữ thì không có byte 0, trừ khi viết bằng UTF-16.
- **Dòng 86.** [`Format.guess`](dinh-dang.md#formatguess): Đoán cách viết của một file từ tên và phần đầu của nó.

### `UploadService.convert`

*Ai gọi: [`UploadService.receive`](#uploadservicereceive).*

```java 89
private static ExcelFile.Taken convert(Path file) throws IOException {
    Path csv = file.resolveSibling(file.getFileName() + ".csv");
    try {
        ExcelFile.Taken sheet = ExcelFile.toCsv(file, csv);
        Files.move(csv, file, StandardCopyOption.REPLACE_EXISTING);
        return sheet;
    } finally {
        Files.deleteIfExists(csv);
    }
}
```

- **Dòng 92.** [`ExcelFile.toCsv`](dinh-dang.md#excelfiletocsv): Ghi trang tính đầu tiên có dữ liệu ra `csv`.
- **Dòng 93.** `Files.move(csv, file, StandardCopyOption.REPLACE_EXISTING);`: Thay file Excel bằng bản CSV, giữ nguyên mã file. `move` của `Files`: đổi tên hoặc chuyển chỗ file.

### `UploadService.start`

*Ai gọi: [`UploadService.receive`](#uploadservicereceive), [`UploadService.receiveTables`](#uploadservicereceivetables).*

```java 100
private static byte[] start(Path file) throws IOException {
    try (InputStream in = Files.newInputStream(file)) {
        return in.readNBytes(GUESSED_FROM);
    }
}
```

### `UploadService.GUESSED_FROM`

```java 27
private static final int GUESSED_FROM = 1 << 16;
```

- **Dòng 27.** `private static final int GUESSED_FROM = 1 << 16;`: 65.536 byte. Đủ thấy dòng đầu và vài trăm dòng sau, mà không phải đọc cả file. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

### `UploadService.uploadStorage`

```java 29
private final UploadStorage uploadStorage;
```

### `UploadService.UploadService`

```java 31
UploadService(UploadStorage uploadStorage) {
    this.uploadStorage = uploadStorage;
}
```

## `Datasource.java`

*Dòng của bảng SQL, 24 dòng, `ingest/datasource/domain/Datasource.java`.*

Một nguồn dữ liệu đã khai báo, dùng chung trong một không gian.

Một dòng trong bảng `datasource`: "dữ liệu nằm ở đâu và mở nó thế nào".

- `config`: cấu hình dạng JSON, không có mật khẩu
- `secret`: mật khẩu đã mã hóa, hoặc null

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

**Dùng của dự án:** [`Source`](noi-nguon.md#sourcejava).

### Khai báo

```java 14
@Table
public record Datasource(
        @Id Long id,
        String space,
        String name,
        Source.Type type,
        String config,
        String secret,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `datasource`.
- **Dòng 16.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 20.** `String config,`: Cấu hình và mật khẩu để hai cột riêng. Nhờ vậy trả `config` ra ngoài mà không sợ lộ mật khẩu.

## `DatasourceRepository.java`

*Repository, 38 dòng, `ingest/datasource/persistence/DatasourceRepository.java`.*

Các nguồn dữ liệu của một không gian. Mật khẩu của nguồn được mã hóa trước khi lưu.

Đọc ghi bảng `datasource`. Có thêm câu đếm xem nguồn đang được bao nhiêu việc nhập dùng, để không xóa nhầm.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Source`](noi-nguon.md#sourcejava), [`Datasource`](#datasourcejava).

### Khai báo

```java 12
public interface DatasourceRepository extends ListCrudRepository<Datasource, Long> {
    List<Datasource> findBySpaceOrderByIdDesc(String space);

    Optional<Datasource> findBySpaceAndName(String space, String name);

    List<Datasource> findByType(Source.Type type);

    /** Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. */
    @Query("select * from datasource where id = :id for update")
    Optional<Datasource> hold(long id);

    @Query("select count(*) from import_job where datasource_id = :id")
    long countJobs(long id);
```

- **Dòng 12.** `extends`: `ListCrudRepository<Datasource, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 13.** `findBySpaceOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from datasource where space = :space order by id desc`. Ai gọi: [`DatasourceService.list`](#datasourceservicelist).
- **Dòng 15.** `findBySpaceAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from datasource where space = :space and name = :name`. Ai gọi: [`DatasourceService.prepare`](#datasourceserviceprepare).
- **Dòng 17.** `findByType`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from datasource where type = :type`. Ai gọi: [`DatasourceService.prepare`](#datasourceserviceprepare), [`DatasourceService.deleteUnusedFiles`](#datasourceservicedeleteunusedfiles).
- **Dòng 20.** `for update`: Khóa dòng này tới hết giao dịch. Hai người cùng sửa một nguồn thì người sau phải chờ, rồi đọc được bản mới. [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:id` lấy từ tham số cùng tên.
- **Dòng 21.** `hold`. Ai gọi: [`DatasourceService.hold`](#datasourceservicehold).
- **Dòng 23.** [`@Query`](../annotation.md#query) `:id` lấy từ tham số cùng tên.
- **Dòng 24.** `countJobs`. Ai gọi: [`DatasourceService.uses`](#datasourceserviceuses).

### `DatasourceRepository.usedIn`

Mỗi việc nhập của không gian này một dòng, ghi nguồn mà việc đó dùng.

*Ai gọi: [`DatasourceService.uses`](#datasourceserviceuses-2).*

```java 27
@Query("""
        select j.datasource_id
        from import_job j
        join datasource d on d.id = j.datasource_id
        where d.space = :space
        """)
List<Long> usedIn(String space);
```

- **Dòng 27.** [`@Query`](../annotation.md#query) `:space` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 30.** `join datasource d on d.id = j.datasource_id`: Bảng `import_job` không ghi không gian, nên phải nối sang bảng nguồn để lọc.

### `DatasourceRepository.forget`

```java 35
@Modifying
@Query("update datasource set creator = '(đã xóa)' where creator = :username")
void forget(String username);
```

- **Dòng 35.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 36.** `set creator = '(đã xóa)'`: Tài khoản xóa rồi mà giữ tên cũ thì người sau tạo lại đúng tên đó sẽ thành chủ của nguồn này. [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

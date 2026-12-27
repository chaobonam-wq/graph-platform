# API và dịch vụ

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 14 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`EdgeController.java`](#edgecontrollerjava) | Controller | Xem, thêm, sửa, xóa từng cạnh. |
| [`EdgeRequest.java`](#edgerequestjava) | Record | Ví dụ `{"label": "chuyen_tien", "source": "1:An", "target": "1:Bình", "properties": {"so_tien": 5000000}}`. |
| [`GraphFileController.java`](#graphfilecontrollerjava) | Controller | Nhập lại file JSON đã xuất ra từ khung vẽ. |
| [`LabelFieldsResponse.java`](#labelfieldsresponsejava) | Record | Màn hình sửa đỉnh, cạnh cần biết thuộc tính nào bắt buộc, thuộc tính nào không sửa được. |
| [`StatisticsController.java`](#statisticscontrollerjava) | Controller | Số đỉnh, số cạnh và dung lượng của một đồ thị. |
| [`StatisticsResponse.java`](#statisticsresponsejava) | Record | Câu trả lời của trang Tổng quan: mỗi loại có bao nhiêu, dung lượng bao nhiêu, đếm lúc nào. |
| [`TotalsResponse.java`](#totalsresponsejava) | Record | Hai con số ở đầu màn hình đồ thị. |
| [`VertexController.java`](#vertexcontrollerjava) | Controller | Xem, thêm, sửa, xóa từng đỉnh. |
| [`VertexRequest.java`](#vertexrequestjava) | Record | Thân yêu cầu thêm hoặc sửa đỉnh, ví dụ `{"label": "nguoi", "properties": {"ten": "Cúc"}}`. |
| [`EdgeService.java`](#edgeservicejava) | Service | Xem, thêm, sửa, xóa từng cạnh. |
| [`GraphFileImport.java`](#graphfileimportjava) | Service | Ghi lại một hình đã xuất ra file. |
| [`GraphStatistics.java`](#graphstatisticsjava) | Bean | Đếm đỉnh và cạnh. |
| [`ResultStore.java`](#resultstorejava) | Service | Kết quả của những thuật toán tính trên toàn đồ thị. |
| [`VertexService.java`](#vertexservicejava) | Service | Xem, thêm, sửa, xóa từng đỉnh. |

## `EdgeController.java`

*Controller, 72 dòng, `graphdata/web/EdgeController.java`.*

Xem, thêm, sửa, xóa từng cạnh. ID luôn nằm ngoài đường dẫn, vì nó chứa được cả dấu gạch chéo.

Cùng cách viết với [`VertexController`](#vertexcontrollerjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`EdgeService`](#edgeservicejava), [`EdgeService.AddedEdge`](#edgeservicejava), [`Edge`](kieu.md#edgejava), [`GraphJson`](kieu.md#graphjsonjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 24
@RestController
@RequestMapping(ApiPaths.GRAPH)
class EdgeController {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final EdgeService edges;

    EdgeController(GraphCatalog graphs, SchemaCatalog schemas, EdgeService edges) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.edges = edges;
    }
```

- **Dòng 24.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 25.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 27.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 28.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 29.** `edges`: [`EdgeService`](#edgeservicejava). Xem, thêm, sửa, xóa từng cạnh.
- **Dòng 31.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 32.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `EdgeController.edge`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/edge`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 37
@Allow.GraphReader
@GetMapping("/edge")
Object edge(@PathVariable String space, @PathVariable String graph, @RequestParam String id) {
    return GraphJson.of(edges.findEdge(graphs.get(space, graph), id));
}
```

- **Dòng 37.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/edge`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 39.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestParam`](../annotation.md#requestparam) trên `id`: Lấy từ phần sau dấu `?`.

### `EdgeController.add`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/edge`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Thêm cạnh")
@Allow.GraphReader
@PostMapping("/edge")
Object add(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeRequest form) {
    AddedEdge added =
            edges.addEdge(graphs.get(space, graph), form.label(), form.source(), form.target(), form.properties());
    return GraphJson.of(added.ends(), List.of(added.edge()));
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm cạnh".
- **Dòng 44.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/edge`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 46.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 49.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `EdgeController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/edge`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 52
@Audit("Sửa cạnh")
@Allow.GraphReader
@PutMapping("/edge")
Object update(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeRequest form) {
    Edge changed = edges.updateEdge(graphs.get(space, graph), form.id(), form.properties());
    return GraphJson.of(List.of(), List.of(changed));
}
```

- **Dòng 52.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa cạnh".
- **Dòng 53.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 54.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/edge`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 56.** [`EdgeService.updateEdge`](#edgeserviceupdateedge): Sửa những thuộc tính có trong `properties`, thuộc tính khác giữ nguyên.

### `EdgeController.remove`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/edge`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 60
@Audit("Xóa cạnh")
@Allow.GraphReader
@DeleteMapping("/edge")
void remove(@PathVariable String space, @PathVariable String graph, @RequestParam String id) {
    edges.removeEdge(graphs.get(space, graph), id);
}
```

- **Dòng 60.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa cạnh".
- **Dòng 61.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 62.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/edge`, tính tiếp từ địa chỉ gốc của controller.

### `EdgeController.fields`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/edgelabel/{label}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 67
@Allow.GraphReader
@GetMapping("/edgelabel/{label}")
LabelFieldsResponse fields(@PathVariable String space, @PathVariable String graph, @PathVariable String label) {
    return LabelFieldsResponse.of(schemas.seen(graphs.get(space, graph)).edgeLabel(label));
}
```

- **Dòng 67.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 68.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/edgelabel/{label}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 70.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.

## `EdgeRequest.java`

*Record, 6 dòng, `graphdata/web/EdgeRequest.java`.*

Ví dụ `{"label": "chuyen_tien", "source": "1:An", "target": "1:Bình", "properties": {"so_tien": 5000000}}`.

- `id`: chỉ cần khi sửa; thêm mới thì cần loại và hai đầu

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
record EdgeRequest(String id, String label, Object source, Object target, Map<String, Object> properties) {}
```

- **Dòng 6.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

## `GraphFileController.java`

*Controller, 52 dòng, `graphdata/web/GraphFileController.java`.*

Nhập lại file JSON đã xuất ra từ khung vẽ.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc).
- Spring MVC: `MultipartFile` (file người dùng tải lên).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`GraphFileImport`](#graphfileimportjava), [`GraphFileImport.GraphFile`](#graphfileimportjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 23
@RestController
@RequestMapping(ApiPaths.GRAPH)
class GraphFileController {
    private final GraphCatalog graphs;
    private final GraphFileImport files;
    private final JsonMapper json;

    GraphFileController(GraphCatalog graphs, GraphFileImport files, JsonMapper json) {
        this.graphs = graphs;
        this.files = files;
        this.json = json;
    }
```

- **Dòng 23.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 24.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 26.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 27.** `files`: [`GraphFileImport`](#graphfileimportjava). Ghi lại một hình đã xuất ra file.
- **Dòng 28.** `json`: đọc và viết JSON.

### `GraphFileController.add`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/import`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 36
@Audit("Nhập đỉnh và cạnh từ file")
@Allow.GraphReader
@PostMapping("/import")
Object add(@PathVariable String space, @PathVariable String graph, @RequestPart MultipartFile file)
        throws IOException {
    GraphFile content;
    try (InputStream body = file.getInputStream()) {
        content = json.readValue(body, GraphFile.class);
    } catch (JacksonException e) {
        throw bad("File không đúng dạng. Hãy chọn file JSON đã xuất ra từ khung vẽ");
    }
    if (content == null) {
        throw bad("File không có gì");
    }
    return files.write(graphs.get(space, graph), content);
}
```

- **Dòng 36.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhập đỉnh và cạnh từ file".
- **Dòng 37.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/import`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 39.** `@RequestPart MultipartFile file`: Một phần của yêu cầu dạng *multipart*, là kiểu trình duyệt dùng để gửi file. [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestPart`](../annotation.md#requestpart) trên `file`: Lấy file người dùng tải lên.
- **Dòng 42.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 43.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 44.** `} catch (JacksonException e) {`: Lỗi đọc JSON có câu chữ kỹ thuật bằng tiếng Anh. Đổi thành câu người dùng hiểu được. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 47.** `if (content == null)`: File chỉ có chữ `null` vẫn là JSON hợp lệ, và đọc ra null.

## `LabelFieldsResponse.java`

*Record, 29 dòng, `graphdata/web/LabelFieldsResponse.java`.*

Màn hình sửa đỉnh, cạnh cần biết thuộc tính nào bắt buộc, thuộc tính nào không sửa được. Tên trường viết kiểu camelCase vì màn hình đọc như vậy.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava).

### Khai báo

```java 12
record LabelFieldsResponse(
        @JsonProperty("nullableProps") List<String> nullable,
        @JsonProperty("nonNullableProps") List<String> required,
        @JsonProperty("primaryKeys") List<String> keys) {
```

- **Dòng 13.** `@JsonProperty("nullableProps")`: Cả dự án viết JSON kiểu `gach_duoi`, riêng màn hình này đọc `camelCase`. Ghi tên rõ ở đây thay vì đổi quy tắc chung. [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `nullableProps`.
- **Dòng 14.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `nonNullableProps`.
- **Dòng 15.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `primaryKeys`.

### `LabelFieldsResponse.of`

*Ai gọi: [`EdgeController.fields`](#edgecontrollerfields), [`VertexController.fields`](#vertexcontrollerfields).*

```java 16
public static LabelFieldsResponse of(Label label) {
    return new LabelFieldsResponse(
            label.properties().stream()
                    .filter(Property::nullable)
                    .map(Property::name)
                    .toList(),
            label.properties().stream()
                    .filter(property -> !property.nullable())
                    .map(Property::name)
                    .filter(name -> !label.keys().contains(name))
                    .toList(),
            label.keys());
}
```

- **Dòng 18.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 19.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 20.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 21.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 23.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 25.** [`Label.keys`](../schema/kieu.md#labeljava): Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh.

## `StatisticsController.java`

*Controller, 47 dòng, `graphdata/web/StatisticsController.java`.*

Số đỉnh, số cạnh và dung lượng của một đồ thị.

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphStatistics`](#graphstatisticsjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 16
@RestController
@RequestMapping(ApiPaths.GRAPH)
class StatisticsController {
    private final GraphCatalog graphs;
    private final GraphStatistics statistics;

    StatisticsController(GraphCatalog graphs, GraphStatistics statistics) {
        this.graphs = graphs;
        this.statistics = statistics;
    }
```

- **Dòng 16.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 17.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 19.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 20.** `statistics`: [`GraphStatistics`](#graphstatisticsjava). Đếm đỉnh và cạnh.

### `StatisticsController.totals`

Địa chỉ tên `gremlin-query` nghe không liên quan tới đếm. Giữ vậy vì giao diện lấy từ Hubble gọi đúng tên đó.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-query`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 27
@Allow.GraphReader
@GetMapping("/gremlin-query")
TotalsResponse totals(@PathVariable String space, @PathVariable String graph) {
    return TotalsResponse.of(statistics.count(graphs.get(space, graph)));
}
```

- **Dòng 27.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 28.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/gremlin-query`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 29.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 30.** [`GraphStatistics.count`](#graphstatisticscount): Đếm những loại mà người này được xem.

### `StatisticsController.statistics`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/statistics`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này; và [`StatisticsController.refresh`](#statisticscontrollerrefresh).*

```java 33
@Allow.GraphReader
@GetMapping("/statistics")
StatisticsResponse statistics(@PathVariable String space, @PathVariable String graph) {
    Graph current = graphs.get(space, graph);
    return StatisticsResponse.of(statistics.count(current), statistics.storage(current));
}
```

- **Dòng 33.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 34.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/statistics`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 37.** [`GraphStatistics.storage`](#graphstatisticsstorage): Dung lượng tính bằng KB, là đơn vị giao diện dùng.

### `StatisticsController.refresh`

Số luôn được đếm lúc hỏi nên làm mới cũng chỉ là hỏi lại.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/statistics`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 41
@Audit("")
@Allow.GraphReader
@PostMapping("/statistics")
StatisticsResponse refresh(@PathVariable String space, @PathVariable String graph) {
    return statistics(space, graph);
}
```

- **Dòng 41.** `@Audit("")`: Mọi hàm không phải GET đều phải có `@Audit`. Chuỗi rỗng nghĩa là "đã nghĩ tới và quyết định không ghi nhật ký". [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 42.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 43.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/statistics`, tính tiếp từ địa chỉ gốc của controller.

## `StatisticsResponse.java`

*Record, 28 dòng, `graphdata/web/StatisticsResponse.java`.*

Câu trả lời của trang Tổng quan: mỗi loại có bao nhiêu, dung lượng bao nhiêu, đếm lúc nào.

- `storage`: dung lượng, tính bằng KB

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphStatistics.Counts`](#graphstatisticsjava).

### Khai báo

```java 8
record StatisticsResponse(
        long vertexCount,
        long edgeCount,
        Map<String, Long> vertices,
        Map<String, Long> edges,
        boolean approximate,
        long scanLimit,
        long storage,
        LocalDateTime updateTime) {
```

### `StatisticsResponse.of`

Hàm tạo từ dữ liệu nghiệp vụ. Tách `Counts` khỏi `StatisticsResponse` để đổi cách đếm không làm đổi JSON.

*Ai gọi: [`StatisticsController.statistics`](#statisticscontrollerstatistics).*

```java 17
public static StatisticsResponse of(Counts counts, long storage) {
    return new StatisticsResponse(
            counts.vertexCount(),
            counts.edgeCount(),
            counts.vertices(),
            counts.edges(),
            counts.approximate(),
            counts.limit(),
            storage,
            counts.time());
}
```

## `TotalsResponse.java`

*Record, 18 dòng, `graphdata/web/TotalsResponse.java`.*

Hai con số ở đầu màn hình đồ thị. Hai tên đầu viết liền vì màn hình đọc như vậy.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

**Dùng của dự án:** [`GraphStatistics.Counts`](#graphstatisticsjava).

### Khai báo

```java 8
record TotalsResponse(
        @JsonProperty("vertexcount") long vertices,
        @JsonProperty("edgecount") long edges,
        LocalDateTime date,
        boolean approximate,
        long scanLimit) {
```

- **Dòng 9.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `vertexcount`.
- **Dòng 10.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `edgecount`.

### `TotalsResponse.of`

*Ai gọi: [`StatisticsController.totals`](#statisticscontrollertotals).*

```java 14
public static TotalsResponse of(Counts counts) {
    return new TotalsResponse(
            counts.vertexCount(), counts.edgeCount(), counts.time(), counts.approximate(), counts.limit());
}
```

## `VertexController.java`

*Controller, 98 dòng, `graphdata/web/VertexController.java`.*

Xem, thêm, sửa, xóa từng đỉnh. ID luôn nằm ngoài đường dẫn, vì nó chứa được cả dấu gạch chéo.

Lớp nhận yêu cầu HTTP. Nó chỉ làm ba việc: lấy dữ liệu từ yêu cầu, gọi dịch vụ, đổi kết quả thành JSON. Không có luật nghiệp vụ nào ở đây.

`@Allow.GraphReader` ở cả hàm sửa và xóa không phải là nhầm. Vào cửa chỉ cần xem được đồ thị. Có được ghi **loại đỉnh này** không thì phải biết loại mới trả lời được, nên [`WritePermissions`](ghi.md#writepermissionsjava) kiểm khi ghi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`VertexService`](#vertexservicejava), [`VertexService.ComputedValues`](#vertexservicejava), [`GraphJson`](kieu.md#graphjsonjava), [`Vertex`](kieu.md#vertexjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 26
@RestController
@RequestMapping(ApiPaths.GRAPH)
class VertexController {
    private static final int AT_ONCE = 1000;

    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final VertexService vertices;

    VertexController(GraphCatalog graphs, SchemaCatalog schemas, VertexService vertices) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.vertices = vertices;
    }
```

- **Dòng 26.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 27.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 29.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 31.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 32.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 33.** `vertices`: [`VertexService`](#vertexservicejava). Xem, thêm, sửa, xóa từng đỉnh.

### `VertexController.vertex`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/vertex`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 41
@Allow.GraphReader
@GetMapping("/vertex")
Object vertex(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String label,
        @RequestParam String id) {
    return GraphJson.of(vertices.findVertex(graphs.get(space, graph), label, id));
}
```

- **Dòng 41.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 42.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/vertex`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 44.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 46.** [`@RequestParam`](../annotation.md#requestparam) trên `label`, `id`: Lấy từ phần sau dấu `?`.
- **Dòng 47.** `@RequestParam String id`: Lấy từ phần sau dấu hỏi: `/vertex?label=nguoi&id=1:An`. ID có thể chứa dấu gạch chéo nên không đặt trong đường dẫn được.

### `VertexController.add`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/vertex`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 51
@Audit("Thêm đỉnh")
@Allow.GraphReader
@PostMapping("/vertex")
Object add(@PathVariable String space, @PathVariable String graph, @RequestBody VertexRequest form) {
    Vertex added = vertices.addVertex(graphs.get(space, graph), form.label(), form.id(), form.properties());
    return GraphJson.of(List.of(added), List.of());
}
```

- **Dòng 51.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm đỉnh".
- **Dòng 52.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 53.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/vertex`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 54.** `@RequestBody VertexRequest form`: Spring đọc JSON trong thân yêu cầu thành đối tượng này. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `VertexController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/vertex`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 59
@Audit("Sửa đỉnh")
@Allow.GraphReader
@PutMapping("/vertex")
Object update(@PathVariable String space, @PathVariable String graph, @RequestBody VertexRequest form) {
    Vertex changed = vertices.updateVertex(graphs.get(space, graph), form.label(), form.id(), form.properties());
    return GraphJson.of(List.of(changed), List.of());
}
```

- **Dòng 59.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa đỉnh".
- **Dòng 60.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 61.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/vertex`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 63.** [`VertexService.updateVertex`](#vertexserviceupdatevertex): Sửa những thuộc tính có trong `properties`, thuộc tính khác giữ nguyên.

### `VertexController.writeOlap`

Để chương trình tính toán ở ngoài ghi kết quả lên những đỉnh có sẵn, vào các thuộc tính OLAP. Một lần gửi được hết hoặc không được gì.

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/vertices/olap`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 71
@Audit("Ghi kết quả tính toán")
@Allow.GraphReader
@PutMapping("/vertices/olap")
void writeOlap(@PathVariable String space, @PathVariable String graph, @RequestBody List<VertexRequest> rows) {
    check(!rows.isEmpty() && rows.size() <= AT_ONCE, "Mỗi lần ghi từ 1 tới %d đỉnh", AT_ONCE);
    List<ComputedValues> values = rows.stream()
            .map(row -> new ComputedValues(row.label(), row.id(), row.properties()))
            .toList();
    vertices.writeComputedValues(graphs.get(space, graph), values);
}
```

- **Dòng 71.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Ghi kết quả tính toán".
- **Dòng 72.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 73.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/vertices/olap`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 75.** `check(!rows.isEmpty() && rows.size() <= AT_ONCE,`: Chặn trước, để không ai gửi cả triệu dòng vào một giao dịch.
- **Dòng 79.** [`VertexService.writeComputedValues`](#vertexservicewritecomputedvalues): Ghi kết quả tính toán lên những đỉnh có sẵn, tất cả trong một giao dịch.

### `VertexController.remove`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/vertex`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 82
@Audit("Xóa đỉnh")
@Allow.GraphReader
@DeleteMapping("/vertex")
void remove(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String label,
        @RequestParam String id) {
    vertices.removeVertex(graphs.get(space, graph), label, id);
}
```

- **Dòng 82.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa đỉnh".
- **Dòng 83.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 84.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/vertex`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 90.** [`VertexService.removeVertex`](#vertexserviceremovevertex): Xóa đỉnh cùng mọi cạnh của nó.

### `VertexController.fields`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/vertexlabel/{label}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 93
@Allow.GraphReader
@GetMapping("/vertexlabel/{label}")
LabelFieldsResponse fields(@PathVariable String space, @PathVariable String graph, @PathVariable String label) {
    return LabelFieldsResponse.of(schemas.seen(graphs.get(space, graph)).vertexLabel(label));
}
```

- **Dòng 93.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 94.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/vertexlabel/{label}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 96.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.

## `VertexRequest.java`

*Record, 6 dòng, `graphdata/web/VertexRequest.java`.*

Thân yêu cầu thêm hoặc sửa đỉnh, ví dụ `{"label": "nguoi", "properties": {"ten": "Cúc"}}`.

- `id`: chỉ cần với loại đỉnh do người dùng tự đặt ID

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
record VertexRequest(Object id, String label, Map<String, Object> properties) {}
```

## `EdgeService.java`

*Service, 73 dòng, `graphdata/application/EdgeService.java`.*

Xem, thêm, sửa, xóa từng cạnh. Mỗi hàm ghi là trọn một giao dịch: được hết hoặc không được gì.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](hop-dong.md#graphdataservicejava), [`GraphReadSession`](hop-dong.md#graphreadsessionjava), [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Vertex`](kieu.md#vertexjava).

### Khai báo

```java 20
@Service
public class EdgeService {
    private final GraphDataService data;

    EdgeService(GraphDataService data) {
        this.data = data;
    }
```

- **Dòng 20.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 22.** `data`: [`GraphDataService`](hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

### `EdgeService.AddedEdge`

Cạnh vừa thêm, kèm hai đầu để giao diện vẽ được cạnh nối tới một đỉnh chưa có trên hình.

- `ends`: chỉ có một đỉnh nếu cạnh nối đỉnh với chính nó

```java 33
public record AddedEdge(Edge edge, List<Vertex> ends) {}
```

### `EdgeService.findEdge`

*Ai gọi: [`EdgeController.edge`](#edgecontrolleredge).*

```java 35
public Edge findEdge(Graph graph, String id) {
    Edge edge = data.read(graph, view -> view.edge(EdgeId.parse(id, view.schema())));
    if (edge == null) {
        throw missing("Không có cạnh '%s'", id);
    }
    return edge;
}
```

- **Dòng 36.** [`GraphDataService.read`](hop-dong.md#graphdataservicejava): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm. [`GraphReadSession.edge`](hop-dong.md#graphreadsessionjava): Cạnh có ID này, hoặc null. [`EdgeId.parse`](kieu.md#edgeidparse): Đọc lại chuỗi do `toString` viết ra. [`GraphReadSession.schema`](hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.

### `EdgeService.addEdge`

*Ai gọi: [`EdgeController.add`](#edgecontrolleradd).*

```java 43
public AddedEdge addEdge(Graph graph, String label, Object source, Object target, Map<String, Object> properties) {
    return data.write(graph, session -> addEdge(session, label, source, target, properties));
}
```

- **Dòng 44.** `removeEdge` trả về false khi không có cạnh, lúc đó trả lời 404.

### `EdgeService.addEdge (2)`

*Ai gọi: [`EdgeService.addEdge`](#edgeserviceaddedge).*

```java 47
private static AddedEdge addEdge(
        GraphWriteSession session, String label, Object source, Object target, Map<String, Object> properties) {
    Edge added = session.addEdge(label, source, target, properties);
    return new AddedEdge(added, endsOf(session, added));
}
```

- **Dòng 49.** [`GraphWriteSession.addEdge`](hop-dong.md#graphwritesessionjava): Nối hai đỉnh, hoặc thay toàn bộ thuộc tính nếu cạnh này đã có.

### `EdgeService.endsOf`

*Ai gọi: [`EdgeService.addEdge`](#edgeserviceaddedge-2).*

```java 53
private static List<Vertex> endsOf(GraphReadSession view, Edge edge) {
    return Stream.of(edge.source(), edge.target())
            .distinct()
            .map(view::vertex)
            .filter(Objects::nonNull)
            .toList();
}
```

- **Dòng 54.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 55.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 56.** [`GraphReadSession.vertex`](hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null.
- **Dòng 57.** `nonNull` của `Objects`: khác null.

### `EdgeService.updateEdge`

Sửa những thuộc tính có trong `properties`, thuộc tính khác giữ nguyên.

*Ai gọi: [`EdgeController.update`](#edgecontrollerupdate).*

```java 62
public Edge updateEdge(Graph graph, String id, Map<String, Object> properties) {
    check(properties != null, "Chưa có thuộc tính nào để sửa");
    return data.write(graph, session -> session.updateEdge(EdgeId.parse(id, session.schema()), properties));
}
```

- **Dòng 63.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 64.** [`GraphWriteSession.updateEdge`](hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.

### `EdgeService.removeEdge`

*Ai gọi: [`EdgeController.remove`](#edgecontrollerremove).*

```java 67
public void removeEdge(Graph graph, String id) {
    boolean removed = data.write(graph, session -> session.removeEdge(EdgeId.parse(id, session.schema())));
    if (!removed) {
        throw missing("Không có cạnh '%s'", id);
    }
}
```

- **Dòng 68.** [`GraphWriteSession.removeEdge`](hop-dong.md#graphwritesessionjava): Trả về false nếu không có cạnh này.

## `GraphFileImport.java`

*Service, 120 dòng, `graphdata/application/GraphFileImport.java`.*

Ghi lại một hình đã xuất ra file. Cả file là một giao dịch: một chỗ sai thì không ghi gì.

Nút "Nhập" trên khung vẽ: đưa lại một hình đã xuất ra file JSON, có thể sang đồ thị khác.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`AlgorithmResults`](hop-dong.md#algorithmresultsjava), [`GraphDataService`](hop-dong.md#graphdataservicejava), [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Edge`](kieu.md#edgejava), [`GraphJson`](kieu.md#graphjsonjava), [`Vertex`](kieu.md#vertexjava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 23
@Service
public class GraphFileImport {
    /** Nhiều hơn thì dùng việc nhập dữ liệu, chỗ đó chạy nền và chia theo lô. */
    private static final int MOST = 20_000;
```

- **Dòng 23.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 37.** `data`: [`GraphDataService`](hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

### `GraphFileImport.GraphFile`

Nội dung file, đúng dạng mà giao diện xuất ra.

```java 29
public record GraphFile(List<VertexLine> vertices, List<EdgeLine> edges) {
```

### `GraphFileImport.GraphFile.VertexLine`

Một đỉnh trong file.

```java 31
public record VertexLine(Object id, String label, Map<String, Object> properties) {}
```

### `GraphFileImport.GraphFile.EdgeLine`

Một cạnh trong file. Hai đầu được ghi bằng ID của đỉnh.

```java 34
public record EdgeLine(String label, Object source, Object target, Map<String, Object> properties) {}
```

### `GraphFileImport.write`

- Trả về: những gì vừa ghi, theo dạng gửi cho giao diện

*Ai gọi: [`GraphFileController.add`](#graphfilecontrolleradd).*

```java 44
public Map<String, Object> write(Graph graph, GraphFile file) {
    List<GraphFile.VertexLine> vertices = file.vertices() == null ? List.of() : file.vertices();
    List<GraphFile.EdgeLine> edges = file.edges() == null ? List.of() : file.edges();
    check(
            !vertices.isEmpty() || !edges.isEmpty(),
            "File không có đỉnh hay cạnh nào. Hãy chọn file JSON đã xuất ra từ khung vẽ");
    check(
            vertices.size() + edges.size() <= MOST,
            "File có %d đỉnh và cạnh, ở đây nhận tối đa %d. Nhiều hơn thì dùng màn Nhập dữ liệu",
            vertices.size() + edges.size(),
            MOST);
    return data.write(graph, session -> {
        // Sang đồ thị khác thì cùng một đỉnh có thể mang ID khác, nên cạnh phải theo ID mới.
        Map<String, Object> moved = new HashMap<>();
        Map<Object, Vertex> written = new LinkedHashMap<>();
        for (int i = 0; i < vertices.size(); i++) {
            GraphFile.VertexLine line = vertices.get(i);
            Vertex vertex = at("Đỉnh", i, () -> add(session, line));
            moved.put(String.valueOf(line.id()), vertex.id());
            written.put(vertex.id(), vertex);
        }
        Map<Object, Edge> linked = new LinkedHashMap<>();
        for (int i = 0; i < edges.size(); i++) {
            GraphFile.EdgeLine line = edges.get(i);
            Edge edge = at(
                    "Cạnh",
                    i,
                    () -> session.addEdge(
                            line.label(),
                            moved.getOrDefault(String.valueOf(line.source()), line.source()),
                            moved.getOrDefault(String.valueOf(line.target()), line.target()),
                            own(line.properties())));
            linked.put(edge.id(), edge);
        }
        return GraphJson.of(written.values(), linked.values());
    });
}
```

- **Dòng 45.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 47.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 55.** [`GraphDataService.write`](hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 57.** `Map<String, Object> moved = new HashMap<>();`: Sổ "ID trong file → ID thật". Loại tự sinh ID thì sang đồ thị mới sẽ có số khác, cạnh phải theo số mới.
- **Dòng 61.** [`GraphFileImport.at`](#graphfileimportat): Nói rõ sai ở chỗ nào trong file.
- **Dòng 71.** [`GraphWriteSession.addEdge`](hop-dong.md#graphwritesessionjava): Nối hai đỉnh, hoặc thay toàn bộ thuộc tính nếu cạnh này đã có.
- **Dòng 73.** Không có trong sổ nghĩa là đỉnh không nằm trong file: thử dùng nguyên ID, có thể đỉnh đã có sẵn. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 75.** [`GraphFileImport.own`](#graphfileimportown): File xuất ra có cả kết quả thuật toán đang hiện trên đỉnh, thứ đó không phải dữ liệu của người dùng.

### `GraphFileImport.add`

*Ai gọi: [`GraphFileImport.write`](#graphfileimportwrite).*

```java 82
private static Vertex add(GraphWriteSession session, GraphFile.VertexLine line) {
    Map<String, Object> properties = own(line.properties());
    IdStrategy strategy = session.schema().vertexLabel(line.label()).idStrategy();
    if (strategy == IdStrategy.AUTOMATIC && line.id() != null) {
        // Loại tự sinh ID mà nhập lại vào chính đồ thị cũ thì sửa đỉnh đang có, không tạo thêm một đỉnh giống hệt.
        Vertex known = session.vertex(session.vertexId(line.label(), line.id()));
        if (known != null && known.label().equals(line.label())) {
            return session.updateVertex(known.id(), properties);
        }
    }
    return session.addVertex(
            line.label(),
            strategy == IdStrategy.PRIMARY_KEY || strategy == IdStrategy.AUTOMATIC ? null : line.id(),
            properties);
}
```

- **Dòng 84.** [`GraphReadSession.schema`](hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 85.** `if (strategy == IdStrategy.AUTOMATIC && line.id() != null)`: Nhập lại vào chính đồ thị cũ thì sửa đỉnh đang có, không nhân đôi.
- **Dòng 87.** [`GraphReadSession.vertex`](hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. [`GraphReadSession.vertexId`](hop-dong.md#graphreadsessionjava): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh này dùng.
- **Dòng 89.** [`GraphWriteSession.updateVertex`](hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.
- **Dòng 92.** [`GraphWriteSession.addVertex`](hop-dong.md#graphwritesessionjava): Thêm đỉnh, hoặc thay toàn bộ thuộc tính nếu đã có đỉnh mang ID này.

### `GraphFileImport.own`

File xuất ra có cả kết quả thuật toán đang hiện trên đỉnh, thứ đó không phải dữ liệu của người dùng.

*Ai gọi: [`GraphFileImport.write`](#graphfileimportwrite), [`GraphFileImport.add`](#graphfileimportadd).*

```java 99
private static Map<String, Object> own(Map<String, Object> properties) {
    Map<String, Object> own = new HashMap<>(properties == null ? Map.of() : properties);
    own.keySet().removeIf(AlgorithmResults::isResult);
    return own;
}
```

- **Dòng 100.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 101.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện. [`AlgorithmResults.isResult`](hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.

### `GraphFileImport.Work`

```java 105
private interface Work<T> {
    T run();
}
```

- **Dòng 105.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 106.** `run`. Ai gọi: [`GraphFileImport.at`](#graphfileimportat).

### `GraphFileImport.at`

Nói rõ sai ở chỗ nào trong file. Lỗi không phải do nội dung file, như thiếu quyền, thì giữ nguyên.

*Ai gọi: [`GraphFileImport.write`](#graphfileimportwrite).*

```java 110
private static <T> T at(String kind, int index, Work<T> work) {
    try {
        return work.run();
    } catch (DomainException e) {
        if (e.code() != ErrorCode.INVALID_ARGUMENT && e.code() != ErrorCode.NOT_FOUND) {
            throw e;
        }
        throw bad("%s thứ %d trong file: %s", kind, index + 1, e.getMessage());
    }
}
```

- **Dòng 117.** Người dùng đếm từ 1, chương trình đếm từ 0.

### `GraphFileImport.data`

```java 37
private final GraphDataService data;
```

### `GraphFileImport.GraphFileImport`

```java 39
GraphFileImport(GraphDataService data) {
    this.data = data;
}
```

## `GraphStatistics.java`

*Bean, 143 dòng, `graphdata/application/GraphStatistics.java`.*

Đếm đỉnh và cạnh.

Số đỉnh, số cạnh ở đầu màn hình. Đếm thật thì đúng nhưng lâu, ước lượng thì nhanh nhưng lệch. Lớp này chọn theo cỡ đồ thị.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị), `WeakHashMap` (bảng tra tự bỏ mục khi khóa không còn ai dùng).

**Dùng của dự án:** [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphDetail`](../catalog/hop-dong.md#graphdetailjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphSessions`](phien.md#graphsessionsjava), [`ReadSession`](phien.md#readsessionjava), [`CurrentStore`](ma-hoa.md#currentstorejava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`GraphStore`](../store/kho.md#graphstorejava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 22
@Component
public class GraphStatistics implements GraphDetail {
    /** Đếm tối đa chừng này rồi dừng, để đồ thị lớn không bắt người xem chờ lâu. */
    private static final long LIMIT = 1_000_000;
    /** Đồ thị cỡ này đếm hết chỉ mất vài chục phần nghìn giây, nên danh sách đồ thị cũng đếm thật. */
    private static final long SMALL = 100_000;
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `implements`: [`GraphDetail`](../catalog/hop-dong.md#graphdetailjava) (Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách).
- **Dòng 47.** `graphs`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.
- **Dòng 48.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 49.** `stores`: [`CurrentStore`](ma-hoa.md#currentstorejava). Kho mà một đồ thị đang dùng ngay lúc này.

### `GraphStatistics.Counts`

- `vertices`: số đỉnh theo từng loại
- `approximate`: true nếu đã dừng ở giới hạn nên con số thật còn lớn hơn

```java 33
public record Counts(
        Map<String, Long> vertices, Map<String, Long> edges, boolean approximate, long limit, LocalDateTime time) {
```

### `GraphStatistics.Counts.vertexCount`

*Ai gọi: [`GraphStatistics.describe`](#graphstatisticsdescribe), [`StatisticsResponse.of`](#statisticsresponseof), [`TotalsResponse.of`](#totalsresponseof). Kiểm thử gọi thẳng: `StatisticsTest`.*

```java 35
public long vertexCount() {
    return vertices.values().stream().mapToLong(Long::longValue).sum();
}
```

- **Dòng 36.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.

### `GraphStatistics.Counts.edgeCount`

*Ai gọi: [`GraphStatistics.describe`](#graphstatisticsdescribe), [`StatisticsResponse.of`](#statisticsresponseof), [`TotalsResponse.of`](#totalsresponseof). Kiểm thử gọi thẳng: `StatisticsTest`.*

```java 39
public long edgeCount() {
    return edges.values().stream().mapToLong(Long::longValue).sum();
}
```

### `GraphStatistics.Known`

Kết quả đếm đầy đủ của một kho lúc nó ở phiên bản `version`.

```java 45
private record Known(long version, Counts counts) {}
```

### `GraphStatistics.count`

Đếm những loại mà người này được xem. Dữ liệu chưa đổi từ lần đếm trước thì dùng lại số cũ.

*Ai gọi: [`GraphStatistics.describe`](#graphstatisticsdescribe), [`StatisticsController.totals`](#statisticscontrollertotals), [`StatisticsController.statistics`](#statisticscontrollerstatistics). Kiểm thử gọi thẳng: `StatisticsTest`.*

```java 60
public Counts count(Graph graph) {
    if (!whole(graph)) {
        return scan(graph);
    }
    GraphStore store = stores.of(graph);
    // Hỏi phiên bản trước khi đếm: có ai ghi trong lúc đếm thì kết quả bị coi là cũ, chứ không bị coi nhầm là mới.
    long version = store.version();
    Counts last = remembered(store, version);
    if (last != null) {
        return last;
    }
    Counts counts = scan(graph);
    known.put(store, new Known(version, counts));
    return counts;
}
```

- **Dòng 61.** `if (!whole(graph)) {`: Người chỉ xem được một phần thì đếm riêng, không dùng số nhớ sẵn của người xem hết.
- **Dòng 66.** `long version = store.version();`: Kho chưa đổi từ lần trước thì trả số cũ ngay.

### `GraphStatistics.remembered`

*Ai gọi: [`GraphStatistics.count`](#graphstatisticscount), [`GraphStatistics.describe`](#graphstatisticsdescribe).*

```java 76
private Counts remembered(GraphStore store, long version) {
    Known last = known.get(store);
    return last != null && last.version() == version ? last.counts() : null;
}
```

### `GraphStatistics.whole`

Người này được xem mọi thứ trong đồ thị. Số của họ đúng cho mọi người như họ.

*Ai gọi: [`GraphStatistics.count`](#graphstatisticscount), [`GraphStatistics.describe`](#graphstatisticsdescribe).*

```java 82
private boolean whole(Graph graph) {
    return permissions.on(graph.space(), graph.name()).whole(Action.READ);
}
```

- **Dòng 83.** [`Access.whole`](../auth/hop-dong.md#accesswhole): Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

### `GraphStatistics.scan`

*Ai gọi: [`GraphStatistics.count`](#graphstatisticscount).*

```java 86
private Counts scan(Graph graph) {
    return graphs.reading(graph, view -> {
        Map<String, Long> vertices = new LinkedHashMap<>();
        Map<String, Long> edges = new LinkedHashMap<>();
        long left = LIMIT;
        for (Label label : view.schema().vertexLabels()) {
            left -= count(view, label, vertices, left);
        }
        for (EdgeLabel label : view.schema().edgeLabels()) {
            if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                left -= count(view, label, edges, left);
            }
        }
        return new Counts(vertices, edges, left == 0, LIMIT, LocalDateTime.now());
    });
}
```

- **Dòng 87.** [`GraphSessions.reading`](phien.md#graphsessionsreading): Như `read`, cho những phần trong miền cần đọc thẳng các dòng của kho.
- **Dòng 91.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa. [`ReadSession.schema`](phien.md#readsessionschema): Phần schema người đang đọc được biết. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 92.** `left -= count(view, label, vertices, left)`: Đếm tối đa một triệu cho **cả đồ thị**, mỗi loại dùng hết bao nhiêu thì loại sau còn bấy nhiêu.
- **Dòng 94.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 99.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `GraphStatistics.storage`

Dung lượng tính bằng KB, là đơn vị giao diện dùng.

*Ai gọi: [`GraphStatistics.describe`](#graphstatisticsdescribe), [`StatisticsController.statistics`](#statisticscontrollerstatistics).*

```java 104
public long storage(Graph graph) {
    return Math.ceilDiv(stores.of(graph).bytes(), 1024);
}
```

- **Dòng 105.** `ceilDiv` của `Math`: chia rồi làm tròn lên. [`GraphStore.bytes`](../store/kho.md#graphstorebytes): Dung lượng trên đĩa, gồm cả nhật ký vì phần vừa ghi mới chỉ nằm ở đó.

### `GraphStatistics.describe`

Danh sách đồ thị cần số ngay, nên đồ thị lớn thì chỉ ước lượng.

Màn danh sách đồ thị gọi hàm này cho từng đồ thị. Đồ thị nhỏ thì đếm thật, đồ thị lớn mà chưa đếm bao giờ thì hỏi ước lượng của RocksDB.

*Làm theo lời hứa của [`GraphDetail.describe`](../catalog/hop-dong.md#graphdetailjava). Ai gọi: [`GraphController.view`](../catalog/dich-vu.md#graphcontrollerview-2). Kiểm thử gọi thẳng: `StatisticsTest`.*

```java 109
@Override
public void describe(Graph graph, Map<String, Object> detail) {
    GraphStore store = stores.of(graph);
    detail.put("storage", storage(graph));
    // Số ước lượng gồm cả những loại người này không được xem.
    if (!whole(graph) || store.estimate(Table.LABEL) <= SMALL || remembered(store, store.version()) != null) {
        Counts counts = count(graph);
        detail.put(
                "statistic",
                Map.of(
                        "vertex",
                        counts.vertexCount(),
                        "edge",
                        counts.edgeCount(),
                        "approximate",
                        counts.approximate()));
    } else {
        detail.put(
                "statistic",
                Map.of(
                        "vertex",
                        store.estimate(Table.VERTEX),
                        "edge",
                        store.estimate(Table.OUT),
                        "approximate",
                        true));
    }
}
```

- **Dòng 109.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 112.** [`GraphStatistics.storage`](#graphstatisticsstorage): Dung lượng tính bằng KB, là đơn vị giao diện dùng.
- **Dòng 114.** [`GraphStore.estimate`](../store/kho.md#graphstoreestimate): Số khóa ước lượng, lấy ngay không phải đếm.
- **Dòng 115.** [`GraphStatistics.count`](#graphstatisticscount): Đếm những loại mà người này được xem.

### `GraphStatistics.count (2)`

*Ai gọi: [`GraphStatistics.scan`](#graphstatisticsscan).*

```java 138
private static long count(ReadSession view, Label label, Map<String, Long> counts, long limit) {
    long count = view.count(label, limit);
    counts.put(label.name(), count);
    return count;
}
```

- **Dòng 139.** [`ReadSession.count`](phien.md#readsessioncount): Đếm đỉnh hoặc cạnh của một loại, dừng lại khi đủ `limit`.

### `GraphStatistics.graphs`

```java 47
private final GraphSessions graphs;
```

### `GraphStatistics.permissions`

```java 48
private final PermissionService permissions;
```

### `GraphStatistics.stores`

```java 49
private final CurrentStore stores;
```

### `GraphStatistics.known`

```java 51
private final Map<GraphStore, Known> known = Collections.synchronizedMap(new WeakHashMap<>());
```

- **Dòng 51.** `Collections.synchronizedMap(new WeakHashMap<>())`: `WeakHashMap` tự bỏ mục khi khóa không còn ai dùng. Kho bị đóng thì số đếm của nó tự mất, không cần ai dọn.

### `GraphStatistics.GraphStatistics`

```java 53
GraphStatistics(GraphSessions graphs, PermissionService permissions, CurrentStore stores) {
    this.graphs = graphs;
    this.permissions = permissions;
    this.stores = stores;
}
```

## `ResultStore.java`

*Service, 186 dòng, `graphdata/application/ResultStore.java`.*

Kết quả của những thuật toán tính trên toàn đồ thị. Nằm ngay trong kho của đồ thị để hiện được trên đỉnh như một thuộc tính, tên là dấu `~` rồi tới tên thuật toán.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `LongConsumer` (nhận một số nguyên lớn).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`AlgorithmResults`](hop-dong.md#algorithmresultsjava), [`ResultRows`](chi-muc.md#resultrowsjava), [`GraphSessions`](phien.md#graphsessionsjava), [`ReadSession`](phien.md#readsessionjava), [`WriteSession`](phien.md#writesessionjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava), [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava).

### Khai báo

```java 27
@Service
public class ResultStore implements AlgorithmResults {
    private static final int BATCH = 2000;

    private final GraphSessions graphs;

    ResultStore(GraphSessions graphs) {
        this.graphs = graphs;
    }
```

- **Dòng 27.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 28.** `implements`: [`AlgorithmResults`](hop-dong.md#algorithmresultsjava) (Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị).
- **Dòng 31.** `graphs`: [`GraphSessions`](phien.md#graphsessionsjava). Cửa vào của mọi việc đọc và ghi đỉnh, cạnh.

### `ResultStore.save`

Ghi theo trình tự: báo "đang ghi" (-1), ghi từng đợt 2000 dòng, rồi báo "xong" với số dòng thật. Máy tắt giữa chừng thì số vẫn là -1, và không ai thấy kết quả dở.

*Làm theo lời hứa của [`AlgorithmResults.save`](hop-dong.md#algorithmresultsjava). Ai gọi: [`AlgorithmTask.save`](../algorithm/dich-vu.md#algorithmtasksave). Kiểm thử gọi thẳng: `SpeedCheck`.*

```java 37
@Override
public void save(Graph graph, long id, String name, boolean onVertices, Iterator<Row> rows, LongConsumer done) {
    delete(graph, id, done);
    boolean whole = graphs.reading(graph, ReadSession::whole);
    head(graph, new Head(id, name, onVertices, -1, whole));
    long count = 0;
    while (rows.hasNext()) {
        List<Row> batch = new ArrayList<>(BATCH);
        while (rows.hasNext() && batch.size() < BATCH) {
            batch.add(rows.next());
        }
        long from = count;
        graphs.writing(graph, editor -> writeBatch(editor, id, name, onVertices, batch, from));
        count += batch.size();
        done.accept(count);
    }
    head(graph, new Head(id, name, onVertices, count, whole));
    Map<Boolean, List<Head>> all = heads(graph).stream().collect(Collectors.partitioningBy(ResultStore::isVectors));
    dropOld(graph, all.get(true), 1, done);
    dropOld(graph, all.get(false), KEEP, done);
}
```

- **Dòng 37.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 40.** [`GraphSessions.reading`](phien.md#graphsessionsreading): Như `read`, cho những phần trong miền cần đọc thẳng các dòng của kho. [`ReadSession.whole`](phien.md#readsessionwhole): Người đang đọc có xem được mọi loại không.
- **Dòng 41.** `head(graph, new Head(id, name, onVertices, -1, whole));`: Bước báo "đang ghi".
- **Dòng 48.** `long from = count;`: Chép ra biến không đổi để lambda dùng được.
- **Dòng 49.** [`GraphSessions.writing`](phien.md#graphsessionswriting): Như `write`, cho những phần trong miền cần ghi thẳng các dòng của kho.
- **Dòng 54.** `.collect(Collectors.partitioningBy(ResultStore::isVectors))`: Chia làm hai nhóm: đúng và sai. Vector giữ 1 bản, kết quả thường giữ 20. `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc.

### `ResultStore.writeBatch`

- `from`: số thứ tự của dòng đầu tiên trong đợt này

*Ai gọi: [`ResultStore.save`](#resultstoresave).*

```java 60
private static int writeBatch(
        WriteSession editor, long id, String name, boolean onVertices, List<Row> batch, long from) {
    for (int i = 0; i < batch.size(); i++) {
        Row row = batch.get(i);
        byte[] place = ResultRows.start(ResultRows.ROW, id).whole(from + i).bytes();
        byte[] content =
                new ByteWriter().value(row.vertex()).value(row.value()).bytes();
        editor.putRow(Table.OLAP, place, content);

        Object value = valueOnVertex(name, onVertices, row, from + i);
        if (value != null) {
            byte[] key = ResultRows.valueKey(id, row.vertex());
            editor.putRow(Table.OLAP, key, new ByteWriter().value(value).bytes());
        }
    }
    return batch.size();
}
```

- **Dòng 64.** [`ByteWriter.whole`](../store/byte-va-nhat-ky.md#bytewriterwhole): Số 8 byte, số âm đứng trước số dương.
- **Dòng 66.** [`ByteWriter.value`](../store/byte-va-nhat-ky.md#bytewritervalue): Giá trị kèm kiểu của nó.
- **Dòng 69.** [`ResultStore.valueOnVertex`](#resultstorevalueonvertex): Thứ ghi kèm vào đỉnh để đọc đỉnh là thấy luôn.

### `ResultStore.valueOnVertex`

Thứ ghi kèm vào đỉnh để đọc đỉnh là thấy luôn. Vector thì quá dài nên chỉ ghi nó nằm ở dòng nào.

- Trả về: null nếu kết quả này không gắn với đỉnh

*Ai gọi: [`ResultStore.writeBatch`](#resultstorewritebatch).*

```java 83
private static Object valueOnVertex(String name, boolean onVertices, Row row, long rowNumber) {
    if (name.equals(VECTORS) && row.vertex() != null) {
        return rowNumber;
    }
    return onVertices ? row.value() : null;
}
```

### `ResultStore.isVectors`

Vector đã ghi xong. Bản ghi dở thì coi như kết quả thường, rồi cũng bị dọn.

*Ai gọi: [`ResultStore.save`](#resultstoresave), [`ResultStore.vectors`](#resultstorevectors).*

```java 91
private static boolean isVectors(Head head) {
    return head.name().equals(VECTORS) && head.rows() >= 0;
}
```

### `ResultStore.dropOld`

*Ai gọi: [`ResultStore.save`](#resultstoresave).*

```java 95
private void dropOld(Graph graph, List<Head> all, int keep, LongConsumer done) {
    for (Head old : all.subList(0, Math.max(0, all.size() - keep))) {
        delete(graph, old.id(), done);
    }
}
```

- **Dòng 96.** `subList` của `List`: một khúc của danh sách, chưa chép ra. `max` của `Math`: lấy số lớn hơn.

### `ResultStore.find`

*Làm theo lời hứa của [`AlgorithmResults.find`](hop-dong.md#algorithmresultsjava). Ai gọi: [`AlgorithmService.run`](../algorithm/dich-vu.md#algorithmservicerun-2), [`AlgorithmService.result`](../algorithm/dich-vu.md#algorithmserviceresult). Kiểm thử gọi thẳng: `SimilarVerticesTest`, `AlgorithmApiTest`.*

```java 101
@Override
public Head find(Graph graph, long id) {
    return graphs.reading(graph, view -> ResultRows.completed(view.rows(), id));
}
```

- **Dòng 103.** Đọc đầu bảng theo số hiệu, không quét tất cả các kết quả.

### `ResultStore.vectors`

*Làm theo lời hứa của [`AlgorithmResults.vectors`](hop-dong.md#algorithmresultsjava). Ai gọi: [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind-2). Kiểm thử gọi thẳng: `SimilarVerticesTest`.*

```java 106
@Override
public Head vectors(Graph graph) {
    return heads(graph).stream()
            .filter(ResultStore::isVectors)
            .reduce((_, newer) -> newer)
            .orElse(null);
}
```

- **Dòng 110.** `.reduce((_, newer) -> newer)`: Lấy phần tử cuối cùng của dòng chảy. Dấu gạch dưới là tham số không dùng tới.

### `ResultStore.position`

*Làm theo lời hứa của [`AlgorithmResults.position`](hop-dong.md#algorithmresultsjava). Ai gọi: [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind-2).*

```java 114
@Override
public long position(Graph graph, long id, Object vertex) {
    return graphs.reading(graph, view -> {
        Head head = ResultRows.completed(view.rows(), id);
        if (head == null || !isVectors(head)) {
            return -1L;
        }
        byte[] position = view.rows().get(Table.OLAP, ResultRows.valueKey(id, vertex));
        return position == null ? -1L : (long) new ByteReader(position).value();
    });
}
```

- **Dòng 117.** Chỉ bảng vector đã công bố mới có chỉ số dòng dùng được.
- **Dòng 120.** Đọc chỉ số trong cùng ảnh chụp với đầu bảng.

### `ResultStore.rows`

*Làm theo lời hứa của [`AlgorithmResults.rows`](hop-dong.md#algorithmresultsjava). Ai gọi: [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AlgorithmService.ofLabel`](../algorithm/dich-vu.md#algorithmserviceoflabel), [`AlgorithmService.export`](../algorithm/dich-vu.md#algorithmserviceexport), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind-2). Kiểm thử gọi thẳng: `AlgorithmApiTest`.*

```java 126
@Override
public List<Row> rows(Graph graph, long id, long from, int size) {
    return graphs.reading(graph, view -> {
        Head head = ResultRows.completed(view.rows(), id);
        if (head == null || from >= head.rows()) {
            return List.of();
        }
        try (Stream<RowScanner.Entry> entries = RowScanner.scan(
                view.rows(),
                Table.OLAP,
                ResultRows.start(ResultRows.ROW, id).whole(from).bytes(),
                StoreReader.after(ResultRows.start(ResultRows.ROW, id).bytes()))) {
            return entries.limit(size)
                    .map(entry -> {
                        ByteReader in = new ByteReader(entry.value());
                        return new Row(in.value(), in.value());
                    })
                    .toList();
        }
    });
}
```

- **Dòng 130.** Nếu chưa công bố, đã bị gỡ hoặc người đọc đã đến cuối bảng, trả danh sách rỗng.
- **Dòng 137.** [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.
- **Dòng 138.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 141.** `new Row(in.value(), in.value())`: Hai lời gọi giống nhau nhưng đọc hai thứ khác nhau: lần đầu là đỉnh, lần sau là giá trị. Java luôn tính tham số từ trái sang phải.

### `ResultStore.delete`

*Làm theo lời hứa của [`AlgorithmResults.delete`](hop-dong.md#algorithmresultsjava). Ai gọi: [`AlgorithmService.afterTasksDeleted`](../algorithm/dich-vu.md#algorithmserviceaftertasksdeleted).*

```java 148
@Override
public void delete(Graph graph, long id) {
    delete(graph, id, count -> {});
}
```

### `ResultStore.delete (2)`

*Ai gọi: [`ResultStore.save`](#resultstoresave), [`ResultStore.dropOld`](#resultstoredropold), [`ResultStore.delete`](#resultstoredelete).*

```java 153
private void delete(Graph graph, long id, LongConsumer done) {
    // Bỏ dòng đầu trước, để từ lúc này không ai thấy kết quả đang bị xóa dở.
    for (byte kind : new byte[] {ResultRows.HEAD, ResultRows.VALUE, ResultRows.ROW}) {
        byte[] prefix = ResultRows.start(kind, id).bytes();
        graphs.batches(graph, Table.OLAP, prefix, StoreReader.after(prefix), done, keys -> removeRows(graph, keys));
    }
}
```

- **Dòng 155.** Dòng `HEAD` đi trước. Mất nó là kết quả coi như không còn, phần sau dọn từ từ. `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 157.** [`GraphSessions.batches`](phien.md#graphsessionsbatches): Chạy qua một đoạn khóa theo từng đợt, để việc dài không giữ lock và ảnh chụp quá lâu.

### `ResultStore.removeRows`

*Ai gọi: [`ResultStore.delete`](#resultstoredelete-2).*

```java 161
private void removeRows(Graph graph, List<byte[]> keys) {
    graphs.writing(graph, editor -> {
        keys.forEach(key -> editor.removeRow(Table.OLAP, key));
        return null;
    });
}
```

- **Dòng 163.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `ResultStore.head`

*Ai gọi: [`ResultStore.save`](#resultstoresave).*

```java 168
private void head(Graph graph, Head head) {
    graphs.writing(graph, editor -> {
        editor.putRow(
                Table.OLAP,
                ResultRows.start(ResultRows.HEAD, head.id()).bytes(),
                new ByteWriter()
                        .value(head.name())
                        .value(head.onVertices())
                        .value(head.rows())
                        .value(head.whole())
                        .bytes());
        return null;
    });
}
```

### `ResultStore.heads`

*Ai gọi: [`ResultStore.save`](#resultstoresave), [`ResultStore.find`](#resultstorefind), [`ResultStore.vectors`](#resultstorevectors).*

```java 183
private List<Head> heads(Graph graph) {
    return graphs.reading(graph, view -> ResultRows.heads(view.rows()));
}
```

- **Dòng 184.** [`ResultRows.heads`](chi-muc.md#resultrowsheads): Mọi kết quả đang có, cũ đứng trước.

## `VertexService.java`

*Service, 84 dòng, `graphdata/application/VertexService.java`.*

Xem, thêm, sửa, xóa từng đỉnh. Mỗi hàm ghi là trọn một giao dịch: được hết hoặc không được gì.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`AlgorithmResults`](hop-dong.md#algorithmresultsjava), [`GraphDataService`](hop-dong.md#graphdataservicejava), [`GraphWriteSession`](hop-dong.md#graphwritesessionjava), [`Ids`](kieu.md#idsjava), [`Vertex`](kieu.md#vertexjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 20
@Service
public class VertexService {
    private final SchemaCatalog schemas;
    private final GraphDataService data;

    VertexService(SchemaCatalog schemas, GraphDataService data) {
        this.schemas = schemas;
        this.data = data;
    }
```

- **Dòng 20.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 22.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 23.** `data`: [`GraphDataService`](hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

### `VertexService.ComputedValues`

Kết quả một chương trình ở ngoài tính được cho một đỉnh, để ghi vào các thuộc tính OLAP của đỉnh đó.

```java 31
public record ComputedValues(String label, Object id, Map<String, Object> values) {}
```

### `VertexService.findVertex`

*Ai gọi: [`VertexController.vertex`](#vertexcontrollervertex).*

```java 33
public Vertex findVertex(Graph graph, String label, Object id) {
    Vertex vertex = data.read(graph, view -> view.vertex(view.vertexId(label, id)));
    return requireFound(vertex, id);
}
```

- **Dòng 34.** [`GraphDataService.read`](hop-dong.md#graphdataservicejava): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm. [`GraphReadSession.vertex`](hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. [`GraphReadSession.vertexId`](hop-dong.md#graphreadsessionjava): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh này dùng.

### `VertexService.addVertex`

- `id`: chỉ cần với loại đỉnh do người dùng tự đặt ID

*Ai gọi: [`VertexController.add`](#vertexcontrolleradd).*

```java 39
public Vertex addVertex(Graph graph, String label, Object id, Map<String, Object> properties) {
    return data.write(graph, session -> session.addVertex(label, id, properties));
}
```

- **Dòng 40.** [`GraphDataService.write`](hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì. [`GraphWriteSession.addVertex`](hop-dong.md#graphwritesessionjava): Thêm đỉnh, hoặc thay toàn bộ thuộc tính nếu đã có đỉnh mang ID này.

### `VertexService.updateVertex`

Sửa những thuộc tính có trong `properties`, thuộc tính khác giữ nguyên.

*Ai gọi: [`VertexController.update`](#vertexcontrollerupdate).*

```java 44
public Vertex updateVertex(Graph graph, String label, Object id, Map<String, Object> properties) {
    check(properties != null, "Chưa có thuộc tính nào để sửa");
    // Giao diện gửi lại mọi thứ nó đang hiện, gồm cả kết quả thuật toán, mà kết quả thì không sửa được.
    Map<String, Object> changes = new HashMap<>(properties);
    changes.keySet().removeIf(AlgorithmResults::isResult);
    Vertex changed = data.write(graph, session -> session.updateVertex(session.vertexId(label, id), changes));

    // Đọc lại để có cả kết quả thuật toán đang hiện trên đỉnh.
    Vertex shown = data.read(graph, view -> view.vertex(changed.id()));
    return shown == null ? changed : shown;
}
```

- **Dòng 45.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 48.** `changes.keySet().removeIf(AlgorithmResults::isResult);`: Xóa trên `keySet()` là xóa thật trong `Map`, vì đó là một góc nhìn chứ không phải bản chép.
- **Dòng 49.** [`GraphWriteSession.updateVertex`](hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.

### `VertexService.writeComputedValues`

Ghi kết quả tính toán lên những đỉnh có sẵn, tất cả trong một giao dịch.

*Ai gọi: [`VertexController.writeOlap`](#vertexcontrollerwriteolap).*

```java 57
public void writeComputedValues(Graph graph, List<ComputedValues> rows) {
    data.write(graph, session -> writeComputedValues(session, rows));
}
```

### `VertexService.writeComputedValues (2)`

*Ai gọi: [`VertexService.writeComputedValues`](#vertexservicewritecomputedvalues).*

```java 61
private static int writeComputedValues(GraphWriteSession session, List<ComputedValues> rows) {
    for (ComputedValues row : rows) {
        check(row.values() != null, "Đỉnh '%s' chưa có thuộc tính nào để ghi", row.id());
        session.writeOlap(session.vertexId(row.label(), row.id()), row.values());
    }
    return rows.size();
}
```

- **Dòng 64.** [`GraphWriteSession.writeOlap`](hop-dong.md#graphwritesessionjava): Ghi thuộc tính OLAP cho một đỉnh có sẵn, giá trị null là bỏ.

### `VertexService.removeVertex`

Xóa đỉnh cùng mọi cạnh của nó.

*Ai gọi: [`VertexController.remove`](#vertexcontrollerremove).*

```java 70
public void removeVertex(Graph graph, String label, Object id) {
    VertexLabel vertexLabel = schemas.seen(graph).vertexLabel(label);
    boolean removed = data.removeVertex(graph, Ids.parse(vertexLabel, id));
    if (!removed) {
        throw missing("Không có đỉnh '%s'", id);
    }
}
```

- **Dòng 71.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 72.** [`GraphDataService.removeVertex`](hop-dong.md#graphdataservicejava): Xóa đỉnh cùng mọi cạnh của nó. [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.

### `VertexService.requireFound`

*Ai gọi: [`VertexService.findVertex`](#vertexservicefindvertex).*

```java 78
private static Vertex requireFound(Vertex vertex, Object id) {
    if (vertex == null) {
        throw missing("Không có đỉnh '%s'", id);
    }
    return vertex;
}
```

- **Dòng 79.** `if (vertex == null) {`: Thành mã 404. Việc đổi lỗi thành mã HTTP nằm ở [`ApiErrors`](../web/http.md#apierrorsjava).

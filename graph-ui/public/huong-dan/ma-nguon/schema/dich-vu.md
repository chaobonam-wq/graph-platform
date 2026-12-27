# API, dịch vụ và bảng SQL

Thuộc module [`schema`](../schema.md).

Trang này có 18 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`EdgeLabelController.java`](#edgelabelcontrollerjava) | Controller | Khai báo loại cạnh của một đồ thị. |
| [`NamesRequest.java`](#namesrequestjava) | Record | Danh sách tên muốn hỏi. |
| [`PropertyIndexController.java`](#propertyindexcontrollerjava) | Controller | Xem và dựng lại chỉ mục. |
| [`PropertyKeyController.java`](#propertykeycontrollerjava) | Controller | Khai báo thuộc tính của một đồ thị. |
| [`SchemaScriptController.java`](#schemascriptcontrollerjava) | Controller | Schema dưới dạng câu lệnh và dưới dạng hình. |
| [`SchemaTemplateController.java`](#schematemplatecontrollerjava) | Controller | Các mẫu cấu trúc của một không gian. |
| [`SchemaViews.java`](#schemaviewsjava) | Lớp | Schema dưới dạng trả về cho giao diện. |
| [`VertexLabelController.java`](#vertexlabelcontrollerjava) | Controller | Khai báo loại đỉnh của một đồ thị. |
| [`SchemaCopyService.java`](#schemacopyservicejava) | Service | Chép nguyên schema, kể cả số hiệu: sang đồ thị khác, vào bản sao lưu, và từ bản sao lưu trở lại. |
| [`SchemaLifecycle.java`](#schemalifecyclejava) | Bean | Schema sinh ra và mất đi cùng đồ thị. |
| [`SchemaReader.java`](#schemareaderjava) | Bean | Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó. |
| [`SchemaService.java`](#schemaservicejava) | Service | Đọc và đổi schema của một đồ thị. |
| [`SchemaTemplateService.java`](#schematemplateservicejava) | Service | Giữ các mẫu cấu trúc. |
| [`SchemaCounterRepository.java`](#schemacounterrepositoryjava) | Repository | Bộ đếm để cấp số cho các loại và thuộc tính. |
| [`SchemaRow.java`](#schemarowjava) | Dòng của bảng SQL | Một khai báo như nó nằm trong SQL. |
| [`SchemaRowRepository.java`](#schemarowrepositoryjava) | Repository | Mỗi thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị là một dòng. |
| [`SchemaStorage.java`](#schemastoragejava) | Bean | Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON. |
| [`SchemaTemplateRepository.java`](#schematemplaterepositoryjava) | Repository | Các mẫu schema mà người dùng lưu lại để dùng cho đồ thị khác. |

## `EdgeLabelController.java`

*Controller, 86 dòng, `schema/web/EdgeLabelController.java`.*

Khai báo loại cạnh của một đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`SchemaService`](#schemaservicejava), [`SchemaForms.ChangeForm`](luat.md#schemaformsjava), [`SchemaForms.EdgeForm`](luat.md#schemaformsjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Schema`](kieu.md#schemajava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 27
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/edgelabels")
class EdgeLabelController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    EdgeLabelController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }
```

- **Dòng 27.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 28.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/schema/edgelabels"`.
- **Dòng 30.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 31.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 33.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 34.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `EdgeLabelController.edgeLabels`

- `type`: chỉ lấy loại thường, loại cha hoặc loại con; để trống là lấy hết

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/edgelabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.GraphReader
@GetMapping
Object edgeLabels(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String query,
        @RequestParam(name = "edgelabel_type", required = false) EdgeLabel.Type type,
        Paging paging) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    List<EdgeLabel> found = schema.edgeLabels().stream()
            .filter(label -> type == null || label.edgelabelType() == type)
            .toList();
    return Page.cut(Names.search(found, query, EdgeLabel::name), paging)
            .map(label -> SchemaViews.edgeLabel(schema, label));
}
```

- **Dòng 39.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 42.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 44.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 45.** [`@RequestParam`](../annotation.md#requestparam) trên `type`: Lấy từ phần sau dấu `?`, tên `edgelabel_type`, không bắt buộc.
- **Dòng 47.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.
- **Dòng 48.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`Schema.edgeLabels`](kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 49.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 50.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 51.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `EdgeLabelController.edgeLabel`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/edgelabels/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Allow.GraphReader
@GetMapping("/{name}")
Object edgeLabel(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    return SchemaViews.edgeLabel(schema, schema.edgeLabel(name));
}
```

- **Dòng 55.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 56.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `EdgeLabelController.addEdgeLabel`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/edgelabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 62
@Audit("Thêm loại cạnh")
@Allow.GraphKeeper
@PostMapping
void addEdgeLabel(@PathVariable String space, @PathVariable String graph, @RequestBody EdgeForm form) {
    schemas.addEdgeLabel(graphs.get(space, graph).id(), form);
}
```

- **Dòng 62.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm loại cạnh".
- **Dòng 63.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 64.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 65.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `EdgeLabelController.changeEdgeLabel`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/edgelabels/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 69
@Audit("Sửa loại cạnh")
@Allow.GraphKeeper
@PutMapping("/{name}")
void changeEdgeLabel(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String name,
        @RequestBody ChangeForm form) {
    schemas.changeEdgeLabel(graphs.get(space, graph).id(), name, form);
}
```

- **Dòng 69.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa loại cạnh".
- **Dòng 70.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 71.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `EdgeLabelController.removeEdgeLabels`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/edgelabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 80
@Audit("Xóa loại cạnh")
@Allow.GraphKeeper
@DeleteMapping
void removeEdgeLabels(@PathVariable String space, @PathVariable String graph, @RequestParam List<String> names) {
    schemas.removeEdgeLabels(graphs.get(space, graph).id(), names);
}
```

- **Dòng 80.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa loại cạnh".
- **Dòng 81.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 82.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới chính địa chỉ gốc của controller.
- **Dòng 83.** [`@RequestParam`](../annotation.md#requestparam) trên `names`: Lấy từ phần sau dấu `?`.

## `NamesRequest.java`

*Record, 6 dòng, `schema/web/NamesRequest.java`.*

Danh sách tên muốn hỏi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 6
record NamesRequest(List<String> names) {}
```

- **Dòng 6.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

## `PropertyIndexController.java`

*Controller, 52 dòng, `schema/web/PropertyIndexController.java`.*

Xem và dựng lại chỉ mục. Thêm, bỏ chỉ mục thì làm lúc sửa loại đỉnh, loại cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`SchemaService`](#schemaservicejava), [`Schema`](kieu.md#schemajava), [`SchemaViews.IndexView`](#schemaviewsjava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 22
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/propertyindexes")
class PropertyIndexController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    PropertyIndexController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }
```

- **Dòng 22.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 23.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/schema/propertyindexes"`.
- **Dòng 25.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị.
- **Dòng 26.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `PropertyIndexController.indexes`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertyindexes`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 33
@Allow.GraphReader
@GetMapping
Object indexes(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(name = "is_vertex_label") boolean ofVertices,
        @RequestParam(required = false) String query,
        Paging paging) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    List<IndexView> found = SchemaViews.indexes(schema, ofVertices);
    return Page.cut(Names.search(found, query, IndexView::searchedText), paging);
}
```

- **Dòng 33.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 34.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 36.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 38.** [`@RequestParam`](../annotation.md#requestparam) trên `ofVertices`: Lấy từ phần sau dấu `?`, tên `is_vertex_label`.
- **Dòng 39.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 41.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.
- **Dòng 43.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường. [`SchemaViews.IndexView.searchedText`](#schemaviewsindexviewsearchedtext): Gõ tên loại hay tên chỉ mục đều tìm ra.

### `PropertyIndexController.rebuildIndex`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertyindexes/{name}/rebuild`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 46
@Audit("Dựng lại chỉ mục")
@Allow.GraphKeeper
@PostMapping("/{name}/rebuild")
void rebuildIndex(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    schemas.rebuildIndex(graphs.get(space, graph).id(), name);
}
```

- **Dòng 46.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Dựng lại chỉ mục".
- **Dòng 47.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 48.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{name}/rebuild`, tính tiếp từ địa chỉ gốc của controller.

## `PropertyKeyController.java`

*Controller, 91 dòng, `schema/web/PropertyKeyController.java`.*

Khai báo thuộc tính của một đồ thị.

Bốn controller của cấu trúc (thuộc tính, loại đỉnh, loại cạnh, chỉ mục) đều rất mỏng: lấy đồ thị, gọi [`SchemaService.change`](#schemaservicechange) với một việc trên bản nháp, trả kết quả. Thấy một luật nằm ở đây là nằm nhầm chỗ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`SchemaService`](#schemaservicejava), [`SchemaForms.ChangePropertyForm`](luat.md#schemaformsjava), [`SchemaForms.PropertyForm`](luat.md#schemaformsjava), [`PropertyKey`](kieu.md#propertykeyjava), [`Schema`](kieu.md#schemajava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 27
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/propertykeys")
class PropertyKeyController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    PropertyKeyController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }
```

- **Dòng 27.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 28.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/schema/propertykeys"`.
- **Dòng 30.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị.
- **Dòng 31.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `PropertyKeyController.propertyKeys`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 38
@Allow.GraphReader
@GetMapping
Object propertyKeys(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String query,
        Paging paging) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    return Page.cut(Names.search(schema.properties(), query, PropertyKey::name), paging);
}
```

- **Dòng 38.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 39.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 41.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 43.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 45.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.
- **Dòng 46.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.

### `PropertyKeyController.addPropertyKey`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 49
@Audit("Thêm thuộc tính")
@Allow.GraphKeeper
@PostMapping
void addPropertyKey(@PathVariable String space, @PathVariable String graph, @RequestBody PropertyForm form) {
    schemas.addPropertyKey(graphs.get(space, graph).id(), form);
}
```

- **Dòng 49.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm thuộc tính".
- **Dòng 50.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 51.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 52.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `PropertyKeyController.changePropertyKey`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 56
@Audit("Sửa thuộc tính")
@Allow.GraphKeeper
@PutMapping("/{name}")
void changePropertyKey(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String name,
        @RequestBody ChangePropertyForm form) {
    schemas.changePropertyKey(graphs.get(space, graph).id(), name, form);
}
```

- **Dòng 56.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa thuộc tính".
- **Dòng 57.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 58.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `PropertyKeyController.clearPropertyKey`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys/{name}/values`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 67
@Audit("Xóa trắng thuộc tính")
@Allow.GraphKeeper
@DeleteMapping("/{name}/values")
void clearPropertyKey(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    schemas.clearPropertyKey(graphs.get(space, graph).id(), name);
}
```

- **Dòng 67.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa trắng thuộc tính".
- **Dòng 68.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 69.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{name}/values`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 71.** [`SchemaService.clearPropertyKey`](#schemaserviceclearpropertykey): Bỏ mọi giá trị của một thuộc tính OLAP, để chương trình tính toán ghi lại từ đầu.

### `PropertyKeyController.checkPropertyKeys`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys/check_using`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 74
@Audit("")
@Allow.GraphKeeper
@PostMapping("/check_using")
Object checkPropertyKeys(@PathVariable String space, @PathVariable String graph, @RequestBody NamesRequest form) {
    return schemas.usedPropertyKeys(graphs.get(space, graph), form.names());
}
```

- **Dòng 74.** [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 75.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 76.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/check_using`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 78.** [`SchemaService.usedPropertyKeys`](#schemaserviceusedpropertykeys): Với mỗi tên, cho biết thuộc tính đó có đang được loại nào dùng không.

### `PropertyKeyController.removePropertyKeys`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/propertykeys`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 81
@Audit("Xóa thuộc tính")
@Allow.GraphKeeper
@DeleteMapping
void removePropertyKeys(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam List<String> names,
        @RequestParam(name = "skip_using", defaultValue = "false") boolean skipUsed) {
    schemas.removePropertyKeys(graphs.get(space, graph).id(), names, skipUsed);
}
```

- **Dòng 81.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa thuộc tính".
- **Dòng 82.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 83.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới chính địa chỉ gốc của controller.
- **Dòng 87.** [`@RequestParam`](../annotation.md#requestparam) trên `names`: Lấy từ phần sau dấu `?`.
- **Dòng 88.** [`@RequestParam`](../annotation.md#requestparam) trên `skipUsed`: Lấy từ phần sau dấu `?`, tên `skip_using`, không gửi thì là `false`.

## `SchemaScriptController.java`

*Controller, 105 dòng, `schema/web/SchemaScriptController.java`.*

Schema dưới dạng câu lệnh và dưới dạng hình.

Một controller lại thực hiện [`GraphDetail`](../catalog/hop-dong.md#graphdetailjava): trang danh sách đồ thị cần hình thu nhỏ của schema, và lớp này đã biết vẽ hình đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Spring MVC: `MediaType` (kiểu nội dung như JSON).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`GraphDetail`](../catalog/hop-dong.md#graphdetailjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaService`](#schemaservicejava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Label`](kieu.md#labeljava), [`Property`](kieu.md#propertyjava), [`Schema`](kieu.md#schemajava), [`VertexLabel`](kieu.md#vertexlabeljava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 28
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema")
class SchemaScriptController implements GraphDetail {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    SchemaScriptController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }
```

- **Dòng 28.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 29.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/schema"`.
- **Dòng 30.** `implements`: [`GraphDetail`](../catalog/hop-dong.md#graphdetailjava) (Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách).
- **Dòng 31.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị.
- **Dòng 32.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `SchemaScriptController.script`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/groovy`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.GraphReader
@GetMapping("/groovy")
Object script(@PathVariable String space, @PathVariable String graph) {
    return Map.of("schema", schemas.script(graphs.get(space, graph)));
}
```

- **Dòng 39.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/groovy`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 41.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 42.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. [`SchemaService.script`](#schemaservicescript): Phần schema người hiện tại được biết, viết thành câu lệnh.

### `SchemaScriptController.export`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/groovy/export`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Allow.GraphReader
@GetMapping(value = "/groovy/export", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
String export(@PathVariable String space, @PathVariable String graph) {
    return schemas.script(graphs.get(space, graph));
}
```

- **Dòng 45.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 46.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/groovy/export;charset=UTF-8`, tính tiếp từ địa chỉ gốc của controller. `produces` nói trước kiểu nội dung sẽ trả về.

### `SchemaScriptController.run`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/groovy`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 51
@Audit("Chạy câu lệnh schema")
@Allow.GraphKeeper
@PostMapping("/groovy")
void run(@PathVariable String space, @PathVariable String graph, @RequestBody Map<String, String> form) {
    schemas.run(graphs.get(space, graph), form.get("schema-groovy"));
}
```

- **Dòng 51.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy câu lệnh schema".
- **Dòng 52.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 53.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/groovy`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 54.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 55.** [`SchemaService.run`](#schemaservicerun): Chạy câu lệnh schema.

### `SchemaScriptController.picture`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/graphview`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 58
@Allow.GraphReader
@GetMapping("/graphview")
Object picture(@PathVariable String space, @PathVariable String graph) {
    return picture(schemas.seen(graphs.get(space, graph)));
}
```

- **Dòng 58.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 59.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/graphview`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 61.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.

### `SchemaScriptController.describe`

*Làm theo lời hứa của [`GraphDetail.describe`](../catalog/hop-dong.md#graphdetailjava). Ai gọi: [`GraphController.view`](../catalog/dich-vu.md#graphcontrollerview-2).*

```java 64
@Override
public void describe(Graph graph, Map<String, Object> detail) {
    detail.put("schemaview", picture(schemas.seen(graph)));
}
```

- **Dòng 64.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SchemaScriptController.picture (2)`

*Ai gọi: [`SchemaScriptController.picture`](#schemascriptcontrollerpicture), [`SchemaScriptController.describe`](#schemascriptcontrollerdescribe).*

```java 69
private static Map<String, Object> picture(Schema schema) {
    return Map.of(
            "vertices",
            schema.vertexLabels().stream()
                    .map(SchemaScriptController::picture)
                    .toList(),
            "edges",
            schema.edgeLabels().stream()
                    .filter(label -> label.sourceLabel() != null)
                    .map(SchemaScriptController::picture)
                    .toList());
}
```

- **Dòng 72.** [`Schema.vertexLabels`](kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 73.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 76.** [`Schema.edgeLabels`](kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `SchemaScriptController.picture (3)`

*Ai gọi: [`SchemaScriptController.picture`](#schemascriptcontrollerpicture-2).*

```java 82
private static Map<String, Object> picture(Label label) {
    Map<String, Object> picture = new LinkedHashMap<>();
    switch (label) {
        case VertexLabel vertex -> {
            picture.put("id", vertex.name());
            picture.put("primary_keys", vertex.primaryKeys());
        }
        case EdgeLabel edge -> {
            picture.put("id", String.join("-", List.of(edge.sourceLabel(), edge.name(), edge.targetLabel())));
            picture.put("source", edge.sourceLabel());
            picture.put("target", edge.targetLabel());
            picture.put("sort_keys", edge.sortKeys());
        }
    }
    picture.put("label", label.name());
    picture.put(
            "properties",
            label.properties().stream()
                    .collect(
                            Collectors.toMap(Property::name, Property::dataType, (a, b) -> a, LinkedHashMap::new)));
    picture.put("~style", label.style());
    return picture;
}
```

- **Dòng 84.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 85.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 90.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 100.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc.
- **Dòng 101.** `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.

## `SchemaTemplateController.java`

*Controller, 68 dòng, `schema/web/SchemaTemplateController.java`.*

Các mẫu cấu trúc của một không gian.

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`SchemaTemplateService`](#schematemplateservicejava), [`SchemaTemplate`](luat.md#schematemplatejava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 24
@RestController
@RequestMapping(ApiPaths.SPACE + "/schematemplates")
class SchemaTemplateController {
    private final SchemaTemplateService templates;

    SchemaTemplateController(SchemaTemplateService templates) {
        this.templates = templates;
    }
```

- **Dòng 24.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 25.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACE + "/schematemplates"`.
- **Dòng 27.** `templates`: [`SchemaTemplateService`](#schematemplateservicejava). Giữ các mẫu cấu trúc.

### `SchemaTemplateController.TemplateForm`

```java 33
record TemplateForm(String name, String schema) {}
```

### `SchemaTemplateController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/schematemplates`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 35
@Allow.SpaceMember
@GetMapping
Object page(@PathVariable String space, @RequestParam(required = false) String query, Paging paging) {
    return Page.cut(Names.search(templates.list(space), query, SchemaTemplate::name), paging);
}
```

- **Dòng 35.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 36.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 37.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 38.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.

### `SchemaTemplateController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/schematemplates/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 41
@Allow.SpaceMember
@GetMapping("/{name}")
SchemaTemplate get(@PathVariable String space, @PathVariable String name) {
    return templates.get(space, name);
}
```

- **Dòng 41.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 42.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `SchemaTemplateController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/schematemplates`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 47
@Audit("Tạo mẫu cấu trúc")
@Allow.SpaceAdmin
@PostMapping
Object create(@PathVariable String space, @RequestBody TemplateForm form) {
    about(form.name());
    return templates.create(space, form.name(), form.schema());
}
```

- **Dòng 47.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo mẫu cấu trúc".
- **Dòng 48.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 49.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 50.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `SchemaTemplateController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/schematemplates/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit("Sửa mẫu cấu trúc")
@Allow.SpaceAdmin
@PutMapping("/{name}")
Object update(@PathVariable String space, @PathVariable String name, @RequestBody TemplateForm form) {
    return templates.update(space, name, form.schema());
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa mẫu cấu trúc".
- **Dòng 56.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `SchemaTemplateController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/schematemplates/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 62
@Audit("Xóa mẫu cấu trúc")
@Allow.SpaceAdmin
@DeleteMapping("/{name}")
void delete(@PathVariable String space, @PathVariable String name) {
    templates.delete(space, name);
}
```

- **Dòng 62.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa mẫu cấu trúc".
- **Dòng 63.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 64.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

## `SchemaViews.java`

*Lớp, 60 dòng, `schema/web/SchemaViews.java`.*

Schema dưới dạng trả về cho giao diện. Chỉ mục đang bị dọn thì với người dùng coi như đã mất.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Schema`](kieu.md#schemajava), [`Status`](kieu.md#statusjava).

### Khai báo

```java 13
final class SchemaViews {
    private SchemaViews() {}
```

### `SchemaViews.EdgeLabelView`

- `children`: tên các loại con, chỉ có khi đây là loại cha

```java 17
record EdgeLabelView(@JsonUnwrapped EdgeLabel label, List<String> children) {}
```

- **Dòng 17.** [`@JsonUnwrapped`](../annotation.md#jsonunwrapped) Các trường bên trong được trải ra cùng tầng, không lồng thêm một lớp.

### `SchemaViews.IndexView`

- `owner`: tên loại có chỉ mục này
- `ownerType`: `VERTEX_LABEL` hoặc `EDGE_LABEL`

```java 23
record IndexView(
        String owner, String ownerType, @JsonUnwrapped Index index) {
```

- **Dòng 24.** [`@JsonUnwrapped`](../annotation.md#jsonunwrapped) Các trường bên trong được trải ra cùng tầng, không lồng thêm một lớp.

### `SchemaViews.IndexView.searchedText`

Gõ tên loại hay tên chỉ mục đều tìm ra.

*Ai gọi: [`PropertyIndexController.indexes`](#propertyindexcontrollerindexes).*

```java 26
String searchedText() {
    return owner + " " + index.name();
}
```

### `SchemaViews.withoutDeletedIndexes`

*Ai gọi: [`SchemaViews.edgeLabel`](#schemaviewsedgelabel), [`VertexLabelController.vertexLabels`](#vertexlabelcontrollervertexlabels), [`VertexLabelController.vertexLabel`](#vertexlabelcontrollervertexlabel).*

```java 31
static Label withoutDeletedIndexes(Label label) {
    return label.with(aliveIndexes(label));
}
```

### `SchemaViews.edgeLabel`

*Ai gọi: [`EdgeLabelController.edgeLabels`](#edgelabelcontrolleredgelabels), [`EdgeLabelController.edgeLabel`](#edgelabelcontrolleredgelabel).*

```java 35
static EdgeLabelView edgeLabel(Schema schema, EdgeLabel label) {
    List<String> children = List.of();
    if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
        children = schema.family(label).stream().map(EdgeLabel::name).toList();
    }
    return new EdgeLabelView((EdgeLabel) withoutDeletedIndexes(label), children);
}
```

- **Dòng 38.** [`Schema.family`](kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `SchemaViews.indexes`

*Ai gọi: [`PropertyIndexController.indexes`](#propertyindexcontrollerindexes).*

```java 43
static List<IndexView> indexes(Schema schema, boolean ofVertices) {
    String ownerType = ofVertices ? "VERTEX_LABEL" : "EDGE_LABEL";
    List<? extends Label> labels = ofVertices ? schema.vertexLabels() : schema.edgeLabels();
    List<IndexView> views = new ArrayList<>();
    for (Label label : labels) {
        for (Index index : aliveIndexes(label)) {
            views.add(new IndexView(label.name(), ownerType, index));
        }
    }
    return views;
}
```

- **Dòng 44.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 45.** [`Schema.vertexLabels`](kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa. [`Schema.edgeLabels`](kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 47.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `SchemaViews.aliveIndexes`

*Ai gọi: [`SchemaViews.withoutDeletedIndexes`](#schemaviewswithoutdeletedindexes), [`SchemaViews.indexes`](#schemaviewsindexes).*

```java 55
private static List<Index> aliveIndexes(Label label) {
    return label.propertyIndexes().stream()
            .filter(index -> index.status() != Status.DELETING)
            .toList();
}
```

## `VertexLabelController.java`

*Controller, 104 dòng, `schema/web/VertexLabelController.java`.*

Khai báo loại đỉnh của một đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`SchemaService`](#schemaservicejava), [`SchemaForms.ChangeForm`](luat.md#schemaformsjava), [`SchemaForms.VertexForm`](luat.md#schemaformsjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Schema`](kieu.md#schemajava), [`VertexLabel`](kieu.md#vertexlabeljava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 28
@RestController
@RequestMapping(ApiPaths.GRAPH + "/schema/vertexlabels")
class VertexLabelController {
    private final SchemaService schemas;
    private final GraphCatalog graphs;

    VertexLabelController(SchemaService schemas, GraphCatalog graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }
```

- **Dòng 28.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 29.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/schema/vertexlabels"`.
- **Dòng 31.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị.
- **Dòng 32.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `VertexLabelController.vertexLabels`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 39
@Allow.GraphReader
@GetMapping
Object vertexLabels(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String query,
        Paging paging) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    return Page.cut(Names.search(schema.vertexLabels(), query, VertexLabel::name), paging)
            .map(SchemaViews::withoutDeletedIndexes);
}
```

- **Dòng 39.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 40.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 42.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 44.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 46.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.
- **Dòng 47.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ. [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường. [`Schema.vertexLabels`](kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.

### `VertexLabelController.vertexLabel`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 51
@Allow.GraphReader
@GetMapping("/{name}")
Object vertexLabel(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    return SchemaViews.withoutDeletedIndexes(schema.vertexLabel(name));
}
```

- **Dòng 51.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 52.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `VertexLabelController.linkedEdgeLabels`

Tên các loại cạnh nối được vào loại đỉnh này.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels/{name}/link`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 59
@Allow.GraphReader
@GetMapping("/{name}/link")
Object linkedEdgeLabels(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    Schema schema = schemas.seen(graphs.get(space, graph));
    return schema.edgeLabels().stream()
            .filter(edge -> name.equals(edge.sourceLabel()) || name.equals(edge.targetLabel()))
            .map(EdgeLabel::name)
            .toList();
}
```

- **Dòng 59.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 60.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{name}/link`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 63.** [`Schema.edgeLabels`](kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `VertexLabelController.addVertexLabel`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 69
@Audit("Thêm loại đỉnh")
@Allow.GraphKeeper
@PostMapping
void addVertexLabel(@PathVariable String space, @PathVariable String graph, @RequestBody VertexForm form) {
    schemas.addVertexLabel(graphs.get(space, graph).id(), form);
}
```

- **Dòng 69.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Thêm loại đỉnh".
- **Dòng 70.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 71.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 72.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `VertexLabelController.changeVertexLabel`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 76
@Audit("Sửa loại đỉnh")
@Allow.GraphKeeper
@PutMapping("/{name}")
void changeVertexLabel(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String name,
        @RequestBody ChangeForm form) {
    schemas.changeVertexLabel(graphs.get(space, graph).id(), name, form);
}
```

- **Dòng 76.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa loại đỉnh".
- **Dòng 77.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 78.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `VertexLabelController.checkVertexLabels`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels/check_using`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 87
@Audit("")
@Allow.GraphKeeper
@PostMapping("/check_using")
Object checkVertexLabels(@PathVariable String space, @PathVariable String graph, @RequestBody NamesRequest form) {
    return schemas.usedVertexLabels(graphs.get(space, graph), form.names());
}
```

- **Dòng 87.** [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 88.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 89.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/check_using`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 91.** [`SchemaService.usedVertexLabels`](#schemaserviceusedvertexlabels): Với mỗi tên, cho biết loại đỉnh đó có đang được loại cạnh nào nối vào không.

### `VertexLabelController.removeVertexLabels`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/schema/vertexlabels`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 94
@Audit("Xóa loại đỉnh")
@Allow.GraphKeeper
@DeleteMapping
void removeVertexLabels(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam List<String> names,
        @RequestParam(name = "skip_using", defaultValue = "false") boolean skipUsed) {
    schemas.removeVertexLabels(graphs.get(space, graph).id(), names, skipUsed);
}
```

- **Dòng 94.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa loại đỉnh".
- **Dòng 95.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 96.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới chính địa chỉ gốc của controller.
- **Dòng 100.** [`@RequestParam`](../annotation.md#requestparam) trên `names`: Lấy từ phần sau dấu `?`.
- **Dòng 101.** [`@RequestParam`](../annotation.md#requestparam) trên `skipUsed`: Lấy từ phần sau dấu `?`, tên `skip_using`, không gửi thì là `false`.

## `SchemaCopyService.java`

*Service, 64 dòng, `schema/application/SchemaCopyService.java`.*

Chép nguyên schema, kể cả số hiệu: sang đồ thị khác, vào bản sao lưu, và từ bản sao lưu trở lại.

**Dùng của dự án:** [`GraphCloned`](../catalog/hop-dong.md#graphclonedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaCopies`](hop-dong.md#schemacopiesjava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Schema`](kieu.md#schemajava), [`Status`](kieu.md#statusjava), [`SchemaStorage`](#schemastoragejava), [`SchemaStorage.Stored`](#schemastoragejava).

### Khai báo

```java 19
@Service
class SchemaCopyService implements SchemaCopies {
    private final SchemaStorage storage;

    SchemaCopyService(SchemaStorage storage) {
        this.storage = storage;
    }
```

- **Dòng 19.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 20.** `implements`: [`SchemaCopies`](hop-dong.md#schemacopiesjava) (Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục).
- **Dòng 21.** `storage`: [`SchemaStorage`](#schemastoragejava). Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON.

### `SchemaCopyService.export`

*Làm theo lời hứa của [`SchemaCopies.export`](hop-dong.md#schemacopiesjava). Ai gọi: [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture). Kiểm thử gọi thẳng: `SchemaJobsTest`.*

```java 27
@Override
public String export(Graph graph) {
    return SchemaStorage.write(loadSettled(graph));
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 29.** [`SchemaStorage.write`](#schemastoragewrite): Viết thành chữ để cất vào bản sao lưu, gồm cả các số hiệu vì đỉnh và cạnh trong kho ghi theo số hiệu. [`SchemaCopyService.loadSettled`](#schemacopyserviceloadsettled): Schema của đồ thị, với điều kiện không có chỉ mục hay loại nào đang dựng, đang dọn dở.

### `SchemaCopyService.restore`

*Làm theo lời hứa của [`SchemaCopies.restore`](hop-dong.md#schemacopiesjava). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace). Kiểm thử gọi thẳng: `SchemaJobsTest`.*

```java 32
@Transactional
@Override
public void restore(Graph graph, String exported) {
    Stored copy = SchemaStorage.read(exported);
    // Đọc thử trước, để bản hỏng không kịp thay bản đang dùng.
    copy.toSchema(graph.version());
    storage.replaceAll(graph.id(), copy);
}
```

- **Dòng 32.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 38.** [`SchemaStorage.replaceAll`](#schemastoragereplaceall): Thay toàn bộ schema của một đồ thị đang có.

### `SchemaCopyService.onGraphCloned`

*Ai gọi: Spring, khi có sự kiện.*

```java 41
@EventListener
void onGraphCloned(GraphCloned event) {
    storage.insertCopy(event.copy().id(), loadSettled(event.source()));
}
```

- **Dòng 41.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphCloned`, ngay trong giao dịch của bên phát.
- **Dòng 43.** [`SchemaStorage.insertCopy`](#schemastorageinsertcopy): Chép `source` sang một đồ thị vừa tạo, giữ nguyên các số hiệu.

### `SchemaCopyService.loadSettled`

Schema của đồ thị, với điều kiện không có chỉ mục hay loại nào đang dựng, đang dọn dở.

*Ai gọi: [`SchemaCopyService.export`](#schemacopyserviceexport), [`SchemaCopyService.onGraphCloned`](#schemacopyserviceongraphcloned).*

```java 47
private Stored loadSettled(Graph graph) {
    Stored stored = storage.load(graph.id());
    Schema schema = stored.toSchema(graph.version());
    if (schema.everyLabel().stream().anyMatch(SchemaCopyService::isBusy)) {
        throw conflict("Đồ thị đang dựng hoặc dọn chỉ mục, hãy đợi xong rồi làm lại");
    }
    return stored;
}
```

- **Dòng 50.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. [`Schema.everyLabel`](kieu.md#schemaeverylabel): Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa.

### `SchemaCopyService.isBusy`

*Ai gọi: [`SchemaCopyService.loadSettled`](#schemacopyserviceloadsettled).*

```java 56
private static boolean isBusy(Label label) {
    return label.status() == Status.DELETING
            || label.propertyIndexes().stream().anyMatch(SchemaCopyService::isBusy);
}
```

- **Dòng 57.** `Status.DELETING`: Chưa xóa khỏi schema. Phải giữ khai báo tới khi dọn xong đỉnh, vì muốn đọc được đỉnh cũ để dọn thì phải còn khai báo của nó.

### `SchemaCopyService.isBusy (2)`

*Ai gọi: [`SchemaCopyService.isBusy`](#schemacopyserviceisbusy).*

```java 61
private static boolean isBusy(Index index) {
    return index.status() == Status.CREATING || index.status() == Status.DELETING;
}
```

## `SchemaLifecycle.java`

*Bean, 55 dòng, `schema/application/SchemaLifecycle.java`.*

Schema sinh ra và mất đi cùng đồ thị. Các hàm ở đây do miền `catalog` gọi tới qua sự kiện, chạy ngay trong giao dịch đang tạo hoặc xóa đồ thị: một bên hỏng thì cả hai cùng quay lại.

**Dùng của dự án:** [`GraphCleared`](../catalog/hop-dong.md#graphclearedjava), [`GraphCreated`](../catalog/hop-dong.md#graphcreatedjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`SpaceDeleted`](../catalog/hop-dong.md#spacedeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaStorage`](#schemastoragejava).

### Khai báo

```java 16
@Component
class SchemaLifecycle {
    private final SchemaService schemas;
    private final SchemaTemplateService templates;
    private final SchemaReader reader;
    private final SchemaStorage storage;

    SchemaLifecycle(
            SchemaService schemas, SchemaTemplateService templates, SchemaReader reader, SchemaStorage storage) {
        this.schemas = schemas;
        this.templates = templates;
        this.reader = reader;
        this.storage = storage;
    }
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `schemas`: [`SchemaService`](#schemaservicejava). Đọc và đổi schema của một đồ thị.
- **Dòng 19.** `templates`: [`SchemaTemplateService`](#schematemplateservicejava). Giữ các mẫu cấu trúc.
- **Dòng 20.** `reader`: [`SchemaReader`](#schemareaderjava). Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó.
- **Dòng 21.** `storage`: [`SchemaStorage`](#schemastoragejava). Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON.

### `SchemaLifecycle.onGraphCreated`

*Ai gọi: Spring, khi có sự kiện.*

```java 31
@EventListener
void onGraphCreated(GraphCreated event) {
    Graph graph = event.graph();
    storage.create(graph.id());
    if (event.template() != null) {
        schemas.run(graph, templates.get(graph.space(), event.template()).script());
    }
}
```

- **Dòng 31.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphCreated`, ngay trong giao dịch của bên phát.
- **Dòng 34.** [`SchemaStorage.create`](#schemastoragecreate): Đồ thị mới: chưa khai báo gì, chưa cấp số hiệu nào.
- **Dòng 36.** [`SchemaService.run`](#schemaservicerun): Chạy câu lệnh schema.

### `SchemaLifecycle.onGraphCleared`

*Ai gọi: Spring, khi có sự kiện.*

```java 40
@EventListener
void onGraphCleared(GraphCleared event) {
    storage.clear(event.graph().id());
}
```

- **Dòng 40.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphCleared`, ngay trong giao dịch của bên phát.
- **Dòng 42.** [`SchemaStorage.clear`](#schemastorageclear): Bộ đếm số hiệu được giữ nguyên, để số hiệu cũ không bao giờ quay lại.

### `SchemaLifecycle.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 45
@EventListener
void onGraphDeleted(GraphDeleted event) {
    storage.delete(event.graph().id());
    reader.forget(event.graph().id());
}
```

- **Dòng 45.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `SchemaLifecycle.onSpaceDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 51
@EventListener
void onSpaceDeleted(SpaceDeleted event) {
    templates.deleteBySpace(event.space());
}
```

- **Dòng 51.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `SpaceDeleted`, ngay trong giao dịch của bên phát.

## `SchemaReader.java`

*Bean, 61 dòng, `schema/application/SchemaReader.java`.*

Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn).
- Giao dịch SQL: `TransactionSynchronizationManager` (đăng ký việc đó với giao dịch đang mở).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Schema`](kieu.md#schemajava), [`SchemaStorage`](#schemastoragejava).

### Khai báo

```java 15
@Component
class SchemaReader {
    private final SchemaStorage storage;
    private final GraphCatalog graphs;
    /** Bản đã đọc của từng đồ thị. Mỗi bản biết phiên bản của mình nên không cần báo cho nhau khi schema đổi. */
    private final Map<Long, Schema> cache = new ConcurrentHashMap<>();

    SchemaReader(SchemaStorage storage, GraphCatalog graphs) {
        this.storage = storage;
        this.graphs = graphs;
    }
```

- **Dòng 15.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 17.** `storage`: [`SchemaStorage`](#schemastoragejava). Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON.
- **Dòng 18.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 20.** `private final Map<Long, Schema> cache`: Nhớ schema trong bộ nhớ, khóa là số hiệu đồ thị. `ConcurrentHashMap` vì nhiều luồng cùng đụng vào.

### `SchemaReader.read`

Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.

*Ai gọi: [`SchemaService.of`](#schemaserviceof).*

```java 28
Schema read(Graph graph) {
    Schema known = cache.get(graph.id());
    if (known != null && known.version() >= graph.version()) {
        return known;
    }
    Schema schema = readFromSql(graph);
    // Đang trong giao dịch thì có thể đang thấy những thay đổi chưa chắc được lưu, nên không nhớ lại.
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
        cache.put(graph.id(), schema);
    }
    return schema;
}
```

- **Dòng 30.** `if (known != null && known.version() >= graph.version()) {`: Trường hợp thường gặp: bản đang nhớ còn mới. Không khóa, không SQL.
- **Dòng 33.** [`SchemaReader.readFromSql`](#schemareaderreadfromsql): Có người đổi đúng lúc đang đọc thì đọc lại, để phiên bản và nội dung luôn đi cùng nhau.
- **Dòng 35.** Đang trong giao dịch thì thấy cả thay đổi chưa chốt của chính mình. Nhớ lại rồi giao dịch bị hủy là mọi người dùng một schema không có thật.

### `SchemaReader.readFromSql`

Có người đổi đúng lúc đang đọc thì đọc lại, để phiên bản và nội dung luôn đi cùng nhau.

*Ai gọi: [`SchemaReader.read`](#schemareaderread).*

```java 42
private Schema readFromSql(Graph graph) {
    while (true) {
        long version = currentVersion(graph);
        Schema schema = storage.loadSchema(graph.id(), version);
        if (currentVersion(graph) == version) {
            return schema;
        }
    }
}
```

- **Dòng 45.** [`SchemaStorage.loadSchema`](#schemastorageloadschema): Chỉ đọc các khai báo, không đọc bộ đếm.
- **Dòng 46.** `if (currentVersion(graph) == version) {`: Đọc phiên bản, đọc các dòng, rồi đọc phiên bản lần nữa. Khác nhau nghĩa là có người đổi đúng lúc đang đọc, bản vừa đọc có thể nửa cũ nửa mới, nên đọc lại. Tên cách này: *optimistic read*.

### `SchemaReader.currentVersion`

*Ai gọi: [`SchemaReader.readFromSql`](#schemareaderreadfromsql).*

```java 52
private long currentVersion(Graph graph) {
    return graphs.find(graph.id())
            .orElseThrow(() -> missing("Đồ thị '%s' vừa bị xóa", graph.name()))
            .version();
}
```

- **Dòng 53.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 54.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `SchemaReader.forget`

*Ai gọi: [`SchemaLifecycle.onGraphDeleted`](#schemalifecycleongraphdeleted).*

```java 58
void forget(long graphId) {
    cache.remove(graphId);
}
```

## `SchemaService.java`

*Service, 204 dòng, `schema/application/SchemaService.java`.*

Đọc và đổi schema của một đồ thị. Mỗi việc đổi là một hàm có tên riêng ở đây, và mọi hàm ấy đều đi qua `change`: khóa đồ thị, đọc schema ra bản nháp, sửa bản nháp, lưu phần đã khác, báo cho miền khác. Được đổi gì, không được đổi gì thì xem `SchemaDraft`.

Lớp này không chứa luật nào. Nó lo ba việc mà [`SchemaDraft`](luat.md#schemadraftjava) không được biết tới: SQL, khóa, và báo tin. Tên của vai này là *Application Service*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).

**Dùng của dự án:** [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphVersion`](../catalog/hop-dong.md#graphversionjava), [`SchemaCatalog`](hop-dong.md#schemacatalogjava), [`SchemaDraft`](luat.md#schemadraftjava), [`SchemaForms.ChangeForm`](luat.md#schemaformsjava), [`SchemaForms.ChangePropertyForm`](luat.md#schemaformsjava), [`SchemaForms.EdgeForm`](luat.md#schemaformsjava), [`SchemaForms.PropertyForm`](luat.md#schemaformsjava), [`SchemaForms.VertexForm`](luat.md#schemaformsjava), [`Label`](kieu.md#labeljava), [`Schema`](kieu.md#schemajava), [`SchemaStorage`](#schemastoragejava), [`SchemaStorage.Stored`](#schemastoragejava), [`SchemaScript`](kich-ban.md#schemascriptjava), [`SchemaScriptWriter`](kich-ban.md#schemascriptwriterjava).

### Khai báo

```java 32
@Service
public class SchemaService implements SchemaCatalog {
    private final SchemaReader reader;
    private final SchemaStorage storage;
    private final GraphVersion versions;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    SchemaService(
            SchemaReader reader,
            SchemaStorage storage,
            GraphVersion versions,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.reader = reader;
        this.storage = storage;
        this.versions = versions;
        this.permissions = permissions;
        this.events = events;
    }

    // ---- Đọc ----
```

- **Dòng 32.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 33.** `implements`: [`SchemaCatalog`](hop-dong.md#schemacatalogjava) (Schema của từng đồ thị).
- **Dòng 34.** `reader`: [`SchemaReader`](#schemareaderjava). Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó.
- **Dòng 35.** `storage`: [`SchemaStorage`](#schemastoragejava). Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON.
- **Dòng 36.** `versions`: [`GraphVersion`](../catalog/hop-dong.md#graphversionjava). Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị.
- **Dòng 37.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 38.** `events`: phát sự kiện cho ai đang nghe.

### `SchemaService.seen`

*Làm theo lời hứa của [`SchemaCatalog.seen`](hop-dong.md#schemacatalogjava). Ai gọi: [`SchemaService.script`](#schemaservicescript), [`EdgeLabelController.edgeLabels`](#edgelabelcontrolleredgelabels), [`EdgeLabelController.edgeLabel`](#edgelabelcontrolleredgelabel), [`PropertyIndexController.indexes`](#propertyindexcontrollerindexes), [`PropertyKeyController.propertyKeys`](#propertykeycontrollerpropertykeys), [`SchemaScriptController.picture`](#schemascriptcontrollerpicture) và 18 chỗ khác.*

```java 55
@Override
public Schema seen(Graph graph) {
    return of(graph).only(permissions.on(graph.space(), graph.name()));
}
```

- **Dòng 55.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 57.** [`Schema.only`](kieu.md#schemaonly): Phần schema mà người có quyền này được biết. [`SchemaService.of`](#schemaserviceof): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.

### `SchemaService.of`

Đọc kỹ hàm này, nó là mẫu của kỹ thuật **bộ nhớ đệm tự biết mình cũ**.

*Làm theo lời hứa của [`SchemaCatalog.of`](hop-dong.md#schemacatalogjava). Ai gọi: [`SchemaService.seen`](#schemaserviceseen), [`SchemaService.usedPropertyKeys`](#schemaserviceusedpropertykeys), [`SchemaService.usedVertexLabels`](#schemaserviceusedvertexlabels), [`SchemaService.check`](#schemaservicecheck), [`ProposalWriter.reserve`](../ai/rut-trich.md#proposalwriterreserve), [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall) và 9 chỗ khác. Kiểm thử gọi thẳng: `ExtractTest`, `Fixture`, `RelationalImportTest`, `DatabaseImportApiTest` và 2 lớp khác.*

```java 60
@Override
public Schema of(Graph graph) {
    return reader.read(graph);
}
```

- **Dòng 62.** [`SchemaReader.read`](#schemareaderread): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.

### `SchemaService.script`

Phần schema người hiện tại được biết, viết thành câu lệnh.

*Ai gọi: [`SchemaScriptController.script`](#schemascriptcontrollerscript), [`SchemaScriptController.export`](#schemascriptcontrollerexport).*

```java 66
public String script(Graph graph) {
    return SchemaScriptWriter.write(seen(graph));
}
```

- **Dòng 67.** [`SchemaService.seen`](#schemaserviceseen): Phần schema người hiện tại được biết.

### `SchemaService.usedPropertyKeys`

Với mỗi tên, cho biết thuộc tính đó có đang được loại nào dùng không.

*Ai gọi: [`PropertyKeyController.checkPropertyKeys`](#propertykeycontrollercheckpropertykeys).*

```java 71
public Map<String, Boolean> usedPropertyKeys(Graph graph, List<String> names) {
    SchemaDraft draft = new SchemaDraft(graph, of(graph), null);
    Map<String, Boolean> used = new LinkedHashMap<>();
    for (String name : names) {
        used.put(name, draft.isPropertyKeyUsed(name));
    }
    return used;
}
```

- **Dòng 75.** [`SchemaDraft.isPropertyKeyUsed`](luat.md#schemadraftispropertykeyused): Có loại nào đang dùng thuộc tính này không, kể cả loại đang được dọn.

### `SchemaService.usedVertexLabels`

Với mỗi tên, cho biết loại đỉnh đó có đang được loại cạnh nào nối vào không.

*Ai gọi: [`VertexLabelController.checkVertexLabels`](#vertexlabelcontrollercheckvertexlabels).*

```java 81
public Map<String, Boolean> usedVertexLabels(Graph graph, List<String> names) {
    SchemaDraft draft = new SchemaDraft(graph, of(graph), null);
    Map<String, Boolean> used = new LinkedHashMap<>();
    for (String name : names) {
        used.put(name, draft.isVertexLabelUsed(name));
    }
    return used;
}
```

- **Dòng 85.** [`SchemaDraft.isVertexLabelUsed`](luat.md#schemadraftisvertexlabelused): Có loại cạnh nào đang nối vào loại đỉnh này không.

### `SchemaService.addPropertyKey`

*Ai gọi: [`PropertyKeyController.addPropertyKey`](#propertykeycontrolleraddpropertykey).*

```java 92
@Transactional
public void addPropertyKey(long graphId, PropertyForm form) {
    change(graphId, draft -> draft.addPropertyKey(form));
}
```

- **Dòng 92.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 94.** [`SchemaService.change`](#schemaservicechange): Một lần đổi schema: được hết hoặc không được gì.

### `SchemaService.changePropertyKey`

*Ai gọi: [`PropertyKeyController.changePropertyKey`](#propertykeycontrollerchangepropertykey). Kiểm thử gọi thẳng: `MergeTest`.*

```java 97
@Transactional
public void changePropertyKey(long graphId, String name, ChangePropertyForm form) {
    change(graphId, draft -> draft.changePropertyKey(name, form));
}
```

- **Dòng 97.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.clearPropertyKey`

Bỏ mọi giá trị của một thuộc tính OLAP, để chương trình tính toán ghi lại từ đầu. Khai báo thì vẫn còn.

*Ai gọi: [`PropertyKeyController.clearPropertyKey`](#propertykeycontrollerclearpropertykey). Kiểm thử gọi thẳng: `OlapTest`.*

```java 103
@Transactional
public void clearPropertyKey(long graphId, String name) {
    change(graphId, draft -> draft.clearPropertyKey(name));
}
```

- **Dòng 103.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 105.** [`SchemaDraft.clearPropertyKey`](luat.md#schemadraftclearpropertykey): Bỏ mọi giá trị đã ghi của một thuộc tính OLAP.

### `SchemaService.removePropertyKeys`

- `skipUsed`: thuộc tính đang có loại dùng thì bỏ qua thay vì báo lỗi

*Ai gọi: [`PropertyKeyController.removePropertyKeys`](#propertykeycontrollerremovepropertykeys). Kiểm thử gọi thẳng: `OlapTest`.*

```java 109
@Transactional
public void removePropertyKeys(long graphId, List<String> names, boolean skipUsed) {
    change(graphId, draft -> draft.removePropertyKeys(names, skipUsed));
}
```

- **Dòng 109.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.addVertexLabel`

*Ai gọi: [`VertexLabelController.addVertexLabel`](#vertexlabelcontrolleraddvertexlabel).*

```java 116
@Transactional
public void addVertexLabel(long graphId, VertexForm form) {
    change(graphId, draft -> draft.addVertexLabel(form));
}
```

- **Dòng 116.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.changeVertexLabel`

*Ai gọi: [`VertexLabelController.changeVertexLabel`](#vertexlabelcontrollerchangevertexlabel). Kiểm thử gọi thẳng: `AnswerTest`, `ExtractTest`.*

```java 121
@Transactional
public void changeVertexLabel(long graphId, String name, ChangeForm form) {
    change(graphId, draft -> draft.changeVertexLabel(name, form));
}
```

- **Dòng 121.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.removeVertexLabels`

- `skipUsed`: loại đỉnh đang có loại cạnh nối vào thì bỏ qua thay vì báo lỗi

*Ai gọi: [`VertexLabelController.removeVertexLabels`](#vertexlabelcontrollerremovevertexlabels).*

```java 127
@Transactional
public void removeVertexLabels(long graphId, List<String> names, boolean skipUsed) {
    change(graphId, draft -> draft.removeVertexLabels(names, skipUsed));
}
```

- **Dòng 127.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.addEdgeLabel`

*Ai gọi: [`EdgeLabelController.addEdgeLabel`](#edgelabelcontrolleraddedgelabel).*

```java 134
@Transactional
public void addEdgeLabel(long graphId, EdgeForm form) {
    change(graphId, draft -> draft.addEdgeLabel(form));
}
```

- **Dòng 134.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.changeEdgeLabel`

*Ai gọi: [`EdgeLabelController.changeEdgeLabel`](#edgelabelcontrollerchangeedgelabel).*

```java 139
@Transactional
public void changeEdgeLabel(long graphId, String name, ChangeForm form) {
    change(graphId, draft -> draft.changeEdgeLabel(name, form));
}
```

- **Dòng 139.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.removeEdgeLabels`

*Ai gọi: [`EdgeLabelController.removeEdgeLabels`](#edgelabelcontrollerremoveedgelabels).*

```java 144
@Transactional
public void removeEdgeLabels(long graphId, List<String> names) {
    change(graphId, draft -> draft.removeEdgeLabels(names));
}
```

- **Dòng 144.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 146.** [`SchemaDraft.removeEdgeLabels`](luat.md#schemadraftremoveedgelabels): Xóa cả cha lẫn con trong một lần thì con đi trước, vì loại cha còn con thì không xóa được.

### `SchemaService.labelCleaned`

Đỉnh hoặc cạnh của một loại bị xóa đã được dọn hết, nên bỏ hẳn loại đó.

*Làm theo lời hứa của [`SchemaCatalog.labelCleaned`](hop-dong.md#schemacatalogjava). Ai gọi: [`LabelCleanupJob.run`](../graphdata/bao-tri.md#labelcleanupjobrun).*

```java 150
@Transactional
@Override
public void labelCleaned(long graphId, Label label) {
    change(graphId, draft -> draft.dropLabel(label));
}
```

- **Dòng 150.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 153.** [`SchemaDraft.dropLabel`](luat.md#schemadraftdroplabel): Bỏ hẳn một loại đã dọn xong.

### `SchemaService.rebuildIndex`

*Ai gọi: [`PropertyIndexController.rebuildIndex`](#propertyindexcontrollerrebuildindex).*

```java 158
@Transactional
public void rebuildIndex(long graphId, String name) {
    change(graphId, draft -> draft.rebuildIndex(name));
}
```

- **Dòng 158.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaService.indexBuilt`

*Làm theo lời hứa của [`SchemaCatalog.indexBuilt`](hop-dong.md#schemacatalogjava). Ai gọi: [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`IndexBuildJob.failed`](../graphdata/bao-tri.md#indexbuildjobfailed).*

```java 163
@Transactional
@Override
public void indexBuilt(long graphId, long indexId, boolean success) {
    change(graphId, draft -> draft.finishIndexBuild(indexId, success));
}
```

- **Dòng 163.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 166.** [`SchemaDraft.finishIndexBuild`](luat.md#schemadraftfinishindexbuild): Ghi nhận việc dựng chỉ mục đã xong hoặc đã hỏng.

### `SchemaService.indexCleaned`

*Làm theo lời hứa của [`SchemaCatalog.indexCleaned`](hop-dong.md#schemacatalogjava). Ai gọi: [`IndexCleanupJob.run`](../graphdata/bao-tri.md#indexcleanupjobrun).*

```java 169
@Transactional
@Override
public void indexCleaned(long graphId, long indexId) {
    change(graphId, draft -> draft.dropIndex(indexId));
}
```

- **Dòng 169.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 172.** [`SchemaDraft.dropIndex`](luat.md#schemadraftdropindex): Bỏ hẳn một chỉ mục đã dọn xong.

### `SchemaService.run`

*Làm theo lời hứa của [`SchemaCatalog.run`](hop-dong.md#schemacatalogjava). Ai gọi: [`SchemaLifecycle.onGraphCreated`](#schemalifecycleongraphcreated), [`SchemaScriptController.run`](#schemascriptcontrollerrun), [`GraphBuilder.build`](../ingest/tu-bang.md#graphbuilderbuild), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload). Kiểm thử gọi thẳng: `AnswerTest`, `ExtractTest`, `Fixture`, `SchemaJobsTest` và 22 lớp khác.*

```java 177
@Transactional
@Override
public void run(Graph graph, String script) {
    change(graph.id(), draft -> SchemaScript.run(script, draft));
}
```

- **Dòng 177.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 180.** [`SchemaScript.run`](kich-ban.md#schemascriptrun): Áp dụng từng lệnh vào bản nháp.

### `SchemaService.check`

*Làm theo lời hứa của [`SchemaCatalog.check`](hop-dong.md#schemacatalogjava). Ai gọi: [`SchemaSuggester.problemOf`](../ai/rut-trich.md#schemasuggesterproblemof).*

```java 183
@Override
public void check(Graph graph, String script) {
    SchemaDraft draft =
            new SchemaDraft(graph, of(graph), storage.load(graph.id()).counter());
    SchemaScript.run(script, draft);
}
```

### `SchemaService.change`

Một lần đổi schema: được hết hoặc không được gì. Luôn nằm trong giao dịch của hàm gọi nó. Hai người đổi cùng đồ thị thì người sau chờ người trước ở `nextVersion`.

Trái tim của lớp. `Consumer<SchemaDraft> work` là "việc cần làm với bản nháp", bên gọi truyền vào. Nhờ vậy thêm loại, xóa loại, chạy kịch bản đều dùng chung một khung: khóa, đọc, sửa, lưu, báo.

*Ai gọi: [`SchemaService.addPropertyKey`](#schemaserviceaddpropertykey), [`SchemaService.changePropertyKey`](#schemaservicechangepropertykey), [`SchemaService.clearPropertyKey`](#schemaserviceclearpropertykey), [`SchemaService.removePropertyKeys`](#schemaserviceremovepropertykeys), [`SchemaService.addVertexLabel`](#schemaserviceaddvertexlabel), [`SchemaService.changeVertexLabel`](#schemaservicechangevertexlabel) và 9 chỗ khác.*

```java 194
private void change(long graphId, Consumer<SchemaDraft> work) {
    Graph graph = versions.nextVersion(graphId);
    Stored before = storage.load(graphId);
    SchemaDraft draft = new SchemaDraft(graph, before.toSchema(graph.version()), before.counter());

    work.accept(draft);

    storage.save(graphId, before, draft.schema(), draft.counter());
    draft.events().forEach(events::publishEvent);
}
```

- **Dòng 195.** `Graph graph = versions.nextVersion(graphId);`: Dòng đầu tiên và phải là đầu tiên: khóa dòng đồ thị trong SQL rồi tăng phiên bản. Người thứ hai muốn đổi schema phải đứng chờ ở đây.
- **Dòng 201.** [`SchemaStorage.save`](#schemastoragesave): Chỉ ghi những dòng khác với `before`.
- **Dòng 202.** `draft.events().forEach(events::publishEvent);`: Người nghe chạy ngay trong cùng giao dịch này. Họ lỗi thì schema cũng quay về như cũ. `forEach` của `Iterable`: làm một việc với từng phần tử. `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

## `SchemaTemplateService.java`

*Service, 76 dòng, `schema/application/SchemaTemplateService.java`.*

Giữ các mẫu cấu trúc. Mẫu nào cũng được chạy thử trước khi lưu.

Mẫu cấu trúc là một kịch bản schema được đặt tên, dùng lại khi tạo đồ thị mới.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaCounter`](luat.md#schemacounterjava), [`SchemaDraft`](luat.md#schemadraftjava), [`SchemaTemplate`](luat.md#schematemplatejava), [`Schema`](kieu.md#schemajava), [`SchemaTemplateRepository`](#schematemplaterepositoryjava), [`SchemaScript`](kich-ban.md#schemascriptjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 22
@Service
public class SchemaTemplateService {
    private static final Graph EMPTY =
            new Graph(0L, "", "", "", "", 0, false, false, Graph.Changes.OFF, "", LocalDateTime.MIN);

    private final SchemaTemplateRepository templates;
    private final GraphCatalog graphs;

    SchemaTemplateService(SchemaTemplateRepository templates, GraphCatalog graphs) {
        this.templates = templates;
        this.graphs = graphs;
    }
```

- **Dòng 22.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 24.** `private static final Graph EMPTY`: Đồ thị giả, chỉ để có mặt cho đủ tham số khi chạy thử. Không bao giờ được lưu. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 27.** `templates`: [`SchemaTemplateRepository`](#schematemplaterepositoryjava). Các mẫu schema mà người dùng lưu lại để dùng cho đồ thị khác.
- **Dòng 28.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `SchemaTemplateService.list`

*Ai gọi: [`SchemaTemplateController.page`](#schematemplatecontrollerpage).*

```java 35
public List<SchemaTemplate> list(String space) {
    return templates.findBySpaceOrderByName(space);
}
```

### `SchemaTemplateService.get`

*Ai gọi: [`SchemaLifecycle.onGraphCreated`](#schemalifecycleongraphcreated), [`SchemaTemplateService.update`](#schematemplateserviceupdate), [`SchemaTemplateService.delete`](#schematemplateservicedelete), [`SchemaTemplateController.get`](#schematemplatecontrollerget).*

```java 39
public SchemaTemplate get(String space, String name) {
    return templates.findBySpaceAndName(space, name).orElseThrow(() -> missing("Không có mẫu cấu trúc '%s'", name));
}
```

### `SchemaTemplateService.create`

*Ai gọi: [`SchemaTemplateController.create`](#schematemplatecontrollercreate).*

```java 43
@Transactional
public SchemaTemplate create(String space, String name, String script) {
    graphs.checkSpace(space);
    Names.code("mẫu cấu trúc", name);
    if (templates.findBySpaceAndName(space, name).isPresent()) {
        throw conflict("Đã có mẫu cấu trúc '%s'", name);
    }
    LocalDateTime now = LocalDateTime.now();
    return templates.save(new SchemaTemplate(null, space, name, checked(script), CurrentUser.name(), now, now));
}
```

- **Dòng 43.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 45.** [`GraphCatalog.checkSpace`](../catalog/hop-dong.md#graphcatalogjava): Báo lỗi nếu không có không gian này.
- **Dòng 46.** [`Names.code`](../shared/chung.md#namescode): Tên dùng trong địa chỉ web: chữ thường không dấu, số, gạch dưới.
- **Dòng 47.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 50.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 51.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó. [`SchemaTemplateService.checked`](#schematemplateservicechecked): Chạy thử trên một schema trống, để không lưu mẫu sai.

### `SchemaTemplateService.update`

*Ai gọi: [`SchemaTemplateController.update`](#schematemplatecontrollerupdate).*

```java 54
@Transactional
public SchemaTemplate update(String space, String name, String script) {
    SchemaTemplate old = get(space, name);
    return templates.save(new SchemaTemplate(
            old.id(), space, name, checked(script), old.creator(), old.createdAt(), LocalDateTime.now()));
}
```

- **Dòng 54.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `SchemaTemplateService.delete`

*Ai gọi: [`SchemaTemplateController.delete`](#schematemplatecontrollerdelete).*

```java 61
@Transactional
public void delete(String space, String name) {
    templates.deleteById(get(space, name).id());
}
```

- **Dòng 61.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 63.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `SchemaTemplateService.deleteBySpace`

*Ai gọi: [`SchemaLifecycle.onSpaceDeleted`](#schemalifecycleonspacedeleted).*

```java 66
void deleteBySpace(String space) {
    templates.deleteBySpace(space);
}
```

### `SchemaTemplateService.checked`

Chạy thử trên một schema trống, để không lưu mẫu sai.

Chạy thử thật trên một schema trống rồi vứt kết quả. Mẫu sai bị chặn lúc lưu, không phải lúc người khác dùng.

*Ai gọi: [`SchemaTemplateService.create`](#schematemplateservicecreate), [`SchemaTemplateService.update`](#schematemplateserviceupdate).*

```java 71
private static String checked(String script) {
    Schema empty = new Schema(0, List.of(), List.of(), List.of());
    SchemaScript.run(script, new SchemaDraft(EMPTY, empty, new SchemaCounter(0L, 0, 0, 0, 0)));
    return script;
}
```

- **Dòng 73.** [`SchemaScript.run`](kich-ban.md#schemascriptrun): Áp dụng từng lệnh vào bản nháp.

## `SchemaCounterRepository.java`

*Repository, 7 dòng, `schema/persistence/SchemaCounterRepository.java`.*

Bộ đếm để cấp số cho các loại và thuộc tính. Khóa của đỉnh và cạnh dùng số này thay cho tên.

Đọc ghi bảng `schema_counter`: mỗi đồ thị một dòng, nhớ đã cấp số hiệu tới đâu.

**Mượn từ thư viện**

- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`SchemaCounter`](luat.md#schemacounterjava).

### Khai báo

```java 7
public interface SchemaCounterRepository extends ListCrudRepository<SchemaCounter, Long> {}
```

- **Dòng 7.** `extends`: `ListCrudRepository<SchemaCounter, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

## `SchemaRow.java`

*Dòng của bảng SQL, 30 dòng, `schema/persistence/SchemaRow.java`.*

Một khai báo như nó nằm trong SQL.

Cả khai báo gói trong một cột JSON, thay vì mỗi trường một cột. Lý do: schema luôn được đọc **cả bộ** một lần, không ai hỏi SQL "loại đỉnh nào có thời hạn". Đổi lại, thêm trường không phải sửa bảng.

- `code`: số hiệu ghi xuống RocksDB
- `definition`: cả khai báo, dạng JSON

### Khai báo

```java 12
@Table("schema_element")
public record SchemaRow(@Id Long id, long graphId, Kind kind, long code, String name, String definition) {
```

- **Dòng 12.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `schema_element`.
- **Dòng 13.** `long code`: Tên là `code` để khỏi lẫn với `id`. `id` là số của dòng SQL, `code` là số ghi xuống RocksDB. [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `SchemaRow.of`

Cùng khai báo này, cho đồ thị khác.

*Ai gọi: [`SchemaStorage.insertRows`](#schemastorageinsertrows).*

```java 15
public SchemaRow of(long graph) {
    return new SchemaRow(null, graph, kind, code, name, definition);
}
```

### `SchemaRow.withId`

Cùng khai báo này, ghi đè lên dòng SQL đang có.

*Ai gọi: [`SchemaStorage.save`](#schemastoragesave).*

```java 20
public SchemaRow withId(Long rowId) {
    return new SchemaRow(rowId, graphId, kind, code, name, definition);
}
```

### `SchemaRow.Kind`

Dòng này khai báo cái gì.

```java 25
public enum Kind {
    PROPERTY,
    VERTEX,
    EDGE
}
```

- **Dòng 25.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

## `SchemaRowRepository.java`

*Repository, 15 dòng, `schema/persistence/SchemaRowRepository.java`.*

Mỗi thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị là một dòng.

Đọc ghi bảng `schema_element`: mỗi khai báo một dòng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

### Khai báo

```java 9
public interface SchemaRowRepository extends ListCrudRepository<SchemaRow, Long> {
    List<SchemaRow> findByGraphIdOrderById(long graphId);

    @Modifying
    @Query("delete from schema_element where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
```

- **Dòng 9.** `extends`: `ListCrudRepository<SchemaRow, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 10.** `findByGraphIdOrderById`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from schema_row where graph_id = :graphId order by id`. Ai gọi: [`SchemaStorage.load`](#schemastorageload), [`SchemaStorage.loadSchema`](#schemastorageloadschema).
- **Dòng 12.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 13.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 14.** `deleteByGraph`. Ai gọi: [`SchemaStorage.replaceAll`](#schemastoragereplaceall), [`SchemaStorage.clear`](#schemastorageclear), [`SchemaStorage.delete`](#schemastoragedelete).

## `SchemaStorage.java`

*Bean, 165 dòng, `schema/persistence/SchemaStorage.java`.*

Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON. Mọi hàm ghi ở đây chạy trong giao dịch của nơi gọi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Spring Data: `JdbcAggregateTemplate` (thêm, sửa khi cần nói rõ là thêm hay sửa).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`SchemaCounter`](luat.md#schemacounterjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`PropertyKey`](kieu.md#propertykeyjava), [`Schema`](kieu.md#schemajava), [`VertexLabel`](kieu.md#vertexlabeljava), [`SchemaRow.Kind`](#schemarowjava).

### Khai báo

```java 25
@Component
public class SchemaStorage {
    /** Cách viết JSON trong SQL, tách khỏi cách viết JSON của API để đổi API không làm hỏng dữ liệu cũ. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final SchemaRowRepository rows;
    private final SchemaCounterRepository counters;
    private final JdbcAggregateTemplate jdbc;

    SchemaStorage(SchemaRowRepository rows, SchemaCounterRepository counters, JdbcAggregateTemplate jdbc) {
        this.rows = rows;
        this.counters = counters;
        this.jdbc = jdbc;
    }
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 28.** `private static final JsonMapper JSON`: Một bộ viết JSON riêng cho SQL. API viết tên trường kiểu `create_time`, trong SQL giữ nguyên `createTime`. Hai bên độc lập thì đổi API không làm hỏng dữ liệu đã lưu. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 30.** `rows`: [`SchemaRowRepository`](#schemarowrepositoryjava). Mỗi thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị là một dòng.
- **Dòng 31.** `counters`: [`SchemaCounterRepository`](#schemacounterrepositoryjava). Bộ đếm để cấp số cho các loại và thuộc tính.
- **Dòng 32.** `jdbc`: thêm, sửa khi cần nói rõ là thêm hay sửa.

### `SchemaStorage.Stored`

Schema của một đồ thị cùng bộ đếm số hiệu, đúng như đang nằm trong SQL. Cũng là dạng để chép đi nơi khác.

```java 41
public record Stored(SchemaCounter counter, List<SchemaRow> rows) {
```

### `SchemaStorage.Stored.toSchema`

- `version`: phiên bản của đồ thị vào lúc đọc những dòng này

*Ai gọi: [`SchemaCopyService.restore`](#schemacopyservicerestore), [`SchemaCopyService.loadSettled`](#schemacopyserviceloadsettled), [`SchemaService.change`](#schemaservicechange).*

```java 43
public Schema toSchema(long version) {
    return SchemaStorage.toSchema(version, rows);
}
```

### `SchemaStorage.load`

*Ai gọi: [`SchemaCopyService.loadSettled`](#schemacopyserviceloadsettled), [`SchemaService.check`](#schemaservicecheck), [`SchemaService.change`](#schemaservicechange).*

```java 48
public Stored load(long graphId) {
    SchemaCounter counter = counters.findById(graphId).orElseThrow(() -> missing("Đồ thị vừa bị xóa"));
    return new Stored(counter, rows.findByGraphIdOrderById(graphId));
}
```

- **Dòng 49.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.

### `SchemaStorage.loadSchema`

Chỉ đọc các khai báo, không đọc bộ đếm.

*Ai gọi: [`SchemaReader.readFromSql`](#schemareaderreadfromsql).*

```java 54
public Schema loadSchema(long graphId, long version) {
    return toSchema(version, rows.findByGraphIdOrderById(graphId));
}
```

### `SchemaStorage.toSchema`

*Ai gọi: [`SchemaStorage.Stored.toSchema`](#schemastoragestoredtoschema), [`SchemaStorage.loadSchema`](#schemastorageloadschema).*

```java 58
private static Schema toSchema(long version, List<SchemaRow> rows) {
    return new Schema(
            version,
            definitions(rows, Kind.PROPERTY, PropertyKey.class),
            definitions(rows, Kind.VERTEX, VertexLabel.class),
            definitions(rows, Kind.EDGE, EdgeLabel.class));
}
```

### `SchemaStorage.definitions`

*Ai gọi: [`SchemaStorage.toSchema`](#schemastoragetoschema).*

```java 66
private static <T> List<T> definitions(List<SchemaRow> rows, Kind kind, Class<T> type) {
    return rows.stream()
            .filter(row -> row.kind() == kind)
            .map(row -> JSON.readValue(row.definition(), type))
            .toList();
}
```

- **Dòng 69.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `SchemaStorage.create`

Đồ thị mới: chưa khai báo gì, chưa cấp số hiệu nào.

*Ai gọi: [`SchemaLifecycle.onGraphCreated`](#schemalifecycleongraphcreated).*

```java 74
public void create(long graphId) {
    insertCounter(new SchemaCounter(graphId, 0, 0, 0, 0));
}
```

- **Dòng 75.** [`SchemaStorage.insertCounter`](#schemastorageinsertcounter): Khóa của bảng này là số hiệu đồ thị có sẵn, nên phải nói rõ là thêm dòng mới.

### `SchemaStorage.insertCounter`

Khóa của bảng này là số hiệu đồ thị có sẵn, nên phải nói rõ là thêm dòng mới.

*Ai gọi: [`SchemaStorage.create`](#schemastoragecreate), [`SchemaStorage.insertCopy`](#schemastorageinsertcopy).*

```java 79
private void insertCounter(SchemaCounter counter) {
    jdbc.insert(counter);
}
```

- **Dòng 80.** `jdbc.insert(`: Không dùng `counters.save`: Spring Data thấy đã có khóa thì tưởng là dòng cũ và chạy `update`, kết quả là chẳng thêm gì.

### `SchemaStorage.save`

Chỉ ghi những dòng khác với `before`.

*Ai gọi: [`SchemaService.change`](#schemaservicechange).*

```java 84
public void save(long graphId, Stored before, Schema schema, SchemaCounter counter) {
    Map<String, SchemaRow> old = new HashMap<>();
    for (SchemaRow row : before.rows()) {
        old.put(keyOf(row), row);
    }
    List<SchemaRow> changed = new ArrayList<>();
    for (SchemaRow row : rowsOf(graphId, schema)) {
        SchemaRow same = old.remove(keyOf(row));
        if (same == null) {
            changed.add(row);
        } else if (!same.definition().equals(row.definition())) {
            changed.add(row.withId(same.id()));
        }
    }
    rows.deleteAllById(old.values().stream().map(SchemaRow::id).toList());
    rows.saveAll(changed);
    if (!counter.equals(before.counter())) {
        counters.save(counter);
    }
}
```

- **Dòng 84.** Giữ lại bản trước khi sửa, để biết loại nào vừa tạo trong chính lần đổi này.
- **Dòng 91.** `SchemaRow same = old.remove(keyOf(row));`: `remove` vừa lấy ra vừa xóa khỏi bảng. Đi hết một lượt, những gì còn lại trong `old` là dòng không còn trong schema mới, đem xóa.
- **Dòng 94.** `!same.definition().equals(row.definition())`: So JSON cũ với JSON mới. Giống thì không ghi.
- **Dòng 95.** [`SchemaRow.withId`](#schemarowwithid): Cùng khai báo này, ghi đè lên dòng SQL đang có.
- **Dòng 99.** `saveAll` của `ListCrudRepository`: lưu nhiều dòng.

### `SchemaStorage.keyOf`

*Ai gọi: [`SchemaStorage.save`](#schemastoragesave).*

```java 105
private static String keyOf(SchemaRow row) {
    return row.kind() + " " + row.code();
}
```

### `SchemaStorage.rowsOf`

*Ai gọi: [`SchemaStorage.save`](#schemastoragesave).*

```java 109
private static List<SchemaRow> rowsOf(long graphId, Schema schema) {
    List<SchemaRow> all = new ArrayList<>();
    add(all, graphId, Kind.PROPERTY, schema.properties(), PropertyKey::id, PropertyKey::name);
    add(all, graphId, Kind.VERTEX, schema.everyVertexLabel(), VertexLabel::id, VertexLabel::name);
    add(all, graphId, Kind.EDGE, schema.everyEdgeLabel(), EdgeLabel::id, EdgeLabel::name);
    return all;
}
```

### `SchemaStorage.add`

Thứ tự: kiểm hết mọi điều trước, rồi mới lấy số hiệu và thêm. Kiểm xong mới đổi thì lỗi giữa chừng không để lại gì.

*Ai gọi: [`SchemaStorage.rowsOf`](#schemastoragerowsof).*

```java 117
private static <T> void add(
        List<SchemaRow> all,
        long graphId,
        Kind kind,
        Collection<T> definitions,
        Function<T, Long> id,
        Function<T, String> name) {
    for (T definition : definitions) {
        String json = JSON.writeValueAsString(definition);
        all.add(new SchemaRow(null, graphId, kind, id.apply(definition), name.apply(definition), json));
    }
}
```

- **Dòng 125.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `SchemaStorage.insertCopy`

Chép `source` sang một đồ thị vừa tạo, giữ nguyên các số hiệu.

*Ai gọi: [`SchemaCopyService.onGraphCloned`](#schemacopyserviceongraphcloned).*

```java 131
public void insertCopy(long graphId, Stored source) {
    insertRows(graphId, source);
    insertCounter(source.counter().of(graphId));
}
```

### `SchemaStorage.replaceAll`

Thay toàn bộ schema của một đồ thị đang có.

*Ai gọi: [`SchemaCopyService.restore`](#schemacopyservicerestore).*

```java 137
public void replaceAll(long graphId, Stored source) {
    rows.deleteByGraph(graphId);
    insertRows(graphId, source);
    counters.save(source.counter().of(graphId));
}
```

### `SchemaStorage.insertRows`

*Ai gọi: [`SchemaStorage.insertCopy`](#schemastorageinsertcopy), [`SchemaStorage.replaceAll`](#schemastoragereplaceall).*

```java 143
private void insertRows(long graphId, Stored source) {
    rows.saveAll(source.rows().stream().map(row -> row.of(graphId)).toList());
}
```

- **Dòng 144.** [`SchemaRow.of`](#schemarowof): Cùng khai báo này, cho đồ thị khác.

### `SchemaStorage.clear`

Bộ đếm số hiệu được giữ nguyên, để số hiệu cũ không bao giờ quay lại.

*Ai gọi: [`SchemaLifecycle.onGraphCleared`](#schemalifecycleongraphcleared).*

```java 148
public void clear(long graphId) {
    rows.deleteByGraph(graphId);
}
```

### `SchemaStorage.delete`

*Ai gọi: [`SchemaLifecycle.onGraphDeleted`](#schemalifecycleongraphdeleted).*

```java 152
public void delete(long graphId) {
    rows.deleteByGraph(graphId);
    counters.deleteById(graphId);
}
```

### `SchemaStorage.write`

Viết thành chữ để cất vào bản sao lưu, gồm cả các số hiệu vì đỉnh và cạnh trong kho ghi theo số hiệu.

*Ai gọi: [`SchemaCopyService.export`](#schemacopyserviceexport).*

```java 158
public static String write(Stored stored) {
    return JSON.writeValueAsString(stored);
}
```

### `SchemaStorage.read`

*Ai gọi: [`SchemaCopyService.restore`](#schemacopyservicerestore).*

```java 162
public static Stored read(String written) {
    return JSON.readValue(written, Stored.class);
}
```

## `SchemaTemplateRepository.java`

*Repository, 19 dòng, `schema/persistence/SchemaTemplateRepository.java`.*

Các mẫu schema mà người dùng lưu lại để dùng cho đồ thị khác.

Đọc ghi bảng `schema_template`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`SchemaTemplate`](luat.md#schematemplatejava).

### Khai báo

```java 11
public interface SchemaTemplateRepository extends ListCrudRepository<SchemaTemplate, Long> {
    Optional<SchemaTemplate> findBySpaceAndName(String space, String name);

    List<SchemaTemplate> findBySpaceOrderByName(String space);

    @Modifying
    @Query("delete from schema_template where space = :space")
    void deleteBySpace(String space);
}
```

- **Dòng 11.** `extends`: `ListCrudRepository<SchemaTemplate, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `findBySpaceAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from schema_template where space = :space and name = :name`. Ai gọi: [`SchemaTemplateService.get`](#schematemplateserviceget), [`SchemaTemplateService.create`](#schematemplateservicecreate).
- **Dòng 14.** `findBySpaceOrderByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from schema_template where space = :space order by name`. Ai gọi: [`SchemaTemplateService.list`](#schematemplateservicelist).
- **Dòng 16.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 17.** [`@Query`](../annotation.md#query) `:space` lấy từ tham số cùng tên.
- **Dòng 18.** `deleteBySpace`. Ai gọi: [`SchemaTemplateService.deleteBySpace`](#schematemplateservicedeletebyspace).

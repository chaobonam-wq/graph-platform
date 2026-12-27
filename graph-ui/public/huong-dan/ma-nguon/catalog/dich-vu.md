# API và dịch vụ

Thuộc module [`catalog`](../catalog.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`GraphController.java`](#graphcontrollerjava) | Controller | Địa chỉ API của màn hình Đồ thị: danh sách, tạo, đổi tên, chép, xóa trắng, xóa hẳn, chọn làm mặc định, bật tắt việc hiện kết quả thuật toán trên đỉnh. |
| [`GraphService.java`](#graphservicejava) | Service | Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung `KnownGraphs`. |
| [`KnownGraphs.java`](#knowngraphsjava) | Lớp | Nhớ bản mới nhất của từng đồ thị, vì mỗi lần đọc hay ghi đỉnh đều phải hỏi tới. |
| [`SpaceController.java`](#spacecontrollerjava) | Controller | Controller trong dự án này luôn mỏng: đọc yêu cầu, gọi service, xếp kết quả thành JSON. |
| [`SpaceService.java`](#spaceservicejava) | Service | Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong. |
| [`GraphVariableController.java`](#graphvariablecontrollerjava) | Controller | Địa chỉ API để xem, đặt và xóa biến của đồ thị. |
| [`GraphVariableService.java`](#graphvariableservicejava) | Service | Biến tự đặt gắn với đồ thị, ví dụ người phụ trách hay ngày nhập dữ liệu gần nhất. |
| [`StoreCleaner.java`](#storecleanerjava) | Bean | Xóa thư mục của những kho đã bỏ. |

## `GraphController.java`

*Controller, 184 dòng, `catalog/web/GraphController.java`.*

Địa chỉ API của màn hình Đồ thị: danh sách, tạo, đổi tên, chép, xóa trắng, xóa hẳn, chọn làm mặc định, bật tắt việc hiện kết quả thuật toán trên đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphDetail`](hop-dong.md#graphdetailjava), [`GraphService`](#graphservicejava), [`SpaceService`](#spaceservicejava), [`Graph`](hop-dong.md#graphjava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 32
@RestController
@RequestMapping(ApiPaths.GRAPHS)
class GraphController {
    private final GraphService graphs;
    private final SpaceService spaces;
    private final PermissionService permissions;
    private final List<GraphDetail> details;

    GraphController(
            GraphService graphs, SpaceService spaces, PermissionService permissions, List<GraphDetail> details) {
        this.graphs = graphs;
        this.spaces = spaces;
        this.permissions = permissions;
        this.details = details;
    }
```

- **Dòng 32.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 33.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPHS`.
- **Dòng 35.** `graphs`: [`GraphService`](#graphservicejava). Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung `KnownGraphs`. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 36.** `spaces`: [`SpaceService`](#spaceservicejava). Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong.
- **Dòng 37.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 38.** `private final List<GraphDetail> details;`: Một **danh sách**. Spring tìm mọi bean thực hiện [`GraphDetail`](hop-dong.md#graphdetailjava) ở các module khác rồi gom vào đây. Hiện có [`GraphStatistics`](../graphdata/dich-vu.md#graphstatisticsjava) (số đỉnh, số cạnh) và [`SchemaScriptController`](../schema/dich-vu.md#schemascriptcontrollerjava) (tóm tắt schema). Thêm lớp thứ ba thì không phải sửa dòng nào ở file này.
- **Dòng 40.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 42.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `GraphController.GraphForm`

```java 48
record GraphForm(String nickname, String schema) {}
```

- **Dòng 48.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `GraphController.CopyForm`

```java 50
record CopyForm(String graphspace, String name, String nickname, int loadData) {}
```

- **Dòng 50.** `int loadData`: Kiểu `int` chứ không phải `boolean`: giao diện gốc quy ước 0 là chỉ chép cấu trúc, khác 0 là chép cả dữ liệu.

### `GraphController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 52
@Allow.SpaceMember
@GetMapping
Object page(
        @PathVariable String space,
        @RequestParam(required = false) String query,
        @RequestParam(name = "create_time", required = false) String created,
        Paging paging) {
    String spaceName = spaces.get(space).nickname();
    List<Graph> found = Names.search(graphs.list(space), query, graph -> graph.name() + " " + graph.nickname());
    if (created != null && !created.isBlank()) {
        found = found.stream()
                .filter(graph -> graph.createdAt().toString().startsWith(created))
                .toList();
    }
    return Page.cut(found, paging).map(graph -> view(graph, spaceName));
}
```

- **Dòng 52.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 53.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 55.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 56.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 57.** [`@RequestParam`](../annotation.md#requestparam) trên `created`: Lấy từ phần sau dấu `?`, tên `create_time`, không bắt buộc.
- **Dòng 59.** `String spaceName = spaces.get(space).nickname();`: Lấy tên không gian một lần, rồi truyền xuống cho mọi dòng. Đặt câu này trong vòng lặp thì mỗi đồ thị tốn thêm một câu SQL.
- **Dòng 60.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường. [`GraphService.list`](#graphservicelist): Những đồ thị trong không gian mà người hiện tại được xem, dù chỉ một phần. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 61.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 62.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 63.** `graph.createdAt().toString().startsWith(created)`: Lọc theo ngày tạo bằng cách so phần đầu chuỗi: `2026-12` ra cả tháng, `2026-12-25` ra một ngày. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 64.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 66.** [`Page.cut`](../shared/chung.md#pagecut): Cắt lấy một trang từ danh sách đã có đủ trong bộ nhớ.

### `GraphController.names`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/list`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 69
@Allow.SpaceMember
@GetMapping("/list")
Object names(@PathVariable String space) {
    return Map.of("graphs", graphs.list(space).stream().map(Graph::name).toList());
}
```

- **Dòng 69.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 70.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/list`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 72.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. `map` của `Stream`: đổi từng phần tử thành thứ khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `GraphController.defaultGraph`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/default`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 75
@Allow.SpaceMember
@GetMapping("/default")
Object defaultGraph(@PathVariable String space) {
    return Map.of(
            "default_graph",
            graphs.list(space).stream()
                    .filter(Graph::isDefault)
                    .map(Graph::name)
                    .toList());
}
```

- **Dòng 75.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 76.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/default`, tính tiếp từ địa chỉ gốc của controller.

### `GraphController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/get`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 86
@Allow.GraphReader
@GetMapping("/{graph}/get")
Object get(@PathVariable String space, @PathVariable String graph) {
    return view(graphs.get(space, graph));
}
```

- **Dòng 86.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 87.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{graph}/get`, tính tiếp từ địa chỉ gốc của controller.

### `GraphController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 92
@Audit("Tạo đồ thị")
@Allow.SpaceAdmin
@PostMapping("/{graph}")
Object create(@PathVariable String space, @PathVariable String graph, @RequestBody GraphForm form) {
    return view(graphs.create(space, graph, form.nickname(), form.schema()));
}
```

- **Dòng 92.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo đồ thị".
- **Dòng 93.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 94.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{graph}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 95.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `GraphController.rename`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 99
@Audit("Đổi tên đồ thị")
@Allow.SpaceAdmin
@PutMapping("/{graph}")
Object rename(@PathVariable String space, @PathVariable String graph, @RequestBody GraphForm form) {
    return view(graphs.rename(graphs.get(space, graph), form.nickname()));
}
```

- **Dòng 99.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đổi tên đồ thị".
- **Dòng 100.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 101.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{graph}`, tính tiếp từ địa chỉ gốc của controller.

### `GraphController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 106
@Audit("Xóa đồ thị")
@Allow.SpaceAdmin
@DeleteMapping("/{graph}")
void delete(@PathVariable String space, @PathVariable String graph) {
    graphs.delete(graphs.get(space, graph));
}
```

- **Dòng 106.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa đồ thị".
- **Dòng 107.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 108.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{graph}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 110.** `graphs.delete(graphs.get(space, graph));`: Tìm trước rồi mới xóa. Tên sai thì dừng ở `get` với lỗi 404.

### `GraphController.clear`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/clear`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 113
@Audit("Xóa trắng đồ thị")
@Allow.SpaceAdmin
@PostMapping("/{graph}/clear")
void clear(@PathVariable String space, @PathVariable String graph) {
    graphs.clear(graphs.get(space, graph));
}
```

- **Dòng 113.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa trắng đồ thị".
- **Dòng 114.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 115.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{graph}/clear`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 117.** [`GraphService.clear`](#graphserviceclear): Xóa hết dữ liệu và schema, đồ thị thì còn.

### `GraphController.copy`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/clone`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 120
@Audit("Nhân bản đồ thị")
@Allow.SpaceAdmin
@PostMapping("/{graph}/clone")
Object copy(@PathVariable String space, @PathVariable String graph, @RequestBody CopyForm form) {
    about(form.nickname() == null ? form.name() : form.nickname());
    String to = form.graphspace() == null ? space : form.graphspace();
    if (!permissions.admin(to)) {
        throw forbidden("Bạn không có quyền tạo đồ thị trong không gian '%s'", to);
    }
    return view(graphs.copy(graphs.get(space, graph), to, form.name(), form.nickname(), form.loadData() != 0));
}
```

- **Dòng 120.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhân bản đồ thị".
- **Dòng 121.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 122.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{graph}/clone`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 124.** `about(form.nickname() == null`: Nhật ký ghi tên của **bản mới**. Tên bản gốc đã có trong địa chỉ web. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 125.** `String to = form.graphspace() == null ? space`: Không nói chép sang đâu thì chép ngay trong không gian này.
- **Dòng 126.** `if (!permissions.admin(to))`: Nhãn `@Allow.SpaceAdmin` chỉ mới xét không gian **nguồn** (`space` trong địa chỉ). Không gian **đích** nằm trong thân yêu cầu, nhãn không thấy, nên phải tự hỏi thêm. Quên dòng này thì người dùng đẩy được đồ thị sang không gian của người khác.
- **Dòng 129.** [`GraphService.copy`](#graphservicecopy): Chép schema, và cả đỉnh, cạnh nếu `data` là true.

### `GraphController.makeDefault`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/default`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 132
@Audit("Đặt đồ thị mặc định")
@Allow.SpaceAdmin
@PostMapping("/{graph}/default")
void makeDefault(@PathVariable String space, @PathVariable String graph) {
    graphs.makeDefault(graphs.get(space, graph));
}
```

- **Dòng 132.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đặt đồ thị mặc định".
- **Dòng 133.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 134.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{graph}/default`, tính tiếp từ địa chỉ gốc của controller.

### `GraphController.readMode`

Có hiện kết quả thuật toán trên đỉnh không. Giao diện quy ước 0 là có, 1 là không.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/graph_read_mode`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 140
@Allow.GraphReader
@GetMapping("/{graph}/graph_read_mode")
Object readMode(@PathVariable String space, @PathVariable String graph) {
    return Map.of("status", graphs.get(space, graph).readOlap() ? "0" : "1");
}
```

- **Dòng 140.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 141.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{graph}/graph_read_mode`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 143.** `? "0" : "1"`: Trả về chữ "0" hay "1" vì giao diện gốc so bằng chuỗi.

### `GraphController.readMode (2)`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/graph_read_mode`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 146
@Audit("Bật tắt hiện kết quả thuật toán")
@Allow.GraphKeeper
@PutMapping("/{graph}/graph_read_mode")
void readMode(@PathVariable String space, @PathVariable String graph, @RequestBody int mode) {
    graphs.showResults(graphs.get(space, graph), mode == 0);
}
```

- **Dòng 146.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Bật tắt hiện kết quả thuật toán".
- **Dòng 147.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 148.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{graph}/graph_read_mode`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 150.** [`GraphService.showResults`](#graphserviceshowresults): Hiện hoặc ẩn kết quả thuật toán trên đỉnh.

### `GraphController.access`

Để giao diện biết ẩn những nút người này bấm vào cũng không được.

*Ai gọi: [`GraphController.view`](#graphcontrollerview-2).*

```java 154
private static Map<String, Boolean> access(Access access) {
    return Map.of(
            "write",
            access.some(Action.WRITE),
            "delete",
            access.some(Action.DELETE),
            "execute",
            access.execute(),
            "keep",
            access.keeps());
}
```

- **Dòng 154.** `private static Map<String, Boolean> access(Access access)`: Bốn câu hỏi có/không. Giao diện nhận về để ẩn nút. Máy chủ vẫn kiểm lại ở từng địa chỉ, vì ai cũng gọi thẳng API được.
- **Dòng 157.** [`Access.some`](../auth/hop-dong.md#accesssome): Có được làm việc này với ít nhất một loại không.
- **Dòng 161.** [`Access.execute`](../auth/hop-dong.md#accessexecute): Có được chạy câu truy vấn và thuật toán không.
- **Dòng 163.** [`Access.keeps`](../auth/hop-dong.md#accesskeeps): Được đổi cả schema: người ghi và xóa được mọi thứ.

### `GraphController.view`

*Ai gọi: [`GraphController.get`](#graphcontrollerget), [`GraphController.create`](#graphcontrollercreate), [`GraphController.rename`](#graphcontrollerrename), [`GraphController.copy`](#graphcontrollercopy).*

```java 166
private Map<String, Object> view(Graph graph) {
    return view(graph, spaces.get(graph.space()).nickname());
}
```

### `GraphController.view (2)`

*Ai gọi: [`GraphController.page`](#graphcontrollerpage), [`GraphController.view`](#graphcontrollerview).*

```java 170
private Map<String, Object> view(Graph graph, String spaceName) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("name", graph.name());
    view.put("nickname", graph.nickname());
    view.put("graphspace", graph.space());
    view.put("graphspace_nickname", spaceName);
    view.put("default", graph.isDefault());
    view.put("creator", graph.creator());
    view.put("create_time", graph.createdAt());
    view.put("status", "created");
    view.put("access", access(permissions.on(graph.space(), graph.name())));
    details.forEach(detail -> detail.describe(graph, view));
    return view;
}
```

- **Dòng 171.** `new LinkedHashMap<>()`: Dùng `LinkedHashMap` chứ không phải `Map.of`, vì `details` ở dưới còn thêm mục vào, và để JSON giữ đúng thứ tự này.
- **Dòng 180.** [`GraphController.access`](#graphcontrolleraccess): Để giao diện biết ẩn những nút người này bấm vào cũng không được.
- **Dòng 181.** `details.forEach(detail -> detail.describe(graph, view));`: Từng module điền phần của mình vào cùng một bảng. `forEach` của `Iterable`: làm một việc với từng phần tử.

## `GraphService.java`

*Service, 268 dòng, `catalog/application/GraphService.java`.*

Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung `KnownGraphs`. Miền khác chỉ thấy hợp đồng mình cần, nên sau này tách lớp này ra thì không ai phải sửa theo.

**Mượn từ thư viện**

- File và thư mục: `Path` (đường dẫn tới một file).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe), `Ordered` (các mức thứ tự).
- Giao dịch SQL: `TransactionSynchronization` (việc làm khi giao dịch kết thúc), `TransactionSynchronizationManager` (đăng ký việc đó với giao dịch đang mở).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`SpaceRoleService`](../auth/hop-dong.md#spaceroleservicejava), [`SpaceAccess`](../auth/hop-dong.md#spaceaccessjava), [`GraphCatalog`](hop-dong.md#graphcatalogjava), [`GraphLifecycle`](hop-dong.md#graphlifecyclejava), [`GraphSettings`](hop-dong.md#graphsettingsjava), [`Space`](luat-va-bang.md#spacejava), [`UnusedStore`](luat-va-bang.md#unusedstorejava), [`GraphCleared`](hop-dong.md#graphclearedjava), [`GraphCloned`](hop-dong.md#graphclonedjava), [`GraphCreated`](hop-dong.md#graphcreatedjava), [`GraphDeleted`](hop-dong.md#graphdeletedjava), [`GraphReplaced`](hop-dong.md#graphreplacedjava), [`Graph`](hop-dong.md#graphjava), [`Graph.Changes`](hop-dong.md#graphjava), [`GraphRepository`](luat-va-bang.md#graphrepositoryjava), [`SpaceRepository`](luat-va-bang.md#spacerepositoryjava), [`UnusedStoreRepository`](luat-va-bang.md#unusedstorerepositoryjava), [`GraphStoreAccess`](hop-dong.md#graphstoreaccessjava), [`GraphVersion`](hop-dong.md#graphversionjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`Names`](../shared/chung.md#namesjava), [`GraphStore`](../store/kho.md#graphstorejava), [`GraphStores`](../store/kho.md#graphstoresjava).

### Khai báo

```java 52
@Service
public class GraphService implements GraphCatalog, GraphLifecycle, GraphSettings, GraphStoreAccess, GraphVersion {
    private final GraphRepository graphs;
    private final SpaceRepository spaces;
    private final UnusedStoreRepository unused;
    private final GraphStores stores;
    private final SpaceRoleService roles;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;
    private final KnownGraphs known = new KnownGraphs();

    GraphService(
            GraphRepository graphs,
            SpaceRepository spaces,
            UnusedStoreRepository unused,
            GraphStores stores,
            SpaceRoleService roles,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.graphs = graphs;
        this.spaces = spaces;
        this.unused = unused;
        this.stores = stores;
        this.roles = roles;
        this.permissions = permissions;
        this.events = events;
    }
```

- **Dòng 52.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 53.** `implements GraphCatalog, GraphLifecycle`: Năm hợp đồng, một lớp. Lý do ghi ngay trong lời đầu lớp: chúng cùng đổi một bảng và dùng chung một bộ nhớ đệm.
- **Dòng 54.** `graphs`: [`GraphRepository`](luat-va-bang.md#graphrepositoryjava). Các đồ thị đang có.
- **Dòng 55.** `spaces`: [`SpaceRepository`](luat-va-bang.md#spacerepositoryjava). Các không gian đồ thị.
- **Dòng 56.** `private final UnusedStoreRepository unused;`: Sổ ghi những thư mục chờ xóa.
- **Dòng 57.** `private final GraphStores stores;`: Nơi thật sự tạo, chép, xóa thư mục RocksDB. Thuộc module [`store`](../store.md).
- **Dòng 58.** `roles`: [`SpaceRoleService`](../auth/hop-dong.md#spaceroleservicejava). Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa.
- **Dòng 59.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 60.** `events`: phát sự kiện cho ai đang nghe.
- **Dòng 61.** `private final KnownGraphs known = new KnownGraphs();`: Tạo bằng `new`, không xin Spring, vì không ai khác được dùng chung bộ nhớ đệm này.

### `GraphService.onLeadershipTaken`

Trong lúc máy này chỉ đứng chờ thì máy chính đã đổi các đồ thị mà không báo cho nó. Phải quên trước khi có ai hỏi tới.

Trong cụm nhiều máy, mỗi lúc chỉ một máy được ghi. Máy phụ không biết máy chính đã đổi gì. Vừa lên làm máy chính thì mọi thứ nó nhớ đều đáng ngờ.

*Ai gọi: Spring, khi có sự kiện.*

```java 84
@Order(Ordered.HIGHEST_PRECEDENCE)
@EventListener(LeadershipTaken.class)
void onLeadershipTaken() {
    known.forget();
}
```

- **Dòng 84.** `@Order(Ordered.HIGHEST_PRECEDENCE)`: Nhiều hàm cùng nghe `LeadershipTaken`. Hàm này phải chạy đầu tiên, để các hàm sau không đọc phải bản cũ. [`@Order`](../annotation.md#order) Phải chạy trước tất cả.
- **Dòng 85.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = LeadershipTaken`, ngay trong giao dịch của bên phát.
- **Dòng 87.** [`KnownGraphs.forget`](#knowngraphsforget): Quên mọi bản đã nhớ, kể cả những bản đang đọc dở.

### `GraphService.get`

*Làm theo lời hứa của [`GraphCatalog.get`](hop-dong.md#graphcatalogjava). Ai gọi: [`GraphController.get`](#graphcontrollerget), [`GraphController.rename`](#graphcontrollerrename), [`GraphController.delete`](#graphcontrollerdelete), [`GraphController.clear`](#graphcontrollerclear), [`GraphController.copy`](#graphcontrollercopy), [`GraphController.makeDefault`](#graphcontrollermakedefault) và 110 chỗ khác. Kiểm thử gọi thẳng: `GraphServiceTest`, `OutboxTest`, `PublishTest`, `BackupTest` và 1 lớp khác.*

```java 90
@Override
public Graph get(String space, String name) {
    return graphs.findBySpaceAndName(space, name).orElseThrow(() -> missing("Không có đồ thị '%s'", name));
}
```

- **Dòng 90.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 92.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `GraphService.find`

*Làm theo lời hứa của [`GraphCatalog.find`](hop-dong.md#graphcatalogjava). Ai gọi: [`ExtractTask.read`](../ai/rut-trich.md#extracttaskread), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun), [`SchemaJob.run`](../graphdata/bao-tri.md#schemajobrun-2), [`CurrentStore.graph`](../graphdata/ma-hoa.md#currentstoregraph), [`ImportRunner.run`](../ingest/viec-nhap.md#importrunnerrun), [`ImportScheduler.run`](../ingest/viec-nhap.md#importschedulerrun-2) và 6 chỗ khác. Kiểm thử gọi thẳng: `ExtractTest`, `Fixture`, `Sheets`, `RelationalImportTest` và 3 lớp khác.*

```java 95
@Override
public Optional<Graph> find(long id) {
    return known.find(id, () -> graphs.findById(id));
}
```

- **Dòng 97.** `known.find(id, () -> graphs.findById(id))`: Tham số thứ hai là một hàm, chỉ chạy khi bộ nhớ không có. Có sẵn thì không tốn câu SQL nào. `findById` của `CrudRepository`: đọc một dòng theo khóa chính.

### `GraphService.list`

*Làm theo lời hứa của [`GraphCatalog.list`](hop-dong.md#graphcatalogjava). Ai gọi: [`GraphController.page`](#graphcontrollerpage), [`GraphController.names`](#graphcontrollernames), [`GraphController.defaultGraph`](#graphcontrollerdefaultgraph), [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore), [`BackupController.page`](../operations/sao-luu.md#backupcontrollerpage). Kiểm thử gọi thẳng: `GraphServiceTest`.*

```java 100
@Override
public List<Graph> list(String space) {
    SpaceAccess access = permissions.in(space);
    return graphs.findBySpaceOrderByName(space).stream()
            .filter(graph -> access.on(graph.name()).any())
            .toList();
}
```

- **Dòng 102.** `SpaceAccess access = permissions.in(space);`: Lấy quyền của người này trong cả không gian một lần.
- **Dòng 104.** `access.on(graph.name()).any()`: Giữ lại đồ thị nào họ được xem ít nhất một phần.

### `GraphService.all`

*Làm theo lời hứa của [`GraphCatalog.all`](hop-dong.md#graphcatalogjava). Ai gọi: [`GraphTools.listGraphs`](../ai/mcp.md#graphtoolslistgraphs), [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`DisplayNames.known`](../operations/dung-chung.md#displaynamesknown), [`DisplayNames.graphs`](../operations/dung-chung.md#displaynamesgraphs), [`GraphActivityService.graphs`](../operations/theo-doi.md#graphactivityservicegraphs) và 2 chỗ khác.*

```java 108
@Override
public List<Graph> all() {
    return graphs.findAll();
}
```

- **Dòng 110.** `findAll` của `ListCrudRepository`: đọc mọi dòng của bảng.

### `GraphService.count`

*Làm theo lời hứa của [`GraphCatalog.count`](hop-dong.md#graphcatalogjava). Ai gọi: [`SpaceService.delete`](#spaceservicedelete).*

```java 113
@Override
public int count(String space) {
    return graphs.countBySpace(space);
}
```

### `GraphService.spaceNames`

*Làm theo lời hứa của [`GraphCatalog.spaceNames`](hop-dong.md#graphcatalogjava). Ai gọi: [`DisplayNames.known`](../operations/dung-chung.md#displaynamesknown), [`DisplayNames.spaces`](../operations/dung-chung.md#displaynamesspaces).*

```java 118
@Override
public Map<String, String> spaceNames() {
    return spaces.findAll().stream().collect(Collectors.toMap(Space::name, Space::nickname));
}
```

- **Dòng 120.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.

### `GraphService.checkSpace`

*Làm theo lời hứa của [`GraphCatalog.checkSpace`](hop-dong.md#graphcatalogjava). Ai gọi: [`BackupService.upload`](../operations/sao-luu.md#backupserviceupload), [`SchemaTemplateService.create`](../schema/dich-vu.md#schematemplateservicecreate).*

```java 123
@Override
public void checkSpace(String space) {
    if (spaces.findByName(space).isEmpty()) {
        throw missing("Không có không gian '%s'", space);
    }
}
```

- **Dòng 125.** `isEmpty` của `Optional`: có phải là không có giá trị không.

### `GraphService.store`

*Làm theo lời hứa của [`GraphStoreAccess.store`](hop-dong.md#graphstoreaccessjava). Ai gọi: [`OutboxService.startOver`](../graphdata/bao-tri.md#outboxservicestartover), [`OutboxService.clear`](../graphdata/bao-tri.md#outboxserviceclear), [`GraphSessions.reading`](../graphdata/phien.md#graphsessionsreading), [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting), [`CurrentStore.of`](../graphdata/ma-hoa.md#currentstoreof), [`CurrentStore.useLatestSchema`](../graphdata/ma-hoa.md#currentstoreuselatestschema) và 3 chỗ khác.*

```java 130
@Override
public GraphStore store(Graph graph) {
    return stores.open(graph.store());
}
```

### `GraphService.create`

Chỉ ba dòng, nhưng dòng đầu làm gần hết việc. Xem tiếp [`GraphService.add`](#graphserviceadd).

*Làm theo lời hứa của [`GraphLifecycle.create`](hop-dong.md#graphlifecyclejava). Ai gọi: [`GraphController.create`](#graphcontrollercreate), [`BackupService.startRestore`](../operations/sao-luu.md#backupservicestartrestore). Kiểm thử gọi thẳng: `GraphServiceTest`, `Company`, `ProposalWriterTest`, `ExtractTest` và 20 lớp khác.*

```java 135
@Transactional
@Override
public Graph create(String space, String name, String nickname, String template) {
    Graph graph = add(space, name, nickname, stores::create);
    events.publishEvent(new GraphCreated(graph, template == null || template.isBlank() ? null : template));
    return graph;
}
```

- **Dòng 135.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 138.** `Graph graph = add(space, name, nickname, stores::create);`: `stores::create` là "cách làm đầy kho mới": ở đây là tạo kho trống. Hàm `copy` bên dưới truyền cách khác vào cùng chỗ này. Đó là mẫu *Strategy*, viết bằng lambda.
- **Dòng 139.** `events.publishEvent(new GraphCreated(`: Báo tin. [`SchemaService`](../schema/dich-vu.md#schemaservicejava) nghe và dựng schema theo mẫu, trong cùng giao dịch. Mẫu không có thì nó ném lỗi, và đồ thị vừa tạo cũng bị hủy theo. `publishEvent` của `ApplicationEventPublisher`: phát sự kiện. Mọi hàm `@EventListener` nhận kiểu này chạy xong thì dòng sau mới chạy.

### `GraphService.copy`

*Làm theo lời hứa của [`GraphLifecycle.copy`](hop-dong.md#graphlifecyclejava). Ai gọi: [`GraphController.copy`](#graphcontrollercopy). Kiểm thử gọi thẳng: `SchemaJobsTest`, `OutboxTest`.*

```java 143
@Transactional
@Override
public Graph copy(Graph source, String space, String name, String nickname, boolean data) {
    // Giữ bản gốc để schema của nó không đổi trong lúc chép.
    Graph current = nextVersion(source.id());
    Graph copy = add(space, name, nickname, data ? store -> stores.copy(current.store(), store) : stores::create);
    events.publishEvent(new GraphCloned(current, copy));
    return copy;
}
```

- **Dòng 143.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 147.** `Graph current = nextVersion(source.id());`: Khóa **bản gốc**. Nếu không, có người thêm loại đỉnh vào giữa lúc chép thì schema và dữ liệu của bản chép lệch nhau.
- **Dòng 148.** Chép cả dữ liệu thì nhân bản thư mục, không thì tạo kho trống. RocksDB nhân bản bằng *checkpoint*: chỉ tạo liên kết tới các file có sẵn nên gần như tức thì, dữ liệu lớn cũng vậy.

### `GraphService.rename`

*Làm theo lời hứa của [`GraphLifecycle.rename`](hop-dong.md#graphlifecyclejava). Ai gọi: [`GraphController.rename`](#graphcontrollerrename).*

```java 153
@Transactional
@Override
public Graph rename(Graph graph, String nickname) {
    return graphs.save(nextVersion(graph.id()).withNickname(Names.display(nickname, graph.name())));
}
```

- **Dòng 153.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 156.** `nextVersion(graph.id()).withNickname(`: Dùng bản mới nhất vừa đọc sau khi khóa, không dùng `graph` do bên gọi đưa vào. Bản đó có thể đã cũ, lưu lại thì đè mất thay đổi của người khác. `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.

### `GraphService.showResults`

*Làm theo lời hứa của [`GraphSettings.showResults`](hop-dong.md#graphsettingsjava). Ai gọi: [`GraphController.readMode`](#graphcontrollerreadmode-2). Kiểm thử gọi thẳng: `PermissionTest`, `OlapTest`, `ExploreTest`.*

```java 159
@Transactional
@Override
public Graph showResults(Graph graph, boolean show) {
    return graphs.save(nextVersion(graph.id()).withReadOlap(show));
}
```

- **Dòng 159.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `GraphService.sendChanges`

*Làm theo lời hứa của [`GraphSettings.sendChanges`](hop-dong.md#graphsettingsjava). Ai gọi: [`OutboxService.change`](../graphdata/bao-tri.md#outboxservicechange).*

```java 165
@Transactional
@Override
public Graph sendChanges(Graph graph, Changes changes) {
    return graphs.save(nextVersion(graph.id()).withChanges(changes));
}
```

- **Dòng 165.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `GraphService.sending`

*Làm theo lời hứa của [`GraphSettings.sending`](hop-dong.md#graphsettingsjava). Ai gọi: [`ChangeSender.sendAll`](../ingest/ra-ngoai.md#changesendersendall).*

```java 171
@Override
public List<Graph> sending() {
    return graphs.findByChangesNot(Changes.OFF);
}
```

### `GraphService.clear`

Xóa trắng **không** xóa từng đỉnh. Nó đổi sang một kho mới trống, còn kho cũ để dọn sau. Đồ thị một nghìn đỉnh hay một tỉ đỉnh thì cũng nhanh như nhau.

*Làm theo lời hứa của [`GraphLifecycle.clear`](hop-dong.md#graphlifecyclejava). Ai gọi: [`GraphController.clear`](#graphcontrollerclear). Kiểm thử gọi thẳng: `StatisticsTest`, `SchemaJobsTest`, `OutboxTest`, `Sheets` và 1 lớp khác.*

```java 176
@Transactional
@Override
public void clear(Graph graph) {
    Graph current = nextVersion(graph.id());
    unused.save(new UnusedStore(null, current.store()));
    events.publishEvent(new GraphCleared(graphs.save(current.withStore(newStore(stores::create)))));
}
```

- **Dòng 176.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 180.** `unused.save(new UnusedStore(null, current.store()));`: Ghi sổ "thư mục này hết người dùng". Cùng giao dịch với việc đổi kho, nên không thể có chuyện đổi rồi mà quên ghi sổ.
- **Dòng 181.** `current.withStore(newStore(stores::create))`: Đọc từ trong ra ngoài: tạo kho trống, đổi đồ thị sang kho đó, lưu, phát tin.

### `GraphService.replace`

Giống `clear`, khác ở chỗ kho mới không trống mà lấy từ thư mục đã chuẩn bị.

*Làm theo lời hứa của [`GraphStoreAccess.replace`](hop-dong.md#graphstoreaccessjava). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace).*

```java 184
@Transactional
@Override
public Graph replace(Graph graph, Path prepared) {
    Graph current = nextVersion(graph.id());
    unused.save(new UnusedStore(null, current.store()));
    Graph replaced = graphs.save(current.withStore(newStore(store -> stores.adopt(prepared, store))));
    events.publishEvent(new GraphReplaced(replaced));
    return replaced;
}
```

- **Dòng 184.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 189.** `stores.adopt(prepared, store)`: Đổi tên thư mục tạm thành kho mới, gần như tức thì vì cùng ổ đĩa.

### `GraphService.delete`

*Làm theo lời hứa của [`GraphLifecycle.delete`](hop-dong.md#graphlifecyclejava). Ai gọi: [`GraphController.delete`](#graphcontrollerdelete). Kiểm thử gọi thẳng: `GraphServiceTest`, `DocumentTest`, `IngestApiTest`, `BackupTest` và 4 lớp khác.*

```java 194
@Transactional
@Override
public void delete(Graph graph) {
    Graph current = nextVersion(graph.id());
    graphs.deleteById(current.id());
    unused.save(new UnusedStore(null, current.store()));
    roles.graphDeleted(current.space(), current.name());
    events.publishEvent(new GraphDeleted(current));
}
```

- **Dòng 194.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 197.** `Graph current = nextVersion(graph.id());`: Khóa trước khi xóa, để không ai đang đổi dở.
- **Dòng 198.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.
- **Dòng 200.** `roles.graphDeleted(`: Thu hồi quyền cấp riêng cho đồ thị này. Không làm thì mai có người tạo đồ thị trùng tên, người cũ tự nhiên có quyền trên đồ thị mới.

### `GraphService.makeDefault`

*Làm theo lời hứa của [`GraphSettings.makeDefault`](hop-dong.md#graphsettingsjava). Ai gọi: [`GraphController.makeDefault`](#graphcontrollermakedefault). Kiểm thử gọi thẳng: `GraphServiceTest`.*

```java 204
@Transactional
@Override
public void makeDefault(Graph graph) {
    spaces.lock(graph.space());
    for (Graph other : graphs.findBySpaceOrderByName(graph.space())) {
        boolean wanted = other.id().equals(graph.id());
        if (other.isDefault() != wanted) {
            graphs.save(nextVersion(other.id()).withDefault(wanted));
        }
    }
}
```

- **Dòng 204.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 207.** `spaces.lock(graph.space());`: Khóa cả không gian, vì hàm này sửa nhiều đồ thị một lúc. Hai người cùng chọn mặc định mà không khóa thì có thể ra hai đồ thị mặc định.
- **Dòng 208.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 210.** `if (other.isDefault() != wanted)`: Chỉ lưu dòng nào thật sự phải đổi, thường là hai dòng: bỏ cái cũ, đặt cái mới.

### `GraphService.nextVersion`

Hàm quan trọng nhất của lớp. Mọi thay đổi trên một đồ thị đều đi qua đây trước.

*Làm theo lời hứa của [`GraphVersion.nextVersion`](hop-dong.md#graphversionjava). Ai gọi: [`GraphService.copy`](#graphservicecopy), [`GraphService.rename`](#graphservicerename), [`GraphService.showResults`](#graphserviceshowresults), [`GraphService.sendChanges`](#graphservicesendchanges), [`GraphService.clear`](#graphserviceclear), [`GraphService.replace`](#graphservicereplace) và 7 chỗ khác.*

```java 216
@Transactional
@Override
public Graph nextVersion(long id) {
    known.changing(id);
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCompletion(int status) {
            known.changed(id);
        }
    });
    if (graphs.nextVersion(id) == 0) {
        throw missing("Đồ thị vừa bị xóa");
    }
    return graphs.findById(id).orElseThrow();
}
```

- **Dòng 216.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 219.** `known.changing(id);`: Báo cho bộ nhớ đệm **trước** khi đổi: từ giờ đừng tin bản đang nhớ.
- **Dòng 220.** `registerSynchronization`: Hẹn sẵn việc "đổi xong rồi". Phải hẹn, không gọi thẳng ở cuối hàm được, vì hàm này xong thì giao dịch **chưa** chốt: nó còn chạy tiếp ở hàm gọi nó. `registerSynchronization` của `TransactionSynchronizationManager`: đăng ký một việc sẽ chạy khi giao dịch SQL kết thúc.
- **Dòng 222.** `public void afterCompletion(int status)`: Chạy khi giao dịch kết thúc, chốt hay hủy đều chạy. Dùng `afterCommit` thì khi hủy, số đếm "đang đổi" không bao giờ về 0 và đồ thị này mãi không được nhớ nữa.
- **Dòng 223.** [`KnownGraphs.changed`](#knowngraphschanged): Gọi khi giao dịch đó đã xong, được hay không cũng vậy.
- **Dòng 226.** `if (graphs.nextVersion(id) == 0)`: Câu `update … set version = version + 1` trả về số dòng đã đổi. 0 dòng nghĩa là đồ thị vừa bị người khác xóa. Cũng chính câu này giữ khóa.
- **Dòng 229.** `return graphs.findById(id).orElseThrow();`: Đọc lại **sau khi** đã khóa, nên đây chắc chắn là bản mới nhất.

### `GraphService.add`

Phần chung của tạo mới và nhân bản. Thứ tự từng bước là có lý do.

*Ai gọi: [`GraphService.create`](#graphservicecreate), [`GraphService.copy`](#graphservicecopy).*

```java 232
private Graph add(String spaceName, String name, String nickname, Consumer<String> fill) {
    Space space = spaces.lock(spaceName).orElseThrow(() -> missing("Không có không gian '%s'", spaceName));
    Names.code("đồ thị", name);
    graphs.findBySpaceAndName(spaceName, name).ifPresent(old -> {
        throw conflict("Đã có đồ thị '%s' mang tên kỹ thuật '%s'. Hãy đặt tên khác", old.nickname(), name);
    });
    int count = graphs.countBySpace(spaceName);
    check(count < space.maxGraphs(), "Không gian '%s' đã đủ %d đồ thị", space.nickname(), space.maxGraphs());
    return graphs.save(new Graph(
            null,
            spaceName,
            name,
            Names.display(nickname, name),
            newStore(fill),
            1,
            count == 0,
            false,
            Changes.OFF,
            CurrentUser.name(),
            LocalDateTime.now()));
}
```

- **Dòng 233.** `Space space = spaces.lock(spaceName)`: Khóa không gian đầu tiên. Từ đây tới hết giao dịch, không ai khác tạo được đồ thị trong không gian này.
- **Dòng 234.** `Names.code("đồ thị", name);`: Kiểm dạng của tên.
- **Dòng 235.** `.ifPresent(old -> {`: Trùng tên thì báo kèm tên hiển thị của đồ thị đang có, để người dùng nhận ra nó. `ifPresent` của `Optional`: có thì làm, không có thì thôi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 238.** `int count = graphs.countBySpace(spaceName);`: Đếm sau khi khóa, nên số này không thể sai.
- **Dòng 239.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 245.** `newStore(fill),`: Kho mới được tạo ở **bước cuối**, khi mọi phép kiểm đã qua, để khỏi tạo rồi lại phải xóa. `1` là phiên bản đầu. `count == 0` nghĩa là: đồ thị đầu tiên của không gian tự thành mặc định.
- **Dòng 248.** `false,`: Mặc định không hiện kết quả thuật toán, không gửi thay đổi ra ngoài. Người tạo là người đang đăng nhập.
- **Dòng 251.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `GraphService.newStore`

Tạo kho mới. Giao dịch SQL không thành thì kho này bị bỏ đi.

Chỗ nối giữa hai thế giới: SQL biết hủy, thư mục trên đĩa thì không.

*Ai gọi: [`GraphService.clear`](#graphserviceclear), [`GraphService.replace`](#graphservicereplace), [`GraphService.add`](#graphserviceadd).*

```java 255
private String newStore(Consumer<String> fill) {
    String store = GraphStores.newName();
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) {
                stores.delete(store);
            }
        }
    });
    fill.accept(store);
    return store;
}
```

- **Dòng 256.** `String store = GraphStores.newName();`: Tên ngẫu nhiên, không thể trùng với thư mục nào.
- **Dòng 257.** `TransactionSynchronizationManager.registerSynchronization`: Hẹn việc dọn **trước** khi tạo thư mục. Đảo lại thì lỗi xảy ra ở giữa sẽ để sót thư mục.
- **Dòng 260.** `if (status != STATUS_COMMITTED) {`: Giao dịch không chốt thì đồ thị coi như chưa từng có, thư mục cũng phải mất theo.
- **Dòng 261.** [`GraphStores.delete`](../store/kho.md#graphstoresdelete): Chờ những ai đang dùng kho xong việc, rồi đóng và xóa hẳn.
- **Dòng 265.** `fill.accept(store);`: Lúc này mới tạo thật, theo cách bên gọi đưa vào: trống, nhân bản, hay nhận từ thư mục tạm.

## `KnownGraphs.java`

*Lớp, 67 dòng, `catalog/application/KnownGraphs.java`.*

Nhớ bản mới nhất của từng đồ thị, vì mỗi lần đọc hay ghi đỉnh đều phải hỏi tới. Đồ thị nào đang có người đổi thì ai hỏi cũng đọc thẳng từ SQL, nên ngay khi thay đổi được chốt là không còn ai thấy bản cũ.

File ngắn nhưng khó nhất module. Bài toán: nhớ sẵn thông tin đồ thị để khỏi hỏi SQL mỗi lần, mà **không bao giờ đưa ra bản cũ** khi có người vừa đổi.

Chỗ dễ sai là tình huống này:

```text
Luồng A: đọc SQL được phiên bản 5 ───────────(bị chậm)──────────► cất phiên bản 5 vào bộ nhớ
Luồng B:            đổi đồ thị sang phiên bản 6, xong
Sau đó ai hỏi cũng nhận phiên bản 5. Sai mãi mãi.
```

Cách chống: mỗi đồ thị có một số `turn`. Ai bắt đầu đổi hoặc đổi xong đều tăng số này. Luồng A nhớ `turn` lúc bắt đầu đọc. Tới lúc cất, thấy `turn` đã khác thì bỏ, không cất.

Lớp này không `public`: chỉ [`GraphService`](#graphservicejava) cùng thư mục dùng được.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn), `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).

**Dùng của dự án:** [`Graph`](hop-dong.md#graphjava).

### Khai báo

```java 14
final class KnownGraphs {
```

### `KnownGraphs.Known`

- `generation`: thế hệ lúc bắt đầu đọc bản này. Khác thế hệ hiện tại thì coi như chưa nhớ
- `turn`: tăng mỗi khi một thay đổi bắt đầu hoặc kết thúc, để bản đọc được từ trước đó không bị nhớ nhầm
- `changing`: số giao dịch đang đổi đồ thị này
- `graph`: null là chưa nhớ

Một mục trong bộ nhớ. Không phải lúc nào cũng có đồ thị: `graph` là null thì mục này chỉ để giữ số đếm.

```java 21
private record Known(long generation, long turn, int changing, Graph graph) {
    static final Known NOTHING = new Known(0, 0, 0, null);
}
```

- **Dòng 22.** `static final Known NOTHING`: "Chưa biết gì". Dùng thay cho null để các phép so bên dưới không phải kiểm null. Mẫu này tên là *Null Object*.

### `KnownGraphs.forget`

Quên mọi bản đã nhớ, kể cả những bản đang đọc dở. Không xóa `graphs`, vì giao dịch nào đang đổi thì vẫn đang đổi: xóa mất số đếm là lúc giao dịch đó xong sẽ đếm lệch.

*Ai gọi: [`GraphService.onLeadershipTaken`](#graphserviceonleadershiptaken). Kiểm thử gọi thẳng: `KnownGraphsTest`.*

```java 32
void forget() {
    generation.incrementAndGet();
}
```

- **Dòng 33.** `generation.incrementAndGet();`: Mọi mục đang nhớ mang số thế hệ cũ, nên từ dòng này trở đi coi như chưa nhớ gì. `incrementAndGet` của `AtomicLong`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.

### `KnownGraphs.find`

Đường đi thường gặp chỉ là ba dòng đầu: có thì trả về luôn. Phần còn lại chỉ chạy khi chưa nhớ.

*Ai gọi: [`GraphService.find`](#graphservicefind). Kiểm thử gọi thẳng: `KnownGraphsTest`.*

```java 36
Optional<Graph> find(long id, Supplier<Optional<Graph>> load) {
    long started = generation.get();
    Known known = graphs.getOrDefault(id, Known.NOTHING);
    if (known.graph != null && known.generation == started) {
        return Optional.of(known.graph);
    }
    Optional<Graph> loaded = load.get();
    loaded.ifPresent(graph -> graphs.compute(id, (key, now) -> {
        Known current = now == null ? Known.NOTHING : now;
        boolean same = current.turn == known.turn && current.changing == 0 && current.generation <= started;
        return same ? new Known(started, known.turn, 0, graph) : now;
    }));
    return loaded;
}
```

- **Dòng 37.** `long started = generation.get();`: Ghi lại thế hệ **trước** khi đọc SQL.
- **Dòng 38.** `Known known = graphs.getOrDefault`: Ghi lại trạng thái, trong đó có `turn`, cũng trước khi đọc SQL. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 39.** `if (known.graph != null && known.generation == started)`: Có nhớ, và nhớ trong thế hệ hiện tại: dùng được.
- **Dòng 40.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 42.** `Optional<Graph> loaded = load.get();`: Tới đây mới hỏi SQL. Đây là lúc luồng khác có thể chen vào đổi đồ thị.
- **Dòng 43.** `loaded.ifPresent(graph -> graphs.compute(id, (key, now) -> {`: `compute` khóa riêng mục này trong lúc tính, nên ba phép so và việc cất là một bước không ai chen vào được. `compute` của `Map`: tính giá trị mới từ giá trị cũ. Với `ConcurrentHashMap`, lúc tính không ai khác chen vào được khóa đó.
- **Dòng 45.** `current.turn == known.turn`: Ba điều kiện để được cất: từ lúc bắt đầu đọc tới giờ chưa ai đổi (`turn` y nguyên), hiện không ai đang đổi (`changing == 0`), và chưa có thế hệ mới hơn.
- **Dòng 46.** `return same ? new Known(`: Đủ điều kiện thì cất, không thì để nguyên trạng thái đang có. Dù cất hay không, người hỏi vẫn nhận `loaded`: bản đó đúng tại thời điểm họ đọc.

### `KnownGraphs.changing`

Gọi trong giao dịch SQL, trước khi đổi.

*Ai gọi: [`GraphService.nextVersion`](#graphservicenextversion). Kiểm thử gọi thẳng: `KnownGraphsTest`.*

```java 52
void changing(long id) {
    turn(id, 1);
}
```

### `KnownGraphs.changed`

Gọi khi giao dịch đó đã xong, được hay không cũng vậy.

*Ai gọi: [`GraphService.nextVersion`](#graphservicenextversion). Kiểm thử gọi thẳng: `KnownGraphsTest`.*

```java 57
void changed(long id) {
    turn(id, -1);
}
```

### `KnownGraphs.turn`

Hai hàm trên khác nhau đúng một dấu: `+1` khi bắt đầu, `-1` khi xong.

*Ai gọi: [`KnownGraphs.changing`](#knowngraphschanging), [`KnownGraphs.changed`](#knowngraphschanged).*

```java 61
private void turn(long id, int more) {
    graphs.compute(id, (key, now) -> {
        Known before = now == null ? Known.NOTHING : now;
        return new Known(before.generation, before.turn + 1, before.changing + more, null);
    });
}
```

- **Dòng 64.** `before.turn + 1, before.changing + more, null`: `turn` tăng ở **cả hai đầu**, để ai đọc SQL vắt ngang một trong hai thời điểm đều bị loại. `changing` là số đếm chứ không phải đúng/sai, vì nhiều giao dịch có thể cùng xếp hàng đổi một đồ thị. `null` là quên ngay bản đang nhớ.

### `KnownGraphs.graphs`

```java 25
private final Map<Long, Known> graphs = new ConcurrentHashMap<>();
```

- **Dòng 25.** `private final Map<Long, Known> graphs`: `ConcurrentHashMap` cho hàng nghìn luồng đọc cùng lúc mà không phải chờ nhau.

### `KnownGraphs.generation`

```java 26
private final AtomicLong generation = new AtomicLong();
```

- **Dòng 26.** `private final AtomicLong generation`: Số "thế hệ" chung cho mọi đồ thị. Tăng nó lên là quên hết một lượt mà không phải xóa từng mục.

## `SpaceController.java`

*Controller, 105 dòng, `catalog/web/SpaceController.java`.*

Controller trong dự án này luôn mỏng: đọc yêu cầu, gọi service, xếp kết quả thành JSON. Không có câu `if` nào về nghiệp vụ. Đây là luật CHU-12, có kiểm thử canh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`SpaceService`](#spaceservicejava), [`Space`](luat-va-bang.md#spacejava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 27
@RestController
@RequestMapping(ApiPaths.SPACES)
class SpaceController {
    private final SpaceService spaces;
    private final PermissionService permissions;

    SpaceController(SpaceService spaces, PermissionService permissions) {
        this.spaces = spaces;
        this.permissions = permissions;
    }
```

- **Dòng 27.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 28.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.SPACES`.
- **Dòng 30.** `spaces`: [`SpaceService`](#spaceservicejava). Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong.
- **Dòng 31.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.

### `SpaceController.SpaceForm`

Những gì giao diện gửi lên khi tạo hoặc sửa. Khai báo ngay trong controller vì chỉ nơi này dùng.

```java 38
record SpaceForm(String name, String nickname, String description, Integer maxGraphNumber) {}
```

- **Dòng 38.** `Integer maxGraphNumber`: `Integer` viết hoa để phân biệt "không gửi" (null) với số 0. Giao diện gửi `max_graph_number`, Jackson tự nối với `maxGraphNumber`.

### `SpaceController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 40
@Allow.User
@GetMapping
Object page(@RequestParam(required = false) String query, Paging paging) {
    List<Space> found = Names.search(spaces.mine(), query, space -> space.name() + " " + space.nickname());
    return Page.cut(found, paging).map(this::view);
}
```

- **Dòng 40.** [`@Allow.User`](../annotation.md#allowuser) Chỉ người có tài khoản được gọi. Người khác nhận mã 403.
- **Dòng 41.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 42.** `@RequestParam(required = false) String query, Paging paging`: `Paging` không có annotation nào mà vẫn được điền: [`PagingArgument`](../web/http.md#pagingargumentjava) đọc `page_no` và `page_size` rồi tạo ra nó. [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 43.** `Names.search(spaces.mine(), query`: Tìm trong những không gian **người này được thấy**. Lọc quyền trước, tìm sau. Ghép tên kỹ thuật với tên hiển thị để gõ tên nào cũng ra.
- **Dòng 44.** `Page.cut(found, paging)`: Cắt lấy một trang rồi mới đổi sang JSON, nên hàm `view` (có hỏi SQL) chỉ chạy cho số dòng đang hiện.

### `SpaceController.names`

Bản gọn cho ô chọn không gian ở góc trên màn hình: chỉ tên, không số liệu.

*Địa chỉ: `GET /api/v1.3/graphspaces/list`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 47
@Allow.User
@GetMapping("/list")
Object names() {
    List<Space> mine = spaces.mine();
    return Map.of(
            "graphspaces",
            mine.stream().map(Space::name).toList(),
            "nicknames",
            mine.stream().collect(Collectors.toMap(Space::name, Space::nickname)));
}
```

- **Dòng 47.** [`@Allow.User`](../annotation.md#allowuser) Chỉ người có tài khoản được gọi. Người khác nhận mã 403.
- **Dòng 48.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/list`, tính tiếp từ địa chỉ gốc của controller.

### `SpaceController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 58
@Allow.SpaceMember
@GetMapping("/{space}")
Object get(@PathVariable String space) {
    return view(spaces.get(space));
}
```

- **Dòng 58.** [`@Allow.SpaceMember`](../annotation.md#allowspacemember) Chỉ thành viên của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 59.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{space}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 60.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`: Lấy từ phần `{…}` cùng tên trong địa chỉ.

### `SpaceController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 64
@Audit("Tạo không gian")
@Allow.SuperAdmin
@PostMapping
Object create(@RequestBody SpaceForm form) {
    about(form.name());
    return view(spaces.create(form.name(), form.nickname(), form.description(), form.maxGraphNumber()));
}
```

- **Dòng 64.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tạo không gian".
- **Dòng 65.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 66.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 67.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 68.** `about(form.name());`: Dặn nhật ký: việc này làm trên không gian tên đó. Bình thường nhật ký lấy tên từ địa chỉ web, nhưng địa chỉ của việc "tạo" chưa có tên không gian.

### `SpaceController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 72
@Audit("Sửa không gian")
@Allow.SpaceAdmin
@PutMapping("/{space}")
Object update(@PathVariable String space, @RequestBody SpaceForm form) {
    return view(spaces.update(space, form.nickname(), form.description(), form.maxGraphNumber()));
}
```

- **Dòng 72.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa không gian".
- **Dòng 73.** [`@Allow.SpaceAdmin`](../annotation.md#allowspaceadmin) Chỉ quản trị của không gian đó được gọi. Người khác nhận mã 403.
- **Dòng 74.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{space}`, tính tiếp từ địa chỉ gốc của controller.

### `SpaceController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 79
@Audit("Xóa không gian")
@Allow.SuperAdmin
@DeleteMapping("/{space}")
void delete(@PathVariable String space) {
    spaces.delete(space);
}
```

- **Dòng 79.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa không gian".
- **Dòng 80.** [`@Allow.SuperAdmin`](../annotation.md#allowsuperadmin) Chỉ quản trị hệ thống được gọi. Người khác nhận mã 403.
- **Dòng 81.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{space}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 82.** `void delete(`: Trả về `void` thì người gọi vẫn nhận JSON `{"status":200,"data":null}`, do [`EnvelopeAdvice`](../web/http.md#envelopeadvicejava) bọc lại.

### `SpaceController.view`

Đổi `Space` thành đúng hình dạng JSON mà giao diện đang chờ. Tách riêng vì tên trường trong JSON (`max_graph_number`) là lời hứa với giao diện, còn tên trong Java thì đổi lúc nào cũng được.

*Ai gọi: [`SpaceController.page`](#spacecontrollerpage), [`SpaceController.get`](#spacecontrollerget), [`SpaceController.create`](#spacecontrollercreate), [`SpaceController.update`](#spacecontrollerupdate).*

```java 86
private Map<String, Object> view(Space space) {
    return Map.of(
            "name",
            space.name(),
            "nickname",
            space.nickname(),
            "description",
            space.description(),
            "max_graph_number",
            space.maxGraphs(),
            "default",
            Space.DEFAULT.equals(space.name()),
            "auth",
            true,
            "create_time",
            space.createdAt(),
            "admin",
            permissions.admin(space.name()));
}
```

- **Dòng 103.** `permissions.admin(space.name())`: Người đang xem có phải quản trị của không gian này không. Giao diện dựa vào đây để hiện hoặc ẩn nút sửa. Ẩn nút chỉ cho tiện, việc chặn thật là ở nhãn `@Allow`.

## `SpaceService.java`

*Service, 114 dòng, `catalog/application/SpaceService.java`.*

Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong.

Tạo, sửa, xóa không gian. Không gian còn đồ thị thì không xóa được. Ví dụ dễ đọc nhất về một Service trong dự án, nên đọc trước các Service khác.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Lõi Spring: `ApplicationEventPublisher` (phát sự kiện cho ai đang nghe).

**Dùng của dự án:** [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`SpaceRoleService`](../auth/hop-dong.md#spaceroleservicejava), [`GraphCatalog`](hop-dong.md#graphcatalogjava), [`Space`](luat-va-bang.md#spacejava), [`SpaceDeleted`](hop-dong.md#spacedeletedjava), [`SpaceRepository`](luat-va-bang.md#spacerepositoryjava), [`LeadershipTaken`](../cluster/mot-may.md#leadershiptakenjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 24
@Service
public class SpaceService {
    static final int MOST_GRAPHS = 1000;

    private final SpaceRepository spaces;
    private final GraphCatalog graphs;
    private final SpaceRoleService roles;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    SpaceService(
            SpaceRepository spaces,
            GraphCatalog graphs,
            SpaceRoleService roles,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.spaces = spaces;
        this.graphs = graphs;
        this.roles = roles;
        this.permissions = permissions;
        this.events = events;
    }
```

- **Dòng 24.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 26.** `static final int MOST_GRAPHS = 1000;`: Không có chữ `private` để kiểm thử cùng package đọc được. Trần cứng: quản trị hệ thống cũng không đặt cao hơn được.
- **Dòng 28.** `spaces`: [`SpaceRepository`](luat-va-bang.md#spacerepositoryjava). Các không gian đồ thị.
- **Dòng 29.** `private final GraphCatalog graphs;`: Xin hợp đồng [`GraphCatalog`](hop-dong.md#graphcatalogjava) chứ không xin [`GraphService`](#graphservicejava), dù hai lớp nằm cùng module. Nhờ vậy nhìn vào đây là biết: phần không gian chỉ tra cứu đồ thị.
- **Dòng 30.** `roles`: [`SpaceRoleService`](../auth/hop-dong.md#spaceroleservicejava). Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa.
- **Dòng 31.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 32.** `private final ApplicationEventPublisher events;`: Loa phát tin của Spring. Phát xong không cần biết ai nghe.

### `SpaceService.onLeadershipTaken`

Lần chạy đầu thì tạo sẵn một không gian để dùng được ngay.

Lần đầu chạy, bảng `space` trống trơn. Hàm này tạo sẵn không gian "Mặc định" để người dùng vào là có chỗ làm việc.

*Ai gọi: Spring, khi có sự kiện.*

```java 48
@EventListener(LeadershipTaken.class)
@Transactional
void onLeadershipTaken() {
    if (spaces.findByName(Space.DEFAULT).isEmpty()) {
        spaces.save(new Space(null, Space.DEFAULT, "Mặc định", "", MOST_GRAPHS, LocalDateTime.now()));
        roles.spaceCreated(Space.DEFAULT);
    }
}
```

- **Dòng 48.** `@EventListener(LeadershipTaken.class)`: `LeadershipTaken` nghĩa là "máy này vừa thành máy chính". Chạy một máy thì tin này phát lúc khởi động. Không dùng `@PostConstruct` vì trong cụm nhiều máy, máy phụ không được ghi SQL. [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `value = LeadershipTaken`, ngay trong giao dịch của bên phát.
- **Dòng 49.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 51.** `if (spaces.findByName(Space.DEFAULT).isEmpty())`: Phải hỏi trước, vì hàm chạy lại mỗi lần khởi động. Hàm chạy nhiều lần mà kết quả như chạy một lần gọi là *idempotent*.
- **Dòng 53.** `roles.spaceCreated(Space.DEFAULT);`: Tạo sẵn hai vai trò hay dùng cho không gian.

### `SpaceService.mine`

Quản trị hệ thống thấy tất cả. Người khác chỉ thấy không gian mình là thành viên.

*Ai gọi: [`SpaceController.page`](#spacecontrollerpage), [`SpaceController.names`](#spacecontrollernames).*

```java 57
public List<Space> mine() {
    List<Space> all = spaces.findAllByOrderById();
    if (permissions.superAdmin()) {
        return all;
    }
    Set<String> mine = permissions.spaces();
    return all.stream().filter(space -> mine.contains(space.name())).toList();
}
```

- **Dòng 62.** `Set<String> mine = permissions.spaces();`: Hỏi quyền **một lần** rồi lọc trong bộ nhớ. Hỏi cho từng không gian thì 100 không gian là 100 câu SQL, lỗi hay gặp tên là *N+1*.

### `SpaceService.get`

*Ai gọi: [`GraphController.page`](#graphcontrollerpage), [`GraphController.view`](#graphcontrollerview), [`SpaceController.get`](#spacecontrollerget). Kiểm thử gọi thẳng: `GraphServiceTest`.*

```java 66
public Space get(String name) {
    return spaces.findByName(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
}
```

- **Dòng 67.** `orElseThrow(() -> missing(`: Không có thì ném lỗi. [`ApiErrors`](../web/http.md#apierrorsjava) sẽ đổi lỗi này thành mã 404 kèm đúng câu tiếng Việt đó.

### `SpaceService.create`

*Ai gọi: [`SpaceController.create`](#spacecontrollercreate). Kiểm thử gọi thẳng: `GraphServiceTest`.*

```java 70
@Transactional
public Space create(String name, String nickname, String description, Integer maxGraphs) {
    Names.code("không gian", name);
    if (spaces.findByName(name).isPresent()) {
        throw conflict("Đã có không gian '%s'", name);
    }
    roles.spaceCreated(name);
    return spaces.save(new Space(
            null,
            name,
            Names.display(nickname, name),
            Names.note(description),
            limit(maxGraphs),
            LocalDateTime.now()));
}
```

- **Dòng 70.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 72.** `Names.code("không gian", name);`: Tên kỹ thuật chỉ gồm chữ thường không dấu, số, gạch dưới, vì nó nằm trong địa chỉ web. Sai thì ném lỗi 400.
- **Dòng 73.** `if (spaces.findByName(name).isPresent())`: Báo trùng bằng câu dễ hiểu. Nếu hai người gửi cùng lúc và cùng lọt qua dòng này thì bảng SQL có `unique (name)` chặn nốt. `isPresent` của `Optional`: có giá trị không.
- **Dòng 77.** `return spaces.save(new Space(`: `id` là null nên Spring Data hiểu là thêm mới. Giá trị trả về đã có `id` do SQL cấp.
- **Dòng 80.** [`Names.display`](../shared/chung.md#namesdisplay): Tên để hiển thị.
- **Dòng 81.** [`Names.note`](../shared/chung.md#namesnote): Mô tả tự do, để trống cũng được.

### `SpaceService.update`

*Ai gọi: [`SpaceController.update`](#spacecontrollerupdate).*

```java 86
@Transactional
public Space update(String name, String nickname, String description, Integer maxGraphs) {
    Space old = spaces.lock(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
    return spaces.save(new Space(
            old.id(),
            name,
            Names.display(nickname, old.nickname()),
            description == null ? old.description() : Names.note(description),
            maxGraphs == null || !permissions.superAdmin() ? old.maxGraphs() : limit(maxGraphs),
            old.createdAt()));
}
```

- **Dòng 86.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 88.** `Space old = spaces.lock(name)`: Giữ dòng này trước khi đọc. Hai người cùng sửa thì người sau thấy bản người trước đã lưu, không đè mất.
- **Dòng 92.** `Names.display(nickname, old.nickname())`: Để trống thì giữ tên cũ.
- **Dòng 93.** `description == null ? old.description()`: Phân biệt "không gửi" (giữ cũ) với "gửi chuỗi rỗng" (xóa mô tả).
- **Dòng 94.** `!permissions.superAdmin() ? old.maxGraphs()`: Quản trị không gian sửa được tên, nhưng không tự nâng giới hạn của mình lên được. Họ gửi số khác thì lặng lẽ bỏ qua.

### `SpaceService.delete`

Thứ tự kiểm tra có chủ ý: cái nào rẻ và chắc chắn sai thì hỏi trước.

*Ai gọi: [`SpaceController.delete`](#spacecontrollerdelete). Kiểm thử gọi thẳng: `GraphServiceTest`.*

```java 98
@Transactional
public void delete(String name) {
    check(!Space.DEFAULT.equals(name), "Không xóa được không gian mặc định");
    Space space = spaces.lock(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
    check(graphs.count(name) == 0, "Không gian còn đồ thị, hãy xóa hết đồ thị trước");
    spaces.deleteById(space.id());
    roles.spaceDeleted(name);
    events.publishEvent(new SpaceDeleted(name));
}
```

- **Dòng 98.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 100.** `check(!Space.DEFAULT.equals(name)`: Viết hằng số đứng trước để `name` có null cũng không vỡ.
- **Dòng 102.** `check(graphs.count(name) == 0`: Đếm **sau khi** đã giữ dòng không gian. [`GraphService.add`](#graphserviceadd) cũng phải giữ chính dòng đó, nên không ai tạo thêm được đồ thị vào giữa lúc đếm và lúc xóa.
- **Dòng 105.** `events.publishEvent(new SpaceDeleted(name));`: Báo cho module khác dọn: mẫu schema, nguồn dữ liệu, bản sao lưu.

### `SpaceService.limit`

*Ai gọi: [`SpaceService.create`](#spaceservicecreate), [`SpaceService.update`](#spaceserviceupdate).*

```java 108
private static int limit(Integer wanted) {
    if (wanted == null || wanted <= 0) {
        return MOST_GRAPHS;
    }
    return Math.min(wanted, MOST_GRAPHS);
}
```

- **Dòng 109.** `if (wanted == null || wanted <= 0)`: Không nói gì, hoặc nói số vô nghĩa, thì cho mức cao nhất.
- **Dòng 112.** `min` của `Math`: lấy số nhỏ hơn.

## `GraphVariableController.java`

*Controller, 61 dòng, `catalog/web/GraphVariableController.java`.*

Địa chỉ API để xem, đặt và xóa biến của đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphService`](#graphservicejava), [`GraphVariableService`](#graphvariableservicejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 17
@RestController
@RequestMapping(ApiPaths.GRAPH + "/variables")
class GraphVariableController {
    private final GraphService graphs;
    private final GraphVariableService variables;

    GraphVariableController(GraphService graphs, GraphVariableService variables) {
        this.graphs = graphs;
        this.variables = variables;
    }
```

- **Dòng 17.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 18.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/variables"`.
- **Dòng 20.** `graphs`: [`GraphService`](#graphservicejava). Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung `KnownGraphs`.
- **Dòng 21.** `variables`: [`GraphVariableService`](#graphvariableservicejava). Biến tự đặt gắn với đồ thị, ví dụ người phụ trách hay ngày nhập dữ liệu gần nhất.

### `GraphVariableController.VariableForm`

- `data`: chữ, số, đúng/sai, danh sách hoặc đối tượng JSON

```java 29
record VariableForm(Object data) {}
```

- **Dòng 29.** `record VariableForm(Object data)`: Kiểu `Object` để nhận bất cứ JSON nào: chữ thành `String`, số thành `Integer`, danh sách thành `List`, đối tượng thành `Map`. Giao diện gửi lên dạng `{"data": 2026}`.

### `GraphVariableController.all`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/variables`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 31
@Allow.GraphReader
@GetMapping
Object all(@PathVariable String space, @PathVariable String graph) {
    return variables.all(graphs.get(space, graph));
}
```

- **Dòng 31.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 32.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 33.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 34.** `return variables.all(graphs.get(space, graph));`: Đọc từ trong ra: tìm đồ thị theo tên, rồi lấy mọi biến. Mọi hàm trong file đều theo mẫu này.

### `GraphVariableController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/variables/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này; và [`GraphVariableController.put`](#graphvariablecontrollerput).*

```java 37
@Allow.GraphReader
@GetMapping("/{name}")
Object get(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    return Map.of(name, variables.get(graphs.get(space, graph), name));
}
```

- **Dòng 37.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 38.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

### `GraphVariableController.put`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/variables/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Audit("Đặt biến của đồ thị")
@Allow.GraphKeeper
@PutMapping("/{name}")
Object put(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String name,
        @RequestBody VariableForm form) {
    variables.put(graphs.get(space, graph), name, form.data());
    return get(space, graph, name);
}
```

- **Dòng 43.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đặt biến của đồ thị".
- **Dòng 44.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 45.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 50.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 51.** [`GraphVariableService.put`](#graphvariableserviceput): Đặt giá trị, có rồi thì thay.
- **Dòng 52.** `return get(space, graph, name);`: Đọc lại sau khi ghi, để giao diện nhận đúng thứ đã được lưu. Gọi thẳng hàm `get` trong cùng lớp thì nhãn quyền của `get` không chạy lại, nhưng ai qua được `GraphKeeper` thì chắc chắn cũng đọc được.

### `GraphVariableController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/variables/{name}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit("Xóa biến của đồ thị")
@Allow.GraphKeeper
@DeleteMapping("/{name}")
void delete(@PathVariable String space, @PathVariable String graph, @PathVariable String name) {
    variables.delete(graphs.get(space, graph), name);
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa biến của đồ thị".
- **Dòng 56.** [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{name}`, tính tiếp từ địa chỉ gốc của controller.

## `GraphVariableService.java`

*Service, 99 dòng, `catalog/application/GraphVariableService.java`.*

Biến tự đặt gắn với đồ thị, ví dụ người phụ trách hay ngày nhập dữ liệu gần nhất. Không phải đỉnh, không phải cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`GraphVariables`](hop-dong.md#graphvariablesjava), [`GraphVariable`](luat-va-bang.md#graphvariablejava), [`GraphCloned`](hop-dong.md#graphclonedjava), [`GraphDeleted`](hop-dong.md#graphdeletedjava), [`Graph`](hop-dong.md#graphjava), [`GraphVariableRepository`](luat-va-bang.md#graphvariablerepositoryjava), [`GraphVersion`](hop-dong.md#graphversionjava).

### Khai báo

```java 23
@Service
public class GraphVariableService implements GraphVariables {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int LONGEST_NAME = 128;
    private static final int LONGEST_VALUE = 64 * 1024;
    private static final int MOST = 1000;

    private final GraphVariableRepository variables;
    private final GraphVersion versions;

    GraphVariableService(GraphVariableRepository variables, GraphVersion versions) {
        this.variables = variables;
        this.versions = versions;
    }
```

- **Dòng 23.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 24.** `implements`: [`GraphVariables`](hop-dong.md#graphvariablesjava) (Các biến của đồ thị: tên và giá trị do người dùng đặt).
- **Dòng 25.** `private static final JsonMapper JSON`: Một bộ đọc viết JSON dùng chung. Tạo nó tốn công nên chỉ tạo một lần, và nhiều luồng dùng chung vẫn an toàn. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 26.** `LONGEST_NAME = 128;`: Khớp với `varchar(128)` trong bảng SQL. Kiểm ở đây để người dùng nhận câu báo lỗi dễ hiểu, thay vì lỗi của SQL.
- **Dòng 27.** `LONGEST_VALUE = 64 * 1024;`: 64 nghìn ký tự. Viết phép nhân để đọc là hiểu, trình biên dịch tính sẵn.
- **Dòng 28.** `MOST = 1000;`: Chặn việc dùng biến làm nơi chứa dữ liệu. Dữ liệu thì phải nằm ở đỉnh và cạnh.
- **Dòng 30.** `variables`: [`GraphVariableRepository`](luat-va-bang.md#graphvariablerepositoryjava). Các biến có tên mà người dùng lưu kèm một đồ thị.
- **Dòng 31.** `private final GraphVersion versions;`: Mượn khóa của đồ thị.

### `GraphVariableService.all`

*Làm theo lời hứa của [`GraphVariables.all`](hop-dong.md#graphvariablesjava). Ai gọi: [`GraphVariableController.all`](#graphvariablecontrollerall), [`GraphSnapshots.capture`](../operations/sao-luu.md#graphsnapshotscapture). Kiểm thử gọi thẳng: `BackupTest`.*

```java 38
@Override
public Map<String, Object> all(Graph graph) {
    Map<String, Object> all = new LinkedHashMap<>();
    variables
            .findByGraphIdOrderByName(graph.id())
            .forEach(one -> all.put(one.name(), JSON.readValue(one.content(), Object.class)));
    return all;
}
```

- **Dòng 38.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 40.** `new LinkedHashMap<>()`: Giữ thứ tự thêm vào, mà câu SQL đã xếp theo tên, nên giao diện hiện biến theo vần.
- **Dòng 43.** Đổi chuỗi JSON trong cột trở lại thành giá trị Java. `Object.class` nghĩa là: ra kiểu gì thì tùy nội dung. `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `GraphVariableService.get`

*Làm theo lời hứa của [`GraphVariables.get`](hop-dong.md#graphvariablesjava). Ai gọi: [`GraphVariableController.get`](#graphvariablecontrollerget).*

```java 47
@Override
public Object get(Graph graph, String name) {
    return JSON.readValue(find(graph, name).content(), Object.class);
}
```

### `GraphVariableService.put`

Chuyện gì xảy ra khi bạn đặt biến `nam_du_lieu` bằng 2026, từng bước:

*Làm theo lời hứa của [`GraphVariables.put`](hop-dong.md#graphvariablesjava). Ai gọi: [`GraphVariableService.replace`](#graphvariableservicereplace), [`GraphVariableController.put`](#graphvariablecontrollerput).*

```java 52
@Transactional
@Override
public void put(Graph graph, String name, Object value) {
    check(
            !name.isBlank() && name.length() <= LONGEST_NAME,
            "Tên biến không được để trống và dài tối đa %d ký tự",
            LONGEST_NAME);
    check(value != null, "Biến '%s' chưa có giá trị", name);
    String content = JSON.writeValueAsString(value);
    check(content.length() <= LONGEST_VALUE, "Giá trị của biến '%s' dài quá %d ký tự", name, LONGEST_VALUE);
    versions.nextVersion(graph.id());
    Long id = variables
            .findByGraphIdAndName(graph.id(), name)
            .map(GraphVariable::id)
            .orElse(null);
    check(id != null || variables.countByGraphId(graph.id()) < MOST, "Mỗi đồ thị có tối đa %d biến", MOST);
    variables.save(new GraphVariable(id, graph.id(), name, content));
}
```

- **Dòng 52.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 55.** `check(`: Điều kiện đầu là điều **phải đúng**. Sai thì ném lỗi 400 kèm câu ở sau, `%d` được thay bằng 128.
- **Dòng 59.** `check(value != null`: Gửi `{"data": null}` hoặc quên hẳn `data` đều dừng ở đây.
- **Dòng 60.** `String content = JSON.writeValueAsString(value);`: `2026` thành chuỗi `2026`, `"An"` thành `"An"` có cả ngoặc kép. `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.
- **Dòng 61.** `check(content.length() <= LONGEST_VALUE`: Đo độ dài sau khi đã thành JSON, vì đó mới là thứ được lưu.
- **Dòng 62.** `versions.nextVersion(graph.id());`: Giữ đồ thị cho riêng mình. Dùng nhờ khóa của đồ thị, vì hai dòng dưới đều là "đọc rồi mới ghi": không khóa thì hai người cùng thêm biến thứ 1000 và cả hai đều lọt.
- **Dòng 65.** `.map(GraphVariable::id)`: Có biến tên này rồi thì lấy `id` của nó, chưa có thì null. Đây là cách làm "có thì sửa, chưa có thì thêm". `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.
- **Dòng 66.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.
- **Dòng 67.** `check(id != null || variables.countByGraphId`: Sửa biến cũ (`id != null`) thì không cần đếm. Nhờ `||`, vế sau chỉ chạy khi thêm mới, đỡ một câu SQL.
- **Dòng 68.** `id` null thì Spring Data chạy `insert`, có `id` thì chạy `update`.

### `GraphVariableService.delete`

*Làm theo lời hứa của [`GraphVariables.delete`](hop-dong.md#graphvariablesjava). Ai gọi: [`GraphVariableController.delete`](#graphvariablecontrollerdelete).*

```java 71
@Transactional
@Override
public void delete(Graph graph, String name) {
    variables.deleteById(find(graph, name).id());
}
```

- **Dòng 71.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 74.** `find(graph, name).id()`: Không có biến này thì `find` ném lỗi 404 trước khi tới việc xóa.

### `GraphVariableService.replace`

*Làm theo lời hứa của [`GraphVariables.replace`](hop-dong.md#graphvariablesjava). Ai gọi: [`GraphSnapshots.replace`](../operations/sao-luu.md#graphsnapshotsreplace). Kiểm thử gọi thẳng: `BackupTest`.*

```java 77
@Transactional
@Override
public void replace(Graph graph, Map<String, Object> values) {
    variables.deleteByGraph(graph.id());
    values.forEach((name, value) -> put(graph, name, value));
}
```

- **Dòng 77.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 81.** `values.forEach((name, value) -> put(graph, name, value));`: Gọi `put` của chính lớp này nên không qua lớp vỏ của Spring, nhãn `@Transactional` trên `put` không mở thêm giao dịch. Không sao, vì hàm `replace` đã mở sẵn một cái. `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `GraphVariableService.onGraphCloned`

*Ai gọi: Spring, khi có sự kiện.*

```java 84
@EventListener
void onGraphCloned(GraphCloned event) {
    variables.saveAll(variables.findByGraphIdOrderByName(event.source().id()).stream()
            .map(one -> new GraphVariable(null, event.copy().id(), one.name(), one.content()))
            .toList());
}
```

- **Dòng 84.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphCloned`, ngay trong giao dịch của bên phát.
- **Dòng 86.** `saveAll` của `ListCrudRepository`: lưu nhiều dòng.
- **Dòng 87.** `new GraphVariable(null, event.copy().id()`: `id` null để SQL cấp số mới, `graphId` là của bản chép. Tên và nội dung giữ nguyên.

### `GraphVariableService.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 91
@EventListener
void onGraphDeleted(GraphDeleted event) {
    variables.deleteByGraph(event.graph().id());
}
```

- **Dòng 91.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `GraphVariableService.find`

*Ai gọi: [`GraphVariableService.get`](#graphvariableserviceget), [`GraphVariableService.delete`](#graphvariableservicedelete).*

```java 96
private GraphVariable find(Graph graph, String name) {
    return variables.findByGraphIdAndName(graph.id(), name).orElseThrow(() -> missing("Không có biến '%s'", name));
}
```

## `StoreCleaner.java`

*Bean, 36 dòng, `catalog/application/StoreCleaner.java`.*

Xóa thư mục của những kho đã bỏ. Danh sách nằm trong SQL nên ứng dụng tắt giữa chừng thì lần sau vẫn xóa tiếp.

Mẫu này tên là *deferred cleanup*, cùng họ với *Outbox*: việc cần làm được ghi vào SQL cùng giao dịch với lý do của nó, rồi một việc chạy ngầm làm dần.

**Mượn từ thư viện**

- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).

**Dùng của dự án:** [`UnusedStore`](luat-va-bang.md#unusedstorejava), [`UnusedStoreRepository`](luat-va-bang.md#unusedstorerepositoryjava), [`GraphStores`](../store/kho.md#graphstoresjava), [`StoreException`](../store/kho.md#storeexceptionjava).

### Khai báo

```java 13
@Component
class StoreCleaner {
    private static final Logger LOG = LoggerFactory.getLogger(StoreCleaner.class);

    private final UnusedStoreRepository unused;
    private final GraphStores stores;

    StoreCleaner(UnusedStoreRepository unused, GraphStores stores) {
        this.unused = unused;
        this.stores = stores;
    }
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `private static final Logger LOG`: Nơi ghi nhật ký. Dòng nào do lớp này ghi sẽ mang tên lớp, dễ lọc. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 17.** `unused`: [`UnusedStoreRepository`](luat-va-bang.md#unusedstorerepositoryjava). Các kho dữ liệu không còn đồ thị nào dùng, chờ được xóa khỏi ổ đĩa.
- **Dòng 18.** `stores`: [`GraphStores`](../store/kho.md#graphstoresjava). Mở, tạo và xóa kho dữ liệu.

### `StoreCleaner.clean`

*Ai gọi: bộ hẹn giờ của Spring.*

```java 25
@Scheduled(fixedDelayString = "${graph.store.clean-every:30s}")
void clean() {
    for (UnusedStore old : unused.findAll()) {
        try {
            stores.delete(old.store());
            unused.deleteById(old.id());
        } catch (StoreException e) {
            LOG.warn("Chưa xóa được kho {}, sẽ thử lại sau", old.store(), e);
        }
    }
}
```

- **Dòng 25.** [`@Scheduled`](../annotation.md#scheduled) Tự chạy lại sau khi lần trước xong 30 giây, đổi được bằng cài đặt `graph.store.clean-every`.
- **Dòng 27.** `for (UnusedStore old : unused.findAll())`: Thường danh sách trống nên hàm xong ngay, chạy 30 giây một lần cũng không tốn gì.
- **Dòng 29.** `stores.delete(old.store());`: Xóa thư mục **trước**, xóa dòng trong sổ sau. Mất điện ở giữa thì lần sau xóa lại một thư mục không còn, vô hại. Đảo thứ tự thì thư mục nằm lại mãi mãi mà không ai biết.
- **Dòng 31.** `} catch (StoreException e) {`: Bắt lỗi **bên trong** vòng lặp: một thư mục không xóa được (trên Windows hay gặp khi file đang mở) thì các thư mục khác vẫn được dọn. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 32.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.

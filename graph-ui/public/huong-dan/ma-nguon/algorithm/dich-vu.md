# API, dịch vụ và tham số

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`algorithm/package-info.java`](#algorithmpackage-infojava) | Khai báo package | Thuật toán đồ thị. |
| [`AlgorithmController.java`](#algorithmcontrollerjava) | Controller | Địa chỉ `oltp` và `olap` lấy theo HugeGraph. |
| [`SimilarController.java`](#similarcontrollerjava) | Controller | Hai địa chỉ của chức năng "Tìm mục giống": tính vector cho cả đồ thị, và hỏi những đỉnh giống một đỉnh. |
| [`AlgorithmService.java`](#algorithmservicejava) | Service | Chạy thuật toán và xem kết quả. |
| [`AlgorithmTask.java`](#algorithmtaskjava) | Bean | Chạy một thuật toán trên toàn đồ thị rồi lưu kết quả dưới số hiệu của tác vụ. |
| [`SimilarService.java`](#similarservicejava) | Service | Tìm đỉnh giống một đỉnh cho trước, bằng các vector mà thuật toán `AlgorithmResults.VECTORS` đã tính. |
| [`StartVertices.java`](#startverticesjava) | Bean | Hiểu tên ở những ô chọn đỉnh. |
| [`AlgorithmParameters.java`](#algorithmparametersjava) | Lớp | Tham số của một lần chạy. |

## `algorithm/package-info.java`

Thuật toán đồ thị.

Các thư mục:
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `domain`: luật và dữ liệu riêng của miền, chỉ là Java
- `oltp`: đi từ vài đỉnh và trả lời ngay; `oltp.engine` là cách đi mà mọi thuật toán loại này dùng chung
- `olap`: tính trên toàn đồ thị ở nền, chia theo loại câu hỏi: `centrality` đỉnh nào quan trọng, `community` đỉnh nào cùng nhóm, `path` đường đi, `structure` hình dạng chung, `embedding` mỗi đỉnh một vector; `olap.engine` nạp đồ thị vào bộ nhớ và chia việc cho nhiều luồng
- `similar`: dùng các vector đó để tìm đỉnh giống nhau và nói rõ giống ở đâu

Đọc mã thì bắt đầu từ đây. Chạy PageRank:
- `web.AlgorithmController` gọi `application.AlgorithmService`, vốn gửi một tác vụ nền
- `application.AlgorithmTask` chạy trên luồng của `task`, tìm thuật toán theo tên trong `olap.engine.GlobalAlgorithms`
- `olap.centrality.PageRank` nạp đồ thị qua `olap.engine.AlgorithmRun` rồi tính
- kết quả ghi vào kho qua `AlgorithmResults`

Bài thử đi hết đường đó: `algorithm/olap/GlobalAlgorithmsTest`, `algorithm/oltp/LocalAlgorithmsTest`.

```java 31
@ApplicationModule(
        allowedDependencies = {
            "query::api",
            "query::model",
            "execution::api",
            "execution::session",
            "execution::traversal",
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "task::api",
            "task::event",
            "task::model",
            "catalog::api",
            "catalog::model",
            "auth::api",
            "web::api",
            "shared::paging",
            "shared::error"
        })
package vn.graphplatform.algorithm;
```

- **Dòng 31.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `query::api`, `query::model`, `execution::api`, `execution::session`, `execution::traversal`, `graphdata::api`, `graphdata::model`, `schema::model`, `task::api`, `task::event`, `task::model`, `catalog::api`, `catalog::model`, `auth::api`, `web::api`, `shared::paging`, `shared::error`.

## `AlgorithmController.java`

*Controller, 135 dòng, `algorithm/web/AlgorithmController.java`.*

Địa chỉ `oltp` và `olap` lấy theo HugeGraph. *OLTP* là hỏi ngắn trả lời ngay, *OLAP* là phân tích trên toàn bộ dữ liệu.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `BufferedWriter` (ghi chữ từng cục lớn cho nhanh), `IOException` (lỗi đọc ghi), `OutputStream` (dòng byte để ghi), `OutputStreamWriter` (đổi chữ thành byte rồi ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`), `Writer` (dòng chữ để ghi).
- Bảng mã chữ: `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Spring MVC: `ContentDisposition` (tên file khi tải xuống), `HttpHeaders` (phần đầu của yêu cầu hoặc câu trả lời), `MediaType` (kiểu nội dung như JSON), `ResponseEntity` (câu trả lời kèm mã và phần đầu), `StreamingResponseBody` (gửi file lớn dần dần, không giữ hết trong bộ nhớ).

**Dùng của dự án:** [`AlgorithmService`](#algorithmservicejava), [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 33
@RestController
@RequestMapping(ApiPaths.GRAPH + "/algorithms")
class AlgorithmController {
    private final GraphCatalog graphs;
    private final AlgorithmService algorithms;

    AlgorithmController(GraphCatalog graphs, AlgorithmService algorithms) {
        this.graphs = graphs;
        this.algorithms = algorithms;
    }
```

- **Dòng 33.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 34.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/algorithms"`.
- **Dòng 36.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 37.** `algorithms`: [`AlgorithmService`](#algorithmservicejava). Chạy thuật toán và xem kết quả.
- **Dòng 39.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 40.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AlgorithmController.run`

Thuật toán đi từ vài đỉnh, trả lời ngay.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/oltp/{algorithm}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Audit(value = "Chạy thuật toán", often = true)
@Allow.GraphRunner
@PostMapping("/oltp/{algorithm}")
Object run(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String algorithm,
        @RequestBody Map<String, Object> params) {
    return algorithms.run(graphs.get(space, graph), algorithm, params);
}
```

- **Dòng 45.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy thuật toán". `often = true`: xảy ra rất nhiều nên gom lại rồi mới ghi.
- **Dòng 46.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/oltp/{algorithm}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 49.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`, `algorithm`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 52.** [`@RequestBody`](../annotation.md#requestbody) trên `params`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `AlgorithmController.submit`

Thuật toán trên toàn đồ thị, chạy ở nền.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/olap/{algorithm}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 57
@Audit("Chạy thuật toán ở nền")
@Allow.GraphRunner
@PostMapping("/olap/{algorithm}")
Object submit(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable String algorithm,
        @RequestBody Map<String, Object> params) {
    return Map.of(
            "task_id",
            algorithms.submit(graphs.get(space, graph), algorithm, params).id());
}
```

- **Dòng 57.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy thuật toán ở nền".
- **Dòng 58.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 59.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/olap/{algorithm}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 65.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `AlgorithmController.runs`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/olap`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 70
@Allow.GraphReader
@GetMapping("/olap")
Object runs(@PathVariable String space, @PathVariable String graph, Paging paging) {
    return algorithms.runs(graphs.get(space, graph), paging);
}
```

- **Dòng 70.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 71.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/olap`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 73.** [`AlgorithmService.runs`](#algorithmserviceruns): Các lần chạy thuật toán trên toàn đồ thị, mới đứng trước.

### `AlgorithmController.run (2)`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/olap/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 76
@Allow.GraphReader
@GetMapping("/olap/{id}")
Object run(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    return algorithms.run(graphs.get(space, graph), id);
}
```

- **Dòng 76.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 77.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/olap/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 79.** [`AlgorithmService.run`](#algorithmservicerun-2): Một lần chạy: tham số, tiến độ, và khi xong thì có tóm tắt cùng số dòng kết quả.

### `AlgorithmController.rows`

- `label`: chỉ lấy các đỉnh loại này, để thành phố không chen vào bảng xếp hạng người. Bỏ trống thì lấy hết

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/olap/{id}/rows`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 83
@Allow.GraphReader
@GetMapping("/olap/{id}/rows")
Object rows(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable long id,
        @RequestParam(required = false) String label,
        Paging paging) {
    return algorithms.rows(graphs.get(space, graph), id, label, paging);
}
```

- **Dòng 83.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 84.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/olap/{id}/rows`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 89.** [`@RequestParam`](../annotation.md#requestparam) trên `label`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 91.** [`AlgorithmService.rows`](#algorithmservicerows): Một trang kết quả, kèm hình của các đỉnh có trong trang đó.

### `AlgorithmController.csv`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/olap/{id}/csv`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 94
@Allow.GraphReader
@GetMapping("/olap/{id}/csv")
ResponseEntity<StreamingResponseBody> csv(
        @PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph found = graphs.get(space, graph);
    String name = found.name() + "-" + algorithms.run(found, id).get("algorithm") + "-" + id + ".csv";
    StreamingResponseBody body = out -> writeResult(found, id, out);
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

- **Dòng 94.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 95.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/olap/{id}/csv`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 99.** `algorithms.run(found, id).get("algorithm")`: Gọi trước khi bắt đầu gửi, nên kết quả không có thì vẫn kịp trả lỗi 404.
- **Dòng 100.** Spring gọi hàm này sau, khi đã gửi phần đầu của câu trả lời. File được viết thẳng ra mạng, không dựng sẵn trong bộ nhớ. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AlgorithmController.writeResult`

*Ai gọi: [`AlgorithmController.csv`](#algorithmcontrollercsv).*

```java 112
private void writeResult(Graph graph, long id, OutputStream out) throws IOException {
    Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
    // Excel cần dấu này để hiểu file là UTF-8.
    writer.write('\uFEFF');
    algorithms.export(graph, id, cells -> write(writer, cells));
    writer.flush();
}
```

- **Dòng 116.** [`AlgorithmService.export`](#algorithmserviceexport): Đưa hết kết quả ra để ghi thành bảng, từng dòng một, dòng đầu là tên cột.

### `AlgorithmController.cell`

Ô bắt đầu bằng những dấu này bị Excel coi là công thức và chạy luôn, nên thêm dấu nháy để nó chỉ là chữ.

*Ai gọi: [`AlgorithmController.write`](#algorithmcontrollerwrite). Kiểm thử gọi thẳng: `CsvCellTest`.*

```java 121
static String cell(String text) {
    boolean formula = !text.isEmpty()
            && "=+-@\t\r".indexOf(text.charAt(0)) >= 0
            && !text.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?");
    return '"' + (formula ? "'" : "") + text.replace("\"", "\"\"") + '"';
}
```

- **Dòng 123.** `"=+-@\t\r".indexOf(text.charAt(0)) >= 0`: Lỗ hổng *CSV injection*: một người tên `=HYPERLINK(…)` thì Excel của người mở file sẽ chạy công thức đó.
- **Dòng 124.** `!text.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?")`: Số âm thì được giữ nguyên, để vẫn tính toán được. `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 125.** `text.replace("\"", "\"\"")`: Trong CSV, dấu nháy kép bên trong ô được viết hai lần. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `AlgorithmController.write`

*Ai gọi: [`AlgorithmController.writeResult`](#algorithmcontrollerwriteresult).*

```java 128
private static void write(Writer writer, List<String> cells) {
    try {
        writer.write(cells.stream().map(AlgorithmController::cell).collect(Collectors.joining(",", "", "\r\n")));
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 130.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`AlgorithmController.cell`](#algorithmcontrollercell): Ô bắt đầu bằng những dấu này bị Excel coi là công thức và chạy luôn, nên thêm dấu nháy để nó chỉ là chữ. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 131.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

## `SimilarController.java`

*Controller, 42 dòng, `algorithm/web/SimilarController.java`.*

Hai địa chỉ của chức năng "Tìm mục giống": tính vector cho cả đồ thị, và hỏi những đỉnh giống một đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`SimilarService`](#similarservicejava), [`SimilarResult`](giong-nhau.md#similarresultjava), [`SimilarityAspect`](giong-nhau.md#similarityaspectjava), [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`ApiPaths`](../web/http.md#apipathsjava).

### Khai báo

```java 16
@RestController
@RequestMapping(ApiPaths.GRAPH + "/algorithms/similar")
class SimilarController {
    private final GraphCatalog graphs;
    private final SimilarService similar;

    SimilarController(GraphCatalog graphs, SimilarService similar) {
        this.graphs = graphs;
        this.similar = similar;
    }
```

- **Dòng 16.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 17.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/algorithms/similar"`.
- **Dòng 19.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 20.** `similar`: [`SimilarService`](#similarservicejava). Tìm đỉnh giống một đỉnh cho trước, bằng các vector mà thuật toán `AlgorithmResults.VECTORS` đã tính.

### `SimilarController.find`

Những đỉnh giống một đỉnh cho trước. Phải chạy thuật toán `fastrp` trước, một lần cho cả đồ thị.

- `by`: các mặt cần so: RELATIONS, ACTIVITY, TRAITS. Bỏ trống là hai mặt đầu

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/algorithms/similar`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 32
@Allow.GraphReader
@GetMapping
SimilarResult find(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String vertex,
        @RequestParam(defaultValue = "") List<SimilarityAspect> by,
        @RequestParam(defaultValue = "10") int limit) {
    return similar.find(graphs.get(space, graph), vertex, by, limit);
}
```

- **Dòng 32.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 33.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 35.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 37.** [`@RequestParam`](../annotation.md#requestparam) trên `vertex`: Lấy từ phần sau dấu `?`.
- **Dòng 38.** `List<SimilarityAspect> by`: Spring tự đổi `by=RELATIONS,TRAITS` thành danh sách `enum`. Viết sai tên thì tự trả 400. [`@RequestParam`](../annotation.md#requestparam) trên `by`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 39.** [`@RequestParam`](../annotation.md#requestparam) trên `limit`: Lấy từ phần sau dấu `?`, không gửi thì là `10`.

## `AlgorithmService.java`

*Service, 297 dòng, `algorithm/application/AlgorithmService.java`.*

Chạy thuật toán và xem kết quả. Thuật toán trên toàn đồ thị là tác vụ nền, xem `AlgorithmTask`.

Cửa chính của module. Hai kiểu chạy đi hai đường: từ vài đỉnh thì `run` trả lời ngay, trên toàn đồ thị thì `submit` gửi việc ra nền.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithmsjava), [`LocalAlgorithms`](may-duyet.md#localalgorithmsjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`AlgorithmResults.Head`](../graphdata/hop-dong.md#algorithmresultsjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`QueryJournal`](../query/hop-dong.md#queryjournaljava), [`Language`](../query/hop-dong.md#languagejava), [`Values`](../schema/kieu.md#valuesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`TasksDeleted`](../task/tac-vu.md#tasksdeletedjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 35
@Service
public class AlgorithmService {
    /** Vẽ kèm mỗi đỉnh tối đa ngần này đỉnh trong danh sách của nó. */
    private static final int MOST_BESIDE = 10;

    private static final int LARGEST_PAGE = 100;
    private static final int CHUNK = 5000;
    /**
     * Lọc theo loại thì chỉ xét chừng này dòng đầu, để một loại hiếm trong đồ thị cả triệu đỉnh không bắt người xem chờ
     * lâu.
     */
    private static final long LOOK_THROUGH = 200_000;
```

- **Dòng 35.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 38.** `private static final int MOST_BESIDE = 10;`: Kết quả "các đỉnh giống nó" có thể dài cả trăm. Vẽ hết thì hình thành cuộn len. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 46.** `private static final long LOOK_THROUGH = 200_000;`: Giới hạn số dòng phải lật khi lọc theo loại.
- **Dòng 51.** `local`: [`LocalAlgorithms`](may-duyet.md#localalgorithmsjava). Mọi thuật toán đi từ vài đỉnh.
- **Dòng 52.** `global`: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithmsjava). Mọi thuật toán tính trên toàn đồ thị.
- **Dòng 53.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 54.** `log`: [`QueryJournal`](../query/hop-dong.md#queryjournaljava). Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử.
- **Dòng 55.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 56.** `results`: [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava). Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị.
- **Dòng 57.** `starts`: [`StartVertices`](#startverticesjava). Hiểu tên ở những ô chọn đỉnh.
- **Dòng 58.** `json`: đọc và viết JSON.

### `AlgorithmService.Rows`

- `total`: số dòng đã biết chắc là có. Chưa xem hết thì nhiều hơn trang này một dòng, đủ để mở trang sau

```java 49
private record Rows(List<Row> records, long total) {}
```

- **Dòng 49.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AlgorithmService.run`

*Ai gọi: [`AlgorithmController.run`](#algorithmcontrollerrun).*

```java 79
public Map<String, Object> run(Graph graph, String algorithm, Map<String, Object> params) {
    local.check(algorithm);
    String content = content(algorithm, params);
    return log.record(
            graph,
            Language.ALGORITHM,
            content,
            cost -> runner.runNow(graph, content, view -> {
                cost.of(view);
                return local.run(view, algorithm, starts.resolve(view, params));
            }));
}
```

- **Dòng 80.** `local.check(algorithm);`: Sai tên thì báo ngay, trước khi ghi lịch sử hay xếp hàng.
- **Dòng 82.** [`QueryJournal.record`](../query/hop-dong.md#queryjournaljava): Làm `work` rồi ghi lại là được hay không được, mất bao lâu và đọc bao nhiêu.
- **Dòng 86.** [`ExecutionService.runNow`](../execution/hop-dong.md#executionservicejava): Chạy ngay và chờ kết quả. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 88.** `starts.resolve(view, params)`: Người dùng gõ "An" thay vì `1:An`. Đổi tên thành ID trong cùng lần đọc với lúc chạy.

### `AlgorithmService.submit`

*Ai gọi: [`AlgorithmController.submit`](#algorithmcontrollersubmit).*

```java 92
public Task submit(Graph graph, String algorithm, Map<String, Object> params) {
    global.check(algorithm);
    Map<String, Object> known = StartVertices.in(params)
            ? runner.runNow(graph, "Tìm đỉnh bắt đầu", view -> starts.resolve(view, params))
            : params;
    return log.submit(
            graph,
            Language.ALGORITHM,
            content(algorithm, known),
            AlgorithmTask.TYPE,
            algorithm,
            history -> new AlgorithmTask.Input(history, algorithm, known));
}
```

- **Dòng 93.** [`GlobalAlgorithms.check`](may-toan-do-thi.md#globalalgorithmscheck): Báo lỗi nếu không có thuật toán này.
- **Dòng 94.** `StartVertices.in(params)`: Chỉ mở đồ thị để tra tên khi có ô chứa đỉnh. PageRank thì không cần.
- **Dòng 97.** [`QueryJournal.submit`](../query/hop-dong.md#queryjournaljava): Gửi một tác vụ và ghi lại nó.
- **Dòng 103.** Số hiệu lịch sử chỉ có sau khi ghi, nên đưa vào cách tạo dữ liệu vào.

### `AlgorithmService.content`

Câu ghi trong lịch sử là JSON gồm tên và tham số. Nhờ vậy bấm "chạy lại" từ lịch sử là dựng lại được cả ô nhập.

*Ai gọi: [`AlgorithmService.run`](#algorithmservicerun), [`AlgorithmService.submit`](#algorithmservicesubmit).*

```java 106
private String content(String algorithm, Map<String, Object> params) {
    Map<String, Object> content = new LinkedHashMap<>();
    content.put("algorithm", algorithm);
    content.put("params", params);
    return json.writeValueAsString(content);
}
```

- **Dòng 110.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `AlgorithmService.runs`

Các lần chạy thuật toán trên toàn đồ thị, mới đứng trước.

*Ai gọi: [`AlgorithmController.runs`](#algorithmcontrollerruns).*

```java 114
public Page<Map<String, Object>> runs(Graph graph, Paging paging) {
    return tasks.page(graph, AlgorithmTask.TYPE, null, null, paging).map(AlgorithmService::view);
}
```

- **Dòng 115.** [`BackgroundTasks.page`](../task/tac-vu.md#backgroundtasksjava): Các tác vụ, mới đứng trước, không kèm dữ liệu vào và kết quả.

### `AlgorithmService.run (2)`

Một lần chạy: tham số, tiến độ, và khi xong thì có tóm tắt cùng số dòng kết quả.

*Ai gọi: [`AlgorithmController.run`](#algorithmcontrollerrun-2), [`AlgorithmController.csv`](#algorithmcontrollercsv).*

```java 119
public Map<String, Object> run(Graph graph, long id) {
    Task task = find(graph, id);
    Map<String, Object> view = view(task);
    view.put(
            "params",
            json.readValue(task.input(), AlgorithmTask.Input.class).params());
    if (task.status() == Task.Status.FAILED) {
        view.put("message", task.result());
    }
    if (task.status() != Task.Status.SUCCESS) {
        return view;
    }
    view.put("summary", json.readValue(task.result(), Map.class));
    Head head = results.find(graph, id);
    view.put("rows", head == null ? null : head.rows());
    view.put("on_vertices", head != null && head.onVertices());
    return view;
}
```

- **Dòng 124.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 132.** [`AlgorithmResults.find`](../graphdata/hop-dong.md#algorithmresultsjava): Kết quả này, null nếu không còn hoặc chưa ghi xong.
- **Dòng 133.** `view.put("rows", head == null ? null : head.rows());`: Tác vụ vẫn còn nhưng kết quả có thể đã bị dọn, vì mỗi đồ thị chỉ giữ một số kết quả mới nhất.

### `AlgorithmService.find`

*Ai gọi: [`AlgorithmService.run`](#algorithmservicerun-2), [`AlgorithmService.result`](#algorithmserviceresult), [`AlgorithmService.columns`](#algorithmservicecolumns).*

```java 138
private Task find(Graph graph, long id) {
    Task task = tasks.get(graph, id);
    check(task.type().equals(AlgorithmTask.TYPE), "Tác vụ %d không phải là thuật toán", id);
    return task;
}
```

- **Dòng 140.** `check(task.type().equals(AlgorithmTask.TYPE),`: Số hiệu tác vụ dùng chung cho mọi loại việc. Không kiểm thì mở được tác vụ nhập dữ liệu ở màn hình thuật toán.

### `AlgorithmService.view`

*Ai gọi: [`AlgorithmService.runs`](#algorithmserviceruns), [`AlgorithmService.run`](#algorithmservicerun-2).*

```java 144
private static Map<String, Object> view(Task task) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", task.id());
    view.put("algorithm", task.name());
    view.put("status", task.status());
    view.put("progress", task.progress());
    view.put("creator", task.creator());
    view.put("create_time", task.createdAt());
    view.put(
            "duration", Duration.between(task.createdAt(), task.updatedAt()).toMillis());
    return view;
}
```

- **Dòng 153.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây. `between` của `Duration`: khoảng giữa hai thời điểm.

### `AlgorithmService.rows`

Một trang kết quả, kèm hình của các đỉnh có trong trang đó.

- `label`: chỉ lấy các đỉnh loại này, null thì lấy hết

*Ai gọi: [`AlgorithmController.rows`](#algorithmcontrollerrows).*

```java 162
public Map<String, Object> rows(Graph graph, long id, String label, Paging paging) {
    check(!paging.all() && paging.size() <= LARGEST_PAGE, "Mỗi trang có tối đa %d dòng", LARGEST_PAGE);
    Head head = result(graph, id);
    boolean every = label == null || label.isBlank();
    check(
            every || head.onVertices(),
            "Kết quả này không phải mỗi dòng một đỉnh, nên không lọc theo loại đỉnh được");
    return runner.runNow(graph, "Xem kết quả thuật toán", now -> {
        Rows rows = every
                ? new Rows(results.rows(graph, id, paging.offset(), paging.size()), head.rows())
                : ofLabel(
                        now,
                        graph,
                        id,
                        head,
                        now.schema().vertexLabel(label).name(),
                        paging);
        DrawableGraph drawableGraph = now.picture();
        for (Row row : rows.records) {
            if (head.onVertices()) {
                drawableGraph.addVertex(row.vertex());
            }
            // Đường đi thì vẽ đủ. Danh sách kèm theo một đỉnh, như các đỉnh giống nó, có thể rất dài nên chỉ vẽ vài
            // đỉnh đầu.
            if (row.value() instanceof List<?> others) {
                others.stream()
                        .limit(head.onVertices() ? MOST_BESIDE : others.size())
                        .forEach(drawableGraph::addVertex);
            }
        }
        drawableGraph.connect();
        Map<String, Object> view = new LinkedHashMap<>(drawableGraph.show());
        view.put("page", Page.of(rows.records, rows.total, paging).map(AlgorithmService::show));
        return view;
    });
}
```

- **Dòng 163.** `LARGEST_PAGE, "Mỗi trang có tối đa %d dòng", LARGEST_PAGE);`: Mỗi dòng kéo theo một đỉnh phải vẽ.
- **Dòng 165.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 171.** [`AlgorithmResults.rows`](../graphdata/hop-dong.md#algorithmresultsjava): Các dòng theo đúng thứ tự lúc ghi.
- **Dòng 172.** [`AlgorithmService.ofLabel`](#algorithmserviceoflabel): Đọc lần lượt từ dòng đầu, bỏ qua đỉnh loại khác, dừng ngay khi đủ trang.
- **Dòng 177.** `now.schema().vertexLabel(label).name()`: Hỏi schema để tên sai thì báo lỗi, thay vì trả về trang trống.
- **Dòng 179.** [`LimitedGraphSession.picture`](../execution/hop-dong.md#limitedgraphsessionpicture): Hình trống, để thêm dần đỉnh và cạnh.
- **Dòng 180.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 182.** [`DrawableGraph.addVertex`](../execution/hop-dong.md#drawablegraphaddvertex): Thêm đỉnh có ID này, nếu còn.
- **Dòng 186.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 188.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 189.** `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 192.** [`DrawableGraph.connect`](../execution/hop-dong.md#drawablegraphconnect): Đỉnh nào trong hình chưa có cạnh thì thêm những cạnh nối nó với các đỉnh khác trong hình, để hình không phải là các chấm rời rạc.
- **Dòng 193.** [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow): Dạng giao diện đọc được.

### `AlgorithmService.show`

*Ai gọi: [`AlgorithmService.rows`](#algorithmservicerows).*

```java 199
private static Map<String, Object> show(Row row) {
    Map<String, Object> shown = new LinkedHashMap<>();
    shown.put("vertex", Values.show(row.vertex()));
    shown.put("value", Values.show(row.value()));
    return shown;
}
```

- **Dòng 201.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

### `AlgorithmService.ofLabel`

Đọc lần lượt từ dòng đầu, bỏ qua đỉnh loại khác, dừng ngay khi đủ trang.

*Ai gọi: [`AlgorithmService.rows`](#algorithmservicerows).*

```java 207
private Rows ofLabel(LimitedGraphSession view, Graph graph, long id, Head head, String label, Paging paging) {
    List<Row> found = new ArrayList<>();
    long seen = 0;
    for (long from = 0; from < Math.min(head.rows(), LOOK_THROUGH); from += CHUNK) {
        for (Row row : results.rows(graph, id, from, CHUNK)) {
            if (view.find(row.vertex())
                            .filter(vertex -> vertex.label().equals(label))
                            .isEmpty()
                    || seen++ < paging.offset()) {
                continue;
            }
            if (found.size() == paging.size()) {
                return new Rows(found, seen);
            }
            found.add(row);
        }
    }
    return new Rows(found, seen);
}
```

- **Dòng 210.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 212.** [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.
- **Dòng 213.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 214.** `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 215.** `seen++ < paging.offset()`: Vừa đếm vừa bỏ qua các dòng của trang trước. Dấu `++` đứng sau nghĩa là so trước, cộng sau.
- **Dòng 216.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

### `AlgorithmService.result`

*Ai gọi: [`AlgorithmService.rows`](#algorithmservicerows), [`AlgorithmService.export`](#algorithmserviceexport).*

```java 227
private Head result(Graph graph, long id) {
    find(graph, id);
    Head head = results.find(graph, id);
    if (head == null) {
        throw missing(
                "Kết quả này không còn. Mỗi đồ thị chỉ giữ %d kết quả mới nhất, hãy chạy lại",
                AlgorithmResults.KEEP);
    }
    check(
            !head.name().equals(AlgorithmResults.VECTORS),
            "Kết quả này là các vector để máy so sánh, không đọc được. Hãy mở một đỉnh rồi chọn Tìm đỉnh giống");
    return head;
}
```

### `AlgorithmService.export`

Đưa hết kết quả ra để ghi thành bảng, từng dòng một, dòng đầu là tên cột. Danh sách được tách thành nhiều ô.

*Ai gọi: [`AlgorithmController.writeResult`](#algorithmcontrollerwriteresult).*

```java 242
public void export(Graph graph, long id, Consumer<List<String>> line) {
    Head head = result(graph, id);
    line.accept(head.onVertices() ? List.of("ID", "Tên", "Loại", "Kết quả") : columns(graph, id));
    for (long from = 0; from < head.rows(); from += CHUNK) {
        List<Row> rows = results.rows(graph, id, from, CHUNK);
        runner.runNow(
                        graph,
                        "Tải kết quả thuật toán",
                        view -> rows.stream()
                                .map(row -> cells(view, head, row))
                                .toList())
                .forEach(line);
    }
}
```

- **Dòng 244.** `line.accept(`: Đưa ra từng dòng, không gom. Kết quả một triệu dòng vẫn tải được mà không hết bộ nhớ. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 247.** `runner.runNow(`: Mỗi khúc 5000 dòng là một lần đọc riêng, để không giữ ảnh chụp dữ liệu suốt cả lần tải.
- **Dòng 252.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 253.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `AlgorithmService.columns`

Có thuật toán đặt tên cho từng đỉnh trong một dòng, như tìm hình giống mẫu.

*Ai gọi: [`AlgorithmService.export`](#algorithmserviceexport).*

```java 258
private List<String> columns(Graph graph, long id) {
    return json.readValue(find(graph, id).result(), Map.class).get("columns") instanceof List<?> names
            ? names.stream().map(String::valueOf).toList()
            : List.of("Các đỉnh");
}
```

### `AlgorithmService.cells`

*Ai gọi: [`AlgorithmService.export`](#algorithmserviceexport).*

```java 264
private static List<String> cells(LimitedGraphSession view, Head head, Row row) {
    List<String> cells = new ArrayList<>();
    if (head.onVertices()) {
        cells.add(String.valueOf(Values.show(row.vertex())));
        cells.add(name(view, row.vertex()));
        cells.add(view.find(row.vertex()).map(Vertex::label).orElse(""));
    }
    switch (row.value()) {
        case List<?> path -> path.forEach(vertex -> cells.add(name(view, vertex)));
        // Tên nhóm là ID, viết thành chữ, của đỉnh đại diện.
        case String leader ->
            cells.add(LimitedGraphSession.meanings(leader)
                    .filter(vertex -> view.find(vertex).isPresent())
                    .findFirst()
                    .map(vertex -> name(view, vertex))
                    .orElse(leader));
        // Còn lại là một con số. Có đỉnh nào mang ID đúng bằng số đó thì cũng không phải là nó.
        case null, default -> cells.add(String.valueOf(row.value()));
    }
    return cells;
}
```

- **Dòng 269.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.
- **Dòng 271.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 275.** [`LimitedGraphSession.meanings`](../execution/hop-dong.md#limitedgraphsessionmeanings): Những ID mà người dùng có thể muốn nói tới.
- **Dòng 276.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `isPresent` của `Optional`: có giá trị không.
- **Dòng 277.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `AlgorithmService.name`

*Ai gọi: [`AlgorithmService.cells`](#algorithmservicecells).*

```java 286
private static String name(LimitedGraphSession view, Object vertex) {
    return view.find(vertex)
            .map(found -> view.schema().vertexLabel(found.label()).nameOf(found.properties()))
            .filter(name -> !name.isEmpty())
            .orElseGet(() -> String.valueOf(Values.show(vertex)));
}
```

- **Dòng 288.** [`VertexLabel.nameOf`](../schema/kieu.md#vertexlabelnameof): Tên của một đỉnh, viết như trên hình vẽ.
- **Dòng 290.** `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính.

### `AlgorithmService.afterTasksDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 293
@TransactionalEventListener(fallbackExecution = true)
void afterTasksDeleted(TasksDeleted event) {
    event.ids().forEach(id -> results.delete(event.graph(), id));
}
```

- **Dòng 293.** [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `TasksDeleted`, sau khi giao dịch đã chốt. `fallbackExecution = true`: không có giao dịch nào thì chạy ngay.
- **Dòng 295.** Kết quả nằm ở RocksDB, tác vụ nằm ở SQL. Không có giao dịch chung, nên xóa tác vụ xong hẳn rồi mới xóa kết quả.

### `AlgorithmService.local`

```java 51
private final LocalAlgorithms local;
```

### `AlgorithmService.global`

```java 52
private final GlobalAlgorithms global;
```

### `AlgorithmService.runner`

```java 53
private final ExecutionService runner;
```

### `AlgorithmService.log`

```java 54
private final QueryJournal log;
```

### `AlgorithmService.tasks`

```java 55
private final BackgroundTasks tasks;
```

### `AlgorithmService.results`

```java 56
private final AlgorithmResults results;
```

### `AlgorithmService.starts`

```java 57
private final StartVertices starts;
```

### `AlgorithmService.json`

```java 58
private final JsonMapper json;
```

### `AlgorithmService.AlgorithmService`

```java 60
AlgorithmService(
        LocalAlgorithms local,
        GlobalAlgorithms global,
        ExecutionService runner,
        QueryJournal log,
        BackgroundTasks tasks,
        AlgorithmResults results,
        StartVertices starts,
        JsonMapper json) {
    this.local = local;
    this.global = global;
    this.runner = runner;
    this.log = log;
    this.tasks = tasks;
    this.results = results;
    this.starts = starts;
    this.json = json;
}
```

## `AlgorithmTask.java`

*Bean, 71 dòng, `algorithm/application/AlgorithmTask.java`.*

Chạy một thuật toán trên toàn đồ thị rồi lưu kết quả dưới số hiệu của tác vụ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `LongConsumer` (nhận một số nguyên lớn).

**Dùng của dự án:** [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithmsjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`QueryJournal`](../query/hop-dong.md#queryjournaljava), [`Language`](../query/hop-dong.md#languagejava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 19
@Component
class AlgorithmTask implements TaskHandler {
    static final String TYPE = Language.ALGORITHM.task();
    /** Tính xong thì tiến độ là chừng này, phần còn lại dành cho việc lưu. */
    private static final int COMPUTED = 90;

    private static final int SAVED_PER_PERCENT = 20_000;
```

- **Dòng 19.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 20.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 21.** [`Language.task`](../query/hop-dong.md#languagetask): Tên loại tác vụ khi câu chạy ở nền.
- **Dòng 23.** `private static final int COMPUTED = 90;`: Thanh tiến độ: 0–20 % nạp đồ thị, 20–90 % tính, 90–99 % lưu.
- **Dòng 30.** `algorithms`: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithmsjava). Mọi thuật toán tính trên toàn đồ thị.
- **Dòng 31.** `results`: [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava). Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị.
- **Dòng 32.** `log`: [`QueryJournal`](../query/hop-dong.md#queryjournaljava). Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử.
- **Dòng 33.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `AlgorithmTask.Input`

- `history`: dòng lịch sử cần báo kết quả

```java 28
record Input(long history, String algorithm, Map<String, Object> params) {}
```

### `AlgorithmTask.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 42
@Override
public String type() {
    return TYPE;
}
```

- **Dòng 42.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `AlgorithmTask.run`

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 47
@Override
public Object run(TaskRun run) {
    Input input = run.input(Input.class);
    Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
    return log.finish(input.history, cost -> compute(run, graph, input));
}
```

- **Dòng 49.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 50.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 51.** [`QueryJournal.finish`](../query/hop-dong.md#queryjournaljava): Tác vụ gọi hàm này để làm việc của mình và báo kết quả vào dòng đã ghi lúc gửi. [`AlgorithmTask.compute`](#algorithmtaskcompute): Tính rồi lưu ngay trong lúc còn giữ đồ thị đã nạp, vì kết quả đọc thẳng từ đó ra.

### `AlgorithmTask.compute`

Tính rồi lưu ngay trong lúc còn giữ đồ thị đã nạp, vì kết quả đọc thẳng từ đó ra.

*Ai gọi: [`AlgorithmTask.run`](#algorithmtaskrun).*

```java 55
private Object compute(TaskRun run, Graph graph, Input input) {
    return algorithms.run(graph, input.algorithm, input.params, run::progress, outcome -> {
        save(run, graph, input, outcome);
        return outcome.summary();
    });
}
```

- **Dòng 56.** `run::progress` vừa báo phần trăm vừa là chỗ biết việc đã bị hủy: hủy rồi thì hàm đó ném lỗi.

### `AlgorithmTask.save`

*Ai gọi: [`AlgorithmTask.compute`](#algorithmtaskcompute).*

```java 62
private void save(TaskRun run, Graph graph, Input input, AlgorithmOutcome outcome) {
    LongConsumer progress = saved -> run.progress((int) Math.min(99, COMPUTED + saved / SAVED_PER_PERCENT));
    results.save(graph, run.id(), input.algorithm, outcome.onVertices(), outcome.rows(), progress);
}
```

- **Dòng 64.** `results.save(graph, run.id(),`: Lưu dưới số hiệu tác vụ. Chạy lại sau khi sập máy thì ghi đè chính nó, không thành hai bản.

### `AlgorithmTask.failed`

Được gọi khi tác vụ hỏng theo cách mà `run` không tự ghi được, ví dụ máy sập quá nhiều lần.

*Làm theo lời hứa của [`TaskHandler.failed`](../task/tac-vu.md#taskhandlerfailed). Ai gọi: [`TaskRunner.fail`](../task/tac-vu.md#taskrunnerfail).*

```java 67
@Override
public void failed(TaskRun run) {
    log.failed(run.input(Input.class).history);
}
```

- **Dòng 69.** [`QueryJournal.failed`](../query/hop-dong.md#queryjournaljava): Tác vụ dừng vì lý do không lường trước.

### `AlgorithmTask.algorithms`

```java 30
private final GlobalAlgorithms algorithms;
```

### `AlgorithmTask.results`

```java 31
private final AlgorithmResults results;
```

### `AlgorithmTask.log`

```java 32
private final QueryJournal log;
```

### `AlgorithmTask.graphs`

```java 33
private final GraphCatalog graphs;
```

### `AlgorithmTask.AlgorithmTask`

```java 35
AlgorithmTask(GlobalAlgorithms algorithms, AlgorithmResults results, QueryJournal log, GraphCatalog graphs) {
    this.algorithms = algorithms;
    this.results = results;
    this.log = log;
    this.graphs = graphs;
}
```

## `SimilarService.java`

*Service, 128 dòng, `algorithm/application/SimilarService.java`.*

Tìm đỉnh giống một đỉnh cho trước, bằng các vector mà thuật toán `AlgorithmResults.VECTORS` đã tính.

So với từng vector của mọi đỉnh cùng loại, không dùng chỉ mục gần đúng: một trăm nghìn đỉnh chỉ mất một phần nhỏ của giây, kết quả luôn đúng, và người hỏi đổi được các mặt cần so mà không phải tính lại.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`EmbeddingLayout`](giong-nhau.md#embeddinglayoutjava), [`SimilarResult`](giong-nhau.md#similarresultjava), [`SimilarResult.Preparing`](giong-nhau.md#similarresultjava), [`SimilarResult.Similar`](giong-nhau.md#similarresultjava), [`SimilarSearch`](giong-nhau.md#similarsearchjava), [`SimilarSearch.VectorReader`](giong-nhau.md#similarsearchjava), [`SimilarityAspect`](giong-nhau.md#similarityaspectjava), [`SimilarityScorer`](giong-nhau.md#similarityscorerjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`AlgorithmResults.Head`](../graphdata/hop-dong.md#algorithmresultsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`Language`](../query/hop-dong.md#languagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 37
@Service
public class SimilarService {
    private static final int MOST = 50;

    private final AlgorithmResults results;
    private final BackgroundTasks tasks;
    private final ExecutionService runner;
    private final JsonMapper json;

    SimilarService(AlgorithmResults results, BackgroundTasks tasks, ExecutionService runner, JsonMapper json) {
        this.results = results;
        this.tasks = tasks;
        this.runner = runner;
        this.json = json;
    }
```

- **Dòng 37.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 41.** `results`: [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava). Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị.
- **Dòng 42.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 43.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 44.** `json`: đọc và viết JSON.

### `SimilarService.find`

- `by`: các mặt cần so, rỗng là quan hệ và hoạt động

*Ai gọi: [`SimilarController.find`](#similarcontrollerfind). Kiểm thử gọi thẳng: `SpeedCheck`.*

```java 54
public SimilarResult find(Graph graph, String vertex, Collection<SimilarityAspect> by, int limit) {
    check(limit > 0 && limit <= MOST, "Mỗi lần tìm được từ 1 tới %d đỉnh", MOST);
    Task last = lastPreparing(graph);
    Preparing preparing =
            last == null || last.status().finished() ? null : new Preparing(last.id(), last.progress());
    String failure = last != null && last.status() == Task.Status.FAILED
            ? tasks.get(graph, last.id()).result()
            : null;
    return runner.runNow(graph, "Tìm đỉnh giống nhau", view -> {
        if (!view.whole()) {
            throw forbidden("Muốn tìm đỉnh giống nhau thì phải được xem cả đồ thị, vì "
                    + "điểm được tính từ mọi dữ liệu trong đó");
        }
        Vertex asked = view.find(vertex).orElseThrow(() -> missing("Không có đỉnh '%s'", vertex));
        return find(view, graph, asked, by, limit).describe(preparing, failure);
    });
}
```

- **Dòng 55.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 56.** [`SimilarService.lastPreparing`](#similarservicelastpreparing): Lần chuẩn bị vector gần nhất, null nếu chưa lần nào.
- **Dòng 62.** [`ExecutionService.runNow`](../execution/hop-dong.md#executionservicejava): Chạy ngay và chờ kết quả.
- **Dòng 63.** `if (!view.whole()) {`: Điểm giống nhau được tính từ mọi dữ liệu, nên chỉ người xem được tất cả mới được hỏi.
- **Dòng 67.** [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.

### `SimilarService.lastPreparing`

Lần chuẩn bị vector gần nhất, null nếu chưa lần nào.

*Ai gọi: [`SimilarService.find`](#similarservicefind).*

```java 73
private Task lastPreparing(Graph graph) {
    return tasks
            .page(graph, Language.ALGORITHM.task(), null, AlgorithmResults.VECTORS, new Paging(1, 1))
            .records()
            .stream()
            .findFirst()
            .orElse(null);
}
```

- **Dòng 75.** [`BackgroundTasks.page`](../task/tac-vu.md#backgroundtasksjava): Các tác vụ, mới đứng trước, không kèm dữ liệu vào và kết quả. [`Language.task`](../query/hop-dong.md#languagetask): Tên loại tác vụ khi câu chạy ở nền.

### `SimilarService.Search`

Kết quả tìm, chưa kèm tình trạng chuẩn bị vector.

- `computedAt`: vector được tính lúc nào, null nếu chưa tính
- `known`: đỉnh đang hỏi đã có vector chưa

```java 88
private record Search(LocalDateTime computedAt, boolean known, List<Similar> similar) {
```

### `SimilarService.Search.describe`

*Ai gọi: [`SimilarService.find`](#similarservicefind).*

```java 89
SimilarResult describe(Preparing preparing, String failure) {
    return new SimilarResult(preparing, failure, computedAt, known, similar);
}
```

### `SimilarService.find (2)`

*Ai gọi: [`SimilarService.find`](#similarservicefind).*

```java 94
private Search find(
        LimitedGraphSession view, Graph graph, Vertex asked, Collection<SimilarityAspect> by, int limit) {
    Head head = results.vectors(graph);
    if (head == null) {
        return new Search(null, false, List.of());
    }
    // Dòng đầu tiên ghi các vector được xếp thế nào.
    String written =
            (String) results.rows(graph, head.id(), 0, 1).getFirst().value();
    EmbeddingLayout layout = json.readValue(written, EmbeddingLayout.class);
    long position = results.position(graph, head.id(), asked.id());
    if (position < 0) {
        return new Search(layout.computedAt(), false, List.of());
    }
    EmbeddingLayout.Kind kind = layout.kinds().stream()
            .filter(one -> position >= one.first() && position < one.first() + one.size())
            .findFirst()
            .orElseThrow();
    VectorReader vectors = (from, count) -> results.rows(graph, head.id(), from, count);
    SimilarityScorer scorer = new SimilarityScorer(
            kind, (byte[]) vectors.read(position, 1).getFirst().value());
    List<SimilarityAspect> aspects = aspectsToCompare(by, scorer);
    SimilarSearch search = new SimilarSearch(view, layout, asked, scorer);
    return new Search(layout.computedAt(), true, search.find(vectors, kind, aspects, limit));
}
```

- **Dòng 96.** [`AlgorithmResults.vectors`](../graphdata/hop-dong.md#algorithmresultsjava): Các vector mới nhất, null nếu chưa có.
- **Dòng 102.** `getFirst` của `List`: phần tử đầu. [`AlgorithmResults.rows`](../graphdata/hop-dong.md#algorithmresultsjava): Các dòng theo đúng thứ tự lúc ghi.
- **Dòng 104.** [`AlgorithmResults.position`](../graphdata/hop-dong.md#algorithmresultsjava): Vector của đỉnh này nằm ở dòng nào, -1 nếu không có.
- **Dòng 117.** [`SimilarSearch.find`](giong-nhau.md#similarsearchfind): Những đỉnh giống nhất, giống nhiều đứng trước.

### `SimilarService.aspectsToCompare`

*Ai gọi: [`SimilarService.find`](#similarservicefind-2).*

```java 120
private static List<SimilarityAspect> aspectsToCompare(Collection<SimilarityAspect> by, SimilarityScorer scorer) {
    Collection<SimilarityAspect> wanted =
            by.isEmpty() ? List.of(SimilarityAspect.RELATIONS, SimilarityAspect.ACTIVITY) : by;
    List<SimilarityAspect> aspects =
            wanted.stream().distinct().filter(scorer::has).toList();
    check(!aspects.isEmpty(), "Đỉnh này không có gì để so ở những mặt đã chọn. Hãy chọn thêm mặt khác");
    return aspects;
}
```

- **Dòng 124.** `distinct` của `Stream`: bỏ phần tử trùng. [`SimilarityScorer.has`](giong-nhau.md#similarityscorerhas): Có gì để so ở mặt này không.

## `StartVertices.java`

*Bean, 83 dòng, `algorithm/application/StartVertices.java`.*

Hiểu tên ở những ô chọn đỉnh. Thuật toán cần ID, nhưng người dùng hay gõ tên rồi chạy luôn mà không chọn trong danh sách gợi ý. Chữ nào không phải là ID thì được coi là tên, miễn là chỉ có một đỉnh mang tên đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexSearch`](../query/hop-dong.md#vertexsearchjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 20
@Component
class StartVertices {
    /**
     * Tham số chứa ID của đỉnh. Thuật toán trên toàn đồ thị viết thêm tên thuật toán ở trước, như {@code ppr.source}.
     */
    private static final Set<String> FIELDS =
            Set.of("source", "target", "vertex", "other", "sources", "targets", "ids", "vertex_list");

    private static final int LOOK_AT = 20;

    private final VertexSearch search;

    StartVertices(VertexSearch search) {
        this.search = search;
    }
```

- **Dòng 20.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** `private static final Set<String> FIELDS`: Danh sách tên ô chứa đỉnh. **Thêm thuật toán có ô chọn đỉnh mới thì thêm tên ô vào đây**, nếu không người dùng phải gõ đúng ID.
- **Dòng 26.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 30.** `search`: [`VertexSearch`](../query/hop-dong.md#vertexsearchjava). Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn.

### `StartVertices.in`

*Ai gọi: [`AlgorithmService.submit`](#algorithmservicesubmit).*

```java 36
static boolean in(Map<String, Object> params) {
    return params.keySet().stream().anyMatch(StartVertices::isField);
}
```

- **Dòng 37.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `StartVertices.resolve`

Các tham số như cũ, chỉ đổi tên đỉnh thành ID.

*Ai gọi: [`AlgorithmService.run`](#algorithmservicerun), [`AlgorithmService.submit`](#algorithmservicesubmit), [`StartVertices.resolve`](#startverticesresolve-2).*

```java 41
Map<String, Object> resolve(LimitedGraphSession view, Map<String, Object> params) {
    Map<String, Object> resolved = new LinkedHashMap<>();
    params.forEach((name, value) -> resolved.put(name, resolve(view, isField(name), value)));
    return resolved;
}
```

- **Dòng 43.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `StartVertices.isField`

*Ai gọi: [`StartVertices.in`](#startverticesin), [`StartVertices.resolve`](#startverticesresolve).*

```java 47
private static boolean isField(String name) {
    return FIELDS.contains(name.substring(name.lastIndexOf('.') + 1));
}
```

- **Dòng 48.** `name.substring(name.lastIndexOf('.') + 1)`: `ppr.source` thành `source`. Không có dấu chấm thì `lastIndexOf` là -1, cộng 1 bằng 0, tức là lấy cả tên.

### `StartVertices.resolve (2)`

Đi vào cả danh sách và nhóm lồng nhau, vì có thuật toán nhận `{"sources": {"ids": ["An", "Bình"]}}`.

*Ai gọi: [`StartVertices.resolve`](#startverticesresolve).*

```java 51
@SuppressWarnings("unchecked")
private Object resolve(LimitedGraphSession view, boolean vertex, Object value) {
    return switch (value) {
        case Map<?, ?> group -> resolve(view, (Map<String, Object>) group);
        case List<?> items ->
            items.stream().map(item -> resolve(view, vertex, item)).toList();
        case String text when vertex && !text.isBlank() -> id(view, text.strip());
        case null, default -> value;
    };
}
```

- **Dòng 51.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 54.** [`StartVertices.resolve`](#startverticesresolve): Các tham số như cũ, chỉ đổi tên đỉnh thành ID.
- **Dòng 57.** `strip` của `String`: bỏ dấu cách ở hai đầu.

### `StartVertices.id`

*Ai gọi: [`StartVertices.resolve`](#startverticesresolve-2).*

```java 62
private Object id(LimitedGraphSession view, String text) {
    if (view.find(text).isPresent()) {
        return text;
    }
    List<Vertex> named = search.named(view, List.of(text), LOOK_AT).vertices().stream()
            .filter(vertex -> isCalled(view, vertex, text))
            .toList();
    if (named.size() > 1) {
        throw bad("Có %d đỉnh tên '%s'. Hãy gõ lại rồi chọn đúng đỉnh trong danh sách hiện ra", named.size(), text);
    }
    // Không có ai tên như vậy thì để nguyên, thuật toán sẽ báo thiếu đỉnh ở ô nào.
    return named.isEmpty() ? text : named.getFirst().id();
}
```

- **Dòng 63.** `if (view.find(text).isPresent()) {`: Đúng là ID thì thôi, không tra tên.
- **Dòng 66.** [`VertexSearch.named`](../query/hop-dong.md#vertexsearchjava): Những đỉnh có tên như vậy.
- **Dòng 67.** [`StartVertices.isCalled`](#startverticesiscalled): Tìm theo tên trả về cả những tên gần giống, còn ở đây phải đúng tên đó.
- **Dòng 69.** `if (named.size() > 1) {`: Hai người tên An. Không được đoán, vì kết quả sai mà trông vẫn hợp lý.

### `StartVertices.isCalled`

Tìm theo tên trả về cả những tên gần giống, còn ở đây phải đúng tên đó.

*Ai gọi: [`StartVertices.id`](#startverticesid).*

```java 77
private static boolean isCalled(LimitedGraphSession view, Vertex vertex, String text) {
    VertexLabel label = view.schema().vertexLabel(vertex.label());
    return Stream.concat(label.displayFields().stream(), label.primaryKeys().stream())
            .map(vertex.properties()::get)
            .anyMatch(value -> value != null && value.toString().strip().equalsIgnoreCase(text));
}
```

- **Dòng 79.** `concat` của `Stream`: nối hai dòng phần tử. [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.
- **Dòng 81.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.

## `AlgorithmParameters.java`

*Lớp, 289 dòng, `algorithm/domain/AlgorithmParameters.java`.*

Tham số của một lần chạy. Màn hình gửi số dưới dạng số hoặc chữ, bỏ hẳn những ô để trống, và gửi -1 khi không muốn giới hạn.

Mọi thuật toán lấy tham số qua đây, nên câu báo lỗi giống nhau và không thuật toán nào phải tự đổi chữ thành số.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`ConditionText`](../graphdata/kieu.md#conditiontextjava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 31
public final class AlgorithmParameters {
    private static final int LONGEST = 5000;

    private final LimitedGraphSession graph;
    private final Map<String, Object> values;

    public AlgorithmParameters(LimitedGraphSession graph, Map<String, Object> values) {
        this.graph = graph;
        this.values = values;
    }
```

- **Dòng 34.** `graph`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 35.** `values`: bảng tra từ khóa ra giá trị.

### `AlgorithmParameters.vertex`

ID của đỉnh ghi trong ô này.

*Ai gọi: [`AlgorithmParameters.pair`](#algorithmparameterspair), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`Neighborhood.kNeighbor`](tu-vai-dinh.md#neighborhoodkneighbor), [`NeighborhoodSize.count`](tu-vai-dinh.md#neighborhoodsizecount), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal) và 5 chỗ khác.*

```java 43
public Object vertex(String name) {
    return id(name, required(name));
}
```

### `AlgorithmParameters.pair`

Hai đỉnh khác nhau.

*Ai gọi: [`CommonNeighbors.algorithms`](tu-vai-dinh.md#commonneighborsalgorithms), [`CommonNeighbors.jaccard`](tu-vai-dinh.md#commonneighborsjaccard), [`CommonNeighbors.weigh`](tu-vai-dinh.md#commonneighborsweigh), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.shortest`](tu-vai-dinh.md#unweightedpathsshortest), [`WeightedPaths.toOne`](tu-vai-dinh.md#weightedpathstoone).*

```java 48
public List<Object> pair(String first, String second) {
    Object a = vertex(first);
    Object b = vertex(second);
    check(!a.equals(b), "'%s' và '%s' phải là hai đỉnh khác nhau", first, second);
    return List.of(a, b);
}
```

- **Dòng 49.** [`AlgorithmParameters.vertex`](#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 51.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `AlgorithmParameters.vertexList`

ID của các đỉnh ghi trong ô này, bỏ những đỉnh trùng nhau.

*Ai gọi: [`AlgorithmParameters.vertices`](#algorithmparametersvertices), [`CommonNeighbors.sameOfMany`](tu-vai-dinh.md#commonneighborssameofmany), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet).*

```java 56
public List<Object> vertexList(String name) {
    return items(name).stream().map(item -> id(name, item)).distinct().toList();
}
```

### `AlgorithmParameters.vertices`

Các đỉnh được chọn bằng ID, hoặc bằng loại và thuộc tính.

*Ai gọi: [`FusiformSearch`](tu-vai-dinh.md#fusiformsearch-tạo), [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`UnweightedPaths.betweenMany`](tu-vai-dinh.md#unweightedpathsbetweenmany), [`UnweightedPaths.betweenGroups`](tu-vai-dinh.md#unweightedpathsbetweengroups).*

```java 61
public List<Vertex> vertices(String name, int most) {
    AlgorithmParameters chosen = at(name);
    List<Object> ids = chosen.vertexList("ids");
    List<String> labels = chosen.texts("label");
    List<Condition> conditions = chosen.conditions();
    check(
            !ids.isEmpty() || !labels.isEmpty() || !conditions.isEmpty(),
            "Hãy nhập ID, loại hoặc thuộc tính để chọn đỉnh ở '%s'",
            name);
    List<Vertex> found = !ids.isEmpty()
            ? ids.stream().map(graph::vertex).toList()
            : search(new Search(labels, conditions), most + 1L);
    check(!found.isEmpty(), "Không có đỉnh nào khớp với '%s'", name);
    check(found.size() <= most, "'%s' chọn được tối đa %d đỉnh, hãy thêm điều kiện", name, most);
    return found;
}
```

- **Dòng 62.** [`AlgorithmParameters.at`](#algorithmparametersat): Nhóm tham số nằm bên trong ô này.
- **Dòng 63.** [`AlgorithmParameters.vertexList`](#algorithmparametersvertexlist): ID của các đỉnh ghi trong ô này, bỏ những đỉnh trùng nhau.
- **Dòng 64.** [`AlgorithmParameters.texts`](#algorithmparameterstexts): Các tên trong ô này, viết thành mảng hoặc cách nhau bằng dấu phẩy.
- **Dòng 65.** [`AlgorithmParameters.conditions`](#algorithmparametersconditions): Các điều kiện ghi ở ô `properties`, xem `ConditionText`.
- **Dòng 72.** `search(new Search(labels, conditions), most + 1L)`: Xin dư một để biết là quá nhiều.

### `AlgorithmParameters.depth`

Số bước, 1 nếu bỏ trống.

*Ai gọi: [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`Neighborhood.kNeighbor`](tu-vai-dinh.md#neighborhoodkneighbor), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`RingsAndRays.rings`](tu-vai-dinh.md#ringsandraysrings), [`RingsAndRays.rays`](tu-vai-dinh.md#ringsandraysrays) và 5 chỗ khác.*

```java 79
public int depth(String name) {
    return (int) whole(name, 1, 1, LONGEST);
}
```

### `AlgorithmParameters.limit`

Số lượng tối đa. Bỏ trống hoặc -1 là không giới hạn.

*Ai gọi: [`CommonNeighbors.same`](tu-vai-dinh.md#commonneighborssame), [`CommonNeighbors.batch`](tu-vai-dinh.md#commonneighborsbatch), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`LocalAlgorithms.find`](may-duyet.md#localalgorithmsfind), [`TraversalStep.from`](may-duyet.md#traversalstepfrom-2), [`FusiformSearch`](tu-vai-dinh.md#fusiformsearch-tạo) và 13 chỗ khác.*

```java 84
public long limit(String name) {
    long limit = whole(name, -1, -1, Long.MAX_VALUE);
    check(limit != 0, "'%s' phải lớn hơn 0, hoặc là -1 nếu không giới hạn", name);
    return limit == -1 ? Long.MAX_VALUE : limit;
}
```

- **Dòng 87.** `return limit == -1 ? Long.MAX_VALUE : limit;`: Giao diện dùng -1 cho "không giới hạn". Đổi thành số lớn nhất ở đây, bên trong khỏi phải nhớ quy ước đó.

### `AlgorithmParameters.whole`

*Ai gọi: [`AlgorithmParameters.depth`](#algorithmparametersdepth), [`AlgorithmParameters.limit`](#algorithmparameterslimit), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Louvain.run`](toan-do-thi.md#louvainrun), [`Triangles.core`](toan-do-thi.md#trianglescore), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrun-tạo) và 12 chỗ khác.*

```java 90
public long whole(String name, long fallback, long least, long most) {
    Object raw = values.get(name);
    if (blank(raw)) {
        return fallback;
    }
    try {
        long number = new BigDecimal(raw.toString().strip()).longValueExact();
        if (number >= least && number <= most) {
            return number;
        }
    } catch (ArithmeticException | NumberFormatException e) {
        // Báo lỗi chung ở dưới.
    }
    throw bad(
            most == Long.MAX_VALUE ? "'%s' phải là số nguyên từ %d trở lên" : "'%s' phải là số nguyên từ %d đến %d",
            name,
            least,
            most);
}
```

- **Dòng 96.** `new BigDecimal(raw.toString().strip()).longValueExact()`: Nhận `5`, `"5"`, `5.0`, `1e3`. Có phần lẻ hoặc quá lớn thì ném lỗi, không tự làm tròn.

### `AlgorithmParameters.real`

Số thực lớn hơn 0 và không quá `most`.

*Ai gọi: [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.spread`](toan-do-thi.md#pagerankspread) và 6 chỗ khác.*

```java 111
public double real(String name, double fallback, double most) {
    double number = number(name, fallback);
    check(number > 0 && number <= most, "'%s' phải lớn hơn 0 và không quá %s", name, most);
    return number;
}
```

### `AlgorithmParameters.weight`

Trọng số của một cạnh, từ 0 trở lên.

*Ai gọi: [`PatternPaths.BestPaths`](tu-vai-dinh.md#patternpathsbestpaths-tạo).*

```java 118
public double weight(String name, double fallback) {
    double number = number(name, fallback);
    check(number >= 0 && number <= Double.MAX_VALUE, "'%s' phải là số từ 0 trở lên", name);
    return number;
}
```

- **Dòng 120.** `number <= Double.MAX_VALUE`: Loại `NaN` và vô cực: mọi phép so với `NaN` đều sai.

### `AlgorithmParameters.number`

*Ai gọi: [`AlgorithmParameters.real`](#algorithmparametersreal), [`AlgorithmParameters.weight`](#algorithmparametersweight).*

```java 124
private double number(String name, double fallback) {
    Object raw = values.get(name);
    if (blank(raw)) {
        return fallback;
    }
    try {
        return Double.parseDouble(raw.toString().strip());
    } catch (NumberFormatException e) {
        throw bad("'%s' phải là số", name);
    }
}
```

- **Dòng 126.** `if (blank(raw)) {`: Ô để trống thì dùng giá trị mặc định.
- **Dòng 130.** `Double.parseDouble(raw.toString().strip())`: Nhận cả số `0.85` lẫn chữ `"0.85"`, vì giao diện có chỗ gửi chữ.

### `AlgorithmParameters.flag`

*Ai gọi: [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`FilteredPaths.cycles`](duong-di-va-cau-truc.md#filteredpathscycles), [`SpanningTree.run`](duong-di-va-cau-truc.md#spanningtreerun), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`FusiformSearch`](tu-vai-dinh.md#fusiformsearch-tạo) và 7 chỗ khác.*

```java 136
public boolean flag(String name, boolean fallback) {
    Object raw = values.get(name);
    return blank(raw) ? fallback : Boolean.parseBoolean(raw.toString());
}
```

### `AlgorithmParameters.text`

Chữ trong ô này, null nếu để trống.

*Ai gọi: [`AlgorithmParameters.choice`](#algorithmparameterschoice), [`AlgorithmParameters.numberProperty`](#algorithmparametersnumberproperty), [`Louvain.run`](toan-do-thi.md#louvainrun), [`AlgorithmRun.vertex`](may-toan-do-thi.md#algorithmrunvertex), [`GraphLoader.loadVertices`](may-toan-do-thi.md#graphloaderloadvertices), [`GraphLoader.loadEdges`](may-toan-do-thi.md#graphloaderloadedges) và 5 chỗ khác.*

```java 142
public String text(String name) {
    Object raw = values.get(name);
    return blank(raw) ? null : raw.toString().strip();
}
```

### `AlgorithmParameters.choice`

*Ai gọi: [`Centrality.degree`](toan-do-thi.md#centralitydegree), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Distances.around`](duong-di-va-cau-truc.md#distancesaround), [`FilteredPaths.links`](duong-di-va-cau-truc.md#filteredpathslinks) và 5 chỗ khác.*

```java 147
public <E extends Enum<E>> E choice(String name, E fallback) {
    String text = text(name);
    if (text == null) {
        return fallback;
    }
    try {
        return Enum.valueOf(fallback.getDeclaringClass(), text.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
        throw bad("'%s' không nhận giá trị '%s'", name, text);
    }
}
```

- **Dòng 148.** [`AlgorithmParameters.text`](#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 153.** Từ giá trị mặc định suy ra luôn kiểu `enum`, nên nơi gọi chỉ viết `choice("direction", Direction.BOTH)`.

### `AlgorithmParameters.numberProperty`

Tên một thuộc tính kiểu số, null nếu để trống.

*Ai gọi: [`PatternPaths.BestPaths`](tu-vai-dinh.md#patternpathsbestpaths-tạo), [`WeightedPaths.toOne`](tu-vai-dinh.md#weightedpathstoone), [`WeightedPaths.toAll`](tu-vai-dinh.md#weightedpathstoall).*

```java 160
public String numberProperty(String name) {
    String property = text(name);
    if (property == null) {
        return null;
    }
    PropertyKey key = graph.schema().property(property);
    boolean number = switch (key.dataType()) {
        case BYTE, INT, LONG, FLOAT, DOUBLE -> key.cardinality() == PropertyKey.Cardinality.SINGLE;
        default -> false;
    };
    check(number, "Thuộc tính '%s' phải là một số", property);
    return property;
}
```

- **Dòng 167.** `case BYTE, INT, LONG, FLOAT, DOUBLE`: Năm kiểu số, và phải là thuộc tính một giá trị. Danh sách số thì không cộng được.
- **Dòng 170.** `check(number, "Thuộc tính '%s' phải là một số"`: Chặn trước khi chạy. Không thì thuật toán chạy vài phút rồi mới hỏng.

### `AlgorithmParameters.at`

Nhóm tham số nằm bên trong ô này.

*Ai gọi: [`AlgorithmParameters.vertices`](#algorithmparametersvertices), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`Neighborhood.algorithms`](tu-vai-dinh.md#neighborhoodalgorithms), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet), [`UnweightedPaths.betweenMany`](tu-vai-dinh.md#unweightedpathsbetweenmany), [`UnweightedPaths.betweenGroups`](tu-vai-dinh.md#unweightedpathsbetweengroups).*

```java 175
public AlgorithmParameters at(String name) {
    return new AlgorithmParameters(graph, map(name));
}
```

- **Dòng 176.** `return new AlgorithmParameters(graph, map(name));`: Tham số lồng nhau: mỗi nhóm lại là một `AlgorithmParameters`.

### `AlgorithmParameters.list`

*Ai gọi: [`TraversalStep.from`](may-duyet.md#traversalstepfrom-2), [`NeighborhoodSize.count`](tu-vai-dinh.md#neighborhoodsizecount), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`PatternPaths.steps`](tu-vai-dinh.md#patternpathssteps), [`PersonalizedRanking.byLayer`](tu-vai-dinh.md#personalizedrankingbylayer).*

```java 179
public List<AlgorithmParameters> list(String name) {
    return items(name).stream()
            .map(item -> new AlgorithmParameters(graph, asMap(name, item)))
            .toList();
}
```

### `AlgorithmParameters.pairs`

Các cặp đỉnh, mỗi cặp là một mảng hai ID.

*Ai gọi: [`CommonNeighbors.batch`](tu-vai-dinh.md#commonneighborsbatch).*

```java 186
public List<List<Object>> pairs(String name) {
    return items(name).stream()
            .map(item -> {
                check(
                        item instanceof Collection<?> pair && pair.size() == 2,
                        "'%s' phải gồm từng cặp hai đỉnh",
                        name);
                return ((Collection<?>) item)
                        .stream().map(id -> id(name, id)).toList();
            })
            .toList();
}
```

### `AlgorithmParameters.edgeLabel`

Loại cạnh ghi trong ô này.

*Ai gọi: [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal).*

```java 200
public EdgeLabel edgeLabel(String name) {
    return graph.schema().edgeLabel(required(name).toString().strip());
}
```

### `AlgorithmParameters.id`

*Ai gọi: [`AlgorithmParameters.vertex`](#algorithmparametersvertex), [`AlgorithmParameters.vertexList`](#algorithmparametersvertexlist), [`AlgorithmParameters.pairs`](#algorithmparameterspairs).*

```java 204
private Object id(String name, Object raw) {
    return graph.find(raw).map(Vertex::id).orElseThrow(() -> missing("Không có đỉnh '%s' ở '%s'", raw, name));
}
```

- **Dòng 205.** [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.

### `AlgorithmParameters.required`

*Ai gọi: [`AlgorithmParameters.vertex`](#algorithmparametersvertex), [`AlgorithmParameters.edgeLabel`](#algorithmparametersedgelabel).*

```java 208
private Object required(String name) {
    Object raw = values.get(name);
    check(!blank(raw), "Chưa nhập '%s'", name);
    return raw;
}
```

### `AlgorithmParameters.search`

*Ai gọi: [`AlgorithmParameters.vertices`](#algorithmparametersvertices).*

```java 214
private List<Vertex> search(Search search, long limit) {
    try (Stream<Vertex> found = graph.vertices(search)) {
        return found.limit(limit).toList();
    }
}
```

- **Dòng 215.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `AlgorithmParameters.edgeLabels`

Tên các loại cạnh ghi ở ô `label` hoặc `labels`. Loại cha thì gồm mọi loại con.

*Ai gọi: [`TraversalStep.from`](may-duyet.md#traversalstepfrom-2).*

```java 221
public Set<String> edgeLabels() {
    Schema schema = graph.schema();
    return unique(Stream.of("label", "labels")
            .flatMap(name -> texts(name).stream())
            .flatMap(name -> {
                List<EdgeLabel> family = schema.family(schema.edgeLabel(name));
                check(!family.isEmpty(), "Loại cha '%s' chưa có loại con nào", name);
                return family.stream();
            })
            .map(EdgeLabel::name));
}
```

- **Dòng 223.** `Stream.of("label", "labels")`: Hai cách viết của hai bản HugeGraph, nhận cả hai. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 225.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 226.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `AlgorithmParameters.vertexLabels`

Tên các loại đỉnh ghi ở ô `label`.

*Ai gọi: [`TraversalStep.from`](may-duyet.md#traversalstepfrom-2).*

```java 234
public Set<String> vertexLabels() {
    return unique(texts("label").stream()
            .map(name -> graph.schema().vertexLabel(name).name()));
}
```

### `AlgorithmParameters.unique`

*Ai gọi: [`AlgorithmParameters.edgeLabels`](#algorithmparametersedgelabels), [`AlgorithmParameters.vertexLabels`](#algorithmparametersvertexlabels).*

```java 239
private static Set<String> unique(Stream<String> names) {
    return new LinkedHashSet<>(names.toList());
}
```

### `AlgorithmParameters.conditions`

Các điều kiện ghi ở ô `properties`, xem `ConditionText`.

*Ai gọi: [`AlgorithmParameters.vertices`](#algorithmparametersvertices), [`TraversalStep.from`](may-duyet.md#traversalstepfrom-2).*

```java 244
public List<Condition> conditions() {
    return map("properties").entrySet().stream()
            .flatMap(entry ->
                    ConditionText.read(graph.schema().property(entry.getKey()), entry.getValue(), false).stream())
            .toList();
}
```

- **Dòng 245.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 247.** [`ConditionText.read`](../graphdata/kieu.md#conditiontextread): Các giá trị trong điều kiện chưa được đổi về kiểu của thuộc tính, xem `Condition.typed`.

### `AlgorithmParameters.texts`

Các tên trong ô này, viết thành mảng hoặc cách nhau bằng dấu phẩy.

*Ai gọi: [`AlgorithmParameters.vertices`](#algorithmparametersvertices), [`AlgorithmParameters.edgeLabels`](#algorithmparametersedgelabels), [`AlgorithmParameters.vertexLabels`](#algorithmparametersvertexlabels).*

```java 252
private List<String> texts(String name) {
    return items(name).stream()
            .map(Object::toString)
            .map(String::strip)
            .filter(text -> !text.isEmpty())
            .toList();
}
```

### `AlgorithmParameters.items`

*Ai gọi: [`AlgorithmParameters.vertexList`](#algorithmparametersvertexlist), [`AlgorithmParameters.list`](#algorithmparameterslist), [`AlgorithmParameters.pairs`](#algorithmparameterspairs), [`AlgorithmParameters.texts`](#algorithmparameterstexts).*

```java 260
private List<Object> items(String name) {
    return switch (values.get(name)) {
        case null -> List.of();
        case Collection<?> items ->
            items.stream()
                    .filter(Objects::nonNull)
                    .<Object>map(item -> item)
                    .toList();
        case String text when text.isBlank() -> List.of();
        case String text -> Arrays.<Object>stream(text.split(",")).toList();
        case Object other -> List.of(other);
    };
}
```

- **Dòng 265.** `nonNull` của `Objects`: khác null.
- **Dòng 269.** Ô chữ trên màn hình cho phép gõ `An, Bình`. `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách.

### `AlgorithmParameters.map`

*Ai gọi: [`AlgorithmParameters.at`](#algorithmparametersat), [`AlgorithmParameters.conditions`](#algorithmparametersconditions).*

```java 274
private Map<String, Object> map(String name) {
    Object raw = values.get(name);
    return blank(raw) ? Map.of() : asMap(name, raw);
}
```

### `AlgorithmParameters.asMap`

*Ai gọi: [`AlgorithmParameters.list`](#algorithmparameterslist), [`AlgorithmParameters.map`](#algorithmparametersmap).*

```java 279
private static Map<String, Object> asMap(String name, Object raw) {
    check(raw instanceof Map, "'%s' không đúng dạng", name);
    Map<String, Object> map = new LinkedHashMap<>();
    ((Map<?, ?>) raw).forEach((key, value) -> map.put(key.toString(), value));
    return map;
}
```

### `AlgorithmParameters.blank`

*Ai gọi: [`AlgorithmParameters.whole`](#algorithmparameterswhole), [`AlgorithmParameters.number`](#algorithmparametersnumber), [`AlgorithmParameters.flag`](#algorithmparametersflag), [`AlgorithmParameters.text`](#algorithmparameterstext), [`AlgorithmParameters.required`](#algorithmparametersrequired), [`AlgorithmParameters.map`](#algorithmparametersmap).*

```java 286
private static boolean blank(Object raw) {
    return raw == null || raw instanceof String text && text.isBlank();
}
```

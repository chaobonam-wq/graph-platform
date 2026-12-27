# Công cụ cho trợ lý AI (MCP)

Thuộc module [`ai`](../ai.md).

Trang này có 3 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`GraphTools.java`](#graphtoolsjava) | Bean | Những việc trợ lý AI bên ngoài làm được với đồ thị, qua giao thức MCP. |
| [`McpConfig.java`](#mcpconfigjava) | Cấu hình Spring | Đưa lời dặn trong `resources/ai/mcp.txt` cho máy chủ MCP. |
| [`McpGate.java`](#mcpgatejava) | Bean | Cửa MCP đóng cho tới khi quản trị viên mở, vì qua đây dữ liệu đi thẳng tới trợ lý AI mà người dùng tự chọn. |

## `GraphTools.java`

*Bean, 319 dòng, `ai/mcp/GraphTools.java`.*

Những việc trợ lý AI bên ngoài làm được với đồ thị, qua giao thức MCP. Trợ lý có đúng quyền của chủ API token, và không có việc nào ghi thẳng vào đồ thị: muốn thêm dữ liệu thì gửi đề xuất cho người duyệt.

**MCP** (*Model Context Protocol*) là cách chuẩn để trợ lý AI như Claude Desktop gọi vào một chương trình khác. Mỗi hàm có `@McpTool` hiện ra với trợ lý như một công cụ. Phần `description` là thứ trợ lý đọc để biết khi nào nên dùng.

Sáu công cụ: năm cái chỉ đọc, một cái gửi đề xuất. **Không cái nào ghi thẳng vào đồ thị.**

**Mượn từ thư viện**

- Giao thức MCP: `CallToolResult` (kết quả của một lần trợ lý AI gọi công cụ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra), `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Spring MVC: `HttpStatus` (mã trả lời như 404), `RequestAttributes` (các giá trị gắn kèm yêu cầu), `RequestContextHolder` (lấy yêu cầu hiện tại từ luồng).

**Dùng của dự án:** [`GraphSearch`](tra-loi.md#graphsearchjava), [`GraphText`](tra-loi.md#graphtextjava), [`SchemaText`](viet-cau.md#schematextjava), [`DocumentSearch`](tai-lieu.md#documentsearchjava), [`ExtractionService`](rut-trich.md#extractionservicejava), [`ExtractionResult`](rut-trich.md#extractionresultjava), [`ExtractionResult.Entity`](rut-trich.md#extractionresultjava), [`ExtractionResult.Relation`](rut-trich.md#extractionresultjava), [`ExtractionResult.Value`](rut-trich.md#extractionresultjava), [`Proposal`](rut-trich.md#proposaljava), [`AiOptions`](cai-dat.md#aioptionsjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphQueries`](../query/hop-dong.md#graphqueriesjava), [`Language`](../query/hop-dong.md#languagejava), [`Query`](../query/hop-dong.md#queryjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`Audit`](../web/http.md#auditjava), [`ErrorStatus`](../web/http.md#errorstatusjava).

### Khai báo

```java 49
@Component
class GraphTools {
    private static final Logger LOG = LoggerFactory.getLogger(GraphTools.class);
    private static final int ROWS = 200;
    private static final int LONGEST = 40_000;
    private static final int PASSAGES = 20;

    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final SchemaCatalog schemas;
    private final GraphQueries queries;
    private final GraphSearch search;
    private final DocumentSearch documents;
    private final ExtractionService extraction;

    GraphTools(
            GraphCatalog graphs,
            PermissionService permissions,
            SchemaCatalog schemas,
            GraphQueries queries,
            GraphSearch search,
            DocumentSearch documents,
            ExtractionService extraction) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.schemas = schemas;
        this.queries = queries;
        this.search = search;
        this.documents = documents;
        this.extraction = extraction;
    }
```

- **Dòng 49.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 51.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 53.** `private static final int LONGEST = 40_000;`: Trợ lý cũng có giới hạn đọc.
- **Dòng 56.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 57.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 58.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 59.** `queries`: [`GraphQueries`](../query/hop-dong.md#graphqueriesjava). Chạy câu Gremlin và Cypher.
- **Dòng 60.** `search`: [`GraphSearch`](tra-loi.md#graphsearchjava). Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng.
- **Dòng 61.** `documents`: [`DocumentSearch`](tai-lieu.md#documentsearchjava). Tìm những đoạn tài liệu liên quan tới một câu hỏi.
- **Dòng 62.** `extraction`: [`ExtractionService`](rut-trich.md#extractionservicejava). Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở.
- **Dòng 64.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 72.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `GraphTools.NewVertex`

Một đỉnh trợ lý muốn thêm.

```java 82
record NewVertex(
        @McpToolParam(description = "Loại đỉnh, lấy trong schema")
        String label,

        @McpToolParam(description = "Tên gọi của đỉnh, các cạnh dùng tên này để chỉ tới nó")
        String name,

        @McpToolParam(description = "Tên và giá trị của từng thuộc tính", required = false)
        Map<String, Object> properties,

        @McpToolParam(description = "Câu làm căn cứ, để người duyệt đối chiếu", required = false)
        String quote) {
```

- **Dòng 82.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 83.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Loại đỉnh, lấy trong schema".
- **Dòng 86.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Tên gọi của đỉnh, các cạnh dùng tên này để chỉ tới nó".
- **Dòng 89.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Tên và giá trị của từng thuộc tính".
- **Dòng 92.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Câu làm căn cứ, để người duyệt đối chiếu".

### `GraphTools.NewVertex.entity`

*Ai gọi: [`GraphTools.proposeChanges`](#graphtoolsproposechanges).*

```java 94
private Entity entity() {
    return new Entity(label, name, values(properties), quote);
}
```

### `GraphTools.NewEdge`

Một cạnh trợ lý muốn thêm.

```java 100
record NewEdge(
        @McpToolParam(description = "Loại cạnh, lấy trong schema")
        String label,

        @McpToolParam(description = "Tên của đỉnh đầu") String from,
        @McpToolParam(description = "Tên của đỉnh cuối") String to,

        @McpToolParam(description = "Tên và giá trị của từng thuộc tính", required = false)
        Map<String, Object> properties,

        @McpToolParam(description = "Câu làm căn cứ, để người duyệt đối chiếu", required = false)
        String quote) {
```

- **Dòng 101.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Loại cạnh, lấy trong schema".
- **Dòng 104.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Tên của đỉnh đầu".
- **Dòng 105.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Tên của đỉnh cuối".
- **Dòng 107.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Tên và giá trị của từng thuộc tính".
- **Dòng 110.** [`@McpToolParam`](../annotation.md#mcptoolparam) Lời cho AI đọc: "Câu làm căn cứ, để người duyệt đối chiếu".

### `GraphTools.NewEdge.relation`

*Ai gọi: [`GraphTools.proposeChanges`](#graphtoolsproposechanges).*

```java 112
private Relation relation() {
    return new Relation(label, from, to, values(properties), quote);
}
```

### `GraphTools.values`

*Ai gọi: [`GraphTools.NewVertex.entity`](#graphtoolsnewvertexentity), [`GraphTools.NewEdge.relation`](#graphtoolsnewedgerelation).*

```java 117
private static List<Value> values(Map<String, Object> properties) {
    return properties == null
            ? List.of()
            : properties.entrySet().stream()
                    .filter(entry -> entry.getValue() != null)
                    .map(entry -> new Value(entry.getKey(), String.valueOf(entry.getValue())))
                    .toList();
}
```

- **Dòng 119.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 120.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 121.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 122.** `String.valueOf(entry.getValue())`: Đưa về chữ như [`ExtractionResult.Value`](rut-trich.md#extractionresultjava), rồi [`ProposalMerger`](rut-trich.md#proposalmergerjava) đổi kiểu theo schema. `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 123.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `GraphTools.listGraphs`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 126
@McpTool(
        name = "list_graphs",
        title = "Danh sách đồ thị",
        description = "Các đồ thị người dùng được xem. Mỗi đồ thị nằm trong một không "
                + "gian, các công cụ khác cần cả hai tên.",
        annotations =
                @McpAnnotations(
                        readOnlyHint = true,
                        destructiveHint = false,
                        idempotentHint = true,
                        openWorldHint = false))
public CallToolResult listGraphs() {
    return answer("list_graphs", null, null, () -> {
        String all = graphs.all().stream()
                .filter(graph -> permissions.on(graph.space(), graph.name()).any())
                .map(graph -> "- space: " + graph.space() + ", graph: " + graph.name() + ", tên hiển thị: "
                        + graph.nickname())
                .collect(Collectors.joining("\n"));
        return all.isEmpty() ? "Người dùng này chưa được xem đồ thị nào." : all;
    });
}
```

- **Dòng 126.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `list_graphs` cho trợ lý AI bên ngoài.
- **Dòng 133.** `readOnlyHint = true`: Báo cho trợ lý là gọi công cụ này không đổi gì, nên nó có thể không hỏi lại người dùng. Đây chỉ là lời báo, việc chặn ghi thật nằm ở máy chủ.
- **Dòng 138.** [`GraphTools.answer`](#graphtoolsanswer): Lỗi cũng là một câu trả lời, để trợ lý đọc được mà sửa. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 140.** `permissions.on(graph.space(), graph.name()).any()`: Chỉ kể những đồ thị chủ token được xem.
- **Dòng 143.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.
- **Dòng 144.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `GraphTools.describeGraph`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 148
@McpTool(
        name = "describe_graph",
        title = "Schema của đồ thị",
        description = "Các loại đỉnh, loại cạnh, thuộc tính của một đồ thị, và cách viết câu Cypher ở đây. "
                + "Gọi trước khi viết câu truy vấn.",
        annotations =
                @McpAnnotations(
                        readOnlyHint = true,
                        destructiveHint = false,
                        idempotentHint = true,
                        openWorldHint = false))
public CallToolResult describeGraph(
        @McpToolParam(description = "Tên không gian") String space,
        @McpToolParam(description = "Tên đồ thị") String graph) {
    return answer(
            "describe_graph",
            space,
            graph,
            () -> SchemaText.write(schemas.seen(open(space, graph, Access::any))) + "\n\n"
                    + AiOptions.text("cypher"));
}
```

- **Dòng 148.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `describe_graph` cho trợ lý AI bên ngoài.
- **Dòng 160.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `space`: Lời cho AI đọc: "Tên không gian".
- **Dòng 161.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `graph`: Lời cho AI đọc: "Tên đồ thị".
- **Dòng 166.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết. [`GraphTools.open`](#graphtoolsopen): Không nói rõ là không có hay không được xem, để không ai dò được tên đồ thị của người khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 167.** `AiOptions.text("cypher")`: Kèm hướng dẫn viết Cypher ở đây, vì có vài chỗ khác Neo4j.

### `GraphTools.queryGraph`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 170
@McpTool(
        name = "query_graph",
        title = "Chạy câu truy vấn",
        description =
                "Chạy một câu Cypher hoặc Gremlin chỉ đọc và trả về bảng kết quả. Câu có ghi dữ liệu bị từ chối.",
        annotations =
                @McpAnnotations(
                        readOnlyHint = true,
                        destructiveHint = false,
                        idempotentHint = true,
                        openWorldHint = false))
public CallToolResult queryGraph(
        @McpToolParam(description = "Tên không gian") String space,
        @McpToolParam(description = "Tên đồ thị") String graph,
        @McpToolParam(description = "Câu truy vấn. Nên có LIMIT") String query,
        @McpToolParam(description = "cypher (mặc định) hoặc gremlin", required = false) String language) {
    return answer("query_graph", space, graph, () -> {
        boolean gremlin = "gremlin".equalsIgnoreCase(language);
        check(
                gremlin || language == null || language.isBlank() || language.equalsIgnoreCase("cypher"),
                "language phải là cypher hoặc gremlin");
        Graph target = open(space, graph, Access::execute);
        Map<String, Object> result =
                queries.read(target, new Query(gremlin ? Language.GREMLIN : Language.CYPHER, query, null));
        return new GraphText(schemas.seen(target), ROWS, LONGEST).table((Map<?, ?>) result.get("table_view"))
                + (Boolean.TRUE.equals(result.get("result_truncated"))
                        ? "\n(máy chủ chỉ trả về " + result.get("result_limit") + " dòng đầu)"
                        : "");
    });
}
```

- **Dòng 170.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `query_graph` cho trợ lý AI bên ngoài.
- **Dòng 182.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `space`: Lời cho AI đọc: "Tên không gian".
- **Dòng 183.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `graph`: Lời cho AI đọc: "Tên đồ thị".
- **Dòng 184.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `query`: Lời cho AI đọc: "Câu truy vấn. Nên có LIMIT".
- **Dòng 185.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `language`: Lời cho AI đọc: "cypher (mặc định) hoặc gremlin".
- **Dòng 187.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.
- **Dòng 188.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 189.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 191.** `open(space, graph, Access::execute)`: Quyền chạy truy vấn.
- **Dòng 193.** `queries.read(target,`: Đường chỉ đọc: câu có lệnh ghi bị từ chối.

### `GraphTools.findVertices`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 201
@McpTool(
        name = "find_vertices",
        title = "Tìm theo tên",
        description = "Tìm những đỉnh có tên như vậy (gõ thiếu hoặc không dấu cũng được), rồi trả về phần đồ "
                + "thị quanh chúng và đường nối giữa chúng.",
        annotations =
                @McpAnnotations(
                        readOnlyHint = true,
                        destructiveHint = false,
                        idempotentHint = true,
                        openWorldHint = false))
public CallToolResult findVertices(
        @McpToolParam(description = "Tên không gian") String space,
        @McpToolParam(description = "Tên đồ thị") String graph,
        @McpToolParam(description = "Các tên cần tìm, nhiều nhất 10") List<String> names) {
    return answer("find_vertices", space, graph, () -> {
        check(names != null && !names.isEmpty(), "Chưa có tên nào để tìm");
        GraphSearch.Part part = search.around(open(space, graph, Access::execute), names);
        String more = part.complete() ? "" : "\n(đồ thị lớn nên mới dò được một phần)";
        return part.starts().isEmpty() ? "Không tìm thấy đỉnh nào có tên như vậy." + more : part.text() + more;
    });
}
```

- **Dòng 201.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `find_vertices` cho trợ lý AI bên ngoài.
- **Dòng 213.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `space`: Lời cho AI đọc: "Tên không gian".
- **Dòng 214.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `graph`: Lời cho AI đọc: "Tên đồ thị".
- **Dòng 215.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `names`: Lời cho AI đọc: "Các tên cần tìm, nhiều nhất 10".
- **Dòng 218.** [`GraphSearch.around`](tra-loi.md#graphsearcharound): Phần đồ thị quanh những đỉnh có tên như vậy.
- **Dòng 219.** `part.complete() ? "" :`: Tìm chưa hết thì nói ra, để trợ lý không kết luận "không có".

### `GraphTools.searchDocuments`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 224
@McpTool(
        name = "search_documents",
        title = "Tìm trong tài liệu",
        description = "Tìm những đoạn tài liệu của đồ thị liên quan tới một câu hỏi.",
        annotations =
                @McpAnnotations(
                        readOnlyHint = true,
                        destructiveHint = false,
                        idempotentHint = true,
                        openWorldHint = false))
public CallToolResult searchDocuments(
        @McpToolParam(description = "Tên không gian") String space,
        @McpToolParam(description = "Tên đồ thị") String graph,
        @McpToolParam(description = "Điều cần tìm") String question,
        @McpToolParam(description = "Số đoạn, mặc định 6, nhiều nhất 20", required = false) Integer limit) {
    return answer("search_documents", space, graph, () -> {
        check(question != null && !question.isBlank(), "Chưa có câu hỏi");
        DocumentSearch.Result result = documents.search(
                open(space, graph, Access::any), question, limit == null ? 6 : Math.clamp(limit, 1, PASSAGES));
        if (result.found().isEmpty()) {
            return "Không có đoạn nào liên quan.";
        }
        return result.found().stream()
                .map(found -> "## " + found.document() + ", đoạn " + found.seq() + "\n" + found.content())
                .collect(Collectors.joining("\n\n"));
    });
}
```

- **Dòng 224.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `search_documents` cho trợ lý AI bên ngoài.
- **Dòng 235.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `space`: Lời cho AI đọc: "Tên không gian".
- **Dòng 236.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `graph`: Lời cho AI đọc: "Tên đồ thị".
- **Dòng 237.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `question`: Lời cho AI đọc: "Điều cần tìm".
- **Dòng 238.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `limit`: Lời cho AI đọc: "Số đoạn, mặc định 6, nhiều nhất 20".
- **Dòng 241.** [`DocumentSearch.search`](tai-lieu.md#documentsearchsearch): Tìm theo từ và theo nghĩa rồi trộn hai danh sách theo thứ hạng: điểm của hai cách tính khác hẳn nhau nên không cộng thẳng được.
- **Dòng 242.** `clamp` của `Math`: ép số vào giữa hai mốc.

### `GraphTools.proposeChanges`

*Ai gọi: trợ lý AI bên ngoài, qua giao thức MCP.*

```java 252
@McpTool(
        name = "propose_changes",
        title = "Đề xuất dữ liệu mới",
        description = "Gửi những đỉnh và cạnh muốn thêm cho người dùng duyệt. Chưa ghi gì vào đồ thị. Loại "
                + "và thuộc tính phải có trong schema.",
        annotations = @McpAnnotations(readOnlyHint = false, destructiveHint = false, openWorldHint = false))
public CallToolResult proposeChanges(
        @McpToolParam(description = "Tên không gian") String space,
        @McpToolParam(description = "Tên đồ thị") String graph,
        @McpToolParam(description = "Tên ngắn cho đề xuất này, để người duyệt nhận ra") String title,
        @McpToolParam(description = "Các đỉnh, kể cả đỉnh đã có mà cạnh mới nối tới") List<NewVertex> vertices,
        @McpToolParam(description = "Các cạnh nối những đỉnh trên", required = false) List<NewEdge> edges) {
    return answer("propose_changes", space, graph, () -> {
        Graph target = open(space, graph, access -> access.some(Action.WRITE));
        Proposal proposal = extraction.propose(
                target,
                title,
                new ExtractionResult(
                        vertices.stream().map(NewVertex::entity).toList(),
                        edges == null
                                ? List.of()
                                : edges.stream().map(NewEdge::relation).toList()));
        return "Đã gửi đề xuất số " + proposal.id()
                + ". Chưa có gì được ghi: người dùng cần mở trang Duyệt đề xuất để xem và nhận từng mục."
                + (proposal.message() == null ? "" : "\n" + proposal.message());
    });
}
```

- **Dòng 252.** [`@McpTool`](../annotation.md#mcptool) Công cụ tên `propose_changes` cho trợ lý AI bên ngoài.
- **Dòng 259.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `space`: Lời cho AI đọc: "Tên không gian".
- **Dòng 260.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `graph`: Lời cho AI đọc: "Tên đồ thị".
- **Dòng 261.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `title`: Lời cho AI đọc: "Tên ngắn cho đề xuất này, để người duyệt nhận ra".
- **Dòng 262.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `vertices`: Lời cho AI đọc: "Các đỉnh, kể cả đỉnh đã có mà cạnh mới nối tới".
- **Dòng 263.** [`@McpToolParam`](../annotation.md#mcptoolparam) trên `edges`: Lời cho AI đọc: "Các cạnh nối những đỉnh trên".
- **Dòng 265.** `access -> access.some(Action.WRITE)`: Phải ghi được ít nhất một loại. Từng mục sẽ được kiểm lại lúc duyệt.
- **Dòng 266.** [`ExtractionService.propose`](rut-trich.md#extractionservicepropose): Ghi lại một đề xuất đã có sẵn nội dung, ví dụ do trợ lý AI bên ngoài gửi tới.

### `GraphTools.open`

Không nói rõ là không có hay không được xem, để không ai dò được tên đồ thị của người khác.

*Ai gọi: [`GraphTools.describeGraph`](#graphtoolsdescribegraph), [`GraphTools.queryGraph`](#graphtoolsquerygraph), [`GraphTools.findVertices`](#graphtoolsfindvertices), [`GraphTools.searchDocuments`](#graphtoolssearchdocuments), [`GraphTools.proposeChanges`](#graphtoolsproposechanges).*

```java 281
private Graph open(String space, String graph, Predicate<Access> allowed) {
    Access access = space == null || graph == null ? Access.NONE : permissions.on(space, graph);
    if (!access.any()) {
        throw forbidden("Không có đồ thị này, hoặc người dùng không được xem. Gọi list_graphs "
                + "để biết các đồ thị có thể dùng");
    }
    if (!allowed.test(access)) {
        throw forbidden("Người dùng không có quyền làm việc này trên đồ thị '%s'", graph);
    }
    return graphs.get(space, graph);
}
```

- **Dòng 283.** `if (!access.any()) {`: Cùng một câu cho "không có" và "không được xem". Nói khác nhau thì người lạ dò được tên đồ thị.

### `GraphTools.answer`

Lỗi cũng là một câu trả lời, để trợ lý đọc được mà sửa. Lỗi lạ thì chỉ ghi vào nhật ký của máy chủ.

*Ai gọi: [`GraphTools.listGraphs`](#graphtoolslistgraphs), [`GraphTools.describeGraph`](#graphtoolsdescribegraph), [`GraphTools.queryGraph`](#graphtoolsquerygraph), [`GraphTools.findVertices`](#graphtoolsfindvertices), [`GraphTools.searchDocuments`](#graphtoolssearchdocuments), [`GraphTools.proposeChanges`](#graphtoolsproposechanges).*

```java 294
private static CallToolResult answer(String tool, String space, String graph, Supplier<String> work) {
    int status = HttpStatus.OK.value();
    try {
        return CallToolResult.builder().addTextContent(work.get()).build();
    } catch (DomainException e) {
        status = ErrorStatus.of(e.code()).value();
        return CallToolResult.builder()
                .addTextContent(e.getMessage())
                .isError(true)
                .build();
    } catch (RuntimeException e) {
        status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        LOG.error("Lỗi khi trợ lý AI gọi {}", tool, e);
        return CallToolResult.builder()
                .addTextContent("Máy chủ gặp lỗi")
                .isError(true)
                .build();
    } finally {
        RequestContextHolder.currentRequestAttributes()
                .setAttribute(
                        Audit.DONE,
                        new Audit.Done("Trợ lý AI: " + tool, space, graph, status),
                        RequestAttributes.SCOPE_REQUEST);
    }
}
```

- **Dòng 298.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 302.** `.isError(true)`: Trợ lý đọc được câu lỗi và tự sửa tham số rồi gọi lại.
- **Dòng 306.** `error` của `Logger`: ghi một dòng lỗi. Tham số cuối là lỗi thì in cả vết của nó.
- **Dòng 311.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 312.** `RequestContextHolder.currentRequestAttributes()`: Mọi lần gọi đều tới cùng một địa chỉ `/mcp`, nên phải tự nói cho nhật ký biết công cụ nào, đồ thị nào.

## `McpConfig.java`

*Cấu hình Spring, 19 dòng, `ai/mcp/McpConfig.java`.*

Đưa lời dặn trong `resources/ai/mcp.txt` cho máy chủ MCP. Trợ lý AI nhận lời dặn này ngay khi nối vào.

**Mượn từ thư viện**

- Giao thức MCP: `StatelessSyncSpecification` (bản khai máy chủ MCP không giữ phiên), `McpServerCustomizer` (chỉnh máy chủ MCP trước khi chạy).

**Dùng của dự án:** [`AiOptions`](cai-dat.md#aioptionsjava).

### Khai báo

```java 9
@Configuration
class McpConfig {
```

- **Dòng 9.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.

### `McpConfig.instructions`

Lời dặn trợ lý nhận được ngay khi nối vào. Để ở tệp riêng vì tệp `.properties` không giữ được dấu tiếng Việt.

*Ai gọi: Spring, lúc khởi động.*

```java 15
@Bean
McpServerCustomizer<StatelessSyncSpecification> instructions() {
    return server -> server.instructions(AiOptions.text("mcp"));
}
```

- **Dòng 15.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.
- **Dòng 17.** `server.instructions(AiOptions.text("mcp"))`: Lời dặn chung cho trợ lý, đọc từ `src/main/resources/ai/mcp.txt`.

## `McpGate.java`

*Bean, 55 dòng, `ai/mcp/McpGate.java`.*

Cửa MCP đóng cho tới khi quản trị viên mở, vì qua đây dữ liệu đi thẳng tới trợ lý AI mà người dùng tự chọn. Lớp này đứng sau phần đăng nhập, nên người chưa có API token bị chặn từ trước đó.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `FilterChain` (những bộ lọc còn lại phía sau), `ServletException` (lỗi khi xử lý một yêu cầu), `HttpServletRequest` (yêu cầu HTTP gửi tới), `HttpServletResponse` (câu trả lời HTTP gửi đi).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Spring MVC: `HttpStatus` (mã trả lời như 404), `MediaType` (kiểu nội dung như JSON), `OncePerRequestFilter` (bộ lọc chạy đúng một lần mỗi yêu cầu).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`AiOptions`](cai-dat.md#aioptionsjava), [`Envelope`](../web/http.md#envelopejava).

### Khai báo

```java 21
@Component
class McpGate extends OncePerRequestFilter {
    private final AiOptions options;
    private final JsonMapper json;
    private final String path;
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `extends OncePerRequestFilter`: thừa hưởng từ thư viện: bộ lọc chạy đúng một lần mỗi yêu cầu.
- **Dòng 23.** `options`: [`AiOptions`](cai-dat.md#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 24.** `json`: đọc và viết JSON.

### `McpGate (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 27
McpGate(
        AiOptions options,
        JsonMapper json,
        @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String path) {
    this.options = options;
    this.json = json;
    this.path = path;
}
```

- **Dòng 30.** Lấy địa chỉ từ chính cấu hình của Spring AI, để hai nơi không lệch nhau. [`@Value`](../annotation.md#value) trên `path`: Lấy cài đặt `spring.ai.mcp.server.streamable-http.mcp-endpoint`, bắt buộc phải có, thiếu thì ứng dụng không khởi động.

### `McpGate.shouldNotFilter`

*Ai gọi: thư viện, qua `OncePerRequestFilter.shouldNotFilter`.*

```java 36
@Override
protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith(path);
}
```

- **Dòng 36.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 38.** `!request.getRequestURI().startsWith(path)`: Yêu cầu khác thì bộ lọc này đứng ngoài. Lưu ý: `getRequestURI` trả về địa chỉ **chưa giải mã**, xem mục "Chỗ còn yếu" ở trang tổng quan của module. `getRequestURI` của `HttpServletRequest`: địa chỉ được gọi.

### `McpGate.doFilterInternal`

*Ai gọi: thư viện, qua `OncePerRequestFilter.doFilterInternal`.*

```java 41
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
        throws ServletException, IOException {
    if (options.mcp()) {
        next.doFilter(request, response);
        return;
    }
    response.setStatus(HttpStatus.FORBIDDEN.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getWriter()
            .write(json.writeValueAsString(Envelope.error(
                    HttpStatus.FORBIDDEN, "Quản trị viên chưa mở cửa cho trợ lý AI bên ngoài", path)));
}
```

- **Dòng 44.** [`AiOptions.mcp`](cai-dat.md#aioptionsmcp): Trợ lý AI bên ngoài có được dùng máy chủ này không.
- **Dòng 45.** `doFilter` của `FilterChain`: cho yêu cầu đi tiếp sang bộ lọc sau.
- **Dòng 51.** `response.getWriter()`: Bộ lọc chạy trước Spring MVC nên phần xử lý lỗi chung không với tới, phải tự viết ra JSON.
- **Dòng 52.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

# Tài liệu và tìm trong tài liệu

Thuộc module [`ai`](../ai.md).

Trang này có 11 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`DocumentController.java`](#documentcontrollerjava) | Controller | Tài liệu của một đồ thị. |
| [`DocumentSearch.java`](#documentsearchjava) | Service | Tìm những đoạn tài liệu liên quan tới một câu hỏi. |
| [`DocumentService.java`](#documentservicejava) | Service | Tài liệu của một đồ thị. |
| [`DocumentTask.java`](#documenttaskjava) | Bean | Tính vector cho tài liệu ở nền. |
| [`Chunk.java`](#chunkjava) | Dòng của bảng SQL | Một đoạn của tài liệu, đủ ngắn để tìm cho trúng và để đưa vài đoạn vào một câu hỏi. |
| [`Document.java`](#documentjava) | Dòng của bảng SQL | Một tài liệu của đồ thị. |
| [`TextSplitter.java`](#textsplitterjava) | Lớp | Cắt chữ thành từng đoạn. |
| [`ChunkRepository.java`](#chunkrepositoryjava) | Repository | Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn. |
| [`DocumentRepository.java`](#documentrepositoryjava) | Repository | Các tài liệu người dùng đưa lên cho một đồ thị. |
| [`DocumentIndex.java`](#documentindexjava) | Bean | Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa. |
| [`TextReader.java`](#textreaderjava) | Lớp | Lấy phần chữ của một file: PDF, Word (.docx), hoặc file chữ thường như .txt, .md, .csv. |

## `DocumentController.java`

*Controller, 136 dòng, `ai/document/web/DocumentController.java`.*

Tài liệu của một đồ thị.

**Mượn từ thư viện**

- Tầng HTTP thấp nhất: `HttpServletRequest` (yêu cầu HTTP gửi tới).
- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- Spring MVC: `MediaType` (kiểu nội dung như JSON).
- Lõi Spring: `DataSize` (dung lượng, đọc được `20MB`).

**Dùng của dự án:** [`DocumentSearch`](#documentsearchjava), [`DocumentService`](#documentservicejava), [`DocumentService.Entry`](#documentservicejava), [`Document`](#documentjava), [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 34
@RestController
@RequestMapping(ApiPaths.GRAPH + "/documents")
class DocumentController {
    private static final int MOST_FOUND = 50;

    private final GraphCatalog graphs;
    private final DocumentService documents;
    private final DocumentSearch search;
    private final DataSize limit;
```

- **Dòng 34.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 35.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/documents"`.
- **Dòng 37.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 39.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 40.** `documents`: [`DocumentService`](#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 41.** `search`: [`DocumentSearch`](#documentsearchjava). Tìm những đoạn tài liệu liên quan tới một câu hỏi.
- **Dòng 42.** `limit`: dung lượng, đọc được `20MB`.

### `DocumentController (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 44
DocumentController(
        GraphCatalog graphs,
        DocumentService documents,
        DocumentSearch search,
        @Value("${graph.ai.document-limit:20MB}") DataSize limit) {
    this.graphs = graphs;
    this.documents = documents;
    this.search = search;
    this.limit = limit;
}
```

- **Dòng 48.** [`@Value`](../annotation.md#value) trên `limit`: Lấy cài đặt `graph.ai.document-limit`, không đặt thì lấy `20MB`.
- **Dòng 49.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `DocumentController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/documents`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Allow.GraphReader
@GetMapping
Object page(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(required = false) String query,
        Paging paging) {
    return Page.cut(
                    Names.search(
                            documents.list(graphs.get(space, graph)),
                            query,
                            entry -> entry.document().name()),
                    paging)
            .map(DocumentController::view);
}
```

- **Dòng 55.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 56.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 58.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 60.** [`@RequestParam`](../annotation.md#requestparam) trên `query`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 62.** `return Page.cut(`: Danh sách tài liệu của một đồ thị ngắn, nên lấy hết rồi lọc và cắt trang trong bộ nhớ.
- **Dòng 63.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.
- **Dòng 66.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 68.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `DocumentController.add`

Nhận một file; nội dung yêu cầu chính là file.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/documents`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 72
@Audit("Tải lên tài liệu")
@Allow.GraphWriter
@PostMapping(consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
Object add(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String name,
        @RequestParam(defaultValue = "false") boolean replace,
        HttpServletRequest request)
        throws IOException {
    about(name);
    byte[] file = request.getInputStream().readNBytes((int) limit.toBytes() + 1);
    check(file.length <= limit.toBytes(), "Tài liệu lớn quá %d MB", limit.toMegabytes());
    return view(new Entry(documents.add(graphs.get(space, graph), name, file, replace), 0));
}
```

- **Dòng 72.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tải lên tài liệu".
- **Dòng 73.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 74.** `consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE`: Thân yêu cầu chính là file, không phải biểu mẫu nhiều phần. Gửi bằng `curl --data-binary @file` là được. [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới ``, tính tiếp từ địa chỉ gốc của controller. `consumes` chỉ nhận đúng kiểu nội dung đó.
- **Dòng 78.** [`@RequestParam`](../annotation.md#requestparam) trên `name`: Lấy từ phần sau dấu `?`.
- **Dòng 79.** [`@RequestParam`](../annotation.md#requestparam) trên `replace`: Lấy từ phần sau dấu `?`, không gửi thì là `false`.
- **Dòng 83.** `readNBytes((int) limit.toBytes() + 1)`: Lại mẹo đọc dư một byte để biết quá giới hạn.
- **Dòng 84.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 85.** [`DocumentService.add`](#documentserviceadd): Thêm tài liệu.

### `DocumentController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/documents/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 88
@Audit("Xóa tài liệu")
@Allow.GraphWriter
@DeleteMapping("/{id}")
void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph found = graphs.get(space, graph);
    about(documents.get(found, id).name());
    documents.delete(found, id);
}
```

- **Dòng 88.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa tài liệu".
- **Dòng 89.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 90.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `DocumentController.chunks`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/documents/{id}/chunks`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 97
@Allow.GraphReader
@GetMapping("/{id}/chunks")
Object chunks(@PathVariable String space, @PathVariable String graph, @PathVariable long id, Paging paging) {
    return documents
            .page(documents.get(graphs.get(space, graph), id), paging)
            .map(chunk -> Map.of("seq", chunk.seq(), "content", chunk.content()));
}
```

- **Dòng 97.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 98.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{id}/chunks`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 102.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `DocumentController.search`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/documents/search`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 105
@Allow.GraphReader
@GetMapping("/search")
Object search(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String query,
        @RequestParam(defaultValue = "10") int limit) {
    check(!query.isBlank() && query.length() <= 2_000, "Câu cần tìm dài từ 1 đến 2000 ký tự");
    return search.search(graphs.get(space, graph), query, Math.clamp(limit, 1, MOST_FOUND));
}
```

- **Dòng 105.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 106.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/search`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 111.** [`@RequestParam`](../annotation.md#requestparam) trên `limit`: Lấy từ phần sau dấu `?`, không gửi thì là `10`.
- **Dòng 112.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 113.** `Math.clamp(limit, 1, MOST_FOUND)`: Kéo con số về trong khoảng 1 tới 50, thay vì báo lỗi. `clamp` của `Math`: ép số vào giữa hai mốc.

### `DocumentController.embed`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/documents/vectors`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 116
@Audit("Tính vector cho tài liệu")
@Allow.GraphWriter
@PostMapping("/vectors")
Object embed(@PathVariable String space, @PathVariable String graph) {
    return Map.of("task_id", documents.embed(graphs.get(space, graph)).id());
}
```

- **Dòng 116.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Tính vector cho tài liệu".
- **Dòng 117.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 118.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/vectors`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 120.** [`DocumentService.embed`](#documentserviceembed): Tính vector cho những đoạn chưa có, hoặc có rồi nhưng của mô hình khác.

### `DocumentController.view`

*Ai gọi: [`DocumentController.page`](#documentcontrollerpage), [`DocumentController.add`](#documentcontrolleradd).*

```java 123
private static Map<String, Object> view(Entry entry) {
    Document document = entry.document();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", document.id());
    view.put("name", document.name());
    view.put("size", document.size());
    view.put("chunks", document.chunks());
    view.put("vectors", entry.vectors());
    view.put("problem", document.problem());
    view.put("creator", document.creator());
    view.put("created_at", document.createdAt());
    return view;
}
```

- **Dòng 125.** `Map<String, Object> view = new LinkedHashMap<>();`: `Map.of` không nhận `null`, mà `problem` có thể trống. Nó cũng không giữ thứ tự.

## `DocumentSearch.java`

*Service, 92 dòng, `ai/document/application/DocumentSearch.java`.*

Tìm những đoạn tài liệu liên quan tới một câu hỏi.

Hai cách tìm bù cho nhau:

| | Theo từ | Theo nghĩa |
|---|---|---|
| Cách làm | Đếm từ trùng nhau | So hai vector |
| Giỏi | Tên riêng, mã số | "nghỉ phép" tìm ra "được vắng mặt" |
| Kém | Từ đồng nghĩa | Mã số, tên lạ |
| Cần mô hình AI | Không | Có |

Trộn hai danh sách gọi là *hybrid search*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Chunk`](#chunkjava), [`DocumentIndex`](#documentindexjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 17
@Service
public class DocumentSearch {
    /** Mỗi cách tìm lấy ngần này đoạn rồi mới trộn lại. */
    private static final int EACH = 40;
    /** Hằng số của cách trộn Reciprocal Rank Fusion, theo bài báo gốc. */
    private static final int RANK_BASE = 60;
```

- **Dòng 17.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 30.** `documents`: [`DocumentService`](#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 31.** `index`: [`DocumentIndex`](#documentindexjava). Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa.
- **Dòng 32.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 34.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `DocumentSearch.Found`

Một đoạn tìm được.

```java 25
public record Found(long documentId, String document, int seq, String content) {}
```

- **Dòng 25.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `DocumentSearch.Result`

- `wordsOnly`: vì sao lần này chỉ tìm theo từ, null nếu tìm được cả theo nghĩa

```java 28
public record Result(List<Found> found, String wordsOnly) {}
```

### `DocumentSearch.search`

Tìm theo từ và theo nghĩa rồi trộn hai danh sách theo thứ hạng: điểm của hai cách tính khác hẳn nhau nên không cộng thẳng được. Chưa có mô hình tạo vector, hoặc nó đang hỏng, thì vẫn tìm theo từ.

*Ai gọi: [`AnswerService.byDocuments`](tra-loi.md#answerservicebydocuments), [`DocumentController.search`](#documentcontrollersearch), [`GraphTools.searchDocuments`](mcp.md#graphtoolssearchdocuments). Kiểm thử gọi thẳng: `DocumentTest`.*

```java 44
public Result search(Graph graph, String question, int limit) {
    documents.checkReadable(graph);
    List<Long> words = index.byWords(graph.id(), question, EACH);
    List<Long> meaning = List.of();
    String problem = aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).orElse(null);
    if (problem == null) {
        try {
            float[] vector = aiGateway.embedQuestion(question);
            meaning = index.byMeaning(
                    graph.id(), aiGateway.name(ModelPurpose.EMBEDDING).orElseThrow(), vector, EACH);
            if (meaning.isEmpty()) {
                problem = "Tài liệu chưa được tính vector";
            }
        } catch (DomainException e) {
            problem = e.getMessage();
        }
    }
    List<Chunk> chunks = documents.chunks(fuse(words, meaning, limit));
    Map<Long, String> names = documents.names(chunks);
    return new Result(
            chunks.stream()
                    .map(chunk -> new Found(
                            chunk.documentId(),
                            names.getOrDefault(chunk.documentId(), ""),
                            chunk.seq(),
                            chunk.content()))
                    .toList(),
            problem);
}
```

- **Dòng 45.** `documents.checkReadable(graph);`: Kiểm quyền ở ngay cửa vào, vì nhiều nơi gọi tới đây.
- **Dòng 46.** [`DocumentIndex.byWords`](#documentindexbywords): Số hiệu các đoạn có nhiều từ của câu hỏi nhất, hợp nhất đứng trước.
- **Dòng 47.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 48.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. [`AiGateway.obstacle`](cai-dat.md#aigatewayobstacle): Vì sao chưa làm được việc này, hoặc rỗng nếu làm được.
- **Dòng 51.** [`AiGateway.embedQuestion`](cai-dat.md#aigatewayembedquestion): Vector của một câu hỏi, để so với vector của các đoạn tài liệu.
- **Dòng 52.** [`DocumentIndex.byMeaning`](#documentindexbymeaning): Số hiệu các đoạn có nghĩa gần câu hỏi nhất.
- **Dòng 53.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`AiGateway.name`](cai-dat.md#aigatewayname): Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật.
- **Dòng 57.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 58.** `problem = e.getMessage();`: Mô hình hỏng không làm hỏng việc tìm. Người dùng vẫn có kết quả, kèm lời giải thích.
- **Dòng 61.** [`DocumentService.chunks`](#documentservicechunks): Các đoạn theo đúng thứ tự số hiệu đưa vào. [`DocumentSearch.fuse`](#documentsearchfuse): Mỗi danh sách cho một điểm là 1 / (60 + thứ hạng); đứng cao ở cả hai danh sách thì lên đầu.
- **Dòng 62.** [`DocumentService.names`](#documentservicenames): Tên các tài liệu này, để ghi nguồn cho từng đoạn.
- **Dòng 64.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 65.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 67.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 70.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `DocumentSearch.fuse`

Mỗi danh sách cho một điểm là 1 / (60 + thứ hạng); đứng cao ở cả hai danh sách thì lên đầu. Bằng điểm thì tin phần tìm theo nghĩa hơn: tìm theo từ dễ trúng nhầm vì những chữ ngắn hay gặp như "đi", "khi".

Ví dụ: đoạn A đứng thứ 1 theo từ và thứ 3 theo nghĩa được `1/61 + 1/63`. Đoạn B chỉ đứng thứ 1 theo nghĩa được `1/61`. A lên trước.

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch). Kiểm thử gọi thẳng: `DocumentSearchTest`.*

```java 78
static List<Long> fuse(List<Long> words, List<Long> meaning, int limit) {
    Map<Long, Double> scores = new HashMap<>();
    for (List<Long> list : List.of(words, meaning)) {
        for (int i = 0; i < list.size(); i++) {
            scores.merge(list.get(i), 1.0 / (RANK_BASE + i + 1), Double::sum);
        }
    }
    Comparator<Long> best = Comparator.comparingDouble((Long id) -> -scores.get(id))
            .thenComparingInt(id -> meaning.contains(id) ? meaning.indexOf(id) : EACH);
    return scores.keySet().stream()
            .sorted(best.thenComparing(Comparator.naturalOrder()))
            .limit(limit)
            .toList();
}
```

- **Dòng 80.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 82.** `merge`: chưa có thì đặt, có rồi thì cộng thêm. `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.
- **Dòng 85.** `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 86.** `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 88.** `thenComparing(Comparator.naturalOrder())`: Bằng nhau mọi mặt thì theo số hiệu, để cùng câu hỏi luôn ra cùng thứ tự. `sorted` của `Stream`: sắp thứ tự. `thenComparing` của `Comparator`: bằng nhau thì so tiếp giá trị này.
- **Dòng 89.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `DocumentSearch.documents`

```java 30
private final DocumentService documents;
```

### `DocumentSearch.index`

```java 31
private final DocumentIndex index;
```

### `DocumentSearch.aiGateway`

```java 32
private final AiGateway aiGateway;
```

### `DocumentSearch.DocumentSearch`

```java 34
DocumentSearch(DocumentService documents, DocumentIndex index, AiGateway aiGateway) {
    this.documents = documents;
    this.index = index;
    this.aiGateway = aiGateway;
}
```

## `DocumentService.java`

*Service, 219 dòng, `ai/document/application/DocumentService.java`.*

Tài liệu của một đồ thị. Trong tài liệu có thể có bất cứ thứ gì, không chia theo loại đỉnh loại cạnh được, nên chỉ người xem được cả đồ thị mới thấy.

Danh sách, thêm, xóa tài liệu. Tài liệu được cắt thành **đoạn**; mọi việc tìm kiếm làm trên đoạn chứ không trên cả file.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `IntStream` (dòng số nguyên).
- Giao dịch SQL: `TransactionPhase` (trước hay sau khi chốt).

**Dùng của dự án:** [`Chunk`](#chunkjava), [`Document`](#documentjava), [`TextSplitter`](#textsplitterjava), [`DocumentIndex`](#documentindexjava), [`TextReader`](#textreaderjava), [`ChunkRepository`](#chunkrepositoryjava), [`DocumentRepository`](#documentrepositoryjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 46
@Service
public class DocumentService {
    static final String TASK = "document";
    private static final int LONGEST_NAME = 200;
```

- **Dòng 46.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 48.** `static final String TASK = "document";`: Tên loại tác vụ nền. [`DocumentTask`](#documenttaskjava) trả về đúng tên này ở `type()`, nhờ vậy module [`task`](../task.md) biết giao việc cho ai.
- **Dòng 54.** `documents`: [`DocumentRepository`](#documentrepositoryjava). Các tài liệu người dùng đưa lên cho một đồ thị.
- **Dòng 55.** `chunks`: [`ChunkRepository`](#chunkrepositoryjava). Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn.
- **Dòng 56.** `index`: [`DocumentIndex`](#documentindexjava). Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa.
- **Dòng 57.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 58.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 59.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.

### `DocumentService.Entry`

- `vectors`: số đoạn đã tìm theo nghĩa được

```java 52
public record Entry(Document document, int vectors) {}
```

### `DocumentService.readable`

*Ai gọi: [`AnswerService.question`](tra-loi.md#answerservicequestion), [`AnswerService.about`](tra-loi.md#answerserviceabout), [`AnswerService.byDocuments`](tra-loi.md#answerservicebydocuments), [`DocumentService.checkReadable`](#documentservicecheckreadable), [`AiStatusController.status`](cai-dat.md#aistatuscontrollerstatus).*

```java 76
public boolean readable(Graph graph) {
    return permissions.on(graph.space(), graph.name()).whole(Action.READ);
}
```

- **Dòng 77.** `.whole(Action.READ)`: "Xem được **cả** đồ thị", khác với "xem được một phần".

### `DocumentService.writable`

*Ai gọi: [`DocumentService.checkWritable`](#documentservicecheckwritable), [`AiStatusController.status`](cai-dat.md#aistatuscontrollerstatus).*

```java 80
public boolean writable(Graph graph) {
    Access access = permissions.on(graph.space(), graph.name());
    return access.whole(Action.READ) && access.whole(Action.WRITE);
}
```

### `DocumentService.checkReadable`

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch), [`DocumentService.list`](#documentservicelist), [`DocumentService.get`](#documentserviceget).*

```java 85
void checkReadable(Graph graph) {
    if (!readable(graph)) {
        throw forbidden("Tài liệu chỉ dành cho người xem được cả đồ thị");
    }
}
```

### `DocumentService.checkWritable`

*Ai gọi: [`DocumentService.add`](#documentserviceadd), [`DocumentService.delete`](#documentservicedelete), [`DocumentService.embed`](#documentserviceembed).*

```java 91
private void checkWritable(Graph graph) {
    if (!writable(graph)) {
        throw forbidden("Chỉ người ghi được mọi loại của đồ thị mới thêm và xóa được tài liệu");
    }
}
```

### `DocumentService.list`

*Ai gọi: [`DocumentController.page`](#documentcontrollerpage).*

```java 97
public List<Entry> list(Graph graph) {
    checkReadable(graph);
    Map<Long, Integer> vectors = aiGateway
            .name(ModelPurpose.EMBEDDING)
            .map(model -> documents.embedded(graph.id(), model).stream()
                    .collect(Collectors.toMap(
                            DocumentRepository.Embedded::documentId, DocumentRepository.Embedded::vectors)))
            .orElse(Map.of());
    return documents.findByGraphIdOrderByIdDesc(graph.id()).stream()
            .map(document -> new Entry(document, vectors.getOrDefault(document.id(), 0)))
            .toList();
}
```

- **Dòng 100.** [`AiGateway.name`](cai-dat.md#aigatewayname): Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật.
- **Dòng 101.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.
- **Dòng 102.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.
- **Dòng 106.** Tài liệu chưa có vector nào thì không có trong kết quả đếm, nên mặc định là 0.

### `DocumentService.get`

*Ai gọi: [`DocumentService.delete`](#documentservicedelete), [`DocumentController.delete`](#documentcontrollerdelete), [`DocumentController.chunks`](#documentcontrollerchunks), [`ExtractionService.titleFor`](rut-trich.md#extractionservicetitlefor), [`ExtractionService.read`](rut-trich.md#extractionserviceread), [`ExtractTask.read`](rut-trich.md#extracttaskread) và 1 chỗ khác.*

```java 110
public Document get(Graph graph, long id) {
    checkReadable(graph);
    return documents
            .findById(id)
            .filter(document -> document.graphId() == graph.id())
            .orElseThrow(() -> missing("Không có tài liệu %d", id));
}
```

- **Dòng 113.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 114.** `filter(document -> document.graphId() == graph.id())`: Số hiệu tài liệu là số tự tăng, ai cũng đoán được. Phải kiểm nó đúng thuộc đồ thị trong địa chỉ, nếu không người của đồ thị này đọc được tài liệu của đồ thị kia. `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `DocumentService.page`

*Ai gọi: [`DocumentController.chunks`](#documentcontrollerchunks).*

```java 118
public Page<Chunk> page(Document document, Paging paging) {
    return Page.of(
            chunks.page(document.id(), paging.offset(), paging.all() ? document.chunks() : paging.size()),
            document.chunks(),
            paging);
}
```

### `DocumentService.contents`

Mọi đoạn của một tài liệu, theo thứ tự.

*Ai gọi: [`ExtractionService.read`](rut-trich.md#extractionserviceread), [`ExtractTask.read`](rut-trich.md#extracttaskread), [`ProposalController.suggest`](rut-trich.md#proposalcontrollersuggest).*

```java 126
public List<String> contents(Document document) {
    return chunks.findByDocumentIdOrderBySeq(document.id()).stream()
            .map(Chunk::content)
            .toList();
}
```

### `DocumentService.add`

Thêm tài liệu. Tìm theo từ được ngay; vector thì tính ở nền sau, nếu quản trị viên đã bật.

- `replace`: có tài liệu trùng tên thì thay, không thì báo trùng

*Ai gọi: [`DocumentController.add`](#documentcontrolleradd). Kiểm thử gọi thẳng: `AnswerTest`, `DocumentTest`, `McpTest`.*

```java 137
@Transactional
public Document add(Graph graph, String name, byte[] file, boolean replace) {
    checkWritable(graph);
    String title = name == null ? "" : name.strip();
    check(!title.isEmpty() && title.length() <= LONGEST_NAME, "Tên tài liệu dài từ 1 đến %d ký tự", LONGEST_NAME);
    List<String> parts = TextSplitter.split(TextReader.read(file));
    Optional<Document> old = documents.findByGraphIdAndName(graph.id(), title);
    if (old.isPresent()) {
        if (!replace) {
            throw conflict("Đã có tài liệu tên '%s'", title);
        }
        documents.delete(old.get());
    }
    Document document = documents.save(new Document(
            null, graph.id(), title, file.length, parts.size(), 1, null, CurrentUser.name(), LocalDateTime.now()));
    chunks.saveAll(IntStream.range(0, parts.size())
            .mapToObj(i -> new Chunk(null, document.id(), i + 1, parts.get(i), null, null))
            .toList());
    if (aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).isEmpty()) {
        submit(graph);
    }
    return document;
}
```

- **Dòng 137.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 140.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 141.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 142.** Đọc chữ ra trước, cắt đoạn sau. File không đọc được thì dừng ở đây, chưa đụng tới SQL.
- **Dòng 144.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 145.** `if (!replace) {`: Mã 409. Giao diện hỏi "có thay không?" rồi gửi lại với `replace=true`.
- **Dòng 148.** `delete` của `CrudRepository`: xóa dòng này.
- **Dòng 150.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 151.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 152.** `chunks.saveAll(`: Đoạn đánh số từ 1, vì số này hiện ra cho người dùng: "đoạn 3". `saveAll` của `ListCrudRepository`: lưu nhiều dòng. `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 153.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng.
- **Dòng 155.** Có mô hình tạo vector thì tính luôn ở nền. Chưa có thì vẫn tìm được theo từ. `isEmpty` của `Optional`: có phải là không có giá trị không.

### `DocumentService.delete`

*Ai gọi: [`DocumentController.delete`](#documentcontrollerdelete).*

```java 161
@Transactional
public void delete(Graph graph, long id) {
    checkWritable(graph);
    documents.delete(get(graph, id));
}
```

- **Dòng 161.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.

### `DocumentService.embed`

Tính vector cho những đoạn chưa có, hoặc có rồi nhưng của mô hình khác.

*Ai gọi: [`DocumentController.embed`](#documentcontrollerembed).*

```java 168
@Transactional
public Task embed(Graph graph) {
    checkWritable(graph);
    aiGateway.obstacle(ModelPurpose.EMBEDDING, Sends.DATA).ifPresent(reason -> {
        throw conflict("%s", reason);
    });
    check(
            chunks.countWithoutVector(
                            graph.id(),
                            aiGateway.name(ModelPurpose.EMBEDDING).orElseThrow())
                    > 0,
            "Mọi tài liệu đều đã tìm theo nghĩa được");
    return submit(graph);
}
```

- **Dòng 168.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 171.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 174.** `check(`: Không còn gì để tính thì nói thẳng, không tạo một tác vụ chạy xong ngay.

### `DocumentService.submit`

*Ai gọi: [`DocumentService.add`](#documentserviceadd), [`DocumentService.embed`](#documentserviceembed).*

```java 183
private Task submit(Graph graph) {
    // Tác vụ đang đợi tới lượt sẽ làm luôn cả tài liệu vừa thêm.
    return tasks.last(graph, TASK)
            .filter(last -> last.status() == Task.Status.NEW)
            .orElseGet(() -> tasks.submit(graph, TASK, "Tính vector cho tài liệu", Map.of()));
}
```

- **Dòng 185.** [`BackgroundTasks.last`](../task/tac-vu.md#backgroundtasksjava): Tác vụ gửi gần đây nhất của một loại, hoặc rỗng nếu chưa có.
- **Dòng 186.** `filter(last -> last.status() == Task.Status.NEW)`: Tải lên 10 file liền nhau thì chỉ cần một tác vụ. Tác vụ còn đang đợi sẽ thấy cả 10.
- **Dòng 187.** `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính. [`BackgroundTasks.submit`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ người dùng gửi.

### `DocumentService.onGraphDeleted`

Chạy **trong** giao dịch xóa đồ thị: SQL mất cùng lúc hoặc không mất gì.

*Ai gọi: Spring, khi có sự kiện.*

```java 190
@EventListener
void onGraphDeleted(GraphDeleted event) {
    documents.deleteByGraph(event.graph().id());
}
```

- **Dòng 190.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `DocumentService.afterGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 195
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
void afterGraphDeleted(GraphDeleted event) {
    index.forget(event.graph().id());
}
```

- **Dòng 195.** Chỉ mục Lucene không thuộc giao dịch SQL. Xóa trước mà SQL quay lui thì chỉ mục thiếu dữ liệu, nên đợi SQL chốt rồi mới xóa. [`@TransactionalEventListener`](../annotation.md#transactionaleventlistener) Chạy khi có sự kiện `GraphDeleted`, sau khi giao dịch đã chốt.
- **Dòng 197.** [`DocumentIndex.forget`](#documentindexforget): Đồ thị đã bị xóa thì chữ của tài liệu cũng không được nằm lại trên đĩa.

### `DocumentService.onAccountDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 200
@EventListener
void onAccountDeleted(AccountDeleted event) {
    documents.forget(event.username());
}
```

- **Dòng 200.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.

### `DocumentService.names`

Tên các tài liệu này, để ghi nguồn cho từng đoạn.

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch).*

```java 206
Map<Long, String> names(List<Chunk> found) {
    return documents
            .findAllById(found.stream().map(Chunk::documentId).distinct().toList())
            .stream()
            .collect(Collectors.toMap(Document::id, Document::name));
}
```

- **Dòng 208.** `findAllById` của `ListCrudRepository`: đọc nhiều dòng theo khóa chính. `distinct` của `Stream`: bỏ phần tử trùng.

### `DocumentService.chunks`

Các đoạn theo đúng thứ tự số hiệu đưa vào. Đoạn vừa bị xóa thì không có trong kết quả.

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch).*

```java 214
List<Chunk> chunks(List<Long> ids) {
    Map<Long, Chunk> found = chunks.findAllById(ids).stream().collect(Collectors.toMap(Chunk::id, chunk -> chunk));
    return new ArrayList<>(
            ids.stream().filter(found::containsKey).map(found::get).toList());
}
```

- **Dòng 217.** `ids.stream().filter(found::containsKey).map(found::get)`: `findAllById` không hứa giữ thứ tự, mà thứ tự ở đây là thứ hạng tìm kiếm. Xếp lại theo danh sách số hiệu. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `DocumentService.documents`

```java 54
private final DocumentRepository documents;
```

### `DocumentService.chunks`

```java 55
private final ChunkRepository chunks;
```

### `DocumentService.index`

```java 56
private final DocumentIndex index;
```

### `DocumentService.aiGateway`

```java 57
private final AiGateway aiGateway;
```

### `DocumentService.permissions`

```java 58
private final PermissionService permissions;
```

### `DocumentService.tasks`

```java 59
private final BackgroundTasks tasks;
```

### `DocumentService.DocumentService`

```java 61
DocumentService(
        DocumentRepository documents,
        ChunkRepository chunks,
        DocumentIndex index,
        AiGateway aiGateway,
        PermissionService permissions,
        BackgroundTasks tasks) {
    this.documents = documents;
    this.chunks = chunks;
    this.index = index;
    this.aiGateway = aiGateway;
    this.permissions = permissions;
    this.tasks = tasks;
}
```

## `DocumentTask.java`

*Bean, 96 dòng, `ai/document/application/DocumentTask.java`.*

Tính vector cho tài liệu ở nền. Đoạn nào xong là lưu ngay, nên bị dừng giữa chừng thì lần sau làm tiếp từ đó.

Tính vector có thể mất nhiều phút với tài liệu dài, nên làm ở nền.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian), `ReentrantLock` (khóa mà luồng đang giữ vào lại được).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`Chunk`](#chunkjava), [`DocumentIndex`](#documentindexjava), [`ChunkRepository`](#chunkrepositoryjava), [`DocumentRepository`](#documentrepositoryjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 22
@Component
class DocumentTask implements TaskHandler {
    private static final int TOGETHER = 32;

    private final ChunkRepository chunks;
    private final DocumentRepository documents;
    private final DocumentIndex index;
    private final AiGateway aiGateway;
    private final TransactionTemplate transaction;
    /** Hai tác vụ cùng chạy thì sẽ tính trùng nhau, mà mỗi lần tính có thể mất tiền, nên lần lượt từng cái. */
    private final ReentrantLock turn = new ReentrantLock();

    DocumentTask(
            ChunkRepository chunks,
            DocumentRepository documents,
            DocumentIndex index,
            AiGateway aiGateway,
            TransactionTemplate transaction) {
        this.chunks = chunks;
        this.documents = documents;
        this.index = index;
        this.aiGateway = aiGateway;
        this.transaction = transaction;
    }
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 26.** `chunks`: [`ChunkRepository`](#chunkrepositoryjava). Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn.
- **Dòng 27.** `documents`: [`DocumentRepository`](#documentrepositoryjava). Các tài liệu người dùng đưa lên cho một đồ thị.
- **Dòng 28.** `index`: [`DocumentIndex`](#documentindexjava). Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa.
- **Dòng 29.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 30.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `DocumentTask.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 47
@Override
public String type() {
    return DocumentService.TASK;
}
```

- **Dòng 47.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `DocumentTask.run`

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 52
@Override
public Object run(TaskRun task) throws InterruptedException {
    while (!turn.tryLock(1, TimeUnit.SECONDS)) {
        task.progress(0);
    }
    try {
        return Map.of("chunks", embed(task));
    } finally {
        turn.unlock();
    }
}
```

- **Dòng 54.** `while (!turn.tryLock(1, TimeUnit.SECONDS)) {`: Mỗi giây thử lấy lượt một lần. Gọi `progress` giữa các lần thử để người dùng bấm hủy thì dừng được ngay cả khi còn đang đợi.
- **Dòng 55.** [`TaskRun.progress`](../task/tac-vu.md#taskrunjava): Báo đã làm được bao nhiêu phần trăm.
- **Dòng 59.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 60.** `unlock` của `ReentrantLock`: nhả khóa. Luôn đặt trong `finally` để lỗi cũng nhả.

### `DocumentTask.embed`

*Ai gọi: [`DocumentTask.run`](#documenttaskrun).*

```java 64
private long embed(TaskRun task) {
    long done = 0;
    Set<Long> touched = new HashSet<>();
    String problem = null;
    try {
        while (true) {
            String model = aiGateway.name(ModelPurpose.EMBEDDING).orElse("");
            List<Chunk> batch = chunks.withoutVector(task.graphId(), model, TOGETHER);
            if (batch.isEmpty()) {
                return done;
            }
            batch.forEach(chunk -> touched.add(chunk.documentId()));
            List<float[]> vectors =
                    aiGateway.embed(batch.stream().map(Chunk::content).toList());
            transaction.executeWithoutResult(_ -> {
                for (int i = 0; i < batch.size(); i++) {
                    chunks.embed(batch.get(i).id(), Chunk.bytes(vectors.get(i)), model);
                }
            });
            done += batch.size();
            task.progress((int) (done * 100 / (done + chunks.countWithoutVector(task.graphId(), model))));
        }
    } catch (DomainException e) {
        problem = e.getMessage();
        throw e;
    } finally {
        String message = problem;
        transaction.executeWithoutResult(_ -> touched.forEach(id -> documents.changed(id, message)));
        // Chép sang chỉ mục luôn ở đây, để người tìm đầu tiên không phải chờ.
        index.update(task.graphId());
    }
}
```

- **Dòng 70.** [`AiGateway.name`](cai-dat.md#aigatewayname): Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật.
- **Dòng 71.** Hỏi SQL "còn đoạn nào chưa có?" ở mỗi vòng. Nhờ vậy tắt máy rồi chạy lại là tự làm tiếp, không cần nhớ đang ở đâu.
- **Dòng 75.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 77.** [`AiGateway.embed`](cai-dat.md#aigatewayembed): Đổi từng đoạn chữ thành một vector có độ dài bằng 1, theo đúng thứ tự gửi vào.
- **Dòng 78.** `transaction.executeWithoutResult(_ -> {`: Mở giao dịch **sau** khi mô hình trả lời. Mở trước thì giữ kết nối SQL suốt lúc chờ mô hình. `executeWithoutResult` của `TransactionOperations`: chạy đoạn mã trong một giao dịch riêng.
- **Dòng 91.** `touched.forEach(id -> documents.changed(id, message))`: Tăng phiên bản của những tài liệu vừa đổi. [`DocumentIndex`](#documentindexjava) thấy phiên bản khác thì chép lại.
- **Dòng 93.** `index.update(task.graphId());`: Nằm trong `finally`: tính được bao nhiêu thì đưa vào chỉ mục bấy nhiêu, kể cả khi lỗi giữa chừng.

## `Chunk.java`

*Dòng của bảng SQL, 27 dòng, `ai/document/domain/Chunk.java`.*

Một đoạn của tài liệu, đủ ngắn để tìm cho trúng và để đưa vài đoạn vào một câu hỏi.

- `seq`: số thứ tự trong tài liệu, từ 1
- `vector`: các số thực nối liền nhau, null nếu chưa tính
- `embeddedBy`: tên mô hình đã tính ra vector. Vector của hai mô hình khác nhau thì không so với nhau được

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).

### Khai báo

```java 14
@Table("document_chunk")
public record Chunk(@Id Long id, long documentId, int seq, String content, byte[] vector, String embeddedBy) {
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `document_chunk`.
- **Dòng 15.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `Chunk.bytes`

*Ai gọi: [`DocumentTask.embed`](#documenttaskembed).*

```java 16
public static byte[] bytes(float[] vector) {
    ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES);
    buffer.asFloatBuffer().put(vector);
    return buffer.array();
}
```

- **Dòng 17.** `ByteBuffer.allocate(vector.length * Float.BYTES)`: SQL không có kiểu "mảng số thực" dùng chung cho mọi hãng, nên cất thành dãy byte: mỗi số 4 byte. `allocate` của `ByteBuffer`: tạo vùng byte mới.

### `Chunk.floats`

Chiều ngược lại của [`Chunk.bytes`](#chunkbytes).

*Ai gọi: [`DocumentIndex.write`](#documentindexwrite).*

```java 22
public float[] floats() {
    float[] floats = new float[vector.length / Float.BYTES];
    ByteBuffer.wrap(vector).asFloatBuffer().get(floats);
    return floats;
}
```

- **Dòng 23.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 24.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.

## `Document.java`

*Dòng của bảng SQL, 24 dòng, `ai/document/domain/Document.java`.*

Một tài liệu của đồ thị. Chỉ giữ chữ, không giữ file gốc.

File gốc không được giữ. Muốn đổi cách cắt đoạn thì phải tải file lên lại.

- `chunks`: số đoạn
- `version`: tăng mỗi khi các đoạn thay đổi
- `problem`: vì sao chưa tính được vector, null nếu không có gì

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 14
@Table
public record Document(
        @Id Long id,
        long graphId,
        String name,
        long size,
        int chunks,
        long version,
        String problem,
        String creator,
        LocalDateTime createdAt) {}
```

- **Dòng 14.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `document`.
- **Dòng 16.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `TextSplitter.java`

*Lớp, 65 dòng, `ai/document/domain/TextSplitter.java`.*

Cắt chữ thành từng đoạn. Cố không cắt giữa câu; hai đoạn liền nhau có chung vài câu, để ý nằm vắt qua chỗ cắt vẫn tìm ra được.

Cắt cứ 1.200 ký tự một lần thì có câu bị đứt làm đôi, tìm nửa nào cũng không trúng. Lớp này gom từng **câu**:

```text
câu 1 + câu 2 + câu 3 + câu 4   → đoạn 1 (tối đa 1.200 ký tự)
                câu 4 + câu 5…  → đoạn 2 (nhắc lại chừng 200 ký tự cuối của đoạn 1)
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `ArrayList` (danh sách co giãn được), `Deque` (hàng đợi hai đầu), `List` (danh sách có thứ tự).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 13
public final class TextSplitter {
    private static final int SIZE = 1_200;
    private static final int SHARED = 200;
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…;:])\\s+|\\n");

    private TextSplitter() {}
```

- **Dòng 16.** `Pattern.compile("(?<=[.!?…;:])\\s+|\\n")`: Hết câu là khoảng trắng đứng **sau** dấu câu, hoặc xuống dòng. `(?<=…)` nghĩa là "nhìn lại phía sau", không ăn mất dấu câu. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `TextSplitter.split`

*Ai gọi: [`DocumentService.add`](#documentserviceadd), [`ExtractionService.parts`](rut-trich.md#extractionserviceparts). Kiểm thử gọi thẳng: `DocumentTest`.*

```java 20
public static List<String> split(String text) {
    List<String> chunks = new ArrayList<>();
    Deque<String> open = new ArrayDeque<>();
    int length = 0;
    for (String sentence : sentences(text)) {
        if (length + sentence.length() > SIZE && !open.isEmpty()) {
            chunks.add(join(open));
            // Giữ lại vài câu cuối cho đoạn sau, miễn là còn đủ chỗ cho câu mới.
            while (!open.isEmpty() && (length > SHARED || length + sentence.length() > SIZE)) {
                length -= open.removeFirst().length();
            }
        }
        open.addLast(sentence);
        length += sentence.length();
    }
    if (!open.isEmpty()) {
        chunks.add(join(open));
    }
    return chunks.stream().filter(chunk -> !chunk.isEmpty()).toList();
}
```

- **Dòng 24.** [`TextSplitter.sentences`](#textsplittersentences): Từng câu, kèm khoảng trắng đứng sau nó.
- **Dòng 28.** Bỏ dần câu đầu cho tới khi phần giữ lại còn dưới 200 ký tự và đủ chỗ cho câu mới.

### `TextSplitter.join`

*Ai gọi: [`TextSplitter.split`](#textsplittersplit).*

```java 41
private static String join(Deque<String> sentences) {
    return String.join("", sentences).strip();
}
```

- **Dòng 42.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `TextSplitter.sentences`

Từng câu, kèm khoảng trắng đứng sau nó. Câu dài quá một đoạn thì cắt ở chỗ có khoảng trắng.

*Ai gọi: [`TextSplitter.split`](#textsplittersplit).*

```java 46
private static List<String> sentences(String text) {
    List<String> all = new ArrayList<>();
    String tidy =
            text.replaceAll("[ \\t]+", " ").replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n");
    var ends = SENTENCE_END.matcher(tidy);
    int from = 0;
    while (from < tidy.length()) {
        int to = ends.find(from) ? ends.end() : tidy.length();
        while (to - from > SIZE) {
            int space = tidy.lastIndexOf(' ', from + SIZE - 1);
            int cut = space > from ? space + 1 : from + SIZE;
            all.add(tidy.substring(from, cut));
            from = cut;
        }
        all.add(tidy.substring(from, to));
        from = to;
    }
    return all;
}
```

- **Dòng 49.** `replaceAll("\\n{3,}", "\n\n")`: File PDF hay có cả chục dòng trống liền nhau. `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 50.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 53.** `find` của `Matcher`: tìm chỗ khớp kế tiếp.
- **Dòng 54.** `while (to - from > SIZE) {`: Câu dài hơn cả một đoạn, ví dụ bảng không có dấu chấm nào. Cắt ở khoảng trắng gần nhất.
- **Dòng 56.** `int cut = space > from ? space + 1 : from + SIZE;`: Không có khoảng trắng nào thì đành cắt ngang.

## `ChunkRepository.java`

*Repository, 39 dòng, `ai/document/persistence/ChunkRepository.java`.*

Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn.

Đọc ghi bảng `document_chunk`: các đoạn đã cắt ra từ tài liệu. Có câu hỏi riêng để lấy lần lượt từng trang đoạn, và để tìm những đoạn chưa được tính vector.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Chunk`](#chunkjava).

### Khai báo

```java 10
public interface ChunkRepository extends ListCrudRepository<Chunk, Long> {
    List<Chunk> findByDocumentIdOrderBySeq(long documentId);

    @Query("select * from document_chunk where document_id = :documentId and seq > :after order by seq limit :size")
    List<Chunk> page(long documentId, long after, long size);
```

- **Dòng 10.** `extends`: `ListCrudRepository<Chunk, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 11.** `findByDocumentIdOrderBySeq`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from chunk where document_id = :documentId order by seq`. Ai gọi: [`DocumentService.contents`](#documentservicecontents), [`DocumentIndex.write`](#documentindexwrite).
- **Dòng 13.** `seq > :after order by seq limit :size`: Lấy trang theo số thứ tự (*keyset pagination*). Trang thứ 1.000 cũng nhanh như trang đầu. [`@Query`](../annotation.md#query) `:documentId`, `:after`, `:size` lấy từ tham số cùng tên.
- **Dòng 14.** `page`. Ai gọi: [`DocumentService.page`](#documentservicepage).

### `ChunkRepository.withoutVector`

Những đoạn chưa có vector của mô hình này, đoạn của cùng tài liệu đứng liền nhau.

*Ai gọi: [`DocumentTask.embed`](#documenttaskembed).*

```java 17
@Query("""
        select c.*
        from document_chunk c
        join document d on d.id = c.document_id
        where d.graph_id = :graphId
          and (c.embedded_by is null or c.embedded_by <> :model)
        order by c.document_id, c.seq limit :size
        """)
List<Chunk> withoutVector(long graphId, String model, int size);
```

- **Dòng 17.** [`@Query`](../annotation.md#query) `:graphId`, `:model`, `:size` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 22.** `(c.embedded_by is null or c.embedded_by <> :model)`: Chưa có vector, hoặc vector của mô hình khác. Đổi mô hình là mọi đoạn tự thành "chưa có".

### `ChunkRepository.countWithoutVector`

*Ai gọi: [`DocumentService.embed`](#documentserviceembed), [`DocumentTask.embed`](#documenttaskembed).*

```java 27
@Query("""
        select count(*)
        from document_chunk c
        join document d on d.id = c.document_id
        where d.graph_id = :graphId
          and (c.embedded_by is null or c.embedded_by <> :model)
        """)
long countWithoutVector(long graphId, String model);
```

- **Dòng 27.** [`@Query`](../annotation.md#query) `:graphId`, `:model` lấy từ tham số cùng tên.

### `ChunkRepository.embed`

```java 36
@Modifying
@Query("update document_chunk set vector = :vector, embedded_by = :model where id = :id")
void embed(long id, byte[] vector, String model);
```

- **Dòng 36.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 37.** [`@Query`](../annotation.md#query) `:vector`, `:model`, `:id` lấy từ tham số cùng tên.

## `DocumentRepository.java`

*Repository, 39 dòng, `ai/document/persistence/DocumentRepository.java`.*

Các tài liệu người dùng đưa lên cho một đồ thị.

Đọc ghi bảng `document`: mỗi tài liệu một dòng. Câu `embedded` đếm mỗi tài liệu đã có bao nhiêu đoạn được tính vector, để màn hình hiện tiến độ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Document`](#documentjava).

### Khai báo

```java 11
public interface DocumentRepository extends ListCrudRepository<Document, Long> {
```

- **Dòng 11.** `extends`: `ListCrudRepository<Document, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

### `DocumentRepository.Embedded`

Số đoạn đã có vector của mô hình đang dùng.

```java 13
record Embedded(long documentId, int vectors) {}
```

### `DocumentRepository.embedded`

*Ai gọi: [`DocumentService.list`](#documentservicelist).*

```java 19
@Query("""
        select document_id, count(*) as vectors
        from document_chunk
        where embedded_by = :model
          and document_id in (select id from document where graph_id = :graphId)
        group by document_id
        """)
List<Embedded> embedded(long graphId, String model);
```

- **Dòng 19.** [`@Query`](../annotation.md#query) `:model`, `:graphId` lấy từ tham số cùng tên.

### `DocumentRepository.findByGraphIdOrderByIdDesc`

```java 15
List<Document> findByGraphIdOrderByIdDesc(long graphId);
```

### `DocumentRepository.findByGraphIdAndName`

```java 17
Optional<Document> findByGraphIdAndName(long graphId, String name);
```

### `DocumentRepository.changed`

```java 28
@Modifying
@Query("update document set version = version + 1, problem = :problem where id = :id")
void changed(long id, String problem);
```

- **Dòng 28.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 29.** `set version = version + 1, problem = :problem`: Tăng ngay trong câu SQL, không đọc lên rồi ghi xuống, nên hai nơi cùng tăng vẫn đúng. [`@Query`](../annotation.md#query) `:problem`, `:id` lấy từ tham số cùng tên.

### `DocumentRepository.deleteByGraph`

```java 32
@Modifying
@Query("delete from document where graph_id = :graphId")
void deleteByGraph(long graphId);
```

- **Dòng 32.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 33.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.

### `DocumentRepository.forget`

```java 36
@Modifying
@Query("update document set creator = '(đã xóa)' where creator = :username")
void forget(String username);
```

- **Dòng 36.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 37.** `set creator = '(đã xóa)'`: Tài khoản bị xóa thì tên cũng phải biến khỏi các bảng khác. [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

## `DocumentIndex.java`

*Bean, 356 dòng, `ai/document/integration/DocumentIndex.java`.*

Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa. Chỉ mục này chỉ là bản sao của các đoạn trong SQL để tìm cho nhanh: trước mỗi lần tìm, tài liệu nào ở hai bên khác phiên bản thì được chép lại. Nhờ vậy ghi SQL xong mà máy chủ chết, hay xóa hẳn thư mục chỉ mục, thì lần tìm sau vẫn đúng.

Lucene là thư viện tìm kiếm viết bằng Java, là lõi của Elasticsearch và Solr. Ở đây nó chạy ngay trong chương trình, không cần máy chủ riêng.

**Nguồn sự thật là SQL, chỉ mục là bản sao.** Bản sao hỏng thì xóa đi dựng lại. Mỗi lần tìm, so phiên bản hai bên trước rồi mới tìm.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `IOException` (lỗi đọc ghi), `UncheckedIOException` (lỗi đọc ghi bọc lại để không phải khai `throws`).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ReentrantLock` (khóa mà luồng đang giữ vào lại được).
- Tìm kiếm chữ (Lucene): `Analyzer` (cách cắt đoạn chữ thành từ), `LowerCaseFilter` (đổi về chữ thường), `TokenStream` (dòng các từ đang cắt ra), `Tokenizer` (bước cắt đầu tiên), `ASCIIFoldingFilter` (bỏ dấu, để gõ không dấu vẫn tìm ra), `ShingleFilter` (ghép các từ đứng cạnh nhau thành cụm), `StandardTokenizer` (cắt từ theo chuẩn Unicode), `CharTermAttribute` (chữ của từ hiện tại), `KnnVectorsFormat` (cách lưu vector xuống đĩa), `KnnVectorsReader` (đọc vector), `KnnVectorsWriter` (ghi vector), `Lucene104Codec` (cách lưu file của bản Lucene đang dùng), `Lucene99HnswVectorsFormat` (lưu vector thành mạng lưới để tìm gần đúng rất nhanh), `Store` (có giữ nguyên văn hay chỉ để tìm), `KnnFloatVectorField` (trường chứa vector), `NumericDocValuesField` (số đi kèm mỗi tài liệu, đọc nhanh), `StringField` (chữ tìm nguyên cả cụm), `TextField` (chữ được cắt thành từ để tìm), `IndexWriter` (ghi vào chỉ mục), `IndexWriterConfig` (cách ghi), `LeafReaderContext` (một mảnh của chỉ mục), `NumericDocValues` (đọc số đi kèm tài liệu), `ReaderUtil` (tìm mảnh chứa một tài liệu), `SegmentReadState` (trạng thái khi mở một mảnh để đọc), `SegmentWriteState` (trạng thái khi ghi một mảnh), `Term` (một từ trong một trường), `VectorSimilarityFunction` (cách đo hai vector giống nhau), `Occur` (điều kiện bắt buộc, nên có hay cấm), `BooleanQuery` (ghép nhiều điều kiện tìm), `BoostQuery` (tăng điểm cho một điều kiện), `IndexSearcher` (người đi tìm), `KnnFloatVectorQuery` (tìm vector gần nhất), `ScoreDoc` (tài liệu tìm được và điểm), `SearcherManager` (đổi sang bản chỉ mục mới mà không làm hỏng người đang tìm), `TermQuery` (tìm đúng một từ), `FSDirectory` (chỉ mục nằm trong một thư mục), `LockObtainFailedException` (có chương trình khác đang mở chỉ mục).
- Ghi nhật ký chương trình: `Logger` (nơi ghi các dòng nhật ký), `LoggerFactory` (tạo `Logger` cho một lớp).
- Lõi Spring: `DisposableBean` (có hàm chạy khi ứng dụng tắt), `FileSystemUtils` (chép, xóa cả thư mục).

**Dùng của dự án:** [`Chunk`](#chunkjava), [`ChunkRepository`](#chunkrepositoryjava), [`DocumentRepository`](#documentrepositoryjava).

### Khai báo

```java 65
@Component
public class DocumentIndex implements DisposableBean {
    private static final Logger LOG = LoggerFactory.getLogger(DocumentIndex.class);
    private static final String GRAPH = "graph";
    private static final String DOCUMENT = "document";
    private static final String VERSION = "version";
    private static final String CHUNK = "chunk";
```

- **Dòng 65.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 66.** `implements`: `DisposableBean` (có hàm chạy khi ứng dụng tắt).
- **Dòng 67.** `LOG`: nơi ghi các dòng nhật ký. `getLogger` của `LoggerFactory`: tạo nơi ghi nhật ký mang tên lớp này.
- **Dòng 89.** `SPLITTER`: cách cắt đoạn chữ thành từ.
- **Dòng 132.** `documents`: [`DocumentRepository`](#documentrepositoryjava). Các tài liệu người dùng đưa lên cho một đồ thị.
- **Dòng 133.** `chunks`: [`ChunkRepository`](#chunkrepositoryjava). Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn.
- **Dòng 134.** `directory`: chỉ mục nằm trong một thư mục.
- **Dòng 135.** `writer`: ghi vào chỉ mục.
- **Dòng 136.** `searchers`: đổi sang bản chỉ mục mới mà không làm hỏng người đang tìm.
- **Dòng 137.** `lock`: khóa mà luồng đang giữ vào lại được.

### `DocumentIndex.Words`

Mỗi đoạn được ghi theo ba cách tách từ. Tiếng Việt phần lớn là từ hai âm tiết nên trùng cả cặp thì đáng giá nhất, trùng từng âm tiết có dấu thì kém hơn, và trùng sau khi bỏ dấu thì kém nhất.

```java 77
private enum Words {
    PAIRS(2),
    ACCENTED(1),
    PLAIN(0.5f);

    private final float weight;

    Words(float weight) {
        this.weight = weight;
    }
}
```

- **Dòng 77.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 78.** `PAIRS(2),`: Trọng số khi tính điểm. Trùng cả cặp "nghỉ phép" đáng tin gấp bốn lần chỉ trùng chữ "nghi" bỏ dấu.

### `DocumentIndex (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 141
DocumentIndex(
        DocumentRepository documents,
        ChunkRepository chunks,
        @Value("${graph.ai.search-directory:./data/search}") Path root)
        throws IOException {
    this.documents = documents;
    this.chunks = chunks;
    this.directory =
            FSDirectory.open(Files.createDirectories(root.toAbsolutePath().normalize()));
    this.writer = open(root.toAbsolutePath().normalize());
    this.searchers = new SearcherManager(writer, null);
}
```

- **Dòng 144.** [`@Value`](../annotation.md#value) trên `root`: Lấy cài đặt `graph.ai.search-directory`, không đặt thì lấy `./data/search`.
- **Dòng 149.** `FSDirectory.open(Files.createDirectories(`: Thư mục lấy từ cấu hình `graph.ai.search-directory`. Mỗi máy chủ giữ bản sao riêng của mình. `createDirectories` của `Files`: tạo thư mục, có rồi thì thôi. `normalize` của `Path`: bỏ các đoạn `..` trong đường dẫn. `toAbsolutePath` của `Path`: đường dẫn đầy đủ từ gốc.

### `DocumentIndex.open`

*Ai gọi: [`DocumentIndex`](#documentindex-tạo).*

```java 154
private IndexWriter open(Path root) throws IOException {
    try {
        return new IndexWriter(directory, config());
    } catch (LockObtainFailedException e) {
        throw e;
    } catch (IOException | IllegalArgumentException e) {
        // File hỏng hoặc do bản Lucene quá cũ viết ra. Đây chỉ là bản sao nên bỏ đi dựng lại là xong.
        LOG.warn("Không mở được chỉ mục tìm kiếm tài liệu, sẽ dựng lại từ đầu", e);
        FileSystemUtils.deleteRecursively(root);
        Files.createDirectories(root);
        return new IndexWriter(directory, config());
    }
}
```

- **Dòng 157.** `} catch (LockObtainFailedException e) {`: Có chương trình khác đang dùng thư mục này. Đây không phải file hỏng, nên **không được** xóa.
- **Dòng 161.** `warn` của `Logger`: ghi một dòng cảnh báo. `{}` được thay bằng tham số phía sau.
- **Dòng 162.** `FileSystemUtils.deleteRecursively(root);`: Xóa được vì mọi thứ ở đây đều dựng lại từ SQL. `deleteRecursively` của `FileSystemUtils`: xóa cả thư mục và mọi thứ bên trong.

### `DocumentIndex.config`

*Ai gọi: [`DocumentIndex.open`](#documentindexopen).*

```java 168
private static IndexWriterConfig config() {
    return new IndexWriterConfig(SPLITTER).setCodec(new Lucene104Codec() {
        @Override
        public KnnVectorsFormat getKnnVectorsFormatForField(String field) {
            return LONG_VECTORS;
        }
    });
}
```

### `DocumentIndex.byWords`

Số hiệu các đoạn có nhiều từ của câu hỏi nhất, hợp nhất đứng trước.

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch).*

```java 178
public List<Long> byWords(long graphId, String question, int limit) {
    BooleanQuery.Builder any = new BooleanQuery.Builder();
    for (Words words : Words.values()) {
        for (String word : split(words, question)) {
            any.add(new BoostQuery(new TermQuery(new Term(words.name(), word)), words.weight), Occur.SHOULD);
        }
    }
    BooleanQuery wanted = any.build();
    return wanted.clauses().isEmpty()
            ? List.of()
            : search(
                    graphId,
                    new BooleanQuery.Builder()
                            .add(wanted, Occur.MUST)
                            .add(in(graphId), Occur.FILTER)
                            .build(),
                    limit);
}
```

- **Dòng 182.** `SHOULD` là "có thì thêm điểm, không có cũng được". Càng trùng nhiều từ càng cao điểm.
- **Dòng 192.** `.add(in(graphId), Occur.FILTER)`: `FILTER` là "bắt buộc, nhưng không tính điểm". Dòng này giữ cho đồ thị này không tìm thấy tài liệu của đồ thị khác.

### `DocumentIndex.byMeaning`

Số hiệu các đoạn có nghĩa gần câu hỏi nhất. Chỉ xét những đoạn mà vector do cùng mô hình này tính ra.

*Ai gọi: [`DocumentSearch.search`](#documentsearchsearch).*

```java 198
public List<Long> byMeaning(long graphId, String model, float[] question, int limit) {
    return search(
            graphId, new KnnFloatVectorQuery(field(model, question.length), question, limit, in(graphId)), limit);
}
```

- **Dòng 200.** KNN là "k điểm gần nhất". Lucene dùng chỉ mục HNSW, đi theo các điểm gần nhau thay vì so với tất cả.

### `DocumentIndex.in`

*Ai gọi: [`DocumentIndex.byWords`](#documentindexbywords), [`DocumentIndex.byMeaning`](#documentindexbymeaning), [`DocumentIndex.indexed`](#documentindexindexed).*

```java 203
private static Query in(long graphId) {
    return new TermQuery(new Term(GRAPH, Long.toString(graphId)));
}
```

### `DocumentIndex.field`

Vector của các mô hình khác nhau phải nằm ở các trường khác nhau, vì chúng có thể khác số chiều và không so được với nhau.

*Ai gọi: [`DocumentIndex.byMeaning`](#documentindexbymeaning), [`DocumentIndex.write`](#documentindexwrite).*

```java 211
private static String field(String model, int dimensions) {
    return "vector " + dimensions + " " + model;
}
```

### `DocumentIndex.split`

*Ai gọi: [`DocumentIndex.byWords`](#documentindexbywords).*

```java 215
private static List<String> split(Words words, String text) {
    List<String> found = new ArrayList<>();
    try (TokenStream tokens = SPLITTER.tokenStream(words.name(), text)) {
        CharTermAttribute word = tokens.addAttribute(CharTermAttribute.class);
        tokens.reset();
        while (tokens.incrementToken()) {
            found.add(word.toString());
        }
        tokens.end();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
    return found.stream()
            .distinct()
            .limit(IndexSearcher.getMaxClauseCount() / 4)
            .toList();
}
```

- **Dòng 217.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 219.** `tokens.reset();`: Lucene đòi đúng thứ tự `reset`, `incrementToken`, `end`, `close`. Thiếu một bước là báo lỗi.
- **Dòng 229.** `limit(IndexSearcher.getMaxClauseCount() / 4)`: Lucene giới hạn số điều kiện trong một câu. Có ba cách tách từ, chia bốn để còn dư chỗ.

### `DocumentIndex.search`

*Ai gọi: [`DocumentIndex.byWords`](#documentindexbywords), [`DocumentIndex.byMeaning`](#documentindexbymeaning).*

```java 233
private List<Long> search(long graphId, Query query, int limit) {
    update(graphId);
    try {
        IndexSearcher searcher = searchers.acquire();
        try {
            List<Long> found = new ArrayList<>();
            for (ScoreDoc hit : searcher.search(query, limit).scoreDocs) {
                found.add(number(searcher, hit.doc, CHUNK));
            }
            return found;
        } finally {
            searchers.release(searcher);
        }
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 234.** [`DocumentIndex.update`](#documentindexupdate): Làm cho chỉ mục giống hệt những gì đang có trong SQL.
- **Dòng 236.** `IndexSearcher searcher = searchers.acquire();`: Mượn một bộ tìm đang mở và **phải trả** trong `finally`. Nhiều người dùng chung một bộ.

### `DocumentIndex.update`

Làm cho chỉ mục giống hệt những gì đang có trong SQL.

*Ai gọi: [`DocumentTask.embed`](#documenttaskembed), [`DocumentIndex.search`](#documentindexsearch).*

```java 252
public void update(long graphId) {
    lock.lock();
    try {
        Map<Long, Long> have = known.computeIfAbsent(graphId, this::indexed);
        Map<Long, Long> want = new HashMap<>();
        documents
                .findByGraphIdOrderByIdDesc(graphId)
                .forEach(document -> want.put(document.id(), document.version()));
        if (have.equals(want)) {
            return;
        }
        // Hỏng giữa chừng thì lần sau xem lại từ đầu.
        known.remove(graphId);
        for (long id : have.keySet()) {
            if (!want.containsKey(id)) {
                writer.deleteDocuments(new Term(DOCUMENT, Long.toString(id)));
            }
        }
        for (Map.Entry<Long, Long> document : want.entrySet()) {
            if (!document.getValue().equals(have.get(document.getKey()))) {
                write(graphId, document.getKey(), document.getValue());
            }
        }
        writer.commit();
        searchers.maybeRefreshBlocking();
        known.put(graphId, want);
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 253.** `lock` của `ReentrantLock`: giữ khóa, có người đang giữ thì chờ.
- **Dòng 255.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn. [`DocumentIndex.indexed`](#documentindexindexed): Đọc lại từ chính chỉ mục xem nó đang có những tài liệu nào của đồ thị, ở phiên bản nào.
- **Dòng 260.** `if (have.equals(want)) {`: Gần như lần nào cũng dừng ở đây.
- **Dòng 264.** `known.remove(graphId);`: Quên đi trước khi ghi. Lỗi giữa chừng thì lần sau đọc lại từ chính chỉ mục, không tin vào điều đã nhớ.
- **Dòng 270.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 276.** `searchers.maybeRefreshBlocking();`: Cho các bộ tìm thấy những gì vừa ghi.

### `DocumentIndex.write`

*Ai gọi: [`DocumentIndex.update`](#documentindexupdate).*

```java 285
private void write(long graphId, long documentId, long version) throws IOException {
    List<org.apache.lucene.document.Document> rows = new ArrayList<>();
    for (Chunk chunk : chunks.findByDocumentIdOrderBySeq(documentId)) {
        org.apache.lucene.document.Document row = new org.apache.lucene.document.Document();
        row.add(new StringField(GRAPH, Long.toString(graphId), Store.NO));
        row.add(new StringField(DOCUMENT, Long.toString(documentId), Store.NO));
        row.add(new NumericDocValuesField(DOCUMENT, documentId));
        row.add(new NumericDocValuesField(VERSION, version));
        row.add(new NumericDocValuesField(CHUNK, chunk.id()));
        for (Words words : Words.values()) {
            row.add(new TextField(words.name(), chunk.content(), Store.NO));
        }
        if (chunk.vector() != null) {
            float[] vector = chunk.floats();
            row.add(new KnnFloatVectorField(
                    field(chunk.embeddedBy(), vector.length), vector, VectorSimilarityFunction.DOT_PRODUCT));
        }
        rows.add(row);
    }
    // Bỏ các đoạn cũ của tài liệu này và thêm các đoạn mới trong cùng một bước.
    writer.updateDocuments(new Term(DOCUMENT, Long.toString(documentId)), rows);
}
```

- **Dòng 289.** `StringField`: giữ nguyên cả chuỗi để so khớp. `TextField`: tách thành từng từ để tìm.
- **Dòng 300.** `VectorSimilarityFunction.DOT_PRODUCT`: Mọi vector đã được đưa về độ dài 1 (xem [`AiGateway.unit`](cai-dat.md#aigatewayunit)), nên tích vô hướng cũng chính là độ giống nhau cosin mà tính nhanh hơn.
- **Dòng 305.** Xóa cũ và thêm mới là một bước, người đang tìm không bao giờ thấy tài liệu thiếu đoạn.

### `DocumentIndex.indexed`

Đọc lại từ chính chỉ mục xem nó đang có những tài liệu nào của đồ thị, ở phiên bản nào.

Chỉ chạy lần đầu sau khi khởi động, hoặc sau một lần cập nhật bị lỗi.

*Ai gọi: [`DocumentIndex.update`](#documentindexupdate).*

```java 309
private Map<Long, Long> indexed(long graphId) {
    try {
        IndexSearcher searcher = searchers.acquire();
        try {
            Map<Long, Long> found = new HashMap<>();
            int most = Math.max(1, searcher.getIndexReader().maxDoc());
            for (ScoreDoc hit : searcher.search(in(graphId), most).scoreDocs) {
                found.put(number(searcher, hit.doc, DOCUMENT), number(searcher, hit.doc, VERSION));
            }
            return found;
        } finally {
            searchers.release(searcher);
        }
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    }
}
```

- **Dòng 314.** `max` của `Math`: lấy số lớn hơn.

### `DocumentIndex.number`

*Ai gọi: [`DocumentIndex.search`](#documentindexsearch), [`DocumentIndex.indexed`](#documentindexindexed).*

```java 327
private static long number(IndexSearcher searcher, int doc, String field) throws IOException {
    List<LeafReaderContext> parts = searcher.getIndexReader().leaves();
    LeafReaderContext part = parts.get(ReaderUtil.subIndex(doc, parts));
    NumericDocValues values = part.reader().getNumericDocValues(field);
    values.advanceExact(doc - part.docBase);
    return values.longValue();
}
```

- **Dòng 330.** `part.reader().getNumericDocValues(field)`: "Doc values" là các cột số xếp riêng, đọc một con số không phải mở cả tài liệu.
- **Dòng 331.** `values.advanceExact(doc - part.docBase);`: Chỉ mục gồm nhiều phần, mỗi phần đánh số từ 0. Đổi số chung thành số trong phần.

### `DocumentIndex.forget`

Đồ thị đã bị xóa thì chữ của tài liệu cũng không được nằm lại trên đĩa.

Xóa đồ thị thì chữ trong tài liệu cũng phải biến khỏi đĩa.

*Ai gọi: [`DocumentService.afterGraphDeleted`](#documentserviceaftergraphdeleted).*

```java 336
public void forget(long graphId) {
    lock.lock();
    try {
        known.remove(graphId);
        writer.deleteDocuments(new Term(GRAPH, Long.toString(graphId)));
        writer.commit();
        searchers.maybeRefreshBlocking();
    } catch (IOException e) {
        throw new UncheckedIOException(e);
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 337.** `lock.lock();`: Lucene chỉ cho một người ghi mỗi lúc.
- **Dòng 340.** *Term* là cặp "ô nào, chữ nào". Xóa mọi đoạn có ô đồ thị mang số này.
- **Dòng 341.** `writer.commit();`: Tới dòng này việc xóa mới nằm trên đĩa.
- **Dòng 342.** `searchers.maybeRefreshBlocking();`: Người tìm đang nhìn ảnh chụp cũ. Đổi sang ảnh mới để thấy là đã xóa.

### `DocumentIndex.destroy`

Spring gọi khi tắt ứng dụng. Đóng theo thứ tự ngược với lúc mở.

*Ai gọi: thư viện, qua `DisposableBean.destroy`.*

```java 350
@Override
public void destroy() throws IOException {
    searchers.close();
    writer.close();
    directory.close();
}
```

- **Dòng 350.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `DocumentIndex.SPLITTER`

```java 89
private static final Analyzer SPLITTER = new Analyzer(Analyzer.PER_FIELD_REUSE_STRATEGY) {
    @Override
    protected TokenStreamComponents createComponents(String field) {
        Tokenizer tokenizer = new StandardTokenizer();
        TokenStream lower = new LowerCaseFilter(tokenizer);
        return new TokenStreamComponents(
                tokenizer,
                switch (Words.valueOf(field)) {
                    case ACCENTED -> lower;
                    case PLAIN -> new ASCIIFoldingFilter(lower);
                    case PAIRS -> {
                        ShingleFilter pairs = new ShingleFilter(lower, 2, 2);
                        pairs.setOutputUnigrams(false);
                        yield pairs;
                    }
                });
    }
};
```

- **Dòng 96.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 98.** `case PLAIN -> new ASCIIFoldingFilter(lower);`: Bỏ dấu: "nghỉ phép" thành "nghi phep". Người gõ không dấu vẫn tìm ra.
- **Dòng 100.** `ShingleFilter pairs = new ShingleFilter(lower, 2, 2);`: Ghép hai âm tiết liền nhau: "nghỉ phép năm" thành "nghỉ phép", "phép năm".
- **Dòng 101.** `pairs.setOutputUnigrams(false);`: Mặc định bộ lọc này trả ra cả từng từ lẻ. Từ lẻ đã có trường `ACCENTED` lo.
- **Dòng 102.** `yield`: giá trị mà nhánh `switch` này cho ra.

### `DocumentIndex.LONG_VECTORS`

```java 112
private static final KnnVectorsFormat LONG_VECTORS =
        new KnnVectorsFormat(new Lucene99HnswVectorsFormat().getName()) {
            private final KnnVectorsFormat usual = new Lucene99HnswVectorsFormat();

            @Override
            public KnnVectorsWriter fieldsWriter(SegmentWriteState state) throws IOException {
                return usual.fieldsWriter(state);
            }

            @Override
            public KnnVectorsReader fieldsReader(SegmentReadState state) throws IOException {
                return usual.fieldsReader(state);
            }

            @Override
            public int getMaxDimensions(String field) {
                return 4096;
            }
        };
```

- **Dòng 128.** `return 4096;`: Chỗ duy nhất đổi so với bộ lưu vector có sẵn.

### `DocumentIndex.documents`

```java 132
private final DocumentRepository documents;
```

### `DocumentIndex.chunks`

```java 133
private final ChunkRepository chunks;
```

### `DocumentIndex.directory`

```java 134
private final FSDirectory directory;
```

### `DocumentIndex.writer`

```java 135
private final IndexWriter writer;
```

### `DocumentIndex.searchers`

```java 136
private final SearcherManager searchers;
```

### `DocumentIndex.lock`

```java 137
private final ReentrantLock lock = new ReentrantLock();
```

### `DocumentIndex.known`

```java 139
private final Map<Long, Map<Long, Long>> known = new HashMap<>();
```

- **Dòng 139.** Nhớ sẵn chỉ mục đang có gì, để lần tìm nào cũng so phiên bản được mà không phải đọc cả chỉ mục. Chỉ đụng tới khi đang giữ `lock`.

## `TextReader.java`

*Lớp, 155 dòng, `ai/document/integration/TextReader.java`.*

Lấy phần chữ của một file: PDF, Word (.docx), hoặc file chữ thường như .txt, .md, .csv.

File người dùng tải lên là thứ **không đáng tin**. Lớp này vừa đọc vừa đề phòng: file nén bung ra khổng lồ, XML trỏ tới file khác, đuôi file nói dối.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `ByteArrayInputStream` (đọc từ một mảng byte như đọc file), `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc).
- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Bảng mã chữ: `CharacterCodingException` (byte không hợp với bảng mã), `Charset` (một bảng mã, như UTF-8), `StandardCharsets` (các bảng mã luôn có sẵn).
- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Nén: `ZipEntry` (một file bên trong file zip), `ZipInputStream` (đọc zip từ một dòng byte).
- Đọc XML: `XMLInputFactory` (tạo bộ đọc XML), `XMLStreamConstants` (mã các loại mảnh: thẻ mở, chữ, thẻ đóng), `XMLStreamException` (XML hỏng), `XMLStreamReader` (đọc XML từng mảnh, không cần nạp cả file).
- Đọc PDF: `Loader` (mở file PDF), `PDDocument` (một file PDF đã mở), `InvalidPasswordException` (PDF có mật khẩu), `PDFTextStripper` (lấy chữ ra khỏi PDF).

### Khai báo

```java 26
public final class TextReader {
    private static final int LONGEST = 5_000_000;
    /** Một file nén nhỏ có thể bung ra rất lớn, nên phải dừng ở đây. */
    private static final int UNZIPPED = 100 << 20;

    private static final String WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private TextReader() {}
```

- **Dòng 29.** `private static final int UNZIPPED = 100 << 20;`: `100 << 20` là 100 lần 2 mũ 20, tức 100 MB. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

### `TextReader.read`

*Ai gọi: [`DocumentService.add`](#documentserviceadd).*

```java 35
public static String read(byte[] file) {
    check(file.length > 0, "File trống");
    // Cùng chữ "ễ" có thể là một ký tự hoặc ba ký tự ghép lại, nên đưa về một cách viết.
    String text = Normalizer.normalize(readRaw(file), Normalizer.Form.NFC)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00a0', ' ')
            .replace("\0", "")
            .strip();
    check(!text.isEmpty(), "File không có chữ nào. Nếu là bản chụp hoặc ảnh thì cần nhận dạng chữ trước");
    check(text.length() <= LONGEST, "File có hơn %,d chữ, hãy tách ra thành nhiều file", LONGEST);
    return text;
}
```

- **Dòng 36.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 38.** `normalize` của `Normalizer`: tách chữ có dấu thành chữ và dấu riêng, để bỏ dấu. [`TextReader.readRaw`](#textreaderreadraw): Nhìn vào nội dung chứ không tin phần đuôi của tên file.
- **Dòng 42.** `.replace("\0", "")`: Ký tự số 0 không cất được vào cột chữ của PostgreSQL.
- **Dòng 44.** `check(!text.isEmpty(),`: PDF chụp từ máy quét chỉ có ảnh, không có chữ nào.

### `TextReader.readRaw`

Nhìn vào nội dung chứ không tin phần đuôi của tên file.

*Ai gọi: [`TextReader.read`](#textreaderread).*

```java 50
private static String readRaw(byte[] file) {
    if (starts(file, "%PDF")) {
        return pdf(file);
    }
    if (starts(file, "PK\3\4")) {
        return word(file);
    }
    return plain(file);
}
```

- **Dòng 51.** `if (starts(file, "%PDF")) {`: Mỗi loại file có vài byte mở đầu cố định. `.docx` thật ra là file zip, mở đầu bằng `PK`.
- **Dòng 55.** [`TextReader.word`](#textreaderword): File .docx là một file zip, phần chữ nằm ở word/document.xml.

### `TextReader.starts`

*Ai gọi: [`TextReader.readRaw`](#textreaderreadraw), [`TextReader.plain`](#textreaderplain).*

```java 60
private static boolean starts(byte[] file, String mark) {
    if (file.length < mark.length()) {
        return false;
    }
    for (int i = 0; i < mark.length(); i++) {
        if ((file[i] & 0xff) != mark.charAt(i)) {
            return false;
        }
    }
    return true;
}
```

### `TextReader.plain`

*Ai gọi: [`TextReader.readRaw`](#textreaderreadraw).*

```java 72
private static String plain(byte[] file) {
    check(!starts(file, "\u00d0\u00cf"), "Không đọc được file Word kiểu cũ (.doc), hãy lưu lại thành .docx");
    Charset charset = StandardCharsets.UTF_8;
    if (file.length > 1 && (file[0] & 0xff) == 0xff && (file[1] & 0xff) == 0xfe
            || file.length > 1 && (file[0] & 0xff) == 0xfe && (file[1] & 0xff) == 0xff) {
        charset = StandardCharsets.UTF_16;
    }
    try {
        String text = charset.newDecoder().decode(ByteBuffer.wrap(file)).toString();
        check(text.indexOf('\0') < 0, "Chỉ đọc được file PDF, Word (.docx) và file chữ như .txt, .md, .csv");
        return text.startsWith("\ufeff") ? text.substring(1) : text;
    } catch (CharacterCodingException e) {
        throw bad("Chỉ đọc được file PDF, Word (.docx) và file chữ viết bằng bảng mã UTF-8");
    }
}
```

- **Dòng 73.** `check(!starts(file, "\u00d0\u00cf"),`: Hai byte đầu của file Word kiểu cũ. Nhận ra để báo cho đúng việc cần làm.
- **Dòng 80.** `charset.newDecoder().decode(ByteBuffer.wrap(file))`: `new String(bytes, UTF_8)` âm thầm thay byte sai bằng dấu `?`. Cách này thì ném lỗi, để còn báo cho người dùng.
- **Dòng 82.** `text.startsWith("\ufeff")`: Dấu BOM vô hình mà Notepad hay thêm ở đầu file.

### `TextReader.pdf`

*Ai gọi: [`TextReader.readRaw`](#textreaderreadraw).*

```java 88
private static String pdf(byte[] file) {
    try (PDDocument document = Loader.loadPDF(file)) {
        return new PDFTextStripper().getText(document);
    } catch (InvalidPasswordException e) {
        throw bad("File PDF này có mật khẩu, hãy bỏ mật khẩu rồi tải lên lại");
    } catch (IOException | RuntimeException e) {
        throw bad("Không đọc được file PDF này, có thể file bị hỏng");
    }
}
```

- **Dòng 90.** `new PDFTextStripper().getText(document)`: Thư viện PDFBox.
- **Dòng 93.** `} catch (IOException | RuntimeException e) {`: File hỏng có thể làm thư viện ném đủ kiểu lỗi. Với người dùng thì cùng một nghĩa: file này không đọc được.

### `TextReader.word`

File .docx là một file zip, phần chữ nằm ở word/document.xml.

*Ai gọi: [`TextReader.readRaw`](#textreaderreadraw).*

```java 99
private static String word(byte[] file) {
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
        for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
            if (!entry.getName().equals("word/document.xml")) {
                continue;
            }
            byte[] content = zip.readNBytes(UNZIPPED + 1);
            check(content.length <= UNZIPPED, "File Word này quá lớn");
            return paragraphs(new ByteArrayInputStream(content));
        }
    } catch (IOException | XMLStreamException e) {
        throw bad("Không đọc được file Word này, có thể file bị hỏng");
    }
    throw bad("Chỉ đọc được file PDF, Word (.docx) và file chữ như .txt, .md, .csv");
}
```

- **Dòng 103.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 105.** `byte[] content = zip.readNBytes(UNZIPPED + 1);`: Đọc dư **một** byte: đọc được nhiều hơn mức cho phép thì biết là quá lớn, mà không phải bung hết ra. Kiểu tấn công này tên là *zip bomb*.

### `TextReader.paragraphs`

*Ai gọi: [`TextReader.word`](#textreaderword).*

```java 115
private static String paragraphs(InputStream xml) throws XMLStreamException {
    XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
    // Không cho file tải lên bắt máy chủ đọc file khác hay mở địa chỉ khác.
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    XMLStreamReader reader = factory.createXMLStreamReader(xml);
    StringBuilder text = new StringBuilder();
    boolean inText = false;
    while (reader.hasNext()) {
        int event = reader.next();
        if (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA) {
            if (inText) {
                text.append(reader.getText());
            }
            continue;
        }
        if (event != XMLStreamConstants.START_ELEMENT && event != XMLStreamConstants.END_ELEMENT
                || !WORD.equals(reader.getNamespaceURI())) {
            continue;
        }
        boolean start = event == XMLStreamConstants.START_ELEMENT;
        switch (reader.getLocalName()) {
            case "t" -> inText = start;
            case "tab" -> text.append(start ? "\t" : "");
            case "br", "cr" -> text.append(start ? "\n" : "");
            // Trong bảng, mỗi ô cũng là một đoạn văn; các ô của một dòng thì để cách nhau bằng dấu gạch.
            case "tc" -> {
                if (!start && text.length() > 0 && text.charAt(text.length() - 1) == '\n') {
                    text.setLength(text.length() - 1);
                }
                if (!start) {
                    text.append(" | ");
                }
            }
            case "p", "tr" -> text.append(start ? "" : "\n");
            default -> {}
        }
    }
    return text.toString();
}
```

- **Dòng 118.** `factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);`: Chặn tấn công XXE: một file XML có thể khai "chèn nội dung của /etc/passwd vào đây".
- **Dòng 127.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 137.** `case "t" -> inText = start;`: Trong XML của Word, chữ thật chỉ nằm trong thẻ `w:t`.
- **Dòng 146.** `text.append(" | ")`: Viết bảng thành `Tên | Tuổi | `, để mô hình còn nhận ra cột.

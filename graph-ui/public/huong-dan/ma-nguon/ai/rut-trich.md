# Rút đỉnh, cạnh từ văn bản

Thuộc module [`ai`](../ai.md).

Trang này có 18 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ProposalController.java`](#proposalcontrollerjava) | Controller | Dựng đồ thị từ văn bản, có người duyệt. |
| [`ExistingVertexFinder.java`](#existingvertexfinderjava) | Bean | Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã. |
| [`ExtractionService.java`](#extractionservicejava) | Service | Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở. |
| [`ExtractTask.java`](#extracttaskjava) | Bean | Đọc văn bản ở nền, từng nhóm đoạn một. |
| [`ProposalReviewService.java`](#proposalreviewservicejava) | Service | Người dùng xem từng mục của đề xuất, sửa lại, rồi nhận hoặc loại. |
| [`ProposalService.java`](#proposalservicejava) | Service | Các đề xuất đang có: ai được xem, đếm các mục, và xóa. |
| [`ProposalWriter.java`](#proposalwriterjava) | Bean | Ghi những mục đã được duyệt vào đồ thị, bằng quyền của người duyệt. |
| [`SchemaSuggester.java`](#schemasuggesterjava) | Bean | Nhờ mô hình đọc văn bản mẫu và gợi ý schema. |
| [`TextExtractor.java`](#textextractorjava) | Bean | Nhờ mô hình đọc vài đoạn văn bản cùng lúc, và trả về đỉnh, cạnh tìm thấy ở từng đoạn. |
| [`ExtractionResult.java`](#extractionresultjava) | Record | Mẫu để mô hình điền những gì tìm thấy trong một đoạn văn bản. |
| [`Proposal.java`](#proposaljava) | Dòng của bảng SQL | Một lần đề xuất đỉnh và cạnh, chờ người duyệt. |
| [`ProposalItem.java`](#proposalitemjava) | Dòng của bảng SQL | Một đỉnh hoặc một cạnh được đề xuất. |
| [`ProposalMerger.java`](#proposalmergerjava) | Lớp | Gom những gì tìm thấy ở từng đoạn thành các mục đề xuất: cùng một đỉnh được nhắc nhiều lần thì chỉ thành một mục. |
| [`ProposalValidator.java`](#proposalvalidatorjava) | Lớp | So từng mục đề xuất với schema và dữ liệu lúc này: ghi được chưa, và đã có sẵn trong đồ thị chưa. |
| [`SuggestedSchema.java`](#suggestedschemajava) | Record | Mẫu để mô hình điền khi đọc văn bản và gợi ý cấu trúc đồ thị. |
| [`SuggestedSchemaScript.java`](#suggestedschemascriptjava) | Lớp | Viết câu lệnh schema từ những gì mô hình đã điền, bỏ qua những loại đồ thị đã có. |
| [`ProposalItemRepository.java`](#proposalitemrepositoryjava) | Repository | Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt. |
| [`ProposalRepository.java`](#proposalrepositoryjava) | Repository | Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh. |

## `ProposalController.java`

*Controller, 213 dòng, `ai/extract/web/ProposalController.java`.*

Dựng đồ thị từ văn bản, có người duyệt.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`DocumentService`](tai-lieu.md#documentservicejava), [`ExtractionService`](#extractionservicejava), [`ProposalReviewService`](#proposalreviewservicejava), [`ProposalReviewService.Decided`](#proposalreviewservicejava), [`ProposalReviewService.Decision`](#proposalreviewservicejava), [`ProposalReviewService.Entry`](#proposalreviewservicejava), [`ProposalService`](#proposalservicejava), [`SchemaSuggester`](#schemasuggesterjava), [`Proposal`](#proposaljava), [`ProposalItem`](#proposalitemjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 38
@RestController
@RequestMapping(ApiPaths.GRAPH + "/proposals")
class ProposalController {
    private final GraphCatalog graphs;
    private final ProposalService proposals;
    private final ExtractionService extraction;
    private final ProposalReviewService review;
    private final SchemaSuggester suggester;
    private final DocumentService documents;
    private final AiGateway aiGateway;

    ProposalController(
            GraphCatalog graphs,
            ProposalService proposals,
            ExtractionService extraction,
            ProposalReviewService review,
            SchemaSuggester suggester,
            DocumentService documents,
            AiGateway aiGateway) {
        this.graphs = graphs;
        this.proposals = proposals;
        this.extraction = extraction;
        this.review = review;
        this.suggester = suggester;
        this.documents = documents;
        this.aiGateway = aiGateway;
    }
```

- **Dòng 38.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 39.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/proposals"`.
- **Dòng 41.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 42.** `proposals`: [`ProposalService`](#proposalservicejava). Các đề xuất đang có: ai được xem, đếm các mục, và xóa.
- **Dòng 43.** `extraction`: [`ExtractionService`](#extractionservicejava). Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở.
- **Dòng 44.** `review`: [`ProposalReviewService`](#proposalreviewservicejava). Người dùng xem từng mục của đề xuất, sửa lại, rồi nhận hoặc loại.
- **Dòng 45.** `suggester`: [`SchemaSuggester`](#schemasuggesterjava). Nhờ mô hình đọc văn bản mẫu và gợi ý schema.
- **Dòng 46.** `documents`: [`DocumentService`](tai-lieu.md#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 47.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 49.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 57.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ProposalController.TextForm`

Văn bản nằm ở `documentId` hoặc `text`.

```java 67
record TextForm(String name, Long documentId, String text, String note) {}
```

- **Dòng 67.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `ProposalController.DecisionForm`

- `items`: null là mọi mục đang chờ

```java 70
record DecisionForm(Decision decision, List<Long> items) {}
```

### `ProposalController.ItemForm`

```java 72
record ItemForm(String name, Map<String, Object> properties) {}
```

### `ProposalController.page`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 74
@Allow.GraphReader
@GetMapping
Object page(@PathVariable String space, @PathVariable String graph, Paging paging) {
    var page = proposals.page(graphs.get(space, graph), paging);
    var counts = proposals.counts(page.records().stream().map(Proposal::id).toList());
    return page.map(proposal -> view(proposal, counts.getOrDefault(proposal.id(), Map.of())));
}
```

- **Dòng 74.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 75.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 76.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 78.** [`ProposalService.counts`](#proposalservicecounts): Số mục theo trạng thái của từng đề xuất. `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 79.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `ProposalController.get`

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 82
@Allow.GraphReader
@GetMapping("/{id}")
Object get(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph target = graphs.get(space, graph);
    Proposal proposal = proposals.get(target, id);
    Map<String, Object> view = view(proposal, proposals.counts(List.of(id)).getOrDefault(id, Map.of()));
    // Văn bản dán thẳng vào thì không nằm ở đâu khác, trả lại để người dùng sửa rồi đọc lại.
    view.put("text", proposal.documentId() == null ? proposal.content() : null);
    view.put(
            "items",
            review.entries(target, proposal).stream()
                    .map(ProposalController::view)
                    .toList());
    return view;
}
```

- **Dòng 82.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 83.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 87.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 89.** Văn bản dán vào thì trả lại, tài liệu thì đã xem được ở trang tài liệu. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ProposalController.create`

Trả về ngay đề xuất vừa lập. Việc đọc chạy ở nền, giao diện hỏi lại định kỳ.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 98
@Audit("Nhờ AI dựng đồ thị từ văn bản")
@Allow.GraphWriter
@PostMapping
Object create(@PathVariable String space, @PathVariable String graph, @RequestBody TextForm form) {
    about(form.name());
    return view(
            extraction.read(graphs.get(space, graph), form.name(), form.documentId(), form.text(), form.note()),
            Map.of());
}
```

- **Dòng 98.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhờ AI dựng đồ thị từ văn bản".
- **Dòng 99.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 100.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 101.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 104.** [`ExtractionService.read`](#extractionserviceread): Gửi một văn bản cho mô hình đọc ở nền.

### `ProposalController.resume`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/{id}/resume`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 108
@Audit("Đọc tiếp văn bản bằng AI")
@Allow.GraphWriter
@PostMapping("/{id}/resume")
void resume(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    extraction.resume(named(space, graph, id), id);
}
```

- **Dòng 108.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Đọc tiếp văn bản bằng AI".
- **Dòng 109.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 110.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{id}/resume`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 112.** [`ExtractionService.resume`](#extractionserviceresume): Đọc nốt những đoạn còn lại của một lần đã dừng giữa chừng. [`ProposalController.named`](#proposalcontrollernamed): Đồ thị chứa đề xuất này.

### `ProposalController.decide`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/{id}/decisions`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 115
@Audit("Duyệt đề xuất của AI")
@Allow.GraphWriter
@PostMapping("/{id}/decisions")
Object decide(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable long id,
        @RequestBody DecisionForm form) {
    Decided decided = review.decide(named(space, graph, id), id, form.decision(), form.items());
    return Map.of(
            "changed",
            decided.changed(),
            "failed",
            decided.failed().stream()
                    .map(item -> Map.of(
                            "id", item.id(), "label", item.label(), "name", item.name(), "problem", item.problem()))
                    .toList());
}
```

- **Dòng 115.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Duyệt đề xuất của AI".
- **Dòng 116.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 117.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/{id}/decisions`, tính tiếp từ địa chỉ gốc của controller.

### `ProposalController.edit`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/{id}/items/{item}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 134
@Audit("Sửa đề xuất của AI")
@Allow.GraphWriter
@PutMapping("/{id}/items/{item}")
void edit(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable long id,
        @PathVariable long item,
        @RequestBody ItemForm form) {
    about(form.name());
    review.edit(graphs.get(space, graph), id, item, form.name(), form.properties());
}
```

- **Dòng 134.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa đề xuất của AI".
- **Dòng 135.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 136.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{id}/items/{item}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 144.** [`ProposalReviewService.edit`](#proposalreviewserviceedit): Sửa một mục đang chờ duyệt.

### `ProposalController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 147
@Audit("Xóa đề xuất của AI")
@Allow.GraphWriter
@DeleteMapping("/{id}")
void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    proposals.delete(named(space, graph, id), id);
}
```

- **Dòng 147.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa đề xuất của AI".
- **Dòng 148.** [`@Allow.GraphWriter`](../annotation.md#allowgraphwriter) Chỉ người ghi được ít nhất một loại đỉnh hoặc cạnh được gọi. Người khác nhận mã 403.
- **Dòng 149.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 151.** [`ProposalService.delete`](#proposalservicedelete): Bỏ đề xuất.

### `ProposalController.named`

Đồ thị chứa đề xuất này. Tên đề xuất được đưa vào nhật ký.

*Ai gọi: [`ProposalController.resume`](#proposalcontrollerresume), [`ProposalController.decide`](#proposalcontrollerdecide), [`ProposalController.delete`](#proposalcontrollerdelete).*

```java 155
private Graph named(String space, String graph, long id) {
    Graph found = graphs.get(space, graph);
    about(proposals.get(found, id).name());
    return found;
}
```

- **Dòng 157.** `about(proposals.get(found, id).name());`: Ghi tên đề xuất vào nhật ký, để người đọc nhật ký không chỉ thấy một con số.

### `ProposalController.suggest`

Gợi ý cấu trúc từ văn bản mẫu. Chỉ trả về câu lệnh, chưa đổi gì.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/proposals/schema`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 162
@Audit("Nhờ AI gợi ý cấu trúc")
@Allow.GraphKeeper
@PostMapping("/schema")
Object suggest(@PathVariable String space, @PathVariable String graph, @RequestBody TextForm form) {
    Graph target = graphs.get(space, graph);
    aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
    return suggester.suggest(
            target,
            form.documentId() == null
                    ? ExtractionService.parts(form.text())
                    : documents.contents(documents.get(target, form.documentId())),
            form.note());
}
```

- **Dòng 162.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhờ AI gợi ý cấu trúc".
- **Dòng 163.** `@Allow.GraphKeeper`: Sửa cấu trúc cần quyền cao hơn ghi dữ liệu. [`@Allow.GraphKeeper`](../annotation.md#allowgraphkeeper) Chỉ người ghi và xóa được mọi loại của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 164.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/schema`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 167.** [`AiGateway.check`](cai-dat.md#aigatewaycheck): Báo lỗi nếu chưa làm được việc này.
- **Dòng 172.** [`DocumentService.contents`](tai-lieu.md#documentservicecontents): Mọi đoạn của một tài liệu, theo thứ tự.

### `ProposalController.view`

*Ai gọi: [`ProposalController.page`](#proposalcontrollerpage), [`ProposalController.get`](#proposalcontrollerget), [`ProposalController.create`](#proposalcontrollercreate).*

```java 176
private static Map<String, Object> view(Proposal proposal, Map<ProposalItem.Status, Long> counts) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", proposal.id());
    view.put("name", proposal.name());
    view.put("document_id", proposal.documentId());
    view.put("note", proposal.note());
    view.put("status", proposal.status());
    view.put("message", proposal.message());
    view.put("total", proposal.total());
    view.put("done", proposal.done());
    view.put("task_id", proposal.taskId());
    view.put("creator", proposal.creator());
    view.put("created_at", proposal.createdAt());
    for (ProposalItem.Status status : ProposalItem.Status.values()) {
        view.put(status.name().toLowerCase(Locale.ROOT), counts.getOrDefault(status, 0L));
    }
    return view;
}
```

- **Dòng 189.** Luôn có đủ ba con số, kể cả số 0, để giao diện khỏi kiểm. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 190.** `toLowerCase` của `String`: đổi về chữ thường.

### `ProposalController.view (2)`

*Ai gọi: [`ProposalController.get`](#proposalcontrollerget).*

```java 195
private static Map<String, Object> view(Entry entry) {
    ProposalItem item = entry.item();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", item.id());
    view.put("kind", item.kind());
    view.put("label", item.label());
    view.put("name", item.name());
    view.put("properties", item.values());
    view.put("source_item", item.sourceItem());
    view.put("target_item", item.targetItem());
    view.put("quote", item.quote());
    view.put("status", item.status());
    view.put("exists", entry.exists());
    view.put("problem", entry.problem());
    view.put("element_id", item.elementId());
    view.put("reviewer", item.reviewer());
    return view;
}
```

- **Dòng 205.** `view.put("quote", item.quote());`: Câu trong tài liệu mà mục này được rút ra. Người duyệt đọc nó để quyết định, nên luôn phải gửi kèm.
- **Dòng 207.** `view.put("exists", entry.exists());`: Đỉnh này đã có trong đồ thị chưa. Giao diện dùng để ghi "đã có" thay vì "mới".
- **Dòng 208.** `view.put("problem", entry.problem());`: Vì sao chưa ghi được, ví dụ thiếu thuộc tính bắt buộc. Trống là ghi được.

## `ExistingVertexFinder.java`

*Bean, 100 dòng, `ai/extract/application/ExistingVertexFinder.java`.*

Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã. Không có bước này thì đọc một bản tin về nhân viên sẽ đề xuất thêm một loạt nhân viên mới trùng tên với người cũ.

Đồ thị phân biệt người bằng mã `NG00012`, bài báo chỉ viết "Nguyễn Văn An". Lớp này trả lời hai câu: *đã có ai tên đó chưa?* và *nếu là người mới thì mã nào còn trống?*

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `LongStream` (dòng số nguyên lớn), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ExtractionResult`](#extractionresultjava), [`ProposalMerger`](#proposalmergerjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Ids`](../graphdata/kieu.md#idsjava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexSearch`](../query/hop-dong.md#vertexsearchjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 29
@Component
class ExistingVertexFinder {
    /** Mã gồm một phần chữ giống nhau rồi tới số thứ tự: NG00001, NV-12. */
    private static final Pattern CODE = Pattern.compile("(\\D*)(\\d{1,15})");
    /** Xem chừng này đỉnh để biết loại đó đặt mã thế nào. */
    private static final int LOOK_AT = 20;
    /** Mã đoán ra đã có người dùng thì thử mã kế tiếp, nhiều nhất chừng này lần. */
    private static final int TRIES = 1_000;

    private final ExecutionService runner;
    private final VertexSearch vertices;

    ExistingVertexFinder(ExecutionService runner, VertexSearch vertices) {
        this.runner = runner;
        this.vertices = vertices;
    }
```

- **Dòng 29.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 32.** `Pattern.compile("(\\D*)(\\d{1,15})")`: Phần chữ, rồi tới 15 chữ số. Nhiều hơn thì có thể tràn kiểu `long`. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 38.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 39.** `vertices`: [`VertexSearch`](../query/hop-dong.md#vertexsearchjava). Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn.

### `ExistingVertexFinder.in`

Hỏi đồ thị một lần cho mọi cái tên vừa tìm thấy.

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractTask.read`](#extracttaskread).*

```java 47
ProposalMerger.Known in(Graph graph, Schema schema, List<ExtractionResult> found) {
    Set<String> names = ProposalMerger.names(found);
    List<VertexLabel> labels = schema.vertexLabels().stream()
            .filter(label -> label.nameField().isPresent())
            .toList();
    if (names.isEmpty() || labels.isEmpty()) {
        return ProposalMerger.Known.NOTHING;
    }
    return runner.readNow(graph, "Tìm những đỉnh đã có", view -> {
        Map<String, Map<String, List<Vertex>>> called = new HashMap<>();
        Map<String, List<String>> free = new HashMap<>();
        for (VertexLabel label : labels) {
            called.put(label.name(), vertices.called(view, label, names));
            free.put(label.name(), free(view, label, names.size()));
        }
        return new ProposalMerger.Known(called, free);
    });
}
```

- **Dòng 48.** [`ProposalMerger.names`](#proposalmergernames): Mọi cái tên được nhắc tới, viết đúng như lúc hỏi `Known`.
- **Dòng 49.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 50.** `filter(label -> label.nameField().isPresent())`: Chỉ những loại vừa có mã vừa có tên mới cần bước này. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `isPresent` của `Optional`: có giá trị không.
- **Dòng 55.** [`ExecutionService.readNow`](../execution/hop-dong.md#executionservicejava): Như `runNow`, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 59.** [`VertexSearch.called`](../query/hop-dong.md#vertexsearchjava): Những đỉnh mang đúng tên hoặc đúng mã đó, chỉ bỏ qua chuyện hoa thường: "Hùng" và "Hưng" là hai người khác nhau.
- **Dòng 60.** [`ExistingVertexFinder.free`](#existingvertexfinderfree): Những mã chưa ai dùng, đếm tiếp từ số đỉnh hiện có.

### `ExistingVertexFinder.free`

Những mã chưa ai dùng, đếm tiếp từ số đỉnh hiện có. Loại này không đặt mã theo số thứ tự thì không đoán.

*Ai gọi: [`ExistingVertexFinder.in`](#existingvertexfinderin).*

```java 67
private static List<String> free(LimitedGraphSession view, VertexLabel label, int wanted) {
    if (label.primaryKeys().size() != 1
            || label.property(label.primaryKeys().getFirst())
                    .filter(key -> key.dataType() == DataType.TEXT)
                    .isEmpty()) {
        return List.of();
    }
    List<Matcher> codes;
    try (Stream<Vertex> some = view.vertices(Search.label(label.name()))) {
        codes = some.limit(LOOK_AT)
                .map(vertex -> CODE.matcher(String.valueOf(
                        vertex.properties().get(label.primaryKeys().getFirst()))))
                .toList();
    }
    if (codes.isEmpty() || !codes.stream().allMatch(Matcher::matches)) {
        return List.of();
    }
    String letters = codes.getFirst().group(1);
    int digits = codes.getFirst().group(2).length();
    if (!codes.stream()
            .allMatch(
                    code -> code.group(1).equals(letters) && (code.group(2).length() == digits || digits == 1))) {
        return List.of();
    }
    return LongStream.iterate(view.countVertices(List.of(label.name())) + 1, number -> number + 1)
            .limit(TRIES)
            .mapToObj(number -> letters + ("%0" + digits + "d").formatted(number))
            .filter(code -> view.vertex(
                            Ids.primary(label, Map.of(label.primaryKeys().getFirst(), code)))
                    == null)
            .limit(wanted)
            .toList();
}
```

- **Dòng 69.** `getFirst` của `List`: phần tử đầu.
- **Dòng 70.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 71.** `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 75.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 76.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 77.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 81.** Có một mã không theo kiểu "chữ rồi số" thì không đoán nữa. `allMatch` của `Stream`: có phải tất cả đều thỏa không. `matches` của `Matcher`: cả đoạn có khớp mẫu không.
- **Dòng 84.** `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.
- **Dòng 91.** `view.countVertices(List.of(label.name())) + 1`: Có 500 người thì thử từ 501.
- **Dòng 92.** `limit(TRIES)`: Thử nhiều nhất 1.000 mã. Hết mà chưa đủ thì để trống cho người duyệt điền.
- **Dòng 93.** `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.
- **Dòng 94.** `.filter(code -> view.vertex(`: Kiểm thật trong đồ thị xem mã đã có người dùng chưa.
- **Dòng 95.** [`Ids.primary`](../graphdata/kieu.md#idsprimary): ID của đỉnh đặt theo khóa chính, ví dụ `1:An`.

## `ExtractionService.java`

*Service, 173 dòng, `ai/extract/application/ExtractionService.java`.*

Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`DocumentService`](tai-lieu.md#documentservicejava), [`TextSplitter`](tai-lieu.md#textsplitterjava), [`ExtractionResult`](#extractionresultjava), [`Proposal`](#proposaljava), [`Proposal.Status`](#proposaljava), [`ProposalMerger`](#proposalmergerjava), [`ProposalItemRepository`](#proposalitemrepositoryjava), [`ProposalRepository`](#proposalrepositoryjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 29
@Service
public class ExtractionService {
    static final String TASK = "extract";
    private static final int LONGEST_NAME = 200;
    private static final int OPENING = 60;
    private static final int LONGEST_NOTE = 2_000;
    private static final int LONGEST_TEXT = 1_000_000;
```

- **Dòng 29.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 40.** `service`: [`ProposalService`](#proposalservicejava). Các đề xuất đang có: ai được xem, đếm các mục, và xóa.
- **Dòng 41.** `proposals`: [`ProposalRepository`](#proposalrepositoryjava). Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh.
- **Dòng 42.** `items`: [`ProposalItemRepository`](#proposalitemrepositoryjava). Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.
- **Dòng 43.** `documents`: [`DocumentService`](tai-lieu.md#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 44.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 45.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 46.** `known`: [`ExistingVertexFinder`](#existingvertexfinderjava). Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã.
- **Dòng 47.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.

### `ExtractionService.Input`

Dữ liệu vào của tác vụ.

```java 38
record Input(long proposal) {}
```

### `ExtractionService.titleFor`

*Ai gọi: [`ExtractionService.read`](#extractionserviceread).*

```java 68
private String titleFor(Graph graph, String name, Long documentId, String text) {
    if (name != null && !name.isBlank()) {
        return name;
    }
    return documentId == null
            ? opening(text)
            : documents.get(graph, documentId).name();
}
```

- **Dòng 69.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 73.** [`ExtractionService.opening`](#extractionserviceopening): Mấy chữ đầu của văn bản, không cắt giữa một từ.

### `ExtractionService.read`

Gửi một văn bản cho mô hình đọc ở nền. Văn bản là một tài liệu đã có, hoặc đưa thẳng vào `text`.

*Ai gọi: [`ProposalController.create`](#proposalcontrollercreate).*

```java 78
@Transactional
public Proposal read(Graph graph, String name, Long documentId, String text, String note) {
    aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
    checkSchema(graph);
    List<String> parts = documentId == null ? parts(text) : documents.contents(documents.get(graph, documentId));
    String title = titleFor(graph, name, documentId, text);
    String wish = note == null ? "" : note.strip();
    check(wish.length() <= LONGEST_NOTE, "Lời dặn thêm dài tối đa %d ký tự", LONGEST_NOTE);
    return submit(
            graph,
            proposals.save(create(
                    graph,
                    title,
                    documentId,
                    documentId == null ? text : null,
                    wish,
                    parts.size(),
                    Status.READING)));
}
```

- **Dòng 78.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 80.** `aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);`: Kiểm trước khi cất gì, để không để lại một đề xuất mà không ai đọc được.
- **Dòng 82.** Văn bản dán vào, hoặc tài liệu đã có. `documents.get` cũng kiểm quyền đọc.
- **Dòng 84.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 85.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 88.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.

### `ExtractionService.opening`

Mấy chữ đầu của văn bản, không cắt giữa một từ.

*Ai gọi: [`ExtractionService.titleFor`](#extractionservicetitlefor).*

```java 99
private static String opening(String text) {
    String line = text.strip().lines().findFirst().orElseThrow().strip();
    if (line.length() <= OPENING) {
        return line;
    }
    int cut = line.lastIndexOf(' ', OPENING);
    return line.substring(0, cut > 0 ? cut : OPENING) + "…";
}
```

- **Dòng 100.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `lines` của `String`: đi qua từng dòng chữ.
- **Dòng 104.** `int cut = line.lastIndexOf(' ', OPENING);`: Lùi về khoảng trắng gần nhất, để tên không bị cụt giữa chữ.

### `ExtractionService.propose`

Ghi lại một đề xuất đã có sẵn nội dung, ví dụ do trợ lý AI bên ngoài gửi tới.

Đường vào của trợ lý AI bên ngoài: nó đã đọc xong rồi, chỉ gửi kết quả. Vẫn phải qua người duyệt.

*Ai gọi: [`GraphTools.proposeChanges`](mcp.md#graphtoolsproposechanges). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 109
@Transactional
public Proposal propose(Graph graph, String name, ExtractionResult found) {
    checkSchema(graph);
    Proposal proposal = proposals.save(create(graph, name, null, null, "", 1, Status.READY));
    Schema schema = schemas.seen(graph);
    ProposalMerger proposalMerger = new ProposalMerger(proposal.id(), schema, List.of(), items::save);
    proposalMerger.add(found, known.in(graph, schema, List.of(found)));
    check(
            !proposalMerger.items().isEmpty(),
            "Không có mục nào dùng được. %s",
            proposalMerger.notes().orElse("Hãy kiểm tra lại tên loại và thuộc tính trong cấu trúc"));
    return proposals.save(
            proposal.with(1, Status.READY, proposalMerger.notes().orElse(null)));
}
```

- **Dòng 109.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 113.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 115.** [`ExistingVertexFinder.in`](#existingvertexfinderin): Hỏi đồ thị một lần cho mọi cái tên vừa tìm thấy.
- **Dòng 119.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. [`ProposalMerger.notes`](#proposalmergernotes): Những thứ đã bỏ qua hoặc tự đặt, viết cho người duyệt đọc.

### `ExtractionService.resume`

Đọc nốt những đoạn còn lại của một lần đã dừng giữa chừng.

*Ai gọi: [`ProposalController.resume`](#proposalcontrollerresume).*

```java 125
@Transactional
public Proposal resume(Graph graph, long id) {
    Proposal proposal = service.get(graph, id);
    check(
            proposal.status() == Status.STOPPED && !service.running(graph, proposal),
            "Đề xuất này không dừng giữa chừng");
    aiGateway.check(ModelPurpose.EXTRACT, Sends.DATA);
    return submit(graph, proposal.with(proposal.done(), Status.READING, null));
}
```

- **Dòng 125.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 129.** Hai điều kiện: có khi trạng thái ghi "đã dừng" mà tác vụ vẫn đang trên đường dừng.

### `ExtractionService.submit`

*Ai gọi: [`ExtractionService.read`](#extractionserviceread), [`ExtractionService.resume`](#extractionserviceresume).*

```java 135
private Proposal submit(Graph graph, Proposal proposal) {
    Task task = tasks.submit(graph, TASK, "Đọc: " + proposal.name(), new Input(proposal.id()));
    return proposals.save(proposal.with(task.id()));
}
```

- **Dòng 136.** [`BackgroundTasks.submit`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ người dùng gửi.

### `ExtractionService.create`

*Ai gọi: [`ExtractionService.read`](#extractionserviceread), [`ExtractionService.propose`](#extractionservicepropose).*

```java 140
private static Proposal create(
        Graph graph, String name, Long documentId, String text, String note, int total, Status status) {
    String title = name == null ? "" : name.strip();
    check(!title.isEmpty() && title.length() <= LONGEST_NAME, "Tên đề xuất dài từ 1 đến %d ký tự", LONGEST_NAME);
    LocalDateTime now = LocalDateTime.now();
    return new Proposal(
            null,
            graph.id(),
            title,
            documentId,
            text,
            note,
            total,
            0,
            status,
            null,
            null,
            CurrentUser.name(),
            now,
            now);
}
```

- **Dòng 144.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `ExtractionService.checkSchema`

*Ai gọi: [`ExtractionService.read`](#extractionserviceread), [`ExtractionService.propose`](#extractionservicepropose).*

```java 162
private void checkSchema(Graph graph) {
    if (schemas.seen(graph).vertexLabels().isEmpty()) {
        throw conflict("Đồ thị chưa có loại đỉnh nào, hãy khai báo cấu trúc trước");
    }
}
```

- **Dòng 163.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.

### `ExtractionService.parts`

*Ai gọi: [`ExtractionService.read`](#extractionserviceread), [`ExtractTask.read`](#extracttaskread), [`ProposalController.suggest`](#proposalcontrollersuggest).*

```java 168
public static List<String> parts(String text) {
    check(text != null && !text.isBlank(), "Chưa có văn bản");
    check(text.length() <= LONGEST_TEXT, "Văn bản dài tối đa %,d ký tự", LONGEST_TEXT);
    return TextSplitter.split(text);
}
```

### `ExtractionService.service`

```java 40
private final ProposalService service;
```

### `ExtractionService.proposals`

```java 41
private final ProposalRepository proposals;
```

### `ExtractionService.items`

```java 42
private final ProposalItemRepository items;
```

### `ExtractionService.documents`

```java 43
private final DocumentService documents;
```

### `ExtractionService.aiGateway`

```java 44
private final AiGateway aiGateway;
```

### `ExtractionService.schemas`

```java 45
private final SchemaCatalog schemas;
```

### `ExtractionService.known`

```java 46
private final ExistingVertexFinder known;
```

### `ExtractionService.tasks`

```java 47
private final BackgroundTasks tasks;
```

### `ExtractionService.ExtractionService`

```java 49
ExtractionService(
        ProposalService service,
        ProposalRepository proposals,
        ProposalItemRepository items,
        DocumentService documents,
        AiGateway aiGateway,
        SchemaCatalog schemas,
        ExistingVertexFinder known,
        BackgroundTasks tasks) {
    this.service = service;
    this.proposals = proposals;
    this.items = items;
    this.documents = documents;
    this.aiGateway = aiGateway;
    this.schemas = schemas;
    this.known = known;
    this.tasks = tasks;
}
```

## `ExtractTask.java`

*Bean, 150 dòng, `ai/extract/application/ExtractTask.java`.*

Đọc văn bản ở nền, từng nhóm đoạn một. Nhóm nào xong là lưu ngay, nên dừng giữa chừng thì lần sau đọc tiếp từ đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`DocumentService`](tai-lieu.md#documentservicejava), [`ExtractionResult`](#extractionresultjava), [`Proposal`](#proposaljava), [`ProposalItem`](#proposalitemjava), [`ProposalMerger`](#proposalmergerjava), [`ProposalItemRepository`](#proposalitemrepositoryjava), [`ProposalRepository`](#proposalrepositoryjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 27
@Component
class ExtractTask implements TaskHandler {
    /** Số đoạn đọc cùng lúc. */
    private static final int TOGETHER = 4;
    /** Số tên đã tìm thấy được nhắc lại cho mô hình, để nó gọi cùng một người bằng cùng một tên. */
    private static final int REMINDED = 100;

    private final ProposalRepository proposals;
    private final ProposalItemRepository items;
    private final DocumentService documents;
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final TextExtractor extractor;
    private final ExistingVertexFinder known;
    private final TransactionTemplate transaction;

    ExtractTask(
            ProposalRepository proposals,
            ProposalItemRepository items,
            DocumentService documents,
            GraphCatalog graphs,
            SchemaCatalog schemas,
            TextExtractor extractor,
            ExistingVertexFinder known,
            TransactionTemplate transaction) {
        this.proposals = proposals;
        this.items = items;
        this.documents = documents;
        this.graphs = graphs;
        this.schemas = schemas;
        this.extractor = extractor;
        this.known = known;
        this.transaction = transaction;
    }
```

- **Dòng 27.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 28.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 34.** `proposals`: [`ProposalRepository`](#proposalrepositoryjava). Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh.
- **Dòng 35.** `items`: [`ProposalItemRepository`](#proposalitemrepositoryjava). Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.
- **Dòng 36.** `documents`: [`DocumentService`](tai-lieu.md#documentservicejava). Tài liệu của một đồ thị.
- **Dòng 37.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 38.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 39.** `extractor`: [`TextExtractor`](#textextractorjava). Nhờ mô hình đọc vài đoạn văn bản cùng lúc, và trả về đỉnh, cạnh tìm thấy ở từng đoạn.
- **Dòng 40.** `known`: [`ExistingVertexFinder`](#existingvertexfinderjava). Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã.
- **Dòng 41.** `transaction`: mở giao dịch cho đúng một đoạn mã.

### `ExtractTask.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 62
@Override
public String type() {
    return ExtractionService.TASK;
}
```

- **Dòng 62.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `ExtractTask.run`

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 67
@Override
public Object run(TaskRun task) throws InterruptedException {
    long id = task.input(ExtractionService.Input.class).proposal();
    String problem = null;
    try {
        return Map.of("proposal", id, "items", read(task, id));
    } catch (DomainException e) {
        problem = e.getMessage();
        throw e;
    } finally {
        // Ra khỏi đây bằng đường nào mà chưa đọc hết thì cũng phải ghi lại là đã dừng, nếu không sẽ không ai đọc
        // tiếp được.
        proposals.stopped(task.id(), problem);
    }
}
```

- **Dòng 69.** Dữ liệu vào được cất dạng JSON cùng tác vụ, nên máy chủ khởi động lại vẫn đọc ra.
- **Dòng 73.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 76.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 79.** `proposals.stopped(task.id(), problem);`: Câu SQL này chỉ đổi những đề xuất còn ở trạng thái `READING`. Đọc xong rồi thì nó không đụng tới.

### `ExtractTask.read`

*Ai gọi: [`ExtractTask.run`](#extracttaskrun).*

```java 83
private int read(TaskRun task, long id) throws InterruptedException {
    Graph graph = graphs.find(task.graphId()).orElseThrow(() -> missing("Đồ thị vừa bị xóa"));
    Proposal found = proposals.findById(id).orElseThrow(() -> missing("Đề xuất vừa bị xóa"));
    Proposal proposal = proposals.save(found.with(found.done(), Proposal.Status.READING, found.message()));
    List<String> parts = proposal.documentId() == null
            ? ExtractionService.parts(proposal.content())
            : documents.contents(documents.get(graph, proposal.documentId()));
    Schema schema = schemas.seen(graph);
    String instructions = extractor.instructions(graph, schema);
    ProposalMerger proposalMerger =
            new ProposalMerger(id, schema, items.findByProposalIdOrderById(id), items::save);
    for (int from = proposal.done(); from < parts.size(); from += TOGETHER) {
        task.progress(from * 100 / parts.size());
        int to = Math.min(from + TOGETHER, parts.size());
        String reminder = reminder(proposal.note(), proposalMerger);
        List<ExtractionResult> answers = extractor.read(parts.subList(from, to), instructions, reminder);
        // Người dùng có thể vừa bấm dừng hoặc xóa đề xuất trong lúc mô hình đang đọc.
        task.progress(to * 100 / parts.size());
        boolean last = to == parts.size() || full(proposalMerger, answers);
        Proposal now = proposal.with(to, last ? Proposal.Status.READY : Proposal.Status.READING, null);
        ProposalMerger.Known existing = known.in(graph, schema, answers);
        transaction.executeWithoutResult(_ -> {
            answers.forEach(answer -> proposalMerger.add(answer, existing));
            proposals.save(now.with(to, now.status(), message(proposalMerger, to, parts.size(), last)));
        });
        if (last) {
            break;
        }
    }
    return proposalMerger.items().size();
}
```

- **Dòng 84.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 85.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 89.** [`DocumentService.contents`](tai-lieu.md#documentservicecontents): Mọi đoạn của một tài liệu, theo thứ tự.
- **Dòng 90.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 91.** [`TextExtractor.instructions`](#textextractorinstructions): Lời dặn dùng chung cho mọi đoạn: phải làm gì, và đồ thị có những loại nào.
- **Dòng 93.** Nạp lại những mục của lần trước, nên đọc tiếp mà vẫn nhận ra người đã gặp. `items::save` là "cách cất", đưa vào để [`ProposalMerger`](#proposalmergerjava) không phải biết tới SQL.
- **Dòng 94.** Bắt đầu từ chỗ đã đọc xong, không phải từ 0.
- **Dòng 95.** `task.progress(from * 100 / parts.size());`: Vừa báo phần trăm, vừa là chỗ dừng: đã bị hủy thì lệnh này ném lỗi.
- **Dòng 96.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 98.** `subList` của `List`: một khúc của danh sách, chưa chép ra.
- **Dòng 103.** Đọc đồ thị **trước** khi mở giao dịch SQL, để giao dịch ngắn.
- **Dòng 104.** `executeWithoutResult` của `TransactionOperations`: chạy đoạn mã trong một giao dịch riêng.
- **Dòng 105.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 106.** Các mục mới và con số "đã đọc tới đâu" nằm trong cùng một giao dịch. Tắt máy lúc nào thì hai thứ cũng khớp nhau.

### `ExtractTask.full`

Ước trước số mục sắp có. Quá 2.000 thì nhóm này là nhóm cuối.

*Ai gọi: [`ExtractTask.read`](#extracttaskread).*

```java 115
private static boolean full(ProposalMerger proposalMerger, List<ExtractionResult> found) {
    int more = found.stream()
            .mapToInt(part -> (part.entities() == null ? 0 : part.entities().size())
                    + (part.relations() == null ? 0 : part.relations().size()))
            .sum();
    return proposalMerger.items().size() + more >= ProposalMerger.MOST;
}
```

- **Dòng 117.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên.

### `ExtractTask.message`

*Ai gọi: [`ExtractTask.read`](#extracttaskread).*

```java 123
private static String message(ProposalMerger proposalMerger, int done, int total, boolean last) {
    List<String> notes = new ArrayList<>();
    if (last && done < total) {
        notes.add("Đã đủ %,d mục nên dừng ở đoạn %d trong %d đoạn. Hãy tách văn bản ra để đọc nốt phần còn lại"
                .formatted(ProposalMerger.MOST, done, total));
    }
    proposalMerger.notes().ifPresent(notes::add);
    return notes.isEmpty() ? null : String.join(". ", notes);
}
```

- **Dòng 129.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`ProposalMerger.notes`](#proposalmergernotes): Những thứ đã bỏ qua hoặc tự đặt, viết cho người duyệt đọc.
- **Dòng 130.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `ExtractTask.reminder`

*Ai gọi: [`ExtractTask.read`](#extracttaskread).*

```java 133
private static String reminder(String note, ProposalMerger proposalMerger) {
    StringBuilder text = new StringBuilder();
    if (note != null && !note.isBlank()) {
        text.append("Lời dặn thêm của người dùng: ").append(note).append("\n\n");
    }
    String names = proposalMerger.items().stream()
            .filter(ProposalItem::isVertex)
            .limit(REMINDED)
            .map(item -> item.name() + " (" + item.label() + ")")
            .collect(Collectors.joining(", "));
    if (!names.isEmpty()) {
        text.append("Những đỉnh đã tìm thấy ở các đoạn trước, nếu gặp lại thì dùng đúng tên này: ")
                .append(names)
                .append("\n\n");
    }
    return text.toString();
}
```

- **Dòng 136.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 140.** `limit(REMINDED)`: Nhắc 100 tên đã gặp. Không nhắc thì đoạn sau ghi "ông An", đoạn trước ghi "Nguyễn Văn An", ra hai người.
- **Dòng 142.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

## `ProposalReviewService.java`

*Service, 182 dòng, `ai/extract/application/ProposalReviewService.java`.*

Người dùng xem từng mục của đề xuất, sửa lại, rồi nhận hoặc loại.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Nhiều luồng cùng chạy: `ReentrantLock` (khóa mà luồng đang giữ vào lại được).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Proposal`](#proposaljava), [`ProposalItem`](#proposalitemjava), [`ProposalMerger`](#proposalmergerjava), [`ProposalValidator`](#proposalvalidatorjava), [`ProposalItemRepository`](#proposalitemrepositoryjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 29
@Service
public class ProposalReviewService {
```

- **Dòng 29.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 45.** `service`: [`ProposalService`](#proposalservicejava). Các đề xuất đang có: ai được xem, đếm các mục, và xóa.
- **Dòng 46.** `items`: [`ProposalItemRepository`](#proposalitemrepositoryjava). Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.
- **Dòng 47.** `writer`: [`ProposalWriter`](#proposalwriterjava). Ghi những mục đã được duyệt vào đồ thị, bằng quyền của người duyệt.
- **Dòng 48.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 49.** `data`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.
- **Dòng 50.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.

### `ProposalReviewService.Decision`

Người duyệt làm gì với các mục đã chọn.

```java 32
public enum Decision {
    ACCEPT,
    REJECT,
    /** Loại nhầm thì đưa lại về chỗ chờ duyệt. */
    RESTORE
}
```

- **Dòng 32.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `ProposalReviewService.Decided`

- `failed`: những mục chưa ghi được, kèm lý do

```java 40
public record Decided(int changed, List<ProposalItem> failed) {}
```

### `ProposalReviewService.Entry`

Một mục, kèm tình trạng của nó so với đồ thị lúc này.

```java 43
public record Entry(ProposalItem item, boolean exists, String problem) {}
```

### `ProposalReviewService.entries`

*Ai gọi: [`ProposalController.get`](#proposalcontrollerget).*

```java 70
public List<Entry> entries(Graph graph, Proposal proposal) {
    Map<Long, ProposalItem> all = load(proposal);
    return data.read(graph, view -> {
        ProposalValidator check = new ProposalValidator(view, permissions.on(graph.space(), graph.name()), all);
        return all.values().stream().map(item -> entry(item, check)).toList();
    });
}
```

- **Dòng 72.** `return data.read(graph, view -> {`: Mọi mục được so với **cùng một thời điểm** của đồ thị.

### `ProposalReviewService.entry`

*Ai gọi: [`ProposalReviewService.entries`](#proposalreviewserviceentries).*

```java 78
private static Entry entry(ProposalItem item, ProposalValidator check) {
    if (!item.pending()) {
        return new Entry(item, item.status() == ProposalItem.Status.ACCEPTED, null);
    }
    ProposalValidator.Result result = check.of(item);
    return new Entry(item, result.existing() != null, result.problem() != null ? result.problem() : item.problem());
}
```

- **Dòng 79.** `if (!item.pending()) {`: Mục đã duyệt rồi thì khỏi kiểm lại.

### `ProposalReviewService.load`

*Ai gọi: [`ProposalReviewService.entries`](#proposalreviewserviceentries), [`ProposalReviewService.decide`](#proposalreviewservicedecide).*

```java 86
private Map<Long, ProposalItem> load(Proposal proposal) {
    Map<Long, ProposalItem> all = new LinkedHashMap<>();
    items.findByProposalIdOrderById(proposal.id()).forEach(item -> all.put(item.id(), item));
    return all;
}
```

### `ProposalReviewService.decide`

- `chosen`: null là mọi mục đang chờ; khi nhận thì trừ những mục chưa ghi được

*Ai gọi: [`ProposalController.decide`](#proposalcontrollerdecide). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 93
public Decided decide(Graph graph, long id, Decision decision, List<Long> chosen) {
    check(decision != null, "Chưa chọn nhận hay loại");
    Proposal proposal = service.get(graph, id);
    ReentrantLock turn = turns[Math.floorMod(id, turns.length)];
    turn.lock();
    try {
        Map<Long, ProposalItem> all = load(proposal);
        ProposalItem.Status from =
                decision == Decision.RESTORE ? ProposalItem.Status.REJECTED : ProposalItem.Status.PENDING;
        Set<Long> wanted = chosen == null ? all.keySet() : new HashSet<>(chosen);
        List<ProposalItem> picked = all.values().stream()
                .filter(item -> wanted.contains(item.id()) && item.status() == from)
                .toList();
        return decision == Decision.ACCEPT
                ? accept(graph, all, picked, chosen == null)
                : reject(all, picked, decision == Decision.REJECT);
    } finally {
        turn.unlock();
    }
}
```

- **Dòng 94.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 97.** `lock` của `ReentrantLock`: giữ khóa, có người đang giữ thì chờ.
- **Dòng 102.** `chosen == null ? all.keySet() : new HashSet<>(chosen)`: `null` là "mọi mục đang chờ", nút **Nhận tất cả**.
- **Dòng 104.** `item.status() == from`: Chỉ lấy mục đang ở đúng trạng thái. Bấm **Nhận** hai lần thì lần sau không có gì để làm.
- **Dòng 108.** [`ProposalReviewService.reject`](#proposalreviewservicereject): Loại một đỉnh thì những cạnh nối với nó cũng không ghi được nữa, nên loại luôn.
- **Dòng 110.** `unlock` của `ReentrantLock`: nhả khóa. Luôn đặt trong `finally` để lỗi cũng nhả.

### `ProposalReviewService.accept`

*Ai gọi: [`ProposalReviewService.decide`](#proposalreviewservicedecide).*

```java 114
private Decided accept(Graph graph, Map<Long, ProposalItem> all, List<ProposalItem> picked, boolean skipProblems) {
    List<ProposalItem> fine = data.read(graph, view -> {
        ProposalValidator check = new ProposalValidator(view, permissions.on(graph.space(), graph.name()), all);
        return picked.stream()
                .filter(item -> check.of(item).problem() == null)
                .toList();
    });
    List<ProposalItem> ready = skipProblems ? fine : picked;
    // Nhận một cạnh thì nhận luôn hai đỉnh của nó. Cạnh còn thiếu thì chưa ghi, nên hai đỉnh cũng phải đợi.
    Stream<ProposalItem> ends = fine.stream()
            .filter(item -> !item.isVertex())
            .flatMap(item -> Stream.of(item.sourceItem(), item.targetItem()))
            .map(all::get)
            .filter(end -> end != null && end.pending());
    List<ProposalItem> order = Stream.of(
                    ready.stream().filter(ProposalItem::isVertex),
                    ends,
                    ready.stream().filter(item -> !item.isVertex()))
            .flatMap(part -> part)
            .distinct()
            .toList();
    List<ProposalItem> failed = writer.write(graph, all, order);
    return new Decided(order.size() - failed.size(), failed);
}
```

- **Dòng 121.** `List<ProposalItem> ready = skipProblems ? fine : picked;`: Nhận tất cả thì lặng lẽ chừa mục còn lỗi. Chọn đích danh một mục lỗi thì phải báo lỗi của nó.
- **Dòng 125.** `Stream.of(item.sourceItem(), item.targetItem())`: Nhận cạnh "An làm ở Đất Lành" thì phải có cả An và Đất Lành. `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 132.** `.flatMap(part -> part)`: Thứ tự: đỉnh được chọn, đỉnh ở hai đầu cạnh, rồi mới tới cạnh. `distinct` bỏ trùng mà vẫn giữ thứ tự.
- **Dòng 133.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 135.** [`ProposalWriter.write`](#proposalwriterwrite): Mỗi mục được hay không là việc riêng của nó: một mục lỗi không làm hỏng những mục khác.

### `ProposalReviewService.reject`

Loại một đỉnh thì những cạnh nối với nó cũng không ghi được nữa, nên loại luôn.

*Ai gọi: [`ProposalReviewService.decide`](#proposalreviewservicedecide).*

```java 140
private Decided reject(Map<Long, ProposalItem> all, List<ProposalItem> picked, boolean reject) {
    Set<Long> ids = new HashSet<>(picked.stream().map(ProposalItem::id).toList());
    List<ProposalItem> changed = all.values().stream()
            .filter(item -> ids.contains(item.id())
                    || reject
                            && item.pending()
                            && !item.isVertex()
                            && (ids.contains(item.sourceItem()) || ids.contains(item.targetItem())))
            .map(item -> item.rejected(reject))
            .toList();
    items.saveAll(changed);
    return new Decided(changed.size(), List.of());
}
```

- **Dòng 144.** `|| reject`: Chỉ kéo theo cạnh khi **loại**. Khôi phục một đỉnh thì không tự khôi phục các cạnh.
- **Dòng 150.** `saveAll` của `ListCrudRepository`: lưu nhiều dòng.

### `ProposalReviewService.edit`

Sửa một mục đang chờ duyệt.

*Ai gọi: [`ProposalController.edit`](#proposalcontrolleredit). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 155
public ProposalItem edit(Graph graph, long id, long itemId, String name, Map<String, Object> values) {
    Proposal proposal = service.get(graph, id);
    ReentrantLock turn = turns[Math.floorMod(id, turns.length)];
    turn.lock();
    try {
        ProposalItem item = items.findById(itemId)
                .filter(found -> found.proposalId() == proposal.id())
                .orElseThrow(() -> missing("Không có mục %d", itemId));
        check(item.pending(), "Mục này đã được duyệt nên không sửa được nữa");
        Map<String, Object> kept = new LinkedHashMap<>(values == null ? Map.of() : values);
        Schema schema = schemas.seen(graph);
        Label label = item.isVertex() ? schema.vertexLabel(item.label()) : schema.edgeLabel(item.label());
        kept.replaceAll((field, value) -> label.property(field)
                .filter(_ -> value != null)
                .map(property -> ProposalMerger.shown(property, value))
                .orElse(value));
        kept.values().removeIf(Objects::isNull);
        String title = "";
        if (label instanceof VertexLabel vertex) {
            String chosen = name == null || name.isBlank() ? item.name() : name;
            title = ProposalMerger.title(vertex, chosen, kept);
        }
        return items.save(item.with(title, kept));
    } finally {
        turn.unlock();
    }
}
```

- **Dòng 165.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 169.** `ProposalMerger.shown(property, value)`: Đưa giá trị về đúng kiểu nếu được. Sai kiểu thì giữ nguyên chữ, người duyệt sẽ thấy lời báo. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.
- **Dòng 171.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.
- **Dòng 173.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 175.** [`ProposalMerger.title`](#proposalmergertitle): Tên của mục: tên gọi nếu loại này có, nếu không thì khóa chính khi đã đủ, vì đó là cái sẽ thành ID.

### `ProposalReviewService.service`

```java 45
private final ProposalService service;
```

### `ProposalReviewService.items`

```java 46
private final ProposalItemRepository items;
```

### `ProposalReviewService.writer`

```java 47
private final ProposalWriter writer;
```

### `ProposalReviewService.schemas`

```java 48
private final SchemaCatalog schemas;
```

### `ProposalReviewService.data`

```java 49
private final GraphDataService data;
```

### `ProposalReviewService.permissions`

```java 50
private final PermissionService permissions;
```

### `ProposalReviewService.turns`

```java 52
private final ReentrantLock[] turns =
        Stream.generate(ReentrantLock::new).limit(64).toArray(ReentrantLock[]::new);
```

- **Dòng 53.** 64 ổ khóa có sẵn, đề xuất số `id` dùng ổ `id % 64`. Tên kỹ thuật: *lock striping*. Rẻ hơn tạo một ổ cho mỗi đề xuất rồi lo dọn đi.

### `ProposalReviewService.ProposalReviewService`

```java 55
ProposalReviewService(
        ProposalService service,
        ProposalItemRepository items,
        ProposalWriter writer,
        SchemaCatalog schemas,
        GraphDataService data,
        PermissionService permissions) {
    this.service = service;
    this.items = items;
    this.writer = writer;
    this.schemas = schemas;
    this.data = data;
    this.permissions = permissions;
}
```

## `ProposalService.java`

*Service, 116 dòng, `ai/extract/application/ProposalService.java`.*

Các đề xuất đang có: ai được xem, đếm các mục, và xóa. Dựng đồ thị từ văn bản đi qua ba bước (Human-in-the-Loop): `ExtractionService` gửi văn bản cho mô hình đọc, `ProposalReviewService` cho người dùng xem, sửa, nhận hoặc loại từng mục, và chỉ mục được nhận mới được `ProposalWriter` ghi vào đồ thị.

**Mô hình đề xuất, người quyết định.** Mô hình có thể đọc nhầm, nên không có gì nó viết ra được vào thẳng đồ thị.

```text
Văn bản ─► ExtractTask (mô hình đọc từng đoạn) ─► proposal_item (đang chờ)
                                                       │ người xem, sửa, nhận hoặc loại
                                                       ▼
                                                 ProposalWriter ─► đồ thị
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Proposal`](#proposaljava), [`ProposalItem`](#proposalitemjava), [`ProposalItemRepository`](#proposalitemrepositoryjava), [`ProposalRepository`](#proposalrepositoryjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`TaskCancelled`](../task/tac-vu.md#taskcancelledjava).

### Khai báo

```java 32
@Service
public class ProposalService {
    private final ProposalRepository proposals;
    private final ProposalItemRepository items;
    private final PermissionService permissions;
    private final BackgroundTasks tasks;

    ProposalService(
            ProposalRepository proposals,
            ProposalItemRepository items,
            PermissionService permissions,
            BackgroundTasks tasks) {
        this.proposals = proposals;
        this.items = items;
        this.permissions = permissions;
        this.tasks = tasks;
    }
```

- **Dòng 32.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 34.** `proposals`: [`ProposalRepository`](#proposalrepositoryjava). Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh.
- **Dòng 35.** `items`: [`ProposalItemRepository`](#proposalitemrepositoryjava). Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.
- **Dòng 36.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 37.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.

### `ProposalService.running`

*Ai gọi: [`ExtractionService.resume`](#extractionserviceresume), [`ProposalService.delete`](#proposalservicedelete).*

```java 50
boolean running(Graph graph, Proposal proposal) {
    return proposal.taskId() != null
            && tasks.some(graph, List.of(proposal.taskId())).stream()
                    .anyMatch(task -> !task.status().finished());
}
```

- **Dòng 52.** [`BackgroundTasks.some`](../task/tac-vu.md#backgroundtasksjava): Vài tác vụ của đồ thị này.
- **Dòng 53.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `ProposalService.creator`

Đề xuất có thể chứa bất cứ thứ gì trong văn bản, nên chỉ người gửi và người xem được cả đồ thị mới thấy.

Trả về chữ rỗng là "không lọc". Người xem được cả đồ thị thì thấy mọi đề xuất, người khác chỉ thấy cái mình gửi.

*Ai gọi: [`ProposalService.page`](#proposalservicepage), [`ProposalService.get`](#proposalserviceget).*

```java 57
private String creator(Graph graph) {
    return permissions.on(graph.space(), graph.name()).whole(Action.READ) ? "" : CurrentUser.name();
}
```

- **Dòng 58.** [`Access.whole`](../auth/hop-dong.md#accesswhole): Có được làm việc này với mọi loại, kể cả những loại sau này mới khai báo, và không bị giấu thuộc tính nào không.

### `ProposalService.page`

*Ai gọi: [`ProposalController.page`](#proposalcontrollerpage).*

```java 61
public Page<Proposal> page(Graph graph, Paging paging) {
    String creator = creator(graph);
    long total = proposals.count(graph.id(), creator);
    return Page.of(
            proposals.page(graph.id(), creator, paging.all() ? total : paging.size(), paging.offset()),
            total,
            paging);
}
```

- **Dòng 62.** [`ProposalService.creator`](#proposalservicecreator): Đề xuất có thể chứa bất cứ thứ gì trong văn bản, nên chỉ người gửi và người xem được cả đồ thị mới thấy.
- **Dòng 65.** [`ProposalRepository.page`](#proposalrepositorypage): Không lấy văn bản gốc, vì nó có thể rất dài mà danh sách không cần.

### `ProposalService.counts`

Số mục theo trạng thái của từng đề xuất.

*Ai gọi: [`ProposalController.page`](#proposalcontrollerpage), [`ProposalController.get`](#proposalcontrollerget).*

```java 71
public Map<Long, Map<ProposalItem.Status, Long>> counts(Collection<Long> ids) {
    Map<Long, Map<ProposalItem.Status, Long>> counts = new HashMap<>();
    if (ids.isEmpty()) {
        return counts;
    }
    items.count(ids)
            .forEach(count -> counts.computeIfAbsent(count.proposalId(), any -> new HashMap<>())
                    .put(count.status(), count.items()));
    return counts;
}
```

- **Dòng 73.** `if (ids.isEmpty()) {`: Câu SQL `in ()` rỗng là sai cú pháp.
- **Dòng 77.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `ProposalService.get`

*Ai gọi: [`ExtractionService.resume`](#extractionserviceresume), [`ProposalReviewService.decide`](#proposalreviewservicedecide), [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalService.delete`](#proposalservicedelete), [`ProposalController.get`](#proposalcontrollerget), [`ProposalController.named`](#proposalcontrollernamed).*

```java 82
public Proposal get(Graph graph, long id) {
    String creator = creator(graph);
    return proposals
            .findById(id)
            .filter(proposal -> proposal.graphId() == graph.id()
                    && (creator.isEmpty() || proposal.creator().equals(creator)))
            .orElseThrow(() -> missing("Không có đề xuất %d", id));
}
```

### `ProposalService.delete`

Bỏ đề xuất. Những gì đã ghi vào đồ thị thì vẫn còn.

*Ai gọi: [`ProposalController.delete`](#proposalcontrollerdelete).*

```java 92
@Transactional
public void delete(Graph graph, long id) {
    Proposal proposal = get(graph, id);
    if (running(graph, proposal)) {
        tasks.cancel(graph, proposal.taskId());
    }
    proposals.deleteById(id);
}
```

- **Dòng 92.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 95.** `if (running(graph, proposal)) {`: Dừng tác vụ trước, nếu không nó đọc tiếp cho một đề xuất đã mất.
- **Dòng 98.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `ProposalService.onTaskCancelled`

Module [`task`](../task.md) không biết gì về đề xuất. Nó phát sự kiện, ở đây tự nghe.

*Ai gọi: Spring, khi có sự kiện.*

```java 101
@EventListener
void onTaskCancelled(TaskCancelled event) {
    proposals.stopped(event.id(), "Đã dừng theo yêu cầu");
}
```

- **Dòng 101.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `TaskCancelled`, ngay trong giao dịch của bên phát.
- **Dòng 103.** [`ProposalRepository.stopped`](#proposalrepositorystopped): Tác vụ dừng mà chưa đọc hết.

### `ProposalService.onGraphDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 106
@EventListener
void onGraphDeleted(GraphDeleted event) {
    proposals.deleteByGraph(event.graph().id());
}
```

- **Dòng 106.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `ProposalService.onAccountDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 111
@EventListener
void onAccountDeleted(AccountDeleted event) {
    proposals.forget(event.username());
    items.forget(event.username());
}
```

- **Dòng 111.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.

## `ProposalWriter.java`

*Bean, 162 dòng, `ai/extract/application/ProposalWriter.java`.*

Ghi những mục đã được duyệt vào đồ thị, bằng quyền của người duyệt. Đỉnh trước, cạnh sau.

Đồ thị nằm ở RocksDB, việc duyệt nằm ở SQL, không chung một giao dịch được. Mỗi lượt vì vậy có ba bước: cất vào SQL ID sắp dùng, ghi đồ thị bằng đúng những ID đó, rồi cất vào SQL là đã xong. Máy tắt ở bước nào thì duyệt lại cũng ra đúng một đỉnh cho mỗi mục, vì ghi lại bằng ID cũ là gặp lại chính đỉnh cũ.

Bài toán khó nhất của phần này: hai kho không chung giao dịch. Nếu ghi đồ thị xong mà máy tắt trước khi SQL kịp ghi "đã nhận", lần duyệt sau sẽ tạo đỉnh **thứ hai**. Cách giải:

1. Chọn sẵn ID, cất vào SQL.
2. Ghi đồ thị bằng đúng ID đó.
3. Ghi vào SQL là đã xong.

Tắt ở đâu thì lần sau cũng dùng lại ID cũ, gặp lại đỉnh cũ. Tên kỹ thuật của tính chất này: **idempotent**, làm lại nhiều lần vẫn ra một kết quả.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`ProposalItem`](#proposalitemjava), [`ProposalValidator`](#proposalvalidatorjava), [`ProposalItemRepository`](#proposalitemrepositoryjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`Access`](../auth/hop-dong.md#accessjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`GraphWriteSession`](../graphdata/hop-dong.md#graphwritesessionjava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Element`](../graphdata/kieu.md#elementjava), [`Ids`](../graphdata/kieu.md#idsjava), [`IfExists`](../graphdata/kieu.md#ifexistsjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 37
@Component
class ProposalWriter {
    /** Số mục trong một lượt. Ứng dụng tắt giữa chừng thì nhiều nhất ngần này mục phải duyệt lại. */
    private static final int TOGETHER = 50;
```

- **Dòng 37.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 44.** `data`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.
- **Dòng 45.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 46.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 47.** `repository`: [`ProposalItemRepository`](#proposalitemrepositoryjava). Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.

### `ProposalWriter.Outcome`

```java 42
private record Outcome(long item, String elementId, String problem) {}
```

### `ProposalWriter.write`

Mỗi mục được hay không là việc riêng của nó: một mục lỗi không làm hỏng những mục khác.

- `items`: mọi mục của đề xuất, theo số hiệu; được cập nhật theo kết quả
- `chosen`: những mục cần ghi, đỉnh đứng trước
- Trả về: những mục chưa ghi được, kèm lý do ở `problem`

*Ai gọi: [`ProposalReviewService.accept`](#proposalreviewserviceaccept). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 67
List<ProposalItem> write(Graph graph, Map<Long, ProposalItem> items, List<ProposalItem> chosen) {
    Access access = permissions.on(graph.space(), graph.name());
    List<ProposalItem> failed = new ArrayList<>();
    for (int from = 0; from < chosen.size(); from += TOGETHER) {
        List<ProposalItem> batch =
                reserve(graph, items, chosen.subList(from, Math.min(from + TOGETHER, chosen.size())));
        // Giao dịch đụng người khác thì được chạy lại từ đầu, nên kết quả chỉ được mang ra bằng giá trị trả về.
        List<Outcome> outcomes = data.write(graph, editor -> {
            editor.keepIds();
            ProposalValidator state = new ProposalValidator(editor, access, items);
            return batch.stream().map(item -> write(editor, state, item)).toList();
        });
        repository.saveAll(outcomes.stream()
                .map(outcome -> {
                    ProposalItem item = items.get(outcome.item());
                    ProposalItem now = outcome.problem() == null
                            ? item.accepted(outcome.elementId())
                            : item.failed(outcome.problem());
                    items.put(now.id(), now);
                    if (outcome.problem() != null) {
                        failed.add(now);
                    }
                    return now;
                })
                .toList());
    }
    return failed;
}
```

- **Dòng 72.** [`ProposalWriter.reserve`](#proposalwriterreserve): Cấp ID cho những đỉnh tự sinh ID và cất vào SQL trước khi đụng tới đồ thị.
- **Dòng 74.** [`GraphDataService.write`](../graphdata/hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì.
- **Dòng 75.** `editor.keepIds();`: Cho phép tự đưa ID vào loại đỉnh tự sinh ID.
- **Dòng 77.** Trả kết quả ra bằng giá trị trả về, không sửa danh sách bên ngoài. Khối này có thể chạy lại khi đụng người khác, sửa bên ngoài thì kết quả bị ghi hai lần.
- **Dòng 86.** `if (outcome.problem() != null) {`: Mục lỗi vẫn ở trạng thái chờ, kèm lý do.

### `ProposalWriter.reserve`

Cấp ID cho những đỉnh tự sinh ID và cất vào SQL trước khi đụng tới đồ thị. Mục đã được cấp từ lần trước thì giữ nguyên.

*Ai gọi: [`ProposalWriter.write`](#proposalwriterwrite).*

```java 100
private List<ProposalItem> reserve(Graph graph, Map<Long, ProposalItem> items, List<ProposalItem> batch) {
    Schema schema = schemas.of(graph);
    Set<String> automatic = schema.vertexLabels().stream()
            .filter(label -> label.idStrategy() == IdStrategy.AUTOMATIC)
            .map(VertexLabel::name)
            .collect(Collectors.toSet());
    List<ProposalItem> reserved = batch.stream()
            .filter(item -> item.isVertex() && item.elementId() == null && automatic.contains(item.label()))
            .map(item -> item.reserved(String.valueOf(Ids.next())))
            .toList();
    if (reserved.isEmpty()) {
        return batch;
    }
    repository.saveAll(reserved);
    reserved.forEach(item -> items.put(item.id(), item));
    return batch.stream().map(item -> items.get(item.id())).toList();
}
```

- **Dòng 101.** [`SchemaCatalog.of`](../schema/hop-dong.md#schemacatalogjava): Toàn bộ schema ở phiên bản của `graph`, hoặc mới hơn nếu vừa có người đổi.
- **Dòng 102.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 105.** `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 107.** `item.elementId() == null && automatic.contains(item.label())`: Chỉ đỉnh tự sinh ID mới cần cấp trước. Loại dùng khóa chính thì ID tính ra từ dữ liệu, lần nào cũng như nhau.
- **Dòng 108.** [`ProposalItem.reserved`](#proposalitemreserved): Cấp trước ID cho đỉnh thuộc loại tự sinh ID, và cất lại trước khi ghi đồ thị (Write-Ahead Intent). [`Ids.next`](../graphdata/kieu.md#idsnext): Số tự sinh, luôn tăng.

### `ProposalWriter.write (2)`

*Ai gọi: [`ProposalWriter.write`](#proposalwriterwrite).*

```java 118
private static Outcome write(GraphWriteSession editor, ProposalValidator state, ProposalItem item) {
    String[] id = new String[1];
    String problem = editor.attempt(() -> id[0] = put(editor, state.of(item), item));
    return new Outcome(item.id(), id[0], problem);
}
```

- **Dòng 119.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 120.** `attempt` thử một việc, hỏng thì chỉ bỏ việc đó và trả về lý do. Mảng một phần tử vì lambda không gán được biến bên ngoài.

### `ProposalWriter.put`

Trả về ID trong đồ thị. Đã có sẵn thì chỉ thêm những thuộc tính còn thiếu, không đè lên điều đang có.

*Ai gọi: [`ProposalWriter.write`](#proposalwriterwrite-2).*

```java 125
private static String put(GraphWriteSession editor, ProposalValidator.Result now, ProposalItem item) {
    check(now.problem() == null, "%s", now.problem());
    Map<String, Object> values = new LinkedHashMap<>(now.values());
    Element old = null;
    if (now.existing() != null) {
        if (item.isVertex()) {
            editor.holdVertex(now.id());
            old = editor.vertex(now.id());
        } else {
            editor.holdEdge((EdgeId) now.id());
            old = editor.edge((EdgeId) now.id());
        }
    }
    if (old != null) {
        values.keySet().removeAll(old.properties().keySet());
        if (!values.isEmpty() && item.isVertex()) {
            editor.updateVertex(now.id(), values);
        }
        if (!values.isEmpty() && !item.isVertex()) {
            editor.updateEdge((EdgeId) now.id(), values);
        }
        return text(now.id());
    }
    if (!item.isVertex()) {
        EdgeId id = (EdgeId) now.id();
        return editor.addEdge(item.label(), id.source(), id.target(), values)
                .id()
                .toString();
    }
    boolean primary = editor.schema().vertexLabel(item.label()).idStrategy() == IdStrategy.PRIMARY_KEY;
    return text(editor.addVertex(item.label(), primary ? null : now.id(), values, IfExists.FAIL)
            .id());
}
```

- **Dòng 126.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 131.** `editor.holdVertex(now.id());`: Giữ chỗ rồi mới đọc: không ai đổi được nó giữa lúc đọc và lúc ghi.
- **Dòng 132.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null.
- **Dòng 134.** [`GraphWriteSession.holdEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Như `holdVertex`, với cạnh.
- **Dòng 135.** [`GraphReadSession.edge`](../graphdata/hop-dong.md#graphreadsessionjava): Cạnh có ID này, hoặc null.
- **Dòng 139.** `values.keySet().removeAll(old.properties().keySet());`: Chỉ thêm điều còn thiếu. Dữ liệu người nhập tay đáng tin hơn điều mô hình đọc ra.
- **Dòng 141.** [`GraphWriteSession.updateVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.
- **Dòng 144.** [`GraphWriteSession.updateEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.
- **Dòng 150.** [`GraphWriteSession.addEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Nối hai đỉnh, hoặc thay toàn bộ thuộc tính nếu cạnh này đã có.
- **Dòng 154.** [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 155.** `FAIL`: tới đây thì đỉnh chắc chắn chưa có, nếu có thì phải báo.

### `ProposalWriter.text`

*Ai gọi: [`ProposalWriter.put`](#proposalwriterput).*

```java 159
private static String text(Object id) {
    return String.valueOf(Values.show(id));
}
```

- **Dòng 160.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

### `ProposalWriter.data`

```java 44
private final GraphDataService data;
```

### `ProposalWriter.permissions`

```java 45
private final PermissionService permissions;
```

### `ProposalWriter.schemas`

```java 46
private final SchemaCatalog schemas;
```

### `ProposalWriter.repository`

```java 47
private final ProposalItemRepository repository;
```

### `ProposalWriter.ProposalWriter`

```java 49
ProposalWriter(
        GraphDataService data,
        PermissionService permissions,
        SchemaCatalog schemas,
        ProposalItemRepository repository) {
    this.data = data;
    this.permissions = permissions;
    this.schemas = schemas;
    this.repository = repository;
}
```

## `SchemaSuggester.java`

*Bean, 99 dòng, `ai/extract/application/SchemaSuggester.java`.*

Nhờ mô hình đọc văn bản mẫu và gợi ý schema. Mô hình chỉ điền vào mẫu có sẵn, câu lệnh schema do chương trình viết ra, nên mô hình nhỏ cũng dùng được. Câu lệnh không được chạy ở đây: người dùng sửa rồi tự chạy.

Đồ thị còn trống, chưa có loại nào. Đưa văn bản mẫu vào, nhận về cấu trúc gợi ý.

Mô hình **không viết câu lệnh**. Nó chỉ điền tên vào mẫu [`SuggestedSchema`](#suggestedschemajava), còn câu lệnh do Java ghép. Mô hình nhỏ điền mẫu thì được, viết đúng cú pháp thì hay sai.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`SuggestedSchema`](#suggestedschemajava), [`SuggestedSchemaScript`](#suggestedschemascriptjava), [`SuggestedSchemaScript.Added`](#suggestedschemascriptjava), [`AiOptions`](cai-dat.md#aioptionsjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`Prompt`](cai-dat.md#promptjava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Request`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 27
@Component
public class SchemaSuggester {
    /** Schema chỉ cần vài đoạn mẫu, lấy rải đều trong văn bản. */
    private static final int SAMPLES = 12;
```

- **Dòng 27.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 38.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 39.** `options`: [`AiOptions`](cai-dat.md#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 40.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.

### `SchemaSuggester.Suggestion`

- `problem`: vì sao câu lệnh này chưa chạy được, null nếu chạy được
- `vertices`: những gì câu lệnh sẽ thêm, để vẽ ra cho người không đọc được câu lệnh

```java 36
public record Suggestion(String script, String problem, List<Added> vertices, List<Added> edges) {}
```

### `SchemaSuggester.suggest`

*Ai gọi: [`ProposalController.suggest`](#proposalcontrollersuggest).*

```java 48
public Suggestion suggest(Graph graph, List<String> parts, String note) {
    Schema schema = schemas.seen(graph);
    StringBuilder ask = new StringBuilder();
    if (!schema.vertexLabels().isEmpty()) {
        ask.append(known(schema)).append("\n\n");
    }
    if (note != null && !note.isBlank()) {
        ask.append("Lời dặn thêm của người dùng: ").append(note.strip()).append("\n\n");
    }
    int step = Math.max(1, (parts.size() + SAMPLES - 1) / SAMPLES);
    for (int i = 0; i < parts.size(); i += step) {
        ask.append("<văn_bản>\n")
                .append(parts.get(i).replace("</văn_bản", "< /văn_bản"))
                .append("\n</văn_bản>\n");
    }
    SuggestedSchema suggested = aiGateway.fill(
            new Request(ModelPurpose.EXTRACT, Sends.DATA, options.prompt(Prompt.SCHEMA), ask.toString()),
            SuggestedSchema.class);
    SuggestedSchemaScript script = new SuggestedSchemaScript(suggested, schema);
    return new Suggestion(script.text(), problemOf(graph, script), script.vertices(), script.edges());
}
```

- **Dòng 49.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 51.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 52.** [`SchemaSuggester.known`](#schemasuggesterknown): Viết gọn những loại đã có.
- **Dòng 57.** Chia rồi làm tròn lên. 30 đoạn thì cứ 3 đoạn lấy một, trải đều từ đầu tới cuối. `max` của `Math`: lấy số lớn hơn.
- **Dòng 60.** `parts.get(i).replace("</văn_bản", "< /văn_bản")`: Phá thẻ đóng giả, như ở [`AnswerSource.write`](tra-loi.md#answersourcewrite).
- **Dòng 63.** [`AiGateway.fill`](cai-dat.md#aigatewayfill): Hỏi mô hình và nhận về một mẫu đã điền đủ các ô.
- **Dòng 64.** [`AiOptions.prompt`](cai-dat.md#aioptionsprompt): Lời dặn đang dùng.
- **Dòng 67.** Câu lệnh có lỗi vẫn trả về, để người dùng sửa thay vì mất trắng.

### `SchemaSuggester.problemOf`

Vì sao câu lệnh chưa chạy được, null nếu chạy được.

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest).*

```java 71
private String problemOf(Graph graph, SuggestedSchemaScript script) {
    if (script.text().isEmpty()) {
        return "AI không thấy loại nào mới trong văn bản này. Cấu trúc hiện có có thể đã đủ dùng";
    }
    try {
        schemas.check(graph, script.text());
        return null;
    } catch (DomainException e) {
        return e.getMessage();
    }
}
```

- **Dòng 76.** [`SchemaCatalog.check`](../schema/hop-dong.md#schemacatalogjava): Chạy thử câu lệnh schema mà không lưu gì.

### `SchemaSuggester.known`

Viết gọn những loại đã có. Đưa cả schema đầy đủ thì mô hình nhỏ chỉ chép lại nó, không tìm loại mới nữa.

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest).*

```java 84
private static String known(Schema schema) {
    String vertices = schema.vertexLabels().stream()
            .map(label -> label.name() + " (" + names(label) + ")")
            .collect(Collectors.joining("; "));
    String edges = schema.edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .map(label -> label.name() + " (" + label.sourceLabel() + " -> " + label.targetLabel() + ")")
            .collect(Collectors.joining("; "));
    return "Đồ thị đã có sẵn những loại này, đừng ghi lại:\nLoại đỉnh: " + vertices
            + (edges.isEmpty() ? "" : "\nLoại cạnh: " + edges);
}
```

- **Dòng 88.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `SchemaSuggester.names`

*Ai gọi: [`SchemaSuggester.known`](#schemasuggesterknown).*

```java 96
private static String names(Label label) {
    return label.properties().stream().map(Property::name).collect(Collectors.joining(", "));
}
```

### `SchemaSuggester.aiGateway`

```java 38
private final AiGateway aiGateway;
```

### `SchemaSuggester.options`

```java 39
private final AiOptions options;
```

### `SchemaSuggester.schemas`

```java 40
private final SchemaCatalog schemas;
```

### `SchemaSuggester.SchemaSuggester`

```java 42
SchemaSuggester(AiGateway aiGateway, AiOptions options, SchemaCatalog schemas) {
    this.aiGateway = aiGateway;
    this.options = options;
    this.schemas = schemas;
}
```

## `TextExtractor.java`

*Bean, 66 dòng, `ai/extract/application/TextExtractor.java`.*

Nhờ mô hình đọc vài đoạn văn bản cùng lúc, và trả về đỉnh, cạnh tìm thấy ở từng đoạn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `ExecutionException` (việc giao cho luồng khác bị lỗi), `ExecutorService` (nơi nhận việc và phân cho các luồng), `Executors` (tạo sẵn các kiểu `ExecutorService`), `Future` (kết quả sẽ có sau).

**Dùng của dự án:** [`ValueSamples`](viet-cau.md#valuesamplesjava), [`SchemaText`](viet-cau.md#schematextjava), [`ExtractionResult`](#extractionresultjava), [`AiOptions`](cai-dat.md#aioptionsjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`Prompt`](cai-dat.md#promptjava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Request`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 24
@Component
class TextExtractor {
    private final AiGateway aiGateway;
    private final AiOptions options;
    private final ValueSamples samples;

    TextExtractor(AiGateway aiGateway, AiOptions options, ValueSamples samples) {
        this.aiGateway = aiGateway;
        this.options = options;
        this.samples = samples;
    }
```

- **Dòng 24.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 27.** `options`: [`AiOptions`](cai-dat.md#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 28.** `samples`: [`ValueSamples`](viet-cau.md#valuesamplesjava). Vài giá trị có thật của các thuộc tính chữ.

### `TextExtractor.instructions`

Lời dặn dùng chung cho mọi đoạn: phải làm gì, và đồ thị có những loại nào.

*Ai gọi: [`ExtractTask.read`](#extracttaskread).*

```java 37
String instructions(Graph graph, Schema schema) {
    return options.prompt(Prompt.EXTRACT) + "\n\n# Schema của đồ thị\n\n"
            + SchemaText.write(schema, samples.of(graph));
}
```

- **Dòng 38.** [`AiOptions.prompt`](cai-dat.md#aioptionsprompt): Lời dặn đang dùng.
- **Dòng 39.** `SchemaText.write(schema, samples.of(graph))`: Mô hình phải biết đồ thị có những loại nào thì mới xếp được "An" vào `nguoi`.

### `TextExtractor.read`

- `reminder`: những gì cần nhắc thêm trước mỗi đoạn

*Ai gọi: [`ExtractTask.read`](#extracttaskread).*

```java 43
List<ExtractionResult> read(List<String> parts, String instructions, String reminder) throws InterruptedException {
    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
        List<Future<ExtractionResult>> answers = parts.stream()
                .map(part -> request(part, instructions, reminder))
                .map(request ->
                        pool.submit(CurrentUser.carry(() -> aiGateway.fill(request, ExtractionResult.class))))
                .toList();
        List<ExtractionResult> found = new ArrayList<>();
        for (Future<ExtractionResult> answer : answers) {
            found.add(answer.get());
        }
        return found;
    } catch (ExecutionException e) {
        throw e.getCause() instanceof RuntimeException known ? known : new IllegalStateException(e.getCause());
    }
}
```

- **Dòng 48.** Bốn đoạn đọc cùng lúc, mỗi đoạn một luồng ảo. `submit` của `ExecutorService`: giao việc cho nhóm luồng.
- **Dòng 52.** `get` của `Future`: chờ kết quả.

### `TextExtractor.request`

*Ai gọi: [`TextExtractor.read`](#textextractorread).*

```java 60
private static Request request(String part, String instructions, String reminder) {
    // Văn bản không được tự đóng thẻ rồi viết tiếp lời dặn của riêng nó.
    String text = part.replace("</văn_bản", "< /văn_bản");
    return new Request(
            ModelPurpose.EXTRACT, Sends.DATA, instructions, reminder + "<văn_bản>\n" + text + "\n</văn_bản>");
}
```

## `ExtractionResult.java`

*Record, 18 dòng, `ai/extract/domain/ExtractionResult.java`.*

Mẫu để mô hình điền những gì tìm thấy trong một đoạn văn bản. Tên trường cũng là lời dặn cho mô hình, đừng đổi tùy tiện.

Mẫu này được đổi thành *JSON Schema* gửi cho mô hình. Tên trường là một phần của lời dặn: `from`, `to`, `quote` nói cho mô hình biết phải điền gì.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 9
public record ExtractionResult(List<Entity> entities, List<Relation> relations) {
```

### `ExtractionResult.Entity`

- `name`: tên để cạnh nhắc tới, và để người duyệt nhận ra

```java 11
public record Entity(String label, String name, List<Value> values, String quote) {}
```

### `ExtractionResult.Relation`

- `from`: tên của đỉnh nguồn, như ở `Entity.name`

```java 14
public record Relation(String label, String from, String to, List<Value> values, String quote) {}
```

### `ExtractionResult.Value`

Một thuộc tính, luôn viết thành chữ.

```java 17
public record Value(String name, String value) {}
```

- **Dòng 17.** `String value`: Luôn là chữ. Bắt mô hình tự chọn kiểu số hay ngày thì nó hay nhầm; [`ProposalMerger`](#proposalmergerjava) đổi kiểu theo schema.

## `Proposal.java`

*Dòng của bảng SQL, 76 dòng, `ai/extract/domain/Proposal.java`.*

Một lần đề xuất đỉnh và cạnh, chờ người duyệt.

- `documentId`: tài liệu được đọc, null nếu văn bản được đưa thẳng vào `content`
- `note`: lời dặn thêm của người gửi cho mô hình
- `total`: số đoạn phải đọc
- `done`: số đoạn đã đọc xong
- `message`: điều người duyệt cần biết, ví dụ vì sao dừng giữa chừng

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 16
@Table
public record Proposal(
        @Id Long id,
        long graphId,
        String name,
        Long documentId,
        String content,
        String note,
        int total,
        int done,
        Status status,
        String message,
        Long taskId,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
```

- **Dòng 16.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `proposal`.
- **Dòng 18.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `Proposal.Status`

Lần đọc văn bản này đang tới đâu.

```java 33
public enum Status {
    /** Mô hình còn đang đọc. Những mục đã có thì duyệt được rồi. */
    READING,
    READY,
    /** Chưa đọc hết thì bị dừng. Làm tiếp được từ chỗ đó. */
    STOPPED
}
```

- **Dòng 38.** `STOPPED`: Dừng vì lỗi hoặc vì có người bấm hủy. Bấm **Đọc tiếp** là chạy từ đoạn `done`.

### `Proposal.with`

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractionService.resume`](#extractionserviceresume), [`ExtractTask.read`](#extracttaskread).*

```java 41
public Proposal with(int done, Status status, String message) {
    return new Proposal(
            id,
            graphId,
            name,
            documentId,
            content,
            note,
            total,
            done,
            status,
            message,
            taskId,
            creator,
            createdAt,
            LocalDateTime.now());
}
```

### `Proposal.with (2)`

*Ai gọi: [`ExtractionService.submit`](#extractionservicesubmit).*

```java 59
public Proposal with(long taskId) {
    return new Proposal(
            id,
            graphId,
            name,
            documentId,
            content,
            note,
            total,
            done,
            status,
            message,
            taskId,
            creator,
            createdAt,
            LocalDateTime.now());
}
```

## `ProposalItem.java`

*Dòng của bảng SQL, 196 dòng, `ai/extract/domain/ProposalItem.java`.*

Một đỉnh hoặc một cạnh được đề xuất.

- `name`: tên của đỉnh; với loại đỉnh do người dùng tự đặt ID thì đây cũng là ID. Cạnh thì để trống
- `properties`: các thuộc tính, dạng JSON. Giá trị sai kiểu vẫn được giữ nguyên để người duyệt thấy mà sửa
- `sourceItem`: mục là đỉnh nguồn, null nếu đây là đỉnh
- `quote`: câu trong văn bản cho thấy điều này
- `problem`: lỗi ở lần ghi gần nhất, null nếu không có
- `elementId`: ID trong đồ thị sau khi đã ghi. Mục còn chờ mà đã có ID này nghĩa là có một lần ghi chưa biết xong hay chưa, xem `reserved`
- `reviewer`: người đã nhận hoặc loại mục này

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- JSON (Jackson): `TypeReference` (nói rõ kiểu có `<…>` khi đọc), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava).

### Khai báo

```java 24
@Table
public record ProposalItem(
        @Id Long id,
        long proposalId,
        Kind kind,
        String label,
        String name,
        String properties,
        Long sourceItem,
        Long targetItem,
        String quote,
        String problem,
        Status status,
        String elementId,
        String reviewer,
        LocalDateTime updatedAt) {
    private static final JsonMapper JSON = JsonMapper.builder().build();
```

- **Dòng 24.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `proposal_item`.
- **Dòng 26.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 31.** `String properties`: Cất nguyên chuỗi JSON. Mỗi loại đỉnh có thuộc tính khác nhau, không thể làm thành cột SQL.
- **Dòng 40.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.

### `ProposalItem.Kind`

```java 42
enum Kind {
    VERTEX,
    EDGE
}
```

### `ProposalItem.Status`

Người dùng đã quyết định thế nào về mục này. Chỉ mục được chấp nhận mới đi vào đồ thị.

```java 48
public enum Status {
    PENDING,
    ACCEPTED,
    REJECTED
}
```

### `ProposalItem.vertex`

*Ai gọi: [`ProposalMerger.create`](#proposalmergercreate).*

```java 54
static ProposalItem vertex(long proposal, String label, String name, Map<String, Object> values, String quote) {
    return new ProposalItem(
            null,
            proposal,
            Kind.VERTEX,
            label,
            name,
            JSON.writeValueAsString(values),
            null,
            null,
            quote,
            null,
            Status.PENDING,
            null,
            null,
            LocalDateTime.now());
}
```

- **Dòng 61.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.

### `ProposalItem.edge`

*Ai gọi: [`ProposalMerger.edge`](#proposalmergeredge).*

```java 72
static ProposalItem edge(
        long proposal, String label, long source, long target, Map<String, Object> values, String quote) {
    return new ProposalItem(
            null,
            proposal,
            Kind.EDGE,
            label,
            "",
            JSON.writeValueAsString(values),
            source,
            target,
            quote,
            null,
            Status.PENDING,
            null,
            null,
            LocalDateTime.now());
}
```

### `ProposalItem.isVertex`

*Ai gọi: [`ExtractTask.reminder`](#extracttaskreminder), [`ProposalReviewService.accept`](#proposalreviewserviceaccept), [`ProposalReviewService.reject`](#proposalreviewservicereject), [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalWriter.reserve`](#proposalwriterreserve), [`ProposalWriter.put`](#proposalwriterput) và 3 chỗ khác. Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 91
public boolean isVertex() {
    return kind == Kind.VERTEX;
}
```

### `ProposalItem.pending`

*Ai gọi: [`ProposalReviewService.entry`](#proposalreviewserviceentry), [`ProposalReviewService.accept`](#proposalreviewserviceaccept), [`ProposalReviewService.reject`](#proposalreviewservicereject), [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalMerger.complete`](#proposalmergercomplete), [`ProposalValidator.end`](#proposalvalidatorend). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 95
public boolean pending() {
    return status == Status.PENDING;
}
```

### `ProposalItem.values`

*Ai gọi: [`ProposalMerger`](#proposalmerger-tạo), [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.remember`](#proposalmergerremember), [`ProposalMerger.complete`](#proposalmergercomplete), [`ProposalValidator.values`](#proposalvalidatorvalues), [`ProposalController.view`](#proposalcontrollerview-2). Kiểm thử gọi thẳng: `ProposalWriterTest`.*

```java 99
public Map<String, Object> values() {
    return JSON.readValue(properties, new TypeReference<LinkedHashMap<String, Object>>() {});
}
```

- **Dòng 100.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `ProposalItem.with`

*Ai gọi: [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.complete`](#proposalmergercomplete).*

```java 103
public ProposalItem with(String name, Map<String, Object> values) {
    return new ProposalItem(
            id,
            proposalId,
            kind,
            label,
            name,
            JSON.writeValueAsString(values),
            sourceItem,
            targetItem,
            quote,
            null,
            status,
            elementId,
            reviewer,
            LocalDateTime.now());
}
```

### `ProposalItem.reserved`

Cấp trước ID cho đỉnh thuộc loại tự sinh ID, và cất lại trước khi ghi đồ thị (Write-Ahead Intent). Đồ thị và SQL không chung giao dịch, nên nếu máy tắt ở giữa thì nhờ ID này mà lần duyệt sau biết đỉnh đã ghi hay chưa.

*Ai gọi: [`ProposalWriter.reserve`](#proposalwriterreserve).*

```java 125
public ProposalItem reserved(String elementId) {
    return new ProposalItem(
            id,
            proposalId,
            kind,
            label,
            name,
            properties,
            sourceItem,
            targetItem,
            quote,
            problem,
            status,
            elementId,
            reviewer,
            updatedAt);
}
```

- **Dòng 140.** `updatedAt`: Giữ nguyên giờ cũ: cấp ID là việc của máy, không phải người dùng vừa sửa.

### `ProposalItem.accepted`

*Ai gọi: [`ProposalWriter.write`](#proposalwriterwrite).*

```java 143
public ProposalItem accepted(String elementId) {
    return new ProposalItem(
            id,
            proposalId,
            kind,
            label,
            name,
            properties,
            sourceItem,
            targetItem,
            quote,
            null,
            Status.ACCEPTED,
            elementId,
            CurrentUser.name(),
            LocalDateTime.now());
}
```

### `ProposalItem.failed`

*Ai gọi: [`ProposalWriter.write`](#proposalwriterwrite).*

```java 161
public ProposalItem failed(String problem) {
    return new ProposalItem(
            id,
            proposalId,
            kind,
            label,
            name,
            properties,
            sourceItem,
            targetItem,
            quote,
            problem,
            status,
            elementId,
            reviewer,
            LocalDateTime.now());
}
```

### `ProposalItem.rejected`

*Ai gọi: [`ProposalReviewService.reject`](#proposalreviewservicereject).*

```java 179
public ProposalItem rejected(boolean reject) {
    return new ProposalItem(
            id,
            proposalId,
            kind,
            label,
            name,
            properties,
            sourceItem,
            targetItem,
            quote,
            problem,
            reject ? Status.REJECTED : Status.PENDING,
            elementId,
            reject ? CurrentUser.name() : null,
            LocalDateTime.now());
}
```

- **Dòng 193.** `reject ? CurrentUser.name() : null`: Khôi phục về chờ duyệt thì cũng quên luôn người đã loại.

## `ProposalMerger.java`

*Lớp, 516 dòng, `ai/extract/domain/ProposalMerger.java`.*

Gom những gì tìm thấy ở từng đoạn thành các mục đề xuất: cùng một đỉnh được nhắc nhiều lần thì chỉ thành một mục.

Mô hình đọc từng đoạn riêng nên đoạn nào nhắc tới An cũng trả về một An. Lớp này gom lại, và chữa những lỗi mô hình nhỏ hay mắc: viết ngược chiều cạnh, quên kê đỉnh, ghi tên vào ô mã, ghi "công ty" thay cho tên công ty.

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng), `TreeMap` (bảng tra luôn sắp theo khóa).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `UnaryOperator` (vào và ra cùng kiểu).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ExtractionResult.Entity`](#extractionresultjava), [`ExtractionResult.Relation`](#extractionresultjava), [`ExtractionResult.Value`](#extractionresultjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 37
public final class ProposalMerger {
```

- **Dòng 63.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 67.** `items`: bảng tra từ khóa ra giá trị.

### `ProposalMerger.Known`

Những gì đồ thị đã có.

- `called`: tên loại đỉnh, rồi tên gọi, rồi mọi đỉnh mang tên đó
- `free`: tên loại đỉnh, rồi những mã còn trống nối tiếp các mã đã có. Không có loại nào không nhận ra được cách đặt mã

```java 45
public record Known(Map<String, Map<String, List<Vertex>>> called, Map<String, List<String>> free) {
    public static final Known NOTHING = new Known(Map.of(), Map.of());
```

### `ProposalMerger.Known.called`

*Ai gọi: [`ProposalMerger.create`](#proposalmergercreate), [`ProposalMerger.recognize`](#proposalmergerrecognize).*

```java 48
private List<Vertex> called(VertexLabel label, String name) {
    return called.getOrDefault(label.name(), Map.of()).getOrDefault(name, List.of());
}
```

### `ProposalMerger (tạo)`

- `old`: những mục đã có của đề xuất này, khi đọc tiếp các đoạn sau

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractTask.read`](#extracttaskread).*

```java 80
public ProposalMerger(
        long proposal, Schema schema, Collection<ProposalItem> old, UnaryOperator<ProposalItem> save) {
    this.proposal = proposal;
    this.schema = schema;
    this.save = save;
    old.forEach(item -> {
        items.put(item.id(), item);
        if (item.isVertex()) {
            remember(item, item.name());
        } else {
            known.put(edgeKey(item.label(), item.sourceItem(), item.targetItem(), item.values()), item.id());
        }
    });
}
```

### `ProposalMerger.full`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd).*

```java 95
boolean full() {
    return items.size() >= MOST;
}
```

### `ProposalMerger.items`

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractTask.read`](#extracttaskread), [`ExtractTask.full`](#extracttaskfull), [`ExtractTask.reminder`](#extracttaskreminder).*

```java 99
public Collection<ProposalItem> items() {
    return items.values();
}
```

### `ProposalMerger.notes`

Những thứ đã bỏ qua hoặc tự đặt, viết cho người duyệt đọc. Rỗng nếu không có gì đáng nói.

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractTask.message`](#extracttaskmessage).*

```java 104
public Optional<String> notes() {
    List<String> notes = new ArrayList<>();
    if (!numbered.isEmpty()) {
        notes.add("Văn bản không nói mã nên máy đặt mã mới nối tiếp các mã đã có, bấm Sửa nếu muốn đổi: "
                + numbered.entrySet().stream()
                        .limit(SHOWN)
                        .map(entry -> items.get(entry.getKey()).name() + " (" + entry.getValue() + ")")
                        .collect(Collectors.joining(", ")));
    }
    if (!skipped.isEmpty()) {
        notes.add("Bỏ qua vì cấu trúc đồ thị không có: "
                + skipped.entrySet().stream()
                        .limit(SHOWN)
                        .map(entry ->
                                entry.getKey() + (entry.getValue() > 1 ? " (" + entry.getValue() + " lần)" : ""))
                        .collect(Collectors.joining(", ")));
    }
    if (!vague.isEmpty()) {
        notes.add("Để trống vì văn bản không nói đủ ngày tháng năm: "
                + vague.stream().limit(SHOWN).collect(Collectors.joining(", ")));
    }
    if (!unclear.isEmpty()) {
        notes.add("Bỏ qua vì không rõ nối ai với ai: "
                + unclear.stream().limit(SHOWN).collect(Collectors.joining(", ")));
    }
    return notes.isEmpty() ? Optional.empty() : Optional.of(String.join(". ", notes));
}
```

- **Dòng 108.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 109.** `limit(SHOWN)`: Nhiều nhất 20 thứ mỗi loại, để người duyệt còn đọc.
- **Dòng 129.** `empty` của `Optional`: "không có gì", thay cho null. `of` của `Optional`: gói một giá trị chắc chắn có.

### `ProposalMerger.names`

Mọi cái tên được nhắc tới, viết đúng như lúc hỏi `Known`.

*Ai gọi: [`ExistingVertexFinder.in`](#existingvertexfinderin).*

```java 133
public static Set<String> names(Collection<ExtractionResult> found) {
    return found.stream()
            .flatMap(part -> Stream.concat(
                    list(part.entities()).stream().map(Entity::name),
                    list(part.relations()).stream()
                            .flatMap(relation -> Stream.of(relation.from(), relation.to())
                                    .filter(Objects::nonNull))))
            .filter(name -> !blank(name))
            .map(ProposalMerger::tidy)
            .collect(Collectors.toCollection(LinkedHashSet::new));
}
```

- **Dòng 135.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 138.** Lấy cả tên chỉ xuất hiện ở đầu cạnh.
- **Dòng 139.** `nonNull` của `Objects`: khác null.

### `ProposalMerger.add`

*Ai gọi: [`ExtractionService.propose`](#extractionservicepropose), [`ExtractTask.read`](#extracttaskread).*

```java 145
public void add(ExtractionResult found, Known graph) {
    // Tên mà mô hình dùng trong riêng đoạn này → mục tương ứng. Tên này có thể khác với khóa chính.
    Map<String, Long> here = new HashMap<>();
    for (Entity entity : list(found.entities())) {
        if (blank(entity.name()) || full()) {
            continue;
        }
        Optional<VertexLabel> label = same(schema.vertexLabels(), VertexLabel::name, entity.label());
        if (label.isEmpty()) {
            skip("loại đỉnh", entity.label());
        } else if (!isLabel(label.get().name(), entity.name())) {
            here.put(
                    nameKey(label.get().name(), entity.name()),
                    vertex(
                            label.get(),
                            entity.name(),
                            values(label.get(), entity.name(), entity.values()),
                            entity.quote(),
                            graph));
        }
    }
    for (Relation relation : list(found.relations())) {
        if (blank(relation.from()) || blank(relation.to()) || full()) {
            continue;
        }
        Optional<EdgeLabel> label = same(
                schema.edgeLabels().stream()
                        .filter(edge -> edge.edgelabelType() != EdgeLabel.Type.PARENT)
                        .toList(),
                EdgeLabel::name,
                relation.label());
        if (label.isEmpty()) {
            skip("loại cạnh", relation.label());
        } else {
            edge(label.get(), relation, here, graph);
        }
    }
}
```

- **Dòng 147.** `Map<String, Long> here = new HashMap<>();`: Tên dùng trong riêng đoạn này. "Giám đốc" ở đoạn 1 và đoạn 9 có thể là hai người.
- **Dòng 150.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 152.** [`ProposalMerger.same`](#proposalmergersame): Đúng từng chữ thì lấy; không thì chấp nhận khác hoa thường, dấu, và dấu gạch dưới, miễn là chỉ có một cái giống. [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 153.** `if (label.isEmpty()) {`: Loại không có trong schema thì ghi sổ để báo lại, không tự thêm loại mới.
- **Dòng 171.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `ProposalMerger.vertex`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.edge`](#proposalmergeredge).*

```java 184
private long vertex(VertexLabel label, String rawName, Map<String, Object> values, String quote, Known graph) {
    String name = tidy(rawName);
    if (label.nameField().isPresent()) {
        recognize(label, name, values, graph);
    }
    // Loại đỉnh chỉ có một khóa là chữ thì tên chính là khóa đó, mô hình hay quên ghi lại lần nữa.
    else if (label.idStrategy() == IdStrategy.PRIMARY_KEY
            && label.primaryKeys().size() == 1) {
        String key = label.primaryKeys().getFirst();
        if (label.property(key)
                .filter(property -> property.single() && property.dataType() == DataType.TEXT)
                .isPresent()) {
            values.putIfAbsent(key, name);
        }
    }
    Long same = known.get(identity(label, name, values));
    if (same == null) {
        // Cùng tên mà một bên chưa rõ khóa chính thì coi là một. Cả hai cùng rõ mà khác nhau thì đúng là hai người
        // trùng tên.
        Long namesake = known.get(nameKey(label.name(), name));
        if (namesake != null
                && !(keyed(label, values)
                        && keyed(label, items.get(namesake).values())
                        && !numbered.containsKey(namesake))) {
            same = namesake;
        }
    }
    if (same == null) {
        return create(label, name, values, quote, graph);
    }
    ProposalItem item = items.get(same);
    // Văn bản nói ra mã thật thì mã máy đặt lúc trước phải nhường chỗ.
    if (keyed(label, values) && numbered.remove(same) != null) {
        Map<String, Object> rest = new LinkedHashMap<>(item.values());
        rest.keySet().removeAll(label.primaryKeys());
        item = item.with(item.name(), rest);
    }
    item = complete(item, values);
    remember(item, name);
    return item.id();
}
```

- **Dòng 186.** [`VertexLabel.nameField`](../schema/kieu.md#vertexlabelnamefield): Thuộc tính giữ tên gọi, khi loại đỉnh này phân biệt bằng mã chứ không phải bằng tên: nhân viên có mã NV05 tên là Bảo.
- **Dòng 187.** [`ProposalMerger.recognize`](#proposalmergerrecognize): Đồ thị phân biệt bằng mã còn văn bản thường chỉ gọi tên.
- **Dòng 196.** `values.putIfAbsent(key, name)`: Loại chỉ có một khóa là chữ: tên chính là khóa. `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 199.** `Long same = known.get(identity(label, name, values));`: Tìm theo dấu hiệu chắc nhất trước (đủ khóa chính), rồi mới theo tên.
- **Dòng 205.** [`ProposalMerger.keyed`](#proposalmergerkeyed): Loại đỉnh này đặt ID theo khóa chính, và đã biết mọi khóa.
- **Dòng 216.** `if (keyed(label, values) && numbered.remove(same) != null) {`: Đoạn đầu không nói mã nên máy đặt tạm. Đoạn sau nói mã thật thì mã tạm nhường chỗ.
- **Dòng 221.** [`ProposalMerger.complete`](#proposalmergercomplete): Lần nhắc sau có thêm thuộc tính nào thì bổ sung; thuộc tính đã có thì giữ như lần đầu.

### `ProposalMerger.create`

*Ai gọi: [`ProposalMerger.vertex`](#proposalmergervertex).*

```java 226
private long create(VertexLabel label, String name, Map<String, Object> values, String quote, Known graph) {
    // Trùng tên với người đã có thì có thể chính là người đó, nên không đặt mã mới mà để người duyệt nói rõ.
    String code = label.nameField().isEmpty()
                    || keyed(label, values)
                    || !graph.called(label, name).isEmpty()
            ? null
            : graph.free.getOrDefault(label.name(), List.of()).stream()
                    .filter(free -> !numbered.containsValue(free))
                    .findFirst()
                    .orElse(null);
    if (code != null) {
        values.put(label.primaryKeys().getFirst(), code);
    }
    ProposalItem item =
            put(ProposalItem.vertex(proposal, label.name(), title(label, name, values), values, quote(quote)));
    if (code != null) {
        numbered.put(item.id(), code);
    }
    remember(item, name);
    return item.id();
}
```

- **Dòng 230.** `|| !graph.called(label, name).isEmpty()`: Trong đồ thị đã có vài người tên này. Đặt mã mới là khẳng định "đây là người khác", máy không dám nói vậy.
- **Dòng 240.** [`ProposalMerger.title`](#proposalmergertitle): Tên của mục: tên gọi nếu loại này có, nếu không thì khóa chính khi đã đủ, vì đó là cái sẽ thành ID.

### `ProposalMerger.recognize`

Đồ thị phân biệt bằng mã còn văn bản thường chỉ gọi tên. Có đúng một đỉnh mang tên đó thì lấy mã của nó.

*Ai gọi: [`ProposalMerger.vertex`](#proposalmergervertex).*

```java 249
private static void recognize(VertexLabel label, String name, Map<String, Object> values, Known graph) {
    String field = label.nameField().orElseThrow();
    List<Vertex> known =
            keyed(label, values) && !isName(label, name, values) ? List.of() : graph.called(label, name);
    if (known.size() == 1) {
        Map<String, Object> old = known.getFirst().properties();
        Stream.concat(label.primaryKeys().stream(), Stream.of(field))
                .filter(old::containsKey)
                .forEach(key -> values.put(key, Values.show(old.get(key))));
    } else {
        // Không biết mã thì mô hình hay chép luôn tên vào ô mã.
        if (isName(label, name, values)) {
            label.primaryKeys().forEach(values::remove);
        }
        values.putIfAbsent(field, name);
    }
}
```

- **Dòng 252.** [`ProposalMerger.isName`](#proposalmergerisname): Ô mã chỉ là cái tên được chép lại, chứ văn bản không nói mã là gì.
- **Dòng 253.** `if (known.size() == 1) {`: Đúng một người tên đó thì dùng mã của người đó. Hai người trở lên thì để người duyệt chọn.
- **Dòng 257.** `forEach` của `Stream`: làm một việc với từng phần tử. [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.
- **Dòng 260.** `if (isName(label, name, values)) {`: Mô hình không biết mã nên chép luôn tên vào ô mã. Xóa đi.

### `ProposalMerger.isName`

Ô mã chỉ là cái tên được chép lại, chứ văn bản không nói mã là gì.

*Ai gọi: [`ProposalMerger.recognize`](#proposalmergerrecognize).*

```java 268
private static boolean isName(VertexLabel label, String name, Map<String, Object> values) {
    Object called = values.get(label.nameField().orElseThrow());
    return (called == null || plain(String.valueOf(called)).equals(plain(name)))
            && label.primaryKeys().stream()
                    .map(values::get)
                    .anyMatch(
                            key -> key != null && plain(String.valueOf(key)).equals(plain(name)));
}
```

### `ProposalMerger.edge`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd).*

```java 277
private void edge(EdgeLabel label, Relation found, Map<String, Long> here, Known graph) {
    Optional<String> start = named(label, found.from(), found.quote(), here);
    Optional<String> end = named(label, found.to(), found.quote(), here);
    if (start.isEmpty() || end.isEmpty()) {
        unclear.add("%s («%s»)".formatted(label.name(), found.quote() == null ? "" : tidy(found.quote())));
        return;
    }
    Relation relation = new Relation(found.label(), start.get(), end.get(), found.values(), found.quote());
    Long source = find(label.sourceLabel(), relation.from(), here);
    Long target = find(label.targetLabel(), relation.to(), here);
    if (source == null && target == null) {
        // Mô hình hay viết ngược chiều. Hai đầu khác loại thì nhận ra được.
        Long from = find(label.sourceLabel(), relation.to(), here);
        Long to = find(label.targetLabel(), relation.from(), here);
        if (from != null && to != null) {
            source = from;
            target = to;
        }
    }
    // Nhắc tới một đỉnh mà quên kê ra thì vẫn biết được loại của nó, nhờ loại cạnh.
    if (source == null) {
        source = vertex(
                schema.vertexLabel(label.sourceLabel()),
                relation.from(),
                new LinkedHashMap<>(),
                relation.quote(),
                graph);
    }
    if (target == null) {
        target = vertex(
                schema.vertexLabel(label.targetLabel()),
                relation.to(),
                new LinkedHashMap<>(),
                relation.quote(),
                graph);
    }
    Map<String, Object> values = values(label, relation.from(), relation.values());
    String key = edgeKey(label.name(), source, target, values);
    Long same = known.get(key);
    if (same != null) {
        complete(items.get(same), values);
    } else {
        known.put(
                key,
                put(ProposalItem.edge(proposal, label.name(), source, target, values, quote(relation.quote())))
                        .id());
    }
}
```

- **Dòng 278.** [`ProposalMerger.named`](#proposalmergernamed): Mô hình nhỏ có khi ghi "công ty" thay cho tên công ty.
- **Dòng 287.** `if (source == null && target == null) {`: Cả hai đầu đều không khớp loại: thử đảo chiều. "Đất Lành làm_ở An" thành "An làm_ở Đất Lành".
- **Dòng 297.** `if (source == null) {`: Quên kê đỉnh cũng không sao: loại cạnh `làm_ở` cho biết đầu nguồn là `nguoi`.
- **Dòng 318.** `} else {`: Cạnh trùng thì chỉ bổ sung thuộc tính, không tạo cạnh thứ hai.

### `ProposalMerger.named`

Mô hình nhỏ có khi ghi "công ty" thay cho tên công ty. Câu làm căn cứ nhắc tới đúng một công ty đã kê ra thì chính là nó.

*Ai gọi: [`ProposalMerger.edge`](#proposalmergeredge).*

```java 330
private Optional<String> named(EdgeLabel edge, String name, String quote, Map<String, Long> here) {
    Optional<String> label = Stream.of(edge.sourceLabel(), edge.targetLabel())
            .filter(end -> isLabel(end, name))
            .findFirst();
    if (label.isEmpty()) {
        return Optional.of(name);
    }
    String said = quote == null ? "" : plain(quote);
    List<String> meant = here.values().stream()
            .distinct()
            .map(items::get)
            .filter(item -> item.label().equals(label.get()) && said.contains(plain(item.name())))
            .map(ProposalItem::name)
            .toList();
    return meant.size() == 1 ? Optional.of(meant.getFirst()) : Optional.empty();
}
```

- **Dòng 344.** Câu làm căn cứ nhắc tới đúng một công ty thì chắc chắn. Hai công ty thì bỏ cạnh và ghi vào sổ `unclear`.

### `ProposalMerger.isLabel`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.named`](#proposalmergernamed).*

```java 347
private static boolean isLabel(String label, String name) {
    return loose(label).equals(loose(name));
}
```

### `ProposalMerger.find`

*Ai gọi: [`ProposalMerger.edge`](#proposalmergeredge).*

```java 351
private Long find(String label, String name, Map<String, Long> here) {
    Long id = here.get(nameKey(label, name));
    return id != null ? id : known.get(nameKey(label, name));
}
```

### `ProposalMerger.put`

*Ai gọi: [`ProposalMerger.create`](#proposalmergercreate), [`ProposalMerger.edge`](#proposalmergeredge), [`ProposalMerger.complete`](#proposalmergercomplete).*

```java 356
private ProposalItem put(ProposalItem item) {
    ProposalItem saved = save.apply(item);
    items.put(saved.id(), saved);
    return saved;
}
```

### `ProposalMerger.remember`

*Ai gọi: [`ProposalMerger`](#proposalmerger-tạo), [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.create`](#proposalmergercreate).*

```java 362
private void remember(ProposalItem item, String name) {
    VertexLabel label =
            same(schema.vertexLabels(), VertexLabel::name, item.label()).orElse(null);
    if (label != null) {
        known.putIfAbsent(identity(label, item.name(), item.values()), item.id());
    }
    known.putIfAbsent(nameKey(item.label(), name), item.id());
    known.putIfAbsent(nameKey(item.label(), item.name()), item.id());
}
```

- **Dòng 368.** `known.putIfAbsent(nameKey(item.label(), name), item.id());`: Nhớ cả tên vừa dùng lẫn tên chính thức. Ai tới trước giữ chỗ.

### `ProposalMerger.complete`

Lần nhắc sau có thêm thuộc tính nào thì bổ sung; thuộc tính đã có thì giữ như lần đầu. Mục đã duyệt thì để yên.

*Ai gọi: [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.edge`](#proposalmergeredge).*

```java 375
private ProposalItem complete(ProposalItem old, Map<String, Object> values) {
    Map<String, Object> all = old.values();
    int before = all.size();
    values.forEach(all::putIfAbsent);
    if (!old.pending() || all.size() == before) {
        return old;
    }
    return put(old.with(old.isVertex() ? title(schema.vertexLabel(old.label()), old.name(), all) : "", all));
}
```

- **Dòng 378.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 379.** `if (!old.pending() || all.size() == before) {`: Mục đã duyệt thì không sửa sau lưng người duyệt.

### `ProposalMerger.values`

- `owner`: tên của đỉnh, hoặc của đỉnh nguồn, để nói cho người duyệt biết

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.edge`](#proposalmergeredge).*

```java 386
private Map<String, Object> values(Label label, String owner, List<Value> found) {
    Map<String, Object> values = new LinkedHashMap<>();
    for (Value value : list(found)) {
        if (blank(value.name()) || blank(value.value())) {
            continue;
        }
        Optional<Property> property = same(label.properties(), Property::name, value.name());
        if (property.isEmpty()) {
            skip("thuộc tính", value.name());
            continue;
        }
        String text = value.value().strip();
        if (property.get().nullable()
                && property.get().dataType() == DataType.DATE
                && VAGUE_DATE.matcher(text).matches()) {
            vague.add("%s của %s (%s)".formatted(property.get().name(), tidy(owner), text));
            continue;
        }
        Object shown = shown(property.get(), text);
        if (shown != null) {
            values.putIfAbsent(property.get().name(), shown);
        }
    }
    return values;
}
```

- **Dòng 401.** `vague.add(`: Văn bản nói "tháng 6 năm 2027". Điền bừa ngày 01 là bịa ra dữ liệu, nên để trống và nói lại.
- **Dòng 404.** [`ProposalMerger.shown`](#proposalmergershown): Giá trị viết đúng kiểu của thuộc tính.

### `ProposalMerger.shown`

Giá trị viết đúng kiểu của thuộc tính. Sai kiểu thì giữ nguyên chữ đã viết, người duyệt sẽ thấy và sửa.

*Ai gọi: [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalMerger.values`](#proposalmergervalues).*

```java 413
public static Object shown(Property property, Object raw) {
    try {
        return Values.show(Values.parse(property, raw));
    } catch (DomainException e) {
        return raw;
    }
}
```

- **Dòng 415.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.

### `ProposalMerger.skip`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.values`](#proposalmergervalues).*

```java 421
private void skip(String what, String name) {
    String shown = name == null ? "?" : tidy(name);
    skipped.merge(
            what + " '" + (shown.length() > 60 ? shown.substring(0, 60) + "…" : shown) + "'", 1, Integer::sum);
}
```

- **Dòng 423.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.

### `ProposalMerger.keyed`

Loại đỉnh này đặt ID theo khóa chính, và đã biết mọi khóa.

*Ai gọi: [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.create`](#proposalmergercreate), [`ProposalMerger.recognize`](#proposalmergerrecognize), [`ProposalMerger.title`](#proposalmergertitle), [`ProposalMerger.identity`](#proposalmergeridentity).*

```java 428
private static boolean keyed(VertexLabel label, Map<String, Object> values) {
    return label.idStrategy() == IdStrategy.PRIMARY_KEY && values.keySet().containsAll(label.primaryKeys());
}
```

### `ProposalMerger.title`

Tên của mục: tên gọi nếu loại này có, nếu không thì khóa chính khi đã đủ, vì đó là cái sẽ thành ID.

*Ai gọi: [`ProposalReviewService.edit`](#proposalreviewserviceedit), [`ProposalMerger.create`](#proposalmergercreate), [`ProposalMerger.complete`](#proposalmergercomplete).*

```java 433
public static String title(VertexLabel label, String name, Map<String, Object> values) {
    Optional<Object> called = label.nameField().map(values::get);
    if (called.isPresent()) {
        return tidy(String.valueOf(called.get()));
    }
    return tidy(
            keyed(label, values)
                    ? label.primaryKeys().stream()
                            .map(key -> String.valueOf(values.get(key)))
                            .collect(Collectors.joining(", "))
                    : name);
}
```

### `ProposalMerger.identity`

*Ai gọi: [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.remember`](#proposalmergerremember).*

```java 446
private static String identity(VertexLabel label, String name, Map<String, Object> values) {
    return "id " + label.name() + "\u0001"
            + (keyed(label, values)
                    ? label.primaryKeys().stream()
                            .map(key -> plain(String.valueOf(values.get(key))))
                            .collect(Collectors.joining("\u0001"))
                    : "? " + plain(name));
}
```

- **Dòng 447.** `"\u0001"`: Ký tự điều khiển số 1, không ai gõ được. Ngăn các phần để `a|bc` và `ab|c` không thành một.

### `ProposalMerger.nameKey`

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.find`](#proposalmergerfind), [`ProposalMerger.remember`](#proposalmergerremember).*

```java 455
private static String nameKey(String label, String name) {
    return "name " + label + "\u0001" + plain(name);
}
```

### `ProposalMerger.edgeKey`

*Ai gọi: [`ProposalMerger`](#proposalmerger-tạo), [`ProposalMerger.edge`](#proposalmergeredge).*

```java 459
private String edgeKey(String labelName, long source, long target, Map<String, Object> values) {
    Optional<EdgeLabel> label = same(schema.edgeLabels(), EdgeLabel::name, labelName);
    List<String> sort = label.map(EdgeLabel::sortKeys).orElse(List.of()).stream()
            .map(key -> String.valueOf(values.get(key)))
            .toList();
    return "edge " + labelName + "\u0001" + source + "\u0001" + target + "\u0001" + String.join("\u0001", sort);
}
```

### `ProposalMerger.same`

Đúng từng chữ thì lấy; không thì chấp nhận khác hoa thường, dấu, và dấu gạch dưới, miễn là chỉ có một cái giống.

*Ai gọi: [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.remember`](#proposalmergerremember), [`ProposalMerger.values`](#proposalmergervalues), [`ProposalMerger.edgeKey`](#proposalmergeredgekey).*

```java 470
private static <T> Optional<T> same(List<T> all, Function<T, String> name, String wanted) {
    if (blank(wanted)) {
        return Optional.empty();
    }
    Optional<T> exact =
            all.stream().filter(item -> name.apply(item).equals(wanted)).findFirst();
    if (exact.isPresent()) {
        return exact;
    }
    String loose = loose(wanted);
    List<T> close = all.stream()
            .filter(item -> loose(name.apply(item)).equals(loose))
            .toList();
    return close.size() == 1 ? Optional.of(close.getFirst()) : Optional.empty();
}
```

- **Dòng 483.** Hai tên cùng gần giống thì không đoán.

### `ProposalMerger.loose`

*Ai gọi: [`ProposalMerger.isLabel`](#proposalmergerislabel), [`ProposalMerger.same`](#proposalmergersame).*

```java 486
private static String loose(String text) {
    return String.join("", new ArrayList<>(WordTokenizer.of(text.replace('_', ' '))));
}
```

### `ProposalMerger.plain`

*Ai gọi: [`ProposalMerger.isName`](#proposalmergerisname), [`ProposalMerger.named`](#proposalmergernamed), [`ProposalMerger.identity`](#proposalmergeridentity), [`ProposalMerger.nameKey`](#proposalmergernamekey).*

```java 490
private static String plain(String text) {
    return tidy(text).toLowerCase(Locale.ROOT);
}
```

### `ProposalMerger.tidy`

*Ai gọi: [`ProposalMerger.names`](#proposalmergernames), [`ProposalMerger.vertex`](#proposalmergervertex), [`ProposalMerger.edge`](#proposalmergeredge), [`ProposalMerger.values`](#proposalmergervalues), [`ProposalMerger.skip`](#proposalmergerskip), [`ProposalMerger.title`](#proposalmergertitle) và 1 chỗ khác.*

```java 494
private static String tidy(String text) {
    String tidy = Normalizer.normalize(text, Normalizer.Form.NFC)
            .replaceAll("\\s+", " ")
            .strip();
    return tidy.length() <= LONGEST_NAME ? tidy : tidy.substring(0, LONGEST_NAME);
}
```

- **Dòng 495.** `normalize` của `Normalizer`: tách chữ có dấu thành chữ và dấu riêng, để bỏ dấu.
- **Dòng 496.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.

### `ProposalMerger.quote`

*Ai gọi: [`ProposalMerger.create`](#proposalmergercreate), [`ProposalMerger.edge`](#proposalmergeredge).*

```java 501
private static String quote(String quote) {
    if (blank(quote)) {
        return null;
    }
    String text = quote.strip();
    return text.length() <= LONGEST_QUOTE ? text : text.substring(0, LONGEST_QUOTE) + "…";
}
```

### `ProposalMerger.blank`

*Ai gọi: [`ProposalMerger.names`](#proposalmergernames), [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.values`](#proposalmergervalues), [`ProposalMerger.same`](#proposalmergersame), [`ProposalMerger.quote`](#proposalmergerquote).*

```java 509
private static boolean blank(String text) {
    return text == null || text.isBlank();
}
```

### `ProposalMerger.list`

*Ai gọi: [`ProposalMerger.names`](#proposalmergernames), [`ProposalMerger.add`](#proposalmergeradd), [`ProposalMerger.values`](#proposalmergervalues).*

```java 513
private static <T> List<T> list(List<T> items) {
    return items == null ? List.of() : items;
}
```

### `ProposalMerger.MOST`

```java 54
public static final int MOST = 2_000;
```

### `ProposalMerger.SHOWN`

```java 56
private static final int SHOWN = 20;
```

### `ProposalMerger.VAGUE_DATE`

```java 58
private static final Pattern VAGUE_DATE = Pattern.compile("\\d{4}(-\\d{1,2})?");
```

- **Dòng 58.** `Pattern.compile("\\d{4}(-\\d{1,2})?")`: "2027" hoặc "2027-06": thiếu ngày hoặc cả tháng.

### `ProposalMerger.LONGEST_NAME`

```java 59
private static final int LONGEST_NAME = 500;
```

### `ProposalMerger.LONGEST_QUOTE`

```java 60
private static final int LONGEST_QUOTE = 500;
```

### `ProposalMerger.proposal`

```java 62
private final long proposal;
```

### `ProposalMerger.schema`

```java 63
private final Schema schema;
```

### `ProposalMerger.save`

```java 65
private final UnaryOperator<ProposalItem> save;
```

### `ProposalMerger.items`

```java 67
private final Map<Long, ProposalItem> items = new LinkedHashMap<>();
```

### `ProposalMerger.known`

```java 69
private final Map<String, Long> known = new HashMap<>();
```

- **Dòng 69.** `private final Map<String, Long> known = new HashMap<>();`: Mỗi mục có nhiều dấu hiệu nhận ra: theo mã, theo tên. Nhiều dấu hiệu cùng trỏ tới một số hiệu.

### `ProposalMerger.skipped`

```java 71
private final Map<String, Integer> skipped = new TreeMap<>();
```

### `ProposalMerger.vague`

```java 73
private final Set<String> vague = new LinkedHashSet<>();
```

### `ProposalMerger.unclear`

```java 75
private final Set<String> unclear = new LinkedHashSet<>();
```

### `ProposalMerger.numbered`

```java 77
private final Map<Long, String> numbered = new LinkedHashMap<>();
```

## `ProposalValidator.java`

*Lớp, 195 dòng, `ai/extract/domain/ProposalValidator.java`.*

So từng mục đề xuất với schema và dữ liệu lúc này: ghi được chưa, và đã có sẵn trong đồ thị chưa. Dùng cả khi cho người duyệt xem lẫn khi ghi, nên hai chỗ không bao giờ nói khác nhau.

Dùng ở hai nơi: lúc hiện danh sách cho người duyệt, và lúc ghi thật. Cùng một lớp nên không có chuyện "màn hình báo được mà bấm Nhận thì lỗi" chỉ vì hai chỗ kiểm khác nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Element`](../graphdata/kieu.md#elementjava), [`Ids`](../graphdata/kieu.md#idsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Values`](../schema/kieu.md#valuesjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 33
public final class ProposalValidator {
```

- **Dòng 42.** `view`: [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava). Đọc một đồ thị.
- **Dòng 43.** `access`: [`Access`](../auth/hop-dong.md#accessjava). Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có.
- **Dòng 44.** `items`: bảng tra từ khóa ra giá trị.

### `ProposalValidator.Result`

- `id`: ID trong đồ thị; null nếu chưa biết, vì đỉnh loại này tới lúc ghi mới được cấp ID
- `values`: thuộc tính đã đúng kiểu
- `existing`: đỉnh hoặc cạnh đã có mang ID này, null nếu chưa có
- `problem`: vì sao chưa ghi được, null nếu ghi được

```java 40
public record Result(Object id, Map<String, Object> values, Element existing, String problem) {}
```

### `ProposalValidator.of`

*Ai gọi: [`ProposalReviewService.entry`](#proposalreviewserviceentry), [`ProposalReviewService.accept`](#proposalreviewserviceaccept), [`ProposalWriter.write`](#proposalwriterwrite-2), [`ProposalValidator.end`](#proposalvalidatorend).*

```java 54
public Result of(ProposalItem item) {
    Result old = known.get(item.id());
    if (old != null) {
        return old;
    }
    Result result;
    try {
        result = item.isVertex() ? vertex(item) : edge(item);
    } catch (DomainException e) {
        result = new Result(null, Map.of(), null, e.getMessage());
    }
    known.put(item.id(), result);
    return result;
}
```

- **Dòng 65.** `known.put(item.id(), result);`: Một đỉnh có 50 cạnh thì được hỏi 51 lần. Nhớ lại thì chỉ đọc đồ thị một lần.

### `ProposalValidator.vertex`

*Ai gọi: [`ProposalValidator.of`](#proposalvalidatorof).*

```java 69
private Result vertex(ProposalItem item) {
    VertexLabel label = view.schema().vertexLabel(item.label());
    if (item.status() == ProposalItem.Status.ACCEPTED) {
        Object id = Ids.parse(label, item.elementId());
        return new Result(id, Map.of(), view.vertex(id), null);
    }
    check(access.vertex(Action.WRITE, label.name()), "Bạn không có quyền ghi loại '%s'", label.name());
    Map<String, Object> values = values(label, item);
    Object id = switch (label.idStrategy()) {
        case AUTOMATIC -> item.elementId() == null ? null : Ids.parse(label, item.elementId());
        case PRIMARY_KEY -> {
            List<String> missing = label.primaryKeys().stream()
                    .filter(key -> !values.containsKey(key))
                    .toList();
            if (!missing.isEmpty() && label.nameField().map(values::get).isPresent()) {
                throw bad(
                        "Đồ thị chưa có '%s', hoặc có nhiều hơn một. Bấm Sửa rồi điền %s để nói rõ là ai",
                        item.name(), String.join(", ", missing));
            }
            check(missing.isEmpty(), "Còn thiếu: %s", String.join(", ", missing));
            yield Ids.primary(label, values);
        }
        case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> Ids.parse(label, item.name());
    };
    Vertex existing = id == null ? null : view.vertex(id);
    if (existing != null && !existing.label().equals(label.name())) {
        throw bad("ID '%s' đã thuộc về một đỉnh loại '%s'", id, existing.label());
    }
    if (existing != null) {
        label.nameField()
                .ifPresent(field ->
                        checkSame(values.get(field), existing.properties().get(field)));
    }
    checkComplete(label, values, existing);
    return new Result(id, values, existing, null);
}
```

- **Dòng 70.** [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 72.** [`Ids.parse`](../graphdata/kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.
- **Dòng 73.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null.
- **Dòng 75.** `check(access.vertex(Action.WRITE, label.name()),`: Quyền của **người duyệt**, không phải của người gửi.
- **Dòng 76.** [`ProposalValidator.values`](#proposalvalidatorvalues): Mọi chỗ sai được báo cùng lúc, để người duyệt sửa một lần là xong.
- **Dòng 77.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 78.** Đã được cấp ID từ một lần ghi dở thì dùng lại ID đó.
- **Dòng 83.** [`VertexLabel.nameField`](../schema/kieu.md#vertexlabelnamefield): Thuộc tính giữ tên gọi, khi loại đỉnh này phân biệt bằng mã chứ không phải bằng tên: nhân viên có mã NV05 tên là Bảo.
- **Dòng 89.** [`Ids.primary`](../graphdata/kieu.md#idsprimary): ID của đỉnh đặt theo khóa chính, ví dụ `1:An`. `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 100.** `existing.properties().get(field)`: So tên trong đồ thị với tên trong văn bản, phòng khi trùng mã.
- **Dòng 102.** [`ProposalValidator.checkComplete`](#proposalvalidatorcheckcomplete): Đỉnh hoặc cạnh đã có sẵn thì những thuộc tính bắt buộc cũng đã có, không cần văn bản nói lại.

### `ProposalValidator.checkSame`

Mã có rồi mà tên khác hẳn thì là người khác. Ghi vào sẽ trộn hai người làm một.

*Ai gọi: [`ProposalValidator.vertex`](#proposalvalidatorvertex).*

```java 107
private static void checkSame(Object name, Object known) {
    if (name == null || known == null) {
        return;
    }
    Set<String> here = WordTokenizer.of(String.valueOf(name));
    Set<String> there = WordTokenizer.of(String.valueOf(known));
    check(
            here.containsAll(there) || there.containsAll(here),
            "Mã này trong đồ thị là của '%s', không phải '%s'. Bấm Sửa rồi điền mã khác",
            known,
            name);
}
```

- **Dòng 114.** `here.containsAll(there) || there.containsAll(here)`: "Văn An" và "Nguyễn Văn An" là một. "Nguyễn Văn An" và "Trần Thị Bình" thì không.

### `ProposalValidator.edge`

*Ai gọi: [`ProposalValidator.of`](#proposalvalidatorof).*

```java 120
private Result edge(ProposalItem item) {
    EdgeLabel label = view.schema().edgeLabel(item.label());
    if (item.status() == ProposalItem.Status.ACCEPTED) {
        return new Result(EdgeId.parse(item.elementId(), view.schema()), Map.of(), null, null);
    }
    check(
            access.edge(Action.WRITE, label.name(), label.parentLabel()),
            "Bạn không có quyền ghi loại '%s'",
            label.name());
    Optional<Object> source = end(item.sourceItem());
    Optional<Object> target = end(item.targetItem());
    Map<String, Object> values = values(label, item);
    List<String> missing = label.sortKeys().stream()
            .filter(key -> !values.containsKey(key))
            .toList();
    check(missing.isEmpty(), "Còn thiếu: %s", String.join(", ", missing));
    EdgeId id = source.isEmpty() || target.isEmpty()
            ? null
            : new EdgeId(
                    source.get(),
                    view.schema().parentOf(label),
                    label.id(),
                    label.sortKeys().stream().map(values::get).toList(),
                    target.get());
    Element existing = id == null ? null : view.edge(id);
    checkComplete(label, values, existing);
    return new Result(id, values, existing, null);
}
```

- **Dòng 123.** [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse): Đọc lại chuỗi do `toString` viết ra.
- **Dòng 129.** [`ProposalValidator.end`](#proposalvalidatorend): ID của đỉnh ở một đầu cạnh, rỗng nếu đỉnh đó chưa được cấp ID.
- **Dòng 136.** `EdgeId id = source.isEmpty() || target.isEmpty()`: Đỉnh đầu chưa có ID thì cạnh chắc chắn chưa có trong đồ thị.
- **Dòng 140.** [`Schema.parentOf`](../schema/kieu.md#schemaparentof): Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha.
- **Dòng 144.** [`GraphReadSession.edge`](../graphdata/hop-dong.md#graphreadsessionjava): Cạnh có ID này, hoặc null.

### `ProposalValidator.end`

ID của đỉnh ở một đầu cạnh, rỗng nếu đỉnh đó chưa được cấp ID.

*Ai gọi: [`ProposalValidator.edge`](#proposalvalidatoredge).*

```java 150
private Optional<Object> end(Long item) {
    ProposalItem end = items.get(item);
    if (end == null) {
        throw bad("Đỉnh ở đầu cạnh không còn trong đề xuất");
    }
    check(end.status() != ProposalItem.Status.REJECTED, "Đỉnh '%s' ở đầu cạnh đã bị loại", end.name());
    Result result = of(end);
    check(result.problem() == null, "Đỉnh '%s' ở đầu cạnh chưa ghi được: %s", end.name(), result.problem());
    check(end.pending() || result.existing() != null, "Đỉnh '%s' ở đầu cạnh không còn trong đồ thị", end.name());
    return Optional.ofNullable(result.id());
}
```

- **Dòng 155.** `end.status() != ProposalItem.Status.REJECTED`: Cạnh không treo vào một đỉnh đã bị loại được.
- **Dòng 159.** `ofNullable` của `Optional`: gói một giá trị có thể là null.

### `ProposalValidator.values`

Mọi chỗ sai được báo cùng lúc, để người duyệt sửa một lần là xong.

*Ai gọi: [`ProposalValidator.vertex`](#proposalvalidatorvertex), [`ProposalValidator.edge`](#proposalvalidatoredge).*

```java 163
private static Map<String, Object> values(Label label, ProposalItem item) {
    Map<String, Object> values = new LinkedHashMap<>();
    List<String> problems = new ArrayList<>();
    item.values().forEach((name, raw) -> {
        Optional<Property> property = label.property(name);
        if (property.isEmpty()) {
            problems.add("loại '%s' không có thuộc tính '%s'".formatted(label.name(), name));
            return;
        }
        try {
            Object value = Values.parse(property.get(), raw);
            if (value != null) {
                values.put(name, value);
            }
        } catch (DomainException e) {
            problems.add(e.getMessage());
        }
    });
    check(problems.isEmpty(), "%s", String.join("; ", problems));
    return values;
}
```

- **Dòng 173.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.
- **Dòng 178.** `problems.add(e.getMessage());`: Gom mọi lỗi rồi mới báo, để người duyệt khỏi sửa một lỗi lại hiện ra lỗi khác.

### `ProposalValidator.checkComplete`

Đỉnh hoặc cạnh đã có sẵn thì những thuộc tính bắt buộc cũng đã có, không cần văn bản nói lại.

*Ai gọi: [`ProposalValidator.vertex`](#proposalvalidatorvertex), [`ProposalValidator.edge`](#proposalvalidatoredge).*

```java 186
private static void checkComplete(Label label, Map<String, Object> values, Element existing) {
    String missing = label.properties().stream()
            .filter(property -> !property.nullable()
                    && !values.containsKey(property.name())
                    && (existing == null || !existing.properties().containsKey(property.name())))
            .map(Property::name)
            .collect(Collectors.joining(", "));
    check(missing.isEmpty(), "Còn thiếu: %s", missing);
}
```

- **Dòng 190.** Đỉnh đã có trong đồ thị thì thuộc tính bắt buộc của nó cũng đã có.

### `ProposalValidator.view`

```java 42
private final GraphReadSession view;
```

### `ProposalValidator.access`

```java 43
private final Access access;
```

### `ProposalValidator.items`

```java 44
private final Map<Long, ProposalItem> items;
```

### `ProposalValidator.known`

```java 45
private final Map<Long, Result> known = new HashMap<>();
```

### `ProposalValidator.ProposalValidator`

```java 48
public ProposalValidator(GraphReadSession view, Access access, Map<Long, ProposalItem> items) {
    this.view = view;
    this.access = access;
    this.items = items;
}
```

## `SuggestedSchema.java`

*Record, 22 dòng, `ai/extract/domain/SuggestedSchema.java`.*

Mẫu để mô hình điền khi đọc văn bản và gợi ý cấu trúc đồ thị. Thứ tự các ô là có chủ ý: biết có những loại đỉnh nào rồi mới nối được chúng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 10
@JsonPropertyOrder({"vertices", "edges"})
public record SuggestedSchema(List<Kind> vertices, List<Link> edges) {
```

- **Dòng 10.** `@JsonPropertyOrder({"vertices", "edges"})`: Mô hình viết từ trên xuống. Kê loại đỉnh trước thì tới loại cạnh nó biết có gì để nối. [`@JsonPropertyOrder`](../annotation.md#jsonpropertyorder) Ghi theo thứ tự value = `vertices`, `edges`.

### `SuggestedSchema.Kind`

Một loại đỉnh, `key` là thuộc tính để nhận ra từng đỉnh.

```java 13
@JsonPropertyOrder({"name", "key", "fields"})
public record Kind(String name, String key, List<Field> fields) {}
```

- **Dòng 13.** [`@JsonPropertyOrder`](../annotation.md#jsonpropertyorder) Ghi theo thứ tự value = `name`, `key`, `fields`.

### `SuggestedSchema.Link`

Một loại cạnh.

```java 17
@JsonPropertyOrder({"name", "from", "to", "fields"})
public record Link(String name, String from, String to, List<Field> fields) {}
```

- **Dòng 17.** [`@JsonPropertyOrder`](../annotation.md#jsonpropertyorder) Ghi theo thứ tự value = `name`, `from`, `to`, `fields`.

### `SuggestedSchema.Field`

Một thuộc tính.

```java 21
public record Field(String name, String type) {}
```

## `SuggestedSchemaScript.java`

*Lớp, 154 dòng, `ai/extract/domain/SuggestedSchemaScript.java`.*

Viết câu lệnh schema từ những gì mô hình đã điền, bỏ qua những loại đồ thị đã có.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`SuggestedSchema.Field`](#suggestedschemajava), [`SuggestedSchema.Kind`](#suggestedschemajava), [`SuggestedSchema.Link`](#suggestedschemajava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 19
public final class SuggestedSchemaScript {
    private static final Map<String, String> TYPES = Map.of(
            "TEXT", "asText",
            "INT", "asInt",
            "LONG", "asLong",
            "DOUBLE", "asDouble",
            "BOOLEAN", "asBoolean",
            "DATE", "asDate");
```

- **Dòng 20.** `TYPES`: bảng tra từ khóa ra giá trị.
- **Dòng 31.** `knownVertices`: tập hợp không trùng.
- **Dòng 36.** `labels`: danh sách có thứ tự.

### `SuggestedSchemaScript.Added`

Một loại sẽ được thêm. `from` và `to` chỉ có với loại cạnh.

```java 29
public record Added(String name, String from, String to, List<String> properties) {}
```

### `SuggestedSchemaScript (tạo)`

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest).*

```java 40
public SuggestedSchemaScript(SuggestedSchema suggested, Schema schema) {
    this.knownVertices =
            schema.vertexLabels().stream().map(Label::name).collect(Collectors.toCollection(HashSet::new));
    this.knownEdges = schema.edgeLabels().stream().map(Label::name).collect(Collectors.toCollection(HashSet::new));
    orEmpty(suggested.vertices()).forEach(this::addVertexLabel);
    orEmpty(suggested.edges()).forEach(this::addEdgeLabel);
}
```

- **Dòng 42.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 43.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `SuggestedSchemaScript.text`

Rỗng nếu không có loại nào mới.

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest), [`SchemaSuggester.problemOf`](#schemasuggesterproblemof).*

```java 49
public String text() {
    if (labels.isEmpty()) {
        return "";
    }
    return properties.entrySet().stream()
                    .map(entry -> "schema.propertyKey(" + quote(entry.getKey()) + ")." + entry.getValue()
                            + "().ifNotExist().create();")
                    .collect(Collectors.joining("\n"))
            + "\n\n" + String.join("\n", labels) + "\n";
}
```

- **Dòng 55.** `+ "().ifNotExist().create();")`: Chạy lại câu lệnh lần nữa cũng không lỗi.

### `SuggestedSchemaScript.vertices`

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest).*

```java 60
public List<Added> vertices() {
    return vertices;
}
```

### `SuggestedSchemaScript.edges`

*Ai gọi: [`SchemaSuggester.suggest`](#schemasuggestersuggest).*

```java 64
public List<Added> edges() {
    return edges;
}
```

### `SuggestedSchemaScript.addVertexLabel`

*Ai gọi: [`SuggestedSchemaScript`](#suggestedschemascript-tạo).*

```java 68
private void addVertexLabel(Kind kind) {
    String name = clean(kind.name());
    if (name.isEmpty() || !knownVertices.add(name)) {
        return;
    }
    String key = clean(kind.key());
    List<String> fields = addProperties(kind.fields());
    if (!key.isEmpty() && !fields.contains(key)) {
        fields.addFirst(key);
        properties.putIfAbsent(key, "asText");
    }
    // Văn bản ít khi nói đủ mọi thuộc tính, nên ngoài khóa ra thì cái nào cũng được để trống.
    List<String> optional =
            fields.stream().filter(field -> !field.equals(key)).toList();
    labels.add("schema.vertexLabel(" + quote(name) + ")"
            + (key.isEmpty() ? ".useAutomaticId()" : "")
            + call("properties", fields)
            + (key.isEmpty() ? "" : call("primaryKeys", List.of(key)))
            + call("nullableKeys", optional)
            + ".ifNotExist().create();");
    vertices.add(new Added(name, null, null, List.copyOf(fields)));
}
```

- **Dòng 69.** [`SuggestedSchemaScript.clean`](#suggestedschemascriptclean): Bỏ những ký tự mà tên trong schema không được có.
- **Dòng 74.** [`SuggestedSchemaScript.addProperties`](#suggestedschemascriptaddproperties): Nhớ kiểu của các thuộc tính này và trả về tên của chúng.
- **Dòng 76.** `fields.addFirst(key);`: Mô hình nói khóa là `mã` mà quên kê `mã` trong danh sách thuộc tính.
- **Dòng 84.** [`SuggestedSchemaScript.call`](#suggestedschemascriptcall): Một lệnh nối thêm vào câu.
- **Dòng 88.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `SuggestedSchemaScript.addEdgeLabel`

*Ai gọi: [`SuggestedSchemaScript`](#suggestedschemascript-tạo).*

```java 91
private void addEdgeLabel(Link link) {
    String name = clean(link.name());
    if (name.isEmpty() || !knownEdges.add(name)) {
        return;
    }
    String from = clean(link.from());
    String to = clean(link.to());
    List<String> fields = addProperties(link.fields());
    labels.add("schema.edgeLabel(" + quote(name) + ")"
            + call("link", List.of(from, to))
            + call("properties", fields)
            + call("nullableKeys", fields)
            + ".ifNotExist().create();");
    edges.add(new Added(name, from, to, List.copyOf(fields)));
}
```

### `SuggestedSchemaScript.addProperties`

Nhớ kiểu của các thuộc tính này và trả về tên của chúng. Một tên chỉ có một kiểu trong cả đồ thị, gặp kiểu khác nhau thì dùng chữ.

*Ai gọi: [`SuggestedSchemaScript.addVertexLabel`](#suggestedschemascriptaddvertexlabel), [`SuggestedSchemaScript.addEdgeLabel`](#suggestedschemascriptaddedgelabel).*

```java 111
private List<String> addProperties(List<Field> fields) {
    List<String> names = new ArrayList<>();
    for (Field field : orEmpty(fields)) {
        String name = clean(field.name());
        if (name.isEmpty() || names.contains(name)) {
            continue;
        }
        names.add(name);
        properties.merge(name, typeOf(field), (old, now) -> old.equals(now) ? old : "asText");
    }
    return names;
}
```

- **Dòng 115.** `if (name.isEmpty() || names.contains(name)) {`: `add` trả về false khi đã có, nên một dòng này bỏ cả loại đã có trong đồ thị lẫn loại mô hình kể hai lần.
- **Dòng 119.** Một nơi nói `ngày` là ngày tháng, nơi khác nói là số. Chọn kiểu chữ vì giá trị nào cũng viết thành chữ được.

### `SuggestedSchemaScript.typeOf`

*Ai gọi: [`SuggestedSchemaScript.addProperties`](#suggestedschemascriptaddproperties).*

```java 124
private static String typeOf(Field field) {
    return Optional.ofNullable(field.type())
            .map(text -> TYPES.get(text.strip().toUpperCase(Locale.ROOT)))
            .orElse("asText");
}
```

### `SuggestedSchemaScript.clean`

Bỏ những ký tự mà tên trong schema không được có.

*Ai gọi: [`SuggestedSchemaScript.addVertexLabel`](#suggestedschemascriptaddvertexlabel), [`SuggestedSchemaScript.addEdgeLabel`](#suggestedschemascriptaddedgelabel), [`SuggestedSchemaScript.addProperties`](#suggestedschemascriptaddproperties).*

```java 131
private static String clean(String name) {
    return name == null
            ? ""
            : name.strip().replaceAll("[\\s/\\\\?#%&;,'\"`~]+", "_").replaceAll("^_+|_+$", "");
}
```

### `SuggestedSchemaScript.call`

Một lệnh nối thêm vào câu. Không có gì để đưa vào thì không viết lệnh đó.

*Ai gọi: [`SuggestedSchemaScript.addVertexLabel`](#suggestedschemascriptaddvertexlabel), [`SuggestedSchemaScript.addEdgeLabel`](#suggestedschemascriptaddedgelabel).*

```java 138
private static String call(String method, List<String> arguments) {
    if (arguments.isEmpty()) {
        return "";
    }
    return arguments.stream()
            .map(SuggestedSchemaScript::quote)
            .collect(Collectors.joining(", ", "." + method + "(", ")"));
}
```

### `SuggestedSchemaScript.quote`

*Ai gọi: [`SuggestedSchemaScript.text`](#suggestedschemascripttext), [`SuggestedSchemaScript.addVertexLabel`](#suggestedschemascriptaddvertexlabel), [`SuggestedSchemaScript.addEdgeLabel`](#suggestedschemascriptaddedgelabel), [`SuggestedSchemaScript.call`](#suggestedschemascriptcall).*

```java 147
private static String quote(String text) {
    return "'" + text + "'";
}
```

### `SuggestedSchemaScript.orEmpty`

*Ai gọi: [`SuggestedSchemaScript`](#suggestedschemascript-tạo), [`SuggestedSchemaScript.addProperties`](#suggestedschemascriptaddproperties).*

```java 151
private static <T> List<T> orEmpty(List<T> items) {
    return items == null ? List.of() : items;
}
```

### `SuggestedSchemaScript.knownVertices`

```java 31
private final Set<String> knownVertices;
```

### `SuggestedSchemaScript.knownEdges`

```java 32
private final Set<String> knownEdges;
```

### `SuggestedSchemaScript.properties`

```java 34
private final Map<String, String> properties = new LinkedHashMap<>();
```

### `SuggestedSchemaScript.labels`

```java 36
private final List<String> labels = new ArrayList<>();
```

### `SuggestedSchemaScript.vertices`

```java 37
private final List<Added> vertices = new ArrayList<>();
```

### `SuggestedSchemaScript.edges`

```java 38
private final List<Added> edges = new ArrayList<>();
```

## `ProposalItemRepository.java`

*Repository, 28 dòng, `ai/extract/persistence/ProposalItemRepository.java`.*

Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt.

Đọc ghi bảng `proposal_item`: từng đỉnh, từng cạnh được đề xuất. `count` đếm theo trạng thái cho cả trang danh sách trong một câu SQL; `forget` xóa tên người duyệt khi tài khoản của họ bị xóa.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`ProposalItem`](#proposalitemjava).

### Khai báo

```java 11
public interface ProposalItemRepository extends ListCrudRepository<ProposalItem, Long> {
```

- **Dòng 11.** `extends`: `ListCrudRepository<ProposalItem, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

### `ProposalItemRepository.Count`

Số mục của một đề xuất theo trạng thái.

```java 13
record Count(long proposalId, ProposalItem.Status status, long items) {}
```

### `ProposalItemRepository.count`

*Ai gọi: [`ProposalService.counts`](#proposalservicecounts).*

```java 17
@Query("""
        select proposal_id, status, count(*) as items
        from proposal_item
        where proposal_id in (:proposals)
        group by proposal_id, status
        """)
List<Count> count(Collection<Long> proposals);
```

- **Dòng 17.** [`@Query`](../annotation.md#query) `:proposals` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 21.** `group by proposal_id, status`: Đếm cho cả trang trong một câu, thay vì mỗi đề xuất một câu.

### `ProposalItemRepository.findByProposalIdOrderById`

```java 15
List<ProposalItem> findByProposalIdOrderById(long proposalId);
```

### `ProposalItemRepository.forget`

```java 25
@Modifying
@Query("update proposal_item set reviewer = '(đã xóa)' where reviewer = :username")
void forget(String username);
```

- **Dòng 25.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 26.** [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

## `ProposalRepository.java`

*Repository, 43 dòng, `ai/extract/persistence/ProposalRepository.java`.*

Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh.

Đọc ghi bảng `proposal`. Danh sách cố ý không lấy văn bản gốc, vì văn bản có thể rất dài mà màn hình danh sách không hiện.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Proposal`](#proposaljava).

### Khai báo

```java 10
public interface ProposalRepository extends ListCrudRepository<Proposal, Long> {
    /** @param creator rỗng là của mọi người */
    @Query("select count(*) from proposal where graph_id = :graphId and (:creator = '' or creator = :creator)")
    long count(long graphId, String creator);
```

- **Dòng 10.** `extends`: `ListCrudRepository<Proposal, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `(:creator = '' or creator = :creator)`: Một câu dùng cho cả hai trường hợp: lọc theo người gửi, hoặc lấy hết. [`@Query`](../annotation.md#query) `:graphId`, `:creator` lấy từ tham số cùng tên.
- **Dòng 13.** `count`. Ai gọi: [`ProposalService.page`](#proposalservicepage).

### `ProposalRepository.page`

Không lấy văn bản gốc, vì nó có thể rất dài mà danh sách không cần.

*Ai gọi: [`ProposalService.page`](#proposalservicepage).*

```java 16
@Query("""
        select id, graph_id, name, document_id, null as content, note, total, done, status, message,
          task_id, creator, created_at, updated_at
        from proposal
        where graph_id = :graphId
          and (:creator = '' or creator = :creator)
        order by id desc limit :size offset :offset
        """)
List<Proposal> page(long graphId, String creator, long size, long offset);
```

- **Dòng 16.** [`@Query`](../annotation.md#query) `:graphId`, `:creator`, `:size`, `:offset` lấy từ tham số cùng tên.
- **Dòng 17.** `null as content`: Văn bản gốc có thể dài một triệu chữ. Danh sách không cần thì đừng chở về.

### `ProposalRepository.stopped`

Tác vụ dừng mà chưa đọc hết.

*Ai gọi: [`ExtractTask.run`](#extracttaskrun), [`ProposalService.onTaskCancelled`](#proposalserviceontaskcancelled).*

```java 27
@Modifying
@Query("""
        update proposal
        set status = 'STOPPED', message = coalesce(:message, message)
        where task_id = :taskId
          and status = 'READING'
        """)
void stopped(long taskId, String message);
```

- **Dòng 27.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 28.** [`@Query`](../annotation.md#query) `:message`, `:taskId` lấy từ tham số cùng tên.
- **Dòng 30.** `coalesce(:message, message)`: Có lời mới thì dùng, không thì giữ lời cũ.

### `ProposalRepository.deleteByGraph`

```java 36
@Modifying
@Query("delete from proposal where graph_id = :graphId")
void deleteByGraph(long graphId);
```

- **Dòng 36.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 37.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.

### `ProposalRepository.forget`

```java 40
@Modifying
@Query("update proposal set creator = '(đã xóa)' where creator = :username")
void forget(String username);
```

- **Dòng 40.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 41.** [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

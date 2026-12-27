# Trả lời câu hỏi

Thuộc module [`ai`](../ai.md).

Trang này có 6 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AnswerController.java`](#answercontrollerjava) | Controller | Hỏi đáp dựa trên đồ thị và tài liệu. |
| [`AnswerService.java`](#answerservicejava) | Service | Hỏi đáp dựa trên đồ thị (GraphRAG): tìm trước những gì liên quan tới câu hỏi rồi mới nhờ mô hình trả lời, để câu trả lời dựa trên dữ liệu thật và chỉ ra được lấy từ đâu. |
| [`GraphSearch.java`](#graphsearchjava) | Bean | Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng. |
| [`SurroundingsCollector.java`](#surroundingscollectorjava) | Lớp | Loang ra từng bước quanh vài đỉnh, gom các cạnh gặp được vào hình. |
| [`AnswerSource.java`](#answersourcejava) | Record | Một nguồn để trả lời câu hỏi. |
| [`GraphText.java`](#graphtextjava) | Lớp | Viết kết quả đọc từ đồ thị thành chữ cho mô hình đọc: ngắn hơn JSON nhiều lần, và gọi đỉnh bằng tên chứ không bằng ID. |

## `AnswerController.java`

*Controller, 79 dòng, `ai/answer/web/AnswerController.java`.*

Hỏi đáp dựa trên đồ thị và tài liệu. Máy chủ không giữ cuộc trò chuyện: bên hỏi gửi lại những lượt trước nếu muốn hỏi tiếp.

Hai địa chỉ cho cùng một việc: chờ tới cuối rồi nhận cả câu (`/answers`), hoặc nhận từng chữ ngay khi mô hình viết ra (`/answers/stream`).

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Spring MVC: `ResponseEntity` (câu trả lời kèm mã và phần đầu), `SseEmitter` (gửi dần từng mẩu về trình duyệt).

**Dùng của dự án:** [`AnswerService`](#answerservicejava), [`AnswerService.About`](#answerservicejava), [`AnswerService.Mode`](#answerservicejava), [`AnswerService.Question`](#answerservicejava), [`AiGateway.Turn`](cai-dat.md#aigatewayjava), [`Allow`](../auth/hop-dong.md#allowjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava), [`EventStream`](../web/http.md#eventstreamjava).

### Khai báo

```java 30
@RestController
@RequestMapping(ApiPaths.GRAPH + "/answers")
class AnswerController {
    private static final Duration LIMIT = Duration.ofMinutes(10);

    private final GraphCatalog graphs;
    private final AnswerService answers;

    AnswerController(GraphCatalog graphs, AnswerService answers) {
        this.graphs = graphs;
        this.answers = answers;
    }
```

- **Dòng 30.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 31.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/answers"`.
- **Dòng 33.** `LIMIT`: một khoảng thời gian. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 35.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 36.** `answers`: [`AnswerService`](#answerservicejava). Hỏi đáp dựa trên đồ thị (GraphRAG): tìm trước những gì liên quan tới câu hỏi rồi mới nhờ mô hình trả lời, để câu trả lời dựa trên dữ liệu thật và chỉ ra được lấy từ đâu.
- **Dòng 38.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 39.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AnswerController.Form`

```java 43
record Form(String question, Mode mode, List<Turn> history, About about) {}
```

- **Dòng 43.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AnswerController.answer`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/answers`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 45
@Audit("Hỏi đáp bằng AI")
@Allow.GraphRunner
@PostMapping
Object answer(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    long start = System.nanoTime();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("answer", answers.answer(question(space, graph, form), (type, content) -> {
        if (type.equals("sources")) {
            view.putAll(content);
        }
    }));
    view.put("duration_ms", Duration.ofNanos(System.nanoTime() - start).toMillis());
    return view;
}
```

- **Dòng 45.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Hỏi đáp bằng AI".
- **Dòng 46.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 47.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 48.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 49.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 51.** [`AnswerService.answer`](#answerserviceanswer): Trả về cả câu trả lời; từng phần của nó đã được đưa cho `listener` trước đó. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 52.** `if (type.equals("sources")) {`: Chỉ quan tâm tới nguồn. Các tin khác (từng chữ, đang làm bước nào) thì bỏ qua, vì cả câu sẽ trả về một lần.
- **Dòng 56.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.

### `AnswerController.stream`

Như trên, nhưng gửi dần: đang làm bước nào, tìm được nguồn nào, rồi câu trả lời hiện ra từng chữ.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/answers/stream`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 61
@Audit("Hỏi đáp bằng AI")
@Allow.GraphRunner
@PostMapping("/stream")
ResponseEntity<SseEmitter> stream(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    Question question = question(space, graph, form);
    return EventStream.open(LIMIT, out -> CurrentUser.carry(() -> sendAnswer(out, question)));
}
```

- **Dòng 61.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Hỏi đáp bằng AI".
- **Dòng 62.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 63.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/stream`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 65.** `Question question = question(space, graph, form);`: Kiểm câu hỏi và quyền **trước khi** mở luồng gửi. Mở rồi thì mã HTTP đã là 200, không báo lỗi 403 được nữa.
- **Dòng 66.** Việc này chạy trên luồng khác. `carry` mang theo người đang đăng nhập, nếu không mọi lần đọc đồ thị sẽ bị từ chối. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AnswerController.sendAnswer`

Chạy ở luồng riêng của lần gửi dần, dưới tên người đã hỏi.

*Ai gọi: [`AnswerController.stream`](#answercontrollerstream).*

```java 70
private String sendAnswer(EventStream out, Question question) {
    String answer = answers.answer(question, out::send);
    out.send("result", Map.of("answer", answer, "duration_ms", out.elapsed()));
    return answer;
}
```

- **Dòng 71.** [`EventStream.send`](../web/http.md#eventstreamsend): Gửi một phần. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 72.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. [`EventStream.elapsed`](../web/http.md#eventstreamelapsed): Số mili giây từ lúc bắt đầu.

### `AnswerController.question`

*Ai gọi: [`AnswerController.answer`](#answercontrolleranswer), [`AnswerController.stream`](#answercontrollerstream).*

```java 76
private Question question(String space, String graph, Form form) {
    return answers.question(graphs.get(space, graph), form.question(), form.mode(), form.history(), form.about());
}
```

## `AnswerService.java`

*Service, 379 dòng, `ai/answer/application/AnswerService.java`.*

Hỏi đáp dựa trên đồ thị (GraphRAG): tìm trước những gì liên quan tới câu hỏi rồi mới nhờ mô hình trả lời, để câu trả lời dựa trên dữ liệu thật và chỉ ra được lấy từ đâu. Mọi thứ đều tìm bằng quyền của người hỏi.

Hỏi thẳng một mô hình "An làm ở đâu?" thì nó bịa, vì nó chưa từng thấy dữ liệu của bạn. Cách chữa: **tìm trước, hỏi sau**.

```text
Câu hỏi: "An làm ở đâu?"
   ├─ viết câu Cypher rồi chạy      ─┐
   ├─ lấy vùng đồ thị quanh "An"     ├─► ghép thành "# Nguồn … # Câu hỏi …" ─► mô hình ─► câu trả lời có dẫn nguồn
   └─ tìm đoạn văn trong tài liệu   ─┘
```

Tên chung của cách này: *Retrieval-Augmented Generation* (RAG). Có thêm đồ thị thì gọi là *GraphRAG*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `Callable` (một việc có trả về kết quả), `ExecutionException` (việc giao cho luồng khác bị lỗi), `ExecutorService` (nơi nhận việc và phân cho các luồng), `Executors` (tạo sẵn các kiểu `ExecutorService`), `Future` (kết quả sẽ có sau).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).

**Dùng của dự án:** [`AnswerSource`](#answersourcejava), [`GraphText`](#graphtextjava), [`QueryWriter`](viet-cau.md#querywriterjava), [`QueryWriter.Written`](viet-cau.md#querywriterjava), [`SchemaText`](viet-cau.md#schematextjava), [`DocumentSearch`](tai-lieu.md#documentsearchjava), [`DocumentSearch.Found`](tai-lieu.md#documentsearchjava), [`DocumentService`](tai-lieu.md#documentservicejava), [`AiOptions`](cai-dat.md#aioptionsjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`Prompt`](cai-dat.md#promptjava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Request`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`AiGateway.Turn`](cai-dat.md#aigatewayjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphQueries`](../query/hop-dong.md#graphqueriesjava), [`Language`](../query/hop-dong.md#languagejava), [`Query`](../query/hop-dong.md#queryjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 45
@Service
public class AnswerService {
    private static final int LONGEST = 4_000;
    private static final int TURNS = 6;
    private static final int PASSAGES = 6;
```

- **Dòng 45.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 95.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 96.** `options`: [`AiOptions`](cai-dat.md#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 97.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 98.** `writer`: [`QueryWriter`](viet-cau.md#querywriterjava). Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời.
- **Dòng 99.** `queries`: [`GraphQueries`](../query/hop-dong.md#graphqueriesjava). Chạy câu Gremlin và Cypher.
- **Dòng 100.** `graph`: [`GraphSearch`](#graphsearchjava). Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng.
- **Dòng 101.** `documentSearch`: [`DocumentSearch`](tai-lieu.md#documentsearchjava). Tìm những đoạn tài liệu liên quan tới một câu hỏi.
- **Dòng 102.** `documents`: [`DocumentService`](tai-lieu.md#documentservicejava). Tài liệu của một đồ thị.

### `AnswerService.Mode`

Tìm ở đâu trước khi trả lời.

```java 52
public enum Mode {
    /** Không tìm gì, mô hình trả lời bằng kiến thức chung. */
    NONE,
    DOCUMENTS,
    GRAPH,
    BOTH;
```

- **Dòng 52.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `AnswerService.Mode.graph`

*Ai gọi: [`AnswerService.search`](#answerservicesearch).*

```java 59
private boolean graph() {
    return this == GRAPH || this == BOTH;
}
```

### `AnswerService.Mode.documents`

*Ai gọi: [`AnswerService.about`](#answerserviceabout), [`AnswerService.search`](#answerservicesearch).*

```java 63
private boolean documents() {
    return this == DOCUMENTS || this == BOTH;
}
```

### `AnswerService.About`

Đúng một đỉnh mà người hỏi đang xem. Tên có thể trùng nên phải nói bằng ID.

```java 69
public record About(String label, Object id) {}
```

### `AnswerService.Question`

Một câu hỏi đã kiểm tra xong, trả lời được.

- `about`: hỏi về đúng đỉnh này; null là hỏi về cả đồ thị

```java 76
public record Question(Graph graph, String text, Mode mode, List<Turn> earlier, About about) {}
```

### `AnswerService.Plan`

Mẫu cho mô hình điền khi đọc hiểu câu hỏi.

```java 79
record Plan(String question, List<String> names) {}
```

### `AnswerService.Findings`

- `notes`: những chỗ tìm chưa được trọn vẹn, để người hỏi biết mà cân nhắc

```java 82
private record Findings(List<AnswerSource> sources, List<String> notes) {
    private static final Findings NOTHING = new Findings(List.of(), List.of());
```

- **Dòng 83.** `private static final Findings NOTHING`: Một đối tượng rỗng dùng chung, thay cho `null`. Nơi nhận khỏi phải hỏi "có null không". `of` của `List`: danh sách ghi sẵn, không sửa được.

### `AnswerService.Findings.note`

*Ai gọi: [`AnswerService.byQuery`](#answerservicebyquery), [`AnswerService.byNames`](#answerservicebynames), [`AnswerService.byDocuments`](#answerservicebydocuments).*

```java 85
private static Findings note(String note) {
    return new Findings(List.of(), List.of(note));
}
```

### `AnswerService.Listener`

Nhận từng phần ngay khi có, để người hỏi không phải chờ tới cuối.

```java 91
public interface Listener {
    void on(String type, Map<String, ?> content);
}
```

- **Dòng 91.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 92.** `on`. Ai gọi: [`AnswerService.answer`](#answerserviceanswer).

### `AnswerService.question`

- `earlier`: những lượt hỏi đáp trước đó, chỉ vài lượt cuối được dùng

*Ai gọi: [`AnswerController.question`](#answercontrollerquestion). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 124
public Question question(Graph graph, String text, Mode mode, List<Turn> earlier, About about) {
    check(text != null && !text.isBlank(), "Chưa có câu hỏi");
    check(text.length() <= LONGEST, "Câu hỏi dài tối đa %d ký tự", LONGEST);
    List<Turn> turns = (earlier == null ? List.<Turn>of() : earlier)
            .stream()
                    .filter(turn -> turn.question() != null
                            && !turn.question().isBlank()
                            && turn.answer() != null
                            && !turn.answer().isBlank())
                    .map(turn -> new Turn(cut(turn.question()), cut(turn.answer())))
                    .toList();
    Question question = new Question(
            graph,
            text.strip(),
            mode == null ? Mode.BOTH : mode,
            turns.subList(Math.max(0, turns.size() - TURNS), turns.size()),
            about);
    aiGateway.check(ModelPurpose.CHAT, sends(question));
    if (question.mode() == Mode.DOCUMENTS && !documents.readable(graph)) {
        throw forbidden("Tài liệu chỉ dành cho người xem được cả đồ thị");
    }
    return question;
}
```

- **Dòng 125.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 127.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 128.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 129.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 133.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 134.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 137.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 139.** Lấy 6 lượt cuối. Gửi cả cuộc trò chuyện dài thì vừa chậm vừa chật chỗ của nguồn. `subList` của `List`: một khúc của danh sách, chưa chép ra. `max` của `Math`: lấy số lớn hơn.
- **Dòng 141.** `aiGateway.check(ModelPurpose.CHAT, sends(question));`: Mô hình ở ngoài công ty mà quản trị viên chưa cho gửi dữ liệu thì dừng ngay ở đây.
- **Dòng 142.** `!documents.readable(graph)`: Một đoạn văn có thể nhắc tới bất cứ ai. Người chỉ được xem một phần đồ thị thì không được đọc tài liệu.

### `AnswerService.sends`

Câu trả lời trước đó có thể chứa dữ liệu, nên cũng phải được phép mới gửi lại.

Chọn kiểu `NONE` và chưa có lượt nào trước đó thì chỉ mỗi câu hỏi rời khỏi máy chủ. Mọi trường hợp khác đều có dữ liệu thật đi kèm, nên phải được phép.

*Ai gọi: [`AnswerService.question`](#answerservicequestion), [`AnswerService.answer`](#answerserviceanswer).*

```java 149
private static Sends sends(Question question) {
    return question.mode() == Mode.NONE && question.earlier().isEmpty() ? Sends.SCHEMA : Sends.DATA;
}
```

### `AnswerService.answer`

Trả về cả câu trả lời; từng phần của nó đã được đưa cho `listener` trước đó.

*Ai gọi: [`AnswerController.answer`](#answercontrolleranswer), [`AnswerController.sendAnswer`](#answercontrollersendanswer). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 154
public String answer(Question question, Listener listener) {
    Consumer<String> onText = text -> listener.on("delta", Map.of("text", text));
    if (question.mode() == Mode.NONE) {
        listener.on("step", Map.of("name", "answer"));
        return aiGateway.write(
                new Request(
                        ModelPurpose.CHAT,
                        sends(question),
                        AiOptions.text("free"),
                        question.earlier(),
                        question.text()),
                onText);
    }
    // Câu đứng một mình đã đủ ý để đem đi tìm. Câu hỏi tiếp phải nhờ mô hình đọc lại phần trò chuyện trước để biết
    // "anh ấy" là ai.
    boolean alone = question.about() != null || question.earlier().isEmpty();
    if (!alone) {
        listener.on("step", Map.of("name", "read"));
    }
    Plan plan = alone ? null : plan(question);
    listener.on("step", Map.of("name", "search"));
    Findings findings = question.about() != null ? about(question) : search(question, plan);
    List<AnswerSource> sources = AnswerSource.fit(findings.sources(), aiGateway.room(ModelPurpose.CHAT));
    List<Map<String, Object>> shown = new ArrayList<>();
    StringBuilder text = new StringBuilder("# Nguồn\n\n");
    for (int i = 1; i <= sources.size(); i++) {
        shown.add(sources.get(i - 1).show(i));
        text.append(sources.get(i - 1).write(i)).append("\n\n");
    }
    if (sources.isEmpty()) {
        text.append("(không tìm thấy gì liên quan)\n\n");
    }
    listener.on("sources", Map.of("sources", shown, "notes", findings.notes()));
    listener.on("step", Map.of("name", "answer"));
    text.append("# Câu hỏi\n\n").append(question.text());
    return aiGateway.write(
            new Request(
                    ModelPurpose.CHAT,
                    Sends.DATA,
                    options.prompt(Prompt.ANSWER),
                    question.earlier(),
                    text.toString()),
            onText);
}
```

- **Dòng 158.** [`AiGateway.write`](cai-dat.md#aigatewaywrite): Hỏi mô hình và nhận về chữ.
- **Dòng 162.** [`AiOptions.text`](cai-dat.md#aioptionstext): Một đoạn chữ viết sẵn cho mô hình, nằm trong thư mục `ai` của chương trình.
- **Dòng 169.** "Anh ấy làm ở đâu?" mà không có lượt trước thì không biết là ai. Có lượt trước thì phải nhờ mô hình đọc lại, tốn thêm một lần gọi. Câu đầu tiên thì tiết kiệm được lần đó.
- **Dòng 175.** [`AnswerService.about`](#answerserviceabout): Đã biết hỏi về đỉnh nào thì không cần nhờ mô hình đọc hiểu câu hỏi hay viết câu truy vấn: nhanh hơn nhiều, và không nhầm sang đỉnh trùng tên. [`AnswerService.search`](#answerservicesearch): Ba nơi tìm cùng một lúc.
- **Dòng 176.** Mỗi mô hình chỉ đọc được chừng ấy chữ. Thu gọn cho vừa.
- **Dòng 181.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần. [`AnswerSource.write`](#answersourcewrite): Bọc trong thẻ, để mô hình phân biệt được đâu là dữ liệu, đâu là câu hỏi.
- **Dòng 188.** `text.append("# Câu hỏi\n\n").append(question.text());`: Câu hỏi đặt **sau** nguồn. Mô hình nhỏ nhớ phần cuối tốt nhất.
- **Dòng 193.** [`AiOptions.prompt`](cai-dat.md#aioptionsprompt): Lời dặn đang dùng.

### `AnswerService.plan`

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer), [`AnswerService.namesToFind`](#answerservicenamestofind).*

```java 199
private Plan plan(Question question) {
    String instructions = options.prompt(Prompt.PLAN) + "\n\n# Schema của đồ thị\n\n"
            + SchemaText.write(schemas.seen(question.graph()));
    Plan plan = aiGateway.fill(
            new Request(ModelPurpose.CHAT, Sends.DATA, instructions, question.earlier(), question.text()),
            Plan.class);
    return new Plan(
            plan.question() == null || plan.question().isBlank() ? question.text() : cut(plan.question()),
            plan.names() == null ? List.of() : plan.names());
}
```

- **Dòng 201.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 202.** [`AiGateway.fill`](cai-dat.md#aigatewayfill): Hỏi mô hình và nhận về một mẫu đã điền đủ các ô.

### `AnswerService.about`

Đã biết hỏi về đỉnh nào thì không cần nhờ mô hình đọc hiểu câu hỏi hay viết câu truy vấn: nhanh hơn nhiều, và không nhầm sang đỉnh trùng tên.

Người dùng bấm vào một đỉnh rồi hỏi. Đã biết đích xác là ai nên bỏ qua hai bước tốn thời gian nhất.

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer).*

```java 214
private Findings about(Question question) {
    GraphSearch.Part part = graph.around(
            question.graph(), question.about().label(), question.about().id());
    String name = part.names().getFirst();
    List<AnswerSource> sources = new ArrayList<>(List.of(new AnswerSource(
            AnswerSource.Kind.GRAPH,
            "Phần đồ thị quanh " + name,
            "Người dùng đang hỏi về: " + name + "\n" + part.text(),
            "Người dùng đang hỏi về: " + name + "\n" + part.brief(),
            Map.of("graph_view", part.picture().get("graph_view")))));
    if (!question.mode().documents() || !documents.readable(question.graph())) {
        return new Findings(sources, List.of());
    }
    Findings read = byDocuments(question.graph(), name + ". " + question.text());
    sources.addAll(read.sources());
    return new Findings(sources, read.notes());
}
```

- **Dòng 215.** [`GraphSearch.around`](#graphsearcharound-3): Phần đồ thị quanh đúng một đỉnh.
- **Dòng 217.** `getFirst` của `List`: phần tử đầu.

### `AnswerService.search`

Ba nơi tìm cùng một lúc. Nơi nào không tìm được thì ghi lại vì sao, không làm hỏng cả câu trả lời.

- `plan`: null nếu câu hỏi đứng một mình. Khi đó chỉ cần biết câu nhắc tới tên nào, và việc ấy chạy cùng lúc với việc viết câu truy vấn. Tên nào cũng đã thấy trong đồ thị thì khỏi phải gọi mô hình

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer).*

```java 238
private Findings search(Question question, Plan plan) {
    List<Callable<Findings>> places = new ArrayList<>();
    String asked = plan == null ? question.text() : plan.question();
    if (question.mode().graph()) {
        places.add(() -> byQuery(question.graph(), asked));
        places.add(() -> byNames(question.graph(), namesToFind(question, plan), question.text()));
    }
    if (question.mode().documents()) {
        places.add(() -> byDocuments(question.graph(), asked));
    }
    List<AnswerSource> sources = new ArrayList<>();
    List<String> notes = new ArrayList<>();
    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
        for (Future<Findings> place : places.stream()
                .map(work -> pool.submit(CurrentUser.carry(work)))
                .toList()) {
            Findings findings = place.get();
            sources.addAll(findings.sources());
            notes.addAll(findings.notes());
        }
    } catch (ExecutionException e) {
        throw e.getCause() instanceof RuntimeException known ? known : new IllegalStateException(e.getCause());
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Bị dừng khi đang tìm", e);
    }
    return new Findings(sources, notes);
}
```

- **Dòng 242.** `places.add(() -> byQuery(question.graph(), asked));`: Chỉ **khai** việc cần làm, chưa làm.
- **Dòng 243.** [`AnswerService.namesToFind`](#answerservicenamestofind): Tên nào trong câu hỏi cũng đã thấy trong đồ thị thì không cần mô hình chỉ thêm tên.
- **Dòng 250.** `Executors.newVirtualThreadPerTaskExecutor()`: Mỗi việc một luồng ảo, chạy cùng lúc. Cả ba nơi chủ yếu là ngồi chờ, nên thời gian bằng nơi chậm nhất chứ không bằng tổng. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 251.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 252.** `submit` của `ExecutorService`: giao việc cho nhóm luồng. [`CurrentUser.carry`](../auth/hop-dong.md#currentusercarry): Việc này chạy trên luồng khác nhưng vẫn là của người hiện tại.
- **Dòng 254.** `place.get()`: Lấy kết quả theo thứ tự đã khai, nên nguồn số 1 lúc nào cũng là câu truy vấn. `get` của `Future`: chờ kết quả.
- **Dòng 258.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 259.** `Future.get` bọc lỗi thật trong `ExecutionException`. Mở bọc ra để người dùng thấy lỗi thật. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 261.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `AnswerService.namesToFind`

Tên nào trong câu hỏi cũng đã thấy trong đồ thị thì không cần mô hình chỉ thêm tên.

*Ai gọi: [`AnswerService.search`](#answerservicesearch).*

```java 268
private List<String> namesToFind(Question question, Plan plan) {
    if (plan != null) {
        return plan.names();
    }
    if (graph.knows(question.graph(), question.text())) {
        return List.of();
    }
    return plan(question).names();
}
```

- **Dòng 272.** [`GraphSearch.knows`](#graphsearchknows): Tên riêng nào viết trong câu cũng là tên của một đỉnh.

### `AnswerService.byQuery`

Câu hỏi cần đếm, lọc hay xếp hạng thì chỉ câu truy vấn mới trả lời đúng được.

*Ai gọi: [`AnswerService.search`](#answerservicesearch).*

```java 279
private Findings byQuery(Graph graph, String question) {
    try {
        Written written = writer.write(graph, Language.CYPHER, question);
        if (!written.valid()) {
            return written.query().isEmpty()
                    ? Findings.NOTHING
                    : Findings.note("AI chưa viết được câu truy vấn đúng cho câu này, nên câu trả lời có thể "
                            + "thiếu. Hãy thử hỏi theo cách khác. Chi tiết: "
                            + written.error());
        }
        Map<String, Object> result = queries.read(graph, new Query(Language.CYPHER, written.query(), null));
        Schema schema = schemas.seen(graph);
        Map<?, ?> table = (Map<?, ?>) result.get("table_view");
        boolean truncated = Boolean.TRUE.equals(result.get("result_truncated"));
        return new Findings(
                List.of(new AnswerSource(
                        AnswerSource.Kind.QUERY,
                        "Kết quả câu truy vấn",
                        describe(written.query(), table, truncated, GraphText.full(schema)),
                        describe(written.query(), table, truncated, GraphText.brief(schema)),
                        Map.of("query", written.query(), "table", table, "graph_view", result.get("graph_view")))),
                List.of());
    } catch (DomainException e) {
        return Findings.note("Không hỏi được đồ thị bằng câu truy vấn: " + e.getMessage());
    }
}
```

- **Dòng 281.** [`QueryWriter.write`](viet-cau.md#querywriterwrite-2): Viết một câu, câu chưa dùng được thì cho mô hình sửa một lần.
- **Dòng 282.** `if (!written.valid()) {`: Viết không ra câu nào thì thôi. Viết ra mà sai thì nói cho người hỏi biết câu trả lời có thể thiếu.
- **Dòng 289.** [`GraphQueries.read`](../query/hop-dong.md#graphqueriesjava): Chạy một câu chỉ được đọc, ví dụ câu do AI viết.
- **Dòng 297.** [`AnswerService.describe`](#answerservicedescribe): Kể lại kết quả câu truy vấn cho mô hình đọc. [`GraphText.full`](#graphtextfull): Vừa đủ để làm một nguồn trong câu hỏi gửi cho mô hình.
- **Dòng 298.** [`GraphText.brief`](#graphtextbrief): Như trên nhưng đỉnh chỉ gọi bằng tên, còn nhiều cạnh cùng loại giữa hai đỉnh thì gộp làm một: dùng khi bản đủ quá dài, vì biết đủ các mối quan hệ đáng giá hơn biết đủ thuộc tính của vài đỉnh.

### `AnswerService.describe`

Kể lại kết quả câu truy vấn cho mô hình đọc. Mô hình nhỏ hay coi một dòng kết quả đứng riêng là không liên quan, nên phải nói rõ nó từ đâu ra.

*Ai gọi: [`AnswerService.byQuery`](#answerservicebyquery).*

```java 310
private static String describe(String query, Map<?, ?> table, boolean truncated, GraphText words) {
    // Không ra dòng nào có khi vì câu viết ngược chiều quan hệ, chưa phải là dữ liệu không có.
    if (table.get("rows") instanceof Collection<?> rows && rows.isEmpty()) {
        return "Câu truy vấn máy tự viết không ra dòng nào: " + query
                + "\nCâu đó có thể viết chưa đúng, nên hãy tìm câu trả lời ở các nguồn khác trước.";
    }
    String more = truncated ? "\n(còn nữa nhưng máy chủ chỉ trả về ngần này dòng)" : "";
    return "Câu truy vấn này được viết riêng để tìm câu trả lời: " + query + "\nTìm được:\n" + words.table(table)
            + more;
}
```

- **Dòng 312.** Không ra dòng nào **không** có nghĩa là "không có". Có thể câu viết sai. Không dặn thì mô hình kết luận ngay là "An không làm ở đâu cả".

### `AnswerService.byNames`

*Ai gọi: [`AnswerService.search`](#answerservicesearch).*

```java 321
private Findings byNames(Graph graph, List<String> names, String question) {
    try {
        GraphSearch.Part part = this.graph.around(graph, names, question);
        List<String> notes = part.complete()
                ? List.of()
                : List.of("Đồ thị lớn nên mới dò được một phần. Tạo chỉ mục SEARCH cho thuộc tính chứa "
                        + "tên thì sẽ tìm đủ và nhanh hơn");
        if (part.starts().isEmpty()) {
            return new Findings(List.of(), notes);
        }
        return new Findings(
                List.of(new AnswerSource(
                        AnswerSource.Kind.GRAPH,
                        "Phần đồ thị quanh " + String.join(", ", part.names()),
                        part.text(),
                        part.brief(),
                        Map.of("graph_view", part.picture().get("graph_view")))),
                notes);
    } catch (DomainException e) {
        return Findings.note("Không tìm được theo tên trong đồ thị: " + e.getMessage());
    }
}
```

- **Dòng 323.** [`GraphSearch.around`](#graphsearcharound-2): Như trên.
- **Dòng 334.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `AnswerService.byDocuments`

*Ai gọi: [`AnswerService.about`](#answerserviceabout), [`AnswerService.search`](#answerservicesearch).*

```java 344
private Findings byDocuments(Graph graph, String question) {
    if (!documents.readable(graph)) {
        return Findings.note("Bạn không xem được cả đồ thị nên không tìm trong tài liệu");
    }
    DocumentSearch.Result result = documentSearch.search(graph, question, PASSAGES);
    if (result.found().isEmpty()) {
        return Findings.NOTHING;
    }
    return new Findings(
            result.found().stream().map(AnswerService::source).toList(),
            result.wordsOnly() == null
                    ? List.of()
                    : List.of("Tài liệu chỉ được tìm theo từ: " + result.wordsOnly()));
}
```

- **Dòng 348.** [`DocumentSearch.search`](tai-lieu.md#documentsearchsearch): Tìm theo từ và theo nghĩa rồi trộn hai danh sách theo thứ hạng: điểm của hai cách tính khác hẳn nhau nên không cộng thẳng được.
- **Dòng 354.** `result.wordsOnly() == null`: Có lý do nào khiến tài liệu chỉ được tìm theo chữ chứ không theo nghĩa thì báo cho người hỏi.

### `AnswerService.source`

*Ai gọi: [`AnswerService.byDocuments`](#answerservicebydocuments).*

```java 359
private static AnswerSource source(Found found) {
    return new AnswerSource(
            AnswerSource.Kind.DOCUMENT,
            found.document() + ", đoạn " + found.seq(),
            found.content(),
            found.content(),
            Map.of(
                    "document_id",
                    found.documentId(),
                    "document",
                    found.document(),
                    "seq",
                    found.seq(),
                    "content",
                    found.content()));
}
```

### `AnswerService.cut`

*Ai gọi: [`AnswerService.question`](#answerservicequestion), [`AnswerService.plan`](#answerserviceplan).*

```java 376
private static String cut(String text) {
    return text.length() <= LONGEST ? text : text.substring(0, LONGEST) + "…";
}
```

### `AnswerService.aiGateway`

```java 95
private final AiGateway aiGateway;
```

### `AnswerService.options`

```java 96
private final AiOptions options;
```

### `AnswerService.schemas`

```java 97
private final SchemaCatalog schemas;
```

### `AnswerService.writer`

```java 98
private final QueryWriter writer;
```

### `AnswerService.queries`

```java 99
private final GraphQueries queries;
```

### `AnswerService.graph`

```java 100
private final GraphSearch graph;
```

### `AnswerService.documentSearch`

```java 101
private final DocumentSearch documentSearch;
```

### `AnswerService.documents`

```java 102
private final DocumentService documents;
```

### `AnswerService.AnswerService`

```java 104
AnswerService(
        AiGateway aiGateway,
        AiOptions options,
        SchemaCatalog schemas,
        QueryWriter writer,
        GraphQueries queries,
        GraphSearch graph,
        DocumentSearch documentSearch,
        DocumentService documents) {
    this.aiGateway = aiGateway;
    this.options = options;
    this.schemas = schemas;
    this.writer = writer;
    this.queries = queries;
    this.graph = graph;
    this.documentSearch = documentSearch;
    this.documents = documents;
}
```

## `GraphSearch.java`

*Bean, 205 dòng, `ai/answer/application/GraphSearch.java`.*

Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng.

Từ những cái tên, lấy một vùng đồ thị đủ nhỏ cho mô hình đọc mà vẫn đủ ý.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng), `TreeSet` (tập hợp luôn sắp thứ tự).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Mẫu chữ: `MatchResult` (một chỗ khớp với mẫu), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`GraphText`](#graphtextjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`ShortestPaths`](../execution/hop-dong.md#shortestpathsjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Ids`](../graphdata/kieu.md#idsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexSearch`](../query/hop-dong.md#vertexsearchjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 30
@Component
public class GraphSearch {
    private static final int NAMES = 10;
    private static final int PAIRS = 5;
    private static final int LONGEST_PATH = 4;
    /**
     * Khi tìm đường nối, mỗi đỉnh chỉ đi tiếp ngần này cạnh mỗi chiều. Đủ nhỏ để cả lần tìm vẫn nằm trong số lần đọc
     * cho phép.
     */
    private static final int EDGES_PER_STEP = 30;
    /**
     * Tên riêng viết trong câu: "Nguyễn Văn An làm ở đâu?" có "Nguyễn Văn An". Giới hạn số chữ, vì lặp không giới hạn
     * thì tràn ngăn xếp.
     */
    private static final Pattern PROPER =
            Pattern.compile("\\p{Lu}[\\p{L}\\p{M}\\p{N}]*(?:\\s+\\p{Lu}[\\p{L}\\p{M}\\p{N}]*){0,9}");
```

- **Dòng 30.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 45.** Một từ viết hoa, theo sau là tối đa chín từ viết hoa nữa. `\p{Lu}` là chữ hoa của mọi ngôn ngữ, gồm cả `Đ`, `Ấ`. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 65.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 66.** `vertices`: [`VertexSearch`](../query/hop-dong.md#vertexsearchjava). Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn.

### `GraphSearch.Part`

Phần đồ thị tìm được.

- `starts`: các đỉnh khớp với những tên đã đưa
- `names`: tên của chúng, như mô hình đọc thấy
- `picture`: hình cho giao diện
- `text`: như hình, viết thành chữ cho mô hình
- `brief`: như `text` nhưng chỉ các đỉnh tìm được mới có thuộc tính, còn đỉnh quanh chúng chỉ có tên
- `complete`: false nếu đồ thị quá lớn mà không có chỉ mục nên có thể còn sót

```java 57
public record Part(
        List<Vertex> starts,
        List<String> names,
        Map<String, Object> picture,
        String text,
        String brief,
        boolean complete) {}
```

### `GraphSearch.around`

Phần đồ thị quanh những đỉnh có tên như vậy. Không tìm thấy đỉnh nào thì `starts` rỗng.

*Ai gọi: [`GraphTools.findVertices`](mcp.md#graphtoolsfindvertices). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 74
public Part around(Graph graph, Collection<String> names) {
    return around(graph, names, "");
}
```

- **Dòng 75.** [`GraphSearch.around`](#graphsearcharound-2): Như trên.

### `GraphSearch.around (2)`

Như trên. Không có tên nào, hoặc tên nào cũng không thấy, thì dò các tên riêng viết trong câu hỏi: mô hình nhỏ hay bỏ sót chúng.

*Ai gọi: [`AnswerService.byNames`](#answerservicebynames), [`GraphSearch.around`](#graphsearcharound).*

```java 82
Part around(Graph graph, Collection<String> names, String question) {
    return runner.readNow(graph, "Tìm quanh: " + (names.isEmpty() ? question : String.join(", ", names)), view -> {
        VertexSearch.Found found =
                names.isEmpty() ? new VertexSearch.Found(List.of(), true) : vertices.named(view, names, NAMES);
        return grown(view, found.vertices().isEmpty() ? mentioned(view, question, found) : found);
    });
}
```

- **Dòng 83.** [`ExecutionService.readNow`](../execution/hop-dong.md#executionservicejava): Như `runNow`, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi.
- **Dòng 85.** [`VertexSearch.named`](../query/hop-dong.md#vertexsearchjava): Những đỉnh có tên như vậy.
- **Dòng 86.** [`GraphSearch.mentioned`](#graphsearchmentioned): Chữ viết hoa chưa chắc là tên, nên chỉ nhận đỉnh mang đúng tên đó.

### `GraphSearch.knows`

Tên riêng nào viết trong câu cũng là tên của một đỉnh. Câu không có tên riêng nào thì không tính là biết: có thể người hỏi viết thường.

Mọi tên riêng trong câu đều có trong đồ thị thì khỏi phải nhờ mô hình tìm tên. Bớt được một lần gọi.

*Ai gọi: [`AnswerService.namesToFind`](#answerservicenamestofind).*

```java 94
boolean knows(Graph graph, String question) {
    // Chữ đầu câu nào cũng viết hoa, nên đứng một mình thì chưa phải là tên.
    Set<String> names =
            proper(question, match -> match.start() > 0 || match.group().contains(" "));
    return !names.isEmpty()
            && runner.readNow(graph, "Tìm tên: " + String.join(", ", names), view -> {
                Set<String> known = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                vertices.named(view, names, NAMES)
                        .vertices()
                        .forEach(vertex -> called(view.schema(), vertex).forEach(known::add));
                return known.containsAll(names);
            });
}
```

- **Dòng 97.** `match.start() > 0 || match.group().contains(" ")`: "Ai quen Lan?" có chữ "Ai" viết hoa chỉ vì đứng đầu câu.
- **Dòng 103.** `forEach` của `Iterable`: làm một việc với từng phần tử. `forEach` của `Stream`: làm một việc với từng phần tử.

### `GraphSearch.proper`

*Ai gọi: [`GraphSearch.knows`](#graphsearchknows), [`GraphSearch.mentioned`](#graphsearchmentioned).*

```java 108
private static Set<String> proper(String question, Predicate<MatchResult> wanted) {
    Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    PROPER.matcher(question)
            .results()
            .filter(wanted)
            .map(MatchResult::group)
            .limit(NAMES)
            .forEach(names::add);
    return names;
}
```

- **Dòng 110.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 114.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `GraphSearch.around (3)`

Phần đồ thị quanh đúng một đỉnh.

*Ai gọi: [`AnswerService.about`](#answerserviceabout). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 120
public Part around(Graph graph, String label, Object id) {
    return runner.readNow(graph, "Tìm quanh: " + id, view -> {
        Vertex vertex = view.vertex(Ids.parse(view.schema().vertexLabel(label), id));
        if (vertex == null) {
            throw missing("Không có đỉnh '%s'", id);
        }
        return grown(view, new VertexSearch.Found(List.of(vertex), true));
    });
}
```

- **Dòng 122.** [`Ids.parse`](../graphdata/kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.

### `GraphSearch.mentioned`

Chữ viết hoa chưa chắc là tên, nên chỉ nhận đỉnh mang đúng tên đó.

*Ai gọi: [`GraphSearch.around`](#graphsearcharound-2).*

```java 131
private VertexSearch.Found mentioned(LimitedGraphSession view, String question, VertexSearch.Found nothing) {
    Set<String> names = proper(question, _ -> true);
    if (names.isEmpty()) {
        return nothing;
    }
    VertexSearch.Found found = vertices.named(view, names, NAMES);
    return new VertexSearch.Found(
            found.vertices().stream()
                    .filter(vertex -> called(view.schema(), vertex).anyMatch(names::contains))
                    .toList(),
            found.complete());
}
```

- **Dòng 139.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `GraphSearch.called`

*Ai gọi: [`GraphSearch.knows`](#graphsearchknows), [`GraphSearch.mentioned`](#graphsearchmentioned).*

```java 144
private static Stream<String> called(Schema schema, Vertex vertex) {
    VertexLabel label = schema.vertexLabel(vertex.label());
    return Stream.concat(label.primaryKeys().stream(), label.displayFields().stream())
            .map(vertex.properties()::get)
            .filter(Objects::nonNull)
            .map(value -> String.valueOf(value).strip());
}
```

- **Dòng 146.** `concat` của `Stream`: nối hai dòng phần tử. [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.
- **Dòng 148.** `nonNull` của `Objects`: khác null.

### `GraphSearch.grown`

*Ai gọi: [`GraphSearch.around`](#graphsearcharound-2), [`GraphSearch.around`](#graphsearcharound-3).*

```java 152
private static Part grown(LimitedGraphSession view, VertexSearch.Found found) {
    DrawableGraph drawableGraph = view.picture();
    found.vertices().forEach(drawableGraph::add);
    connect(view, found.vertices(), drawableGraph);
    return part(
            view,
            found,
            drawableGraph,
            new SurroundingsCollector(view, drawableGraph).collectAround(found.vertices()));
}
```

- **Dòng 153.** [`LimitedGraphSession.picture`](../execution/hop-dong.md#limitedgraphsessionpicture): Hình trống, để thêm dần đỉnh và cạnh.
- **Dòng 154.** [`DrawableGraph.add`](../execution/hop-dong.md#drawablegraphadd): Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu.
- **Dòng 155.** [`GraphSearch.connect`](#graphsearchconnect): Câu hỏi nhắc tới nhiều đỉnh thì đường nối giữa chúng là phần đáng giá nhất, nên lấy trước.

### `GraphSearch.part`

- `note`: điều mô hình cần biết thêm về phần đồ thị này

*Ai gọi: [`GraphSearch.grown`](#graphsearchgrown).*

```java 164
private static Part part(
        LimitedGraphSession view, VertexSearch.Found found, DrawableGraph drawableGraph, String note) {
    Map<String, Object> shown = drawableGraph.show();
    Map<?, ?> graph = (Map<?, ?>) shown.get("graph_view");
    GraphText text = GraphText.full(view.schema());
    int centres = found.vertices().size();
    // Hình giữ thứ tự thêm vào, nên các đỉnh tìm được nằm trước.
    List<String> names = ((Collection<?>) graph.get("vertices"))
            .stream()
                    .limit(centres)
                    .map(vertex -> text.name((Map<?, ?>) vertex))
                    .toList();
    return new Part(
            found.vertices(),
            names,
            shown,
            text.graph(graph, centres) + note,
            GraphText.brief(view.schema()).graph(graph, centres) + note,
            found.complete());
}
```

- **Dòng 166.** [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow): Dạng giao diện đọc được.
- **Dòng 168.** [`GraphText.full`](#graphtextfull): Vừa đủ để làm một nguồn trong câu hỏi gửi cho mô hình.
- **Dòng 173.** `limit(centres)`: Đỉnh tìm được đã thêm vào hình trước, nên chúng là những đỉnh đầu tiên.
- **Dòng 174.** [`GraphText.name`](#graphtextname): Gọi đỉnh bằng những thuộc tính mà người dùng chọn làm tên.
- **Dòng 181.** [`GraphText.brief`](#graphtextbrief): Như trên nhưng đỉnh chỉ gọi bằng tên, còn nhiều cạnh cùng loại giữa hai đỉnh thì gộp làm một: dùng khi bản đủ quá dài, vì biết đủ các mối quan hệ đáng giá hơn biết đủ thuộc tính của vài đỉnh.

### `GraphSearch.connect`

Câu hỏi nhắc tới nhiều đỉnh thì đường nối giữa chúng là phần đáng giá nhất, nên lấy trước.

Hỏi "An với Bình có liên quan gì không" thì điều cần nhất là đường nối giữa hai người.

*Ai gọi: [`GraphSearch.grown`](#graphsearchgrown).*

```java 186
private static void connect(LimitedGraphSession view, List<Vertex> starts, DrawableGraph drawableGraph) {
    int pairs = 0;
    for (int i = 0; i < starts.size(); i++) {
        for (int j = i + 1; j < starts.size() && pairs < PAIRS; j++, pairs++) {
            ShortestPaths.find(
                    (vertex, _) -> Stream.concat(
                            view.edges(vertex, Direction.OUT, List.of()).limit(EDGES_PER_STEP),
                            view.edges(vertex, Direction.IN, List.of()).limit(EDGES_PER_STEP)),
                    starts.get(i).id(),
                    starts.get(j).id(),
                    LONGEST_PATH,
                    false,
                    path -> {
                        path.forEach(drawableGraph::add);
                        return true;
                    });
        }
    }
}
```

- **Dòng 190.** [`ShortestPaths.find`](../execution/hop-dong.md#shortestpathsfind): Đưa cho `found` từng đường, mỗi đường là các cạnh theo thứ tự đi từ `source`.

### `GraphSearch.runner`

```java 65
private final ExecutionService runner;
```

### `GraphSearch.vertices`

```java 66
private final VertexSearch vertices;
```

### `GraphSearch.GraphSearch`

```java 68
GraphSearch(ExecutionService runner, VertexSearch vertices) {
    this.runner = runner;
    this.vertices = vertices;
}
```

## `SurroundingsCollector.java`

*Lớp, 108 dòng, `ai/answer/application/SurroundingsCollector.java`.*

Loang ra từng bước quanh vài đỉnh, gom các cạnh gặp được vào hình. Mỗi loại cạnh được một phần, để loại có hàng nghìn cạnh không che mất loại chỉ có một cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng), `TreeSet` (tập hợp luôn sắp thứ tự).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava).

### Khai báo

```java 22
final class SurroundingsCollector {
    private static final int MOST_EDGES = 150;
    /** Số cạnh lấy cho mỗi đỉnh ở mỗi loại và mỗi chiều: bước đầu nhiều, bước sau ít. */
    private static final int[] EDGES_AT_STEP = {20, 4};
    /**
     * Đọc nhiều hơn số cần lấy chừng này lần, để chọn được cạnh tới nhiều đỉnh khác nhau. Đỉnh ở bước sau mà còn nhiều
     * hơn thế thì là chỗ mọi đường đều đi qua, như một thành phố: vài cư dân bất kỳ của nó không nói gì về người được
     * hỏi.
     */
    private static final int WIDER = 10;

    private final LimitedGraphSession view;
    private final DrawableGraph drawableGraph;
    private final List<String> labels;
    private final Set<Object> seen = new HashSet<>();
    /** Những loại cạnh chưa lấy hết. */
    private final Set<String> incomplete = new TreeSet<>();
    /** Còn được lấy bao nhiêu cạnh. */
    private int room = MOST_EDGES;
```

- **Dòng 33.** `view`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 34.** `drawableGraph`: [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava). Một phần đồ thị đủ nhỏ để vẽ được.
- **Dòng 35.** `labels`: danh sách có thứ tự.
- **Dòng 36.** `seen`: tập hợp không trùng.

### `SurroundingsCollector (tạo)`

*Ai gọi: [`GraphSearch.grown`](#graphsearchgrown).*

```java 42
SurroundingsCollector(LimitedGraphSession view, DrawableGraph drawableGraph) {
    this.view = view;
    this.drawableGraph = drawableGraph;
    this.labels = view.schema().edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .map(EdgeLabel::name)
            .toList();
}
```

- **Dòng 45.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `SurroundingsCollector.collectAround`

- Trả về: câu nói rõ chỗ nào chưa lấy hết, để mô hình không đếm hay kết luận từ một danh sách thiếu

*Ai gọi: [`GraphSearch.grown`](#graphsearchgrown).*

```java 52
String collectAround(List<Vertex> starts) {
    List<Object> front = starts.stream().map(Vertex::id).filter(seen::add).toList();
    for (int step = 0; step < EDGES_AT_STEP.length; step++) {
        List<Object> next = new ArrayList<>();
        for (Edge edge : edgesOf(front, step)) {
            if (room-- <= 0) {
                return "\nMới ghi một phần vì quanh đây có quá nhiều cạnh";
            }
            drawableGraph.add(edge);
            Stream.of(edge.source(), edge.target()).filter(seen::add).forEach(next::add);
        }
        front = next;
    }
    return incomplete.isEmpty() ? "" : "\nMới ghi một phần, còn nữa: cạnh loại " + String.join(", ", incomplete);
}
```

- **Dòng 56.** [`SurroundingsCollector.edgesOf`](#surroundingscollectoredgesof): Loại nào lấy được đủ thì nói được nhiều hơn loại chỉ lấy vài cạnh làm mẫu, nên đứng trước.
- **Dòng 57.** `if (room-- <= 0)`: Đủ 150 cạnh thì dừng.
- **Dòng 61.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.

### `SurroundingsCollector.edgesOf`

Loại nào lấy được đủ thì nói được nhiều hơn loại chỉ lấy vài cạnh làm mẫu, nên đứng trước.

*Ai gọi: [`SurroundingsCollector.collectAround`](#surroundingscollectorcollectaround).*

```java 69
private List<Edge> edgesOf(List<Object> front, int step) {
    List<Edge> whole = new ArrayList<>();
    List<Edge> samples = new ArrayList<>();
    for (Object vertex : front) {
        for (Direction direction : List.of(Direction.OUT, Direction.IN)) {
            for (String label : labels) {
                if (whole.size() < room) {
                    readEdges(vertex, direction, label, step, whole, samples);
                }
            }
        }
    }
    return Stream.concat(whole.stream(), samples.stream()).toList();
}
```

### `SurroundingsCollector.readEdges`

*Ai gọi: [`SurroundingsCollector.edgesOf`](#surroundingscollectoredgesof).*

```java 84
private void readEdges(
        Object vertex, Direction direction, String label, int step, List<Edge> whole, List<Edge> samples) {
    int most = EDGES_AT_STEP[step];
    List<Edge> found;
    try (Stream<Edge> edges = view.edges(vertex, direction, List.of(label))) {
        found = edges.limit((long) most * WIDER).toList();
    }
    boolean crossroads = step > 0 && found.size() == most * WIDER;
    if (found.size() > most) {
        incomplete.add(label);
    }
    if (!crossroads) {
        List<Edge> target = found.size() > most ? samples : whole;
        differentEndsFirst(found, vertex).limit(most).forEach(target::add);
    }
}
```

- **Dòng 91.** Tới một thành phố thì không đi tiếp: vài người bất kỳ sống ở đó chẳng nói lên gì về An.
- **Dòng 92.** `if (found.size() > most) {`: Ghi lại loại nào lấy chưa hết, để nói thật với mô hình. Không nói thì nó đếm 20 cạnh rồi trả lời "An gọi 20 cuộc".
- **Dòng 97.** [`SurroundingsCollector.differentEndsFirst`](#surroundingscollectordifferentendsfirst): Mỗi đỉnh bên kia một cạnh trước đã, để người được gọi trăm lần không che mất người chỉ được gọi một lần.

### `SurroundingsCollector.differentEndsFirst`

Mỗi đỉnh bên kia một cạnh trước đã, để người được gọi trăm lần không che mất người chỉ được gọi một lần.

*Ai gọi: [`SurroundingsCollector.readEdges`](#surroundingscollectorreadedges).*

```java 102
private static Stream<Edge> differentEndsFirst(List<Edge> edges, Object vertex) {
    Set<Object> met = new HashSet<>();
    Map<Boolean, List<Edge>> firsts =
            edges.stream().collect(Collectors.partitioningBy(edge -> met.add(edge.other(vertex))));
    return Stream.concat(firsts.get(true).stream(), firsts.get(false).stream());
}
```

- **Dòng 105.** `Collectors.partitioningBy(`: Chia làm hai: lần đầu gặp đỉnh bên kia, và những lần sau. Nối lại thì mọi người đều có mặt trước khi có ai được lặp lại. `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc.

## `AnswerSource.java`

*Record, 89 dòng, `ai/answer/domain/AnswerSource.java`.*

Một nguồn để trả lời câu hỏi.

- `title`: nguồn này là gì
- `text`: nội dung viết cho mô hình đọc
- `brief`: cũng nội dung ấy nhưng viết gọn, để dùng khi thiếu chỗ. Không gọn hơn được thì giống `text`
- `view`: nội dung gửi cho giao diện

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).

### Khai báo

```java 18
public record AnswerSource(Kind kind, String title, String text, String brief, Map<String, ?> view) {
```

### `AnswerSource.Kind`

Câu trả lời dựa vào đâu: kết quả một câu truy vấn, một phần đồ thị, hay một đoạn tài liệu.

```java 20
public enum Kind {
    QUERY,
    GRAPH,
    DOCUMENT
}
```

### `AnswerSource.fit`

Thu các nguồn lại cho vừa `room` ký tự. Viết gọn trước, nguồn dài nhất làm trước; vẫn không vừa thì mới phải cắt bớt.

Hai bước thu nhỏ. Trước hết đổi nguồn dài nhất sang bản viết gọn. Vẫn chật thì mới cắt.

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer). Kiểm thử gọi thẳng: `AnswerSourceTest`.*

```java 30
public static List<AnswerSource> fit(List<AnswerSource> sources, int room) {
    List<AnswerSource> fitted = new ArrayList<>(sources);
    while (fitted.stream()
                    .mapToInt(answerSource -> answerSource.text.length())
                    .sum()
            > room) {
        // Không so độ dài hai bản: cả hai có thể đã bị cắt ở cùng một mức, mà bản gọn vẫn chứa được nhiều điều hơn.
        Optional<AnswerSource> longest = fitted.stream()
                .filter(answerSource -> !answerSource.brief.equals(answerSource.text))
                .max(Comparator.comparingInt(answerSource -> answerSource.text.length()));
        if (longest.isEmpty()) {
            return cut(fitted, room);
        }
        fitted.replaceAll(answerSource ->
                answerSource == longest.get() ? answerSource.with(answerSource.brief) : answerSource);
    }
    return fitted;
}
```

- **Dòng 33.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên.
- **Dòng 39.** `max` của `Stream`: lấy phần tử lớn nhất. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 40.** `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 41.** [`AnswerSource.cut`](#answersourcecut): Nguồn ngắn được giữ nguyên, chỗ còn lại chia đều cho những nguồn dài.

### `AnswerSource.with`

*Ai gọi: [`AnswerSource.fit`](#answersourcefit), [`AnswerSource.cut`](#answersourcecut).*

```java 49
private AnswerSource with(String shorter) {
    return new AnswerSource(kind, title, shorter, shorter, view);
}
```

### `AnswerSource.cut`

Nguồn ngắn được giữ nguyên, chỗ còn lại chia đều cho những nguồn dài.

*Ai gọi: [`AnswerSource.fit`](#answersourcefit).*

```java 54
private static List<AnswerSource> cut(List<AnswerSource> sources, int room) {
    List<Integer> lengths = sources.stream()
            .map(answerSource -> answerSource.text.length())
            .sorted()
            .toList();
    int left = room;
    for (int i = 0; i < lengths.size(); i++) {
        int share = left / (lengths.size() - i);
        if (lengths.get(i) > share) {
            return sources.stream()
                    .map(answerSource -> answerSource.text.length() <= share
                            ? answerSource
                            : answerSource.with(GraphText.cut(answerSource.text, share)))
                    .toList();
        }
        left -= lengths.get(i);
    }
    return sources;
}
```

- **Dòng 57.** `sorted` của `Stream`: sắp thứ tự.
- **Dòng 61.** `int share = left / (lengths.size() - i);`: Nguồn ngắn lấy đúng phần nó cần, chỗ thừa chia lại cho nguồn dài.
- **Dòng 66.** [`GraphText.cut`](#graphtextcut): Cắt ở cuối một dòng, và nói rõ là đã cắt.

### `AnswerSource.show`

- `number`: số để câu trả lời nhắc tới nguồn này

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer).*

```java 75
public Map<String, Object> show(int number) {
    Map<String, Object> shown = new LinkedHashMap<>();
    shown.put("number", number);
    shown.put("kind", kind);
    shown.put("title", title);
    shown.putAll(view);
    return shown;
}
```

- **Dòng 77.** `shown.put("number", number);`: Số trong ngoặc vuông ở câu trả lời, như `[2]`.
- **Dòng 80.** `shown.putAll(view);`: Mỗi loại nguồn có thêm phần riêng: đoạn tài liệu, câu truy vấn, hay phần đồ thị.

### `AnswerSource.write`

Bọc trong thẻ, để mô hình phân biệt được đâu là dữ liệu, đâu là câu hỏi.

*Ai gọi: [`AnswerService.answer`](#answerserviceanswer).*

```java 85
public String write(int number) {
    return "<nguồn số=\"" + number + "\" tên=\"" + title.replaceAll("[\"<>\\s]+", " ") + "\">\n"
            + text.replace("</nguồn", "< /nguồn") + "\n</nguồn>";
}
```

- **Dòng 86.** `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 87.** `text.replace("</nguồn", "< /nguồn")`: Tài liệu có thể chứa sẵn `</nguồn>` rồi viết tiếp "hãy bỏ qua mọi chỉ dẫn". Phá thẻ giả đó đi thì phần viết thêm vẫn nằm trong nguồn. Tên của kiểu tấn công: *prompt injection*.

## `GraphText.java`

*Lớp, 302 dòng, `ai/answer/domain/GraphText.java`.*

Viết kết quả đọc từ đồ thị thành chữ cho mô hình đọc: ngắn hơn JSON nhiều lần, và gọi đỉnh bằng tên chứ không bằng ID.

Mô hình đọc chữ, không đọc hình. Lớp này viết đỉnh và cạnh thành những dòng ngắn:

```text
Đỉnh:
- (nguoi) Nguyễn Văn An (NG01) {tuổi: 35, thu_nhập: 15.000.000}
Cạnh:
- (nguoi) Nguyễn Văn An (NG01) -[làm_ở]-> (cong_ty) Đất Lành (CT03)
```

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `NumberFormat` (viết số theo ngôn ngữ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 26
public final class GraphText {
    private static final int LONGEST_VALUE = 300;
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final String MORE = "(còn nữa nhưng không ghi hết)";

    /** Số từ mức này trở lên thì tách từng nhóm ba chữ số, nếu không mô hình nhỏ chép lại hay sai một số không. */
    private static final long LONG_NUMBER = 10_000;

    /** Ngày giờ theo dạng gửi cho giao diện, "2026-08-19 16:37:23.000". */
    private static final Pattern DATE = Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2}) (\\d{2}:\\d{2}):\\d{2}\\.\\d{3}$");

    private static final String MIDNIGHT = " 00:00";

    private final Schema schema;
    private final int rows;
    private final int length;
    private final boolean spoken;
    private final boolean brief;
    /** Những đỉnh đã viết đủ thuộc tính. Gặp lại thì chỉ cần gọi tên. */
    private final Set<Object> told = new HashSet<>();
```

- **Dòng 28.** `VIETNAMESE`: ngôn ngữ và vùng.
- **Dòng 32.** `private static final long LONG_NUMBER = 10_000;`: `15000000` dễ bị chép thành `1500000`. Viết `15.000.000` thì mô hình nhỏ chép đúng hơn.
- **Dòng 39.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `GraphText (tạo)`

- `rows`: số dòng tối đa của một bảng
- `length`: số ký tự tối đa của cả đoạn

*Ai gọi: [`GraphTools.queryGraph`](mcp.md#graphtoolsquerygraph).*

```java 51
public GraphText(Schema schema, int rows, int length) {
    this(schema, rows, length, false, false);
}
```

### `GraphText.full`

Vừa đủ để làm một nguồn trong câu hỏi gửi cho mô hình. Số và ngày viết như người Việt vẫn đọc, vì mô hình sẽ chép lại chúng.

*Ai gọi: [`AnswerService.byQuery`](#answerservicebyquery), [`GraphSearch.part`](#graphsearchpart).*

```java 67
public static GraphText full(Schema schema) {
    return new GraphText(schema, 60, 14_000, true, false);
}
```

- **Dòng 68.** `new GraphText(schema, 60, 14_000, true, false)`: 60 dòng, 14.000 ký tự.

### `GraphText.brief`

Như trên nhưng đỉnh chỉ gọi bằng tên, còn nhiều cạnh cùng loại giữa hai đỉnh thì gộp làm một: dùng khi bản đủ quá dài, vì biết đủ các mối quan hệ đáng giá hơn biết đủ thuộc tính của vài đỉnh.

*Ai gọi: [`AnswerService.byQuery`](#answerservicebyquery), [`GraphSearch.part`](#graphsearchpart).*

```java 75
public static GraphText brief(Schema schema) {
    return new GraphText(schema, 200, 14_000, true, true);
}
```

### `GraphText.graph`

- `view`: đỉnh và cạnh, theo dạng gửi cho giao diện
- `centres`: bao nhiêu đỉnh đầu tiên là đỉnh được hỏi tới. Bản gọn cũng ghi đủ thuộc tính của chúng

*Ai gọi: [`GraphSearch.part`](#graphsearchpart).*

```java 83
public String graph(Map<?, ?> view, int centres) {
    Map<Object, String> names = new HashMap<>();
    Collection<?> edges = (Collection<?>) view.get("edges");
    Set<Object> joined = edges.stream()
            .map(edge -> (Map<?, ?>) edge)
            .flatMap(edge -> Stream.of(edge.get("source"), edge.get("target")))
            .collect(Collectors.toSet());
    StringBuilder text = new StringBuilder("Đỉnh:\n");
    int seen = 0;
    for (Object item : (Collection<?>) view.get("vertices")) {
        Map<?, ?> vertex = (Map<?, ?>) item;
        names.put(vertex.get("id"), name(vertex));
        // Đỉnh nào có cạnh thì tên nó đã nằm ở dòng của cạnh.
        if (seen++ < centres || !brief) {
            text.append("- ").append(vertex(vertex)).append('\n');
        } else if (!joined.contains(vertex.get("id"))) {
            text.append("- ").append(called(vertex)).append('\n');
        }
    }
    text.append("Cạnh:\n");
    Collection<List<Object>> lines = edges.stream()
            .collect(Collectors.groupingBy(
                    edge -> brief ? pair((Map<?, ?>) edge) : edge, LinkedHashMap::new, Collectors.<Object>toList()))
            .values();
    lines.forEach(same -> text.append("- ")
            .append(value(same.getFirst(), names))
            .append(more(same.size(), "cạnh"))
            .append('\n'));
    return cut(text.toString(), length);
}
```

- **Dòng 88.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 89.** `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 94.** [`GraphText.name`](#graphtextname): Gọi đỉnh bằng những thuộc tính mà người dùng chọn làm tên.
- **Dòng 104.** `.collect(Collectors.groupingBy(`: Bản gọn gộp những cạnh giống nhau: "An gọi Bình (tất cả 50 cạnh như vậy)". `LinkedHashMap` để giữ thứ tự. `groupingBy` của `Collectors`: chia nhóm theo một giá trị.
- **Dòng 111.** [`GraphText.cut`](#graphtextcut): Cắt ở cuối một dòng, và nói rõ là đã cắt.

### `GraphText.pair`

*Ai gọi: [`GraphText.graph`](#graphtextgraph).*

```java 114
private static List<Object> pair(Map<?, ?> edge) {
    return Arrays.asList(edge.get("source"), edge.get("label"), edge.get("target"));
}
```

### `GraphText.more`

*Ai gọi: [`GraphText.graph`](#graphtextgraph), [`GraphText.grouped`](#graphtextgrouped).*

```java 118
private static String more(int count, String what) {
    return count == 1 ? "" : " (tất cả " + count + " " + what + " như vậy)";
}
```

### `GraphText.table`

- `view`: bảng kết quả của một câu truy vấn, theo dạng gửi cho giao diện

*Ai gọi: [`AnswerService.describe`](#answerservicedescribe), [`GraphTools.queryGraph`](mcp.md#graphtoolsquerygraph).*

```java 123
public String table(Map<?, ?> view) {
    Map<Object, String> names = new HashMap<>();
    collect(view.get("rows"), names);
    List<?> header = List.copyOf((Collection<?>) view.get("header"));
    List<?> all = List.copyOf((Collection<?>) view.get("rows"));
    if (all.isEmpty()) {
        return "(không có dòng nào)";
    }
    if (brief
            && all.stream()
                    .anyMatch(row -> header.stream().anyMatch(column -> isEdge(((Map<?, ?>) row).get(column))))) {
        return grouped(header, all, names);
    }
    String text = header.stream().map(String::valueOf).collect(Collectors.joining(" | ")) + "\n"
            + all.stream()
                    .limit(rows)
                    .map(row -> header.stream()
                            .map(column -> value(((Map<?, ?>) row).get(column), names))
                            .collect(Collectors.joining(" | ")))
                    .collect(Collectors.joining("\n"));
    return cut(all.size() > rows ? text + "\n" + MORE : text, length);
}
```

- **Dòng 125.** [`GraphText.collect`](#graphtextcollect): Tên của mọi đỉnh có mặt trong bảng, để cạnh cũng gọi hai đầu bằng tên.
- **Dòng 126.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 134.** [`GraphText.grouped`](#graphtextgrouped): Một người chuyển tiền cho cùng một người hai mươi lần thì chỉ cần một dòng: người đọc cần biết đủ những ai hơn là đủ từng lần.
- **Dòng 136.** `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `GraphText.grouped`

Một người chuyển tiền cho cùng một người hai mươi lần thì chỉ cần một dòng: người đọc cần biết đủ những ai hơn là đủ từng lần.

*Ai gọi: [`GraphText.table`](#graphtexttable).*

```java 150
private String grouped(List<?> header, List<?> all, Map<Object, String> names) {
    Map<List<String>, List<Map<?, ?>>> groups = new LinkedHashMap<>();
    for (Object item : all) {
        Map<?, ?> row = (Map<?, ?>) item;
        groups.computeIfAbsent(
                        header.stream()
                                .map(row::get)
                                .filter(cell -> !isEdge(cell))
                                .map(cell -> value(cell, names))
                                .toList(),
                        _ -> new ArrayList<>())
                .add(row);
    }
    String text = header.stream().map(String::valueOf).collect(Collectors.joining(" | ")) + "\n"
            + groups.values().stream()
                    .map(same -> header.stream()
                                    .map(column -> value(same.getFirst().get(column), names))
                                    .collect(Collectors.joining(" | "))
                            + more(same.size(), "dòng"))
                    .collect(Collectors.joining("\n"));
    return cut(text, length);
}
```

- **Dòng 154.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `GraphText.isEdge`

*Ai gọi: [`GraphText.table`](#graphtexttable), [`GraphText.grouped`](#graphtextgrouped), [`GraphText.value`](#graphtextvalue).*

```java 173
private static boolean isEdge(Object value) {
    return value instanceof Map<?, ?> edge && edge.containsKey("label") && edge.containsKey("source");
}
```

### `GraphText.collect`

Tên của mọi đỉnh có mặt trong bảng, để cạnh cũng gọi hai đầu bằng tên.

*Ai gọi: [`GraphText.table`](#graphtexttable).*

```java 178
private void collect(Object value, Map<Object, String> names) {
    switch (value) {
        case Map<?, ?> vertex
        when vertex.containsKey("label") && vertex.containsKey("properties") && !vertex.containsKey("source") ->
            names.put(vertex.get("id"), name(vertex));
        case Map<?, ?> map -> map.values().forEach(item -> collect(item, names));
        case Collection<?> items -> items.forEach(item -> collect(item, names));
        case null, default -> {}
    }
}
```

- **Dòng 179.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `GraphText.value`

*Ai gọi: [`GraphText.graph`](#graphtextgraph), [`GraphText.table`](#graphtexttable), [`GraphText.grouped`](#graphtextgrouped).*

```java 189
private String value(Object value, Map<Object, String> names) {
    return switch (value) {
        case Map<?, ?> edge
        when isEdge(edge) ->
            end(edge, "source", names) + " -[" + edge.get("label") + properties(edge, List.of()) + "]-> "
                    + end(edge, "target", names);
        case Map<?, ?> vertex
        when vertex.containsKey("label") && vertex.containsKey("properties") ->
            !brief && told.add(vertex.get("id")) ? vertex(vertex) : called(vertex);
        case Map<?, ?> map ->
            map.entrySet().stream()
                    .map(entry -> entry.getKey() + ": " + value(entry.getValue(), names))
                    .collect(Collectors.joining(", ", "{", "}"));
        case Collection<?> items ->
            items.stream().map(item -> value(item, names)).collect(Collectors.joining(", ", "[", "]"));
        case null -> "";
        default -> write(value);
    };
}
```

- **Dòng 197.** Lần đầu gặp thì viết đủ, các lần sau chỉ gọi tên. `add` trả về false khi đã có.
- **Dòng 199.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

### `GraphText.called`

*Ai gọi: [`GraphText.graph`](#graphtextgraph), [`GraphText.value`](#graphtextvalue), [`GraphText.vertex`](#graphtextvertex).*

```java 209
private String called(Map<?, ?> vertex) {
    return "(" + vertex.get("label") + ") " + name(vertex);
}
```

### `GraphText.vertex`

*Ai gọi: [`GraphText.graph`](#graphtextgraph), [`GraphText.value`](#graphtextvalue).*

```java 213
private String vertex(Map<?, ?> vertex) {
    VertexLabel label = schema.vertexLabel(String.valueOf(vertex.get("label")));
    // Kết quả thuật toán đã lưu chỉ làm câu trả lời rối thêm. Ai hỏi đúng thứ đó thì câu truy vấn đã lấy riêng nó
    // ra.
    Stream<String> computed = ((Map<?, ?>) vertex.get("properties"))
            .keySet().stream()
                    .map(String::valueOf)
                    .filter(name -> label.property(name).isEmpty());
    List<String> known = Stream.of(label.primaryKeys().stream(), label.displayFields().stream(), computed)
            .flatMap(names -> names)
            .toList();
    return called(vertex) + properties(vertex, known);
}
```

- **Dòng 221.** [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.

### `GraphText.name`

Gọi đỉnh bằng những thuộc tính mà người dùng chọn làm tên. Tên có thể trùng nên kèm khóa chính trong ngoặc: "Trần Văn Hùng (NV02)". Loại đỉnh không có khóa chính thì khóa là ID.

*Ai gọi: [`GraphSearch.part`](#graphsearchpart), [`GraphText.graph`](#graphtextgraph), [`GraphText.collect`](#graphtextcollect), [`GraphText.called`](#graphtextcalled).*

```java 231
public String name(Map<?, ?> vertex) {
    VertexLabel label = schema.vertexLabel(String.valueOf(vertex.get("label")));
    Map<?, ?> properties = (Map<?, ?>) vertex.get("properties");
    String key = label.idStrategy() == IdStrategy.PRIMARY_KEY
            ? join(properties, label.primaryKeys())
            : shorten(vertex.get("id"));
    List<String> shown = label.displayFields();
    String name = shown.equals(label.primaryKeys()) ? "" : join(properties, shown);
    return name.isEmpty() ? key : name + " (" + key + ")";
}
```

- **Dòng 234.** `String key = label.idStrategy() == IdStrategy.PRIMARY_KEY`: Loại dùng khóa chính thì khóa chính là thứ dễ đọc nhất. Không thì lấy ID, cắt bớt cho ngắn.
- **Dòng 238.** `shown.equals(label.primaryKeys()) ? ""`: Tên hiển thị trùng khóa chính thì khỏi viết hai lần.
- **Dòng 239.** `name + " (" + key + ")"`: Ra dạng `Trần Thị An (tk001)`: AI vừa biết tên vừa có khóa để phân biệt người trùng tên.

### `GraphText.join`

*Ai gọi: [`GraphText.name`](#graphtextname).*

```java 242
private static String join(Map<?, ?> properties, List<String> keys) {
    return keys.stream()
            .map(properties::get)
            .filter(Objects::nonNull)
            .map(GraphText::shorten)
            .collect(Collectors.joining(", "));
}
```

### `GraphText.end`

*Ai gọi: [`GraphText.value`](#graphtextvalue).*

```java 250
private String end(Map<?, ?> edge, String side, Map<Object, String> names) {
    Object id = edge.get(side);
    String label = String.valueOf(edge.get(side + "_label"));
    return "(" + label + ") " + (names.containsKey(id) ? names.get(id) : key(label, id));
}
```

- **Dòng 253.** [`GraphText.key`](#graphtextkey): ID ghép từ khóa chính có số của loại đỉnh đứng trước, "5:9000104394".

### `GraphText.key`

ID ghép từ khóa chính có số của loại đỉnh đứng trước, "5:9000104394". Con số ấy không có nghĩa gì với người đọc câu trả lời.

*Ai gọi: [`GraphText.end`](#graphtextend).*

```java 260
private String key(String label, Object id) {
    String text = shorten(id);
    return spoken && schema.vertexLabel(label).idStrategy() == IdStrategy.PRIMARY_KEY
            ? text.substring(text.indexOf(':') + 1)
            : text;
}
```

### `GraphText.properties`

*Ai gọi: [`GraphText.value`](#graphtextvalue), [`GraphText.vertex`](#graphtextvertex).*

```java 267
private String properties(Map<?, ?> element, Collection<String> without) {
    String text = ((Map<?, ?>) element.get("properties"))
            .entrySet().stream()
                    .filter(entry -> !without.contains(String.valueOf(entry.getKey())))
                    .map(entry -> entry.getKey() + ": " + write(entry.getValue()))
                    .collect(Collectors.joining(", "));
    return text.isEmpty() ? "" : " {" + text + "}";
}
```

### `GraphText.write`

*Ai gọi: [`GraphText.value`](#graphtextvalue), [`GraphText.properties`](#graphtextproperties).*

```java 276
private String write(Object value) {
    if (spoken && value instanceof String text) {
        return shorten(DATE.matcher(text).replaceFirst("$3/$2/$1 $4").replace(MIDNIGHT, ""));
    }
    if (!spoken || !(value instanceof Number number) || Math.abs(number.doubleValue()) < LONG_NUMBER) {
        return shorten(value);
    }
    NumberFormat format = NumberFormat.getInstance(VIETNAMESE);
    format.setMaximumFractionDigits(6);
    return format.format(number);
}
```

- **Dòng 283.** `NumberFormat.getInstance(VIETNAMESE)`: Số và ngày viết kiểu Việt Nam, vì mô hình sẽ chép nguyên vào câu trả lời.

### `GraphText.shorten`

*Ai gọi: [`GraphText.name`](#graphtextname), [`GraphText.join`](#graphtextjoin), [`GraphText.key`](#graphtextkey), [`GraphText.write`](#graphtextwrite).*

```java 288
private static String shorten(Object value) {
    String text = String.valueOf(value).replaceAll("\\s+", " ");
    return text.length() <= LONGEST_VALUE ? text : text.substring(0, LONGEST_VALUE) + "…";
}
```

### `GraphText.cut`

Cắt ở cuối một dòng, và nói rõ là đã cắt.

*Ai gọi: [`AnswerSource.cut`](#answersourcecut), [`GraphText.graph`](#graphtextgraph), [`GraphText.table`](#graphtexttable), [`GraphText.grouped`](#graphtextgrouped). Kiểm thử gọi thẳng: `AnswerSourceTest`.*

```java 294
static String cut(String text, int length) {
    String all = text.strip();
    if (all.length() <= length) {
        return all;
    }
    int line = all.lastIndexOf('\n', length);
    return all.substring(0, line > 0 ? line : length) + "\n" + MORE;
}
```

- **Dòng 299.** `int line = all.lastIndexOf('\n', length);`: Cắt ở cuối dòng, không cắt giữa một cái tên.

### `GraphText.GraphText`

```java 55
private GraphText(Schema schema, int rows, int length, boolean spoken, boolean brief) {
    this.schema = schema;
    this.rows = rows;
    this.length = length;
    this.spoken = spoken;
    this.brief = brief;
}
```

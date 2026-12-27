# Viết câu truy vấn từ câu hỏi

Thuộc module [`ai`](../ai.md).

Trang này có 11 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AskController.java`](#askcontrollerjava) | Controller | Hỏi bằng lời, nhận về câu Cypher hoặc Gremlin. |
| [`EntityLinker.java`](#entitylinkerjava) | Bean | Tìm xem câu hỏi nhắc tới đỉnh nào có thật (*Entity Linking*). |
| [`QueryWriter.java`](#querywriterjava) | Service | Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời. |
| [`ValueSamples.java`](#valuesamplesjava) | Bean | Vài giá trị có thật của các thuộc tính chữ. |
| [`GeneralQuestion.java`](#generalquestionjava) | Lớp | Câu hỏi chung về một hai cái tên, như "Nguyễn Thị Thu liên quan đến những gì" hay "anh An với chị Bình có quan hệ gì không". |
| [`LinkedQuestion.java`](#linkedquestionjava) | Record | Câu hỏi sau khi đã nhận ra những cái tên có thật trong đồ thị. |
| [`MisplacedPath.java`](#misplacedpathjava) | Lớp | Sửa ba kiểu viết sai chỗ mà mô hình nhỏ hay mắc. |
| [`OneStepQuestion.java`](#onestepquestionjava) | Lớp | Câu hỏi đi đúng một bước từ một cái tên có thật: "Nguyễn Thị Thu làm việc ở đâu", "ai làm ở Công ty Đất Lành", "Nguyễn Thị Thu bao nhiêu tuổi". |
| [`QuotedNames.java`](#quotednamesjava) | Lớp | Bọc dấu ` cho những tên trong câu Cypher có khoảng trắng, gạch ngang hay ký tự lạ, như `nhân vật`. |
| [`SchemaExamples.java`](#schemaexamplesjava) | Lớp | Vài câu Cypher mẫu viết bằng chính các loại của đồ thị đang hỏi. |
| [`SchemaText.java`](#schematextjava) | Lớp | Viết schema thành chữ cho mô hình đọc. |

## `AskController.java`

*Controller, 128 dòng, `ai/ask/web/AskController.java`.*

Hỏi bằng lời, nhận về câu Cypher hoặc Gremlin. Ở đây chỉ viết câu; chạy hay không là do người dùng.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring MVC: `ResponseEntity` (câu trả lời kèm mã và phần đầu), `SseEmitter` (gửi dần từng mẩu về trình duyệt).

**Dùng của dự án:** [`QueryWriter`](#querywriterjava), [`QueryWriter.Prepared`](#querywriterjava), [`QueryWriter.Repair`](#querywriterjava), [`QueryWriter.Written`](#querywriterjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`Allow`](../auth/hop-dong.md#allowjava), [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`PermissionService`](../auth/hop-dong.md#permissionservicejava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`Language`](../query/hop-dong.md#languagejava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava), [`EventStream`](../web/http.md#eventstreamjava).

### Khai báo

```java 36
@RestController
@RequestMapping(ApiPaths.GRAPH + "/text2gql")
class AskController {
    private static final Duration LIMIT = Duration.ofMinutes(10);

    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final QueryWriter writer;
    private final AiGateway aiGateway;

    AskController(GraphCatalog graphs, PermissionService permissions, QueryWriter writer, AiGateway aiGateway) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.writer = writer;
        this.aiGateway = aiGateway;
    }
```

- **Dòng 36.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 37.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/text2gql"`.
- **Dòng 39.** `LIMIT`: một khoảng thời gian. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 41.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 42.** `permissions`: [`PermissionService`](../auth/hop-dong.md#permissionservicejava). Người hiện tại được làm gì.
- **Dòng 43.** `writer`: [`QueryWriter`](#querywriterjava). Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời.
- **Dòng 44.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 46.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 47.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AskController.Form`

```java 53
record Form(String question, String language, Repair repair) {
```

- **Dòng 53.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AskController.Form.parsed`

*Ai gọi: [`AskController.write`](#askcontrollerwrite), [`AskController.stream`](#askcontrollerstream).*

```java 54
Language parsed() {
    return switch (language == null ? "" : language.toLowerCase(Locale.ROOT)) {
        case "cypher" -> Language.CYPHER;
        case "", "gremlin" -> Language.GREMLIN;
        default -> throw bad("Không có ngôn ngữ truy vấn '%s'", language);
    };
}
```

- **Dòng 55.** `toLowerCase` của `String`: đổi về chữ thường. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 58.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AskController.config`

Giao diện hỏi ở đây để biết có cho hỏi bằng lời hay không.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/text2gql/config`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 64
@Allow.GraphReader
@GetMapping("/config")
Object config(@PathVariable String space, @PathVariable String graph) {
    boolean allowed = permissions.runs(space, graph);
    Optional<String> model =
            allowed && aiGateway.obstacle(ModelPurpose.QUERY, Sends.SCHEMA).isEmpty()
                    ? aiGateway.name(ModelPurpose.QUERY)
                    : Optional.empty();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("available", model.isPresent());
    // Không cho từng người nhập khóa riêng: khóa dịch vụ chỉ do quản trị viên giữ.
    view.put("custom_available", false);
    view.put("model", model.orElse(null));
    view.put("reason", model.isPresent() ? null : reasonUnavailable(allowed));
    return view;
}
```

- **Dòng 64.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 65.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/config`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 66.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 69.** Giao diện hỏi trước để biết có nên hiện ô "hỏi bằng lời" không. `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 70.** [`AiGateway.name`](cai-dat.md#aigatewayname): Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật.
- **Dòng 71.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 73.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 76.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `AskController.reasonUnavailable`

*Ai gọi: [`AskController.config`](#askcontrollerconfig).*

```java 81
private static String reasonUnavailable(boolean allowed) {
    return allowed ? "not_configured" : "authentication_required";
}
```

### `AskController.write`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/text2gql`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 85
@Audit("Nhờ AI viết câu truy vấn")
@Allow.GraphRunner
@PostMapping
Object write(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    long start = System.nanoTime();
    Graph target = graphs.get(space, graph);
    Language language = form.parsed();
    Prepared prepared = writer.prepare(target, language, form.question(), form.repair());
    Written written = writer.write(target, language, prepared, _ -> {});
    return view(written, Duration.ofNanos(System.nanoTime() - start).toMillis());
}
```

- **Dòng 85.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhờ AI viết câu truy vấn".
- **Dòng 86.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 87.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 88.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 89.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.
- **Dòng 92.** [`QueryWriter.prepare`](#querywriterprepare): Đọc câu hỏi.
- **Dòng 94.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây.

### `AskController.stream`

Như trên, nhưng gửi dần câu truy vấn ngay khi mô hình đang viết.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/text2gql/stream`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 98
@Audit("Nhờ AI viết câu truy vấn")
@Allow.GraphRunner
@PostMapping("/stream")
ResponseEntity<SseEmitter> stream(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
    Graph target = graphs.get(space, graph);
    Language language = form.parsed();
    // Soạn ở đây chứ không ở luồng riêng, để câu hỏi trống hay chưa bật mô hình được báo bằng mã lỗi HTTP như
    // thường.
    Prepared prepared = writer.prepare(target, language, form.question(), form.repair());
    aiGateway.check(ModelPurpose.QUERY, Sends.SCHEMA);
    return EventStream.open(LIMIT, out -> CurrentUser.carry(() -> sendQuery(out, target, language, prepared)));
}
```

- **Dòng 98.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Nhờ AI viết câu truy vấn".
- **Dòng 99.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 100.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/stream`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 106.** Tách "soạn" khỏi "viết". Phần dễ lỗi (câu trống, chưa bật mô hình) làm trước khi mở luồng gửi.
- **Dòng 107.** [`AiGateway.check`](cai-dat.md#aigatewaycheck): Báo lỗi nếu chưa làm được việc này.
- **Dòng 108.** [`EventStream.open`](../web/http.md#eventstreamopen): Trả lời ngay, rồi làm việc trên một luồng riêng. [`CurrentUser.carry`](../auth/hop-dong.md#currentusercarry): Việc này chạy trên luồng khác nhưng vẫn là của người hiện tại. [`AskController.sendQuery`](#askcontrollersendquery): Chạy ở luồng riêng của lần gửi dần, dưới tên người đã hỏi.

### `AskController.sendQuery`

Chạy ở luồng riêng của lần gửi dần, dưới tên người đã hỏi.

*Ai gọi: [`AskController.stream`](#askcontrollerstream).*

```java 112
private Written sendQuery(EventStream out, Graph target, Language language, Prepared prepared) {
    out.send("waiting", Map.of());
    Written written = writer.write(target, language, prepared, text -> out.send("delta", Map.of("text", text)));
    out.send("result", view(written, out.elapsed()));
    return written;
}
```

- **Dòng 113.** [`EventStream.send`](../web/http.md#eventstreamsend): Gửi một phần. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 115.** [`EventStream.elapsed`](../web/http.md#eventstreamelapsed): Số mili giây từ lúc bắt đầu.

### `AskController.view`

*Ai gọi: [`AskController.write`](#askcontrollerwrite), [`AskController.sendQuery`](#askcontrollersendquery).*

```java 119
private static Map<String, Object> view(Written written, long duration) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("query", written.query());
    view.put("valid", written.valid());
    view.put("language", written.language().task());
    view.put("error", written.error());
    view.put("duration_ms", duration);
    return view;
}
```

- **Dòng 123.** [`Language.task`](../query/hop-dong.md#languagetask): Tên loại tác vụ khi câu chạy ở nền.

## `EntityLinker.java`

*Bean, 122 dòng, `ai/ask/application/EntityLinker.java`.*

Tìm xem câu hỏi nhắc tới đỉnh nào có thật (*Entity Linking*). Mô hình chỉ đọc chữ, nên thấy "nguyễn thị thu liên quan đến những gì" thì không biết người được hỏi tên là Thu hay Thu Liên; còn đồ thị thì biết có ai tên như thế.

Tìm tên người, tên vật có thật trong câu hỏi. "nguyễn thị thu liên quan đến những gì": tên là "Thu" hay "Thu Liên"? Chỉ đồ thị mới biết.

**Mượn từ thư viện**

- Chữ theo ngôn ngữ: `Normalizer` (tách chữ và dấu, để bỏ dấu).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `BitSet` (dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `TreeMap` (bảng tra luôn sắp theo khóa).
- Mẫu chữ: `MatchResult` (một chỗ khớp với mẫu), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`LinkedQuestion`](#linkedquestionjava), [`LinkedQuestion.LinkedName`](#linkedquestionjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`VertexSearch`](../query/hop-dong.md#vertexsearchjava), [`VertexSearch.Named`](../query/hop-dong.md#vertexsearchjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 25
@Component
public class EntityLinker {
    /** Tên dài nhất, tính bằng từ. */
    private static final int LONGEST = 8;
    /** Câu hỏi dài thì chỉ tìm tên trong chừng này từ đầu. */
    private static final int LOOK_AT = 40;
    /** Số ngắn hơn thì thường là số lượng hoặc năm, không phải mã. */
    private static final int SHORTEST_CODE = 5;

    private static final String INNER = "[\\p{L}\\p{M}\\p{N}]";
    private static final Pattern WORD = Pattern.compile(INNER + "(?:[^\\s,;:!?()\\[\\]{}\"'“”‘’…]*" + INNER + ")?");
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 35.** `WORD`: mẫu chữ đã biên dịch. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 39.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 40.** `vertices`: [`VertexSearch`](../query/hop-dong.md#vertexsearchjava). Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn.

### `EntityLinker.Span`

```java 37
private record Span(int first, int last, int start, int end, String text) {}
```

### `EntityLinker.in`

Tìm bằng quyền của người đang hỏi, nên không lộ đỉnh nào họ không được xem.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 48
LinkedQuestion in(Graph graph, String question) {
    String text =
            Normalizer.normalize(question, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
    List<Span> spans = spans(text);
    if (spans.isEmpty()) {
        return new LinkedQuestion(List.of(), text);
    }
    try {
        return chosen(
                text,
                spans,
                runner.readNow(
                        graph,
                        "Tìm tên trong câu hỏi: " + text,
                        view -> vertices.mentioned(
                                view, spans.stream().map(Span::text).collect(Collectors.toSet()))));
    } catch (DomainException e) {
        // Không tra được tên thì mô hình viết kém chính xác hơn, nhưng vẫn viết được.
        return new LinkedQuestion(List.of(), text);
    }
}
```

- **Dòng 50.** `Normalizer.normalize(question, Normalizer.Form.NFC)`: Chữ `ế` có thể gõ thành một ký tự hoặc ba. Đưa về một dạng để so được. `replaceAll` của `String`: thay mọi chỗ khớp mẫu. `strip` của `String`: bỏ dấu cách ở hai đầu. `normalize` của `Normalizer`: tách chữ có dấu thành chữ và dấu riêng, để bỏ dấu.
- **Dòng 51.** [`EntityLinker.spans`](#entitylinkerspans): Mọi cụm từ liền nhau có thể là một cái tên, cụm dài đứng trước.
- **Dòng 53.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 56.** [`EntityLinker.chosen`](#entitylinkerchosen): Cụm dài được nhận trước: có cả "Thu" lẫn "Thu Hà" thì "Thu Hà" mới là tên người hỏi muốn nói.
- **Dòng 59.** [`ExecutionService.readNow`](../execution/hop-dong.md#executionservicejava): Như `runNow`, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi.
- **Dòng 62.** [`VertexSearch.mentioned`](../query/hop-dong.md#vertexsearchjava): Trong những cụm từ này, cụm nào là trọn tên hoặc mã của một đỉnh, thuộc loại nào cũng được.
- **Dòng 63.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `toSet` của `Collectors`: gom thành tập hợp không trùng. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 64.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `EntityLinker.spans`

Mọi cụm từ liền nhau có thể là một cái tên, cụm dài đứng trước.

Câu 8 từ thì có 36 cụm. Tra tất cả trong **một** lần đọc, dùng chỉ mục.

*Ai gọi: [`EntityLinker.in`](#entitylinkerin).*

```java 71
private static List<Span> spans(String text) {
    List<MatchResult> words = WORD.matcher(text).results().limit(LOOK_AT).toList();
    List<Span> spans = new ArrayList<>();
    for (int length = Math.min(LONGEST, words.size()); length > 0; length--) {
        for (int first = 0; first + length <= words.size(); first++) {
            int start = words.get(first).start();
            int end = words.get(first + length - 1).end();
            String span = text.substring(start, end);
            if (span.length() >= SHORTEST_CODE || !span.chars().allMatch(Character::isDigit)) {
                spans.add(new Span(first, first + length - 1, start, end, span));
            }
        }
    }
    return spans;
}
```

- **Dòng 72.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 74.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 79.** `chars` của `String`: đi qua từng ký tự.

### `EntityLinker.chosen`

Cụm dài được nhận trước: có cả "Thu" lẫn "Thu Hà" thì "Thu Hà" mới là tên người hỏi muốn nói.

*Ai gọi: [`EntityLinker.in`](#entitylinkerin).*

```java 88
private static LinkedQuestion chosen(String text, List<Span> spans, Map<String, List<Named>> mentioned) {
    BitSet taken = new BitSet();
    Map<Integer, Span> chosen = new TreeMap<>();
    for (Span span : spans) {
        if (!taken.get(span.first(), span.last() + 1).isEmpty()
                || !sure(span, mentioned.getOrDefault(span.text(), List.of()))) {
            continue;
        }
        taken.set(span.first(), span.last() + 1);
        chosen.put(span.first(), span);
    }
    StringBuilder rest = new StringBuilder();
    int copied = 0;
    for (Span span : chosen.values()) {
        rest.append(text, copied, span.start()).append(LinkedQuestion.GAP);
        copied = span.end();
    }
    return new LinkedQuestion(
            chosen.values().stream()
                    .map(span -> new LinkedName(span.text(), mentioned.get(span.text())))
                    .toList(),
            rest.append(text.substring(copied)).toString());
}
```

- **Dòng 91.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 92.** `!taken.get(span.first(), span.last() + 1).isEmpty()`: Cụm này đè lên cụm đã nhận thì bỏ. `BitSet.get(từ, tới)` lấy ra một đoạn.
- **Dòng 93.** [`EntityLinker.sure`](#entitylinkersure): Một từ đứng riêng thì phải viết y như trong dữ liệu mới chắc là tên: "liên" trong "liên quan" không phải là người tên Liên. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 94.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 96.** `set` của `BitSet`: đánh dấu số này là "có".
- **Dòng 102.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `EntityLinker.sure`

Một từ đứng riêng thì phải viết y như trong dữ liệu mới chắc là tên: "liên" trong "liên quan" không phải là người tên Liên.

*Ai gọi: [`EntityLinker.chosen`](#entitylinkerchosen).*

```java 116
private static boolean sure(Span span, List<Named> found) {
    return !found.isEmpty()
            && (span.first() < span.last()
                    || span.text().chars().anyMatch(Character::isDigit)
                    || found.stream().anyMatch(named -> span.text().equals(named.name())));
}
```

- **Dòng 120.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. [`VertexSearch.Named.name`](../query/hop-dong.md#vertexsearchnamedname): Tên, viết như trong dữ liệu.

### `EntityLinker.runner`

```java 39
private final ExecutionService runner;
```

### `EntityLinker.vertices`

```java 40
private final VertexSearch vertices;
```

### `EntityLinker.EntityLinker`

```java 42
EntityLinker(ExecutionService runner, VertexSearch vertices) {
    this.runner = runner;
    this.vertices = vertices;
}
```

## `QueryWriter.java`

*Service, 242 dòng, `ai/ask/application/QueryWriter.java`.*

Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời. Câu viết ra chỉ được đọc, và được kiểm tra trước khi đưa cho ai dùng.

Từ câu hỏi tiếng Việt ra câu Cypher. Có ba đường, thử từ rẻ tới đắt:

| Đường | Khi nào | Nhanh chậm |
|---|---|---|
| [`GeneralQuestion`](#generalquestionjava) | "An liên quan đến những gì" | Máy chủ tự viết, có ngay |
| [`OneStepQuestion`](#onestepquestionjava) | "An làm ở đâu" | Máy chủ tự viết, có ngay |
| Mô hình | Mọi câu còn lại | Phải chờ mô hình |

Câu nào cũng được **kiểm tra cú pháp và schema** trước khi đưa ra, và chỉ được đọc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`GeneralQuestion`](#generalquestionjava), [`LinkedQuestion`](#linkedquestionjava), [`MisplacedPath`](#misplacedpathjava), [`OneStepQuestion`](#onestepquestionjava), [`QuotedNames`](#quotednamesjava), [`SchemaExamples`](#schemaexamplesjava), [`SchemaText`](#schematextjava), [`AiOptions`](cai-dat.md#aioptionsjava), [`ModelPurpose`](cai-dat.md#modelpurposejava), [`Prompt`](cai-dat.md#promptjava), [`AiGateway`](cai-dat.md#aigatewayjava), [`AiGateway.Request`](cai-dat.md#aigatewayjava), [`AiGateway.Sends`](cai-dat.md#aigatewayjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`GraphQueries`](../query/hop-dong.md#graphqueriesjava), [`GraphQueries.Example`](../query/hop-dong.md#graphqueriesjava), [`Language`](../query/hop-dong.md#languagejava), [`Query`](../query/hop-dong.md#queryjava), [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava), [`Schema`](../schema/kieu.md#schemajava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`ErrorCode`](../shared/chung.md#errorcodejava).

### Khai báo

```java 44
@Service
public class QueryWriter {
    private static final int LONGEST_QUESTION = 4_000;
    private static final int LONGEST_QUERY = 10_000;
    private static final int EXAMPLES = 5;
    private static final Pattern FENCED = Pattern.compile("```[\\w-]*\\s*\\n?(.*?)(?:```|$)", Pattern.DOTALL);
```

- **Dòng 44.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 49.** `private static final Pattern FENCED`: Dặn "chỉ trả về câu lệnh" thì mô hình vẫn hay bọc trong ba dấu nháy ngược. Lấy phần bên trong.
- **Dòng 70.** `aiGateway`: [`AiGateway`](cai-dat.md#aigatewayjava). Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây.
- **Dòng 71.** `options`: [`AiOptions`](cai-dat.md#aioptionsjava). Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không.
- **Dòng 72.** `schemas`: [`SchemaCatalog`](../schema/hop-dong.md#schemacatalogjava). Schema của từng đồ thị.
- **Dòng 73.** `queries`: [`GraphQueries`](../query/hop-dong.md#graphqueriesjava). Chạy câu Gremlin và Cypher.
- **Dòng 74.** `values`: [`ValueSamples`](#valuesamplesjava). Vài giá trị có thật của các thuộc tính chữ.
- **Dòng 75.** `names`: [`EntityLinker`](#entitylinkerjava). Tìm xem câu hỏi nhắc tới đỉnh nào có thật (*Entity Linking*).

### `QueryWriter.Written`

Câu vừa viết.

- `valid`: câu đúng cú pháp, đúng schema và chỉ đọc
- `error`: vì sao chưa dùng được, null nếu dùng được

```java 57
public record Written(String query, boolean valid, Language language, String error) {}
```

### `QueryWriter.Repair`

Lần viết trước bị lỗi gì, để mô hình viết lại.

```java 60
public record Repair(String query, String error) {}
```

### `QueryWriter.Prepared`

Một câu hỏi đã đọc xong.

- `known`: câu truy vấn máy chủ tự viết được, null nếu phải nhờ mô hình
- `request`: những gì sẽ gửi cho mô hình, null nếu không cần nhờ

```java 68
public record Prepared(String known, Request request) {}
```

- **Dòng 68.** `String known, Request request`: Luôn có đúng một trong hai. Hoặc máy chủ đã viết được, hoặc có sẵn thứ cần gửi cho mô hình.

### `QueryWriter.prepare`

Đọc câu hỏi. Câu nào máy chủ tự viết được thì viết luôn; còn lại thì soạn sẵn những gì sẽ gửi cho mô hình. Mô hình chỉ biết phần schema mà người đang hỏi được xem, và vài giá trị có thật nếu quản trị viên cho gửi dữ liệu.

*Ai gọi: [`QueryWriter.write`](#querywriterwrite-2), [`AskController.write`](#askcontrollerwrite), [`AskController.stream`](#askcontrollerstream).*

```java 96
public Prepared prepare(Graph graph, Language language, String question, Repair repair) {
    check(question != null && !question.isBlank(), "Chưa có câu hỏi");
    check(question.length() <= LONGEST_QUESTION, "Câu hỏi dài tối đa %d ký tự", LONGEST_QUESTION);
    check(language == Language.CYPHER || language == Language.GREMLIN, "Chỉ viết được câu Cypher hoặc Gremlin");
    LinkedQuestion reading = names.in(graph, question);
    Schema schema = schemas.seen(graph);
    Optional<String> known = language == Language.CYPHER && repair == null
            ? GeneralQuestion.answer(reading).or(() -> OneStepQuestion.answer(reading, schema))
            : Optional.empty();
    if (known.isPresent()) {
        return new Prepared(known.get(), null);
    }
    boolean shared = aiGateway.obstacle(ModelPurpose.QUERY, Sends.DATA).isEmpty();
    Map<String, Map<String, List<String>>> samples = shared ? values.of(graph) : Map.of();
    String instructions = String.join(
                    "\n\n",
                    options.prompt(Prompt.QUERY),
                    AiOptions.text(language.name().toLowerCase(Locale.ROOT)),
                    "# Schema của đồ thị\n\n" + SchemaText.write(schema, samples),
                    language == Language.CYPHER ? SchemaExamples.write(schema, samples, question) : "")
            .strip();
    StringBuilder ask = new StringBuilder();
    // Câu đã lưu thường chứa tên người, số điện thoại… nên cũng là dữ liệu, chưa được phép thì không gửi.
    List<Example> examples = shared ? examples(graph, language, question) : List.of();
    if (!examples.isEmpty()) {
        ask.append("Vài câu người dùng này đã lưu, có thể tham khảo:\n\n");
        examples.forEach(example -> ask.append("// ")
                .append(example.name())
                .append('\n')
                .append(example.content().strip())
                .append("\n\n"));
    }
    ask.append("Câu hỏi: ").append(question.strip());
    if (shared && !reading.names().isEmpty()) {
        ask.append("\n\nTên trong câu hỏi, đã tra thấy trong dữ liệu:").append(found(reading));
    }
    if (repair != null) {
        ask.append("\n\nLần trước bạn đã viết:\n")
                .append(cut(repair.query()))
                .append("\n\nCâu đó không dùng được. Lỗi: ")
                .append(cut(repair.error()))
                .append("\nHãy viết lại cho đúng.");
    }
    return new Prepared(
            null,
            new Request(ModelPurpose.QUERY, shared ? Sends.DATA : Sends.SCHEMA, instructions, ask.toString()));
}
```

- **Dòng 97.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 100.** [`EntityLinker.in`](#entitylinkerin): Tìm bằng quyền của người đang hỏi, nên không lộ đỉnh nào họ không được xem.
- **Dòng 101.** [`SchemaCatalog.seen`](../schema/hop-dong.md#schemacatalogjava): Phần schema người hiện tại được biết.
- **Dòng 103.** `or` của `Optional`: không có thì thử cách khác. [`GeneralQuestion.answer`](#generalquestionanswer): Câu Cypher trả lời được câu hỏi này. [`OneStepQuestion.answer`](#onestepquestionanswer): Câu Cypher trả lời được câu hỏi này.
- **Dòng 108.** Quản trị viên có cho gửi dữ liệu thật cho mô hình này không. Không thì chỉ gửi cấu trúc, và mọi giá trị mẫu đều bị bỏ.
- **Dòng 109.** [`ValueSamples.of`](#valuesamplesof): Tên loại, rồi tên thuộc tính.
- **Dòng 110.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 112.** [`AiOptions.prompt`](cai-dat.md#aioptionsprompt): Lời dặn đang dùng.
- **Dòng 113.** [`AiOptions.text`](cai-dat.md#aioptionstext): Một đoạn chữ viết sẵn cho mô hình, nằm trong thư mục `ai` của chương trình.
- **Dòng 119.** [`QueryWriter.examples`](#querywriterexamples): Những câu đã lưu có tên giống câu hỏi nhất, tính theo số từ trùng nhau.
- **Dòng 122.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 130.** [`QueryWriter.found`](#querywriterfound): Mỗi tên một dòng, nói rõ nó nằm ở đâu.
- **Dòng 132.** `if (repair != null) {`: Lần trước viết sai thì gửi kèm câu cũ và câu báo lỗi. Mô hình sửa theo lỗi tốt hơn là viết lại từ đầu.

### `QueryWriter.found`

Mỗi tên một dòng, nói rõ nó nằm ở đâu. Mô hình không phải đoán tên bắt đầu và kết thúc ở chữ nào.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 145
private static String found(LinkedQuestion reading) {
    return reading.names().stream()
            .map(name -> "\n- \"" + name.text() + "\" là "
                    + name.vertices().stream()
                            .map(named -> (named.property() == null ? "ID" : named.property()) + " của "
                                    + named.vertex().label())
                            .distinct()
                            .collect(Collectors.joining(", hoặc là ")))
            .collect(Collectors.joining());
}
```

- **Dòng 151.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 152.** `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `QueryWriter.write`

*Ai gọi: [`QueryWriter.write`](#querywriterwrite-2), [`AskController.write`](#askcontrollerwrite), [`AskController.sendQuery`](#askcontrollersendquery).*

```java 156
public Written write(Graph graph, Language language, Prepared prepared, Consumer<String> onText) {
    if (prepared.known() != null) {
        onText.accept(prepared.known());
    }
    String query = prepared.known() != null ? prepared.known() : clean(aiGateway.write(prepared.request(), onText));
    if (language == Language.CYPHER) {
        query = QuotedNames.fix(query, schemas.seen(graph));
    }
    String error = null;
    if (query.lines().allMatch(line -> line.isBlank() || line.strip().startsWith("//"))) {
        error = query.replaceAll("(?m)^\\s*//\\s*", "").strip();
        query = "";
    } else if (query.length() > LONGEST_QUERY) {
        error = "Câu truy vấn dài quá %d ký tự".formatted(LONGEST_QUERY);
        query = "";
    } else {
        try {
            query = verified(graph, language, query);
        } catch (DomainException e) {
            // Hết lượt chạy thì không phải lỗi của câu.
            if (e.code() == ErrorCode.BUSY) {
                throw e;
            }
            error = e.getMessage();
        }
    }
    return new Written(query, error == null, language, error);
}
```

- **Dòng 160.** [`QueryWriter.clean`](#querywriterclean): Mô hình hay bọc câu trong dấu ``` và viết thêm lời dẫn, dù đã dặn đừng. [`AiGateway.write`](cai-dat.md#aigatewaywrite): Hỏi mô hình và nhận về chữ.
- **Dòng 161.** `if (language == Language.CYPHER) {`: Tự thêm dấu bọc cho tên có dấu cách.
- **Dòng 165.** `line.strip().startsWith("//")`: Lời dặn bảo mô hình: không viết được thì trả lời bằng ghi chú giải thích. Toàn ghi chú nghĩa là "không viết được". `allMatch` của `Stream`: có phải tất cả đều thỏa không. `lines` của `String`: đi qua từng dòng chữ.
- **Dòng 169.** `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.
- **Dòng 176.** `if (e.code() == ErrorCode.BUSY) {`: Máy chủ đang bận thì đừng đổ lỗi cho câu.

### `QueryWriter.verified`

*Ai gọi: [`QueryWriter.write`](#querywriterwrite).*

```java 185
private String verified(Graph graph, Language language, String query) {
    try {
        return queries.verify(graph, new Query(language, query, null)).text();
    } catch (DomainException e) {
        String moved = language == Language.CYPHER ? MisplacedPath.fix(query) : query;
        if (moved.equals(query)) {
            throw e;
        }
        try {
            return queries.verify(graph, new Query(language, moved, null)).text();
        } catch (DomainException _) {
            throw e;
        }
    }
}
```

- **Dòng 187.** [`GraphQueries.verify`](../query/hop-dong.md#graphqueriesjava): Xem câu do AI viết mà không chạy.
- **Dòng 189.** Câu hỏng thì thử tự chữa trước khi gọi mô hình lần nữa.
- **Dòng 195.** `} catch (DomainException _) {`: Chữa rồi vẫn hỏng thì báo lỗi của câu **gốc**, vì người dùng nhìn thấy câu gốc. Dấu `_` là "có biến này nhưng không dùng".

### `QueryWriter.write (2)`

Viết một câu, câu chưa dùng được thì cho mô hình sửa một lần.

Viết, sai thì sửa một lần. Chỉ một lần: đã thử hai lần mà sai thì lần ba thường cũng sai.

*Ai gọi: [`AnswerService.byQuery`](tra-loi.md#answerservicebyquery). Kiểm thử gọi thẳng: `AskTest`.*

```java 202
public Written write(Graph graph, Language language, String question) {
    Written first = write(graph, language, prepare(graph, language, question, null), _ -> {});
    if (first.valid() || first.query().isEmpty()) {
        return first;
    }
    return write(
            graph, language, prepare(graph, language, question, new Repair(first.query(), first.error())), _ -> {});
}
```

- **Dòng 203.** [`QueryWriter.prepare`](#querywriterprepare): Đọc câu hỏi.

### `QueryWriter.examples`

Những câu đã lưu có tên giống câu hỏi nhất, tính theo số từ trùng nhau.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 212
private List<Example> examples(Graph graph, Language language, String question) {
    Set<String> wanted = WordTokenizer.of(question);
    record Scored(Example example, double score) {}
    return queries.examples(graph, language).stream()
            .map(example -> {
                Set<String> words = WordTokenizer.of(example.name());
                long same = words.stream().filter(wanted::contains).count();
                return new Scored(
                        example, words.isEmpty() ? 0 : (double) same / (words.size() + wanted.size() - same));
            })
            .filter(scored -> scored.score() > 0)
            .sorted(Comparator.comparingDouble(Scored::score).reversed())
            .limit(EXAMPLES)
            .map(Scored::example)
            .toList();
}
```

- **Dòng 215.** [`GraphQueries.examples`](../query/hop-dong.md#graphqueriesjava): Những câu người hiện tại đã lưu cho đồ thị này, mới đứng trước.
- **Dòng 216.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 218.** `count` của `Stream`: đếm.
- **Dòng 220.** `(double) same / (words.size() + wanted.size() - same)`: Hệ số Jaccard, như trong [`CommonNeighbors`](../algorithm/tu-vai-dinh.md#commonneighborsjava): số từ chung chia cho tổng số từ khác nhau.
- **Dòng 222.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 223.** `sorted` của `Stream`: sắp thứ tự. `reversed` của `Comparator`: đảo chiều sắp. `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.

### `QueryWriter.clean`

Mô hình hay bọc câu trong dấu ``` và viết thêm lời dẫn, dù đã dặn đừng.

*Ai gọi: [`QueryWriter.write`](#querywriterwrite).*

```java 230
private static String clean(String text) {
    Matcher fenced = FENCED.matcher(text);
    return (fenced.find() ? fenced.group(1) : text)
            .strip()
            .replaceAll("(?<!;);++$", "")
            .strip();
}
```

- **Dòng 232.** `find` của `Matcher`: tìm chỗ khớp kế tiếp. `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.

### `QueryWriter.cut`

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 238
private static String cut(String text) {
    String value = text == null ? "" : text;
    return value.length() <= LONGEST_QUERY ? value : value.substring(0, LONGEST_QUERY);
}
```

### `QueryWriter.aiGateway`

```java 70
private final AiGateway aiGateway;
```

### `QueryWriter.options`

```java 71
private final AiOptions options;
```

### `QueryWriter.schemas`

```java 72
private final SchemaCatalog schemas;
```

### `QueryWriter.queries`

```java 73
private final GraphQueries queries;
```

### `QueryWriter.values`

```java 74
private final ValueSamples values;
```

### `QueryWriter.names`

```java 75
private final EntityLinker names;
```

### `QueryWriter.QueryWriter`

```java 77
QueryWriter(
        AiGateway aiGateway,
        AiOptions options,
        SchemaCatalog schemas,
        GraphQueries queries,
        ValueSamples values,
        EntityLinker names) {
    this.aiGateway = aiGateway;
    this.options = options;
    this.schemas = schemas;
    this.queries = queries;
    this.values = values;
    this.names = names;
}
```

## `ValueSamples.java`

*Bean, 102 dòng, `ai/ask/application/ValueSamples.java`.*

Vài giá trị có thật của các thuộc tính chữ. Chỉ nhìn tên thuộc tính thì mô hình không biết "kỹ sư" nằm ở chức vụ hay ở vai trò, và cũng không biết dữ liệu viết "đang chạy" hay "Đang thực hiện".

Người dùng hỏi "ai là kỹ sư?". Mô hình biết đồ thị có thuộc tính `chức_vụ` và `vai_trò`, nhưng chữ "kỹ sư" nằm ở đâu? Đưa kèm vài giá trị thật thì nó khỏi đoán.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `TreeSet` (tập hợp luôn sắp thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Element`](../graphdata/kieu.md#elementjava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`Label`](../schema/kieu.md#labeljava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 25
@Component
public class ValueSamples {
    /** Schema có nhiều loại hơn thì thôi, vì lời dặn sẽ quá dài. */
    private static final int LABELS = 40;

    private static final int LOOK_AT = 200;
    /** Ít giá trị khác nhau thì là một danh mục, đáng kể ra hết. */
    private static final int CATEGORY = 12;

    private static final int EXAMPLES = 2;
    private static final int LONGEST = 40;

    private final ExecutionService runner;

    ValueSamples(ExecutionService runner) {
        this.runner = runner;
    }
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 37.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.

### `ValueSamples.of`

Tên loại, rồi tên thuộc tính. Đọc bằng quyền của người đang hỏi, nên không lộ thứ họ không được xem.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare), [`TextExtractor.instructions`](rut-trich.md#textextractorinstructions).*

```java 44
public Map<String, Map<String, List<String>>> of(Graph graph) {
    try {
        return runner.readNow(graph, "Xem vài giá trị mẫu cho AI", ValueSamples::read);
    } catch (DomainException e) {
        // Không có ví dụ thì mô hình viết kém chính xác hơn, nhưng vẫn viết được.
        return Map.of();
    }
}
```

- **Dòng 46.** [`ExecutionService.readNow`](../execution/hop-dong.md#executionservicejava): Như `runNow`, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi.
- **Dòng 49.** `return Map.of();`: Ví dụ chỉ là phần giúp thêm. Lấy không được thì vẫn viết câu, chỉ kém chính xác hơn.

### `ValueSamples.read`

*Ai gọi: [`ValueSamples.of`](#valuesamplesof).*

```java 53
private static Map<String, Map<String, List<String>>> read(LimitedGraphSession view) {
    List<? extends Label> vertices = view.schema().vertexLabels();
    List<? extends Label> edges = view.schema().edgeLabels();
    if (vertices.size() + edges.size() > LABELS) {
        return Map.of();
    }
    Map<String, Map<String, List<String>>> samples = new HashMap<>();
    for (Label label : vertices) {
        try (Stream<Vertex> found = view.vertices(Search.label(label.name()))) {
            samples.put(label.name(), values(label, found));
        }
    }
    for (Label label : edges) {
        try (Stream<Edge> found = view.edges(Search.label(label.name()))) {
            samples.put(label.name(), values(label, found));
        }
    }
    return samples;
}
```

- **Dòng 54.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 55.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 56.** `if (vertices.size() + edges.size() > LABELS) {`: Trên 40 loại thì lời dặn dài quá, bỏ hẳn ví dụ.
- **Dòng 61.** Luồng đọc từ RocksDB giữ tài nguyên ngoài Java nên phải đóng. `try (…)` đóng giúp, kể cả khi có lỗi. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `ValueSamples.values`

*Ai gọi: [`ValueSamples.read`](#valuesamplesread).*

```java 73
private static Map<String, List<String>> values(Label label, Stream<? extends Element> elements) {
    Map<String, TreeSet<String>> seen = new LinkedHashMap<>();
    label.properties().stream()
            .filter(property -> property.dataType() == DataType.TEXT)
            .forEach(property -> seen.put(property.name(), new TreeSet<>()));
    if (seen.isEmpty()) {
        return Map.of();
    }
    elements.limit(LOOK_AT)
            .forEach(element -> seen.forEach((name, values) ->
                    addShortText(values, element.properties().get(name))));
    Map<String, List<String>> samples = new HashMap<>();
    seen.forEach((name, values) -> samples.put(
            name,
            values.stream()
                    .limit(values.size() <= CATEGORY ? CATEGORY : EXAMPLES)
                    .toList()));
    return samples;
}
```

- **Dòng 77.** `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 81.** `elements.limit(LOOK_AT)`: Chỉ nhìn 200 phần tử đầu. Đây là gợi ý, không phải thống kê.
- **Dòng 82.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 83.** [`ValueSamples.addShortText`](#valuesamplesaddshorttext): Chỉ lấy chữ ngắn, viết trên một dòng. [`Element.properties`](../graphdata/kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.
- **Dòng 88.** `values.size() <= CATEGORY ? CATEGORY : EXAMPLES`: Tối đa 12 giá trị khác nhau thì là danh mục, kể hết. Nhiều hơn thì chỉ hai ví dụ.

### `ValueSamples.addShortText`

Chỉ lấy chữ ngắn, viết trên một dòng. Đoạn văn dài thì không giúp mô hình biết giá trị trông thế nào.

*Ai gọi: [`ValueSamples.values`](#valuesamplesvalues).*

```java 94
private static void addShortText(TreeSet<String> values, Object value) {
    if (value instanceof String text
            && !text.isBlank()
            && text.length() <= LONGEST
            && text.lines().count() == 1) {
        values.add(text);
    }
}
```

- **Dòng 95.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 97.** `&& text.length() <= LONGEST`: Bỏ những đoạn văn dài: chúng tốn chỗ mà không gợi được gì.

## `GeneralQuestion.java`

*Lớp, 139 dòng, `ai/ask/domain/GeneralQuestion.java`.*

Câu hỏi chung về một hai cái tên, như "Nguyễn Thị Thu liên quan đến những gì" hay "anh An với chị Bình có quan hệ gì không". Đã biết tên đó là đỉnh nào thì máy chủ tự viết được câu truy vấn theo mẫu: có ngay thay vì chờ mô hình, và lúc nào cũng đúng cú pháp. Câu hỏi thêm một điều cụ thể thì xem `OneStepQuestion`.

Bỏ tên ra, bỏ chữ gọi ("anh", "công ty") ra, phần còn lại chỉ toàn chữ đệm thì chắc chắn là câu hỏi chung.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LinkedQuestion.LinkedName`](#linkedquestionjava), [`VertexSearch.Named`](../query/hop-dong.md#vertexsearchjava), [`Names`](../shared/chung.md#namesjava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava).

### Khai báo

```java 19
public final class GeneralQuestion {
    /** Những từ chỉ có nghĩa "cho xem người này, vật này". */
    private static final Set<String> SAYS_NOTHING = WordTokenizer.of("""
            liên quan hệ mối kết nối đến tới với cùng của về và giữa nhau những các mọi tất cả gì ai
            nào cái điều là có thế ra sao thông tin chi tiết
            cho tôi mình biết xem tìm kiếm hãy hỏi được""");
    /**
     * Chữ đứng ngay trước tên để gọi người hay vật đó. Đứng chỗ khác thì có nghĩa riêng: "em Lan" khác với "em của
     * Lan".
     */
    private static final List<String> TITLES = List.of(
            "ông",
            "bà",
            "anh",
            "chị",
            "em",
            "cô",
            "chú",
            "bác",
            "bạn",
            "người",
            "tên",
            "mã",
            "số",
            "công ty",
            "trường",
            "bệnh viện",
            "ngân hàng");
    /** "Có liên quan gì không?" vẫn là hỏi có gì, còn "không liên quan đến ai" thì là hỏi ngược lại. */
    private static final Pattern OR_NOT = Pattern.compile(
            " (?:hay )?kh[oô]ng(?: (?:[aạ]|nh[iỉ]|v[aậ]y|th[eế]))?[?!.… ]*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Tên trùng nhau quá nhiều cách viết thì chỉ lấy chừng này cách. */
    private static final int SPELLINGS = 10;

    private GeneralQuestion() {}
```

- **Dòng 21.** `"""`: chuỗi viết trên nhiều dòng.

### `GeneralQuestion.answer`

Câu Cypher trả lời được câu hỏi này. Rỗng nếu câu hỏi không chỉ hỏi chung, hoặc không nhắc tới tên nào có thật.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 59
public static Optional<String> answer(LinkedQuestion question) {
    List<LinkedName> names = question.names();
    if (names.isEmpty() || names.size() > 2) {
        return Optional.empty();
    }
    if (!SAYS_NOTHING.containsAll(WordTokenizer.of(rest(question).replace(LinkedQuestion.GAP, " ")))) {
        return Optional.empty();
    }
    String first = place("a", names.getFirst().vertices());
    return Optional.of(
            names.size() == 1
                    ? "MATCH %s OPTIONAL MATCH (a)-[r]-(b) RETURN a, r, b LIMIT 100".formatted(first)
                    : "MATCH %s MATCH %s MATCH p = allShortestPaths((a)-[*..4]-(b)) RETURN p LIMIT 100"
                            .formatted(first, place("b", names.getLast().vertices())));
}
```

- **Dòng 64.** [`GeneralQuestion.rest`](#generalquestionrest): Phần còn lại của câu hỏi, đã bỏ chữ gọi đứng ngay trước tên và chữ "không" ở cuối câu.
- **Dòng 67.** [`GeneralQuestion.place`](#generalquestionplace): Mẫu và điều kiện để tìm đúng những đỉnh này. `getFirst` của `List`: phần tử đầu.
- **Dòng 68.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 69.** `names.size() == 1`: `OPTIONAL` để An không quen ai thì vẫn hiện ra An.
- **Dòng 71.** `allShortestPaths((a)-[*..4]-(b))`: Hai tên thì tìm mọi đường ngắn nhất, xa nhất bốn bước.
- **Dòng 72.** `getLast` của `List`: phần tử cuối.

### `GeneralQuestion.rest`

Phần còn lại của câu hỏi, đã bỏ chữ gọi đứng ngay trước tên và chữ "không" ở cuối câu.

*Ai gọi: [`GeneralQuestion.answer`](#generalquestionanswer), [`OneStepQuestion`](#onestepquestion-tạo).*

```java 76
static String rest(LinkedQuestion question) {
    Stream<String> kinds = question.names().stream()
            .flatMap(name -> name.vertices().stream())
            .flatMap(GeneralQuestion::kinds);
    String titles = Stream.concat(TITLES.stream(), kinds)
            .flatMap(title -> Stream.of(title, Names.bare(title)))
            .distinct()
            .map(Pattern::quote)
            .collect(Collectors.joining("|"));
    return OR_NOT.matcher(question.rest())
            .replaceFirst("")
            .replaceAll(
                    "(?iu)(?:(?<![\\p{L}\\p{M}])(?:" + titles + ") )*" + LinkedQuestion.GAP, LinkedQuestion.GAP);
}
```

- **Dòng 79.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`GeneralQuestion.kinds`](#generalquestionkinds): Loại của đỉnh và thuộc tính giữ tên nó, đọc như lời nói: "số điện thoại 0912…".
- **Dòng 80.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 81.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn. [`Names.bare`](../shared/chung.md#namesbare): Chữ thường đã bỏ dấu: "Đồ thị" thành "do thi".
- **Dòng 83.** `quote` của `Pattern`: coi các ký tự đặc biệt như chữ thường.
- **Dòng 88.** `(?<![\\p{L}\\p{M}])`: "Không đứng sau một chữ cái", để không cắt chữ "anh" trong "doanh".

### `GeneralQuestion.kinds`

Loại của đỉnh và thuộc tính giữ tên nó, đọc như lời nói: "số điện thoại 0912…".

*Ai gọi: [`GeneralQuestion.rest`](#generalquestionrest).*

```java 92
private static Stream<String> kinds(Named named) {
    return Stream.of(named.vertex().label(), named.property() == null ? "id" : named.property())
            .map(kind -> kind.replace('_', ' '));
}
```

### `GeneralQuestion.place`

Mẫu và điều kiện để tìm đúng những đỉnh này. Viết bằng tên cho dễ đọc; nhiều loại cùng có tên đó thì phải dùng ID.

*Ai gọi: [`GeneralQuestion.answer`](#generalquestionanswer).*

```java 101
private static String place(String variable, List<Named> vertices) {
    return "(%s%s) WHERE %s"
            .formatted(
                    variable,
                    alike(vertices)
                            ? ":"
                                    + QuotedNames.quote(
                                            vertices.getFirst().vertex().label())
                            : "",
                    condition(variable, vertices));
}
```

- **Dòng 105.** [`GeneralQuestion.alike`](#generalquestionalike): Mọi đỉnh này cùng một loại và được gọi bằng cùng một thuộc tính.
- **Dòng 107.** [`QuotedNames.quote`](#quotednamesquote): Tên loại hay tên thuộc tính, viết được vào câu Cypher.

### `GeneralQuestion.alike`

Mọi đỉnh này cùng một loại và được gọi bằng cùng một thuộc tính.

*Ai gọi: [`GeneralQuestion.place`](#generalquestionplace), [`GeneralQuestion.condition`](#generalquestioncondition), [`OneStepQuestion.answer`](#onestepquestionanswer).*

```java 114
static boolean alike(List<Named> vertices) {
    Named one = vertices.getFirst();
    return one.property() != null
            && vertices.stream()
                    .allMatch(named ->
                            named.vertex().label().equals(one.vertex().label())
                                    && one.property().equals(named.property()));
}
```

### `GeneralQuestion.condition`

*Ai gọi: [`GeneralQuestion.place`](#generalquestionplace), [`OneStepQuestion`](#onestepquestion-tạo).*

```java 123
static String condition(String variable, List<Named> vertices) {
    boolean alike = alike(vertices);
    List<String> values = vertices.stream()
            .map(named -> alike ? named.name() : named.vertex().id())
            .distinct()
            .limit(SPELLINGS)
            .map(value -> value instanceof Long number ? number.toString() : QuotedNames.text(value.toString()))
            .toList();
    return "%s %s"
            .formatted(
                    alike
                            ? variable + "."
                                    + QuotedNames.quote(vertices.getFirst().property())
                            : "id(" + variable + ")",
                    values.size() == 1 ? "= " + values.getFirst() : "IN [" + String.join(", ", values) + "]");
}
```

- **Dòng 126.** [`VertexSearch.Named.name`](../query/hop-dong.md#vertexsearchnamedname): Tên, viết như trong dữ liệu.
- **Dòng 129.** [`QuotedNames.text`](#quotednamestext): Một giá trị chữ, viết được vào câu Cypher.
- **Dòng 137.** `values.size() == 1 ? "= " + values.getFirst() : "IN ["`: Hai người trùng tên thì lấy cả hai.

## `LinkedQuestion.java`

*Record, 18 dòng, `ai/ask/domain/LinkedQuestion.java`.*

Câu hỏi sau khi đã nhận ra những cái tên có thật trong đồ thị.

- `names`: theo thứ tự trong câu
- `rest`: câu hỏi mà mỗi tên đã được thay bằng `GAP`

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`VertexSearch.Named`](../query/hop-dong.md#vertexsearchjava).

### Khai báo

```java 12
public record LinkedQuestion(List<LinkedName> names, String rest) {
    /** Đứng thay cho mỗi cái tên trong {@link #rest}. */
    public static final String GAP = "\uFFFC";
```

- **Dòng 14.** `static final String GAP = "\uFFFC";`: Ký tự "có vật thể ở đây" của Unicode. Không ai gõ nó nên dùng làm chỗ đánh dấu.

### `LinkedQuestion.LinkedName`

Một cái tên viết trong câu hỏi, và những đỉnh mang tên đó.

```java 17
public record LinkedName(String text, List<Named> vertices) {}
```

## `MisplacedPath.java`

*Lớp, 104 dòng, `ai/ask/domain/MisplacedPath.java`.*

Sửa ba kiểu viết sai chỗ mà mô hình nhỏ hay mắc. Một là đặt điều kiện vào giữa đường đi, như `MATCH (a) WHERE a.tên = 'An'-[:quen]->(b)`: đúng ra điều kiện phải đứng sau cả đường. Hai là đợi tới RETURN mới viết đường đi, như `MATCH (a) RETURN a, (a)-[r:quen]->(b), b`: đúng ra đường phải nằm trong MATCH. Ba là lấy danh sách theo đường đi mà viết như lấy từ một danh sách có sẵn, `[r IN (a)-[r]->() | r]`: đúng ra là `[(a)-[r]->() | r]`.

Bảo mô hình viết lại thì mất thêm một lần gọi, mà nó thường viết sai y như cũ. Chỉ dùng cho câu đã biết là hỏng: câu đúng vẫn có thể viết `WHERE (a)-[:quen]->(b)`.

Đọc câu một lượt, gặp phần nào nhớ phần đó. Một biểu thức chính quy cho cả câu thì ngắn hơn, nhưng mô hình viết ra một câu lạ là máy chủ có thể tính mãi không xong.

Chữa ba kiểu sai quen thuộc của mô hình nhỏ mà không phải gọi lại nó.

**Mượn từ thư viện**

- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 19
public final class MisplacedPath {
    private static final Pattern TEXT =
            Pattern.compile("'(?:[^'\\\\]|\\\\.)*+(?:'|\\z)|\"(?:[^\"\\\\]|\\\\.)*+(?:\"|\\z)", Pattern.DOTALL);
    private static final String VERTEX = "\\([^()]*+\\)";
    /** Chỉ nhận đường mà cạnh có tên, vì phải có tên mới biết trả về gì ở chỗ đó. */
    private static final Pattern IN_RETURN = Pattern.compile("(?i)\\b(?<return>RETURN)\\b|(?<path>" + VERTEX
            + "\\s*+<?-\\[\\s*+(?<edge>[\\p{L}_][\\p{L}\\p{N}_]*+)[^\\[\\]]*+\\]->?\\s*+" + VERTEX + ")|[()\\[\\]]");

    private static final Pattern IN_WHERE = Pattern.compile(
            "(?i)\\b(?:(?<match>MATCH)|(?<where>WHERE))\\b|(?<steps>(?:<?-(?:\\[[^\\[\\]]*+\\])?+->?\\s*+" + VERTEX
                    + "\\s*+)++)|[\\[\\]]");
    private static final Pattern IN_LIST =
            Pattern.compile("(?i)\\[\\s*+(?<name>[\\p{L}_][\\p{L}\\p{N}_]*+\\s++IN\\s++)" + VERTEX + "\\s*+<?-");

    private MisplacedPath() {}
```

- **Dòng 20.** `TEXT`: mẫu chữ đã biên dịch.
- **Dòng 21.** `'(?:[^'\\\\]|\\\\.)*+(?:'|\\z)`: Lượng từ `*+` không lùi lại, nên thời gian chạy tăng đều theo độ dài câu.

### `MisplacedPath.fix`

*Ai gọi: [`QueryWriter.verified`](#querywriterverified). Kiểm thử gọi thẳng: `MisplacedPathTest`.*

```java 35
public static String fix(String query) {
    // Chữ trong nháy có thể chứa ngoặc và từ khóa, nên che đi. Độ dài giữ nguyên để vị trí vẫn đúng với câu gốc.
    String shape = TEXT.matcher(query)
            .replaceAll(text -> Matcher.quoteReplacement(
                    text.group().substring(0, 1).repeat(text.group().length())));
    Matcher list = IN_LIST.matcher(shape);
    if (list.find()) {
        return query.substring(0, list.start("name")) + query.substring(list.end("name"));
    }
    String back = backToMatch(query, shape);
    return back.equals(query) ? conditionLast(query, shape) : back;
}
```

- **Dòng 39.** `text.group().substring(0, 1).repeat(text.group().length())`: `'An (sinh 1990)'` thành một dãy nháy cùng độ dài. Dấu ngoặc trong tên không còn làm rối, mà vị trí mọi thứ vẫn y nguyên.

### `MisplacedPath.backToMatch`

*Ai gọi: [`MisplacedPath.fix`](#misplacedpathfix).*

```java 48
private static String backToMatch(String query, String shape) {
    Matcher part = IN_RETURN.matcher(shape);
    int start = -1;
    int items = -1;
    while (part.find()) {
        if (part.group("return") != null) {
            start = part.start();
            items = part.end();
        } else if (start >= 0 && part.group("path") != null && startsAnItem(shape.substring(items, part.start()))) {
            return query.substring(0, start) + "MATCH " + query.substring(part.start(), part.end()) + " RETURN "
                    + query.substring(items, part.start()).stripLeading() + part.group("edge")
                    + query.substring(part.end());
        } else {
            start = -1;
        }
    }
    return query;
}
```

### `MisplacedPath.startsAnItem`

*Ai gọi: [`MisplacedPath.backToMatch`](#misplacedpathbacktomatch).*

```java 67
private static boolean startsAnItem(String before) {
    return before.isBlank() || before.stripTrailing().endsWith(",");
}
```

### `MisplacedPath.conditionLast`

*Ai gọi: [`MisplacedPath.fix`](#misplacedpathfix).*

```java 71
private static String conditionLast(String query, String shape) {
    StringBuilder fixed = new StringBuilder();
    int copied = 0;
    int match = -1;
    int where = -1;
    Matcher part = IN_WHERE.matcher(shape);
    while (part.find()) {
        if (part.group("match") != null) {
            match = part.start();
            where = -1;
        } else if (part.group("where") != null) {
            if (match >= 0 && where < 0) {
                where = part.start();
            }
        } else if (where >= 0) {
            String condition =
                    query.substring(where + "WHERE".length(), part.start()).strip();
            if (part.group("steps") != null && !condition.isEmpty()) {
                fixed.append(query.substring(copied, where).stripTrailing())
                        .append(query.substring(part.start(), part.end()).strip())
                        .append(" WHERE ")
                        .append(condition)
                        .append(' ');
                copied = part.end();
            }
            match = -1;
            where = -1;
        }
    }
    return copied == 0
            ? query
            : fixed.append(query.substring(copied)).toString().strip();
}
```

- **Dòng 88.** `condition.isEmpty()`: Có điều kiện, rồi tới các bước đi: đổi chỗ hai phần đó cho nhau.

## `OneStepQuestion.java`

*Lớp, 182 dòng, `ai/ask/domain/OneStepQuestion.java`.*

Câu hỏi đi đúng một bước từ một cái tên có thật: "Nguyễn Thị Thu làm việc ở đâu", "ai làm ở Công ty Đất Lành", "Nguyễn Thị Thu bao nhiêu tuổi". Khi mọi chữ còn lại trong câu đều khớp với đúng một loại cạnh hoặc một thuộc tính thì máy chủ tự viết câu truy vấn theo mẫu (*Template-based Question Answering*). Còn thừa dù chỉ một chữ không hiểu thì nhường cho mô hình, vì trả lời nhầm tệ hơn trả lời chậm.

Luật vàng của lớp này: **còn một chữ không hiểu thì nhường**. "An làm ở đâu năm ngoái" có thêm "năm ngoái", vậy để mô hình lo.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Mẫu chữ: `MatchResult` (một chỗ khớp với mẫu), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`VertexSearch.Named`](../query/hop-dong.md#vertexsearchjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 27
public final class OneStepQuestion {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");
    /** Chữ để hỏi và để nối câu, không cho biết đang hỏi về điều gì. */
    private static final List<String> ASKING = words("""
            ai gì nào đâu ở tại trong là có những các mọi tất cả cho tôi mình biết xem tìm kiếm
            hãy hỏi của về đang với cùng và người ạ nhỉ vậy""");

    private static final List<String> HOW_MANY = words("bao nhiêu mấy");
    /** "Ai quen Lan" thì Lan là người được quen. */
    private static final Pattern WHO_FIRST = Pattern.compile("(?:nhung |cac |co )*(?:ai|nguoi nao|nhung nguoi nao) .*");

    private final Label label;
    private final String condition;
    private final String rest;
    private final Set<String> asked;
    private final Function<String, List<String>> typed;
    private final boolean howMany;
```

- **Dòng 28.** `WORD`: mẫu chữ đã biên dịch.
- **Dòng 38.** `label`: [`Label`](../schema/kieu.md#labeljava). Loại đỉnh hoặc loại cạnh.
- **Dòng 41.** `asked`: tập hợp không trùng.
- **Dòng 42.** `typed`: một vào, một ra.

### `OneStepQuestion (tạo)`

*Ai gọi: [`OneStepQuestion.answer`](#onestepquestionanswer).*

```java 45
private OneStepQuestion(LinkedQuestion question, Label label) {
    this.label = label;
    this.condition =
            GeneralQuestion.condition("a", question.names().getFirst().vertices());
    this.rest = GeneralQuestion.rest(question);
    List<String> words = words(rest);
    this.typed = Names.matcher(Set.copyOf(words));
    this.howMany =
            words.containsAll(matching(HOW_MANY)) && !matching(HOW_MANY).isEmpty();
    this.asked = new HashSet<>(words);
    asked.removeAll(matching(ASKING));
    asked.removeAll(matching(HOW_MANY));
}
```

- **Dòng 49.** [`GeneralQuestion.rest`](#generalquestionrest): Phần còn lại của câu hỏi, đã bỏ chữ gọi đứng ngay trước tên và chữ "không" ở cuối câu.
- **Dòng 51.** `this.typed = Names.matcher(Set.copyOf(words));`: So chữ có kể tới việc gõ thiếu dấu: người hỏi gõ `lam` thì khớp `làm`. `copyOf` của `Set`: chép ra một tập hợp không sửa được.
- **Dòng 53.** [`OneStepQuestion.matching`](#onestepquestionmatching): Những chữ người hỏi đã gõ mà khớp với một trong các chữ này.

### `OneStepQuestion.answer`

Câu Cypher trả lời được câu hỏi này. Rỗng nếu còn điều gì chưa chắc.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 60
public static Optional<String> answer(LinkedQuestion question, Schema schema) {
    if (question.names().size() != 1) {
        return Optional.empty();
    }
    List<Named> vertices = question.names().getFirst().vertices();
    if (!GeneralQuestion.alike(vertices)) {
        return Optional.empty();
    }
    OneStepQuestion one = new OneStepQuestion(
            question, schema.vertexLabel(vertices.getFirst().vertex().label()));
    if (one.asked.isEmpty()) {
        return Optional.empty();
    }
    List<String> answers = Stream.concat(
                    schema.edgeLabels().stream().flatMap(edge -> one.along(edge, schema).stream()),
                    one.label.properties().stream()
                            .flatMap(property ->
                                    one.about(property, vertices.getFirst().property()).stream()))
            .toList();
    return answers.size() == 1 ? Optional.of(answers.getFirst()) : Optional.empty();
}
```

- **Dòng 65.** [`GeneralQuestion.alike`](#generalquestionalike): Mọi đỉnh này cùng một loại và được gọi bằng cùng một thuộc tính.
- **Dòng 74.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa. `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào. [`OneStepQuestion.along`](#onestepquestionalong): Đi theo loại cạnh này thì có trả lời được không.
- **Dòng 77.** [`OneStepQuestion.about`](#onestepquestionabout): Hỏi một thuộc tính của chính đỉnh đó.
- **Dòng 79.** Hai cách hiểu thì cũng nhường, không chọn bừa.

### `OneStepQuestion.along`

Đi theo loại cạnh này thì có trả lời được không.

*Ai gọi: [`OneStepQuestion.answer`](#onestepquestionanswer).*

```java 83
private Optional<String> along(EdgeLabel edge, Schema schema) {
    boolean out = label.name().equals(edge.sourceLabel());
    boolean in = label.name().equals(edge.targetLabel());
    if (edge.edgelabelType() == EdgeLabel.Type.PARENT || !out && !in) {
        return Optional.empty();
    }
    Label other = schema.vertexLabel(out ? edge.targetLabel() : edge.sourceLabel());
    List<String> name = words(edge.name());
    name.removeAll(ASKING);
    name.removeAll(words(label.name()));
    Set<String> understood = new HashSet<>(matching(words(other.name())));
    // Chỉ nhắc tới loại đỉnh ở đầu kia mà có nhiều loại cạnh tới đó thì chưa biết là cạnh nào.
    boolean only = schema.edgeLabels().stream()
                    .filter(each -> ends(each).equals(ends(edge)))
                    .count()
            == 1;
    boolean clear = only
            && understood.containsAll(asked)
            && !matching(words(other.name())).isEmpty();
    clear |= half(name, understood);
    for (Property property : edge.properties()) {
        clear |= half(words(property.name()), understood);
    }
    // "Đi đâu" mà cạnh lại chỉ từ chuyến đi tới người thì phải đi tiếp một bước nữa mới tới nơi.
    if (!clear
            || !understood.containsAll(asked)
            || !out && !matching(List.of("đâu")).isEmpty()) {
        return Optional.empty();
    }
    boolean first = Names.bare(rest).strip().startsWith(LinkedQuestion.GAP);
    // "Sao Mai làm gì" hỏi việc của Sao Mai, không phải hỏi ai làm ở đó. Muốn hỏi ngược chiều cạnh thì câu phải
    // nhắc tới đầu bên kia.
    if (!out
            && first
            && matching(List.of("ai")).isEmpty()
            && matching(words(other.name())).isEmpty()) {
        return Optional.empty();
    }
    if (out && in) {
        // Hai đầu cùng một loại thì chỉ còn thứ tự trong câu cho biết ai với ai.
        if (!first && !WHO_FIRST.matcher(Names.bare(rest).strip()).matches()) {
            return Optional.empty();
        }
        out = first;
    }
    String arrow = "-[r:" + QuotedNames.quote(edge.name()) + "]-";
    return Optional.of("MATCH (a:%s)%s(b:%s) WHERE %s RETURN %s"
            .formatted(
                    QuotedNames.quote(label.name()),
                    out ? arrow + ">" : "<" + arrow,
                    QuotedNames.quote(other.name()),
                    condition,
                    howMany ? "count(DISTINCT b) AS số_lượng" : "a, r, b LIMIT 100"));
}
```

- **Dòng 91.** `name.removeAll(ASKING);`: Loại cạnh `làm_ở` có chữ "ở" cũng là chữ đệm. Chỉ còn "làm" mang nghĩa.
- **Dòng 95.** `boolean only = schema.edgeLabels().stream()`: "An công ty nào": chỉ có một loại cạnh nối người với công ty thì hiểu được.
- **Dòng 102.** [`OneStepQuestion.half`](#onestepquestionhalf): Người hỏi có nhắc tới ít nhất một nửa số chữ của tên này không.
- **Dòng 112.** [`Names.bare`](../shared/chung.md#namesbare): Chữ thường đã bỏ dấu: "Đồ thị" thành "do thi".
- **Dòng 123.** `matches` của `Matcher`: cả đoạn có khớp mẫu không.
- **Dòng 126.** `out = first;`: Cạnh `quen` nối người với người. "Lan quen ai" thì Lan đứng đầu mũi tên, "Ai quen Lan" thì ngược lại.
- **Dòng 128.** [`QuotedNames.quote`](#quotednamesquote): Tên loại hay tên thuộc tính, viết được vào câu Cypher.

### `OneStepQuestion.ends`

*Ai gọi: [`OneStepQuestion.along`](#onestepquestionalong).*

```java 138
private static Set<String> ends(EdgeLabel edge) {
    return new HashSet<>(Arrays.asList(edge.sourceLabel(), edge.targetLabel()));
}
```

### `OneStepQuestion.about`

Hỏi một thuộc tính của chính đỉnh đó.

*Ai gọi: [`OneStepQuestion.answer`](#onestepquestionanswer).*

```java 143
private Optional<String> about(Property property, String name) {
    Set<String> understood = new HashSet<>();
    if (property.name().equals(name)
            || !half(words(property.name()), understood)
            || !understood.containsAll(asked)) {
        return Optional.empty();
    }
    return Optional.of("MATCH (a:%s) WHERE %s RETURN a.%s, a.%s LIMIT 100"
            .formatted(
                    QuotedNames.quote(label.name()),
                    condition,
                    QuotedNames.quote(name),
                    QuotedNames.quote(property.name())));
}
```

### `OneStepQuestion.half`

Người hỏi có nhắc tới ít nhất một nửa số chữ của tên này không. Những chữ đã nhắc được thêm vào `understood`.

*Ai gọi: [`OneStepQuestion.along`](#onestepquestionalong), [`OneStepQuestion.about`](#onestepquestionabout).*

```java 162
private boolean half(List<String> name, Set<String> understood) {
    long said = name.stream().filter(word -> !typed.apply(word).isEmpty()).count();
    if (said == 0 || 2 * said < name.size()) {
        return false;
    }
    understood.addAll(matching(name));
    return true;
}
```

- **Dòng 164.** `if (said == 0 || 2 * said < name.size()) {`: Nhắc tới ít nhất một nửa số chữ. `số_điện_thoại` mà hỏi "điện thoại" thì vẫn hiểu.

### `OneStepQuestion.matching`

Những chữ người hỏi đã gõ mà khớp với một trong các chữ này. Gõ không dấu thì dấu nào cũng khớp.

*Ai gọi: [`OneStepQuestion`](#onestepquestion-tạo), [`OneStepQuestion.along`](#onestepquestionalong), [`OneStepQuestion.half`](#onestepquestionhalf).*

```java 172
private Set<String> matching(Collection<String> words) {
    return words.stream().flatMap(word -> typed.apply(word).stream()).collect(Collectors.toSet());
}
```

### `OneStepQuestion.words`

*Ai gọi: [`OneStepQuestion`](#onestepquestionjava), [`OneStepQuestion`](#onestepquestion-tạo), [`OneStepQuestion.along`](#onestepquestionalong), [`OneStepQuestion.about`](#onestepquestionabout).*

```java 176
private static List<String> words(String text) {
    return WORD.matcher(text.replace('_', ' '))
            .results()
            .map(MatchResult::group)
            .collect(Collectors.toList());
}
```

## `QuotedNames.java`

*Lớp, 66 dòng, `ai/ask/domain/QuotedNames.java`.*

Bọc dấu ` cho những tên trong câu Cypher có khoảng trắng, gạch ngang hay ký tự lạ, như `nhân vật`.

Dặn mô hình thì nó vẫn hay quên, mà tên nào cần bọc thì máy chủ đã biết từ schema.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Label`](../schema/kieu.md#labeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 18
public final class QuotedNames {
    /** Chuỗi, tên đã bọc và ghi chú thì giữ nguyên. */
    private static final String UNTOUCHED =
            "'(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\"|`[^`]*`|//[^\\n]*|/\\*(?s:.*?)\\*/";

    private static final String GAP = "\\s{0,9}";

    private QuotedNames() {}
```

### `QuotedNames.fix`

*Ai gọi: [`QueryWriter.write`](#querywriterwrite).*

```java 27
public static String fix(String query, Schema schema) {
    List<String> names = Stream.concat(
                    schema.everyLabel().stream().map(Label::name),
                    schema.properties().stream().map(PropertyKey::name))
            .distinct()
            .filter(name -> !plain(name) && !name.contains("`"))
            .sorted(Comparator.comparingInt(String::length).reversed())
            .toList();
    if (names.isEmpty()) {
        return query;
    }
    String any = "(?:" + names.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")";
    // Tên loại đứng sau dấu : hoặc |, tên thuộc tính đứng sau dấu chấm, hoặc trong {…} và trước dấu hai chấm.
    Pattern places = Pattern.compile(UNTOUCHED + "|(?<name>(?<=[:|.]" + GAP + ")" + any
            + "(?![\\p{L}\\p{M}\\p{N}_])|(?<=[{,]" + GAP + ")" + any + "(?=\\s*:))");
    return places.matcher(query)
            .replaceAll(found -> Matcher.quoteReplacement(
                    found.group("name") == null ? found.group() : "`" + found.group() + "`"));
}
```

- **Dòng 29.** [`Schema.everyLabel`](../schema/kieu.md#schemaeverylabel): Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa.
- **Dòng 33.** `sorted(Comparator.comparingInt(String::length).reversed())`: Tên dài thử trước, để `nhân vật chính` không bị nhận thành `nhân vật`. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 44.** Chuỗi và ghi chú cũng khớp mẫu, nhưng không có nhóm `name` nên được chép nguyên. Mẹo quen thuộc để bỏ qua phần không muốn đụng tới.

### `QuotedNames.quote`

Tên loại hay tên thuộc tính, viết được vào câu Cypher.

*Ai gọi: [`GeneralQuestion.place`](#generalquestionplace), [`GeneralQuestion.condition`](#generalquestioncondition), [`OneStepQuestion.along`](#onestepquestionalong), [`OneStepQuestion.about`](#onestepquestionabout), [`SchemaExamples.quoted`](#schemaexamplesquoted-2).*

```java 48
static String quote(String name) {
    return plain(name) ? name : "`" + name.replace("`", "``") + "`";
}
```

### `QuotedNames.text`

Một giá trị chữ, viết được vào câu Cypher.

*Ai gọi: [`GeneralQuestion.condition`](#generalquestioncondition).*

```java 53
static String text(String value) {
    return "'" + escape(value) + "'";
}
```

### `QuotedNames.escape`

Mọi giá trị từ người dùng đi vào câu Cypher đều qua đây. Thiếu nó thì tên `O'Neil` làm gãy câu, và người xấu chèn được lệnh.

*Ai gọi: [`QuotedNames.text`](#quotednamestext), [`SchemaExamples.literal`](#schemaexamplesliteral).*

```java 57
static String escape(String value) {
    return value.replace("\\", "\\\\").replace("'", "\\'");
}
```

### `QuotedNames.plain`

*Ai gọi: [`QuotedNames.fix`](#quotednamesfix), [`QuotedNames.quote`](#quotednamesquote).*

```java 61
private static boolean plain(String name) {
    return !name.isEmpty()
            && (Character.isUnicodeIdentifierStart(name.codePointAt(0)) || name.charAt(0) == '_')
            && name.codePoints().allMatch(Character::isUnicodeIdentifierPart);
}
```

## `SchemaExamples.java`

*Lớp, 340 dòng, `ai/ask/domain/SchemaExamples.java`.*

Vài câu Cypher mẫu viết bằng chính các loại của đồ thị đang hỏi. Mô hình nhỏ bắt chước ví dụ giỏi hơn làm theo lời dặn, và ví dụ viết bằng tên lạ thì nó chép luôn cả tên lạ đó vào câu trả lời.

Thay vì đưa ví dụ chung chung, viết ví dụ **bằng chính loại và tên của đồ thị này**. Tên kỹ thuật: *few-shot prompting*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `ToLongFunction` (một vào, số nguyên lớn ra).

**Dùng của dự án:** [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava).

### Khai báo

```java 21
public final class SchemaExamples {
    private static final int EDGES = 3;
    private static final Set<DataType> NUMBERS =
            Set.of(DataType.BYTE, DataType.INT, DataType.LONG, DataType.FLOAT, DataType.DOUBLE);

    private final Schema schema;
    private final Map<String, Map<String, List<String>>> samples;
    private final List<String> lines = new ArrayList<>();

    private SchemaExamples(Schema schema, Map<String, Map<String, List<String>>> samples) {
        this.schema = schema;
        this.samples = samples;
    }
```

- **Dòng 23.** `NUMBERS`: tập hợp không trùng.
- **Dòng 24.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 26.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 27.** `samples`: bảng tra từ khóa ra giá trị.
- **Dòng 28.** `lines`: danh sách có thứ tự.

### `SchemaExamples.write`

Thứ tự các ví dụ được chọn có chủ ý: loại cạnh sát câu hỏi nhất đứng cuối, vì mô hình nhỏ bắt chước câu nó vừa đọc.

- `question`: để chọn ví dụ gần với điều đang hỏi. Trả về chuỗi rỗng nếu schema chưa đủ để viết ví dụ nào.

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare).*

```java 36
public static String write(Schema schema, Map<String, Map<String, List<String>>> samples, String question) {
    SchemaExamples examples = new SchemaExamples(schema, samples);
    schema.vertexLabels().stream().limit(1).forEach(examples::vertex);
    List<EdgeLabel> edges = closest(schema, WordTokenizer.of(question));
    edges.stream().limit(1).forEach(examples::missing);
    examples.dated(edges);
    examples.combined(edges);
    // Mô hình nhỏ bắt chước nhất câu đứng gần câu hỏi, nên loại cạnh hợp nhất đứng cuối.
    edges.reversed().forEach(examples::edge);
    edges.stream().limit(1).forEach(examples::through);
    return examples.lines.isEmpty() ? "" : "# Câu mẫu với chính đồ thị này\n\n" + String.join("\n", examples.lines);
}
```

- **Dòng 38.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 39.** [`SchemaExamples.closest`](#schemaexamplesclosest): Những loại cạnh có tên giống câu hỏi nhất.
- **Dòng 41.** [`SchemaExamples.dated`](#schemaexamplesdated): Hỏi theo tháng.
- **Dòng 42.** [`SchemaExamples.combined`](#schemaexamplescombined): Hai quan hệ của cùng một đỉnh.
- **Dòng 44.** `reversed` của `List`: nhìn danh sách theo chiều ngược lại.
- **Dòng 45.** [`SchemaExamples.through`](#schemaexamplesthrough): Hỏi "ai chuyển tiền cho ai" mà cạnh lại nối hai tài khoản, thì phải đi qua tài khoản để tới người.

### `SchemaExamples.closest`

Những loại cạnh có tên giống câu hỏi nhất. Đồ thị nhiều loại mà cứ lấy mấy loại đầu tiên thì ví dụ chẳng liên quan gì tới điều đang hỏi.

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 53
private static List<EdgeLabel> closest(Schema schema, Set<String> question) {
    ToLongFunction<EdgeLabel> score = label -> 3 * same(question, spoken(label))
            + same(question, spoken(label.sourceLabel()))
            + same(question, spoken(label.targetLabel()));
    List<EdgeLabel> labels = schema.edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .sorted(Comparator.comparingLong(score).reversed())
            .limit(EDGES)
            .toList();
    // Loại kém hợp hẳn thì bỏ, để mô hình đỡ phải đọc và đỡ bị kéo sang chuyện khác.
    return labels.stream()
            .filter(label -> 2 * score.applyAsLong(label) >= score.applyAsLong(labels.getFirst()))
            .toList();
}
```

- **Dòng 54.** `3 * same(question, spoken(label))`: Tên quan hệ khớp thì nặng gấp ba tên loại đỉnh.
- **Dòng 57.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 59.** `comparingLong` của `Comparator`: sắp theo một số nguyên lớn của phần tử.

### `SchemaExamples.same`

*Ai gọi: [`SchemaExamples.closest`](#schemaexamplesclosest).*

```java 68
private static long same(Set<String> question, String name) {
    return WordTokenizer.of(name).stream().filter(question::contains).count();
}
```

### `SchemaExamples.vertex`

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 72
private void vertex(VertexLabel label) {
    add("Có bao nhiêu " + spoken(label), "MATCH (a:%s) RETURN count(a)".formatted(quoted(label)));
    Property called = name(label);
    if (called != null) {
        add(
                "%s có những quan hệ nào".formatted(value(label, called)),
                "MATCH (a:%s)-[r]-(b) WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                        .formatted(quoted(label), quoted(called.name()), literal(label, called)));
    }
    for (Property property : label.properties()) {
        if (property.dataType() != DataType.TEXT || label.primaryKeys().contains(property.name())) {
            continue;
        }
        add(
                "Những %s có %s là %s".formatted(spoken(label), spoken(property.name()), value(label, property)),
                "MATCH (a:%s) WHERE search(a.%s, '%s') RETURN a LIMIT 100"
                        .formatted(quoted(label), quoted(property.name()), literal(label, property)));
        break;
    }
    label.properties().stream()
            .filter(property -> NUMBERS.contains(property.dataType()))
            .findFirst()
            .ifPresent(property -> {
                String all = "MATCH (a:%s)".formatted(quoted(label));
                String key = quoted(property.name());
                add(
                        "Những %s có %s trên 10".formatted(spoken(label), spoken(property.name())),
                        "%s WHERE a.%s > 10 RETURN a LIMIT 100".formatted(all, key));
                add(
                        "%s nào có %s lớn nhất".formatted(spoken(label), spoken(property.name())),
                        "%1$s WHERE a.%2$s IS NOT NULL RETURN a ORDER BY a.%2$s DESC LIMIT 1".formatted(all, key));
            });
}
```

- **Dòng 74.** [`SchemaExamples.name`](#schemaexamplesname): Thuộc tính người ta hay dùng để gọi tên một đỉnh: cái được chọn để hiện tên, rồi tới khóa chính.
- **Dòng 93.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 94.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `SchemaExamples.missing`

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 106
private void missing(EdgeLabel label) {
    add(
            "%s nào không %s %s nào"
                    .formatted(spoken(label.sourceLabel()), spoken(label), spoken(label.targetLabel())),
            "MATCH (a:%s) WHERE NOT (a)-[:%s]->() RETURN a LIMIT 100"
                    .formatted(quoted(label.sourceLabel()), quoted(label)));
}
```

### `SchemaExamples.dated`

Hỏi theo tháng. Để mô hình tự nghĩ thì nó hay so sánh bằng với ngày đầu tháng.

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 115
private void dated(List<EdgeLabel> edges) {
    for (EdgeLabel edge : edges) {
        Property date = date(edge);
        if (date == null) {
            continue;
        }
        add(
                "%s %s %s trong tháng 2 năm 2025"
                        .formatted(spoken(edge.sourceLabel()), spoken(edge), spoken(edge.targetLabel())),
                "MATCH (a:%s)-[r:%s]->(b:%s) WHERE %s RETURN a, r, b LIMIT 100"
                        .formatted(
                                quoted(edge.sourceLabel()),
                                quoted(edge),
                                quoted(edge.targetLabel()),
                                february("r", date)));
        return;
    }
    edges.stream()
            .map(edge -> schema.vertexLabel(edge.sourceLabel()))
            .filter(label -> date(label) != null)
            .findFirst()
            .ifPresent(label -> add(
                    "Có bao nhiêu %s trong tháng 2 năm 2025, tính theo %s"
                            .formatted(spoken(label), spoken(date(label).name())),
                    "MATCH (a:%s) WHERE %s RETURN count(a)".formatted(quoted(label), february("a", date(label)))));
}
```

- **Dòng 139.** `"MATCH (a:%s) WHERE %s RETURN count(a)"`: Loại cạnh không có ngày thì lấy ngày của đỉnh.

### `SchemaExamples.date`

*Ai gọi: [`SchemaExamples.dated`](#schemaexamplesdated).*

```java 142
private static Property date(Label label) {
    return label.properties().stream()
            .filter(property -> property.dataType() == DataType.DATE)
            .findFirst()
            .orElse(null);
}
```

### `SchemaExamples.february`

Dạy bằng ví dụ rằng "tháng 2" là một **khoảng**: từ 01/02 tới trước 01/03.

*Ai gọi: [`SchemaExamples.dated`](#schemaexamplesdated).*

```java 149
private static String february(String variable, Property date) {
    return "%1$s.%2$s >= '2025-02-01' AND %1$s.%2$s < '2025-03-01'".formatted(variable, quoted(date.name()));
}
```

### `SchemaExamples.ties`

Số loại cạnh chạm vào một loại đỉnh. Loại được nối nhiều nhất thường là thứ người ta hỏi tới, như người chứ không phải số tài khoản.

*Ai gọi: [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined).*

```java 157
private long ties(String vertexLabel) {
    return schema.edgeLabels().stream()
            .filter(edge -> vertexLabel.equals(edge.sourceLabel()) || vertexLabel.equals(edge.targetLabel()))
            .count();
}
```

### `SchemaExamples.through`

Hỏi "ai chuyển tiền cho ai" mà cạnh lại nối hai tài khoản, thì phải đi qua tài khoản để tới người.

Tiền chuyển giữa hai **tài khoản**, nhưng người ta hỏi "ai chuyển cho ai". Ví dụ này dạy cách đi: người, tài khoản, tài khoản, người.

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 164
private void through(EdgeLabel edge) {
    String middle = edge.sourceLabel();
    if (middle == null || !middle.equals(edge.targetLabel())) {
        return;
    }
    schema.edgeLabels().stream()
            .filter(link -> middle.equals(link.sourceLabel()) != middle.equals(link.targetLabel()))
            .max(Comparator.comparingLong(link -> ties(other(link, middle))))
            .filter(link -> ties(other(link, middle)) > ties(middle))
            .ifPresent(link -> {
                VertexLabel owner = schema.vertexLabel(other(link, middle));
                Property name = name(owner);
                if (name == null) {
                    return;
                }
                boolean out = middle.equals(link.sourceLabel());
                String pattern = "MATCH (a:%1$s)%3$s[:%2$s]%4$s(x:%5$s)-[r:%6$s]->(y:%5$s)%7$s[:%2$s]%8$s(b:%1$s)"
                        .formatted(
                                quoted(owner),
                                quoted(link),
                                out ? "<-" : "-",
                                out ? "-" : "->",
                                quoted(middle),
                                quoted(edge),
                                out ? "-" : "<-",
                                out ? "->" : "-");
                String where = "%s WHERE search(%s.%s, '%s') RETURN a, r, b LIMIT 100";
                add(
                        "%s nào %s %s".formatted(spoken(owner), spoken(edge), value(owner, name)),
                        where.formatted(pattern, "b", quoted(name.name()), literal(owner, name)));
                add(
                        "%s %s những %s nào".formatted(value(owner, name), spoken(edge), spoken(owner)),
                        where.formatted(pattern, "a", quoted(name.name()), literal(owner, name)));
            });
}
```

- **Dòng 171.** `max` của `Stream`: lấy phần tử lớn nhất. [`SchemaExamples.ties`](#schemaexamplesties): Số loại cạnh chạm vào một loại đỉnh.
- **Dòng 172.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `SchemaExamples.other`

*Ai gọi: [`SchemaExamples.through`](#schemaexamplesthrough).*

```java 200
private static String other(EdgeLabel link, String end) {
    return end.equals(link.sourceLabel()) ? link.targetLabel() : link.sourceLabel();
}
```

### `SchemaExamples.combined`

Hai quan hệ của cùng một đỉnh. Thiếu ví dụ thì mô hình hay viết thành hai đỉnh khác nhau.

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 205
private void combined(List<EdgeLabel> closest) {
    List<EdgeLabel> edges = closest.stream()
            .sorted(Comparator.comparingLong((EdgeLabel edge) -> ties(edge.targetLabel()))
                    .reversed())
            .toList();
    for (EdgeLabel one : edges) {
        for (EdgeLabel two : edges) {
            if (one == two || !one.sourceLabel().equals(two.sourceLabel())) {
                continue;
            }
            VertexLabel first = schema.vertexLabel(one.targetLabel());
            VertexLabel second = schema.vertexLabel(two.targetLabel());
            Property name = name(first);
            Property other = name(second);
            if (name == null || other == null) {
                continue;
            }
            String from = spoken(one.sourceLabel());
            String pattern = "MATCH (a:%s)-[:%s]->(b:%s), (a)-[:%s]->(c:%s) WHERE "
                    .formatted(quoted(one.sourceLabel()), quoted(one), quoted(first), quoted(two), quoted(second));
            String where = "search(c.%s, '%s')".formatted(quoted(other.name()), literal(second, other));
            add(
                    "%s nào %s %s và %s %s"
                            .formatted(from, spoken(one), value(first, name), spoken(two), value(second, other)),
                    "%ssearch(b.%s, '%s') AND %s RETURN a LIMIT 100"
                            .formatted(pattern, quoted(name.name()), literal(first, name), where));
            add(
                    "%s nào có nhiều %s nhất, chỉ tính %s %s %s"
                            .formatted(spoken(first), from, from, spoken(two), value(second, other)),
                    "%s%s RETURN b, count(DISTINCT a) AS số_lượng ORDER BY số_lượng DESC LIMIT 1"
                            .formatted(pattern, where));
            return;
        }
    }
}
```

- **Dòng 212.** Hai quan hệ cùng đi ra từ một loại đỉnh, như "làm ở … và sống ở …".

### `SchemaExamples.alone`

Không có ai ở đầu kia, khi hai đầu cùng một loại.

*Ai gọi: [`SchemaExamples.edge`](#schemaexamplesedge).*

```java 242
private void alone(EdgeLabel label) {
    add(
            "%s nào không có ai %s mình".formatted(spoken(label.targetLabel()), spoken(label)),
            "MATCH (b:%s) WHERE NOT ()-[:%s]->(b) RETURN b LIMIT 100"
                    .formatted(quoted(label.targetLabel()), quoted(label)));
}
```

### `SchemaExamples.edge`

*Ai gọi: [`SchemaExamples.write`](#schemaexampleswrite).*

```java 249
private void edge(EdgeLabel label) {
    VertexLabel from = schema.vertexLabel(label.sourceLabel());
    VertexLabel to = schema.vertexLabel(label.targetLabel());
    Property name = name(to);
    String pattern = "MATCH (a:%s)-[r:%s]->(b:%s)".formatted(quoted(from), quoted(label), quoted(to));
    if (name != null) {
        add(
                "%s nào %s %s".formatted(spoken(from), spoken(label), value(to, name)),
                "%s WHERE search(b.%s, '%s') RETURN a, r, b LIMIT 100"
                        .formatted(pattern, quoted(name.name()), literal(to, name)));
        Property called = name(from);
        if (called != null && !from.equals(to)) {
            add(
                    "%s %s %s nào".formatted(value(from, called), spoken(label), spoken(to)),
                    "%s WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                            .formatted(pattern, quoted(called.name()), literal(from, called)));
        }
        add(
                "Mỗi %s có bao nhiêu %s".formatted(spoken(to), spoken(from)),
                "%s RETURN b.%s, count(a) AS số_lượng ORDER BY số_lượng DESC LIMIT 100"
                        .formatted(pattern, quoted(name.name())));
        add(
                "%s nào có nhiều %s nhất".formatted(spoken(to), spoken(from)),
                "%s RETURN b, count(DISTINCT a) AS số_lượng ORDER BY số_lượng DESC LIMIT 1".formatted(pattern));
        // Hai đầu cùng một loại thì tên loại không cho biết chiều, phải có ví dụ cho cả hai.
        if (from.equals(to)) {
            alone(label);
            add(
                    "%s nào %s nhiều %s nhất".formatted(spoken(from), spoken(label), spoken(to)),
                    "%s RETURN a, count(DISTINCT b) AS số_lượng ORDER BY số_lượng DESC LIMIT 1".formatted(pattern));
            add(
                    "%s %s những ai".formatted(value(to, name), spoken(label)),
                    "%s WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                            .formatted(pattern, quoted(name.name()), literal(to, name)));
        }
    }
    label.properties().stream()
            .filter(property -> property.dataType() == DataType.TEXT)
            .findFirst()
            .ifPresent(property -> add(
                    "%s %s với %s là %s"
                            .formatted(
                                    spoken(from), spoken(label), spoken(property.name()), value(label, property)),
                    "%s WHERE search(r.%s, '%s') RETURN a, r, b LIMIT 100"
                            .formatted(pattern, quoted(property.name()), literal(label, property))));
}
```

- **Dòng 275.** [`SchemaExamples.alone`](#schemaexamplesalone): Không có ai ở đầu kia, khi hai đầu cùng một loại.

### `SchemaExamples.add`

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.missing`](#schemaexamplesmissing), [`SchemaExamples.dated`](#schemaexamplesdated), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.alone`](#schemaexamplesalone) và 1 chỗ khác.*

```java 296
private void add(String question, String query) {
    lines.add("// " + question + "?\n" + query);
}
```

### `SchemaExamples.spoken`

Tên loại cạnh đọc như lời nói, vì người ta hỏi "làm ở" chứ không hỏi "làm_ở".

*Ai gọi: [`SchemaExamples.closest`](#schemaexamplesclosest), [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.missing`](#schemaexamplesmissing), [`SchemaExamples.dated`](#schemaexamplesdated), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined) và 2 chỗ khác.*

```java 301
private static String spoken(Label label) {
    return spoken(label.name());
}
```

### `SchemaExamples.spoken (2)`

*Ai gọi: [`SchemaExamples.closest`](#schemaexamplesclosest), [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.missing`](#schemaexamplesmissing), [`SchemaExamples.dated`](#schemaexamplesdated), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.alone`](#schemaexamplesalone) và 2 chỗ khác.*

```java 305
private static String spoken(String name) {
    return name.replace('_', ' ');
}
```

### `SchemaExamples.name`

Thuộc tính người ta hay dùng để gọi tên một đỉnh: cái được chọn để hiện tên, rồi tới khóa chính.

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.edge`](#schemaexamplesedge).*

```java 310
private static Property name(VertexLabel label) {
    List<Property> texts = label.properties().stream()
            .filter(property -> property.dataType() == DataType.TEXT)
            .toList();
    List<String> shown = label.displayFields();
    return texts.stream()
            .filter(property -> shown.contains(property.name()))
            .findFirst()
            .or(() -> texts.stream()
                    .filter(property -> label.primaryKeys().contains(property.name()))
                    .findFirst())
            .orElse(texts.isEmpty() ? null : texts.getFirst());
}
```

- **Dòng 314.** [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.

### `SchemaExamples.value`

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.edge`](#schemaexamplesedge), [`SchemaExamples.literal`](#schemaexamplesliteral).*

```java 324
private String value(Label label, Property property) {
    List<String> values = samples.getOrDefault(label.name(), Map.of()).getOrDefault(property.name(), List.of());
    return values.isEmpty() ? "…" : values.getFirst();
}
```

### `SchemaExamples.literal`

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.edge`](#schemaexamplesedge).*

```java 329
private String literal(Label label, Property property) {
    return QuotedNames.escape(value(label, property));
}
```

### `SchemaExamples.quoted`

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.missing`](#schemaexamplesmissing), [`SchemaExamples.dated`](#schemaexamplesdated), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined), [`SchemaExamples.alone`](#schemaexamplesalone) và 1 chỗ khác.*

```java 333
private static String quoted(Label label) {
    return quoted(label.name());
}
```

### `SchemaExamples.quoted (2)`

*Ai gọi: [`SchemaExamples.vertex`](#schemaexamplesvertex), [`SchemaExamples.missing`](#schemaexamplesmissing), [`SchemaExamples.dated`](#schemaexamplesdated), [`SchemaExamples.february`](#schemaexamplesfebruary), [`SchemaExamples.through`](#schemaexamplesthrough), [`SchemaExamples.combined`](#schemaexamplescombined) và 3 chỗ khác.*

```java 337
private static String quoted(String name) {
    return QuotedNames.quote(name);
}
```

- **Dòng 338.** [`QuotedNames.quote`](#quotednamesquote): Tên loại hay tên thuộc tính, viết được vào câu Cypher.

## `SchemaText.java`

*Lớp, 110 dòng, `ai/ask/domain/SchemaText.java`.*

Viết schema thành chữ cho mô hình đọc. Ngắn hơn JSON nhiều lần, mà nói đủ những gì cần để viết câu truy vấn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`Status`](../schema/kieu.md#statusjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 16
public final class SchemaText {
    private static final int LONGEST = 60_000;

    private SchemaText() {}
```

### `SchemaText.write`

*Ai gọi: [`AnswerService.plan`](tra-loi.md#answerserviceplan), [`GraphTools.describeGraph`](mcp.md#graphtoolsdescribegraph).*

```java 21
public static String write(Schema schema) {
    return write(schema, Map.of());
}
```

### `SchemaText.write (2)`

- `samples`: tên loại, rồi tên thuộc tính, rồi vài giá trị có thật

*Ai gọi: [`QueryWriter.prepare`](#querywriterprepare), [`SchemaText.write`](#schematextwrite), [`TextExtractor.instructions`](rut-trich.md#textextractorinstructions).*

```java 26
public static String write(Schema schema, Map<String, Map<String, List<String>>> samples) {
    List<String> lines = new ArrayList<>();
    lines.add("Loại đỉnh:");
    schema.vertexLabels()
            .forEach(label -> lines.add("- " + label.name() + " (" + id(label) + ")" + properties(label, samples)));
    if (schema.vertexLabels().isEmpty()) {
        lines.add("(chưa có loại nào)");
    }
    lines.add("Loại cạnh:");
    List<EdgeLabel> edges = schema.edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .toList();
    edges.forEach(label -> lines.add("- " + label.name() + ": " + label.sourceLabel() + " -> " + label.targetLabel()
            + direction(label) + (label.parentLabel() == null ? "" : ", là loại con của " + label.parentLabel())
            + properties(label, samples)));
    if (edges.isEmpty()) {
        lines.add("(chưa có loại nào)");
    }
    String text = String.join("\n", lines);
    return text.length() <= LONGEST
            ? text
            : text.substring(0, text.lastIndexOf('\n', LONGEST)) + "\n(còn nữa nhưng quá dài nên không ghi hết)";
}
```

- **Dòng 29.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 35.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 39.** [`SchemaText.direction`](#schematextdirection): Hai đầu cùng một loại thì tên loại không cho biết chiều, nên phải nói rõ ai đứng bên nào của mũi tên.
- **Dòng 47.** `text.substring(0, text.lastIndexOf('\n', LONGEST))`: Đồ thị có hàng nghìn loại thì cắt, và nói rõ là đã cắt.

### `SchemaText.id`

Viết cách đặt ID bằng tiếng Việt cho AI đọc. AI biết ID là số hay chữ thì mới viết đúng `id(n) = 5` hay `id(n) = 'A5'`.

*Ai gọi: [`SchemaText.write`](#schematextwrite-2).*

```java 50
private static String id(VertexLabel label) {
    return switch (label.idStrategy()) {
        case PRIMARY_KEY -> "khóa chính: " + String.join(", ", label.primaryKeys());
        case CUSTOMIZE_STRING -> "ID là chữ, do người dùng đặt";
        case CUSTOMIZE_NUMBER -> "ID là số, do người dùng đặt";
        case CUSTOMIZE_UUID -> "ID là UUID, do người dùng đặt";
        case AUTOMATIC -> "ID do máy chủ tự sinh";
    };
}
```

- **Dòng 52.** `case PRIMARY_KEY`: Mỗi dòng ứng với một cách đặt ID ở [`VertexLabel`](../schema/kieu.md#vertexlabeljava). Không có `default`, nên thêm cách mới mà quên ở đây là không biên dịch được.

### `SchemaText.direction`

Hai đầu cùng một loại thì tên loại không cho biết chiều, nên phải nói rõ ai đứng bên nào của mũi tên.

"An quản_lý Bình": ai quản ai? Viết ví dụ ngay trong phần mô tả thì mô hình ít viết ngược chiều.

*Ai gọi: [`SchemaText.write`](#schematextwrite-2).*

```java 61
private static String direction(EdgeLabel label) {
    return label.sourceLabel().equals(label.targetLabel())
            ? " (\"A %s B\" là (A)-[:%s]->(B))".formatted(label.name().replace('_', ' '), label.name())
            : "";
}
```

### `SchemaText.properties`

*Ai gọi: [`SchemaText.write`](#schematextwrite-2).*

```java 67
private static String properties(Label label, Map<String, Map<String, List<String>>> samples) {
    if (label.properties().isEmpty()) {
        return "";
    }
    return ". Thuộc tính: "
            + label.properties().stream()
                    .map(property -> property.name() + " " + type(property) + indexed(label, property)
                            + examples(samples.getOrDefault(label.name(), Map.of())
                                    .getOrDefault(property.name(), List.of())))
                    .collect(Collectors.joining(", "));
}
```

- **Dòng 73.** [`SchemaText.indexed`](#schematextindexed): Mô hình biết chỗ nào có chỉ mục thì viết được câu chạy nhanh, và biết lúc nào tìm theo từ được.

### `SchemaText.examples`

*Ai gọi: [`SchemaText.properties`](#schematextproperties).*

```java 79
private static String examples(List<String> values) {
    return values.isEmpty() ? "" : " (ví dụ: " + String.join("; ", values) + ")";
}
```

### `SchemaText.type`

*Ai gọi: [`SchemaText.properties`](#schematextproperties).*

```java 83
private static String type(Property property) {
    return switch (property.cardinality()) {
        case SINGLE -> property.dataType().name();
        case LIST -> "danh sách " + property.dataType();
        case SET -> "tập hợp " + property.dataType();
    };
}
```

### `SchemaText.indexed`

Mô hình biết chỗ nào có chỉ mục thì viết được câu chạy nhanh, và biết lúc nào tìm theo từ được.

*Ai gọi: [`SchemaText.properties`](#schematextproperties).*

```java 92
private static String indexed(Label label, Property property) {
    boolean search = false;
    boolean other = false;
    for (Index index : label.propertyIndexes()) {
        if (index.status() != Status.CREATED || !index.fields().getFirst().equals(property.name())) {
            continue;
        }
        if (index.type() == Index.Type.SEARCH) {
            search = true;
        } else {
            other = true;
        }
    }
    if (search) {
        return " [có chỉ mục tìm theo từ]";
    }
    return other ? " [có chỉ mục]" : "";
}
```

- **Dòng 96.** `index.status() != Status.CREATED`: Chỉ mục đang xây thì chưa dùng được, đừng khoe với AI. `index.fields().getFirst().equals(property.name())`: Chỉ mục nhiều cột chỉ giúp được khi biết cột đầu.
- **Dòng 99.** `if (index.type() == Index.Type.SEARCH) {`: Tìm theo từ là khả năng mạnh hơn, nên khi có cả hai thì nói cái này.

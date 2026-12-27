# Hợp đồng, API và dịch vụ

Thuộc module [`query`](../query.md).

Trang này có 22 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`query/package-info.java`](#querypackage-infojava) | Khai báo package | Hỏi dữ liệu bằng Gremlin hoặc Cypher, và ghi lịch sử. |
| [`query/api/package-info.java`](#queryapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`GraphQueries.java`](#graphqueriesjava) | Interface | Chạy câu Gremlin và Cypher. |
| [`QueryEngine.java`](#queryenginejava) | Interface | Hiểu và chạy một ngôn ngữ truy vấn. |
| [`QueryJournal.java`](#queryjournaljava) | Interface | Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử. |
| [`QueryStatistics.java`](#querystatisticsjava) | Interface | Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người. |
| [`VertexSearch.java`](#vertexsearchjava) | Interface | Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn. |
| [`query/model/package-info.java`](#querymodelpackage-infojava) | Khai báo package | Kiểu dữ liệu mà miền khác cũng được dùng. |
| [`Language.java`](#languagejava) | Enum | Cách người dùng hỏi đồ thị: hai ngôn ngữ truy vấn, và các thuật toán chọn sẵn trên màn hình. |
| [`Path.java`](#pathjava) | Record | Một đường đi: đỉnh, cạnh, đỉnh, cạnh… theo thứ tự đi qua. |
| [`Query.java`](#queryjava) | Record | Một câu cần chạy. |
| [`QueryPlan.java`](#queryplanjava) | Record | Câu được chạy thế nào: qua những bước nào, bước nào tốn nhất. |
| [`ExploreController.java`](#explorecontrollerjava) | Controller | Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. |
| [`QueryController.java`](#querycontrollerjava) | Controller | Chạy câu Gremlin và Cypher, xem lại những câu đã chạy. |
| [`SavedQueryController.java`](#savedquerycontrollerjava) | Controller | Các câu hay dùng. |
| [`ExploreService.java`](#exploreservicejava) | Service | Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. |
| [`QueryAnswer.java`](#queryanswerjava) | Lớp | Gom kết quả của một câu, rồi trình bày thành ba dạng: hình, bảng và JSON. |
| [`QueryEngines.java`](#queryenginesjava) | Bean | Chọn đúng bộ máy cho ngôn ngữ của câu. |
| [`QueryLog.java`](#querylogjava) | Bean | Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại. |
| [`QueryService.java`](#queryservicejava) | Service | Chạy câu truy vấn, ngay hoặc ở nền, và nhớ lại những câu đã chạy. |
| [`QueryTask.java`](#querytaskjava) | Lớp | Chạy một câu truy vấn ở nền. |
| [`SavedQueryService.java`](#savedqueryservicejava) | Service | Các câu hay dùng của người đang gọi. |

## `query/package-info.java`

Hỏi dữ liệu bằng Gremlin hoặc Cypher, và ghi lịch sử. Thêm ngôn ngữ mới là thêm một `QueryEngine`.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `domain`: luật và dữ liệu riêng của miền, chỉ là Java
- `persistence`: đọc, ghi bảng SQL
- `cypher`: bộ chạy Cypher tự viết, chia theo thứ tự xử lý: `syntax` đọc câu thành cây, `check` kiểm tra nghĩa, `plan` chọn đường rẻ nhất, `match` tìm mẫu, `eval` tính biểu thức, `operator` gộp và sắp xếp, `run` nối các bước lại; `value` là các giá trị đi qua lúc chạy, `profile` đo từng bước
- `gremlin`: chạy Gremlin trên TinkerPop
- `search`: tìm đỉnh theo tên, cho ô tìm kiếm và cho hỏi đáp bằng AI

Đọc mã thì bắt đầu từ đây. Chạy một câu Cypher:
- `web.QueryController` gọi `application.QueryService`
- `execution.api.ExecutionService` giữ chỗ, đặt giới hạn thời gian và số dòng đọc
- `cypher.CypherEngine` đọc và kiểm tra câu
- `cypher.run.Interpreter` chạy; chỗ nào có MATCH thì `cypher.plan.Planner` chọn đường và `cypher.match.PatternMatcher` đi theo
- `application.QueryLog` ghi lại câu đã chạy, mất bao lâu, có hỏng không

Bài thử đi hết đường đó: `query/cypher/CypherTest`.

```java 35
@ApplicationModule(
        allowedDependencies = {
            "execution::api",
            "execution::session",
            "execution::traversal",
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "task::api",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.query;
```

- **Dòng 35.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `execution::api`, `execution::session`, `execution::traversal`, `graphdata::api`, `graphdata::model`, `schema::model`, `task::api`, `task::model`, `catalog::api`, `catalog::event`, `catalog::model`, `auth::api`, `auth::event`, `web::api`, `shared::paging`, `shared::runtime`, `shared::text`, `shared::error`.

## `query/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.query.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `GraphQueries.java`

*Interface, 33 dòng, `query/api/GraphQueries.java`.*

Chạy câu Gremlin và Cypher.

Cửa cho module khác, chủ yếu là [`ai`](../ai.md), hỏi bằng câu truy vấn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Language`](#languagejava), [`Query`](#queryjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 11
public interface GraphQueries {
```

- **Dòng 11.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `GraphQueries.Example`

Một câu hay dùng mà người hiện tại đã lưu.

```java 13
record Example(String name, String content) {}
```

- **Dòng 13.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `GraphQueries.read`

```java 19
Map<String, Object> read(Graph graph, Query query);
```

- **Dòng 19.** `Map<String, Object> read(Graph graph, Query query);`: Hai lớp bảo vệ: xem câu trước khi chạy, rồi chạy trong giao dịch chỉ đọc. Lớp thứ nhất có sót thì lớp thứ hai vẫn chặn. Tên nguyên tắc: *defense in depth*.

### `GraphQueries.verify`

```java 27
Query verify(Graph graph, Query query);
```

- **Dòng 27.** `Query verify(Graph graph, Query query);`: AI hay viết sai chiều mũi tên. Hàm này trả về câu đã sửa chiều, hoặc báo lỗi để AI viết lại.

### `GraphQueries.examples`

```java 30
List<Example> examples(Graph graph, Language language);
```

### `GraphQueries.submit`

```java 32
Task submit(Graph graph, Query query);
```

## `QueryEngine.java`

*Interface, 34 dòng, `query/api/QueryEngine.java`.*

Hiểu và chạy một ngôn ngữ truy vấn.

Mỗi ngôn ngữ một lớp cài đặt: [`GremlinEngine`](gremlin.md#gremlinenginejava) và [`CypherEngine`](cu-phap.md#cypherenginejava). Muốn thêm ngôn ngữ thứ ba thì viết thêm một lớp, không sửa gì ở nơi gọi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Language`](#languagejava), [`Path`](#pathjava), [`Query`](#queryjava), [`QueryPlan`](#queryplanjava).

### Khai báo

```java 11
public interface QueryEngine {
    Language language();

    /**
     * Chạy câu và đưa từng dòng kết quả cho {@code output}. Kết quả chỉ gồm Vertex và Edge của miền element,
     * {@link Path}, List, Map có khóa là chữ, và các giá trị thường.
     */
    void run(LimitedGraphSession graph, Query query, Output output);

    /** Như {@link GraphQueries#verify}. */
    Query verify(LimitedGraphSession graph, Query query);
```

- **Dòng 12.** `language`. Người làm: [`CypherEngine.language`](cu-phap.md#cypherenginelanguage), [`GremlinEngine.language`](gremlin.md#gremlinenginelanguage). Ai gọi: [`CypherFilter`](../algorithm/may-toan-do-thi.md#cypherfilter-tạo), [`QueryEngines`](#queryengines-tạo).
- **Dòng 18.** `run`. Người làm: [`CypherEngine.run`](cu-phap.md#cypherenginerun), [`GremlinEngine.run`](gremlin.md#gremlinenginerun). Ai gọi: [`CypherFilter.run`](../algorithm/may-toan-do-thi.md#cypherfilterrun), [`QueryEngines.run`](#queryenginesrun).
- **Dòng 21.** `verify`. Người làm: [`CypherEngine.verify`](cu-phap.md#cypherengineverify), [`GremlinEngine.verify`](gremlin.md#gremlinengineverify). Ai gọi: [`QueryEngines.verify`](#queryenginesverify).

### `QueryEngine.Output`

Nơi nhận kết quả, từng dòng một, để câu trả về nhiều dòng không phải nằm hết trong bộ nhớ.

Bộ máy không trả về danh sách mà **đẩy** từng dòng ra. Kết quả lớn vì vậy không phải nằm trọn trong bộ nhớ hai lần.

```java 24
interface Output {
    /** Đặt tên cột, gọi trước dòng đầu tiên. Không gọi thì mỗi dòng chỉ có một giá trị không tên. */
    void columns(List<String> names);

    /** Trả về false khi đã đủ kết quả; từ đó các dòng gửi thêm đều bị bỏ qua. */
    boolean row(List<Object> values);
```

- **Dòng 26.** `columns`. Người làm: [`QueryAnswer.columns`](#queryanswercolumns). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.explain`](chay.md#interpreterexplain).
- **Dòng 29.** `boolean row(List<Object> values);`: Trả về false là "đủ rồi, đừng tìm nữa". Đây là cách câu `MATCH … RETURN …` dừng ngay ở dòng thứ 1000. `row`. Người làm: [`QueryAnswer.row`](#queryanswerrow). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.sendRow`](chay.md#interpretersendrow), [`Interpreter.sendSteps`](chay.md#interpretersendsteps), [`GremlinEngine.send`](gremlin.md#gremlinenginesend-2).

### `QueryEngine.Output.plan`

Câu được chạy thế nào, khi người viết hỏi bằng EXPLAIN hoặc PROFILE.

*Người làm thật: [`QueryAnswer.plan`](#queryanswerplan). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.explain`](chay.md#interpreterexplain), [`GremlinEngine.send`](gremlin.md#gremlinenginesend-2).*

```java 32
default void plan(QueryPlan plan) {}
```

## `QueryJournal.java`

*Interface, 41 dòng, `query/api/QueryJournal.java`.*

Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử.

**Mượn từ thư viện**

- Hàm truyền như giá trị: `Function` (một vào, một ra), `LongFunction` (số nguyên lớn vào, một thứ ra), `LongSupplier` (trả một số nguyên lớn).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Language`](#languagejava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 12
public interface QueryJournal {
```

### `QueryJournal.Cost`

Nơi việc đang chạy cho biết nó đã đọc bao nhiêu. Xem lại được cả khi việc đó hỏng giữa chừng.

```java 14
final class Cost {
    private volatile LongSupplier reads = () -> 0;
```

- **Dòng 15.** `private volatile LongSupplier reads = () -> 0;`: Lưu **cách lấy số** chứ không lưu số. Câu hỏng giữa chừng thì hỏi lại vẫn ra số đã đọc tới lúc hỏng. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả. `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `QueryJournal.Cost.of`

*Ai gọi: [`AlgorithmService.run`](../algorithm/dich-vu.md#algorithmservicerun), [`QueryService.run`](#queryservicerun), [`QueryService.read`](#queryserviceread), [`QueryTask.run`](#querytaskrun).*

```java 17
public void of(LimitedGraphSession view) {
    reads = view.budget()::reads;
}
```

### `QueryJournal.Cost.reads`

*Ai gọi: [`QueryLog.record`](#querylogrecord), [`QueryLog.finish`](#querylogfinish).*

```java 21
public long reads() {
    return reads.getAsLong();
}
```

### `QueryJournal.record`

```java 27
<T> T record(Graph graph, Language language, String content, Function<Cost, T> work);
```

- **Dòng 27.** Bọc quanh việc chạy câu. Module [`algorithm`](../algorithm.md) cũng dùng, nên thuật toán có mặt trong lịch sử.

### `QueryJournal.submit`

```java 34
Task submit(Graph graph, Language language, String content, String type, String name, LongFunction<Object> input);
```

### `QueryJournal.finish`

```java 37
<T> T finish(long id, Function<Cost, T> work);
```

### `QueryJournal.failed`

```java 40
void failed(long id);
```

## `QueryStatistics.java`

*Interface, 32 dòng, `query/api/QueryStatistics.java`.*

Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người.

Cho màn hình "câu nào tốn máy nhất" ở phần Vận hành.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Language`](#languagejava).

### Khai báo

```java 8
public interface QueryStatistics {
```

### `QueryStatistics.Usage`

Những lần chạy có chung một dạng câu trên cùng một đồ thị. Mọi khoảng thời gian tính bằng mili giây.

- `shape`: câu sau khi thay các giá trị cụ thể bằng dấu hỏi
- `sample`: nguyên văn của lần chạy lâu nhất, để mở ra xem lại
- `reads`: số đỉnh và cạnh đã đọc trong lần đọc nhiều nhất, 0 nếu không đếm được
- `failed`: số lần chạy hỏng

```java 17
record Usage(
        long graphId,
        Language language,
        String shape,
        String sample,
        long times,
        long average,
        long longest,
        long total,
        long reads,
        long failed,
        LocalDateTime lastRun) {}
```

- **Dòng 20.** `String shape`: Dạng câu đã bỏ giá trị cụ thể, xem [`QueryShape`](lich-su.md#queryshapejava).
- **Dòng 25.** `long total`: Một câu 5 giây chạy một lần thì ít đáng lo hơn câu 50 mili giây chạy một triệu lần. Vì vậy xếp theo **tổng**.

### `QueryStatistics.costliest`

```java 31
List<Usage> costliest(LocalDateTime since, int limit);
```

## `VertexSearch.java`

*Interface, 59 dòng, `query/api/VertexSearch.java`.*

Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn. Không phân biệt hoa thường và dấu: "nguyen an" ra cả "Nguyễn Văn An".

Tìm đỉnh bằng lời thường. Ô tìm kiếm trên màn hình và phần hỏi đáp bằng AI đều dùng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 14
public interface VertexSearch {
```

### `VertexSearch.Found`

- `vertices`: khớp nhất đứng trước
- `complete`: false nếu đồ thị quá lớn mà không có chỉ mục giúp được, nên có thể còn sót

```java 19
record Found(List<Vertex> vertices, boolean complete) {}
```

- **Dòng 19.** `boolean complete`: Nói thật với người dùng là có thể còn sót, thay vì giả vờ đã tìm hết.

### `VertexSearch.Named`

Một đỉnh được gọi đúng tên.

- `property`: thuộc tính giữ tên đó, null nếu tên đó là ID của đỉnh

```java 26
record Named(Vertex vertex, String property) {
```

### `VertexSearch.Named.name`

Tên, viết như trong dữ liệu.

*Ai gọi: [`EntityLinker.sure`](../ai/viet-cau.md#entitylinkersure), [`GeneralQuestion.condition`](../ai/viet-cau.md#generalquestioncondition).*

```java 28
public String name() {
    return String.valueOf(
            property == null ? vertex.id() : vertex.properties().get(property));
}
```

- **Dòng 30.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `VertexSearch.named`

```java 35
Found named(LimitedGraphSession view, Collection<String> names, int limit);
```

### `VertexSearch.typed`

```java 42
Found typed(LimitedGraphSession view, String text, String label, int limit);
```

### `VertexSearch.called`

```java 50
Map<String, List<Vertex>> called(LimitedGraphSession view, VertexLabel label, Collection<String> names);
```

### `VertexSearch.mentioned`

```java 58
Map<String, List<Named>> mentioned(LimitedGraphSession view, Collection<String> phrases);
```

## `query/model/package-info.java`

Kiểu dữ liệu mà miền khác cũng được dùng.

```java 2
@NamedInterface("model")
package vn.graphplatform.query.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `Language.java`

*Enum, 15 dòng, `query/model/Language.java`.*

Cách người dùng hỏi đồ thị: hai ngôn ngữ truy vấn, và các thuật toán chọn sẵn trên màn hình.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng).

### Khai báo

```java 6
public enum Language {
    GREMLIN,
    CYPHER,
    ALGORITHM;
```

- **Dòng 6.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Language.task`

Tên loại tác vụ khi câu chạy ở nền. Giao diện dựa vào tên này để cho xem kết quả.

*Ai gọi: [`AskController.view`](../ai/viet-cau.md#askcontrollerview), [`AlgorithmTask`](../algorithm/dich-vu.md#algorithmtaskjava), [`SimilarService.lastPreparing`](../algorithm/dich-vu.md#similarservicelastpreparing), [`QueryService.submit`](#queryservicesubmit), [`QueryTask.type`](#querytasktype).*

```java 12
public String task() {
    return name().toLowerCase(Locale.ROOT);
}
```

- **Dòng 13.** `name().toLowerCase(Locale.ROOT)`: Luôn ghi `Locale.ROOT`. Trên máy cài tiếng Thổ Nhĩ Kỳ, chữ `I` thường hóa thành `ı` không chấm và tên loại tác vụ sẽ sai. `toLowerCase` của `String`: đổi về chữ thường.

## `Path.java`

*Record, 15 dòng, `query/model/Path.java`.*

Một đường đi: đỉnh, cạnh, đỉnh, cạnh… theo thứ tự đi qua. Gremlin còn cho phép cả giá trị thường nằm trong đó.

- `labels`: tên đặt bằng `as()` cho từng bước, chỉ Gremlin mới có

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

### Khai báo

```java 11
public record Path(List<Object> steps, List<Set<String>> labels) {
```

### `Path (tạo)`

*Ai gọi: [`Evaluator.plain`](gia-tri.md#evaluatorplain), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath).*

```java 12
public Path(List<Object> steps) {
    this(steps, steps.stream().map(step -> Set.<String>of()).toList());
}
```

- **Dòng 12.** `public Path(List<Object> steps)`: Hàm khởi tạo rút gọn cho Cypher, vốn không đặt tên cho từng bước.
- **Dòng 13.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `of` của `Set`: tập hợp ghi sẵn, không sửa được.

## `Query.java`

*Record, 32 dòng, `query/model/Query.java`.*

Một câu cần chạy.

- `parameters`: giá trị của các tham số trong câu: `$tên` trong Cypher, `tên` trong Gremlin

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 13
public record Query(Language language, String text, Map<String, Object> parameters) {
    private static final int LONGEST = 20_000;
    private static final Pattern MEASURED = Pattern.compile("^\\s*+(?i:explain|profile)\\s++");
```

- **Dòng 14.** `private static final int LONGEST = 20_000;`: Câu dài hơn thường do máy sinh ra. Chặn để bộ đọc câu không phải làm việc vô ích. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 15.** `Pattern.compile("^\\s*+(?i:explain|profile)\\s++")`: `(?i:…)` là không phân biệt hoa thường. `*+` và `++` là kiểu tham lam không lùi lại, tránh biểu thức chạy lâu với chữ cố tình viết xấu. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `Query.checkText`

*Ai gọi: [`QueryService.run`](#queryservicerun), [`QueryService.explain`](#queryserviceexplain), [`QueryService.read`](#queryserviceread), [`QueryService.verify`](#queryserviceverify), [`QueryService.submit`](#queryservicesubmit), [`SavedQueryService.checked`](#savedqueryservicechecked).*

```java 17
public static void checkText(String text) {
    check(text != null && !text.isBlank(), "Chưa có câu truy vấn");
    check(text.length() <= LONGEST, "Câu truy vấn dài tối đa %d ký tự", LONGEST);
}
```

- **Dòng 18.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.

### `Query (tạo)`

*Ai gọi: [`AnswerService.byQuery`](../ai/tra-loi.md#answerservicebyquery), [`QueryWriter.verified`](../ai/viet-cau.md#querywriterverified), [`GraphTools.queryGraph`](../ai/mcp.md#graphtoolsquerygraph), [`CypherFilter.run`](../algorithm/may-toan-do-thi.md#cypherfilterrun), [`QueryTask.run`](#querytaskrun), [`CypherEngine.verify`](cu-phap.md#cypherengineverify) và 2 chỗ khác. Kiểm thử gọi thẳng: `AskTest`, `QueryLimitTest`, `CypherTest`, `ParallelQueryTest` và 4 lớp khác.*

```java 22
public Query {
    if (parameters == null) {
        parameters = Map.of();
    }
}
```

- **Dòng 24.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `Query.explained`

Cũng câu Cypher này, nhưng chỉ hỏi nó sẽ được chạy thế nào.

*Ai gọi: [`QueryService.explain`](#queryserviceexplain).*

```java 29
public Query explained() {
    return new Query(language, "EXPLAIN " + MEASURED.matcher(text).replaceFirst(""), parameters);
}
```

- **Dòng 30.** `"EXPLAIN " + MEASURED.matcher(text).replaceFirst("")`: Người dùng đã viết sẵn `PROFILE` ở đầu thì bỏ đi, nếu không bấm "Xem cách chạy" lại thành chạy thật. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

## `QueryPlan.java`

*Record, 34 dòng, `query/model/QueryPlan.java`.*

Câu được chạy thế nào: qua những bước nào, bước nào tốn nhất.

- `measured`: true là câu đã chạy và đây là số đo được (PROFILE); false là mới chỉ ước lượng, câu chưa chạy (EXPLAIN)
- `advice`: cách làm cho câu nhanh hơn, có thể rỗng

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 12
public record QueryPlan(boolean measured, List<Step> steps, List<Advice> advice) {
```

### `QueryPlan.Step`

- `operator`: tên bước theo cách gọi của Neo4j, ví dụ NodeIndexSeek
- `name`: bước này làm gì, bằng lời thường
- `expectedRows`: ước lượng số dòng đưa ra, null nếu không ước lượng được
- `rows`: số dòng đã đưa ra, null nếu câu chưa chạy; `reads` và `micros` cũng vậy
- `reads`: số đỉnh và cạnh đã đọc ở riêng bước này
- `micros`: thời gian của riêng bước này, tính bằng phần triệu giây
- `inner`: các bước của câu con nằm trong bước này

```java 22
public record Step(
        String operator,
        String name,
        String detail,
        Long expectedRows,
        Long rows,
        Long reads,
        Long micros,
        List<Step> inner) {}
```

- **Dòng 26.** `Long expectedRows`: So cột này với `rows`: đoán 10 mà thật ra 100.000 là chỗ kế hoạch sai, và là nơi nên xem chỉ mục.

### `QueryPlan.Advice`

- `script`: lệnh schema để làm theo lời khuyên, null nếu không có

```java 33
public record Advice(String text, String script) {}
```

## `ExploreController.java`

*Controller, 147 dòng, `query/web/ExploreController.java`.*

Xem và đi dần trong đồ thị mà không phải viết câu truy vấn.

Các địa chỉ cho màn hình bấm chuột: tìm, xem trước, mở rộng một đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`GraphJson`](../graphdata/kieu.md#graphjsonjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`ExploreService`](#exploreservicejava), [`ExploreService.VertexPage`](#exploreservicejava), [`Surroundings`](lich-su.md#surroundingsjava), [`VertexExpansion`](lich-su.md#vertexexpansionjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 30
@RestController
@RequestMapping(ApiPaths.GRAPH)
class ExploreController {
    private static final int MAX_PAGE = 100;
    private static final int MAX_EDGES_PER_LABEL = 1000;

    private final GraphCatalog graphs;
    private final ExploreService explorer;

    ExploreController(GraphCatalog graphs, ExploreService explorer) {
        this.graphs = graphs;
        this.explorer = explorer;
    }
```

- **Dòng 30.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 31.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 36.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 37.** `explorer`: [`ExploreService`](#exploreservicejava). Xem và đi dần trong đồ thị mà không phải viết câu truy vấn.
- **Dòng 39.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.
- **Dòng 40.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `ExploreController.SearchResponse`

- `next`: chỗ để xem tiếp, null là hết
- `complete`: false nếu đồ thị quá lớn nên có thể còn đỉnh khớp mà chưa dò tới

```java 48
record SearchResponse(List<Map<String, Object>> vertices, String next, boolean complete) {
```

### `ExploreController.SearchResponse.of`

*Ai gọi: [`ExploreController.search`](#explorecontrollersearch).*

```java 49
static SearchResponse of(VertexPage page) {
    List<Map<String, Object>> shown =
            page.vertices().stream().map(GraphJson::of).toList();
    return new SearchResponse(shown, page.next(), page.complete());
}
```

- **Dòng 51.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `ExploreController.EdgeCondition`

```java 56
record EdgeCondition(String key, String operator, Object value) {
```

### `ExploreController.EdgeCondition.toCondition`

*Ai gọi: [`ExploreController.ExpandRequest.toConditions`](#explorecontrollerexpandrequesttoconditions).*

```java 57
Condition toCondition() {
    check(key != null && operator != null, "Điều kiện chưa đủ thuộc tính và cách so sánh");
    try {
        return new Condition(key, Operator.valueOf(operator.toUpperCase(Locale.ROOT)), value);
    } catch (IllegalArgumentException e) {
        throw bad("Không có cách so sánh '%s'", operator);
    }
}
```

- **Dòng 58.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 61.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 62.** `throw bad("Không có cách so sánh '%s'", operator);`: `valueOf` ném lỗi tiếng Anh. Bắt lại và nói bằng tiếng Việt.

### `ExploreController.ExpandRequest`

- `edgeLabel`: loại cạnh muốn đi theo, bỏ trống là mọi loại
- `direction`: bỏ trống là cả hai chiều
- `conditions`: điều kiện về thuộc tính của cạnh

```java 72
record ExpandRequest(
        Object vertexId,
        String vertexLabel,
        String edgeLabel,
        Direction direction,
        List<EdgeCondition> conditions) {
```

### `ExploreController.ExpandRequest.toExpansion`

*Ai gọi: [`ExploreController.expand`](#explorecontrollerexpand).*

```java 78
VertexExpansion toExpansion() {
    List<String> labels = edgeLabel == null ? List.of() : List.of(edgeLabel);
    Direction chosen = direction == null ? Direction.BOTH : direction;
    return new VertexExpansion(vertexLabel, vertexId, labels, chosen, toConditions());
}
```

- **Dòng 79.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `ExploreController.ExpandRequest.toConditions`

*Ai gọi: [`ExploreController.ExpandRequest.toExpansion`](#explorecontrollerexpandrequesttoexpansion).*

```java 84
private List<Condition> toConditions() {
    if (conditions == null) {
        return List.of();
    }
    return conditions.stream().map(EdgeCondition::toCondition).toList();
}
```

### `ExploreController.search`

Ô tìm kiếm cho người không biết ngôn ngữ truy vấn. Chưa gõ gì thì lật từng trang đỉnh.

- `text`: tên hoặc bất kỳ chữ nào trong thuộc tính, không cần dấu, từ cuối có thể gõ dở
- `after`: `next` của trang trước, chỉ dùng khi chưa gõ gì

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/search`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này. Kiểm thử gọi thẳng: `ExploreTest`.*

```java 98
@Allow.GraphReader
@GetMapping("/search")
SearchResponse search(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam(defaultValue = "") String text,
        @RequestParam(required = false) String label,
        @RequestParam(required = false) String after,
        @RequestParam(defaultValue = "30") int size) {
    check(size >= 1 && size <= MAX_PAGE, "Mỗi lần xem được từ 1 đến %d đỉnh", MAX_PAGE);
    return SearchResponse.of(explorer.searchVertices(graphs.get(space, graph), text, label, after, size));
}
```

- **Dòng 98.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 99.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/search`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 101.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 103.** [`@RequestParam`](../annotation.md#requestparam) trên `text`: Lấy từ phần sau dấu `?`, không gửi thì là ``.
- **Dòng 104.** [`@RequestParam`](../annotation.md#requestparam) trên `label`, `after`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 106.** [`@RequestParam`](../annotation.md#requestparam) trên `size`: Lấy từ phần sau dấu `?`, không gửi thì là `30`.
- **Dòng 108.** [`ExploreService.searchVertices`](#exploreservicesearchvertices): Tìm đỉnh bằng chữ.

### `ExploreController.preview`

Hình ban đầu khi mở một đồ thị.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/preview`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này. Kiểm thử gọi thẳng: `ExploreTest`.*

```java 112
@Allow.GraphReader
@GetMapping("/preview")
Object preview(@PathVariable String space, @PathVariable String graph) {
    return explorer.previewGraph(graphs.get(space, graph));
}
```

- **Dòng 112.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 113.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/preview`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 115.** [`ExploreService.previewGraph`](#exploreservicepreviewgraph): Hình ban đầu khi mở một đồ thị: ưu tiên những đỉnh có cạnh, còn chỗ thì thêm đỉnh đứng riêng.

### `ExploreController.surroundings`

Mọi điều đồ thị biết về một đỉnh, để đọc chứ không để vẽ.

- `edgeLabel`: chỉ xem loại quan hệ này, để xem hết một loại có nhiều cạnh
- `size`: mỗi loại quan hệ lấy tối đa ngần này cạnh

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/surroundings`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này. Kiểm thử gọi thẳng: `ExploreTest`.*

```java 124
@Allow.GraphReader
@GetMapping("/surroundings")
Surroundings surroundings(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam String id,
        @RequestParam String label,
        @RequestParam(name = "edge_label", required = false) String edgeLabel,
        @RequestParam(defaultValue = "30") int size) {
    check(
            size >= 1 && size <= MAX_EDGES_PER_LABEL,
            "Mỗi loại quan hệ xem được từ 1 đến %d cạnh",
            MAX_EDGES_PER_LABEL);
    return explorer.describeSurroundings(graphs.get(space, graph), label, id, edgeLabel, size);
}
```

- **Dòng 124.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 125.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/surroundings`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 129.** [`@RequestParam`](../annotation.md#requestparam) trên `id`, `label`: Lấy từ phần sau dấu `?`.
- **Dòng 131.** [`@RequestParam`](../annotation.md#requestparam) trên `edgeLabel`: Lấy từ phần sau dấu `?`, tên `edge_label`, không bắt buộc.
- **Dòng 132.** [`@RequestParam`](../annotation.md#requestparam) trên `size`: Lấy từ phần sau dấu `?`, không gửi thì là `30`.
- **Dòng 137.** [`ExploreService.describeSurroundings`](#exploreservicedescribesurroundings): Mọi điều đồ thị biết về một đỉnh, để đọc chứ không để vẽ.

### `ExploreController.expand`

Các cạnh gắn với một đỉnh và những đỉnh ở đầu kia. Tên đường dẫn là do giao diện đang gọi như vậy.

Tên địa chỉ `gremlin-query` với `PUT` là của Hubble.

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-query`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này. Kiểm thử gọi thẳng: `ExploreTest`.*

```java 141
@Audit("")
@Allow.GraphReader
@PutMapping("/gremlin-query")
Object expand(@PathVariable String space, @PathVariable String graph, @RequestBody ExpandRequest form) {
    return explorer.expandVertex(graphs.get(space, graph), form.toExpansion());
}
```

- **Dòng 141.** [`@Audit`](../annotation.md#audit) Địa chỉ này chỉ đọc nên không ghi nhật ký, tên để trống.
- **Dòng 142.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 143.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/gremlin-query`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 144.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.
- **Dòng 145.** [`ExploreService.expandVertex`](#exploreserviceexpandvertex): Các cạnh gắn với một đỉnh và những đỉnh ở đầu kia, ở dạng để vẽ.

## `QueryController.java`

*Controller, 120 dòng, `query/web/QueryController.java`.*

Chạy câu Gremlin và Cypher, xem lại những câu đã chạy.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`QueryService`](#queryservicejava), [`QueryService.Entry`](#queryservicejava), [`QueryHistory`](lich-su.md#queryhistoryjava), [`Language`](#languagejava), [`Query`](#queryjava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 27
@RestController
@RequestMapping(ApiPaths.GRAPH)
class QueryController {
    private final GraphCatalog graphs;
    private final QueryService queries;

    QueryController(GraphCatalog graphs, QueryService queries) {
        this.graphs = graphs;
        this.queries = queries;
    }
```

- **Dòng 27.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 28.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH`.
- **Dòng 30.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 31.** `queries`: [`QueryService`](#queryservicejava). Chạy câu truy vấn, ngay hoặc ở nền, và nhớ lại những câu đã chạy.

### `QueryController.QueryForm`

- `parameters`: giá trị của các tham số trong câu, có thể không gửi
- `readOnly`: câu do AI viết: có ghi thì bị từ chối

```java 42
record QueryForm(String content, Map<String, Object> parameters, boolean readOnly) {
```

- **Dòng 42.** `boolean readOnly`: Màn hình gửi `true` khi câu do AI viết.

### `QueryController.QueryForm.query`

*Ai gọi: [`QueryController.explain`](#querycontrollerexplain), [`QueryController.run`](#querycontrollerrun), [`QueryController.gremlinTask`](#querycontrollergremlintask), [`QueryController.cypherTask`](#querycontrollercyphertask).*

```java 43
Query query(Language language) {
    return new Query(language, content, parameters);
}
```

### `QueryController.gremlin`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-query`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 48
@Audit(value = "Chạy Gremlin", often = true)
@Allow.GraphRunner
@PostMapping("/gremlin-query")
Object gremlin(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
    return run(graphs.get(space, graph), form, Language.GREMLIN);
}
```

- **Dòng 48.** `@Audit(value = "Chạy Gremlin", often = true)`: `often` đánh dấu thao tác xảy ra rất nhiều, để nhật ký xử lý nhẹ hơn. [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy Gremlin". `often = true`: xảy ra rất nhiều nên gom lại rồi mới ghi.
- **Dòng 49.** `@Allow.GraphRunner`: Phải có quyền chạy câu truy vấn, mạnh hơn quyền chỉ xem. [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 50.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/gremlin-query`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 51.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ. [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `QueryController.cypher`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/cypher`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 55
@Audit(value = "Chạy Cypher", often = true)
@Allow.GraphRunner
@PostMapping("/cypher")
Object cypher(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
    return run(graphs.get(space, graph), form, Language.CYPHER);
}
```

- **Dòng 55.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy Cypher". `often = true`: xảy ra rất nhiều nên gom lại rồi mới ghi.
- **Dòng 56.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 57.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/cypher`, tính tiếp từ địa chỉ gốc của controller.

### `QueryController.explain`

Câu này sẽ được chạy qua những bước nào. Chỉ ước lượng, không chạy câu và không ghi vào lịch sử.

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/cypher/explain`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 63
@Audit(value = "Xem cách chạy câu Cypher", often = true)
@Allow.GraphRunner
@PostMapping("/cypher/explain")
Object explain(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
    return queries.explain(graphs.get(space, graph), form.query(Language.CYPHER));
}
```

- **Dòng 63.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xem cách chạy câu Cypher". `often = true`: xảy ra rất nhiều nên gom lại rồi mới ghi.
- **Dòng 64.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 65.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/cypher/explain`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 67.** [`QueryService.explain`](#queryserviceexplain): Chỉ tính các bước, không chạy câu, nên không có gì để ghi vào lịch sử.

### `QueryController.run`

*Ai gọi: [`QueryController.gremlin`](#querycontrollergremlin), [`QueryController.cypher`](#querycontrollercypher).*

```java 70
private Object run(Graph graph, QueryForm form, Language language) {
    return form.readOnly() ? queries.read(graph, form.query(language)) : queries.run(graph, form.query(language));
}
```

- **Dòng 71.** [`QueryService.read`](#queryserviceread): Chạy một câu chỉ được đọc, ví dụ câu do AI viết.

### `QueryController.gremlinTask`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-query/async-task`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 74
@Audit("Chạy Gremlin ở nền")
@Allow.GraphRunner
@PostMapping("/gremlin-query/async-task")
Object gremlinTask(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
    return Map.of(
            "task_id",
            queries.submit(graphs.get(space, graph), form.query(Language.GREMLIN))
                    .id());
}
```

- **Dòng 74.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy Gremlin ở nền".
- **Dòng 75.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 76.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/gremlin-query/async-task`, tính tiếp từ địa chỉ gốc của controller.

### `QueryController.cypherTask`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/cypher/async-task`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 84
@Audit("Chạy Cypher ở nền")
@Allow.GraphRunner
@PostMapping("/cypher/async-task")
Object cypherTask(@PathVariable String space, @PathVariable String graph, @RequestBody QueryForm form) {
    return Map.of(
            "task_id",
            queries.submit(graphs.get(space, graph), form.query(Language.CYPHER))
                    .id());
}
```

- **Dòng 84.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Chạy Cypher ở nền".
- **Dòng 85.** [`@Allow.GraphRunner`](../annotation.md#allowgraphrunner) Chỉ người được chạy truy vấn và thuật toán trên đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 86.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới `/cypher/async-task`, tính tiếp từ địa chỉ gốc của controller.

### `QueryController.history`

- `type`: 1 là thuật toán, 6 là Gremlin, 7 là Cypher: số hiệu mà giao diện quy định sẵn

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/execute-histories`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 95
@Allow.GraphReader
@GetMapping("/execute-histories")
Object history(@PathVariable String space, @PathVariable String graph, @RequestParam int type, Paging paging) {
    Language language = switch (type) {
        case 1 -> Language.ALGORITHM;
        case 6 -> Language.GREMLIN;
        case 7 -> Language.CYPHER;
        default -> throw bad("Không có loại lịch sử %d", type);
    };
    return queries.history(graphs.get(space, graph), language, paging).map(QueryController::view);
}
```

- **Dòng 95.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 96.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới `/execute-histories`, tính tiếp từ địa chỉ gốc của controller.
- **Dòng 97.** [`@RequestParam`](../annotation.md#requestparam) trên `type`: Lấy từ phần sau dấu `?`.
- **Dòng 98.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 99.** `case 1 -> Language.ALGORITHM;`: Số 1, 6, 7 là của Hubble. Đổi thành `enum` ở ngay cửa vào, bên trong không ai phải nhớ số.

### `QueryController.view`

*Ai gọi: [`QueryController.history`](#querycontrollerhistory).*

```java 107
private static Map<String, Object> view(Entry entry) {
    QueryHistory history = entry.history();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", history.id());
    view.put("type", history.language() + (history.taskId() == null ? "" : "_ASYNC"));
    view.put("content", history.content());
    view.put("status", entry.status());
    view.put("duration", entry.unfinished() ? null : history.duration());
    view.put("failure_reason", history.error());
    view.put("task_id", history.taskId());
    view.put("create_time", history.createdAt());
    return view;
}
```

- **Dòng 114.** [`QueryService.Entry.unfinished`](#queryserviceentryunfinished): Chưa chạy xong hoặc bị hủy giữa chừng, nên không biết đã chạy bao lâu.

## `SavedQueryController.java`

*Controller, 97 dòng, `query/web/SavedQueryController.java`.*

Các câu hay dùng. Mỗi người chỉ thấy câu của mình.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Allow`](../auth/hop-dong.md#allowjava), [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SavedQueryService`](#savedqueryservicejava), [`SavedQuery`](lich-su.md#savedqueryjava), [`Language`](#languagejava), [`Names`](../shared/chung.md#namesjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`ApiPaths`](../web/http.md#apipathsjava), [`Audit`](../web/http.md#auditjava).

### Khai báo

```java 29
@RestController
@RequestMapping(ApiPaths.GRAPH + "/gremlin-collections")
class SavedQueryController {
    private final GraphCatalog graphs;
    private final SavedQueryService saved;

    SavedQueryController(GraphCatalog graphs, SavedQueryService saved) {
        this.graphs = graphs;
        this.saved = saved;
    }
```

- **Dòng 29.** [`@RestController`](../annotation.md#restcontroller) Lớp nhận yêu cầu HTTP, kết quả của hàm được đổi thành JSON.
- **Dòng 30.** [`@RequestMapping`](../annotation.md#requestmapping) Địa chỉ gốc của cả lớp: `ApiPaths.GRAPH + "/gremlin-collections"`.
- **Dòng 32.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.
- **Dòng 33.** `saved`: [`SavedQueryService`](#savedqueryservicejava). Các câu hay dùng của người đang gọi.

### `SavedQueryController.SavedForm`

```java 40
record SavedForm(String name, String content, Language type) {}
```

### `SavedQueryController.page`

Mới nhất đứng trước, trừ khi yêu cầu xếp khác.

*Địa chỉ: `GET /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-collections`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 43
@Allow.GraphReader
@GetMapping
Object page(
        @PathVariable String space,
        @PathVariable String graph,
        @RequestParam Language type,
        @RequestParam(required = false) String content,
        @RequestParam(name = "time_order", required = false) String byTime,
        @RequestParam(name = "name_order", required = false) String byName,
        Paging paging) {
    List<SavedQuery> found = Names.search(
            saved.mine(graphs.get(space, graph), type), content, query -> query.name() + "\n" + query.content());
    if (byName != null) {
        found = sorted(found, Comparator.comparing(SavedQuery::name, String.CASE_INSENSITIVE_ORDER), byName);
    } else if (byTime != null) {
        found = sorted(found, Comparator.comparing(SavedQuery::id), byTime);
    }
    return Page.cut(found, paging);
}
```

- **Dòng 43.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 44.** [`@GetMapping`](../annotation.md#getmapping) Nhận yêu cầu GET tới chính địa chỉ gốc của controller.
- **Dòng 46.** [`@PathVariable`](../annotation.md#pathvariable) trên `space`, `graph`: Lấy từ phần `{…}` cùng tên trong địa chỉ.
- **Dòng 48.** [`@RequestParam`](../annotation.md#requestparam) trên `type`: Lấy từ phần sau dấu `?`.
- **Dòng 49.** [`@RequestParam`](../annotation.md#requestparam) trên `content`: Lấy từ phần sau dấu `?`, không bắt buộc.
- **Dòng 50.** [`@RequestParam`](../annotation.md#requestparam) trên `byTime`: Lấy từ phần sau dấu `?`, tên `time_order`, không bắt buộc.
- **Dòng 51.** [`@RequestParam`](../annotation.md#requestparam) trên `byName`: Lấy từ phần sau dấu `?`, tên `name_order`, không bắt buộc.
- **Dòng 53.** [`Names.search`](../shared/chung.md#namessearch): Những mục có tên chứa `query`, không phân biệt hoa thường.
- **Dòng 54.** [`SavedQueryService.mine`](#savedqueryservicemine): Mới nhất đứng trước.
- **Dòng 56.** `comparing` của `Comparator`: sắp theo một giá trị của phần tử.
- **Dòng 60.** `Page.cut(found, paging)`: Mỗi người tối đa 500 câu mỗi loại, nên lấy hết rồi cắt trong bộ nhớ là đủ nhanh.

### `SavedQueryController.create`

*Địa chỉ: `POST /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-collections`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 63
@Audit("Lưu câu hay dùng")
@Allow.GraphReader
@PostMapping
Object create(@PathVariable String space, @PathVariable String graph, @RequestBody SavedForm form) {
    about(form.name());
    return saved.create(graphs.get(space, graph), form.name(), form.content(), form.type());
}
```

- **Dòng 63.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Lưu câu hay dùng".
- **Dòng 64.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 65.** [`@PostMapping`](../annotation.md#postmapping) Nhận yêu cầu POST tới chính địa chỉ gốc của controller.
- **Dòng 66.** [`@RequestBody`](../annotation.md#requestbody) trên `form`: Đổi thân JSON của yêu cầu thành đối tượng này.

### `SavedQueryController.update`

*Địa chỉ: `PUT /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-collections/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 71
@Audit("Sửa câu đã lưu")
@Allow.GraphReader
@PutMapping("/{id}")
Object update(
        @PathVariable String space,
        @PathVariable String graph,
        @PathVariable long id,
        @RequestBody SavedForm form) {
    about(form.name());
    return saved.update(graphs.get(space, graph), id, form.name(), form.content());
}
```

- **Dòng 71.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Sửa câu đã lưu".
- **Dòng 72.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 73.** [`@PutMapping`](../annotation.md#putmapping) Nhận yêu cầu PUT tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `SavedQueryController.delete`

*Địa chỉ: `DELETE /api/v1.3/graphspaces/{space}/graphs/{graph}/gremlin-collections/{id}`. Ai gọi: Spring MVC, khi có yêu cầu HTTP tới địa chỉ này.*

```java 83
@Audit("Xóa câu đã lưu")
@Allow.GraphReader
@DeleteMapping("/{id}")
void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
    Graph found = graphs.get(space, graph);
    about(saved.get(found, id).name());
    saved.delete(found, id);
}
```

- **Dòng 83.** [`@Audit`](../annotation.md#audit) Ghi vào nhật ký: "Xóa câu đã lưu".
- **Dòng 84.** [`@Allow.GraphReader`](../annotation.md#allowgraphreader) Chỉ người xem được ít nhất một phần của đồ thị được gọi. Người khác nhận mã 403.
- **Dòng 85.** [`@DeleteMapping`](../annotation.md#deletemapping) Nhận yêu cầu DELETE tới `/{id}`, tính tiếp từ địa chỉ gốc của controller.

### `SavedQueryController.sorted`

*Ai gọi: [`SavedQueryController.page`](#savedquerycontrollerpage).*

```java 92
private static List<SavedQuery> sorted(List<SavedQuery> queries, Comparator<SavedQuery> order, String direction) {
    return queries.stream()
            .sorted(direction.equals("asc") ? order : order.reversed())
            .toList();
}
```

- **Dòng 94.** `sorted` của `Stream`: sắp thứ tự. `reversed` của `Comparator`: đảo chiều sắp.

## `ExploreService.java`

*Service, 165 dòng, `query/application/ExploreService.java`.*

Xem và đi dần trong đồ thị mà không phải viết câu truy vấn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `AtomicInteger` (số đếm nhiều luồng tăng an toàn).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`ResultSlice`](../graphdata/kieu.md#resultslicejava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexSearch`](#vertexsearchjava), [`Surroundings`](lich-su.md#surroundingsjava), [`VertexExpansion`](lich-su.md#vertexexpansionjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava).

### Khai báo

```java 27
@Service
public class ExploreService {
    /** Nhiều hơn thì hình rối, không còn nhìn ra gì. */
    public static final int DRAWN_VERTICES = 300;

    /**
     * Mở rộng một đỉnh có điều kiện thì chỉ xét chừng này cạnh, để một đỉnh có hàng triệu cạnh không giữ máy chủ quá
     * lâu.
     */
    private static final int EXAMINED_EDGES = 200_000;

    private final GraphDataService data;
    private final ExecutionService runner;
    private final VertexSearch vertexSearch;

    ExploreService(GraphDataService data, ExecutionService runner, VertexSearch vertexSearch) {
        this.data = data;
        this.runner = runner;
        this.vertexSearch = vertexSearch;
    }
```

- **Dòng 27.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 38.** `data`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.
- **Dòng 39.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 40.** `vertexSearch`: [`VertexSearch`](#vertexsearchjava). Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn.

### `ExploreService.VertexPage`

- `next`: chỗ để xem tiếp, null là hết
- `complete`: false nếu đồ thị quá lớn nên có thể còn đỉnh khớp mà chưa dò tới

```java 52
public record VertexPage(List<Vertex> vertices, String next, boolean complete) {}
```

### `ExploreService.searchVertices`

Tìm đỉnh bằng chữ. Chưa gõ gì thì lật từng trang.

- `label`: chỉ tìm trong loại đỉnh này, null là mọi loại
- `after`: `next` của trang trước, chỉ dùng khi chưa gõ gì

*Ai gọi: [`ExploreController.search`](#explorecontrollersearch).*

```java 60
public VertexPage searchVertices(Graph graph, String text, String label, String after, int size) {
    return runner.readNow(graph, "Tìm: " + text, view -> {
        if (text.isBlank()) {
            return browseVertices(view, label, after, size);
        }
        return findVertices(view, text, label, size);
    });
}
```

- **Dòng 61.** [`ExecutionService.readNow`](../execution/hop-dong.md#executionservicejava): Như `runNow`, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.

### `ExploreService.browseVertices`

*Ai gọi: [`ExploreService.searchVertices`](#exploreservicesearchvertices).*

```java 69
private static VertexPage browseVertices(LimitedGraphSession view, String label, String after, int size) {
    Search search = label == null ? Search.all() : Search.label(label);
    ResultSlice<Vertex> page = view.vertices(search, after, size);
    return new VertexPage(page.items(), page.next(), true);
}
```

- **Dòng 71.** [`LimitedGraphSession.vertices`](../execution/hop-dong.md#limitedgraphsessionvertices-2): Một phần của kết quả tìm kiếm.

### `ExploreService.findVertices`

*Ai gọi: [`ExploreService.searchVertices`](#exploreservicesearchvertices).*

```java 75
private VertexPage findVertices(LimitedGraphSession view, String text, String label, int size) {
    VertexSearch.Found found = vertexSearch.typed(view, text, label, size);
    return new VertexPage(found.vertices(), null, found.complete());
}
```

- **Dòng 76.** [`VertexSearch.typed`](#vertexsearchjava): Tìm trong lúc người dùng còn đang gõ, nên từ cuối có thể mới gõ được một nửa.

### `ExploreService.previewGraph`

Hình ban đầu khi mở một đồ thị: ưu tiên những đỉnh có cạnh, còn chỗ thì thêm đỉnh đứng riêng.

*Ai gọi: [`ExploreController.preview`](#explorecontrollerpreview).*

```java 81
public Map<String, Object> previewGraph(Graph graph) {
    return data.read(graph, ExploreService::previewGraph);
}
```

- **Dòng 82.** [`GraphDataService.read`](../graphdata/hop-dong.md#graphdataservicejava): Đọc trên một ảnh chụp: từ đầu đến cuối `work` chỉ thấy dữ liệu của cùng một thời điểm.

### `ExploreService.previewGraph (2)`

*Ai gọi: [`ExploreService.previewGraph`](#exploreservicepreviewgraph).*

```java 85
private static Map<String, Object> previewGraph(GraphReadSession view) {
    DrawableGraph picture = new DrawableGraph(view, DRAWN_VERTICES);
    view.edges(Search.all()).allMatch(picture::add);
    view.vertices(Search.all()).allMatch(picture::add);
    return picture.show();
}
```

- **Dòng 87.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 88.** [`DrawableGraph.add`](../execution/hop-dong.md#drawablegraphadd): Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu.
- **Dòng 89.** [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow): Dạng giao diện đọc được.

### `ExploreService.describeSurroundings`

Mọi điều đồ thị biết về một đỉnh, để đọc chứ không để vẽ.

- `edgeLabel`: chỉ xem loại quan hệ này, null là mọi loại
- `size`: mỗi loại quan hệ lấy tối đa ngần này cạnh

*Ai gọi: [`ExploreController.surroundings`](#explorecontrollersurroundings).*

```java 98
public Surroundings describeSurroundings(
        Graph graph, String vertexLabel, Object vertexId, String edgeLabel, int size) {
    return data.read(graph, view -> {
        Vertex start = requireVertex(view, vertexLabel, vertexId);
        List<EdgeLabel> labels = edgeLabel == null
                ? Surroundings.labels(view, start)
                : List.of(view.schema().edgeLabel(edgeLabel));
        return Surroundings.of(view, start, labels, size);
    });
}
```

- **Dòng 103.** [`Surroundings.labels`](lich-su.md#surroundingslabels): Những loại quan hệ mà đỉnh loại này có thể có, theo thứ tự khai báo.
- **Dòng 104.** [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.

### `ExploreService.expandVertex`

Các cạnh gắn với một đỉnh và những đỉnh ở đầu kia, ở dạng để vẽ.

*Ai gọi: [`ExploreController.expand`](#explorecontrollerexpand).*

```java 110
public Map<String, Object> expandVertex(Graph graph, VertexExpansion expansion) {
    return data.read(graph, view -> expandVertex(view, expansion));
}
```

### `ExploreService.expandVertex (2)`

*Ai gọi: [`ExploreService.expandVertex`](#exploreserviceexpandvertex).*

```java 114
private static Map<String, Object> expandVertex(GraphReadSession view, VertexExpansion expansion) {
    Vertex start = requireVertex(view, expansion.vertexLabel(), expansion.vertexId());
    DrawableGraph picture = new DrawableGraph(view, DRAWN_VERTICES);
    picture.add(start);
    if (expansion.everyLabel()) {
        addShareOfEachLabel(view, picture, start, expansion);
    }
    addRemainingEdges(view, picture, start, expansion);
    return picture.show();
}
```

- **Dòng 119.** [`ExploreService.addShareOfEachLabel`](#exploreserviceaddshareofeachlabel): Loại quan hệ nào cũng có phần trước đã, để một loại quá nhiều cạnh không chiếm hết hình.
- **Dòng 121.** [`ExploreService.addRemainingEdges`](#exploreserviceaddremainingedges): Còn chỗ thì lấy thêm, tới khi hình đầy hoặc đã xét đủ số cạnh.

### `ExploreService.addShareOfEachLabel`

Loại quan hệ nào cũng có phần trước đã, để một loại quá nhiều cạnh không chiếm hết hình.

*Ai gọi: [`ExploreService.expandVertex`](#exploreserviceexpandvertex-2).*

```java 126
private static void addShareOfEachLabel(
        GraphReadSession view, DrawableGraph picture, Vertex start, VertexExpansion expansion) {
    List<EdgeLabel> labels = Surroundings.labels(view, start);
    for (EdgeLabel label : labels) {
        edgesOfLabel(view, start, label, expansion.direction())
                .limit(EXAMINED_EDGES / labels.size())
                .filter(edge -> view.matches(edge, expansion.conditions()))
                .limit(DRAWN_VERTICES / labels.size())
                .allMatch(picture::add);
    }
}
```

- **Dòng 129.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 132.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. [`GraphReadSession.matches`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh hoặc cạnh này có thỏa mọi điều kiện không.
- **Dòng 133.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `ExploreService.edgesOfLabel`

*Ai gọi: [`ExploreService.addShareOfEachLabel`](#exploreserviceaddshareofeachlabel).*

```java 138
private static Stream<Edge> edgesOfLabel(
        GraphReadSession view, Vertex start, EdgeLabel label, Direction direction) {
    if (direction == Direction.BOTH) {
        return Surroundings.of(view, start, label);
    }
    return view.edges(start.id(), direction, List.of(label.name()));
}
```

- **Dòng 141.** [`Surroundings.of`](lich-su.md#surroundingsof-2): Mọi cạnh của một loại.
- **Dòng 143.** [`GraphReadSession.edges`](../graphdata/hop-dong.md#graphreadsessionjava): Các cạnh gắn với một đỉnh.

### `ExploreService.addRemainingEdges`

Còn chỗ thì lấy thêm, tới khi hình đầy hoặc đã xét đủ số cạnh.

*Ai gọi: [`ExploreService.expandVertex`](#exploreserviceexpandvertex-2).*

```java 147
private static void addRemainingEdges(
        GraphReadSession view, DrawableGraph picture, Vertex start, VertexExpansion expansion) {
    AtomicInteger examined = new AtomicInteger();
    view.edges(start.id(), expansion.direction(), expansion.edgeLabels()).allMatch(edge -> {
        if (examined.incrementAndGet() > EXAMINED_EDGES) {
            return picture.full();
        }
        return !view.matches(edge, expansion.conditions()) || picture.add(edge);
    });
}
```

- **Dòng 151.** `incrementAndGet` của `AtomicInteger`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.
- **Dòng 152.** [`DrawableGraph.full`](../execution/hop-dong.md#drawablegraphfull): Ghi nhớ là hình còn thiếu.

### `ExploreService.requireVertex`

*Ai gọi: [`ExploreService.describeSurroundings`](#exploreservicedescribesurroundings), [`ExploreService.expandVertex`](#exploreserviceexpandvertex-2).*

```java 158
private static Vertex requireVertex(GraphReadSession view, String label, Object id) {
    Vertex vertex = view.vertex(view.vertexId(label, id));
    if (vertex == null) {
        throw missing("Không có đỉnh '%s'", id);
    }
    return vertex;
}
```

- **Dòng 159.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. [`GraphReadSession.vertexId`](../graphdata/hop-dong.md#graphreadsessionjava): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh này dùng.

## `QueryAnswer.java`

*Lớp, 205 dòng, `query/application/QueryAnswer.java`.*

Gom kết quả của một câu, rồi trình bày thành ba dạng: hình, bảng và JSON.

Nhận từng dòng, và khi xong thì trình bày thành ba dạng cho ba tab trên màn hình: hình, bảng, JSON.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Element`](../graphdata/kieu.md#elementjava), [`GraphJson`](../graphdata/kieu.md#graphjsonjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`QueryEngine`](#queryenginejava), [`Path`](#pathjava), [`QueryPlan`](#queryplanjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 22
final class QueryAnswer implements QueryEngine.Output {
    /** Một dòng cũng có thể chứa danh sách rất dài, nên phải đếm cả những giá trị nằm bên trong. */
    private static final int VALUES = 200_000;

    private static final String RESULT = "Kết quả";

    private final LimitedGraphSession view;
    private final int limit;
    private final DrawableGraph drawableGraph;
    private final List<List<Object>> rows = new ArrayList<>();
    private List<String> columns;
    private QueryPlan plan;
    private int values;
    private boolean truncated;
```

- **Dòng 22.** `implements`: `QueryEngine.Output`.
- **Dòng 24.** `private static final int VALUES = 200_000;`: `RETURN collect(a)` chỉ có một dòng nhưng trong đó là cả triệu đỉnh. Đếm dòng thôi thì không đủ.
- **Dòng 28.** `view`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 30.** `drawableGraph`: [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava). Một phần đồ thị đủ nhỏ để vẽ được.
- **Dòng 31.** `rows`: danh sách có thứ tự.
- **Dòng 33.** `plan`: [`QueryPlan`](#queryplanjava). Câu được chạy thế nào: qua những bước nào, bước nào tốn nhất.

### `QueryAnswer (tạo)`

*Ai gọi: [`QueryEngines.run`](#queryenginesrun).*

```java 37
QueryAnswer(LimitedGraphSession view) {
    this.view = view;
    this.limit = view.results();
    this.drawableGraph = view.picture();
}
```

- **Dòng 39.** [`LimitedGraphSession.results`](../execution/hop-dong.md#limitedgraphsessionresults): Số kết quả tối đa được trả về.
- **Dòng 40.** [`LimitedGraphSession.picture`](../execution/hop-dong.md#limitedgraphsessionpicture): Hình trống, để thêm dần đỉnh và cạnh.

### `QueryAnswer.columns`

*Làm theo lời hứa của [`QueryEngine.Output.columns`](#queryengineoutput). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.explain`](chay.md#interpreterexplain).*

```java 43
@Override
public void columns(List<String> names) {
    columns = names;
}
```

- **Dòng 43.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `QueryAnswer.row`

*Làm theo lời hứa của [`QueryEngine.Output.row`](#queryengineoutput). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.sendRow`](chay.md#interpretersendrow), [`Interpreter.sendSteps`](chay.md#interpretersendsteps), [`GremlinEngine.send`](gremlin.md#gremlinenginesend-2).*

```java 48
@Override
public boolean row(List<Object> row) {
    if (rows.size() == limit || values >= VALUES) {
        truncated = true;
        return false;
    }
    rows.add(row);
    row.forEach(this::collect);
    return true;
}
```

- **Dòng 55.** `row.forEach(this::collect);`: Vừa nhận vừa đưa đỉnh, cạnh vào hình. `forEach` của `Iterable`: làm một việc với từng phần tử.

### `QueryAnswer.plan`

*Làm theo lời hứa của [`QueryEngine.Output.plan`](#queryengineoutputplan). Ai gọi: [`Interpreter.run`](chay.md#interpreterrun-2), [`Interpreter.explain`](chay.md#interpreterexplain), [`GremlinEngine.send`](gremlin.md#gremlinenginesend-2).*

```java 59
@Override
public void plan(QueryPlan plan) {
    this.plan = plan;
}
```

### `QueryAnswer.finish`

Gọi khi câu đã chạy xong nhưng vẫn còn trong giao dịch, vì hình còn phải đọc thêm cạnh.

*Ai gọi: [`QueryEngines.run`](#queryenginesrun).*

```java 65
QueryAnswer finish() {
    drawableGraph.connect();
    return this;
}
```

- **Dòng 66.** [`DrawableGraph.connect`](../execution/hop-dong.md#drawablegraphconnect): Đỉnh nào trong hình chưa có cạnh thì thêm những cạnh nối nó với các đỉnh khác trong hình, để hình không phải là các chấm rời rạc.

### `QueryAnswer.view`

Dạng giao diện đọc được.

*Ai gọi: [`QueryService.run`](#queryservicerun), [`QueryService.explain`](#queryserviceexplain), [`QueryService.read`](#queryserviceread). Kiểm thử gọi thẳng: `QueryLimitTest`.*

```java 71
Map<String, Object> view() {
    Map<String, Object> shown = new LinkedHashMap<>(drawableGraph.show());
    shown.put("table_view", columns == null ? table() : Map.of("header", columns, "rows", records()));
    shown.put("json_view", Map.of("data", json()));
    shown.put("result_truncated", truncated);
    shown.put("result_limit", limit);
    shown.put("threads", view.budget().threads());
    if (plan != null) {
        shown.put("plan_view", plan);
    }
    return shown;
}
```

- **Dòng 72.** [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow): Dạng giao diện đọc được.
- **Dòng 73.** [`QueryAnswer.table`](#queryanswertable): Bảng cho kết quả không có tên cột: mọi dòng cùng là đỉnh, là cạnh hay là Map thì tách ra từng cột cho dễ đọc.
- **Dòng 77.** [`ExecutionBudget.threads`](../execution/hop-dong.md#executionbudgetthreads): Câu đã chạy trên nhiều nhất bao nhiêu luồng.

### `QueryAnswer.summary`

Dạng lưu lại làm kết quả của tác vụ.

Kết quả của một câu truy vấn chạy ở nền, cất vào cột `result` của tác vụ.

*Ai gọi: [`QueryTask.run`](#querytaskrun).*

```java 85
Map<String, Object> summary() {
    Map<String, Object> shown = new LinkedHashMap<>();
    shown.put("count", rows.size());
    shown.put("truncated", truncated);
    shown.put("data", json());
    if (plan != null) {
        shown.put("plan", plan);
    }
    return shown;
}
```

- **Dòng 90.** `if (plan != null) {`: Chỉ có khi hỏi bằng `EXPLAIN` hoặc `PROFILE`.

### `QueryAnswer.json`

*Ai gọi: [`QueryAnswer.view`](#queryanswerview), [`QueryAnswer.summary`](#queryanswersummary).*

```java 96
private List<?> json() {
    return columns == null ? rows.stream().map(row -> show(row.getFirst())).toList() : records();
}
```

- **Dòng 97.** `getFirst` của `List`: phần tử đầu.

### `QueryAnswer.records`

*Ai gọi: [`QueryAnswer.view`](#queryanswerview), [`QueryAnswer.json`](#queryanswerjson).*

```java 100
private List<Map<String, Object>> records() {
    return rows.stream()
            .map(row -> {
                Map<String, Object> record = new LinkedHashMap<>();
                for (int i = 0; i < columns.size(); i++) {
                    record.put(columns.get(i), show(row.get(i)));
                }
                return record;
            })
            .toList();
}
```

### `QueryAnswer.table`

Bảng cho kết quả không có tên cột: mọi dòng cùng là đỉnh, là cạnh hay là Map thì tách ra từng cột cho dễ đọc.

Câu Gremlin `g.V()` trả về đỉnh không có tên cột. Tách thuộc tính thành cột để đọc như bảng tính.

*Ai gọi: [`QueryAnswer.view`](#queryanswerview).*

```java 113
private Map<String, Object> table() {
    List<Object> items = rows.stream().map(List::getFirst).toList();
    if (!items.isEmpty()
            && (items.stream().allMatch(Vertex.class::isInstance)
                    || items.stream().allMatch(Edge.class::isInstance))) {
        return table(items.stream().map(item -> fields((Element) item)).toList());
    }
    if (!items.isEmpty() && items.stream().allMatch(Map.class::isInstance)) {
        return table(items.stream().map(item -> shown((Map<?, ?>) item)).toList());
    }
    return table(items.stream()
            .map(item -> {
                Map<String, Object> record = new LinkedHashMap<>();
                record.put(RESULT, item instanceof Path path ? text(path) : show(item));
                return record;
            })
            .toList());
}
```

- **Dòng 116.** `items.stream().allMatch(Vertex.class::isInstance)`: Mọi dòng cùng là đỉnh mới tách được. Lẫn lộn thì để một cột "Kết quả". `isInstance` của `Class`: đối tượng có thuộc kiểu này không.
- **Dòng 126.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `QueryAnswer.table (2)`

*Ai gọi: [`QueryAnswer.table`](#queryanswertable).*

```java 132
private static Map<String, Object> table(List<Map<String, Object>> records) {
    Set<String> header = new LinkedHashSet<>();
    records.forEach(record -> header.addAll(record.keySet()));
    return Map.of("header", header, "rows", records);
}
```

### `QueryAnswer.fields`

*Ai gọi: [`QueryAnswer.table`](#queryanswertable).*

```java 138
private static Map<String, Object> fields(Element element) {
    Map<String, Object> fields = new LinkedHashMap<>();
    if (element instanceof Edge edge) {
        fields.put("id", edge.id().toString());
        fields.put("label", edge.label());
        fields.put("source", Values.show(edge.source()));
        fields.put("target", Values.show(edge.target()));
    } else {
        fields.put("id", Values.show(element.id()));
        fields.put("label", element.label());
    }
    // Thuộc tính có thể trùng tên với các cột trên.
    element.properties()
            .forEach((name, value) ->
                    fields.put(fields.containsKey(name) ? "properties." + name : name, Values.show(value)));
    return fields;
}
```

- **Dòng 143.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.
- **Dòng 147.** [`Element.label`](../graphdata/kieu.md#elementjava): Tên loại.
- **Dòng 150.** [`Element.properties`](../graphdata/kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.
- **Dòng 151.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 152.** `fields.containsKey(name) ? "properties." + name : name`: Người dùng có thể đặt thuộc tính tên `label`. Thêm tiền tố để không đè mất cột có sẵn.

### `QueryAnswer.text`

Viết đường đi thành `An –quen→ Bình ←quen– Cúc`. Mũi tên lấy theo chiều thật của cạnh, không theo chiều đi.

*Ai gọi: [`QueryAnswer.table`](#queryanswertable).*

```java 156
private static String text(Path path) {
    StringBuilder text = new StringBuilder();
    Object before = null;
    for (Object step : path.steps()) {
        if (step instanceof Edge edge) {
            boolean forward =
                    !(before instanceof Vertex vertex) || edge.source().equals(vertex.id());
            text.append(forward ? " –" : " ←").append(edge.label()).append(forward ? "→ " : "– ");
        } else {
            if (before != null && !(before instanceof Edge)) {
                text.append(" · ");
            }
            text.append(step instanceof Vertex vertex ? Values.show(vertex.id()) : show(step));
        }
        before = step;
    }
    return text.toString().strip();
}
```

- **Dòng 163.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 172.** `strip` của `String`: bỏ dấu cách ở hai đầu.

### `QueryAnswer.collect`

*Ai gọi: [`QueryAnswer.row`](#queryanswerrow).*

```java 175
private void collect(Object value) {
    if (++values > VALUES) {
        return;
    }
    switch (value) {
        case Vertex vertex -> drawableGraph.add(vertex);
        case Edge edge -> drawableGraph.add(edge);
        case Path path -> path.steps().forEach(this::collect);
        case Map<?, ?> map -> map.values().forEach(this::collect);
        case Collection<?> items -> items.forEach(this::collect);
        case null, default -> {}
    }
}
```

- **Dòng 180.** [`DrawableGraph.add`](../execution/hop-dong.md#drawablegraphadd): Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu.
- **Dòng 185.** `case null, default -> {`: Số, chữ, null thì không vẽ được, bỏ qua.

### `QueryAnswer.show`

*Ai gọi: [`QueryAnswer.json`](#queryanswerjson), [`QueryAnswer.records`](#queryanswerrecords), [`QueryAnswer.table`](#queryanswertable), [`QueryAnswer.text`](#queryanswertext), [`QueryAnswer.shown`](#queryanswershown).*

```java 189
private static Object show(Object value) {
    return switch (value) {
        case Vertex vertex -> GraphJson.of(vertex);
        case Edge edge -> GraphJson.of(edge);
        case Path path -> path.steps().stream().map(QueryAnswer::show).toList();
        case Map<?, ?> map -> shown(map);
        case Collection<?> items -> items.stream().map(QueryAnswer::show).toList();
        case null, default -> Values.show(value);
    };
}
```

- **Dòng 193.** Hàm tự gọi lại mình cho từng thứ bên trong, vì danh sách có thể chứa đỉnh, và đỉnh lại nằm trong đường đi.

### `QueryAnswer.shown`

*Ai gọi: [`QueryAnswer.table`](#queryanswertable), [`QueryAnswer.show`](#queryanswershow).*

```java 200
private static Map<String, Object> shown(Map<?, ?> map) {
    Map<String, Object> shown = new LinkedHashMap<>();
    map.forEach((key, value) -> shown.put(String.valueOf(key), show(value)));
    return shown;
}
```

## `QueryEngines.java`

*Bean, 31 dòng, `query/application/QueryEngines.java`.*

Chọn đúng bộ máy cho ngôn ngữ của câu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`QueryEngine`](#queryenginejava), [`Language`](#languagejava), [`Query`](#queryjava).

### Khai báo

```java 14
@Component
class QueryEngines {
    private final Map<Language, QueryEngine> engines;
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 16.** `engines`: bảng tra từ khóa ra giá trị.

### `QueryEngines (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 18
QueryEngines(List<QueryEngine> engines) {
    this.engines = engines.stream().collect(Collectors.toMap(QueryEngine::language, Function.identity()));
}
```

- **Dòng 19.** `Collectors.toMap(QueryEngine::language, Function.identity())`: Spring gom mọi `QueryEngine`, ở đây thành bảng tra theo ngôn ngữ. Mẫu *Registry*. `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị. `identity` của `Function`: hàm trả lại chính thứ nhận vào.

### `QueryEngines.run`

*Ai gọi: [`QueryService.run`](#queryservicerun), [`QueryService.explain`](#queryserviceexplain), [`QueryService.read`](#queryserviceread), [`QueryTask.run`](#querytaskrun). Kiểm thử gọi thẳng: `QueryLimitTest`.*

```java 22
QueryAnswer run(LimitedGraphSession graph, Query query) {
    QueryAnswer queryAnswer = new QueryAnswer(graph);
    engines.get(query.language()).run(graph, query, queryAnswer);
    return queryAnswer.finish();
}
```

- **Dòng 24.** [`QueryEngine.run`](#queryenginejava): Chạy câu và đưa từng dòng kết quả cho `output`.
- **Dòng 25.** [`QueryAnswer.finish`](#queryanswerfinish): Gọi khi câu đã chạy xong nhưng vẫn còn trong giao dịch, vì hình còn phải đọc thêm cạnh.

### `QueryEngines.verify`

*Ai gọi: [`QueryService.read`](#queryserviceread), [`QueryService.verify`](#queryserviceverify).*

```java 28
Query verify(LimitedGraphSession graph, Query query) {
    return engines.get(query.language()).verify(graph, query);
}
```

- **Dòng 29.** [`QueryEngine.verify`](#queryenginejava): Như `GraphQueries.verify`.

## `QueryLog.java`

*Bean, 198 dòng, `query/application/QueryLog.java`.*

Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại.

Mỗi câu truy vấn thêm một dòng lịch sử. Nếu chờ SQL ghi xong mới trả lời thì câu nửa mili giây thành vài mili giây. Vì vậy dòng lịch sử được **ghi sau** theo lô, bằng [`WriteBehind`](../shared/chung.md#writebehindjava).

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `LongFunction` (số nguyên lớn vào, một thứ ra).
- Giao dịch SQL: `TransactionTemplate` (mở giao dịch cho đúng một đoạn mã).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`QueryJournal`](#queryjournaljava), [`QueryStatistics`](#querystatisticsjava), [`QueryHistory`](lich-su.md#queryhistoryjava), [`QueryHistory.Status`](lich-su.md#queryhistoryjava), [`QueryShape`](lich-su.md#queryshapejava), [`Language`](#languagejava), [`QueryHistoryRepository`](lich-su.md#queryhistoryrepositoryjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`WriteBehind`](../shared/chung.md#writebehindjava), [`DomainException`](../shared/chung.md#domainexceptionjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 31
@Component
public class QueryLog implements QueryJournal, QueryStatistics {
    /** Số lần chạy gần nhất mà mỗi người xem lại được trên mỗi đồ thị. */
    private static final int KEEP = 500;
    /** Tìm dòng cũ để xóa phải đọc cả {@value #KEEP} dòng, nên đợi có thêm chừng này dòng mới rồi mới dọn một lần. */
    private static final int TRIM_AFTER = 100;
```

- **Dòng 31.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 32.** `implements`: [`QueryJournal`](#queryjournaljava) (Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử); [`QueryStatistics`](#querystatisticsjava) (Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người).
- **Dòng 36.** `private static final int TRIM_AFTER = 100;`: Dọn sau mỗi câu thì tốn hơn cả việc chạy câu. Gom 100 dòng mới dọn một lần.
- **Dòng 40.** `history`: [`QueryHistoryRepository`](lich-su.md#queryhistoryrepositoryjava). Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê.
- **Dòng 41.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.
- **Dòng 42.** `transaction`: mở giao dịch cho đúng một đoạn mã.
- **Dòng 43.** `done`: [`WriteBehind`](../shared/chung.md#writebehindjava). Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải chờ ổ đĩa cho từng dòng.

### `QueryLog.Owner`

```java 38
private record Owner(long graph, String username) {}
```

### `QueryLog (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 49
QueryLog(QueryHistoryRepository history, BackgroundTasks tasks, TransactionTemplate transaction) {
    this.history = history;
    this.tasks = tasks;
    this.transaction = transaction;
    this.done = new WriteBehind<>("lịch sử truy vấn", this::save);
}
```

### `QueryLog.stop`

*Ai gọi: Spring, lúc ứng dụng tắt.*

```java 56
@PreDestroy
void stop() {
    done.close();
}
```

- **Dòng 56.** [`@PreDestroy`](../annotation.md#predestroy) Chạy khi ứng dụng đang tắt, để làm nốt việc dở.
- **Dòng 58.** `done.close();`: `@PreDestroy` là trước khi tắt. Ghi nốt những dòng còn trong bộ nhớ.

### `QueryLog.save`

*Ai gọi: [`QueryLog`](#querylog-tạo).*

```java 61
private void save(List<QueryHistory> entries) {
    entries.forEach(entry -> grown.add(new Owner(entry.graphId(), entry.username())));
    boolean enough = added + entries.size() >= TRIM_AFTER;
    transaction.executeWithoutResult(status -> {
        history.saveAll(entries);
        if (enough) {
            grown.forEach(this::trim);
        }
    });
    added += entries.size();
    if (!enough) {
        return;
    }
    grown.clear();
    added = 0;
}
```

- **Dòng 64.** `executeWithoutResult` của `TransactionOperations`: chạy đoạn mã trong một giao dịch riêng.
- **Dòng 65.** `saveAll` của `ListCrudRepository`: lưu nhiều dòng.

### `QueryLog.trim`

*Ai gọi: [`QueryLog.save`](#querylogsave), [`QueryLog.submit`](#querylogsubmit).*

```java 78
private void trim(Owner owner) {
    history.trim(owner.graph(), owner.username(), KEEP);
}
```

- **Dòng 79.** [`QueryHistoryRepository.trim`](lich-su.md#queryhistoryrepositorytrim): Chỉ giữ `keep` lần chạy gần nhất của mỗi người trên mỗi đồ thị.

### `QueryLog.record`

*Làm theo lời hứa của [`QueryJournal.record`](#queryjournaljava). Ai gọi: [`QueryService.run`](#queryservicerun), [`QueryService.read`](#queryserviceread), [`AlgorithmService.run`](../algorithm/dich-vu.md#algorithmservicerun).*

```java 82
@Override
public <T> T record(Graph graph, Language language, String content, Function<Cost, T> work) {
    LocalDateTime start = LocalDateTime.now();
    Cost cost = new Cost();
    String error = "Máy chủ gặp lỗi";
    try {
        T result = work.apply(cost);
        error = null;
        return result;
    } catch (DomainException e) {
        error = e.getMessage();
        throw e;
    } finally {
        done.add(new QueryHistory(
                null,
                graph.id(),
                CurrentUser.name(),
                language,
                content,
                error == null ? Status.SUCCESS : Status.FAILED,
                since(start),
                cost.reads(),
                QueryShape.of(language, content),
                error,
                null,
                start));
    }
}
```

- **Dòng 82.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 84.** `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 86.** `String error = "Máy chủ gặp lỗi";`: Đặt sẵn câu xấu nhất. Chạy xong thì đổi thành null, lỗi biết trước thì đổi thành câu cụ thể. Lỗi lạ thì giữ nguyên câu này.
- **Dòng 94.** `} finally {`: Được hay hỏng đều ghi. `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 104.** [`QueryShape.of`](lich-su.md#queryshapeof): Rỗng nếu câu chỉ hỏi cách chạy: nó không chạy thật nên không được tính vào thống kê.

### `QueryLog.submit`

Ba bước trong một giao dịch: ghi lịch sử để lấy số hiệu, gửi tác vụ kèm số đó, rồi ghi số tác vụ ngược vào lịch sử.

*Làm theo lời hứa của [`QueryJournal.submit`](#queryjournaljava). Ai gọi: [`QueryService.submit`](#queryservicesubmit), [`AlgorithmService.submit`](../algorithm/dich-vu.md#algorithmservicesubmit).*

```java 111
@Transactional
@Override
public Task submit(
        Graph graph, Language language, String content, String type, String name, LongFunction<Object> input) {
    QueryHistory entry = history.save(new QueryHistory(
            null,
            graph.id(),
            CurrentUser.name(),
            language,
            content,
            Status.RUNNING,
            0,
            0,
            QueryShape.of(language, content),
            null,
            null,
            LocalDateTime.now()));
    Task task = tasks.submit(graph, type, name, input.apply(entry.id()));
    history.save(new QueryHistory(
            entry.id(),
            entry.graphId(),
            entry.username(),
            language,
            content,
            entry.status(),
            0,
            0,
            entry.shape(),
            null,
            task.id(),
            entry.createdAt()));
    trim(new Owner(graph.id(), entry.username()));
    return task;
}
```

- **Dòng 111.** [`@Transactional`](../annotation.md#transactional) Mọi câu SQL trong hàm cùng thành hoặc cùng bị hủy.
- **Dòng 115.** `save` của `CrudRepository`: `id` null thì thêm dòng mới, có `id` thì sửa dòng đó.
- **Dòng 128.** [`BackgroundTasks.submit`](../task/tac-vu.md#backgroundtasksjava): Thêm tác vụ người dùng gửi.

### `QueryLog.finish`

Mẫu **Execute Around**: nhận việc cần làm, tự lo phần trước và phần sau.

*Làm theo lời hứa của [`QueryJournal.finish`](#queryjournaljava). Ai gọi: [`QueryTask.run`](#querytaskrun), [`AlgorithmTask.run`](../algorithm/dich-vu.md#algorithmtaskrun).*

```java 146
@Override
public <T> T finish(long id, Function<Cost, T> work) {
    LocalDateTime start = LocalDateTime.now();
    Cost cost = new Cost();
    try {
        T result = work.apply(cost);
        history.finish(id, Status.SUCCESS, since(start), cost.reads(), null);
        return result;
    } catch (DomainException e) {
        history.finish(id, Status.FAILED, since(start), cost.reads(), e.getMessage());
        throw e;
    }
}
```

- **Dòng 151.** `T result = work.apply(cost);`: Đưa `cost` vào để việc đó ghi lại số lần đọc.
- **Dòng 154.** `} catch (DomainException e) {`: Hỏng cũng ghi vào lịch sử kèm lý do, rồi ném tiếp lỗi đó.

### `QueryLog.failed`

*Làm theo lời hứa của [`QueryJournal.failed`](#queryjournaljava). Ai gọi: [`QueryTask.failed`](#querytaskfailed), [`AlgorithmTask.failed`](../algorithm/dich-vu.md#algorithmtaskfailed).*

```java 160
@Override
public void failed(long id) {
    history.findById(id)
            .filter(entry -> entry.status() != Status.FAILED)
            .ifPresent(entry -> history.finish(
                    id, Status.FAILED, since(entry.createdAt()), entry.reads(), "Tác vụ không chạy xong"));
}
```

- **Dòng 162.** `findById` của `CrudRepository`: đọc một dòng theo khóa chính.
- **Dòng 163.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 164.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `QueryLog.costliest`

*Làm theo lời hứa của [`QueryStatistics.costliest`](#querystatisticsjava). Ai gọi: [`GraphActivityService.costlyQueries`](../operations/theo-doi.md#graphactivityservicecostlyqueries).*

```java 168
@Override
public List<Usage> costliest(LocalDateTime since, int limit) {
    done.flush();
    return history.costliest(since, limit);
}
```

- **Dòng 170.** [`WriteBehind.flush`](../shared/chung.md#writebehindflush): Ghi hết những dòng đang chờ.
- **Dòng 171.** [`QueryHistoryRepository.costliest`](lich-su.md#queryhistoryrepositorycostliest): Gộp các lần chạy có chung dạng câu.

### `QueryLog.page`

{@value #KEEP} lần chạy gần nhất của người hiện tại, mới nhất đứng trước, gồm cả câu vừa chạy xong.

*Ai gọi: [`QueryService.history`](#queryservicehistory).*

```java 175
public Page<QueryHistory> page(Graph graph, Language language, Paging paging) {
    done.flush();
    String username = CurrentUser.name();
    long total = Math.min(KEEP, history.countByGraphIdAndUsernameAndLanguage(graph.id(), username, language));
    long left = Math.max(0, total - paging.offset());
    List<QueryHistory> page = history.page(
            graph.id(), username, language, paging.all() ? left : Math.min(left, paging.size()), paging.offset());
    return Page.of(page, total, paging);
}
```

- **Dòng 176.** `done.flush();`: Người dùng vừa chạy câu rồi mở ngay lịch sử thì phải thấy nó. Ghi hết phần đang chờ trước khi đọc.
- **Dòng 178.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 179.** `max` của `Math`: lấy số lớn hơn.

### `QueryLog.deleteOf`

*Ai gọi: [`QueryService.onAccountDeleted`](#queryserviceonaccountdeleted).*

```java 185
public void deleteOf(String username) {
    done.forget(entry -> entry.username().equals(username));
    history.deleteByUsername(username);
}
```

- **Dòng 186.** `done.forget(entry -> entry.username().equals(username));`: Bỏ cả những dòng còn trong bộ nhớ, nếu không chúng được ghi xuống sau khi tài khoản đã xóa.

### `QueryLog.deleteOf (2)`

*Ai gọi: [`QueryService.onGraphDeleted`](#queryserviceongraphdeleted).*

```java 190
public void deleteOf(Graph graph) {
    done.forget(entry -> entry.graphId() == graph.id());
    history.deleteByGraph(graph.id());
}
```

### `QueryLog.since`

*Ai gọi: [`QueryLog.record`](#querylogrecord), [`QueryLog.finish`](#querylogfinish), [`QueryLog.failed`](#querylogfailed).*

```java 195
private static long since(LocalDateTime start) {
    return Duration.between(start, LocalDateTime.now()).toMillis();
}
```

- **Dòng 196.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây. `between` của `Duration`: khoảng giữa hai thời điểm.

### `QueryLog.history`

```java 40
private final QueryHistoryRepository history;
```

### `QueryLog.tasks`

```java 41
private final BackgroundTasks tasks;
```

### `QueryLog.transaction`

```java 42
private final TransactionTemplate transaction;
```

### `QueryLog.done`

```java 43
private final WriteBehind<QueryHistory> done;
```

### `QueryLog.grown`

```java 45
private final Set<Owner> grown = new HashSet<>();
```

### `QueryLog.added`

```java 47
private int added;
```

## `QueryService.java`

*Service, 157 dòng, `query/application/QueryService.java`.*

Chạy câu truy vấn, ngay hoặc ở nền, và nhớ lại những câu đã chạy.

Điều phối: kiểm câu, chạy qua [`execution`](../execution.md), ghi lịch sử qua [`QueryLog`](#querylogjava). Không biết Cypher hay Gremlin bên trong thế nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`AccountDeleted`](../auth/hop-dong.md#accountdeletedjava), [`GraphDeleted`](../catalog/hop-dong.md#graphdeletedjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`GraphQueries`](#graphqueriesjava), [`QueryHistory`](lich-su.md#queryhistoryjava), [`QueryHistory.Status`](lich-su.md#queryhistoryjava), [`Language`](#languagejava), [`Query`](#queryjava), [`SavedQueryRepository`](lich-su.md#savedqueryrepositoryjava), [`Page`](../shared/chung.md#pagejava), [`Paging`](../shared/chung.md#pagingjava), [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava), [`Task`](../task/tac-vu.md#taskjava).

### Khai báo

```java 26
@Service
public class QueryService implements GraphQueries {
```

- **Dòng 26.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 27.** `implements`: [`GraphQueries`](#graphqueriesjava) (Chạy câu Gremlin và Cypher).
- **Dòng 40.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 41.** `engines`: [`QueryEngines`](#queryenginesjava). Chọn đúng bộ máy cho ngôn ngữ của câu.
- **Dòng 42.** `log`: [`QueryLog`](#querylogjava). Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại.
- **Dòng 43.** `saved`: [`SavedQueryRepository`](lich-su.md#savedqueryrepositoryjava). Các câu truy vấn mà mỗi người lưu lại để dùng sau.
- **Dòng 44.** `tasks`: [`BackgroundTasks`](../task/tac-vu.md#backgroundtasksjava). Gửi việc chạy ở nền, theo dõi và hủy.

### `QueryService.Input`

Dữ liệu vào của tác vụ.

```java 30
record Input(long history, String content, Map<String, Object> parameters) {}
```

### `QueryService.Entry`

Một dòng lịch sử, kèm trạng thái theo cách gọi của giao diện.

```java 33
public record Entry(QueryHistory history, String status) {
```

### `QueryService.Entry.unfinished`

Chưa chạy xong hoặc bị hủy giữa chừng, nên không biết đã chạy bao lâu.

*Ai gọi: [`QueryController.view`](#querycontrollerview).*

```java 35
public boolean unfinished() {
    return history.status() != Status.SUCCESS && history.status() != Status.FAILED;
}
```

### `QueryService.run`

Ba lớp bọc nhau: ghi lịch sử, bên trong là giới hạn, trong cùng là chạy câu.

*Ai gọi: [`QueryController.run`](#querycontrollerrun). Kiểm thử gọi thẳng: `ReadOnlyTest`.*

```java 59
public Map<String, Object> run(Graph graph, Query query) {
    Query.checkText(query.text());
    return log.record(
            graph,
            query.language(),
            query.text(),
            cost -> runner.runNow(graph, query.text(), view -> {
                        cost.of(view);
                        return engines.run(view, query);
                    })
                    .view());
}
```

- **Dòng 61.** [`QueryLog.record`](#querylogrecord): Làm `work` rồi ghi lại là được hay không được, mất bao lâu và đọc bao nhiêu.
- **Dòng 65.** [`ExecutionService.runNow`](../execution/hop-dong.md#executionservicejava): Chạy ngay và chờ kết quả.
- **Dòng 66.** `cost.of(view);`: Nối đồng hồ đếm với lịch sử **trước** khi chạy, để câu hỏng vẫn biết đã đọc bao nhiêu.
- **Dòng 69.** `.view());`: `Answer` được gom xong trong giao dịch, rồi mới đổi thành JSON ở ngoài.

### `QueryService.explain`

Chỉ tính các bước, không chạy câu, nên không có gì để ghi vào lịch sử.

*Ai gọi: [`QueryController.explain`](#querycontrollerexplain).*

```java 73
public Map<String, Object> explain(Graph graph, Query query) {
    Query.checkText(query.text());
    Query explained = query.explained();
    return runner.readNow(graph, explained.text(), view -> engines.run(view, explained))
            .view();
}
```

- **Dòng 75.** [`Query.explained`](#queryexplained): Cũng câu Cypher này, nhưng chỉ hỏi nó sẽ được chạy thế nào.
- **Dòng 76.** `runner.readNow(graph, explained.text(),`: Vẫn qua cổng giới hạn, vì lập kế hoạch cũng đọc số liệu ước lượng.

### `QueryService.read`

*Làm theo lời hứa của [`GraphQueries.read`](#graphqueriesjava). Ai gọi: [`QueryController.run`](#querycontrollerrun), [`AnswerService.byQuery`](../ai/tra-loi.md#answerservicebyquery), [`GraphTools.queryGraph`](../ai/mcp.md#graphtoolsquerygraph). Kiểm thử gọi thẳng: `ReadOnlyTest`, `AskTest`.*

```java 80
@Override
public Map<String, Object> read(Graph graph, Query query) {
    Query.checkText(query.text());
    return log.record(
            graph,
            query.language(),
            query.text(),
            cost -> runner.readNow(graph, query.text(), view -> {
                        cost.of(view);
                        Query fitted = engines.verify(view, query);
                        return engines.run(view, fitted);
                    })
                    .view());
}
```

- **Dòng 80.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 89.** `Query fitted = engines.verify(view, query);`: Kiểm trong cùng ảnh chụp với lúc chạy, nên schema không thể đổi ở giữa.

### `QueryService.verify`

*Làm theo lời hứa của [`GraphQueries.verify`](#graphqueriesjava). Ai gọi: [`QueryWriter.verified`](../ai/viet-cau.md#querywriterverified). Kiểm thử gọi thẳng: `ReadOnlyTest`.*

```java 95
@Override
public Query verify(Graph graph, Query query) {
    Query.checkText(query.text());
    return runner.readNow(graph, query.text(), view -> engines.verify(view, query));
}
```

### `QueryService.examples`

*Làm theo lời hứa của [`GraphQueries.examples`](#graphqueriesjava). Ai gọi: [`QueryWriter.examples`](../ai/viet-cau.md#querywriterexamples).*

```java 101
@Override
public List<Example> examples(Graph graph, Language language) {
    return saved.findByGraphIdAndUsernameAndLanguageOrderByIdDesc(graph.id(), CurrentUser.name(), language).stream()
            .map(query -> new Example(query.name(), query.content()))
            .toList();
}
```

### `QueryService.submit`

*Làm theo lời hứa của [`GraphQueries.submit`](#graphqueriesjava). Ai gọi: [`QueryController.gremlinTask`](#querycontrollergremlintask), [`QueryController.cypherTask`](#querycontrollercyphertask).*

```java 108
@Override
public Task submit(Graph graph, Query query) {
    Query.checkText(query.text());
    return log.submit(
            graph,
            query.language(),
            query.text(),
            query.language().task(),
            query.text().strip().replaceAll("\\s+", " "),
            id -> new Input(id, query.text(), query.parameters()));
}
```

- **Dòng 111.** [`QueryLog.submit`](#querylogsubmit): Gửi một tác vụ và ghi lại nó.
- **Dòng 115.** [`Language.task`](#languagetask): Tên loại tác vụ khi câu chạy ở nền.
- **Dòng 116.** `query.text().strip().replaceAll("\\s+", " ")`: Tên tác vụ là chính câu đó, dồn thành một dòng. `replaceAll` của `String`: thay mọi chỗ khớp mẫu.
- **Dòng 117.** `id -> new Input(id, query.text(), query.parameters())`: Phải ghi dòng lịch sử trước mới có số hiệu, nên ở đây đưa vào **cách tạo** dữ liệu vào, không đưa dữ liệu có sẵn.

### `QueryService.history`

*Ai gọi: [`QueryController.history`](#querycontrollerhistory).*

```java 120
public Page<Entry> history(Graph graph, Language language, Paging paging) {
    Page<QueryHistory> page = log.page(graph, language, paging);
    Map<Long, Task> running = tasks
            .some(
                    graph,
                    page.records().stream()
                            .filter(entry -> entry.taskId() != null)
                            .map(QueryHistory::taskId)
                            .toList())
            .stream()
            .collect(Collectors.toMap(Task::id, Function.identity()));
    return page.map(entry -> new Entry(entry, status(entry, running.get(entry.taskId()))));
}
```

- **Dòng 121.** [`QueryLog.page`](#querylogpage): {@value #KEEP} lần chạy gần nhất của người hiện tại, mới nhất đứng trước, gồm cả câu vừa chạy xong.
- **Dòng 122.** `Map<Long, Task> running = tasks`: Hỏi mọi tác vụ của trang trong **một** lần. Hỏi từng cái thì một trang 20 dòng là 20 câu SQL, lỗi hay gặp tên là *N+1 queries*.
- **Dòng 123.** [`BackgroundTasks.some`](../task/tac-vu.md#backgroundtasksjava): Vài tác vụ của đồ thị này.
- **Dòng 131.** [`QueryService.status`](#queryservicestatus): Tác vụ bị hủy thì không ai quay lại sửa dòng lịch sử, nên phải xem trạng thái của chính tác vụ.

### `QueryService.status`

Tác vụ bị hủy thì không ai quay lại sửa dòng lịch sử, nên phải xem trạng thái của chính tác vụ.

*Ai gọi: [`QueryService.history`](#queryservicehistory).*

```java 135
private static String status(QueryHistory entry, Task task) {
    boolean finished = entry.status() == Status.SUCCESS || entry.status() == Status.FAILED;
    if (entry.taskId() == null) {
        return entry.status().name();
    }
    if (finished) {
        return "ASYNC_TASK_" + entry.status();
    }
    return task == null || task.status().finished() ? "ASYNC_TASK_CANCELLED" : "ASYNC_TASK_RUNNING";
}
```

- **Dòng 143.** Lịch sử nói đang chạy mà tác vụ đã kết thúc thì chỉ có thể là bị hủy.

### `QueryService.onAccountDeleted`

*Ai gọi: Spring, khi có sự kiện.*

```java 146
@EventListener
void onAccountDeleted(AccountDeleted event) {
    log.deleteOf(event.username());
    saved.deleteByUsername(event.username());
}
```

- **Dòng 146.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `AccountDeleted`, ngay trong giao dịch của bên phát.

### `QueryService.onGraphDeleted`

`@EventListener` nhận sự kiện ngay trong giao dịch xóa đồ thị. Cả hai cùng thành hoặc cùng không.

*Ai gọi: Spring, khi có sự kiện.*

```java 152
@EventListener
void onGraphDeleted(GraphDeleted event) {
    log.deleteOf(event.graph());
    saved.deleteByGraph(event.graph().id());
}
```

- **Dòng 152.** [`@EventListener`](../annotation.md#eventlistener) Chạy khi có sự kiện `GraphDeleted`, ngay trong giao dịch của bên phát.

### `QueryService.runner`

```java 40
private final ExecutionService runner;
```

### `QueryService.engines`

```java 41
private final QueryEngines engines;
```

### `QueryService.log`

```java 42
private final QueryLog log;
```

### `QueryService.saved`

```java 43
private final SavedQueryRepository saved;
```

### `QueryService.tasks`

```java 44
private final BackgroundTasks tasks;
```

### `QueryService.QueryService`

```java 46
QueryService(
        ExecutionService runner,
        QueryEngines engines,
        QueryLog log,
        SavedQueryRepository saved,
        BackgroundTasks tasks) {
    this.runner = runner;
    this.engines = engines;
    this.log = log;
    this.saved = saved;
    this.tasks = tasks;
}
```

## `QueryTask.java`

*Lớp, 126 dòng, `query/application/QueryTask.java`.*

Chạy một câu truy vấn ở nền.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`QueryService.Input`](#queryservicejava), [`QueryHistory`](lich-su.md#queryhistoryjava), [`QueryHistory.Status`](lich-su.md#queryhistoryjava), [`Language`](#languagejava), [`Query`](#queryjava), [`QueryHistoryRepository`](lich-su.md#queryhistoryrepositoryjava), [`TaskHandler`](../task/tac-vu.md#taskhandlerjava), [`TaskRun`](../task/tac-vu.md#taskrunjava).

### Khai báo

```java 22
class QueryTask implements TaskHandler {
```

- **Dòng 22.** `implements`: [`TaskHandler`](../task/tac-vu.md#taskhandlerjava) (Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ).
- **Dòng 46.** `language`: [`Language`](#languagejava). Cách người dùng hỏi đồ thị: hai ngôn ngữ truy vấn, và các thuật toán chọn sẵn trên màn hình.
- **Dòng 47.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 48.** `engines`: [`QueryEngines`](#queryenginesjava). Chọn đúng bộ máy cho ngôn ngữ của câu.
- **Dòng 49.** `log`: [`QueryLog`](#querylogjava). Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại.
- **Dòng 50.** `history`: [`QueryHistoryRepository`](lich-su.md#queryhistoryrepositoryjava). Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê.
- **Dòng 51.** `graphs`: [`GraphCatalog`](../catalog/hop-dong.md#graphcatalogjava). Tra cứu đồ thị.

### `QueryTask.Handlers`

Một lớp phục vụ hai ngôn ngữ nên cần hai bean, giống [`SchemaJobConfiguration`](../graphdata/bao-tri.md#schemajobconfigurationjava).

```java 23
@Configuration
static class Handlers {
```

- **Dòng 23.** [`@Configuration`](../annotation.md#configuration) Lớp chứa công thức tạo bean.

### `QueryTask.Handlers.gremlinTask`

*Ai gọi: Spring, lúc khởi động.*

```java 25
@Bean
TaskHandler gremlinTask(
        ExecutionService runner,
        QueryEngines engines,
        QueryLog log,
        QueryHistoryRepository history,
        GraphCatalog graphs) {
    return new QueryTask(Language.GREMLIN, runner, engines, log, history, graphs);
}
```

- **Dòng 25.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `QueryTask.Handlers.cypherTask`

*Ai gọi: Spring, lúc khởi động.*

```java 35
@Bean
TaskHandler cypherTask(
        ExecutionService runner,
        QueryEngines engines,
        QueryLog log,
        QueryHistoryRepository history,
        GraphCatalog graphs) {
    return new QueryTask(Language.CYPHER, runner, engines, log, history, graphs);
}
```

- **Dòng 35.** [`@Bean`](../annotation.md#bean) Spring gọi hàm này một lần, giữ kết quả lại và đưa vào nơi nào cần kiểu đó.

### `QueryTask.type`

*Làm theo lời hứa của [`TaskHandler.type`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner`](../task/tac-vu.md#taskrunner-tạo).*

```java 68
@Override
public String type() {
    return language.task();
}
```

- **Dòng 68.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 70.** [`Language.task`](#languagetask): Tên loại tác vụ khi câu chạy ở nền.

### `QueryTask.run`

*Làm theo lời hứa của [`TaskHandler.run`](../task/tac-vu.md#taskhandlerjava). Ai gọi: [`TaskRunner.run`](../task/tac-vu.md#taskrunnerrun).*

```java 73
@Override
public Object run(TaskRun run) {
    Input input = run.input(Input.class);
    QueryHistory entry =
            history.findById(input.history()).orElseThrow(() -> missing("Không còn dòng lịch sử của câu này"));
    if (entry.status() == Status.SUCCESS) {
        return Map.of("message", "Câu đã chạy xong ngay trước khi máy chủ khởi động lại");
    }
    // Chạy lại một câu ghi có thể ghi hai lần, ví dụ thêm hai đỉnh thay vì một.
    if (entry.status() == Status.WRITING) {
        throw conflict("Máy chủ đã dừng đúng lúc câu này đang ghi nên không tự chạy lại. Hãy xem dữ liệu đã "
                + "được ghi chưa rồi mới chạy tiếp");
    }
    Graph graph = graphs.find(run.graphId()).orElseThrow(() -> missing("Đồ thị không còn"));
    Query query = new Query(language, input.content(), input.parameters());
    ExecutionService.Watcher watcher = new ExecutionService.Watcher() {
        @Override
        public void alive() {
            run.progress(0);
        }

        @Override
        public boolean stopping() {
            return run.stopping();
        }

        @Override
        public void writing() {
            history.mark(entry.id(), Status.WRITING);
        }

        @Override
        public void undone() {
            history.mark(entry.id(), Status.RUNNING);
        }
    };
    return log.finish(
            entry.id(),
            cost -> runner.runInTask(
                            graph,
                            query.text(),
                            view -> {
                                cost.of(view);
                                return engines.run(view, query);
                            },
                            watcher)
                    .summary());
}
```

- **Dòng 75.** [`TaskRun.input`](../task/tac-vu.md#taskrunjava): Dữ liệu vào, như lúc gửi.
- **Dòng 77.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 78.** `if (entry.status() == Status.SUCCESS)`: Máy sập sau khi câu xong nhưng trước khi tác vụ được đánh dấu xong. Chạy lại là ghi hai lần.
- **Dòng 82.** `if (entry.status() == Status.WRITING) {`: Sập đúng lúc đang ghi: không biết đã ghi hay chưa. Thà dừng và hỏi người còn hơn đoán.
- **Dòng 86.** [`GraphCatalog.find`](../catalog/hop-dong.md#graphcatalogjava): Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa.
- **Dòng 91.** `run.progress(0);`: Không biết câu xong bao nhiêu phần trăm, nhưng gọi để biết mình có bị hủy không.
- **Dòng 96.** [`TaskRun.stopping`](../task/tac-vu.md#taskrunjava): Có phải dừng không, vì bị hủy hoặc vì ứng dụng đang tắt.
- **Dòng 101.** `history.mark(entry.id(), Status.WRITING);`: Đánh dấu **trước** khi mở giao dịch ghi. Sập ở bất cứ đâu sau dòng này đều được nhận ra.
- **Dòng 109.** [`QueryLog.finish`](#querylogfinish): Tác vụ gọi hàm này để làm việc của mình và báo kết quả vào dòng đã ghi lúc gửi.
- **Dòng 111.** [`ExecutionService.runInTask`](../execution/hop-dong.md#executionservicejava): Chạy ngay trên luồng này, với mức dùng của tác vụ nền.
- **Dòng 119.** [`QueryAnswer.summary`](#queryanswersummary): Dạng lưu lại làm kết quả của tác vụ.

### `QueryTask.failed`

*Làm theo lời hứa của [`TaskHandler.failed`](../task/tac-vu.md#taskhandlerfailed). Ai gọi: [`TaskRunner.fail`](../task/tac-vu.md#taskrunnerfail).*

```java 122
@Override
public void failed(TaskRun run) {
    log.failed(run.input(Input.class).history());
}
```

- **Dòng 124.** [`QueryLog.failed`](#querylogfailed): Tác vụ dừng vì lý do không lường trước.

### `QueryTask.language`

```java 46
private final Language language;
```

### `QueryTask.runner`

```java 47
private final ExecutionService runner;
```

### `QueryTask.engines`

```java 48
private final QueryEngines engines;
```

### `QueryTask.log`

```java 49
private final QueryLog log;
```

### `QueryTask.history`

```java 50
private final QueryHistoryRepository history;
```

### `QueryTask.graphs`

```java 51
private final GraphCatalog graphs;
```

### `QueryTask.QueryTask`

```java 53
QueryTask(
        Language language,
        ExecutionService runner,
        QueryEngines engines,
        QueryLog log,
        QueryHistoryRepository history,
        GraphCatalog graphs) {
    this.language = language;
    this.runner = runner;
    this.engines = engines;
    this.log = log;
    this.history = history;
    this.graphs = graphs;
}
```

## `SavedQueryService.java`

*Service, 85 dòng, `query/application/SavedQueryService.java`.*

Các câu hay dùng của người đang gọi.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`SavedQuery`](lich-su.md#savedqueryjava), [`Language`](#languagejava), [`Query`](#queryjava), [`SavedQueryRepository`](lich-su.md#savedqueryrepositoryjava).

### Khai báo

```java 18
@Service
public class SavedQueryService {
    private static final int LONGEST_NAME = 48;
    private static final int MOST = 500;

    private final SavedQueryRepository saved;

    SavedQueryService(SavedQueryRepository saved) {
        this.saved = saved;
    }
```

- **Dòng 18.** [`@Service`](../annotation.md#service) Spring tạo một đối tượng duy nhất. Tên nhãn nói đây là lớp xử lý nghiệp vụ.
- **Dòng 23.** `saved`: [`SavedQueryRepository`](lich-su.md#savedqueryrepositoryjava). Các câu truy vấn mà mỗi người lưu lại để dùng sau.

### `SavedQueryService.mine`

Mới nhất đứng trước.

*Ai gọi: [`SavedQueryService.create`](#savedqueryservicecreate), [`SavedQueryService.name`](#savedqueryservicename), [`SavedQueryController.page`](#savedquerycontrollerpage).*

```java 30
public List<SavedQuery> mine(Graph graph, Language language) {
    return saved.findByGraphIdAndUsernameAndLanguageOrderByIdDesc(graph.id(), CurrentUser.name(), language);
}
```

### `SavedQueryService.create`

*Ai gọi: [`SavedQueryController.create`](#savedquerycontrollercreate).*

```java 34
public SavedQuery create(Graph graph, String name, String content, Language language) {
    check(language != null, "Chưa chọn ngôn ngữ của câu");
    check(mine(graph, language).size() < MOST, "Mỗi đồ thị lưu được tối đa %d câu", MOST);
    return saved.save(new SavedQuery(
            null,
            graph.id(),
            CurrentUser.name(),
            language,
            name(graph, language, name, null),
            checked(content),
            LocalDateTime.now()));
}
```

- **Dòng 35.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 36.** [`SavedQueryService.mine`](#savedqueryservicemine): Mới nhất đứng trước.

### `SavedQueryService.update`

*Ai gọi: [`SavedQueryController.update`](#savedquerycontrollerupdate).*

```java 47
public SavedQuery update(Graph graph, long id, String name, String content) {
    SavedQuery old = get(graph, id);
    return saved.save(new SavedQuery(
            id,
            old.graphId(),
            old.username(),
            old.language(),
            name(graph, old.language(), name, old.id()),
            checked(content),
            old.createdAt()));
}
```

### `SavedQueryService.delete`

*Ai gọi: [`SavedQueryController.delete`](#savedquerycontrollerdelete).*

```java 59
public void delete(Graph graph, long id) {
    saved.deleteById(get(graph, id).id());
}
```

- **Dòng 60.** `deleteById` của `CrudRepository`: xóa một dòng theo khóa chính.

### `SavedQueryService.get`

*Ai gọi: [`SavedQueryService.update`](#savedqueryserviceupdate), [`SavedQueryService.delete`](#savedqueryservicedelete), [`SavedQueryController.delete`](#savedquerycontrollerdelete).*

```java 63
public SavedQuery get(Graph graph, long id) {
    return saved.findById(id)
            .filter(query ->
                    query.graphId() == graph.id() && query.username().equals(CurrentUser.name()))
            .orElseThrow(() -> missing("Không có câu lưu sẵn này"));
}
```

- **Dòng 65.** `.filter(query ->`: Đoán đúng số hiệu câu của người khác thì vẫn nhận "không có". Tên lỗ hổng tránh được: *IDOR*.

### `SavedQueryService.name`

*Ai gọi: [`SavedQueryService.create`](#savedqueryservicecreate), [`SavedQueryService.update`](#savedqueryserviceupdate).*

```java 70
private String name(Graph graph, Language language, String raw, Long self) {
    check(raw != null && !raw.isBlank(), "Chưa đặt tên cho câu");
    String name = raw.strip();
    check(name.length() <= LONGEST_NAME, "Tên câu dài tối đa %d ký tự", LONGEST_NAME);
    if (mine(graph, language).stream()
            .anyMatch(other -> other.name().equals(name) && !other.id().equals(self))) {
        throw bad("Đã có câu tên '%s'", name);
    }
    return name;
}
```

- **Dòng 75.** `!other.id().equals(self)`: So `Long` phải dùng `equals`. Dùng `==` là so hai đối tượng, chỉ đúng ngẫu nhiên với số nhỏ. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `SavedQueryService.checked`

*Ai gọi: [`SavedQueryService.create`](#savedqueryservicecreate), [`SavedQueryService.update`](#savedqueryserviceupdate).*

```java 81
private static String checked(String content) {
    Query.checkText(content);
    return content;
}
```

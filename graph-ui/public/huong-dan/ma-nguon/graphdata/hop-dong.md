# Hợp đồng

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`graphdata/package-info.java`](#graphdatapackage-infojava) | Khai báo package | Đỉnh, cạnh và mọi dòng phụ của chúng trong RocksDB. |
| [`graphdata/api/package-info.java`](#graphdataapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`AlgorithmResults.java`](#algorithmresultsjava) | Interface | Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị. |
| [`GraphChangeReader.java`](#graphchangereaderjava) | Interface | Những thay đổi của đồ thị đang chờ báo cho hệ thống khác. |
| [`GraphDataService.java`](#graphdataservicejava) | Interface | Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi. |
| [`GraphReadSession.java`](#graphreadsessionjava) | Interface | Đọc một đồ thị. |
| [`GraphWriteSession.java`](#graphwritesessionjava) | Interface | Sửa một đồ thị. |
| [`ResultPart.java`](#resultpartjava) | Interface | Một khúc của một kết quả tìm kiếm lớn. |

## `graphdata/package-info.java`

Đỉnh, cạnh và mọi dòng phụ của chúng trong RocksDB. Miền khác vào bằng `GraphDataService`: mở một phiên đọc `GraphReadSession` hoặc một phiên ghi `GraphWriteSession`.

Các thư mục:
- `api`: những việc miền khác nhờ làm được
- `model`: dữ liệu trao qua lại với miền khác
- `web`: địa chỉ API: đổi HTTP thành lời gọi dịch vụ
- `application`: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây
- `session`: mở và đóng phiên đọc, phiên ghi; phiên chỉ là mặt tiền của `read` và `write`
- `read`: đọc đỉnh, cạnh, cạnh quanh một đỉnh, phân trang, ai được thấy gì
- `write`: ghi đỉnh, cạnh, gộp giá trị, kiểm tra hai đầu của cạnh, thời hạn
- `index`: chọn chỉ mục cho một điều kiện tìm, đi theo chỉ mục, giữ chỉ mục khớp với dữ liệu
- `storage`: cách xếp đỉnh, cạnh thành khóa và giá trị, và đọc lần lượt các dòng của kho
- `olap`: coi kết quả thuật toán như thuộc tính của đỉnh
- `outbox`: nhớ mỗi giao dịch đã đổi gì, và giữ những thay đổi đang chờ gửi đi
- `maintenance`: dựng chỉ mục, dọn loại đã xóa, dọn phần hết hạn; mỗi việc một lớp, chạy ở nền

Đọc mã thì bắt đầu từ đây. Thêm một đỉnh:
- `web.VertexController` gọi `application.VertexService`
- `session.GraphSessions` mở một giao dịch của kho; đụng người khác thì cả phần việc bên trong được chạy lại, nên bên trong không được sửa gì ngoài kho
- `write.VertexWriter` khóa đỉnh, kiểm tra thuộc tính, gộp với giá trị cũ
- `write.ElementRowWriter` là chỗ duy nhất ghi ra: dòng của đỉnh, dòng theo loại, dòng chỉ mục, tất cả trong một giao dịch

Bài thử đi hết đường đó: `graphdata/ElementTest`.

```java 37
@ApplicationModule(
        allowedDependencies = {
            "schema::api",
            "schema::event",
            "schema::model",
            "task::api",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::storage",
            "auth::api",
            "auth::model",
            "cluster::event",
            "store::engine",
            "store::model",
            "store::session",
            "store::error",
            "store::bytes",
            "web::api",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.graphdata;
```

- **Dòng 37.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `schema::api`, `schema::event`, `schema::model`, `task::api`, `catalog::api`, `catalog::event`, `catalog::model`, `catalog::storage`, `auth::api`, `auth::model`, `cluster::event`, `store::engine`, `store::model`, `store::session`, `store::error`, `store::bytes`, `web::api`, `shared::text`, `shared::error`.

## `graphdata/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.graphdata.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `AlgorithmResults.java`

*Interface, 61 dòng, `graphdata/api/AlgorithmResults.java`.*

Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị.

Thuật toán chạy cả đồ thị (ví dụ PageRank) cho ra một con số cho mỗi đỉnh. Kết quả được cất **cạnh đồ thị**, trong bảng `OLAP`, để xem lại và để hiện ngay trên đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `LongConsumer` (nhận một số nguyên lớn).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 9
public interface AlgorithmResults {
    /** Mỗi đồ thị giữ lại chừng này kết quả mới nhất. */
    int KEEP = 20;
    /** Kết quả hiện trên đỉnh như một thuộc tính, tên là dấu này rồi tới tên thuật toán. */
    String MARK = "~";

    /**
     * Kết quả mang tên này không phải để đọc: mỗi dòng là vector của một đỉnh, dùng để tìm đỉnh giống nhau. Mỗi đồ thị
     * giữ đúng một bản mới nhất, dù sau đó có thêm bao nhiêu kết quả khác.
     */
    String VECTORS = "fastrp";
```

- **Dòng 9.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 11.** `int KEEP = 20;`: Trong `interface`, mọi biến tự động là hằng số `public static final`, không cần viết ra.
- **Dòng 13.** `String MARK = "~";`: Người dùng không khai báo được thuộc tính bắt đầu bằng dấu này, nên `~page-rank` không bao giờ trùng với thuộc tính thật.

### `AlgorithmResults.isResult`

Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.

*Ai gọi: [`GraphFileImport.own`](dich-vu.md#graphfileimportown), [`VertexService.updateVertex`](dich-vu.md#vertexserviceupdatevertex), [`PropertyValidator.combine`](ghi.md#propertyvalidatorcombine), [`CypherSchemaCheck.check`](../query/cu-phap.md#cypherschemacheckcheck-2), [`SemanticChecker.property`](../query/cu-phap.md#semanticcheckerproperty), [`Evaluator.stored`](../query/gia-tri.md#evaluatorstored) và 5 chỗ khác.*

```java 22
static boolean isResult(String property) {
    return property.startsWith(MARK);
}
```

- **Dòng 23.** `return property.startsWith(MARK);`: `interface` có được hàm `static` có thân. Đặt ở đây để nơi nào cũng hỏi cùng một câu, không ai tự viết lại `startsWith("~")`.

### `AlgorithmResults.Row`

Một dòng kết quả.

- `value`: số, chữ hoặc danh sách ID đỉnh

```java 31
record Row(Object vertex, Object value) {}
```

- **Dòng 31.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AlgorithmResults.Head`

- `rows`: số dòng, -1 nếu chưa ghi xong
- `whole`: người chạy xem được cả đồ thị. Nếu không thì điểm chỉ tính từ phần họ thấy, không đem cho người khác xem

```java 38
record Head(long id, String name, boolean onVertices, long rows, boolean whole) {}
```

- **Dòng 38.** `boolean whole`: Đây là chi tiết về quyền: người chỉ xem được một nửa đồ thị thì điểm họ tính ra chỉ đúng với nửa đó, không đem hiện cho người khác.

### `AlgorithmResults.save`

```java 46
void save(Graph graph, long id, String name, boolean onVertices, Iterator<Row> rows, LongConsumer done);
```

### `AlgorithmResults.find`

```java 49
Head find(Graph graph, long id);
```

### `AlgorithmResults.vectors`

```java 52
Head vectors(Graph graph);
```

### `AlgorithmResults.position`

```java 55
long position(Graph graph, long id, Object vertex);
```

- **Dòng 55.** Trả -1 khi kết quả chưa xong, sai loại hoặc thiếu đỉnh.

### `AlgorithmResults.rows`

```java 58
List<Row> rows(Graph graph, long id, long from, int size);
```

- **Dòng 58.** Chưa ghi xong hoặc đã xóa thì trả danh sách rỗng.

### `AlgorithmResults.delete`

```java 60
void delete(Graph graph, long id);
```

## `GraphChangeReader.java`

*Interface, 49 dòng, `graphdata/api/GraphChangeReader.java`.*

Những thay đổi của đồ thị đang chờ báo cho hệ thống khác.

Bên gửi Kafka và webhook ([`ingest`](../ingest.md)) dùng giao diện này để lấy tin chờ gửi, gửi xong thì báo lại để xóa.

**Mượn từ thư viện**

- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`Graph.Changes`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 10
public interface GraphChangeReader {
```

### `GraphChangeReader.Action`

CLEARED, RESTORED: cả đồ thị bị xóa trắng, bị thay bằng bản sao lưu. Mọi thứ báo trước đó không còn đúng nữa.

```java 12
enum Action {
    CREATED,
    UPDATED,
    DELETED,
    CLEARED,
    RESTORED;
```

- **Dòng 12.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `GraphChangeReader.Action.whole`

*Ai gọi: [`ChangeEvents.of`](../ingest/ra-ngoai.md#changeeventsof).*

```java 19
public boolean whole() {
    return this == CLEARED || this == RESTORED;
}
```

- **Dòng 20.** `return this == CLEARED || this == RESTORED;`: `enum` cũng có hàm. Hỏi `action.whole()` dễ đọc hơn viết `action == CLEARED || action == RESTORED` ở nhiều nơi.

### `GraphChangeReader.Change`

- `kind`: `vertex`, `edge` hoặc `graph`
- `data`: nội dung sau khi đổi; đã xóa thì chỉ có ID, loại và hai đầu

```java 28
record Change(String kind, Action action, String id, Map<String, Object> data) {}
```

### `GraphChangeReader.Row`

Một dòng của bảng chờ.

```java 31
record Row(byte[] key, long time, List<Change> changes) {
```

### `GraphChangeReader.Row.number`

Số của dòng này, không trùng với dòng nào khác của đồ thị.

*Ai gọi: [`ChangeEvents.number`](../ingest/ra-ngoai.md#changeeventsnumber).*

```java 33
public long number() {
    return ByteBuffer.wrap(key).getLong();
}
```

- **Dòng 34.** `return ByteBuffer.wrap(key).getLong();`: Tám byte đầu của khóa. Bên nhận dùng số này để nhận ra tin gửi lặp. Gửi lặp là chuyện bình thường: gửi xong mà máy tắt trước khi xóa thì lần sau gửi lại. `getLong` của `ByteBuffer`: đọc một số 8 byte. `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.

### `GraphChangeReader.change`

```java 39
void change(Graph graph, Changes changes);
```

### `GraphChangeReader.first`

```java 42
List<Row> first(Graph graph, int most);
```

- **Dòng 42.** `List<Row> first(Graph graph, int most);`: Lấy những dòng cũ nhất. Đọc xong **không** xóa, phải gọi `sent`.

### `GraphChangeReader.sent`

```java 45
void sent(Graph graph, List<Row> rows);
```

### `GraphChangeReader.waiting`

```java 48
long waiting(Graph graph);
```

## `GraphDataService.java`

*Interface, 22 dòng, `graphdata/api/GraphDataService.java`.*

Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi.

Cửa duy nhất để module khác chạm vào đỉnh và cạnh. Ba hàm, đủ cho mọi việc.

Cách dùng:

```java
Vertex an = data.read(graph, view -> view.vertex("1:An"));

data.write(graph, session -> {
    session.addVertex("nguoi", null, Map.of("ten", "Cúc"));
    session.addEdge("chuyen_tien", "1:An", "1:Cúc", Map.of("so_tien", 200000));
    return null;
});
```

Người gọi đưa vào **việc cần làm**, không tự mở và đóng gì cả. Tên cách này là *Execute Around*.

**Mượn từ thư viện**

- Hàm truyền như giá trị: `Function` (một vào, một ra).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava).

### Khai báo

```java 7
public interface GraphDataService {
    /** Đọc trên một ảnh chụp: từ đầu đến cuối {@code work} chỉ thấy dữ liệu của cùng một thời điểm. */
    <T> T read(Graph graph, Function<GraphReadSession, T> work);

    /**
     * Ghi trong một giao dịch: được hết hoặc không được gì. {@code work} có thể được chạy lại từ đầu khi đụng người
     * khác, nên nó không được sửa gì bên ngoài đồ thị.
     */
    <T> T write(Graph graph, Function<GraphWriteSession, T> work);

    /**
     * Xóa đỉnh cùng mọi cạnh của nó. Đỉnh có quá nhiều cạnh thì xóa cạnh theo đợt trước, mỗi đợt một giao dịch, nên
     * giữa chừng có thể thấy đỉnh còn mà một phần cạnh đã mất.
     */
    boolean removeVertex(Graph graph, Object id);
}
```

- **Dòng 9.** `<T> T read(Graph graph, Function<GraphReadSession, T> work);`: `<T>` nghĩa là "kiểu gì cũng được, tùy người gọi". Việc trả về `Vertex` thì cả hàm trả về `Vertex`, không phải ép kiểu. `read`. Người làm: [`GraphSessions.read`](phien.md#graphsessionsread). Ai gọi: [`ProposalReviewService.entries`](../ai/rut-trich.md#proposalreviewserviceentries), [`ProposalReviewService.accept`](../ai/rut-trich.md#proposalreviewserviceaccept), [`ExecutionEngine.readNow`](../execution/chay.md#executionenginereadnow), [`ExecutionEngine.readAll`](../execution/chay.md#executionenginereadall), [`ExecutionEngine.run`](../execution/chay.md#executionenginerun), [`EdgeService.findEdge`](dich-vu.md#edgeservicefindedge) và 8 chỗ khác.
- **Dòng 15.** Phiên ghi cũng đọc được, và đọc thấy cả những gì chính nó vừa ghi. `write`. Người làm: [`GraphSessions.write`](phien.md#graphsessionswrite). Ai gọi: [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite), [`ExecutionEngine.run`](../execution/chay.md#executionenginerun), [`EdgeService.addEdge`](dich-vu.md#edgeserviceaddedge), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge), [`EdgeService.removeEdge`](dich-vu.md#edgeserviceremoveedge), [`GraphFileImport.write`](dich-vu.md#graphfileimportwrite) và 7 chỗ khác.
- **Dòng 21.** `boolean removeVertex(Graph graph, Object id);`: Đứng riêng vì xóa một đỉnh có một triệu cạnh không thể gói trong một giao dịch: bộ nhớ sẽ đầy và mọi người khác phải chờ. `removeVertex`. Người làm: [`GraphSessions.removeVertex`](phien.md#graphsessionsremovevertex). Ai gọi: [`VertexService.removeVertex`](dich-vu.md#vertexserviceremovevertex).

## `GraphReadSession.java`

*Interface, 110 dòng, `graphdata/api/GraphReadSession.java`.*

Đọc một đồ thị. Chỉ dùng được bên trong `GraphDataService.read` hoặc `GraphDataService.write`; các `Stream` trả ra cũng vậy, và chúng đọc tới đâu lấy tới đó chứ không nạp hết vào bộ nhớ.

Mọi cách đọc đồ thị. Module [`query`](../query.md) và [`algorithm`](../algorithm.md) chỉ biết giao diện này, không biết RocksDB là gì.

Các hàm chia làm bốn nhóm: lấy một cái theo ID, tìm nhiều cái theo điều kiện, **chia khúc** cho nhiều luồng (tên có chữ `Parts`), và ước lượng trước khi đọc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `ToLongFunction` (một vào, số nguyên lớn ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Condition`](kieu.md#conditionjava), [`Direction`](kieu.md#directionjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Element`](kieu.md#elementjava), [`ResultSlice`](kieu.md#resultslicejava), [`Search`](kieu.md#searchjava), [`SearchEstimate`](kieu.md#searchestimatejava), [`Vertex`](kieu.md#vertexjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 22
public interface GraphReadSession {
    /** Phần schema người đang đọc được biết. */
    Schema schema();

    /** Người đang đọc có xem được mọi loại không. */
    boolean whole();

    /** Đỉnh có ID này, hoặc null. */
    Vertex vertex(Object id);

    /** Cạnh có ID này, hoặc null. */
    Edge edge(EdgeId id);

    /**
     * Các cạnh gắn với một đỉnh. Cạnh nối đỉnh với chính nó xuất hiện hai lần nếu hỏi cả hai chiều.
     *
     * @param labels tên các loại cạnh, rỗng là mọi loại; loại cha thì gồm mọi loại con
     */
    Stream<Edge> edges(Object vertex, Direction direction, List<String> labels);

    Stream<Vertex> vertices(Search search);

    /** @param each được gọi mỗi lần đọc một đỉnh, kể cả đỉnh đọc lên mới thấy không khớp */
    Stream<Vertex> vertices(Search search, Runnable each);

    Stream<Edge> edges(Search search);

    /** @param each được gọi mỗi lần đọc một cạnh, kể cả cạnh đọc lên mới thấy không khớp */
    Stream<Edge> edges(Search search, Runnable each);

    /**
     * Chia việc tìm đỉnh thành nhiều khúc để nhiều luồng cùng đọc. Ít dữ liệu quá thì chỉ có một khúc.
     *
     * @param most cần nhiều nhất chừng này khúc
     */
    List<ResultPart<Vertex>> vertexParts(Search search, int most);

    /** Như {@link #vertexParts}, với cạnh. */
    List<ResultPart<Edge>> edgeParts(Search search, int most);

    /**
     * Chia những cạnh của một đỉnh, dành cho đỉnh có rất nhiều cạnh. Thứ tự như của
     * {@link #edges(Object, Direction, List)}.
     *
     * @param direction một chiều, không được là BOTH
     * @param after chỉ lấy những cạnh đứng sau cạnh này của đỉnh; null là lấy hết
     */
    List<ResultPart<Edge>> edgeParts(Object vertex, Direction direction, List<String> labels, EdgeId after, int most);

    /**
     * Một phần của kết quả tìm kiếm, để đi hết một kết quả lớn qua nhiều lần đọc.
     *
     * @param after {@link ResultSlice#next} của lần trước, null là đọc từ đầu
     * @param each được gọi mỗi lần đọc một dòng
     */
    ResultSlice<Vertex> vertices(Search search, String after, long limit, Runnable each);

    /** ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh này dùng. */
    Object vertexId(String label, Object id);

    /** ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID. */
    Object vertexId(String label, List<?> keys);

    /**
     * Một đoạn đỉnh hoặc cạnh của một loại, để đọc hết loại đó mà không phải giữ một ảnh chụp suốt cả buổi.
     *
     * @param after ID của thứ cuối cùng đã đọc, viết thành chữ; null là đọc từ đầu
     * @param last ID cuối cùng cần đọc; null là đọc tới hết
     */
    List<Element> slice(Label label, String after, String last, int limit);

    /** Ghi chú đã lưu cùng dữ liệu bằng {@link GraphWriteSession#note}, hoặc null. */
    String note(String name);

    /** Đỉnh hoặc cạnh này có thỏa mọi điều kiện không. */
    boolean matches(Element element, List<Condition> conditions);

    /**
     * Đếm đỉnh hoặc cạnh của một loại mà không đọc nội dung, trừ khi có thứ đã hết hạn cần bỏ ra. Việc đếm được chia
     * thành nhiều khúc, cộng kết quả của các khúc lại là xong. Mỗi khúc nhận một việc để gọi ở mỗi dòng, nhờ đó bên gọi
     * dừng được khi đếm quá lâu.
     *
     * @param most cần nhiều nhất chừng này khúc
     */
    List<ToLongFunction<Runnable>> countParts(Label label, int most);

    /** Ước lượng việc tìm đỉnh hoặc cạnh của một loại theo những điều kiện này. Gần như tức thì, không đọc nội dung. */
    SearchEstimate estimate(Label label, List<Condition> conditions);
}
```

- **Dòng 24.** `Schema schema();`: Đã lọc theo quyền. Loại mà người này không được biết thì không có mặt ở đây. `schema`. Người làm: [`ReadSession.schema`](phien.md#readsessionschema). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`LimitedGraphSession.schema`](../execution/hop-dong.md#limitedgraphsessionschema), [`EdgeService.findEdge`](dich-vu.md#edgeservicefindedge), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge) và 11 chỗ khác.
- **Dòng 27.** `whole`. Người làm: [`ReadSession.whole`](phien.md#readsessionwhole). Ai gọi: [`LimitedGraphSession.whole`](../execution/hop-dong.md#limitedgraphsessionwhole).
- **Dòng 30.** `Vertex vertex(Object id);`: Kiểu `Object` vì ID có thể là chữ, số hoặc UUID, tùy cách đặt ID của loại đỉnh. `vertex`. Người làm: [`ReadSession.vertex`](phien.md#readsessionvertex). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`DrawableGraph.addVertex`](../execution/hop-dong.md#drawablegraphaddvertex), [`DrawableGraph.add`](../execution/hop-dong.md#drawablegraphadd-2), [`LimitedGraphSession.vertex`](../execution/hop-dong.md#limitedgraphsessionvertex), [`EdgeService.endsOf`](dich-vu.md#edgeserviceendsof) và 7 chỗ khác.
- **Dòng 33.** `edge`. Người làm: [`ReadSession.edge`](phien.md#readsessionedge). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`LimitedGraphSession.edge`](../execution/hop-dong.md#limitedgraphsessionedge), [`EdgeService.findEdge`](dich-vu.md#edgeservicefindedge).
- **Dòng 40.** Hàm được gọi nhiều nhất cả hệ thống. Mọi thuật toán đi trên đồ thị đều dựng từ nó. `edges`. Người làm: [`ReadSession.edges`](phien.md#readsessionedges). Ai gọi: [`DrawableGraph.near`](../execution/hop-dong.md#drawablegraphnear), [`LimitedGraphSession.edges`](../execution/hop-dong.md#limitedgraphsessionedges), [`GraphSessions.removeVertex`](phien.md#graphsessionsremovevertex), [`ExploreService.edgesOfLabel`](../query/hop-dong.md#exploreserviceedgesoflabel), [`ExploreService.addRemainingEdges`](../query/hop-dong.md#exploreserviceaddremainingedges), [`Surroundings.of`](../query/lich-su.md#surroundingsof-2).
- **Dòng 42.** `vertices`. Người làm: [`ReadSession.vertices`](phien.md#readsessionvertices). Ai gọi: [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2).
- **Dòng 45.** `Stream<Vertex> vertices(Search search, Runnable each);`: `each` được gọi ở **mỗi dòng đọc lên**, kể cả dòng không khớp. Nhờ đó câu truy vấn đếm được mình đã đọc bao nhiêu và dừng khi quá giới hạn. Nếu chỉ đếm dòng khớp thì một câu đọc 10 triệu dòng mà không khớp dòng nào sẽ chạy mãi không bị chặn. `vertices`. Người làm: [`ReadSession.vertices`](phien.md#readsessionvertices-2). Ai gọi: [`LimitedGraphSession.vertices`](../execution/hop-dong.md#limitedgraphsessionvertices).
- **Dòng 47.** `edges`. Người làm: [`ReadSession.edges`](phien.md#readsessionedges-2). Ai gọi: [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2).
- **Dòng 50.** `edges`. Người làm: [`ReadSession.edges`](phien.md#readsessionedges-3). Ai gọi: [`LimitedGraphSession.edges`](../execution/hop-dong.md#limitedgraphsessionedges-2).
- **Dòng 57.** Ví dụ `most` là 8: nhận về tối đa 8 khúc, giao cho 8 luồng cùng đọc. `vertexParts`. Người làm: [`ReadSession.vertexParts`](phien.md#readsessionvertexparts). Ai gọi: [`LimitedGraphSession.vertexParts`](../execution/hop-dong.md#limitedgraphsessionvertexparts).
- **Dòng 60.** `edgeParts`. Người làm: [`ReadSession.edgeParts`](phien.md#readsessionedgeparts-2). Ai gọi: [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts).
- **Dòng 69.** `edgeParts`. Người làm: [`ReadSession.edgeParts`](phien.md#readsessionedgeparts). Ai gọi: [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts-2).
- **Dòng 77.** Dành cho danh sách có nút "Trang sau". Máy chủ không nhớ gì giữa hai lần gọi, chỗ đọc tiếp nằm trong chữ `after` mà bên gọi giữ. `vertices`. Người làm: [`ReadSession.vertices`](phien.md#readsessionvertices-3). Ai gọi: [`LimitedGraphSession.vertices`](../execution/hop-dong.md#limitedgraphsessionvertices-2).
- **Dòng 80.** `vertexId`. Người làm: [`ReadSession.vertexId`](phien.md#readsessionvertexid). Ai gọi: [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.findVertex`](dich-vu.md#vertexservicefindvertex), [`VertexService.updateVertex`](dich-vu.md#vertexserviceupdatevertex), [`VertexService.writeComputedValues`](dich-vu.md#vertexservicewritecomputedvalues-2), [`ExploreService.requireVertex`](../query/hop-dong.md#exploreservicerequirevertex).
- **Dòng 83.** `vertexId`. Người làm: [`ReadSession.vertexId`](phien.md#readsessionvertexid-2). Ai gọi: [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices), [`RowWriter.end`](../ingest/nap.md#rowwriterend).
- **Dòng 91.** `slice`. Người làm: [`ReadSession.slice`](phien.md#readsessionslice). Ai gọi: [`GraphSource.Reader.take`](../ingest/noi-nguon.md#graphsourcereadertake).
- **Dòng 94.** `note`. Người làm: [`ReadSession.note`](phien.md#readsessionnote).
- **Dòng 97.** `matches`. Người làm: [`ReadSession.matches`](phien.md#readsessionmatches). Ai gọi: [`LimitedGraphSession.matches`](../execution/hop-dong.md#limitedgraphsessionmatches), [`ExploreService.addShareOfEachLabel`](../query/hop-dong.md#exploreserviceaddshareofeachlabel), [`ExploreService.addRemainingEdges`](../query/hop-dong.md#exploreserviceaddremainingedges).
- **Dòng 106.** `countParts`. Người làm: [`ReadSession.countParts`](phien.md#readsessioncountparts). Ai gọi: [`LimitedGraphSession.count`](../execution/hop-dong.md#limitedgraphsessioncount).
- **Dòng 109.** Bộ lập kế hoạch của Cypher hỏi hàm này để quyết định nên bắt đầu từ đỉnh nào. `estimate`. Người làm: [`ReadSession.estimate`](phien.md#readsessionestimate). Ai gọi: [`LimitedGraphSession.estimate`](../execution/hop-dong.md#limitedgraphsessionestimate).

## `GraphWriteSession.java`

*Interface, 94 dòng, `graphdata/api/GraphWriteSession.java`.*

Sửa một đồ thị. Mọi thay đổi trong một lần `GraphDataService.write` được hết hoặc không được gì.

`extends GraphReadSession`: ghi được thì cũng đọc được. Nhờ kế thừa, một hàm nhận `GraphReadSession` dùng được cả trong lúc đọc lẫn lúc ghi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `BiFunction` (nhận hai thứ, trả một).

**Dùng của dự án:** [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`IfExists`](kieu.md#ifexistsjava), [`Merge`](kieu.md#mergejava), [`Vertex`](kieu.md#vertexjava).

### Khai báo

```java 13
public interface GraphWriteSession extends GraphReadSession {
    /**
     * Từ đây chỉ kiểm tra thuộc tính bắt buộc ở cuối giao dịch. Câu truy vấn cần như vậy, vì nó có thể tạo đỉnh ở một
     * mệnh đề rồi mới gán thuộc tính ở mệnh đề sau.
     */
    void completeLater();

    /**
     * Từ đây nhận cả ID đưa vào cho những loại đỉnh mà bình thường tự sinh ID. Cần khi ID đã được cấp và ghi nhớ ở nơi
     * khác từ trước, để làm lại một việc dở thì gặp lại đúng đỉnh cũ.
     */
    void keepIds();

    /**
     * Thêm đỉnh, hoặc thay toàn bộ thuộc tính nếu đã có đỉnh mang ID này.
     *
     * @param id chỉ cần với loại đỉnh do người dùng tự đặt ID, còn lại để null
     */
    Vertex addVertex(String labelName, Object id, Map<String, ?> values);

    Vertex addVertex(String labelName, Object id, Map<String, ?> values, IfExists rule);

    /**
     * Giữ đỉnh này cho tới hết giao dịch. Cần gọi trước khi đọc một giá trị rồi ghi lại giá trị tính từ nó, ví dụ cộng
     * thêm 1, nếu không hai người cùng làm thì mất một lần cộng.
     */
    void holdVertex(Object id);

    /** Như {@link #holdVertex}, với cạnh. */
    void holdEdge(EdgeId id);

    /** Sửa những thuộc tính có trong {@code changes}, giá trị null là bỏ thuộc tính đó. */
    Vertex updateVertex(Object id, Map<String, ?> changes);

    /** Ghi thuộc tính OLAP cho một đỉnh có sẵn, giá trị null là bỏ. Không đụng tới thuộc tính thường của đỉnh đó. */
    Vertex writeOlap(Object id, Map<String, ?> values);

    /** Xóa đỉnh cùng mọi cạnh của nó. Trả về false nếu không có đỉnh này. */
    boolean removeVertex(Object id);

    /** Nối hai đỉnh, hoặc thay toàn bộ thuộc tính nếu cạnh này đã có. */
    Edge addEdge(String labelName, Object source, Object target, Map<String, ?> values);

    Edge addEdge(String labelName, Object source, Object target, Map<String, ?> values, IfExists rule);

    /** Sửa những thuộc tính có trong {@code changes}, giá trị null là bỏ thuộc tính đó. */
    Edge updateEdge(EdgeId id, Map<String, ?> changes);

    /**
     * Thêm đỉnh nếu chưa có. Có rồi thì chỉ đụng tới những thuộc tính nằm trong {@code values}.
     *
     * @param rules cách gộp từng thuộc tính, không nói thì là ghi đè
     */
    Vertex mergeVertex(String labelName, Object id, Map<String, ?> values, Map<String, Merge> rules);

    /** Như {@link #mergeVertex}, với cạnh. */
    Edge mergeEdge(String labelName, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules);

    /**
     * Làm thử một việc nhỏ trong giao dịch này. Dữ liệu không hợp lệ thì chỉ bỏ phần của việc này, những gì ghi trước
     * đó vẫn còn. Không có quyền thì cả giao dịch dừng, vì những việc sau cũng sẽ như vậy.
     *
     * @return câu báo lỗi, hoặc null nếu được
     */
    String attempt(Runnable work);

    /**
     * Chia việc cho nhiều luồng, mỗi luồng sửa một phần của đồ thị. Tất cả vẫn là một giao dịch: được hết hoặc không
     * được gì. Phần này không thấy phần kia vừa ghi gì; hai phần sửa cùng một đỉnh hoặc cạnh thì cả giao dịch được chạy
     * lại từ đầu, nên người gọi phải chia sao cho không trùng.
     */
    <P, T> List<T> together(List<P> pieces, BiFunction<GraphWriteSession, P, T> work);

    /** Đọc một ghi chú và giữ nó tới hết giao dịch, không ai khác đổi được. Null là chưa có. */
    String holdNote(String name);

    /** Lưu một ghi chú nhỏ cùng lúc với dữ liệu: dữ liệu ghi được thì ghi chú cũng ghi được, và ngược lại. */
    void note(String name, String content);

    /** Trả về false nếu không có cạnh này. */
    boolean removeEdge(EdgeId id);
}
```

- **Dòng 13.** `extends`: [`GraphReadSession`](#graphreadsessionjava) (Đọc một đồ thị).
- **Dòng 18.** `void completeLater();`: Câu `CREATE (a:nguoi) SET a.ten = 'An'` tạo đỉnh trước, gán tên sau. Nếu kiểm ngay thì luôn báo thiếu tên. `completeLater`. Người làm: [`WriteSession.completeLater`](phien.md#writesessioncompletelater). Ai gọi: [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor).
- **Dòng 24.** `void keepIds();`: Việc nhập dữ liệu dùng: ID cấp ở lần chạy trước được ghi nhớ, lần chạy lại phải ra đúng đỉnh cũ chứ không đẻ thêm. `keepIds`. Người làm: [`WriteSession.keepIds`](phien.md#writesessionkeepids). Ai gọi: [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite).
- **Dòng 31.** `Map<String, ?>`: khóa là chữ, giá trị kiểu gì cũng nhận. Đọc được mọi loại `Map`, đổi lại không cho thêm phần tử vào. `addVertex`. Người làm: [`WriteSession.addVertex`](phien.md#writesessionaddvertex). Ai gọi: [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.addVertex`](dich-vu.md#vertexserviceaddvertex).
- **Dòng 33.** `addVertex`. Người làm: [`WriteSession.addVertex`](phien.md#writesessionaddvertex-2). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload), [`WriteClauses.addVertex`](../query/chay.md#writeclausesaddvertex), [`GremlinGraph.addVertex`](../query/gremlin.md#gremlingraphaddvertex).
- **Dòng 39.** `void holdVertex(Object id);`: Ví dụ `SET a.dem = a.dem + 1`. Hai người cùng đọc 5, cùng ghi 6, mất một lần cộng. Giữ trước thì người thứ hai đọc được 6. `holdVertex`. Người làm: [`WriteSession.holdVertex`](phien.md#writesessionholdvertex). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`WriteClauses.hold`](../query/chay.md#writeclauseshold).
- **Dòng 42.** `holdEdge`. Người làm: [`WriteSession.holdEdge`](phien.md#writesessionholdedge). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`WriteClauses.hold`](../query/chay.md#writeclauseshold).
- **Dòng 45.** `updateVertex`. Người làm: [`WriteSession.updateVertex`](phien.md#writesessionupdatevertex). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`GraphFileImport.add`](dich-vu.md#graphfileimportadd), [`VertexService.updateVertex`](dich-vu.md#vertexserviceupdatevertex), [`WriteClauses.update`](../query/chay.md#writeclausesupdate), [`GremlinProperties.OfVertex.remove`](../query/gremlin.md#gremlinpropertiesofvertexremove), [`GremlinVertex.property`](../query/gremlin.md#gremlinvertexproperty).
- **Dòng 48.** `writeOlap`. Người làm: [`WriteSession.writeOlap`](phien.md#writesessionwriteolap). Ai gọi: [`VertexService.writeComputedValues`](dich-vu.md#vertexservicewritecomputedvalues-2).
- **Dòng 51.** `removeVertex`. Người làm: [`WriteSession.removeVertex`](phien.md#writesessionremovevertex). Ai gọi: [`LimitedGraphSession.removeVertex`](../execution/hop-dong.md#limitedgraphsessionremovevertex), [`GraphSessions.removeVertex`](phien.md#graphsessionsremovevertex).
- **Dòng 54.** `addEdge`. Người làm: [`WriteSession.addEdge`](phien.md#writesessionaddedge). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`EdgeService.addEdge`](dich-vu.md#edgeserviceaddedge-2), [`GraphFileImport.write`](dich-vu.md#graphfileimportwrite).
- **Dòng 56.** `addEdge`. Người làm: [`WriteSession.addEdge`](phien.md#writesessionaddedge-2). Ai gọi: [`RowWriter.edges`](../ingest/nap.md#rowwriteredges), [`SampleService.load`](../ingest/ra-ngoai.md#sampleserviceload), [`WriteClauses.addEdge`](../query/chay.md#writeclausesaddedge), [`GremlinGraph.addEdge`](../query/gremlin.md#gremlingraphaddedge).
- **Dòng 59.** `updateEdge`. Người làm: [`WriteSession.updateEdge`](phien.md#writesessionupdateedge). Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge), [`WriteClauses.update`](../query/chay.md#writeclausesupdate), [`GremlinEdge.property`](../query/gremlin.md#gremlinedgeproperty).
- **Dòng 66.** Việc nhập dữ liệu dùng: dòng thứ hai nói về cùng một người thì cộng dồn số tiền, thay vì ghi đè. `mergeVertex`. Người làm: [`WriteSession.mergeVertex`](phien.md#writesessionmergevertex). Ai gọi: [`RowWriter.vertices`](../ingest/nap.md#rowwritervertices).
- **Dòng 69.** `mergeEdge`. Người làm: [`WriteSession.mergeEdge`](phien.md#writesessionmergeedge). Ai gọi: [`RowWriter.edges`](../ingest/nap.md#rowwriteredges).
- **Dòng 77.** `String attempt(Runnable work);`: Nhập một lô 500 dòng, dòng 37 sai kiểu: chỉ bỏ dòng 37, giữ 499 dòng kia, và nhận về câu báo lỗi để ghi vào danh sách. `attempt`. Người làm: [`WriteSession.attempt`](phien.md#writesessionattempt). Ai gọi: [`ProposalWriter.write`](../ai/rut-trich.md#proposalwriterwrite-2), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite-2).
- **Dòng 84.** `P` là một phần việc, `T` là kết quả của phần đó. `BiFunction` là hàm nhận hai thứ. `together`. Người làm: [`WriteSession.together`](phien.md#writesessiontogether). Ai gọi: [`Importer.Run.writeParts`](../ingest/nap.md#importerrunwriteparts).
- **Dòng 87.** `holdNote`. Người làm: [`WriteSession.holdNote`](phien.md#writesessionholdnote). Ai gọi: [`Importer.Run.begin`](../ingest/nap.md#importerrunbegin), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite), [`Importer.Run.mark`](../ingest/nap.md#importerrunmark).
- **Dòng 90.** `void note(String name, String content);`: Ghi "đã đọc Kafka tới tin số 900" cùng giao dịch với dữ liệu của tin đó. Xem bảng `NOTE` ở [`Table`](../store/kho.md#tablejava). `note`. Người làm: [`WriteSession.note`](phien.md#writesessionnote). Ai gọi: [`Importer.Run.begin`](../ingest/nap.md#importerrunbegin), [`Importer.Run.write`](../ingest/nap.md#importerrunwrite), [`Importer.Run.mark`](../ingest/nap.md#importerrunmark).
- **Dòng 93.** `removeEdge`. Người làm: [`WriteSession.removeEdge`](phien.md#writesessionremoveedge). Ai gọi: [`EdgeService.removeEdge`](dich-vu.md#edgeserviceremoveedge), [`WriteClauses.delete`](../query/chay.md#writeclausesdelete), [`GremlinEdge.remove`](../query/gremlin.md#gremlinedgeremove).

## `ResultPart.java`

*Interface, 13 dòng, `graphdata/api/ResultPart.java`.*

Một khúc của một kết quả tìm kiếm lớn. Mỗi khúc đọc riêng được, trên luồng nào cũng được, miễn là phiên đọc còn mở; đọc lần lượt các khúc thì được đúng kết quả đó, đúng cả thứ tự.

Một khúc **chưa được đọc**. Nó giống tờ giấy ghi "đọc từ đây tới đây"; gọi `open` thì mới đọc thật. Nhờ vậy chia khúc xong mới giao cho các luồng.

**Mượn từ thư viện**

- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

### Khai báo

```java 9
@FunctionalInterface
public interface ResultPart<T> {
    /** @param each được gọi mỗi lần đọc một dòng */
    Stream<T> open(Runnable each);
}
```

- **Dòng 9.** `@FunctionalInterface`: Nói rằng giao diện này chỉ có một hàm, nên viết được bằng lambda: `each -> ...`. Ai lỡ thêm hàm thứ hai thì trình biên dịch báo lỗi. [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 12.** `open`. Ai gọi: [`LimitedGraphSession.open`](../execution/hop-dong.md#limitedgraphsessionopen), [`EdgeReader.parts`](doc.md#edgereaderparts), [`LabelReader.countAlive`](doc.md#labelreadercountalive), [`VertexReader.parts`](doc.md#vertexreaderparts), [`SearchSplitter.withoutLoops`](../query/tim-mau.md#searchsplitterwithoutloops).

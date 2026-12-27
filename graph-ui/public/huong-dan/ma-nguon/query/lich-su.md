# Lịch sử, câu đã lưu và tìm nhanh

Thuộc module [`query`](../query.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`QueryHistory.java`](#queryhistoryjava) | Dòng của bảng SQL | Một lần chạy câu truy vấn. |
| [`QueryShape.java`](#queryshapejava) | Lớp | Dạng chung của một câu: câu đó sau khi thay các giá trị cụ thể bằng dấu hỏi. |
| [`SavedQuery.java`](#savedqueryjava) | Dòng của bảng SQL | Câu hay dùng mà một người lưu lại cho một đồ thị. |
| [`Surroundings.java`](#surroundingsjava) | Record | Một đỉnh và những gì nối với nó, để kể cho người xem. |
| [`VertexExpansion.java`](#vertexexpansionjava) | Record | Yêu cầu mở rộng một đỉnh: đi theo những cạnh nào để thêm vào hình. |
| [`QueryHistoryRepository.java`](#queryhistoryrepositoryjava) | Repository | Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê. |
| [`SavedQueryRepository.java`](#savedqueryrepositoryjava) | Repository | Các câu truy vấn mà mỗi người lưu lại để dùng sau. |
| [`NameSearch.java`](#namesearchjava) | Bean | Hỏi chỉ mục trước; chỉ mục không trả lời được thì dò từng đỉnh, nhưng có chừng mực. |

## `QueryHistory.java`

*Dòng của bảng SQL, 39 dòng, `query/domain/QueryHistory.java`.*

Một lần chạy câu truy vấn.

Một dòng của bảng `query_history`.

- `duration`: thời gian chạy, tính bằng mili giây
- `error`: câu báo lỗi, null nếu không có lỗi
- `reads`: đã đọc bao nhiêu đỉnh và cạnh, 0 nếu không đếm được
- `shape`: câu sau khi bỏ các giá trị cụ thể, xem `QueryShape`
- `taskId`: tác vụ đang chạy câu này, null nếu câu chạy ngay

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

**Dùng của dự án:** [`Language`](hop-dong.md#languagejava).

### Khai báo

```java 17
@Table
public record QueryHistory(
        @Id Long id,
        long graphId,
        String username,
        Language language,
        String content,
        Status status,
        long duration,
        long reads,
        String shape,
        String error,
        Long taskId,
        LocalDateTime createdAt) {
```

- **Dòng 17.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `query_history`.
- **Dòng 18.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 19.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `QueryHistory.Status`

Câu đã chạy tới đâu.

```java 32
public enum Status {
    RUNNING,
    /** Chạy ở nền và đang mở giao dịch ghi. Máy chủ chết ở đúng lúc này thì không biết đã ghi hay chưa. */
    WRITING,
    SUCCESS,
    FAILED
}
```

- **Dòng 32.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 35.** `WRITING,`: Trạng thái đặc biệt, xem [`QueryTask.run`](hop-dong.md#querytaskrun).

## `QueryShape.java`

*Lớp, 119 dòng, `query/domain/QueryShape.java`.*

Dạng chung của một câu: câu đó sau khi thay các giá trị cụ thể bằng dấu hỏi. Nhờ vậy "tìm người có mã 1" và "tìm người có mã 2" được đếm chung một dòng khi thống kê.

`MATCH (a {ma: 1}) RETURN a` và `MATCH (a {ma: 2}) RETURN a` là cùng một câu với máy. Lớp này đổi cả hai thành `MATCH (a {ma: ?}) RETURN a`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `Deque` (hàng đợi hai đầu), `Set` (tập hợp không trùng).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).

**Dùng của dự án:** [`Language`](hop-dong.md#languagejava).

### Khai báo

```java 14
public final class QueryShape {
    /** Vừa với cột trong cơ sở dữ liệu. Hai câu dài giống nhau tới chừng này thì coi như một. */
    private static final int LONGEST = 1000;
    /**
     * Chuỗi không đóng thì kéo tới hết câu; nếu bỏ qua nó thì mỗi dấu nháy lại phải dò tới cuối một lần. Theo thứ tự:
     * chuỗi, số, tên, dấu mở ngoặc, dấu đóng ngoặc, dấu phẩy. Số bước đi trong {@code *1..3} thì để nguyên vì đó là câu
     * khác.
     */
    private static final Pattern TOKEN = Pattern.compile(
            "(?<text>'(?:[^'\\\\]|\\\\.)*+(?:'|\\\\?+\\z)|\"(?:[^\"\\\\]|\\\\.)*+(?:\"|\\\\?+\\z))"
                    + "|(?<number>(?<![.*$])\\b\\d++(?:\\.\\d++)?+\\b(?!\\.\\.))"
                    + "|(?<word>[\\p{L}_$][\\p{L}\\p{N}_$]*+)"
                    + "|(?<open>\\()|(?<close>\\))|(?<comma>,)",
            Pattern.DOTALL | Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern MANY = Pattern.compile("\\?(?:\\s*+,\\s*+\\?)++");
    private static final Pattern BLANK = Pattern.compile("\\s++");
    private static final Pattern PROFILE = Pattern.compile("^(?i:profile)\\s++");
    private static final Pattern EXPLAIN = Pattern.compile("^(?i:explain)\\s++");
    /** Trong Gremlin, nhãn và tên thuộc tính cũng viết như chuỗi. Chỉ chuỗi nằm trong những bước này mới là giá trị. */
    private static final Set<String> VALUES = Set.of(
            "V",
            "E",
            "hasId",
            "is",
            "eq",
            "neq",
            "gt",
            "gte",
            "lt",
            "lte",
            "within",
            "without",
            "between",
            "inside",
            "outside",
            "startingWith",
            "endingWith",
            "containing",
            "notStartingWith",
            "notEndingWith",
            "notContaining",
            "regex",
            "constant",
            "inject");
    /** Ở những bước này thì chữ đầu tiên là tên, các chữ sau là giá trị. */
    private static final Set<String> NAME_THEN_VALUE = Set.of("has", "property");

    private QueryShape() {}
```

- **Dòng 16.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 22.** `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 23.** `(?<text>`: Nhóm có tên trong biểu thức chính quy. Lấy ra bằng `token.group("text")`, dễ đọc hơn số thứ tự.
- **Dòng 27.** `Pattern.UNICODE_CHARACTER_CLASS`: Để `\b` hiểu chữ có dấu tiếng Việt là chữ.
- **Dòng 34.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `QueryShape.of`

Rỗng nếu câu chỉ hỏi cách chạy: nó không chạy thật nên không được tính vào thống kê.

*Ai gọi: [`QueryLog.record`](hop-dong.md#querylogrecord), [`QueryLog.submit`](hop-dong.md#querylogsubmit). Kiểm thử gọi thẳng: `QueryShapeTest`.*

```java 65
public static String of(Language language, String content) {
    String shape = language == Language.ALGORITHM ? algorithm(content) : question(language, content);
    return shape.length() <= LONGEST ? shape : shape.substring(0, LONGEST);
}
```

- **Dòng 66.** [`QueryShape.algorithm`](#queryshapealgorithm): Thuật toán được ghi dưới dạng JSON, tên đứng trước tham số. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `QueryShape.algorithm`

Thuật toán được ghi dưới dạng JSON, tên đứng trước tham số.

*Ai gọi: [`QueryShape.of`](#queryshapeof).*

```java 71
private static String algorithm(String content) {
    int params = content.indexOf(",\"params\"");
    return params < 0 ? content : content.substring(0, params) + "}";
}
```

### `QueryShape.question`

*Ai gọi: [`QueryShape.of`](#queryshapeof).*

```java 76
private static String question(Language language, String content) {
    String shape = BLANK.matcher(MANY.matcher(bare(language, content)).replaceAll("?…"))
            .replaceAll(" ")
            .strip();
    return EXPLAIN.matcher(shape).lookingAt() ? "" : PROFILE.matcher(shape).replaceFirst("");
}
```

- **Dòng 77.** `MANY.matcher(bare(language, content)).replaceAll("?…")`: Danh sách `[1, 2, 3]` và `[4, 5]` cùng thành `[?…]`, để danh sách dài ngắn khác nhau vẫn là một dạng. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 79.** `strip` của `String`: bỏ dấu cách ở hai đầu.

### `QueryShape.bare`

*Ai gọi: [`QueryShape.question`](#queryshapequestion).*

```java 83
private static String bare(Language language, String content) {
    StringBuilder shape = new StringBuilder();
    Deque<Step> inside = new ArrayDeque<>();
    String word = "";
    Matcher token = TOKEN.matcher(content);
    while (token.find()) {
        Step step = inside.peek();
        boolean value = token.group("number") != null
                || token.group("text") != null
                        && (language == Language.CYPHER || step == null || step.takesValue());
        token.appendReplacement(shape, value ? "?" : Matcher.quoteReplacement(token.group()));
        if (token.group("open") != null) {
            inside.push(new Step(word));
        } else if (token.group("close") != null) {
            inside.poll();
        } else if (token.group("comma") != null && step != null) {
            step.later = true;
        }
        word = token.group("word") == null ? "" : token.group("word");
    }
    return token.appendTail(shape).toString();
}
```

- **Dòng 88.** `find` của `Matcher`: tìm chỗ khớp kế tiếp.
- **Dòng 89.** `peek` của `Deque`: nhìn đầu hàng mà không lấy ra.
- **Dòng 90.** `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.
- **Dòng 93.** Chép phần giữa hai lần khớp, rồi chép phần thay thế. `quoteReplacement` để dấu `$` trong câu không bị hiểu là "nhóm số".
- **Dòng 94.** `if (token.group("open") != null) {`: Nhớ đang ở trong ngoặc của bước nào. Trong Gremlin, `has('ten','An')` thì `'ten'` là tên còn `'An'` mới là giá trị.
- **Dòng 95.** `push` của `Deque`: đặt lên đầu.

### `QueryShape.Step`

```java 106
private static final class Step {
    private final String name;
    /** Đã qua dấu phẩy đầu tiên trong ngoặc. */
    private boolean later;

    private Step(String name) {
        this.name = name;
    }
```

- **Dòng 107.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 112.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `QueryShape.Step.takesValue`

*Ai gọi: [`QueryShape.bare`](#queryshapebare).*

```java 115
private boolean takesValue() {
    return VALUES.contains(name) || later && NAME_THEN_VALUE.contains(name);
}
```

## `SavedQuery.java`

*Dòng của bảng SQL, 19 dòng, `query/domain/SavedQuery.java`.*

Câu hay dùng mà một người lưu lại cho một đồ thị.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

**Dùng của dự án:** [`Language`](hop-dong.md#languagejava).

### Khai báo

```java 11
@Table
public record SavedQuery(
        @Id Long id,
        @JsonIgnore long graphId,
        @JsonIgnore String username,
        @JsonProperty("type") Language language,
        String name,
        String content,
        @JsonProperty("create_time") LocalDateTime createdAt) {}
```

- **Dòng 11.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `saved_query`.
- **Dòng 13.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 14.** [`@JsonIgnore`](../annotation.md#jsonignore) Trường này không được gửi ra ngoài.
- **Dòng 15.** `@JsonIgnore String username`: Không gửi ra ngoài. Người gọi chỉ thấy câu của chính mình nên không cần. [`@JsonIgnore`](../annotation.md#jsonignore) Trường này không được gửi ra ngoài.
- **Dòng 16.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `type`.
- **Dòng 19.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `create_time`.

## `Surroundings.java`

*Record, 70 dòng, `query/domain/Surroundings.java`.*

Một đỉnh và những gì nối với nó, để kể cho người xem.

Mỗi loại quan hệ lấy riêng một ít và đếm riêng. Lấy chung một mẻ thì ở đỉnh "Hà Nội", mấy trăm người dân chiếm hết chỗ, người xem không biết ở đó còn có trường học, công ty.

Cho bảng "Kể về đỉnh này" ở màn hình Tìm dữ liệu.

- `relations`: số cạnh của từng loại quan hệ, chỉ gồm loại có cạnh

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`GraphJson`](../graphdata/kieu.md#graphjsonjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava).

### Khai báo

```java 24
public record Surroundings(Map<String, Object> graphView, List<Relation> relations) {
    /** Đếm tới đây là đủ biết "rất nhiều". Đỉnh có cả triệu cạnh mà đếm cho hết thì người xem phải ngồi chờ. */
    static final int COUNTED = 10_000;
```

### `Surroundings.Relation`

- `complete`: false nếu còn nhiều hơn `count`

```java 29
public record Relation(String label, long count, boolean complete) {}
```

### `Surroundings.of`

- `each`: mỗi loại quan hệ lấy tối đa ngần này cạnh

*Ai gọi: [`ExploreService.describeSurroundings`](hop-dong.md#exploreservicedescribesurroundings).*

```java 32
public static Surroundings of(GraphReadSession view, Vertex start, List<EdgeLabel> labels, int each) {
    Map<Object, Vertex> vertices = new LinkedHashMap<>(Map.of(start.id(), start));
    Map<EdgeId, Edge> edges = new LinkedHashMap<>();
    List<Relation> relations = new ArrayList<>();
    for (EdgeLabel label : labels) {
        long[] count = {0};
        of(view, start, label).limit(COUNTED + 1L).forEach(edge -> {
            if (count[0]++ >= each) {
                return;
            }
            Object other = edge.source().equals(start.id()) ? edge.target() : edge.source();
            vertices.computeIfAbsent(other, view::vertex);
            edges.put(edge.id(), edge);
        });
        if (count[0] > 0) {
            relations.add(new Relation(label.name(), Math.min(count[0], COUNTED), count[0] <= COUNTED));
        }
    }
    return new Surroundings(GraphJson.of(vertices.values(), edges.values()), List.copyOf(relations));
}
```

- **Dòng 33.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 36.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 37.** `long[] count = {0};`: Lambda không sửa được biến thường ở ngoài, nhưng sửa được phần tử của mảng. Mẹo quen thuộc.
- **Dòng 38.** `.limit(COUNTED + 1L)`: Đọc dư một cạnh để biết có nhiều hơn 10.000 không. `forEach` của `Stream`: làm một việc với từng phần tử. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 39.** `if (count[0]++ >= each) {`: Đủ số cần vẽ thì chỉ đếm tiếp, không giữ.
- **Dòng 43.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn. [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 47.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 50.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `Surroundings.of (2)`

Mọi cạnh của một loại. Cạnh nối đỉnh với chính nó chỉ tính một lần.

*Ai gọi: [`ExploreService.edgesOfLabel`](hop-dong.md#exploreserviceedgesoflabel), [`Surroundings.of`](#surroundingsof).*

```java 54
public static Stream<Edge> of(GraphReadSession view, Vertex vertex, EdgeLabel label) {
    List<String> only = List.of(label.name());
    return Stream.concat(
            view.edges(vertex.id(), Direction.OUT, only),
            view.edges(vertex.id(), Direction.IN, only)
                    .filter(edge -> !edge.source().equals(edge.target())));
}
```

- **Dòng 55.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 56.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 57.** [`GraphReadSession.edges`](../graphdata/hop-dong.md#graphreadsessionjava): Các cạnh gắn với một đỉnh.
- **Dòng 59.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `Surroundings.labels`

Những loại quan hệ mà đỉnh loại này có thể có, theo thứ tự khai báo.

*Ai gọi: [`ExploreService.describeSurroundings`](hop-dong.md#exploreservicedescribesurroundings), [`ExploreService.addShareOfEachLabel`](hop-dong.md#exploreserviceaddshareofeachlabel).*

```java 63
public static List<EdgeLabel> labels(GraphReadSession view, Vertex vertex) {
    return view.schema().edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .filter(label -> vertex.label().equals(label.sourceLabel())
                    || vertex.label().equals(label.targetLabel()))
            .toList();
}
```

- **Dòng 64.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa. [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.
- **Dòng 68.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

## `VertexExpansion.java`

*Record, 18 dòng, `query/domain/VertexExpansion.java`.*

Yêu cầu mở rộng một đỉnh: đi theo những cạnh nào để thêm vào hình.

- `edgeLabels`: những loại cạnh được đi theo, rỗng là mọi loại
- `conditions`: điều kiện về thuộc tính của cạnh, rỗng là cạnh nào cũng được

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Condition`](../graphdata/kieu.md#conditionjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 13
public record VertexExpansion(
        String vertexLabel, Object vertexId, List<String> edgeLabels, Direction direction, List<Condition> conditions) {
```

### `VertexExpansion.everyLabel`

*Ai gọi: [`ExploreService.expandVertex`](hop-dong.md#exploreserviceexpandvertex-2).*

```java 15
public boolean everyLabel() {
    return edgeLabels.isEmpty();
}
```

## `QueryHistoryRepository.java`

*Repository, 95 dòng, `query/persistence/QueryHistoryRepository.java`.*

Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê.

Đọc ghi bảng `query_history`: xem lại câu đã chạy, thống kê câu tốn thời gian, và dọn những dòng quá cũ.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`QueryStatistics.Usage`](hop-dong.md#querystatisticsjava), [`QueryHistory`](#queryhistoryjava), [`Language`](hop-dong.md#languagejava).

### Khai báo

```java 14
public interface QueryHistoryRepository extends ListCrudRepository<QueryHistory, Long> {
```

- **Dòng 14.** `extends`: `ListCrudRepository<QueryHistory, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

### `QueryHistoryRepository.page`

*Ai gọi: [`QueryLog.page`](hop-dong.md#querylogpage).*

```java 15
@Query("""
        select *
        from query_history
        where graph_id = :graphId
          and username = :username
          and language = :language
        order by id desc limit :size offset :offset
        """)
List<QueryHistory> page(long graphId, String username, Language language, long size, long offset);
```

- **Dòng 15.** [`@Query`](../annotation.md#query) `:graphId`, `:username`, `:language`, `:size`, `:offset` lấy từ tham số cùng tên. `"""`: chuỗi viết trên nhiều dòng.

### `QueryHistoryRepository.finish`

*Ai gọi: [`QueryLog.finish`](hop-dong.md#querylogfinish), [`QueryLog.failed`](hop-dong.md#querylogfailed).*

```java 31
@Modifying
@Query("""
        update query_history
        set status = :status, duration = :duration, reads = :reads, error = :error
        where id = :id
        """)
void finish(long id, QueryHistory.Status status, long duration, long reads, String error);
```

- **Dòng 31.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 32.** [`@Query`](../annotation.md#query) `:status`, `:duration`, `:reads`, `:error`, `:id` lấy từ tham số cùng tên.

### `QueryHistoryRepository.costliest`

Gộp các lần chạy có chung dạng câu. Nguyên văn lấy từ lần chạy lâu nhất, nên mỗi nhóm chỉ đọc một nội dung.

*Ai gọi: [`QueryLog.costliest`](hop-dong.md#querylogcostliest).*

```java 40
@Query("""
        select graph_id, language, shape, content as sample,
          times, average, longest, total, reads, failed, last_run
        from (
          select graph_id, language, shape, content,
            row_number() over (partition by graph_id, language, shape order by duration desc, id desc) as place,
            count(*) over (partition by graph_id, language, shape) as times,
            cast(avg(duration) over (partition by graph_id, language, shape) as bigint) as average,
            max(duration) over (partition by graph_id, language, shape) as longest,
            cast(sum(duration) over (partition by graph_id, language, shape) as bigint) as total,
            max(reads) over (partition by graph_id, language, shape) as reads,
            count(case when status = 'FAILED' then 1 end) over (partition by graph_id, language, shape) as failed,
            max(created_at) over (partition by graph_id, language, shape) as last_run
          from query_history
          where created_at >= :since
            and shape <> ''
            and status in ('SUCCESS', 'FAILED')
        ) runs
        where place = 1
        order by total desc, last_run desc limit :limit
        """)
List<Usage> costliest(LocalDateTime since, int limit);
```

- **Dòng 40.** [`@Query`](../annotation.md#query) `:since`, `:limit` lấy từ tham số cùng tên.
- **Dòng 45.** *Hàm cửa sổ* của SQL: chia thành từng nhóm cùng dạng câu, đánh số trong nhóm, lâu nhất là số 1. `group by` thường không lấy được nguyên văn của đúng dòng lâu nhất.
- **Dòng 58.** `where place = 1`: Mỗi nhóm còn lại một dòng.

### `QueryHistoryRepository.trim`

Chỉ giữ `keep` lần chạy gần nhất của mỗi người trên mỗi đồ thị. Câu chưa xong thì chưa xóa.

*Ai gọi: [`QueryLog.trim`](hop-dong.md#querylogtrim).*

```java 64
default void trim(long graphId, String username, int keep) {
    newestToDrop(graphId, username, keep).ifPresent(id -> deleteUpTo(graphId, username, id));
}
```

- **Dòng 65.** `newestToDrop(graphId, username, keep).ifPresent(`: Tìm dòng thứ 501 tính từ mới nhất, rồi xóa mọi dòng từ đó trở về trước. `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `QueryHistoryRepository.newestToDrop`

Xếp theo cả ba cột của chỉ mục để đi thẳng trên chỉ mục, không phải đọc rồi mới sắp xếp.

*Ai gọi: [`QueryHistoryRepository.trim`](#queryhistoryrepositorytrim).*

```java 69
@Query("""
        select id
        from query_history
        where graph_id = :graphId
          and username = :username
        order by graph_id desc, username desc, id desc limit 1 offset :keep
        """)
Optional<Long> newestToDrop(long graphId, String username, int keep);
```

- **Dòng 69.** [`@Query`](../annotation.md#query) `:graphId`, `:username`, `:keep` lấy từ tham số cùng tên.

### `QueryHistoryRepository.deleteUpTo`

*Ai gọi: [`QueryHistoryRepository.trim`](#queryhistoryrepositorytrim).*

```java 78
@Modifying
@Query("""
        delete from query_history
        where graph_id = :graphId
          and username = :username
          and id <= :id
          and status in ('SUCCESS', 'FAILED')
        """)
void deleteUpTo(long graphId, String username, long id);
```

- **Dòng 78.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 79.** [`@Query`](../annotation.md#query) `:graphId`, `:username`, `:id` lấy từ tham số cùng tên.

### `QueryHistoryRepository.countByGraphIdAndUsernameAndLanguage`

```java 25
long countByGraphIdAndUsernameAndLanguage(long graphId, String username, Language language);
```

### `QueryHistoryRepository.mark`

```java 27
@Modifying
@Query("update query_history set status = :status where id = :id")
void mark(long id, QueryHistory.Status status);
```

- **Dòng 27.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 28.** [`@Query`](../annotation.md#query) `:status`, `:id` lấy từ tham số cùng tên.

### `QueryHistoryRepository.deleteByUsername`

```java 88
@Modifying
@Query("delete from query_history where username = :username")
void deleteByUsername(String username);
```

- **Dòng 88.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 89.** [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.

### `QueryHistoryRepository.deleteByGraph`

```java 92
@Modifying
@Query("delete from query_history where graph_id = :graphId")
void deleteByGraph(long graphId);
```

- **Dòng 92.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 93.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.

## `SavedQueryRepository.java`

*Repository, 21 dòng, `query/persistence/SavedQueryRepository.java`.*

Các câu truy vấn mà mỗi người lưu lại để dùng sau.

Đọc ghi bảng `saved_query`: câu mỗi người tự lưu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`SavedQuery`](#savedqueryjava), [`Language`](hop-dong.md#languagejava).

### Khai báo

```java 11
public interface SavedQueryRepository extends ListCrudRepository<SavedQuery, Long> {
    List<SavedQuery> findByGraphIdAndUsernameAndLanguageOrderByIdDesc(long graphId, String username, Language language);

    @Modifying
    @Query("delete from saved_query where username = :username")
    void deleteByUsername(String username);

    @Modifying
    @Query("delete from saved_query where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
```

- **Dòng 11.** `extends`: `ListCrudRepository<SavedQuery, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `findByGraphIdAndUsernameAndLanguageOrderByIdDesc`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from saved_query where graph_id = :graphId and username = :username and language = :language order by id desc`. Ai gọi: [`QueryService.examples`](hop-dong.md#queryserviceexamples), [`SavedQueryService.mine`](hop-dong.md#savedqueryservicemine).
- **Dòng 14.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 15.** [`@Query`](../annotation.md#query) `:username` lấy từ tham số cùng tên.
- **Dòng 16.** `deleteByUsername`. Ai gọi: [`QueryService.onAccountDeleted`](hop-dong.md#queryserviceonaccountdeleted).
- **Dòng 18.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 19.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 20.** `deleteByGraph`. Ai gọi: [`QueryService.onGraphDeleted`](hop-dong.md#queryserviceongraphdeleted).

## `NameSearch.java`

*Bean, 344 dòng, `query/search/NameSearch.java`.*

Hỏi chỉ mục trước; chỉ mục không trả lời được thì dò từng đỉnh, nhưng có chừng mực.

Người dùng gõ "nguyen van a" và mong thấy "Nguyễn Văn An". Lớp này lo việc đó. Hai bước: hỏi chỉ mục trước, rồi mới dò từng đỉnh trong giới hạn 20.000.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`VertexSearch`](hop-dong.md#vertexsearchjava), [`Index`](../schema/kieu.md#indexjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Status`](../schema/kieu.md#statusjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava), [`Names`](../shared/chung.md#namesjava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava).

### Khai báo

```java 33
@Component
class NameSearch implements VertexSearch {
    private static final int SCANNED = 20_000;
    /** Mỗi lần hỏi chỉ mục chỉ xem ngần này đỉnh. */
    private static final int LOOK_AT = 100;

    private static final int NAMES = 10;
    private static final double EXACT = 1;
```

- **Dòng 33.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 34.** `implements`: [`VertexSearch`](hop-dong.md#vertexsearchjava) (Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn).

### `NameSearch.Match`

Đỉnh khớp với một cái tên, và khớp tới mức nào.

```java 43
private record Match(Vertex vertex, double score) {}
```

### `NameSearch.Judge`

Cách chấm các giá trị của một đỉnh với những chữ cần tìm, 0 là không khớp.

Hai cách chấm điểm: từ trọn vẹn ([`NameSearch.sameWords`](#namesearchsamewords)) và từ gõ dở ([`NameSearch.startOfWords`](#namesearchstartofwords)).

```java 46
private interface Judge {
    double score(Collection<Object> values, String wanted);
}
```

- **Dòng 46.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 47.** `score`. Ai gọi: [`NameSearch.ask`](#namesearchask), [`NameSearch.scan`](#namesearchscan).

### `NameSearch.entered`

Những gì người dùng đã nhập cho đỉnh này. Kết quả tính toán không được tính là khớp: thuật toán chia nhóm gọi nhóm bằng tên một thành viên, nên tìm tên người đó sẽ ra cả nhóm.

*Ai gọi: [`NameSearch.ask`](#namesearchask), [`NameSearch.scan`](#namesearchscan).*

```java 54
private static Collection<Object> entered(VertexLabel label, Vertex vertex) {
    return vertex.properties().entrySet().stream()
            .filter(property -> label.property(property.getKey()).isPresent())
            .map(Map.Entry::getValue)
            .toList();
}
```

- **Dòng 55.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 56.** `label.property(property.getKey()).isPresent()`: Bỏ những thuộc tính `~…` là kết quả thuật toán. `isPresent` của `Optional`: có giá trị không.
- **Dòng 57.** `map` của `Stream`: đổi từng phần tử thành thứ khác.

### `NameSearch.named`

*Làm theo lời hứa của [`VertexSearch.named`](hop-dong.md#vertexsearchjava). Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-2), [`GraphSearch.knows`](../ai/tra-loi.md#graphsearchknows), [`GraphSearch.mentioned`](../ai/tra-loi.md#graphsearchmentioned), [`StartVertices.id`](../algorithm/dich-vu.md#startverticesid). Kiểm thử gọi thẳng: `AnswerTest`.*

```java 61
@Override
public Found named(LimitedGraphSession view, Collection<String> names, int limit) {
    List<VertexLabel> labels = view.schema().vertexLabels();
    Map<String, Map<Object, Match>> found = new LinkedHashMap<>();
    names.stream()
            .map(String::strip)
            .filter(name -> !WordTokenizer.of(name).isEmpty())
            .distinct()
            .limit(NAMES)
            .forEach(name -> found.put(name, new HashMap<>()));
    found.forEach((name, matches) -> ask(view, labels, name, matches, NameSearch::sameWords));
    Map<String, Map<Object, Match>> unsure = new HashMap<>(found);
    unsure.values().removeIf(matches -> matches.values().stream().anyMatch(match -> match.score() >= EXACT));
    boolean complete = unsure.isEmpty() || scan(view, labels, unsure, NameSearch::sameWords);
    // Lần lượt lấy đỉnh khớp nhất của từng tên, để một tên có quá nhiều đỉnh khớp không chiếm hết chỗ.
    List<List<Vertex>> ranked =
            found.values().stream().map(NameSearch::best).toList();
    Map<Object, Vertex> chosen = new LinkedHashMap<>();
    for (int rank = 0; chosen.size() < limit; rank++) {
        int now = rank;
        List<Vertex> next = ranked.stream()
                .filter(list -> list.size() > now)
                .map(list -> list.get(now))
                .toList();
        if (next.isEmpty()) {
            break;
        }
        for (Vertex vertex : next) {
            if (chosen.size() < limit) {
                chosen.putIfAbsent(vertex.id(), vertex);
            }
        }
    }
    return new Found(List.copyOf(chosen.values()), complete);
}
```

- **Dòng 61.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 63.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 68.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 71.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. [`NameSearch.ask`](#namesearchask): Tìm theo ID và theo chỉ mục, không phải đọc cả loại đỉnh. [`NameSearch.sameWords`](#namesearchsamewords): Giống từng chữ được 2, đủ các từ và không thừa từ nào được 1, càng thừa nhiều từ thì càng gần 0, thiếu từ thì bằng 0.
- **Dòng 73.** `unsure.values().removeIf(`: Tên nào đã có kết quả chắc chắn thì khỏi dò. `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 74.** [`NameSearch.scan`](#namesearchscan): Dò từng đỉnh, mỗi loại một phần đều nhau.
- **Dòng 79.** `for (int rank = 0; chosen.size() < limit; rank++)`: Lấy xoay vòng: hạng nhất của mỗi tên, rồi hạng nhì của mỗi tên.
- **Dòng 90.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.

### `NameSearch.typed`

*Làm theo lời hứa của [`VertexSearch.typed`](hop-dong.md#vertexsearchjava). Ai gọi: [`ExploreService.findVertices`](hop-dong.md#exploreservicefindvertices).*

```java 97
@Override
public Found typed(LimitedGraphSession view, String text, String label, int limit) {
    String wanted = text.strip();
    if (WordTokenizer.of(wanted).isEmpty()) {
        return new Found(List.of(), true);
    }
    List<VertexLabel> labels = label == null
            ? view.schema().vertexLabels()
            : List.of(view.schema().vertexLabel(label));
    Map<Object, Match> matches = new HashMap<>();
    ask(view, labels, wanted, matches, NameSearch::startOfWords);
    // Chỉ mục chỉ biết từ trọn vẹn, nên vẫn phải dò để ra những đỉnh khớp với từ gõ dở.
    boolean complete = scan(view, labels, Map.of(wanted, matches), NameSearch::startOfWords);
    return new Found(best(matches).stream().limit(limit).toList(), complete);
}
```

- **Dòng 107.** [`NameSearch.startOfWords`](#namesearchstartofwords): Như `sameWords`, nhưng mỗi từ chỉ cần là phần đầu của một từ, và tìm cả trong số.

### `NameSearch.called`

Dùng khi rút thông tin từ văn bản: "Hùng" trong tài liệu là đỉnh nào trong đồ thị? Phải đúng tên, không được đoán "Hưng".

*Làm theo lời hứa của [`VertexSearch.called`](hop-dong.md#vertexsearchjava). Ai gọi: [`ExistingVertexFinder.in`](../ai/rut-trich.md#existingvertexfinderin).*

```java 113
@Override
public Map<String, List<Vertex>> called(LimitedGraphSession view, VertexLabel label, Collection<String> names) {
    String field = label.nameField().orElseThrow();
    Map<String, Map<Object, Vertex>> found = new HashMap<>();
    for (String name : names) {
        for (Condition condition : shortcuts(label, name)) {
            try (Stream<Vertex> vertices = view.vertices(Search.label(label.name(), condition))) {
                vertices.limit(LOOK_AT)
                        .filter(vertex -> spoken(label, field, vertex).anyMatch(name::equalsIgnoreCase))
                        .forEach(vertex -> addTo(found, name, vertex));
            }
        }
    }
    if (label.propertyIndexes().stream()
            .noneMatch(index ->
                    index.status() == Status.CREATED && index.fields().equals(List.of(field)))) {
        Map<String, List<String>> wanted =
                names.stream().collect(Collectors.groupingBy(name -> name.toLowerCase(Locale.ROOT)));
        try (Stream<Vertex> vertices = view.vertices(Search.label(label.name()))) {
            vertices.limit(SCANNED)
                    .forEach(vertex -> spoken(label, field, vertex)
                            .flatMap(text -> wanted.getOrDefault(text.toLowerCase(Locale.ROOT), List.of()).stream())
                            .forEach(name -> addTo(found, name, vertex)));
        }
    }
    Map<String, List<Vertex>> called = new HashMap<>();
    found.forEach((name, vertices) -> called.put(name, List.copyOf(vertices.values())));
    return called;
}
```

- **Dòng 115.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`VertexLabel.nameField`](../schema/kieu.md#vertexlabelnamefield): Thuộc tính giữ tên gọi, khi loại đỉnh này phân biệt bằng mã chứ không phải bằng tên: nhân viên có mã NV05 tên là Bảo.
- **Dòng 119.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 121.** [`NameSearch.spoken`](#namesearchspoken): Những cách văn bản có thể gọi đỉnh này: tên, hoặc mã. `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.
- **Dòng 127.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.
- **Dòng 130.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `groupingBy` của `Collectors`: chia nhóm theo một giá trị. `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 134.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `NameSearch.addTo`

*Ai gọi: [`NameSearch.called`](#namesearchcalled).*

```java 143
private static void addTo(Map<String, Map<Object, Vertex>> found, String name, Vertex vertex) {
    found.computeIfAbsent(name, _ -> new LinkedHashMap<>()).put(vertex.id(), vertex);
}
```

### `NameSearch.mentioned`

*Làm theo lời hứa của [`VertexSearch.mentioned`](hop-dong.md#vertexsearchjava). Ai gọi: [`EntityLinker.in`](../ai/viet-cau.md#entitylinkerin).*

```java 147
@Override
public Map<String, List<Named>> mentioned(LimitedGraphSession view, Collection<String> phrases) {
    Function<String, List<String>> matcher = Names.matcher(phrases);
    Map<String, Map<Object, Named>> found = new HashMap<>();
    phrases.forEach(phrase -> view.find(phrase).ifPresent(vertex -> keep(found, phrase, new Named(vertex, null))));
    // Loại ít đỉnh được dò trước, để một loại rất lớn không ăn hết phần của những loại nhỏ.
    int left = SCANNED;
    for (VertexLabel label : view.schema().vertexLabels().stream()
            .sorted(Comparator.comparingLong(
                    label -> view.estimate(label, List.of()).rows()))
            .toList()) {
        List<String> naming = Stream.concat(
                        label.displayFields().stream(),
                        label.primaryKeys().size() == 1 ? label.primaryKeys().stream() : Stream.empty())
                .filter(property -> text(label, property))
                .distinct()
                .toList();
        if (naming.isEmpty()) {
            continue;
        }
        Consumer<Vertex> look = vertex -> keepMentioned(found, matcher, vertex, naming);
        boolean searchable = label.propertyIndexes().stream()
                .anyMatch(index -> index.status() == Status.CREATED
                        && index.type() == Index.Type.SEARCH
                        && index.fields().getFirst().equals(naming.getFirst()));
        int most = left;
        int seen = searchable ? 0 : read(view, Search.label(label.name()), most, look);
        left -= seen;
        // Dò hết cả loại rồi thì khỏi hỏi chỉ mục.
        if (!searchable && seen < most) {
            continue;
        }
        phrases.forEach(phrase -> shortcuts(label, phrase)
                .forEach(condition -> read(view, Search.label(label.name(), condition), LOOK_AT, look)));
    }
    Map<String, List<Named>> mentioned = new HashMap<>();
    found.forEach((phrase, vertices) -> mentioned.put(phrase, List.copyOf(vertices.values())));
    return mentioned;
}
```

- **Dòng 149.** [`Names.matcher`](../shared/chung.md#namesmatcher): Tra ngược: chữ trong dữ liệu là những tên nào trong số tên người dùng đã gõ.
- **Dòng 151.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.
- **Dòng 155.** `.sorted(Comparator.comparingLong(`: Loại nhỏ trước. 34 tỉnh thành phải được dò hết trước khi sang một triệu giao dịch. `sorted` của `Stream`: sắp thứ tự. `comparingLong` của `Comparator`: sắp theo một số nguyên lớn của phần tử.
- **Dòng 156.** [`LimitedGraphSession.estimate`](../execution/hop-dong.md#limitedgraphsessionestimate): Như `GraphReadSession.estimate`.
- **Dòng 159.** [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.
- **Dòng 165.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 171.** `getFirst` của `List`: phần tử đầu.

### `NameSearch.keep`

*Ai gọi: [`NameSearch.mentioned`](#namesearchmentioned), [`NameSearch.keepMentioned`](#namesearchkeepmentioned).*

```java 187
private static void keep(Map<String, Map<Object, Named>> found, String phrase, Named named) {
    found.computeIfAbsent(phrase, _ -> new LinkedHashMap<>())
            .putIfAbsent(named.vertex().id(), named);
}
```

### `NameSearch.keepMentioned`

- `naming`: những thuộc tính giữ tên gọi của đỉnh

*Ai gọi: [`NameSearch.mentioned`](#namesearchmentioned).*

```java 193
private static void keepMentioned(
        Map<String, Map<Object, Named>> found,
        Function<String, List<String>> matcher,
        Vertex vertex,
        List<String> naming) {
    for (String property : naming) {
        if (vertex.properties().get(property) instanceof String text) {
            matcher.apply(text).forEach(phrase -> keep(found, phrase, new Named(vertex, property)));
        }
    }
}
```

- **Dòng 199.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `NameSearch.read`

- Trả về: đã xem bao nhiêu đỉnh

*Ai gọi: [`NameSearch.mentioned`](#namesearchmentioned).*

```java 206
private static int read(LimitedGraphSession view, Search search, int most, Consumer<Vertex> look) {
    int[] seen = {0};
    try (Stream<Vertex> vertices = view.vertices(search)) {
        vertices.limit(most).peek(_ -> seen[0]++).forEach(look);
    }
    return seen[0];
}
```

- **Dòng 209.** `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó.

### `NameSearch.spoken`

Những cách văn bản có thể gọi đỉnh này: tên, hoặc mã.

*Ai gọi: [`NameSearch.called`](#namesearchcalled).*

```java 215
private static Stream<String> spoken(VertexLabel label, String field, Vertex vertex) {
    Stream<String> code = label.primaryKeys().size() == 1 ? label.primaryKeys().stream() : Stream.empty();
    return Stream.concat(Stream.of(field), code)
            .map(vertex.properties()::get)
            .filter(Objects::nonNull)
            .map(value -> String.valueOf(value).strip());
}
```

- **Dòng 217.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 219.** `nonNull` của `Objects`: khác null.

### `NameSearch.ask`

Tìm theo ID và theo chỉ mục, không phải đọc cả loại đỉnh.

*Ai gọi: [`NameSearch.named`](#namesearchnamed), [`NameSearch.typed`](#namesearchtyped).*

```java 224
private static void ask(
        LimitedGraphSession view, List<VertexLabel> labels, String name, Map<Object, Match> matches, Judge judge) {
    view.find(name)
            .filter(vertex -> labels.stream().anyMatch(label -> label.name().equals(vertex.label())))
            .ifPresent(vertex -> matches.put(vertex.id(), new Match(vertex, 2 * EXACT)));
    for (VertexLabel label : labels) {
        for (Condition condition : shortcuts(label, name)) {
            try (Stream<Vertex> vertices = view.vertices(Search.label(label.name(), condition))) {
                vertices.limit(LOOK_AT)
                        .forEach(vertex -> keep(matches, vertex, judge.score(entered(label, vertex), name)));
            }
        }
    }
}
```

- **Dòng 227.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 228.** `new Match(vertex, 2 * EXACT)`: Gõ đúng ID thì chắc chắn là thứ cần tìm, cho điểm cao nhất.
- **Dòng 233.** [`NameSearch.entered`](#namesearchentered): Những gì người dùng đã nhập cho đỉnh này.

### `NameSearch.shortcuts`

Tìm những đường nhanh để tra một cái tên trong một loại đỉnh.

*Ai gọi: [`NameSearch.called`](#namesearchcalled), [`NameSearch.mentioned`](#namesearchmentioned), [`NameSearch.ask`](#namesearchask).*

```java 239
private static List<Condition> shortcuts(VertexLabel label, String name) {
    List<Condition> conditions = new ArrayList<>();
    if (label.idStrategy() == IdStrategy.PRIMARY_KEY
            && label.primaryKeys().size() == 1
            && text(label, label.primaryKeys().getFirst())) {
        conditions.add(new Condition(label.primaryKeys().getFirst(), Operator.EQ, name));
    }
    for (Index index : label.propertyIndexes()) {
        if (index.status() != Status.CREATED || !text(label, index.fields().getFirst())) {
            continue;
        }
        if (index.type() == Index.Type.SEARCH) {
            conditions.add(new Condition(index.fields().getFirst(), Operator.SEARCH, name));
        } else if (index.fields().size() == 1) {
            conditions.add(new Condition(index.fields().getFirst(), Operator.EQ, name));
        }
    }
    return conditions;
}
```

- **Dòng 242.** `label.primaryKeys().size() == 1`: Khóa chính gồm một thuộc tính chữ thì gõ tên là ra đúng ID, nhanh nhất.
- **Dòng 251.** `Operator.SEARCH`: Chỉ mục tìm theo từ: gõ `An` ra cả `Trần Thị An`.
- **Dòng 252.** `else if (index.fields().size() == 1)`: Chỉ mục thường nhiều cột thì biết một cột chưa đủ để tra trúng.

### `NameSearch.text`

*Ai gọi: [`NameSearch.mentioned`](#namesearchmentioned), [`NameSearch.shortcuts`](#namesearchshortcuts).*

```java 259
private static boolean text(VertexLabel label, String property) {
    return label.property(property)
            .filter(key -> key.single() && key.dataType() == DataType.TEXT)
            .isPresent();
}
```

### `NameSearch.scan`

Dò từng đỉnh, mỗi loại một phần đều nhau. Trả về false nếu còn đỉnh chưa xem.

*Ai gọi: [`NameSearch.named`](#namesearchnamed), [`NameSearch.typed`](#namesearchtyped).*

```java 266
private static boolean scan(
        LimitedGraphSession view, List<VertexLabel> labels, Map<String, Map<Object, Match>> wanted, Judge judge) {
    int each = SCANNED / Math.max(1, labels.size());
    boolean complete = true;
    for (VertexLabel label : labels) {
        int[] seen = {0};
        try (Stream<Vertex> vertices = view.vertices(Search.label(label.name()))) {
            vertices.limit(each + 1L).forEach(vertex -> {
                if (++seen[0] > each) {
                    return;
                }
                Collection<Object> values = entered(label, vertex);
                wanted.forEach((name, matches) -> keep(matches, vertex, judge.score(values, name)));
            });
        }
        complete &= seen[0] <= each;
    }
    return complete;
}
```

- **Dòng 268.** `int each = SCANNED / Math.max(1, labels.size());`: Mỗi loại một phần bằng nhau. `max(1, …)` để đồ thị chưa có loại nào không bị chia cho 0. `max` của `Math`: lấy số lớn hơn.

### `NameSearch.keep (2)`

*Ai gọi: [`NameSearch.ask`](#namesearchask), [`NameSearch.scan`](#namesearchscan).*

```java 286
private static void keep(Map<Object, Match> matches, Vertex vertex, double score) {
    if (score > 0) {
        matches.merge(vertex.id(), new Match(vertex, score), (old, now) -> old.score() >= now.score() ? old : now);
    }
}
```

- **Dòng 288.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.

### `NameSearch.best`

*Ai gọi: [`NameSearch.named`](#namesearchnamed), [`NameSearch.typed`](#namesearchtyped).*

```java 292
private static List<Vertex> best(Map<Object, Match> matches) {
    return matches.values().stream()
            .sorted(Comparator.comparingDouble(Match::score)
                    .reversed()
                    .thenComparing(match -> String.valueOf(match.vertex().id())))
            .map(Match::vertex)
            .toList();
}
```

- **Dòng 294.** `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 295.** `reversed` của `Comparator`: đảo chiều sắp.
- **Dòng 296.** `thenComparing` của `Comparator`: bằng nhau thì so tiếp giá trị này.

### `NameSearch.sameWords`

Giống từng chữ được 2, đủ các từ và không thừa từ nào được 1, càng thừa nhiều từ thì càng gần 0, thiếu từ thì bằng 0.

*Ai gọi: [`NameSearch.named`](#namesearchnamed), [`NameSearch.startOfWords`](#namesearchstartofwords).*

```java 305
private static double sameWords(Collection<Object> values, String name) {
    Set<String> wanted = WordTokenizer.of(name);
    double best = 0;
    for (Object value : values) {
        if (!(value instanceof String text)) {
            continue;
        }
        if (text.strip().equalsIgnoreCase(name)) {
            return 2 * EXACT;
        }
        Set<String> words = WordTokenizer.of(text);
        if (words.containsAll(wanted)) {
            best = Math.max(best, EXACT * wanted.size() / words.size());
        }
    }
    return best;
}
```

- **Dòng 317.** `EXACT * wanted.size() / words.size()`: Tìm "An": tên "An" được 1 điểm, "Nguyễn Văn An" được 1/3. Nhờ vậy tên khớp gọn hơn đứng trước.

### `NameSearch.startOfWords`

Như `sameWords`, nhưng mỗi từ chỉ cần là phần đầu của một từ, và tìm cả trong số. Khớp trọn từ vẫn đứng trước.

*Ai gọi: [`NameSearch.typed`](#namesearchtyped).*

```java 327
private static double startOfWords(Collection<Object> values, String typed) {
    double best = sameWords(values, typed);
    if (best > 0) {
        return best;
    }
    Set<String> wanted = WordTokenizer.of(typed);
    for (Object value : values) {
        if (!(value instanceof String || value instanceof Number)) {
            continue;
        }
        Set<String> words = WordTokenizer.of(value);
        if (wanted.stream().allMatch(start -> words.stream().anyMatch(word -> word.startsWith(start)))) {
            best = Math.max(best, EXACT / 2 * wanted.size() / Math.max(wanted.size(), words.size()));
        }
    }
    return best;
}
```

- **Dòng 338.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 339.** `EXACT / 2 * wanted.size()`: Khớp một nửa từ thì luôn dưới khớp trọn từ.

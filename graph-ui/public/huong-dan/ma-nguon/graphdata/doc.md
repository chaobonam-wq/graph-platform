# Đọc

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AdjacencyReader.java`](#adjacencyreaderjava) | Lớp | Đọc các cạnh quanh một đỉnh. |
| [`CursorPagination.java`](#cursorpaginationjava) | Lớp | Đọc một danh sách đỉnh lớn thành nhiều phần, mỗi phần một yêu cầu, mà không giữ gì trên máy chủ ở giữa. |
| [`EdgeReader.java`](#edgereaderjava) | Lớp | Đọc cạnh: theo ID, hoặc tìm theo loại và điều kiện. |
| [`ElementLoader.java`](#elementloaderjava) | Lớp | Đọc đỉnh, cạnh theo khóa ở bảng chính. |
| [`ElementMatcher.java`](#elementmatcherjava) | Lớp | Đỉnh hoặc cạnh có khớp điều kiện tìm không. |
| [`ElementVisibility.java`](#elementvisibilityjava) | Lớp | Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì. |
| [`LabelReader.java`](#labelreaderjava) | Lớp | Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm. |
| [`ReadContext.java`](#readcontextjava) | Record | Những gì mọi phần của một lần đọc dùng chung. |
| [`ShownProperties.java`](#shownpropertiesjava) | Lớp | Thuộc tính của một đỉnh hoặc cạnh, trừ những thuộc tính bị giấu. |
| [`VertexReader.java`](#vertexreaderjava) | Lớp | Đọc đỉnh: theo ID, hoặc tìm theo loại và điều kiện. |

## `AdjacencyReader.java`

*Lớp, 92 dòng, `graphdata/read/AdjacencyReader.java`.*

Đọc các cạnh quanh một đỉnh. Chúng nằm liền nhau trong kho nên chỉ là đọc một đoạn khóa, không phải tìm.

Đọc các cạnh quanh một đỉnh. Nhìn thì đơn giản, nhưng tốc độ của cả hệ thống nằm ở đây.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ResultPart`](hop-dong.md#resultpartjava), [`IndexLookup`](chi-muc.md#indexlookupjava), [`IndexPlan.Range`](chi-muc.md#indexplanjava), [`Direction`](kieu.md#directionjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 20
public final class AdjacencyReader {
    private final ReadContext context;

    public AdjacencyReader(ReadContext context) {
        this.context = context;
    }
```

- **Dòng 21.** `context`: [`ReadContext`](#readcontextjava). Những gì mọi phần của một lần đọc dùng chung. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 24.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AdjacencyReader.edges`

- `labels`: trống là mọi loại

*Ai gọi: [`ReadSession.edges`](phien.md#readsessionedges).*

```java 28
public Stream<Edge> edges(Object vertex, Direction direction, List<EdgeLabel> labels) {
    return switch (direction) {
        case OUT -> edges(vertex, false, labels);
        case IN -> edges(vertex, true, labels);
        case BOTH -> Stream.concat(edges(vertex, false, labels), edges(vertex, true, labels));
    };
}
```

- **Dòng 29.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 30.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 32.** `case BOTH -> Stream.concat(`: Đọc hết chiều ra rồi tới chiều vào. Cạnh nối một đỉnh với chính nó vì vậy xuất hiện hai lần. `concat` của `Stream`: nối hai dòng phần tử.

### `AdjacencyReader.edges (2)`

*Ai gọi: [`AdjacencyReader.edges`](#adjacencyreaderedges).*

```java 36
private Stream<Edge> edges(Object vertex, boolean incoming, List<EdgeLabel> labels) {
    return edges(
            prefixes(vertex, context.full(), labels).map(prefix -> new Range(prefix, StoreReader.after(prefix))),
            incoming);
}
```

- **Dòng 38.** `new Range(prefix, StoreReader.after(prefix))`: Từ khóa này tới ngay trước khóa đầu tiên không còn bắt đầu bằng nó. `map` của `Stream`: đổi từng phần tử thành thứ khác.

### `AdjacencyReader.parts`

Chia việc đọc thành nhiều khúc.

Dùng cho đỉnh có rất nhiều cạnh (ngân hàng gọi là "tài khoản trung chuyển"). Một luồng đọc mười triệu cạnh thì lâu, tám luồng mỗi luồng một khúc thì nhanh.

- `after`: chỉ lấy những cạnh đứng sau cạnh này, là một cạnh của chính đỉnh này theo chiều này; null là lấy hết

*Ai gọi: [`ReadSession.edgeParts`](phien.md#readsessionedgeparts).*

```java 47
public List<ResultPart<Edge>> parts(
        Object vertex, boolean incoming, List<EdgeLabel> labels, EdgeId after, int most) {
    byte[] key = after == null ? null : keyOf(after, incoming);
    return prefixes(vertex, context.full(), labels)
            .dropWhile(prefix -> key != null && !starts(key, prefix))
            .map(prefix ->
                    new Range(key != null && starts(key, prefix) ? behind(key) : prefix, StoreReader.after(prefix)))
            .flatMap(
                    range -> IndexLookup.cut(context.rows(), incoming ? Table.IN : Table.OUT, range, most).stream())
            .map(range -> part(range, incoming))
            .toList();
}
```

- **Dòng 49.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 51.** `.dropWhile(prefix -> key != null && !starts(key, prefix))`: Bỏ qua những loại cạnh đứng trước chỗ đọc tiếp.
- **Dòng 53.** `behind(key)`: Đứng ngay sau khóa này, để không đọc lại chính nó.
- **Dòng 54.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 55.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`IndexLookup.cut`](chi-muc.md#indexlookupcut): Cắt một đoạn khóa.
- **Dòng 57.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `AdjacencyReader.part`

*Ai gọi: [`AdjacencyReader.parts`](#adjacencyreaderparts).*

```java 60
private ResultPart<Edge> part(Range range, boolean incoming) {
    return each -> edges(Stream.of(range), incoming).peek(edge -> each.run());
}
```

- **Dòng 61.** `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.

### `AdjacencyReader.keyOf`

*Ai gọi: [`AdjacencyReader.parts`](#adjacencyreaderparts).*

```java 64
private static byte[] keyOf(EdgeId edge, boolean incoming) {
    return incoming ? ElementCodec.inKey(edge) : ElementCodec.outKey(edge);
}
```

### `AdjacencyReader.starts`

*Ai gọi: [`AdjacencyReader.parts`](#adjacencyreaderparts).*

```java 68
private static boolean starts(byte[] key, byte[] prefix) {
    return key.length >= prefix.length && Arrays.equals(key, 0, prefix.length, prefix, 0, prefix.length);
}
```

- **Dòng 69.** `equals` của `Arrays`: so hai mảng theo từng phần tử.

### `AdjacencyReader.behind`

Khóa đứng ngay sau khóa này.

*Ai gọi: [`AdjacencyReader.parts`](#adjacencyreaderparts).*

```java 73
private static byte[] behind(byte[] key) {
    return Arrays.copyOf(key, key.length + 1);
}
```

- **Dòng 74.** `Arrays.copyOf(key, key.length + 1)`: Chép dài thêm một byte, byte thêm là 0. Không khóa nào chen được giữa một khóa và chính nó cộng byte 0. `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `AdjacencyReader.edges (3)`

*Ai gọi: [`AdjacencyReader.edges`](#adjacencyreaderedges-2), [`AdjacencyReader.part`](#adjacencyreaderpart).*

```java 77
private Stream<Edge> edges(Stream<Range> ranges, boolean incoming) {
    Schema full = context.full();
    Table table = incoming ? Table.IN : Table.OUT;
    return RowScanner.chain(ranges, range -> RowScanner.scan(context.rows(), table, range.from(), range.to()))
            .map(entry -> ElementCodec.edge(full, entry.key(), entry.value(), incoming))
            .filter(context.visibility()::visible)
            .map(stored -> (Edge) context.visibility().show(stored));
}
```

- **Dòng 80.** [`RowScanner.chain`](ma-hoa.md#rowscannerchain): Như `Stream.flatMap`, nhưng lấy từng phần tử một.
- **Dòng 81.** [`ElementCodec.edge`](ma-hoa.md#elementcodecedge): Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`.
- **Dòng 82.** `.filter(context.visibility()::visible)`: Mọi cạnh đọc lên đều qua cửa quyền trước khi ra ngoài. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 83.** [`ElementVisibility.show`](#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.

### `AdjacencyReader.prefixes`

Phần đầu khóa của các cạnh cần đọc, mỗi loại một phần.

*Ai gọi: [`AdjacencyReader.edges`](#adjacencyreaderedges-2), [`AdjacencyReader.parts`](#adjacencyreaderparts).*

```java 87
static Stream<byte[]> prefixes(Object vertex, Schema full, List<EdgeLabel> labels) {
    return labels.isEmpty()
            ? Stream.of(ElementCodec.edgesOf(vertex, full, null))
            : labels.stream().map(label -> ElementCodec.edgesOf(vertex, full, label));
}
```

- **Dòng 89.** [`ElementCodec.edgesOf`](ma-hoa.md#elementcodecedgesof): Phần đầu khóa của mọi cạnh gắn với một đỉnh.

## `CursorPagination.java`

*Lớp, 140 dòng, `graphdata/read/CursorPagination.java`.*

Đọc một danh sách đỉnh lớn thành nhiều phần, mỗi phần một yêu cầu, mà không giữ gì trên máy chủ ở giữa. Chỗ đọc tiếp chính là khóa của dòng cuối cùng đã đọc. Thứ được thêm hay xóa giữa hai lần đọc có thể có hoặc không có trong kết quả, những thứ còn lại có đúng một lần.

Phân trang bằng "đọc tiếp từ đây" thay vì "trang số 500". Tên: *cursor pagination* hay *keyset pagination*.

Vì sao không dùng số trang? Trang 500 mỗi trang 100 dòng nghĩa là đọc rồi bỏ 49.900 dòng. Đọc tiếp từ khóa cuối thì trang nào cũng nhanh như nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`IndexPlan`](chi-muc.md#indexplanjava), [`IndexPlanner`](chi-muc.md#indexplannerjava), [`Condition`](kieu.md#conditionjava), [`Element`](kieu.md#elementjava), [`ResultSlice`](kieu.md#resultslicejava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`RowScanner.Entry`](ma-hoa.md#rowscannerjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 29
public final class CursorPagination {
```

- **Dòng 61.** `context`: [`ReadContext`](#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.

### `CursorPagination.Source`

Một đoạn khóa cần đọc, và cách tìm ra đỉnh từ một dòng của nó; null là dòng này không khớp.

```java 31
private record Source(Table table, byte[] from, byte[] to, Function<Entry, StoredElement> read) {
```

- **Dòng 31.** `Function<Entry, StoredElement> read`: Một đoạn cần đọc. Tìm trên ba loại là ba đoạn nối nhau. `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `CursorPagination.Source.has`

*Ai gọi: [`CursorPagination.Position.parse`](#cursorpaginationpositionparse).*

```java 32
boolean has(byte[] key) {
    return Arrays.compareUnsigned(key, from) >= 0 && (to == null || Arrays.compareUnsigned(key, to) < 0);
}
```

- **Dòng 33.** `compareUnsigned` của `Arrays`: so hai mảng byte theo thứ tự từ điển, coi byte là số không âm.

### `CursorPagination.Position`

Dòng cuối cùng đã đọc: nằm ở đoạn thứ mấy và có khóa gì.

```java 38
private record Position(int source, byte[] key) {
```

- **Dòng 38.** `byte[] key`: Đang ở đoạn thứ mấy, đã đọc tới khóa nào.

### `CursorPagination.Position.parse`

*Ai gọi: [`CursorPagination.read`](#cursorpaginationread).*

```java 39
static Position parse(String text, List<Source> sources) {
    try {
        int dot = text.indexOf('.');
        Position position = new Position(
                Integer.parseInt(text.substring(0, dot)),
                Base64.getUrlDecoder().decode(text.substring(dot + 1)));
        // Khóa nằm ngoài đoạn nghĩa là câu hỏi đã khác, hoặc chỉ mục vừa thay đổi.
        if (sources.get(position.source()).has(position.key())) {
            return position;
        }
    } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
        // Báo lỗi chung ở dưới.
    }
    throw bad("Chỗ đọc tiếp '%s' không còn đúng, hãy đọc lại từ đầu", text);
}
```

- **Dòng 44.** `Base64.getUrlDecoder()`: Khóa là byte bất kỳ. Base64 kiểu URL đổi thành chữ an toàn để đặt lên đường dẫn.
- **Dòng 46.** `if (sources.get(position.source()).has(position.key())) {`: Chữ này do bên ngoài gửi lên nên **không được tin**. Khóa nằm ngoài đoạn thì từ chối, nếu không người ta tự bịa khóa để đọc chỗ khác.
- **Dòng 49.** Bắt hai loại lỗi một lúc. Chữ sai kiểu nào cũng ra cùng một câu báo. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `CursorPagination.Position.toString`

*Ai gọi: thư viện, qua `Record.toString`.*

```java 55
@Override
public String toString() {
    return source + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(key);
}
```

- **Dòng 55.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `CursorPagination.all`

Mọi đỉnh.

*Ai gọi: [`VertexReader.search`](#vertexreadersearch-2).*

```java 71
ResultSlice<Element> all(String after, long limit) {
    return read(
            List.of(new Source(
                    Table.VERTEX,
                    new byte[0],
                    null,
                    entry -> ElementCodec.vertex(context.full(), entry.key(), entry.value()))),
            after,
            limit);
}
```

- **Dòng 73.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 75.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 77.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.

### `CursorPagination.search`

Những đỉnh thuộc các loại này và khớp điều kiện. Thứ tự các loại phải như nhau ở mọi lần đọc.

*Ai gọi: [`VertexReader.search`](#vertexreadersearch-2).*

```java 83
ResultSlice<Element> search(List<VertexLabel> labels, List<Condition> conditions, String after, long limit) {
    return read(labels.stream().flatMap(label -> sources(label, conditions)).toList(), after, limit);
}
```

### `CursorPagination.olap`

Những đỉnh khớp điều kiện, tìm từ một thuộc tính OLAP.

*Ai gọi: [`VertexReader.search`](#vertexreadersearch-2).*

```java 88
ResultSlice<Element> olap(IndexPlan plan, Predicate<StoredElement> fits, String after, long limit) {
    return read(
            plan.ranges().stream()
                    .map(range -> new Source(plan.table(), range.from(), range.to(), entry -> {
                        StoredElement found = context.loader().at(false, plan.owner(entry.key(), entry.value()));
                        return fits.test(found) ? found : null;
                    }))
                    .toList(),
            after,
            limit);
}
```

- **Dòng 91.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 92.** [`IndexPlan.owner`](chi-muc.md#indexplanowner): Khóa ở bảng chính, từ một dòng đọc được.

### `CursorPagination.sources`

*Ai gọi: [`CursorPagination.search`](#cursorpaginationsearch).*

```java 100
private Stream<Source> sources(VertexLabel label, List<Condition> conditions) {
    List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
    if (typed == null) {
        return Stream.empty();
    }
    IndexPlan plan = IndexPlanner.plan(label, typed);
    return plan.ranges().stream()
            .map(range -> new Source(plan.table(), range.from(), range.to(), entry -> {
                StoredElement found = context.loader().at(false, plan.owner(entry.key(), entry.value()));
                return ElementMatcher.matches(found, label, typed) ? found : null;
            }));
}
```

- **Dòng 101.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. [`ElementMatcher.typed`](#elementmatchertyped): Điều kiện với giá trị đúng kiểu của loại này.
- **Dòng 105.** [`IndexPlanner.plan`](chi-muc.md#indexplannerplan): Chọn chỉ mục giúp được nhiều điều kiện nhất.
- **Dòng 109.** [`ElementMatcher.matches`](#elementmatchermatches-2): Chỉ mục có thể dẫn tới thứ đã đổi hoặc chỉ giống phần đầu, nên thứ tìm được luôn phải kiểm lại.

### `CursorPagination.read`

*Ai gọi: [`CursorPagination.all`](#cursorpaginationall), [`CursorPagination.search`](#cursorpaginationsearch), [`CursorPagination.olap`](#cursorpaginationolap).*

```java 113
private ResultSlice<Element> read(List<Source> sources, String after, long limit) {
    Position start = after == null || after.isEmpty() ? new Position(0, null) : Position.parse(after, sources);
    List<Element> items = new ArrayList<>();
    Position last = null;
    for (int i = start.source(); i < sources.size(); i++) {
        Source source = sources.get(i);
        // Khóa đứng ngay sau khóa cuối cùng là chính nó thêm một byte 0.
        byte[] from = i == start.source() && start.key() != null
                ? Arrays.copyOf(start.key(), start.key().length + 1)
                : source.from();
        try (Stream<Entry> rows = RowScanner.scan(context.rows(), source.table(), from, source.to())) {
            for (Entry row : (Iterable<Entry>) rows::iterator) {
                each.run();
                StoredElement found = source.read().apply(row);
                if (!context.visibility().visible(found)) {
                    continue;
                }
                if (items.size() == limit) {
                    return new ResultSlice<>(items, String.valueOf(last));
                }
                items.add(context.visibility().show(found));
                last = new Position(i, row.key());
            }
        }
    }
    return new ResultSlice<>(items, null);
}
```

- **Dòng 123.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 124.** `for (Entry row : (Iterable<Entry>) rows::iterator)`: Mẹo để dùng `for` với `Stream`: `Iterable` là giao diện một hàm nên `rows::iterator` vừa khít. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 127.** [`ElementVisibility.visible`](#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.
- **Dòng 128.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 130.** `if (items.size() == limit) {`: Đủ rồi mà vẫn gặp thêm một cái khớp thì mới chắc là còn trang sau. Nhờ vậy không bao giờ có trang cuối trống.
- **Dòng 133.** [`ElementVisibility.show`](#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.

### `CursorPagination.context`

```java 61
private final ReadContext context;
```

### `CursorPagination.each`

```java 62
private final Runnable each;
```

### `CursorPagination.CursorPagination`

```java 65
public CursorPagination(ReadContext context, Runnable each) {
    this.context = context;
    this.each = each;
}
```

## `EdgeReader.java`

*Lớp, 78 dòng, `graphdata/read/EdgeReader.java`.*

Đọc cạnh: theo ID, hoặc tìm theo loại và điều kiện. Cạnh quanh một đỉnh thì ở `AdjacencyReader`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ResultPart`](hop-dong.md#resultpartjava), [`IndexLookup`](chi-muc.md#indexlookupjava), [`IndexPlan.Range`](chi-muc.md#indexplanjava), [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Search`](kieu.md#searchjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 19
public final class EdgeReader {
    private static final Range WHOLE = new Range(new byte[0], null);

    private final ReadContext context;
    private final LabelReader labels;

    public EdgeReader(ReadContext context, LabelReader labels) {
        this.context = context;
        this.labels = labels;
    }
```

- **Dòng 20.** Từ khóa rỗng (nhỏ nhất có thể) tới null (không chặn). Tức cả bảng. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 22.** `context`: [`ReadContext`](#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.
- **Dòng 23.** `labels`: [`LabelReader`](#labelreaderjava). Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm.

### `EdgeReader.find`

Null là không có, hoặc không được xem.

*Ai gọi: [`ReadSession.edge`](phien.md#readsessionedge).*

```java 31
public Edge find(EdgeId id) {
    StoredElement stored = context.loader().edge(ElementCodec.outKey(id));
    return stored == null ? null : (Edge) context.visibility().show(stored);
}
```

- **Dòng 33.** [`ElementVisibility.show`](#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.

### `EdgeReader.search`

*Ai gọi: [`ReadSession.edges`](phien.md#readsessionedges-3).*

```java 36
public Stream<Edge> search(Search search, Runnable each) {
    if (search.labels().isEmpty() && search.conditions().isEmpty()) {
        return all(WHOLE, each);
    }
    return RowScanner.chain(labels(search), label -> labels.find(label, search.conditions(), each))
            .map(Edge.class::cast);
}
```

- **Dòng 38.** [`EdgeReader.all`](#edgereaderall): Mọi cạnh trong một đoạn khóa.
- **Dòng 40.** [`RowScanner.chain`](ma-hoa.md#rowscannerchain): Như `Stream.flatMap`, nhưng lấy từng phần tử một. [`EdgeReader.labels`](#edgereaderlabels): Những loại cạnh cần tìm.
- **Dòng 41.** `cast` của `Class`: coi đối tượng là kiểu này.

### `EdgeReader.parts`

Chia việc của `search` thành nhiều khúc.

*Ai gọi: [`ReadSession.edgeParts`](phien.md#readsessionedgeparts-2).*

```java 45
public List<ResultPart<Edge>> parts(Search search, int most) {
    if (search.labels().isEmpty() && search.conditions().isEmpty()) {
        return IndexLookup.cut(context.rows(), Table.OUT, WHOLE, most).stream()
                .<ResultPart<Edge>>map(range -> each -> all(range, each))
                .toList();
    }
    return labels(search)
            .flatMap(label -> labels.parts(label, search.conditions(), most))
            .<ResultPart<Edge>>map(
                    resultPart -> each -> resultPart.open(each).map(Edge.class::cast))
            .toList();
}
```

- **Dòng 47.** `IndexLookup.cut(context.rows(), Table.OUT, WHOLE, most)`: Chỉ đọc `OUT`. Bảng `IN` là bản lật của nó, đọc cả hai thì mỗi cạnh ra hai lần.
- **Dòng 52.** [`LabelReader.parts`](#labelreaderparts): Chia việc của `find` thành nhiều khúc.

### `EdgeReader.all`

Mọi cạnh trong một đoạn khóa.

*Ai gọi: [`EdgeReader.search`](#edgereadersearch), [`EdgeReader.parts`](#edgereaderparts).*

```java 59
private Stream<Edge> all(Range range, Runnable each) {
    return RowScanner.scan(context.rows(), Table.OUT, range.from(), range.to())
            .peek(entry -> each.run())
            .map(entry -> ElementCodec.edge(context.full(), entry.key(), entry.value(), false))
            .filter(context.visibility()::visible)
            .map(stored -> (Edge) context.visibility().show(stored));
}
```

- **Dòng 62.** [`ElementCodec.edge`](ma-hoa.md#elementcodecedge): Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`.
- **Dòng 63.** [`ElementVisibility.visible`](#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.

### `EdgeReader.labels`

Những loại cạnh cần tìm. Hỏi loại cha là hỏi mọi loại con.

*Ai gọi: [`EdgeReader.search`](#edgereadersearch), [`EdgeReader.parts`](#edgereaderparts).*

```java 68
private Stream<EdgeLabel> labels(Search search) {
    Schema schema = context.schema();
    Stream<EdgeLabel> labels = search.labels().isEmpty()
            ? schema.edgeLabels().stream()
            : search.labels().stream()
                    .map(schema::edgeLabel)
                    .flatMap(label -> schema.family(label).stream())
                    .distinct();
    return labels.filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT);
}
```

- **Dòng 71.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 74.** `schema.family(label).stream()`: Hỏi loại cha thì thành danh sách loại con. Loại cha tự nó không có cạnh nào.
- **Dòng 75.** `distinct` của `Stream`: bỏ phần tử trùng.

## `ElementLoader.java`

*Lớp, 58 dòng, `graphdata/read/ElementLoader.java`.*

Đọc đỉnh, cạnh theo khóa ở bảng chính. Thứ không còn hoặc không được xem thì là null.

**Mượn từ thư viện**

- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ElementCodec`](ma-hoa.md#elementcodecjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Schema`](../schema/kieu.md#schemajava), [`KeyRangeScan`](../store/kho.md#keyrangescanjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 12
public final class ElementLoader {
    private final StoreReader rows;
    private final Schema full;
    private final ElementVisibility visibility;

    ElementLoader(StoreReader rows, Schema full, ElementVisibility visibility) {
        this.rows = rows;
        this.full = full;
        this.visibility = visibility;
    }
```

- **Dòng 13.** `rows`: [`StoreReader`](../store/kho.md#storereaderjava). Đọc các bảng của một đồ thị.
- **Dòng 14.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 15.** `visibility`: [`ElementVisibility`](#elementvisibilityjava). Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì.

### `ElementLoader.at`

*Ai gọi: [`CursorPagination.olap`](#cursorpaginationolap), [`CursorPagination.sources`](#cursorpaginationsources), [`ElementLoader.inOrder`](#elementloaderinorder), [`LabelReader.candidates`](#labelreadercandidates-2).*

```java 23
StoredElement at(boolean edge, byte[] key) {
    return edge ? edge(key) : vertex(key);
}
```

### `ElementLoader.vertex`

*Ai gọi: [`ElementLoader.at`](#elementloaderat), [`LabelReader.candidates`](#labelreadercandidates), [`VertexReader.find`](#vertexreaderfind), [`VertexReader.olap`](#vertexreaderolap).*

```java 27
StoredElement vertex(byte[] key) {
    return vertex(key, rows.get(Table.VERTEX, key));
}
```

- **Dòng 28.** [`StoreReader.get`](../store/kho.md#storereaderget): Giá trị của khóa, hoặc null nếu không có.

### `ElementLoader.edge`

*Ai gọi: [`EdgeReader.find`](#edgereaderfind), [`ElementLoader.at`](#elementloaderat).*

```java 31
StoredElement edge(byte[] key) {
    return edge(key, rows.get(Table.OUT, key));
}
```

### `ElementLoader.inOrder`

Đọc nội dung của các khóa lấy từ bảng LABEL. Bảng này xếp cùng thứ tự với bảng chính, nên cho hai con trỏ đi song song thì nhanh hơn là tìm từng khóa. Đang ở trong giao dịch ghi thì không làm vậy được, vì RocksDB không cho sửa đúng dòng mà con trỏ đang đứng.

Tìm lẻ từng khóa thì mỗi lần phải đi từ gốc của cây file. Hai bảng xếp cùng thứ tự, nên cho hai con trỏ cùng tiến là rẻ hơn nhiều. Tên kỹ thuật: *merge join*.

*Ai gọi: [`LabelReader.candidates`](#labelreadercandidates-2), [`LabelReader.slice`](#labelreaderslice).*

```java 40
Stream<StoredElement> inOrder(boolean edge, Stream<byte[]> keys) {
    if (!rows.frozen()) {
        return keys.map(key -> at(edge, key));
    }
    KeyRangeScan main = rows.scan(edge ? Table.OUT : Table.VERTEX, new byte[0], null);
    return keys.map(key -> edge ? edge(key, main.find(key)) : vertex(key, main.find(key)))
            .onClose(main::close);
}
```

- **Dòng 41.** `if (!rows.frozen())`: `frozen` là "đang đọc trên ảnh chụp". Trong giao dịch ghi thì dùng cách tìm từng khóa.
- **Dòng 44.** [`StoreReader.scan`](../store/kho.md#storereaderscan): Mọi khóa từ `from` đến ngay trước `to`.
- **Dòng 45.** `main.find(key)`: Nhảy tới đúng khóa này nếu có, trả về nội dung, không có thì null.

### `ElementLoader.vertex (2)`

*Ai gọi: [`ElementLoader.vertex`](#elementloadervertex), [`ElementLoader.inOrder`](#elementloaderinorder).*

```java 49
private StoredElement vertex(byte[] key, byte[] content) {
    StoredElement stored = content == null ? null : ElementCodec.vertex(full, key, content);
    return visibility.visible(stored) ? stored : null;
}
```

- **Dòng 50.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.
- **Dòng 51.** [`ElementVisibility.visible`](#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.

### `ElementLoader.edge (2)`

*Ai gọi: [`ElementLoader.edge`](#elementloaderedge), [`ElementLoader.inOrder`](#elementloaderinorder).*

```java 54
private StoredElement edge(byte[] key, byte[] content) {
    StoredElement stored = content == null ? null : ElementCodec.edge(full, key, content, false);
    return visibility.visible(stored) ? stored : null;
}
```

- **Dòng 55.** [`ElementCodec.edge`](ma-hoa.md#elementcodecedge): Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`.

## `ElementMatcher.java`

*Lớp, 62 dòng, `graphdata/read/ElementMatcher.java`.*

Đỉnh hoặc cạnh có khớp điều kiện tìm không.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`Condition`](kieu.md#conditionjava), [`Edge`](kieu.md#edgejava), [`Element`](kieu.md#elementjava), [`OlapProperties`](chi-muc.md#olappropertiesjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 15
public final class ElementMatcher {
    private final Schema full;
    private final Schema schema;

    ElementMatcher(Schema full, Schema schema) {
        this.full = full;
        this.schema = schema;
    }
```

- **Dòng 16.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `ElementMatcher.matches`

Thuộc tính được hỏi có thể là của loại, hoặc là thuộc tính OLAP.

*Ai gọi: [`VertexReader.fits`](#vertexreaderfits), [`ReadSession.matches`](phien.md#readsessionmatches).*

```java 25
public boolean matches(Element element, List<Condition> conditions) {
    Label label = element instanceof Edge ? schema.edgeLabel(element.label()) : schema.vertexLabel(element.label());
    return conditions.stream()
            .allMatch(condition -> label.property(condition.property())
                    .or(() -> olap(condition.property()))
                    .map(property -> condition.typed(property).matches(element))
                    .orElse(false));
}
```

- **Dòng 26.** [`Element.label`](kieu.md#elementjava): Tên loại.
- **Dòng 28.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 29.** `or` của `Optional`: không có thì thử cách khác.
- **Dòng 30.** `.map(property -> condition.typed(property).matches(element))`: Loại không có thuộc tính được hỏi thì không khớp, chứ không báo lỗi. Tìm "tuổi > 30" trên mọi loại thì loại không có tuổi chỉ đơn giản là không ra gì. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `ElementMatcher.olap`

*Ai gọi: [`ElementMatcher.matches`](#elementmatchermatches).*

```java 34
private Optional<Property> olap(String name) {
    return full.olap().stream()
            .filter(key -> key.name().equals(name))
            .findFirst()
            .map(OlapProperties::property);
}
```

- **Dòng 35.** [`Schema.olap`](../schema/kieu.md#schemaolap): Những thuộc tính không thuộc loại đỉnh nào mà do chương trình tính toán ghi vào.
- **Dòng 37.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `ElementMatcher.typed`

Điều kiện với giá trị đúng kiểu của loại này. Rỗng là loại này không có thuộc tính được hỏi, nên chắc chắn không có kết quả.

*Ai gọi: [`CursorPagination.sources`](#cursorpaginationsources), [`LabelReader.find`](#labelreaderfind), [`LabelReader.parts`](#labelreaderparts), [`LabelReader.estimate`](#labelreaderestimate).*

```java 45
static Optional<List<Condition>> typed(Label label, List<Condition> conditions) {
    if (conditions.stream()
            .anyMatch(condition -> label.property(condition.property()).isEmpty())) {
        return Optional.empty();
    }
    return Optional.of(conditions.stream()
            .map(condition ->
                    condition.typed(label.property(condition.property()).orElseThrow()))
            .toList());
}
```

- **Dòng 47.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `isEmpty` của `Optional`: có phải là không có giá trị không.
- **Dòng 48.** `return Optional.empty();`: Rỗng nghĩa là "chắc chắn không có kết quả", nên bên gọi khỏi đọc đĩa. `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 50.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 52.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `ElementMatcher.matches (2)`

Chỉ mục có thể dẫn tới thứ đã đổi hoặc chỉ giống phần đầu, nên thứ tìm được luôn phải kiểm lại.

Kiểm lại lần cuối. Mọi con đường tìm kiếm đều đi qua hàm này.

*Ai gọi: [`CursorPagination.sources`](#cursorpaginationsources), [`LabelReader.find`](#labelreaderfind), [`LabelReader.part`](#labelreaderpart).*

```java 57
static boolean matches(StoredElement found, Label label, List<Condition> typed) {
    return found != null
            && found.label().id() == label.id()
            && typed.stream().allMatch(condition -> condition.matches(found.element()));
}
```

- **Dòng 59.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.

## `ElementVisibility.java`

*Lớp, 81 dòng, `graphdata/read/ElementVisibility.java`.*

Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì.

Lớp quyết định ai thấy gì. **Lỗi ở đây là lộ dữ liệu**, nên sửa xong phải chạy lại bài kiểm thử về quyền.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Edge`](kieu.md#edgejava), [`Element`](kieu.md#elementjava), [`Vertex`](kieu.md#vertexjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`Status`](../schema/kieu.md#statusjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 18
public final class ElementVisibility {
    /** Mọi thứ hết hạn trước lúc này đều coi như không còn. */
    private final long now = System.currentTimeMillis();

    private final StoreReader rows;
    private final Schema full;
    private final Schema schema;

    ElementVisibility(StoreReader rows, Schema full, Schema schema) {
        this.rows = rows;
        this.full = full;
        this.schema = schema;
    }
```

- **Dòng 20.** `private final long now = System.currentTimeMillis();`: Lấy giờ **một lần** cho cả lần đọc. Hỏi lại đồng hồ mỗi đỉnh thì đầu câu thấy đỉnh còn, cuối câu lại thấy nó mất. `currentTimeMillis` của `System`: giờ hiện tại, tính bằng phần nghìn giây.
- **Dòng 22.** `rows`: [`StoreReader`](../store/kho.md#storereaderjava). Đọc các bảng của một đồ thị.
- **Dòng 23.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `ElementVisibility.now`

*Ai gọi: [`EdgeWriter.removeExpired`](ghi.md#edgewriterremoveexpired), [`VertexWriter.removeExpired`](ghi.md#vertexwriterremoveexpired), [`WriteContext.of`](ghi.md#writecontextof).*

```java 32
public long now() {
    return now;
}
```

### `ElementVisibility.visible`

Còn tồn tại, và người này được xem loại của nó.

*Ai gọi: [`AdjacencyReader.edges`](#adjacencyreaderedges-3), [`CursorPagination.read`](#cursorpaginationread), [`EdgeReader.all`](#edgereaderall), [`ElementLoader.vertex`](#elementloadervertex-2), [`ElementLoader.edge`](#elementloaderedge-2), [`VertexReader.all`](#vertexreaderall) và 7 chỗ khác.*

```java 37
public boolean visible(StoredElement stored) {
    return alive(stored) && readable(stored.label());
}
```

- **Dòng 38.** [`ElementVisibility.alive`](#elementvisibilityalive): Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn.

### `ElementVisibility.readable`

*Ai gọi: [`ElementVisibility.visible`](#elementvisibilityvisible), [`EdgeWriter.remove`](ghi.md#edgewriterremove), [`VertexWriter.add`](ghi.md#vertexwriteradd), [`VertexWriter.remove`](ghi.md#vertexwriterremove), [`WritePermissions.remove`](ghi.md#writepermissionsremove).*

```java 41
public boolean readable(Label label) {
    return label instanceof EdgeLabel
            ? schema.edgeLabel(label.id()) != null
            : schema.vertexLabel(label.id()) != null;
}
```

- **Dòng 43.** `schema.edgeLabel(label.id()) != null`: Hỏi theo số hiệu, vì tên có thể đã đổi.

### `ElementVisibility.show`

Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.

*Ai gọi: [`AdjacencyReader.edges`](#adjacencyreaderedges-3), [`CursorPagination.read`](#cursorpaginationread), [`EdgeReader.find`](#edgereaderfind), [`EdgeReader.all`](#edgereaderall), [`LabelReader.find`](#labelreaderfind), [`LabelReader.part`](#labelreaderpart) và 7 chỗ khác.*

```java 48
public Element show(StoredElement stored) {
    if (schema == full) {
        return stored.element();
    }
    Set<String> hidden = schema.hidden(stored.label());
    if (hidden.isEmpty()) {
        return stored.element();
    }
    Map<String, Object> shown = new ShownProperties(stored.element().properties(), hidden);
    return switch (stored.element()) {
        case Vertex vertex -> new Vertex(vertex.id(), vertex.label(), shown);
        case Edge edge -> new Edge(edge.id(), edge.label(), edge.sourceLabel(), edge.targetLabel(), shown);
    };
}
```

- **Dòng 49.** `if (schema == full) {`: So bằng `==` là so "có phải cùng một đối tượng". Người thấy hết thì `only` trả lại chính `full`, và đường nhanh này không phải tạo gì.
- **Dòng 52.** [`Schema.hidden`](../schema/kieu.md#schemahidden): Những thuộc tính của loại này mà người đang xem không được biết.
- **Dòng 56.** `new ShownProperties(stored.element().properties(), hidden)`: Bọc bản gốc và giấu vài tên, không chép.

### `ElementVisibility.alive`

Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn. Không xét quyền.

*Ai gọi: [`ElementVisibility.visible`](#elementvisibilityvisible), [`ElementVisibility.end`](#elementvisibilityend), [`EdgeWriter.remove`](ghi.md#edgewriterremove), [`ElementRowWriter.removeDead`](ghi.md#elementrowwriterremovedead), [`VertexWriter.add`](ghi.md#vertexwriteradd), [`VertexWriter.remove`](ghi.md#vertexwriterremove) và 1 chỗ khác.*

```java 64
public boolean alive(StoredElement stored) {
    if (stored == null || stored.label().status() == Status.DELETING || stored.expired(now)) {
        return false;
    }
    return !(stored.element() instanceof Edge edge)
            || end(edge.source(), edge.sourceLabel()) && end(edge.target(), edge.targetLabel());
}
```

- **Dòng 65.** `stored.label().status() == Status.DELETING`: Bấm xóa loại `giao_dich` có 5 triệu cạnh thì việc dọn mất vài phút, nhưng người dùng thấy chúng biến mất ngay nhờ dòng này.
- **Dòng 68.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 69.** Đỉnh hết hạn thì cạnh nối tới nó cũng coi như không còn, dù dòng của cạnh vẫn nằm trên đĩa.

### `ElementVisibility.end`

*Ai gọi: [`ElementVisibility.alive`](#elementvisibilityalive).*

```java 72
private boolean end(Object id, String label) {
    // Chỉ phải đọc thêm khi loại đỉnh này có thời hạn, vì xóa thường thì cạnh đã mất cùng lúc với đỉnh.
    if (full.vertexLabel(label).ttl() == 0) {
        return true;
    }
    byte[] key = ElementCodec.vertexKey(id);
    byte[] content = rows.get(Table.VERTEX, key);
    return content != null && alive(ElementCodec.vertex(full, key, content));
}
```

- **Dòng 74.** `if (full.vertexLabel(label).ttl() == 0) {`: Đường nhanh. Không có dòng này thì đọc mỗi cạnh phải đọc thêm hai đỉnh.
- **Dòng 78.** [`StoreReader.get`](../store/kho.md#storereaderget): Giá trị của khóa, hoặc null nếu không có.
- **Dòng 79.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.

## `LabelReader.java`

*Lớp, 187 dòng, `graphdata/read/LabelReader.java`.*

Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Hàm truyền như giá trị: `ToLongFunction` (một vào, số nguyên lớn ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ResultPart`](hop-dong.md#resultpartjava), [`IndexLookup`](chi-muc.md#indexlookupjava), [`IndexPlan`](chi-muc.md#indexplanjava), [`IndexPlan.Range`](chi-muc.md#indexplanjava), [`IndexPlanner`](chi-muc.md#indexplannerjava), [`Condition`](kieu.md#conditionjava), [`EdgeId`](kieu.md#edgeidjava), [`Element`](kieu.md#elementjava), [`Ids`](kieu.md#idsjava), [`Operator`](kieu.md#operatorjava), [`SearchEstimate`](kieu.md#searchestimatejava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava), [`KeyRangeScan`](../store/kho.md#keyrangescanjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 34
public final class LabelReader {
    private final ReadContext context;

    public LabelReader(ReadContext context) {
        this.context = context;
    }
```

- **Dòng 35.** `context`: [`ReadContext`](#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.

### `LabelReader.find`

*Ai gọi: [`EdgeReader.search`](#edgereadersearch), [`LabelReader.parts`](#labelreaderparts), [`VertexReader.search`](#vertexreadersearch).*

```java 41
Stream<Element> find(Label label, List<Condition> conditions, Runnable each) {
    return ElementMatcher.typed(label, conditions)
            .map(typed -> candidates(label, typed, each)
                    .filter(stored -> ElementMatcher.matches(stored, label, typed))
                    .map(context.visibility()::show))
            .orElseGet(Stream::empty);
}
```

- **Dòng 42.** `return ElementMatcher.typed(label, conditions)`: `typed` trả về `Optional`. Có thì đi tìm, rỗng thì `Stream::empty`. Không có `if` nào.
- **Dòng 43.** [`LabelReader.candidates`](#labelreadercandidates): Những đỉnh hoặc cạnh có thể khớp, null là không còn hoặc không được xem.
- **Dòng 44.** [`ElementMatcher.matches`](#elementmatchermatches-2): Chỉ mục có thể dẫn tới thứ đã đổi hoặc chỉ giống phần đầu, nên thứ tìm được luôn phải kiểm lại.
- **Dòng 45.** [`ElementVisibility.show`](#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.
- **Dòng 46.** `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính.

### `LabelReader.parts`

Chia việc của `find` thành nhiều khúc.

*Ai gọi: [`EdgeReader.parts`](#edgereaderparts), [`LabelReader.countParts`](#labelreadercountparts), [`VertexReader.parts`](#vertexreaderparts).*

```java 50
Stream<ResultPart<Element>> parts(Label label, List<Condition> conditions, int most) {
    List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
    if (typed == null) {
        return Stream.empty();
    }
    if (label instanceof VertexLabel vertex && primaryId(vertex, typed) != null) {
        return Stream.of(each -> find(label, conditions, each));
    }
    return IndexLookup.parts(context.rows(), IndexPlanner.plan(label, typed), most).stream()
            .map(plan -> part(label, plan, typed));
}
```

- **Dòng 55.** [`LabelReader.primaryId`](#labelreaderprimaryid): Điều kiện nói rõ mọi khóa chính thì tính ra ngay ID, không phải tìm.
- **Dòng 58.** [`IndexLookup.parts`](chi-muc.md#indexlookupparts): Chia một cách tìm thành nhiều khúc theo đúng thứ tự, mỗi đoạn khóa thành nhiều nhất `most` khúc. [`IndexPlanner.plan`](chi-muc.md#indexplannerplan): Chọn chỉ mục giúp được nhiều điều kiện nhất.

### `LabelReader.part`

*Ai gọi: [`LabelReader.parts`](#labelreaderparts).*

```java 62
private ResultPart<Element> part(Label label, IndexPlan plan, List<Condition> conditions) {
    return each -> candidates(label, plan, each)
            .filter(stored -> ElementMatcher.matches(stored, label, conditions))
            .map(context.visibility()::show);
}
```

### `LabelReader.candidates`

Những đỉnh hoặc cạnh có thể khớp, null là không còn hoặc không được xem.

*Ai gọi: [`LabelReader.find`](#labelreaderfind).*

```java 69
private Stream<StoredElement> candidates(Label label, List<Condition> conditions, Runnable each) {
    String id = label instanceof VertexLabel vertex ? primaryId(vertex, conditions) : null;
    if (id != null) {
        return Stream.of(ElementCodec.vertexKey(id)).peek(key -> each.run()).map(context.loader()::vertex);
    }
    return candidates(label, IndexPlanner.plan(label, conditions), each);
}
```

- **Dòng 71.** `if (id != null) {`: Biết đủ khóa chính thì tính ra ID và lấy thẳng. Đây là đường nhanh nhất.

### `LabelReader.candidates (2)`

*Ai gọi: [`LabelReader.part`](#labelreaderpart), [`LabelReader.candidates`](#labelreadercandidates).*

```java 77
private Stream<StoredElement> candidates(Label label, IndexPlan plan, Runnable each) {
    ElementLoader loader = context.loader();
    boolean edge = label instanceof EdgeLabel;
    Stream<byte[]> keys = IndexLookup.owners(context.rows(), plan, each);
    return plan.index() == null ? loader.inOrder(edge, keys) : keys.map(key -> loader.at(edge, key));
}
```

- **Dòng 80.** [`IndexLookup.owners`](chi-muc.md#indexlookupowners): Khóa ở bảng chính của chúng.
- **Dòng 81.** Đọc cả loại thì khóa theo đúng thứ tự bảng chính, dùng hai con trỏ song song. Đi từ chỉ mục thì khóa theo thứ tự của giá trị nên phải tìm từng cái.

### `LabelReader.estimate`

Chỉ hỏi RocksDB "đoạn này chừng bao nhiêu dòng", không đọc. Số này không đúng tuyệt đối, đủ để so hai cách với nhau.

*Ai gọi: [`ReadSession.estimate`](phien.md#readsessionestimate).*

```java 84
public SearchEstimate estimate(Label label, List<Condition> conditions) {
    List<Condition> typed = ElementMatcher.typed(label, conditions).orElse(null);
    if (typed == null) {
        return new SearchEstimate(null, false, 0);
    }
    if (label instanceof VertexLabel vertex && primaryId(vertex, typed) != null) {
        return new SearchEstimate(null, true, 1);
    }
    IndexPlan plan = IndexPlanner.plan(label, typed);
    return new SearchEstimate(
            plan.index(),
            false,
            plan.ranges().stream()
                    .mapToLong(range -> context.rows().estimate(plan.table(), range.from(), range.to()))
                    .sum());
}
```

- **Dòng 97.** `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được. [`StoreReader.estimate`](../store/kho.md#storereaderestimate): Khoảng bao nhiêu khóa nằm từ `from` đến ngay trước `to`.
- **Dòng 98.** `sum` của `LongStream`: cộng tất cả.

### `LabelReader.primaryId`

Điều kiện nói rõ mọi khóa chính thì tính ra ngay ID, không phải tìm. Thiếu khóa nào thì trả về null.

*Ai gọi: [`LabelReader.parts`](#labelreaderparts), [`LabelReader.candidates`](#labelreadercandidates), [`LabelReader.estimate`](#labelreaderestimate).*

```java 102
private static String primaryId(VertexLabel label, List<Condition> conditions) {
    if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
        return null;
    }
    Map<String, Object> known = new HashMap<>();
    conditions.stream().filter(c -> c.operator() == Operator.EQ).forEach(c -> known.put(c.property(), c.value()));
    boolean enough = label.primaryKeys().stream()
            .allMatch(key ->
                    known.containsKey(key) && !known.get(key).toString().isBlank());
    return enough ? Ids.primary(label, known) : null;
}
```

- **Dòng 107.** `conditions.stream().filter(c -> c.operator() == Operator.EQ)`: Chỉ "bằng" mới tính ra ID được. `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 110.** `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 111.** [`Ids.primary`](kieu.md#idsprimary): ID của đỉnh đặt theo khóa chính, ví dụ `1:An`.

### `LabelReader.slice`

Tối đa `limit` đỉnh hoặc cạnh đứng sau `after` và không quá `last`, theo thứ tự ID. Null là không chặn đầu đó.

Dùng khi phải đọc hết một loại trong thời gian dài, ví dụ xuất dữ liệu. Mỗi lần mở một ảnh chụp ngắn thay vì giữ một cái hàng giờ, vì giữ lâu thì RocksDB không dọn được dữ liệu cũ.

*Ai gọi: [`ReadSession.slice`](phien.md#readsessionslice).*

```java 118
public List<Element> slice(Label label, String after, String last, int limit) {
    boolean edge = label instanceof EdgeLabel;
    byte[] prefix = ElementCodec.labelPrefix(edge, label.id());
    byte[] from = after == null ? prefix : behind(prefix, label, after);
    byte[] to = last == null ? StoreReader.after(prefix) : behind(prefix, label, last);
    try (Stream<StoredElement> all = context.loader()
            .inOrder(
                    edge,
                    RowScanner.scan(context.rows(), Table.LABEL, from, to)
                            .map(row -> ElementCodec.keyInLabel(row.key())))) {
        return all.filter(Objects::nonNull)
                .map(context.visibility()::show)
                .limit(limit)
                .toList();
    }
}
```

- **Dòng 120.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.
- **Dòng 121.** [`LabelReader.behind`](#labelreaderbehind): Khóa đứng ngay sau dòng của đỉnh hoặc cạnh này trong bảng LABEL.
- **Dòng 122.** [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.
- **Dòng 127.** [`ElementCodec.keyInLabel`](ma-hoa.md#elementcodeckeyinlabel): Khóa ở bảng chính nằm trong một khóa của LABEL.
- **Dòng 128.** `nonNull` của `Objects`: khác null.
- **Dòng 130.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `LabelReader.behind`

Khóa đứng ngay sau dòng của đỉnh hoặc cạnh này trong bảng LABEL.

*Ai gọi: [`LabelReader.slice`](#labelreaderslice).*

```java 136
private byte[] behind(byte[] prefix, Label label, String id) {
    byte[] key = label instanceof VertexLabel vertex
            ? ElementCodec.vertexKey(Ids.parse(vertex, id))
            : ElementCodec.outKey(EdgeId.parse(id, context.schema()));
    byte[] all = Arrays.copyOf(prefix, prefix.length + key.length + 1);
    System.arraycopy(key, 0, all, prefix.length, key.length);
    return all;
}
```

- **Dòng 138.** [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.
- **Dòng 139.** [`EdgeId.parse`](kieu.md#edgeidparse): Đọc lại chuỗi do `toString` viết ra.
- **Dòng 141.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.

### `LabelReader.countParts`

Đếm hết, chia thành nhiều khúc. Loại có thời hạn thì phải mở từng thứ ra xem còn sống không, loại khác chỉ cần đếm dòng.

*Ai gọi: [`ReadSession.countParts`](phien.md#readsessioncountparts).*

```java 149
public List<ToLongFunction<Runnable>> countParts(Label label, int most) {
    Schema schema = context.schema();
    boolean expires = label.ttl() != 0
            || label instanceof EdgeLabel edge
                    && edge.edgelabelType() != EdgeLabel.Type.PARENT
                    && (schema.vertexLabel(edge.sourceLabel()).ttl() != 0
                            || schema.vertexLabel(edge.targetLabel()).ttl() != 0);
    if (expires) {
        return parts(label, List.of(), most).map(LabelReader::countAlive).toList();
    }
    byte[] prefix = ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id());
    return IndexLookup.cut(context.rows(), Table.LABEL, new Range(prefix, StoreReader.after(prefix)), most).stream()
            .map(this::countRows)
            .toList();
}
```

- **Dòng 151.** `boolean expires = label.ttl() != 0`: Dòng trong bảng `LABEL` có thể là của thứ đã hết hạn mà chưa dọn. Loại có hạn thì phải mở ra xem, loại khác chỉ đếm dòng.
- **Dòng 157.** [`LabelReader.parts`](#labelreaderparts): Chia việc của `find` thành nhiều khúc.
- **Dòng 160.** [`IndexLookup.cut`](chi-muc.md#indexlookupcut): Cắt một đoạn khóa.

### `LabelReader.countAlive`

*Ai gọi: [`LabelReader.countParts`](#labelreadercountparts).*

```java 165
private static ToLongFunction<Runnable> countAlive(ResultPart<Element> part) {
    return each -> part.open(each).mapToLong(found -> 1).sum();
}
```

### `LabelReader.countRows`

*Ai gọi: [`LabelReader.countParts`](#labelreadercountparts).*

```java 169
private ToLongFunction<Runnable> countRows(Range range) {
    return each -> RowScanner.scan(context.rows(), Table.LABEL, range.from(), range.to())
            .peek(row -> each.run())
            .mapToLong(row -> 1)
            .sum();
}
```

### `LabelReader.count`

Đếm dòng, dừng lại khi đủ `limit`.

*Ai gọi: [`ReadSession.count`](phien.md#readsessioncount).*

```java 177
public long count(Label label, long limit) {
    byte[] prefix = ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id());
    try (KeyRangeScan keyRangeScan = context.rows().prefix(Table.LABEL, prefix)) {
        long count = 0;
        while (count < limit && keyRangeScan.next()) {
            count++;
        }
        return count;
    }
}
```

- **Dòng 179.** [`StoreReader.prefix`](../store/kho.md#storereaderprefix): Mọi khóa bắt đầu bằng `prefix`.
- **Dòng 181.** `while (count < limit && keyRangeScan.next()) {`: Thứ tự hai vế quan trọng: đủ rồi thì không đọc thêm dòng nào.

## `ReadContext.java`

*Record, 41 dòng, `graphdata/read/ReadContext.java`.*

Những gì mọi phần của một lần đọc dùng chung.

Hộp đồ nghề của một lần đọc. Gom lại để không phải truyền tám tham số qua từng hàm. Tên mẫu: *Context Object*.

- `full`: toàn bộ schema, chỉ dùng để đọc và ghi byte
- `schema`: phần schema người này được biết. Loại nào không có ở đây thì đỉnh, cạnh của nó cũng không được cho thấy

**Dùng của dự án:** [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`ShownResults`](chi-muc.md#shownresultsjava), [`Schema`](../schema/kieu.md#schemajava), [`StoreReader`](../store/kho.md#storereaderjava).

### Khai báo

```java 15
public record ReadContext(
        StoreReader rows,
        Schema full,
        Schema schema,
        Access access,
        ElementVisibility visibility,
        ElementLoader loader,
        ElementMatcher matcher,
        ShownResults results) {
```

### `ReadContext.of`

- `showResults`: có hiện kết quả tính toán trên đỉnh không. Điểm tính từ cả đồ thị nên chỉ người xem được hết mới thấy

*Ai gọi: [`GraphSessions.reading`](phien.md#graphsessionsreading), [`GraphSessions.writing`](phien.md#graphsessionswriting), [`WriteSession.together`](phien.md#writesessiontogether).*

```java 28
public static ReadContext of(StoreReader rows, Schema full, Access access, boolean showResults) {
    Schema schema = full.only(access);
    ElementVisibility visibility = new ElementVisibility(rows, full, schema);
    return new ReadContext(
            rows,
            full,
            schema,
            access,
            visibility,
            new ElementLoader(rows, full, visibility),
            new ElementMatcher(full, schema),
            ShownResults.of(rows, full, showResults && access.whole(Action.READ)));
}
```

- **Dòng 29.** `Schema schema = full.only(access);`: Cắt schema theo quyền. Mọi việc lọc quyền về sau chỉ là "loại này có trong `schema` không".
- **Dòng 39.** `showResults && access.whole(Action.READ)`: Điểm PageRank tính từ cả đồ thị. Người chỉ xem được một phần mà thấy điểm thì đoán ra được phần bị giấu.

## `ShownProperties.java`

*Lớp, 52 dòng, `graphdata/read/ShownProperties.java`.*

Thuộc tính của một đỉnh hoặc cạnh, trừ những thuộc tính bị giấu. Chỉ đọc tới bản gốc khi có người xem, vì bản gốc cũng được giải mã muộn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `AbstractMap` (khung có sẵn để tự viết một `Map`), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

### Khai báo

```java 13
final class ShownProperties extends AbstractMap<String, Object> {
    private final Map<String, Object> all;
    private final Set<String> hidden;
    private volatile Map<String, Object> shown;

    ShownProperties(Map<String, Object> all, Set<String> hidden) {
        this.all = all;
        this.hidden = hidden;
    }
```

- **Dòng 13.** `extends AbstractMap<String, Object>`: thừa hưởng từ thư viện: khung có sẵn để tự viết một `Map`.
- **Dòng 14.** `all`: bảng tra từ khóa ra giá trị.
- **Dòng 15.** `hidden`: tập hợp không trùng.
- **Dòng 16.** `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `ShownProperties.shown`

*Ai gọi: [`ShownProperties.size`](#shownpropertiessize), [`ShownProperties.entrySet`](#shownpropertiesentryset).*

```java 23
private Map<String, Object> shown() {
    Map<String, Object> ready = shown;
    if (ready != null) {
        return ready;
    }
    Map<String, Object> left = new LinkedHashMap<>(all);
    left.keySet().removeAll(hidden);
    return shown = Collections.unmodifiableMap(left);
}
```

- **Dòng 24.** `Map<String, Object> ready = shown;`: Đọc biến `volatile` một lần vào biến thường rồi dùng. Hai luồng cùng tính thì ra kết quả giống nhau nên không cần khóa.
- **Dòng 30.** `unmodifiableMap` của `Collections`: nhìn được mà không sửa được.

### `ShownProperties.get`

*Ai gọi: [`AnswerService.about`](../ai/tra-loi.md#answerserviceabout), [`AnswerService.byQuery`](../ai/tra-loi.md#answerservicebyquery), [`AnswerService.describe`](../ai/tra-loi.md#answerservicedescribe), [`AnswerService.byNames`](../ai/tra-loi.md#answerservicebynames), [`GraphSearch.called`](../ai/tra-loi.md#graphsearchcalled), [`GraphSearch.part`](../ai/tra-loi.md#graphsearchpart) và 208 chỗ khác. Kiểm thử gọi thẳng: `AnswerTest`, `AskTest`, `ProposalWriterTest`, `McpTest` và 25 lớp khác.*

```java 33
@Override
public Object get(Object name) {
    return hidden.contains(name) ? null : all.get(name);
}
```

- **Dòng 33.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 35.** `return hidden.contains(name) ? null : all.get(name);`: Hỏi thẳng tên bị giấu cũng nhận null, y như không có. Người dùng không biết là nó đang bị giấu.

### `ShownProperties.containsKey`

*Ai gọi: [`GraphText.isEdge`](../ai/tra-loi.md#graphtextisedge), [`GraphText.collect`](../ai/tra-loi.md#graphtextcollect), [`GraphText.value`](../ai/tra-loi.md#graphtextvalue), [`GraphText.end`](../ai/tra-loi.md#graphtextend), [`DocumentService.chunks`](../ai/tai-lieu.md#documentservicechunks), [`DocumentIndex.update`](../ai/tai-lieu.md#documentindexupdate) và 54 chỗ khác. Kiểm thử gọi thẳng: `AnswerTest`, `LocalAlgorithmsTest`, `Fixture`, `OutboxTest` và 3 lớp khác.*

```java 38
@Override
public boolean containsKey(Object name) {
    return !hidden.contains(name) && all.containsKey(name);
}
```

### `ShownProperties.size`

*Ai gọi: [`ProposalMerger.full`](../ai/rut-trich.md#proposalmergerfull), [`ProposalMerger.complete`](../ai/rut-trich.md#proposalmergercomplete), [`CategoryColumn.set`](../algorithm/giong-nhau.md#categorycolumnset), [`CategoryColumn.useful`](../algorithm/giong-nhau.md#categorycolumnuseful), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`AlgorithmOutcome.groups`](../algorithm/may-toan-do-thi.md#algorithmoutcomegroups) và 23 chỗ khác. Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`, `LocalAlgorithmsTest`, `FileImportApiTest`, `RandomPatternTest`.*

```java 43
@Override
public int size() {
    return shown().size();
}
```

### `ShownProperties.entrySet`

*Ai gọi: [`GraphText.value`](../ai/tra-loi.md#graphtextvalue), [`GraphText.properties`](../ai/tra-loi.md#graphtextproperties), [`DocumentIndex.update`](../ai/tai-lieu.md#documentindexupdate), [`ProposalMerger.notes`](../ai/rut-trich.md#proposalmergernotes), [`SuggestedSchemaScript.text`](../ai/rut-trich.md#suggestedschemascripttext), [`GraphTools.values`](../ai/mcp.md#graphtoolsvalues) và 25 chỗ khác. Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`, `AllowTest`, `Browser`, `HdfsSourceTest` và 6 lớp khác.*

```java 48
@Override
public Set<Entry<String, Object>> entrySet() {
    return shown().entrySet();
}
```

- **Dòng 50.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

## `VertexReader.java`

*Lớp, 155 dòng, `graphdata/read/VertexReader.java`.*

Đọc đỉnh: theo ID, hoặc tìm theo loại và điều kiện. Đỉnh trả ra đã kèm kết quả tính toán cần hiện.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ResultPart`](hop-dong.md#resultpartjava), [`IndexLookup`](chi-muc.md#indexlookupjava), [`IndexPlan`](chi-muc.md#indexplanjava), [`IndexPlan.Range`](chi-muc.md#indexplanjava), [`Element`](kieu.md#elementjava), [`Ids`](kieu.md#idsjava), [`ResultSlice`](kieu.md#resultslicejava), [`Search`](kieu.md#searchjava), [`Vertex`](kieu.md#vertexjava), [`OlapProperties`](chi-muc.md#olappropertiesjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 27
public final class VertexReader {
    private static final Range WHOLE = new Range(new byte[0], null);

    private final ReadContext context;
    private final LabelReader labels;

    public VertexReader(ReadContext context, LabelReader labels) {
        this.context = context;
        this.labels = labels;
    }
```

- **Dòng 28.** `WHOLE`: [`IndexPlan.Range`](chi-muc.md#indexplanjava). Các khóa từ `from` đến ngay trước `to`.
- **Dòng 30.** `context`: [`ReadContext`](#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.
- **Dòng 31.** `labels`: [`LabelReader`](#labelreaderjava). Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm.

### `VertexReader.find`

Null là không có, hoặc không được xem.

*Ai gọi: [`ReadSession.vertex`](phien.md#readsessionvertex).*

```java 39
public Vertex find(Object id) {
    StoredElement stored = context.loader().vertex(ElementCodec.vertexKey(id));
    return stored == null ? null : shown(stored);
}
```

- **Dòng 41.** `return stored == null ? null : shown(stored);`: Không phân biệt "không có" với "không được xem". Cố ý.

### `VertexReader.search`

Ba đường: không điều kiện gì thì đọc thẳng cả bảng; có điều kiện về kết quả tính toán thì đi từ đó; còn lại thì đi theo từng loại.

*Ai gọi: [`ReadSession.vertices`](phien.md#readsessionvertices-2).*

```java 44
public Stream<Vertex> search(Search search, Runnable each) {
    if (search.labels().isEmpty() && search.conditions().isEmpty()) {
        return all(WHOLE, each);
    }
    IndexPlan olap = olap(search);
    if (olap != null) {
        return olap(olap, search, each);
    }
    return RowScanner.chain(labels(search), label -> labels.find(label, search.conditions(), each))
            .map(this::shown);
}
```

- **Dòng 46.** [`VertexReader.all`](#vertexreaderall): Mọi đỉnh trong một đoạn khóa.
- **Dòng 48.** [`VertexReader.olap`](#vertexreaderolap-2): Cách tìm khi có điều kiện về thuộc tính OLAP, null là không có.
- **Dòng 52.** [`RowScanner.chain`](ma-hoa.md#rowscannerchain): Như `Stream.flatMap`, nhưng lấy từng phần tử một.

### `VertexReader.parts`

Chia việc của `search` thành nhiều khúc.

Ba đường y hệt [`VertexReader.search`](#vertexreadersearch), chỉ khác là trả về các khúc.

*Ai gọi: [`ReadSession.vertexParts`](phien.md#readsessionvertexparts).*

```java 57
public List<ResultPart<Vertex>> parts(Search search, int most) {
    if (search.labels().isEmpty() && search.conditions().isEmpty()) {
        return IndexLookup.cut(context.rows(), Table.VERTEX, WHOLE, most).stream()
                .<ResultPart<Vertex>>map(range -> each -> all(range, each))
                .toList();
    }
    IndexPlan olap = olap(search);
    if (olap != null) {
        return IndexLookup.parts(context.rows(), olap, most).stream()
                .<ResultPart<Vertex>>map(plan -> each -> olap(plan, search, each))
                .toList();
    }
    return labels(search)
            .flatMap(label -> labels.parts(label, search.conditions(), most))
            .<ResultPart<Vertex>>map(
                    resultPart -> each -> resultPart.open(each).map(this::shown))
            .toList();
}
```

- **Dòng 59.** [`IndexLookup.cut`](chi-muc.md#indexlookupcut): Cắt một đoạn khóa.
- **Dòng 60.** `.<ResultPart<Vertex>>map(range -> each -> all(range, each))`: Lambda trả về lambda. `range -> (each -> …)`: có đoạn rồi thì tạo ra một [`ResultPart`](hop-dong.md#resultpartjava). Phải ghi rõ kiểu `<ResultPart<Vertex>>` vì trình biên dịch không tự đoán được.
- **Dòng 65.** [`IndexLookup.parts`](chi-muc.md#indexlookupparts): Chia một cách tìm thành nhiều khúc theo đúng thứ tự, mỗi đoạn khóa thành nhiều nhất `most` khúc.
- **Dòng 70.** [`LabelReader.parts`](#labelreaderparts): Chia việc của `find` thành nhiều khúc.

### `VertexReader.all`

Mọi đỉnh trong một đoạn khóa.

*Ai gọi: [`VertexReader.search`](#vertexreadersearch), [`VertexReader.parts`](#vertexreaderparts).*

```java 77
private Stream<Vertex> all(Range range, Runnable each) {
    return RowScanner.scan(context.rows(), Table.VERTEX, range.from(), range.to())
            .peek(entry -> each.run())
            .map(entry -> ElementCodec.vertex(context.full(), entry.key(), entry.value()))
            .filter(context.visibility()::visible)
            .map(this::shown);
}
```

- **Dòng 79.** `.peek(entry -> each.run())`: `peek` làm thêm một việc cho mỗi phần tử mà không đổi nó. Đặt **trước** `filter` để đếm cả dòng bị loại.
- **Dòng 80.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.
- **Dòng 81.** [`ElementVisibility.visible`](#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.

### `VertexReader.olap`

*Ai gọi: [`VertexReader.search`](#vertexreadersearch), [`VertexReader.parts`](#vertexreaderparts).*

```java 85
private Stream<Vertex> olap(IndexPlan plan, Search search, Runnable each) {
    return IndexLookup.owners(context.rows(), plan, each)
            .map(context.loader()::vertex)
            .filter(stored -> fits(stored, search))
            .map(this::shown);
}
```

- **Dòng 86.** [`IndexLookup.owners`](chi-muc.md#indexlookupowners): Khóa ở bảng chính của chúng.
- **Dòng 88.** [`VertexReader.fits`](#vertexreaderfits): Đỉnh tìm được qua thuộc tính OLAP có đúng loại và khớp mọi điều kiện không.

### `VertexReader.search (2)`

Như `search`, nhưng đọc từng phần: mỗi yêu cầu một phần, chỗ đọc tiếp do `CursorPagination` ghi lại.

*Ai gọi: [`ReadSession.vertices`](phien.md#readsessionvertices-3).*

```java 95
public ResultSlice<Vertex> search(Search search, String after, long limit, Runnable each) {
    CursorPagination pages = new CursorPagination(context, each);
    IndexPlan olap = olap(search);
    if (olap != null) {
        return shown(pages.olap(olap, stored -> fits(stored, search), after, limit));
    }
    return shown(
            search.labels().isEmpty() && search.conditions().isEmpty()
                    ? pages.all(after, limit)
                    : pages.search(labels(search).toList(), search.conditions(), after, limit));
}
```

- **Dòng 99.** [`CursorPagination.olap`](#cursorpaginationolap): Những đỉnh khớp điều kiện, tìm từ một thuộc tính OLAP.
- **Dòng 103.** [`CursorPagination.all`](#cursorpaginationall): Mọi đỉnh.
- **Dòng 104.** [`CursorPagination.search`](#cursorpaginationsearch): Những đỉnh thuộc các loại này và khớp điều kiện.

### `VertexReader.labels`

*Ai gọi: [`VertexReader.search`](#vertexreadersearch), [`VertexReader.parts`](#vertexreaderparts), [`VertexReader.search`](#vertexreadersearch-2).*

```java 107
private Stream<VertexLabel> labels(Search search) {
    Schema schema = context.schema();
    return search.labels().isEmpty()
            ? schema.vertexLabels().stream()
            : search.labels().stream().distinct().map(schema::vertexLabel);
}
```

- **Dòng 110.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.

### `VertexReader.olap (2)`

Cách tìm khi có điều kiện về thuộc tính OLAP, null là không có. Thuộc tính đó không của riêng loại nào nên phải tìm từ chính nó.

*Ai gọi: [`VertexReader.search`](#vertexreadersearch), [`VertexReader.parts`](#vertexreaderparts), [`VertexReader.search`](#vertexreadersearch-2).*

```java 118
private IndexPlan olap(Search search) {
    return OlapProperties.plan(
            context.full(), search.conditions(), context.results().any());
}
```

- **Dòng 119.** [`OlapProperties.plan`](chi-muc.md#olappropertiesplan): Cách tìm các đỉnh khớp điều kiện khi có điều kiện nhắc tới thuộc tính OLAP.

### `VertexReader.fits`

Đỉnh tìm được qua thuộc tính OLAP có đúng loại và khớp mọi điều kiện không.

*Ai gọi: [`VertexReader.olap`](#vertexreaderolap), [`VertexReader.search`](#vertexreadersearch-2).*

```java 124
private boolean fits(StoredElement stored, Search search) {
    return stored != null
            && (search.labels().isEmpty()
                    || search.labels().contains(stored.label().name()))
            && context.matcher().matches(shown(stored), search.conditions());
}
```

- **Dòng 128.** Phải `shown` trước, vì điều kiện có thể hỏi về `~page-rank`, thứ chỉ có sau khi ghép kết quả.

### `VertexReader.shown`

*Ai gọi: [`VertexReader.find`](#vertexreaderfind), [`VertexReader.all`](#vertexreaderall), [`VertexReader.olap`](#vertexreaderolap), [`VertexReader.fits`](#vertexreaderfits).*

```java 131
private Vertex shown(StoredElement stored) {
    return shown(context.visibility().show(stored));
}
```

- **Dòng 132.** [`ElementVisibility.show`](#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.

### `VertexReader.shown (2)`

*Ai gọi: [`VertexReader.search`](#vertexreadersearch), [`VertexReader.parts`](#vertexreaderparts), [`VertexReader.shown`](#vertexreadershown), [`VertexReader.shown`](#vertexreadershown-3).*

```java 135
private Vertex shown(Element vertex) {
    return context.results().on((Vertex) vertex);
}
```

- **Dòng 136.** [`ShownResults.on`](chi-muc.md#shownresultson): Đỉnh này kèm các kết quả của nó.

### `VertexReader.shown (3)`

*Ai gọi: [`VertexReader.search`](#vertexreadersearch-2).*

```java 139
public ResultSlice<Vertex> shown(ResultSlice<Element> found) {
    return new ResultSlice<>(found.items().stream().map(this::shown).toList(), found.next());
}
```

### `VertexReader.id`

ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID.

Ví dụ loại `nguoi` có khóa chính `ten`, đưa vào `["An"]` thì ra `1:An`.

*Ai gọi: [`ReadSession.vertexId`](phien.md#readsessionvertexid-2), [`VertexWriter.merge`](ghi.md#vertexwritermerge).*

```java 144
public static Object id(VertexLabel label, List<?> keys) {
    if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
        return Ids.parse(label, keys.getFirst());
    }
    Map<String, Object> known = new HashMap<>();
    for (int i = 0; i < keys.size(); i++) {
        String key = label.primaryKeys().get(i);
        known.put(key, Values.parse(label.property(key).orElseThrow(), keys.get(i)));
    }
    return Ids.primary(label, known);
}
```

- **Dòng 146.** [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng. `getFirst` của `List`: phần tử đầu.
- **Dòng 151.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.
- **Dòng 153.** [`Ids.primary`](kieu.md#idsprimary): ID của đỉnh đặt theo khóa chính, ví dụ `1:An`.

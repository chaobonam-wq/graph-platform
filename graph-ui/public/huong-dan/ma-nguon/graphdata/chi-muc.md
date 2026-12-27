# Chỉ mục và ô kết quả thuật toán

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`IndexLookup.java`](#indexlookupjava) | Lớp | Đi theo một `IndexPlan` để ra những đỉnh, cạnh có thể khớp. |
| [`IndexMaintainer.java`](#indexmaintainerjava) | Lớp | Giữ bảng INDEX đi cùng với bảng chính. |
| [`IndexPlan.java`](#indexplanjava) | Record | Cách tìm các đỉnh hoặc cạnh của một loại: đọc những đoạn khóa nào. |
| [`IndexPlanner.java`](#indexplannerjava) | Lớp | Chọn cách tìm: chỉ mục nào, đọc những đoạn khóa nào. |
| [`UniqueConstraintChecker.java`](#uniqueconstraintcheckerjava) | Lớp | Giữ luật của chỉ mục UNIQUE: mỗi giá trị chỉ có một chủ. |
| [`OlapProperties.java`](#olappropertiesjava) | Lớp | Thuộc tính OLAP: do một chương trình tính ở ngoài ghi vào cho đỉnh có sẵn, không thuộc loại đỉnh nào. |
| [`ResultRows.java`](#resultrowsjava) | Lớp | Cách xếp kết quả thuật toán thành dòng trong bảng OLAP. |
| [`ShownResults.java`](#shownresultsjava) | Lớp | Kết quả tính toán cần hiện trên đỉnh như thuộc tính: của thuật toán chạy trong máy chủ, và của chương trình bên ngoài ghi vào. |

## `IndexLookup.java`

*Lớp, 59 dòng, `graphdata/index/IndexLookup.java`.*

Đi theo một `IndexPlan` để ra những đỉnh, cạnh có thể khớp.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`IndexPlan.Range`](#indexplanjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 13
public final class IndexLookup {
    /** Khúc ít dòng hơn thế này thì tự đọc còn nhanh hơn là chia cho luồng khác. */
    private static final int WORTH = 1000;

    private IndexLookup() {}
```

- **Dòng 15.** `private static final int WORTH = 1000;`: Giao việc cho luồng khác cũng tốn thời gian. Đoạn dưới 1000 dòng thì làm luôn cho nhanh. `static final`: hằng số, cả lớp dùng chung một giá trị.

### `IndexLookup.owners`

Khóa ở bảng chính của chúng. `each` được gọi ở mỗi dòng đọc được, để đếm và để dừng giữa chừng.

*Ai gọi: [`LabelReader.candidates`](doc.md#labelreadercandidates-2), [`VertexReader.olap`](doc.md#vertexreaderolap).*

```java 20
public static Stream<byte[]> owners(StoreReader rows, IndexPlan plan, Runnable each) {
    return RowScanner.chain(
                    plan.ranges().stream(), range -> RowScanner.scan(rows, plan.table(), range.from(), range.to()))
            .peek(entry -> each.run())
            .map(entry -> plan.owner(entry.key(), entry.value()));
}
```

- **Dòng 21.** [`RowScanner.chain`](ma-hoa.md#rowscannerchain): Như `Stream.flatMap`, nhưng lấy từng phần tử một.
- **Dòng 22.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 23.** `.peek(entry -> each.run())`: Đếm rồi đổi dòng chỉ mục thành khóa của đỉnh hoặc cạnh. `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó.
- **Dòng 24.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`IndexPlan.owner`](#indexplanowner): Khóa ở bảng chính, từ một dòng đọc được.

### `IndexLookup.parts`

Chia một cách tìm thành nhiều khúc theo đúng thứ tự, mỗi đoạn khóa thành nhiều nhất `most` khúc.

*Ai gọi: [`LabelReader.parts`](doc.md#labelreaderparts), [`VertexReader.parts`](doc.md#vertexreaderparts).*

```java 28
public static List<IndexPlan> parts(StoreReader rows, IndexPlan plan, int most) {
    List<Range> ranges = plan.ranges();
    // Nhiều đoạn, ví dụ từ một điều kiện IN dài, thì chia theo số đoạn, không hỏi kho từng đoạn nặng bao nhiêu.
    if (ranges.size() > 1) {
        int size = Math.ceilDiv(ranges.size(), most);
        return IntStream.range(0, Math.ceilDiv(ranges.size(), size))
                .mapToObj(at -> new IndexPlan(
                        plan.index(), ranges.subList(at * size, Math.min(ranges.size(), (at + 1) * size))))
                .toList();
    }
    return ranges.stream()
            .flatMap(range -> cut(rows, plan.table(), range, most).stream())
            .map(range -> new IndexPlan(plan.index(), List.of(range)))
            .toList();
}
```

- **Dòng 32.** `Math.ceilDiv(ranges.size(), most)`: Chia làm tròn lên. 10 đoạn cho 4 người là mỗi người 3 đoạn, người cuối 1. `ceilDiv` của `Math`: chia rồi làm tròn lên.
- **Dòng 33.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 34.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng.
- **Dòng 35.** `subList` của `List`: một khúc của danh sách, chưa chép ra. `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 36.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 39.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`IndexLookup.cut`](#indexlookupcut): Cắt một đoạn khóa.
- **Dòng 40.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `IndexLookup.cut`

Cắt một đoạn khóa. Đoạn ngắn thì để nguyên.

*Ai gọi: [`IndexLookup.parts`](#indexlookupparts), [`AdjacencyReader.parts`](doc.md#adjacencyreaderparts), [`EdgeReader.parts`](doc.md#edgereaderparts), [`LabelReader.countParts`](doc.md#labelreadercountparts), [`VertexReader.parts`](doc.md#vertexreaderparts).*

```java 45
public static List<Range> cut(StoreReader rows, Table table, Range range, int most) {
    long parts = Math.min(most, rows.estimate(table, range.from(), range.to()) / WORTH);
    if (parts < 2) {
        return List.of(range);
    }
    List<Range> cut = new ArrayList<>();
    byte[] from = range.from();
    for (byte[] to : rows.split(table, from, range.to(), (int) parts)) {
        cut.add(new Range(from, to));
        from = to;
    }
    cut.add(new Range(from, range.to()));
    return cut;
}
```

- **Dòng 46.** [`StoreReader.estimate`](../store/kho.md#storereaderestimate): Khoảng bao nhiêu khóa nằm từ `from` đến ngay trước `to`.
- **Dòng 52.** `rows.split(table, from, range.to(), (int) parts)`: Kho trả về những khóa nằm ở ranh giới các khúc, dựa trên thông tin file, không đọc hết. `for (kiểu x : danh sách)`: đi qua từng phần tử.

## `IndexMaintainer.java`

*Lớp, 39 dòng, `graphdata/index/IndexMaintainer.java`.*

Giữ bảng INDEX đi cùng với bảng chính. Cần có những dòng nào thì `ElementRows` đã nói, ở đây chỉ ghi và bỏ.

**Dùng của dự án:** [`ElementRows`](ma-hoa.md#elementrowsjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Index`](../schema/kieu.md#indexjava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 10
public final class IndexMaintainer {
    private final StoreTransaction tx;
    private final UniqueConstraintChecker unique;

    public IndexMaintainer(StoreTransaction tx, UniqueConstraintChecker unique) {
        this.tx = tx;
        this.unique = unique;
    }
```

- **Dòng 11.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 12.** `unique`: [`UniqueConstraintChecker`](#uniqueconstraintcheckerjava). Giữ luật của chỉ mục UNIQUE: mỗi giá trị chỉ có một chủ.
- **Dòng 15.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `IndexMaintainer.put`

- `owner`: khóa của chủ nếu là chỉ mục UNIQUE, trống với các loại khác

*Ai gọi: [`IndexMaintainer.add`](#indexmaintaineradd), [`ElementRowWriter.put`](ghi.md#elementrowwriterput).*

```java 20
public void put(byte[] key, byte[] owner) {
    if (owner.length > 0) {
        unique.check(key, owner);
    }
    tx.put(Table.INDEX, key, owner);
}
```

- **Dòng 21.** `if (owner.length > 0) {`: Chỉ dòng của chỉ mục duy nhất mới có phần giá trị. Độ dài khác 0 chính là dấu hiệu nhận ra nó.
- **Dòng 22.** [`UniqueConstraintChecker.check`](#uniqueconstraintcheckercheck): Báo lỗi nếu giá trị này đang thuộc về đỉnh hoặc cạnh khác.

### `IndexMaintainer.delete`

*Ai gọi: [`ElementRowWriter.delete`](ghi.md#elementrowwriterdelete).*

```java 27
public void delete(byte[] key, byte[] owner) {
    // Dòng UNIQUE có thể đang thuộc về đỉnh khác, khi chỉ mục đang dựng trên dữ liệu bị trùng.
    if (owner.length > 0 && !unique.owns(key, owner)) {
        return;
    }
    tx.delete(Table.INDEX, key);
}
```

- **Dòng 29.** `if (owner.length > 0 && !unique.owns(key, owner)) {`: Đang dựng chỉ mục duy nhất trên dữ liệu trùng: dòng này thuộc về người khác thì đừng xóa của họ.

### `IndexMaintainer.add`

Đưa một đỉnh hoặc cạnh có sẵn vào một chỉ mục đang dựng.

*Ai gọi: [`ElementRowWriter.addToIndex`](ghi.md#elementrowwriteraddtoindex).*

```java 36
public void add(Index index, StoredElement stored) {
    ElementRows.of(index, stored).forEach((row, owner) -> put(row.key(), owner));
}
```

- **Dòng 37.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. [`ElementRows.of`](ma-hoa.md#elementrowsof-2): Các dòng trong một chỉ mục.

## `IndexPlan.java`

*Record, 36 dòng, `graphdata/index/IndexPlan.java`.*

Cách tìm các đỉnh hoặc cạnh của một loại: đọc những đoạn khóa nào. Kết quả đọc được có thể thừa nên phải kiểm lại, nhưng không bao giờ thiếu.

Kết quả của việc lập kế hoạch: đọc bảng nào, những đoạn khóa nào. Chưa đọc gì.

- `index`: chỉ mục được dùng, null nếu phải đọc hết cả loại

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ElementCodec`](ma-hoa.md#elementcodecjava), [`Index`](../schema/kieu.md#indexjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 15
public record IndexPlan(Index index, List<Range> ranges) {
```

- **Dòng 15.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `IndexPlan.Range`

Các khóa từ `from` đến ngay trước `to`.

```java 17
public record Range(byte[] from, byte[] to) {
```

### `IndexPlan.Range.prefix`

*Ai gọi: [`IndexPlanner.plan`](#indexplannerplan), [`IndexPlanner.whole`](#indexplannerwhole), [`IndexPlanner.choice`](#indexplannerchoice), [`IndexPlanner.among`](#indexplanneramong).*

```java 18
static Range prefix(byte[] prefix) {
    return new Range(prefix, StoreReader.after(prefix));
}
```

- **Dòng 19.** [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.

### `IndexPlan.table`

*Ai gọi: [`IndexLookup.owners`](#indexlookupowners), [`IndexLookup.parts`](#indexlookupparts), [`CursorPagination.olap`](doc.md#cursorpaginationolap), [`CursorPagination.sources`](doc.md#cursorpaginationsources), [`LabelReader.estimate`](doc.md#labelreaderestimate).*

```java 23
public Table table() {
    return index == null ? Table.LABEL : Table.INDEX;
}
```

- **Dòng 24.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `IndexPlan.owner`

Khóa ở bảng chính, từ một dòng đọc được.

*Ai gọi: [`IndexLookup.owners`](#indexlookupowners), [`CursorPagination.olap`](doc.md#cursorpaginationolap), [`CursorPagination.sources`](doc.md#cursorpaginationsources).*

```java 28
public byte[] owner(byte[] key, byte[] value) {
    if (index == null) {
        return ElementCodec.keyInLabel(key);
    }
    return index.type() == Index.Type.UNIQUE
            ? value
            : ElementCodec.keyInIndex(key, index.fields().size());
}
```

- **Dòng 30.** [`ElementCodec.keyInLabel`](ma-hoa.md#elementcodeckeyinlabel): Khóa ở bảng chính nằm trong một khóa của LABEL.
- **Dòng 32.** `return index.type() == Index.Type.UNIQUE`: Chỉ mục duy nhất cất chủ ở phần giá trị, các loại khác cất ở cuối khóa.
- **Dòng 34.** [`ElementCodec.keyInIndex`](ma-hoa.md#elementcodeckeyinindex): Khóa ở bảng chính nằm trong một khóa của INDEX có `fields` giá trị.

## `IndexPlanner.java`

*Lớp, 154 dòng, `graphdata/index/IndexPlanner.java`.*

Chọn cách tìm: chỉ mục nào, đọc những đoạn khóa nào. Không đọc gì trong kho, chỉ nhìn vào khai báo và điều kiện.

Hỏi "người ở Hà Nội, tuổi trên 30": đi theo chỉ mục thành phố hay chỉ mục tuổi? Lớp này chấm điểm từng chỉ mục rồi lấy điểm cao nhất.

| Tình huống | Điểm |
|---|---|
| Chỉ mục duy nhất, biết đủ giá trị | 1000 |
| Mỗi trường biết "bằng bao nhiêu" | 10 |
| Có thêm khoảng lớn hơn, nhỏ hơn | cộng 5 |
| "Là một trong các giá trị" | 8 |
| Tìm theo từ | 7 |

Đây là chấm điểm theo luật, không theo số liệu thật. Ước lượng theo số dòng thật nằm ở [`LabelReader.estimate`](doc.md#labelreaderestimate).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`IndexPlan.Range`](#indexplanjava), [`Condition`](kieu.md#conditionjava), [`Operator`](kieu.md#operatorjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`ElementRows`](ma-hoa.md#elementrowsjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Status`](../schema/kieu.md#statusjava), [`StoreReader`](../store/kho.md#storereaderjava).

### Khai báo

```java 20
public final class IndexPlanner {
```

### `IndexPlanner.Choice`

Một cách dùng chỉ mục. `score` càng cao thì càng ít dòng phải đọc.

```java 22
private record Choice(Index index, int score, List<Range> ranges) {}
```

### `IndexPlanner.plan`

Chọn chỉ mục giúp được nhiều điều kiện nhất. Không có cái nào thì đọc hết cả loại.

*Ai gọi: [`CursorPagination.sources`](doc.md#cursorpaginationsources), [`LabelReader.parts`](doc.md#labelreaderparts), [`LabelReader.candidates`](doc.md#labelreadercandidates), [`LabelReader.estimate`](doc.md#labelreaderestimate). Kiểm thử gọi thẳng: `ElementTest`.*

```java 27
public static IndexPlan plan(Label label, List<Condition> conditions) {
    return plan(label.propertyIndexes(), conditions)
            .orElseGet(() -> new IndexPlan(
                    null, List.of(Range.prefix(ElementCodec.labelPrefix(label instanceof EdgeLabel, label.id())))));
}
```

- **Dòng 28.** [`IndexPlanner.plan`](#indexplannerplan-2): Rỗng nếu không chỉ mục nào giúp được gì.
- **Dòng 29.** `.orElseGet(() -> new IndexPlan(`: Không chỉ mục nào giúp được thì đọc cả loại từ bảng `LABEL`. `orElseGet` của `Optional`: có thì lấy ra, không có thì mới đi tính.
- **Dòng 30.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.

### `IndexPlanner.plan (2)`

Rỗng nếu không chỉ mục nào giúp được gì.

*Ai gọi: [`IndexPlanner.plan`](#indexplannerplan), [`OlapProperties.plan`](#olappropertiesplan).*

```java 34
public static Optional<IndexPlan> plan(List<Index> indexes, List<Condition> conditions) {
    return indexes.stream()
            .filter(index -> index.status() == Status.CREATED)
            .flatMap(index -> choice(index, conditions).stream())
            .max(Comparator.comparingInt(Choice::score))
            .map(best -> new IndexPlan(best.index(), best.ranges()));
}
```

- **Dòng 36.** `index.status() == Status.CREATED`: Chỉ mục đang dựng thì **ghi vào** nhưng chưa được **đọc từ**, vì còn thiếu dữ liệu cũ. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 37.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.
- **Dòng 38.** `max` của `Stream`: lấy phần tử lớn nhất. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 39.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.

### `IndexPlanner.whole`

Đọc hết một chỉ mục.

*Ai gọi: [`OlapProperties.plan`](#olappropertiesplan).*

```java 43
public static IndexPlan whole(Index index) {
    return new IndexPlan(index, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), List.of()))));
}
```

### `IndexPlanner.choice`

*Ai gọi: [`IndexPlanner.plan`](#indexplannerplan-2).*

```java 47
private static Optional<Choice> choice(Index index, List<Condition> conditions) {
    List<String> fields = index.fields();
    return switch (index.type()) {
        case UNIQUE -> {
            List<Object> values = equal(fields, conditions);
            yield values.size() < fields.size()
                    ? Optional.empty()
                    : Optional.of(new Choice(
                            index, 1000, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), values)))));
        }
        case SECONDARY -> {
            List<Object> values = equal(fields, conditions);
            yield values.isEmpty()
                    ? among(index, conditions)
                    : Optional.of(new Choice(
                            index,
                            10 * values.size(),
                            List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), values)))));
        }
        case RANGE, SHARD -> {
            List<Object> values = equal(fields, conditions);
            byte[] prefix = ElementCodec.indexPrefix(index.id(), values);
            int score = 10 * values.size();
            if (values.size() == fields.size()) {
                yield Optional.of(new Choice(index, score, List.of(Range.prefix(prefix))));
            }
            Range range = between(index, values, fields.get(values.size()), conditions);
            if (range != null) {
                yield Optional.of(new Choice(index, score + 5, List.of(range)));
            }
            yield values.isEmpty()
                    ? among(index, conditions)
                    : Optional.of(new Choice(index, score, List.of(Range.prefix(prefix))));
        }
        // Đọc theo từ dài nhất, vì từ dài thường hiếm hơn.
        case SEARCH ->
            find(conditions, fields.getFirst(), Operator.SEARCH)
                    .flatMap(search -> ((List<?>) search.value())
                            .stream().map(Object::toString).max(Comparator.comparingInt(String::length)))
                    .map(word -> new Choice(
                            index, 7, List.of(Range.prefix(ElementCodec.indexPrefix(index.id(), List.of(word))))));
    };
}
```

- **Dòng 49.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 50.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 51.** [`IndexPlanner.equal`](#indexplannerequal): Giá trị của những thuộc tính đầu tiên trong chỉ mục mà điều kiện nói rõ là bằng bao nhiêu.
- **Dòng 52.** `yield values.size() < fields.size()`: `yield` là "giá trị của nhánh này", dùng khi nhánh có nhiều dòng trong ngoặc nhọn. `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 53.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 54.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 60.** [`IndexPlanner.among`](#indexplanneramong): Thuộc tính đầu tiên của chỉ mục phải là một trong vài giá trị: đọc riêng từng giá trị.
- **Dòng 73.** Chỉ mục (thành phố, tuổi): biết thành phố, rồi tới khoảng tuổi. Chỉ trường **ngay sau** các trường đã biết mới dùng khoảng được, vì khóa xếp theo thứ tự đó.
- **Dòng 83.** `getFirst` của `List`: phần tử đầu.
- **Dòng 84.** `flatMap` của `Optional`: như `map`, khi hàm đổi cũng trả về "có thể không có".
- **Dòng 85.** `.max(Comparator.comparingInt(String::length))`: Tìm "ngân hàng nông nghiệp" thì đi theo từ dài nhất, `nghiep`. Những từ còn lại được kiểm khi mở từng đỉnh.

### `IndexPlanner.among`

Thuộc tính đầu tiên của chỉ mục phải là một trong vài giá trị: đọc riêng từng giá trị.

*Ai gọi: [`IndexPlanner.choice`](#indexplannerchoice).*

```java 92
private static Optional<Choice> among(Index index, List<Condition> conditions) {
    return find(conditions, index.fields().getFirst(), Operator.IN)
            .map(in -> new Choice(
                    index,
                    8,
                    ((List<?>) in.value())
                            .stream()
                                    .map(ElementRows::indexed)
                                    .distinct()
                                    .map(item -> Range.prefix(ElementCodec.indexPrefix(index.id(), List.of(item))))
                                    .toList()));
}
```

- **Dòng 100.** `.distinct()`: Mỗi giá trị trong danh sách là một đoạn đọc riêng. `distinct` của `Stream`: bỏ phần tử trùng.

### `IndexPlanner.equal`

Giá trị của những thuộc tính đầu tiên trong chỉ mục mà điều kiện nói rõ là bằng bao nhiêu.

*Ai gọi: [`IndexPlanner.choice`](#indexplannerchoice).*

```java 106
private static List<Object> equal(List<String> fields, List<Condition> conditions) {
    return fields.stream()
            .map(field -> find(conditions, field, Operator.EQ).or(() -> find(conditions, field, Operator.CONTAINS)))
            .takeWhile(Optional::isPresent)
            .map(condition -> ElementRows.indexed(condition.orElseThrow().value()))
            .toList();
}
```

- **Dòng 108.** `or` của `Optional`: không có thì thử cách khác.
- **Dòng 109.** `.takeWhile(Optional::isPresent)`: Dừng ở trường đầu tiên không biết. Biết trường 1 và 3 mà không biết trường 2 thì chỉ dùng được trường 1. `isPresent` của `Optional`: có giá trị không.
- **Dòng 110.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `IndexPlanner.between`

Đoạn khóa ứng với các điều kiện lớn hơn, nhỏ hơn trên `field`. Null nếu không có điều kiện nào.

*Ai gọi: [`IndexPlanner.choice`](#indexplannerchoice).*

```java 115
private static Range between(Index index, List<Object> before, String field, List<Condition> conditions) {
    byte[] all = ElementCodec.indexPrefix(index.id(), before);
    byte[] from = all;
    byte[] to = StoreReader.after(all);
    boolean found = false;
    for (Condition condition : conditions) {
        if (!condition.property().equals(field)) {
            continue;
        }
        byte[] at = ElementCodec.indexPrefix(
                index.id(),
                Stream.concat(before.stream(), Stream.of(condition.value())).toList());
        switch (condition.operator()) {
            case GT -> from = later(from, StoreReader.after(at));
            case GTE -> from = later(from, at);
            case LT -> to = earlier(to, at);
            case LTE -> to = earlier(to, StoreReader.after(at));
            default -> {
                continue;
            }
        }
        found = true;
    }
    return found ? new Range(from, to) : null;
}
```

- **Dòng 118.** [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.
- **Dòng 122.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 126.** `concat` của `Stream`: nối hai dòng phần tử. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 128.** `case GT -> from = later(from, StoreReader.after(at));`: Lớn hơn 30 thì bắt đầu sau mọi khóa mang giá trị 30.
- **Dòng 131.** `case LTE -> to = earlier(to, StoreReader.after(at));`: Nhỏ hơn hoặc bằng thì phải gồm cả những khóa mang đúng giá trị đó.
- **Dòng 132.** `default -> {`: Phép so khác không thu hẹp được đoạn, bỏ qua.

### `IndexPlanner.later`

Hai điều kiện "trên 30" và "trên 40" cùng có thì lấy điểm đầu xa hơn.

*Ai gọi: [`IndexPlanner.between`](#indexplannerbetween).*

```java 141
private static byte[] later(byte[] a, byte[] b) {
    return Arrays.compareUnsigned(a, b) >= 0 ? a : b;
}
```

- **Dòng 142.** `compareUnsigned` của `Arrays`: so hai mảng byte theo thứ tự từ điển, coi byte là số không âm.

### `IndexPlanner.earlier`

*Ai gọi: [`IndexPlanner.between`](#indexplannerbetween).*

```java 145
private static byte[] earlier(byte[] a, byte[] b) {
    return Arrays.compareUnsigned(a, b) <= 0 ? a : b;
}
```

### `IndexPlanner.find`

*Ai gọi: [`IndexPlanner.choice`](#indexplannerchoice), [`IndexPlanner.among`](#indexplanneramong), [`IndexPlanner.equal`](#indexplannerequal).*

```java 149
private static Optional<Condition> find(List<Condition> conditions, String property, Operator operator) {
    return conditions.stream()
            .filter(c -> c.property().equals(property) && c.operator() == operator)
            .findFirst();
}
```

- **Dòng 152.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `IndexPlanner.IndexPlanner`

```java 24
private IndexPlanner() {}
```

## `UniqueConstraintChecker.java`

*Lớp, 55 dòng, `graphdata/index/UniqueConstraintChecker.java`.*

Giữ luật của chỉ mục UNIQUE: mỗi giá trị chỉ có một chủ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava).

### Khai báo

```java 15
public final class UniqueConstraintChecker {
```

- **Dòng 23.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi.
- **Dòng 24.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `UniqueConstraintChecker.DeadOwners`

Chủ đang ghi trong chỉ mục có thể đã hết hạn mà chưa ai dọn, khi đó giá trị này dùng lại được.

```java 17
@FunctionalInterface
public interface DeadOwners {
    /** Dọn chủ ở khóa này nếu nó không còn. Trả về false nếu nó vẫn còn. */
    boolean remove(boolean edge, byte[] key);
}
```

- **Dòng 17.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 18.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 20.** `boolean remove(boolean edge, byte[] key);`: Lớp này chỉ khai báo mình cần gì. Ai làm việc đó thì bên tạo ra nó quyết định. Nhờ vậy hai lớp không phải biết nhau. `remove`. Ai gọi: [`UniqueConstraintChecker.check`](#uniqueconstraintcheckercheck).

### `UniqueConstraintChecker.check`

Báo lỗi nếu giá trị này đang thuộc về đỉnh hoặc cạnh khác.

*Ai gọi: [`IndexMaintainer.put`](#indexmaintainerput).*

```java 34
void check(byte[] key, byte[] owner) {
    byte[] current = tx.lock(Table.INDEX, key);
    if (current == null || Arrays.equals(current, owner)) {
        return;
    }
    long id = new ByteReader(key).number();
    Label label = Stream.<Label>concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
            .filter(l -> l.index(id).isPresent())
            .findFirst()
            .orElseThrow();
    if (dead.remove(label instanceof EdgeLabel, current)) {
        return;
    }
    throw conflict(
            "Đã có '%s' khác mang cùng %s",
            label.name(), String.join(", ", label.index(id).orElseThrow().fields()));
}
```

- **Dòng 35.** `byte[] current = tx.lock(Table.INDEX, key);`: Giữ khóa chính **giá trị** đang muốn ghi. Hai người cùng đăng ký một số căn cước ở cùng giây thì người sau phải đợi, rồi thấy đã có chủ.
- **Dòng 36.** `if (current == null || Arrays.equals(current, owner)) {`: Chưa ai có, hoặc chủ chính là mình. `equals` của `Arrays`: so hai mảng theo từng phần tử.
- **Dòng 40.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa. [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 44.** [`UniqueConstraintChecker.DeadOwners.remove`](#uniqueconstraintcheckerdeadowners): Dọn chủ ở khóa này nếu nó không còn.
- **Dòng 49.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `UniqueConstraintChecker.owns`

*Ai gọi: [`IndexMaintainer.delete`](#indexmaintainerdelete).*

```java 52
boolean owns(byte[] key, byte[] owner) {
    return Arrays.equals(tx.lock(Table.INDEX, key), owner);
}
```

### `UniqueConstraintChecker.tx`

```java 23
private final StoreTransaction tx;
```

### `UniqueConstraintChecker.schema`

```java 24
private final Schema schema;
```

### `UniqueConstraintChecker.dead`

```java 25
private final DeadOwners dead;
```

### `UniqueConstraintChecker.UniqueConstraintChecker`

```java 27
public UniqueConstraintChecker(StoreTransaction tx, Schema schema, DeadOwners dead) {
    this.tx = tx;
    this.schema = schema;
    this.dead = dead;
}
```

## `OlapProperties.java`

*Lớp, 133 dòng, `graphdata/olap/OlapProperties.java`.*

Thuộc tính OLAP: do một chương trình tính ở ngoài ghi vào cho đỉnh có sẵn, không thuộc loại đỉnh nào. Giá trị nằm ở bảng OLAP, còn việc tìm thì dùng chung bảng INDEX với chỉ mục thường. Chỉ mục của thuộc tính OLAP mang số âm nên không trùng số với chỉ mục nào.

```text
OLAP:  3, số hiệu thuộc tính, ID đỉnh → giá trị
INDEX: -(số hiệu thuộc tính), giá trị, ID đỉnh
```

Một chương trình bên ngoài (Python, Spark) tính "điểm rủi ro" cho từng người rồi ghi ngược vào. Điểm đó không thuộc khai báo của loại `nguoi`, nên nằm riêng ở đây và ghi lại hàng triệu điểm không đụng tới đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`IndexPlan`](#indexplanjava), [`IndexPlanner`](#indexplannerjava), [`Condition`](kieu.md#conditionjava), [`Vertex`](kieu.md#vertexjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`ElementRows`](ma-hoa.md#elementrowsjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`Status`](../schema/kieu.md#statusjava), [`Values`](../schema/kieu.md#valuesjava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava), [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava).

### Khai báo

```java 38
public final class OlapProperties {
    /** Đứng sau các loại dòng của {@link ResultRows}. */
    private static final byte VALUE = 3;

    private OlapProperties() {}
```

### `OlapProperties.prefix`

*Ai gọi: [`OlapCleanupJob.run`](bao-tri.md#olapcleanupjobrun), [`OlapProperties.valueKey`](#olappropertiesvaluekey).*

```java 44
public static byte[] prefix(long property) {
    return new ByteWriter().raw(VALUE).whole(property).bytes();
}
```

- **Dòng 45.** [`ByteWriter.whole`](../store/byte-va-nhat-ky.md#bytewriterwhole): Số 8 byte, số âm đứng trước số dương.

### `OlapProperties.indexPrefix`

*Ai gọi: [`OlapCleanupJob.run`](bao-tri.md#olapcleanupjobrun).*

```java 48
public static byte[] indexPrefix(long property) {
    return ElementCodec.indexPrefix(-property, List.of());
}
```

- **Dòng 49.** `ElementCodec.indexPrefix(-property, List.of())`: Số âm để không bao giờ trùng với chỉ mục thường, vốn luôn là số dương.

### `OlapProperties.valueKey`

*Ai gọi: [`OlapProperties.write`](#olappropertieswrite), [`ShownResults.of`](#shownresultsof).*

```java 52
public static byte[] valueKey(PropertyKey key, Object vertex) {
    return new ByteWriter().raw(prefix(key.id())).value(vertex).bytes();
}
```

- **Dòng 53.** [`ByteWriter.value`](../store/byte-va-nhat-ky.md#bytewritervalue): Giá trị kèm kiểu của nó.

### `OlapProperties.index`

Null nếu khai báo là chỉ để đọc, không để tìm.

*Ai gọi: [`OlapProperties.write`](#olappropertieswrite), [`OlapProperties.plan`](#olappropertiesplan).*

```java 57
private static Index index(PropertyKey key) {
    Index.Type type = switch (key.writeType()) {
        case OLAP_SECONDARY -> Index.Type.SECONDARY;
        case OLAP_RANGE -> Index.Type.RANGE;
        case OLTP, OLAP_COMMON -> null;
    };
    return type == null
            ? null
            : new Index(-key.id(), key.name(), type, List.of(key.name()), Status.CREATED, null, null);
}
```

- **Dòng 61.** `case OLTP, OLAP_COMMON -> null;`: `OLAP_COMMON` là "chỉ để đọc", không tốn chỗ cho chỉ mục.

### `OlapProperties.write`

Ghi một giá trị, null là bỏ. Bên gọi phải đang giữ đỉnh này.

*Ai gọi: [`ElementRowWriter.removeVertex`](ghi.md#elementrowwriterremovevertex), [`VertexWriter.writeOlap`](ghi.md#vertexwriterwriteolap).*

```java 69
public static void write(StoreTransaction tx, StoredElement vertex, PropertyKey key, Object raw) {
    Object id = vertex.element().id();
    Object value = Values.parse(property(key), raw);
    byte[] at = valueKey(key, id);
    byte[] old = tx.get(Table.OLAP, at);
    Index index = index(key);
    if (old != null && index != null) {
        rows(index, id, vertex.label(), new ByteReader(old).value()).forEach(row -> tx.delete(Table.INDEX, row));
    }
    if (value == null) {
        if (old != null) {
            tx.delete(Table.OLAP, at);
        }
        return;
    }
    tx.put(Table.OLAP, at, new ByteWriter().value(value).bytes());
    if (index != null) {
        rows(index, id, vertex.label(), value).forEach(row -> tx.put(Table.INDEX, row, new byte[0]));
    }
}
```

- **Dòng 71.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.
- **Dòng 73.** [`StoreTransaction.get`](../store/kho.md#storetransactionget): Giá trị của khóa, hoặc null nếu không có.
- **Dòng 74.** [`OlapProperties.index`](#olappropertiesindex): Null nếu khai báo là chỉ để đọc, không để tìm.
- **Dòng 75.** `if (old != null && index != null) {`: Bỏ dòng chỉ mục của giá trị cũ trước, rồi mới ghi giá trị mới.
- **Dòng 76.** `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 86.** `new kiểu[n]`: tạo mảng `n` ô.

### `OlapProperties.rows`

*Ai gọi: [`OlapProperties.write`](#olappropertieswrite).*

```java 90
private static Stream<byte[]> rows(Index index, Object id, Label label, Object value) {
    Vertex only = new Vertex(id, label.name(), Map.of(index.name(), value));
    return ElementRows.of(index, new StoredElement(only, label, 0)).keySet().stream()
            .map(ElementRows.Row::key);
}
```

- **Dòng 91.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 92.** [`ElementRows.of`](ma-hoa.md#elementrowsof-2): Các dòng trong một chỉ mục.

### `OlapProperties.property`

*Ai gọi: [`OlapProperties.write`](#olappropertieswrite), [`OlapProperties.plan`](#olappropertiesplan), [`ElementMatcher.olap`](doc.md#elementmatcherolap).*

```java 96
public static Property property(PropertyKey key) {
    return new Property(key.name(), true, key.dataType(), key.cardinality());
}
```

### `OlapProperties.plan`

Cách tìm các đỉnh khớp điều kiện khi có điều kiện nhắc tới thuộc tính OLAP. Null là không có điều kiện nào như vậy.

*Ai gọi: [`VertexReader.olap`](doc.md#vertexreaderolap-2).*

```java 104
public static IndexPlan plan(Schema schema, List<Condition> conditions, boolean shown) {
    List<PropertyKey> asked = schema.olap().stream()
            .filter(key -> conditions.stream().anyMatch(c -> c.property().equals(key.name())))
            .toList();
    if (asked.isEmpty()) {
        return null;
    }
    String name = asked.getFirst().name();
    check(
            shown,
            "Thuộc tính '%s' là kết quả tính toán. Muốn tìm theo nó thì đồ thị "
                    + "phải đang bật hiện kết quả tính toán, "
                    + "và bạn phải xem được cả đồ thị",
            name);
    List<Index> indexes = asked.stream()
            .map(OlapProperties::index)
            .filter(Objects::nonNull)
            .toList();
    check(
            !indexes.isEmpty(),
            "Thuộc tính '%s' khai báo kiểu OLAP_COMMON nên chỉ đọc được, không tìm theo nó được",
            name);
    List<Condition> typed = conditions.stream()
            .flatMap(condition -> asked.stream()
                    .filter(key -> key.name().equals(condition.property()))
                    .map(key -> condition.typed(property(key))))
            .toList();
    return IndexPlanner.plan(indexes, typed).orElseGet(() -> IndexPlanner.whole(indexes.getFirst()));
}
```

- **Dòng 105.** [`Schema.olap`](../schema/kieu.md#schemaolap): Những thuộc tính không thuộc loại đỉnh nào mà do chương trình tính toán ghi vào.
- **Dòng 106.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 112.** `check(`: Không được xem mà tìm theo nó được thì vẫn dò ra được giá trị.
- **Dòng 120.** `nonNull` của `Objects`: khác null.
- **Dòng 129.** [`Condition.typed`](kieu.md#conditiontyped): Đổi giá trị cần so về đúng kiểu của thuộc tính, để so được và tìm được trong chỉ mục.
- **Dòng 131.** `.orElseGet(() -> IndexPlanner.whole(indexes.getFirst()))`: Có chỉ mục nhưng điều kiện không thu hẹp được, ví dụ "khác 5": đọc hết chỉ mục đó.

## `ResultRows.java`

*Lớp, 76 dòng, `graphdata/olap/ResultRows.java`.*

Cách xếp kết quả thuật toán thành dòng trong bảng OLAP.

```text
HEAD, số hiệu          → tên, có hiện trên đỉnh không, số dòng (-1 là chưa ghi xong), có tính từ cả đồ thị không
ROW, số hiệu, thứ tự   → ID đỉnh, giá trị
VALUE, số hiệu, ID đỉnh → giá trị
```

Cách cất kết quả thuật toán. Ba loại dòng trong cùng bảng `OLAP`, phân biệt bằng byte đầu tiên.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmResults`](hop-dong.md#algorithmresultsjava), [`AlgorithmResults.Head`](hop-dong.md#algorithmresultsjava), [`KeyRangeScan`](../store/kho.md#keyrangescanjava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava), [`ByteWriter`](../store/byte-va-nhat-ky.md#bytewriterjava).

### Khai báo

```java 24
public final class ResultRows {
    public static final byte HEAD = 0;
    public static final byte ROW = 1;
    public static final byte VALUE = 2;

    private ResultRows() {}
```

### `ResultRows.heads`

Mọi kết quả đang có, cũ đứng trước.

*Ai gọi: [`ResultStore.heads`](dich-vu.md#resultstoreheads), [`ResultRows.latest`](#resultrowslatest).*

```java 32
public static List<Head> heads(StoreReader reader) {
    List<Head> all = new ArrayList<>();
    try (KeyRangeScan keyRangeScan = reader.scan(Table.OLAP, new byte[] {HEAD}, new byte[] {ROW})) {
        while (keyRangeScan.next()) {
            long id = new ByteReader(keyRangeScan.key(), 1).whole();
            all.add(decode(id, keyRangeScan.value()));
        }
    }
    return all;
}
```

- **Dòng 34.** [`StoreReader.scan`](../store/kho.md#storereaderscan): Mọi khóa từ `from` đến ngay trước `to`. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 35.** [`KeyRangeScan.next`](../store/kho.md#keyrangescannext): Sang khóa kế tiếp.
- **Dòng 37.** Dùng chung hàm giải mã với đường đọc theo số hiệu.

### `ResultRows.decode`

Tách phần giải mã để cả hai đường đọc hiểu cùng một định dạng. Bản ghi cũ thiếu trường cuối được coi là của toàn đồ thị.

```java 43
private static Head decode(long id, byte[] raw) {
    ByteReader in = new ByteReader(raw);
    // Kết quả ghi từ trước khi có phân quyền thì không có phần cuối, và đều tính từ cả đồ thị.
    return new Head(
            id, (String) in.value(), (boolean) in.value(), (long) in.value(), !in.more() || (boolean) in.value());
}
```

### `ResultRows.completed`

Đọc một khóa đầu bảng trong cùng phiên đọc với dữ liệu. Nếu đầu bảng chưa có hoặc số dòng còn âm, kết quả chưa thể sử dụng.

```java 51
public static Head completed(StoreReader reader, long id) {
    byte[] raw = reader.get(Table.OLAP, start(HEAD, id).bytes());
    if (raw == null) {
        return null;
    }
    Head head = decode(id, raw);
    return head.rows() < 0 ? null : head;
}
```

### `ResultRows.latest`

Số hiệu của kết quả mới nhất của mỗi thuật toán, để hiện trên đỉnh.

*Ai gọi: [`ShownResults.of`](#shownresultsof).*

```java 61
public static Map<String, Long> latest(StoreReader reader) {
    Map<String, Long> latest = new LinkedHashMap<>();
    heads(reader).stream()
            .filter(head -> head.onVertices() && head.whole() && head.rows() >= 0)
            .forEach(head -> latest.put(AlgorithmResults.MARK + head.name(), head.id()));
    return latest;
}
```

- **Dòng 63.** [`ResultRows.heads`](#resultrowsheads): Mọi kết quả đang có, cũ đứng trước.
- **Dòng 64.** `head.onVertices() && head.whole() && head.rows() >= 0`: Phải có một giá trị cho mỗi đỉnh, tính từ cả đồ thị, và đã ghi xong.
- **Dòng 65.** `latest.put(AlgorithmResults.MARK + head.name(), head.id())`: Đi từ cũ tới mới, cùng tên thì cái sau đè cái trước. Cuối cùng còn lại bản mới nhất.

### `ResultRows.valueKey`

*Ai gọi: [`ResultStore.writeBatch`](dich-vu.md#resultstorewritebatch), [`ResultStore.position`](dich-vu.md#resultstoreposition), [`ShownResults.of`](#shownresultsof).*

```java 69
public static byte[] valueKey(long id, Object vertex) {
    return start(VALUE, id).value(vertex).bytes();
}
```

- **Dòng 70.** [`ByteWriter.value`](../store/byte-va-nhat-ky.md#bytewritervalue): Giá trị kèm kiểu của nó.

### `ResultRows.start`

*Ai gọi: [`ResultStore.writeBatch`](dich-vu.md#resultstorewritebatch), [`ResultStore.rows`](dich-vu.md#resultstorerows), [`ResultStore.delete`](dich-vu.md#resultstoredelete-2), [`ResultStore.head`](dich-vu.md#resultstorehead), [`ResultRows.valueKey`](#resultrowsvaluekey).*

```java 73
public static ByteWriter start(byte kind, long id) {
    return new ByteWriter().raw(kind).whole(id);
}
```

- **Dòng 74.** [`ByteWriter.whole`](../store/byte-va-nhat-ky.md#bytewriterwhole): Số 8 byte, số âm đứng trước số dương.

## `ShownResults.java`

*Lớp, 57 dòng, `graphdata/olap/ShownResults.java`.*

Kết quả tính toán cần hiện trên đỉnh như thuộc tính: của thuật toán chạy trong máy chủ, và của chương trình bên ngoài ghi vào.

Ghép điểm số vào đỉnh lúc đọc. Đỉnh trên đĩa không đổi gì.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).

**Dùng của dự án:** [`Vertex`](kieu.md#vertexjava), [`Schema`](../schema/kieu.md#schemajava), [`StoreReader`](../store/kho.md#storereaderjava), [`Table`](../store/kho.md#tablejava), [`ByteReader`](../store/byte-va-nhat-ky.md#bytereaderjava).

### Khai báo

```java 16
public final class ShownResults {
    private static final ShownResults NONE = new ShownResults(null, Map.of());

    private final StoreReader rows;
    /** Tên thuộc tính → chỗ để giá trị của một đỉnh trong bảng OLAP. */
    private final Map<String, Function<Object, byte[]>> places;

    private ShownResults(StoreReader rows, Map<String, Function<Object, byte[]>> places) {
        this.rows = rows;
        this.places = places;
    }
```

- **Dòng 17.** `private static final ShownResults NONE`: Đa số lần đọc không hiện kết quả. Dùng chung một đối tượng rỗng thay cho null, nên bên gọi không phải kiểm. Tên mẫu: *Null Object*.
- **Dòng 19.** `rows`: [`StoreReader`](../store/kho.md#storereaderjava). Đọc các bảng của một đồ thị.

### `ShownResults.of`

- `shown`: false là không hiện gì

*Ai gọi: [`ReadContext.of`](doc.md#readcontextof).*

```java 29
public static ShownResults of(StoreReader rows, Schema schema, boolean shown) {
    if (!shown) {
        return NONE;
    }
    Map<String, Function<Object, byte[]>> places = new LinkedHashMap<>();
    ResultRows.latest(rows).forEach((name, id) -> places.put(name, vertex -> ResultRows.valueKey(id, vertex)));
    schema.olap().forEach(key -> places.put(key.name(), vertex -> OlapProperties.valueKey(key, vertex)));
    return new ShownResults(rows, places);
}
```

- **Dòng 34.** [`ResultRows.latest`](#resultrowslatest): Số hiệu của kết quả mới nhất của mỗi thuật toán, để hiện trên đỉnh.
- **Dòng 35.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`Schema.olap`](../schema/kieu.md#schemaolap): Những thuộc tính không thuộc loại đỉnh nào mà do chương trình tính toán ghi vào.

### `ShownResults.any`

*Ai gọi: [`VertexReader.olap`](doc.md#vertexreaderolap-2).*

```java 39
public boolean any() {
    return !places.isEmpty();
}
```

### `ShownResults.on`

Đỉnh này kèm các kết quả của nó.

*Ai gọi: [`VertexReader.shown`](doc.md#vertexreadershown-2).*

```java 44
public Vertex on(Vertex vertex) {
    if (places.isEmpty()) {
        return vertex;
    }
    Map<String, Object> properties = new LinkedHashMap<>(vertex.properties());
    places.forEach((name, place) -> {
        byte[] value = rows.get(Table.OLAP, place.apply(vertex.id()));
        if (value != null) {
            properties.put(name, new ByteReader(value).value());
        }
    });
    return new Vertex(vertex.id(), vertex.label(), properties);
}
```

- **Dòng 45.** `if (places.isEmpty()) {`: Không có gì để ghép thì trả lại chính đỉnh đó, không chép.
- **Dòng 50.** [`StoreReader.get`](../store/kho.md#storereaderget): Giá trị của khóa, hoặc null nếu không có.

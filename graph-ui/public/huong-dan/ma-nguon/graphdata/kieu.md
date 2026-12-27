# Kiểu dữ liệu

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 16 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`graphdata/model/package-info.java`](#graphdatamodelpackage-infojava) | Khai báo package | Đỉnh, cạnh, ID, điều kiện tìm và kết quả tìm. |
| [`Condition.java`](#conditionjava) | Record | Một điều kiện về thuộc tính. |
| [`ConditionText.java`](#conditiontextjava) | Lớp | Cách viết điều kiện trong JSON, giống của HugeGraph: một giá trị là phải bằng giá trị đó, một mảng là bằng một trong các giá trị, còn chữ như `P.gt(10)` hay `P.within("a", "b")` là một phép so. |
| [`Direction.java`](#directionjava) | Enum | Chiều của cạnh khi nhìn từ một đỉnh. |
| [`Edge.java`](#edgejava) | Record | Cạnh đi từ `id.source()` tới `id.target()`. |
| [`EdgeId.java`](#edgeidjava) | Record | Những gì phân biệt một cạnh với mọi cạnh khác. |
| [`Element.java`](#elementjava) | Sealed interface | Đỉnh hoặc cạnh. |
| [`GraphJson.java`](#graphjsonjava) | Lớp | Dạng JSON của đỉnh và cạnh mà giao diện vẽ được. |
| [`Ids.java`](#idsjava) | Lớp | Tạo và đọc ID. |
| [`IfExists.java`](#ifexistsjava) | Enum | Làm gì khi thêm một đỉnh hoặc cạnh đã có sẵn. |
| [`Merge.java`](#mergejava) | Enum | Gộp giá trị mới vào giá trị đang có của một thuộc tính. |
| [`Operator.java`](#operatorjava) | Enum | Cách so sánh trong một điều kiện tìm kiếm. |
| [`ResultSlice.java`](#resultslicejava) | Record | Một phần của một kết quả lớn. |
| [`Search.java`](#searchjava) | Record | Tìm đỉnh hoặc cạnh thỏa mọi điều kiện. |
| [`SearchEstimate.java`](#searchestimatejava) | Record | Tìm theo một số điều kiện thì phải đọc chừng nào. |
| [`Vertex.java`](#vertexjava) | Record | Một `record` ba trường. |

## `graphdata/model/package-info.java`

Đỉnh, cạnh, ID, điều kiện tìm và kết quả tìm. Các miền khác dùng được.

```java 2
@NamedInterface("model")
package vn.graphplatform.graphdata.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `Condition.java`

*Record, 65 dòng, `graphdata/model/Condition.java`.*

Một điều kiện về thuộc tính. Đỉnh hoặc cạnh không có thuộc tính đó thì không bao giờ khớp.

Một điều kiện như "tuổi > 30". Ở dạng ban đầu giá trị có thể là chữ `"30"` do người dùng gõ; `typed` đổi nó thành số 30.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Objects` (so sánh, kiểm null an toàn).

**Dùng của dự án:** [`Property`](../schema/kieu.md#propertyjava), [`Values`](../schema/kieu.md#valuesjava), [`WordTokenizer`](../shared/chung.md#wordtokenizerjava).

### Khai báo

```java 13
public record Condition(String property, Operator operator, Object value) {
```

- **Dòng 13.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Condition.typed`

Đổi giá trị cần so về đúng kiểu của thuộc tính, để so được và tìm được trong chỉ mục.

*Ai gọi: [`OlapProperties.plan`](chi-muc.md#olappropertiesplan), [`ElementMatcher.matches`](doc.md#elementmatchermatches), [`ElementMatcher.typed`](doc.md#elementmatchertyped). Kiểm thử gọi thẳng: `ElementTest`.*

```java 15
public Condition typed(Property key) {
    check(value != null, "Điều kiện về '%s' chưa có giá trị", property);
    check(
            operator == Operator.CONTAINS || operator == Operator.SEARCH || key.single(),
            "Thuộc tính '%s' có nhiều giá trị, chỉ hỏi được là có chứa hay không",
            property);
    Object typed = switch (operator) {
        case IN ->
            ((Collection<?>) value)
                    .stream()
                            .map(item -> Values.parse(property, key.dataType(), item))
                            .distinct()
                            .toList();
        case OUTSIDE ->
            ((List<?>) value)
                    .stream()
                            .map(item -> Values.parse(property, key.dataType(), item))
                            .toList();
        case SEARCH -> List.copyOf(WordTokenizer.of(value));
        default -> Values.parse(property, key.dataType(), value);
    };
    return new Condition(property, operator, typed);
}
```

- **Dòng 16.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 17.** `check(`: Thuộc tính là một danh sách số điện thoại thì hỏi "bằng số này" không rõ nghĩa, chỉ hỏi "có chứa số này" được.
- **Dòng 21.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 24.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 25.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`Values.parse`](../schema/kieu.md#valuesparse-2): Giá trị đúng kiểu `type`. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 26.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 27.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 33.** `case SEARCH -> List.copyOf(WordTokenizer.of(value));`: Câu tìm cũng phải tách từ và bỏ dấu y như lúc cất, nếu không hai bên không bao giờ gặp nhau. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `Condition.matches`

*Ai gọi: [`ElementMatcher.matches`](doc.md#elementmatchermatches), [`ElementMatcher.matches`](doc.md#elementmatchermatches-2). Kiểm thử gọi thẳng: `OlapTest`.*

```java 39
public boolean matches(Element element) {
    Object actual = element.properties().get(property);
    if (actual == null) {
        return false;
    }
    return switch (operator) {
        case EQ -> Objects.deepEquals(actual, value);
        case NEQ -> !Objects.deepEquals(actual, value);
        case GT -> compare(actual, value) > 0;
        case GTE -> compare(actual, value) >= 0;
        case LT -> compare(actual, value) < 0;
        case LTE -> compare(actual, value) <= 0;
        case OUTSIDE ->
            compare(actual, ((List<?>) value).getFirst()) < 0 || compare(actual, ((List<?>) value).getLast()) > 0;
        case IN -> ((Collection<?>) value).contains(actual);
        case CONTAINS -> actual instanceof Collection<?> items && items.contains(value);
        case SEARCH ->
            !((Collection<?>) value).isEmpty() && WordTokenizer.of(actual).containsAll((Collection<?>) value);
    };
}
```

- **Dòng 40.** [`Element.properties`](#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.
- **Dòng 41.** `if (actual == null) {`: Đứng đầu và áp cho mọi phép so. Kể cả "khác An": người chưa có tên không được tính là khác An. SQL cũng làm vậy với `NULL`.
- **Dòng 45.** `case EQ -> Objects.deepEquals(actual, value);`: `deepEquals` so được cả mảng byte theo nội dung. `equals` thường thì hai mảng giống hệt nhau vẫn là khác.
- **Dòng 52.** `getFirst` của `List`: phần tử đầu. `getLast` của `List`: phần tử cuối.
- **Dòng 54.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `Condition.compare`

*Ai gọi: [`Condition.matches`](#conditionmatches).*

```java 60
@SuppressWarnings("unchecked")
private int compare(Object actual, Object value) {
    check(actual instanceof Comparable, "Thuộc tính '%s' không so sánh lớn nhỏ được", property);
    return ((Comparable<Object>) actual).compareTo(value);
}
```

- **Dòng 60.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 63.** `((Comparable<Object>) actual).compareTo(value)`: Ép kiểu này trình biên dịch không kiểm được nên mới cần `@SuppressWarnings`. An toàn vì `typed` đã đưa hai bên về cùng một kiểu.

## `ConditionText.java`

*Lớp, 103 dòng, `graphdata/model/ConditionText.java`.*

Cách viết điều kiện trong JSON, giống của HugeGraph: một giá trị là phải bằng giá trị đó, một mảng là bằng một trong các giá trị, còn chữ như `P.gt(10)` hay `P.within("a", "b")` là một phép so.

Bên gọi API viết điều kiện trong JSON:

| Viết | Nghĩa |
|---|---|
| `"tuoi": 30` | bằng 30 |
| `"tuoi": [30, 40]` | bằng 30 hoặc 40 |
| `"tuoi": "P.gt(30)"` | lớn hơn 30 |
| `"ten": "P.within(\"An\", \"Bình\")"` | là An hoặc Bình |

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`PropertyKey.Cardinality`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 20
public final class ConditionText {
    private static final String CALL = "P.";
    private static final Pattern PREDICATE = Pattern.compile("P\\.([a-z]+)\\((.*)\\)", Pattern.DOTALL);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ConditionText() {}
```

- **Dòng 21.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 22.** `Pattern.compile("P\\.([a-z]+)\\((.*)\\)", Pattern.DOTALL)`: Biểu thức chính quy: `P.` rồi một tên chữ thường, rồi ngoặc. Hai cặp `( )` không có gạch chéo là hai phần cần lấy ra. `DOTALL` cho dấu chấm khớp cả xuống dòng. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 23.** `JSON`: đọc và viết JSON. `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.

### `ConditionText.read`

Các giá trị trong điều kiện chưa được đổi về kiểu của thuộc tính, xem `Condition.typed`.

- `plain`: chữ nào cũng chỉ là chữ, kể cả khi bắt đầu bằng `P.`

*Ai gọi: [`AlgorithmParameters.conditions`](../algorithm/dich-vu.md#algorithmparametersconditions). Kiểm thử gọi thẳng: `ConditionTextTest`.*

```java 32
public static List<Condition> read(PropertyKey key, Object written, boolean plain) {
    check(written != null, "Điều kiện về '%s' chưa có giá trị", key.name());
    if (!plain && written instanceof String text && text.startsWith(CALL)) {
        return predicate(key, text);
    }
    boolean single = key.cardinality() == Cardinality.SINGLE;
    if (!(written instanceof Collection<?> items)) {
        return List.of(new Condition(key.name(), single ? Operator.EQ : Operator.CONTAINS, written));
    }
    if (single) {
        return List.of(new Condition(key.name(), Operator.IN, items));
    }
    return items.stream()
            .map(item -> new Condition(key.name(), Operator.CONTAINS, item))
            .toList();
}
```

- **Dòng 32.** `boolean plain`: Người dùng thật sự muốn tìm chữ `P.gt(5)` thì đặt cờ này.
- **Dòng 33.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 39.** `of` của `List`: danh sách ghi sẵn, không sửa được. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ConditionText.predicate`

*Ai gọi: [`ConditionText.read`](#conditiontextread).*

```java 49
private static List<Condition> predicate(PropertyKey key, String text) {
    Matcher call = PREDICATE.matcher(text);
    check(
            call.matches(),
            "Không hiểu phép so '%s'. Hãy viết như P.gt(10); muốn tìm đúng chữ này thì viết P.eq(\"%s\")",
            text,
            text);
    List<Object> values = arguments(call.group(2));
    return switch (call.group(1)) {
        case "eq" -> one(key, Operator.EQ, values);
        case "neq" -> one(key, Operator.NEQ, values);
        case "lt" -> one(key, Operator.LT, values);
        case "lte" -> one(key, Operator.LTE, values);
        case "gt" -> one(key, Operator.GT, values);
        case "gte" -> one(key, Operator.GTE, values);
        case "contains" -> one(key, Operator.CONTAINS, values);
        case "textcontains" -> one(key, Operator.SEARCH, values);
        case "between" -> range(key, Operator.GTE, values);
        case "inside" -> range(key, Operator.GT, values);
        case "outside" -> {
            checkCount(key, values, 2);
            yield List.of(new Condition(key.name(), Operator.OUTSIDE, values));
        }
        case "within" -> List.of(new Condition(key.name(), Operator.IN, values));
        default -> throw bad("Không có phép so 'P.%s'", call.group(1));
    };
}
```

- **Dòng 50.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 52.** `matches` của `Matcher`: cả đoạn có khớp mẫu không.
- **Dòng 56.** `call.group(2)`: Phần nằm trong ngoặc. `group(1)` là tên phép so. `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.
- **Dòng 66.** `case "between" -> range(key, Operator.GTE, values);`: Một phép "ở giữa" thành **hai** điều kiện: từ đây trở lên, và nhỏ hơn đây.
- **Dòng 68.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 70.** `yield`: giá trị mà nhánh `switch` này cho ra.

### `ConditionText.one`

*Ai gọi: [`ConditionText.predicate`](#conditiontextpredicate).*

```java 77
private static List<Condition> one(PropertyKey key, Operator operator, List<Object> values) {
    checkCount(key, values, 1);
    return List.of(new Condition(key.name(), operator, values.getFirst()));
}
```

### `ConditionText.range`

Khoảng từ giá trị thứ nhất tới trước giá trị thứ hai.

*Ai gọi: [`ConditionText.predicate`](#conditiontextpredicate).*

```java 83
private static List<Condition> range(PropertyKey key, Operator lower, List<Object> values) {
    checkCount(key, values, 2);
    return List.of(
            new Condition(key.name(), lower, values.getFirst()),
            new Condition(key.name(), Operator.LT, values.getLast()));
}
```

### `ConditionText.checkCount`

*Ai gọi: [`ConditionText.predicate`](#conditiontextpredicate), [`ConditionText.one`](#conditiontextone), [`ConditionText.range`](#conditiontextrange).*

```java 90
private static void checkCount(PropertyKey key, List<Object> values, int count) {
    check(values.size() == count, "Phép so về '%s' cần %d giá trị nhưng có %d", key.name(), count, values.size());
}
```

### `ConditionText.arguments`

Các giá trị trong ngoặc, viết kiểu JSON. Ngày giờ thì để trong ngoặc kép hay không cũng được.

*Ai gọi: [`ConditionText.predicate`](#conditiontextpredicate).*

```java 95
private static List<Object> arguments(String text) {
    try {
        return JSON.readValue(
                "[" + text + "]", JSON.getTypeFactory().constructCollectionType(List.class, Object.class));
    } catch (JacksonException e) {
        return Arrays.stream(text.split(",")).<Object>map(String::strip).toList();
    }
}
```

- **Dòng 97.** `return JSON.readValue(`: Bọc ngoặc vuông rồi nhờ thư viện JSON đọc. Khỏi tự viết bộ tách dấu phẩy và ngoặc kép. `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.
- **Dòng 99.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 100.** `return Arrays.stream(text.split(","))`: Không phải JSON hợp lệ, ví dụ ngày viết không có ngoặc kép, thì tách theo dấu phẩy. `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách. `strip` của `String`: bỏ dấu cách ở hai đầu. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

## `Direction.java`

*Enum, 17 dòng, `graphdata/model/Direction.java`.*

Chiều của cạnh khi nhìn từ một đỉnh.

### Khai báo

```java 4
public enum Direction {
    OUT,
    IN,
    BOTH;
```

- **Dòng 4.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Direction.opposite`

Chiều khi nhìn từ đầu kia.

`An ──► Bình` nhìn từ An là `OUT`, nhìn từ Bình là `IN`. Thuật toán tìm đường đi từ hai đầu cần đổi chiều ở đầu kia.

*Ai gọi: [`Similarities.similar`](../algorithm/duong-di-va-cau-truc.md#similaritiessimilar).*

```java 10
public Direction opposite() {
    return switch (this) {
        case OUT -> IN;
        case IN -> OUT;
        case BOTH -> BOTH;
    };
}
```

## `Edge.java`

*Record, 20 dòng, `graphdata/model/Edge.java`.*

Cạnh đi từ `id.source()` tới `id.target()`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
public record Edge(EdgeId id, String label, String sourceLabel, String targetLabel, Map<String, Object> properties)
        implements Element {
```

- **Dòng 6.** `EdgeId id`: Hai đầu của cạnh nằm trong ID, không lặp lại ở ngoài. Một sự thật chỉ nằm một chỗ thì không thể tự mâu thuẫn. `implements`: [`Element`](#elementjava) (Đỉnh hoặc cạnh).

### `Edge.source`

*Ai gọi: [`SurroundingsCollector.collectAround`](../ai/tra-loi.md#surroundingscollectorcollectaround), [`TypedGraph.edges`](../algorithm/giong-nhau.md#typedgraphedges), [`GraphLoader.addEdge`](../algorithm/may-toan-do-thi.md#graphloaderaddedge), [`GraphWalker.read`](../algorithm/may-duyet.md#graphwalkerread), [`RingsAndRays.meeting`](../algorithm/tu-vai-dinh.md#ringsandraysmeeting), [`VertexProfile.note`](../algorithm/giong-nhau.md#vertexprofilenote) và 19 chỗ khác. Kiểm thử gọi thẳng: `AnswerTest`, `ProposalWriterTest`, `Fixture`, `Sheets` và 3 lớp khác.*

```java 8
public Object source() {
    return id.source();
}
```

### `Edge.target`

*Ai gọi: [`SurroundingsCollector.collectAround`](../ai/tra-loi.md#surroundingscollectorcollectaround), [`TypedGraph.edges`](../algorithm/giong-nhau.md#typedgraphedges), [`GraphLoader.addEdge`](../algorithm/may-toan-do-thi.md#graphloaderaddedge), [`GraphWalker.read`](../algorithm/may-duyet.md#graphwalkerread), [`VertexProfile.note`](../algorithm/giong-nhau.md#vertexprofilenote), [`VertexProfile.others`](../algorithm/giong-nhau.md#vertexprofileothers) và 13 chỗ khác. Kiểm thử gọi thẳng: `Fixture`, `Sheets`, `RelationalImportTest`, `CypherTest` và 1 lớp khác.*

```java 12
public Object target() {
    return id.target();
}
```

### `Edge.other`

Đỉnh ở đầu bên kia. Cạnh nối một đỉnh với chính nó thì đầu bên kia cũng là đỉnh đó.

Đi trên đồ thị luôn cần câu này: "tôi đang ở An, cạnh này dẫn tới ai". Không phải quan tâm cạnh đi ra hay đi vào.

*Ai gọi: [`SurroundingsCollector.differentEndsFirst`](../ai/tra-loi.md#surroundingscollectordifferentendsfirst), [`CommonNeighbors.draw`](../algorithm/tu-vai-dinh.md#commonneighborsdraw), [`GraphWalker.oneEach`](../algorithm/may-duyet.md#graphwalkeroneeach), [`GraphWalker.meet`](../algorithm/may-duyet.md#graphwalkermeet), [`GraphWalker.neighbors`](../algorithm/may-duyet.md#graphwalkerneighbors), [`GraphWalker.behind`](../algorithm/may-duyet.md#graphwalkerbehind) và 14 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`.*

```java 17
public Object other(Object vertex) {
    return id.source().equals(vertex) ? id.target() : id.source();
}
```

## `EdgeId.java`

*Record, 48 dòng, `graphdata/model/EdgeId.java`.*

Những gì phân biệt một cạnh với mọi cạnh khác. Viết thành chữ thì có dạng `S1:An>1>1>>S1:Bình`: đỉnh nguồn, số hiệu loại cha, số hiệu loại, khóa sắp xếp, đỉnh đích.

ID của cạnh không phải là số tự cấp, mà **chính là những gì làm nó khác cạnh khác**. Nhờ vậy thêm lại đúng cạnh đó thì gặp lại cạnh cũ, không thành hai.

Ví dụ `S1:An>1>1>>S1:Bình`:

| Phần | Nghĩa |
|---|---|
| `S1:An` | đỉnh nguồn, `S` là kiểu chữ, ID là `1:An` |
| `1` | số hiệu loại cha |
| `1` | số hiệu loại |
| (trống) | không có khóa sắp xếp |
| `S1:Bình` | đỉnh đích |

Muốn An chuyển cho Bình **nhiều lần** thì khai báo khóa sắp xếp, ví dụ `luc`. Khi đó phần thứ tư là giờ chuyển, và mỗi giờ là một cạnh.

- `parent`: số hiệu loại cha, hoặc chính `label` nếu loại này không có cha
- `sortKeys`: giá trị các khóa sắp xếp, rỗng nếu loại này chỉ nối một lần

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 19
public record EdgeId(Object source, long parent, long label, List<Object> sortKeys, Object target) {
```

### `EdgeId.toString`

*Ai gọi: [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`GraphJson.of`](#graphjsonof-3), [`QueryAnswer.fields`](../query/hop-dong.md#queryanswerfields), [`Evaluator.property`](../query/gia-tri.md#evaluatorproperty), [`Functions`](../query/gia-tri.md#functionsjava), [`CypherValues.text`](../query/gia-tri.md#cyphervaluestext) và 1 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`, `Lab`.*

```java 20
@Override
public String toString() {
    return Ids.join(List.of(Ids.mark(source), "" + parent, "" + label, sortText(), Ids.mark(target)), '>');
}
```

- **Dòng 20.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 22.** `Ids.mark(source)`: Thêm chữ `S`, `L` hoặc `U` để lúc đọc lại phân biệt được chữ "5" và số 5.

### `EdgeId.sortText`

Giá trị các khóa sắp xếp, viết liền thành chữ.

*Ai gọi: [`EdgeId.toString`](#edgeidtostring).*

```java 26
public String sortText() {
    return Ids.join(sortKeys.stream().map(Values::text).toList(), '!');
}
```

- **Dòng 27.** [`Values.text`](../schema/kieu.md#valuestext): Dạng chữ, dùng trong ID.

### `EdgeId.parse`

Đọc lại chuỗi do `toString` viết ra.

*Ai gọi: [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`EdgeService.findEdge`](dich-vu.md#edgeservicefindedge), [`EdgeService.updateEdge`](dich-vu.md#edgeserviceupdateedge), [`EdgeService.removeEdge`](dich-vu.md#edgeserviceremoveedge), [`LabelReader.behind`](doc.md#labelreaderbehind), [`StartFinder.findEdgesById`](../query/tim-mau.md#startfinderfindedgesbyid) và 1 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`.*

```java 31
public static EdgeId parse(String text, Schema schema) {
    List<String> parts = text == null ? List.of() : Ids.split(text, '>');
    check(parts.size() == 5 && parts.get(2).matches("\\d{1,9}"), "ID cạnh '%s' không đúng dạng", text);
    EdgeLabel label = schema.edgeLabel(Long.parseLong(parts.get(2)));
    check(label != null, "Loại của cạnh '%s' không còn", text);
    List<String> texts =
            label.sortKeys().isEmpty() && parts.get(3).isEmpty() ? List.of() : Ids.split(parts.get(3), '!');
    if (label.sortKeys().size() != texts.size()) {
        throw bad("ID cạnh '%s' không đúng dạng", text);
    }
    List<Object> sortKeys = new ArrayList<>();
    for (int i = 0; i < texts.size(); i++) {
        sortKeys.add(Values.parse(label.property(label.sortKeys().get(i)).orElseThrow(), texts.get(i)));
    }
    return new EdgeId(
            Ids.unmark(parts.get(0)), schema.parentOf(label), label.id(), sortKeys, Ids.unmark(parts.get(4)));
}
```

- **Dòng 33.** `parts.get(2).matches("\\d{1,9}")`: Từ 1 tới 9 chữ số. Chặn số dài quá mức trước khi đổi thành `long`, nếu không `parseLong` ném lỗi khó hiểu. `matches` của `String`: cả chuỗi có đúng mẫu không.
- **Dòng 38.** `if (label.sortKeys().size() != texts.size())`: Schema có thể đã đổi từ lúc ID này được viết ra.
- **Dòng 43.** Chữ `"2026-03-01"` trở lại thành ngày, theo kiểu đã khai báo. `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 46.** [`Schema.parentOf`](../schema/kieu.md#schemaparentof): Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha.

## `Element.java`

*Sealed interface, 14 dòng, `graphdata/model/Element.java`.*

Đỉnh hoặc cạnh.

`sealed … permits Vertex, Edge`: chỉ hai kiểu này được cài đặt, không ai thêm được kiểu thứ ba ở nơi khác. Lợi ích thấy rõ khi viết `switch`: trình biên dịch biết đã xử lý đủ nên không cần nhánh `default`, và nếu sau này có kiểu thứ ba thì **mọi** `switch` còn thiếu đều báo lỗi biên dịch.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
public sealed interface Element permits Vertex, Edge {
    Object id();

    /** Tên loại. */
    String label();

    /** Thuộc tính đang có giá trị, theo thứ tự khai báo. */
    Map<String, Object> properties();
}
```

- **Dòng 6.** `permits`: chỉ `Vertex`, `Edge` được thực hiện interface này, nên `switch` theo kiểu không sót trường hợp nào.
- **Dòng 7.** `id`. Ai gọi: [`OlapProperties.write`](chi-muc.md#olappropertieswrite), [`ChangeRecorder.finish`](bao-tri.md#changerecorderfinish), [`ChangeRecorder.change`](bao-tri.md#changerecorderchange), [`ElementRowWriter.replace`](ghi.md#elementrowwriterreplace), [`ElementRowWriter.removeVertex`](ghi.md#elementrowwriterremovevertex), [`PropertyValidator.changed`](ghi.md#propertyvalidatorchanged) và 5 chỗ khác.
- **Dòng 10.** `label`. Ai gọi: [`GraphWalker.matches`](../algorithm/may-duyet.md#graphwalkermatches), [`ElementMatcher.matches`](doc.md#elementmatchermatches), [`QueryAnswer.fields`](../query/hop-dong.md#queryanswerfields).
- **Dòng 13.** `properties`. Ai gọi: [`ValueSamples.values`](../ai/viet-cau.md#valuesamplesvalues), [`ProposalWriter.put`](../ai/rut-trich.md#proposalwriterput), [`ProposalValidator.checkComplete`](../ai/rut-trich.md#proposalvalidatorcheckcomplete), [`Condition.matches`](#conditionmatches), [`GraphJson.properties`](#graphjsonproperties), [`ElementVisibility.show`](doc.md#elementvisibilityshow) và 8 chỗ khác.

## `GraphJson.java`

*Lớp, 45 dòng, `graphdata/model/GraphJson.java`.*

Dạng JSON của đỉnh và cạnh mà giao diện vẽ được.

Đổi đỉnh, cạnh thành `Map` để thư viện JSON viết ra. Tên trường (`source`, `target_label`…) là hợp đồng với giao diện, đổi ở đây là màn hình vẽ hỏng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 9
public final class GraphJson {
    private GraphJson() {}
```

### `GraphJson.of`

*Ai gọi: [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow), [`GraphFileImport.write`](dich-vu.md#graphfileimportwrite), [`EdgeController.add`](dich-vu.md#edgecontrolleradd), [`EdgeController.update`](dich-vu.md#edgecontrollerupdate), [`VertexController.add`](dich-vu.md#vertexcontrolleradd), [`VertexController.update`](dich-vu.md#vertexcontrollerupdate) và 1 chỗ khác. Kiểm thử gọi thẳng: `GraphFileImportTest`.*

```java 12
public static Map<String, Object> of(Collection<Vertex> vertices, Collection<Edge> edges) {
    return Map.of(
            "vertices",
            vertices.stream().map(GraphJson::of).toList(),
            "edges",
            edges.stream().map(GraphJson::of).toList());
}
```

- **Dòng 13.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `GraphJson.of (2)`

*Ai gọi: [`GraphJson.of`](#graphjsonof), [`ChangeRecorder.change`](bao-tri.md#changerecorderchange), [`VertexController.vertex`](dich-vu.md#vertexcontrollervertex), [`QueryAnswer.show`](../query/hop-dong.md#queryanswershow), [`ExploreController.SearchResponse.of`](../query/hop-dong.md#explorecontrollersearchresponseof). Kiểm thử gọi thẳng: `OutboxTest`.*

```java 20
public static Map<String, Object> of(Vertex vertex) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", Values.show(vertex.id()));
    view.put("label", vertex.label());
    view.put("properties", properties(vertex));
    return view;
}
```

- **Dòng 21.** `Map<String, Object> view = new LinkedHashMap<>();`: `LinkedHashMap` giữ đúng thứ tự đã thêm, nên JSON luôn có `id` đứng đầu. `HashMap` thì thứ tự lung tung.
- **Dòng 22.** `view.put("id", Values.show(vertex.id()));`: `Values.show` đổi giá trị về dạng JSON đọc được, ví dụ ngày giờ thành chữ.

### `GraphJson.of (3)`

*Ai gọi: [`GraphJson.of`](#graphjsonof), [`ChangeRecorder.change`](bao-tri.md#changerecorderchange), [`EdgeController.edge`](dich-vu.md#edgecontrolleredge), [`QueryAnswer.show`](../query/hop-dong.md#queryanswershow). Kiểm thử gọi thẳng: `OutboxTest`.*

```java 28
public static Map<String, Object> of(Edge edge) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", edge.id().toString());
    view.put("label", edge.label());
    view.put("source", Values.show(edge.source()));
    view.put("target", Values.show(edge.target()));
    view.put("source_label", edge.sourceLabel());
    view.put("target_label", edge.targetLabel());
    view.put("properties", properties(edge));
    return view;
}
```

- **Dòng 30.** `view.put("id", edge.id().toString());`: ID cạnh gồm năm phần, viết thành một chữ. Xem [`EdgeId`](#edgeidjava).

### `GraphJson.properties`

*Ai gọi: [`GraphJson.of`](#graphjsonof-2), [`GraphJson.of`](#graphjsonof-3).*

```java 40
private static Map<String, Object> properties(Element element) {
    Map<String, Object> shown = new LinkedHashMap<>();
    element.properties().forEach((name, value) -> shown.put(name, Values.show(value)));
    return shown;
}
```

- **Dòng 42.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. [`Element.properties`](#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.

## `Ids.java`

*Lớp, 119 dòng, `graphdata/model/Ids.java`.*

Tạo và đọc ID.

Lớp chỉ có hàm `static`, nên hàm khởi tạo để `private`: không ai `new Ids()` được.

**Mượn từ thư viện**

- Ngày giờ: `Instant` (một thời điểm, không tùy múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).

**Dùng của dự án:** [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Values`](../schema/kieu.md#valuesjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 17
public final class Ids {
    private static final int LONGEST = 512;
    private static final char ESCAPE = '`';
    private static final long START = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
    private static final AtomicLong LAST = new AtomicLong();

    private Ids() {}
```

- **Dòng 19.** `private static final char ESCAPE = ''';`: Dấu đánh dấu. Tên người có chứa `>` thì viết thành dấu này rồi tới `>`, để lúc tách không cắt nhầm.
- **Dòng 20.** `private static final long START`: Đếm thời gian từ đầu năm 2026 thay vì 1970, để số nhỏ hơn và dùng được lâu hơn. `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.
- **Dòng 21.** `private static final AtomicLong LAST = new AtomicLong();`: Biến đếm an toàn khi nhiều luồng cùng tăng.

### `Ids.next`

Số tự sinh, luôn tăng. 41 bit đầu là thời gian nên không cần nhớ đã cấp tới đâu; tổng cộng 53 bit để JavaScript đọc được chính xác.

Một số gồm hai phần: thời gian (mili giây) và 12 bit đếm.

```text
| 41 bit thời gian                          | 12 bit |
```

*Ai gọi: [`ProposalWriter.reserve`](../ai/rut-trich.md#proposalwriterreserve), [`OutboxEntry.keep`](bao-tri.md#outboxentrykeep), [`VertexWriter.makeId`](ghi.md#vertexwritermakeid), [`VertexWriter.add`](ghi.md#vertexwriteradd). Kiểm thử gọi thẳng: `IdsTest`.*

```java 29
public static long next() {
    long now = (System.currentTimeMillis() - START) << 12;
    return LAST.updateAndGet(last -> Math.max(last + 1, now));
}
```

- **Dòng 30.** `(System.currentTimeMillis() - START) << 12`: Dịch trái 12 bit là nhân 4096, chừa chỗ cho 4096 số trong cùng một mili giây. `currentTimeMillis` của `System`: giờ hiện tại, tính bằng phần nghìn giây. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 31.** `Math.max(last + 1, now)`: Đồng hồ máy bị chỉnh lùi thì vẫn đi tiếp từ số cũ, không cấp trùng. `max` của `Math`: lấy số lớn hơn.

### `Ids.after`

Từ giờ chỉ cấp những số lớn hơn mọi số đã cấp tới thời điểm này, tính bằng mili giây.

Dùng khi máy phụ lên thay máy chính: phải cấp số lớn hơn mọi số máy kia đã cấp.

*Ai gọi: [`SchemaChangeListener.onLeadershipTaken`](bao-tri.md#schemachangelisteneronleadershiptaken).*

```java 35
public static void after(long time) {
    // Cấp dồn dập thì số chạy trước đồng hồ một chút, nên cộng thêm một giây.
    LAST.accumulateAndGet((time + 1_000 - START) << 12, Math::max);
}
```

- **Dòng 37.** `accumulateAndGet` là "gộp giá trị này vào biến bằng phép `max`", nguyên khối. `1_000` là 1000, dấu gạch chỉ để dễ đọc.

### `Ids.primary`

ID của đỉnh đặt theo khóa chính, ví dụ `1:An`.

*Ai gọi: [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`LabelReader.primaryId`](doc.md#labelreaderprimaryid), [`VertexReader.id`](doc.md#vertexreaderid), [`VertexWriter.makeId`](ghi.md#vertexwritermakeid). Kiểm thử gọi thẳng: `ExtractTest`.*

```java 41
public static String primary(VertexLabel label, Map<String, Object> properties) {
    List<String> values = label.primaryKeys().stream()
            .map(properties::get)
            .map(Values::text)
            .toList();
    check(values.stream().noneMatch(String::isBlank), "Khóa chính của loại '%s' không được để trống", label.name());
    // Một khóa thì để nguyên cho dễ đọc; nhiều khóa thì phải phân biệt được 'a!b' + 'c' với 'a' + 'b!c'.
    String id = label.id() + ":" + (values.size() == 1 ? values.getFirst() : join(values, '!'));
    check(id.length() <= LONGEST, "ID dài quá %d ký tự", LONGEST);
    return id;
}
```

- **Dòng 42.** `List<String> values = label.primaryKeys().stream()`: Lấy tên khóa, đổi thành giá trị, đổi thành chữ.
- **Dòng 44.** [`Values.text`](../schema/kieu.md#valuestext): Dạng chữ, dùng trong ID.
- **Dòng 46.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `noneMatch` của `Stream`: có phải không phần tử nào thỏa không. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 48.** `label.id() + ":"`: Số hiệu loại đứng trước, nên người tên "An" và chi nhánh tên "An" có ID khác nhau.

### `Ids.parse`

ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.

*Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`ProposalValidator.vertex`](../ai/rut-trich.md#proposalvalidatorvertex), [`VertexService.removeVertex`](dich-vu.md#vertexserviceremovevertex), [`LabelReader.behind`](doc.md#labelreaderbehind), [`VertexReader.id`](doc.md#vertexreaderid), [`ReadSession.vertexId`](phien.md#readsessionvertexid) và 3 chỗ khác.*

```java 54
public static Object parse(VertexLabel label, Object id) {
    check(id != null && !id.toString().isBlank(), "Chưa có ID của đỉnh loại '%s'", label.name());
    Object parsed = switch (label.idStrategy()) {
        case PRIMARY_KEY, CUSTOMIZE_STRING -> id.toString();
        case AUTOMATIC, CUSTOMIZE_NUMBER -> Values.parse("ID", DataType.LONG, id);
        case CUSTOMIZE_UUID -> Values.parse("ID", DataType.UUID, id);
    };
    check(id.toString().length() <= LONGEST, "ID dài quá %d ký tự", LONGEST);
    return parsed;
}
```

- **Dòng 56.** `Object parsed = switch (label.idStrategy())`: `switch` ở đây là một **biểu thức**: nó trả ra giá trị. Thiếu một cách đặt ID nào thì không biên dịch được.
- **Dòng 58.** [`Values.parse`](../schema/kieu.md#valuesparse-2): Giá trị đúng kiểu `type`.

### `Ids.mark`

Thêm một chữ ở đầu để biết ID là chữ, số hay UUID.

*Ai gọi: [`EdgeId.toString`](#edgeidtostring).*

```java 66
static String mark(Object id) {
    return switch (id) {
        case Long number -> "L" + number;
        case UUID uuid -> "U" + uuid;
        default -> "S" + id;
    };
}
```

- **Dòng 68.** `case Long number -> "L" + number;`: So theo kiểu và đặt tên luôn. Tên tính năng: *pattern matching for switch*.

### `Ids.unmark`

ID trên địa chỉ web có một chữ cái đứng đầu nói kiểu: `Sabc` là chữ, `L42` là số, `U…` là UUID. Không có nó thì không biết `42` là số hay chữ.

*Ai gọi: [`EdgeId.parse`](#edgeidparse).*

```java 74
static Object unmark(String text) {
    check(text.length() > 1, "ID đỉnh '%s' không đúng dạng", text);
    String id = text.substring(1);
    return switch (text.charAt(0)) {
        case 'S' -> id;
        case 'L' -> Values.parse("ID", DataType.LONG, id);
        case 'U' -> Values.parse("ID", DataType.UUID, id);
        default -> throw bad("ID đỉnh '%s' không đúng dạng", text);
    };
}
```

- **Dòng 76.** `String id = text.substring(1);`: Phần sau chữ cái đầu.
- **Dòng 78.** `case 'S' -> id;`: Là chữ thì dùng nguyên.

### `Ids.join`

Nối các phần lại. Dấu ngăn nằm trong một phần thì được đánh dấu để `split` tách lại đúng.

*Ai gọi: [`EdgeId.toString`](#edgeidtostring), [`EdgeId.sortText`](#edgeidsorttext), [`Ids.primary`](#idsprimary). Kiểm thử gọi thẳng: `IdsTest`.*

```java 86
static String join(List<String> parts, char separator) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < parts.size(); i++) {
        if (i > 0) {
            out.append(separator);
        }
        for (char c : parts.get(i).toCharArray()) {
            if (c == separator || c == ESCAPE) {
                out.append(ESCAPE);
            }
            out.append(c);
        }
    }
    return out.toString();
}
```

- **Dòng 90.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 92.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 93.** `if (c == separator || c == ESCAPE) {`: Chính dấu đánh dấu cũng phải được đánh dấu, nếu không không tách lại được.

### `Ids.split`

*Ai gọi: [`EdgeId.parse`](#edgeidparse). Kiểm thử gọi thẳng: `IdsTest`.*

```java 102
static List<String> split(String text, char separator) {
    List<String> parts = new ArrayList<>();
    StringBuilder part = new StringBuilder();
    for (int i = 0; i < text.length(); i++) {
        char c = text.charAt(i);
        if (c == ESCAPE && i + 1 < text.length()) {
            part.append(text.charAt(++i));
        } else if (c == separator) {
            parts.add(part.toString());
            part.setLength(0);
        } else {
            part.append(c);
        }
    }
    parts.add(part.toString());
    return parts;
}
```

- **Dòng 108.** `part.append(text.charAt(++i));`: Gặp dấu đánh dấu thì lấy nguyên ký tự sau nó. `++i` tăng trước rồi mới dùng, nên bỏ qua luôn ký tự đó ở vòng sau.
- **Dòng 111.** `part.setLength(0);`: Xóa trắng `StringBuilder` để dùng lại, đỡ tạo cái mới.

## `IfExists.java`

*Enum, 11 dòng, `graphdata/model/IfExists.java`.*

Làm gì khi thêm một đỉnh hoặc cạnh đã có sẵn.

Ba câu trả lời cho "đỉnh này đã có rồi thì sao". Màn hình Nhập dữ liệu cho người dùng chọn đúng ba cái này.

### Khai báo

```java 4
public enum IfExists {
    /** Thay toàn bộ thuộc tính. */
    REPLACE,
    /** Giữ nguyên cái đang có. */
    KEEP,
    /** Báo lỗi. */
    FAIL
}
```

## `Merge.java`

*Enum, 84 dòng, `graphdata/model/Merge.java`.*

Gộp giá trị mới vào giá trị đang có của một thuộc tính.

Mỗi giá trị `enum` là một cách gộp. Mẫu thiết kế: *Strategy*, viết bằng `enum` thay cho tám lớp riêng.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

Dùng khi ghi vào một đỉnh **đã có**. Ví dụ `điểm` đang là 5, ghi thêm 3:

| Cách gộp | Kết quả |
|---|---|
| `OVERRIDE` | 3 |
| `SUM` | 8 |
| `BIGGER` | 5 |
| `SMALLER` | 3 |

Với danh sách `[a, b]`, ghi thêm `[b, c]`:

| Cách gộp | Kết quả |
|---|---|
| `UNION` | `[a, b, c]` |
| `INTERSECTION` | `[b]` |
| `APPEND` | `[a, b, b, c]` |
| `ELIMINATE` | `[a]` |

```java 11
public enum Merge {
    /** Lấy giá trị mới. */
    OVERRIDE,
    /** Cộng dồn. */
    SUM,
    /** Giữ giá trị lớn hơn. */
    BIGGER,
    /** Giữ giá trị nhỏ hơn. */
    SMALLER,
    /** Danh sách: gộp lại, bỏ phần tử trùng. */
    UNION,
    /** Danh sách: chỉ giữ phần tử có ở cả hai bên. */
    INTERSECTION,
    /** Danh sách: nối thêm vào cuối. */
    APPEND,
    /** Danh sách: bỏ đi những phần tử có trong giá trị mới. */
    ELIMINATE;
```

- **Dòng 13.** `OVERRIDE,`: Mặc định khi không nói gì.

### `Merge.fits`

Cách gộp này có dùng được với thuộc tính này không.

*Ai gọi: [`Mapping.validate`](../ingest/nap.md#mappingvalidate-2).*

```java 30
public boolean fits(Property property) {
    DataType type = property.dataType();
    return switch (this) {
        case OVERRIDE -> true;
        case SUM ->
            property.single()
                    && switch (type) {
                        case BYTE, INT, LONG, FLOAT, DOUBLE -> true;
                        default -> false;
                    };
        case BIGGER, SMALLER -> property.single() && type != DataType.BLOB;
        case UNION, INTERSECTION, APPEND, ELIMINATE -> !property.single();
    };
}
```

- **Dòng 34.** `case SUM ->`: `switch` lồng trong biểu thức logic. Chỉ số mới cộng được.

### `Merge.adds`

Chạy lại lần nữa với cùng dữ liệu thì ra kết quả khác.

Quan trọng khi nhập dữ liệu dở phải làm lại: cộng dồn hai lần cùng một dòng thì sai số tiền. Bên nhập dữ liệu hỏi hàm này để biết việc nào không được chạy lại tùy tiện.

*Ai gọi: [`Mapping.adds`](../ingest/nap.md#mappingadds).*

```java 46
public boolean adds() {
    return this == SUM || this == APPEND;
}
```

### `Merge.apply`

Hai giá trị đều đã đúng kiểu và không trống. Số cộng lại vượt khoảng của kiểu thì lúc ghi sẽ báo lỗi.

*Ai gọi: [`PropertyMerger.aggregate`](ghi.md#propertymergeraggregate-2), [`PropertyMerger.merge`](ghi.md#propertymergermerge).*

```java 51
public Object apply(Object before, Object after) {
    return switch (this) {
        case OVERRIDE -> after;
        case SUM ->
            before instanceof Double || before instanceof Float
                    ? (Object) (((Number) before).doubleValue() + ((Number) after).doubleValue())
                    : new BigDecimal(before.toString()).add(new BigDecimal(after.toString()));
        case BIGGER -> compare(before, after) >= 0 ? before : after;
        case SMALLER -> compare(before, after) <= 0 ? before : after;
        case UNION -> {
            LinkedHashSet<Object> all = new LinkedHashSet<>((List<?>) before);
            all.addAll((List<?>) after);
            yield new ArrayList<>(all);
        }
        case INTERSECTION ->
            ((List<?>) before).stream().filter(((List<?>) after)::contains).toList();
        case APPEND -> {
            List<Object> all = new ArrayList<>((List<?>) before);
            all.addAll((List<?>) after);
            yield all;
        }
        case ELIMINATE ->
            ((List<?>) before)
                    .stream()
                            .filter(item -> !((List<?>) after).contains(item))
                            .toList();
    };
}
```

- **Dòng 57.** Số nguyên cộng bằng `BigDecimal` để không bị tràn trong im lặng. Hai số `long` lớn cộng nhau bằng dấu `+` sẽ thành số âm mà không báo gì.
- **Dòng 61.** Bỏ phần tử trùng mà vẫn giữ thứ tự cũ.
- **Dòng 66.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `Merge.compare`

*Ai gọi: [`Merge.apply`](#mergeapply).*

```java 80
@SuppressWarnings("unchecked")
private static int compare(Object before, Object after) {
    return ((Comparable<Object>) before).compareTo(after);
}
```

- **Dòng 80.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.

## `Operator.java`

*Enum, 19 dòng, `graphdata/model/Operator.java`.*

Cách so sánh trong một điều kiện tìm kiếm.

Muốn thêm phép so mới thì bắt đầu ở đây. Trình biên dịch sẽ chỉ ra mọi `switch` cần viết thêm, vì chúng không có nhánh `default`.

### Khai báo

```java 4
public enum Operator {
    EQ,
    NEQ,
    GT,
    GTE,
    LT,
    LTE,
    /** Nhỏ hơn giá trị thứ nhất hoặc lớn hơn giá trị thứ hai. */
    OUTSIDE,
    /** Bằng một trong các giá trị. */
    IN,
    /** Danh sách hoặc tập hợp có chứa giá trị. */
    CONTAINS,
    /** Chữ có chứa mọi từ, không phân biệt hoa thường và dấu. */
    SEARCH
}
```

## `ResultSlice.java`

*Record, 10 dòng, `graphdata/model/ResultSlice.java`.*

Một phần của một kết quả lớn.

Ví dụ: hỏi 100 đỉnh đầu, nhận về 100 đỉnh và `next` là `"0.AbC"`. Lần sau gửi lại đúng chữ đó để lấy 100 đỉnh kế tiếp.

- `next`: chỗ để đọc tiếp, null là đã hết

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 10
public record ResultSlice<T>(List<T> items, String next) {}
```

## `Search.java`

*Record, 18 dòng, `graphdata/model/Search.java`.*

Tìm đỉnh hoặc cạnh thỏa mọi điều kiện.

- `labels`: tên các loại cần tìm, rỗng là mọi loại

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 10
public record Search(List<String> labels, List<Condition> conditions) {
```

### `Search.all`

*Ai gọi: [`GraphLoader.loadVertices`](../algorithm/may-toan-do-thi.md#graphloaderloadvertices), [`GraphLoader.loadEdges`](../algorithm/may-toan-do-thi.md#graphloaderloadedges), [`ExploreService.browseVertices`](../query/hop-dong.md#exploreservicebrowsevertices), [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2), [`GremlinGraph.vertices`](../query/gremlin.md#gremlingraphvertices), [`GremlinGraph.edges`](../query/gremlin.md#gremlingraphedges). Kiểm thử gọi thẳng: `Company`, `ProposalWriterTest`, `ElementTest`, `SchemaJobsTest` và 4 lớp khác.*

```java 11
public static Search all() {
    return new Search(List.of(), List.of());
}
```

### `Search.label`

*Ai gọi: [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`TypedGraph.edges`](../algorithm/giong-nhau.md#typedgraphedges), [`ExploreService.browseVertices`](../query/hop-dong.md#exploreservicebrowsevertices), [`CypherSchemaCheck.belongs`](../query/cu-phap.md#cypherschemacheckbelongs) và 4 chỗ khác. Kiểm thử gọi thẳng: `ProposalWriterTest`, `ExtractTest`, `PermissionTest`, `ElementTest` và 10 lớp khác.*

```java 15
public static Search label(String label, Condition... conditions) {
    return new Search(List.of(label), List.of(conditions));
}
```

- **Dòng 15.** `Condition... conditions`: Ba chấm: gọi với không, một hay nhiều điều kiện đều được. Bên trong nó là một mảng. `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.

## `SearchEstimate.java`

*Record, 12 dòng, `graphdata/model/SearchEstimate.java`.*

Tìm theo một số điều kiện thì phải đọc chừng nào. Dùng để so các cách tìm với nhau trước khi đọc thật.

Ví dụ: tìm người tên An bằng khóa chính thì `key` là true và `rows` là 1. Tìm theo tuổi mà không có chỉ mục thì `index` là null và `rows` là số người.

- `index`: chỉ mục sẽ được dùng, null nếu phải đọc hết cả loại
- `key`: điều kiện nói rõ mọi khóa chính nên tính ra ngay được ID
- `rows`: khoảng bao nhiêu dòng phải đọc

**Dùng của dự án:** [`Index`](../schema/kieu.md#indexjava).

### Khai báo

```java 12
public record SearchEstimate(Index index, boolean key, long rows) {}
```

## `Vertex.java`

*Record, 6 dòng, `graphdata/model/Vertex.java`.*

Một `record` ba trường. `equals`, `hashCode`, `toString` do Java tự viết.

- `id`: String, Long hoặc UUID, tùy cách đặt ID của loại đỉnh

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
public record Vertex(Object id, String label, Map<String, Object> properties) implements Element {}
```

- **Dòng 6.** `implements`: [`Element`](#elementjava) (Đỉnh hoặc cạnh).

# Vector và tìm mục giống

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 12 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ActivityFeatures.java`](#activityfeaturesjava) | Lớp | Mỗi đỉnh hoạt động nhiều ít ra sao: với từng loại quan hệ, nó có bao nhiêu cạnh và số ghi trên cạnh trung bình là bao nhiêu. |
| [`CategoryColumn.java`](#categorycolumnjava) | Lớp | Giá trị của một thuộc tính chỉ có vài lựa chọn, như giới tính hay nghề nghiệp, của mọi đỉnh cùng loại. |
| [`Embedding.java`](#embeddingjava) | Bean | Tính cho mỗi đỉnh một vector nói lên nó quan hệ với ai, hoạt động ra sao và có đặc điểm gì, để tìm được đỉnh giống nhau. |
| [`EmbeddingLayout.java`](#embeddinglayoutjava) | Record | Các vector xếp ra sao trong kết quả. |
| [`FastRp.java`](#fastrpjava) | Lớp | FastRP (Fast Random Projection): mỗi đỉnh nhận một dấu riêng ngẫu nhiên, rồi vector của một đỉnh là tổng các dấu của những đỉnh quanh nó, gần thì nhiều, xa thì ít. |
| [`NumberColumn.java`](#numbercolumnjava) | Record | Giá trị của một thuộc tính số, hoặc thời điểm, của mọi đỉnh hay mọi cạnh cùng loại. |
| [`TypedGraph.java`](#typedgraphjava) | Lớp | Cả đồ thị trong bộ nhớ, còn giữ loại và thuộc tính của từng đỉnh, từng cạnh. |
| [`SimilarityAspect.java`](#similarityaspectjava) | Enum | Giống nhau về mặt nào. |
| [`SimilarityScorer.java`](#similarityscorerjava) | Lớp | Chấm các vector khác giống vector này tới đâu: mỗi mặt một điểm từ 0 tới 1, điểm chung là trung bình các mặt. |
| [`SimilarResult.java`](#similarresultjava) | Record | Các đỉnh giống một đỉnh cho trước. |
| [`SimilarSearch.java`](#similarsearchjava) | Lớp | Một lần tìm đỉnh giống một đỉnh cho trước: chấm điểm mọi đỉnh cùng loại, rồi nói rõ những đỉnh đứng đầu giống ở đâu. |
| [`VertexProfile.java`](#vertexprofilejava) | Lớp | Một đỉnh cùng đồ của nó làm gì và với ai, đọc thẳng từ đồ thị. |

## `ActivityFeatures.java`

*Lớp, 69 dòng, `algorithm/olap/embedding/ActivityFeatures.java`.*

Mỗi đỉnh hoạt động nhiều ít ra sao: với từng loại quan hệ, nó có bao nhiêu cạnh và số ghi trên cạnh trung bình là bao nhiêu. Việc của những thứ nó làm chủ được kể cho nó, nên số tiền chuyển đi từ mọi tài khoản của một người là của người đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Objects` (so sánh, kiểm null an toàn).
- Hàm truyền như giá trị: `IntUnaryOperator` (số nguyên vào, số nguyên ra).

**Dùng của dự án:** [`TypedGraph.Kind`](#typedgraphjava), [`TypedGraph.Relation`](#typedgraphjava).

### Khai báo

```java 16
final class ActivityFeatures {
    private ActivityFeatures() {}
```

### `ActivityFeatures.of`

Các cột của những đỉnh loại này.

*Ai gọi: [`Embedding.run`](#embeddingrun).*

```java 20
static List<byte[]> of(TypedGraph graph, Kind kind) {
    List<NumberColumn> columns = new ArrayList<>();
    for (Relation relation : graph.relations) {
        for (TypedGraph.End end : relation.ends()) {
            if (end.kind() == kind) {
                add(columns, relation, kind.size(), edge -> end.vertices()[edge] - kind.first());
            } else if (graph.owns(kind, end.kind())) {
                add(columns, relation, kind.size(), edge -> place(graph, kind, end.vertices()[edge]));
            }
        }
    }
    for (Kind owned : graph.kinds) {
        if (!graph.owns(kind, owned)) {
            continue;
        }
        for (NumberColumn numberColumn : owned.numbers()) {
            if (!numberColumn.even()) {
                columns.add(numberColumn.mean(kind.size(), i -> place(graph, kind, owned.first() + i)));
            }
        }
    }
    // Chuyến đi nào cũng có đúng một nơi đi và một nơi đến, nên ba cột đếm giống hệt nhau. Giữ một, để một việc
    // không được tính ba lần.
    List<byte[]> different = new ArrayList<>();
    columns.stream()
            .map(NumberColumn::standard)
            .filter(Objects::nonNull)
            .filter(column -> different.stream().noneMatch(known -> Arrays.equals(known, column)))
            .forEach(different::add);
    return different;
}
```

- **Dòng 22.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 25.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 26.** `else if (graph.owns(kind, end.kind()))`: Tài khoản chuyển tiền thì tính cho chủ tài khoản.
- **Dòng 33.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 37.** [`NumberColumn.mean`](#numbercolumnmean): Trung bình của các giá trị rơi vào cùng một chỗ.
- **Dòng 44.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 45.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`NumberColumn.standard`](#numbercolumnstandard): Đưa về cùng một thước đo với mọi cột khác (z-score): 0 là trung bình, `EmbeddingLayout.UNIT` là lệch một độ lệch chuẩn. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 46.** `nonNull` của `Objects`: khác null.
- **Dòng 47.** Bỏ cột trùng hệt. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `noneMatch` của `Stream`: có phải không phần tử nào thỏa không. `equals` của `Arrays`: so hai mảng theo từng phần tử.
- **Dòng 48.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `ActivityFeatures.place`

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof).*

```java 52
private static int place(TypedGraph graph, Kind kind, int vertex) {
    return graph.owner[vertex] < 0 ? -1 : graph.owner[vertex] - kind.first();
}
```

- **Dòng 53.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `ActivityFeatures.add`

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof).*

```java 56
private static void add(List<NumberColumn> columns, Relation relation, int size, IntUnaryOperator place) {
    double[] count = new double[size];
    for (int edge = 0; edge < relation.size(); edge++) {
        int at = place.applyAsInt(edge);
        if (at >= 0) {
            count[at]++;
        }
    }
    columns.add(new NumberColumn(relation.name(), false, count));
    relation.numbers().stream()
            .filter(numberColumn -> !numberColumn.even())
            .forEach(numberColumn -> columns.add(numberColumn.mean(size, place)));
}
```

- **Dòng 57.** `new kiểu[n]`: tạo mảng `n` ô.

## `CategoryColumn.java`

*Lớp, 38 dòng, `algorithm/olap/embedding/CategoryColumn.java`.*

Giá trị của một thuộc tính chỉ có vài lựa chọn, như giới tính hay nghề nghiệp, của mọi đỉnh cùng loại. Mỗi lựa chọn được đánh một số, 0 là không có.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 12
final class CategoryColumn {
    /** Nhiều lựa chọn hơn thế này thì là tên, địa chỉ hay ghi chú, có trùng nhau cũng không nói lên điều gì. */
    private static final int MOST = 30;

    final String property;
    final byte[] codes;
    private final Map<Object, Byte> known = new HashMap<>();
```

- **Dòng 14.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 18.** `known`: bảng tra từ khóa ra giá trị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `CategoryColumn (tạo)`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices).*

```java 20
CategoryColumn(String property, int size) {
    this.property = property;
    this.codes = new byte[size];
}
```

- **Dòng 21.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `CategoryColumn.fits`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices).*

```java 25
static boolean fits(Property property) {
    return property.single() && (property.dataType() == DataType.TEXT || property.dataType() == DataType.BOOLEAN);
}
```

### `CategoryColumn.set`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices).*

```java 29
void set(int at, Object value) {
    if (value != null && known.size() <= MOST) {
        codes[at] = known.computeIfAbsent(value, _ -> (byte) (known.size() + 1));
    }
}
```

- **Dòng 31.** `_ -> (byte) (known.size() + 1)`: Giá trị mới gặp nhận số kế tiếp. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `CategoryColumn.useful`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices).*

```java 35
boolean useful() {
    return known.size() > 1 && known.size() <= MOST;
}
```

## `Embedding.java`

*Bean, 94 dòng, `algorithm/olap/embedding/Embedding.java`.*

Tính cho mỗi đỉnh một vector nói lên nó quan hệ với ai, hoạt động ra sao và có đặc điểm gì, để tìm được đỉnh giống nhau. Xem `EmbeddingLayout`.

Biến mỗi đỉnh thành một dãy số (*vector*), sao cho hai đỉnh giống nhau thì hai dãy gần nhau. Đây là cách máy so sánh những thứ không so trực tiếp được.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`TypedGraph.Kind`](#typedgraphjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 24
@Component
class Embedding implements GlobalAlgorithm.Group {
```

- **Dòng 24.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** `implements`: `GlobalAlgorithm.Group`.
- **Dòng 46.** `json`: đọc và viết JSON.
- **Dòng 48.** Hàm tạo. Không chỗ nào trong dự án viết `new` cho lớp này: Spring gọi hàm tạo và tự đưa vào từng thứ nó cần. Cách này gọi là *dependency injection*. Kiểm thử thì tự đưa vào đồ giả.

### `Embedding.Columns`

Các cột của những đỉnh cùng loại.

```java 27
private record Columns(List<byte[]> activity, List<byte[]> numbers, List<byte[]> choices) {
```

- **Dòng 27.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Embedding.Columns.describe`

*Ai gọi: [`Embedding.run`](#embeddingrun).*

```java 28
EmbeddingLayout.Kind describe(Kind kind) {
    return new EmbeddingLayout.Kind(
            kind.name(), kind.first() + 1L, kind.size(), activity.size(), numbers.size(), choices.size());
}
```

### `Embedding.Columns.vector`

*Ai gọi: [`Embedding.run`](#embeddingrun).*

```java 33
byte[] vector(byte[] relations, int at) {
    byte[] vector = new byte[EmbeddingLayout.RELATIONS + activity.size() + numbers.size() + choices.size()];
    System.arraycopy(relations, 0, vector, 0, EmbeddingLayout.RELATIONS);
    int next = EmbeddingLayout.RELATIONS;
    for (List<byte[]> part : List.of(activity, numbers, choices)) {
        for (byte[] column : part) {
            vector[next++] = column[at];
        }
    }
    return vector;
}
```

- **Dòng 35.** Ghép ba phần nối đuôi nhau thành một mảng byte. `arraycopy` của `System`: chép một khúc mảng sang mảng khác.
- **Dòng 37.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `Embedding.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 52
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of(AlgorithmResults.VECTORS, this::run);
}
```

- **Dòng 52.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 54.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `Embedding.run`

*Ai gọi: [`Embedding.algorithms`](#embeddingalgorithms).*

```java 57
private AlgorithmOutcome run(AlgorithmRun algorithmRun) {
    TypedGraph graph = TypedGraph.load(algorithmRun);
    byte[][] relations = FastRp.of(algorithmRun, graph);
    List<Columns> columns = new ArrayList<>();
    for (Kind kind : graph.kinds) {
        algorithmRun.alive();
        List<byte[]> numbers = kind.numbers().stream()
                .map(NumberColumn::standard)
                .filter(Objects::nonNull)
                .toList();
        columns.add(new Columns(
                ActivityFeatures.of(graph, kind),
                numbers,
                kind.choices().stream()
                        .map(categoryColumn -> categoryColumn.codes)
                        .toList()));
    }
    List<EmbeddingLayout.Kind> kinds = IntStream.range(0, columns.size())
            .mapToObj(k -> columns.get(k).describe(graph.kinds.get(k)))
            .toList();
    Row layout = new Row(
            null, json.writeValueAsString(new EmbeddingLayout(LocalDateTime.now(), kinds, graph.ownerships)));
    Stream<Row> vectors = IntStream.range(0, columns.size()).boxed().flatMap(k -> {
        Kind kind = graph.kinds.get(k);
        return IntStream.range(0, kind.size())
                .mapToObj(at -> new Row(
                        graph.ids[kind.first() + at], columns.get(k).vector(relations[kind.first() + at], at)));
    });
    return AlgorithmOutcome.rows(
                    false, Stream.concat(Stream.of(layout), vectors).iterator())
            .with("vertices", graph.size())
            .with(
                    "owned",
                    graph.ownerships.stream()
                            .map(EmbeddingLayout.Ownership::label)
                            .collect(Collectors.joining(", ")));
}
```

- **Dòng 59.** [`FastRp.of`](#fastrpof): Vector của từng đỉnh.
- **Dòng 62.** [`AlgorithmRun.alive`](may-toan-do-thi.md#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 64.** [`NumberColumn.standard`](#numbercolumnstandard): Đưa về cùng một thước đo với mọi cột khác (z-score): 0 là trung bình, `EmbeddingLayout.UNIT` là lệch một độ lệch chuẩn.
- **Dòng 66.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 68.** [`ActivityFeatures.of`](#activityfeaturesof): Các cột của những đỉnh loại này.
- **Dòng 74.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 75.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng.
- **Dòng 77.** `Row layout = new Row(`: Dòng số 0 là bản mô tả, để người đọc biết cột nào là gì.
- **Dòng 78.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 79.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. `boxed` của `IntStream`: đổi `int` thành `Integer` để bỏ vào danh sách được. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 86.** `concat` của `Stream`: nối hai dòng phần tử. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 87.** [`TypedGraph.size`](#typedgraphsize): Số đỉnh thật sự đọc được.
- **Dòng 92.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `Embedding.json`

```java 46
private final JsonMapper json;
```

### `Embedding.Embedding`

```java 48
Embedding(JsonMapper json) {
    this.json = json;
}
```

## `EmbeddingLayout.java`

*Record, 36 dòng, `algorithm/olap/embedding/EmbeddingLayout.java`.*

Các vector xếp ra sao trong kết quả. Dòng 0 của kết quả là chính bản mô tả này viết bằng JSON, mỗi dòng sau là vector
của một đỉnh, gồm ba phần:
- quan hệ, dài `RELATIONS`: hai đỉnh quanh mình có cùng những đỉnh khác thì hai vector cùng hướng
- hoạt động: mỗi số là một cột, `UNIT` là một độ lệch chuẩn
- đặc điểm: các cột như trên, rồi tới những thuộc tính có vài lựa chọn

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 17
public record EmbeddingLayout(
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime computedAt,
        List<Kind> kinds,
        List<Ownership> ownerships) {
    public static final int RELATIONS = 256;
    public static final int UNIT = 32;
```

- **Dòng 18.** [`@JsonFormat`](../annotation.md#jsonformat) Viết theo mẫu `yyyy-MM-dd'T'HH:mm:ss`.
- **Dòng 22.** `public static final int UNIT = 32;`: Một byte chứa được -127 tới 127. Lệch một độ lệch chuẩn là 32, nên chứa được tới gần 4 độ lệch chuẩn.

### `EmbeddingLayout.Kind`

Đỉnh cùng loại nằm liền nhau và có vector dài như nhau.

- `first`: dòng đầu tiên của loại này
- `activity`: số cột của phần hoạt động
- `numbers`: số cột của phần đặc điểm
- `choices`: số thuộc tính có vài lựa chọn

```java 32
public record Kind(String label, long first, int size, int activity, int numbers, int choices) {}
```

### `EmbeddingLayout.Ownership`

Mỗi đỉnh loại `label` thuộc về một đỉnh loại `owner`, theo cạnh loại `relation`.

Ví dụ: `tai_khoan` thuộc về `nguoi` theo cạnh `mo_tai_khoan`.

```java 35
public record Ownership(String label, String relation, String owner) {}
```

## `FastRp.java`

*Lớp, 183 dòng, `algorithm/olap/embedding/FastRp.java`.*

FastRP (Fast Random Projection): mỗi đỉnh nhận một dấu riêng ngẫu nhiên, rồi vector của một đỉnh là tổng các dấu của những đỉnh quanh nó, gần thì nhiều, xa thì ít. Hai đỉnh quanh mình có cùng những đỉnh khác thì được tổng gần như nhau, dù không nối với nhau.

Ở đây mỗi đỉnh và chủ của nó coi như đứng cùng một chỗ, xem `TypedGraph`. Nhờ vậy hai người cùng gọi tới một người chỉ cách người đó một bước, thay vì phải đi qua hai số điện thoại.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `SplittableRandom` (ngẫu nhiên nhanh, tách được cho nhiều luồng).

**Dùng của dự án:** [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava).

### Khai báo

```java 15
final class FastRp {
    /** Đi mấy bước, và mỗi bước đáng bao nhiêu. */
    private static final double[] STEPS = {1, 1, 0.5};

    private static final int SIZE = EmbeddingLayout.RELATIONS;
    /** Dấu riêng của một đỉnh là chừng này số 1 hoặc -1 nằm rải rác, còn lại là 0. */
    private static final int MARKS = 8;
```

### `FastRp.Near`

Hàng xóm của mọi đỉnh, như `AdjacencyArray`, nhưng mỗi hàng xóm chỉ có một ô.

- `times`: nối với hàng xóm đó bao nhiêu lần

```java 29
private record Near(int[] start, int[] to, int[] times) {
```

### `FastRp.Near.degree`

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 30
int degree(int vertex) {
    return start[vertex + 1] - start[vertex];
}
```

### `FastRp.Pair`

```java 35
@FunctionalInterface
private interface Pair {
    void of(int one, int other);
}
```

- **Dòng 35.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 36.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 37.** `of`. Ai gọi: [`FastRp.pair`](#fastrppair).

### `FastRp.of`

Vector của từng đỉnh.

*Ai gọi: [`Embedding.run`](#embeddingrun).*

```java 43
static byte[][] of(AlgorithmRun algorithmRun, TypedGraph graph) {
    Near near = near(graph);
    int size = graph.size();
    byte[][][] steps = new byte[STEPS.length][size][];
    float[][] lengths = new float[STEPS.length][size];
    for (int step = 0; step < STEPS.length; step++) {
        byte[][] now = steps[step];
        byte[][] before = step == 0 ? null : steps[step - 1];
        float[] length = lengths[step];
        float[] lengthBefore = step == 0 ? null : lengths[step - 1];
        algorithmRun.each(size, vertex -> {
            float[] sum = new float[SIZE];
            for (int i = near.start[vertex]; i < near.start[vertex + 1]; i++) {
                int other = near.to[i];
                // Đỉnh mà ai cũng nối tới, như một thành phố lớn, nói lên ít hơn. Nối nhiều lần thì thân hơn, nhưng
                // không thân gấp bấy nhiêu lần.
                double weight = Math.log1p(near.times[i]) / Math.sqrt(near.degree(other));
                if (before == null) {
                    mark(other, (float) weight, sum);
                } else {
                    add(before[other], (float) (weight / lengthBefore[other]), sum);
                }
            }
            now[vertex] = pack(sum);
            length[vertex] = length(now[vertex]);
        });
        algorithmRun.progress(step + 1L, STEPS.length + 1L);
    }
    byte[][] all = new byte[size][];
    algorithmRun.each(size, vertex -> {
        float[] sum = new float[SIZE];
        for (int step = 0; step < STEPS.length; step++) {
            add(steps[step][vertex], (float) (STEPS[step] / lengths[step][vertex]), sum);
        }
        all[vertex] = pack(sum);
    });
    return all;
}
```

- **Dòng 45.** [`TypedGraph.size`](#typedgraphsize): Số đỉnh thật sự đọc được.
- **Dòng 53.** `algorithmRun.each(size, vertex -> {`: Mỗi bước, vector của một đỉnh là tổng vector bước trước của hàng xóm. Ba bước là nhìn xa ba bước.
- **Dòng 59.** `sqrt` của `Math`: căn bậc hai.
- **Dòng 66.** [`FastRp.pack`](#fastrppack): Chỉ hướng của vector là quan trọng, nên kéo dài hay co lại cho vừa khoảng của `byte`.
- **Dòng 69.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

### `FastRp.near`

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 82
private static Near near(TypedGraph graph) {
    int size = graph.size();
    int[] start = new int[size + 1];
    pairs(graph, (one, other) -> {
        start[one + 1]++;
        start[other + 1]++;
    });
    for (int v = 0; v < size; v++) {
        start[v + 1] += start[v];
    }
    int[] next = Arrays.copyOf(start, size);
    int[] to = new int[start[size]];
    pairs(graph, (one, other) -> {
        to[next[one]++] = other;
        to[next[other]++] = one;
    });
    int[] times = new int[to.length];
    int at = 0;
    for (int v = 0; v < size; v++) {
        int from = start[v];
        int end = v + 1 < size ? next[v] : to.length;
        Arrays.sort(to, from, end);
        start[v] = at;
        for (int i = from; i < end; i++) {
            if (at == start[v] || to[at - 1] != to[i]) {
                to[at++] = to[i];
            }
            times[at - 1]++;
        }
    }
    start[size] = at;
    return new Near(start, Arrays.copyOf(to, at), Arrays.copyOf(times, at));
}
```

- **Dòng 85.** [`FastRp.pairs`](#fastrppairs): Mọi cặp hàng xóm.
- **Dòng 92.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `FastRp.pairs`

Mọi cặp hàng xóm. Một cạnh nối hai đỉnh, và nối cả chủ của chúng.

Đi qua mọi cạnh và gọi `pair` cho hai đầu. Phần thêm vào là chuyện "chủ": nếu tài khoản thuộc về An thì cạnh của tài khoản cũng được tính cho An.

*Ai gọi: [`FastRp.near`](#fastrpnear).*

```java 117
private static void pairs(TypedGraph graph, Pair pair) {
    for (TypedGraph.Relation relation : graph.relations) {
        for (int edge = 0; edge < relation.size(); edge++) {
            int source = relation.source().vertices()[edge];
            int target = relation.target().vertices()[edge];
            int sourceOwner = graph.owner[source];
            int targetOwner = graph.owner[target];
            pair(source, target, pair);
            if (sourceOwner != target) {
                pair(sourceOwner, target, pair);
            }
            if (targetOwner != source) {
                pair(source, targetOwner, pair);
            }
            if (sourceOwner != target && targetOwner != source) {
                pair(sourceOwner, targetOwner, pair);
            }
        }
    }
}
```

- **Dòng 120.** `int source = relation.source().vertices()[edge];`: Mỗi quan hệ cất hai mảng số: đầu và cuối của cạnh thứ `edge`.
- **Dòng 122.** `int sourceOwner = graph.owner[source];`: Chủ của đỉnh, `-1` là không có. Hàm `pair` ở dưới tự bỏ qua số âm.
- **Dòng 125.** `if (sourceOwner != target) {`: Bỏ qua khi chủ chính là đầu kia, vì một đỉnh không tự ghép với mình.

### `FastRp.pair`

*Ai gọi: [`FastRp.pairs`](#fastrppairs).*

```java 138
private static void pair(int one, int other, Pair pair) {
    if (one >= 0 && other >= 0 && one != other) {
        pair.of(one, other);
    }
}
```

### `FastRp.mark`

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 144
private static void mark(int vertex, float weight, float[] sum) {
    SplittableRandom random = new SplittableRandom(vertex);
    for (int i = 0; i < MARKS; i++) {
        int bits = random.nextInt();
        sum[(bits >>> 1) % SIZE] += (bits & 1) == 0 ? weight : -weight;
    }
}
```

- **Dòng 145.** `SplittableRandom random = new SplittableRandom(vertex);`: Dấu riêng sinh ra từ số thứ tự, nên không phải lưu.
- **Dòng 148.** Một số ngẫu nhiên dùng cho hai việc: bit cuối chọn dấu cộng hay trừ, phần còn lại chọn ô. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

### `FastRp.add`

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 152
private static void add(byte[] vector, float weight, float[] sum) {
    if (!Float.isFinite(weight)) {
        return;
    }
    for (int i = 0; i < SIZE; i++) {
        sum[i] += weight * vector[i];
    }
}
```

### `FastRp.pack`

Chỉ hướng của vector là quan trọng, nên kéo dài hay co lại cho vừa khoảng của `byte`.

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 162
private static byte[] pack(float[] sum) {
    float most = 0;
    for (float value : sum) {
        most = Math.max(most, Math.abs(value));
    }
    byte[] packed = new byte[SIZE];
    if (most > 0) {
        for (int i = 0; i < SIZE; i++) {
            packed[i] = (byte) Math.round(sum[i] * Byte.MAX_VALUE / most);
        }
    }
    return packed;
}
```

- **Dòng 165.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 170.** `(byte) Math.round(sum[i] * Byte.MAX_VALUE / most)`: Mỗi số chỉ còn 1 byte thay vì 4. Một triệu đỉnh từ 1 GB xuống 256 MB, mà hướng của vector gần như không đổi.

### `FastRp.length`

*Ai gọi: [`FastRp.of`](#fastrpof).*

```java 176
private static float length(byte[] vector) {
    int sum = 0;
    for (byte value : vector) {
        sum += value * value;
    }
    return (float) Math.sqrt(sum);
}
```

### `FastRp.FastRp`

```java 40
private FastRp() {}
```

## `NumberColumn.java`

*Record, 87 dòng, `algorithm/olap/embedding/NumberColumn.java`.*

Giá trị của một thuộc tính số, hoặc thời điểm, của mọi đỉnh hay mọi cạnh cùng loại. `Double.NaN` là không có.

- `even`: giá trị trải đều, như ngày sinh. Còn lại, như số tiền, thì gấp đôi mới đáng kể chứ hơn nhau vài đồng thì không

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneOffset` (độ lệch so với giờ gốc).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).
- Hàm truyền như giá trị: `IntUnaryOperator` (số nguyên vào, số nguyên ra).

**Dùng của dự án:** [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 16
record NumberColumn(String property, boolean even, double[] values) {
```

### `NumberColumn.fits`

*Ai gọi: [`TypedGraph.columns`](#typedgraphcolumns).*

```java 17
static boolean fits(Property property) {
    return property.single() && property.dataType().ordered();
}
```

- **Dòng 18.** [`PropertyKey.DataType.ordered`](../schema/kieu.md#propertykeydatatypeordered): Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".

### `NumberColumn.of`

*Ai gọi: [`TypedGraph.columns`](#typedgraphcolumns).*

```java 21
static NumberColumn of(Property property, int size) {
    double[] values = new double[size];
    Arrays.fill(values, Double.NaN);
    return new NumberColumn(property.name(), property.dataType() == DataType.DATE, values);
}
```

- **Dòng 23.** `fill` của `Arrays`: điền một giá trị vào cả mảng.

### `NumberColumn.set`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices), [`TypedGraph.edges`](#typedgraphedges).*

```java 27
void set(int at, Object value) {
    if (value instanceof Number number) {
        values[at] = number.doubleValue();
    } else if (value instanceof LocalDateTime time) {
        values[at] = time.toEpochSecond(ZoneOffset.UTC);
    }
}
```

- **Dòng 28.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `NumberColumn.mean`

Trung bình của các giá trị rơi vào cùng một chỗ. @param place chỗ của từng giá trị, số âm là bỏ qua

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof), [`ActivityFeatures.add`](#activityfeaturesadd). Kiểm thử gọi thẳng: `NumberColumnTest`.*

```java 36
NumberColumn mean(int size, IntUnaryOperator place) {
    double[] sum = new double[size];
    int[] count = new int[size];
    for (int i = 0; i < values.length; i++) {
        if (Double.isNaN(values[i])) {
            continue;
        }
        int at = place.applyAsInt(i);
        if (at < 0) {
            continue;
        }
        sum[at] += values[i];
        count[at]++;
    }
    for (int i = 0; i < size; i++) {
        sum[i] /= count[i];
    }
    return new NumberColumn(property, even, sum);
}
```

- **Dòng 51.** `sum[i] /= count[i]`: Chia `double` cho 0 ra `NaN`, đúng với quy ước "không có giá trị", nên không cần kiểm.

### `NumberColumn.standard`

Đưa về cùng một thước đo với mọi cột khác (z-score): 0 là trung bình, `EmbeddingLayout.UNIT` là lệch một độ lệch chuẩn. Không có giá trị thì coi như trung bình.

- Trả về: null nếu ai cũng như ai, cột không giúp phân biệt được gì

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof), [`Embedding.run`](#embeddingrun). Kiểm thử gọi thẳng: `NumberColumnTest`.*

```java 62
byte[] standard() {
    double[] scaled = even
            ? values
            : Arrays.stream(values)
                    .map(value -> Math.signum(value) * Math.log1p(Math.abs(value)))
                    .toArray();
    double mean = Arrays.stream(scaled)
            .filter(value -> !Double.isNaN(value))
            .average()
            .orElse(0);
    double spread = Math.sqrt(Arrays.stream(scaled)
            .filter(value -> !Double.isNaN(value))
            .map(value -> (value - mean) * (value - mean))
            .average()
            .orElse(0));
    if (spread <= 1e-9 * Math.abs(mean)) {
        return null;
    }
    byte[] standard = new byte[scaled.length];
    for (int i = 0; i < scaled.length; i++) {
        double units = Math.rint((scaled[i] - mean) / spread * EmbeddingLayout.UNIT);
        standard[i] = (byte) (Double.isNaN(units) ? 0 : Math.clamp(units, -Byte.MAX_VALUE, Byte.MAX_VALUE));
    }
    return standard;
}
```

- **Dòng 65.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.
- **Dòng 66.** `Math.signum(value) * Math.log1p(Math.abs(value))`: Lấy logarit: 1 triệu và 2 triệu khác nhau như 1 tỷ và 2 tỷ. Không lấy thì vài người giàu làm mọi người khác trông như nhau.
- **Dòng 83.** `clamp` của `Math`: ép số vào giữa hai mốc.

## `TypedGraph.java`

*Lớp, 258 dòng, `algorithm/olap/embedding/TypedGraph.java`.*

Cả đồ thị trong bộ nhớ, còn giữ loại và thuộc tính của từng đỉnh, từng cạnh. Đỉnh cùng loại được đánh số liền nhau.

Có những đỉnh chỉ là đồ của một đỉnh khác: số điện thoại, tài khoản, chuyến đi của một người. Cuộc gọi nối hai số điện thoại, nhưng điều đáng biết là hai người gọi cho nhau. Vì vậy mỗi đỉnh như thế có một chủ (`owner`), và mọi việc của nó được kể cho cả chủ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `BitSet` (dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Property`](../schema/kieu.md#propertyjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 30
final class TypedGraph {
    /** Ước lượng bộ nhớ cho mỗi đỉnh, mỗi cạnh, gồm cả phần để tính. */
    private static final long PER_VERTEX = 1500;

    private static final long PER_EDGE = 100;
    /** Mỗi cạnh có thể thành tám ô trong danh sách hàng xóm, và cả danh sách phải nằm vừa một mảng. */
    private static final int MOST = 250_000_000;
    /**
     * Một chủ có trung bình nhiều đồ hơn thế này thì không phải là chủ, mà là nơi chốn hay nhóm: cả trăm người ở một
     * tỉnh.
     */
    private static final int FEW = 10;
```

- **Dòng 41.** `private static final int FEW = 10;`: Ranh giới giữa "đồ của tôi" và "nơi tôi ở".
- **Dòng 77.** `kinds`: danh sách có thứ tự.

### `TypedGraph.Kind`

- `first`: số thứ tự của đỉnh đầu tiên thuộc loại này

```java 44
record Kind(String name, int first, int size, List<NumberColumn> numbers, List<CategoryColumn> choices) {}
```

### `TypedGraph.End`

Một đầu của một loại cạnh.

- `vertices`: đỉnh ở đầu này của từng cạnh
- `distinct`: trong đó có bao nhiêu đỉnh khác nhau

```java 52
record End(Kind kind, int[] vertices, int distinct) {
```

### `TypedGraph.End (tạo)`

*Ai gọi: [`TypedGraph.edges`](#typedgraphedges).*

```java 53
End(Kind kind, int[] vertices) {
    this(
            kind,
            vertices,
            Arrays.stream(vertices)
                    .collect(BitSet::new, BitSet::set, BitSet::or)
                    .cardinality());
}
```

- **Dòng 57.** `Arrays.stream(vertices)`: Đếm số đỉnh khác nhau bằng cách bật bit rồi đếm bit.
- **Dòng 58.** `set` của `BitSet`: đánh dấu số này là "có".

### `TypedGraph.Relation`

```java 63
record Relation(String name, End source, End target, List<NumberColumn> numbers) {
```

### `TypedGraph.Relation.ends`

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof).*

```java 64
List<End> ends() {
    return List.of(source, target);
}
```

### `TypedGraph.Relation.size`

*Ai gọi: [`ActivityFeatures.add`](#activityfeaturesadd), [`FastRp.pairs`](#fastrppairs), [`TypedGraph.Belonging.share`](#typedgraphbelongingshare), [`TypedGraph.findOwners`](#typedgraphfindowners), [`TypedGraph.own`](#typedgraphown).*

```java 68
int size() {
    return source.vertices.length;
}
```

### `TypedGraph (tạo)`

*Ai gọi: [`TypedGraph.load`](#typedgraphload).*

```java 83
private TypedGraph(int vertices, long edges) {
    this.ids = new Object[vertices];
    this.owner = new int[vertices];
    this.total = vertices + edges;
    Arrays.fill(owner, -1);
}
```

### `TypedGraph.load`

*Ai gọi: [`Embedding.run`](#embeddingrun).*

```java 90
static TypedGraph load(AlgorithmRun algorithmRun) {
    return algorithmRun.read(view -> {
        check(view.whole(), "Vector phải tính trên cả đồ thị, nên chỉ người xem được cả đồ thị mới chạy được");
        long vertices = view.countVertices(List.of());
        long edges = view.countEdges(List.of());
        check(vertices <= MOST && edges <= MOST, "Đồ thị quá lớn: tối đa %d đỉnh và %d cạnh", MOST, MOST);
        algorithmRun.reserve(vertices * PER_VERTEX + edges * PER_EDGE);
        TypedGraph graph = new TypedGraph((int) vertices, edges);
        Map<Object, Integer> numbers = HashMap.newHashMap((int) vertices);
        for (VertexLabel label : view.schema().vertexLabels()) {
            graph.vertices(algorithmRun, view, label, numbers);
        }
        for (EdgeLabel label : view.schema().edgeLabels()) {
            if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                graph.edges(algorithmRun, view, label, numbers);
            }
        }
        graph.findOwners();
        return graph;
    });
}
```

- **Dòng 91.** [`AlgorithmRun.read`](may-toan-do-thi.md#algorithmrunread): Đọc cả đồ thị mà không cần nạp vào bộ nhớ.
- **Dòng 92.** `check(view.whole(),`: Vector trộn dữ liệu của mọi đỉnh. Người chỉ được xem một phần mà nhận vector là lộ phần còn lại.
- **Dòng 93.** [`LimitedGraphSession.countVertices`](../execution/hop-dong.md#limitedgraphsessioncountvertices): Số đỉnh của các loại này, rỗng là mọi loại.
- **Dòng 94.** [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges): Như `countVertices`, với cạnh.
- **Dòng 96.** [`AlgorithmRun.reserve`](may-toan-do-thi.md#algorithmrunreserve): Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.
- **Dòng 98.** Tạo sẵn đủ chỗ, để bảng không phải nới ra nhiều lần.
- **Dòng 99.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 102.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `TypedGraph.vertices`

*Ai gọi: [`TypedGraph.load`](#typedgraphload).*

```java 112
private void vertices(
        AlgorithmRun algorithmRun, LimitedGraphSession view, VertexLabel label, Map<Object, Integer> numbers) {
    int first = numbers.size();
    int size = (int) view.countVertices(List.of(label.name()));
    // Mã và tên là để phân biệt, không phải để so xem có giống nhau không.
    List<Property> traits = label.properties().stream()
            .filter(property -> !label.keys().contains(property.name())
                    && !label.displayFields().contains(property.name()))
            .toList();
    List<NumberColumn> columns = columns(traits, size);
    List<CategoryColumn> choices = traits.stream()
            .filter(CategoryColumn::fits)
            .map(property -> new CategoryColumn(property.name(), size))
            .toList();
    forEach(view.vertices(Search.label(label.name())), (Vertex vertex) -> {
        int number = numbers.size();
        ids[number] = vertex.id();
        numbers.put(vertex.id(), number);
        columns.forEach(numberColumn ->
                numberColumn.set(number - first, vertex.properties().get(numberColumn.property())));
        choices.forEach(categoryColumn ->
                categoryColumn.set(number - first, vertex.properties().get(categoryColumn.property)));
        loaded(algorithmRun);
    });
    kinds.add(new Kind(
            label.name(),
            first,
            numbers.size() - first,
            columns,
            choices.stream().filter(CategoryColumn::useful).toList()));
}
```

- **Dòng 118.** `.filter(property -> !label.keys().contains(property.name())`: Hai người cùng tên không vì thế mà giống nhau.
- **Dòng 119.** [`VertexLabel.displayFields`](../schema/kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.
- **Dòng 130.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `TypedGraph.edges`

Đọc mọi cạnh của một loại vào mảng, để tính toán nhanh mà không phải đọc đĩa lại.

*Ai gọi: [`TypedGraph.load`](#typedgraphload).*

```java 144
private void edges(
        AlgorithmRun algorithmRun, LimitedGraphSession view, EdgeLabel label, Map<Object, Integer> numbers) {
    int size = (int) view.countEdges(List.of(label.name()));
    int[] from = new int[size];
    int[] to = new int[size];
    List<NumberColumn> columns = columns(label.properties(), size);
    int[] count = {0};
    forEach(view.edges(Search.label(label.name())), (Edge edge) -> {
        Integer source = numbers.get(edge.source());
        Integer target = numbers.get(edge.target());
        if (source == null || target == null) {
            return;
        }
        int number = count[0]++;
        from[number] = source;
        to[number] = target;
        columns.forEach(
                numberColumn -> numberColumn.set(number, edge.properties().get(numberColumn.property())));
        loaded(algorithmRun);
    });
    // Đỉnh, cạnh hết hạn giữa lúc đếm và lúc đọc thì đọc được ít hơn đã đếm.
    if (count[0] == 0) {
        return;
    }
    relations.add(new Relation(
            label.name(),
            new End(kind(from[0]), Arrays.copyOf(from, count[0])),
            new End(kind(to[0]), Arrays.copyOf(to, count[0])),
            columns));
}
```

- **Dòng 146.** `int size = (int) view.countEdges(List.of(label.name()));`: Đếm trước để xin mảng đúng cỡ. Có sẵn số đếm nên không phải đọc từng cạnh.
- **Dòng 150.** `int[] count = {0};`: Hàm viết tắt bên dưới không sửa được biến thường ở ngoài, nên dùng mảng một ô.
- **Dòng 154.** `if (source == null || target == null) {`: Một đầu đã bị lọc bỏ thì bỏ cả cạnh. `if (source == null || target == null) {`: Một đầu không có trong đồ thị đã nạp, ví dụ người dùng không được xem, thì bỏ cạnh.
- **Dòng 157.** `int number = count[0]++;`: Lấy số hiện tại rồi mới tăng: cạnh đầu tiên mang số 0.
- **Dòng 170.** `Arrays.copyOf(from, count[0])`: Cắt phần mảng chưa dùng tới.

### `TypedGraph.columns`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices), [`TypedGraph.edges`](#typedgraphedges).*

```java 175
private static List<NumberColumn> columns(List<Property> properties, int size) {
    return properties.stream()
            .filter(NumberColumn::fits)
            .map(property -> NumberColumn.of(property, size))
            .toList();
}
```

### `TypedGraph.forEach`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices), [`TypedGraph.edges`](#typedgraphedges).*

```java 182
private static <T> void forEach(Stream<T> all, Consumer<T> work) {
    try (all) {
        all.forEach(work);
    }
}
```

- **Dòng 183.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `TypedGraph.loaded`

*Ai gọi: [`TypedGraph.vertices`](#typedgraphvertices), [`TypedGraph.edges`](#typedgraphedges).*

```java 188
private void loaded(AlgorithmRun algorithmRun) {
    if (++done % 1024 == 0) {
        algorithmRun.loaded(done, total);
    }
}
```

- **Dòng 190.** [`AlgorithmRun.loaded`](may-toan-do-thi.md#algorithmrunloaded): Đã nạp được `done` trên `all` đỉnh và cạnh.

### `TypedGraph.kind`

*Ai gọi: [`TypedGraph.edges`](#typedgraphedges).*

```java 194
private Kind kind(int vertex) {
    return kinds.stream()
            .filter(kind -> vertex >= kind.first && vertex < kind.first + kind.size)
            .findFirst()
            .orElseThrow();
}
```

- **Dòng 197.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 198.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `TypedGraph.Belonging`

Một loại cạnh mà theo đó mỗi đỉnh ở đầu `owned` chỉ nối với một đỉnh ở đầu `owner`.

Ứng viên cho quan hệ sở hữu, tìm ra từ **dữ liệu thật** chứ không bắt người dùng khai.

```java 204
private record Belonging(Relation relation, End owned, End owner) {
```

### `TypedGraph.Belonging.share`

Mỗi chủ có trung bình bao nhiêu đỉnh như vậy.

*Ai gọi: [`TypedGraph.findOwners`](#typedgraphfindowners).*

```java 206
double share() {
    return (double) relation.size() / owner.distinct;
}
```

### `TypedGraph.findOwners`

*Ai gọi: [`TypedGraph.load`](#typedgraphload).*

```java 211
private void findOwners() {
    List<Belonging> all = relations.stream()
            .filter(relation -> relation.source.kind != relation.target.kind)
            .flatMap(relation -> Stream.of(
                    new Belonging(relation, relation.source, relation.target),
                    new Belonging(relation, relation.target, relation.source)))
            .filter(belonging -> belonging.owned.distinct == belonging.relation.size())
            .toList();
    // Nối một với một thì đầu nào cũng có thể là chủ. Loại có nhiều thứ đi kèm hơn, rồi tới loại đông hơn, là nhân
    // vật chính.
    Comparator<Kind> leading = Comparator.<Kind>comparingLong(kind -> all.stream()
                    .filter(belonging -> belonging.owner.kind == kind)
                    .count())
            .thenComparingInt(Kind::size)
            .thenComparing(Kind::first, Comparator.reverseOrder());
    for (Kind kind : kinds) {
        // Đã có đồ của riêng mình thì là một nhân vật trong đồ thị, không phải là đồ của ai.
        if (all.stream().anyMatch(belonging -> belonging.owner.kind == kind && belonging.share() > 1)) {
            continue;
        }
        all.stream()
                .filter(belonging -> belonging.owned.kind == kind && belonging.share() <= FEW)
                .filter(belonging -> belonging.share() > 1 || leading.compare(belonging.owner.kind, kind) > 0)
                .min(Comparator.comparingDouble(Belonging::share))
                .ifPresent(this::own);
    }
}
```

- **Dòng 217.** `belonging.owned.distinct == belonging.relation.size()`: Mỗi đỉnh ở đầu này có đúng một cạnh, tức là có đúng một chủ.
- **Dòng 221.** `comparingLong` của `Comparator`: sắp theo một số nguyên lớn của phần tử.
- **Dòng 223.** `count` của `Stream`: đếm.
- **Dòng 224.** `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này.
- **Dòng 225.** `thenComparing` của `Comparator`: bằng nhau thì so tiếp giá trị này.
- **Dòng 228.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. [`TypedGraph.Belonging.share`](#typedgraphbelongingshare): Mỗi chủ có trung bình bao nhiêu đỉnh như vậy.
- **Dòng 234.** `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 235.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `TypedGraph.own`

*Ai gọi: [`TypedGraph.findOwners`](#typedgraphfindowners).*

```java 239
private void own(Belonging belonging) {
    for (int i = 0; i < belonging.relation.size(); i++) {
        owner[belonging.owned.vertices[i]] = belonging.owner.vertices[i];
    }
    ownerships.add(new EmbeddingLayout.Ownership(
            belonging.owned.kind.name, belonging.relation.name, belonging.owner.kind.name));
}
```

### `TypedGraph.owns`

Đồ của đỉnh loại `owner` có gồm đỉnh loại `kind` không.

*Ai gọi: [`ActivityFeatures.of`](#activityfeaturesof).*

```java 248
boolean owns(Kind owner, Kind kind) {
    return ownerships.stream()
            .anyMatch(known ->
                    known.label().equals(kind.name) && known.owner().equals(owner.name));
}
```

### `TypedGraph.size`

Số đỉnh thật sự đọc được.

*Ai gọi: [`Embedding.run`](#embeddingrun), [`FastRp.of`](#fastrpof), [`FastRp.near`](#fastrpnear).*

```java 255
int size() {
    return kinds.isEmpty() ? 0 : kinds.getLast().first + kinds.getLast().size;
}
```

- **Dòng 256.** `getLast` của `List`: phần tử cuối.

### `TypedGraph.ids`

```java 73
final Object[] ids;
```

### `TypedGraph.owner`

```java 75
final int[] owner;
```

### `TypedGraph.kinds`

```java 77
final List<Kind> kinds = new ArrayList<>();
```

### `TypedGraph.relations`

```java 78
final List<Relation> relations = new ArrayList<>();
```

### `TypedGraph.ownerships`

```java 79
final List<EmbeddingLayout.Ownership> ownerships = new ArrayList<>();
```

### `TypedGraph.total`

```java 80
private final long total;
```

### `TypedGraph.done`

```java 81
private long done;
```

## `SimilarityAspect.java`

*Enum, 11 dòng, `algorithm/similar/SimilarityAspect.java`.*

Giống nhau về mặt nào.

Người dùng chọn mặt cần so trên màn hình.

### Khai báo

```java 4
public enum SimilarityAspect {
    /** Quanh mình có cùng những người, cùng những nơi. */
    RELATIONS,
    /** Làm việc gì, nhiều ít ra sao: gọi mấy cuộc, chuyển bao nhiêu tiền, có mấy chiếc xe. */
    ACTIVITY,
    /** Thuộc tính của chính nó: tuổi, nghề nghiệp, thu nhập. */
    TRAITS
}
```

- **Dòng 4.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

## `SimilarityScorer.java`

*Lớp, 107 dòng, `algorithm/similar/SimilarityScorer.java`.*

Chấm các vector khác giống vector này tới đâu: mỗi mặt một điểm từ 0 tới 1, điểm chung là trung bình các mặt.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `EnumMap` (bảng tra có khóa là enum, rất gọn), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`EmbeddingLayout`](#embeddinglayoutjava).

### Khai báo

```java 9
public final class SimilarityScorer {
    /** Hai giá trị khác nhau của một thuộc tính có vài lựa chọn thì coi như lệch bằng hai số lấy ngẫu nhiên. */
    private static final double DIFFERENT = 2;

    private final EmbeddingLayout.Kind kind;
    private final byte[] mine;
    private final double length;
```

### `SimilarityScorer (tạo)`

*Ai gọi: [`SimilarService.find`](dich-vu.md#similarservicefind-2).*

```java 17
public SimilarityScorer(EmbeddingLayout.Kind kind, byte[] mine) {
    this.kind = kind;
    this.mine = mine;
    this.length = length(mine);
}
```

### `SimilarityScorer.has`

Có gì để so ở mặt này không. Đỉnh đứng một mình thì không có quan hệ nào để so.

*Ai gọi: [`SimilarService.aspectsToCompare`](dich-vu.md#similarserviceaspectstocompare), [`SimilarityScorer.scores`](#similarityscorerscores).*

```java 24
public boolean has(SimilarityAspect similarityAspect) {
    return switch (similarityAspect) {
        case RELATIONS -> length > 0;
        case ACTIVITY -> kind.activity() > 0;
        case TRAITS -> kind.numbers() + kind.choices() > 0;
    };
}
```

- **Dòng 25.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `SimilarityScorer.score`

*Ai gọi: [`SimilarSearch.best`](#similarsearchbest).*

```java 32
public double score(byte[] other, Collection<SimilarityAspect> by) {
    double sum = 0;
    for (SimilarityAspect similarityAspect : by) {
        sum += score(other, similarityAspect);
    }
    return sum / by.size();
}
```

### `SimilarityScorer.scores`

Điểm ở từng mặt, thiếu những mặt không có gì để so.

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 41
public Map<SimilarityAspect, Double> scores(byte[] other) {
    Map<SimilarityAspect, Double> scores = new EnumMap<>(SimilarityAspect.class);
    for (SimilarityAspect similarityAspect : SimilarityAspect.values()) {
        if (has(similarityAspect)) {
            scores.put(similarityAspect, round(score(other, similarityAspect)));
        }
    }
    return scores;
}
```

- **Dòng 44.** [`SimilarityScorer.has`](#similarityscorerhas): Có gì để so ở mặt này không.
- **Dòng 45.** [`SimilarityScorer.round`](#similarityscorerround): Ba chữ số là quá đủ để đọc.

### `SimilarityScorer.score (2)`

*Ai gọi: [`SimilarityScorer.score`](#similarityscorerscore), [`SimilarityScorer.scores`](#similarityscorerscores).*

```java 51
private double score(byte[] other, SimilarityAspect similarityAspect) {
    int traits = EmbeddingLayout.RELATIONS + kind.activity();
    return switch (similarityAspect) {
        case RELATIONS -> relations(other);
        case ACTIVITY -> close(apart(other, EmbeddingLayout.RELATIONS, traits), kind.activity());
        case TRAITS ->
            close(
                    apart(other, traits, traits + kind.numbers()) + different(other, traits + kind.numbers()),
                    kind.numbers() + kind.choices());
    };
}
```

- **Dòng 54.** [`SimilarityScorer.relations`](#similarityscorerrelations): Cosin của góc giữa hai vector.
- **Dòng 55.** [`SimilarityScorer.apart`](#similarityscorerapart): Bình phương khoảng cách, tính bằng độ lệch chuẩn.

### `SimilarityScorer.relations`

Cosin của góc giữa hai vector.

*Ai gọi: [`SimilarityScorer.score`](#similarityscorerscore-2).*

```java 64
private double relations(byte[] other) {
    int product = 0;
    for (int i = 0; i < EmbeddingLayout.RELATIONS; i++) {
        product += mine[i] * other[i];
    }
    return product <= 0 ? 0 : product / (length * length(other));
}
```

- **Dòng 69.** `product / (length * length(other))`: *Cosine similarity*: hai mũi tên cùng hướng thì 1, vuông góc thì 0.

### `SimilarityScorer.apart`

Bình phương khoảng cách, tính bằng độ lệch chuẩn.

*Ai gọi: [`SimilarityScorer.score`](#similarityscorerscore-2).*

```java 73
private double apart(byte[] other, int from, int to) {
    int sum = 0;
    for (int i = from; i < to; i++) {
        sum += (mine[i] - other[i]) * (mine[i] - other[i]);
    }
    return (double) sum / (EmbeddingLayout.UNIT * EmbeddingLayout.UNIT);
}
```

### `SimilarityScorer.different`

*Ai gọi: [`SimilarityScorer.score`](#similarityscorerscore-2).*

```java 81
private double different(byte[] other, int from) {
    int count = 0;
    for (int i = from; i < mine.length; i++) {
        if (mine[i] != other[i]) {
            count++;
        }
    }
    return count * DIFFERENT;
}
```

### `SimilarityScorer.round`

Ba chữ số là quá đủ để đọc.

*Ai gọi: [`SimilarityScorer.scores`](#similarityscorerscores), [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 92
public static double round(double score) {
    return Math.rint(score * 1000) / 1000;
}
```

### `SimilarityScorer.close`

*Ai gọi: [`SimilarityScorer.score`](#similarityscorerscore-2).*

```java 96
private static double close(double apart, int columns) {
    return Math.exp(-apart / columns);
}
```

- **Dòng 97.** `return Math.exp(-apart / columns);`: Khoảng cách 0 thì 1 điểm, càng xa càng về 0 mà không bao giờ âm.

### `SimilarityScorer.length`

*Ai gọi: [`SimilarityScorer`](#similarityscorer-tạo), [`SimilarityScorer.relations`](#similarityscorerrelations).*

```java 100
private static double length(byte[] vector) {
    int sum = 0;
    for (int i = 0; i < EmbeddingLayout.RELATIONS; i++) {
        sum += vector[i] * vector[i];
    }
    return Math.sqrt(sum);
}
```

## `SimilarResult.java`

*Record, 46 dòng, `algorithm/similar/SimilarResult.java`.*

Các đỉnh giống một đỉnh cho trước.

Toàn `record`, chính là hình dạng JSON mà màn hình nhận.

- `preparing`: việc đang tính vector, null nếu không có
- `failure`: lần tính gần nhất hỏng vì sao, null nếu không hỏng
- `computedAt`: vector được tính từ dữ liệu lúc nào, null nếu chưa tính lần nào
- `known`: đỉnh này đã có lúc tính vector. Không thì nó mới được thêm sau đó

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 15
public record SimilarResult(
        Preparing preparing, String failure, LocalDateTime computedAt, boolean known, List<Similar> similar) {
```

### `SimilarResult.Preparing`

Lần chuẩn bị vector đang chạy: số của tác vụ và phần trăm đã xong.

```java 18
public record Preparing(long id, int progress) {}
```

### `SimilarResult.Similar`

- `scores`: điểm ở từng mặt, thiếu những mặt không có gì để so
- `direct`: hai đỉnh nối thẳng với nhau, hoặc đồ của chúng nối với nhau, qua những quan hệ này
- `shared`: vài đỉnh mà cả hai cùng có quan hệ, đỉnh đáng chú ý đứng trước
- `alike`: vài việc cả hai làm nhiều ngang nhau

```java 26
public record Similar(
        Named vertex,
        double score,
        Map<SimilarityAspect, Double> scores,
        List<Way> direct,
        List<Named> shared,
        int sharedCount,
        List<Deed> alike) {}
```

### `SimilarResult.Named`

Một đỉnh như người đọc nhìn thấy: ID, loại và tên hiển thị.

```java 36
public record Named(Object id, String label, String name) {}
```

### `SimilarResult.Way`

- `outgoing`: chiều của quan hệ, nhìn từ đỉnh đang xét

```java 39
public record Way(String relation, boolean outgoing) {}
```

### `SimilarResult.Deed`

- `count`: đỉnh đang xét làm việc này mấy lần @param other đỉnh kia làm mấy lần

```java 42
public record Deed(Way way, long count, long other, List<Amount> amounts) {}
```

### `SimilarResult.Amount`

Giá trị trung bình của một thuộc tính số ghi trên quan hệ.

```java 45
public record Amount(String property, double mean, double other) {}
```

## `SimilarSearch.java`

*Lớp, 121 dòng, `algorithm/similar/SimilarSearch.java`.*

Một lần tìm đỉnh giống một đỉnh cho trước: chấm điểm mọi đỉnh cùng loại, rồi nói rõ những đỉnh đứng đầu giống ở đâu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `PriorityQueue` (hàng đợi luôn đưa ra phần tử nhỏ nhất trước).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`EmbeddingLayout`](#embeddinglayoutjava), [`SimilarResult.Named`](#similarresultjava), [`SimilarResult.Similar`](#similarresultjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 19
public final class SimilarSearch {
    private static final int CHUNK = 5000;
    /** Nêu vài đỉnh chung và vài việc giống nhau là đủ hiểu vì sao. */
    private static final int SHARED = 5;

    private static final int ALIKE = 3;
    /** Điểm thấp hơn thế này thì chẳng khác gì hai đỉnh lấy bừa. */
    private static final double LEAST = 0.1;
```

- **Dòng 40.** `view`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 41.** `layout`: [`EmbeddingLayout`](#embeddinglayoutjava). Các vector xếp ra sao trong kết quả.
- **Dòng 42.** `asked`: [`Vertex`](../graphdata/kieu.md#vertexjava).
- **Dòng 43.** `scorer`: [`SimilarityScorer`](#similarityscorerjava). Chấm các vector khác giống vector này tới đâu: mỗi mặt một điểm từ 0 tới 1, điểm chung là trung bình các mặt.

### `SimilarSearch.VectorReader`

Nơi đọc các vector đã tính.

```java 29
@FunctionalInterface
public interface VectorReader {
    /**
     * @param from đọc từ vị trí này
     * @param count nhiều nhất chừng này vector
     */
    List<Row> read(long from, int count);
}
```

- **Dòng 29.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 35.** `read`. Ai gọi: [`SimilarService.find`](dich-vu.md#similarservicefind-2), [`SimilarSearch.best`](#similarsearchbest).

### `SimilarSearch.Scored`

```java 38
private record Scored(Object vertex, byte[] vector, double score) {}
```

### `SimilarSearch.find`

Những đỉnh giống nhất, giống nhiều đứng trước.

*Ai gọi: [`SimilarService.find`](dich-vu.md#similarservicefind-2).*

```java 53
public List<Similar> find(
        VectorReader vectors, EmbeddingLayout.Kind kind, List<SimilarityAspect> aspects, int limit) {
    return explain(best(vectors, kind, aspects, limit));
}
```

### `SimilarSearch.best`

*Ai gọi: [`SimilarSearch.find`](#similarsearchfind).*

```java 58
private List<Scored> best(
        VectorReader vectors, EmbeddingLayout.Kind kind, List<SimilarityAspect> aspects, int limit) {
    PriorityQueue<Scored> best = new PriorityQueue<>(Comparator.comparingDouble(Scored::score));
    long end = kind.first() + kind.size();
    for (long from = kind.first(); from < end; from += CHUNK) {
        for (Row row : vectors.read(from, (int) Math.min(CHUNK, end - from))) {
            view.budget().step();
            byte[] vector = (byte[]) row.value();
            double score = scorer.score(vector, aspects);
            boolean tooLow = score < LEAST || best.size() == limit && score <= best.peek().score;
            if (tooLow || row.vertex().equals(asked.id())) {
                continue;
            }
            best.add(new Scored(row.vertex(), vector, score));
            if (best.size() > limit) {
                best.poll();
            }
        }
    }
    return best.stream()
            .sorted(Comparator.comparingDouble(Scored::score).reversed())
            .toList();
}
```

- **Dòng 63.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 64.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.
- **Dòng 72.** `if (best.size() > limit) {`: Hàng đợi ưu tiên giữ N đỉnh cao điểm nhất, đỉnh thấp nhất đứng đầu nên bị bỏ trước.
- **Dòng 73.** `poll` của `PriorityQueue`: lấy ra phần tử nhỏ nhất.
- **Dòng 78.** `sorted` của `Stream`: sắp thứ tự. `reversed` của `Comparator`: đảo chiều sắp.

### `SimilarSearch.explain`

*Ai gọi: [`SimilarSearch.find`](#similarsearchfind).*

```java 82
private List<Similar> explain(List<Scored> best) {
    VertexProfile mine = new VertexProfile(view, layout, asked);
    Map<String, Integer> sizes = layout.kinds().stream()
            .collect(Collectors.toMap(EmbeddingLayout.Kind::label, EmbeddingLayout.Kind::size));
    List<Similar> similar = new ArrayList<>();
    for (Scored scored : best) {
        // Đỉnh có thể đã bị xóa từ sau lúc tính vector.
        view.find(scored.vertex).ifPresent(vertex -> similar.add(explain(mine, vertex, scored, sizes)));
    }
    return similar;
}
```

- **Dòng 85.** `toMap` của `Collectors`: gom thành bảng tra, nêu cách lấy khóa và giá trị.
- **Dòng 89.** [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.

### `SimilarSearch.explain (2)`

- `sizes`: mỗi loại đỉnh có bao nhiêu đỉnh

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain).*

```java 95
private Similar explain(VertexProfile mine, Vertex vertex, Scored scored, Map<String, Integer> sizes) {
    VertexProfile other = new VertexProfile(view, layout, vertex);
    List<Object> shared = mine.shared(other);
    // Cùng quen một người đáng nói hơn cùng ở một tỉnh, nên đỉnh thuộc loại đông đứng trước.
    List<Named> named = shared.stream()
            .flatMap(id -> view.find(id).stream())
            .sorted(Comparator.comparingInt(one -> -sizes.getOrDefault(one.label(), 0)))
            .limit(SHARED)
            .map(this::named)
            .toList();
    return new Similar(
            named(vertex),
            SimilarityScorer.round(scored.score),
            scorer.scores(scored.vector),
            mine.direct(other),
            named,
            shared.size(),
            mine.alike(other).stream().limit(ALIKE).toList());
}
```

- **Dòng 97.** [`VertexProfile.shared`](#vertexprofileshared): Những đỉnh cả hai cùng có quan hệ, nối nhiều lần đứng trước.
- **Dòng 100.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.
- **Dòng 101.** `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 102.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 107.** [`SimilarityScorer.round`](#similarityscorerround): Ba chữ số là quá đủ để đọc.
- **Dòng 108.** [`SimilarityScorer.scores`](#similarityscorerscores): Điểm ở từng mặt, thiếu những mặt không có gì để so.
- **Dòng 112.** [`VertexProfile.alike`](#vertexprofilealike): Những việc cả hai làm từ hai lần trở lên và nhiều ngang nhau, việc làm nhiều đứng trước.

### `SimilarSearch.named`

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 115
private Named named(Vertex vertex) {
    return new Named(
            vertex.id(),
            vertex.label(),
            view.schema().vertexLabel(vertex.label()).nameOf(vertex.properties()));
}
```

- **Dòng 119.** [`VertexLabel.nameOf`](../schema/kieu.md#vertexlabelnameof): Tên của một đỉnh, viết như trên hình vẽ.

### `SimilarSearch.view`

```java 40
private final LimitedGraphSession view;
```

### `SimilarSearch.layout`

```java 41
private final EmbeddingLayout layout;
```

### `SimilarSearch.asked`

```java 42
private final Vertex asked;
```

### `SimilarSearch.scorer`

```java 43
private final SimilarityScorer scorer;
```

### `SimilarSearch.SimilarSearch`

```java 45
public SimilarSearch(LimitedGraphSession view, EmbeddingLayout layout, Vertex asked, SimilarityScorer scorer) {
    this.view = view;
    this.layout = layout;
    this.asked = asked;
    this.scorer = scorer;
}
```

## `VertexProfile.java`

*Lớp, 164 dòng, `algorithm/similar/VertexProfile.java`.*

Một đỉnh cùng đồ của nó làm gì và với ai, đọc thẳng từ đồ thị. Vector cho biết hai đỉnh giống nhau, còn đây là để nói được vì sao.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `DoubleSummaryStatistics` (gom tổng, nhỏ nhất, lớn nhất, trung bình), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng), `TreeMap` (bảng tra luôn sắp theo khóa).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`EmbeddingLayout`](#embeddinglayoutjava), [`SimilarResult.Amount`](#similarresultjava), [`SimilarResult.Deed`](#similarresultjava), [`SimilarResult.Way`](#similarresultjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava).

### Khai báo

```java 27
public final class VertexProfile {
    /** Đọc nhiều nhất chừng này cạnh của một đỉnh. */
    private static final int MOST = 2000;
    /** Hơn kém nhau trong khoảng này thì coi như ngang nhau. */
    private static final double CLOSE = 0.6;
```

- **Dòng 38.** `view`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 39.** `embeddingLayout`: [`EmbeddingLayout`](#embeddinglayoutjava). Các vector xếp ra sao trong kết quả.

### `VertexProfile.Tally`

```java 33
private static final class Tally {
    private long count;
    private final Map<String, DoubleSummaryStatistics> amounts = new TreeMap<>();
}
```

### `VertexProfile (tạo)`

Hồ sơ của **một** đỉnh, đọc ngay lúc hỏi, để so với hồ sơ đã tính sẵn của các đỉnh khác.

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain), [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 48
public VertexProfile(LimitedGraphSession view, EmbeddingLayout embeddingLayout, Vertex vertex) {
    this.view = view;
    this.embeddingLayout = embeddingLayout;
    this.id = vertex.id();
    read(id, null);
    for (EmbeddingLayout.Ownership ownership : embeddingLayout.ownerships()) {
        if (!ownership.owner().equals(vertex.label())) {
            continue;
        }
        others(id, ownership.relation(), MOST).forEach(thing -> read(thing, ownership.relation()));
    }
}
```

- **Dòng 52.** `read(id, null);`: Đọc cạnh của chính đỉnh.
- **Dòng 54.** `if (!ownership.owner().equals(vertex.label())) {`: Chỉ xét những quan hệ sở hữu mà loại đỉnh này làm chủ.
- **Dòng 57.** `others(id, ownership.relation(), MOST).forEach(`: Đọc tiếp cạnh của những thứ nó sở hữu, như tài khoản của một người. Có giới hạn `MOST` để người có quá nhiều thứ không làm chậm.

### `VertexProfile.read`

- `except`: bỏ qua loại cạnh này, vì nó chỉ nối về chủ

*Ai gọi: [`VertexProfile`](#vertexprofile-tạo).*

```java 62
private void read(Object from, String except) {
    try (Stream<Edge> edges = view.edges(from, Direction.BOTH, List.of())) {
        for (Edge edge : (Iterable<Edge>) edges.limit(MOST - read)::iterator) {
            read++;
            if (!edge.label().equals(except)) {
                note(from, edge);
            }
        }
    }
}
```

### `VertexProfile.note`

*Ai gọi: [`VertexProfile.read`](#vertexprofileread).*

```java 73
private void note(Object from, Edge edge) {
    boolean outgoing = edge.source().equals(from);
    EdgeLabel label = view.schema().edgeLabel(edge.label());
    Way way = new Way(edge.label(), outgoing);
    Tally tally = deeds.computeIfAbsent(way, _ -> new Tally());
    tally.count++;
    edge.properties().forEach((name, value) -> {
        if (value instanceof Number number) {
            tally.amounts
                    .computeIfAbsent(name, _ -> new DoubleSummaryStatistics())
                    .accept(number.doubleValue());
        }
    });
    Object other = outgoing ? edge.target() : edge.source();
    Object owner = owner(other, outgoing ? label.targetLabel() : label.sourceLabel());
    if (owner.equals(id)) {
        return;
    }
    near.merge(owner, 1, Integer::sum);
    ways.computeIfAbsent(owner, _ -> new HashSet<>()).add(way);
}
```

- **Dòng 77.** `deeds.computeIfAbsent(way, _ -> new Tally())`: Mỗi loại việc một ô đếm: "gọi đi", "gọi đến", "chuyển tiền đi"…
- **Dòng 79.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 91.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.

### `VertexProfile.owner`

*Ai gọi: [`VertexProfile.note`](#vertexprofilenote).*

```java 95
private Object owner(Object vertex, String label) {
    return embeddingLayout.ownerships().stream()
            .filter(ownership -> ownership.label().equals(label))
            .flatMap(ownership -> others(vertex, ownership.relation(), 1).stream())
            .findFirst()
            .orElse(vertex);
}
```

- **Dòng 100.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `VertexProfile.others`

*Ai gọi: [`VertexProfile`](#vertexprofile-tạo), [`VertexProfile.owner`](#vertexprofileowner).*

```java 103
private List<Object> others(Object from, String relation, int most) {
    try (Stream<Edge> edges = view.edges(from, Direction.BOTH, List.of(relation))) {
        return edges.limit(most)
                .map(edge -> edge.source().equals(from) ? edge.target() : edge.source())
                .toList();
    }
}
```

### `VertexProfile.direct`

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 111
public List<Way> direct(VertexProfile other) {
    return ways.getOrDefault(other.id, Set.of()).stream()
            .sorted(Comparator.comparing(Way::relation).thenComparing(Way::outgoing))
            .toList();
}
```

- **Dòng 112.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.
- **Dòng 113.** `comparing` của `Comparator`: sắp theo một giá trị của phần tử.

### `VertexProfile.shared`

Những đỉnh cả hai cùng có quan hệ, nối nhiều lần đứng trước.

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 118
public List<Object> shared(VertexProfile other) {
    return near.keySet().stream()
            .filter(vertex -> other.near.containsKey(vertex) && !vertex.equals(other.id))
            .sorted(Comparator.comparingInt(vertex -> -Math.min(near.get(vertex), other.near.get(vertex))))
            .toList();
}
```

### `VertexProfile.alike`

Những việc cả hai làm từ hai lần trở lên và nhiều ngang nhau, việc làm nhiều đứng trước.

*Ai gọi: [`SimilarSearch.explain`](#similarsearchexplain-2).*

```java 126
public List<Deed> alike(VertexProfile other) {
    List<Deed> alike = new ArrayList<>();
    deeds.forEach((way, mine) -> {
        Tally theirs = other.deeds.get(way);
        if (theirs == null || Math.min(mine.count, theirs.count) < 2 || !close(mine.count, theirs.count)) {
            return;
        }
        List<Amount> amounts = new ArrayList<>();
        mine.amounts.forEach((name, values) -> {
            DoubleSummaryStatistics others = theirs.amounts.get(name);
            if (others != null && !(year(values) && year(others))) {
                amounts.add(new Amount(name, mean(values), mean(others)));
            }
        });
        alike.add(new Deed(way, mine.count, theirs.count, amounts));
    });
    // Mỗi chuyến đi có một nơi đi, một nơi đến: cùng một việc, nói một lần là đủ.
    Set<List<Long>> told = new HashSet<>();
    return alike.stream()
            .sorted(Comparator.comparingLong((Deed deed) -> -Math.min(deed.count(), deed.other()))
                    .thenComparing(deed -> deed.amounts().isEmpty()))
            .filter(deed -> told.add(List.of(deed.count(), deed.other()))
                    || !deed.amounts().isEmpty())
            .toList();
}
```

- **Dòng 130.** `Math.min(mine.count, theirs.count) < 2`: Mỗi người làm một lần thì chưa nói lên điều gì.
- **Dòng 136.** [`VertexProfile.year`](#vertexprofileyear): Năm học, năm quen nhau: tính trung bình không để làm gì.

### `VertexProfile.mean`

*Ai gọi: [`VertexProfile.alike`](#vertexprofilealike).*

```java 152
private static double mean(DoubleSummaryStatistics values) {
    return Math.rint(values.getAverage() * 100) / 100;
}
```

### `VertexProfile.close`

*Ai gọi: [`VertexProfile.alike`](#vertexprofilealike).*

```java 156
private static boolean close(double one, double other) {
    return Math.min(one, other) >= CLOSE * Math.max(one, other);
}
```

### `VertexProfile.year`

Năm học, năm quen nhau: tính trung bình không để làm gì.

*Ai gọi: [`VertexProfile.alike`](#vertexprofilealike).*

```java 161
private static boolean year(DoubleSummaryStatistics values) {
    return values.getMin() >= 1900 && values.getMax() <= 2100;
}
```

### `VertexProfile.view`

```java 38
private final LimitedGraphSession view;
```

### `VertexProfile.embeddingLayout`

```java 39
private final EmbeddingLayout embeddingLayout;
```

### `VertexProfile.id`

```java 40
private final Object id;
```

### `VertexProfile.near`

```java 42
private final Map<Object, Integer> near = new LinkedHashMap<>();
```

### `VertexProfile.ways`

```java 44
private final Map<Object, Set<Way>> ways = new LinkedHashMap<>();
```

### `VertexProfile.deeds`

```java 45
private final Map<Way, Tally> deeds = new LinkedHashMap<>();
```

### `VertexProfile.read`

```java 46
private int read;
```

# Máy chạy toàn đồ thị

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 11 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AdjacencyArray.java`](#adjacencyarrayjava) | Record | Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`. |
| [`AlgorithmMemory.java`](#algorithmmemoryjava) | Bean | Phần bộ nhớ dành cho các thuật toán. |
| [`AlgorithmOutcome.java`](#algorithmoutcomejava) | Record | Kết quả của một thuật toán trên toàn đồ thị. |
| [`AlgorithmRun.java`](#algorithmrunjava) | Lớp | Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng. |
| [`BreadthFirstSearch.java`](#breadthfirstsearchjava) | Lớp | Đi theo chiều rộng: hết các đỉnh cách một bước rồi mới tới các đỉnh cách hai bước. |
| [`CypherFilter.java`](#cypherfilterjava) | Bean | Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa. |
| [`GlobalAlgorithm.java`](#globalalgorithmjava) | Interface | Một thuật toán tính trên toàn đồ thị. |
| [`GlobalAlgorithms.java`](#globalalgorithmsjava) | Bean | Mọi thuật toán tính trên toàn đồ thị. |
| [`GraphLoader.java`](#graphloaderjava) | Lớp | Nạp đồ thị từ kho vào `InMemoryGraph`: đánh số các đỉnh trước, rồi ghi mỗi cạnh thành hai số. |
| [`InMemoryGraph.java`](#inmemorygraphjava) | Lớp | Cả đồ thị trong bộ nhớ. |
| [`UnionFind.java`](#unionfindjava) | Lớp | Gộp các đỉnh nối nhau thành nhóm (Union-Find). |

## `AdjacencyArray.java`

*Record, 81 dòng, `algorithm/olap/engine/AdjacencyArray.java`.*

Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`.

Cách cất đồ thị gọn nhất trong bộ nhớ, tên *Compressed Sparse Row*. Ba đỉnh, An(0) quen Bình(1) và Cúc(2), Bình quen Cúc:

```text
start = [0, 2, 3, 3]     hàng xóm của đỉnh v nằm từ start[v] tới trước start[v+1]
to    = [1, 2, 2]
         └An─┘ └Bình
```

Mỗi cạnh chỉ tốn 4 byte. Dùng `Map<Object, List<Object>>` thì mỗi cạnh còn kèm đối tượng, con trỏ và ô bảng băm, tốn gấp nhiều lần. Hơn nữa dữ liệu nằm liền nhau nên bộ vi xử lý đọc rất nhanh.

Vì vậy trong cả thư mục này bạn sẽ gặp mãi một vòng lặp: `for (int i = start[v]; i < start[v + 1]; i++)`, nghĩa là "với mỗi hàng xóm của v".

- `weight`: trọng số của từng cạnh, cùng vị trí với `to`; null nếu không cần

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).

### Khai báo

```java 11
public record AdjacencyArray(int[] start, int[] to, double[] weight) {
```

- **Dòng 11.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `AdjacencyArray.of`

Xếp `count` cạnh đi từ `from` tới `to` theo đỉnh xuất phát, giữ nguyên thứ tự trong mỗi đỉnh.

*Ai gọi: [`Louvain.merge`](toan-do-thi.md#louvainmerge), [`GraphLoader.load`](#graphloaderload).*

```java 15
public static AdjacencyArray of(int vertices, int count, int[] from, int[] to, double[] weight) {
    int[] start = new int[vertices + 1];
    for (int i = 0; i < count; i++) {
        start[from[i] + 1]++;
    }
    for (int v = 0; v < vertices; v++) {
        start[v + 1] += start[v];
    }
    int[] next = Arrays.copyOf(start, vertices);
    int[] sorted = new int[count];
    double[] weights = weight == null ? null : new double[count];
    for (int i = 0; i < count; i++) {
        int at = next[from[i]]++;
        sorted[at] = to[i];
        if (weights != null) {
            weights[at] = weight[i];
        }
    }
    return new AdjacencyArray(start, sorted, weights);
}
```

- **Dòng 16.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 17.** `for (int i = 0; i < count; i++) {`: Bước 1: đếm mỗi đỉnh có mấy cạnh.
- **Dòng 20.** `for (int v = 0; v < vertices; v++) {`: Bước 2: cộng dồn, thành chỗ bắt đầu của từng đỉnh.
- **Dòng 23.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.
- **Dòng 25.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 27.** `int at = next[from[i]]++;`: Bước 3: đặt từng cạnh vào chỗ trống kế tiếp của đỉnh nó. Cả ba bước đi qua dữ liệu đúng một lần, tên là *counting sort*.

### `AdjacencyArray.size`

*Ai gọi: [`ShortestPathCounter`](toan-do-thi.md#shortestpathcounter-tạo), [`CutPoints.Search`](toan-do-thi.md#cutpointssearch-tạo), [`GroupRefiner`](toan-do-thi.md#grouprefiner-tạo), [`Louvain.first`](toan-do-thi.md#louvainfirst), [`Louvain.move`](toan-do-thi.md#louvainmove), [`Triangles.triangles`](toan-do-thi.md#trianglestriangles) và 7 chỗ khác.*

```java 36
public int size() {
    return start.length - 1;
}
```

### `AdjacencyArray.degree`

*Ai gọi: [`Centrality.degree`](toan-do-thi.md#centralitydegree), [`PageRank.spread`](toan-do-thi.md#pagerankspread), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Triangles.clustering`](toan-do-thi.md#trianglesclustering), [`Triangles.triangles`](toan-do-thi.md#trianglestriangles), [`Triangles.core`](toan-do-thi.md#trianglescore) và 6 chỗ khác.*

```java 40
public int degree(int vertex) {
    return start[vertex + 1] - start[vertex];
}
```

### `AdjacencyArray.and`

Hàng xóm của cả hai bên gộp lại.

*Ai gọi: [`InMemoryGraph.both`](#inmemorygraphboth).*

```java 45
AdjacencyArray and(AdjacencyArray other) {
    int[] begin = new int[start.length];
    int[] all = new int[to.length + other.to.length];
    double[] weights = weight == null ? null : new double[all.length];
    for (int v = 0; v < size(); v++) {
        int at = begin[v];
        System.arraycopy(to, start[v], all, at, degree(v));
        System.arraycopy(other.to, other.start[v], all, at + degree(v), other.degree(v));
        if (weights != null) {
            System.arraycopy(weight, start[v], weights, at, degree(v));
            System.arraycopy(other.weight, other.start[v], weights, at + degree(v), other.degree(v));
        }
        begin[v + 1] = at + degree(v) + other.degree(v);
    }
    return new AdjacencyArray(begin, all, weights);
}
```

- **Dòng 51.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.

### `AdjacencyArray.distinct`

Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó.

*Ai gọi: [`Centrality.through`](toan-do-thi.md#centralitythrough), [`InMemoryGraph.simple`](#inmemorygraphsimple), [`FilteredPaths.cycles`](duong-di-va-cau-truc.md#filteredpathscycles), [`Similarities.similar`](duong-di-va-cau-truc.md#similaritiessimilar).*

```java 63
public AdjacencyArray distinct() {
    int[] begin = new int[start.length];
    int[] kept = to.clone();
    int at = 0;
    for (int v = 0; v < size(); v++) {
        Arrays.sort(kept, start[v], start[v + 1]);
        int last = -1;
        for (int i = start[v]; i < start[v + 1]; i++) {
            if (kept[i] == last || kept[i] == v) {
                continue;
            }
            last = kept[i];
            kept[at++] = last;
        }
        begin[v + 1] = at;
    }
    return new AdjacencyArray(begin, Arrays.copyOf(kept, at), null);
}
```

- **Dòng 71.** `if (kept[i] == last || kept[i] == v) {`: Đã xếp tăng dần nên thứ trùng nằm cạnh nhau, chỉ cần so với cái vừa giữ.
- **Dòng 72.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

## `AlgorithmMemory.java`

*Bean, 40 dòng, `algorithm/olap/engine/AlgorithmMemory.java`.*

Phần bộ nhớ dành cho các thuật toán. Cần bao nhiêu phải xin trước, không đủ thì từ chối ngay, thay vì để cả máy chủ hết bộ nhớ giữa chừng.

Khác với đo bộ nhớ của câu Cypher ([`QueryMemory`](../query/gia-tri.md#querymemoryjava)): ở đây phải **xin trước** cả cục, vì thuật toán nạp cả đồ thị.

**Mượn từ thư viện**

- Lõi Spring: `DataSize` (dung lượng, đọc được `20MB`).

### Khai báo

```java 13
@Component
public class AlgorithmMemory {
    private final long total;
    private long taken;
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `AlgorithmMemory (tạo)`

- `size`: bỏ trống thì lấy một nửa bộ nhớ của Java

*Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`.*

```java 19
public AlgorithmMemory(@Value("${graph.algorithm.memory:}") DataSize size) {
    this.total = size == null ? Runtime.getRuntime().maxMemory() / 2 : size.toBytes();
}
```

- **Dòng 19.** `@Value("${graph.algorithm.memory:}") DataSize size`: Dấu hai chấm rồi để trống: không cấu hình thì là null. `DataSize` hiểu `2GB`, `512MB`. [`@Value`](../annotation.md#value) trên `size`: Lấy cài đặt `graph.algorithm.memory`, không đặt thì là rỗng.
- **Dòng 20.** `maxMemory` của `Runtime`: bộ nhớ tối đa Java được dùng.

### `AlgorithmMemory.take`

`synchronized`: hai tác vụ cùng xin một lúc thì người sau phải thấy con số người trước đã lấy.

*Ai gọi: [`AlgorithmRun.reserve`](#algorithmrunreserve). Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`.*

```java 23
public synchronized void take(long bytes) {
    if (bytes > total - taken) {
        throw bad(
                "Thuật toán cần khoảng %d MB bộ nhớ nhưng chỉ còn %d MB. Hãy lọc bớt đỉnh, cạnh, hoặc "
                        + "tăng graph.algorithm.memory",
                megabytes(bytes), megabytes(total - taken));
    }
    taken += bytes;
}
```

- **Dòng 23.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.

### `AlgorithmMemory.giveBack`

*Ai gọi: [`AlgorithmRun.close`](#algorithmrunclose). Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`.*

```java 33
public synchronized void giveBack(long bytes) {
    taken -= bytes;
}
```

### `AlgorithmMemory.megabytes`

*Ai gọi: [`AlgorithmMemory.take`](#algorithmmemorytake).*

```java 37
private static long megabytes(long bytes) {
    return Math.ceilDiv(bytes, 1L << 20);
}
```

- **Dòng 38.** `ceilDiv` của `Math`: chia rồi làm tròn lên. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

## `AlgorithmOutcome.java`

*Record, 103 dòng, `algorithm/olap/engine/AlgorithmOutcome.java`.*

Kết quả của một thuật toán trên toàn đồ thị.

- `onVertices`: mỗi đỉnh một giá trị, nên hiện được trên đỉnh
- `rows`: các dòng, theo thứ tự nên xem trước
- `summary`: vài con số chung về cả đồ thị

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 20
public record AlgorithmOutcome(boolean onVertices, Iterator<Row> rows, Map<String, Object> summary) {
```

### `AlgorithmOutcome.scores`

Mỗi đỉnh một số, `Double.NaN` là không có. Lớn đứng trước.

*Ai gọi: [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.spread`](toan-do-thi.md#pagerankspread) và 2 chỗ khác.*

```java 22
public static AlgorithmOutcome scores(InMemoryGraph inMemoryGraph, double[] scores) {
    return numbers(
            inMemoryGraph,
            scores,
            Comparator.<Integer>comparingDouble(v -> scores[v]).reversed(),
            false);
}
```

- **Dòng 26.** Xếp **số thứ tự đỉnh** theo điểm, không chép điểm ra. Phải ghi `<Integer>` vì có `reversed()` phía sau thì Java không tự đoán được kiểu. `reversed` của `Comparator`: đảo chiều sắp. `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AlgorithmOutcome.counts`

Mỗi đỉnh một số nguyên, số âm là không có. Lớn đứng trước.

*Ai gọi: [`Centrality.degree`](toan-do-thi.md#centralitydegree), [`CutPoints.vertices`](toan-do-thi.md#cutpointsvertices), [`Triangles.count`](toan-do-thi.md#trianglescount), [`Triangles.core`](toan-do-thi.md#trianglescore), [`GraphSummary.run`](duong-di-va-cau-truc.md#graphsummaryrun).*

```java 31
public static AlgorithmOutcome counts(InMemoryGraph inMemoryGraph, long[] counts) {
    return numbers(
            inMemoryGraph,
            IntStream.range(0, counts.length)
                    .mapToDouble(v -> counts[v] < 0 ? Double.NaN : counts[v])
                    .toArray(),
            Comparator.<Integer>comparingLong(v -> counts[v]).reversed(),
            true);
}
```

- **Dòng 34.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 37.** `comparingLong` của `Comparator`: sắp theo một số nguyên lớn của phần tử.

### `AlgorithmOutcome.distances`

Mỗi đỉnh cách nơi xuất phát mấy bước, số âm là không tới được. Gần đứng trước.

*Ai gọi: [`Distances.from`](duong-di-va-cau-truc.md#distancesfrom), [`Distances.depth`](duong-di-va-cau-truc.md#distancesdepth).*

```java 42
public static AlgorithmOutcome distances(InMemoryGraph inMemoryGraph, int[] distances) {
    return numbers(
            inMemoryGraph,
            IntStream.range(0, distances.length)
                    .mapToDouble(v -> distances[v] < 0 ? Double.NaN : distances[v])
                    .toArray(),
            Comparator.comparingInt(v -> distances[v]),
            true);
}
```

- **Dòng 48.** `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.

### `AlgorithmOutcome.groups`

Mỗi đỉnh thuộc một nhóm. Nhóm lấy tên theo đỉnh đứng đầu của nó; nhóm đông đứng trước.

- `groups`: số hiệu nhóm của từng đỉnh, đặt thế nào cũng được

*Ai gọi: [`Components.weak`](toan-do-thi.md#componentsweak), [`Components.strong`](toan-do-thi.md#componentsstrong), [`LabelPropagation.one`](toan-do-thi.md#labelpropagationone), [`Louvain.run`](toan-do-thi.md#louvainrun).*

```java 57
public static AlgorithmOutcome groups(InMemoryGraph inMemoryGraph, int[] groups) {
    Map<Integer, Integer> first = new HashMap<>();
    int[] size = new int[inMemoryGraph.size()];
    int[] leader = new int[inMemoryGraph.size()];
    for (int v = 0; v < leader.length; v++) {
        Integer known = first.putIfAbsent(groups[v], v);
        leader[v] = known == null ? v : known;
        size[leader[v]]++;
    }
    Stream<Integer> order = IntStream.range(0, leader.length)
            .boxed()
            .sorted(Comparator.<Integer>comparingInt(v -> -size[leader[v]]).thenComparingInt(v -> leader[v]));
    return new AlgorithmOutcome(
                    true,
                    order.map(v -> new Row(inMemoryGraph.id(v), inMemoryGraph.name(leader[v])))
                            .iterator(),
                    new LinkedHashMap<>())
            .with("groups", first.size())
            .with("largest", IntStream.of(size).max().orElse(0));
}
```

- **Dòng 62.** `Integer known = first.putIfAbsent(groups[v], v);`: Nhóm lấy tên theo đỉnh đầu tiên gặp. Đỉnh được duyệt theo thứ tự cố định nên tên nhóm lần nào cũng như nhau. `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 67.** `boxed` của `IntStream`: đổi `int` thành `Integer` để bỏ vào danh sách được.
- **Dòng 68.** `sorted` của `Stream`: sắp thứ tự. `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này.
- **Dòng 71.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`InMemoryGraph.name`](#inmemorygraphname): ID viết thành chữ, để làm tên nhóm.

### `AlgorithmOutcome.rows`

*Ai gọi: [`CutPoints.edges`](toan-do-thi.md#cutpointsedges), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`FilteredPaths.Found.outcome`](duong-di-va-cau-truc.md#filteredpathsfoundoutcome), [`LabelCounts.count`](duong-di-va-cau-truc.md#labelcountscount), [`Similarities.similar`](duong-di-va-cau-truc.md#similaritiessimilar), [`SpanningTree.run`](duong-di-va-cau-truc.md#spanningtreerun) và 1 chỗ khác.*

```java 78
public static AlgorithmOutcome rows(boolean onVertices, List<Row> rows) {
    return rows(onVertices, rows.iterator());
}
```

### `AlgorithmOutcome.rows (2)`

*Ai gọi: [`Embedding.run`](giong-nhau.md#embeddingrun), [`AlgorithmOutcome.rows`](#algorithmoutcomerows).*

```java 82
public static AlgorithmOutcome rows(boolean onVertices, Iterator<Row> rows) {
    return new AlgorithmOutcome(onVertices, rows, new LinkedHashMap<>());
}
```

### `AlgorithmOutcome.with`

Ghi thêm vào tóm tắt. `summary` là bảng sửa được dù nằm trong `record`: `record` chỉ cấm đổi trường, không cấm sửa bên trong nó.

*Ai gọi: [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.spread`](toan-do-thi.md#pagerankspread) và 18 chỗ khác.*

```java 86
public AlgorithmOutcome with(String name, Object value) {
    summary.put(name, value);
    return this;
}
```

### `AlgorithmOutcome.numbers`

*Ai gọi: [`AlgorithmOutcome.scores`](#algorithmoutcomescores), [`AlgorithmOutcome.counts`](#algorithmoutcomecounts), [`AlgorithmOutcome.distances`](#algorithmoutcomedistances).*

```java 91
private static AlgorithmOutcome numbers(
        InMemoryGraph inMemoryGraph, double[] values, Comparator<Integer> order, boolean whole) {
    Stream<Integer> sorted = IntStream.range(0, values.length)
            .filter(v -> !Double.isNaN(values[v]))
            .boxed()
            .sorted(order);
    return new AlgorithmOutcome(
            true,
            sorted.map(v -> new Row(inMemoryGraph.id(v), whole ? (Object) (long) values[v] : (Object) values[v]))
                    .iterator(),
            new LinkedHashMap<>());
}
```

## `AlgorithmRun.java`

*Lớp, 267 dòng, `algorithm/olap/engine/AlgorithmRun.java`.*

Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng.

Đồ nghề cho mọi thuật toán lớn: nạp đồ thị, chia việc cho nhiều luồng, báo tiến độ, giữ bộ nhớ. Thuật toán chỉ còn việc tính.

**Luật quan trọng: dùng bao nhiêu luồng cũng phải ra cùng một kết quả.** Vì vậy việc luôn được chia theo khúc cố định, không theo số luồng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Random` (số ngẫu nhiên thường).
- Nhiều luồng cùng chạy: `CancellationException` (việc đã bị hủy), `ExecutionException` (việc giao cho luồng khác bị lỗi), `ExecutorService` (nơi nhận việc và phân cho các luồng), `Executors` (tạo sẵn các kiểu `ExecutorService`), `Future` (kết quả sẽ có sau), `TimeUnit` (đơn vị thời gian), `TimeoutException` (chờ quá lâu), `AtomicInteger` (số đếm nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `IntConsumer` (nhận một số nguyên), `IntToDoubleFunction` (số nguyên vào, số thực ra), `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava).

### Khai báo

```java 29
public final class AlgorithmRun implements AutoCloseable {
    /** Ước lượng bộ nhớ cho mỗi đỉnh, mỗi cạnh, gồm cả phần thuật toán dùng để tính. */
    private static final long PER_VERTEX = 400;

    private static final long PER_VERTEX_AND_THREAD = 40;
    private static final long PER_EDGE = 48;
    /** Hàng xóm cả hai chiều phải nằm vừa trong một mảng. */
    private static final int MOST = 1_000_000_000;

    private static final int LOADED = 20;
    private static final int COMPUTED = 90;
    private static final int CHUNK = 1024;

    private final Graph graph;
    private final ExecutionService runner;
    private final CypherFilter cypherFilter;
    private final AlgorithmMemory algorithmMemory;
    private final IntConsumer progress;
    public final AlgorithmParameters algorithmParameters;
    private final int threads;
    private final Thread main = Thread.currentThread();
    private ExecutorService workers;
    private volatile boolean stopped;
    private long taken;
    private final AtomicInteger percent = new AtomicInteger();
```

- **Dòng 29.** `implements`: `AutoCloseable`.
- **Dòng 31.** `private static final long PER_VERTEX = 400;`: Ước lượng byte cho mỗi đỉnh. Thà ước lượng dư: thiếu thì cả máy chủ hết bộ nhớ. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 42.** `graph`: [`Graph`](../catalog/hop-dong.md#graphjava).
- **Dòng 43.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 44.** `cypherFilter`: [`CypherFilter`](#cypherfilterjava). Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa.
- **Dòng 45.** `algorithmMemory`: [`AlgorithmMemory`](#algorithmmemoryjava). Phần bộ nhớ dành cho các thuật toán.
- **Dòng 46.** `progress`: nhận một số nguyên.
- **Dòng 47.** `algorithmParameters`: [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava). Tham số của một lần chạy.
- **Dòng 49.** `private final Thread main = Thread.currentThread();`: Nhớ ai là luồng chính, để chỉ luồng đó báo tiến độ. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.
- **Dòng 50.** `workers`: nơi nhận việc và phân cho các luồng.
- **Dòng 51.** `private volatile boolean stopped;`: `volatile`: luồng này ghi thì luồng kia thấy ngay. Thiếu nó, luồng khác có thể chạy mãi vì vẫn nhìn giá trị cũ. `volatile`: một luồng đổi thì luồng khác thấy ngay.
- **Dòng 53.** `percent`: số đếm nhiều luồng tăng an toàn.

### `AlgorithmRun (tạo)`

- `progress`: nhận số phần trăm đã làm; ném lỗi ra thì việc dừng

*Ai gọi: [`GlobalAlgorithms.run`](#globalalgorithmsrun).*

```java 56
AlgorithmRun(
        Graph graph,
        AlgorithmParameters algorithmParameters,
        ExecutionService runner,
        CypherFilter cypherFilter,
        AlgorithmMemory algorithmMemory,
        IntConsumer progress) {
    this.graph = graph;
    this.algorithmParameters = algorithmParameters;
    this.runner = runner;
    this.cypherFilter = cypherFilter;
    this.algorithmMemory = algorithmMemory;
    this.progress = progress;
    int cores = Runtime.getRuntime().availableProcessors();
    this.threads =
            (int) Math.min(cores, algorithmParameters.whole("compute.parallel", Math.ceilDiv(cores, 2), 1, 1000));
}
```

- **Dòng 63.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 69.** `availableProcessors` của `Runtime`: số lõi của máy.
- **Dòng 71.** `min` của `Math`: lấy số nhỏ hơn.

### `AlgorithmRun.maxStep`

Số vòng lặp tối đa.

*Ai gọi: [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.spread`](toan-do-thi.md#pagerankspread), [`LabelPropagation.one`](toan-do-thi.md#labelpropagationone), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Louvain.run`](toan-do-thi.md#louvainrun) và 1 chỗ khác.*

```java 75
public int maxStep() {
    return (int) algorithmParameters.whole("compute.max_step", 10, 1, 10_000);
}
```

### `AlgorithmRun.load`

Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.

- `weight`: thuộc tính số của cạnh cần nạp cùng; null nếu không cần. Cạnh không có thuộc tính này thì trọng số là `Double.NaN`
- `conditions`: điều kiện viết bằng Cypher về đỉnh `n`; những đỉnh thỏa được ghi vào `InMemoryGraph.marked`

*Ai gọi: [`Centrality.degree`](toan-do-thi.md#centralitydegree), [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.global`](toan-do-thi.md#pagerankglobal) và 22 chỗ khác.*

```java 87
public InMemoryGraph load(String weight, String... conditions) {
    return runner.readAll(
            graph,
            view -> {
                if (weight != null) {
                    DataType type = view.schema().property(weight).dataType();
                    check(type.ordered(), "Thuộc tính '%s' phải là số hoặc thời điểm", weight);
                }
                long vertices = view.countVertices(List.of());
                long edges = view.countEdges(List.of());
                check(vertices <= MOST && edges <= MOST, "Đồ thị quá lớn: tối đa %d đỉnh và %d cạnh", MOST, MOST);
                reserve(vertices * (PER_VERTEX + PER_VERTEX_AND_THREAD * threads) + edges * PER_EDGE);
                return new GraphLoader(this, view, cypherFilter, (int) vertices, (int) edges)
                        .load(weight, conditions);
            },
            this::alive);
}
```

- **Dòng 87.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 88.** [`ExecutionService.readAll`](../execution/hop-dong.md#executionservicejava): Đọc trên một ảnh chụp mà không giới hạn thời gian và số lần đọc, dành cho việc nền phải xem cả đồ thị.
- **Dòng 90.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 93.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. [`PropertyKey.DataType.ordered`](../schema/kieu.md#propertykeydatatypeordered): Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".
- **Dòng 95.** [`LimitedGraphSession.countVertices`](../execution/hop-dong.md#limitedgraphsessioncountvertices): Số đỉnh của các loại này, rỗng là mọi loại. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 96.** [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges): Như `countVertices`, với cạnh.
- **Dòng 98.** Xin bộ nhớ **trước** khi nạp. Không đủ thì từ chối ngay với câu báo rõ ràng.
- **Dòng 102.** [`AlgorithmRun.alive`](#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `AlgorithmRun.read`

Đọc cả đồ thị mà không cần nạp vào bộ nhớ.

*Ai gọi: [`TypedGraph.load`](giong-nhau.md#typedgraphload), [`LabelCounts.countVertices`](duong-di-va-cau-truc.md#labelcountscountvertices), [`LabelCounts.countEdges`](duong-di-va-cau-truc.md#labelcountscountedges).*

```java 106
public <T> T read(Function<LimitedGraphSession, T> work) {
    return runner.readAll(graph, work, this::alive);
}
```

### `AlgorithmRun.match`

Tìm những chỗ khớp với một mẫu viết bằng Cypher.

Cho thuật toán dùng lại Cypher để tìm mẫu, thay vì tự viết bộ tìm riêng.

- `row`: nhận các giá trị khớp với tên trong mẫu, trả về false thì dừng
- Trả về: các tên đó

*Ai gọi: [`SubgraphMatch.run`](duong-di-va-cau-truc.md#subgraphmatchrun).*

```java 116
public List<String> match(String pattern, Predicate<List<Object>> row) {
    List<String> columns = new ArrayList<>();
    runner.readAll(
            graph,
            view -> {
                cypherFilter.run(view, "MATCH " + pattern + "\nRETURN *", columns::addAll, row);
                return null;
            },
            this::alive);
    return columns;
}
```

- **Dòng 121.** `"MATCH " + pattern + "\nRETURN *"`: Người dùng chỉ gõ mẫu, như `(a)-[:quen]->(b)`. Phần còn lại ghép ở đây. `columns::addAll, row`: Hai nơi nhận: tên các cột đưa một lần, rồi từng dòng kết quả.
- **Dòng 124.** `this::alive);`: Hàm để hỏi "có ai bảo dừng chưa".

### `AlgorithmRun.reserve`

Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.

*Ai gọi: [`CutPoints.Search`](toan-do-thi.md#cutpointssearch-tạo), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`TypedGraph.load`](giong-nhau.md#typedgraphload), [`AlgorithmRun.load`](#algorithmrunload), [`Similarities.similar`](duong-di-va-cau-truc.md#similaritiessimilar), [`SpanningTree.run`](duong-di-va-cau-truc.md#spanningtreerun).*

```java 129
public void reserve(long bytes) {
    algorithmMemory.take(bytes);
    taken += bytes;
}
```

### `AlgorithmRun.vertex`

Đỉnh ghi ở ô `field`.

*Ai gọi: [`PageRank.personal`](toan-do-thi.md#pagerankpersonal), [`Triangles.similar`](toan-do-thi.md#trianglessimilar), [`Distances.shortest`](duong-di-va-cau-truc.md#distancesshortest), [`Distances.around`](duong-di-va-cau-truc.md#distancesaround).*

```java 135
public int vertex(InMemoryGraph inMemoryGraph, String field) {
    String id = algorithmParameters.text(field);
    check(id != null, "Chưa nhập '%s'", field);
    return inMemoryGraph.find(field, id);
}
```

- **Dòng 136.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 138.** [`InMemoryGraph.find`](#inmemorygraphfind): Số thứ tự của đỉnh mà người dùng ghi ở ô `field`.

### `AlgorithmRun.sample`

Chọn ra một phần các số từ 0 tới `size - 1`, ít nhất một số. Lần nào cũng chọn như nhau.

*Ai gọi: [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress).*

```java 142
public int[] sample(int size, double rate) {
    return Arrays.stream(shuffled(size), 0, (int) Math.ceil(size * rate))
            .sorted()
            .toArray();
}
```

- **Dòng 143.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. [`AlgorithmRun.shuffled`](#algorithmrunshuffled): Các số từ 0 tới `size - 1` theo thứ tự lộn xộn, nhưng lần nào cũng lộn xộn như nhau.

### `AlgorithmRun.shuffled`

Các số từ 0 tới `size - 1` theo thứ tự lộn xộn, nhưng lần nào cũng lộn xộn như nhau.

*Ai gọi: [`LabelPropagation.one`](toan-do-thi.md#labelpropagationone), [`AlgorithmRun.sample`](#algorithmrunsample).*

```java 149
public int[] shuffled(int size) {
    int[] all = IntStream.range(0, size).toArray();
    Random random = new Random(size);
    for (int i = size - 1; i > 0; i--) {
        int other = random.nextInt(i + 1);
        int kept = all[i];
        all[i] = all[other];
        all[other] = kept;
    }
    return all;
}
```

- **Dòng 151.** `Random random = new Random(size);`: Hạt giống cố định theo kích cỡ: lộn xộn, nhưng lần nào cũng lộn xộn y như nhau. Cách tráo bài này tên là *Fisher–Yates*.

### `AlgorithmRun.each`

Làm `work` cho mọi số từ 0 tới `size - 1`, chia cho các luồng.

*Ai gọi: [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.gather`](toan-do-thi.md#pagerankgather), [`PageRank.spread`](toan-do-thi.md#pagerankspread), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Triangles.triangles`](toan-do-thi.md#trianglestriangles), [`FastRp.of`](giong-nhau.md#fastrpof).*

```java 162
public void each(int size, IntConsumer work) {
    share(Math.ceilDiv(size, CHUNK), chunk -> {
        for (int i = chunk * CHUNK; i < Math.min(size, (chunk + 1) * CHUNK); i++) {
            work.accept(i);
        }
    });
}
```

- **Dòng 163.** [`AlgorithmRun.share`](#algorithmrunshare): Như `each`, dành cho phần việc nặng: mỗi lần nhận đúng một số.

### `AlgorithmRun.sum`

Cộng theo từng khúc cố định rồi mới cộng các khúc, nên dùng bao nhiêu luồng cũng ra đúng một số.

Cộng số thực theo thứ tự khác nhau ra kết quả khác nhau ở chữ số cuối. Chia khúc cố định thì thứ tự không đổi.
Cộng song song mà lần nào chạy cũng ra **đúng một kết quả**.

*Ai gọi: [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.gather`](toan-do-thi.md#pagerankgather), [`PageRank.spread`](toan-do-thi.md#pagerankspread).*

```java 171
public double sum(int size, IntToDoubleFunction value) {
    double[] parts = new double[Math.ceilDiv(size, CHUNK)];
    share(parts.length, chunk -> {
        double sum = 0;
        for (int i = chunk * CHUNK; i < Math.min(size, (chunk + 1) * CHUNK); i++) {
            sum += value.applyAsDouble(i);
        }
        parts[chunk] = sum;
    });
    return Arrays.stream(parts).sum();
}
```

- **Dòng 172.** `new double[Math.ceilDiv(size, CHUNK)]`: Mỗi khúc một ô kết quả. `ceilDiv` là chia làm tròn lên.
- **Dòng 175.** `i < Math.min(size, (chunk + 1) * CHUNK)`: Khúc cuối có thể ngắn hơn.
- **Dòng 180.** `return Arrays.stream(parts).sum();`: Cộng các khúc theo thứ tự cố định. Cộng số thực theo thứ tự khác nhau thì phần lẻ cuối cùng khác nhau, nên không để luồng nào xong trước cộng trước.

### `AlgorithmRun.share`

Như `each`, dành cho phần việc nặng: mỗi lần nhận đúng một số.

*Ai gọi: [`Centrality.fromEach`](toan-do-thi.md#centralityfromeach), [`AlgorithmRun.each`](#algorithmruneach), [`AlgorithmRun.sum`](#algorithmrunsum), [`Similarities.similar`](duong-di-va-cau-truc.md#similaritiessimilar).*

```java 184
public void share(int size, IntConsumer work) {
    AtomicInteger next = new AtomicInteger();
    Runnable worker = () -> {
        for (int i = next.getAndIncrement(); i < size; i = next.getAndIncrement()) {
            alive();
            work.accept(i);
        }
    };
    List<Future<?>> others = new ArrayList<>();
    if (threads > 1 && size > 1) {
        if (workers == null) {
            workers = Executors.newFixedThreadPool(
                    threads - 1,
                    Thread.ofPlatform().daemon().name("algorithm-", 1).factory());
        }
        for (int i = 1; i < Math.min(threads, size); i++) {
            others.add(workers.submit(worker));
        }
    }
    try {
        worker.run();
        for (Future<?> other : others) {
            await(other);
        }
    } catch (RuntimeException | Error e) {
        stopped = true;
        throw e;
    }
}
```

- **Dòng 187.** Mỗi luồng tự lấy số kế tiếp, như lấy số ở ngân hàng. Luồng gặp việc nhẹ sẽ tự lấy được nhiều hơn.
- **Dòng 195.** `workers = Executors.newFixedThreadPool(`: Dùng luồng thật chứ không dùng luồng ảo: việc này là tính toán liên tục, luồng ảo chỉ lợi khi phải chờ. Trừ một vì luồng chính cũng làm.
- **Dòng 197.** `ofPlatform` của `Thread`: luồng thật của hệ điều hành.
- **Dòng 200.** `submit` của `ExecutorService`: giao việc cho nhóm luồng.
- **Dòng 205.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 208.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `AlgorithmRun.await`

*Ai gọi: [`AlgorithmRun.share`](#algorithmrunshare).*

```java 214
private void await(Future<?> other) {
    while (true) {
        try {
            other.get(200, TimeUnit.MILLISECONDS);
            return;
        } catch (TimeoutException e) {
            alive();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException known) {
                throw known;
            }
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng khi đang chờ các luồng khác", e);
        }
    }
}
```

- **Dòng 217.** `other.get(200, TimeUnit.MILLISECONDS);`: Chờ từng đoạn ngắn, giữa chừng xem việc có bị hủy không. `get` của `Future`: chờ kết quả.
- **Dòng 222.** `if (e.getCause() instanceof RuntimeException known) {`: Lỗi ở luồng khác bị bọc trong `ExecutionException`. Gỡ ra để câu báo lỗi gốc tới được người dùng. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 230.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi.

### `AlgorithmRun.alive`

Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.

*Ai gọi: [`LabelPropagation.one`](toan-do-thi.md#labelpropagationone), [`Louvain.move`](toan-do-thi.md#louvainmove), [`Triangles.core`](toan-do-thi.md#trianglescore), [`Embedding.run`](giong-nhau.md#embeddingrun), [`AlgorithmRun.load`](#algorithmrunload), [`AlgorithmRun.read`](#algorithmrunread) và 7 chỗ khác.*

```java 237
public void alive() {
    if (stopped) {
        throw new CancellationException();
    }
    // Chỉ luồng chính được báo tiến độ; các luồng khác dừng theo khi luồng chính dừng.
    if (Thread.currentThread() == main) {
        progress.accept(percent.get());
    }
}
```

### `AlgorithmRun.progress`

Phần tính toán đã xong `done` trên `all` phần.

*Ai gọi: [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`Centrality.fromEach`](toan-do-thi.md#centralityfromeach), [`PageRank.hits`](toan-do-thi.md#pagerankhits), [`PageRank.spread`](toan-do-thi.md#pagerankspread), [`Components.strong`](toan-do-thi.md#componentsstrong), [`CutPoints.Search`](toan-do-thi.md#cutpointssearch-tạo) và 11 chỗ khác.*

```java 248
public void progress(long done, long all) {
    percent.accumulateAndGet(
            LOADED + (int) ((COMPUTED - LOADED) * Math.min(done, all) / Math.max(1, all)), Math::max);
    alive();
}
```

- **Dòng 249.** `percent.accumulateAndGet(`: Lấy số lớn hơn giữa cũ và mới, nên thanh tiến độ không bao giờ lùi dù nhiều luồng cùng báo.
- **Dòng 250.** `max` của `Math`: lấy số lớn hơn.

### `AlgorithmRun.loaded`

Đã nạp được `done` trên `all` đỉnh và cạnh.

*Ai gọi: [`TypedGraph.loaded`](giong-nhau.md#typedgraphloaded), [`GraphLoader.reportLoaded`](#graphloaderreportloaded).*

```java 255
public void loaded(long done, long all) {
    percent.set((int) (LOADED * done / Math.max(1, all)));
}
```

### `AlgorithmRun.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`.*

```java 259
@Override
public void close() {
    stopped = true;
    if (workers != null) {
        workers.shutdownNow();
    }
    algorithmMemory.giveBack(taken);
}
```

- **Dòng 259.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 263.** `shutdownNow` của `ExecutorService`: bảo mọi việc dừng ngay.

## `BreadthFirstSearch.java`

*Lớp, 47 dòng, `algorithm/olap/engine/BreadthFirstSearch.java`.*

Đi theo chiều rộng: hết các đỉnh cách một bước rồi mới tới các đỉnh cách hai bước.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).

### Khai báo

```java 6
public final class BreadthFirstSearch {
    private BreadthFirstSearch() {}
```

### `BreadthFirstSearch.walk`

Ghi khoảng cách từ `source` vào `distance`; đỉnh đã có khoảng cách thì không đi qua nữa.

Loang theo chiều rộng bằng hai mảng, không dùng `Queue` của Java. `queue` vừa là hàng đợi vừa là kết quả: các đỉnh theo thứ tự gần tới xa.

- `most`: không đi xa hơn chừng này bước
- `distance`: khoảng cách của từng đỉnh, lấy từ `unvisited`
- `queue`: nhận các đỉnh tới được, gần đứng trước
- Trả về: số đỉnh tới được, tính cả `source`

*Ai gọi: [`Centrality.DistanceSums.addFrom`](toan-do-thi.md#centralitydistancesumsaddfrom), [`ShortestPathCounter.addPathsFrom`](toan-do-thi.md#shortestpathcounteraddpathsfrom), [`Distances.from`](duong-di-va-cau-truc.md#distancesfrom), [`Distances.depth`](duong-di-va-cau-truc.md#distancesdepth).*

```java 17
public static int walk(
        AlgorithmRun algorithmRun, AdjacencyArray links, int source, int most, int[] distance, int[] queue) {
    distance[source] = 0;
    queue[0] = source;
    int count = 1;
    for (int at = 0; at < count; at++) {
        if (at % 4096 == 0) {
            algorithmRun.alive();
        }
        int v = queue[at];
        if (distance[v] == most) {
            break;
        }
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            int next = links.to()[i];
            if (distance[next] < 0) {
                distance[next] = distance[v] + 1;
                queue[count++] = next;
            }
        }
    }
    return count;
}
```

- **Dòng 24.** [`AlgorithmRun.alive`](#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 32.** `if (distance[next] < 0) {`: -1 là chưa tới. Đã có khoảng cách thì đường này không thể ngắn hơn.

### `BreadthFirstSearch.unvisited`

Chưa tới đỉnh nào: mọi chỗ là -1.

*Ai gọi: [`Components.strong`](toan-do-thi.md#componentsstrong), [`CutPoints.Search`](toan-do-thi.md#cutpointssearch-tạo), [`Louvain.number`](toan-do-thi.md#louvainnumber), [`Distances.from`](duong-di-va-cau-truc.md#distancesfrom), [`Distances.depth`](duong-di-va-cau-truc.md#distancesdepth), [`FilteredPaths.Cycles`](duong-di-va-cau-truc.md#filteredpathscycles-tạo) và 1 chỗ khác.*

```java 42
public static int[] unvisited(int size) {
    int[] distance = new int[size];
    Arrays.fill(distance, -1);
    return distance;
}
```

- **Dòng 44.** `fill` của `Arrays`: điền một giá trị vào cả mảng.

## `CypherFilter.java`

*Bean, 65 dòng, `algorithm/olap/engine/CypherFilter.java`.*

Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa.

Ô "chỉ lấy đỉnh thỏa điều kiện" trên màn hình được viết bằng Cypher. Lớp này ghép điều kiện vào một câu đủ rồi nhờ [`CypherEngine`](../query/cu-phap.md#cypherenginejava) chạy.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`QueryEngine`](../query/hop-dong.md#queryenginejava), [`Language`](../query/hop-dong.md#languagejava), [`Query`](../query/hop-dong.md#queryjava).

### Khai báo

```java 17
@Component
public class CypherFilter {
    private final QueryEngine engine;
```

- **Dòng 17.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 19.** `engine`: [`QueryEngine`](../query/hop-dong.md#queryenginejava). Hiểu và chạy một ngôn ngữ truy vấn.

### `CypherFilter (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 21
CypherFilter(List<QueryEngine> engines) {
    this.engine = engines.stream()
            .filter(one -> one.language() == Language.CYPHER)
            .findFirst()
            .orElseThrow();
}
```

- **Dòng 22.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 23.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 24.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 25.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `CypherFilter.vertices`

Lấy những đỉnh thỏa điều kiện, trong đó `n` là đỉnh.

*Ai gọi: [`GraphLoader.loadVertices`](#graphloaderloadvertices), [`GraphLoader.mark`](#graphloadermark).*

```java 29
void vertices(LimitedGraphSession view, String condition, Consumer<Vertex> found) {
    select(view, "MATCH (n) WHERE " + condition + "\nRETURN n", Vertex.class, found);
}
```

### `CypherFilter.edges`

Lấy những cạnh thỏa điều kiện, trong đó `r` là cạnh.

*Ai gọi: [`GraphLoader.loadEdges`](#graphloaderloadedges).*

```java 34
void edges(LimitedGraphSession view, String condition, Consumer<Edge> found) {
    select(view, "MATCH ()-[r]->() WHERE " + condition + "\nRETURN r", Edge.class, found);
}
```

### `CypherFilter.select`

*Ai gọi: [`CypherFilter.vertices`](#cypherfiltervertices), [`CypherFilter.edges`](#cypherfilteredges).*

```java 38
private <T> void select(LimitedGraphSession view, String text, Class<T> type, Consumer<T> found) {
    run(view, text, names -> {}, row -> {
        check(
                type.isInstance(row.getFirst()),
                "Chỉ được viết điều kiện, không viết thêm phần khác của câu truy vấn");
        found.accept(type.cast(row.getFirst()));
        return true;
    });
}
```

- **Dòng 40.** `check(`: Người dùng có thể gõ `true RETURN 1 //` để thoát ra khỏi chỗ điều kiện. Kết quả không phải đỉnh thì báo lỗi. Dù sao câu cũng chạy trong giao dịch chỉ đọc.
- **Dòng 41.** `isInstance` của `Class`: đối tượng có thuộc kiểu này không. `getFirst` của `List`: phần tử đầu.
- **Dòng 43.** `cast` của `Class`: coi đối tượng là kiểu này.

### `CypherFilter.run`

- `row`: nhận từng dòng kết quả, trả về false thì dừng

*Ai gọi: [`AlgorithmRun.match`](#algorithmrunmatch), [`CypherFilter.select`](#cypherfilterselect).*

```java 49
void run(LimitedGraphSession view, String text, Consumer<List<String>> columns, Predicate<List<Object>> row) {
    engine.run(view, new Query(Language.CYPHER, text, null), new QueryEngine.Output() {
        private boolean enough;

        @Override
        public void columns(List<String> names) {
            columns.accept(names);
        }

        @Override
        public boolean row(List<Object> values) {
            enough = enough || !row.test(values);
            return !enough;
        }
    });
}
```

- **Dòng 50.** [`QueryEngine.run`](../query/hop-dong.md#queryenginejava): Chạy câu và đưa từng dòng kết quả cho `output`.

## `GlobalAlgorithm.java`

*Interface, 15 dòng, `algorithm/olap/engine/GlobalAlgorithm.java`.*

Một thuật toán tính trên toàn đồ thị.

Giống [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), khác ở chỗ nhận [`AlgorithmRun`](#algorithmrunjava) (cả đồ thị, nhiều luồng) và trả [`AlgorithmOutcome`](#algorithmoutcomejava) (hàng triệu dòng).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 6
@FunctionalInterface
public interface GlobalAlgorithm {
    AlgorithmOutcome run(AlgorithmRun algorithmRun);
```

- **Dòng 6.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 7.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 8.** `run`. Ai gọi: [`GlobalAlgorithms.run`](#globalalgorithmsrun).

### `GlobalAlgorithm.Group`

Những thuật toán gần giống nhau được viết chung một lớp.

```java 11
interface Group {
    /** Tên mà màn hình gửi lên → thuật toán. */
    Map<String, GlobalAlgorithm> algorithms();
}
```

- **Dòng 13.** `algorithms`. Người làm: [`Centrality.algorithms`](toan-do-thi.md#centralityalgorithms), [`PageRank.algorithms`](toan-do-thi.md#pagerankalgorithms), [`Components.algorithms`](toan-do-thi.md#componentsalgorithms), [`CutPoints.algorithms`](toan-do-thi.md#cutpointsalgorithms), [`LabelPropagation.algorithms`](toan-do-thi.md#labelpropagationalgorithms) và 11 lớp khác. Ai gọi: [`GlobalAlgorithms`](#globalalgorithms-tạo).

## `GlobalAlgorithms.java`

*Bean, 58 dòng, `algorithm/olap/engine/GlobalAlgorithms.java`.*

Mọi thuật toán tính trên toàn đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `IntConsumer` (nhận một số nguyên).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](../execution/hop-dong.md#executionservicejava).

### Khai báo

```java 16
@Component
public class GlobalAlgorithms {
    private final Map<String, GlobalAlgorithm> algorithms = new HashMap<>();
    private final ExecutionService runner;
    private final CypherFilter cypherFilter;
    private final AlgorithmMemory algorithmMemory;
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `algorithms`: bảng tra từ khóa ra giá trị.
- **Dòng 19.** `runner`: [`ExecutionService`](../execution/hop-dong.md#executionservicejava). Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.
- **Dòng 20.** `cypherFilter`: [`CypherFilter`](#cypherfilterjava). Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa.
- **Dòng 21.** `algorithmMemory`: [`AlgorithmMemory`](#algorithmmemoryjava). Phần bộ nhớ dành cho các thuật toán.

### `GlobalAlgorithms (tạo)`

*Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`.*

```java 23
public GlobalAlgorithms(
        List<GlobalAlgorithm.Group> groups,
        ExecutionService runner,
        CypherFilter cypherFilter,
        AlgorithmMemory algorithmMemory) {
    groups.forEach(group -> algorithms.putAll(group.algorithms()));
    this.runner = runner;
    this.cypherFilter = cypherFilter;
    this.algorithmMemory = algorithmMemory;
}
```

- **Dòng 28.** `forEach` của `Iterable`: làm một việc với từng phần tử. [`GlobalAlgorithm.Group.algorithms`](#globalalgorithmgroup): Tên mà màn hình gửi lên → thuật toán.

### `GlobalAlgorithms.check`

Báo lỗi nếu không có thuật toán này.

*Ai gọi: [`AlgorithmService.submit`](dich-vu.md#algorithmservicesubmit), [`GlobalAlgorithms.run`](#globalalgorithmsrun).*

```java 35
public void check(String name) {
    if (!algorithms.containsKey(name)) {
        throw missing("Không có thuật toán '%s'", name);
    }
}
```

### `GlobalAlgorithms.run`

- `progress`: nhận số phần trăm đã làm; ném lỗi ra thì việc dừng
- `use`: dùng kết quả. Trong lúc dùng, thuật toán vẫn giữ phần bộ nhớ đã xin, vì các dòng kết quả còn lấy từ đó ra

*Ai gọi: [`AlgorithmTask.compute`](dich-vu.md#algorithmtaskcompute). Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`, `SpeedCheck`.*

```java 46
public <T> T run(
        Graph graph,
        String name,
        Map<String, Object> params,
        IntConsumer progress,
        Function<AlgorithmOutcome, T> use) {
    check(name);
    try (AlgorithmRun algorithmRun = new AlgorithmRun(
            graph, new AlgorithmParameters(null, params), runner, cypherFilter, algorithmMemory, progress)) {
        return use.apply(algorithms.get(name).run(algorithmRun));
    }
}
```

- **Dòng 52.** [`GlobalAlgorithms.check`](#globalalgorithmscheck): Báo lỗi nếu không có thuật toán này.
- **Dòng 53.** `try (AlgorithmRun algorithmRun = new AlgorithmRun(`: `try` có tài nguyên: xong hay lỗi thì `job.close()` cũng chạy, trả bộ nhớ và dừng các luồng. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 55.** `return use.apply(algorithms.get(name).run(algorithmRun));`: Kết quả được **dùng ngay bên trong** `try`. Các dòng kết quả là lười, lấy tới đâu tính tới đó, nên phải lấy hết trước khi trả bộ nhớ.

## `GraphLoader.java`

*Lớp, 144 dòng, `algorithm/olap/engine/GraphLoader.java`.*

Nạp đồ thị từ kho vào `InMemoryGraph`: đánh số các đỉnh trước, rồi ghi mỗi cạnh thành hai số. Bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneOffset` (độ lệch so với giờ gốc).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `BitSet` (dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 21
final class GraphLoader {
    private final AlgorithmRun algorithmRun;
    private final LimitedGraphSession view;
    private final CypherFilter cypherFilter;
    /** Số đỉnh và số cạnh trong kho, chưa trừ những cái bị bỏ. */
    private final int vertices;

    private final int edges;

    /** Số thứ tự → ID của đỉnh, và ngược lại. */
    private final Object[] ids;

    private final Map<Object, Integer> numbers;
    private final int[] from;
    private final int[] to;
    /** Null là không cần trọng số. */
    private double[] weights;

    private int edgesLoaded;
```

- **Dòng 22.** `algorithmRun`: [`AlgorithmRun`](#algorithmrunjava). Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng.
- **Dòng 23.** `view`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 24.** `cypherFilter`: [`CypherFilter`](#cypherfilterjava). Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa.
- **Dòng 33.** `numbers`: bảng tra từ khóa ra giá trị.

### `GraphLoader (tạo)`

*Ai gọi: [`AlgorithmRun.load`](#algorithmrunload).*

```java 41
GraphLoader(
        AlgorithmRun algorithmRun, LimitedGraphSession view, CypherFilter cypherFilter, int vertices, int edges) {
    this.algorithmRun = algorithmRun;
    this.view = view;
    this.cypherFilter = cypherFilter;
    this.vertices = vertices;
    this.edges = edges;
    this.ids = new Object[vertices];
    this.numbers = HashMap.newHashMap(vertices);
    this.from = new int[edges];
    this.to = new int[edges];
}
```

### `GraphLoader.load`

- `weight`: thuộc tính số của cạnh cần nạp cùng, null nếu không cần
- `conditions`: những điều kiện mà đỉnh nào thỏa thì được đánh dấu

*Ai gọi: [`AlgorithmRun.load`](#algorithmrunload).*

```java 58
InMemoryGraph load(String weight, String... conditions) {
    loadVertices();
    loadEdges(weight);
    List<BitSet> marked = Arrays.stream(conditions).map(this::mark).toList();
    int size = numbers.size();
    return new InMemoryGraph(
            size == vertices ? ids : Arrays.copyOf(ids, size),
            numbers,
            AdjacencyArray.of(size, edgesLoaded, from, to, weights),
            AdjacencyArray.of(size, edgesLoaded, to, from, weights),
            marked);
}
```

- **Dòng 61.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 66.** [`AdjacencyArray.of`](#adjacencyarrayof): Xếp `count` cạnh đi từ `from` tới `to` theo đỉnh xuất phát, giữ nguyên thứ tự trong mỗi đỉnh.

### `GraphLoader.loadVertices`

*Ai gọi: [`GraphLoader.load`](#graphloaderload).*

```java 71
private void loadVertices() {
    String condition = algorithmRun.algorithmParameters.text("filter.vertex_expr");
    if (condition != null) {
        cypherFilter.vertices(view, condition, this::addVertex);
    } else {
        forEach(view.vertices(Search.all()), this::addVertex);
    }
}
```

- **Dòng 72.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 74.** [`CypherFilter.vertices`](#cypherfiltervertices): Lấy những đỉnh thỏa điều kiện, trong đó `n` là đỉnh.

### `GraphLoader.addVertex`

*Ai gọi: [`GraphLoader.loadVertices`](#graphloaderloadvertices).*

```java 80
private void addVertex(Vertex vertex) {
    int number = numbers.size();
    if (numbers.putIfAbsent(vertex.id(), number) == null) {
        ids[number] = vertex.id();
        reportLoaded(number);
    }
}
```

### `GraphLoader.loadEdges`

*Ai gọi: [`GraphLoader.load`](#graphloaderload).*

```java 88
private void loadEdges(String weight) {
    weights = weight == null ? null : new double[edges];
    Consumer<Edge> add = edge -> addEdge(edge, weight);
    String condition = algorithmRun.algorithmParameters.text("filter.edge_expr");
    if (condition != null) {
        cypherFilter.edges(view, condition, add);
    } else {
        forEach(view.edges(Search.all()), add);
    }
}
```

- **Dòng 90.** [`GraphLoader.addEdge`](#graphloaderaddedge): Cạnh có một đầu đã bị bỏ thì cũng bỏ.
- **Dòng 93.** [`CypherFilter.edges`](#cypherfilteredges): Lấy những cạnh thỏa điều kiện, trong đó `r` là cạnh.

### `GraphLoader.addEdge`

Cạnh có một đầu đã bị bỏ thì cũng bỏ.

*Ai gọi: [`GraphLoader.loadEdges`](#graphloaderloadedges).*

```java 100
private void addEdge(Edge edge, String weight) {
    Integer source = numbers.get(edge.source());
    Integer target = numbers.get(edge.target());
    if (source == null || target == null) {
        return;
    }
    int number = edgesLoaded++;
    from[number] = source;
    to[number] = target;
    if (weights != null) {
        weights[number] = weightOf(edge.properties().get(weight));
    }
    reportLoaded(vertices + (long) number);
}
```

- **Dòng 110.** [`GraphLoader.weightOf`](#graphloaderweightof): Thời điểm thì tính bằng số mili giây.

### `GraphLoader.weightOf`

Thời điểm thì tính bằng số mili giây.

*Ai gọi: [`GraphLoader.addEdge`](#graphloaderaddedge).*

```java 116
private static double weightOf(Object value) {
    return switch (value) {
        case Number number -> number.doubleValue();
        case LocalDateTime time -> time.toInstant(ZoneOffset.UTC).toEpochMilli();
        case null, default -> Double.NaN;
    };
}
```

- **Dòng 117.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 119.** `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.

### `GraphLoader.mark`

*Ai gọi: [`GraphLoader.load`](#graphloaderload).*

```java 124
private BitSet mark(String condition) {
    BitSet marks = new BitSet(vertices);
    cypherFilter.vertices(view, condition, vertex -> {
        Integer number = numbers.get(vertex.id());
        if (number != null) {
            marks.set(number);
        }
    });
    return marks;
}
```

- **Dòng 125.** `BitSet marks = new BitSet(vertices);`: Đánh dấu một triệu đỉnh chỉ tốn 125 KB, vì mỗi đỉnh một bit.
- **Dòng 129.** `set` của `BitSet`: đánh dấu số này là "có".

### `GraphLoader.reportLoaded`

*Ai gọi: [`GraphLoader.addVertex`](#graphloaderaddvertex), [`GraphLoader.addEdge`](#graphloaderaddedge).*

```java 135
private void reportLoaded(long done) {
    algorithmRun.loaded(done, (long) vertices + edges);
}
```

- **Dòng 136.** [`AlgorithmRun.loaded`](#algorithmrunloaded): Đã nạp được `done` trên `all` đỉnh và cạnh.

### `GraphLoader.forEach`

*Ai gọi: [`GraphLoader.loadVertices`](#graphloaderloadvertices), [`GraphLoader.loadEdges`](#graphloaderloadedges).*

```java 139
private static <T> void forEach(Stream<T> all, Consumer<T> work) {
    try (all) {
        all.forEach(work);
    }
}
```

- **Dòng 141.** `forEach` của `Stream`: làm một việc với từng phần tử.

## `InMemoryGraph.java`

*Lớp, 80 dòng, `algorithm/olap/engine/InMemoryGraph.java`.*

Cả đồ thị trong bộ nhớ. Đỉnh được đánh số từ 0 theo thứ tự trong kho, nên lần nào nạp cũng được cùng số.

Cả đồ thị đã nạp. ID thật (chữ, số, UUID) chỉ dùng ở hai đầu. Ở giữa, mỗi đỉnh là một số từ 0, vì mảng đánh theo số nhanh hơn `Map` rất nhiều.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `BitSet` (dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 13
public final class InMemoryGraph {
    private final Object[] ids;
    private final Map<Object, Integer> numbers;
    /** Cạnh đi ra từ mỗi đỉnh. */
    public final AdjacencyArray out;
    /** Cạnh đi vào mỗi đỉnh. */
    public final AdjacencyArray in;
    /** Với từng điều kiện đã hỏi lúc nạp: những đỉnh thỏa điều kiện đó. */
    public final List<BitSet> marked;

    private AdjacencyArray both;
    private AdjacencyArray simple;

    InMemoryGraph(
            Object[] ids, Map<Object, Integer> numbers, AdjacencyArray out, AdjacencyArray in, List<BitSet> marked) {
        this.ids = ids;
        this.numbers = numbers;
        this.out = out;
        this.in = in;
        this.marked = marked;
    }
```

- **Dòng 15.** `numbers`: bảng tra từ khóa ra giá trị.

### `InMemoryGraph.size`

*Ai gọi: [`Centrality.degree`](toan-do-thi.md#centralitydegree), [`Centrality.closeness`](toan-do-thi.md#centralitycloseness), [`Centrality.betweenness`](toan-do-thi.md#centralitybetweenness), [`Centrality.stress`](toan-do-thi.md#centralitystress), [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`Centrality.through`](toan-do-thi.md#centralitythrough) và 23 chỗ khác.*

```java 35
public int size() {
    return ids.length;
}
```

### `InMemoryGraph.id`

*Ai gọi: [`CutPoints.edges`](toan-do-thi.md#cutpointsedges), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Louvain.first`](toan-do-thi.md#louvainfirst), [`AlgorithmOutcome.groups`](#algorithmoutcomegroups), [`AlgorithmOutcome.numbers`](#algorithmoutcomenumbers), [`FilteredPaths.Found.add`](duong-di-va-cau-truc.md#filteredpathsfoundadd) và 3 chỗ khác.*

```java 39
public Object id(int vertex) {
    return ids[vertex];
}
```

### `InMemoryGraph.name`

ID viết thành chữ, để làm tên nhóm.

*Ai gọi: [`AlgorithmOutcome.groups`](#algorithmoutcomegroups).*

```java 44
String name(int vertex) {
    return Values.show(ids[vertex]).toString();
}
```

- **Dòng 45.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

### `InMemoryGraph.find`

Số thứ tự của đỉnh mà người dùng ghi ở ô `field`.

*Ai gọi: [`AlgorithmRun.vertex`](#algorithmrunvertex).*

```java 49
int find(String field, Object id) {
    return LimitedGraphSession.meanings(id)
            .filter(numbers::containsKey)
            .map(numbers::get)
            .findFirst()
            .orElseThrow(() -> missing("Không có đỉnh '%s' ở '%s'", id, field));
}
```

- **Dòng 50.** [`LimitedGraphSession.meanings`](../execution/hop-dong.md#limitedgraphsessionmeanings): Những ID mà người dùng có thể muốn nói tới.

### `InMemoryGraph.links`

*Ai gọi: [`Centrality.eigenvector`](toan-do-thi.md#centralityeigenvector), [`Distances.around`](duong-di-va-cau-truc.md#distancesaround), [`RandomWalks.run`](duong-di-va-cau-truc.md#randomwalksrun), [`Similarities.similar`](duong-di-va-cau-truc.md#similaritiessimilar).*

```java 57
public AdjacencyArray links(Direction direction) {
    return switch (direction) {
        case OUT -> out;
        case IN -> in;
        case BOTH -> both();
    };
}
```

- **Dòng 61.** [`InMemoryGraph.both`](#inmemorygraphboth): Hàng xóm ở cả hai chiều.

### `InMemoryGraph.both`

Hàng xóm ở cả hai chiều. Hai đỉnh nối nhau bằng nhiều cạnh thì xuất hiện nhiều lần.

*Ai gọi: [`CutPoints.edges`](toan-do-thi.md#cutpointsedges), [`LabelPropagation.one`](toan-do-thi.md#labelpropagationone), [`LabelPropagation.many`](toan-do-thi.md#labelpropagationmany), [`Louvain.first`](toan-do-thi.md#louvainfirst), [`InMemoryGraph.links`](#inmemorygraphlinks), [`InMemoryGraph.simple`](#inmemorygraphsimple) và 1 chỗ khác.*

```java 66
public AdjacencyArray both() {
    if (both == null) {
        both = out.and(in);
    }
    return both;
}
```

- **Dòng 67.** `if (both == null) {`: Chỉ tính khi có người hỏi, rồi giữ lại. Tên: *lazy initialization*. An toàn vì chỉ luồng chính gọi lần đầu.
- **Dòng 68.** [`AdjacencyArray.and`](#adjacencyarrayand): Hàng xóm của cả hai bên gộp lại.

### `InMemoryGraph.simple`

Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó.

Dạng "tập hàng xóm": không lặp, không có chính mình, xếp tăng dần. Đếm tam giác và tìm khung cần dạng này.

*Ai gọi: [`CutPoints.vertices`](toan-do-thi.md#cutpointsvertices), [`CutPoints.edges`](toan-do-thi.md#cutpointsedges), [`Triangles.count`](toan-do-thi.md#trianglescount), [`Triangles.clustering`](toan-do-thi.md#trianglesclustering), [`Triangles.core`](toan-do-thi.md#trianglescore), [`Triangles.similar`](toan-do-thi.md#trianglessimilar) và 3 chỗ khác.*

```java 74
public AdjacencyArray simple() {
    if (simple == null) {
        simple = both().distinct();
    }
    return simple;
}
```

- **Dòng 76.** [`AdjacencyArray.distinct`](#adjacencyarraydistinct): Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó.

## `UnionFind.java`

*Lớp, 48 dòng, `algorithm/olap/engine/UnionFind.java`.*

Gộp các đỉnh nối nhau thành nhóm (Union-Find). Mỗi đỉnh nhớ một đỉnh khác cùng nhóm, lần theo tới cuối thì ra đỉnh đại diện của nhóm.

### Khai báo

```java 7
public final class UnionFind {
    private UnionFind() {}
```

### `UnionFind.connected`

Nhóm của từng đỉnh, không xét chiều cạnh. Nhóm mang số của đỉnh nhỏ nhất trong đó.

Tên: *Union-Find*. Lúc đầu mỗi đỉnh là một nhóm. Gặp cạnh thì nhập hai nhóm. Mỗi nhóm có một "trưởng", là đỉnh có số nhỏ nhất.

- `within`: chỉ gộp hai đỉnh có cùng giá trị ở đây; null là gộp mọi đỉnh nối nhau

*Ai gọi: [`Components.weak`](toan-do-thi.md#componentsweak), [`Louvain.run`](toan-do-thi.md#louvainrun), [`GraphSummary.run`](duong-di-va-cau-truc.md#graphsummaryrun).*

```java 15
public static int[] connected(AlgorithmRun algorithmRun, AdjacencyArray links, int[] within) {
    int[] parent = new int[links.size()];
    for (int v = 0; v < parent.length; v++) {
        parent[v] = v;
    }
    for (int v = 0; v < parent.length; v++) {
        if (v % 4096 == 0) {
            algorithmRun.progress(v, parent.length);
        }
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            int other = links.to()[i];
            if (within == null || within[v] == within[other]) {
                int a = root(parent, v);
                int b = root(parent, other);
                parent[Math.max(a, b)] = Math.min(a, b);
            }
        }
    }
    for (int v = 0; v < parent.length; v++) {
        parent[v] = root(parent, v);
    }
    return parent;
}
```

- **Dòng 22.** [`AlgorithmRun.progress`](#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 27.** [`UnionFind.root`](#unionfindroot): Đỉnh đại diện của nhóm.
- **Dòng 29.** `parent[Math.max(a, b)] = Math.min(a, b);`: Trưởng nhóm số lớn trỏ về trưởng nhóm số nhỏ.

### `UnionFind.root`

Đỉnh đại diện của nhóm. Lần đi qua thì rút ngắn đường luôn, để lần sau đi nhanh hơn.

*Ai gọi: [`UnionFind.connected`](#unionfindconnected), [`SpanningTree.run`](duong-di-va-cau-truc.md#spanningtreerun).*

```java 40
public static int root(int[] parent, int vertex) {
    int at = vertex;
    while (parent[at] != at) {
        parent[at] = parent[parent[at]];
        at = parent[at];
    }
    return at;
}
```

- **Dòng 40.** `public static int root(int[] parent, int vertex) {`: Vừa đi tìm trưởng vừa rút ngắn đường cho lần sau. Không có dòng này thì một chuỗi dài một triệu đỉnh phải đi lại từ đầu mỗi lần hỏi. Tên: *path halving*.

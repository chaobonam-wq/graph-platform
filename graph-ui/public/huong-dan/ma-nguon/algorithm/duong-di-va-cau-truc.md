# Đường đi và cấu trúc

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Distances.java`](#distancesjava) | Bean | Khoảng cách tính bằng số cạnh, tìm theo chiều rộng. |
| [`FilteredPaths.java`](#filteredpathsjava) | Bean | Tìm mọi đường đi thỏa điều kiện. |
| [`RandomWalks.java`](#randomwalksjava) | Bean | Từ mỗi đỉnh, đi vài lượt ngẫu nhiên theo cạnh và ghi lại đường đi. |
| [`GraphSummary.java`](#graphsummaryjava) | Bean | Những con số nói lên hình dáng của cả đồ thị, hoặc của phần được lọc ra. |
| [`LabelCounts.java`](#labelcountsjava) | Bean | Đếm đỉnh hoặc cạnh của từng loại. |
| [`Similarities.java`](#similaritiesjava) | Bean | Với mỗi đỉnh, tìm những đỉnh có hàng xóm giống nó nhất. |
| [`SpanningTree.java`](#spanningtreejava) | Bean | Bộ khung của đồ thị: giữ ít cạnh nhất mà những đỉnh vốn nối được với nhau vẫn nối được, và tổng trọng số nhỏ nhất (Kruskal). |
| [`SubgraphMatch.java`](#subgraphmatchjava) | Bean | Tìm mọi chỗ trong đồ thị khớp với một mẫu nhỏ. |

## `Distances.java`

*Bean, 91 dòng, `algorithm/olap/path/Distances.java`.*

Khoảng cách tính bằng số cạnh, tìm theo chiều rộng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 15
@Component
class Distances implements GlobalAlgorithm.Group {
```

- **Dòng 15.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 16.** `implements`: `GlobalAlgorithm.Group`.

### `Distances.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 17
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("sssp", Distances::shortest, "kout", Distances::around, "depth", Distances::depth);
}
```

- **Dòng 17.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 19.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. [`Distances.shortest`](#distancesshortest): Từ một đỉnh đi theo chiều cạnh, mỗi đỉnh cách nó mấy bước. [`Distances.around`](#distancesaround): Các đỉnh cách một đỉnh không quá số bước cho trước. [`Distances.depth`](#distancesdepth): Trong mỗi phần liền nhau, lấy một đỉnh ở rìa làm tầng 1 rồi đếm tầng của các đỉnh còn lại, không xét chiều cạnh. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `Distances.shortest`

Từ một đỉnh đi theo chiều cạnh, mỗi đỉnh cách nó mấy bước.

*Ai gọi: [`Distances.algorithms`](#distancesalgorithms).*

```java 23
private static AlgorithmOutcome shortest(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    return from(
            algorithmRun,
            inMemoryGraph,
            inMemoryGraph.out,
            algorithmRun.vertex(inMemoryGraph, "sssp.source"),
            Integer.MAX_VALUE);
}
```

- **Dòng 24.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 29.** [`AlgorithmRun.vertex`](may-toan-do-thi.md#algorithmrunvertex): Đỉnh ghi ở ô `field`.

### `Distances.around`

Các đỉnh cách một đỉnh không quá số bước cho trước.

*Ai gọi: [`Distances.algorithms`](#distancesalgorithms).*

```java 34
private static AlgorithmOutcome around(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray =
            inMemoryGraph.links(algorithmRun.algorithmParameters.choice("kout.direction", Direction.BOTH));
    return from(
            algorithmRun,
            inMemoryGraph,
            adjacencyArray,
            algorithmRun.vertex(inMemoryGraph, "kout.source"),
            algorithmRun.maxStep());
}
```

- **Dòng 43.** [`AlgorithmRun.maxStep`](may-toan-do-thi.md#algorithmrunmaxstep): Số vòng lặp tối đa.

### `Distances.from`

*Ai gọi: [`Distances.shortest`](#distancesshortest), [`Distances.around`](#distancesaround).*

```java 46
private static AlgorithmOutcome from(
        AlgorithmRun algorithmRun,
        InMemoryGraph inMemoryGraph,
        AdjacencyArray adjacencyArray,
        int source,
        int most) {
    int[] distance = BreadthFirstSearch.unvisited(inMemoryGraph.size());
    int reached = BreadthFirstSearch.walk(
            algorithmRun, adjacencyArray, source, most, distance, new int[inMemoryGraph.size()]);
    return AlgorithmOutcome.distances(inMemoryGraph, distance).with("reached", reached);
}
```

- **Dòng 52.** [`BreadthFirstSearch.unvisited`](may-toan-do-thi.md#breadthfirstsearchunvisited): Chưa tới đỉnh nào: mọi chỗ là -1.
- **Dòng 53.** [`BreadthFirstSearch.walk`](may-toan-do-thi.md#breadthfirstsearchwalk): Ghi khoảng cách từ `source` vào `distance`; đỉnh đã có khoảng cách thì không đi qua nữa.
- **Dòng 54.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 55.** [`AlgorithmOutcome.distances`](may-toan-do-thi.md#algorithmoutcomedistances): Mỗi đỉnh cách nơi xuất phát mấy bước, số âm là không tới được.

### `Distances.depth`

Trong mỗi phần liền nhau, lấy một đỉnh ở rìa làm tầng 1 rồi đếm tầng của các đỉnh còn lại, không xét chiều cạnh. Rìa là đỉnh xa nhất tính từ đỉnh đầu tiên của phần đó.

*Ai gọi: [`Distances.algorithms`](#distancesalgorithms).*

```java 62
private static AlgorithmOutcome depth(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray = inMemoryGraph.both();
    int[] first = BreadthFirstSearch.unvisited(inMemoryGraph.size());
    int[] depth = BreadthFirstSearch.unvisited(inMemoryGraph.size());
    int[] queue = new int[inMemoryGraph.size()];
    int done = 0;
    for (int v = 0; v < inMemoryGraph.size(); v++) {
        if (first[v] >= 0) {
            continue;
        }
        int reached = BreadthFirstSearch.walk(algorithmRun, adjacencyArray, v, Integer.MAX_VALUE, first, queue);
        int edge = queue[0];
        for (int i = 1; i < reached; i++) {
            int other = queue[i];
            if (first[other] > first[edge] || first[other] == first[edge] && other < edge) {
                edge = other;
            }
        }
        BreadthFirstSearch.walk(algorithmRun, adjacencyArray, edge, Integer.MAX_VALUE, depth, queue);
        done += reached;
        algorithmRun.progress(done, inMemoryGraph.size());
    }
    for (int v = 0; v < depth.length; v++) {
        depth[v]++;
    }
    return AlgorithmOutcome.distances(inMemoryGraph, depth)
            .with("deepest", Arrays.stream(depth).max().orElse(0));
}
```

- **Dòng 64.** [`InMemoryGraph.both`](may-toan-do-thi.md#inmemorygraphboth): Hàng xóm ở cả hai chiều.
- **Dòng 71.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 81.** Loang lần một để tìm đỉnh ở rìa, loang lần hai từ rìa đó để đánh số tầng.
- **Dòng 83.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 89.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.

## `FilteredPaths.java`

*Bean, 307 dòng, `algorithm/olap/path/FilteredPaths.java`.*

Tìm mọi đường đi thỏa điều kiện. Đường không đi qua đỉnh nào hai lần.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Entry` (một cặp khóa và giá trị), `TreeMap` (bảng tra luôn sắp theo khóa).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 21
@Component
class FilteredPaths implements GlobalAlgorithm.Group {
    /** Mỗi lần chạy trả về tối đa chừng này đường. */
    private static final int MOST = 100_000;

    private static final int LONGEST = 100;
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `implements`: `GlobalAlgorithm.Group`.
- **Dòng 24.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `FilteredPaths.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 28
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("cycle_detection", FilteredPaths::cycles, "links", FilteredPaths::links);
}
```

- **Dòng 28.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 30.** [`FilteredPaths.cycles`](#filteredpathscycles): Đường đi rồi quay về chỗ cũ. [`FilteredPaths.links`](#filteredpathslinks): Các đường đi theo chiều cạnh, từ đỉnh thỏa `links.start` tới đỉnh thỏa `links.end`.

### `FilteredPaths.Found`

Các đường đã tìm được.

```java 34
private static final class Found {
    private final InMemoryGraph inMemoryGraph;
    private final long most;
    private final List<Row> rows = new ArrayList<>();
    private boolean more;

    public Found(InMemoryGraph inMemoryGraph, long most) {
        this.inMemoryGraph = inMemoryGraph;
        this.most = most;
    }
```

- **Dòng 35.** `inMemoryGraph`: [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava). Cả đồ thị trong bộ nhớ. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 37.** `rows`: danh sách có thứ tự.
- **Dòng 41.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `FilteredPaths.Found.add`

Trả về false nếu đã đủ.

*Ai gọi: [`FilteredPaths.Cycles.extend`](#filteredpathscyclesextend), [`FilteredPaths.Walks.extend`](#filteredpathswalksextend).*

```java 46
boolean add(int[] path, int length) {
    if (rows.size() == most) {
        more = true;
        return false;
    }
    rows.add(new Row(
            inMemoryGraph.id(path[0]),
            Arrays.stream(path, 0, length).mapToObj(inMemoryGraph::id).toList()));
    return true;
}
```

- **Dòng 53.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `mapToObj` của `IntStream`: đổi từng số thành một đối tượng.

### `FilteredPaths.Found.outcome`

*Ai gọi: [`FilteredPaths.cycles`](#filteredpathscycles), [`FilteredPaths.links`](#filteredpathslinks).*

```java 57
AlgorithmOutcome outcome() {
    return AlgorithmOutcome.rows(false, rows).with("found", rows.size()).with("limit_reached", more);
}
```

### `FilteredPaths.cycles`

Đường đi rồi quay về chỗ cũ. Mỗi vòng chỉ xuất hiện một lần, bắt đầu từ đỉnh đứng trước nhất của nó.

*Ai gọi: [`FilteredPaths.algorithms`](#filteredpathsalgorithms).*

```java 63
private static AlgorithmOutcome cycles(AlgorithmRun algorithmRun) {
    boolean directed = algorithmRun.algorithmParameters.flag("cycle.directed", true);
    int least = (int) algorithmRun.algorithmParameters.whole("cycle.min_length", 2, 2, LONGEST);
    int most = (int) algorithmRun.algorithmParameters.whole("cycle.max_length", 5, 2, LONGEST);
    check(least <= most, "'cycle.min_length' không được lớn hơn 'cycle.max_length'");
    long limit = algorithmRun.algorithmParameters.whole("cycle.max_cycles", 1000, 1, MOST);
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray = directed ? inMemoryGraph.out.distinct() : inMemoryGraph.simple();
    AdjacencyArray back = directed ? inMemoryGraph.in.distinct() : adjacencyArray;
    // Đi rồi quay lại ngay trên cùng một cạnh không phải là vòng.
    Cycles search = new Cycles(
            algorithmRun,
            adjacencyArray,
            back,
            directed,
            directed ? least : Math.max(3, least),
            most,
            new Found(inMemoryGraph, limit));
    for (int v = 0; v < inMemoryGraph.size() && search.from(v); v++) {
        algorithmRun.progress(v, inMemoryGraph.size());
    }
    return search.found.outcome();
}
```

- **Dòng 67.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 69.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 70.** [`AdjacencyArray.distinct`](may-toan-do-thi.md#adjacencyarraydistinct): Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó. [`InMemoryGraph.simple`](may-toan-do-thi.md#inmemorygraphsimple): Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 78.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 81.** [`FilteredPaths.Cycles.from`](#filteredpathscyclesfrom): Tìm các vòng bắt đầu ở đỉnh này và chỉ đi qua những đỉnh đứng sau nó.
- **Dòng 82.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

### `FilteredPaths.Cycles`

```java 87
private static final class Cycles {
    private final AlgorithmRun algorithmRun;
    private final AdjacencyArray adjacencyArray;
    private final AdjacencyArray back;
    private final boolean directed;
    private final int least;
    private final int most;
    private final Found found;
    private final int[] path;
    private final boolean[] used;
    /** Còn mấy bước nữa thì về tới đỉnh bắt đầu, -1 là không về được. */
    private final int[] home;

    private final int[] queue;
```

- **Dòng 88.** `algorithmRun`: [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava). Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng.
- **Dòng 89.** `adjacencyArray`: [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava). Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`.

### `FilteredPaths.Cycles (tạo)`

*Ai gọi: [`FilteredPaths.cycles`](#filteredpathscycles).*

```java 102
Cycles(
        AlgorithmRun algorithmRun,
        AdjacencyArray adjacencyArray,
        AdjacencyArray back,
        boolean directed,
        int least,
        int most,
        Found found) {
    this.algorithmRun = algorithmRun;
    this.adjacencyArray = adjacencyArray;
    this.back = back;
    this.directed = directed;
    this.least = least;
    this.most = most;
    this.found = found;
    this.path = new int[most];
    this.used = new boolean[adjacencyArray.size()];
    this.home = BreadthFirstSearch.unvisited(adjacencyArray.size());
    this.queue = new int[adjacencyArray.size()];
}
```

- **Dòng 117.** `this.path = new int[most];`: Đường đang đi, dài tối đa `most` bước. Xin một lần rồi dùng đi dùng lại.
- **Dòng 118.** `this.used = new boolean[adjacencyArray.size()];`: Đỉnh nào đang nằm trên đường.
- **Dòng 119.** [`BreadthFirstSearch.unvisited`](may-toan-do-thi.md#breadthfirstsearchunvisited): Chưa tới đỉnh nào: mọi chỗ là -1.

### `FilteredPaths.Cycles.from`

Tìm các vòng bắt đầu ở đỉnh này và chỉ đi qua những đỉnh đứng sau nó. Trả về false nếu đã đủ.

*Ai gọi: [`FilteredPaths.cycles`](#filteredpathscycles).*

```java 124
boolean from(int first) {
    home[first] = 0;
    queue[0] = first;
    int count = 1;
    for (int at = 0; at < count && home[queue[at]] < most - 1; at++) {
        for (int i = back.start()[queue[at]]; i < back.start()[queue[at] + 1]; i++) {
            int next = back.to()[i];
            if (next < first || home[next] >= 0) {
                continue;
            }
            home[next] = home[queue[at]] + 1;
            queue[count++] = next;
        }
    }
    path[0] = first;
    boolean go = extend(1);
    for (int at = 0; at < count; at++) {
        home[queue[at]] = -1;
    }
    return go;
}
```

- **Dòng 131.** `if (next < first || home[next] >= 0) {`: Chỉ xét đỉnh đứng sau `first`, nên mỗi vòng chỉ tìm ra một lần, từ đỉnh nhỏ nhất của nó.

### `FilteredPaths.Cycles.extend`

*Ai gọi: [`FilteredPaths.Cycles.from`](#filteredpathscyclesfrom).*

```java 146
private boolean extend(int length) {
    algorithmRun.alive();
    int last = path[length - 1];
    for (int i = adjacencyArray.start()[last]; i < adjacencyArray.start()[last + 1]; i++) {
        int next = adjacencyArray.to()[i];
        if (next == path[0]) {
            // Không xét chiều thì mỗi vòng gặp hai lần, chỉ lấy lần đi về phía đỉnh nhỏ hơn trước.
            if (length >= least && (directed || path[1] < last) && !found.add(path, length)) {
                return false;
            }
            continue;
        }
        if (home[next] < 0 || used[next] || length + home[next] > most) {
            continue;
        }
        path[length] = next;
        used[next] = true;
        boolean go = extend(length + 1);
        used[next] = false;
        if (!go) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 147.** [`AlgorithmRun.alive`](may-toan-do-thi.md#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 153.** [`FilteredPaths.Found.add`](#filteredpathsfoundadd): Trả về false nếu đã đủ.
- **Dòng 158.** `length + home[next] > most`: Từ đó về nhà không kịp trong số bước cho phép thì đừng đi. Cắt nhánh sớm là thứ làm cho thuật toán này chạy được.

### `FilteredPaths.Compare`

```java 173
private enum Compare {
    NONE,
    INCREASE,
    DECREASE
}
```

- **Dòng 173.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `FilteredPaths.links`

Các đường đi theo chiều cạnh, từ đỉnh thỏa `links.start` tới đỉnh thỏa `links.end`. Có thể đòi một thuộc tính của cạnh tăng dần hoặc giảm dần dọc đường, ví dụ để lần theo dòng tiền theo thời gian.

Lần theo dòng tiền: từ tài khoản này, qua các lần chuyển có thời gian **tăng dần**, tới tài khoản kia.

*Ai gọi: [`FilteredPaths.algorithms`](#filteredpathsalgorithms).*

```java 183
private static AlgorithmOutcome links(AlgorithmRun algorithmRun) {
    String start = algorithmRun.algorithmParameters.text("links.start");
    String end = algorithmRun.algorithmParameters.text("links.end");
    check(start != null && end != null, "Hãy nhập điều kiện cho đỉnh bắt đầu và đỉnh kết thúc");
    Compare compare = algorithmRun.algorithmParameters.choice("links.compare", Compare.NONE);
    String property =
            compare == Compare.NONE ? null : algorithmRun.algorithmParameters.text("links.compare_property");
    check(compare == Compare.NONE || property != null, "Hãy chọn thuộc tính của cạnh để so sánh");
    int most = (int) algorithmRun.algorithmParameters.whole("links.max_length", 5, 1, LONGEST);
    InMemoryGraph inMemoryGraph = algorithmRun.load(property, start, end);
    Walks search = new Walks(
            algorithmRun,
            inMemoryGraph,
            compare,
            most,
            new Found(inMemoryGraph, algorithmRun.algorithmParameters.whole("links.max_results", 1000, 1, MOST)));
    int[] starts = inMemoryGraph.marked.getFirst().stream().toArray();
    for (int i = 0; i < starts.length && search.from(starts[i]); i++) {
        algorithmRun.progress(i, starts.length);
    }
    return search.found.outcome();
}
```

- **Dòng 184.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 199.** `getFirst` của `List`: phần tử đầu.

### `FilteredPaths.Walks`

```java 206
private static final class Walks {
    private final AlgorithmRun algorithmRun;
    private final InMemoryGraph inMemoryGraph;
    private final Compare compare;
    private final Found found;
    private final int[] path;
    private final boolean[] used;
    /** Còn ít nhất mấy bước nữa thì tới một đỉnh kết thúc, -1 là không tới được. */
    private final int[] left;
```

- **Dòng 209.** `private final Compare compare;`: Cạnh sau phải so thế nào với cạnh trước, ví dụ thời gian phải tăng dần.
- **Dòng 214.** `private final int[] left;`: Tính trước một lần, để bỏ sớm những ngả không tới đích được.

### `FilteredPaths.Walks (tạo)`

*Ai gọi: [`FilteredPaths.links`](#filteredpathslinks).*

```java 216
Walks(AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, Compare compare, int most, Found found) {
    this.algorithmRun = algorithmRun;
    this.inMemoryGraph = inMemoryGraph;
    this.compare = compare;
    this.found = found;
    this.path = new int[most + 1];
    this.used = new boolean[inMemoryGraph.size()];
    this.left = BreadthFirstSearch.unvisited(inMemoryGraph.size());
    int[] queue = inMemoryGraph.marked.get(1).stream().toArray();
    int count = queue.length;
    queue = Arrays.copyOf(queue, inMemoryGraph.size());
    for (int i = 0; i < count; i++) {
        left[queue[i]] = 0;
    }
    for (int at = 0; at < count; at++) {
        for (int i = inMemoryGraph.in.start()[queue[at]];
                i < inMemoryGraph.in.start()[queue[at] + 1];
                i++) {
            int next = inMemoryGraph.in.to()[i];
            if (left[next] >= 0) {
                continue;
            }
            left[next] = left[queue[at]] + 1;
            queue[count++] = next;
        }
    }
}
```

- **Dòng 226.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `FilteredPaths.Walks.from`

*Ai gọi: [`FilteredPaths.links`](#filteredpathslinks).*

```java 244
boolean from(int start) {
    path[0] = start;
    used[start] = true;
    boolean go = extend(1, compare == Compare.DECREASE ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY);
    used[start] = false;
    return go;
}
```

### `FilteredPaths.Walks.extend`

- `length`: số đỉnh đã đi qua
- `last`: giá trị ở cạnh vừa đi

*Ai gọi: [`FilteredPaths.Walks.from`](#filteredpathswalksfrom).*

```java 256
private boolean extend(int length, double last) {
    algorithmRun.alive();
    if (length == path.length) {
        return true;
    }
    for (Entry<Integer, Double> way : ways(path[length - 1], last).entrySet()) {
        int next = way.getKey();
        // Ở đỉnh kế tiếp còn đi được path.length - 1 - length cạnh; đỉnh đó là đích thì chưa cần cạnh nào nữa.
        if (used[next] || left[next] < 0 || left[next] > path.length - 1 - length) {
            continue;
        }
        path[length] = next;
        if (left[next] == 0 && !found.add(path, length + 1)) {
            return false;
        }
        used[next] = true;
        boolean go = extend(length + 1, way.getValue());
        used[next] = false;
        if (!go) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 261.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị. [`FilteredPaths.Walks.ways`](#filteredpathswalksways): Từ đỉnh này đi tiếp được tới đâu. `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `FilteredPaths.Walks.ways`

Từ đỉnh này đi tiếp được tới đâu. Hai đỉnh nối nhau bằng nhiều cạnh thì lấy cạnh có giá trị sát với cạnh vừa đi nhất, vì cạnh đó để lại nhiều đường đi tiếp nhất.

*Ai gọi: [`FilteredPaths.Walks.extend`](#filteredpathswalksextend).*

```java 285
private Map<Integer, Double> ways(int vertex, double last) {
    Map<Integer, Double> ways = new TreeMap<>();
    AdjacencyArray out = inMemoryGraph.out;
    for (int i = out.start()[vertex]; i < out.start()[vertex + 1]; i++) {
        double value = compare == Compare.NONE ? 0 : out.weight()[i];
        switch (compare) {
            case NONE -> ways.put(out.to()[i], value);
            case INCREASE -> {
                if (value > last) {
                    ways.merge(out.to()[i], value, Math::min);
                }
            }
            case DECREASE -> {
                if (value < last) {
                    ways.merge(out.to()[i], value, Math::max);
                }
            }
        }
    }
    return ways;
}
```

- **Dòng 290.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 291.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 292.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 293.** `if (value > last) {`: Chuyển nhiều lần giữa hai người thì lấy lần sớm nhất còn hợp lệ, vì nó để lại nhiều lựa chọn nhất cho bước sau.
- **Dòng 294.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ. `min` của `Math`: lấy số nhỏ hơn.

## `RandomWalks.java`

*Bean, 126 dòng, `algorithm/olap/path/RandomWalks.java`.*

Từ mỗi đỉnh, đi vài lượt ngẫu nhiên theo cạnh và ghi lại đường đi. Các đường này là đầu vào quen thuộc cho học máy: đỉnh hay xuất hiện cạnh nhau thì được coi là giống nhau (node2vec).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `SplittableRandom` (ngẫu nhiên nhanh, tách được cho nhiều luồng).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 25
@Component
class RandomWalks implements GlobalAlgorithm.Group {
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `GlobalAlgorithm.Group`.

### `RandomWalks.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 27
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("random_walk", RandomWalks::run);
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `RandomWalks.run`

*Ai gọi: [`RandomWalks.algorithms`](#randomwalksalgorithms).*

```java 32
private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
    String property = algorithmRun.algorithmParameters.text("random_walk.weight_property");
    Direction direction = algorithmRun.algorithmParameters.choice("random_walk.direction", Direction.OUT);
    int times = (int) algorithmRun.algorithmParameters.whole("random_walk.per_vertex", 1, 1, 1000);
    int length = (int) algorithmRun.algorithmParameters.whole("random_walk.length", 10, 1, 1000);
    double back = algorithmRun.algorithmParameters.real("random_walk.return_factor", 1, 1000);
    double away = algorithmRun.algorithmParameters.real("random_walk.inout_factor", 1, 1000);
    InMemoryGraph inMemoryGraph = algorithmRun.load(property);
    AdjacencyArray adjacencyArray = inMemoryGraph.links(direction);
    if (property != null) {
        for (double weight : adjacencyArray.weight()) {
            check(!(weight < 0), "Có cạnh mang '%s' âm nên không chọn đường ngẫu nhiên được", property);
        }
    }
    Walker walker = new Walker(adjacencyArray, inMemoryGraph.simple(), length, 1 / back, 1 / away);
    // Đi tới đâu ghi tới đó, vì tất cả các đường cộng lại có thể lớn hơn bộ nhớ nhiều lần.
    return new AlgorithmOutcome(
                    false,
                    IntStream.range(0, inMemoryGraph.size())
                            .boxed()
                            .flatMap(v -> IntStream.range(0, times)
                                    .mapToObj(turn -> new Row(
                                            inMemoryGraph.id(v),
                                            walker.from(v, turn).stream()
                                                    .map(inMemoryGraph::id)
                                                    .toList())))
                            .iterator(),
                    new LinkedHashMap<>())
            .with("paths", (long) inMemoryGraph.size() * times);
}
```

- **Dòng 33.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 37.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 39.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 43.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 46.** [`InMemoryGraph.simple`](may-toan-do-thi.md#inmemorygraphsimple): Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó.
- **Dòng 49.** `false,`: Dòng kết quả được **tính lúc lưu**, không tính sẵn.
- **Dòng 50.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 51.** `boxed` của `IntStream`: đổi `int` thành `Integer` để bỏ vào danh sách được.
- **Dòng 52.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 55.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`RandomWalks.Walker.from`](#randomwalkswalkerfrom): Cùng một lượt của cùng một đỉnh thì lần nào chạy cũng ra một đường.
- **Dòng 56.** `map` của `Stream`: đổi từng phần tử thành thứ khác.

### `RandomWalks.Walker`

- `links`: đi theo những cạnh này, cạnh có trọng số lớn thì dễ được chọn hơn
- `near`: hàng xóm của từng đỉnh, xếp tăng dần
- `back`: nhân thêm vào khả năng quay lại đỉnh vừa rời
- `away`: nhân thêm vào khả năng đi tới đỉnh không phải hàng xóm của đỉnh vừa rời, tức là đi xa ra

```java 69
private record Walker(AdjacencyArray links, AdjacencyArray near, int length, double back, double away) {
```

- **Dòng 69.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `RandomWalks.Walker.from`

Cùng một lượt của cùng một đỉnh thì lần nào chạy cũng ra một đường.

*Ai gọi: [`RandomWalks.run`](#randomwalksrun).*

```java 71
List<Integer> from(int start, int turn) {
    // Không dùng Random: hạt giống gần nhau thì con số đầu tiên của nó cũng gần như nhau, nên mọi đường sẽ cùng
    // rẽ một phía.
    SplittableRandom random = new SplittableRandom(start * 1_000_003L + turn);
    List<Integer> path = new ArrayList<>(List.of(start));
    int before = -1;
    int now = start;
    while (path.size() <= length) {
        int next = step(random, before, now);
        if (next < 0) {
            break;
        }
        path.add(next);
        before = now;
        now = next;
    }
    return path;
}
```

- **Dòng 75.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 79.** [`RandomWalks.Walker.step`](#randomwalkswalkerstep): Trả về -1 nếu không còn đường đi.

### `RandomWalks.Walker.step`

Trả về -1 nếu không còn đường đi.

*Ai gọi: [`RandomWalks.Walker.from`](#randomwalkswalkerfrom).*

```java 91
private int step(SplittableRandom random, int before, int now) {
    double all = 0;
    for (int i = links.start()[now]; i < links.start()[now + 1]; i++) {
        all += chance(before, i);
    }
    double pick = random.nextDouble() * all;
    int last = -1;
    for (int i = links.start()[now]; i < links.start()[now + 1]; i++) {
        double chance = chance(before, i);
        if (chance == 0) {
            continue;
        }
        last = links.to()[i];
        pick -= chance;
        if (pick < 0) {
            break;
        }
    }
    return last;
}
```

- **Dòng 96.** `double pick = random.nextDouble() * all;`: Quay vòng số: mỗi cạnh chiếm một phần vòng tròn theo trọng số, kim dừng ở đâu thì đi cạnh đó.

### `RandomWalks.Walker.chance`

*Ai gọi: [`RandomWalks.Walker.step`](#randomwalkswalkerstep).*

```java 112
private double chance(int before, int edge) {
    double weight = links.weight() == null || Double.isNaN(links.weight()[edge]) ? 1 : links.weight()[edge];
    int to = links.to()[edge];
    if (before < 0 || back == 1 && away == 1) {
        return weight;
    }
    if (to == before) {
        return weight * back;
    }
    return Arrays.binarySearch(near.to(), near.start()[before], near.start()[before + 1], to) >= 0
            ? weight
            : weight * away;
}
```

- **Dòng 118.** `if (to == before) {`: Hai hệ số của *node2vec*: thích quay lại hay thích đi xa.

## `GraphSummary.java`

*Bean, 52 dòng, `algorithm/olap/structure/GraphSummary.java`.*

Những con số nói lên hình dáng của cả đồ thị, hoặc của phần được lọc ra. Nên xem trước khi chọn thuật toán khác.

Chạy đầu tiên khi nhận một đồ thị lạ: bao nhiêu đỉnh, có rời rạc không, dày hay thưa.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `LongStream` (dòng số nguyên lớn).

**Dùng của dự án:** [`Triangles`](toan-do-thi.md#trianglesjava), [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`UnionFind`](may-toan-do-thi.md#unionfindjava).

### Khai báo

```java 16
@Component
class GraphSummary implements GlobalAlgorithm.Group {
```

- **Dòng 16.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 17.** `implements`: `GlobalAlgorithm.Group`.

### `GraphSummary.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 18
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("subgraph_stat", GraphSummary::run);
}
```

- **Dòng 18.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 20.** [`GraphSummary.run`](#graphsummaryrun): Kèm theo số hàng xóm của từng đỉnh, vì đỉnh nhiều hàng xóm nhất là thứ người ta hỏi tiếp ngay sau đó.

### `GraphSummary.run`

Kèm theo số hàng xóm của từng đỉnh, vì đỉnh nhiều hàng xóm nhất là thứ người ta hỏi tiếp ngay sau đó.

*Ai gọi: [`GraphSummary.algorithms`](#graphsummaryalgorithms).*

```java 24
private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray = inMemoryGraph.simple();
    int size = inMemoryGraph.size();
    long[] degree =
            IntStream.range(0, size).mapToLong(adjacencyArray::degree).toArray();
    long pairs = adjacencyArray.to().length / 2;
    long triangles =
            LongStream.of(Triangles.triangles(algorithmRun, adjacencyArray)).sum() / 3;
    // Mỗi đỉnh có d hàng xóm là chỗ gặp nhau của d(d-1)/2 cặp; cặp nào cũng quen nhau thì thành tam giác.
    double corners =
            LongStream.of(degree).mapToDouble(d -> d * (d - 1.0) / 2).sum();
    int[] parts = UnionFind.connected(algorithmRun, inMemoryGraph.out, null);
    int[] sizes = new int[size];
    for (int part : parts) {
        sizes[part]++;
    }
    return AlgorithmOutcome.counts(inMemoryGraph, degree)
            .with("vertices", size)
            .with("edges", inMemoryGraph.out.to().length)
            .with("average_degree", size == 0 ? 0 : 2.0 * pairs / size)
            .with("density", size < 2 ? 0 : 2.0 * pairs / size / (size - 1))
            .with("isolated", LongStream.of(degree).filter(d -> d == 0).count())
            .with("groups", IntStream.of(sizes).filter(count -> count > 0).count())
            .with("largest", IntStream.of(sizes).max().orElse(0))
            .with("triangles", triangles)
            .with("transitivity", corners == 0 ? 0 : 3 * triangles / corners);
}
```

- **Dòng 25.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 26.** [`InMemoryGraph.simple`](may-toan-do-thi.md#inmemorygraphsimple): Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó.
- **Dòng 32.** `sum` của `LongStream`: cộng tất cả. [`Triangles.triangles`](toan-do-thi.md#trianglestriangles): Mỗi cạnh chỉ xét theo hướng từ đỉnh ít hàng xóm sang đỉnh nhiều hàng xóm hơn, nên mỗi tam giác gặp đúng một lần, và đỉnh có rất nhiều hàng xóm không làm chậm việc này.
- **Dòng 36.** [`UnionFind.connected`](may-toan-do-thi.md#unionfindconnected): Nhóm của từng đỉnh, không xét chiều cạnh.
- **Dòng 41.** [`AlgorithmOutcome.counts`](may-toan-do-thi.md#algorithmoutcomecounts): Mỗi đỉnh một số nguyên, số âm là không có.
- **Dòng 50.** `corners == 0 ? 0 : 3 * triangles / corners`: *Transitivity*: "bạn của bạn có là bạn không". Mỗi tam giác có ba góc, nên nhân 3.

## `LabelCounts.java`

*Bean, 53 dòng, `algorithm/olap/structure/LabelCounts.java`.*

Đếm đỉnh hoặc cạnh của từng loại. Tổng cộng ghi ở tên `*`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `ToLongBiFunction` (hai vào, số nguyên lớn ra).

**Dùng của dự án:** [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 15
@Component
class LabelCounts implements GlobalAlgorithm.Group {
    private static final String ALL = "*";
```

- **Dòng 15.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 16.** `implements`: `GlobalAlgorithm.Group`.

### `LabelCounts.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 19
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("vertex_count", LabelCounts::countVertices, "edge_count", LabelCounts::countEdges);
}
```

- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `LabelCounts.countVertices`

*Ai gọi: [`LabelCounts.algorithms`](#labelcountsalgorithms).*

```java 24
private static AlgorithmOutcome countVertices(AlgorithmRun algorithmRun) {
    return algorithmRun.read(view -> {
        List<String> labels =
                view.schema().vertexLabels().stream().map(VertexLabel::name).toList();
        return count(view, labels, LimitedGraphSession::countVertices);
    });
}
```

- **Dòng 25.** [`AlgorithmRun.read`](may-toan-do-thi.md#algorithmrunread): Đọc cả đồ thị mà không cần nạp vào bộ nhớ.
- **Dòng 27.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 28.** `LimitedGraphSession::countVertices`: Hai thuật toán chỉ khác hàm đếm, nên truyền hàm vào. Không nạp đồ thị, chỉ đếm khóa.

### `LabelCounts.countEdges`

*Ai gọi: [`LabelCounts.algorithms`](#labelcountsalgorithms).*

```java 32
private static AlgorithmOutcome countEdges(AlgorithmRun algorithmRun) {
    return algorithmRun.read(view -> {
        List<String> labels = view.schema().edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .map(EdgeLabel::name)
                .toList();
        return count(view, labels, LimitedGraphSession::countEdges);
    });
}
```

- **Dòng 34.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 35.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 38.** [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges): Như `countVertices`, với cạnh.

### `LabelCounts.count`

*Ai gọi: [`LabelCounts.countVertices`](#labelcountscountvertices), [`LabelCounts.countEdges`](#labelcountscountedges).*

```java 42
private static AlgorithmOutcome count(
        LimitedGraphSession view, List<String> labels, ToLongBiFunction<LimitedGraphSession, List<String>> count) {
    AlgorithmOutcome algorithmOutcome = AlgorithmOutcome.rows(false, List.of());
    long all = 0;
    for (String label : labels) {
        long one = count.applyAsLong(view, List.of(label));
        algorithmOutcome.with(label, one);
        all += one;
    }
    return algorithmOutcome.with(ALL, all);
}
```

## `Similarities.java`

*Bean, 196 dòng, `algorithm/olap/structure/Similarities.java`.*

Với mỗi đỉnh, tìm những đỉnh có hàng xóm giống nó nhất. Chẳng hạn hai khách mua gần như cùng một danh sách hàng. Hai đỉnh nối nhau bằng nhiều cạnh chỉ tính là một.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `IntToDoubleFunction` (số nguyên vào, số thực ra).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 25
@Component
class Similarities implements GlobalAlgorithm.Group {
    /** Mỗi phần việc giữ một mảng dài bằng số đỉnh, nên không chia quá nhỏ. */
    private static final int PARTS = 16;

    private static final int MOST = 1000;
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `GlobalAlgorithm.Group`.

### `Similarities.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 32
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("node_similarity", Similarities::jaccard, "fusiform_similarity", Similarities::fusiform);
}
```

- **Dòng 32.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 34.** [`Similarities.jaccard`](#similaritiesjaccard): Số hàng xóm chung chia cho tổng số hàng xóm của cả hai. [`Similarities.fusiform`](#similaritiesfusiform): Số hàng xóm chung chia cho số hàng xóm của đỉnh đang xét.

### `Similarities.Score`

Hai đỉnh giống nhau tới đâu.

```java 38
@FunctionalInterface
private interface Score {
    double of(int common, int mine, int other);
}
```

- **Dòng 38.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 39.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 40.** `of`. Ai gọi: [`Similarities.mostSimilar`](#similaritiesmostsimilar).

### `Similarities.Defaults`

- `neighbors`: chỉ xét những đỉnh có từ ngần này hàng xóm
- `alpha`: giống nhau từ mức này trở lên mới tính
- `top`: với mỗi đỉnh, lấy nhiều nhất chừng này đỉnh giống nó

```java 48
private record Defaults(int neighbors, double alpha, int top) {}
```

### `Similarities.jaccard`

Số hàng xóm chung chia cho tổng số hàng xóm của cả hai.

*Ai gọi: [`Similarities.algorithms`](#similaritiesalgorithms).*

```java 51
private static AlgorithmOutcome jaccard(AlgorithmRun algorithmRun) {
    return similar(
            algorithmRun,
            "node_similarity",
            new Defaults(1, 0.5, 10),
            1,
            (common, mine, other) -> (double) common / (mine + other - common));
}
```

- **Dòng 52.** [`Similarities.similar`](#similaritiessimilar): Các đỉnh giống `v` đều cách nó đúng hai bước, nên chỉ cần đi hai bước và đếm mỗi đỉnh gặp mấy lần.

### `Similarities.fusiform`

Số hàng xóm chung chia cho số hàng xóm của đỉnh đang xét. Đỉnh kia có thể còn nhiều hàng xóm khác.

*Ai gọi: [`Similarities.algorithms`](#similaritiesalgorithms).*

```java 61
private static AlgorithmOutcome fusiform(AlgorithmRun algorithmRun) {
    int least = (int)
            algorithmRun.algorithmParameters.whole("fusiform_similarity.min_similars", 1, 1, Integer.MAX_VALUE);
    return similar(
            algorithmRun,
            "fusiform_similarity",
            new Defaults(10, 0.8, 100),
            least,
            (common, mine, other) -> (double) common / mine);
}
```

### `Similarities.similar`

Các đỉnh giống `v` đều cách nó đúng hai bước, nên chỉ cần đi hai bước và đếm mỗi đỉnh gặp mấy lần. Hàng xóm có quá nhiều cạnh, như một thành phố mà ai cũng ở, nói lên rất ít mà lại nối với gần cả đồ thị, nên bỏ qua hẳn: coi như không ai có hàng xóm đó.

- `defaults`: giá trị của những tham số mà người gọi không nhập
- `similars`: bỏ những đỉnh có ít đỉnh giống nó hơn ngần này

*Ai gọi: [`Similarities.jaccard`](#similaritiesjaccard), [`Similarities.fusiform`](#similaritiesfusiform).*

```java 80
private static AlgorithmOutcome similar(
        AlgorithmRun algorithmRun, String name, Defaults defaults, int similars, Score score) {
    AlgorithmParameters parameters = algorithmRun.algorithmParameters;
    Direction direction = parameters.choice(name + ".direction", Direction.BOTH);
    int least = (int) parameters.whole(name + ".min_neighbors", defaults.neighbors, 1, Integer.MAX_VALUE);
    double enough = parameters.real(name + ".alpha", defaults.alpha, 1);
    int most = (int) parameters.whole(name + ".top", defaults.top, 1, MOST);
    int busy = (int) parameters.whole(name + ".skip_degree", MOST, 1, Integer.MAX_VALUE);
    check(enough > 0, "'%s.alpha' phải lớn hơn 0", name);
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int size = inMemoryGraph.size();
    AdjacencyArray back = inMemoryGraph.links(direction.opposite()).distinct();
    AdjacencyArray links = quiet(inMemoryGraph.links(direction).distinct(), back, busy);
    algorithmRun.reserve((long) size * Integer.BYTES * (most + 2L * PARTS));
    int[][] found = new int[size][];
    algorithmRun.share(PARTS, part -> {
        CommonNeighborCounter counter = new CommonNeighborCounter(links, back);
        for (int v = part; v < size; v += PARTS) {
            if (links.degree(v) >= least) {
                int[] best = mostSimilar(counter, v, least, enough, most, score);
                found[v] = best.length >= similars ? best : null;
                reportSometimes(algorithmRun, v, size);
            }
        }
    });
    List<Row> rows = IntStream.range(0, size)
            .filter(v -> found[v] != null && found[v].length > 0)
            .mapToObj(v -> new Row(
                    inMemoryGraph.id(v),
                    Arrays.stream(found[v]).mapToObj(inMemoryGraph::id).toList()))
            .toList();
    return AlgorithmOutcome.rows(true, rows).with("found", rows.size());
}
```

- **Dòng 85.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 88.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 89.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 91.** [`AdjacencyArray.distinct`](may-toan-do-thi.md#adjacencyarraydistinct): Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó. [`Direction.opposite`](../graphdata/kieu.md#directionopposite): Chiều khi nhìn từ đầu kia.
- **Dòng 92.** Bỏ thành phố, quốc gia… Không bỏ thì mọi người cùng tỉnh đều "giống nhau", và phải xét hàng tỷ cặp.
- **Dòng 93.** [`AlgorithmRun.reserve`](may-toan-do-thi.md#algorithmrunreserve): Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.
- **Dòng 95.** [`AlgorithmRun.share`](may-toan-do-thi.md#algorithmrunshare): Như `each`, dành cho phần việc nặng: mỗi lần nhận đúng một số.
- **Dòng 99.** [`Similarities.mostSimilar`](#similaritiesmostsimilar): Những đỉnh giống `v` nhất, giống nhiều đứng trước.

### `Similarities.mostSimilar`

Những đỉnh giống `v` nhất, giống nhiều đứng trước.

*Ai gọi: [`Similarities.similar`](#similaritiessimilar).*

```java 115
private static int[] mostSimilar(
        CommonNeighborCounter counter, int v, int least, double enough, int most, Score score) {
    AdjacencyArray links = counter.links;
    int mine = links.degree(v);
    IntToDoubleFunction scoreOf = other -> score.of(counter.common(other), mine, links.degree(other));
    int[] best = counter.count(v)
            .filter(other -> other != v && links.degree(other) >= least && scoreOf.applyAsDouble(other) >= enough)
            .boxed()
            .sorted(Comparator.<Integer>comparingDouble(other -> -scoreOf.applyAsDouble(other))
                    .thenComparingInt(other -> other))
            .limit(most)
            .mapToInt(other -> other)
            .toArray();
    counter.clear();
    return best;
}
```

- **Dòng 120.** [`Similarities.CommonNeighborCounter.count`](#similaritiescommonneighborcountercount): Đi hai bước từ `v`, trả về những đỉnh gặp được.
- **Dòng 121.** Mỗi cạnh chỉ giữ một chiều, từ người ít bạn sang người nhiều bạn. Người nổi tiếng có triệu bạn vì vậy chỉ còn rất ít cạnh phải xét.
- **Dòng 123.** `sorted` của `Stream`: sắp thứ tự. `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 124.** `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này.
- **Dòng 125.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 126.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên.

### `Similarities.reportSometimes`

*Ai gọi: [`Similarities.similar`](#similaritiessimilar).*

```java 132
private static void reportSometimes(AlgorithmRun algorithmRun, int v, int size) {
    if (v / PARTS % 256 == 0) {
        algorithmRun.progress(v, size);
    }
}
```

- **Dòng 134.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

### `Similarities.CommonNeighborCounter`

Đếm một đỉnh có bao nhiêu hàng xóm chung với từng đỉnh khác. Mỗi luồng giữ một bộ để dùng lại các mảng.

```java 139
private static final class CommonNeighborCounter {
    private final AdjacencyArray links;
    private final AdjacencyArray back;
    private final int[] common;
    /** Những đỉnh đã gặp, theo thứ tự gặp. */
    private final int[] met;

    private int count;
```

- **Dòng 140.** `links`: [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava). Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`.

### `Similarities.CommonNeighborCounter (tạo)`

*Ai gọi: [`Similarities.similar`](#similaritiessimilar).*

```java 148
CommonNeighborCounter(AdjacencyArray links, AdjacencyArray back) {
    this.links = links;
    this.back = back;
    this.common = new int[links.size()];
    this.met = new int[links.size()];
}
```

### `Similarities.CommonNeighborCounter.count`

Đi hai bước từ `v`, trả về những đỉnh gặp được. Xem xong phải gọi `clear`.

*Ai gọi: [`Similarities.mostSimilar`](#similaritiesmostsimilar).*

```java 156
IntStream count(int v) {
    for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
        int middle = links.to()[i];
        for (int j = back.start()[middle]; j < back.start()[middle + 1]; j++) {
            int other = back.to()[j];
            if (common[other]++ == 0) {
                met[count++] = other;
            }
        }
    }
    return Arrays.stream(met, 0, count);
}
```

- **Dòng 161.** `if (common[other]++ == 0) {`: Vừa đếm vừa ghi danh sách những đỉnh đã gặp, để lúc xóa chỉ xóa đúng chúng.

### `Similarities.CommonNeighborCounter.common`

*Ai gọi: [`Similarities.mostSimilar`](#similaritiesmostsimilar).*

```java 169
int common(int other) {
    return common[other];
}
```

### `Similarities.CommonNeighborCounter.clear`

*Ai gọi: [`Similarities.mostSimilar`](#similaritiesmostsimilar).*

```java 173
void clear() {
    for (int i = 0; i < count; i++) {
        common[met[i]] = 0;
    }
    count = 0;
}
```

### `Similarities.quiet`

Bỏ những hàng xóm có quá nhiều cạnh.

Bỏ những đỉnh quá đông. Hai người cùng theo dõi một trang có triệu người theo dõi thì chưa nói lên điều gì, mà lại tốn thời gian tính nhất.

*Ai gọi: [`Similarities.similar`](#similaritiessimilar).*

```java 182
private static AdjacencyArray quiet(AdjacencyArray adjacencyArray, AdjacencyArray back, int busy) {
    int[] start = new int[adjacencyArray.start().length];
    int[] to = new int[adjacencyArray.to().length];
    int at = 0;
    for (int v = 0; v < adjacencyArray.size(); v++) {
        for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
            if (back.degree(adjacencyArray.to()[i]) <= busy) {
                to[at++] = adjacencyArray.to()[i];
            }
        }
        start[v + 1] = at;
    }
    return new AdjacencyArray(start, Arrays.copyOf(to, at), null);
}
```

- **Dòng 188.** `if (back.degree(adjacencyArray.to()[i]) <= busy) {`: `degree` là số cạnh đi vào. Đông quá mức `busy` thì bỏ.
- **Dòng 192.** `start[v + 1] = at;`: Các cạnh của đỉnh `v` nằm từ `start[v]` tới trước `start[v + 1]`. Đây là cách cất đồ thị tên CSR, xem [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava).

## `SpanningTree.java`

*Bean, 78 dòng, `algorithm/olap/structure/SpanningTree.java`.*

Bộ khung của đồ thị: giữ ít cạnh nhất mà những đỉnh vốn nối được với nhau vẫn nối được, và tổng trọng số nhỏ nhất (Kruskal). Dùng khi đi dây, làm đường, hoặc muốn nhìn một mạng dày cho gọn. Không xét chiều cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`UnionFind`](may-toan-do-thi.md#unionfindjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 24
@Component
class SpanningTree implements GlobalAlgorithm.Group {
```

- **Dòng 24.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 25.** `implements`: `GlobalAlgorithm.Group`.

### `SpanningTree.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 26
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("minimum_spanning_tree", SpanningTree::run);
}
```

- **Dòng 26.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SpanningTree.run`

**Kruskal**: xếp cạnh từ rẻ tới đắt, lấy lần lượt, bỏ cạnh nào nối hai đỉnh vốn đã thông nhau.

*Ai gọi: [`SpanningTree.algorithms`](#spanningtreealgorithms).*

```java 31
private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
    String property = algorithmRun.algorithmParameters.text("spanning_tree.weight_property");
    boolean largest = algorithmRun.algorithmParameters.flag("spanning_tree.largest", false);
    check(property != null, "Hãy chọn thuộc tính làm trọng số");
    InMemoryGraph inMemoryGraph = algorithmRun.load(property);
    AdjacencyArray adjacencyArray = inMemoryGraph.out;
    int count = adjacencyArray.to().length;
    algorithmRun.reserve(2L * Long.BYTES * count);
    int[] from = new int[count];
    for (int v = 0; v < adjacencyArray.size(); v++) {
        Arrays.fill(from, adjacencyArray.start()[v], adjacencyArray.start()[v + 1], v);
    }
    // Cạnh không ghi trọng số thì không biết là đắt hay rẻ, nên không dùng.
    Integer[] order = IntStream.range(0, count)
            .filter(i -> !Double.isNaN(adjacencyArray.weight()[i]))
            .boxed()
            .toArray(Integer[]::new);
    Comparator<Integer> light =
            Comparator.comparingDouble(i -> adjacencyArray.weight()[i]);
    Arrays.parallelSort(order, (largest ? light.reversed() : light).thenComparingInt(i -> i));
    int[] parent = IntStream.range(0, inMemoryGraph.size()).toArray();
    List<Row> rows = new ArrayList<>();
    double total = 0;
    for (int at = 0; at < order.length; at++) {
        if (at % 4096 == 0) {
            algorithmRun.progress(at, order.length);
        }
        int edge = order[at];
        int a = UnionFind.root(parent, from[edge]);
        int b = UnionFind.root(parent, adjacencyArray.to()[edge]);
        if (a == b) {
            continue;
        }
        parent[Math.max(a, b)] = Math.min(a, b);
        total += adjacencyArray.weight()[edge];
        rows.add(new Row(
                inMemoryGraph.id(from[edge]),
                List.of(
                        inMemoryGraph.id(from[edge]),
                        inMemoryGraph.id(adjacencyArray.to()[edge]))));
    }
    return AlgorithmOutcome.rows(false, rows)
            .with("edges", rows.size())
            .with("weight", total)
            .with("groups", inMemoryGraph.size() - rows.size())
            .with("skipped", count - order.length);
}
```

- **Dòng 32.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 34.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 35.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 38.** [`AlgorithmRun.reserve`](may-toan-do-thi.md#algorithmrunreserve): Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.
- **Dòng 41.** `fill` của `Arrays`: điền một giá trị vào cả mảng.
- **Dòng 50.** `reversed` của `Comparator`: đảo chiều sắp.
- **Dòng 56.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 59.** [`UnionFind.root`](may-toan-do-thi.md#unionfindroot): Đỉnh đại diện của nhóm.
- **Dòng 61.** `if (a == b) {`: Đã thông rồi, thêm cạnh này chỉ tạo vòng thừa.
- **Dòng 75.** `.with("groups", inMemoryGraph.size() - rows.size())`: Mỗi cạnh được lấy làm giảm đúng một nhóm.

## `SubgraphMatch.java`

*Bean, 62 dòng, `algorithm/olap/structure/SubgraphMatch.java`.*

Tìm mọi chỗ trong đồ thị khớp với một mẫu nhỏ. Hai đỉnh của mẫu phải ứng với hai đỉnh khác nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 18
@Component
class SubgraphMatch implements GlobalAlgorithm.Group {
    private static final int MOST = 100_000;
```

- **Dòng 18.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 19.** `implements`: `GlobalAlgorithm.Group`.

### `SubgraphMatch.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 22
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("subgraph_match", SubgraphMatch::run);
}
```

- **Dòng 22.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SubgraphMatch.run`

*Ai gọi: [`SubgraphMatch.algorithms`](#subgraphmatchalgorithms).*

```java 27
private static AlgorithmOutcome run(AlgorithmRun algorithmRun) {
    String pattern = algorithmRun.algorithmParameters.text("subgraph.pattern");
    check(pattern != null, "Hãy nhập mẫu cần tìm");
    long most = algorithmRun.algorithmParameters.whole("subgraph.max_results", 1000, 1, MOST);
    List<Row> rows = new ArrayList<>();
    boolean[] more = {false};
    List<Integer> places = new ArrayList<>();
    List<String> names = algorithmRun.match(pattern, values -> {
        // Mẫu có thể đặt tên cho cả cạnh, nhưng kết quả chỉ ghi đỉnh nên cũng chỉ lấy tên cột của đỉnh.
        if (places.isEmpty()) {
            IntStream.range(0, values.size())
                    .filter(i -> values.get(i) instanceof Vertex)
                    .forEach(places::add);
        }
        List<Object> ids = values.stream()
                .filter(Vertex.class::isInstance)
                .map(value -> ((Vertex) value).id())
                .toList();
        check(!ids.isEmpty(), "Hãy đặt tên cho các đỉnh trong mẫu, ví dụ (a)-[:knows]->(b)");
        if (new HashSet<>(ids).size() < ids.size()) {
            return true;
        }
        more[0] = rows.size() == most;
        if (!more[0]) {
            rows.add(new Row(ids.getFirst(), ids));
        }
        return !more[0];
    });
    List<String> columns =
            places.isEmpty() ? names : places.stream().map(names::get).toList();
    return AlgorithmOutcome.rows(false, rows)
            .with("found", rows.size())
            .with("limit_reached", more[0])
            .with("columns", columns);
}
```

- **Dòng 28.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 29.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 34.** [`AlgorithmRun.match`](may-toan-do-thi.md#algorithmrunmatch): Tìm những chỗ khớp với một mẫu viết bằng Cypher.
- **Dòng 42.** `isInstance` của `Class`: đối tượng có thuộc kiểu này không.
- **Dòng 46.** `if (new HashSet<>(ids).size() < ids.size()) {`: Có đỉnh lặp thì bỏ, nhưng trả về true để tìm tiếp.
- **Dòng 49.** `more[0] = rows.size() == most;`: Tới dòng thứ `most + 1` mới biết là còn nữa.

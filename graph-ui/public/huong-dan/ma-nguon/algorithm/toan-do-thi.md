# Quan trọng và cộng đồng

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Centrality.java`](#centralityjava) | Bean | Đỉnh nằm ở trung tâm tới đâu, theo năm cách hiểu. |
| [`PageRank.java`](#pagerankjava) | Bean | Đỉnh quan trọng là đỉnh được nhiều đỉnh quan trọng trỏ tới. |
| [`ShortestPathCounter.java`](#shortestpathcounterjava) | Lớp | Đếm có bao nhiêu đường ngắn nhất đi qua từng đỉnh (thuật toán Brandes). |
| [`Components.java`](#componentsjava) | Bean | Chia đồ thị thành các phần rời nhau. |
| [`CutPoints.java`](#cutpointsjava) | Bean | Những chỗ mà mất đi thì đồ thị đứt rời. |
| [`GroupRefiner.java`](#grouprefinerjava) | Lớp | Bước chia nhỏ của thuật toán Leiden: trong mỗi nhóm mà Louvain vừa tìm được, bắt đầu lại với mỗi đỉnh một phần rồi gộp dần, chỉ gộp những phần gắn đủ chặt với cả nhóm. |
| [`LabelPropagation.java`](#labelpropagationjava) | Bean | Tìm nhóm bằng cách lan nhãn: ban đầu mỗi đỉnh một nhãn riêng, rồi mỗi đỉnh theo nhãn phổ biến quanh nó. |
| [`Louvain.java`](#louvainjava) | Bean | Chia nhóm sao cho cạnh nằm trong nhóm nhiều hơn hẳn mức ngẫu nhiên (modularity). |
| [`Triangles.java`](#trianglesjava) | Bean | Các đỉnh gắn với nhau chặt tới đâu. |

## `Centrality.java`

*Bean, 221 dòng, `algorithm/olap/centrality/Centrality.java`.*

Đỉnh nằm ở trung tâm tới đâu, theo năm cách hiểu.

Năm cách hiểu chữ "quan trọng":

| Tên | Quan trọng là | Ví dụ |
|---|---|---|
| `degree` | nhiều cạnh | người gọi điện nhiều nhất |
| `closeness_centrality` | gần mọi người | đặt kho hàng ở đâu |
| `betweenness_centrality` | nằm trên nhiều đường ngắn nhất | cây cầu, người môi giới |
| `stress_centrality` | như trên, đếm số đường | |
| `eigenvector_centrality` | quen người quan trọng | |

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `AtomicInteger` (số đếm nhiều luồng tăng an toàn), `AtomicLongArray` (mảng số nhiều luồng đổi an toàn).
- Hàm truyền như giá trị: `IntConsumer` (nhận một số nguyên), `IntFunction` (số nguyên vào, một thứ ra).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 20
@Component
class Centrality implements GlobalAlgorithm.Group {
    /** Chia các đỉnh xuất phát thành số phần cố định, để dùng bao nhiêu luồng thì kết quả cũng như nhau. */
    private static final int PARTS = 16;
```

- **Dòng 20.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 21.** `implements`: `GlobalAlgorithm.Group`.
- **Dòng 23.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `Centrality.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 25
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of(
            "degree",
            Centrality::degree,
            "closeness_centrality",
            Centrality::closeness,
            "betweenness_centrality",
            Centrality::betweenness,
            "stress_centrality",
            Centrality::stress,
            "eigenvector_centrality",
            Centrality::eigenvector);
}
```

- **Dòng 25.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 27.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 29.** [`Centrality.degree`](#centralitydegree): Có bao nhiêu cạnh. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 31.** [`Centrality.closeness`](#centralitycloseness): Các đỉnh khác đi tới nó gần hay xa: số đỉnh tới được chia cho tổng khoảng cách.
- **Dòng 33.** [`Centrality.betweenness`](#centralitybetweenness): Có bao nhiêu phần đường ngắn nhất giữa các cặp đỉnh khác đi qua nó, theo thuật toán Brandes.
- **Dòng 35.** [`Centrality.stress`](#centralitystress): Có bao nhiêu đường ngắn nhất giữa các đỉnh khác đi qua nó.
- **Dòng 37.** [`Centrality.eigenvector`](#centralityeigenvector): Đỉnh quan trọng khi hàng xóm của nó quan trọng (Power Iteration).

### `Centrality.degree`

Có bao nhiêu cạnh.

*Ai gọi: [`Centrality.algorithms`](#centralityalgorithms).*

```java 41
private static AlgorithmOutcome degree(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    Direction direction = algorithmRun.algorithmParameters.choice("degree.direction", Direction.OUT);
    return AlgorithmOutcome.counts(
            inMemoryGraph,
            IntStream.range(0, inMemoryGraph.size())
                    .mapToLong(v -> switch (direction) {
                        case OUT -> inMemoryGraph.out.degree(v);
                        case IN -> inMemoryGraph.in.degree(v);
                        case BOTH -> inMemoryGraph.out.degree(v) + inMemoryGraph.in.degree(v);
                    })
                    .toArray());
}
```

- **Dòng 42.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 44.** [`AlgorithmOutcome.counts`](may-toan-do-thi.md#algorithmoutcomecounts): Mỗi đỉnh một số nguyên, số âm là không có.
- **Dòng 46.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 47.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `Centrality.closeness`

Các đỉnh khác đi tới nó gần hay xa: số đỉnh tới được chia cho tổng khoảng cách. Đỉnh ở một cụm nhỏ tách rời dễ có điểm cao, nên công thức của Wasserman và Faust nhân thêm tỷ lệ đỉnh tới được.

*Ai gọi: [`Centrality.algorithms`](#centralityalgorithms).*

```java 59
private static AlgorithmOutcome closeness(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    boolean improved = algorithmRun.algorithmParameters.flag("closeness_centrality.wf_improved", true);
    int size = inMemoryGraph.size();
    int[] sources = algorithmRun.sample(
            size, algorithmRun.algorithmParameters.real("closeness_centrality.sample_rate", 1, 1));
    boolean[] chosen = new boolean[size];
    for (int source : sources) {
        chosen[source] = true;
    }
    AtomicLongArray total = new AtomicLongArray(size);
    AtomicLongArray reached = new AtomicLongArray(size);
    fromEach(algorithmRun, sources, part -> new DistanceSums(algorithmRun, inMemoryGraph, total, reached)::addFrom);
    double[] scores = new double[size];
    for (int v = 0; v < size; v++) {
        double near = reached.get(v);
        if (near == 0) {
            continue;
        }
        double others = sources.length - (chosen[v] ? 1 : 0);
        double share = improved ? near / others : 1;
        scores[v] = near / total.get(v) * share;
    }
    return AlgorithmOutcome.scores(inMemoryGraph, scores).with("sources", sources.length);
}
```

- **Dòng 63.** [`AlgorithmRun.sample`](may-toan-do-thi.md#algorithmrunsample): Chọn ra một phần các số từ 0 tới `size - 1`, ít nhất một số.
- **Dòng 64.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 65.** `new kiểu[n]`: tạo mảng `n` ô.
- **Dòng 66.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 69.** `AtomicLongArray total = new AtomicLongArray(size);`: Nhiều luồng cùng cộng vào một ô, nên cần mảng cộng an toàn.
- **Dòng 76.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 78.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 82.** [`AlgorithmOutcome.scores`](may-toan-do-thi.md#algorithmoutcomescores): Mỗi đỉnh một số, `Double.NaN` là không có.

### `Centrality.betweenness`

Có bao nhiêu phần đường ngắn nhất giữa các cặp đỉnh khác đi qua nó, theo thuật toán Brandes. Hai đỉnh nối nhau bằng nhiều cạnh thì chỉ tính là một đường.

*Ai gọi: [`Centrality.algorithms`](#centralityalgorithms).*

```java 89
private static AlgorithmOutcome betweenness(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    boolean endpoints = algorithmRun.algorithmParameters.flag("betweenness_centrality.use_endpoint", false);
    int size = inMemoryGraph.size();
    int[] sources = algorithmRun.sample(
            size, algorithmRun.algorithmParameters.real("betweenness_centrality.sample_rate", 1, 1));
    double[] scores = through(algorithmRun, inMemoryGraph, sources, true, endpoints);
    double pairs = endpoints ? (double) size * (size - 1) : (size - 1.0) * (size - 2.0);
    double scale = pairs <= 0 ? 0 : (double) size / sources.length / pairs;
    return AlgorithmOutcome.scores(
                    inMemoryGraph,
                    Arrays.stream(scores).map(score -> score * scale).toArray())
            .with("sources", sources.length);
}
```

- **Dòng 93.** `int[] sources = algorithmRun.sample(`: Tính đủ thì phải loang từ **mọi** đỉnh. Đồ thị lớn thì chọn một phần rồi nhân lên.
- **Dòng 95.** [`Centrality.through`](#centralitythrough): Đi từ từng đỉnh trong `sources`, rồi lần ngược lại để cộng cho mỗi đỉnh những đường ngắn nhất đi qua nó.
- **Dòng 100.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.

### `Centrality.stress`

Có bao nhiêu đường ngắn nhất giữa các đỉnh khác đi qua nó. Như Betweenness, nhưng đếm số đường chứ không tính phần.

*Ai gọi: [`Centrality.algorithms`](#centralityalgorithms).*

```java 108
private static AlgorithmOutcome stress(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int size = inMemoryGraph.size();
    int[] sources =
            algorithmRun.sample(size, algorithmRun.algorithmParameters.real("stress_centrality.sample_rate", 1, 1));
    double[] scores = through(algorithmRun, inMemoryGraph, sources, false, false);
    double scale = (double) size / Math.max(1, sources.length);
    return AlgorithmOutcome.scores(
                    inMemoryGraph,
                    Arrays.stream(scores).map(score -> score * scale).toArray())
            .with("sources", sources.length);
}
```

- **Dòng 114.** `max` của `Math`: lấy số lớn hơn.

### `Centrality.eigenvector`

Đỉnh quan trọng khi hàng xóm của nó quan trọng (Power Iteration). Mỗi vòng, một đỉnh nhận điểm của các hàng xóm và giữ lại điểm cũ; giữ lại để điểm không nhảy qua nhảy lại mãi giữa hai nhóm đỉnh. Bình phương các điểm cộng lại bằng 1.

*Ai gọi: [`Centrality.algorithms`](#centralityalgorithms).*

```java 126
private static AlgorithmOutcome eigenvector(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray from = inMemoryGraph.links(
            algorithmRun.algorithmParameters.choice("eigenvector_centrality.direction", Direction.IN));
    double enough = algorithmRun.algorithmParameters.real("eigenvector_centrality.diff_threshold", 0.000001, 1);
    int size = inMemoryGraph.size();
    double[] score = new double[size];
    Arrays.fill(score, 1 / Math.sqrt(size));
    double[] next = new double[size];
    double change = Double.MAX_VALUE;
    int step = 0;
    while (step < algorithmRun.maxStep() && change > enough) {
        double[] now = score;
        double[] then = next;
        algorithmRun.each(size, v -> {
            double sum = now[v];
            for (int i = from.start()[v]; i < from.start()[v + 1]; i++) {
                sum += now[from.to()[i]];
            }
            then[v] = sum;
        });
        double length = Math.sqrt(algorithmRun.sum(size, v -> then[v] * then[v]));
        algorithmRun.each(size, v -> then[v] /= length);
        change = algorithmRun.sum(size, v -> Math.abs(then[v] - now[v]));
        score = then;
        next = now;
        algorithmRun.progress(++step, algorithmRun.maxStep());
    }
    return AlgorithmOutcome.scores(inMemoryGraph, score).with("steps", step).with("converged", change <= enough);
}
```

- **Dòng 133.** `fill` của `Arrays`: điền một giá trị vào cả mảng. `sqrt` của `Math`: căn bậc hai.
- **Dòng 137.** [`AlgorithmRun.maxStep`](may-toan-do-thi.md#algorithmrunmaxstep): Số vòng lặp tối đa.
- **Dòng 140.** [`AlgorithmRun.each`](may-toan-do-thi.md#algorithmruneach): Làm `work` cho mọi số từ 0 tới `size - 1`, chia cho các luồng. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 141.** `double sum = now[v];`: Cộng cả điểm cũ của mình. Không có nó, trên đồ thị hai phe điểm nhảy qua nhảy lại mãi không dừng.
- **Dòng 147.** [`AlgorithmRun.sum`](may-toan-do-thi.md#algorithmrunsum): Cộng theo từng khúc cố định rồi mới cộng các khúc, nên dùng bao nhiêu luồng cũng ra đúng một số.
- **Dòng 152.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

### `Centrality.through`

Đi từ từng đỉnh trong `sources`, rồi lần ngược lại để cộng cho mỗi đỉnh những đường ngắn nhất đi qua nó.

Thuật toán **Brandes**. Cách ngây thơ là xét từng cặp đỉnh, tốn khối thời gian. Cách này loang từ mỗi đỉnh một lần, rồi đi **ngược** từ xa về gần để cộng dồn.

- `shares`: giữa hai đỉnh có k đường ngắn nhất thì mỗi đường chỉ tính một phần k; false là tính mỗi đường một
- `endpoints`: tính cả hai đầu của đường

*Ai gọi: [`Centrality.betweenness`](#centralitybetweenness), [`Centrality.stress`](#centralitystress).*

```java 163
private static double[] through(
        AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, int[] sources, boolean shares, boolean endpoints) {
    int size = inMemoryGraph.size();
    AdjacencyArray links = inMemoryGraph.out.distinct();
    double[][] parts = new double[PARTS][];
    fromEach(algorithmRun, sources, part -> {
        ShortestPathCounter counter = new ShortestPathCounter(algorithmRun, links, shares, endpoints);
        parts[part] = counter.sum;
        return counter::addPathsFrom;
    });
    double[] all = new double[size];
    for (double[] part : parts) {
        for (int v = 0; part != null && v < size; v++) {
            all[v] += part[v];
        }
    }
    return all;
}
```

- **Dòng 166.** [`AdjacencyArray.distinct`](may-toan-do-thi.md#adjacencyarraydistinct): Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó.
- **Dòng 171.** [`ShortestPathCounter.addPathsFrom`](#shortestpathcounteraddpathsfrom): Cộng thêm mọi đường ngắn nhất bắt đầu từ đỉnh này.

### `Centrality.fromEach`

- `worker`: tạo việc phải làm với từng đỉnh xuất phát; mỗi phần chỉ tạo một lần để dùng lại các mảng

*Ai gọi: [`Centrality.closeness`](#centralitycloseness), [`Centrality.through`](#centralitythrough).*

```java 183
private static void fromEach(AlgorithmRun algorithmRun, int[] sources, IntFunction<IntConsumer> worker) {
    AtomicInteger done = new AtomicInteger();
    algorithmRun.share(Math.min(PARTS, sources.length), part -> {
        IntConsumer work = worker.apply(part);
        for (int i = part; i < sources.length; i += PARTS) {
            work.accept(sources[i]);
            algorithmRun.progress(done.incrementAndGet(), sources.length);
        }
    });
}
```

- **Dòng 185.** [`AlgorithmRun.share`](may-toan-do-thi.md#algorithmrunshare): Như `each`, dành cho phần việc nặng: mỗi lần nhận đúng một số. `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 187.** `for (int i = part; i < sources.length; i += PARTS) {`: Phần 0 lấy đỉnh 0, 16, 32…; phần 1 lấy 1, 17, 33… Số phần cố định là 16, không phụ thuộc máy có mấy lõi.
- **Dòng 189.** `incrementAndGet` của `AtomicInteger`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.

### `Centrality.DistanceSums`

Cộng khoảng cách từ mỗi đỉnh xuất phát tới mọi đỉnh nó đi tới. Mỗi luồng giữ một cái để dùng lại các mảng.

```java 195
private static final class DistanceSums {
    private final AlgorithmRun algorithmRun;
    private final InMemoryGraph graph;
    private final AtomicLongArray total;
    private final AtomicLongArray reached;
    private final int[] distance;
    private final int[] queue;
```

- **Dòng 196.** `algorithmRun`: [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava). Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 197.** `graph`: [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava). Cả đồ thị trong bộ nhớ.
- **Dòng 198.** `total`: mảng số nhiều luồng đổi an toàn.

### `Centrality.DistanceSums (tạo)`

*Ai gọi: [`Centrality.closeness`](#centralitycloseness).*

```java 203
DistanceSums(AlgorithmRun algorithmRun, InMemoryGraph graph, AtomicLongArray total, AtomicLongArray reached) {
    this.algorithmRun = algorithmRun;
    this.graph = graph;
    this.total = total;
    this.reached = reached;
    this.distance = new int[graph.size()];
    this.queue = new int[graph.size()];
}
```

- **Dòng 204.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `Centrality.DistanceSums.addFrom`

*Ai gọi: [`Centrality.closeness`](#centralitycloseness).*

```java 212
void addFrom(int source) {
    Arrays.fill(distance, -1);
    int count = BreadthFirstSearch.walk(algorithmRun, graph.out, source, Integer.MAX_VALUE, distance, queue);
    for (int i = 1; i < count; i++) {
        total.addAndGet(queue[i], distance[queue[i]]);
        reached.incrementAndGet(queue[i]);
    }
}
```

- **Dòng 214.** [`BreadthFirstSearch.walk`](may-toan-do-thi.md#breadthfirstsearchwalk): Ghi khoảng cách từ `source` vào `distance`; đỉnh đã có khoảng cách thì không đi qua nữa.
- **Dòng 215.** `for (int i = 1; i < count; i++) {`: `queue` xếp từ gần tới xa, nên đi ngược là từ xa về gần.

## `PageRank.java`

*Bean, 119 dòng, `algorithm/olap/centrality/PageRank.java`.*

Đỉnh quan trọng là đỉnh được nhiều đỉnh quan trọng trỏ tới.

Thuật toán làm nên Google. Tưởng tượng một người bấm liên kết ngẫu nhiên mãi mãi: trang nào hay được ghé thì quan trọng.

```text
vòng 0:  mỗi đỉnh 1/n điểm
vòng k:  mỗi đỉnh chia đều điểm cho các đỉnh nó trỏ tới; giữ 85 %, còn 15 % rải đều
```

Chỉ sau vài chục vòng là điểm gần như đứng yên.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava).

### Khai báo

```java 13
@Component
class PageRank implements GlobalAlgorithm.Group {
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 14.** `implements`: `GlobalAlgorithm.Group`.

### `PageRank.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 15
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("pagerank", PageRank::global, "ppr", PageRank::personal, "hits", PageRank::hits);
}
```

- **Dòng 15.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 17.** [`PageRank.global`](#pagerankglobal): Điểm của cả đồ thị cộng lại bằng 1. [`PageRank.personal`](#pagerankpersonal): Như PageRank, nhưng luôn quay về một đỉnh, nên điểm nói lên các đỉnh khác gần đỉnh đó tới đâu. [`PageRank.hits`](#pagerankhits): Mỗi đỉnh có hai điểm (Kleinberg): nguồn tin tốt khi được nhiều trang chỉ dẫn tốt trỏ tới, trang chỉ dẫn tốt khi trỏ tới nhiều nguồn tin tốt.

### `PageRank.Score`

```java 20
private enum Score {
    AUTHORITY,
    HUB
}
```

- **Dòng 20.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `PageRank.global`

Điểm của cả đồ thị cộng lại bằng 1.

*Ai gọi: [`PageRank.algorithms`](#pagerankalgorithms).*

```java 26
private static AlgorithmOutcome global(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    double[] home = new double[inMemoryGraph.size()];
    Arrays.fill(home, 1.0 / inMemoryGraph.size());
    return spread(algorithmRun, inMemoryGraph, home, "pagerank");
}
```

- **Dòng 27.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 30.** [`PageRank.spread`](#pagerankspread): Hình dung một người đi ngẫu nhiên theo cạnh: mỗi bước, họ đi tiếp với xác suất `damping`, còn không thì nhảy tới một đỉnh theo xác suất `home`.

### `PageRank.personal`

Như PageRank, nhưng luôn quay về một đỉnh, nên điểm nói lên các đỉnh khác gần đỉnh đó tới đâu.

Như trên, nhưng 15 % luôn về **một** đỉnh. Điểm thành "gần đỉnh đó tới đâu".

*Ai gọi: [`PageRank.algorithms`](#pagerankalgorithms).*

```java 34
private static AlgorithmOutcome personal(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    double[] home = new double[inMemoryGraph.size()];
    home[algorithmRun.vertex(inMemoryGraph, "ppr.source")] = 1;
    return spread(algorithmRun, inMemoryGraph, home, "ppr");
}
```

- **Dòng 37.** [`AlgorithmRun.vertex`](may-toan-do-thi.md#algorithmrunvertex): Đỉnh ghi ở ô `field`.

### `PageRank.hits`

Mỗi đỉnh có hai điểm (Kleinberg): nguồn tin tốt khi được nhiều trang chỉ dẫn tốt trỏ tới, trang chỉ dẫn tốt khi trỏ tới nhiều nguồn tin tốt. Bình phương các điểm mỗi loại cộng lại bằng 1.

*Ai gọi: [`PageRank.algorithms`](#pagerankalgorithms).*

```java 45
private static AlgorithmOutcome hits(AlgorithmRun algorithmRun) {
    Score wanted = algorithmRun.algorithmParameters.choice("hits.score", Score.AUTHORITY);
    double enough = algorithmRun.algorithmParameters.real("hits.diff_threshold", 0.000001, 1);
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int size = inMemoryGraph.size();
    double[] authority = new double[size];
    double[] hub = new double[size];
    double[] old = new double[size];
    Arrays.fill(hub, 1);
    double change = Double.MAX_VALUE;
    int step = 0;
    while (step < algorithmRun.maxStep() && change > enough) {
        System.arraycopy(authority, 0, old, 0, size);
        gather(algorithmRun, inMemoryGraph.in, hub, authority);
        gather(algorithmRun, inMemoryGraph.out, authority, hub);
        change = algorithmRun.sum(size, v -> Math.abs(authority[v] - old[v]));
        algorithmRun.progress(++step, algorithmRun.maxStep());
    }
    return AlgorithmOutcome.scores(inMemoryGraph, wanted == Score.HUB ? hub : authority)
            .with("steps", step)
            .with("converged", change <= enough);
}
```

- **Dòng 47.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 56.** [`AlgorithmRun.maxStep`](may-toan-do-thi.md#algorithmrunmaxstep): Số vòng lặp tối đa.
- **Dòng 57.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.
- **Dòng 58.** [`PageRank.gather`](#pagerankgather): Điểm mới của mỗi đỉnh là tổng điểm của các đỉnh ở đầu kia, rồi chia đều lại cho độ dài bằng 1.
- **Dòng 60.** [`AlgorithmRun.sum`](may-toan-do-thi.md#algorithmrunsum): Cộng theo từng khúc cố định rồi mới cộng các khúc, nên dùng bao nhiêu luồng cũng ra đúng một số.
- **Dòng 61.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 63.** [`AlgorithmOutcome.scores`](may-toan-do-thi.md#algorithmoutcomescores): Mỗi đỉnh một số, `Double.NaN` là không có.

### `PageRank.gather`

Điểm mới của mỗi đỉnh là tổng điểm của các đỉnh ở đầu kia, rồi chia đều lại cho độ dài bằng 1.

*Ai gọi: [`PageRank.hits`](#pagerankhits).*

```java 69
private static void gather(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray, double[] from, double[] into) {
    algorithmRun.each(into.length, v -> {
        double sum = 0;
        for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
            sum += from[adjacencyArray.to()[i]];
        }
        into[v] = sum;
    });
    double length = Math.sqrt(algorithmRun.sum(into.length, v -> into[v] * into[v]));
    if (length > 0) {
        algorithmRun.each(into.length, v -> into[v] /= length);
    }
}
```

- **Dòng 70.** [`AlgorithmRun.each`](may-toan-do-thi.md#algorithmruneach): Làm `work` cho mọi số từ 0 tới `size - 1`, chia cho các luồng.
- **Dòng 72.** Mỗi đỉnh tự **gom** điểm về, không đi **phát** cho người khác. Gom thì mỗi luồng chỉ ghi vào ô của mình, không cần khóa.

### `PageRank.spread`

Hình dung một người đi ngẫu nhiên theo cạnh: mỗi bước, họ đi tiếp với xác suất `damping`, còn không thì nhảy tới một đỉnh theo xác suất `home`. Hết đường đi thì cũng nhảy. Điểm là xác suất họ đang đứng ở đỉnh đó.

*Ai gọi: [`PageRank.global`](#pagerankglobal), [`PageRank.personal`](#pagerankpersonal).*

```java 88
private static AlgorithmOutcome spread(
        AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, double[] home, String prefix) {
    double damping = algorithmRun.algorithmParameters.real(prefix + ".damping", 0.85, 1);
    double enough = algorithmRun.algorithmParameters.real(prefix + ".diff_threshold", 0.00001, 1);
    int size = inMemoryGraph.size();
    int[] from = inMemoryGraph.in.to();
    double[] rank = home.clone();
    double[] share = new double[size];
    double[] next = new double[size];
    double change = Double.MAX_VALUE;
    int step = 0;
    while (step < algorithmRun.maxStep() && change > enough) {
        double[] now = rank;
        double[] then = next;
        algorithmRun.each(
                size, v -> share[v] = inMemoryGraph.out.degree(v) == 0 ? 0 : now[v] / inMemoryGraph.out.degree(v));
        double stuck = algorithmRun.sum(size, v -> inMemoryGraph.out.degree(v) == 0 ? now[v] : 0);
        algorithmRun.each(size, v -> {
            double coming = 0;
            for (int i = inMemoryGraph.in.start()[v]; i < inMemoryGraph.in.start()[v + 1]; i++) {
                coming += share[from[i]];
            }
            then[v] = damping * coming + (1 - damping + damping * stuck) * home[v];
        });
        change = algorithmRun.sum(size, v -> Math.abs(then[v] - now[v]));
        rank = then;
        next = now;
        algorithmRun.progress(++step, algorithmRun.maxStep());
    }
    return AlgorithmOutcome.scores(inMemoryGraph, rank).with("steps", step).with("converged", change <= enough);
}
```

- **Dòng 104.** Đỉnh không trỏ đi đâu thì điểm kẹt lại đó và biến mất dần. Gom lại rải đều, nên tổng luôn bằng 1.
- **Dòng 114.** `next = now;`: Hai mảng dùng luân phiên, không tạo mảng mới mỗi vòng.

## `ShortestPathCounter.java`

*Lớp, 88 dòng, `algorithm/olap/centrality/ShortestPathCounter.java`.*

Đếm có bao nhiêu đường ngắn nhất đi qua từng đỉnh (thuật toán Brandes). Mỗi luồng giữ một bộ đếm riêng để dùng lại các mảng, làm xong mới cộng `sum` của mọi luồng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava).

### Khai báo

```java 12
final class ShortestPathCounter {
    private final AlgorithmRun algorithmRun;
    private final AdjacencyArray links;
    private final boolean shares;
    private final boolean endpoints;

    /** Tổng của từng đỉnh, cộng dồn qua mọi đỉnh xuất phát. */
    final double[] sum;

    private final int[] distance;
    /** Các đỉnh theo thứ tự gặp, gần trước xa sau. */
    private final int[] queue;
    /** Từ đỉnh xuất phát có mấy đường ngắn nhất tới đỉnh này. */
    private final double[] ways;
    /** Phần của những đường đi qua đỉnh này rồi đi tiếp. */
    private final double[] passing;
```

- **Dòng 13.** `algorithmRun`: [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava). Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng.
- **Dòng 14.** `links`: [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava). Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`.

### `ShortestPathCounter (tạo)`

- `shares`: giữa hai đỉnh có k đường ngắn nhất thì mỗi đường chỉ tính một phần k; false là tính mỗi đường một
- `endpoints`: tính cả hai đầu của đường

*Ai gọi: [`Centrality.through`](#centralitythrough).*

```java 33
ShortestPathCounter(AlgorithmRun algorithmRun, AdjacencyArray links, boolean shares, boolean endpoints) {
    this.algorithmRun = algorithmRun;
    this.links = links;
    this.shares = shares;
    this.endpoints = endpoints;
    this.sum = new double[links.size()];
    this.distance = new int[links.size()];
    this.queue = new int[links.size()];
    this.ways = new double[links.size()];
    this.passing = new double[links.size()];
}
```

### `ShortestPathCounter.addPathsFrom`

Cộng thêm mọi đường ngắn nhất bắt đầu từ đỉnh này.

*Ai gọi: [`Centrality.through`](#centralitythrough).*

```java 46
void addPathsFrom(int source) {
    Arrays.fill(distance, -1);
    int count = BreadthFirstSearch.walk(algorithmRun, links, source, Integer.MAX_VALUE, distance, queue);
    countWays(source, count);
    for (int i = count - 1; i >= 0; i--) {
        addPassing(queue[i], source);
    }
    if (endpoints) {
        sum[source] += count - 1;
    }
}
```

- **Dòng 48.** [`BreadthFirstSearch.walk`](may-toan-do-thi.md#breadthfirstsearchwalk): Ghi khoảng cách từ `source` vào `distance`; đỉnh đã có khoảng cách thì không đi qua nữa.
- **Dòng 49.** [`ShortestPathCounter.countWays`](#shortestpathcountercountways): Đi từ gần ra xa: số đường tới một đỉnh bằng tổng số đường tới những đỉnh đứng ngay trước nó.
- **Dòng 51.** [`ShortestPathCounter.addPassing`](#shortestpathcounteraddpassing): Đi từ xa về gần: mọi đỉnh đứng sau `v` đã tính xong rồi mới tính `v`.

### `ShortestPathCounter.countWays`

Đi từ gần ra xa: số đường tới một đỉnh bằng tổng số đường tới những đỉnh đứng ngay trước nó.

*Ai gọi: [`ShortestPathCounter.addPathsFrom`](#shortestpathcounteraddpathsfrom).*

```java 59
private void countWays(int source, int count) {
    for (int i = 0; i < count; i++) {
        ways[queue[i]] = 0;
        passing[queue[i]] = 0;
    }
    ways[source] = 1;
    for (int i = 0; i < count; i++) {
        int v = queue[i];
        for (int j = links.start()[v]; j < links.start()[v + 1]; j++) {
            int next = links.to()[j];
            if (distance[next] == distance[v] + 1) {
                ways[next] += ways[v];
            }
        }
    }
}
```

- **Dòng 69.** `if (distance[next] == distance[v] + 1) {`: Đếm số đường ngắn nhất tới từng đỉnh: bằng tổng số đường tới các đỉnh đứng ngay trước nó.

### `ShortestPathCounter.addPassing`

Đi từ xa về gần: mọi đỉnh đứng sau `v` đã tính xong rồi mới tính `v`.

*Ai gọi: [`ShortestPathCounter.addPathsFrom`](#shortestpathcounteraddpathsfrom).*

```java 77
private void addPassing(int v, int source) {
    for (int j = links.start()[v]; j < links.start()[v + 1]; j++) {
        int next = links.to()[j];
        if (distance[next] == distance[v] + 1) {
            passing[v] += (shares ? ways[v] / ways[next] : 1) * (1 + passing[next]);
        }
    }
    if (v != source) {
        sum[v] += passing[v] * (shares ? 1 : ways[v]) + (endpoints ? 1 : 0);
    }
}
```

## `Components.java`

*Bean, 80 dòng, `algorithm/olap/community/Components.java`.*

Chia đồ thị thành các phần rời nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`UnionFind`](may-toan-do-thi.md#unionfindjava).

### Khai báo

```java 14
@Component
class Components implements GlobalAlgorithm.Group {
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `implements`: `GlobalAlgorithm.Group`.

### `Components.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 16
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("wcc", Components::weak, "scc", Components::strong);
}
```

- **Dòng 16.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 18.** [`Components.weak`](#componentsweak): Hai đỉnh cùng phần nếu có đường nối, không xét chiều cạnh. [`Components.strong`](#componentsstrong): Hai đỉnh cùng phần nếu đi theo chiều cạnh thì tới được nhau.

### `Components.weak`

Hai đỉnh cùng phần nếu có đường nối, không xét chiều cạnh.

*Ai gọi: [`Components.algorithms`](#componentsalgorithms).*

```java 22
private static AlgorithmOutcome weak(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    return AlgorithmOutcome.groups(inMemoryGraph, UnionFind.connected(algorithmRun, inMemoryGraph.out, null));
}
```

- **Dòng 23.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 24.** [`AlgorithmOutcome.groups`](may-toan-do-thi.md#algorithmoutcomegroups): Mỗi đỉnh thuộc một nhóm. [`UnionFind.connected`](may-toan-do-thi.md#unionfindconnected): Nhóm của từng đỉnh, không xét chiều cạnh.

### `Components.strong`

Hai đỉnh cùng phần nếu đi theo chiều cạnh thì tới được nhau. Dùng thuật toán Tarjan, viết bằng vòng lặp vì đường đi dài sẽ làm tràn ngăn xếp nếu gọi đệ quy.

**Tarjan**: tìm nhóm mà ai cũng tới được ai *theo chiều mũi tên*. Ví dụ các công ty sở hữu chéo lẫn nhau.

*Ai gọi: [`Components.algorithms`](#componentsalgorithms).*

```java 31
private static AlgorithmOutcome strong(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray out = inMemoryGraph.out;
    int size = inMemoryGraph.size();
    int[] order = BreadthFirstSearch.unvisited(size);
    int[] low = new int[size];
    int[] group = BreadthFirstSearch.unvisited(size);
    int[] open = new int[size];
    int[] path = new int[size];
    int[] next = new int[size];
    int seen = 0;
    int opened = 0;
    for (int start = 0; start < size; start++) {
        if (order[start] >= 0) {
            continue;
        }
        int deep = 0;
        path[0] = start;
        while (deep >= 0) {
            int v = path[deep];
            if (order[v] < 0) {
                if (seen % 4096 == 0) {
                    algorithmRun.progress(seen, size);
                }
                order[v] = low[v] = seen++;
                next[v] = out.start()[v];
                open[opened++] = v;
            }
            if (next[v] < out.start()[v + 1]) {
                int to = out.to()[next[v]++];
                if (order[to] < 0) {
                    path[++deep] = to;
                } else if (group[to] < 0) {
                    low[v] = Math.min(low[v], order[to]);
                }
                continue;
            }
            if (low[v] == order[v]) {
                do {
                    group[open[--opened]] = v;
                } while (open[opened] != v);
            }
            if (--deep >= 0) {
                low[path[deep]] = Math.min(low[path[deep]], low[v]);
            }
        }
    }
    return AlgorithmOutcome.groups(inMemoryGraph, group);
}
```

- **Dòng 35.** [`BreadthFirstSearch.unvisited`](may-toan-do-thi.md#breadthfirstsearchunvisited): Chưa tới đỉnh nào: mọi chỗ là -1.
- **Dòng 53.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 62.** `path[++deep] = to;`: `path` và `next` thay cho lời gọi đệ quy: đang đứng ở đâu, đã thử tới cạnh thứ mấy.
- **Dòng 68.** `if (low[v] == order[v]) {`: Từ dưới `v` không vòng lên trên được nữa, vậy `v` là đỉnh đầu của một nhóm. Lấy cả nhóm ra khỏi ngăn xếp `open`.

## `CutPoints.java`

*Bean, 146 dòng, `algorithm/olap/community/CutPoints.java`.*

Những chỗ mà mất đi thì đồ thị đứt rời. Không xét chiều cạnh. Đi sâu dần từ một đỉnh (Hopcroft–Tarjan): phần nằm dưới một đỉnh mà không có cạnh nào vòng lên trên nó thì chỉ dính với phần còn lại qua đỉnh ấy. Viết bằng vòng lặp vì đường dài sẽ làm tràn ngăn xếp nếu gọi đệ quy.

Tìm **điểm yếu** của mạng: trạm nào hỏng, đường dây nào đứt thì mạng chia đôi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 21
@Component
class CutPoints implements GlobalAlgorithm.Group {
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `implements`: `GlobalAlgorithm.Group`.

### `CutPoints.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 23
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("articulation_points", CutPoints::vertices, "bridges", CutPoints::edges);
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 25.** [`CutPoints.vertices`](#cutpointsvertices): Những đỉnh mà bỏ đi thì phần chứa nó đứt thành nhiều mảnh. [`CutPoints.edges`](#cutpointsedges): Những cạnh mà bỏ đi thì hai đầu không còn đường tới nhau.

### `CutPoints.vertices`

Những đỉnh mà bỏ đi thì phần chứa nó đứt thành nhiều mảnh. Giá trị là số mảnh.

*Ai gọi: [`CutPoints.algorithms`](#cutpointsalgorithms).*

```java 29
private static AlgorithmOutcome vertices(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    Search search = new Search(algorithmRun, inMemoryGraph.simple());
    long[] pieces = new long[inMemoryGraph.size()];
    int count = 0;
    for (int v = 0; v < pieces.length; v++) {
        // Đỉnh xuất phát không có phần nào ở trên nó.
        pieces[v] = search.cut[v] + (search.parent[v] < 0 ? 0 : 1);
        if (pieces[v] < 2) {
            pieces[v] = -1;
        } else {
            count++;
        }
    }
    return AlgorithmOutcome.counts(inMemoryGraph, pieces).with("found", count);
}
```

- **Dòng 30.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 31.** [`InMemoryGraph.simple`](may-toan-do-thi.md#inmemorygraphsimple): Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó.
- **Dòng 36.** `search.cut[v] + (search.parent[v] < 0 ? 0 : 1)`: Số mảnh phía dưới cộng một mảnh phía trên.
- **Dòng 43.** [`AlgorithmOutcome.counts`](may-toan-do-thi.md#algorithmoutcomecounts): Mỗi đỉnh một số nguyên, số âm là không có.

### `CutPoints.edges`

Những cạnh mà bỏ đi thì hai đầu không còn đường tới nhau. Cạnh tách ra hai phần càng đều nhau càng đứng trước.

*Ai gọi: [`CutPoints.algorithms`](#cutpointsalgorithms).*

```java 49
private static AlgorithmOutcome edges(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray = inMemoryGraph.simple();
    Search search = new Search(algorithmRun, adjacencyArray);
    List<Integer> below = new ArrayList<>();
    for (int v = 0; v < inMemoryGraph.size(); v++) {
        if (search.parent[v] >= 0
                && search.low[v] == search.order[v]
                && single(inMemoryGraph.both(), v, search.parent[v])) {
            below.add(v);
        }
    }
    below.sort(Comparator.<Integer>comparingInt(
                    v -> -Math.min(search.under[v], search.under[search.root[v]] - search.under[v]))
            .thenComparingInt(v -> v));
    return AlgorithmOutcome.rows(
                    false,
                    below.stream()
                            .map(v -> new Row(
                                    inMemoryGraph.id(search.parent[v]),
                                    List.of(inMemoryGraph.id(search.parent[v]), inMemoryGraph.id(v))))
                            .toList())
            .with("found", below.size());
}
```

- **Dòng 57.** `&& single(inMemoryGraph.both(), v, search.parent[v])) {`: Có hai cạnh song song thì đứt một vẫn còn một.
- **Dòng 61.** `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 63.** `thenComparingInt` của `Comparator`: bằng nhau thì so tiếp số này.
- **Dòng 66.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 67.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 69.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 70.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `CutPoints.single`

Hai đỉnh chỉ nối nhau bằng đúng một cạnh.

*Ai gọi: [`CutPoints.edges`](#cutpointsedges).*

```java 75
private static boolean single(AdjacencyArray both, int from, int to) {
    int count = 0;
    for (int i = both.start()[from]; i < both.start()[from + 1]; i++) {
        if (both.to()[i] == to) {
            count++;
        }
    }
    return count == 1;
}
```

### `CutPoints.Search`

```java 85
private static final class Search {
    /** Thứ tự gặp từng đỉnh. */
    private final int[] order;
    /** Đỉnh gặp sớm nhất mà phần nằm dưới đỉnh này vòng lên được. */
    private final int[] low;

    private final int[] parent;
    private final int[] root;
    /** Số đỉnh nằm dưới, kể cả chính nó. */
    private final int[] under;
    /** Số phần nằm dưới chỉ dính với phần còn lại qua đỉnh này. */
    private final int[] cut;
```

- **Dòng 89.** `private final int[] low;`: Ý chính của thuật toán: "từ đây đi xuống rồi vòng lên được tới đâu". Không vòng lên quá được cha mình thì cha là điểm yếu.

### `CutPoints.Search (tạo)`

Khuôn đi theo chiều sâu không đệ quy, giống [`Components.strong`](#componentsstrong).

*Ai gọi: [`CutPoints.vertices`](#cutpointsvertices), [`CutPoints.edges`](#cutpointsedges).*

```java 98
Search(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray) {
    int size = adjacencyArray.size();
    algorithmRun.reserve(8L * Integer.BYTES * size);
    order = BreadthFirstSearch.unvisited(size);
    low = new int[size];
    parent = BreadthFirstSearch.unvisited(size);
    root = new int[size];
    under = new int[size];
    cut = new int[size];
    int[] next = adjacencyArray.start().clone();
    int seen = 0;
    for (int start = 0; start < size; start++) {
        if (order[start] >= 0) {
            continue;
        }
        int v = start;
        while (v >= 0) {
            if (order[v] < 0) {
                if (seen % 4096 == 0) {
                    algorithmRun.progress(seen, size);
                }
                order[v] = low[v] = seen++;
                under[v] = 1;
                root[v] = start;
            }
            if (next[v] < adjacencyArray.start()[v + 1]) {
                int to = adjacencyArray.to()[next[v]++];
                if (order[to] < 0) {
                    parent[to] = v;
                    v = to;
                } else if (to != parent[v]) {
                    low[v] = Math.min(low[v], order[to]);
                }
                continue;
            }
            int up = parent[v];
            if (up >= 0) {
                low[up] = Math.min(low[up], low[v]);
                under[up] += under[v];
                if (low[v] >= order[up]) {
                    cut[up]++;
                }
            }
            v = up;
        }
    }
}
```

- **Dòng 100.** [`AlgorithmRun.reserve`](may-toan-do-thi.md#algorithmrunreserve): Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.
- **Dòng 101.** [`BreadthFirstSearch.unvisited`](may-toan-do-thi.md#breadthfirstsearchunvisited): Chưa tới đỉnh nào: mọi chỗ là -1.
- **Dòng 117.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

## `GroupRefiner.java`

*Lớp, 114 dòng, `algorithm/olap/community/GroupRefiner.java`.*

Bước chia nhỏ của thuật toán Leiden: trong mỗi nhóm mà Louvain vừa tìm được, bắt đầu lại với mỗi đỉnh một phần rồi gộp dần, chỉ gộp những phần gắn đủ chặt với cả nhóm. Nhờ vậy không có phần nào bị đứt thành hai mảng rời.

**Mượn từ thư viện**

- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava).

### Khai báo

```java 10
final class GroupRefiner {
    private final AdjacencyArray links;
    private final double[] strength;
    private final int[] group;
    private final double resolution;
    private final double total;

    /** Phần của từng đỉnh, lấy số của một đỉnh trong đó. */
    private final int[] part;
    /** Tổng sức nối của các đỉnh trong một phần. */
    private final double[] sum;
    /** Tổng trọng số nối một phần với những phần khác cùng nhóm. */
    private final double[] tied;
    /** Đỉnh đã vào chung phần với đỉnh khác thì không đổi nữa. */
    private final boolean[] joined;
    /** Đỉnh đang xét nối với từng phần bao nhiêu. Xét xong đỉnh nào thì trả về 0. */
    private final double[] shared;
```

- **Dòng 11.** `links`: [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava). Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`.

### `GroupRefiner (tạo)`

- `group`: nhóm của từng đỉnh
- `total`: tổng trọng số của mọi cạnh, tính cả hai chiều

*Ai gọi: [`Louvain.refine`](#louvainrefine).*

```java 32
GroupRefiner(AdjacencyArray links, double[] strength, int[] group, double resolution, double total) {
    int size = links.size();
    this.links = links;
    this.strength = strength;
    this.group = group;
    this.resolution = resolution;
    this.total = total;
    this.part = IntStream.range(0, size).toArray();
    this.sum = strength.clone();
    this.tied = new double[size];
    this.joined = new boolean[size];
    this.shared = new double[size];
}
```

### `GroupRefiner.refine`

- `groups`: số nhóm

*Ai gọi: [`Louvain.refine`](#louvainrefine).*

```java 47
int[] refine(int groups) {
    double[] whole = new double[groups];
    for (int v = 0; v < part.length; v++) {
        whole[group[v]] += strength[v];
        tied[v] = tiesInsideGroup(v);
    }
    for (int v = 0; v < part.length; v++) {
        double all = whole[group[v]];
        if (!joined[v] && isWellTied(tied[v], strength[v], all)) {
            join(v, all);
        }
    }
    return part;
}
```

- **Dòng 55.** `if (!joined[v] && isWellTied(tied[v], strength[v], all)) {`: Đỉnh đã ghép, hoặc nối với phần còn lại của nhóm yếu hơn mức ngẫu nhiên, thì đứng riêng.
- **Dòng 56.** [`GroupRefiner.join`](#grouprefinerjoin): Cho đỉnh này vào phần có lợi nhất, nếu có phần nào có lợi.

### `GroupRefiner.tiesInsideGroup`

*Ai gọi: [`GroupRefiner.refine`](#grouprefinerrefine).*

```java 62
private double tiesInsideGroup(int v) {
    double ties = 0;
    for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
        if (group[links.to()[i]] == group[v]) {
            ties += links.weight()[i];
        }
    }
    return ties;
}
```

- **Dòng 65.** `if (group[links.to()[i]] == group[v]) {`: Chỉ tính cạnh nằm trong cùng nhóm.

### `GroupRefiner.isWellTied`

Phần này gắn với phần còn lại của nhóm ít nhất bằng mức trông đợi khi nối ngẫu nhiên.

*Ai gọi: [`GroupRefiner.refine`](#grouprefinerrefine), [`GroupRefiner.bestPart`](#grouprefinerbestpart).*

```java 73
private boolean isWellTied(double ties, double weight, double all) {
    return !(ties < resolution * weight * (all - weight) / total);
}
```

### `GroupRefiner.join`

Cho đỉnh này vào phần có lợi nhất, nếu có phần nào có lợi.

*Ai gọi: [`GroupRefiner.refine`](#grouprefinerrefine).*

```java 78
private void join(int v, double all) {
    for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
        if (group[links.to()[i]] == group[v]) {
            shared[part[links.to()[i]]] += links.weight()[i];
        }
    }
    int best = bestPart(v, all);
    if (best != v) {
        part[v] = best;
        joined[v] = true;
        joined[best] = true;
        sum[best] += strength[v];
        tied[best] += tied[v] - 2 * shared[best];
    }
    for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
        shared[part[links.to()[i]]] = 0;
    }
}
```

- **Dòng 84.** [`GroupRefiner.bestPart`](#grouprefinerbestpart): Hai phần có lợi như nhau thì chọn số nhỏ hơn, để lần nào chạy cũng ra một kết quả.
- **Dòng 86.** `part[v] = best;`: Đánh dấu cả hai: phần `best` không còn là một đỉnh đứng riêng nữa nên đỉnh gốc của nó không được bỏ đi nơi khác.
- **Dòng 90.** `tied[best] += tied[v] - 2 * shared[best];`: Cạnh giữa `v` và `best` trước đây được tính ở cả hai bên, giờ nằm bên trong nên trừ hai lần.
- **Dòng 93.** `shared[part[links.to()[i]]] = 0;`: Chỉ xóa những ô vừa dùng. Xóa cả mảng cho mỗi đỉnh thì rất chậm.

### `GroupRefiner.bestPart`

Hai phần có lợi như nhau thì chọn số nhỏ hơn, để lần nào chạy cũng ra một kết quả.

*Ai gọi: [`GroupRefiner.join`](#grouprefinerjoin).*

```java 98
private int bestPart(int v, double all) {
    double most = 0;
    int best = v;
    for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
        int other = part[links.to()[i]];
        if (group[links.to()[i]] != group[v] || !isWellTied(tied[other], sum[other], all)) {
            continue;
        }
        double gain = shared[other] - resolution * strength[v] * sum[other] / total;
        if (gain > most || gain == most && best != v && other < best) {
            most = gain;
            best = other;
        }
    }
    return best;
}
```

- **Dòng 106.** Được lợi bao nhiêu khi vào phần đó: độ nối thật trừ độ nối trông đợi nếu các cạnh xếp ngẫu nhiên.

## `LabelPropagation.java`

*Bean, 148 dòng, `algorithm/olap/community/LabelPropagation.java`.*

Tìm nhóm bằng cách lan nhãn: ban đầu mỗi đỉnh một nhãn riêng, rồi mỗi đỉnh theo nhãn phổ biến quanh nó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `SplittableRandom` (ngẫu nhiên nhanh, tách được cho nhiều luồng).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`AlgorithmResults.Row`](../graphdata/hop-dong.md#algorithmresultsjava).

### Khai báo

```java 19
@Component
public class LabelPropagation implements GlobalAlgorithm.Group {
```

- **Dòng 19.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 20.** `implements`: `GlobalAlgorithm.Group`.

### `LabelPropagation.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 21
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of("lpa", LabelPropagation::one, "slpa", LabelPropagation::many);
}
```

- **Dòng 21.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 23.** [`LabelPropagation.one`](#labelpropagationone): Mỗi đỉnh thuộc một nhóm. [`LabelPropagation.many`](#labelpropagationmany): Mỗi đỉnh có thể thuộc vài nhóm.

### `LabelPropagation.one`

Mỗi đỉnh thuộc một nhóm. Đỉnh chỉ đổi khi có nhãn phổ biến hơn hẳn nhãn đang giữ, nên lần đổi nào cũng tăng số cạnh nối hai đỉnh cùng nhãn, và việc này chắc chắn dừng.

*Ai gọi: [`LabelPropagation.algorithms`](#labelpropagationalgorithms).*

```java 30
private static AlgorithmOutcome one(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    AdjacencyArray adjacencyArray = inMemoryGraph.both();
    int size = inMemoryGraph.size();
    int[] label = IntStream.range(0, size).toArray();
    int[] votes = new int[size];
    // Đi theo thứ tự trong kho thì một nhãn dễ chạy dọc theo các đỉnh liền nhau.
    int[] order = algorithmRun.shuffled(size);
    boolean changed = true;
    int step = 0;
    while (changed && step < algorithmRun.maxStep()) {
        changed = false;
        for (int at = 0; at < size; at++) {
            if (at % 4096 == 0) {
                algorithmRun.alive();
            }
            int v = order[at];
            int best = label[v];
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                if (adjacencyArray.to()[i] != v) {
                    votes[label[adjacencyArray.to()[i]]]++;
                }
            }
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                int other = label[adjacencyArray.to()[i]];
                if (votes[other] > votes[best]
                        || votes[other] == votes[best] && best != label[v] && lot(other, v) < lot(best, v)) {
                    best = other;
                }
            }
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                votes[label[adjacencyArray.to()[i]]] = 0;
            }
            changed |= best != label[v];
            label[v] = best;
        }
        algorithmRun.progress(++step, algorithmRun.maxStep());
    }
    return AlgorithmOutcome.groups(inMemoryGraph, label).with("steps", step).with("converged", !changed);
}
```

- **Dòng 31.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 32.** [`InMemoryGraph.both`](may-toan-do-thi.md#inmemorygraphboth): Hàng xóm ở cả hai chiều.
- **Dòng 37.** [`AlgorithmRun.shuffled`](may-toan-do-thi.md#algorithmrunshuffled): Các số từ 0 tới `size - 1` theo thứ tự lộn xộn, nhưng lần nào cũng lộn xộn như nhau.
- **Dòng 40.** [`AlgorithmRun.maxStep`](may-toan-do-thi.md#algorithmrunmaxstep): Số vòng lặp tối đa.
- **Dòng 44.** [`AlgorithmRun.alive`](may-toan-do-thi.md#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 50.** `votes[label[adjacencyArray.to()[i]]]++;`: Đếm phiếu của hàng xóm bằng một mảng dùng chung, xong thì xóa đúng những ô đã dùng. Xóa cả mảng thì chậm hơn nhiều.
- **Dòng 56.** [`LabelPropagation.lot`](#labelpropagationlot): Thăm của một nhãn khi đỉnh này phải chọn giữa vài nhãn phổ biến ngang nhau; nhỏ nhất thì thắng.
- **Dòng 66.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 68.** [`AlgorithmOutcome.groups`](may-toan-do-thi.md#algorithmoutcomegroups): Mỗi đỉnh thuộc một nhóm.

### `LabelPropagation.Speak`

```java 71
private enum Speak {
    MAX,
    RANDOM
}
```

### `LabelPropagation.many`

Mỗi đỉnh có thể thuộc vài nhóm. Mỗi vòng, từng hàng xóm nói ra một nhãn mà nó nhớ, đỉnh nhớ thêm nhãn nghe được nhiều nhất. Cuối cùng giữ lại `slpa.k` nhãn nhớ nhiều nhất.

*Ai gọi: [`LabelPropagation.algorithms`](#labelpropagationalgorithms).*

```java 80
private static AlgorithmOutcome many(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int most = (int) algorithmRun.algorithmParameters.whole("slpa.k", 10, 1, 1000);
    Speak speak = algorithmRun.algorithmParameters.choice("slpa.select_method", Speak.MAX);
    AdjacencyArray adjacencyArray = inMemoryGraph.both();
    int size = inMemoryGraph.size();
    int steps = algorithmRun.maxStep();
    algorithmRun.reserve(4L * size * steps);
    int[][] memory = new int[steps + 1][];
    memory[0] = IntStream.range(0, size).toArray();
    int[] said = memory[0].clone();
    for (int step = 1; step <= steps; step++) {
        int now = step;
        int[] heard = memory[step] = new int[size];
        algorithmRun.each(size, v -> {
            int[] labels = new int[adjacencyArray.degree(v)];
            int count = 0;
            SplittableRandom random = speak == Speak.RANDOM ? new SplittableRandom((long) now * size + v) : null;
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                int other = adjacencyArray.to()[i];
                if (other != v) {
                    labels[count++] = random == null ? said[other] : memory[random.nextInt(now)][other];
                }
            }
            heard[v] = count == 0 ? v : ranked(labels, count, v).getFirst();
        });
        if (speak == Speak.MAX) {
            algorithmRun.each(
                    size, v -> said[v] = remembered(memory, now, v).getFirst());
        }
        algorithmRun.progress(step, steps);
    }
    List<Row> rows = new ArrayList<>(size);
    for (int v = 0; v < size; v++) {
        List<Integer> labels = remembered(memory, steps, v);
        rows.add(new Row(
                inMemoryGraph.id(v),
                labels.stream().limit(most).map(inMemoryGraph::id).toList()));
    }
    return AlgorithmOutcome.rows(true, rows);
}
```

- **Dòng 87.** [`AlgorithmRun.reserve`](may-toan-do-thi.md#algorithmrunreserve): Giữ thêm chừng này byte cho tới hết việc, báo lỗi nếu không đủ.
- **Dòng 94.** [`AlgorithmRun.each`](may-toan-do-thi.md#algorithmruneach): Làm `work` cho mọi số từ 0 tới `size - 1`, chia cho các luồng.
- **Dòng 104.** `getFirst` của `List`: phần tử đầu. [`LabelPropagation.ranked`](#labelpropagationranked): Các nhãn khác nhau trong `count` ô đầu, nhiều đứng trước.
- **Dòng 117.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.

### `LabelPropagation.lot`

Thăm của một nhãn khi đỉnh này phải chọn giữa vài nhãn phổ biến ngang nhau; nhỏ nhất thì thắng. Hai nhãn không bao giờ có thăm bằng nhau, và lần nào chạy cũng vậy. Nếu luôn chọn nhãn nhỏ nhất thì nhãn đó sẽ tràn ra cả đồ thị.

Bốc thăm có tính toán. Nhân với số lẻ lớn rồi trộn bit là cách làm một con số "trông như ngẫu nhiên" mà lần nào cũng ra như nhau.

*Ai gọi: [`LabelPropagation.one`](#labelpropagationone), [`LabelPropagation.ranked`](#labelpropagationranked). Kiểm thử gọi thẳng: `GlobalAlgorithmsTest`.*

```java 127
public static long lot(int label, int vertex) {
    int mixed = (label * 0x9E3779B9 ^ vertex) * 0x85EBCA6B;
    return (long) (mixed ^ mixed >>> 15) << 32 | label;
}
```

- **Dòng 129.** `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

### `LabelPropagation.remembered`

*Ai gọi: [`LabelPropagation.many`](#labelpropagationmany).*

```java 132
private static List<Integer> remembered(int[][] memory, int last, int vertex) {
    return ranked(
            IntStream.rangeClosed(0, last).map(step -> memory[step][vertex]).toArray(), last + 1, vertex);
}
```

### `LabelPropagation.ranked`

Các nhãn khác nhau trong `count` ô đầu, nhiều đứng trước.

*Ai gọi: [`LabelPropagation.many`](#labelpropagationmany), [`LabelPropagation.remembered`](#labelpropagationremembered).*

```java 138
private static List<Integer> ranked(int[] labels, int count, int vertex) {
    Map<Integer, Integer> votes = new HashMap<>();
    for (int i = 0; i < count; i++) {
        votes.merge(labels[i], 1, Integer::sum);
    }
    return votes.keySet().stream()
            .sorted(Comparator.<Integer>comparingInt(label -> -votes.get(label))
                    .thenComparingLong(label -> lot(label, vertex)))
            .toList();
}
```

- **Dòng 141.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.
- **Dòng 144.** `sorted` của `Stream`: sắp thứ tự.
- **Dòng 145.** `thenComparingLong` của `Comparator`: bằng nhau thì so tiếp số này.

## `Louvain.java`

*Bean, 251 dòng, `algorithm/olap/community/Louvain.java`.*

Chia nhóm sao cho cạnh nằm trong nhóm nhiều hơn hẳn mức ngẫu nhiên (modularity). Mỗi lượt gồm hai việc: chuyển từng đỉnh sang nhóm có lợi nhất, rồi gộp mỗi nhóm thành một đỉnh và làm lại trên đồ thị nhỏ hơn đó. Không xét chiều cạnh.

Louvain đã gộp thì không tách ra được nữa, nên có thể để lại nhóm mà các đỉnh trong đó không còn nối với nhau. Leiden thêm một việc ở giữa: xem lại từng nhóm và chỉ gộp những phần gắn chặt với nhau, để lượt sau còn chuyển được từng phần sang nhóm khác.

Tìm **cộng đồng**: nhóm mà bên trong quen nhau nhiều, ra ngoài quen ít.

```text
Lượt 1: mỗi người một nhóm → từng người chuyển sang nhóm có lợi nhất → còn 40 nhóm
Lượt 2: coi mỗi nhóm là một người → làm lại → còn 8 nhóm
Lượt 3: không ai muốn chuyển nữa → dừng
```

Thước đo tên là *modularity*: số cạnh nằm trong nhóm nhiều hơn bao nhiêu so với nối bừa.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `IntStream` (dòng số nguyên).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`BreadthFirstSearch`](may-toan-do-thi.md#breadthfirstsearchjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava), [`UnionFind`](may-toan-do-thi.md#unionfindjava).

### Khai báo

```java 25
@Component
class Louvain implements GlobalAlgorithm.Group {
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `GlobalAlgorithm.Group`.

### `Louvain.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 27
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of(
            "louvain",
            algorithmRun -> run(algorithmRun, "louvain", false),
            "leiden",
            algorithmRun -> run(algorithmRun, "leiden", true));
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Louvain.Level`

Đồ thị của một lượt.

- `links`: cạnh giữa hai đỉnh khác nhau, có ở cả hai đầu
- `inside`: hai lần tổng trọng số các cạnh nằm trong từng đỉnh đã gộp

```java 42
private record Level(AdjacencyArray links, double[] inside) {
```

- **Dòng 42.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Louvain.Level.strength`

Tổng trọng số cạnh chạm vào đỉnh.

*Ai gọi: [`Louvain.run`](#louvainrun), [`Louvain.move`](#louvainmove), [`Louvain.refine`](#louvainrefine).*

```java 44
double[] strength() {
    double[] strength = inside.clone();
    for (int v = 0; v < strength.length; v++) {
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            strength[v] += links.weight()[i];
        }
    }
    return strength;
}
```

### `Louvain.run`

- `refined`: làm theo Leiden

*Ai gọi: [`Louvain.algorithms`](#louvainalgorithms).*

```java 56
private static AlgorithmOutcome run(AlgorithmRun algorithmRun, String name, boolean refined) {
    String property = algorithmRun.algorithmParameters.text(name + ".edge_weight_property");
    double resolution = algorithmRun.algorithmParameters.real(name + ".resolution", 1, 1000);
    double threshold = algorithmRun.algorithmParameters.real(name + ".threshold", 0.0000001, 1);
    int passes = (int) algorithmRun.algorithmParameters.whole(name + ".step", 10, 1, 10_000);
    InMemoryGraph inMemoryGraph = algorithmRun.load(property);
    Level whole = first(inMemoryGraph, property);
    Level level = whole;
    int[] groups = IntStream.range(0, inMemoryGraph.size()).toArray();
    double total = Arrays.stream(level.strength()).sum();
    int step = 0;
    // Nhóm của từng đỉnh ở lượt này. Louvain gộp hết cả nhóm nên lượt nào cũng bắt đầu bằng mỗi đỉnh một nhóm.
    int[] now = groups.clone();
    while (total > 0 && step < algorithmRun.maxStep()) {
        now = move(algorithmRun, level, now, resolution, threshold, passes, total);
        int count = number(now);
        algorithmRun.progress(++step, algorithmRun.maxStep());
        if (count == now.length) {
            break;
        }
        int[] merged = refined ? refine(level, now, count, resolution, total) : now;
        int parts = refined ? number(merged) : count;
        if (parts == now.length) {
            break;
        }
        for (int v = 0; v < groups.length; v++) {
            groups[v] = merged[groups[v]];
        }
        level = merge(level, merged, parts);
        int[] next = new int[parts];
        for (int v = 0; v < merged.length; v++) {
            next[merged[v]] = refined ? now[v] : merged[v];
        }
        now = next;
    }
    if (refined) {
        for (int v = 0; v < groups.length; v++) {
            groups[v] = now[groups[v]];
        }
        // Hết số lượt cho phép mà còn nhóm rời rạc thì tách ra. Tách những phần không nối với nhau thì chỉ tốt lên.
        groups = UnionFind.connected(algorithmRun, inMemoryGraph.out, groups);
        level = merge(whole, groups, number(groups));
    }
    double[] strength = level.strength();
    double quality = 0;
    for (int v = 0; total > 0 && v < strength.length; v++) {
        quality += level.inside[v] / total - resolution * (strength[v] / total) * (strength[v] / total);
    }
    return AlgorithmOutcome.groups(inMemoryGraph, groups)
            .with("modularity", quality)
            .with("steps", step);
}
```

- **Dòng 57.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 58.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 61.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 62.** [`Louvain.first`](#louvainfirst): Cạnh không ghi trọng số thì tính là 1.
- **Dòng 65.** [`Louvain.Level.strength`](#louvainlevelstrength): Tổng trọng số cạnh chạm vào đỉnh.
- **Dòng 69.** [`AlgorithmRun.maxStep`](may-toan-do-thi.md#algorithmrunmaxstep): Số vòng lặp tối đa.
- **Dòng 70.** [`Louvain.move`](#louvainmove): Chuyển từng đỉnh sang nhóm có lợi nhất cho tới khi không đáng chuyển nữa.
- **Dòng 71.** [`Louvain.number`](#louvainnumber): Đánh số lại các nhóm từ 0, theo thứ tự đỉnh đầu tiên của nhóm.
- **Dòng 72.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.
- **Dòng 73.** `if (count == now.length) {`: Không nhập được nhóm nào nữa.
- **Dòng 76.** [`Louvain.refine`](#louvainrefine): Bắt đầu lại với mỗi đỉnh một phần, rồi chỉ gộp trong phạm vi nhóm `group`, và chỉ gộp những phần gắn đủ chặt với cả nhóm.
- **Dòng 82.** `groups[v] = merged[groups[v]];`: Ghi lại xem đỉnh **gốc** đang thuộc nhóm nào, qua từng lượt gộp.
- **Dòng 84.** [`Louvain.merge`](#louvainmerge): Mỗi nhóm thành một đỉnh; các cạnh giữa hai nhóm gộp thành một.
- **Dòng 96.** [`UnionFind.connected`](may-toan-do-thi.md#unionfindconnected): Nhóm của từng đỉnh, không xét chiều cạnh.
- **Dòng 104.** [`AlgorithmOutcome.groups`](may-toan-do-thi.md#algorithmoutcomegroups): Mỗi đỉnh thuộc một nhóm.

### `Louvain.first`

Cạnh không ghi trọng số thì tính là 1.

*Ai gọi: [`Louvain.run`](#louvainrun).*

```java 110
private static Level first(InMemoryGraph inMemoryGraph, String property) {
    AdjacencyArray both = inMemoryGraph.both();
    double[] inside = new double[both.size()];
    double[] weight = both.weight() == null ? new double[both.to().length] : both.weight();
    for (int v = 0; v < both.size(); v++) {
        for (int i = both.start()[v]; i < both.start()[v + 1]; i++) {
            if (property == null || Double.isNaN(weight[i])) {
                weight[i] = 1;
            }
            check(
                    weight[i] >= 0,
                    "Đỉnh '%s' có cạnh mang '%s' âm nên không chia nhóm được",
                    inMemoryGraph.id(v),
                    property);
            if (both.to()[i] != v) {
                continue;
            }
            // Cạnh nối đỉnh với chính nó có mặt ở cả hai chiều nên đã được cộng hai lần.
            inside[v] += weight[i];
            weight[i] = 0;
        }
    }
    return new Level(new AdjacencyArray(both.start(), both.to(), weight), inside);
}
```

- **Dòng 111.** [`InMemoryGraph.both`](may-toan-do-thi.md#inmemorygraphboth): Hàng xóm ở cả hai chiều.
- **Dòng 116.** `if (property == null || Double.isNaN(weight[i])) {`: Không có trọng số thì mỗi cạnh nặng 1.
- **Dòng 119.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `Louvain.move`

Chuyển từng đỉnh sang nhóm có lợi nhất cho tới khi không đáng chuyển nữa. Trả về nhóm của từng đỉnh.

- `first`: nhóm lúc bắt đầu

*Ai gọi: [`Louvain.run`](#louvainrun).*

```java 140
private static int[] move(
        AlgorithmRun algorithmRun,
        Level level,
        int[] first,
        double resolution,
        double threshold,
        int passes,
        double total) {
    AdjacencyArray adjacencyArray = level.links;
    int size = adjacencyArray.size();
    double[] strength = level.strength();
    int[] group = first.clone();
    double[] all = new double[size];
    for (int v = 0; v < size; v++) {
        all[group[v]] += strength[v];
    }
    double[] shared = new double[size];
    double gained = Double.MAX_VALUE;
    for (int pass = 0; pass < passes && gained > threshold; pass++) {
        gained = 0;
        for (int v = 0; v < size; v++) {
            if (v % 4096 == 0) {
                algorithmRun.alive();
            }
            int old = group[v];
            all[old] -= strength[v];
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                shared[group[adjacencyArray.to()[i]]] += adjacencyArray.weight()[i];
            }
            double lose = resolution * strength[v] / total;
            double stay = shared[old] - lose * all[old];
            double most = stay;
            int best = old;
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                int other = group[adjacencyArray.to()[i]];
                double gain = shared[other] - lose * all[other];
                if (gain > most || gain == most && best != old && other < best) {
                    most = gain;
                    best = other;
                }
            }
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                shared[group[adjacencyArray.to()[i]]] = 0;
            }
            all[best] += strength[v];
            group[v] = best;
            gained += 2 * (most - stay) / total;
        }
    }
    return group;
}
```

- **Dòng 153.** `for (int v = 0; v < size; v++) {`: Cộng dồn độ mạnh của từng đỉnh vào nhóm của nó.
- **Dòng 162.** [`AlgorithmRun.alive`](may-toan-do-thi.md#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 169.** `double lose = resolution * strength[v] / total;`: Phần "nối bừa cũng có". `resolution` lớn thì phạt nhóm to, ra nhiều nhóm nhỏ.
- **Dòng 176.** `gain == most && best != old && other < best`: Ngang nhau thì chọn số nhỏ, để kết quả cố định. Đang ở nhóm cũ thì không chuyển.
- **Dòng 177.** `most = gain;`: Bằng điểm thì chọn số nhỏ hơn, để chạy lại vẫn ra cùng kết quả.

### `Louvain.refine`

Bắt đầu lại với mỗi đỉnh một phần, rồi chỉ gộp trong phạm vi nhóm `group`, và chỉ gộp những phần gắn đủ chặt với cả nhóm. Vì vậy phần nào cũng liền một mảng. Trả về phần của từng đỉnh, lấy số của một đỉnh trong đó.

Bước mà Leiden thêm vào. Xem lại bên trong từng nhóm, chỉ gộp những phần thật sự dính nhau.
Đây là phần biến Louvain thành **Leiden**. Louvain có một lỗi đã được chứng minh: một nhóm có thể gồm hai mảnh **không nối với nhau**. Hàm này chia nhỏ mỗi nhóm rồi ghép lại từ các mảnh nối chặt.

| Mảng | Nghĩa |
|---|---|
| `whole[g]` | Tổng độ mạnh của nhóm `g` |
| `part[v]` | Đỉnh `v` đang ở phần nào; lúc đầu mỗi đỉnh một phần |
| `sum[p]` | Tổng độ mạnh của phần `p` |
| `tied[p]` | Phần `p` nối với các phần khác cùng nhóm mạnh tới đâu |
| `joined[v]` | Đỉnh hay phần này đã ghép với ai chưa |
| `shared[p]` | Đỉnh đang xét nối với phần `p` mạnh tới đâu |

*Ai gọi: [`Louvain.run`](#louvainrun).*

```java 196
private static int[] refine(Level level, int[] group, int count, double resolution, double total) {
    return new GroupRefiner(level.links, level.strength(), group, resolution, total).refine(count);
}
```

### `Louvain.number`

Đánh số lại các nhóm từ 0, theo thứ tự đỉnh đầu tiên của nhóm. Trả về số nhóm.

Sau nhiều lần ghép, số của các nhóm bị thủng lỗ: 3, 17, 90… Hàm này đánh lại thành 0, 1, 2.

*Ai gọi: [`Louvain.run`](#louvainrun).*

```java 201
private static int number(int[] group) {
    int[] number = BreadthFirstSearch.unvisited(group.length);
    int count = 0;
    for (int v = 0; v < group.length; v++) {
        if (number[group[v]] < 0) {
            number[group[v]] = count++;
        }
        group[v] = number[group[v]];
    }
    return count;
}
```

- **Dòng 202.** [`BreadthFirstSearch.unvisited`](may-toan-do-thi.md#breadthfirstsearchunvisited): Chưa tới đỉnh nào: mọi chỗ là -1.
- **Dòng 205.** `if (number[group[v]] < 0) {`: Gặp nhóm lần đầu thì phát cho nó số tiếp theo.
- **Dòng 210.** `return count;`: Có bao nhiêu nhóm.

### `Louvain.merge`

Mỗi nhóm thành một đỉnh; các cạnh giữa hai nhóm gộp thành một.

*Ai gọi: [`Louvain.run`](#louvainrun).*

```java 214
private static Level merge(Level level, int[] group, int count) {
    AdjacencyArray adjacencyArray = level.links;
    AdjacencyArray members = AdjacencyArray.of(
            count, group.length, group, IntStream.range(0, group.length).toArray(), null);
    double[] inside = new double[count];
    double[] sum = new double[count];
    boolean[] met = new boolean[count];
    int[] start = new int[count + 1];
    int[] to = new int[adjacencyArray.to().length];
    double[] weight = new double[adjacencyArray.to().length];
    int at = 0;
    for (int g = 0; g < count; g++) {
        for (int m = members.start()[g]; m < members.start()[g + 1]; m++) {
            int v = members.to()[m];
            inside[g] += level.inside[v];
            for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
                int other = group[adjacencyArray.to()[i]];
                if (other == g) {
                    inside[g] += adjacencyArray.weight()[i];
                    continue;
                }
                if (!met[other]) {
                    to[at++] = other;
                }
                met[other] = true;
                sum[other] += adjacencyArray.weight()[i];
            }
        }
        for (int i = start[g]; i < at; i++) {
            weight[i] = sum[to[i]];
            sum[to[i]] = 0;
            met[to[i]] = false;
        }
        start[g + 1] = at;
    }
    return new Level(new AdjacencyArray(start, Arrays.copyOf(to, at), Arrays.copyOf(weight, at)), inside);
}
```

- **Dòng 216.** [`AdjacencyArray.of`](may-toan-do-thi.md#adjacencyarrayof): Xếp `count` cạnh đi từ `from` tới `to` theo đỉnh xuất phát, giữ nguyên thứ tự trong mỗi đỉnh.
- **Dòng 235.** `if (!met[other]) {`: Mười cạnh giữa hai nhóm thành một cạnh nặng gấp mười.
- **Dòng 249.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

## `Triangles.java`

*Bean, 155 dòng, `algorithm/olap/community/Triangles.java`.*

Các đỉnh gắn với nhau chặt tới đâu. Không xét chiều cạnh; hai đỉnh nối nhau bằng nhiều cạnh chỉ tính là một.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `AtomicInteger` (số đếm nhiều luồng tăng an toàn), `AtomicLongArray` (mảng số nhiều luồng đổi an toàn).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `LongStream` (dòng số nguyên lớn).

**Dùng của dự án:** [`AdjacencyArray`](may-toan-do-thi.md#adjacencyarrayjava), [`AlgorithmOutcome`](may-toan-do-thi.md#algorithmoutcomejava), [`AlgorithmRun`](may-toan-do-thi.md#algorithmrunjava), [`GlobalAlgorithm`](may-toan-do-thi.md#globalalgorithmjava), [`InMemoryGraph`](may-toan-do-thi.md#inmemorygraphjava).

### Khai báo

```java 17
@Component
public class Triangles implements GlobalAlgorithm.Group {
```

- **Dòng 17.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 18.** `implements`: `GlobalAlgorithm.Group`.

### `Triangles.algorithms`

*Làm theo lời hứa của [`GlobalAlgorithm.Group.algorithms`](may-toan-do-thi.md#globalalgorithmgroup). Ai gọi: [`GlobalAlgorithms`](may-toan-do-thi.md#globalalgorithms-tạo).*

```java 19
@Override
public Map<String, GlobalAlgorithm> algorithms() {
    return Map.of(
            "triangle_count",
            Triangles::count,
            "clustering_coefficient",
            Triangles::clustering,
            "kcore",
            Triangles::core,
            "jaccard",
            Triangles::similar);
}
```

- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 23.** [`Triangles.count`](#trianglescount): Mỗi đỉnh nằm trong bao nhiêu tam giác.
- **Dòng 25.** [`Triangles.clustering`](#trianglesclustering): Trong các cặp hàng xóm của đỉnh, bao nhiêu phần cũng nối với nhau.
- **Dòng 27.** [`Triangles.core`](#trianglescore): Phần còn lại sau khi bỏ dần những đỉnh có ít hơn k hàng xóm.
- **Dòng 29.** [`Triangles.similar`](#trianglessimilar): Hàng xóm của từng đỉnh giống hàng xóm của một đỉnh cho trước tới đâu: phần chung chia cho phần gộp lại.

### `Triangles.count`

Mỗi đỉnh nằm trong bao nhiêu tam giác.

*Ai gọi: [`Triangles.algorithms`](#trianglesalgorithms).*

```java 33
private static AlgorithmOutcome count(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    long[] triangles = triangles(algorithmRun, inMemoryGraph.simple());
    return AlgorithmOutcome.counts(inMemoryGraph, triangles)
            .with("triangles", LongStream.of(triangles).sum() / 3);
}
```

- **Dòng 34.** [`AlgorithmRun.load`](may-toan-do-thi.md#algorithmrunload): Nạp đồ thị, bỏ những đỉnh và cạnh không thỏa `filter.vertex_expr`, `filter.edge_expr`.
- **Dòng 35.** [`Triangles.triangles`](#trianglestriangles): Mỗi cạnh chỉ xét theo hướng từ đỉnh ít hàng xóm sang đỉnh nhiều hàng xóm hơn, nên mỗi tam giác gặp đúng một lần, và đỉnh có rất nhiều hàng xóm không làm chậm việc này. [`InMemoryGraph.simple`](may-toan-do-thi.md#inmemorygraphsimple): Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó.
- **Dòng 36.** [`AlgorithmOutcome.counts`](may-toan-do-thi.md#algorithmoutcomecounts): Mỗi đỉnh một số nguyên, số âm là không có.
- **Dòng 37.** `sum` của `LongStream`: cộng tất cả.

### `Triangles.clustering`

Trong các cặp hàng xóm của đỉnh, bao nhiêu phần cũng nối với nhau.

*Ai gọi: [`Triangles.algorithms`](#trianglesalgorithms).*

```java 41
private static AlgorithmOutcome clustering(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    long[] triangles = triangles(algorithmRun, inMemoryGraph.simple());
    double[] scores = IntStream.range(0, inMemoryGraph.size())
            .mapToDouble(v -> {
                double degree = inMemoryGraph.simple().degree(v);
                return degree < 2 ? 0 : 2 * triangles[v] / (degree * (degree - 1));
            })
            .toArray();
    return AlgorithmOutcome.scores(inMemoryGraph, scores)
            .with("average", Arrays.stream(scores).average().orElse(0));
}
```

- **Dòng 47.** `2 * triangles[v] / (degree * (degree - 1))`: Có d bạn thì có d(d-1)/2 cặp bạn. Bao nhiêu phần trong số đó quen nhau.
- **Dòng 50.** [`AlgorithmOutcome.scores`](may-toan-do-thi.md#algorithmoutcomescores): Mỗi đỉnh một số, `Double.NaN` là không có.

### `Triangles.triangles`

Mỗi cạnh chỉ xét theo hướng từ đỉnh ít hàng xóm sang đỉnh nhiều hàng xóm hơn, nên mỗi tam giác gặp đúng một lần, và đỉnh có rất nhiều hàng xóm không làm chậm việc này.

Đếm tam giác: ba người quen nhau từng đôi một.

*Ai gọi: [`Triangles.count`](#trianglescount), [`Triangles.clustering`](#trianglesclustering), [`GraphSummary.run`](duong-di-va-cau-truc.md#graphsummaryrun).*

```java 58
public static long[] triangles(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray) {
    int size = adjacencyArray.size();
    int[] start = new int[size + 1];
    int[] to = new int[adjacencyArray.to().length / 2];
    int at = 0;
    for (int v = 0; v < size; v++) {
        for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
            int other = adjacencyArray.to()[i];
            if (adjacencyArray.degree(v) < adjacencyArray.degree(other)
                    || adjacencyArray.degree(v) == adjacencyArray.degree(other) && v < other) {
                to[at++] = other;
            }
        }
        start[v + 1] = at;
    }
    AtomicLongArray triangles = new AtomicLongArray(size);
    AtomicInteger done = new AtomicInteger();
    algorithmRun.each(size, v -> {
        for (int i = start[v]; i < start[v + 1]; i++) {
            int other = to[i];
            int a = start[v];
            int b = start[other];
            while (a < start[v + 1] && b < start[other + 1]) {
                if (to[a] == to[b]) {
                    triangles.incrementAndGet(v);
                    triangles.incrementAndGet(other);
                    triangles.incrementAndGet(to[a]);
                    a++;
                    b++;
                } else if (to[a] < to[b]) {
                    a++;
                } else {
                    b++;
                }
            }
        }
        int count = done.incrementAndGet();
        if (count % 1024 == 0) {
            algorithmRun.progress(count, size);
        }
    });
    return IntStream.range(0, size).mapToLong(triangles::get).toArray();
}
```

- **Dòng 75.** [`AlgorithmRun.each`](may-toan-do-thi.md#algorithmruneach): Làm `work` cho mọi số từ 0 tới `size - 1`, chia cho các luồng.
- **Dòng 81.** `if (to[a] == to[b]) {`: So hai danh sách đã xếp bằng hai ngón tay cùng chạy, không cần `Set`.
- **Dòng 96.** [`AlgorithmRun.progress`](may-toan-do-thi.md#algorithmrunprogress): Phần tính toán đã xong `done` trên `all` phần.

### `Triangles.core`

Phần còn lại sau khi bỏ dần những đỉnh có ít hơn k hàng xóm. Giá trị là số hàng xóm của đỉnh trong phần đó.

*Ai gọi: [`Triangles.algorithms`](#trianglesalgorithms).*

```java 103
private static AlgorithmOutcome core(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int least = (int) algorithmRun.algorithmParameters.whole("kcore.degree_k", 3, 1, Integer.MAX_VALUE);
    AdjacencyArray adjacencyArray = inMemoryGraph.simple();
    int size = inMemoryGraph.size();
    long[] degree =
            IntStream.range(0, size).mapToLong(adjacencyArray::degree).toArray();
    int[] removed = new int[size];
    int count = 0;
    for (int v = 0; v < size; v++) {
        if (degree[v] < least) {
            removed[count++] = v;
        }
    }
    for (int at = 0; at < count; at++) {
        if (at % 4096 == 0) {
            algorithmRun.alive();
        }
        int v = removed[at];
        for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
            if (degree[adjacencyArray.to()[i]]-- == least) {
                removed[count++] = adjacencyArray.to()[i];
            }
        }
    }
    for (int at = 0; at < count; at++) {
        degree[removed[at]] = -1;
    }
    return AlgorithmOutcome.counts(inMemoryGraph, degree).with("vertices", size - count);
}
```

- **Dòng 119.** [`AlgorithmRun.alive`](may-toan-do-thi.md#algorithmrunalive): Gọi đều đặn trong vòng lặp dài, để việc dừng được khi bị hủy.
- **Dòng 123.** `if (degree[adjacencyArray.to()[i]]-- == least) {`: Bỏ một người thì bạn của họ mất một bạn. Ai vừa tụt xuống dưới ngưỡng thì cũng bị bỏ. Như đổ domino.

### `Triangles.similar`

Hàng xóm của từng đỉnh giống hàng xóm của một đỉnh cho trước tới đâu: phần chung chia cho phần gộp lại.

*Ai gọi: [`Triangles.algorithms`](#trianglesalgorithms).*

```java 135
private static AlgorithmOutcome similar(AlgorithmRun algorithmRun) {
    InMemoryGraph inMemoryGraph = algorithmRun.load(null);
    int source = algorithmRun.vertex(inMemoryGraph, "jaccard.source");
    AdjacencyArray adjacencyArray = inMemoryGraph.simple();
    int[] common = new int[inMemoryGraph.size()];
    for (int i = adjacencyArray.start()[source]; i < adjacencyArray.start()[source + 1]; i++) {
        int middle = adjacencyArray.to()[i];
        for (int j = adjacencyArray.start()[middle]; j < adjacencyArray.start()[middle + 1]; j++) {
            common[adjacencyArray.to()[j]]++;
        }
    }
    return AlgorithmOutcome.scores(
            inMemoryGraph,
            IntStream.range(0, common.length)
                    .mapToDouble(v -> v == source || common[v] == 0
                            ? Double.NaN
                            : (double) common[v]
                                    / (adjacencyArray.degree(source) + adjacencyArray.degree(v) - common[v]))
                    .toArray());
}
```

- **Dòng 137.** [`AlgorithmRun.vertex`](may-toan-do-thi.md#algorithmrunvertex): Đỉnh ghi ở ô `field`.

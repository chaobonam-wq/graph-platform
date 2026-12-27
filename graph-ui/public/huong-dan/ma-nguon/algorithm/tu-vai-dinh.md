# Thuật toán đi từ vài đỉnh

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`CommonNeighbors.java`](#commonneighborsjava) | Bean | Hai đỉnh gần gũi đến đâu, xét theo những hàng xóm mà cả hai cùng có. |
| [`FusiformSearch.java`](#fusiformsearchjava) | Lớp | Một lần tìm những đỉnh có phần lớn hàng xóm trùng với các đỉnh cho trước. |
| [`Neighborhood.java`](#neighborhoodjava) | Bean | Vùng quanh một đỉnh, loang ra từng lớp (Breadth-First Search). |
| [`NeighborhoodSize.java`](#neighborhoodsizejava) | Bean | Chỉ đếm, không đưa ra danh sách, nên vùng rất lớn cũng đếm được. |
| [`PatternPaths.java`](#patternpathsjava) | Bean | Đường đi theo mẫu người dùng đặt ra: bước một theo loại cạnh này, bước hai theo loại cạnh kia. |
| [`PersonalizedRanking.java`](#personalizedrankingjava) | Bean | Gợi ý đỉnh liên quan: tưởng tượng một người đi ngẫu nhiên từ đỉnh xuất phát, đỉnh nào hay được ghé thì điểm cao. |
| [`RingsAndRays.java`](#ringsandraysjava) | Bean | Các hình đặc biệt quanh một đỉnh: vòng khép kín, đường tỏa ra tới tận cùng, chỗ hai đỉnh gặp nhau. |
| [`Similarity.java`](#similarityjava) | Bean | Tìm những đỉnh có phần lớn hàng xóm trùng với một đỉnh cho trước. |
| [`UnweightedPaths.java`](#unweightedpathsjava) | Bean | Đường đi giữa các đỉnh, tính theo số cạnh. |
| [`WeightedPaths.java`](#weightedpathsjava) | Bean | Đường đi có tổng trọng số nhỏ nhất, tìm bằng thuật toán Dijkstra. |

## `CommonNeighbors.java`

*Bean, 170 dòng, `algorithm/oltp/CommonNeighbors.java`.*

Hai đỉnh gần gũi đến đâu, xét theo những hàng xóm mà cả hai cùng có.

"Hai người này gần nhau tới đâu", xét theo bạn chung.

| Tên | Cách tính | Ví dụ: An có 4 bạn, Bình có 3 bạn, chung 2 |
|---|---|---|
| `sameNeighbors` | Liệt kê bạn chung | 2 người |
| `jaccardSimilarity` | chung / tổng số bạn khác nhau | 2 / 5 = 0,4 |
| `adamicadar` | mỗi bạn chung đóng góp 1 / ln(số bạn của họ) | Bạn chung ít người biết thì nặng hơn |
| `resourceallocation` | mỗi bạn chung đóng góp 1 / (số bạn của họ) | Như trên, phạt mạnh hơn |

Tên giữ theo HugeGraph, nên đuôi `_post` không có một nghĩa chung: `sameNeighbors_post` nhận nhiều đỉnh thay vì hai, còn `jaccardSimilarity_post` hỏi câu khác hẳn, "ai giống người này nhất".

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `IntToDoubleFunction` (số nguyên vào, số thực ra).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 21
@Component
class CommonNeighbors implements LocalAlgorithm.Group {
    private static final int PAIRS = 1000;
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `implements`: `LocalAlgorithm.Group`.
- **Dòng 23.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `CommonNeighbors.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 25
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of(
            "sameNeighbors",
            (graphWalker, algorithmParameters) ->
                    same(graphWalker, algorithmParameters, algorithmParameters.pair("vertex", "other")),
            "sameNeighbors_post",
            CommonNeighbors::sameOfMany,
            "sameneighborsbatch",
            CommonNeighbors::batch,
            "jaccardSimilarity",
            CommonNeighbors::jaccard,
            "jaccardSimilarity_post",
            CommonNeighbors::mostSimilar,
            "adamicadar",
            (graphWalker, algorithmParameters) ->
                    weigh(graphWalker, algorithmParameters, "adamic_adar", degree -> 1 / Math.log(degree)),
            "resourceallocation",
            (graphWalker, algorithmParameters) ->
                    weigh(graphWalker, algorithmParameters, "resource_allocation", degree -> 1.0 / degree));
}
```

- **Dòng 25.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 27.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 30.** [`CommonNeighbors.same`](#commonneighborssame): Những hàng xóm mà mọi đỉnh này cùng có. [`AlgorithmParameters.pair`](dich-vu.md#algorithmparameterspair): Hai đỉnh khác nhau.
- **Dòng 32.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 36.** [`CommonNeighbors.jaccard`](#commonneighborsjaccard): Hệ số Jaccard: số hàng xóm chung chia cho số hàng xóm của cả hai.
- **Dòng 38.** [`CommonNeighbors.mostSimilar`](#commonneighborsmostsimilar): Những đỉnh giống đỉnh này nhất theo hệ số Jaccard.
- **Dòng 41.** `degree -> 1 / Math.log(degree)`: Đưa công thức vào như một tham số, nên hai thuật toán chung một hàm. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `CommonNeighbors.same`

Những hàng xóm mà mọi đỉnh này cùng có.

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms), [`CommonNeighbors.sameOfMany`](#commonneighborssameofmany).*

```java 48
private static TraversalResult same(
        GraphWalker graphWalker, AlgorithmParameters algorithmParameters, List<Object> vertices) {
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    List<Object> common = common(graphWalker, vertices, traversalStep).stream()
            .limit(algorithmParameters.limit("limit"))
            .toList();
    return draw(new TraversalResult(), graphWalker, vertices, traversalStep, common)
            .with("found", common);
}
```

- **Dòng 51.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 52.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu. [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 53.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 54.** [`CommonNeighbors.draw`](#commonneighborsdraw): Các đỉnh này, những hàng xóm chung và những cạnh nối chúng.
- **Dòng 55.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `CommonNeighbors.sameOfMany`

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms).*

```java 58
private static TraversalResult sameOfMany(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> vertices = algorithmParameters.vertexList("vertex_list");
    check(vertices.size() > 1 && vertices.size() <= PAIRS, "Hãy nhập từ 2 đến %d đỉnh khác nhau", PAIRS);
    return same(graphWalker, algorithmParameters, vertices);
}
```

- **Dòng 59.** [`AlgorithmParameters.vertexList`](dich-vu.md#algorithmparametersvertexlist): ID của các đỉnh ghi trong ô này, bỏ những đỉnh trùng nhau.
- **Dòng 60.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `CommonNeighbors.batch`

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms).*

```java 64
private static TraversalResult batch(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<List<Object>> pairs = algorithmParameters.pairs("vertex_list");
    check(!pairs.isEmpty() && pairs.size() <= PAIRS, "Hãy nhập từ 1 đến %d cặp đỉnh", PAIRS);
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    long limit = algorithmParameters.limit("limit");
    TraversalResult result = new TraversalResult();
    List<List<Object>> found = new ArrayList<>();
    for (List<Object> pair : pairs) {
        List<Object> common = common(graphWalker, pair, traversalStep).stream()
                .limit(limit)
                .toList();
        draw(result, graphWalker, pair, traversalStep, common);
        found.add(common);
    }
    return result.with("found", found);
}
```

- **Dòng 65.** [`AlgorithmParameters.pairs`](dich-vu.md#algorithmparameterspairs): Các cặp đỉnh, mỗi cặp là một mảng hai ID.
- **Dòng 71.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `CommonNeighbors.jaccard`

Hệ số Jaccard: số hàng xóm chung chia cho số hàng xóm của cả hai.

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms).*

```java 82
private static TraversalResult jaccard(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> pair = algorithmParameters.pair("vertex", "other");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    return draw(new TraversalResult(), graphWalker, pair, traversalStep, common(graphWalker, pair, traversalStep))
            .with("jaccardsimilarity", jaccard(graphWalker, pair.getFirst(), pair.getLast(), traversalStep));
}
```

- **Dòng 86.** `getFirst` của `List`: phần tử đầu. `getLast` của `List`: phần tử cuối.

### `CommonNeighbors.mostSimilar`

Những đỉnh giống đỉnh này nhất theo hệ số Jaccard. Nếu `nearby` thì kể cả những đỉnh chỉ cách một hai bước mà không có hàng xóm chung nào; chúng được 0 điểm.

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms).*

```java 93
private static TraversalResult mostSimilar(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object vertex = algorithmParameters.vertex("vertex");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
    Map<Object, Double> scores = new HashMap<>();
    for (Object neighbor : graphWalker.neighbors(vertex, traversalStep, true)) {
        for (Object other : graphWalker.neighbors(neighbor, traversalStep, false)) {
            graphWalker.step();
            if (!other.equals(vertex)) {
                scores.computeIfAbsent(other, any -> jaccard(graphWalker, vertex, other, traversalStep));
            }
        }
    }
    if (algorithmParameters.flag("nearby", false)) {
        Neighborhood.spread(graphWalker, List.of(vertex), traversalStep, 2, true, Long.MAX_VALUE).stream()
                .skip(1)
                .forEach(layer -> layer.keySet().forEach(other -> scores.putIfAbsent(other, 0.0)));
    }
    Map<Object, Double> top = TraversalResult.top(scores, algorithmParameters.limit("top"));
    TraversalResult result = new TraversalResult().vertex(vertex);
    top.keySet()
            .forEach(other -> draw(
                    result,
                    graphWalker,
                    List.of(vertex, other),
                    traversalStep,
                    common(graphWalker, List.of(vertex, other), traversalStep)));
    return result.with("jaccardsimilarity", top);
}
```

- **Dòng 94.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 95.** [`AlgorithmParameters.at`](dich-vu.md#algorithmparametersat): Nhóm tham số nằm bên trong ô này.
- **Dòng 97.** [`GraphWalker.neighbors`](may-duyet.md#graphwalkerneighbors): Những đỉnh khác nằm cách đỉnh này đúng một bước.
- **Dòng 99.** `graphWalker.step();`: Một người có thể gặp qua nhiều bạn chung, chỉ chấm điểm một lần.
- **Dòng 101.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.
- **Dòng 106.** [`Neighborhood.spread`](#neighborhoodspread): Loang ra từng lớp. `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 107.** `skip` của `Stream`: bỏ qua từng ấy phần tử đầu.
- **Dòng 108.** `forEach` của `Stream`: làm một việc với từng phần tử. `forEach` của `Iterable`: làm một việc với từng phần tử. `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 110.** [`TraversalResult.top`](may-duyet.md#traversalresulttop): Những đỉnh có điểm cao nhất, cao đứng trước.

### `CommonNeighbors.weigh`

Cộng điểm của từng hàng xóm chung. Hàng xóm chung càng ít người biết thì càng đáng kể.

*Ai gọi: [`CommonNeighbors.algorithms`](#commonneighborsalgorithms).*

```java 123
private static TraversalResult weigh(
        GraphWalker graphWalker, AlgorithmParameters algorithmParameters, String name, IntToDoubleFunction weight) {
    List<Object> pair = algorithmParameters.pair("vertex", "other");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    Set<Object> common = common(graphWalker, pair, traversalStep);
    // Hàng xóm chung thì có ít nhất hai đỉnh nối tới, chỉ thấy ít hơn khi bị max_degree cắt bớt.
    double score = common.stream()
            .mapToDouble(vertex -> weight.applyAsDouble(Math.max(
                    2, graphWalker.neighbors(vertex, traversalStep, false).size())))
            .sum();
    return draw(new TraversalResult(), graphWalker, pair, traversalStep, common)
            .with(name, score);
}
```

- **Dòng 130.** `.mapToDouble(vertex -> weight.applyAsDouble(Math.max(`: `ln(1) = 0`, chia cho 0 ra vô cực. Đã là bạn chung thì ít nhất có hai người nối tới. `mapToDouble` của `Stream`: đổi từng phần tử thành số thực. `max` của `Math`: lấy số lớn hơn.

### `CommonNeighbors.common`

*Ai gọi: [`CommonNeighbors.same`](#commonneighborssame), [`CommonNeighbors.batch`](#commonneighborsbatch), [`CommonNeighbors.jaccard`](#commonneighborsjaccard), [`CommonNeighbors.mostSimilar`](#commonneighborsmostsimilar), [`CommonNeighbors.weigh`](#commonneighborsweigh), [`CommonNeighbors.jaccard`](#commonneighborsjaccard-2).*

```java 137
private static Set<Object> common(GraphWalker graphWalker, List<Object> vertices, TraversalStep traversalStep) {
    Set<Object> common = graphWalker.neighbors(vertices.getFirst(), traversalStep, true);
    vertices.stream()
            .skip(1)
            .forEach(vertex -> common.retainAll(graphWalker.neighbors(vertex, traversalStep, true)));
    return common;
}
```

- **Dòng 141.** `common.retainAll(`: Phép giao của hai tập: giữ lại những gì có ở cả hai.

### `CommonNeighbors.jaccard (2)`

*Ai gọi: [`CommonNeighbors.jaccard`](#commonneighborsjaccard), [`CommonNeighbors.mostSimilar`](#commonneighborsmostsimilar).*

```java 145
private static double jaccard(GraphWalker graphWalker, Object a, Object b, TraversalStep traversalStep) {
    int common = common(graphWalker, List.of(a, b), traversalStep).size();
    int all = graphWalker.neighbors(a, traversalStep, true).size()
            + graphWalker.neighbors(b, traversalStep, true).size()
            - common;
    return all == 0 ? 0 : (double) common / all;
}
```

- **Dòng 148.** `+ graphWalker.neighbors(b, traversalStep, true).size()`: Bạn chung bị đếm hai lần khi cộng hai bên, nên trừ đi một lần.
- **Dòng 150.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `CommonNeighbors.draw`

Các đỉnh này, những hàng xóm chung và những cạnh nối chúng.

*Ai gọi: [`CommonNeighbors.same`](#commonneighborssame), [`CommonNeighbors.batch`](#commonneighborsbatch), [`CommonNeighbors.jaccard`](#commonneighborsjaccard), [`CommonNeighbors.mostSimilar`](#commonneighborsmostsimilar), [`CommonNeighbors.weigh`](#commonneighborsweigh).*

```java 154
private static TraversalResult draw(
        TraversalResult result,
        GraphWalker graphWalker,
        List<Object> vertices,
        TraversalStep traversalStep,
        Collection<Object> common) {
    result.vertices(vertices).vertices(common);
    for (Object vertex : vertices) {
        for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
            if (common.contains(edge.other(vertex))) {
                result.edge(edge);
            }
        }
    }
    return result;
}
```

- **Dòng 162.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 163.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.

## `FusiformSearch.java`

*Lớp, 145 dòng, `algorithm/oltp/FusiformSearch.java`.*

Một lần tìm những đỉnh có phần lớn hàng xóm trùng với các đỉnh cho trước.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 19
final class FusiformSearch {
    private static final int SOURCES = 10_000;

    private final GraphWalker graphWalker;
    private final List<Vertex> sources;
    private final TraversalStep step;
    /** Đỉnh đang xét phải có từ chừng này hàng xóm. */
    private final long minNeighbors;
    /** Phần hàng xóm chung, từ 0 tới 1, từ mức này trở lên mới tính. */
    private final double alpha;
    /** Phải có từ chừng này đỉnh giống nó. */
    private final long minSimilars;
    /** Chỉ lấy chừng này đỉnh giống nhất. */
    private final long top;
    /** Các đỉnh tìm được phải có từ chừng này giá trị khác nhau ở thuộc tính {@code group}. */
    private final String group;

    private final long minGroups;
    /** Kèm theo những hàng xóm chung. */
    private final boolean withShared;

    private final long limit;

    private final TraversalResult result = new TraversalResult();
```

- **Dòng 22.** `graphWalker`: [`GraphWalker`](may-duyet.md#graphwalkerjava). Đi từng bước trong đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 23.** `sources`: danh sách có thứ tự.
- **Dòng 24.** `step`: [`TraversalStep`](may-duyet.md#traversalstepjava). Cách đi một bước: theo cạnh nào, tới đỉnh nào, mỗi đỉnh xem bao nhiêu cạnh.
- **Dòng 42.** `result`: [`TraversalResult`](may-duyet.md#traversalresultjava). Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm.

### `FusiformSearch (tạo)`

*Ai gọi: [`Similarity.fusiform`](#similarityfusiform).*

```java 44
FusiformSearch(GraphWalker graphWalker, AlgorithmParameters parameters) {
    this.graphWalker = graphWalker;
    this.sources = parameters.vertices("sources", SOURCES);
    this.step = TraversalStep.from(parameters);
    this.minNeighbors = parameters.whole("min_neighbors", 1, 1, Integer.MAX_VALUE);
    this.alpha = parameters.real("alpha", 1, 1);
    this.minSimilars = parameters.whole("min_similars", 1, 1, Integer.MAX_VALUE);
    long most = parameters.whole("top", 0, 0, Integer.MAX_VALUE);
    this.top = most == 0 ? Long.MAX_VALUE : most;
    this.group = parameters.text("group_property");
    this.minGroups = parameters.whole("min_groups", 0, 0, Integer.MAX_VALUE);
    check(group != null || minGroups == 0, "Chưa nhập 'group_property' nên không dùng được 'min_groups'");
    this.withShared = parameters.flag("with_intermediary", false);
    this.limit = parameters.limit("limit");
}
```

- **Dòng 45.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 46.** [`AlgorithmParameters.vertices`](dich-vu.md#algorithmparametersvertices): Các đỉnh được chọn bằng ID, hoặc bằng loại và thuộc tính.
- **Dòng 49.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 53.** [`AlgorithmParameters.text`](dich-vu.md#algorithmparameterstext): Chữ trong ô này, null nếu để trống.
- **Dòng 55.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 57.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.

### `FusiformSearch.run`

*Ai gọi: [`Similarity.fusiform`](#similarityfusiform).*

```java 60
TraversalResult run() {
    Map<Object, Object> found = new LinkedHashMap<>();
    for (Vertex source : sources) {
        if (found.size() == limit) {
            break;
        }
        Set<Object> neighbors = graphWalker.neighbors(source.id(), step, true);
        if (neighbors.size() >= minNeighbors) {
            Map<Object, List<Object>> shared = sharedNeighbors(source.id(), neighbors);
            Map<Object, Double> similars = mostSimilar(shared, neighbors.size());
            if (similars != null && hasEnoughGroups(source.id(), similars.keySet())) {
                found.put(source.id(), describe(source.id(), similars, shared));
            }
        }
    }
    return result.with("similars", found);
}
```

- **Dòng 66.** [`GraphWalker.neighbors`](may-duyet.md#graphwalkerneighbors): Những đỉnh khác nằm cách đỉnh này đúng một bước.
- **Dòng 68.** [`FusiformSearch.sharedNeighbors`](#fusiformsearchsharedneighbors): Đỉnh → những hàng xóm mà nó có chung với đỉnh đang xét.
- **Dòng 69.** [`FusiformSearch.mostSimilar`](#fusiformsearchmostsimilar): Các đỉnh giống nhất kèm điểm, null nếu có ít đỉnh giống hơn mức cần.
- **Dòng 75.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `FusiformSearch.sharedNeighbors`

Đỉnh → những hàng xóm mà nó có chung với đỉnh đang xét.

*Ai gọi: [`FusiformSearch.run`](#fusiformsearchrun).*

```java 79
private Map<Object, List<Object>> sharedNeighbors(Object source, Set<Object> neighbors) {
    Map<Object, List<Object>> shared = new LinkedHashMap<>();
    for (Object neighbor : neighbors) {
        for (Object other : graphWalker.neighbors(neighbor, step, false)) {
            graphWalker.step();
            if (!other.equals(source)) {
                shared.computeIfAbsent(other, any -> new ArrayList<>()).add(neighbor);
            }
        }
    }
    return shared;
}
```

- **Dòng 83.** [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.

### `FusiformSearch.mostSimilar`

Các đỉnh giống nhất kèm điểm, null nếu có ít đỉnh giống hơn mức cần.

*Ai gọi: [`FusiformSearch.run`](#fusiformsearchrun).*

```java 93
private Map<Object, Double> mostSimilar(Map<Object, List<Object>> shared, int neighbors) {
    Map<Object, Double> scores = new LinkedHashMap<>();
    shared.forEach((other, common) -> {
        double score = (double) common.size() / neighbors;
        if (score >= alpha) {
            scores.put(other, score);
        }
    });
    return scores.size() < minSimilars ? null : TraversalResult.top(scores, top);
}
```

- **Dòng 95.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 96.** `double score = (double) common.size() / neighbors;`: Chia cho số hàng xóm của **mình**, không phải của cả hai. Khác Jaccard ở chỗ đó: người kia có thêm nghìn hàng xóm khác cũng không bị trừ điểm.
- **Dòng 101.** [`TraversalResult.top`](may-duyet.md#traversalresulttop): Những đỉnh có điểm cao nhất, cao đứng trước.

### `FusiformSearch.hasEnoughGroups`

*Ai gọi: [`FusiformSearch.run`](#fusiformsearchrun).*

```java 104
private boolean hasEnoughGroups(Object source, Set<Object> similars) {
    if (group == null) {
        return true;
    }
    Set<Object> groups = new HashSet<>();
    groups.add(groupOf(source));
    similars.forEach(similar -> groups.add(groupOf(similar)));
    return groups.size() >= minGroups;
}
```

### `FusiformSearch.groupOf`

*Ai gọi: [`FusiformSearch.hasEnoughGroups`](#fusiformsearchhasenoughgroups).*

```java 114
private Object groupOf(Object vertex) {
    return graphWalker.vertex(vertex).properties().get(group);
}
```

### `FusiformSearch.describe`

*Ai gọi: [`FusiformSearch.run`](#fusiformsearchrun).*

```java 118
private List<Map<String, Object>> describe(
        Object source, Map<Object, Double> similars, Map<Object, List<Object>> shared) {
    List<Map<String, Object>> rows = new ArrayList<>();
    similars.forEach((other, score) -> {
        Map<String, Object> row = new LinkedHashMap<>(Map.of("id", other, "score", score));
        result.vertex(other);
        if (withShared) {
            row.put("intermediaries", shared.get(other));
            draw(List.of(source, other), shared.get(other));
        }
        rows.add(row);
    });
    result.vertex(source);
    return rows;
}
```

- **Dòng 126.** [`FusiformSearch.draw`](#fusiformsearchdraw): Thêm vào hình các cạnh nối hai đỉnh này với những hàng xóm chung.

### `FusiformSearch.draw`

Thêm vào hình các cạnh nối hai đỉnh này với những hàng xóm chung.

*Ai gọi: [`FusiformSearch.describe`](#fusiformsearchdescribe).*

```java 135
private void draw(List<Object> ends, List<Object> shared) {
    Set<Object> middle = new HashSet<>(shared);
    for (Object end : ends) {
        for (Edge edge : graphWalker.edges(end, step)) {
            if (middle.contains(edge.other(end))) {
                result.edge(edge);
            }
        }
    }
}
```

- **Dòng 138.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 139.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.

## `Neighborhood.java`

*Bean, 186 dòng, `algorithm/oltp/Neighborhood.java`.*

Vùng quanh một đỉnh, loang ra từng lớp (Breadth-First Search).

Loang từ một đỉnh như thả đá xuống nước. Tên: *Breadth-First Search* (BFS), thuật toán cơ bản nhất của đồ thị.

```text
lớp 0: An
lớp 1: Bình, Cúc            ← bạn của An
lớp 2: Dung, Em, Giang      ← bạn của bạn
```

`kout` lấy đúng lớp thứ k. `kneighbor` lấy mọi lớp tới k. `egonet` lấy cả vùng kèm mọi cạnh bên trong.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`TraversedPath`](may-duyet.md#traversedpathjava), [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 21
@Component
class Neighborhood implements LocalAlgorithm.Group {
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `implements`: `LocalAlgorithm.Group`.

### `Neighborhood.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 23
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of(
            "kout",
            (graphWalker, algorithmParameters) ->
                    kOut(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters)),
            "kout_post",
            (graphWalker, algorithmParameters) ->
                    kOut(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters.at("steps"))),
            "kneighbor",
            (graphWalker, algorithmParameters) ->
                    kNeighbor(graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters)),
            "kneighbor_post",
            (graphWalker, algorithmParameters) -> kNeighbor(
                    graphWalker, algorithmParameters, TraversalStep.from(algorithmParameters.at("steps"))),
            "egonet",
            Neighborhood::egonet);
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 28.** [`Neighborhood.kOut`](#neighborhoodkout): Những đỉnh cách đỉnh xuất phát đúng `max_depth` bước.
- **Dòng 31.** [`AlgorithmParameters.at`](dich-vu.md#algorithmparametersat): Nhóm tham số nằm bên trong ô này.
- **Dòng 34.** [`Neighborhood.kNeighbor`](#neighborhoodkneighbor): Mọi đỉnh cách đỉnh xuất phát không quá `max_depth` bước.
- **Dòng 39.** [`Neighborhood.egonet`](#neighborhoodegonet): Các đỉnh quanh một nhóm đỉnh, cùng mọi cạnh nối chúng với nhau.

### `Neighborhood.kOut`

Những đỉnh cách đỉnh xuất phát đúng `max_depth` bước. Nếu `nearest` thì tính theo đường ngắn nhất, còn không thì mọi cách đi hết chừng đó bước đều được, kể cả đi vòng lại, miễn không quay về đỉnh xuất phát.

*Ai gọi: [`Neighborhood.algorithms`](#neighborhoodalgorithms).*

```java 46
private static TraversalResult kOut(
        GraphWalker graphWalker, AlgorithmParameters algorithmParameters, TraversalStep traversalStep) {
    Object source = algorithmParameters.vertex("source");
    int depth = algorithmParameters.depth("max_depth");
    List<Map<Object, Edge>> layers = spread(
            graphWalker,
            List.of(source),
            traversalStep,
            depth,
            algorithmParameters.flag("nearest", true),
            Long.MAX_VALUE);
    TraversalResult result = new TraversalResult().vertex(source);
    if (layers.size() <= depth) {
        return result.with("found", List.of());
    }
    List<Object> found = layers.getLast().keySet().stream()
            .limit(algorithmParameters.limit("limit"))
            .toList();
    boolean paths = algorithmParameters.flag("with_path", false);
    for (Object vertex : found) {
        TraversedPath path = back(layers, vertex, depth);
        if (paths) {
            result.path(path);
        } else {
            result.edges(path.edges());
        }
    }
    return result.vertices(found).with("found", found);
}
```

- **Dòng 48.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 49.** [`AlgorithmParameters.depth`](dich-vu.md#algorithmparametersdepth): Số bước, 1 nếu bỏ trống.
- **Dòng 50.** [`Neighborhood.spread`](#neighborhoodspread): Loang ra từng lớp.
- **Dòng 58.** `if (layers.size() <= depth) {`: Loang hết đường trước khi đủ số bước.
- **Dòng 59.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.
- **Dòng 62.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 66.** [`Neighborhood.back`](#neighborhoodback): Lần ngược về xem đã đi đường nào để tới một đỉnh của lớp thứ `depth`.

### `Neighborhood.back`

Lần ngược về xem đã đi đường nào để tới một đỉnh của lớp thứ `depth`.

Mỗi lớp nhớ "tới đỉnh này bằng cạnh nào". Muốn biết cả đường thì đi ngược từ cuối về đầu.

*Ai gọi: [`Neighborhood.kOut`](#neighborhoodkout), [`Neighborhood.addPaths`](#neighborhoodaddpaths).*

```java 77
private static TraversedPath back(List<Map<Object, Edge>> layers, Object vertex, int depth) {
    List<Edge> edges = new ArrayList<>();
    Object at = vertex;
    for (int i = depth; i > 0; i--) {
        Edge edge = layers.get(i).get(at);
        edges.add(edge);
        at = edge.other(at);
    }
    return new TraversedPath(at, edges.reversed());
}
```

- **Dòng 83.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.
- **Dòng 85.** `reversed` của `List`: nhìn danh sách theo chiều ngược lại.

### `Neighborhood.kNeighbor`

Mọi đỉnh cách đỉnh xuất phát không quá `max_depth` bước.

*Ai gọi: [`Neighborhood.algorithms`](#neighborhoodalgorithms).*

```java 89
private static TraversalResult kNeighbor(
        GraphWalker graphWalker, AlgorithmParameters algorithmParameters, TraversalStep traversalStep) {
    Object source = algorithmParameters.vertex("source");
    List<Map<Object, Edge>> layers = spread(
            graphWalker,
            List.of(source),
            traversalStep,
            algorithmParameters.depth("max_depth"),
            true,
            algorithmParameters.limit("limit"));
    TraversalResult result = new TraversalResult().vertex(source);
    List<Object> found = new ArrayList<>();
    layers.stream()
            .skip(1)
            .forEach(layer -> layer.forEach((vertex, edge) -> {
                found.add(vertex);
                result.edge(edge);
            }));
    if (algorithmParameters.flag("with_path", false)) {
        addPaths(result, layers);
    }
    return result.vertices(found).with("found", found);
}
```

### `Neighborhood.addPaths`

*Ai gọi: [`Neighborhood.kNeighbor`](#neighborhoodkneighbor), [`Neighborhood.egonet`](#neighborhoodegonet).*

```java 113
private static void addPaths(TraversalResult result, List<Map<Object, Edge>> layers) {
    for (int i = 1; i < layers.size(); i++) {
        for (Object vertex : layers.get(i).keySet()) {
            result.path(back(layers, vertex, i));
        }
    }
}
```

### `Neighborhood.egonet`

Các đỉnh quanh một nhóm đỉnh, cùng mọi cạnh nối chúng với nhau.

*Ai gọi: [`Neighborhood.algorithms`](#neighborhoodalgorithms).*

```java 122
private static TraversalResult egonet(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> sources = algorithmParameters.vertexList("sources");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("steps"));
    List<Map<Object, Edge>> layers = spread(
            graphWalker,
            sources,
            traversalStep,
            algorithmParameters.depth("max_depth"),
            true,
            algorithmParameters.limit("limit"));
    Set<Object> found = new LinkedHashSet<>();
    layers.forEach(layer -> found.addAll(layer.keySet()));
    TraversalResult result = new TraversalResult().vertices(found).with("found", found);
    if (algorithmParameters.flag("with_path", false)) {
        addPaths(result, layers);
    }
    for (Object vertex : found) {
        for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
            if (found.contains(edge.other(vertex))) {
                result.edge(edge);
            }
        }
    }
    return result;
}
```

- **Dòng 123.** [`AlgorithmParameters.vertexList`](dich-vu.md#algorithmparametersvertexlist): ID của các đỉnh ghi trong ô này, bỏ những đỉnh trùng nhau.
- **Dòng 139.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 140.** `if (found.contains(edge.other(vertex))) {`: Chỉ lấy cạnh mà cả hai đầu đều nằm trong vùng.

### `Neighborhood.spread`

Loang ra từng lớp. Mỗi lớp cho biết từng đỉnh và cạnh đã đi để tới đó; lớp 0 là các đỉnh xuất phát.

- `nearest`: đỉnh đã gặp ở lớp trước thì không tính nữa; không thì chỉ các đỉnh xuất phát là không tính lại
- `limit`: dừng khi đã gặp chừng này đỉnh, không kể các đỉnh xuất phát

*Ai gọi: [`CommonNeighbors.mostSimilar`](#commonneighborsmostsimilar), [`Neighborhood.kOut`](#neighborhoodkout), [`Neighborhood.kNeighbor`](#neighborhoodkneighbor), [`Neighborhood.egonet`](#neighborhoodegonet).*

```java 154
static List<Map<Object, Edge>> spread(
        GraphWalker graphWalker,
        Collection<Object> sources,
        TraversalStep traversalStep,
        int depth,
        boolean nearest,
        long limit) {
    Map<Object, Edge> start = new LinkedHashMap<>();
    sources.forEach(source -> start.put(source, null));
    List<Map<Object, Edge>> layers = new ArrayList<>(List.of(start));
    Set<Object> seen = new HashSet<>(sources);
    long count = 0;
    while (layers.size() <= depth && !layers.getLast().isEmpty()) {
        Map<Object, Edge> next = new LinkedHashMap<>();
        for (Object vertex : layers.getLast().keySet()) {
            for (Edge edge : graphWalker.edges(vertex, traversalStep)) {
                graphWalker.step();
                Object other = edge.other(vertex);
                if (nearest ? !seen.add(other) : start.containsKey(other)) {
                    continue;
                }
                if (next.putIfAbsent(other, edge) != null || ++count < limit) {
                    continue;
                }
                layers.add(next);
                return layers;
            }
        }
        layers.add(next);
    }
    return layers;
}
```

- **Dòng 170.** [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.
- **Dòng 172.** `if (nearest ? !seen.add(other) : start.containsKey(other)) {`: `nearest`: gặp ở lớp trước rồi thì bỏ, nên mỗi đỉnh chỉ có một lớp. Không thì đỉnh có thể nằm ở nhiều lớp.
- **Dòng 173.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 179.** `return layers;`: Đủ số lượng thì dừng ngay giữa lớp.

## `NeighborhoodSize.java`

*Bean, 66 dòng, `algorithm/oltp/NeighborhoodSize.java`.*

Chỉ đếm, không đưa ra danh sách, nên vùng rất lớn cũng đếm được.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 18
@Component
class NeighborhoodSize implements LocalAlgorithm.Group {
    private static final int STEPS = 50;
```

- **Dòng 18.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 19.** `implements`: `LocalAlgorithm.Group`.

### `NeighborhoodSize.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 22
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of("count", NeighborhoodSize::count);
}
```

- **Dòng 22.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 24.** [`NeighborhoodSize.count`](#neighborhoodsizecount): Đi lần lượt từng bước rồi đếm số cạnh đi được ở bước cuối.

### `NeighborhoodSize.count`

Đi lần lượt từng bước rồi đếm số cạnh đi được ở bước cuối. Nếu `contains_traversed` thì đếm cả những bước trước và đỉnh xuất phát. Mỗi đỉnh chỉ đi tiếp một lần; `dedup_size` là số đỉnh được nhớ để tránh đi lại, 0 là không cần nhớ.

*Ai gọi: [`NeighborhoodSize.algorithms`](#neighborhoodsizealgorithms).*

```java 32
private static TraversalResult count(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    List<TraversalStep> steps = algorithmParameters.list("steps").stream()
            .map(TraversalStep::from)
            .toList();
    check(!steps.isEmpty() && steps.size() <= STEPS, "Cần từ 1 đến %d bước", STEPS);
    boolean all = algorithmParameters.flag("contains_traversed", false);
    long memory = algorithmParameters.whole("dedup_size", 1_000_000, -1, Long.MAX_VALUE);
    long count = new Counter(graphWalker, steps, all, memory == -1 ? Long.MAX_VALUE : memory, new HashSet<>())
            .from(source, 0);
    return new TraversalResult().vertex(source).with("count", all ? count + 1 : count);
}
```

- **Dòng 33.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 35.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 37.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 42.** `all ? count + 1 : count`: Cộng một là đỉnh xuất phát.

### `NeighborhoodSize.Counter`

- `known`: những đỉnh đã đi qua

```java 46
private record Counter(GraphWalker walker, List<TraversalStep> steps, boolean all, long memory, Set<Object> known) {
```

- **Dòng 46.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `NeighborhoodSize.Counter.from`

*Ai gọi: [`NeighborhoodSize.count`](#neighborhoodsizecount).*

```java 47
long from(Object vertex, int at) {
    if (known.contains(vertex)) {
        return 0;
    }
    if (known.size() < memory) {
        known.add(vertex);
    }
    List<Edge> edges = walker.edges(vertex, steps.get(at));
    if (at == steps.size() - 1) {
        return edges.size();
    }
    long count = all ? edges.size() : 0;
    for (Edge edge : edges) {
        walker.step();
        count += from(edge.other(vertex), at + 1);
    }
    return count;
}
```

- **Dòng 51.** `if (known.size() < memory) {`: Hết chỗ nhớ thì thôi nhớ, có thể đếm trùng. Người dùng tự chọn đánh đổi này bằng `dedup_size`.
- **Dòng 54.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 60.** [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.
- **Dòng 61.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.

## `PatternPaths.java`

*Bean, 225 dòng, `algorithm/oltp/PatternPaths.java`.*

Đường đi theo mẫu người dùng đặt ra: bước một theo loại cạnh này, bước hai theo loại cạnh kia.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `PriorityQueue` (hàng đợi luôn đưa ra phần tử nhỏ nhất trước), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`PathCollector`](may-duyet.md#pathcollectorjava), [`PathSearch`](may-duyet.md#pathsearchjava), [`PathSearch.Leg`](may-duyet.md#pathsearchjava), [`PathSearch.Rule`](may-duyet.md#pathsearchjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`TraversedPath`](may-duyet.md#traversedpathjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 30
@Component
class PatternPaths implements LocalAlgorithm.Group {
    private static final int ENDS = 100;
    private static final int STEPS = 50;
    /** Phải nhớ hết các đường rồi mới biết chúng gặp nhau ở đâu. */
    private static final int KEPT = 100_000;
```

- **Dòng 30.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 31.** `implements`: `LocalAlgorithm.Group`.

### `PatternPaths.Sort`

```java 37
enum Sort {
    NONE,
    INCR,
    DECR
}
```

- **Dòng 37.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `PatternPaths.Weighed`

- `order`: thứ tự tìm thấy, để hai đường nặng bằng nhau thì lần nào chạy cũng chọn như nhau

```java 44
private record Weighed(TraversedPath path, List<Double> weights, double total, long order) {}
```

- **Dòng 44.** `long order`: Hai đường nặng bằng nhau thì đường tìm thấy trước đứng trước.

### `PatternPaths.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 46
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of(
            "customizedpaths",
            PatternPaths::fromSources,
            "templatepaths",
            PatternPaths::toTargets,
            "customizedcrosspoints",
            PatternPaths::meetingPoints);
}
```

- **Dòng 46.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 50.** [`PatternPaths.fromSources`](#patternpathsfromsources): Từ mỗi đỉnh xuất phát, đi đúng từng bước một.
- **Dòng 52.** [`PatternPaths.toTargets`](#patternpathstotargets): Từ nhóm đỉnh này tới nhóm đỉnh kia, mỗi bước được lặp lại tối đa `max_times` lần.
- **Dòng 54.** [`PatternPaths.meetingPoints`](#patternpathsmeetingpoints): Những đỉnh mà đi từ đỉnh xuất phát nào, theo một trong các mẫu, cũng tới được.

### `PatternPaths.fromSources`

Từ mỗi đỉnh xuất phát, đi đúng từng bước một. Xếp được theo tổng trọng số, nên hai cạnh song song cho hai đường khác nhau: mỗi cạnh có thể nặng nhẹ khác nhau.

*Ai gọi: [`PatternPaths.algorithms`](#patternpathsalgorithms).*

```java 61
private static TraversalResult fromSources(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
    List<AlgorithmParameters> steps = steps(algorithmParameters);
    List<Leg> legs =
            steps.stream().map(step -> new Leg(TraversalStep.from(step), 1)).toList();
    Sort sort = algorithmParameters.choice("sort_by", Sort.NONE);
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    if (sort == Sort.NONE) {
        for (Vertex source : sources) {
            if (!pathCollector.full()) {
                findFrom(graphWalker, source, legs, pathCollector::add);
            }
        }
        return pathCollector.result();
    }
    long limit = Math.min(algorithmParameters.limit("limit"), graphWalker.results());
    BestPaths best = new BestPaths(sort, steps, limit);
    for (Vertex source : sources) {
        findFrom(graphWalker, source, legs, best::add);
    }
    List<Weighed> sorted = best.sorted();
    sorted.forEach(one -> pathCollector.add(one.path));
    return pathCollector
            .result()
            .with("weights", sorted.stream().map(Weighed::weights).toList());
}
```

- **Dòng 62.** [`AlgorithmParameters.vertices`](dich-vu.md#algorithmparametersvertices): Các đỉnh được chọn bằng ID, hoặc bằng loại và thuộc tính.
- **Dòng 67.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 71.** [`PathCollector.add`](may-duyet.md#pathcollectoradd): Trả về false khi đã đủ.
- **Dòng 76.** `min` của `Math`: lấy số nhỏ hơn. [`GraphWalker.results`](may-duyet.md#graphwalkerresults): Số kết quả tối đa được trả về.
- **Dòng 79.** [`PatternPaths.BestPaths.add`](#patternpathsbestpathsadd): Luôn trả về true: phải xem hết mọi đường mới biết đường nào nặng nhất.
- **Dòng 85.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `PatternPaths.findFrom`

*Ai gọi: [`PatternPaths.fromSources`](#patternpathsfromsources).*

```java 88
private static void findFrom(
        GraphWalker graphWalker, Vertex source, List<Leg> legs, Predicate<TraversedPath> found) {
    new PathSearch(graphWalker, source.id(), null, legs, Rule.SIMPLE)
            .eachEdge()
            .find(legs.size(), false, found);
}
```

- **Dòng 91.** `.eachEdge()`: Hai lần chuyển tiền giữa cùng hai người có số tiền khác nhau, nên là hai đường.
- **Dòng 92.** [`PathSearch.find`](may-duyet.md#pathsearchfind): Đưa từng đường cho `found`, dừng khi nó trả về false.

### `PatternPaths.BestPaths`

Giữ lại những đường nặng nhất hoặc nhẹ nhất trong lúc tìm.

```java 96
private static final class BestPaths {
    private final List<String> weightNames;
    private final List<Double> defaultWeights;
    private final long limit;
    private final Comparator<Weighed> order;
    /** Đường dở nhất nằm trên cùng, để bỏ ra khi thừa. */
    private final PriorityQueue<Weighed> kept;

    private long met;
```

- **Dòng 97.** `weightNames`: danh sách có thứ tự.
- **Dòng 100.** `order`: cách so sánh hai thứ để sắp thứ tự.

### `PatternPaths.BestPaths (tạo)`

*Ai gọi: [`PatternPaths.fromSources`](#patternpathsfromsources).*

```java 106
BestPaths(Sort sort, List<AlgorithmParameters> steps, long limit) {
    Comparator<Weighed> lightest = Comparator.comparingDouble(Weighed::total);
    this.order = (sort == Sort.INCR ? lightest : lightest.reversed()).thenComparingLong(Weighed::order);
    this.kept = new PriorityQueue<>(order.reversed());
    this.weightNames = new ArrayList<>();
    this.defaultWeights = new ArrayList<>();
    for (AlgorithmParameters step : steps) {
        weightNames.add(step.numberProperty("weight_by"));
        defaultWeights.add(step.weight("default_weight", 1));
    }
    this.limit = limit;
}
```

- **Dòng 107.** `comparingDouble` của `Comparator`: sắp theo một số thực của phần tử.
- **Dòng 108.** `thenComparingLong` của `Comparator`: bằng nhau thì so tiếp số này. `reversed` của `Comparator`: đảo chiều sắp.
- **Dòng 113.** [`AlgorithmParameters.numberProperty`](dich-vu.md#algorithmparametersnumberproperty): Tên một thuộc tính kiểu số, null nếu để trống.
- **Dòng 114.** [`AlgorithmParameters.weight`](dich-vu.md#algorithmparametersweight): Trọng số của một cạnh, từ 0 trở lên.

### `PatternPaths.BestPaths.add`

Luôn trả về true: phải xem hết mọi đường mới biết đường nào nặng nhất.

*Ai gọi: [`PatternPaths.fromSources`](#patternpathsfromsources).*

```java 120
boolean add(TraversedPath path) {
    List<Double> weights = new ArrayList<>();
    double total = 0;
    for (int i = 0; i < path.edges().size(); i++) {
        double weight = weightOf(path.edges().get(i), i);
        weights.add(weight);
        total += weight;
    }
    kept.add(new Weighed(path, weights, total, met++));
    if (kept.size() > limit) {
        kept.poll();
    }
    return true;
}
```

- **Dòng 130.** `poll` của `PriorityQueue`: lấy ra phần tử nhỏ nhất.

### `PatternPaths.BestPaths.weightOf`

*Ai gọi: [`PatternPaths.BestPaths.add`](#patternpathsbestpathsadd).*

```java 135
private double weightOf(Edge edge, int step) {
    String name = weightNames.get(step);
    Object value = name == null ? null : edge.properties().get(name);
    return value instanceof Number number ? number.doubleValue() : defaultWeights.get(step);
}
```

- **Dòng 138.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `PatternPaths.BestPaths.sorted`

*Ai gọi: [`PatternPaths.fromSources`](#patternpathsfromsources).*

```java 141
List<Weighed> sorted() {
    return kept.stream().sorted(order).toList();
}
```

- **Dòng 142.** `sorted` của `Stream`: sắp thứ tự.

### `PatternPaths.toTargets`

Từ nhóm đỉnh này tới nhóm đỉnh kia, mỗi bước được lặp lại tối đa `max_times` lần. Nếu `with_ring` thì đường được đi vòng, qua lại một đỉnh hay một cạnh nhiều lần.

*Ai gọi: [`PatternPaths.algorithms`](#patternpathsalgorithms).*

```java 150
private static TraversalResult toTargets(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
    Set<Object> targets = new LinkedHashSet<>(algorithmParameters.vertices("targets", ENDS).stream()
            .map(Vertex::id)
            .toList());
    List<Leg> legs = steps(algorithmParameters).stream()
            .map(step -> new Leg(TraversalStep.from(step), step.depth("max_times")))
            .toList();
    Rule rule = algorithmParameters.flag("with_ring", false) ? Rule.LOOSE : Rule.SIMPLE;
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    for (Vertex source : sources) {
        Set<Object> ends = new LinkedHashSet<>(targets);
        if (rule == Rule.SIMPLE) {
            ends.remove(source.id());
        }
        if (!pathCollector.full()) {
            new PathSearch(graphWalker, source.id(), ends, legs, rule)
                    .find(Integer.MAX_VALUE, false, pathCollector::add);
        }
    }
    return pathCollector.result();
}
```

- **Dòng 156.** [`AlgorithmParameters.depth`](dich-vu.md#algorithmparametersdepth): Số bước, 1 nếu bỏ trống.
- **Dòng 162.** `if (rule == Rule.SIMPLE) {`: Không cho đi vòng thì không thể kết thúc ở chỗ bắt đầu.

### `PatternPaths.meetingPoints`

Những đỉnh mà đi từ đỉnh xuất phát nào, theo một trong các mẫu, cũng tới được.

*Ai gọi: [`PatternPaths.algorithms`](#patternpathsalgorithms).*

```java 174
private static TraversalResult meetingPoints(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Vertex> sources = algorithmParameters.vertices("sources", ENDS);
    List<AlgorithmParameters> patterns = algorithmParameters.list("path_patterns");
    check(!patterns.isEmpty(), "Chưa có mẫu đường đi nào ở 'path_patterns'");
    List<List<Leg>> routes = patterns.stream()
            .map(pattern -> steps(pattern).stream()
                    .map(step -> new Leg(TraversalStep.from(step), 1))
                    .toList())
            .toList();
    List<TraversedPath> paths = new ArrayList<>();
    Set<Object> common = null;
    for (Vertex source : sources) {
        Set<Object> reached = new LinkedHashSet<>();
        for (List<Leg> legs : routes) {
            new PathSearch(graphWalker, source.id(), null, legs, Rule.SIMPLE).find(legs.size(), false, path -> {
                check(paths.size() < KEPT, "Có hơn %d đường đi. Hãy thêm điều kiện cho từng bước", KEPT);
                paths.add(path);
                reached.add(path.end());
                return true;
            });
        }
        if (common == null) {
            common = reached;
        } else {
            common.retainAll(reached);
        }
    }
    List<Object> points =
            common.stream().limit(algorithmParameters.limit("limit")).toList();
    Set<Object> wanted = new HashSet<>(points);
    Map<Object, List<Object>> byPoint = new LinkedHashMap<>();
    points.forEach(point -> byPoint.put(point, new ArrayList<>()));
    TraversalResult result = new TraversalResult();
    for (TraversedPath path : paths) {
        if (!wanted.contains(path.end())) {
            continue;
        }
        result.vertex(path.start()).edges(path.edges());
        List<Object> shown = byPoint.get(path.end());
        if (shown.size() < graphWalker.results()) {
            shown.add(path.vertices());
        }
    }
    return result.vertices(points).with("crosspoints", points).with("paths_by_crosspoint", byPoint);
}
```

- **Dòng 177.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 197.** `} else {`: Mỗi đỉnh xuất phát cho một tập nơi tới được. Giao các tập đó lại là chỗ gặp chung.
- **Dòng 214.** [`TraversedPath.vertices`](may-duyet.md#traversedpathvertices): Mọi đỉnh trên đường, theo thứ tự đi qua.

### `PatternPaths.steps`

*Ai gọi: [`PatternPaths.fromSources`](#patternpathsfromsources), [`PatternPaths.toTargets`](#patternpathstotargets), [`PatternPaths.meetingPoints`](#patternpathsmeetingpoints).*

```java 220
private static List<AlgorithmParameters> steps(AlgorithmParameters algorithmParameters) {
    List<AlgorithmParameters> steps = algorithmParameters.list("steps");
    check(!steps.isEmpty() && steps.size() <= STEPS, "Cần từ 1 đến %d bước", STEPS);
    return steps;
}
```

## `PersonalizedRanking.java`

*Bean, 166 dòng, `algorithm/oltp/PersonalizedRanking.java`.*

Gợi ý đỉnh liên quan: tưởng tượng một người đi ngẫu nhiên từ đỉnh xuất phát, đỉnh nào hay được ghé thì điểm cao.

"Gợi ý cho bạn". Cả hai thuật toán đều là phân phát điểm: bắt đầu với 1 điểm ở đỉnh xuất phát, mỗi vòng chia cho hàng xóm.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`Direction`](../graphdata/kieu.md#directionjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava).

### Khai báo

```java 22
@Component
class PersonalizedRanking implements LocalAlgorithm.Group {
    private static final int LAYERS = 50;
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `implements`: `LocalAlgorithm.Group`.

### `PersonalizedRanking.Keep`

```java 26
enum Keep {
    SAME_LABEL,
    OTHER_LABEL,
    BOTH_LABEL
}
```

### `PersonalizedRanking.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 32
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of("personalrank", PersonalizedRanking::personal, "neighborrank", PersonalizedRanking::byLayer);
}
```

- **Dòng 32.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 34.** [`PersonalizedRanking.personal`](#personalizedrankingpersonal): Gợi ý kiểu "người mua cái này cũng mua cái kia", trên những cạnh nối hai loại đỉnh khác nhau (PersonalRank). [`PersonalizedRanking.byLayer`](#personalizedrankingbylayer): Chấm điểm từng lớp đỉnh quanh đỉnh xuất phát (NeighborRank).

### `PersonalizedRanking.personal`

Gợi ý kiểu "người mua cái này cũng mua cái kia", trên những cạnh nối hai loại đỉnh khác nhau (PersonalRank). Mỗi bước, người đó đi tiếp với xác suất `alpha`, còn lại thì quay về đỉnh xuất phát.

*Ai gọi: [`PersonalizedRanking.algorithms`](#personalizedrankingalgorithms).*

```java 41
private static TraversalResult personal(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    String home = graphWalker.vertex(source).label();
    EdgeLabel label = algorithmParameters.edgeLabel("label");
    check(
            !Objects.equals(label.sourceLabel(), label.targetLabel()),
            "Loại cạnh '%s' phải nối hai loại đỉnh khác nhau",
            label.name());
    check(
            home.equals(label.sourceLabel()) || home.equals(label.targetLabel()),
            "Loại cạnh '%s' không nối với loại đỉnh '%s'",
            label.name(),
            home);
    TraversalStep out = TraversalStep.from(algorithmParameters, Direction.OUT);
    TraversalStep in = out.opposite();
    double alpha = algorithmParameters.real("alpha", 0.85, 1);
    double enough = algorithmParameters.real("max_diff", 0.0001, 1);
    long depth = algorithmParameters.whole("max_depth", 5, 2, LAYERS);
    Keep keep = algorithmParameters.choice("with_label", Keep.BOTH_LABEL);

    Map<Object, Double> ranks = Map.of(source, 1.0);
    double change = Double.MAX_VALUE;
    for (int i = 0; i < depth && change >= enough; i++) {
        Map<Object, Double> next = new HashMap<>();
        next.put(source, 1 - alpha);
        for (Map.Entry<Object, Double> entry : ranks.entrySet()) {
            boolean atSource = graphWalker.vertex(entry.getKey()).label().equals(label.sourceLabel());
            Set<Object> neighbors = graphWalker.neighbors(entry.getKey(), atSource ? out : in, true);
            for (Object neighbor : neighbors) {
                graphWalker.step();
                next.merge(neighbor, entry.getValue() * alpha / neighbors.size(), Double::sum);
            }
        }
        change = difference(ranks, next);
        ranks = next;
    }
    // Những đỉnh đã nối thẳng với đỉnh xuất phát thì không cần gợi ý nữa.
    Map<Object, Double> suggested = new HashMap<>(ranks);
    suggested.remove(source);
    suggested.keySet().removeAll(graphWalker.neighbors(source, home.equals(label.sourceLabel()) ? out : in, true));
    if (keep != Keep.BOTH_LABEL) {
        suggested
                .keySet()
                .removeIf(vertex -> graphWalker.vertex(vertex).label().equals(home) != (keep == Keep.SAME_LABEL));
    }
    Map<Object, Double> top = TraversalResult.top(suggested, algorithmParameters.limit("limit"));
    return new TraversalResult().vertex(source).vertices(top.keySet()).with("ranks", top);
}
```

- **Dòng 42.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 44.** [`AlgorithmParameters.edgeLabel`](dich-vu.md#algorithmparametersedgelabel): Loại cạnh ghi trong ô này.
- **Dòng 45.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 55.** [`TraversalStep.opposite`](may-duyet.md#traversalstepopposite): Như bước này nhưng đi ngược chiều cạnh.
- **Dòng 56.** [`AlgorithmParameters.real`](dich-vu.md#algorithmparametersreal): Số thực lớn hơn 0 và không quá `most`.
- **Dòng 65.** `next.put(source, 1 - alpha);`: Mỗi vòng, một phần điểm quay về nhà. Nhờ vậy đỉnh gần nhà luôn cao hơn đỉnh xa.
- **Dòng 66.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 68.** [`GraphWalker.neighbors`](may-duyet.md#graphwalkerneighbors): Những đỉnh khác nằm cách đỉnh này đúng một bước.
- **Dòng 70.** [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.
- **Dòng 71.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.
- **Dòng 74.** `change = difference(ranks, next);`: Điểm gần như không đổi nữa thì dừng sớm.
- **Dòng 80.** Đã mua rồi thì không gợi ý mua nữa.
- **Dòng 84.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.
- **Dòng 86.** [`TraversalResult.top`](may-duyet.md#traversalresulttop): Những đỉnh có điểm cao nhất, cao đứng trước. [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 87.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `PersonalizedRanking.difference`

*Ai gọi: [`PersonalizedRanking.personal`](#personalizedrankingpersonal).*

```java 90
private static double difference(Map<Object, Double> before, Map<Object, Double> after) {
    Set<Object> all = new HashSet<>(before.keySet());
    all.addAll(after.keySet());
    return all.stream()
            .mapToDouble(vertex -> Math.abs(before.getOrDefault(vertex, 0.0) - after.getOrDefault(vertex, 0.0)))
            .sum();
}
```

- **Dòng 94.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `PersonalizedRanking.byLayer`

Chấm điểm từng lớp đỉnh quanh đỉnh xuất phát (NeighborRank). Mỗi đỉnh chia đều `alpha` phần điểm của mình cho các hàng xóm: hàng xóm cùng lớp hay lớp trước thì được cộng thêm, hàng xóm mới thì thành lớp tiếp theo.

*Ai gọi: [`PersonalizedRanking.algorithms`](#personalizedrankingalgorithms).*

```java 102
private static TraversalResult byLayer(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    double alpha = algorithmParameters.real("alpha", 0.85, 1);
    List<AlgorithmParameters> steps = algorithmParameters.list("steps");
    check(!steps.isEmpty() && steps.size() <= LAYERS, "Cần từ 1 đến %d bước", LAYERS);

    List<Map<Object, Double>> layers = new ArrayList<>(List.of(Map.of(source, 1.0)));
    Map<Object, Integer> layerOf = new HashMap<>(Map.of(source, 0));
    for (AlgorithmParameters step : steps) {
        TraversalStep traversalStep = TraversalStep.from(step);
        int last = layers.size() - 1;
        Map<Object, Double> extra = new HashMap<>();
        for (Map.Entry<Object, Double> one : layers.get(last).entrySet()) {
            double amount = one.getValue() * alpha;
            share(graphWalker, traversalStep, source, one.getKey(), amount, (neighbor, part) -> {
                Integer layer = layerOf.get(neighbor);
                if (layer != null) {
                    Map<Object, Double> receiving = layer == last ? extra : layers.get(layer);
                    receiving.merge(neighbor, part, Double::sum);
                }
            });
        }
        extra.forEach((vertex, part) -> layers.get(last).merge(vertex, part, Double::sum));
        // Điểm nhận từ hàng xóm cùng lớp cũng được chia tiếp cho lớp sau.
        Map<Object, Double> next = new HashMap<>();
        for (Map.Entry<Object, Double> one : layers.get(last).entrySet()) {
            double amount = one.getValue() * alpha;
            share(graphWalker, traversalStep, source, one.getKey(), amount, (neighbor, part) -> {
                if (!layerOf.containsKey(neighbor)) {
                    next.merge(neighbor, part, Double::sum);
                }
            });
        }
        next.keySet().forEach(vertex -> layerOf.put(vertex, last + 1));
        layers.add(next);
    }
    TraversalResult result = new TraversalResult();
    List<Map<Object, Double>> shown = new ArrayList<>(List.of(layers.getFirst()));
    for (int i = 0; i < steps.size(); i++) {
        shown.add(TraversalResult.top(layers.get(i + 1), steps.get(i).whole("top", 100, 1, 1000)));
    }
    shown.forEach(layer -> result.vertices(layer.keySet()));
    return result.with("rankslist", shown);
}
```

- **Dòng 116.** [`PersonalizedRanking.share`](#personalizedrankingshare): Chia đều cho các hàng xóm, trừ đỉnh xuất phát.
- **Dòng 118.** `if (layer != null) {`: Điểm cho đỉnh cùng lớp được để riêng, không sửa bảng đang duyệt. Sửa ngay sẽ ném `ConcurrentModificationException`.

### `PersonalizedRanking.Receiver`

```java 147
private interface Receiver {
    void take(Object neighbor, double part);
}
```

- **Dòng 147.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 148.** `take`. Ai gọi: [`PersonalizedRanking.share`](#personalizedrankingshare).

### `PersonalizedRanking.share`

Chia đều cho các hàng xóm, trừ đỉnh xuất phát.

*Ai gọi: [`PersonalizedRanking.byLayer`](#personalizedrankingbylayer).*

```java 152
private static void share(
        GraphWalker graphWalker,
        TraversalStep traversalStep,
        Object source,
        Object vertex,
        double amount,
        Receiver receiver) {
    Set<Object> neighbors = graphWalker.neighbors(vertex, traversalStep, true);
    neighbors.remove(source);
    for (Object neighbor : neighbors) {
        graphWalker.step();
        receiver.take(neighbor, amount / neighbors.size());
    }
}
```

## `RingsAndRays.java`

*Bean, 157 dòng, `algorithm/oltp/RingsAndRays.java`.*

Các hình đặc biệt quanh một đỉnh: vòng khép kín, đường tỏa ra tới tận cùng, chỗ hai đỉnh gặp nhau.

Tìm hình đặc biệt: `rings` là vòng khép kín (tiền đi một vòng về lại chỗ cũ, dấu hiệu quen thuộc của rửa tiền), `rays` là đường đi tới cùng, `crosspoints` là chỗ hai người gặp nhau.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`PathCollector`](may-duyet.md#pathcollectorjava), [`PathSearch`](may-duyet.md#pathsearchjava), [`PathSearch.Leg`](may-duyet.md#pathsearchjava), [`PathSearch.Rule`](may-duyet.md#pathsearchjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`TraversedPath`](may-duyet.md#traversedpathjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 25
@Component
class RingsAndRays implements LocalAlgorithm.Group {
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `LocalAlgorithm.Group`.

### `RingsAndRays.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 27
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of(
            "rings", RingsAndRays::rings, "rays", RingsAndRays::rays, "crosspoints", RingsAndRays::crossPoints);
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 30.** [`RingsAndRays.rings`](#ringsandraysrings): Đi từ một đỉnh cho tới khi gặp lại một đỉnh đã qua: đoạn cuối của đường là một vòng khép kín. [`RingsAndRays.rays`](#ringsandraysrays): Các đường tỏa ra từ một đỉnh, đi tới khi không còn đỉnh nào mới hoặc đủ `max_depth` bước. [`RingsAndRays.crossPoints`](#ringsandrayscrosspoints): Những đỉnh mà đi từ `source` và từ `target`, cùng theo một chiều cạnh, đều tới được.

### `RingsAndRays.rings`

Đi từ một đỉnh cho tới khi gặp lại một đỉnh đã qua: đoạn cuối của đường là một vòng khép kín. Nếu `source_in_ring` thì đỉnh gặp lại phải chính là đỉnh xuất phát. `max_depth` là số cạnh của cả đường.

*Ai gọi: [`RingsAndRays.algorithms`](#ringsandraysalgorithms).*

```java 37
private static TraversalResult rings(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    int depth = algorithmParameters.depth("max_depth");
    boolean mustReturnHome = algorithmParameters.flag("source_in_ring", true);
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    pathCollector.result.vertex(source);
    RingFilter filter = new RingFilter(mustReturnHome ? source : null, traversalStep.direction);
    Predicate<TraversedPath> close = path -> closings(graphWalker, traversalStep, path)
            .filter(filter::accepts)
            .allMatch(pathCollector::add);
    if (close.test(new TraversedPath(source, List.of())) && depth > 1) {
        route(graphWalker, source, traversalStep, depth - 1).find(depth - 1, false, close);
    }
    return pathCollector.result();
}
```

- **Dòng 38.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 40.** [`AlgorithmParameters.depth`](dich-vu.md#algorithmparametersdepth): Số bước, 1 nếu bỏ trống.
- **Dòng 42.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 45.** [`RingsAndRays.closings`](#ringsandraysclosings): Từ cuối đường, đi thêm một cạnh nữa để quay lại từng đỉnh đã qua.
- **Dòng 46.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 47.** `allMatch` của `Stream`: có phải tất cả đều thỏa không. [`PathCollector.add`](may-duyet.md#pathcollectoradd): Trả về false khi đã đủ.
- **Dòng 49.** [`PathSearch.find`](may-duyet.md#pathsearchfind): Đưa từng đường cho `found`, dừng khi nó trả về false. [`RingsAndRays.route`](#ringsandraysroute): Mọi đường từ một đỉnh, dừng ở đâu cũng được.

### `RingsAndRays.closings`

Từ cuối đường, đi thêm một cạnh nữa để quay lại từng đỉnh đã qua. Không đi lại chính cạnh vừa đi.

*Ai gọi: [`RingsAndRays.rings`](#ringsandraysrings).*

```java 55
private static Stream<TraversedPath> closings(
        GraphWalker graphWalker, TraversalStep traversalStep, TraversedPath path) {
    Object end = path.end();
    Set<Object> passed = new HashSet<>(path.vertices());
    Edge last = path.edges().isEmpty() ? null : path.edges().getLast();
    return graphWalker.edges(end, traversalStep).stream()
            .filter(edge -> last == null || !edge.id().equals(last.id()))
            .filter(edge -> passed.remove(edge.other(end)))
            .map(edge -> new TraversedPath(
                    path.start(),
                    Stream.concat(path.edges().stream(), Stream.of(edge)).toList()));
}
```

- **Dòng 58.** [`TraversedPath.vertices`](may-duyet.md#traversedpathvertices): Mọi đỉnh trên đường, theo thứ tự đi qua.
- **Dòng 60.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 62.** `passed.remove(edge.other(end))`: Đi một cạnh mà về lại một đỉnh đã qua. Dùng `remove` thay vì `contains` để mỗi đỉnh chỉ khép vòng một lần, dù có nhiều cạnh.
- **Dòng 65.** `concat` của `Stream`: nối hai dòng phần tử. `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.

### `RingsAndRays.rays`

Các đường tỏa ra từ một đỉnh, đi tới khi không còn đỉnh nào mới hoặc đủ `max_depth` bước.

*Ai gọi: [`RingsAndRays.algorithms`](#ringsandraysalgorithms).*

```java 69
private static TraversalResult rays(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    int depth = algorithmParameters.depth("max_depth");
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    pathCollector.result.vertex(source);
    route(graphWalker, source, traversalStep, depth)
            .find(
                    depth,
                    false,
                    path -> path.edges().size() < depth && goesOn(graphWalker, traversalStep, path)
                            || pathCollector.add(path));
    return pathCollector.result();
}
```

### `RingsAndRays.goesOn`

*Ai gọi: [`RingsAndRays.rays`](#ringsandraysrays).*

```java 84
private static boolean goesOn(GraphWalker graphWalker, TraversalStep traversalStep, TraversedPath path) {
    Object end = path.end();
    List<Object> passed = path.vertices();
    return graphWalker.edges(end, traversalStep).stream().anyMatch(edge -> !passed.contains(edge.other(end)));
}
```

- **Dòng 87.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

### `RingsAndRays.route`

Mọi đường từ một đỉnh, dừng ở đâu cũng được.

*Ai gọi: [`RingsAndRays.rings`](#ringsandraysrings), [`RingsAndRays.rays`](#ringsandraysrays).*

```java 91
private static PathSearch route(GraphWalker graphWalker, Object source, TraversalStep traversalStep, int depth) {
    return new PathSearch(graphWalker, source, null, PathSearch.repeat(traversalStep, depth), Rule.SIMPLE);
}
```

- **Dòng 92.** [`PathSearch.repeat`](may-duyet.md#pathsearchrepeat): Một chặng duy nhất: đi `step` tối đa `most` lần.

### `RingsAndRays.crossPoints`

Những đỉnh mà đi từ `source` và từ `target`, cùng theo một chiều cạnh, đều tới được. Tổng số bước từ cả hai phía không quá `max_depth`.

*Ai gọi: [`RingsAndRays.algorithms`](#ringsandraysalgorithms).*

```java 99
private static TraversalResult crossPoints(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> pair = algorithmParameters.pair("source", "target");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters);
    int depth = algorithmParameters.depth("max_depth");
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    pathCollector.result.vertices(pair);
    // Đi từ target tới chỗ gặp cũng là đi ngược từ chỗ gặp về target.
    List<Leg> legs = List.of(new Leg(traversalStep, depth), new Leg(traversalStep.opposite(), depth));
    // Hai đường qua cùng các đỉnh vẫn có thể gặp nhau ở chỗ khác nhau, tùy chiều của cạnh.
    new PathSearch(graphWalker, pair.getFirst(), PathSearch.only(pair.getLast()), legs, Rule.SIMPLE)
            .eachEdge()
            .find(depth, false, pathCollector::add);
    Set<Object> points = new LinkedHashSet<>();
    pathCollector.result.paths().forEach(path -> points.addAll(meeting(path, traversalStep.direction)));
    // Đi cả hai chiều thì đỉnh nào ở giữa đường cũng là chỗ gặp, khi đó lấy đỉnh chính giữa làm đại diện.
    List<Object> each = pathCollector.result.paths().stream()
            .map(path -> meeting(path, traversalStep.direction))
            .map(some -> some.get(some.size() / 2))
            .toList();
    return pathCollector.result().with("crosspoints", points).with("crosspoint_by_path", each);
}
```

- **Dòng 100.** [`AlgorithmParameters.pair`](dich-vu.md#algorithmparameterspair): Hai đỉnh khác nhau.
- **Dòng 106.** Mẹo hay: hai đường gặp nhau ở M, đảo một đường lại thì thành **một** đường An → M → Bình. Vậy dùng lại được [`PathSearch`](may-duyet.md#pathsearchjava).
- **Dòng 109.** [`PathSearch.eachEdge`](may-duyet.md#pathsearcheachedge): Hai đường qua cùng các đỉnh nhưng khác cạnh thì tính là hai đường.
- **Dòng 112.** [`RingsAndRays.meeting`](#ringsandraysmeeting): Chỗ gặp nhau trên một đường: trước đó cạnh nào cũng thuận chiều, sau đó cạnh nào cũng ngược chiều.
- **Dòng 118.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `RingsAndRays.meeting`

Chỗ gặp nhau trên một đường: trước đó cạnh nào cũng thuận chiều, sau đó cạnh nào cũng ngược chiều.

*Ai gọi: [`RingsAndRays.crossPoints`](#ringsandrayscrosspoints).*

```java 122
private static List<Object> meeting(TraversedPath path, Direction direction) {
    List<Object> vertices = path.vertices();
    List<Object> inside = vertices.subList(1, vertices.size() - 1);
    if (direction == Direction.BOTH) {
        return inside;
    }
    int i = 1;
    while (path.edges().get(i).source().equals(vertices.get(i)) == (direction == Direction.OUT)) {
        i++;
    }
    return List.of(vertices.get(i));
}
```

- **Dòng 124.** `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `RingsAndRays.RingFilter`

Chọn những vòng cần trả về, mỗi vòng một lần.

```java 136
private static final class RingFilter {
    /** Vòng phải khép lại ở đúng đỉnh này, null là ở đỉnh nào cũng được. */
    private final Object home;

    private final Direction direction;
    private final Set<List<Object>> known = new HashSet<>();

    RingFilter(Object home, Direction direction) {
        this.home = home;
        this.direction = direction;
    }
```

- **Dòng 140.** `direction`: [`Direction`](../graphdata/kieu.md#directionjava). Chiều của cạnh khi nhìn từ một đỉnh.
- **Dòng 141.** `known`: tập hợp không trùng.

### `RingsAndRays.RingFilter.accepts`

*Ai gọi: [`RingsAndRays.rings`](#ringsandraysrings).*

```java 148
boolean accepts(TraversedPath ring) {
    List<Object> vertices = ring.vertices();
    if (home != null && !vertices.getLast().equals(home)) {
        return false;
    }
    // Đi được cả hai chiều thì mỗi vòng gặp hai lần, lần sau ngược với lần trước.
    return direction != Direction.BOTH || !known.contains(vertices.reversed()) && known.add(vertices);
}
```

- **Dòng 154.** `known.contains(vertices.reversed())`: An → Bình → Cúc → An và An → Cúc → Bình → An là một vòng nếu không xét chiều.

## `Similarity.java`

*Bean, 24 dòng, `algorithm/oltp/Similarity.java`.*

Tìm những đỉnh có phần lớn hàng xóm trùng với một đỉnh cho trước. Vẽ ra thì hai đỉnh nằm hai đầu, các hàng xóm chung nằm giữa, trông như con thoi (Fusiform Similarity).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava).

### Khai báo

```java 14
@Component
class Similarity implements LocalAlgorithm.Group {
```

- **Dòng 14.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `implements`: `LocalAlgorithm.Group`.

### `Similarity.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 16
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of("fusiformsimilarity", Similarity::fusiform);
}
```

- **Dòng 16.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Similarity.fusiform`

*Ai gọi: [`Similarity.algorithms`](#similarityalgorithms).*

```java 21
private static TraversalResult fusiform(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    return new FusiformSearch(graphWalker, algorithmParameters).run();
}
```

## `UnweightedPaths.java`

*Bean, 144 dòng, `algorithm/oltp/UnweightedPaths.java`.*

Đường đi giữa các đỉnh, tính theo số cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`PathCollector`](may-duyet.md#pathcollectorjava), [`PathSearch`](may-duyet.md#pathsearchjava), [`PathSearch.Rule`](may-duyet.md#pathsearchjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`TraversedPath`](may-duyet.md#traversedpathjava), [`ShortestPaths`](../execution/hop-dong.md#shortestpathsjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 22
@Component
class UnweightedPaths implements LocalAlgorithm.Group {
    private static final int ENDS = 100;
    private static final int MANY = 10;
```

- **Dòng 22.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 23.** `implements`: `LocalAlgorithm.Group`.

### `UnweightedPaths.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 27
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of(
            "shortestPath",
            (graphWalker, algorithmParameters) -> shortest(graphWalker, algorithmParameters, false),
            "allshortestpaths",
            (graphWalker, algorithmParameters) -> shortest(graphWalker, algorithmParameters, true),
            "multinodeshortestpath",
            UnweightedPaths::betweenMany,
            "paths",
            UnweightedPaths::all,
            "advancedPaths",
            UnweightedPaths::betweenGroups);
}
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 31.** [`UnweightedPaths.shortest`](#unweightedpathsshortest): Đường ngắn nhất giữa hai đỉnh, một đường hoặc mọi đường cùng ngắn như vậy.
- **Dòng 35.** [`UnweightedPaths.betweenMany`](#unweightedpathsbetweenmany): Đường ngắn nhất giữa từng cặp trong một nhóm đỉnh.
- **Dòng 37.** [`UnweightedPaths.all`](#unweightedpathsall): Mọi đường giữa hai đỉnh.
- **Dòng 39.** [`UnweightedPaths.betweenGroups`](#unweightedpathsbetweengroups): Mọi đường, hoặc chỉ những đường ngắn nhất, từ mỗi đỉnh nhóm này tới mỗi đỉnh nhóm kia.

### `UnweightedPaths.shortest`

Đường ngắn nhất giữa hai đỉnh, một đường hoặc mọi đường cùng ngắn như vậy.

*Ai gọi: [`UnweightedPaths.algorithms`](#unweightedpathsalgorithms).*

```java 43
private static TraversalResult shortest(
        GraphWalker graphWalker, AlgorithmParameters algorithmParameters, boolean all) {
    List<Object> pair = algorithmParameters.pair("source", "target");
    PathCollector pathCollector = new PathCollector(graphWalker, Long.MAX_VALUE);
    pathCollector.result.vertices(pair);
    shortest(
            graphWalker,
            TraversalStep.from(algorithmParameters),
            pair,
            algorithmParameters.depth("max_depth"),
            all,
            pathCollector);
    return pathCollector.result();
}
```

- **Dòng 45.** [`AlgorithmParameters.pair`](dich-vu.md#algorithmparameterspair): Hai đỉnh khác nhau.
- **Dòng 52.** [`AlgorithmParameters.depth`](dich-vu.md#algorithmparametersdepth): Số bước, 1 nếu bỏ trống.

### `UnweightedPaths.betweenMany`

Đường ngắn nhất giữa từng cặp trong một nhóm đỉnh.

*Ai gọi: [`UnweightedPaths.algorithms`](#unweightedpathsalgorithms).*

```java 59
private static TraversalResult betweenMany(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> vertices = algorithmParameters.vertices("vertices", MANY).stream()
            .map(Vertex::id)
            .toList();
    check(vertices.size() > 1, "Cần ít nhất hai đỉnh");
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
    int depth = algorithmParameters.depth("max_depth");
    PathCollector pathCollector = new PathCollector(graphWalker, Long.MAX_VALUE);
    pathCollector.result.vertices(vertices);
    for (int i = 0; i < vertices.size(); i++) {
        for (int j = i + 1; j < vertices.size(); j++) {
            shortest(
                    graphWalker,
                    traversalStep,
                    List.of(vertices.get(i), vertices.get(j)),
                    depth,
                    false,
                    pathCollector);
        }
    }
    return pathCollector.result();
}
```

- **Dòng 60.** [`AlgorithmParameters.vertices`](dich-vu.md#algorithmparametersvertices): Các đỉnh được chọn bằng ID, hoặc bằng loại và thuộc tính.
- **Dòng 63.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 64.** [`AlgorithmParameters.at`](dich-vu.md#algorithmparametersat): Nhóm tham số nằm bên trong ô này.

### `UnweightedPaths.all`

Mọi đường giữa hai đỉnh.

*Ai gọi: [`UnweightedPaths.algorithms`](#unweightedpathsalgorithms).*

```java 83
private static TraversalResult all(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    Object target = algorithmParameters.vertex("target");
    int depth = algorithmParameters.depth("max_depth");
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    pathCollector.result.vertex(source).vertex(target);
    new PathSearch(
                    graphWalker,
                    source,
                    PathSearch.only(target),
                    PathSearch.repeat(TraversalStep.from(algorithmParameters), depth),
                    Rule.SIMPLE)
            .find(depth, false, pathCollector::add);
    return pathCollector.result();
}
```

- **Dòng 84.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 87.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.
- **Dòng 93.** [`PathSearch.repeat`](may-duyet.md#pathsearchrepeat): Một chặng duy nhất: đi `step` tối đa `most` lần.
- **Dòng 95.** [`PathSearch.find`](may-duyet.md#pathsearchfind): Đưa từng đường cho `found`, dừng khi nó trả về false. [`PathCollector.add`](may-duyet.md#pathcollectoradd): Trả về false khi đã đủ.

### `UnweightedPaths.betweenGroups`

Mọi đường, hoặc chỉ những đường ngắn nhất, từ mỗi đỉnh nhóm này tới mỗi đỉnh nhóm kia.

*Ai gọi: [`UnweightedPaths.algorithms`](#unweightedpathsalgorithms).*

```java 100
private static TraversalResult betweenGroups(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> sources = algorithmParameters.vertices("sources", ENDS).stream()
            .map(Vertex::id)
            .toList();
    List<Object> targets = algorithmParameters.vertices("targets", ENDS).stream()
            .map(Vertex::id)
            .toList();
    TraversalStep traversalStep = TraversalStep.from(algorithmParameters.at("step"));
    int depth = algorithmParameters.depth("max_depth");
    boolean nearest = algorithmParameters.flag("nearest", true);
    PathCollector pathCollector = new PathCollector(graphWalker, algorithmParameters.limit("limit"));
    for (Object source : sources) {
        for (Object target : targets) {
            if (pathCollector.full() || source.equals(target)) {
                continue;
            }
            new PathSearch(
                            graphWalker,
                            source,
                            PathSearch.only(target),
                            PathSearch.repeat(traversalStep, depth),
                            Rule.SIMPLE)
                    .find(depth, nearest, pathCollector::add);
        }
    }
    return pathCollector.result();
}
```

- **Dòng 113.** `if (pathCollector.full() || source.equals(target)) {`: Đủ rồi thì các cặp sau chỉ lướt qua.

### `UnweightedPaths.shortest (2)`

*Ai gọi: [`UnweightedPaths.shortest`](#unweightedpathsshortest), [`UnweightedPaths.betweenMany`](#unweightedpathsbetweenmany).*

```java 128
private static void shortest(
        GraphWalker graphWalker,
        TraversalStep traversalStep,
        List<Object> pair,
        int depth,
        boolean all,
        PathCollector pathCollector) {
    ShortestPaths.find(
            (vertex, forward) -> graphWalker.near(vertex, traversalStep, forward).edges().stream()
                    .peek(edge -> graphWalker.step()),
            pair.getFirst(),
            pair.getLast(),
            depth,
            all,
            edges -> pathCollector.add(new TraversedPath(pair.getFirst(), new ArrayList<>(edges))));
}
```

- **Dòng 135.** [`ShortestPaths.find`](../execution/hop-dong.md#shortestpathsfind): Đưa cho `found` từng đường, mỗi đường là các cạnh theo thứ tự đi từ `source`.
- **Dòng 136.** Dùng chung [`ShortestPaths`](../execution/hop-dong.md#shortestpathsjava) với Cypher, chỉ khác cách lấy cạnh. `peek` để đếm việc.
- **Dòng 137.** `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó. [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.

## `WeightedPaths.java`

*Bean, 144 dòng, `algorithm/oltp/WeightedPaths.java`.*

Đường đi có tổng trọng số nhỏ nhất, tìm bằng thuật toán Dijkstra.

**Dijkstra**: đường ngắn nhất khi mỗi cạnh dài ngắn khác nhau. Ý tưởng: luôn đi tiếp từ đỉnh **gần nhất** chưa chốt. Khi một đỉnh được lấy ra thì khoảng cách của nó đã là nhỏ nhất, không thể có đường khác ngắn hơn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `PriorityQueue` (hàng đợi luôn đưa ra phần tử nhỏ nhất trước), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `BiPredicate` (nhận hai thứ, trả đúng/sai).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`GraphWalker`](may-duyet.md#graphwalkerjava), [`LocalAlgorithm`](may-duyet.md#localalgorithmjava), [`TraversalResult`](may-duyet.md#traversalresultjava), [`TraversalStep`](may-duyet.md#traversalstepjava), [`TraversedPath`](may-duyet.md#traversedpathjava), [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 25
@Component
class WeightedPaths implements LocalAlgorithm.Group {
```

- **Dòng 25.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 26.** `implements`: `LocalAlgorithm.Group`.

### `WeightedPaths.Arrival`

Một cách tới một đỉnh.

- `via`: cạnh vừa đi, null ở đỉnh xuất phát
- `order`: thứ tự tìm thấy, để hai cách dài bằng nhau thì lần nào chạy cũng chọn như nhau

```java 33
private record Arrival(Object vertex, double distance, Edge via, long order) {}
```

### `WeightedPaths.algorithms`

*Làm theo lời hứa của [`LocalAlgorithm.Group.algorithms`](may-duyet.md#localalgorithmgroup). Ai gọi: [`LocalAlgorithms`](may-duyet.md#localalgorithms-tạo).*

```java 35
@Override
public Map<String, LocalAlgorithm> algorithms() {
    return Map.of("weightedshortestpath", WeightedPaths::toOne, "singlesourceshortestpath", WeightedPaths::toAll);
}
```

- **Dòng 35.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 37.** [`WeightedPaths.toOne`](#weightedpathstoone): Từ một đỉnh tới một đỉnh. [`WeightedPaths.toAll`](#weightedpathstoall): Từ một đỉnh tới những đỉnh gần nó nhất.

### `WeightedPaths.toOne`

Từ một đỉnh tới một đỉnh.

*Ai gọi: [`WeightedPaths.algorithms`](#weightedpathsalgorithms).*

```java 41
private static TraversalResult toOne(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    List<Object> pair = algorithmParameters.pair("source", "target");
    Object target = pair.getLast();
    Map<Object, Edge> via = new HashMap<>();
    TraversalResult result = new TraversalResult().vertices(pair);
    spread(
            graphWalker,
            pair.getFirst(),
            TraversalStep.from(algorithmParameters),
            algorithmParameters.numberProperty("weight"),
            via,
            (vertex, distance) -> {
                if (vertex.equals(target)) {
                    result.with("weight", distance);
                }
                return !vertex.equals(target);
            });
    return via.containsKey(target) && result.value("weight") != null
            ? result.path(back(pair.getFirst(), target, via))
            : result;
}
```

- **Dòng 42.** [`AlgorithmParameters.pair`](dich-vu.md#algorithmparameterspair): Hai đỉnh khác nhau.
- **Dòng 46.** [`WeightedPaths.spread`](#weightedpathsspread): Đi tới các đỉnh theo thứ tự từ gần tới xa.
- **Dòng 50.** [`AlgorithmParameters.numberProperty`](dich-vu.md#algorithmparametersnumberproperty): Tên một thuộc tính kiểu số, null nếu để trống.
- **Dòng 54.** [`TraversalResult.with`](may-duyet.md#traversalresultwith): Thêm một giá trị vào câu trả lời.

### `WeightedPaths.toAll`

Từ một đỉnh tới những đỉnh gần nó nhất.

*Ai gọi: [`WeightedPaths.algorithms`](#weightedpathsalgorithms).*

```java 64
private static TraversalResult toAll(GraphWalker graphWalker, AlgorithmParameters algorithmParameters) {
    Object source = algorithmParameters.vertex("source");
    long limit = Math.min(algorithmParameters.limit("limit"), graphWalker.results());
    Map<Object, Edge> via = new HashMap<>();
    Map<Object, Double> distances = new LinkedHashMap<>();
    spread(
            graphWalker,
            source,
            TraversalStep.from(algorithmParameters),
            algorithmParameters.numberProperty("weight"),
            via,
            (vertex, distance) -> {
                if (!vertex.equals(source)) {
                    distances.put(vertex, distance);
                }
                return distances.size() < limit;
            });
    TraversalResult result = new TraversalResult().vertex(source);
    distances.keySet().forEach(vertex -> result.path(back(source, vertex, via)));
    return result.with("distances", distances).with("limit_reached", distances.size() >= limit);
}
```

- **Dòng 65.** [`AlgorithmParameters.vertex`](dich-vu.md#algorithmparametersvertex): ID của đỉnh ghi trong ô này.
- **Dòng 66.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa. [`GraphWalker.results`](may-duyet.md#graphwalkerresults): Số kết quả tối đa được trả về.

### `WeightedPaths.spread`

Đi tới các đỉnh theo thứ tự từ gần tới xa.

- `via`: nhận cạnh cuối cùng trên đường ngắn nhất tới mỗi đỉnh
- `reached`: nhận từng đỉnh và khoảng cách, trả về false thì dừng

*Ai gọi: [`WeightedPaths.toOne`](#weightedpathstoone), [`WeightedPaths.toAll`](#weightedpathstoall).*

```java 92
private static void spread(
        GraphWalker graphWalker,
        Object source,
        TraversalStep traversalStep,
        String weight,
        Map<Object, Edge> via,
        BiPredicate<Object, Double> reached) {
    PriorityQueue<Arrival> waiting = new PriorityQueue<>(
            Comparator.comparingDouble(Arrival::distance).thenComparingLong(Arrival::order));
    Map<Object, Double> best = new HashMap<>();
    Set<Object> done = new HashSet<>();
    long order = 0;
    waiting.add(new Arrival(source, 0, null, order));
    while (!waiting.isEmpty()) {
        Arrival now = waiting.poll();
        graphWalker.step();
        if (!done.add(now.vertex)) {
            continue;
        }
        if (now.via != null) {
            via.put(now.vertex, now.via);
        }
        if (!reached.test(now.vertex, now.distance)) {
            return;
        }
        for (Edge edge : graphWalker.edges(now.vertex, traversalStep)) {
            Object other = edge.other(now.vertex);
            double distance = now.distance + weight(edge, weight);
            if (done.contains(other) || distance >= best.getOrDefault(other, Double.POSITIVE_INFINITY)) {
                continue;
            }
            best.put(other, distance);
            waiting.add(new Arrival(other, distance, edge, ++order));
        }
    }
}
```

- **Dòng 107.** [`GraphWalker.step`](may-duyet.md#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.
- **Dòng 108.** `if (!done.add(now.vertex)) {`: Một đỉnh có thể nằm trong hàng đợi nhiều lần với các khoảng cách khác nhau. Lần đầu lấy ra là đúng, các lần sau bỏ.
- **Dòng 117.** [`GraphWalker.edges`](may-duyet.md#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 118.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.
- **Dòng 119.** [`WeightedPaths.weight`](#weightedpathsweight): Cạnh không có trọng số thì tính là 1.
- **Dòng 120.** Chỉ xếp hàng khi tìm được đường tốt hơn.

### `WeightedPaths.weight`

Cạnh không có trọng số thì tính là 1.

*Ai gọi: [`WeightedPaths.spread`](#weightedpathsspread).*

```java 130
private static double weight(Edge edge, String property) {
    double weight =
            property != null && edge.properties().get(property) instanceof Number number ? number.doubleValue() : 1;
    check(weight >= 0, "Cạnh '%s' có trọng số âm nên không tìm được đường ngắn nhất", edge.id());
    return weight;
}
```

- **Dòng 133.** `check(weight >= 0,`: Có cạnh âm thì câu "đỉnh gần nhất đã chốt" không còn đúng, và Dijkstra trả lời sai mà không báo. Thà từ chối.

### `WeightedPaths.back`

*Ai gọi: [`WeightedPaths.toOne`](#weightedpathstoone), [`WeightedPaths.toAll`](#weightedpathstoall).*

```java 137
private static TraversedPath back(Object source, Object target, Map<Object, Edge> via) {
    List<Edge> edges = new ArrayList<>();
    for (Object at = target; !at.equals(source); at = edges.getLast().other(at)) {
        edges.add(via.get(at));
    }
    return new TraversedPath(source, edges.reversed());
}
```

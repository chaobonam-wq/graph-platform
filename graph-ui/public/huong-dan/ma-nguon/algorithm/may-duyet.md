# Máy đi trên đồ thị

Thuộc module [`algorithm`](../algorithm.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`GraphWalker.java`](#graphwalkerjava) | Lớp | Đi từng bước trong đồ thị. |
| [`LocalAlgorithm.java`](#localalgorithmjava) | Interface | Một thuật toán đi từ vài đỉnh, đọc đồ thị tới đâu tính tới đó. |
| [`LocalAlgorithms.java`](#localalgorithmsjava) | Bean | Mọi thuật toán đi từ vài đỉnh. |
| [`PathCollector.java`](#pathcollectorjava) | Lớp | Gom các đường tìm được cho tới khi đủ. |
| [`PathSearch.java`](#pathsearchjava) | Lớp | Tìm mọi đường từ một đỉnh, đi qua lần lượt từng chặng, đường ít cạnh ra trước. |
| [`TraversalResult.java`](#traversalresultjava) | Lớp | Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm. |
| [`TraversalStep.java`](#traversalstepjava) | Lớp | Cách đi một bước: theo cạnh nào, tới đỉnh nào, mỗi đỉnh xem bao nhiêu cạnh. |
| [`TraversedPath.java`](#traversedpathjava) | Record | Một đường đi: đỉnh xuất phát và các cạnh theo thứ tự đi qua. |

## `GraphWalker.java`

*Lớp, 209 dòng, `algorithm/oltp/engine/GraphWalker.java`.*

Đi từng bước trong đồ thị. Nhớ lại những đỉnh đã xem, vì nhiều thuật toán quay lại cùng một đỉnh nhiều lần.

Mọi thuật toán đọc đồ thị qua đây. Nó lo ba việc để thuật toán khỏi lo: nhớ đỉnh đã xem, đếm giới hạn, và lọc cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng), `SplittableRandom` (ngẫu nhiên nhanh, tách được cho nhiều luồng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`TraversalStep.Filter`](#traversalstepjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Element`](../graphdata/kieu.md#elementjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 26
public final class GraphWalker {
```

- **Dòng 32.** `graph`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 34.** `seen`: bảng tra từ khóa ra giá trị.

### `GraphWalker.Place`

```java 27
private record Place(Object vertex, TraversalStep step, boolean forward) {}
```

- **Dòng 27.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `GraphWalker.Near`

- `whole`: false nếu đỉnh này còn cạnh khác nhưng đã bị bỏ qua vì vượt `maxDegree`

```java 30
public record Near(List<Edge> edges, boolean whole) {}
```

- **Dòng 30.** `boolean whole`: Có thấy hết cạnh không. [`PathSearch`](#pathsearchjava) cần biết để không kết luận bừa "không có đường".

### `GraphWalker.step`

Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.

Đếm việc làm trong bộ nhớ. Vòng lặp nào có thể dài đều phải gọi, nếu không hết giờ mà câu vẫn chạy.

*Ai gọi: [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`PathSearch.walk`](#pathsearchwalk), [`FusiformSearch.sharedNeighbors`](tu-vai-dinh.md#fusiformsearchsharedneighbors), [`Neighborhood.spread`](tu-vai-dinh.md#neighborhoodspread), [`NeighborhoodSize.Counter.from`](tu-vai-dinh.md#neighborhoodsizecounterfrom), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal) và 3 chỗ khác.*

```java 49
public void step() {
    graph.budget().step();
}
```

- **Dòng 50.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.

### `GraphWalker.results`

Số kết quả tối đa được trả về.

*Ai gọi: [`PathCollector`](#pathcollector-tạo), [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`WeightedPaths.toAll`](tu-vai-dinh.md#weightedpathstoall).*

```java 54
public int results() {
    return graph.results();
}
```

- **Dòng 55.** [`LimitedGraphSession.results`](../execution/hop-dong.md#limitedgraphsessionresults): Số kết quả tối đa được trả về.

### `GraphWalker.vertex`

*Ai gọi: [`GraphWalker.behind`](#graphwalkerbehind), [`GraphWalker.read`](#graphwalkerread), [`FusiformSearch.groupOf`](tu-vai-dinh.md#fusiformsearchgroupof), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal).*

```java 58
public Vertex vertex(Object id) {
    return vertices.computeIfAbsent(id, graph::vertex);
}
```

- **Dòng 59.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `GraphWalker.edges`

Các cạnh đi tiếp được từ đỉnh này.

*Ai gọi: [`CommonNeighbors.draw`](tu-vai-dinh.md#commonneighborsdraw), [`GraphWalker.oneEach`](#graphwalkeroneeach), [`GraphWalker.behind`](#graphwalkerbehind), [`PathSearch.edges`](#pathsearchedges), [`FusiformSearch.draw`](tu-vai-dinh.md#fusiformsearchdraw), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet) và 5 chỗ khác.*

```java 63
public List<Edge> edges(Object vertex, TraversalStep traversalStep) {
    return near(vertex, traversalStep, true).edges;
}
```

- **Dòng 64.** [`GraphWalker.near`](#graphwalkernear): Như `edges`, và cho biết có thiếu cạnh nào không.

### `GraphWalker.oneEach`

Như `edges`, nhưng có nhiều cạnh cùng dẫn tới một đỉnh thì chỉ lấy cạnh đầu tiên.

An gọi cho Bình 50 lần là 50 cạnh, nhưng tìm đường thì chỉ cần một.

*Ai gọi: [`PathSearch.edges`](#pathsearchedges).*

```java 68
public List<Edge> oneEach(Object vertex, TraversalStep traversalStep) {
    return single.computeIfAbsent(new Place(vertex, traversalStep, true), place -> {
        List<Edge> edges = edges(vertex, traversalStep);
        Set<Object> others = new HashSet<>();
        List<Edge> found = edges.stream()
                .filter(edge -> others.add(edge.other(vertex)))
                .toList();
        return found.size() == edges.size() ? edges : found;
    });
}
```

- **Dòng 69.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 70.** [`GraphWalker.edges`](#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này.
- **Dòng 72.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 73.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 74.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 75.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `GraphWalker.near`

Như `edges`, và cho biết có thiếu cạnh nào không.

- `forward`: false là hỏi ngược lại: từ những đỉnh nào, theo cạnh nào thì đi một bước tới được đỉnh này

*Ai gọi: [`GraphWalker.edges`](#graphwalkeredges), [`GraphWalker.neighbors`](#graphwalkerneighbors), [`PathSearch.measure`](#pathsearchmeasure), [`UnweightedPaths.shortest`](tu-vai-dinh.md#unweightedpathsshortest-2).*

```java 84
public Near near(Object vertex, TraversalStep traversalStep, boolean forward) {
    Place place = new Place(vertex, traversalStep, forward);
    Near known = seen.get(place);
    if (known == null) {
        known = forward ? ahead(vertex, traversalStep) : behind(vertex, traversalStep);
        seen.put(place, known);
        count(place, known);
    }
    return known;
}
```

- **Dòng 88.** Đọc một lần, lần sau lấy từ bảng nhớ.

### `GraphWalker.count`

*Ai gọi: [`GraphWalker.near`](#graphwalkernear).*

```java 95
private void count(Place place, Near near) {
    most += near.edges.size() + 1;
    if (most <= capacity) {
        return;
    }
    if (met == null) {
        met = new HashSet<>();
        seen.forEach(this::meet);
    } else {
        meet(place, near);
    }
    if (met.size() > capacity) {
        throw bad("Đã gặp hơn %d đỉnh, là giới hạn capacity. Hãy giảm số bước hoặc tăng giới hạn này", capacity);
    }
}
```

- **Dòng 97.** `if (most <= capacity) {`: `most` là số **nhiều nhất có thể**. Còn dưới giới hạn thì chắc chắn chưa vượt, khỏi tốn bộ nhớ đếm từng đỉnh.
- **Dòng 102.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `GraphWalker.meet`

*Ai gọi: [`GraphWalker.count`](#graphwalkercount).*

```java 111
private void meet(Place place, Near near) {
    met.add(place.vertex);
    near.edges.forEach(edge -> met.add(edge.other(place.vertex)));
}
```

- **Dòng 113.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `GraphWalker.neighbors`

Những đỉnh khác nằm cách đỉnh này đúng một bước.

*Ai gọi: [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`CommonNeighbors.weigh`](tu-vai-dinh.md#commonneighborsweigh), [`CommonNeighbors.common`](tu-vai-dinh.md#commonneighborscommon), [`CommonNeighbors.jaccard`](tu-vai-dinh.md#commonneighborsjaccard-2), [`FusiformSearch.run`](tu-vai-dinh.md#fusiformsearchrun), [`FusiformSearch.sharedNeighbors`](tu-vai-dinh.md#fusiformsearchsharedneighbors) và 2 chỗ khác.*

```java 117
public Set<Object> neighbors(Object vertex, TraversalStep traversalStep, boolean forward) {
    Set<Object> neighbors = new LinkedHashSet<>();
    near(vertex, traversalStep, forward).edges.forEach(edge -> neighbors.add(edge.other(vertex)));
    neighbors.remove(vertex);
    return neighbors;
}
```

### `GraphWalker.ahead`

*Ai gọi: [`GraphWalker.near`](#graphwalkernear).*

```java 124
private Near ahead(Object vertex, TraversalStep traversalStep) {
    List<Edge> edges = read(
            vertex,
            traversalStep.edges,
            traversalStep.vertices,
            traversalStep.direction,
            Math.max(traversalStep.maxDegree, traversalStep.skipDegree));
    if (traversalStep.skipDegree > 0 && edges.size() >= traversalStep.skipDegree) {
        return new Near(List.of(), true);
    }
    boolean whole = edges.size() < traversalStep.maxDegree;
    if (edges.size() > traversalStep.maxDegree) {
        edges = edges.subList(0, (int) traversalStep.maxDegree);
    }
    return new Near(
            edges.size() > traversalStep.sample ? sample(vertex, edges, (int) traversalStep.sample) : edges, whole);
}
```

- **Dòng 130.** Phải đọc đủ để biết đỉnh có vượt `skip_degree` không. `max` của `Math`: lấy số lớn hơn.
- **Dòng 132.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 136.** `subList` của `List`: một khúc của danh sách, chưa chép ra.
- **Dòng 139.** [`GraphWalker.sample`](#graphwalkersample): Chọn ngẫu nhiên, nhưng lần nào chạy cũng chọn như nhau để cùng dữ liệu thì cùng kết quả.

### `GraphWalker.behind`

Đi lùi: "ai bước một bước là tới đây". Khó hơn đi tới, vì điều kiện `skip_degree` là của đỉnh **bên kia**.

*Ai gọi: [`GraphWalker.near`](#graphwalkernear).*

```java 142
private Near behind(Object vertex, TraversalStep traversalStep) {
    // Điều kiện về đỉnh là của nơi bước tới, tức là chính đỉnh này. Nơi xuất phát thì đỉnh nào cũng được.
    if (!traversalStep.vertices.isEmpty() && !matches(vertex(vertex), traversalStep.vertices)) {
        return new Near(List.of(), true);
    }
    List<Edge> edges = read(
            vertex,
            traversalStep.edges,
            List.of(),
            TraversalStep.opposite(traversalStep.direction),
            traversalStep.maxDegree);
    boolean whole = edges.size() < traversalStep.maxDegree;
    if (traversalStep.skipDegree > 0) {
        edges = edges.stream()
                .filter(edge -> !edges(edge.other(vertex), traversalStep).isEmpty())
                .toList();
    }
    return new Near(edges, whole);
}
```

### `GraphWalker.read`

- `others`: điều kiện của đỉnh ở đầu bên kia, rỗng là đỉnh nào cũng được

*Ai gọi: [`GraphWalker.ahead`](#graphwalkerahead), [`GraphWalker.behind`](#graphwalkerbehind).*

```java 163
private List<Edge> read(Object vertex, List<Filter> wanted, List<Filter> others, Direction direction, long most) {
    boolean everyLabel = wanted.stream().anyMatch(filter -> filter.labels().isEmpty());
    List<String> labels = everyLabel
            ? List.of()
            : wanted.stream()
                    .map(Filter::labels)
                    .flatMap(Collection::stream)
                    .distinct()
                    .toList();
    List<Edge> found = new ArrayList<>();
    Set<EdgeId> loops = new HashSet<>();
    try (Stream<Edge> edges = graph.edges(vertex, direction, labels)) {
        Iterator<Edge> rest = edges.iterator();
        while (found.size() < most && rest.hasNext()) {
            Edge edge = rest.next();
            // Cạnh nối đỉnh với chính nó gặp hai lần khi đi cả hai chiều.
            boolean again = edge.source().equals(edge.target()) && !loops.add(edge.id());
            if (!again
                    && matches(edge, wanted)
                    && (others.isEmpty() || matches(vertex(edge.other(vertex)), others))) {
                found.add(edge);
            }
        }
    }
    return found;
}
```

- **Dòng 164.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 168.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 169.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 170.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 174.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 176.** `while (found.size() < most && rest.hasNext()) {`: Kiểm đủ chưa **trước** khi đọc tiếp, để không đọc thừa cạnh nào.

### `GraphWalker.matches`

*Ai gọi: [`GraphWalker.behind`](#graphwalkerbehind), [`GraphWalker.read`](#graphwalkerread).*

```java 190
private boolean matches(Element element, List<Filter> filters) {
    return filters.stream()
            .anyMatch(filter -> (filter.labels().isEmpty()
                            || filter.labels().contains(element.label()))
                    && filter.conditions().stream().allMatch(condition -> graph.matches(element, condition)));
}
```

- **Dòng 193.** [`Element.label`](../graphdata/kieu.md#elementjava): Tên loại.
- **Dòng 194.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.

### `GraphWalker.sample`

Chọn ngẫu nhiên, nhưng lần nào chạy cũng chọn như nhau để cùng dữ liệu thì cùng kết quả.

*Ai gọi: [`GraphWalker.ahead`](#graphwalkerahead).*

```java 198
private static List<Edge> sample(Object vertex, List<Edge> edges, int size) {
    SplittableRandom random =
            new SplittableRandom(Values.show(vertex).toString().hashCode());
    List<Edge> chosen = new ArrayList<>(size);
    for (int i = 0; chosen.size() < size; i++) {
        if (random.nextInt(edges.size() - i) < size - chosen.size()) {
            chosen.add(edges.get(i));
        }
    }
    return chosen;
}
```

- **Dòng 200.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.
- **Dòng 203.** Chọn đúng `size` cạnh, cạnh nào cũng có cơ hội như nhau, và chỉ đi qua danh sách một lần. Tên: *selection sampling*.

### `GraphWalker.graph`

```java 32
private final LimitedGraphSession graph;
```

- **Dòng 32.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `GraphWalker.capacity`

```java 33
private final long capacity;
```

### `GraphWalker.seen`

```java 34
private final Map<Place, Near> seen = new HashMap<>();
```

### `GraphWalker.single`

```java 35
private final Map<Place, List<Edge>> single = new HashMap<>();
```

### `GraphWalker.vertices`

```java 36
private final Map<Object, Vertex> vertices = new HashMap<>();
```

### `GraphWalker.most`

```java 38
private long most;
```

### `GraphWalker.met`

```java 40
private Set<Object> met;
```

### `GraphWalker.GraphWalker`

```java 43
GraphWalker(LimitedGraphSession graph, long capacity) {
    this.graph = graph;
    this.capacity = capacity;
}
```

- **Dòng 44.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

## `LocalAlgorithm.java`

*Interface, 16 dòng, `algorithm/oltp/engine/LocalAlgorithm.java`.*

Một thuật toán đi từ vài đỉnh, đọc đồ thị tới đâu tính tới đó.

Mẫu *Strategy*: mỗi thuật toán là một hàm nhận [`GraphWalker`](#graphwalkerjava) và [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), trả về [`TraversalResult`](#traversalresultjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava).

### Khai báo

```java 7
@FunctionalInterface
public interface LocalAlgorithm {
    TraversalResult run(GraphWalker graphWalker, AlgorithmParameters algorithmParameters);
```

- **Dòng 7.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 8.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 9.** `run`. Ai gọi: [`LocalAlgorithms.find`](#localalgorithmsfind).

### `LocalAlgorithm.Group`

Những thuật toán gần giống nhau được viết chung một lớp.

Một lớp cho nhiều thuật toán cùng họ. Spring tìm thấy mọi lớp như vậy và [`LocalAlgorithms`](#localalgorithmsjava) gom lại.

```java 12
interface Group {
    /** Tên trong địa chỉ web → thuật toán. */
    Map<String, LocalAlgorithm> algorithms();
}
```

- **Dòng 14.** `algorithms`. Người làm: [`CommonNeighbors.algorithms`](tu-vai-dinh.md#commonneighborsalgorithms), [`Neighborhood.algorithms`](tu-vai-dinh.md#neighborhoodalgorithms), [`NeighborhoodSize.algorithms`](tu-vai-dinh.md#neighborhoodsizealgorithms), [`PatternPaths.algorithms`](tu-vai-dinh.md#patternpathsalgorithms), [`PersonalizedRanking.algorithms`](tu-vai-dinh.md#personalizedrankingalgorithms) và 4 lớp khác. Ai gọi: [`LocalAlgorithms`](#localalgorithms-tạo).

## `LocalAlgorithms.java`

*Bean, 39 dòng, `algorithm/oltp/engine/LocalAlgorithms.java`.*

Mọi thuật toán đi từ vài đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava).

### Khai báo

```java 13
@Component
public class LocalAlgorithms {
    private final Map<String, LocalAlgorithm> algorithms = new HashMap<>();
```

- **Dòng 13.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 15.** `algorithms`: bảng tra từ khóa ra giá trị.

### `LocalAlgorithms (tạo)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 17
LocalAlgorithms(List<LocalAlgorithm.Group> groups) {
    groups.forEach(group -> algorithms.putAll(group.algorithms()));
}
```

- **Dòng 18.** [`LocalAlgorithm.Group.algorithms`](#localalgorithmgroup): Tên trong địa chỉ web → thuật toán.

### `LocalAlgorithms.check`

*Ai gọi: [`AlgorithmService.run`](dich-vu.md#algorithmservicerun), [`LocalAlgorithms.find`](#localalgorithmsfind).*

```java 21
public void check(String name) {
    if (!algorithms.containsKey(name)) {
        throw missing("Không có thuật toán '%s'", name);
    }
}
```

### `LocalAlgorithms.run`

Kết quả ở dạng giao diện đọc được.

*Ai gọi: [`AlgorithmService.run`](dich-vu.md#algorithmservicerun).*

```java 28
public Map<String, Object> run(LimitedGraphSession graph, String name, Map<String, Object> values) {
    return find(graph, name, values).show(graph);
}
```

- **Dòng 29.** [`TraversalResult.show`](#traversalresultshow): Dạng giao diện đọc được.

### `LocalAlgorithms.find`

*Ai gọi: [`LocalAlgorithms.run`](#localalgorithmsrun). Kiểm thử gọi thẳng: `LocalAlgorithmsTest`, `SpeedCheck`.*

```java 32
public TraversalResult find(LimitedGraphSession graph, String name, Map<String, Object> values) {
    check(name);
    AlgorithmParameters algorithmParameters = new AlgorithmParameters(graph, values);
    return algorithms
            .get(name)
            .run(new GraphWalker(graph, algorithmParameters.limit("capacity")), algorithmParameters);
}
```

- **Dòng 37.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.

## `PathCollector.java`

*Lớp, 26 dòng, `algorithm/oltp/engine/PathCollector.java`.*

Gom các đường tìm được cho tới khi đủ.

### Khai báo

```java 4
public final class PathCollector {
    public final TraversalResult result = new TraversalResult();
    private final long limit;
```

- **Dòng 5.** `result`: [`TraversalResult`](#traversalresultjava). Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm.

### `PathCollector (tạo)`

- `limit`: số đường người dùng muốn lấy; dù thế nào cũng không vượt quá số kết quả máy chủ cho phép

*Ai gọi: [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`RingsAndRays.rings`](tu-vai-dinh.md#ringsandraysrings), [`RingsAndRays.rays`](tu-vai-dinh.md#ringsandraysrays), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.shortest`](tu-vai-dinh.md#unweightedpathsshortest) và 3 chỗ khác.*

```java 9
public PathCollector(GraphWalker graphWalker, long limit) {
    this.limit = Math.min(limit, graphWalker.results());
}
```

- **Dòng 10.** `min` của `Math`: lấy số nhỏ hơn. [`GraphWalker.results`](#graphwalkerresults): Số kết quả tối đa được trả về.

### `PathCollector.add`

Trả về false khi đã đủ.

*Ai gọi: [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`RingsAndRays.rings`](tu-vai-dinh.md#ringsandraysrings), [`RingsAndRays.rays`](tu-vai-dinh.md#ringsandraysrays), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.all`](tu-vai-dinh.md#unweightedpathsall) và 2 chỗ khác.*

```java 14
public boolean add(TraversedPath path) {
    result.path(path);
    return !full();
}
```

- **Dòng 16.** `return !full();`: Trả về "còn muốn nữa không". Cùng quy ước với cả module [`query`](../query.md).

### `PathCollector.full`

*Ai gọi: [`PathCollector.add`](#pathcollectoradd), [`PathCollector.result`](#pathcollectorresult), [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`UnweightedPaths.betweenGroups`](tu-vai-dinh.md#unweightedpathsbetweengroups).*

```java 19
public boolean full() {
    return result.paths().size() >= limit;
}
```

### `PathCollector.result`

*Ai gọi: [`PatternPaths.fromSources`](tu-vai-dinh.md#patternpathsfromsources), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`RingsAndRays.rings`](tu-vai-dinh.md#ringsandraysrings), [`RingsAndRays.rays`](tu-vai-dinh.md#ringsandraysrays), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.shortest`](tu-vai-dinh.md#unweightedpathsshortest) và 3 chỗ khác.*

```java 23
public TraversalResult result() {
    return result.with("limit_reached", full());
}
```

- **Dòng 24.** [`TraversalResult.with`](#traversalresultwith): Thêm một giá trị vào câu trả lời.

## `PathSearch.java`

*Lớp, 268 dòng, `algorithm/oltp/engine/PathSearch.java`.*

Tìm mọi đường từ một đỉnh, đi qua lần lượt từng chặng, đường ít cạnh ra trước. Mỗi vòng chỉ tìm những đường có đúng một số cạnh rồi mới tăng lên (Iterative Deepening), nên không phải giữ các đường dở dang trong bộ nhớ.

Một đường là một dãy đỉnh. Có nhiều cạnh cùng nối hai đỉnh liền nhau thì vẫn là một đường, và một trong các cạnh đó làm đại diện. Muốn mỗi cạnh là một đường riêng thì gọi `eachEdge`.

Tìm mọi đường giữa hai nhóm đỉnh, mỗi chặng theo một luật. Ba ý khó nhất của phần này nằm ở đây:

**1. Tìm đường ngắn trước mà không tốn bộ nhớ.** Tìm hết đường dài 1, rồi làm lại từ đầu tìm đường dài 2, rồi 3… Nghe phí, nhưng số nhánh ở tầng cuối nhiều hơn mọi tầng trước cộng lại, nên phần làm lại không đáng kể. Tên: *Iterative Deepening*.

**2. Loang ngược từ đích trước.** Biết sẵn "từ đây còn ít nhất mấy bước tới đích" thì gặp nhánh vô vọng là bỏ ngay ([`PathSearch.promising`](#pathsearchpromising)).

**3. Một bước có thể thuộc hai chặng.** Mẫu "1 đến 3 lần quen, rồi 1 đến 2 lần quen": bước thứ hai thuộc chặng nào? Cả hai đều được. Giữ mọi khả năng cùng lúc ([`PathSearch.moves`](#pathsearchmoves)), để mỗi đường chỉ ra một lần.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 22
public final class PathSearch {
```

- **Dòng 47.** `BEGIN`: danh sách có thứ tự.
- **Dòng 49.** `graphWalker`: [`GraphWalker`](#graphwalkerjava). Đi từng bước trong đồ thị.
- **Dòng 51.** `ends`: tập hợp không trùng.

### `PathSearch.Leg`

Một chặng: đi `step` từ 1 đến `most` lần.

```java 24
public record Leg(TraversalStep step, int most) {}
```

### `PathSearch.Rule`

Đường đi có được quay lại chỗ đã qua không.

```java 27
public enum Rule {
    /** Không đỉnh nào lặp lại. */
    SIMPLE,
    /** Đỉnh và cạnh đều lặp lại được. */
    LOOSE
}
```

- **Dòng 27.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 31.** `LOOSE`: Cho đi vòng lại. Dùng cho mẫu có vòng khép kín.

### `PathSearch.State`

Đang ở chặng nào và đã đi được mấy lần của chặng đó.

```java 35
private record State(int leg, int times) {}
```

### `PathSearch.Move`

Sang một đỉnh kề.

- `states`: tới đó thì có thể đang ở những trạng thái nào
- `edges`: với từng trạng thái, một cạnh đưa tới trạng thái đó

```java 43
private record Move(Object vertex, List<State> states, List<Edge> edges) {}
```

### `PathSearch.Place`

```java 45
private record Place(Object vertex, int leg) {}
```

### `PathSearch (tạo)`

- `ends`: những đỉnh được phép dừng lại, null là đỉnh nào cũng được

*Ai gọi: [`PatternPaths.findFrom`](tu-vai-dinh.md#patternpathsfindfrom), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`RingsAndRays.route`](tu-vai-dinh.md#ringsandraysroute), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.all`](tu-vai-dinh.md#unweightedpathsall) và 1 chỗ khác.*

```java 70
public PathSearch(GraphWalker graphWalker, Object start, Set<Object> ends, List<Leg> legs, Rule rule) {
    this.graphWalker = graphWalker;
    this.start = start;
    this.ends = ends;
    this.legs = legs;
    this.rule = rule;
    used.add(start);
}
```

### `PathSearch.eachEdge`

Hai đường qua cùng các đỉnh nhưng khác cạnh thì tính là hai đường.

*Ai gọi: [`PatternPaths.findFrom`](tu-vai-dinh.md#patternpathsfindfrom), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints).*

```java 80
public PathSearch eachEdge() {
    eachEdge = true;
    return this;
}
```

### `PathSearch.find`

Đưa từng đường cho `found`, dừng khi nó trả về false.

- `longest`: số cạnh nhiều nhất của một đường
- `nearest`: chỉ lấy những đường ít cạnh nhất

*Ai gọi: [`PatternPaths.findFrom`](tu-vai-dinh.md#patternpathsfindfrom), [`PatternPaths.toTargets`](tu-vai-dinh.md#patternpathstotargets), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`RingsAndRays.rings`](tu-vai-dinh.md#ringsandraysrings), [`RingsAndRays.rays`](tu-vai-dinh.md#ringsandraysrays), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints) và 2 chỗ khác.*

```java 91
public boolean find(int longest, boolean nearest, Predicate<TraversedPath> found) {
    int most = (int) Math.min(longest, legs.stream().mapToLong(Leg::most).sum());
    measure(most);
    boolean[] any = {false};
    cut = true;
    for (int length = legs.size(); length <= most && cut && !(nearest && any[0]); length++) {
        cut = false;
        boolean more = walk(start, BEGIN, length, traversedPath -> {
            any[0] = true;
            return found.test(traversedPath);
        });
        if (!more) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 92.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.
- **Dòng 93.** [`PathSearch.measure`](#pathsearchmeasure): Loang ngược từ đích, tới nửa quãng đường.
- **Dòng 97.** `cut = false;`: Vòng này không nhánh nào bị dừng vì hết độ dài thì đi dài hơn cũng vô ích, và vòng lặp kết thúc sớm.
- **Dòng 99.** `any[0] = true;`: Đã có đường ở độ dài này. Nếu chỉ cần đường ngắn nhất thì vòng `for` dừng sau độ dài này.

### `PathSearch.measure`

Loang ngược từ đích, tới nửa quãng đường. Nửa đầu cứ đi, nửa sau thì biết ngay nhánh nào không thể tới đích để bỏ; nhờ vậy số chỗ phải xem ít hơn nhiều so với chỉ đi từ một đầu.

*Ai gọi: [`PathSearch.find`](#pathsearchfind).*

```java 113
private void measure(int most) {
    if (ends == null) {
        return;
    }
    measured = Math.ceilDiv(most, 2);
    List<Place> layer =
            ends.stream().map(end -> new Place(end, legs.size() - 1)).toList();
    layer.forEach(place -> toEnd.put(place, 0));
    for (int steps = 1; steps <= measured; steps++) {
        if (layer.isEmpty()) {
            // Đã loang hết. Nơi nào chưa gặp thì không bao giờ tới được đích.
            measured = Integer.MAX_VALUE;
            return;
        }
        List<Place> next = new ArrayList<>();
        for (Place place : layer) {
            Leg leg = legs.get(place.leg);
            GraphWalker.Near near = graphWalker.near(place.vertex, leg.step, false);
            if (!near.whole()) {
                // Không thấy hết cạnh tới đỉnh này, nên từ đây trở đi không dám nói nhánh nào là vô ích.
                measured = steps - 1;
                return;
            }
            for (Edge edge : near.edges()) {
                Object before = edge.other(place.vertex);
                if (leg.most > 1) {
                    reach(new Place(before, place.leg), steps, next);
                }
                if (place.leg > 0) {
                    reach(new Place(before, place.leg - 1), steps, next);
                }
            }
        }
        layer = next;
    }
}
```

- **Dòng 117.** `measured = Math.ceilDiv(most, 2);`: Loang ngược tới nửa đường là lợi nhất. Loang hết thì phần loang lại tốn như phần tìm. `ceilDiv` của `Math`: chia rồi làm tròn lên.
- **Dòng 128.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 130.** [`GraphWalker.near`](#graphwalkernear): Như `edges`, và cho biết có thiếu cạnh nào không.
- **Dòng 133.** `measured = steps - 1;`: Có đỉnh không thấy hết cạnh, nên những gì biết từ đây trở đi không chắc nữa.
- **Dòng 137.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.

### `PathSearch.reach`

*Ai gọi: [`PathSearch.measure`](#pathsearchmeasure).*

```java 150
private void reach(Place place, int steps, List<Place> next) {
    if (toEnd.putIfAbsent(place, steps) == null) {
        next.add(place);
    }
}
```

- **Dòng 151.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.

### `PathSearch.walk`

*Ai gọi: [`PathSearch.find`](#pathsearchfind).*

```java 156
private boolean walk(Object vertex, List<State> states, int left, Predicate<TraversedPath> found) {
    for (Move move : moves(vertex, states)) {
        graphWalker.step();
        if (!promising(move.vertex, move.states, left - 1)) {
            continue;
        }
        if (rule == Rule.SIMPLE && !used.add(move.vertex)) {
            continue;
        }
        path.add(move);
        cut |= left == 1;
        boolean more = left == 1 ? found.test(trail()) : walk(move.vertex, move.states, left - 1, found);
        path.removeLast();
        if (rule == Rule.SIMPLE) {
            used.remove(move.vertex);
        }
        if (!more) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 158.** [`GraphWalker.step`](#graphwalkerstep): Tính một bước trong bộ nhớ, để vòng lặp nào cũng dừng được khi hết giờ.
- **Dòng 159.** [`PathSearch.promising`](#pathsearchpromising): Từ đây có thể tới đích sau đúng chừng này bước nữa không.
- **Dòng 160.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 167.** [`PathSearch.trail`](#pathsearchtrail): Đường vừa đi xong.
- **Dòng 168.** `path.removeLast();`: Đi sâu xong một nhánh thì dọn dấu vết rồi thử nhánh kế. Cặp "thêm vào, gọi tiếp, bỏ ra" là khuôn của mọi thuật toán *backtracking*. `removeLast` của `List`: bỏ và trả về phần tử cuối.

### `PathSearch.promising`

Từ đây có thể tới đích sau đúng chừng này bước nữa không. Trả về true cả khi chưa biết.

*Ai gọi: [`PathSearch.walk`](#pathsearchwalk).*

```java 180
private boolean promising(Object vertex, List<State> states, int left) {
    if (left == 0 && states.stream().noneMatch(this::last)) {
        cut = true;
        return false;
    }
    if (ends == null || left > measured) {
        return true;
    }
    for (State state : states) {
        Integer steps = toEnd.get(new Place(vertex, state.leg));
        if (steps != null && steps <= left) {
            return true;
        }
        cut |= steps != null || measured < Integer.MAX_VALUE;
    }
    return false;
}
```

- **Dòng 181.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `PathSearch.last`

*Ai gọi: [`PathSearch.promising`](#pathsearchpromising), [`PathSearch.trail`](#pathsearchtrail).*

```java 198
private boolean last(State state) {
    return state.leg == legs.size() - 1;
}
```

### `PathSearch.moves`

*Ai gọi: [`PathSearch.walk`](#pathsearchwalk).*

```java 202
private Collection<Move> moves(Object vertex, List<State> states) {
    List<State> next = states.stream().flatMap(this::next).distinct().toList();
    if (next.size() == 1) {
        return edges(vertex, next.getFirst()).stream()
                .map(edge -> new Move(edge.other(vertex), next, List.of(edge)))
                .toList();
    }
    // Đi một bước có thể hợp với cả chặng này lẫn chặng sau. Gộp lại để mỗi đường chỉ ra một lần.
    Map<Object, Move> moves = new LinkedHashMap<>();
    for (State state : next) {
        for (Edge edge : edges(vertex, state)) {
            Move move = moves.computeIfAbsent(
                    eachEdge ? edge.id() : edge.other(vertex),
                    any -> new Move(edge.other(vertex), new ArrayList<>(1), new ArrayList<>(1)));
            move.states.add(state);
            move.edges.add(edge);
        }
    }
    return moves.values();
}
```

- **Dòng 205.** `getFirst` của `List`: phần tử đầu.
- **Dòng 215.** Cùng một đỉnh đích nhưng nhiều trạng thái thì gộp vào một `Move`.

### `PathSearch.edges`

*Ai gọi: [`PathSearch.moves`](#pathsearchmoves).*

```java 223
private List<Edge> edges(Object vertex, State next) {
    TraversalStep traversalStep = legs.get(next.leg).step;
    return eachEdge ? graphWalker.edges(vertex, traversalStep) : graphWalker.oneEach(vertex, traversalStep);
}
```

- **Dòng 225.** [`GraphWalker.edges`](#graphwalkeredges): Các cạnh đi tiếp được từ đỉnh này. [`GraphWalker.oneEach`](#graphwalkeroneeach): Như `edges`, nhưng có nhiều cạnh cùng dẫn tới một đỉnh thì chỉ lấy cạnh đầu tiên.

### `PathSearch.next`

*Ai gọi: [`PathSearch.moves`](#pathsearchmoves), [`PathSearch.trail`](#pathsearchtrail).*

```java 228
private Stream<State> next(State state) {
    Stream<State> again = state.leg >= 0 && state.times < legs.get(state.leg).most
            ? Stream.of(new State(state.leg, state.times + 1))
            : Stream.empty();
    Stream<State> onward = state.leg + 1 < legs.size() ? Stream.of(new State(state.leg + 1, 1)) : Stream.empty();
    return Stream.concat(again, onward);
}
```

- **Dòng 230.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 233.** `concat` của `Stream`: nối hai dòng phần tử.

### `PathSearch.trail`

Đường vừa đi xong. Nếu có bước hợp với nhiều chặng thì lần ngược từ cuối lên, để mỗi bước lấy đúng cạnh của chặng nó thuộc về.

*Ai gọi: [`PathSearch.walk`](#pathsearchwalk).*

```java 240
private TraversedPath trail() {
    if (path.stream().allMatch(move -> move.states.size() == 1)) {
        return new TraversedPath(
                start, path.stream().map(move -> move.edges.getFirst()).toList());
    }
    List<Edge> edges = new ArrayList<>(path.size());
    State at = path.getLast().states.stream().filter(this::last).findFirst().orElseThrow();
    for (int i = path.size() - 1; i >= 0; i--) {
        Move move = path.get(i);
        edges.add(move.edges.get(move.states.indexOf(at)));
        State after = at;
        at = (i == 0 ? BEGIN : path.get(i - 1).states)
                .stream()
                        .filter(state -> next(state).anyMatch(after::equals))
                        .findFirst()
                        .orElseThrow();
    }
    return new TraversedPath(start, edges.reversed());
}
```

- **Dòng 246.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `getLast` của `List`: phần tử cuối.
- **Dòng 249.** `edges.add(move.edges.get(move.states.indexOf(at)));`: Lần ngược để chọn cho mỗi bước một chặng hợp lệ, vì lúc đi tới đã giữ mọi khả năng.
- **Dòng 257.** `reversed` của `List`: nhìn danh sách theo chiều ngược lại.

### `PathSearch.repeat`

Một chặng duy nhất: đi `step` tối đa `most` lần.

*Ai gọi: [`RingsAndRays.route`](tu-vai-dinh.md#ringsandraysroute), [`UnweightedPaths.all`](tu-vai-dinh.md#unweightedpathsall), [`UnweightedPaths.betweenGroups`](tu-vai-dinh.md#unweightedpathsbetweengroups).*

```java 261
public static List<Leg> repeat(TraversalStep traversalStep, int most) {
    return List.of(new Leg(traversalStep, most));
}
```

### `PathSearch.only`

*Ai gọi: [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints), [`UnweightedPaths.all`](tu-vai-dinh.md#unweightedpathsall), [`UnweightedPaths.betweenGroups`](tu-vai-dinh.md#unweightedpathsbetweengroups).*

```java 265
public static Set<Object> only(Object vertex) {
    return Set.of(vertex);
}
```

- **Dòng 266.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `PathSearch.BEGIN`

```java 47
private static final List<State> BEGIN = List.of(new State(-1, 1));
```

- **Dòng 47.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `PathSearch.graphWalker`

```java 49
private final GraphWalker graphWalker;
```

### `PathSearch.start`

```java 50
private final Object start;
```

### `PathSearch.ends`

```java 51
private final Set<Object> ends;
```

### `PathSearch.legs`

```java 52
private final List<Leg> legs;
```

### `PathSearch.rule`

```java 53
private final Rule rule;
```

### `PathSearch.eachEdge`

```java 54
private boolean eachEdge;
```

### `PathSearch.toEnd`

```java 60
private final Map<Place, Integer> toEnd = new HashMap<>();
```

### `PathSearch.measured`

```java 62
private int measured;
```

### `PathSearch.path`

```java 64
private final List<Move> path = new ArrayList<>();
```

### `PathSearch.used`

```java 65
private final Set<Object> used = new HashSet<>();
```

### `PathSearch.cut`

```java 67
private boolean cut;
```

## `TraversalResult.java`

*Lớp, 119 dòng, `algorithm/oltp/engine/TraversalResult.java`.*

Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm.

Mẫu *Builder*: gọi nối nhau `new TraversalResult().vertex(a).edges(b).with("found", c)`, vì hàm nào cũng `return this`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`DrawableGraph`](../execution/hop-dong.md#drawablegraphjava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 18
public final class TraversalResult {
    /** Thứ tự của ID: số trước, số bé đứng trước số lớn, rồi mới tới chữ. */
    private static final Comparator<Object> BY_ID = Comparator.<Object>comparingInt(id -> id instanceof Number ? 0 : 1)
            .thenComparingLong(id -> id instanceof Number number ? number.longValue() : 0)
            .thenComparing(TraversalResult::text);

    private final Set<Object> vertices = new LinkedHashSet<>();
    private final Map<EdgeId, Edge> edges = new LinkedHashMap<>();
    private final List<TraversedPath> paths = new ArrayList<>();
    private final Map<String, Object> values = new LinkedHashMap<>();
```

- **Dòng 20.** `private static final Comparator<Object> BY_ID`: Hai đỉnh bằng điểm thì phải có luật chọn cố định, nếu không mỗi lần chạy ra một thứ tự. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 21.** `thenComparingLong` của `Comparator`: bằng nhau thì so tiếp số này. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 22.** `thenComparing` của `Comparator`: bằng nhau thì so tiếp giá trị này.
- **Dòng 24.** `vertices`: tập hợp không trùng.
- **Dòng 25.** `edges`: bảng tra từ khóa ra giá trị.
- **Dòng 26.** `paths`: danh sách có thứ tự.

### `TraversalResult.vertex`

*Ai gọi: [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`TraversalResult.path`](#traversalresultpath), [`FusiformSearch.describe`](tu-vai-dinh.md#fusiformsearchdescribe), [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`Neighborhood.kNeighbor`](tu-vai-dinh.md#neighborhoodkneighbor), [`NeighborhoodSize.count`](tu-vai-dinh.md#neighborhoodsizecount) và 6 chỗ khác.*

```java 29
public TraversalResult vertex(Object id) {
    vertices.add(id);
    return this;
}
```

### `TraversalResult.vertices`

*Ai gọi: [`CommonNeighbors.draw`](tu-vai-dinh.md#commonneighborsdraw), [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`Neighborhood.kNeighbor`](tu-vai-dinh.md#neighborhoodkneighbor), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal) và 5 chỗ khác.*

```java 34
public TraversalResult vertices(Collection<?> ids) {
    vertices.addAll(ids);
    return this;
}
```

### `TraversalResult.edge`

*Ai gọi: [`CommonNeighbors.draw`](tu-vai-dinh.md#commonneighborsdraw), [`TraversalResult.edges`](#traversalresultedges), [`FusiformSearch.draw`](tu-vai-dinh.md#fusiformsearchdraw), [`Neighborhood.kNeighbor`](tu-vai-dinh.md#neighborhoodkneighbor), [`Neighborhood.egonet`](tu-vai-dinh.md#neighborhoodegonet).*

```java 39
public TraversalResult edge(Edge edge) {
    edges.put(edge.id(), edge);
    return this;
}
```

### `TraversalResult.edges`

*Ai gọi: [`TraversalResult.path`](#traversalresultpath), [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints).*

```java 44
public TraversalResult edges(Collection<Edge> some) {
    some.forEach(this::edge);
    return this;
}
```

### `TraversalResult.path`

*Ai gọi: [`PathCollector.add`](#pathcollectoradd), [`Neighborhood.kOut`](tu-vai-dinh.md#neighborhoodkout), [`Neighborhood.addPaths`](tu-vai-dinh.md#neighborhoodaddpaths), [`WeightedPaths.toOne`](tu-vai-dinh.md#weightedpathstoone), [`WeightedPaths.toAll`](tu-vai-dinh.md#weightedpathstoall).*

```java 49
public TraversalResult path(TraversedPath path) {
    paths.add(path);
    return vertex(path.start()).edges(path.edges());
}
```

### `TraversalResult.with`

Thêm một giá trị vào câu trả lời. Trong đó có thể có ID đỉnh, nằm trong List hay Map cũng được.

*Ai gọi: [`CommonNeighbors.same`](tu-vai-dinh.md#commonneighborssame), [`CommonNeighbors.batch`](tu-vai-dinh.md#commonneighborsbatch), [`CommonNeighbors.jaccard`](tu-vai-dinh.md#commonneighborsjaccard), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`CommonNeighbors.weigh`](tu-vai-dinh.md#commonneighborsweigh), [`PathCollector.result`](#pathcollectorresult) và 12 chỗ khác.*

```java 55
public TraversalResult with(String name, Object value) {
    values.put(name, value);
    return this;
}
```

### `TraversalResult.vertices (2)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 60
public Set<Object> vertices() {
    return vertices;
}
```

### `TraversalResult.paths`

*Ai gọi: [`PathCollector.full`](#pathcollectorfull), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints). Kiểm thử gọi thẳng: `LocalAlgorithmsTest`.*

```java 64
public List<TraversedPath> paths() {
    return paths;
}
```

### `TraversalResult.edges (2)`

*Kiểm thử gọi thẳng: `LocalAlgorithmsTest`.*

```java 68
public Collection<Edge> edges() {
    return edges.values();
}
```

### `TraversalResult.value`

*Ai gọi: [`WeightedPaths.toOne`](tu-vai-dinh.md#weightedpathstoone). Kiểm thử gọi thẳng: `LocalAlgorithmsTest`.*

```java 72
public Object value(String name) {
    return values.get(name);
}
```

### `TraversalResult.show`

Dạng giao diện đọc được.

*Ai gọi: [`LocalAlgorithms.run`](#localalgorithmsrun).*

```java 77
public Map<String, Object> show(LimitedGraphSession graph) {
    DrawableGraph drawableGraph = graph.picture();
    // Cạnh kéo theo hai đầu của nó. Đã không đủ chỗ cho cạnh thì không thêm các đỉnh đứng rời nữa.
    if (edges.values().stream().allMatch(drawableGraph::add)) {
        vertices.stream().allMatch(drawableGraph::addVertex);
    }
    drawableGraph.connect();
    Map<String, Object> view = new LinkedHashMap<>(drawableGraph.show());
    if (!paths.isEmpty()) {
        view.put("paths", show(paths.stream().map(TraversedPath::vertices).toList()));
    }
    values.forEach((name, value) -> view.put(name, show(value)));
    return view;
}
```

- **Dòng 78.** [`LimitedGraphSession.picture`](../execution/hop-dong.md#limitedgraphsessionpicture): Hình trống, để thêm dần đỉnh và cạnh.
- **Dòng 80.** `if (edges.values().stream().allMatch(drawableGraph::add)) {`: `allMatch` dừng ở lần `add` đầu tiên trả về false, tức là khi hình đã đầy.
- **Dòng 81.** [`DrawableGraph.addVertex`](../execution/hop-dong.md#drawablegraphaddvertex): Thêm đỉnh có ID này, nếu còn.
- **Dòng 83.** [`DrawableGraph.connect`](../execution/hop-dong.md#drawablegraphconnect): Đỉnh nào trong hình chưa có cạnh thì thêm những cạnh nối nó với các đỉnh khác trong hình, để hình không phải là các chấm rời rạc.
- **Dòng 84.** [`DrawableGraph.show`](../execution/hop-dong.md#drawablegraphshow): Dạng giao diện đọc được.
- **Dòng 86.** [`TraversedPath.vertices`](#traversedpathvertices): Mọi đỉnh trên đường, theo thứ tự đi qua.

### `TraversalResult.top`

Những đỉnh có điểm cao nhất, cao đứng trước. Bằng điểm thì xếp theo ID để lần nào chạy cũng như nhau.

*Ai gọi: [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`FusiformSearch.mostSimilar`](tu-vai-dinh.md#fusiformsearchmostsimilar), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal), [`PersonalizedRanking.byLayer`](tu-vai-dinh.md#personalizedrankingbylayer).*

```java 93
public static Map<Object, Double> top(Map<Object, Double> scores, long limit) {
    Map<Object, Double> top = new LinkedHashMap<>();
    scores.entrySet().stream()
            .sorted(Map.Entry.<Object, Double>comparingByValue(Comparator.reverseOrder())
                    .thenComparing(Map.Entry::getKey, BY_ID))
            .limit(limit)
            .forEach(entry -> top.put(entry.getKey(), entry.getValue()));
    return top;
}
```

- **Dòng 95.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 96.** `sorted` của `Stream`: sắp thứ tự.
- **Dòng 98.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 99.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `TraversalResult.text`

*Ai gọi: [`TraversalResult`](#traversalresultjava), [`TraversalResult.show`](#traversalresultshow-2).*

```java 103
static String text(Object id) {
    return Values.show(id).toString();
}
```

- **Dòng 104.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

### `TraversalResult.show (2)`

*Ai gọi: [`TraversalResult.show`](#traversalresultshow).*

```java 107
private static Object show(Object value) {
    return switch (value) {
        case Map<?, ?> map -> {
            Map<String, Object> shown = new LinkedHashMap<>();
            map.forEach((key, item) -> shown.put(text(key), show(item)));
            yield shown;
        }
        case Collection<?> items ->
            items.stream().map(TraversalResult::show).toList();
        case null, default -> Values.show(value);
    };
}
```

- **Dòng 108.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 112.** `yield`: giá trị mà nhánh `switch` này cho ra.

## `TraversalStep.java`

*Lớp, 79 dòng, `algorithm/oltp/engine/TraversalStep.java`.*

Cách đi một bước: theo cạnh nào, tới đỉnh nào, mỗi đỉnh xem bao nhiêu cạnh.

"Đi một bước" nghĩa là gì: theo chiều nào, qua loại cạnh nào, tới loại đỉnh nào, bỏ qua đỉnh nào quá đông.

Đây là lớp thường, không phải `record`, và cố ý **không viết `equals`**. [`GraphWalker`](#graphwalkerjava) dùng nó làm khóa để nhớ, so theo cùng một đối tượng thì nhanh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmParameters`](dich-vu.md#algorithmparametersjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 10
public final class TraversalStep {
```

- **Dòng 18.** `direction`: [`Direction`](../graphdata/kieu.md#directionjava). Chiều của cạnh khi nhìn từ một đỉnh.

### `TraversalStep.Filter`

Điều kiện của một cạnh hoặc một đỉnh.

- `labels`: tên các loại, rỗng là mọi loại

```java 16
record Filter(Set<String> labels, List<Condition> conditions) {}
```

### `TraversalStep.from`

*Ai gọi: [`CommonNeighbors.same`](tu-vai-dinh.md#commonneighborssame), [`CommonNeighbors.batch`](tu-vai-dinh.md#commonneighborsbatch), [`CommonNeighbors.jaccard`](tu-vai-dinh.md#commonneighborsjaccard), [`CommonNeighbors.mostSimilar`](tu-vai-dinh.md#commonneighborsmostsimilar), [`CommonNeighbors.weigh`](tu-vai-dinh.md#commonneighborsweigh), [`FusiformSearch`](tu-vai-dinh.md#fusiformsearch-tạo) và 16 chỗ khác.*

```java 45
public static TraversalStep from(AlgorithmParameters algorithmParameters) {
    return from(algorithmParameters, algorithmParameters.choice("direction", Direction.BOTH));
}
```

### `TraversalStep.from (2)`

*Ai gọi: [`TraversalStep.from`](#traversalstepfrom), [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal).*

```java 49
public static TraversalStep from(AlgorithmParameters algorithmParameters, Direction direction) {
    List<Filter> edges = algorithmParameters.list("edge_steps").stream()
            .map(item -> new Filter(item.edgeLabels(), item.conditions()))
            .toList();
    List<Filter> vertices = algorithmParameters.list("vertex_steps").stream()
            .map(item -> new Filter(item.vertexLabels(), item.conditions()))
            .toList();
    return new TraversalStep(
            direction,
            edges.isEmpty()
                    ? List.of(new Filter(algorithmParameters.edgeLabels(), algorithmParameters.conditions()))
                    : edges,
            vertices,
            algorithmParameters.limit("max_degree"),
            algorithmParameters.whole("skip_degree", 0, 0, Integer.MAX_VALUE),
            algorithmParameters.limit("sample"));
}
```

- **Dòng 51.** [`AlgorithmParameters.edgeLabels`](dich-vu.md#algorithmparametersedgelabels): Tên các loại cạnh ghi ở ô `label` hoặc `labels`. [`AlgorithmParameters.conditions`](dich-vu.md#algorithmparametersconditions): Các điều kiện ghi ở ô `properties`, xem `ConditionText`.
- **Dòng 54.** [`AlgorithmParameters.vertexLabels`](dich-vu.md#algorithmparametersvertexlabels): Tên các loại đỉnh ghi ở ô `label`.
- **Dòng 58.** `edges.isEmpty()`: Cách viết đơn giản (`label`) và cách viết đầy đủ (`edge_steps`) thành cùng một dạng.
- **Dòng 62.** [`AlgorithmParameters.limit`](dich-vu.md#algorithmparameterslimit): Số lượng tối đa.

### `TraversalStep.opposite`

Như bước này nhưng đi ngược chiều cạnh.

*Ai gọi: [`PersonalizedRanking.personal`](tu-vai-dinh.md#personalizedrankingpersonal), [`RingsAndRays.crossPoints`](tu-vai-dinh.md#ringsandrayscrosspoints).*

```java 68
public TraversalStep opposite() {
    return new TraversalStep(opposite(direction), edges, vertices, maxDegree, skipDegree, sample);
}
```

### `TraversalStep.opposite (2)`

*Ai gọi: [`GraphWalker.behind`](#graphwalkerbehind), [`TraversalStep.opposite`](#traversalstepopposite).*

```java 72
static Direction opposite(Direction direction) {
    return switch (direction) {
        case OUT -> Direction.IN;
        case IN -> Direction.OUT;
        case BOTH -> Direction.BOTH;
    };
}
```

### `TraversalStep.direction`

```java 18
public final Direction direction;
```

### `TraversalStep.edges`

```java 20
final List<Filter> edges;
```

### `TraversalStep.vertices`

```java 22
final List<Filter> vertices;
```

### `TraversalStep.maxDegree`

```java 24
final long maxDegree;
```

### `TraversalStep.skipDegree`

```java 26
final long skipDegree;
```

- **Dòng 26.** `final long skipDegree;`: Đỉnh "Việt Nam" nối với mọi người. Đi qua nó thì ai cũng quen ai, nên cần cách bỏ qua.

### `TraversalStep.sample`

```java 28
final long sample;
```

### `TraversalStep.TraversalStep`

```java 30
TraversalStep(
        Direction direction,
        List<Filter> edges,
        List<Filter> vertices,
        long maxDegree,
        long skipDegree,
        long sample) {
    this.direction = direction;
    this.edges = edges;
    this.vertices = vertices;
    this.maxDegree = maxDegree;
    this.skipDegree = skipDegree;
    this.sample = sample;
}
```

## `TraversedPath.java`

*Record, 22 dòng, `algorithm/oltp/engine/TraversedPath.java`.*

Một đường đi: đỉnh xuất phát và các cạnh theo thứ tự đi qua.

Chỉ lưu đỉnh đầu và các cạnh. Các đỉnh ở giữa suy ra được từ cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 8
public record TraversedPath(Object start, List<Edge> edges) {
```

### `TraversedPath.vertices`

Mọi đỉnh trên đường, theo thứ tự đi qua.

*Ai gọi: [`TraversalResult.show`](#traversalresultshow), [`TraversedPath.end`](#traversedpathend), [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`RingsAndRays.closings`](tu-vai-dinh.md#ringsandraysclosings), [`RingsAndRays.goesOn`](tu-vai-dinh.md#ringsandraysgoeson), [`RingsAndRays.meeting`](tu-vai-dinh.md#ringsandraysmeeting) và 1 chỗ khác. Kiểm thử gọi thẳng: `LocalAlgorithmsTest`.*

```java 10
public List<Object> vertices() {
    List<Object> vertices = new ArrayList<>(edges.size() + 1);
    vertices.add(start);
    for (Edge edge : edges) {
        vertices.add(edge.other(vertices.getLast()));
    }
    return vertices;
}
```

- **Dòng 14.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.

### `TraversedPath.end`

*Ai gọi: [`PatternPaths.meetingPoints`](tu-vai-dinh.md#patternpathsmeetingpoints), [`RingsAndRays.closings`](tu-vai-dinh.md#ringsandraysclosings), [`RingsAndRays.goesOn`](tu-vai-dinh.md#ringsandraysgoeson). Kiểm thử gọi thẳng: `LocalAlgorithmsTest`.*

```java 19
public Object end() {
    return vertices().getLast();
}
```

- **Dòng 20.** [`TraversedPath.vertices`](#traversedpathvertices): Mọi đỉnh trên đường, theo thứ tự đi qua.

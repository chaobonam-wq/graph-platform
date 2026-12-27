# Cypher: đi tìm mẫu

Thuộc module [`query`](../query.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`EdgeWalker.java`](#edgewalkerjava) | Lớp | Đi theo cạnh từ một đỉnh đã biết. |
| [`ExpressionEvaluator.java`](#expressionevaluatorjava) | Interface | Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu. |
| [`MatchPlace.java`](#matchplacejava) | Record | Một chỗ trong việc tìm theo một kế hoạch. |
| [`MultiStepWalk.java`](#multistepwalkjava) | Lớp | Đi mẫu nhiều bước như `*1..3`: đi sâu dần, không dùng lại cạnh đã đi. |
| [`PathBinder.java`](#pathbinderjava) | Lớp | Gom các đỉnh và cạnh vừa tìm được thành một đường đi, gán cho tên đặt trước dấu bằng của mẫu. |
| [`PatternMatcher.java`](#patternmatcherjava) | Lớp | Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của `MatchPlan`: thử một cách, đi tiếp, rồi quay lại thử cách khác (Backtracking). |
| [`SearchSplitter.java`](#searchsplitterjava) | Lớp | Chia việc tìm mẫu thành nhiều chỗ (`MatchPlace`) để dừng được ở bất cứ đâu và để nhiều luồng cùng làm. |
| [`ShortestPathFinder.java`](#shortestpathfinderjava) | Lớp | Tìm đường ngắn nhất giữa hai đỉnh đã biết, chỉ đi qua những cạnh và đỉnh đạt điều kiện của câu. |
| [`StartFinder.java`](#startfinderjava) | Lớp | Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục. |

## `EdgeWalker.java`

*Lớp, 174 dòng, `query/cypher/match/EdgeWalker.java`.*

Đi theo cạnh từ một đỉnh đã biết. Đi nhiều bước thì giao cho `MultiStepWalk`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`MatchPlan.Expand`](ke-hoach.md#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 19
final class EdgeWalker {
    private final LimitedGraphSession data;
    private final ExpressionEvaluator evaluator;

    EdgeWalker(LimitedGraphSession data, ExpressionEvaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }
```

- **Dòng 20.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 21.** `evaluator`: [`ExpressionEvaluator`](#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.
- **Dòng 24.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `EdgeWalker.follow`

- `some`: chỉ thử những cạnh này, null là mọi cạnh
- Trả về: false nếu bên nhận bảo dừng

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake), [`SearchSplitter.resume`](#searchsplitterresume), [`SearchSplitter.followLastEdges`](#searchsplitterfollowlastedges).*

```java 32
boolean follow(Expand step, MatchPlace place, Stream<Relationship> some, Predicate<Row> next) {
    if (step.edge().many()) {
        return new MultiStepWalk(this, step, place, next).run(some);
    }
    if (place.row().has(step.edge().variable())) {
        return checkKnownEdge(step, place.row(), next);
    }
    return tryEdges(step, place.row(), some != null ? some : edgesFrom(step, place), next);
}
```

- **Dòng 36.** `if (place.row().has(step.edge().variable())) {`: Cạnh đã biết từ lệnh `MATCH` trước, chỉ kiểm nó có nối đúng chỗ không.
- **Dòng 37.** [`EdgeWalker.checkKnownEdge`](#edgewalkercheckknownedge): Cạnh đã có từ trước, chỉ cần xem nó có nối đúng chỗ không.
- **Dòng 39.** [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom): Những cạnh phải thử tiếp ở chỗ này. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `EdgeWalker.checkKnownEdge`

Cạnh đã có từ trước, chỉ cần xem nó có nối đúng chỗ không.

*Ai gọi: [`EdgeWalker.follow`](#edgewalkerfollow).*

```java 43
private static boolean checkKnownEdge(Expand step, Row row, Predicate<Row> next) {
    Node from = Node.require(row.get(step.from().variable()));
    Relationship relationship = Relationship.require(row.get(step.edge().variable()));
    if (isUsed(relationship, step.others(), row)) {
        return true;
    }
    Direction direction = direction(step);
    boolean touches = direction != Direction.IN && relationship.source().equals(from)
            || direction != Direction.OUT && relationship.target().equals(from);
    return !touches || offer(arrive(step, row, relationship, from), next);
}
```

- **Dòng 44.** [`Node.require`](gia-tri.md#noderequire): Giá trị này phải là một đỉnh, không thì câu viết sai.
- **Dòng 45.** [`Relationship.require`](gia-tri.md#relationshiprequire): Giá trị này phải là một cạnh, không thì câu viết sai.
- **Dòng 46.** [`EdgeWalker.isUsed`](#edgewalkerisused): Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.
- **Dòng 52.** [`EdgeWalker.offer`](#edgewalkeroffer): Đưa dòng này cho bên nhận, null là không có gì để đưa. [`EdgeWalker.arrive`](#edgewalkerarrive): Đi theo một cạnh từ `from` thì được dòng nào.

### `EdgeWalker.tryEdges`

*Ai gọi: [`EdgeWalker.follow`](#edgewalkerfollow).*

```java 55
private static boolean tryEdges(Expand step, Row row, Stream<Relationship> some, Predicate<Row> next) {
    Node from = Node.require(row.get(step.from().variable()));
    try (Stream<Relationship> edges = some) {
        for (Iterator<Relationship> each = edges.iterator(); each.hasNext(); ) {
            Relationship relationship = each.next();
            if (!isUsed(relationship, step.others(), row) && !offer(arrive(step, row, relationship, from), next)) {
                return false;
            }
        }
        return true;
    }
}
```

- **Dòng 57.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `EdgeWalker.edgesFrom`

Những cạnh phải thử tiếp ở chỗ này.

*Ai gọi: [`EdgeWalker.follow`](#edgewalkerfollow), [`MultiStepWalk.run`](#multistepwalkrun), [`SearchSplitter.followLastEdges`](#searchsplitterfollowlastedges), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`SearchSplitter.nextOfEdge`](#searchsplitternextofedge).*

```java 69
Stream<Relationship> edgesFrom(Expand step, MatchPlace place) {
    if (place.part() != null) {
        return data.open(place.part()).map(edge -> new Relationship((Edge) edge));
    }
    Node end = endOf(step, place.row(), place.walkedSoFar());
    return edgesFrom(step, end);
}
```

- **Dòng 71.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 73.** [`EdgeWalker.endOf`](#edgewalkerendof): Đi hết những cạnh này thì tới đâu.

### `EdgeWalker.edgesFrom (2)`

*Ai gọi: [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom), [`MultiStepWalk.goAlong`](#multistepwalkgoalong).*

```java 77
Stream<Relationship> edgesFrom(Expand step, Node node) {
    return edges(node.id(), direction(step), step.labels()).map(Relationship::new);
}
```

- **Dòng 78.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `EdgeWalker.edges`

*Ai gọi: [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom-2), [`ShortestPathFinder.usableEdges`](#shortestpathfinderusableedges).*

```java 81
Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
    if (direction != Direction.BOTH) {
        return data.edges(vertex, direction, labels);
    }
    // Cạnh nối đỉnh với chính nó có mặt ở cả hai chiều, chỉ lấy một lần.
    return Stream.concat(
            data.edges(vertex, Direction.OUT, labels),
            data.edges(vertex, Direction.IN, labels)
                    .filter(edge -> !edge.source().equals(vertex)));
}
```

- **Dòng 86.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 89.** `.filter(edge -> !edge.source().equals(vertex))`: Cạnh An → An nằm ở cả chiều ra lẫn chiều vào. Bỏ một lần. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `EdgeWalker.wantedProperties`

Giá trị của những thuộc tính viết ngay trong mẫu, để so với từng cạnh.

*Ai gọi: [`MultiStepWalk`](#multistepwalk-tạo), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`ShortestPathFinder.find`](#shortestpathfinderfind).*

```java 93
Map<String, Object> wantedProperties(Map<String, Expr> properties, Row row) {
    return evaluator.values(properties, row);
}
```

### `EdgeWalker.matches`

*Ai gọi: [`MultiStepWalk.goAlong`](#multistepwalkgoalong), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`ShortestPathFinder.isUsable`](#shortestpathfinderisusable).*

```java 97
boolean matches(Relationship relationship, Map<String, Object> wantedProperties) {
    for (Map.Entry<String, Object> wanted : wantedProperties.entrySet()) {
        Object actual = evaluator.property(relationship, wanted.getKey());
        if (!Boolean.TRUE.equals(CypherValues.equal(actual, wanted.getValue()))) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 98.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị. `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `EdgeWalker.endOf`

Đi hết những cạnh này thì tới đâu.

*Ai gọi: [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom), [`MultiStepWalk.run`](#multistepwalkrun), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`SearchSplitter.splitRemaining`](#searchsplittersplitremaining).*

```java 110
static Node endOf(Expand step, Row row, List<Relationship> path) {
    Node at = Node.require(row.get(step.from().variable()));
    for (Relationship relationship : path) {
        at = otherEnd(relationship, at, direction(step));
    }
    return at;
}
```

### `EdgeWalker.otherEnd`

*Ai gọi: [`EdgeWalker.endOf`](#edgewalkerendof), [`EdgeWalker.arrive`](#edgewalkerarrive), [`MultiStepWalk.goAlong`](#multistepwalkgoalong).*

```java 118
static Node otherEnd(Relationship relationship, Node from, Direction direction) {
    boolean out = direction == Direction.OUT
            || direction == Direction.BOTH && relationship.source().equals(from);
    return out ? relationship.target() : relationship.source();
}
```

### `EdgeWalker.arrive`

Đi theo một cạnh từ `from` thì được dòng nào. Xem `reach`.

*Ai gọi: [`EdgeWalker.checkKnownEdge`](#edgewalkercheckknownedge), [`EdgeWalker.tryEdges`](#edgewalkertryedges), [`SearchSplitter.nextOfEdge`](#searchsplitternextofedge).*

```java 125
static Row arrive(Expand step, Row row, Relationship relationship, Node from) {
    return reach(step, row, relationship, otherEnd(relationship, from, direction(step)));
}
```

- **Dòng 126.** [`EdgeWalker.reach`](#edgewalkerreach): Dòng có thêm cạnh vừa đi và đỉnh vừa tới, hoặc null nếu mẫu cần tới một đỉnh khác.

### `EdgeWalker.arrive (2)`

Đi hết `path` và đang đứng ở `end` thì được dòng nào.

*Ai gọi: [`MultiStepWalk.offerPath`](#multistepwalkofferpath), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk).*

```java 130
static Row arrive(Expand step, Row row, List<Relationship> path, Node end) {
    return reach(step, row, List.copyOf(step.backward() ? path.reversed() : path), end);
}
```

- **Dòng 131.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng. `reversed` của `List`: nhìn danh sách theo chiều ngược lại.

### `EdgeWalker.reach`

Dòng có thêm cạnh vừa đi và đỉnh vừa tới, hoặc null nếu mẫu cần tới một đỉnh khác.

*Ai gọi: [`EdgeWalker.arrive`](#edgewalkerarrive), [`EdgeWalker.arrive`](#edgewalkerarrive-2).*

```java 135
private static Row reach(Expand step, Row row, Object walked, Node end) {
    String to = step.to().variable();
    if (step.known() && !end.equals(row.get(to))) {
        return null;
    }
    Row found = row.with(step.edge().variable(), walked);
    return step.known() ? found : found.with(to, end);
}
```

- **Dòng 137.** `if (step.known() && !end.equals(row.get(to))) {`: Đỉnh đích đã biết mà đi tới đỉnh khác thì không khớp.

### `EdgeWalker.offer`

Đưa dòng này cho bên nhận, null là không có gì để đưa. Trả về false nếu bên nhận bảo dừng.

*Ai gọi: [`EdgeWalker.checkKnownEdge`](#edgewalkercheckknownedge), [`EdgeWalker.tryEdges`](#edgewalkertryedges), [`MultiStepWalk.offerPath`](#multistepwalkofferpath).*

```java 145
static boolean offer(Row found, Predicate<Row> next) {
    return found == null || next.test(found);
}
```

### `EdgeWalker.direction`

*Ai gọi: [`EdgeWalker.checkKnownEdge`](#edgewalkercheckknownedge), [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom-2), [`EdgeWalker.endOf`](#edgewalkerendof), [`EdgeWalker.arrive`](#edgewalkerarrive), [`MultiStepWalk.goAlong`](#multistepwalkgoalong), [`SearchSplitter.splitRemaining`](#searchsplittersplitremaining).*

```java 151
static Direction direction(Expand step) {
    return step.backward() ? opposite(step.edge().direction()) : step.edge().direction();
}
```

### `EdgeWalker.opposite`

*Ai gọi: [`EdgeWalker.direction`](#edgewalkerdirection), [`ShortestPathFinder.usableEdges`](#shortestpathfinderusableedges).*

```java 155
static Direction opposite(Direction direction) {
    return switch (direction) {
        case OUT -> Direction.IN;
        case IN -> Direction.OUT;
        case BOTH -> Direction.BOTH;
    };
}
```

- **Dòng 156.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `EdgeWalker.isUsed`

Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.

*Ai gọi: [`EdgeWalker.checkKnownEdge`](#edgewalkercheckknownedge), [`EdgeWalker.tryEdges`](#edgewalkertryedges), [`MultiStepWalk.goAlong`](#multistepwalkgoalong), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`SearchSplitter.nextOfEdge`](#searchsplitternextofedge), [`ShortestPathFinder.isUsable`](#shortestpathfinderisusable) và 1 chỗ khác.*

```java 164
static boolean isUsed(Relationship relationship, List<String> others, Row row) {
    for (String other : others) {
        Object value = row.get(other);
        boolean same = value instanceof List<?> path ? path.contains(relationship) : relationship.equals(value);
        if (same) {
            return true;
        }
    }
    return false;
}
```

- **Dòng 167.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

## `ExpressionEvaluator.java`

*Interface, 18 dòng, `query/cypher/match/ExpressionEvaluator.java`.*

Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Expr`](cu-phap.md#exprjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 8
public interface ExpressionEvaluator {
    Object value(Expr expr, Row row);

    Map<String, Object> values(Map<String, Expr> entries, Row row);

    /** Điều kiện có đúng không. Null, tức là không biết, thì coi như không. */
    boolean test(Expr condition, Row row);

    /** @param owner một đỉnh, một cạnh hoặc một Map */
    Object property(Object owner, String key);
}
```

- **Dòng 8.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 9.** `value`. Người làm: [`Evaluator.value`](gia-tri.md#evaluatorvalue). Ai gọi: [`PatternMatcher.constant`](#patternmatcherconstant), [`PatternMatcher.list`](#patternmatcherlist), [`StartFinder.wantedIds`](#startfinderwantedids), [`StartFinder.search`](#startfindersearch), [`AggregateTotal.addFrom`](chay.md#aggregatetotaladdfrom), [`Aggregation.row`](chay.md#aggregationrow) và 3 chỗ khác.
- **Dòng 11.** `values`. Người làm: [`Evaluator.values`](gia-tri.md#evaluatorvalues). Ai gọi: [`EdgeWalker.wantedProperties`](#edgewalkerwantedproperties).
- **Dòng 14.** `test`. Người làm: [`Evaluator.test`](gia-tri.md#evaluatortest). Ai gọi: [`PatternMatcher.take`](#patternmatchertake), [`ShortestPathFinder.passes`](#shortestpathfinderpasses), [`ShortestPathFinder.wholePathPasses`](#shortestpathfinderwholepathpasses).
- **Dòng 17.** `property`. Người làm: [`Evaluator.property`](gia-tri.md#evaluatorproperty). Ai gọi: [`EdgeWalker.matches`](#edgewalkermatches).

## `MatchPlace.java`

*Record, 46 dòng, `query/cypher/match/MatchPlace.java`.*

Một chỗ trong việc tìm theo một kế hoạch. Dừng ở đó rồi lúc khác, hoặc luồng khác, làm tiếp được.

- `at`: bước phải làm tiếp; bằng số bước của kế hoạch nghĩa là đã khớp xong cả mẫu
- `walked`: những cạnh đã đi ở bước đi nhiều chặng, null là chưa bắt đầu bước
- `part`: bước này chỉ còn phải đọc khúc dữ liệu này, null là chưa đọc gì

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ResultPart`](../graphdata/hop-dong.md#resultpartjava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

"Đang đứng ở đâu trong việc tìm". Là `record` không sửa được, nên giao cho luồng khác mà không sợ tranh nhau.

```java 16
public record MatchPlace(int at, Row row, List<Relationship> walked, ResultPart<?> part) {
```

- **Dòng 16.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `MatchPlace.start`

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake), [`Branch.startOf`](chay.md#branchstartof).*

```java 17
public static MatchPlace start(Row row) {
    return new MatchPlace(0, row, null, null);
}
```

### `MatchPlace.fresh`

Chưa bắt đầu tìm.

*Ai gọi: [`BranchRunner.finish`](chay.md#branchrunnerfinish).*

```java 22
public boolean fresh() {
    return at == 0 && walked == null && part == null;
}
```

### `MatchPlace.passed`

Làm xong bước này và được dòng `found`.

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk), [`SearchSplitter.nextOfEdge`](#searchsplitternextofedge), [`BranchRunner.Siblings.placeInParent`](chay.md#branchrunnersiblingsplaceinparent).*

```java 27
public MatchPlace passed(Row found) {
    return new MatchPlace(at + 1, found, null, null);
}
```

### `MatchPlace.walking`

Vẫn ở bước này, đi thêm một cạnh.

*Ai gọi: [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk).*

```java 32
MatchPlace walking(Relationship relationship) {
    List<Relationship> longer = new ArrayList<>(walkedSoFar());
    longer.add(relationship);
    return new MatchPlace(at, row, longer, null);
}
```

### `MatchPlace.only`

Vẫn ở chỗ này, nhưng chỉ đọc một khúc dữ liệu.

*Ai gọi: [`SearchSplitter.splitReading`](#searchsplittersplitreading), [`SearchSplitter.splitRemaining`](#searchsplittersplitremaining).*

```java 39
MatchPlace only(ResultPart<?> some) {
    return new MatchPlace(at, row, walked, some);
}
```

### `MatchPlace.walkedSoFar`

*Ai gọi: [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom), [`MatchPlace.walking`](#matchplacewalking), [`MultiStepWalk`](#multistepwalk-tạo), [`SearchSplitter.needsMoreReads`](#searchsplitterneedsmorereads), [`SearchSplitter.isOnLastEdge`](#searchsplitterisonlastedge), [`SearchSplitter.nextOfWalk`](#searchsplitternextofwalk) và 1 chỗ khác.*

```java 43
List<Relationship> walkedSoFar() {
    return walked == null ? List.of() : walked;
}
```

- **Dòng 44.** `of` của `List`: danh sách ghi sẵn, không sửa được.

## `MultiStepWalk.java`

*Lớp, 116 dòng, `query/cypher/match/MultiStepWalk.java`.*

Đi mẫu nhiều bước như `*1..3`: đi sâu dần, không dùng lại cạnh đã đi. Không đệ quy để đường dài không làm tràn ngăn xếp.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `ArrayList` (danh sách co giãn được), `Deque` (hàng đợi hai đầu), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`MatchPlan.Expand`](ke-hoach.md#matchplanjava), [`Pattern`](cu-phap.md#patternjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

Cho mẫu `-[*1..5]->`. Không đệ quy mà giữ ngăn xếp riêng, vì độ dài ở đây có thể rất lớn.

```java 23
final class MultiStepWalk {
```

- **Dòng 31.** `walker`: [`EdgeWalker`](#edgewalkerjava). Đi theo cạnh từ một đỉnh đã biết.
- **Dòng 32.** `step`: [`MatchPlan.Expand`](ke-hoach.md#matchplanjava). Đi theo cạnh từ một đỉnh đã biết.
- **Dòng 34.** `place`: [`MatchPlace`](#matchplacejava). Một chỗ trong việc tìm theo một kế hoạch.
- **Dòng 35.** `next`: một vào, đúng/sai ra.
- **Dòng 36.** `wantedProperties`: bảng tra từ khóa ra giá trị.
- **Dòng 42.** `walked`: tập hợp không trùng.

### `MultiStepWalk.Stop`

Một chặng: đang đứng ở `node`, còn những cạnh nào chưa thử.

```java 25
private record Stop(Node node, Stream<Relationship> edges, Iterator<Relationship> untried) {
```

### `MultiStepWalk.Stop.at`

*Ai gọi: [`MultiStepWalk.run`](#multistepwalkrun), [`MultiStepWalk.goAlong`](#multistepwalkgoalong).*

```java 26
static Stop at(Node node, Stream<Relationship> edges) {
    return new Stop(node, edges, edges.iterator());
}
```

### `MultiStepWalk (tạo)`

- `place`: có thể đã đi sẵn vài cạnh, khi đó chỉ tìm các đường đi tiếp từ đó

*Ai gọi: [`EdgeWalker.follow`](#edgewalkerfollow).*

```java 46
MultiStepWalk(EdgeWalker walker, Expand step, MatchPlace place, Predicate<Row> next) {
    this.walker = walker;
    this.step = step;
    this.edge = step.edge();
    this.place = place;
    this.next = next;
    this.wantedProperties = walker.wantedProperties(edge.properties(), place.row());
    this.path = new ArrayList<>(place.walkedSoFar());
    this.alreadyWalked = path.size();
    this.walked = new HashSet<>(path);
}
```

- **Dòng 52.** [`EdgeWalker.wantedProperties`](#edgewalkerwantedproperties): Giá trị của những thuộc tính viết ngay trong mẫu, để so với từng cạnh.
- **Dòng 53.** `this.path = new ArrayList<>(place.walkedSoFar());`: Chép ra rồi mới thêm, không động vào bản cũ, vì nhánh khác có thể đang dùng.

### `MultiStepWalk.run`

Đệ quy theo **số bước của mẫu**, vốn ngắn, nên không tràn ngăn xếp.

- `some`: cạnh kế tiếp chỉ là một trong những cạnh này, null là mọi cạnh

*Ai gọi: [`EdgeWalker.follow`](#edgewalkerfollow).*

```java 59
boolean run(Stream<Relationship> some) {
    Node start = EdgeWalker.endOf(step, place.row(), path);
    // Chỉ còn một khúc nghĩa là luồng khác đã lo việc dừng ngay ở đây.
    if (place.part() == null && !offerPath(start)) {
        return false;
    }
    if (path.size() == edge.most()) {
        return true;
    }
    try {
        stops.push(Stop.at(start, some != null ? some : walker.edgesFrom(step, place)));
        while (!stops.isEmpty()) {
            Stop here = stops.peek();
            if (!here.untried.hasNext()) {
                goBack();
            } else if (!goAlong(here.untried.next(), here.node)) {
                return false;
            }
        }
        return true;
    } finally {
        stops.forEach(stop -> stop.edges.close());
    }
}
```

- **Dòng 60.** [`EdgeWalker.endOf`](#edgewalkerendof): Đi hết những cạnh này thì tới đâu.
- **Dòng 62.** [`MultiStepWalk.offerPath`](#multistepwalkofferpath): Đã đi đủ số bước tối thiểu thì đường đang đi là một kết quả.
- **Dòng 69.** `push` của `Deque`: đặt lên đầu. [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom): Những cạnh phải thử tiếp ở chỗ này.
- **Dòng 71.** `peek` của `Deque`: nhìn đầu hàng mà không lấy ra.
- **Dòng 79.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 80.** `stops.forEach(stop -> stop.edges.close());`: Dừng giữa chừng thì đóng hết những luồng đọc còn mở. `forEach` của `Iterable`: làm một việc với từng phần tử.

### `MultiStepWalk.goBack`

*Ai gọi: [`MultiStepWalk.run`](#multistepwalkrun).*

```java 84
private void goBack() {
    stops.pop().edges.close();
    if (path.size() > alreadyWalked) {
        walked.remove(path.removeLast());
    }
}
```

- **Dòng 85.** `pop` của `Deque`: lấy ra từ đầu.
- **Dòng 87.** `removeLast` của `List`: bỏ và trả về phần tử cuối.

### `MultiStepWalk.goAlong`

- Trả về: false nếu bên nhận bảo dừng

*Ai gọi: [`MultiStepWalk.run`](#multistepwalkrun).*

```java 92
private boolean goAlong(Relationship relationship, Node from) {
    if (walked.contains(relationship)
            || EdgeWalker.isUsed(relationship, step.others(), place.row())
            || !walker.matches(relationship, wantedProperties)) {
        return true;
    }
    Node end = EdgeWalker.otherEnd(relationship, from, EdgeWalker.direction(step));
    path.add(relationship);
    if (!offerPath(end)) {
        return false;
    }
    if (path.size() < edge.most()) {
        walked.add(relationship);
        stops.push(Stop.at(end, walker.edgesFrom(step, end)));
    } else {
        path.removeLast();
    }
    return true;
}
```

- **Dòng 94.** [`EdgeWalker.isUsed`](#edgewalkerisused): Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.

### `MultiStepWalk.offerPath`

Đã đi đủ số bước tối thiểu thì đường đang đi là một kết quả.

*Ai gọi: [`MultiStepWalk.run`](#multistepwalkrun), [`MultiStepWalk.goAlong`](#multistepwalkgoalong).*

```java 113
private boolean offerPath(Node end) {
    return path.size() < edge.least() || EdgeWalker.offer(EdgeWalker.arrive(step, place.row(), path, end), next);
}
```

- **Dòng 114.** [`EdgeWalker.offer`](#edgewalkeroffer): Đưa dòng này cho bên nhận, null là không có gì để đưa. [`EdgeWalker.arrive`](#edgewalkerarrive-2): Đi hết `path` và đang đứng ở `end` thì được dòng nào.

### `MultiStepWalk.walker`

```java 31
private final EdgeWalker walker;
```

### `MultiStepWalk.step`

```java 32
private final Expand step;
```

### `MultiStepWalk.edge`

```java 33
private final Pattern.Edge edge;
```

### `MultiStepWalk.place`

```java 34
private final MatchPlace place;
```

### `MultiStepWalk.next`

```java 35
private final Predicate<Row> next;
```

### `MultiStepWalk.wantedProperties`

```java 36
private final Map<String, Object> wantedProperties;
```

### `MultiStepWalk.path`

```java 39
private final List<Relationship> path;
```

### `MultiStepWalk.alreadyWalked`

```java 41
private final int alreadyWalked;
```

### `MultiStepWalk.walked`

```java 42
private final Set<Relationship> walked;
```

### `MultiStepWalk.stops`

```java 43
private final Deque<Stop> stops = new ArrayDeque<>();
```

- **Dòng 43.** `Deque<Stop> stops = new ArrayDeque<>();`: Mỗi phần tử là một đỉnh đang đứng dở, kèm những cạnh chưa thử.

## `PathBinder.java`

*Lớp, 31 dòng, `query/cypher/match/PathBinder.java`.*

Gom các đỉnh và cạnh vừa tìm được thành một đường đi, gán cho tên đặt trước dấu bằng của mẫu.

Dựng giá trị cho `p` trong `MATCH p = (a)-->(b)`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`Pattern`](cu-phap.md#patternjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava), [`Path`](hop-dong.md#pathjava).

### Khai báo

```java 12
public final class PathBinder {
    private PathBinder() {}
```

### `PathBinder.bindPath`

`p = (a)-[r]->(b)`: dòng đã có a, r, b thì thêm p.

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake), [`ShortestPathFinder.wholePathPasses`](#shortestpathfinderwholepathpasses), [`WriteClauses.create`](chay.md#writeclausescreate).*

```java 16
public static Row bindPath(Pattern pattern, Row row) {
    Node at = Node.require(row.get(pattern.nodes().getFirst().variable()));
    List<Object> steps = new ArrayList<>();
    steps.add(at);
    for (Pattern.Edge edge : pattern.edges()) {
        Object value = row.get(edge.variable());
        for (Object item : value instanceof List<?> many ? many : List.of(value)) {
            Relationship relationship = (Relationship) item;
            at = relationship.source().equals(at) ? relationship.target() : relationship.source();
            steps.add(relationship);
            steps.add(at);
        }
    }
    return row.with(pattern.variable(), new Path(steps));
}
```

- **Dòng 17.** [`Node.require`](gia-tri.md#noderequire): Giá trị này phải là một đỉnh, không thì câu viết sai. `getFirst` của `List`: phần tử đầu.

## `PatternMatcher.java`

*Lớp, 166 dòng, `query/cypher/match/PatternMatcher.java`.*

Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của `MatchPlan`: thử một cách, đi tiếp, rồi quay lại thử cách khác (Backtracking). Bên nhận trả về false thì dừng ngay, nên câu có LIMIT không đọc thừa.

Đường đi khi đọc code: `match` làm từng bước của kế hoạch; mỗi kiểu bước có lớp riêng: `StartFinder`, `EdgeWalker`, `ShortestPathFinder`. Chạy nhiều luồng thì đi qua `SearchSplitter`.

Trái tim của việc tìm: cho một kế hoạch, tìm **mọi** cách gán đỉnh và cạnh thật vào mẫu.

```text
Mẫu: (a {ten:'An'})-[:quen]->(b)-[:quen]->(c)

An ─ Bình ─ Cúc      ✓ đưa ra (An, Bình, Cúc)
         └─ Dung     ✓ lùi về Bình, thử cạnh kế: (An, Bình, Dung)
   └ Em ─ …          ✓ lùi về An, thử cạnh kế
```

Đó là *backtracking*: đi tới cùng, lùi lại một bước, thử hướng khác. Bộ nhớ cần giữ chỉ bằng độ dài mẫu, dù có hàng triệu kết quả.

File có **hai cách làm cùng một việc**. Cách thẳng (`match`, `run`, `take`) dùng khi một luồng làm. Cách từng bước ([`MatchPlace`](#matchplacejava), `spread`, `resume`) dừng được ở giữa để giao phần còn lại cho luồng khác. Sửa luật tìm thì phải sửa cả hai, nên phần chung đã được gom vào `arrive`, `reach`, `used`, `matches`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `IdentityHashMap` (bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`MatchPlan.Expand`](ke-hoach.md#matchplanjava), [`MatchPlan.Filter`](ke-hoach.md#matchplanjava), [`MatchPlan.FindEdge`](ke-hoach.md#matchplanjava), [`MatchPlan.FindNode`](ke-hoach.md#matchplanjava), [`MatchPlan.NamePath`](ke-hoach.md#matchplanjava), [`MatchPlan.Shortest`](ke-hoach.md#matchplanjava), [`MatchPlan.Step`](ke-hoach.md#matchplanjava), [`Planner`](ke-hoach.md#plannerjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`ProfileMeter`](ke-hoach.md#profilemeterjava), [`Expr`](cu-phap.md#exprjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Row`](gia-tri.md#rowjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 35
public final class PatternMatcher {
    private final ExpressionEvaluator evaluator;
    private final ProfileMeter profileMeter;
    private final Planner planner;
    private final StartFinder starts;
    private final EdgeWalker walker;
    private final ShortestPathFinder shortestPaths;
    private final SearchSplitter splitter;

    private final Map<Expr.Subquery, MatchPlan> plans = new IdentityHashMap<>();
    /**
     * Kế hoạch của các câu con, dùng chung cho mọi luồng cùng làm một câu, để luồng nào cũng tìm theo cùng một thứ tự.
     */
    private final Map<Expr.Subquery, MatchPlan> sharedPlans;
```

- **Dòng 36.** `evaluator`: [`ExpressionEvaluator`](#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.
- **Dòng 37.** `profileMeter`: [`ProfileMeter`](ke-hoach.md#profilemeterjava). Đo từng bước khi câu chạy bằng PROFILE.
- **Dòng 38.** `planner`: [`Planner`](ke-hoach.md#plannerjava). Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer).
- **Dòng 39.** `starts`: [`StartFinder`](#startfinderjava). Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục.
- **Dòng 40.** `walker`: [`EdgeWalker`](#edgewalkerjava). Đi theo cạnh từ một đỉnh đã biết.
- **Dòng 41.** `shortestPaths`: [`ShortestPathFinder`](#shortestpathfinderjava). Tìm đường ngắn nhất giữa hai đỉnh đã biết, chỉ đi qua những cạnh và đỉnh đạt điều kiện của câu.
- **Dòng 42.** `splitter`: [`SearchSplitter`](#searchsplitterjava). Chia việc tìm mẫu thành nhiều chỗ (`MatchPlace`) để dừng được ở bất cứ đâu và để nhiều luồng cùng làm.
- **Dòng 44.** `plans`: bảng tra từ khóa ra giá trị.

### `PatternMatcher (tạo)`

- `profileMeter`: đo từng bước, null là không cần

*Ai gọi: [`Evaluator`](gia-tri.md#evaluator-tạo).*

```java 51
public PatternMatcher(LimitedGraphSession data, ExpressionEvaluator evaluator, ProfileMeter profileMeter) {
    this(data, evaluator, profileMeter, Collections.synchronizedMap(new IdentityHashMap<>()));
}
```

### `PatternMatcher (tạo) (2)`

Cho một luồng giúp việc.

*Ai gọi: [`Evaluator`](gia-tri.md#evaluator-tạo-2).*

```java 56
public PatternMatcher(PatternMatcher lead, LimitedGraphSession data, ExpressionEvaluator evaluator) {
    this(data, evaluator, null, lead.sharedPlans);
}
```

### `PatternMatcher (tạo) (3)`

*Ai gọi: [`PatternMatcher`](#patternmatcher-tạo), [`PatternMatcher`](#patternmatcher-tạo-2).*

```java 60
private PatternMatcher(
        LimitedGraphSession data,
        ExpressionEvaluator evaluator,
        ProfileMeter profileMeter,
        Map<Expr.Subquery, MatchPlan> sharedPlans) {
    this.evaluator = evaluator;
    this.profileMeter = profileMeter;
    this.sharedPlans = sharedPlans;
    this.planner = new Planner(data, this::constant);
    this.starts = new StartFinder(data, evaluator);
    this.walker = new EdgeWalker(data, evaluator);
    this.shortestPaths = new ShortestPathFinder(walker, evaluator);
    this.splitter = new SearchSplitter(this, starts, walker, data);
}
```

- **Dòng 68.** [`PatternMatcher.constant`](#patternmatcherconstant): Tính trước một giá trị viết sẵn trong câu.

### `PatternMatcher.constant`

Tính trước một giá trị viết sẵn trong câu. Tính lỗi thì thôi: lỗi đó sẽ hiện ra khi câu chạy tới.

Trả về null khi tính lỗi, vì đây mới là lúc chọn đường. Câu chạy tới đó thì lỗi hiện ra đàng hoàng.

*Ai gọi: [`PatternMatcher`](#patternmatcher-tạo-3).*

```java 76
private Object constant(Expr expr) {
    try {
        return evaluator.value(expr, Row.EMPTY);
    } catch (DomainException e) {
        return null;
    }
}
```

- **Dòng 79.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `PatternMatcher.planner`

*Ai gọi: [`ClausePlanner.choose`](chay.md#clauseplannerchoose), [`Interpreter.plan`](chay.md#interpreterplan).*

```java 84
public Planner planner() {
    return planner;
}
```

### `PatternMatcher.splitter`

*Ai gọi: [`BranchRunner.splitter`](chay.md#branchrunnersplitter).*

```java 88
public SearchSplitter splitter() {
    return splitter;
}
```

### `PatternMatcher.match`

Đưa cho `found` từng dòng tìm được. Trả về false nếu bên nhận bảo dừng.

*Ai gọi: [`PatternMatcher.answer`](#patternmatcheranswer), [`PatternMatcher.count`](#patternmatchercount), [`PatternMatcher.list`](#patternmatcherlist), [`ReadClauseBuilder.buildMatch`](chay.md#readclausebuilderbuildmatch), [`ReadClauseBuilder.matchOptional`](chay.md#readclausebuildermatchoptional), [`WriteClauseBuilder.find`](chay.md#writeclausebuilderfind).*

```java 93
public boolean match(MatchPlan plan, Row row, Predicate<Row> found) {
    return runFrom(plan, 0, row, found);
}
```

### `PatternMatcher.runFrom`

- `at`: làm từ bước này của kế hoạch

*Ai gọi: [`PatternMatcher.match`](#patternmatchermatch), [`SearchSplitter.resume`](#searchsplitterresume), [`SearchSplitter.followLastEdges`](#searchsplitterfollowlastedges).*

```java 98
boolean runFrom(MatchPlan plan, int at, Row row, Predicate<Row> found) {
    if (at == plan.steps().size()) {
        return found.test(row);
    }
    Step step = plan.steps().get(at);
    Predicate<Row> next = more -> runFrom(plan, at + 1, more, found);
    if (profileMeter == null) {
        return take(step, row, next);
    }
    PlanOperation operation = plan.operations().get(at);
    return profileMeter.in(operation, () -> take(step, row, operation.countingRows(next)));
}
```

- **Dòng 100.** `return found.test(row);`: Làm bước `at`. Mỗi kết quả của nó lại chạy bước `at + 1`.
- **Dòng 105.** [`PatternMatcher.take`](#patternmatchertake): Làm một bước từ dòng này, đưa cho `next` từng dòng ra được.
- **Dòng 108.** [`ProfileMeter.in`](ke-hoach.md#profilemeterin): Làm một việc và tính công cho `operation`, trừ những đoạn mà nó gọi sang bước khác. [`PlanOperation.countingRows`](ke-hoach.md#planoperationcountingrows): Đếm mọi dòng mà bước này đưa cho `next`.

### `PatternMatcher.take`

Làm một bước từ dòng này, đưa cho `next` từng dòng ra được.

*Ai gọi: [`PatternMatcher.runFrom`](#patternmatcherrunfrom), [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 112
boolean take(Step step, Row row, Predicate<Row> next) {
    return switch (step) {
        case Filter filter -> !evaluator.test(filter.condition(), row) || next.test(row);
        case FindNode find -> starts.findNode(find, row, next);
        case FindEdge find -> starts.findEdge(find, row, next);
        case Expand expand -> walker.follow(expand, MatchPlace.start(row), null, next);
        case Shortest shortest -> shortestPaths.find(shortest, row, next);
        case NamePath path -> next.test(PathBinder.bindPath(path.pattern(), row));
    };
}
```

- **Dòng 114.** Không đạt thì trả về true: "dòng này bỏ, nhưng cứ tìm tiếp". Đạt thì hỏi bước sau.
- **Dòng 119.** [`PathBinder.bindPath`](#pathbinderbindpath): `p = (a)-[r]->(b)`: dòng đã có a, r, b thì thêm p.

### `PatternMatcher.answer`

Trả lời `EXISTS { … }`, `COUNT { … }`, `[(a)-->(b) | b.tên]`… cho một dòng.

*Ai gọi: [`Evaluator.value`](gia-tri.md#evaluatorvalue).*

```java 126
public Object answer(Expr.Subquery subquery, Row row) {
    MatchPlan plan = planOf(subquery, row);
    return switch (subquery.ask()) {
        case PREDICATE, EXISTS -> !match(plan, row, any -> false);
        case COUNT -> count(plan, row);
        case LIST, PATHS -> list(plan, row, subquery.result());
    };
}
```

- **Dòng 129.** [`PatternMatcher.match`](#patternmatchermatch): Đưa cho `found` từng dòng tìm được.

### `PatternMatcher.count`

*Ai gọi: [`PatternMatcher.answer`](#patternmatcheranswer).*

```java 135
private long count(MatchPlan plan, Row row) {
    long[] count = {0};
    match(plan, row, any -> ++count[0] > 0);
    return count[0];
}
```

### `PatternMatcher.list`

*Ai gọi: [`PatternMatcher.answer`](#patternmatcheranswer).*

```java 141
private List<Object> list(MatchPlan plan, Row row, Expr result) {
    List<Object> results = new ArrayList<>();
    match(plan, row, found -> results.add(evaluator.value(result, found)));
    check(results.size() <= CypherValues.LONGEST, "Danh sách dài hơn %d phần tử", CypherValues.LONGEST);
    return results;
}
```

- **Dòng 144.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `PatternMatcher.planOf`

*Ai gọi: [`PatternMatcher.answer`](#patternmatcheranswer).*

```java 148
private MatchPlan planOf(Expr.Subquery subquery, Row row) {
    MatchPlan known = plans.get(subquery);
    if (known != null) {
        return known;
    }
    MatchPlan plan = sharedPlans.computeIfAbsent(subquery, _ -> choosePlan(subquery, row));
    plans.put(subquery, plan);
    return plan;
}
```

- **Dòng 153.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.

### `PatternMatcher.choosePlan`

*Ai gọi: [`PatternMatcher.planOf`](#patternmatcherplanof).*

```java 158
private MatchPlan choosePlan(Expr.Subquery subquery, Row row) {
    if (profileMeter == null) {
        return planner.plan(subquery.patterns(), subquery.where(), row::has);
    }
    MatchPlan plan = planner.explain(subquery.patterns(), subquery.where(), row::has, 1);
    profileMeter.now().inner().addAll(plan.operations());
    return plan;
}
```

- **Dòng 162.** [`Planner.explain`](ke-hoach.md#plannerexplain): Như `plan`, nhưng kèm mô tả từng bước, và ghi thêm vào `advice()`.
- **Dòng 163.** [`PlanOperation.inner`](ke-hoach.md#planoperationinner): Nơi ghi các bước của câu con nằm trong bước này. [`ProfileMeter.now`](ke-hoach.md#profilemeternow): Bước đang làm.

## `SearchSplitter.java`

*Lớp, 261 dòng, `query/cypher/match/SearchSplitter.java`.*

Chia việc tìm mẫu thành nhiều chỗ (`MatchPlace`) để dừng được ở bất cứ đâu và để nhiều luồng cùng làm. Làm hết các chỗ theo thứ tự thì ra đúng kết quả như `PatternMatcher.match` làm một mạch.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì), `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`ResultPart`](../graphdata/hop-dong.md#resultpartjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`MatchPlan.Expand`](ke-hoach.md#matchplanjava), [`MatchPlan.Filter`](ke-hoach.md#matchplanjava), [`MatchPlan.FindEdge`](ke-hoach.md#matchplanjava), [`MatchPlan.FindNode`](ke-hoach.md#matchplanjava), [`MatchPlan.NamePath`](ke-hoach.md#matchplanjava), [`MatchPlan.Step`](ke-hoach.md#matchplanjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 31
public final class SearchSplitter {
    private final PatternMatcher matcher;
    private final StartFinder starts;
    private final EdgeWalker walker;
    private final LimitedGraphSession data;

    SearchSplitter(PatternMatcher matcher, StartFinder starts, EdgeWalker walker, LimitedGraphSession data) {
        this.matcher = matcher;
        this.starts = starts;
        this.walker = walker;
        this.data = data;
    }

    // ---- Từ chỗ này còn phải làm gì ----
```

- **Dòng 32.** `matcher`: [`PatternMatcher`](#patternmatcherjava). Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của `MatchPlan`: thử một cách, đi tiếp, rồi quay lại thử cách khác (Backtracking).
- **Dòng 33.** `starts`: [`StartFinder`](#startfinderjava). Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục.
- **Dòng 34.** `walker`: [`EdgeWalker`](#edgewalkerjava). Đi theo cạnh từ một đỉnh đã biết.
- **Dòng 35.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.

### `SearchSplitter.needsMoreReads`

Từ chỗ này còn phải đọc nhiều thứ nối tiếp nhau. Chỉ còn đọc một khúc rồi thôi thì không tính, vì khúc nào cũng ngắn.

*Ai gọi: [`BranchRunner.isDivisible`](chay.md#branchrunnerisdivisible).*

```java 50
public static boolean needsMoreReads(MatchPlan plan, MatchPlace place) {
    if (readsAfter(plan, place.at())) {
        return true;
    }
    Step step = plan.steps().get(place.at());
    if (!(step instanceof Expand expand)) {
        return place.part() == null && readsGraph(step);
    }
    return !expand.edge().many()
            || place.walkedSoFar().size() < expand.edge().most();
}
```

- **Dòng 51.** [`SearchSplitter.readsAfter`](#searchsplitterreadsafter): Sau bước này còn bước nào phải đọc đồ thị không.

### `SearchSplitter.readsAfter`

Sau bước này còn bước nào phải đọc đồ thị không.

*Ai gọi: [`SearchSplitter.needsMoreReads`](#searchsplitterneedsmorereads), [`SearchSplitter.isOnLastEdge`](#searchsplitterisonlastedge).*

```java 63
private static boolean readsAfter(MatchPlan plan, int at) {
    return plan.steps().stream().skip(at + 1L).anyMatch(SearchSplitter::readsGraph);
}
```

- **Dòng 64.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `skip` của `Stream`: bỏ qua từng ấy phần tử đầu. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

### `SearchSplitter.readsGraph`

*Ai gọi: [`SearchSplitter.needsMoreReads`](#searchsplitterneedsmorereads), [`SearchSplitter.readsAfter`](#searchsplitterreadsafter).*

```java 67
private static boolean readsGraph(Step step) {
    return !(step instanceof Filter || step instanceof NamePath);
}
```

### `SearchSplitter.isOnLastEdge`

Từ đây chỉ còn đi qua đúng một cạnh nữa.

*Ai gọi: [`BranchRunner.isOnLastEdge`](chay.md#branchrunnerisonlastedge).*

```java 72
public static boolean isOnLastEdge(MatchPlan plan, MatchPlace place) {
    if (!(plan.steps().get(place.at()) instanceof Expand step) || readsAfter(plan, place.at())) {
        return false;
    }
    return step.edge().many()
            ? place.walkedSoFar().size() + 1 == step.edge().most()
            : !place.row().has(step.edge().variable());
}
```

### `SearchSplitter.followsEdges`

Chỗ này đi theo các cạnh của một đỉnh, nên đang đi dở thì cắt phần còn lại bằng `splitRemaining` được.

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](chay.md#branchrunnersiblingstakeremaining).*

```java 84
public static boolean followsEdges(MatchPlan plan, MatchPlace place) {
    return place.part() == null && plan.steps().get(place.at()) instanceof Expand;
}
```

### `SearchSplitter.resume`

Làm tiếp từ đây cho tới hết mẫu.

*Ai gọi: [`BranchRunner.finish`](chay.md#branchrunnerfinish).*

```java 91
public boolean resume(MatchPlan plan, MatchPlace place, Predicate<Row> found) {
    if (place.walked() == null && place.part() == null) {
        return matcher.runFrom(plan, place.at(), place.row(), found);
    }
    Predicate<Row> next = more -> matcher.runFrom(plan, place.at() + 1, more, found);
    return switch (plan.steps().get(place.at())) {
        case FindNode find ->
            StartFinder.offerNodes(find, data.open(place.part()).map(Vertex.class::cast), place.row(), next);
        case FindEdge find ->
            StartFinder.offerEdges(find, data.open(place.part()).map(Edge.class::cast), place.row(), next);
        case Expand expand -> walker.follow(expand, place, null, next);
        case Step step -> throw new IllegalStateException("Không chia được " + step);
    };
}
```

- **Dòng 98.** [`StartFinder.offerNodes`](#startfinderoffernodes): Đưa ra từng đỉnh trong `found`, rồi đóng nó. `cast` của `Class`: coi đối tượng là kiểu này.
- **Dòng 100.** [`StartFinder.offerEdges`](#startfinderofferedges): Đưa ra từng cạnh trong `found`, rồi đóng nó.

### `SearchSplitter.followLastEdges`

Đi nốt cạnh cuối cùng từ đây một mạch. Đỉnh có quá nhiều cạnh thì chỉ đi `most` cạnh.

- Trả về: phần chưa đi, chia thành nhiều khúc; null là bên nhận không cần thêm nữa

*Ai gọi: [`BranchRunner.followLastEdges`](chay.md#branchrunnerfollowlastedges).*

```java 111
public List<MatchPlace> followLastEdges(
        MatchPlan plan, MatchPlace place, int most, int parts, Predicate<Row> found) {
    Expand step = (Expand) plan.steps().get(place.at());
    Predicate<Row> next = more -> matcher.runFrom(plan, place.at() + 1, more, found);
    List<Relationship> latest = new ArrayList<>();
    Stream<Relationship> edges = walker.edgesFrom(step, place);
    // Đã là một khúc thì không cắt nữa.
    if (place.part() == null) {
        edges = edges.limit(most).peek(latest::add);
    }
    if (!walker.follow(step, place, edges, next)) {
        return null;
    }
    return latest.size() < most ? List.of() : splitRemaining(plan, place, latest.getLast(), parts);
}
```

- **Dòng 116.** [`EdgeWalker.edgesFrom`](#edgewalkeredgesfrom): Những cạnh phải thử tiếp ở chỗ này.
- **Dòng 119.** `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 124.** [`SearchSplitter.splitRemaining`](#searchsplittersplitremaining): Những gì còn lại sau khi đã đi từ `place` theo `latest`, chia thành nhiều khúc. `getLast` của `List`: phần tử cuối.

### `SearchSplitter.nextPlaces`

Làm đúng một bước, hoặc một chặng của bước đi nhiều chặng, vừa đọc vừa đưa ra những chỗ phải làm tiếp. Dùng xong phải đóng.

*Ai gọi: [`BranchRunner.nextPlaces`](chay.md#branchrunnernextplaces).*

```java 133
public Stream<MatchPlace> nextPlaces(MatchPlan plan, MatchPlace place) {
    Row row = place.row();
    Step step = plan.steps().get(place.at());
    return switch (step) {
        case Expand expand when expand.edge().many() -> nextOfWalk(expand, place);
        case Expand expand when !row.has(expand.edge().variable()) -> nextOfEdge(expand, place);
        case FindNode find
        when StartFinder.idHint(find.hints()) == null ->
            verticesAt(find, place).map(vertex -> place.passed(StartFinder.bind(find, vertex, row)));
        case FindEdge find
        when !find.known() && StartFinder.idHint(find.hints()) == null ->
            edgesAt(find, place)
                    .flatMap(edge -> collect(to -> StartFinder.bindEnds(find, new Relationship(edge), row, to)))
                    .map(place::passed);
        default -> collect(to -> matcher.take(step, row, to)).map(place::passed);
    };
}
```

- **Dòng 141.** [`MatchPlace.passed`](#matchplacepassed): Làm xong bước này và được dòng `found`.
- **Dòng 145.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`SearchSplitter.collect`](#searchsplittercollect): Gom những dòng mà một bước đưa ra. [`StartFinder.bindEnds`](#startfinderbindends): Đã có cạnh, gán hai đầu của nó cho hai đỉnh trong mẫu.
- **Dòng 147.** [`PatternMatcher.take`](#patternmatchertake): Làm một bước từ dòng này, đưa cho `next` từng dòng ra được.

### `SearchSplitter.nextOfWalk`

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 151
private Stream<MatchPlace> nextOfWalk(Expand step, MatchPlace place) {
    Row row = place.row();
    List<Relationship> path = place.walkedSoFar();
    Stream<MatchPlace> stopHere = Stream.empty();
    if (place.part() == null && path.size() >= step.edge().least()) {
        Row reached = EdgeWalker.arrive(step, row, path, EdgeWalker.endOf(step, row, path));
        stopHere = Stream.ofNullable(reached).map(place::passed);
    }
    if (path.size() == step.edge().most()) {
        return stopHere;
    }
    Map<String, Object> properties = walker.wantedProperties(step.edge().properties(), row);
    Stream<MatchPlace> goOn = walker.edgesFrom(step, place)
            .filter(relationship -> !path.contains(relationship)
                    && !EdgeWalker.isUsed(relationship, step.others(), row)
                    && walker.matches(relationship, properties))
            .map(place::walking);
    return Stream.concat(stopHere, goOn);
}
```

- **Dòng 156.** [`EdgeWalker.arrive`](#edgewalkerarrive-2): Đi hết `path` và đang đứng ở `end` thì được dòng nào. [`EdgeWalker.endOf`](#edgewalkerendof): Đi hết những cạnh này thì tới đâu.
- **Dòng 162.** [`EdgeWalker.wantedProperties`](#edgewalkerwantedproperties): Giá trị của những thuộc tính viết ngay trong mẫu, để so với từng cạnh.
- **Dòng 165.** [`EdgeWalker.isUsed`](#edgewalkerisused): Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.
- **Dòng 167.** [`MatchPlace.walking`](#matchplacewalking): Vẫn ở bước này, đi thêm một cạnh.

### `SearchSplitter.nextOfEdge`

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 171
private Stream<MatchPlace> nextOfEdge(Expand step, MatchPlace place) {
    Row row = place.row();
    Node from = Node.require(row.get(step.from().variable()));
    return walker.edgesFrom(step, place)
            .filter(relationship -> !EdgeWalker.isUsed(relationship, step.others(), row))
            .map(relationship -> EdgeWalker.arrive(step, row, relationship, from))
            .filter(Objects::nonNull)
            .map(place::passed);
}
```

- **Dòng 173.** [`Node.require`](gia-tri.md#noderequire): Giá trị này phải là một đỉnh, không thì câu viết sai.
- **Dòng 176.** [`EdgeWalker.arrive`](#edgewalkerarrive): Đi theo một cạnh từ `from` thì được dòng nào.
- **Dòng 177.** `nonNull` của `Objects`: khác null.

### `SearchSplitter.verticesAt`

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 181
private Stream<Vertex> verticesAt(FindNode step, MatchPlace place) {
    if (place.part() != null) {
        return data.open(place.part()).map(Vertex.class::cast);
    }
    Search search = starts.search(step.node().labels(), step.hints(), place.row());
    return search == null ? Stream.empty() : data.vertices(search);
}
```

### `SearchSplitter.edgesAt`

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 189
private Stream<Edge> edgesAt(FindEdge step, MatchPlace place) {
    if (place.part() != null) {
        return data.open(place.part()).map(Edge.class::cast);
    }
    Search search = starts.search(step.labels(), step.hints(), place.row());
    return search == null ? Stream.empty() : data.edges(search);
}
```

### `SearchSplitter.collect`

Gom những dòng mà một bước đưa ra.

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces).*

```java 198
private static Stream<Row> collect(Consumer<Predicate<Row>> step) {
    List<Row> rows = new ArrayList<>();
    step.accept(rows::add);
    return rows.stream();
}
```

### `SearchSplitter.splitReading`

Bước này phải đọc cả một loại hoặc một đoạn chỉ mục dài thì chia việc đọc thành nhiều khúc. Bước khác thì trả về rỗng.

*Ai gọi: [`BranchRunner.nextPlaces`](chay.md#branchrunnernextplaces).*

```java 208
public List<MatchPlace> splitReading(MatchPlan plan, MatchPlace place, int most) {
    if (place.part() != null) {
        return List.of();
    }
    List<? extends ResultPart<?>> parts = switch (plan.steps().get(place.at())) {
        case FindNode find
        when StartFinder.idHint(find.hints()) == null -> {
            Search search = starts.search(find.node().labels(), find.hints(), place.row());
            yield search == null ? List.of() : data.vertexParts(search, most);
        }
        case FindEdge find
        when !find.known() && StartFinder.idHint(find.hints()) == null -> {
            Search search = starts.search(find.labels(), find.hints(), place.row());
            yield search == null ? List.of() : data.edgeParts(search, most);
        }
        default -> List.of();
    };
    return parts.stream().map(place::only).toList();
}
```

- **Dòng 214.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 216.** [`LimitedGraphSession.vertexParts`](../execution/hop-dong.md#limitedgraphsessionvertexparts): Chia việc tìm đỉnh thành nhiều khúc. `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 221.** [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts): Như `vertexParts`, với cạnh.
- **Dòng 225.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. [`MatchPlace.only`](#matchplaceonly): Vẫn ở chỗ này, nhưng chỉ đọc một khúc dữ liệu.

### `SearchSplitter.edgeBetween`

Cạnh vừa đi từ `place` để tới `child`.

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](chay.md#branchrunnersiblingstakeremaining).*

```java 229
public static Relationship edgeBetween(MatchPlan plan, MatchPlace place, MatchPlace child) {
    if (child.at() == place.at()) {
        return child.walked().getLast();
    }
    Expand step = (Expand) plan.steps().get(place.at());
    return Relationship.require(child.row().get(step.edge().variable()));
}
```

- **Dòng 234.** [`Relationship.require`](gia-tri.md#relationshiprequire): Giá trị này phải là một cạnh, không thì câu viết sai.

### `SearchSplitter.splitRemaining`

Những gì còn lại sau khi đã đi từ `place` theo `latest`, chia thành nhiều khúc.

*Ai gọi: [`SearchSplitter.followLastEdges`](#searchsplitterfollowlastedges), [`BranchRunner.Siblings.takeRemaining`](chay.md#branchrunnersiblingstakeremaining).*

```java 238
public List<MatchPlace> splitRemaining(MatchPlan plan, MatchPlace place, Relationship latest, int most) {
    Expand step = (Expand) plan.steps().get(place.at());
    Object from = EdgeWalker.endOf(step, place.row(), place.walkedSoFar()).id();
    Direction direction = EdgeWalker.direction(step);
    List<ResultPart<Edge>> parts = new ArrayList<>();
    // Đi cả hai chiều thì chiều ra trước, chiều vào sau, như ở EdgeWalker.edges.
    boolean goingOut = direction != Direction.IN && latest.id().source().equals(from);
    if (goingOut) {
        parts.addAll(data.edgeParts(from, Direction.OUT, step.labels(), latest.id(), most));
    }
    if (direction != Direction.OUT) {
        var after = goingOut ? null : latest.id();
        for (ResultPart<Edge> part : data.edgeParts(from, Direction.IN, step.labels(), after, most)) {
            parts.add(direction == Direction.IN ? part : withoutLoops(part, from));
        }
    }
    return parts.stream().map(place::only).toList();
}
```

- **Dòng 246.** [`LimitedGraphSession.edgeParts`](../execution/hop-dong.md#limitedgraphsessionedgeparts-2): Chia việc đọc các cạnh của một đỉnh.
- **Dòng 251.** [`SearchSplitter.withoutLoops`](#searchsplitterwithoutloops): Cạnh nối đỉnh với chính nó đã được đọc ở chiều ra.

### `SearchSplitter.withoutLoops`

Cạnh nối đỉnh với chính nó đã được đọc ở chiều ra.

*Ai gọi: [`SearchSplitter.splitRemaining`](#searchsplittersplitremaining).*

```java 258
private static ResultPart<Edge> withoutLoops(ResultPart<Edge> part, Object vertex) {
    return each -> part.open(each).filter(edge -> !edge.source().equals(vertex));
}
```

## `ShortestPathFinder.java`

*Lớp, 76 dòng, `query/cypher/match/ShortestPathFinder.java`.*

Tìm đường ngắn nhất giữa hai đỉnh đã biết, chỉ đi qua những cạnh và đỉnh đạt điều kiện của câu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ShortestPaths`](../execution/hop-dong.md#shortestpathsjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`MatchPlan.Shortest`](ke-hoach.md#matchplanjava), [`Pattern`](cu-phap.md#patternjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 18
final class ShortestPathFinder {
    private final EdgeWalker walker;
    private final ExpressionEvaluator evaluator;

    ShortestPathFinder(EdgeWalker walker, ExpressionEvaluator evaluator) {
        this.walker = walker;
        this.evaluator = evaluator;
    }
```

- **Dòng 19.** `walker`: [`EdgeWalker`](#edgewalkerjava). Đi theo cạnh từ một đỉnh đã biết.
- **Dòng 20.** `evaluator`: [`ExpressionEvaluator`](#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.

### `ShortestPathFinder.find`

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake).*

```java 27
boolean find(Shortest step, Row row, Predicate<Row> next) {
    Pattern.Edge edge = step.edge();
    Node from = Node.require(row.get(step.pattern().nodes().getFirst().variable()));
    Node to = Node.require(row.get(step.pattern().nodes().getLast().variable()));
    boolean impossible = from.equals(to) && edge.least() > 0;
    if (impossible || !passes(step.nodes(), from, row) || !passes(step.nodes(), to, row)) {
        return true;
    }
    Map<String, Object> properties = walker.wantedProperties(edge.properties(), row);
    ShortestPaths.Steps steps = (vertex, forward) -> usableEdges(step, row, properties, vertex, forward);
    Predicate<List<Edge>> found = path -> next.test(bindEdges(step, row, path));
    boolean all = step.pattern().choice() == Pattern.Choice.ALL_SHORTEST;
    if (step.whole().isEmpty()) {
        return ShortestPaths.find(steps, from.id(), to.id(), edge.most(), all, found);
    }
    Predicate<List<Edge>> good = path -> wholePathPasses(step, bindEdges(step, row, path));
    return ShortestPaths.find(steps, from.id(), to.id(), edge.most(), all, good, found);
}
```

- **Dòng 29.** [`Node.require`](gia-tri.md#noderequire): Giá trị này phải là một đỉnh, không thì câu viết sai.
- **Dòng 35.** [`EdgeWalker.wantedProperties`](#edgewalkerwantedproperties): Giá trị của những thuộc tính viết ngay trong mẫu, để so với từng cạnh.
- **Dòng 36.** `ShortestPaths.Steps steps = (vertex, forward) ->`: Thuật toán tìm từ **hai đầu** vào giữa, nên phải biết đi xuôi và đi ngược. Xem [`ShortestPaths`](../execution/hop-dong.md#shortestpathsjava).
- **Dòng 40.** [`ShortestPaths.find`](../execution/hop-dong.md#shortestpathsfind): Đưa cho `found` từng đường, mỗi đường là các cạnh theo thứ tự đi từ `source`.
- **Dòng 43.** [`ShortestPaths.find`](../execution/hop-dong.md#shortestpathsfind-2): Như trên, nhưng chỉ nhận những đường đạt `good`.

### `ShortestPathFinder.usableEdges`

*Ai gọi: [`ShortestPathFinder.find`](#shortestpathfinderfind).*

```java 46
private Stream<Edge> usableEdges(
        Shortest step, Row row, Map<String, Object> properties, Object vertex, boolean forward) {
    Direction direction = step.edge().direction();
    return walker.edges(vertex, forward ? direction : EdgeWalker.opposite(direction), step.labels())
            .filter(edge -> isUsable(step, row, properties, vertex, edge));
}
```

### `ShortestPathFinder.isUsable`

*Ai gọi: [`ShortestPathFinder.usableEdges`](#shortestpathfinderusableedges).*

```java 53
private boolean isUsable(Shortest step, Row row, Map<String, Object> properties, Object vertex, Edge edge) {
    Relationship relationship = new Relationship(edge);
    Node other = edge.source().equals(vertex) ? relationship.target() : relationship.source();
    return !EdgeWalker.isUsed(relationship, step.others(), row)
            && walker.matches(relationship, properties)
            && passes(step.links(), relationship, row)
            && passes(step.nodes(), other, row);
}
```

- **Dòng 56.** [`EdgeWalker.isUsed`](#edgewalkerisused): Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.

### `ShortestPathFinder.passes`

- `item`: cạnh hoặc đỉnh đang xét

*Ai gọi: [`ShortestPathFinder.find`](#shortestpathfinderfind), [`ShortestPathFinder.isUsable`](#shortestpathfinderisusable).*

```java 63
private boolean passes(List<MatchPlan.Each> conditions, Object item, Row row) {
    return conditions.stream().allMatch(each -> evaluator.test(each.condition(), row.with(each.variable(), item)));
}
```

- **Dòng 64.** `allMatch` của `Stream`: có phải tất cả đều thỏa không. [`ExpressionEvaluator.test`](#expressionevaluatorjava): Điều kiện có đúng không.

### `ShortestPathFinder.wholePathPasses`

*Ai gọi: [`ShortestPathFinder.find`](#shortestpathfinderfind).*

```java 67
private boolean wholePathPasses(Shortest step, Row found) {
    Row whole = step.pattern().variable() == null ? found : PathBinder.bindPath(step.pattern(), found);
    return step.whole().stream().allMatch(condition -> evaluator.test(condition, whole));
}
```

- **Dòng 68.** [`PathBinder.bindPath`](#pathbinderbindpath): `p = (a)-[r]->(b)`: dòng đã có a, r, b thì thêm p.

### `ShortestPathFinder.bindEdges`

*Ai gọi: [`ShortestPathFinder.find`](#shortestpathfinderfind).*

```java 72
private static Row bindEdges(Shortest step, Row row, List<Edge> path) {
    return row.with(
            step.edge().variable(), path.stream().map(Relationship::new).toList());
}
```

## `StartFinder.java`

*Lớp, 168 dòng, `query/cypher/match/StartFinder.java`.*

Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`Search`](../graphdata/kieu.md#searchjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`MatchPlan.FindEdge`](ke-hoach.md#matchplanjava), [`MatchPlan.FindNode`](ke-hoach.md#matchplanjava), [`MatchPlan.Hint`](ke-hoach.md#matchplanjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 28
final class StartFinder {
    private final LimitedGraphSession data;
    private final ExpressionEvaluator evaluator;

    StartFinder(LimitedGraphSession data, ExpressionEvaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }

    // ---- Đỉnh ----
```

- **Dòng 29.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 30.** `evaluator`: [`ExpressionEvaluator`](#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.

### `StartFinder.findNode`

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake).*

```java 39
boolean findNode(FindNode step, Row row, Predicate<Row> next) {
    Hint id = idHint(step.hints());
    if (id != null) {
        return findNodesById(step, id, row, next);
    }
    Search search = search(step.node().labels(), step.hints(), row);
    return search == null || offerNodes(step, data.vertices(search), row, next);
}
```

- **Dòng 45.** [`StartFinder.offerNodes`](#startfinderoffernodes): Đưa ra từng đỉnh trong `found`, rồi đóng nó.

### `StartFinder.findNodesById`

*Ai gọi: [`StartFinder.findNode`](#startfinderfindnode).*

```java 48
private boolean findNodesById(FindNode step, Hint id, Row row, Predicate<Row> next) {
    Set<Object> seen = new HashSet<>();
    for (Object wanted : wantedIds(id, row)) {
        Vertex vertex = data.find(wanted).orElse(null);
        if (vertex != null && seen.add(vertex.id()) && !next.test(bind(step, vertex, row))) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 49.** `Set<Object> seen = new HashSet<>();`: `UNION` không có `ALL` phải bỏ dòng trùng giữa các phần.
- **Dòng 51.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.
- **Dòng 52.** `seen.add(vertex.id())`: `WHERE id(n) IN [1, 1]` chỉ được ra một dòng.

### `StartFinder.offerNodes`

Đưa ra từng đỉnh trong `found`, rồi đóng nó.

*Ai gọi: [`SearchSplitter.resume`](#searchsplitterresume), [`StartFinder.findNode`](#startfinderfindnode).*

```java 60
static boolean offerNodes(FindNode step, Stream<Vertex> found, Row row, Predicate<Row> next) {
    try (Stream<Vertex> vertices = found) {
        for (Iterator<Vertex> each = vertices.iterator(); each.hasNext(); ) {
            if (!next.test(bind(step, each.next(), row))) {
                return false;
            }
        }
        return true;
    }
}
```

- **Dòng 61.** `try (Stream<Vertex> vertices = found) {`: Luồng đọc từ RocksDB giữ tài nguyên ngoài Java. Không đóng là rò bộ nhớ.

### `StartFinder.bind`

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces), [`StartFinder.findNodesById`](#startfinderfindnodesbyid), [`StartFinder.offerNodes`](#startfinderoffernodes).*

```java 71
static Row bind(FindNode step, Vertex vertex, Row row) {
    return row.with(step.node().variable(), new Node(vertex));
}
```

### `StartFinder.findEdge`

*Ai gọi: [`PatternMatcher.take`](#patternmatchertake).*

```java 77
boolean findEdge(FindEdge step, Row row, Predicate<Row> next) {
    if (step.known()) {
        Relationship known = Relationship.require(row.get(step.edge().variable()));
        return bindEnds(step, known, row, next);
    }
    Hint id = idHint(step.hints());
    if (id != null) {
        return findEdgesById(step, id, row, next);
    }
    Search search = search(step.labels(), step.hints(), row);
    return search == null || offerEdges(step, data.edges(search), row, next);
}
```

- **Dòng 79.** [`Relationship.require`](gia-tri.md#relationshiprequire): Giá trị này phải là một cạnh, không thì câu viết sai.
- **Dòng 80.** [`StartFinder.bindEnds`](#startfinderbindends): Đã có cạnh, gán hai đầu của nó cho hai đỉnh trong mẫu.
- **Dòng 87.** [`StartFinder.offerEdges`](#startfinderofferedges): Đưa ra từng cạnh trong `found`, rồi đóng nó.

### `StartFinder.findEdgesById`

*Ai gọi: [`StartFinder.findEdge`](#startfinderfindedge).*

```java 90
private boolean findEdgesById(FindEdge step, Hint id, Row row, Predicate<Row> next) {
    Set<EdgeId> seen = new HashSet<>();
    for (Object wanted : wantedIds(id, row)) {
        Edge edge = wanted instanceof String text ? data.edge(EdgeId.parse(text, data.schema())) : null;
        if (edge != null && seen.add(edge.id()) && !bindEnds(step, new Relationship(edge), row, next)) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 93.** [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse): Đọc lại chuỗi do `toString` viết ra.

### `StartFinder.offerEdges`

Đưa ra từng cạnh trong `found`, rồi đóng nó.

*Ai gọi: [`SearchSplitter.resume`](#searchsplitterresume), [`StartFinder.findEdge`](#startfinderfindedge).*

```java 102
static boolean offerEdges(FindEdge step, Stream<Edge> found, Row row, Predicate<Row> next) {
    try (Stream<Edge> edges = found) {
        for (Iterator<Edge> each = edges.iterator(); each.hasNext(); ) {
            if (!bindEnds(step, new Relationship(each.next()), row, next)) {
                return false;
            }
        }
        return true;
    }
}
```

### `StartFinder.bindEnds`

Đã có cạnh, gán hai đầu của nó cho hai đỉnh trong mẫu. Mẫu không nói chiều thì thử cả hai cách.

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces), [`StartFinder.findEdge`](#startfinderfindedge), [`StartFinder.findEdgesById`](#startfinderfindedgesbyid), [`StartFinder.offerEdges`](#startfinderofferedges).*

```java 114
static boolean bindEnds(FindEdge step, Relationship relationship, Row row, Predicate<Row> next) {
    if (EdgeWalker.isUsed(relationship, step.others(), row)) {
        return true;
    }
    Direction direction = step.edge().direction();
    Node source = relationship.source();
    Node target = relationship.target();
    Row found = step.known() ? row : row.with(step.edge().variable(), relationship);
    if (direction != Direction.IN && !bindEnds(step, source, target, found, next)) {
        return false;
    }
    boolean tryReversed = direction == Direction.IN || direction == Direction.BOTH && !source.equals(target);
    return !tryReversed || bindEnds(step, target, source, found, next);
}
```

- **Dòng 115.** [`EdgeWalker.isUsed`](#edgewalkerisused): Trong cùng một lệnh MATCH, không cạnh nào được dùng cho hai chỗ của mẫu.

### `StartFinder.bindEnds (2)`

*Ai gọi: [`StartFinder.bindEnds`](#startfinderbindends).*

```java 129
private static boolean bindEnds(FindEdge step, Node left, Node right, Row row, Predicate<Row> next) {
    if (step.left().variable().equals(step.right().variable()) && !left.equals(right)) {
        return true;
    }
    return next.test(
            row.with(step.left().variable(), left).with(step.right().variable(), right));
}
```

### `StartFinder.idHint`

- Trả về: điều kiện nói rõ ID, null nếu không có

*Ai gọi: [`SearchSplitter.nextPlaces`](#searchsplitternextplaces), [`SearchSplitter.splitReading`](#searchsplittersplitreading), [`StartFinder.findNode`](#startfinderfindnode), [`StartFinder.findEdge`](#startfinderfindedge).*

```java 140
static Hint idHint(List<Hint> hints) {
    return hints.stream()
            .filter(hint -> hint.key().equals(MatchPlan.ID))
            .findFirst()
            .orElse(null);
}
```

- **Dòng 143.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `StartFinder.wantedIds`

*Ai gọi: [`StartFinder.findNodesById`](#startfinderfindnodesbyid), [`StartFinder.findEdgesById`](#startfinderfindedgesbyid).*

```java 147
private List<?> wantedIds(Hint id, Row row) {
    Object value = evaluator.value(id.value(), row);
    if (value == null) {
        return List.of();
    }
    return id.operator() == Operator.IN ? CypherValues.list(value) : List.of(value);
}
```

- **Dòng 152.** [`CypherValues.list`](gia-tri.md#cyphervalueslist): Giá trị này phải là danh sách.

### `StartFinder.search`

- Trả về: điều kiện để tìm trong kho, null nếu chắc chắn không có gì khớp

*Ai gọi: [`SearchSplitter.verticesAt`](#searchsplitterverticesat), [`SearchSplitter.edgesAt`](#searchsplitteredgesat), [`SearchSplitter.splitReading`](#searchsplittersplitreading), [`StartFinder.findNode`](#startfinderfindnode), [`StartFinder.findEdge`](#startfinderfindedge).*

```java 156
Search search(List<String> labels, List<Hint> hints, Row row) {
    List<Condition> conditions = new ArrayList<>();
    for (Hint hint : hints) {
        Object value = evaluator.value(hint.value(), row);
        if (value == null) {
            return null;
        }
        Object wanted = hint.operator() == Operator.IN ? CypherValues.list(value) : value;
        hint.condition(data.schema(), wanted).ifPresent(conditions::add);
    }
    return new Search(labels, conditions);
}
```

- **Dòng 160.** `if (value == null) {`: So sánh với null không bao giờ đúng, nên khỏi tìm.
- **Dòng 164.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`MatchPlan.Hint.condition`](ke-hoach.md#matchplanhintcondition): Điều kiện để tìm trong kho, khi đã biết giá trị.

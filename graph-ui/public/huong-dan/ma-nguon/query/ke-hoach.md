# Cypher: lập kế hoạch

Thuộc module [`query`](../query.md).

Trang này có 16 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`AccessPath.java`](#accesspathjava) | Record | Một cách tìm trong kho (Access Path): ra khoảng bao nhiêu, tốn chừng nào. |
| [`AccessPathEstimator.java`](#accesspathestimatorjava) | Lớp | Ước lượng việc tìm trong kho theo loại và theo những điều kiện mà chỉ mục có thể giúp. |
| [`CostEstimator.java`](#costestimatorjava) | Lớp | Ước lượng số dòng và chi phí của từng bước, từ kích cỡ thật của dữ liệu. |
| [`CountPlan.java`](#countplanjava) | Record | Câu chỉ hỏi có bao nhiêu đỉnh hoặc cạnh của vài loại, như `MATCH (n:người) RETURN count(n)`. |
| [`Hop.java`](#hopjava) | Record | Một cạnh của mẫu, kèm hai đỉnh ở hai đầu. |
| [`IndexAdvisor.java`](#indexadvisorjava) | Lớp | Câu phải đọc hết một loại vì thiếu chỉ mục thì nên thêm chỉ mục nào. |
| [`IndexHints.java`](#indexhintsjava) | Lớp | Nhận ra những điều kiện mà chỉ mục có thể giúp tìm nhanh hơn. |
| [`LabelSizes.java`](#labelsizesjava) | Lớp | Mỗi loại đỉnh, loại cạnh có khoảng bao nhiêu. |
| [`MatchPlan.java`](#matchplanjava) | Record | Thứ tự các bước để tìm một mẫu, do `Planner` chọn. |
| [`PlanAdvisor.java`](#planadvisorjava) | Lớp | Gom lời khuyên để người viết sửa câu hoặc thêm chỉ mục cho nhanh hơn. |
| [`PlanDraft.java`](#plandraftjava) | Lớp | Một bản kế hoạch đang viết dở: đã biết những biến nào, còn những cạnh và điều kiện nào chưa xét. |
| [`Planner.java`](#plannerjava) | Lớp | Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer). |
| [`SearchStart.java`](#searchstartjava) | Record | Một chỗ bắt đầu tìm được: một đỉnh hoặc một cạnh của mẫu. |
| [`ShortestPlanner.java`](#shortestplannerjava) | Lớp | Soạn bước tìm đường ngắn nhất. |
| [`PlanOperation.java`](#planoperationjava) | Lớp | Một bước của câu, để cho người dùng xem câu chạy thế nào. |
| [`ProfileMeter.java`](#profilemeterjava) | Lớp | Đo từng bước khi câu chạy bằng PROFILE. |

## `AccessPath.java`

*Record, 15 dòng, `query/cypher/plan/AccessPath.java`.*

Một cách tìm trong kho (Access Path): ra khoảng bao nhiêu, tốn chừng nào.

- `reads`: số dòng phải đọc; đọc xong mới lọc thì số này lớn hơn `rows`
- `index`: chỉ mục được dùng, null là không dùng cái nào
- `direct`: tới thẳng nơi cần tìm bằng ID hoặc khóa chính
- `counted`: những điều kiện đã được tính vào số dòng này

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Expr`](cu-phap.md#exprjava), [`Index`](../schema/kieu.md#indexjava).

### Khai báo

```java 15
record AccessPath(double rows, double reads, double cost, Index index, boolean direct, Set<Expr> counted) {}
```

- **Dòng 15.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

## `AccessPathEstimator.java`

*Lớp, 180 dòng, `query/cypher/plan/AccessPathEstimator.java`.*

Ước lượng việc tìm trong kho theo loại và theo những điều kiện mà chỉ mục có thể giúp.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`SearchEstimate`](../graphdata/kieu.md#searchestimatejava), [`MatchPlan.Hint`](#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Status`](../schema/kieu.md#statusjava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 23
final class AccessPathEstimator {
    /**
     * Chi phí để đọc một dòng khi đọc liền một mạch, và khi phải nhảy tới từng đỉnh. Đo bằng SpeedCheck rồi làm tròn.
     */
    static final double SCAN_COST = 1.5;

    static final double POINT_COST = 3;
    /** Mỗi lần tìm cả loại tốn thêm chừng này, để dữ liệu ít thì vẫn ưu tiên chỉ mục. */
    private static final double START_COST = 20;

    private final LimitedGraphSession data;
    private final Function<Expr, Object> constants;

    /** @param constants tính một biểu thức không dùng biến nào, null là chưa tính được */
    AccessPathEstimator(LimitedGraphSession data, Function<Expr, Object> constants) {
        this.data = data;
        this.constants = constants;
    }
```

- **Dòng 31.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 33.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 34.** `constants`: một vào, một ra.
- **Dòng 38.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `AccessPathEstimator.estimate`

Tìm trong những loại này, với những điều kiện này.

*Ai gọi: [`CostEstimator.accessPath`](#costestimatoraccesspath), [`CostEstimator.measuredShare`](#costestimatormeasuredshare).*

```java 43
AccessPath estimate(List<? extends Label> labels, List<Hint> hints) {
    for (Hint hint : hints) {
        if (hint.key().equals(MatchPlan.ID)) {
            return byId(hint);
        }
    }
    List<Condition> conditions = knownConditions(hints);
    double rows = 0;
    double reads = 0;
    double cost = START_COST;
    Index used = null;
    boolean direct = !labels.isEmpty();
    for (Label label : labels) {
        LabelPath path = pathIn(label, conditions, hints);
        rows += path.rows;
        reads += path.reads;
        cost += path.cost;
        direct &= path.direct;
        used = path.index == null ? used : path.index;
    }
    Set<Expr> counted =
            labels.isEmpty() ? Set.of() : hints.stream().map(Hint::source).collect(Collectors.toSet());
    return new AccessPath(rows, reads, cost, used, direct, counted);
}
```

- **Dòng 44.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 49.** [`AccessPathEstimator.knownConditions`](#accesspathestimatorknownconditions): Những điều kiện đã biết giá trị ngay từ lúc này, nên hỏi được kho số thật.
- **Dòng 61.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 64.** `of` của `Set`: tập hợp ghi sẵn, không sửa được. `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `toSet` của `Collectors`: gom thành tập hợp không trùng. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `AccessPathEstimator.byId`

*Ai gọi: [`AccessPathEstimator.estimate`](#accesspathestimatorestimate).*

```java 68
private AccessPath byId(Hint hint) {
    double size = 1;
    if (hint.operator() == Operator.IN && constant(hint.value()) instanceof Collection<?> items) {
        size = items.size();
    }
    return new AccessPath(size, size, size * POINT_COST, null, true, Set.of(hint.source()));
}
```

- **Dòng 70.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `AccessPathEstimator.knownConditions`

Những điều kiện đã biết giá trị ngay từ lúc này, nên hỏi được kho số thật.

*Ai gọi: [`AccessPathEstimator.estimate`](#accesspathestimatorestimate).*

```java 77
private List<Condition> knownConditions(List<Hint> hints) {
    List<Condition> conditions = new ArrayList<>();
    for (Hint hint : hints) {
        Object value = constant(hint.value());
        if (value != null && (hint.operator() != Operator.IN || value instanceof Collection<?>)) {
            hint.condition(data.schema(), value).ifPresent(conditions::add);
        }
    }
    return conditions;
}
```

- **Dòng 82.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. [`MatchPlan.Hint.condition`](#matchplanhintcondition): Điều kiện để tìm trong kho, khi đã biết giá trị.

### `AccessPathEstimator.constant`

*Ai gọi: [`AccessPathEstimator.byId`](#accesspathestimatorbyid), [`AccessPathEstimator.knownConditions`](#accesspathestimatorknownconditions).*

```java 88
private Object constant(Expr expr) {
    return ExprVariables.of(expr).isEmpty() ? constants.apply(expr) : null;
}
```

- **Dòng 89.** `18` hay `2 * 9` thì tính được ngay lúc lập kế hoạch.

### `AccessPathEstimator.LabelPath`

Phần của một loại trong `AccessPath`.

```java 93
private record LabelPath(double rows, double reads, double cost, Index index, boolean direct) {}
```

### `AccessPathEstimator.pathIn`

*Ai gọi: [`AccessPathEstimator.estimate`](#accesspathestimatorestimate).*

```java 95
private LabelPath pathIn(Label label, List<Condition> conditions, List<Hint> hints) {
    SearchEstimate estimate = data.estimate(label, conditions);
    Index index = estimate.index();
    double reads = estimate.rows();
    if (index == null && !estimate.key()) {
        // Giá trị chỉ biết khi chạy, ví dụ lấy từ dòng trước: đoán theo kiểu chỉ mục.
        index = usableIndex(label, hints);
        if (index != null) {
            reads = index.type() == Index.Type.UNIQUE ? 1 : Math.sqrt(reads);
        }
    }
    boolean direct = estimate.key() || exact(label, hints);
    if (direct) {
        reads = Math.min(1, reads);
    }
    double cost = reads * (index != null || direct ? POINT_COST : SCAN_COST);
    double rows = filtered(reads, coveredKeys(label, index, direct), hints);
    return new LabelPath(rows, reads, cost, index, direct);
}
```

- **Dòng 96.** `SearchEstimate estimate = data.estimate(label, conditions);`: Hỏi số thật: "loại này, điều kiện này thì khoảng bao nhiêu". Xem [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava).
- **Dòng 103.** `sqrt` của `Math`: căn bậc hai.
- **Dòng 106.** [`AccessPathEstimator.exact`](#accesspathestimatorexact): Điều kiện nói rõ mọi khóa chính nên chỉ có thể là một đỉnh.
- **Dòng 108.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 111.** [`AccessPathEstimator.filtered`](#accesspathestimatorfiltered): Những điều kiện mà chỉ mục không giúp thì được lọc ngay lúc đọc, nên cũng làm bớt dòng. [`AccessPathEstimator.coveredKeys`](#accesspathestimatorcoveredkeys): Những thuộc tính mà cách tìm này đã xét xong.

### `AccessPathEstimator.coveredKeys`

Những thuộc tính mà cách tìm này đã xét xong.

*Ai gọi: [`AccessPathEstimator.pathIn`](#accesspathestimatorpathin).*

```java 116
private static List<String> coveredKeys(Label label, Index index, boolean direct) {
    if (direct) {
        return label.keys();
    }
    return index == null ? List.of() : index.fields();
}
```

- **Dòng 118.** [`Label.keys`](../schema/kieu.md#labeljava): Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh.
- **Dòng 120.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `AccessPathEstimator.filtered`

Những điều kiện mà chỉ mục không giúp thì được lọc ngay lúc đọc, nên cũng làm bớt dòng.

*Ai gọi: [`AccessPathEstimator.pathIn`](#accesspathestimatorpathin).*

```java 124
private static double filtered(double reads, List<String> coveredKeys, List<Hint> hints) {
    double rows = reads;
    for (Hint hint : hints) {
        if (!coveredKeys.contains(hint.key())) {
            rows *= guessedShare(hint.operator());
        }
    }
    return rows;
}
```

- **Dòng 128.** [`AccessPathEstimator.guessedShare`](#accesspathestimatorguessedshare): Không có chỉ mục để hỏi thì đoán xem điều kiện giữ lại bao nhiêu phần.

### `AccessPathEstimator.guessedShare`

Không có chỉ mục để hỏi thì đoán xem điều kiện giữ lại bao nhiêu phần.

*Ai gọi: [`AccessPathEstimator.filtered`](#accesspathestimatorfiltered).*

```java 135
private static double guessedShare(Operator operator) {
    return switch (operator) {
        case LT, LTE, GT, GTE -> 0.3;
        case IN -> 0.2;
        default -> 0.1;
    };
}
```

- **Dòng 136.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 137.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `AccessPathEstimator.exact`

Điều kiện nói rõ mọi khóa chính nên chỉ có thể là một đỉnh.

*Ai gọi: [`AccessPathEstimator.pathIn`](#accesspathestimatorpathin), [`PlanDraft.findsOne`](#plandraftfindsone).*

```java 144
static boolean exact(Label label, List<Hint> hints) {
    return label instanceof VertexLabel vertex
            && !vertex.primaryKeys().isEmpty()
            && vertex.primaryKeys().stream().allMatch(key -> hasHint(hints, key, AccessPathEstimator::equality));
}
```

- **Dòng 147.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.

### `AccessPathEstimator.usableIndex`

*Ai gọi: [`AccessPathEstimator.pathIn`](#accesspathestimatorpathin).*

```java 150
private static Index usableIndex(Label label, List<Hint> hints) {
    return label.propertyIndexes().stream()
            .filter(index -> index.status() == Status.CREATED)
            .filter(index -> helps(index, hints))
            .findFirst()
            .orElse(null);
}
```

- **Dòng 153.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 154.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 155.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `AccessPathEstimator.helps`

*Ai gọi: [`AccessPathEstimator.usableIndex`](#accesspathestimatorusableindex).*

```java 158
private static boolean helps(Index index, List<Hint> hints) {
    String first = index.fields().getFirst();
    return switch (index.type()) {
        case UNIQUE ->
            index.fields().stream().allMatch(field -> hasHint(hints, field, AccessPathEstimator::equality));
        case SEARCH -> hasHint(hints, first, operator -> operator == Operator.SEARCH);
        case SECONDARY ->
            hasHint(
                    hints,
                    first,
                    operator -> equality(operator) || operator == Operator.IN || operator == Operator.CONTAINS);
        case RANGE, SHARD -> hasHint(hints, first, operator -> operator != Operator.SEARCH);
    };
}
```

- **Dòng 159.** `getFirst` của `List`: phần tử đầu.

### `AccessPathEstimator.equality`

*Ai gọi: [`AccessPathEstimator.exact`](#accesspathestimatorexact), [`AccessPathEstimator.helps`](#accesspathestimatorhelps).*

```java 173
private static boolean equality(Operator operator) {
    return operator == Operator.EQ;
}
```

### `AccessPathEstimator.hasHint`

*Ai gọi: [`AccessPathEstimator.exact`](#accesspathestimatorexact), [`AccessPathEstimator.helps`](#accesspathestimatorhelps).*

```java 177
private static boolean hasHint(List<Hint> hints, String key, Predicate<Operator> wanted) {
    return hints.stream().anyMatch(hint -> hint.key().equals(key) && wanted.test(hint.operator()));
}
```

- **Dòng 178.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

## `CostEstimator.java`

*Lớp, 165 dòng, `query/cypher/plan/CostEstimator.java`.*

Ước lượng số dòng và chi phí của từng bước, từ kích cỡ thật của dữ liệu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava), [`MatchPlan.Hint`](#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 15
final class CostEstimator {
    /** Chi phí để đi theo một cạnh. Đo bằng SpeedCheck rồi làm tròn. */
    private static final double WALK_COST = 1.5;

    /** Số bước nhiều nhất được tính khi mẫu không giới hạn, vì sau đó con số đã quá lớn để so sánh. */
    private static final int COUNTED_STEPS = 8;

    /** Chặn trên, để nhân mãi không ra vô cực. */
    static final double MOST = 1e15;

    private final Schema schema;
    private final LabelSizes labelSizes;
    private final AccessPathEstimator accessPaths;

    CostEstimator(Schema schema, LabelSizes labelSizes, AccessPathEstimator accessPaths) {
        this.schema = schema;
        this.labelSizes = labelSizes;
        this.accessPaths = accessPaths;
    }
```

- **Dòng 23.** `static final double MOST = 1e15;`: Trần, để nhân nhiều lần không thành vô cực.
- **Dòng 25.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 26.** `labelSizes`: [`LabelSizes`](#labelsizesjava). Mỗi loại đỉnh, loại cạnh có khoảng bao nhiêu.
- **Dòng 27.** `accessPaths`: [`AccessPathEstimator`](#accesspathestimatorjava). Ước lượng việc tìm trong kho theo loại và theo những điều kiện mà chỉ mục có thể giúp.

### `CostEstimator.accessPath`

*Ai gọi: [`PlanDraft.measure`](#plandraftmeasure).*

```java 35
AccessPath accessPath(SearchStart start) {
    List<? extends Label> labels = start.isNode() ? vertexLabels(start.labels()) : edgeLabels(start.labels());
    return accessPaths.estimate(labels, start.hints());
}
```

- **Dòng 37.** [`AccessPathEstimator.estimate`](#accesspathestimatorestimate): Tìm trong những loại này, với những điều kiện này.

### `CostEstimator.vertexLabels`

*Ai gọi: [`CostEstimator.accessPath`](#costestimatoraccesspath), [`CostEstimator.measuredShare`](#costestimatormeasuredshare).*

```java 40
private List<? extends Label> vertexLabels(List<String> names) {
    return names.isEmpty()
            ? schema.vertexLabels()
            : names.stream().distinct().map(schema::vertexLabel).toList();
}
```

- **Dòng 42.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 43.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `distinct` của `Stream`: bỏ phần tử trùng.

### `CostEstimator.edgeLabels`

*Ai gọi: [`CostEstimator.accessPath`](#costestimatoraccesspath), [`CostEstimator.degree`](#costestimatordegree), [`PlanDraft.learnLabels`](#plandraftlearnlabels).*

```java 46
List<EdgeLabel> edgeLabels(List<String> names) {
    return names.isEmpty()
            ? schema.edgeLabels()
            : names.stream().map(schema::edgeLabel).toList();
}
```

- **Dòng 48.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `CostEstimator.Walk`

Việc đi theo một cạnh của mẫu, tính cho một dòng.

- `ends`: mỗi dòng thành khoảng bao nhiêu dòng

```java 57
record Walk(double cost, double ends) {}
```

### `CostEstimator.walk`

Mỗi đỉnh có trung bình bao nhiêu cạnh kiểu này thì số dòng tăng lên bấy nhiêu lần.

- `backward`: đi từ phải sang trái so với mẫu
- `into`: đỉnh ở đầu kia cũng đã biết, nên chỉ giữ những cạnh tới đúng nó
- `types`: biến → những loại đỉnh nó có thể thuộc về, thiếu là không biết

*Ai gọi: [`PlanDraft.expand`](#plandraftexpand).*

```java 66
Walk walk(Hop hop, boolean backward, boolean into, Map<String, List<String>> types) {
    Pattern.Edge edge = hop.edge();
    Pattern.Node to = backward ? hop.left() : hop.right();
    double degree = degree(hop, backward, types);
    double reads = 0;
    double ends = edge.many() && edge.least() == 0 ? 1 : 0;
    double level = 1;
    for (long step = 1; step <= Math.min(edge.many() ? edge.most() : 1, COUNTED_STEPS); step++) {
        level = Math.min(MOST, level * degree);
        reads += level;
        if (!edge.many() || step >= edge.least()) {
            ends += level;
        }
    }
    if (into) {
        ends /= Math.max(1, labelSizes.vertices(types.getOrDefault(to.variable(), List.of())));
    }
    return new Walk(AccessPathEstimator.POINT_COST + reads * WALK_COST, ends);
}
```

- **Dòng 75.** `reads += level;`: Đi 3 bước, mỗi đỉnh 10 cạnh: 10 + 100 + 1000 lần đọc. Vì vậy mẫu `*` không giới hạn rất nguy hiểm.
- **Dòng 80.** `if (into) {`: Đầu kia đã biết thì chỉ một phần rất nhỏ khớp.
- **Dòng 81.** `max` của `Math`: lấy số lớn hơn. [`LabelSizes.vertices`](#labelsizesvertices): Rỗng là mọi loại. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `CostEstimator.degree`

Đoán: từ một đỉnh đi theo cạnh này thì gặp trung bình bao nhiêu đỉnh. Số này quyết định nên đi từ đầu nào.

*Ai gọi: [`CostEstimator.walk`](#costestimatorwalk).*

```java 86
private double degree(Hop hop, boolean backward, Map<String, List<String>> types) {
    Pattern.Edge edge = hop.edge();
    Pattern.Node from = backward ? hop.right() : hop.left();
    Pattern.Node to = backward ? hop.left() : hop.right();
    List<String> near = types.getOrDefault(from.variable(), List.of());
    List<String> far = edge.many() ? List.of() : types.getOrDefault(to.variable(), List.of());
    boolean out = edge.direction() != (backward ? Direction.OUT : Direction.IN);
    boolean in = edge.direction() != (backward ? Direction.IN : Direction.OUT);
    double degree = 0;
    for (EdgeLabel label : edgeLabels(hop.labels())) {
        if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
            continue;
        }
        if (out) {
            degree += degree(label, label.sourceLabel(), label.targetLabel(), near, far);
        }
        if (in) {
            degree += degree(label, label.targetLabel(), label.sourceLabel(), near, far);
        }
    }
    return degree;
}
```

- **Dòng 90.** Đỉnh bên này có thể thuộc loại nào. Trống là chưa biết.
- **Dòng 92.** Đi ngược mẫu thì chiều cũng đảo. Cạnh không ghi chiều thì cả `out` và `in` đều đúng.
- **Dòng 96.** `if (label.edgelabelType() == EdgeLabel.Type.PARENT) {`: Loại cha không có cạnh thật nào, chỉ các loại con có.
- **Dòng 97.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

### `CostEstimator.degree (2)`

*Ai gọi: [`CostEstimator.degree`](#costestimatordegree).*

```java 109
private double degree(EdgeLabel label, String start, String end, List<String> near, List<String> far) {
    boolean wrongStart = !near.isEmpty() && !near.contains(start);
    boolean wrongEnd = !far.isEmpty() && !far.contains(end);
    if (wrongStart || wrongEnd) {
        return 0;
    }
    double starts = labelSizes.vertices(near.isEmpty() ? List.of(start) : near);
    return labelSizes.edges(label.name()) / Math.max(1, starts);
}
```

- **Dòng 116.** `return labelSizes.edges(label.name()) / Math.max(1, starts);`: Số cạnh chia cho số đỉnh là số cạnh trung bình mỗi đỉnh. Đỉnh có rất nhiều cạnh thì sai lệch, đó là điểm yếu của mọi cách ước lượng trung bình.

### `CostEstimator.selectivity`

Điều kiện này giữ lại bao nhiêu phần. Có chỉ mục thì hỏi được số thật, còn không thì đoán theo kiểu so sánh.

Tỉ lệ dòng được giữ lại, từ 0 tới 1. *Selectivity* là từ các hệ quản trị dữ liệu đều dùng.

- `counted`: những điều kiện đã được tính vào số dòng từ trước

*Ai gọi: [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions).*

```java 124
double selectivity(Expr condition, Map<String, List<String>> types, Set<Expr> counted) {
    if (counted.contains(condition)) {
        return 1;
    }
    return switch (condition) {
        // Loại đã được tính khi tìm đỉnh và khi đi theo cạnh.
        case Expr.HasLabel _ -> 1;
        case Expr.UnaryOf(Expr.Unary operator, Expr operand) ->
            switch (operator) {
                case NOT -> Math.max(0.05, 1 - selectivity(operand, types, counted));
                case IS_NULL -> 0.1;
                default -> operand instanceof Expr.Variable ? 1 : 0.9;
            };
        case Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right) ->
            switch (operator) {
                case AND -> selectivity(left, types, counted) * selectivity(right, types, counted);
                case OR -> Math.min(1, selectivity(left, types, counted) + selectivity(right, types, counted));
                case NEQ -> 0.9;
                case LT, LTE, GT, GTE, IN, EQ -> measuredShare(condition, types);
                default -> 0.1;
            };
        case Expr.Call call when call.function().equals("search") -> measuredShare(condition, types);
        default -> 0.5;
    };
}
```

- **Dòng 140.** Coi hai điều kiện không liên quan nhau. Không chính xác, nhưng đủ để chọn đường.

### `CostEstimator.measuredShare`

*Ai gọi: [`CostEstimator.selectivity`](#costestimatorselectivity).*

```java 150
private double measuredShare(Expr condition, Map<String, List<String>> types) {
    for (Map.Entry<String, List<String>> type : types.entrySet()) {
        Hint hint = IndexHints.of(schema, condition, type.getKey());
        if (hint == null) {
            continue;
        }
        double all = Math.max(1, labelSizes.vertices(type.getValue()));
        if (hint.key().equals(MatchPlan.ID)) {
            return Math.min(1, 1 / all);
        }
        AccessPath path = accessPaths.estimate(vertexLabels(type.getValue()), List.of(hint));
        return Math.min(1, path.rows() / all);
    }
    return 0.1;
}
```

- **Dòng 151.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 152.** [`IndexHints.of`](#indexhintsof): Null nếu điều kiện này không nói về một thuộc tính của biến, hoặc chỉ mục không giúp được.

## `CountPlan.java`

*Record, 99 dòng, `query/cypher/plan/CountPlan.java`.*

Câu chỉ hỏi có bao nhiêu đỉnh hoặc cạnh của vài loại, như `MATCH (n:người) RETURN count(n)`. Câu như vậy chỉ cần đếm khóa trong kho, không đọc nội dung, nên đồ thị lớn cũng không vượt giới hạn đọc.

Đường tắt cho câu hay gặp nhất: "có bao nhiêu". Nhận ra câu dạng đó thì đếm khóa, không đọc nội dung. Neo4j cũng làm vậy với tên *count store*.

- `labels`: đếm những loại này, rỗng là mọi loại
- `column`: tên cột kết quả

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava), [`Clause`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 22
public record CountPlan(boolean edges, List<String> labels, String column) {
```

### `CountPlan.of`

Rỗng nếu câu hỏi nhiều hơn một phép đếm.

Toàn những phép kiểm "có gì khác thường không". Có một thứ thì trả về rỗng và câu chạy theo đường thường. Đường tắt chỉ được dùng khi **chắc chắn** ra cùng kết quả.

*Ai gọi: [`Interpreter.buildParts`](chay.md#interpreterbuildparts).*

```java 25
public static Optional<CountPlan> of(Schema schema, Clause.Statement statement) {
    if (statement.parts().size() != 1 || statement.parts().getFirst().size() != 2) {
        return Optional.empty();
    }
    if (!(statement.parts().getFirst().getFirst() instanceof Clause.Match match)
            || match.optional()
            || match.where() != null
            || match.patterns().size() != 1) {
        return Optional.empty();
    }
    if (!(statement.parts().getFirst().getLast() instanceof Clause.Project project)
            || project.columns().size() != 1
            || project.everything()
            || project.skip() != null
            || project.limit() != null
            || !project.order().isEmpty()) {
        return Optional.empty();
    }
    Pattern pattern = match.patterns().getFirst();
    Clause.Column column = project.columns().getFirst();
    if (!counts(column.value(), pattern)) {
        return Optional.empty();
    }
    if (pattern.edges().isEmpty()) {
        Pattern.Node node = pattern.nodes().getFirst();
        return node.properties().isEmpty()
                ? Optional.of(new CountPlan(false, node.labels(), column.name()))
                : Optional.empty();
    }
    return pattern.edges().size() == 1 ? edges(schema, pattern, column.name()) : Optional.empty();
}
```

- **Dòng 27.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 30.** `|| match.optional()`: `OPTIONAL MATCH` không tìm thấy gì thì vẫn cho dòng đi tiếp, các biến mới là null. Giống `LEFT JOIN` của SQL.
- **Dòng 35.** `getLast` của `List`: phần tử cuối.
- **Dòng 45.** [`CountPlan.counts`](#countplancounts): `count(*)`, hoặc count của một đỉnh, cạnh trong mẫu: những thứ này không bao giờ null.
- **Dòng 51.** `of` của `Optional`: gói một giá trị chắc chắn có.

### `CountPlan.counts`

`count(*)`, hoặc count của một đỉnh, cạnh trong mẫu: những thứ này không bao giờ null.

*Ai gọi: [`CountPlan.of`](#countplanof).*

```java 58
private static boolean counts(Expr value, Pattern pattern) {
    if (!(value instanceof Expr.Call call) || !call.function().equals("count") || call.distinct()) {
        return false;
    }
    if (call.arguments().isEmpty()) {
        return true;
    }
    return call.arguments().getFirst() instanceof Expr.Variable(String name)
            && Stream.concat(
                            pattern.nodes().stream().map(Pattern.Node::variable),
                            pattern.edges().stream().map(Pattern.Edge::variable))
                    .anyMatch(name::equals);
}
```

- **Dòng 59.** `call.distinct()`: `count(DISTINCT …)` phải nhìn giá trị, không đếm khóa được.
- **Dòng 66.** `concat` của `Stream`: nối hai dòng phần tử.

### `CountPlan.edges`

*Ai gọi: [`CountPlan.of`](#countplanof).*

```java 72
private static Optional<CountPlan> edges(Schema schema, Pattern pattern, String column) {
    Pattern.Edge edge = pattern.edges().getFirst();
    Pattern.Node left = pattern.nodes().getFirst();
    Pattern.Node right = pattern.nodes().getLast();
    boolean plain = !edge.many()
            && edge.direction() != Direction.BOTH
            && edge.properties().isEmpty()
            && left.properties().isEmpty()
            && right.properties().isEmpty()
            && pattern.choice() == Pattern.Choice.EVERY
            && !left.variable().equals(right.variable());
    if (!plain) {
        return Optional.empty();
    }
    Pattern.Node source = edge.direction() == Direction.OUT ? left : right;
    Pattern.Node target = edge.direction() == Direction.OUT ? right : left;
    Stream<EdgeLabel> asked = edge.labels().isEmpty()
            ? schema.edgeLabels().stream()
            : edge.labels().stream().flatMap(label -> schema.family(schema.edgeLabel(label)).stream());
    // Loại của hai đầu do schema quy định, nên chỉ cần giữ những loại cạnh nối đúng hai loại đỉnh đang hỏi.
    Set<String> labels = asked.filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .filter(label -> (source.labels().isEmpty() || source.labels().contains(label.sourceLabel()))
                    && (target.labels().isEmpty() || target.labels().contains(label.targetLabel())))
            .map(EdgeLabel::name)
            .collect(Collectors.toSet());
    return labels.isEmpty() ? Optional.empty() : Optional.of(new CountPlan(true, List.copyOf(labels), column));
}
```

- **Dòng 82.** `!left.variable().equals(right.variable())`: `(a)-->(a)` là cạnh nối đỉnh với chính nó, phải xem từng cạnh.
- **Dòng 89.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 90.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.
- **Dòng 97.** `return labels.isEmpty() ? Optional.empty()`: Danh sách rỗng ở nơi đếm lại có nghĩa "mọi loại", nên trường hợp này phải để đường thường trả lời. `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

## `Hop.java`

*Record, 23 dòng, `query/cypher/plan/Hop.java`.*

Một cạnh của mẫu, kèm hai đỉnh ở hai đầu.

- `labels`: tên mọi loại cạnh khớp được, đã kể cả loại con; rỗng là mọi loại
- `pattern`: mẫu chứa cạnh này

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ExprText`](cu-phap.md#exprtextjava), [`Pattern`](cu-phap.md#patternjava), [`Pattern.Choice`](cu-phap.md#patternjava).

### Khai báo

Một cạnh của mẫu, kèm hai đỉnh ở hai đầu.

```java 14
record Hop(Pattern.Edge edge, List<String> labels, Pattern.Node left, Pattern.Node right, Pattern pattern) {
```

### `Hop.shortest`

*Ai gọi: [`PlanDraft.priority`](#plandraftpriority), [`PlanDraft.follow`](#plandraftfollow).*

```java 15
boolean shortest() {
    return pattern.choice() != Choice.EVERY;
}
```

### `Hop.text`

Viết lại như trong câu, ví dụ `(a)-[:quen]->(b)`.

*Ai gọi: [`PlanDraft.findEdge`](#plandraftfindedge), [`PlanDraft.expand`](#plandraftexpand), [`ShortestPlanner.describe`](#shortestplannerdescribe).*

```java 20
String text() {
    return ExprText.of(left) + ExprText.of(edge) + ExprText.of(right);
}
```

## `IndexAdvisor.java`

*Lớp, 78 dòng, `query/cypher/plan/IndexAdvisor.java`.*

Câu phải đọc hết một loại vì thiếu chỉ mục thì nên thêm chỉ mục nào.

Không chỉ báo chậm mà nói luôn phải làm gì, kèm câu lệnh để bấm chạy.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`MatchPlan.Hint`](#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`QueryPlan.Advice`](hop-dong.md#queryplanjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 17
final class IndexAdvisor {
    private IndexAdvisor() {}
```

### `IndexAdvisor.advise`

Rỗng nếu điều kiện này không nói về `variable`, hoặc có thêm chỉ mục cũng không nhanh hơn.

*Ai gọi: [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart).*

```java 21
static Optional<Advice> advise(Schema schema, Label label, Expr condition, String variable) {
    if (condition instanceof Expr.BinaryOf(Expr.Binary operator, Expr left, Expr _)
            && (operator == Expr.Binary.CONTAINS
                    || operator == Expr.Binary.STARTS_WITH
                    || operator == Expr.Binary.ENDS_WITH)) {
        String key = IndexHints.key(schema, left, variable);
        return usable(label, key)
                .filter(property -> property.dataType() == DataType.TEXT)
                .map(property -> advice(
                        label,
                        key,
                        Index.Type.SEARCH,
                        ". Sau đó viết search(" + ExprText.name(variable) + "." + key + ", '…') thay cho "
                                + operator.name().replace('_', ' ')));
    }
    Hint hint = IndexHints.of(schema, condition, variable);
    if (hint == null) {
        return Optional.empty();
    }
    return usable(label, hint.key())
            .flatMap(property -> type(hint, property))
            .map(type -> advice(label, hint.key(), type, ""));
}
```

- **Dòng 23.** `&& (operator == Expr.Binary.CONTAINS`: Tìm một đoạn chữ thì chỉ mục thường không giúp được. Khuyên dùng chỉ mục SEARCH và viết lại câu.
- **Dòng 26.** [`IndexHints.key`](#indexhintskey): Tên thuộc tính của biến mà biểu thức này lấy, null nếu là thứ khác.
- **Dòng 28.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 29.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có.
- **Dòng 36.** [`IndexHints.of`](#indexhintsof): Null nếu điều kiện này không nói về một thuộc tính của biến, hoặc chỉ mục không giúp được.
- **Dòng 41.** `flatMap` của `Optional`: như `map`, khi hàm đổi cũng trả về "có thể không có".

### `IndexAdvisor.usable`

*Ai gọi: [`IndexAdvisor.advise`](#indexadvisoradvise).*

```java 45
private static Optional<Property> usable(Label label, String key) {
    return key == null ? Optional.empty() : label.property(key);
}
```

### `IndexAdvisor.type`

*Ai gọi: [`IndexAdvisor.advise`](#indexadvisoradvise).*

```java 49
private static Optional<Index.Type> type(Hint hint, Property property) {
    boolean ordered = property.dataType().ordered() && property.single();
    return switch (hint.operator()) {
        case EQ, IN, CONTAINS -> Optional.of(ordered ? Index.Type.RANGE : Index.Type.SECONDARY);
        case LT, LTE, GT, GTE -> ordered ? Optional.of(Index.Type.RANGE) : Optional.empty();
        case SEARCH -> Optional.of(Index.Type.SEARCH);
        default -> Optional.empty();
    };
}
```

- **Dòng 50.** [`PropertyKey.DataType.ordered`](../schema/kieu.md#propertykeydatatypeordered): Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".
- **Dòng 52.** `ordered ? Index.Type.RANGE : Index.Type.SECONDARY`: RANGE dùng được cho cả "bằng" và "lớn hơn", nên kiểu có thứ tự thì chọn nó.

### `IndexAdvisor.advice`

*Ai gọi: [`IndexAdvisor.advise`](#indexadvisoradvise).*

```java 59
private static Advice advice(Label label, String key, Index.Type type, String more) {
    String kind = switch (type) {
        case RANGE -> "RANGE";
        case SEARCH -> "SEARCH";
        default -> "SECONDARY";
    };
    String script = "schema.indexLabel('%s_theo_%s').%s('%s').by('%s').%s().create();"
            .formatted(
                    label.name(),
                    key,
                    label instanceof EdgeLabel ? "onE" : "onV",
                    label.name(),
                    key,
                    kind.toLowerCase(Locale.ROOT));
    return new Advice(
            "Phải đọc hết loại '" + label.name() + "' vì thuộc tính '" + key + "' chưa có chỉ mục. Thêm chỉ mục "
                    + kind + " cho nó thì nhanh hơn" + more,
            script);
}
```

- **Dòng 66.** `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.
- **Dòng 72.** `toLowerCase` của `String`: đổi về chữ thường.

## `IndexHints.java`

*Lớp, 80 dòng, `query/cypher/plan/IndexHints.java`.*

Nhận ra những điều kiện mà chỉ mục có thể giúp tìm nhanh hơn.

Từ điều kiện `a.tuoi > 18` rút ra "thuộc tính tuoi, phép lớn hơn, giá trị 18" để hỏi chỉ mục.

**Dùng của dự án:** [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`MatchPlan.Hint`](#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`Expr.Binary`](cu-phap.md#exprjava), [`Expr.BinaryOf`](cu-phap.md#exprjava), [`Expr.PropertyOf`](cu-phap.md#exprjava), [`Expr.Variable`](cu-phap.md#exprjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 15
final class IndexHints {
    private IndexHints() {}
```

### `IndexHints.of`

Null nếu điều kiện này không nói về một thuộc tính của biến, hoặc chỉ mục không giúp được.

*Ai gọi: [`CostEstimator.measuredShare`](#costestimatormeasuredshare), [`IndexAdvisor.advise`](#indexadvisoradvise), [`PlanDraft.hints`](#plandrafthints).*

```java 19
static Hint of(Schema schema, Expr condition, String variable) {
    if (condition instanceof Expr.Call call && call.function().equals("search")) {
        String key = key(schema, call.arguments().getFirst(), variable);
        return key == null
                ? null
                : new Hint(key, Operator.SEARCH, call.arguments().getLast(), condition);
    }
    if (!(condition instanceof BinaryOf(Binary operator, Expr left, Expr right))) {
        return null;
    }
    Hint hint = hint(key(schema, left, variable), forward(operator), right, condition);
    return hint != null ? hint : hint(key(schema, right, variable), backward(operator), left, condition);
}
```

- **Dòng 21.** [`IndexHints.key`](#indexhintskey): Tên thuộc tính của biến mà biểu thức này lấy, null nếu là thứ khác.
- **Dòng 26.** `x instanceof Kiểu(a, b)`: đúng kiểu thì tách luôn các phần bên trong ra `a`, `b`.
- **Dòng 29.** Thử coi thuộc tính ở vế trái, không được thì thử vế phải.
- **Dòng 30.** [`IndexHints.backward`](#indexhintsbackward): Khi thuộc tính nằm ở vế phải: `5 < n.tuổi` là `n.tuổi > 5`.

### `IndexHints.hint`

*Ai gọi: [`IndexHints.of`](#indexhintsof).*

```java 33
private static Hint hint(String key, Operator operator, Expr value, Expr source) {
    if (operator == null || key == null) {
        return null;
    }
    boolean usable = !key.equals(MatchPlan.ID) || operator == Operator.EQ || operator == Operator.IN;
    return usable ? new Hint(key, operator, value, source) : null;
}
```

- **Dòng 37.** ID chỉ tra được bằng "đúng bằng", không tra được "lớn hơn".

### `IndexHints.key`

Tên thuộc tính của biến mà biểu thức này lấy, null nếu là thứ khác.

*Ai gọi: [`IndexAdvisor.advise`](#indexadvisoradvise), [`IndexHints.of`](#indexhintsof).*

```java 42
static String key(Schema schema, Expr expr, String variable) {
    Expr self = new Variable(variable);
    return switch (expr) {
        // Kết quả thuật toán không có chỉ mục nên không giúp tìm nhanh hơn.
        case PropertyOf(Expr owner, String key)
        when owner.equals(self) && !AlgorithmResults.isResult(key) ->
            SemanticChecker.isId(schema, key) ? MatchPlan.ID : key;
        case Expr.Call call
        when (call.function().equals("id") || call.function().equals("elementid"))
                && call.arguments().getFirst().equals(self) -> MatchPlan.ID;
        default -> null;
    };
}
```

- **Dòng 47.** [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 48.** [`SemanticChecker.isId`](cu-phap.md#semanticcheckerisid): Tên này chỉ ID chứ không phải một thuộc tính: `~id` thì luôn vậy, còn `id` thì khi schema không có thuộc tính tên id.

### `IndexHints.forward`

Đổi phép so sánh của Cypher sang phép mà kho dữ liệu hiểu.

*Ai gọi: [`IndexHints.of`](#indexhintsof).*

```java 56
private static Operator forward(Binary operator) {
    return switch (operator) {
        case EQ -> Operator.EQ;
        case LT -> Operator.LT;
        case LTE -> Operator.LTE;
        case GT -> Operator.GT;
        case GTE -> Operator.GTE;
        case IN -> Operator.IN;
        default -> null;
    };
}
```

- **Dòng 64.** `default -> null;`: Những phép khác như `CONTAINS` không tra được bằng chỉ mục, nên không thành lời gợi ý.

### `IndexHints.backward`

Khi thuộc tính nằm ở vế phải: `5 < n.tuổi` là `n.tuổi > 5`.

*Ai gọi: [`IndexHints.of`](#indexhintsof).*

```java 69
private static Operator backward(Binary operator) {
    return switch (operator) {
        case EQ -> Operator.EQ;
        case LT -> Operator.GT;
        case LTE -> Operator.GTE;
        case GT -> Operator.LT;
        case GTE -> Operator.LTE;
        case IN -> Operator.CONTAINS;
        default -> null;
    };
}
```

- **Dòng 76.** `case IN -> Operator.CONTAINS;`: `'vip' IN n.nhan` nghĩa là danh sách `nhan` có chứa `vip`.

## `LabelSizes.java`

*Lớp, 43 dòng, `query/cypher/plan/LabelSizes.java`.*

Mỗi loại đỉnh, loại cạnh có khoảng bao nhiêu. Hỏi kho một lần rồi nhớ tới hết câu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Label`](../schema/kieu.md#labeljava).

### Khai báo

```java 11
final class LabelSizes {
    private final LimitedGraphSession data;
    private final Map<String, Double> vertices = new HashMap<>();
    private final Map<String, Double> edges = new HashMap<>();

    LabelSizes(LimitedGraphSession data) {
        this.data = data;
    }
```

- **Dòng 12.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 13.** `vertices`: bảng tra từ khóa ra giá trị.

### `LabelSizes.vertices`

Rỗng là mọi loại.

*Ai gọi: [`CostEstimator.walk`](#costestimatorwalk), [`CostEstimator.degree`](#costestimatordegree-2), [`CostEstimator.measuredShare`](#costestimatormeasuredshare).*

```java 21
double vertices(Collection<String> labels) {
    Collection<String> asked = labels.isEmpty()
            ? data.schema().vertexLabels().stream().map(Label::name).toList()
            : labels;
    return asked.stream()
            .mapToDouble(name -> count(name, vertices, data.schema().vertexLabels()))
            .sum();
}
```

- **Dòng 23.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 26.** `mapToDouble` của `Stream`: đổi từng phần tử thành số thực.

### `LabelSizes.edges`

*Ai gọi: [`CostEstimator.degree`](#costestimatordegree-2).*

```java 30
double edges(String label) {
    return count(label, edges, data.schema().edgeLabels());
}
```

- **Dòng 31.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `LabelSizes.count`

*Ai gọi: [`LabelSizes.vertices`](#labelsizesvertices), [`LabelSizes.edges`](#labelsizesedges).*

```java 34
private double count(String name, Map<String, Double> known, List<? extends Label> labels) {
    return known.computeIfAbsent(
            name,
            _ -> labels.stream()
                    .filter(label -> label.name().equals(name))
                    .findFirst()
                    .map(label -> (double) data.estimate(label, List.of()).rows())
                    .orElse(0.0));
}
```

- **Dòng 35.** `return known.computeIfAbsent(`: Một câu hỏi cùng con số này hàng chục lần khi so các cách đi. Hỏi một lần rồi nhớ. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.
- **Dòng 40.** [`LimitedGraphSession.estimate`](../execution/hop-dong.md#limitedgraphsessionestimate): Như `GraphReadSession.estimate`.

## `MatchPlan.java`

*Record, 99 dòng, `query/cypher/plan/MatchPlan.java`.*

Thứ tự các bước để tìm một mẫu, do `Planner` chọn. Điều kiện nào kiểm tra được thì kiểm tra ngay, để không đi tiếp từ những chỗ chắc chắn không khớp.

Kết quả của việc lập kế hoạch: một danh sách bước. Mẫu *Command*: mỗi bước là một đối tượng dữ liệu, còn cách làm nằm ở [`PatternMatcher`](tim-mau.md#patternmatcherjava).

- `operations`: mô tả của từng bước để giải thích cho người dùng, null nếu không ai cần

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`PlanOperation`](#planoperationjava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 19
public record MatchPlan(List<Step> steps, List<PlanOperation> operations) {
    /** Tên dùng cho điều kiện về ID, vì ID không phải một thuộc tính. */
    public static final String ID = "~id";
```

### `MatchPlan.Step`

Một bước của kế hoạch. Các bước được chạy lần lượt, bước sau dùng những gì bước trước tìm được.

```java 24
public sealed interface Step {}
```

- **Dòng 24.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `MatchPlan.FindNode`

Tìm trong cả đồ thị, theo loại và theo những điều kiện mà chỉ mục có thể giúp.

```java 27
public record FindNode(Pattern.Node node, List<Hint> hints) implements Step {}
```

- **Dòng 27.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.FindEdge`

Như trên với cạnh, tìm được cạnh thì biết luôn hai đầu. `others` là các cạnh không được trùng với nó.

```java 30
public record FindEdge(
        Pattern.Edge edge,
        List<String> labels,
        Pattern.Node left,
        Pattern.Node right,
        boolean known,
        List<Hint> hints,
        List<String> others)
        implements Step {}
```

- **Dòng 30.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.Expand`

Đi theo cạnh từ một đỉnh đã biết.

- `backward`: đang đi ngược từ phải sang trái so với mẫu
- `known`: đỉnh ở đầu kia cũng đã biết, chỉ cần kiểm tra

Bước hay gặp nhất: đang đứng ở một đỉnh, đi theo cạnh sang đỉnh kia.

```java 46
public record Expand(
        Pattern.Edge edge,
        List<String> labels,
        Pattern.Node from,
        Pattern.Node to,
        boolean backward,
        boolean known,
        List<String> others)
        implements Step {}
```

- **Dòng 46.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.Shortest`

Tìm đường ngắn nhất giữa hai đỉnh đã biết, trong những đường đạt mọi điều kiện của câu.

- `links`: điều kiện của từng cạnh, `nodes` là của từng đỉnh kể cả hai đầu; được kiểm tra ngay trong lúc tìm
- `whole`: điều kiện chỉ kiểm tra được khi đã có cả đường

```java 63
public record Shortest(
        Pattern pattern,
        List<String> labels,
        List<Each> links,
        List<Each> nodes,
        List<Expr> whole,
        List<String> others)
        implements Step {
```

- **Dòng 63.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.Shortest.edge`

*Ai gọi: [`ShortestPathFinder.find`](tim-mau.md#shortestpathfinderfind), [`ShortestPathFinder.usableEdges`](tim-mau.md#shortestpathfinderusableedges), [`ShortestPathFinder.bindEdges`](tim-mau.md#shortestpathfinderbindedges).*

```java 71
public Pattern.Edge edge() {
    return pattern.edges().getFirst();
}
```

### `MatchPlan.Each`

Điều kiện mà mỗi cạnh hoặc mỗi đỉnh của đường đi phải đạt, khi nó mang tên `variable`.

```java 77
public record Each(String variable, Expr condition) {}
```

### `MatchPlan.Filter`

Bỏ những dòng không đạt điều kiện này.

```java 80
public record Filter(Expr condition) implements Step {}
```

- **Dòng 80.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.NamePath`

Đặt tên cho cả đường đi, sau khi mọi đỉnh và cạnh của nó đã được tìm thấy.

```java 83
public record NamePath(Pattern pattern) implements Step {}
```

- **Dòng 83.** `implements`: [`Step`](#matchplanjava) (Một bước của kế hoạch).

### `MatchPlan.Hint`

Điều kiện dạng `biến.key operator value`, tính được giá trị trước khi tìm biến đó.

- `source`: cả điều kiện, như trong câu

```java 90
public record Hint(String key, Operator operator, Expr value, Expr source) {
```

- **Dòng 90.** `Expr value`: Là biểu thức chứ chưa phải giá trị, vì có thể phụ thuộc dòng trước: `MATCH (b {ma: a.ma_ban})`.

### `MatchPlan.Hint.condition`

Điều kiện để tìm trong kho, khi đã biết giá trị. Rỗng là không giúp được gì cho việc tìm.

*Ai gọi: [`StartFinder.search`](tim-mau.md#startfindersearch), [`AccessPathEstimator.knownConditions`](#accesspathestimatorknownconditions).*

```java 92
public Optional<Condition> condition(Schema schema, Object value) {
    if (operator != Operator.SEARCH) {
        return LimitedGraphSession.condition(schema.property(key), operator, value);
    }
    return value instanceof String ? Optional.of(new Condition(key, operator, value)) : Optional.empty();
}
```

- **Dòng 94.** [`LimitedGraphSession.condition`](../execution/hop-dong.md#limitedgraphsessioncondition): Đổi một phép so sánh trong câu thành điều kiện mà miền element tìm được, có thể bằng chỉ mục.
- **Dòng 96.** Các từ để tìm thì giữ nguyên, không đổi sang kiểu của thuộc tính.

## `PlanAdvisor.java`

*Lớp, 67 dòng, `query/cypher/plan/PlanAdvisor.java`.*

Gom lời khuyên để người viết sửa câu hoặc thêm chỉ mục cho nhanh hơn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`QueryPlan.Advice`](hop-dong.md#queryplanjava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 14
final class PlanAdvisor {
    /** Từ chừng này dòng thì mới đáng khuyên thêm chỉ mục. */
    private static final int MANY_ROWS = 1000;

    private final Schema schema;
    private final Set<Advice> advice = new LinkedHashSet<>();

    PlanAdvisor(Schema schema) {
        this.schema = schema;
    }
```

- **Dòng 18.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 19.** `advice`: tập hợp không trùng.

### `PlanAdvisor.advice`

*Ai gọi: [`Planner.advice`](#planneradvice).*

```java 25
List<Advice> advice() {
    return List.copyOf(advice);
}
```

### `PlanAdvisor.adviseDisconnected`

Mẫu có một phần không nối với những phần đã tìm trước đó.

*Ai gọi: [`PlanDraft.measure`](#plandraftmeasure).*

```java 30
void adviseDisconnected(SearchStart start) {
    boolean linkedByCondition = start.hints().stream()
            .anyMatch(hint -> !ExprVariables.of(hint.value()).isEmpty());
    if (!linkedByCondition) {
        add("Các phần của mẫu không nối với nhau, nên mỗi dòng của phần trước lại phải ghép với mọi " + start.text()
                + ". Hãy nối chúng bằng một cạnh hoặc một điều kiện");
    }
}
```

- **Dòng 32.** [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.
- **Dòng 34.** [`SearchStart.text`](#searchstarttext): Viết lại như trong câu.

### `PlanAdvisor.adviseSlowStart`

- `conditions`: những điều kiện của câu chưa được xét, có thể nhờ chỉ mục giúp

*Ai gọi: [`PlanDraft.measure`](#plandraftmeasure).*

```java 40
void adviseSlowStart(SearchStart start, AccessPath path, List<Expr> conditions) {
    if (path.direct() || path.index() != null || path.reads() < MANY_ROWS) {
        return;
    }
    if (start.labels().isEmpty()) {
        String example = start.isNode() ? "(n:`tên loại`)" : "-[:`tên loại`]->";
        add("Chưa nói rõ loại của " + start.text() + " nên phải đọc cả đồ thị. Hãy ghi loại vào, ví dụ " + example);
        return;
    }
    for (String name : start.labels()) {
        Label label = start.isNode() ? schema.vertexLabel(name) : schema.edgeLabel(name);
        for (Expr condition : conditions) {
            IndexAdvisor.advise(schema, label, condition, start.variable()).ifPresent(advice::add);
        }
    }
}
```

- **Dòng 52.** [`IndexAdvisor.advise`](#indexadvisoradvise): Rỗng nếu điều kiện này không nói về `variable`, hoặc có thêm chỉ mục cũng không nhanh hơn.

### `PlanAdvisor.adviseUnlimitedWalk`

*Ai gọi: [`PlanDraft.expand`](#plandraftexpand).*

```java 57
void adviseUnlimitedWalk(Hop hop) {
    if (hop.edge().many() && hop.edge().most() == Long.MAX_VALUE) {
        add("Mẫu " + ExprText.of(hop.edge())
                + " không có số bước tối đa nên có thể đi khắp đồ thị. Hãy đặt giới hạn, ví dụ *1..3");
    }
}
```

### `PlanAdvisor.add`

*Ai gọi: [`PlanAdvisor.adviseDisconnected`](#planadvisoradvisedisconnected), [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart), [`PlanAdvisor.adviseUnlimitedWalk`](#planadvisoradviseunlimitedwalk).*

```java 64
private void add(String text) {
    advice.add(new Advice(text, null));
}
```

## `PlanDraft.java`

*Lớp, 503 dòng, `query/cypher/plan/PlanDraft.java`.*

Một bản kế hoạch đang viết dở: đã biết những biến nào, còn những cạnh và điều kiện nào chưa xét. Muốn thử một hướng thì chép ra bản khác rồi viết tiếp trên đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `BiConsumer` (nhận hai thứ, không trả gì), `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`MatchPlan.Expand`](#matchplanjava), [`MatchPlan.Filter`](#matchplanjava), [`MatchPlan.FindEdge`](#matchplanjava), [`MatchPlan.FindNode`](#matchplanjava), [`MatchPlan.Hint`](#matchplanjava), [`MatchPlan.NamePath`](#matchplanjava), [`MatchPlan.Step`](#matchplanjava), [`PlanOperation`](#planoperationjava), [`PlanOperation.Kind`](#planoperationjava), [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`Pattern`](cu-phap.md#patternjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

Bản nháp. `private final class` không có `static` nên dùng được các trường của [`Planner`](#plannerjava).

```java 36
final class PlanDraft {
    /** Mẫu nhiều cạnh hơn thế này thì không thử mọi cách nữa, vì số cách tăng rất nhanh. */
    private static final int MOST_TRIED_HOPS = 10;

    /** Tìm đường ngắn nhất phải đi qua nhiều đỉnh mà không biết trước là bao nhiêu, nên coi như tốn chừng này. */
    private static final double SHORTEST_COST = 500;

    private static final double FILTER_COST = 0.2;

    private final Schema schema;
    private final CostEstimator estimator;
    /** Null là không ai cần lời khuyên. */
    private final PlanAdvisor advisor;

    private final List<Pattern> patterns;
    private final List<Pattern.Node> nodes = new ArrayList<>();
    /** Biến này là đỉnh thuộc những loại nào, thiếu là không biết. */
    private final Map<String, List<String>> types = new HashMap<>();
    /**
     * Biến này đã tìm được bằng cách nào thì chắc chắn chỉ có thể thuộc những loại này, nên không phải kiểm tra loại
     * nữa.
     */
    private final Map<String, Set<String>> certainLabels = new HashMap<>();

    /** Những cạnh của mẫu chưa đi. */
    private final List<Hop> hops = new ArrayList<>();
    /** Biến của mẫu này còn chưa có giá trị. */
    private final Set<String> unknown = new HashSet<>();
    /** Những điều kiện chưa xét. */
    private final List<Expr> waiting = new ArrayList<>();

    private final List<String> usedEdges = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    /** Mô tả của từng bước, null nếu không ai cần. */
    private final List<PlanOperation> operations;
    /** Những điều kiện đã được tính vào số dòng, dù chưa xét. */
    private final Set<Expr> counted = new HashSet<>();

    private final boolean measured;
    private double rows = 1;
    private double cost;
```

- **Dòng 45.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 46.** `estimator`: [`CostEstimator`](#costestimatorjava). Ước lượng số dòng và chi phí của từng bước, từ kích cỡ thật của dữ liệu.
- **Dòng 50.** `patterns`: danh sách có thứ tự.
- **Dòng 63.** `private final Set<String> unknown = new HashSet<>();`: Biến chưa tìm ra. Tập này rỗng là xong mẫu.
- **Dòng 65.** `private final List<Expr> waiting = new ArrayList<>();`: Điều kiện chưa kiểm được vì chưa đủ biến. Có đủ biến là đưa ra kiểm ngay.
- **Dòng 75.** `private double rows = 1;`: Ước lượng số dòng ở chỗ này.
- **Dòng 76.** `private double cost;`: Tổng chi phí tới giờ.

### `PlanDraft (tạo)`

Hàm tạo **chép**. Bộ lập kế hoạch thử nhiều cách đi; mỗi cách là một bản nháp, và rẽ nhánh thì chép bản nháp ra.

- `where`: điều kiện của câu, null là không có
- `bound`: biến nào đã có giá trị từ trước
- `rowsBefore`: số dòng đang có, null là không cần ước lượng và mô tả

*Ai gọi: [`Planner.plan`](#plannerplan), [`Planner.explain`](#plannerexplain).*

```java 83
PlanDraft(Planner.Tools tools, List<Pattern> patterns, Expr where, Predicate<String> bound, Double rowsBefore) {
    this.schema = tools.schema();
    this.estimator = tools.estimator();
    this.advisor = rowsBefore == null ? null : tools.advisor();
    this.patterns = patterns;
    this.operations = rowsBefore == null ? null : new ArrayList<>();
    this.measured = rowsBefore != null;
    if (rowsBefore != null) {
        rows = rowsBefore;
    }
    for (Pattern pattern : patterns) {
        addPattern(pattern, bound);
    }
    addConditions(where);
}
```

- **Dòng 88.** Bản chép chỉ để tính giá, không ghi lại từng bước, nên nhẹ hơn.
- **Dòng 96.** [`PlanDraft.addConditions`](#plandraftaddconditions): Tách các vế nối bằng AND ra, để vế nào xét được thì xét sớm.

### `PlanDraft (tạo) (2)`

Bản chép để thử: có tính chi phí nhưng không mô tả.

*Ai gọi: [`PlanDraft.cheapest`](#plandraftcheapest).*

```java 100
private PlanDraft(PlanDraft other) {
    this.schema = other.schema;
    this.estimator = other.estimator;
    this.advisor = null;
    this.patterns = other.patterns;
    this.operations = null;
    this.measured = true;
    this.rows = other.rows;
    this.cost = other.cost;
    nodes.addAll(other.nodes);
    types.putAll(other.types);
    certainLabels.putAll(other.certainLabels);
    hops.addAll(other.hops);
    unknown.addAll(other.unknown);
    waiting.addAll(other.waiting);
    usedEdges.addAll(other.usedEdges);
    counted.addAll(other.counted);
}
```

- **Dòng 109.** `nodes.addAll(other.nodes);`: Chép nội dung chứ không dùng chung, để sửa bản này không đụng bản kia.

### `PlanDraft.addPattern`

*Ai gọi: [`PlanDraft`](#plandraft-tạo).*

```java 119
private void addPattern(Pattern pattern, Predicate<String> bound) {
    nodes.addAll(pattern.nodes());
    for (Pattern.Node node : pattern.nodes()) {
        addVariable(node.variable(), node.labels(), node.properties(), bound);
        if (!node.labels().isEmpty()) {
            types.putIfAbsent(node.variable(), node.labels());
        }
    }
    for (int i = 0; i < pattern.edges().size(); i++) {
        Pattern.Edge edge = pattern.edges().get(i);
        Pattern.Node left = pattern.nodes().get(i);
        Pattern.Node right = pattern.nodes().get(i + 1);
        hops.add(new Hop(edge, familyOf(edge.labels()), left, right, pattern));
        // Cạnh nhiều bước thì điều kiện áp dụng cho từng cạnh, nên được kiểm tra trong lúc đi.
        if (edge.many()) {
            unknown.add(edge.variable());
        } else {
            addVariable(edge.variable(), edge.labels(), edge.properties(), bound);
        }
    }
    if (pattern.variable() != null) {
        unknown.add(pattern.variable());
    }
}
```

- **Dòng 122.** [`PlanDraft.addVariable`](#plandraftaddvariable): Loại và thuộc tính viết ngay trong mẫu cũng là điều kiện, như viết ở WHERE.
- **Dòng 124.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 131.** [`PlanDraft.familyOf`](#plandraftfamilyof): Các loại này cùng mọi loại con.

### `PlanDraft.familyOf`

Các loại này cùng mọi loại con.

*Ai gọi: [`PlanDraft.addPattern`](#plandraftaddpattern).*

```java 145
private List<String> familyOf(List<String> edgeLabels) {
    return edgeLabels.stream()
            .flatMap(label -> schema.family(schema.edgeLabel(label)).stream())
            .map(EdgeLabel::name)
            .distinct()
            .toList();
}
```

- **Dòng 147.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `PlanDraft.addVariable`

Loại và thuộc tính viết ngay trong mẫu cũng là điều kiện, như viết ở WHERE.

*Ai gọi: [`PlanDraft.addPattern`](#plandraftaddpattern).*

```java 154
private void addVariable(
        String variable, List<String> labels, Map<String, Expr> properties, Predicate<String> bound) {
    Expr self = new Expr.Variable(variable);
    if (bound.test(variable)) {
        waiting.add(new Expr.UnaryOf(Expr.Unary.IS_NOT_NULL, self));
    } else {
        unknown.add(variable);
    }
    if (!labels.isEmpty()) {
        waiting.add(new Expr.HasLabel(self, labels));
    }
    properties.forEach(
            (key, value) -> waiting.add(new Expr.BinaryOf(Expr.Binary.EQ, new Expr.PropertyOf(self, key), value)));
}
```

- **Dòng 165.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `PlanDraft.addConditions`

Tách các vế nối bằng AND ra, để vế nào xét được thì xét sớm.

*Ai gọi: [`PlanDraft`](#plandraft-tạo).*

```java 170
private void addConditions(Expr where) {
    if (where instanceof Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right)
            && operator == Expr.Binary.AND) {
        addConditions(left);
        addConditions(right);
    } else if (where != null) {
        waiting.add(where);
    }
}
```

### `PlanDraft.complete`

*Ai gọi: [`Planner.plan`](#plannerplan), [`Planner.explain`](#plannerexplain).*

```java 182
MatchPlan complete() {
    applyReadyConditions();
    followHops();
    while (nodes.stream().anyMatch(node -> unknown.contains(node.variable()))) {
        begin(chooseStart());
        followHops();
    }
    for (Pattern pattern : patterns) {
        if (pattern.variable() != null) {
            addStep(new NamePath(pattern), Kind.NAME_PATH, pattern.variable());
            unknown.remove(pattern.variable());
        }
    }
    applyReadyConditions();
    return new MatchPlan(List.copyOf(steps), operations);
}
```

- **Dòng 183.** [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions): Điều kiện nào đã đủ biến thì xét ngay, để không đi tiếp từ những chỗ chắc chắn không khớp.
- **Dòng 184.** [`PlanDraft.followHops`](#plandraftfollowhops): Đi tiếp từ những đỉnh đã biết cho tới khi không còn cạnh nào đi được.
- **Dòng 185.** Mẫu có thể gồm nhiều phần rời nhau. Mỗi vòng chọn một chỗ bắt đầu và đi hết phần nối với nó.

### `PlanDraft.followHops`

Đi tiếp từ những đỉnh đã biết cho tới khi không còn cạnh nào đi được.

*Ai gọi: [`PlanDraft.complete`](#plandraftcomplete), [`PlanDraft.chooseStart`](#plandraftchoosestart).*

```java 200
private void followHops() {
    while (true) {
        List<Hop> ready = hops.stream().filter(hop -> priority(hop) > 0).toList();
        if (ready.isEmpty()) {
            return;
        }
        follow(chooseHop(ready));
    }
}
```

- **Dòng 202.** [`PlanDraft.priority`](#plandraftpriority): Nên đi theo cạnh này tới mức nào nếu không tính chi phí: 0 là chưa đi được, càng lớn càng nên đi trước.

### `PlanDraft.chooseHop`

*Ai gọi: [`PlanDraft.followHops`](#plandraftfollowhops).*

```java 210
private Hop chooseHop(List<Hop> ready) {
    if (ready.size() == 1) {
        return ready.getFirst();
    }
    if (hops.size() > MOST_TRIED_HOPS) {
        return ready.stream().max(Comparator.comparingInt(this::priority)).orElseThrow();
    }
    return cheapest(ready, PlanDraft::follow);
}
```

- **Dòng 215.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `max` của `Stream`: lấy phần tử lớn nhất. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử.
- **Dòng 217.** `return cheapest(ready, PlanDraft::follow);`: Có nhiều cạnh đi được thì thử từng cạnh trên bản nháp chép.

### `PlanDraft.priority`

Nên đi theo cạnh này tới mức nào nếu không tính chi phí: 0 là chưa đi được, càng lớn càng nên đi trước.

*Ai gọi: [`PlanDraft.followHops`](#plandraftfollowhops), [`PlanDraft.chooseHop`](#plandraftchoosehop).*

```java 221
private int priority(Hop hop) {
    boolean left = !unknown.contains(hop.left().variable());
    boolean right = !unknown.contains(hop.right().variable());
    if (hop.shortest()) {
        return left && right ? 1 : 0;
    }
    if (!left && !right) {
        return 0;
    }
    int knownEnds = left && right ? 2 : 1;
    return hop.edge().many() ? knownEnds : knownEnds + 2;
}
```

- **Dòng 228.** `return 0;`: Quy tắc nhanh: cạnh một bước trước cạnh nhiều bước, cạnh nối hai đỉnh đã biết trước.

### `PlanDraft.chooseStart`

*Ai gọi: [`PlanDraft.complete`](#plandraftcomplete).*

```java 234
private SearchStart chooseStart() {
    List<SearchStart> starts = possibleStarts();
    if (starts.size() == 1) {
        return starts.getFirst();
    }
    for (SearchStart start : starts) {
        if (findsOne(start)) {
            return start;
        }
    }
    boolean tryWholePattern = hops.size() <= MOST_TRIED_HOPS;
    return cheapest(starts, (draft, start) -> {
        draft.begin(start);
        if (tryWholePattern) {
            draft.followHops();
        }
    });
}
```

- **Dòng 240.** [`PlanDraft.findsOne`](#plandraftfindsone): Chắc chắn chỉ ra một kết quả, nên không cần so với cách nào khác.
- **Dòng 245.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.

### `PlanDraft.possibleStarts`

*Ai gọi: [`PlanDraft.chooseStart`](#plandraftchoosestart).*

```java 253
private List<SearchStart> possibleStarts() {
    List<SearchStart> starts = new ArrayList<>();
    for (Pattern.Node node : nodes) {
        if (unknown.contains(node.variable())) {
            starts.add(SearchStart.atNode(node, hints(node.variable())));
        }
    }
    for (Hop hop : hops) {
        if (!hop.edge().many()) {
            String variable = hop.edge().variable();
            starts.add(SearchStart.atEdge(hop, hints(variable), !unknown.contains(variable)));
        }
    }
    return starts;
}
```

- **Dòng 257.** [`PlanDraft.hints`](#plandrafthints): Những điều kiện giúp tìm ra biến này, mà giá trị cần so đã biết.

### `PlanDraft.hints`

Những điều kiện giúp tìm ra biến này, mà giá trị cần so đã biết.

*Ai gọi: [`PlanDraft.possibleStarts`](#plandraftpossiblestarts).*

```java 270
private List<Hint> hints(String variable) {
    return waiting.stream()
            .map(condition -> IndexHints.of(schema, condition, variable))
            .filter(hint -> hint != null && ready(hint.value()))
            .toList();
}
```

- **Dòng 272.** [`IndexHints.of`](#indexhintsof): Null nếu điều kiện này không nói về một thuộc tính của biến, hoặc chỉ mục không giúp được.

### `PlanDraft.findsOne`

Chắc chắn chỉ ra một kết quả, nên không cần so với cách nào khác.

*Ai gọi: [`PlanDraft.chooseStart`](#plandraftchoosestart).*

```java 278
private boolean findsOne(SearchStart start) {
    boolean oneId = start.hints().stream()
            .anyMatch(hint -> hint.key().equals(MatchPlan.ID) && hint.operator() == Operator.EQ);
    if (start.known() || oneId) {
        return true;
    }
    return start.isNode()
            && start.labels().size() == 1
            && AccessPathEstimator.exact(schema.vertexLabel(start.labels().getFirst()), start.hints());
}
```

- **Dòng 280.** Biết đúng ID thì không cách nào tốt hơn, khỏi so.
- **Dòng 286.** [`AccessPathEstimator.exact`](#accesspathestimatorexact): Điều kiện nói rõ mọi khóa chính nên chỉ có thể là một đỉnh.

### `PlanDraft.cheapest`

Đi thử từng hướng trên một bản chép, rồi lấy hướng ít tốn nhất.

*Ai gọi: [`PlanDraft.chooseHop`](#plandraftchoosehop), [`PlanDraft.chooseStart`](#plandraftchoosestart).*

```java 290
private <T> T cheapest(List<T> options, BiConsumer<PlanDraft, T> take) {
    T best = null;
    double least = Double.POSITIVE_INFINITY;
    for (T option : options) {
        PlanDraft trial = new PlanDraft(this);
        take.accept(trial, option);
        double total = trial.cost + trial.rows;
        if (best == null || total < least) {
            least = total;
            best = option;
        }
    }
    return best;
}
```

- **Dòng 294.** [`PlanDraft`](#plandraft-tạo-2): Bản chép để thử: có tính chi phí nhưng không mô tả.
- **Dòng 296.** `double total = trial.cost + trial.rows;`: Cộng số dòng còn lại, vì mỗi dòng ra thì bước sau còn phải làm.

### `PlanDraft.begin`

*Ai gọi: [`PlanDraft.complete`](#plandraftcomplete), [`PlanDraft.chooseStart`](#plandraftchoosestart).*

```java 307
private void begin(SearchStart start) {
    AccessPath path = measured && !start.known() ? measure(start) : null;
    if (start.isNode()) {
        findNode(start, path);
    } else {
        findEdge(start, path);
    }
    applyReadyConditions();
}
```

### `PlanDraft.measure`

*Ai gọi: [`PlanDraft.begin`](#plandraftbegin).*

```java 317
private AccessPath measure(SearchStart start) {
    AccessPath path = estimator.accessPath(start);
    if (advisor != null) {
        if (steps.stream().anyMatch(step -> step instanceof FindNode || step instanceof FindEdge)) {
            advisor.adviseDisconnected(start);
        }
        advisor.adviseSlowStart(start, path, waiting);
    }
    cost += rows * path.cost();
    rows = Math.min(CostEstimator.MOST, rows * path.rows());
    counted.addAll(path.counted());
    return path;
}
```

- **Dòng 321.** [`PlanAdvisor.adviseDisconnected`](#planadvisoradvisedisconnected): Mẫu có một phần không nối với những phần đã tìm trước đó.
- **Dòng 326.** `rows = Math.min(CostEstimator.MOST, rows * path.rows());`: Mỗi dòng đang có ghép với mọi thứ tìm được, nên là phép nhân.

### `PlanDraft.findNode`

*Ai gọi: [`PlanDraft.begin`](#plandraftbegin).*

```java 331
private void findNode(SearchStart start, AccessPath path) {
    if (!start.byId() && !start.labels().isEmpty()) {
        certainLabels.put(start.variable(), Set.copyOf(start.labels()));
    }
    addStep(new FindNode(start.node(), start.hints()), start.kind(path), start.text() + indexName(path));
    unknown.remove(start.variable());
}
```

- **Dòng 333.** `copyOf` của `Set`: chép ra một tập hợp không sửa được.
- **Dòng 335.** [`SearchStart.text`](#searchstarttext): Viết lại như trong câu.

### `PlanDraft.findEdge`

*Ai gọi: [`PlanDraft.begin`](#plandraftbegin).*

```java 339
private void findEdge(SearchStart start, AccessPath path) {
    Hop hop = start.hop();
    FindEdge step = new FindEdge(
            hop.edge(),
            hop.labels(),
            hop.left(),
            hop.right(),
            start.known(),
            start.hints(),
            List.copyOf(usedEdges));
    addStep(step, start.kind(path), hop.text() + indexName(path));
    if (!start.byId() && !start.known()) {
        learnLabels(hop);
    }
    markFollowed(hop);
}
```

- **Dòng 349.** [`Hop.text`](#hoptext): Viết lại như trong câu, ví dụ `(a)-[:quen]->(b)`.
- **Dòng 351.** [`PlanDraft.learnLabels`](#plandraftlearnlabels): Cạnh này lấy ra từ kho theo loại và chiều trong mẫu, nên biết chắc loại của nó, và loại của đỉnh ở hai đầu.

### `PlanDraft.indexName`

*Ai gọi: [`PlanDraft.findNode`](#plandraftfindnode), [`PlanDraft.findEdge`](#plandraftfindedge).*

```java 356
private static String indexName(AccessPath path) {
    return path == null || path.index() == null
            ? ""
            : ", chỉ mục '" + path.index().name() + "'";
}
```

### `PlanDraft.follow`

*Ai gọi: [`PlanDraft.followHops`](#plandraftfollowhops), [`PlanDraft.chooseHop`](#plandraftchoosehop).*

```java 362
private void follow(Hop hop) {
    if (hop.shortest()) {
        findShortest(hop);
    } else {
        expand(hop);
    }
    markFollowed(hop);
    applyReadyConditions();
}
```

### `PlanDraft.findShortest`

*Ai gọi: [`PlanDraft.follow`](#plandraftfollow).*

```java 372
private void findShortest(Hop hop) {
    cost += rows * SHORTEST_COST;
    List<Expr> conditions = takeConditionsAbout(ShortestPlanner.ownVariables(hop));
    addStep(
            ShortestPlanner.plan(hop, conditions, List.copyOf(usedEdges)),
            Kind.SHORTEST,
            ShortestPlanner.describe(hop, conditions));
}
```

- **Dòng 374.** [`PlanDraft.takeConditionsAbout`](#plandrafttakeconditionsabout): Lấy ra những điều kiện có nhắc tới các biến này, và không cần thêm biến nào chưa biết. [`ShortestPlanner.ownVariables`](#shortestplannerownvariables): Những biến chỉ có giá trị khi đã tìm ra đường.

### `PlanDraft.takeConditionsAbout`

Lấy ra những điều kiện có nhắc tới các biến này, và không cần thêm biến nào chưa biết.

*Ai gọi: [`PlanDraft.findShortest`](#plandraftfindshortest).*

```java 382
private List<Expr> takeConditionsAbout(Set<String> own) {
    List<Expr> taken = new ArrayList<>();
    for (Expr condition : waiting) {
        Set<String> names = ExprVariables.of(condition);
        boolean missingOther = names.stream().anyMatch(name -> unknown.contains(name) && !own.contains(name));
        if (!Collections.disjoint(names, own) && !missingOther) {
            taken.add(condition);
        }
    }
    waiting.removeAll(taken);
    return taken;
}
```

- **Dòng 385.** [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.

### `PlanDraft.expand`

*Ai gọi: [`PlanDraft.follow`](#plandraftfollow).*

```java 395
private void expand(Hop hop) {
    Pattern.Edge edge = hop.edge();
    boolean backward = unknown.contains(hop.left().variable());
    boolean into = !backward && !unknown.contains(hop.right().variable());
    if (!edge.many() && unknown.contains(edge.variable())) {
        learnLabels(hop);
    }
    if (measured) {
        CostEstimator.Walk walk = estimator.walk(hop, backward, into, types);
        cost = Math.min(CostEstimator.MOST, cost + rows * walk.cost());
        rows = Math.min(CostEstimator.MOST, rows * walk.ends());
    }
    Pattern.Node from = backward ? hop.right() : hop.left();
    Pattern.Node to = backward ? hop.left() : hop.right();
    addStep(
            new Expand(edge, hop.labels(), from, to, backward, into, List.copyOf(usedEdges)),
            expandKind(edge, into),
            hop.text());
    if (advisor != null) {
        advisor.adviseUnlimitedWalk(hop);
    }
}
```

- **Dòng 397.** `boolean backward = unknown.contains(hop.left().variable());`: Đầu trái chưa biết thì phải đi ngược từ phải sang.
- **Dòng 403.** [`CostEstimator.walk`](#costestimatorwalk): Mỗi đỉnh có trung bình bao nhiêu cạnh kiểu này thì số dòng tăng lên bấy nhiêu lần.

### `PlanDraft.expandKind`

*Ai gọi: [`PlanDraft.expand`](#plandraftexpand).*

```java 418
private static Kind expandKind(Pattern.Edge edge, boolean into) {
    if (edge.many()) {
        return Kind.WALK;
    }
    return into ? Kind.EXPAND_INTO : Kind.EXPAND;
}
```

### `PlanDraft.markFollowed`

*Ai gọi: [`PlanDraft.findEdge`](#plandraftfindedge), [`PlanDraft.follow`](#plandraftfollow).*

```java 425
private void markFollowed(Hop hop) {
    unknown.remove(hop.edge().variable());
    unknown.remove(hop.left().variable());
    unknown.remove(hop.right().variable());
    usedEdges.add(hop.edge().variable());
    hops.remove(hop);
}
```

### `PlanDraft.learnLabels`

Cạnh này lấy ra từ kho theo loại và chiều trong mẫu, nên biết chắc loại của nó, và loại của đỉnh ở hai đầu.

*Ai gọi: [`PlanDraft.findEdge`](#plandraftfindedge), [`PlanDraft.expand`](#plandraftexpand).*

```java 434
private void learnLabels(Hop hop) {
    if (!hop.labels().isEmpty()) {
        certainLabels.put(hop.edge().variable(), Set.copyOf(hop.labels()));
    }
    Set<String> left = new HashSet<>();
    Set<String> right = new HashSet<>();
    for (EdgeLabel label : estimator.edgeLabels(hop.labels())) {
        if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
            continue;
        }
        if (hop.edge().direction() != Direction.IN) {
            left.add(label.sourceLabel());
            right.add(label.targetLabel());
        }
        if (hop.edge().direction() != Direction.OUT) {
            left.add(label.targetLabel());
            right.add(label.sourceLabel());
        }
    }
    certainLabels.putIfAbsent(hop.left().variable(), left);
    certainLabels.putIfAbsent(hop.right().variable(), right);
}
```

- **Dòng 444.** `if (hop.edge().direction() != Direction.IN) {`: Schema quy định cạnh `mo` đi từ người tới tài khoản, nên đi theo nó thì đầu kia chắc chắn là tài khoản.

### `PlanDraft.applyReadyConditions`

Điều kiện nào đã đủ biến thì xét ngay, để không đi tiếp từ những chỗ chắc chắn không khớp.

*Ai gọi: [`PlanDraft.complete`](#plandraftcomplete), [`PlanDraft.begin`](#plandraftbegin), [`PlanDraft.follow`](#plandraftfollow).*

```java 460
private void applyReadyConditions() {
    for (Iterator<Expr> conditions = waiting.iterator(); conditions.hasNext(); ) {
        Expr condition = conditions.next();
        if (!ready(condition)) {
            continue;
        }
        conditions.remove();
        if (alreadyCertain(condition)) {
            continue;
        }
        if (measured) {
            cost += rows * FILTER_COST;
            rows *= estimator.selectivity(condition, types, counted);
        }
        addStep(new Filter(condition), Kind.FILTER, operations == null ? null : describe(condition));
    }
}
```

- **Dòng 467.** [`PlanDraft.alreadyCertain`](#plandraftalreadycertain): Điều kiện về loại mà cách tìm đã bảo đảm rồi.
- **Dòng 472.** [`CostEstimator.selectivity`](#costestimatorselectivity): Điều kiện này giữ lại bao nhiêu phần.

### `PlanDraft.ready`

*Ai gọi: [`PlanDraft.hints`](#plandrafthints), [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions).*

```java 478
private boolean ready(Expr expr) {
    return ExprVariables.of(expr).stream().noneMatch(unknown::contains);
}
```

- **Dòng 479.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `PlanDraft.alreadyCertain`

Điều kiện về loại mà cách tìm đã bảo đảm rồi.

*Ai gọi: [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions).*

```java 483
private boolean alreadyCertain(Expr condition) {
    return condition instanceof Expr.HasLabel(Expr.Variable(String name), List<String> labels)
            && certainLabels.containsKey(name)
            && labels.containsAll(certainLabels.get(name));
}
```

### `PlanDraft.describe`

*Ai gọi: [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions).*

```java 489
private static String describe(Expr condition) {
    if (condition instanceof Expr.UnaryOf(Expr.Unary operator, Expr.Variable(String name))
            && operator == Expr.Unary.IS_NOT_NULL) {
        return "đã có " + (Pattern.named(name) ? name : "đỉnh này");
    }
    return ExprText.of(condition);
}
```

### `PlanDraft.addStep`

*Ai gọi: [`PlanDraft.complete`](#plandraftcomplete), [`PlanDraft.findNode`](#plandraftfindnode), [`PlanDraft.findEdge`](#plandraftfindedge), [`PlanDraft.findShortest`](#plandraftfindshortest), [`PlanDraft.expand`](#plandraftexpand), [`PlanDraft.applyReadyConditions`](#plandraftapplyreadyconditions).*

```java 497
private void addStep(Step step, Kind kind, String detail) {
    steps.add(step);
    if (operations != null) {
        operations.add(new PlanOperation(kind, detail, rows));
    }
}
```

## `Planner.java`

*Lớp, 51 dòng, `query/cypher/plan/Planner.java`.*

Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer). Có nhiều chỗ bắt đầu được thì mỗi chỗ được đi thử hết mẫu trên giấy, với số dòng ước lượng từ kích cỡ thật của dữ liệu, rồi lấy cách phải đọc ít nhất. Chỉ có một cách đi thì không hỏi kho gì cả.

Đường đi khi đọc code: `PlanDraft.complete` chọn từng bước, hỏi giá ở `CostEstimator`, còn lời khuyên cho người viết câu thì `PlanAdvisor` gom.

**Bộ lập kế hoạch.** Cùng một câu có nhiều cách đi, và cách tệ chậm hơn cách tốt hàng nghìn lần:

```text
MATCH (a:nguoi {ten: 'An'})-[:chuyen]->(b:nguoi) WHERE b.tuoi > 60

Cách 1: tìm An bằng chỉ mục (1 đỉnh) → đi theo 20 cạnh → lọc tuổi        ≈ 20 lần đọc
Cách 2: đọc mọi người trên 60 (200.000 đỉnh) → đi ngược về → lọc tên An  ≈ hàng triệu lần đọc
```

Tên kỹ thuật: *Cost-Based Optimizer*. Nó không chạy thử, mà **ước lượng** từ số liệu có thật ([`LabelSizes`](#labelsizesjava), [`LimitedGraphSession.estimate`](../execution/hop-dong.md#limitedgraphsessionestimate)).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava), [`QueryPlan.Advice`](hop-dong.md#queryplanjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 20
public final class Planner {
    private final Tools tools;
```

### `Planner.Tools`

Những thứ dùng chung cho mọi bản nháp của một câu.

```java 24
record Tools(Schema schema, CostEstimator estimator, PlanAdvisor advisor) {}
```

### `Planner (tạo)`

- `constants`: tính một biểu thức không dùng biến nào, null là chưa tính được

*Ai gọi: [`PatternMatcher`](tim-mau.md#patternmatcher-tạo-3).*

```java 27
public Planner(LimitedGraphSession data, Function<Expr, Object> constants) {
    AccessPathEstimator accessPaths = new AccessPathEstimator(data, constants);
    CostEstimator estimator = new CostEstimator(data.schema(), new LabelSizes(data), accessPaths);
    this.tools = new Tools(data.schema(), estimator, new PlanAdvisor(data.schema()));
}
```

### `Planner.plan`

Dùng khi chạy thật.

- `bound`: biến nào đã có giá trị từ trước

*Ai gọi: [`PatternMatcher.choosePlan`](tim-mau.md#patternmatcherchooseplan), [`ClausePlanner.choose`](chay.md#clauseplannerchoose).*

```java 34
public MatchPlan plan(List<Pattern> patterns, Expr where, Predicate<String> bound) {
    return new PlanDraft(tools, patterns, where, bound, null).complete();
}
```

### `Planner.explain`

Như `plan`, nhưng kèm mô tả từng bước, và ghi thêm vào `advice()`.

Dùng cho `EXPLAIN` và `PROFILE`. Làm y như `plan`, chỉ thêm phần mô tả.

- `rows`: trước mẫu này đang có khoảng bao nhiêu dòng

*Ai gọi: [`PatternMatcher.choosePlan`](tim-mau.md#patternmatcherchooseplan), [`ClausePlanner.choose`](chay.md#clauseplannerchoose).*

```java 43
public MatchPlan explain(List<Pattern> patterns, Expr where, Predicate<String> bound, double rows) {
    return new PlanDraft(tools, patterns, where, bound, rows).complete();
}
```

### `Planner.advice`

Lời khuyên gom được từ những lần chọn có giải thích.

*Ai gọi: [`Interpreter.plan`](chay.md#interpreterplan).*

```java 48
public List<Advice> advice() {
    return tools.advisor().advice();
}
```

## `SearchStart.java`

*Record, 62 dòng, `query/cypher/plan/SearchStart.java`.*

Một chỗ bắt đầu tìm được: một đỉnh hoặc một cạnh của mẫu.

- `hop`: bắt đầu từ cạnh này, null là bắt đầu từ `node`
- `hints`: những điều kiện giúp tìm ra nó
- `known`: cạnh này đã có từ trước, chỉ cần lấy hai đầu

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`MatchPlan.Hint`](#matchplanjava), [`PlanOperation.Kind`](#planoperationjava), [`ExprText`](cu-phap.md#exprtextjava), [`Pattern`](cu-phap.md#patternjava).

### Khai báo

```java 16
record SearchStart(Pattern.Node node, Hop hop, List<Hint> hints, boolean known) {
```

### `SearchStart.atNode`

*Ai gọi: [`PlanDraft.possibleStarts`](#plandraftpossiblestarts).*

```java 17
static SearchStart atNode(Pattern.Node node, List<Hint> hints) {
    return new SearchStart(node, null, hints, false);
}
```

### `SearchStart.atEdge`

*Ai gọi: [`PlanDraft.possibleStarts`](#plandraftpossiblestarts).*

```java 21
static SearchStart atEdge(Hop hop, List<Hint> hints, boolean known) {
    return new SearchStart(null, hop, hints, known);
}
```

### `SearchStart.isNode`

*Ai gọi: [`CostEstimator.accessPath`](#costestimatoraccesspath), [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart), [`PlanDraft.findsOne`](#plandraftfindsone), [`PlanDraft.begin`](#plandraftbegin), [`SearchStart.variable`](#searchstartvariable), [`SearchStart.labels`](#searchstartlabels) và 2 chỗ khác.*

```java 25
boolean isNode() {
    return node != null;
}
```

### `SearchStart.byId`

*Ai gọi: [`PlanDraft.findNode`](#plandraftfindnode), [`PlanDraft.findEdge`](#plandraftfindedge).*

```java 29
boolean byId() {
    return hints.stream().anyMatch(hint -> hint.key().equals(MatchPlan.ID));
}
```

### `SearchStart.variable`

*Ai gọi: [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart), [`PlanDraft.findNode`](#plandraftfindnode).*

```java 33
String variable() {
    return isNode() ? node.variable() : hop.edge().variable();
}
```

### `SearchStart.labels`

*Ai gọi: [`CostEstimator.accessPath`](#costestimatoraccesspath), [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart), [`PlanDraft.findsOne`](#plandraftfindsone), [`PlanDraft.findNode`](#plandraftfindnode), [`SearchStart.kind`](#searchstartkind).*

```java 37
List<String> labels() {
    return isNode() ? node.labels() : hop.labels();
}
```

### `SearchStart.text`

Viết lại như trong câu.

*Ai gọi: [`PlanAdvisor.adviseDisconnected`](#planadvisoradvisedisconnected), [`PlanAdvisor.adviseSlowStart`](#planadvisoradviseslowstart), [`PlanDraft.findNode`](#plandraftfindnode).*

```java 42
String text() {
    return isNode() ? ExprText.of(node) : ExprText.of(hop.edge());
}
```

### `SearchStart.kind`

Đặt tên cho cách bắt đầu, để `EXPLAIN` hiện ra. Từ trên xuống là từ rẻ tới đắt.

- `path`: cách tìm đã ước lượng, null nếu không ai cần ước lượng

*Ai gọi: [`PlanDraft.findNode`](#plandraftfindnode), [`PlanDraft.findEdge`](#plandraftfindedge).*

```java 47
Kind kind(AccessPath path) {
    if (known) {
        return Kind.ENDS;
    }
    if (path != null && path.direct()) {
        return isNode() ? Kind.NODE_BY_ID : Kind.EDGE_BY_ID;
    }
    if (path != null && path.index() != null) {
        return isNode() ? Kind.NODE_BY_INDEX : Kind.EDGE_BY_INDEX;
    }
    if (path != null && labels().isEmpty()) {
        return isNode() ? Kind.ALL_NODES : Kind.ALL_EDGES;
    }
    return isNode() ? Kind.NODE_BY_LABEL : Kind.EDGE_BY_LABEL;
}
```

- **Dòng 48.** `if (known) {`: Đỉnh đã có từ phần trước của câu.

## `ShortestPlanner.java`

*Lớp, 88 dòng, `query/cypher/plan/ShortestPlanner.java`.*

Soạn bước tìm đường ngắn nhất. Điều kiện về chính đường đi phải xét trong lúc tìm: chọn xong một đường ngắn nhất rồi mới xét thì bỏ sót đường khác đạt điều kiện.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`MatchPlan.Each`](#matchplanjava), [`MatchPlan.Shortest`](#matchplanjava), [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`ExprVariables`](cu-phap.md#exprvariablesjava).

### Khai báo

```java 18
final class ShortestPlanner {
    private ShortestPlanner() {}
```

### `ShortestPlanner.ownVariables`

Những biến chỉ có giá trị khi đã tìm ra đường.

*Ai gọi: [`PlanDraft.findShortest`](#plandraftfindshortest), [`ShortestPlanner.plan`](#shortestplannerplan).*

```java 22
static Set<String> ownVariables(Hop hop) {
    String path = hop.pattern().variable();
    String edges = hop.edge().variable();
    return path == null ? Set.of(edges) : Set.of(edges, path);
}
```

### `ShortestPlanner.plan`

- `conditions`: những điều kiện có nhắc tới đường đi
- `others`: các cạnh đã dùng, không được đi lại

*Ai gọi: [`PlanDraft.findShortest`](#plandraftfindshortest).*

```java 32
static Shortest plan(Hop hop, List<Expr> conditions, List<String> others) {
    List<Each> edges = new ArrayList<>();
    List<Each> nodes = new ArrayList<>();
    List<Expr> whole = new ArrayList<>();
    for (Expr condition : conditions) {
        Each each = conditionOfEach(condition, ownVariables(hop));
        if (each == null) {
            whole.add(condition);
        } else if (aboutNodes((Expr.Quantified) condition)) {
            nodes.add(each);
        } else {
            edges.add(each);
        }
    }
    return new Shortest(hop.pattern(), hop.labels(), edges, nodes, whole, others);
}
```

- **Dòng 37.** [`ShortestPlanner.conditionOfEach`](#shortestplannerconditionofeach): `all(r IN relationships(p) WHERE …)` và `none(…)` thì xét được từng cạnh, từng đỉnh một. [`ShortestPlanner.ownVariables`](#shortestplannerownvariables): Những biến chỉ có giá trị khi đã tìm ra đường.
- **Dòng 38.** `if (each == null) {`: Điều kiện không xét được từng đoạn thì để tới lúc có cả đường.

### `ShortestPlanner.describe`

*Ai gọi: [`PlanDraft.findShortest`](#plandraftfindshortest).*

```java 49
static String describe(Hop hop, List<Expr> conditions) {
    if (conditions.isEmpty()) {
        return hop.text();
    }
    return hop.text() + " WHERE " + conditions.stream().map(ExprText::of).collect(Collectors.joining(" AND "));
}
```

- **Dòng 51.** [`Hop.text`](#hoptext): Viết lại như trong câu, ví dụ `(a)-[:quen]->(b)`.
- **Dòng 53.** `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `ShortestPlanner.aboutNodes`

*Ai gọi: [`ShortestPlanner.plan`](#shortestplannerplan).*

```java 56
private static boolean aboutNodes(Expr.Quantified condition) {
    return condition.list() instanceof Expr.Call call && call.function().equals("nodes");
}
```

### `ShortestPlanner.conditionOfEach`

`all(r IN relationships(p) WHERE …)` và `none(…)` thì xét được từng cạnh, từng đỉnh một. Điều kiện khác thì trả về null.

*Ai gọi: [`ShortestPlanner.plan`](#shortestplannerplan).*

```java 64
private static Each conditionOfEach(Expr condition, Set<String> own) {
    if (!(condition
            instanceof Expr.Quantified(Expr.Quantifier quantifier, String variable, Expr list, Expr where))) {
        return null;
    }
    if (!partsOfPath(list) || !Collections.disjoint(ExprVariables.of(where), own)) {
        return null;
    }
    return switch (quantifier) {
        case ALL -> new Each(variable, where);
        case NONE -> new Each(variable, new Expr.UnaryOf(Expr.Unary.NOT, where));
        default -> null;
    };
}
```

- **Dòng 69.** [`ShortestPlanner.partsOfPath`](#shortestplannerpartsofpath): Danh sách này là các cạnh hoặc các đỉnh của một đường đi. [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.
- **Dòng 72.** `return switch (quantifier) {`: "Không cái nào thỏa X" cũng là "mọi cái đều không thỏa X".

### `ShortestPlanner.partsOfPath`

Danh sách này là các cạnh hoặc các đỉnh của một đường đi.

*Ai gọi: [`ShortestPlanner.conditionOfEach`](#shortestplannerconditionofeach).*

```java 80
private static boolean partsOfPath(Expr list) {
    if (list instanceof Expr.Variable) {
        return true;
    }
    return list instanceof Expr.Call call
            && Set.of("nodes", "relationships").contains(call.function())
            && call.arguments().getFirst() instanceof Expr.Variable;
}
```

## `PlanOperation.java`

*Lớp, 113 dòng, `query/cypher/profile/PlanOperation.java`.*

Một bước của câu, để cho người dùng xem câu chạy thế nào. Khi câu chạy bằng PROFILE thì đây cũng là chỗ cộng dồn số đo của bước đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`QueryPlan`](hop-dong.md#queryplanjava).

### Khai báo

```java 12
public final class PlanOperation {
```

### `PlanOperation.Kind`

Các kiểu bước. Tên gọi theo Neo4j, để ai quen Neo4j thì hiểu ngay.

```java 14
public enum Kind {
    NODE_BY_ID("NodeByIdSeek", "Lấy đỉnh theo ID"),
    NODE_BY_INDEX("NodeIndexSeek", "Tìm đỉnh nhờ chỉ mục"),
    NODE_BY_LABEL("NodeByLabelScan", "Đọc hết một loại đỉnh"),
    ALL_NODES("AllNodesScan", "Đọc hết mọi đỉnh"),
    EDGE_BY_ID("RelationshipByIdSeek", "Lấy cạnh theo ID"),
    EDGE_BY_INDEX("RelationshipIndexSeek", "Tìm cạnh nhờ chỉ mục"),
    EDGE_BY_LABEL("RelationshipTypeScan", "Đọc hết một loại cạnh"),
    ALL_EDGES("AllRelationshipsScan", "Đọc hết mọi cạnh"),
    COUNT_NODES("NodeCountFromCountStore", "Đếm đỉnh, không đọc nội dung"),
    COUNT_EDGES("RelationshipCountFromCountStore", "Đếm cạnh, không đọc nội dung"),
    ENDS("ProjectEndpoints", "Lấy hai đầu của cạnh"),
    EXPAND("Expand(All)", "Đi theo cạnh"),
    EXPAND_INTO("Expand(Into)", "Kiểm tra cạnh giữa hai đỉnh"),
    WALK("VarLengthExpand", "Đi nhiều bước"),
    SHORTEST("ShortestPath", "Tìm đường ngắn nhất"),
    FILTER("Filter", "Lọc"),
    NAME_PATH("ProjectPath", "Ghép đường đi"),
    PROJECT("Projection", "Tính các cột"),
    GROUP("EagerAggregation", "Gộp nhóm"),
    DISTINCT("Distinct", "Bỏ dòng trùng"),
    SORT("Sort", "Sắp xếp"),
    TOP("Top", "Sắp xếp, giữ những dòng đứng đầu"),
    LIMIT("Limit", "Bỏ bớt dòng"),
    RETURN("ProduceResults", "Trả kết quả"),
    UNWIND("Unwind", "Tách danh sách thành dòng"),
    CALL("Apply", "Chạy câu con cho từng dòng"),
    PROCEDURE("ProcedureCall", "Lấy danh sách tên"),
    CREATE("Create", "Thêm"),
    MERGE("Merge", "Tìm, chưa có thì thêm"),
    SET("SetProperty", "Sửa thuộc tính"),
    DELETE("Delete", "Xóa"),
    UNION("Union", "Một phần của UNION");

    private final String operator;
    private final String text;

    Kind(String operator, String text) {
        this.operator = operator;
        this.text = text;
    }
}
```

- **Dòng 14.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.
- **Dòng 16.** `NODE_BY_INDEX(`: Tên tiếng Anh theo Neo4j để tra được trên mạng, tên tiếng Việt cho người mới.

### `PlanOperation.last`

Bước cuối của danh sách này đưa ra khoảng bao nhiêu dòng.

*Ai gọi: [`OperationRecorder.expected`](chay.md#operationrecorderexpected).*

```java 73
public static double last(List<PlanOperation> operations, double otherwise) {
    return operations.isEmpty() || operations.getLast().expected == null
            ? otherwise
            : operations.getLast().expected;
}
```

### `PlanOperation.out`

Vừa đưa ra một dòng.

*Ai gọi: [`PlanOperation.countingRows`](#planoperationcountingrows), [`OperationRecorder.CountedRows.row`](chay.md#operationrecordercountedrowsrow).*

```java 80
public void out() {
    rows++;
}
```

### `PlanOperation.countingRows`

Đếm mọi dòng mà bước này đưa cho `next`.

*Ai gọi: [`PatternMatcher.runFrom`](tim-mau.md#patternmatcherrunfrom).*

```java 85
public <T> Predicate<T> countingRows(Predicate<T> next) {
    return row -> {
        out();
        return next.test(row);
    };
}
```

- **Dòng 87.** [`PlanOperation.out`](#planoperationout): Vừa đưa ra một dòng.

### `PlanOperation.spent`

*Ai gọi: [`ProfileMeter.change`](#profilemeterchange).*

```java 92
public void spent(long reads, long nanos) {
    this.reads += reads;
    this.nanos += nanos;
}
```

### `PlanOperation.inner`

Nơi ghi các bước của câu con nằm trong bước này.

*Ai gọi: [`PatternMatcher.choosePlan`](tim-mau.md#patternmatcherchooseplan), [`OperationRecorder.inside`](chay.md#operationrecorderinside), [`OperationRecorder.within`](chay.md#operationrecorderwithin).*

```java 98
public List<PlanOperation> inner() {
    return inner;
}
```

### `PlanOperation.show`

*Ai gọi: [`OperationRecorder.show`](chay.md#operationrecordershow).*

```java 102
public QueryPlan.Step show(boolean measured) {
    return new QueryPlan.Step(
            kind.operator,
            kind.text,
            detail,
            expected == null ? null : Math.round(expected),
            measured ? rows : null,
            measured ? reads : null,
            measured ? nanos / 1000 : null,
            inner.stream().map(step -> step.show(measured)).toList());
}
```

- **Dòng 108.** `measured ? rows : null`: Chưa chạy thật thì không có số đo, để null chứ không để 0.

### `PlanOperation.kind`

```java 57
private final Kind kind;
```

### `PlanOperation.detail`

```java 58
private final String detail;
```

### `PlanOperation.expected`

```java 59
private final Double expected;
```

### `PlanOperation.inner`

```java 60
private final List<PlanOperation> inner = new ArrayList<>();
```

- **Dòng 60.** `private final List<PlanOperation> inner = new ArrayList<>();`: Kế hoạch là cây, vì câu con nằm trong một bước.

### `PlanOperation.rows`

```java 61
private long rows;
```

### `PlanOperation.reads`

```java 62
private long reads;
```

### `PlanOperation.nanos`

```java 63
private long nanos;
```

### `PlanOperation.PlanOperation`

```java 66
public PlanOperation(Kind kind, String detail, Double expected) {
    this.kind = kind;
    this.detail = detail;
    this.expected = expected;
}
```

## `ProfileMeter.java`

*Lớp, 47 dòng, `query/cypher/profile/ProfileMeter.java`.*

Đo từng bước khi câu chạy bằng PROFILE. Các bước gọi lồng vào nhau, nên mỗi lần chuyển bước là một lần chốt số lần đọc và thời gian cho bước đang làm: tổng của các bước luôn bằng số của cả câu.

Đo từng bước khi chạy `PROFILE`. Khó ở chỗ các bước **gọi lồng nhau**: bước 1 gọi bước 2 rồi mới quay lại. Cách làm giống đồng hồ cờ vua: chuyển sang ai thì bấm giờ của người đó.

**Mượn từ thư viện**

- Hàm truyền như giá trị: `BooleanSupplier` (không nhận gì, trả đúng/sai).

**Dùng của dự án:** [`ExecutionBudget`](../execution/hop-dong.md#executionbudgetjava).

### Khai báo

```java 10
public final class ProfileMeter {
    private final ExecutionBudget executionBudget;
    private PlanOperation now;
    private long reads;
    private long time = System.nanoTime();

    public ProfileMeter(ExecutionBudget executionBudget) {
        this.executionBudget = executionBudget;
    }
```

- **Dòng 11.** `executionBudget`: [`ExecutionBudget`](../execution/hop-dong.md#executionbudgetjava). Phần thời gian và số lần đọc mà một câu còn được dùng.
- **Dòng 12.** `now`: [`PlanOperation`](#planoperationjava). Một bước của câu, để cho người dùng xem câu chạy thế nào.
- **Dòng 14.** `nanoTime` của `System`: đồng hồ chỉ để đo khoảng thời gian, không phải giờ trong ngày.

### `ProfileMeter.in`

Làm một việc và tính công cho `operation`, trừ những đoạn mà nó gọi sang bước khác.

*Ai gọi: [`PatternMatcher.runFrom`](tim-mau.md#patternmatcherrunfrom), [`OperationRecorder.MeasuredStep.row`](chay.md#operationrecordermeasuredsteprow), [`OperationRecorder.MeasuredStep.end`](chay.md#operationrecordermeasuredstepend).*

```java 21
public boolean in(PlanOperation planOperation, BooleanSupplier work) {
    PlanOperation before = change(planOperation);
    try {
        return work.getAsBoolean();
    } finally {
        change(before);
    }
}
```

- **Dòng 25.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 26.** `change(before);`: Trong `finally`, để có lỗi thì đồng hồ vẫn về đúng người.

### `ProfileMeter.now`

Bước đang làm.

*Ai gọi: [`PatternMatcher.choosePlan`](tim-mau.md#patternmatcherchooseplan).*

```java 31
public PlanOperation now() {
    return now;
}
```

### `ProfileMeter.change`

Đồng hồ bấm giờ cho `PROFILE`: mỗi lúc chỉ tính cho **một** bước. Chuyển bước thì chốt sổ bước cũ.

*Ai gọi: [`ProfileMeter.in`](#profilemeterin).*

```java 35
private PlanOperation change(PlanOperation next) {
    long readsNow = executionBudget.reads();
    long timeNow = System.nanoTime();
    if (now != null) {
        now.spent(readsNow - reads, timeNow - time);
    }
    reads = readsNow;
    time = timeNow;
    PlanOperation before = now;
    now = next;
    return before;
}
```

- **Dòng 38.** `if (now != null) {`: Phần vừa trôi qua thuộc về bước đang chạy.
- **Dòng 45.** `return before;`: Trả bước cũ để xong việc thì chuyển lại đúng nó.
